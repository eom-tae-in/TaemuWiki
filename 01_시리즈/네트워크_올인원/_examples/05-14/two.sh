# 손님(pc)과 서버(web)를 IPv4와 IPv6 두 길로 이어요. 이름 www.example.com에는 주소가 둘 다 있어요
ip netns add pc; ip netns add web
ip -n pc link add eth0 type veth peer name eth0 netns web
ip -n pc addr add 192.0.2.10/24 dev eth0; ip -n pc addr add 2001:db8:1:1::10/64 dev eth0 nodad; ip -n pc link set eth0 up
ip -n web addr add 192.0.2.20/24 dev eth0; ip -n web addr add 2001:db8:1:1::20/64 dev eth0 nodad; ip -n web link set eth0 up; ip -n web link set lo up
mkdir -p /etc/netns/pc; printf '2001:db8:1:1::20 www.example.com\n192.0.2.20 www.example.com\n' > /etc/netns/pc/hosts
for v in TCP4 "TCP6,ipv6only"; do
  ip netns exec web socat "${v%%,*}-LISTEN:80,fork,reuseaddr${v#TCP?}" SYSTEM:'cat /ex/05-14/ok.txt' > /dev/null 2>&1 < /dev/null &
done
echo "준비됐어요"
