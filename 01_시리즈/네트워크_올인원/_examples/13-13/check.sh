#!/bin/bash
# https를 붙인 뒤 확인하는 스크립트.  bash check.sh <도메인> [믿는 목록 파일]
# 진짜 사이트에는 도메인만 적어요. 내가 운영하는 곳에만 써요
D=$1; CA=${2:-/etc/ssl/certs/ca-certificates.crt}
say() { printf '%-22s %s\n' "$1" "$2"; }
s() { openssl s_client -connect "$D:443" -servername "$D" -CAfile "$CA" "$@" < /dev/null 2>&1; }
can() { s "$@" -cipher 'DEFAULT:@SECLEVEL=0' | grep -q 'Cipher is [A-Z]' && echo 받음 || echo 거절; }
all=$(s -verify_hostname "$D")
say '사슬과 이름' "$(grep -am1 'Verify return code' <<< "$all" | sed 's/.*code: //')"
say '보낸 인증서 수' "$(s -showcerts | grep -c 'BEGIN CERT')"
say '끝나는 날' "$(openssl x509 -noout -enddate <<< "$all" | cut -d= -f2)"
for v in tls1 tls1_1 tls1_2 tls1_3; do say "$v" "$(can -$v)"; done
say 'HTTP 버전' "$(curl -s --cacert "$CA" -o /dev/null -w '%{http_version}' "https://$D/")"
say 'http로 부르면' "$(curl -s -o /dev/null -w '%{http_code} %{redirect_url}' "http://$D/")"
say 'HSTS' "$(curl -skI "https://$D/" | tr -d '\r' | grep -i '^strict' | cut -d' ' -f2- | grep . || echo 없음)"
