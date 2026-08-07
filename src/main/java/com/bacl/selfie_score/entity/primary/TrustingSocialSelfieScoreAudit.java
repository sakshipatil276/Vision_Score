package com.bacl.selfie_score.entity.primary;

import com.bacl.selfie_score.enums.LivePicVendorEnum;
import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

@Entity
@Data
@Table(name = "trusting_social_selfie_score_audit")
public class TrustingSocialSelfieScoreAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "created_by", updatable = false)
    private String createdBy;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_by")
    private String updatedBy;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "is_billable")
    private Boolean isBillable = true;

    @Column(name = "live_pic_completed_date")
    private LocalDateTime livePicCompletedDate;

    @Column(name = "live_pic_completed_id")
    private Long livePicCompletedId;

    @Column(name = "customer_type")
    private String customerType; // CO_APP, APP

    @Column(name = "live_pic_processed_by")
    private String livePicProcessedBy; //CSM, END_USER

    @Column(name = "uid")
    private String uId; // which returns the secondary database row which contains the Uid column so we have to store this here

    @Column(name = "kyc_type")
    private String kycType; //Physical, DIGITAL

    @Column(name = "live_pic_performed_at", updatable = false)
    private String livePicPerformedAt; // table, each row record

    @Column(name = "live_pic_score")
    private double livePicScore; // which returns the secondary database row which contains the Uid column so we have to store this here

    @Column(name = "live_pic_path")
    private String livePicPath;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "live_pic_db_json", columnDefinition = "LONGTEXT")
    private String livePicDbJson;

    @Column(name = "live_pic_json_processed")
    private String livePicJsonProcessed;  //C, P, E

    @Column(name = "live_pic_json_processed_error", columnDefinition = "LONGTEXT")
    private String livePicJsonProcessedError;


    @Enumerated(EnumType.STRING)
    @Column(name = "live_pic_vendor")
    private LivePicVendorEnum livePicVendorEnum; //ZOOP. HYPERVERGE

//    @Column(name = "image_id", length = 255)
//    private String imageId;
//
//    @JdbcTypeCode(SqlTypes.JSON)
//    @Column(name = "image_id_request_json", columnDefinition = "LONGTEXT")
//    private String imageIdRequestJson;
//
//    @JdbcTypeCode(SqlTypes.JSON)
//    @Column(name = "image_id_response_json", columnDefinition = "LONGTEXT")
//    private String imageIdResponseJson;
//
//    @Column(name = "image_id_error", columnDefinition = "LONGTEXT")
//    private String imageIdError;
//
//    @Column(name = "image_id_request_at")
//    private LocalDateTime imageIdRequestAt;
//
//    @Column(name = "image_id_response_at")
//    private LocalDateTime imageIdResponseAt;
//
//    @Column(name = "image_id_processed")
//    private String imageIdProcessed; //C, P, E

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "vision_score_request_json", columnDefinition = "LONGTEXT")
    private String visionScoreRequestJson;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "vision_score_response_json", columnDefinition = "LONGTEXT")
    private String visionScoreResponseJson;

    @Column(name = "vision_score")
    private Double visionScore;

    @Column(name = "vision_score_request_at")
    private LocalDateTime visionScoreRequestAt;

    @Column(name = "vision_score_response_at")
    private LocalDateTime visionScoreResponseAt;

    @Column(name = "vision_score_error", columnDefinition = "LONGTEXT")
    private String visionScoreError;

    @Column(name = "vision_score_retry_count")
    private Integer visionScoreRetryCount = 0;}

