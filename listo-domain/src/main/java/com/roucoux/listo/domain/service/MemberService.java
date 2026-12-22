package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.port.in.FindMemberUseCase;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import java.util.Optional;

public class MemberService implements FindMemberUseCase {

    private final MemberRepositoryPort members;

    public MemberService(MemberRepositoryPort members) {
        this.members = members;
    }

    @Override
    public Optional<Member> findByUsername(String username) {
        return members.findByUsername(username);
    }
}
