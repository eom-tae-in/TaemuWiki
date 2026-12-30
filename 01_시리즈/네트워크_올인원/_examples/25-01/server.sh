#!/bin/bash
# 상자를 서버 한 대로 꾸며요:  손님(guest) 203.0.113.10 ── 198.51.100.1 ── 198.51.100.20 서버(이 상자, 안에 Docker)
set -e
ip netns add guest; ip -n guest link set lo up; ip link set lo up
ip link add eth0 type veth peer name eth0 netns guest
ip addr add 198.51.100.20/24 dev eth0; ip link set eth0 up; ip route add default via 198.51.100.1
ip -n guest addr add 203.0.113.10/32 dev lo; ip -n guest addr add 192.0.2.53/32 dev lo; ip -n guest addr add 198.51.100.1/24 dev eth0; ip -n guest link set eth0 up
ip -n guest route change 198.51.100.0/24 dev eth0 src 203.0.113.10
ip netns exec guest dnsmasq --conf-file=/ex/25-01/dns.conf
echo "nameserver 192.0.2.53" > /etc/resolv.conf
(dockerd ${DOCKERD_OPTS:-} > /var/log/dockerd.log 2>&1 &)
until docker info > /dev/null 2>&1; do sleep 0.2; done
docker load -q -i /images/shop.tar > /dev/null
