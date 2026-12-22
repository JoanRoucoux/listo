package com.roucoux.listo.domain.model;

import java.util.Locale;
import java.util.random.RandomGenerator;

public record RecoveryCode(String characters) {

    public static final String ALPHABET = "23456789ABCDEFGHJKMNPQRSTVWXYZ";

    private static final int LENGTH = 12;

    private static final int GROUP = 4;

    public static RecoveryCode generate(RandomGenerator random) {
        StringBuilder code = new StringBuilder(LENGTH);
        for (int i = 0; i < LENGTH; i++) {
            code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return new RecoveryCode(code.toString());
    }

    public static RecoveryCode parse(String typed) {
        StringBuilder code = new StringBuilder();
        typed.toUpperCase(Locale.ROOT)
                .codePoints()
                .filter(Character::isLetterOrDigit)
                .forEach(code::appendCodePoint);
        return new RecoveryCode(code.toString());
    }

    public String formatted() {
        StringBuilder shown = new StringBuilder();
        for (int i = 0; i < characters.length(); i++) {
            if (i > 0 && i % GROUP == 0) {
                shown.append('-');
            }
            shown.append(characters.charAt(i));
        }
        return shown.toString();
    }

    public String hash() {
        return Sha256.hex(characters);
    }

    @Override
    public String toString() {
        return "RecoveryCode[hidden]";
    }
}
