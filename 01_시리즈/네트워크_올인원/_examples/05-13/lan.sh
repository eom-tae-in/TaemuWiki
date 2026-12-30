# 노트북(pc)과 라우터(rt)를 선 하나로 이어요. 라우터는 앞부분 2001:db8:1:1::/64를 알려요
ip netns add pc; ip netns add rt
ip -n pc link add eth0 address 00:00:5e:00:53:0a type veth peer name lan netns rt address 00:00:5e:00:53:01
ip netns exec pc sysctl -qw net.ipv6.conf.all.use_tempaddr=2 net.ipv6.conf.default.use_tempaddr=2 net.ipv6.conf.eth0.use_tempaddr=2
ip netns exec rt sysctl -qw net.ipv6.conf.all.forwarding=1
ip -n rt addr add fe80::1/64 dev lan nodad; ip -n rt addr add 2001:db8:1:1::1/64 dev lan nodad; ip -n rt link set lan up
ip netns exec rt dnsmasq --port=0 --interface=lan --enable-ra --dhcp-range=2001:db8:1:1::,ra-only,64,10m \
  --ra-param=lan,60,300 --pid-file=/run/ra.pid > /dev/null 2>&1
echo "라우터가 준비됐어요"
