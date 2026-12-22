package com.roucoux.listo.application.controller;

import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.port.in.FindMemberUseCase;
import com.roucoux.listo.infrastructure.auth.MemberAuthentication;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

final class CurrentMember {

    private CurrentMember() {}

    static Authentication authentication() {
        return SecurityContextHolder.getContext().getAuthentication();
    }

    static UUID id() {
        return ((MemberAuthentication) authentication()).memberId();
    }

    static Member of(FindMemberUseCase members) {
        return members.findByUsername(authentication().getName()).orElseThrow();
    }
}
