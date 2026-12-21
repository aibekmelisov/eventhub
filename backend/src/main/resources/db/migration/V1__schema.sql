-- Схема EventHub под PostgreSQL (раздел 4 технического дизайна).
-- Применённую миграцию не менять: Flyway сверяет контрольную сумму. Любая правка схемы — новый файл V3__….sql.

CREATE TABLE users (
  id uuid PRIMARY KEY,
  name text NOT NULL,
  email text NOT NULL UNIQUE,
  password_hash text NOT NULL,
  role text NOT NULL CHECK (role IN ('CUSTOMER', 'ORGANIZER', 'ADMIN')),
  created_at timestamptz NOT NULL,
  updated_at timestamptz NOT NULL
);

CREATE TABLE venues (
  id uuid PRIMARY KEY,
  name text NOT NULL,
  city text NOT NULL,
  address text NOT NULL,
  timezone text NOT NULL,
  created_at timestamptz NOT NULL,
  updated_at timestamptz NOT NULL
);

CREATE TABLE seating_zones (
  id uuid PRIMARY KEY,
  venue_id uuid NOT NULL REFERENCES venues (id) ON DELETE RESTRICT,
  name text NOT NULL,
  sort_order integer NOT NULL DEFAULT 0,
  created_at timestamptz NOT NULL,
  updated_at timestamptz NOT NULL
);

CREATE TABLE seats (
  id uuid PRIMARY KEY,
  venue_id uuid NOT NULL REFERENCES venues (id) ON DELETE RESTRICT,
  zone_id uuid NOT NULL REFERENCES seating_zones (id) ON DELETE RESTRICT,
  row_label text NOT NULL,
  seat_number integer NOT NULL,
  created_at timestamptz NOT NULL,
  updated_at timestamptz NOT NULL,
  UNIQUE (venue_id, row_label, seat_number)
);

CREATE TABLE events (
  id uuid PRIMARY KEY,
  organizer_id uuid NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
  title text NOT NULL,
  category text NOT NULL CHECK (category IN ('CONCERT', 'THEATRE', 'OTHER')),
  description text,
  image_url text,
  is_published boolean NOT NULL DEFAULT false,
  hidden_by_admin boolean NOT NULL DEFAULT false,
  created_at timestamptz NOT NULL,
  updated_at timestamptz NOT NULL
);

CREATE TABLE performances (
  id uuid PRIMARY KEY,
  event_id uuid NOT NULL REFERENCES events (id) ON DELETE RESTRICT,
  venue_id uuid NOT NULL REFERENCES venues (id) ON DELETE RESTRICT,
  starts_at timestamptz NOT NULL,
  created_at timestamptz NOT NULL,
  updated_at timestamptz NOT NULL
);

CREATE TABLE zone_prices (
  performance_id uuid NOT NULL REFERENCES performances (id) ON DELETE RESTRICT,
  zone_id uuid NOT NULL REFERENCES seating_zones (id) ON DELETE RESTRICT,
  price_cents integer NOT NULL CHECK (price_cents >= 0),
  created_at timestamptz NOT NULL,
  updated_at timestamptz NOT NULL,
  PRIMARY KEY (performance_id, zone_id)
);

CREATE TABLE bookings (
  id uuid PRIMARY KEY,
  reference text NOT NULL UNIQUE,
  customer_id uuid NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
  performance_id uuid NOT NULL REFERENCES performances (id) ON DELETE RESTRICT,
  status text NOT NULL CHECK (status IN ('CONFIRMED', 'CANCELLED')),
  total_cents integer NOT NULL CHECK (total_cents >= 0),
  cancelled_at timestamptz,
  created_at timestamptz NOT NULL,
  updated_at timestamptz NOT NULL
);

CREATE TABLE tickets (
  id uuid PRIMARY KEY,
  booking_id uuid NOT NULL REFERENCES bookings (id) ON DELETE RESTRICT,
  performance_id uuid NOT NULL REFERENCES performances (id) ON DELETE RESTRICT,
  seat_id uuid NOT NULL REFERENCES seats (id) ON DELETE RESTRICT,
  price_cents integer NOT NULL CHECK (price_cents >= 0),
  status text NOT NULL CHECK (status IN ('ACTIVE', 'CANCELLED')),
  created_at timestamptz NOT NULL,
  updated_at timestamptz NOT NULL
);

-- Главная страховка от двойной продажи: на место и показ — не больше одного активного билета.
-- Отменённые билеты в частичный индекс не входят, поэтому место можно продать снова.
CREATE UNIQUE INDEX uq_active_ticket_per_seat
  ON tickets (performance_id, seat_id) WHERE status = 'ACTIVE';

CREATE INDEX ix_performances_starts_at ON performances (starts_at);
CREATE INDEX ix_performances_venue ON performances (venue_id);
CREATE INDEX ix_events_visibility ON events (is_published, hidden_by_admin);
CREATE INDEX ix_bookings_customer ON bookings (customer_id, created_at);
CREATE INDEX ix_tickets_booking ON tickets (booking_id);
