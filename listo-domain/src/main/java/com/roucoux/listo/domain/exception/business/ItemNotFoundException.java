package com.roucoux.listo.domain.exception.business;

public class ItemNotFoundException extends BusinessException {
    public ItemNotFoundException() {
        super("item-not-found", "The item is not on the active list");
    }
}
