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

CREATE TABLE IF NOT EXISTS clubs (
    id              BIGSERIAL PRIMARY KEY,
    name            VARCHAR(160) NOT NULL,
    sport           VARCHAR(50)  NOT NULL DEFAULT 'Cầu lông',
    venue_name      VARCHAR(160),
    address         VARCHAR(255),
    city            VARCHAR(80),
    latitude        DOUBLE PRECISION,
    longitude       DOUBLE PRECISION,
    schedule_text   VARCHAR(120),
    time_of_day     VARCHAR(30)  NOT NULL DEFAULT 'Tối',
    skill_level     VARCHAR(60)  NOT NULL DEFAULT 'Mọi trình độ',
    fee_per_session INT          NOT NULL DEFAULT 60000,
    perks           VARCHAR(255),
    slogan          VARCHAR(255),
    badge_text      VARCHAR(40)  NOT NULL DEFAULT 'CLB tích cực',
    base_members    INT          NOT NULL DEFAULT 10,
    featured        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS club_memberships (
    id         BIGSERIAL PRIMARY KEY,
    club_id    BIGINT       NOT NULL REFERENCES clubs(id) ON DELETE CASCADE,
    user_id    BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    user_name  VARCHAR(120) NOT NULL,
    user_email VARCHAR(150),
    phone      VARCHAR(30),
    note       VARCHAR(300),
    status     VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP    NOT NULL DEFAULT now(),
    UNIQUE (club_id, user_id)
);

CREATE TABLE IF NOT EXISTS explore_items (
    id             BIGSERIAL PRIMARY KEY,
    category       VARCHAR(30)  NOT NULL,
    title          VARCHAR(180) NOT NULL,
    subtitle       VARCHAR(255),
    venue_id       BIGINT,
    venue_name     VARCHAR(160),
    address        VARCHAR(255),
    city           VARCHAR(80),
    latitude       DOUBLE PRECISION,
    longitude      DOUBLE PRECISION,
    sport          VARCHAR(50)  NOT NULL DEFAULT 'Cầu lông',
    tag_label      VARCHAR(60),
    skill_level    VARCHAR(60),
    court_info     VARCHAR(120),
    event_date     DATE,
    start_time     VARCHAR(10),
    end_time       VARCHAR(10),
    time_of_day    VARCHAR(30),
    price          INT          NOT NULL DEFAULT 0,
    original_price INT,
    price_unit     VARCHAR(30),
    max_spots      INT          NOT NULL DEFAULT 16,
    base_booked    INT          NOT NULL DEFAULT 0,
    perks          VARCHAR(255),
    coach_or_host  VARCHAR(120),
    phone          VARCHAR(40),
    duration_text  VARCHAR(80),
    sale_period    VARCHAR(100),
    created_at     TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS explore_registrations (
    id         BIGSERIAL PRIMARY KEY,
    item_id    BIGINT       NOT NULL REFERENCES explore_items(id) ON DELETE CASCADE,
    user_id    BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    user_name  VARCHAR(120) NOT NULL,
    user_email VARCHAR(150),
    phone      VARCHAR(30),
    note       VARCHAR(300),
    created_at TIMESTAMP    NOT NULL DEFAULT now(),
    UNIQUE (item_id, user_id)
);

CREATE TABLE IF NOT EXISTS court_passes (
    id             BIGSERIAL PRIMARY KEY,
    booking_id     BIGINT       NOT NULL REFERENCES bookings(id) ON DELETE CASCADE,
    seller_user_id BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    seller_name    VARCHAR(120) NOT NULL,
    seller_email   VARCHAR(150),
    seller_phone   VARCHAR(30),
    buyer_user_id  BIGINT       REFERENCES users(id),
    buyer_name     VARCHAR(120),
    buyer_email    VARCHAR(150),
    original_price INT,
    pass_price     INT          NOT NULL,
    note           VARCHAR(300),
    status         VARCHAR(20)  NOT NULL DEFAULT 'OPEN',
    created_at     TIMESTAMP    NOT NULL DEFAULT now(),
    claimed_at     TIMESTAMP
);

CREATE TABLE IF NOT EXISTS user_feedbacks (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT        REFERENCES users(id) ON DELETE SET NULL,
    user_name  VARCHAR(120)  NOT NULL,
    user_email VARCHAR(150),
    kind       VARCHAR(30)   NOT NULL DEFAULT 'FEEDBACK',
    venue_name VARCHAR(160),
    subject    VARCHAR(180)  NOT NULL,
    content    VARCHAR(1000) NOT NULL,
    status     VARCHAR(20)   NOT NULL DEFAULT 'OPEN',
    created_at TIMESTAMP     NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS booking_payments (
    id              BIGSERIAL PRIMARY KEY,
    booking_id      BIGINT       NOT NULL UNIQUE REFERENCES bookings(id) ON DELETE CASCADE,
    user_id         BIGINT       REFERENCES users(id) ON DELETE SET NULL,
    payment_method  VARCHAR(30)  NOT NULL DEFAULT 'VIETQR',
    payment_status  VARCHAR(30)  NOT NULL DEFAULT 'UNPAID',
    amount          INT          NOT NULL,
    transfer_code   VARCHAR(60),
    payer_note      VARCHAR(300),
    proof_reference VARCHAR(200),
    paid_at         TIMESTAMP,
    verified_at     TIMESTAMP,
    verified_by     VARCHAR(120),
    created_at      TIMESTAMP    NOT NULL DEFAULT now()
);
