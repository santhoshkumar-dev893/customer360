#!/usr/bin/env bash
# Builds and runs the engine on http://localhost:8080 using secrets from backend/.env
set -euo pipefail
cd "$(dirname "$0")"
[ -f .env ] || { echo "Create backend/.env from .env.example first"; exit 1; }
set -a; . ./.env; set +a
# Local development: requests from this machine without a Zoho token act as an admin of C360_DEV_ORG,
# using the refresh token in .env. Never use these settings on Catalyst.
export C360_DEV_MODE=true
: "${C360_DEV_ORG:?Add C360_DEV_ORG=<your CRM org id> to backend/.env}"
export C360_ALLOWED_ORIGINS="${C360_ALLOWED_ORIGINS:-https://*.zoho.in,https://*.zohoplatform.com,http://127.0.0.1:5000}"
mvn -q -B -DskipTests package
exec java -jar target/customer-360-api.jar
