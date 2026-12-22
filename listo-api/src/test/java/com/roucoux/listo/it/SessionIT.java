package com.roucoux.listo.it;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

@ExtendWith(OutputCaptureExtension.class)
class SessionIT extends ApplicationSupport {

    private static final int NINETY_DAYS = 90 * 24 * 60 * 60;

    private static final int FIFTEEN_MINUTES = 15 * 60;

    @Test
    void givesAQuarterOfAnHourBeforeAndNinetyDaysAfter() throws Exception {
        Browser phone = browser();
        SoftwareAuthenticator authenticator = new SoftwareAuthenticator();
        String cookie = sessionCookie(phone.start(FOUNDER, "Alex"));

        assertThat(cookie)
                .contains("Secure")
                .contains("HttpOnly")
                .contains("Path=/;")
                .containsIgnoringCase("SameSite=Strict")
                .contains("Max-Age=" + NINETY_DAYS)
                .doesNotContain("Domain=");
        assertThat(lifetimes()).containsExactly(FIFTEEN_MINUTES);

        phone.register(authenticator);
        String before = sessionCookie(phone.post_("/enrolments/completion"));
        assertThat(before.split(";")[0]).isNotEqualTo(cookie.split(";")[0]);
        assertThat(lifetimes()).containsExactly(NINETY_DAYS);

        phone.post_("/logout");
        phone.signIn(authenticator);
        assertThat(lifetimes()).containsExactly(NINETY_DAYS);
    }

    @Test
    void slidesTheCookieOfAMemberEachTimeTheSessionIsRead() throws Exception {
        Person alex = founder("Alex");

        assertThat(sessionCookie(alex.browser().get_("/session"))).contains("Max-Age=" + NINETY_DAYS);
    }

    @Test
    void keepsAQuarterOfAnHourForASignInThatIsNotEnrolled() throws Exception {
        SoftwareAuthenticator authenticator = new SoftwareAuthenticator();
        Browser first = browser();
        first.start(FOUNDER, "Alex");
        first.register(authenticator);
        jdbc.sql("delete from spring_session").update();

        browser().signIn(authenticator);

        assertThat(lifetimes()).containsOnly(FIFTEEN_MINUTES);
    }

    @Test
    void allocatesNoSessionToAnAnonymousRequest() throws Exception {
        Browser anonymous = browser();

        anonymous.get_("/session");
        anonymous.preview(FOUNDER);
        anonymous.start("wrong", "Alex");
        anonymous.recover("wrong");
        anonymous.post_("/webauthn/register/options");
        anonymous.post_("/logout");

        assertThat(anonymous.hasSessionCookie()).isFalse();
        assertThat(count("select count(*) from spring_session")).isZero();
        anonymous.post_("/webauthn/authenticate/options");
        assertThat(count("select count(*) from spring_session")).isEqualTo(1);
    }

    @Test
    void logsAFailedSignInWithTheAddressBehindTheProxy(CapturedOutput output) throws Exception {
        Person alex = founder("Alex");
        jdbc.sql("delete from user_credentials").update();
        Browser stranger = browser();
        var options = stranger.post_("/webauthn/authenticate/options");

        var refused = stranger.send(MockMvcRequestBuilders.post("/login/webauthn")
                .header("X-Forwarded-For", "203.0.113.7")
                .contentType(MediaType.APPLICATION_JSON)
                .content(alex.authenticator().sign(options.getContentAsString())));

        assertThat(refused.getStatus()).isEqualTo(401);
        assertThat(refused.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(output.getAll())
                .contains("authentication failed from 203.0.113.7: BadCredentialsException")
                .doesNotContain("at org.springframework.security");
    }

    private static String sessionCookie(MockHttpServletResponse response) {
        return response.getHeaders(HttpHeaders.SET_COOKIE).stream()
                .filter(header -> header.startsWith(Browser.SESSION_COOKIE + "="))
                .reduce((first, last) -> last)
                .orElseThrow();
    }

    private List<Integer> lifetimes() {
        return jdbc.sql("select max_inactive_interval from spring_session")
                .query(Integer.class)
                .list();
    }
}
