#!/bin/sh
# socat이 접속마다 실행해요. 상대의 주소와 포트는 socat이 환경 변수로 알려 줘요.
read -r _
[ "$1" = http ] && printf 'HTTP/1.0 200 OK\r\n\r\n'
echo "$(hostname) sees $SOCAT_PEERADDR:$SOCAT_PEERPORT"
