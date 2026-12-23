--liquibase formatted sql

--changeset listo:011-add-article-removal
--rollback DROP INDEX article_household_folded_name_key;
--rollback ALTER TABLE article ADD CONSTRAINT article_household_folded_name_key UNIQUE (household_id, folded_name);
--rollback ALTER TABLE article DROP COLUMN removed_at;

ALTER TABLE article ADD COLUMN removed_at TIMESTAMPTZ;

ALTER TABLE article DROP CONSTRAINT article_household_folded_name_key;

CREATE UNIQUE INDEX article_household_folded_name_key ON article (household_id, folded_name) WHERE removed_at IS NULL;
