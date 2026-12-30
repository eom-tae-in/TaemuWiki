# 22-09 실습에서 더 쓰는 짧은 이름들. 22-01/lib.sh를 먼저 읽어요
redis_on() { docker run -d --name net2201-redis --network net2201_lab --ip 172.28.86.70 --network-alias redis redis:8.4 >/dev/null
  until docker exec net2201-redis redis-cli ping 2>/dev/null | grep -q PONG; do sleep 0.3; done; }
# gate   nginx를 켜요. 경로마다 넘치는 요청을 다르게 다뤄요(gate.conf)
gate() { docker run -d --name net2201-gate --network net2201_lab --ip 172.28.86.80 --network-alias gate -v "$L/../22-09/gate.conf:/etc/nginx/conf.d/default.conf:ro" nginx:1.30 >/dev/null
  until me curl -s -o /dev/null http://gate/; do sleep 0.3; done; }
# many /wait 10   같은 순간에 10번 불러, 상태 코드와 걸린 시간을 빠른 순서로 적어요
many() { me sh -c 'i=0; while [ $i -lt $2 ]; do curl -s -o /dev/null -w "%{http_code} %{time_total}\n" http://gate$1 & i=$((i+1)); done; wait' - "$1" "$2" \
  | sort -k2 -n | awk '{printf "%s(%.1f초) ", $1, $2} END {print ""}'; }
# ask mina 40   서버 두 대에 번갈아 40번을 함께 불러, 상태 코드마다 몇 번인지 세요
ask() { me sh -c 'i=0; while [ $i -lt $2 ]; do [ $((i%2)) = 0 ] && h=rental || h=bike
  curl -s -o /dev/null -w "%{http_code}\n" -H "X-User: $1" http://$h:8080/bikes & i=$((i+1)); done; wait' - "$1" "$2" | sort | uniq -c; }
