package com.roucoux.listo.infrastructure.config;

import com.roucoux.listo.domain.port.out.LoadPositionPort;
import com.roucoux.listo.domain.port.out.MarketDataPort;
import com.roucoux.listo.domain.port.out.SavePositionPort;
import com.roucoux.listo.domain.service.PositionService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class PositionDomainConfig {
    @Bean
    PositionService positionService(
            SavePositionPort savePositionPort, LoadPositionPort loadPositionPort, MarketDataPort marketDataPort) {
        return new PositionService(savePositionPort, loadPositionPort, marketDataPort);
    }
}
