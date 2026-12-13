-- =====================================================================
-- TravelMate India Edition - V3 reference data and demo accounts.
-- Demo passwords: admin@travelmate.com / Admin@123, others / Demo@123.
-- CHANGE OR DISABLE THESE ACCOUNTS BEFORE A PUBLIC DEPLOYMENT.
-- =====================================================================
INSERT INTO roles (name) VALUES ('ROLE_TRAVELER'), ('ROLE_ADMIN');

INSERT INTO currencies (code, name, symbol, decimals, active) VALUES
  ('INR', 'Indian Rupee', '₹', 2, TRUE),
  ('USD', 'US Dollar', '$', 2, TRUE),
  ('EUR', 'Euro', '€', 2, TRUE),
  ('GBP', 'British Pound', '£', 2, TRUE),
  ('AED', 'UAE Dirham', 'AED', 2, TRUE),
  ('SGD', 'Singapore Dollar', 'S$', 2, TRUE),
  ('THB', 'Thai Baht', '฿', 2, TRUE),
  ('NPR', 'Nepalese Rupee', 'Rs', 2, TRUE),
  ('LKR', 'Sri Lankan Rupee', 'Rs', 2, TRUE),
  ('JPY', 'Japanese Yen', '¥', 0, TRUE),
  ('AUD', 'Australian Dollar', 'A$', 2, TRUE);

-- DEMO rates (base USD). They are approximate, are labelled "demo rate" in the app,
-- and should be updated by an admin (Admin > Currency rates). Never presented as live.
INSERT INTO exchange_rates (base_currency, target_currency, rate, source, fetched_at) VALUES
  ('USD', 'USD', 1, 'IDENTITY', TIMESTAMP '2026-12-01 00:00:00'),
  ('USD', 'INR', 88.0, 'DEMO', TIMESTAMP '2026-12-01 00:00:00'),
  ('USD', 'EUR', 0.86, 'DEMO', TIMESTAMP '2026-12-01 00:00:00'),
  ('USD', 'GBP', 0.75, 'DEMO', TIMESTAMP '2026-12-01 00:00:00'),
  ('USD', 'AED', 3.6725, 'DEMO', TIMESTAMP '2026-12-01 00:00:00'),
  ('USD', 'SGD', 1.29, 'DEMO', TIMESTAMP '2026-12-01 00:00:00'),
  ('USD', 'THB', 32.5, 'DEMO', TIMESTAMP '2026-12-01 00:00:00'),
  ('USD', 'NPR', 140.8, 'DEMO', TIMESTAMP '2026-12-01 00:00:00'),
  ('USD', 'LKR', 300.0, 'DEMO', TIMESTAMP '2026-12-01 00:00:00'),
  ('USD', 'JPY', 150.0, 'DEMO', TIMESTAMP '2026-12-01 00:00:00'),
  ('USD', 'AUD', 1.52, 'DEMO', TIMESTAMP '2026-12-01 00:00:00');

INSERT INTO users (full_name, email, password_hash, home_state, enabled) VALUES
  ('TravelMate Admin', 'admin@travelmate.com', '$2a$10$hSTr9BkAJyC4TnP04df47.A0p4lDwHyeHs09pltgnsr4LjsZhnhl6', 'Telangana', TRUE),
  ('Demo Traveller', 'demo@travelmate.com', '$2a$10$ONTTmGVnGfbkFgbD49EQ6OriLYbMR/o3D64GWHAkCU9GQd8jHe43y', 'Telangana', TRUE),
  ('Priya Sharma', 'priya@travelmate.com', '$2a$10$XPsv10jMqqKwbIZ6gcQXn.O53Aif1hP/KZTE9xTxnMs./PWpjiUoW', 'Maharashtra', TRUE),
  ('Arjun Reddy', 'arjun@travelmate.com', '$2a$10$fEGuAQukGpL35VQICJcNte2V/mVrU5UOkXVRbhgGHQzPlJ7x2JGzG', 'Karnataka', TRUE),
  ('Sara Thomas', 'sara@travelmate.com', '$2a$10$YT8decXsWqveL8t8q7L6M..msriPoxKlT9MTtduYmYScbJtiM/baK', 'Kerala', TRUE);

INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u JOIN roles r ON r.name = 'ROLE_TRAVELER';
INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u JOIN roles r ON r.name = 'ROLE_ADMIN' WHERE u.email = 'admin@travelmate.com';

INSERT INTO user_preferences (user_id, travel_style, preferred_currency, interests, home_city, notifications_enabled)
SELECT u.id, v.style, 'INR', v.interests, v.city, TRUE
FROM users u JOIN (VALUES
  ('admin@travelmate.com', 'LUXURY', 'HERITAGE,FOOD', 'Hyderabad'),
  ('demo@travelmate.com', 'BALANCED', 'HERITAGE,NATURE,FOOD,ADVENTURE', 'Hyderabad'),
  ('priya@travelmate.com', 'BUDGET', 'BEACHES,FOOD,CULTURAL', 'Mumbai'),
  ('arjun@travelmate.com', 'ADVENTURE', 'ADVENTURE,NATURE,WILDLIFE', 'Bengaluru'),
  ('sara@travelmate.com', 'FAMILY', 'FAMILY,MUSEUMS,RELAXATION', 'Kochi')
) AS v(email, style, interests, city) ON u.email = v.email;
