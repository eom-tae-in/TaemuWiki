#!/usr/bin/env bash
# 실습에 쓸 Kafka 배포본과 라이브러리를 .runtime/에 받아요. 처음 한 번만 실행해요.
#   ./setup.sh           받은 파일의 SHA-512가 배포처의 값과 다르면 멈춰요
#   ./setup.sh upgrade   43장의 업그레이드 실험에 쓸 3.8.1 배포본도 받아요
set -euo pipefail
cd "$(dirname "$0")"
VERSION=4.2.2; [ "${1:-}" != upgrade ] || VERSION=3.8.1
NAME=kafka_2.13-$VERSION
SITE=https://archive.apache.org/dist/kafka/$VERSION
java -version 2>&1 | grep -q 'version "21' || { echo "Java 21이 필요해요: java -version"; exit 1; }
mkdir -p .runtime
if [ ! -x .runtime/$NAME/bin/kafka-storage.sh ]; then
  curl -fSL -o .runtime/$NAME.tgz "$SITE/$NAME.tgz"
  curl -fsSL -o .runtime/$NAME.sha512 "$SITE/$NAME.tgz.sha512"
  want=$(sed 's/^[^:]*://' .runtime/$NAME.sha512 | tr -d ' \n' | tr 'A-F' 'a-f')
  have=$( (sha512sum .runtime/$NAME.tgz 2>/dev/null || shasum -a 512 .runtime/$NAME.tgz) | cut -d' ' -f1)
  [ "$want" = "$have" ] || { echo "SHA-512가 달라요. 받은 파일을 쓰지 마세요."; exit 1; }
  tar xzf .runtime/$NAME.tgz -C .runtime; rm .runtime/$NAME.tgz
fi
(cd java && ./gradlew -q classpath)          # 자바 실험을 빌드하고 라이브러리를 받아요
echo "준비 끝: $PWD/.runtime/$NAME"
