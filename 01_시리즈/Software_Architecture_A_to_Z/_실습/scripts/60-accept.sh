# 세 판의 인수 시험. 진짜 프로세스를 켜고, PostgreSQL이 있으면 거기에 저장해요. 세 판을 나란히 돌리고 차례로 보여 줘요
cd "$(dirname "$0")/../capstone" || exit 2; . ../.runtime/"${BOX:-box}".env 2> /dev/null; export PG_URL
mvn -q -B -ntp ${OFFLINE:+-o} process-classes 2>&1 | grep -v '^Picked'
t=$(mktemp -d); trap 'rm -rf "$t"' EXIT
for v in v1 v2 v3; do ${PY:-python3} accept.py $v > "$t/$v" 2>&1 & done; wait; cat "$t"/v1 "$t"/v2 "$t"/v3
