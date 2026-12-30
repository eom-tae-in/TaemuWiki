# . ../13-10/who.sh   (13-01의 lib.sh 다음에)
DC="docker compose -f compose.yaml -f ../13-10/who.yaml"
at() { $DC exec -T pc bash -c "$*"; }
as() { local n=$1; shift; at "curl -s --cert /certs/$n.crt --key /certs/$n.key $*" | sed -n 's/<[^>]*>//g; /./p' | sort -u | head -3; }   # as 이름 주소
why() { $DC logs web --no-log-prefix | grep -o 'client.*certificate.*while' | tail -"$1"; }              # nginx가 거절한 까닭
# wire 옵션: 손님의 인증서를 내미는 동안 길에서 보이는 인증서의 주인
wire() { at "tcpdump -i eth0 --immediate-mode -w /tmp/m port 443 2> /dev/null & sleep .7
  curl -s $1 --cert /certs/order.crt --key /certs/order.key https://api.example.com/ > /dev/null; sleep .3; kill %1; wait
  tshark -r /tmp/m -Y tls.handshake.certificate -T fields -e x509sat.uTF8String -e x509af.version 2> /dev/null | cut -f1"; }
