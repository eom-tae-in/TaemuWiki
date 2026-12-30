# 28-08에서 더 쓰는 짧은 이름.  . _examples/28-01/lib.sh; . _examples/28-08/more.sh
gw()      { on guest ip neigh show 203.0.113.1; }                                                          # gw            guest가 기억하는 게이트웨이의 MAC
order()   { on guest python3 /ex/28-06/mina.py; }                                                          # order         열 번 주문해요
plug()    { sleep 1.2; on stranger sh -c "sysctl -qw net.ipv4.ip_forward=${1:-0} net.ipv4.conf.eth0.arp_notify=1 net.ipv4.conf.all.send_redirects=0 net.ipv4.conf.eth0.send_redirects=0; ip addr add 203.0.113.1/24 dev eth0; ip link set eth0 address 02:00:00:00:00:99; nstat -n; sleep 0.5"; }   # plug [1]   누가 게이트웨이와 같은 주소를 가진 공유기를 꽂아요. 1이면 받은 것을 진짜 게이트웨이로 넘겨줘요
passed()  { on stranger nstat -z IpForwDatagrams | tail -1; }                                              # passed        남의 공유기를 거쳐 간 패킷 수
listen()  { docker exec -d net28 sh -c "ip netns exec office python3 /ex/28-08/arpwatch.py ${1:-8} > /tmp/arpwatch"; sleep 0.5; on office ping -c 1 -W 1 203.0.113.1 >/dev/null; }   # listen 8   office가 8초 동안 ARP를 들어요
heard()   { docker exec net28 cat /tmp/arpwatch; }                                                         # heard         들은 알림
unplug()  { on stranger sh -c 'ip addr del 203.0.113.1/24 dev eth0; ip link set eth0 address 02:00:00:00:00:66'; on guest ip neigh flush dev eth0; }           # unplug        뽑고 표를 비워요
guardport() { on inet nft -f /ex/28-08/port.nft; }                                                          # guardport     스위치가 게이트웨이인 척하는 ARP를 버려요
freeport()  { on inet nft delete table bridge arpguard; }
pinned()  { on guest ip neigh replace 203.0.113.1 lladdr "$(on inet cat /sys/class/net/people/address)" dev eth0 nud permanent; }   # pinned   guest에 게이트웨이의 MAC을 고정해요
dns()     { docker exec net28 sh /ex/28-08/dns.sh "$1"; }                                                  # dns guard     회사 리졸버를 켜요 (open, guard)
ask()     { on app dig +time=1 +tries=1 @"${2:-10.0.10.1}" "$1" | awk '/status:/ {print $6} /^[^;].*IN/ {print $1, $4, $5} /timed out/ {print "시간 초과"}' | tr '\n' ' '; echo; }   # ask news.example.net [다른 리졸버]
leak()    { on app sh -c 'for i in $(seq 30); do dig +time=1 +tries=1 @10.0.10.1 $(openssl rand -hex 20).far.example.net TXT >/dev/null; done'; }   # leak   긴 이름을 서른 번 물어요(뜻 없는 글자예요)
watchdns() { docker exec net28 python3 /ex/28-08/dnswatch.py /run/dns/inside.log; }                         # watchdns      리졸버의 기록에서 이상한 것을 찾아요
