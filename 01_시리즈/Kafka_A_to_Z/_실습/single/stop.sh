#!/usr/bin/env bash
# 내가 켠 실습 브로커만 멈추고, 그 브로커의 임시 폴더만 지워요.   ./single/stop.sh [keep]   keep이면 데이터를 남겨요
set -uo pipefail
cd "$(dirname "$0")/.."; STATE=.runtime/${KF_NAME:-single}.env
[ -r "$STATE" ] || { echo "켜진 실습 브로커가 없어요"; exit 0; }
. "$STATE"
if kill -0 "$PID" 2>/dev/null && ps -o args= -p "$PID" | grep -Fq -- "$RUN/node.properties"; then
  kill -TERM "$PID"; for _ in $(seq 60); do kill -0 "$PID" 2>/dev/null || break; sleep 0.25; done
  kill -0 "$PID" 2>/dev/null && kill -KILL "$PID"
fi
if [ "${1:-}" = keep ]; then echo "멈춤. 데이터는 $RUN 에 남아 있어요"; exit 0; fi
case "$RUN" in */kf-single.*) rm -rf -- "$RUN";; esac
rm -f "$STATE"; echo "멈추고 지웠어요: $RUN"
