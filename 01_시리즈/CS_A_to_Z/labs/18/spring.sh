#!/bin/bash
# Spring Boot 서버 두 개를 띄우고, 최소 버전과 똑같은 시험으로 채점해요. JDK 25와 Maven이 필요해요.
cd "$(dirname "$0")"
[ -f spring/target/pebble-1.jar ] || (cd spring && mvn -q -B package) || exit 1
PORT=8191 java -jar spring/target/pebble-1.jar > /tmp/pebble-spring1.log 2>&1 & A=$!
PORT=8192 java -jar spring/target/pebble-1.jar > /tmp/pebble-spring2.log 2>&1 & B=$!
trap 'kill $A $B' EXIT
for i in $(seq 100); do curl -s -o /dev/null localhost:8191 && curl -s -o /dev/null localhost:8192 && break; sleep 0.3; done
java -cp "${LIB:-lib}/*" Judge.java http://127.0.0.1:8191 http://127.0.0.1:8192
