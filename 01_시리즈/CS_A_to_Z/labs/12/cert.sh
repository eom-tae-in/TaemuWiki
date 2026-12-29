#!/usr/bin/env bash
# 실습용 인증 기관을 만들고, 인증서 확인이 실패하는 네 경우를 봐요. 파일은 임시 폴더에만 생겨요.
set -euo pipefail
dir=$(mktemp -d); trap 'rm -rf "$dir"' EXIT; cd "$dir"
key() { openssl genpkey -algorithm EC -pkeyopt ec_paramgen_curve:P-256 -out "$1.key" 2>/dev/null; }
issue() {  # 이름, 서명할 기관, 확장. 기간은 90일
  key "$1"; openssl req -new -key "$1.key" -subj "/CN=$1" -out "$1.csr"
  printf '%s\n' "$3" > "$1.ext"
  openssl x509 -req -in "$1.csr" -CA "$2.crt" -CAkey "$2.key" -days 90 -extfile "$1.ext" -out "$1.crt" 2>/dev/null
}
check() { echo "$1"; shift; { openssl verify "$@" 2>&1 || true; } | grep -E "OK|^error" | sed 's/^/    /'; }

key root; openssl req -x509 -new -key root.key -subj "/CN=Lab Root" -days 3650 -addext "keyUsage=critical,keyCertSign" -out root.crt
issue middle root $'basicConstraints=critical,CA:TRUE,pathlen:0\nkeyUsage=critical,keyCertSign'
issue rental middle $'subjectAltName=DNS:rental.pebble.test\nextendedKeyUsage=serverAuth'

echo "인증서의 내용:"; openssl x509 -in rental.crt -noout -issuer -ext subjectAltName | sed 's/^/    /'
V=(-CAfile root.crt -purpose sslserver -verify_hostname)
check "1. 정상: 뿌리를 믿고, 중간 인증서도 받음" "${V[@]}" rental.pebble.test -untrusted middle.crt rental.crt
check "2. 이름이 다름: bank.pebble.test에 접속했는데 이 인증서를 받음" "${V[@]}" bank.pebble.test -untrusted middle.crt rental.crt
check "3. 갱신을 잊은 채 100일 뒤" "${V[@]}" rental.pebble.test -attime $(($(date +%s) + 100 * 86400)) -untrusted middle.crt rental.crt
check "4. 서버가 중간 인증서를 안 보냄" "${V[@]}" rental.pebble.test rental.crt
check "5. 이 기관을 믿지 않는 컴퓨터" -no-CAfile -no-CApath -no-CAstore -verify_hostname rental.pebble.test -untrusted middle.crt rental.crt
