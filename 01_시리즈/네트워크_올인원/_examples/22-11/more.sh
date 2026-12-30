# 22-11 실습에서 더 쓰는 짧은 이름들. 22-01/lib.sh와 22-10/more.sh를 먼저 읽어요
mq() { me java -cp '/ex/22-11/mq/target/classes:/ex/22-11/mq/target/lib/*' "lab.$1" "${@:2}"; }          # mq Deliver fill
topic() { docker exec net2201-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:9092 --create --topic "$1" --partitions "$2" 2>&1 | grep -v WARN; }
# deaf 2 2   2초 뒤부터 2초 동안 Kafka의 답을 못 듣게 해요. 보낸 것은 Kafka에 닿아요
deaf() { ( sleep "$1"; me sh -c 'nft add table ip deaf; nft "add chain ip deaf in { type filter hook input priority 0; }"; nft add rule ip deaf in tcp sport 9092 drop; sleep $0; nft delete table ip deaf' "$2" ) & }
fresh() { docker exec net2201-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:9092 --delete --topic "$1" 2>&1 | grep -v WARN; sleep 1; topic "$1" "$2"; }   # 토픽을 비워요
