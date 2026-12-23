package com.roucoux.listo.domain.exception.business;

public class SlotTakenException extends BusinessException {
    public SlotTakenException() {
        super("slot-taken", "A slot the meal needs is used or is after Sunday");
    }
}
