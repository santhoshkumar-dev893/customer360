#!/usr/bin/env bash
# Builds and runs the engine on http://localhost:8080 using secrets from backend/.env
set -euo pipefail
cd "$(dirname "$0")"
[ -f .env ] || { echo "Create backend/.env from .env.example first"; exit 1; }
set -a; . ./.env; set +a
mvn -q -B -DskipTests package
exec java -jar target/customer-360-api.jar
