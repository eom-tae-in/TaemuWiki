# 15장: 다시 만들어도 남는 것과 사라지는 것, 바뀌지 않는 비밀번호, 이름이 다른 두 벌
. "$(dirname "$0")/../common.sh"; cd "$TMP"
cat > c.yaml <<'Y'
services:
  db:
    image: postgres:17
    environment: { POSTGRES_PASSWORD: "${PW:?비밀번호를 정해 주세요}" }
    ports: ["127.0.0.1:${PORT:-0}:5432"]
    volumes: [data:/var/lib/postgresql/data]
    healthcheck: { test: ["CMD", "pg_isready", "-h", "127.0.0.1"], interval: 1s, retries: 60 }
volumes: { data: }
Y
A=if-15x-$$; B=if-15y-$$; undo "PW=x docker compose -p $A -f $TMP/c.yaml down -v; PW=x docker compose -p $B -f $TMP/c.yaml down -v"
dc() { docker compose -p $1 -f c.yaml "${@:2}"; }
q() { dc $1 exec -T db psql -U postgres -At -c "$2" 2>&1 | head -1; }
login() { docker run --rm --network ${A}_default -e PGPASSWORD=$1 postgres:17 psql -h db -U postgres -At -c "select '들어감'" 2>&1 | grep -oE '들어감|password authentication failed'; }
say "[값이 빠지면]"; say "  $(env -u PW docker compose -p $A -f c.yaml config 2>&1 | tail -1 | grep -oE 'required variable.*')"
#region data
export PW=first; dc $A up -d --wait 2> /dev/null; q $A "create table rides(id text); insert into rides values ('R1')" > /dev/null
r1=$(q $A "select count(*) from rides"); dc $A down 2> /dev/null; dc $A up -d --wait 2> /dev/null; r2=$(q $A "select count(*) from rides")
export PW=second; dc $A up -d --wait 2> /dev/null; old=$(login first); new=$(login second)          # 설정의 비밀번호만 바꿔요
dc $B up -d --wait 2> /dev/null; r3=$(q $B "select count(*) from rides")                             # 같은 파일, 다른 이름
dc $A down -v 2> /dev/null; dc $A up -d --wait 2> /dev/null; r4=$(q $A "select count(*) from rides")
#endregion data
say; { printf '한 일\trides의 줄 수\n'; printf '%s\t%s\n' "처음" "$r1" "down 뒤에 up" "$r2" "이름만 바꿔 한 벌 더 (-p)" "$r3" "down -v 뒤에 up" "$r4"; } | sed 's/ERROR:  relation "rides" does not exist/표가 없어요/' | table
say; say "[POSTGRES_PASSWORD를 first에서 second로 바꾸고 다시 만든 뒤]"; say "  first로:  $old"; say "  second로: $new"
