package com.roucoux.listo.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import com.roucoux.listo.domain.model.ShoppingList;
import com.roucoux.listo.domain.port.out.ShoppingListRepositoryPort;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

class ListConcurrencyIT extends ApplicationSupport {

    @MockitoSpyBean
    ShoppingListRepositoryPort lists;

    private Person alex;
    private Person sam;

    private void household() throws Exception {
        alex = founderWithHousehold("Alex");
        sam = enrol(invitationOf(alex), "Sam");
    }

    @Test
    void addsTheSameArticleTwiceAtOnceIntoOneLine() throws Exception {
        household();
        String milk = articleId(alex, "Lait");
        doAnswer(Race.meeting()).when(lists).findItems(any());

        var answers = Race.between(
                () -> alex.browser().post_("/list/items", addition(UUID.randomUUID(), milk, 100)),
                () -> sam.browser().post_("/list/items", addition(UUID.randomUUID(), milk, 50)));

        assertThat(answers).extracting(MockHttpServletResponse::getStatus).containsExactly(200, 200);
        assertThat(count("select count(*) from list_item")).isEqualTo(1);
        assertThat(count("select quantity from list_item")).isEqualTo(150);
        assertThat(count("select uses from article where name = 'Lait'")).isEqualTo(3);
        assertThat(revision(alex)).isEqualTo(2);
    }

    @Test
    void appliesOneMutationSentTwiceAtOnce() throws Exception {
        household();
        String body = newAddition(UUID.randomUUID(), "Kéfir", "drinks", "volume", 75);
        doAnswer(Race.meeting()).when(lists).findMutatedArticle(any(), any());

        var answers = Race.between(
                () -> alex.browser().post_("/list/items", body),
                () -> sam.browser().post_("/list/items", body));

        assertThat(answers).extracting(MockHttpServletResponse::getStatus).containsExactly(200, 200);
        assertThat(count("select quantity from list_item")).isEqualTo(75);
        assertThat(revision(alex)).isEqualTo(1);
    }

    @Test
    void createsOneArticleForTwoNewOnesAtOnce() throws Exception {
        household();
        doAnswer(Race.meeting()).when(lists).findItems(any());

        var answers = Race.between(
                () -> alex.browser()
                        .post_("/list/items", newAddition(UUID.randomUUID(), "Kéfir", "drinks", "volume", 75)),
                () -> sam.browser()
                        .post_("/list/items", newAddition(UUID.randomUUID(), "kefir", "drinks", "volume", 75)));

        assertThat(answers).extracting(MockHttpServletResponse::getStatus).containsExactlyInAnyOrder(200, 422);
        assertThat(count("select count(*) from article where folded_name = 'kefir'"))
                .isEqualTo(1);
    }

    private String secondStore() throws Exception {
        var created = alex.browser().post_("/stores", "{\"name\":\"Lidl\"}");
        assertThat(created.getStatus()).isEqualTo(201);
        return Browser.read(created, "$.id");
    }

    private String firstStore() throws Exception {
        return Browser.read(alex.browser().get_("/stores"), "$[0].id");
    }

    @Test
    void keepsBothUsesOfOneArticleAddedInTwoStoresAtOnce() throws Exception {
        household();
        String lidl = secondStore();
        String milk = articleId(alex, "Lait");
        doAnswer(Race.meeting()).when(lists).findItems(any());

        var answers = Race.between(
                () -> alex.browser().post_("/list/items", addition(UUID.randomUUID(), milk, 100)),
                () -> sam.browser().post_("/list/items?storeId=" + lidl, addition(UUID.randomUUID(), milk, 50)));

        assertThat(answers).extracting(MockHttpServletResponse::getStatus).containsExactly(200, 200);
        assertThat(count("select count(*) from list_item")).isEqualTo(2);
        assertThat(count("select uses from article where name = 'Lait'")).isEqualTo(3);
    }

    @Test
    void appliesOneMutationSentToTwoStoresAtOnce() throws Exception {
        household();
        String lidl = secondStore();
        String body = newAddition(UUID.randomUUID(), "Kéfir", "drinks", "volume", 75);
        doAnswer(Race.meeting()).when(lists).findMutatedArticle(any(), any());

        var answers = Race.between(
                () -> alex.browser().post_("/list/items", body),
                () -> sam.browser().post_("/list/items?storeId=" + lidl, body));

        assertThat(answers).extracting(MockHttpServletResponse::getStatus).containsExactly(200, 200);
        assertThat(count("select count(*) from list_item")).isEqualTo(1);
        assertThat(count("select uses from article where folded_name = 'kefir'"))
                .isEqualTo(1);
    }

    @Test
    void neverAddsToAStoreThatIsBeingRemoved() throws Exception {
        household();
        String lidl = secondStore();
        String milk = articleId(alex, "Lait");
        AtomicReference<Future<?>> removing = new AtomicReference<>();
        try (ExecutorService thread = Executors.newSingleThreadExecutor()) {
            doAnswer(Race.during(() -> sam.browser().delete_("/stores/" + lidl), removing, thread))
                    .when(lists)
                    .findItems(any());

            var added = alex.browser().post_("/list/items?storeId=" + lidl, addition(UUID.randomUUID(), milk, 1));

            assertThat(added.getStatus()).isEqualTo(200);
            var removed = (MockHttpServletResponse) removing.get().get(30, TimeUnit.SECONDS);
            assertThat(removed.getStatus()).isEqualTo(204);
            assertThat(count("select count(*) from list_item li join shopping_list l on l.id = li.list_id"
                            + " join store s on s.id = l.store_id"
                            + " where s.removed_at is not null and li.added_at <= s.removed_at"))
                    .isEqualTo(1);
        }
    }

    @Test
    void createsOneStoreForTwoOfTheSameNameAtOnce() throws Exception {
        household();
        doAnswer(Race.meeting()).when(lists).save(any(ShoppingList.class));

        var answers = Race.between(
                () -> alex.browser().post_("/stores", "{\"name\":\"Épicerie\"}"),
                () -> sam.browser().post_("/stores", "{\"name\":\"epicerie\"}"));

        assertThat(answers).extracting(MockHttpServletResponse::getStatus).containsExactlyInAnyOrder(201, 422);
        assertThat(count("select count(*) from store where folded_name = 'epicerie'"))
                .isEqualTo(1);
    }

    @Test
    void keepsOneStoreWhenTheLastTwoAreRemovedAtOnce() throws Exception {
        household();
        String market = firstStore();
        String lidl = secondStore();
        doAnswer(Race.meeting()).when(lists).findActive(any());

        var answers = Race.between(
                () -> alex.browser().delete_("/stores/" + market),
                () -> sam.browser().delete_("/stores/" + lidl));

        assertThat(answers).extracting(MockHttpServletResponse::getStatus).containsExactlyInAnyOrder(204, 422);
        assertThat(count("select count(*) from store where removed_at is null")).isEqualTo(1);
    }

    @Test
    void letsTheHouseholdInviteWhileAListIsBeingWritten() throws Exception {
        household();
        String milk = articleId(alex, "Lait");
        AtomicReference<Future<?>> inviting = new AtomicReference<>();
        try (ExecutorService thread = Executors.newSingleThreadExecutor()) {
            doAnswer(invocation -> {
                        inviting.set(thread.submit(() -> invitationOf(sam)));
                        inviting.get().get(10, TimeUnit.SECONDS);
                        return invocation.callRealMethod();
                    })
                    .when(lists)
                    .findItems(any());

            var added = alex.browser().post_("/list/items", addition(UUID.randomUUID(), milk, 1));

            assertThat(added.getStatus()).isEqualTo(200);
            assertThat(count("select count(*) from invitation where invited_by ="
                            + " (select id from member where username = 'Sam')"))
                    .isEqualTo(1);
        }
    }

    @Test
    void takesACarriedItemOnTheNextListWhenItIsTakenDuringACompletion() throws Exception {
        household();
        add(alex, "Lait", 100);
        add(alex, "Pain", 1);
        take(alex, itemId(alex, "Lait"), true);
        String bread = itemId(alex, "Pain");
        String before = listId(alex);

        var taken = whileFinishing(before, () -> take(sam, bread, true));

        assertThat(taken.getStatus()).isEqualTo(200);
        assertThat(Browser.<String>read(taken, "$.listId")).isNotEqualTo(before);
        assertThat(Browser.<List<String>>read(alex.browser().get_("/list"), "$.items[?(@.takenAt)].name"))
                .containsExactly("Pain");
        assertOneActiveList();
    }

    @Test
    void doesNotTakeAForgottenItemOnceTheListIsFinished() throws Exception {
        household();
        add(alex, "Pain", 1);
        String bread = itemId(alex, "Pain");

        var taken = whileFinishing(listId(alex), () -> take(sam, bread, true), bread);

        assertThat(taken.getStatus()).isEqualTo(404);
        assertThat(count("select count(*) from list_item where taken_at is not null"))
                .isZero();
    }

    @Test
    void putsAnArticleAddedDuringACompletionOnTheNextList() throws Exception {
        household();
        add(alex, "Lait", 100);
        take(alex, itemId(alex, "Lait"), true);
        String before = listId(alex);
        String bread = articleId(sam, "Pain");

        var added =
                whileFinishing(before, () -> sam.browser().post_("/list/items", addition(UUID.randomUUID(), bread, 1)));

        assertThat(added.getStatus()).isEqualTo(200);
        assertThat(Browser.<String>read(added, "$.listId")).isNotEqualTo(before);
        assertThat(Browser.<List<String>>read(alex.browser().get_("/list"), "$.items[*].name"))
                .containsExactly("Pain");
        assertOneActiveList();
    }

    @Test
    void finishesOnceForTwoCompletionsAtOnce() throws Exception {
        household();
        add(alex, "Lait", 100);
        String body = completion(listId(alex));
        doAnswer(Race.meeting()).when(lists).findActive(any());

        var answers = Race.between(
                () -> alex.browser().post_("/list/completion", body),
                () -> sam.browser().post_("/list/completion", body));

        assertThat(answers).extracting(MockHttpServletResponse::getStatus).containsExactly(200, 200);
        assertThat(Browser.<String>read(answers.getFirst(), "$.id"))
                .isEqualTo(Browser.<String>read(answers.getLast(), "$.id"));
        assertThat(count("select count(*) from shopping_list")).isEqualTo(2);
        assertThat(count("select count(*) from list_item")).isEqualTo(1);
        assertOneActiveList();
    }

    @Test
    void readsOneStateOfTheListWhileItIsFinished() throws Exception {
        household();
        add(alex, "Lait", 100);
        String before = listId(alex);
        AtomicReference<Future<?>> finishing = new AtomicReference<>();
        try (ExecutorService thread = Executors.newSingleThreadExecutor()) {
            doAnswer(Race.during(() -> sam.browser().post_("/list/completion", completion(before)), finishing, thread))
                    .when(lists)
                    .findActive(any());

            var read = alex.browser().get_("/list");

            finishing.get().get(30, TimeUnit.SECONDS);
            assertThat(Browser.<String>read(read, "$.id")).isEqualTo(before);
            assertThat(Browser.<List<String>>read(read, "$.items[*].name")).containsExactly("Lait");
        }
    }

    @Test
    void ordersTheAislesOfTheNextListWhenTheyAreMovedDuringACompletion() throws Exception {
        household();
        add(alex, "Lait", 100);
        AtomicReference<Future<?>> ordering = new AtomicReference<>();
        try (ExecutorService thread = Executors.newSingleThreadExecutor()) {
            doAnswer(Race.during(
                            () -> sam.browser().put_("/store/aisles", "{\"aisles\":[\"fresh\",\"bakery\"]}"),
                            ordering,
                            thread))
                    .when(lists)
                    .deleteMutationsBefore(any(), any());

            var finished = alex.browser().post_("/list/completion", completion(listId(alex)));

            assertThat(finished.getStatus()).isEqualTo(200);
            var ordered = (MockHttpServletResponse) ordering.get().get(30, TimeUnit.SECONDS);
            assertThat(ordered.getStatus()).isEqualTo(200);
            assertThat(listId(alex)).isEqualTo(Browser.<String>read(finished, "$.id"));
            assertThat(revision(alex)).isEqualTo(1);
            assertOneActiveList();
        }
    }

    private MockHttpServletResponse whileFinishing(
            String listId, java.util.concurrent.Callable<MockHttpServletResponse> meanwhile, String... forgotten)
            throws Exception {
        AtomicReference<Future<?>> running = new AtomicReference<>();
        try (ExecutorService thread = Executors.newSingleThreadExecutor()) {
            doAnswer(Race.during(meanwhile, running, thread)).when(lists).findItems(any());

            var finished = alex.browser().post_("/list/completion", completion(listId, forgotten));

            assertThat(finished.getStatus()).isEqualTo(200);
            return (MockHttpServletResponse) running.get().get(30, TimeUnit.SECONDS);
        }
    }

    private void assertOneActiveList() {
        assertThat(count("select count(*) from shopping_list where finished_at is null"))
                .isEqualTo(1);
    }
}
