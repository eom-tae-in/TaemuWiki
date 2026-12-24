#!/usr/bin/env bash
# 켜진 실습 브로커에 붙는 Kafka Connect 일꾼(worker) 하나를 켜요.
#   ./connect/start.sh          새로 켜기      ./connect/start.sh boot    죽은 일꾼을 같은 설정으로 다시 켜기
#   ./connect/start.sh two      같은 무리에 두 번째 일꾼 더하기(CONNECT2)
#   WORKER='offset.flush.interval.ms=2000' ./connect/start.sh    일꾼 설정 더하기
set -euo pipefail
cd "$(dirname "$0")/.."; LAB=$PWD; . single/env.sh; STATE=.runtime/${KF_NAME:-single}-connect.env
[ -n "${BS:-}" ] || exit 1
if [ "${1:-new}" = new ]; then
  PORT=$(python3 -c 'import socket;s=socket.socket();s.bind(("127.0.0.1",0));print(s.getsockname()[1])')
  # #region worker
  cat > "$RUN/connect.properties" <<EOF
bootstrap.servers=$BS
group.id=lab06-connect
listeners=http://127.0.0.1:$PORT
plugin.path=.runtime/plugins
key.converter=org.apache.kafka.connect.storage.StringConverter
value.converter=org.apache.kafka.connect.storage.StringConverter
config.storage.topic=connect-configs
offset.storage.topic=connect-offsets
status.storage.topic=connect-status
config.storage.replication.factor=1
offset.storage.replication.factor=1
offset.storage.partitions=1
status.storage.replication.factor=1
EOF
  # #endregion
  [ -z "${WORKER:-}" ] || printf '%s\n' "$WORKER" >> "$RUN/connect.properties"
elif [ "$1" = two ]; then
  STATE=${STATE%.env}2.env; PORT=$(python3 -c 'import socket;s=socket.socket();s.bind(("127.0.0.1",0));print(s.getsockname()[1])')
  sed "s|^listeners=.*|listeners=http://127.0.0.1:$PORT|" "$RUN/connect.properties" > "$RUN/connect2.properties"; FILE=connect2.properties N=2
else . "$STATE"; PORT=${CONNECT##*:}; fi
LOG_DIR=$RUN/log KAFKA_OPTS="-Djava.io.tmpdir=$RUN" KAFKA_HEAP_OPTS="-Xms128m -Xmx512m" nohup "$KAFKA_HOME/bin/connect-distributed.sh" "$RUN/${FILE:-connect.properties}" >> "$RUN/connect${N:-}.log" 2>&1 < /dev/null &
printf "CONNECT${N:-}=http://127.0.0.1:%s\\nCONNECT${N:-}_PID=%s\\n" "$PORT" "$!" > "$STATE"
for _ in $(seq 160); do curl -fsS -o /dev/null "http://127.0.0.1:$PORT/connectors" 2> /dev/null && { echo "켜짐: http://127.0.0.1:$PORT"; exit 0; }; sleep 0.25; done
echo "켜지 못했어요"; tail -5 "$RUN/connect${N:-}.log"; exit 1
