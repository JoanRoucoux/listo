package com.roucoux.listo.application.mapper;

import com.roucoux.listo.domain.model.Store;
import com.roucoux.listo.generated.model.Aisle;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class StoreRestMapper {

    public com.roucoux.listo.generated.model.Store toStore(Store store) {
        return new com.roucoux.listo.generated.model.Store(
                store.id(),
                store.name(),
                store.aisles().stream()
                        .map(aisle -> Aisle.fromValue(aisle.code()))
                        .collect(Collectors.toCollection(LinkedHashSet::new)));
    }

    public List<com.roucoux.listo.domain.model.Aisle> toAisles(Collection<Aisle> aisles) {
        return aisles.stream()
                .map(aisle -> com.roucoux.listo.domain.model.Aisle.ofCode(aisle.getValue()))
                .toList();
    }
}
