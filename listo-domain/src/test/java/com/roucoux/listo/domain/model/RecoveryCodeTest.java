package com.roucoux.listo.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.security.SecureRandom;
import org.junit.jupiter.api.Test;

class RecoveryCodeTest {

    @Test
    void drawsTwelveCharactersWithoutTheAmbiguousOnes() {
        SecureRandom random = new SecureRandom();

        for (int i = 0; i < 200; i++) {
            RecoveryCode code = RecoveryCode.generate(random);
            assertThat(code.characters()).matches("[23456789ABCDEFGHJKMNPQRSTVWXYZ]{12}");
            assertThat(code.formatted()).matches("[0-9A-Z]{4}-[0-9A-Z]{4}-[0-9A-Z]{4}");
        }
    }

    @Test
    void readsACodeTypedInLowerCaseWithSpacesOrWithoutDashes() {
        RecoveryCode shown = RecoveryCode.parse("4F7K-2QMD-9XHT");

        assertThat(RecoveryCode.parse("4f7k 2qmd9xht")).isEqualTo(shown);
        assertThat(RecoveryCode.parse(" 4F7K2QMD9XHT ")).isEqualTo(shown);
        assertThat(shown.formatted()).isEqualTo("4F7K-2QMD-9XHT");
    }

    @Test
    void hashesWithSha256AndNeverPrintsItself() {
        RecoveryCode code = RecoveryCode.parse("4F7K-2QMD-9XHT");

        assertThat(code.hash()).matches("[0-9a-f]{64}");
        assertThat(code.toString()).doesNotContain("4F7K");
    }
}
