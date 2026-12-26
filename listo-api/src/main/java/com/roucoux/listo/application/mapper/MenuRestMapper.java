package com.roucoux.listo.application.mapper;

import com.roucoux.listo.domain.model.Meal;
import com.roucoux.listo.domain.model.MealPlan;
import com.roucoux.listo.domain.model.MealShopping;
import com.roucoux.listo.domain.model.MealSlot;
import com.roucoux.listo.domain.model.Menu;
import com.roucoux.listo.domain.model.PastWeek;
import com.roucoux.listo.domain.model.PlannedMeal;
import com.roucoux.listo.domain.model.UnplannedRecipe;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class MenuRestMapper {

    public MealPlan toPlan(com.roucoux.listo.generated.model.MealDraft draft) {
        return new MealPlan(
                draft.getMutationId(),
                draft.getRecipeId(),
                draft.getDay(),
                MealSlot.ofCode(draft.getSlot().getValue()),
                draft.getMeals());
    }

    public com.roucoux.listo.generated.model.Menu toMenu(Menu menu) {
        return new com.roucoux.listo.generated.model.Menu(
                menu.week().monday(),
                menu.meals().stream().map(MenuRestMapper::toMeal).toList(),
                menu.unplanned().stream().map(MenuRestMapper::toUnplanned).toList());
    }

    public List<com.roucoux.listo.generated.model.PastWeek> toPastWeeks(List<PastWeek> weeks) {
        return weeks.stream()
                .map(past -> new com.roucoux.listo.generated.model.PastWeek(
                        past.week().monday(), past.recipes()))
                .toList();
    }

    private static com.roucoux.listo.generated.model.Meal toMeal(PlannedMeal planned) {
        Meal meal = planned.meal();
        var dto = new com.roucoux.listo.generated.model.Meal(
                meal.id(),
                meal.recipeId(),
                planned.recipe().name(),
                planned.recipe().servings(),
                meal.day(),
                com.roucoux.listo.generated.model.MealSlot.fromValue(meal.slot().code()),
                meal.meals());
        if (meal.cookedAt() != null) {
            dto.setCookedAt(meal.cookedAt().atOffset(ZoneOffset.UTC));
        }
        if (planned.shopping() != null) {
            dto.setShopping(shopping(planned.shopping()));
        }
        return dto;
    }

    private static com.roucoux.listo.generated.model.UnplannedRecipe toUnplanned(UnplannedRecipe recipe) {
        return new com.roucoux.listo.generated.model.UnplannedRecipe(
                recipe.recipeId(), recipe.name(), recipe.servings(), shopping(recipe.shopping()));
    }

    private static com.roucoux.listo.generated.model.MealShopping shopping(MealShopping shopping) {
        return com.roucoux.listo.generated.model.MealShopping.fromValue(shopping.code());
    }
}
