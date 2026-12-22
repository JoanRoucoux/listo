package com.roucoux.listo.domain.model;

import java.util.UUID;

public record SessionClaim(
        UUID memberId,
        String username,
        boolean enrolling,
        RecoveryEntry recovery,
        String openingPasskeyId,
        String ownPasskeyId) {}
