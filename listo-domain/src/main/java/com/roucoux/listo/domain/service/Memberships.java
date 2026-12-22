package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.exception.business.HouseholdMissingException;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import java.util.UUID;

final class Memberships {

    private Memberships() {}

    static UUID householdOf(MemberRepositoryPort members, UUID memberId) {
        return housedMember(members, memberId).householdId();
    }

    static Member housedMember(MemberRepositoryPort members, UUID memberId) {
        Member member = members.findById(memberId).orElseThrow();
        if (member.householdId() == null) {
            throw new HouseholdMissingException();
        }
        return member;
    }
}
