#!/bin/bash
# 스위치 두 대(sw1, sw2)를 케이블 두 개(l1, l2)로 이어 고리를 만들어요.
# 사용: loop.sh 0 (STP 끔)  또는  loop.sh 1 (STP 켬)
set -e
mount -t sysfs s /sys 2>/dev/null || true      # 새 네트워크 공간을 만들기 위한 준비

for s in sw1 sw2; do ip link add $s type bridge stp_state $1 forward_delay 400; done   # 400 = 4초
for l in l1 l2; do
  ip link add ${l}a type veth peer name ${l}b
  ip link set ${l}a master sw1; ip link set ${l}b master sw2
done
for i in 1 2; do
  ip netns add p$i
  ip link add p$i-port type veth peer name eth0 netns p$i
  ip link set p$i-port master sw$i up
  ip -n p$i addr add 172.28.17.$i/24 dev eth0
  ip -n p$i link set eth0 up
done
for l in l1a l1b l2a l2b sw1 sw2; do ip link set $l up; done
