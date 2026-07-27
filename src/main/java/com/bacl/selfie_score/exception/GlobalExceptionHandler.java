package com.bacl.selfie_score.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {


    @ExceptionHandler(TrustVisionException.class)
    public ResponseEntity<?> handleTrustVisionException(
            TrustVisionException exception
    ) {

        return ResponseEntity
                .status(HttpStatus.BAD_GATEWAY)
                .body(
                        Map.of(
                                "message",
                                exception.getMessage()
                        )
                );
    }
}