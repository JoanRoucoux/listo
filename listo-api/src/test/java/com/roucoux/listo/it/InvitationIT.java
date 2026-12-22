package com.roucoux.listo.it;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class InvitationIT extends ApplicationSupport {

    @Test
    void letsOnlyTheFirstToCompleteInThroughOneLink() throws Exception {
        String token = invitationOf(founderWithHousehold("Alex"));
        Browser winner = browser();
        Browser loser = browser();
        SoftwareAuthenticator winning = new SoftwareAuthenticator();
        SoftwareAuthenticator losing = new SoftwareAuthenticator();
        winner.start(token, "Sam");
        loser.start(token, "Sam");
        assertThat(loser.register(losing).getStatus()).isEqualTo(200);
        assertThat(winner.register(winning).getStatus()).isEqualTo(200);

        winner.complete();

        assertThat(loser.get_("/session").getStatus()).isEqualTo(401);
        assertThat(loser.post_("/enrolments/completion").getStatus()).isEqualTo(401);
        assertThat(Browser.<String>read(browser().preview(token), "$.code")).isEqualTo("enrolment-link-unusable");
        assertThat(browser().start(token, "Robin").getStatus()).isEqualTo(422);
        assertThat(browser().signIn(losing).getStatus()).isEqualTo(401);
        assertThat(browser().signIn(winning).getStatus()).isEqualTo(200);
        assertThat(count("select count(*) from member")).isEqualTo(2);
    }

    @Test
    void refusesAnEnrollingSessionThatOutlivedSomebodyElsesCompletion() throws Exception {
        Browser phone = browser();
        phone.start(FOUNDER, "Alex");
        jdbc.sql("update member set enrolled_at = now()").update();

        assertThat(phone.post_("/webauthn/register/options").getStatus()).isEqualTo(401);
        assertThat(count("select count(*) from spring_session")).isZero();
    }

    @Test
    void refusesAnExpiredLink() throws Exception {
        String token = invitationOf(founderWithHousehold("Alex"));
        jdbc.sql("update invitation set expires_at = now() - interval '1 second'")
                .update();

        assertThat(browser().preview(token).getStatus()).isEqualTo(422);
        assertThat(browser().start(token, "Sam").getStatus()).isEqualTo(422);
    }

    @Test
    void joinsTheHouseholdAfterAPasskeyStoredThenASignIn() throws Exception {
        Person alex = founderWithHousehold("Alex");
        String token = invitationOf(alex);
        var preview = browser().preview(token);
        assertThat(Browser.<String>read(preview, "$.inviterFirstName")).isEqualTo("Alex");
        assertThat(Browser.<String>read(preview, "$.householdName")).isEqualTo("Maison");

        SoftwareAuthenticator authenticator = new SoftwareAuthenticator();
        Browser first = browser();
        first.start(token, "Sam");
        first.register(authenticator);
        Browser reopened = browser();
        reopened.signIn(authenticator);
        assertThat(Browser.<String>read(reopened.get_("/session"), "$.enrolment.kind"))
                .isEqualTo("invitation");
        reopened.complete();

        var session = reopened.get_("/session");
        assertThat(Browser.<String>read(session, "$.state")).isEqualTo("ready");
        assertThat(Browser.<String>read(session, "$.household.name")).isEqualTo("Maison");
        assertThat(Browser.<String>read(alex.browser().get_("/household/members"), "$[1].firstName"))
                .isEqualTo("Sam");
    }

    @Test
    void numbersTheSecondAlex() throws Exception {
        String token = invitationOf(founderWithHousehold("Alex"));
        Browser phone = browser();
        phone.start(token, "Alex");

        var options = phone.post_("/webauthn/register/options");

        assertThat(Browser.<String>read(options, "$.user.name")).isEqualTo("Alex 2");
    }
}
