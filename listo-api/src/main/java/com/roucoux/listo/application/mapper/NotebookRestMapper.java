package com.roucoux.listo.application.mapper;

import com.roucoux.listo.domain.model.Notebook;
import com.roucoux.listo.domain.model.Sticker;
import com.roucoux.listo.generated.model.StickerCode;
import java.time.ZoneOffset;
import org.springframework.stereotype.Component;

@Component
public class NotebookRestMapper {

    public com.roucoux.listo.generated.model.Notebook toNotebook(Notebook notebook) {
        return new com.roucoux.listo.generated.model.Notebook(
                notebook.streak(),
                notebook.weekListDone(),
                notebook.weekMenuDone(),
                notebook.stickers().stream().map(NotebookRestMapper::toSticker).toList());
    }

    private static com.roucoux.listo.generated.model.Sticker toSticker(Sticker sticker) {
        var dto = new com.roucoux.listo.generated.model.Sticker(
                StickerCode.fromValue(sticker.code().code()),
                sticker.progress(),
                sticker.code().goal());
        if (sticker.earnedAt() != null) {
            dto.setEarnedAt(sticker.earnedAt().atOffset(ZoneOffset.UTC));
        }
        return dto;
    }
}
