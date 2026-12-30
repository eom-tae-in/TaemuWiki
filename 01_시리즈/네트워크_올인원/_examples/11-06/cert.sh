#!/bin/sh
# 실습용 인증서 하나를 만들어요. 이름은 dns.example.com, 주소는 172.28.62.54
# certs/cert.pem은 믿을 목록에 넣는 공개된 쪽, key.pem은 서버만 갖는 비밀 키예요
mkdir -p certs
docker run --rm -v "$PWD/certs:/c" netlab:1 sh -c '
  openssl req -x509 -newkey ec -pkeyopt ec_paramgen_curve:prime256v1 -nodes \
    -keyout /c/key.pem -out /c/cert.pem -days 7 -subj "/CN=dns.example.com" \
    -addext "subjectAltName=DNS:dns.example.com,IP:172.28.62.54" 2> /dev/null
  chmod 644 /c/key.pem'
docker run --rm -v "$PWD/certs:/c" eclipse-temurin:25-jdk sh -c '
  rm -f /c/trust.p12
  keytool -importcert -noprompt -alias dns -file /c/cert.pem \
    -keystore /c/trust.p12 -storepass changeit 2> /dev/null'
ls certs
