# 15장: DB가 켜진 것과 받을 준비가 된 것은 달라요. 표를 바꾸는 작업(migrate)을 언제 시작하나
. "$(dirname "$0")/../common.sh"; image moduta > /dev/null; F=$LAB/compose/ch15/ready.yaml; docker pull -q postgres:17 > /dev/null
one() { local p=if-15$1-$$ t c; export WAIT=$3 CHECK=$4 RETRIES=$5; dc() { docker compose -p $p -f "$F" "$@"; }; t=$(date +%s)
  dc up -d > $TMP/$1.up 2>&1; c=$(docker wait $p-migrate-1); t=$(( $(date +%s) - t ))
  printf '%s\t%s\t%s초 뒤\t%s\n' "$2" "$c" "$t" "$(dc logs --no-log-prefix migrate 2>&1 | grep -oE '이번에 적용한 것.*|Connection to db:5432 refused' | tail -1)" > $TMP/$1.row; dc down -v > /dev/null 2>&1; }
one a "시작 순서만 (started)" service_started "true" 0 & one b "소켓으로 묻는 검사 (pg_isready)" service_healthy "pg_isready -U moduta" 0 &
one c "네트워크로 묻는 검사 (-h 127.0.0.1)" service_healthy "pg_isready -U moduta -h 127.0.0.1" 0 & one d "순서만, 앱이 열 번 다시 시도" service_started "true" 10 & wait
{ printf '기다린 조건\t종료 코드\t끝난 때\t기록\n'; cat $TMP/?.row; } | table
