package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.RecoveryEntry;
import com.roucoux.listo.domain.model.SessionDescription;
import java.util.UUID;

public interface DescribeSessionUseCase {

    SessionDescription describe(UUID memberId, boolean enrolling, RecoveryEntry recovery, String ownPasskeyId);
}
