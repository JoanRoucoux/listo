package com.roucoux.listo.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record IngredientLine(String name, Measure measure, BigDecimal amount, PackWord packWord) {

    public static final int MAX_NAME = 60;

    private static final int MAX_LINE = 500;

    private static final BigDecimal MIN_AMOUNT = new BigDecimal("0.01");

    private static final BigDecimal MAX_AMOUNT = new BigDecimal("99999");

    private static final String FRACTIONS = "½⅓⅔¼¾⅕⅛";

    private static final List<String> FRACTION_VALUES =
            List.of("0.5", "0.3333", "0.6667", "0.25", "0.75", "0.2", "0.125");

    private static final BigDecimal KILO = new BigDecimal("1000");

    private static final Map<String, BigDecimal> COLLECTIVES = Map.of(
            "dizaine", BigDecimal.TEN,
            "douzaine", BigDecimal.valueOf(12),
            "vingtaine", BigDecimal.valueOf(20),
            "centaine", BigDecimal.valueOf(100));

    private static final List<String> SEASONINGS = List.of(
            "sel",
            "poivre",
            "muscade",
            "noix de muscade",
            "piment",
            "paprika",
            "cumin",
            "curry",
            "curcuma",
            "cannelle",
            "thym",
            "laurier",
            "origan",
            "basilic",
            "persil",
            "ciboulette",
            "coriandre",
            "ail",
            "huile",
            "vinaigre");

    private static final Pattern SEPARATOR = Pattern.compile("(?<!\\d),|,(?!\\d)|;");

    private static final Pattern COLLECTIVE =
            pattern("^(dizaine|douzaine|vingtaine|centaine)s?(?:\\s+de\\s+|\\s+d['’])");

    private static final Pattern TIMES = pattern(
            "^[x×]\\s*+(\\d++(?:[.,]\\d++)?+)(?=\\s*+(?:kg|g|grs?|grammes?|mg|ml|cl|dl|l|litres?)(?![\\p{L}]))");

    private static final Pattern BARE_TIMES = pattern("^[x×]\\s+(?!\\d)");

    private static final Pattern GRAMS_AFTER_KILOS = pattern("^(\\d{3})(?:\\s*+(?:grammes?|grs?|g))?+(?=$|\\s(?!%))");

    private static final Pattern LEVEL = pattern("^(?:rases?|bombées?)(?=\\s|d['’])\\s*");

    private static final String NUMBER = "(?:\\d+\\s*[" + FRACTIONS + "]|\\d+\\s+\\d+\\s*/\\s*\\d+|\\d+\\s*/\\s*\\d+"
            + "|\\d+(?:[.,]\\d+)?|[" + FRACTIONS + "])";

    private static final Pattern INVISIBLE = Pattern.compile("[\\p{Cf}\\p{Cs}]");

    private static final Pattern BLANKS = Pattern.compile("[\\s\\p{Cc}]+", Pattern.UNICODE_CHARACTER_CLASS);

    private static final Pattern BULLET = Pattern.compile("^[-–—•*·▢□\\s]+");

    private static final Pattern PARENTHESES = Pattern.compile("\\([^()]*\\)");

    private static final Pattern REMARK = Pattern.compile("(?<!\\d),|,(?!\\d)|;|\\(");

    private static final Pattern TRAILING = Pattern.compile("[\\s.:*,;-]+$");

    private static final Pattern APPROXIMATELY = pattern("^(?:environ|env\\.)\\s+");

    private static final Pattern VAGUE = pattern("^(?:quelques|un peu)\\s+");

    private static final Pattern QUANTITY =
            pattern("^(" + NUMBER + ")(?:\\s*(?:à|-|–|ou)\\s*(" + NUMBER + "))?(?![\\d/])");

    private static final Pattern ONE = pattern("^(?:un|une)(?=\\s)");

    private static final Pattern HALF = pattern("^[\\s-]*demie?(?=[\\s-])[\\s-]*");

    private static final Pattern SIZE = pattern("^de\\s+\\d+(?:[.,]\\d+)?\\s*(?:kg|g|ml|cl|l)\\s+(?=de\\s|d['’])");

    private static final Pattern ARTICLE = pattern("^(?:de\\s+la\\s+|de\\s+l['’]|de\\s+|d['’]|du\\s+|des\\s+)");

    private static final String END = "(?=$|\\s|\\.|d['’])\\.?";

    private static final String SPOONS = "(?:cuillères?|cuillerées?|cuillers?|cuil\\.?|cuill\\.?|c\\.?)";

    private static final String TO = "\\s*(?:à|a)?\\.?\\s*";

    private static final List<Unit> UNITS = List.of(
            unit("kg|kilos?|kilogrammes?", Measure.WEIGHT, KILO.toPlainString()),
            unit("mg", Measure.WEIGHT, "0.001"),
            unit("g|grs?|grammes?", Measure.WEIGHT, "1"),
            unit("ml|millilitres?", Measure.VOLUME, "0.1"),
            unit("cl|centilitres?", Measure.VOLUME, "1"),
            unit("dl|décilitres?", Measure.VOLUME, "10"),
            unit("l|litres?", Measure.VOLUME, "100"),
            unit(SPOONS + TO + "(?:soupe|s(?![a-zé]))|cs", Measure.TABLESPOON, "1"),
            unit(SPOONS + TO + "(?:café|cafe|c(?![a-zé]))|cc", Measure.TEASPOON, "1"),
            unit("cuillères?|cuillerées?", Measure.TABLESPOON, "1"),
            unit("gousses?", Measure.CLOVE, "1"),
            unit("pincées?", Measure.PINCH, "1"),
            pack("boîtes?|boites?", PackWord.BOITE),
            pack("sachets?", PackWord.SACHET),
            pack("bottes?", PackWord.BOTTE),
            pack("têtes?|tetes?", PackWord.TETE),
            pack("pots?", PackWord.POT),
            pack("paquets?", PackWord.PAQUET),
            pack("bouteilles?", PackWord.BOUTEILLE),
            pack("barquettes?", PackWord.BARQUETTE),
            unit("tranches?|feuilles?|brins?", Measure.PIECE, "1"));

    private static final Pattern BARE_PINCH = pattern("^pincées?" + END);

    private record Unit(Pattern pattern, Measure measure, BigDecimal factor, PackWord packWord) {}

    public static List<IngredientLine> parseAll(String text) {
        IngredientLine first = parse(text);
        List<IngredientLine> lines = new ArrayList<>(List.of(first));
        if (first.amount() == null) {
            String[] parts = SEPARATOR.split(withoutParentheses(clean(text)).split("\\(", 2)[0]);
            Arrays.stream(parts)
                    .skip(1)
                    .filter(IngredientLine::seasoning)
                    .map(IngredientLine::parse)
                    .forEach(lines::add);
        }
        return lines;
    }

    private static boolean seasoning(String part) {
        String folded = ArticleName.fold(part);
        return SEASONINGS.stream().anyMatch(word -> folded.equals(word) || folded.startsWith(word + " "));
    }

    public static IngredientLine parse(String text) {
        String whole = clean(text);
        String rest = BULLET.matcher(whole).replaceFirst("");
        rest = trimmed(withoutRemarks(rest));
        rest = APPROXIMATELY.matcher(rest).replaceFirst("");
        BigDecimal amount = null;
        Matcher quantity = QUANTITY.matcher(rest);
        Matcher one = ONE.matcher(rest);
        if (VAGUE.matcher(rest).find()) {
            rest = VAGUE.matcher(rest).replaceFirst("");
        } else if (quantity.find()) {
            amount = number(quantity.group(2) == null ? quantity.group(1) : quantity.group(2));
            if (amount == null) {
                return whole(whole, null);
            }
            rest = rest.substring(quantity.end()).strip();
        } else if (one.find()) {
            amount = BigDecimal.ONE;
            rest = rest.substring(one.end()).strip();
        }
        if (amount != null) {
            Matcher half = HALF.matcher(rest);
            if (half.find()) {
                amount = amount.multiply(new BigDecimal("0.5"));
                rest = rest.substring(half.end());
            }
        }
        if (amount != null) {
            Matcher collective = COLLECTIVE.matcher(rest);
            if (collective.find()) {
                amount = amount.multiply(COLLECTIVES.get(collective.group(1).toLowerCase(Locale.ROOT)));
                rest = rest.substring(collective.end());
            }
            Matcher times = TIMES.matcher(rest);
            if (times.find()) {
                amount = amount.multiply(new BigDecimal(times.group(1).replace(',', '.')));
                rest = rest.substring(times.end()).strip();
            }
            rest = BARE_TIMES.matcher(rest).replaceFirst("");
        }
        rest = ARTICLE.matcher(rest).replaceFirst("");
        Measure measure = Measure.PIECE;
        PackWord packWord = null;
        if (amount != null) {
            for (Unit unit : UNITS) {
                Matcher found = unit.pattern().matcher(rest);
                if (found.find()) {
                    measure = unit.measure();
                    packWord = unit.packWord();
                    amount = amount.multiply(unit.factor());
                    rest = rest.substring(found.end()).strip();
                    if (unit.factor().equals(KILO)) {
                        Matcher grams = GRAMS_AFTER_KILOS.matcher(rest);
                        if (grams.find()) {
                            amount = amount.add(new BigDecimal(grams.group(1)));
                            rest = rest.substring(grams.end()).strip();
                        }
                    }
                    if (measure == Measure.TABLESPOON || measure == Measure.TEASPOON) {
                        rest = LEVEL.matcher(rest).replaceFirst("");
                    }
                    if (measure == Measure.PACK) {
                        rest = SIZE.matcher(rest).replaceFirst("");
                    }
                    break;
                }
            }
        } else if (BARE_PINCH.matcher(rest).find()) {
            measure = Measure.PINCH;
            rest = BARE_PINCH.matcher(rest).replaceFirst("").strip();
        }
        String name = capitalized(ARTICLE.matcher(rest).replaceFirst(""));
        if (name.isEmpty()) {
            return whole(whole, amount == null ? null : BigDecimal.ONE);
        }
        return new IngredientLine(name, measure, bounded(amount), packWord);
    }

    private static IngredientLine whole(String text, BigDecimal amount) {
        return new IngredientLine(capitalized(text), Measure.PIECE, amount, null);
    }

    private static String clean(String text) {
        String cut = text.length() > MAX_LINE ? text.substring(0, MAX_LINE) : text;
        String visible = INVISIBLE
                .matcher(Normalizer.normalize(cut, Normalizer.Form.NFC).replace('\u2044', '/'))
                .replaceAll("");
        return BLANKS.matcher(visible).replaceAll(" ").strip();
    }

    private static String withoutParentheses(String text) {
        String rest = text;
        String before;
        do {
            before = rest;
            rest = PARENTHESES.matcher(before).replaceAll(" ");
        } while (!rest.equals(before));
        return rest;
    }

    private static String withoutRemarks(String text) {
        String rest = withoutParentheses(text);
        Matcher remark = REMARK.matcher(rest);
        return BLANKS.matcher(remark.find() ? rest.substring(0, remark.start()) : rest)
                .replaceAll(" ");
    }

    private static String trimmed(String text) {
        return TRAILING.matcher(text.strip()).replaceFirst("");
    }

    private static BigDecimal number(String written) {
        String text = written.strip();
        char last = text.charAt(text.length() - 1);
        int symbol = FRACTIONS.indexOf(last);
        if (symbol >= 0) {
            BigDecimal fraction = new BigDecimal(FRACTION_VALUES.get(symbol));
            String whole = text.substring(0, text.length() - 1).strip();
            return whole.isEmpty() ? fraction : fraction.add(new BigDecimal(whole));
        }
        int slash = text.indexOf('/');
        if (slash < 0) {
            return new BigDecimal(text.replace(',', '.'));
        }
        String[] above = text.substring(0, slash).strip().split("\\s+");
        BigDecimal below = new BigDecimal(text.substring(slash + 1).strip());
        if (below.signum() == 0) {
            return null;
        }
        BigDecimal fraction = new BigDecimal(above[above.length - 1]).divide(below, 4, RoundingMode.HALF_UP);
        return above.length == 1 ? fraction : fraction.add(new BigDecimal(above[0]));
    }

    private static BigDecimal bounded(BigDecimal amount) {
        if (amount == null) {
            return null;
        }
        BigDecimal rounded = amount.setScale(2, RoundingMode.HALF_UP);
        return rounded.compareTo(MIN_AMOUNT) < 0 || rounded.compareTo(MAX_AMOUNT) > 0
                ? null
                : rounded.stripTrailingZeros();
    }

    private static String capitalized(String text) {
        String name = trimmed(text);
        if (name.length() > MAX_NAME) {
            int space = name.lastIndexOf(' ', MAX_NAME);
            int end = space > MAX_NAME / 2 ? space : MAX_NAME;
            if (Character.isHighSurrogate(name.charAt(end - 1))) {
                end--;
            }
            name = trimmed(name.substring(0, end));
        }
        if (name.isEmpty()) {
            return name;
        }
        int first = name.codePointAt(0);
        return Character.toString(Character.toTitleCase(first)) + name.substring(Character.charCount(first));
    }

    private static Unit unit(String words, Measure measure, String factor) {
        return new Unit(pattern("^(?:" + words + ")" + END), measure, new BigDecimal(factor), null);
    }

    private static Unit pack(String words, PackWord packWord) {
        return new Unit(pattern("^(?:" + words + ")" + END), Measure.PACK, BigDecimal.ONE, packWord);
    }

    private static Pattern pattern(String regex) {
        return Pattern.compile(regex, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }
}
