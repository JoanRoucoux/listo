package com.roucoux.listo.application.controller;

import com.roucoux.listo.application.mapper.QuoteRestMapper;
import com.roucoux.listo.domain.port.in.GetQuoteUseCase;
import com.roucoux.listo.generated.api.QuoteApi;
import com.roucoux.listo.generated.model.QuoteResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
class QuoteController implements QuoteApi {
    private final GetQuoteUseCase getQuote;
    private final QuoteRestMapper mapper;

    QuoteController(GetQuoteUseCase getQuote, QuoteRestMapper mapper) {
        this.getQuote = getQuote;
        this.mapper = mapper;
    }

    @Override
    public ResponseEntity<QuoteResponse> getQuoteByIsin(String isin) {
        return ResponseEntity.ok(mapper.toResponse(getQuote.byIsin(isin)));
    }
}
