package com.bacl.selfie_score.dto;

import lombok.Data;
import java.util.List;

@Data
public class VisionScoreRequest {

    private List<ImageRequest> images;

    private String selfie_type;


    @Data
    public static class ImageRequest {

        private String base64;

    }
}