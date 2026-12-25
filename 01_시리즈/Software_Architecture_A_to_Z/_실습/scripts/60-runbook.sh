# 운영 안내서의 물음을 일부러 낸 고장에 대고 연습해요. PostgreSQL이 필요해요
cd "$(dirname "$0")/../capstone" || exit 2; . ../.runtime/"${BOX:-box}".env 2> /dev/null; export PG_URL
mvn -q -B -ntp ${OFFLINE:+-o} process-classes 2>&1 | grep -v '^Picked'
${PY:-python3} runbook.py
