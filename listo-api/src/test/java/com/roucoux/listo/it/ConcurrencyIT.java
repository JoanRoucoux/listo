package com.roucoux.listo.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import com.roucoux.listo.domain.model.Household;
import com.roucoux.listo.domain.port.out.HouseholdRepositoryPort;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.port.out.PasskeyRepositoryPort;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.web.webauthn.management.PublicKeyCredentialUserEntityRepository;
import org.springframework.security.web.webauthn.management.UserCredentialRepository;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

class ConcurrencyIT extends ApplicationSupport {

    @MockitoSpyBean
    MemberRepositoryPort members;

    @MockitoSpyBean
    UserCredentialRepository credentials;

    @MockitoSpyBean
    PasskeyRepositoryPort passkeys;

    @MockitoSpyBean
    HouseholdRepositoryPort households;

    @MockitoSpyBean
    PublicKeyCredentialUserEntityRepository userEntities;

    @Test
    void createsOneFounderForTwoStartsAtOnce() throws Exception {
        Browser one = browser();
        Browser two = browser();
        doAnswer(Race.meeting()).when(members).findUnenrolledFounder();

        Race.between(() -> one.start(FOUNDER, "Alex"), () -> two.start(FOUNDER, "Sam"));

        assertThat(count("select count(*) from member")).isEqualTo(1);
    }

    @Test
    void doesNotCreateASecondFounderWhileTheFirstOneCompletes() throws Exception {
        Browser phone = browser();
        phone.start(FOUNDER, "Alex");
        phone.register(new SoftwareAuthenticator());
        AtomicReference<Future<?>> completion = new AtomicReference<>();
        try (ExecutorService thread = Executors.newSingleThreadExecutor()) {
            doAnswer(Race.during(() -> phone.post_("/enrolments/completion"), completion, thread))
                    .when(members)
                    .anyEnrolled();

            browser().start(FOUNDER, "Sam");

            completion.get().get(30, TimeUnit.SECONDS);
        }
        assertThat(count("select count(*) from member")).isEqualTo(1);
    }

    @Test
    void doesNotRenameAFounderWhosePasskeyIsBeingStored() throws Exception {
        Browser phone = browser();
        phone.start(FOUNDER, "Alex");
        AtomicReference<Future<?>> restart = new AtomicReference<>();
        try (ExecutorService thread = Executors.newSingleThreadExecutor()) {
            doAnswer(Race.during(() -> browser().start(FOUNDER, "Sam"), restart, thread))
                    .when(credentials)
                    .save(any());

            phone.register(new SoftwareAuthenticator());

            restart.get().get(30, TimeUnit.SECONDS);
        }
        assertThat(count("select count(*) from member where first_name = 'Alex'"))
                .isEqualTo(1);
    }

    @Test
    void leavesNoStrayKeyStoredWhileSomebodyElseCompletes() throws Exception {
        String token = invitationOf(founderWithHousehold("Alex"));
        Browser winner = browser();
        Browser loser = browser();
        SoftwareAuthenticator losing = new SoftwareAuthenticator();
        winner.start(token, "Sam");
        loser.start(token, "Sam");
        winner.register(new SoftwareAuthenticator());
        AtomicReference<Future<?>> completion = new AtomicReference<>();
        try (ExecutorService thread = Executors.newSingleThreadExecutor()) {
            doAnswer(Race.during(() -> winner.post_("/enrolments/completion"), completion, thread))
                    .when(credentials)
                    .save(any());

            loser.register(losing);

            completion.get().get(30, TimeUnit.SECONDS);
        }
        assertThat(count("select count(*) from user_credentials where credential_id = '" + losing.credentialId() + "'"))
                .isZero();
    }

    @Test
    void letsOneOfTwoCompletionsAtOnceIn() throws Exception {
        String token = invitationOf(founderWithHousehold("Alex"));
        Browser one = browser();
        Browser two = browser();
        one.start(token, "Sam");
        two.start(token, "Sam");
        one.register(new SoftwareAuthenticator());
        two.register(new SoftwareAuthenticator());
        doAnswer(Race.meeting()).when(passkeys).findPasskeysOf("Sam");

        var answers =
                Race.between(() -> one.post_("/enrolments/completion"), () -> two.post_("/enrolments/completion"));

        assertThat(answers).extracting(MockHttpServletResponse::getStatus).containsExactlyInAnyOrder(200, 422);
        assertThat(count("select count(*) from user_credentials")).isEqualTo(2);
    }

    @Test
    void keepsOnePasskeyWhenTheLastTwoAreDeletedAtOnce() throws Exception {
        Person alex = founder("Alex");
        SoftwareAuthenticator second = new SoftwareAuthenticator();
        alex.browser().register(second);
        Browser other = browser();
        other.signIn(second);
        doAnswer(Race.meeting()).when(passkeys).findPasskeysOf("Alex");

        var answers = Race.between(
                () -> alex.browser().delete_("/passkeys/" + second.credentialId()),
                () -> other.delete_("/passkeys/" + alex.authenticator().credentialId()));

        assertThat(answers).extracting(MockHttpServletResponse::getStatus).containsExactlyInAnyOrder(204, 422);
        assertThat(count("select count(*) from user_credentials")).isEqualTo(1);
    }

    @Test
    void createsOneHouseholdForTwoRequestsAtOnce() throws Exception {
        Person alex = founder("Alex");
        Browser other = browser();
        other.signIn(alex.authenticator());
        doAnswer(Race.meeting()).when(households).save(any(Household.class));
        String creation = "{\"name\":\"Maison\",\"storeName\":\"Marché\",\"aisles\":[\"bakery\"]}";

        var answers = Race.between(
                () -> alex.browser().post_("/household", creation), () -> other.post_("/household", creation));

        assertThat(answers).extracting(MockHttpServletResponse::getStatus).containsExactlyInAnyOrder(201, 422);
        assertThat(count("select count(*) from household")).isEqualTo(1);
    }

    @Test
    void createsOneWebAuthnUserForParallelCreationOptions() throws Exception {
        Browser one = browser();
        Browser two = browser();
        one.start(FOUNDER, "Alex");
        two.start(FOUNDER, "Alex");
        doAnswer(Race.meeting()).when(userEntities).findByUsername("Alex");

        var answers = Race.between(
                () -> one.post_("/webauthn/register/options"), () -> two.post_("/webauthn/register/options"));

        assertThat(answers).extracting(MockHttpServletResponse::getStatus).containsExactly(200, 200);
        assertThat(count("select count(*) from user_entities")).isEqualTo(1);
        assertThat(browser().start(FOUNDER, "Sam").getStatus()).isEqualTo(204);
    }
}
