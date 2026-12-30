# pc 안에서 쓰는 짧은 이름들.  . /w8/peek.sh
cd /tmp
# who openssl옵션…  : 서버가 내민 인증서의 주인과 약속한 프로토콜을 봐요
who() { openssl s_client -connect 172.28.69.20:443 -CAfile /certs/root.crt "$@" < /dev/null 2>/dev/null \
  | grep -aE '^ALPN|^No ALPN|^Verify return code' | sort -u; }
# tap 장치 이름 명령…  : 명령을 실행하는 동안 녹화해요
tap() { local dev=$1 n=$2; shift 2; tcpdump -i "$dev" --immediate-mode -U -w "$n.pcap" tcp 2>/dev/null & local t=$!
  sleep .7; "$@"; sleep .3; kill $t; wait $t 2>/dev/null; }
# hello 이름 : 녹화된 첫 메시지에서 길 위의 사람이 읽을 수 있는 이름과 약속 목록, ECH 상자의 크기를 봐요
hello() { tshark -r "$1.pcap" -d tcp.port==8443,tls -Y tls.handshake.type==1 -T fields -E separator='|' \
    -e tls.handshake.extensions_server_name -e tls.handshake.extensions_alpn_str -e tls.ech.payload_length 2>/dev/null \
  | awk -F'|' '{print "엿본 이름: " $1 " | 약속 목록: " ($2?$2:"-") " | ECH 상자: " ($3?$3"바이트":"없음")}'; }
