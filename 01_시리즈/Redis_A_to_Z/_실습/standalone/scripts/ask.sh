#!/bin/sh
# quota.lua를 여러 번 불러요. 쓰는 법: ask.sh 컨테이너 횟수
for i in $(seq "$2"); do
  docker exec "$1" redis-cli --raw --eval /tmp/quota.lua 'lab05:{A:U1}:q' | paste -sd' '
done
