package com.bacl.selfie_score.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

@Data
public class VisionScoreRequest {

    private List<ImageRequest> images;
    @JsonProperty("selfie_type")
    private String selfieType;


    @Data
    public static class ImageRequest {
        private String base64;
    }
}