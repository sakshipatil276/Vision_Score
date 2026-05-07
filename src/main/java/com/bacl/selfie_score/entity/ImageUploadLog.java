package com.bacl.selfie_score.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

@Entity
@Table(name = "image_upload")
@Data
public class ImageUploadLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String imageName;

    @Column(columnDefinition = "TEXT")
    private String requestBody;

    private Integer responseCode;

    @Column(columnDefinition = "TEXT")
    private String responseBody;

    private LocalDateTime createdAt;
    private LocalDateTime modifiedAt;
}
