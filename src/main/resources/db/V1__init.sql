CREATE TABLE IF NOT EXISTS buyer_profiles (
    uuid            UUID PRIMARY KEY,
    name            VARCHAR(32)      NOT NULL,
    points          BIGINT           NOT NULL DEFAULT 0,
    points_progress BIGINT           NOT NULL DEFAULT 0,
    multiplier      DOUBLE PRECISION NOT NULL DEFAULT 1,
    coins_earned    DOUBLE PRECISION NOT NULL DEFAULT 0,
    balance         DOUBLE PRECISION NOT NULL DEFAULT 0,
    booster_percent INT              NOT NULL DEFAULT 0,
    booster_until   BIGINT           NOT NULL DEFAULT 0,
    auto_mode       VARCHAR(16)      NOT NULL DEFAULT 'OFF',
    fast_sell       BOOLEAN          NOT NULL DEFAULT FALSE,
    ignore_mode     VARCHAR(16)      NOT NULL DEFAULT 'NONE',
    price_tooltip   BOOLEAN          NOT NULL DEFAULT FALSE,
    sale_message    BOOLEAN          NOT NULL DEFAULT TRUE,
    auto_filter     TEXT             NOT NULL DEFAULT '',
    updated_at      BIGINT           NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS buyer_pressure (
    uuid       UUID             NOT NULL,
    material   VARCHAR(64)      NOT NULL,
    pressure   DOUBLE PRECISION NOT NULL,
    updated_at BIGINT           NOT NULL,
    PRIMARY KEY (uuid, material)
);

CREATE TABLE IF NOT EXISTS buyer_item_totals (
    material VARCHAR(64) PRIMARY KEY,
    coins    DOUBLE PRECISION NOT NULL DEFAULT 0,
    items    BIGINT           NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS buyer_item_hourly (
    material VARCHAR(64)      NOT NULL,
    bucket   BIGINT           NOT NULL,
    coins    DOUBLE PRECISION NOT NULL DEFAULT 0,
    items    BIGINT           NOT NULL DEFAULT 0,
    PRIMARY KEY (material, bucket)
);

CREATE INDEX IF NOT EXISTS idx_buyer_item_hourly_bucket ON buyer_item_hourly (bucket);

CREATE TABLE IF NOT EXISTS buyer_invest_state (
    id       INT PRIMARY KEY,
    level    INT NOT NULL DEFAULT 0,
    progress INT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS buyer_invest_boost (
    material VARCHAR(64) PRIMARY KEY,
    levels   INT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS buyer_purchases (
    uuid    UUID        NOT NULL,
    product VARCHAR(64) NOT NULL,
    day     BIGINT      NOT NULL,
    amount  INT         NOT NULL DEFAULT 0,
    PRIMARY KEY (uuid, product, day)
);

CREATE TABLE IF NOT EXISTS buyer_meta (
    key   VARCHAR(64) PRIMARY KEY,
    value TEXT NOT NULL
);
