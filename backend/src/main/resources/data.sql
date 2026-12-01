-- Начальные данные EventHub (раздел 9 технического дизайна).
-- Выполняется при каждом старте после schema.sql. Все вставки через INSERT OR IGNORE
-- с фиксированными id, поэтому повторный запуск ничего не дублирует и не меняет.
-- Пароли учётных записей записаны в README; здесь только BCrypt-хеши (cost 12).
-- Время хранится в UTC; в комментариях — местное время зала.

-- Учётные записи
INSERT OR IGNORE INTO users (id, name, email, password_hash, role, created_at, updated_at) VALUES
  ('a0000000-0000-4000-8000-000000000001', 'Administrator', 'admin@example.com',
   '$2a$12$rvAt.hYK9OM39/kDn9EXqeCiY.bF2jNLP0veyoGfb/6WbXQGAkg6u', 'ADMIN', '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'),
  ('a0000000-0000-4000-8000-000000000002', 'Demo Organizer', 'organizer@example.com',
   '$2a$12$vDsmGJ130LkMU5cH/fTm5eSDEV4Q2Y/hYZFYMlPdAfUYuqu0OvLYG', 'ORGANIZER', '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'),
  ('a0000000-0000-4000-8000-000000000003', 'Demo Customer', 'customer@example.com',
   '$2a$12$jQ6XxTuJRpO.LaSst8.lkOtCxQXcjTsQ.EoHYvJOyDrxjRSsllyrS', 'CUSTOMER', '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z');

-- Залы
INSERT OR IGNORE INTO venues (id, name, city, address, timezone, created_at, updated_at) VALUES
  ('b0000000-0000-4000-8000-000000000001', 'Ala-Too Concert Hall', 'Bishkek', '12 Chuy Avenue', 'Asia/Bishkek', '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'),
  ('b0000000-0000-4000-8000-000000000002', 'Almaty Arts Theatre', 'Almaty', '45 Abay Avenue', 'Asia/Almaty', '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z');

-- Зоны залов
INSERT OR IGNORE INTO seating_zones (id, venue_id, name, sort_order, created_at, updated_at) VALUES
  ('c1000000-0000-4000-8000-000000000001', 'b0000000-0000-4000-8000-000000000001', 'Stalls', 1, '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'),
  ('c1000000-0000-4000-8000-000000000002', 'b0000000-0000-4000-8000-000000000001', 'Balcony', 2, '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'),
  ('c2000000-0000-4000-8000-000000000001', 'b0000000-0000-4000-8000-000000000002', 'Stalls', 1, '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'),
  ('c2000000-0000-4000-8000-000000000002', 'b0000000-0000-4000-8000-000000000002', 'Balcony', 2, '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z');

-- Места. Каждый запрос строит сетку «ряды × номера» одной зоны.
-- id места: префикс зала (d1/d2) + номер ряда * 100 + номер места, например A12 в Ala-Too — d1000000-…-000000000112.

-- Ala-Too Concert Hall, Stalls: ряды A–H, места 1–12 (96 мест)
WITH RECURSIVE
  seat_numbers(n) AS (SELECT 1 UNION ALL SELECT n + 1 FROM seat_numbers WHERE n < 12),
  seat_rows(idx, label) AS (VALUES (1, 'A'), (2, 'B'), (3, 'C'), (4, 'D'), (5, 'E'), (6, 'F'), (7, 'G'), (8, 'H'))
INSERT OR IGNORE INTO seats (id, venue_id, zone_id, row_label, seat_number, created_at, updated_at)
SELECT printf('d1000000-0000-4000-8000-%012d', seat_rows.idx * 100 + seat_numbers.n),
       'b0000000-0000-4000-8000-000000000001', 'c1000000-0000-4000-8000-000000000001',
       seat_rows.label, seat_numbers.n, '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'
FROM seat_rows CROSS JOIN seat_numbers;

-- Ala-Too Concert Hall, Balcony: ряды J–K, места 1–10 (20 мест)
WITH RECURSIVE
  seat_numbers(n) AS (SELECT 1 UNION ALL SELECT n + 1 FROM seat_numbers WHERE n < 10),
  seat_rows(idx, label) AS (VALUES (9, 'J'), (10, 'K'))
INSERT OR IGNORE INTO seats (id, venue_id, zone_id, row_label, seat_number, created_at, updated_at)
SELECT printf('d1000000-0000-4000-8000-%012d', seat_rows.idx * 100 + seat_numbers.n),
       'b0000000-0000-4000-8000-000000000001', 'c1000000-0000-4000-8000-000000000002',
       seat_rows.label, seat_numbers.n, '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'
FROM seat_rows CROSS JOIN seat_numbers;

-- Almaty Arts Theatre, Stalls: ряды A–F, места 1–10 (60 мест)
WITH RECURSIVE
  seat_numbers(n) AS (SELECT 1 UNION ALL SELECT n + 1 FROM seat_numbers WHERE n < 10),
  seat_rows(idx, label) AS (VALUES (1, 'A'), (2, 'B'), (3, 'C'), (4, 'D'), (5, 'E'), (6, 'F'))
INSERT OR IGNORE INTO seats (id, venue_id, zone_id, row_label, seat_number, created_at, updated_at)
SELECT printf('d2000000-0000-4000-8000-%012d', seat_rows.idx * 100 + seat_numbers.n),
       'b0000000-0000-4000-8000-000000000002', 'c2000000-0000-4000-8000-000000000001',
       seat_rows.label, seat_numbers.n, '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'
FROM seat_rows CROSS JOIN seat_numbers;

-- Almaty Arts Theatre, Balcony: ряды G–H, места 1–8 (16 мест)
WITH RECURSIVE
  seat_numbers(n) AS (SELECT 1 UNION ALL SELECT n + 1 FROM seat_numbers WHERE n < 8),
  seat_rows(idx, label) AS (VALUES (7, 'G'), (8, 'H'))
INSERT OR IGNORE INTO seats (id, venue_id, zone_id, row_label, seat_number, created_at, updated_at)
SELECT printf('d2000000-0000-4000-8000-%012d', seat_rows.idx * 100 + seat_numbers.n),
       'b0000000-0000-4000-8000-000000000002', 'c2000000-0000-4000-8000-000000000002',
       seat_rows.label, seat_numbers.n, '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'
FROM seat_rows CROSS JOIN seat_numbers;

-- События организатора: по одному на каждую категорию, все опубликованы
INSERT OR IGNORE INTO events (id, organizer_id, title, category, description, image_url, is_published, hidden_by_admin, created_at, updated_at) VALUES
  ('e0000000-0000-4000-8000-000000000001', 'a0000000-0000-4000-8000-000000000002', 'Winter Symphony Night', 'CONCERT',
   'An evening of classical music by the city symphony orchestra.', NULL, 1, 0, '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'),
  ('e0000000-0000-4000-8000-000000000002', 'a0000000-0000-4000-8000-000000000002', 'The Seagull', 'THEATRE',
   'Anton Chekhov''s classic play in four acts.', NULL, 1, 0, '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'),
  ('e0000000-0000-4000-8000-000000000003', 'a0000000-0000-4000-8000-000000000002', 'Stand-up Comedy Evening', 'OTHER',
   'Local comedians try out new material.', NULL, 1, 0, '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z');

-- Показы: декабрь 2026 – январь 2027. Bishkek = UTC+6, Almaty = UTC+5.
INSERT OR IGNORE INTO performances (id, event_id, venue_id, starts_at, created_at, updated_at) VALUES
  -- Winter Symphony Night: пятница и суббота в одном зале (сценарий A: одно место продаётся на оба дня)
  ('f0000000-0000-4000-8000-000000000101', 'e0000000-0000-4000-8000-000000000001', 'b0000000-0000-4000-8000-000000000001',
   '2026-12-11T13:00:00Z', '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'), -- пт 11.12, 19:00 Bishkek
  ('f0000000-0000-4000-8000-000000000102', 'e0000000-0000-4000-8000-000000000001', 'b0000000-0000-4000-8000-000000000001',
   '2026-12-12T13:00:00Z', '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'), -- сб 12.12, 19:00 Bishkek
  -- The Seagull
  ('f0000000-0000-4000-8000-000000000201', 'e0000000-0000-4000-8000-000000000002', 'b0000000-0000-4000-8000-000000000002',
   '2026-12-19T13:00:00Z', '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'), -- сб 19.12, 18:00 Almaty
  ('f0000000-0000-4000-8000-000000000202', 'e0000000-0000-4000-8000-000000000002', 'b0000000-0000-4000-8000-000000000002',
   '2027-01-10T13:00:00Z', '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'), -- вс 10.01, 18:00 Almaty
  -- Stand-up Comedy Evening: показы в разных залах
  ('f0000000-0000-4000-8000-000000000301', 'e0000000-0000-4000-8000-000000000003', 'b0000000-0000-4000-8000-000000000001',
   '2026-12-30T12:00:00Z', '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'), -- ср 30.12, 18:00 Bishkek
  ('f0000000-0000-4000-8000-000000000302', 'e0000000-0000-4000-8000-000000000003', 'b0000000-0000-4000-8000-000000000002',
   '2027-01-23T14:00:00Z', '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'); -- сб 23.01, 19:00 Almaty

-- Цены в евроцентах: у каждого показа заданы цены всех зон его зала (условие публикации, раздел 6)
INSERT OR IGNORE INTO zone_prices (performance_id, zone_id, price_cents, created_at, updated_at) VALUES
  ('f0000000-0000-4000-8000-000000000101', 'c1000000-0000-4000-8000-000000000001', 3500, '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'),
  ('f0000000-0000-4000-8000-000000000101', 'c1000000-0000-4000-8000-000000000002', 2000, '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'),
  ('f0000000-0000-4000-8000-000000000102', 'c1000000-0000-4000-8000-000000000001', 4000, '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'),
  ('f0000000-0000-4000-8000-000000000102', 'c1000000-0000-4000-8000-000000000002', 2500, '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'),
  ('f0000000-0000-4000-8000-000000000201', 'c2000000-0000-4000-8000-000000000001', 3000, '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'),
  ('f0000000-0000-4000-8000-000000000201', 'c2000000-0000-4000-8000-000000000002', 1800, '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'),
  ('f0000000-0000-4000-8000-000000000202', 'c2000000-0000-4000-8000-000000000001', 3000, '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'),
  ('f0000000-0000-4000-8000-000000000202', 'c2000000-0000-4000-8000-000000000002', 1800, '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'),
  ('f0000000-0000-4000-8000-000000000301', 'c1000000-0000-4000-8000-000000000001', 2500, '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'),
  ('f0000000-0000-4000-8000-000000000301', 'c1000000-0000-4000-8000-000000000002', 1500, '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'),
  ('f0000000-0000-4000-8000-000000000302', 'c2000000-0000-4000-8000-000000000001', 2500, '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'),
  ('f0000000-0000-4000-8000-000000000302', 'c2000000-0000-4000-8000-000000000002', 1500, '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z');
