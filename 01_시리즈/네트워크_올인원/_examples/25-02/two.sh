#!/bin/bash
# 서버를 한 대 더 켜요.  서버(이 상자) 10.0.10.1 ── 10.0.10.2 두 번째 서버(안에 Docker가 따로 하나 더)
ip netns add s2; ip link add to2 type veth peer name eth0 netns s2
ip addr add 10.0.10.1/24 dev to2; ip link set to2 up; ip -n s2 addr add 10.0.10.2/24 dev eth0
ip -n s2 link set eth0 up; ip -n s2 link set lo up; ip -n s2 route add default via 10.0.10.1
mkdir -p /var/lib/docker/two /run/two
(nsenter --net=/run/netns/s2 dockerd --data-root /var/lib/docker/two --exec-root /run/two -H unix:///run/two.sock --pidfile /run/two.pid > /var/log/two.log 2>&1 &)
until docker -H unix:///run/two.sock info > /dev/null 2>&1; do sleep 0.2; done
docker -H unix:///run/two.sock load -q -i /images/shop.tar > /dev/null
