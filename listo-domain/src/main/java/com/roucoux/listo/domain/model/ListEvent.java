package com.roucoux.listo.domain.model;

import java.util.UUID;

public record ListEvent(
        Type type, UUID householdId, ShoppingList list, Member author, ListLine line, UUID itemId, UUID mutationId) {

    public enum Type {
        ITEM_ADDED("item-added"),
        ITEM_TAKEN("item-taken"),
        ITEM_CHANGED("item-changed"),
        ITEM_REMOVED("item-removed"),
        LIST_FINISHED("list-finished"),
        LIST_CHANGED("list-changed"),
        RECIPES_CHANGED("recipes-changed"),
        MENU_CHANGED("menu-changed"),
        STORE_CHANGED("store-changed"),
        CATALOGUE_CHANGED("catalogue-changed");

        private final String code;

        Type(String code) {
            this.code = code;
        }

        public String code() {
            return code;
        }
    }
}
