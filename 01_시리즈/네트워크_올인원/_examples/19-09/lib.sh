# 서버 여러 대의 실습.  17-01/lib.sh 다음에 . ../19-09/lib.sh
redis() { docker rm -f relay-redis >/dev/null 2>&1; docker run -d --rm --name relay-redis --network container:soclab redis:8.4 >/dev/null; sleep 1; }
kafka() { docker rm -f relay-kafka >/dev/null 2>&1
  docker run -d --rm --name relay-kafka --network container:soclab --env-file ../19-09/kafka.env apache/kafka:4.3.1 >/dev/null
  until docker exec relay-kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:9092 --create --if-not-exists --topic chat --partitions 4 >/dev/null 2>&1; do sleep 1; done; }
# 서버 B만 지나는 문. Redis는 6380, Kafka는 9093으로 들어와요. shut 2 = 2초 동안 문을 닫아요
gate() { docker rm -f gate >/dev/null 2>&1; docker run -d --name gate --network container:soclab -v "$PWD/../19-09/gate.conf:/etc/nginx/nginx.conf:ro" nginx:1.29.8 >/dev/null; sleep 1; }
shut() { docker kill gate >/dev/null; sleep "$1"; docker start gate >/dev/null; }
# server A 8081 --relay=redis     앱 하나를 그 번호에 켜요. 같은 번호의 옛 앱은 내려요
server() { box bash /ex/19-09/start.sh "$@"; }
both() { server A 8081 "$@"; server B 8082 "$@"; }
bye() { docker rm -f relay-redis relay-kafka gate front >/dev/null 2>&1; down; }
# apart redis|kafka     서버 B만 문을 지나서 붙게 켜요
apart() { server A 8081 --relay="$1"; server B 8082 --relay="$1" --spring.data.redis.port=6380 --kafka=localhost:9093; }
