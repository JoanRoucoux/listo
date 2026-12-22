package com.roucoux.listo.adapter.logging.config;

import com.roucoux.listo.adapter.logging.adapter.UseCaseLoggingPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class UseCaseLoggingConfig {

    @Bean
    static UseCaseLoggingPostProcessor useCaseLoggingPostProcessor() {
        return new UseCaseLoggingPostProcessor();
    }
}
