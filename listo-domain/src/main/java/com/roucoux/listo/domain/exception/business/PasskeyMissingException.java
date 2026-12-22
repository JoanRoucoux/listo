package com.roucoux.listo.domain.exception.business;

public class PasskeyMissingException extends BusinessException {
    public PasskeyMissingException() {
        super("passkey-missing", "No passkey was created in this enrolment");
    }
}
