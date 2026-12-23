package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.StoreOverview;
import java.util.List;
import java.util.UUID;

public interface ListStoresUseCase {

    List<StoreOverview> stores(UUID memberId);
}
