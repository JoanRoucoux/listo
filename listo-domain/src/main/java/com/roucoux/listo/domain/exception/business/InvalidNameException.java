package com.roucoux.listo.domain.exception.business;

public class InvalidNameException extends BusinessException {

    public InvalidNameException() {
        super("A name needs at least one visible character and no control character");
    }
}
