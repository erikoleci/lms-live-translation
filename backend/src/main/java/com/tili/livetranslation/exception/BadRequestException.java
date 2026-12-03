package com.tili.livetranslation.exception;

/** Invalid input that passed bean validation (mapped to HTTP 400). */
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) {
        super(message);
    }
}
