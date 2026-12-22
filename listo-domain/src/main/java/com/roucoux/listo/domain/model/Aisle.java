package com.roucoux.listo.domain.model;

import java.util.Arrays;

public enum Aisle {
    FRUITS_VEGETABLES("fruits-vegetables"),
    FRESH("fresh"),
    GROCERY("grocery"),
    FROZEN("frozen"),
    HYGIENE("hygiene"),
    BAKERY("bakery"),
    DRINKS("drinks"),
    CLEANING("cleaning");

    private final String code;

    Aisle(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static Aisle ofCode(String code) {
        return Arrays.stream(values())
                .filter(aisle -> aisle.code.equals(code))
                .findFirst()
                .orElseThrow();
    }
}
