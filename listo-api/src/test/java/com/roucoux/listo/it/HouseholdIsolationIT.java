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
