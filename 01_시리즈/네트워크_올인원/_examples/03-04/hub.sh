#!/bin/bash
# 컨테이너 안에 컴퓨터 세 대(a, b, c)와 상자 하나(box)를 만들어요.
set -e
ip link add box type bridge
for n in a b c; do
  ip netns add $n
  ip link add $n-port type veth peer name eth0 netns $n
  ip link set $n-port master box up
  ip -n $n link set lo up
  ip -n $n link set eth0 up
done
ip link set box up
ip -n a addr add 172.28.15.1/24 dev eth0
ip -n b addr add 172.28.15.2/24 dev eth0
ip -n c addr add 172.28.15.3/24 dev eth0
