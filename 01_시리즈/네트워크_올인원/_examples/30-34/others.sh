# 다른 손님: 0.5초마다 가벼운 요청을 보내요.  others.sh 주소 초   줄마다 지난 초와 상태 코드
t0=$(date +%s%N); while :; do t=$(( ($(date +%s%N) - t0) / 100000000 )); [ $t -ge $(($2 * 10)) ] && break
  echo "$((t / 10)).$((t % 10)) $(curl -s -m 5 -o /dev/null -w '%{http_code}' "$1/health")"; sleep 0.5; done | awk '{ if ($2 != last) { if (last) printf "부터 %s초까지 %s\n", $1, last; printf "%s초", $1; last = $2 } } END { print "부터 끝까지 " last }'
