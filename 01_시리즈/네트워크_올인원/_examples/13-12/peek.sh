# . ../13-12/peek.sh   (13-01의 lib.sh 다음에)
DC="docker compose -f compose.yaml -f ../13-12/peek.yaml"
at() { $DC exec -T pc bash -c ". /w12/look.sh; $*"; }
# look 주소: 이름을 묻고(DNS) 그 주소를 부르는 동안을 녹화해서 읽어요
look() { $DC exec -d pc bash -c 'echo $$ > /tmp/p; exec tcpdump -i eth0 --immediate-mode -w /tmp/l port 53 or port 80 or port 443'
  sleep 1; $DC exec -T ask dig @172.28.69.20 +tries=1 +time=1 api.example.com > /dev/null
  at "curl -s -b session=secret-42 $1 > /dev/null; sleep .3; kill \$(cat /tmp/p); sleep .3; read_wire"; }
issuer() { at "openssl s_client -connect $1:443 -servername api.example.com -CAfile $2 < /dev/null 2>/dev/null \
  | grep -aE '^issuer|^Verify return'"; }                  # issuer 주소 믿는목록: 누가 서명한 인증서를 받았는지
