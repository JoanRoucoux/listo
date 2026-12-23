package com.roucoux.listo.domain.exception.business;

public class StoreLimitException extends BusinessException {
    public StoreLimitException() {
        super("store-limit", "A household has 20 stores at most");
    }
}
