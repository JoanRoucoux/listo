package com.roucoux.listo.domain.model;

import java.util.UUID;

public record Article(
        UUID id, UUID householdId, String name, Aisle aisle, Unit unit, String packWord, int usualQuantity, int uses) {

    private static final String DEFAULT_PACK_WORD = "paquet";

    public static Article create(UUID householdId, NewArticle wanted) {
        String packWord = wanted.unit() == Unit.PACK ? DEFAULT_PACK_WORD : null;
        return new Article(
                UUID.randomUUID(),
                householdId,
                ArticleName.normalize(wanted.name()),
                wanted.aisle(),
                wanted.unit(),
                packWord,
                0,
                0);
    }

    public Article corrected(String newName, Aisle newAisle) {
        return new Article(id, householdId, newName, newAisle, unit, packWord, usualQuantity, uses);
    }

    public Article usuallyTaken(int quantity) {
        return new Article(id, householdId, name, aisle, unit, packWord, quantity, uses);
    }

    public Article used(int quantity) {
        int usual = unit.isCounted() ? 1 : quantity;
        return new Article(id, householdId, name, aisle, unit, packWord, usual, uses + 1);
    }
}
