package com.roucoux.listo.infrastructure.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.core.convert.ConversionService;

@ExtendWith(OutputCaptureExtension.class)
class SessionStorageConfigTest {

    private final ConversionService conversions = new SessionStorageConfig().springSessionConversionService();

    @Test
    void upsertsTheSessionAttributes() {
        assertThat(new SessionStorageConfig().upsertingSessionAttributes()).isNotNull();
    }

    @Test
    void readsBackWhatItStored() {
        byte[] stored = conversions.convert("Alex", byte[].class);

        assertThat(conversions.convert(stored, Object.class)).isEqualTo("Alex");
    }

    @Test
    void holdsUnreadableBytesForAbsent() {
        assertThat(conversions.convert(new byte[] {0, -1, 0, -1}, Object.class)).isNull();
    }

    @Test
    void namesTheClassThatNoLongerReads(CapturedOutput output) {
        byte[] stored = conversions.convert(new Renamed("Alex"), byte[].class);
        String serialized = new String(stored, StandardCharsets.ISO_8859_1);
        int serialVersion = serialized.indexOf(Renamed.class.getName())
                + Renamed.class.getName().length();
        stored[serialVersion + 7]++;

        assertThat(conversions.convert(stored, Object.class)).isNull();
        assertThat(output.getAll()).contains("InvalidClassException", Renamed.class.getName());
        assertThat(output.getAll()).doesNotContain("Alex");
    }

    static class Renamed implements Serializable {

        private static final long serialVersionUID = 1L;

        private final String value;

        Renamed(String value) {
            this.value = value;
        }
    }
}
