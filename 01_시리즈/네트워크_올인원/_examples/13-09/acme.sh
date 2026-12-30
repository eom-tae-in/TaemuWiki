# . ../13-09/acme.sh   (13-01의 lib.sh 다음에)
DC="docker compose -f compose.yaml -f ../13-09/acme.yaml"
bot() { $DC exec -T bot certbot "$@" 2>&1 | grep -avE '^$|^Saving|^- - '; }
get() { bot certonly --server https://pebble:14000/dir -n --agree-tos --register-unsafely-without-email \
  --webroot -w /proof "$@"; }                               # 인증서를 받아요.  get -d 이름
at() { $DC exec -T pc bash -c "$*"; }
renew() { bot renew --no-random-sleep-on-renew "$@"; }      # 갱신할 때가 된 것만 새로 받아요
ari() { $DC exec -T bot python /ari.py "$1"; }              # 언제 갱신하면 좋은지 물어봐요
served() { at 'openssl s_client -connect api.example.com:443 -servername api.example.com < /dev/null 2>/dev/null \
  | openssl x509 -noout -serial -enddate'; }                # 손님이 지금 받는 인증서
filed() { $DC exec -T bot openssl x509 -noout -serial -enddate \
  -in /etc/letsencrypt/live/api.example.com/cert.pem; }     # 디스크에 있는 인증서
