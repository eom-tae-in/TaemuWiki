두 overlay를 빌드해 견주기
관련 장과 조건: {{33}}, {{41}}. 같은 base에 얹은 두 완성본
주장: lab은 자원 셋에 replicas 2, scale은 자원 넷에 replicas가 없어요. 개수의 주인은 HPA예요
환경: Kubernetes 1.35.0(kind, 노드 셋), metrics-server 0.8.0
시작 상태와 바꾼 것: `overlays/lab`과 `overlays/scale`을 렌더링하고, HPA가 4개로 늘린 뒤 둘을 다시 올려요
재현과 정리: `bash scripts/33-overlay.sh`. 네임스페이스는 끝나면 지워져요
기대와 근거: scale은 4개 그대로, lab은 2개로 줄었다가 돌아와야 해요
관측값: 자원 3개와 4개. scale을 다시 올리면 4개에서 4개, lab을 다시 올리면 바로 2개가 됐다가 30초 안에 4개
판정: **실행 통과**
실패하면 볼 곳: 완성본에서 `replicas:`를 찾고 `managedFields`에서 그 필드의 주인
한계와 남은 위험: HPA의 최소를 4로 해서 흉내 냈어요. 진짜 부하는 F02에서 봐요
