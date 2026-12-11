#!/usr/bin/env bash
# Chạy trên VM sau mỗi lần bật hoặc đánh thức. VM không có systemd nên không có gì khác tự khởi động Docker.
set -euo pipefail

if ! docker info >/dev/null 2>&1; then
  nohup dockerd >/var/log/dockerd.log 2>&1 &
  for _ in $(seq 1 30); do
    docker info >/dev/null 2>&1 && break
    sleep 2
  done
fi

cd /opt/devclimb
# Chỉ bật màu đang phục vụ. Bật cả hai sẽ kéo image giữ chỗ của màu chưa dùng, hoặc bật lại màu cũ đã dừng sau khi phát hành.
if [ -f active ]; then
  docker compose up -d "backend-$(cat active)" caddy cloudflared
fi
echo "egress ip: $(curl -s -m 8 https://api.ipify.org)"
