package com.roucoux.listo.domain.model;

import com.roucoux.listo.domain.exception.business.InvalidNameException;
import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

public final class ArticleName {

    private static final Pattern MARKS = Pattern.compile("\\p{M}");

    private static final Pattern FORMATTING = Pattern.compile("\\p{Cf}");

    private static final Pattern SPACES = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);

    private ArticleName() {}

    public static String normalize(String raw) {
        String name = Names.normalize(FORMATTING.matcher(raw).replaceAll(""));
        if (fold(name).isEmpty()) {
            throw new InvalidNameException();
        }
        int first = name.codePointAt(0);
        return Character.toString(Character.toTitleCase(first)) + name.substring(Character.charCount(first));
    }

    public static String fold(String name) {
        String visible = FORMATTING.matcher(name).replaceAll("");
        String bare = MARKS.matcher(Normalizer.normalize(visible, Normalizer.Form.NFD))
                .replaceAll("");
        String plain = bare.toLowerCase(Locale.ROOT)
                .replace("œ", "oe")
                .replace("æ", "ae")
                .replace('’', '\'');
        return Normalizer.normalize(SPACES.matcher(plain).replaceAll(" ").strip(), Normalizer.Form.NFC);
    }
}
