#!/bin/sh
# 회선의 성질을 바꿔요. 사용: ./link.sh "delay 50" "loss 2"      인자가 없으면 지금 상태를 보여 줘요
# 방금 켰다면 회선 프로그램이 뜰 때까지 기다렸다가 보내요(최대 10초)
docker compose exec -T a sh -c '
  for i in $(seq 50); do nc -z 172.28.60.2 7777 2> /dev/null && break; sleep 0.2; done
  printf "%s\n" "$@" | nc -N 172.28.60.2 7777' sh "$@"
