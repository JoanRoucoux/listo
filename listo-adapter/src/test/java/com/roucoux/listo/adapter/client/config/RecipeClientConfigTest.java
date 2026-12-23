package com.roucoux.listo.adapter.client.config;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.roucoux.listo.domain.exception.business.PageUnreachableException;
import org.junit.jupiter.api.Test;

class RecipeClientConfigTest {

    @Test
    void wiresAReaderThatNeverReachesTheLocalMachine() {
        var pages = new RecipeClientConfig().recipePagePort();

        assertThatThrownBy(() -> pages.read("http://localhost/")).isInstanceOf(PageUnreachableException.class);
        assertThatThrownBy(() -> pages.read("http://127.0.0.1:8080/")).isInstanceOf(PageUnreachableException.class);
    }
}
