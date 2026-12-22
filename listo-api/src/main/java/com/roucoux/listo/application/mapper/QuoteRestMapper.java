package com.roucoux.listo.application.mapper;

import com.roucoux.listo.domain.model.Quote;
import com.roucoux.listo.generated.model.QuoteResponse;
import org.springframework.stereotype.Component;

@Component
public class QuoteRestMapper {
    public QuoteResponse toResponse(Quote quote) {
        QuoteResponse response = new QuoteResponse();
        response.setIsin(quote.isin());
        response.setPrice(quote.price());
        return response;
    }
}
