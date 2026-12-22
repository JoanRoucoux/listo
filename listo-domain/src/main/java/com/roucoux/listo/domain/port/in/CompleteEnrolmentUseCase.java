package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.Completion;
import com.roucoux.listo.domain.model.RecoveryEntry;
import java.util.UUID;

public interface CompleteEnrolmentUseCase {

    Completion complete(UUID memberId, RecoveryEntry recovery, String ownPasskeyId);
}
