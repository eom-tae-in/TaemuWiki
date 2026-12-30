#!/bin/bash
# 컨테이너 안에 컴퓨터 세 대(a, b, c)와 스위치(sw) 하나를 만들어요.
# 04-01, 04-03, 04-05, 04-06, 04-07, 04-11에서 함께 써요.
set -e
mount -t sysfs s /sys 2>/dev/null || true      # 새 네트워크 공간을 만들기 위한 준비
mount -o remount,rw /proc/sys                  # 컨테이너 안에서만 커널 설정을 바꿀 수 있게 해요

ip link add sw type bridge
i=1
for n in a b c; do
  ip netns add $n
  ip link add $n-port type veth peer name eth0 netns $n          # 가상 케이블: 스위치 쪽 끝이 a-port, 컴퓨터 쪽 끝이 eth0
  ip link set $n-port master sw up
  ip netns exec $n sh -c 'echo 0 > /proc/sys/net/ipv4/ip_forward' # 남의 패킷을 대신 전달하지 않게 해요
  ip -n $n link set lo up
  ip -n $n link set eth0 address 00:00:5e:00:53:0$n up            # 문서용 MAC 주소
  ip -n $n addr add 172.28.20.$i/24 dev eth0
  i=$((i+1))
done
ip link set sw up
