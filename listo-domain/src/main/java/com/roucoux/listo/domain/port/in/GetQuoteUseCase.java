package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.Quote;

public interface GetQuoteUseCase {
    Quote byIsin(String isin);
}
