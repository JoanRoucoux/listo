package com.roucoux.listo.domain.model;

public record ListLine(ListItem item, Article article, Member addedBy, Member takenBy) {}
