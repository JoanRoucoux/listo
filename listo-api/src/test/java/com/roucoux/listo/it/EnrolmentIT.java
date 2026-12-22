package com.roucoux.listo.it;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class EnrolmentIT extends ApplicationSupport {

    @Test
    void takesTheFounderFromTheLinkToAPasskeySignIn(CapturedOutput output) throws Exception {
        Browser phone = browser();
        SoftwareAuthenticator authenticator = new SoftwareAuthenticator();

        assertThat(Browser.<String>read(phone.preview(FOUNDER), "$.kind")).isEqualTo("founder");
        assertThat(phone.start(FOUNDER, "Alex").getStatus()).isEqualTo(204);
        assertThat(Browser.<String>read(phone.get_("/session"), "$.state")).isEqualTo("enrolling");
        assertThat(phone.register(authenticator).getStatus()).isEqualTo(200);
        String code = phone.complete();

        assertThat(code).matches("[0-9A-Z]{4}-[0-9A-Z]{4}-[0-9A-Z]{4}");
        assertThat(phone.post_("/enrolments/completion").getStatus()).isEqualTo(403);
        assertThat(Browser.<String>read(phone.get_("/session"), "$.state")).isEqualTo("without-household");
        assertThat(Browser.<Boolean>read(phone.get_("/passkeys"), "$[0].current"))
                .isTrue();

        assertThat(phone.post_(
                                "/household",
                                "{\"name\":\"Maison\",\"storeName\":\"Marché\",\"aisles\":[\"bakery\",\"fresh\"]}")
                        .getStatus())
                .isEqualTo(201);
        assertThat(Browser.<String>read(phone.get_("/session"), "$.state")).isEqualTo("ready");
        assertThat(Browser.<String>read(phone.get_("/store"), "$.aisles[0]")).isEqualTo("bakery");

        assertThat(phone.post_("/logout").getStatus()).isEqualTo(204);
        assertThat(phone.get_("/session").getStatus()).isEqualTo(401);

        assertThat(phone.signIn(authenticator).getStatus()).isEqualTo(200);
        assertThat(Browser.<String>read(phone.get_("/session"), "$.state")).isEqualTo("ready");
        assertThat(Browser.<String>read(phone.get_("/passkeys"), "$[0].lastUsedAt"))
                .isNotBlank();

        assertThat(output.getAll())
                .contains("authentication succeeded from")
                .doesNotContain(FOUNDER)
                .doesNotContain(code)
                .doesNotContain(code.replace("-", ""))
                .doesNotContain("Alex");
    }

    @Test
    void keepsTheLinkWorkingWhenThePasskeyIsCancelledAndThePageReloaded() throws Exception {
        Browser phone = browser();
        phone.start(FOUNDER, "Alex");
        phone.post_("/webauthn/register/options");

        var reloaded = phone.get_("/session");
        assertThat(Browser.<String>read(reloaded, "$.state")).isEqualTo("enrolling");
        assertThat(Browser.<String>read(reloaded, "$.enrolment.kind")).isEqualTo("founder");
        assertThat(Browser.<Boolean>read(reloaded, "$.enrolment.passkeyCreated"))
                .isFalse();

        Browser later = browser();
        assertThat(Browser.<String>read(later.preview(FOUNDER), "$.firstName")).isEqualTo("Alex");
        assertThat(later.start(FOUNDER, "Sam").getStatus()).isEqualTo(204);
        assertThat(phone.get_("/session").getStatus()).isEqualTo(401);
        SoftwareAuthenticator authenticator = new SoftwareAuthenticator();
        var options = later.post_("/webauthn/register/options");
        assertThat(Browser.<String>read(options, "$.user.name")).isEqualTo("Sam");
        later.post_("/webauthn/register", authenticator.register(options.getContentAsString()));
        later.complete();

        assertThat(count("select count(*) from member")).isEqualTo(1);
    }

    @Test
    void finishesAnEnrolmentCutAfterThePasskeyThroughASignIn() throws Exception {
        SoftwareAuthenticator authenticator = new SoftwareAuthenticator();
        Browser first = browser();
        first.start(FOUNDER, "Alex");
        first.register(authenticator);

        Browser reopened = browser();
        assertThat(reopened.signIn(authenticator).getStatus()).isEqualTo(200);
        var session = reopened.get_("/session");
        assertThat(Browser.<String>read(session, "$.state")).isEqualTo("enrolling");
        assertThat(Browser.<Boolean>read(session, "$.enrolment.passkeyCreated")).isTrue();
        assertThat(reopened.get_("/passkeys").getStatus()).isEqualTo(403);

        assertThat(reopened.complete()).isNotBlank();
        assertThat(Browser.<String>read(reopened.get_("/session"), "$.state")).isEqualTo("without-household");
        assertThat(first.get_("/session").getStatus()).isEqualTo(401);
        assertThat(browser().preview(FOUNDER).getStatus()).isEqualTo(422);
    }

    @Test
    void refusesTheCompletionBeforeThePasskey() throws Exception {
        Browser phone = browser();
        phone.start(FOUNDER, "Alex");

        var refused = phone.post_("/enrolments/completion");

        assertThat(refused.getStatus()).isEqualTo(422);
        assertThat(Browser.<String>read(refused, "$.code")).isEqualTo("passkey-missing");
    }

    @Test
    void addsASecondPasskeyAndDeletesOnlyDownToOne() throws Exception {
        Person alex = founder("Alex");
        Browser other = browser();
        other.signIn(alex.authenticator());
        SoftwareAuthenticator mac = new SoftwareAuthenticator();
        assertThat(alex.browser().register(mac).getStatus()).isEqualTo(200);

        assertThat(alex.browser().delete_("/passkeys/" + mac.credentialId()).getStatus())
                .isEqualTo(204);

        assertThat(other.get_("/session").getStatus()).isEqualTo(401);
        assertThat(alex.browser().get_("/session").getStatus()).isEqualTo(200);
        var last = alex.browser().delete_("/passkeys/" + alex.authenticator().credentialId());
        assertThat(Browser.<String>read(last, "$.code")).isEqualTo("last-passkey");
        assertThat(browser().signIn(mac).getStatus()).isEqualTo(401);
    }
}
