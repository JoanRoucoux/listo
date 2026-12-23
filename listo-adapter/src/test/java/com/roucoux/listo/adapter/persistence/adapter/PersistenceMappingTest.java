package com.roucoux.listo.adapter.persistence.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.roucoux.listo.adapter.persistence.entity.HouseholdEntity;
import com.roucoux.listo.adapter.persistence.entity.InvitationEntity;
import com.roucoux.listo.adapter.persistence.entity.MemberEntity;
import com.roucoux.listo.adapter.persistence.entity.PasskeyEntity;
import com.roucoux.listo.adapter.persistence.entity.PasskeyUserEntity;
import com.roucoux.listo.adapter.persistence.entity.StoreAisleEntity;
import com.roucoux.listo.adapter.persistence.entity.StoreEntity;
import com.roucoux.listo.adapter.persistence.repository.HouseholdJpaRepository;
import com.roucoux.listo.adapter.persistence.repository.InvitationJpaRepository;
import com.roucoux.listo.adapter.persistence.repository.MemberJpaRepository;
import com.roucoux.listo.adapter.persistence.repository.PasskeyJpaRepository;
import com.roucoux.listo.adapter.persistence.repository.PasskeyUserJpaRepository;
import com.roucoux.listo.adapter.persistence.repository.StoreAisleJpaRepository;
import com.roucoux.listo.adapter.persistence.repository.StoreJpaRepository;
import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Household;
import com.roucoux.listo.domain.model.Invitation;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.Passkey;
import com.roucoux.listo.domain.model.Store;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class PersistenceMappingTest {

    private static final Instant NOW = Instant.parse("2026-12-22T10:00:00Z");

    @Test
    void mapsAMemberBothWays() {
        MemberJpaRepository repository = mock();
        MemberPersistenceAdapter members = new MemberPersistenceAdapter(repository);
        Member alex = new Member(UUID.randomUUID(), "Alex", "Alex 2", UUID.randomUUID(), "a".repeat(64), NOW, NOW);
        ArgumentCaptor<MemberEntity> saved = ArgumentCaptor.captor();

        members.save(alex);
        verify(repository).save(saved.capture());
        when(repository.findById(alex.id())).thenReturn(Optional.of(saved.getValue()));
        when(repository.lockById(alex.id())).thenReturn(Optional.of(saved.getValue()));
        when(repository.findByUsername("Alex 2")).thenReturn(Optional.of(saved.getValue()));
        when(repository.findByRecoveryCodeHash("a".repeat(64))).thenReturn(Optional.of(saved.getValue()));
        when(repository.findUnenrolledFounder()).thenReturn(Optional.of(saved.getValue()));
        when(repository.findByHouseholdIdOrderByEnrolledAt(alex.householdId())).thenReturn(List.of(saved.getValue()));

        assertThat(members.findById(alex.id())).contains(alex);
        assertThat(members.lockById(alex.id())).contains(alex);
        assertThat(members.findByUsername("Alex 2")).contains(alex);
        assertThat(members.findByRecoveryCodeHash("a".repeat(64))).contains(alex);
        assertThat(members.findUnenrolledFounder()).contains(alex);
        assertThat(members.findByHousehold(alex.householdId())).containsExactly(alex);
    }

    @Test
    void mapsAnInvitationBothWays() {
        InvitationJpaRepository repository = mock();
        InvitationPersistenceAdapter invitations = new InvitationPersistenceAdapter(repository);
        Invitation invitation = new Invitation(
                UUID.randomUUID(),
                "b".repeat(64),
                UUID.randomUUID(),
                UUID.randomUUID(),
                NOW,
                NOW.plusSeconds(1),
                UUID.randomUUID(),
                NOW);
        ArgumentCaptor<InvitationEntity> saved = ArgumentCaptor.captor();

        invitations.save(invitation);
        verify(repository).save(saved.capture());
        when(repository.findByTokenHash("b".repeat(64))).thenReturn(Optional.of(saved.getValue()));
        when(repository.findByMemberId(invitation.memberId())).thenReturn(Optional.of(saved.getValue()));

        assertThat(invitations.findByTokenHash("b".repeat(64))).contains(invitation);
        assertThat(invitations.findByMemberId(invitation.memberId())).contains(invitation);
    }

    @Test
    void mapsAHouseholdAndItsStoreBothWays() {
        HouseholdJpaRepository households = mock();
        StoreJpaRepository stores = mock();
        StoreAisleJpaRepository aisles = mock();
        HouseholdPersistenceAdapter adapter = new HouseholdPersistenceAdapter(households, stores, aisles);
        Household home = new Household(UUID.randomUUID(), "Maison", NOW);
        Store store = new Store(UUID.randomUUID(), home.id(), "Marché", NOW, List.of(Aisle.FRESH));
        ArgumentCaptor<HouseholdEntity> savedHome = ArgumentCaptor.captor();
        ArgumentCaptor<StoreEntity> savedStore = ArgumentCaptor.captor();

        adapter.save(home);
        adapter.save(store);
        verify(households).save(savedHome.capture());
        verify(stores).save(savedStore.capture());
        verify(aisles).saveAll(anyList());
        when(households.findById(home.id())).thenReturn(Optional.of(savedHome.getValue()));
        when(stores.findByHouseholdIdAndRemovedAtIsNullOrderByCreatedAtAscIdAsc(home.id()))
                .thenReturn(List.of(savedStore.getValue()));
        when(stores.findByIdAndHouseholdIdAndRemovedAtIsNull(store.id(), home.id()))
                .thenReturn(Optional.of(savedStore.getValue()));
        when(aisles.findByStoreIdInOrderByStoreIdAscPositionAsc(List.of(store.id())))
                .thenReturn(List.of(new StoreAisleEntity(store.id(), "fresh", 0)));

        assertThat(adapter.findHousehold(home.id())).contains(home);
        assertThat(adapter.findStores(home.id())).containsExactly(store);
        assertThat(adapter.findStore(home.id(), store.id())).contains(store);
        assertThat(savedStore.getValue().foldedName()).isEqualTo("marche");
    }

    @Test
    void mapsPasskeysAndForgetsAUser() {
        PasskeyJpaRepository passkeys = mock();
        PasskeyUserJpaRepository users = mock();
        PasskeyPersistenceAdapter adapter = new PasskeyPersistenceAdapter(passkeys, users);
        PasskeyUserEntity user = new PasskeyUserEntity("handle", "Alex");
        List<PasskeyEntity> stored = List.of(new PasskeyEntity("key", "handle", "iPhone", Timestamp.from(NOW), null));
        when(passkeys.findByUsername("Alex")).thenReturn(stored);
        when(users.findByName("Alex")).thenReturn(Optional.of(user));

        assertThat(adapter.findPasskeysOf("Alex")).containsExactly(new Passkey("key", "iPhone", NOW, null));
        adapter.delete("key");
        adapter.forgetUser("Alex");

        verify(passkeys).deleteById("key");
        verify(passkeys).deleteAll(stored);
        verify(users).delete(user);
    }
}
