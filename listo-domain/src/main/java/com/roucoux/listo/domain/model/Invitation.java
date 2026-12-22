package com.roucoux.listo.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

public record Invitation(
        UUID id,
        String tokenHash,
        UUID householdId,
        UUID invitedBy,
        Instant createdAt,
        Instant expiresAt,
        UUID memberId,
        Instant usedAt) {

    public static final Duration VALIDITY = Duration.ofDays(7);

    public boolean isUsableAt(Instant now) {
        return usedAt == null && expiresAt.isAfter(now);
    }

    public Invitation acceptedBy(UUID newMemberId) {
        return new Invitation(id, tokenHash, householdId, invitedBy, createdAt, expiresAt, newMemberId, usedAt);
    }

    public Invitation usedAt(Instant now) {
        return new Invitation(id, tokenHash, householdId, invitedBy, createdAt, expiresAt, memberId, now);
    }
}
