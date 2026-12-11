#!/usr/bin/env bash
# Phát hành blue-green, chuyển lưu lượng dần dần. Chạy trên VM trong /opt/devclimb.
#   ./release.sh <backend-image> [frontend-image]
# Biến môi trường: CANARY_STEPS (mặc định "10 50"), CANARY_PAUSE là số giây nghỉ giữa các bước (mặc định 60).
set -Eeuo pipefail

cd "$(dirname "$0")"
BACKEND_IMAGE="${1:?usage: release.sh <backend-image> [frontend-image]}"
FRONTEND_IMAGE_NEW="${2:-}"
CANARY_STEPS="${CANARY_STEPS:-10 50}"
CANARY_PAUSE="${CANARY_PAUSE:-60}"
STATE_FILE=./active
UPSTREAMS_FILE=./conf.d/upstreams.caddy

# Hai lần phát hành chạy cùng lúc sẽ ghi đè .env, active và upstreams.caddy của nhau.
exec 9>.release.lock
flock -n 9 || { echo "đang có một lần phát hành khác chạy trên VM"; exit 1; }

mkdir -p conf.d
[ -f .env ] || { echo "missing .env (copy .env.example)"; exit 1; }

set_env() { # set_env KEY VALUE
  if grep -q "^$1=" .env; then sed -i "s|^$1=.*|$1=$2|" .env; else echo "$1=$2" >> .env; fi
}

write_upstreams() { # write_upstreams <active-color> <active-weight> <idle-color> <idle-weight>
  local file="${UPSTREAMS_FILE}.tmp"
  {
    if [ "$4" -eq 0 ]; then
      echo "reverse_proxy backend-$1:8080 {"
    else
      echo "reverse_proxy backend-$1:8080 backend-$3:8080 {"
      echo "    lb_policy weighted_round_robin $2 $4"
    fi
    echo "    health_uri /actuator/health/readiness"
    echo "    health_interval 5s"
    echo "    flush_interval -1"
    echo "    lb_try_duration 5s"
    echo "}"
  } > "$file"
  mv "$file" "$UPSTREAMS_FILE"
}

reload_caddy() {
  docker compose exec -T caddy caddy reload --config /etc/caddy/Caddyfile
}

shift_traffic() { # cùng tham số với write_upstreams
  write_upstreams "$@"
  reload_caddy
}

wait_healthy() { # wait_healthy <color>
  local id status
  for _ in $(seq 1 60); do
    id="$(docker compose ps -q "backend-$1")"
    status="$(docker inspect --format '{{.State.Health.Status}}' "$id" 2>/dev/null || echo starting)"
    [ "$status" = "healthy" ] && return 0
    sleep 3
  done
  echo "backend-$1 không khoẻ sau 180 giây"
  return 1
}

ACTIVE="$(cat "$STATE_FILE" 2>/dev/null || true)"

if [ -z "$ACTIVE" ]; then
  echo "first deploy: starting blue"
  set_env BACKEND_IMAGE_BLUE "$BACKEND_IMAGE"
  [ -z "$FRONTEND_IMAGE_NEW" ] || set_env FRONTEND_IMAGE "$FRONTEND_IMAGE_NEW"
  # Chỉ kéo các dịch vụ sắp chạy. Màu còn lại chưa có image (giá trị giữ chỗ devclimb-backend:none) nên kéo sẽ lỗi.
  docker compose pull backend-blue caddy cloudflared
  write_upstreams blue 100 green 0 # Caddy chưa chạy nên chưa nạp lại được; Caddy đọc file này lúc khởi động
  docker compose up -d backend-blue caddy cloudflared
  wait_healthy blue
  echo blue > "$STATE_FILE"
  echo "done: blue is live"
  exit 0
fi

if [ "$ACTIVE" = "blue" ]; then IDLE=green; else IDLE=blue; fi
IDLE_VAR="BACKEND_IMAGE_$(echo "$IDLE" | tr a-z A-Z)"

rollback() {
  trap - ERR
  echo "rolling back: $ACTIVE keeps 100% of traffic"
  shift_traffic "$ACTIVE" 100 "$IDLE" 0 || echo "không nạp lại được Caddy, cần kiểm tra bằng tay"
  docker compose stop -t 45 "backend-$IDLE" || true
}
# Mọi lệnh lỗi trước lúc chuyển hẳn sang màu mới đều hoàn tác về màu cũ.
trap 'rollback; exit 1' ERR

echo "active=$ACTIVE, deploying $BACKEND_IMAGE to $IDLE"
set_env "$IDLE_VAR" "$BACKEND_IMAGE"
docker compose pull "backend-$IDLE"
# Image frontend mới kéo sẵn bằng docker pull; .env chỉ đổi sau khi chuyển hẳn thành công.
[ -z "$FRONTEND_IMAGE_NEW" ] || docker pull "$FRONTEND_IMAGE_NEW"
docker compose up -d --no-deps "backend-$IDLE"
wait_healthy "$IDLE"

for percent in $CANARY_STEPS; do
  echo "sending $percent% of traffic to $IDLE"
  shift_traffic "$ACTIVE" $((100 - percent)) "$IDLE" "$percent"
  sleep "$CANARY_PAUSE"
  wait_healthy "$IDLE"
done

echo "sending 100% of traffic to $IDLE"
shift_traffic "$IDLE" 100 "$ACTIVE" 0
echo "$IDLE" > "$STATE_FILE"
trap - ERR

if [ -n "$FRONTEND_IMAGE_NEW" ]; then
  set_env FRONTEND_IMAGE "$FRONTEND_IMAGE_NEW"
  docker compose up -d caddy
fi
docker compose stop -t 45 "backend-$ACTIVE"
echo "done: $IDLE is live, $ACTIVE stopped"
