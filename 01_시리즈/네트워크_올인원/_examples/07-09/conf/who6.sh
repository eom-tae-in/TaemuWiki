#!/bin/sh
# socat이 접속마다 실행해요. 사용: who6.sh <내 이름>   상대의 주소는 socat이 환경 변수로 알려 줘요
read -r _
printf 'HTTP/1.0 200 OK\r\n\r\n'
echo "$1 sees $SOCAT_PEERADDR:$SOCAT_PEERPORT"
