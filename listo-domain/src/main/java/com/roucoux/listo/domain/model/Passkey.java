package com.roucoux.listo.domain.model;

import java.time.Instant;

public record Passkey(String id, String label, Instant createdAt, Instant lastUsedAt) {}
