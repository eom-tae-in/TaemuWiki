# 가게 앱을 켜고 첫 요청의 시간을 봐요. 상자 안에서 bash road.sh [--설정=값]
pkill -x java; sleep 0.5; cd /tmp
java -jar /ex/18-12/road/target/app.jar "$@" > /tmp/road.log 2>&1 &
until ss -ltn | grep -q ':8080 '; do sleep 0.1; done; sleep 0.5
case "$*" in *--warm*) until grep -q 데움 /tmp/road.log; do sleep 0.1; done;; esac
for i in 1 2 3; do curl -s -o /dev/null -w "켜고 나서 $i번째 요청: %{time_total}초\n" localhost:8080/bikes/123; done
