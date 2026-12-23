package com.roucoux.listo.application.controller;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.roucoux.listo.domain.model.Notebook;
import com.roucoux.listo.domain.model.Sticker;
import com.roucoux.listo.domain.model.StickerCode;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;

@WebMvcTest
class NotebookControllerTest extends ControllerSupport {

    @Test
    void showsTheStreakAndEverySticker() throws Exception {
        var session = member();
        var stickers = Arrays.stream(StickerCode.values())
                .map(code -> code == StickerCode.FIRST_LIST ? new Sticker(code, NOW, 1) : new Sticker(code, null, 0))
                .toList();
        when(notebooks.notebook(ALEX_ID)).thenReturn(new Notebook(3, true, false, stickers));

        mockMvc.perform(get("/notebook").with(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.streak").value(3))
                .andExpect(jsonPath("$.weekListDone").value(true))
                .andExpect(jsonPath("$.weekMenuDone").value(false))
                .andExpect(jsonPath("$.stickers.length()").value(24))
                .andExpect(jsonPath("$.stickers[0].code").value("first-list"))
                .andExpect(jsonPath("$.stickers[0].earnedAt").value("2026-12-22T10:00:00Z"))
                .andExpect(jsonPath("$.stickers[0].progress").value(1))
                .andExpect(jsonPath("$.stickers[0].goal").value(1))
                .andExpect(jsonPath("$.stickers[23].code").value("as-a-team"))
                .andExpect(jsonPath("$.stickers[23].earnedAt").doesNotExist())
                .andExpect(jsonPath("$.stickers[23].progress").value(0))
                .andExpect(jsonPath("$.stickers[23].goal").value(5));
    }

    @Test
    void isForMembersOnly() throws Exception {
        var session = enrolling();

        mockMvc.perform(get("/notebook").with(session)).andExpect(status().isForbidden());
        mockMvc.perform(get("/notebook")).andExpect(status().isUnauthorized());
        verifyNoInteractions(notebooks);
    }
}
