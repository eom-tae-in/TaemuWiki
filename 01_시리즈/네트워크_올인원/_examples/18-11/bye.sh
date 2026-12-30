# 종료하는 순간을 봐요. 상자 안에서
#   bash bye.sh busy TERM|KILL [--설정=값]   3초짜리 요청이 도는 중 0.5초에 신호를 보내요
#   bash bye.sh rush new|keep 신호까지초      손님이 3초 동안 부탁하고, 정한 때에 종료 신호를 보내요
what=$1; shift
if [ "$what" = busy ]; then
  signal=$1; shift
  bash /ex/18-04/shop.sh --logging.level.org.springframework.boot=info "$@"
  curl -s -o /dev/null -w "3초짜리 요청: %{http_code}, %{time_total}초\n" "localhost:8080/slow?ms=3000" &
  sleep 0.5; pkill -"$signal" -x java; sleep 0.3
  curl -s -o /dev/null -w "종료 중 새 요청: %{errormsg}\n" localhost:8080/who
  wait
else
  [ -d /tmp/r ] || javac -d /tmp/r /ex/18-11/Rush.java
  bash /ex/18-04/shop.sh; app=$(pgrep -x java)
  java -cp /tmp/r Rush "$1" 3000 & sleep "$2"; kill -TERM "$app"; wait
fi
while pgrep -x java >/dev/null; do sleep 0.05; done
grep -o "Graceful shutdown .*" /tmp/app.log; true
