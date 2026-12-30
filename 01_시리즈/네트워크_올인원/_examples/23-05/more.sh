# 23-05부터 23-08까지 함께 쓰는 짧은 이름들. 23-01/lib.sh를 먼저 읽어요
# broker 1 [이름=값 ...]   Kafka 한 대를 켜요. 1은 10.0.20.51. 뒤에 설정을 더하면 덮어써요(KAFKA_LISTENERS=...)
broker() { local i=$1 a=() x; shift; for x in "$@"; do a+=(-e "$x"); done
  box "kafka$i" apache/kafka:4.4.0 -e KAFKA_NODE_ID=$i -e KAFKA_PROCESS_ROLES=broker,controller -e "KAFKA_HEAP_OPTS=-Xms384m -Xmx384m" \
    -e "KAFKA_LISTENERS=PLAINTEXT://10.0.20.5$i:9092,CONTROLLER://10.0.20.5$i:9093" -e "KAFKA_ADVERTISED_LISTENERS=PLAINTEXT://kafka$i:9092" \
    -e KAFKA_CONTROLLER_LISTENER_NAMES=CONTROLLER -e KAFKA_LISTENER_SECURITY_PROTOCOL_MAP=PLAINTEXT:PLAINTEXT,CONTROLLER:PLAINTEXT,OUTSIDE:PLAINTEXT \
    -e KAFKA_CONTROLLER_QUORUM_VOTERS=1@10.0.20.51:9093,2@10.0.20.52:9093,3@10.0.20.53:9093 -e CLUSTER_ID=net2301-net2301-net230 \
    -e KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR=3 -e KAFKA_TRANSACTION_STATE_LOG_REPLICATION_FACTOR=3 -e KAFKA_TRANSACTION_STATE_LOG_MIN_ISR=2 \
    -e KAFKA_GROUP_INITIAL_REBALANCE_DELAY_MS=0 "${a[@]}" --; }
# brokers [이름=값 ...]    세 대를 켜고 모두 뜰 때까지 기다려요
brokers() { local i; for i in 1 2 3; do broker $i "$@"; done; for i in 1 2 3; do ready $i; done; }
ready() { until docker logs "net2301-kafka$1" 2>&1 | grep -q "Kafka Server started"; do sleep 0.5; done; }
k()     { local c=$1; shift; docker exec -i "net2301-kafka${K:-1}" "/opt/kafka/bin/kafka-$c.sh" --bootstrap-server "10.0.20.5${K:-1}:9092" "$@"; }   # k topics --list   K=2 k …이면 2번 서버의 도구로
topic() { k topics --create --topic "$1" --partitions "${2:-3}" --replication-factor "${3:-3}" "${@:4}" 2>&1 | grep -v "^WARN\|^Created"; }              # topic bikes 3 3 [--config 이름=값]
kk()    { app java --enable-native-access=ALL-UNNAMED -cp '/ex/23-05/kk/target/classes:/ex/23-05/kk/target/lib/*' "lab.$1" "${@:2}"; }                 # kk Meet   앱에서 자바 프로그램을 돌려요
# outside localhost:9094   바깥용 문(9094)을 하나 더 열고, 그 문으로 온 손님에게 이 주소를 알려 줘요. ?는 서버 번호로 바뀌어요
outside() { local i; for i in 1 2 3; do broker $i "KAFKA_LISTENERS=PLAINTEXT://10.0.20.5$i:9092,OUTSIDE://10.0.20.5$i:9094,CONTROLLER://10.0.20.5$i:9093" \
    "KAFKA_ADVERTISED_LISTENERS=PLAINTEXT://kafka$i:9092,OUTSIDE://${1//\?/$i}"; done; for i in 1 2 3; do ready $i; done; topic bikes 3 3; }
once()  { awk '!seen[$0]++'; }        # 같은 줄이 되풀이되면 처음 한 번만 보여 줘요
# behind 3     복제본 둘(2번, 3번)이 3초 동안 멈춘 사이에 리더(1번)가 죽어요. 복제본은 다시 움직여요
behind() { docker pause net2301-kafka2 net2301-kafka3 >/dev/null; sleep "$1"; docker kill net2301-kafka1 >/dev/null; docker unpause net2301-kafka2 net2301-kafka3 >/dev/null; }
# fresh [설정]   토픽 safe를 새로 만들어요. 조각 하나, 리더는 1번. 죽은 서버는 먼저 살려요
fresh() { docker start net2301-kafka1 >/dev/null; until k topics --list >/dev/null 2>&1; do sleep 0.5; done; k topics --delete --topic safe >/dev/null 2>&1; sleep 2; k topics --create --topic safe --replica-assignment 1:2:3 "$@" 2>&1 | grep -v "^WARN\|^Created"; sleep 2; }
