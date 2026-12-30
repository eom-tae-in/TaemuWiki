# 32-03의 실습에서만 쓰는 이름들.  cd _examples/32-03 && . ./more.sh && up
. "$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)/../32-01/lib.sh"
login()  { me python3 /ex/32-03/login.py "$@"; }           # login 8 5   휴대폰 8대가 5초 동안 쉬지 않고 로그인    login save / login old / login forge 100
asked()  { me wget -qO- "http://user:8080/actuator/metrics/http.server.requests?tag=uri:/keys" 2> /dev/null | python3 -c 'import json,sys; t = sys.stdin.read(); print("공개 열쇠를 내준 횟수", int(json.loads(t)["measurements"][0]["value"]) if t else 0)'; }
cost()   { BCRYPT="$1" dc up -d user; ready; }             # cost 12     비밀번호를 섞는 횟수(2의 12제곱)를 바꿔 회원 서비스를 다시 켜요
rotate() { K="$D32/certs"; case "$1" in both) cp "$K/jwt.key" "$K/old.key";; *) rm -f "$K/old.key";; esac      # rotate both   새 열쇠로 바꾸고 옛 공개 열쇠도 함께 내줘요.  rotate only 는 새 것만
           openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out "$K/jwt.key" 2> /dev/null; chmod 644 "$K"/*.key; OLD_KID="${KID:-2026-12}"; KID="${2:-2027-01}"; export KID OLD_KID; dc up -d user; ready; }
