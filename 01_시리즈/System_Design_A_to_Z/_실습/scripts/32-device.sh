# 자물쇠의 확인을 끄고 대여해요. 그다음 같은 명령과 같은 확인을 여러 번 보내 봐요. 먼저 ./box up pg
. ./capstone.sh; trap cap_down EXIT; cap_build; cap_db; A=$(free_port); L=$(free_port); lock_up $L http://127.0.0.1:$A; app_up $A $L
hold()  { curl -s -o /dev/null -w '%{http_code}' -X POST "http://127.0.0.1:$A/v1/ride-intents" -H "Authorization: Bearer $1" -H "Idempotency-Key: $2" -H 'Content-Type: application/json' -d '{"bike_id":"B17"}'; }
moves() { curl -s "http://127.0.0.1:$L/moves"; }
said()  { curl -s "http://127.0.0.1:$L/lock?command=$1&bike=B17&gen=$2&result=$3"; }             # 자물쇠가 확인을 보내고 서버의 답을 돌려줘요
now()   { echo "  서버: $(cap_sql "SELECT 'R' || r.id || ' ' || state || ', 명령 C' || c.id || ' ' || c.status || ', 보낸 횟수 ' || attempts FROM rides r JOIN lock_commands c ON c.ride_id = r.id ORDER BY r.id DESC LIMIT 1")   자물쇠가 움직인 횟수: $(moves)"; }
again() { cap_sql "UPDATE lock_commands SET status = 'PENDING', lease_until = NULL WHERE id = $1"; until_sql SENT "SELECT status FROM lock_commands WHERE id = $1"; }
curl -s -X POST -d 'confirm=off' "http://127.0.0.1:$L/mode"
echo "[U1이 B17을 빌림. 자물쇠는 열렸지만 확인이 사라짐]"; hold lab-a-u1 K1 > /dev/null; until_sql UNKNOWN "SELECT state FROM rides WHERE id = 1"; now
echo "  U2가 같은 자전거를 누르면: $(hold lab-a-u2 K2)"
echo "[보낸 표시를 못 남기고 꺼진 것처럼, 같은 C1을 다시 보냄]"; again 1; now
echo "[확인이 두 번 도착]"; echo "  첫 번째: $(said C1 8 UNLOCKED)   두 번째: $(said C1 8 UNLOCKED)"; now
echo "[반납하고 U2가 빌린 뒤, U1의 옛 명령과 옛 확인이 도착]"
curl -s -o /dev/null -X POST "http://127.0.0.1:$A/v1/rides/R1/return" -H "Authorization: Bearer lab-a-u1"; said C1 8 LOCKED > /dev/null
hold lab-a-u2 K3 > /dev/null; until_sql SENT "SELECT status FROM lock_commands WHERE id = 2"
echo "  옛 명령 C1(세대 8)에 자물쇠의 답: $(curl -s -o /dev/null -w '%{http_code}' -X POST "http://127.0.0.1:$L/commands" -d '{"command_id":"C1","tenant_id":"A","bike_id":"B17","kind":"UNLOCK","generation":8}')"
echo "  옛 확인 C1에 서버의 답: $(said C1 8 UNLOCKED),  R1은 $(cap_sql 'SELECT state FROM rides WHERE id = 1')"; now
