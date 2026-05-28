package com.bacl.selfie_score.model.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class LivePictureRequest {

    @NotBlank(message = "opportunity is required")
    private String opportunity;

    private String kycMode;

    private String livPicCollectedBy;

    // Base64 image — used for upload-and-score flow
    @NotBlank(message = "base64Image is required")
    private String base64Image;

    private String fileName = "image.jpg";

    private String label = "portrait";
}