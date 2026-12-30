# 두 브라우저를 잇는 실습.  . ./lib.sh
up() { docker compose up -d --quiet-pull 2>/dev/null; until docker exec mid curl -s -o /dev/null localhost:8080/hello; do sleep 0.3; done; }
down() { docker compose down -t 1 2>/dev/null; }
# meet jun|boss [stun|turn] [video] [초]    mina가 전화를 걸고 상대가 받아요
meet() { local other=$1 at=172.28.76.5; shift; [ "$other" = boss ] && at=172.28.77.5
  docker exec "$other" node /ex/19-07/peer.mjs answer $at "$@" & sleep 2; docker exec mina node /ex/19-07/peer.mjs call 172.28.76.5 "$@"; wait; }
# through 명령…   그 명령을 하는 동안 가운데 서버를 지나간 바이트
through() { local a b; a=$(count); "$@"; b=$(count); echo "가운데 서버를 지나간 바이트: 받음 $((${b% *} - ${a% *})), 보냄 $((${b#* } - ${a#* }))"; }
count() { docker exec mid awk '/eth/ { r += $2; t += $10 } END { print r, t }' /proc/net/dev; }
# (시험 상대가 같은 기계라 loopback을 허락했어요. 진짜 서버에서는 켜지 마세요)
# 임시 비밀번호를 받는 TURN을 3479번에 하나 더 켜고, 주어진 초 동안 통하는 비밀번호로 중계를 부탁해요.  ask 60
ask() { docker run -d --rm --name turn2 --network container:mid coturn/coturn:4.9 -n --log-file=stdout --use-auth-secret \
    --static-auth-secret=lab-secret --realm=lab --listening-port=3479 --min-port=40000 --max-port=40100 --allow-loopback-peers --cli-password=x >/dev/null 2>&1; sleep 1
  local pass; pass=$(docker exec mid java /ex/19-07/Pass.java "$1" mina); echo "이름과 비밀번호: $pass"
  docker exec turn2 timeout 8 turnutils_uclient -y -n 5 -m 1 -p 3479 -u "${pass% *}" -w "${pass#* }" 172.28.76.5 2>&1 | grep -iE "error|Total lost|cannot" | head -2; docker rm -f turn2 >/dev/null; }
