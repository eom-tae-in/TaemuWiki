# PART 31의 실습에서 함께 쓰는 짧은 이름들.  cd _examples/31-01 && . ./lib.sh && up
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch      # Mac의 zsh에서도 bash처럼 읽게 해요
D31="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"
dc()   { docker compose --progress quiet -f "$D31/compose.yaml" "$@"; }
me()   { dc exec -T me "$@"; }
up()   { docker image inspect netlab-d:1 > /dev/null 2>&1 || docker build -q -t netlab-d:1 "$D31/../25-01" > /dev/null
         docker compose -p net31 down -v -t 1 --remove-orphans > /dev/null 2>&1      # 앞 장의 상자가 남아 있으면 지우고 새로 켜요
         dc up -d; until me wget -qO- http://front/bikes/1 > /dev/null 2>&1 && me wget -qO- http://pay:8080/actuator/health > /dev/null 2>&1; do sleep 1; done
         load 40 8 > /dev/null; }                                                       # 켜고, 8초 동안 불러서 데워요
load() { me python3 /w/load.py "$@"; }                                                  # load 40 20 50     1초에 40번, 20초, 절반은 빌리기
q()    { me python3 /w/q.py "$@"; }                                                     # q 'up'            프로메테우스에 물어요
slow() { me wget -qO- --post-data= "http://${3:-pay}:8080/slow/$1?ms=$2"; }             # slow pay 800      결제를 800ms 늦춰요.  slow db 400 rental
trace() { me python3 /w/trace.py "$1"; }                                                # trace 추적번호     구간을 나무로 보여 줘요
said() { for a in front rental pay; do dc logs --no-log-prefix "$a" 2> /dev/null | grep "$1" | sed "s/^/$a  /" | sed -E 's/ INFO 1 --- .*ride +: / /'; done; }     # said 추적번호      그 요청의 로그를 모아요
# slowest 5    최근 1분에 앞문이 본 가장 느린 요청들
slowest() { docker logs --since 60s net31-front-1 2> /dev/null | grep '^{' | sed -E 's/.*"trace":"([^"]*)".*"path":"([^"]*)".*"total":"([^"]*)".*/\3초 \2 \1/' | sort -rn | head -n "$1"; }
signals() { me python3 /w/signals.py "$@"; }                                               # signals            최근 15초의 지연, 트래픽, 오류, 포화
in_app() { docker run --rm -i --network "container:net31-$1-1" --cap-add NET_ADMIN netlab-d:1 "${@:2}"; }     # in_app rental ss -tan    그 앱의 네트워크에서 명령을 돌려요
lose() { in_app pay iptables -A INPUT -p tcp -m statistic --mode random --probability "$1" -j DROP; }        # lose 0.05         결제로 오는 패킷의 5%를 버려요
heal() { in_app pay iptables -F INPUT; slow pay 0; slow bike7 0; slow db 0 rental; }    # 모두 되돌려요
down() { dc down -v -t 1; }
