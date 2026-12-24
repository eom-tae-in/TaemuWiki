#!/usr/bin/env bash
# 잠근 브로커를 켜요. 암호화(TLS), 로그인(SCRAM), 권한(ACL)이 모두 켜져 있어요.   ./secure/start.sh
#   열쇠와 비밀번호는 켤 때마다 새로 만들고, 멈추면(./single/stop.sh) 폴더와 함께 지워요. 실습 밖에서는 쓰지 마세요.
set -euo pipefail
cd "$(dirname "$0")/.."; export LC_ALL="${LC_ALL:-C.UTF-8}"
LAB=$PWD; STATE=$LAB/.runtime/${KF_NAME:-single}.env
export KAFKA_HOME="${KAFKA_HOME:-$LAB/.runtime/kafka_2.13-4.2.2}"; BIN=$KAFKA_HOME/bin
[ -r "$STATE" ] && { echo "이미 켜진 브로커가 있어요. ./single/stop.sh 로 멈추고 다시 해요"; exit 1; }
umask 077; RUN=$(mktemp -d "${TMPDIR:-/tmp}/kf-single.XXXXXX"); mkdir "$RUN/keys"; cd "$RUN/keys"
read -r BP CP < <(python3 -c 'import socket;s=[socket.socket() for _ in "ab"];[x.bind(("127.0.0.1",0)) for x in s];print(*[x.getsockname()[1] for x in s])')

# #region keys
# 1. 우리만의 인증 기관(CA). 이 기관이 서명한 서버만 믿어요
openssl req -x509 -newkey rsa:2048 -nodes -days 7 -subj "/CN=lab06-ca" \
  -keyout ca.key -out ca.pem 2> /dev/null
# 2. 서버의 열쇠와 증명서. 손님이 접속할 주소(SAN)를 꼭 적어요
openssl req -newkey rsa:2048 -nodes -subj "/CN=broker" \
  -keyout server.key -out server.csr 2> /dev/null
printf 'subjectAltName=IP:127.0.0.1\n' > san.txt
openssl x509 -req -days 7 -in server.csr -CA ca.pem -CAkey ca.key \
  -CAcreateserial -extfile san.txt -out server.crt 2> /dev/null
cat server.key server.crt > server.pem
# #endregion
openssl req -x509 -newkey rsa:2048 -nodes -days 7 -subj "/CN=other-ca" -keyout /dev/null -out other-ca.pem 2> /dev/null      # 틀린 기관(실패를 보는 실험용)
ADMIN=$(python3 -c 'import secrets;print(secrets.token_urlsafe(18))'); cd "$LAB"

# #region config
cat > "$RUN/node.properties" <<EOF
process.roles=broker,controller
node.id=1
controller.quorum.bootstrap.servers=127.0.0.1:$CP
listeners=SASL_SSL://127.0.0.1:$BP,CONTROLLER://127.0.0.1:$CP
advertised.listeners=SASL_SSL://127.0.0.1:$BP
listener.security.protocol.map=SASL_SSL:SASL_SSL,CONTROLLER:SSL
controller.listener.names=CONTROLLER
inter.broker.listener.name=SASL_SSL
# 암호화
ssl.keystore.type=PEM
ssl.keystore.location=$RUN/keys/server.pem
ssl.truststore.type=PEM
ssl.truststore.location=$RUN/keys/ca.pem
listener.name.controller.ssl.client.auth=required
# 로그인
sasl.enabled.mechanisms=SCRAM-SHA-512
sasl.mechanism.inter.broker.protocol=SCRAM-SHA-512
listener.name.sasl_ssl.scram-sha-512.sasl.jaas.config=\
  org.apache.kafka.common.security.scram.ScramLoginModule required \
  username="admin" password="$ADMIN";
# 권한. 적어 준 것만 돼요
authorizer.class.name=org.apache.kafka.metadata.authorizer.StandardAuthorizer
super.users=User:admin;User:CN=broker
EOF
# #endregion
cat >> "$RUN/node.properties" <<EOF
log.dirs=$RUN/data
auto.create.topics.enable=false
group.initial.rebalance.delay.ms=0
offsets.topic.num.partitions=3
offsets.topic.replication.factor=1
transaction.state.log.num.partitions=3
transaction.state.log.replication.factor=1
transaction.state.log.min.isr=1
EOF
PROXY_IN=; PROXY_BS=
if [ -n "${PROXY:-}" ]; then                                 # 지나가는 글자를 엿보는 실험을 위해 똑같이 잠긴 문을 하나 더 열어요
  read -r X Y < <(python3 -c 'import socket;s=[socket.socket() for _ in "ab"];[x.bind(("127.0.0.1",0)) for x in s];print(*[x.getsockname()[1] for x in s])')
  PROXY_IN=127.0.0.1:$X; PROXY_BS=127.0.0.1:$Y
  cat >> "$RUN/node.properties" <<EOF
listeners=SASL_SSL://127.0.0.1:$BP,CONTROLLER://127.0.0.1:$CP,VIA://$PROXY_IN
advertised.listeners=SASL_SSL://127.0.0.1:$BP,VIA://$PROXY_BS
listener.security.protocol.map=SASL_SSL:SASL_SSL,CONTROLLER:SSL,VIA:SASL_SSL
listener.name.via.scram-sha-512.sasl.jaas.config=org.apache.kafka.common.security.scram.ScramLoginModule required;
EOF
fi
[ -z "${EXTRA:-}" ] || printf '%s\n' "$EXTRA" >> "$RUN/node.properties"
# #region admin
cat > "$RUN/admin.properties" <<EOF
security.protocol=SASL_SSL
ssl.truststore.type=PEM
ssl.truststore.location=$RUN/keys/ca.pem
sasl.mechanism=SCRAM-SHA-512
sasl.jaas.config=org.apache.kafka.common.security.scram.ScramLoginModule required \
  username="admin" password="$ADMIN";
EOF
CID=$("$BIN/kafka-storage.sh" random-uuid)
LOG_DIR=$RUN/log "$BIN/kafka-storage.sh" format --standalone -t "$CID" -c "$RUN/node.properties" \
  --add-scram "SCRAM-SHA-512=[name=\"admin\",password=\"$ADMIN\"]" > "$RUN/format.log" 2>&1
# #endregion
LOG_DIR=$RUN/log KAFKA_OPTS="-Djava.io.tmpdir=$RUN" KAFKA_HEAP_OPTS="${KAFKA_HEAP_OPTS:--Xms128m -Xmx512m}" nohup "$BIN/kafka-server-start.sh" "$RUN/node.properties" >> "$RUN/broker.log" 2>&1 < /dev/null &
PID=$!; BS=127.0.0.1:$BP; mkdir -p .runtime
printf 'BS=%s\nRUN=%s\nCID=%s\nPID=%s\nPROXY_IN=%s\nPROXY_BS=%s\n' "$BS" "$RUN" "$CID" "$PID" "$PROXY_IN" "$PROXY_BS" > "$STATE"
for _ in $(seq 40); do
  kill -0 "$PID" 2> /dev/null || break
  if LOG_DIR=$RUN/log timeout 20 "$BIN/kafka-metadata-quorum.sh" --bootstrap-server "$BS" --command-config "$RUN/admin.properties" describe --status 2> "$RUN/status.err" | grep -Fq -- "$CID"; then echo "켜짐: $BS (암호화, 로그인, 권한)"; exit 0; fi
  sleep 0.5
done
echo "켜지 못했어요. 마지막 로그:"; tail -n 20 "$RUN/broker.log"; exit 1
