//package com.bacl.selfie_score.controller;
//
//import com.bacl.selfie_score.model.request.ImageUploadRequest;
//import com.bacl.selfie_score.model.response.SelfieScoreResponse;
//import com.bacl.selfie_score.service.LivePictureExtractService;
//import com.bacl.selfie_score.service.TrustingSocialApiClient;
//import jakarta.validation.Valid;
//import lombok.RequiredArgsConstructor;
//import lombok.extern.slf4j.Slf4j;
//import org.springframework.http.ResponseEntity;
//import org.springframework.web.bind.annotation.*;
//import org.springframework.web.multipart.MultipartFile;
//
//import java.util.Base64;
//import java.util.Map;
//
//@RestController
//@RequestMapping("/api/selfie-score")
//@RequiredArgsConstructor
//@Slf4j
//public class SelfieScoreController {
//
//    private final TrustingSocialApiClient trustingSocialApiClient;
//    private final LivePictureExtractService livePictureExtractService;
//
//    // -------------------------------------------------------------------------
//    // Step-by-step endpoints (kept for backward compatibility)
//    // -------------------------------------------------------------------------
//
//    @PostMapping("/upload")
//    public ResponseEntity<String> uploadImage(@RequestParam("file") MultipartFile file,
//                                              @RequestParam(value = "label", defaultValue = "portrait") String label) {
//        try {
//            if (file.isEmpty()) {
//                return ResponseEntity.badRequest().body("File is required.");
//            }
//            log.info("Uploading image: {} with label: {}", file.getOriginalFilename(), label);
////            String result = trustingSocialApiClient.getImageId(file.getBytes(), file.getOriginalFilename(), label);
//            return ResponseEntity.ok("result");
//        } catch (Exception e) {
//            log.error("Error uploading image to Trusting Social", e);
//            return ResponseEntity.internalServerError().body("Error uploading image: " + e.getMessage());
//        }
//    }
//
//    /**
//     * Upload via Base64 JSON payload (single step — no score).
//     *
//     * POST /api/selfie-score/upload/base64
//     * {
//     *   "base64Image": "<base64 string>",
//     *   "fileName":    "photo.jpg",    // optional, default: image.jpg
//     *   "label":       "portrait"      // optional, default: portrait
//     * }
//     */
//    @PostMapping("/upload/base64")
//    public ResponseEntity<String> uploadImageBase64(@Valid @RequestBody ImageUploadRequest request) {
//        try {
//            byte[] imageBytes = decodeBase64(request.getBase64Image());
//            if (imageBytes == null) {
//                return ResponseEntity.badRequest().body("Invalid Base64 string.");
//            }
//            log.info("Uploading base64 image: {} with label: {}", request.getFileName(), request.getLabel());
//            String result = trustingSocialApiClient.uploadImage(imageBytes, request.getFileName(), request.getLabel());
//            return ResponseEntity.ok(result);
//        } catch (Exception e) {
//            log.error("Error uploading base64 image to Trusting Social", e);
//            return ResponseEntity.internalServerError().body("Error uploading image: " + e.getMessage());
//        }
//    }
//
//    @PostMapping("/process")
//    public ResponseEntity<String> processImageById(@RequestBody Map<String, String> payload) {
//        String id = payload.get("id");
//        if (id == null || id.isEmpty()) {
//            return ResponseEntity.badRequest().body("Image 'id' is required in the request body.");
//        }
//        try {
//            log.info("Processing image with ID: {}", id);
//            String result = trustingSocialApiClient.getVisionScoreByImageId(id);
//            return ResponseEntity.ok(result);
//        } catch (Exception e) {
//            log.error("Error processing image ID: {}", id, e);
//            return ResponseEntity.internalServerError().body("Error processing image: " + e.getMessage());
//        }
//    }
//
//    // -------------------------------------------------------------------------
//    // Combined endpoints: upload + score in a single call
//    // -------------------------------------------------------------------------
//
//    /**
//     * Upload a multipart image and immediately get its vision score.
//     *
//     * POST /api/selfie-score/upload-and-score
//     * Content-Type: multipart/form-data
//     *
//     * Response:
//     * {
//     *   "uploadResponse":      { ...raw upload API response... },
//     *   "imageId":             "abc123",
//     *   "visionScoreResponse": { ...raw vision score API response... }
//     * }
//     */
////    @PostMapping("/upload-and-score")
////    public ResponseEntity<?> uploadAndScore(@RequestParam("file") MultipartFile file,
////                                            @RequestParam(value = "label", defaultValue = "portrait") String label) {
////        try {
////            if (file.isEmpty()) {
////                return ResponseEntity.badRequest().body("File is required.");
////            }
////            log.info("Combined upload-and-score for file: {} with label: {}", file.getOriginalFilename(), label);
////            SelfieScoreResponse result = trustingSocialApiClient.uploadAndScore(
////                    file.getBytes(), file.getOriginalFilename(), label);
////            return ResponseEntity.ok(result);
////        } catch (Exception e) {
////            log.error("Error in combined upload-and-score", e);
////            return ResponseEntity.internalServerError().body("Error: " + e.getMessage());
////        }
////    }
//
//    /**
//     * Upload a Base64 image and immediately get its vision score.
//     *
//     * POST /api/selfie-score/upload-and-score/base64
//     * Content-Type: application/json
//     *
//     * Request:
//     * {
//     *   "base64Image": "<base64 string>",
//     *   "fileName":    "photo.jpg",    // optional
//     *   "label":       "portrait"      // optional
//     * }
//     *
//     * Response:
//     * {
//     *   "uploadResponse":      { ...raw upload API response... },
//     *   "imageId":             "abc123",
//     *   "visionScoreResponse": { ...raw vision score API response... }
//     * }
//     */
////    @PostMapping("/upload-and-score/base64")
////    public ResponseEntity<?> uploadAndScoreBase64(@Valid @RequestBody ImageUploadRequest request) {
////        try {
////            byte[] imageBytes = decodeBase64(request.getBase64Image());
////            if (imageBytes == null) {
////                return ResponseEntity.badRequest().body("Invalid Base64 string.");
////            }
////            log.info("Combined upload-and-score (base64) for file: {} with label: {}", request.getFileName(), request.getLabel());
////            SelfieScoreResponse result = trustingSocialApiClient.uploadAndScore(
////                    imageBytes, request.getFileName(), request.getLabel());
////            return ResponseEntity.ok(result);
////        } catch (Exception e) {
////            log.error("Error in combined upload-and-score (base64)", e);
////            return ResponseEntity.internalServerError().body("Error: " + e.getMessage());
////        }
////    }
//
//    // -------------------------------------------------------------------------
//    // Extract PENDING live picture records
//    // -------------------------------------------------------------------------
//
//    @PostMapping("/extract-pending")
//    public ResponseEntity<?> extractPendingRecords() {
//        try {
//            int count = livePictureExtractService.extractPendingRecords();
//            return ResponseEntity.ok("Extracted and saved " + count + " record(s) to live_picture_extract.");
//        } catch (Exception e) {
//            log.error("Error extracting pending live picture records", e);
//            return ResponseEntity.internalServerError().body("Error: " + e.getMessage());
//        }
//    }
//
//    // -------------------------------------------------------------------------
//    // Shared helpers
//    // -------------------------------------------------------------------------
//
//    /**
//     * Decodes a Base64 string, stripping any data-URI prefix first.
//     * Returns null if the string is not valid Base64.
//     */
//    private byte[] decodeBase64(String raw) {
//        if (raw == null) return null;
//        if (raw.contains(",")) {
//            raw = raw.substring(raw.indexOf(',') + 1);
//        }
//        try {
//            return Base64.getDecoder().decode(raw.trim());
//        } catch (IllegalArgumentException e) {
//            log.warn("Invalid Base64 input: {}", e.getMessage());
//            return null;
//        }
//    }
//}