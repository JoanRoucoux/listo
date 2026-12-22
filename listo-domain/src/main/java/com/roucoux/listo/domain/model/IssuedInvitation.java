package com.roucoux.listo.domain.model;

import java.time.Instant;

public record IssuedInvitation(SecretToken token, Instant expiresAt) {}
