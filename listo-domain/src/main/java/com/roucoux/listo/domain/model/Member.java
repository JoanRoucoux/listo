package com.roucoux.listo.domain.model;

import java.time.Instant;
import java.util.UUID;

public record Member(
        UUID id,
        String firstName,
        String username,
        UUID householdId,
        String recoveryCodeHash,
        Instant createdAt,
        Instant enrolledAt) {

    public boolean isEnrolled() {
        return enrolledAt != null;
    }

    public Member named(String newFirstName, String newUsername) {
        return new Member(id, newFirstName, newUsername, householdId, recoveryCodeHash, createdAt, enrolledAt);
    }

    public Member joining(UUID newHouseholdId) {
        return new Member(id, firstName, username, newHouseholdId, recoveryCodeHash, createdAt, enrolledAt);
    }

    public Member enrolled(String newRecoveryCodeHash, Instant now) {
        Instant since = enrolledAt == null ? now : enrolledAt;
        return new Member(id, firstName, username, householdId, newRecoveryCodeHash, createdAt, since);
    }

    public Member withRecoveryCodeHash(String newRecoveryCodeHash) {
        return new Member(id, firstName, username, householdId, newRecoveryCodeHash, createdAt, enrolledAt);
    }
}
