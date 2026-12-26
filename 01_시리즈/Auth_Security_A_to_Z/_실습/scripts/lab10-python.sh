#!/usr/bin/env bash
# 기준 파일 가운데 파이썬 다섯 개를 그대로 돌려요.
cd "$(dirname "$0")/../lab10" || exit 2
for f in quick identity rotation channel audit; do
  echo "# ${PY:-python3} $f.py"; "${PY:-python3}" -B "$f.py" || echo "종료 코드 $?"
done
