#!/usr/bin/env bash
# 내가 켠 MirrorMaker 2와 두 번째 클러스터만 멈추고 지워요.   ./mirror/stop.sh [copy]   copy면 MirrorMaker 2만 멈춰요
set -uo pipefail
cd "$(dirname "$0")/.."; NAME=${KF_NAME:-single}; STATE=.runtime/$NAME-mirror.env
[ -r "$STATE" ] || { echo "켜진 것이 없어요"; exit 0; }
. "$STATE"
if kill -0 "$MIRROR_PID" 2> /dev/null && ps -o args= -p "$MIRROR_PID" | grep -Fq -- "$DR_RUN/mm2.properties"; then
  kill -TERM "$MIRROR_PID"; for _ in $(seq $([ "${1:-}" = copy ] && echo 4 || echo 40)); do kill -0 "$MIRROR_PID" 2> /dev/null || break; sleep 0.25; done
  kill -0 "$MIRROR_PID" 2> /dev/null && kill -KILL "$MIRROR_PID"
fi
[ "${1:-}" != copy ] || exit 0
KF_NAME=$NAME-dr ./single/stop.sh; rm -f "$STATE"
