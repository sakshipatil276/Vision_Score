package com.bacl.selfie_score.scheduler;

import com.bacl.selfie_score.entity.primary.TrustingSocialSelfieScoreAudit;
import com.bacl.selfie_score.enums.LivePicVendorEnum;
import com.bacl.selfie_score.exception.TrustVisionException;
import com.bacl.selfie_score.repository.primary.TrustingSocialSelfieScoreAuditRepository;
import com.bacl.selfie_score.repository.secondary.LivePicJdbcRepository;
import com.bacl.selfie_score.service.TrustingSocialApiClient;
import com.bacl.selfie_score.service.VisionScoreService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@Slf4j
public class LivePictureScoreScheduler {

    private static final ZoneId            IST = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");
    private static final DateTimeFormatter DB_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSSSSS");
    @Value("true")
    private boolean enabled;

    @Value("true")
    private boolean isImageIdCronEnabled;

    @Value("${scheduler.ts-selfie-score-api.selfieScoreCronEnabled}")
    private boolean isSelfieScoreCronEnabled;

    @Value("${scheduler.zoop-live-picture.batch-size:10}")
    private int batchSize;

    @Value("${scheduler.zoop-live-picture.label:portrait}")
    private String label;

    @Value("${scheduler.zoop-live-picture.api-base-url:http://localhost:8090}")
    private String apiBaseUrl;
    @Value("${trustvision.selfie-type}")
    private String selfieType;

    private static final String UPLOAD_AND_SCORE_PATH = "/api/selfie-score/upload-and-score/base64";

    private static final Pattern REQUEST_PATTERN =
            Pattern.compile("Request\\s*(\\{.*?\\})", Pattern.DOTALL);

    private static final String DEV_BASE_PATH =
            "D:/BACL/inhouse-project/Selfie-Score/selfie-docs";

    private static final String LIVE_PICTURE_SCHEDULAR = "LIVE_PICTURE_SCHEDULER";

    private final VisionScoreService visionScoreService;

    @Autowired
    private DataSource dataSource;

    private final TrustingSocialSelfieScoreAuditRepository tsSelfieScoreAuditRepository;
    private final LivePicJdbcRepository livePicJdbcRepository;
    private final TrustingSocialApiClient trustingSocialApiClient;

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public LivePictureScoreScheduler(TrustingSocialSelfieScoreAuditRepository trustingSocialSelfieScoreAuditRepository, TrustingSocialSelfieScoreAuditRepository tsSelfieScoreAuditRepository, LivePicJdbcRepository livePicJdbcRepository,
                                     TrustingSocialApiClient trustingSocialApiClient,VisionScoreService visionScoreService) {
        this.tsSelfieScoreAuditRepository = tsSelfieScoreAuditRepository;
        this.livePicJdbcRepository = livePicJdbcRepository;
        this.trustingSocialApiClient = trustingSocialApiClient;
        this.visionScoreService=visionScoreService;
    }

    @PostConstruct
    public void init() {
        log.info("LivePictureScoreScheduler initialized - enabled={}, batchSize={}", enabled, batchSize);
    }

//    @Scheduled(cron = "${scheduler.zoop-live-picture.cron}")
//    public void processNextBatch() throws IOException {
//        if (!enabled) {
//            log.debug("Scheduler disabled, skipping");
//            return;
//        }
//
//        List<String> livePicRecords = livePicJdbcRepository.fetchNextZoopLivePicBatch(batchSize);
//
//        if (livePicRecords.isEmpty()) {
//            log.info("Scheduler: no PENDING records found");
//            return;
//        }
//
//        log.info("Scheduler: picked up {} PENDING record(s)", livePicRecords.size());
//
//        for (String record : livePicRecords) {
//            processRecord(record);
//        }
//    }

    @Scheduled(cron = "0 */1 * * * *")
    public void processNextBatch() throws IOException {

        if (!enabled) {
            log.debug("Scheduler disabled, skipping");
            return;
        }

        processZoopRecords();

        processHypervergeRecords();
    }

    private void processZoopRecords() {

        List<String> records =
                livePicJdbcRepository.fetchNextZoopLivePicBatch();

        if (records.isEmpty()) {
            return;
        }

        log.info("Picked {} Zoop record(s).", records.size());

        records.forEach(this::processRecord);
    }

    private void processHypervergeRecords() {

        List<String> records =
                livePicJdbcRepository.fetchNextHypervergeLivePicBatch();

        if (records.isEmpty()) {
            return;
        }

        log.info("Picked {} HyperVerge record(s).", records.size());

        records.forEach(this::processRecord);
    }


    private void processRecord(String record) {

        log.info("Record : {}", record);
        TrustingSocialSelfieScoreAudit tsAudit = new TrustingSocialSelfieScoreAudit();

        try {

            JsonNode root = objectMapper.readTree(record);

            String uid = root.path("uid").asText();
            Long livePicCompletedId = root.path("id").asLong();
            String livePicProcessedBy = root.path("req_for").asText();
            String kycType = root.path("kyc_type").asText();
            String vendorName = root.path("vendor_name").asText();
            String relativePath = root.path("zoop_resp_json_path").asText();
            String createdDateStr = root.path("created_date").asText();

            LocalDateTime livePicCompletedDate =
                    LocalDateTime.parse(createdDateStr, DB_FORMATTER);

            tsAudit.setCreatedAt(LocalDateTime.now());
            tsAudit.setCreatedBy(LIVE_PICTURE_SCHEDULAR);
            tsAudit.setUId(uid);
            tsAudit.setLivePicCompletedId(livePicCompletedId);
            tsAudit.setLivePicProcessedBy(livePicProcessedBy);
            tsAudit.setKycType(kycType);
            tsAudit.setIsBillable("Y".equalsIgnoreCase(root.path("is_billable").asText()));
            tsAudit.setLivePicScore(root.path("match_score").asDouble());
            tsAudit.setLivePicPath(root.path("zoop_resp_json_path").asText());
            tsAudit.setLivePicPerformedAt(root.path("response_received_timestamp").asText());
            tsAudit.setLivePicDbJson(record);
            tsAudit.setLivePicJsonProcessed("P");
            tsAudit.setLivePicCompletedDate(livePicCompletedDate);

            if(vendorName.equalsIgnoreCase("ZOOP"))
                tsAudit.setLivePicVendorEnum(LivePicVendorEnum.ZOOP);
            else if(vendorName.equalsIgnoreCase("HYPERVERGE"))
                tsAudit.setLivePicVendorEnum(LivePicVendorEnum.HYPERVERGE);

            Path filePath = Path.of(DEV_BASE_PATH + relativePath);

            log.info("Processing uid={}, file={}", uid, filePath);

            if (!Files.exists(filePath)) {
                tsAudit.setLivePicJsonProcessed("E");
                tsAudit.setLivePicJsonProcessedError("File not found : " + filePath);

                tsSelfieScoreAuditRepository.save(tsAudit);

                log.warn("File not found for uid={} : {}", uid, filePath);
                return;
            }

            String livePicBase64 = extractLivePic(filePath);

            if (livePicBase64 == null || livePicBase64.isBlank()) {

                tsAudit.setLivePicJsonProcessed("E");
                tsAudit.setLivePicJsonProcessedError("Live picture not found in request json.");

                tsSelfieScoreAuditRepository.save(tsAudit);

                log.warn("Live picture not found for uid={}", uid);
                return;
            }

            log.info("Live picture extracted successfully for uid={}", uid);

            tsSelfieScoreAuditRepository.save(tsAudit);


        } catch (Exception ex) {

            tsAudit.setLivePicJsonProcessed("E");
            tsAudit.setLivePicJsonProcessedError(ex.getMessage());
            log.error("FULL EXCEPTION STACK:", ex);

            tsSelfieScoreAuditRepository.save(tsAudit);

            log.error("Failed to process record : {}", record, ex);
        }
    }

    private String extractLivePic(Path filePath) throws IOException {

        String fileContent = Files.readString(filePath);

        Matcher matcher = REQUEST_PATTERN.matcher(fileContent);
        System.out.println("matcher"+matcher);
        if (!matcher.find()) {
            return null;
        }

        JsonNode requestNode = objectMapper.readTree(matcher.group(1));

        return requestNode.path("livepic").asText(null);
    }

    @Scheduled(cron = "0 */1 * * * *")
    private void tsApiCallToGetImageId() {

        if (!isImageIdCronEnabled) {
            log.debug("Image Id pull cron Scheduler disabled, skipping");
            return;
        }

        List<TrustingSocialSelfieScoreAudit> tsImageIdPendingRecords = tsSelfieScoreAuditRepository.findLivePicPendingRecords("P", batchSize);


        if (tsImageIdPendingRecords.isEmpty()) {
            log.info("No pending records found.");
            return;
        }

        for (TrustingSocialSelfieScoreAudit record : tsImageIdPendingRecords) {

            log.info("Record: {}", record);
            try {
//                trustingSocialApiClient.getImageId(record);
            } catch (Exception e) {
                log.error("Image Id generation failed processing uid={}", record.getUId(), e);
//                record.setImageIdStatus("FAILED");
//                record.setImageIdError(e.getMessage());
            }
        }


//        String url = apiBaseUrl + UPLOAD_AND_SCORE_PATH;
//        log.info("Scheduler: calling {} for uid={}", url, record.getUid());
//
//        Map<String, String> requestBody = new HashMap<>();
//        requestBody.put("base64Image", record.getImageBase64());
//        requestBody.put("fileName", record.getUid() + ".jpg");
//        requestBody.put("label", label);
//
//        String requestJson = null;
//        try {
//            requestJson = objectMapper.writeValueAsString(requestBody);
//        } catch (Exception ignored) {}
//
//        LivePictureScoreLog scoreLog = new LivePictureScoreLog();
//        scoreLog.setUid(record.getUid());
//        scoreLog.setRequestJson(requestJson);
//        scoreLog.setRequestStartTime(now());
//        scoreLog.setStatus("PROCESSING");
//        visionScoreLogRepository.save(scoreLog);
//
//        try {
//            HttpHeaders headers = new HttpHeaders();
//            headers.setContentType(MediaType.APPLICATION_JSON);
//
//            ResponseEntity<String> response = restTemplate.postForEntity(
//                    url, new HttpEntity<>(requestBody, headers), String.class);
//
//            Integer visionScore = parseVisionScore(response.getBody());
//
//            record.setVisionScore(visionScore);
//            record.setStatus("COMPLETED");
//            livePictureExtractRepository.save(record);
//
//            scoreLog.setResponseCode(response.getStatusCode().value());
//            scoreLog.setResponseJson(response.getBody());
//            scoreLog.setResponseReceivedTime(now());
//            scoreLog.setVisionScore(visionScore);
//            scoreLog.setStatus("COMPLETED");
//            scoreLog.setRecordUpdateTime(now());
//            visionScoreLogRepository.save(scoreLog);
//
//            log.info("Scheduler: completed uid={} vision_score={}", record.getUid(), visionScore);
//
//        } catch (HttpStatusCodeException e) {
//            log.error("Scheduler: HTTP error uid={} status={} - {}", record.getUid(), e.getStatusCode().value(), e.getMessage());
//
//            record.setStatus("FAILED");
//            livePictureExtractRepository.save(record);
//
//            scoreLog.setResponseCode(e.getStatusCode().value());
//            scoreLog.setResponseJson(e.getResponseBodyAsString());
//            scoreLog.setResponseReceivedTime(now());
//            scoreLog.setStatus("FAILED");
//            scoreLog.setRecordUpdateTime(now());
//            visionScoreLogRepository.save(scoreLog);
//
//        } catch (Exception e) {
//            log.error("Scheduler: failed uid={} - {}", record.getUid(), e.getMessage());
//
//            record.setStatus("FAILED");
//            livePictureExtractRepository.save(record);
//
//            scoreLog.setStatus("FAILED");
//            scoreLog.setRecordUpdateTime(now());
//            visionScoreLogRepository.save(scoreLog);
//        }
    }

//    @Scheduled(cron = "${scheduler.ts-selfie-score-api.cron}")
//    private void tsApiCallToGetSelfieScore(){
//
//        if (!isSelfieScoreCronEnabled) {
//            log.debug("Selfie score cron Scheduler disabled, skipping");
//            return;
//        }
//
//        List<TrustingSocialSelfieScoreAudit> tsScorePendingRecords = tsSelfieScoreAuditRepository.findImageIdPendingRecords("P", batchSize);
//
//
//        if (tsScorePendingRecords.isEmpty()) {
//            log.info("No pending records found.");
//            return;
//        }
//
//        for (TrustingSocialSelfieScoreAudit record : tsScorePendingRecords) {
//
//            log.info("Record: {}", record);
//            try {
//                trustingSocialApiClient.getScoreByImageId(record);
//            } catch (Exception e) {
//                log.error("Image Id generation failed processing uid={}", record.getUId(), e);
////                record.setImageIdStatus("FAILED");
////                record.setImageIdError(e.getMessage());
//            }
//        }
//
//    }


    @Scheduled(cron = "0 */1 * * * *")
    private void schedularForTheVisionScore() {
        if (!isSelfieScoreCronEnabled) {
            log.debug("Selfie score cron Scheduler disabled, skipping");
            return;
        }
        List<TrustingSocialSelfieScoreAudit> records = tsSelfieScoreAuditRepository.findVisionScorePendingRecords(batchSize);
        if (records.isEmpty()) {
            log.info("No pending records found for the finding the vision score.");
            return;
        }
        records.forEach(this::processVisionScoreRecord);
    }

   private void processVisionScoreRecord(TrustingSocialSelfieScoreAudit record) {
       String requestJson = "{}";
       String uid = record.getUId();
       try {
        String relativePath = record.getLivePicPath();

        if (relativePath == null || relativePath.isBlank()) {
            log.warn("Live pic path is empty for uid={}", uid);
            updateVisionScoreFailure(record, "Live pic path is empty", null,requestJson);
            return;
        }

//        Path filePath = Path.of(DEV_BASE_PATH + relativePath);
        Path filePath = Path.of(relativePath);
//        Path filePath = Path.of("D:\\LivePic\\26030013745_C-lndt_3de38a69c906463b82c9de0f2494222f-SFDC-1773032818245.json");

        if (!Files.exists(filePath)) {
            log.warn("Json file not found for uid={}", uid);
            updateVisionScoreFailure(record, "Json file not found", null,requestJson);
            return;
        }

        String livePicBase64 = extractLivePic(filePath);
        if (livePicBase64 == null || livePicBase64.isBlank()) {
            log.warn("Live picture data missing in JSON file for uid={}, path={}",
                    uid,
                    relativePath);
            updateVisionScoreFailure(record, "Live picture not found in json", null,requestJson);
            return;
        }
        Map<String, Object> requestPayload = Map.of(
                "images",
                List.of(
                        Map.of("base64", livePicBase64)
                ),
                "selfie_type",
                selfieType
        );
        requestJson = objectMapper.writeValueAsString(requestPayload);

        JsonNode response = visionScoreService.processVisionScore(livePicBase64);

        updateVisionScoreSuccess(record, response, requestJson);

    } catch (TrustVisionException ex) {
           log.error("Vision score service failed for uid={}, errorMessage={}",
                   uid,
                   ex.getMessage(),
                   ex);
           updateVisionScoreFailure(
                record,
                ex.getMessage(),
                ex.getErrorResponse(),
                requestJson
        );

    } catch (Exception ex) {
           log.error("Unexpected error while processing vision score for uid={}",
                   uid,
                   ex);
        updateVisionScoreFailure(
                record,
                ex.getMessage(),
                null,
                requestJson
        );
    }
   }

    private void incrementRetryCount(TrustingSocialSelfieScoreAudit record) {
        Integer retryCount = record.getVisionScoreRetryCount();
        record.setVisionScoreRetryCount(
                retryCount == null
                        ? 1
                        : retryCount + 1
        );
    }

    private void updateVisionScoreSuccess(TrustingSocialSelfieScoreAudit record, JsonNode response,String requestJson) {
        incrementRetryCount(record);
        record.setLivePicJsonProcessed("C");
        record.setVisionScoreRequestJson(requestJson);
        record.setVisionScoreRequestAt(LocalDateTime.now());
        record.setVisionScoreResponseJson(
                response.toString()
        );
        record.setVisionScoreResponseAt(
                LocalDateTime.now()
        );
        JsonNode score =
                response.path("data")
                        .path("persona_attributes")
                        .path("vision_score");
        if (!score.isMissingNode()) {
            record.setVisionScore(
                    score.asDouble()
            );
        }
        tsSelfieScoreAuditRepository.save(record);
    }

    private void updateVisionScoreFailure(TrustingSocialSelfieScoreAudit record, String errorMessage,
                                          String errorResponse,String requestJson
    ) {
        incrementRetryCount(record);
        record.setLivePicJsonProcessed("E");
        record.setVisionScoreRequestJson(requestJson);
        record.setVisionScoreRequestAt(LocalDateTime.now());
        record.setVisionScoreError(
                errorMessage
        );
        if(errorResponse != null) {
            record.setVisionScoreResponseJson(
                    errorResponse
            );
        }

        record.setVisionScoreResponseAt(
                LocalDateTime.now()
        );
        tsSelfieScoreAuditRepository.save(record);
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
