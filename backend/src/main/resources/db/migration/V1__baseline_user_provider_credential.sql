-- Baseline: the table Hibernate's ddl-auto=update used to create, now owned by Flyway.
-- Tokens are text, not oid: Hibernate 6 maps @Lob String to oid (large objects) on PostgreSQL,
-- which leaks orphaned large objects on update/delete. The entity drops @Lob in the same change.
CREATE TABLE user_provider_credential (
    id            uuid         PRIMARY KEY,
    user_id       varchar(255) NOT NULL,
    provider      varchar(32)  NOT NULL,
    access_token  text         NOT NULL,
    refresh_token text,
    scopes        varchar(1024),
    token_type    varchar(32),
    expires_at    timestamptz,
    created_at    timestamptz,
    updated_at    timestamptz,
    CONSTRAINT uk_user_provider_credential_user_provider UNIQUE (user_id, provider)
);
