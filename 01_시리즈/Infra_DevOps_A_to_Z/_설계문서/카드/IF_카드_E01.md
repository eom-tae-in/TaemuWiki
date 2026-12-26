기본 overlay를 빌드해 세 자원의 연결 보기
관련 장과 조건: {{28}}, {{30}}. 로컬 도구와 버리는 클러스터
주장: ConfigMap, Service, Deployment 셋이 나오고 Pod가 가리키는 ConfigMap의 이름이 만들어진 이름과 같아요
환경: Kubernetes 1.35.0(kind, 노드 셋), kubectl 1.35.0
시작 상태와 바꾼 것: `deploy/overlays/lab`을 그대로 렌더링하고 새 네임스페이스에 올려요
재현과 정리: `bash scripts/28-connect.sh`. 네임스페이스는 끝나면 지워져요
기대와 근거: 자원 셋, 접미사가 붙은 이름이 두 곳에 똑같이, 명단에 준비된 Pod 둘, 응답 `r1 A:B17 AVAILABLE v7`
관측값: 셋 모두 서버의 모의 적용을 통과했고 이름이 2곳에서 같았어요. 명단 2/2, 응답도 기대와 같았어요
판정: **실행 통과**
실패하면 볼 곳: `kubectl kustomize`의 출력에서 `ride-options-`로 시작하는 이름
한계와 남은 위험: 스키마 검사는 GitHub에 있는 1.35.0 스키마를 받아 썼어요. 다른 버전의 클러스터에는 그 버전으로 다시 검사해요
