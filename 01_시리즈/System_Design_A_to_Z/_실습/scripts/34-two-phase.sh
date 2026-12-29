# 두 DB에 걸친 2단계 커밋을 손으로 해 봐요. 먼저  PG_OPTS="-c max_prepared_transactions=10" ./box up pg
. ".runtime/${BOX:-box}.env"
q() { docker exec -i -e PGOPTIONS="-c client_min_messages=warning" "$PG_BOX" psql -X -q -U postgres -d "$1" -At -F ' | ' -c "$2" 2>&1 | grep -v CONTEXT | sed 's/^/  /'; }
qq() { docker exec -i -e PGOPTIONS="-c client_min_messages=warning" "$PG_BOX" psql -X -q -U postgres -d "$1" -v ON_ERROR_STOP=1 -At > /dev/null || { echo "실패: $1"; exit 1; }; }
ago() { python3 -c "import time; print(f'{time.time()-$1:.1f}')"; }
for d in rental pay; do echo "DROP DATABASE IF EXISTS $d WITH (FORCE)" | qq postgres; echo "CREATE DATABASE $d" | qq postgres; done
qq rental <<< "CREATE TABLE bikes(id text PRIMARY KEY, held_by text); INSERT INTO bikes VALUES ('B17', NULL)"
qq pay <<< "CREATE TABLE holds(ride text PRIMARY KEY, won int)"
echo "[1단계: 두 DB에 '커밋할 수 있나요?']"
qq rental <<< "BEGIN; UPDATE bikes SET held_by = 'R1' WHERE id = 'B17'; PREPARE TRANSACTION 'R1-대여'"
qq pay    <<< "BEGIN; INSERT INTO holds VALUES ('R1', 1000); PREPARE TRANSACTION 'R1-요금'"
q postgres "SELECT database, gid, '준비됨' FROM pg_prepared_xacts ORDER BY database DESC"
echo "[여기서 조정하던 프로그램이 꺼짐. 다른 요청이 B17을 고치려 함]"
t=$(python3 -c 'import time; print(time.time())'); q rental "SET lock_timeout = '2s'; UPDATE bikes SET held_by = 'R2' WHERE id = 'B17'"; echo "  $(ago $t)초 기다렸어요"
echo "[DB 프로세스 하나를 강제로 죽여 DB가 스스로 복구하게 함]"
pid=$(docker exec "$PG_BOX" psql -X -U postgres -At -c "SELECT pid FROM pg_stat_activity WHERE backend_type = 'walwriter'"); docker exec "$PG_BOX" bash -c "kill -9 $pid"; sleep 1
for _ in $(seq 50); do docker exec "$PG_BOX" psql -h 127.0.0.1 -U postgres -c 'select 1' > /dev/null 2>&1 && break; sleep 0.2; done
echo "  복구 뒤에도 준비된 채: $(q postgres 'SELECT count(*) FROM pg_prepared_xacts' | tr -d ' ')건"; q rental "SET lock_timeout = '500ms'; UPDATE bikes SET held_by = 'R2' WHERE id = 'B17'"
echo "[2단계: 사람이 대여 DB부터 커밋]"; qq rental <<< "COMMIT PREPARED 'R1-대여'"
echo "  대여 DB: B17의 주인 $(q rental "SELECT held_by FROM bikes" | tr -d ' '),  요금 DB: 승인 $(q pay 'SELECT count(*) FROM holds' | tr -d ' ')건"
qq pay <<< "COMMIT PREPARED 'R1-요금'"; echo "[요금 DB도 커밋]"; echo "  요금 DB: 승인 $(q pay 'SELECT count(*) FROM holds' | tr -d ' ')건"
