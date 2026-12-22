package com.roucoux.listo.adapter.persistence.adapter;

import com.roucoux.listo.adapter.persistence.entity.InvitationEntity;
import com.roucoux.listo.adapter.persistence.repository.InvitationJpaRepository;
import com.roucoux.listo.domain.model.Invitation;
import com.roucoux.listo.domain.port.out.InvitationRepositoryPort;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class InvitationPersistenceAdapter implements InvitationRepositoryPort {

    private final InvitationJpaRepository repository;

    InvitationPersistenceAdapter(InvitationJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<Invitation> findByTokenHash(String tokenHash) {
        return repository.findByTokenHash(tokenHash).map(InvitationPersistenceAdapter::toDomain);
    }

    @Override
    public Optional<Invitation> findByMemberId(UUID memberId) {
        return repository.findByMemberId(memberId).map(InvitationPersistenceAdapter::toDomain);
    }

    @Override
    public void save(Invitation invitation) {
        repository.save(new InvitationEntity(
                invitation.id(),
                invitation.tokenHash(),
                invitation.householdId(),
                invitation.invitedBy(),
                invitation.createdAt(),
                invitation.expiresAt(),
                invitation.memberId(),
                invitation.usedAt()));
    }

    private static Invitation toDomain(InvitationEntity entity) {
        return new Invitation(
                entity.id(),
                entity.tokenHash(),
                entity.householdId(),
                entity.invitedBy(),
                entity.createdAt(),
                entity.expiresAt(),
                entity.memberId(),
                entity.usedAt());
    }
}
