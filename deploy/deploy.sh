#!/usr/bin/env bash
#
# Deploy entrypoint invoked over SSH by GitHub Actions:
#
#     deploy.sh <service> <image-ref>
#
# e.g. deploy.sh api ghcr.io/elevate-youth-mentoring-inc/elevate-api:sha-abc1234
#
# Rolls the requested service onto a new image and waits for it to come back
# healthy. If it doesn't, the previous image is restored so a bad build never
# leaves the site down.

set -euo pipefail

STACK_DIR=/opt/elevate
COMPOSE_FILE="$STACK_DIR/docker-compose.prod.yml"
ENV_FILE="$STACK_DIR/.env"
IMAGE_STATE="$STACK_DIR/images.env"

SERVICE="${1:?usage: deploy.sh <service> <image-ref>}"
IMAGE="${2:?usage: deploy.sh <service> <image-ref>}"

case "$SERVICE" in
	api)  VAR=API_IMAGE ;;
	web)  VAR=WEB_IMAGE ;;
	*)    echo "unknown service: $SERVICE (expected 'api' or 'web')" >&2; exit 2 ;;
esac

log() { echo "[deploy] $*"; }

cd "$STACK_DIR"

# NOTE: docker-compose.prod.yml, the Caddyfile and this script are uploaded by
# the GitHub Actions deploy job before it runs. The VPS holds no GitHub
# credential and never builds from source.

touch "$IMAGE_STATE"
PREVIOUS="$(grep -E "^${VAR}=" "$IMAGE_STATE" | tail -1 | cut -d= -f2- || true)"

compose() {
	docker compose --env-file "$ENV_FILE" --env-file "$IMAGE_STATE" -f "$COMPOSE_FILE" "$@"
}

write_image() {
	local value="$1"
	grep -vE "^${VAR}=" "$IMAGE_STATE" > "$IMAGE_STATE.tmp" || true
	echo "${VAR}=${value}" >> "$IMAGE_STATE.tmp"
	mv "$IMAGE_STATE.tmp" "$IMAGE_STATE"
}

log "target $SERVICE -> $IMAGE (previous: ${PREVIOUS:-none})"
write_image "$IMAGE"

log "pulling image"
compose pull "$SERVICE"

log "starting $SERVICE"
compose up -d --no-deps "$SERVICE"

# Bring up (or refresh) the supporting services and the proxy. This is a no-op
# when they're already running with the current config.
compose up -d --no-deps caddy postgres redis minio >/dev/null

log "waiting for health"
DEADLINE=$(( SECONDS + 300 ))
HEALTHY=0
while (( SECONDS < DEADLINE )); do
	CID="$(compose ps -q "$SERVICE")"
	if [[ -z "$CID" ]]; then
		sleep 5
		continue
	fi
	STATUS="$(docker inspect -f '{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}' "$CID")"
	case "$STATUS" in
		healthy|running) HEALTHY=1; break ;;
		exited|dead)     break ;;
	esac
	sleep 5
done

if (( HEALTHY != 1 )); then
	log "ERROR: $SERVICE did not become healthy"
	compose logs --tail 80 "$SERVICE" || true
	if [[ -n "$PREVIOUS" ]]; then
		log "rolling back to $PREVIOUS"
		write_image "$PREVIOUS"
		compose up -d --no-deps "$SERVICE"
	fi
	exit 1
fi

log "$SERVICE is healthy"
docker image prune -f --filter "until=168h" >/dev/null 2>&1 || true
log "done"
