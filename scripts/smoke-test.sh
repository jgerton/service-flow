#!/usr/bin/env bash
set -euo pipefail

base_url="${SERVICEFLOW_BASE_URL:-http://localhost:8080}"
base_url="${base_url%/}"
email="${SERVICEFLOW_EMAIL:-dispatcher@serviceflow.local}"
password="${SERVICEFLOW_PASSWORD:-serviceflow-demo}"

require_command() {
  if ! command -v "$1" >/dev/null 2>&1; then
    echo "Required command is not installed: $1" >&2
    exit 2
  fi
}

require_command curl
require_command jq

echo "Checking readiness at ${base_url}"
health_response="$(curl --fail --silent --show-error \
  "${base_url}/actuator/health/readiness")"
jq --exit-status '.status == "UP"' <<<"${health_response}" >/dev/null

echo "Logging in as ${email}"
login_response="$(curl --fail --silent --show-error \
  --request POST "${base_url}/api/v1/auth/login" \
  --header 'Content-Type: application/json' \
  --data "$(jq --null-input --compact-output \
    --arg email "${email}" --arg password "${password}" \
    '{email: $email, password: $password}')")"
access_token="$(jq --exit-status --raw-output \
  'select(.tokenType == "Bearer") | .accessToken | select(length > 20)' \
  <<<"${login_response}")"

echo "Checking protected current-user endpoint"
current_user_response="$(curl --fail --silent --show-error \
  "${base_url}/api/v1/auth/me" \
  --header "Authorization: Bearer ${access_token}")"
jq --exit-status --arg email "${email}" \
  '.email == $email and (.role | type == "string")' \
  <<<"${current_user_response}" >/dev/null

echo "Smoke test passed for ${base_url} as $(jq --raw-output '.role' <<<"${current_user_response}")"
