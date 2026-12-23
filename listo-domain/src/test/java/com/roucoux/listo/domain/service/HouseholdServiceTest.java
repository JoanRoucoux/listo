package com.roucoux.listo.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.roucoux.listo.domain.exception.business.HouseholdExistsException;
import com.roucoux.listo.domain.exception.business.HouseholdMissingException;
import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Completion;
import com.roucoux.listo.domain.model.IssuedInvitation;
import com.roucoux.listo.domain.model.Member;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class HouseholdServiceTest {

    private final Scenario world = new Scenario();

    @Test
    void createsAHouseholdAndItsStoreWithTheAislesInWalkingOrder() {
        Completion alex = world.founder("Alex");

        var created =
                world.household.create(alex.member().id(), " Maison ", " Marché ", List.of(Aisle.BAKERY, Aisle.FRESH));

        assertThat(created.name()).isEqualTo("Maison");
        var store = world.stores.store(alex.member().id(), null);
        assertThat(store.name()).isEqualTo("Marché");
        assertThat(store.aisles()).containsExactly(Aisle.BAKERY, Aisle.FRESH);
    }

    @Test
    void refusesASecondHousehold() {
        Completion alex = world.founderWithHousehold("Alex");

        assertThatThrownBy(() -> world.household.create(alex.member().id(), "Autre", "Autre", List.of(Aisle.FRESH)))
                .isInstanceOf(HouseholdExistsException.class);
        assertThat(world.store.households).hasSize(1);
    }

    @Test
    void refusesAMemberWithoutHousehold() {
        Completion alex = world.founder("Alex");

        assertThatThrownBy(() -> world.household.members(alex.member().id()))
                .isInstanceOf(HouseholdMissingException.class);
        assertThatThrownBy(() -> world.household.invite(alex.member().id()))
                .isInstanceOf(HouseholdMissingException.class);
        assertThatThrownBy(() -> world.stores.store(alex.member().id(), null))
                .isInstanceOf(HouseholdMissingException.class);
    }

    @Test
    void listsTheMembersFirstToJoinFirst() {
        Completion alex = world.founderWithHousehold("Alex");
        IssuedInvitation invitation = world.invite(alex);
        world.store.clock.advance(Duration.ofHours(1));
        Member sam = world.enrolment.start(invitation.token().value(), "Sam");
        world.store.addPasskey("Sam", "key-sam");
        world.enrolment.complete(sam.id(), null, "key-sam");

        assertThat(world.household.members(sam.id()))
                .extracting(Member::firstName)
                .containsExactly("Alex", "Sam");
        assertThat(invitation.expiresAt()).isEqualTo(alex.member().enrolledAt().plus(Duration.ofDays(7)));
        assertThat(world.store.invitations.values())
                .singleElement()
                .satisfies(saved -> assertThat(saved.tokenHash())
                        .isEqualTo(invitation.token().hash()));
    }
}
