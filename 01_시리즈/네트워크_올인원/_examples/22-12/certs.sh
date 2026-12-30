#!/bin/sh
# 작은 인증 기관을 하나 만들고 서비스마다 신분증(인증서)을 줘요. 이름은 spiffe://lab/서비스 꼴이에요. 실습에만 써요
set -e; mkdir -p /certs; cd /certs
openssl req -x509 -newkey ec -pkeyopt ec_paramgen_curve:P-256 -nodes -days 30 -subj "/CN=lab mesh CA" -keyout ca.key -out ca.crt 2>/dev/null
for s in rental bike point; do
  openssl req -newkey ec -pkeyopt ec_paramgen_curve:P-256 -nodes -subj "/CN=$s" -keyout $s.key -out $s.csr 2>/dev/null
  printf "subjectAltName=URI:spiffe://lab/$s\nbasicConstraints=critical,CA:FALSE\nkeyUsage=critical,digitalSignature\nextendedKeyUsage=serverAuth,clientAuth\n" > $s.ext
  openssl x509 -req -in $s.csr -CA ca.crt -CAkey ca.key -CAcreateserial -days 1 -extfile $s.ext -out $s.crt 2>/dev/null
done; chmod 644 *
