# PART 25 실습에서 함께 쓰는 짧은 이름들.  cd _examples/25-01 && . ./lib.sh && up
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch      # Mac의 zsh에서도 bash처럼 읽게 해요
S="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"
# up [dockerd 옵션]    Docker가 깔린 서버 한 대(net2501)와 바깥의 손님을 만들어요. 진짜 인터넷과 내 컴퓨터의 Docker 설정에는 닿지 않아요
up() { mkdir -p "${TMPDIR:-/tmp}/net2501"; local i="${TMPDIR:-/tmp}/net2501"
  docker image inspect netlab-d:1 > /dev/null 2>&1 || docker build -q -t netlab-d:1 "$S" > /dev/null
  docker image inspect shop:1 > /dev/null 2>&1 || docker build -q -t shop:1 "$S/shop" > /dev/null
  [ -s "$i/shop.tar" ] || docker save shop:1 -o "$i/shop.tar"
  docker rm -fv net2501 > /dev/null 2>&1
  docker run -d --init --privileged --name net2501 --hostname server --network none -e DOCKERD_OPTS="$*" -v "$S/..:/ex:ro" -v "$i:/images:ro" "${BOX:-netlab-d:1}" > /dev/null
  server server.sh; }
server() { docker exec -i net2501 "$@"; }                         # server docker ps      서버에서 명령을 돌려요
guest()  { docker exec -i net2501 ip netns exec guest "$@"; }     # guest curl ...        바깥의 손님(203.0.113.10)이 돌려요
down()   { docker rm -fv net2501 > /dev/null 2>&1; }
# run db -p 80:8080    연습용 앱을 그 이름으로 켜요(뒤에 docker run의 옵션을 더 적을 수 있어요).  ips db web    컨테이너마다의 주소
run() { server docker run -d --name "$1" --hostname "$1" "${@:2}" shop:1 > /dev/null && sleep 0.5; }
ips() { server docker inspect -f '{{slice .Name 1}} {{range $n, $v := .NetworkSettings.Networks}} {{$v.IPAddress}} ({{$n}}){{end}}' "$@"; }
# call web http://...    web 컨테이너 안에서 불러 봐요
call() { server docker exec "$1" wget -qO- -T "${3:-3}" "$2"; }
# company 172.18.5.5    바깥에 그 주소의 회사 서버(80번)를 하나 켜요
company() { guest ip addr add "$1/32" dev lo; docker exec -d net2501 ip netns exec guest python3 -m http.server -b "$1" 80; sleep 1; }
