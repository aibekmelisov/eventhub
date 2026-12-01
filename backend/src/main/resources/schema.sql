CREATE TABLE IF NOT EXISTS users (
  id TEXT PRIMARY KEY,
  name TEXT NOT NULL,
  email TEXT NOT NULL UNIQUE,
  password_hash TEXT NOT NULL,
  role TEXT NOT NULL CHECK (role IN ('CUSTOMER', 'ORGANIZER', 'ADMIN')),
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS venues (
  id TEXT PRIMARY KEY,
  name TEXT NOT NULL,
  city TEXT NOT NULL,
  address TEXT NOT NULL,
  timezone TEXT NOT NULL,
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS seating_zones (
  id TEXT PRIMARY KEY,
  venue_id TEXT NOT NULL REFERENCES venues (id) ON DELETE RESTRICT,
  name TEXT NOT NULL,
  sort_order INTEGER NOT NULL DEFAULT 0,
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS seats (
  id TEXT PRIMARY KEY,
  venue_id TEXT NOT NULL REFERENCES venues (id) ON DELETE RESTRICT,
  zone_id TEXT NOT NULL REFERENCES seating_zones (id) ON DELETE RESTRICT,
  row_label TEXT NOT NULL,
  seat_number INTEGER NOT NULL,
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL,
  UNIQUE (venue_id, row_label, seat_number)
);

CREATE TABLE IF NOT EXISTS events (
  id TEXT PRIMARY KEY,
  organizer_id TEXT NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
  title TEXT NOT NULL,
  category TEXT NOT NULL CHECK (category IN ('CONCERT', 'THEATRE', 'OTHER')),
  description TEXT,
  image_url TEXT,
  is_published INTEGER NOT NULL DEFAULT 0,
  hidden_by_admin INTEGER NOT NULL DEFAULT 0,
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS performances (
  id TEXT PRIMARY KEY,
  event_id TEXT NOT NULL REFERENCES events (id) ON DELETE RESTRICT,
  venue_id TEXT NOT NULL REFERENCES venues (id) ON DELETE RESTRICT,
  starts_at TEXT NOT NULL,
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS zone_prices (
  performance_id TEXT NOT NULL REFERENCES performances (id) ON DELETE RESTRICT,
  zone_id TEXT NOT NULL REFERENCES seating_zones (id) ON DELETE RESTRICT,
  price_cents INTEGER NOT NULL CHECK (price_cents >= 0),
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL,
  PRIMARY KEY (performance_id, zone_id)
);

CREATE TABLE IF NOT EXISTS bookings (
  id TEXT PRIMARY KEY,
  reference TEXT NOT NULL UNIQUE,
  customer_id TEXT NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
  performance_id TEXT NOT NULL REFERENCES performances (id) ON DELETE RESTRICT,
  status TEXT NOT NULL CHECK (status IN ('CONFIRMED', 'CANCELLED')),
  total_cents INTEGER NOT NULL CHECK (total_cents >= 0),
  cancelled_at TEXT,
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS tickets (
  id TEXT PRIMARY KEY,
  booking_id TEXT NOT NULL REFERENCES bookings (id) ON DELETE RESTRICT,
  performance_id TEXT NOT NULL REFERENCES performances (id) ON DELETE RESTRICT,
  seat_id TEXT NOT NULL REFERENCES seats (id) ON DELETE RESTRICT,
  price_cents INTEGER NOT NULL CHECK (price_cents >= 0),
  status TEXT NOT NULL CHECK (status IN ('ACTIVE', 'CANCELLED')),
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_active_ticket_per_seat
  ON tickets (performance_id, seat_id) WHERE status = 'ACTIVE';

CREATE INDEX IF NOT EXISTS ix_performances_starts_at ON performances (starts_at);
CREATE INDEX IF NOT EXISTS ix_performances_venue ON performances (venue_id);
CREATE INDEX IF NOT EXISTS ix_events_visibility ON events (is_published, hidden_by_admin);
CREATE INDEX IF NOT EXISTS ix_bookings_customer ON bookings (customer_id, created_at);
CREATE INDEX IF NOT EXISTS ix_tickets_booking ON tickets (booking_id);
