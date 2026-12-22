package com.roucoux.listo.domain.model;

import java.time.Instant;
import java.util.UUID;

public record ListItem(
        UUID id,
        UUID listId,
        UUID articleId,
        int quantity,
        UUID addedBy,
        Instant addedAt,
        UUID takenBy,
        Instant takenAt) {

    public static final int MAX_QUANTITY = 99_999;

    public static ListItem create(UUID listId, UUID articleId, int quantity, UUID memberId, Instant now) {
        return new ListItem(UUID.randomUUID(), listId, articleId, quantity, memberId, now, null, null);
    }

    public boolean isTaken() {
        return takenAt != null;
    }

    public ListItem addedAgain(int extra, UUID memberId, Instant now) {
        if (isTaken()) {
            return new ListItem(id, listId, articleId, extra, memberId, now, null, null);
        }
        return withQuantity(Math.min(MAX_QUANTITY, quantity + extra));
    }

    public ListItem withQuantity(int newQuantity) {
        return new ListItem(id, listId, articleId, newQuantity, addedBy, addedAt, takenBy, takenAt);
    }

    public ListItem takenBy(UUID memberId, Instant now) {
        return new ListItem(id, listId, articleId, quantity, addedBy, addedAt, memberId, now);
    }

    public ListItem putBack() {
        return new ListItem(id, listId, articleId, quantity, addedBy, addedAt, null, null);
    }

    public ListItem movedTo(UUID newListId) {
        return new ListItem(id, newListId, articleId, quantity, addedBy, addedAt, takenBy, takenAt);
    }
}
