#!/usr/bin/env bash
# Kafka를 하나 켜서 Streams와 다른 점 두 가지를 봐요. 두 그룹이 저마다 처음부터 읽는 것과, 위치를 되돌려 다시 읽는 것이에요.
C=$(docker run -d --rm apache/kafka:4.1.1)
trap 'docker stop -t 1 "$C" > /dev/null' EXIT
k() { docker exec -i "$C" /opt/kafka/bin/"$@" 2> /dev/null; }
S="--bootstrap-server localhost:9092"
for _ in $(seq 60); do k kafka-topics.sh $S --list > /dev/null && break; sleep 0.5; done
read_all() { k kafka-console-consumer.sh $S --topic rides --group "$1" --timeout-ms 4000 --consumer-property auto.offset.reset=earliest --property print.partition=true --property print.offset=true --property print.key=true; }
state() { k kafka-consumer-groups.sh $S --describe --group "$1" | awk 'NF {print "   파티션 "$3", 다음에 읽을 자리 "$4", 끝 "$5", 남은 것 "$6}' | grep -v PARTITION; }

echo "# 파티션 하나짜리 토픽에 세 건을 보내요. 자전거 번호가 키예요"
k kafka-topics.sh $S --create --topic rides --partitions 1
printf 'B17:E1\nB17:E2\nB18:E3\n' | k kafka-console-producer.sh $S --topic rides --property parse.key=true --property key.separator=:
echo "# 그룹 rewards가 읽어요"; read_all rewards; state rewards
echo "# 그룹 stats도 처음부터 모두 읽어요. 읽었다고 지워지지 않아요"; read_all stats
echo "# rewards를 E2부터 다시 읽게 되돌려요"
k kafka-consumer-groups.sh $S --group rewards --topic rides:0 --reset-offsets --to-offset 1 --execute > /dev/null
state rewards; read_all rewards
