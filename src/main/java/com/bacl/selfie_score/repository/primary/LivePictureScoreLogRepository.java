package com.bacl.selfie_score.repository.primary;

import com.bacl.selfie_score.entity.primary.LivePictureScoreLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface LivePictureScoreLogRepository extends JpaRepository<LivePictureScoreLog, Long> {
}
