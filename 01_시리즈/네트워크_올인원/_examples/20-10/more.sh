# 20-10 실습에서 쓰는 이름들
shops() { for w in web1 web2; do $DC exec -T $w sh -c 'pkill -f shop.py; true'; $DC exec -d $w sh -c 'python3 /ex/20-10/shop.py 7200 > /tmp/shop.log 2>&1'; done; sleep 0.7; }
krakend() { at_gate krakend --user root -v "$EX/20-10/krakend.json:/etc/krakend/krakend.json:ro" krakend:3.0; }       # 문에 KrakenD를 켜요
scg() { at_gate scg netlab-c:1 java -jar /ex/20-10/scg/target/app.jar "$@"; for _ in $(seq 60); do mina curl -s -m 1 -o /dev/null http://api.example.com/x && return; sleep 0.3; done; }   # 문에 Spring Cloud Gateway를 켜요
got() { on web1 tail -n "${1:-8}" /tmp/shop.log; }          # 주문 서비스가 마지막으로 받은 것
