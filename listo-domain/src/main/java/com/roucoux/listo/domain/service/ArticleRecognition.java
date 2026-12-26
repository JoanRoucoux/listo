package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.ArticleName;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

final class ArticleRecognition {

    private static final Set<String> COMPLEMENTS = Set.of("de", "d", "a", "au", "en");

    private static final Set<String> DOUGHS = Set.of("brisee", "feuilletee", "sablee");

    private final List<Known> known;

    private record Known(Article article, String folded, List<String> written, List<String> words) {}

    ArticleRecognition(List<Article> articles) {
        this.known = articles.stream()
                .map(article -> new Known(
                        article, ArticleName.fold(article.name()), written(article.name()), words(article.name())))
                .toList();
    }

    Optional<Article> find(String name) {
        String folded = ArticleName.fold(name);
        List<String> words = words(name);
        List<String> written = written(name);
        return known.stream()
                .filter(candidate -> candidate.folded().equals(folded))
                .findFirst()
                .or(() -> known.stream()
                        .filter(candidate -> candidate.words().equals(words))
                        .findFirst())
                .or(() -> known.stream()
                        .filter(candidate -> starts(written, candidate.written()) && !dried(written, candidate))
                        .max(Comparator.<Known>comparingInt(
                                        candidate -> candidate.words().size())
                                .thenComparingInt(
                                        candidate -> candidate.folded().length())))
                .map(Known::article);
    }

    Optional<Aisle> aisle(String name) {
        List<String> words = words(name);
        Optional<CookingAisles.Match> usual = CookingAisles.match(name);
        List<Aisle> aisles = known.stream()
                .filter(candidate -> mentions(words, candidate.words()) && !dried(words, candidate))
                .filter(candidate -> usual.stream().allMatch(match -> names(words, candidate.words(), match)))
                .map(candidate -> candidate.article().aisle())
                .distinct()
                .toList();
        return aisles.size() == 1 ? Optional.of(aisles.getFirst()) : usual.map(CookingAisles.Match::aisle);
    }

    static boolean complements(String word) {
        return COMPLEMENTS.contains(word);
    }

    private static boolean names(List<String> line, List<String> article, CookingAisles.Match match) {
        return article.size() >= match.length() && Collections.indexOfSubList(line, article) < match.end();
    }

    private static boolean starts(List<String> line, List<String> article) {
        return article.size() < line.size()
                && line.subList(0, article.size()).equals(article)
                && !COMPLEMENTS.contains(line.get(article.size()))
                && !DOUGHS.contains(singular(line.get(article.size())));
    }

    private static boolean mentions(List<String> line, List<String> article) {
        int start = Collections.indexOfSubList(line, article);
        int next = start + article.size();
        return start >= 0 && (next == line.size() || !DOUGHS.contains(line.get(next)));
    }

    private static boolean dried(List<String> line, Known candidate) {
        int start = Collections.indexOfSubList(singulars(line), candidate.words());
        int next = start + candidate.words().size();
        return candidate.article().aisle() == Aisle.FRUITS_VEGETABLES
                && start >= 0
                && next < line.size()
                && CookingAisles.DRIED.contains(singular(line.get(next)));
    }

    private static List<String> singulars(List<String> words) {
        return words.stream().map(ArticleRecognition::singular).toList();
    }

    static List<String> written(String name) {
        return List.of(ArticleName.fold(name).split("[ ']+"));
    }

    static List<String> words(String name) {
        return written(name).stream().map(ArticleRecognition::singular).toList();
    }

    private static String singular(String word) {
        return word.length() > 2 && (word.endsWith("s") || word.endsWith("x"))
                ? word.substring(0, word.length() - 1)
                : word;
    }
}
