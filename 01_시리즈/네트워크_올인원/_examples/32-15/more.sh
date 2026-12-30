# 32-15의 실습에서만 쓰는 이름들.  cd _examples/32-15 && . ./more.sh && up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../32-01/lib.sh"
two()   { export SHUTDOWN="${2:-graceful}"; dc up -d --scale "$1=1" "$1"; dc up -d --scale "$1=2" --no-recreate "$1"; sleep 12; dc restart -t 1 gateway; ready; load 10 3 > /dev/null; }      # two rental immediate    대여 앱을 두 대로. 끄는 방법은 graceful(기본)이나 immediate
later() { ( sleep "$1"; shift; "$@" ) & }                                                # later 3 leave rental   3초 뒤에
leave() { docker stop -t "${2:-30}" "net32-$1-2" > /dev/null; }                          # leave rental 30    둘째에게 그만하라고 하고 30초까지 기다려요(SIGTERM)
# polite rental 5      앱이 "이번이 끝이에요"를 답에 붙이게 하고, 새 연결을 막아(목록에서 빠진 자리) 5초 뒤에 꺼요
polite() { me wget -qO- --post-data= "http://net32-$1-2:8080/leaving"; docker run --rm --network "container:net32-$1-2" --cap-add NET_ADMIN netlab-d:1 iptables -I INPUT -p tcp --dport 8080 --syn -j REJECT --reject-with tcp-reset; sleep "$2"; leave "$1"; }
crash() { docker kill "net32-$1-2" > /dev/null; }                                        # crash rental       둘째를 바로 죽여요(SIGKILL)
both()  { echo "지자체의 승인 $(me wget -qO- http://outside:9000/city/count | tr -dc 0-9)건, 우리 DB의 대여 $(dc exec -T db mariadb -ubike -ppractice bike -Ne 'SELECT count(*) FROM rentals')건"; }
drain() { me wget -qO- --post-data= "http://net32-live-2:8080/leave?sec=$1"; echo; leave live; }                     # drain 10     화면을 10초에 나눠 보내고 꺼요
trip()  { me python3 /ex/32-15/trip.py "$@"; }                                           # trip 20 12 1      1초에 20명이 12초 동안 빌리고 반납해요. 안 되면 같은 번호로 한 번 더
stay()  { ( sleep 4; load 10 "$2" 100 > /dev/null ) & me python3 /ex/32-15/stay.py "$@"; wait; }     # stay 300 15 now    화면 300개를 15초 동안. 끊기면 바로(now) 또는 5 → 0~5초 뒤에 다시 붙어요
unpaid() { local i; for i in $(seq "$1"); do dc exec -T db mariadb -ubike -ppractice bike -Ne "SELECT (SELECT count(*) FROM rentals WHERE state = 'PAID') - (SELECT count(*) FROM done)" | tr '\n' ' '; sleep 1; done; echo; }     # unpaid 20    결제됐는데 마일리지를 아직 안 쌓은 수를 1초마다
