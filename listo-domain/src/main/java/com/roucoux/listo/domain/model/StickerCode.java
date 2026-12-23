package com.roucoux.listo.domain.model;

public enum StickerCode {
    FIRST_LIST("first-list", 1),
    TOGETHER("together", 2),
    NOTHING_FORGOTTEN("nothing-forgotten", 1),
    TEN_COOKED("ten-cooked", 10),
    MENU_KEPT("menu-kept", 1),
    SECOND_STORE("second-store", 2),
    FIRST_IMPORT("first-import", 1),
    FIVE_WEEKS("five-weeks", 5),
    EARLY_BIRD("early-bird", 1),
    TWENTY_RECIPES("twenty-recipes", 20),
    WELL_ORDERED("well-ordered", 1),
    CLEVER_CUPBOARD("clever-cupboard", 10),
    SOMETHING_NEW("something-new", 10),
    GOLDEN_MENU("golden-menu", 4),
    EXPRESS("express", 1),
    TEN_WEEKS("ten-weeks", 10),
    BIGGER_HOUSEHOLD("bigger-household", 3),
    THREE_STORES("three-stores", 3),
    FIFTY_RECIPES("fifty-recipes", 50),
    FIFTY_LISTS("fifty-lists", 50),
    FAVOURITES("favourites", 5),
    MORNING_PERSON("morning-person", 5),
    FULL_MENU("full-menu", 7),
    AS_A_TEAM("as-a-team", 5);

    private final String code;
    private final int goal;

    StickerCode(String code, int goal) {
        this.code = code;
        this.goal = goal;
    }

    public String code() {
        return code;
    }

    public int goal() {
        return goal;
    }
}
