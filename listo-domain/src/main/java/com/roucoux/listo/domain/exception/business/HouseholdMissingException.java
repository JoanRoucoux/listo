package com.roucoux.listo.domain.exception.business;

public class HouseholdMissingException extends BusinessException {
    public HouseholdMissingException() {
        super("This member has no household yet");
    }
}
