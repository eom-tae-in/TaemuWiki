포트를 한 곳씩 바꾸기
관련 장과 조건: {{28}}. Service의 port, targetPort, containerPort
주장: 틀린 곳마다 명단과 포트와 응답이 다르게 보여요
환경: Kubernetes 1.35.0(kind, 노드 셋), kubectl 1.35.0
시작 상태와 바꾼 것: targetPort의 이름, targetPort의 번호, Service의 port, containerPort를 하나씩 바꾸고 되돌려요
재현과 정리: `bash scripts/28-connect.sh`
기대와 근거: 이름이 없으면 포트 칸이 비고, 번호가 틀리면 명단은 찬 채 거절돼야 해요
관측값: 이름: 2/2에 포트 없음. 번호 9090: 2/2인데 거절. port 8081: 80으로 부르면 앱에 안 닿음. containerPort 9090: 새 Pod가 준비되지 못해 옛 Pod 둘이 계속 답함
판정: **실행 통과**
실패하면 볼 곳: 명단의 `PORTS` 칸, 새 Pod의 준비 검사 이벤트
한계와 남은 위험: kube-proxy의 iptables 방식에서만 봤어요. 규칙에 없는 포트로 보낸 요청이 어디로 새는지는 네트워크마다 달라요
