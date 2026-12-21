CREATE TABLE candidates (
    id                  UUID          PRIMARY KEY,
    first_name          VARCHAR(100)  NOT NULL,
    last_name           VARCHAR(100)  NOT NULL,
    email               VARCHAR(255)  NOT NULL,
    phone               VARCHAR(30),
    location            VARCHAR(150),
    current_title       VARCHAR(150),
    current_company     VARCHAR(150),
    years_of_experience INTEGER       NOT NULL,
    expected_salary     NUMERIC(12,2),
    currency            VARCHAR(3),
    notice_period_days  INTEGER,
    available_from      DATE,
    status              VARCHAR(30)   NOT NULL,
    source              VARCHAR(30)   NOT NULL,
    linkedin_url        VARCHAR(500),
    resume_url          VARCHAR(500),
    summary             VARCHAR(2000),
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    version             BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uk_candidates_email UNIQUE (email),
    CONSTRAINT chk_candidates_experience CHECK (years_of_experience >= 0 AND years_of_experience <= 70),
    CONSTRAINT chk_candidates_expected_salary CHECK (expected_salary IS NULL OR expected_salary >= 0),
    CONSTRAINT chk_candidates_notice_period CHECK (notice_period_days IS NULL OR (notice_period_days >= 0 AND notice_period_days <= 365))
);

CREATE INDEX idx_candidates_status ON candidates (status);
CREATE INDEX idx_candidates_source ON candidates (source);
CREATE INDEX idx_candidates_experience ON candidates (years_of_experience);
CREATE INDEX idx_candidates_location ON candidates (location);
CREATE INDEX idx_candidates_created_at ON candidates (created_at DESC);
CREATE INDEX idx_candidates_last_first_name ON candidates (last_name, first_name);

CREATE TABLE candidate_skills (
    id              UUID        PRIMARY KEY,
    candidate_id    UUID        NOT NULL,
    skill_name      VARCHAR(80) NOT NULL,
    normalized_name VARCHAR(80) NOT NULL,
    CONSTRAINT fk_candidate_skills_candidate
        FOREIGN KEY (candidate_id) REFERENCES candidates (id) ON DELETE CASCADE,
    CONSTRAINT uk_candidate_skill_normalized
        UNIQUE (candidate_id, normalized_name)
);

CREATE INDEX idx_candidate_skills_normalized ON candidate_skills (normalized_name);
CREATE INDEX idx_candidate_skills_candidate_id ON candidate_skills (candidate_id);
