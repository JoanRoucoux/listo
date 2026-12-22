package com.roucoux.listo.adapter.persistence.repository;

import com.roucoux.listo.adapter.persistence.entity.ShoppingListEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShoppingListJpaRepository extends JpaRepository<ShoppingListEntity, UUID> {

    Optional<ShoppingListEntity> findByStoreIdAndFinishedAtIsNull(UUID storeId);

    boolean existsByStoreIdAndFinishedAtNotNull(UUID storeId);
}
