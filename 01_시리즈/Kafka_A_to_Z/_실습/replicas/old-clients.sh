#!/usr/bin/env bash
# 여러 시대의 kafka-clients로 4.2.2 브로커에 보내고 읽어요. 처음에는 옛 라이브러리를 Maven Central에서 받아요.
#   ./replicas/old-clients.sh        켜진 실습 브로커($BS)에 대고 돌려요
cd "$(dirname "$0")/.." || exit 2
[ -n "${BS:-}" ] || . single/env.sh > /dev/null
mkdir -p .runtime/clients; site=${MAVEN:-https://repo1.maven.org/maven2}/org/apache/kafka/kafka-clients
"$KAFKA_HOME/bin/kafka-topics.sh" --bootstrap-server "$BS" --create --topic lab06-compat --partitions 1 > /dev/null 2>&1
helpers=$(cd "$KAFKA_HOME/libs" && ls | grep -E '^(slf4j-api|lz4|snappy|zstd|jackson)' | sed "s|^|$KAFKA_HOME/libs/|" | paste -sd:)
for v in 0.10.2.2 1.1.1 2.1.1 3.8.1 4.2.2; do
  jar=.runtime/clients/kafka-clients-$v.jar
  [ -s "$jar" ] || curl -fsSL -o "$jar" "$site/$v/kafka-clients-$v.jar" || exit 1
  java -XX:TieredStopAtLevel=1 -Dstdout.encoding=UTF-8 -cp "$jar:$helpers" replicas/OldClient.java "$BS" lab06-compat 2> /dev/null
done
