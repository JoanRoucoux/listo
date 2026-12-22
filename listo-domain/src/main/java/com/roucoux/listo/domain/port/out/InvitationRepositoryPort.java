package com.roucoux.listo.domain.port.out;

import com.roucoux.listo.domain.model.Invitation;
import java.util.Optional;
import java.util.UUID;

public interface InvitationRepositoryPort {

    Optional<Invitation> findByTokenHash(String tokenHash);

    Optional<Invitation> findByMemberId(UUID memberId);

    void save(Invitation invitation);
}
