package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.CookingVocabulary;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

final class CookingAisles {

    private static final Set<String> FROZEN = Set.of("surgele", "surgelee", "congele", "congelee");

    private static final Set<String> DRIED = Set.of("moulu", "moulue", "seche", "sechee", "sec");

    private static final Set<String> LINKS = Set.of("de", "d");

    private static final Set<String> LEADING = Set.of(
            "petit",
            "petite",
            "gro",
            "grosse",
            "beau",
            "belle",
            "bon",
            "bonne",
            "brin",
            "bouquet",
            "botte",
            "branche",
            "tige",
            "feuille",
            "tranche",
            "morceau",
            "poignee",
            "gousse",
            "tete",
            "zeste",
            "blanc",
            "jaune",
            "cuisse",
            "escalope",
            "pave",
            "dos",
            "filet",
            "cote",
            "roti",
            "magret",
            "epaule",
            "gigot",
            "joue",
            "travers");

    private static final Set<List<String>> OPEN = CookingVocabulary.FOLLOWED_BY_ANY_COMPLEMENT.stream()
            .map(ArticleRecognition::words)
            .collect(Collectors.toUnmodifiableSet());

    private static final List<Expression> EXPRESSIONS = CookingVocabulary.EXPRESSIONS.entrySet().stream()
            .flatMap(aisle -> aisle.getValue().stream()
                    .map(text -> new Expression(
                            ArticleRecognition.written(text), ArticleRecognition.words(text), aisle.getKey())))
            .toList();

    private static final String ALWAYS_PLURAL = "pates";

    private record Expression(List<String> written, List<String> words, Aisle aisle) {

        boolean opens(List<String> line, List<String> lineAsWritten, int start) {
            int end = start + words.size();
            return end <= line.size()
                    && line.subList(start, end).equals(words)
                    && (!written.equals(List.of(ALWAYS_PLURAL))
                            || lineAsWritten.get(start).equals(ALWAYS_PLURAL));
        }
    }

    record Match(int end, int length, Aisle aisle) {}

    private CookingAisles() {}

    static Optional<Match> match(String name) {
        List<String> words = ArticleRecognition.words(name);
        if (words.stream().anyMatch(FROZEN::contains)) {
            return Optional.of(new Match(words.size(), words.size(), Aisle.FROZEN));
        }
        List<String> written = ArticleRecognition.written(name);
        int start = 0;
        while (start < words.size()) {
            int from = start;
            Optional<Expression> longest = EXPRESSIONS.stream()
                    .filter(expression -> expression.opens(words, written, from))
                    .max(Comparator.comparingInt(
                            expression -> expression.words().size()));
            if (longest.isPresent()) {
                return longest.filter(expression -> sure(expression, words, from))
                        .map(expression -> new Match(
                                from + expression.words().size(),
                                expression.words().size(),
                                expression.aisle()));
            }
            if (!LEADING.contains(words.get(start))) {
                break;
            }
            start++;
            if (start < words.size() && LINKS.contains(words.get(start))) {
                start++;
            }
        }
        return Optional.empty();
    }

    private static boolean sure(Expression expression, List<String> line, int start) {
        int next = start + expression.words().size();
        if (next == line.size()) {
            return true;
        }
        if (ArticleRecognition.complements(line.get(next))) {
            return OPEN.contains(expression.words());
        }
        boolean perishable = expression.aisle() == Aisle.FRESH || expression.aisle() == Aisle.FRUITS_VEGETABLES;
        return !perishable || !DRIED.contains(line.get(next));
    }
}
