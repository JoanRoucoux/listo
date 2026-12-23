--liquibase formatted sql

--changeset listo:010-add-recipe-mutation
--rollback ALTER TABLE recipe DROP COLUMN mutation_id;

ALTER TABLE recipe ADD COLUMN mutation_id UUID;

ALTER TABLE recipe ADD CONSTRAINT recipe_household_mutation_key UNIQUE (household_id, mutation_id);
