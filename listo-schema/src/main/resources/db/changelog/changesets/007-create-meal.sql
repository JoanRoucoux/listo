--liquibase formatted sql

--changeset listo:007-create-meal
--rollback ALTER TABLE cooking DROP COLUMN meal_id;
--rollback DROP TABLE meal;

CREATE TABLE meal (
    id           UUID        NOT NULL,
    household_id UUID        NOT NULL,
    recipe_id    UUID        NOT NULL,
    day          DATE        NOT NULL,
    slot         VARCHAR(7)  NOT NULL,
    meals        INT         NOT NULL,
    mutation_id  UUID        NOT NULL,
    planned_at   TIMESTAMPTZ NOT NULL,
    cooked_at    TIMESTAMPTZ,
    removed_at   TIMESTAMPTZ,
    CONSTRAINT meal_pkey PRIMARY KEY (id),
    CONSTRAINT meal_household_mutation_key UNIQUE (household_id, mutation_id),
    CONSTRAINT meal_household_fkey FOREIGN KEY (household_id) REFERENCES household (id),
    CONSTRAINT meal_recipe_fkey FOREIGN KEY (recipe_id) REFERENCES recipe (id)
);

CREATE INDEX meal_household_day_idx ON meal (household_id, day);

ALTER TABLE cooking ADD COLUMN meal_id UUID;

ALTER TABLE cooking ADD CONSTRAINT cooking_meal_fkey FOREIGN KEY (meal_id) REFERENCES meal (id);
