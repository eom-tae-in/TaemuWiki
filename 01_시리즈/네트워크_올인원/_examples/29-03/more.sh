# 29-03 대역폭 지연 곱. _examples/09-01에서 lib.sh를 부른 다음에 불러요.   . ../29-03/more.sh
win() {    # win 64K [-P 4]  받는 창을 정하고 8초 보내요. 앞의 4초는 빼고, 상대가 알린 창과 빠르기와 왕복 시간을 보여 줘요
  docker compose exec -T a iperf3 -c 10.99.0.80 -w "$@" -t 4 -O 4 -J | awk -F'[:,]' '
    /"snd_wnd"/ && $2 > w { w = $2 } /"mean_rtt"/ { r = $2 } /"sum_received"/ { on = 1 } on && /"bits_per_second"/ { b = $2; on = 0 }
    END { printf "상대가 알린 창 %dKB, %.1fMbps, 왕복 %dms\n", w / 1000, b / 1e6, r / 1000 }'
}
door() {   # nginx를 b에서 켜요(8081 기본값, 8082는 스트림의 윈도우 1MB)
  docker rm -f net2903 >/dev/null 2>&1
  docker run -d --name net2903 --network "container:$(docker compose ps -q b)" -v "$PWD/../29-03/upload.conf:/etc/nginx/nginx.conf:ro" nginx:1.30 >/dev/null
  docker compose exec -T a sh -c 'head -c 5000000 /dev/zero > /tmp/five; for k in 1 2 3 4 5 6 7 8 9 10; do nc -z 10.99.0.80 8082 2>/dev/null && break; sleep 0.3; done'
}
put() {    # put http1.1 8081   5MB를 올려요
  docker compose exec -T a curl -s -o /dev/null "--$1" -H 'Expect:' -T /tmp/five -w '%{time_total}초\n' "http://10.99.0.80:$2/"
}
