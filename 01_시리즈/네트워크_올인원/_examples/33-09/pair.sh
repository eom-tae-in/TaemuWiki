# 소프트웨어 RDMA 카드 둘.   . pair.sh
modprobe rdma_rxe 2> /dev/null; ip link show ra > /dev/null 2>&1 || { ip link add ra type veth peer name rb; ip addr add 10.8.0.1/24 dev ra; ip addr add 10.8.0.2/24 dev rb; ip link set ra up; ip link set rb up
  rdma link add rx0 type rxe netdev ra; rdma link add rx1 type rxe netdev rb
  for i in all ra rb; do sysctl -qw net.ipv4.conf.$i.rp_filter=0 net.ipv4.conf.$i.accept_local=1; done; }        # 한 리눅스 안의 두 카드가 진짜 선으로 오가게 해요
cd "$(dirname "${BASH_SOURCE[0]}")"
# put 글 | put 글 틀린열쇠 | put size=1000000     rx1이 메모리를 열고 가만히 있는 동안 rx0이 써요
put() { timeout 40 python3 rdma.py wait rx1 10.8.0.2 > /tmp/wait & sleep 2.5; timeout 30 python3 rdma.py write rx0 10.8.0.2 "$@"; wait $!; cut -c1-60 /tmp/wait; }
# 받는 쪽 문에서 $2%를 버리고 세요.   drop "ip netns exec tb" 1
drop() { $1 nft 'add table ip z; delete table ip z; add table ip z; add counter ip z in; add counter ip z out; add chain ip z c { type filter hook prerouting priority -300; }'
  $1 nft "add rule ip z c ip daddr $3 counter name in"; [ "$2" = 0 ] || $1 nft "add rule ip z c ip daddr $3 numgen random mod 1000 < $(($2 * 10)) counter name out drop"; }
seen() { $2 nft list counters | awk -v l="$1" '/packets/ { n[++k] = $2 } END { printf "%s: 보낸 패킷 %d, 잃은 것 %d\n", l, n[1], n[2] }'; $2 nft delete table ip z; }
# lose 1       1%를 잃는 길로 RDMA가 100만 바이트를 써요
lose() { drop "" $1 10.8.0.2; put size=1000000 > /tmp/said; seen "RDMA, $1%" ""; head -1 /tmp/said; }
# tcp 1        같은 길로 TCP가 같은 크기를 보내요. 잃은 것만 골라 다시 보내요(SACK)
tcp() { ip netns list | grep -q ta || { ip netns add ta; ip netns add tb; ip link add e0 netns ta type veth peer name e0 netns tb; for i in a b; do ip -n t$i link set lo up; ip -n t$i link set e0 up; ip netns exec t$i ethtool -K e0 tso off gso off gro off > /dev/null 2>&1; done
    ip -n ta addr add 10.7.0.1/24 dev e0; ip -n tb addr add 10.7.0.2/24 dev e0; ip -n ta route replace 10.7.0.0/24 dev e0 src 10.7.0.1 advmss 1036; ip -n tb route replace 10.7.0.0/24 dev e0 src 10.7.0.2 advmss 1036; }
  drop "ip netns exec tb" $1 10.7.0.2
  ip netns exec tb timeout 25 python3 -c 'import socket; c = socket.create_server(("", 7472)).accept()[0]; n = 0
while n < 1000000: n += len(c.recv(65536))
c.sendall(b"!")' & sleep 1.5; ip netns exec ta timeout 25 python3 -c 'import socket; s = socket.create_connection(("10.7.0.2", 7472)); s.sendall(bytes(1000000)); s.recv(1)'; wait $!; seen "TCP, $1%" "ip netns exec tb"; }
