---
tags: [java, spring, database]
---
# 소프트웨어 아키텍처 검증 기록과 참고자료 ^vf-top

[[SA_학습_로드맵|학습 로드맵]] · 카드마다의 자세한 기록: [[SA_실습_과제와_기록|실습 과제와 기록]]

**이 책의 숫자는 모두 로컬에서 새로 돌려 얻었어요. 진짜 서비스에서 확인한 것은 하나도 없어요. 어디까지가 진짜였는지를 여기에 모았어요.**

![[sa-a7_증거의_네_계단.svg]]

- **통과**는 "적어 둔 기대와 본 것이 맞았다"는 뜻이에요. 운영해도 된다는 뜻이 아니에요.
- H2에서 되는 것이 PostgreSQL에서도 된다고 적지 않았어요. 잠금과 권한은 따로 돌렸어요.
- **확인하지 못한 것**에는 어떻게 확인하면 되는지를 함께 적었어요.

## 모든 기록에 공통인 것 ^vf-env

| 항목 | 내용 |
|---|---|
| 날짜와 컴퓨터 | 2026-12-25. 리눅스(x86_64) 한 대, CPU 4개, 메모리 15GB |
| 자바와 빌드 | OpenJDK 21.0.13.1, Maven 3.9.11, Gradle 8.14.3 |
| 스프링 | Spring Boot 4.1.3, Spring Framework 7.0.11, Spring Modulith 2.1.3, Hibernate 7.4.15, Jackson 3.1.8 |
| 검사와 DB | ArchUnit 1.4.2, H2 2.4.240, PostgreSQL 17.12, pgJDBC 42.7.14, HikariCP 7.0.2 |
| 그 밖 | Python 3.12.3, Docker 29.10.2, gRPC Java 1.86.0 |
| 쓰고 돌린 주체 | 이 책을 쓴 AI가 본문을 쓰고 실험도 돌렸어요. **사람이 따로 다시 돌린 결과는 아직 없어요** |
| 데이터 | 모두 지어냈어요. `127.0.0.1` 밖의 서비스에 연결하지 않았어요 |

## 60개를 한눈에 ^vf-all

| 묶음 | 통과 | 일부 확인 | 실패 | 미실행 |
|---|---:|---:|---:|---:|
| A 정책을 바꾸기 전에 | 6 | 0 | 0 | 0 |
| B 업무의 말과 경계 | 6 | 0 | 0 | 0 |
| C 모듈과 계약 | 6 | 0 | 0 | 0 |
| D 한 번에 저장하는 범위 | 6 | 0 | 0 | 0 |
| E 한 번만 지급하기 | 6 | 0 | 0 | 0 |
| F 흐름 전체와 DB의 차이 | 6 | 0 | 0 | 0 |
| G 구조 검사를 어겨 보기 | 6 | 0 | 0 | 0 |
| H 표와 지역의 권한 | 6 | 0 | 0 | 0 |
| I 화면용 표 만들기 | 6 | 0 | 0 | 0 |
| J 보상을 떼고 되돌리기 | 6 | 0 | 0 | 0 |
| **합** | **60** | **0** | **0** | **0** |

과제가 돌아간 곳은 H2 29개, PostgreSQL 15개, 자바·파이썬만 13개, 글 + 점검 3개예요.

> [!note] 통과라고 적은 두 가지 특별한 과제
> 일부러 어기는 과제(G02, G03, G06 등)는 **예상한 검사가 예상한 까닭으로 실패해야** 통과예요. [[SA_실습_과제와_기록#^j03|J03]]은 "틀린 짝을 찾아내는" 과제라서, 두 짝의 뜻이 틀린 것을 찾아낸 것이 통과예요. 그 짝이 써도 된다는 뜻이 아니에요.

### 과제마다의 상태와 증거 ^vf-table

"어디까지"는 그 과제가 밟은 가장 높은 계단이에요. 번호를 누르면 예상, 관찰, 남은 한계가 있는 카드로 가요. 증거는 `_실습/기록/` 아래의 파일 이름이에요.

**A 정책을 바꾸기 전에**

| 번호 | 과제 | 상태 | 어디까지 | 증거 |
|---|---|---|---|---|
| [[SA_실습_과제와_기록#^a01\|A01]] | 반납 직후와 처리 뒤의 잔액을 따로 예측하기 | 통과 | H2 | `java/TwoBalances`, `java/FiveBalances` |
| [[SA_실습_과제와_기록#^a02\|A02]] | 첫 자바 파일을 돌리고 두 시각을 바꿔 보기 | 통과 | 자바·파이썬만 | `scripts/lab09-first` |
| [[SA_실습_과제와_기록#^a03\|A03]] | 경계의 1밀리초 전, 정각, 1밀리초 뒤 | 통과 | 자바·파이썬만 | `scripts/00-zones`, `java/Midnight` |
| [[SA_실습_과제와_기록#^a04\|A04]] | 단가 변경과 지정 대여소 한정을 견주기 | 통과 | 자바·파이썬만 | `java/StationOnly` |
| [[SA_실습_과제와_기록#^a05\|A05]] | 같은 정책을 흩어진 판과 모은 판에 넣기 | 통과 | 자바·파이썬만 | `scripts/01-spread` |
| [[SA_실습_과제와_기록#^a06\|A06]] | 즉시 지급과 지연 허용을 번갈아 요구하기 | 통과 | H2 | `java/ThreeVersions`, `java/WhoFixedIt` |

**B 업무의 말과 경계**

| 번호 | 과제 | 상태 | 어디까지 | 증거 |
|---|---|---|---|---|
| [[SA_실습_과제와_기록#^b01\|B01]] | "완료"를 구체적인 업무 사실 다섯으로 바꾸기 | 통과 | 글 + 점검 | `java/Available` |
| [[SA_실습_과제와_기록#^b02\|B02]] | 한 대여의 사건과 명령을 시간 순으로 펼치기 | 통과 | 글 + 점검 | `models/09_board` |
| [[SA_실습_과제와_기록#^b03\|B03]] | 컨텍스트 맵에 지자체 코드 변환 더하기 | 통과 | 자바·파이썬만 | `java/CityCodes` |
| [[SA_실습_과제와_기록#^b04\|B04]] | 애그리거트를 합친 안과 나눈 안 견주기 | 통과 | PostgreSQL | `java/OneBig`, `java/TooSmall` |
| [[SA_실습_과제와_기록#^b05\|B05]] | A와 B의 같은 B17을 조회하고 승인하는 길 나누기 | 통과 | H2 | `java/SameNumber` |
| [[SA_실습_과제와_기록#^b06\|B06]] | 지도, 대여, 보상 사이의 쓰기 권한 살펴보기 | 통과 | 글 + 점검 | `java/OneBike` |

**C 모듈과 계약**

| 번호 | 과제 | 상태 | 어디까지 | 증거 |
|---|---|---|---|---|
| [[SA_실습_과제와_기록#^c01\|C01]] | 세 모듈의 공개 타입과 내부 타입 그리기 | 통과 | H2 | `java/Rings`, `java/CallOrder` |
| [[SA_실습_과제와_기록#^c02\|C02]] | 반납 이벤트에 포인트를 넣는 안 따져 보기 | 통과 | 자바·파이썬만 | `java/Untie` |
| [[SA_실습_과제와_기록#^c03\|C03]] | 번호와 시각의 표현을 정하고 경계값 넣어 보기 | 통과 | 자바·파이썬만 | `java/Edges` |
| [[SA_실습_과제와_기록#^c04\|C04]] | 자바 계약을 HTTP와 이벤트로 옮기기 | 통과 | H2 | `java/ReturnApi`, `scripts/28-contracts` |
| [[SA_실습_과제와_기록#^c05\|C05]] | JPA 타입이 새는 계약 고치기 | 통과 | H2 | `java/RenameField`, `java/Exposed` |
| [[SA_실습_과제와_기록#^c06\|C06]] | 빌드 모듈로 나눈 프로젝트와 견주기 | 통과 | 자바·파이썬만 | `scripts/21-maven`, `scripts/21-gradle` |

**D 한 번에 저장하는 범위**

| 번호 | 과제 | 상태 | 어디까지 | 증거 |
|---|---|---|---|---|
| [[SA_실습_과제와_기록#^d01\|D01]] | 도메인만 불러 최초, 재요청, 충돌 확인하기 | 통과 | 자바·파이썬만 | `java/Transitions` |
| [[SA_실습_과제와_기록#^d02\|D02]] | 메모리 구현과 JDBC 구현에 같은 약속 시험 돌리기 | 통과 | H2 | `java/SamePromise` |
| [[SA_실습_과제와_기록#^d03\|D03]] | 발송 기록을 쓰기 직전에 부딪히게 하기 | 통과 | H2 | `java/BeforeOutbox` |
| [[SA_실습_과제와_기록#^d04\|D04]] | 두 스레드가 동시에 닫고 이긴 결과 확인하기 | 통과 | H2 | `java/TwoThreads` |
| [[SA_실습_과제와_기록#^d05\|D05]] | 직접 연 트랜잭션과 표시로 연 트랜잭션 견주기 | 통과 | H2 | `java/SelfCall`, `java/Rollback` |
| [[SA_실습_과제와_기록#^d06\|D06]] | 커밋을 둘로 나눠 잃어버려 보고 다시 합치기 | 통과 | PostgreSQL | `java/SplitCommit` |

**E 한 번만 지급하기**

| 번호 | 과제 | 상태 | 어디까지 | 증거 |
|---|---|---|---|---|
| [[SA_실습_과제와_기록#^e01\|E01]] | 늦게 온 첫 이벤트를 그때의 규칙으로 주기 | 통과 | H2 | `java/LateArrival` |
| [[SA_실습_과제와_기록#^e02\|E02]] | 같은 이벤트를 한 번 더 받기 | 통과 | H2 | `java/FiveArrivals` |
| [[SA_실습_과제와_기록#^e03\|E03]] | 번호만 새로 온 같은 반납 받기 | 통과 | H2 | `java/FiveArrivals`, `java/WhichKey` |
| [[SA_실습_과제와_기록#^e04\|E04]] | 받을 사람이 다른 것을 조용히 넘기지 않기 | 통과 | H2 | `java/FiveArrivals`, `java/WhatNext` |
| [[SA_실습_과제와_기록#^e05\|E05]] | 진 소비자의 다음 일 확인하기 | 통과 | PostgreSQL | `java/AfterConflict` |
| [[SA_실습_과제와_기록#^e06\|E06]] | 보상 장애와 확인 유실 갈라 보기 | 통과 | H2 | `java/TwoFailures` |

**F 흐름 전체와 DB의 차이**

| 번호 | 과제 | 상태 | 어디까지 | 증거 |
|---|---|---|---|---|
| [[SA_실습_과제와_기록#^f01\|F01]] | 때마다 다섯 곳을 세기 | 통과 | H2 | `java/Moments` |
| [[SA_실습_과제와_기록#^f02\|F02]] | A를 처리하는 동안 B는 그대로인가요 | 통과 | H2 | `java/Moments` |
| [[SA_실습_과제와_기록#^f03\|F03]] | 반납 저장의 실패와 보상의 실패 | 통과 | H2 | `java/Moments` |
| [[SA_실습_과제와_기록#^f04\|F04]] | 미확인 두 건을 나란히 놓고 갈라 보기 | 통과 | H2 | `java/TwoFailures` |
| [[SA_실습_과제와_기록#^f05\|F05]] | 앱 코드가 남의 표를 읽나요 | 통과 | 자바·파이썬만 | `java/TableOwners` |
| [[SA_실습_과제와_기록#^f06\|F06]] | 같은 규격을 H2와 PostgreSQL에서 | 통과 | PostgreSQL | `java/TwoEngines` |

**G 구조 검사를 어겨 보기**

| 번호 | 과제 | 상태 | 어디까지 | 증거 |
|---|---|---|---|---|
| [[SA_실습_과제와_기록#^g01\|G01]] | 정상 구조 검증하기 | 통과 | H2 | `scripts/lab09-verify`, `java/Doors` |
| [[SA_실습_과제와_기록#^g02\|G02]] | 보상이 대여의 속 타입을 쓰게 만들기 | 통과 | H2 | `java/Modules`, `scripts/lab09-changes` |
| [[SA_실습_과제와_기록#^g03\|G03]] | 규칙 코드에 JDBC를 넣어 보기 | 통과 | H2 | `scripts/lab09-changes` |
| [[SA_실습_과제와_기록#^g04\|G04]] | 산식만 바꾸면 어떤 시험이 뭐라고 하나요 | 통과 | H2 | `scripts/48-price` |
| [[SA_실습_과제와_기록#^g05\|G05]] | 승인된 단가 변경은 얼마나 퍼지나요 | 통과 | H2 | `scripts/48-price` |
| [[SA_실습_과제와_기록#^g06\|G06]] | 보상이 공개된 반납 명령을 부르면 걸리나요 | 통과 | 자바·파이썬만 | `java/BlindSpots` |

**H 표와 지역의 권한**

| 번호 | 과제 | 상태 | 어디까지 | 증거 |
|---|---|---|---|---|
| [[SA_실습_과제와_기록#^h01\|H01]] | 계정마다 자기 표만 쓰게 하기 | 통과 | PostgreSQL | `java/WhoMayWrite` |
| [[SA_실습_과제와_기록#^h02\|H02]] | 두 계정으로 서로의 표 읽기 | 통과 | PostgreSQL | `scripts/lab09-roles` |
| [[SA_실습_과제와_기록#^h03\|H03]] | 대여 계정으로 지급 넣어 보기 | 통과 | PostgreSQL | `scripts/lab09-roles` |
| [[SA_실습_과제와_기록#^h04\|H04]] | R1만 찾기와 지역까지 찾기 | 통과 | PostgreSQL | `scripts/lab09-roles` |
| [[SA_실습_과제와_기록#^h05\|H05]] | PostgreSQL 두 개로 기준 시험 모두 돌리기 | 통과 | PostgreSQL | `scripts/lab09-suite` |
| [[SA_실습_과제와_기록#^h06\|H06]] | 행 정책의 구멍 찾기 | 통과 | PostgreSQL | `java/RowPolicy` |

**I 화면용 표 만들기**

| 번호 | 과제 | 상태 | 어디까지 | 증거 |
|---|---|---|---|---|
| [[SA_실습_과제와_기록#^i01\|I01]] | 옛것을 버렸다가 200점 잃기 | 통과 | H2 | `scripts/lab09-projection`, `java/NewestOnly` |
| [[SA_실습_과제와_기록#^i02\|I02]] | 전체 잔액이 담긴 이벤트로 바꾸기 | 통과 | H2 | `scripts/lab09-projection`, `java/NewestOnly` |
| [[SA_실습_과제와_기록#^i03\|I03]] | 빠진 1번을 기다리며 솔직하게 보여 주기 | 통과 | H2 | `java/HeldBack` |
| [[SA_실습_과제와_기록#^i04\|I04]] | 열두 가지 차례를 모두 돌리기 | 통과 | 자바·파이썬만 | `scripts/lab09-projection`, `java/OrderMatters` |
| [[SA_실습_과제와_기록#^i05\|I05]] | 같은 번호에 다른 금액이 온 것 멈추기 | 통과 | H2 | `scripts/lab09-projection`, `java/HeldBack`, `java/WalletStream` |
| [[SA_실습_과제와_기록#^i06\|I06]] | 옆에 다시 만들고 바깥일 0건 확인하기 | 통과 | PostgreSQL | `java/Rebuild`, `java/SwitchOver` |

**J 보상을 떼고 되돌리기**

| 번호 | 과제 | 상태 | 어디까지 | 증거 |
|---|---|---|---|---|
| [[SA_실습_과제와_기록#^j01\|J01]] | 보상을 다른 프로세스로 옮겨 견주기 | 통과 | PostgreSQL | `java/TwoProcesses` |
| [[SA_실습_과제와_기록#^j02\|J02]] | 보상이 저장한 직후 답을 잃어버리기 | 통과 | PostgreSQL | `java/LostAnswer` |
| [[SA_실습_과제와_기록#^j03\|J03]] | 옛 계약과 새 계약의 네 짝 돌리기 | 통과 | 자바·파이썬만 | `java/FourPairs`, `java/KindsOfChange`, `java/OneStep` |
| [[SA_실습_과제와_기록#^j04\|J04]] | 보상만 멈추고 반납을 계속하기 | 통과 | PostgreSQL | `java/RewardDown`, `java/FourCorners` |
| [[SA_실습_과제와_기록#^j05\|J05]] | 그림자 검증에서 틀린 계산 하나 넣기 | 통과 | H2 | `java/Shadow` |
| [[SA_실습_과제와_기록#^j06\|J06]] | 지급 권한을 넘겼다가 되돌리기 | 통과 | PostgreSQL | `java/Handover` |

## 통합 프로젝트 ^vf-capstone

과제 60개와 따로 센 것이에요. 증거는 `_실습/기록/scripts/`에 있어요.

| 확인한 것 | 결과 | 증거 |
|---|---|---|
| 세 판의 JUnit 시험 | 모두 통과 | `60-tests` |
| 인수 시험. 진짜 프로세스와 PostgreSQL | V2, V3는 해당하는 것 모두 통과. **V1은 둘 실패**(지급 장애, 죽였다 켜기). 일부러 둔 한계예요 | `60-accept` |
| 요구 변경 세 번을 넣은 판 | 해당하는 상황 모두 통과 | `61-tests`, `61-accept` |
| 옛 판과 새 판을 섞은 네 짝 | 틀린 지급 0건. 모르는 판은 거절 | `61-guess` |
| 지급하는 쪽을 옮기고, 끊기고, 되돌리기 | 빠짐과 두 번 지급 0건 | `62-migrate` |
| 두 판의 비용 | 숫자로 기록 | `62-cost` |
| 운영 안내서의 고장 | 사라진 보낼 일을 찾아 다시 만들고 원장 한 줄 | `60-runbook` |

## 기준 파일 27개 ^vf-lab09

지시서에도 미리 확인한 결과가 적혀 있었어요. 그 표를 옮겨 적지 않고 **새로 돌려** 같은지 봤어요.

| 범위 | 새로 돌린 결과 | 증거 |
|---|---|---|
| 첫 자바 실험 | 처리 시각 300점, 반납 시각 200점, 정각 300점, 다른 안 350점 | `lab09-first` |
| 전체 빌드(H2) | 15건 통과. 업무 11, 구조 4 | `lab09-verify` |
| 일부러 어기기 다섯 단계 | 지정한 시험만 실패하고, 되돌리면 통과 | `lab09-changes` |
| 두 계정의 권한(PostgreSQL) | 남의 표 접근 세 번이 42501로 거절 | `lab09-roles` |
| DB만 PostgreSQL로 바꾼 사본 | **같은 15건** 통과. 새 시험 30건이 아니에요 | `lab09-suite` |
| 조회 화면 다시 만들기 | 차례 12가지, 누락, 충돌을 확인 | `lab09-projection` |

파일은 [[SA_기준_코드|기준 코드]]에서 볼 수 있어요. 한 글자도 고치지 않았어요.

## 처음부터 다시 돌려 봤어요 ^vf-again

원고를 다 쓴 뒤에 실습 폴더만 새 폴더로 복사해서 처음부터 다시 돌렸어요. 본문에 실은 기록과 하나씩 견줬어요.

| 견준 결과 | 기록 수 |
|---|---:|
| 글자까지 같음 | 178 |
| 걸린 시간, 메모리, 겹친 횟수 같은 숫자만 다름 | 14 |
| 뜻이 달라짐 | 0 |
| **합** | **192** |

같은 컴퓨터에서 **18분** 걸렸어요. 숫자가 다른 열네 개도 "한 명만 성공", "지급 한 번", "반납 실패 0건"처럼 **규칙을 지키는지 센 숫자는 그대로**였어요.

| 숫자가 달라진 것 | 처음 | 다시 |
|---|---|---|
| [[SA-16부_돌멩이_서비스_종합_프로젝트와_기술_면접#^sa-62\|62장]]의 지급 1,000건 전하기(한 배포 / 나눈 뒤) | 3.2초 / 10.8초 | 3.4초 / 12.8초 |
| [[SA-16부_돌멩이_서비스_종합_프로젝트와_기술_면접#^sa-62\|62장]]의 메모리(한 배포 / 나눈 뒤) | 171MB / 385MB | 158MB / 369MB |
| [[SA-14부_레거시_개선과_단계적_이관#^sa-55\|55장]]의 반납에서 지급까지(따로 / 합침) | 8.1ms / 2.3ms | 9.1ms / 2.7ms |
| [[SA-11부_마이크로서비스로_분리할_조건#^sa-40\|40장]]의 가장 많이 밀린 일 | 78건 | 77건 |
| [[SA-9부_이벤트_기반_아키텍처와_전달_보장#^sa-34\|34장]]의 잠그지 않은 전달기 넷이 보낸 횟수 | 159번 | 151번 |
| [[SA-4부_전술적_DDD와_일관성_경계#^sa-13\|13장]]의 큰 묶음이 다시 저장한 횟수 | 321번 | 335번 |

크기는 흔들려도 **어느 쪽이 큰지**는 바뀌지 않았어요. 본문의 결론은 모두 어느 쪽이 큰지에 기대요.

처음에 못 돈 것이 하나 있었어요. H05의 PostgreSQL 시험은 이 컨테이너의 `root` 대신 다른 계정으로 돌아요. 그 계정에 빌드 라이브러리가 없어 멈췄어요. 라이브러리가 있는 계정을 `LAB_USER`로 알려 주니 15건이 통과했어요.

실습 카드 60개도 `./lab A01`부터 `./lab J06`까지 한 줄 명령으로 하나씩 다시 돌렸어요. 켜고, 돌리고, 지우는 것까지 합쳐 **11분**이에요.

| 카드의 결과를 기록과 견주면 | 카드 수 |
|---|---:|
| 글자까지 같음 | 57 |
| 시간과 건수 같은 숫자만 다름 (B04, H05, J04) | 3 |
| 끝까지 못 돎 | 0 |

**이 결과가 말하지 않는 것**: 같은 컴퓨터, 같은 버전에서 다시 했을 뿐이에요. Mac, 윈도우, ARM 컴퓨터에서는 돌려 보지 않았어요.

## 확인하지 못한 것과 확인하는 방법 ^vf-open

| 확인하지 못한 것 | 이 책에서 한 만큼 | 이렇게 확인하세요 |
|---|---|---|
| 진짜 자물쇠의 시각과 늦은 답 | 모의 장치만 | 제조사 문서를 받고, 실물 한 대로 전원과 통신을 끊어 가며 [[SA-12부_여러_서비스에_걸친_업무와_장애_처리#^sa-45\|45장]]의 표를 채워요 |
| 메시지 브로커(Kafka, RabbitMQ)의 전달과 순서 | DB의 "보낼 일" 표와 HTTP | 시험 환경에서 E02, E03, J02를 브로커 위에서 다시 |
| 여러 컴퓨터와 진짜 네트워크 | 한 컴퓨터 안의 두 프로세스 | 다른 컴퓨터 두 대에서 `62-cost`를 다시. 걸리는 시간이 늘어요 |
| 앱을 두 개 이상 띄운 통합 프로젝트 | 전달기 여럿은 [[SA-9부_이벤트_기반_아키텍처와_전달_보장#^sa-34\|34장]]에서 작은 코드로만 | `v2`를 두 개 켜고 인수 시험 7번과 13번을 다시 |
| 오래 이어지는 큰 부하 | 길어야 몇 분, 1,000건 안팎 | 평소의 1.5배를 하루. 보낼 일 표의 크기와 나이를 봐요 |
| 백업에서 되살리기 | 두 DB의 짝이 어긋나는 것까지([[SA-7부_영속성과_트랜잭션의_경계#^sa-24\|24장]]) | 진짜 크기의 백업을 새 서버에 풀고 운영 안내서의 대사를 돌려요 |
| 진짜 로그인과 권한 위임 | `lab-A-U1` 같은 가짜 토큰 | 쓰는 인증 서버로 바꾸고 인수 시험 9번을 다시 |
| 경보가 사람을 깨우는지 | 나이를 계산하는 것까지 | 전달을 꺼 두고 6분 안에 울리는지 |
| 팀 구조와 배포 속도의 관계 | 지어낸 기록으로 세는 방법만 | 여러분 저장소의 석 달 기록에 [[SA-15부_의사결정과_팀을_위한_문서#^sa-58\|58장]]의 세는 법을 |
| 개인정보의 보관 기간, 알릴 의무 | 다루지 않았어요 | 개인정보 담당자와 법무 |
| 윈도우와 Mac, ARM | 리눅스(x86_64)만 | [[SA_실습_안내\|실습 안내]]의 순서대로 |

## 다시 검증한다면 이 순서로 ^vf-next

1. **규칙부터.** `./lab G01`, `./lab G02`. 정상은 통과하고, 어기면 빨개져야 해요.
2. **시각과 한 번.** `./lab A03`, `./lab E02`, `./lab E03`. 점수가 그대로여야 해요.
3. **진짜 DB.** `./lab F06`, `./lab H02`, `./lab H06`. 거절 번호와 보이는 줄 수를 봐요.
4. **통합 프로젝트.** `./box up pg && ./run scripts/60-accept`. V1의 두 실패까지 같아야 해요.
5. **옮기기.** `./run scripts/62-migrate`. 이용자의 포인트가 줄거나 두 번 늘지 않아야 해요.

버전을 올렸다면 관계있는 부만 다시 해도 돼요. `./record.sh 부번호`예요.

| 올린 것 | 다시 돌릴 부 |
|---|---|
| Spring Boot, Spring Framework | 0(기준 코드), 6, 7, 8, 16 |
| Spring Modulith, ArchUnit | 0, 6, 13 |
| Hibernate, Jackson | 7, 8 |
| PostgreSQL, pgJDBC | 0, 4, 7, 9, 11, 13, 14, 16 |
| Java | 모두 |

## 장마다 읽은 원문 ^vf-sources

줄마다 네 가지를 구분했어요. 링크는 **원문에서 확인한 것**이고, "실행한 것"에는 **로컬 실험**, **교육용 가정**, **팀이 정할 것**을 나눠 적었어요. 모두 2026-12-25에 열어 봤어요. 주소에 판 번호가 있으면 그 판이고, 없으면 나중에 내용이 바뀔 수 있어요.

모두 161곳이에요. 그 밖의 논문과 글 54, Martin Fowler의 글 32, Azure 설계 안내 17, Spring 공식 문서 14, PostgreSQL 공식 문서 11, microservices.io 7, 자바 명세와 API 6, IETF의 RFC 5, C4 모델 4, arc42 3, 빌드 도구 문서 3, Google SRE 책 2, ArchUnit 문서 1, Kafka 공식 문서 1, AWS 문서 1.

> [!note]- 1부. 처음 만나는 아키텍처와 변경 비용
>
> **[[SA-1부_처음_만나는_아키텍처와_변경_비용#^sa-00|00장]]**
>
> - [Java 21 API: Instant](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/time/Instant.html): `Instant`는 시간 축 위의 한 순간을 나타내고 `isBefore`는 그 위치로 견줘요
> - [D. L. Parnas, On the Criteria To Be Used in Decomposing Systems into Modules (1972)](https://www.cse.sc.edu/~mgv/csce590f20/ParnasCriteria.pdf): 바뀔 것 같은 결정의 목록에서 시작해, 모듈마다 그런 결정 하나를 다른 모듈에게 숨기라고 제안해요
> - 실행한 것: `lab09/quick/FirstChange.java`, `ch00.FiveBalances`, `ch00.Midnight`. **증거의 수준**: 금액과 날짜는 로컬 실험, 정책과 금액은 교육용 가정, 어느 시각을 기준으로 할지는 팀이 정할 것. 확인한 날 2026-12-25
>
> **[[SA-1부_처음_만나는_아키텍처와_변경_비용#^sa-01|01장]]**
>
> - [Java 21 언어 명세 6.6: 접근 제어](https://docs.oracle.com/javase/specs/jls/se21/html/jls-6.html#jls-6.6): `public`을 붙이지 않은 클래스는 같은 꾸러미에서만 쓸 수 있어요
> - [D. L. Parnas (1972)](https://www.cse.sc.edu/~mgv/csce590f20/ParnasCriteria.pdf): 처리 순서가 아니라 "숨길 결정"으로 나누라는 제안과, 두 방법으로 나눈 같은 프로그램의 비교
> - [arc42 품질 예제: 모놀리스의 변경 범위](https://quality.arc42.org/requirements/monolith-loose-coupling-change-blast-radius): "변경 하나가 주인 모듈 밖의 모듈을 둘 이하로 건드린다"처럼 번지는 범위를 숫자로 적은 예
> - 실행한 것: `scripts/01-count`, `scripts/01-spread`. **증거의 수준**: 파일 수와 출력은 로컬 실험, 지역 B의 250점은 교육용 가정. 확인한 날 2026-12-25
>
> **[[SA-1부_처음_만나는_아키텍처와_변경_비용#^sa-02|02장]]**
>
> - [IEEE Computer Society: Larry L. Constantine](https://history.computer.org/pioneers/constantine.html): 결합도와 응집도는 1960년대 중반에 Constantine이 만들고 1968년에 처음 발표한 개념이에요
> - [ArchUnit User Guide, Software Architecture Metrics](https://www.archunit.org/userguide/html/000_Index.html): 나가는 의존(Ce), 들어오는 의존(Ca), 불안정도 I = Ce ÷ (Ca + Ce)의 정의
> - 실행한 것: `models/02_cochange`, `ch02.Arrows`, `ch02.SharedTable`. **증거의 수준**: 의존 수와 오류는 로컬 실험, 변경 열두 건은 교육용으로 지어낸 기록, 네 가지로 나눈 것은 이 책의 정리. 확인한 날 2026-12-25
>
> **[[SA-1부_처음_만나는_아키텍처와_변경_비용#^sa-03|03장]]**
>
> - [arc42: 품질 요구를 적는 법](https://quality.arc42.org/articles/specify-quality-requirements): SEI의 여섯 요소와, 재지 않으면 충족했는지 알 수 없다는 설명
> - [SEI: ATAM, Method for Architecture Evaluation](https://www.sei.cmu.edu/library/atam-method-for-architecture-evaluation/) (CMU/SEI-2000-TR-004, 2000): 구조의 결정이 성능, 가용성, 보안, 고치기 쉬움에 함께 영향을 주므로 정식으로 분석하자는 보고서
> - [arc42 품질 예제 모음](https://quality.arc42.org/requirements/): 상황, 방아쇠, 받아들일 기준으로 적은 예제
> - 실행한 것: `ch03.ThreeVersions`, `ch03.WhoFixedIt`, `ch03.StationOnly`. **증거의 수준**: 건수는 로컬 실험(H2), 10분과 5분 같은 목표 시간은 교육용 가정, 어느 약속을 고를지는 팀이 정할 것. 확인한 날 2026-12-25

> [!note]- 2부. 책임과 의존성을 코드에서 읽는 법
>
> **[[SA-2부_책임과_의존성을_코드에서_읽는_법#^sa-04|04장]]**
>
> - [Robert C. Martin, The Single Responsibility Principle (2014)](https://blog.cleancoder.com/uncle-bob/2014/05/08/SingleReponsibilityPrinciple.html): "이 원칙은 사람에 관한 것이다", 같은 까닭으로 바뀌는 것은 모으고 다른 까닭으로 바뀌는 것은 떼라는 설명
> - 실행한 것: `ch04.Requests`, `ch04.Splinters`, `scripts/04-conflict`(git으로 진짜 합치기). **증거의 수준**: 시험 수와 충돌은 로컬 실험, 부탁한 사람과 부탁의 내용은 교육용 가정, 누가 문구를 정하는지는 팀이 정할 것. 확인한 날 2026-12-25
>
> **[[SA-2부_책임과_의존성을_코드에서_읽는_법#^sa-05|05장]]**
>
> - [B. Liskov, J. Wing, A Behavioral Notion of Subtyping (1994)](https://www.cs.columbia.edu/~wing/publications/LiskovWing94.pdf): 하위 타입의 앞 조건, 뒤 조건, 예외 규칙
> - [Robert C. Martin, The Single Responsibility Principle (2014)](https://blog.cleancoder.com/uncle-bob/2014/05/08/SingleReponsibilityPrinciple.html): S의 뜻
> - 실행한 것: `ch05.Substitute`(H2, 스레드 20개), `ch05.Periods`, `ch05.Extras`. **증거의 수준**: 시험 결과와 파일 수는 로컬 실험, v3는 교육용 가정, "두 번 바뀌면 연다"는 이 책의 권장이고 팀이 정할 것. 확인한 날 2026-12-25
>
> **[[SA-2부_책임과_의존성을_코드에서_읽는_법#^sa-06|06장]]**
>
> - [DIP in the Wild (martinfowler.com)](https://www.martinfowler.com/articles/dipInTheWild.html): 주입은 연결, 제어의 역전은 방향, 의존 역전은 모양이라는 구별
> - [Martin Fowler, Inversion of Control Containers and the Dependency Injection pattern](https://www.martinfowler.com/articles/injection.html): 의존성 주입이라는 이름을 붙인 글
> - [ArchUnit User Guide](https://www.archunit.org/userguide/html/000_Index.html): 컴파일된 클래스에서 의존을 읽는 도구
> - 실행한 것: `ch06.Directions`, `scripts/06-compile`(진짜 `javac`). **증거의 수준**: 컴파일과 호출 순서는 로컬 실험, "DB를 바꾸는 일은 드물다"는 이 책의 판단이고 팀마다 달라요. 확인한 날 2026-12-25
>
> **[[SA-2부_책임과_의존성을_코드에서_읽는_법#^sa-07|07장]]**
>
> - [Eric Evans, DDD Reference (2015)](https://domainlanguage.com/wp-content/uploads/2016/05/DDD_Reference_2015-03.pdf): 공유 커널의 정의(명시적인 경계, 작게 유지)
> - [Sandi Metz, The Wrong Abstraction (2016)](https://sandimetz.com/blog/2016/1/20/the-wrong-abstraction): 중복이 잘못된 추상보다 훨씬 싸고, 잘못 합쳤다면 되돌아가는 것이 가장 빠르다는 글
> - [Java 언어 명세 13.4.9](https://docs.oracle.com/javase/specs/jls/se18/html/jls-13.html): `static` 상수의 값을 바꿔도 다시 컴파일하지 않은 프로그램은 새 값을 보지 못해요. 링크는 18판이고 실험은 자바 21에서 했어요
> - 실행한 것: `ch07.CommonId`, `scripts/07-ripple`(진짜 `jar`와 `jdeps`). **증거의 수준**: 두 번 지급과 옛 상수는 로컬 실험, 구역 번호는 교육용 가정, 무엇을 공유할지는 팀이 정할 것. 확인한 날 2026-12-25

> [!note]- 3부. 전략적 DDD와 도메인 탐색
>
> **[[SA-3부_전략적_DDD와_도메인_탐색#^sa-08|08장]]**
>
> - [Martin Fowler, Ubiquitous Language](https://martinfowler.com/bliki/UbiquitousLanguage.html): 개발자와 사용자가 함께 쓰는 엄밀한 말이라는 정의와 에반스의 원문 인용
> - [Eric Evans, DDD Reference (2015)](https://www.domainlanguage.com/ddd/reference/): 유비쿼터스 언어와 바운디드 컨텍스트의 정의
> - 실행한 것: `ch08.Available`, `ch08.SameNumber`(H2). **증거의 수준**: 승인 결과와 바뀐 줄 수는 로컬 실험, 담당자의 말과 상태의 종류는 교육용 가정, 모를 때 막을지는 업무가 정할 것. 확인한 날 2026-12-25
>
> **[[SA-3부_전략적_DDD와_도메인_탐색#^sa-09|09장]]**
>
> - [EventStorming](https://www.eventstorming.com/): 복잡한 업무 영역을 함께 탐색하는 유연한 워크숍이라는 소개, 책의 저자 알베르토 브란돌리니
> - [DDD Crew, EventStorming Glossary & Cheat Sheet](https://github.com/ddd-crew/eventstorming-glossary-cheat-sheet): 쪽지 색과 뜻, 혼자 적기와 시간 순서 맞추기, 정책은 "X가 일어나면 언제나 Y"
> - 실행한 것: `models/09_board.py`. **증거의 수준**: 쪽지의 뜻은 원문에서 확인, 회의와 대사와 시간 배분은 교육용 가정, 미결의 답은 업무가 정할 것. 확인한 날 2026-12-25
>
> **[[SA-3부_전략적_DDD와_도메인_탐색#^sa-10|10장]]**
>
> - [Eric Evans, DDD Reference (2015)](https://www.domainlanguage.com/ddd/reference/): 바운디드 컨텍스트, 핵심 도메인, 일반 하위 도메인의 정의
> - [Martin Fowler, Bounded Context](https://martinfowler.com/bliki/BoundedContext.html): 전력 회사의 "미터"가 부서마다 다른 뜻이었던 예, 모델의 완전한 통일은 가능하지도 경제적이지도 않다는 에반스의 말
> - [Microsoft Learn, Use domain analysis to model microservices](https://learn.microsoft.com/en-us/azure/architecture/microservices/model/domain-analysis): 핵심, 지원, 일반 하위 도메인의 구분
> - [DDD Crew, Core Domain Charts](https://github.com/ddd-crew/core-domain-charts): 복잡함과 차별화라는 두 축
> - 실행한 것: `ch10.OneBike`(ArchUnit으로 칸을 고치는 곳 읽기). **증거의 수준**: 고치는 곳과 대여 결과는 로컬 실험, 핵심과 지원의 분류는 교육용 가정, 경계는 팀이 정할 것. 확인한 날 2026-12-25
>
> **[[SA-3부_전략적_DDD와_도메인_탐색#^sa-11|11장]]**
>
> - [Eric Evans, DDD Reference (2015)](https://www.domainlanguage.com/ddd/reference/): 컨텍스트 맵, 고객과 공급자, 순응, 반부패 계층, 공유 커널, 독립 노선, 공개 호스트 서비스, 공표된 언어의 정의
> - [DDD Crew, Context Mapping](https://github.com/ddd-crew/context-mapping): 팀 관계(상류와 하류, 서로 의존, 자유)와 아홉 가지 관계의 정리
> - [Microsoft Learn, Anti-corruption Layer pattern](https://learn.microsoft.com/en-us/azure/architecture/patterns/anti-corruption-layer): 지연과 유지할 것이 늘어나는 점, 뜻의 차이가 크지 않으면 맞지 않는다는 점, 번역에 업무 규칙을 넣지 말라는 점
> - 실행한 것: `ch11.CityCodes`. **증거의 수준**: 관계의 정의는 원문에서 확인, 번역 결과는 로컬 실험, 지자체와 코드값은 지어낸 가정, 모를 때의 동작은 업무가 정할 것. 확인한 날 2026-12-25

> [!note]- 4부. 전술적 DDD와 일관성 경계
>
> **[[SA-4부_전술적_DDD와_일관성_경계#^sa-12|12장]]**
>
> - [Eric Evans, DDD Reference (2015)](https://www.domainlanguage.com/ddd/reference/): 엔티티와 값 객체의 정의
> - [Martin Fowler, Evans Classification](https://martinfowler.com/bliki/EvansClassification.html), [Value Object](https://martinfowler.com/bliki/ValueObject.html): 엔티티, 값, 서비스의 구분과 값은 바꾸지 않아야 한다는 설명
> - [Java SE 21, `java.util.Set`](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/Set.html): 집합에 넣은 뒤 `equals`에 영향을 주게 바꾸면 동작을 정하지 않는다는 경고
> - [RFC 9562, UUIDs](https://www.rfc-editor.org/rfc/rfc9562): UUID 버전 4와 7
> - 실행한 것: `ch12.SameOrNot`, `ch12.Edges`. **증거의 수준**: 같음과 거절 결과는 로컬 실험, 번호의 글자와 길이와 밀리초 단위는 이 책이 정한 계약, 부품을 간 자전거가 같은지는 업무가 정할 것. 확인한 날 2026-12-25
>
> **[[SA-4부_전술적_DDD와_일관성_경계#^sa-13|13장]]**
>
> - [Vaughn Vernon, Effective Aggregate Design Part I (2011)](https://dddcommunity.org/wp-content/uploads/files/pdf_articles/Vernon_2011_1.pdf): 불변식과 트랜잭션 일관성의 경계, 필요한 최소한만 묶기, 낙관적 동시성 충돌의 예
> - [Vaughn Vernon, Effective Aggregate Design Part II (2011)](https://www.dddcommunity.org/wp-content/uploads/files/pdf_articles/Vernon_2011_2.pdf): 번호로 가리키기, 경계 밖은 최종 일관성, "누구의 일인가", 규칙을 어길 만한 네 가지 까닭
> - [Martin Fowler, DDD Aggregate](https://martinfowler.com/bliki/DDD_Aggregate.html): 한 단위로 다루는 객체 묶음, 밖의 참조는 루트로만, 트랜잭션은 경계를 넘지 않는다는 설명
> - 실행한 것: `ch13.OneBig`(PostgreSQL 17.12), `ch13.TooSmall`. **증거의 수준**: 다시 한 횟수는 로컬 실험(환경마다 다름), 세 가지 일이 겹치는 빈도는 교육용 가정, 지급이 늦어도 되는지는 업무가 정할 것. 확인한 날 2026-12-25
>
> **[[SA-4부_전술적_DDD와_일관성_경계#^sa-14|14장]]**
>
> - [PostgreSQL 17, Transaction Isolation](https://www.postgresql.org/docs/17/transaction-iso.html): Read Committed에서 조회는 시작 전에 커밋된 것만 보고, `SELECT FOR UPDATE`는 앞 트랜잭션을 기다렸다가 바뀐 줄을 잠그고 돌려준다는 설명
> - [Eric Evans, DDD Reference (2015)](https://www.domainlanguage.com/ddd/reference/): 엔티티의 정체성과 수명, 애그리거트의 불변식
> - 실행한 것: `ch14.Transitions`, `ch14.HalfWay`(PostgreSQL 17.12, 트랜잭션 둘). **증거의 수준**: 전이표와 보이는 순간은 로컬 실험, 상태의 종류와 5분은 교육용 가정, 시각 정정의 권한과 점수 처리는 업무가 정할 것. 확인한 날 2026-12-25
>
> **[[SA-4부_전술적_DDD와_일관성_경계#^sa-15|15장]]**
>
> - [Martin Fowler, Anemic Domain Model](https://martinfowler.com/bliki/AnemicDomainModel.html): 비용만 내고 이득이 없는 모델, 애플리케이션 계층은 얇고 업무 규칙을 담지 않는다는 에반스의 설명
> - [Martin Fowler, Evans Classification](https://martinfowler.com/bliki/EvansClassification.html): 엔티티, 값 객체, 서비스의 정의
> - [Eric Evans, DDD Reference (2015)](https://www.domainlanguage.com/ddd/reference/): 서비스, 팩터리, 저장소
> - 실행한 것: `ch15.FivePlaces`, `ch15.Bypass`. **증거의 수준**: 승인과 거절, 옆길의 결과는 로컬 실험, 하루 두 번과 야간 정리는 교육용 가정, 오래된 대여를 어떻게 끝낼지는 업무가 정할 것. 확인한 날 2026-12-25

> [!note]- 5부. 계층형, 헥사고날, 클린 아키텍처
>
> **[[SA-5부_계층형_헥사고날_클린_아키텍처#^sa-16|16장]]**
>
> - Martin Fowler, 《Patterns of Enterprise Application Architecture》 요약: [Transaction Script](https://martinfowler.com/eaaCatalog/transactionScript.html), [Service Layer](https://martinfowler.com/eaaCatalog/serviceLayer.html), [Domain Model](https://martinfowler.com/eaaCatalog/domainModel.html)
> - [Martin Fowler, Presentation Domain Data Layering](https://martinfowler.com/bliki/PresentationDomainDataLayering.html): 층을 나누는 까닭 셋, 층이 커지면 업무별 모듈로 먼저 나누라는 설명
> - 실행한 것: `ch16.ThreeStyles`, `ch16.JustList`(H2). **증거의 수준**: 요금과 조회 횟수는 로컬 실험, 요금 규칙은 교육용 가정, 예상 요금이 약속인지는 업무가 정할 것. 확인한 날 2026-12-25
>
> **[[SA-5부_계층형_헥사고날_클린_아키텍처#^sa-17|17장]]**
>
> - [Alistair Cockburn, Hexagonal Architecture](https://alistair.cockburn.us/hexagonal-architecture): 목적, 포트와 어댑터, 주도와 피주도, 포트의 수, 육각형의 뜻
> - [Spring Boot 4.1 문서, Servlet Web Applications](https://docs.spring.io/spring-boot/reference/web/servlet.html): 내장 웹 서버와 `@RestController`
> - 실행한 것: `ch17.FourWays`(Spring Boot 4.1.3, 진짜 HTTP 여덟 번), `ch17.SamePromise`. **증거의 수준**: 응답과 약속 결과는 로컬 실험, 409와 200의 짝은 이 책의 계약, 누가 반납을 시킬 수 있는지는 업무가 정할 것. 확인한 날 2026-12-25
>
> **[[SA-5부_계층형_헥사고날_클린_아키텍처#^sa-18|18장]]**
>
> - [Robert C. Martin, The Clean Architecture (2012)](https://blog.cleancoder.com/uncle-bob/2012/08/13/the-clean-architecture.html): 의존 규칙, 네 고리, "넷뿐인가", 경계를 넘는 데이터는 단순한 구조라는 설명
> - [Jeffrey Palermo, The Onion Architecture part 1](https://jeffreypalermo.com/2008/07/the-onion-architecture-part-1/), [part 4](https://jeffreypalermo.com/2013/08/onion-architecture-part-4-after-four-years/): 독립된 객체 모델, 안쪽이 인터페이스를 정하고 바깥이 구현, 의존은 가운데로
> - [ArchUnit User Guide, Onion Architecture](https://www.archunit.org/userguide/html/000_Index.html#_onion_architecture): 고리 규칙의 자동 검사
> - 실행한 것: `ch18.CallOrder`, `ch18.Rings`(ArchUnit 1.4.2), `scripts/18-batch`(javac). **증거의 수준**: 부른 차례, 어긴 건수, 컴파일 결과는 로컬 실험, 세 구조의 견줌은 원문을 읽고 정리한 이 책의 해석. 확인한 날 2026-12-25
>
> **[[SA-5부_계층형_헥사고날_클린_아키텍처#^sa-19|19장]]**
>
> - [Martin Fowler, Presentation Domain Data Layering](https://martinfowler.com/bliki/PresentationDomainDataLayering.html): 층이 커지면 업무 중심 모듈로 먼저 나누고 그 안에서 층을 나누라는 설명
> - [Jimmy Bogard, Vertical Slice Architecture](https://jimmybogard.com/vertical-slice-architecture/): 슬라이스 사이의 결합은 줄이고 안의 결합은 늘리기, 요청마다 다른 방법, 냄새를 알아채는 팀이라는 전제
> - [Java Language Specification 21, 6.6 Access Control](https://docs.oracle.com/javase/specs/jls/se21/html/jls-6.html#jls-6.6): 패키지 안에서만 보이는 공개 범위
> - 실행한 것: `ch19.Count`(ArchUnit 1.4.2), `scripts/19-peek`(javac). **증거의 수준**: 파일과 폴더 수는 로컬 실험, 기능의 크기는 교육용 예라 실제 비율과 달라요. 확인한 날 2026-12-25

> [!note]- 6부. 모듈형 모놀리스와 Spring Modulith
>
> **[[SA-6부_모듈형_모놀리스와_Spring_Modulith#^sa-20|20장]]**
>
> - [D. L. Parnas, On the Criteria To Be Used in Decomposing Systems into Modules (1972)](https://wstomv.win.tue.nl/edu/2ip30/references/criteria_for_modularization.pdf): 바뀔 결정을 숨기는 것을 기준으로 나누기
> - [Java Language Specification 21, 6.6 Access Control](https://docs.oracle.com/javase/specs/jls/se21/html/jls-6.html#jls-6.6): `public`과 패키지 안 공개
> - [Spring Modulith 2.1 문서, Fundamentals](https://docs.spring.io/spring-modulith/reference/fundamentals.html): 모듈의 API 패키지와 속 패키지
> - 실행한 것: `ch20.Doors`(기준 코드를 ArchUnit으로 읽음), `scripts/20-rename`(javac). **증거의 수준**: 타입 수와 깨진 파일은 로컬 실험, 보상이 알아야 할 사실은 업무가 정할 것. 확인한 날 2026-12-25
>
> **[[SA-6부_모듈형_모놀리스와_Spring_Modulith#^sa-21|21장]]**
>
> - [Maven, Introduction to the Dependency Mechanism](https://maven.apache.org/guides/introduction/introduction-to-dependency-mechanism.html): 전이 의존, 바로 쓰는 의존은 직접 적으라는 권장
> - [Gradle, The Java Library Plugin](https://docs.gradle.org/current/userguide/java_library_plugin.html): `api`는 쓰는 쪽의 컴파일 클래스패스에 나타나고 `implementation`은 새지 않아요
> - [Gradle 블로그, Incremental Compilation, the Java Library Plugin](https://blog.gradle.org/incremental-compiler-avoidance): 밖에서 보이는 모양이 바뀔 때만 아는 쪽을 다시 컴파일
> - [Java Language Specification 21, 7.7 Module Declarations](https://docs.oracle.com/javase/specs/jls/se21/html/jls-7.html#jls-7.7): `exports`와 `opens`
> - 실행한 것: `scripts/21-maven`(Maven 3.9.11), `scripts/21-gradle`(Gradle 8.14.3), `scripts/21-jpms`(javac 21). **증거의 수준**: 컴파일 여부와 다시 만든 모듈은 로컬 실험, `common`이 120개가 된 이야기는 설명용 가정. 확인한 날 2026-12-25
>
> **[[SA-6부_모듈형_모놀리스와_Spring_Modulith#^sa-22|22장]]**
>
> - [Spring Modulith 2.1 문서, Fundamentals](https://docs.spring.io/spring-modulith/reference/fundamentals.html): 모듈로 읽는 패키지, 이름 붙인 문, 허락 목록, `OPEN`의 뜻과 쓰임새
> - [Spring Modulith 2.1 문서, Verification](https://docs.spring.io/spring-modulith/reference/verification.html): 검사하는 세 가지
> - [Spring Modulith 2.1.3 소스, ApplicationModules](https://github.com/spring-projects/spring-modulith/blob/2.1.3/spring-modulith-core/src/main/java/org/springframework/modulith/core/ApplicationModules.java): 순환을 셀 때 열린 모듈을 빼는 부분
> - [ArchUnit User Guide](https://www.archunit.org/userguide/html/000_Index.html): 지금의 어김을 얼려 두는 규칙
> - 실행한 것: `ch22.Modules`(Spring Modulith 2.1.3), 기준 시험 `ArchitectureTest` 4건. **증거의 수준**: 문의 목록과 어김은 로컬 실험, 보상에게 명령을 허락할지는 업무가 정할 것. 확인한 날 2026-12-25
>
> **[[SA-6부_모듈형_모놀리스와_Spring_Modulith#^sa-23|23장]]**
>
> - [Robert C. Martin, Granularity](https://staff.cs.utu.fi/~jounsmed/doos_06/material/Granularity.pdf): 비순환 의존 원칙과 순환을 끊는 두 방법. 《The C++ Report》의 연재 글이에요
> - [Spring Framework 7.0 문서, Standard and Custom Events](https://docs.spring.io/spring-framework/reference/core/beans/context-introduction.html#context-functionality-events): 듣는 쪽은 기본으로 동기로 받고, 알리는 쪽은 모두 끝날 때까지 기다린다는 설명
> - [Spring Modulith 2.1 문서, Working with Application Events](https://docs.spring.io/spring-modulith/reference/events.html): 모듈 사이의 이벤트를 권하는 까닭
> - 실행한 것: `ch23.Untie`(스프링 7.0의 진짜 이벤트, Spring Modulith 2.1.3의 순환 검사). **증거의 수준**: 의존과 화면, 고장 결과는 로컬 실험, 보상이 고장 났을 때 반납을 받을지는 업무가 정할 것. 확인한 날 2026-12-25

> [!note]- 7부. 영속성과 트랜잭션의 경계
>
> **[[SA-7부_영속성과_트랜잭션의_경계#^sa-24|24장]]**
>
> - [PostgreSQL 17 문서, Privileges](https://www.postgresql.org/docs/17/ddl-priv.html), [Schemas](https://www.postgresql.org/docs/17/ddl-schemas.html): 계정별 권한과 스키마
> - [PostgreSQL 17 문서, Error Codes](https://www.postgresql.org/docs/17/errcodes-appendix.html): 42501
> - 실행한 것: `ch24.WhoMayWrite`(PostgreSQL 17.12), `ch24.WrongFix`, `ch24.Restore`(H2의 `SCRIPT`와 `RUNSCRIPT`). **증거의 수준**: 거절 번호, 요금, 어긋난 건수는 로컬 실험, 요금 규칙은 교육용 가정, 민원에 더 줄지는 업무가 정할 것. 확인한 날 2026-12-25
>
> **[[SA-7부_영속성과_트랜잭션의_경계#^sa-25|25장]]**
>
> - [Hibernate ORM User Guide, Persistence Context](https://docs.hibernate.org/orm/7.4/userguide/html_single/#pc): 관리 중인 엔티티의 변경은 따로 부르지 않아도 저장된다는 설명
> - [Spring Boot 4.1 문서, SQL Databases](https://docs.spring.io/spring-boot/reference/data/sql.html): 웹 프로그램에서 `open-in-view`가 기본으로 켜짐
> - [Jakarta Persistence 명세](https://jakarta.ee/specifications/persistence/): 엔티티와 영속성 컨텍스트
> - 실행한 것: `ch25.Exposed`, `ch25.RenameField`, `ch25.MaskedForScreen`(Hibernate 7.4.15.Final, Jackson 3.1.8). **증거의 수준**: 나간 칸, SQL 횟수, 바뀐 값은 로컬 실험, 누가 어떤 칸을 볼 수 있는지는 업무가 정할 것. 확인한 날 2026-12-25
>
> **[[SA-7부_영속성과_트랜잭션의_경계#^sa-26|26장]]**
>
> - [Spring Framework 7.0 문서, Using @Transactional](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/annotations.html): 대리를 지나는 호출만 가로채고 자기 호출은 아니라는 설명
> - [Spring Framework 7.0 문서, Rolling Back a Declarative Transaction](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/rolling-back.html): 기본으로 실행 예외만 되돌림
> - [Spring Framework 7.0 문서, Transaction Propagation](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/tx-propagation.html): `UnexpectedRollbackException`, `REQUIRES_NEW`와 연결 풀 고갈의 주의
> - 실행한 것: `ch26.SelfCall`, `ch26.Rollback`, `ch26.NewOne`, `ch26.HoldIt`, `ch26.TwoCommits`, `ch26.BeforeOutbox`(기준 코드), `ch26.SplitCommit`(PostgreSQL). **증거의 수준**: 남은 줄과 커밋 차례는 로컬 실험, 걸린 시간은 이 컴퓨터의 값, 알림이 실패하면 반납을 취소할지는 업무가 정할 것. 확인한 날 2026-12-25
>
> **[[SA-7부_영속성과_트랜잭션의_경계#^sa-27|27장]]**
>
> - [PostgreSQL 17 문서, Transaction Isolation](https://www.postgresql.org/docs/17/transaction-iso.html): Read Committed가 보는 것
> - [PostgreSQL 17 문서, Explicit Locking](https://www.postgresql.org/docs/17/explicit-locking.html): `FOR UPDATE`와 교착
> - [PostgreSQL 17 문서, Serialization Failure Handling](https://www.postgresql.org/docs/17/mvcc-serialization-failure-handling.html): 40001과 40P01은 다시, 23505는 계속될 오류인지 보고 다시
> - 실행한 것: `ch27.FiveGuards`, `ch27.AfterConflict`, `ch27.WhichRetry`(PostgreSQL 17.12), `ch27.TwoThreads`(기준 코드, H2). **증거의 수준**: 성공한 사람 수와 오류 번호는 로컬 실험, 다시 한 횟수와 시간은 실행마다 달라지는 값, 진 쪽에게 할 말은 업무가 정할 것. 확인한 날 2026-12-25

> [!note]- 8부. 모듈과 서비스 사이의 계약
>
> **[[SA-8부_모듈과_서비스_사이의_계약#^sa-28|28장]]**
>
> - [Microsoft Learn, Asynchronous messaging options](https://learn.microsoft.com/azure/architecture/guide/technology-choices/messaging): 명령은 특정한 행동을 부탁하고, 이벤트는 일어난 일을 알리며 구독자가 여럿이거나 없을 수 있다는 구분
> - [RFC 9110, HTTP Semantics](https://www.rfc-editor.org/rfc/rfc9110.html) 9.2.1과 9.2.2: 안전한 메서드와 멱등한 메서드
> - [RFC 9457, Problem Details](https://www.rfc-editor.org/rfc/rfc9457.html): `type`이 갈라 보는 기준이고, 모르는 확장 칸은 지나쳐야 함
> - [OpenAPI 3.1.1](https://spec.openapis.org/oas/v3.1.1.html), [AsyncAPI 3.0.0](https://www.asyncapi.com/docs/reference/specification/v3.0.0), [CloudEvents 1.0.2](https://github.com/cloudevents/spec/blob/v1.0.2/cloudevents/spec.md): `source`와 `id`를 합쳐 유일
> - 실행한 것: `ch28.AskOrTell`, `ch28.ReturnApi`(기준 코드 위의 HTTP), `scripts/28-contracts`(openapi-spec-validator 0.9.0, AsyncAPI 3.0.0 JSON 스키마, jsonschema 4.26.0). **증거의 수준**: 상태 번호와 문서 맞추기는 로컬 실험, 로그인과 지역 권한 확인은 앞단에 있다고 가정, `retry` 칸은 이 책의 결정. 확인한 날 2026-12-25
>
> **[[SA-8부_모듈과_서비스_사이의_계약#^sa-29|29장]]**
>
> - [Pat Helland, Data on the Outside versus Data on the Inside](https://www.cidrdb.org/cidr2005/papers/P12.pdf) (CIDR 2005): 다른 서비스에서 온 자료는 늘 과거의 것이고, 뜻이 안 바뀌려면 때와 버전을 붙여야 한다는 설명
> - [Microsoft Learn, Cache-Aside pattern](https://learn.microsoft.com/azure/architecture/patterns/cache-aside): 기억한 값의 수명과 일관성
> - 실행한 것: `ch29.StillOpen`(H2 두 개), `ch29.HowOld`(숫자로 흉내 낸 시계). **증거의 수준**: 순서마다의 결과는 로컬 실험, 30초와 1분은 교육용 가정, 몇 명까지 괜찮은지는 업무가 정할 것. 확인한 날 2026-12-25
>
> **[[SA-8부_모듈과_서비스_사이의_계약#^sa-30|30장]]**
>
> - [Eric Evans, Domain-Driven Design Reference](https://www.domainlanguage.com/wp-content/uploads/2016/05/DDD_Reference_2015-03.pdf) (2015): Anticorruption Layer
> - [Microsoft Learn, Anti-corruption Layer pattern](https://learn.microsoft.com/azure/architecture/patterns/anti-corruption-layer)
> - [RFC 3339, Date and Time on the Internet](https://www.rfc-editor.org/rfc/rfc3339.html): 시각에 시간대를 함께 적는 모양
> - [Java 21 API, LocalDateTime](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/time/LocalDateTime.html): 시간대가 없는 날짜와 시각
> - 실행한 것: `ch30.CityFeed`(지어낸 응답). **증거의 수준**: 바뀐 값과 점수는 로컬 실험, 지자체의 칸 이름과 코드는 가정, 개인정보를 얼마나 두는지는 법과 업무가 정할 것. 확인한 날 2026-12-25
>
> **[[SA-8부_모듈과_서비스_사이의_계약#^sa-31|31장]]**
>
> - [Danilo Sato, ParallelChange](https://www.martinfowler.com/bliki/ParallelChange.html): 넓히기, 옮기기, 좁히기. 좁히기를 안 하면 더 나빠질 수 있다는 경고
> - [Confluent 문서, Schema Evolution and Compatibility](https://docs.confluent.io/platform/current/schema-registry/fundamentals/schema-evolution.html): 뒤로, 앞으로, 양쪽 호환과 먼저 올릴 쪽
> - [Ian Robinson, Consumer-Driven Contracts](https://www.martinfowler.com/articles/consumerDrivenContracts.html), [Pact 문서](https://docs.pact.io/)
> - [Jackson 3 옮겨 가기 안내](https://github.com/FasterXML/jackson/blob/main/jackson3/MIGRATING_TO_JACKSON_3.md): `FAIL_ON_UNKNOWN_PROPERTIES`가 3.0에서 꺼짐
> - 실행한 것: `ch31.KindsOfChange`, `ch31.FourPairs`, `ch31.OneStep`, `scripts/28-contracts`. **증거의 수준**: 읽힘과 틀림은 Jackson 3.1.8의 기본 설정으로 한 로컬 실험, 지정 대여소 규칙은 교육용 가정, 진짜 배포와 메시지 브로커는 쓰지 않음, Pact는 돌리지 않음. 확인한 날 2026-12-25

> [!note]- 9부. 이벤트 기반 아키텍처와 전달 보장
>
> **[[SA-9부_이벤트_기반_아키텍처와_전달_보장#^sa-32|32장]]**
>
> - [Martin Fowler, What do you mean by "Event-Driven"?](https://www.martinfowler.com/articles/201701-event-driven.html) (2017): 이벤트 알림과 상태 옮기기의 구분, 흐름이 안 보이는 위험
> - [Microsoft Learn, Event-driven architecture style](https://learn.microsoft.com/azure/architecture/guide/architecture-styles/event-driven)
> - 실행한 것: `ch32.ThinOrFat`, `ch32.CatchUp`(숫자로 흉내 낸 시계). **증거의 수준**: 되고 안 되는 것은 로컬 흉내, 따라잡는 시간은 계산(반납 1초에 1건 가정), 얼마나 늦어도 되는지는 업무가 정할 것. 확인한 날 2026-12-25
>
> **[[SA-9부_이벤트_기반_아키텍처와_전달_보장#^sa-33|33장]]**
>
> - [Spring Framework 7.0 문서, Transaction-bound Events](https://docs.spring.io/spring-framework/reference/data-access/transaction/event.html): 기본이 커밋 뒤, 트랜잭션이 없으면 부르지 않음
> - [Spring Modulith 2.1 문서, Working with Application Events](https://docs.spring.io/spring-modulith/reference/2.1/events.html): 발행 기록, 상태, 다시 켤 때의 재발행, 바깥으로 내보내기의 한계
> - [Chris Richardson, Pattern: Transactional outbox](https://microservices.io/patterns/data/transactional-outbox): 업무 표와 같은 트랜잭션에 보낼 메시지를 적기
> - 실행한 것: `ch33.Listeners`(H2), `ch33.Kill`(PostgreSQL 17.12, Spring Modulith 2.1.3, 프로세스 9번 실행). **증거의 수준**: 남은 줄과 종료 번호는 로컬 실험, 전원이 꺼지거나 디스크가 고장 난 경우는 돌리지 않음. 확인한 날 2026-12-25
>
> **[[SA-9부_이벤트_기반_아키텍처와_전달_보장#^sa-34|34장]]**
>
> - [Chris Richardson, Pattern: Transactional outbox](https://microservices.io/patterns/data/transactional-outbox), [Polling publisher](https://microservices.io/patterns/data/polling-publisher.html), [Transaction log tailing](https://microservices.io/patterns/data/transaction-log-tailing.html): 전달기가 두 번 이상 보낼 수 있음
> - [PostgreSQL 17 문서, SELECT](https://www.postgresql.org/docs/17/sql-select.html): `SKIP LOCKED`는 큐처럼 쓰는 표에 쓸 수 있음
> - [PostgreSQL 17 문서, Sequence Functions](https://www.postgresql.org/docs/17/functions-sequence.html), [Logical Decoding](https://www.postgresql.org/docs/17/logicaldecoding-explanation.html): 번호는 되돌리지 않음, 복제 자리는 소비자가 없어도 기록을 붙들어 디스크를 채울 수 있음
> - [Apache Kafka 4.1 문서, Design](https://kafka.apache.org/41/design/design/): 많아야 한 번, 적어도 한 번, 정확히 한 번
> - [Debezium 문서, Outbox Event Router](https://debezium.io/documentation/reference/2.4/transformations/outbox-event-router.html): 보낼 일 표의 칸과 순서를 지키는 열쇠
> - 실행한 것: `ch34.Stops`, `ch34.LastSeen`, `ch34.ManyRelays`, `ch34.ReadTheLog`(PostgreSQL 17.12), `ch34.TwoFailures`(기준 코드), `ch34.Poison`(메모리 안 흉내). **증거의 수준**: 도착한 횟수와 남은 줄은 로컬 실험, 그냥 조회의 보낸 횟수는 실행마다 다름, Kafka와 Debezium은 돌리지 않음. 확인한 날 2026-12-25
>
> **[[SA-9부_이벤트_기반_아키텍처와_전달_보장#^sa-35|35장]]**
>
> - [IETF 초안, The Idempotency-Key HTTP Header Field](https://datatracker.ietf.org/doc/draft-ietf-httpapi-idempotency-key-header/): 고객이 만든 유일한 번호로 다시 보낸 요청을 알아보고, 다른 내용에 다시 쓰지 않기. 아직 표준이 된 RFC가 아니에요
> - [Chris Richardson, Pattern: Idempotent Consumer](https://microservices.io/patterns/communication-style/idempotent-consumer.html)
> - [PostgreSQL 17 문서, Constraints](https://www.postgresql.org/docs/17/ddl-constraints.html): 유일 제약
> - 실행한 것: `ch35.FiveArrivals`, `ch35.LateArrival`, `ch35.WhatNext`(기준 코드), `ch35.WhichKey`(H2), `ch35.OutsidePay`(로컬 모의 HTTP 서버). **증거의 수준**: 줄 수와 점수는 로컬 실험, 바깥 회사가 요청 번호를 지키는지는 계약으로 확인할 것, 한 대여에 몇 번까지 줄지는 업무가 정할 것. 확인한 날 2026-12-25

> [!note]- 10부. 조회 모델, CQRS, 이벤트 소싱
>
> **[[SA-10부_조회_모델_CQRS_이벤트_소싱#^sa-36|36장]]**
>
> - [Martin Fowler, CQRS](https://martinfowler.com/bliki/CQRS.html) (2011): 같은 DB를 쓸 수 있음, 일부 컨텍스트에만, 매우 조심해서
> - [Microsoft Learn, CQRS pattern](https://learn.microsoft.com/en-us/azure/architecture/patterns/cqrs): 저장소 하나와 둘의 구분, 규칙이 단순하면 맞지 않음
> - [Chris Richardson, CQRS](https://microservices.io/patterns/data/cqrs.html), [API Composition](https://microservices.io/patterns/data/api-composition.html)
> - 실행한 것: `ch36.FourScreens`, `ch36.CounterRow`(PostgreSQL 17.12), `ch36.JustReturned`(메모리 안). **증거의 수준**: 물은 횟수와 줄 수는 로컬 실험으로 늘 같음, 저장 시간은 내 컴퓨터의 값(반납마다 5ms의 다른 일을 가정), 늦어도 되는 시간은 업무가 정할 것. 확인한 날 2026-12-25
>
> **[[SA-10부_조회_모델_CQRS_이벤트_소싱#^sa-37|37장]]**
>
> - 기준 파일 `lab09/projection.py`와 집필 지시서 12절의 입력 값
> - [Microsoft Learn, Event Sourcing pattern](https://learn.microsoft.com/en-us/azure/architecture/patterns/event-sourcing): 묶음마다 늘어나는 번호와 겹친 번호의 거절
> - [Apache Kafka 4.1 문서, Design](https://kafka.apache.org/41/design/design/): 순서는 파티션 안에서만 지켜짐
> - 실행한 것: `lab09/projection.py`, `ch37.NewestOnly`, `ch37.HeldBack`, `ch37.OrderMatters`. **증거의 수준**: 잔액과 보류 건수는 로컬 실험, 기다릴 시간과 한도는 업무와 운영이 정할 것. 확인한 날 2026-12-25
>
> **[[SA-10부_조회_모델_CQRS_이벤트_소싱#^sa-38|38장]]**
>
> - [Martin Fowler, Event Sourcing](https://martinfowler.com/eaaDev/EventSourcing.html): 정의, 완전히 다시 만들기, 코드가 바뀌었을 때
> - [Microsoft Learn, Event Sourcing pattern](https://learn.microsoft.com/en-us/azure/architecture/patterns/event-sourcing): 스냅샷은 최적화, 이벤트는 고치지 않고 바로잡는 이벤트를 더함, 옮기고 빠져나오는 비용
> - [Greg Young, Versioning in an Event Sourced System](https://leanpub.com/esversioning/read): 이벤트 모양의 판. 차례만 확인했고 본문의 문장은 옮기지 않음
> - 실행한 것: `ch38.EraseState`, `ch38.WalletStream`, `ch38.OldEvents`, `ch38.OldSnapshot`(H2와 메모리), `ch38.LongStream`(PostgreSQL 17.12, 15번 재서 가운데 값). **증거의 수준**: 되살아난 것과 잔액은 로컬 실험, 걸린 시간은 내 컴퓨터의 값, 개인정보 보관 기간은 확인하지 않음. 확인한 날 2026-12-25
>
> **[[SA-10부_조회_모델_CQRS_이벤트_소싱#^sa-39|39장]]**
>
> - [Martin Fowler, Event Sourcing](https://martinfowler.com/eaaDev/EventSourcing.html): 다시 돌릴 때 바깥 시스템으로 나가는 것을 막기
> - [Microsoft Learn, Event Sourcing pattern](https://learn.microsoft.com/en-us/azure/architecture/patterns/event-sourcing): 이벤트가 겹칠 때 결제와 알림이 두 번 일어나는 위험
> - 실행한 것: `ch39.Rebuild`(메모리 안), `ch39.SwitchOver`(PostgreSQL 17.12, 원장 200,600줄). **증거의 수준**: 나간 횟수와 대조 결과는 로컬 실험, 실제 알림 회사와 자물쇠에는 연결하지 않음. 확인한 날 2026-12-25

> [!note]- 11부. 마이크로서비스로 분리할 조건
>
> **[[SA-11부_마이크로서비스로_분리할_조건#^sa-40|40장]]**
>
> - [Martin Fowler, Microservice Premium](https://martinfowler.com/bliki/MicroservicePremium.html), [Monolith First](https://martinfowler.com/bliki/MonolithFirst.html)
> - [Martin Fowler, Microservice Trade-Offs](https://martinfowler.com/articles/microservice-trade-offs.html): 경계, 배포, 기술의 이득과 분산, 일관성, 운영의 비용
> - [Stefan Tilkov, Don't start with a monolith](https://martinfowler.com/articles/dont-start-monolith.html): 반대 의견. 처음부터 나누는 편이 나은 경우
> - 실행한 것: `ch40.FourCorners`, `ch40.RewardDown`(PostgreSQL 17.12, 별도 프로세스), `ch40.SharedPool`(연결 한도 10), `models/40_evidence.py`(지어낸 기록). **증거의 수준**: 성공한 반납과 밀린 수는 로컬 실험, 시간은 내 컴퓨터의 값, 배포 기록은 계산 연습용. 확인한 날 2026-12-25
>
> **[[SA-11부_마이크로서비스로_분리할_조건#^sa-41|41장]]**
>
> - [Microsoft Learn, Tenancy models for a multitenant solution](https://learn.microsoft.com/en-us/azure/architecture/guide/multitenant/considerations/tenancy-models): 격리는 스펙트럼, 시끄러운 이웃, 섞은 배치
> - [Microsoft Learn, Multitenant SaaS patterns](https://learn.microsoft.com/en-us/azure/azure-sql/database/saas-tenancy-app-design-patterns)
> - 기준 파일 `lab09/ownership/RoleProbe.java`: 권한과 지역 조건
> - 실행한 것: `ch41.WhereToKeep`(PostgreSQL 17.12, DB 다섯 개를 만들고 지움), `ch41.JoinTwoCities`(H2), 기준 코드의 권한 시험. **증거의 수준**: 보인 지역과 부딪힌 수는 로컬 실험, 지자체의 저장 위치 규정은 확인하지 않음(법무와 계약서로 확인할 것). 확인한 날 2026-12-25
>
> **[[SA-11부_마이크로서비스로_분리할_조건#^sa-42|42장]]**
>
> - [Google SRE Book, Addressing Cascading Failures](https://sre.google/sre-book/addressing-cascading-failures/): 층마다 다시 하면 64번, 다시 하기의 예산, 마감 시각 넘기기
> - [gRPC 문서, Deadlines](https://grpc.io/docs/guides/deadlines/): 기본 마감 없음, 받는 쪽이 멈출 책임, Java는 저절로 넘김
> - [Protocol Buffers, Language Guide (proto 3)](https://protobuf.dev/programming-guides/proto3/): 칸 번호를 바꾸거나 다시 쓰지 않기
> - [RFC 9110, HTTP Semantics](https://www.rfc-editor.org/rfc/rfc9110.html): 9.2.2절 여러 번 해도 되는 메서드
> - 실행한 것: `ch42.TwoProcesses`, `ch42.LostAnswer`(PostgreSQL 17.12, 별도 프로세스), `ch42.Chatty`, `ch42.TimeBudget`(내 컴퓨터의 HTTP 서버), `ch42.RetryStorm`(메서드로 흉내), `scripts/42-grpc.sh`(gRPC 1.86.0, protobuf 3.25.9). **증거의 수준**: 도착과 원장은 로컬 실험, 왕복 시간은 쉬는 시간으로 흉내, 실제 망의 유실과 인증은 돌리지 않음. 확인한 날 2026-12-25
>
> **[[SA-11부_마이크로서비스로_분리할_조건#^sa-43|43장]]**
>
> - [Microsoft Learn, Backends for Frontends pattern](https://learn.microsoft.com/en-us/azure/architecture/patterns/backends-for-frontends): 화면의 일만 맡기, 겹치는 코드, 맞지 않는 때
> - [Chris Richardson, API Composition](https://microservices.io/patterns/data/api-composition.html), [CQRS](https://microservices.io/patterns/data/cqrs.html)
> - 실행한 것: `ch43.OneScreen`, `ch43.FromPhone`(내 컴퓨터의 HTTP 서버). **증거의 수준**: 뜬 칸과 요청 수, 받은 양은 로컬 실험, 걸린 시간은 흉내 낸 왕복 시간에 따른 값, 실제 휴대폰과 이동통신망에서는 재지 않음. 확인한 날 2026-12-25

> [!note]- 12부. 여러 서비스에 걸친 업무와 장애 처리
>
> **[[SA-12부_여러_서비스에_걸친_업무와_장애_처리#^sa-44|44장]]**
>
> - [Cary Gray, David Cheriton, Leases (1989)](https://www.andrew.cmu.edu/course/15-440/assets/READINGS/gray1989.pdf): 기한 있는 권한의 원전
> - [Martin Kleppmann, How to do distributed locking](https://martin.kleppmann.com/2016/02/08/how-to-do-distributed-locking.html): 멈췄다 깨어난 손님, 커지는 번호로 막기, 시계에 기대는 것의 위험
> - [PostgreSQL 17, Explicit Locking](https://www.postgresql.org/docs/17/explicit-locking.html): `FOR SHARE`는 다른 거래의 `UPDATE`를 막고 `FOR SHARE`끼리는 안 막음
> - 실행한 것: `ch44.StopRace`(H2 두 개, 모든 순서 × 늦음 세 가지), `ch44.SameTable`(PostgreSQL 17.12), `ch44.WhoseClock`, `ch44.WhenStopped`. **증거의 수준**: 순서와 건수는 로컬 실험, 시각은 손으로 정한 값, 정지 규칙은 가정(지자체와 확인할 것). 확인한 날 2026-12-25
>
> **[[SA-12부_여러_서비스에_걸친_업무와_장애_처리#^sa-45|45장]]**
>
> - [Hector Garcia-Molina, Kenneth Salem, SAGAS (Princeton TR-070-87, 1987)](https://www.cs.princeton.edu/research/techreps/598): 사가와 되돌리는 트랜잭션의 원전
> - [Microsoft Learn, Saga design pattern](https://learn.microsoft.com/en-us/azure/architecture/patterns/saga): 되돌릴 수 있는 단계, 전환점, 다시 하는 단계, 의미 잠금
> - [Microsoft Learn, Compensating Transaction pattern](https://learn.microsoft.com/en-us/azure/architecture/patterns/compensating-transaction): 되돌리기도 실패함, 되돌릴 수 없는 일은 검사가 모두 끝난 뒤에
> - [Chris Richardson, Saga](https://microservices.io/patterns/data/saga.html)
> - 실행한 것: `ch45.Unlock`, `ch45.DiesWhileOpening`(PostgreSQL 17.12, 모의 자물쇠와 대여를 별도 프로세스로), `ch45.WhichFirst`(메모리 모델). **증거의 수준**: 상태는 로컬 실험, 진짜 자물쇠의 늦음과 기한 지원은 확인하지 않음(제조사에 확인할 것). 확인한 날 2026-12-25
>
> **[[SA-12부_여러_서비스에_걸친_업무와_장애_처리#^sa-46|46장]]**
>
> - [Microsoft Learn, Saga design pattern](https://learn.microsoft.com/en-us/azure/architecture/patterns/saga): 두 방식의 장단점, 순환 의존의 위험
> - [Microsoft Learn, Choreography pattern](https://learn.microsoft.com/en-us/azure/architecture/patterns/choreography)
> - [Chris Richardson, Saga](https://microservices.io/patterns/data/saga.html)
> - [Martin Fowler, What do you mean by "Event-Driven"?](https://martinfowler.com/articles/201701-event-driven.html): 이벤트로만 이으면 전체 흐름이 코드에 안 보인다는 경고
> - 실행한 것: `ch46.TwoWays`, `ch46.AddStep`(한 프로그램 안의 이벤트 길, 바꾼 코드도 모두 돌려 확인). **증거의 수준**: 상태와 고친 파일의 수는 로컬 실험, 1,200줄 이야기는 지어낸 사례, 워크플로 엔진은 돌리지 않음. 확인한 날 2026-12-25
>
> **[[SA-12부_여러_서비스에_걸친_업무와_장애_처리#^sa-47|47장]]**
>
> - [Google SRE Book, Addressing Cascading Failures](https://sre.google/sre-book/addressing-cascading-failures/): 번지는 고장, 줄의 길이, 부하 덜어 내기
> - [AWS Builders' Library, Using load shedding to avoid overload](https://builder.aws.com/content/3Eun1EEyX6p2e3VYNyRLSJzLuMV/using-load-shedding-to-avoid-overload): 받은 양과 쓸모 있는 양, 줄에 있는 시간의 한도
> - [Martin Fowler, Circuit Breaker](https://martinfowler.com/bliki/CircuitBreaker.html): 마이클 나이가드의 《Release It!》에서 널리 알려짐, 반쯤 열림
> - [Microsoft Learn, Bulkhead pattern](https://learn.microsoft.com/en-us/azure/architecture/patterns/bulkhead), [Circuit Breaker pattern](https://learn.microsoft.com/en-us/azure/architecture/patterns/circuit-breaker)
> - [Spring Framework, Resilience Features](https://docs.spring.io/spring-framework/reference/core/resilience.html): 전체 횟수는 처음 한 번 + `maxRetries`, 기본값 3
> - 실행한 것: `ch47.Cascade`(내 컴퓨터의 HTTP 서버, 일꾼 20), `ch47.BreakerDay`, `ch47.SpringLimits`(Spring Framework 7.0.11), `ch47.Unsure`(H2, 모의 회사), `models/47_queue.py`. **증거의 수준**: 뜬 비율은 로컬 실험이라 컴퓨터마다 몇 퍼센트씩 달라요. 줄은 계산 모델, 건수는 지어낸 값. 확인한 날 2026-12-25

> [!note]- 13부. 아키텍처 검증과 운영 증거
>
> **[[SA-13부_아키텍처_검증과_운영_증거#^sa-48|48장]]**
>
> - [ArchUnit User Guide](https://www.archunit.org/userguide/html/000_Index.html): 클래스 파일 읽기, `noClasses().should()`, 위반 얼려 두기(FreezingArchRule)
> - [Spring Modulith, Verifying Application Module Structure](https://docs.spring.io/spring-modulith/reference/verification.html): 순환 없음, 공개된 타입만 쓰기
> - 실행한 것: `ch48.Rules`, `ch48.BlindSpots`(나쁜 클래스 여섯 개를 컴파일해 더함), `ch48.TableOwners`, `scripts/48-price`, `lab09/check_changes.py`. **증거의 수준**: 걸림과 모름은 이 여섯 가지 코드의 로컬 결과, 350점은 가정, 적합도 함수라는 이름은 널리 쓰이는 말. 확인한 날 2026-12-25
>
> **[[SA-13부_아키텍처_검증과_운영_증거#^sa-49|49장]]**
>
> - [Ham Vocke, The Practical Test Pyramid](https://martinfowler.com/articles/practical-test-pyramid.html): 작고 빠른 시험은 많이, 높은 시험은 적게, 위에서 잡은 고장은 아래에도 시험을 두기, 소비자가 이끄는 계약 시험
> - [Spring Modulith, Integration Testing Application Modules](https://docs.spring.io/spring-modulith/reference/testing.html): `@ApplicationModuleTest`가 켜는 범위와 세 가지 방식
> - [PostgreSQL 17, Error Codes](https://www.postgresql.org/docs/17/errcodes-appendix.html): 23505, 25P02
> - 실행한 것: `models/49_matrix`(기준 코드의 사본, 고장 8 × 시험 7), `ch49.Moments`, `ch49.TwoEngines`(H2 2.4.240, PostgreSQL 17.12), `lab09/ownership/pg_suite.py`. **증거의 수준**: 잡음과 놓침은 우리가 쓴 시험의 로컬 결과, 걸린 시간은 이 컴퓨터의 한 번. 확인한 날 2026-12-25
>
> **[[SA-13부_아키텍처_검증과_운영_증거#^sa-50|50장]]**
>
> - [PostgreSQL 17, Row Security Policies](https://www.postgresql.org/docs/17/ddl-rowsecurity.html): 정책이 없으면 모두 거절, 주인과 최고 관리자의 예외, `FORCE`, 제약 검사는 정책을 안 거침
> - [OWASP API Security 2023, Broken Object Level Authorization](https://owasp.org/API-Security/editions/2023/en/0xa1-broken-object-level-authorization/): 요청의 번호마다 권한을 확인하고 시험으로 남기기
> - [OWASP, Multi Tenant Security Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Multi_Tenant_Security_Cheat_Sheet.html): 손님이 보낸 고객 번호는 고르는 값일 뿐, 트랜잭션 안에서만 정하기, 풀을 돌려쓰며 시험하기
> - 실행한 것: `lab09/ownership/run_pg.py`, `ch50.WhoAreYou`(H2), `ch50.RowPolicy`(PostgreSQL 17.12, HikariCP 7.0.2). **증거의 수준**: 거절과 보임은 로컬 결과, 로그인 정보는 자바 객체로 흉내 냈고 진짜 인증 서버는 없음. 확인한 날 2026-12-25
>
> **[[SA-13부_아키텍처_검증과_운영_증거#^sa-51|51장]]**
>
> - [Google SRE Book, Monitoring Distributed Systems](https://sre.google/sre-book/monitoring-distributed-systems/): 증상과 까닭을 나누기, 네 가지 신호, 할 일이 있는 경보만 보내기
> - [OpenTelemetry, Traces](https://opentelemetry.io/docs/concepts/signals/traces/): 스팬과 트레이스, 나중에 따로 도는 일을 잇는 링크
> - [Prometheus, Instrumentation](https://prometheus.io/docs/practices/instrumentation/): 이름표를 적게 쓰기, 지난 시간이 아니라 일어난 시각을 내보내기, 표식 하나를 흘려보내기
> - 실행한 것: `ch51.Trail`(기준 코드를 그대로 켜고 고장은 일부러 냄), `ch51.TraceAndKey`와 `ch51.AgeAlarm`(자바로 한 계산). **증거의 수준**: 다섯 곳의 상태는 로컬 실험, 경보의 시각은 가정한 들어옴과 처리량의 계산. 확인한 날 2026-12-25

> [!note]- 14부. 레거시 개선과 단계적 이관
>
> **[[SA-14부_레거시_개선과_단계적_이관#^sa-52|52장]]**
>
> - [InfoQ, Characterization Testing (2007)](https://www.infoq.com/news/2007/03/characterization-testing): Feathers의 정의와 "해야 하는 일이 아니라 지금 하는 일"
> - [Martin Fowler 외, Patterns of Legacy Displacement](https://martinfowler.com/articles/patterns-legacy-displacement/): 옛것과 똑같이 만들려는 목표의 위험, 얻을 결과부터 정하기
> - [Git, git-log](https://git-scm.com/docs/git-log): `-S`로 글자가 들어오고 나간 변경 찾기
> - 실행한 것: `ch52.Golden`, `ch52.WhoWrites`(PostgreSQL 17.12), `scripts/52-history`(만든 저장소, 커밋 9개). **증거의 수준**: 옛 코드와 기록은 이 책의 표본, 차이의 수는 고른 240가지의 결과, 행사였다는 것은 추정. 확인한 날 2026-12-25
>
> **[[SA-14부_레거시_개선과_단계적_이관#^sa-53|53장]]**
>
> - [Martin Fowler, Branch By Abstraction](https://martinfowler.com/bliki/BranchByAbstraction.html): 문을 만들고 조금씩 바꾸는 차례, 두 구현의 답을 견주는 변형
> - [Martin Fowler, Strangler Fig](https://martinfowler.com/bliki/StranglerFigApplication.html): 조금씩 대신하기, 쓰고 버릴 구조의 값
> - [Pete Hodgson, Feature Toggles](https://martinfowler.com/articles/feature-toggles.html): 스위치는 유지비가 드는 재고, 지울 날과 개수의 한도
> - [Microsoft Learn, Strangler Fig pattern](https://learn.microsoft.com/en-us/azure/architecture/patterns/strangler-fig): 앞문이 고장 지점이나 병목이 되지 않게 하기
> - 실행한 것: `ch53.Swap`(고른 240가지), `ch53.Route`(HTTP 앱 셋, H2 둘), `ch53.FlagMidway`, `ch53.Rolling`(계산). **증거의 수준**: 순서와 차이는 로컬 결과, 배포 간격과 반납 간격은 가정. 확인한 날 2026-12-25
>
> **[[SA-14부_레거시_개선과_단계적_이관#^sa-54|54장]]**
>
> - [Stripe, Online migrations at scale](https://stripe.com/en-gb/blog/online-migrations): 함께 쓰기, 읽는 길, 쓰는 길, 정리의 네 단계와 두 길의 답을 견주는 실험
> - [Martin Fowler, Parallel Change](https://martinfowler.com/bliki/ParallelChange.html): 늘리고, 옮기고, 줄이기
> - [Martin Kleppmann, How to do distributed locking](https://martin.kleppmann.com/2016/02/08/how-to-do-distributed-locking.html): 멈췄다 깨어난 작업자를 번호로 막기
> - 실행한 것: `ch54.Backfill`과 `ch54.Handover`(PostgreSQL 17.12), `ch54.BothWrite`, `ch54.Shadow`, `ch54.Correct`(H2). **증거의 수준**: 건수와 순서는 로컬 실험, 표는 1,000줄, 옛 보상과 새 보상은 한 DB 안의 두 스키마로 흉내 냄, 정정의 승인 절차는 권하는 방법. 확인한 날 2026-12-25
>
> **[[SA-14부_레거시_개선과_단계적_이관#^sa-55|55장]]**
>
> - [Segment, Goodbye Microservices (2018)](https://twilio.com/en-us/blog/developers/best-practices/goodbye-microservices): 합친 까닭과 잃은 것을 함께 적은 한 회사의 사례
> - [Martin Fowler, Parallel Change](https://martinfowler.com/bliki/ParallelChange.html): 늘리고, 옮기고, 줄이는 단계
> - [Martin Fowler, MicroservicePremium](https://martinfowler.com/bliki/MicroservicePremium.html): 나누는 값이 이득보다 큰 때
> - 실행한 것: `ch55.SameRuler`(PostgreSQL 17.12, 반납 300건), `ch55.WayBack`, `ch55.MergeLedgers`(H2). **증거의 수준**: 시간은 이 컴퓨터의 한 번, 배포 횟수(4번, 19번)는 가정한 보기, 건수와 합계는 로컬 실험. 확인한 날 2026-12-25

> [!note]- 15부. 의사결정과 팀을 위한 문서
>
> **[[SA-15부_의사결정과_팀을_위한_문서#^sa-56|56장]]**
>
> - [C4 model, Diagrams](https://c4model.com/diagrams): 네 배율과 돕는 그림, 필요한 것만 그리기
> - [C4 model, Dynamic diagram](https://c4model.com/diagrams/dynamic) · [Deployment diagram](https://c4model.com/diagrams/deployment): 차례와 환경마다의 배치
> - [C4 model, Diagram review checklist](https://c4model.com/diagrams/checklist): 제목, 범례, 화살표의 말 같은 점검 항목
> - [Philippe Kruchten, Architectural Blueprints: The 4+1 View Model](https://arxiv.org/pdf/2006.04975): 관점마다의 관심사, 빼도 되는 때
> - [Spring Modulith 2.1, Documenting Application Modules](https://docs.spring.io/spring-modulith/reference/2.1/documentation.html): `Documenter`
> - 실행한 것: `ch56.DrawIt`, `ch56.DrawRun`, `ch56.StaleDrawing`, `models/56_checklist.py`(기준 코드 `lab09`). **증거의 수준**: 모듈 의존과 실행 차례는 로컬 실험, 운영 배치는 가정, 점검표는 스물한 항목 가운데 네 개만 흉내 냈어요. 확인한 날 2026-12-25
>
> **[[SA-15부_의사결정과_팀을_위한_문서#^sa-57|57장]]**
>
> - [Michael Nygard, Documenting Architecture Decisions (2011)](https://cognitect.com/blog/2011/11/15/documenting-architecture-decisions): 다섯 칸, 모든 결과 적기, 대체된 결정 남기기
> - [MADR](https://adr.github.io/madr/): 대안 목록, 결정이 지켜지는지 확인하는 칸, 상태의 이름
> - 실행한 것: `models/57_adr.py`, `models/57_revisit.py`, `scripts/57-history.sh`(만든 저장소 둘). **증거의 수준**: 결정문 넷은 이 책의 표본, 배포 기록은 지어낸 보기, 검사와 검색 결과는 로컬 실험. 확인한 날 2026-12-25
>
> **[[SA-15부_의사결정과_팀을_위한_문서#^sa-58|58장]]**
>
> - [Melvin Conway, How Do Committees Invent? (1968)](https://fermatslibrary.com/s/how-do-committees-invent): 조직의 소통 구조를 닮은 설계
> - [Martin Fowler, Conway's Law](https://www.martinfowler.com/bliki/ConwaysLaw.html): 따르거나 거꾸로 쓰는 방법과 한계
> - [Martin Fowler, Team Topologies](https://martinfowler.com/bliki/TeamTopologies.html): 네 가지 팀, 플랫폼과 인지 부하
> - 실행한 것: `models/58_teams.py`, `models/58_owners.py`, `scripts/58-shared.sh`(OpenJDK 21). **증거의 수준**: 변경 목록, 요일 약속, 책임표는 지어낸 보기, 빌드와 실행 오류는 로컬 실험. 확인한 날 2026-12-25
>
> **[[SA-15부_의사결정과_팀을_위한_문서#^sa-59|59장]]**
>
> - [DORA, Software delivery performance metrics](https://dora.dev/guides/dora-metrics/): 다섯 지표와 흔한 함정
> - [SEI ATAM 소개(보고서)](https://www.sei.cmu.edu/library/atam-method-for-architecture-evaluation/) · [Clements 외, Why Evaluate an Architecture?](https://informit.com/articles/article.aspx?p=24371&seqNum=8): 민감점과 맞바꿈 지점의 뜻
> - 실행한 것: `ch59.Sensitive`(기준 코드 `lab09`, H2, 반납 100건과 300건), `models/59_review.py`. **증거의 수준**: 시간과 횟수는 이 컴퓨터의 한 번, 배포와 미처리 기록은 지어낸 보기. 확인한 날 2026-12-25

> [!note]- 16부. 돌멩이 서비스 종합 프로젝트와 기술 면접
>
> **[[SA-16부_돌멩이_서비스_종합_프로젝트와_기술_면접#^sa-60|60장]]**
>
> - 미리 만든 기능의 네 가지 값, 고치기 쉽게 하는 노력에는 대지 않는다는 것: [Martin Fowler, Yagni](https://www.martinfowler.com/bliki/Yagni.html)
> - 되돌릴 수 있는 결정과 없는 결정의 비유(주주 서한을 인용한 글): [Farnam Street, Reversible and Irreversible Decisions](https://fs.blog/reversible-irreversible-decisions/)
> - 새 시스템을 한 덩어리로 시작하자는 쪽: [Martin Fowler, MonolithFirst](https://martinfowler.com/bliki/MonolithFirst.html)
> - 그 반대쪽: [Stefan Tilkov, Don't start with a monolith](https://martinfowler.com/articles/dont-start-monolith.html)
> - 실행한 것: `scripts/60-tests`(JUnit 28건), `scripts/60-accept`(두 판, 상황마다), `scripts/60-api`. **증거의 수준**: 앱, HTTP, PostgreSQL, 죽이기는 진짜예요. 자물쇠, 로그인, 알림은 가짜이고 업무 담당의 답은 가정이에요. 확인한 날 2026-12-25.
>
> **[[SA-16부_돌멩이_서비스_종합_프로젝트와_기술_면접#^sa-61|61장]]**
>
> - 칸을 더하고 옮기고 빼는 차례: [Martin Fowler, ParallelChange](https://martinfowler.com/bliki/ParallelChange.html)
> - 쓰는 쪽이 기대하는 것을 계약으로 적기: [Ian Robinson, Consumer-Driven Contracts](https://www.martinfowler.com/articles/consumerDrivenContracts.html)
> - 실행한 것: `scripts/61-diff`, `scripts/61-tests`(시험까지 고친 사본 넷, 실패 0건), `scripts/61-accept`, `scripts/61-guess`. **증거의 수준**: 파일 수, 시험, 섞어 켜기는 진짜로 돌린 결과예요. 350점과 지정 대여소와 통합 지갑은 지시서의 가정이고, 진짜 배포는 하지 않았어요. 확인한 날 2026-12-25.
>
> **[[SA-16부_돌멩이_서비스_종합_프로젝트와_기술_면접#^sa-62|62장]]**
>
> - 작은 시스템에서는 마이크로서비스의 부담이 더 크다는 주장: [Martin Fowler, MicroservicePremium](https://martinfowler.com/bliki/MicroservicePremium.html)
> - 분산과 운영의 맞바꿈: [Martin Fowler, Microservice Trade-Offs](https://martinfowler.com/articles/microservice-trade-offs.html)
> - 옛것 옆에서 새것을 키우기: [Martin Fowler, StranglerFigApplication](https://martinfowler.com/bliki/StranglerFigApplication.html)
> - 같은 소식을 두 번 받아도 한 번만 처리하기: [microservices.io, Idempotent Consumer](https://microservices.io/patterns/communication-style/idempotent-consumer.html)
> - 실행한 것: `scripts/62-cost`, `scripts/62-migrate`, `scripts/60-accept`의 셋째 판. **증거의 수준**: 프로세스 둘과 HTTP와 `kill -9`는 진짜, 한 컴퓨터에서 한 번 잰 시간이에요. 다른 컴퓨터, 여러 대, 진짜 이용량은 해 보지 않았어요. 확인한 날 2026-12-25.
>
> **[[SA-16부_돌멩이_서비스_종합_프로젝트와_기술_면접#^sa-63|63장]]**
>
> - 결정문의 형식: [Michael Nygard, Documenting Architecture Decisions](https://cognitect.com/blog/2011/11/15/documenting-architecture-decisions)
> - 시나리오로 구조를 묻는 평가: [SEI ATAM 소개(보고서)](https://www.sei.cmu.edu/library/atam-method-for-architecture-evaluation/)
> - 시연과 면접의 시간 배분은 지시서의 것이고, 반대 요구의 표는 이 책의 판단이에요.
> - 실행한 것: `scripts/63-demo`(4초, 말하는 시간 제외), `models/63_claims.py`. **증거의 수준**: 기록과 주장을 짝지은 것은 사람이 한 판단이에요. 진짜 회의나 면접에서 써 본 결과는 없어요. 확인한 날 2026-12-25.
