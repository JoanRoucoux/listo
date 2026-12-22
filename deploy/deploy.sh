#!/usr/bin/env bash
set -euo pipefail

TAG="${1:?tag required}"
GHCR_USER="${2:?github actor required}"
IFS= read -r GHCR_TOKEN

cd /srv/listo

exec 9> /srv/listo/.deploy.lock
flock -w 600 9 || { echo "deploy lock still held after 600 s" >&2; exit 1; }

printf '%s' "$GHCR_TOKEN" | docker login ghcr.io -u "$GHCR_USER" --password-stdin
trap 'docker logout ghcr.io > /dev/null || true' EXIT

sed -i "s|^TAG=.*|TAG=${TAG}|" .env

docker compose -f compose.prod.yaml --profile migrate pull schema listo-api
docker compose -f compose.prod.yaml --profile migrate run --rm -T schema < /dev/null
docker compose -f compose.prod.yaml up -d --wait --wait-timeout 300 postgres listo-api

docker image ls --format '{{.Repository}}:{{.Tag}}' \
  | grep -E '^ghcr\.io/joanroucoux/listo-(api|schema):' \
  | grep -vE ":${TAG}\$" \
  | xargs -r docker image rm || true
docker image prune -f
