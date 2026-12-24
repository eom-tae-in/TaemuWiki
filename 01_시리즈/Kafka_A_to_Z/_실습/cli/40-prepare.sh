#: W=$(mktemp -d /tmp/kf-prep.XXXXXX); P=$(python3 -c "import socket; s=[socket.socket() for _ in range(2)]; [k.bind(('127.0.0.1',0)) for k in s]; print(*[k.getsockname()[1] for k in s])"); set -- $P
#: printf '%s\n' process.roles=broker,controller node.id=1 controller.quorum.bootstrap.servers=127.0.0.1:$2 listeners=PLAINTEXT://127.0.0.1:$1,CONTROLLER://127.0.0.1:$2 controller.listener.names=CONTROLLER listener.security.protocol.map=CONTROLLER:PLAINTEXT,PLAINTEXT:PLAINTEXT log.dirs=$W/data > $W/node.properties; cd $W
#: tidy() { grep -E 'files found|Formatting|already|Invalid|ignore' | sed "s|$W/||g; s|.*RuntimeException: ||; s|\[.*INFO.*||" | sed "s|${ID:-없음}|(뽑은 번호)|g; s|with metadata.*||; s|Expected [A-Za-z0-9_-]*|Expected (다른 번호)|" | fold -s -w 76; }
# 준비하지 않은 빈 폴더로 켜면
kafka-server-start.sh node.properties 2>&1 | tidy | head -1
# 클러스터 번호를 뽑아서 폴더를 준비하면
ID=$(kafka-storage.sh random-uuid)
kafka-storage.sh format --standalone -t $ID -c node.properties | tidy
grep -v '^#' data/meta.properties | sed "s|$ID|(뽑은 번호)|"
# 준비한 폴더를 또 준비하면
kafka-storage.sh format --standalone -t $ID -c node.properties 2>&1 | tidy
# 다른 클러스터의 번호로 준비하면
OTHER=$(kafka-storage.sh random-uuid)
kafka-storage.sh format --standalone -t $OTHER -c node.properties 2>&1 | tidy
#: cd /; rm -r $W
