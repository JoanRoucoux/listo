package com.roucoux.listo.domain.exception.business;

public class UnknownInstrumentException extends BusinessException {
    public UnknownInstrumentException(String isin) {
        super("Unknown instrument: " + isin);
    }
}
