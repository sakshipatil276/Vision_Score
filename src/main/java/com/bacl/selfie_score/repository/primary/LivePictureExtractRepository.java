package com.bacl.selfie_score.repository.primary;

import com.bacl.selfie_score.entity.primary.LivePictureExtract;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LivePictureExtractRepository extends JpaRepository<LivePictureExtract, Long> {

    boolean existsByUid(String uid);

    List<LivePictureExtract> findByStatusOrderByIdAsc(String status, Pageable pageable);
}
