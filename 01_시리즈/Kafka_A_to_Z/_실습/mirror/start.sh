#!/usr/bin/env bash
# 두 번째 클러스터(dr)를 켜고, 본래 클러스터(main)의 것을 베껴 오는 MirrorMaker 2를 켜요.   ./mirror/start.sh
#   먼저 ./single/start.sh 로 main을 켜 둬요.    NAMES=same ./mirror/start.sh   베낀 토픽의 이름을 그대로 써요
#   ./mirror/start.sh copy    dr은 그대로 두고 MirrorMaker 2만 다시 켜요
set -euo pipefail
cd "$(dirname "$0")/.."; LAB=$PWD; NAME=${KF_NAME:-single}; STATE=$LAB/.runtime/$NAME-mirror.env
[ -r ".runtime/$NAME.env" ] || { echo "먼저 ./single/start.sh"; exit 1; }
MAIN=$(sed -n 's/^BS=//p' ".runtime/$NAME.env")
if [ "${1:-new}" = new ]; then KF_NAME=$NAME-dr EXTRA= PROXY= ./single/start.sh > /dev/null; fi
DR=$(sed -n 's/^BS=//p' ".runtime/$NAME-dr.env"); RUN=$(sed -n 's/^RUN=//p' ".runtime/$NAME-dr.env"); DRPID=$(sed -n 's/^PID=//p' ".runtime/$NAME-dr.env")
export KAFKA_HOME="${KAFKA_HOME:-$LAB/.runtime/kafka_2.13-4.2.2}"
if [ "${1:-new}" = new ]; then
# #region mm2
cat > "$RUN/mm2.properties" <<EOF
clusters = main, dr
main.bootstrap.servers = $MAIN
dr.bootstrap.servers = $DR

# main에서 dr로만 베껴요
main->dr.enabled = true
main->dr.topics = lab06-.*
main->dr.groups = lab06-.*

# 그룹이 저장한 위치도 dr의 번호로 바꿔서 적어요 (기본은 꺼짐)
main->dr.sync.group.offsets.enabled = true
main->dr.sync.group.offsets.interval.seconds = 1
main->dr.emit.checkpoints.interval.seconds = 1
EOF
# #endregion
[ "${NAMES:-}" != same ] || cat >> "$RUN/mm2.properties" <<'EOF'
# 베낀 토픽에 main. 을 붙이지 않아요. 한 방향으로만 베낄 때 써요
replication.policy.class = org.apache.kafka.connect.mirror.IdentityReplicationPolicy
EOF
cat >> "$RUN/mm2.properties" <<'EOF'
# 실습이라 자주 살피고(기본은 10분), 브로커가 한 대라 복제본은 하나예요
refresh.topics.interval.seconds = 1
refresh.groups.interval.seconds = 1
sync.topic.configs.interval.seconds = 1
main->dr.sync.topic.acls.enabled = false
replication.factor = 1
checkpoints.topic.replication.factor = 1
heartbeats.topic.replication.factor = 1
offset-syncs.topic.replication.factor = 1
offset.storage.replication.factor = 1
status.storage.replication.factor = 1
config.storage.replication.factor = 1
offset.flush.interval.ms = 1000
EOF
[ -z "${MM2:-}" ] || printf '%s\n' "$MM2" >> "$RUN/mm2.properties"
fi
LOG_DIR=$RUN/log KAFKA_OPTS="-Djava.io.tmpdir=$RUN" KAFKA_HEAP_OPTS="-Xms128m -Xmx512m" nohup "$KAFKA_HOME/bin/connect-mirror-maker.sh" "$RUN/mm2.properties" --clusters dr >> "$RUN/mm2.log" 2>&1 < /dev/null &
printf 'BS_DR=%s\nDR_PID=%s\nDR_RUN=%s\nMIRROR_PID=%s\n' "$DR" "$DRPID" "$RUN" "$!" > "$STATE"
for _ in $(seq 120); do                                    # 심장 박동(heartbeats) 토픽이 생기면 일을 시작한 거예요
  if LOG_DIR=$RUN/log "$KAFKA_HOME/bin/kafka-topics.sh" --bootstrap-server "$DR" --list 2> /dev/null | grep -q heartbeats; then echo "켜짐: main $MAIN → dr $DR"; exit 0; fi; sleep 0.5
done
echo "켜지 못했어요"; tail -5 "$RUN/mm2.log"; exit 1
