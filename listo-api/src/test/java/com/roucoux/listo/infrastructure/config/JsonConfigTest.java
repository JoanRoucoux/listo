package com.roucoux.listo.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.exc.MismatchedInputException;
import tools.jackson.databind.json.JsonMapper;

class JsonConfigTest {

    record Body(UUID id) {}

    @Test
    void takesAnAbsentIdentifierAndRefusesAnEmptyOne() {
        JsonMapper.Builder builder = JsonMapper.builder();
        new JsonConfig().refuseEmptyIdentifiers().customize(builder);
        JsonMapper mapper = builder.build();
        UUID id = UUID.randomUUID();

        assertThat(mapper.readValue("{\"id\":\"" + id + "\"}", Body.class).id()).isEqualTo(id);
        assertThat(mapper.readValue("{\"id\":null}", Body.class).id()).isNull();
        assertThat(mapper.readValue("{}", Body.class).id()).isNull();
        assertThatThrownBy(() -> mapper.readValue("{\"id\":\"\"}", Body.class))
                .isInstanceOf(MismatchedInputException.class);
        assertThatThrownBy(() -> mapper.readValue("{\"id\":\" \"}", Body.class))
                .isInstanceOf(MismatchedInputException.class);
    }
}
