# 32-02의 실습에서만 쓰는 이름들.  cd _examples/32-02 && . ./more.sh && up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../32-01/lib.sh"
BIKE=100
keep()    { BIKE=$((BIKE + 1)); me python3 /ex/32-02/try.py save "$BIKE"; }                       # 로그인하고 한 대를 빌려 둬요
tryit()   { BIKE=$((BIKE + 1)); me python3 /ex/32-02/try.py "$BIKE" "$@"; }                     # 로그인, 보기, 빌리기, 반납을 한 번씩
without() { keep; dc stop -t 1 "$1"; sleep 1; printf "%s 없이: " "$1"; tryit; dc start "$1"; ready; }  # without redis    그것만 끄고 해 본 뒤 다시 켜요
where()   { dc ps -q | xargs docker inspect -f '{{index .Config.Labels "com.docker.compose.service"}}={{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}'; }      # 이름=주소
# wires     상자 안의 연결을 "누가 → 누구  몇 개"로 세요
wires()   { for a in front gateway user station rental after live; do in_app "$a" ss -Htn state established; done | python3 "$D32/../32-02/wires.py" $(where); }
# hops     한 번 빌리고, 그동안 서버들이 서로 부른 일을 시간 순서로 적어요
hops()    { keep; docker run -d --rm --name net32-cap --network host --cap-add NET_ADMIN --cap-add NET_RAW netlab-d:1 tcpdump -i "br-$(docker network ls -q -f name=net32_default)" -nn -tt -s 400 -A -l 'tcp[tcpflags] & tcp-push != 0' > /dev/null
            sleep 2; tryit rent; sleep 1; docker logs net32-cap 2> /dev/null | python3 "$D32/../32-02/hops.py" $(where); docker stop -t 1 net32-cap > /dev/null; }
# fake 문으로   남의 이름(X-User: jun)을 적어 빌리고, DB에 누구의 대여로 적혔는지 봐요.  fake 바로 는 게이트웨이를 안 지나요
fake()    { BIKE=$((BIKE + 1)); sql "SELECT id, user, bike FROM rentals WHERE id = $(me python3 /ex/32-02/fake.py "$1" "$BIKE")"; }
