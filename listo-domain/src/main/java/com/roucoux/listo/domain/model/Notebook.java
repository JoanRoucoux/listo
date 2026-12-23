package com.roucoux.listo.domain.model;

import java.util.List;

public record Notebook(int streak, boolean weekListDone, boolean weekMenuDone, List<Sticker> stickers) {

    public Notebook {
        stickers = List.copyOf(stickers);
    }
}
