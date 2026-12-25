# 지시서 11절: 임시 PostgreSQL 17을 직접 켜서 권한을 시험해요. 깔린 곳을 못 찾으면 PG_BIN에 적어 주세요.
#   bash scripts/pg-local.sh          두 계정의 권한
#   bash scripts/pg-local.sh --suite  같은 시험 15건을 PostgreSQL에서
for d in "${PG_BIN:-}" /opt/homebrew/opt/postgresql@17/bin /usr/local/opt/postgresql@17/bin /usr/lib/postgresql/17/bin /opt/pg17/bin; do
  [ -n "$d" ] && [ -x "$d/initdb" ] && { PG_BIN=$d; break; }
done
[ -x "${PG_BIN:-}/initdb" ] || { echo "PostgreSQL 17이 이 컴퓨터에 깔려 있어야 해요. PG_BIN에 initdb가 있는 폴더를 적어 주세요"; exit 2; }
PG_JAR=${PG_JAR:-$(ls ~/.m2/repository/org/postgresql/postgresql/42.7.14/postgresql-42.7.14.jar 2>/dev/null)}
[ -n "$PG_JAR" ] || { echo "PG_JAR에 postgresql-42.7.14.jar의 위치를 적어 주세요"; exit 2; }
export PG_BIN PG_JAR
work=$(mktemp -d); trap 'rm -rf "$work"' EXIT
cp -r "$(dirname "$0")/../lab09/." "$work"; rm -rf "$work/target"; cd "$work" || exit 2
run=("${PY:-python3}" ownership/run_pg.py "$@")
if [ "$(id -u)" = 0 ]; then      # PostgreSQL은 root로 켤 수 없어요
  home=$(getent passwd "${LAB_USER:=nobody}" | cut -d: -f6); [ -d "$home" ] || home=$work      # 집이 없는 계정이면 라이브러리를 임시 폴더에 받아요
  cp "$PG_JAR" "$work/pg.jar"; PG_JAR=$work/pg.jar; chown -R "$LAB_USER" "$work"; run=(runuser -u "$LAB_USER" -- env HOME="$home" "${run[@]}")
fi
"${run[@]}" > log.txt 2>&1; code=$?
grep -E '^(same local|rent |points |final|PostgreSQL suite|Traceback|.*Error)' log.txt; grep -E 'Tests run:.*Skipped: 0$' log.txt | tail -1 | sed 's/^\[INFO\] //'
exit $code
