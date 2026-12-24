#!/usr/bin/env bash
# 내가 켠 레지스트리 컨테이너만 멈춰요. 스키마는 브로커의 토픽에 있어서 브로커를 지우면 함께 사라져요.
cd "$(dirname "$0")/.."; STATE=.runtime/${KF_NAME:-single}-registry.env
[ -r "$STATE" ] || { echo "켜진 레지스트리가 없어요"; exit 0; }
. "$STATE"; docker stop -t 2 "$REGISTRY_NAME" > /dev/null; rm -f "$STATE"; echo "멈췄어요: $REGISTRY_NAME"
