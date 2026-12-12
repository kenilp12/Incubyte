-- Align users table with assessment User entity
ALTER TABLE users RENAME COLUMN password_hash TO password;
ALTER TABLE users DROP COLUMN created_at;

-- Align events table with assessment Event entity
ALTER TABLE events RENAME COLUMN title TO name;
ALTER TABLE events RENAME COLUMN event_date TO event_date_time;
ALTER TABLE events RENAME COLUMN price TO ticket_price;

ALTER TABLE events ADD COLUMN event_code VARCHAR(50);
ALTER TABLE events ADD COLUMN category VARCHAR(100);

UPDATE events
SET event_code = 'EVT-' || CAST(id AS VARCHAR(40))
WHERE event_code IS NULL;

UPDATE events
SET category = CASE
    WHEN LOWER(name) LIKE '%workshop%' THEN 'Workshop'
    WHEN LOWER(name) LIKE '%acoustic%' OR LOWER(name) LIKE '%music%' THEN 'Music'
    ELSE 'Conference'
END
WHERE category IS NULL;

ALTER TABLE events ALTER COLUMN event_code SET NOT NULL;
ALTER TABLE events ALTER COLUMN category SET NOT NULL;
ALTER TABLE events ADD CONSTRAINT uq_events_event_code UNIQUE (event_code);

ALTER TABLE events DROP COLUMN description;
ALTER TABLE events DROP COLUMN version;
ALTER TABLE events DROP COLUMN created_at;
ALTER TABLE events DROP COLUMN updated_at;

-- Align bookings table with assessment Booking entity
ALTER TABLE bookings RENAME COLUMN seats_booked TO number_of_tickets;
ALTER TABLE bookings RENAME COLUMN total_amount TO total_price;

ALTER TABLE bookings ADD COLUMN booking_date_time TIMESTAMP(6);

UPDATE bookings
SET booking_date_time = CAST(created_at AS TIMESTAMP(6))
WHERE booking_date_time IS NULL;

ALTER TABLE bookings ALTER COLUMN booking_date_time SET NOT NULL;

ALTER TABLE bookings DROP COLUMN booking_reference;
ALTER TABLE bookings DROP COLUMN created_at;
ALTER TABLE bookings DROP COLUMN updated_at;
