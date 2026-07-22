package com.bacl.selfie_score.entity.primary;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Data
@Table(name = "trusting_social_cron_audit")
public class SchedulerAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Name of scheduler/job
    @Column(name = "job_name", nullable = false)
    private String jobName;

    @Column(name = "status")
    private String status; //success, failed

    @Column(name= "lastLivePicFetchTime")
    private LocalDateTime lastLivePicFetchTime; // it should always creation date live pic in live pic table-qbs

    @Column(name = "records_fetched")
    private Integer recordsFetched;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;
}
