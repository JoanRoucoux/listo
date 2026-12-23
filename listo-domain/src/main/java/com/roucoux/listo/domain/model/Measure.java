package com.roucoux.listo.domain.model;

import java.util.Arrays;

public enum Measure {
    PIECE("piece"),
    WEIGHT("weight"),
    VOLUME("volume"),
    PACK("pack"),
    TABLESPOON("tablespoon"),
    TEASPOON("teaspoon"),
    CLOVE("clove"),
    PINCH("pinch");

    private final String code;

    Measure(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static Measure ofCode(String code) {
        return Arrays.stream(values())
                .filter(measure -> measure.code.equals(code))
                .findFirst()
                .orElseThrow();
    }
}
