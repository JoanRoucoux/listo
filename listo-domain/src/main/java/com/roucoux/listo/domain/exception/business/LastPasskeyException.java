package com.roucoux.listo.domain.exception.business;

public class LastPasskeyException extends BusinessException {
    public LastPasskeyException() {
        super("last-passkey", "The last passkey cannot be deleted");
    }
}
