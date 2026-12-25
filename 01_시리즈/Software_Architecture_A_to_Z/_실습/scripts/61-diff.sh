# 요구 변경 세 번을 차례로 넣은 사본을 만들고, 바뀐 파일과 줄을 세요. 그다음 새 코드에 옛 시험을 그대로 돌려요
cd "$(dirname "$0")/../capstone" || exit 2
${PY:-python3} change.py make && ${PY:-python3} change.py diff && ${PY:-python3} change.py old
