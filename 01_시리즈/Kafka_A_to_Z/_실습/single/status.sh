#!/usr/bin/env bash
# 켜진 브로커의 주소, 리더, 토픽 목록을 읽기만 해요.
cd "$(dirname "$0")/.."; . single/env.sh; [ -n "${BS:-}" ] || exit 1
kafka-metadata-quorum.sh --bootstrap-server "$BS" describe --status | head -4
kafka-topics.sh --bootstrap-server "$BS" --list
