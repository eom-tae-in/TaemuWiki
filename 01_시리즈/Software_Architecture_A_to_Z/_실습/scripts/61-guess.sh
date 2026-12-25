# 판 번호를 올리지 않고 칸만 더해 보내면
cd "$(dirname "$0")/../capstone" || exit 2
[ -d ../.runtime/cap/3 ] || ${PY:-python3} change.py make > /dev/null; ${PY:-python3} guess.py
