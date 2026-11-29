CREATE TABLE IF NOT EXISTS users (
    id            BIGSERIAL PRIMARY KEY,
    email         VARCHAR(150) NOT NULL UNIQUE,
    name          VARCHAR(120) NOT NULL,
    password_hash VARCHAR(255),
    google_id     VARCHAR(120),
    picture       VARCHAR(500),
    role          VARCHAR(20)  NOT NULL DEFAULT 'USER',
    created_at    TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS courts (
    id              BIGSERIAL PRIMARY KEY,
    name            VARCHAR(100) NOT NULL,
    location        VARCHAR(255),
    price_per_hour  INT          NOT NULL DEFAULT 80000,
    latitude        DOUBLE PRECISION,
    longitude       DOUBLE PRECISION,
    google_maps_url VARCHAR(500)
);

ALTER TABLE courts ADD COLUMN IF NOT EXISTS latitude DOUBLE PRECISION;
ALTER TABLE courts ADD COLUMN IF NOT EXISTS longitude DOUBLE PRECISION;
ALTER TABLE courts ADD COLUMN IF NOT EXISTS google_maps_url VARCHAR(500);

CREATE TABLE IF NOT EXISTS bookings (
    id           BIGSERIAL PRIMARY KEY,
    court_id     BIGINT       NOT NULL REFERENCES courts(id),
    user_id      BIGINT       REFERENCES users(id),
    user_name    VARCHAR(100) NOT NULL,
    user_email   VARCHAR(150),
    booking_date DATE         NOT NULL,
    start_hour   SMALLINT     NOT NULL CHECK (start_hour BETWEEN 0 AND 23),
    status       VARCHAR(20)  NOT NULL DEFAULT 'CONFIRMED',
    created_at   TIMESTAMP    NOT NULL DEFAULT now()
);

ALTER TABLE bookings ADD COLUMN IF NOT EXISTS user_id BIGINT REFERENCES users(id);
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS user_email VARCHAR(150);
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS phone VARCHAR(30);
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS note VARCHAR(300);
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS total_price INT;
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS booking_code VARCHAR(32);

-- Clean up any leftover load-test dummy courts
DELETE FROM bookings WHERE court_id IN (SELECT id FROM courts WHERE name LIKE 'Sân test %');
DELETE FROM courts WHERE name LIKE 'Sân test %';

-- Last line of defense: 1 court + 1 date + 1 hour can have at most 1 CONFIRMED booking
CREATE UNIQUE INDEX IF NOT EXISTS uq_booking_slot_confirmed
    ON bookings (court_id, booking_date, start_hour)
    WHERE status = 'CONFIRMED';

-- Seed sample courts only when table is empty
INSERT INTO courts (name, location, price_per_hour, latitude, longitude, google_maps_url)
SELECT * FROM (VALUES
    ('Sân 1', 'Nhà thi đấu Phú Thọ, Quận 11, TP.HCM', 80000, 10.7688, 106.6573, 'https://www.google.com/maps/search/?api=1&query=10.7688,106.6573'),
    ('Sân 2', 'Cung Thể thao Tiên Sơn, Hải Châu, Đà Nẵng', 80000, 16.0319, 108.2239, 'https://www.google.com/maps/search/?api=1&query=16.0319,108.2239'),
    ('Sân 3', 'Nhà thi đấu Cầu Giấy, Hà Nội', 100000, 21.0338, 105.7941, 'https://www.google.com/maps/search/?api=1&query=21.0338,105.7941'),
    ('Sân 4', 'Nhà thi đấu Nguyễn Du, Quận 1, TP.HCM', 100000, 10.7745, 106.6930, 'https://www.google.com/maps/search/?api=1&query=10.7745,106.6930')
) AS v(name, location, price_per_hour, latitude, longitude, google_maps_url)
WHERE NOT EXISTS (SELECT 1 FROM courts);

-- Backfill Google Maps coordinates & URLs for existing default courts on upgraded DBs
UPDATE courts
SET location = 'Nhà thi đấu Phú Thọ, Quận 11, TP.HCM',
    latitude = 10.7688,
    longitude = 106.6573,
    google_maps_url = 'https://www.google.com/maps/search/?api=1&query=10.7688,106.6573'
WHERE name = 'Sân 1' AND google_maps_url IS NULL;

UPDATE courts
SET location = 'Cung Thể thao Tiên Sơn, Hải Châu, Đà Nẵng',
    latitude = 16.0319,
    longitude = 108.2239,
    google_maps_url = 'https://www.google.com/maps/search/?api=1&query=16.0319,108.2239'
WHERE name = 'Sân 2' AND google_maps_url IS NULL;

UPDATE courts
SET location = 'Nhà thi đấu Cầu Giấy, Hà Nội',
    latitude = 21.0338,
    longitude = 105.7941,
    google_maps_url = 'https://www.google.com/maps/search/?api=1&query=21.0338,105.7941'
WHERE name = 'Sân 3' AND google_maps_url IS NULL;

UPDATE courts
SET location = 'Nhà thi đấu Nguyễn Du, Quận 1, TP.HCM',
    latitude = 10.7745,
    longitude = 106.6930,
    google_maps_url = 'https://www.google.com/maps/search/?api=1&query=10.7745,106.6930'
WHERE name = 'Sân 4' AND google_maps_url IS NULL;
