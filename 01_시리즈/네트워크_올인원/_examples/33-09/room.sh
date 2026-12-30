# 컴퓨터 $1대를 스위치 하나에 100Mbps로 이어요
ip link add sw type bridge; ip link set sw up
for i in $(seq 0 $(($1 - 1))); do ip netns add g$i; ip link add p$i type veth peer name eth0 netns g$i; ip link set p$i master sw up; ip -n g$i link set lo up; ip -n g$i link set eth0 up; ip -n g$i addr add 10.9.0.$((10 + i))/24 dev eth0
  ip netns exec g$i ethtool -K eth0 tso off gso off gro off > /dev/null 2>&1; ethtool -K p$i tso off gso off gro off > /dev/null 2>&1; done
rate() { tc qdisc replace dev p$1 root tbf rate ${2}mbit burst 32kb latency 100ms; ip netns exec g$1 tc qdisc replace dev eth0 root tbf rate ${2}mbit burst 32kb latency 100ms; }
