package com.roucoux.listo.it;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import org.mockito.stubbing.Answer;

final class Race {

    private Race() {}

    static Answer<Object> meeting() {
        CountDownLatch both = new CountDownLatch(2);
        return invocation -> {
            both.countDown();
            both.await(2, TimeUnit.SECONDS);
            return invocation.callRealMethod();
        };
    }

    static Answer<Object> during(Callable<?> meanwhile, AtomicReference<Future<?>> running, ExecutorService thread) {
        return invocation -> {
            Object answer = invocation.callRealMethod();
            if (running.get() == null) {
                running.set(thread.submit(meanwhile));
                try {
                    running.get().get(2, TimeUnit.SECONDS);
                } catch (TimeoutException blockedUntilWeCommit) {
                    return answer;
                }
            }
            return answer;
        };
    }

    static <T> List<T> between(Callable<T> first, Callable<T> second) throws Exception {
        try (ExecutorService threads = Executors.newFixedThreadPool(2)) {
            var one = threads.submit(first);
            var two = threads.submit(second);
            return List.of(one.get(60, TimeUnit.SECONDS), two.get(60, TimeUnit.SECONDS));
        }
    }
}
