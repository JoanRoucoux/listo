package com.roucoux.listo.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import com.jayway.jsonpath.JsonPath;
import com.roucoux.listo.domain.port.out.MealRepositoryPort;
import com.roucoux.listo.domain.port.out.RecipeRepositoryPort;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

class MenuIT extends ApplicationSupport {

    private static final LocalDate MONDAY =
            LocalDate.now(ZoneId.of("Europe/Paris")).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));

    @LocalServerPort
    int port;

    @MockitoSpyBean
    MealRepositoryPort meals;

    @MockitoSpyBean
    RecipeRepositoryPort recipes;

    private final List<EventStream> streams = new ArrayList<>();

    @AfterEach
    void hangUp() {
        streams.forEach(EventStream::close);
    }

    private String recipe(Person person, String name) throws Exception {
        var created = person.browser()
                .post_(
                        "/recipes",
                        ("{\"name\":\"%s\",\"servings\":4,\"labels\":[],\"ingredients\":[{\"articleId\":\"%s\","
                                        + "\"measure\":\"piece\"}],\"steps\":[]}")
                                .formatted(name, articleId(person, "Lait")));
        assertThat(created.getStatus()).isEqualTo(201);
        return Browser.read(created, "$.id");
    }

    private static String draft(UUID mutation, String recipe, LocalDate day, String slot, int count) {
        return "{\"mutationId\":\"%s\",\"recipeId\":\"%s\",\"day\":\"%s\",\"slot\":\"%s\",\"meals\":%d}"
                .formatted(mutation, recipe, day, slot, count);
    }

    private MockHttpServletResponse plan(Person person, String recipe, LocalDate day, String slot, int count)
            throws Exception {
        return person.browser().post_("/menu/meals", draft(UUID.randomUUID(), recipe, day, slot, count));
    }

    private String planned(Person person, String recipe, LocalDate day, String slot) throws Exception {
        var menu = plan(person, recipe, day, slot, 1);
        assertThat(menu.getStatus()).isEqualTo(200);
        List<String> ids = Browser.read(menu, "$.meals[?(@.day == '" + day + "' && @.slot == '" + slot + "')].id");
        return ids.getFirst();
    }

    private static MockHttpServletResponse copy(Person person, LocalDate from, LocalDate to) throws Exception {
        return person.browser().post_("/menu/copies", "{\"from\":\"" + from + "\",\"to\":\"" + to + "\"}");
    }

    private static MockHttpServletResponse cook(Person person, String recipe, String meal) throws Exception {
        String named = meal == null ? "" : ",\"mealId\":\"" + meal + "\"";
        return person.browser()
                .post_(
                        "/recipes/" + recipe + "/cookings",
                        "{\"mutationId\":\"" + UUID.randomUUID() + "\"" + named + "}");
    }

    private static MockHttpServletResponse menu(Person person, LocalDate week) throws Exception {
        return person.browser().get_("/menu?week=" + week);
    }

    private static List<String> slots(MockHttpServletResponse menu) throws Exception {
        List<String> days = Browser.read(menu, "$.meals[*].day");
        List<String> slots = Browser.read(menu, "$.meals[*].slot");
        List<String> found = new ArrayList<>();
        for (int index = 0; index < days.size(); index++) {
            found.add(days.get(index) + " " + slots.get(index));
        }
        return found;
    }

    private static List<String> statuses(List<MockHttpServletResponse> answers) {
        return answers.stream()
                .map(answer -> String.valueOf(answer.getStatus()))
                .sorted()
                .toList();
    }

    @Test
    void plansStretchesCooksCopiesAndRemovesAndTellsTheHousehold() throws Exception {
        Person alex = founderWithHousehold("Alex");
        Person sam = enrol(invitationOf(alex), "Sam");
        String soup = recipe(alex, "Soupe");
        String rice = recipe(alex, "Riz");
        EventStream events = EventStream.open(port, sam.browser());
        streams.add(events);

        String meal = planned(alex, soup, MONDAY, "noon");

        String message = events.next().data();
        assertThat(JsonPath.<String>read(message, "$.type")).isEqualTo("menu-changed");
        assertThat(JsonPath.<String>read(message, "$.author.firstName")).isEqualTo("Alex");
        assertThat(message).doesNotContain("storeId", "listId", "revision");
        var stretched = sam.browser().patch_("/menu/meals/" + meal, "{\"meals\":3}");
        assertThat(Browser.<List<Integer>>read(stretched, "$.meals[*].meals")).containsExactly(3);
        events.next();
        var taken = plan(sam, rice, MONDAY, "evening", 1);
        assertThat(taken.getStatus()).isEqualTo(422);
        assertThat(Browser.<String>read(taken, "$.code")).isEqualTo("slot-taken");

        assertThat(cook(sam, soup, null).getStatus()).isEqualTo(200);
        assertThat(JsonPath.<String>read(events.next().data(), "$.type")).isEqualTo("recipes-changed");
        assertThat(JsonPath.<String>read(events.next().data(), "$.type")).isEqualTo("menu-changed");
        var cooked = menu(alex, MONDAY);
        assertThat(Browser.<List<String>>read(cooked, "$.meals[*].cookedAt")).hasSize(1);
        assertThat(count("select count(*) from cooking where meal_id = '" + meal + "'"))
                .isEqualTo(1);

        var copied = copy(alex, MONDAY, MONDAY.plusWeeks(1));
        assertThat(slots(copied)).containsExactly(MONDAY.plusWeeks(1) + " evening");
        assertThat(Browser.<List<String>>read(copied, "$.meals[*].cookedAt")).isEmpty();

        String last = planned(alex, rice, MONDAY.minusWeeks(1), "evening");
        assertThat(cook(alex, rice, last).getStatus()).isEqualTo(200);
        assertThat(Browser.<List<String>>read(menu(alex, MONDAY.minusWeeks(1)), "$.meals[*].cookedAt"))
                .hasSize(1);
        var weeks = sam.browser().get_("/menu/weeks");
        assertThat(Browser.<List<String>>read(weeks, "$[*].week"))
                .containsExactly(MONDAY.minusWeeks(1).toString());
        assertThat(Browser.<List<List<String>>>read(weeks, "$[*].recipes")).containsExactly(List.of("Riz"));

        assertThat(alex.browser().delete_("/recipes/" + soup).getStatus()).isEqualTo(204);
        assertThat(Browser.<List<String>>read(menu(alex, MONDAY), "$.meals[*].name"))
                .containsExactly("Soupe");
        var gone = plan(alex, soup, MONDAY.plusDays(3), "noon", 1);
        assertThat(gone.getStatus()).isEqualTo(404);
        assertThat(Browser.<String>read(gone, "$.code")).isEqualTo("recipe-not-found");

        assertThat(sam.browser().delete_("/menu/meals/" + meal).getStatus()).isEqualTo(204);
        assertThat(sam.browser().delete_("/menu/meals/" + meal).getStatus()).isEqualTo(204);
        assertThat(slots(menu(alex, MONDAY))).isEmpty();
        assertThat(sam.browser().patch_("/menu/meals/" + meal, "{\"meals\":1}").getStatus())
                .isEqualTo(404);
        assertThat(menu(alex, MONDAY.plusDays(1)).getStatus()).isEqualTo(400);
        assertThat(plan(alex, rice, LocalDate.of(9999, 1, 1), "noon", 1).getStatus())
                .isEqualTo(400);
    }

    @Test
    void marksAMealWhenTheOlderWebAppSaysNothingOfIt() throws Exception {
        Person alex = founderWithHousehold("Alex");
        String soup = recipe(alex, "Soupe");
        planned(alex, soup, MONDAY, "noon");

        var answer = alex.browser()
                .post_("/recipes/" + soup + "/cookings", "{\"mutationId\":\"" + UUID.randomUUID() + "\"}");

        assertThat(answer.getStatus()).isEqualTo(200);
        assertThat(count("select count(*) from meal where cooked_at is not null"))
                .isEqualTo(1);
    }

    @Test
    void datesTheMealsItStores() throws Exception {
        Person alex = founderWithHousehold("Alex");
        planned(alex, recipe(alex, "Soupe"), MONDAY, "noon");
        copy(alex, MONDAY, MONDAY.plusWeeks(1));

        assertThat(count("select count(*) from meal where planned_at > now() - interval '1 minute'"))
                .isEqualTo(2);
    }

    @Test
    void refusesAnEmptyIdentifierInABody() throws Exception {
        Person alex = founderWithHousehold("Alex");
        String soup = recipe(alex, "Soupe");
        planned(alex, soup, MONDAY, "noon");
        String milk = articleId(alex, "Lait");

        for (String blank : List.of("", " ")) {
            assertThat(cook(alex, soup, blank).getStatus()).isEqualTo(400);
            assertThat(alex.browser()
                            .post_(
                                    "/list/additions",
                                    ("{\"mutationId\":\"%s\",\"recipes\":[],\"lines\":[{\"articleId\":\"%s\","
                                                    + "\"quantity\":1,\"recipeId\":\"%s\"}],\"skipped\":0}")
                                            .formatted(UUID.randomUUID(), milk, blank))
                            .getStatus())
                    .isEqualTo(400);
            assertThat(alex.browser()
                            .post_("/stores", "{\"name\":\"Halles\",\"copyFrom\":\"" + blank + "\"}")
                            .getStatus())
                    .isEqualTo(400);
        }
        assertThat(count("select count(*) from cooking")).isZero();
        assertThat(count("select count(*) from list_item")).isZero();
        assertThat(count("select count(*) from store")).isEqualTo(1);
    }

    @Test
    void neverPutsTwoMealsOnASlotPlannedAtOnce() throws Exception {
        Person alex = founderWithHousehold("Alex");
        Person sam = enrol(invitationOf(alex), "Sam");
        String soup = recipe(alex, "Soupe");
        doAnswer(Race.meeting()).when(meals).findMeals(any(), any(), any());

        var answers = Race.between(() -> plan(alex, soup, MONDAY, "noon", 1), () -> plan(sam, soup, MONDAY, "noon", 1));

        assertThat(statuses(answers)).containsExactly("200", "422");
        assertThat(count("select count(*) from meal")).isEqualTo(1);
    }

    @Test
    void plansOnceAMutationSentTwiceAtOnce() throws Exception {
        Person alex = founderWithHousehold("Alex");
        Person sam = enrol(invitationOf(alex), "Sam");
        String body = draft(UUID.randomUUID(), recipe(alex, "Soupe"), MONDAY, "noon", 1);
        doAnswer(Race.meeting()).when(meals).hasPlanned(any(), any());

        var answers = Race.between(
                () -> alex.browser().post_("/menu/meals", body),
                () -> sam.browser().post_("/menu/meals", body));

        assertThat(statuses(answers)).containsExactly("200", "200");
        assertThat(count("select count(*) from meal")).isEqualTo(1);
    }

    @Test
    void neverStretchesLeftoversOverAMealPlannedAtOnce() throws Exception {
        Person alex = founderWithHousehold("Alex");
        Person sam = enrol(invitationOf(alex), "Sam");
        String soup = recipe(alex, "Soupe");
        String meal = planned(alex, soup, MONDAY, "noon");
        doAnswer(Race.meeting()).when(meals).findMeals(any(), any(), any());

        var answers = Race.between(
                () -> alex.browser().patch_("/menu/meals/" + meal, "{\"meals\":2}"),
                () -> plan(sam, soup, MONDAY, "evening", 1));

        assertThat(statuses(answers)).containsExactly("200", "422");
        assertThat(count("select coalesce(sum(meals), 0) from meal where removed_at is null"))
                .isEqualTo(2);
    }

    @Test
    void copiesAWeekOnceWhenAskedTwiceAtOnce() throws Exception {
        Person alex = founderWithHousehold("Alex");
        Person sam = enrol(invitationOf(alex), "Sam");
        planned(alex, recipe(alex, "Soupe"), MONDAY, "noon");
        doAnswer(Race.meeting()).when(recipes).findPlanned(any(), any());

        var answers = Race.between(
                () -> copy(alex, MONDAY, MONDAY.plusWeeks(1)), () -> copy(sam, MONDAY, MONDAY.plusWeeks(1)));

        assertThat(statuses(answers)).containsExactly("200", "200");
        assertThat(slots(menu(alex, MONDAY.plusWeeks(1)))).containsExactly(MONDAY.plusWeeks(1) + " evening");
    }

    @Test
    void neverCopiesOverAMealPlannedMeanwhile() throws Exception {
        Person alex = founderWithHousehold("Alex");
        Person sam = enrol(invitationOf(alex), "Sam");
        String soup = recipe(alex, "Soupe");
        String rice = recipe(alex, "Riz");
        planned(alex, soup, MONDAY, "noon");
        LocalDate next = MONDAY.plusWeeks(1);
        var meanwhile = new AtomicReference<Future<?>>();
        try (ExecutorService thread = Executors.newSingleThreadExecutor()) {
            doAnswer(Race.during(() -> plan(sam, rice, next, "evening", 1), meanwhile, thread))
                    .when(recipes)
                    .findPlanned(any(), any());

            assertThat(copy(alex, MONDAY, next).getStatus()).isEqualTo(200);

            var planned = (MockHttpServletResponse) meanwhile.get().get(30, TimeUnit.SECONDS);
            assertThat(planned.getStatus()).isEqualTo(422);
        }
        assertThat(slots(menu(alex, next))).containsExactly(next + " evening");
    }

    @Test
    void doesNotBringBackAMealRemovedWhileItIsChanged() throws Exception {
        Person alex = founderWithHousehold("Alex");
        Person sam = enrol(invitationOf(alex), "Sam");
        String meal = planned(alex, recipe(alex, "Soupe"), MONDAY, "noon");
        var meanwhile = new AtomicReference<Future<?>>();
        try (ExecutorService thread = Executors.newSingleThreadExecutor()) {
            doAnswer(Race.during(() -> sam.browser().delete_("/menu/meals/" + meal), meanwhile, thread))
                    .when(meals)
                    .findMeals(any(), any(), any());

            assertThat(alex.browser()
                            .patch_("/menu/meals/" + meal, "{\"meals\":2}")
                            .getStatus())
                    .isEqualTo(200);

            meanwhile.get().get(30, TimeUnit.SECONDS);
        }
        assertThat(count("select count(*) from meal where removed_at is null")).isZero();
    }

    @Test
    void marksTwoMealsWhenTwoMembersSayAtOnceThatTheyCooked() throws Exception {
        Person alex = founderWithHousehold("Alex");
        Person sam = enrol(invitationOf(alex), "Sam");
        String soup = recipe(alex, "Soupe");
        planned(alex, soup, MONDAY, "noon");
        planned(alex, soup, MONDAY, "evening");
        doAnswer(Race.meeting()).when(meals).findMeals(any(), any(), any());

        var answers = Race.between(() -> cook(alex, soup, null), () -> cook(sam, soup, null));

        assertThat(statuses(answers)).containsExactly("200", "200");
        assertThat(count("select count(distinct meal_id) from cooking")).isEqualTo(2);
    }

    @Test
    void reachesNothingOfAnotherHousehold() throws Exception {
        Person alex = founderWithHousehold("Alex");
        String soup = recipe(alex, "Soupe");
        String meal = planned(alex, soup, MONDAY.minusWeeks(1), "noon");
        Person sam = enrol(invitationOf(alex), "Sam");
        UUID household = UUID.randomUUID();
        jdbc.sql("insert into household values (?, 'Voisins', now())")
                .param(household)
                .update();
        jdbc.sql("update member set household_id = ? where username = 'Sam'")
                .param(household)
                .update();

        assertThat(slots(menu(sam, MONDAY.minusWeeks(1)))).isEmpty();
        assertThat(Browser.<List<String>>read(sam.browser().get_("/menu/weeks"), "$[*].week"))
                .isEmpty();
        assertThat(slots(copy(sam, MONDAY.minusWeeks(1), MONDAY))).isEmpty();
        assertThat(plan(sam, soup, MONDAY, "noon", 1).getStatus()).isEqualTo(404);
        assertThat(sam.browser().patch_("/menu/meals/" + meal, "{\"meals\":2}").getStatus())
                .isEqualTo(404);
        assertThat(sam.browser().delete_("/menu/meals/" + meal).getStatus()).isEqualTo(204);
        assertThat(cook(sam, soup, meal).getStatus()).isEqualTo(404);
        assertThat(count("select count(*) from meal where removed_at is null and cooked_at is null and meals = 1"))
                .isEqualTo(1);
    }
}
