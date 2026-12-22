package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.exception.business.HouseholdExistsException;
import com.roucoux.listo.domain.exception.business.HouseholdMissingException;
import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Household;
import com.roucoux.listo.domain.model.Invitation;
import com.roucoux.listo.domain.model.IssuedInvitation;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.Names;
import com.roucoux.listo.domain.model.SecretToken;
import com.roucoux.listo.domain.model.Store;
import com.roucoux.listo.domain.port.in.CreateHouseholdUseCase;
import com.roucoux.listo.domain.port.in.CreateInvitationUseCase;
import com.roucoux.listo.domain.port.in.GetStoreUseCase;
import com.roucoux.listo.domain.port.in.ListMembersUseCase;
import com.roucoux.listo.domain.port.out.HouseholdRepositoryPort;
import com.roucoux.listo.domain.port.out.InvitationRepositoryPort;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.random.RandomGenerator;

public class HouseholdService
        implements CreateHouseholdUseCase, ListMembersUseCase, CreateInvitationUseCase, GetStoreUseCase {

    private final MemberRepositoryPort members;
    private final HouseholdRepositoryPort households;
    private final InvitationRepositoryPort invitations;
    private final Clock clock;
    private final RandomGenerator random;

    public HouseholdService(
            MemberRepositoryPort members,
            HouseholdRepositoryPort households,
            InvitationRepositoryPort invitations,
            Clock clock,
            RandomGenerator random) {
        this.members = members;
        this.households = households;
        this.invitations = invitations;
        this.clock = clock;
        this.random = random;
    }

    @Override
    public Household create(UUID memberId, String name, String storeName, List<Aisle> aisles) {
        Member member = members.lockById(memberId).orElseThrow();
        if (member.householdId() != null) {
            throw new HouseholdExistsException();
        }
        Household household = new Household(UUID.randomUUID(), Names.normalize(name), clock.instant());
        households.save(household);
        households.save(new Store(
                UUID.randomUUID(), household.id(), Names.normalize(storeName), household.createdAt(), aisles));
        members.save(member.joining(household.id()));
        return household;
    }

    @Override
    public List<Member> members(UUID memberId) {
        return members.findByHousehold(householdOf(memberId));
    }

    @Override
    public IssuedInvitation invite(UUID memberId) {
        UUID householdId = householdOf(memberId);
        SecretToken token = SecretToken.generate(random);
        Instant now = clock.instant();
        Instant expiresAt = now.plus(Invitation.VALIDITY);
        invitations.save(
                new Invitation(UUID.randomUUID(), token.hash(), householdId, memberId, now, expiresAt, null, null));
        return new IssuedInvitation(token, expiresAt);
    }

    @Override
    public Store store(UUID memberId) {
        return households.findStoreOf(householdOf(memberId)).orElseThrow();
    }

    private UUID householdOf(UUID memberId) {
        Member member = members.findById(memberId).orElseThrow();
        if (member.householdId() == null) {
            throw new HouseholdMissingException();
        }
        return member.householdId();
    }
}
