package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.RecoveryCode;
import java.util.UUID;

public interface ReplaceRecoveryCodeUseCase {

    RecoveryCode replace(UUID memberId);
}
