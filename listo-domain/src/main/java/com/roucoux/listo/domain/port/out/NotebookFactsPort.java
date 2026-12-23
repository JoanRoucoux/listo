package com.roucoux.listo.domain.port.out;

import com.roucoux.listo.domain.model.NotebookFacts;
import java.util.UUID;

public interface NotebookFactsPort {

    NotebookFacts read(UUID householdId);
}
