package com.roucoux.listo.it;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
class ListReadIT extends ApplicationSupport {

    @Autowired
    EntityManagerFactory entities;

    @Test
    void readsTheListWithAsManyQueriesForTenItemsAsForOne() throws Exception {
        Person alex = founderWithHousehold("Alex");
        add(alex, "Lait", 100);
        long one = queriesToRead(alex);

        Person sam = enrol(invitationOf(alex), "Sam");
        for (String name : new String[] {
            "Pain", "Œufs", "Bananes", "Café", "Beurre", "Pâtes", "Yaourts", "Papier toilette", "Liquide vaisselle"
        }) {
            add(sam, name, 1);
        }
        take(sam, itemId(sam, "Pain"), true);

        assertThat(queriesToRead(alex)).isEqualTo(one);
    }

    private long queriesToRead(Person person) throws Exception {
        Statistics statistics = entities.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        assertThat(person.browser().get_("/list").getStatus()).isEqualTo(200);
        return statistics.getPrepareStatementCount();
    }
}
