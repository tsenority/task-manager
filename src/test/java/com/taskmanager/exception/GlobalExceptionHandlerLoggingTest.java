package com.taskmanager.exception;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;

class GlobalExceptionHandlerLoggingTest {

    @Test
    void unexpectedFailureLogsSafeTroubleshootingMetadataWithoutExceptionMessage() {
        Logger logger = (Logger) LoggerFactory.getLogger(GlobalExceptionHandler.class);
        ListAppender<ch.qos.logback.classic.spi.ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            GlobalExceptionHandler handler = new GlobalExceptionHandler();
            var response = handler.handleUnexpected(
                    new IllegalStateException("private request value: alice@example.com"));

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
            String message = appender.list.getFirst().getFormattedMessage();
            assertThat(appender.list.getFirst().getLevel()).isEqualTo(Level.ERROR);
            assertThat(message)
                    .contains("exceptionType=java.lang.IllegalStateException")
                    .contains("GlobalExceptionHandlerLoggingTest")
                    .doesNotContain("alice@example.com", "private request value");
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }
}
