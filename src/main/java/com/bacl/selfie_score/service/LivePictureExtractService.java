package com.bacl.selfie_score.service;

import com.bacl.selfie_score.entity.primary.LivePictureExtract;
import com.bacl.selfie_score.entity.secondary.LivePictureRecord;
import com.bacl.selfie_score.repository.primary.LivePictureExtractRepository;
import com.bacl.selfie_score.repository.secondary.LivePictureRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@Slf4j
@RequiredArgsConstructor
public class LivePictureExtractService {

    private static final Pattern UID_PATTERN        = Pattern.compile("UID\\s*-\\s*(\\S+)");
    private static final Pattern IMAGE_BASE64_PATTERN = Pattern.compile("Image Base64\\s*-\\s*(.+)");

    private final LivePictureRecordRepository  livePictureRecordRepository;
    private final LivePictureExtractRepository livePictureExtractRepository;

    @Transactional("primaryTransactionManager")
    public int extractPendingRecords() {
        List<LivePictureRecord> pendingRecords =
                livePictureRecordRepository.findAllByVisionScoreStatus("PENDING");

        log.info("Found {} PENDING records in live_picture_api_c", pendingRecords.size());

        int saved = 0;
        for (LivePictureRecord record : pendingRecords) {
            String responseJson = record.getResponseJson();
            if (responseJson == null || responseJson.isBlank()) {
                log.warn("Skipping record id={} — Response_JSON__c is empty", record.getId());
                continue;
            }

            String uid         = extractUid(responseJson);
            String imageBase64 = extractImageBase64(responseJson);

            if (uid == null || imageBase64 == null) {
                log.warn("Skipping record id={} — could not extract UID or Image Base64", record.getId());
                continue;
            }

            if (livePictureExtractRepository.existsByUid(uid)) {
                log.info("Skipping record id={} — UID {} already extracted", record.getId(), uid);
                continue;
            }

            LivePictureExtract extract = new LivePictureExtract();
            extract.setUid(uid);
            extract.setImageBase64(imageBase64);
            extract.setStatus("PENDING");
            extract.setSourceRecordId(record.getId());

            livePictureExtractRepository.save(extract);
            saved++;
            log.info("Saved extract for UID={} from source record id={}", uid, record.getId());
        }

        log.info("Extraction complete — saved {} new records to live_picture_extract", saved);
        return saved;
    }

    private String extractUid(String responseJson) {
        Matcher m = UID_PATTERN.matcher(responseJson);
        return m.find() ? m.group(1).trim() : null;
    }

    private String extractImageBase64(String responseJson) {
        Matcher m = IMAGE_BASE64_PATTERN.matcher(responseJson);
        return m.find() ? m.group(1).trim() : null;
    }
}
