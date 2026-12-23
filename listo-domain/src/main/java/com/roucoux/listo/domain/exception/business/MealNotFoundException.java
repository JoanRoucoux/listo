package com.roucoux.listo.domain.exception.business;

public class MealNotFoundException extends BusinessException {
    public MealNotFoundException() {
        super("meal-not-found", "The meal does not exist in this household");
    }
}
