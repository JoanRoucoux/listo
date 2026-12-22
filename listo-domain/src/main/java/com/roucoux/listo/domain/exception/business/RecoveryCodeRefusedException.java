package com.roucoux.listo.domain.exception.business;

public class RecoveryCodeRefusedException extends BusinessException {
    public RecoveryCodeRefusedException() {
        super("recovery-code-refused", "This recovery code is refused");
    }
}
