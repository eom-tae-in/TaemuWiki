# 보상을 옮기고, 끊기고, 이어 하고, 되돌려요
cd "$(dirname "$0")/../capstone" || exit 2; . ../.runtime/"${BOX:-box}".env 2> /dev/null; export PG_URL
mvn -q -B -ntp ${OFFLINE:+-o} process-classes 2>&1 | grep -v '^Picked'
${PY:-python3} migrate.py
