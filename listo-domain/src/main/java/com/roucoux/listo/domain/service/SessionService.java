package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.model.EnrolmentKind;
import com.roucoux.listo.domain.model.Household;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.RecoveryEntry;
import com.roucoux.listo.domain.model.SessionDescription;
import com.roucoux.listo.domain.port.in.DescribeSessionUseCase;
import com.roucoux.listo.domain.port.out.HouseholdRepositoryPort;
import com.roucoux.listo.domain.port.out.InvitationRepositoryPort;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.port.out.PasskeyRepositoryPort;
import java.util.UUID;

public class SessionService implements DescribeSessionUseCase {

    private final MemberRepositoryPort members;
    private final HouseholdRepositoryPort households;
    private final InvitationRepositoryPort invitations;
    private final PasskeyRepositoryPort passkeys;

    public SessionService(
            MemberRepositoryPort members,
            HouseholdRepositoryPort households,
            InvitationRepositoryPort invitations,
            PasskeyRepositoryPort passkeys) {
        this.members = members;
        this.households = households;
        this.invitations = invitations;
        this.passkeys = passkeys;
    }

    @Override
    public SessionDescription describe(UUID memberId, boolean enrolling, RecoveryEntry recovery, String ownPasskeyId) {
        Member member = members.findById(memberId).orElseThrow();
        Household household = member.householdId() == null
                ? null
                : households.findHousehold(member.householdId()).orElseThrow();
        return new SessionDescription(
                member, household, enrolling ? enrolmentOf(member, recovery, ownPasskeyId) : null);
    }

    private SessionDescription.Enrolment enrolmentOf(Member member, RecoveryEntry recovery, String ownPasskeyId) {
        boolean created = passkeys.findPasskeysOf(member.username()).stream()
                .anyMatch(passkey -> passkey.id().equals(ownPasskeyId));
        return new SessionDescription.Enrolment(kindOf(member, recovery), created);
    }

    private EnrolmentKind kindOf(Member member, RecoveryEntry recovery) {
        if (recovery != null) {
            return EnrolmentKind.RECOVERY;
        }
        return invitations.findByMemberId(member.id()).isPresent() ? EnrolmentKind.INVITATION : EnrolmentKind.FOUNDER;
    }
}
