package com.roucoux.listo.domain.model;

import java.util.Arrays;

public enum PackWord {
    PAQUET("paquet"),
    BOITE("boîte"),
    SACHET("sachet"),
    POT("pot"),
    BOUTEILLE("bouteille"),
    BARQUETTE("barquette"),
    FILET("filet"),
    BOTTE("botte"),
    TETE("tête");

    private final String code;

    PackWord(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static PackWord ofCode(String code) {
        return Arrays.stream(values())
                .filter(word -> word.code.equals(code))
                .findFirst()
                .orElseThrow();
    }
}
