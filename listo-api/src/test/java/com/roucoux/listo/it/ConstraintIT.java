package com.roucoux.listo.it;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

class ConstraintIT extends ApplicationSupport {

    @Test
    void keepsUsernamesAndRecoveryCodeHashesUnique() {
        member("Alex", "a".repeat(64));

        assertThatThrownBy(() -> member("Alex", null))
                .isInstanceOf(DuplicateKeyException.class)
                .hasMessageContaining("member_username_key");
        assertThatThrownBy(() -> member("Sam", "a".repeat(64)))
                .isInstanceOf(DuplicateKeyException.class)
                .hasMessageContaining("member_recovery_code_hash_key");
    }

    @Test
    void keepsTokenHashesAndInvitedMembersUnique() {
        UUID household = household();
        UUID alex = member("Alex", null);
        UUID sam = member("Sam", null);
        invitation(household, alex, "b".repeat(64), sam);

        assertThatThrownBy(() -> invitation(household, alex, "b".repeat(64), null))
                .hasMessageContaining("invitation_token_hash_key");
        assertThatThrownBy(() -> invitation(household, alex, "c".repeat(64), sam))
                .hasMessageContaining("invitation_member_key");
    }

    @Test
    void keepsOneAislePerPositionInAStore() {
        UUID household = household();
        UUID store = UUID.randomUUID();
        jdbc.sql("insert into store (id, household_id, name, folded_name, created_at)"
                        + " values (?, ?, 'Marché', 'marche', now())")
                .params(store, household)
                .update();
        jdbc.sql("insert into store_aisle values (?, 0, 'fresh')").param(store).update();

        assertThatThrownBy(() -> jdbc.sql("insert into store_aisle values (?, 0, 'bakery')")
                        .param(store)
                        .update())
                .hasMessageContaining("store_aisle_position_key");
    }

    @Test
    void keepsOneWebAuthnUserPerName() {
        jdbc.sql("insert into user_entities values ('one', 'Alex', 'Alex')").update();

        assertThatThrownBy(() -> jdbc.sql("insert into user_entities values ('two', 'Alex', 'Alex')")
                        .update())
                .hasMessageContaining("user_entities_name_key");
    }

    private UUID household() {
        UUID id = UUID.randomUUID();
        jdbc.sql("insert into household values (?, 'Maison', now())").param(id).update();
        return id;
    }

    private UUID member(String username, String recoveryCodeHash) {
        UUID id = UUID.randomUUID();
        jdbc.sql("insert into member (id, first_name, username, recovery_code_hash, created_at)"
                        + " values (?, ?, ?, ?, now())")
                .params(id, username, username, recoveryCodeHash)
                .update();
        return id;
    }

    private void invitation(UUID household, UUID invitedBy, String hash, UUID member) {
        jdbc.sql("insert into invitation (id, token_hash, household_id, invited_by, created_at, expires_at, member_id)"
                        + " values (?, ?, ?, ?, now(), now(), ?)")
                .params(UUID.randomUUID(), hash, household, invitedBy, member)
                .update();
    }
}
