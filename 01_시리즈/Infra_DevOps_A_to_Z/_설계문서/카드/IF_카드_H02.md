완성본에서 틀린 selector 찾기
관련 장과 조건: {{41}}. 이름과 라벨이 서로 맞는지
주장: 파일끼리 견주는 검사가 올리기 전에 잡아요
환경: kubectl 1.35.0에 든 Kustomize 5.7.1, 파이썬 3.12와 PyYAML
시작 상태와 바꾼 것: 정상 완성본의 Service selector를 `other`로 바꿔요
재현과 정리: `python3 lab08/review.py` (`bash scripts/41-render.sh`에 들어 있어요). 임시 폴더만 써요
기대와 근거: `blocked selector`
관측값: `lab and scale pass` 다음에 `blocked selector`가 나왔어요
판정: **실행 통과**
실패하면 볼 곳: `review.py`의 `inspect`
한계와 남은 위험: 컨테이너와 포트가 하나씩이라고 보고 만든 검사예요. 늘어나면 이름으로 찾게 고쳐요
