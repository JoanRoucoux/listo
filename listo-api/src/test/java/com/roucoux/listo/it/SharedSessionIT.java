package com.roucoux.listo.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.web.webauthn.management.UserCredentialRepository;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

class SharedSessionIT extends ApplicationSupport {

    @MockitoSpyBean
    UserCredentialRepository credentials;

    @ParameterizedTest
    @ValueSource(ints = {4, 24})
    void answersEveryParallelCreationOptionsRequestOfOneSession(int requests) throws Exception {
        Browser phone = browser();
        phone.start(FOUNDER, "Alex");
        Callable<Integer> options =
                () -> phone.post_("/webauthn/register/options").getStatus();

        ExecutorService threads = Executors.newFixedThreadPool(requests);
        try {
            var answers = threads.invokeAll(Collections.nCopies(requests, options), 15, TimeUnit.SECONDS);

            List<Integer> statuses = new java.util.ArrayList<>();
            for (var answer : answers) {
                assertThat(answer.isCancelled()).isFalse();
                statuses.add(answer.get());
            }
            assertThat(statuses).containsOnly(200);
        } finally {
            threads.shutdownNow();
        }
    }

    @Test
    void doesNotPassAFailureOfOursForARefusedRegistration() throws Exception {
        Browser phone = browser();
        phone.start(FOUNDER, "Alex");
        doThrow(new IllegalStateException("broken")).when(credentials).save(any());

        assertThatThrownBy(() -> phone.register(new SoftwareAuthenticator())).hasMessage("broken");
    }
}
