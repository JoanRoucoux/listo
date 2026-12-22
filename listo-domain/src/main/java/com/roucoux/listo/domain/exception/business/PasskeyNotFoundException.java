package com.roucoux.listo.domain.exception.business;

public class PasskeyNotFoundException extends BusinessException {
    public PasskeyNotFoundException() {
        super("No such passkey");
    }
}
