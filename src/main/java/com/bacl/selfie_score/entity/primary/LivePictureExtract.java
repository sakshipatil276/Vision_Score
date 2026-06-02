package com.bacl.selfie_score.entity.primary;

import jakarta.persistence.*;
import lombok.Data;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

@Entity
@Table(name = "live_picture_extract")
@Data
public class LivePictureExtract {

    private static final ZoneId            IST = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "uid")
    private String uid;

    @Column(name = "image_base64", columnDefinition = "LONGTEXT")
    private String imageBase64;

    @Column(name = "vision_score")
    private Integer visionScore;

    @Column(name = "status")
    private String status;

    @Column(name = "source_record_id")
    private Long sourceRecordId;

    @Column(name = "data_extraction_at")
    private String dataExtractionAt;

    @PrePersist
    public void prePersist() {
        if (dataExtractionAt == null) dataExtractionAt = ZonedDateTime.now(IST).format(FMT);
    }
}
