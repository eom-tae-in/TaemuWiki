# 시험까지 고친 사본들의 시험을 모두 돌려요. 61-diff를 먼저 해요
cd "$(dirname "$0")/../capstone" || exit 2
[ -d ../.runtime/cap/3 ] || ${PY:-python3} change.py make > /dev/null; ${PY:-python3} change.py tests
