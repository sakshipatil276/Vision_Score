package com.bacl.selfie_score.exception;

public class TrustVisionException extends RuntimeException {

    private String errorResponse;

    public TrustVisionException(String message) {
        super(message);
    }


    public TrustVisionException(String message, Throwable cause) {
        super(message, cause);
    }


    public TrustVisionException(String message, String errorResponse) {
        super(message);
        this.errorResponse = errorResponse;
    }


    public TrustVisionException(
            String message,
            String errorResponse,
            Throwable cause
    ) {
        super(message, cause);
        this.errorResponse = errorResponse;
    }


    public String getErrorResponse() {
        return errorResponse;
    }
}