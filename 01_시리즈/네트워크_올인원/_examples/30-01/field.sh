#!/bin/bash
# 상자 하나 안에 컴퓨터 다섯 대를 만들어요. gw를 지나야 서로 만나요
#   app 10.0.10.87 ┐
#   app2 10.0.11.88 ┼─ gw(라우터) ─┬─ dns 10.0.0.2
#                                  ├─ db  10.0.20.40
#                                  └─ pay 198.51.100.77 (바깥의 결제사)
set -e
mount -o remount,rw /proc/sys
wire() { # wire 이름 주소/길이 라우터쪽주소/길이
  ip netns add "$1"; ip -n "$1" link set lo up; mkdir -p "/etc/netns/$1"; echo "nameserver 10.0.0.2" > "/etc/netns/$1/resolv.conf"
  ip link add eth0 netns "$1" type veth peer name "$1" netns gw
  ip -n "$1" addr add "$2" dev eth0; ip -n gw addr add "$3" dev "$1"; ip -n "$1" link set eth0 up; ip -n gw link set "$1" up
  ip -n "$1" route add default via "${3%/*}"; }
ip netns add gw; ip -n gw link set lo up; ip netns exec gw sysctl -qw net.ipv4.ip_forward=1
wire app 10.0.10.87/24 10.0.10.1/24; wire app2 10.0.11.88/24 10.0.11.1/24; wire dns 10.0.0.2/24 10.0.0.1/24
wire db 10.0.20.40/24 10.0.20.1/24; wire pay 198.51.100.77/24 198.51.100.1/24
mkdir -p /run/field /tmp/c; cp /field/names.conf /run/field/names.conf
ip netns exec dns dnsmasq --conf-file=/run/field/names.conf --log-facility=/run/field/dns.log --pid-file=/run/field/dns.pid
javac -encoding UTF-8 -d /tmp/c /field/*.java
