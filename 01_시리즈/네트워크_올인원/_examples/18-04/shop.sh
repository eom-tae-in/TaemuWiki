# 앱을 켜고 뜰 때까지 기다려요. 상자 안에서 bash shop.sh [--설정=값]  (다른 앱은 JAR=경로)
pkill -x java; sleep 0.5; java -jar "${JAR:-/ex/18-04/shop/target/app.jar}" "$@" >/tmp/app.log 2>&1 &
for i in $(seq 60); do curl -s -o /dev/null localhost:8080/who && exit 0; sleep 0.3; done; tail /tmp/app.log; exit 1
