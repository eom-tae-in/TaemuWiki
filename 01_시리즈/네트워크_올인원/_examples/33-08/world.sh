# 휴대전화 통신사(IPv6만)와 인터넷.   phone, phone2 - isp(NAT64, DNS64) - net - old(IPv4만), api(둘 다)
set -e
for n in phone phone2 isp net old api; do ip netns add $n; ip -n $n link set lo up; done
wire() { ip link add $2 netns $1 type veth peer name $4 netns $3; ip -n $1 link set $2 up; ip -n $3 link set $4 up; ip netns exec $1 ethtool -K $2 tx off > /dev/null; ip netns exec $3 ethtool -K $4 tx off > /dev/null; }
six() { ip -n $1 addr add $2 dev $3 nodad; }
for n in isp net; do ip netns exec $n sysctl -qw net.ipv4.ip_forward=1 net.ipv6.conf.all.forwarding=1; done
wire phone wan isp p1;  six phone 2001:db8:1:1::10/64 wan;  six isp 2001:db8:1:1::1/64 p1;  ip -n phone route add default via 2001:db8:1:1::1
wire phone2 wan isp p2; six phone2 2001:db8:1:2::10/64 wan; six isp 2001:db8:1:2::1/64 p2; ip -n phone2 route add default via 2001:db8:1:2::1
wire isp out net west; six isp 2001:db8:f::2/64 out; six net 2001:db8:f::1/64 west; ip -n isp addr add 203.0.113.2/30 dev out; ip -n net addr add 203.0.113.1/30 dev west
ip -n isp route add default via 2001:db8:f::1; ip -n isp route add default via 203.0.113.1; ip -n net route add 2001:db8:1::/48 via 2001:db8:f::2; ip -n net route add 203.0.113.64/32 via 203.0.113.2
wire net toold old wan; ip -n net addr add 198.51.100.1/30 dev toold; ip -n old addr add 198.51.100.2/30 dev wan; ip -n old addr add 198.51.100.20/32 dev lo; ip -n old route add default via 198.51.100.1; ip -n net route add 198.51.100.20/32 via 198.51.100.2
wire net toapi api wan; six net 2001:db8:2::1/64 toapi; six api 2001:db8:2::21/64 wan; ip -n api route add default via 2001:db8:2::1
ip -n net addr add 198.51.100.5/30 dev toapi; ip -n api addr add 198.51.100.6/30 dev wan; ip -n api addr add 198.51.100.21/32 dev lo; ip -n api route add default via 198.51.100.5; ip -n net route add 198.51.100.21/32 via 198.51.100.6

# NAT64: tayga가 IPv6 손님마다 안쪽 IPv4를 하나씩 주고, 나갈 때 nft가 공인 주소 하나로 모아요
mkdir -p /run/nat64 /run/clat /run/dns; cat > /run/nat64/conf <<C
tun-device nat64
ipv4-addr 10.64.0.1
ipv6-addr 2001:db8:65::2
prefix 2001:db8:64::/96
dynamic-pool 10.64.0.0/16
data-dir /run/nat64
C
ip netns exec isp tayga --mktun -c /run/nat64/conf > /dev/null 2>&1; ip -n isp link set nat64 up; ip -n isp addr add 10.64.0.1/32 dev nat64; ip -n isp addr add 2001:db8:65::1/128 dev nat64; ip -n isp route add 2001:db8:65::2/128 dev nat64
ip -n isp route add 10.64.0.0/16 dev nat64; ip -n isp route add 2001:db8:64::/96 dev nat64
ip netns exec isp tayga -c /run/nat64/conf
ip netns exec isp nft 'add table ip n; add chain ip n p { type nat hook postrouting priority 100; }; add rule ip n p ip saddr 10.64.0.0/16 oifname "out" snat to 203.0.113.64'
ip -n isp addr add 203.0.113.64/32 dev lo

# DNS64: AAAA가 없는 이름에는 통신사의 앞자리(2001:db8:64::) 뒤에 IPv4를 붙여 만들어 줘요
cat > /run/dns/zone <<C
\$TTL 60
@ SOA ns ns 1 60 60 60 60
@ NS ns
ns AAAA 2001:db8:1:1::1
old A 198.51.100.20
api A 198.51.100.21
api AAAA 2001:db8:2::21
C
cat > /run/dns/conf <<C
options { directory "/run/dns"; pid-file "/run/dns/pid"; listen-on-v6 { any; }; listen-on { none; }; recursion no; dns64 2001:db8:64::/96 { clients { any; }; }; };
zone "example.com" { type primary; file "/run/dns/zone"; };
C
ip netns exec isp named -c /run/dns/conf
mkdir -p /etc/netns/phone /etc/netns/phone2; echo "nameserver 2001:db8:1:1::1" | tee /etc/netns/phone/resolv.conf > /etc/netns/phone2/resolv.conf
ip netns exec old python3 /ex/33-08/server.py old > /run/old.log 2>&1 &
ip netns exec api python3 /ex/33-08/server.py api > /run/api.log 2>&1 &
for n in old api; do for i in $(seq 40); do ip netns exec $n ss -ltnH | grep -q ":80 " && break; sleep 0.2; done; done; echo "통신사와 서버가 켜졌어요"
