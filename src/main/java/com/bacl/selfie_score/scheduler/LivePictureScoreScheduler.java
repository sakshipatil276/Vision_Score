package com.bacl.selfie_score.scheduler;

import com.bacl.selfie_score.entity.primary.LivePictureExtract;
import com.bacl.selfie_score.repository.primary.LivePictureExtractRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@Slf4j
public class LivePictureScoreScheduler {

    @Value("${scheduler.live-picture.enabled:false}")
    private boolean enabled;

    @Value("${scheduler.live-picture.batch-size:10}")
    private int batchSize;

    @Value("${scheduler.live-picture.label:portrait}")
    private String label;

    @Value("${scheduler.live-picture.api-base-url:http://localhost:8090}")
    private String apiBaseUrl;

    private static final String UPLOAD_AND_SCORE_PATH = "/api/selfie-score/upload-and-score/base64";

    private final LivePictureExtractRepository livePictureExtractRepository;
    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public LivePictureScoreScheduler(LivePictureExtractRepository livePictureExtractRepository) {
        this.livePictureExtractRepository = livePictureExtractRepository;
    }

    @PostConstruct
    public void init() {
        log.info("LivePictureScoreScheduler initialized - enabled={}, batchSize={}", enabled, batchSize);
    }

    @Scheduled(cron = "${scheduler.live-picture.cron:0 */5 * * * *}")
    public void processNextBatch() {
        if (!enabled) {
            log.debug("Scheduler disabled, skipping");
            return;
        }

        List<LivePictureExtract> batch = livePictureExtractRepository
                .findByStatusOrderByIdAsc("PENDING", PageRequest.of(0, batchSize));

        if (batch.isEmpty()) {
            log.info("Scheduler: no PENDING records found");
            return;
        }

        log.info("Scheduler: picked up {} PENDING record(s)", batch.size());

        for (LivePictureExtract record : batch) {
            record.setStatus("PROCESSING");
            livePictureExtractRepository.save(record);
            processRecord(record);
        }
    }

    private void processRecord(LivePictureExtract record) {
        try {
            String url = apiBaseUrl + UPLOAD_AND_SCORE_PATH;
            log.info("Scheduler: calling {} for uid={}", url, record.getUid());

            Map<String, String> requestBody = new HashMap<>();
            requestBody.put("base64Image", record.getImageBase64());
            requestBody.put("fileName", record.getUid() + ".jpg");
            requestBody.put("label", label);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            ResponseEntity<String> response = restTemplate.postForEntity(
                    url, new HttpEntity<>(requestBody, headers), String.class);

            Integer visionScore = parseVisionScore(response.getBody());
            record.setVisionScore(visionScore);
            record.setStatus("COMPLETED");
            livePictureExtractRepository.save(record);
            log.info("Scheduler: completed uid={} vision_score={}", record.getUid(), visionScore);

        } catch (Exception e) {
            log.error("Scheduler: failed uid={} - {}", record.getUid(), e.getMessage());
            record.setStatus("FAILED");
            livePictureExtractRepository.save(record);
        }
    }

    /**
     * Reads persona_attributes.vision_score (integer, present only when is_live=true).
     * Returns null when the field is absent.
     */
    private Integer parseVisionScore(String responseBody) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode visionScoreNode = root.path("visionScoreResponse");

            if (visionScoreNode.isTextual()) {
                visionScoreNode = objectMapper.readTree(visionScoreNode.asText());
            }

            JsonNode score = visionScoreNode
                    .path("data")
                    .path("persona_attributes")
                    .path("vision_score");

            if (!score.isMissingNode() && !score.isNull()) {
                log.info("Scheduler: vision_score={}", score.asInt());
                return score.asInt();
            }

            log.info("Scheduler: persona_attributes.vision_score absent, storing null");
            return null;
        } catch (Exception e) {
            log.warn("Scheduler: failed to parse vision_score - {}", e.getMessage());
            return null;
        }
    }

    /**
     * MIME decoder (lenient) handles truncated or improperly padded Base64 strings
     * that the strict decoder rejects with "Last unit does not have enough valid bits".
     */
    private byte[] decodeBase64(String raw) {
        if (raw == null) throw new IllegalArgumentException("imageBase64 is null for this record");
        if (raw.contains(",")) raw = raw.substring(raw.indexOf(',') + 1);
        return Base64.getMimeDecoder().decode(raw.trim());
    }
}
