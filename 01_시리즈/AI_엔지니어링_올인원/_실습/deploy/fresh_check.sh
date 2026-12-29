#!/bin/sh
# 깨끗한 환경에서 처음부터 되는지 확인해요. 네트워크를 끊은 컨테이너에 폴더를 복사해서 돌려요.
# 필요한 것: Docker. _실습 폴더에서 실행해요: sh deploy/fresh_check.sh 3.11
set -e
VERSION="${1:-3.11}"   # 확인할 파이썬 버전
docker run --rm --network none -v "$PWD":/src:ro "python:$VERSION-slim" sh -ec '
  cp -r /src /lab && cd /lab
  python3 --version
  python3 -m unittest discover -s tests -t . 2>&1 | tail -3
  python3 -m evals.ci
  python3 -m garam.app baseline | tail -1
  python3 -m garam.app agent | tail -1
  echo "고장 연습에서 단서를 찾은 수: $(python3 -m steps.step25_drills | grep -c "단서 있음")/11"
'
