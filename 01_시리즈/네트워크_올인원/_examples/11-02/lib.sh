# DNS 실습에서 함께 쓰는 짧은 이름들.  . ./lib.sh
DC="docker compose -f compose.yaml -f slow.yaml"
pc() { $DC exec -T pc "$@"; }                 # 내 컴퓨터에서 실행
forget() { $DC exec -T resolver rndc flush; } # 리졸버의 기억을 모두 지워요
# record 4: 리졸버가 주고받는 패킷을 4초 동안 적어요
record() { $DC exec -d watch sh -c "timeout $1 tcpdump -ni eth0 -ttttt port 53 > /tmp/w.txt 2> /dev/null"; sleep 1; }
show() { $DC exec -T watch cat /tmp/w.txt; }
# change api 60 A 198.51.100.21: example.com의 원본을 고쳐요.  remove api A: 지워요
update() { printf 'zone example.com\n%s\nsend\n' "$1" | $DC exec -T ns1 nsupdate -l; }
change() { update "update delete $1.example.com. $3
update add $1.example.com. $2 $3 $4"; }
remove() { update "update delete $1.example.com. $2"; }
