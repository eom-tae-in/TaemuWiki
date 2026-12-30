# 20-08에서 더 쓰는 짧은 이름들.  20-01/lib.sh 다음에 . ../20-08/more.sh
# work   web1의 7100번에 "언제까지 붙잡혔는지" 적는 앱을 켜요.  told   앱과 문이 적은 기록을 보고 비워요
work() { on web1 sh -c 'pkill -f work.py; : > /tmp/work.log'; $DC exec -T -d web1 sh -c 'exec python3 -u /ex/20-08/work.py >> /tmp/work.log 2>&1'; sleep 0.8; SINCE=$(date +%s); }
told() { sleep 0.3; on web1 sh -c 'cat /tmp/work.log; : > /tmp/work.log'; docker logs --since "$SINCE" p-nginx 2>/dev/null | grep 문:; sleep 1; SINCE=$(date +%s); }
# lines   문이 지금 열어 둔 연결을 손님 쪽과 서버 쪽으로 나눠 세요
lines() { gate ss -Htn state established | awk '$3 ~ /^172.28.78.2:/ {g++} $3 ~ /^172.28.79.2:/ {s++} END {print "손님 쪽 연결 " g+0 "개, 서버 쪽 연결 " s+0 "개"}'; }
# certs   실습용 인증서 두 장(타원곡선, RSA)을 만들어요
certs() { mkdir -p "$EX/20-08/certs"; docker run --rm -v "$EX/20-08/certs:/c" netlab:1 sh -c 'cd /c; for k in "ec ec -pkeyopt ec_paramgen_curve:P-256" "rsa rsa:2048"; do set -- $k; n=$1; shift
  openssl req -x509 -newkey "$@" -nodes -days 30 -subj /CN=api.example.com -keyout $n.key -out $n.crt 2>/dev/null; done; chmod a+r *'; }
spent() { docker exec p-nginx sh -c 'cat /proc/[0-9]*/stat' 2>/dev/null | awk '$2=="(nginx)" {t+=$14+$15} END {print t*10000}'; }   # nginx가 쓴 CPU(마이크로초)
# cost 이름 요청수 [ab의 옵션] 주소   요청 하나에 문이 쓴 CPU 시간
cost() { local name=$1 n=$2; shift 2; local a; a=$(spent); docker run --rm --network container:net2001-mina-1 httpd:2.4 ab -q -n "$n" -c 20 "$@" > /tmp/ab.txt 2>&1
  echo "$name  $(( ($(spent) - a) / n ))마이크로초  (실패 $(awk '/Failed/ {print $3}' /tmp/ab.txt))"; }
