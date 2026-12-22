package com.roucoux.listo.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.roucoux.listo.domain.exception.business.EnrolmentLinkUnusableException;
import com.roucoux.listo.domain.exception.business.PasskeyMissingException;
import com.roucoux.listo.domain.model.Completion;
import com.roucoux.listo.domain.model.EnrolmentKind;
import com.roucoux.listo.domain.model.IssuedInvitation;
import com.roucoux.listo.domain.model.Member;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class EnrolmentServiceTest {

    private final Scenario world = new Scenario();

    @Test
    void previewsTheFounderLinkWhileNobodyIsEnrolled() {
        assertThat(world.enrolment.preview(Scenario.FOUNDER).kind()).isEqualTo(EnrolmentKind.FOUNDER);
        assertThat(world.store.members).isEmpty();
    }

    @Test
    void refusesAnUnknownToken() {
        assertThatThrownBy(() -> world.enrolment.preview("nope")).isInstanceOf(EnrolmentLinkUnusableException.class);
        assertThatThrownBy(() -> world.enrolment.start("nope", "Alex"))
                .isInstanceOf(EnrolmentLinkUnusableException.class);
    }

    @Test
    void keepsTheSameFounderWhileNotEnrolledAndRefusesTheLinkAfterwards() {
        Member first = world.enrolment.start(Scenario.FOUNDER, "Alex");
        Member again = world.enrolment.start(Scenario.FOUNDER, "Alex");
        assertThat(again.id()).isEqualTo(first.id());
        assertThat(world.enrolment.preview(Scenario.FOUNDER).firstName()).isEqualTo("Alex");

        world.store.addPasskey("Alex", "key-1");
        world.enrolment.complete(first.id(), null, "key-1");

        assertThatThrownBy(() -> world.enrolment.preview(Scenario.FOUNDER))
                .isInstanceOf(EnrolmentLinkUnusableException.class);
        assertThatThrownBy(() -> world.enrolment.start(Scenario.FOUNDER, "Sam"))
                .isInstanceOf(EnrolmentLinkUnusableException.class);
    }

    @Test
    void numbersAUsernameThatIsAlreadyTaken() {
        Completion alex = world.founderWithHousehold("Alex");

        Member second = world.enrolment.start(world.invite(alex).token().value(), "  Alex ");
        Member third = world.enrolment.start(world.invite(alex).token().value(), "Alex");

        assertThat(second.username()).isEqualTo("Alex 2");
        assertThat(third.username()).isEqualTo("Alex 3");
        assertThat(third.firstName()).isEqualTo("Alex");
    }

    @Test
    void collapsesInnerSpacesOfTheFirstName() {
        assertThat(world.enrolment.start(Scenario.FOUNDER, " Alex   Sam ").username())
                .isEqualTo("Alex Sam");
    }

    @Test
    void resumesUnderTheNewFirstNameWhileNoPasskeyExists() {
        Member first = world.enrolment.start(Scenario.FOUNDER, "Alex");

        Member renamed = world.enrolment.start(Scenario.FOUNDER, "Sam");

        assertThat(renamed.id()).isEqualTo(first.id());
        assertThat(renamed.username()).isEqualTo("Sam");
        assertThat(world.store.forgotten).containsExactly("Alex");
    }

    @Test
    void keepsTheNameOnceAPasskeyExists() {
        world.enrolment.start(Scenario.FOUNDER, "Alex");
        world.store.addPasskey("Alex", "key-1");

        Member resumed = world.enrolment.start(Scenario.FOUNDER, "Sam");

        assertThat(resumed.firstName()).isEqualTo("Alex");
        assertThat(world.store.forgotten).isEmpty();
        assertThat(world.store.passkeyIds("Alex")).containsExactly("key-1");
    }

    @Test
    void refusesToCompleteWithoutAPasskey() {
        Member member = world.enrolment.start(Scenario.FOUNDER, "Alex");

        assertThatThrownBy(() -> world.enrolment.complete(member.id(), null, null))
                .isInstanceOf(PasskeyMissingException.class);
        assertThat(world.store.members.get(member.id()).isEnrolled()).isFalse();
    }

    @Test
    void completesAFounderWithAHashedRecoveryCode() {
        Completion completion = world.founder("Alex");

        assertThat(completion.member().isEnrolled()).isTrue();
        assertThat(completion.member().householdId()).isNull();
        assertThat(completion.member().recoveryCodeHash())
                .isEqualTo(completion.recoveryCode().hash())
                .doesNotContain(completion.recoveryCode().characters());
    }

    @Test
    void acceptsAnInvitationUntilOneSecondBeforeItExpires() {
        IssuedInvitation invitation = world.invite(world.founderWithHousehold("Alex"));
        world.store.clock.advance(Duration.ofDays(7).minusSeconds(1));

        assertThat(world.enrolment.preview(invitation.token().value()).kind()).isEqualTo(EnrolmentKind.INVITATION);
        assertThat(world.enrolment.start(invitation.token().value(), "Sam").firstName())
                .isEqualTo("Sam");
    }

    @Test
    void refusesAnInvitationOneSecondAfterItExpired() {
        IssuedInvitation invitation = world.invite(world.founderWithHousehold("Alex"));
        world.store.clock.advance(Duration.ofDays(7).plusSeconds(1));

        assertThatThrownBy(() -> world.enrolment.preview(invitation.token().value()))
                .isInstanceOf(EnrolmentLinkUnusableException.class);
        assertThatThrownBy(() -> world.enrolment.start(invitation.token().value(), "Sam"))
                .isInstanceOf(EnrolmentLinkUnusableException.class);
    }

    @Test
    void letsAnEnrolmentAcceptedInTimeCompleteAfterTheExpiry() {
        IssuedInvitation invitation = world.invite(world.founderWithHousehold("Alex"));
        Member sam = world.enrolment.start(invitation.token().value(), "Sam");
        world.store.addPasskey("Sam", "key-sam");
        world.store.clock.advance(Duration.ofDays(8));

        assertThat(world.enrolment.complete(sam.id(), null, "key-sam").member().householdId())
                .isNotNull();
    }

    @Test
    void namesTheInviterAndTheHouseholdInThePreview() {
        IssuedInvitation invitation = world.invite(world.founderWithHousehold("Alex"));

        var preview = world.enrolment.preview(invitation.token().value());

        assertThat(preview.inviterFirstName()).isEqualTo("Alex");
        assertThat(preview.householdName()).isEqualTo("Maison");
        assertThat(preview.firstName()).isNull();
    }

    @Test
    void usesAnInvitationOnce() {
        IssuedInvitation invitation = world.invite(world.founderWithHousehold("Alex"));
        Member sam = world.enrolment.start(invitation.token().value(), "Sam");
        world.store.addPasskey("Sam", "key-sam");
        world.enrolment.complete(sam.id(), null, "key-sam");

        assertThatThrownBy(() -> world.enrolment.preview(invitation.token().value()))
                .isInstanceOf(EnrolmentLinkUnusableException.class);
        assertThatThrownBy(() -> world.enrolment.start(invitation.token().value(), "Robin"))
                .isInstanceOf(EnrolmentLinkUnusableException.class);
        assertThatThrownBy(() -> world.enrolment.complete(sam.id(), null, "key-sam"))
                .isInstanceOf(EnrolmentLinkUnusableException.class);
    }

    @Test
    void leavesNoPasskeyOfSomeoneElseWhoOpenedTheSameLink() {
        IssuedInvitation invitation = world.invite(world.founderWithHousehold("Alex"));
        Member sam = world.enrolment.start(invitation.token().value(), "Sam");
        world.store.addPasskey("Sam", "key-other");
        world.store.addPasskey("Sam", "key-mine");

        world.enrolment.complete(sam.id(), null, "key-mine");

        assertThat(world.store.passkeyIds("Sam")).containsExactly("key-mine");
    }

    @Test
    void refusesToCompleteFromASessionWithoutAPasskeyOfItsOwn() {
        Member member = world.enrolment.start(Scenario.FOUNDER, "Alex");
        world.store.addPasskey("Alex", "key-1");

        assertThatThrownBy(() -> world.enrolment.complete(member.id(), null, null))
                .isInstanceOf(PasskeyMissingException.class);
        assertThatThrownBy(() -> world.enrolment.complete(member.id(), null, "key-elsewhere"))
                .isInstanceOf(PasskeyMissingException.class);
        assertThat(world.store.passkeyIds("Alex")).containsExactly("key-1");
    }
}
