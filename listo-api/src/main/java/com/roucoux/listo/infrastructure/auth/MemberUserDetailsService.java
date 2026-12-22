package com.roucoux.listo.infrastructure.auth;

import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.port.in.FindMemberUseCase;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

public class MemberUserDetailsService implements UserDetailsService {

    private final FindMemberUseCase members;

    public MemberUserDetailsService(FindMemberUseCase members) {
        this.members = members;
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        Member member =
                members.findByUsername(username).orElseThrow(() -> new UsernameNotFoundException("No such member"));
        return User.withUsername(member.username())
                .password("")
                .authorities(member.isEnrolled() ? Authorities.MEMBER : Authorities.ENROLLING)
                .build();
    }
}
