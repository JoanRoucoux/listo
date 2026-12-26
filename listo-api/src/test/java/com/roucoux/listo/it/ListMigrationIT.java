package com.roucoux.listo.it;

import static org.assertj.core.api.Assertions.assertThat;

import com.roucoux.listo.domain.model.ArticleName;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Testcontainers
class ListMigrationIT {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

    @Test
    void foldsTheNamesOfTheStoresThatAlreadyExistAsTheApplicationDoes() throws Exception {
        List<String> names = List.of(
                "Marché",
                "ÉPICERIE  À CÔTÉ",
                "Çà et Là",
                "Œufs & Cætera",
                "ŒUVRE",
                "L’Étal d'Été",
                "Boulangerie Noël ïÎ ûÜ ÿŸ",
                "Le\u00a0Petit\u202fCoin",
                "Li\u00addl\u200b");
        try (Connection connection = DriverManager.getConnection(
                        POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
                Liquibase liquibase = new Liquibase(
                        "db/changelog/changelog-master.xml",
                        new ClassLoaderResourceAccessor(),
                        new JdbcConnection(connection))) {
            JdbcClient jdbc = JdbcClient.create(new SingleConnectionDataSource(connection, true));
            liquibase.dropAll();
            liquibase.update(4, new Contexts().toString());
            UUID household = UUID.randomUUID();
            jdbc.sql("insert into household values (?, 'Maison', now())")
                    .param(household)
                    .update();
            names.forEach(name -> jdbc.sql("insert into store values (?, ?, ?, now())")
                    .params(UUID.randomUUID(), household, name)
                    .update());
            Map.of("bananes", 6, "eau", 900, "biere", 330, "lait", 200)
                    .forEach((name, quantity) -> jdbc.sql("insert into article"
                                    + " (id, household_id, name, folded_name, aisle, unit, usual_quantity, uses)"
                                    + " select ?, ?, name, folded_name, aisle, unit, ?, 3 from starter_article"
                                    + " where folded_name = ?")
                            .params(UUID.randomUUID(), household, quantity, name)
                            .update());
            connection.commit();

            liquibase.update(new Contexts(), new LabelExpression());

            assertThat(jdbc.sql("select folded_name, usual_quantity from article where household_id = ?"
                                    + " and folded_name in ('bananes', 'eau', 'biere', 'lait')")
                            .param(household)
                            .query((row, index) -> Map.entry(row.getString(1), row.getInt(2)))
                            .list())
                    .containsExactlyInAnyOrder(
                            Map.entry("bananes", 1),
                            Map.entry("eau", 150),
                            Map.entry("biere", 330),
                            Map.entry("lait", 200));

            assertThat(jdbc.sql("select name, folded_name from store")
                            .query((row, index) -> Map.entry(row.getString(1), row.getString(2)))
                            .list())
                    .hasSize(names.size())
                    .allSatisfy(store -> assertThat(store.getValue()).isEqualTo(ArticleName.fold(store.getKey())));

            jdbc.sql("insert into store (id, household_id, name, created_at) values (?, ?, 'Halles', now())")
                    .params(UUID.randomUUID(), household)
                    .update();
            connection.commit();

            assertThat(jdbc.sql("select count(*) from information_schema.columns where table_name = 'recipe'"
                                    + " and column_name = 'mutation_id'")
                            .query(Integer.class)
                            .single())
                    .isEqualTo(1);

            liquibase.rollback(10, new Contexts().toString());

            assertThat(jdbc.sql("select count(*) from information_schema.tables where table_name in ('recipe',"
                                    + " 'recipe_ingredient', 'recipe_step', 'cooking', 'list_recipe',"
                                    + " 'list_item_recipe', 'cupboard_check', 'meal')")
                            .query(Integer.class)
                            .single())
                    .isZero();

            assertThat(jdbc.sql("select count(*) from information_schema.columns where column_name in"
                                    + " ('carried', 'carried_again', 'complete_recipes', 'meal_id', 'planned_at',"
                                    + " 'ordered_at', 'sourced_at', 'stretched_at')"
                                    + " or table_name = 'recipe' and column_name = 'mutation_id'")
                            .query(Integer.class)
                            .single())
                    .isZero();

            assertThat(jdbc.sql("select count(*) from information_schema.columns"
                                    + " where table_name = 'store' and column_name in ('folded_name', 'removed_at')")
                            .query(Integer.class)
                            .single())
                    .isZero();
        }
    }

    @Test
    void givesTheHouseholdsAndStoresThatAlreadyExistACatalogueAndAnActiveList() throws Exception {
        try (Connection connection = DriverManager.getConnection(
                        POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
                Liquibase liquibase = new Liquibase(
                        "db/changelog/changelog-master.xml",
                        new ClassLoaderResourceAccessor(),
                        new JdbcConnection(connection))) {
            JdbcClient jdbc = JdbcClient.create(new SingleConnectionDataSource(connection, true));
            liquibase.dropAll();
            liquibase.update(3, new Contexts().toString());
            UUID household = UUID.randomUUID();
            jdbc.sql("insert into household values (?, 'Maison', now())")
                    .param(household)
                    .update();
            jdbc.sql("insert into store values (?, ?, 'Marché', now())")
                    .params(UUID.randomUUID(), household)
                    .update();
            connection.commit();

            liquibase.update(new Contexts(), new LabelExpression());

            int starters = jdbc.sql("select count(*) from starter_article")
                    .query(Integer.class)
                    .single();
            assertThat(jdbc.sql("select count(*) from article where household_id = ?")
                            .param(household)
                            .query(Integer.class)
                            .single())
                    .isEqualTo(starters);
            assertThat(jdbc.sql("select count(*) from shopping_list where finished_at is null and revision = 0")
                            .query(Integer.class)
                            .single())
                    .isEqualTo(1);
        }
    }

    @Test
    void addsTheEverydayArticlesOnlyWhereTheNameWasNeverThere() throws Exception {
        try (Connection connection = DriverManager.getConnection(
                        POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
                Liquibase liquibase = new Liquibase(
                        "db/changelog/changelog-master.xml",
                        new ClassLoaderResourceAccessor(),
                        new JdbcConnection(connection))) {
            JdbcClient jdbc = JdbcClient.create(new SingleConnectionDataSource(connection, true));
            liquibase.dropAll();
            liquibase.update(12, new Contexts().toString());
            UUID kept = UUID.randomUUID();
            UUID removed = UUID.randomUUID();
            for (UUID household : List.of(kept, removed)) {
                jdbc.sql("insert into household values (?, 'Maison', now())")
                        .param(household)
                        .update();
                jdbc.sql("insert into article (id, household_id, name, folded_name, aisle, unit, usual_quantity,"
                                + " uses, removed_at) values (?, ?, 'Coriandre', 'coriandre', 'grocery', 'weight',"
                                + " 30, 4, case when ? then now() end)")
                        .params(UUID.randomUUID(), household, household.equals(removed))
                        .update();
            }
            connection.commit();

            liquibase.update(new Contexts(), new LabelExpression());

            for (UUID household : List.of(kept, removed)) {
                assertThat(jdbc.sql("select unit from article where household_id = ? and folded_name = 'coriandre'")
                                .param(household)
                                .query(String.class)
                                .list())
                        .containsExactly("weight");
                assertThat(jdbc.sql("select name, unit, pack_word, usual_quantity, uses from article"
                                        + " where household_id = ? and folded_name = 'lait de coco'")
                                .param(household)
                                .query((row, index) -> List.of(
                                        row.getString(1),
                                        row.getString(2),
                                        row.getString(3),
                                        row.getInt(4),
                                        row.getInt(5)))
                                .single())
                        .containsExactly("Lait de coco", "pack", "boîte", 1, 0);
                assertThat(jdbc.sql("select count(*) from article where household_id = ?")
                                .param(household)
                                .query(Integer.class)
                                .single())
                        .isEqualTo(62);
            }

            liquibase.rollback(3, new Contexts().toString());

            assertThat(jdbc.sql("select count(*) from starter_article where folded_name = 'lait de coco'")
                            .query(Integer.class)
                            .single())
                    .isZero();
            assertThat(jdbc.sql("select count(*) from information_schema.columns where table_name = 'list_item'"
                                    + " and column_name in ('unit', 'pack_word')")
                            .query(Integer.class)
                            .single())
                    .isZero();
        }
    }

    @Test
    void addsThePastaExceptTheOnesAHouseholdAlreadyNamed() throws Exception {
        try (Connection connection = DriverManager.getConnection(
                        POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
                Liquibase liquibase = new Liquibase(
                        "db/changelog/changelog-master.xml",
                        new ClassLoaderResourceAccessor(),
                        new JdbcConnection(connection))) {
            JdbcClient jdbc = JdbcClient.create(new SingleConnectionDataSource(connection, true));
            liquibase.dropAll();
            liquibase.update(14, new Contexts().toString());
            UUID household = UUID.randomUUID();
            jdbc.sql("insert into household values (?, 'Maison', now())")
                    .param(household)
                    .update();
            for (String name : List.of("spaghetti", "penne")) {
                jdbc.sql("insert into article (id, household_id, name, folded_name, aisle, unit, pack_word,"
                                + " usual_quantity, uses) values (?, ?, ?, ?, 'grocery', 'pack', 'paquet', 1, 3)")
                        .params(UUID.randomUUID(), household, name, name)
                        .update();
            }
            connection.commit();

            liquibase.update(new Contexts(), new LabelExpression());

            assertThat(jdbc.sql("select folded_name from article where household_id = ?")
                            .param(household)
                            .query(String.class)
                            .list())
                    .containsExactlyInAnyOrder(
                            "spaghetti",
                            "penne",
                            "coquillettes",
                            "macaronis",
                            "fusilli",
                            "torsades",
                            "tagliatelles",
                            "farfalles",
                            "plaques de lasagnes",
                            "vermicelles",
                            "nouilles",
                            "gnocchis",
                            "raviolis",
                            "tortellinis");
        }
    }
}
