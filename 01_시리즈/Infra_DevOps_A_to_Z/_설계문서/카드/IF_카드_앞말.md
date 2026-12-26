---
tags: [infra, java, spring]
---
# 인프라 & DevOps 검증 기록과 참고자료 ^vf-top

[[IF_학습_로드맵|학습 로드맵]] · [[IF_실습_안내|실습 안내]]

> [!abstract] 읽는 방법
> 실습 60개를 **실행 통과, 실행 실패, 일부 확인, 미실행** 네 가지로 적었어요. 모두 이 책을 쓰면서 새로 돌린 결과이고, 원본은 `_실습/기록/`에 있어요. "무엇까지 진짜였나"는 "환경"과 "한계" 칸에 있어요. 흉내 낸 것으로 통과한 일을 진짜로 통과했다고 읽지 마세요.

**모든 카드에 공통인 것**

| 항목 | 내용 |
|---|---|
| 날짜와 컴퓨터 | 2026-12-24부터 25일. 리눅스(x86_64) 한 대, CPU 4개, 메모리 16GB |
| 언어와 앱 | Java 21.0.13, Maven 3.9.11, Spring Boot 4.1.3, Python 3.12.3 |
| 컨테이너와 앞문 | Docker 29.10, Compose 5.8, Nginx 1.26.3, PostgreSQL 17.12 |
| 쿠버네티스 | kind로 켠 1.35.0(노드 셋), Envoy Gateway 1.6.1, metrics-server 0.8.0, Argo CD 3.2.0, External Secrets 3.0.0 |
| 검사와 관측 | Terraform 1.13.5, act, Trivy, Cosign, Prometheus와 promtool 2.53.3, Alertmanager 0.28.1, Grafana 12.3.0 |
| 데이터 | 모두 지어낸 값이에요. 진짜 비밀번호, 계정 번호, 이용자는 없어요 |
| 다시 만들기 | 카드 하나는 `cd _실습 && ./lab 번호`(예: `./lab E05`). 부 하나의 기록 전부는 `./record.sh 부번호` |
