# 25-08에서 쓰는 짧은 이름들.  cd _examples/25-08 && . ./more.sh
C08="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"
dc()    { docker compose --progress quiet -f "$C08/compose.yaml" "$@"; }                             # dc up -d     모두 켜요
ready() { until curl -sf "localhost:${1:-8080}/actuator/health/readiness" > /dev/null; do sleep 0.5; done; }   # ready     앱이 준비될 때까지 기다려요
# to api    그 컨테이너의 네트워크를 함께 쓰는 상자에서, 맺어 둔 연결을 상대마다 세어요
to()    { docker run --rm --network "container:net2508-$1-1" netlab:1 ss -Htn state established | awk '{print $4}' | sort | uniq -c; }
# mine      같은 jar를 내 컴퓨터의 네트워크에서 8081로 켜요. IDE에서 켠 것과 같아요
mine()  { docker run -d --rm --name mine2508 --network host -v "$C08/api/target/app.jar:/app.jar:ro" eclipse-temurin:25-jre java -jar /app.jar --server.port=8081 > /dev/null; ready 8081; }
# say 문    내 컴퓨터에서 Kafka의 그 문(29092 또는 컨테이너주소:9092)으로 글을 하나 보내요
say()   { echo hi | timeout 25 docker run --rm -i --network host apache/kafka:4.4.0 /opt/kafka/bin/kafka-console-producer.sh --bootstrap-server "$1" --topic rentals --command-property max.block.ms=4000 --command-property request.timeout.ms=2000 --command-property delivery.timeout.ms=4000 2>&1 | grep -E 'UnknownHost|TimeoutException' | sort -u | head -2; }
