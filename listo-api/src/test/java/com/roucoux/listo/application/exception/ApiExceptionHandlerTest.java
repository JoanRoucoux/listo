package com.roucoux.listo.application.exception;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.roucoux.listo.domain.exception.business.UnknownInstrumentException;
import com.roucoux.listo.domain.exception.technical.MarketDataUnavailableException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

class ApiExceptionHandlerTest {

    private final Logger logger = (Logger) LoggerFactory.getLogger(ApiExceptionHandler.class);
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();
    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @BeforeEach
    void attach() {
        appender.start();
        logger.addAppender(appender);
        logger.setAdditive(false);
    }

    @AfterEach
    void detach() {
        logger.detachAppender(appender);
        logger.setAdditive(true);
    }

    @Test
    void logsATechnicalFailureWithItsStack() {
        var problem = handler.handleTechnical(
                new MarketDataUnavailableException("US0378331005", new RuntimeException("boom")));

        assertThat(problem.getStatus()).isEqualTo(502);
        assertThat(appender.list).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.ERROR);
            assertThat(event.getThrowableProxy()).isNotNull();
        });
    }

    @Test
    void doesNotLogABusinessRefusal() {
        handler.handleBusiness(new UnknownInstrumentException("US0378331005"));

        assertThat(appender.list).isEmpty();
    }

    @Test
    void answersAnInvalidParameterAsABadRequestProblem() {
        var problem = handler.handleInvalidParameter();

        assertThat(problem.getStatus()).isEqualTo(400);
        assertThat(problem.getTitle()).isEqualTo("Invalid request parameter");
        assertThat(problem.getDetail()).isNull();
    }
}
