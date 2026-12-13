#!/usr/bin/env bash
# TravelMate setup for macOS/Linux
set -e
cd "$(dirname "$0")/.."
[ -f .env ] || { cp .env.example .env; echo "Created .env"; }
[ -f frontend/.env ] || cp frontend/.env.example frontend/.env
(cd frontend && npm install)
echo "Setup complete. Create the database once: sudo -u postgres psql -f database/create_database.sql"
echo "Then start the API: (cd backend && ./mvnw spring-boot:run) and the web app: (cd frontend && npm run dev)"
