# . ../13-13/real.sh   (13-01의 lib.sh 다음에)
DC="docker compose -f compose.yaml -f ../13-13/real.yaml"
at() { $DC exec -T pc bash -c "$*"; }
front() { CONF=$1 $DC up -d web 2> /dev/null; sleep 1; }                       # front first|good: nginx의 설정을 바꿔 켜요
serial() { at "openssl s_client -connect $1 -servername api.example.com < /dev/null 2>/dev/null | openssl x509 -noout -serial"; }
