# HTTP 상태 코드의 장애(30-24부터 30-34까지)에서 함께 쓰는 짧은 이름들.  cd _examples/30-24 && . ./lib.sh
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch      # Mac의 zsh에서도 bash처럼 읽게 해요
H30="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"; DC="docker compose -f $H30/compose.yaml"
build() { [ -f "$H30/app/target/app.jar" ] || docker run --rm -v "$H30/app:/w" -w /w maven:3.9-eclipse-temurin-25 mvn -q package; }      # 스프링 앱을 만들어요. 한 번이면 돼요
# codes 30-24 app1 app2   적은 앱을 켜고, 그 장의 nginx 설정으로 앞문을 켜요. 앱을 안 적으면 app1만 켜요
codes() { local a; build; export LAB=$1; shift; [ $# -gt 0 ] || set -- app1; docker image inspect netlab-c:1 >/dev/null 2>&1 || docker build -q -t netlab-c:1 "$H30/../17-01" >/dev/null
  $DC up -d me "$@" 2>&1 | grep -i error; for a in "$@"; do until me curl -sf -m 1 -o /dev/null "http://$a:8080/health"; do sleep 0.3; done; done      # 앱이 먼저예요. nginx는 켤 때 앱의 이름을 못 찾으면 꺼져요
  $DC up -d --force-recreate gate 2>&1 | grep -i error; until $DC exec -T gate grep -q ':0050 .* 0A ' /proc/net/tcp; do sleep 0.3; done; }      # 80번 포트가 열릴 때까지 기다려요
me()    { $DC exec -T me "$@"; }                                                # 손님의 컴퓨터에서 명령을 돌려요
get()   { me curl -s -m 30 -w ' [%{http_code}]\n' "$@"; }                       # get http://gate/health   답과 상태 코드를 보여 줘요
said()  { $DC logs --no-log-prefix "$1" 2>/dev/null | grep "${2:-대여}" | tail -n "${3:-5}"; }     # said app1 [낱말] [줄 수]   그 컴퓨터가 적은 기록 가운데 낱말이 든 줄
# lb 30-28   nginx 대신 HAProxy를 앞문으로 켜요. 이름은 lb예요
lb()    { docker rm -f codelab-lb >/dev/null 2>&1; docker run -d --name codelab-lb --network codelab_web --network-alias lb --user root -v "$H30/../$1/haproxy.cfg:/usr/local/etc/haproxy/haproxy.cfg:ro" haproxy:3.4 >/dev/null; until docker exec codelab-lb grep -q ':0050 .* 0A ' /proc/net/tcp; do sleep 0.3; done; }
lbsaid() { docker logs codelab-lb 2>/dev/null | grep "${1:-door}" | tail -n "${2:-5}"; }
end30() { docker rm -f codelab-lb >/dev/null 2>&1; $DC --profile db down 2>&1 | grep -i error; true; }      # 모두 꺼요
# withdb   앱들이 함께 쓸 MariaDB를 켜고, 뒤에 켜는 앱이 그것을 쓰게 해요
withdb() { $DC --profile db up -d --wait db 2>&1 | grep -i error; export DB_URL=jdbc:mariadb://db:3306/lab DB_USER=root DB_PASSWORD=practice; }
