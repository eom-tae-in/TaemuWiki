#!/bin/sh
# 접속한 사람의 주소를 그대로 돌려주는 서버예요. "인터넷에서 내가 어떻게 보이나"를 확인할 때 써요.
#   TCP 8080: HTTP로 답해요    UDP 9000: 한 줄로 답해요
socat TCP4-LISTEN:8080,fork,reuseaddr EXEC:"sh $(dirname "$0")/answer.sh http" &
exec socat UDP4-RECVFROM:9000,fork,reuseaddr EXEC:"sh $(dirname "$0")/answer.sh"
