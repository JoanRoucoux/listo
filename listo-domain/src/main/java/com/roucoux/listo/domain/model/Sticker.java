package com.roucoux.listo.domain.model;

import java.time.Instant;

public record Sticker(StickerCode code, Instant earnedAt, int progress) {}
