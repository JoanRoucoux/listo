package com.roucoux.listo.infrastructure.auth;

import java.util.UUID;
import org.springframework.security.core.Authentication;

public interface MemberAuthentication extends Authentication {

    UUID memberId();
}
