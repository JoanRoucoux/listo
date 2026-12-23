package com.roucoux.listo.domain.model;

import java.util.Arrays;

public enum MealSlot {
    NOON("noon"),
    EVENING("evening");

    private final String code;

    MealSlot(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static MealSlot ofCode(String code) {
        return Arrays.stream(values())
                .filter(slot -> slot.code.equals(code))
                .findFirst()
                .orElseThrow();
    }
}
