package com.roucoux.listo.adapter.persistence.repository;

import com.roucoux.listo.adapter.persistence.entity.MealEntity;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MealJpaRepository extends JpaRepository<MealEntity, UUID> {

    List<MealEntity> findByHouseholdIdAndRemovedAtIsNullAndDayBetween(UUID householdId, LocalDate from, LocalDate to);

    Optional<MealEntity> findByIdAndHouseholdIdAndRemovedAtIsNull(UUID id, UUID householdId);

    boolean existsByHouseholdIdAndMutationId(UUID householdId, UUID mutationId);

    boolean existsByHouseholdIdAndRecipeIdAndRemovedAtIsNull(UUID householdId, UUID recipeId);

    @Query("""
            select distinct m.day from MealEntity m
            where m.householdId = :householdId and m.removedAt is null and m.day < :before
            order by m.day desc
            """)
    List<LocalDate> findDaysBefore(
            @Param("householdId") UUID householdId, @Param("before") LocalDate before, Limit limit);

    List<MealEntity> findByHouseholdId(UUID householdId);
}
