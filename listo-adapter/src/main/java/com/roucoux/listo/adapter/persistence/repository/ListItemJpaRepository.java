package com.roucoux.listo.adapter.persistence.repository;

import com.roucoux.listo.adapter.persistence.entity.ListItemEntity;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ListItemJpaRepository extends JpaRepository<ListItemEntity, UUID> {

    List<ListItemEntity> findByListIdOrderByAddedAtAscIdAsc(UUID listId);

    List<ListItemEntity> findByListIdInAndTakenAtNotNullOrderByAddedAtAscIdAsc(Collection<UUID> listIds);
}
