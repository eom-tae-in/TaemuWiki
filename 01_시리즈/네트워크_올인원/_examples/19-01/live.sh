# 소식 앱을 켜요. 상자 안에서 bash live.sh [--설정=값]
pkill -9 -x java; sleep 0.5; cd /tmp
java -jar /ex/19-01/live/target/app.jar "$@" > /tmp/live.log 2>&1 &
until curl -s -o /dev/null localhost:8080/hello; do sleep 0.2; done
