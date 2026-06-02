package com.bacl.selfie_score.scheduler;

import com.bacl.selfie_score.entity.primary.LivePictureExtract;
import com.bacl.selfie_score.entity.primary.LivePictureScoreLog;
import com.bacl.selfie_score.repository.primary.LivePictureExtractRepository;
import com.bacl.selfie_score.repository.primary.LivePictureScoreLogRepository;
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
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@Slf4j
public class LivePictureScoreScheduler {

    private static final ZoneId            IST = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");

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
    private final LivePictureScoreLogRepository visionScoreLogRepository;
    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public LivePictureScoreScheduler(LivePictureExtractRepository livePictureExtractRepository,
                                     LivePictureScoreLogRepository visionScoreLogRepository) {
        this.livePictureExtractRepository = livePictureExtractRepository;
        this.visionScoreLogRepository     = visionScoreLogRepository;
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
        String url = apiBaseUrl + UPLOAD_AND_SCORE_PATH;
        log.info("Scheduler: calling {} for uid={}", url, record.getUid());

        Map<String, String> requestBody = new HashMap<>();
        requestBody.put("base64Image", record.getImageBase64());
        requestBody.put("fileName", record.getUid() + ".jpg");
        requestBody.put("label", label);

        String requestJson = null;
        try {
            requestJson = objectMapper.writeValueAsString(requestBody);
        } catch (Exception ignored) {}

        LivePictureScoreLog scoreLog = new LivePictureScoreLog();
        scoreLog.setUid(record.getUid());
        scoreLog.setRequestJson(requestJson);
        scoreLog.setRequestStartTime(now());
        scoreLog.setStatus("PROCESSING");
        visionScoreLogRepository.save(scoreLog);

        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            ResponseEntity<String> response = restTemplate.postForEntity(
                    url, new HttpEntity<>(requestBody, headers), String.class);

            Integer visionScore = parseVisionScore(response.getBody());

            record.setVisionScore(visionScore);
            record.setStatus("COMPLETED");
            livePictureExtractRepository.save(record);

            scoreLog.setResponseCode(response.getStatusCode().value());
            scoreLog.setResponseJson(response.getBody());
            scoreLog.setResponseReceivedTime(now());
            scoreLog.setVisionScore(visionScore);
            scoreLog.setStatus("COMPLETED");
            scoreLog.setRecordUpdateTime(now());
            visionScoreLogRepository.save(scoreLog);

            log.info("Scheduler: completed uid={} vision_score={}", record.getUid(), visionScore);

        } catch (HttpStatusCodeException e) {
            log.error("Scheduler: HTTP error uid={} status={} - {}", record.getUid(), e.getStatusCode().value(), e.getMessage());

            record.setStatus("FAILED");
            livePictureExtractRepository.save(record);

            scoreLog.setResponseCode(e.getStatusCode().value());
            scoreLog.setResponseJson(e.getResponseBodyAsString());
            scoreLog.setResponseReceivedTime(now());
            scoreLog.setStatus("FAILED");
            scoreLog.setRecordUpdateTime(now());
            visionScoreLogRepository.save(scoreLog);

        } catch (Exception e) {
            log.error("Scheduler: failed uid={} - {}", record.getUid(), e.getMessage());

            record.setStatus("FAILED");
            livePictureExtractRepository.save(record);

            scoreLog.setStatus("FAILED");
            scoreLog.setRecordUpdateTime(now());
            visionScoreLogRepository.save(scoreLog);
        }
    }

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

    private String now() {
        return ZonedDateTime.now(IST).format(FMT);
    }
}
