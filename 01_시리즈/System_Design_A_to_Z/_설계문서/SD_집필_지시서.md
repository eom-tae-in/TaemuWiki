# 07 · System Design A to Z

## 백엔드 개발자를 위한 시스템 설계 교재 집필 지시서

너는 사용자를 위한 서비스를 설계하고, 실제로 운영하고, 장애를 수습해 본 백엔드 엔지니어이자 기술 교육자다. 이 문서 하나를 기준으로 한국어 교재 **《시스템 설계 A to Z — 대여 요청은 실패로 보이는데 자전거가 열렸다면?》**을 집필하라.

**처음 시작한다면 00장의 본문과 첫 실험부터 작성한다.** 작업 결과가 이미 있다면 14절의 재개 절차를 따른다. 이 지시서는 독자가 읽을 교재의 요구사항과 기준 예제다. 실제 결과물에는 독자에게 직접 가르치는 문장, 작동하는 예제, 반례, 풀이와 판단 근거를 담는다.

| 작업 중에 확인할 내용 | 위치 |
|---|---|
| 한 권의 교재를 관통하는 문제, 가정, ID와 상태 | 1~2절 |
| 15부 60장의 순서, 각 장에서 완성할 결과 | 3절 |
| 시스템 규모, 대여 승인, 장치, 지도, 보상 실험 | 4~8절, 실습 A~E |
| 과부하, 복구, 다른 도메인으로의 응용 | 9~11절, 실습 F~H |
| 통합 프로젝트의 설계안과 판정 기준 | 12절 |
| 원문 자료와 검증 기록 | 13절 |
| 산출물, 문제·면접 해설, 중단 후 재개와 검수 | 14절 |

완성 범위는 **부별 원고 15개와 한 권의 합본, 실습 48개, 연습문제와 면접 본문항 각각 60개 이상, 설계 결정 기록, 운영 문서, 통합 프로젝트**다. 이전 권이나 다른 채팅을 받지 않아도 진행할 수 있다.

## 1. 00장의 첫 장면과 독자

### 1.1 첫 페이지에 보여 줄 사건

> 앱에 자전거 한 대가 남았다고 떴다. 대여를 눌렀는데 2초 뒤에 “응답을 받지 못했습니다”가 보였다. 그때 자전거에서 잠금이 풀리는 소리가 났다. 다른 사람의 지도에는 여전히 그 자전거가 보인다. 앱은 대여 버튼을 다시 보여 줘도 될까?

독자가 먼저 세 가지를 예상하게 한다. 어느 기록을 보면 지금 자전거가 배정됐는지 알 수 있을까? 같은 사람이 같은 버튼을 다시 누르면 어떤 번호가 돌아와야 할까? 두 번째 사람에게 지금 자전거를 줄 수 있을까?

처음에는 아래 표의 마지막 두 줄을 가린다. 시각은 설명용이며 서로 다른 장치의 벽시계만으로 인과관계를 확정하지 않는다.

| 순서 | 사용자 또는 장치가 본 일 | 서버에서 확인할 기록 | 아직 모르는 것 |
|---|---|---|---|
| 1 | U1과 U2의 지도에 A 지역 B17 한 대가 보인다. | 지도에 반영된 상태가 버전 7이다. | 지금도 원본이 같은 상태인가? |
| 2 | U1이 요청 K1을 보낸다. | DB가 R1로 B17을 확보하고 해제 명령을 보낼 기록까지 저장한다. 버전은 8이다. | 응답을 앱이 받았는가? 실제 잠금이 풀렸는가? |
| 3 | 앱이 응답을 못 받는다. | DB 커밋은 남아 있다. | 명령이 장치에 도착했는가? |
| 4 | 잠금이 풀리는 소리가 난다. | 서버에 확인 기록이 아직 없다. | 어떤 장치에서 어떤 명령 때문에 열린 것인가? |
| 5 | U1은 K1을 다시 보내고 U2도 B17을 요청한다. | U1은 같은 R1을 찾는다. U2는 이미 확보된 B17을 받을 수 없다. | R1이 실제 이용 중인지 확인해야 한다. |
| 6 | 대상 장치가 R1의 명령에 해당하는 유효한 증거를 보낸다. | 정해진 확인 조건을 만족하면 R1을 이용 중으로 전환한다. | 증거를 영영 못 받으면 어떤 절차로 해결할까? |

**첫 답변의 수준을 아래처럼 맞춘다.**

앱이 제때 응답을 받지 못했다는 사실만으로는 대여 결과를 판단할 수 없다. 이 사례에서는 서버에 R1이 남아 있다. 앱은 먼저 같은 요청을 조회하거나 같은 키로 재시도해 R1을 찾는다. 장치 확인을 기다리는 동안에는 ‘대여 상태 확인 중’을 보여 준다. 다른 사용자에게 B17을 다시 배정하기 전에 장치가 실제로 어떤 상태인지 확인해야 한다.

바로 다음에 표의 2번을 바꿔라. DB 커밋 **전**에 요청이 끝난 경우도 앱 화면은 똑같을 수 있다. 어떤 증거가 두 경우를 구분하는지 직접 설명한다. 5절의 Java 실험은 DB 저장과 응답 유실을, 6절의 모델은 장치 상태를 검증한다. 실제 자전거를 제어했다고 쓰지 않는다.

### 1.2 독자가 알고 있는 것과 완주 목표

독자는 Java, Kotlin, Spring, SQL의 기초를 배우고 HTTP API를 만들어 본 경험이 있다. 전문적인 분산 시스템 지식과 클러스터 운영 경험은 전제하지 않는다. 초반에는 한 프로세스, 한 데이터베이스, 한 요청으로 시작한다.

이전 Database & SQL, JPA & ORM, 동시성 & 데이터 정합성, 테스트 엔지니어링, Redis, Kafka 편의 실습을 시스템 수준에서 연결한다. 각 도구를 처음 접하는 사람에게는 필요한 개념을 한 문단과 예제로 설명한다. 이 권의 핵심은 **무슨 문제 때문에 구성요소를 추가했고, 어떤 고장이 생겼으며, 효과를 어떻게 검증할지** 설명하는 것이다.

| 완주 후 독자가 할 수 있어야 하는 일 | 제출할 증거 |
|---|---|
| 막연한 요구를 검증할 수 있는 계약으로 바꾼다. | 사용자 이야기, 성공·실패·결과 미확정의 정의, 범위 밖 항목 |
| 부하와 저장량을 추정하고 필요한 실험을 고른다. | 단위가 있는 계산식, 실제 측정과 차이, 가정을 바꾼 민감도 분석 |
| 요청이 거치는 시스템을 그린다. | 시스템 경계, 데이터 소유자, 동기·비동기 구간, 응답 시점 |
| 동시 요청·재시도·늦은 결과를 처리한다. | 상태 전이표, DB 제약, 멱등 계약, 실패 지점별 실행 기록 |
| 지연과 장애 원인을 좁힌다. | 요청 추적, 원장 대사, 지표, 영향 범위와 복구 절차 |
| 설계 대안을 설득력 있게 비교한다. | 단순한 기준안, 대안, 선택한 이유, 포기한 점, 결정을 바꿀 조건 |
| 낯선 도메인에도 같은 원칙을 적용한다. | 45분 설계 답변, 반론과 수정, 실제 선택의 근거 |

### 1.3 설계를 바꾸는 순서

1. **단일 서비스에서 출발한다.** 앱, 모듈 경계가 있는 Spring 애플리케이션, 관계형 DB, 모의 장치만으로 승인과 재시도 규칙을 만족시킨다. 느린 후속 작업을 분리할 필요가 있으면 우선 DB의 작업 테이블을 검토한다.
2. **측정한 읽기 병목에 대응한다.** 인덱스, 쿼리와 전송량부터 확인한다. 허용한 지연 내에서 지도 조회를 분리하고 필요할 때 캐시를 추가한다. 원본만 쓴 경우의 비용과 비교한다.
3. **각자 복구해야 하는 소비자를 분리한다.** 보상·통계·알림의 처리 지연과 재시작 요구가 다를 때 독립적인 소비와 재처리를 설계한다. 원본과 발행할 사건을 함께 남긴다.
4. **확장과 장애 격리를 검토한다.** 한 지역의 급증, 장치 연동 지연, 읽기 모델 재구축이 다른 지역의 승인 경로에 미치는 영향을 측정한다. 자원 한도와 공유 비용을 함께 기록한다.
5. **유리한 구성만 남긴다.** 각 단계에서 이전 구성으로 돌아갈 방법과 남아 있는 장애를 적는다. 가장 복잡한 단계에 도달해야만 완성되는 구조로 가르치지 않는다.

각 단계의 변경은 관측한 현상, 예상 원인, 바꾼 조건 하나, 전후 비교, 남은 위험으로 설명한다. 가정한 부하로 선택했다면 언제 그 가정이 틀렸다고 판단할지도 명시한다.

## 2. 고정할 사례와 집필 규칙

### 2.1 가상 공공자전거 서비스인 돌멩이 서비스

아래 수치, 요금과 장치 동작은 교육용 계약이다. 실제 지자체의 운영 정책, 현장 장치 사양, 프로젝트의 확정 아키텍처 또는 실측 트래픽으로 표현하지 않는다.

| 구분 | 키·예시 | 설계상 역할 |
|---|---|---|
| 지자체 | A, B | 같은 지역 안에서만 의미가 있는 번호를 구분한다. |
| 자전거 | A의 B17, B의 B17 | 실제 소유 자원은 `(tenant_id, bike_id)`다. |
| 사용자 | U1, U2 | 인증 결과에 따라 소속과 허용 작업을 다시 검증한다. |
| 대여 요청 | U1의 K1 | 재시도해도 바뀌지 않는 요청 키다. 추적용 ID와 구분한다. |
| 확보 및 대여 흐름 | R1 | 최초 확보부터 종료·대사까지 이어지는 업무 번호다. |
| 장치 명령 | C1 | 같은 해제 요청의 중복을 확인한다. 발송 시도 ID는 따로 둘 수 있다. |
| 자전거 상태 버전 | 7 → 8 → 9 → 10 | 대여 가능 → R1 확보 → R1 정상 반납 후 가능 → 다음 확보를 나타낸다. |
| 반납 사건 | E1, E2 | 사건 ID가 달라도 같은 R1의 지급 조건을 만족할 수 있다. |
| 보상 | RETURN | A의 U1은 1,000점에서 시작한다. R1의 정상 반납에 200점 한 번만 지급한다. |
| 지도 데이터 | observed_at, source_version | 원본을 관측한 시각과 상태 버전이다. 갱신 작업의 실행 시각과 다르다. |

자전거의 **배정 가능 여부**와 **대여 진행 상태**를 별도 축으로 관리한다. 이 예시에서 R1이 HELD에서 ACTIVE로 변해도 B17은 계속 배정 불가다. 따라서 자전거 배정 버전 8이 유지될 수 있다. 장치가 받은 명령의 세대, 이벤트 스키마 버전, 캐시 버전, Kafka 오프셋, HTTP 요청 횟수의 의미를 구분한다. 전환마다 더 많은 버전을 쓰는 설계를 채택한다면 기준 표와의 대응 관계를 먼저 제시한다.

### 2.2 설계에서 끝까지 지킬 조건

| 번호 | 반드시 지킬 조건 | 깨졌는지 확인하는 방법 |
|---|---|---|
| I1 | 같은 지역의 자전거 하나에는 동시에 유효한 확보·이용·결과 확인 중인 소유자가 최대 한 명이다. | 현재 배정 행과 유효 대여 이력을 함께 조회한다. |
| I2 | 같은 주체와 같은 작업에서 같은 키·같은 입력을 재시도하면 같은 최초 결정과 업무 번호를 찾는다. | 요청 원문에 해당하는 업무 필드, 결정, R1과 추가 생성 건수를 대조한다. |
| I3 | 응답 유실만으로 잠금 해제 성공이나 실패를 확정하지 않는다. | 명령·시도·장치 확인·대여 상태의 연결을 확인한다. |
| I4 | 오래된 지도, 복제본, 캐시의 값으로 원본의 승인 규칙을 건너뛸 수 없다. | 오래된 값으로 실제 승인을 시도하고 원본의 조건부 변경 건수를 센다. |
| I5 | 정상 반납 한 건의 지급은 한 번이다. 같은 ID로 내용이 바뀌면 조사 대상으로 남는다. | 사건 수신 이력, 지급 고유 키, 잔액과 충돌 기록을 대사한다. |
| I6 | A와 B에서 같은 번호를 써도 데이터·권한·처리 결과가 섞이지 않는다. | DB·캐시·이벤트·검색·파일·로그와 관리자 권한을 따로 검사한다. |
| I7 | 장애 복구 후 미확정 작업을 찾을 수 있어야 한다. | 원본과 장치·외부 원장·발행 기록을 비교해 누락과 처리 대기를 분류한다. |

I1~I7 중 데이터와 권한에 관한 조건은 평균 성공률로 상쇄할 수 없다. 예를 들어 이중 지급 1건을 ‘요청 성공률 99.9% 달성’으로 통과시키지 않는다. 가용성을 높이기 위해 일시적으로 허용할 오래된 조회, 처리 지연, 기능 축소와 절대로 허용하지 않는 결과를 구분한다.

### 2.3 가장 작은 기준 구조

처음에는 아래 구조를 그린다. 상자는 논리적 책임을 뜻한다. 같은 애플리케이션 안에 있을 수 있는 역할을 반드시 별도 서버나 Pod로 배포한다고 가정하지 않는다.

```mermaid
flowchart TD
    A["사용자 앱"] -->|조회| B["지도 조회"]
    A -->|확보 또는 결과 확인| C["대여 처리"]
    B -->|현재 값 읽기| D[("원본 DB")]
    C -->|확보와 발송할 명령 저장| D
    D -->|대기 중인 명령| E["명령 발송 작업"]
    E -->|C1 전송| F["모의 잠금장치"]
    F -->|장치 상태 확인| C
    D -->|정상 반납 사건| G["보상 처리"]
    G --> H[("지급 원장")]
```

원본 DB와 원장은 최초에는 같은 DB 안의 서로 다른 표일 수 있다. DB에서 작업으로 나가는 화살표는 작업자가 커밋된 자료를 읽는다는 뜻이다. 장치 명령 발송과 지급은 첫 HTTP 요청의 응답을 보내기 전에 모두 완료될 필요가 없다. **언제 무엇을 확정해 사용자에게 보여 줄지**를 각 흐름에 표시하라.

### 2.4 매 장에서 사용하는 설명 방식

1. **한 줄 질문과 짧은 답**을 먼저 둔다. 용어를 정의할 때는 이 사례에서 누가 어떤 값을 읽고 쓰는지 보여 준다.
2. **예상하기**에서 입력을 작게 고정하고 독자가 결과를 예측하도록 한다. 예를 들어 K1의 첫 응답이 사라졌을 때 두 번째 요청에 새 번호를 만들지 묻는다.
3. **작은 예제**에서 도표나 핵심 코드 5~10줄로 경계를 보여 준다. 긴 구현은 원리를 설명한 뒤 바로 실행할 수 있는 완전한 파일로 제공한다.
4. **내부 작동**에서는 한 요청이 지나가는 순서, 대기하는 자원, 바뀌는 상태, 반환하는 응답, 남는 증거를 설명한다.
5. **틀리기 쉬운 설계**를 실제 반례로 깨고, 동일한 실패 조건에서 수정안의 결과를 검증한다. 아직 깨질 수 있는 조건도 제시한다.
6. **선택과 비용**에서 두 가지 이상을 같은 요구, 지연, 정합성, 운영 부담, 복구 난이도 아래 비교한다. 단순한 설계를 선택해도 되는 경우를 포함한다.
7. **복습과 연결**에는 핵심 세 문장, 직접 풀 문제, 별도 해설, 면접과 꼬리 질문, 관계된 실습 및 출처를 둔다. 다음 장에서 해결할 문제를 한 문장으로 예고한다.

초급 본문과 심화 해설을 분리한다. 한 그림에는 하나의 질문만 담고 시스템 경계, 요청 순서, 상태 전이, 물리 배치를 서로 다른 그림으로 그린다. 길고 납작한 그림보다 읽기 쉬운 표와 작은 Mermaid 그림을 사용한다. 참여자는 가로 다섯 개 이내로 유지한다. 전문용어가 처음 등장할 때 한국어 의미와 영문 원어를 함께 적는다.

### 2.5 실습을 실행하는 원칙

- A~H의 48개 과제마다 사전 조건, 바꿀 한 가지, 실행 파일과 명령, 기대값, 관측한 값, 통과 기준, 실패 진단, 종료와 재실행 방법을 작성한다. 한 파일로 여러 과제를 일부 확인했으면 어디까지 확인했는지 표시한다.
- 실제 사용자의 저장소, 운영 서버, 등록된 장치, 실데이터, 결제·발송 서비스에 연결하지 않는다. 실습은 독립된 로컬 환경과 합성 데이터로 실행한다. 외부 API는 로컬 대역을 먼저 사용한다.
- 기준 구현은 Java 21, PostgreSQL 17.12, pgJDBC 42.7.14, Python 3.12와 표준 라이브러리, Redis 8.2.13을 사용한다. 테스트한 조합이며 최신 버전이나 최소 지원 버전으로 일반화하지 않는다. 코드 단언이 작동하도록 Python의 최적화 옵션을 끈다.
- 완성 교재는 Java와 Spring Boot를 중심으로 한다. Kotlin은 동일한 기능을 구현할 때 예외 처리, null 처리, 코루틴 취소, 트랜잭션 경계가 달라지는 부분에 쓴다. 한 언어의 전체 코드를 기계적으로 두 번 반복하지 않는다.
- 아래 코드의 파일명을 그대로 사용한다. Java와 PostgreSQL을 위한 두 파일은 같은 폴더에 둔다. Python 예제는 안내된 준비물만 갖추면 각자 독립 실행할 수 있게 구성한다. 모든 출력은 환경 안내와 경고를 제외한 핵심 결과 기준이다.

**실습 파일을 찾는 빠른 길**

| 먼저 확인하고 싶은 것 | 이 문서에서 꺼낼 파일 | 준비물 |
|---|---|---|
| 숫자로 보는 부하와 오류 예산 | 4절 `estimates.py` | Python |
| 응답 유실, 동시 요청, 복구본 비교 | 5절 `DesignProbe.java`와 `pg_lab.py` | Java, PostgreSQL, pgJDBC, Python |
| 해제 명령을 다시 보내도 되는 조건 | 6절 `lock_model.py` | Python |
| 반경 검색과 캐시의 버전 역전 | 7절 `nearby.py`와 `cache_lab.py` | Python, 캐시 실험만 Redis 필요 |
| 재발행과 재독이 동시에 일어나는 경우 | 8절 `relay.py` | SQLite를 포함하는 Python |
| 지역별 처리 순서와 거절 수 | 9절 `pressure.py` | Python |

외부 서비스나 추가 설치 없이 첫 결과를 보고 싶은 독자에게는 Python이 준비된 경우 4절 계산기 또는 6절 상태 모델부터 안내한다. 에이전트는 실제 파일로 추출한 예제와 본문 코드를 비교하고 하나가 수정되면 다른 쪽도 갱신한다.
- 금융·요금·개인정보·장치 정책에 대해 확인하지 않은 법률이나 실제 사업자의 책임 범위를 사실처럼 쓰지 않는다. 교육용 설계 가정과 실제 도입 전에 검토할 사안을 구분한다.

## 3. 전체 학습 지도 · 15부 60장

각 행이 하나의 장이다. 오른쪽 칸은 독자가 본문을 읽고 직접 남길 결과다. 목차에 키워드를 올리는 것만으로 다룬 것으로 간주하지 않는다.

### 1부 · 무엇을 설계하는가

| 장 | 질문 | 독자가 완성할 결과 |
|---|---|---|
| 00 | 응답이 없는데 다시 눌러도 될까? | 1절의 사건을 DB 커밋 전·후로 나눠 예측하고 B01의 결과와 비교한다. 사용자 화면과 서버가 아는 사실을 분리한다. |
| 01 | 시스템 설계를 어디서 시작할까? | 사용자·운영자·외부 기관의 목표, 기능과 품질 요구, 범위 밖 항목, 결정이 필요한 질문을 한 장으로 작성한다. |
| 02 | 누가 사실을 최종 판정할까? | 인증, 대여, 장치, 지급, 조회 모델별로 데이터 원본과 변경 권한을 표시한다. 서비스 책임과 배포 단위를 나눈다. |
| 03 | 원통과 화살표는 무엇을 뜻할까? | C4의 시스템 맥락·컨테이너·컴포넌트 관점, 요청 순서, 상태 전이, 배포 그림을 같은 서비스로 비교한다. C4의 컨테이너와 Docker 용어 차이를 설명한다. |

### 2부 · 감으로 서버를 고르지 않는 법

| 장 | 질문 | 독자가 완성할 결과 |
|---|---|---|
| 04 | 이용자가 15만 명이면 초당 요청은 몇 건일까? | DAU, 세션, 동시 사용자, 동시 처리 요청, 평균·최대 RPS, TPS, 읽기·쓰기 비율을 구분하고 A01을 계산한다. |
| 05 | 저장 공간과 네트워크는 얼마나 필요할까? | 직렬화 크기, 압축, 보존 기간, 복제, 인덱스, 백업, 트래픽 방향까지 반영한 계산표를 작성한다. |
| 06 | 평균 지연이 20ms면 연결은 몇 개 필요할까? | Little의 법칙을 적용할 안정 상태와 관측 구간을 명시한다. 대기 시간, 연결 점유 시간, 처리율, 풀 상한과 병목을 분리한다. |
| 07 | 99.9%를 실제 사용자 경험으로 어떻게 정의할까? | SLI, SLO, SLA, 오류 예산, p50·p95·p99, 분모와 제외 조건을 정한다. 중복된 나쁜 요청을 한 번만 센다. |

### 3부 · API와 업무 상태의 계약

| 장 | 질문 | 독자가 완성할 결과 |
|---|---|---|
| 08 | 대여를 누른 순간 앱에 무엇을 돌려줄까? | REST의 자원·작업 모델, 상태 코드, 헤더, 오류 본문, 요청·응답 예, 결과 조회 경로를 OpenAPI로 작성한다. |
| 09 | 같은 요청을 어떻게 알아볼까? | 요청 키의 주체·작업·유효 기간, 본문 비교, 진행 중·완료·충돌 처리, 키 만료 후 대사를 B의 실험과 연결한다. |
| 10 | 대여 상태를 한 단어로 표현할 수 있을까? | 배정, 장치, 대여, 반납, 정산의 독립 전이와 허용·금지 조건을 정한다. 저장할 상태와 계산할 상태를 나눈다. |
| 11 | 언제 응답을 기다리고 언제 나중에 처리할까? | HTTP, gRPC, 이벤트, 정기 동기화의 지연·결합·오류 대응을 비교한다. 호출 사슬의 총 시간과 사용자에게 반환할 시점을 표시한다. |

### 4부 · 한 요청의 이동과 실행 자원

| 장 | 질문 | 독자가 완성할 결과 |
|---|---|---|
| 12 | 주소를 입력한 뒤 어떤 시스템을 지나갈까? | DNS, 연결과 TLS, CDN, 프록시, 로드 밸런서, 게이트웨이, 애플리케이션의 책임을 나눈다. 콜드 연결과 재사용 연결의 시간을 구분한다. |
| 13 | 서버를 한 대 더 붙이면 무엇이 달라질까? | 수직·수평 확장, 상태 없는 처리, 세션 저장, 고정 라우팅, L4·L7 분산, 준비 상태 검사와 연결 종료 절차를 비교한다. |
| 14 | CPU가 남는데 왜 응답이 느려질까? | 스레드·가상 스레드·이벤트 루프, HTTP 연결 풀, DB 풀과 대기열을 추적한다. 동시성을 늘렸을 때 병목이 어디로 이동하는지 측정한다. |
| 15 | 백엔드 세 곳의 결과를 합쳐도 빠를까? | 순차·동시 호출의 임계 경로, 느린 한 곳의 영향, N+1과 일괄 조회, 일부 결과 허용, 의존 관계와 꼬리 지연을 비교한다. |

### 5부 · 데이터를 저장하고 함께 바꾸는 법

| 장 | 질문 | 독자가 완성할 결과 |
|---|---|---|
| 16 | 모든 데이터를 같은 DB에 넣어도 될까? | 주요 조회부터 쓰고 관계형·키값·문서·와이드 컬럼·객체 저장소·검색 인덱스의 선택 근거를 정한다. 원본과 재구성 가능한 복사본을 나눈다. |
| 17 | 마지막 한 대는 누구에게 배정될까? | 조건부 UPDATE, 고유 제약, 비관적·낙관적 잠금과 격리 수준을 비교한다. 서로 다른 두 연결이 동시에 보낸 요청의 실제 결정을 조회한다. |
| 18 | 데이터가 늘어도 같은 응답 시간을 지킬 수 있을까? | 복합 인덱스, 조회 계획, 정렬, 커서와 오프셋 페이지네이션을 비교한다. 같은 시각·동시 삽입·삭제의 누락과 중복을 검사한다. |
| 19 | 테이블 분할과 샤딩은 언제 필요할까? | 파티셔닝, 샤딩, 복제의 목적을 구분한다. 지역·해시·범위·디렉터리·일관 해싱을 비교하고 쏠림·키 이동·교차 샤드 비용을 계산한다. |

### 6부 · 분산 시스템의 시간과 정합성

| 장 | 질문 | 독자가 완성할 결과 |
|---|---|---|
| 20 | 두 서버의 기록 중 무엇이 먼저였을까? | 벽시계·단조 시계, DB 시간, 인과관계, 논리 시계, 업무 버전, 만료 기준을 구분한다. 장치 시각과 서버 시각이 어긋난 예를 푼다. |
| 21 | 저장 직후 내 화면에 옛값이 뜨는 이유는 무엇일까? | 선형화 가능성, 직렬 가능성, 최종 일관성, 자신의 쓰기 읽기, 단조 읽기를 관측 가능한 이력으로 비교한다. |
| 22 | 네트워크가 갈라지면 어떤 요청을 계속 받아야 할까? | CAP의 일관성과 가용성이 뜻하는 범위를 확인한다. 분할 시 지도·승인·지급 정책을 다르게 정하고 정상 시 지연 비용도 비교한다. |
| 23 | 리더를 두 대가 자처하면 누가 쓸 수 있을까? | 동기·비동기 복제, 다수결·정족수, 리더 선출, Raft의 임기·로그·커밋, 이전 소유자의 쓰기 차단을 작은 반례로 설명한다. |

### 7부 · 오래된 조회와 지도 검색

| 장 | 질문 | 독자가 완성할 결과 |
|---|---|---|
| 24 | 무엇을 얼마나 오래 캐시할까? | 브라우저·CDN·로컬 캐시·Redis를 비교한다. 조회 범위, 권한, 무효화, 음수 캐싱, 쏠림, 동시 만료, 요청 합치기를 처리한다. |
| 25 | 캐시를 지웠는데 어떻게 옛값이 돌아올까? | 늦은 저장, 삭제 알림 유실, 키 전체 유실을 D에서 재현한다. 버전 비교가 유효한 조건과 원본 재구축 절차를 제시한다. |
| 26 | 주변 500m 안의 대여소를 어떻게 찾을까? | 좌표 순서, 좌표계, 거리 단위, 사각형 후보와 정확한 거리 판정, 공간 인덱스, 영역·타일 질의와 결과 정렬을 비교한다. |
| 27 | 지도에 자전거가 한 대라고 표시해도 될까? | 원천 API의 수집 시각, 갱신 실패, 빈 응답, 부분 장애, 오래됨 표시와 최종 승인 검사를 분리한다. 지도 이동 중 늦게 도착한 응답도 처리한다. |

### 8부 · 원본 변경을 다른 시스템으로 전한다

| 장 | 질문 | 독자가 완성할 결과 |
|---|---|---|
| 28 | 일 처리와 사건 알림을 같은 통로로 보내도 될까? | 작업 큐, Pub/Sub, 재생 가능한 로그, 폴링, DB 작업표를 유실·중복·지연·순서·역압 기준으로 비교한다. |
| 29 | DB에는 반납됐는데 왜 보상이 없을까? | 이중 쓰기 실패 지점을 그리고 Outbox, 폴링과 CDC, 중계기 재시작, 미전송 대사를 E와 연결한다. |
| 30 | 이벤트 ID가 다른데 왜 같은 지급일까? | 수신 이력과 지급 고유 키, 충돌, DLQ 또는 DLT, 재투입, 멱등 소비, 외부 부작용의 보장 범위를 증명한다. |
| 31 | 통계를 다시 만들면 과거 보상도 다시 나갈까? | CQRS, 이벤트 소싱, 변경 스트림과 조회 모델을 구분한다. 스키마 진화, 재생 전용 경로, 격리된 재구축과 합계 비교를 설계한다. |

### 9부 · 장치와 여러 서비스가 참여하는 업무

| 장 | 질문 | 독자가 완성할 결과 |
|---|---|---|
| 32 | 소프트웨어의 성공은 현장의 성공을 뜻할까? | 명령 접수·전송·장치 수신·실제 동작·확인 기록을 구분하고 C의 시나리오를 상태도로 옮긴다. |
| 33 | 시간이 끝났으니 다음 사람에게 넘겨도 될까? | 임대 시간, 하트비트, 소유권, 이전 세대 거절, 확인 지연, 재기동, 수동 조사 절차를 비교한다. |
| 34 | 일부 서비스만 성공했을 때 어떻게 되돌릴까? | 로컬 트랜잭션, 2PC, 오케스트레이션·코레오그래피 Saga, 보상 동작을 비교한다. 이미 일어난 물리 동작과 보정 원장을 다룬다. |
| 35 | 매분 실행하는 작업을 여러 Pod가 수행해도 될까? | 스케줄러 소유권, 작업 주기 키, 중복 실행·놓친 주기, 재개 위치, 일괄 처리와 재시도 비용을 확인한다. |

### 10부 · 과부하와 장애 전파를 막는다

| 장 | 질문 | 독자가 완성할 결과 |
|---|---|---|
| 36 | 2초 안에 답하려면 각 호출에 얼마를 줄까? | 전체 마감 시각에서 연결, 처리, 재시도 대기와 응답 여유를 배분한다. 취소와 타임아웃 후 이미 시작된 작업도 검사한다. |
| 37 | 재시도하면 복구가 더 느려질 수 있을까? | 재시도 가능한 실패와 결과 미확정을 구분한다. 횟수 상한, 지수형 대기, 지터, 서킷 브레이커, 시험 요청과 복구 조건을 제시한다. |
| 38 | 한 지역이 몰려도 다른 지역을 보호할 수 있을까? | 지역별 제한, token bucket·슬라이딩 윈도, 공정 배분, 자원 분리, 공유 자원 한계와 비용을 F에서 비교한다. |
| 39 | 대기열을 늘리면 요청이 모두 살아남을까? | 유입률·완료율, 최대 길이·나이, 역압, 조기 거절과 우선순위, 장애 시 기능 축소, 복구 후 따라잡는 시간을 계산한다. |

### 11부 · 기능별 설계가 달라지는 지점

| 장 | 질문 | 독자가 완성할 결과 |
|---|---|---|
| 40 | 지도를 갱신할 때 연결을 계속 열어 둘까? | 폴링·롱 폴링·SSE·WebSocket의 연결 수, 양방향성, 재접속, 누락 보충, 느린 클라이언트와 토큰 만료를 비교한다. |
| 41 | 알림을 한 번 보냈다는 기준은 무엇일까? | 서비스 저장, 발송사 접수, 단말 도달, 읽음 상태를 구분한다. 다중 기기, 오프라인, 순서, 알림 설정과 재전송을 다룬다. |
| 42 | 고장 신고 사진을 어떻게 보관할까? | 직접 업로드, 제한된 업로드 URL, 메타데이터, 검증·처리 대기, 썸네일, 접근 권한, 미완료·고아 파일 정리 절차를 설계한다. |
| 43 | 검색·피드·순위를 원본에서 매번 계산할까? | 역색인, 읽을 때·쓸 때 분배, 인기 대상 쏠림, 집계 창과 지연 입력, 검색 색인 재구축과 원본 반영 지연을 비교한다. |

### 12부 · 운영에서 무엇으로 증명할까

| 장 | 질문 | 독자가 완성할 결과 |
|---|---|---|
| 44 | 오류가 적은데 왜 이용자는 대여를 못 할까? | 로그·지표·트레이스와 대여 업무 대사를 연결한다. 지연 분포, 포화, 누락, 결과 미확정 시간과 오류 예산 경보를 만든다. |
| 45 | 인증을 통과하면 다른 지역의 자원도 볼 수 있을까? | 인증과 객체 단위 인가, 지역 경계, 운영자 위임, 로그 최소화, 접근 감사, 비밀 관리와 보존 정책을 검증한다. |
| 46 | 평소에는 되는데 행사 날에만 실패하는 이유는 무엇일까? | 개방형·폐쇄형 부하 모델, 급증·지속·한계 시험, 테스트 발생기 포화, 워밍업, 부분 장애와 반복 가능한 실험을 설계한다. |
| 47 | 복구된 DB에 대여 내역이 빠져 있다면 어떻게 할까? | 복제와 백업, RPO·RTO, 시점 복구, 지역 전환, 재동기화, 이전 기록과 실제 장치의 차이를 G에서 확인한다. |

### 13부 · 배포와 시스템의 변화

| 장 | 질문 | 독자가 완성할 결과 |
|---|---|---|
| 48 | 모듈을 언제 독립 서비스로 분리할까? | 모듈형 모놀리스, 서비스 분리, 도메인별·지역별 배치의 변경 빈도, 데이터 소유권, 배포 독립성과 비용을 비교한다. |
| 49 | 서버를 자동으로 늘려도 DB는 왜 더 느려질까? | 프로세스·컨테이너·Pod·노드·가용 영역, HPA 지표, 연결 상한, 준비 시간, 종료 중 요청과 배포 여유를 계산한다. |
| 50 | 서비스를 멈추지 않고 데이터 형식을 바꿀 수 있을까? | 확장·이행·축소, 재처리 가능한 백필, 신·구 버전 공존, 그림자 읽기, 점진적 전환, 실패 시 복귀와 불가역 구간을 설계한다. |
| 51 | 장애 한 번을 줄이는 데 얼마를 쓸 수 있을까? | 컴퓨팅·저장·전송·로그·복구 훈련·운영 인력의 비용 모델과 단위당 비용을 만들고 대안 간 손익 조건을 제시한다. |

### 14부 · 조건이 바뀌는 설계 문제

| 장 | 질문 | 독자가 완성할 결과 |
|---|---|---|
| 52 | 짧은 URL에 만료와 즉시 차단을 넣으면 무엇이 바뀔까? | 식별자 생성, 고유성, 리다이렉트 캐시, 접근 통계와 차단 전파의 충돌을 해결한다. |
| 53 | 마지막 좌석을 확보한 뒤 결제 응답이 사라졌다면? | 임시 확보와 최종 예약, 결제 결과 미확정, 취소·환불, 인기 이벤트 입장 제한을 구분한다. |
| 54 | 채팅과 뉴스 피드에서 순서의 의미가 같을까? | 방별 순서, 재접속 커서, 안 읽은 수, 구독 관계 변경, 대량 배포와 유명 계정의 쏠림을 비교한다. |
| 55 | 실시간 위치, 사진, 알림이 동시에 몰리면 무엇부터 줄일까? | 위치 수집·조회, 업로드·변환, 대량 알림 세 설계를 각각 완성한다. 중요도에 따른 기능 축소와 지역별 격리를 판단한다. |

### 15부 · 돌멩이 서비스 통합 프로젝트와 설계 리뷰

| 장 | 질문 | 독자가 완성할 결과 |
|---|---|---|
| 56 | 처음 출시할 때 꼭 있어야 할 구성은 무엇일까? | 가정과 비기능 요구, 업무 경계, 최소 구조, 초기 용량, 단순한 대안과 채택 기준을 문서화한다. |
| 57 | 한 대여가 끝날 때까지 어떤 증거가 연결될까? | 지도·확보·장치·반납·보상·통계·알림을 실행하고 실제 기록을 연결한다. |
| 58 | 복구 훈련에서 설계의 어느 가정이 깨졌을까? | 응답 유실, 중복과 역전, 장치 불명, 지역 급증, 오래된 복구본을 주입한다. 사용자 영향과 대사 결과를 남긴다. |
| 59 | 설계 리뷰에서 어떤 선택을 끝까지 설명할 수 있을까? | 설계 결정문, 45분 면접 답변, 반대 의견, 조건 변경 후 수정안, 운영 인수 문서와 후속 실험을 완성한다. |

### 독자가 바로 고를 수 있는 경로

- **기초를 빠르게 잇는 경로**는 00~04 → 08~10 → 17 → 24~25 → 29~30 → 32 → 44 → 56~57장이다.
- **실무 설계 검토 경로**는 01~07 → 11~19 → 26~27 → 35~39 → 45~51 → 58장이다.
- **정합성과 장애 복구 경로**는 09 → 17 → 20~23 → 25 → 28~34 → 44 → 47 → 58장이다.
- **면접 경로**는 01 → 04~07 → 13 → 19 → 22 → 37~39 → 52~55 → 59장이다. 단축 경로에서도 가정·숫자·실패와 복구를 빠뜨리지 않는다.

이후 실습은 해당 개념이 처음 등장한 본문에서 안내하고 심화 장에서 다시 다룬다. 부록을 읽어야만 본문의 결론을 이해할 수 있는 구성을 피한다.

## 4. 실습 A · ‘사용자가 많다’를 설계에 쓸 수 있는 숫자로 바꾼다

### 4.1 반드시 가정표부터 만든다

다음은 가상의 하루다. 서로 다른 측정 구간의 수치를 임의로 조합하지 않는다.

| 입력 | 가정 | 뜻 |
|---|---:|---|
| 하루 이용자 | 150,000명 | 하루에 서비스를 이용한 서로 다른 사용자 수 |
| 한 명의 하루 평균 세션 | 2회 | 하루 전체를 추정할 때만 사용한다. |
| 한 세션의 평균 지도 조회 | 6회 | 지도 이동과 갱신을 합친 값이다. |
| 출근 시간대 지도를 열어 둔 사용자 | 18,000명 | 짧은 혼잡 구간을 따로 관찰했다고 가정한다. |
| 혼잡 구간 1인당 조회 | 6초에 1회 | 같은 순간에 모두 갱신하는지, 시간상 분산되는지 구분한다. |
| 지도 한 응답의 전송 본문 | 12,000바이트 | 압축을 거친 본문이라고 가정한다. 헤더와 연결 비용은 제외한다. |
| 캐시 적중률 | 95%, 80%, 0% | 요청 단위이며 미스 한 건마다 원본을 한 번 읽는 단순 모델이다. |
| 혼잡 시간대 대여 요청 | 초당 30건 | 지도 조회와 별도이다. 각 요청은 DB 연결을 평균 50ms 점유한다. |
| 지도 원본 조회의 연결 점유 | 평균 20ms | 연결을 빌리기 전 대기 시간은 포함하지 않는다. |
| 반납 사건 | 일 90,000건, 건당 800바이트 | 하루에 발생한 정상 반납 사건만 계산한다. 중복·재시도는 별도다. |

**첫 번째 함정은 평균과 혼잡 구간이다.** 15만 × 2 × 6 = 하루 180만 건이다. 하루 86,400초로 나누면 초당 약 20.83건이다. 그런데 18,000명이 6초마다 한 번씩 조회하면 혼잡 구간에는 평균 초당 3,000건이다. 하루 평균의 144배다. 이 속도를 하루 내내 유지한다고 가정하면 처음 정의한 하루 요청 수와 모순된다. 3,000건/초가 60초 이어지면 하루 전체 조회의 10%가 그 1분에 들어온다.

**두 번째 함정은 동시성이다.** 18,000명이 지도 화면을 보고 있다고 DB 연결 18,000개가 필요한 것은 아니다. 초당 150번의 원본 조회가 평균 0.020초씩 연결을 점유하면 그 구간에서 지도가 사용하는 평균 연결은 3개다. 대여는 30 × 0.050 = 1.5개다. 이때 평균 4.5개는 부하를 이해하는 수치다. 이를 반올림해 풀 크기를 5로 확정하면 어떤 대기열이 생기는지 측정해야 한다.

### 4.2 계산과 단언을 함께 제공한다

`estimates.py`에 저장하고 `python3 estimates.py`로 실행한다.

```python
from fractions import Fraction as F

views = 150_000 * 2 * 6
average = F(views, 86_400)
peak = F(18_000, 6)
bytes_per_second = peak * 12_000
db = [peak * (1 - h) for h in (F(95,100), F(80,100), F(0))]
assert (views, average, peak) == (1_800_000, F(125,6), 3_000)
assert bytes_per_second == 36_000_000 and db == [150,600,3000]
print(f"map daily={views} avg={float(average):.2f}/s peak={peak}/s")
print(f"payload={bytes_per_second//1_000_000} MB/s db={list(map(int,db))}/s")

pool_demand = db[0]*F(20,1000) + 30*F(50,1000)
pod_limit = (200 - 32 - 24)//12
steady = pod_limit-2
assert pool_demand == F(9,2) and steady == 10
print(f"mean_busy={float(pool_demand):.1f} total_pods={pod_limit} steady_pods={steady}")

copies = 3
bytes_30d = 90_000 * 800 * 30
assert bytes_30d == 2_160_000_000
print(f"events={bytes_30d} bytes replicated={copies*bytes_30d} bytes")

eligible = 100_000
bad = 40 + 80 - 15
allowed = eligible // 1000
success = F(eligible-bad, eligible)
assert bad == 105 and success == F(99895,100000) and bad > allowed
print(f"good={float(success*100):.3f}% bad={bad} budget={allowed} excess={bad-allowed}")
```

```text
map daily=1800000 avg=20.83/s peak=3000/s
payload=36 MB/s db=[150, 600, 3000]/s
mean_busy=4.5 total_pods=12 steady_pods=10
events=2160000000 bytes replicated=6480000000 bytes
good=99.895% bad=105 budget=100 excess=5
```

### 4.3 계산을 결정으로 연결하는 방법

| 질문 | 계산 결과 | 추가 확인할 조건 |
|---|---|---|
| 지도 응답을 내보내는 데 필요한 대역폭은? | 초당 36MB, 십진 단위 약 288Mbit/s다. | 압축률, 헤더, 응답 크기 분포, 전송 구간, 캐시 위치와 재전송 |
| 적중률이 95%에서 80%가 되면? | DB 유입이 150건/초에서 600건/초로 4배가 된다. | 미스당 쿼리 수, 중복 조회 합치기, 느려진 DB에서의 점유 시간 |
| 캐시가 전부 사라지면? | 단순 모델에서 원본은 3,000건/초를 받는다. | 제한, 단계적 재구축, 오래된 조회 허용 한도, 승인 경로 보호 |
| DB 연결 상한이 200이고 32개를 확보해 두며 다른 서비스가 24개를 쓰면? | 남은 144개로 Pod당 상한 12개인 풀을 최대 12개 둔다. 배포 때 2개가 더 필요하면 평시 상한은 10개다. | 종료 중인 Pod, 추가 워커, 여러 데이터 소스, 여분 연결, 최대와 실제 사용량 |
| 반납 사건을 30일 보관하면? | 원본 2.16GB, 세 복사본을 두면 단순 합계 6.48GB다. | 압축·색인·헤더·내부 로그·백업·복구 중 임시 공간을 구분한다. |

여기서 연결 상한 200 등은 용량 연습의 입력이다. 5절의 임시 PostgreSQL 인스턴스 설정과 구분한다. Little의 법칙은 같은 경계에서 장기 평균 처리율과 평균 체류 시간을 연결한다. 처리 중인 연결 수를 구할 때에는 연결을 점유한 시간을, 대기까지 포함한 시스템 내 요청 수를 구할 때에는 전체 체류 시간을 사용한다. 부하가 계속 누적되는 구간에서 안정 상태 계산을 그대로 적용하지 않는다.

### 4.4 오류 예산 한 문제를 끝까지 푼다

한 관측 구간에서 유효한 지도 조회 100,000건 중 실패한 요청 40건, 500ms를 초과한 요청 80건, 두 조건에 모두 속한 요청 15건이라고 가정한다. 목표는 **성공하면서 500ms 안에 끝난 요청이 99.9% 이상**이다. 요청별 지표라서 동일한 요청이 두 번 실패로 집계되지 않게 한다.

- 나쁜 요청 수는 40 + 80 − 15 = 105건이다.
- 좋은 요청은 99,895건이다. 실제 계산값은 99.895%다.
- 허용치는 100건이다. 이미 5건을 초과했다. 반올림해서 99.9%라고 표시하면 위반을 놓칠 수 있다.
- 이 수치는 시간 기반 가용성의 중단 시간과 다르다. 규칙에 따라 정상 거절한 대여, 사용자 취소, 재시도와 결과 미확정 상태를 어떤 분모에 넣을지 별도로 정한다.

추가로 지도 데이터의 오래됨, 대여 요청의 최초 결정 시간, 잠금 확인 대기 시간, 지급까지 걸린 시간을 별도 지표로 만든다. 대여가 확정되지 않은 채 반환한 HTTP 202를 실제 대여 성공률에 곧바로 더하지 않는다.

| ID | 실험 | 판정 기준 |
|---|---|---|
| A01 | 하루 평균과 혼잡 구간을 각각 추정한다. | 20.83과 3,000의 계산 근거와 단위를 말할 수 있다. 갱신이 한꺼번에 시작되는 변형도 제시한다. |
| A02 | 적중률을 95%, 80%, 0%로 바꾼다. | 150, 600, 3,000건/초를 구하고 미스가 원본 요청으로 증폭되는 조건을 설명한다. |
| A03 | 평균 연결 점유량과 풀 상한을 계산한다. | 평균 4.5개, 조건부 평시 상한 10개 Pod의 의미가 다름을 설명하고 풀 대기 분포를 측정한다. |
| A04 | 응답 바이트, 저장 기간과 복제 수를 바꾼다. | 십진 GB와 GiB, byte와 bit, 저장량과 초당 전송량을 구분한다. |
| A05 | 실패와 지연이 겹치는 SLO를 계산한다. | 중복을 제외한 초과 5건을 구하고 시간 기반 예산과 구분한다. |
| A06 | 실제 허용된 로컬 환경에 부하를 단계적으로 늘린다. | 목표 유입과 실제 유입, 누락된 전송, 성공 처리량, 지연·포화와 최초 병목을 기록한다. 계산기 결과를 측정치로 사용하지 않는다. |

## 5. 실습 B · 응답을 잃은 요청과 마지막 한 대

### 5.1 두 가지 설계 문제를 먼저 분리한다

| 상황 | 같은 것 | 다른 것 | 필요한 보호 |
|---|---|---|---|
| U1이 K1으로 다시 시도한다. | 업무와 요청 키 | 전송 시도 | 저장된 최초 요청 결과를 찾아 돌려준다. |
| U1이 K1을 B18에 다시 쓴다. | 요청 키 | 대상 자전거 | 최초 업무 입력과 다르면 충돌로 처리한다. |
| U1과 U2가 같은 B17을 원한다. | 자전거 | 사용자와 의도 | 현재 확보 가능한 한 건만 원자적으로 바꾼다. |
| A와 B의 U1이 각각 K1으로 B17을 원한다. | 표시되는 문자 | 지역과 실제 자원 | 각 지역의 원본과 권한 범위를 따로 확인한다. |

요청 키 하나만으로는 서로 다른 두 사람이 같은 자전거를 확보하는 일을 방지할 수 없다. 자전거를 조건부로 갱신하는 코드만 있으면 최초 성공한 사용자가 재시도했을 때 자기 요청이 거절된 것처럼 보일 수 있다. **반복 요청인지 판단하는 저장소와 자원이 아직 비어 있는지 판단하는 조건을 함께 둔다.**

```sql
UPDATE bikes
   SET held = ?, v = v + 1
 WHERE t = ? AND bike = ? AND held IS NULL;
```

영향받은 행이 1개일 때만 발송할 명령을 같은 DB 트랜잭션에 저장한다. 기준 데이터에 모든 요청 대상이 미리 있으므로 이 실험에서 0행은 이미 확보된 경우다. 운영 API에서는 존재하지 않음, 잘못된 지역, 점검 중, 이미 사용 중, 권한 부족, 버전 충돌을 적절히 분류한다. 무권한 호출에 자원의 존재를 불필요하게 노출하지 않는다.

### 5.2 완성 교재에서 구현할 API 계약

| 작업 | 요청과 판정 | 성공과 실패에 대한 예시 |
|---|---|---|
| 대여 의사 접수 | `POST /v1/ride-intents`, 인증으로 확인한 주체·지역, `Idempotency-Key`, 자전거 ID | 확보 후 202와 R1, 처리 상태 조회 주소를 반환한다. 미확정인 장치 결과를 완료로 표시하지 않는다. |
| 같은 요청 재시도 | 같은 지역·사용자·작업·키로 의미가 같은 입력을 보낸다. | 최초 결정과 R1을 재사용한다. 현재의 최신 상태는 결과 조회로 확인한다. |
| 키 재사용 충돌 | 유효한 같은 키로 자전거를 바꾼다. | 예제 정책상 422와 원인 코드를 반환한다. |
| 다른 요청의 경쟁 | 다른 요청이 이미 B17을 확보했다. | 예제 정책상 409와 이미 확보된 상태임을 반환한다. |
| 진행 상황 조회 | `GET /v1/ride-intents/{id}`, 매번 객체 권한 확인 | 현재 상태, 확인 시각, 사용자가 할 수 있는 후속 작업을 응답한다. |
| 장치 확인 수신 | 내부 연동 경로로 장치 ID·명령 ID·세대와 검증 가능한 결과를 받는다. | 현재 유효한 명령의 결과만 반영하고 중복 응답은 재사용한다. |

상태 코드 조합과 키 유효 기간은 서비스 계약이다. HTTP 표준이 위의 모든 업무 결정을 고정한다고 쓰지 않는다. 운영형 예제에서는 요청 본문에 들어온 사용자·지역 정보를 그대로 신뢰하지 않는다. 추적 ID는 한 시도, 요청 키는 한 의도, 대여 ID는 한 업무를 연결한다. 오류 응답은 RFC 9457 형식을 참고해 작성한다.

### 5.3 실험에서 실제로 만드는 것

1. 임시 PostgreSQL을 로컬에서 시작한다. 처음에 A 지역 B17~B20과 B 지역 B17은 모두 비어 있고 버전은 7이다.
2. Java HTTP 서버를 임시 포트에 띄우고 실제 HTTP 클라이언트로 대여 요청을 전송한다. 첫 요청은 커밋 직후 HTTP 응답 헤더를 보내지 않고 닫는다.
3. 같은 요청을 다시 보낸 뒤 키 충돌, 다른 사용자 요청과 B 지역 요청을 확인한다.
4. 두 요청이 서로 다른 DB 연결을 연 뒤 시작점에서 만나게 한다. 서로 다른 의도의 경쟁과 같은 의도의 중복을 나눠 시험한다.
5. 자전거 행을 변경한 다음 Outbox를 쓰기 전에 의도적으로 롤백한다. 새 DB 연결에서 행 수와 테이블 간 관계를 대조한다.
6. DB를 완전히 종료한 시점의 전체 데이터 디렉터리를 따로 복사한다. 원본에 한 건을 추가한 뒤 이전 복사본을 별도로 기동한다. 복구 비교는 10절로 이어진다.

실행에 필요한 것은 Java 21, Python 3, PostgreSQL 17 계열의 `initdb`·`pg_ctl`·`postgres`, [공식 pgJDBC 드라이버](https://jdbc.postgresql.org/download/)다. Linux와 macOS의 일반 사용자 계정을 기준으로 한다. 이 실습은 임시 클러스터를 직접 만든다. 기존 DB 연결 주소를 요구하지 않는다. PostgreSQL을 root로 실행하지 않는다.

실습용 서버는 `127.0.0.1`에서만 뜬다. 공백으로 나눈 고정 입력의 지역·사용자·실패 지시어는 테스트용이다. 실제 로그인, 권한 검사, 장치 전송, 상태 조회 API를 구현한 코드로 설명하지 않는다. 실서비스 API에 실패 주입용 필드를 공개하지 않는다.

### 5.4 Java 코드 읽는 순서

처음에는 `initial`에서 보낸 요청과 `verify`가 확인하는 결과만 읽는다. 다음에 `claim`의 요청 키 선점, 자전거 행 변경, Outbox 삽입, 커밋을 찾는다. 마지막으로 `handle`에서 커밋과 응답 사이를 끊는 위치를 살펴본다.

긴 코드를 읽기 전에는 네 줄을 따라가며 확인한다.

| 코드 위치 | 읽으면서 던질 질문 |
|---|---|
| `INSERT INTO intents ... ON CONFLICT` | 이 사용자가 같은 의도로 이미 신청했는가? |
| `UPDATE bikes ... AND held IS NULL` | 다른 사람이 먼저 확보하지 않았는가? |
| `INSERT INTO outbox`와 `c.commit()` | 확보와 발송할 명령을 함께 남겼는가? |
| `committed.countDown()` 뒤의 반환 | 저장됐지만 앱이 응답을 받지 못하는 순간이 어디인가? |

**DesignProbe.java**

```java
import com.sun.net.httpserver.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

public class DesignProbe {
    record Result(int code, String value) {}
    static String dbUrl;
    static URI endpoint;
    static final HttpClient client = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1).build();
    static final CyclicBarrier pair = new CyclicBarrier(2);
    static final CountDownLatch committed = new CountDownLatch(1);

    static void check(boolean ok) {
        if (!ok) throw new AssertionError("unexpected result");
    }
    static Connection open() throws SQLException {
        return DriverManager.getConnection(dbUrl, "lab07", System.getenv("LAB07_PASSWORD"));
    }
    static PreparedStatement sql(Connection c, String q, Object... args) throws SQLException {
        var s = c.prepareStatement(q);
        for (int i=0; i<args.length; i++) s.setObject(i+1, args[i]);
        return s;
    }
    static int write(Connection c, String q, Object... args) throws SQLException {
        try (var s = sql(c, q, args)) { return s.executeUpdate(); }
    }
    static int count(Connection c, String q) throws SQLException {
        try (var s = c.createStatement(); var rs = s.executeQuery(q)) {
            rs.next();
            return rs.getInt(1);
        }
    }
    static void init() throws SQLException {
        try (var c = open()) {
            write(c, """
                CREATE TABLE intents(
                  t text, u text, k text, bike text NOT NULL,
                  id bigint GENERATED ALWAYS AS IDENTITY,
                  decision text NOT NULL DEFAULT 'NEW',
                  PRIMARY KEY(t,u,k), UNIQUE(t,id))
                """);
            write(c, """
                CREATE TABLE bikes(
                  t text, bike text, v bigint NOT NULL DEFAULT 7, held bigint,
                  PRIMARY KEY(t,bike), UNIQUE(t,held),
                  FOREIGN KEY(t,held) REFERENCES intents(t,id))
                """);
            write(c, """
                CREATE TABLE outbox(
                  t text, id bigint, action text, PRIMARY KEY(t,id,action),
                  FOREIGN KEY(t,id) REFERENCES intents(t,id))
                """);
            write(c, "INSERT INTO bikes(t,bike) VALUES " +
                    "('A','B17'),('A','B18'),('A','B19'),('A','B20'),('B','B17')");
        }
    }
    static Result claim(String t, String u, String k, String bike, String test)
            throws Exception {
        try (var c = open()) {
            c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            c.setAutoCommit(false);
            try {
                write(c, "SET LOCAL lock_timeout='5s'");
                if (test.equals("pair")) pair.await(8, TimeUnit.SECONDS);
                int created = write(c, """
                    INSERT INTO intents(t,u,k,bike) VALUES(?,?,?,?)
                    ON CONFLICT(t,u,k) DO NOTHING
                    """, t,u,k,bike);
                long id;
                String original, decision;
                try (var s = sql(c, """
                        SELECT id,bike,decision FROM intents WHERE t=? AND u=? AND k=?
                        """, t,u,k); var rs = s.executeQuery()) {
                    check(rs.next());
                    id = rs.getLong(1);
                    original = rs.getString(2);
                    decision = rs.getString(3);
                }
                if (!original.equals(bike)) {
                    c.rollback();
                    return new Result(422, "KEY_REUSED");
                }
                if (created == 1) {
                    int n = write(c, """
                        UPDATE bikes SET held=?, v=v+1
                        WHERE t=? AND bike=? AND held IS NULL
                        """, id,t,bike);
                    if (test.equals("fail")) {
                        check(n == 1);
                        c.rollback();
                        return new Result(503, "ROLLED_BACK");
                    }
                    decision = n == 1 ? "HELD" : "TAKEN";
                    if (n == 1) write(c,
                        "INSERT INTO outbox VALUES(?,?,'UNLOCK')", t,id);
                    write(c, "UPDATE intents SET decision=? WHERE t=? AND id=?",
                            decision,t,id);
                }
                check(Set.of("HELD","TAKEN").contains(decision));
                c.commit();
                return decision.equals("HELD")
                    ? new Result(202, "HELD R" + id) : new Result(409, "TAKEN");
            } catch (Exception | AssertionError ex) {
                c.rollback();
                throw ex;
            }
        }
    }
    static void handle(HttpExchange x) throws java.io.IOException {
        try (x) {
            if (!x.getRequestMethod().equals("POST")) {
                x.sendResponseHeaders(405, -1);
                return;
            }
            var fields = new String(x.getRequestBody().readNBytes(80),
                    StandardCharsets.UTF_8).split(" ", -1);
            if (fields.length != 5) {
                x.sendResponseHeaders(400, -1);
                return;
            }
            Result r;
            try {
                r = claim(fields[0], fields[1], fields[2], fields[3], fields[4]);
            } catch (Exception | AssertionError ex) {
                ex.printStackTrace();
                x.sendResponseHeaders(500, -1);
                return;
            }
            if (fields[4].equals("drop") && r.code == 202) {
                committed.countDown();
                return;
            }
            var bytes = r.value.getBytes(StandardCharsets.UTF_8);
            x.sendResponseHeaders(r.code, bytes.length);
            x.getResponseBody().write(bytes);
        }
    }
    static Result post(String body) throws Exception {
        var req = HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(18))
            .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        var res = client.send(req, HttpResponse.BodyHandlers.ofString());
        return new Result(res.statusCode(), res.body());
    }
    static List<Result> race(String l, String r) throws Exception {
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(() -> post(l + " pair"));
            var b = pool.submit(() -> post(r + " pair"));
            return List.of(a.get(22, TimeUnit.SECONDS), b.get(22, TimeUnit.SECONDS));
        }
    }
    static void initial() throws Exception {
        init();
        try {
            post("A U1 K1 B17 drop");
            throw new AssertionError("expected missing response");
        } catch (java.io.IOException expected) {
            check(committed.await(5,TimeUnit.SECONDS));
        }
        var replay = post("A U1 K1 B17 normal");
        var changed = post("A U1 K1 B18 normal");
        var other = post("A U2 K1 B17 normal");
        var tenant = post("B U1 K1 B17 normal");
        check(replay.equals(new Result(202, "HELD R1")) && changed.code == 422
                && other.code == 409 && tenant.code == 202);
        System.out.println("lost -> " + replay.value + ", mismatch=422, other=409, B=202");
        var diff = race("A U2 K2 B18","A U3 K2 B18");
        var codes = diff.stream().map(Result::code).sorted().toList();
        var same = race("A U4 K3 B19","A U4 K3 B19");
        check(codes.equals(List.of(202,409)));
        check(same.get(0).equals(same.get(1)) && same.get(0).code == 202);
        check(post("A U5 K4 B20 fail").code == 503);
        System.out.println("different=" + codes + ", same=one ID, rollback=503");
    }
    static void verify(String stage, int n) throws SQLException {
        try (var c = open()) {
            check(count(c, "SELECT count(*) FROM intents WHERE decision='HELD'") == n);
            check(count(c, "SELECT count(*) FROM intents WHERE decision='TAKEN'") == 2);
            check(count(c, "SELECT count(*) FROM intents") == n + 2);
            check(count(c, "SELECT count(*) FROM bikes WHERE held IS NOT NULL") == n);
            check(count(c, "SELECT count(*) FROM outbox") == n);
            check(count(c, """
                 SELECT count(*) FROM bikes b JOIN intents i ON (b.t=i.t AND b.held=i.id)
                 JOIN outbox o ON (o.t=i.t AND o.id=i.id)
                 WHERE b.bike=i.bike AND i.decision='HELD' AND o.action='UNLOCK' AND b.v=8
                 """) == n);
            int b20 = count(c, "SELECT count(*) FROM bikes WHERE t='A' AND bike='B20' AND held IS NOT NULL");
            check(b20 == n-4);
            System.out.println(stage + " held=" + n + " outbox=" + n + " B20=" + b20);
        }
    }
    public static void main(String[] args) throws Exception {
        String stage = args[0];
        int port = Integer.parseInt(args[1]);
        dbUrl = "jdbc:postgresql://127.0.0.1:" + port +
                "/postgres?connectTimeout=5&socketTimeout=15";
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1",0),16);
        var executor = Executors.newFixedThreadPool(4);
        server.setExecutor(executor);
        server.createContext("/holds", DesignProbe::handle);
        server.start();
        endpoint = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/holds");
        try {
            switch(stage) {
                case "initial" -> initial();
                case "later" -> check(post("A U5 K4 B20 normal").code == 202);
                case "restored" -> check(post("A U1 K1 B17 normal").value.equals("HELD R1"));
                default -> throw new IllegalArgumentException();
            }
            verify(stage, stage.equals("later") ? 5 : 4);
        } finally {
            server.stop(0);
            executor.shutdownNow();
            client.close();
        }
    }
}
```

### 5.5 실행 환경을 만들고 종료하는 코드

**pg_lab.py**

```python
import os, secrets, shutil, socket, subprocess, tempfile
from pathlib import Path

base = Path(__file__).resolve().parent
bin_dir = Path(os.environ["PG_BIN"]).resolve()
jar = Path(os.environ["PG_JAR"]).resolve()
assert jar.is_file() and (base / "DesignProbe.java").is_file()

def run(*args, env=None, timeout=60):
    subprocess.run(list(map(str, args)), env=env, check=True, timeout=timeout)

def free_port():
    with socket.socket() as s:
        s.bind(("127.0.0.1", 0))
        return s.getsockname()[1]

with tempfile.TemporaryDirectory(prefix="design07-") as root:
    root = Path(root)
    primary, restore = root / "primary", root / "restore"
    pw = secrets.token_urlsafe(30)
    pwfile = root / "bootstrap-password"
    pwfile.write_text(pw + "\n")
    pwfile.chmod(0o600)
    run(bin_dir / "initdb", "-D", primary, "-U", "lab07",
        "--auth-local=reject", "--auth-host=scram-sha-256",
        "--pwfile", pwfile, "--no-locale", "--encoding=UTF8")
    pwfile.unlink()
    with (primary / "postgresql.conf").open("a") as f:
        f.write("\nlisten_addresses = '127.0.0.1'\nunix_socket_directories = ''\n")
    def phase(folder, mode):
        port = free_port()
        def ctl(*args):
            run(bin_dir / "pg_ctl", "-D", folder, "-w", "-t", "35", *args)
        ctl("-l", root / (mode + ".log"), "-o", f"-p {port}", "start")
        try:
            run("java", "-cp", jar, base / "DesignProbe.java", mode, port,
                env=dict(os.environ, LAB07_PASSWORD=pw), timeout=90)
        finally:
            ctl("-m", "fast", "stop")
    phase(primary, "initial")
    shutil.copytree(primary, restore)
    phase(primary, "later")
    phase(restore, "restored")
```

두 파일을 같은 폴더에 저장한다. 아래는 PostgreSQL 실행 파일들이 PATH에 있고 JDBC JAR를 현재 폴더에 준비한 경우다. PATH에 없다면 `PG_BIN`을 해당 버전의 실행 파일 디렉터리로 바꾼다. 전체 JDK 설치 여부도 확인한다.

```bash
set -eu
java -version
python3 --version
export PG_BIN="$(dirname "$(command -v initdb)")"
export PG_JAR="$PWD/postgresql-42.7.14.jar"
test -x "$PG_BIN/pg_ctl"
test -f "$PG_JAR"
"$PG_BIN/postgres" --version
python3 pg_lab.py
```

기준 실행에서 확인한 핵심 출력은 아래와 같다. 드라이버가 접근하는 포트는 실행할 때 정해진다. 이 코드는 별도의 테스트 자격 증명을 만들고 작업 후 임시 DB를 정리한다.

```text
lost -> HELD R1, mismatch=422, other=409, B=202
different=[202, 409], same=one ID, rollback=503
initial held=4 outbox=4 B20=0
later held=5 outbox=5 B20=1
restored held=4 outbox=4 B20=0
```

### 5.6 처음 보는 사람이 놓치기 쉬운 점

- `HELD R1`은 자전거를 확보했다는 최초 결정이다. 같은 사용자가 실제로 주행 중인지는 별도 확인해야 한다.
- 다른 사용자 요청의 승자 ID는 고정할 수 없다. 한 명만 확보했다는 사실과 두 응답, 확보 행, 명령 건수를 확인한다. 같은 키로 동시에 요청하면 두 응답이 202여도 명령은 한 건이다.
- 처음에 네 건인 이유는 A의 B17·B18·B19와 B의 B17이다. A의 B20은 롤백됐으므로 초기 네 건에 들어가지 않는다. 거절 결정은 두 건이다.
- 예제에서 `(t,u,k)`가 충분한 이유는 대여 확보 작업 하나만 받기 때문이다. 여러 작업에서 키 공간을 공유한다면 작업 종류와 요청 본문에서 비교할 업무 필드도 정의한다.
- PostgreSQL READ COMMITTED를 명시했다. `INSERT ... ON CONFLICT DO NOTHING`이 끝난 뒤 **별도 SELECT 문**으로 기존 결정을 읽는다. 동시 트랜잭션과 문장별 스냅샷, 같은 문장 안에서 읽으려 할 때의 차이를 설명한다. 삭제나 키 만료가 동시에 일어나는 변형은 추가로 시험한다.
- 자동 생성 번호는 빈틈이 생길 수 있다. 번호가 연속인지 여부로 성공 건수를 계산하지 않는다. 이 코드가 받은 응답 유실과 DB 연결이 커밋 도중 끊어진 경우의 관측 가능성도 구분한다.
- 코드의 롤백 경로는 결과를 알고 반환한 503이다. 모든 503이 DB의 롤백을 증명하지 않는다. 커밋 결과가 불명확한 실제 장애에서는 요청 키로 확인한다.
- 이 스키마는 확보 단계만 다룬다. 반납 뒤 같은 자전거를 다시 빌릴 수 있게 확장할 때는 유효 상태에만 유일성을 요구한다. 과거 대여 이력을 영원히 한 건으로 제한하지 않는다.

### 5.7 Spring으로 옮기는 과제

완성 교재에서는 외부 요청 DTO, 인증 주체, 신청 서비스, 저장소, Outbox, 조회 API, 모의 장치 어댑터, 테스트를 나눈다. `@Transactional` 프록시 적용 위치를 확인하고 트랜잭션 안에서 장치 응답을 기다리지 않는다. HTTP 응답을 커밋 전에 전송하거나 예외를 정상 흐름으로 삼키는 실수를 재현한다. 같은 DB의 여러 연결과 실제 HTTP로 재시험한다. SQLite나 메모리 DB의 통과 결과를 PostgreSQL 동시성의 근거로 사용하지 않는다.

| ID | 실험 | 판정 기준 |
|---|---|---|
| B01 | DB 저장 후 HTTP 응답을 없애고 같은 K1을 다시 보낸다. | 최초 R1을 반환하고 A의 B17 확보와 해제 명령은 각각 한 건이다. |
| B02 | K1의 대상을 B18로 바꾼다. | 422를 받고 기존 R1은 보존된다. B18의 이후 정상 경쟁까지 확인한다. |
| B03 | 서로 다른 주체가 동시에 B18을 요청한다. | 202 한 건과 409 한 건이다. 승자 이름과 실행 순서를 고정하지 않는다. |
| B04 | 같은 주체·키·대상으로 두 연결이 경쟁한다. | 동일한 성공 응답과 같은 번호를 받고 확보와 명령은 각각 한 건이다. |
| B05 | A와 B에서 같은 U1·K1·B17을 사용한다. | 지역별로 독립된 확보가 남는다. 실제 인증과 조회 권한은 G04에서 별도로 검증한다. |
| B06 | B20을 갱신한 직후 롤백하고 나중에 같은 K4로 다시 시도한다. | 초기 미확보 상태에서 다음 정상 시도의 한 건으로 바뀐다. Spring 경로로도 비교한다. |

## 6. 실습 C · 장치에서 실제로 일어난 일

### 6.1 두 가지 시간 초과를 구분한다

| 끊긴 구간 | 중단된 쪽이 모르는 것 | 다음 행동 |
|---|---|---|
| 앱과 HTTP 서버 | 서버가 K1을 저장했는가? | K1의 처리 기록이나 R1의 최신 상태를 조회한다. |
| 발송 작업과 장치 | 장치가 C1을 실행했는가? | 확인이 끝나지 않은 상태를 남긴다. 장치가 지원하는 조회와 중복 방지 조건을 확인한다. |
| 장치와 확인 처리기 | 확인 응답이 서버에 반영됐는가? | 같은 확인을 다시 보내도 적용 이력이 한 건인지 검사한다. |
| 대여 서비스와 외부 결제 | 결제사가 이미 승인했는가? | 거래 키로 조회한다. 자동 재호출 전에 상대방의 멱등 계약과 취소 절차를 확인한다. |

대여가 실패한 경우, 대여가 성공했으나 앱이 모르는 경우, 서버도 장치 실행 결과를 모르는 경우를 같은 오류 코드로 덮지 않는다. 실제 외부 시스템의 능력이 확인되지 않으면 조회 가능, 중복 방지 가능, 어떤 증거가 유효한지 각각 가정으로 표시한다.

### 6.2 대여 상태가 바뀌는 조건

```mermaid
stateDiagram-v2
    [*] --> HELD
    HELD --> ACTIVE: 해제 확인
    HELD --> UNKNOWN: 응답 시간 초과
    UNKNOWN --> ACTIVE: 유효한 확인 도착
    UNKNOWN --> REVIEW: 자동 확인 한도 초과
    REVIEW --> ACTIVE: 사용 확인
    REVIEW --> CANCELLED: 미사용과 안전한 잠금 확인
    HELD --> CANCELLED: 발송 전 안전한 취소
    ACTIVE --> RETURN_PENDING: 반납 요청
    RETURN_PENDING --> RETURNED: 반납 조건 확인
    RETURNED --> [*]
    CANCELLED --> [*]
```

HELD, UNKNOWN, REVIEW, ACTIVE, RETURN_PENDING 동안에는 다른 대여에 같은 자전거를 배정하지 않는다는 교육용 정책을 쓴다. 취소 시에는 발송 대기 중인 명령이 나중에 살아날 수 있는지도 확인한다. ‘미발송’ 판정과 발송 작업 취소가 서로 경쟁하는 경우를 다룬다. 반환이 확정된 R1을 뒤늦은 C1 확인 때문에 다시 ACTIVE로 되돌리지 않는다.

### 6.3 장치가 기억해야 하는 정보를 직접 바꿔 본다

`lock_model.py`는 시간 순서를 고정한 메모리 모델이다. 장치가 마지막으로 수락한 세대와 명령 ID를 기억하고 비교할 수 있다고 가정한다. 8과 10은 설명을 위해 배정 버전과 맞춘 예시다. 단조 증가하고 재사용되지 않는 번호를 실제로 누가 발행하고 검증할지는 별도 설계해야 한다.

```python
from dataclasses import dataclass, field

@dataclass
class Device:
    epoch: int = 0
    last_id: str = ""
    actions: int = 0

    def accept(self, epoch, command_id):
        if epoch < self.epoch:
            return "STALE"
        if epoch == self.epoch:
            return "REPLAY" if command_id == self.last_id else "CONFLICT"
        self.epoch, self.last_id = epoch, command_id
        self.actions += 1
        return "OPENED"

@dataclass
class Server:
    state: str = "HELD"
    token: tuple = (8, "C1")
    effects: set = field(default_factory=set)

    def timeout(self):
        if self.state == "HELD":
            self.state = "UNKNOWN"

    def confirm(self, token, proof):
        if token != self.token or self.state not in {"HELD","UNKNOWN"}:
            return False
        if proof != "VERIFIED_OPEN":
            return False
        self.state = "ACTIVE"
        self.effects.add("R1")
        return True

device, server = Device(), Server()
first = device.accept(8, "C1")
server.timeout()
assert first == "OPENED" and server.state == "UNKNOWN"
assert not server.confirm((8,"C1"), "NO_SIGNAL")
replay = device.accept(8, "C1")
assert replay == "REPLAY" and device.actions == 1
assert device.accept(8, "X") == "CONFLICT"
assert server.confirm((8,"C1"), "VERIFIED_OPEN")
assert not server.confirm((8,"C1"), "VERIFIED_OPEN")
print(f"after_timeout=UNKNOWN resend={replay} actions={device.actions} state={server.state}")

server.state = "RETURNED"
assert not server.confirm((8,"C1"), "VERIFIED_OPEN")
assert server.effects == {"R1"}
assert device.accept(10, "C2") == "OPENED"
assert device.accept(8, "C1") == "STALE"
assert device.actions == 2
print("late_confirmation=ignored stale_command=STALE total_actions=2")

fresh = Device()
assert fresh.accept(8, "C1") == "OPENED"
print("lost_device_state=old_command_accepted")
```

`python3 lock_model.py`의 결과다.

```text
after_timeout=UNKNOWN resend=REPLAY actions=1 state=ACTIVE
late_confirmation=ignored stale_command=STALE total_actions=2
lost_device_state=old_command_accepted
```

첫 줄에서 동작은 한 번이다. 두 번째 줄의 두 번은 다음 대여에 대한 새 명령까지 합친 결과다. 마지막 줄이 반례다. 장치가 재기동하며 마지막 세대를 잊었다면 옛 명령을 다시 받아들일 수 있다. 서버의 분산락만으로 해당 장치의 동작까지 막을 수 있는지 검토하라.

세대 번호가 큰 명령을 장치가 아직 보지 못한 상황도 남는다. 이전 세대 명령이 그 전에 도착할 수 있다. 장치의 유효 기간 검사, 온라인 재확인, 세대 보존, 재등록과 차단 중 어떤 기능이 실제로 있는지 확인한다. 확인할 수 없다면 결과 미확정과 수동 회수·조사를 설계한다.

이 모델에서 `VERIFIED_OPEN`은 이미 검증된 증거를 입력받았다는 가정이다. 임의 문자열을 현장 증거로 받아들이면 안 된다. 실행과 장치 상태 저장의 중간에 전원이 끊기는 경우도 별도로 다룬다. 사용자가 자전거를 실제로 이용했는지, 요금이 언제부터 시작되는지는 정책 결정으로 분리한다.

| ID | 실험 | 판정 기준 |
|---|---|---|
| C01 | C1 실행 뒤 응답을 잃는다. | 서버는 UNKNOWN으로 두고 새 사용자에게 배정하지 않는다. 장치가 이미 열렸을 가능성을 표시한다. |
| C02 | 같은 C1을 다시 보내고 확인도 중복 수신한다. | 모델에서 해당 명령의 동작 한 번, R1 활성화 한 번을 확인한다. |
| C03 | 같은 세대에 다른 명령 ID를 보낸다. | 충돌을 확인한다. 허용할 명령 종류와 별도 정정 절차를 설계한다. |
| C04 | 다음 세대 수락 후 오래된 명령과 종료된 대여의 확인을 보낸다. | 장치에서 옛 명령이 거절되고 종료된 R1이 다시 열리지 않는다. |
| C05 | 장치가 보관한 세대를 없앤다. | 옛 명령이 수락되는 반례를 재현하고 상태 보존 또는 재동기화 전 차단을 추가한다. |
| C06 | 발송과 취소가 동시에 일어나고 시계가 서로 어긋난다. | 명령이 남아 있는 동안 섣불리 배정을 풀지 않는다. 확인 기한, 조사 담당, 해제 근거를 제시한다. |

## 7. 실습 D · 지도에서 ‘가깝다’와 ‘대여할 수 있다’를 구분한다

### 7.1 반경 안에 들어오는지 직접 계산한다

합성 좌표를 사용한다. 이 예제의 순서는 `(경도, 위도)`다. 반경은 미터다. A 지역 지도만 보는 사용자에게 A와 B에 번호가 같은 S1이 존재할 수 있다. 서비스가 공개 지도에서 여러 지역을 보여 주는 경우에는 공개 범위를 먼저 정하고 결과의 지역 식별을 유지한다.

`nearby.py`를 작성하고 `python3 nearby.py`로 실행한다.

```python
from math import radians, sin, cos, sqrt, atan2

def meters(p,q):
    a,b = map(radians,p)
    c,d = map(radians,q)
    h = sin((d-b)/2)**2 + cos(b)*cos(d)*sin((c-a)/2)**2
    h = min(1.0,max(0.0,h))
    return 2*6_371_000*atan2(sqrt(h),sqrt(1-h))

center = (127.000,37.500)
points = [
    ("A","S1",127.003,37.500),
    ("A","S2",127.005,37.504),
    ("A","S3",127.000,37.504),
    ("A","S4",127.000,37.508),
    ("B","S1",127.000,37.500)]
def allowed(rows):
    return sorted((meters(center,(x,y)),t,i) for t,i,x,y in rows if t=="A")
box = [p for p in points if 126.994<=p[2]<=127.006 and 37.495<=p[3]<=37.505]
candidates = allowed(box)
result = [(t,i) for m,t,i in candidates if m<=500]
assert result == [(t,i) for m,t,i in allowed(points) if m<=500]
assert result == [("A","S1"),("A","S3")]
print("box",[(i,round(m)) for m,t,i in candidates])
print("within",result)
```

```text
box [('S1', 265), ('S3', 445), ('S2', 626)]
within [('A', 'S1'), ('A', 'S3')]
```

이 좌표에서 사각형의 모서리 쪽에 있는 S2는 후보에는 들지만 거리 기준을 벗어난다. 결과에 표시할 때만 반올림한다. 위 경계는 합성 좌표용으로 고정한 값이다. 모든 위도에서 쓸 수 있는 공식으로 사용하지 않는다. 구면 거리와 실제 도보 거리는 다르다.

완성 교재에서는 PostGIS를 사용하는 확장판도 작성한다. 좌표계, 축 순서, 공간 인덱스, 단위를 명시한다. 아래는 `location geography(Point,4326)` 열을 둔 경우의 질의 형태다. 별도 확장 기능과 입력 테이블이 필요하다.

```sql
WITH origin AS (
  SELECT ST_SetSRID(ST_MakePoint(127.000,37.500),4326)::geography AS pt
)
SELECT s.tenant_id, s.station_id, ST_Distance(s.location,o.pt) AS meters
FROM stations AS s CROSS JOIN origin AS o
WHERE s.tenant_id = 'A'
  AND ST_DWithin(s.location,o.pt,500)
ORDER BY meters,s.station_id;
```

기하형과 지리형을 구분하고 서로 다른 거리 모델이면 숫자가 조금 달라질 수 있음을 보인다. 실제 실행 계획에서 인덱스 사용 여부를 확인한다. 경계 500m, 같은 거리, 날짜 변경선, 고위도, 영역이 매우 큰 지도, 위치 정보가 없는 행, 클라이언트의 오래된 조회 응답도 고려한다.

### 7.2 최신 상태를 지키는 코드가 실패하는 시점

아래 사건을 한 번에 한 행씩 보여 준다. 지도를 읽는 요청 P와 대여 요청 Q의 실행 순서를 조절한다.

| 순서 | P가 한 일 | Q가 한 일 | 원본 | 캐시 |
|---|---|---|---|---|
| 1 | 버전 7을 읽고 멈춘다. | 대기한다. | 7, 가능 | 7, 가능 |
| 2 | 대기한다. | 확보를 커밋하고 캐시를 갱신한다. | 8, 확보 | 8, 확보 |
| 3 | 7 저장을 시도한다. | 대기한다. | 8, 확보 | 비교할 8이 있으므로 7을 거절한다. |
| 4 | 다른 느린 응답이 7을 들고 있다. | 엔트리 전체가 사라진다. | 8, 확보 | 없음 |
| 5 | 늦게 7 저장을 시도한다. | 대기한다. | 8, 확보 | 비교 기준을 잃어서 7을 받아들인다. |

버전 비교와 갱신을 같은 Redis 스크립트에서 실행해도 기준 버전이 없어지면 위 반례가 발생한다. 이 실험은 잠깐 동안만 쓸 독립 Redis를 직접 시작한다. 호스트의 `redis-server`와 `redis-cli`가 PATH에 있어야 한다.

**cache_lab.py**

```python
import os, secrets, socket, subprocess as sp, tempfile, time

guard = """
local old = redis.call('HGET', KEYS[1], 'v')
if old and tonumber(old) > tonumber(ARGV[1]) then return 'OLDER' end
if old and tonumber(old) == tonumber(ARGV[1]) then
  if redis.call('HGET', KEYS[1], 'state') == ARGV[2] then return 'SAME' end
  return 'CONFLICT'
end
redis.call('HSET', KEYS[1], 'v', ARGV[1], 'state', ARGV[2])
redis.call('EXPIRE', KEYS[1], 60)
return 'APPLIED'
"""
with tempfile.TemporaryDirectory(prefix="sd07-") as d:
    with socket.socket() as s:
        s.bind(("127.0.0.1",0))
        port = str(s.getsockname()[1])
    pw = secrets.token_urlsafe(30)
    proc = sp.Popen(["redis-server","--bind","127.0.0.1","--port",port,
                     "--requirepass",pw,"--dir",d,"--save","",
                     "--appendonly","no","--daemonize","no"],
                    stdout=sp.DEVNULL, stderr=sp.DEVNULL)
    def call(*args):
        return sp.check_output(["redis-cli","-h","127.0.0.1","-p",port,"--raw",*args],
                               text=True,timeout=4,env=dict(os.environ,REDISCLI_AUTH=pw)).strip()
    try:
        until = time.monotonic()+5
        while True:
            if proc.poll() is not None or time.monotonic() > until:
                raise RuntimeError("Redis did not start")
            try:
                with socket.create_connection(("127.0.0.1",int(port)),0.3):
                    break
            except OSError:
                time.sleep(0.02)
        assert call("PING") == "PONG"
        assert f"process_id:{proc.pid}" in call("INFO","server").splitlines()
        a,b = "sd07:A:B17","sd07:B:B17"
        def put(key,v,state):
            return call("EVAL",guard,"1",key,str(v),state)
        assert put(a,7,"AVAILABLE") == put(b,7,"AVAILABLE") == "APPLIED"
        assert put(a,8,"HELD") == "APPLIED"
        assert put(a,7,"AVAILABLE") == "OLDER"
        assert put(a,8,"HELD") == "SAME"
        assert put(a,8,"AVAILABLE") == "CONFLICT"
        assert call("HGET",a,"v") == "8" and call("HGET",b,"v") == "7"
        print("old=OLDER equal=SAME mismatch=CONFLICT A=8 B=7")
        assert call("DEL",a) == "1"
        assert put(a,7,"AVAILABLE") == "APPLIED"
        print("after_key_loss=" + call("HGET",a,"v"))
        authoritative = (8,"HELD")
        assert put(a,*authoritative) == "APPLIED"
        assert call("HGET",a,"state") == "HELD"
        print("after_rebuild=" + call("HGET",a,"v"))
    finally:
        if proc.poll() is None:
            proc.terminate()
        proc.wait(timeout=8)
```

`python3 cache_lab.py`를 실행한다. 기준 출력은 다음과 같다.

```text
old=OLDER equal=SAME mismatch=CONFLICT A=8 B=7
after_key_loss=7
after_rebuild=8
```

마지막 원본 값은 실험용 고정 튜플이다. 5절의 PostgreSQL에서 직접 읽은 값처럼 설명하지 않는다. `DEL`로 전체 키 유실의 결과를 재현했으며 실제 메모리 축출이나 TTL 경과를 측정한 실험은 아니다. Lua 숫자 비교는 예제의 작은 양의 정수에 한정한다. 큰 정수 버전을 다룰 때는 정밀도 손실 없이 비교하는 방식과 유효성 검사를 별도로 구현한다. 임시 인증 값은 이 로컬 실험에서만 쓴다.

### 7.3 수리 방법을 비교한다

- **원본 재조회.** 비교 기준이 없을 때 오래된 비동기 응답을 그대로 채택하지 않는다. 원본의 최신 값을 다시 읽고 요청이 겹칠 때의 비용과 재조회 중 새 변경이 생기는 문제를 다룬다.
- **기준 버전 보존.** 값과 별도로 남긴 버전이 복구·축출·재시작 시 어떻게 유지되는지 확인한다. 둘 다 같은 수명으로 사라지면 같은 문제가 반복된다.
- **전체 재구축.** 원본 스냅샷과 변경 로그를 어느 시점부터 연결할지 정한다. 재구축 중 들어오는 변경과 누락을 검사한 뒤 새 조회 모델로 전환한다.
- **승인 경로 보호.** 지도의 기준 시각과 오래됨을 표시한다. 권한 있는 원본이 대여를 다시 판정하고 실패 시 사용자에게 다른 대여소를 안내한다.

지도는 “요청이 언제 성공했는가”, “자료를 실제로 언제 관측했는가”, “그 이후의 변경을 어디까지 반영했는가”가 다르다. 매분 수집해도 상위 기관 자료가 10분 전 수치라면 최신 성공 시각만 보고 1분 이내 자료라고 쓰지 않는다. 빈 배열과 수집 실패, 전체 0대와 미확인을 구별한다.

| ID | 실험 | 판정 기준 |
|---|---|---|
| D01 | 사각형 후보와 거리 판정을 비교한다. | A의 후보 3개 중 2개만 남는다. 전체 순회와 비교하고 B의 같은 번호를 구분한다. |
| D02 | 별도 공간 DB에서 같은 좌표를 조회한다. | 공간 인덱스·단위·정렬과 실행 계획을 확인하고 근사 계산과 다른 이유를 설명한다. |
| D03 | 캐시에 8을 쓴 뒤 7과 같은 8, 다른 내용의 8을 넣는다. | OLDER·SAME·CONFLICT가 구분되고 타 지역은 바뀌지 않는다. |
| D04 | 버전이 든 키 전체를 없앤 뒤 7을 저장한다. | 7로 되돌아가는 반례와 8 복구를 확인한다. 실서비스 수정안에서도 같은 순서를 다시 시험한다. |
| D05 | 지도가 이동한 뒤 이전 요청이 늦게 돌아온다. | 더 이상 표시할 영역이 아닌 이전 결과를 버리고 차세대 요청만 반영한다. 캐시 키와 클라이언트 요청 순번을 구분한다. |
| D06 | 일부 지역의 갱신이 끊긴 상태에서 오래된 지도에 보이는 자전거를 요청한다. | 오래됨·미확인 정책을 적용한다. 원본이 이미 확보됐으면 추가 승인 0건이다. |

## 8. 실습 E · 반납 한 번에서 전달 네 건과 처리 다섯 번이 생긴다

### 8.1 가장 먼저 셀 대상을 정한다

반납이 몇 번 있었는지, 몇 번 전송했는지, 로그에 몇 건 저장됐는지, 소비자 코드가 몇 번 실행됐는지, 몇 번 지급했는지는 다른 질문이다. 이전 Kafka 사례와 비교해 이번에는 **전송 성공 후 중계기가 진행 상황을 저장하기 전에 멈추는 경우**를 한 번 더 넣는다.

| 처리 순서 | 저장 위치 | 사건 | 새로 일어난 일 | 기대 결정 |
|---|---:|---|---|---|
| 1 | 1 | E1, 200 | 첫 발행. 소비자가 지급을 저장했지만 처리 위치를 남기지 못했다고 가정한다. | PAID |
| 2 | 1 | E1, 200 | 같은 저장 위치를 다시 처리한다. | REPLAY |
| 3 | 2 | E1, 200 | 중계기가 같은 사건을 다시 발행한 사본이다. | REPLAY |
| 4 | 3 | E2, 200 | 새 ID가 동일한 R1의 보상을 가리킨다. | SAME_GRANT |
| 5 | 4 | E1, 900 | 같은 사건 ID인데 금액이 달라졌다. | CONFLICT |

5절의 Outbox는 자전거를 열기 위한 명령이다. 이번에는 **이미 정상 반납했다는 사실**을 저장하는 별도 Outbox를 만든다. 기준 예제의 200점은 중복 처리를 확인하기 위한 합성 입력이다. 실제 프로젝트에서 지급 서비스는 권한 있는 반납 원본과 정책 버전으로 대상과 금액을 검증해야 한다.

### 8.2 별개의 저장소에서 실패 경계를 확인한다

`relay.py`를 만들고 `python3 relay.py`로 실행한다. Python의 SQLite를 사용해 반납 DB, 전달 로그와 원장을 서로 다른 파일로 둔다. 전달 로그를 사용해 재발행과 재독을 구분한다. 실제 메시지 브로커의 프로토콜이나 그룹 오프셋은 이 예제로 검증하지 않는다.

```python
import sqlite3
from contextlib import closing, ExitStack
from pathlib import Path
from tempfile import TemporaryDirectory

with TemporaryDirectory() as d, ExitStack() as scope:
    def db(name):
        return scope.enter_context(closing(sqlite3.connect(Path(d)/name)))
    rides, queue, rewards = db("rides"), db("queue"), db("rewards")
    rides.executescript("""
        CREATE TABLE returns(t TEXT,r TEXT,PRIMARY KEY(t,r));
        CREATE TABLE outbox(t TEXT,e TEXT,r TEXT,sent INT,PRIMARY KEY(t,e));
    """)
    queue.execute("CREATE TABLE log(pos INTEGER PRIMARY KEY,t TEXT,e TEXT,r TEXT,points INT)")
    rewards.executescript("""
        CREATE TABLE seen(t TEXT,e TEXT,r TEXT,points INT,PRIMARY KEY(t,e));
        CREATE TABLE grants(t TEXT,r TEXT,rule TEXT,points INT,PRIMARY KEY(t,r,rule));
        CREATE TABLE conflict(pos INTEGER PRIMARY KEY,e TEXT);
    """)
    with rides:
        rides.execute("INSERT INTO returns VALUES('A','R1')")
        rides.execute("INSERT INTO outbox VALUES('A','E1','R1',0)")
    def publish(mark):
        t,e,r = rides.execute("SELECT t,e,r FROM outbox WHERE sent=0").fetchone()
        with queue:
            queue.execute("INSERT INTO log(t,e,r,points) VALUES(?,?,?,200)",(t,e,r))
        if mark:
            with rides:
                rides.execute("UPDATE outbox SET sent=1 WHERE t=? AND e=?",(t,e))
    publish(False)
    publish(True)
    with queue:
        queue.execute("INSERT INTO log(t,e,r,points) VALUES('A','E2','R1',200)")
        queue.execute("INSERT INTO log(t,e,r,points) VALUES('A','E1','R1',900)")
    def apply(row):
        pos,t,e,r,p = row
        with rewards:
            old = rewards.execute(
                "SELECT r,points FROM seen WHERE t=? AND e=?",(t,e)).fetchone()
            if old == (r,p):
                return "REPLAY"
            if old or p != 200:
                rewards.execute("INSERT INTO conflict VALUES(?,?) ON CONFLICT(pos) DO NOTHING",
                                (pos,e))
                return "CONFLICT"
            rewards.execute("INSERT INTO seen VALUES(?,?,?,?)",(t,e,r,p))
            n = rewards.execute("""INSERT INTO grants VALUES(?,?,'RETURN',?)
                                 ON CONFLICT(t,r,rule) DO NOTHING""",(t,r,p)).rowcount
            return "PAID" if n else "SAME_GRANT"
    records = queue.execute("SELECT * FROM log ORDER BY pos").fetchall()
    decisions = [apply(row) for row in [records[0],*records]]
    assert decisions == ["PAID","REPLAY","REPLAY","SAME_GRANT","CONFLICT"]
    assert rides.execute("SELECT sent FROM outbox").fetchone() == (1,)
    observed = db("rewards")
    counts = [observed.execute("SELECT count(*) FROM "+t).fetchone()[0]
              for t in ("seen","grants","conflict")]
    balance = 1000 + observed.execute("SELECT sum(points) FROM grants").fetchone()[0]
    assert len(records)==4 and counts==[2,1,1] and balance==1200
    print(f"records={len(records)} calls={len(decisions)} results={counts} balance={balance}")
    print(" ".join(decisions))
```

```text
records=4 calls=5 results=[2, 1, 1] balance=1200
PAID REPLAY REPLAY SAME_GRANT CONFLICT
```

`results`의 세 수는 정상 수신 이력 2건, 지급 1건, 충돌 보관 1건이다. 저장 위치 1을 목록에 한 번 더 넣는 동작이 소비자 재독을 모사한다. 중계기 재발행은 1과 2에 각각 실제 행을 만든다. 출력의 1~4는 SQLite 행 ID다. Kafka의 첫 오프셋으로 해석하지 않는다.

### 8.3 실제 서비스로 확장할 때 확인할 경계

| 단계 | 한 번에 확정하는 것 | 다음 단계가 실패하면 |
|---|---|---|
| 반납 | R1의 정상 반납과 최초 사건 E1을 같은 로컬 DB 트랜잭션으로 저장 | 미전송 E1을 다시 찾는다. |
| 발행 | 브로커에 저장됐다고 확인한 뒤 중계기의 진행 기록을 갱신 | 결과가 불명확하면 같은 사건 ID가 또 전달될 수 있다. |
| 수신 | 수신 이력, 지급 고유 조건, 필요 시 잔액을 한 로컬 트랜잭션에 반영 | 처리 위치를 저장하지 못하면 같은 사건을 다시 확인한다. |
| 알림 | 전송할 알림과 발송사 요청 키를 보관 | 발송사 접수와 사용자 열람의 차이를 추적한다. |
| 재처리 | 대상과 교정 사유, 최초 기록, 재처리 결과를 연결 | 재구축이 지급과 알림을 다시 발생시키지 않도록 경로를 분리한다. |

같은 사건 ID로 온 업무 필드가 다르면 기존 최초 기록을 덮어쓰지 않는다. 새 ID라도 수령자나 금액이 달라졌다면 단순 중복으로 무시하지 않는다. 여러 논리 소비자가 수신 기록 저장소를 공유하면 `(tenant_id, logical_consumer, event_id)`를 검토한다. 지급은 `(tenant_id, ride_id, reward_rule)`를 기준으로 보호한다. 현금성 포인트의 정정과 환수는 원거래와 연결된 별도 거래로 남긴다.

수신 이력의 수명이 재처리 가능 기간보다 짧으면 어떤 위험이 남는지 설명한다. 동일한 세부 입력만 처리하는 단일 실행 예제를 다중 소비자에게 적용할 때 고유 제약과 경합 시 다시 확인할 값을 명시한다. Kafka의 처리 보장과 DB 지급의 고유성은 각각의 증거로 판정한다.

| ID | 실험 | 판정 기준 |
|---|---|---|
| E01 | 반납 저장 후 즉시 발행하지 않는다. | 원본과 미발행 E1을 독립적으로 조회하고 이후 복구되는지 확인한다. |
| E02 | 전달 로그 저장 후 완료 표시를 생략한다. | 같은 E1이 저장 위치 두 곳에 남는다. 발행 상태와 지급 상태를 분리한다. |
| E03 | 지급 커밋 후 같은 위치를 다시 읽는다. | 첫 저장 위치 재독과 두 번째 위치의 재발행이 모두 추가 증액 없이 처리된다. |
| E04 | 다른 사건 ID에 같은 지급 조건을 넣는다. | 정상 수신 2건, 지급 한 건이다. 원장 잔액이 1,200점이다. |
| E05 | E1의 금액을 변경한다. | 충돌을 보관하고 정상 지급액은 유지한다. 조사와 정정 절차를 검토한다. |
| E06 | 실제 Kafka 소비자와 별도 통계 재구축 작업을 연결한다. | 조회 모델만 다시 만들 수 있고 지급·발송 건수가 늘지 않는다. 브로커·DB의 관측 결과를 따로 제출한다. |

## 9. 실습 F · 한 지역이 몰릴 때 누구를 얼마나 기다리게 할까?

### 9.1 처리 순서에 숨은 선택

실험을 위해 처리 비용이 같은 요청 85건을 한 번에 넣는다. A의 요청 80건 뒤에 B의 요청 5건이 붙는다. 작업자는 한 구간에 최대 10건을 끝낸다. 첫 방식은 전체 도착 순서대로 처리한다. 두 번째 방식은 매 구간의 첫 두 자리를 B가 대기 중이면 B에 우선 배정하고 남으면 A도 사용한다.

정책 변경 전후에 마지막으로 완료된 요청의 구간 번호를 A와 B 각각 계산한다. 구간 하나가 실제로 몇 밀리초인지 측정하지 않았으므로 결과를 운영 지연 시간으로 환산하지 않는다.

**pressure.py**

```python
from collections import deque

def trial(separate):
    work = [("A",0)] * 80 + [("B",0)] * 5
    fifo = deque(work)
    a = deque(w for w in work if w[0]=="A")
    b = deque(w for w in work if w[0]=="B")
    done = {"A":[], "B":[]}
    for tick in range(1,10):
        for slot in range(10):
            if separate:
                queue = b if slot < 2 and b else a if a else b
            else:
                queue = fifo
            if queue:
                region, arrival = queue.popleft()
                done[region].append(tick-arrival)
    assert len(done["A"]) == 80 and len(done["B"]) == 5
    return done["A"][-1],done["B"][-1]

fifo, share = trial(False),trial(True)
assert fifo == (8,9) and share == (9,3)
print(f"last_slot (A,B) fifo={fifo} shared={share}")

def queue_trace(capacity):
    q, rejected = 0, 0
    series = []
    for incoming in [150]*4 + [50]*4:
        count = q + incoming
        q = max(count - 100,0)
        rejected += max(0,q-capacity)
        q = min(q,capacity)
        series.append(q)
    return series, rejected

sizes, lost = queue_trace(120)
assert sizes == [50,100,120,120,70,20,0,0] and lost == 80
print(f"backlog={sizes} rejected={lost}")
assert 3**3 == 27
print("attempts three_layers=27 one_layer=3")
```

`python3 pressure.py`의 결과다.

```text
last_slot (A,B) fifo=(8, 9) shared=(9, 3)
backlog=[50, 100, 120, 120, 70, 20, 0, 0] rejected=80
attempts three_layers=27 one_layer=3
```

A의 마지막 완료는 8구간에서 9구간으로 늦어지고 B는 9구간에서 3구간으로 앞당겨진다. 전체가 끝나는 시점은 같다. 이것만으로 어느 정책이 낫다고 확정하지 않는다. 지역별 약속, 대여와 통계의 중요도, 실제 작업별 비용이 달라질 때 결정을 다시 내린다. 예제의 우선 배분은 일반적인 공정 스케줄링 알고리즘의 구현을 뜻하지 않는다.

두 번째 출력은 독립 실험이다. 매 구간 새 요청과 이전 대기를 합쳐 최대 100건을 먼저 처리하고, **남긴 대기열**을 120건으로 제한한다. 처음 네 구간에는 150건씩, 다음 네 구간에는 50건씩 들어온다. 총 800건 중 720건 처리, 80건 거절, 최종 대기 0건이다. 대기열이 비었다는 사실만으로 모든 요청이 성공했다고 하면 안 된다. 입장 시점에 먼저 거절하는 정책과는 결과가 달라질 수 있다.

### 9.2 하나의 시간 예산으로 계산한다

가상 조회 요청에 2,000ms가 있다. 앞단에서 150ms, 내부 처리와 DB에 350ms, 최종 응답 여유에 200ms를 배정하면 바깥 의존성 호출에 남는 상한은 1,300ms다. 두 번의 시도에 각 500ms, 사이의 대기에 최대 200ms를 쓴다면 1,200ms를 소비해 100ms가 남는다. 실제로 지나간 시간을 차감하고 남은 시간이 부족할 때는 다음 시도를 시작하지 않는다.

이 예산은 두 번 시도해도 안전한 **조회**에 대한 설명용 예시다. 잠금 해제나 결제의 재시도는 별도 결과 확인 계약이 있어야 한다. 각 호출 계층에서 독립적으로 최초 시도 포함 3회씩 총 세 계층이 다시 호출하면, 모두 실패해 상한을 채우는 경우 최하단은 최대 27번 호출된다. 한 계층만 같은 정책을 적용하면 상한은 3번이다. 두 수치는 호출 구조가 갖는 이론상 상한이다.

| 경고 신호 | 먼저 확인할 것 | 대응할 때 지킬 조건 |
|---|---|---|
| 한 지역의 지도 조회가 급증한다. | 지역·기능별 유입량, 캐시 미스, DB 풀 대기 | 승인 경로의 자원을 보호한다. 공유 DB의 포화도 함께 본다. |
| 외부 기관 응답이 느려진다. | 연결·첫 바이트·읽기 지연과 진행 중 요청 수 | 시간 제한, 동시 호출 상한, 지터가 있는 재시도, 마지막 성공 시각 표시를 적용한다. |
| 미처리 명령이 늘어난다. | 가장 오래된 명령, 현재도 유효한지, 소비율 | 만료된 장치 명령을 무조건 재전송하지 않는다. 기한이 지난 항목의 조사 절차를 둔다. |
| HPA가 동작했지만 오류가 늘어난다. | 준비되지 않은 Pod, 새 연결, DB 상한, 종료 중 작업 | 복제 수와 풀 상한을 동시에 검토한다. 임시 확장이 하위 시스템을 더 압박할 수 있다. |

서비스 보호를 위해 요청을 거절할 때는 사용자별 제한과 시스템 전체의 일시적 불가를 구분한다. 429, 503, Retry-After를 어떤 계약에 따라 사용할지 정한다. 혼잡 전에 보낸 요청이 이미 반영됐을 수 있으면 재시도 안내보다 기존 상태 확인을 우선한다.

| ID | 실험 | 판정 기준 |
|---|---|---|
| F01 | 단일 FIFO에서 A 80건 후 B 5건을 처리한다. | A와 B의 마지막 완료 구간은 8과 9다. |
| F02 | B의 대기 요청에 구간별 두 자리를 우선 배정한다. | A와 B의 결과 9와 3을 함께 보고한다. B만 빨라진 사실로 전체 개선을 주장하지 않는다. |
| F03 | 대기 상한 120과 고정 처리량 100으로 유입을 바꾼다. | 입력 800, 처리 720, 거절 80, 잔여 0의 보존 관계를 확인한다. |
| F04 | 다층 재시도와 한 계층 재시도의 최악 조건을 비교한다. | 27회와 3회의 전제를 설명한다. 모의 의존성에 실제 요청을 보내 횟수와 총 대기 시간을 검증한다. |
| F05 | 외부 의존성이 느려졌다가 회복되는 상황을 만든다. | 격리, 빠른 실패, 시험 요청, 복구 조건, 재시도 쏠림과 허용한 기능 저하를 기록한다. |
| F06 | Pod 수와 DB 연결 풀 상한을 따로 변경한다. | 목표 처리량, 실제 완료량, 풀 대기, 타 지역 영향과 한계를 비교한다. 실험 환경의 자원 한도를 기록한다. |

## 10. 실습 G · 서버가 켜졌는데 서비스를 열어도 될까?

### 10.1 복구본에서 사라진 B20

5절의 `pg_lab.py`는 다음 세 시점을 실제로 비교한다. 이 실험은 기본 데이터 디렉터리 안에만 필요한 파일을 둔 단일 임시 클러스터를 정상 종료한 뒤 통째로 복사한다. 실행 중인 운영 DB의 파일을 임의로 복사하는 방법으로 확대하지 않는다.

| 시점 | 확보 수 | 발송할 명령 수 | A의 B20 | 중요한 사실 |
|---|---:|---:|---|---|
| initial | 4 | 4 | 비어 있음 | B20 변경은 롤백했다. 종료 후 이 시점을 복사한다. |
| later | 5 | 5 | 확보됨 | 원본을 재시작하고 K4의 정상 요청을 커밋했다. |
| restored | 4 | 4 | 비어 있음 | 이전 시점의 복사본을 별도로 열었다. 최초 K1은 R1로 찾아지지만 K4는 사라졌다. |

질문을 하나 더 던진다. **원본에서 B20의 해제 명령을 이미 보냈다면 어떻게 될까?** 이 실험은 발송할 명령 기록만 생성했다. 실제 발송 여부는 확인할 수 없다. 복구본의 배정 필드가 비어 있어도 현장 장치는 이미 열려 있을 수 있다.

### 10.2 운영 재개 여부를 정하는 절차

1. 기존 시스템의 쓰기와 명령 발송 권한을 한곳으로 제한한다. 이전 리더와 복구 작업자가 동시에 명령을 보내지 않는다는 증거를 남긴다.
2. 복구한 원본의 마지막 확실한 업무 식별자와 시각, 복구에 사용한 자료, 손실 가능 구간을 확정한다. 생성 번호의 차이만으로 유실 건수를 계산하지 않는다.
3. 위험 구간의 자원은 확인 대기로 둔다. 장치 상태와 명령 이력, 별도로 남긴 거래·발행·수신 기록이 있으면 대조한다. 복구본 안의 두 테이블만 서로 맞는다고 안심하지 않는다.
4. 원본보다 앞선 캐시와 조회 모델, 이미 소비된 사건을 평가한다. 유효한 지급까지 되돌리거나 오래된 명령을 다시 보내지 않도록 복구 사본에서 재처리 결과를 먼저 검사한다.
5. 미판정 자원은 격리하고 검증된 범위부터 재개한다. 재개 조건, 중단 조건, 되돌릴 수 없는 결정, 이해관계자별 안내 문구를 남긴다.

RPO는 허용할 수 있는 데이터 손실의 시간 범위, RTO는 목표로 정한 복구 시간이다. 목표와 실제 값, 기술적 기동과 업무 사용 가능 시점을 구분한다. 예를 들어 가상 사고 시각이 10시 05분이고 검증한 마지막 복구 가능 시각이 10시 02분이라면 잠재 손실 구간은 3분이다. 10시 12분에 프로세스가 켜져도 정상 대여가 10시 18분에 가능했다면 사고부터 업무 재개까지 13분이다. 목표가 각각 1분과 15분일 때 데이터 복구 목표와 시간 목표를 따로 평가한다. 이 시간은 교육용 예시다.

### 10.3 지역 격리와 관측 설계

| 확인 지점 | 경계를 지키는 방법 | 확인할 반례 |
|---|---|---|
| API | 인증된 주체의 허용 지역과 요청 대상의 소속을 매 작업에서 확인한다. | A 권한으로 B의 상세·수정·내보내기를 요청하면 허용 범위를 넘어서는 정보가 나오지 않는다. |
| DB | 복합 참조 키, 역할과 정책, 저장소 질의를 확인한다. | 지역 조건을 빠뜨린 쿼리와 연결 재사용 시 이전 요청의 세션 설정이 남는 경우를 시험한다. |
| 캐시·검색 | 지역과 공개 범위를 키·필터에 반영한다. | 검색 개수, 자동 완성, 페이지 커서, 부정 캐시도 다른 지역 정보를 드러내지 않는다. |
| 메시지·파일 | 주체와 구독·객체 접근 범위를 검증한다. | 레코드 키에 지역이 들어 있다는 이유만으로 해당 지역만 읽힌다고 가정하지 않는다. |
| 지표·로그 | 저차원 지표, 필요한 상관관계, 최소 보존, 필터링된 운영자 조회를 사용한다. | 토큰·정밀 위치·원문 개인정보를 로그에 남기지 않는다. 요청 ID를 무제한 지표 라벨로 사용하지 않는다. |

요청 추적에는 전송 시도별 trace와 대여 의도·업무·장치 명령·사건의 연결을 구분한다. 재시도나 비동기 처리에서 하나의 trace가 끊길 수 있다. 동일한 대여에 속하는 기록을 허용된 업무 식별자로 대조한다. 서로 다른 라벨 값의 조합이 많아지면 시계열 수와 집계 비용이 늘어나므로 상세 원인은 접근이 통제된 로그·트레이스에서 조사한다.

### 10.4 장애를 한 화면에서 판단한다

- **사용자 경험**에 지도 오래됨, 승인 판정 지연, 실제 장치 확인 지연, 정상 반납 후 미지급 건수와 가장 오래된 시간을 둔다.
- **시스템 상태**에 실제 유입·성공·업무 거절·일시 실패·미확정을 따로 두고 요청 지연 분포, CPU, 스레드·연결 풀 대기, 원본 응답, 가장 오래된 대기 작업을 둔다.
- **정합성**에 이중 확보, 잘못된 상태 전이, 지급 키 충돌, 장치와 DB의 불일치, 지역 경계 위반을 둔다.
- **복구**에 마지막 복구 훈련, 복구 시점, 데이터 대사 범위, 처리 보류와 수동 확인 잔여를 둔다.

각 지표마다 수집 지점, 분자·분모, 단위, 관측 창, 알림 조건, 담당자와 첫 조치를 연결한다. 여러 Pod의 p99를 산술 평균해 전체 p99로 보고하지 않는다. 집계 가능한 원자료나 호환되는 히스토그램을 사용하고 표본 수와 오차를 밝힌다.

| ID | 실험 | 판정 기준 |
|---|---|---|
| G01 | 정상 종료 시점의 사본과 이후 원본을 비교한다. | 확보·발송할 명령 수 4 → 5를 확인한다. |
| G02 | 이전 복사본을 별도 기동한다. | 4건으로 돌아오고 B20의 차이가 드러난다. K1 재조회로 기존 R1도 확인한다. |
| G03 | 복구한 DB와 앞서간 모의 장치·지급 원장을 연결한다. | 근거가 불충분한 건은 확인 대기로 두고 이중 배정·지급을 막는다. 실제 도달한 복구 시각과 업무 재개 시간을 기록한다. |
| G04 | 같은 번호의 지역 A와 B, 허용된 역할과 허용되지 않은 역할을 교차한다. | 합성 자원에서 상세·변경·검색·내보내기·캐시의 허용과 거절을 모두 자동 검증한다. |
| G05 | HTTP 202가 정상으로 보이지만 장치 확인이 멈춘다. | 확인 대기 시간과 수량 지표가 별도 경보를 일으킨다. 원인 조사 순서와 사용자 안내를 검증한다. |
| G06 | 한 지역 장애 이후 전환과 원위치 복귀를 연습한다. | 단일 쓰기 권한, 대사 결과, 재개·중단 기준과 실제 복구 수치를 남긴다. 물리 환경을 쓰지 않았다면 훈련 범위를 명시한다. |

## 11. 실습 H · 같은 설계 원칙을 다른 문제에 옮긴다

### 11.1 모든 문제를 푸는 일곱 단계

1. 어떤 사용자의 어떤 한 가지 성공을 가장 먼저 보장할지 정한다. 물어볼 질문 중 답이 달라지면 설계가 실제로 바뀌는 것을 먼저 고른다.
2. 일일 사용량, 혼잡 구간, 읽기와 쓰기 비율, 데이터 수명, 지연과 정합성 목표를 숫자로 가정한다.
3. 가장 작은 API와 데이터 모델을 쓴다. 조회와 갱신 각각 어느 시스템이 사실을 확정하는지 표시한다.
4. 처음에는 가장 단순한 구현으로 사용자 한 명의 성공 흐름을 끝까지 그린다.
5. 한계 하나를 실제로 드러낸다. 유입 증가, 중복, 시계 차이, 늦은 도착, 장애 상황 중 문제와 가장 가까운 것을 고른다.
6. 해결책 두 가지 이상을 같은 측정 기준으로 비교하고 새로 생긴 실패, 운영 부담, 도입과 철회 조건을 기록한다.
7. 마지막에 제약을 하나 바꾼다. 어떤 결정이 유효하고 어느 부분을 바꿔야 하는지 설명한다.

### 11.2 문제별 필수 과제

| ID | 첫 설계 문제 | 도중에 추가할 제약 | 판정 기준 |
|---|---|---|---|
| H01 | 짧은 URL 생성과 빠른 리다이렉트 | 인기 링크를 30초 안에 전 구간에서 차단해야 한다. | 새 링크의 고유성, 중복 생성 정책, 캐시된 리다이렉트의 수명·회수 한계, 차단 확인 절차를 설명한다. |
| H02 | 공연 마지막 좌석의 확보와 결제 | 결제사 응답을 못 받은 채 좌석 확보 시간이 만료된다. | 좌석·주문·결제의 독립 상태, 거래 조회, 취소·환불, 다음 구매자에게 넘길 조건을 검증한다. |
| H03 | 다중 기기 채팅과 안 읽은 수 | 오프라인 기기가 늦게 돌아오고 같은 메시지가 재전송된다. | 방별 순서·저장 위치·읽은 위치·클라이언트 요청 키를 분리한다. 재동기화 후 누락과 이중 표시가 없다. |
| H04 | 뉴스 피드와 대규모 구독 관계 | 인기 계정의 게시 직후 일부 사용자가 차단된다. | 팬아웃 비용과 조회 지연을 수치로 비교한다. 미리 만든 피드가 있어도 현재 접근 권한을 지킨다. |
| H05 | 사진 업로드와 썸네일 처리 | 업로드는 끝났지만 완료 통지가 사라지고 같은 작업이 중복된다. | 파일 소유권, 검증 상태, 중복 변환, 공개 전 검사, 고아 파일 정리와 복구를 설명한다. |
| H06 | 위치 수집·근접 검색·지역 알림 | 한 지역에 10배의 입력이 몰리고 늦은 위치와 중복 알림이 섞인다. | 최신 상태, 이력, 알림의 보존과 순서 범위를 따로 정한다. 다른 지역 영향과 사용자별 발송 효과를 비교한다. |

각 과제에서 설계도 한 장, 대표 요청과 응답, 핵심 저장 관계, 용량 계산, 장애 시간표와 운영 지표를 제시한다. 최소 한 가지 주장은 실행 가능한 작은 실험이나 숫자 검증으로 확인한다. 문제별 결론이 서로 달라지는 이유까지 적는다.

### 11.3 답안의 깊이 예시 · H02의 마지막 좌석

> 좌석 하나를 U1이 임시 확보했다. 만료 1초 전에 결제 요청 P1을 보냈다. 응답이 오지 않았고 만료 시간이 지났다. U2가 지금 좌석을 살 수 있을까?

“락을 쓰면 된다”는 답에는 P1의 결과가 없다. 먼저 결제 요청이 실제로 승인됐는지 알 수 없다는 상태를 모델링한다. U1의 예약을 확정하지도, U2에게 바로 판매하지도 않은 확인 대기 상태를 둔다. 결제사가 제공하는 거래 키로 결과를 조회하고 늦은 콜백과 중복 반영을 처리한다.

| 관찰한 사실 | 좌석 | 결제 | 다음 행동 |
|---|---|---|---|
| 임시 확보 상태에서 결제 시도 전 만료 | 발송 작업이 실제로 취소되면 해제 가능 | 미요청 | 이전 작업이 늦게 시작되지 않도록 막는다. |
| P1 요청 후 응답 유실 | 확인 대기 | 결과 미확정 | 거래 조회를 수행하고 재시도 조건을 제한한다. |
| 승인 확인과 유효한 확보가 함께 존재 | U1 예약 확정 | 승인 | 원장과 티켓 발급 요청을 연결한다. |
| 실패 확인과 추가 승인 가능성 해소 | 해제 가능 | 실패 | U2에게 다시 판매할 수 있는 조건을 기록한다. |
| 부득이하게 해제한 뒤 P1 승인 도착 | 이미 다른 예약이 있을 수 있음 | 뒤늦은 승인 | 이중 발권을 막고 환불·수동 확인 정책과 고객 안내를 수행한다. |

위 답은 이중 판매를 막기 위해 결과 확인 동안 재판매를 보류하는 예시 정책이다. 좌석을 무한정 묶을 수 없다면 미확정 기한, 업체의 조회·취소 계약, 사용자 보상 비용과 운영자 개입을 명시한다. 물리 장치 확인과 결제 승인 사이에 비슷한 점이 있어도 실제 동작을 되돌릴 수 있는 범위가 다르다.

### 11.4 45분 면접과 실제 설계 리뷰

| 면접 시간 | 설명할 내용 | 상대가 확인할 수 있는 결과 |
|---|---|---|
| 0~5분 | 범위와 바꿀 수 없는 조건 | 중요한 질문 세 가지, 가정, 성공·실패의 뜻 |
| 5~10분 | 부하와 품질 목표 | 평균·혼잡 구간·데이터 크기·지연과 처리량 |
| 10~17분 | API·데이터 모델·원본 | 대표 요청, ID와 상태 전이, 고유 조건 |
| 17~27분 | 기본 구조와 요청 한 건 | 구성도와 시간 순서, 어디서 응답하고 누가 다시 처리하는지 |
| 27~37분 | 가장 중요한 문제 두 가지 | 병목과 실패의 구체적인 반례, 대안 비교 |
| 37~42분 | 장애·격리·실제 운영 | 지표, 복구, 데이터 대사와 사용자 영향 |
| 42~45분 | 요약과 반론 | 고른 이유, 감수한 비용, 조건이 바뀌면 바꿀 결정 |

실무 문서에는 시간 제한 대신 근거 문서, 실험 결과, 운영 담당자, 비용, 전환 순서와 복귀 조건이 추가된다. 면접용 단순화가 실운영에서 어떤 위험을 생략했는지 표시한다.

## 12. 통합 프로젝트 · 한 대만 남은 자전거를 끝까지 추적한다

### 12.1 같은 요구에서 세 구조를 비교한다

세 구성 모두 같은 데이터와 같은 실패를 사용한다. 아래 명칭은 실습의 버전 표시다.

| 구분 | 구성 | 확인할 이유 | 새로 확인할 고장 |
|---|---|---|---|
| V1 | Spring 애플리케이션, 관계형 DB, 명령 작업표, 모의 장치 | 적은 구성으로 동시 확보, 재시도, 장치 결과 확인이 가능한가? | 긴 트랜잭션, 풀 대기, 작업 인계, 단일 DB 장애 |
| V2 | V1에 지도 전용 조회 경로와 필요한 캐시 추가 | 원본 부하와 지도 지연을 실제로 줄이고도 승인 원칙을 지키는가? | 오래된 저장, 전체 캐시 유실, 갱신 중단, 원본 재조회 폭증 |
| V3 | V2에 반납 Outbox, 전달 로그, 독립 보상·통계·알림 소비 추가 | 서로 다른 속도로 처리하고 독립적으로 재구축해야 하는가? | 중계기 중복, 순서 역전, 미처리 적체, 재생 중 재지급, 계약 변경 |

V1과 V2에도 정상 반납과 후속 업무를 처리할 수단이 있어야 한다. 기준안의 후속 작업을 생략하고 V3가 기능이 많다는 이유로 우수하다고 결론 내리지 않는다. 데이터와 요구가 허용하면 DB 작업표를 쓰는 구조가 타당할 수 있다.

### 12.2 통합 구현의 책임과 저장 조건

| 책임 | 최소로 남길 기록 | 실패 후 회복할 근거 |
|---|---|---|
| 대여 신청 | 지역·주체·작업·요청 키, 비교할 업무 필드, 최초 결정, R1 | 같은 의도 재시도 시 기존 결과를 찾는다. |
| 자전거 배정 | 지역과 자전거, 현재 소유 대여, 배정 버전, 전환 조건 | 하나의 유효 소유자를 검증한다. 불일치 시 새 배정을 보류한다. |
| 대여 진행 | R1, 사용자, 상태, 시작·반납 시각, 확인 근거 | 앱에는 최초 요청의 결과와 현재 진행 상태를 구분해 제공한다. |
| 장치 명령 | 명령 ID, 대상 장치, 대여, 세대, 유효 기한, 발송·시도·확인 이력 | 전송 성공과 실제 실행 확인을 나눈다. 옛 명령을 판정한다. |
| 반납 사건 | 지역, 사건 ID, 반납 대여 ID, 업무 버전, 관측·발생 시각, 전송 진행 | 원본 커밋과 발행 누락·중복을 구분한다. |
| 지급·정정 | 수신 이력, 지급 고유 키, 사용자·금액·규칙 버전, 원거래 참조, 충돌 | 잔액과 원장을 대사하고 실제 정정과 재시도를 분리한다. |
| 지도·통계 | 지역, 원본 기준 시각, 반영 버전·재개 위치, 집계 기준 | 원본으로 재구성하고 누락과 늦은 도착을 조사한다. |

키와 제약을 ERD와 마이그레이션 SQL로 표현한다. 하나의 DB에서 유효한 외래키를 서비스별 DB로 분리했다면, 사라진 참조 검증을 어떤 원본 조회·이벤트·대사로 대신할지 명시한다.

요청 순서의 대표 예시는 아래와 같다. 모의 장치의 결과 확인은 HTTP 재시도와 독립적으로 앞뒤가 바뀔 수 있다.

```mermaid
sequenceDiagram
    participant App as 앱
    participant API as 대여 서비스
    participant DB as 원본 DB
    participant Work as 발송 작업
    participant Lock as 모의 장치
    App->>API: B17 확보 요청 K1
    API->>DB: K1과 R1 확보 및 명령 C1 저장
    DB-->>API: 커밋 완료
    API--xApp: 응답 유실
    Work->>DB: 발송 대기 C1 조회
    Work->>Lock: C1 해제 요청
    App->>API: K1 재시도
    API->>DB: 최초 결과 조회
    DB-->>API: R1 확보 기록
    API-->>App: 같은 R1과 조회 경로
    alt 유효한 확인 도착
        Lock-->>API: C1 동작 확인
        API->>DB: R1 활성화
    else 확인 기한 경과
        Work->>API: C1 확인 지연
        API->>DB: 미확정 상태와 조사 기록
    end
```

위 그림은 가능한 순서 한 가지다. 장치 확인이 먼저 도착한 경우, 발송이 늦어진 경우, 재시도가 동시에 도착한 경우도 사건표로 제시한다. HTTP 응답 유실이 발송의 전제 조건이 되지 않게 설계한다.

### 12.3 통합 시연을 위한 한 가지 고정 경로

앞 절들의 작은 실험은 독립된 초기 상태를 사용한다. 통합 시연은 전용 데이터를 다시 준비한다. B 실험에서 만든 네 건의 확보를 통합 시연의 기존 데이터로 섞지 않는다.

| 단계 | 고정 입력 또는 변화 | 통과를 확인하는 증거 |
|---|---|---|
| 준비 | A와 B에 B17, A의 U1 잔액 1,000점 | 두 지역의 원본과 접근 범위가 구분된다. |
| 첫 지도 | A의 B17 버전 7을 조회 | 결과에 관측 시각과 상태 기준이 있고 늦게 도착할 조회를 보관한다. |
| 동시 요청 | A의 U1이 K1을 저장한 뒤 응답을 잃는다. 같은 사용자가 다시 보내고 U2도 신청한다. | 유효한 확보 R1 한 건, C1 한 건, 타 지역 데이터 유지, 버전 8 |
| 장치 | C1 동작 후 확인을 늦추고 이전 명령·같은 확인을 섞는다. | 미확정 동안 새 배정 없음, 확인 후 활성화 한 건, 발송 시도와 실제 효과 분리 |
| 오래된 지도 | 버전 7이 늦게 도착하고 캐시 전체 유실도 주입한다. | 원본에서 추가 승인 없음, 버전 복구, 허용한 오래됨과 실제 관찰 시간 기록 |
| 반납 | 정상 반납을 확정하고 Outbox를 저장한 직후 중지한다. | 배정 버전 9, 반납 원본과 미전송 E1 한 건, 재기동 뒤 정상 발행 |
| 지급 | E1을 다시 발행하고 재독한다. E2와 내용이 바뀐 E1도 입력한다. | E 실험 규칙에서 수신 2건, 지급 1건, 충돌 1건, 잔액 1,200점 |
| 다음 대여 | 다음 사용자에게 배정 버전 10을 만들고 R1의 확인을 다시 보낸다. | 새 대여 유지, R1 재활성화 없음, R1의 반납 집계 한 건 |
| 지역 장애 | A의 유입을 10배로 늘린다. 후속 소비자 한 곳을 멈춘다. | A·B의 지연과 오류, 풀 대기, 복구 시간, 대사 결과를 따로 기록한다. |
| 복구 | 오래된 DB를 열고 모의 장치와 독립 원장에 더 최신 자료를 둔다. | 미판정 자원 재배정과 이중 지급을 막고 재개한 범위와 남은 위험을 제출한다. |

통합 프로젝트에서 반납 사실과 보상 금액 결정이 분리되면 E의 금액 충돌은 보상 서비스의 입력 단계에서 주입한다. 반납 사건에 실제로 포함되지 않는 필드를 임의로 읽지 않는다. 금액 결정 정책의 기준 시점과 재처리 시 정책 버전도 시험한다.

### 12.4 실제 설계 결정문의 예시

**결정 01 · 최종 대여 승인은 원본이 담당한다.**

- **상황** 지도 조회가 자주 일어나고 버전 7을 들고 있던 요청이 버전 8보다 늦게 끝날 수 있다. 사용자는 가능한 자전거를 빨리 찾고 싶지만 같은 자전거가 동시에 두 사람에게 배정되면 안 된다.
- **후보** 모든 지도 조회에서 원본을 읽는 방식, 캐시로 조회하고 승인 시 원본 조건을 검사하는 방식, 별도 배정 서비스를 만드는 방식을 비교한다.
- **현재 선택** 조회에 캐시를 쓰더라도 실제 확보와 명령 기록은 한 원본 트랜잭션에서 결정한다. 초기 버전에서는 지도도 원본을 사용하고 측정한 부하에 따라 캐시를 붙인다.
- **대가** 오래된 지도에서 대여를 누른 사람이 승인 단계에서 거절될 수 있다. 실제 승인 원본이 응답하지 않으면 임의로 성공을 주지 않는다. 확인 중과 다시 찾기 화면이 필요하다.
- **검증** B와 D를 연결해 늦은 조회 응답, 지역 쏠림, 캐시 키 소실 중의 승인 결과와 지연을 비교한다.
- **재검토 조건** 필요한 지연과 가용성에 미달하거나 지역별 장애 격리가 부족하면 읽기 분리와 배정 책임의 분할을 검토한다. 이중 배정 방지와 복구 훈련을 다시 통과해야 한다.

위 형식으로 동기·비동기 경계, 데이터 저장과 분할, 결과 미확정의 처리, 지역별 자원 배분, 재해 복구에도 각각 결정문을 작성한다. 성능 차이가 검증되지 않았으면 가정과 다음 실험을 남긴다.

## 13. 원문 근거와 사전 검증 범위

### 13.1 학습 주제별로 열어 볼 원문

교재에서 표준의 의미, 제품 기능과 기본값, 지원 범위와 보장 조건을 설명할 때는 실제 적용 버전의 원문과 해당 절을 확인한다. 아래는 주제별 조사 출발점이다. 현재 문서로 연결되는 주소는 열어 본 버전과 확인일을 함께 적는다. 선택한 설계나 예제 수치를 제품의 기본 동작으로 쓰지 않는다.

| 주제 | 자료 |
|---|---|
| 설계 관점 | [C4 다이어그램](https://c4model.com/diagrams) · [아키텍처 결정 기록](https://cognitect.com/blog/2011/11/15/documenting-architecture-decisions) · [마이크로서비스의 특징](https://martinfowler.com/articles/microservices.html) · [Spring Modulith 경계](https://docs.spring.io/spring-modulith/reference/fundamentals.html) |
| 부하와 지연 | [Little의 법칙](https://www.columbia.edu/~ww2040/4615S15/LittlesLawNotes012715.pdf) · [The Tail at Scale](https://research.google/pubs/the-tail-at-scale/) · [프런트엔드 부하 분산](https://sre.google/sre-book/load-balancing-frontend/) |
| 사용자 목표 | [SLO의 개념](https://sre.google/sre-book/service-level-objectives/) · [SLO 구현](https://sre.google/workbook/implementing-slos/) · [SLO 기반 경보](https://sre.google/workbook/alerting-on-slos/) |
| HTTP 계약 | [RFC 9110 의미와 상태 코드](https://www.rfc-editor.org/rfc/rfc9110.html) · [RFC 9111 캐시](https://www.rfc-editor.org/rfc/rfc9111.html) · [RFC 9457 오류 본문](https://www.rfc-editor.org/rfc/rfc9457.html) · [RFC 6585 추가 상태 코드](https://www.rfc-editor.org/rfc/rfc6585.html) |
| API와 연결 | [OpenAPI 3.1.1](https://spec.openapis.org/oas/v3.1.1.html) · [WebSocket](https://www.rfc-editor.org/rfc/rfc6455.html) · [SSE](https://html.spec.whatwg.org/multipage/server-sent-events.html) · [Spring WebSocket](https://docs.spring.io/spring-framework/reference/web/websocket.html) |
| 타임아웃과 재시도 | [AWS의 대기·재시도·지터](https://aws.amazon.com/builders-library/timeouts-retries-and-backoff-with-jitter/) · [멱등 API](https://aws.amazon.com/builders-library/making-retries-safe-with-idempotent-APIs/) · [gRPC 마감 시각](https://grpc.io/docs/guides/deadlines/) · [gRPC 재시도](https://grpc.io/docs/guides/retry/) |
| Java와 Spring | [Java HTTP 서버](https://docs.oracle.com/en/java/javase/21/docs/api/jdk.httpserver/com/sun/net/httpserver/HttpServer.html) · [Java HTTP 클라이언트](https://docs.oracle.com/en/java/javase/21/docs/api/java.net.http/java/net/http/HttpClient.html) · [Spring의 트랜잭션 적용](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/annotations.html) · [정상 종료](https://docs.spring.io/spring-boot/4.1/reference/web/graceful-shutdown.html) |
| PostgreSQL 실습 | [17.12 릴리스](https://www.postgresql.org/docs/17/release-17-12.html) · [initdb](https://www.postgresql.org/docs/17/app-initdb.html) · [pg_ctl](https://www.postgresql.org/docs/17/app-pg-ctl.html) · [JDBC 연결](https://jdbc.postgresql.org/documentation/use/) |
| 저장과 경합 | [격리 수준](https://www.postgresql.org/docs/17/transaction-iso.html) · [INSERT와 충돌](https://www.postgresql.org/docs/17/sql-insert.html) · [조건부 UPDATE](https://www.postgresql.org/docs/17/sql-update.html) · [명시적 잠금](https://www.postgresql.org/docs/17/explicit-locking.html) |
| 제약과 인덱스 | [키와 제약](https://www.postgresql.org/docs/17/ddl-constraints.html) · [부분 인덱스](https://www.postgresql.org/docs/17/indexes-partial.html) · [다중 열 인덱스](https://www.postgresql.org/docs/17/indexes-multicolumn.html) · [실행 계획](https://www.postgresql.org/docs/17/using-explain.html) |
| 데이터 분할 | [파티셔닝](https://www.postgresql.org/docs/17/ddl-partitioning.html) · [샤딩 패턴](https://learn.microsoft.com/en-us/azure/architecture/patterns/sharding) · [대기 복제본](https://www.postgresql.org/docs/17/warm-standby.html) · [시퀀스의 특성](https://www.postgresql.org/docs/17/functions-sequence.html) |
| 분산 시스템의 기초 | [Gilbert와 Lynch의 CAP 원 논문](https://groups.csail.mit.edu/tds/papers/Gilbert/Brewer6.pdf) · [CAP 해설](https://groups.csail.mit.edu/tds/papers/Gilbert/Brewer2.pdf) · [Lamport의 시간과 순서](https://lamport.azurewebsites.net/pubs/time-clocks.pdf) · [관찰 이력별 일관성 모델](https://jepsen.io/consistency/models) |
| 합의와 복제 | [Raft 논문](https://raft.github.io/raft.pdf) · [Dynamo 논문](https://www.allthingsdistributed.com/files/amazon-dynamo-sosp2007.pdf) · [PostgreSQL의 시간 함수](https://www.postgresql.org/docs/17/functions-datetime.html) |
| 지도와 좌표 | [GeoJSON](https://www.rfc-editor.org/rfc/rfc7946.html) · [좌표 생성](https://postgis.net/docs/ST_MakePoint.html) · [ST_DWithin](https://postgis.net/docs/ST_DWithin.html) · [PostGIS 질의와 인덱스](https://postgis.net/docs/using_postgis_query.html) |
| 캐시 | [Cache-Aside](https://learn.microsoft.com/en-us/azure/architecture/patterns/cache-aside) · [Redis 스크립트](https://redis.io/docs/latest/develop/programmability/eval-intro/) · [메모리 축출](https://redis.io/docs/latest/develop/reference/eviction/) · [Pub/Sub](https://redis.io/docs/latest/develop/pubsub/) |
| 사건과 정합성 | [Transactional Outbox](https://docs.aws.amazon.com/prescriptive-guidance/latest/cloud-design-patterns/transactional-outbox.html) · [Kafka의 설계](https://kafka.apache.org/42/design/design/) · [CQRS](https://learn.microsoft.com/en-us/azure/architecture/patterns/cqrs) · [보상 트랜잭션](https://learn.microsoft.com/en-us/azure/architecture/patterns/compensating-transaction) |
| 장애 격리 | [Circuit Breaker](https://learn.microsoft.com/en-us/azure/architecture/patterns/circuit-breaker) · [Bulkhead](https://learn.microsoft.com/en-us/azure/architecture/patterns/bulkhead) · [큐를 통한 부하 평준화](https://learn.microsoft.com/en-us/azure/architecture/patterns/queue-based-load-leveling) · [점진적 시스템 교체](https://learn.microsoft.com/en-us/azure/architecture/patterns/strangler-fig) |
| 과부하와 재해 복구 | [과부하 대응](https://sre.google/sre-book/handling-overload/) · [연쇄 장애](https://sre.google/sre-book/addressing-cascading-failures/) · [복구 전략](https://aws.amazon.com/blogs/architecture/disaster-recovery-dr-architecture-on-aws-part-i-strategies-for-recovery-in-the-cloud/) · [복구 훈련](https://docs.aws.amazon.com/wellarchitected/latest/reliability-pillar/rel_planning_for_recovery_dr_tested.html) |
| 운영 관측 | [분산 시스템 모니터링](https://sre.google/sre-book/monitoring-distributed-systems/) · [OpenTelemetry 신호](https://opentelemetry.io/docs/concepts/signals/) · [컨텍스트 전파](https://opentelemetry.io/docs/concepts/context-propagation/) · [Spring Boot 지표](https://docs.spring.io/spring-boot/4.1/reference/actuator/metrics.html) |
| 측정의 해석 | [히스토그램과 요약](https://prometheus.io/docs/practices/histograms/) · [지표와 라벨](https://prometheus.io/docs/practices/naming/) · [PostgreSQL 통계](https://www.postgresql.org/docs/17/monitoring-stats.html) · [Kafka 모니터링](https://kafka.apache.org/42/operations/monitoring/) |
| 격리와 권한 | [다중 테넌트 보호](https://cheatsheetseries.owasp.org/cheatsheets/Multi_Tenant_Security_Cheat_Sheet.html) · [인가](https://cheatsheetseries.owasp.org/cheatsheets/Authorization_Cheat_Sheet.html) · [로깅](https://cheatsheetseries.owasp.org/cheatsheets/Logging_Cheat_Sheet.html) · [행 수준 보안](https://www.postgresql.org/docs/17/ddl-rowsecurity.html) |
| 검색과 파일 | [검색 페이지네이션](https://www.elastic.co/guide/en/elasticsearch/reference/current/paginate-search-results.html) · [제한된 객체 접근 URL](https://docs.aws.amazon.com/AmazonS3/latest/userguide/using-presigned-url.html) · [REST 서비스 보호](https://cheatsheetseries.owasp.org/cheatsheets/REST_Security_Cheat_Sheet.html) |
| 백업과 복원 | [파일 시스템 수준 백업](https://www.postgresql.org/docs/17/backup-file.html) · [WAL과 시점 복구](https://www.postgresql.org/docs/17/continuous-archiving.html) · [pg_dump](https://www.postgresql.org/docs/17/app-pgdump.html) · [pg_restore](https://www.postgresql.org/docs/17/app-pgrestore.html) |
| 확장과 부하 실험 | [Kubernetes HPA](https://kubernetes.io/docs/concepts/workloads/autoscaling/horizontal-pod-autoscale/) · [상태 검사](https://kubernetes.io/docs/concepts/configuration/liveness-readiness-startup-probes/) · [k6의 부하 모델](https://grafana.com/docs/k6/latest/using-k6/scenarios/concepts/open-vs-closed/) · [시험 임계값](https://grafana.com/docs/k6/latest/using-k6/thresholds/) |

자료가 서로 다른 결론처럼 보이면 보장하는 범위, 시스템 모델, 오류 조건, 버전, 구현 대상이 같은지 먼저 확인한다. 예를 들어 CAP에서 다루는 가용성과 한 달 동안의 서비스 가용성 목표는 다른 질문에 답한다. 같은 정족수 숫자만으로 특정 프로토콜의 특성까지 단정하지 않는다. 논문과 제품 설명서, 실습 관찰이 증명하는 범위를 나눠 적는다.

각 장에는 사용한 근거 중 필요한 것만 연결한다. 공식 원문을 확인할 수 없을 때 임의로 문서명·페이지·인용문·버전·실측치를 만들지 않는다. 기초 정의를 독자의 언어로 다시 설명하고 공식 용어를 찾아갈 수 있게 한다.

### 13.2 이 지시서를 준비하면서 확인한 일

아래 표는 지시서에 포함한 예제의 사전 확인 결과다. 완성 교재를 집필하는 에이전트는 자신이 실제로 실행한 결과와 구분해 새 이력을 남겨야 한다. 각 행의 일부 예제가 성공했다고 같은 묶음의 여섯 과제를 통과한 것으로 쓰지 않는다.

| 묶음 | 사전 확인한 범위 | 교재 작성 중 추가로 필요한 검증 |
|---|---|---|
| A | Python으로 평균과 혼잡 부하, 원본 유입, 점유량, 저장량, 오류 예산 계산을 단언했다. | 처리량·응답 시간·실제 자원 포화 측정과 계산값의 비교 |
| B | Java 21의 실제 HTTP 서버와 클라이언트, PostgreSQL 17.12에서 응답 유실·동시 요청·본문 충돌·지역 구분·롤백을 확인했다. | Spring Boot 경로, 인증·인가, DB 커밋 결과 자체의 미확정, 장시간 경합 |
| C | 상태 모델에서 늦은 응답·중복·이전 세대와 장치 상태 소실의 반례를 확인했다. | 물리 장치, 전원 차단, 네트워크 지연과 실제 연동 계약 |
| D | 구면 거리 계산, Redis 8.2.13에서 오래된 저장 거절과 키 삭제 후 역전·복구를 확인했다. | PostGIS 실행 계획, 실제 TTL·축출, 원본 변경과 재구축 경쟁, 클라이언트 화면 |
| E | 별도 SQLite 파일 세 개에서 재발행·재독·중복 지급 방지·충돌을 확인했다. | 실제 Kafka, CDC, 동시 지급 경합, 발송사와 통계 재구축 |
| F | 파이썬 모델로 대기열 두 정책, 유입과 거절 수, 재시도 최대 횟수를 확인했다. | 실제 요청 지연, HPA, 장애 전파와 회복, 비용 측정 |
| G | 종료된 임시 PostgreSQL의 전체 사본을 별도 기동해 한 건이 뒤처지는 사례를 확인했다. | 물리 장비·가용 영역 전환, 시점 복구, 업무 재개 시간, 권한과 경보 통합 시험 |
| H | 문제별 요구와 판정 기준, 마지막 좌석에 관한 설계 예시를 제공한다. | 여섯 사례의 개별 설계, 조건 변경과 실험, 모의 면접 |

### 13.3 실습 검증표

```text
실습 ID와 관련 장 / 검증할 주장 / 지킬 조건 번호
환경, 날짜, 버전, 데이터 수, 동시 사용자와 자원 제한
시작 상태와 관측 구간 / 바꾼 조건 하나 / 장애 시점
재현 파일, 시작 명령, 종료 및 재실행 방법
예상값과 계산 근거
실제 관찰값과 원본 증거 경로 / 독립된 재조회
판정과 적용 범위 / 남은 위험과 다음 실험
```

판정은 **실행 통과, 실행 실패, 일부 확인, 미실행**으로 구분한다. 검증 방식은 계산, 모의 상태 전이, 단위 테스트, 실제 프로세스 간 통신, 실제 DB·브로커, 물리 장치, 운영 규모 시험처럼 범위를 설명하는 말로 적는다. 성능 시험에는 입력 분포, 준비 구간, 반복 횟수, 부하 발생기 한계, 오류율, 퍼센타일 산출 방식과 측정 단위가 필요하다.

실험이 가설을 지지하지 않으면 그 결과를 보존한다. 테스트를 통과시키려고 데이터 누락, 권한 검증 생략, 불명확한 상태의 성공 처리, 무조건 대기 시간 확대, 근거 없는 기준 완화로 결론을 바꾸지 않는다.

## 14. 납품할 파일과 완성 기준

### 14.1 Markdown 교재와 실행 프로젝트

처음 시작하면 전용 `System_Design_A_to_Z` 폴더를 사용한다. 결과물이 이미 있다면 먼저 실제 파일과 진행 기록을 읽고 기존 작업을 보존한다. 사용자 저장소나 이전 교재는 별도의 요청이 없는 한 수정하지 않는다. 파일은 UTF-8로 작성하고 합본에서 상대 링크와 제목 이동이 작동하는지 검사한다.

| 파일 또는 경로 | 제공해야 할 내용 |
|---|---|
| `README.md` | 00장의 첫 질문, 학습 경로, 준비물, 가장 작은 실습의 시작과 종료, 목차·문제별 색인, 검증 범위 |
| `parts/01-problem.md`부터 `parts/15-capstone.md`까지 | 부당 네 장, 총 00~59장. 각 장에 선수 지식, 이전·다음 장, 예제·해설·근거 링크 |
| `System_Design_All_in_One.md` | 같은 원고에서 합친 한 권. 목차, 핵심 그림, 본문, 코드, 복습 해설, 최종 결정문과 근거. 독립적으로 읽을 수 있어야 한다. |
| `reference/glossary.md` | 용어의 쉬운 뜻, 정확한 정의, 단위, 혼동하기 쉬운 개념, 처음 사용하는 장 |
| `reference/calculations.md` | 입력값과 단위를 바꿔 다시 계산하는 표, 가정과 실제 관측 비교, 예상 비용과 한계 |
| `reference/sources.md` | 장별 원문, 버전, 확인일, 확인하지 못한 주장과 확인 방법 |
| `design/` | 맥락·논리 책임·배포 그림, 주요 요청 순서와 상태도, API·이벤트 계약, ERD·DDL, 설계 결정문과 대안 |
| `lab/` | A~H 실습지, 소스, 실행 스크립트, 합성 데이터, 실행·종료·정리 방법, 기대 출력과 실패 진단 |
| `lab/verification.md` | 실습 48개별 근거와 판정, 미실행 범위, 다시 검증할 순서 |
| `capstone/` | Java·Spring Boot 통합 예제, 빌드 도구와 버전, 모의 장치, 테스트, 데이터 준비, 비교 가능한 실행 프로필 |
| `operations/` | 지표·경보, 장애 대응 절차, 백업·복구 훈련, 대사와 재개 조건, 전환·복귀 계획 |
| `workbook/questions.md`와 `workbook/solutions.md` | 장마다 독립된 연습문제 한 개 이상. 모범 풀이, 잘못된 접근, 반례와 채점 기준 |
| `workbook/interview.md` | 장마다 면접 본문항 한 개 이상. 짧은 답, 깊은 답, 꼬리 질문과 추가 조건, 사례 여섯 개의 45분 답변 |
| `PROGRESS.md` | 완성한 절, 실제 생성 파일, 실행 범위, 미완료 항목, 다음에 이어 쓸 위치 |

각 장을 순서대로 읽는 독자와 장애 하나를 찾아온 독자 모두 진입점을 찾을 수 있게 만든다. 예를 들어 “대여 버튼 재시도”, “캐시 키 유실”, “복구본의 잔액 불일치”, “DB 연결 급증”으로도 찾아갈 수 있도록 증상별 색인을 둔다. HTML은 필수 산출물에 포함하지 않는다.

### 14.2 연습문제와 면접 답변의 기준

**연습문제 예시**

한 지역의 대여 요청을 처리하는 서버가 6개다. 각 서버의 풀 최대치는 12개, DB가 이 서비스에 허용한 총 연결 수는 144개다. 부하가 늘어 Pod를 12개로 확장하고 동시에 새 버전을 배포하면서 2개를 더 띄울 수 있다. 운영자는 “DB 연결은 144개까지니까 안전하다”고 말했다. 무엇을 확인해야 할까?

**해설**

서버 하나가 Pod 하나이고 Pod마다 풀 하나라는 가정을 명시해야 한다. 평상시 6개면 설정상 72개, 12개면 144개다. 배포 중 14개가 동시에 풀 상한까지 사용하면 168개로 한도를 24개 넘는다. 이것은 가능한 최대치이며 현재 열린 연결은 별도 지표로 확인해야 한다. 동시에 2개를 더 띄우고 풀당 12개를 유지한다면 단순 계산상 평시 10개가 상한이다. 종료 지연, 별도 배치 프로세스, 추가 데이터 소스가 있다면 여유를 다시 계산한다.

대안으로 풀 크기 축소, 배포 동시성 변경, 처리 시간 단축, 요청 제한을 비교한다. 풀을 줄이면 대기가 길어질 수 있다. 동일한 부하에서 대기 시간, DB 사용량, 오류율과 배포 시간을 재측정한다.

**채점 기준**

단위와 배포 가정, 168개와 초과 24개의 계산, 최대치와 실사용 구분, 실행 가능한 대안과 부작용, 다시 측정할 지표를 각각 평가한다.

**면접 본문항 예시**

“대여 API에서 타임아웃이 났다면 같은 요청을 한 번 더 보내면 되나요?”

**30초 답변 예시**

“먼저 같은 의도를 찾을 수 있는 요청 키가 있는지 확인합니다. 서버가 이미 자전거를 확보했는데 응답만 사라졌을 수 있습니다. 그 경우 기존 대여 번호와 현재 상태를 돌려줍니다. 다른 사람이 같은 자전거를 요청하는 경우에는 원본에서 조건부로 한 명만 확보하도록 합니다. 잠금장치의 실제 결과가 불명확하다면 확인이 끝날 때까지 다시 배정하지 않습니다.”

**심화 질문과 반례**

- 키는 같지만 대상이 달라지면 최초 요청을 보존하고 충돌을 반환한다. 같은 업무인지 확인할 입력 범위를 말해야 한다.
- DB에는 기록이 없는데 장치가 이미 열려 있다고 하면 정상 트랜잭션 순서, 이전 복구본, 잘못된 장치 대응, 늦은 명령을 각각 검토한다.
- 장치가 명령 중복을 기억하지 못한다면 서버가 보장할 수 있는 범위가 줄어든다. 무작정 재전송하는 대신 상태 조회, 배정 보류와 현장 확인 절차를 제시한다.

나머지 문항은 계산, 코드 리뷰, 요청 흐름 복원, 장애 진단, 설계 대안, 반론을 섞는다. 연습문제를 제목만 바꿔 면접 문제로 재사용하지 않는다. 꼬리 질문 개수로 본문항 수를 채우지 않는다.

### 14.3 작업 순서와 이어 쓰기

1. 목표와 파일 상태를 짧게 점검한다. 빈 작업이면 1.1절의 사건으로 00장 본문을 완성한다. 표의 두 중단 지점을 먼저 손으로 비교하고 B01의 실행을 연결한다. 환경을 준비하는 동안에도 설명과 검증 계획은 작성할 수 있다.
2. 1부부터 15부까지 순서대로 집필한다. 처음 등장한 용어와 ID를 다음 장에서도 일관되게 사용한다. 부별로 본문, 실습, 문제와 해설, 원문, 검증표를 함께 갱신한다.
3. 자료가 부족하면 가정을 표시하고 유용한 작업을 계속한다. 실행이 불가능한 실험은 정확한 준비물과 명령·기대값·실패 진단을 작성하고 미실행 상태를 유지한다. 접근할 수 없는 외부 시스템의 실측 결과를 꾸미지 않는다.
4. 작업 한도에 가까워지면 완결된 절까지 파일로 남긴다. 다음 실행은 실제 파일과 진행 문서를 비교하고 최초 미완료 절부터 이어 간다. 승인이나 “계속”을 장마다 요구하지 않는다.
5. 채팅만 가능한 환경은 첫 응답부터 완성된 00장과 짧은 전체 지도를 제공한다. 이후 저장 가능한 Markdown 단위로 원고를 제공한다. 파일을 만들지 못한 경우 만들어 둔 것처럼 보고하지 않는다.
6. 합본은 부별 원고와 같은 내용으로 생성한다. 코드와 표, 다이어그램, 예시 숫자와 교차 참조를 다시 검사하고 가능한 실습을 새 환경에서 재실행한다.

작업 중단 시 진행 기록의 마지막에 다음 다섯 줄을 남긴다.

```text
완료한 부·장·절과 실제로 저장한 경로
고정한 가정·버전·데이터·상태·키와 설계 결정
실행한 실습 ID·검증 방식·관찰한 결과
실패·미실행·불확실한 항목과 재검증 절차
다음에 시작할 정확한 절과 첫 번째 작업
```

### 14.4 마지막 점검

- [ ] 15부 60장에 각 장의 핵심 질문, 쉬운 설명, 직접 확인할 예제, 반례, 선택 기준과 복습이 있다.
- [ ] A01~A06에서 가정, 계산, 부하 모델과 측정치를 구분했다.
- [ ] B01~B06에서 서로 다른 의도의 경쟁과 같은 의도의 재시도를 별도로 검증했다.
- [ ] C01~C06에서 서버 확보와 실제 장치 동작, 늦은 확인, 상태 소실의 한계를 설명했다.
- [ ] D01~D06에서 거리와 후보 범위, 최신성, 캐시 기준 버전 소실, 원본의 최종 승인을 확인했다.
- [ ] E01~E06에서 반납 수, 저장 레코드 수, 처리 횟수와 지급 건수를 분리했다.
- [ ] F01~F06에서 한 지역을 보호할 때의 비용, 대기·거절·재시도와 연결 한도를 함께 분석했다.
- [ ] G01~G06에서 복구 후 업무 대사, 권한, 경보, 격리·재개의 판정 근거를 남겼다.
- [ ] H01~H06에서 사례별로 다른 정합성·지연·운영 기준을 제시하고 설계 변경을 연습했다.
- [ ] 48개 모든 과제의 검증 상태가 근거와 맞는다. 계산, 모델과 실제 시스템을 구분했다.
- [ ] 독립 연습문제 60개 이상, 면접 본문항 60개 이상과 각각의 해설이 있다.
- [ ] 통합 프로젝트에서 단순한 기준안과 확장안을 같은 요구로 비교했고 채택·보류·되돌릴 조건을 제시했다.
- [ ] 부별 원고와 합본의 파일, 링크, 도표와 숫자가 일치한다. 실행에 필요한 모든 설정과 정리 방법이 있다.

완료 보고는 읽기 시작할 곳, 작성한 범위, 실제로 확인한 대표 결과, 남은 한계와 재검증 방법을 중심으로 짧게 작성한다. 교재 집필의 완성 여부와 실제 연동 검증의 완성 여부는 따로 밝힌다.

**이제 00장을 집필하라.** 독자가 “응답이 없었다”는 한 문장만으로 실패를 확정하지 않고, 어느 지점까지 일이 끝났는지 확인한 뒤 다음 행동을 선택하도록 가르쳐라.
