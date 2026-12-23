package com.roucoux.listo.adapter.persistence.repository;

import com.roucoux.listo.adapter.persistence.entity.CupboardCheckEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CupboardCheckJpaRepository extends JpaRepository<CupboardCheckEntity, UUID> {

    List<CupboardCheckEntity> findByHouseholdId(UUID householdId);
}
