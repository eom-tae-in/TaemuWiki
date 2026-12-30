# 22-14 실습에서 더 쓰는 짧은 이름들. 22-01/lib.sh와 22-06/more.sh를 먼저 읽어요
# chain "대여에 더할 설정" "결제에 더할 설정" "적립에 더할 설정"   대여 → 결제 → 적립을 켜요
chain() { svc point work=50 threads=30 $3 & svc pay next=point work=10 threads=60 timeout=60000 $2 &
  svc rental next=pay work=10 threads=120 timeout=60000 $1 & wait; load rental 20 2 2000 > /dev/null; }
# storm [고장설정] [고칠설정] [줄 간격]   4초에 적립을 고장 내고 14초에 고쳐요
storm() { me java /ex/22-14/Storm.java "${1:-work=10000}" "${2:-work=50}" "${3:-2000}"; }
last() { storm "$@" | tail -1; }
# trio 검사주소 "서버에 더할 설정"   초당 100번이 끝인 결제 세 대(bike, pay, point)를 문(gate) 뒤에 둬요
trio() { local h; for h in bike pay point; do svc $h work=100 threads=10 $2 & done; wait; docker rm -f net2201-gate >/dev/null 2>&1
  sed "s#CHECK#$1#" "$L/../22-14/gate.cfg" > /tmp/gate2214.cfg; chmod 644 /tmp/gate2214.cfg
  docker run -d --name net2201-gate --network net2201_lab --network-alias gate --ip 172.28.86.80 -v /tmp/gate2214.cfg:/usr/local/etc/haproxy/haproxy.cfg:ro haproxy:3.4 >/dev/null; sleep 2; }
# kill1   초당 240번을 20초 보내고, 4초에 한 대를 죽여요. 1초마다 문이 살아 있다고 보는 서버 수도 적어요
kill1() { ( (sleep 5; stop point) & for i in $(seq 21); do me curl -s http://gate:8080/alive; sleep 0.9; done | tr '\n' ' ' > /tmp/alive.txt & load gate 240 20 1000 2; wait ); echo "문이 본 산 서버: $(cat /tmp/alive.txt)"; }
# waits rental pay point   그 상자가 밖으로 부르고 답을 기다리는 연결의 수
waits() { local h; for h; do printf '%-7s %s\n' "$h" "$(on $h ss -Htn state established '( dport = :8080 )' | wc -l)"; done; }
