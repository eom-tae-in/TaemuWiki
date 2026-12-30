#!/bin/sh
# 0.1초마다 ping을 보내고, 응답이 가장 오래 끊긴 시간을 알려 줘요.
# 쓰는 법: sh gap.sh <목적지> <초>
timeout -s INT "$2" ping -D -i 0.1 -W 1 "$1" | awk -F'[][]' '/bytes from/ { if (p && $2 - p > g) g = $2 - p; p = $2 } END { printf "응답이 끊긴 가장 긴 시간 %.1f초\n", g }'
