--liquibase formatted sql

--changeset listo:009-add-notebook-facts
--rollback ALTER TABLE meal DROP COLUMN stretched_at;
--rollback ALTER TABLE recipe DROP COLUMN sourced_at;
--rollback ALTER TABLE store DROP COLUMN ordered_at;

ALTER TABLE store ADD COLUMN ordered_at TIMESTAMPTZ;

ALTER TABLE recipe ADD COLUMN sourced_at TIMESTAMPTZ;

ALTER TABLE meal ADD COLUMN stretched_at TIMESTAMPTZ;
