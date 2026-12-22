package com.roucoux.listo.domain.model;

import java.util.Base64;
import java.util.random.RandomGenerator;

public record SecretToken(String value) {

    private static final int BYTES = 16;

    public static SecretToken generate(RandomGenerator random) {
        byte[] bytes = new byte[BYTES];
        random.nextBytes(bytes);
        return new SecretToken(Base64.getUrlEncoder().withoutPadding().encodeToString(bytes));
    }

    public String hash() {
        return Sha256.hex(value);
    }

    @Override
    public String toString() {
        return "SecretToken[hidden]";
    }
}
