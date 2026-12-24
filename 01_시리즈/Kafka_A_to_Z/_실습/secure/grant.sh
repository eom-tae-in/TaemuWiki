#!/usr/bin/env bash
# 앱마다 일에 필요한 권한만 줘요.   ./secure/grant.sh 반납토픽 격리토픽
set -euo pipefail
RETURNS=$1 DLT=$2
acl() { "$KAFKA_HOME/bin/kafka-acls.sh" --bootstrap-server "$BS" --command-config "$RUN/admin.properties" "$@" > /dev/null 2>&1; }

# #region returns
# 반납 서비스: 반납 토픽에 쓰기만 해요. 트랜잭션 이름은 returns-로 시작하는 것만
acl --add --allow-principal User:returns --operation Write --topic "$RETURNS"
acl --add --allow-principal User:returns --operation Write \
    --transactional-id returns- --resource-pattern-type prefixed
# #endregion

# #region readers
# 보상 서비스: 반납을 읽고, 못 한 것을 격리 토픽에 써요. 그룹은 rewards 하나
acl --add --allow-principal User:rewards --operation Read \
    --topic "$RETURNS" --group rewards
acl --add --allow-principal User:rewards --operation Write --topic "$DLT"

# 통계 서비스: 반납을 읽기만 해요. 그룹은 stats 하나
acl --add --allow-principal User:stats --operation Read \
    --topic "$RETURNS" --group stats
# #endregion
