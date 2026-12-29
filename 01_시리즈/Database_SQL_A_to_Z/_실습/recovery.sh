#!/usr/bin/env bash
# 25장 실습: 잘못 지운 데이터를 백업에서 되살리기
#   ./recovery.sh mysql   전체 백업, 업무, 사고, 백업 복원, 시점 복구, 되돌려 넣기를 차례로 해요
#   ./recovery.sh pg      같은 순서를 PostgreSQL에서 해요
#   ./recovery.sh torn    표를 하나씩 따로 백업하면 무엇이 깨지는지 두 제품에서 봐요
#   ./recovery.sh clean   이 실습이 만든 컨테이너와 볼륨을 지워요
# 평소 쓰는 실습 DB(dbatoz-mysql-1, dbatoz-postgres-1)는 건드리지 않아요.
# '운영'을 흉내 내는 컨테이너와 '복원 연습용' 컨테이너를 따로 만들어요.
set -euo pipefail
cd "$(dirname "$0")"
LIVE=dbatoz-rec-live; REST=dbatoz-rec-restore; VOL=dbatoz-rec-backup
OUT="$(mktemp -d)"; trap 'rm -rf "$OUT"' EXIT
TIMEFORMAT='   (%R초 걸림)'
step() { echo; echo "■ $*"; }
clean() { docker rm -fv $LIVE $REST > /dev/null 2>&1 || true; docker volume rm $VOL > /dev/null 2>&1 || true; }

# 사고가 나기 전에 들어온 업무, 사고, 사고가 난 뒤에 들어온 업무
BEFORE="INSERT INTO rental VALUES ('A','R09','S1','U4','2026-05-18 05:00:00','CLOSED',1300);
        INSERT INTO payment_attempt VALUES ('A','P06','R09','CAPTURED',1300);
        INSERT INTO rental VALUES ('B','R03','S1','U2','2026-05-18 05:10:00','CLOSED',700);
        INSERT INTO payment_attempt VALUES ('B','P03','R03','CAPTURED',700);"
MISTAKE="DELETE FROM payment_attempt WHERE pay_state = 'CAPTURED'"
AFTER="INSERT INTO rental VALUES ('A','R10','S2','U5','2026-05-18 06:00:00','CLOSED',900);
       INSERT INTO payment_attempt VALUES ('A','P07','R10','CAPTURED',900);"

# 표마다 모든 줄을 기본 키 순서로 꺼내 파일에 적어요. 두 파일이 같으면 내용이 같은 거예요
dump_rows() {  # dump_rows <컨테이너> <파일>
  : > "$2"
  for t in "station:tenant_id, station_id" "rental:tenant_id, rental_id" "payment_attempt:tenant_id, attempt_id"; do
    echo "== ${t%%:*}" >> "$2"; q "$1" "SELECT * FROM ${t%%:*} ORDER BY ${t#*:}" >> "$2"
  done
}
same() {  # same <파일1> <파일2> : 줄 단위로 비교해요
  if diff "$1" "$2" > "$OUT/diff"; then echo "   같음: 모든 표의 모든 줄이 일치해요 ($(grep -vc '^==' "$1")줄)"
  else echo "   다름:"; grep '^[<>]' "$OUT/diff" | sed 's/^</     왼쪽에만 /; s/^>/     오른쪽에만 /'; fi
}
money() { q "$1" "SELECT 'captured', COUNT(*), COALESCE(SUM(amount_krw), 0) FROM payment_attempt WHERE pay_state = 'CAPTURED'" | sed 's/^captured \([0-9]*\) \([0-9]*\)/   성공한 결제 \1건, \2원/'; }

# ───────────────────────────── MySQL ─────────────────────────────
wait_my() { until docker exec -e MYSQL_PWD=lab "$1" mysql -h127.0.0.1 -uroot -e 'SELECT 1' > /dev/null 2>&1; do sleep 0.5; done; }
my() { local c=$1; shift; docker exec -i -e MYSQL_PWD=lab "$c" mysql -uroot --default-character-set=utf8mb4 "$@"; }
binlog() { docker run --rm -v $VOL:/backup:ro dbatoz-binlog mysqlbinlog "$@"; }

run_mysql() {
  q() { my "$1" -N dblab -e "$2" | tr '\t' ' '; }
  docker build -q -t dbatoz-binlog recovery > /dev/null
  docker run -d --name $LIVE -e MYSQL_ROOT_PASSWORD=lab -v $VOL:/backup mysql:8.4 > /dev/null; wait_my $LIVE
  my $LIVE -e 'CREATE DATABASE dblab'; my $LIVE dblab < sql/base_a.sql

  step "1. 전체 백업을 떠요 (mysqldump)"
  # #region my-backup
  docker exec -e MYSQL_PWD=lab $LIVE sh -c \
    'mysqldump -uroot --single-transaction --source-data=2 \
       --routines --triggers --events dblab > /backup/full.sql'
  docker exec $LIVE grep -m1 'CHANGE REPLICATION SOURCE' /backup/full.sql
  # #endregion

  step "2. 백업 뒤에도 업무는 계속돼요. 대여 2건, 결제 2건이 들어와요"
  my $LIVE dblab -e "$BEFORE"; money $LIVE; dump_rows $LIVE "$OUT/before"

  step "3. 사고: 실패한 결제 시도를 지우려다 FAILED 자리에 CAPTURED를 적었어요"
  echo "   $MISTAKE"; my $LIVE dblab -e "$MISTAKE"; money $LIVE
  echo "   사고를 모른 채 대여 1건, 결제 1건이 더 들어와요"; my $LIVE dblab -e "$AFTER"; money $LIVE

  step "4. 바이너리 로그를 안전한 곳에 복사하고, 사고가 어디 적혔는지 찾아요"
  # #region my-find
  my $LIVE -e 'FLUSH BINARY LOGS'
  docker exec $LIVE sh -c 'cp /var/lib/mysql/binlog.[0-9]* /backup/'
  LINE=$(docker exec $LIVE grep -m1 'CHANGE REPLICATION SOURCE' /backup/full.sql)
  FILE=$(sed "s/.*LOG_FILE='\([^']*\)'.*/\1/" <<< "$LINE")
  POS=$(sed 's/.*LOG_POS=\([0-9]*\).*/\1/' <<< "$LINE")
  binlog --start-position="$POS" --base64-output=DECODE-ROWS --verbose \
    "/backup/$FILE" > "$OUT/binlog.txt"
  # #endregion
  grep -E "^### (INSERT|DELETE|UPDATE)" "$OUT/binlog.txt" | uniq -c
  # DELETE가 든 트랜잭션의 BEGIN 바로 앞 위치(at N)를 찾아요
  STOP=$(awk '/^# at /{at=$3} /^BEGIN/{begin=at} /^### DELETE/{print begin; exit}' "$OUT/binlog.txt")
  NEXT=$(awk '/^### DELETE/{seen=1} seen && /^COMMIT/{getline; while ($0 !~ /^# at /) getline; print $3; exit}' "$OUT/binlog.txt")
  echo "   백업 위치 $FILE $POS, 사고 트랜잭션 $STOP 부터 $NEXT 앞까지"

  step "5. 다른 서버에 백업만 되살려 봐요"
  docker run -d --name $REST -e MYSQL_ROOT_PASSWORD=lab -v $VOL:/backup:ro mysql:8.4 > /dev/null; wait_my $REST
  # #region my-restore
  my $REST -e 'CREATE DATABASE dblab'
  time docker exec -e MYSQL_PWD=lab $REST sh -c 'mysql -uroot dblab < /backup/full.sql'
  # #endregion
  money $REST; dump_rows $REST "$OUT/dump_only"; echo "   사고 직전(왼쪽)과 비교:"; same "$OUT/before" "$OUT/dump_only"

  step "6. 바이너리 로그를 사고 직전까지 이어서 적용해요 (시점 복구)"
  # #region my-pitr
  time binlog --start-position="$POS" --stop-position="$STOP" \
    "/backup/$FILE" | my $REST
  # #endregion
  money $REST; dump_rows $REST "$OUT/pitr"; echo "   사고 직전(왼쪽)과 비교:"; same "$OUT/before" "$OUT/pitr"

  step "7. 지워진 줄만 운영에 되돌려 넣어요. 사고 뒤에 들어온 업무는 그대로 둬요"
  # #region my-repair
  docker exec -e MYSQL_PWD=lab $REST mysqldump -uroot \
    --no-create-info --skip-triggers --insert-ignore \
    --where="pay_state = 'CAPTURED'" dblab payment_attempt | my $LIVE dblab
  # #endregion
  money $LIVE; dump_rows $LIVE "$OUT/after"; echo "   사고 직전(왼쪽)과 지금 운영(오른쪽) 비교:"; same "$OUT/before" "$OUT/after"
}

# ─────────────────────────── PostgreSQL ───────────────────────────
wait_pg() { until docker exec "$1" psql -h 127.0.0.1 -U postgres -c 'SELECT 1' > /dev/null 2>&1; do sleep 0.5; done; }
pgx() { local c=$1; shift; docker exec -i "$c" psql -U postgres -q -v ON_ERROR_STOP=1 "$@"; }

run_pg() {
  q() { pgx "$1" -d dblab -At -F ' ' -c "$2"; }
  docker volume create $VOL > /dev/null
  docker run --rm -v $VOL:/backup postgres:17 sh -c 'mkdir -p /backup/wal && chown -R postgres:postgres /backup'
  # #region pg-archive
  docker run -d --name $LIVE \
    -e POSTGRES_PASSWORD=lab -v $VOL:/backup postgres:17 \
    -c archive_mode=on \
    -c 'archive_command=test ! -f /backup/wal/%f && cp %p /backup/wal/%f' \
    > /dev/null
  # #endregion
  wait_pg $LIVE
  pgx $LIVE -c 'CREATE DATABASE dblab'; pgx $LIVE -d dblab < sql/base_a.sql

  step "1. 전체 백업을 떠요 (pg_basebackup, 그리고 비교용 pg_dump)"
  # #region pg-backup
  docker exec -u postgres $LIVE \
    pg_basebackup -D /backup/base --checkpoint=fast -X stream
  docker exec -u postgres $LIVE pg_dump -Fc -f /backup/dblab.dump dblab
  # #endregion
  docker exec $LIVE sh -c 'grep -E "^(START WAL|START TIME)" /backup/base/backup_label; du -sh /backup/base /backup/dblab.dump' | sed 's/^/   /'

  step "2. 백업 뒤에도 업무는 계속돼요. 대여 2건, 결제 2건이 들어와요"
  pgx $LIVE -d dblab -c "$BEFORE"; money $LIVE; dump_rows $LIVE "$OUT/before"

  step "3. 사고: 실패한 결제 시도를 지우려다 FAILED 자리에 CAPTURED를 적었어요"
  echo "   $MISTAKE"; pgx $LIVE -d dblab -c "$MISTAKE"; money $LIVE
  echo "   사고를 모른 채 대여 1건, 결제 1건이 더 들어와요"; pgx $LIVE -d dblab -c "$AFTER"; money $LIVE

  step "4. 쓰던 WAL 파일을 보관소로 넘기고, 사고가 어디 적혔는지 찾아요"
  # #region pg-find
  LAST=$(pgx $LIVE -At -c 'SELECT pg_walfile_name(pg_switch_wal())')
  until docker exec $LIVE test -f "/backup/wal/$LAST"; do sleep 0.2; done
  docker exec $LIVE \
    pg_waldump --path=/backup/wal --rmgr=Heap --rmgr=Transaction "$LAST" \
    > "$OUT/wal.txt" 2> /dev/null || true
  # #endregion
  grep -E 'desc: (DELETE|COMMIT)' "$OUT/wal.txt" | sed -E 's/ +/ /g; s/rmgr: //; s/len \(rec\/tot\): [0-9 \/]+, //; s/, prev [^,]*,/,/; s/^/   /' | tail -9
  BAD=$(sed -nE 's/.*tx: +([0-9]+),.*desc: DELETE .*/\1/p' "$OUT/wal.txt" | tail -1)
  echo "   사고 트랜잭션 번호: $BAD"

  step "5. 다른 서버에 백업만 되살려 봐요 (pg_restore)"
  docker run -d --name $REST -e POSTGRES_PASSWORD=lab -v $VOL:/backup:ro postgres:17 > /dev/null; wait_pg $REST
  # #region pg-restore
  pgx $REST -c 'CREATE DATABASE dblab'
  time docker exec $REST pg_restore -U postgres -d dblab --exit-on-error /backup/dblab.dump
  # #endregion
  money $REST; dump_rows $REST "$OUT/dump_only"; echo "   사고 직전(왼쪽)과 비교:"; same "$OUT/before" "$OUT/dump_only"
  docker rm -fv $REST > /dev/null

  step "6. 기본 백업에 WAL을 사고 직전까지 이어서 적용해요 (시점 복구)"
  # #region pg-pitr
  docker run -d --name $REST -v $VOL:/backup:ro --entrypoint bash postgres:17 -c "
    cp -r /backup/base/. /var/lib/postgresql/data/
    touch /var/lib/postgresql/data/recovery.signal
    chown -R postgres:postgres /var/lib/postgresql/data
    chmod 700 /var/lib/postgresql/data
    exec gosu postgres postgres \
      -c restore_command='cp /backup/wal/%f %p' \
      -c recovery_target_xid=$BAD \
      -c recovery_target_inclusive=off \
      -c recovery_target_action=promote" > /dev/null
  time wait_pg $REST
  # #endregion
  until [ "$(pgx $REST -At -c 'SELECT pg_is_in_recovery()')" = f ]; do sleep 0.3; done
  docker logs $REST 2>&1 | grep -E 'point-in-time|restored log|recovery stopping|selected new' | sed -E 's/^[0-9-]+ ([0-9:.]+) UTC \[[0-9]+\] LOG: +/   \1 /'
  money $REST; dump_rows $REST "$OUT/pitr"; echo "   사고 직전(왼쪽)과 비교:"; same "$OUT/before" "$OUT/pitr"

  step "7. 지워진 줄만 운영에 되돌려 넣어요. 사고 뒤에 들어온 업무는 그대로 둬요"
  # #region pg-repair
  docker exec $REST psql -U postgres -d dblab -c \
    "COPY (SELECT * FROM payment_attempt WHERE pay_state = 'CAPTURED') TO STDOUT" > "$OUT/lost.tsv"
  { echo "BEGIN; CREATE TEMP TABLE lost (LIKE payment_attempt); COPY lost FROM STDIN;"; cat "$OUT/lost.tsv"; echo '\.'
    echo "INSERT INTO payment_attempt SELECT * FROM lost ON CONFLICT DO NOTHING; COMMIT;"; } | pgx $LIVE -d dblab
  # #endregion
  money $LIVE; dump_rows $LIVE "$OUT/after"; echo "   사고 직전(왼쪽)과 지금 운영(오른쪽) 비교:"; same "$OUT/before" "$OUT/after"
}

# ─────────────── 틀려 보기: 표를 하나씩 따로 백업해요 ───────────────
ORPHAN="SELECT p.tenant_id, p.attempt_id, p.rental_id FROM payment_attempt p LEFT JOIN rental r
        ON r.tenant_id = p.tenant_id AND r.rental_id = p.rental_id WHERE r.rental_id IS NULL ORDER BY 1, 2"
run_torn() {
  step "MySQL: rental을 백업하고, 그사이 업무가 들어오고, payment_attempt를 백업해요"
  q() { my "$1" -N dblab -e "$2" | tr '\t' ' '; }
  docker run -d --name $LIVE -e MYSQL_ROOT_PASSWORD=lab -v $VOL:/backup mysql:8.4 > /dev/null; wait_my $LIVE
  my $LIVE -e 'CREATE DATABASE dblab; CREATE DATABASE dbcheck'; my $LIVE dblab < sql/base_a.sql
  # #region my-torn
  docker exec -e MYSQL_PWD=lab $LIVE sh -c 'mysqldump -uroot dblab station rental > /backup/1_rental.sql'
  my $LIVE dblab -e "$BEFORE"
  docker exec -e MYSQL_PWD=lab $LIVE sh -c 'mysqldump -uroot dblab payment_attempt > /backup/2_payment.sql'
  docker exec -e MYSQL_PWD=lab $LIVE sh -c 'cat /backup/1_rental.sql /backup/2_payment.sql | mysql -uroot dbcheck'; echo "   복원 종료 코드 $?"
  # #endregion
  echo "   대여가 없는 결제:"; my $LIVE -N dbcheck -e "$ORPHAN" | tr '\t' ' ' | sed 's/^/     /'
  echo "   외래 키 수: $(my $LIVE -N -e "SELECT COUNT(*) FROM information_schema.referential_constraints WHERE constraint_schema = 'dbcheck' AND table_name = 'payment_attempt'")"
  clean
  step "PostgreSQL: 같은 순서"
  docker run -d --name $LIVE -e POSTGRES_PASSWORD=lab postgres:17 > /dev/null; wait_pg $LIVE
  pgx $LIVE -c 'CREATE DATABASE dblab' -c 'CREATE DATABASE dbcheck'; pgx $LIVE -d dblab < sql/base_a.sql
  # #region pg-torn
  docker exec $LIVE pg_dump -U postgres -t station -t rental -f /tmp/1_rental.sql dblab
  pgx $LIVE -d dblab -c "$BEFORE"
  docker exec $LIVE pg_dump -U postgres -t payment_attempt -f /tmp/2_payment.sql dblab
  docker exec $LIVE sh -c 'cat /tmp/1_rental.sql /tmp/2_payment.sql | psql -q -U postgres -d dbcheck' > /dev/null 2> "$OUT/err" && echo "   복원 종료 코드 $?"
  # #endregion
  sed 's/^/   /' "$OUT/err"
  echo "   대여가 없는 결제:"; pgx $LIVE -d dbcheck -At -F ' ' -c "$ORPHAN" | sed 's/^/     /'
  echo "   외래 키 수: $(pgx $LIVE -d dbcheck -At -c "SELECT COUNT(*) FROM pg_constraint WHERE contype = 'f' AND conrelid = 'payment_attempt'::regclass")"
}

save() {  # 화면에 보이는 출력을 단계별 파일로도 남겨요
  mkdir -p results/recovery
  "$0" "$1" 2>&1 | tee /dev/stderr | awk -v k="$1" '
    /^■ [0-9]/{n=substr($2, 1, 1)} /^$/{next} {f="results/recovery/" k "_" (n == "" ? 1 : n) ".txt"; if (!(f in seen)) {printf "" > f; seen[f]=1} print >> f}'
}
if [ "${2:-}" = "--save" ]; then save "$1"; exit; fi
case "${1:-help}" in
  torn)  clean; run_torn;  clean ;;
  mysql) clean; run_mysql; clean ;;
  pg)    clean; run_pg;    clean ;;
  clean) clean ;;
  *)     sed -n '2,8p' "$0" ;;
esac
