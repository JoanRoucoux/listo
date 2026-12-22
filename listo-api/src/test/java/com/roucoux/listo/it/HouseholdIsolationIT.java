package com.roucoux.listo.it;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class HouseholdIsolationIT extends ApplicationSupport {

    @Test
    void neverShowsOrChangesAnythingOfTheOtherHousehold() throws Exception {
        Person alex = founderWithHousehold("Alex");
        Person sam = enrol(invitationOf(alex), "Sam");
        UUID other = moveToAHouseholdOfTheirOwn("Sam");

        assertThat(Browser.<List<String>>read(alex.browser().get_("/household/members"), "$[*].firstName"))
                .containsExactly("Alex");
        assertThat(Browser.<List<String>>read(sam.browser().get_("/household/members"), "$[*].firstName"))
                .containsExactly("Sam");
        assertThat(Browser.<String>read(alex.browser().get_("/store"), "$.name"))
                .isEqualTo("Marché");
        assertThat(Browser.<String>read(sam.browser().get_("/store"), "$.name")).isEqualTo("Halles");
        assertThat(Browser.<String>read(sam.browser().get_("/session"), "$.household.id"))
                .isEqualTo(other.toString());

        String invitation = invitationOf(sam);
        assertThat(Browser.<String>read(browser().preview(invitation), "$.householdName"))
                .isEqualTo("Voisins");
        enrol(invitation, "Robin");
        assertThat(Browser.<List<String>>read(alex.browser().get_("/household/members"), "$[*].firstName"))
                .containsExactly("Alex");

        assertThat(Browser.<List<String>>read(alex.browser().get_("/passkeys"), "$[*].id"))
                .containsExactly(alex.authenticator().credentialId());
        assertThat(alex.browser()
                        .delete_("/passkeys/" + sam.authenticator().credentialId())
                        .getStatus())
                .isEqualTo(404);
        assertThat(browser().signIn(sam.authenticator()).getStatus()).isEqualTo(200);
    }

    @Test
    void neverReachesAnArticleAnItemAListOrAMutationOfTheOtherHousehold() throws Exception {
        Person alex = founderWithHousehold("Alex");
        Person sam = enrol(invitationOf(alex), "Sam");
        moveToAHouseholdOfTheirOwn("Sam");
        openAListAndAnArticleFor("Halles");

        UUID mutation = UUID.randomUUID();
        String milk = articleId(alex, "Lait");
        assertThat(alex.browser()
                        .post_("/list/items", addition(mutation, milk, 100))
                        .getStatus())
                .isEqualTo(200);
        String item = itemId(alex, "Lait");
        String list = listId(alex);

        assertThat(Browser.<List<String>>read(sam.browser().get_("/articles"), "$[*].name"))
                .containsExactly("Cidre");
        assertThat(Browser.<List<String>>read(sam.browser().get_("/list"), "$.items[*].id"))
                .isEmpty();
        assertThat(listId(sam)).isNotEqualTo(list);

        var foreignArticle = sam.browser().post_("/list/items", addition(UUID.randomUUID(), milk, 1));
        assertThat(foreignArticle.getStatus()).isEqualTo(404);
        assertThat(Browser.<String>read(foreignArticle, "$.code")).isEqualTo("article-not-found");

        var change = sam.browser().patch_("/list/items/" + item, "{\"quantity\":5}");
        assertThat(change.getStatus()).isEqualTo(404);
        assertThat(Browser.<String>read(change, "$.code")).isEqualTo("item-not-found");
        assertThat(take(sam, item, true).getStatus()).isEqualTo(404);
        var removal = sam.browser().delete_("/list/items/" + item);
        assertThat(removal.getStatus()).isEqualTo(200);
        assertThat(Browser.<String>read(removal, "$.listId")).isEqualTo(listId(sam));
        assertThat(Browser.<String>read(sam.browser().post_("/list/completion", completion(list)), "$.id"))
                .isEqualTo(listId(sam));

        var reused = sam.browser().post_("/list/items", addition(mutation, articleId(sam, "Cidre"), 2));
        assertThat(Browser.<String>read(reused, "$.item.name")).isEqualTo("Cidre");

        assertThat(listId(alex)).isEqualTo(list);
        assertThat(revision(alex)).isEqualTo(1);
        assertThat(Browser.<List<Integer>>read(alex.browser().get_("/list"), "$.items[*].quantity"))
                .containsExactly(100);
    }

    private void openAListAndAnArticleFor(String storeName) {
        jdbc.sql("insert into shopping_list (id, store_id, revision, created_at)"
                        + " select gen_random_uuid(), id, 0, now() from store where name = ?")
                .param(storeName)
                .update();
        jdbc.sql("insert into article (id, household_id, name, folded_name, aisle, unit, usual_quantity, uses)"
                        + " select gen_random_uuid(), household_id, 'Cidre', 'cidre', 'drinks', 'volume', 75, 0"
                        + " from store where name = ?")
                .param(storeName)
                .update();
    }

    private UUID moveToAHouseholdOfTheirOwn(String username) {
        UUID household = UUID.randomUUID();
        UUID store = UUID.randomUUID();
        jdbc.sql("insert into household values (?, 'Voisins', now())")
                .param(household)
                .update();
        jdbc.sql("insert into store values (?, ?, 'Halles', now())")
                .params(store, household)
                .update();
        jdbc.sql("insert into store_aisle values (?, 0, 'drinks')").param(store).update();
        jdbc.sql("update member set household_id = ? where username = ?")
                .params(household, username)
                .update();
        return household;
    }
}
