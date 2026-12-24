#: W=$(mktemp -d /tmp/kf-lost.XXXXXX); P=$(python3 -c "import socket; s=[socket.socket() for _ in range(2)]; [k.bind(('127.0.0.1',0)) for k in s]; print(*[k.getsockname()[1] for k in s])"); set -- $P; AT=127.0.0.1:$1
#: printf '%s\n' process.roles=broker,controller node.id=1 controller.quorum.bootstrap.servers=127.0.0.1:$2 listeners=PLAINTEXT://127.0.0.1:$1,CONTROLLER://127.0.0.1:$2 controller.listener.names=CONTROLLER listener.security.protocol.map=CONTROLLER:PLAINTEXT,PLAINTEXT:PLAINTEXT log.dirs=$W/data offsets.topic.replication.factor=1 > $W/node.properties; cd $W
#: export LOG_DIR=$W/log KAFKA_HEAP_OPTS="-Xms96m -Xmx384m"
#: up() { kafka-server-start.sh node.properties > run.log 2>&1 & PID=$!; for i in $(seq 60); do kafka-broker-api-versions.sh --bootstrap-server $AT > /dev/null 2>&1 && return; kill -0 $PID 2> /dev/null || { echo "(켜지지 않음)"; return; }; sleep 0.5; done; }
#: down() { kill $PID; wait $PID 2> /dev/null; }
#: kafka-storage.sh format --standalone -t $(kafka-storage.sh random-uuid) -c node.properties > /dev/null 2>&1; up
#: kafka-topics.sh --bootstrap-server $AT --create --topic lab06-returns --partitions 1 > /dev/null 2>&1; printf 'A:R1|E1,200\nA:R1|E2,200\nA:R1|E1,900\n' | kafka-console-producer.sh --bootstrap-server $AT --topic lab06-returns --reader-property parse.key=true --reader-property 'key.separator=|' 2> /dev/null
# 세 건을 보낸 토픽이 있어요
kafka-topics.sh --bootstrap-server $AT --list
ls data | grep -E 'returns|metadata' | sed -E 's/\.[0-9a-f]{32}/.(번호)/'
#: down
# 컨트롤러의 기록을 잃었어요. 레코드 폴더는 그대로예요
rm -r data/__cluster_metadata-0 data/meta.properties data/bootstrap.checkpoint
# 저장소를 새로 준비하고 켜면
kafka-storage.sh format --standalone -t $(kafka-storage.sh random-uuid) \
  -c node.properties > format.log 2>&1
#: up
kafka-topics.sh --bootstrap-server $AT --list | grep -c .    # 토픽의 수
ls data | grep -E 'returns|metadata' | sed -E 's/\.[0-9a-f]{32}/.(번호)/'
#: down
# 파일 안의 레코드는 아직 읽혀요
kafka-dump-log.sh --print-data-log --files data/lab06-returns*/00000000000000000000.log |
  grep -o 'key: .*'
#: cd /; rm -r $W
