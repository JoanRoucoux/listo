package com.roucoux.listo.adapter.client.adapter;

import com.roucoux.listo.domain.exception.business.PageUnreachableException;
import java.time.Duration;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadConstraints;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.core.json.JsonReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

public class RecipeMarkup {

    private static final int MAX_TEXT = 20_000;

    private static final int MAX_ENTRIES = 200;

    private static final Pattern LINKED_DATA =
            Pattern.compile("type\\s*+=\\s*+[\"']?+\\s*+application/ld\\+json", Pattern.CASE_INSENSITIVE);

    private static final Pattern BREAKS =
            Pattern.compile("<br\\s*+/?+>|</p\\s*+>|</li\\s*+>", Pattern.CASE_INSENSITIVE);

    private static final Pattern TAGS = Pattern.compile("</?[a-zA-Z!][^<>]*>");

    private static final Pattern ENTITY = Pattern.compile("&(#[0-9]{1,7}|#[xX][0-9a-fA-F]{1,6}|[a-zA-Z0-9]{2,8});");

    private static final Pattern CONTROLS = Pattern.compile("[\\p{Cc}\\p{Cs}\\p{Cf}&&[^\\n\\x{200D}]]");

    private static final Pattern SPACES = Pattern.compile("[\\s&&[^\\n]]+", Pattern.UNICODE_CHARACTER_CLASS);

    private static final Pattern NUMBER = Pattern.compile("\\d{1,4}");

    private static final Pattern EMPTY_CALENDAR = Pattern.compile("^P(?:0++Y)?+(?:0++M)?+", Pattern.CASE_INSENSITIVE);

    private static final int MAX_TOKENS = 50_000;

    private static final Map<String, String> ENTITIES = Map.ofEntries(
            Map.entry("amp", "&"),
            Map.entry("lt", "<"),
            Map.entry("gt", ">"),
            Map.entry("quot", "\""),
            Map.entry("apos", "'"),
            Map.entry("nbsp", " "),
            Map.entry("eacute", "é"),
            Map.entry("egrave", "è"),
            Map.entry("ecirc", "ê"),
            Map.entry("euml", "ë"),
            Map.entry("Eacute", "É"),
            Map.entry("agrave", "à"),
            Map.entry("acirc", "â"),
            Map.entry("ccedil", "ç"),
            Map.entry("ocirc", "ô"),
            Map.entry("icirc", "î"),
            Map.entry("iuml", "ï"),
            Map.entry("ugrave", "ù"),
            Map.entry("ucirc", "û"),
            Map.entry("oelig", "œ"),
            Map.entry("aelig", "æ"),
            Map.entry("rsquo", "’"),
            Map.entry("lsquo", "‘"),
            Map.entry("ldquo", "“"),
            Map.entry("rdquo", "”"),
            Map.entry("laquo", "«"),
            Map.entry("raquo", "»"),
            Map.entry("hellip", "…"),
            Map.entry("ndash", "-"),
            Map.entry("mdash", "-"),
            Map.entry("deg", "°"),
            Map.entry("frac12", "½"),
            Map.entry("frac14", "¼"),
            Map.entry("frac34", "¾"),
            Map.entry("times", "×"));

    private final JsonMapper json = JsonMapper.builder(JsonFactory.builder()
                    .streamReadConstraints(StreamReadConstraints.builder()
                            .maxTokenCount(MAX_TOKENS)
                            .build())
                    .build())
            .enable(JsonReadFeature.ALLOW_UNESCAPED_CONTROL_CHARS)
            .disable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    public record Content(
            String name, Integer servings, Integer minutes, List<String> ingredients, List<String> steps) {}

    public Optional<Content> read(String html) {
        return read(html, System.nanoTime() + Long.MAX_VALUE / 2);
    }

    Optional<Content> read(String html, long deadline) {
        for (String script : scripts(html)) {
            if (System.nanoTime() - deadline > 0) {
                throw new PageUnreachableException();
            }
            Optional<Content> content = parsed(script).flatMap(this::recipe);
            if (content.isPresent()) {
                return content;
            }
        }
        return Optional.empty();
    }

    private static List<String> scripts(String html) {
        List<String> scripts = new ArrayList<>();
        int from = indexOf(html, "<script", 0);
        while (from >= 0) {
            int open = html.indexOf('>', from);
            if (open < 0) {
                break;
            }
            int close = indexOf(html, "</script", open + 1);
            if (close < 0) {
                break;
            }
            if (LINKED_DATA.matcher(html.substring(from, open)).find()) {
                scripts.add(html.substring(open + 1, close));
            }
            from = indexOf(html, "<script", close);
        }
        return scripts;
    }

    private static int indexOf(String text, String wanted, int from) {
        for (int index = text.indexOf('<', from); index >= 0; index = text.indexOf('<', index + 1)) {
            if (text.regionMatches(true, index, wanted, 0, wanted.length())) {
                return index;
            }
        }
        return -1;
    }

    private Optional<JsonNode> parsed(String script) {
        try {
            return Optional.ofNullable(json.readTree(script.strip()));
        } catch (JacksonException broken) {
            return Optional.empty();
        }
    }

    private Optional<Content> recipe(JsonNode node) {
        if (node.isObject() && isRecipe(node.path("@type"))) {
            Optional<Content> content = content(node);
            if (content.isPresent()) {
                return content;
            }
        }
        for (JsonNode child : node.values()) {
            Optional<Content> found = recipe(child);
            if (found.isPresent()) {
                return found;
            }
        }
        return Optional.empty();
    }

    private static boolean isRecipe(JsonNode type) {
        if (type.isArray()) {
            return type.values().stream().anyMatch(RecipeMarkup::isRecipe);
        }
        return type.isString() && type.stringValue().matches("(?:https?://schema\\.org/|schema:)?Recipe");
    }

    private static Optional<Content> content(JsonNode recipe) {
        String name = oneLine(string(recipe.path("name")));
        List<String> ingredients = ingredients(
                recipe.has("recipeIngredient") ? recipe.path("recipeIngredient") : recipe.path("ingredients"));
        List<String> steps = new ArrayList<>();
        collect(recipe.path("recipeInstructions"), steps);
        if (name.isEmpty() || ingredients.isEmpty() && steps.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(
                new Content(name, servings(recipe.path("recipeYield")), minutes(recipe), ingredients, steps));
    }

    private static List<String> ingredients(JsonNode node) {
        if (node.isString()) {
            return text(node.stringValue()).lines().limit(MAX_ENTRIES).toList();
        }
        return node.values().stream()
                .map(entry -> oneLine(string(entry.isObject() ? entry.path("name") : entry)))
                .filter(line -> !line.isEmpty())
                .limit(MAX_ENTRIES)
                .toList();
    }

    private static void collect(JsonNode node, List<String> steps) {
        if (steps.size() >= MAX_ENTRIES) {
            return;
        }
        if (node.isString()) {
            text(node.stringValue()).lines().limit(MAX_ENTRIES - steps.size()).forEach(steps::add);
        } else if (node.isArray()) {
            node.values().forEach(entry -> {
                if (entry.isString()) {
                    add(oneLine(entry.stringValue()), steps);
                } else {
                    collect(entry, steps);
                }
            });
        } else if (node.has("itemListElement")) {
            collect(node.path("itemListElement"), steps);
        } else if (node.has("item")) {
            collect(node.path("item"), steps);
        } else if (node.isObject()) {
            add(oneLine(string(node.has("text") ? node.path("text") : node.path("name"))), steps);
        }
    }

    private static void add(String step, List<String> steps) {
        if (!step.isEmpty() && steps.size() < MAX_ENTRIES) {
            steps.add(step);
        }
    }

    private static Integer servings(JsonNode yield) {
        if (yield.isArray()) {
            return yield.values().stream()
                    .map(RecipeMarkup::servings)
                    .filter(servings -> servings != null)
                    .findFirst()
                    .orElse(null);
        }
        Matcher number = NUMBER.matcher(yield.isNumber() ? yield.asString() : string(yield));
        return number.find() ? Integer.valueOf(number.group()) : null;
    }

    private static Integer minutes(JsonNode recipe) {
        long total = duration(recipe.path("totalTime"));
        long minutes = total > 0 ? total : duration(recipe.path("prepTime")) + duration(recipe.path("cookTime"));
        return minutes > 0 ? (int) Math.min(minutes, Integer.MAX_VALUE) : null;
    }

    private static long duration(JsonNode node) {
        try {
            return Math.clamp(
                    Duration.parse(EMPTY_CALENDAR.matcher(string(node).strip()).replaceFirst("P"))
                            .toMinutes(),
                    0,
                    Integer.MAX_VALUE);
        } catch (DateTimeParseException | ArithmeticException unreadable) {
            return 0;
        }
    }

    private static String string(JsonNode node) {
        return node.isString() ? node.stringValue() : "";
    }

    private static String oneLine(String raw) {
        return text(raw).replace('\n', ' ');
    }

    private static String text(String raw) {
        String text = raw.length() > MAX_TEXT ? raw.substring(0, MAX_TEXT) : raw;
        text = TAGS.matcher(BREAKS.matcher(text).replaceAll("\n")).replaceAll(" ");
        text = ENTITY.matcher(text).replaceAll(RecipeMarkup::entity);
        text = TAGS.matcher(BREAKS.matcher(text).replaceAll("\n")).replaceAll(" ");
        text = CONTROLS.matcher(text.replace("\r\n", "\n").replace('\r', '\n').replace('\t', ' '))
                .replaceAll("");
        return SPACES.matcher(text)
                .replaceAll(" ")
                .lines()
                .map(String::strip)
                .filter(line -> !line.replace("\u200d", "").isEmpty())
                .collect(Collectors.joining("\n"));
    }

    private static String entity(MatchResult found) {
        String code = found.group(1);
        if (code.charAt(0) != '#') {
            return Matcher.quoteReplacement(ENTITIES.getOrDefault(code, found.group()));
        }
        boolean hexadecimal = code.charAt(1) == 'x' || code.charAt(1) == 'X';
        int point = Integer.parseInt(code.substring(hexadecimal ? 2 : 1), hexadecimal ? 16 : 10);
        return Character.isValidCodePoint(point) && !Character.isISOControl(point)
                ? Matcher.quoteReplacement(Character.toString(point))
                : " ";
    }
}
