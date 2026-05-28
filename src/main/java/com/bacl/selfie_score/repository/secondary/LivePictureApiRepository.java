package com.bacl.selfie_score.repository.secondary;

import com.bacl.selfie_score.entity.secondary.LivePictureApiLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface LivePictureApiRepository extends JpaRepository<LivePictureApiLog, Long> {
}