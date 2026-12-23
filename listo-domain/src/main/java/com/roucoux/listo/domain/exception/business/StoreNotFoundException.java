package com.roucoux.listo.domain.exception.business;

public class StoreNotFoundException extends BusinessException {
    public StoreNotFoundException() {
        super("store-not-found", "The store does not exist in this household");
    }
}
