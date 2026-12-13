-- DANGER: deletes ALL TravelMate data. Flyway recreates the schema and seed data on the next backend start.
-- Stop the backend first, then run as the "postgres" superuser:
--   psql -U postgres -f database\reset_database.sql
DROP DATABASE IF EXISTS travelmate WITH (FORCE);
CREATE DATABASE travelmate OWNER travelmate ENCODING 'UTF8' TEMPLATE template0;
