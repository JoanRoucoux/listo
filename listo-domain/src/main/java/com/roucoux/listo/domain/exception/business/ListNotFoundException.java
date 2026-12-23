package com.roucoux.listo.domain.exception.business;

public class ListNotFoundException extends BusinessException {
    public ListNotFoundException() {
        super("list-not-found", "The household has no finished list of that id");
    }
}
