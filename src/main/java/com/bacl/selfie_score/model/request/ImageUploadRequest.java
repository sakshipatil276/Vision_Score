package com.bacl.selfie_score.model.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ImageUploadRequest {

    @NotBlank(message = "base64Image is required")
    private String base64Image;

    private String fileName = "image.jpg";

    private String label = "portrait";
}