#!/usr/bin/env bash
# 같은 브로커 이미지를 두 가지 주소 설정으로 켜고, 내 컴퓨터와 이웃 컨테이너에서 각각 붙어 봐요. 끝나면 만든 것을 지워요.
cd "$(dirname "$0")/.." || exit 2
IMAGE=apache/kafka:4.2.2; NET=kf-net-$$; BOX=kf-broker-$$
trap 'docker rm -f $BOX >/dev/null 2>&1; docker network rm $NET >/dev/null 2>&1' EXIT
docker network create $NET > /dev/null
java_run() { BS=127.0.0.1:19092 RUN_BUILT=1 ./run "$@" 2>&1 | grep -v -E 'Bootstrap broker' | awk '!seen[$0]++'; }
ready() { for _ in $(seq 60); do docker logs $BOX 2>&1 | grep -q 'Kafka Server started' && return; sleep 0.5; done; docker logs $BOX | tail -5; exit 1; }
topic() { docker exec $BOX /opt/kafka/bin/kafka-topics.sh --bootstrap-server "$1" --create --topic lab06-door --partitions 1 --replication-factor 1 > /dev/null; }
from_neighbor() { docker run --rm --network $NET $IMAGE bash -c 'printf "default.api.timeout.ms=4000\nrequest.timeout.ms=3000\nreconnect.backoff.ms=1500\nreconnect.backoff.max.ms=1500\n" > /tmp/c; /opt/kafka/bin/kafka-topics.sh --bootstrap-server broker:9092 --command-config /tmp/c --list' 2>&1 \
  | grep -E 'could not be established|TimeoutException|^lab06' | sed 's/^\[[^]]*\] //; s/ (org.apache.*//; s/^java.util.concurrent.ExecutionException: //' | awk '!seen[$0]++' | head -3; }

echo "# 이미지의 기본 설정: advertised.listeners=PLAINTEXT://localhost:9092"
docker run -d --name $BOX --network $NET --network-alias broker -p 127.0.0.1:19092:9092 $IMAGE > /dev/null
ready; topic localhost:9092
echo "[내 컴퓨터에서 127.0.0.1:19092로]"; java_run ch03.AskMetadata 127.0.0.1:19092; java_run ch03.SendTo 127.0.0.1:19092 lab06-door
echo "[이웃 컨테이너에서 broker:9092로]"; from_neighbor
docker rm -f $BOX > /dev/null

echo
echo "# 문을 둘로 나눈 설정: DOCKER://broker:9092, HOST://127.0.0.1:19092"
# #region fixed
docker run -d --name $BOX --network $NET --network-alias broker -p 127.0.0.1:19092:19092 \
  -e KAFKA_NODE_ID=1 -e KAFKA_PROCESS_ROLES=broker,controller \
  -e KAFKA_CONTROLLER_QUORUM_VOTERS=1@localhost:9093 -e KAFKA_CONTROLLER_LISTENER_NAMES=CONTROLLER \
  -e KAFKA_LISTENERS=DOCKER://:9092,HOST://:19092,CONTROLLER://:9093 \
  -e KAFKA_ADVERTISED_LISTENERS=DOCKER://broker:9092,HOST://127.0.0.1:19092 \
  -e KAFKA_INTER_BROKER_LISTENER_NAME=DOCKER \
  -e KAFKA_LISTENER_SECURITY_PROTOCOL_MAP=DOCKER:PLAINTEXT,HOST:PLAINTEXT,CONTROLLER:PLAINTEXT \
  -e KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR=1 $IMAGE > /dev/null
# #endregion
ready; topic broker:9092
echo "[내 컴퓨터에서 127.0.0.1:19092로]"; java_run ch03.AskMetadata 127.0.0.1:19092; java_run ch03.SendTo 127.0.0.1:19092 lab06-door
echo "[이웃 컨테이너에서 broker:9092로]"; from_neighbor
