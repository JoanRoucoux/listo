package com.roucoux.listo.domain.exception.business;

public abstract class BusinessException extends RuntimeException {
    private final String code;

    protected BusinessException(String message) {
        this(null, message);
    }

    protected BusinessException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
