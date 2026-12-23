package com.roucoux.listo.infrastructure.transaction;

import com.roucoux.listo.domain.model.Notebook;
import com.roucoux.listo.domain.port.in.GetNotebookUseCase;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Component
public class NotebookTransaction {

    private final GetNotebookUseCase notebooks;

    NotebookTransaction(GetNotebookUseCase notebooks) {
        this.notebooks = notebooks;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Notebook notebook(UUID memberId) {
        return notebooks.notebook(memberId);
    }
}
