# PART 22 실습에서 함께 쓰는 짧은 이름들.  cd _examples/22-01 && . ./lib.sh && up
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch      # Mac의 zsh에서도 bash처럼 읽게 해요
L="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"; DC="docker compose -f $L/compose.yaml"
up()   { docker image inspect netlab-c:1 >/dev/null 2>&1 || docker build -q -t netlab-c:1 "$L/../17-01" >/dev/null
  docker image inspect netlab-m:1 >/dev/null 2>&1 || docker build -q -t netlab-m:1 "$L" >/dev/null; $DC up -d --quiet-pull 2>&1 | grep -i error; true; }
on()   { local h=$1; shift; $DC exec -T "$h" "$@"; }             # on rental 명령      그 상자에서 명령을 해요
me()   { on me "$@"; }                                           # me 명령             손님의 컴퓨터에서
# start rental 22-01/Rental.java rental   그 상자에서 자바 프로그램을 (다시) 켜요. 로그는 /tmp/app.log
start() { local h=$1; shift; on "$h" sh -c 'pkill -9 -x java; sleep 0.2; : > /tmp/app.log; java "/ex/$@" > /tmp/app.log 2>&1 & until [ -s /tmp/app.log ]; do sleep 0.2; done' - "$@"; }
stop() { local h; for h; do on "$h" pkill -9 -x java; done; true; }   # stop point           프로그램을 죽여요
# app bike 22-04/bikes [--설정]           스프링 앱을 (다시) 켜요
app()  { local h=$1 j=$2; shift 2; on "$h" sh -c 'pkill -9 -x java; sleep 0.2; : > /tmp/app.log; java -jar "$@" > /tmp/app.log 2>&1 &
  until grep -q "Started\|APPLICATION FAILED\|run failed" /tmp/app.log; do sleep 0.3; done; grep -A5 "APPLICATION FAILED\|run failed" /tmp/app.log; true' - "/ex/$j/target/app.jar" "$@"; }
log()  { on "$1" cat /tmp/app.log; }                             # log rental          그 상자의 기록
# get rental/rent [curl 옵션]   손님이 http://rental:8080/rent를 불러요. 끝에 상태 코드와 걸린 시간을 적어요
get()  { local u=$1; shift; me curl -s -w '\n%{http_code}  %{time_total}초\n' "$@" "http://${u%%/*}:8080/${u#*/}"; }
down() { docker ps -aq --filter name=net2201- | xargs -r docker rm -f >/dev/null 2>&1; $DC down -t 1 >/dev/null 2>&1; }
