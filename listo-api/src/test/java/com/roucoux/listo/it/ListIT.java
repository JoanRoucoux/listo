package com.roucoux.listo.it;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ListIT extends ApplicationSupport {

    @Test
    void keepsOneListFromTheFirstArticleToTheNextList() throws Exception {
        Person alex = founderWithHousehold("Alex");
        Person sam = enrol(invitationOf(alex), "Sam");

        assertThat(Browser.<Boolean>read(alex.browser().get_("/list"), "$.first"))
                .isTrue();
        assertThat(Browser.<List<String>>read(alex.browser().get_("/articles"), "$[?(@.uses == 1)].name"))
                .containsExactlyInAnyOrder(
                        "Lait",
                        "Pain",
                        "Œufs",
                        "Bananes",
                        "Café",
                        "Beurre",
                        "Pâtes",
                        "Yaourts",
                        "Papier toilette",
                        "Liquide vaisselle");

        UUID mutation = UUID.randomUUID();
        String milk = articleId(alex, "Lait");
        var added = alex.browser().post_("/list/items", addition(mutation, milk, 100));
        assertThat(added.getStatus()).isEqualTo(200);
        assertThat(Browser.<Integer>read(added, "$.revision")).isEqualTo(1);
        assertThat(Browser.<String>read(added, "$.item.addedBy.firstName")).isEqualTo("Alex");

        var repeated = alex.browser().post_("/list/items", addition(mutation, milk, 100));
        assertThat(Browser.<Integer>read(repeated, "$.revision")).isEqualTo(1);
        assertThat(Browser.<Integer>read(repeated, "$.item.quantity")).isEqualTo(100);

        var more = add(sam, "Lait", 50);
        assertThat(Browser.<Integer>read(more, "$.item.quantity")).isEqualTo(150);
        assertThat(Browser.<String>read(more, "$.item.addedBy.firstName")).isEqualTo("Alex");
        assertThat(Browser.<List<Integer>>read(alex.browser().get_("/articles"), "$[?(@.name == 'Lait')].uses"))
                .containsExactly(3);
        assertThat(Browser.<String>read(alex.browser().get_("/articles"), "$[0].name"))
                .isEqualTo("Lait");

        UUID soda = UUID.randomUUID();
        var created = sam.browser().post_("/list/items", newAddition(soda, "  eau  pétillante ", "drinks", "pack", 2));
        assertThat(created.getStatus()).isEqualTo(200);
        assertThat(Browser.<String>read(created, "$.item.name")).isEqualTo("Eau pétillante");
        assertThat(Browser.<String>read(created, "$.item.packWord")).isEqualTo("paquet");
        var retried = sam.browser().post_("/list/items", newAddition(soda, "  eau  pétillante ", "drinks", "pack", 2));
        assertThat(retried.getStatus()).isEqualTo(200);
        assertThat(Browser.<Integer>read(retried, "$.item.quantity")).isEqualTo(2);
        var duplicate = alex.browser()
                .post_("/list/items", newAddition(UUID.randomUUID(), "EAU PETILLANTE", "drinks", "pack", 1));
        assertThat(duplicate.getStatus()).isEqualTo(422);
        assertThat(Browser.<String>read(duplicate, "$.code")).isEqualTo("article-exists");

        String item = itemId(alex, "Lait");
        var taken = take(sam, item, true);
        assertThat(Browser.<String>read(taken, "$.item.takenBy.firstName")).isEqualTo("Sam");
        assertThat(Browser.<String>read(taken, "$.startedAt")).isNotBlank();
        assertThat(Browser.<String>read(alex.browser().get_("/list"), "$.startedAt"))
                .isNotBlank();
        int revision = revision(alex);
        assertThat(Browser.<Integer>read(take(alex, item, true), "$.revision")).isEqualTo(revision);
        var back = take(sam, item, false);
        assertThat(back.getContentAsString()).doesNotContain("takenBy").doesNotContain("startedAt");

        var changed = alex.browser().patch_("/list/items/" + item, "{\"quantity\":75}");
        assertThat(Browser.<Integer>read(changed, "$.item.quantity")).isEqualTo(75);
        var same = alex.browser().patch_("/list/items/" + item, "{\"quantity\":75}");
        assertThat(Browser.<Integer>read(same, "$.revision")).isEqualTo(Browser.<Integer>read(changed, "$.revision"));

        add(alex, "Pain", 1);
        String bread = itemId(alex, "Pain");
        take(alex, bread, true);
        var removed = alex.browser().delete_("/list/items/" + bread);
        assertThat(removed.getStatus()).isEqualTo(200);
        assertThat(removed.getContentAsString()).doesNotContain("startedAt").doesNotContain("item");
        var removedAgain = alex.browser().delete_("/list/items/" + bread);
        assertThat(Browser.<Integer>read(removedAgain, "$.revision"))
                .isEqualTo(Browser.<Integer>read(removed, "$.revision"));
        assertThat(alex.browser()
                        .patch_("/list/items/" + bread, "{\"quantity\":1}")
                        .getStatus())
                .isEqualTo(404);

        add(alex, "Œufs", 6);
        add(alex, "Beurre", 250);
        take(sam, item, true);
        String before = listId(alex);
        var finished = alex.browser().post_("/list/completion", completion(before, itemId(alex, "Beurre")));
        assertThat(finished.getStatus()).isEqualTo(200);
        assertThat(Browser.<String>read(finished, "$.id")).isNotEqualTo(before);
        assertThat(Browser.<Integer>read(finished, "$.revision")).isZero();
        assertThat(Browser.<Boolean>read(finished, "$.first")).isFalse();
        assertThat(Browser.<List<String>>read(finished, "$.items[*].name")).containsExactly("Eau pétillante", "Œufs");
        assertThat(Browser.<List<String>>read(finished, "$.items[*].addedBy.firstName"))
                .containsExactly("Sam", "Alex");
        assertThat(finished.getContentAsString()).doesNotContain("takenBy").doesNotContain("startedAt");

        var late = sam.browser().post_("/list/completion", completion(before));
        assertThat(Browser.<String>read(late, "$.id")).isEqualTo(Browser.<String>read(finished, "$.id"));
        assertThat(count("select count(*) from shopping_list")).isEqualTo(2);
        assertThat(count("select count(*) from list_item li join shopping_list l on l.id = li.list_id"
                        + " where l.finished_at is not null"))
                .isEqualTo(2);
    }

    @Test
    void seesNoNewArticleInInvisibleCharacters() throws Exception {
        Person alex = founderWithHousehold("Alex");

        var twin = alex.browser()
                .post_("/list/items", newAddition(UUID.randomUUID(), "La\u00adit\u200b", "fresh", "volume", 100));
        var nameless =
                alex.browser().post_("/list/items", newAddition(UUID.randomUUID(), "\u0301", "fresh", "piece", 1));

        assertThat(twin.getStatus()).isEqualTo(422);
        assertThat(Browser.<String>read(twin, "$.code")).isEqualTo("article-exists");
        assertThat(nameless.getStatus()).isEqualTo(400);
        assertThat(revision(alex)).isZero();
    }

    @Test
    void replacesTheAisleOrderAndTellsTheList() throws Exception {
        Person alex = founderWithHousehold("Alex");

        var ordered = alex.browser().put_("/store/aisles", "{\"aisles\":[\"fresh\",\"drinks\",\"bakery\"]}");

        assertThat(ordered.getStatus()).isEqualTo(200);
        assertThat(Browser.<List<String>>read(alex.browser().get_("/store"), "$.aisles"))
                .containsExactly("fresh", "drinks", "bakery");
        assertThat(revision(alex)).isEqualTo(1);
        alex.browser().put_("/store/aisles", "{\"aisles\":[\"fresh\",\"drinks\",\"bakery\"]}");
        assertThat(revision(alex)).isEqualTo(1);
        alex.browser().put_("/store/aisles", "{\"aisles\":[\"bakery\",\"fresh\"]}");
        assertThat(Browser.<List<String>>read(alex.browser().get_("/store"), "$.aisles"))
                .containsExactly("bakery", "fresh");
    }
}
