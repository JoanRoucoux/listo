package com.roucoux.listo.application.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.roucoux.listo.domain.exception.business.LastPasskeyException;
import com.roucoux.listo.domain.exception.business.PasskeyNotFoundException;
import com.roucoux.listo.domain.model.Passkey;
import com.roucoux.listo.domain.model.RecoveryCode;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;

@WebMvcTest(AccountController.class)
class AccountControllerTest extends ControllerSupport {

    @Test
    void listsThePasskeysAndMarksTheOneOfThisSession() throws Exception {
        var session = member();
        when(passkeys.list("Alex"))
                .thenReturn(List.of(
                        new Passkey("current-key", "iPhone", NOW, NOW), new Passkey("other-key", "Mac", NOW, null)));

        mockMvc.perform(get("/passkeys").with(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("current-key"))
                .andExpect(jsonPath("$[0].current").value(true))
                .andExpect(jsonPath("$[0].createdAt").value("2026-12-22T10:00:00Z"))
                .andExpect(jsonPath("$[0].lastUsedAt").value("2026-12-22T10:00:00Z"))
                .andExpect(jsonPath("$[1].current").value(false))
                .andExpect(jsonPath("$[1].lastUsedAt").doesNotExist());
    }

    @Test
    void deletesAPasskeyThenEndsTheOtherSessions() throws Exception {
        mockMvc.perform(delete("/passkeys/other-key").with(csrf()).with(member()))
                .andExpect(status().isNoContent());

        var order = inOrder(deleting, access);
        order.verify(deleting).delete(ALEX_ID, "other-key");
        order.verify(access).endOtherSessions(eq("Alex"), any());
    }

    @Test
    void answersNotFoundForAPasskeyOfSomebodyElse() throws Exception {
        doThrow(new PasskeyNotFoundException()).when(deleting).delete(ALEX_ID, "theirs");

        mockMvc.perform(delete("/passkeys/theirs").with(csrf()).with(member()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").doesNotExist());

        verify(access, never()).endOtherSessions(any(), any());
    }

    @Test
    void keepsTheLastPasskey() throws Exception {
        doThrow(new LastPasskeyException()).when(deleting).delete(ALEX_ID, "current-key");

        mockMvc.perform(delete("/passkeys/current-key").with(csrf()).with(member()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("last-passkey"));
    }

    @Test
    void replacesTheRecoveryCode() throws Exception {
        var session = member();
        when(replacing.replace(ALEX_ID)).thenReturn(RecoveryCode.parse("4F7K2QMD9XHT"));

        mockMvc.perform(post("/recovery-code").with(csrf()).with(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("4F7K-2QMD-9XHT"));
    }
}
