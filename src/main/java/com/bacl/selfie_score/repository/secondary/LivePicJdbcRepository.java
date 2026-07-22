package com.bacl.selfie_score.repository.secondary;

import com.bacl.selfie_score.entity.primary.TrustingSocialSelfieScoreAudit;
import com.bacl.selfie_score.enums.LivePicVendorEnum;
import com.bacl.selfie_score.repository.primary.TrustingSocialSelfieScoreAuditRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSetMetaData;
import java.sql.Types;
import java.util.*;

@Repository
@RequiredArgsConstructor
@Slf4j
public class LivePicJdbcRepository {

    private final ObjectMapper objectMapper;

    private final TrustingSocialSelfieScoreAuditRepository tsAuditRepository;
    @Qualifier("secondaryJdbcTemplate")
    private final JdbcTemplate jdbcTemplate;

    @Value("${scheduler.zoop-live-picture.zoop-live-pic-query}")
    private String zoopLivePicQuery;

    @Value("${scheduler.zoop-live-picture.hv-live-pic-query}")
    private String hvLivePicQuery;

    @Value("${scheduler.zoop-live-picture.batch-size}")
    private Integer batchSize;


    public List<String> fetchNextZoopLivePicBatch() {
        Optional<TrustingSocialSelfieScoreAudit> lastRecord =
                tsAuditRepository.findTopByLivePicVendorEnumOrderByLivePicCompletedIdDesc(
                        LivePicVendorEnum.ZOOP);

//        if (lastRecord.isEmpty()) {
//            log.error("No previous ZOOP record found in table. Skipping scheduler.");
//            return Collections.emptyList();
//        }

//        Long livePicCompletedId = lastRecord.get().getLivePicCompletedId();

        return fetchRecords(zoopLivePicQuery, 0l, batchSize);
    }

    public List<String> fetchNextHypervergeLivePicBatch() {
        Optional<TrustingSocialSelfieScoreAudit> lastRecord =
                tsAuditRepository.findTopByLivePicVendorEnumOrderByLivePicCompletedIdDesc(
                        LivePicVendorEnum.HYPERVERGE);

//        if (lastRecord.isEmpty()) {
//            log.error("No previous Hyperverge record found in table. Skipping scheduler.");
//            return Collections.emptyList();
//        }

//        Long livePicCompletedId = lastRecord.get().getLivePicCompletedId();

        return fetchRecords(hvLivePicQuery, 0l, batchSize);
    }

    private List<String> fetchRecords(String sqlQuery, Long livePicCompletedId, Integer batchSize) {

        return jdbcTemplate.query(
                sqlQuery,
                ps -> {
                    ps.setLong(1, livePicCompletedId);
                    ps.setInt(2, batchSize);
                },
                (rs, rowNum) -> {

                    ResultSetMetaData metaData = rs.getMetaData();
                    Map<String, Object> row = new LinkedHashMap<>();

                    for (int i = 1; i <= metaData.getColumnCount(); i++) {

                        Object value;

                        if (metaData.getColumnType(i) == Types.TIMESTAMP
                                || metaData.getColumnType(i) == Types.TIMESTAMP_WITH_TIMEZONE) {
                            value = rs.getString(i);
                        } else {
                            value = rs.getObject(i);
                        }

                        row.put(metaData.getColumnLabel(i), value);
                    }

                    try {
                        return objectMapper.writeValueAsString(row);
                    } catch (JsonProcessingException e) {
                        throw new RuntimeException("Failed to convert DB row to JSON.", e);
                    }
                });
    }

//    public List<String> fetchNextZoopLivePicBatch(int limit) {
//
//        String sql = """
//                SELECT *
//                FROM live_picture_qbs.kyc_pod_zoop_live_pht_resp_audit
//                WHERE live_pht_resp_status ='C' and sfdc_posting_status ='C'
//                ORDER BY ID DESC
//                LIMIT ?
//                """;
//
//        return jdbcTemplate.query(
//                sql,
//                ps -> ps.setInt(1, limit),
//                (rs, rowNum) -> {
//
//                    ResultSetMetaData metaData = rs.getMetaData();
//                    Map<String, Object> row = new LinkedHashMap<>();
//
//                    for (int i = 1; i <= metaData.getColumnCount(); i++) {
//                        Object value;
//
//                        if (metaData.getColumnType(i) == Types.TIMESTAMP
//                                || metaData.getColumnType(i) == Types.TIMESTAMP_WITH_TIMEZONE) {
//                            value = rs.getString(i);
//                        } else {
//                            value = rs.getObject(i);
//                        }
//
//                        row.put(metaData.getColumnLabel(i), value);                    }
//
//                    try {
//                        return objectMapper.writeValueAsString(row);
//                    } catch (JsonProcessingException e) {
//                        throw new RuntimeException(e);
//                    }
//                });
//    }
//
//    public List<String> fetchNextHypervergeLivePicBatch(int limit) {
//
//        String sql = """
//            SELECT *
//            FROM live_picture_qbs.kyc_pod_hyperverge_live_pht_resp_audit
//            WHERE live_pht_resp_status = 'C'
//              AND sfdc_posting_status = 'C'
//            ORDER BY id DESC
//            LIMIT ?
//            """;
//
//        return jdbcTemplate.query(
//                sql,
//                ps -> ps.setInt(1, limit),
//                (rs, rowNum) -> {
//
//                    ResultSetMetaData metaData = rs.getMetaData();
//                    Map<String, Object> row = new LinkedHashMap<>();
//
//                    for (int i = 1; i <= metaData.getColumnCount(); i++) {
//
//                        Object value;
//
//                        if (metaData.getColumnType(i) == Types.TIMESTAMP
//                                || metaData.getColumnType(i) == Types.TIMESTAMP_WITH_TIMEZONE) {
//                            value = rs.getString(i);
//                        } else {
//                            value = rs.getObject(i);
//                        }
//
//                        row.put(metaData.getColumnLabel(i), value);
//                    }
//
//                    try {
//                        return objectMapper.writeValueAsString(row);
//                    } catch (JsonProcessingException e) {
//                        throw new RuntimeException(e);
//                    }
//                });
//    }
}
