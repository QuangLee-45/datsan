SET lock_timeout = '5s';
SET statement_timeout = '15s';

CREATE TABLE IF NOT EXISTS users (
    id            BIGSERIAL PRIMARY KEY,
    email         VARCHAR(150) NOT NULL UNIQUE,
    name          VARCHAR(120) NOT NULL,
    password_hash VARCHAR(255),
    google_id     VARCHAR(120),
    google_email  VARCHAR(150),
    picture       VARCHAR(500),
    role          VARCHAR(20)  NOT NULL DEFAULT 'USER',
    created_at    TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS venues (
    id              BIGSERIAL PRIMARY KEY,
    name            VARCHAR(150) NOT NULL,
    address         VARCHAR(255),
    open_hours      VARCHAR(50)  NOT NULL DEFAULT '06:00 - 22:00',
    latitude        DOUBLE PRECISION,
    longitude       DOUBLE PRECISION,
    google_maps_url VARCHAR(500)
);

CREATE TABLE IF NOT EXISTS courts (
    id              BIGSERIAL PRIMARY KEY,
    venue_id        BIGINT       REFERENCES venues(id),
    name            VARCHAR(100) NOT NULL,
    location        VARCHAR(255),
    price_per_hour  INT          NOT NULL DEFAULT 80000,
    latitude        DOUBLE PRECISION,
    longitude       DOUBLE PRECISION,
    google_maps_url VARCHAR(500)
);

CREATE TABLE IF NOT EXISTS bookings (
    id           BIGSERIAL PRIMARY KEY,
    court_id     BIGINT       NOT NULL REFERENCES courts(id),
    user_id      BIGINT       REFERENCES users(id),
    user_name    VARCHAR(100) NOT NULL,
    user_email   VARCHAR(150),
    phone        VARCHAR(30),
    note         VARCHAR(300),
    total_price  INT,
    booking_code VARCHAR(32),
    booking_date DATE         NOT NULL,
    start_hour   SMALLINT     NOT NULL CHECK (start_hour BETWEEN 0 AND 23),
    status       VARCHAR(20)  NOT NULL DEFAULT 'CONFIRMED',
    created_at   TIMESTAMP    NOT NULL DEFAULT now()
);

-- Last line of defense: 1 court + 1 date + 1 hour can have at most 1 active (PENDING or CONFIRMED) booking
CREATE UNIQUE INDEX IF NOT EXISTS uq_booking_slot_active
    ON bookings (court_id, booking_date, start_hour)
    WHERE status IN ('PENDING', 'CONFIRMED');
