#!/usr/bin/env bash
# Run on the VM after every start or resume. The VM has no systemd, so nothing else starts Docker.
set -euo pipefail

if ! docker info >/dev/null 2>&1; then
  nohup dockerd >/var/log/dockerd.log 2>&1 &
  for _ in $(seq 1 30); do
    docker info >/dev/null 2>&1 && break
    sleep 2
  done
fi

cd /opt/devclimb
[ -f active ] && docker compose up -d
echo "egress ip: $(curl -s -m 8 https://api.ipify.org)"
