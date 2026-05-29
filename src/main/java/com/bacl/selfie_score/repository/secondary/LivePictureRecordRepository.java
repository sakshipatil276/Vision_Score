package com.bacl.selfie_score.repository.secondary;

import com.bacl.selfie_score.entity.secondary.LivePictureRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LivePictureRecordRepository extends JpaRepository<LivePictureRecord, Long> {

    List<LivePictureRecord> findAllByVisionScoreStatus(String visionScoreStatus);
}
