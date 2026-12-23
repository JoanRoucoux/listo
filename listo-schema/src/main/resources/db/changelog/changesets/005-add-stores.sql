--liquibase formatted sql

--changeset listo:005-add-stores
--rollback DROP INDEX store_household_folded_name_key;
--rollback ALTER TABLE store DROP COLUMN folded_name;
--rollback ALTER TABLE store DROP COLUMN removed_at;

ALTER TABLE store ADD COLUMN removed_at TIMESTAMPTZ;

ALTER TABLE store ADD COLUMN folded_name VARCHAR(80);

UPDATE store
SET folded_name = normalize(
        btrim(regexp_replace(
                replace(replace(replace(replace(replace(
                        lower(regexp_replace(
                                normalize(regexp_replace(name, '[\u00ad\u200b-\u200f\u202a-\u202e\u2060-\u2064\ufeff]', '', 'g'), NFD),
                                '[\u0300-\u036f]', '', 'g')),
                        'Œ', 'oe'), 'œ', 'oe'), 'Æ', 'ae'), 'æ', 'ae'), '’', ''''),
                '[\s\u00a0\u2007\u202f]+', ' ', 'g')),
        NFC);

CREATE UNIQUE INDEX store_household_folded_name_key ON store (household_id, folded_name) WHERE removed_at IS NULL;
