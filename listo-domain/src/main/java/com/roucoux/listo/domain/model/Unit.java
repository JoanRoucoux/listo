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

    public static Unit ofCode(String code) {
        return Arrays.stream(values())
                .filter(unit -> unit.code.equals(code))
                .findFirst()
                .orElseThrow();
    }
}
