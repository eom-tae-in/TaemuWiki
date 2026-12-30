# 23-12의 짧은 이름들. 23-01/lib.sh, 23-05/more.sh, 23-09/more.sh를 먼저 읽어요
# all_on         Redis, MariaDB, Kafka(한 대)를 켜요
all_on() { redis_on; db_on; broker 1 KAFKA_CONTROLLER_QUORUM_VOTERS=1@10.0.20.51:9093 KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR=1 KAFKA_TRANSACTION_STATE_LOG_REPLICATION_FACTOR=1 KAFKA_TRANSACTION_STATE_LOG_MIN_ISR=1; ready 1; topic rent 1 1; }
three()  { app java --enable-native-access=ALL-UNNAMED -Djava.util.logging.config.file=/dev/null -cp '/ex/23-12/three/target/classes:/ex/23-12/three/target/lib/*' lab.Three "$@"; }   # three open   앱에서 자바 프로그램을 돌려요
# mute3          지금 열려 있는 세 저장소의 연결만 양쪽으로 조용히 죽여요. 새 연결은 돼요(중간 장비가 연결을 잊은 것과 같아요)
mute3() { local p; p=$(data ss -tnH state established '( sport = :6379 or sport = :3306 or sport = :9092 )' | awk '/10.0.10.87/ {sub(/.*:/, "", $4); print $4}' | paste -sd,)
  data nft "add table ip mute3; add chain ip mute3 in { type filter hook input priority 0; }; add chain ip mute3 out { type filter hook output priority 0; }
    add rule ip mute3 in ip saddr 10.0.10.87 tcp sport { $p } drop; add rule ip mute3 out ip daddr 10.0.10.87 tcp dport { $p } drop"; }
unmute3() { data nft delete table ip mute3 2>/dev/null; }
# bounce 이름    서버 하나를 갑자기 죽이고 바로 다시 켜요. bounce redis
bounce() { docker kill "net2301-$1" >/dev/null; docker start "net2301-$1" >/dev/null; }
