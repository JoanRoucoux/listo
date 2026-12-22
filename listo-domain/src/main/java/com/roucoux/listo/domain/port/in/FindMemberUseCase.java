package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.Member;
import java.util.Optional;

public interface FindMemberUseCase {

    Optional<Member> findByUsername(String username);
}
