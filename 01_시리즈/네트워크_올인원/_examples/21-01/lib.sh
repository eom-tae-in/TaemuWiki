# PART 21 실습에서 함께 쓰는 짧은 이름들.  cd _examples/21-01 && . ./lib.sh && up 20
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch      # Mac의 zsh에서도 bash처럼 읽게 해요
L="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"; DC="docker compose -f $L/compose.yaml"
# up [왕복 ms]        손님(me)과 서버(srv)를 켜요. 왕복 시간을 안 적으면 0이에요
up() { docker image inspect netlab-c:1 >/dev/null 2>&1 || docker build -q -t netlab-c:1 "$L/../17-01" >/dev/null
  docker image inspect netlab:1 >/dev/null 2>&1 || docker build -q -t netlab:1 "$L/../00-04" >/dev/null
  $DC up -d --quiet-pull 2>&1 | grep -i error; rtt "${1:-0}"; }
rtt() { $DC exec -T me-line bash -c "until echo 'delay $(awk "BEGIN {print $1 / 2}")' | socat - TCP:172.28.85.2:7777; do sleep 0.3; done" >/dev/null 2>&1; }
me()  { $DC exec -T me "$@"; }                                 # me 명령    손님의 컴퓨터에서
srv() { $DC exec -T srv "$@"; }                                # srv 명령   서버에서
# run 21-01/Rent.java [값]   서버에서 자바 프로그램을 (다시) 켜요. 로그는 /tmp/app.log
run() { srv sh -c 'pkill -9 -x java; sleep 0.3; : > /tmp/app.log; java "/ex/$@" > /tmp/app.log 2>&1 & until [ -s /tmp/app.log ]; do sleep 0.2; done' - "$@"; }
# app 21-02/shop [--설정=값]  스프링 앱을 (다시) 켜요
app() { local j=$1; shift; srv sh -c 'pkill -9 -x java; sleep 0.3; : > /tmp/app.log; java -jar "$@" > /tmp/app.log 2>&1 &
  until grep -q "Started\|APPLICATION FAILED" /tmp/app.log 2>/dev/null; do sleep 0.3; done; grep -A5 "APPLICATION FAILED" /tmp/app.log; true' - "/ex/$j/target/app.jar" "$@"; }
# twin 21-02/shop 8082        같은 앱을 다른 포트에 한 대 더 켜요
twin() { srv sh -c 'java -jar "$1" --server.port=$2 > /tmp/twin.log 2>&1 & until grep -q Started /tmp/twin.log 2>/dev/null; do sleep 0.3; done' - "/ex/$1/target/app.jar" "$2"; }
# front 21-02/nginx.conf      서버의 앱 앞에 nginx를 세워요. 기록은 frontlog로 봐요
front() { docker rm -f net2101-front >/dev/null 2>&1; docker run -d --name net2101-front --network "container:$($DC ps -q srv-line)" \
  -v "$L/../$1:/etc/nginx/nginx.conf:ro" nginx:1.30 >/dev/null; sleep 1; }
frontlog() { docker logs net2101-front 2>/dev/null; }
applog() { srv cat /tmp/app.log; }
# get /주소 [curl 옵션]   손님이 api.example.com을 불러요. 끝에 상태 코드와 걸린 시간을 적어요. 앱(8080)이 아닌 문은 P=80 get /주소
get() { local u=$1; shift; me curl -s -w '\n%{http_code}  %{time_total}초\n' "$@" "http://api.example.com:${P:-8080}$u"; }
# put 메서드 /주소 'JSON' [curl 옵션]   JSON을 실어 보내요
put() { local m=$1 u=$2 b=$3; shift 3; get "$u" -X "$m" -H 'Content-Type: application/json' -d "$b" "$@"; }
down() { docker rm -f net2101-front net2101-rabbit net2101-kafka net2101-mysql net2101-store >/dev/null 2>&1; $DC down -t 1 >/dev/null 2>&1; }
