CREATE TABLE subteam (
                         id BIGSERIAL PRIMARY KEY,
                         name VARCHAR(255) NOT NULL UNIQUE,
                         description TEXT,
                         lead_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
                         created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE subteam_co_lead (
                                 subteam_id BIGINT NOT NULL REFERENCES subteam(id) ON DELETE CASCADE,
                                 user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                                 PRIMARY KEY (subteam_id, user_id)
);

CREATE TABLE subteam_member (
                                subteam_id BIGINT NOT NULL REFERENCES subteam(id) ON DELETE CASCADE,
                                user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                                PRIMARY KEY (subteam_id, user_id)
);