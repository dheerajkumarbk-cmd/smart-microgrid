-- =====================================================================
-- Smart Microgrid Power Manager: database schema (MySQL compatible)
--
-- Run automatically at every start. Every statement uses
-- CREATE TABLE IF NOT EXISTS, so running it again changes nothing
-- (the script is "idempotent").
--
-- Design notes (NORMALISATION):
--  * Facts about a KIND of building (priority, default size) are stored once
--    in building_types. Each row in buildings only points to its type with a
--    FOREIGN KEY, so the priority of "Hospital" is never typed twice.
--  * priority_rank is kept next to the priority label on purpose, so lists can
--    be sorted with ORDER BY priority_rank (a small, deliberate shortcut).
--  * Money and power readings use DECIMAL, which stores exact values
--    (no floating point rounding errors in reports).
-- Index names are unique across the whole database, which suits both H2 and MySQL.
-- =====================================================================

-- One row per KIND of building (Hospital, School, ...).
CREATE TABLE IF NOT EXISTS building_types (
    type              VARCHAR(30)   NOT NULL,
    priority          VARCHAR(10)   NOT NULL,
    priority_rank     INT           NOT NULL,
    default_rated_kw  DECIMAL(6,2)  NOT NULL,
    footprint_w       INT           NOT NULL,
    footprint_h       INT           NOT NULL,
    description       VARCHAR(200)  NOT NULL,
    CONSTRAINT pk_building_types PRIMARY KEY (type),
    CONSTRAINT chk_types_priority CHECK (priority IN ('Critical', 'High', 'Medium', 'Low')),
    CONSTRAINT chk_types_rank CHECK (priority_rank BETWEEN 1 AND 4),
    CONSTRAINT chk_types_rated CHECK (default_rated_kw > 0),
    CONSTRAINT chk_types_footprint CHECK (footprint_w > 0 AND footprint_h > 0)
);

-- One row per real building on the village map.
CREATE TABLE IF NOT EXISTS buildings (
    id          INT           NOT NULL AUTO_INCREMENT,
    name        VARCHAR(60)   NOT NULL,
    type        VARCHAR(30)   NOT NULL,
    x           INT           NOT NULL,
    y           INT           NOT NULL,
    w           INT           NOT NULL,
    h           INT           NOT NULL,
    rated_kw    DECIMAL(6,2)  NOT NULL,
    notes       VARCHAR(200),
    connected   BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_buildings PRIMARY KEY (id),
    CONSTRAINT uq_buildings_name UNIQUE (name),
    CONSTRAINT fk_buildings_type FOREIGN KEY (type) REFERENCES building_types (type),
    CONSTRAINT chk_buildings_rated CHECK (rated_kw > 0 AND rated_kw <= 500),
    CONSTRAINT chk_buildings_position CHECK (x >= 0 AND y >= 0 AND w > 0 AND h > 0),
    INDEX idx_buildings_type (type)
);

-- Messages for the operator (load shedding, battery low, building added ...).
CREATE TABLE IF NOT EXISTS notifications (
    id          INT           NOT NULL AUTO_INCREMENT,
    level       VARCHAR(10)   NOT NULL,
    title       VARCHAR(100)  NOT NULL,
    message     VARCHAR(500)  NOT NULL,
    sim_hour    INT,
    created_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_read     BOOLEAN       NOT NULL DEFAULT FALSE,
    CONSTRAINT pk_notifications PRIMARY KEY (id),
    CONSTRAINT chk_notifications_level CHECK (level IN ('INFO', 'WARN', 'CRITICAL')),
    CONSTRAINT chk_notifications_hour CHECK (sim_hour IS NULL OR sim_hour BETWEEN 0 AND 23),
    INDEX idx_notifications_read_time (is_read, created_at)
);

-- One row per simulated hour: the history used for reports.
CREATE TABLE IF NOT EXISTS hourly_readings (
    id            INT            NOT NULL AUTO_INCREMENT,
    sim_day       INT            NOT NULL,
    sim_hour      INT            NOT NULL,
    weather       VARCHAR(10)    NOT NULL,
    demand_kw     DECIMAL(8,2)   NOT NULL,
    supplied_kw   DECIMAL(8,2)   NOT NULL,
    renewable_kw  DECIMAL(8,2)   NOT NULL,
    cost_rs       DECIMAL(10,2)  NOT NULL,
    co2_kg        DECIMAL(8,2)   NOT NULL,
    battery_pct   DECIMAL(5,2)   NOT NULL,
    recorded_at   TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_hourly_readings PRIMARY KEY (id),
    CONSTRAINT uq_readings_day_hour UNIQUE (sim_day, sim_hour),
    CONSTRAINT chk_readings_hour CHECK (sim_hour BETWEEN 0 AND 23),
    CONSTRAINT chk_readings_weather CHECK (weather IN ('SUNNY', 'CLOUDY', 'STORMY')),
    CONSTRAINT chk_readings_supply CHECK (supplied_kw >= 0 AND supplied_kw <= demand_kw),
    CONSTRAINT chk_readings_battery CHECK (battery_pct BETWEEN 0 AND 100)
);

-- Simple key/value settings (KEY and VALUE are reserved words in SQL,
-- so the columns are called setting_key and setting_value).
CREATE TABLE IF NOT EXISTS settings (
    setting_key    VARCHAR(50)   NOT NULL,
    setting_value  VARCHAR(200)  NOT NULL,
    CONSTRAINT pk_settings PRIMARY KEY (setting_key)
);

-- People who may sign in. Passwords are NEVER stored: only a salted hash.
CREATE TABLE IF NOT EXISTS users (
    id             INT           NOT NULL AUTO_INCREMENT,
    username       VARCHAR(40)   NOT NULL,
    display_name   VARCHAR(80)   NOT NULL,
    role           VARCHAR(20)   NOT NULL,
    password_hash  VARCHAR(100)  NOT NULL,
    password_salt  VARCHAR(50)   NOT NULL,
    created_at     TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uq_users_username UNIQUE (username),
    CONSTRAINT chk_users_role CHECK (role IN ('Operator'))
);

-- One row per signed-in browser. Deleting a user deletes their sessions too.
CREATE TABLE IF NOT EXISTS sessions (
    token       VARCHAR(64)   NOT NULL,
    user_id     INT           NOT NULL,
    created_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at  TIMESTAMP     NOT NULL,
    CONSTRAINT pk_sessions PRIMARY KEY (token),
    CONSTRAINT fk_sessions_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    INDEX idx_sessions_expires (expires_at)
);
