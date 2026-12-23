package com.roucoux.listo.domain.exception.business;

public class RecipeNotFoundException extends BusinessException {
    public RecipeNotFoundException() {
        super("recipe-not-found", "The recipe does not exist in this household");
    }
}
