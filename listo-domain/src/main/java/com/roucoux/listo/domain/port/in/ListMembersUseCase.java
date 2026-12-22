package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.Member;
import java.util.List;
import java.util.UUID;

public interface ListMembersUseCase {

    List<Member> members(UUID memberId);
}
