#!/bin/sh
# 변경을 합치기 전에 도는 관문이에요. _실습 폴더에서 실행해요: sh deploy/ci.sh
# 하나라도 실패하면 거기서 멈추고 0이 아닌 종료 코드를 내요.
set -e
python3 -m unittest discover -s tests -t .   # 1. 코드: 모델 없이, 매번
python3 -m evals.ci                          # 2. 행동: 저장한 기준과 비교, 매번

# 3. 실제 모델: 느리고 결과가 흔들려서 모델·프롬프트·도구를 바꿀 때만 돌려요.
#    이 단계는 멈추지 않고 표만 내요. 통과 여부는 사람이 표를 읽고 정해요.
#    바꿔야 할 값: MODEL_URL(모델 서버 주소), MODEL_NAME(서버가 아는 모델 이름)
if [ -n "$MODEL_URL" ]; then
  python3 -m evals.run_eval --url "$MODEL_URL" --model "$MODEL_NAME"
fi
