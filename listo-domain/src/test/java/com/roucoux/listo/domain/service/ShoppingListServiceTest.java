package com.roucoux.listo.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.roucoux.listo.domain.exception.business.ArticleExistsException;
import com.roucoux.listo.domain.exception.business.ArticleNotFoundException;
import com.roucoux.listo.domain.exception.business.HouseholdMissingException;
import com.roucoux.listo.domain.exception.business.ItemNotFoundException;
import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.IssuedInvitation;
import com.roucoux.listo.domain.model.ItemChange;
import com.roucoux.listo.domain.model.ListContent;
import com.roucoux.listo.domain.model.ListLine;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.NewArticle;
import com.roucoux.listo.domain.model.Unit;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ShoppingListServiceTest {

    private final Scenario world = new Scenario();
    private final UUID alex = world.founderWithHousehold("Alex").member().id();

    private static final NewArticle SODA = new NewArticle("soda", Aisle.DRINKS, Unit.PACK);

    private Article milk() {
        return world.catalogue.articles(alex).stream()
                .filter(article -> article.name().equals("Lait"))
                .findFirst()
                .orElseThrow();
    }

    private ItemChange addMilk(UUID member, int quantity) {
        return world.lists.add(member, null, UUID.randomUUID(), milk().id(), quantity);
    }

    private UUID addSoda() {
        return world.lists
                .add(alex, null, UUID.randomUUID(), SODA, 1)
                .line()
                .item()
                .id();
    }

    private ListContent list() {
        return world.lists.list(alex, null);
    }

    private UUID sam() {
        IssuedInvitation invitation = world.household.invite(alex);
        Member sam = world.enrolment.start(invitation.token().value(), "Sam");
        world.store.addPasskey("Sam", "key-sam");
        world.enrolment.complete(sam.id(), null, "key-sam");
        return sam.id();
    }

    private Instant now() {
        return world.store.clock.instant();
    }

    private void later() {
        world.store.clock.advance(Duration.ofMinutes(1));
    }

    @Test
    void opensAnEmptyFirstListWithTheHousehold() {
        ListContent content = list();

        assertThat(content.first()).isTrue();
        assertThat(content.list().revision()).isZero();
        assertThat(content.list().startedAt()).isNull();
        assertThat(content.lines()).isEmpty();
        assertThat(world.catalogue.articles(alex)).extracting(Article::name).containsExactly("Lait");
    }

    @Test
    void addsANewLineAndRemembersTheArticle() {
        ItemChange change = addMilk(alex, 150);

        assertThat(change.list().revision()).isEqualTo(1);
        assertThat(change.line().item().quantity()).isEqualTo(150);
        assertThat(change.line().addedBy().firstName()).isEqualTo("Alex");
        assertThat(change.line().takenBy()).isNull();
        assertThat(milk().usualQuantity()).isEqualTo(150);
        assertThat(milk().uses()).isEqualTo(2);
    }

    @Test
    void addsTheQuantitiesUpWhileStillToTakeAndKeepsTheAuthor() {
        addMilk(alex, 150);
        UUID sam = sam();

        ItemChange change = addMilk(sam, 50);

        assertThat(change.list().revision()).isEqualTo(2);
        assertThat(change.line().item().quantity()).isEqualTo(200);
        assertThat(change.line().addedBy().id()).isEqualTo(alex);
        assertThat(list().lines()).hasSize(1);
        assertThat(milk().usualQuantity()).isEqualTo(50);
    }

    @Test
    void capsTheTotal() {
        addMilk(alex, 99_000);

        assertThat(addMilk(alex, 99_000).line().item().quantity()).isEqualTo(99_999);
        assertThat(addMilk(alex, 1).list().revision()).isEqualTo(2);
    }

    @Test
    void bringsATakenItemBackWithTheNewQuantityOnlyForTheOneWhoAsks() {
        UUID item = addMilk(alex, 150).line().item().id();
        world.lists.take(alex, item, true);
        UUID sam = sam();
        later();

        ItemChange change = addMilk(sam, 50);

        assertThat(change.line().item().id()).isEqualTo(item);
        assertThat(change.line().item().quantity()).isEqualTo(50);
        assertThat(change.line().item().isTaken()).isFalse();
        assertThat(change.line().item().addedAt()).isEqualTo(now());
        assertThat(change.line().addedBy().id()).isEqualTo(sam);
        assertThat(change.list().startedAt()).isNull();
    }

    @Test
    void appliesAMutationOnce() {
        UUID mutation = UUID.randomUUID();
        world.lists.add(alex, null, mutation, SODA, 2);

        ItemChange again = world.lists.add(alex, null, mutation, SODA, 2);

        assertThat(again.list().revision()).isEqualTo(1);
        assertThat(again.line().item().quantity()).isEqualTo(2);
        assertThat(again.line().article().uses()).isEqualTo(1);
    }

    @Test
    void answersARepeatedMutationWithoutItemOnceItIsRemoved() {
        UUID mutation = UUID.randomUUID();
        UUID item = world.lists.add(alex, null, mutation, SODA, 2).line().item().id();
        world.lists.remove(alex, item);

        ItemChange again = world.lists.add(alex, null, mutation, SODA, 2);

        assertThat(again.line()).isNull();
        assertThat(again.list().revision()).isEqualTo(2);
        assertThat(list().lines()).isEmpty();
    }

    @Test
    void createsAnArticleOnceAndGivesAPackItsWord() {
        ItemChange change = world.lists.add(alex, null, UUID.randomUUID(), SODA, 2);

        assertThat(change.line().article().name()).isEqualTo("Soda");
        assertThat(change.line().article().packWord()).isEqualTo("paquet");
        assertThat(change.line().article().uses()).isEqualTo(1);
        assertThatThrownBy(() -> world.lists.add(
                        alex, null, UUID.randomUUID(), new NewArticle(" LAÏT ", Aisle.FRESH, Unit.PIECE), 1))
                .isInstanceOf(ArticleExistsException.class);
    }

    @Test
    void alwaysProposesOneOfWhatIsCounted() {
        NewArticle leek = new NewArticle("Poireaux", Aisle.FRUITS_VEGETABLES, Unit.PIECE);

        assertThat(world.lists.add(alex, null, UUID.randomUUID(), leek, 3).line())
                .satisfies(line -> assertThat(line.item().quantity()).isEqualTo(3))
                .satisfies(line -> assertThat(line.article().usualQuantity()).isEqualTo(1));
        assertThat(world.lists
                        .add(alex, null, UUID.randomUUID(), SODA, 2)
                        .line()
                        .article()
                        .usualQuantity())
                .isEqualTo(1);
    }

    @Test
    void givesNoPackWordToAnythingElse() {
        NewArticle leek = new NewArticle("Poireaux", Aisle.FRUITS_VEGETABLES, Unit.PIECE);

        assertThat(world.lists
                        .add(alex, null, UUID.randomUUID(), leek, 3)
                        .line()
                        .article()
                        .packWord())
                .isNull();
    }

    @Test
    void refusesAnUnknownArticle() {
        assertThatThrownBy(() -> world.lists.add(alex, null, UUID.randomUUID(), UUID.randomUUID(), 1))
                .isInstanceOf(ArticleNotFoundException.class);
    }

    @Test
    void setsAQuantityAndKeepsTheRevisionWhenNothingChanges() {
        UUID item = addMilk(alex, 150).line().item().id();

        assertThat(world.lists.change(alex, item, 20).line().item().quantity()).isEqualTo(20);
        assertThat(world.lists.change(alex, item, 20).list().revision()).isEqualTo(2);
        assertThat(milk().usualQuantity()).isEqualTo(150);
    }

    @Test
    void startsWithTheFirstItemTakenAndStopsWithTheLastOnePutBack() {
        UUID milk = addMilk(alex, 1).line().item().id();
        UUID soda = addSoda();
        Instant first = now();
        assertThat(world.lists.take(alex, milk, true).list().startedAt()).isEqualTo(first);
        later();

        ItemChange second = world.lists.take(alex, soda, true);
        assertThat(second.list().startedAt()).isEqualTo(first);
        assertThat(second.line().takenBy().firstName()).isEqualTo("Alex");
        assertThat(world.lists.take(alex, milk, false).list().startedAt()).isEqualTo(first);

        ItemChange none = world.lists.take(alex, soda, false);
        assertThat(none.list().startedAt()).isNull();
        assertThat(none.line().takenBy()).isNull();
    }

    @Test
    void keepsTheFirstTakerAndTheRevisionWhenTakenAgain() {
        UUID item = addMilk(alex, 1).line().item().id();
        world.lists.take(alex, item, true);
        UUID sam = sam();

        ItemChange again = world.lists.take(sam, item, true);

        assertThat(again.list().revision()).isEqualTo(2);
        assertThat(again.line().takenBy().id()).isEqualTo(alex);
        world.lists.take(sam, item, false);
        assertThat(world.lists.take(sam, item, false).list().revision()).isEqualTo(3);
    }

    @Test
    void clearsTheStartWhenARemovalLeavesNothingTaken() {
        UUID milk = addMilk(alex, 1).line().item().id();
        addSoda();
        world.lists.take(alex, milk, true);

        ItemChange change = world.lists.remove(alex, milk);

        assertThat(change.line()).isNull();
        assertThat(change.list().startedAt()).isNull();
        assertThat(world.lists.remove(alex, milk).list().revision())
                .isEqualTo(change.list().revision());
    }

    @Test
    void refusesAnItemThatIsNotOnTheActiveList() {
        assertThatThrownBy(() -> world.lists.change(alex, UUID.randomUUID(), 1))
                .isInstanceOf(ItemNotFoundException.class);
        assertThatThrownBy(() -> world.lists.take(alex, UUID.randomUUID(), true))
                .isInstanceOf(ItemNotFoundException.class);
    }

    @Test
    void finishesAndCarriesTheRestOverIncludingWhatWasAddedMeanwhile() {
        UUID taken = addMilk(alex, 1).line().item().id();
        UUID forgotten = addSoda();
        world.lists.take(alex, taken, true);
        UUID before = list().list().id();
        later();
        UUID meanwhile = world.lists
                .add(alex, null, UUID.randomUUID(), new NewArticle("Pain", Aisle.BAKERY, Unit.PIECE), 2)
                .line()
                .item()
                .id();
        Instant addedAt = now();
        later();

        ListContent next = world.lists.finish(alex, before, Set.of(forgotten, taken, UUID.randomUUID()));

        assertThat(next.list().id()).isNotEqualTo(before);
        assertThat(next.list().revision()).isZero();
        assertThat(next.list().startedAt()).isNull();
        assertThat(next.first()).isFalse();
        assertThat(next.lines()).singleElement().satisfies(line -> {
            assertThat(line.item().id()).isEqualTo(meanwhile);
            assertThat(line.item().quantity()).isEqualTo(2);
            assertThat(line.item().addedAt()).isEqualTo(addedAt);
            assertThat(line.addedBy().id()).isEqualTo(alex);
        });
        assertThat(world.store.findItems(before))
                .extracting(item -> item.id())
                .containsExactlyInAnyOrder(taken, forgotten);
        assertThat(world.store.lists.get(before).finishedAt()).isEqualTo(now());
        assertThatThrownBy(() -> world.lists.take(alex, taken, false)).isInstanceOf(ItemNotFoundException.class);
    }

    @Test
    void doesNothingWhenTheListIsAlreadyFinished() {
        UUID before = list().list().id();
        ListContent next = world.lists.finish(alex, before, Set.of());
        addMilk(alex, 1);

        ListContent again = world.lists.finish(alex, before, Set.of());

        assertThat(again.list().id()).isEqualTo(next.list().id());
        assertThat(again.lines()).extracting(ListLine::article).hasSize(1);
        assertThat(world.store.lists).hasSize(2);
    }

    @Test
    void forgetsMutationsOlderThanThirtyDaysWhenAListIsFinished() {
        UUID old = UUID.randomUUID();
        world.lists.add(alex, null, old, SODA, 1);
        world.store.clock.advance(Duration.ofDays(29));
        UUID recent = UUID.randomUUID();
        world.lists.add(alex, null, recent, milk().id(), 1);
        world.store.clock.advance(Duration.ofDays(2));

        world.lists.finish(alex, list().list().id(), Set.of());

        assertThat(world.store.mutations.keySet()).extracting(key -> key.get(1)).containsExactly(recent);
    }

    @Test
    void refusesAMemberWithoutHousehold() {
        Scenario empty = new Scenario();
        UUID lonely = empty.founder("Alex").member().id();

        assertThatThrownBy(() -> empty.lists.list(lonely, null)).isInstanceOf(HouseholdMissingException.class);
        assertThatThrownBy(() -> empty.catalogue.articles(lonely)).isInstanceOf(HouseholdMissingException.class);
    }

    @Test
    void ordersTheAislesAndTellsTheListAboutIt() {
        assertThat(world.stores
                        .order(alex, null, List.of(Aisle.DRINKS, Aisle.FRESH))
                        .aisles())
                .containsExactly(Aisle.DRINKS, Aisle.FRESH);
        assertThat(list().list().revision()).isEqualTo(1);

        world.stores.order(alex, null, List.of(Aisle.DRINKS, Aisle.FRESH));

        assertThat(list().list().revision()).isEqualTo(1);
    }
}
