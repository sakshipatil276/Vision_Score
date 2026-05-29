package com.bacl.selfie_score.service;

import com.bacl.selfie_score.config.TrustingSocialConfig;
import com.bacl.selfie_score.model.request.VisionScoreRequest;
import com.bacl.selfie_score.model.response.SelfieScoreResponse;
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

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;

@Service
@Slf4j
@RequiredArgsConstructor
public class TrustingSocialApiClient {

    private static final ZoneId            IST         = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter RFC3339_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX");

    private final TrustingSocialConfig config;
    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    // -------------------------------------------------------------------------
    // Combined: upload -> extract ID -> vision score
    // -------------------------------------------------------------------------

    public SelfieScoreResponse uploadAndScore(byte[] imageBytes, String fileName, String label) {
        log.info("Starting upload-and-score for file: {}", fileName);

        String uploadResponseBody = uploadImage(imageBytes, fileName, label);

        String imageId;
        try {
            imageId = extractImageId(uploadResponseBody);
            log.info("Extracted imageId: {}", imageId);
        } catch (Exception e) {
            throw new RuntimeException("Upload succeeded but could not extract image ID: " + e.getMessage(), e);
        }

        String visionScoreResponseBody = getVisionScoreById(imageId);

        return SelfieScoreResponse.builder()
                .uploadResponse(uploadResponseBody)
                .imageId(imageId)
                .visionScoreResponse(visionScoreResponseBody)
                .build();
    }

    // -------------------------------------------------------------------------
    // Upload image (multipart)
    // -------------------------------------------------------------------------

    public String uploadImage(byte[] imageBytes, String fileName, String label) {
        String urlPath   = "/v1/images";
        String method    = "POST";
        String timestamp = rfc3339IST();

        HttpHeaders headers = buildHeaders(method, urlPath, timestamp, MediaType.MULTIPART_FORM_DATA);

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new ByteArrayResource(imageBytes) {
            @Override
            public String getFilename() { return fileName; }
        });
        body.add("label", label);
        body.add("metadata", "");

        String fullUrl = config.getEndpoint() + urlPath;
        log.info("Calling Trusting Social Images API: {}", fullUrl);
        try {
            ResponseEntity<String> response = restTemplate.postForEntity(
                    fullUrl, new HttpEntity<>(body, headers), String.class);
            return response.getBody();
        } catch (HttpStatusCodeException e) {
            log.error("Images API error [{}]: {}", e.getStatusCode(), e.getResponseBodyAsString());
            throw new RuntimeException(
                    "Trusting Social Images API error [" + e.getStatusCode() + "]: " + e.getResponseBodyAsString(), e);
        }
    }

    // -------------------------------------------------------------------------
    // Vision score by image ID
    // -------------------------------------------------------------------------

    public String getVisionScoreById(String imageId) {
        String urlPath   = "/v1/vision_score";
        String method    = "POST";
        String timestamp = rfc3339IST();

        HttpHeaders headers = buildHeaders(method, urlPath, timestamp, MediaType.APPLICATION_JSON);

        VisionScoreRequest.ImagePayload payload = new VisionScoreRequest.ImagePayload();
        payload.setId(imageId);
        VisionScoreRequest request = new VisionScoreRequest();
        request.setImages(Collections.singletonList(payload));

        String fullUrl = config.getEndpoint() + urlPath;
        log.info("Calling Trusting Social Vision Score API for imageId: {}", imageId);
        try {
            ResponseEntity<String> response = restTemplate.postForEntity(
                    fullUrl, new HttpEntity<>(request, headers), String.class);
            return response.getBody();
        } catch (HttpStatusCodeException e) {
            log.error("Vision Score API error [{}]: {}", e.getStatusCode(), e.getResponseBodyAsString());
            throw new RuntimeException(
                    "Trusting Social Vision Score API error [" + e.getStatusCode() + "]: " + e.getResponseBodyAsString(), e);
        }
    }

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
