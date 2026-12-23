package com.roucoux.listo.domain.model;

import java.util.Arrays;

public enum RecipeLabel {
    VEGETARIAN("vegetarian"),
    OVEN("oven");

    private final String code;

    RecipeLabel(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static RecipeLabel ofCode(String code) {
        return Arrays.stream(values())
                .filter(label -> label.code.equals(code))
                .findFirst()
                .orElseThrow();
    }
}
