package com.roucoux.listo.it;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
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
    void givesTheHouseholdsAndStoresThatAlreadyExistACatalogueAndAnActiveList() throws Exception {
        try (Connection connection = DriverManager.getConnection(
                        POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
                Liquibase liquibase = new Liquibase(
                        "db/changelog/changelog-master.xml",
                        new ClassLoaderResourceAccessor(),
                        new JdbcConnection(connection))) {
            JdbcClient jdbc = JdbcClient.create(new SingleConnectionDataSource(connection, true));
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
}
