package com.roucoux.listo.application.controller;

import com.roucoux.listo.application.mapper.NotebookRestMapper;
import com.roucoux.listo.domain.port.in.FindMemberUseCase;
import com.roucoux.listo.generated.api.NotebookApi;
import com.roucoux.listo.generated.model.Notebook;
import com.roucoux.listo.infrastructure.transaction.NotebookTransaction;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class NotebookController implements NotebookApi {

    private final NotebookTransaction notebooks;
    private final NotebookRestMapper mapper;

    private final FindMemberUseCase members;

    public NotebookController(NotebookTransaction notebooks, NotebookRestMapper mapper, FindMemberUseCase members) {
        this.members = members;
        this.notebooks = notebooks;
        this.mapper = mapper;
    }

    @Override
    public ResponseEntity<Notebook> getNotebook() {
        return ResponseEntity.ok(
                mapper.toNotebook(notebooks.notebook(CurrentMember.of(members).id())));
    }
}
