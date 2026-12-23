package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.Menu;
import java.time.LocalDate;
import java.util.UUID;

public interface GetMenuUseCase {

    Menu menu(UUID memberId, LocalDate week);
}
