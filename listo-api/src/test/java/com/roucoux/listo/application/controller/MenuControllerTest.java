package com.roucoux.listo.application.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.roucoux.listo.domain.exception.business.MealNotFoundException;
import com.roucoux.listo.domain.exception.business.SlotTakenException;
import com.roucoux.listo.domain.model.Meal;
import com.roucoux.listo.domain.model.MealPlan;
import com.roucoux.listo.domain.model.MealShopping;
import com.roucoux.listo.domain.model.MealSlot;
import com.roucoux.listo.domain.model.Menu;
import com.roucoux.listo.domain.model.PastWeek;
import com.roucoux.listo.domain.model.PlannedMeal;
import com.roucoux.listo.domain.model.PlannedRecipe;
import com.roucoux.listo.domain.model.UnplannedRecipe;
import com.roucoux.listo.domain.model.Week;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest
@DirtiesContext
class MenuControllerTest extends ControllerSupport {

    private static final UUID MEAL = UUID.fromString("00000000-0000-0000-0000-000000000201");
    private static final UUID RECIPE = UUID.fromString("00000000-0000-0000-0000-000000000202");
    private static final UUID MUTATION = UUID.fromString("00000000-0000-0000-0000-000000000203");
    private static final LocalDate MONDAY = LocalDate.parse("2026-12-28");

    private static final String DRAFT = "{\"mutationId\":\"" + MUTATION + "\",\"recipeId\":\"" + RECIPE
            + "\",\"day\":\"2027-01-03\",\"slot\":\"evening\",\"meals\":1}";

    private ResultActions send(RequestPostProcessor session, String method, String path, String body) throws Exception {
        var request = request(HttpMethod.valueOf(method), path).with(session).with(csrf());
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request);
    }

    private static Menu menu() {
        Meal cooked = new Meal(MEAL, UUID.randomUUID(), RECIPE, MONDAY, MealSlot.NOON, 2, MUTATION, NOW, NOW, null);
        Meal planned = new Meal(
                UUID.randomUUID(),
                UUID.randomUUID(),
                RECIPE,
                MONDAY.plusDays(6),
                MealSlot.EVENING,
                1,
                MUTATION,
                NOW,
                null,
                null);
        PlannedRecipe soup = new PlannedRecipe(RECIPE, "Soupe", 4, true);
        return new Menu(
                new Week(MONDAY),
                List.of(new PlannedMeal(cooked, soup, null), new PlannedMeal(planned, soup, MealShopping.LISTED)),
                List.of(new UnplannedRecipe(RECIPE, "Riz", 2, MealShopping.BOUGHT)));
    }

    @Test
    void showsTheMenuOfAWeek() throws Exception {
        var session = member();
        when(readingMenu.menu(ALEX_ID, MONDAY)).thenReturn(menu());

        send(session, "GET", "/menu?week=2026-12-28", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.week").value("2026-12-28"))
                .andExpect(jsonPath("$.meals[0].id").value(MEAL.toString()))
                .andExpect(jsonPath("$.meals[0].recipeId").value(RECIPE.toString()))
                .andExpect(jsonPath("$.meals[0].name").value("Soupe"))
                .andExpect(jsonPath("$.meals[0].servings").value(4))
                .andExpect(jsonPath("$.meals[0].day").value("2026-12-28"))
                .andExpect(jsonPath("$.meals[0].slot").value("noon"))
                .andExpect(jsonPath("$.meals[0].meals").value(2))
                .andExpect(jsonPath("$.meals[0].cookedAt").value("2026-12-22T10:00:00Z"))
                .andExpect(jsonPath("$.meals[1].day").value("2027-01-03"))
                .andExpect(jsonPath("$.meals[1].slot").value("evening"))
                .andExpect(jsonPath("$.meals[1].cookedAt").doesNotExist())
                .andExpect(jsonPath("$.meals[0].shopping").doesNotExist())
                .andExpect(jsonPath("$.meals[1].shopping").value("listed"))
                .andExpect(jsonPath("$.unplanned[0].recipeId").value(RECIPE.toString()))
                .andExpect(jsonPath("$.unplanned[0].name").value("Riz"))
                .andExpect(jsonPath("$.unplanned[0].servings").value(2))
                .andExpect(jsonPath("$.unplanned[0].shopping").value("bought"));
    }

    @Test
    void plansChangesRemovesAndCopies() throws Exception {
        var session = member();
        MealPlan plan = new MealPlan(MUTATION, RECIPE, MONDAY.plusDays(6), MealSlot.EVENING, 1);
        when(planningMeals.plan(ALEX_ID, plan)).thenReturn(menu());
        when(changingMeals.changeMeal(ALEX_ID, MEAL, 3)).thenReturn(menu());
        when(copyingWeeks.copyWeek(ALEX_ID, MONDAY.minusWeeks(1), MONDAY)).thenReturn(menu());

        send(session, "POST", "/menu/meals", DRAFT)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meals[0].name").value("Soupe"));
        send(session, "PATCH", "/menu/meals/" + MEAL, "{\"meals\":3}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.week").value("2026-12-28"));
        send(session, "DELETE", "/menu/meals/" + MEAL, null).andExpect(status().isNoContent());
        send(session, "POST", "/menu/copies", "{\"from\":\"2026-12-21\",\"to\":\"2026-12-28\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.week").value("2026-12-28"));

        verify(removingMeals).removeMeal(ALEX_ID, MEAL);
    }

    @Test
    void showsThePastWeeks() throws Exception {
        var session = member();
        when(pastWeeks.pastWeeks(ALEX_ID)).thenReturn(List.of(new PastWeek(new Week(MONDAY), List.of("Soupe", "Riz"))));

        send(session, "GET", "/menu/weeks", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].week").value("2026-12-28"))
                .andExpect(jsonPath("$[0].recipes[1]").value("Riz"));
    }

    @Test
    void refusesARequestThatIsNotValid() throws Exception {
        var session = member();

        send(session, "GET", "/menu", null).andExpect(status().isBadRequest());
        send(session, "GET", "/menu?week=monday", null).andExpect(status().isBadRequest());
        send(session, "POST", "/menu/meals", DRAFT.replace("\"meals\":1", "\"meals\":4"))
                .andExpect(status().isBadRequest());
        send(session, "POST", "/menu/meals", DRAFT.replace("evening", "night")).andExpect(status().isBadRequest());
        send(session, "POST", "/menu/meals", DRAFT.replace("2027-01-03", "2027-02-30"))
                .andExpect(status().isBadRequest());
        send(session, "PATCH", "/menu/meals/" + MEAL, "{\"meals\":0}").andExpect(status().isBadRequest());
        send(session, "PATCH", "/menu/meals/%20", "{\"meals\":1}").andExpect(status().is4xxClientError());
        send(session, "POST", "/menu/copies", "{\"from\":\"2026-12-21\"}").andExpect(status().isBadRequest());
        verifyNoInteractions(planningMeals, changingMeals, copyingWeeks, readingMenu);
    }

    @Test
    void namesWhatItRefuses() throws Exception {
        var session = member();
        when(changingMeals.changeMeal(ALEX_ID, MEAL, 2)).thenThrow(new MealNotFoundException());
        when(planningMeals.plan(any(), any())).thenThrow(new SlotTakenException());

        send(session, "PATCH", "/menu/meals/" + MEAL, "{\"meals\":2}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("meal-not-found"));
        send(session, "POST", "/menu/meals", DRAFT)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("slot-taken"));
    }

    @Test
    void isForMembersOnly() throws Exception {
        send(enrolling(), "GET", "/menu?week=2026-12-28", null).andExpect(status().isForbidden());
        verifyNoInteractions(readingMenu);
    }
}
