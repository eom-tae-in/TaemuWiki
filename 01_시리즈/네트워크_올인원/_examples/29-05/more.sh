# 29-05 연결 재사용과 압축과 캐싱. _examples/09-01에서 lib.sh를 부른 다음에 불러요.   . ../29-05/more.sh
goods() {   # 상품 20개를 만들고 b에서 nginx를 켜요. 8443은 그대로, 8444는 gzip으로 줄여서 줘요
  docker rm -f net2905 >/dev/null 2>&1
  docker run -d --name net2905 --network "container:$(docker compose ps -q b)" -v "$PWD/../29-05:/w:ro" nginx:1.30 sh -c '
    perl /w/goods.pl /tmp/shop
    openssl req -x509 -newkey ec -pkeyopt ec_paramgen_curve:P-256 -nodes -days 2 -subj /CN=shop -keyout /tmp/key.pem -out /tmp/cert.pem 2>/dev/null
    exec nginx -c /w/shop.conf -g "daemon off;"' >/dev/null
  docker compose exec -T a sh -c 'for k in 1 2 3 4 5 6 7 8 9 10; do nc -z 10.99.0.80 8444 2>/dev/null && break; sleep 0.3; done'
}
took() {    # took 이름 명령…   a에서 명령을 돌리고 걸린 시간과 b에서 받은 바이트를 보여 줘요
  docker compose exec -T a sh -c 'name=$1; seen=/sys/class/net/$2/statistics/rx_bytes; shift 2
    before=$(cat $seen); start=$(date +%s%N); "$@" >/dev/null 2>&1
    echo "$name: $(( ($(date +%s%N) - start) / 1000000 ))ms, 받은 양 $(( ($(cat $seen) - before) / 1000 ))KB"' sh "$1" "$DEV" "${@:2}"
}
far()  { S=https://10.99.0.80; DEV=tun0; }      # 흉내 낸 회선을 지나가요
near() { S=https://172.28.60.80; DEV=eth0; }    # 회선 프로그램을 거치지 않고 같은 컴퓨터 안에서 바로 가요
far
each()   { took "하나씩, 매번 새 연결" sh -c "for n in \$(seq 20); do curl -sk $S:8443/item\$n.json; done"; }
reuse()  { took "하나씩, 연결 하나로" curl -sk --http1.1 "$S:8443/item[1-20].json"; }
multi()  { took "한꺼번에, HTTP/2 하나로" curl -skZ --parallel-max 20 "$S:8443/item[1-20].json"; }
batch()  { took "묶어서 한 번에" curl -sk "$S:8443/all.json"; }
small()  { took "묶고 압축해서" curl -sk --compressed "$S:8444/all.json"; }
same()   { took "바뀌었는지만 묻기" curl -sk --compressed -H "If-None-Match: $(docker compose exec -T a curl -skI --compressed $S:8444/all.json | tr -d '\r' | sed -n 's/^etag: //p')" "$S:8444/all.json"; }
