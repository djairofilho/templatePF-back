#!/usr/bin/env bash
set -euo pipefail

exec 9>/run/lock/templatepf-postgres.lock
flock -w 90 9

network=templatepf-data
container=templatepf-postgres
env_file=/etc/templatepf-postgres.env

if ! docker network inspect "$network" >/dev/null 2>&1; then
    docker network create "$network" >/dev/null
fi

if [[ ! -s "$env_file" ]]; then
    if docker volume inspect "$container" >/dev/null 2>&1; then
        echo "Restore $env_file before using the existing PostgreSQL volume." >&2
        exit 1
    fi
    umask 077
    temp_env=$(mktemp /etc/.templatepf-postgres.XXXXXX)
    trap 'rm -f -- "$temp_env"' EXIT
    postgres_password=$(openssl rand -hex 32)
    printf '%s\n' 'POSTGRES_DB=templatepf' 'POSTGRES_USER=templatepf' \
        'POSTGRES_URL=jdbc:postgresql://templatepf-postgres:5432/templatepf' \
        "POSTGRES_PASSWORD=$postgres_password" > "$temp_env"
    unset postgres_password
    mv -- "$temp_env" "$env_file"
fi

if ! docker container inspect "$container" >/dev/null 2>&1; then
    docker run --detach --name "$container" --restart unless-stopped \
        --network "$network" --env-file "$env_file" \
        --mount "type=volume,source=$container,target=/var/lib/postgresql/data" \
        --log-opt max-size=10m --log-opt max-file=3 \
        postgres:17 postgres -c shared_buffers=32MB -c max_connections=30 >/dev/null
else
    docker start "$container" >/dev/null
fi

for ((attempt = 0; attempt < 30; attempt++)); do
    if docker exec "$container" pg_isready -h 127.0.0.1 -U templatepf -d templatepf >/dev/null; then
        echo "PostgreSQL is ready."
        exit 0
    fi
    sleep 2
done
echo "PostgreSQL did not become ready." >&2
exit 1
