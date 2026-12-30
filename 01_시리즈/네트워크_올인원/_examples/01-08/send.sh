#!/bin/bash
# 정확히 5,000,000바이트를 보내고 eth0의 카운터와 시간을 비교해요
S=/sys/class/net/eth0/statistics
B0=$(cat $S/tx_bytes); P0=$(cat $S/tx_packets); T0=$(date +%s%N)
head -c 5000000 /dev/zero | nc -N 172.28.0.20 7000
T1=$(date +%s%N); B1=$(cat $S/tx_bytes); P1=$(cat $S/tx_packets)
awk -v b=$((B1-B0)) -v p=$((P1-P0)) -v ns=$((T1-T0)) 'BEGIN {
  s = ns / 1e9
  printf "걸린 시간      %.2f초\n", s
  printf "보낸 패킷      %d개, 헤더까지 %d바이트\n", p, b
  printf "처리량         %.2f Mbit/s (헤더 포함)\n", b * 8 / s / 1e6
  printf "Goodput        %.2f Mbit/s (데이터만)\n", 5000000 * 8 / s / 1e6
}'
