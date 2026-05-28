package com.bacl.selfie_score.service;

import com.bacl.selfie_score.config.TrustingSocialConfig;
import com.bacl.selfie_score.entity.primary.ImageUploadLog;
import com.bacl.selfie_score.entity.primary.VisionScoreLog;
import com.bacl.selfie_score.model.request.VisionScoreRequest;
import com.bacl.selfie_score.model.response.SelfieScoreResponse;
import com.bacl.selfie_score.repository.primary.ImageUploadRepository;
import com.bacl.selfie_score.repository.primary.VisionScoreRepository;
import com.bacl.selfie_score.util.HmacSignatureUtils;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;

import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
public class TrustingSocialApiClient {

    private static final ZoneId            IST         = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter LOG_FMT     = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");
    private static final DateTimeFormatter RFC3339_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX");

    private final TrustingSocialConfig config;
    private final ImageUploadRepository imageUploadRepository;
    private final VisionScoreRepository visionScoreRepository;
    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    // -------------------------------------------------------------------------
    // IST time helpers
    // -------------------------------------------------------------------------

    private String nowISTString() {
        return ZonedDateTime.now(IST).format(LOG_FMT);
    }

    private String rfc3339IST() {
        return ZonedDateTime.now(IST).format(RFC3339_FMT);
    }

    // -------------------------------------------------------------------------
    // Combined: upload -> extract ID -> vision score
    // -------------------------------------------------------------------------

    public SelfieScoreResponse uploadAndScore(byte[] imageBytes, String fileName, String label) {
        log.info("Starting combined upload-and-score flow for file: {}", fileName);

        String uploadResponseBody = uploadImage(imageBytes, fileName, label);

        String imageId;
        try {
            imageId = extractImageId(uploadResponseBody);
            log.info("Extracted imageId: {} from upload response", imageId);
        } catch (Exception e) {
            saveVisionScoreToDb(
                    fileName + " [id-extract-failed]",
                    uploadResponseBody,
                    -1,
                    "Failed to extract image ID: " + e.getMessage()
            );
            throw new RuntimeException("Upload succeeded but could not extract image ID: " + e.getMessage(), e);
        }

        String visionScoreResponseBody = getVisionScoreById(imageId);

        return SelfieScoreResponse.builder()
                .uploadResponse(uploadResponseBody)
                .imageId(imageId)
                .visionScoreResponse(visionScoreResponseBody)
                .build();
    }

    private String extractImageId(String uploadResponseBody) {
        try {
            JsonNode root = objectMapper.readTree(uploadResponseBody);
            for (JsonNode scope : new JsonNode[]{root, root.path("data")}) {
                for (String field : new String[]{"image_id", "id", "imageId"}) {
                    JsonNode node = scope.get(field);
                    if (node != null && !node.isNull() && node.isTextual()) {
                        return node.asText();
                    }
                }
            }
            throw new RuntimeException(
                    "Could not find image ID in upload response. Response was: " + uploadResponseBody);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException(
                    "Failed to parse image ID from upload response: " + e.getMessage(), e);
        }
    }

    // -------------------------------------------------------------------------
    // Upload image (multipart)
    // -------------------------------------------------------------------------

    public String uploadImage(byte[] imageBytes, String fileName, String label) {
        String urlPath     = "/v1/images";
        String method      = "POST";
        String rfc3339date = rfc3339IST();
        String createdAtStr = nowISTString();

        String signature           = HmacSignatureUtils.calculateSignature(method, urlPath, rfc3339date, config.getAccessKeySecret());
        String authorizationHeader = String.format("TV %s:%s", config.getAccessKeyId(), signature);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        headers.set("Authorization", authorizationHeader);
        headers.set("X-TV-Timestamp", rfc3339date);

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new ByteArrayResource(imageBytes) {
            @Override
            public String getFilename() {
                return fileName;
            }
        });
        body.add("label", label);
        body.add("metadata", "");

        HttpEntity<MultiValueMap<String, Object>> entity = new HttpEntity<>(body, headers);

        String fullUrl    = config.getEndpoint() + urlPath;
        String requestJson = buildUploadRequestJson(fileName, label);

        log.info("Calling Trusting Social Images API: {}", fullUrl);
        try {
            ResponseEntity<String> response = restTemplate.postForEntity(fullUrl, entity, String.class);
            String modifiedAtStr = nowISTString();

            logTable1(fileName, requestJson, "Image Name", "Request (Multipart)",
                    response.getStatusCode().value(), createdAtStr, modifiedAtStr);
            logTable2(fileName, prettyPrint(response.getBody()), "Image Name");
            saveUploadToDb(fileName, requestJson, response.getStatusCode().value(), response.getBody());

            return response.getBody();
        } catch (HttpStatusCodeException e) {
            String modifiedAtStr = nowISTString();
            logTable1(fileName, requestJson, "Image Name", "Request (Multipart)",
                    e.getStatusCode().value(), createdAtStr, modifiedAtStr);
            saveUploadToDb(fileName, requestJson, e.getStatusCode().value(), e.getResponseBodyAsString());

            String errorBody = e.getResponseBodyAsString();
            log.error("Trusting Social Images API error [{}]: {}", e.getStatusCode(), errorBody);
            throw new RuntimeException("Trusting Social Images API error [" + e.getStatusCode() + "]: " + errorBody, e);
        }
    }

    // -------------------------------------------------------------------------
    // Vision score by ID
    // -------------------------------------------------------------------------

    public String getVisionScoreById(String imageId) {
        String urlPath      = "/v1/vision_score";
        String method       = "POST";
        String rfc3339date  = rfc3339IST();
        String createdAtStr = nowISTString();

        String signature           = HmacSignatureUtils.calculateSignature(method, urlPath, rfc3339date, config.getAccessKeySecret());
        String authorizationHeader = String.format("TV %s:%s", config.getAccessKeyId(), signature);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", authorizationHeader);
        headers.set("X-TV-Timestamp", rfc3339date);

        VisionScoreRequest request = new VisionScoreRequest();
        VisionScoreRequest.ImagePayload imagePayload = new VisionScoreRequest.ImagePayload();
        imagePayload.setId(imageId);
        request.setImages(Collections.singletonList(imagePayload));

        HttpEntity<VisionScoreRequest> entity = new HttpEntity<>(request, headers);

        String fullUrl    = config.getEndpoint() + urlPath;
        String requestJson = "";
        try {
            requestJson = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(request);
        } catch (Exception e) {
            requestJson = "{\"id\":\"" + imageId + "\"}";
        }

        log.info("Calling Trusting Social Vision Score API by ID: {}", fullUrl);
        try {
            ResponseEntity<String> response = restTemplate.postForEntity(fullUrl, entity, String.class);
            String modifiedAtStr = nowISTString();

            logTable1(imageId, requestJson, "Image ID", "Request (JSON Body)",
                    response.getStatusCode().value(), createdAtStr, modifiedAtStr);
            logTable2(imageId, prettyPrint(response.getBody()), "Image ID");
            saveVisionScoreToDb(imageId, requestJson, response.getStatusCode().value(), response.getBody());

            return response.getBody();
        } catch (HttpStatusCodeException e) {
            String modifiedAtStr = nowISTString();
            logTable1(imageId, requestJson, "Image ID", "Request (JSON Body)",
                    e.getStatusCode().value(), createdAtStr, modifiedAtStr);
            saveVisionScoreToDb(imageId, requestJson, e.getStatusCode().value(), e.getResponseBodyAsString());

            String errorBody = e.getResponseBodyAsString();
            log.error("Trusting Social Vision Score API error [{}]: {}", e.getStatusCode(), errorBody);
            throw new RuntimeException(
                    "Trusting Social Vision Score API error [" + e.getStatusCode() + "]: " + errorBody, e);
        }
    }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    private String buildUploadRequestJson(String fileName, String label) {
        try {
            Map<String, String> reqMap = new HashMap<>();
            reqMap.put("label", label);
            reqMap.put("fileName", fileName);
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(reqMap);
        } catch (Exception e) {
            return "{\"label\":\"" + label + "\",\"file\":\"" + fileName + "\"}";
        }
    }

    private String prettyPrint(String json) {
        try {
            Object parsed = objectMapper.readValue(json, Object.class);
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(parsed);
        } catch (Exception e) {
            return json;
        }
    }

    private void logTable1(String idValue, String requestJson, String idHeader, String requestHeader,
                           int responseCode, String createdAt, String modifiedAt) {
        String[] jsonLines = requestJson.split("\n");
        String border = "+--------------------------------+--------------------------------------------------------------+-----------------+----------------------------+----------------------------+";

        StringBuilder sb = new StringBuilder("\n");
        sb.append(border).append("\n");
        sb.append(String.format("| %-30s | %-60s | Response Code   | Created at                 | Modified at                |\n",
                truncate(idHeader, 30), truncate(requestHeader, 60)));
        sb.append(border).append("\n");

        for (int i = 0; i < jsonLines.length; i++) {
            String id       = (i == 0) ? truncate(idValue, 30)       : "";
            String json     = truncate(jsonLines[i], 60);
            String code     = (i == 0) ? String.valueOf(responseCode) : "";
            String created  = (i == 0) ? createdAt                   : "";
            String modified = (i == 0) ? modifiedAt                  : "";
            sb.append(String.format("| %-30s | %-60s | %-15s | %-26s | %-26s |\n",
                    id, json, code, created, modified));
        }
        sb.append(border);
        String content = sb.toString();
        log.info(content);
        saveToFile(content);
    }

    private void logTable2(String idValue, String responseJson, String idHeader) {
        String[] jsonLines = responseJson != null ? responseJson.split("\n") : new String[]{"null"};
        String border = "+--------------------------------+------------------------------------------------------------------------------------------------------------------------------------------------------+";

        StringBuilder sb = new StringBuilder("\n");
        sb.append(border).append("\n");
        sb.append(String.format("| %-30s | Response (JSON)                                                                                                                                      |\n",
                truncate(idHeader, 30)));
        sb.append(border).append("\n");

        for (int i = 0; i < jsonLines.length; i++) {
            String id   = (i == 0) ? truncate(idValue, 30) : "";
            String json = truncate(jsonLines[i], 150);
            sb.append(String.format("| %-30s | %-150s |\n", id, json));
        }
        sb.append(border);
        String content = sb.toString();
        log.info(content);
        saveToFile(content);
    }

    private String truncate(String text, int length) {
        if (text == null) return "";
        return text.length() > length ? text.substring(0, length - 3) + "..." : text;
    }

    private void saveToFile(String content) {
        try (FileWriter fw = new FileWriter("trusting_social_api.log", true);
             PrintWriter pw = new PrintWriter(fw)) {
            pw.println(content);
            pw.println();
        } catch (IOException e) {
            log.error("Failed to save log table to file: {}", e.getMessage());
        }
    }

    private void saveUploadToDb(String imageName, String requestBody, int responseCode, String responseBody) {
        try {
            ImageUploadLog logEntry = new ImageUploadLog();
            logEntry.setImageName(imageName);
            logEntry.setRequestBody(requestBody);
            logEntry.setResponseCode(responseCode);
            logEntry.setResponseBody(responseBody);
            imageUploadRepository.save(logEntry);
        } catch (Exception e) {
            log.error("Failed to save image upload log to database: {}", e.getMessage());
        }
    }

    private void saveVisionScoreToDb(String imageId, String requestBody, int responseCode, String responseBody) {
        try {
            VisionScoreLog logEntry = new VisionScoreLog();
            logEntry.setImageId(imageId);
            logEntry.setRequestBody(requestBody);
            logEntry.setResponseCode(responseCode);
            logEntry.setResponseBody(responseBody);
            visionScoreRepository.save(logEntry);
        } catch (Exception e) {
            log.error("Failed to save vision score log to database: {}", e.getMessage());
        }
    }
}