package com.roucoux.listo.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.when;

import com.roucoux.listo.domain.exception.business.UnknownInstrumentException;
import com.roucoux.listo.domain.model.Quote;
import com.roucoux.listo.domain.port.out.MarketDataPort;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class QuoteServiceTest {
    private static final String ISIN = "US0378331005";

    @Mock
    private MarketDataPort marketDataPort;

    @Test
    void byIsinReturnsThePriceSeenByTheProvider() {
        when(marketDataPort.currentPrice(ISIN)).thenReturn(Optional.of(new BigDecimal("123.45")));

        Quote quote = new QuoteService(marketDataPort).byIsin(ISIN);

        assertThat(quote).isEqualTo(new Quote(ISIN, new BigDecimal("123.45")));
    }

    @Test
    void byIsinRejectsAnUnknownInstrument() {
        when(marketDataPort.currentPrice(ISIN)).thenReturn(Optional.empty());

        QuoteService service = new QuoteService(marketDataPort);

        assertThatExceptionOfType(UnknownInstrumentException.class)
                .isThrownBy(() -> service.byIsin(ISIN))
                .withMessageContaining(ISIN);
    }
}
