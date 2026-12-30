# PART 23 실습에서 함께 쓰는 짧은 이름들.  cd _examples/23-01 && . ./lib.sh && up 1
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch      # Mac의 zsh에서도 bash처럼 읽게 해요
L="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"; DC="docker compose -f $L/compose.yaml"
# up [왕복 ms]        앱(app)과 데이터 서버(data)를 켜요. 왕복 시간을 안 적으면 0이에요
up() { docker image inspect netlab-c:1 >/dev/null 2>&1 || docker build -q -t netlab-c:1 "$L/../17-01" >/dev/null
  docker image inspect netlab-m:1 >/dev/null 2>&1 || docker build -q -t netlab-m:1 "$L/../22-01" >/dev/null
  docker image inspect netlab:1 >/dev/null 2>&1 || docker build -q -t netlab:1 "$L/../00-04" >/dev/null
  $DC up -d --quiet-pull 2>&1 | grep -i error; rtt "${1:-0}"; }
line() { $DC exec -T app-line bash -c "until echo '$*' | socat - TCP:172.28.87.2:7777; do sleep 0.3; done" >/dev/null 2>&1; }   # line cut 1   회선의 성질을 바꿔요
rtt()  { line "delay $(awk "BEGIN {print $1 / 2}")"; }           # rtt 20              왕복 시간을 20ms로
app()  { $DC exec -T app "$@"; }                                 # app 명령            앱의 컴퓨터에서
data() { $DC exec -T data "$@"; }                                # data 명령           데이터 서버에서
# box redis redis:8.4 [도커 옵션 --] [명령]   데이터 서버의 네트워크를 쓰는 컨테이너를 켜요
box()  { local n=$1 i=$2 o=(); shift 2; while [ $# -gt 0 ]; do [ "$1" = -- ] && { shift; break; }; o+=("$1"); shift; done
  docker rm -f "net2301-$n" >/dev/null 2>&1; docker run -d --name "net2301-$n" --network "container:$($DC ps -q data-line)" "${o[@]}" "$i" "$@" >/dev/null; }
redis_on() { box redis redis:8.4 -- redis-server --save "" --bind 10.0.20.30 --protected-mode no "$@"; until r ping 2>/dev/null | grep -q PONG; do sleep 0.2; done; }   # redis_on [--설정 값]
r()    { docker exec -i net2301-redis redis-cli -h 10.0.20.30 "$@"; }   # r get bike:7        Redis 옆에서 바로 명령해요
kv()   { app java --enable-native-access=ALL-UNNAMED -cp '/ex/23-01/kv/target/classes:/ex/23-01/kv/target/lib/*' "lab.$1" "${@:2}"; }   # kv Share   앱에서 자바 프로그램을 돌려요
down() { docker ps -aq --filter name=net2301- | xargs -r docker rm -f >/dev/null 2>&1; $DC down -t 1 >/dev/null 2>&1; }
