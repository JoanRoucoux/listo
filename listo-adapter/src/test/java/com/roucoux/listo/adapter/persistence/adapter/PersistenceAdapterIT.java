package com.roucoux.listo.adapter.persistence.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.roucoux.listo.adapter.persistence.entity.PasskeyEntity;
import com.roucoux.listo.adapter.persistence.entity.PasskeyUserEntity;
import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Household;
import com.roucoux.listo.domain.model.Invitation;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.Store;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@Import({
    MemberPersistenceAdapter.class,
    InvitationPersistenceAdapter.class,
    HouseholdPersistenceAdapter.class,
    PasskeyPersistenceAdapter.class
})
class PersistenceAdapterIT {

    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.MILLIS);

    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

    static {
        POSTGRES.start();
    }

    @Autowired
    private MemberPersistenceAdapter members;

    @Autowired
    private InvitationPersistenceAdapter invitations;

    @Autowired
    private HouseholdPersistenceAdapter households;

    @Autowired
    private PasskeyPersistenceAdapter passkeys;

    @Autowired
    private TestEntityManager entities;

    @Test
    void findsTheMembersOfOneHouseholdOnly() {
        UUID home = household();
        UUID other = household();
        Member sam = member("Sam", home, NOW.plusSeconds(10));
        Member alex = member("Alex", home, NOW);
        member("Robin", other, NOW);

        assertThat(members.findByHousehold(home)).extracting(Member::id).containsExactly(alex.id(), sam.id());
    }

    @Test
    void tellsTheUnenrolledFounderFromAnInvitedMember() {
        UUID home = household();
        Member alex = member("Alex", home, NOW);
        Member invited = member("Sam", null, null);
        invitations.save(invitation(home, alex.id(), "a".repeat(64), invited.id()));

        assertThat(members.findUnenrolledFounder()).isEmpty();
        Member founder = member("Robin", null, null);
        assertThat(members.findUnenrolledFounder()).map(Member::id).contains(founder.id());
        assertThat(members.anyEnrolled()).isTrue();
        assertThat(invitations.findByTokenHash("a".repeat(64)))
                .map(Invitation::memberId)
                .contains(invited.id());
        members.lockEnrolments();
        assertThat(members.lockById(founder.id())).isPresent();
    }

    @Test
    void refusesASecondMemberWithTheSameUsername() {
        member("Alex", null, null);

        assertThat(members.isUsernameTaken("Alex", UUID.randomUUID())).isTrue();
        assertThatThrownBy(() -> {
                    member("Alex", null, null);
                    entities.flush();
                })
                .hasStackTraceContaining("username");
    }

    @Test
    void refusesASecondInvitationWithTheSameTokenHash() {
        UUID home = household();
        Member alex = member("Alex", home, NOW);
        invitations.save(invitation(home, alex.id(), "b".repeat(64), null));

        assertThatThrownBy(() -> {
                    invitations.save(invitation(home, alex.id(), "b".repeat(64), null));
                    entities.flush();
                })
                .hasStackTraceContaining("token_hash");
    }

    @Test
    void refusesASecondMemberWithTheSameRecoveryCodeHash() {
        members.save(new Member(UUID.randomUUID(), "Alex", "Alex", null, "c".repeat(64), NOW, NOW));

        assertThatThrownBy(() -> {
                    members.save(new Member(UUID.randomUUID(), "Sam", "Sam", null, "c".repeat(64), NOW, NOW));
                    entities.flush();
                })
                .hasStackTraceContaining("recovery_code_hash");
    }

    @Test
    void keepsTheAislesInWalkingOrder() {
        UUID home = household();
        households.save(new Store(
                UUID.randomUUID(), home, "Marché", NOW, List.of(Aisle.BAKERY, Aisle.FRUITS_VEGETABLES, Aisle.FRESH)));
        entities.flush();
        entities.clear();

        assertThat(households.findStores(home).stream().findFirst())
                .map(Store::aisles)
                .contains(List.of(Aisle.BAKERY, Aisle.FRUITS_VEGETABLES, Aisle.FRESH));
        assertThat(households.findStores(UUID.randomUUID()).stream().findFirst())
                .isEmpty();
    }

    @Test
    void listsDeletesAndForgetsThePasskeysOfOneUsername() {
        entities.persist(new PasskeyUserEntity("handle-alex", "Alex"));
        entities.persist(new PasskeyUserEntity("handle-sam", "Sam"));
        entities.persist(new PasskeyEntity("new", "handle-alex", "Mac", Timestamp.from(NOW.plusSeconds(5)), null));
        entities.persist(new PasskeyEntity("old", "handle-alex", "iPhone", Timestamp.from(NOW), null));
        entities.persist(new PasskeyEntity("sam", "handle-sam", "iPad", Timestamp.from(NOW), null));

        assertThat(passkeys.findPasskeysOf("Alex")).extracting("id").containsExactly("old", "new");

        passkeys.delete("old");
        assertThat(passkeys.findPasskeysOf("Alex")).extracting("id").containsExactly("new");

        passkeys.forgetUser("Alex");
        assertThat(passkeys.findPasskeysOf("Alex")).isEmpty();
        assertThat(passkeys.findPasskeysOf("Sam")).extracting("id").containsExactly("sam");
    }

    private UUID household() {
        UUID id = UUID.randomUUID();
        households.save(new Household(id, "Maison", NOW));
        return id;
    }

    private Member member(String name, UUID householdId, Instant enrolledAt) {
        Member member = new Member(UUID.randomUUID(), name, name, householdId, null, NOW, enrolledAt);
        members.save(member);
        return member;
    }

    private static Invitation invitation(UUID householdId, UUID invitedBy, String hash, UUID memberId) {
        return new Invitation(
                UUID.randomUUID(), hash, householdId, invitedBy, NOW, NOW.plusSeconds(60), memberId, null);
    }
}
