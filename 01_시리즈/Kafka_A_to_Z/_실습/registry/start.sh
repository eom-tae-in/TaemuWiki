#!/usr/bin/env bash
# 켜 둔 실습 브로커에 붙는 스키마 레지스트리를 도커로 켜요. 스키마는 브로커의 _schemas 토픽에 저장돼요.   ./registry/start.sh
#   이미지는 Confluent Schema Registry예요(Confluent Community License). Kafka에 들어 있는 기능이 아니에요.
set -euo pipefail
cd "$(dirname "$0")/.."; . single/env.sh; NAME=kf-registry-${KF_NAME:-single}; STATE=.runtime/${KF_NAME:-single}-registry.env
[ -n "${BS:-}" ] || exit 1
docker inspect "$NAME" > /dev/null 2>&1 && { echo "이미 켜져 있어요: $NAME"; exit 0; }
PORT=$(python3 -c 'import socket;s=socket.socket();s.bind(("127.0.0.1",0));print(s.getsockname()[1])')
# #region run
docker run -d --rm --name "$NAME" --network host \
  -e SCHEMA_REGISTRY_HOST_NAME=127.0.0.1 \
  -e SCHEMA_REGISTRY_LISTENERS="http://127.0.0.1:$PORT" \
  -e SCHEMA_REGISTRY_KAFKASTORE_BOOTSTRAP_SERVERS="PLAINTEXT://$BS" \
  -e SCHEMA_REGISTRY_KAFKASTORE_TOPIC_REPLICATION_FACTOR=1 \
  confluentinc/cp-schema-registry:8.1.0 > /dev/null
# #endregion
printf 'REGISTRY=http://127.0.0.1:%s\nREGISTRY_NAME=%s\n' "$PORT" "$NAME" > "$STATE"
for _ in $(seq 120); do curl -fsS --noproxy '*' "http://127.0.0.1:$PORT/subjects" > /dev/null 2>&1 && { echo "켜짐: http://127.0.0.1:$PORT"; exit 0; }; sleep 0.5; done
echo "켜지 못했어요"; docker logs "$NAME" | tail -5; exit 1
