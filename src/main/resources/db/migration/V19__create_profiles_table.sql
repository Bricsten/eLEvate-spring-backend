CREATE TABLE profiles
(
    id           UUID         NOT NULL,
    image_url    VARCHAR(500),
    full_name    VARCHAR(100),
    email        VARCHAR(255) UNIQUE,
    address      VARCHAR(255),
    phone_number VARCHAR(20),

    parent_contact_name         VARCHAR(100),
    parent_contact_email        VARCHAR(255),
    parent_contact_phone_number VARCHAR(20),

    description  TEXT,
    gender       VARCHAR(20),
    allergies    VARCHAR(255),
    postal_code  VARCHAR(20),
    city         VARCHAR(100),
    country      VARCHAR(100),

    created_at   TIMESTAMP WITH TIME ZONE,
    updated_at   TIMESTAMP WITH TIME ZONE,

    CONSTRAINT pk_profiles PRIMARY KEY (id)
);

-- ─── Element Collection Tables ───────────────────────────────────────────────

CREATE TABLE profile_hobbies
(
    profile_id UUID         NOT NULL,
    hobby      VARCHAR(100) NOT NULL,

    CONSTRAINT fk_profile_hobbies_profile
        FOREIGN KEY (profile_id)
        REFERENCES profiles (id)
        ON DELETE CASCADE
);

CREATE TABLE profile_skills
(
    profile_id UUID         NOT NULL,
    skill      VARCHAR(100) NOT NULL,

    CONSTRAINT fk_profile_skills_profile
        FOREIGN KEY (profile_id)
        REFERENCES profiles (id)
        ON DELETE CASCADE
);

CREATE TABLE profile_certifications
(
    profile_id    UUID         NOT NULL,
    certification VARCHAR(255) NOT NULL,

    CONSTRAINT fk_profile_certifications_profile
        FOREIGN KEY (profile_id)
        REFERENCES profiles (id)
        ON DELETE CASCADE
);

-- ─── Indexes ─────────────────────────────────────────────────────────────────

CREATE INDEX idx_profiles_email   ON profiles (email);
CREATE INDEX idx_profiles_gender  ON profiles (gender);
CREATE INDEX idx_profiles_city    ON profiles (city);
CREATE INDEX idx_profiles_country ON profiles (country);

CREATE INDEX idx_profile_hobbies_profile_id       ON profile_hobbies (profile_id);
CREATE INDEX idx_profile_skills_profile_id        ON profile_skills (profile_id);
CREATE INDEX idx_profile_certifications_profile_id ON profile_certifications (profile_id);