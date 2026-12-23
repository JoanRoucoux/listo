package com.roucoux.listo.domain.exception.business;

public class PageWithoutRecipeException extends BusinessException {
    public PageWithoutRecipeException() {
        super("page-without-recipe", "The page holds no recipe");
    }
}
