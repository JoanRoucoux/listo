package com.roucoux.listo.domain.model;

import java.time.Instant;
import java.util.UUID;

public record Cookings(UUID recipeId, int count, Instant last) {}
