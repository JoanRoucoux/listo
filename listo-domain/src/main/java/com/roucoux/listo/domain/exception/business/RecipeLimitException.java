package com.roucoux.listo.domain.exception.business;

public class RecipeLimitException extends BusinessException {
    public RecipeLimitException() {
        super("recipe-limit", "A household has 1000 recipes at most");
    }
}
