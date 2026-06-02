package com.bacl.selfie_score.entity.primary;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Table(name = "vision_score_log")
@Data
public class LivePictureScoreLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "uid")
    private String uid;

    @Column(name = "request_json", columnDefinition = "LONGTEXT")
    private String requestJson;

    @Column(name = "response_json", columnDefinition = "LONGTEXT")
    private String responseJson;

    @Column(name = "request_start_time")
    private String requestStartTime;

    @Column(name = "response_received_time")
    private String responseReceivedTime;

    @Column(name = "record_update_time")
    private String recordUpdateTime;

    @Column(name = "response_code")
    private Integer responseCode;

    @Column(name = "status")
    private String status;

    @Column(name = "vision_score")
    private Integer visionScore;
}
