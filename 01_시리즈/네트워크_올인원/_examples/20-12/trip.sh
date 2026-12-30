# 실습 명령을 짧게 해 줘요. `. ./trip.sh`로 불러와요
on() { docker compose exec -T "$@"; }

# 인증서 둘을 만들어요. CDN이 보이는 것과, CDN만 보는 원본의 것이에요. 이미 있으면 그대로 둬요
certs() {
  mkdir -p certs
  for n in api origin; do
    [ -f certs/$n.crt ] || docker run --rm -v "$PWD/certs:/c" netlab:1 openssl req -x509 -newkey ec \
      -pkeyopt ec_paramgen_curve:P-256 -nodes -days 30 -keyout /c/$n.key -out /c/$n.crt \
      -subj /CN=$n.example.com -addext subjectAltName=DNS:$n.example.com 2> /dev/null
  done
}

# 노트북에서 자전거 123번을 물어요. 뒤에 curl 옵션을 더 적을 수 있어요
URL=https://api.example.com/bikes/123
ask() { on pc curl -sS -m 40 --cacert /w/certs/api.crt -w '\n상태 %{http_code}, 첫 바이트 %{time_starttransfer}초\n' "$@" $URL; }

# 네 곳의 기록에서 마지막 요청들을 모아 보여 줘요
logs() { sleep 0.3; docker compose logs --no-log-prefix --since "${1:-3s}" cdn-nginx lb-nginx gw-nginx bikes 2>&1 | grep -E '^(cdn|lb|gw|app) '; }

# 게이트웨이가 앱에 보낸 요청을 글자 그대로 봐요. 사용: inside <curl 옵션>
inside() {
  docker compose exec -d gw tcpdump -Uni eth0 -w /tmp/t.pcap port 8080; sleep 2; ask -o /dev/null "$@"; sleep 0.7; on gw pkill tcpdump; sleep 0.3
  on gw tcpdump -nnAr /tmp/t.pcap 'dst port 8080 and greater 200' 2> /dev/null | tr -d '\r' |
    LC_ALL=C awk '/^[^ ]*GET \// {sub(/^.*GET/, "GET"); got = 1} got && /^$/ {exit} got'
}
# 상태와, 우리가 붙인 헤더만 봐요
mark() { ask -o /dev/null -D - "$@" | tr -d '\r' | grep -iE '^(HTTP|x-|상태)'; }
# 어느 자리를 끄고 물은 뒤 다시 켜요. 사용: broken <bikes|gw-nginx|lb-nginx>
broken() { docker compose stop -t 1 "$1" 2> /dev/null; echo "== $1 끔"; mark; logs 2s | cut -d' ' -f1 | sort -u | xargs echo "기록이 남은 곳:"; docker compose start "$1" 2> /dev/null; sleep 6; }
# 앱의 설정을 바꿔 다시 켜요. 사용: app <--설정=값>
app() { MORE="$*" docker compose up -d bikes 2> /dev/null; sleep 7; }
