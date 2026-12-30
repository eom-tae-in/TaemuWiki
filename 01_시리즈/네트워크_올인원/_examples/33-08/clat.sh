# CLAT: 이 기기의 앱이 낸 IPv4 패킷을 IPv6로 바꿔서 통신사의 NAT64로 보내요(RFC 6877)
cat > /run/clat/conf <<C
tun-device clat
ipv4-addr 192.0.0.2
ipv6-addr 2001:db8:1:1::c1
prefix 2001:db8:64::/96
map 192.0.0.1 2001:db8:1:1::c0
data-dir /run/clat
C
sysctl -qw net.ipv4.ip_forward=1 net.ipv6.conf.all.forwarding=1 net.ipv6.conf.all.proxy_ndp=1 net.ipv6.conf.wan.proxy_ndp=1
tayga --mktun -c /run/clat/conf > /dev/null 2>&1; ip link set clat up mtu 1480
ip addr add 192.0.0.1/32 dev clat; ip route add default dev clat src 192.0.0.1; ip -6 route add 2001:db8:1:1::c0/127 dev clat; ip -6 neigh add proxy 2001:db8:1:1::c0 dev wan
ip -6 route replace default via 2001:db8:1:1::1; tayga -c /run/clat/conf; sleep 0.5; echo "CLAT을 켰어요"
