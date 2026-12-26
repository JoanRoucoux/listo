package com.roucoux.listo.domain.model;

import com.roucoux.listo.domain.exception.business.InvalidRequestException;
import java.util.UUID;

public record Article(
        UUID id, UUID householdId, String name, Aisle aisle, Unit unit, String packWord, int usualQuantity, int uses) {

    private static final PackWord DEFAULT_PACK_WORD = PackWord.PAQUET;

    public static Article create(UUID householdId, NewArticle wanted) {
        String packWord = wanted.unit() == Unit.PACK ? word(wanted.packWord(), null) : null;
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

    public Article recounted(Unit newUnit, PackWord newWord) {
        Unit counted = newUnit == null ? unit : newUnit;
        if (newWord != null && counted != Unit.PACK) {
            throw new InvalidRequestException();
        }
        String word = counted == Unit.PACK ? word(newWord, packWord) : null;
        int usual = unit.converted(usualQuantity, counted);
        return new Article(id, householdId, name, aisle, counted, word, usual, uses);
    }

    public Article boughtAs(Counting counting) {
        if (counting == null) {
            return this;
        }
        return new Article(id, householdId, name, aisle, counting.unit(), counting.packWord(), usualQuantity, uses);
    }

    public Counting counting() {
        return new Counting(unit, packWord);
    }

    public Article usuallyTaken(int quantity) {
        return new Article(id, householdId, name, aisle, unit, packWord, quantity, uses);
    }

    public Article used(int quantity) {
        int usual = unit.isCounted() ? 1 : quantity;
        return new Article(id, householdId, name, aisle, unit, packWord, usual, uses + 1);
    }

    private static String word(PackWord wanted, String current) {
        if (wanted != null) {
            return wanted.code();
        }
        return current == null ? DEFAULT_PACK_WORD.code() : current;
    }
}
