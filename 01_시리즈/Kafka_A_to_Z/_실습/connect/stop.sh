#!/usr/bin/env bash
# 내가 켠 Connect 일꾼만 멈춰요.
cd "$(dirname "$0")/.."; one=.runtime/${KF_NAME:-single}-connect
[ -r "$one.env" ] || { echo "켜진 Connect가 없어요"; exit 0; }
. "$one.env"; [ ! -r "${one}2.env" ] || . "${one}2.env"
for pid in "$CONNECT_PID" ${CONNECT2_PID:-}; do
  ps -o args= -p "$pid" 2> /dev/null | grep -q 'connect2*.properties' && kill -TERM "$pid"
  for _ in $(seq 40); do kill -0 "$pid" 2> /dev/null || break; sleep 0.25; done
done
rm -f "$one.env" "${one}2.env"; echo "멈췄어요"
