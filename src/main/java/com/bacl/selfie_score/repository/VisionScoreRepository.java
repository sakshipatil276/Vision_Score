package com.bacl.selfie_score.repository;

import com.bacl.selfie_score.entity.VisionScoreLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface VisionScoreRepository extends JpaRepository<VisionScoreLog, Long> {
}
