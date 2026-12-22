package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.RecoveryEntry;
import com.roucoux.listo.domain.model.SessionClaim;
import java.util.UUID;

public interface RegisterPasskeyUseCase {

    boolean isOpen(SessionClaim claim);

    boolean lockIfOpen(SessionClaim claim);

    void registered(UUID memberId, RecoveryEntry recovery);
}
