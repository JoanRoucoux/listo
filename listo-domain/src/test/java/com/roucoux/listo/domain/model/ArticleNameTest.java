package com.roucoux.listo.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.roucoux.listo.domain.exception.business.InvalidNameException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ArticleNameTest {

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "Œufs|oeufs",
                "oeufs|oeufs",
                "OEUFS|oeufs",
                "creme|creme",
                "CRÈME|creme",
                "Crème  entière|creme entiere",
                "Pommes d’Alsace|pommes d'alsace",
                "Pommes d'Alsace|pommes d'alsace",
                "Ex æquo|ex aequo",
                "Æbleskiver|aebleskiver",
                "한글|한글"
            })
    void foldsAccentsCaseLigaturesAndApostrophes(String name, String folded) {
        assertThat(ArticleName.fold(name)).isEqualTo(folded);
    }

    @Test
    void trimsAndCollapsesTheSpacesWhenFolding() {
        assertThat(ArticleName.fold("  crème \u00a0 entière ")).isEqualTo("creme entiere");
        assertThat(ArticleName.fold("Cre\u0300me")).isEqualTo("creme");
    }

    @Test
    void keepsTheCaseOfANewNameAndPutsACapitalFirst() {
        assertThat(ArticleName.normalize("  crémant   d’Alsace ")).isEqualTo("Crémant d’Alsace");
        assertThat(ArticleName.normalize("œufs")).isEqualTo("Œufs");
        assertThat(ArticleName.normalize("BN")).isEqualTo("BN");
    }

    @Test
    void refusesAnInvisibleName() {
        assertThatThrownBy(() -> ArticleName.normalize("\u200b")).isInstanceOf(InvalidNameException.class);
    }
}
