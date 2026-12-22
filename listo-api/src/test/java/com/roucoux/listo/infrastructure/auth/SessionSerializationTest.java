package com.roucoux.listo.infrastructure.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.roucoux.listo.domain.model.RecoveryEntry;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.webauthn.api.Bytes;
import org.springframework.security.web.webauthn.api.ImmutablePublicKeyCredentialUserEntity;

class SessionSerializationTest {

    @Test
    void aPasskeyAuthenticationSurvivesTheTripThroughTheSessionTable() throws Exception {
        UUID memberId = UUID.randomUUID();
        PasskeyAuthentication signedIn = new PasskeyAuthentication(
                memberId,
                ImmutablePublicKeyCredentialUserEntity.builder()
                        .name("Alex")
                        .id(Bytes.random())
                        .displayName("Alex")
                        .build(),
                List.of(new SimpleGrantedAuthority(Authorities.MEMBER)),
                "aXBob25l");

        PasskeyAuthentication restored = (PasskeyAuthentication) roundTrip(signedIn);

        assertThat(restored.getName()).isEqualTo("Alex");
        assertThat(restored.memberId()).isEqualTo(memberId);
        assertThat(restored.credentialId()).isEqualTo("aXBob25l");
        assertThat(restored.isAuthenticated()).isTrue();
    }

    @Test
    void anEnrollingAuthenticationSurvivesTheTripThroughTheSessionTable() throws Exception {
        RecoveryEntry entry = new RecoveryEntry("a".repeat(64));
        EnrollingAuthentication limited = new EnrollingAuthentication("Alex", UUID.randomUUID(), entry);

        EnrollingAuthentication restored = (EnrollingAuthentication) roundTrip(limited);

        assertThat(restored).isEqualTo(limited);
        assertThat(restored.getName()).isEqualTo("Alex");
        assertThat(restored.recovery()).isEqualTo(entry);
        assertThat(Authorities.holds(restored, Authorities.ENROLLING)).isTrue();
        assertThat(restored.isAuthenticated()).isTrue();
    }

    private static Object roundTrip(Object value) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(value);
        }
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            return in.readObject();
        }
    }
}
