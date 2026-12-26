자동 맞추기와 손으로 바꾸기
관련 장과 조건: {{40}}, {{43}}. selfHeal과 prune을 따로
주장: git이 바뀔 때, 클러스터가 바뀔 때, git에서 사라질 때가 저마다 다른 설정이에요
환경: Argo CD 3.2.0, Kubernetes 1.35.0(kind), 클러스터 옆의 실습용 git 서버
시작 상태와 바꾼 것: 손으로 네 가지를 바꾸고, 설정을 두 번 바꾸고, 커밋부터 이용자까지 시각을 재요
재현과 정리: `bash scripts/43-heal.sh`, `bash scripts/43-prune.sh`, `bash scripts/40-when.sh`
기대와 근거: selfHeal이 켜졌을 때만 되돌아가고, prune이 켜졌을 때만 지워져야 해요
관측값: 손으로 바꾼 값은 20초 뒤에도 그대로, selfHeal을 켜면 0~1초에 돌아왔어요. 손으로 더한 라벨은 남아요. prune이 꺼지면 안 쓰는 ConfigMap 셋이 남고 켜면 하나. 새 커밋을 아는 데 물어보기는 179초, 웹훅은 1초
판정: **실행 통과**
실패하면 볼 곳: `status.sync.revision`, `status.reconciledAt`, `managedFields`
한계와 남은 위험: 웹훅은 GitHub의 모양을 흉내 내 직접 보냈어요. 앱이 수백 개일 때의 늦어짐은 재지 않았어요
