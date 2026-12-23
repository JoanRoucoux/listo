package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.PastWeek;
import java.util.List;
import java.util.UUID;

public interface ListPastWeeksUseCase {

    List<PastWeek> pastWeeks(UUID memberId);
}
