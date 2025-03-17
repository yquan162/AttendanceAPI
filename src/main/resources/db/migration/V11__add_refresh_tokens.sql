CREATE TABLE refresh_tokens (
                                id BIGSERIAL PRIMARY KEY,
                                token VARCHAR(255) NOT NULL UNIQUE,
                                user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                                expiry_date TIMESTAMP WITH TIME ZONE NOT NULL,
                                issued_at TIMESTAMP WITH TIME ZONE NOT NULL,
                                issued_by_ip VARCHAR(255) NOT NULL,
                                revoked_at TIMESTAMP WITH TIME ZONE,
                                revoked_by_ip VARCHAR(255),
                                replaced_by_token VARCHAR(255),
                                is_active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE INDEX idx_refresh_tokens_token ON refresh_tokens(token);
CREATE INDEX idx_refresh_tokens_user_id ON refresh_tokens(user_id);
CREATE INDEX idx_refresh_tokens_expiry_date ON refresh_tokens(expiry_date);