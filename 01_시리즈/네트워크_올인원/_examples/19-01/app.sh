# 스프링 앱을 켜고 받을 준비가 될 때까지 기다려요. 상자 안에서 bash app.sh 앱.jar [--설정=값]
pkill -9 -x java; sleep 0.5; cd /tmp; jar=$1; shift
java -jar "$jar" "$@" > /tmp/app.log 2>&1 &
until curl -s -o /dev/null localhost:8080/hello; do sleep 0.2; done
