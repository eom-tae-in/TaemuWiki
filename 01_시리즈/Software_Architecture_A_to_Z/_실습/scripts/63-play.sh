# 켜 둔 V2에 칠 명령을 차례로 대신 쳐 봐요. 손으로 해 보려면 capstone 폴더에서 python3 play.py
cd "$(dirname "$0")/../capstone" || exit 2; . ../.runtime/"${BOX:-box}".env 2> /dev/null; export PG_URL
mvn -q -B -ntp ${OFFLINE:+-o} process-classes 2>&1 | grep -v '^Picked'
${PY:-python3} play.py --try
