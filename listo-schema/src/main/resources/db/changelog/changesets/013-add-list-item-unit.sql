--liquibase formatted sql

--changeset listo:013-add-list-item-unit
--rollback ALTER TABLE list_item DROP COLUMN pack_word;
--rollback ALTER TABLE list_item DROP COLUMN unit;

ALTER TABLE list_item ADD COLUMN unit VARCHAR(10);

ALTER TABLE list_item ADD COLUMN pack_word VARCHAR(20);
