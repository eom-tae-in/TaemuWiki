Service의 selector만 바꾸기
관련 장과 조건: {{28}}. 맞는 Pod가 하나도 없게
주장: API 서버는 받아 주지만 명단이 비고 요청이 안 가요. 파일끼리 견주는 검사가 올리기 전에 잡아요
환경: Kubernetes 1.35.0(kind, 노드 셋), kubectl 1.35.0
시작 상태와 바꾼 것: Service의 selector를 `other`로 바꿔요
재현과 정리: `bash scripts/28-connect.sh`, `bash scripts/28-layers.sh`
기대와 근거: 적용은 성공, 명단 0/0, 안에서 부르면 실패
관측값: 기대와 같았어요. 스키마와 서버의 모의 적용은 통과, `models/links.py`와 진짜 요청이 잡았어요
판정: **실행 통과**
실패하면 볼 곳: `kubectl get endpointslice -l kubernetes.io/service-name=이름`
한계와 남은 위험: 같은 라벨을 가진 **다른 앱**이 있으면 명단이 차서 이 검사를 지나가요(연습문제 28)
