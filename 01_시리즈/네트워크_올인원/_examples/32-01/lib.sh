# PART 32의 실습에서 함께 쓰는 짧은 이름들.  cd _examples/32-01 && . ./lib.sh && up
[ -z "${ZSH_VERSION:-}" ] || setopt sh_word_split interactive_comments no_nomatch      # Mac의 zsh에서도 bash처럼 읽게 해요
D32="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"
dc()    { docker compose --progress quiet -f "$D32/compose.yaml" ${MORE32:+-f "$MORE32"} "$@"; }
me()    { dc exec -T me "$@"; }
certs() { [ -f "$D32/certs/bike.pem" ] || { mkdir -p "$D32/certs"; openssl req -x509 -newkey ec -pkeyopt ec_paramgen_curve:P-256 -nodes -days 30 -subj /CN=api.bike.test \
            -addext subjectAltName=DNS:api.bike.test -keyout "$D32/certs/bike.key" -out "$D32/certs/bike.pem" 2> /dev/null; openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out "$D32/certs/jwt.key" 2> /dev/null; chmod 644 "$D32/certs/"*.key; }; }     # 연습용 인증서와 토큰의 열쇠. 30일 뒤에는 certs 폴더를 지우고 다시 켜요
up()    { certs; rm -f "$D32/certs/old.key"; docker compose -p net32 down -v -t 1 --remove-orphans > /dev/null 2>&1; dc up -d; ready; load 20 5 > /dev/null; }        # 켜고, 5초 동안 불러서 데워요
ready() { until me python3 /ex/32-01/ride.py ready > /dev/null 2>&1; do sleep 1; done; }
ride()  { me python3 /ex/32-01/ride.py "$@"; }        # ride once 7        로그인하고 7번 자전거를 빌렸다 반납해요
load()  { me python3 /ex/32-01/load.py "$@"; }        # load 40 10 50      1초에 40명, 10초, 그 가운데 50%가 빌려요(나머지는 대여소 보기)
knob()  { me wget -qO- "http://outside:9000/knob?$1" > /dev/null; }                       # knob 'name=pay&ms=3000'   결제 회사를 늦춰요. knob name=pay 는 되돌리기
seen()  { me wget -qO- http://outside:9000/seen; echo; }                                  # 결제 회사와 알림 서버가 본 것
slow()  { me wget -qO- --post-data= "http://$1:8080/slow/$2?ms=$3"; }                   # slow station db 200    그 앱의 일을 늦춰요
sql()   { dc exec -T db mariadb -ubike -ppractice bike -t -e "$1"; }                       # sql 'SELECT …'
said()  { dc logs --no-log-prefix --since "${2:-60s}" "$1" 2> /dev/null; }                # said rental 30s
in_app() { docker run --rm -i --network "container:net32-$1-1" --cap-add NET_ADMIN netlab-d:1 "${@:2}"; }     # in_app rental ss -tan    그 컨테이너의 네트워크에서
down()  { dc down -v -t 1; }
