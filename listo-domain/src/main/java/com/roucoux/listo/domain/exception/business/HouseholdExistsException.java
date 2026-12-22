package com.roucoux.listo.domain.exception.business;

public class HouseholdExistsException extends BusinessException {
    public HouseholdExistsException() {
        super("household-exists", "This member already has a household");
    }
}
