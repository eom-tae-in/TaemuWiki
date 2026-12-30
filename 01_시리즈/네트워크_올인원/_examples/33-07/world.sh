# 손님(이 컨테이너) - 길(mid) - 서버(srv)
ip netns add mid; ip netns add srv; ip link set lo up; ip -n srv link set lo up
ip link add eth0 type veth peer name near netns mid; ip link add eth0 netns srv type veth peer name far netns mid
ip addr add 10.0.7.1/24 dev eth0; ip -n srv addr add 10.0.7.2/24 dev eth0
ethtool -K eth0 tx off gso off tso off gro off > /dev/null; ip netns exec srv ethtool -K eth0 tx off gso off tso off gro off > /dev/null
for c in near far; do ip -n mid link set $c up; done; ip link set eth0 up; ip -n srv link set eth0 up
ip netns exec srv sysctl -qw net.ipv4.tcp_congestion_control=cubic 2> /dev/null
echo "delay=0 loss=0" > /run/road; ip netns exec mid python3 /ex/30-16/road.py &
cd /srv && ip netns exec srv sh -c 'exec /srv/bike > /srv/log 2>&1' &
sleep infinity
