--liquibase formatted sql

--changeset listo:003-create-household-tables
--rollback DROP TABLE store_aisle;
--rollback DROP TABLE store;
--rollback DROP TABLE invitation;
--rollback DROP TABLE member;
--rollback DROP TABLE household;

CREATE TABLE household (
    id         UUID        NOT NULL,
    name       VARCHAR(40) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT household_pkey PRIMARY KEY (id)
);

CREATE TABLE member (
    id                 UUID        NOT NULL,
    first_name         VARCHAR(40) NOT NULL,
    username           VARCHAR(60) NOT NULL,
    household_id       UUID,
    recovery_code_hash CHAR(64),
    created_at         TIMESTAMPTZ NOT NULL,
    enrolled_at        TIMESTAMPTZ,
    CONSTRAINT member_pkey PRIMARY KEY (id),
    CONSTRAINT member_username_key UNIQUE (username),
    CONSTRAINT member_recovery_code_hash_key UNIQUE (recovery_code_hash),
    CONSTRAINT member_household_fkey FOREIGN KEY (household_id) REFERENCES household (id)
);

CREATE INDEX member_household_idx ON member (household_id);

CREATE TABLE invitation (
    id           UUID        NOT NULL,
    token_hash   CHAR(64)    NOT NULL,
    household_id UUID        NOT NULL,
    invited_by   UUID        NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL,
    expires_at   TIMESTAMPTZ NOT NULL,
    member_id    UUID,
    used_at      TIMESTAMPTZ,
    CONSTRAINT invitation_pkey PRIMARY KEY (id),
    CONSTRAINT invitation_token_hash_key UNIQUE (token_hash),
    CONSTRAINT invitation_member_key UNIQUE (member_id),
    CONSTRAINT invitation_household_fkey FOREIGN KEY (household_id) REFERENCES household (id),
    CONSTRAINT invitation_invited_by_fkey FOREIGN KEY (invited_by) REFERENCES member (id),
    CONSTRAINT invitation_member_fkey FOREIGN KEY (member_id) REFERENCES member (id)
);

CREATE TABLE store (
    id           UUID        NOT NULL,
    household_id UUID        NOT NULL,
    name         VARCHAR(40) NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL,
    CONSTRAINT store_pkey PRIMARY KEY (id),
    CONSTRAINT store_household_fkey FOREIGN KEY (household_id) REFERENCES household (id)
);

CREATE INDEX store_household_idx ON store (household_id);

CREATE TABLE store_aisle (
    store_id UUID        NOT NULL,
    position INT         NOT NULL,
    aisle    VARCHAR(20) NOT NULL,
    CONSTRAINT store_aisle_pkey PRIMARY KEY (store_id, aisle),
    CONSTRAINT store_aisle_position_key UNIQUE (store_id, position),
    CONSTRAINT store_aisle_store_fkey FOREIGN KEY (store_id) REFERENCES store (id)
);
