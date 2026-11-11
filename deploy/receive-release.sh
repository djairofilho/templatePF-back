#!/usr/bin/env bash
set -euo pipefail

cd /opt/templatepf
exec 9>.deploy.lock
flock -w 90 9

candidate=$(mktemp .app.XXXXXX)
trap 'rm -f -- "$candidate"' EXIT
cat > "$candidate"
test -s "$candidate"
chmod 0644 "$candidate"

if [[ -f app.jar ]]; then
    ln -f app.jar previous.jar
fi
mv -f -- "$candidate" app.jar

if sudo -n /usr/bin/systemctl restart templatepf-back.service; then
    for ((attempt = 0; attempt < 45; attempt++)); do
        status=$(curl --silent --max-time 2 --output /dev/null --write-out '%{http_code}' \
            http://127.0.0.1:8080/avaliacoes) || status=000
        if [[ "$status" == 401 ]]; then
            echo "API is ready and requires authentication."
            exit 0
        fi
        sleep 2
    done
fi

echo "API did not become ready. Restoring the previous release if available." >&2
if [[ -f previous.jar ]]; then
    mv -f -- previous.jar app.jar
    sudo -n /usr/bin/systemctl restart templatepf-back.service
else
    sudo -n /usr/bin/systemctl stop templatepf-back.service
    rm -f -- app.jar
fi
exit 1
