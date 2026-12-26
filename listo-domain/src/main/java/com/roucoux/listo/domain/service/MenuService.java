package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.exception.business.MealNotFoundException;
import com.roucoux.listo.domain.exception.business.RecipeNotFoundException;
import com.roucoux.listo.domain.exception.business.SlotTakenException;
import com.roucoux.listo.domain.model.ArticleName;
import com.roucoux.listo.domain.model.Cookings;
import com.roucoux.listo.domain.model.ListEvent;
import com.roucoux.listo.domain.model.Meal;
import com.roucoux.listo.domain.model.MealPlan;
import com.roucoux.listo.domain.model.MealShopping;
import com.roucoux.listo.domain.model.MealSlot;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.Menu;
import com.roucoux.listo.domain.model.PastWeek;
import com.roucoux.listo.domain.model.PlannedMeal;
import com.roucoux.listo.domain.model.PlannedRecipe;
import com.roucoux.listo.domain.model.UnplannedRecipe;
import com.roucoux.listo.domain.model.Week;
import com.roucoux.listo.domain.port.in.ChangeMealUseCase;
import com.roucoux.listo.domain.port.in.CopyWeekUseCase;
import com.roucoux.listo.domain.port.in.GetMenuUseCase;
import com.roucoux.listo.domain.port.in.ListPastWeeksUseCase;
import com.roucoux.listo.domain.port.in.PlanMealUseCase;
import com.roucoux.listo.domain.port.in.RemoveMealUseCase;
import com.roucoux.listo.domain.port.out.HouseholdRepositoryPort;
import com.roucoux.listo.domain.port.out.ListEventPort;
import com.roucoux.listo.domain.port.out.ListRecipeRepositoryPort;
import com.roucoux.listo.domain.port.out.MealRepositoryPort;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.port.out.RecipeRepositoryPort;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class MenuService
        implements GetMenuUseCase,
                PlanMealUseCase,
                ChangeMealUseCase,
                RemoveMealUseCase,
                ListPastWeeksUseCase,
                CopyWeekUseCase {

    private static final int PAST_WEEKS = 8;
    private static final int DAYS_A_WEEK = 7;
    private static final LocalDate LAST_DAY = LocalDate.of(2999, 12, 31);

    private static final Comparator<Meal> IN_ORDER =
            Comparator.comparing(Meal::day).thenComparing(Meal::slot);

    private final MemberRepositoryPort members;
    private final HouseholdRepositoryPort households;
    private final MealRepositoryPort meals;
    private final RecipeRepositoryPort recipes;
    private final ListRecipeRepositoryPort listRecipes;
    private final ListEventPort events;
    private final Clock clock;
    private final ZoneId zone;

    public MenuService(
            MemberRepositoryPort members,
            HouseholdRepositoryPort households,
            MealRepositoryPort meals,
            RecipeRepositoryPort recipes,
            ListRecipeRepositoryPort listRecipes,
            ListEventPort events,
            Clock clock,
            ZoneId zone) {
        this.members = members;
        this.households = households;
        this.meals = meals;
        this.recipes = recipes;
        this.listRecipes = listRecipes;
        this.events = events;
        this.clock = clock;
        this.zone = zone;
    }

    @Override
    public Menu menu(UUID memberId, LocalDate week) {
        return view(Memberships.householdOf(members, memberId), Week.startingOn(week));
    }

    @Override
    public Menu plan(UUID memberId, MealPlan plan) {
        Member author = locked(memberId);
        UUID householdId = author.householdId();
        Week week = Week.of(plan.day());
        if (!meals.hasPlanned(householdId, plan.mutationId())) {
            if (recipes.findRecipe(householdId, plan.recipeId()).isEmpty()) {
                throw new RecipeNotFoundException();
            }
            Meal meal = new Meal(
                    UUID.randomUUID(),
                    householdId,
                    plan.recipeId(),
                    plan.day(),
                    plan.slot(),
                    plan.meals(),
                    plan.mutationId(),
                    clock.instant(),
                    null,
                    null);
            place(meal, inWeek(householdId, week));
            announce(author);
        }
        return view(householdId, week);
    }

    @Override
    public Menu changeMeal(UUID memberId, UUID mealId, int count) {
        Member author = locked(memberId);
        UUID householdId = author.householdId();
        Meal meal = meals.findMeal(householdId, mealId).orElseThrow(MealNotFoundException::new);
        Week week = Week.of(meal.day());
        if (meal.meals() != count) {
            Instant now = clock.instant();
            place(meal.covering(count, now), inWeek(householdId, week));
            Meal former = meal.formerShape();
            meals.save(former);
            meals.removeMeal(former.id(), now);
            announce(author);
        }
        return view(householdId, week);
    }

    @Override
    public void removeMeal(UUID memberId, UUID mealId) {
        Member author = locked(memberId);
        meals.findMeal(author.householdId(), mealId).ifPresent(meal -> {
            meals.removeMeal(meal.id(), clock.instant());
            announce(author);
        });
    }

    @Override
    public List<PastWeek> pastWeeks(UUID memberId) {
        UUID householdId = Memberships.householdOf(members, memberId);
        Week current = Week.of(today());
        List<Week> weeks = meals.findPlannedDaysBefore(householdId, current.monday(), PAST_WEEKS * DAYS_A_WEEK).stream()
                .map(Week::of)
                .distinct()
                .limit(PAST_WEEKS)
                .toList();
        if (weeks.isEmpty()) {
            return List.of();
        }
        List<Meal> found =
                meals
                        .findMeals(
                                householdId,
                                weeks.getLast().monday(),
                                current.monday().minusDays(1))
                        .stream()
                        .sorted(IN_ORDER)
                        .toList();
        Map<UUID, PlannedRecipe> planned = planned(householdId, found);
        return weeks.stream()
                .map(week -> new PastWeek(
                        week,
                        found.stream()
                                .filter(meal -> Week.of(meal.day()).equals(week))
                                .map(Meal::recipeId)
                                .distinct()
                                .map(recipeId -> planned.get(recipeId).name())
                                .toList()))
                .toList();
    }

    @Override
    public Menu copyWeek(UUID memberId, LocalDate from, LocalDate to) {
        Week source = Week.startingOn(from);
        Week target = Week.startingOn(to);
        Member author = locked(memberId);
        UUID householdId = author.householdId();
        List<Meal> copied = inWeek(householdId, source);
        List<Meal> present = new ArrayList<>(inWeek(householdId, target));
        Set<UUID> there = present.stream().map(Meal::recipeId).collect(Collectors.toSet());
        Map<UUID, PlannedRecipe> planned = planned(householdId, copied);
        Deque<UUID> wanted = copied.stream()
                .map(Meal::recipeId)
                .distinct()
                .filter(recipeId ->
                        !there.contains(recipeId) && !planned.get(recipeId).removed())
                .collect(Collectors.toCollection(ArrayDeque::new));
        boolean changed = false;
        LocalDate today = today();
        for (int day = 0; day < DAYS_A_WEEK && !wanted.isEmpty(); day++) {
            Meal meal = new Meal(
                    UUID.randomUUID(),
                    householdId,
                    wanted.getFirst(),
                    target.monday().plusDays(day),
                    MealSlot.EVENING,
                    1,
                    UUID.randomUUID(),
                    clock.instant(),
                    null,
                    null);
            if (!meal.day().isBefore(today) && meal.fitsBeside(present)) {
                meals.save(meal);
                present.add(meal);
                wanted.removeFirst();
                changed = true;
            }
        }
        if (changed) {
            announce(author);
        }
        return view(householdId, target);
    }

    private void place(Meal meal, List<Meal> week) {
        if (!meal.fitsBeside(week)) {
            throw new SlotTakenException();
        }
        meals.save(meal);
    }

    private List<Meal> inWeek(UUID householdId, Week week) {
        return meals.findMeals(householdId, week.monday(), week.sunday()).stream()
                .sorted(IN_ORDER)
                .toList();
    }

    private Menu view(UUID householdId, Week week) {
        List<Meal> found = inWeek(householdId, week);
        Instant now = clock.instant();
        LocalDate today = today();
        boolean current = week.equals(Week.of(today));
        MealShoppings shoppings = shoppings(householdId, week, found, current);
        Map<UUID, MealShopping> left =
                current ? shoppings.unplanned(today, now.minus(Duration.ofDays(DAYS_A_WEEK))) : Map.of();
        Map<UUID, PlannedRecipe> planned = recipes
                .findPlanned(
                        householdId,
                        Stream.concat(found.stream().map(Meal::recipeId), left.keySet().stream())
                                .distinct()
                                .toList())
                .stream()
                .collect(Collectors.toMap(PlannedRecipe::id, Function.identity()));
        return new Menu(
                week,
                found.stream()
                        .map(meal -> new PlannedMeal(
                                meal,
                                planned.get(meal.recipeId()),
                                shoppings.of(meal).orElse(null)))
                        .toList(),
                left.entrySet().stream()
                        .map(entry -> unplanned(planned.get(entry.getKey()), entry.getValue()))
                        .flatMap(Optional::stream)
                        .sorted(Comparator.<UnplannedRecipe, String>comparing(recipe -> ArticleName.fold(recipe.name()))
                                .thenComparing(UnplannedRecipe::recipeId))
                        .toList());
    }

    private MealShoppings shoppings(UUID householdId, Week week, List<Meal> found, boolean current) {
        Set<UUID> listed = listRecipes.findListedRecipes(householdId);
        Map<UUID, Instant> bought = listRecipes.findBoughtRecipes(
                householdId, week.monday().minusWeeks(1).atStartOfDay(zone).toInstant());
        Stream<UUID> eaten = current
                ? bought.keySet().stream()
                : found.stream().map(Meal::recipeId).filter(bought::containsKey);
        Map<UUID, Cookings> cooked = recipes.countCookings(eaten.distinct().toList()).stream()
                .collect(Collectors.toMap(Cookings::recipeId, Function.identity()));
        LocalDate from = bought.values().stream()
                .map(end -> LocalDate.ofInstant(end, zone))
                .reduce(today(), (one, other) -> one.isBefore(other) ? one : other);
        return new MealShoppings(listed, bought, cooked, meals.findMeals(householdId, from, LAST_DAY), zone);
    }

    private static Optional<UnplannedRecipe> unplanned(PlannedRecipe recipe, MealShopping shopping) {
        return Optional.of(recipe)
                .filter(found -> !found.removed())
                .map(found -> new UnplannedRecipe(found.id(), found.name(), found.servings(), shopping));
    }

    private Map<UUID, PlannedRecipe> planned(UUID householdId, List<Meal> found) {
        return recipes
                .findPlanned(
                        householdId,
                        found.stream().map(Meal::recipeId).distinct().toList())
                .stream()
                .collect(Collectors.toMap(PlannedRecipe::id, Function.identity()));
    }

    private LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), zone);
    }

    private void announce(Member author) {
        events.publish(
                new ListEvent(ListEvent.Type.MENU_CHANGED, author.householdId(), null, author, null, null, null));
    }

    private Member locked(UUID memberId) {
        Member author = Memberships.housedMember(members, memberId);
        households.lock(author.householdId());
        return author;
    }
}
