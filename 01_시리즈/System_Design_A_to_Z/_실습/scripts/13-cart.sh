# 서버 두 대에 찜 목록을 어디에 두나, 그리고 분산기가 연결을 나누나 요청을 나누나. 먼저 ./box up redis
. ./capstone.sh; . ./front.sh; trap 'front_down; cap_down' EXIT
cart() { RUN_BUILT=1 ./run ch13.Cart "$@" 2>&1 | grep -v '^Picked up'; }
two() { P1=$(free_port); P2=$(free_port); W=$(free_port); T=$(free_port)
  for p in $P1 $P2; do RUN_BUILT=1 ./run ch13.Cart serve "$p" "$1" > /dev/null 2>&1 & CAP_PIDS="$CAP_PIDS $!"; [ "$p" = "$P1" ] && FIRST=$!; cap_wait "http://127.0.0.1:$p/ready"; done
  cat > .runtime/haproxy.cfg <<C
defaults
  timeout connect 1s
  timeout client 30s
  timeout server 30s
frontend requests
  mode http
  bind 127.0.0.1:$W
  default_backend by_request
frontend connections
  mode tcp
  bind 127.0.0.1:$T
  default_backend by_connection
backend by_request
  mode http
  balance roundrobin
  option redispatch
  $2
  server s1 127.0.0.1:$P1 check inter 300ms fall 2 cookie s1
  server s2 127.0.0.1:$P2 check inter 300ms fall 2 cookie s2
backend by_connection
  mode tcp
  balance roundrobin
  server s1 127.0.0.1:$P1
  server s2 127.0.0.1:$P2
C
  front_up haproxy:3.2 .runtime/haproxy.cfg /usr/local/etc/haproxy/haproxy.cfg "$W" "$T"; cap_wait "http://127.0.0.1:$W/ready"; sleep 0.7; }
way() { echo "[$1]"; two "$2" "$3"; cart put "http://127.0.0.1:$W/cart"; cart get "http://127.0.0.1:$W/cart" "  평소       "
  kill "$FIRST"; sleep 1; cart get "http://127.0.0.1:$W/cart" "  한 대 꺼짐"; front_down; cap_down; }
way "서버의 메모리, 번갈아 보내기" memory ""
way "서버의 메모리, 쿠키로 늘 같은 서버" memory "cookie SRV insert indirect nocache"
way "함께 쓰는 Redis, 번갈아 보내기" redis ""
echo "[연결 하나로 100번 부르기]"; two redis ""
cart spread "http://127.0.0.1:$T/cart" "  연결을 나누기(L4)"
cart spread "http://127.0.0.1:$W/cart" "  요청을 나누기(L7)"
