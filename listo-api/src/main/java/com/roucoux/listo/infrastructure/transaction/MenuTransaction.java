package com.roucoux.listo.infrastructure.transaction;

import com.roucoux.listo.domain.model.MealPlan;
import com.roucoux.listo.domain.model.Menu;
import com.roucoux.listo.domain.model.PastWeek;
import com.roucoux.listo.domain.port.in.ChangeMealUseCase;
import com.roucoux.listo.domain.port.in.CopyWeekUseCase;
import com.roucoux.listo.domain.port.in.GetMenuUseCase;
import com.roucoux.listo.domain.port.in.ListPastWeeksUseCase;
import com.roucoux.listo.domain.port.in.PlanMealUseCase;
import com.roucoux.listo.domain.port.in.RemoveMealUseCase;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Component
public class MenuTransaction {

    private final GetMenuUseCase reading;
    private final ListPastWeeksUseCase history;
    private final PlanMealUseCase planning;
    private final ChangeMealUseCase changing;
    private final RemoveMealUseCase removing;
    private final CopyWeekUseCase copying;

    MenuTransaction(
            GetMenuUseCase reading,
            ListPastWeeksUseCase history,
            PlanMealUseCase planning,
            ChangeMealUseCase changing,
            RemoveMealUseCase removing,
            CopyWeekUseCase copying) {
        this.reading = reading;
        this.history = history;
        this.planning = planning;
        this.changing = changing;
        this.removing = removing;
        this.copying = copying;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Menu menu(UUID memberId, LocalDate week) {
        return reading.menu(memberId, week);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<PastWeek> pastWeeks(UUID memberId) {
        return history.pastWeeks(memberId);
    }

    @Transactional
    public Menu plan(UUID memberId, MealPlan plan) {
        return planning.plan(memberId, plan);
    }

    @Transactional
    public Menu changeMeal(UUID memberId, UUID mealId, int meals) {
        return changing.changeMeal(memberId, mealId, meals);
    }

    @Transactional
    public void removeMeal(UUID memberId, UUID mealId) {
        removing.removeMeal(memberId, mealId);
    }

    @Transactional
    public Menu copyWeek(UUID memberId, LocalDate from, LocalDate to) {
        return copying.copyWeek(memberId, from, to);
    }
}
