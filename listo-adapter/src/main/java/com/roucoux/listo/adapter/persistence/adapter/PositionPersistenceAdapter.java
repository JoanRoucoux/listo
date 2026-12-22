package com.roucoux.listo.adapter.persistence.adapter;

import com.roucoux.listo.adapter.persistence.entity.PositionEntity;
import com.roucoux.listo.adapter.persistence.repository.PositionJpaRepository;
import com.roucoux.listo.domain.model.Position;
import com.roucoux.listo.domain.port.out.LoadPositionPort;
import com.roucoux.listo.domain.port.out.SavePositionPort;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class PositionPersistenceAdapter implements LoadPositionPort, SavePositionPort {
    private final PositionJpaRepository jpaRepository;

    PositionPersistenceAdapter(PositionJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public Position save(Position position) {
        return jpaRepository.save(PositionEntity.fromDomain(position)).toDomain();
    }

    @Override
    public Optional<Position> findById(UUID id) {
        return jpaRepository.findById(id).map(PositionEntity::toDomain);
    }
}
