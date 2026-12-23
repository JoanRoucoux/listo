package com.roucoux.listo.domain.exception.business;

public class InvalidRequestException extends BusinessException {
    public InvalidRequestException() {
        super("The request is not valid");
    }
}
