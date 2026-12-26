Deployment의 selector만 바꾸기
관련 장과 조건: {{28}}. 자기 Pod의 라벨과 어긋나게
주장: API 서버가 거절해요
환경: Kubernetes 1.35.0(kind, 노드 셋), kubectl 1.35.0
시작 상태와 바꾼 것: 이름만 다른 시험용 Deployment의 `matchLabels`를 `other`로 바꿔요
재현과 정리: `bash scripts/28-connect.sh`
기대와 근거: 422와 함께 selector가 틀의 라벨과 안 맞는다는 까닭이 나와야 해요
관측값: `selector does not match template labels`로 거절됐어요. 스키마 검사는 이것을 통과시켰어요
판정: **실행 통과**
실패하면 볼 곳: 거절의 글에 적힌 `spec.selector`
한계와 남은 위험: 이미 만든 Deployment의 selector를 바꾸는 것도 거절돼요. 바꾸려면 새로 만들어요
