#!/usr/bin/env bash
set -euo pipefail

read -r digest
read -r pull_token
if [[ ! "$digest" =~ ^sha256:[0-9a-f]{64}$ || -z "$pull_token" ]]; then
    echo "Expected an image digest and Docker Hub pull token." >&2
    exit 2
fi

exec 9>/run/lock/templatepf-deploy.lock
flock -w 90 9

dockerhub_username=$(cat /etc/templatepf-dockerhub-user)
release="docker.io/$dockerhub_username/templatepf-back@$digest"
auth_dir=$(mktemp -d)
trap 'rm -rf -- "$auth_dir"' EXIT
printf '%s\n' "$pull_token" | docker --config "$auth_dir" login --username "$dockerhub_username" --password-stdin
unset pull_token
docker --config "$auth_dir" pull "$release"
docker --config "$auth_dir" logout

container=templatepf-back
legacy_service=templatepf-back.service
app_user="$(id -u templatepf):$(id -g templatepf)"
state_dir=/var/lib/templatepf
db_env=/etc/templatepf-postgres.env

if [[ ! -s "$db_env" ]] ||
    ! docker exec templatepf-postgres pg_isready -h 127.0.0.1 -U templatepf -d templatepf >/dev/null; then
    echo "PostgreSQL is unavailable. Run deploy/provision-postgres.sh on the VM." >&2
    exit 1
fi

start_image() {
    docker run --detach --name "$container" --restart unless-stopped --stop-timeout 30 \
        --network templatepf-data --publish 127.0.0.1:8080:8080 \
        --env-file /etc/templatepf-back.env --env-file "$db_env" \
        --user "$app_user" --cap-drop ALL --security-opt no-new-privileges=true \
        --read-only --tmpfs /tmp:rw,nosuid,nodev,mode=1777 \
        --mount "type=bind,source=$state_dir,target=$state_dir" \
        --log-opt max-size=10m --log-opt max-file=3 "$1"
}

wait_for_api() {
    for ((attempt = 0; attempt < 45; attempt++)); do
        status=$(curl --silent --max-time 2 --output /dev/null --write-out '%{http_code}' \
            http://127.0.0.1:8080/evento) || status=000
        if [[ "$status" == 401 ]]; then
            return 0
        fi
        sleep 2
    done
    return 1
}

previous=$(docker container inspect --format '{{.Config.Image}}' "$container" 2>/dev/null || true)
legacy_active=false
if [[ -n "$previous" ]]; then
    docker stop "$container"
    docker rm "$container"
elif systemctl is-active --quiet "$legacy_service"; then
    legacy_active=true
    systemctl stop "$legacy_service"
fi

if start_image "$release" && wait_for_api; then
    if systemctl is-enabled --quiet "$legacy_service"; then
        systemctl disable "$legacy_service"
    fi
    echo "API is ready and requires authentication."
    exit 0
fi

echo "API did not become ready. Restoring the previous release." >&2
if docker container inspect "$container" >/dev/null 2>&1; then
    docker logs --tail 25 "$container" >&2 || true
    docker rm --force "$container"
fi
if [[ -n "$previous" ]]; then
    start_image "$previous"
elif [[ "$legacy_active" == true ]]; then
    systemctl start "$legacy_service"
fi
exit 1
