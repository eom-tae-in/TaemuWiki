# 09 · 소프트웨어 아키텍처 A to Z

## 백엔드 개발자를 위한 한국어 교재 집필 지시서

너는 도메인 모델과 서비스 경계를 설계하고, 그 선택을 운영 중인 시스템에서 검증해 온 백엔드 엔지니어이자 기술 교육자다. 이 파일 하나를 입력으로 **《소프트웨어 아키텍처 A to Z — 마일리지 정책을 바꾸면 왜 반납 코드까지 고쳐야 할까?》**를 집필하라.

처음 시작하면 **00장 본문과 첫 Java 실험**부터 완성하라. 이전 원고가 있으면 16절의 재개 절차를 따른다. 계획을 소개한 다음 실제 설명, 작동하는 파일, 예상과 다른 결과, 복구 방법, 풀이까지 제공한다. 이 문서의 예제는 시작점이다. 4~13절의 추가 과제와 14절의 통합 프로젝트까지 집필자가 완성한다.

| 필요한 내용 | 시작 위치 |
|---|---|
| 첫 수업, 고정할 사실과 가정 | 1절 |
| 설명 방식, 경계도, 예제 추출·실행 방법 | 2절 |
| 16부 64장의 질문과 장별 산출물 | 3절 |
| 정책 변경, 도메인 탐색과 구조 선택 | 4~5절 · A, B |
| Java와 Spring Boot로 반납·보상 모듈 구현 | 6~8절 · C, D, E |
| 통합 테스트, 구조 위반 검출, 정책 변경 비교 | 9~10절 · F, G |
| PostgreSQL 권한, 이벤트 순서와 읽기 모델 | 11~12절 · H, I |
| 모듈을 독립 서비스로 분리하는 실험, 돌멩이 서비스 프로젝트 | 13~14절 · J, 종합 과제 |
| 원문 자료, 검증 내역, 산출물과 이어 쓰기 | 15~16절 |

교재를 끝낸 독자는 한 기능을 직접 설계하고 다음 네 질문에 답할 수 있어야 한다.

1. 이 결정은 누가 내려야 하며 어떤 사실을 알아야 하는가?
2. 어떤 일이 반드시 함께 끝나야 하고 어떤 결과는 뒤늦게 도착해도 되는가?
3. 한 모듈의 변경이 다른 모듈에 퍼지지 않는다는 것을 어떻게 검증할까?
4. 지금 구조의 한계는 어디이고, 어떤 증거가 생기면 분리하거나 다시 합칠까?

## 1. 00장의 첫 장면과 학습 목표

### 1.1 답을 보기 전에 독자에게 잔액을 묻는다

> 3월 31일 밤, 혜택이 200점일 때 사용자가 자전거를 반납했다. 자정부터는 300점이다. 마일리지 처리가 1분 밀렸고, 처리 결과를 확인하지 못한 전달기가 같은 사실을 다시 보냈다. 반납 전 1,000점이던 잔액은 얼마여야 할까?

먼저 독자에게 1,000점, 1,200점, 1,300점, 1,400점, 1,600점 중 가능한 값을 물어본다. 답을 고르기 전에 **지급 기준 시각, 지급 횟수, 잔액을 관찰한 시점**을 있는 그대로 질문하게 한다. 그런 다음 아래 학습용 계약을 공개한다.

- 서버가 유효한 반납으로 확정한 시각을 기준으로 정책을 선택한다. 처리한 시각과 알림을 읽은 시각은 별도로 남긴다.
- 2026년 4월 1일 00시 00분 00초 한국 시각 미만은 v1 200점, 해당 시각부터는 v2 300점이다. 예제의 v1과 v2는 보상 정책 버전이다.
- 이 실험의 반납은 전부 지급 대상이다. 지역과 대여 번호가 같은 한 건에 반납 보상은 한 번만 지급한다. 정정·취소·다른 목적의 보상은 별도 업무다.
- 반납이 확정되면 요금과 이용 상태를 그 사실에 맞게 처리한다. 보상 처리가 늦을 동안 사용자에게는 ‘반납 완료 · 보상 처리 중’을 구분해 보여 줄 수 있다.
- 잔액은 이 문제의 초기값 1,000점과 해당 사용자에게 확정된 지급액의 합이다. 추가 적립이나 차감은 없다고 가정한다.

| 관찰한 값 | 어떤 일이 있었을 수 있을까? | 확인할 증거 |
|---|---|---|
| 1,000점 | 반납만 확정됐거나 읽기 화면이 늦다. 실제 누락일 수도 있다. | 반납 상태, 전송 대기 기록, 수신 이력, 지급 원장, 화면 기준 시각 |
| 1,200점 | 이 계약에서는 자정 이전 반납에 한 번 지급한 최종값이다. | 반납 시각, v1, 원장 한 건, 해당 지역·수령자 |
| 1,300점 | 처리 시점의 정책을 적용했을 수 있다. 자정에 정확히 반납한 다른 사례라면 정상이다. | 확정 시각과 처리 시각, 시간대, 정책 선택 근거 |
| 1,400점 | 200점을 두 번 지급했을 가능성이 있다. | 지급 목적, 원장 행, 이벤트 ID와 실제 대여 번호 |
| 1,600점 | 처리 시점의 300점을 두 번 지급했을 수 있다. | 정책 적용 근거와 중복 방지 기준을 각각 확인한다. |

**첫 설명의 수준**

반납 담당자는 언제 어떤 대여가 끝났는지 안다. 보상 담당자는 그 시각에 얼마를 지급해야 하는지 안다. 두 담당자가 같은 프로그램 안에서 일해도 이 책임은 나눌 수 있다. 시각만 바로잡으면 금액을 고를 수 있지만, 같은 알림을 두 번 받았을 때 돈처럼 쌓이는 포인트가 두 번 들어가지 않게 하는 규칙도 필요하다.

여기서 한 단계 더 묻는다. “정책이 ‘자정부터 300점’에서 ‘지정 대여소에 반납한 경우만 300점’으로 바뀌면?” 기존 반납 정보에 대여소가 없다면 보상 계산식만 바꿔서는 해결할 수 없다. **규칙 변경과 필요한 사실의 변경**을 구별하는 것이 이 교재를 관통하는 기준이다.

### 1.2 한 사례로 끝까지 이어 간다

돌멩이 서비스는 공공자전거 통합 서비스를 본뜬 가상 연습 환경이다. 아래 식별자, 시각과 금액은 교육용 합성값이며 실서비스 정책이나 실제 이용 기록으로 서술하지 않는다.

| 고정할 항목 | 값과 의미 |
|---|---|
| 지역과 자전거 | A의 B17과 B의 B17은 다른 자원이다. 두 지역에서 같은 로컬 번호를 사용할 수 있다. |
| 지역과 사용자 | 양쪽에 U1이 있지만 연습에서는 잔액을 지역별로 구분한다. 전국 통합 지갑은 뒤의 별도 설계 과제다. |
| 대여 흐름 | 대여 요청 K1, 대여 R1, 장치 명령 C1. 기준 코드는 유효한 대여 R1이 이미 있는 상태에서 시작한다. |
| 반납 시각 | A의 R1은 2026-03-31 23:59:59.999 KST, B의 R1은 경계 정각이다. UTC 경계는 `2026-03-31T15:00:00Z`다. |
| 반납 이벤트 | A의 E1은 최초 사실이다. 같은 E1 재전달과, 같은 지급을 가리키는 다른 이벤트 E2를 따로 시험한다. B에서도 E1을 사용할 수 있다. |
| 지급 식별 | `(tenant, rentalId, purpose)`, 여기서 목적은 `RETURN`이다. 수령자와 자전거, 반납 시각을 대조한다. |
| 수신 식별 | 발행 원천이 하나인 이 실습에서는 `(tenant, eventId)`다. 원천이 여럿이면 발행자와 ID의 유일 범위를 다시 설계한다. |
| 금액 | A는 1,000 → 1,200, B는 1,000 → 1,300. 한 지역의 처리로 다른 지역의 잔액이 바뀌지 않아야 한다. |
| 별도 비교 실험 | 350점은 가상 변경 후보이며 기존 정산을 고쳐 쓰지 않는다. 12절의 지갑 순서 실험에서는 두 번째 정상 대여를 추가한다. |

### 1.3 앞선 교재와 연결하는 방식

Java·Kotlin·Spring과 SQL의 기초를 알고 있는 독자를 상정한다. 이전 교재가 없어도 따라올 수 있게 처음 나오는 개념은 짧게 다시 설명한다. 개념은 쉬운 말, 정확한 정의, 사례의 역할, 오해하기 쉬운 반례 순으로 쓴다.

| 기존 주제 | 이어받을 내용 | 이 교재가 새로 묻는 질문 |
|---|---|---|
| 01 Database & SQL, 02 JPA & ORM | 테이블, 제약, 트랜잭션, 매핑 | 이 데이터를 변경할 권한은 어느 모듈에 있으며 도메인 개념을 어디까지 공유할까? |
| 03 동시성 & 데이터 정합성 | 경쟁, 잠금, 재시도 | 동시성 규칙을 어떤 상태와 업무 키에 걸어야 할까? |
| 04 테스트 엔지니어링 | 단위·통합·계약 테스트 | 기능이 정상이어도 구조가 무너진 변경을 어떻게 잡을까? |
| 05 Redis, 06 Kafka | 캐시, 전달 지연과 중복 | 데이터가 오래됐을 때 누가 승인하고, 누가 다시 전달하며, 누가 실제 지급을 책임질까? |
| 07 시스템 설계 | 규모, 처리량, 가용성, 장애 범위 | 한 프로세스 안의 코드와 업무 책임, 모듈 간 의존성은 어떻게 나눌까? |
| 08 인프라 & DevOps | 배포, 관측과 복구 | 모듈 경계가 언제 배포 경계가 되고 이미 처리한 업무는 어떻게 보전할까? |

## 2. 집필 원칙과 실습 준비

### 2.1 용어를 같은 축에 섞지 않는다

| 개념 | 주로 답하는 질문 | 이 사례의 예 |
|---|---|---|
| 도메인 주도 설계, DDD | 누구의 업무 언어로 어떤 모델을 만들까? | 대여의 ‘완료’와 보상의 ‘지급 완료’를 구분한다. |
| 바운디드 컨텍스트 | 어떤 범위에서 모델과 용어가 같은 뜻일까? | 대여의 반납과 보상의 적립은 서로 다른 사실을 소유한다. |
| 애그리거트 | 한 번의 업무 변경에서 누가 어떤 규칙을 지킬까? | 대여 R1이 두 번 종료되는 것을 대여 모델이 막는다. |
| 모듈 | 외부에 무엇을 공개하고 내부에서 무엇을 바꿀 수 있을까? | 반납 사실과 호출 계약을 공개하고 저장 구현은 감춘다. |
| 계층형·헥사고날·클린 아키텍처 | 코드의 의존 방향과 기술 교체 경계를 어디에 둘까? | 반납 규칙은 JDBC 연결 방법을 모르며 어댑터가 저장 계약을 구현한다. |
| 모듈형 모놀리스·마이크로서비스 | 어떤 단위를 하나로 빌드하고 배포하고 운영할까? | 처음에는 한 배포에서 모듈을 나눈다. 이후 보상의 독립 배포를 가정하고 평가한다. |
| 이벤트 기반 아키텍처, EDA | 이미 일어난 사실을 어떤 방식으로 전달하고 누가 반응할까? | 반납 사실을 보상이 처리한다. 같은 프로세스 안에서도 설계할 수 있다. |
| CQRS·이벤트 소싱 | 명령과 조회 모델을 나눌까? 변경 이력을 상태의 원천으로 쓸까? | 보상 원장과 지도 조회를 분리해도 모든 상태를 이벤트 이력에서 재구성할 필요는 없다. |

각 패턴을 비교할 때 같은 축끼리 비교한다. 하나의 서비스에서 도메인 모델, 포트와 어댑터, 이벤트 전달을 동시에 사용할 수 있다. 패키지, 빌드 모듈, 바운디드 컨텍스트, 테이블, 애그리거트, 프로세스, 팀을 1대1로 맞추지 않는다.

### 2.2 먼저 두 그림을 구분한다

**소스 코드 의존 관계**다. 화살표가 출발하는 쪽이 도착하는 쪽의 타입을 안다. 굵은 개념보다 실제 타입 이름으로 설명한다.

```mermaid
flowchart TD
    R["delivery.Relay"] --> P["rental.PendingReturns"]
    R --> C["rewards.Credits"]
    P --> F["rental.RentalReturned"]
    C --> F
    U["rewards.application.PostReward"] --> C
    U --> F
    U --> D["rewards.domain.ReturnPolicy"]
```

대여 쪽에서 공개한 사실을 보상 쪽에서 사용한다. 따라서 공개 계약에 대한 의존은 남는다. 반납 코드가 적립 정책을 직접 알 이유는 없다. 그림에 나타내지 않은 조립 코드와 저장 어댑터의 의존은 별도 그림에 표시한다.

**실행 순서와 실패 구간**이다. 프로그램이 실행될 때의 호출 방향을 소스 의존 화살표와 구분한다. 아래는 실제로 6~9절에서 시험할 경로다.

```mermaid
sequenceDiagram
    participant U as 호출자
    participant R as 대여
    participant L as 전달기
    participant W as 보상
    U->>R: R1 반납 확정
    R->>R: 반납과 발송 대기 E1 함께 커밋
    R-->>U: 반납 완료
    L->>R: 미확인 E1 조회
    R-->>L: 반납 사실
    L->>W: E1 처리 요청
    W->>W: 수신과 지급 함께 커밋
    alt 정상 확인
        W-->>L: 지급 완료
        L->>R: E1 전달 확인
    else 확인 전 중단
        L->>R: E1 재조회
        L->>W: E1 재전달
        W-->>L: 처리한 이벤트
        L->>R: E1 전달 확인
    end
```

로컬 예제의 전달기는 명시적으로 호출하는 Java 객체다. DB 두 개와 별도 커밋 구간을 시험한다. 브로커, 주기적 폴링, 네트워크 단절, 프로세스 재기동은 별도의 확장 실습이다. 확인 전에 멈춘 상황은 테스트에서 해당 호출을 생략해 재현한다.

### 2.3 각 장을 집필하는 순서

1. 독자가 겪을 법한 질문 하나와 두세 문장의 쉬운 답으로 시작한다.
2. 작은 예와 입력값으로 먼저 결과를 예측하게 한다. 애매한 업무 규칙을 하나 이상 드러낸다.
3. 용어와 원리를 설명하고 구체적인 타입·데이터·이벤트·권한·배포 중 이번 장에서 바뀌는 것을 표시한다.
4. 같은 요구에서 가능한 단순한 첫 설계와 확장 설계를 비교한다. 코드, 표, 그림 중 의사결정에 필요한 형식을 선택한다.
5. 한 조건을 바꿔 틀린 접근을 보여 준다. 실패를 확인할 출력, 원인, 바꿀 위치, 재검증과 정리 방법을 붙인다.
6. 독자가 다음에도 적용할 판단 기준을 남긴다. 지금 기각한 대안이 유리해지는 조건도 쓴다.
7. 핵심 세 문장, 독립 문제와 해설, 면접 본문항과 꼬리 질문, 근거와 다음 장의 질문으로 마친다.

한 장에서 도구 이름을 전부 설명하려 하지 않는다. 도입부에는 실행 흐름만 보여 주고 긴 파일은 실습과 연결한다. 같은 개념은 처음 등장하는 장에서 충분히 가르친 뒤 이후 장에서는 바뀐 조건과 예외를 다룬다.

### 2.4 실행 경로와 파일 규칙

이 지시서의 **굵게 표시한 상대 파일 경로 바로 뒤에 있는 코드 블록** 27개가 기준 파일이다. 전용 폴더 `lab09/` 아래에 그 경로 그대로 저장한다. 파일명 없는 블록은 명령·예상 출력·그림이다. 처음 실행할 때는 새 디렉터리를 사용한다. 다른 프로젝트, 운영 DB, 원격 저장소, 실제 사용자의 계정·자전거·포인트와 연결하지 않는다.

| 출발점 | 준비할 것 | `lab09/`에서 실행할 명령 | 확인 범위 |
|---|---|---|---|
| 가장 빠른 첫 실험 | JDK 21, 4절 파일 한 개 | `java quick/FirstChange.java` | 기준 시각과 금액의 관계 |
| 통합 실습 | JDK 21, Maven 3.9.11, 6~10절의 Maven 파일과 소스 | `mvn -B -ntp clean verify` | 공개 계약, 업무 처리, 두 H2 DB, 구조 테스트 |
| 의도적인 위반 | 위 준비와 Python 3.12, 10절 스크립트 | `python3 check_changes.py` | 임시 사본에서 다섯 번의 빌드와 실패 이름 비교 |
| 실제 DB 권한 | 비관리자 로컬 계정, PostgreSQL 17 서버 도구, pgJDBC, JDK, Python | `python3 ownership/run_pg.py` | 직접 접속한 별도 애플리케이션 계정의 접근 범위 |
| PostgreSQL로 교체 | 앞 행의 준비와 Maven, 전체 기준 코드 | `python3 ownership/run_pg.py --suite` | 임시 사본에서 데이터 소스 두 개를 교체하고 같은 15건을 다시 확인 |
| 조회 재구성 | Python 3.12 표준 라이브러리 | `python3 projection.py` | 순서 역전, 중복과 누락, 같은 버전의 충돌 |

첫 Maven 실행에는 의존성 저장소 접근이 필요하다. 이 프로젝트의 진입점은 테스트다. `RideApp`은 Spring Boot 테스트 구성이고 서버를 띄우는 `main` 메서드를 제공하지 않는다. 포트를 열지 않고도 저장 경계와 모듈 구조를 확인한다. 실행형 API는 14절 확장 결과물로 만든다.

예제 코드 파일의 내용을 임의로 축약하지 않는다. 실행한 환경의 버전과 출력, 작업 디렉터리, 재현 시 필요한 의존성을 남긴다. 출력의 경로·시간·실행 순서는 달라질 수 있다. 사용자가 사전에 작성한 파일은 보존한다. 내부 설정이나 인증값을 실행 기록에 내보내지 않는다.

### 2.5 기준 파일을 정확하게 꺼내는 방법

원본 MD에 파일로 접근할 수 있다면 아래 선택 도구를 처음 한 번 쓸 수 있다. 새 작업 폴더에서 이 코드만 `extract_lab.py`로 저장하고 `python3 extract_lab.py "원본MD경로"`를 실행한다. 결과는 `extracted 27`이다. 이 도구는 파일을 실행하지 않으며 기존 `lab09`가 있으면 멈춘다. 기존 결과가 있으면 16절에 따라 이어 쓴다. 원본 경로에 접근할 수 없는 경우에는 파일 경로가 붙은 블록을 그대로 저장해도 된다.

```python
import re
import sys
from pathlib import Path

if len(sys.argv) != 2:
    raise SystemExit("python3 extract_lab.py <source.md>")
src = Path(sys.argv[1]).read_text(encoding="utf-8-sig")
pattern = r"^\*\*`([^`\n]+)`\*\*\n\n```(\w+)\n([\s\S]*?)\n```$"
items = re.findall(pattern, src, flags=re.MULTILINE)
paths = {name.casefold() for name, _, _ in items}
if len(items) != 27 or len(paths) != 27:
    raise SystemExit("expected 27 distinct files")
for name, _, _ in items:
    if not re.fullmatch(r"(?:[A-Za-z0-9_-]+/)*[A-Za-z0-9_-]+\.(?:xml|java|sql|py)", name):
        raise SystemExit("check file path: " + name)
dest = Path("lab09")
dest.mkdir(exist_ok=False)
for name, _, code in items:
    target = dest / name
    target.parent.mkdir(parents=True, exist_ok=True)
    with target.open("x", encoding="utf-8", newline="\n") as stream:
        stream.write(code + "\n")
print("extracted", len(items))
```

파일을 꺼낸 뒤에는 내용을 검토하고 전용 로컬 실습에서만 실행한다. 위 도구는 기준 27개 파일과 별도인 선택 사항이다. 추가 원고나 보충 파일이 들어간 합본에서는 기준 개수가 달라질 수 있으므로 지시서 원본에 사용한다.

### 2.6 실습의 공통 기록

A01~J06은 10개 묶음으로 나눈 **서로 다른 과제 60개**다. 과제마다 선행 장, 전제, 입력, 바꿀 조건 하나, 예상, 실제 관찰, 판정, 실패 원인, 복구, 남은 한계를 기록한다. 개념 과제에서는 새로운 사례에 기준을 적용해 만든 표나 결정문이 증거다. 실행 과제에서는 명령과 원출력, 테스트 이름, 데이터 상태를 함께 남긴다.

검증 상태는 `통과`, `일부 확인`, `실패`, `미실행` 네 가지다. 일부러 구조 규칙을 깨는 실습에서는 예상한 검사가 예상한 이유로 실패해야 통과다. 빌드 의존성을 구하지 못한 상황은 구조 위반이 검출된 결과로 인정하지 않는다. 이 문서 15절의 사전 확인과 집필자가 새로 실행한 결과를 분리한다.

## 3. 전체 학습 지도 · 16부 64장

한 행이 한 장이다. 독자의 질문에 답하는 과정을 본문으로 쓰고 오른쪽 칸의 결과물을 실제로 작성한다. 실습 묶음 10개는 여러 장에서 단계적으로 확장할 수 있다. 각 장의 끝에서 관련 실습 ID로 연결한다.

### 1부 · 처음 만나는 아키텍처와 변경 비용

| 장 | 독자의 질문 | 실제로 남길 결과 |
|---|---|---|
| 00 | 보상이 바뀌면 왜 반납 코드도 고쳐야 할까? | 1절 사례를 예측하고 4절의 첫 실험을 한다. 처리 시각을 잘못 선택한 문제와 책임을 잘못 배치한 문제를 구분한다. |
| 01 | 파일을 폴더로 나누면 설계가 좋아질까? | 파일, 패키지, 빌드 산출물, 프로세스와 팀을 구별한다. 클래스가 여러 개인데도 규칙이 한곳에 엉킨 예를 그린다. |
| 02 | 결합도와 응집도는 무엇을 보면 알 수 있을까? | 같이 바뀌는 규칙과 서로 다른 변경 사유를 표시한다. 공통 코드, 공유 데이터, 동시 배포와 시간 의존을 따로 찾는다. |
| 03 | 좋은 구조는 어떻게 비교할까? | 변경 범위, 실패 영향, 관측 가능성, 운영 비용을 같은 조건에서 비교한다. 할 일, 환경, 자극, 기대 반응, 측정 기준이 있는 품질 시나리오를 만든다. |

### 2부 · 책임과 의존성을 코드에서 읽는 법

| 장 | 독자의 질문 | 실제로 남길 결과 |
|---|---|---|
| 04 | 한 클래스의 책임이 하나인지는 어떻게 판단할까? | 한 명령의 단계와 변경을 요청하는 주체를 나눈다. 반납, 지급액 선택, 안내 문구를 변경하는 요구를 각각 적용한다. |
| 05 | SOLID 원칙은 언제 도움이 될까? | 각 원칙을 작은 자바 예제로 보여 준다. 대체 구현이 사전 조건이나 실패 의미를 바꾸는 반례, 사용하지 않는 확장 지점을 함께 다룬다. |
| 06 | 의존성 주입과 의존성 역전은 같은 말일까? | 생성자 주입으로도 구체 DB에 결합되는 예, 정책 쪽에서 저장 계약을 소유하는 예를 비교한다. 컴파일 방향과 실행 방향을 그린다. |
| 07 | 같은 코드가 두 번 보이면 공통화해야 할까? | 우연히 같은 형식인 지역 ID와 실제 공통 규약을 나눈다. 캡슐화·정보 은닉, 작은 공유 커널, 변경 전파와 복제 비용을 비교한다. |

### 3부 · 전략적 DDD와 도메인 탐색

| 장 | 독자의 질문 | 실제로 남길 결과 |
|---|---|---|
| 08 | 지도와 대여 담당자가 말하는 ‘이용 가능’은 같을까? | 업무 문장, 반대 사례, 용어 사전으로 유비쿼터스 언어를 만든다. 지역 상태, 자전거 상태와 사용자 자격을 분리한다. |
| 09 | 이벤트 스토밍은 어떻게 진행할까? | 업무 담당자, 개발자, 운영자 관점에서 명령·과거형 사건·정책·행위자·읽기 모델·미결 사항을 한 흐름에 배치한다. |
| 10 | 핵심 도메인과 바운디드 컨텍스트는 어떻게 구별할까? | 핵심·지원·일반 하위 도메인을 가정과 함께 분류한다. 문제 영역과 모델의 유효 범위가 갈리는 예를 찾는다. |
| 11 | 모델이 다른 두 팀은 어떻게 협력할까? | 컨텍스트 맵에 공급자와 소비자, 공개 계약, 번역 책임을 표시한다. 고객·공급자, 순응, 반부패 계층, 공유 커널과 독립 노선을 비교한다. |

### 4부 · 전술적 DDD와 일관성 경계

| 장 | 독자의 질문 | 실제로 남길 결과 |
|---|---|---|
| 12 | 어떤 값에 식별자가 필요할까? | 엔티티, 값 객체, 동등성, 불변성과 식별자 수명을 설명한다. 서로 다른 지자체의 같은 B17과 같은 대여에 도착한 E1·E2를 비교한다. |
| 13 | 대여·자전거·지갑을 한 객체로 묶어야 할까? | 판단에 필요한 사실과 동시에 지켜야 할 규칙을 나눈다. 애그리거트 루트, 다른 루트 참조, 경합, 비대한 객체와 지나치게 작은 경계의 비용을 따진다. |
| 14 | 대여는 언제 끝나고 무엇을 잠가야 할까? | 상태 전이표에서 중복, 금지 전이, 시각 충돌과 늦은 장치 응답을 정의한다. 다른 트랜잭션이 읽을 수 있는 중간 상태를 그린다. |
| 15 | 규칙은 엔티티·서비스·유스케이스 중 어디에 둘까? | 도메인 서비스, 애플리케이션 서비스, 팩터리, 저장소와 정책 객체를 비교한다. 단순 CRUD는 별도 모델을 두지 않는 대안도 검토한다. |

### 5부 · 계층형·헥사고날·클린 아키텍처

| 장 | 독자의 질문 | 실제로 남길 결과 |
|---|---|---|
| 16 | 계층형 구조는 언제 충분할까? | 트랜잭션 스크립트, 서비스 계층, 도메인 모델을 같은 시나리오로 구현한다. 조회 전용 기능과 규칙이 복잡한 변경 기능의 적합성을 비교한다. |
| 17 | 포트와 어댑터는 어떻게 찾을까? | 입력·출력 포트, 주도·피주도 어댑터를 설명한다. 반납 호출을 HTTP와 테스트에서, 저장을 메모리와 JDBC에서 바꿔 본다. |
| 18 | 클린·어니언 구조에서 안쪽과 바깥쪽은 무엇일까? | 업무 규칙, 유스케이스, 인터페이스 어댑터, 프레임워크와 구성 루트를 표시한다. 런타임 호출이 바깥으로 갈 때 소스 의존 방향을 설명한다. |
| 19 | 계층별 패키지와 기능별 패키지 중 무엇을 선택할까? | 기능별 분할, 한 기능의 입력부터 저장까지 묶는 수직 슬라이스, 계층 분할을 비교한다. 목록 조회와 반납 변경에 필요한 파일 수와 의존선을 직접 센다. |

### 6부 · 모듈형 모놀리스와 Spring Modulith

| 장 | 독자의 질문 | 실제로 남길 결과 |
|---|---|---|
| 20 | 공개 API를 작게 만들면 무엇이 쉬워질까? | 허용할 호출, 도메인 이벤트와 숨길 타입을 정한다. Java public, 패키지 가시성과 아키텍처상 공개를 구분한다. |
| 21 | 빌드 모듈과 논리 모듈은 어떻게 다를까? | 단일 Maven 프로젝트에서 시작해 멀티 모듈로 나눈 변형을 만든다. Gradle의 api·implementation, 클래스패스와 순환 의존을 확인한다. |
| 22 | Spring Modulith는 어느 패키지를 모듈로 읽을까? | 루트 패키지, 내부 패키지, 명명된 인터페이스와 명시적 허용 의존을 설명한다. verify 통과와 위반, 열린 모듈의 예외를 비교한다. |
| 23 | 순환 의존이 발견되면 어디를 바꿀까? | 책임 재배치, 호출 방향 변경, 중재자, 이벤트와 두 모듈의 재통합을 비교한다. 무조건 이벤트를 추가할 때 생기는 추적 비용을 보여 준다. |

### 7부 · 영속성과 트랜잭션의 경계

| 장 | 독자의 질문 | 실제로 남길 결과 |
|---|---|---|
| 24 | 데이터를 소유한다는 말은 무엇을 허용할까? | 스키마, 쓰기 권한, 조회 경로, 데이터 정정, 이력과 백업의 책임을 표로 남긴다. 한 DB의 논리적 분리와 별도 DB를 비교한다. |
| 25 | JPA 엔티티를 그대로 외부로 보내면 어떤 일이 생길까? | DTO와 도메인 모델, 영속 모델, 지연 로딩과 변경 감지, 매핑 비용을 비교한다. 외부 계약이 스키마에 묶인 예를 수정한다. |
| 26 | 트랜잭션을 어디서 열고 닫을까? | TransactionTemplate과 프록시 기반 선언적 트랜잭션, 자기 호출, 예외별 롤백, 전파, 연결 점유를 실험한다. 두 데이터 소스에서 실제 커밋 위치를 찍는다. |
| 27 | 같은 요청이 동시에 도착하면 누가 최종 결정을 할까? | 조건부 갱신, 낙관·비관 잠금과 고유 제약을 비교한다. 두 트랜잭션의 순서, 실패 후 전체 재시도와 키 충돌을 분리한다. |

### 8부 · 모듈과 서비스 사이의 계약

| 장 | 독자의 질문 | 실제로 남길 결과 |
|---|---|---|
| 28 | 명령·질의·이벤트를 어떻게 구분할까? | 반납 요청, 반납 결과 조회, 반납 완료 사실을 각각 작성한다. 처리 책임, 수신자 수, 거절·재시도·취소의 의미를 명시한다. |
| 29 | 동기 호출로 확인한 값은 언제까지 믿을 수 있을까? | 조회 직후 지역 상태가 바뀌는 순서를 그린다. 조회 참고, 최종 판단, 버전 재검증, 예약·만료와 거절 정책을 비교한다. |
| 30 | 경계에서 어떤 데이터를 바꿔 전달해야 할까? | 외부 지자체 응답을 내부 용어로 번역한다. 누락·알 수 없는 코드·개인정보·권한·시간대·단위를 처리하는 계약 시험을 만든다. |
| 31 | 계약을 바꿀 때 어느 쪽을 먼저 배포할까? | OpenAPI·AsyncAPI 예와 오류 응답을 작성한다. 구·신 송수신자 네 조합에서 구조와 의미의 호환성, 단계적 전환과 종료 조건을 시험한다. |

### 9부 · 이벤트 기반 아키텍처와 전달 보장

| 장 | 독자의 질문 | 실제로 남길 결과 |
|---|---|---|
| 32 | 이벤트를 사용하면 무엇이 느슨해지고 무엇이 남을까? | 알림, 필요한 상태를 담은 이벤트, 응답을 기대하는 명령을 비교한다. 생산자와 소비자의 의미·시간·운영 의존을 표시한다. |
| 33 | 커밋 직후 이벤트를 보내면 정말 안전할까? | 인프로세스 리스너, 트랜잭션 리스너와 발행 기록을 비교한다. 커밋 전후 종료 시점을 나누고 실제 재시도 주체를 명시한다. |
| 34 | Outbox를 저장했는데 왜 두 번 전달될까? | 로컬 커밋, 릴레이, 확인 기록 사이의 중단을 재현한다. 폴링과 변경 데이터 캡처, 순서·경합·청소·독성 메시지 처리를 비교한다. |
| 35 | 한 번만 지급한다는 조건은 어디에 걸어야 할까? | 요청 키, 이벤트 ID, 업무 키, 원장 제약과 외부 요청 식별을 구분한다. 동일 키의 다른 내용, 재시도할 오류와 격리할 오류를 판정한다. |

### 10부 · 조회 모델·CQRS·이벤트 소싱

| 장 | 독자의 질문 | 실제로 남길 결과 |
|---|---|---|
| 36 | 목록과 상세를 쓰기 모델로만 만들면 어떤 비용이 들까? | 직접 조회, 별도 쿼리, API 조합과 비동기 투영을 비교한다. CQRS의 적용 범위와 읽기 지연 허용치를 정한다. |
| 37 | 최신 버전만 남겨도 되는 데이터는 무엇일까? | 완전한 스냅샷과 증분 변경을 역순으로 보낸다. 버전 누락, 중복, 충돌, 재수집과 화면 표시를 12절에서 검증한다. |
| 38 | 이벤트가 저장돼 있으면 이벤트 소싱일까? | 현재 상태 저장과 원천 이벤트 이력의 차이를 설명한다. 상태 재구성, 스트림 버전 경쟁, 스냅샷, 스키마 변환과 과거 정책을 다룬다. |
| 39 | 조회 화면을 다시 만들 때 포인트도 다시 지급될까? | 부작용 없는 투영과 외부 실행을 분리한다. 새 읽기 모델 생성, 재생 위치, 대사, 전환과 구 버전 복귀를 시험한다. |

### 11부 · 마이크로서비스로 분리할 조건

| 장 | 독자의 질문 | 실제로 남길 결과 |
|---|---|---|
| 40 | 독립 서비스가 필요하다는 증거는 무엇일까? | 배포 빈도, 변경 결합, 장애 영향, 운영 인력과 부하 차이를 측정한다. 경계가 흐린 상태로 네트워크만 추가한 사례를 비교한다. |
| 41 | 지자체별로 나눌까, 업무별로 나눌까? | 업무 소유권, 테넌트 데이터 격리, 물리 배치와 팀을 서로 다른 축으로 그린다. 공통 플랫폼과 일부 지역 격리 방안을 검토한다. |
| 42 | 메모리 호출을 HTTP·gRPC·메시지로 바꾸면 무엇이 달라질까? | 부분 실패, 응답 유실, 시간 예산, 스키마, 인증과 버전 호환을 계약에 추가한다. 대화식 호출 횟수와 재시도 증폭을 계산한다. |
| 43 | 서비스마다 데이터가 다르면 통합 조회는 누가 할까? | 게이트웨이, BFF, 조회 조합, 별도 통계 모델과 배치를 비교한다. 원천 기능이 하나뿐인 조회와 다수 소유자가 필요한 조회를 나눈다. |

### 12부 · 여러 서비스에 걸친 업무와 장애 처리

| 장 | 독자의 질문 | 실제로 남길 결과 |
|---|---|---|
| 44 | 지역 정지 직전에 승인된 대여를 어떻게 처리할까? | 정지 효력 시각과 기존 대여 처리 규칙을 정한다. 단순 원격 조회의 빈틈과 원천 소유자의 조건부 승인 또는 유효 기간이 있는 사용 권한을 검토한다. |
| 45 | 사가가 필요한 업무와 단순 후속 처리는 어떻게 구분할까? | 대여 확보, 장치 개방, 승인 확정의 로컬 단계와 만료·취소·결과 미확정을 모델링한다. 보상 트랜잭션이 불가능한 물리 동작을 표시한다. |
| 46 | 오케스트레이션과 코레오그래피 중 무엇을 선택할까? | 같은 실패를 중앙 조정과 사건 반응으로 각각 그린다. 진행 상태, 타임아웃, 반복 처리, 관측과 담당자의 차이를 비교한다. |
| 47 | 장애가 다른 서비스로 퍼지면 어떻게 줄일까? | 시간 제한, 제한 재시도, 격벽, 회로 차단, 큐 한도와 기능 축소를 구분한다. 처리 결과가 모호할 때 상태 조회·대사·수동 판단을 둔다. |

### 13부 · 아키텍처 검증과 운영 증거

| 장 | 독자의 질문 | 실제로 남길 결과 |
|---|---|---|
| 48 | 설계 원칙을 자동화하면 어떤 변경을 막을 수 있을까? | ArchUnit과 Spring Modulith로 허용 의존과 금지 의존을 시험한다. 문자열 SQL, 동적 호출과 실행 권한의 사각지대를 반례로 보인다. |
| 49 | 어떤 테스트가 경계의 변화를 가장 잘 잡을까? | 순수 도메인, 포트 공통 규격, DB 통합, 모듈 슬라이스, 소비자 계약, 종단 간 테스트에 책임을 배분하고 실제 실패 사례를 만든다. |
| 50 | 모듈 접근 제한은 지자체 권한도 보장할까? | PostgreSQL에서 두 런타임 계정의 권한과 같은 R1의 지역별 조회를 따로 검증한다. 행 정책과 애플리케이션 인가의 적용 범위를 명시한다. |
| 51 | 반납은 됐는데 지급이 늦으면 어디부터 볼까? | 반납 ID, 전송 대기 나이, 수신 건수, 지급 원장, 투영 위치와 사용자 화면을 연결한다. 추적 ID와 업무 키, 지표와 감사 기록을 구분한다. |

### 14부 · 레거시 개선과 단계적 이관

| 장 | 독자의 질문 | 실제로 남길 결과 |
|---|---|---|
| 52 | 기존 코드의 중요한 규칙을 어떻게 발견할까? | 변경 이력, 장애 기록, 코드 의존과 DB 쓰기 주체를 조사한다. 특성화 테스트로 관찰된 동작을 기록하고 결함까지 보존하지 않게 분류한다. |
| 53 | 기존 기능을 멈추지 않고 새 경계를 어떻게 만들까? | 추상화 뒤 구현 교체, 점진적 경로 전환, 변환 계층, 플래그 수명과 정리 기준을 비교한다. 기능 하나에서 먼저 경계를 만든다. |
| 54 | 데이터를 옮기는 동안 누가 써야 할까? | 확장, 채우기, 따라잡기, 대사, 단일 쓰기 주체 전환, 축소를 순서대로 실험한다. 병행 쓰기와 이중 지급을 분리한다. |
| 55 | 나눈 서비스를 다시 합쳐야 한다면? | 복구 가능한 마지막 시점, 정방향 수정과 정정 거래, 구 데이터 보존을 따진다. 재통합 전후 운영 부담과 변경 범위를 같은 기준으로 비교한다. |

### 15부 · 의사결정과 팀을 위한 문서

| 장 | 독자의 질문 | 실제로 남길 결과 |
|---|---|---|
| 56 | C4와 4+1은 어떤 질문에 답할까? | 독자별로 시스템 문맥, 실행 단위, 구성 요소, 동적 흐름과 배치 그림을 나눈다. 4+1 관점을 하나의 반납 시나리오로 연결한다. |
| 57 | 아키텍처 결정을 어떻게 남길까? | 맥락, 제약, 검토한 대안, 선택, 불리한 결과, 증거와 재검토 조건이 있는 ADR을 쓴다. 이후 결정을 대체하는 문서 연결을 만든다. |
| 58 | 팀 구조는 왜 코드에 영향을 줄까? | 개발·승인·장애 대응 책임과 소통 경로를 표시한다. 공용 라이브러리 변경이 여러 팀을 묶는 사례와 플랫폼 지원 범위를 검토한다. |
| 59 | 구조가 아직 적합한지 어떻게 평가할까? | 변경 전파, 조정 배포, 장애 영향, 리드 타임, 미처리 기록을 함께 읽는다. 품질 시나리오와 민감한 결정, 상충하는 목표, 재평가 시점을 남긴다. |

### 16부 · 돌멩이 서비스 종합 프로젝트와 기술 면접

| 장 | 독자의 질문 | 실제로 남길 결과 |
|---|---|---|
| 60 | 첫 출시에는 어디까지 구현할까? | 단순 기준안과 모듈형 첫 배포를 같은 업무 요구로 만든다. 책임·원장·모의 장치·알림과 최소 인수 조건을 고정한다. |
| 61 | 마일리지 정책 변경을 몇 곳에서 처리할까? | 단가 변경과 대여소 조건 추가를 순서대로 적용한다. 변경 파일, 공개 계약, 데이터 이전, 실패 테스트와 배포 단위를 전후로 비교한다. |
| 62 | 실제로 보상 서비스를 분리하면 어떤 비용이 드는가? | 로컬 별도 프로세스 변형에서 확인 유실, 이벤트 중복, 지연과 장애를 주입한다. 같은 프로세스 기준안과 비교하고 분리 보류도 가능한 결론으로 둔다. |
| 63 | 설계 검토 회의와 면접에서 어떤 증거를 제시할까? | 10분 시연과 45분 설계 설명을 각각 완성한다. 반대 요구를 받아 선택을 바꾸는 조건과 안전한 복귀 절차를 제시한다. |

### 독자별 추천 경로

| 지금 하려는 일 | 먼저 읽을 장 | 손으로 할 과제 |
|---|---|---|
| 처음부터 개념 잡기 | 00~04 → 06 → 08~10 → 12~18 → 20 → 24~26 → 28 → 34~35 | 첫 변경 실험, 컨텍스트 맵, 반납 코드 읽기 |
| 프로젝트 패키지와 DB 경계 검토 | 01~03 → 07 → 10~15 → 19~27 → 48~50 → 57 | 허용 의존과 데이터 소유권 표, 고의 위반 두 건 |
| 지급 누락·중복 장애 대응 | 00 → 14 → 26~27 → 32~39 → 45~47 → 51 → 54~55 | 중단 시점별 원장 대사, 조회 재생과 정정 계획 |
| MSA 분리 여부와 면접 준비 | 03 → 10~11 → 20~23 → 28~31 → 40~47 → 52~63 | 단일 배포와 분리 배포 비교표, 반론에 답하는 결정문 |

단축 경로는 독자가 먼저 볼 장을 고르는 안내다. 집필할 때에는 64장을 모두 완성한다.

## 4. 실습 A · 정책을 바꾸기 전에 질문을 바꿔 본다

### 4.1 첫 실행부터 읽을 수 있는 예

독자에게 먼저 두 줄을 비교해 보여 준다. 첫 함수는 처리한 시각을 받고, 두 번째 함수는 확정된 반납 사실의 시각을 사용한다.

```java
int wrong = oldHandler(CUT.plusSeconds(60));
int correct = award(early, published);
```

다음은 전체 실행 파일이다. 별도의 라이브러리가 필요 없다.

**`quick/FirstChange.java`**

```java
import java.time.Instant;
import java.util.function.ToIntFunction;

public class FirstChange {
    static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z");
    record Returned(String rental, Instant at) { }

    static int oldHandler(Instant processedAt) {
        return processedAt.isBefore(CUT) ? 200 : 300;
    }

    static int award(Returned event, ToIntFunction<Instant> policy) {
        return policy.applyAsInt(event.at());
    }

    public static void main(String[] args) {
        var early = new Returned("R1", CUT.minusMillis(1));
        var onTime = new Returned("R2", CUT);
        ToIntFunction<Instant> published = at -> at.isBefore(CUT) ? 200 : 300;
        ToIntFunction<Instant> alternative = at -> at.isBefore(CUT) ? 200 : 350;
        int wrong = oldHandler(CUT.plusSeconds(60));
        int correct = award(early, published);
        int now = award(onTime, published);
        int proposed = award(onTime, alternative);
        if (wrong != 300 || correct != 200 || now != 300 || proposed != 350)
            throw new AssertionError("check the policy boundary");
        System.out.printf("late R1: processed=%d returned=%d%n", wrong, correct);
        System.out.printf("at cutoff R2: published=%d alternative=%d%n", now, proposed);
    }
}
```

```bash
java -version
java quick/FirstChange.java
```

기준 실행에서 다음 결과를 얻었다.

```text
late R1: processed=300 returned=200
at cutoff R2: published=300 alternative=350
```

첫 줄은 1밀리초 차이로 정책이 갈리는 경우다. 늦게 처리한 금액과 실제 지급할 금액이 100점 다르다. 두 번째 줄은 자정에 정확히 확정된 별도 반납 R2다. 정책을 교체할 때 `award` 함수 본문은 그대로 둔다. 이 실험에는 DB, 동시 실행, 중복 지급 방지가 없다.

**잘못된 결론을 두 개 기각한다.** 처리 시각을 선택한 오류는 단순한 함수에서도 바로잡을 수 있다. 함수를 분리하거나 인터페이스를 추가했다는 사실만으로 시각이 정확해지지 않는다. 또한 이 예제는 정책과 호출 코드가 한 파일에 있으므로 아직 변경 파일 수 감소를 입증하지 않았다. 10절에서는 실제 파일 경계를 바꾸고 검증한다.

### 4.2 같은 요구를 세 번 구현한다

| 버전 | 업무 규칙 위치 | 바꿀 요구 | 독자가 확인할 것 |
|---|---|---|---|
| 1. 직접 계산 | 반납 처리 함수가 직접 포인트를 계산 | 당일 단가 변경 | 같은 트랜잭션을 원한다면 장점은 무엇이고 금액 변경 검증이 왜 반납 테스트와 엮이는가? |
| 2. 정책 분리 | 같은 배포 안에서 순수 정책 함수를 호출 | 정책 경계 시각 조정 | 금액 책임은 분리되지만 실패와 롤백 범위가 여전히 같은가? |
| 3. 후속 처리 | 반납 기록과 발송 대기를 저장하고 보상이 별도 처리 | 지연과 재전달 허용 | 적립 장애 중 반납 가능 여부, 잔여 업무 확인, 중복 처리와 운영 비용은 어떻게 달라지는가? |

1과 2의 비교에서는 먼저 **동일한 정확한 기준 시각**을 사용하라. 금액 산정 버그를 고친 효과와 구조를 바꾼 효과를 섞지 않는다. 3으로 넘어갈 때는 반납과 지급이 잠시 다른 상태일 수 있다는 업무 합의가 필요하다. 약속이 즉시 동시 확정이라면 하나의 로컬 트랜잭션으로 묶는 설계도 유효한 후보로 남긴다.

| ID | 과제 | 판정 기준 |
|---|---|---|
| A01 | 반납 확정 직후와 처리 후 잔액을 따로 예측한다. | 반납만 끝난 1,000점과 지급 완료 후 1,200점을 구별한다. |
| A02 | 첫 Java 파일을 실행하고 두 시각을 서로 바꿔 본다. | 시간대를 밝히고 어떤 입력이 100점 차이를 만드는지 설명한다. |
| A03 | 경계 직전, 정각, 직후 1밀리초를 고정한다. | v1, v2, v2가 선택되고 컴퓨터 시간대에 따라 결과가 흔들리지 않는다. |
| A04 | 단가 변경과 지정 대여소 한정 요구를 비교한다. | 현재 계약으로 알 수 없는 대여소 정보를 지어내지 않는다. |
| A05 | 동일한 정책을 직접 계산과 분리된 함수에 모두 적용한다. | 기능 결과가 같은 상태에서 의존 대상과 변경 위치를 비교한다. |
| A06 | 즉시 지급과 지연 허용을 번갈아 요구한다. | 무엇을 성공으로 응답할지, 중간 상태를 허용할지에 따라 구조 선택이 달라진다. |

## 5. 실습 B · 도메인 언어와 경계 후보부터 검증한다

### 5.1 한 단어를 업무 문장으로 풀어 쓰기

‘정상’, ‘완료’, ‘승인’ 같은 상태를 그대로 공통 열거형으로 만들지 않는다. 먼저 누가 무엇을 근거로 어떤 결정을 내렸는지 묻는다.

| 애매한 표현 | 다시 쓴 문장 | 소유자와 근거 |
|---|---|---|
| 대여 가능 | 08시 10분에 대여 가능으로 관측된 B17을 지도에 표시했다. | 지도 조회 모델, 기준 시각과 관측 버전 |
| 대여 가능 | U1의 자격을 확인하고 A의 B17을 K1에 확보했다. | 대여와 자전거 확보 담당, 조건부 갱신과 승인 기록 |
| 반납 완료 | 잠금·위치 등 약속된 증거를 확인해 대여 R1의 종료 시각을 확정했다. | 대여 모듈과 증거 참조, 확정 시각 |
| 지급 완료 | 반납 목적의 원장 한 건을 기록했다. | 보상 모듈, 업무 키·점수·적용 정책 |
| 지급 완료 | 앱의 지갑 화면이 같은 원장 버전까지 따라잡았다. | 조회 모델, 반영 버전과 마지막 갱신 시각 |

**짧은 도메인 탐색 회의의 대본도 집필한다.** 운영 담당자는 “반납이 끝났으면 대여 시간을 더 늘리면 안 된다”고 말한다. 보상 담당자는 “월말 정산 전에 지연분을 확인할 수 있어야 한다”고 말한다. 독자에게 무엇을 같은 커밋으로 묶어야 하는지 묻는다. ‘마지막 반납 유효 시각’, ‘지급 최대 대기 시간’, ‘증거가 뒤늦게 정정된 경우’처럼 답이 안 나온 항목을 분리한다.

### 5.2 책임이 바뀌면 계약도 바뀐다

```mermaid
flowchart TD
    A["지자체 원천"] -->|상태와 지역 규칙| B["번역 어댑터"]
    B --> C["승인과 대여"]
    D["장치 어댑터"] -->|잠금 증거| C
    C -->|확정된 반납| E["보상"]
    C -->|자전거 상태 변경| F["지도 조회"]
    C -->|반납 상태| G["이용 내역"]
    E -->|적립 결과| G
```

위 화살표는 정보가 향하는 쪽을 표시한다. 실제 팀·서비스 수를 확정한 그림이 아니다. 특히 보상은 대여의 확정 시각을 사용하지만 대여의 내부 테이블 구조를 알 필요가 없다. 지자체별 코드가 다를 때 `0`을 일괄적으로 정상으로 번역하지 않는다. 원천 코드가 미확인이라면 지도 참고와 최종 대여 승인에서 각각 어떤 응답을 줄지 정의한다.

| 해야 하는 일 | 지식을 가진 쪽 | 외부에서 사용할 계약 | 피할 결합 |
|---|---|---|---|
| 반납 기록 확정 | 대여 | 반납 명령, 확정된 사실 | 지갑 잔액, 포인트 산식, 푸시 문구 |
| 지급 가능성과 액수 결정 | 보상 | 지급 결과, 조회 가능한 처리 상태 | 대여 테이블 직접 수정, 사용자 기기 시각 의존 |
| 미확인 작업 전달 | 전달기 | 미확인 조회, 전달 확인 | 지급 기준 결정, 임의로 성공 처리 |
| 지도 표시 | 지도 | 지역·위치·버전·관측 시점 | 표시된 수치를 최종 확보 결과로 사용 |
| 후속 알림 | 알림 | 전달 상태와 실패 이유 | 알림 실패로 유효한 반납 자체를 취소 |

### 5.3 경계를 다시 그리는 반례

아래 질문을 독자와 함께 검토한다. 어느 질문도 단순히 클래스 수로 결론 내리지 않는다.

1. **규칙이 둘 다 필요하다면** 반납과 지급이 항상 하나의 커밋이어야 하는지, 사용자 화면만 한 번에 갱신하면 되는지 구분한다.
2. **단어가 우연히 같다면** 대여소의 운영 상태와 자전거의 이용 상태가 같은 코드 값을 쓰더라도 별도로 변경할 수 있는지 확인한다.
3. **한 지역이 다른 규칙을 요구한다면** 지역별 정책 데이터를 둘지, 전용 어댑터를 둘지, 독립 배포까지 필요한지 순서대로 검토한다.
4. **메서드가 자주 함께 바뀐다면** 의미상 한 경계인지, 한쪽 구현 세부가 새어 나온 것인지 최근 변경 예로 검토한다.

| ID | 과제 | 판정 기준 |
|---|---|---|
| B01 | ‘완료’라는 표현을 구체적인 업무 사실 다섯 개로 바꾼다. | 각 사실에 소유자, 시각, 관찰 방법이 있다. |
| B02 | 한 대여의 사건과 명령을 시간 순으로 펼친다. | 호출 요청, 확정 사실, 아직 모르는 상태와 자동 후속 처리를 구분한다. |
| B03 | 컨텍스트 맵에 지자체 코드 변환을 추가한다. | 상류와 하류, 협의할 계약, 미확인 코드의 책임이 드러난다. |
| B04 | 애그리거트 두 개를 합친 안과 분리한 안을 비교한다. | 반드시 함께 지킬 규칙, 경합 범위와 지연 허용 여부를 설명한다. |
| B05 | A·B의 같은 B17을 조회하고 승인하는 경로를 나눈다. | 조회 기준 시각, 인증된 지역, 자원 소유 지역과 최종 승인 책임을 남긴다. |
| B06 | 지도·대여·보상 사이의 쓰기 권한을 검토한다. | 바꿀 수 있는 상태마다 승인된 쓰기 주체와 다른 모듈의 접근 계약이 있다. |

## 6. 실습 C · 모듈이 외부에 약속하는 것부터 쓴다

### 6.1 모듈 세 개의 공개 표면

실행할 예제는 Maven 산출물 하나에 기본 패키지 `ride`와 직접 하위 패키지 세 개를 둔다. 별도 빌드 모듈이나 JVM이 세 개라는 뜻은 없다. 팀 간 데이터 계약으로 별도 배포하기 전에는 Java 타입 공유의 장점과 함께 소비자가 발행자 코드에 묶이는 비용도 밝힌다.

| 모듈 | 공개 타입 | 내부에서 변경할 부분 | 허용하는 다른 업무 모듈 참조 |
|---|---|---|---|
| `ride.rental` | `ReturnBike`, `PendingReturns`, `RentalReturned` | 대여 상태, 애플리케이션 서비스, 포트와 JDBC | 없음 |
| `ride.rewards` | `Credits`와 결과 열거형 | 수신 이력, 정책, 원장 구현 | rental의 공개 반납 사실 |
| `ride.delivery` | `Relay` | 한 건의 전달 순서 | rental의 발송 계약, rewards의 지급 계약 |

이 표의 **타입별 허용 목록**을 모두 자동으로 강제하는지 10절에서 확인한다. 기본 모듈 검증은 ‘다른 모듈의 공개 타입’과 ‘우리 팀이 허용한 특정 공개 타입’을 항상 같은 기준으로 다루지 않는다. 더 좁은 허용 규칙은 별도 자동화 과제다.

### 6.2 빌드와 루트 구성

**`pom.xml`**

```xml
<project xmlns="http://maven.apache.org/POM/4.0.0"
    xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
    xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
  <modelVersion>4.0.0</modelVersion>
  <parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>4.1.3</version>
    <relativePath/>
  </parent>
  <groupId>study</groupId>
  <artifactId>ride-boundaries</artifactId>
  <version>1.0.0</version>
  <properties>
    <java.version>21</java.version>
  </properties>
  <dependencies>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter</artifactId>
    </dependency>
    <dependency>
      <groupId>org.springframework</groupId>
      <artifactId>spring-jdbc</artifactId>
    </dependency>
    <dependency>
      <groupId>com.h2database</groupId>
      <artifactId>h2</artifactId>
      <scope>runtime</scope>
    </dependency>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-test</artifactId>
      <scope>test</scope>
      <exclusions>
        <exclusion>
          <groupId>org.mockito</groupId>
          <artifactId>mockito-core</artifactId>
        </exclusion>
        <exclusion>
          <groupId>org.mockito</groupId>
          <artifactId>mockito-junit-jupiter</artifactId>
        </exclusion>
      </exclusions>
    </dependency>
    <dependency>
      <groupId>org.springframework.modulith</groupId>
      <artifactId>spring-modulith-core</artifactId>
      <version>2.1.3</version>
      <scope>test</scope>
    </dependency>
    <dependency>
      <groupId>com.tngtech.archunit</groupId>
      <artifactId>archunit</artifactId>
      <version>1.4.2</version>
      <scope>test</scope>
    </dependency>
  </dependencies>
</project>
```

**`src/main/java/ride/RideApp.java`**

```java
package ride;

import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class RideApp { }
```

기준 버전은 사례를 재현하는 조합이다. 모든 환경에서 최신이라고 소개하지 않는다. 이 실습은 직접 만든 대역과 실제 내장 DB를 사용한다. Mockito 두 의존성은 사용하지 않아 테스트 의존성에서 제외했다. Spring Modulith Core와 ArchUnit은 테스트 범위에서만 동작한다.

### 6.3 공개할 사실과 동작

**`src/main/java/ride/rental/RentalReturned.java`**

```java
package ride.rental;

import java.time.Instant;
import java.util.Objects;

public record RentalReturned(String tenant, String eventId, String rentalId,
                             String rider, String bike, Instant returnedAt) {
    public RentalReturned {
        for (var id : new String[]{tenant, eventId, rentalId, rider, bike}) {
            if (id == null || !id.matches("[A-Za-z0-9_-]{1,32}"))
                throw new IllegalArgumentException("invalid id");
        }
        Objects.requireNonNull(returnedAt);
        if (!returnedAt.equals(Instant.ofEpochMilli(returnedAt.toEpochMilli())))
            throw new IllegalArgumentException("millisecond precision required");
    }
}
```

**`src/main/java/ride/rental/ReturnBike.java`**

```java
package ride.rental;

import java.time.Instant;

public interface ReturnBike {
    RentalReturned close(String tenant, String rentalId, String eventId, Instant at);
}
```

**`src/main/java/ride/rental/PendingReturns.java`**

```java
package ride.rental;

import java.util.Optional;

public interface PendingReturns {
    Optional<RentalReturned> find(String tenant, String eventId);
    void acknowledge(String tenant, String eventId);
}
```

**`src/main/java/ride/rewards/Credits.java`**

```java
package ride.rewards;

import ride.rental.RentalReturned;

public interface Credits {
    enum Result { POSTED, SEEN_EVENT, ALREADY_PAID }
    Result post(RentalReturned event);
}
```

여기에는 지급할 점수도, JPA 엔티티도 없다. 수령자와 자전거는 테스트가 미리 만든 대여 기록에서 가져온다. 반납 호출이 제공하는 값은 인증·검증을 마친 내부 입력으로 가정한다. `eventId`는 최초 발행 시 사용할 후보 ID다. 같은 반납을 다시 처리할 때는 기존 사실을 돌려준다. 진짜 외부 API에서는 누가 신뢰된 시각을 결정하는지와 요청 키, 인증된 지역 정보를 얻는 절차를 구현한다.

예제의 문자열 ID 제한, 밀리초 단위, 한 대여에 한 번의 최종 반납은 의도적으로 좁힌 계약이다. 실서비스 요구에 따라 달라질 수 있다. 지역·회원 값이 유효한 형식인지 검사하는 것과 그 사용자의 접근 권한을 검증하는 것은 각각 구현한다.

| ID | 과제 | 판정 기준 |
|---|---|---|
| C01 | 루트와 세 모듈, 공개 타입과 내부 타입을 도식화한다. | 소스 의존선과 실행 중 호출선을 섞지 않는다. |
| C02 | 반납 이벤트에 직접 포인트를 넣는 대안을 검토한다. | 대여가 보상을 확정하는 계약과 보상이 자체 산정하는 계약의 책임 차이를 밝힌다. |
| C03 | 경로에 쓰는 ID와 금액·시각의 표현을 결정한다. | 빈 ID, 긴 ID, 밀리초보다 세밀한 입력, 경계 정각을 시험한다. |
| C04 | Java 계약을 HTTP와 이벤트 구조로 옮긴다. | 필수·선택 필드, 오류와 버전, 기준 시각, 이벤트 원천과 ID의 유일 범위가 있다. |
| C05 | 공개 계약에 JPA 타입을 노출한 예를 수정한다. | 내부 영속 모델 변경 전후 소비자의 직렬화 계약을 비교한다. |
| C06 | 별도 빌드 모듈로 나눈 변형을 추가한다. | 컴파일 차단, 전이 의존과 공개 API 변경 비용을 단일 프로젝트와 대조한다. |

## 7. 실습 D · 반납 확정과 발송 대기를 함께 저장한다

### 7.1 먼저 지켜야 할 규칙

같은 지역·대여에 유효한 반납은 한 번이다. 재요청의 확정 시각이 일치하면 최초 ID를 돌려주고, 시각이 다르면 충돌로 분류한다. 실제 단말의 재시도 시각이 매번 달라진다면 매번 서버 현재 시각을 새로 생성해 이 메서드에 넣어서는 안 된다. 원래 확인한 증거를 기준으로 최초 결과를 찾을 계약이 필요하다.

```mermaid
stateDiagram-v2
    [*] --> Active
    Active --> Returned : 반납과 발송 기록 커밋
    Active --> Active : 저장 실패 후 롤백
    Returned --> Returned : 같은 시각이면 결과 재사용
    Returned --> Returned : 다른 시각이면 변경 거절
```

그림의 상태는 대여에 관한 것뿐이다. 지급 성공과 전송 확인은 별도 상태다. 대여가 종료된 후 보상 담당자가 응답하지 않았다고 대여를 다시 활성화하지 않는다.

### 7.2 도메인과 유스케이스

**`src/main/java/ride/rental/domain/Rental.java`**

```java
package ride.rental.domain;

import java.time.Instant;
import java.util.Objects;

public record Rental(String tenant, String id, String rider, String bike,
                     String eventId, Instant returnedAt) {
    public Rental {
        if ((eventId == null) != (returnedAt == null))
            throw new IllegalArgumentException("incomplete return");
    }

    public boolean closed() { return returnedAt != null; }

    public Rental close(String candidateId, Instant at) {
        Objects.requireNonNull(candidateId);
        Objects.requireNonNull(at);
        if (!closed()) return new Rental(tenant, id, rider, bike, candidateId, at);
        if (!returnedAt.equals(at))
            throw new IllegalStateException("conflicting return time");
        return this;
    }
}
```

이 객체는 상태 전이와 충돌 기준을 안다. DB에서 잠금을 거는 코드, JDBC, 포인트 정책은 알지 못한다. 불변 레코드의 새 값을 만들어 반환하는 방식과 내부 상태를 바꾸는 방식의 장단점도 함께 가르친다.

**`src/main/java/ride/rental/application/ReturnStore.java`**

```java
package ride.rental.application;

import ride.rental.RentalReturned;
import ride.rental.domain.Rental;

public interface ReturnStore {
    Rental lock(String tenant, String rentalId);
    void save(Rental closed);
    void enqueue(RentalReturned event);
}
```

**`src/main/java/ride/rental/application/CloseRental.java`**

```java
package ride.rental.application;

import java.time.Instant;
import ride.rental.RentalReturned;
import ride.rental.ReturnBike;

public record CloseRental(ReturnStore store) implements ReturnBike {
    @Override
    public RentalReturned close(String tenant, String rentalId, String eventId, Instant at) {
        var before = store.lock(tenant, rentalId);
        var after = before.close(eventId, at);
        var fact = new RentalReturned(after.tenant(), after.eventId(), after.id(),
                                      after.rider(), after.bike(), after.returnedAt());
        if (!before.closed()) {
            store.save(after);
            store.enqueue(fact);
        }
        return fact;
    }
}
```

`ReturnStore`는 유스케이스가 요구하는 출력 포트다. 여기서는 같은 업무 키의 경쟁을 직렬화해야 한다는 요구를 `lock`으로 드러냈다. 다른 구현이 단순 조회만 제공하면 원래 계약을 만족하지 못한다. 낙관적 갱신으로 전환할 때에는 버전 불일치, 다시 읽기와 재시도 계약까지 바꿔 비교한다.

### 7.3 영속 어댑터와 트랜잭션

**`src/main/resources/rental.sql`**

```sql
CREATE TABLE rental (
    tenant VARCHAR(32) NOT NULL, rental_id VARCHAR(32) NOT NULL,
    rider VARCHAR(32) NOT NULL, bike VARCHAR(32) NOT NULL,
    event_id VARCHAR(32), at_ms BIGINT,
    PRIMARY KEY(tenant, rental_id),
    CHECK ((event_id IS NULL AND at_ms IS NULL)
        OR (event_id IS NOT NULL AND at_ms IS NOT NULL))
);

CREATE TABLE outbox (
    tenant VARCHAR(32) NOT NULL, event_id VARCHAR(32) NOT NULL,
    rental_id VARCHAR(32) NOT NULL, rider VARCHAR(32) NOT NULL,
    bike VARCHAR(32) NOT NULL, at_ms BIGINT NOT NULL,
    delivered BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY(tenant, event_id),
    UNIQUE(tenant, rental_id)
);
```

**`src/main/java/ride/rental/adapter/JdbcReturns.java`**

```java
package ride.rental.adapter;

import java.time.Instant;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import ride.rental.PendingReturns;
import ride.rental.RentalReturned;
import ride.rental.application.ReturnStore;
import ride.rental.domain.Rental;

record JdbcReturns(JdbcTemplate db) implements ReturnStore, PendingReturns {
    @Override
    public Rental lock(String tenant, String rentalId) {
        return db.queryForObject("""
                SELECT * FROM rental WHERE tenant=? AND rental_id=? FOR UPDATE
                """, (rs, row) -> {
            Long ms = rs.getObject("at_ms", Long.class);
            return new Rental(tenant, rentalId, rs.getString("rider"), rs.getString("bike"),
                rs.getString("event_id"), ms == null ? null : Instant.ofEpochMilli(ms));
        }, tenant, rentalId);
    }

    @Override
    public void save(Rental r) {
        int n = db.update("""
                UPDATE rental SET event_id=?, at_ms=?
                WHERE tenant=? AND rental_id=? AND event_id IS NULL
                """, r.eventId(), r.returnedAt().toEpochMilli(), r.tenant(), r.id());
        if (n != 1) throw new IllegalStateException("missing or closed rental");
    }

    @Override
    public void enqueue(RentalReturned e) {
        db.update("""
                INSERT INTO outbox(tenant,event_id,rental_id,rider,bike,at_ms)
                VALUES(?,?,?,?,?,?)
                """, e.tenant(), e.eventId(), e.rentalId(), e.rider(), e.bike(),
                e.returnedAt().toEpochMilli());
    }

    @Override
    public Optional<RentalReturned> find(String tenant, String eventId) {
        return db.query("""
                SELECT * FROM outbox WHERE tenant=? AND event_id=? AND delivered=FALSE
                """, (rs, row) -> new RentalReturned(tenant, eventId, rs.getString("rental_id"),
                rs.getString("rider"), rs.getString("bike"),
                Instant.ofEpochMilli(rs.getLong("at_ms"))), tenant, eventId)
                .stream().findFirst();
    }

    @Override
    public void acknowledge(String tenant, String eventId) {
        db.update("UPDATE outbox SET delivered=TRUE WHERE tenant=? AND event_id=?",
                tenant, eventId);
    }
}
```

**`src/main/java/ride/rental/adapter/RentalConfig.java`**

```java
package ride.rental.adapter;

import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;
import org.springframework.transaction.support.TransactionTemplate;
import ride.rental.ReturnBike;
import ride.rental.application.CloseRental;

@Configuration(proxyBeanMethods = false)
class RentalConfig {
    @Bean(destroyMethod = "shutdown")
    EmbeddedDatabase rentalDb() {
        return new EmbeddedDatabaseBuilder().generateUniqueName(true)
                .setType(EmbeddedDatabaseType.H2).addScript("rental.sql").build();
    }

    @Bean
    JdbcReturns jdbcReturns(@Qualifier("rentalDb") DataSource ds) {
        return new JdbcReturns(new JdbcTemplate(ds));
    }

    @Bean
    ReturnBike returnBike(@Qualifier("rentalDb") DataSource ds, JdbcReturns store) {
        var tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
        var useCase = new CloseRental(store);
        return (tenant, id, event, time) ->
                tx.execute(status -> useCase.close(tenant, id, event, time));
    }
}
```

아래 순서를 실제 행의 변화와 함께 설명한다.

1. 구성 코드가 대여 전용 데이터 소스와 트랜잭션 관리자를 사용해 `ReturnBike` 호출을 감싼다.
2. 대여 한 건을 지역과 대여 번호로 찾아 갱신 잠금을 잡는다. 잠금의 유지 범위는 실제 트랜잭션과 DB 구현에 달려 있다.
3. 도메인이 첫 전이인지, 같은 결과인지, 시각이 충돌하는지 판단한다. 최초일 때만 반납 정보와 발송 기록을 쓴다.
4. 새 발송 행을 넣지 못하면 이번 반납 변경도 함께 롤백한다. 성공하면 보상 처리와 무관하게 이 단계는 끝난다.

실제 상용 DB에서 재시도 가능한 오류가 발생하면 완료된 외부 효과가 없는지 확인하고 새 트랜잭션에서 다시 판단한다. H2 결과만 보고 다른 엔진의 격리 수준과 락 대기 시간을 단정하지 않는다. 종합 과제에서는 취소·정정·다른 종류의 사건을 추가할 때 `UNIQUE(tenant, rental_id)`가 여전히 맞는지 검토한다.

| ID | 과제 | 판정 기준 |
|---|---|---|
| D01 | 순수 도메인만 호출해 최초·재요청·충돌을 확인한다. | 동일한 반납은 최초 결과를 유지하며 시각 충돌로 원본을 덮지 않는다. |
| D02 | 메모리 구현과 JDBC 구현에 같은 포트 계약을 적용한다. | 읽기와 쓰기 외에 경쟁 조건과 실패 시 보장 차이를 기록한다. |
| D03 | 발송 기록 쓰기 직전에 충돌을 주입한다. | 기존 발송 행은 남고 새 반납 변경만 롤백된다. |
| D04 | 두 스레드가 같은 대여를 동시에 확정한다. | 승자의 ID를 미리 정하지 않고 동일한 결과와 발송 한 건을 확인한다. |
| D05 | 명시적 트랜잭션과 선언적 트랜잭션을 바꿔 시험한다. | 사용한 관리자를 확인하고 자기 호출과 롤백 대상 예외 차이를 실제 결과로 제시한다. |
| D06 | 대여 일부와 발송 대기를 별도 커밋으로 쓴 실험용 변형을 만든다. | 두 커밋 사이 실패로 생긴 유실을 입증한 뒤 한 커밋으로 복구한다. |

## 8. 실습 E · 보상이 금액과 실제 지급 횟수를 책임진다

### 8.1 어떤 중복을 보고 있는가?

| 도착한 입력 | 이미 저장된 정보 | 이번 결과 | 수신·지급 변화 |
|---|---|---|---|
| A의 E1, R1, U1, B17, 자정 직전 | 없음 | `POSTED` | 수신 1건, 지급 1건, 200점 증가 |
| 완전히 같은 A의 E1 | 최초 수신과 일치 | `SEEN_EVENT` | 추가 수신 행과 지급 없음 |
| A의 E2, 최초와 같은 업무 사실 | 수신 ID는 새 값, 지급 키는 동일 | `ALREADY_PAID` | 수신 1건 추가, 지급 없음 |
| A의 E1, 수령자 U9 | E1의 기존 내용과 충돌 | 예외 | 기존 기록 유지, 조사 필요 |
| A의 E3, 같은 R1이지만 U9 | 기존 지급 기록과 충돌 | 예외 | E3 수신 삽입도 롤백 |
| B의 E1, R1, U1, B17, 정각 | 다른 지역의 새 사실 | `POSTED` | B에 300점 증가, A는 유지 |

표는 순서대로 읽는 교육 사례다. 테스트에서는 각 사례를 독립적으로 초기화한다. 수신 테이블의 행 개수는 실제 메시지가 도착한 횟수와 다르다. 같은 ID가 열 번 도착해도 여기서는 수신 행이 한 건일 수 있다.

### 8.2 정책 코드와 지급 유스케이스

**`src/main/java/ride/rewards/domain/ReturnPolicy.java`**

```java
package ride.rewards.domain;

import java.time.Instant;

public final class ReturnPolicy {
    private static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z");

    public record Quote(String version, int points) { }

    public Quote quote(Instant returnedAt) {
        return returnedAt.isBefore(CUT) ? new Quote("v1", 200) : new Quote("v2", 300);
    }
}
```

금액을 확정한 뒤 원장에는 정책 버전과 산정 결과가 함께 남는다. 시간이 흐르면 사라지는 현재 설정만 참조하면 늦게 도착한 첫 이벤트를 잘못 처리할 수 있다. 과거 정책이 필요한 시점, 정책 간 공백과 중복, 소급 정정 승인 절차도 후속 설계에 포함한다.

**`src/main/java/ride/rewards/application/RewardBook.java`**

```java
package ride.rewards.application;

import java.util.Optional;
import ride.rental.RentalReturned;
import ride.rewards.domain.ReturnPolicy.Quote;

public interface RewardBook {
    record Fact(String rentalId, String rider, String bike, long atMs) {
        static Fact from(RentalReturned e) {
            return new Fact(e.rentalId(), e.rider(), e.bike(), e.returnedAt().toEpochMilli());
        }
        void requireSame(Fact incoming) {
            if (!equals(incoming)) throw new IllegalStateException("conflicting fact");
        }
    }

    Optional<Fact> seen(String tenant, String eventId);
    Optional<Fact> paid(String tenant, String rentalId);
    void remember(RentalReturned e);
    void grant(RentalReturned e, Quote quote);
}
```

**`src/main/java/ride/rewards/application/PostReward.java`**

```java
package ride.rewards.application;

import ride.rental.RentalReturned;
import ride.rewards.Credits;
import ride.rewards.domain.ReturnPolicy;

public record PostReward(RewardBook book, ReturnPolicy policy) implements Credits {
    @Override
    public Result post(RentalReturned e) {
        var incoming = RewardBook.Fact.from(e);
        var seen = book.seen(e.tenant(), e.eventId());
        if (seen.isPresent()) {
            seen.get().requireSame(incoming);
            return Result.SEEN_EVENT;
        }

        book.remember(e);
        var paid = book.paid(e.tenant(), e.rentalId());
        if (paid.isPresent()) {
            paid.get().requireSame(incoming);
            return Result.ALREADY_PAID;
        }

        book.grant(e, policy.quote(e.returnedAt()));
        return Result.POSTED;
    }
}
```

`Fact`의 동등성 비교에서 지역은 조회 키로 이미 제한했다. 이벤트 ID는 같은 지급을 다른 번호로 다시 받을 수 있으므로 업무 사실 비교에서 제외했다. 대여·수령자·자전거·시각은 대조한다. 새 계약에서 지급 조건에 대여소가 추가된다면 이 비교가 여전히 충분한지도 검토한다.

### 8.3 수신과 지급의 원자성

**`src/main/resources/rewards.sql`**

```sql
CREATE TABLE inbox (
    tenant VARCHAR(32) NOT NULL, event_id VARCHAR(32) NOT NULL,
    rental_id VARCHAR(32) NOT NULL, rider VARCHAR(32) NOT NULL,
    bike VARCHAR(32) NOT NULL, at_ms BIGINT NOT NULL,
    PRIMARY KEY(tenant, event_id)
);

CREATE TABLE reward_ledger (
    tenant VARCHAR(32) NOT NULL, rental_id VARCHAR(32) NOT NULL,
    purpose VARCHAR(32) NOT NULL, rider VARCHAR(32) NOT NULL,
    bike VARCHAR(32) NOT NULL, at_ms BIGINT NOT NULL,
    policy_version VARCHAR(16) NOT NULL,
    points INT NOT NULL CHECK (points > 0),
    PRIMARY KEY(tenant, rental_id, purpose)
);
```

**`src/main/java/ride/rewards/adapter/JdbcRewardBook.java`**

```java
package ride.rewards.adapter;

import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import ride.rental.RentalReturned;
import ride.rewards.application.RewardBook;
import ride.rewards.domain.ReturnPolicy.Quote;

record JdbcRewardBook(JdbcTemplate db) implements RewardBook {
    private static final RowMapper<Fact> FACT = (rs, row) ->
            new Fact(rs.getString("rental_id"), rs.getString("rider"),
                     rs.getString("bike"), rs.getLong("at_ms"));

    @Override
    public Optional<Fact> seen(String tenant, String eventId) {
        return db.query("SELECT * FROM inbox WHERE tenant=? AND event_id=?",
                        FACT, tenant, eventId).stream().findFirst();
    }

    @Override
    public Optional<Fact> paid(String tenant, String rentalId) {
        return db.query("""
                SELECT * FROM reward_ledger
                WHERE tenant=? AND rental_id=? AND purpose='RETURN'
                """, FACT, tenant, rentalId).stream().findFirst();
    }

    @Override
    public void remember(RentalReturned e) {
        db.update("""
                INSERT INTO inbox(tenant,event_id,rental_id,rider,bike,at_ms)
                VALUES(?,?,?,?,?,?)
                """, e.tenant(), e.eventId(), e.rentalId(), e.rider(), e.bike(),
                e.returnedAt().toEpochMilli());
    }

    @Override
    public void grant(RentalReturned e, Quote quote) {
        db.update("""
                INSERT INTO reward_ledger
                (tenant,rental_id,purpose,rider,bike,at_ms,policy_version,points)
                VALUES(?,?,'RETURN',?,?,?,?,?)
                """, e.tenant(), e.rentalId(), e.rider(), e.bike(),
                e.returnedAt().toEpochMilli(), quote.version(), quote.points());
    }
}
```

**`src/main/java/ride/rewards/adapter/RewardConfig.java`**

```java
package ride.rewards.adapter;

import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;
import org.springframework.transaction.support.TransactionTemplate;
import ride.rewards.Credits;
import ride.rewards.application.PostReward;
import ride.rewards.domain.ReturnPolicy;

@Configuration(proxyBeanMethods = false)
class RewardConfig {
    @Bean(destroyMethod = "shutdown")
    EmbeddedDatabase rewardDb() {
        return new EmbeddedDatabaseBuilder().generateUniqueName(true)
                .setType(EmbeddedDatabaseType.H2).addScript("rewards.sql").build();
    }

    @Bean
    Credits credits(@Qualifier("rewardDb") DataSource ds) {
        var tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
        var store = new JdbcRewardBook(new JdbcTemplate(ds));
        var useCase = new PostReward(store, new ReturnPolicy());
        return event -> tx.execute(status -> useCase.post(event));
    }
}
```

두 소비자가 동시에 사전 조회에서 ‘없음’을 볼 수 있다. 같은 행을 만드는 경쟁은 DB의 고유 제약이 막는다. **예제는 경쟁에서 패한 호출을 자동으로 성공 응답으로 바꾸지 않는다.** 이때 제약 위반이 호출자까지 전파될 수 있다. 일단 해당 쓰기 전체를 롤백한 뒤 새 트랜잭션에서 기존 내용과 대조해야 한다. 제약 이름, 원인과 데이터가 다르면 단순 재전달로 승인하지 않는다.

이 예제에는 출금·정정·외부 정산과 실제 계좌가 없다. 잔액은 테스트에서 시작값과 원장의 합으로 계산한다. 수신과 원장이 함께 커밋되고 수신 이력이 보존된다는 전제도 있다. 두 저장소를 서로 다른 시점에 복원하면 이 전제가 깨질 수 있어 별도 대사가 필요하다.

### 8.4 전달기와 확인 시점

**`src/main/java/ride/delivery/Relay.java`**

```java
package ride.delivery;

import java.util.Optional;
import org.springframework.stereotype.Component;
import ride.rental.PendingReturns;
import ride.rewards.Credits;

@Component
public record Relay(PendingReturns pending, Credits credits) {
    public Optional<Credits.Result> deliver(String tenant, String eventId) {
        return pending.find(tenant, eventId).map(event -> {
            var result = credits.post(event);
            pending.acknowledge(tenant, eventId);
            return result;
        });
    }
}
```

`find`, `post`, `acknowledge`는 서로 다른 시점이다. 보상 처리가 예외로 끝나면 전달 확인을 남기지 않는다. 보상 커밋 직후 확인을 못 했을 때는 같은 사실을 다시 보낼 수 있다. `Optional.empty()`는 이번 조회에 미확인 행이 없다는 뜻이다. 없는 이벤트와 이미 확인한 이벤트를 구분해야 하는 API라면 상태 조회 계약을 확장한다.

기준 전달기는 주어진 키 한 건만 처리하며 여러 작업자의 선점, 실패 격리, 대기 시간과 정리 작업은 제공하지 않는다. 실제 구현에서는 키를 발견할 폴링 또는 CDC 경로, 처리 중 만료, 재시도 예산, 관측과 수동 복구를 추가한다. 이 코드가 모든 환경에서 정확히 한 번 전송을 보장한다고 쓰지 않는다.

| ID | 과제 | 판정 기준 |
|---|---|---|
| E01 | 지연 도착한 첫 이벤트의 기준 시각을 검증한다. | 과거 시각으로 정책과 금액을 선택하고 두 값을 기록한다. |
| E02 | 동일 E1을 다시 전달한다. | 두 번째 결과는 수신 확인이며 추가 지급이 없다. |
| E03 | 같은 업무를 E2로 전달한다. | 수신 2건, 지급 1건, A 잔액 1,200점이다. |
| E04 | 같은 ID와 다른 ID 각각에 충돌하는 수령자를 넣는다. | 충돌이 조용히 성공하지 않으며 신규 수신 행도 남지 않는다. |
| E05 | 두 소비자가 같은 지급 키를 동시에 시도하도록 통제한다. | 고유 제약, 실패한 트랜잭션, 새 트랜잭션의 재판정과 최종 원장 한 건을 확인한다. |
| E06 | 보상 장애와 확인 유실을 별도로 만든다. | 전자는 지급 전, 후자는 지급 후라는 차이를 원장과 발송 상태로 증명한다. |

## 9. 실습 F · 코드가 약속한 일과 실제 결과를 대조한다

### 9.1 기능 테스트 전체 파일

우선 `returnCommitsBeforeReward`와 `missingAckRedeliversWithoutRepaying` 두 메서드를 읽힌다. 앞은 반납과 보상 사이의 구간을, 뒤는 지급과 전달 확인 사이의 구간을 다룬다. 이 둘을 하나의 ‘지연’ 현상으로 합쳐 설명하지 않는다.

**`src/test/java/proof/FlowTest.java`**

```java
package proof;

import java.time.Instant;
import java.util.concurrent.*;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.BadSqlGrammarException;
import org.springframework.jdbc.core.JdbcTemplate;
import ride.RideApp;
import ride.delivery.Relay;
import ride.rental.*;
import ride.rewards.Credits;
import static org.junit.jupiter.api.Assertions.*;
import static ride.rewards.Credits.Result.*;

@SpringBootTest(classes = RideApp.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
class FlowTest {
    static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z");
    static final Instant BEFORE = CUT.minusMillis(1);

    @Autowired ReturnBike returns;
    @Autowired PendingReturns pending;
    @Autowired Credits credits;
    @Autowired Relay relay;
    @Autowired @Qualifier("rentalDb") DataSource rentals;
    @Autowired @Qualifier("rewardDb") DataSource rewards;
    JdbcTemplate r, w;

    @BeforeEach
    void reset() {
        r = new JdbcTemplate(rentals);
        w = new JdbcTemplate(rewards);
        r.update("DELETE FROM outbox");
        r.update("DELETE FROM rental");
        w.update("DELETE FROM reward_ledger");
        w.update("DELETE FROM inbox");
        for (String tenant : new String[]{"A", "B"})
            r.update("""
                    INSERT INTO rental(tenant,rental_id,rider,bike)
                    VALUES(?,'R1','U1','B17')
                    """, tenant);
    }

    int balance(String tenant) {
        return w.queryForObject("""
                SELECT 1000 + COALESCE(SUM(points), 0) FROM reward_ledger
                WHERE tenant=? AND rider='U1'
                """, Integer.class, tenant);
    }

    int count(JdbcTemplate db, String query) {
        return db.queryForObject(query, Integer.class);
    }

    RentalReturned closeA() { return returns.close("A", "R1", "E1", BEFORE); }

    @Test
    void returnCommitsBeforeReward() {
        closeA();
        assertEquals(1, count(r, "SELECT COUNT(*) FROM rental WHERE at_ms IS NOT NULL"));
        assertTrue(pending.find("A","E1").isPresent());
        assertEquals(1000, balance("A"));
        assertEquals(POSTED, relay.deliver("A","E1").orElseThrow());
        assertEquals(1200, balance("A"));
        assertEquals("v1", w.queryForObject("SELECT policy_version FROM reward_ledger", String.class));
        assertTrue(relay.deliver("A","E1").isEmpty());
    }

    @Test
    void exactCutoffUsesNewPolicy() {
        returns.close("A", "R1", "E1", CUT);
        relay.deliver("A","E1");
        assertEquals(1300, balance("A"));
        assertEquals("v2", w.queryForObject("SELECT policy_version FROM reward_ledger", String.class));
    }

    @Test
    void sameReturnKeepsOriginalFact() {
        var first = closeA();
        assertEquals(first, returns.close("A","R1","E2",BEFORE));
        assertThrows(IllegalStateException.class, () -> returns.close("A","R1","E3",CUT));
        assertEquals(1, count(r,"SELECT COUNT(*) FROM outbox"));
    }

    @Test
    void sameLocalIdsStaySeparate() {
        closeA();
        returns.close("B","R1","E1",CUT);
        relay.deliver("A","E1");
        assertEquals(1000, balance("B"));
        assertTrue(pending.find("B","E1").isPresent());
        relay.deliver("B","E1");
        assertEquals(1200, balance("A"));
        assertEquals(1300, balance("B"));
    }

    @Test
    void outboxInsertFailureRollsBackRental() {
        r.update("""
                INSERT INTO outbox(tenant,event_id,rental_id,rider,bike,at_ms)
                VALUES('A','E1','OTHER','U2','B2',0)
                """);
        assertThrows(DuplicateKeyException.class, this::closeA);
        assertEquals(0, count(r,"SELECT COUNT(*) FROM rental WHERE event_id IS NOT NULL"));
        assertEquals(1, count(r,"SELECT COUNT(*) FROM outbox"));
    }

    @Test
    void consumerUnavailableLeavesWorkPending() {
        closeA();
        var failing = new Relay(pending, event -> { throw new IllegalStateException("offline"); });
        assertThrows(IllegalStateException.class, () -> failing.deliver("A","E1"));
        assertTrue(pending.find("A","E1").isPresent());
        assertEquals(1000, balance("A"));
        assertEquals(POSTED, relay.deliver("A","E1").orElseThrow());
        assertEquals(1200, balance("A"));
    }

    @Test
    void missingAckRedeliversWithoutRepaying() {
        var original = closeA();
        assertEquals(POSTED, credits.post(original));
        assertTrue(pending.find("A","E1").isPresent());
        assertEquals(SEEN_EVENT, relay.deliver("A","E1").orElseThrow());
        assertTrue(pending.find("A","E1").isEmpty());
        assertEquals(1, count(w,"SELECT COUNT(*) FROM inbox"));
        assertEquals(1, count(w,"SELECT COUNT(*) FROM reward_ledger"));
        assertEquals(1200, balance("A"));
    }

    @Test
    void differentIdSameReturnIsOneGrant() {
        closeA();
        relay.deliver("A","E1");
        var other = new RentalReturned("A","E2","R1","U1","B17",BEFORE);
        assertEquals(ALREADY_PAID, credits.post(other));
        assertEquals(2, count(w,"SELECT COUNT(*) FROM inbox"));
        assertEquals(1, count(w,"SELECT COUNT(*) FROM reward_ledger"));
        assertEquals(1200, balance("A"));
    }

    @Test
    void conflictingFactsAreRejectedAndNewReceiptRollsBack() {
        closeA();
        relay.deliver("A","E1");
        for (String id : new String[]{"E1", "E2"}) {
            var bad = new RentalReturned("A",id,"R1","U9","B17",BEFORE);
            assertThrows(IllegalStateException.class, () -> credits.post(bad));
        }
        assertEquals(1, count(w,"SELECT COUNT(*) FROM inbox"));
        assertEquals(1, count(w,"SELECT COUNT(*) FROM reward_ledger"));
        assertEquals(1200, balance("A"));
    }

    @Test
    void noCrossDatabaseTable() {
        assertThrows(BadSqlGrammarException.class,
            () -> count(r, "SELECT COUNT(*) FROM reward_ledger"));
        assertThrows(BadSqlGrammarException.class,
            () -> count(w, "SELECT COUNT(*) FROM rental"));
    }

    @Test
    void competingClosuresLeaveOneFact() throws Exception {
        var gate = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(() -> {
                gate.await(5,TimeUnit.SECONDS);
                return returns.close("A","R1","E1",BEFORE);
            });
            var b = pool.submit(() -> {
                gate.await(5,TimeUnit.SECONDS);
                return returns.close("A","R1","E2",BEFORE);
            });
            assertEquals(a.get(10,TimeUnit.SECONDS), b.get(10,TimeUnit.SECONDS));
            assertEquals(1, count(r,"SELECT COUNT(*) FROM outbox"));
        }
    }
}
```

두 H2 메모리 DB는 테스트 컨텍스트에서 함께 구동된다. 매 테스트 전에 행을 정리하도록 작성되어 있으므로 이 클래스 안의 테스트 메서드를 공유 상태로 병렬 실행하지 않는다. `competingClosuresLeaveOneFact`는 그 안에서만 두 작업을 시작한다. 배리어는 출발을 맞추며 모든 가능한 명령 순서를 소진하지 않는다.

테스트의 SQL 조회는 내부 상태를 확인할 수 있도록 테스트 픽스처에 부여한 권한이다. 다른 업무 모듈의 프로덕션 코드에서 같은 접근을 허용한다는 의미로 확대하지 않는다.

### 9.2 실패 지점을 먼저 고르는 표

| 멈춘 지점 | 대여 종료 | 미확인 발송 | 수신·지급 | 다음 행동 |
|---|---|---|---|---|
| 반납 변경 직후 발송 삽입에 실패해 이번 트랜잭션 롤백 | 아니요 | 이 반납 건은 없음 | 없음 | 실패 원인을 분리하고 원래 요청의 상태를 재조회한다. |
| 반납 커밋 후 보상 호출 이전 | 예 | 있음 | 없음 | 반납 상태를 유지하고 전달을 다시 시도한다. |
| 보상 처리 중 충돌로 롤백 | 예 | 있음 | 해당 시도는 추가되지 않음 | 이전 기록과 대조한다. 내용 충돌은 격리한다. |
| 지급 커밋 후 확인 이전 | 예 | 있음 | 둘 다 있음 | 같은 사실을 전달해 처리 이력을 대조하고 확인을 남긴다. |
| 확인 완료 후 화면 반영 전 | 예 | 없음 | 둘 다 있음 | 조회 모델 갱신 위치와 캐시를 확인한다. 지급을 반복하지 않는다. |

표의 마지막 행은 읽기 모델까지 추가했을 때의 확장 시나리오다. H2 기본 예제에는 별도 화면이 없다. 실제 지급을 재시도하기 전에 원장과 수신 기록을 먼저 확인하는 운영 절차를 남긴다.

### 9.3 직접 실행하기

모든 기준 파일을 생성한 뒤 아래 명령을 `lab09/`에서 실행한다. 10절의 구조 테스트를 포함한다.

```bash
javac -version
mvn -version
mvn -B -ntp clean verify
mvn -B -ntp "-Dtest=FlowTest#missingAckRedeliversWithoutRepaying" test
```

기본 전체 빌드에서는 `FlowTest` 11건과 `ArchitectureTest` 4건을 합쳐 `Tests run: 15, Failures: 0, Errors: 0, Skipped: 0`과 `BUILD SUCCESS`를 확인했다. 마지막 명령은 한 건을 따로 실행한다. 결과가 다르면 `target/surefire-reports/`의 첫 실패 위치부터 비교한다. 파일이 빠져서 테스트 0건으로 성공한 경우는 통과가 아니다.

| ID | 과제 | 판정 기준 |
|---|---|---|
| F01 | 정상, 반납 직후와 보상 완료 후 상태를 대조한다. | 반납 수와 발송, 수신, 지급, 잔액을 서로 구별한다. |
| F02 | 지역 A·B에서 같은 R1과 E1을 처리한다. | A 1,200점, B 1,300점이며 A 처리 중 B의 미확인은 유지된다. |
| F03 | 반납 저장 실패와 보상 소비 실패의 결과를 비교한다. | 어느 커밋까지 끝났는지 확인하고 재시작 지점을 선택한다. |
| F04 | 미확인·미지급과 미확인·지급 완료를 나란히 만든다. | 발송 표시 하나만으로 지급 여부를 확정하지 않는다. |
| F05 | 테스트 전용 초기화와 애플리케이션 실행 권한을 분리한다. | 테스트 픽스처 외에 다른 모듈 테이블을 읽는 코드가 없는지 검사한다. |
| F06 | 같은 계약 시험을 별도 PostgreSQL 구현에도 적용한다. | H2와 실제 DB의 격리, 잠금, 예외 종류와 재시도 차이를 결과로 제시한다. |

## 10. 실습 G · 구조 위반과 정책 변경을 자동 검증한다

### 10.1 읽는 법

아래 규칙은 네 질문을 실행 가능한 테스트로 바꾼 것이다. 첫 번째는 세 모듈의 구조를 확인하고, 나머지 세 개는 프로젝트가 선택한 의존 방향을 좁힌다. 도메인에서 시간과 값 표현을 쓰는 것은 허용하지만 JDBC가 들어오면 실패한다.

**`src/test/java/proof/ArchitectureTest.java`**

```java
package proof;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import ride.RideApp;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ArchitectureTest {
    private static final com.tngtech.archunit.core.domain.JavaClasses CODE =
            new ClassFileImporter().importPackages("ride");

    @Test
    void modulesUseOnlyPublicContracts() {
        var modules = ApplicationModules.of(RideApp.class);
        assertEquals(3, modules.stream().count());
        modules.verify();
    }

    @Test
    void domainUsesSelectedJdkPackages() {
        noClasses().that().resideInAPackage("..domain..")
            .should().dependOnClassesThat()
            .resideOutsideOfPackages("java.lang..", "java.time..", "java.util..", "..domain..")
            .check(CODE);
    }

    @Test
    void applicationDoesNotReachAdapters() {
        noClasses().that().resideInAPackage("..application..")
            .should().dependOnClassesThat()
            .resideInAnyPackage("..adapter..", "org.springframework..", "java.sql..", "javax.sql..")
            .check(CODE);
    }

    @Test
    void rentalHasNoDownstreamKnowledge() {
        noClasses().that().resideInAPackage("ride.rental..")
            .should().dependOnClassesThat()
            .resideInAnyPackage("ride.rewards..", "ride.delivery..")
            .check(CODE);
    }
}
```

`modules.verify()`의 기본 검사, 명시적으로 설정한 의존 허용 규칙, 팀에서 추가한 ArchUnit 테스트의 범위를 나눈다. 현재 규칙은 모든 잘못된 의존과 동작을 자동으로 알아내지 못한다. 예를 들어 `rewards`가 필요 없는 공개 `ReturnBike`에 접근할 때 모듈 순환이 없고 추가 제한도 없다면 기본 검사만으로 놓칠 수 있다. 전용 규칙을 추가해 재검증한다.

### 10.2 일부러 실패시키는 실험

검사 파일 하나로 다음 변화를 차례로 적용한다. 원본은 보존하고 임시 폴더에 `pom.xml`과 `src/`만 복사한다. 등록한 테스트 이름과 수를 고정한 기준 프로젝트용 스크립트다. 확장 테스트는 별도 사본에서 수행하고 변경한 기준을 명시한다.

**`check_changes.py`**

```python
"""Run in a disposable copy. Source files in the original directory are never edited."""
from pathlib import Path
from tempfile import TemporaryDirectory
import shutil
import subprocess
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parent
MVN = shutil.which("mvn")
if not MVN:
    raise SystemExit("mvn is not on PATH")


def build(folder, label, expected):
    result = subprocess.run([MVN, "-B", "-ntp", "clean", "verify"], cwd=folder,
                            capture_output=True, text=True, timeout=300)
    reports = folder / "target" / "surefire-reports"
    cases = [c for xml in reports.glob("TEST-*.xml")
             for c in ET.parse(xml).iter("testcase")]
    failed = {c.get("name") for c in cases
              if c.find("failure") is not None or c.find("error") is not None}
    if (len(cases) != 15 or any(c.find("skipped") is not None for c in cases)
            or failed != expected or (result.returncode != 0) != bool(expected)):
        print((result.stdout + result.stderr)[-2500:])
        raise RuntimeError((label, len(cases), failed, expected))
    print(label, ", ".join(sorted(failed)) if failed else "15 passed", flush=True)


def change(file, old, new, n):
    s = file.read_text(encoding="utf-8")
    if s.count(old) != n:
        raise RuntimeError(f"unexpected source in {file.name}")
    file.write_text(s.replace(old, new), encoding="utf-8")


with TemporaryDirectory(prefix="boundaries-") as tmp:
    base = Path(tmp)
    shutil.copy(ROOT / "pom.xml", base)
    shutil.copytree(ROOT / "src", base / "src")
    src = base / "src/main/java/ride"
    build(base, "baseline", set())

    leak = src / "rewards/Leak.java"
    leak.write_text("package ride.rewards; class Leak { ride.rental.domain.Rental other; }\n",
                    encoding="utf-8")
    build(base, "internal type", {"modulesUseOnlyPublicContracts"})
    leak.unlink()

    leak = src / "rental/domain/Leak.java"
    leak.write_text("package ride.rental.domain; class Leak { "
                    "org.springframework.jdbc.core.JdbcTemplate db; }\n", encoding="utf-8")
    build(base, "JDBC in domain", {"domainUsesSelectedJdkPackages"})
    leak.unlink()

    change(src / "rewards/domain/ReturnPolicy.java",
           'new Quote("v2", 300)', 'new Quote("v2", 350)', 1)
    build(base, "new quote vs old tests",
          {"exactCutoffUsesNewPolicy", "sameLocalIdsStaySeparate"})
    change(base / "src/test/java/proof/FlowTest.java",
           "assertEquals(1300, balance(", "assertEquals(1350, balance(", 2)
    build(base, "approved hypothetical policy", set())
```

```bash
python3 check_changes.py
```

기준 실행 결과는 아래와 같다. 오래 걸리는 첫 의존성 설치를 마친 뒤 실행한다. 실패 원인을 비교하기 위해 Maven 빌드마다 최대 300초를 뒀다. 네트워크와 도구 준비가 늦으면 해당 제한과 환경을 확인한다.

```text
baseline 15 passed
internal type modulesUseOnlyPublicContracts
JDBC in domain domainUsesSelectedJdkPackages
new quote vs old tests exactCutoffUsesNewPolicy, sameLocalIdsStaySeparate
approved hypothetical policy 15 passed
```

| 단계 | 실제로 바꾼 부분 | 왜 이 결과가 의미 있는가? |
|---|---|---|
| 기준 | 없음 | 기본 검사 15건이 통과해야 이후 실패 원인을 비교할 수 있다. |
| 다른 모듈 내부 타입 참조 | `ride.rewards.Leak`가 `ride.rental.domain.Rental`을 필드로 가짐 | Java의 public 타입이라 컴파일되지만 모듈 공개 경계를 위반한다. |
| 업무 규칙 안에 JDBC | `ride.rental.domain.Leak`가 `JdbcTemplate`을 필드로 가짐 | 다른 업무 모듈을 건드리지 않아도 기술 의존에 관한 팀 규칙을 어긴다. |
| 새 산식과 기존 기대값 | v2만 300점에서 350점으로 변경 | 정각의 지급액과 지역 분리 시험의 B 잔액에 영향을 준다. 과거 v1은 유지된다. |
| 승인됐다고 가정한 새 정책 | 기대 잔액 두 곳을 1,350점으로 변경 | 애플리케이션 소스 1개, 테스트 소스 1개가 바뀌고 반납 모듈 파일과 공개 계약은 유지된다. |

실제 업무에서 테스트를 통과시키려고 먼저 기대값을 고치지 않는다. 단가, 적용 시점, 기존 지급 보전이 승인됐다는 **가상의 요구사항**을 놓고 영향 범위를 재는 실험이다. 이 실험은 깨끗한 DB에서 미래에 적용할 정책을 비교한다. 운영 중 같은 버전 이름으로 기존 정책을 덮어쓰지 않는다.

### 10.3 무엇을 증명하지 못했는가?

- 현재 프로젝트는 하나의 산출물을 만든다. 보상 소스 한 파일이 바뀌어도 전체 애플리케이션을 다시 배포할 수 있다.
- 다른 모듈의 내부 타입과 기술 의존은 정적 검사로 알아낼 수 있지만 동적 SQL 문자열, 사람 간 승인 의존, 실패 후 수동 조치 비용까지 모두 판정하지 못한다.
- 소스 변경 파일 수가 작아도 누락된 계약 필드, 스키마 이전, 데이터 보전, 관측과 팀 간 조정 비용이 더 클 수 있다.

| ID | 과제 | 판정 기준 |
|---|---|---|
| G01 | 정상 구조를 검증한다. | 모듈 세 개가 발견되고 구조 테스트 네 건이 통과한다. |
| G02 | 보상이 대여의 내부 타입을 사용하게 만든다. | Java 컴파일 후 지정한 모듈 검사에서 실패한다. |
| G03 | 대여 도메인에 JDBC 타입을 추가한다. | 해당 ArchUnit 검사에서 실패하고 제거 후 복구된다. |
| G04 | 산식만 바꾼 뒤 기대값을 변경하기 전의 결과를 읽는다. | 테스트 두 건의 이름과 실패 금액을 설명한다. |
| G05 | 승인 가정에 따라 바꾼 사본과 원본의 차이를 비교한다. | 애플리케이션 1파일, 테스트 1파일과 실제 배포 단위를 구별한다. |
| G06 | 보상에서 공개된 다른 대여 명령에 접근하도록 바꿔 본다. | 기존 검사의 빈틈을 재현하고 허용할 타입만 참조하는 규칙과 반례를 추가한다. |

## 11. 실습 H · DB 접근 권한과 지역 경계를 나눠 확인한다

### 11.1 검사 두 개의 목적

기본 H2 테스트에서 다른 테이블이 없어서 SQL이 실패하는 경우와, 테이블이 있어도 DB가 읽기를 거절하는 경우를 비교한다. 같은 PostgreSQL 데이터베이스 안에 스키마 두 개와 별도 로그인 역할을 둔 뒤 접근을 검사한다.

| 접속 역할 | 허용한 작업 | 거절을 기대하는 작업 |
|---|---|---|
| `rent_app` | `rides.rental` 조회·삽입 | `benefits.credit` 조회·삽입 |
| `points_app` | `benefits.credit` 조회·삽입 | `rides.rental` 조회 |

두 역할 모두 스키마 이름을 사용할 수 있지만 테이블별 권한은 별도로 준다. 한편 `rent_app`은 자기 테이블의 A·B 지역 행을 모두 볼 수 있다. 업무 모듈의 권한과 테넌트 격리는 다른 조건이다.

### 11.2 폐기용 PostgreSQL 실행 파일

Linux의 일반 사용자 환경에서 확인한 예제다. 로컬에 신뢰할 수 있는 JDK 21, PostgreSQL 17의 `initdb`와 `pg_ctl` 및 서버 실행 파일, 공식 pgJDBC JAR, Python 3.12를 준비한다. 학생이 실습할 환경별 준비 경로와 버전 확인 방법을 먼저 설명한다. 기본 경로가 준비되지 않은 독자는 9절과 10절부터 진행한다.

아래 시작 스크립트가 만들어 낸 임시 클러스터에서만 사용한다. 기존 서버에 붙거나 실제 접속 정보를 전달할 필요가 없다. 포트가 선점되어 시작이 실패하면 해당 실행을 중단하고 원인을 확인한다. 관리자용 테스트 클래스만 따로 실행하지 않는다. 새로 만든 임시 폴더와 프로세스의 종료를 확인한다.

**`ownership/RoleProbe.java`**

```java
import java.sql.*;

public class RoleProbe {
    static String url;

    static void expectNumber(Connection c, String query, int expected) throws SQLException {
        try (var s = c.createStatement(); var rs = s.executeQuery(query)) {
            if (!rs.next() || rs.getInt(1) != expected) throw new AssertionError(query);
        }
    }

    static void denied(Connection c, String query, String label) throws SQLException {
        try (var s = c.createStatement()) {
            s.execute(query);
            throw new AssertionError("unexpected permission: " + label);
        } catch (SQLException error) {
            if (!"42501".equals(error.getSQLState())) throw error;
            System.out.println(label + " SQLSTATE=42501");
        }
    }

    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(args[0]);
        url = "jdbc:postgresql://127.0.0.1:" + port + "/postgres?connectTimeout=5";
        var rp = System.getenv("LAB09_RENT");
        var wp = System.getenv("LAB09_POINTS");
        if (!rp.matches("[0-9a-f]{48}") || !wp.matches("[0-9a-f]{48}"))
            throw new IllegalStateException("use the temporary launcher");
        try (var admin = DriverManager.getConnection(url, "lab09", System.getenv("LAB09_PW"));
             var s = admin.createStatement()) {
            s.execute("CREATE ROLE rent_app LOGIN PASSWORD '" + rp + "'");
            s.execute("CREATE ROLE points_app LOGIN PASSWORD '" + wp + "'");
            if (args.length == 2 && args[1].equals("--suite")) {
                s.execute("CREATE DATABASE lab_rental OWNER rent_app");
                s.execute("CREATE DATABASE lab_reward OWNER points_app");
                s.execute("REVOKE CONNECT ON DATABASE lab_rental, lab_reward FROM PUBLIC");
                s.execute("GRANT CONNECT ON DATABASE lab_rental TO rent_app");
                s.execute("GRANT CONNECT ON DATABASE lab_reward TO points_app");
            }
            s.execute("CREATE SCHEMA rides");
            s.execute("CREATE SCHEMA benefits");
            s.execute("REVOKE ALL ON SCHEMA rides, benefits FROM PUBLIC");
            s.execute("GRANT USAGE ON SCHEMA rides, benefits TO rent_app, points_app");
            s.execute("CREATE TABLE rides.rental(tenant text, rid text, PRIMARY KEY(tenant,rid))");
            s.execute("CREATE TABLE benefits.credit(tenant text, rid text, points int NOT NULL,"
                      + " PRIMARY KEY(tenant,rid))");
            s.execute("GRANT SELECT, INSERT ON rides.rental TO rent_app");
            s.execute("GRANT SELECT, INSERT ON benefits.credit TO points_app");
        }

        try (var rent = DriverManager.getConnection(url, "rent_app", rp);
             var points = DriverManager.getConnection(url, "points_app", wp);
             var a = rent.createStatement(); var b = points.createStatement()) {
            a.executeUpdate("INSERT INTO rides.rental VALUES ('A','R1'),('B','R1')");
            b.executeUpdate("INSERT INTO benefits.credit VALUES ('A','R1',200)");
            expectNumber(rent, "SELECT count(*) FROM rides.rental WHERE rid='R1'", 2);
            expectNumber(rent, "SELECT count(*) FROM rides.rental WHERE tenant='A' AND rid='R1'", 1);
            expectNumber(points, "SELECT sum(points) FROM benefits.credit", 200);
            System.out.println("same local id: unscoped=2 scoped=1, credit=200");
            denied(rent, "SELECT * FROM benefits.credit", "rent reads credit");
            denied(points, "SELECT * FROM rides.rental", "points reads rental");
            denied(rent, "INSERT INTO benefits.credit VALUES ('B','R1',999)", "rent writes credit");
            expectNumber(points, "SELECT count(*) FROM benefits.credit", 1);
            System.out.println("final credit rows=1");
        }
    }
}
```

**`ownership/run_pg.py`**

```python
from pathlib import Path
from tempfile import TemporaryDirectory
import os
import secrets
import socket
import subprocess
import sys

if sys.argv[1:] not in ([], ["--suite"]):
    raise SystemExit("usage: python3 ownership/run_pg.py [--suite]")

source = Path(__file__).resolve().with_name("RoleProbe.java")
pg = Path(os.environ["PG_BIN"]).resolve()
jar = Path(os.environ["PG_JAR"]).resolve()
if not (source.is_file() and jar.is_file() and (pg / "initdb").is_file()
        and (pg / "pg_ctl").is_file()):
    raise SystemExit("check PG_BIN, PG_JAR and RoleProbe.java")
if hasattr(os, "geteuid") and os.geteuid() == 0:
    raise SystemExit("run as an unprivileged local user")
base_env = {k: v for k, v in os.environ.items() if not k.startswith("PG")}


def run(*cmd, env=base_env, timeout=90):
    subprocess.run([str(arg) for arg in cmd], env=env, check=True, timeout=timeout)


with TemporaryDirectory(prefix="arch09-") as root:
    root = Path(root)
    data, pwfile = root / "db", root / "init.pw"
    password = secrets.token_urlsafe(32)
    pwfile.write_text(password + "\n", encoding="utf-8")
    pwfile.chmod(0o600)
    run(pg/"initdb", "-D", data, "-U", "lab09", "--no-locale", "--encoding=UTF8",
        "--auth-local=reject", "--auth-host=scram-sha-256", "--pwfile", pwfile)
    pwfile.unlink()
    with socket.socket() as s:
        s.bind(("127.0.0.1", 0))
        port = s.getsockname()[1]
    with (data/"postgresql.conf").open("a", encoding="utf-8") as f:
        f.write("\nlisten_addresses='127.0.0.1'\nunix_socket_directories=''\n")
        f.write(f"port={port}\n")
    ctl = [pg/"pg_ctl", "-D", data, "-w", "-t", 45]
    try:
        run(*ctl, "-l", root/"lab.log", "start")
        suite_env = dict(base_env, LAB09_RENT=secrets.token_hex(24),
                         LAB09_POINTS=secrets.token_hex(24), LAB09_DRIVER=str(jar))
        run("java", "-cp", jar, source, port, *sys.argv[1:],
            env=dict(suite_env, LAB09_PW=password))
        if sys.argv[1:]:
            from pg_suite import verify
            verify(root / "work", port, suite_env)
    finally:
        if (data/"postmaster.pid").exists():
            run(*ctl, "-m", "fast", "stop")
```

### 11.3 같은 업무 테스트를 실제 PostgreSQL로 다시 실행한다

선택 인자 `--suite`를 주면 앞의 스키마 권한 시험과 별개로 새 로컬 클러스터 안에 테스트용 데이터베이스 두 개를 만든다. 임시 사본에서 Spring 구성의 데이터 소스 생성만 교체하고 JDBC SQL, 정책, 업무 테스트, 구조 테스트는 유지한다. 실제로 연결한 DB 이름도 확인한다.

**`ownership/pg_suite.py`**

```python
from pathlib import Path
import shutil
import subprocess
import xml.etree.ElementTree as ET


def verify(work, port, env):
    home = Path(__file__).resolve().parents[1]
    shutil.copytree(home / "src", work / "src")
    pom = (home / "pom.xml").read_text(encoding="utf-8")
    plugin = """
  <build><plugins><plugin>
    <groupId>org.apache.maven.plugins</groupId>
    <artifactId>maven-surefire-plugin</artifactId>
    <configuration><additionalClasspathElements>
      <additionalClasspathElement>${env.LAB09_DRIVER}</additionalClasspathElement>
    </additionalClasspathElements></configuration>
  </plugin></plugins></build>
"""
    (work / "pom.xml").write_text(pom.replace("</project>", plugin + "</project>"),
                                   encoding="utf-8")
    packages = work / "src/main/java/ride"
    for module, stem, user, key in [
        ("rental", "Rental", "rent_app", "LAB09_RENT"),
        ("rewards", "Reward", "points_app", "LAB09_POINTS")
    ]:
        path = packages / module / "adapter" / (stem + "Config.java")
        s = path.read_text(encoding="utf-8")
        start = s.index('    @Bean(destroyMethod = "shutdown")')
        end = s.index("    @Bean", start + 8)
        name = stem.lower()
        method = f'''    @Bean
    DataSource {name}Db() {{
        var db = new org.springframework.jdbc.datasource.DriverManagerDataSource(
            "jdbc:postgresql://127.0.0.1:{port}/lab_{name}?connectTimeout=5",
            "{user}", System.getenv("{key}"));
        new org.springframework.jdbc.datasource.init.ResourceDatabasePopulator(
            new org.springframework.core.io.ClassPathResource("{module}.sql")).execute(db);
        var probe = new org.springframework.jdbc.core.JdbcTemplate(db);
        if (!"lab_{name}".equals(probe.queryForObject("SELECT current_database()", String.class)))
            throw new IllegalStateException("wrong PostgreSQL database");
        return db;
    }}

'''
        path.write_text(s[:start] + method + s[end:], encoding="utf-8")
    subprocess.run(["mvn", "-B", "-ntp", "clean", "verify"], env=env,
                   cwd=work, check=True, timeout=300)
    reports = work / "target/surefire-reports"
    cases = [case for f in reports.glob("TEST-*.xml") for case in ET.parse(f).iter("testcase")]
    if len(cases) != 15 or any(c.find(tag) is not None for c in cases
                               for tag in ("failure", "error", "skipped")):
        raise RuntimeError("expected all 15 tests on PostgreSQL")
    print("PostgreSQL suite: 15 passed")
```

아래 두 경로는 설치 환경에 맞게 지정한다. 첫 검사에는 권한 예제 두 파일, 전체 검사에는 기준 프로젝트와 위 보조 파일까지 필요하다. 사용하는 JAR는 출처를 확인하고 `PG_BIN`을 현재 운영 서버 데이터 경로로 지정하지 않는다.

```bash
export PG_BIN="/path/to/postgresql/bin"
export PG_JAR="/path/to/postgresql-42.7.14.jar"
"$PG_BIN/postgres" --version
test -f "$PG_JAR"
python3 ownership/run_pg.py
python3 ownership/run_pg.py --suite
```

기준 권한 시험의 핵심 출력이다. 이 실험의 세 거절은 테이블 접근 권한 부족을 나타내는 SQLSTATE `42501`을 확인했다. 접속 실패나 테이블 미존재 오류를 성공으로 세지 않았다.

```text
same local id: unscoped=2 scoped=1, credit=200
rent reads credit SQLSTATE=42501
points reads rental SQLSTATE=42501
rent writes credit SQLSTATE=42501
final credit rows=1
```

`--suite`를 추가한 실행에서는 두 DB를 연결해 `PostgreSQL suite: 15 passed`를 확인했다. 변형이 끝나면 임시 사본과 DB를 정리한다. 이 변형에서 역할은 스키마를 생성할 수 있는 별도 실습 DB의 소유자다. 운영 계정은 마이그레이션 소유자와 런타임 최소 권한을 따로 설계한다. 테스트용 소스 치환은 어댑터 비교 도구이며 운영 프로필 선택은 명시적 구성으로 구현한다.

**중요한 한계**가 있다. 실제 DB에서 같은 테스트를 통과했다는 결과는 특정 행, 트랜잭션과 테스트 일정에 한정된다. 두 엔진의 잠금·격리 수준·고부하 성능이 같거나 모든 SQL이 이식 가능하다는 증거가 아니다. 고유 키 경합, 격리 수준 변경과 교착 상태의 진단은 각각 별도 시험한다.

### 11.4 지자체 식별은 어떻게 보완할까?

인증한 사용자가 접근 가능한 지역 집합을 확인하고 경로의 지역과 대상 자원 소유 지역을 대조한다. 조회마다 지역을 강제하는 저장 계약, 복합 키, 조건이 누락된 조회를 차단하는 회귀 시험을 제시한다. 필요하면 행 수준 보안을 추가로 검토하되 소유자 예외, 우회 권한, 커넥션 풀의 지역 문맥 초기화와 관리자 위임도 함께 검증한다. 이 예제에서 행 수준 보안을 적용한 결과로 보고하지 않는다.

| ID | 과제 | 판정 기준 |
|---|---|---|
| H01 | 대여·보상 계정으로 각자 소유한 업무 테이블을 사용한다. | 허용된 조회와 삽입이 성공한다. |
| H02 | 두 계정으로 타 모듈 테이블을 각각 읽는다. | 두 건이 모두 권한 부족으로 거절된다. |
| H03 | 대여 계정으로 보상 테이블에 행을 넣으려 한다. | 권한 오류와 원래 지급 한 건 보존을 확인한다. |
| H04 | 대여 번호 R1만 검색한 뒤 지역 조건을 추가한다. | 2행과 1행의 차이, 권한 확인과 필터링의 차이를 설명한다. |
| H05 | 같은 15개 검사를 PostgreSQL 변형에서 다시 실행한다. | 실제 DB 두 개의 이름, 통과한 테스트와 종료 상태를 확인한다. |
| H06 | 별도 사본에 행 수준 정책을 추가해 역할과 지역을 바꿔 본다. | 허용·거절 사례, 지역이 설정되지 않은 연결, 소유자 예외, 풀 재사용 결과를 기록한다. |

## 12. 실습 I · 최신 버전만 남겼는데 잔액이 틀리는 이유

### 12.1 예측하고 실행한다

여기부터는 **다른 정상 반납 한 건**을 추가한다. A의 U1은 첫 정상 지급 200점과 다음 정상 지급 300점을 받았다. B의 U1은 200점을 한 번 받았다. 원장에는 각 지급이 이미 한 번씩 확정됐다. `version`은 지역·사용자별로 증가하는 지갑 변경 순번이다. 앞의 지급 정책 버전과 구분한다.

| 지갑 | 변경 순번 | 변경액 | 반영 후 잔액 | 전달 조건 |
|---|---:|---:|---:|---|
| A·U1 | 1 | +200 | 1,200 | 두 번째 변경보다 늦게 도착할 수 있다. |
| A·U1 | 2 | +300 | 1,500 | 같은 변경이 한 번 더 도착한다. |
| B·U1 | 1 | +200 | 1,200 | A의 변경과 섞여 도착한다. |

A의 변경 2가 먼저 왔을 때 현재 잔액이 1,000점이라면 어떤 전략이 맞을까?

- **증분만 처리한다면** 1번 없이 300점부터 더한 후 늦은 1번을 버리면 1,300점이 된다. 200점이 빠졌다.
- **완전한 잔액 스냅샷을 신뢰한다면** 2번에 이전 변경까지 포함된 1,500점이 있다. 같은 지갑에서 그보다 오래된 스냅샷을 버릴 수 있다.
- **연속된 증분으로 검증한다면** 2번을 보관하고 1번을 기다린다. 누락을 알리고 필요한 데이터를 다시 얻은 뒤 1번부터 적용한다.

단순 덧셈만 있고 각각의 고유 지급을 확실히 식별해 한 번씩 모두 합산한다면 항상 순서를 기다릴 필요가 있는지도 묻는다. 중간 잔액, 한도 판정, 차감과 취소가 추가되면 어떤 가정이 깨지는지 시험한다.

**`projection.py`**

```python
from dataclasses import dataclass
from itertools import permutations


@dataclass(frozen=True)
class Credit:
    tenant: str
    user: str
    version: int
    change: int
    balance_after: int


class WalletView:
    def __init__(self):
        self.version = 0
        self.balance = 1000
        self.seen = {}

    def apply(self, event):
        n = event.version
        if n < 1:
            raise ValueError("invalid version")
        if n in self.seen:
            if self.seen[n] != event:
                raise ValueError("conflicting history")
            return
        self.seen[n] = event
        while self.version + 1 in self.seen:
            item = self.seen[self.version + 1]
            value = self.balance + item.change
            if value != item.balance_after:
                raise ValueError("incorrect amount")
            self.balance = value
            self.version += 1

    def missing(self):
        return sorted(set(range(1, max(self.seen, default=0) + 1)) - self.seen.keys())


def project(events):
    views = {}
    for e in events:
        key = (e.tenant, e.user)
        views.setdefault(key, WalletView()).apply(e)
    return views


def check(value):
    if not value:
        raise AssertionError("wrong projection")


a1 = Credit("A","U1",1,200,1200)
a2 = Credit("A","U1",2,300,1500)
b1 = Credit("B","U1",1,200,1200)
a, b = ("A","U1"), ("B","U1")
early = project([a2])[a]
check((early.balance, early.missing()) == (1000, [1]))
print("v2 first: balance=1000 missing=[1]")

naive, last = 1000, 0
for event in [a2, a1]:
    if event.version > last:
        naive += event.change
        last = event.version
snapshot = max([a2, a1], key=lambda e: e.version).balance_after
check((naive, snapshot) == (1300, 1500))
print("newest delta only=1300 newest full snapshot=1500")

orders = set(permutations([a1, a2, a2, b1]))
for events in orders:
    state = project(events)
    check((state[a].balance, state[b].balance) == (1500, 1200))
    check(state[a].missing() == state[b].missing() == [])
check(len(orders) == 12)
print("12 distinct orders: A=1500 B=1200")

try:
    project([a1, Credit("A","U1",1,900,1900)])
except ValueError as error:
    check(str(error) == "conflicting history")
    print("same version with different data: rejected")
else:
    raise AssertionError("conflicting history accepted")
```

```bash
python3 projection.py
```

기준 실행 결과는 다음과 같다.

```text
v2 first: balance=1000 missing=[1]
newest delta only=1300 newest full snapshot=1500
12 distinct orders: A=1500 B=1200
same version with different data: rejected
```

항목 네 개 중 A의 순번 2가 두 번 있으므로 구분되는 순서는 4! ÷ 2! = 12개다. 모든 순서에서 최종값이 일치하더라도 누락된 사건이 영원히 도착하지 않는 경우에는 재수집 절차가 필요하다. 이 코드는 작은 고정 입력을 가정하고 기록을 메모리에 유지한다. 실무에서는 과도하게 큰 버전 간격을 제한하고 보류 건수·시간 상한, 처리 위치의 영속화, 재시작과 원장 대사를 설계한다.

### 12.2 CQRS와 이벤트 소싱의 적용 범위

조회 전용 표를 쓰더라도 쓰기 상태의 진실이 현행 행인지 변경 이력인지에 따라 설계는 다르다. 7절의 대여 모델은 현재 대여 상태를 보존하고 전송을 위해 Outbox를 둔다. 12절은 별도 샘플 이력에서 읽기 모델을 계산한다. 이를 합쳐 시스템 전체가 이벤트 소싱을 한다고 설명하지 않는다.

새 읽기 모델을 만들 때는 현재 화면을 유지하고 새 투영을 별도 위치에 쌓는다. 기준 시점과 원천의 마지막 반영 위치, 건수·합계·샘플 차이를 확인한 뒤 읽기만 전환한다. 다시 만들기 경로에서 지급·알림·장치 호출이 발생하면 즉시 중단하는 검사를 포함한다.

| ID | 과제 | 판정 기준 |
|---|---|---|
| I01 | 증분 2번을 먼저 적용하고 오래된 항목을 무시한다. | 잘못된 1,300점이 왜 만들어지는지 밝힌다. |
| I02 | 완전한 스냅샷의 최신 순번을 사용한다. | 1,500점과 안전하게 이전 버전을 무시할 전제 조건을 설명한다. |
| I03 | 2번만 전달하고 1번을 보류한다. | 확정된 조회 잔액 1,000점, 누락 순번 1과 대기 상태를 구분한다. |
| I04 | 중복과 다른 지역을 섞어 12개 순열로 실행한다. | A는 1,500점, B는 1,200점으로 모두 일치한다. |
| I05 | 같은 지갑 순번에 다른 금액을 보낸다. | 내용 충돌을 감지하고 정정 절차 없이 덮어쓰지 않는다. |
| I06 | 읽기 모델을 별도 공간에 재구축한다. | 전환 직전 대사 결과와 원장 변경·중복 지급·외부 알림 0건을 검증한다. |

## 13. 실습 J · 보상을 독립 서비스로 분리할 조건을 시험한다

### 13.1 비교할 세 가지 설계

분리 결론을 정해 놓지 않는다. 먼저 실제 업무 계약과 운영자가 감당할 수 있는 실패 유형을 정한다.

| 기준 | 하나의 로컬 트랜잭션 | 한 배포 안의 별도 커밋 | 독립 보상 서비스 |
|---|---|---|---|
| 적합한 요구 | 반납과 적립이 모두 되거나 함께 실패해야 한다. | 반납 확정과 지급 지연을 구분할 수 있다. | 지연 허용에 더해 독립 운영으로 얻을 이점이 있다. |
| 기술적 가정 | 같은 트랜잭션으로 처리할 수 있는 저장소와 자원 | 기준 예제의 두 저장 경계와 명시적 전달 | 직렬화한 계약, 별도 프로세스, 독립 저장과 관측 |
| 지급 실패 시 | 같은 커밋의 반납까지 롤백될 수 있다. 물리적 잠금은 별개다. | 반납을 유지하며 미처리를 추적한다. 한 프로세스의 장애는 공유한다. | 보상 지연을 격리할 수 있으나 네트워크·브로커·공유 자원 실패가 추가된다. |
| 배포 | 한 번에 변경 | 모듈 코드 변경이 독립적이어도 한 산출물을 배포할 수 있다. | 서비스별 배포와 호환 기간, 계약 시험, 권한·당직 비용이 필요하다. |
| 평가 | 업무가 중간 상태를 허용하지 않으면 우선 검토 | 단순한 운영과 명시적 경계가 필요할 때 검토 | 변경 이력·격리 이득·팀 역량·운영 비용을 측정해 판단 |

첫 번째 설계는 업무 성공의 의미가 다르다. 세 안을 동일한 실패 기준으로 점수화하려면 먼저 해당 업무 약속을 충족하는 후보만 남긴다. 두 번째와 세 번째의 실험에서는 요청량, 데이터, 시간 예산, 초기 상태, 장애 시점을 맞춘다.

### 13.2 통신 경계를 넘어갈 때 추가할 계약

아래는 기준 이벤트를 전송하기 위한 **교재 전용 JSON 설계안**이다. 표준 준수나 전송 성공을 주장하지 않는다. 먼저 이 형식을 골든 파일로 저장하고 실제 생산자·소비자의 직렬화와 역직렬화를 시험한다.

```json
{
  "type": "rental.returned",
  "schemaVersion": 1,
  "source": "rental",
  "tenant": "A",
  "eventId": "E1",
  "rentalId": "R1",
  "rider": "U1",
  "bike": "B17",
  "returnedAt": "2026-03-31T14:59:59.999Z"
}
```

- `schemaVersion`은 메시지 구조의 버전이다. 산식 버전은 보상 모듈이 선택한다. 지갑 순번은 원장이 별도로 부여한다.
- 신규 발행자를 추가하면 `source`와 지역의 범위를 고려해 수신 키를 재정의한다. 기존 이벤트를 재발행할 때도 업무 키를 보존한다.
- 공개 계약에 실을 식별자의 범위와 접근 주체, 보존 기한을 명시한다. 원장과 로그에 불필요한 개인 정보나 인증 토큰을 남기지 않는다.
- Java 클래스 자체를 공유하는 방식과 독립 스키마에서 각자 타입을 만드는 방식을 비교한다. 필드의 이름·자료형이 맞아도 의미가 달라진 경우를 넣는다.

**두 번째 변경은 지정 대여소 조건이다.** v1에는 반납 대여소가 없다. 대여 모듈이 확인한 대여소 식별자와 그 근거 시점을 v2에 담는 안을 설계한다. 이번에는 정책 판단에 필요한 사실도 달라진다. 이전 사건에 대해 사용자의 현재 위치나 자전거의 현재 대여소로 과거 사실을 채우지 않는다.

| 발행자 | 소비자 | 확인할 조건 |
|---|---|---|
| 구 | 구 | 기존 결과가 재현된다. |
| 구 | 신 | 구 규칙 적용 대상과 신규 규칙에 필요한 증거 누락을 구분한다. 필요한 사실이 없으면 보류·조사한다. |
| 신 | 구 | 구 소비자가 새 필드를 무시해도 과지급이 없는지 검증한다. 새 의미를 모르면 라우팅·기능 활성화를 제한한다. |
| 신 | 신 | 정책 효력 시각과 대여소 증거를 검증한다. 누락·충돌·재전달까지 시험한다. |

### 13.3 분리와 복귀는 같은 계획에 쓴다

1. **기준선 확보**. 같은 합성 반납 요청으로 현재 성공률·지연·대기량·지급 수를 기록한다. 근거가 없으면 값을 채우지 않는다.
2. **계약 분리**. 내부 타입 참조와 타 모듈 SQL을 제거하고 양쪽이 처리할 공개 계약을 검증한다. 기존 모듈이 쓰기 권한을 유지한다.
3. **그림자 검증**. 신규 서비스는 비교용 저장 공간에 계산 결과만 쓴다. 자동 지급·발송은 끈다. 업무 키, 수령자, 금액, 적용 정책과 누락 건수를 대조한다.
4. **쓰기 권한 전환**. 이전 작성자를 중지하고 이미 진행 중인 건과 마지막 처리 위치를 확인한다. 오래된 작업자가 다시 쓸 수 없도록 소유권을 검증하고 인수한 쪽만 지급한다. 단순 플래그 전파에 의존하지 않는다.
5. **전환 후 검증**. 승인된 작은 대상에서 미처리 나이, 실패, 중복 지급, 원장 차이와 타 지역 영향을 확인한다. 잘못된 지급이나 지역 노출은 즉시 중단 조건으로 둔다.
6. **복귀**. 신규 쓰기 중지, 경계 시각과 미확인 작업 기록, 신규 지급 내역 인계와 중복 방지 정보 이관, 대사, 이전 작성자 재개 순으로 검토한다. 이미 발생한 실제 지급은 승인된 정정 거래로 다룬다.
7. **정리**. 구 버전의 마지막 독자와 미처리 이벤트가 사라졌는지 확인하고 재처리 기간을 감안해 호환 계층을 종료한다.

| ID | 과제 | 판정 기준 |
|---|---|---|
| J01 | 반납과 보상 호출을 로컬의 별도 프로세스로 바꾼다. | 소스 의존, 네트워크 경로, DB·프로세스 종료 범위가 어떻게 바뀌는지 제시한다. |
| J02 | 소비자가 저장한 직후 응답을 유실시킨다. | 같은 업무 키로 재전달해도 원장 한 건이 유지되며 미확인을 해소한다. |
| J03 | 구·신 계약의 네 조합을 실행한다. | 구문 호환과 업무 의미 호환을 별도 판정하고 누락된 사실을 임의로 생성하지 않는다. |
| J04 | 보상만 중단하고 대여·반납 경로에 합성 요청을 보낸다. | 반납 결과, 대기 누적과 복구 소요, 포화 시 중단 기준을 기록한다. |
| J05 | 그림자 검증에서 한 건의 의도적인 금액 차이를 넣는다. | 실지급 없이 대사 차이를 검출하고 전환을 보류한다. |
| J06 | 쓰기 주체 전환과 복귀를 순서대로 실행한다. | 각 시점의 작성 권한, 과거 지급 인계, 누락·중복·타 지역 영향과 재개 조건을 증명한다. |

## 14. 종합 프로젝트 · 돌멩이 서비스의 대여와 보상 경계 설계

### 14.1 수행 범위와 진입 순서

‘보상을 분리했다’는 결론을 미리 정해 두지 않는다. 개발팀은 작고 첫 출시를 준비한다는 상황에서 출발한다. 같은 반납과 보상 규칙을 유지한 채 도입 비용과 실패 범위가 어떻게 달라지는지 비교하라.

| 단계 | 실제로 만들 결과 | 다음 단계에 들어갈 조건 |
|---|---|---|
| 1. 문제 기록 | 용어 사전, 업무 사건표, 모델별 소유자, 주요 미결정 사항 | 유효한 반납 시각, 지급 조건, 보류 가능 여부가 분명하다. |
| 2. 단순 기준안 | 한 애플리케이션에서 동작하는 반납·보상, 로컬 모의 장치와 테스트 | 정상 금액, 시각 경계, 중복과 지역 구분을 재현한다. |
| 3. 모듈형 단일 배포 | 6~10절 예제 위에 로컬 API와 지속 저장, 재시도와 운영 조회를 추가한다. | 실제 프로세스 재시작 뒤 미확인 작업을 다시 찾고 지급 결과를 대조한다. |
| 4. 서비스 분리 변형 | 독립 보상 프로세스, 버전이 명시된 전송 계약, 외부 효과 없는 비교 모드 | 발행·확인 중단과 계약 변경을 넣어 기준안과 비교한다. |
| 5. 최종 결정 | 채택·보류·재통합 중 선택, 변경 비용표, 전환·복귀와 인수 문서 | 다른 개발자가 새 폴더에서 같은 실패와 복구를 재현한다. |

모든 구현은 로컬 합성 데이터와 모의 장치로 수행한다. 사용 중인 지자체 시스템, 실제 자전거, 결제·마일리지 계정 또는 조직의 운영 리소스에 연결하지 않는다. Git 원격 게시, 클라우드 배포와 실제 서비스 변경은 이 과제의 범위에서 제외한다.

### 14.2 최소 API와 업무 계약

다음은 교육용 API 초안이다. 도메인 결정을 먼저 정리한 뒤 경로, 상태 코드와 본문, 오류 분류를 확정한다. API마다 요청·응답 예시와 자동화된 성공·실패 검사를 작성한다.

| 동작 | 예시 계약 | 반드시 확인할 것 |
|---|---|---|
| 지도 조회 | `GET /tenants/A/stations/S1` | 조회 버전, 관측 시각, 오래된 값의 표시, 최종 자전거 확보와 구분 |
| 대여 요청 | `POST /tenants/A/rentals` | 요청 키 K1과 요청 내용의 동일성, 자전거 확보, R1·C1의 안정적인 재조회 |
| 장치 결과 | 모의 장치가 C1의 성공·실패·지연·중복을 전달한다. | 상태가 불명확한 자전거 재배정 금지, 늦은 결과의 처리 책임 |
| 반납 요청 | `POST /tenants/A/rentals/R1/returns` | 인증한 이용자, 대상 지역과 대여 권한, 잠금·시각·대여소 증거, 반납 처리와 지급 결과의 차이 |
| 처리 조회 | `GET /tenants/A/rentals/R1` | 진행 중, 반납 확정, 보상 대기·지급·검토 상태와 기준 시각 |
| 원장 조회 | `GET /tenants/A/me/rewards` | 사용자별 권한, 지급 목적과 버전, 조회 지연 및 재처리 기준 |
| 운영자 조사 | 내부 접근이 통제된 읽기 전용 사건 조회 | 지역 범위·역할 확인, 시각 순서, 미확인 발송, 중복 거절, 수동 조치 이력 |

실패 응답에는 클라이언트가 안전하게 다시 할 수 있는 일, 상태 확인 위치, 다시 시도하면 안 되는 충돌을 구분한다. 사용자 입력만으로 지역 권한이나 마일리지 금액을 결정하지 않는다. 브라우저·장치의 시각과 서버가 수용하는 증거 시각이 다를 수 있다. 시계 불일치와 지연 신고를 어떻게 처리할지 업무 합의가 없는 경우 가정으로 표시한다.

### 14.3 설계를 바꾸는 세 번의 요구 변경

**변경 1. 지급 단가만 바뀐다.** 자정 이후 300점 대신 350점을 가정한다. 정책 선택, 과거 정산 불변, 테스트 두 곳, 실제 산출물과 배포 단위를 확인한다.

**변경 2. 지정된 대여소에서만 지급한다.** 새 반납 증거가 필요하다. 확정 대여소와 적용 기간, 자정에 걸친 규칙 변경, 과거 사건, 계약 버전, 구 소비자 호환과 관측 기준을 검토한다. 실습에서는 S1이 대상이고 S2는 대상 외라고 가정한다. ‘대상 외’, ‘대여소 정보 미확인’, ‘처리 지연’을 하나의 미지급 상태로 뭉치지 않는다.

**변경 3. 지역 간 통합 지갑을 도입한다.** 지역 식별은 대여와 원천 증거에 계속 필요하다. 다른 지역의 동일한 로컬 사용자 ID를 같은 사람으로 간주하지 않는다. 신뢰할 수 있는 통합 계정 매핑, 지급 원천 지역, 사용 지역, 정산 및 정정의 소유자, 매핑 실패와 이전 정책을 새로 설계한다. 기존 지역별 시험과 분리한다.

변경마다 아래 항목을 같은 표에 채운다. 실제 파일 차이와 테스트 결과를 근거로 하고 변경 횟수만으로 구조를 평가하지 않는다.

| 평가 항목 | 증거 | 흔한 오해 |
|---|---|---|
| 소스 변경 | 변경한 업무·테스트 파일, 의존선의 추가와 삭제 | 클래스가 적으면 수정 위험도 작다. |
| 계약 변경 | 신규 사실, 소비자 조합, 필요한 배포 순서 | 필드를 선택 사항으로 두면 의미도 항상 호환된다. |
| 데이터 변경 | 원장과 지급 키, 기존 데이터 이전·검증 범위 | 스키마를 되돌리면 외부 업무도 취소된다. |
| 운영 영향 | 배포 수, 대기 시간, 추가 경보와 당직 절차 | 모듈을 나누면 장애가 자동 격리된다. |
| 사용자 경험 | 결과가 확정되는 시점, 대기·거절·재조회 안내 | 응답 코드만 정상이라면 사용자 업무도 끝났다. |

### 14.4 필수 인수 시험

| 상황 | 의도적으로 바꿀 조건 | 통과하려면 |
|---|---|---|
| 정상 대여 | A의 U1이 K1로 B17을 요청 | 유효한 확보 1건과 업무상 명령 C1 1개를 추적한다. 네트워크 시도 횟수는 별도다. |
| 승인 응답 유실 | 요청 저장 직후 응답을 생략하고 같은 K1 재시도 | 같은 R1·C1을 돌려주며 다른 내용으로 K1을 재사용하면 충돌한다. |
| 장치 결과 불명 | C1의 성공이 늦게 도착 | 정해 둔 확인 절차와 상태 전이가 작동하며 다른 사용자에게 중복 배정하지 않는다. |
| 지역 정지 | 조회 직후, 최종 승인 전후에 지역 상태 변경 | 기준 시점별 승인·거절과 기존 대여의 안전한 반납 규칙을 입증한다. |
| 자정 전후 | 1밀리초 전과 경계 정각에 반납 | 확정 시각별 정책 v1과 v2가 선택된다. 지연 시간이 금액을 바꾸지 않는다. |
| 지급 장애 | 보상 담당 프로세스 중단 | 반납 확정 기록과 미처리가 남고 재개 시 누락과 과지급이 없다. |
| 확인 유실 | 지급 저장 직후 확인을 생략 | 재전달 뒤 한 건만 지급되며 잔여 미확인이 해소된다. |
| 내용 충돌 | 같은 E1 또는 새 E2에 다른 수령자를 지정 | 지급을 늘리지 않고 조사 대상으로 분리한다. |
| 지역 간 로컬 ID 중복 | A·B 모두 R1, B17, E1 사용 | 모듈 권한과 지역 권한을 따로 시험한다. 요청 범위를 넘어선 기록을 반환하지 않는다. |
| 누락·역전 | 지갑의 변경 순번 2부터 전달 | 불완전한 값을 최종 잔액으로 확정하지 않는다. 재조회나 재구축으로 원장과 일치한다. |
| 구·신 계약 공존 | 새 지급 조건을 이전 소비자와 혼재 | 조건 누락으로 잘못 지급하지 않는다. 과거 지급의 조건과 결과를 보존한다. |
| 이관과 복귀 | 새 작성자 전환 직후 한 건 확정 후 되돌림 | 이미 확정한 내역과 중복 방지 정보를 인계한 뒤 이전 작성자가 재개한다. |

### 14.5 설계 결정 기록 한 건의 완성 예

**ADR-001 · 반납과 보상의 첫 배포 경계**

- **상태**는 교육용 제안이다. 실서비스 팀의 승인이나 측정된 운영 결과를 의미하지 않는다.
- **맥락**은 반납 확정이 보상 처리 속도에 매이지 않아야 하며, 적립이 뒤늦게 보일 수 있다는 가정이다. 초기에 함께 배포할 수 있고 독립 운영 이익은 측정되지 않았다.
- **결정**은 하나의 배포 안에서 대여와 보상의 코드·저장·커밋 경계를 나누는 것이다. 반납과 발송 대기를 함께 커밋하고 보상은 수신과 지급을 함께 커밋한다.
- **대안**은 하나의 트랜잭션과 독립 서비스다. 즉시 동시 확정이 필수라면 전자가 더 단순하다. 독립 배포가 잦거나 자원 격리 효과가 확인된다면 후자의 가치가 커진다.
- **부담**은 미처리 기록의 재시도와 정리, 운영 대사, 사용자 대기 상태다. 프로세스가 멈추면 두 모듈이 함께 영향을 받는다.
- **재검토 조건**은 약속한 지급 지연 한도 초과, 다른 팀과의 동시 배포가 반복적으로 발목을 잡는 경우, 보상 부하가 반납 처리에 미치는 영향이 테스트로 확인된 경우다. 근거가 될 지표와 담당자를 붙여 실제 판단한다.
- **복귀 방법**은 새 작성 중지, 확정 내역 대사, 미처리 위치 인수, 기존 작성자 재개다. 기존 지급은 원장 정정 없이 삭제하지 않는다.

이 형식을 본떠 데이터 소유권, 계약 변경과 이전, 지자체별 격리, 관측과 복구에 관한 결정을 추가한다. 채택한 안에 가장 불리한 반례 하나와 그 경우 달라지는 선택을 반드시 남긴다.

## 15. 집필 근거와 사전 검증 범위

### 15.1 원문을 찾는 순서

아래 링크는 이 지시서를 만들며 확인한 참고 경로다. 표준과 제품 동작은 명세·해당 버전의 공식 문서를 먼저 확인한다. 설계 원칙과 패턴은 제안자가 설명한 동기, 독립된 적용 사례와 반례를 함께 읽는다. 클라우드 제공자의 설계 지침과 특정 프레임워크의 규칙을 모든 소프트웨어의 필수 조건으로 확대하지 않는다.

최종 원고에는 기술 주장 가까이에 해당 근거를 연결한다. 출처 목록에는 장 번호, 문서명, 해당 절, 적용 버전, 실제 확인일, 링크를 기록한다. 원문에서 직접 확인한 사항, 로컬 실험에서 관찰한 사항, 교육용 가정, 팀이 내려야 할 결정을 표시한다. 변경되는 URL의 예제와 이 교재의 실행 버전이 다르면 차이를 명시한다.

| 찾아볼 질문 | 원문과 기술 문서 |
|---|---|
| 변경 비용과 품질을 어떤 관점으로 볼까? | [SEI ATAM](https://www.sei.cmu.edu/library/atam-method-for-architecture-evaluation/) · [arc42 품질 모델](https://quality.arc42.org/) · [arc42 구성](https://arc42.org/overview) · [Kruchten 4+1](https://www.cs.ubc.ca/~gregor/teaching/papers/4+1view-architecture.pdf) |
| 무엇을 그려야 할까? | [C4 다이어그램](https://c4model.com/diagrams) · [동적 흐름](https://c4model.com/diagrams/dynamic) · [배치도](https://c4model.com/diagrams/deployment) · [Michael Nygard의 ADR](https://cognitect.com/blog/2011/11/15/documenting-architecture-decisions) · [MADR](https://adr.github.io/madr/) |
| 업무 모델의 의미는 어디까지인가? | [유비쿼터스 언어](https://martinfowler.com/bliki/UbiquitousLanguage.html) · [바운디드 컨텍스트](https://martinfowler.com/bliki/BoundedContext.html) · [애그리거트](https://martinfowler.com/bliki/DDD_Aggregate.html) · [값 객체](https://martinfowler.com/bliki/ValueObject.html) · [EventStorming](https://www.eventstorming.com/) |
| 어떻게 경계를 찾아갈까? | [도메인 분석](https://learn.microsoft.com/en-us/azure/architecture/microservices/model/domain-analysis) · [전술적 DDD](https://learn.microsoft.com/en-us/azure/architecture/microservices/model/tactical-domain-driven-design) · [서비스 경계 후보](https://learn.microsoft.com/en-us/azure/architecture/microservices/model/microservice-boundaries) · [반부패 계층](https://learn.microsoft.com/en-us/azure/architecture/patterns/anti-corruption-layer) |
| 복잡도가 언제 모델을 필요로 하는가? | [Transaction Script](https://martinfowler.com/eaaCatalog/transactionScript.html) · [Domain Model](https://martinfowler.com/eaaCatalog/domainModel.html) · [Service Layer](https://martinfowler.com/eaaCatalog/serviceLayer.html) · [Anemic Domain Model](https://martinfowler.com/bliki/AnemicDomainModel.html) |
| 안쪽 규칙과 기술을 어떻게 분리할까? | [Cockburn의 Hexagonal Architecture](https://alistair.cockburn.us/hexagonal-architecture/) · [Martin의 Clean Architecture](https://blog.cleancoder.com/uncle-bob/2012/08/13/the-clean-architecture.html) · [Repository](https://martinfowler.com/eaaCatalog/repository.html) · [Data Mapper](https://martinfowler.com/eaaCatalog/dataMapper.html) |
| 모듈 단위와 빌드 단위는 어떻게 다를까? | [Gradle Java Library](https://docs.gradle.org/current/userguide/java_library_plugin.html) · [Maven 멀티 모듈](https://maven.apache.org/guides/mini/guide-multiple-modules.html) · [Maven 생명주기](https://maven.apache.org/guides/introduction/introduction-to-the-lifecycle.html) · [Surefire 클래스패스](https://maven.apache.org/surefire/maven-surefire-plugin/examples/configuring-classpath.html) |
| 실행 조합과 언어의 동작은 어디서 확인할까? | [Spring Boot 4.1 요구사항](https://docs.spring.io/spring-boot/4.1/system-requirements.html) · [Java 21 실행기](https://docs.oracle.com/en/java/javase/21/docs/specs/man/java.html) · [Instant](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/time/Instant.html) · [CyclicBarrier](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/CyclicBarrier.html) · [순열](https://docs.python.org/3/library/itertools.html) |
| Spring Modulith 2.1의 공개 범위는 무엇인가? | [모듈 탐색과 구조](https://docs.spring.io/spring-modulith/reference/2.1/fundamentals.html) · [모듈 검증](https://docs.spring.io/spring-modulith/reference/2.1/verification.html) · [모듈 단위 통합 테스트](https://docs.spring.io/spring-modulith/reference/2.1/testing.html) · [이벤트와 발행 기록](https://docs.spring.io/spring-modulith/reference/2.1/events.html) |
| 검증 규칙과 문서는 어떻게 자동화할까? | [모듈 문서화](https://docs.spring.io/spring-modulith/reference/2.1/documentation.html) · [버전 호환성](https://docs.spring.io/spring-modulith/reference/2.1/appendix.html) · [런타임 지원](https://docs.spring.io/spring-modulith/reference/2.1/runtime.html) · [ArchUnit User Guide](https://www.archunit.org/userguide/html/000_Index.html) |
| Spring의 트랜잭션은 어디까지 적용되는가? | [프로그램 방식](https://docs.spring.io/spring-framework/reference/data-access/transaction/programmatic.html) · [선언적 트랜잭션](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/annotations.html) · [커밋과 이벤트](https://docs.spring.io/spring-framework/reference/data-access/transaction/event.html) · [전파](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/tx-propagation.html) · [롤백](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/rolling-back.html) |
| DB 연결과 테스트 초기화는 어떻게 동작할까? | [내장 DB](https://docs.spring.io/spring-framework/reference/data-access/jdbc/embedded-database-support.html) · [JDBC 핵심 클래스](https://docs.spring.io/spring-framework/reference/data-access/jdbc/core.html) · [초기화](https://docs.spring.io/spring-framework/reference/data-access/jdbc/initializing-datasource.html) · [연결과 데이터 소스](https://docs.spring.io/spring-framework/reference/data-access/jdbc/connections.html) |
| 실행 증거를 어떻게 만들까? | [Spring Boot 테스트](https://docs.spring.io/spring-boot/4.1/reference/testing/spring-boot-applications.html) · [JUnit](https://docs.junit.org/current/user-guide/) · [H2 기능](https://h2database.com/html/features.html) · [H2 SQL](https://h2database.com/html/commands.html) · [Testcontainers PostgreSQL](https://java.testcontainers.org/modules/databases/postgres/) |
| PostgreSQL 17을 격리해 재현하는 방법은? | [initdb](https://www.postgresql.org/docs/17/app-initdb.html) · [pg_ctl](https://www.postgresql.org/docs/17/app-pg-ctl.html) · [비밀번호 인증](https://www.postgresql.org/docs/17/auth-password.html) · [pgJDBC 연결](https://jdbc.postgresql.org/documentation/use/) · [드라이버 다운로드](https://jdbc.postgresql.org/download/) |
| 스키마·테이블과 행의 권한이 어떻게 다른가? | [역할](https://www.postgresql.org/docs/17/user-manag.html) · [스키마](https://www.postgresql.org/docs/17/ddl-schemas.html) · [권한](https://www.postgresql.org/docs/17/ddl-priv.html) · [행 수준 보안](https://www.postgresql.org/docs/17/ddl-rowsecurity.html) · [오류 코드](https://www.postgresql.org/docs/17/errcodes-appendix.html) |
| 동시 쓰기는 어디에서 충돌할까? | [PostgreSQL 17 제약](https://www.postgresql.org/docs/17/ddl-constraints.html) · [명시적 잠금](https://www.postgresql.org/docs/17/explicit-locking.html) · [트랜잭션 격리](https://www.postgresql.org/docs/17/transaction-iso.html) |
| 동기·비동기 계약은 어떻게 기술할까? | [OpenAPI 3.1.1](https://spec.openapis.org/oas/v3.1.1.html) · [AsyncAPI 3.0.0](https://www.asyncapi.com/docs/reference/specification/v3.0.0) · [CloudEvents 1.0.2](https://github.com/cloudevents/spec/blob/v1.0.2/cloudevents/spec.md) · [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457.html) · [RFC 9110](https://www.rfc-editor.org/rfc/rfc9110.html) · [RFC 3339](https://www.rfc-editor.org/rfc/rfc3339.html) |
| 계약의 변화와 전달 범위를 어떻게 검증할까? | [Pact](https://docs.pact.io/) · [스키마 호환성](https://docs.confluent.io/platform/current/schema-registry/fundamentals/schema-evolution.html) · [Kafka 설계](https://kafka.apache.org/41/design/design/) · [마이크로서비스 테스트 전략](https://martinfowler.com/articles/microservice-testing/) |
| 이벤트가 어디까지 보장하는가? | [이벤트 기반 설계의 여러 의미](https://martinfowler.com/articles/201701-event-driven.html) · [Transactional Outbox](https://microservices.io/patterns/data/transactional-outbox.html) · [Idempotent Consumer](https://microservices.io/patterns/communication-style/idempotent-consumer.html) · [AWS Outbox 사례](https://docs.aws.amazon.com/prescriptive-guidance/latest/cloud-design-patterns/transactional-outbox.html) |
| 조회 모델과 상태의 원천은 같은가? | [Fowler의 CQRS](https://martinfowler.com/bliki/CQRS.html) · [Event Sourcing](https://martinfowler.com/eaaDev/EventSourcing.html) · [Azure CQRS](https://learn.microsoft.com/en-us/azure/architecture/patterns/cqrs) · [이벤트 소싱의 고려사항](https://learn.microsoft.com/en-us/azure/architecture/patterns/event-sourcing) |
| 분산 업무의 실패는 누가 조율하는가? | [Saga](https://microservices.io/patterns/data/saga.html) · [보상 트랜잭션](https://learn.microsoft.com/en-us/azure/architecture/patterns/compensating-transaction) · [사가 설계](https://learn.microsoft.com/en-us/azure/architecture/patterns/saga) · [코레오그래피](https://learn.microsoft.com/en-us/azure/architecture/patterns/choreography) |
| 서비스를 왜 분리할까? | [Microservices](https://martinfowler.com/articles/microservices.html) · [Monolith First](https://martinfowler.com/bliki/MonolithFirst.html) · [Database per Service](https://microservices.io/patterns/data/database-per-service.html) · [업무 능력 기준 분해](https://docs.aws.amazon.com/prescriptive-guidance/latest/modernization-decomposing-monoliths/decompose-business-capability.html) · [하위 도메인 기준 분해](https://docs.aws.amazon.com/prescriptive-guidance/latest/modernization-decomposing-monoliths/decompose-subdomain.html) |
| 어떻게 안전하게 전환할까? | [Strangler Fig](https://martinfowler.com/bliki/StranglerFigApplication.html) · [Branch by Abstraction](https://martinfowler.com/bliki/BranchByAbstraction.html) · [Parallel Change](https://martinfowler.com/bliki/ParallelChange.html) · [Feature Flag](https://martinfowler.com/bliki/FeatureFlag.html) · [점진적 이관](https://learn.microsoft.com/en-us/azure/architecture/patterns/strangler-fig) |
| 추적과 업무 대사는 어떤 점이 다른가? | [W3C Trace Context](https://www.w3.org/TR/trace-context/) · [문맥 전파](https://opentelemetry.io/docs/concepts/context-propagation/) · [추적 신호](https://opentelemetry.io/docs/concepts/signals/traces/) |

### 15.2 이 지시서에 포함한 기준 파일에서 사전 확인한 범위

| 범위 | 확인한 결과 | 남아 있는 검증 |
|---|---|---|
| 첫 Java 실험 | 처리 시각 300점과 반납 시각 200점의 차이, 정각의 300점과 가상 대안 350점을 확인했다. | 실제 운영 정책과 시간 신뢰성, 지역별 예외 |
| Spring Boot와 H2 | Spring 컨텍스트에서 H2 두 개를 사용해 업무 흐름 11건과 구조 4건이 통과했다. | 외부 API, 서비스 재기동 뒤 영속성, 실제 장치와 전송 시스템 |
| 고의 위반 | 내부 타입 참조와 JDBC 의존을 각각 추가했다. 지정한 구조 검사만 실패했다. | 동적 호출, 모든 공개 타입의 세부 허용 목록과 운영 중 권한 |
| 정책 변경 | 산식을 바꾼 임시 사본에서 기존 기대값 두 건이 실패했다. 새 가정에 맞춘 두 기대값으로 전체 15건이 통과했다. | 운영 중 과거 정책 버전 유지, 실제 기존 지급 데이터 이전 |
| PostgreSQL 권한 | 두 로그인 계정에서 다른 모듈 테이블 접근 세 건이 42501로 거절됐다. 지역 조건이 없을 때 2행, 있을 때 1행이었다. | 행 수준 정책, 권한 위임, 커넥션 풀과 실제 인증 경로 |
| PostgreSQL 변형 | 임시 클러스터 내부의 두 데이터베이스로 Spring 구성만 교체했다. 같은 업무 흐름 11건과 구조 4건이 통과했다. | 장기 경합, 장애 조치, 운영 부하와 모든 격리 수준 |
| 지갑 조회 | 전달 순서 12가지, 버전 누락, 같은 순번의 다른 내용을 확인했다. | 대용량 재구축, 저장한 진행 위치에서 복구, 운영 중 읽기 전환 |
| 통합 시나리오 | 서비스 분리, 계약 호환, 데이터 전환과 복귀 기준을 제시했다. | 별도 프로세스, 실제 메시지 브로커, 운영자 승인과 전체 인수 시험 |

시험 환경은 Linux, OpenJDK 21, Maven 3.9.11, Spring Boot 4.1.3, Spring Framework 7.0.11, Spring Modulith Core 2.1.3, ArchUnit 1.4.2, H2 2.4.240, PostgreSQL 17.12, pgJDBC 42.7.14, Python 3.12다. 버전은 재현을 위한 기록이다. 다른 환경에서의 호환성은 다시 확인한다.

H2에서 15건, PostgreSQL에서 **같은 15건**을 재실행했다. 서로 다른 테스트 30건으로 세지 않는다. 구조 검사는 DB를 바꿔도 동일한 코드 의존을 확인한다. `--suite`는 테스트용 조립을 바꾼 사본이며 새로운 배포 서비스가 아니다. 이 표에는 접근이 허가된 로컬의 합성 실험만 기록했다.

15절의 결과를 집필자 자신의 실행 기록으로 옮겨 적지 않는다. 60개 과제에는 설명, 비교, 설계와 새 구현 과제가 포함된다. 기준 파일에 대한 검증과 독자가 완성할 과제의 상태를 각각 표시한다.

## 16. 교재 납품과 완료 기준

### 16.1 한 권으로 읽고 필요한 부분만 고칠 수 있게 만든다

새 작업은 `Software_Architecture_A_to_Z/` 전용 폴더에서 시작한다. 독자의 시작점은 `README.md` 하나로 통일한다. 합본은 부별 원고에서 생성하고 중복 제목, 상대 경로, 표·다이어그램, 코드와 숫자의 일치를 검사한다. 모든 텍스트는 UTF-8로 저장한다.

| 파일 또는 경로 | 필수 내용 |
|---|---|
| `README.md` | 첫 질문, 독자별 경로, 필요한 도구, 첫 실험 실행·종료, 장·실습·증상 색인과 검증 범위 |
| `parts/01-foundations.md`부터 `parts/16-capstone.md`까지 | 부마다 네 장씩 00~63장. 핵심 질문, 선수 지식, 앞뒤 장과 대표 실습·해설 연결 |
| `Software_Architecture_All_in_One.md` | 독립적으로 읽을 수 있는 합본. 본문·그림·예제·설계 결정과 반례·문제·풀이·근거 포함 |
| `lab09/` | 지시서 속 기준 파일 27개를 경로 그대로 보관한다. 깨끗한 사본으로 재현할 시작과 정리 방법을 남긴다. |
| `exercises/` | 실습 A~J의 60개 과제별 실습지, 추가 구현, 입력 데이터, 실행 기록, 오류와 복구 |
| `exercises/verification.md` | 60개 ID별 상태와 증거 링크, 사용한 버전, 작성·실행한 주체, 미확인 이유와 재검증 절차 |
| `architecture/` | 용어집, 컨텍스트 맵, 업무 상태도, 코드 의존도와 실행 순서, 배포도, 데이터 소유권·권한과 품질 시나리오 |
| `architecture/decisions/` | 대안과 기각 사유, 채택 결정, 비용, 반례, 복귀 방법, 재검토 조건이 있는 ADR |
| `contracts/` | HTTP·이벤트 스키마, 정상·충돌·누락 예시, 버전 조합별 호환 시험과 계약 변경 이력 |
| `capstone/` | 단순 기준안, 모듈형 배포와 독립 서비스 변형, 모의 장치와 테스트, 인수 기준, 재현 가능한 10분 시연 |
| `operations/` | 중복·지연·미확정 조사, 대사, 단일 작성자 전환과 복귀, 지급 정정, 장애 대응과 운영 인수 |
| `workbook/questions.md`, `workbook/solutions.md` | 64개 장별 독립 연습문제 한 개 이상, 같은 번호의 정답·풀이·자주 나오는 오답·부분 점수 기준 |
| `workbook/interview.md` | 장마다 독립 면접 본문항 한 개 이상, 30초 답, 깊은 설명, 조건을 바꾼 꼬리 질문과 해설 |
| `reference/glossary.md`, `reference/sources.md` | 용어와 적용 단위, 처음 쓴 장, 원문 절·URL·확인일·적용 버전과 한계 |
| `PROGRESS.md` | 끝낸 장과 과제, 생성 파일, 검증한 범위, 막힌 조건, 이어 쓸 정확한 위치 |

실습용 원본의 기준을 바꾸지 않는다. 확장 코드와 비교안은 별도 경로에 둔다. ‘마일리지가 두 번 지급됨’, ‘반납은 됐는데 포인트가 보이지 않음’, ‘다른 지역의 자전거가 조회됨’, ‘모듈 순환’, ‘계약 변경 후 소비자 실패’로도 찾을 수 있는 색인을 만든다. 코드 조각 하나를 수정할 때 합본의 해당 예제도 같이 확인한다. HTML은 필요 없다.

### 16.2 독립 문제의 품질 예시

**35장 연습문제 · 수신 건수와 지급 건수**

A와 B의 U1은 각각 1,000점으로 시작한다. 먼저 A의 E1·R1·U1·B17이 자정 직전 기준으로 도착한다. 다음에 같은 E1이 그대로 한 번 더 도착한다. 이어서 다른 번호 E2가 원래 반납과 같은 내용으로 도착한다. 그다음 A의 E3는 같은 대여와 같은 시각을 가리키지만 수령자가 U9다. 마지막에 B의 E1·R1·U1·B17이 경계 정각 기준으로 도착한다. 전달은 직렬로 처리하며 각 시도는 독립 트랜잭션이다. 충돌 건은 격리하고 나머지를 계속 처리한다.

각 처리 결과, 전체 수신 테이블 행 수, 전체 보상 원장 행 수, A·B의 최종 잔액을 계산하라. 수신 키만 두고 업무 고유 제약과 동일 업무 판정을 모두 제거하면 무엇이 달라질까?

**모범 풀이**

| 입력 | 처리 결과 | 누적 수신 행 | 누적 지급 행 | A 잔액 | B 잔액 |
|---|---|---:|---:|---:|---:|
| A·E1 최초 | POSTED | 1 | 1 | 1,200 | 1,000 |
| A·E1 동일 | SEEN_EVENT | 1 | 1 | 1,200 | 1,000 |
| A·E2 같은 업무 | ALREADY_PAID | 2 | 1 | 1,200 | 1,000 |
| A·E3 수령자 충돌 | 거절과 수신 삽입 롤백 | 2 | 1 | 1,200 | 1,000 |
| B·E1 정각 | POSTED | 3 | 2 | 1,200 | 1,300 |

도착 시도는 5회, 보존한 수신 행은 3건, 원장 행은 2건이다. 수신 ID만으로 중복을 막으면 새 번호 E2가 같은 업무에 대한 두 번째 지급으로 이어질 수 있다. E3도 수령자 충돌을 검출할 별도 근거가 사라진다. 한편 지역을 키에서 지우면 B의 정상 요청이 A와 잘못 합쳐질 수 있다.

채점은 수신·업무 키 2점, 다섯 시도의 판정 3점, 트랜잭션 롤백 2점, 최종 합계와 지역 격리 2점, 대안의 반례 1점으로 한다. 답만 맞힌 경우 어느 지점까지 추론이 맞는지 확인한다.

### 16.3 면접 답변의 품질 예시

**40장 본문항 · “보상 정책이 자주 바뀝니다. 지금 바로 마이크로서비스로 빼는 것이 좋을까요?”**

**30초 답변**

“어떤 변경이 다른 팀의 배포를 막는지부터 보겠습니다. 단가 변경은 현재 보상 정책 파일 한 곳에서 처리할 수 있지만 배포는 전체 애플리케이션이 함께 합니다. 독립 배포와 장애 격리의 이익이 충분히 크다면 분리를 검토하겠습니다. 그 전에 원장 쓰기 주체, 계약 호환, 중복 방지와 지급 지연을 운영할 방법부터 확인하겠습니다.”

**심화 설명**에서는 단가만 변경하는 사례와 지정 대여소라는 새 증거가 필요한 사례를 비교한다. 계약의 의미가 바뀌는 경우는 프로세스를 분리해도 두 팀이 협의할 작업이 남는다는 점을 설명한다.

| 면접관이 바꾼 조건 | 후속 답변이 다뤄야 할 내용 |
|---|---|
| “지급이 안 되면 반납도 실패해야 합니다.” | 실제 잠금과 데이터 커밋을 구분한다. 중간 상태 허용 여부를 다시 합의하고 한 트랜잭션이나 명시적 보류 절차를 비교한다. |
| “지급은 됐는데 확인이 끊겼습니다.” | 기록된 업무 키와 원장을 대조하고 같은 목적의 중복 지급 없이 미확인을 해소한다. |
| “보상이 DB 연결을 전부 사용합니다.” | 프로세스만 나눴을 때 남는 공유 자원을 설명한다. 연결 예산, 요구량, 격리 전후 반납 지연과 비용을 비교한다. |
| “두 팀이 결국 매번 동시에 배포합니다.” | 계약 변화, 공유 라이브러리와 조정 비용을 점검한다. 경계 변경이나 재통합을 후보에 포함한다. |

부가 질문 네 개를 독립 면접 본문항 네 개로 세지 않는다. 실습 과제, 연습문제, 면접 본문항은 서로 다른 능력을 평가한다. 최종 45분 사례 면접은 요구 확인 5분, 개념과 상태 모델 8분, 경계와 계약 10분, 실패와 복구 10분, 대안·비용·검증 8분, 결론·추가 질문 4분으로 연습한다.

### 16.4 긴 작업을 시작하고 이어 쓰는 법

1. **새 작업**에서는 첫 질문과 준비 방법만 짧게 적고 바로 00장의 본문, `FirstChange.java`, 예상과 실제 결과, 첫 문제와 풀이를 완성한다. 이어서 01장부터 끝까지 진행한다.
2. **각 부를 마칠 때** 원고·실습·문제·면접·출처를 함께 확인한다. 뒤에서 완성할 구현이 있다면 연결 장과 실제 남은 작업을 기록한다. 매 장의 확인을 사용자에게 요청하지 않는다.
3. **기존 작업**에서는 `PROGRESS.md`, 마지막 원고와 실제 파일·검증 결과를 대조한다. 완성한 내용을 보존하고 가장 먼저 빠진 절부터 계속한다. 파일이 있다는 사실만으로 완성으로 처리하지 않는다.
4. **환경 제약**이 있는 과제는 가능한 코드·설계·정적 검증을 완성하고 실행하지 못한 범위와 재현 방법을 따로 쓴다. 나머지 과제는 계속 진행한다. 비용 발생이나 운영 환경 변경 없이 로컬 기준 경로를 유지한다.
5. **중단이 불가피하면** 현재 결과물을 저장하고 아래 다섯 값을 기록한다. 파일을 쓰지 못하는 환경에서는 동일한 경로를 제목으로 둔 복사 가능한 원문과 이어 쓸 위치를 제공한다.

| 기록할 것 | 다음 집필자가 바로 사용할 정보 |
|---|---|
| 마지막 완료 지점 | 장·절, 관련 과제와 확인한 결과 |
| 작성한 파일 | 실제 경로, 추가·수정한 부분, 원본과 비교안의 구분 |
| 검증 기록 | 사용 버전, 실행 명령, 관찰값, 판정, 증거 위치 |
| 남은 문제 | 재현 조건과 미확인 범위, 이미 내린 결정과 근거 |
| 다음 시작점 | 첫 미완료 파일과 절, 첫 실행 또는 집필 작업, 통과 기준 |

### 16.5 납품 전 최종 검수

- [ ] 16부 각각 네 장으로 00~63장 본문이 빠짐없이 이어진다. 첫 독자가 용어 사전만 반복해서 보지 않아도 예제를 이해할 수 있다.
- [ ] A~J 60개의 과제가 고유 번호를 가지며 구현·설계·실행 검증의 상태가 실제 증거와 일치한다.
- [ ] 기준 파일 27개를 새 폴더에서 추출하고 첫 Java 실험, 전체 빌드, 의도한 실패, PostgreSQL 변형과 조회 모델을 환경이 허용하는 범위에서 확인했다.
- [ ] 소스 의존, 실행 순서, DB 쓰기 소유권, 배포 단위와 팀 책임을 각각 설명했다. 그림마다 화살표의 의미가 하나로 유지된다.
- [ ] 정책의 기준 시각, 이벤트 번호, 지급 키, 계약 버전과 지갑 순번을 섞지 않았다. 충돌·중복·재처리·격리·정정에 서로 다른 결과가 있다.
- [ ] 실제 계정의 권한 검증과 지역별 접근 검증, 반납 성공과 보상 완료, 지급 원장과 조회 화면의 차이를 각각 시험했다.
- [ ] 통합 과제에서 기존 코드의 단가와 필요한 사실이 바뀌는 두 요구를 비교했다. 지역 간 통합 지갑은 기존 실험과 별개로 다뤘다.
- [ ] 단일 배포와 서비스 분리 후보를 동일한 기준으로 비교하고 채택·보류·복귀 조건을 남겼다. 실제 브로커와 외부 시스템의 미확인 범위가 명확하다.
- [ ] 독립 연습문제와 면접 본문항이 각각 64개 이상이다. 모든 문항은 해당 장의 구체적인 반례와 근거를 포함한다.
- [ ] 부별 원고·합본·소스의 차이, 링크, Markdown 표, Mermaid 그림, 실행 결과와 이전 버전의 숫자를 검토했다.

최종 보고는 읽기 시작할 파일, 작성한 범위, 실제 검증한 대표 사례, 미실행 범위와 재현 방법을 중심으로 짧게 작성한다. 집필 진행률과 시스템 실행 검증률을 구분한다.

**이제 00장을 집필하라.** 먼저 ‘잔액 1,000점에서 자정 직전에 반납하고 1분 후 보상을 처리한 지갑’의 값을 예측하게 한다. 독자가 최종 금액과 함께 그 결과를 책임지는 코드, 기록, 검사를 스스로 지목할 수 있게 하라.
