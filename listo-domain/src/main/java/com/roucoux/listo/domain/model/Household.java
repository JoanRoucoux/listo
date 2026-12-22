package com.roucoux.listo.domain.model;

import java.time.Instant;
import java.util.UUID;

public record Household(UUID id, String name, Instant createdAt) {}
