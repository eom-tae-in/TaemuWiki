#!/usr/bin/env bash
# 실습에 쓰는 커넥터를 .runtime/plugins/에 준비해요. 처음 한 번만 실행해요.
#   debezium-connector-postgres   PostgreSQL의 변경 기록을 읽어 Kafka로(26, 39장)
#   debezium-connector-jdbc       Kafka에서 읽어 DB의 표로(39장)
#   connect-file                  파일을 읽는 작은 예제. Kafka 배포본에 들어 있지만 일꾼이 저절로 찾지는 않아요(39장)
set -euo pipefail
cd "$(dirname "$0")/.."; . single/env.sh > /dev/null
V=3.8.0.Final; mkdir -p .runtime/plugins/connect-file
cp -n "$KAFKA_HOME"/libs/connect-file-*.jar .runtime/plugins/connect-file/ 2> /dev/null || true
for name in debezium-connector-postgres debezium-connector-jdbc; do
  [ -d ".runtime/plugins/$name" ] && { echo "이미 있어요: $name"; continue; }
  F=$name-$V-plugin.tar.gz; SITE=${MAVEN:-https://repo1.maven.org/maven2}/io/debezium/$name/$V
  curl -fSL -o ".runtime/$F" "$SITE/$F"
  want=$(curl -fsSL "$SITE/$F.sha512" | cut -c1-128)
  have=$( (sha512sum ".runtime/$F" 2>/dev/null || shasum -a 512 ".runtime/$F") | cut -d' ' -f1)
  [ "$want" = "$have" ] || { echo "SHA-512가 달라요. 받은 파일을 쓰지 마세요."; exit 1; }
  tar xzf ".runtime/$F" -C .runtime/plugins; rm ".runtime/$F"; echo "준비 끝: .runtime/plugins/$name"
done
