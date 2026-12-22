package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.exception.business.EnrolmentLinkUnusableException;
import com.roucoux.listo.domain.exception.business.PasskeyMissingException;
import com.roucoux.listo.domain.model.Completion;
import com.roucoux.listo.domain.model.EnrolmentKind;
import com.roucoux.listo.domain.model.EnrolmentPreview;
import com.roucoux.listo.domain.model.Household;
import com.roucoux.listo.domain.model.Invitation;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.Names;
import com.roucoux.listo.domain.model.Passkey;
import com.roucoux.listo.domain.model.RecoveryCode;
import com.roucoux.listo.domain.model.RecoveryEntry;
import com.roucoux.listo.domain.model.SecretToken;
import com.roucoux.listo.domain.port.in.CompleteEnrolmentUseCase;
import com.roucoux.listo.domain.port.in.PreviewEnrolmentUseCase;
import com.roucoux.listo.domain.port.in.StartEnrolmentUseCase;
import com.roucoux.listo.domain.port.out.HouseholdRepositoryPort;
import com.roucoux.listo.domain.port.out.InvitationRepositoryPort;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.port.out.PasskeyRepositoryPort;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.random.RandomGenerator;

public class EnrolmentService implements PreviewEnrolmentUseCase, StartEnrolmentUseCase, CompleteEnrolmentUseCase {

    private final MemberRepositoryPort members;
    private final InvitationRepositoryPort invitations;
    private final HouseholdRepositoryPort households;
    private final PasskeyRepositoryPort passkeys;
    private final Clock clock;
    private final RandomGenerator random;
    private final byte[] founderToken;

    public EnrolmentService(
            MemberRepositoryPort members,
            InvitationRepositoryPort invitations,
            HouseholdRepositoryPort households,
            PasskeyRepositoryPort passkeys,
            Clock clock,
            RandomGenerator random,
            String founderToken) {
        if (founderToken == null || founderToken.isBlank()) {
            throw new IllegalStateException("The founder token must not be blank");
        }
        this.members = members;
        this.invitations = invitations;
        this.households = households;
        this.passkeys = passkeys;
        this.clock = clock;
        this.random = random;
        this.founderToken = founderToken.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public EnrolmentPreview preview(String token) {
        if (isFounderToken(token)) {
            requireNobodyEnrolled();
            String firstName =
                    members.findUnenrolledFounder().map(Member::firstName).orElse(null);
            return new EnrolmentPreview(EnrolmentKind.FOUNDER, null, null, firstName);
        }
        Invitation invitation = invitations
                .findByTokenHash(new SecretToken(token).hash())
                .filter(found -> found.isUsableAt(clock.instant()))
                .orElseThrow(EnrolmentLinkUnusableException::new);
        String inviter =
                members.findById(invitation.invitedBy()).map(Member::firstName).orElse(null);
        String household = households
                .findHousehold(invitation.householdId())
                .map(Household::name)
                .orElse(null);
        String firstName = Optional.ofNullable(invitation.memberId())
                .flatMap(members::findById)
                .map(Member::firstName)
                .orElse(null);
        return new EnrolmentPreview(EnrolmentKind.INVITATION, inviter, household, firstName);
    }

    @Override
    public Member start(String token, String firstName) {
        members.lockEnrolments();
        String name = Names.normalize(firstName);
        if (isFounderToken(token)) {
            requireNobodyEnrolled();
            return members.findUnenrolledFounder()
                    .map(founder -> resume(members.lockById(founder.id()).orElseThrow(), name))
                    .orElseGet(() -> create(name));
        }
        Invitation invitation = invitations
                .findByTokenHash(new SecretToken(token).hash())
                .filter(found -> found.isUsableAt(clock.instant()))
                .orElseThrow(EnrolmentLinkUnusableException::new);
        if (invitation.memberId() != null) {
            return resume(members.lockById(invitation.memberId()).orElseThrow(), name);
        }
        Member member = create(name);
        invitations.save(invitation.acceptedBy(member.id()));
        return member;
    }

    @Override
    public Completion complete(UUID memberId, RecoveryEntry recovery, String ownPasskeyId) {
        members.lockEnrolments();
        Member member = members.lockById(memberId).orElseThrow(EnrolmentLinkUnusableException::new);
        List<String> stored = passkeys.findPasskeysOf(member.username()).stream()
                .map(Passkey::id)
                .toList();
        if (recovery == null) {
            member = completeLink(member, stored, ownPasskeyId);
        } else {
            requireRecovery(member, recovery, stored, ownPasskeyId);
        }
        RecoveryCode code = RecoveryCode.generate(random);
        Member enrolled = member.enrolled(code.hash(), clock.instant());
        members.save(enrolled);
        return new Completion(enrolled, code);
    }

    private Member completeLink(Member member, List<String> stored, String ownPasskeyId) {
        if (member.isEnrolled()) {
            throw new EnrolmentLinkUnusableException();
        }
        Optional<Invitation> invitation = invitations.findByMemberId(member.id());
        if (invitation.filter(found -> found.usedAt() != null).isPresent()
                || (invitation.isEmpty() && members.anyEnrolled())) {
            throw new EnrolmentLinkUnusableException();
        }
        requireOwn(stored, ownPasskeyId);
        stored.stream().filter(id -> !id.equals(ownPasskeyId)).forEach(passkeys::delete);
        if (invitation.isEmpty()) {
            return member;
        }
        Instant now = clock.instant();
        invitations.save(invitation.get().usedAt(now));
        return member.joining(invitation.get().householdId());
    }

    private void requireRecovery(Member member, RecoveryEntry recovery, List<String> stored, String ownPasskeyId) {
        if (member.recoveryCodeHash() != null) {
            if (!recovery.codeHash().equals(member.recoveryCodeHash())) {
                throw new EnrolmentLinkUnusableException();
            }
            throw new PasskeyMissingException();
        }
        requireOwn(stored, ownPasskeyId);
    }

    private static void requireOwn(List<String> stored, String ownPasskeyId) {
        if (!stored.contains(ownPasskeyId)) {
            throw new PasskeyMissingException();
        }
    }

    private boolean isFounderToken(String token) {
        return MessageDigest.isEqual(founderToken, token.getBytes(StandardCharsets.UTF_8));
    }

    private void requireNobodyEnrolled() {
        if (members.anyEnrolled()) {
            throw new EnrolmentLinkUnusableException();
        }
    }

    private Member create(String firstName) {
        UUID id = UUID.randomUUID();
        Member member = new Member(id, firstName, freeUsername(firstName, id), null, null, clock.instant(), null);
        members.save(member);
        return member;
    }

    private Member resume(Member member, String firstName) {
        if (member.firstName().equals(firstName)
                || !passkeys.findPasskeysOf(member.username()).isEmpty()) {
            return member;
        }
        passkeys.forgetUser(member.username());
        Member renamed = member.named(firstName, freeUsername(firstName, member.id()));
        members.save(renamed);
        return renamed;
    }

    private String freeUsername(String firstName, UUID memberId) {
        String username = firstName;
        for (int number = 2; members.isUsernameTaken(username, memberId); number++) {
            username = firstName + " " + number;
        }
        return username;
    }
}
