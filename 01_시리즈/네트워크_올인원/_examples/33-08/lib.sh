# 33-08 실습. IPv6만 있는 통신사의 휴대전화로 옛 서버와 새 서버에 가 봐요.  cd _examples/33-08 && . ./lib.sh && up
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch
E8="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"
# 도커의 커널에 IPv6가 없으면 V6_RUN에 IPv6가 되는 리눅스에서 명령을 돌리는 방법을 넣어요
box() { ${V6_RUN:-docker exec -i net3308} "$@" < /dev/null; }
on() { box ip netns exec "$@"; }
up() { if [ -z "${V6_RUN:-}" ]; then docker image inspect netlab-6:1 > /dev/null 2>&1 || docker build -q -t netlab-6:1 "$E8" > /dev/null; down
    docker run -d --init --name net3308 --network none --privileged -v "$E8/..:/ex:ro" netlab-6:1 > /dev/null; fi
  box test -e /proc/net/if_inet6 || { echo "이 리눅스 커널에는 IPv6가 없어요. 주소와 표 실험(addr, db, edge)만 할 수 있어요"; return 1; }
  box bash -c 'echo 128 > /run/unit; setsid bash /ex/33-08/world.sh'; }
down() { docker rm -f edge3308 > /dev/null 2>&1; [ -n "${V6_RUN:-}" ] || docker rm -f net3308 > /dev/null 2>&1; }
# go phone http://old.example.com/      휴대전화에서 불러요
go() { on "$1" curl -sS -m 3 "$2" 2>&1 | sed 's/^curl: ([0-9]*) /실패: /'; }
name() { on phone dig +short "$1" AAAA; }                 # name old.example.com
# clat phone on     휴대전화 안에 IPv4 손님을 위한 변환기(CLAT)를 켜요
clat() { on "$1" sh /ex/33-08/clat.sh; }
# many 20 5        주소를 20개로 늘려 주소마다 5번씩 /limit을 불러요.   unit 128|64 는 세는 단위
many() { on phone sh /ex/33-08/many.sh "$1" "$2"; }
# wall ip | inet | off     api 서버의 관리 화면(8080)을 막아요. ip는 IPv4만, inet은 둘 다 보는 규칙이에요
wall() { on api nft 'table ip w; delete table ip w; table inet w; delete table inet w'
  [ "$1" = off ] || on api nft "add table $1 w; add chain $1 w in { type filter hook input priority 0; }; add rule $1 w in tcp dport 8080 reject with tcp reset"; echo "8080을 막는 규칙: $1"; }
unit() { box sh -c "echo $1 > /run/unit"; echo "세는 단위: /$1"; }
# 아래 셋은 IPv6가 없는 도커에서도 돼요
addr() { docker run --rm -v "$E8":/w:ro eclipse-temurin:25-jdk java /w/Addr.java; }     # Java가 주소를 다루는 법
db() { docker run -d --rm --name db3308 -e MARIADB_ROOT_PASSWORD=pw mariadb:11.8 > /dev/null
  until docker exec db3308 mariadb -h127.0.0.1 -uroot -ppw -e 'select 1' > /dev/null 2>&1; do sleep 1; done
  docker exec -i db3308 mariadb -uroot -ppw -t --force < "$E8/six.sql" 2>&1 | grep -v "^-*$"; docker rm -f db3308 > /dev/null; }
# edge one | home      nginx가 주소마다(one), 또는 /64마다(home) 셀 때 주소별로 10번씩 불러요
edge() { docker rm -f edge3308 > /dev/null 2>&1; docker run -d --rm --name edge3308 -v "$E8/limit.conf:/etc/nginx/conf.d/default.conf:ro" nginx:1.30 > /dev/null; sleep 1
  for a in 2001:db8:1:1::1001 2001:db8:1:1::1002 2001:db8:1:1::1003 2001:db8:1:2::10 203.0.113.64; do
    printf '%-20s 통과 ' $a; docker exec edge3308 curl -s -o /dev/null -w '%{http_code}\n' -H "X-Forwarded-For: $a" "http://127.0.0.1/$1?[1-10]" | grep -c 200; done; }
