package com.roucoux.listo.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.ArticleName;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ListSchemaIT extends ApplicationSupport {

    record Starter(String name, String foldedName, String aisle, String unit, String packWord, int usual, int uses) {}

    private List<Starter> starters() {
        return jdbc.sql("select name, folded_name, aisle, unit, pack_word, usual_quantity, uses from starter_article")
                .query((row, index) -> new Starter(
                        row.getString(1),
                        row.getString(2),
                        row.getString(3),
                        row.getString(4),
                        row.getString(5),
                        row.getInt(6),
                        row.getInt(7)))
                .list();
    }

    @Test
    void startsEveryHouseholdWithAboutOneHundredAndEightyArticles() {
        List<Starter> starters = starters();

        assertThat(starters).hasSizeBetween(175, 190);
        assertThat(starters).extracting(Starter::foldedName).doesNotHaveDuplicates();
        assertThat(starters)
                .extracting(Starter::name)
                .contains(
                        "Coriandre",
                        "Lait de coco",
                        "Flocons d’avoine",
                        "Échalotes",
                        "Sauce soja",
                        "Cabillaud",
                        "Coquillettes",
                        "Gnocchis");
        assertThat(starters).allSatisfy(starter -> {
            assertThat(starter.foldedName()).isEqualTo(ArticleName.fold(starter.name()));
            assertThat(ArticleName.normalize(starter.name())).isEqualTo(starter.name());
            assertThat(starter.name()).doesNotContain("'");
        });
        assertThat(starters)
                .extracting(Starter::aisle)
                .containsOnly(Arrays.stream(Aisle.values()).map(Aisle::code).toArray(String[]::new));
        assertThat(starters.stream().map(Starter::aisle).distinct()).hasSize(8);
        assertThat(starters).filteredOn(starter -> starter.uses() == 1).hasSize(10);
        assertThat(starters).extracting(Starter::uses).containsOnly(0, 1);
    }

    @Test
    void countsEveryArticleTheWayItIsBought() {
        assertThat(starters()).allSatisfy(starter -> {
            switch (starter.unit()) {
                case "weight" -> assertThat(starter.usual()).isBetween(50, 5000);
                case "volume" -> assertThat(starter.usual()).isBetween(10, 1000);
                default -> assertThat(starter.usual()).isEqualTo(1);
            }
            if (starter.unit().equals("pack")) {
                assertThat(starter.packWord()).isIn("paquet", "botte", "boîte", "pot", "sachet", "tête", "bouteille");
            } else {
                assertThat(starter.packWord()).isNull();
            }
        });
    }

    @Test
    void keepsOneArticlePerFoldedNameOneActiveListPerStoreAndOneLinePerArticle() {
        UUID household = household();
        UUID store = store(household);
        UUID member = member(household);
        UUID article = article(household, "cidre");
        UUID list = list(store, false);
        list(store, true);
        list(store, true);
        item(list, article, member);

        assertThatThrownBy(() -> article(household, "cidre")).hasMessageContaining("article_household_folded_name_key");
        assertThatThrownBy(() -> list(store, false)).hasMessageContaining("shopping_list_active_key");
        assertThatThrownBy(() -> item(list, article, member)).hasMessageContaining("list_item_list_article_key");
    }

    @Test
    void keepsOneArticlePerFoldedNameAmongThoseNotRemoved() {
        UUID household = household();
        removed(article(household, "cidre"));
        removed(article(household, "cidre"));
        article(household, "cidre");

        assertThatThrownBy(() -> article(household, "cidre")).hasMessageContaining("article_household_folded_name_key");
    }

    private void removed(UUID article) {
        jdbc.sql("update article set removed_at = now() where id = ?")
                .param(article)
                .update();
    }

    @Test
    void keepsOneStorePerFoldedNameAmongThoseNotRemoved() {
        UUID household = household();
        namedStore(household, "lidl", true);
        namedStore(household, "lidl", true);
        namedStore(household, "lidl", false);
        namedStore(household(), "lidl", false);

        assertThatThrownBy(() -> namedStore(household, "lidl", false))
                .hasMessageContaining("store_household_folded_name_key");
    }

    private void namedStore(UUID household, String name, boolean removed) {
        jdbc.sql("insert into store (id, household_id, name, folded_name, created_at, removed_at)"
                        + " values (?, ?, ?, ?, now(), case when ? then now() end)")
                .params(UUID.randomUUID(), household, name, name, removed)
                .update();
    }

    private UUID household() {
        UUID id = UUID.randomUUID();
        jdbc.sql("insert into household values (?, 'Maison', now())").param(id).update();
        return id;
    }

    private UUID store(UUID household) {
        UUID id = UUID.randomUUID();
        jdbc.sql("insert into store (id, household_id, name, folded_name, created_at)"
                        + " values (?, ?, 'Marché', ?, now())")
                .params(id, household, id.toString())
                .update();
        return id;
    }

    private UUID member(UUID household) {
        UUID id = UUID.randomUUID();
        jdbc.sql("insert into member (id, first_name, username, household_id, created_at)"
                        + " values (?, 'Alex', 'Alex', ?, now())")
                .params(id, household)
                .update();
        return id;
    }

    private UUID article(UUID household, String name) {
        UUID id = UUID.randomUUID();
        jdbc.sql("insert into article (id, household_id, name, folded_name, aisle, unit, usual_quantity, uses)"
                        + " values (?, ?, ?, ?, 'drinks', 'volume', 75, 0)")
                .params(id, household, name, name)
                .update();
        return id;
    }

    private UUID list(UUID store, boolean finished) {
        UUID id = UUID.randomUUID();
        jdbc.sql("insert into shopping_list (id, store_id, revision, created_at, finished_at)"
                        + " values (?, ?, 0, now(), case when ? then now() end)")
                .params(id, store, finished)
                .update();
        return id;
    }

    private void item(UUID list, UUID article, UUID member) {
        jdbc.sql("insert into list_item (id, list_id, article_id, quantity, added_by, added_at)"
                        + " values (?, ?, ?, 1, ?, now())")
                .params(UUID.randomUUID(), list, article, member)
                .update();
    }
}
