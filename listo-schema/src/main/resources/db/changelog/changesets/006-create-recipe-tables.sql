--liquibase formatted sql

--changeset listo:006-create-recipe-tables
--rollback DELETE FROM applied_mutation WHERE article_id IS NULL;
--rollback ALTER TABLE applied_mutation ALTER COLUMN article_id SET NOT NULL;
--rollback DROP TABLE cupboard_check;
--rollback DROP TABLE list_item_recipe;
--rollback DROP TABLE list_recipe;
--rollback DROP TABLE cooking;
--rollback DROP TABLE recipe_step;
--rollback DROP TABLE recipe_ingredient;
--rollback DROP TABLE recipe;

CREATE TABLE recipe (
    id           UUID          NOT NULL,
    household_id UUID          NOT NULL,
    name         VARCHAR(80)   NOT NULL,
    servings     INT           NOT NULL,
    minutes      INT,
    labels       VARCHAR(40)   NOT NULL,
    source_url   VARCHAR(2000),
    author       UUID          NOT NULL,
    created_at   TIMESTAMPTZ   NOT NULL,
    removed_at   TIMESTAMPTZ,
    CONSTRAINT recipe_pkey PRIMARY KEY (id),
    CONSTRAINT recipe_household_fkey FOREIGN KEY (household_id) REFERENCES household (id),
    CONSTRAINT recipe_author_fkey FOREIGN KEY (author) REFERENCES member (id)
);

CREATE INDEX recipe_household_idx ON recipe (household_id);

CREATE TABLE recipe_ingredient (
    recipe_id  UUID          NOT NULL,
    position   INT           NOT NULL,
    article_id UUID          NOT NULL,
    measure    VARCHAR(12)   NOT NULL,
    amount     NUMERIC(7, 2),
    CONSTRAINT recipe_ingredient_pkey PRIMARY KEY (recipe_id, position),
    CONSTRAINT recipe_ingredient_recipe_fkey FOREIGN KEY (recipe_id) REFERENCES recipe (id),
    CONSTRAINT recipe_ingredient_article_fkey FOREIGN KEY (article_id) REFERENCES article (id)
);

CREATE TABLE recipe_step (
    recipe_id UUID          NOT NULL,
    position  INT           NOT NULL,
    text      VARCHAR(1000) NOT NULL,
    CONSTRAINT recipe_step_pkey PRIMARY KEY (recipe_id, position),
    CONSTRAINT recipe_step_recipe_fkey FOREIGN KEY (recipe_id) REFERENCES recipe (id)
);

CREATE TABLE cooking (
    id           UUID        NOT NULL,
    household_id UUID        NOT NULL,
    recipe_id    UUID        NOT NULL,
    cooked_by    UUID        NOT NULL,
    cooked_at    TIMESTAMPTZ NOT NULL,
    mutation_id  UUID        NOT NULL,
    CONSTRAINT cooking_pkey PRIMARY KEY (id),
    CONSTRAINT cooking_household_mutation_key UNIQUE (household_id, mutation_id),
    CONSTRAINT cooking_household_fkey FOREIGN KEY (household_id) REFERENCES household (id),
    CONSTRAINT cooking_recipe_fkey FOREIGN KEY (recipe_id) REFERENCES recipe (id),
    CONSTRAINT cooking_cooked_by_fkey FOREIGN KEY (cooked_by) REFERENCES member (id)
);

CREATE INDEX cooking_recipe_idx ON cooking (recipe_id);

CREATE TABLE list_recipe (
    list_id   UUID        NOT NULL,
    recipe_id UUID        NOT NULL,
    servings  INT         NOT NULL,
    added_at  TIMESTAMPTZ NOT NULL,
    CONSTRAINT list_recipe_pkey PRIMARY KEY (list_id, recipe_id),
    CONSTRAINT list_recipe_list_fkey FOREIGN KEY (list_id) REFERENCES shopping_list (id),
    CONSTRAINT list_recipe_recipe_fkey FOREIGN KEY (recipe_id) REFERENCES recipe (id)
);

CREATE INDEX list_recipe_recipe_idx ON list_recipe (recipe_id);

CREATE TABLE list_item_recipe (
    item_id   UUID NOT NULL,
    recipe_id UUID NOT NULL,
    quantity  INT  NOT NULL,
    CONSTRAINT list_item_recipe_pkey PRIMARY KEY (item_id, recipe_id),
    CONSTRAINT list_item_recipe_item_fkey FOREIGN KEY (item_id) REFERENCES list_item (id) ON DELETE CASCADE,
    CONSTRAINT list_item_recipe_recipe_fkey FOREIGN KEY (recipe_id) REFERENCES recipe (id)
);

CREATE TABLE cupboard_check (
    id           UUID        NOT NULL,
    household_id UUID        NOT NULL,
    checked_at   TIMESTAMPTZ NOT NULL,
    skipped      INT         NOT NULL,
    CONSTRAINT cupboard_check_pkey PRIMARY KEY (id),
    CONSTRAINT cupboard_check_household_fkey FOREIGN KEY (household_id) REFERENCES household (id)
);

CREATE INDEX cupboard_check_household_idx ON cupboard_check (household_id);

ALTER TABLE applied_mutation ALTER COLUMN article_id DROP NOT NULL;
