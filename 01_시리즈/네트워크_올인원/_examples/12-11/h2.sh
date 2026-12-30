# . ../12-11/h2.sh   (12-01/lib.sh 다음에)
DC="docker compose -f compose.yaml -f ../12-11/h2.yaml"
# certs: 연습용 인증서를 만들어요
certs() { mkdir -p ../12-11/certs && openssl req -x509 -newkey ec -pkeyopt ec_paramgen_curve:P-256 -nodes -days 30 \
  -subj /CN=api.example.com -addext 'subjectAltName=DNS:api.example.com,DNS:api.localhost' \
  -keyout ../12-11/certs/api.key -out ../12-11/certs/api.crt 2> /dev/null; chmod 644 ../12-11/certs/api.key; }
# frames [옵션] 주소들: 연결 하나로 함께 보내고, 오간 HEADERS와 DATA 조각을 보여 줘요
frames() { pc nghttp -nv --no-dep "$@" | sed 's/\x1b\[[0-9;]*m//g' | grep -E '(HEADERS|DATA) frame'; }
# bytes 주소: 암호 없는 HTTP/2로 부르며 오간 바이트를 보여 줘요
bytes() { pc sh -c "tcpdump -i any -nn -X 'tcp port 80 and tcp[((tcp[12]&0xf0)>>2):4] != 0' > /tmp/b 2>/dev/null & sleep 1
  curl -s --http2-prior-knowledge $1 > /dev/null; sleep 1; pkill tcpdump; cat /tmp/b"; }
