package com.bacl.selfie_score.model.request;

import lombok.Data;
import java.util.List;

@Data
public class VisionScoreRequest {
    private List<ImagePayload> images;

    @Data
    public static class ImagePayload {
        private String id;
    }
}
