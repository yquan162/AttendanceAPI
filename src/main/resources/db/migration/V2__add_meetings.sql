CREATE TABLE meeting (
                         id BIGSERIAL PRIMARY KEY,
                         meeting_type VARCHAR(255),
                         subteam VARCHAR(255),
                         token VARCHAR(255),
                         active BOOLEAN NOT NULL,
                         created_at TIMESTAMP WITHOUT TIME ZONE,
                         name VARCHAR(255),
                         custom_type_name VARCHAR(255),
                         custom_category VARCHAR(255),
                         points INTEGER NOT NULL
);