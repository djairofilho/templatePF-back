#!/usr/bin/env bash
set -euo pipefail

if [[ $# -ne 5 ]]; then
    echo "Usage: $0 API_HOST FRONT_ORIGIN AUTH0_DOMAIN DEPLOY_PUBLIC_KEY DOCKERHUB_USERNAME" >&2
    exit 2
fi

api_host=$1
front_origin=$2
auth0_domain=$3
ssh-keygen -l -f "$4" > /dev/null
deploy_public_key=$(cat "$4")
dockerhub_username=$5
[[ "$dockerhub_username" =~ ^[a-z0-9][a-z0-9_-]*$ ]]
cd -- "$(dirname -- "$0")"

apt-get update
packages=(caddy curl openssl)
if ! command -v docker >/dev/null; then
    packages+=(docker.io)
fi
DEBIAN_FRONTEND=noninteractive apt-get install -y "${packages[@]}"
systemctl enable --now docker
bash provision-postgres.sh

id templatepf >/dev/null 2>&1 || useradd --system --user-group --no-create-home --shell /usr/sbin/nologin templatepf
id templatepf-deploy >/dev/null 2>&1 || useradd --system --user-group --no-create-home --home-dir /opt/templatepf --shell /bin/bash templatepf-deploy
install -d -m 0755 -o templatepf-deploy -g templatepf-deploy /opt/templatepf
install -d -m 0750 -o templatepf -g templatepf /var/lib/templatepf
install -m 0755 deploy-image.sh /usr/local/sbin/templatepf-deploy-image

printf 'AUTH0_DOMAIN=%s\nAPP_CORS_ALLOWED_ORIGINS=%s\n' "$auth0_domain" "$front_origin" > /etc/templatepf-back.env
printf '%s\n' "$dockerhub_username" > /etc/templatepf-dockerhub-user
printf '%s\n' 'templatepf-deploy ALL=(root) NOPASSWD: /usr/local/sbin/templatepf-deploy-image ""' > /etc/sudoers.d/templatepf-deploy
chmod 0440 /etc/sudoers.d/templatepf-deploy
visudo -cf /etc/sudoers.d/templatepf-deploy

install -d -m 0755 /etc/ssh/authorized_keys
printf 'restrict,command="/usr/bin/sudo -n /usr/local/sbin/templatepf-deploy-image" %s\n' "$deploy_public_key" > /etc/ssh/authorized_keys/templatepf-deploy
chmod 0644 /etc/ssh/authorized_keys/templatepf-deploy
cat > /etc/ssh/sshd_config.d/70-templatepf-deploy.conf <<'EOF'
Match User templatepf-deploy
    AuthorizedKeysFile /etc/ssh/authorized_keys/%u
    AuthenticationMethods publickey
    PasswordAuthentication no
    KbdInteractiveAuthentication no
Match all
EOF
sshd -t
systemctl reload ssh

cat > /etc/caddy/Caddyfile <<EOF
$api_host {
    reverse_proxy 127.0.0.1:8080
}
EOF
caddy validate --config /etc/caddy/Caddyfile --adapter caddyfile
systemctl enable --now caddy
systemctl reload caddy
