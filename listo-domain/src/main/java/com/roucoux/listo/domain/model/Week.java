package com.roucoux.listo.domain.model;

import com.roucoux.listo.domain.exception.business.InvalidRequestException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

public record Week(LocalDate monday) {

    private static final int FIRST_YEAR = 2000;
    private static final int LAST_YEAR = 2999;

    public static Week of(LocalDate day) {
        if (day.getYear() < FIRST_YEAR || day.getYear() > LAST_YEAR) {
            throw new InvalidRequestException();
        }
        return new Week(day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)));
    }

    public static Week startingOn(LocalDate monday) {
        if (monday.getDayOfWeek() != DayOfWeek.MONDAY) {
            throw new InvalidRequestException();
        }
        return of(monday);
    }

    public LocalDate sunday() {
        return monday.plusDays(6);
    }
}
