package com.roucoux.listo.adapter.persistence.adapter;

import com.roucoux.listo.adapter.persistence.entity.MemberEntity;
import com.roucoux.listo.adapter.persistence.repository.MemberJpaRepository;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class MemberPersistenceAdapter implements MemberRepositoryPort {

    private final MemberJpaRepository repository;

    MemberPersistenceAdapter(MemberJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public void lockEnrolments() {
        repository.lockEnrolments();
    }

    @Override
    public Optional<Member> findById(UUID id) {
        return repository.findById(id).map(MemberPersistenceAdapter::toDomain);
    }

    @Override
    public Optional<Member> lockById(UUID id) {
        return repository.lockById(id).map(MemberPersistenceAdapter::toDomain);
    }

    @Override
    public Optional<Member> findByUsername(String username) {
        return repository.findByUsername(username).map(MemberPersistenceAdapter::toDomain);
    }

    @Override
    public Optional<Member> findByRecoveryCodeHash(String hash) {
        return repository.findByRecoveryCodeHash(hash).map(MemberPersistenceAdapter::toDomain);
    }

    @Override
    public Optional<Member> findUnenrolledFounder() {
        return repository.findUnenrolledFounder().map(MemberPersistenceAdapter::toDomain);
    }

    @Override
    public boolean anyEnrolled() {
        return repository.existsByEnrolledAtNotNull();
    }

    @Override
    public boolean isUsernameTaken(String username, UUID exceptMemberId) {
        return repository.existsByUsernameAndIdNot(username, exceptMemberId);
    }

    @Override
    public List<Member> findByHousehold(UUID householdId) {
        return repository.findByHouseholdIdOrderByEnrolledAt(householdId).stream()
                .map(MemberPersistenceAdapter::toDomain)
                .toList();
    }

    @Override
    public void save(Member member) {
        repository.save(new MemberEntity(
                member.id(),
                member.firstName(),
                member.username(),
                member.householdId(),
                member.recoveryCodeHash(),
                member.createdAt(),
                member.enrolledAt()));
    }

    private static Member toDomain(MemberEntity entity) {
        return new Member(
                entity.id(),
                entity.firstName(),
                entity.username(),
                entity.householdId(),
                entity.recoveryCodeHash(),
                entity.createdAt(),
                entity.enrolledAt());
    }
}
