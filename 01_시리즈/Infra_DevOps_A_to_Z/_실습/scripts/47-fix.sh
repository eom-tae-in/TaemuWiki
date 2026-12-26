# 47장: 앱을 되돌려도 이미 잘못 적힌 자료는 그대로예요. 원장에 되돌리는 줄을 더해 바로잡아요
. "$(dirname "$0")/../common.sh"; C=if-fix-$$; undo "docker rm -fv $C"
docker run -d --name $C -e POSTGRES_PASSWORD=lab-only postgres:17 > /dev/null; until_ok 100 "docker exec $C pg_isready -U postgres -h 127.0.0.1"
q() { docker exec -i $C psql -U postgres -h 127.0.0.1 -qAt -F $'\t' -v ON_ERROR_STOP=1 -c "$1"; }
q "
create table ledger (id bigserial primary key, uid text, amount int, why text, key text unique, app text, at time);
insert into ledger (uid, amount, why, key, app, at) values
  ('U1', 1000, '전부터 있던 것', 'open:U1', 'r1', '09:00'), ('U2', 500, '전부터 있던 것', 'open:U2', 'r1', '09:00'), ('U3', 0, '전부터 있던 것', 'open:U3', 'r1', '09:00'),
  ('U3', 200, '이용 적립', 'ride:R0', 'r1', '09:50'),
  ('U1', 200, '이용 적립', 'ride:R1', 'r2', '10:03'), ('U1', 200, '이용 적립', 'r2:ride:R1', 'r2', '10:03'),     -- r2가 열쇠를 두 가지로 적어 두 번 줬어요
  ('U2', 200, '이용 적립', 'ride:R2', 'r2', '10:04'), ('U2', 200, '이용 적립', 'r2:ride:R2', 'r2', '10:04')"
show_() { q "select uid, sum(amount) from ledger group by uid order by uid" | awk -F'\t' '{printf "%s%s %s점", (NR > 1 ? ", " : ""), $1, $2}'; }
{ printf '한 일\t잔액\t원장의 줄\n'
  row() { printf '%s\t%s\t%s줄\n' "$1" "$(show_)" "$(q 'select count(*) from ledger')"; }
  row "r2가 두 번 준 뒤"; row "앱을 r1으로 되돌림"
cat > "$TMP/fix.sql" <<'EOF'
#region fix
insert into ledger (uid, amount, why, key, app, at)
select uid, -amount, '정정: 두 번 준 적립 회수', 'fix-1:' || key, 'fix-1', '10:40'
  from ledger where app = 'r2' and key like 'r2:ride:%'        -- 고칠 대상을 먼저 세어 보고 승인받아요
on conflict (key) do nothing                                   -- 두 번 돌려도 한 번만 들어가요
#endregion fix
EOF
  say "고칠 대상 $(q "select count(*), sum(amount) from ledger where app = 'r2' and key like 'r2:ride:%'" | sed 's/\t/줄, 모두 /')점" > "$TMP/target"
  F=$(grep -v '^#' "$TMP/fix.sql"); q "$F"; row "정정을 돌림"; q "$F"; row "실수로 한 번 더 돌림"; } | table
say; cat "$TMP/target"; head_ "U1의 원장. 무슨 일이 있었는지 그대로 남아요"
{ printf '때\t이유\t점수\t열쇠\n'; q "select to_char(at, 'HH24:MI'), why, to_char(amount, 'FMSG999G990'), key from ledger where uid = 'U1' order by id"; } | table
