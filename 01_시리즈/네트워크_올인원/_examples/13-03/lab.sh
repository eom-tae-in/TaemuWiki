# 컨테이너 안에서 쓰는 짧은 이름들.  . /w/lab.sh   모든 통신은 이 컨테이너 안에서만 오가요
cd /tmp
one() { openssl genpkey -algorithm X25519 -out "$1.key"; openssl pkey -in "$1.key" -pubout -out "$1.pub"; }
hex() { od -An -tx1 | tr -d ' \n'; echo; }
mix() { openssl pkeyutl -derive -inkey "$1.key" -peerkey "$2.pub" | hex; }       # 내 개인 키 + 상대 공개 키
# record 이름 서버옵션…  : 통신을 녹화하며 비밀번호를 한 번 보내요
record() { local n=$1; shift
  [ -f srv.key ] || openssl req -x509 -newkey rsa:2048 -nodes -days 30 -subj /CN=localhost -addext subjectAltName=DNS:localhost \
    -keyout srv.key -out srv.crt 2>/dev/null
  openssl s_server -accept 4433 -cert srv.crt -key srv.key -www -quiet "$@" < /dev/null > /dev/null 2>&1 & local s=$!
  tcpdump -i lo -U -w "$n.pcap" tcp port 4433 2>/dev/null & local t=$!; sleep 1
  SSLKEYLOGFILE=/tmp/$n.log curl -s -m 3 --cacert srv.crt -u kim:practice-1234 https://localhost:4433/ > /dev/null
  sleep 1; kill $s $t; sleep .3; echo "녹화: $n.pcap $(wc -c < "$n.pcap")바이트"; }
# steal 이름 : 나중에 훔친 서버의 개인 키로 녹화를 풀어 봐요
steal() { local r; r=$(tshark -r "$1.pcap" -d tcp.port==4433,tls -o 'uat:rsa_keys:"/tmp/srv.key",""' -Y http.request -T fields \
    -e http.request.method -e http.authbasic 2>/dev/null | head -1); echo "${r:-아무것도 읽지 못함}"; }
