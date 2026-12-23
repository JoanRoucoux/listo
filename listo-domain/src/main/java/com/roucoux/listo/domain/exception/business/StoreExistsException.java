package com.roucoux.listo.domain.exception.business;

public class StoreExistsException extends BusinessException {
    public StoreExistsException() {
        super("store-exists", "A store with this name already exists");
    }
}
