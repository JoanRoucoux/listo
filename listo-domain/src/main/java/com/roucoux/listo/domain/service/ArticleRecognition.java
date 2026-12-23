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
                        .filter(candidate -> starts(written, candidate.written()))
                        .max(Comparator.<Known>comparingInt(
                                        candidate -> candidate.words().size())
                                .thenComparingInt(
                                        candidate -> candidate.folded().length())))
                .map(Known::article);
    }

    Optional<Aisle> aisle(String name) {
        List<String> words = words(name);
        List<Aisle> aisles = known.stream()
                .filter(candidate -> Collections.indexOfSubList(words, candidate.words()) >= 0)
                .map(candidate -> candidate.article().aisle())
                .distinct()
                .toList();
        return aisles.size() == 1 ? Optional.of(aisles.getFirst()) : Optional.empty();
    }

    private static boolean starts(List<String> line, List<String> article) {
        return article.size() < line.size()
                && line.subList(0, article.size()).equals(article)
                && !COMPLEMENTS.contains(line.get(article.size()));
    }

    private static List<String> written(String name) {
        return List.of(ArticleName.fold(name).split("[ ']+"));
    }

    private static List<String> words(String name) {
        return written(name).stream()
                .map(word -> word.length() > 2 && (word.endsWith("s") || word.endsWith("x"))
                        ? word.substring(0, word.length() - 1)
                        : word)
                .toList();
    }
}
