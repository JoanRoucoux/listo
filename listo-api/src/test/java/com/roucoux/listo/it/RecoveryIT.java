package com.roucoux.listo.it;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import org.junit.jupiter.api.Test;

class RecoveryIT extends ApplicationSupport {

    @Test
    void replacesTheCodeOnlyOnceANewPasskeyExists() throws Exception {
        Person alex = founder("Alex");
        String typed = alex.recoveryCode().toLowerCase(Locale.ROOT).replace("-", "");
        Browser newPhone = browser();

        assertThat(newPhone.recover(typed).getStatus()).isEqualTo(204);
        var session = newPhone.get_("/session");
        assertThat(Browser.<String>read(session, "$.enrolment.kind")).isEqualTo("recovery");
        assertThat(Browser.<Boolean>read(session, "$.enrolment.passkeyCreated")).isFalse();
        assertThat(newPhone.get_("/passkeys").getStatus()).isEqualTo(403);
        assertThat(Browser.<String>read(newPhone.post_("/enrolments/completion"), "$.code"))
                .isEqualTo("passkey-missing");
        assertThat(browser().recover(alex.recoveryCode()).getStatus()).isEqualTo(204);

        Browser rival = browser();
        rival.recover(alex.recoveryCode());
        assertThat(newPhone.register(new SoftwareAuthenticator()).getStatus()).isEqualTo(200);
        String replacement = newPhone.complete();

        assertThat(replacement).isNotEqualTo(alex.recoveryCode());
        assertThat(browser().recover(alex.recoveryCode()).getStatus()).isEqualTo(422);
        assertThat(alex.browser().get_("/session").getStatus()).isEqualTo(401);
        assertThat(rival.get_("/session").getStatus()).isEqualTo(401);
        assertThat(Browser.<Integer>read(newPhone.get_("/passkeys"), "$.length()"))
                .isEqualTo(2);
        assertThat(Browser.<Boolean>read(newPhone.get_("/passkeys"), "$[1].current"))
                .isTrue();
        assertThat(browser().recover(replacement).getStatus()).isEqualTo(204);
    }

    @Test
    void endsAPendingRecoveryWhenTheMemberReplacesTheCode() throws Exception {
        Person alex = founder("Alex");
        Browser intruder = browser();
        intruder.recover(alex.recoveryCode());

        alex.browser().post_("/recovery-code");

        assertThat(intruder.post_("/webauthn/register/options").getStatus()).isEqualTo(401);
    }

    @Test
    void throttlesOneAddressAndForgivesItOnSuccess() throws Exception {
        Person alex = founder("Alex");
        Browser guesser = browser();
        for (int i = 0; i < 4; i++) {
            assertThat(guesser.recover("2222-2222-2222").getStatus()).isEqualTo(422);
        }
        assertThat(guesser.recover(alex.recoveryCode()).getStatus()).isEqualTo(204);
        for (int i = 0; i < 5; i++) {
            assertThat(guesser.recover("2222-2222-2222").getStatus()).isEqualTo(422);
        }

        var refused = guesser.recover(alex.recoveryCode());

        assertThat(refused.getStatus()).isEqualTo(429);
        assertThat(refused.getHeader("Retry-After")).isNotNull();
        assertThat(browser().recover(alex.recoveryCode()).getStatus()).isEqualTo(204);
    }
}
