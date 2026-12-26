# 인프라 교재 집필 계획

지시서 3절의 64장을 그대로 따라요. 여기에는 장마다 **무엇을 진짜로 돌려 볼지**를 적어요. 실습 카드(A01~J06)는 괄호에 적었어요.

| 장 | 돌려 볼 것 |
|---|---|
| 00 | release_lab.py(200→503→200, B01~B05), 반례 둘: 앞문만 틀림, 200인데 다른 지역 |
| 01 | 컨테이너 재시작, Pod 교체, 노드 교체에서 바뀌는 식별자 |
| 02 | 포트로 프로세스 찾기, /proc, 종료 코드, 파이프, 권한 |
| 03 | 진짜 systemd: 재시작 정책, 메모리 한도와 OOM, 파일 수 한도, 디스크 가득 |
| 04 | 네트워크 이름공간 둘: loopback, 바인딩, 라우팅, NAT, 거절과 무응답 |
| 05 | CoreDNS와 캐시, JVM의 DNS 캐시, 인증서 이름·기간·체인, 연결 재사용 |
| 06 | Nginx: location, proxy_pass의 슬래시, Host, X-Forwarded-For 위조, 제한 시간의 뜻 |
| 07 | 같은 요청 번호로 404·502·503·504의 만든 곳 찾기 (B06) |
| 08 | 커밋, 태그, JAR 해시, 재빌드 비교 (A01, A05) |
| 09 | JRE만 있는 곳, 로캘, 인증서, 캐시 없는 빌드, Gradle Wrapper |
| 10 | 설정 우선순위, 빠진 값, 틀린 값 (A03, A04) |
| 11 | 시험 네 층이 놓치는 것, NMT, 정상 종료 (A02, A06) |
| 12 | 레이어, 쓰기 층, 이름공간, cgroup, PID 1 |
| 13 | 빌드 캐시, 다단계, 레이어 JAR, 태그와 digest, 아키텍처 (C01, C02, C04) |
| 14 | 서비스 이름, 포트, 볼륨과 tmpfs (C03, C05) |
| 15 | 통합 프로젝트의 Compose: 준비되기 전의 DB (C06) |
| 16~19 | AWS는 계정 없이: Terraform AWS 공급자로 계획, 경로 판정 모델, NAT은 이름공간으로, 대상 그룹 시간 모델 |
| 20~23 | tf-sample(D01~D06), 저장한 계획의 낡음, MinIO로 원격 상태 잠금, import와 moved, Argo CD와 필드 다툼 |
| 24 | 구성 요소를 하나씩 멈추기, 인증·인가·admission 거절 |
| 25~27 | Pod 지우기, 주인 관계, CronJob 겹침, 고장 여섯 가지 |
| 28~31 | Service와 EndpointSlice(E01~E04), Gateway API(Envoy Gateway), 설정 반영 시간, PV, 프로브와 종료(E05, E06) |
| 32~35 | CPU 제한, OOM, HPA(F01~F06), 자리 부족, taint |
| 36~39 | 워크플로를 로컬에서 재현(G01~G06), 레지스트리와 digest, OIDC 신뢰 조건 판정, SBOM과 서명 |
| 40~43 | 진짜 Argo CD 3.2.0(H01~H05): 반영 시각, Kustomize와 Helm, Synced인데 503, selfHeal과 prune |
| 44~47 | 롤링 중 Pod 수, 카나리 비율, 스키마 이행(H06), 되돌리기 결정 |
| 48~51 | OTel·Loki·Tempo·Prometheus·Alertmanager(I01~I06) |
| 52~55 | RBAC 표, Secret과 etcd, NetworkPolicy, PITR(J01~J05) |
| 56~59 | 사고 훈련(J06), drain과 PDB, 비용 모델, 전달 지표 |
| 60~63 | 통합 프로젝트: 대여·반납·보상·모의 장치·AI, 인수 시험 10개, 시연 |

부마다 그림, 연습문제와 해설, 면접 질문, 용어, 카드를 함께 써요.
