package com.bacl.selfie_score.controller;

import com.bacl.selfie_score.service.TrustingSocialApiClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/selfie-score")
@RequiredArgsConstructor
@Slf4j
public class SelfieScoreController {

    private final TrustingSocialApiClient trustingSocialApiClient;


    @PostMapping("/upload")
    public ResponseEntity<String> uploadImage(@RequestParam("file") MultipartFile file,
                                              @RequestParam(value = "label", defaultValue = "portrait") String label) {
        try {
            if (file.isEmpty()) {
                return ResponseEntity.badRequest().body("File is required.");
            }
 
            log.info("Uploading image: {} with label: {}", file.getOriginalFilename(), label);
            String result = trustingSocialApiClient.uploadImage(file.getBytes(), file.getOriginalFilename(), label);
            
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("Error uploading image to Trusting Social", e);
            return ResponseEntity.internalServerError().body("Error uploading image: " + e.getMessage());
        }
    }

    @PostMapping("/process")
    public ResponseEntity<String> processImageById(@RequestBody Map<String, String> payload) {
        String id = payload.get("id");
        if (id == null || id.isEmpty()) {
            return ResponseEntity.badRequest().body("Image 'id' is required in the request body.");
        }
        
        try {
            log.info("Processing image with ID: {}", id);
            String result = trustingSocialApiClient.getVisionScoreById(id);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("Error processing image ID: {}", id, e);
            return ResponseEntity.internalServerError().body("Error processing image: " + e.getMessage());
        }
    }
}
