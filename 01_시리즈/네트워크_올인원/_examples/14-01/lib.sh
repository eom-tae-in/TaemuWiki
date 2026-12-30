# PART 14 실습에서 함께 쓰는 짧은 이름들.  . ../14-01/lib.sh
DC="docker compose"
# lab 14-05       그 장의 설정으로 켜요. 그 장에 more.yaml이 있으면 함께 읽어요
# lab 14-02 50    브라우저와 서버 사이를 왕복 50ms로 벌려요. 뒤에 10000을 더 적으면 초당 10Mbit로 좁혀요
lab() { export LAB=$1; DC="docker compose -f compose.yaml"; [ -n "$2" ] && DC="$DC -f far.yaml"
  [ -f ../$1/more.yaml ] && DC="$DC -f ../$1/more.yaml"
  [ -f certs/web.crt ] || certs; $DC up -d --quiet-pull 2>&1 | grep -i error; sleep 3; [ -n "$2" ] && far $2 $3; }
far()   { for order in "delay $(($1 / 2))" "rate ${2:-0}"; do      # 왕복 시간과 속도를 바꿔요
  $DC exec -T browser bash -c "until echo '$order' | socat - TCP:172.28.70.2:7777; do sleep 0.3; done" 2>/dev/null; done | tail -1; }
see()   { $DC exec -T browser node /ex/$LAB/"$@"; }          # 그 장의 브라우저 각본을 돌려요
log()   { $DC logs --no-log-prefix web 2>/dev/null | grep '^>' | cut -c3-; }   # 서버가 받은 요청
# 연습용 인증 기관과, 실습에 나오는 이름이 모두 든 인증서. 진짜 서비스에는 쓰지 않아요
certs() { mkdir -p certs; docker run --rm -u "$(id -u):$(id -g)" -v "$PWD/certs:/w" -w /w nginx:1.29 bash -c '
  openssl req -x509 -newkey ec -pkeyopt ec_paramgen_curve:P-256 -nodes -days 3650 -keyout root.key -out root.crt \
    -subj "/O=Practice/CN=Practice Root" -addext keyUsage=critical,keyCertSign 2>/dev/null
  openssl req -newkey ec -pkeyopt ec_paramgen_curve:P-256 -nodes -keyout web.key -out web.csr -subj /CN=example.com 2>/dev/null
  printf "%s\n" subjectAltName=DNS:example.com,DNS:*.example.com,DNS:example.net,DNS:*.example.net \
    extendedKeyUsage=serverAuth > ext
  openssl x509 -req -in web.csr -CA root.crt -CAkey root.key -days 90 -extfile ext -out web.crt 2>/dev/null
  echo subjectAltName=DNS:www.example.com > ext       # www만 든 인증서. 다른 이름의 서버와 연결이 합쳐지지 않아요
  openssl x509 -req -in web.csr -CA root.crt -CAkey root.key -days 90 -extfile ext -out www.crt 2>/dev/null
  openssl req -x509 -newkey ec -pkeyopt ec_paramgen_curve:P-256 -nodes -days 90 -keyout fake.key -out fake.crt \
    -subj /CN=example.com -addext subjectAltName=DNS:example.com 2>/dev/null       # 아무도 보증하지 않는 인증서
  chmod 644 web.key fake.key; rm web.csr ext'; }
