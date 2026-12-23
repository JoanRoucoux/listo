package com.roucoux.listo.infrastructure.config;

import java.util.UUID;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.cfg.CoercionAction;
import tools.jackson.databind.cfg.CoercionInputShape;

@Configuration(proxyBeanMethods = false)
class JsonConfig {

    @Bean
    JsonMapperBuilderCustomizer refuseEmptyIdentifiers() {
        return builder -> builder.withCoercionConfig(
                UUID.class, identifier -> identifier.setCoercion(CoercionInputShape.EmptyString, CoercionAction.Fail));
    }
}
