package com.roucoux.listo.application.mapper;

import com.roucoux.listo.domain.model.Store;
import com.roucoux.listo.domain.model.StoreOverview;
import com.roucoux.listo.generated.model.Aisle;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class StoreRestMapper {

    public com.roucoux.listo.generated.model.Store toStore(Store store) {
        return new com.roucoux.listo.generated.model.Store(store.id(), store.name(), toOrder(store));
    }

    public List<com.roucoux.listo.generated.model.StoreOverview> toOverviews(List<StoreOverview> overviews) {
        return overviews.stream()
                .map(overview -> new com.roucoux.listo.generated.model.StoreOverview(
                        overview.store().id(), overview.store().name(), toOrder(overview.store()), overview.left()))
                .toList();
    }

    private static Set<Aisle> toOrder(Store store) {
        return store.aisles().stream()
                .map(aisle -> Aisle.fromValue(aisle.code()))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    public List<com.roucoux.listo.domain.model.Aisle> toAisles(Collection<Aisle> aisles) {
        return aisles.stream()
                .map(aisle -> com.roucoux.listo.domain.model.Aisle.ofCode(aisle.getValue()))
                .toList();
    }
}
