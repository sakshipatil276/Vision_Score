package com.bacl.selfie_score.repository.primary;

import com.bacl.selfie_score.entity.primary.VisionScoreLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface VisionScoreRepository extends JpaRepository<VisionScoreLog, Long> {
}