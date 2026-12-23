package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.Notebook;
import java.util.UUID;

public interface GetNotebookUseCase {

    Notebook notebook(UUID memberId);
}
