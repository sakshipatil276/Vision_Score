package com.bacl.selfie_score.repository.primary;

import com.bacl.selfie_score.entity.primary.LivePictureExtract;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface LivePictureExtractRepository extends JpaRepository<LivePictureExtract, Long> {

    boolean existsByUid(String uid);
}
