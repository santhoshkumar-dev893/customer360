package com.c360.security;

import org.springframework.http.HttpStatus;

/** A request the API refuses: 401 (who are you?), 403 (not allowed) or 429 (too often). */
public class ApiAccessException extends RuntimeException {
    private final HttpStatus status;

    public ApiAccessException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus status() { return status; }

    public static ApiAccessException unauthorized(String m) { return new ApiAccessException(HttpStatus.UNAUTHORIZED, m); }
    public static ApiAccessException forbidden(String m) { return new ApiAccessException(HttpStatus.FORBIDDEN, m); }
    public static ApiAccessException tooMany(String m) { return new ApiAccessException(HttpStatus.TOO_MANY_REQUESTS, m); }
}
