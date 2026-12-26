package com.roucoux.listo.domain.model;

import java.util.Arrays;

public enum Unit {
    PIECE("piece"),
    WEIGHT("weight"),
    VOLUME("volume"),
    PACK("pack");

    private final String code;

    Unit(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public boolean isCounted() {
        return this == PIECE || this == PACK;
    }

    public int defaultQuantity() {
        return switch (this) {
            case PIECE, PACK -> 1;
            case WEIGHT -> 250;
            case VOLUME -> 50;
        };
    }

    public int converted(int quantity, Unit into) {
        boolean same = this == into || isCounted() && into.isCounted();
        return same ? quantity : into.defaultQuantity();
    }

    public static Unit ofCode(String code) {
        return Arrays.stream(values())
                .filter(unit -> unit.code.equals(code))
                .findFirst()
                .orElseThrow();
    }
}
