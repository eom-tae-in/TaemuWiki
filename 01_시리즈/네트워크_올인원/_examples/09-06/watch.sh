#!/bin/sh
# 포트 하나의 TCP 상태가 바뀔 때마다 시각(초)을 적어요. 사용: watch.sh <포트> <초>
# 컨테이너들은 같은 시계를 쓰므로 a와 b의 기록을 바로 견줄 수 있어요
port=$1; end=$(($(date +%s%N) + $2 * 1000000000)); last=x
while [ "$(date +%s%N)" -lt "$end" ]; do
  now=$(ss -Htan "( sport = :$port or dport = :$port )" | awk '$1!="LISTEN"{print $1}' | sort | tr '\n' ' ')
  [ "$now" != "$last" ] && echo "$(date +%S.%3N)  ${now:-(없음)}"
  last=$now; sleep 0.02
done
