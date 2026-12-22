package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.exception.business.UnknownInstrumentException;
import com.roucoux.listo.domain.model.Quote;
import com.roucoux.listo.domain.port.in.GetQuoteUseCase;
import com.roucoux.listo.domain.port.out.MarketDataPort;

public class QuoteService implements GetQuoteUseCase {
    private final MarketDataPort marketDataPort;

    public QuoteService(MarketDataPort marketDataPort) {
        this.marketDataPort = marketDataPort;
    }

    @Override
    public Quote byIsin(String isin) {
        return marketDataPort
                .currentPrice(isin)
                .map(price -> new Quote(isin, price))
                .orElseThrow(() -> new UnknownInstrumentException(isin));
    }
}
