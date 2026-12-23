package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.Menu;
import java.time.LocalDate;
import java.util.UUID;

public interface CopyWeekUseCase {

    Menu copyWeek(UUID memberId, LocalDate from, LocalDate to);
}
