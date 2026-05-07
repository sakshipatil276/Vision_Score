package com.bacl.selfie_score.repository;

import com.bacl.selfie_score.entity.ImageUploadLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ImageUploadRepository extends JpaRepository<ImageUploadLog, Long> {
}
