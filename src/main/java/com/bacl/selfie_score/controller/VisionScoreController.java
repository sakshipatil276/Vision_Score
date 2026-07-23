package com.bacl.selfie_score.controller;

import com.bacl.selfie_score.dto.VisionScoreRequest;
import com.bacl.selfie_score.service.VisionScoreService;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.ObjectMapper;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class VisionScoreController {

    private final VisionScoreService visionScoreService;

    @PostMapping("/vision-score")
    public ResponseEntity<String> getVisionScore(
            @RequestBody VisionScoreRequest request
    ) {
        JsonNode response =
                visionScoreService.processVisionScore(request);

        return ResponseEntity.ok(
                response.toPrettyString()
        );
    }
}