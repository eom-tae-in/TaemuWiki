AI와 플랫폼의 자리 나누기
관련 장과 조건: {{35}}. 라벨, taint, 영역
주장: taint와 라벨을 함께 써야 두 쪽이 섞이지 않아요
환경: Kubernetes 1.35.0(kind, 노드 셋), metrics-server 0.8.0
시작 상태와 바꾼 것: toleration만, nodeSelector만, 둘 다 적은 앱을 여섯 개씩 올려요
재현과 정리: `bash scripts/35-taint.sh`, `bash scripts/35-spread.sh`
기대와 근거: 둘 다 적은 것만 AI 노드에 여섯 모두 앉아야 해요
관측값: 아무것도 안 적음 0/6, toleration만 3/3, nodeSelector만 Pending 6, 둘 다 6/0. 영역마다 고르게 적으면 2와 2
판정: **실행 통과**
실패하면 볼 곳: 노드의 taint와 라벨, Pod의 `tolerations`와 `nodeSelector`
한계와 남은 위험: 노드가 CPU를 나눠 쓰는 kind라 떼어 놓은 효과의 크기는 못 쟀어요. GPU 드라이버는 다루지 않았어요
