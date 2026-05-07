package com.bacl.selfie_score.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

@Entity
@Table(name = "vision_score")
@Data
public class VisionScoreLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String imageId;

    @Column(columnDefinition = "TEXT")
    private String requestBody;

    private Integer responseCode;

    @Column(columnDefinition = "TEXT")
    private String responseBody;

    private LocalDateTime createdAt;
    private LocalDateTime modifiedAt;
}
