--liquibase formatted sql

--changeset listo:008-add-list-history
--rollback ALTER TABLE list_item DROP COLUMN carried;
--rollback ALTER TABLE shopping_list DROP COLUMN complete_recipes;
--rollback ALTER TABLE shopping_list DROP COLUMN carried_again;
--rollback ALTER TABLE shopping_list DROP COLUMN carried;

ALTER TABLE shopping_list ADD COLUMN carried INT;

ALTER TABLE shopping_list ADD COLUMN carried_again INT;

ALTER TABLE shopping_list ADD COLUMN complete_recipes INT;

ALTER TABLE list_item ADD COLUMN carried INT NOT NULL DEFAULT 0;
