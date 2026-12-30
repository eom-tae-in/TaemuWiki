# 32-17에서 쓰는 짧은 이름들.  cd _examples/32-17 && . ./trip.sh && trip_up
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch
D17="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"
tc() { docker compose --progress quiet -f "$D17/compose.yaml" ${MORE17:+-f "$MORE17"} "$@"; }
on() { tc exec -T "$@"; }
# trip_up    인증서를 만들고 스물한 자리를 켜요
trip_up() { (cd "$D17/../20-12" && . ./trip.sh && certs); (. "$D17/../32-01/lib.sh"; certs); tc up -d; until login; do sleep 2; done; }
trip_down() { tc down -v -t 1; }
# login    mina로 로그인해서 토큰을 T에 담아요. 15분 동안 써요
login() { T=$(on pc curl -s -m 10 --cacert /c/api.crt -H 'Content-Type: application/json' -d '{"user":"mina","password":"mina-pw"}' https://api.example.com/login | sed -n 's/.*"access_token":"\([^"]*\)".*/\1/p'); [ -n "$T" ]; }
# ask       노트북에서 자전거 123번을 물어요. 뒤에 curl 옵션을 더 적을 수 있어요
ask() { on pc curl -sS -m 20 --rate 1/s --cacert /c/api.crt --local-port 53124 -H "Authorization: Bearer $T" "$@" https://api.example.com/bikes/123; }
CLOCK='\n이름 %{time_namelookup}  TCP %{time_connect}  TLS %{time_appconnect}  첫 글자 %{time_starttransfer}  끝 %{time_total}초\n'
# afresh    앱을 데운 뒤 70초를 쉬어요. 안 쓰는 연결이 모두 닫혀서, 다음 요청이 처음부터 새로 맺어요. 노트북은 다시 켜서 ARP 기억을 비워요
afresh() { on pc sh -c "for i in \$(seq 100); do curl -s --cacert /c/api.crt -H 'Authorization: Bearer $T' https://api.example.com/bikes/\$i > /dev/null; done"; tc restart -t 1 pc; sleep 70; on redis-app redis-cli flushall > /dev/null; on home ip neigh flush all; }
# catch 이름 명령…     모든 자리에서 패킷을 뜨면서 명령을 하고, 시각 차례로 모아 /tmp/trip32.이름 에 둬요
catch() { local n name="$1"; shift; rm -rf /tmp/trip32.d; mkdir -p /tmp/trip32.d
          for n in pc:eth0 home:eth1 cdn:eth0 lb:eth0 lb:eth1 gw:eth0 station:eth0; do ( on "${n%:*}" timeout 6 tcpdump -tt -nne -l -s 0 -i "${n#*:}" 'not udp port 5353 and not ip6' 2> /dev/null | sed "s/^/$n /" > "/tmp/trip32.d/$n" ) & done
          sleep 2.5; "$@"; wait; cat /tmp/trip32.d/* | sort -k2,2 -s > "/tmp/trip32.$name"; }
# story one     떠 둔 패킷에서 큰 일만 골라 시각과 함께 적어요
story() { on ai-app python3 /w/story.py < "/tmp/trip32.$1"; }
# twice         첫 요청과, 같은 연결로 1초 뒤에 묻는 두 번째 요청
twice() { ask -w "$CLOCK" https://api.example.com/bikes/123; }
# changed       한 번 더 물으면서, 공유기와 서비스가 주소를 바꿔 적어 둔 기록을 봐요
changed() { local n; on redis-app redis-cli flushall > /dev/null; on pc curl -s -o /dev/null --cacert /c/api.crt -H "Authorization: Bearer $T" https://api.example.com/bikes/123 & sleep 0.12
            for n in home gw station; do echo "== $n"; on "$n" conntrack -L -p tcp 2> /dev/null | grep -E ' dport=(443|80) ' | grep ESTABLISHED | sed -E 's/^tcp +6 [0-9]+ //; s/ mark=.*//'; done; wait; }
