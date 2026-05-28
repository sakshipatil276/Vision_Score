package com.bacl.selfie_score.entity.secondary;

import jakarta.persistence.*;
import lombok.Data;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

@Entity
@Table(name = "live_picture_api_c")
@Data
public class LivePictureRecord {

    private static final ZoneId            IST = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "Id")
    private Long id;

    @Column(name = "CreatedDate")
    private String createdDate;

    @Column(name = "LastModifiedDate")
    private String lastModifiedDate;

    @Column(name = "KYCMode__c")
    private String kycMode;

    @Column(name = "Opportunity__c")
    private String opportunity;

    @Column(name = "Request_JSON__c", columnDefinition = "LONGTEXT")
    private String requestJson;

    @Column(name = "Response_JSON__c", columnDefinition = "LONGTEXT")
    private String responseJson;

    @Column(name = "Status__c")
    private String status;

    @Column(name = "LivPic_Collected_By__c")
    private String livPicCollectedBy;

    @Column(name = "Vision_Score_Status")
    private String visionScoreStatus;

    @PrePersist
    public void prePersist() {
        String now = ZonedDateTime.now(IST).format(FMT);
        if (createdDate == null)      createdDate      = now;
        if (lastModifiedDate == null) lastModifiedDate = now;
    }

    @PreUpdate
    public void preUpdate() {
        lastModifiedDate = ZonedDateTime.now(IST).format(FMT);
    }
}