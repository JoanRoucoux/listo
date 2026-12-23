package com.roucoux.listo.domain.model;

import java.math.BigDecimal;
import java.util.UUID;

public record IngredientDraft(UUID articleId, NewArticle article, Measure measure, BigDecimal amount) {}
