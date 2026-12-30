# 21-03에서 더 쓰는 짧은 이름들.  21-01/lib.sh 다음에 . ../21-03/more.sh
# call 주소 하는일 [값] [정책]   손님이 gRPC로 불러요.  call api.example.com:9090 get 123
call() { me java -cp /ex/21-03/ride/target/app.jar -Dloader.main=lab.Call org.springframework.boot.loader.launch.PropertiesLauncher "$@" 2>&1 | grep -v WARNING; }
# raw 바이트(16진수) /주소      gRPC 라이브러리 없이 curl로 바이트를 그대로 보내요
raw() { me sh -c 'echo "$1" | tr -d " " | python3 -c "import sys; sys.stdout.buffer.write(bytes.fromhex(sys.stdin.read()))" |
  curl -s -v --http2-prior-knowledge -H "content-type: application/grpc" -H "te: trailers" --data-binary @- "http://api.example.com:9090$2" -o /tmp/answer 2>&1 | tr -d "\r" |
  grep -E "^[<>] ." ; python3 -c "print(\"받은 바이트\", open(\"/tmp/answer\", \"rb\").read().hex(\" \"))"' - "$@"; }
# pair [--설정=값]   같은 gRPC 앱을 두 대 켜요. bikes.example.com이 두 대의 주소(10.99.0.80, 10.99.0.81)를 모두 알려 줘요
pair() { $DC exec -T srv-line ip addr add 10.99.0.81/32 dev tun0 2>/dev/null; srv sh -c 'pkill -9 -x java; sleep 0.3; for n in 80 81; do
  java -jar /ex/21-03/ride/target/app.jar --spring.grpc.server.address=10.99.0.$n "$@" > /tmp/$n.log 2>&1 & done
  for n in 80 81; do until grep -q Started /tmp/$n.log 2>/dev/null; do sleep 0.3; done; done' - "$@"; }
# got     두 대가 지금까지 받은 요청 수를 0부터 다시 세요
got() { for n in 80 81; do srv sh -c 'n=$(grep -c "^받음" /tmp/$1.log); echo "10.99.0.$1  $n개"; : > /tmp/$1.log' - $n; done; }
