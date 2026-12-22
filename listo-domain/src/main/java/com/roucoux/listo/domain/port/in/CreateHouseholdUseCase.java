package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Household;
import java.util.List;
import java.util.UUID;

public interface CreateHouseholdUseCase {

    Household create(UUID memberId, String name, String storeName, List<Aisle> aisles);
}
