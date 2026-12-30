# 24-08 실습에서 쓰는 이름들.  cd _examples/24-01 && . ./lib.sh && . ../24-08/more.sh && up
. "$T/../24-03/more.sh"                                                  # sea 5 10    긴 선이 10%를 잃어요
# tap 이름 컴퓨터 카드 필터 [옵션]   그 자리에서 뜨기 시작해요(/tmp/이름.pcap).   untap   모두 멈춰요
tap()   { local f=$1 h=$2 c=$3 e=$4; shift 4; docker exec -d net2401 ip netns exec "$h" sh -c 'f=$1 c=$2 e=$3; shift 3; exec tcpdump -nn -U -i $c -w /tmp/$f.pcap "$@" "$e" 2> /tmp/$f.err' sh "$f" "$c" "$e" "$@"; sleep 0.4; }
untap() { sleep 1.2; town sh -c 'pkill -INT tcpdump; sleep 0.2'; }
# look 이름 [필터]   뜬 것을 짧게 봐요. win과 options는 빼요
look()  { local f=$1; shift; town tcpdump -nn -r /tmp/$f.pcap "$@" 2> /dev/null | sed -E 's/, win [0-9]+//; s/, options \[[^]]*\]//; s/^([0-9:]+\.[0-9]{3})[0-9]*/\1/'; }
# 길의 한가운데(isp)에서 한 방향만 버려요.  lose go | back    found 는 되돌려요
lose()  { local r='ip daddr 198.51.100.20 tcp dport 443'; [ "$1" = back ] && r='ip saddr 198.51.100.20 tcp sport 443'
  on isp nft "add table inet lost; add chain inet lost f { type filter hook forward priority 0; }; add rule inet lost f $r drop"; }
found() { on isp nft delete table inet lost; }
