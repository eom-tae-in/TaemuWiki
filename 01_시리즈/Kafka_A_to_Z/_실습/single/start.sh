#!/usr/bin/env bash
# 버려도 되는 단일 브로커를 새 폴더에 만들고 켜요. 저장소 준비(format)와 켜기(boot)를 나눠 뒀어요.
#   ./single/start.sh            새 저장소를 만들고 켜기
#   ./single/start.sh boot       멈춘 브로커를 같은 저장소로 다시 켜기
#   PROXY=1 ./single/start.sh    응답을 끊어 보는 실험용 문(VIA)을 하나 더 열기
#   EXTRA='log.retention.ms=60000' ./single/start.sh     브로커 설정을 더하기(여러 줄 가능)
set -euo pipefail
cd "$(dirname "$0")/.."
export LC_ALL="${LC_ALL:-C.UTF-8}"               # 한글 폴더 이름을 자바가 읽게
LAB=$PWD; STATE=$LAB/.runtime/${KF_NAME:-single}.env
export KAFKA_HOME="${KAFKA_HOME:-$LAB/.runtime/kafka_2.13-4.2.2}"; BIN=$KAFKA_HOME/bin
[ -x "$BIN/kafka-storage.sh" ] || { echo "먼저 ./setup.sh를 실행해요"; exit 1; }
alive() { [ -n "${PID:-}" ] && kill -0 "$PID" 2>/dev/null; }
if [ -r "$STATE" ]; then . "$STATE"; if alive; then echo "이미 켜져 있어요: $BS (PID $PID)"; exit 0; fi; fi

if [ "${1:-new}" = new ]; then
  RUN=$(mktemp -d "${TMPDIR:-/tmp}/kf-single.XXXXXX")
  read -r BP CP < <(python3 - <<'PY'
import socket
with socket.socket() as a, socket.socket() as b:      # 비어 있는 포트 두 개를 골라요
    a.bind(("127.0.0.1", 0)); b.bind(("127.0.0.1", 0))
    print(a.getsockname()[1], b.getsockname()[1])
PY
)
  BS=127.0.0.1:$BP; CTRL=127.0.0.1:$CP
  # #region config
  cat > "$RUN/node.properties" <<EOF
process.roles=broker,controller
node.id=1
controller.quorum.bootstrap.servers=$CTRL
listeners=PLAINTEXT://$BS,CONTROLLER://$CTRL
advertised.listeners=PLAINTEXT://$BS
controller.listener.names=CONTROLLER
inter.broker.listener.name=PLAINTEXT
listener.security.protocol.map=CONTROLLER:PLAINTEXT,PLAINTEXT:PLAINTEXT
log.dirs=$RUN/data
num.partitions=1
auto.create.topics.enable=false
group.initial.rebalance.delay.ms=0
offsets.topic.num.partitions=3
offsets.topic.replication.factor=1
transaction.state.log.num.partitions=3
transaction.state.log.replication.factor=1
transaction.state.log.min.isr=1
share.coordinator.state.topic.replication.factor=1
share.coordinator.state.topic.min.isr=1
EOF
  # #endregion
  PROXY_IN=; PROXY_BS=
  if [ -n "${PROXY:-}" ]; then                                # 중간에 끼어들 자리가 필요한 실험(lab.Proxy)을 위해 문을 하나 더 열어요
    read -r A B < <(python3 -c 'import socket;s=[socket.socket() for _ in "ab"];[x.bind(("127.0.0.1",0)) for x in s];print(*[x.getsockname()[1] for x in s])')
    PROXY_IN=127.0.0.1:$A; PROXY_BS=127.0.0.1:$B              # 브로커가 실제로 여는 문, 손님에게 알려 줄 문
    cat >> "$RUN/node.properties" <<EOF
listeners=PLAINTEXT://$BS,CONTROLLER://$CTRL,VIA://$PROXY_IN
advertised.listeners=PLAINTEXT://$BS,VIA://$PROXY_BS
listener.security.protocol.map=CONTROLLER:PLAINTEXT,PLAINTEXT:PLAINTEXT,VIA:PLAINTEXT
EOF
  fi
  [ -z "${EXTRA:-}" ] || printf '%s\n' "$EXTRA" >> "$RUN/node.properties"
  CID=$("$BIN/kafka-storage.sh" random-uuid)
  LOG_DIR=$RUN/log "$BIN/kafka-storage.sh" format --standalone -t "$CID" -c "$RUN/node.properties" > "$RUN/format.log" 2>&1
fi

LOG_DIR=$RUN/log KAFKA_OPTS="-Djava.io.tmpdir=$RUN" KAFKA_HEAP_OPTS="${KAFKA_HEAP_OPTS:--Xms128m -Xmx512m}" nohup "$BIN/kafka-server-start.sh" "$RUN/node.properties" >> "$RUN/broker.log" 2>&1 < /dev/null &
PID=$!
printf 'BS=%s\nRUN=%s\nCID=%s\nPID=%s\nPROXY_IN=%s\nPROXY_BS=%s\n' "$BS" "$RUN" "$CID" "$PID" "${PROXY_IN:-}" "${PROXY_BS:-}" > "$STATE"

printf 'request.timeout.ms=3000\ndefault.api.timeout.ms=5000\n' > "$RUN/admin.properties"
for _ in $(seq 40); do                                     # 내가 켠 그 클러스터가 대답할 때까지
  alive || break
  if LOG_DIR=$RUN/log "$BIN/kafka-metadata-quorum.sh" --bootstrap-server "$BS" --command-config "$RUN/admin.properties" describe --status > "$RUN/quorum.txt" 2> "$RUN/status.err" \
     && grep -Fq -- "$CID" "$RUN/quorum.txt"; then echo "켜짐: $BS  클러스터 $CID"; exit 0; fi
  sleep 0.5
done
echo "켜지 못했어요. 마지막 로그:"; tail -n 20 "$RUN/broker.log"; exit 1
