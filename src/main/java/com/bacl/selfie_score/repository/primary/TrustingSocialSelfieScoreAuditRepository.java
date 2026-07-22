package com.bacl.selfie_score.repository.primary;

import com.bacl.selfie_score.entity.primary.TrustingSocialSelfieScoreAudit;
import com.bacl.selfie_score.enums.LivePicVendorEnum;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TrustingSocialSelfieScoreAuditRepository
        extends JpaRepository<TrustingSocialSelfieScoreAudit, Long> {


    @Query(value = """
            SELECT *
            FROM trusting_social_selfie_score_audit
            WHERE live_pic_json_processed = :status
              AND live_pic_path IS NOT NULL
            ORDER BY id ASC
            LIMIT :limit
            """, nativeQuery = true)
    List<TrustingSocialSelfieScoreAudit> findLivePicPendingRecords(
            @Param("status") String status,
            @Param("limit") int limit);

    @Query(value = """
            SELECT *
            FROM trusting_social_selfie_score_audit
            WHERE image_id_processed = :status
              AND image_id IS NOT NULL
            ORDER BY id ASC
            LIMIT :limit
            """, nativeQuery = true)
    List<TrustingSocialSelfieScoreAudit> findImageIdPendingRecords(
            @Param("status") String status,
            @Param("limit") int limit);

    Optional<TrustingSocialSelfieScoreAudit> findTopByLivePicVendorEnumOrderByLivePicCompletedIdDesc(LivePicVendorEnum livePicVendorEnum);}