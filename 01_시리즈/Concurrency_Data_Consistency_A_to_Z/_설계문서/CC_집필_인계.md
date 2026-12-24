---
tags: [java, database]
---
# 동시성 & 데이터 정합성 A to Z 집필 인계

이어 쓸 때 이 문서부터 읽어요. 요구 사항 원문은 [[CC_집필_지시서]], 쓰는 방법은 [[CC_작성_규칙]]이에요.

- **상태**: 최종본을 다 썼고, 2026년 12월 24일에 사용자의 확인을 받았어요
- **커밋**: main에 있어요. 고친 것을 main에 올릴 때는 그때마다 사용자의 승인을 받아요
- **완료한 것**: 10부 40장(00~39장), 그림 229장, 연습문제와 해설 43개, 면접 43개, 용어 사전, 한눈 비교표 7종, 설계 결정 기록, 검증 기록(T1~T20), 학습 로드맵, 올인원 합본
- **고정한 버전**: Java 21.0.13, Gradle 8.14.3, jcstress 0.16, Kotlin 2.3.21, kotlinx.coroutines 1.10.2, MySQL 8.4, PostgreSQL 17, Spring Boot 4.1.3(Framework 7.0.11, Hibernate 7.4.15, HikariCP 7.0.2), Redis 8.12.2(이미지 redis:8), Lettuce 7.5.2, etcd 3.6.5, Kafka 브로커 4.1.1, kafka-clients 4.2.2, spring-kafka 4.1.3, Caffeine 3.2.4. 모두 실행해 확인했어요
- **미실행·미확인**: ARM 컴퓨터(애플 실리콘)와 Windows, 서로 다른 컴퓨터에 나눈 서버와 DB, 실물 자물쇠와 결제사, 네이티브 코드의 고정, 쿠버네티스 CronJob. 시험마다의 한계는 [[CC_검증_기록과_참고자료]]의 "확인하지 못한 것" 칸에 있어요

## 고칠 때

| 고칠 것 | 하는 일 |
|---|---|
| 글 | 부나 부록의 노트를 고친 뒤 `python3 -I _설계문서/cc_book.py all`. 합본은 손으로 고치지 않아요 |
| 코드 | `_실습`의 소스를 고치고 그 모듈의 `record.sh 이름`을 돌린 뒤 `cc_book.py all`. 본문의 코드와 결과는 도구가 채워요 |
| 그림 | `_설계문서/그림/partN.py`를 고치고 실행. 숫자는 `_실습/기록`에서 읽어요. `_설계문서/그림/cc_fig.py`는 `99_가이드/도구/wiki_figure.py`의 그림 함수를 써요. 여러 줄 코드와 결과를 짝짓는 함수(`pair`)와 Pretendard 글꼴은 `claude/writing-structure-code-results` 브랜치의 판에 있어서, 그 판이 있어야 그림을 다시 그릴 수 있어요 |

`cc_book.py all`은 본문에 코드와 결과를 채우고, 노트마다 빠진 구역, 끊긴 링크, 긴 코드, 깨진 굵은 글씨를 검사하고, 합본을 만들어요.

## 실습을 다시 돌릴 때

켜는 법과 실습 A~E의 명령은 [[CC_학습_로드맵]]에 있어요. 전부 다시 돌리면 한 시간쯤 걸려요.

| 폴더 | 명령(`_실습`에서) | 기록 |
|---|---|---|
| 한 파일 프로그램(1~3부, 27장, 29장의 모형) | `java/run.sh` | `기록/java/` |
| 메모리 모델, 코루틴 | `cd app && ./gradlew :jcstress:stress`, `app/kotlin/record.sh` | `기록/app/` |
| 두 DB의 사건표(4부) | `db/record.sh` | `기록/db/` |
| 승인 계약 T1~T12, 다섯 구현 × 두 DB | `cd app && ./gradlew :core:test` | `기록/app/계약-T1~T12.txt` |
| 5부, 6부, 8부, 9부 | `app/spring`, `app/request`, `app/events`, `app/recovery`의 `record.sh` | `기록/app/` |
| 7부 | `cluster/record.sh`(장애 조치, 과반), `app/cluster/record.sh` | `기록/app/` |
| 10부 | `app/design/record.sh`, `app/capstone/record.sh` | `기록/app/` |

- 시험 도구 `Service`, `Cable`, `Contract`는 `app/core/src/testFixtures`에 있어요.
- 같은 DB와 Kafka를 쓰는 실험을 둘 이상 함께 돌리지 않아요. 결과가 섞여요.
- `compose.yaml`의 `cluster`와 `events` 묶음을 켜야 7부부터 돌아요.
