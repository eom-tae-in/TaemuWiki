r2의 설정만 바꾸기
관련 장과 조건: {{41}}, {{42}}. 같은 이미지, 다른 설정
주장: ConfigMap의 이름과 완성본이 달라지고, 지도를 끈 설정은 검사가 막아요
환경: Argo CD 3.2.0, Kubernetes 1.35.0(kind), 클러스터 옆의 실습용 git 서버
시작 상태와 바꾼 것: `RELEASE_ID`와 `MAP_ENABLED`를 바꿔 완성본을 견주고, 검사 없이 올렸을 때도 봐요
재현과 정리: `bash scripts/41-render.sh`, `bash scripts/42-synced.sh`
기대와 근거: 이름 끝의 지문이 바뀌고, 올리면 Argo CD는 정상인데 지도는 503
관측값: 이름이 `…8mtmch4g2c`에서 `…6975hgbmgh`로. 올리면 `Synced / Healthy`, 준비 2/2, 지도는 `503 r2 MAP_UNAVAILABLE`
판정: **실행 통과**
실패하면 볼 곳: 완성본의 차이, 이용자의 길
한계와 남은 위험: 지도를 켜야 한다는 규칙은 이 환경의 약속이에요. 점검용 환경에는 다른 규칙을 써요
