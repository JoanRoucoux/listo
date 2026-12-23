package com.roucoux.listo.adapter.persistence.repository;

import com.roucoux.listo.adapter.persistence.entity.MemberEntity;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MemberJpaRepository extends JpaRepository<MemberEntity, UUID> {

    @Query(
            value = "select 1 from (select pg_advisory_xact_lock(hashtext('listo-enrolment'))) as enrolment_lock",
            nativeQuery = true)
    int lockEnrolments();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from MemberEntity m where m.id = :id")
    Optional<MemberEntity> lockById(@Param("id") UUID id);

    Optional<MemberEntity> findByUsername(String username);

    Optional<MemberEntity> findByRecoveryCodeHash(String recoveryCodeHash);

    @Query("""
            select m from MemberEntity m
            where m.enrolledAt is null
            and not exists (select i from InvitationEntity i where i.memberId = m.id)
            order by m.createdAt
            limit 1
            """)
    Optional<MemberEntity> findUnenrolledFounder();

    boolean existsByEnrolledAtNotNull();

    boolean existsByUsernameAndIdNot(String username, UUID id);

    List<MemberEntity> findByHouseholdIdOrderByEnrolledAt(UUID householdId);

    @Query("select m.enrolledAt from MemberEntity m where m.householdId = :householdId and m.enrolledAt is not null")
    List<Instant> findEnrolments(@Param("householdId") UUID householdId);
}
