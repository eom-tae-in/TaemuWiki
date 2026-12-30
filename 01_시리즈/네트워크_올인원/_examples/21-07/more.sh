# 21-07에서 더 쓰는 짧은 이름들.  21-01/lib.sh 다음에 . ../21-07/more.sh
M="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"
_mq() { docker rm -f "net2101-$1" >/dev/null 2>&1; docker run -d --name "net2101-$1" --network "container:$($DC ps -q srv-line)" "${@:2}" >/dev/null; }
rabbit_on() { _mq rabbit rabbitmq:4; until docker logs net2101-rabbit 2>&1 | grep -q "startup complete"; do sleep 1; done; }   # RabbitMQ를 켜요
kafka_on()  { _mq kafka -e KAFKA_ADVERTISED_LISTENERS=PLAINTEXT://mq.example.com:9092 -e KAFKA_LISTENERS=PLAINTEXT://0.0.0.0:9092,CONTROLLER://127.0.0.1:9093 \
  -e KAFKA_NODE_ID=1 -e KAFKA_PROCESS_ROLES=broker,controller -e KAFKA_CONTROLLER_LISTENER_NAMES=CONTROLLER -e KAFKA_CONTROLLER_QUORUM_VOTERS=1@127.0.0.1:9093 \
  -e KAFKA_LISTENER_SECURITY_PROTOCOL_MAP=PLAINTEXT:PLAINTEXT,CONTROLLER:PLAINTEXT -e KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR=1 apache/kafka:4.3.1
  until docker logs net2101-kafka 2>&1 | grep -q "Kafka Server started"; do sleep 1; done; }                                                             # Kafka를 켜요
q()   { me java -cp '/ex/21-07/mq/target/classes:/ex/21-07/mq/target/lib/*' lab.Rabbit "$@"; }        # q send 100     RabbitMQ
log() { me java -cp '/ex/21-07/mq/target/classes:/ex/21-07/mq/target/lib/*' lab.Log "$@"; }           # log send 100   Kafka
mq_off() { docker rm -f net2101-rabbit net2101-kafka >/dev/null 2>&1; }
