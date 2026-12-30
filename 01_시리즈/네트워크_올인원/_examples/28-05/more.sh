# 28-05에서 더 쓰는 짧은 이름.  . _examples/28-01/lib.sh; . _examples/28-05/more.sh
wg()   { docker exec net28 sh /ex/28-05/wg.sh "$@"; }                                                     # wg                 노트북과 회사를 WireGuard로 이어요 (wg 0.0.0.0/0 이면 모두 터널로)
ike()  { docker exec net28 sh /ex/28-05/ike.sh; }                                                         # ike                노트북과 회사를 IPsec(IKEv2)으로 이어요
wire() { docker exec -d net28 sh -c "timeout ${1:-6} ip netns exec inet tcpdump -l -nni to-fw 'udp port 51820 or udp port 500 or udp port 4500' > /tmp/wire 2>/dev/null"; sleep 1; }  # wire 6   인터넷 길목에서 6초 동안 봐요
seen() { docker exec net28 sh -c "cut -c1-118 /tmp/wire | head -${1:-8}"; }                                # seen 8             길목에서 본 것의 앞 여덟 줄
move() { docker exec net28 sh -c "ip -n office addr flush dev eth0; ip -n office addr add 203.0.113.201/24 dev eth0; ip -n office route add default via 203.0.113.1"; }              # move   노트북의 바깥 주소를 바꿔요
lost() { docker exec net28 sh -c 'ip netns exec fw wg set wg-fw peer "$(cat /run/wg/office.pub)" remove'; }  # lost               잃어버린 노트북의 열쇠를 회사 쪽에서 빼요
