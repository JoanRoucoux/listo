package com.roucoux.listo.infrastructure.auth;

import com.roucoux.listo.domain.model.RecoveryEntry;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

public class EnrollingAuthentication extends AbstractAuthenticationToken implements MemberAuthentication {

    private static final long serialVersionUID = 1L;

    private final String username;
    private final UUID memberId;
    private final RecoveryEntry recovery;

    public EnrollingAuthentication(String username, UUID memberId, RecoveryEntry recovery) {
        super(List.of(new SimpleGrantedAuthority(Authorities.ENROLLING)));
        this.username = username;
        this.memberId = memberId;
        this.recovery = recovery;
        setAuthenticated(true);
    }

    @Override
    public UUID memberId() {
        return memberId;
    }

    public RecoveryEntry recovery() {
        return recovery;
    }

    @Override
    public Object getPrincipal() {
        return username;
    }

    @Override
    public Object getCredentials() {
        return "";
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof EnrollingAuthentication that
                && super.equals(other)
                && memberId.equals(that.memberId)
                && Objects.equals(recovery, that.recovery);
    }

    @Override
    public int hashCode() {
        return Objects.hash(super.hashCode(), memberId, recovery);
    }
}
