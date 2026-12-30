#!/bin/sh
# pc에서 server로 1MB를 TCP로 보내고 결과를 보여 줘요. 05-01의 compose가 떠 있어야 해요.
# 쓰는 법: sh ../05-09/send.sh   (05-01 폴더에서)
docker compose exec -T server sh -c 'timeout 14 socat -u TCP-LISTEN:9000,reuseaddr - | wc -c' > /tmp/received &
sleep 1
docker compose exec -T pc sh -c '
  head -c 1000000 /dev/zero | timeout 12 socat -u - TCP:172.28.26.20:9000 &
  sleep 3; ss -tino state established dst 172.28.26.20 | tail -n +2; wait' 2>/dev/null
wait
echo "server가 받은 바이트: $(cat /tmp/received)"
