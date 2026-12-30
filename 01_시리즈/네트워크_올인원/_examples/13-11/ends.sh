# . ../13-11/ends.sh   (13-01의 lib.sh 다음에)
DC="docker compose -f compose.yaml -f ../13-11/ends.yaml"
at() { $DC exec -T pc bash -c "$*"; }
log() { $DC logs "$1" --no-log-prefix | grep '풂\|넘김\|번:' | tail -"$2"; }     # log web|app 줄수
# between 주소: 그 주소를 부르는 동안 앞과 뒤 사이에서 쿠키가 보이는지
between() { ( $DC exec -T tap bash -c 'tcpdump -i eth0 --immediate-mode -w /tmp/b host 172.28.69.20 2> /dev/null & echo $! > /tmp/p; sleep .7' &
  sleep 1.2; at "curl -s -b session=secret-42 $1 > /dev/null"; sleep .4
  $DC exec -T tap bash -c 'kill $(cat /tmp/p); sleep .2; echo "보이는 글: $(grep -aom1 "session=[a-z0-9-]*" /tmp/b || echo 없음)"'; wait ); }
