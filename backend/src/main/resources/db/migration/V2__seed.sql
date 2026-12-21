-- Залы, зоны и места — начальные данные для любого окружения, в том числе боевого.
-- Учётных записей и событий здесь нет намеренно: администратора создаёт приложение из APP_ADMIN_PASSWORD,
-- а учебные аккаунты и события лежат в db/dev и применяются только в профиле dev и в тестах.
-- Время хранится в UTC.

-- Залы
INSERT INTO venues (id, name, city, address, timezone, created_at, updated_at) VALUES
  ('b0000000-0000-4000-8000-000000000001', 'Ala-Too Concert Hall', 'Bishkek', '12 Chuy Avenue', 'Asia/Bishkek', '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'),
  ('b0000000-0000-4000-8000-000000000002', 'Almaty Arts Theatre', 'Almaty', '45 Abay Avenue', 'Asia/Almaty', '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z');

-- Зоны залов
INSERT INTO seating_zones (id, venue_id, name, sort_order, created_at, updated_at) VALUES
  ('c1000000-0000-4000-8000-000000000001', 'b0000000-0000-4000-8000-000000000001', 'Stalls', 1, '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'),
  ('c1000000-0000-4000-8000-000000000002', 'b0000000-0000-4000-8000-000000000001', 'Balcony', 2, '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'),
  ('c2000000-0000-4000-8000-000000000001', 'b0000000-0000-4000-8000-000000000002', 'Stalls', 1, '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z'),
  ('c2000000-0000-4000-8000-000000000002', 'b0000000-0000-4000-8000-000000000002', 'Balcony', 2, '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z');

-- Места. Каждый запрос строит сетку «ряды × номера» одной зоны.
-- id места: префикс зала (d1/d2) + номер ряда * 100 + номер места, например A12 в Ala-Too — d1000000-…-000000000112.

-- Ala-Too Concert Hall, Stalls: ряды A–H, места 1–12 (96 мест)
INSERT INTO seats (id, venue_id, zone_id, row_label, seat_number, created_at, updated_at)
SELECT ('d1000000-0000-4000-8000-' || lpad((r.idx * 100 + n)::text, 12, '0'))::uuid,
       'b0000000-0000-4000-8000-000000000001'::uuid, 'c1000000-0000-4000-8000-000000000001'::uuid,
       r.label, n, '2026-12-01T00:00:00Z'::timestamptz, '2026-12-01T00:00:00Z'::timestamptz
FROM (VALUES (1, 'A'), (2, 'B'), (3, 'C'), (4, 'D'), (5, 'E'), (6, 'F'), (7, 'G'), (8, 'H')) AS r (idx, label) CROSS JOIN generate_series(1, 12) AS n;

-- Ala-Too Concert Hall, Balcony: ряды J–K, места 1–10 (20 мест)
INSERT INTO seats (id, venue_id, zone_id, row_label, seat_number, created_at, updated_at)
SELECT ('d1000000-0000-4000-8000-' || lpad((r.idx * 100 + n)::text, 12, '0'))::uuid,
       'b0000000-0000-4000-8000-000000000001'::uuid, 'c1000000-0000-4000-8000-000000000002'::uuid,
       r.label, n, '2026-12-01T00:00:00Z'::timestamptz, '2026-12-01T00:00:00Z'::timestamptz
FROM (VALUES (9, 'J'), (10, 'K')) AS r (idx, label) CROSS JOIN generate_series(1, 10) AS n;

-- Almaty Arts Theatre, Stalls: ряды A–F, места 1–10 (60 мест)
INSERT INTO seats (id, venue_id, zone_id, row_label, seat_number, created_at, updated_at)
SELECT ('d2000000-0000-4000-8000-' || lpad((r.idx * 100 + n)::text, 12, '0'))::uuid,
       'b0000000-0000-4000-8000-000000000002'::uuid, 'c2000000-0000-4000-8000-000000000001'::uuid,
       r.label, n, '2026-12-01T00:00:00Z'::timestamptz, '2026-12-01T00:00:00Z'::timestamptz
FROM (VALUES (1, 'A'), (2, 'B'), (3, 'C'), (4, 'D'), (5, 'E'), (6, 'F')) AS r (idx, label) CROSS JOIN generate_series(1, 10) AS n;

-- Almaty Arts Theatre, Balcony: ряды G–H, места 1–8 (16 мест)
INSERT INTO seats (id, venue_id, zone_id, row_label, seat_number, created_at, updated_at)
SELECT ('d2000000-0000-4000-8000-' || lpad((r.idx * 100 + n)::text, 12, '0'))::uuid,
       'b0000000-0000-4000-8000-000000000002'::uuid, 'c2000000-0000-4000-8000-000000000002'::uuid,
       r.label, n, '2026-12-01T00:00:00Z'::timestamptz, '2026-12-01T00:00:00Z'::timestamptz
FROM (VALUES (7, 'G'), (8, 'H')) AS r (idx, label) CROSS JOIN generate_series(1, 8) AS n;
