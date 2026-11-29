CREATE TABLE IF NOT EXISTS courts (
    id             BIGSERIAL PRIMARY KEY,
    name           VARCHAR(100) NOT NULL,
    location       VARCHAR(255),
    price_per_hour INT          NOT NULL DEFAULT 80000
);

CREATE TABLE IF NOT EXISTS bookings (
    id           BIGSERIAL PRIMARY KEY,
    court_id     BIGINT       NOT NULL REFERENCES courts(id),
    user_name    VARCHAR(100) NOT NULL,
    booking_date DATE         NOT NULL,
    start_hour   SMALLINT     NOT NULL CHECK (start_hour BETWEEN 0 AND 23),
    status       VARCHAR(20)  NOT NULL DEFAULT 'CONFIRMED',
    created_at   TIMESTAMP    NOT NULL DEFAULT now()
);

-- Last line of defense: 1 court + 1 date + 1 hour can have at most 1 CONFIRMED booking
CREATE UNIQUE INDEX IF NOT EXISTS uq_booking_slot_confirmed
    ON bookings (court_id, booking_date, start_hour)
    WHERE status = 'CONFIRMED';

-- Seed sample courts only when table is empty
INSERT INTO courts (name, location, price_per_hour)
SELECT * FROM (VALUES
    ('Sân 1', 'Nhà thi đấu cầu lông ABC', 80000),
    ('Sân 2', 'Nhà thi đấu cầu lông ABC', 80000),
    ('Sân 3', 'Nhà thi đấu cầu lông ABC', 100000),
    ('Sân 4', 'Nhà thi đấu cầu lông ABC', 100000)
) AS v(name, location, price_per_hour)
WHERE NOT EXISTS (SELECT 1 FROM courts);
