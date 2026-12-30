#!/bin/sh
# (ipproto 6은 TCP예요) 출발지 포트만 다른 흐름 12개가 어느 길로 가는지 커널에게 물어봐요. r1에서 실행해요.
for p in $(seq 40001 40012); do
  ip route get 172.28.37.20 from 172.28.32.10 iif eth0 ipproto 6 sport $p dport 443 | awk -v p=$p '/via/ { for (i = 1; i <= NF; i++) if ($i == "via") print p, "->", $(i + 1) }'
done
