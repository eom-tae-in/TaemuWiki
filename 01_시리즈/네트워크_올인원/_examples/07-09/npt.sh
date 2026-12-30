# 07-09: 집(pc), 라우터(rt), 바깥 서버(web)를 상자 하나 안에 만들고, 라우터에서 접두사만 바꿔요(NPTv6)
#   pc fd01:203:405:1::1234 ── rt ── web 2001:db8:ffff::80      바깥에서 본 우리 집은 2001:db8:1::/48
set -e
for n in pc rt web; do ip netns add $n; done
ip -n pc link add eth0 type veth peer name lan netns rt
ip -n web link add eth0 type veth peer name wan netns rt
ip netns exec rt sysctl -qw net.ipv6.conf.all.forwarding=1
ip -n pc addr add fd01:203:405:1::1234/64 dev eth0 nodad
ip -n rt addr add fd01:203:405:1::1/64 dev lan nodad
ip -n rt addr add 2001:db8:ffff::1/64 dev wan nodad
ip -n web addr add 2001:db8:ffff::80/64 dev eth0 nodad
for p in "pc eth0" "rt lan" "rt wan" "web eth0"; do
  set -- $p; ip -n $1 link set $2 up; ip netns exec $1 ethtool -K $2 tx off > /dev/null
done
ip -n pc route add default via fd01:203:405:1::1
ip -n web route add 2001:db8:1::/48 via 2001:db8:ffff::1

# 나갈 때는 출발지의 앞 48비트를, 들어올 때는 목적지의 앞 48비트를 바꿔요. 연결을 기억하지 않아요
ip netns exec rt ip6tables -t mangle -A POSTROUTING -o wan -s fd01:203:405::/48 \
  -j SNPT --src-pfx fd01:203:405::/48 --dst-pfx 2001:db8:1::/48
ip netns exec rt ip6tables -t mangle -A PREROUTING -i wan -d 2001:db8:1::/48 \
  -j DNPT --src-pfx 2001:db8:1::/48 --dst-pfx fd01:203:405::/48

# 누가 접속했는지 답하는 서버를 양쪽에 켜요
for n in pc web; do
  ip netns exec $n socat TCP6-LISTEN:8080,fork,reuseaddr \
    EXEC:"sh /ex/07-09/conf/who6.sh $n" < /dev/null > /dev/null 2>&1 &
done
echo "준비됐어요"
