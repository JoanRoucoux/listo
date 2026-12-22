package com.roucoux.listo.domain.port.in;

import java.util.UUID;

public interface DeletePasskeyUseCase {

    void delete(UUID memberId, String passkeyId);
}
