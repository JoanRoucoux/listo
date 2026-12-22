package com.roucoux.listo.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.roucoux.listo.domain.exception.business.InvalidNameException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class NamesTest {

    @ParameterizedTest
    @ValueSource(strings = {"Alex", "  Alex ", "\u00a0Alex\u00a0"})
    void stripsEverySpace(String raw) {
        assertThat(Names.normalize(raw)).isEqualTo("Alex");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "\u00a0\u2007", "\u200b", "Al\u0000ex", "Al\nex", "Al\tex", "\ud800"})
    void refusesWhatShowsNothingOrHoldsAControlCharacter(String raw) {
        assertThatThrownBy(() -> Names.normalize(raw)).isInstanceOf(InvalidNameException.class);
    }
}
