package com.bacl.selfie_score.service;

import com.bacl.selfie_score.config.TrustingSocialConfig;
import com.bacl.selfie_score.entity.ImageUploadLog;
import com.bacl.selfie_score.entity.VisionScoreLog;
import com.bacl.selfie_score.model.request.VisionScoreRequest;
import com.bacl.selfie_score.repository.ImageUploadRepository;
import com.bacl.selfie_score.repository.VisionScoreRepository;
import com.bacl.selfie_score.util.HmacSignatureUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.core.io.ByteArrayResource;

import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.Locale;
import java.util.HashMap;
import java.util.Map;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.io.IOException;

@Service
@Slf4j
@RequiredArgsConstructor
public class TrustingSocialApiClient {

    private final TrustingSocialConfig config;
    private final ImageUploadRepository imageUploadRepository;
    private final VisionScoreRepository visionScoreRepository;
    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public String uploadImage(byte[] imageBytes, String fileName, String label) {
        String urlPath = "/v1/images";
        String method = "POST";
        String rfc3339date = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.getDefault()).format(new Date());

        String signature = HmacSignatureUtils.calculateSignature(method, urlPath, rfc3339date, config.getAccessKeySecret());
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

        String fullUrl = config.getEndpoint() + urlPath;
        LocalDateTime createdAt = LocalDateTime.now();
        String createdAtStr = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS").format(new Date());
        
        String requestJson = "";
        try {
            Map<String, String> reqMap = new HashMap<>();
            reqMap.put("label", label);
            reqMap.put("fileName", fileName);
            requestJson = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(reqMap);
        } catch (Exception e) {
            requestJson = "{\"label\":\"" + label + "\",\"file\":\"" + fileName + "\"}";
        }

        log.info("Calling Trusting Social Images API: {}", fullUrl);
        try {
            ResponseEntity<String> response = restTemplate.postForEntity(fullUrl, entity, String.class);
            LocalDateTime modifiedAt = LocalDateTime.now();
            String modifiedAtStr = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS").format(new Date());
            
            String responseJson = "";
            try {
                Object json = objectMapper.readValue(response.getBody(), Object.class);
                responseJson = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(json);
            } catch (Exception e) {
                responseJson = response.getBody();
            }
            
            logTable1(fileName, requestJson, "Image Name", "Request (Multipart)", response.getStatusCode().value(), createdAtStr, modifiedAtStr);
            logTable2(fileName, responseJson, "Image Name");
            
            saveUploadToDb(fileName, requestJson, response.getStatusCode().value(), response.getBody(), createdAt, modifiedAt);
            
            return response.getBody();
        } catch (HttpStatusCodeException e) {
            LocalDateTime modifiedAt = LocalDateTime.now();
            String modifiedAtStr = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS").format(new Date());
            logTable1(fileName, requestJson, "Image Name", "Request (Multipart)", e.getStatusCode().value(), createdAtStr, modifiedAtStr);
            
            saveUploadToDb(fileName, requestJson, e.getStatusCode().value(), e.getResponseBodyAsString(), createdAt, modifiedAt);
            
            String errorBody = e.getResponseBodyAsString();
            log.error("Trusting Social Images API error [{}]: {}", e.getStatusCode(), errorBody);
            throw new RuntimeException("Trusting Social Images API error [" + e.getStatusCode() + "]: " + errorBody, e);
        }
    }

    public String getVisionScoreById(String imageId) {
        String urlPath = "/v1/vision_score";
        String method = "POST";
        String rfc3339date = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.getDefault()).format(new Date());

        String signature = HmacSignatureUtils.calculateSignature(method, urlPath, rfc3339date, config.getAccessKeySecret());
        String authorizationHeader = String.format("TV %s:%s", config.getAccessKeyId(), signature);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", authorizationHeader);
        headers.set("X-TV-Timestamp", rfc3339date);

        VisionScoreRequest request = new VisionScoreRequest();
        VisionScoreRequest.ImagePayload imagePayload = new VisionScoreRequest.ImagePayload();
        imagePayload.setId(imageId);
        request.setImages(java.util.Collections.singletonList(imagePayload));

        HttpEntity<VisionScoreRequest> entity = new HttpEntity<>(request, headers);

        String fullUrl = config.getEndpoint() + urlPath;
        LocalDateTime createdAt = LocalDateTime.now();
        String createdAtStr = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS").format(new Date());
        
        String requestJson = "";
        try {
            requestJson = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(request);
        } catch (Exception e) {
            requestJson = "{\"id\":\"" + imageId + "\"}";
        }

        log.info("Calling Trusting Social Vision Score API by ID: {}", fullUrl);
        try {
            ResponseEntity<String> response = restTemplate.postForEntity(fullUrl, entity, String.class);
            LocalDateTime modifiedAt = LocalDateTime.now();
            String modifiedAtStr = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS").format(new Date());
            
            String responseJson = "";
            try {
                Object json = objectMapper.readValue(response.getBody(), Object.class);
                responseJson = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(json);
            } catch (Exception e) {
                responseJson = response.getBody();
            }
            
            logTable1(imageId, requestJson, "Image ID", "Request (JSON Body)", response.getStatusCode().value(), createdAtStr, modifiedAtStr);
            logTable2(imageId, responseJson, "Image ID");
            
            saveVisionScoreToDb(imageId, requestJson, response.getStatusCode().value(), response.getBody(), createdAt, modifiedAt);
            
            return response.getBody();
        } catch (HttpStatusCodeException e) {
            LocalDateTime modifiedAt = LocalDateTime.now();
            String modifiedAtStr = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS").format(new Date());
            logTable1(imageId, requestJson, "Image ID", "Request (JSON Body)", e.getStatusCode().value(), createdAtStr, modifiedAtStr);
            
            saveVisionScoreToDb(imageId, requestJson, e.getStatusCode().value(), e.getResponseBodyAsString(), createdAt, modifiedAt);
            
            String errorBody = e.getResponseBodyAsString();
            log.error("Trusting Social Vision Score API error [{}]: {}", e.getStatusCode(), errorBody);
            throw new RuntimeException(
                    "Trusting Social Vision Score API error [" + e.getStatusCode() + "]: " + errorBody, e);
        }
    }

    private void logTable1(String idValue, String requestJson, String idHeader, String requestHeader, int responseCode, String createdAt, String modifiedAt) {
        String[] jsonLines = requestJson.split("\n");
        String border = "+--------------------------------+--------------------------------------------------------------+-----------------+----------------------------+----------------------------+";
        
        StringBuilder sb = new StringBuilder("\n");
        sb.append(border).append("\n");
        sb.append(String.format("| %-30s | %-60s | Response Code   | Created at                 | Modified at                |\n", truncate(idHeader, 30), truncate(requestHeader, 60)));
        sb.append(border).append("\n");
        
        int maxLines = jsonLines.length;
        for (int i = 0; i < maxLines; i++) {
            String id = (i == 0) ? truncate(idValue, 30) : "";
            String json = truncate(jsonLines[i], 60);
            String code = (i == 0) ? String.valueOf(responseCode) : "";
            String created = (i == 0) ? createdAt : "";
            String modified = (i == 0) ? modifiedAt : "";
            
            sb.append(String.format("| %-30s | %-60s | %-15s | %-26s | %-26s |\n", id, json, code, created, modified));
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
        sb.append(String.format("| %-30s | Response (JSON)                                                                                                                                      |\n", truncate(idHeader, 30)));
        sb.append(border).append("\n");
        
        for (int i = 0; i < jsonLines.length; i++) {
            String id = (i == 0) ? truncate(idValue, 30) : "";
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

    private void saveUploadToDb(String imageName, String requestBody, int responseCode, String responseBody, LocalDateTime createdAt, LocalDateTime modifiedAt) {
        try {
            ImageUploadLog logEntry = new ImageUploadLog();
            logEntry.setImageName(imageName);
            logEntry.setRequestBody(requestBody);
            logEntry.setResponseCode(responseCode);
            logEntry.setResponseBody(responseBody);
            logEntry.setCreatedAt(createdAt);
            logEntry.setModifiedAt(modifiedAt);
            imageUploadRepository.save(logEntry);
        } catch (Exception e) {
            log.error("Failed to save image upload log to database: {}", e.getMessage());
        }
    }

    private void saveVisionScoreToDb(String imageId, String requestBody, int responseCode, String responseBody, LocalDateTime createdAt, LocalDateTime modifiedAt) {
        try {
            VisionScoreLog logEntry = new VisionScoreLog();
            logEntry.setImageId(imageId);
            logEntry.setRequestBody(requestBody);
            logEntry.setResponseCode(responseCode);
            logEntry.setResponseBody(responseBody);
            logEntry.setCreatedAt(createdAt);
            logEntry.setModifiedAt(modifiedAt);
            visionScoreRepository.save(logEntry);
        } catch (Exception e) {
            log.error("Failed to save vision score log to database: {}", e.getMessage());
        }
    }
}
