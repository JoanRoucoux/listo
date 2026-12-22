package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.model.Household;
import com.roucoux.listo.domain.model.Invitation;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.Passkey;
import com.roucoux.listo.domain.model.Store;
import com.roucoux.listo.domain.port.out.HouseholdRepositoryPort;
import com.roucoux.listo.domain.port.out.InvitationRepositoryPort;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.port.out.PasskeyRepositoryPort;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

final class InMemory
        implements MemberRepositoryPort, InvitationRepositoryPort, HouseholdRepositoryPort, PasskeyRepositoryPort {

    final Map<UUID, Member> members = new LinkedHashMap<>();
    final Map<UUID, Invitation> invitations = new LinkedHashMap<>();
    final Map<UUID, Household> households = new LinkedHashMap<>();
    final Map<UUID, Store> stores = new LinkedHashMap<>();
    final Map<String, List<Passkey>> passkeys = new LinkedHashMap<>();
    final List<String> forgotten = new ArrayList<>();
    final MovingClock clock = new MovingClock();

    void addPasskey(String username, String id) {
        passkeys.computeIfAbsent(username, key -> new ArrayList<>())
                .add(new Passkey(id, "iPhone", clock.instant(), null));
    }

    List<String> passkeyIds(String username) {
        return findPasskeysOf(username).stream().map(Passkey::id).toList();
    }

    @Override
    public Optional<Member> findByUsername(String username) {
        return members.values().stream()
                .filter(member -> member.username().equals(username))
                .findFirst();
    }

    @Override
    public void lockEnrolments() {}

    @Override
    public Optional<Member> findById(UUID id) {
        return Optional.ofNullable(members.get(id));
    }

    @Override
    public Optional<Member> lockById(UUID id) {
        return findById(id);
    }

    @Override
    public Optional<Member> findByRecoveryCodeHash(String hash) {
        return members.values().stream()
                .filter(member -> hash.equals(member.recoveryCodeHash()))
                .findFirst();
    }

    @Override
    public Optional<Member> findUnenrolledFounder() {
        return members.values().stream()
                .filter(member ->
                        !member.isEnrolled() && findByMemberId(member.id()).isEmpty())
                .findFirst();
    }

    @Override
    public boolean anyEnrolled() {
        return members.values().stream().anyMatch(Member::isEnrolled);
    }

    @Override
    public boolean isUsernameTaken(String username, UUID exceptMemberId) {
        return members.values().stream()
                .anyMatch(member ->
                        member.username().equals(username) && !member.id().equals(exceptMemberId));
    }

    @Override
    public List<Member> findByHousehold(UUID householdId) {
        return members.values().stream()
                .filter(member -> Objects.equals(householdId, member.householdId()))
                .sorted(Comparator.comparing(Member::enrolledAt))
                .toList();
    }

    @Override
    public void save(Member member) {
        members.put(member.id(), member);
    }

    @Override
    public Optional<Invitation> findByTokenHash(String tokenHash) {
        return invitations.values().stream()
                .filter(invitation -> invitation.tokenHash().equals(tokenHash))
                .findFirst();
    }

    @Override
    public Optional<Invitation> findByMemberId(UUID memberId) {
        return invitations.values().stream()
                .filter(invitation -> memberId.equals(invitation.memberId()))
                .findFirst();
    }

    @Override
    public void save(Invitation invitation) {
        invitations.put(invitation.id(), invitation);
    }

    @Override
    public Optional<Household> findHousehold(UUID id) {
        return Optional.ofNullable(households.get(id));
    }

    @Override
    public Optional<Store> findStoreOf(UUID householdId) {
        return stores.values().stream()
                .filter(store -> store.householdId().equals(householdId))
                .findFirst();
    }

    @Override
    public void save(Household household) {
        households.put(household.id(), household);
    }

    @Override
    public void save(Store store) {
        stores.put(store.id(), store);
    }

    @Override
    public List<Passkey> findPasskeysOf(String username) {
        return List.copyOf(passkeys.getOrDefault(username, List.of()));
    }

    @Override
    public void delete(String passkeyId) {
        passkeys.values().forEach(list -> list.removeIf(passkey -> passkey.id().equals(passkeyId)));
    }

    @Override
    public void forgetUser(String username) {
        forgotten.add(username);
        passkeys.remove(username);
    }

    static final class MovingClock extends Clock {

        private Instant now = Instant.parse("2026-12-22T10:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
