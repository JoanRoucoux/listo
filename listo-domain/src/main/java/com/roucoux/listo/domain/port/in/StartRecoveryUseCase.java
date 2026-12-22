package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.RecoveryStart;

public interface StartRecoveryUseCase {

    RecoveryStart recover(String typedCode);
}
