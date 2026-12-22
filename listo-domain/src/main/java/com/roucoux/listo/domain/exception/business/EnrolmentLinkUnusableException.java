package com.roucoux.listo.domain.exception.business;

public class EnrolmentLinkUnusableException extends BusinessException {
    public EnrolmentLinkUnusableException() {
        super("enrolment-link-unusable", "This link cannot be used");
    }
}
