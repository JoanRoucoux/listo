package com.roucoux.listo.domain.model;

import com.roucoux.listo.domain.exception.business.InvalidRequestException;

public record NewArticle(String name, Aisle aisle, Unit unit, PackWord packWord) {

    public NewArticle {
        if (packWord != null && unit != Unit.PACK) {
            throw new InvalidRequestException();
        }
    }

    public NewArticle(String name, Aisle aisle, Unit unit) {
        this(name, aisle, unit, null);
    }
}
