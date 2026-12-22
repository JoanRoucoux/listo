package com.roucoux.listo.it;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.roucoux.listo.infrastructure.live.ListStreams;
import com.roucoux.listo.infrastructure.transaction.ShoppingListTransaction;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.transaction.support.TransactionTemplate;

@ExtendWith(OutputCaptureExtension.class)
class ListEventsIT extends ApplicationSupport {

    @LocalServerPort
    int port;

    @Autowired
    TransactionTemplate transactions;

    @Autowired
    ShoppingListTransaction lists;

    @Autowired
    ListStreams listStreams;

    private final List<EventStream> streams = new ArrayList<>();

    @AfterEach
    void hangUp() {
        streams.forEach(EventStream::close);
    }

    private EventStream stream(Browser browser) throws Exception {
        EventStream stream = EventStream.open(port, browser);
        streams.add(stream);
        assertThat(stream.status()).isEqualTo(200);
        return stream;
    }

    private static <T> T read(EventStream.Message message, String path) {
        assertThat(message.event()).isEqualTo("message");
        return JsonPath.read(message.data(), path);
    }

    private UUID memberId(String username) {
        return jdbc.sql("select id from member where username = ?")
                .param(username)
                .query(UUID.class)
                .single();
    }

    @Test
    void tellsSamWhatAlexDoesInUnderASecond() throws Exception {
        Person alex = founderWithHousehold("Alex");
        Person sam = enrol(invitationOf(alex), "Sam");
        EventStream events = stream(sam.browser());
        assertThat(events.header("Content-Type")).startsWith(MediaType.TEXT_EVENT_STREAM_VALUE);
        assertThat(events.header("Cache-Control")).isEqualTo("no-cache, no-transform");

        add(alex, "Œufs", 6);

        var added = events.next();
        assertThat(ListEventsIT.<String>read(added, "$.type")).isEqualTo("item-added");
        assertThat(ListEventsIT.<String>read(added, "$.listId")).isEqualTo(listId(alex));
        assertThat(ListEventsIT.<Integer>read(added, "$.revision")).isEqualTo(1);
        assertThat(ListEventsIT.<String>read(added, "$.author.firstName")).isEqualTo("Alex");
        assertThat(ListEventsIT.<String>read(added, "$.item.name")).isEqualTo("Œufs");
        assertThat(added.data()).doesNotContain("startedAt").doesNotContain("itemId");

        String item = itemId(alex, "Œufs");
        long before = System.nanoTime();
        take(alex, item, true);
        var taken = events.next();

        assertThat(Duration.ofNanos(System.nanoTime() - before)).isLessThan(Duration.ofSeconds(1));
        assertThat(ListEventsIT.<String>read(taken, "$.type")).isEqualTo("item-taken");
        assertThat(ListEventsIT.<String>read(taken, "$.item.takenBy.firstName")).isEqualTo("Alex");
        assertThat(ListEventsIT.<String>read(taken, "$.startedAt")).isNotBlank();
        assertThat(taken.data()).doesNotContain("mutationId");

        alex.browser().delete_("/list/items/" + item);
        var removed = events.next();
        assertThat(ListEventsIT.<String>read(removed, "$.type")).isEqualTo("item-removed");
        assertThat(ListEventsIT.<String>read(removed, "$.itemId")).isEqualTo(item);

        alex.browser().put_("/store/aisles", "{\"aisles\":[\"fresh\",\"bakery\"]}");
        assertThat(ListEventsIT.<String>read(events.next(), "$.type")).isEqualTo("store-changed");

        String list = listId(alex);
        alex.browser().post_("/list/completion", completion(list));
        var finished = events.next();
        assertThat(ListEventsIT.<String>read(finished, "$.type")).isEqualTo("list-finished");
        assertThat(ListEventsIT.<String>read(finished, "$.listId")).isEqualTo(list);
        assertThat(ListEventsIT.<Integer>read(finished, "$.revision")).isEqualTo(5);
    }

    @Test
    void saysNothingForARolledBackOrAnIdleWrite() throws Exception {
        Person alex = founderWithHousehold("Alex");
        add(alex, "Lait", 100);
        String item = itemId(alex, "Lait");
        EventStream events = stream(alex.browser());

        transactions.executeWithoutResult(status -> {
            lists.take(memberId("Alex"), UUID.fromString(item), true);
            status.setRollbackOnly();
        });
        take(alex, item, false);
        alex.browser().patch_("/list/items/" + item, "{\"quantity\":100}");
        alex.browser().delete_("/list/items/" + UUID.randomUUID());
        alex.browser().put_("/store/aisles", "{\"aisles\":[\"bakery\",\"fresh\"]}");
        alex.browser().patch_("/list/items/" + item, "{\"quantity\":200}");

        var message = events.next();
        assertThat(ListEventsIT.<String>read(message, "$.type")).isEqualTo("item-changed");
        assertThat(ListEventsIT.<Integer>read(message, "$.item.quantity")).isEqualTo(200);
        assertThat(ListEventsIT.<Integer>read(message, "$.revision")).isEqualTo(2);
    }

    @Test
    void announcesARepeatedAdditionOnceWithItsMutation() throws Exception {
        Person alex = founderWithHousehold("Alex");
        EventStream events = stream(alex.browser());
        UUID mutation = UUID.randomUUID();
        String milk = articleId(alex, "Lait");

        alex.browser().post_("/list/items", addition(mutation, milk, 100));
        alex.browser().post_("/list/items", addition(mutation, milk, 100));
        add(alex, "Pain", 1);

        assertThat(ListEventsIT.<String>read(events.next(), "$.mutationId")).isEqualTo(mutation.toString());
        assertThat(ListEventsIT.<String>read(events.next(), "$.item.name")).isEqualTo("Pain");
    }

    @Test
    void neverTellsAnotherHousehold() throws Exception {
        Person alex = founderWithHousehold("Alex");
        Person sam = enrol(invitationOf(alex), "Sam");
        UUID other = UUID.randomUUID();
        jdbc.sql("insert into household values (?, 'Voisins', now())")
                .param(other)
                .update();
        jdbc.sql("update member set household_id = ? where username = 'Sam'")
                .param(other)
                .update();
        EventStream theirs = stream(sam.browser());
        EventStream ours = stream(alex.browser());

        add(alex, "Lait", 100);

        assertThat(ListEventsIT.<String>read(ours.next(), "$.item.name")).isEqualTo("Lait");
        jdbc.sql("delete from spring_session where principal_name = 'Sam'").update();
        jdbc.sql("update member set household_id = (select household_id from member where username = 'Alex')"
                        + " where username = 'Sam'")
                .update();
        add(alex, "Pain", 1);
        assertThat(ListEventsIT.<String>read(ours.next(), "$.item.name")).isEqualTo("Pain");
        add(alex, "Café", 1);
        ours.next();
        theirs.assertNothingReceived();
    }

    @Test
    void saysNothingMoreToASessionThatSignedOut(CapturedOutput output) throws Exception {
        Person alex = founderWithHousehold("Alex");
        Person sam = enrol(invitationOf(alex), "Sam");
        EventStream events = stream(sam.browser());

        sam.browser().post_("/logout");
        add(alex, "Lait", 100);

        events.endsWithoutAnotherMessage();
        Thread.sleep(500);
        assertThat(output.getAll())
                .doesNotContain("AuthorizationDeniedException")
                .doesNotContain("already committed");
    }

    @Test
    void saysNothingMoreToASessionThatExpired() throws Exception {
        Person alex = founderWithHousehold("Alex");
        Person sam = enrol(invitationOf(alex), "Sam");
        EventStream events = stream(sam.browser());

        jdbc.sql("update spring_session set expiry_time = 0 where principal_name = 'Sam'")
                .update();
        add(alex, "Lait", 100);

        events.endsWithoutAnotherMessage();
    }

    @Test
    void saysNothingMoreToASessionWhosePasskeyWasDeleted() throws Exception {
        Person alex = founderWithHousehold("Alex");
        Person sam = enrol(invitationOf(alex), "Sam");
        SoftwareAuthenticator tablet = new SoftwareAuthenticator();
        sam.browser().register(tablet);
        Browser elsewhere = browser();
        elsewhere.signIn(tablet);
        EventStream events = stream(elsewhere);

        assertThat(sam.browser().delete_("/passkeys/" + tablet.credentialId()).getStatus())
                .isEqualTo(204);
        add(alex, "Lait", 100);

        events.endsWithoutAnotherMessage();
    }

    @Test
    void saysNothingMoreToASessionEndedByARecovery() throws Exception {
        Person alex = founderWithHousehold("Alex");
        Person sam = enrol(invitationOf(alex), "Sam");
        EventStream events = stream(sam.browser());
        Browser newPhone = browser();
        newPhone.recover(sam.recoveryCode());

        assertThat(newPhone.register(new SoftwareAuthenticator()).getStatus()).isEqualTo(200);
        add(alex, "Lait", 100);

        events.endsWithoutAnotherMessage();
    }

    @Test
    void refusesASignedOutClientAndAMemberWithoutHouseholdWithAProblem() throws Exception {
        try (EventStream anonymous = EventStream.open(port, browser())) {
            assertThat(anonymous.status()).isEqualTo(401);
            assertThat(anonymous.header("Content-Type")).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            assertThat(anonymous.body()).contains("\"status\":401");
        }
        Person alex = founder("Alex");
        try (EventStream homeless = EventStream.open(port, alex.browser())) {
            assertThat(homeless.status()).isEqualTo(403);
            assertThat(homeless.header("Content-Type")).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        }
    }

    @Test
    void logsTheSessionCheckOfARequestAndNotTheOneOfAStream(CapturedOutput output) throws Exception {
        Person alex = founderWithHousehold("Alex");
        EventStream events = stream(alex.browser());
        UUID household = jdbc.sql("select household_id from member where username = 'Alex'")
                .query(UUID.class)
                .single();
        long before = sessionChecksLogged(output);

        listStreams.publish(household, "{}");
        events.next();

        assertThat(sessionChecksLogged(output)).isEqualTo(before);
        alex.browser().get_("/list");
        assertThat(sessionChecksLogged(output)).isEqualTo(before + 1);
    }

    private static long sessionChecksLogged(CapturedOutput output) {
        return output.getAll()
                .lines()
                .filter(line -> line.contains("use case RegisterPasskey."))
                .count();
    }

    @Test
    void holdsNoDatabaseConnectionWhileAStreamIsOpen() throws Exception {
        Person alex = founderWithHousehold("Alex");
        Person sam = enrol(invitationOf(alex), "Sam");
        Person robin = enrol(invitationOf(alex), "Robin");
        for (Person person : List.of(alex, sam, robin)) {
            for (int index = 0; index < 10; index++) {
                stream(person.browser());
            }
        }

        assertThat(alex.browser().get_("/list").getStatus()).isEqualTo(200);
        add(alex, "Lait", 100);
        for (EventStream stream : streams) {
            assertThat(ListEventsIT.<String>read(stream.next(), "$.item.name")).isEqualTo("Lait");
        }
    }
}
