package com.roucoux.listo.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;

import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

class SignInInFlightIT extends ApplicationSupport {

    @MockitoSpyBean
    MemberRepositoryPort members;

    @Test
    void opensNothingForAPasskeyTheCompletionDeletedDuringTheSignIn() throws Exception {
        String token = invitationOf(founderWithHousehold("Alex"));
        Browser winner = browser();
        Browser loser = browser();
        SoftwareAuthenticator losing = new SoftwareAuthenticator();
        winner.start(token, "Sam");
        loser.start(token, "Sam");
        loser.register(losing);
        winner.register(new SoftwareAuthenticator());
        beforeTheAuthorityIsReadFor("Sam", () -> winner.post_("/enrolments/completion"));
        Browser late = browser();

        late.signIn(losing);

        assertThat(late.get_("/passkeys").getStatus()).isEqualTo(401);
        assertThat(late.register(new SoftwareAuthenticator()).getStatus()).isEqualTo(401);
        assertThat(count("select count(*) from user_credentials")).isEqualTo(2);
    }

    @Test
    void opensNothingForAPasskeyDeletedDuringTheSignIn() throws Exception {
        Person alex = founder("Alex");
        SoftwareAuthenticator second = new SoftwareAuthenticator();
        alex.browser().register(second);
        beforeTheAuthorityIsReadFor("Alex", () -> alex.browser().delete_("/passkeys/" + second.credentialId()));
        Browser lost = browser();

        lost.signIn(second);

        assertThat(lost.get_("/passkeys").getStatus()).isEqualTo(401);
        assertThat(lost.register(new SoftwareAuthenticator()).getStatus()).isEqualTo(401);
        assertThat(count("select count(*) from user_credentials")).isEqualTo(1);
    }

    @Test
    void endsTheSessionThatDeletesThePasskeyWhichOpenedIt() throws Exception {
        Person alex = founder("Alex");
        SoftwareAuthenticator second = new SoftwareAuthenticator();
        alex.browser().register(second);

        assertThat(alex.browser()
                        .delete_("/passkeys/" + alex.authenticator().credentialId())
                        .getStatus())
                .isEqualTo(204);

        assertThat(alex.browser().get_("/session").getStatus()).isEqualTo(401);
    }

    private void beforeTheAuthorityIsReadFor(String username, Callable<?> meanwhile) {
        AtomicBoolean done = new AtomicBoolean();
        doAnswer(invocation -> {
                    if (!done.getAndSet(true)) {
                        try (ExecutorService thread = Executors.newSingleThreadExecutor()) {
                            thread.submit(meanwhile).get(30, TimeUnit.SECONDS);
                        }
                    }
                    return invocation.callRealMethod();
                })
                .when(members)
                .findByUsername(username);
    }
}
