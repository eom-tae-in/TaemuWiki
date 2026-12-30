# 22-10 실습에서 더 쓰는 짧은 이름들. 22-01/lib.sh를 먼저 읽어요
T10="$L/../22-10"
sql() { docker exec -i net2201-mysql mysql -uroot -plab --default-character-set=utf8mb4 "$@" 2>&1 | { grep -v 'Using a password' || true; }; }   # sql -e "SELECT …"
db_on() { docker run -d --name net2201-mysql --network net2201_lab --ip 172.28.86.71 --network-alias mysql -e MYSQL_ROOT_PASSWORD=lab mysql:8.4 >/dev/null   # MySQL을 켜고 표를 만들어요
  until docker logs net2201-mysql 2>&1 | grep -q "port: 3306 "; do sleep 1; done; sql < "$T10/tables.sql"; }
kafka_on() { docker run -d --name net2201-kafka --network net2201_lab --ip 172.28.86.72 --network-alias kafka -e KAFKA_ADVERTISED_LISTENERS=PLAINTEXT://kafka:9092 -e KAFKA_LISTENERS=PLAINTEXT://0.0.0.0:9092,CONTROLLER://127.0.0.1:9093 \
  -e KAFKA_NODE_ID=1 -e KAFKA_PROCESS_ROLES=broker,controller -e KAFKA_CONTROLLER_LISTENER_NAMES=CONTROLLER -e KAFKA_CONTROLLER_QUORUM_VOTERS=1@127.0.0.1:9093 \
  -e KAFKA_LISTENER_SECURITY_PROTOCOL_MAP=PLAINTEXT:PLAINTEXT,CONTROLLER:PLAINTEXT -e KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR=1 -e KAFKA_GROUP_INITIAL_REBALANCE_DELAY_MS=0 -e KAFKA_TRANSACTION_STATE_LOG_REPLICATION_FACTOR=1 -e KAFKA_TRANSACTION_STATE_LOG_MIN_ISR=1 apache/kafka:4.3.1 >/dev/null
  until docker logs net2201-kafka 2>&1 | grep -q "Kafka Server started"; do sleep 1; done
  docker exec net2201-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:9092 --create --topic rented --partitions 3 >/dev/null; }                    # Kafka를 켜고 토픽을 만들어요
# svc10 point --dedupe=false   서비스 하나를 (다시) 켜요. 살아 있으면 먼저 얌전히 끄게 해서, Kafka가 떠난 것을 바로 알아요
svc10() { local h=$1; shift; on "$h" pkill -TERM -x java && sleep 1.5; app "$h" 22-10/shop --role="$h" "$@"; }
post() { local u=$1; shift; get "$u" -X POST "$@" | tail -2 | grep .; }              # post rental/outbox/3
both() { sleep 2; echo "대여 표: $(sql -N -e 'SELECT id FROM rental.rentals' | xargs)"                                                                     # 두 서비스가 아는 것을 견줘요
  echo "적립이 받은 것: $(log point | grep -ao 'rental-[0-9]*' | xargs)"; echo "점수: $(sql -N -e 'SELECT total FROM point.points')"; }
steps() { sleep 2; log rental | grep -o "대여 $1 .*\|죽음.*" | uniq; echo "7번부터 9번 자전거를 잡은 대여: $(sql -N -e 'SELECT held_by FROM bike.bikes' | xargs)"
  echo "지갑: $(sql -N -e "SELECT concat(user, '=', won) FROM pay.wallets" | xargs)"; }                                                                     # steps 22   한 대여가 지나온 길과 지금의 상태
clear10() { sql -e 'TRUNCATE rental.rentals; TRUNCATE rental.outbox; TRUNCATE point.points; TRUNCATE point.done'; on point sh -c ': > /tmp/app.log'; }  # 지난 실험을 지워요
