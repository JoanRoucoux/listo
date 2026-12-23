package com.roucoux.listo.domain.model;

import com.roucoux.listo.domain.exception.business.InvalidNameException;
import java.util.regex.Pattern;

public final class Names {

    private static final Pattern SPACES = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);

    private static final Pattern FORBIDDEN = Pattern.compile("[\\p{Cc}\\p{Cs}]");

    private static final Pattern INVISIBLE = Pattern.compile("[\\p{Cf} ]");

    private Names() {}

    public static boolean isBlank(String raw) {
        return INVISIBLE
                .matcher(SPACES.matcher(raw).replaceAll(" "))
                .replaceAll("")
                .isEmpty();
    }

    public static String normalize(String raw) {
        if (FORBIDDEN.matcher(raw).find()) {
            throw new InvalidNameException();
        }
        String name = SPACES.matcher(raw).replaceAll(" ").strip();
        if (isBlank(name)) {
            throw new InvalidNameException();
        }
        return name;
    }
}
