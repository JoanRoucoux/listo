package com.roucoux.listo.domain.model;

public enum MealShopping {
    LISTED("listed"),
    BOUGHT("bought");

    private final String code;

    MealShopping(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }
}
