package com.roucoux.listo.domain.exception.business;

public class LastStoreException extends BusinessException {
    public LastStoreException() {
        super("last-store", "The only store cannot be removed");
    }
}
