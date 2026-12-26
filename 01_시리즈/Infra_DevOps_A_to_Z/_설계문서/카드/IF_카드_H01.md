Application을 대상 CRD로 검사하기
관련 장과 조건: {{42}}, {{40}}. 형식이 맞는 것과 허락되는 것
주장: 형식 검사를 통과해도 프로젝트, 저장소, 이름공간의 허락은 따로예요
환경: Argo CD 3.2.0, Kubernetes 1.35.0(kind), 클러스터 옆의 실습용 git 서버
시작 상태와 바꾼 것: 지시서의 `application.yaml`을 서버의 모의 적용에 넣고, 진짜로 올리고, 울타리를 친 프로젝트에서 넷을 견줘요
재현과 정리: `bash scripts/42-project.sh`. 만든 프로젝트와 앱은 끝나면 지워요
기대와 근거: 모의 적용은 통과, 진짜로는 프로젝트가 없다는 말, 허락 밖의 셋은 거절
관측값: 모의 적용은 `created (server dry run)`, 올리면 `which does not exist`. 다른 저장소, `kube-system`, ClusterRole은 모두 거절됐어요
판정: **실행 통과**
실패하면 볼 곳: Application의 `status.conditions`와 `operationState.syncResult`
한계와 남은 위험: 비공개 저장소의 로그인과 SSO는 **미실행**이에요
