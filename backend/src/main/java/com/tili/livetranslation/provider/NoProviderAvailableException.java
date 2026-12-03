package com.tili.livetranslation.provider;

public class NoProviderAvailableException extends RuntimeException {
    public NoProviderAvailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
