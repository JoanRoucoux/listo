package com.roucoux.listo.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.security.SecureRandom;
import org.junit.jupiter.api.Test;

class SecretTokenTest {

    @Test
    void draws128BitsAsUnpaddedBase64Url() {
        SecretToken token = SecretToken.generate(new SecureRandom());

        assertThat(token.value()).matches("[A-Za-z0-9_-]{22}");
        assertThat(token.hash()).matches("[0-9a-f]{64}");
        assertThat(token.toString()).doesNotContain(token.value());
    }
}
