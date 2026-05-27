package com.bacl.selfie_score.model.response;

import com.fasterxml.jackson.annotation.JsonRawValue;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class SelfieScoreResponse {

    /** Raw JSON body returned by POST /v1/images */
    @JsonRawValue
    private String uploadResponse;

    /** Image ID extracted from the upload response, used to call vision score */
    private String imageId;

    /** Raw JSON body returned by POST /v1/vision_score */
    @JsonRawValue
    private String visionScoreResponse;
}