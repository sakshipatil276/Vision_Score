package com.bacl.selfie_score.service;

import com.bacl.selfie_score.config.TrustingSocialConfig;
import com.bacl.selfie_score.entity.primary.TrustingSocialSelfieScoreAudit;
import com.bacl.selfie_score.repository.primary.TrustingSocialSelfieScoreAuditRepository;
import com.bacl.selfie_score.util.HmacSignatureUtils;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.Collections;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@Slf4j
@RequiredArgsConstructor
public class TrustingSocialApiClient {

    private static final ZoneId            IST         = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter RFC3339_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX");
    private static final String TS_UPDATED_BY = "TS_IMAGE_API";
    private static final String TS_SELFIE_API_UPDATED_BY = "TS_SELFIE_API";//TS_SELFIE_SCORE_API

    @Value("${trustingsocial.api.image-id-api-subdomain}")
    private String imageIdApiEndpoint;

    @Value("${trustingsocial.api.selfie-score-api-subdomain}")
    private String selfieApiEndpoint;


    private final TrustingSocialConfig config;
    private final TrustingSocialSelfieScoreAuditRepository tsSelfieScoreAuditRepository;
    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    private static final Pattern REQUEST_PATTERN =
            Pattern.compile("Request\\s*(\\{.*?\\})", Pattern.DOTALL);

    private static final String DEV_LOCAL_FILE_BASE_PATH =
            "D:/BACL/inhouse-project/Selfie-Score/selfie-docs";

    // -------------------------------------------------------------------------
    // Combined: upload -> extract ID -> vision score
    // -------------------------------------------------------------------------

//    public SelfieScoreResponse uploadAndScore(byte[] imageBytes, String fileName, String label) {
//        log.info("Starting upload-and-score for file: {}", fileName);
//
//        String uploadResponseBody = getImageId(imageBytes, fileName, label);
//
//        String imageId;
//        try {
//            imageId = extractImageId(uploadResponseBody);
//            log.info("Extracted imageId: {}", imageId);
//        } catch (Exception e) {
//            throw new RuntimeException("Upload succeeded but could not extract image ID: " + e.getMessage(), e);
//        }
//
//        String visionScoreResponseBody = getVisionScoreByImageId(imageId);
//
//        return SelfieScoreResponse.builder()
//                .uploadResponse(uploadResponseBody)
//                .imageId(imageId)
//                .visionScoreResponse(visionScoreResponseBody)
//                .build();
//    }

    // -------------------------------------------------------------------------
    // Upload image (multipart)
    // -------------------------------------------------------------------------

//    public String uploadImage(byte[] imageBytes, String fileName, String label) {
//        String urlPath   = "/v1/images";
//        String method    = "POST";
//        String timestamp = rfc3339IST();
//
//        HttpHeaders headers = buildHeaders(method, urlPath, timestamp, MediaType.MULTIPART_FORM_DATA);
//
//        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
//        body.add("file", new ByteArrayResource(imageBytes) {
//            @Override
//            public String getFilename() { return fileName; }
//        });
//        body.add("label", label);
//        body.add("metadata", "");
//
//        String fullUrl = config.getEndpoint() + urlPath;
//        log.info("Calling Trusting Social Images API: {}", fullUrl);
//        try {
//            ResponseEntity<String> response = restTemplate.postForEntity(
//                    fullUrl, new HttpEntity<>(body, headers), String.class);
//            return response.getBody();
//        } catch (HttpStatusCodeException e) {
//            log.error("Images API error [{}]: {}", e.getStatusCode(), e.getResponseBodyAsString());
//            throw new RuntimeException(
//                    "Trusting Social Images API error [" + e.getStatusCode() + "]: " + e.getResponseBodyAsString(), e);
//        }
//    }


    //working
//    public void getImageId(TrustingSocialSelfieScoreAudit record) {
//
//        try {
//
//            Path filePath = Path.of(DEV_LOCAL_FILE_BASE_PATH + record.getLivePicPath());
//
//            // to store the live pic server content
////            String fileContent = Files.readString(filePath);
////
////            record.setLivePicServerFileJson(fileContent);
//
//            String livePicBase64 = extractLivePic(filePath);
//
//            if (livePicBase64 == null || livePicBase64.isBlank()) {
//
//                String errorMessage = "LivePic base64 not found in request JSON for UID: " + record.getUId();
//
//                record.setImageIdError(errorMessage);
//                record.setLivePicJsonProcessed("E");
//                record.setUpdatedAt(LocalDateTime.now());
//                record.setUpdatedBy(TS_UPDATED_BY);
//                tsSelfieScoreAuditRepository.save(record);
//
//                throw new IllegalStateException(errorMessage);
//            }
//
//            byte[] imageBytes = Base64.getDecoder().decode(livePicBase64);
//
//            String fileName = record.getUId() + ".jpg";
//
//            String urlPath = imageIdApiEndpoint;
//            String method = "POST";
//            String timestamp = rfc3339IST();
//
//            HttpHeaders headers = buildHeaders(
//                    method,
//                    urlPath,
//                    timestamp,
//                    MediaType.MULTIPART_FORM_DATA);
//
//            MultiValueMap<String, Object> body =
//                    new LinkedMultiValueMap<>();
//
//            body.add("file", new ByteArrayResource(imageBytes) {
//                @Override
//                public String getFilename() {
//                    return fileName;
//                }
//            });
//
//            body.add("label", "portrait");
//            body.add("metadata", "");
//
//            record.setImageIdRequestJson(
//                    "{ \"fileName\":\"" + fileName + "\",\"label\":\"portrait\" }");
//            record.setImageIdRequestAt(LocalDateTime.now());
//
//            String fullUrl = config.getEndpoint()+urlPath;//config.getEndpoint() + urlPath;
//
//            log.info("Calling Trusting Social Images API. uid={}", record.getUId());
//
//            ResponseEntity<String> response =
//                    restTemplate.postForEntity(
//                            fullUrl,
//                            new HttpEntity<>(body, headers),
//                            String.class);
//
//
//            String responseBody = response.getBody();
//
//            // Audit response
//            record.setImageIdResponseJson(responseBody);
//            record.setImageIdResponseAt(LocalDateTime.now());
//
//            JsonNode responseNode = objectMapper.readTree(responseBody);
//
//            String imageId =
//                    responseNode.path("data")
//                            .path("image_id")
//                            .asText(null);
//
//            record.setImageId(imageId);
//            record.setLivePicJsonProcessed("C");
//            record.setUpdatedAt(LocalDateTime.now());
//            record.setUpdatedBy(TS_UPDATED_BY);
//            record.setImageIdProcessed("P");
//
//            tsSelfieScoreAuditRepository.save(record);
//            log.info("Trusting Social Images API Successful. uid={}", record.getUId());
//
//        } catch (HttpStatusCodeException e) {
//
//            record.setImageIdError(e.getResponseBodyAsString());
//            record.setLivePicJsonProcessed("E");
//            record.setImageIdResponseAt(LocalDateTime.now());
//            record.setUpdatedAt(LocalDateTime.now());
//            record.setUpdatedBy(TS_UPDATED_BY);
//
//            tsSelfieScoreAuditRepository.save(record);
//
//            throw new RuntimeException(
//                    "Trusting Social Images API error ["
//                            + e.getStatusCode()
//                            + "] : "
//                            + e.getResponseBodyAsString(),
//                    e);
//
//        } catch (Exception e) {
//
//            record.setImageIdError(e.getMessage());
//            record.setLivePicJsonProcessed("E");
//            record.setImageIdResponseAt(LocalDateTime.now());
//            record.setUpdatedAt(LocalDateTime.now());
//            record.setUpdatedBy(TS_UPDATED_BY);
//
//            tsSelfieScoreAuditRepository.save(record);
//
//            throw new RuntimeException(e);
//        }
//    }

    private String extractLivePic(Path filePath) throws IOException {

        String fileContent = Files.readString(filePath);

        Matcher matcher = REQUEST_PATTERN.matcher(fileContent);

        if (!matcher.find()) {
            return null;
        }

        JsonNode requestNode = objectMapper.readTree(matcher.group(1));

        return requestNode.path("livepic").asText(null);
    }

    // -------------------------------------------------------------------------
    // Vision score by image ID
    // -------------------------------------------------------------------------

//    public String getScoreByImageId(String imageId) {
//        String urlPath   = "/v1/vision_score";
//        String method    = "POST";
//        String timestamp = rfc3339IST();
//
//        HttpHeaders headers = buildHeaders(method, urlPath, timestamp, MediaType.APPLICATION_JSON);
//
//        VisionScoreRequest.ImagePayload payload = new VisionScoreRequest.ImagePayload();
//        payload.setId(imageId);
//        VisionScoreRequest request = new VisionScoreRequest();
//        request.setImages(Collections.singletonList(payload));
//
//        String fullUrl = config.getEndpoint() + urlPath;
//        log.info("Calling Trusting Social Vision Score API for imageId: {}", imageId);
//        try {
//            ResponseEntity<String> response = restTemplate.postForEntity(
//                    fullUrl, new HttpEntity<>(request, headers), String.class);
//            return response.getBody();
//        } catch (HttpStatusCodeException e) {
//            log.error("Vision Score API error [{}]: {}", e.getStatusCode(), e.getResponseBodyAsString());
//            throw new RuntimeException(
//                    "Trusting Social Vision Score API error [" + e.getStatusCode() + "]: " + e.getResponseBodyAsString(), e);
//        }
//    }


//    public void getScoreByImageId(TrustingSocialSelfieScoreAudit processingRecord) {
//        try {
//            log.info("Selfie Score API Initiated...");
////            String imageId = processingRecord.getImageId();
//
////            if (imageId == null || imageId.isBlank()) {
////
////                String errorMessage = "ImageId is empty for UID : " + processingRecord.getUId();
////
////                processingRecord.setImageIdError(errorMessage);
////                processingRecord.setLivePicJsonProcessed("E");
////                processingRecord.setUpdatedAt(LocalDateTime.now());
////                processingRecord.setUpdatedBy(TS_SELFIE_API_UPDATED_BY);
////
////                tsSelfieScoreAuditRepository.save(processingRecord);
////
////                throw new IllegalStateException(errorMessage);
////            }
//
//            String urlPath = selfieApiEndpoint;
//            String method = "POST";
//            String timestamp = rfc3339IST();
//
//            HttpHeaders headers = buildHeaders(
//                    method,
//                    urlPath,
//                    timestamp,
//                    MediaType.APPLICATION_JSON);
//
//            Map<String, Object> requestBody = Map.of(
//                    "images",
//                    Collections.singletonList(
//                            Map.of("id", imageId)
//                    )
//            );
//
//// Store exact request JSON for audit
//            String requestJson = objectMapper.writeValueAsString(requestBody);
//
//            processingRecord.setVisionScoreRequestJson(requestJson);
//            processingRecord.setVisionScoreRequestAt(LocalDateTime.now());
//
//            String completeEndpoint = config.getEndpoint() + urlPath;
//
//            log.info("Calling Vision Score API. uid={}, imageId={}",
//                    processingRecord.getUId(), imageId);
//
//            ResponseEntity<String> response =
//                    restTemplate.postForEntity(
//                            completeEndpoint,
//                            new HttpEntity<>(requestBody, headers),
//                            String.class);
//
//            String responseBody = response.getBody();
//
//            // Audit Response
//            processingRecord.setVisionScoreResponseJson(responseBody);
//            processingRecord.setVisionScoreResponseAt(LocalDateTime.now());
//
//            JsonNode root = objectMapper.readTree(responseBody);
//
//            Double visionScore = root.path("data")
//                    .path("persona_attributes")
//                    .path("vision_score")
//                    .isMissingNode()
//                    ? null
//                    : root.path("data")
//                    .path("persona_attributes")
//                    .path("vision_score")
//                    .asDouble();
//
//            processingRecord.setVisionScore(visionScore);
//
//            processingRecord.setImageIdProcessed("C");
//            processingRecord.setUpdatedAt(LocalDateTime.now());
//            processingRecord.setUpdatedBy(TS_SELFIE_API_UPDATED_BY);
//
//            tsSelfieScoreAuditRepository.save(processingRecord);
//
//            log.info("Vision Score API completed. uid={}, score={}",
//                    processingRecord.getUId(), visionScore);
//
//        }
//        catch (HttpStatusCodeException ex) {
//
//            processingRecord.setVisionScoreError(ex.getResponseBodyAsString());
//            processingRecord.setImageIdProcessed("E");
//            processingRecord.setVisionScoreResponseAt(LocalDateTime.now());
//            processingRecord.setUpdatedBy(TS_SELFIE_API_UPDATED_BY);
//            processingRecord.setUpdatedAt(LocalDateTime.now());
//
//            tsSelfieScoreAuditRepository.save(processingRecord);
//
//            throw new RuntimeException(
//                    "Vision Score API error [" +
//                            ex.getStatusCode() +
//                            "] : " +
//                            ex.getResponseBodyAsString(),
//                    ex);
//        }
//        catch (Exception ex) {
//
//            processingRecord.setVisionScoreError(ex.getMessage());
//            processingRecord.setImageIdProcessed("E");
//            processingRecord.setVisionScoreResponseAt(LocalDateTime.now(IST));
//            processingRecord.setUpdatedBy("TS_SELFIE_SCORE_API");
//            processingRecord.setUpdatedAt(LocalDateTime.now(IST));
//
//            tsSelfieScoreAuditRepository.save(processingRecord);
//
//            throw new RuntimeException("Vision Score API error",ex);
//        }
//    }
    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    private HttpHeaders buildHeaders(String method, String urlPath, String timestamp, MediaType contentType) {
        String signature = HmacSignatureUtils.calculateSignature(method, urlPath, timestamp, config.getAccessKeySecret());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(contentType);
        headers.set("Authorization", String.format("TV %s:%s", config.getAccessKeyId(), signature));
        headers.set("X-TV-Timestamp", timestamp);
        return headers;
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
            throw new RuntimeException("Could not find image ID in upload response: " + uploadResponseBody);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Failed to parse image ID: " + e.getMessage(), e);
        }
    }

    private String rfc3339IST() {
        return ZonedDateTime.now(IST).format(RFC3339_FMT);
    }
}
