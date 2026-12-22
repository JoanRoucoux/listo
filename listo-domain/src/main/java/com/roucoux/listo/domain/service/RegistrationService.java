package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.RecoveryEntry;
import com.roucoux.listo.domain.model.SessionClaim;
import com.roucoux.listo.domain.port.in.RegisterPasskeyUseCase;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.port.out.PasskeyRepositoryPort;
import java.util.UUID;

public class RegistrationService implements RegisterPasskeyUseCase {

    private final MemberRepositoryPort members;
    private final PasskeyRepositoryPort passkeys;

    public RegistrationService(MemberRepositoryPort members, PasskeyRepositoryPort passkeys) {
        this.members = members;
        this.passkeys = passkeys;
    }

    public boolean stillOpen(SessionClaim claim) {
        return isOpen(claim);
    }

    @Override
    public boolean isOpen(SessionClaim claim) {
        return members.findById(claim.memberId())
                .filter(member -> allows(member, claim))
                .isPresent();
    }

    @Override
    public boolean lockIfOpen(SessionClaim claim) {
        return members.lockById(claim.memberId())
                .filter(member -> allows(member, claim))
                .isPresent();
    }

    @Override
    public void registered(UUID memberId, RecoveryEntry recovery) {
        if (recovery == null) {
            return;
        }
        members.findById(memberId)
                .filter(member -> recovery.codeHash().equals(member.recoveryCodeHash()))
                .ifPresent(member -> members.save(member.withRecoveryCodeHash(null)));
    }

    private boolean allows(Member member, SessionClaim claim) {
        if (!member.username().equals(claim.username())) {
            return false;
        }
        if (claim.openingPasskeyId() != null && !owns(member, claim.openingPasskeyId())) {
            return false;
        }
        if (!claim.enrolling()) {
            return true;
        }
        if (claim.recovery() == null) {
            return !member.isEnrolled();
        }
        if (member.recoveryCodeHash() != null) {
            return claim.recovery().codeHash().equals(member.recoveryCodeHash());
        }
        return owns(member, claim.ownPasskeyId());
    }

    private boolean owns(Member member, String passkeyId) {
        return passkeys.findPasskeysOf(member.username()).stream()
                .anyMatch(passkey -> passkey.id().equals(passkeyId));
    }
}
