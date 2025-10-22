-- Create project table
CREATE TABLE project (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- Create project_manager table (composite key)
-- Business rule: Each project must have 1-2 managers
CREATE TABLE project_manager (
    project_id BIGINT NOT NULL REFERENCES project(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    PRIMARY KEY (project_id, user_id)
);

-- Create project_member table (composite key with source tracking)
-- Source tracks how the member was added: DIRECT, TEAM, or SUBTEAM
CREATE TABLE project_member (
    project_id BIGINT NOT NULL REFERENCES project(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    source VARCHAR(20) NOT NULL DEFAULT 'DIRECT',
    PRIMARY KEY (project_id, user_id),
    CONSTRAINT check_source CHECK (source IN ('DIRECT', 'TEAM', 'SUBTEAM'))
);

-- Create team table
-- project_id is NULLABLE because teams can exist without a project (e.g., admin teams)
CREATE TABLE team (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    lead_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    project_id BIGINT REFERENCES project(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- Create team_co_lead table (composite key)
CREATE TABLE team_co_lead (
    team_id BIGINT NOT NULL REFERENCES team(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    PRIMARY KEY (team_id, user_id)
);

-- Create team_member table (composite key)
CREATE TABLE team_member (
    team_id BIGINT NOT NULL REFERENCES team(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    PRIMARY KEY (team_id, user_id)
);

-- Create unique constraint for team names within a project
-- Teams without a project must have globally unique names
-- Teams with a project must have unique names within that project
CREATE UNIQUE INDEX unique_team_name_with_project 
    ON team (project_id, name) 
    WHERE project_id IS NOT NULL;

CREATE UNIQUE INDEX unique_team_name_without_project 
    ON team (name) 
    WHERE project_id IS NULL;

-- Create index for common queries
CREATE INDEX idx_team_project_id ON team(project_id);
CREATE INDEX idx_team_lead_id ON team(lead_id);
CREATE INDEX idx_project_member_user_id ON project_member(user_id);
CREATE INDEX idx_project_member_source ON project_member(source);
