package com.roucoux.listo.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.web.webauthn.management.UserCredentialRepository;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionOperations;

@Import(HeldBody.class)
class InFlightIT extends ApplicationSupport {

    @MockitoSpyBean
    UserCredentialRepository credentials;

    @org.springframework.beans.factory.annotation.Autowired
    TransactionOperations transactions;

    @Test
    void storesNoKeyWhoseBodyArrivesAfterSomebodyElseCompleted() throws Exception {
        String token = invitationOf(founderWithHousehold("Alex"));
        Browser winner = browser();
        Browser loser = browser();
        SoftwareAuthenticator winning = new SoftwareAuthenticator();
        SoftwareAuthenticator losing = new SoftwareAuthenticator();
        winner.start(token, "Sam");
        loser.start(token, "Sam");
        String options = loser.post_("/webauthn/register/options").getContentAsString();
        HeldBody.MEANWHILE.set(() -> {
            winner.register(winning);
            return winner.complete();
        });

        MockHttpServletResponse late = loser.post_("/webauthn/register", losing.register(options));

        assertThat(late.getStatus()).isEqualTo(401);
        assertThat(count("select count(*) from user_credentials where credential_id = '" + losing.credentialId() + "'"))
                .isZero();
        assertThat(browser().signIn(losing).getStatus()).isEqualTo(401);
    }

    @Test
    void storesNoKeyWhoseBodyArrivesAfterADeletionEndedTheSession() throws Exception {
        Person alex = founder("Alex");
        SoftwareAuthenticator second = new SoftwareAuthenticator();
        alex.browser().register(second);
        Browser lost = browser();
        lost.signIn(second);
        SoftwareAuthenticator planted = new SoftwareAuthenticator();
        String options = lost.post_("/webauthn/register/options").getContentAsString();
        HeldBody.MEANWHILE.set(() -> alex.browser().delete_("/passkeys/" + second.credentialId()));

        MockHttpServletResponse late = lost.post_("/webauthn/register", planted.register(options));

        assertThat(late.getStatus()).isEqualTo(401);
        assertThat(count("select count(*) from user_credentials")).isEqualTo(1);
        assertThat(browser().signIn(planted).getStatus()).isEqualTo(401);
    }

    @Test
    void doesNotPutADeletedPasskeyBackWhenItIsSigningIn() throws Exception {
        Person alex = founder("Alex");
        SoftwareAuthenticator second = new SoftwareAuthenticator();
        alex.browser().register(second);
        Browser signingIn = browser();
        try (ExecutorService thread = Executors.newSingleThreadExecutor()) {
            AtomicReference<Future<MockHttpServletResponse>> deletion = new AtomicReference<>();
            doAnswer(invocation -> {
                        Object found = invocation.callRealMethod();
                        if (deletion.get() == null) {
                            deletion.set(
                                    thread.submit(() -> alex.browser().delete_("/passkeys/" + second.credentialId())));
                            try {
                                deletion.get().get(2, TimeUnit.SECONDS);
                            } catch (TimeoutException waitingForTheSignIn) {
                                return found;
                            }
                        }
                        return found;
                    })
                    .when(credentials)
                    .findByCredentialId(org.mockito.ArgumentMatchers.argThat(
                            id -> id != null && id.toBase64UrlString().equals(second.credentialId())));

            signingIn.signIn(second);

            assertThat(deletion.get().get(30, TimeUnit.SECONDS).getStatus()).isEqualTo(204);
        }
        assertThat(count("select count(*) from user_credentials")).isEqualTo(1);
    }

    @Test
    void storesCredentialsInTheTransactionOfTheCaller() throws Exception {
        founder("Alex");
        var stored = credentials.findByCredentialId(org.springframework.security.web.webauthn.api.Bytes.fromBase64(
                jdbc.sql("select credential_id from user_credentials")
                        .query(String.class)
                        .single()));

        transactions.executeWithoutResult(transaction -> {
            credentials.delete(stored.getCredentialId());
            transaction.setRollbackOnly();
        });

        assertThat(count("select count(*) from user_credentials")).isEqualTo(1);
    }
}
