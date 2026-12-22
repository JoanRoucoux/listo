package com.roucoux.listo.it;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;

@ExtendWith(OutputCaptureExtension.class)
class ReviewFixesIT extends ApplicationSupport {

    @Test
    void consumesTheRecoveryCodeAsSoonAsTheNewPasskeyExists() throws Exception {
        Person alex = founder("Alex");
        Browser newPhone = browser();
        newPhone.recover(alex.recoveryCode());
        SoftwareAuthenticator replacement = new SoftwareAuthenticator();

        assertThat(newPhone.register(replacement).getStatus()).isEqualTo(200);

        assertThat(alex.browser().get_("/session").getStatus()).isEqualTo(401);
        assertThat(browser().recover(alex.recoveryCode()).getStatus()).isEqualTo(422);
        Browser plain = browser();
        assertThat(plain.signIn(replacement).getStatus()).isEqualTo(200);
        assertThat(browser().recover(alex.recoveryCode()).getStatus()).isEqualTo(422);
        assertThat(Browser.<Boolean>read(newPhone.get_("/session"), "$.enrolment.passkeyCreated"))
                .isTrue();
        assertThat(newPhone.complete()).isNotEqualTo(alex.recoveryCode());
    }

    @Test
    void refusesARecoveryRegistrationOnceTheOwnerReplacedTheCode() throws Exception {
        Person alex = founder("Alex");
        Browser intruder = browser();
        assertThat(intruder.recover(alex.recoveryCode()).getStatus()).isEqualTo(204);
        var answer = intruder.post_("/webauthn/register/options");
        assertThat(answer.getStatus()).isEqualTo(200);
        String options = answer.getContentAsString();
        alex.browser().post_("/recovery-code");

        var refused = intruder.post_("/webauthn/register", new SoftwareAuthenticator().register(options));

        assertThat(refused.getStatus()).isEqualTo(401);
        assertThat(count("select count(*) from user_credentials")).isEqualTo(1);
    }

    @Test
    void completesOnlyWithAPasskeyOfTheSession() throws Exception {
        SoftwareAuthenticator authenticator = new SoftwareAuthenticator();
        Browser first = browser();
        first.start(FOUNDER, "Alex");
        first.register(authenticator);
        Browser reopened = browser();
        reopened.start(FOUNDER, "Alex");

        assertThat(Browser.<Boolean>read(reopened.get_("/session"), "$.enrolment.passkeyCreated"))
                .isFalse();
        var refused = reopened.post_("/enrolments/completion");
        assertThat(refused.getStatus()).isEqualTo(422);
        assertThat(Browser.<String>read(refused, "$.code")).isEqualTo("passkey-missing");

        assertThat(reopened.signIn(authenticator).getStatus()).isEqualTo(200);
        assertThat(Browser.<Boolean>read(reopened.get_("/session"), "$.enrolment.passkeyCreated"))
                .isTrue();
        assertThat(reopened.post_("/enrolments/completion").getStatus()).isEqualTo(200);
    }

    @Test
    void treatsAnUnreadableSessionAsAbsent() throws Exception {
        Person alex = founder("Alex");
        jdbc.sql("update spring_session_attributes set attribute_bytes = decode('00ff00ff', 'hex')")
                .update();

        assertThat(alex.browser().get_("/session").getStatus()).isEqualTo(401);
        assertThat(alex.browser().post_("/logout").getStatus()).isEqualTo(401);
        assertThat(alex.browser().signIn(alex.authenticator()).getStatus()).isEqualTo(200);
        assertThat(alex.browser().get_("/session").getStatus()).isEqualTo(200);
    }

    @ParameterizedTest
    @ValueSource(strings = {"\\u00a0", " \\u00a0\\u2007 ", "\\u200b", "Al\\u0000ex", "Al\\nex", "Al\\tex"})
    void refusesAFirstNameThatIsEmptyOrHoldsControlCharacters(String firstName) throws Exception {
        expectBadRequest(browser().start(FOUNDER, firstName));

        assertThat(count("select count(*) from member")).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"\\u00a0", "Mar\\u0000ket"})
    void refusesSuchAHouseholdOrStoreName(String name) throws Exception {
        Person alex = founder("Alex");

        expectBadRequest(alex.browser()
                .post_(
                        "/household",
                        "{\"name\":\"%s\",\"storeName\":\"Marché\",\"aisles\":[\"bakery\"]}".formatted(name)));
        expectBadRequest(alex.browser()
                .post_(
                        "/household",
                        "{\"name\":\"Maison\",\"storeName\":\"%s\",\"aisles\":[\"bakery\"]}".formatted(name)));
        assertThat(count("select count(*) from household")).isZero();
    }

    @Test
    void answersAFailedRegistrationWithABadRequestAndNoStack(CapturedOutput output) throws Exception {
        Browser phone = browser();
        phone.start(FOUNDER, "Alex");
        String stale = phone.post_("/webauthn/register/options").getContentAsString();
        phone.post_("/webauthn/register/options");
        SoftwareAuthenticator authenticator = new SoftwareAuthenticator();

        expectBadRequest(phone.post_("/webauthn/register", authenticator.register(stale)));
        expectBadRequest(phone.post_("/webauthn/register", authenticator.register(stale)));
        String fresh = phone.post_("/webauthn/register/options").getContentAsString();
        expectBadRequest(phone.post_(
                "/webauthn/register",
                authenticator
                        .register(fresh)
                        .replaceAll("\"attestationObject\":\"[^\"]+\"", "\"attestationObject\":\"AAAA\"")));
        expectBadRequest(phone.post_("/webauthn/register", "{}"));

        assertThat(output.getAll()).doesNotContain("\tat ");
    }

    private static void expectBadRequest(MockHttpServletResponse response) {
        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    }
}
