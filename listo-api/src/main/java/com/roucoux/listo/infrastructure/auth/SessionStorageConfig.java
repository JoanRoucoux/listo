package com.roucoux.listo.infrastructure.auth;

import java.io.InvalidClassException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.core.convert.ConversionService;
import org.springframework.core.convert.converter.Converter;
import org.springframework.core.convert.support.GenericConversionService;
import org.springframework.core.serializer.support.DeserializingConverter;
import org.springframework.core.serializer.support.SerializingConverter;
import org.springframework.session.config.SessionRepositoryCustomizer;
import org.springframework.session.jdbc.JdbcIndexedSessionRepository;
import org.springframework.session.jdbc.PostgreSqlJdbcIndexedSessionRepositoryCustomizer;

@Configuration(proxyBeanMethods = false)
class SessionStorageConfig {

    private static final Logger log = LoggerFactory.getLogger(SessionStorageConfig.class);

    @Bean
    SessionRepositoryCustomizer<JdbcIndexedSessionRepository> upsertingSessionAttributes() {
        return new PostgreSqlJdbcIndexedSessionRepositoryCustomizer();
    }

    @Bean
    ConversionService springSessionConversionService() {
        GenericConversionService conversions = new GenericConversionService();
        conversions.addConverter(Object.class, byte[].class, new SerializingConverter());
        conversions.addConverter(
                byte[].class,
                Object.class,
                orAbsent(new DeserializingConverter(SessionStorageConfig.class.getClassLoader())));
        return conversions;
    }

    private static Converter<byte[], Object> orAbsent(Converter<byte[], Object> deserializing) {
        return bytes -> {
            try {
                return deserializing.convert(bytes);
            } catch (RuntimeException unreadable) {
                log.warn("unreadable session attribute ignored: {}", cause(unreadable));
                return null;
            }
        };
    }

    private static String cause(RuntimeException unreadable) {
        Throwable root = NestedExceptionUtils.getMostSpecificCause(unreadable);
        String type = root.getClass().getSimpleName();
        return root instanceof InvalidClassException ? type + " " + root.getMessage() : type;
    }
}
