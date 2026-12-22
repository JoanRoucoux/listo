package com.roucoux.listo.infrastructure.live;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ListStreamsTest {

    private static final Duration NEVER = Duration.ofMinutes(5);

    private final UUID household = UUID.randomUUID();
    private final UUID alex = UUID.randomUUID();
    private final List<CountDownLatch> held = new ArrayList<>();

    private ListStreams streams = new ListStreams(NEVER);

    static final class Phone implements ListChannel {

        final BlockingQueue<String> received = new LinkedBlockingQueue<>();
        final CountDownLatch closed = new CountDownLatch(1);
        final CountDownLatch writing = new CountDownLatch(1);
        final CountDownLatch release;
        volatile boolean broken;

        Phone() {
            this(new CountDownLatch(0));
        }

        Phone(CountDownLatch release) {
            this.release = release;
        }

        @Override
        public void message(String message) throws IOException {
            write(message);
        }

        @Override
        public void ping() throws IOException {
            write("ping");
        }

        @Override
        public void close() {
            closed.countDown();
        }

        private void write(String message) throws IOException {
            writing.countDown();
            try {
                release.await();
            } catch (InterruptedException interrupted) {
                throw new IOException(interrupted);
            }
            if (broken) {
                throw new IOException("broken pipe");
            }
            received.add(message);
        }

        String next() throws InterruptedException {
            return received.poll(2, TimeUnit.SECONDS);
        }

        boolean isClosed() throws InterruptedException {
            return closed.await(2, TimeUnit.SECONDS);
        }

        boolean staysOpen() throws InterruptedException {
            return !closed.await(100, TimeUnit.MILLISECONDS);
        }
    }

    @AfterEach
    void releaseEveryPhone() {
        held.forEach(CountDownLatch::countDown);
        streams.shutDown();
    }

    private Phone blocked() {
        CountDownLatch release = new CountDownLatch(1);
        held.add(release);
        return new Phone(release);
    }

    private Phone open(UUID householdId, UUID memberId, BooleanSupplier sessionOpen, Phone phone) {
        assertThat(streams.open(householdId, memberId, sessionOpen, phone)).isPresent();
        return phone;
    }

    private Phone open(UUID householdId) {
        return open(householdId, alex, () -> true, new Phone());
    }

    @Test
    void sendsAMessageToTheStreamsOfItsHouseholdOnly() throws Exception {
        Phone first = open(household);
        Phone second = open(household);
        Phone elsewhere = open(UUID.randomUUID());

        streams.publish(household, "one");

        assertThat(first.next()).isEqualTo("one");
        assertThat(second.next()).isEqualTo("one");
        assertThat(elsewhere.received.poll(100, TimeUnit.MILLISECONDS)).isNull();
    }

    @Test
    void keepsTheOrderOfTheMessages() throws Exception {
        Phone phone = open(household);

        streams.publish(household, "one");
        streams.publish(household, "two");

        assertThat(phone.next()).isEqualTo("one");
        assertThat(phone.next()).isEqualTo("two");
    }

    @Test
    void neverMakesTheWriterWaitForABlockedStream() throws Exception {
        Phone slow = open(household, alex, () -> true, blocked());
        Phone quick = open(household);

        streams.publish(household, "one");
        assertThat(slow.writing.await(2, TimeUnit.SECONDS)).isTrue();
        streams.publish(household, "two");

        assertThat(quick.next()).isEqualTo("one");
        assertThat(quick.next()).isEqualTo("two");
        assertThat(slow.received).isEmpty();
    }

    @Test
    void closesAStreamWhoseQueueIsFull() throws Exception {
        Phone slow = open(household, alex, () -> true, blocked());
        streams.publish(household, "first");
        assertThat(slow.writing.await(2, TimeUnit.SECONDS)).isTrue();

        for (int index = 0; index < ListStreams.CAPACITY; index++) {
            streams.publish(household, "queued");
        }
        assertThat(slow.staysOpen()).isTrue();
        streams.publish(household, "too many");
        held.forEach(CountDownLatch::countDown);

        assertThat(slow.isClosed()).isTrue();
        assertThat(slow.received).containsExactly("first");
    }

    @Test
    void closesTheOldestStreamOfAMemberForTheEleventh() throws Exception {
        List<Phone> phones = new ArrayList<>();
        for (int index = 0; index < 10; index++) {
            phones.add(open(household));
        }
        Phone sam = open(household, UUID.randomUUID(), () -> true, new Phone());
        assertThat(phones.getFirst().staysOpen()).isTrue();

        Phone eleventh = open(household);

        assertThat(phones.getFirst().isClosed()).isTrue();
        streams.publish(household, "one");
        assertThat(eleventh.next()).isEqualTo("one");
        assertThat(phones.get(1).next()).isEqualTo("one");
        assertThat(sam.next()).isEqualTo("one");
        assertThat(phones.getFirst().received).isEmpty();
    }

    @Test
    void pingsAStreamThatHasBeenSilentForTheInterval() throws Exception {
        streams = new ListStreams(Duration.ofMillis(50));

        Phone phone = open(household);

        assertThat(phone.next()).isEqualTo("ping");
        assertThat(phone.next()).isEqualTo("ping");
    }

    @Test
    void waitsForTheWholeIntervalBeforeAPing() throws Exception {
        Phone phone = open(household);

        assertThat(phone.received.poll(100, TimeUnit.MILLISECONDS)).isNull();
    }

    @Test
    void asksAboutTheSessionBeforeEachMessage() throws Exception {
        AtomicBoolean signedIn = new AtomicBoolean(true);
        Phone phone = open(household, alex, signedIn::get, new Phone());
        streams.publish(household, "one");
        assertThat(phone.next()).isEqualTo("one");

        signedIn.set(false);
        streams.publish(household, "two");

        assertThat(phone.isClosed()).isTrue();
        assertThat(phone.received).isEmpty();
    }

    @Test
    void asksOnceForEverythingAlreadyQueued() throws Exception {
        AtomicInteger checks = new AtomicInteger();
        Phone phone = blocked();
        open(household, alex, () -> checks.incrementAndGet() > 0, phone);
        streams.publish(household, "first");
        assertThat(phone.writing.await(2, TimeUnit.SECONDS)).isTrue();
        List<String> queued = IntStream.range(0, 50).mapToObj(Integer::toString).toList();
        queued.forEach(message -> streams.publish(household, message));

        held.forEach(CountDownLatch::countDown);

        assertThat(phone.next()).isEqualTo("first");
        for (String message : queued) {
            assertThat(phone.next()).isEqualTo(message);
        }
        assertThat(checks).hasValue(2);
    }

    @Test
    void asksAboutTheSessionBeforeEachPing() throws Exception {
        streams = new ListStreams(Duration.ofMillis(50));

        Phone phone = open(household, alex, () -> false, new Phone());

        assertThat(phone.isClosed()).isTrue();
        assertThat(phone.received).isEmpty();
    }

    @Test
    void closesAStreamWhoseSessionCannotBeChecked() throws Exception {
        Phone phone = open(
                household,
                alex,
                () -> {
                    throw new IllegalStateException("database down");
                },
                new Phone());

        streams.publish(household, "one");

        assertThat(phone.isClosed()).isTrue();
        assertThat(phone.received).isEmpty();
    }

    @Test
    void dropsAStreamThatCannotBeWrittenAndLeavesTheCompletionToTheContainer() throws Exception {
        AtomicBoolean asked = new AtomicBoolean();
        Phone phone = new Phone();
        phone.broken = true;
        open(
                household,
                alex,
                () -> {
                    asked.set(true);
                    return true;
                },
                phone);
        streams.publish(household, "one");
        assertThat(phone.writing.await(2, TimeUnit.SECONDS)).isTrue();

        assertThat(phone.staysOpen()).isTrue();
        asked.set(false);
        streams.publish(household, "two");
        Thread.sleep(100);
        assertThat(asked).isFalse();
    }

    @Test
    void forgetsAStreamTheContainerHasEnded() throws Exception {
        Phone phone = new Phone();
        ListStream stream = streams.open(household, alex, () -> true, phone).orElseThrow();

        stream.gone();
        streams.publish(household, "one");

        assertThat(phone.received.poll(100, TimeUnit.MILLISECONDS)).isNull();
        assertThat(phone.staysOpen()).isTrue();
    }

    @Test
    void completesAStreamThatTimesOut() throws Exception {
        Phone phone = new Phone();
        ListStream stream = streams.open(household, alex, () -> true, phone).orElseThrow();

        stream.close();

        assertThat(phone.isClosed()).isTrue();
    }

    @Test
    void closesEveryStreamAndRefusesNewOnesWhenShuttingDown() throws Exception {
        Phone phone = open(household);
        Phone elsewhere = open(UUID.randomUUID());

        streams.shutDown();

        assertThat(phone.isClosed()).isTrue();
        assertThat(elsewhere.isClosed()).isTrue();
        assertThat(streams.open(household, alex, () -> true, new Phone())).isEmpty();
    }
}
