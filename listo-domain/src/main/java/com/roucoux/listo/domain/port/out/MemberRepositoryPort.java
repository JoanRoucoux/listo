package com.roucoux.listo.domain.port.out;

import com.roucoux.listo.domain.model.Member;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MemberRepositoryPort {

    void lockEnrolments();

    Optional<Member> findById(UUID id);

    Optional<Member> lockById(UUID id);

    Optional<Member> findByUsername(String username);

    Optional<Member> findByRecoveryCodeHash(String hash);

    Optional<Member> findUnenrolledFounder();

    boolean anyEnrolled();

    boolean isUsernameTaken(String username, UUID exceptMemberId);

    List<Member> findByHousehold(UUID householdId);

    void save(Member member);
}
