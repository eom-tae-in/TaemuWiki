# 소비자를 맡은 앱이 사라지면 다음 앱은 언제 일을 이어받나요? 먼저 ./box up pg kafka
. ./capstone.sh; trap cap_down EXIT; cap_build
try() { # try 이름 끄는신호 앱설정
  cap_db; A=$(free_port); L=$(free_port); lock_up $L http://127.0.0.1:$A; k_fresh; EVENTS=kafka KAFKA=$KAFKA app_up $A $L $3
  ride_once lab-a-u1 K1 B17 > /dev/null; until_sql 1 "SELECT count(*) FROM grants"
  kill $2 $APP_PID; wait $APP_PID 2> /dev/null; local from; from=$(date +%s.%N)
  EVENTS=kafka KAFKA=$KAFKA app_up $A $L $3; ride_once lab-a-u1 K2 B18 > /dev/null; local up; up=$(echo "$(date +%s.%N) - $from" | bc)
  for _ in $(seq 300); do [ "$(cap_sql "SELECT count(*) FROM grants")" = 2 ] && break; sleep 0.2; done
  echo "  $1$(printf '반납까지 %.0f초, 지급까지 %.0f초' "$up" "$(echo "$(date +%s.%N) - $from" | bc)")"; cap_down; }
echo "[앱이 사라진 때부터]"
try "얌전히 끔 (SIGTERM)                 " -TERM ""
try "강제로 끔 (SIGKILL)                 " -KILL ""
try "강제로 끔, 기다리는 시간을 10초로     " -KILL "--spring.kafka.consumer.properties.session.timeout.ms=10000"
