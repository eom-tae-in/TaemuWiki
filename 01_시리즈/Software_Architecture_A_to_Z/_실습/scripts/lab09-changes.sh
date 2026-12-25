# 지시서 10.2절: 임시 사본에서 일부러 규칙을 어겨 봐요. 빌드를 다섯 번 해서 1분쯤 걸려요
cd "$(dirname "$0")/../lab09" && "${PY:-python3}" check_changes.py
