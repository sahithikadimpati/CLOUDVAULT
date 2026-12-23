CREATE TABLE refresh_tokens (
                                id UUID PRIMARY KEY,

                                token_hash VARCHAR(64) NOT NULL UNIQUE,

                                user_id UUID NOT NULL,

                                family_id UUID NOT NULL,

                                created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

                                expires_at TIMESTAMPTZ NOT NULL,

                                revoked_at TIMESTAMPTZ,

                                replaced_by_token_hash VARCHAR(64),

                                CONSTRAINT fk_refresh_tokens_user
                                    FOREIGN KEY (user_id)
                                        REFERENCES cloudvault_users(id)
                                        ON DELETE CASCADE
);

CREATE INDEX idx_refresh_tokens_user_id
    ON refresh_tokens(user_id);

CREATE INDEX idx_refresh_tokens_family_id
    ON refresh_tokens(family_id);

CREATE INDEX idx_refresh_tokens_expires_at
    ON refresh_tokens(expires_at);