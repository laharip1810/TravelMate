-- =====================================================================
-- TravelMate India Edition - create the PostgreSQL database and user (local install).
-- Run once as the "postgres" superuser, e.g. in PowerShell:
--   psql -U postgres -f database\create_database.sql
-- Tables and seed data are created automatically by Flyway when the backend starts.
-- If you change the password here, change DB_PASSWORD in your .env too.
-- =====================================================================
CREATE ROLE travelmate WITH LOGIN PASSWORD 'travelmate';
CREATE DATABASE travelmate OWNER travelmate ENCODING 'UTF8' TEMPLATE template0;
GRANT ALL PRIVILEGES ON DATABASE travelmate TO travelmate;
