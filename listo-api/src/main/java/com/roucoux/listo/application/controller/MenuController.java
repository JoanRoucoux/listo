package com.roucoux.listo.application.controller;

import com.roucoux.listo.application.mapper.MenuRestMapper;
import com.roucoux.listo.domain.port.in.FindMemberUseCase;
import com.roucoux.listo.generated.api.MenuApi;
import com.roucoux.listo.generated.model.MealDraft;
import com.roucoux.listo.generated.model.MealLength;
import com.roucoux.listo.generated.model.Menu;
import com.roucoux.listo.generated.model.PastWeek;
import com.roucoux.listo.generated.model.WeekCopy;
import com.roucoux.listo.infrastructure.transaction.MenuTransaction;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
class MenuController implements MenuApi {

    private final FindMemberUseCase members;
    private final MenuTransaction menus;
    private final MenuRestMapper mapper;

    MenuController(FindMemberUseCase members, MenuTransaction menus, MenuRestMapper mapper) {
        this.members = members;
        this.menus = menus;
        this.mapper = mapper;
    }

    @Override
    public ResponseEntity<Menu> getMenu(LocalDate week) {
        return ResponseEntity.ok(mapper.toMenu(menus.menu(memberId(), week)));
    }

    @Override
    public ResponseEntity<Menu> planMeal(MealDraft draft) {
        return ResponseEntity.ok(mapper.toMenu(menus.plan(memberId(), mapper.toPlan(draft))));
    }

    @Override
    public ResponseEntity<Menu> changeMeal(UUID mealId, MealLength length) {
        return ResponseEntity.ok(mapper.toMenu(menus.changeMeal(memberId(), mealId, length.getMeals())));
    }

    @Override
    public ResponseEntity<Void> removeMeal(UUID mealId) {
        menus.removeMeal(memberId(), mealId);
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<List<PastWeek>> listPastWeeks() {
        return ResponseEntity.ok(mapper.toPastWeeks(menus.pastWeeks(memberId())));
    }

    @Override
    public ResponseEntity<Menu> copyWeek(WeekCopy copy) {
        return ResponseEntity.ok(mapper.toMenu(menus.copyWeek(memberId(), copy.getFrom(), copy.getTo())));
    }

    private UUID memberId() {
        return CurrentMember.of(members).id();
    }
}
