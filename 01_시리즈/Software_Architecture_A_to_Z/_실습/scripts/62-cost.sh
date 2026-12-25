# 한 배포와 보상을 뗀 배포의 값을 재요. PostgreSQL이 필요해요
cd "$(dirname "$0")/../capstone" || exit 2; . ../.runtime/"${BOX:-box}".env 2> /dev/null; export PG_URL
mvn -q -B -ntp ${OFFLINE:+-o} process-classes 2>&1 | grep -v '^Picked'
${PY:-python3} cost.py
