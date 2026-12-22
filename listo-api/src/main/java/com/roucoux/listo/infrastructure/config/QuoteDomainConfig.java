package com.roucoux.listo.infrastructure.config;

import com.roucoux.listo.domain.port.out.MarketDataPort;
import com.roucoux.listo.domain.service.QuoteService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class QuoteDomainConfig {
    @Bean
    QuoteService quoteService(MarketDataPort marketDataPort) {
        return new QuoteService(marketDataPort);
    }
}
