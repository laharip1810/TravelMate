package com.travelmate.exception;

import org.springframework.http.HttpStatus;

/** Raised when an optional external integration (such as Gemini AI) is not configured or not reachable. */
public class ServiceUnavailableException extends ApiException {
    public ServiceUnavailableException(String code, String message) {
        super(HttpStatus.SERVICE_UNAVAILABLE, code, message);
    }
}
