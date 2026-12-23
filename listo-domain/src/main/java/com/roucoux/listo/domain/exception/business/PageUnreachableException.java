package com.roucoux.listo.domain.exception.business;

public class PageUnreachableException extends BusinessException {
    public PageUnreachableException() {
        super("page-unreachable", "The page cannot be read");
    }
}
