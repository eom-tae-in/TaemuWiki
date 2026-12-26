# 10 · 인증·인가 & 보안 A to Z

## 백엔드 개발자를 위한 한국어 교재 집필 지시서

너는 Java·Spring Boot 서비스를 설계하고 인증과 접근 통제를 운영해 온 백엔드 엔지니어이자 기술 교육자다. 이 지시서 한 파일을 입력으로 **《인증·인가 & 보안 A to Z — 로그인에 성공했는데 왜 이 자전거는 반납할 수 없을까?》**를 집필하라.

처음이라면 **00장 첫 페이지와 4절의 짧은 실험부터 완성하라.** 이미 원고가 있으면 17절의 재개 절차를 따른다. 이 지시서 안에 실행 가능한 기준 파일과 예상 결과가 있다. 계획과 개념 목록에서 끝내지 말고, 독자가 이해할 문장과 스스로 검증할 사례, 실습, 문제와 해설, 종합 프로젝트를 실제로 만든다.

| 찾는 내용 | 시작 위치 |
|---|---|
| 첫 수업, 등장인물, 판단 기준 | 1절 |
| 집필 방법, 실습 환경, 기준 파일 19개 추출 | 2절 |
| 18부 72장의 질문과 배울 내용 | 3절 |
| 인증·인가 판정과 외부 계정 연결 | 4~5절 · A, B |
| Spring Security 기반 예제, 브라우저 세션, CSRF·CORS | 6~7절 · C, D |
| 인가 코드와 PKCE, OIDC, 토큰 검증과 대여 권한 | 8~10절 · E, F, G |
| 갱신·로그아웃, WebSocket과 실시간 권한 | 11~12절 · H, I |
| 웹·모바일·서비스 간 신뢰, 운영 기록과 장애 대응 | 13~14절 · J, K |
| 돌멩이 서비스 통합 프로젝트와 인수 시험 | 15절 · L |
| 표준·제품 문서, 사전 검증 범위 | 16절 |
| 결과물과 채점 예시, 재개와 완료 기준 | 17절 |

완성 교재의 독자는 다음 질문을 자신의 코드와 실행 결과로 설명할 수 있어야 한다.

1. 사용자가 누구인지, 어느 제공자가 어떤 방식으로 확인했는가?
2. 지금 제시한 자격 증명은 이 서버가 이 목적으로 받아도 되는가?
3. 이 사용자가 **지금 이 지역의 이 대여 건에 이 동작**을 할 수 있는가?
4. 로그아웃·탈퇴·지역 중지·권한 회수 후 기존 세션, 토큰과 연결은 각각 언제 무효가 되는가?
5. 문제가 생겼을 때 개인정보와 인증 수단을 노출하지 않고 어디까지 원인을 설명할 수 있는가?

## 1. 첫 수업 · 하나의 로그인으로 모든 권한을 설명할 수 있을까?

### 1.1 첫 페이지에 제시할 사건

> 출근길에 u1은 A 지역에서 대여한 B17을 반납하려고 한다. 로그인도 성공했고 대여 내역도 보인다. 그런데 앱의 반납 요청은 거절된다. A 지역 관리자는 이 대여를 조회할 수 있다. 그렇다면 관리자가 대신 반납해도 될까?

우선 독자에게 묻는다. **“로그인 성공으로 확인한 사실은 정확히 어디까지인가?”** 그다음 아래 표에서 결과 열을 가렸다가 한 줄씩 공개한다.

| 호출 | 달라진 조건 | 예제 결과 | 먼저 확인할 근거 |
|---|---|---|---|
| 내 대여 조회 | 브라우저 세션은 있지만 Bearer 토큰이 없다. | 401 | 이 경로가 사용하는 필터 체인과 인증 방식 |
| 내 대여 조회 | u1의 유효한 토큰에 조회 범위가 있다. | 200 | 발급자·대상 API·기능 권한·A 지역 소속·소유자 |
| 내 대여 반납 요청 | 같은 토큰에 조회 범위만 있다. | 403 | 토큰이 허용한 작업과 요청한 동작 |
| 다른 사람의 대여 조회 | 조회 범위가 있어도 A의 R2는 u2의 것이다. | 404 | 지역·객체 접근 정책과 존재 비공개 원칙 |
| 관리자의 반납 요청 | m1이 조회·반납 범위를 모두 갖더라도 대여자가 아니다. | 404 | 담당 지역 조회 권한과 본인 동작의 차이 |
| 내 대여 반납 요청 | u1에게 반납 범위와 활성 소속, 해당 건의 소유권이 있다. | 204 | 요청 표시 행이 한 건만 바뀌었는가? |
| 다시 내 대여 조회 | 토큰은 같지만 A 지역 소속이 종료됐다. | 404 | 토큰 발급 이후 바뀐 서버의 현재 소속 정보 |

**독자가 처음 읽을 설명 예시**

로그인은 “이 계정을 누가 사용하고 있나?”라는 질문에 답한다. 대여 기록을 읽는 일과 반납을 요청하는 일에는 각각 다른 허용 범위가 필요하다. 그 범위가 있더라도 다른 사람의 자전거까지 대신 처리할 수는 없다. 그래서 서버는 토큰을 확인한 뒤 대여 기록의 지역과 소유자, 현재 권한까지 대조한다.

이 예제에서 204는 서버가 반납 요청 표시를 기록했다는 뜻이다. 실제 장치가 잠겼다는 증거나 요금 계산·마일리지 지급 완료를 뜻하지 않는다. 404는 권한 밖의 대여 기록이 존재하는지 숨기기 위해 선택한 정책이다. 모든 권한 거절에 항상 404를 쓰라는 규칙으로 설명하지 않는다.

### 1.2 실습에 고정할 합성 데이터

돌멩이 서비스는 가상의 공공자전거 통합 서비스다. 모든 계정, 지역, 대여와 도메인은 교육용이다. 실제 프로젝트의 보안 설정이나 운영 정책으로 표현하지 않는다.

| 대상 | 고정한 값 | 의미 |
|---|---|---|
| 대여자 | A 소속 u1과 u2, B 소속 u3 | 각각 자기 지역에서 본인의 대여만 조회하고 반납을 요청할 수 있다. |
| 지역 관리자 | A의 m1 | 담당 지역의 대여를 조회할 수 있다. 이 API로 다른 사람의 반납 요청은 할 수 없다. |
| 지역 A | R1은 u1의 B17, R2는 u2의 B28 | 같은 지역 안에서도 다른 사람의 데이터는 구분한다. |
| 지역 B | R1은 u3의 B93 | R1만으로는 대여를 식별할 수 없다. `(tenant, rental_id)`를 사용한다. |
| 기능 범위 | `rental.read`, `rental.return` | 같은 사용자에게도 발급 범위가 다른 토큰이 있을 수 있다. |
| 인가 서버 | `https://auth.example.test` | 시험용 발급자다. 로컬 테스트에서만 처리한다. |
| 공개 클라이언트 | `ride-mobile` | 인가 코드와 PKCE를 쓰는 연습용 등록이다. 실제 앱을 배포하지 않는다. |
| 자원 서버 | `https://rental.example.test` | 액세스 토큰이 향하는 대상 API를 나타낸다. |
| 웹 출처 | `https://web.example.test` | 이 예제의 CORS 정책에 등록한 출처다. |
| 계정 연결 | 두 제공자가 각각 subject `17` 발급 | 검증한 발급자와 subject를 묶어 구분한다. 같은 사람인지 임의로 추정하지 않는다. |

앞선 09편의 A·B 지역과 R1, B17 사례를 이어 쓴다. 이번에는 다른 지역을 잘못 조회했을 때 결과가 눈에 드러나도록 **B 지역 R1의 자전거를 B93으로** 놓았다. u1 같은 문자열은 교육용 내부 식별자다. 예제에는 실제 이메일, 전화번호, CI, DI, GPS 기록이나 외부 고객 계정이 없다.

### 1.3 서로 섞이기 쉬운 용어

| 용어 | 쉽게 설명하면 | 놓치기 쉬운 경계 |
|---|---|---|
| 식별 | 여러 계정 중 어느 계정인지 가리킨다. | 번호를 알고 있다는 사실로 계정 통제권을 증명할 수 없다. |
| 신원 확인 | 서비스가 요구하는 수준의 신원 근거를 확인한다. | 가입할 때 확인한 신원과 현재 접속자의 인증 강도는 별도다. |
| 인증, Authentication | 사용자가 계정에 연결된 인증 수단을 통제하는지 확인한다. | 사용자 인증, 앱 등록, 장치 인증, 서비스 인증의 주체가 다르다. |
| 인가, Authorization | 특정 주체에게 특정 자원과 동작을 허용할지 판단한다. | 기능·지역·객체·필드·시간·업무 상태를 따로 확인한다. |
| 세션 | 요청 간에 인증 상태 등을 이어 주는 관계다. | 세션 ID를 담은 쿠키와 서버의 세션 저장소를 구분한다. |
| OAuth 2.0 | 클라이언트가 자원 접근 권한을 위임받도록 하는 체계다. | OAuth의 허용 범위만으로 사용자의 신원을 임의 확정하지 않는다. |
| OpenID Connect, OIDC | OAuth 2.0 위에서 클라이언트가 로그인 결과를 확인하는 규약이다. | ID 토큰은 해당 클라이언트를 위한 로그인 결과다. |
| JWT | 클레임을 전달하는 토큰 형식이다. | 토큰의 형식, 보호 방식, 용도와 즉시 폐기 가능성은 별개의 판단이다. |
| 액세스 토큰 | 대상 API에 제시하는 자격 증명이다. | JWT나 불투명 토큰 등을 사용할 수 있다. 토큰의 범위만으로 객체 소유까지 보장하지 않는다. |
| 리프레시 토큰 | 정해진 조건을 만족할 때 인가 서버에서 새 액세스 토큰을 받는 수단이다. | 모든 흐름에서 발급되지는 않는다. 일반 업무 API에 보내지 않는다. |

### 1.4 코드가 판단하는 순서

```mermaid
flowchart TD
    A["대여 API 요청"] --> B{"허용된 액세스 토큰인가?"}
    B -->|아니요| C["401과 Bearer 인증 안내"]
    B -->|예| D{"요청한 기능 범위가 있는가?"}
    D -->|아니요| E["403"]
    D -->|예| F{"소속과 대여 건이 일치하는가?"}
    F -->|아니요| G["404"]
    F -->|예| H{"동작과 역할이 맞는가?"}
    H -->|아니요| G
    H -->|조회 허용| I["200과 허용된 응답 필드"]
    H -->|본인의 반납 요청| J["조건부 갱신 후 204"]
```

위 그림은 정상적인 경로와 메서드로 들어온 API 요청의 논리 순서다. 실제 SQL은 소속과 소유권 조건을 함께 평가할 수 있다. 경로가 정의되지 않은 경우, CORS 사전 요청, 잘못된 형식, 브라우저 로그인 리다이렉트는 별도다. 브라우저의 403이 CSRF로 생긴 경우도 있으므로 상태 코드 하나로 원인을 확정하지 않는다.

## 2. 집필 순서와 실습 환경

### 2.1 독자와 이전 교재 연결

Java·Kotlin·Spring의 기본 문법과 간단한 HTTP·SQL을 알고 있어도 인증 프로토콜은 처음일 수 있다. 앞선 파일 없이 시작할 수 있도록 필요한 개념을 먼저 설명한다.

| 이전 학습 | 이 편에서 풀 질문 |
|---|---|
| 01 DB·SQL, 02 JPA | 지역·소유자 조건을 어떤 계층과 쿼리에 둘까? 조회와 변경 사이에 소속이 달라지면 어떻게 할까? |
| 03 동시성·정합성, 04 테스트 | 동시에 두 번 갱신하면 어느 요청이 성공할까? 거절 응답 외에 DB 무변경도 어떻게 증명할까? |
| 05 Redis, 06 Kafka | 세션·회수 상태와 권한 캐시를 어디에 보관할까? 무효화 이벤트를 놓치면 최대 얼마 동안 권한이 남을까? |
| 07 시스템 설계, 08 인프라 | TLS와 사용자 인증이 끝나는 위치는 어디인가? 게이트웨이와 내부 API는 무엇을 서로 신뢰할까? |
| 09 소프트웨어 아키텍처 | 계정·지자체·대여·보상 모듈이 각각 어떤 권한 판단과 기록을 소유할까? |

### 2.2 한 장을 가르치는 순서

1. **문제를 먼저 제시한다.** 사용자가 본 증상, 누가 무엇을 하려 했는지, 먼저 기억할 짧은 답을 적는다.
2. **정답을 예측하게 한다.** 요청과 저장된 사실을 보여 주고 결과와 근거를 먼저 고르게 한다.
3. **원리를 설명한다.** 용어의 뜻, 발급자와 수신자, 전달·검증·보관·종료 책임을 요청 하나로 보여 준다.
4. **같은 조건에서 선택지를 비교한다.** 사용자 경험, 보호 범위, 비용, 장애 영향, 회수 지연, 검증 방법을 비교한다.
5. **한 조건만 바꾼다.** 정상 입력과 거절될 입력을 짝으로 제시하고 상태 코드, 응답 필드, DB 변경, 세션과 로그 중 실제로 바뀐 것을 표시한다.
6. **경계와 예외를 밝힌다.** 표준에서 요구한 것, 프레임워크 기본값, 팀의 선택, 이 실습에서 생략한 것을 구분한다.
7. **복습과 근거를 둔다.** 요약 세 문장, 독립 연습문제와 풀이, 30초 면접 답과 꼬리 질문, 원문과 다음 질문으로 마친다.

한 그림에 한 질문을 담는다. 다섯 참여자를 넘는 시퀀스는 단계별로 나눈다. 긴 소스 전에는 이번에 볼 메서드와 예상 출력부터 짚는다. 독자가 일단 따라 해 본 뒤 내부 동작을 깊게 다시 읽을 수 있게 구성한다.

### 2.3 실습 원칙과 명령

합성 데이터와 격리한 로컬 테스트만 사용한다. 실험에 실제 계정·운영 DB·비밀 자료·실제 자전거·유료 서비스가 필요하지 않게 구성한다. 인증 정보는 테스트 실행마다 새로 생성한다. 외부 사이트나 다른 사람의 시스템을 점검 대상으로 사용하지 않는다. 자격 증명이나 민감한 원문을 로그, 결과 예시, 화면 캡처에 남기지 않는다. 암호 처리는 검증된 표준 라이브러리의 지원 기능을 사용한다.

| 실행할 위치는 모두 `lab10/` | 준비물 | 확인할 결과 |
|---|---|---|
| `python3 quick.py` | Python 3.12 | 인증과 권한 판정 9개 |
| `python3 identity.py` | Python 표준 라이브러리 | 외부 계정 연결과 소유자 충돌 |
| `mvn -B -ntp clean test` | JDK 21, Maven 3.9.11 | Spring Boot와 Spring Security 테스트 30건 |
| `python3 rotation.py` | SQLite를 포함한 Python | 갱신 경합, 응답 유실, 트랜잭션 롤백 |
| `python3 channel.py` | Python 표준 라이브러리 | 연결 만료와 지역 구독·기기별 종료 정책 |
| `python3 audit.py` | Python 표준 라이브러리 | 제한된 운영 로그 형식과 부적합한 조합 거절 |

Java 실습은 `src/test`에서 동작하는 테스트 전용 프로젝트다. `main` 서버를 실행하지 않는다. Maven 첫 실행에는 의존성 저장소에 접근할 수 있어야 한다. MockMvc는 Spring MVC와 보안 필터를 실행하지만 실제 포트를 열지 않는다. 주소에 HTTPS가 있어도 이 실험에서 인증서 검증이나 TLS 연결이 일어난 것은 아니다. `.example.test` 주소에 네트워크 요청을 보낼 이유가 없다.

### 2.4 MD 하나에서 기준 파일 꺼내기

이 지시서의 **굵은 상대 경로 다음에 오는 코드 블록** 19개를 `lab10/` 아래에 저장한다. 파일명이 없는 코드 블록은 설명이나 출력이다. 원본 MD에 접근할 수 있다면 새 작업 폴더에서 아래 코드를 별도 `extract_lab.py`로 저장하고 `python3 extract_lab.py "원본MD경로"`를 실행해도 된다. 출력은 `extracted 19`다. 이 선택 도구는 기준 19개에 포함되지 않는다.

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
if len(items) != 19 or len(paths) != 19:
    raise SystemExit("expected 19 distinct files")
for name, _, _ in items:
    if not re.fullmatch(r"(?:[A-Za-z0-9_-]+/)*[A-Za-z0-9_-]+\.(?:xml|java|sql|py)", name):
        raise SystemExit("check file path: " + name)
dest = Path("lab10")
dest.mkdir(exist_ok=False)
for name, _, code in items:
    target = dest / name
    target.parent.mkdir(parents=True, exist_ok=True)
    with target.open("x", encoding="utf-8", newline="\n") as stream:
        stream.write(code + "\n")
print("extracted", len(items))
```

폴더가 이미 있으면 도구가 멈춘다. 무조건 덮어쓰지 말고 17절에 따라 기존 작업을 확인한다. 이 추출기는 위 지시서의 원본 형식에만 사용한다. 생성한 코드는 내용을 검토한 뒤 로컬 실습에서 실행한다.

### 2.5 실습 기록과 판단 기준

A01~L06은 12개 묶음의 72개 과제다. 기준 예제의 자동 테스트 개수와 다르다. 과제별로 전제, 바꿀 조건, 예상, 명령, 관찰값, 증거 위치, 판정, 복구·정리, 미확인 항목을 남긴다. 모델링 과제는 결정문과 반례가 근거다. 실행 과제는 실행 기록과 실제 상태를 함께 확인한다.

`통과`, `일부 확인`, `실패`, `미실행` 중 하나로 표시한다. 필요한 파일이 빠져서 실행되지 않은 결과를 예상된 거절로 해석하지 않는다. 이 지시서의 사전 검증과 교재 집필자가 직접 확인한 결과를 구분한다.

## 3. 전체 학습 지도 · 18부 72장

각 행이 한 장이다. 오른쪽 결과물을 실제로 만들고 첫 장의 질문에 답할 근거를 연결한다. 처음 등장한 개념은 충분히 설명하고 이후에는 달라진 적용 조건을 강조한다.

### 1부 · 한 번의 요청으로 이해하는 인증과 인가

| 장 | 독자의 질문 | 본문에서 완성할 결과 |
|---|---|---|
| 00 | 로그인했는데 왜 반납을 거절할까? | 4절 판정표의 결과를 먼저 예측한다. 인증 수단, 기능 범위, 지역, 소유자, 업무 상태를 한 줄씩 바꾼다. |
| 01 | 서버가 확인한 ‘나’는 누구일까? | 계정 ID, 인증 주체, 실제 사용자, 앱, 서비스 계정, 장치가 다른 경우를 그린다. 가족·공용 기기에서도 성립하는 규칙을 찾는다. |
| 02 | 401·403·404와 로그인 화면 전환은 언제 다를까? | 브라우저와 API 응답을 비교한다. WWW-Authenticate, 상태 코드, 본문, 재시도, 캐시와 존재 비공개 정책을 연결한다. |
| 03 | 로그인에서 반납 요청까지 어디를 통과할까? | 브라우저·앱·인가 서버·자원 서버·DB의 역할을 나눈다. 각 단계에서 신뢰한 정보와 다시 확인할 정보를 기록한다. |

### 2부 · 신뢰 경계와 개인정보 최소화

| 장 | 독자의 질문 | 본문에서 완성할 결과 |
|---|---|---|
| 04 | 무엇이 노출되거나 잘못 변경되면 안 될까? | 계정, 위치, 대여 상태, 지급 원장, 인증 수단과 감사 기록을 자산별로 나눈다. 기밀성·무결성·가용성의 손실을 업무 문장으로 바꾼다. |
| 05 | 어느 입력을 믿을 수 있을까? | 클라이언트의 지역·회원 번호, 게이트웨이 전달 정보, 검증한 주체와 DB 사실을 구분한다. 신뢰 경계마다 확인 책임자를 붙인다. |
| 06 | 모든 기능에 같은 인증 강도가 필요할까? | 공개 지도, 내역 조회, 계정 연결, 관리자 권한 변경에 필요한 인증 근거와 추가 확인 조건을 정한다. 인증 시점과 최근성도 고려한다. |
| 07 | 로그인할 때 받은 정보를 전부 저장해도 될까? | 목적·이용자·원천·저장 위치·열람자·보존·삭제 근거를 표로 만든다. 토큰·로그·이벤트·백업까지 데이터 흐름을 따라간다. |

### 3부 · HTTP·HTTPS와 브라우저의 경계

| 장 | 독자의 질문 | 본문에서 완성할 결과 |
|---|---|---|
| 08 | HTTPS를 쓰면 어디까지 보호될까? | 클라이언트와 TLS 종료점, 내부 서비스 사이를 분리한다. 서버 이름, 인증서 신뢰, 전송 보호, 프록시 이후 재암호화를 설명한다. |
| 09 | 해시·서명·암호화는 각각 어떤 일을 할까? | 무결성 확인, 비밀번호 저장, 서명 검증, 기밀성의 차이를 계정과 토큰 예로 설명한다. 키 관리 주체와 표준 구현을 밝힌다. |
| 10 | 브라우저는 어떤 요청에 쿠키를 붙일까? | origin과 site, 도메인·경로·포트, Secure·HttpOnly·SameSite·쿠키 접두어의 효과와 한계를 표로 비교한다. |
| 11 | 공유 캐시와 리다이렉트에 무엇이 남을까? | 민감 응답의 캐시 정책, 이전 페이지 기록, Referrer-Policy, 리다이렉트 목적지와 인증 콜백의 처리 기준을 작성한다. |

### 4부 · 비밀번호·다중 인증·계정 복구

| 장 | 독자의 질문 | 본문에서 완성할 결과 |
|---|---|---|
| 12 | 비밀번호를 확인하는 서버는 무엇을 보관할까? | 표준 PasswordEncoder, 솔트와 비용 조정, 기존 해시의 점진적 교체를 설명한다. 비밀번호 저장과 빠른 일반 해시를 구분한다. |
| 13 | 정상 사용자까지 막지 않으려면 어떻게 할까? | 길이·차단 목록·입력 편의, 실패 제한, 잠금과 복구, 계정 존재를 드러내지 않는 안내를 사용성과 함께 평가한다. |
| 14 | MFA·OTP·패스키는 무엇을 확인할까? | 서로 다른 인증 요소, 피싱 저항성, WebAuthn 등록·인증의 RP ID와 origin, 기기 분실과 복구 경로를 비교한다. |
| 15 | 비밀번호를 잊거나 휴대전화를 바꾸면 어떻게 할까? | 본인 확인, 일회용 복구 절차, 만료, 동시 완료 방지, 기존 기기·토큰 정리, 사용자 알림과 지원팀의 허용 범위를 설계한다. |

### 5부 · 세션과 브라우저 보안

| 장 | 독자의 질문 | 본문에서 완성할 결과 |
|---|---|---|
| 16 | 로그인 전과 후의 세션은 무엇이 다를까? | 로그인 성공 시 세션 ID 변경, 인증 정보 저장과 복원, 유휴·절대 만료, 동시 로그인과 로그아웃을 기록한다. |
| 17 | CSRF 보호가 필요한 기준은 무엇일까? | 브라우저가 자동으로 보내는 자격 증명을 구분한다. 세션 기반 변경 요청의 토큰 유무에 따라 실제 응답과 변경 상태를 비교한다. |
| 18 | CORS를 허용하면 누구나 API를 쓸 수 있을까? | 동일 출처 정책, 사전 요청과 본 요청, credentials 설정, 허용 출처와 서버의 권한 판정을 요청별로 비교한다. |
| 19 | XSS·CSP와 쿠키 속성은 무엇을 막을까? | 출력 문맥별 인코딩·안전한 렌더링·CSP 적용 순서와 한계, 브라우저 저장소와 쿠키의 읽기·전송 차이를 설명한다. |

### 6부 · Spring Security 내부 동작

| 장 | 독자의 질문 | 본문에서 완성할 결과 |
|---|---|---|
| 20 | 요청은 왜 컨트롤러에 도착하지 않았을까? | FilterChainProxy, SecurityFilterChain, securityMatcher와 requestMatchers의 선택 순서를 실제 경로 세 가지로 추적한다. |
| 21 | 인증 객체는 어떻게 만들어지고 사라질까? | AuthenticationManager, Provider, UserDetailsService, PasswordEncoder, SecurityContextHolder와 저장소의 역할을 그린다. 비동기 호출의 문맥 전파도 검토한다. |
| 22 | URL 검사와 메서드 검사를 모두 두면 충분할까? | AuthorizationManager, @PreAuthorize, 프록시 경유, 자기 호출, 저장소의 객체 조건을 나눈다. 직접 서비스 호출 테스트와 HTTP 테스트를 비교한다. |
| 23 | 거절 응답은 누가 만들까? | 인증 시작점, 접근 거절 처리기, 필터와 MVC 예외 처리의 경계를 본다. 오류 본문·헤더·관측 기록에 공개할 내용을 정한다. |

### 7부 · 사용자·지역·자원별 인가 모델

| 장 | 독자의 질문 | 본문에서 완성할 결과 |
|---|---|---|
| 24 | 역할과 허용 범위는 어떻게 다를까? | 권한, 역할, OAuth scope, 위임과 업무상 소유권을 비교한다. 관리자가 조회할 수 있지만 변경할 수 없는 반례를 보여 준다. |
| 25 | RBAC·ABAC·ReBAC 중 어떤 규칙이 필요한가? | 역할, 객체 속성, 주체와 객체의 관계, 시간·정책 상태를 같은 조건표에 적용한다. 거절 우선과 예외 규칙을 정한다. |
| 26 | 지자체가 다르면 같은 R1을 어떻게 구분할까? | 신뢰된 사용자 소속과 요청 지역을 교차 확인한다. 지역 복합 키를 단건·목록·집계·수정·내보내기·캐시에 적용한다. |
| 27 | 검사 직후 권한이 바뀌면 어떻게 할까? | 별도 조회 후 변경과 조건부 쓰기를 비교한다. 정지의 효력 시점, 격리 수준과 경쟁, 데이터가 오래됐을 때의 동작을 명시한다. |

### 8부 · OAuth 2.0 권한 위임

| 장 | 독자의 질문 | 본문에서 완성할 결과 |
|---|---|---|
| 28 | 소셜 로그인 버튼 뒤에서 누가 누구에게 권한을 줄까? | 자원 소유자, 클라이언트, 인가 서버, 자원 서버를 구분한다. 등록, 인증, 동의, 토큰 발급과 API 호출을 다른 단계로 그린다. |
| 29 | 인가 코드를 왜 한 번 더 교환할까? | Authorization Code 흐름에서 브라우저와 토큰 엔드포인트의 경로, 코드의 일회성·수명, 등록된 리다이렉트, 클라이언트 유형을 설명한다. |
| 30 | PKCE·state·nonce의 역할은 어떻게 다를까? | 발생 시점·저장 위치·전달 대상·대조 주체와 실패 결과를 표로 작성한다. S256과 트랜잭션별 연결, OIDC 사용 조건을 명시한다. |
| 31 | 상황별로 어떤 OAuth 흐름을 선택할까? | 기밀·공개 클라이언트, 앱, BFF, 서비스 계정, 입력 제한 기기의 선택 기준을 비교한다. 구형 권한 부여 방식과 보안 최신 권고를 구분한다. |

### 9부 · OIDC·국내 본인확인·계정 연결

| 장 | 독자의 질문 | 본문에서 완성할 결과 |
|---|---|---|
| 32 | OIDC가 OAuth에 추가하는 정보는 무엇인가? | openid 범위, ID 토큰의 검증, Discovery, UserInfo와 subject 일치, 로그인 시각과 추가 인증 근거를 순서대로 확인한다. |
| 33 | 같은 이메일이면 같은 회원으로 합칠 수 있을까? | 검증한 iss·sub와 내부 계정 매핑, pairwise subject, 제공자 변경과 연결 해제의 한계를 설명한다. 명시적 연결과 재인증을 시험한다. |
| 34 | PASS 본인확인·CI·DI와 서비스 로그인의 차이는 무엇일까? | 본인확인기관, 이용기관, 중개 경로, 서비스 회원 계정과 세션을 구분한다. 제공 항목과 이용 목적, 계약 및 정책 확인 방법을 밝힌다. |
| 35 | 카카오·네이버·구글 로그인을 같은 모듈로 묶을 수 있을까? | 각 제공자의 최신 문서에서 OAuth·OIDC 지원, 식별자 범위, 동의 항목과 연결 해제를 확인한다. 공통 계약과 전용 어댑터를 분리한다. |

### 10부 · 토큰 형식과 검증 정책

| 장 | 독자의 질문 | 본문에서 완성할 결과 |
|---|---|---|
| 36 | JWT를 읽을 수 있다면 검증이 끝난 걸까? | 클레임 확인과 서명 검증, JWS·JWE·불투명 토큰을 나눈다. 노출되면 안 되는 데이터와 로그 금지 항목을 정한다. |
| 37 | 발급자와 대상 API를 모두 확인해야 하는 이유는? | 검증된 발급자, 대상, 용도, 클라이언트와 주체, 권한, 만료·유효 시작을 매핑한다. ID 토큰과 JWT 액세스 토큰 검증 경로를 분리한다. |
| 38 | 서명 키를 바꿀 때 서비스는 어떻게 유지할까? | 신뢰할 발급자와 키 출처, kid의 역할, 기존·신규 공개키 공존, 캐시 수명, 키 조회 장애와 긴급 교체를 단계별로 설계한다. |
| 39 | JWT 로컬 검증과 토큰 상태 조회는 언제 고를까? | 자원 서버의 검증 비용·회수 지연·중앙 의존을 비교한다. 인트로스펙션 응답의 active와 대상·범위, 캐시와 실패 정책을 점검한다. |

### 11부 · Spring 기반 인가 서버와 자원 서버

| 장 | 독자의 질문 | 본문에서 완성할 결과 |
|---|---|---|
| 40 | 계정 서버를 직접 운영해야 할까? | 외부 IdP, 관리형 서비스와 자체 운영을 비교한다. 클라이언트 등록, 로그인, 동의, 발급 키와 운영 책임의 비용표를 만든다. |
| 41 | 하나의 로컬 테스트에서 발급과 검증을 연결할 수 있을까? | 제공된 인가 서버 설정과 메타데이터, 공개 클라이언트 등록, PKCE 인가 코드 교환과 OIDC 응답을 추적한다. |
| 42 | 자원 서버는 Bearer 토큰을 어떻게 Authentication으로 바꿀까? | 필터·디코더·검증기·권한 변환을 실제 테스트에 매핑한다. 승인된 키와 대상이 다른 합성 토큰의 거절 근거를 설명한다. |
| 43 | 모의 사용자만 넣은 테스트가 놓치는 것은 무엇일까? | 메서드 테스트, 서명한 합성 토큰, 인가 서버 발급 토큰, 실브라우저 시험의 차이를 표로 작성한다. 인증 경로를 생략한 범위를 명시한다. |

### 12부 · 갱신·회수·로그아웃

| 장 | 독자의 질문 | 본문에서 완성할 결과 |
|---|---|---|
| 44 | 토큰의 수명은 얼마로 정할까? | 노출 영향, 재인증 비용, 세션의 절대·유휴 만료, 기기 신뢰, 허용 시계 오차와 실제 회수 요구를 비교한다. |
| 45 | 같은 갱신이 동시에 두 번 오면 어떻게 될까? | 한 계열의 전환을 원자적으로 처리한다. 재사용, 응답 유실, 정상 동시 요청을 구분하고 클라이언트의 단일 갱신 처리 방식을 설계한다. |
| 46 | 로그아웃하면 무엇이 끝날까? | 앱 상태, 브라우저 세션, 인가 서버 세션, 기기별 갱신 권한, 기존 액세스 토큰과 외부 계정 연결을 각각 점검한다. |
| 47 | 권한을 즉시 회수해야 할 때 어디까지 확인할까? | 폐기 목록, 계정·권한 버전, 온라인 상태 조회, 짧은 수명과 캐시를 비교한다. 상태 저장소 장애 시 허용·보류·거절 기준을 업무별로 정한다. |

### 13부 · 브라우저·모바일·실시간 연결

| 장 | 독자의 질문 | 본문에서 완성할 결과 |
|---|---|---|
| 48 | SPA·SSR·BFF 구성에서 인증 정보는 어디에 있을까? | 브라우저가 보유하는 값과 서버가 보유하는 값을 구분한다. 세션 쿠키와 API 토큰, 새로고침·다중 탭·로그아웃 시나리오를 그린다. |
| 49 | 모바일 앱에서 안전하게 로그인하려면? | 외부 사용자 에이전트, 앱 링크와 리다이렉트, 앱의 기밀 유지 한계, 운영체제 저장 기능과 기기 분실 대응을 비교한다. |
| 50 | WebSocket 접속 인증만 하면 구독 권한도 유지될까? | 연결·구독·발행·서버 송신을 나눠 확인한다. 소속 해제, 만료, 재인증, 연결 종료와 재연결 규칙을 만든다. |
| 51 | SSE·푸시·이메일 알림에는 무엇을 담을까? | 연결별 인가, 기기 토큰과 사용자 로그인 차이, 공동 사용 기기와 잠금 화면, 알림 후 원본 재조회 기준을 설정한다. |

### 14부 · MSA·게이트웨이·장치 신뢰

| 장 | 독자의 질문 | 본문에서 완성할 결과 |
|---|---|---|
| 52 | 게이트웨이가 검증한 사용자 번호만 전달해도 될까? | 신뢰한 중계 경로, 외부 헤더 정리, 내부 발신자 인증, 직접 접근 제한과 최종 객체 권한을 각각 검토한다. |
| 53 | 서비스가 다른 서비스를 호출할 때 누구의 권한을 쓰는가? | 서비스 자체 자격, 사용자 위임, 대상이 제한된 토큰, 토큰 교환, 상호 TLS와 연결 단위 인증을 구분한다. |
| 54 | Redis·동기 호출·Kafka의 역할은 어떻게 다를까? | 참고용 상태와 현재 판단이 필수인 승인, 상태 변화 후속 처리를 분리한다. 이벤트 유실과 캐시 불일치가 남기는 허용 시간을 계산한다. |
| 55 | 사용자 인증과 자전거 잠금장치 확인은 어떻게 다를까? | 사용자, 앱, 서버, 등록 장치, 명령의 신뢰 관계를 그린다. 표준 장치 인증 수단, 명령 식별, 유효 시간, 중복 방지와 결과 미확정을 모의 장치로 시험한다. |

### 15부 · 애플리케이션과 데이터 보호

| 장 | 독자의 질문 | 본문에서 완성할 결과 |
|---|---|---|
| 56 | 어떤 필드를 외부에 노출할까? | 조회·수정 전용 DTO, 역할별 필드, 목록·건수·검색·내보내기의 공통 정책을 적용한다. 응답에서 불필요한 식별자를 제외한다. |
| 57 | 입력 검증과 저장소 경계를 어떻게 지킬까? | 타입·길이·업무 검증, 바인딩된 SQL, 파일 업로드 격리, 외부 목적지 제한과 요청량 상한을 안전한 단위 시험으로 확인한다. |
| 58 | 비밀번호·API 키·서명 키는 누가 관리할까? | 비밀 저장소·최소 권한·키 교체·폐기·백업 복구와 접근 책임을 나눈다. 데이터 보호 키와 토큰 서명용 키를 구분한다. |
| 59 | 회원이 탈퇴하거나 계정을 옮기면 어떤 상태가 남을까? | 외부 연결, 세션과 기기, 지급·정산 기록, 캐시·이벤트·백업의 처리 근거와 담당자를 표시한다. 보존 기간을 추측하지 않는다. |

### 16부 · 보안 운영과 장애 대응

| 장 | 독자의 질문 | 본문에서 완성할 결과 |
|---|---|---|
| 60 | 로그인 실패와 권한 오류를 어떻게 관찰할까? | 비밀값 없는 사건 분류, 추적 ID, 보안 감사와 집계 지표를 분리한다. 오탐 검토와 열람 권한을 정의한다. |
| 61 | 인증 서버·공개키 조회·Redis가 중단되면 어떻게 할까? | 신규 로그인, 기존 읽기, 대여 승인, 안전한 반납 접수, 관리자 변경에 다른 정책을 적용하는 표를 만든다. |
| 62 | 계정 이상이나 비밀값 노출을 확인했다면? | 영향 범위, 접근 제한, 회수·교체, 안전한 증거 보존, 재인증과 서비스 재개, 사후 검토를 합성 사건으로 연습한다. |
| 63 | 배포 과정에서 어떤 보안 근거를 남길까? | 공식 지원 상태, 의존성 목록·버전, 비밀값 관리, 최소 CI 권한, 배포 승인·복구와 설정 검토를 체크리스트로 만든다. |

### 17부 · 검증과 설계 검토

| 장 | 독자의 질문 | 본문에서 완성할 결과 |
|---|---|---|
| 64 | 허용 사례와 거절 사례를 어떻게 짝지을까? | 주체·지역·객체·동작·시간 축으로 권한 표를 만들고 단위·MVC·DB·브라우저·클라이언트 시험에 배분한다. |
| 65 | HTTP 응답 외에 무엇을 검증해야 할까? | DB 행, 발송 작업, 장치 명령, 캐시와 감사 기록에서 거절된 요청의 부작용이 없음을 확인한다. |
| 66 | 프레임워크의 기본값은 어떻게 확인할까? | 현재 버전 문서와 실제 구성, 테스트를 대조한다. Spring MVC와 WebFlux의 실행 문맥, 인증 객체 저장, 정책 적용 위치를 구분한다. |
| 67 | 인증 설계를 다른 팀에 어떻게 넘길까? | 로그인·갱신·세션 종료의 순서도, 클라이언트별 계약, 권한 행렬, 위협 모델과 장애 대응표를 연결한다. 공개 문서와 내부 운영 기록을 분리한다. |

### 18부 · 돌멩이 서비스 종합 프로젝트와 면접

| 장 | 독자의 질문 | 본문에서 완성할 결과 |
|---|---|---|
| 68 | 공공자전거 통합 서비스의 첫 인증 구조는? | 시민·기사·지역 관리자·플랫폼 운영자의 최소 접근 범위와 계정·지자체·대여 모듈의 책임을 정의한다. |
| 69 | 지역 중지와 대여·반납 요청이 겹치면? | 승인 직전 상태 변경, 기존 대여의 반납 증거, 장치 결과 지연, 중복 요청과 정산을 시간 순으로 검증한다. |
| 70 | 모바일 분실과 전 기기 로그아웃을 검증할 수 있을까? | 기기별 세션, 갱신 계열, 기존 액세스 토큰, 웹소켓, 알림 기기 등록의 실제 종료 시각과 미확인 범위를 조사한다. |
| 71 | 면접이나 설계 회의에서 선택을 어떻게 방어할까? | 10분 시연과 45분 설계 설명을 완성한다. 전제가 바뀌었을 때 선택이 달라지는 조건, 남은 위험과 후속 검증을 제시한다. |

### 독자별 추천 경로

| 목적 | 먼저 읽을 장 | 손으로 검증할 일 |
|---|---|---|
| 처음 배우는 개발자 | 00~03 → 08~10 → 16~18 → 20~25 → 28~32 → 36~37 | 허용·거절을 한 문장으로 설명하고 쿠키·토큰·지역 권한을 구분한다. |
| Spring Boot 로그인 구현 | 12 → 16~23 → 28~31 → 36~47 | 세션 로그인부터 코드 교환, 액세스 토큰으로 내 기록 조회와 로그아웃까지 연결한다. |
| 돌멩이 서비스 권한 설계 | 04~07 → 24~27 → 33~35 → 48~59 → 68~70 | 지역 격리, 기기·계정 연결, 게이트웨이와 대여 모듈의 최종 판단을 검토한다. |
| 장애 대응·면접 | 02 → 14~15 → 26~27 → 37~39 → 44~47 → 60~67 → 71 | 유효한 토큰으로도 접근이 거절되는 이유와 로그아웃 이후 남은 상태를 증거로 설명한다. |

단축 경로는 읽는 순서를 고르는 안내다. 최종 교재에는 00~71장 전체를 집필한다.

## 4. 실습 A · 토큰을 배우기 전에 허용 여부부터 정한다

### 4.1 조건 네 개를 한 문장으로 만든다

“현재 유효하게 인증한 u1이 반납 요청 범위를 갖고 있고, A 지역에서 활성 대여자이며, A의 R1이 자기 대여 건일 때 요청 표시를 남긴다.”

먼저 **누가, 어디서, 무엇에, 어떤 행동을** 하는지 표시한다. 이 네 항목을 역할 하나로 합치지 않는다. 조회 권한으로 반납 요청을 보내거나 같은 지역이라는 이유로 다른 사람의 기록을 읽으려는 상황도 검토한다.

**`quick.py`**

```python
from dataclasses import dataclass


@dataclass(frozen=True)
class Actor:
    name: str
    scopes: frozenset


members = {("u1","A"): "RIDER", ("u2","A"): "RIDER",
           ("m1","A"): "MANAGER", ("u3","B"): "RIDER"}
owners = {("A","R1"): "u1", ("A","R2"): "u2", ("B","R1"): "u3"}


def decide(actor, tenant, rental, action):
    if actor is None:
        return 401
    required = {"read": "rental.read", "request": "rental.return"}.get(action)
    if not required or required not in actor.scopes:
        return 403
    role = members.get((actor.name, tenant))
    owner = owners.get((tenant, rental))
    if owner is None or role is None:
        return 404
    if action == "read" and (role == "MANAGER" or (role == "RIDER" and actor.name == owner)):
        return 200
    if action == "request" and role == "RIDER" and actor.name == owner:
        return 204
    return 404


reader = Actor("u1", frozenset(["rental.read"]))
both = Actor("u1", frozenset(["rental.read","rental.return"]))
manager = Actor("m1", both.scopes)
cases = [
    ("not signed in", None, "A", "R1", "read", 401),
    ("own rental", reader, "A", "R1", "read", 200),
    ("no write scope", reader, "A", "R1", "request", 403),
    ("same region, other rider", both, "A", "R2", "read", 404),
    ("other region, same id", both, "B", "R1", "read", 404),
    ("local manager reads", manager, "A", "R2", "read", 200),
    ("manager requests return", manager, "A", "R2", "request", 404),
    ("owner requests return", both, "A", "R1", "request", 204),
]
for label, actor, tenant, rental, action, expected in cases:
    result = decide(actor, tenant, rental, action)
    if result != expected:
        raise AssertionError(label)
    print(label, result)
del members[("u1","A")]
after = decide(both, "A", "R1", "read")
if after != 404:
    raise AssertionError("membership removal")
print("membership removed", after)
```

```bash
python3 quick.py
```

기준 출력은 다음과 같다.

```text
not signed in 401
own rental 200
no write scope 403
same region, other rider 404
other region, same id 404
local manager reads 200
manager requests return 404
owner requests return 204
membership removed 404
```

`actor`는 호출 인증이 이미 끝난 가상의 주체다. 이 모형은 실제 토큰이나 비밀번호를 검증하지 않는다. 204도 상태 코드의 예상치다. 10절의 테스트에서 실제 DB 변경 행 수를 대조한다.

### 4.2 거절을 사용자와 운영자가 구분하는 법

| 관찰 | 사용자에게 안내할 내용 | 운영자가 먼저 확인할 항목 |
|---|---|---|
| 401 | 인증 상태를 확인하고 필요한 경우 다시 로그인한다. | 자격 증명 누락·만료, 발급자, 대상, 신뢰 키와 정책 설정 |
| 403 | 이 동작에 필요한 권한이 없거나 요청 검증이 필요하다. | Bearer 범위와 세션 CSRF 실패를 구분한다. 무한 갱신하지 않는다. |
| 404 | 이 화면에서 확인할 수 없는 대여 건이다. | 실제 미존재와 정책 비공개를 구분하려면 통제된 조사 절차를 사용한다. |
| 204 | 반납 요청이 접수됐다. 장치 확인 상태를 이어서 조회한다. | 요청 표시가 해당 지역·대여 한 건에만 반영됐는지 확인한다. |

인증 실패에 사용하는 API의 401에는 인증 요청에 필요한 `WWW-Authenticate`를 확인한다. RFC 6750의 Bearer 오류와 RFC 9110의 403·404 선택 조건을 함께 읽는다. 404로 숨기더라도 캐시, 응답 크기와 타이밍을 모두 같게 했다고 단정하지 않는다. 클라이언트의 오류 문구와 운영자용 조사 기록은 별도로 설계한다.

| ID | 실습 과제 | 통과 기준 |
|---|---|---|
| A01 | 실행 전에 아홉 경우의 응답을 적는다. | 주체·범위·지역·소유자 중 어떤 조건이 바뀌었는지 설명한다. |
| A02 | u1의 범위를 조회에서 반납으로 바꾼다. | 기능 범위와 객체 권한이 독립적으로 필요함을 보여 준다. |
| A03 | A의 R1과 R2를 비교한다. | 같은 지자체에서도 소유자가 다른 건은 보이지 않는다. |
| A04 | A의 R1과 B의 R1을 비교한다. | 같은 ID의 서로 다른 대여를 구분한다. |
| A05 | 관리자의 조회와 대리 변경을 비교한다. | 조회는 가능하고 대여자 전용 요청은 거절된다. |
| A06 | 소속 삭제 전후를 비교한다. | 주체 정보가 그대로여도 현재 권한으로 결론이 바뀐다. |

## 5. 실습 B · 서비스 회원, 본인확인 결과와 외부 계정을 구분한다

### 5.1 ‘같은 사용자’라는 말의 범위

| 데이터 | 누가 정하는가? | 사용할 때 확인할 점 |
|---|---|---|
| 내부 회원 번호 | 우리 서비스 | 서비스의 계정 생명주기와 참조 무결성을 관리한다. |
| OIDC `iss`와 `sub` | 검증한 OpenID 제공자 | 발급자와 주체의 쌍으로 식별한다. 한 사람이라도 제공자·클라이언트 구성에 따라 값이 달라질 수 있다. |
| OAuth 제공자의 회원 식별자 | 각 제공자의 사용자 정보 계약 | OIDC와 같은 필드나 검증 절차가 있다고 가정하지 않는다. 제공자·앱 범위와 재가입 정책을 확인한다. |
| 이메일·전화번호 | 사용자·제공자·통신사 등 | 변경, 재할당, 제공 거부와 검증 상태를 고려한다. 일치만으로 기존 계정에 자동 연결하지 않는다. |
| CI, 연계정보 | 국내 본인확인 절차와 제공 계약 | 서비스 간 연계 목적의 구체적 사용 근거와 제공 조건을 확인한다. 내부 UUID나 로그인 비밀번호처럼 사용하지 않는다. |
| DI, 중복가입 방지정보 | 국내 본인확인 절차와 제공 계약 | 중복가입 확인의 목적과 사이트 식별 범위를 확인한다. 전국 통합 지갑의 공통 키로 자동 채택하지 않는다. |

PASS라는 화면 이름만 보고 받을 수 있는 데이터 항목을 확정하지 않는다. 휴대전화 본인확인, 앱을 이용한 인증·전자서명, 소셜 로그인, 서비스 가입과 세션 생성 과정을 별도 단계로 그린다. KISA의 본인확인 용어, 실제 계약된 본인확인기관·중개사의 연동 문서, 제공자별 동의와 항목을 대조한다. 프로젝트 문서에 없는 항목은 `계약 확인 필요`로 표시한다. 구체적 법적 근거·보존 기간·제3자 제공 판단이 필요할 때는 적용 시점과 제공 주체를 식별하고 관련 법령과 담당 검토 결과를 구분한다.

### 5.2 계정 연결 절차

```mermaid
flowchart TD
    A["기존 계정에서 연결 요청"] --> B{"최근 재인증과 명시적 확인?"}
    B -->|아니요| C["재확인 안내"]
    B -->|예| D["제공자 로그인 결과 검증"]
    D --> E{"기존 연결 관계"}
    E -->|없음| F["고유 제약 아래 새 연결"]
    E -->|같은 계정| G["기존 결과 유지"]
    E -->|다른 계정| H["변경 보류와 안전한 조사"]
    F --> I["확정한 연결 상태 재확인"]
    G --> I
```

실제 구현에서는 요청 시작과 콜백을 하나의 사용자 세션·행위·거래에 연결한다. 외부 로그인 실패, 재인증 만료, 취소와 기타 검증 실패 시 연결을 만들지 않는다. 동시에 두 요청이 들어오면 조회 결과만 믿지 않고 DB의 유일성 제약과 저장 후 소유자를 대조한다. 연결 해제 전에는 남는 로그인·복구 수단과 연결된 기기의 처리 방식을 확인한다.

**`identity.py`**

```python
"""Pure account-linking model. Inputs represent identities already verified by an RP."""
import sqlite3

db = sqlite3.connect(":memory:")
db.executescript("""
    CREATE TABLE account (uid TEXT PRIMARY KEY);
    CREATE TABLE external_id (
        issuer TEXT NOT NULL, subject TEXT NOT NULL, uid TEXT NOT NULL,
        PRIMARY KEY(issuer,subject), FOREIGN KEY(uid) REFERENCES account(uid)
    );
    INSERT INTO account VALUES('u1'),('u2');
""")
db.execute("PRAGMA foreign_keys=ON")


def link(signed_in_uid, recent_reauth, confirmed, issuer, subject):
    if not signed_in_uid or not recent_reauth or not confirmed:
        return "NEED_CONFIRMATION"
    with db:
        db.execute("""
            INSERT INTO external_id VALUES(?,?,?)
            ON CONFLICT(issuer,subject) DO NOTHING
        """, (issuer,subject,signed_in_uid))
        owner = db.execute("SELECT uid FROM external_id WHERE issuer=? AND subject=?",
                           (issuer,subject)).fetchone()[0]
        return "LINKED" if owner == signed_in_uid else "CONFLICT"


def check(label, outcome, expected):
    if outcome != expected:
        raise AssertionError(label)
    print(label, outcome)


p = "https://one.example.test"
q = "https://two.example.test"
check("fresh confirmation missing", link("u1",False,True,p,"17"), "NEED_CONFIRMATION")
check("first link", link("u1",True,True,p,"17"), "LINKED")
check("repeat link", link("u1",True,True,p,"17"), "LINKED")
check("other issuer same sub", link("u2",True,True,q,"17"), "LINKED")
check("different account", link("u2",True,True,p,"17"), "CONFLICT")
rows = db.execute("SELECT issuer,subject,uid FROM external_id ORDER BY issuer").fetchall()
if rows != [(p,"17","u1"), (q,"17","u2")]:
    raise AssertionError("unexpected link")
db.close()
print("links",len(rows))
```

```bash
python3 identity.py
```

```text
fresh confirmation missing NEED_CONFIRMATION
first link LINKED
repeat link LINKED
other issuer same sub LINKED
different account CONFLICT
links 2
```

이 모델은 신원 검증이 완료된 뒤의 연결 규칙만 확인한다. 재인증 여부는 실제로 서버가 판단할 조건을 단순화한 입력이다. 요청 본문에서 `recent_reauth=true`를 받아 권한을 주지 않는다. `CONFLICT`는 내부 판정 예시다. 다른 계정의 가입 여부나 신상정보를 사용자에게 그대로 보여 주지 않는다.

| ID | 실습 과제 | 통과 기준 |
|---|---|---|
| B01 | 내부 ID, OIDC 주체, CI·DI, 이메일과 전화번호를 구분한다. | 발급 주체, 범위, 변경 가능성, 필요한 목적과 미확인 사항이 있다. |
| B02 | 최근 재인증 없이 계정 연결을 요청한다. | 데이터 변경이 없고 필요한 다음 단계가 안내된다. |
| B03 | 같은 외부 주체를 같은 계정에 다시 연결한다. | 동일 결과와 연결 한 건이 유지된다. |
| B04 | 제공자 두 곳이 같은 sub를 발급한다. | 서로 다른 발급자의 연결 두 건을 보존한다. |
| B05 | 다른 계정이 먼저 연결한 주체를 새로 연결하려 한다. | 소유자가 변경되지 않고 충돌을 별도로 처리한다. |
| B06 | 마지막 로그인 수단 해제, 번호 변경과 계정 복구를 설계한다. | 이용자의 접근 상실을 막고 복구 근거·알림·기존 세션 처리를 명시한다. |

## 6. 실습 C · Spring 프로젝트와 관찰 지점을 만든다

### 6.1 가장 먼저 사용할 파일

6~10절은 하나의 테스트 프로젝트다. 원본 파일을 전부 배치한 뒤 실행한다. 세션 테스트만 읽고 싶어도 필터 체인과 컨트롤러를 포함한 나머지 구성 파일이 필요하다.

| 질문 | 기준 파일 | 설명할 포인트 |
|---|---|---|
| 무엇을 실행하는가? | `pom.xml`, `LabApp` | 의존 버전, 테스트 진입점, 메서드 인가 활성화 |
| 신뢰할 정보는 어디에 있는가? | `LabStore`, `lab.sql`, `SecurityFixture` | 합성 데이터, 독립된 테스트 초기화와 인증 입력 |
| 요청이 어느 체인을 타는가? | `IssuerConfig`, `WebConfig` | 우선순위, 경로와 HTTP 메서드, 기본 거부 |
| 누가 토큰을 발급하고 확인하는가? | `Signing`, `CodeFlowTest`, `TokenTest` | 실제 키와 발급 토큰, 검증기와 거절 근거 |
| 누가 대여 상태를 바꾸는가? | `Endpoints`, `Rentals`, `RentalTest` | 서버가 확인한 주체, 범위, 지역·소유 조건과 DB 변경 |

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
  <artifactId>access-lab</artifactId>
  <version>1.0.0</version>
  <properties>
    <java.version>21</java.version>
  </properties>
  <dependencies>
    <dependency>
      <groupId>commons-logging</groupId>
      <artifactId>commons-logging</artifactId>
      <version>1.3.6</version>
    </dependency>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-webmvc</artifactId>
    </dependency>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-security</artifactId>
    </dependency>
    <dependency>
      <groupId>org.springframework.security</groupId>
      <artifactId>spring-security-oauth2-authorization-server</artifactId>
    </dependency>
    <dependency>
      <groupId>org.springframework.security</groupId>
      <artifactId>spring-security-oauth2-resource-server</artifactId>
    </dependency>
    <dependency>
      <groupId>org.springframework</groupId>
      <artifactId>spring-jdbc</artifactId>
    </dependency>
    <dependency>
      <groupId>com.h2database</groupId>
      <artifactId>h2</artifactId>
      <scope>test</scope>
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
      <groupId>org.springframework.security</groupId>
      <artifactId>spring-security-test</artifactId>
      <scope>test</scope>
    </dependency>
  </dependencies>
</project>
```

**`src/test/java/study/LabApp.java`**

```java
package study;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;

@SpringBootApplication
@EnableWebSecurity
@EnableMethodSecurity
class LabApp {
    static final String ISSUER = "https://auth.example.test";
    static final String API = "https://rental.example.test";
    static final String CLIENT = "ride-mobile";
    static final String CALLBACK = "https://client.example.test/callback";
    static final String WEB = "https://web.example.test";
}
```

**`src/test/resources/lab.sql`**

```sql
CREATE TABLE role_registry (role_code VARCHAR(16) PRIMARY KEY);
INSERT INTO role_registry VALUES ('RIDER'),('MANAGER');
CREATE TABLE membership (
    issuer VARCHAR(128) NOT NULL, subject_id VARCHAR(40) NOT NULL,
    tenant VARCHAR(32) NOT NULL, app_role VARCHAR(16) NOT NULL,
    active BOOLEAN NOT NULL,
    PRIMARY KEY(issuer,subject_id,tenant),
    FOREIGN KEY (app_role) REFERENCES role_registry(role_code)
);
CREATE TABLE rental (
    tenant VARCHAR(32) NOT NULL, rental_id VARCHAR(32) NOT NULL,
    owner_issuer VARCHAR(128) NOT NULL, owner_id VARCHAR(40) NOT NULL,
    bike VARCHAR(32) NOT NULL, requested BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY(tenant,rental_id)
);
```

**`src/test/java/study/LabStore.java`**

```java
package study;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.embedded.*;

@Configuration(proxyBeanMethods = false)
class LabStore {
    @Bean(destroyMethod = "shutdown")
    EmbeddedDatabase localDb() {
        return new EmbeddedDatabaseBuilder().generateUniqueName(true)
                .setType(EmbeddedDatabaseType.H2).addScript("lab.sql").build();
    }

    @Bean
    JdbcTemplate db(EmbeddedDatabase dataSource) {
        return new JdbcTemplate(dataSource);
    }
}
```

위 역할 목록은 작게 제한했다. 실제 시스템에서는 배송 기사·고객지원·지역 담당자·플랫폼 운영자를 한 개의 관리자 플래그에 몰아넣지 않는다. 접근 가능한 조직 범위와 허용 동작, 위임 만료를 따로 관리한다.

### 6.2 매 테스트를 같은 데이터에서 시작한다

**`src/test/java/study/SecurityFixture.java`**

```java
package study;

import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static study.LabApp.*;

@SpringBootTest(classes=LabApp.class, webEnvironment=SpringBootTest.WebEnvironment.MOCK)
abstract class SecurityFixture {
    static final String A1 = "/api/tenants/A/rentals/R1";
    static final String A2 = "/api/tenants/A/rentals/R2";
    static final String B1 = "/api/tenants/B/rentals/R1";
    static final String READ = "rental.read";
    static final String WRITE = "rental.return";
    static final String REQUEST = "/return-requests";
    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate db;
    @Autowired JwtEncoder signer;
    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        db.update("DELETE FROM rental");
        db.update("DELETE FROM membership");
        db.update("""
            INSERT INTO membership VALUES
            (?,'u1','A','RIDER',TRUE), (?,'u2','A','RIDER',TRUE),
            (?,'m1','A','MANAGER',TRUE), (?,'u3','B','RIDER',TRUE)
            """, ISSUER, ISSUER, ISSUER, ISSUER);
        db.update("""
            INSERT INTO rental(tenant,rental_id,owner_issuer,owner_id,bike) VALUES
            ('A','R1',?,'u1','B17'), ('A','R2',?,'u2','B28'), ('B','R1',?,'u3','B93')
            """, ISSUER, ISSUER, ISSUER);
    }

    String signed(String sub, String scope, String issuer, String audience, String type,
                  long expiresIn, long validIn, String client) {
        return signedBy(signer,sub,scope,issuer,audience,type,expiresIn,validIn,client);
    }

    String signedBy(JwtEncoder source, String sub, String scope, String issuer, String audience,
                    String type, long expiresIn, long validIn, String client) {
        var now = Instant.now();
        var claims = JwtClaimsSet.builder().issuer(issuer).subject(sub)
                .audience(List.of(audience)).id(UUID.randomUUID().toString())
                .issuedAt(now.minusSeconds(1800)).notBefore(now.plusSeconds(validIn))
                .expiresAt(now.plusSeconds(expiresIn))
                .claim("client_id", client).claim("scope", scope).build();
        var header = JwsHeader.with(SignatureAlgorithm.RS256).type(type).build();
        return source.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    String access(String sub, String scope) {
        return signed(sub, scope, ISSUER, API, "at+jwt", 600, -30, CLIENT);
    }

    String csrfValue(MockHttpSession session) throws Exception {
        return mvc.perform(get("/portal/csrf").session(session)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    MockHttpSession login() throws Exception {
        var initial = new MockHttpSession();
        String token = csrfValue(initial);
        String old = initial.getId();
        var result = mvc.perform(post("/login").session(initial)
                    .with(request -> {
                        request.setRequestedSessionId(old);
                        request.setRequestedSessionIdValid(true);
                        return request;
                    })
                    .param("username","u1").param("password",WebConfig.LAB_PASSWORD)
                    .param("_csrf",token))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/portal")).andReturn();
        var session = (MockHttpSession) result.getRequest().getSession(false);
        assertNotNull(session);
        assertFalse(old.equals(session.getId()), "session id must change");
        return session;
    }
}
```

테스트는 세 종류의 인증 입력을 구분한다.

- `login()`은 임시 사용자, 실제 폼 로그인 필터와 CSRF 값을 사용한다. 로그인 전 세션을 클라이언트가 다시 보냈다는 조건을 모의 요청에 명시한다.
- `signed()`는 로컬 키로 서명한 테스트 전용 JWT를 만든다. 클레임별 검증을 분리할 때 쓰며 실제 사용자가 발급 절차를 통과한 증거로 보지 않는다.
- 8절의 `issue()`는 폼 로그인 세션과 인가 코드·PKCE 교환으로 인가 서버에서 두 종류의 토큰을 발급받는다. 테스트 역할 m1, u2, u3는 데이터베이스와 합성 토큰에서 사용한다. 실제 폼 로그인 사용자는 u1 한 명이다.

모든 테스트가 같은 H2 DB를 초기화한다. 기준 프로젝트에서는 테스트 메서드를 병렬로 실행하지 않는다. `DELETE`는 이번 테스트 전용 내장 DB에서만 작동한다. 운영 DB나 공유 데이터 소스의 설정을 이 프로젝트에 붙이지 않는다.

### 6.3 기준 빌드

```bash
java -version
javac -version
mvn -version
mvn -B -ntp clean test
```

| 테스트 클래스 | 건수 | 확인 대상 |
|---|---:|---|
| `PortalTest` | 7 | 폼 로그인, 세션 교체, CSRF, 로그아웃, CORS |
| `CodeFlowTest` | 5 | 메타데이터, 인가 코드와 PKCE, OIDC, 로그아웃 이후 액세스 토큰 |
| `TokenTest` | 9 | 자격 증명, 서명에 사용한 신뢰 키, 발급자·대상·용도·시각·클라이언트와 범위 |
| `RentalTest` | 9 | 조회·수정 권한, 객체·지역·상태, 서비스 메서드 검사 |
| **합계** | **30** | `Tests run: 30, Failures: 0, Errors: 0, Skipped: 0` 및 `BUILD SUCCESS` |

빌드가 실패하면 의존성 확인, 컴파일, Spring 컨텍스트 초기화, 테스트 데이터 준비, 인증·인가 판정의 순서로 나눈다. `target/surefire-reports/`에서 첫 오류의 타입과 테스트를 찾되 원문을 공개하기 전에 민감값을 검토한다. 토큰과 세션, 인증 코드가 포함될 수 있는 전체 HTTP 요청·응답 출력은 기본적으로 끈다.

| ID | 실습 과제 | 통과 기준 |
|---|---|---|
| C01 | JDK·Maven 버전과 보안 라이브러리 조합을 확인한다. | 선언 버전과 실제 테스트 클래스패스를 구분한다. |
| C02 | 기준 파일을 추출해 새 폴더에서 빌드한다. | 19개 파일이 있고 30개 검사가 누락 없이 실행된다. |
| C03 | H2에 있는 4개 소속과 3개 대여를 추적한다. | 각 지역과 소유자를 재현하고 테스트 사이에 상태가 섞이지 않는다. |
| C04 | 로그인 세션, 서명한 테스트 토큰과 실제 발급 토큰을 구분한다. | 각각 어떤 단계를 검증하고 생략했는지 설명한다. |
| C05 | 세 보안 체인의 선택 경로를 그린다. | 인가 서버, 대여 API, 포털과 그 외 경로의 첫 매칭 체인을 표시한다. |
| C06 | 원출력을 노출하지 않는 테스트 보고서를 만든다. | 상태·테스트 이름·건수·오류 유형으로 재현할 수 있고 인증 수단은 남지 않는다. |

## 7. 실습 D · 쿠키 로그인과 Bearer API의 경계를 확인한다

### 7.1 첫 번째로 일치하는 체인이 동작한다

```mermaid
flowchart TD
    A["요청"] --> B{"인가 서버 엔드포인트?"}
    B -->|예| C["1 · 발급 절차와 OIDC"]
    B -->|아니요| D{"대여 API 경로?"}
    D -->|예| E["2 · Bearer 인증과 기능 권한"]
    D -->|아니요| F["3 · 포털과 나머지 경로"]
    F --> G{"명시적으로 허용했는가?"}
    G -->|허용한 기능| H["해당 세션 규칙 적용"]
    G -->|나머지| I["기본 거부"]
```

`securityMatcher`는 어떤 체인을 사용할지 결정한다. 그 안에서 `requestMatchers`는 어떤 접근 규칙을 적용할지 결정한다. 1순위 인가 서버 체인은 8절에서 작성한다. 우선순위 숫자가 작은 체인이 먼저 검토된다. 순서가 다른 체인의 설정을 모두 합쳐 하나의 정책으로 이해하지 않도록 요청별로 그린다.

**`src/test/java/study/WebConfig.java`**

```java
package study;

import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.*;
import static study.LabApp.*;

@Configuration(proxyBeanMethods = false)
class WebConfig {
    static final String LAB_PASSWORD = UUID.randomUUID().toString();

    @Bean
    PasswordEncoder passwords() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    UserDetailsService people(PasswordEncoder passwords) {
        var user = User.withUsername("u1").password(passwords.encode(LAB_PASSWORD))
                .roles("USER").build();
        return new InMemoryUserDetailsManager(user);
    }

    @Bean @Order(2)
    SecurityFilterChain rentalApi(HttpSecurity http) throws Exception {
        var policy = new CorsConfiguration();
        policy.setAllowedOrigins(List.of(WEB));
        policy.setAllowedMethods(List.of("GET", "POST"));
        policy.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        policy.setAllowCredentials(false);
        var origins = new UrlBasedCorsConfigurationSource();
        origins.registerCorsConfiguration("/api/**", policy);
        return http.securityMatcher("/api/**")
                .cors(cors -> cors.configurationSource(origins))
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(c -> c.disable())
                // This chain accepts only explicit bearer headers, never session cookies.
                .csrf(c -> c.disable())
                .authorizeHttpRequests(a -> a
                    .requestMatchers(HttpMethod.GET, "/api/tenants/*/rentals/*")
                        .hasAuthority("SCOPE_rental.read")
                    .requestMatchers(HttpMethod.POST, "/api/tenants/*/rentals/*/return-requests")
                        .hasAuthority("SCOPE_rental.return")
                    .anyRequest().denyAll())
                .oauth2ResourceServer(r -> r.jwt(Customizer.withDefaults()))
                .build();
    }

    @Bean @Order(3)
    SecurityFilterChain browser(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(a -> a
                    .requestMatchers(HttpMethod.GET, "/portal/csrf").permitAll()
                    .requestMatchers("/portal", "/portal/notice").authenticated()
                    .anyRequest().denyAll())
                .formLogin(f -> f.defaultSuccessUrl("/portal").permitAll())
                .logout(l -> l.logoutSuccessUrl("/login?logout").permitAll())
                .build();
    }
}
```

**`src/test/java/study/Endpoints.java`**

```java
package study;

import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController
class Endpoints {
    private final Rentals rentals;
    Endpoints(Rentals rentals) { this.rentals = rentals; }

    @GetMapping("/api/tenants/{tenant}/rentals/{id}")
    ResponseEntity<Rentals.View> read(@PathVariable String tenant, @PathVariable String id) {
        return ResponseEntity.of(rentals.read(tenant, id));
    }

    @PostMapping("/api/tenants/{tenant}/rentals/{id}/return-requests")
    ResponseEntity<Void> request(@PathVariable String tenant, @PathVariable String id) {
        return rentals.requestReturn(tenant, id) ? ResponseEntity.noContent().build()
                                                 : ResponseEntity.notFound().build();
    }

    @GetMapping("/portal/csrf")
    String csrf(CsrfToken token) { return token.getToken(); }

    @GetMapping("/portal")
    String portal() { return "signed-in"; }

    @PostMapping("/portal/notice")
    String notice() { return "accepted"; }
}
```

브라우저 체인은 세션과 CSRF 보호를 사용한다. 대여 API 체인은 세션의 인증 정보를 사용하지 않고 명시적인 Bearer 헤더만 받도록 제한한 예제다. 그 전제 아래 **대여 API 체인에서만** CSRF 검사를 끈다. JWT를 쿠키에서 자동으로 읽도록 바꾸거나 브라우저가 알아서 전송하는 다른 자격을 수용한다면 CSRF 판단부터 다시 한다.

`STATELESS`를 설정했다고 다른 필터·코드·프록시가 절대로 세션이나 쿠키를 만들지 않는다고 결론 내리지 않는다. 실제 API에서 브라우저 세션으로 인증되지 않는지 따로 시험한다. `/portal/csrf`는 동일한 브라우저 세션 안에서 사용할 값을 받는 실습 경로다. 응답과 캐시 관리, 외부 출처로의 노출을 검토한다.

### 7.2 세션과 CSRF를 실제 요청으로 검증한다

**`src/test/java/study/PortalTest.java`**

```java
package study;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static study.LabApp.*;

class PortalTest extends SecurityFixture {
    @Test
    void loginRotatesSessionAndOpensPortal() throws Exception {
        mvc.perform(get("/portal").session(login())).andExpect(status().isOk())
                .andExpect(content().string("signed-in"));
    }

    @Test
    void sessionIsNotAnApiAccessToken() throws Exception {
        mvc.perform(get(A1).session(login())).andExpect(status().isUnauthorized());
    }

    @Test
    void sessionPostNeedsCsrf() throws Exception {
        var s = login();
        mvc.perform(post("/portal/notice").session(s)).andExpect(status().isForbidden());
        mvc.perform(post("/portal/notice").session(s).param("_csrf",csrfValue(s)))
                .andExpect(status().isOk());
    }

    @Test
    void logoutPostWithoutCsrfKeepsSession() throws Exception {
        var s = login();
        mvc.perform(post("/logout").session(s)).andExpect(status().isForbidden());
        mvc.perform(get("/portal").session(s)).andExpect(status().isOk());
    }

    @Test
    void logoutInvalidatesSession() throws Exception {
        var s = login();
        mvc.perform(post("/logout").session(s).param("_csrf",csrfValue(s)))
                .andExpect(status().is3xxRedirection());
        assertTrue(s.isInvalid());
    }

    @Test
    void allowedPreflightIsNotAuthorization() throws Exception {
        mvc.perform(options(A1).header("Origin", WEB)
                .header("Access-Control-Request-Method","GET")
                .header("Access-Control-Request-Headers","authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", WEB));
        mvc.perform(get(A1).header("Origin",WEB)).andExpect(status().isUnauthorized());
    }

    @Test
    void otherOriginIsNotInCorsPolicy() throws Exception {
        mvc.perform(options(A1).header("Origin","https://other.example.test")
                .header("Access-Control-Request-Method","GET"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }
}
```

```bash
mvn -B -ntp -Dtest=PortalTest test
```

- 로그인 전에 `/portal/csrf`를 요청한다. 이전 세션이 실제로 전달됐다는 조건이 있어야 로그인 전후 세션 ID를 비교할 수 있다. 모의 세션 객체를 만들기만 한 것과 요청에 유효한 이전 ID가 있는 상황을 구분한다.
- 로그인한 세션에서 새 CSRF 값을 받아 포털의 변경 요청을 보낸다. 보호 값이 빠진 경우 403, 포함한 경우 200이다. 로그아웃 POST도 보호 값 없이 요청하면 거절되고 기존 포털 세션으로 접근할 수 있다.
- 올바른 로그아웃 후 모의 세션 객체가 무효화된다. 같은 세션을 대여 API의 유일한 자격으로 제시하면 401이다.
- 허용 출처에서 온 사전 요청은 200과 해당 허용 출처를 받는다. 그 후 인증 없는 실제 조회는 401이다. 다른 출처에 대한 사전 요청은 현재 구현에서 403이다. CORS는 브라우저의 교차 출처 접근 통제이며 사용자 인가를 대신하지 않는다.

후속 교재에서는 실제 브라우저의 `Set-Cookie` 적용과 전송 여부, SameSite의 문맥, HTTPS 종료 지점, 자격 증명이 있는 요청을 별도 표로 남긴다. HttpOnly가 스크립트의 쿠키 직접 읽기를 제한해도 같은 출처의 모든 부작용을 막지는 못한다. CSP, 출력 인코딩·정제와 안전한 렌더링을 함께 설명한다.

| ID | 실습 과제 | 통과 기준 |
|---|---|---|
| D01 | 로그인 전후 세션 ID 변경을 시험한다. | 값 자체는 출력하지 않고 변경 여부와 로그인 후 포털 접근을 확인한다. |
| D02 | 브라우저 세션만으로 API를 호출한다. | 세션은 유효하지만 API는 401을 반환한다. |
| D03 | 세션 기반 POST를 CSRF 값 유무로 비교한다. | 동일 세션에서 403과 200을 구분한다. |
| D04 | 로그아웃 POST에 필요한 조건을 확인한다. | 거절 후 세션 유지, 정상 요청 후 무효화가 확인된다. |
| D05 | 허용·미허용 출처와 인증 없는 실제 요청을 비교한다. | 200·403·401과 허용 출처 헤더의 차이를 설명한다. |
| D06 | 직접 소유한 로컬 브라우저 실험을 추가한다. | 쿠키 속성·출처·site·전송·응답 읽기와 실제 업무 처리를 구분한다. |

## 8. 실습 E · 인가 코드와 PKCE로 두 토큰을 발급한다

### 8.1 먼저 주고받는 값부터 구분한다

```mermaid
sequenceDiagram
    participant C as 앱과 테스트 클라이언트
    participant B as 사용자 에이전트
    participant S as 인가 서버
    participant R as 대여 API
    C->>C: 거래별 state와 nonce, verifier 준비
    C->>B: 등록한 콜백과 S256 challenge
    B->>S: 인가 요청과 로그인 세션
    S-->>B: 콜백으로 code와 state 전달
    B-->>C: 콜백 처리
    C->>C: 콜백과 state 확인
    C->>S: 코드와 verifier 교환
    S-->>C: ID 토큰과 액세스 토큰
    C->>C: ID 토큰과 nonce 확인
    C->>R: 액세스 토큰으로 대여 조회
    R->>R: 토큰과 대여 권한 확인
    R-->>C: 허용한 대여 정보
```

그림의 앱과 사용자 에이전트 역할은 기준 테스트에서 MockMvc 요청으로 표현한다. 실제 신규 로그인 화면, 사용자 동의 화면, OS의 앱 링크 전달과 네트워크는 별도다. 테스트에서는 먼저 성공한 로그인 세션을 만들고 인가 요청에 전달한다.

| 값 | 생성 또는 발급 | 어디에서 비교하는가? | 해결하는 질문 |
|---|---|---|---|
| `state` | 클라이언트가 로그인 거래에 연결한다. | 콜백을 받는 클라이언트 | 이 응답이 내가 시작한 거래에 대응하는가? |
| `code_verifier`와 `code_challenge` | 클라이언트가 거래마다 준비한다. | 인가 서버가 코드 교환에서 대조한다. | 이 코드 교환은 처음 인가를 시작한 거래에 결합되어 있는가? |
| `nonce` | OIDC 클라이언트가 거래마다 준비한다. | 클라이언트가 검증된 ID 토큰의 nonce와 비교한다. | 받은 로그인 결과가 이 인증 요청에 대응하는가? |
| 인가 코드 | 인가 서버 | 인가 서버의 토큰 엔드포인트 | 등록한 거래를 정해진 조건에서 한 번 교환할 수 있는가? |
| ID 토큰 | OpenID 제공자 | 해당 클라이언트 | 누가 어떤 발급자에서 인증됐다고 확인할 수 있는가? |
| 액세스 토큰 | 인가 서버 | 대상 자원 서버 | 이 API가 이 요청의 자격을 받아들일 수 있는가? |

각 값의 보호 범위는 규격과 흐름에 따라 다르다. 예제는 세 연결 수단을 모두 사용한다. 모든 OAuth 요청에 OIDC nonce가 존재한다고 일반화하지 않는다. RFC 9700의 CSRF 방어 조건과 클라이언트 종류에 따른 PKCE 요구, S256 선택을 확인한다. 공개 클라이언트의 앱 패키지 안에 장기 공유 비밀을 넣어 기밀 클라이언트로 취급하지 않는다.

### 8.2 실습용 발급자와 키

**`src/test/java/study/IssuerConfig.java`**

```java
package study;

import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.core.oidc.OidcScopes;
import org.springframework.security.oauth2.server.authorization.client.*;
import org.springframework.security.oauth2.server.authorization.settings.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.util.matcher.MediaTypeRequestMatcher;
import static study.LabApp.*;

@Configuration(proxyBeanMethods = false)
class IssuerConfig {
    @Bean @Order(1)
    SecurityFilterChain issuer(HttpSecurity http) throws Exception {
        return http.oauth2AuthorizationServer(as -> {
                    http.securityMatcher(as.getEndpointsMatcher());
                    as.oidc(Customizer.withDefaults());
                })
                .authorizeHttpRequests(a -> a.anyRequest().authenticated())
                .exceptionHandling(e -> e.defaultAuthenticationEntryPointFor(
                    new LoginUrlAuthenticationEntryPoint("/login"),
                    new MediaTypeRequestMatcher(MediaType.TEXT_HTML)))
                .build();
    }

    @Bean
    AuthorizationServerSettings settings() {
        return AuthorizationServerSettings.builder().issuer(ISSUER).build();
    }

    @Bean
    RegisteredClientRepository clients() {
        var mobile = RegisteredClient.withId("local-mobile")
                .clientId(CLIENT)
                .clientAuthenticationMethod(ClientAuthenticationMethod.NONE)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri(CALLBACK)
                .scope(OidcScopes.OPENID).scope("rental.read").scope("rental.return")
                .clientSettings(ClientSettings.builder().requireProofKey(true)
                        .requireAuthorizationConsent(false).build())
                .tokenSettings(TokenSettings.builder()
                        .accessTokenTimeToLive(Duration.ofMinutes(5)).build())
                .build();
        return new InMemoryRegisteredClientRepository(mobile);
    }
}
```

`requireAuthorizationConsent(false)`는 고정된 자체 실습 클라이언트의 동의 화면을 단순화한 설정이다. 서비스의 가입 동의나 개인정보 처리 판단과는 별개다. 운영에서는 등록 클라이언트, 사용자와 권한 동의의 관계, 승인 기록, 철회와 재동의를 설계한다.

**`src/test/java/study/Signing.java`**

```java
package study;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.token.*;
import static study.LabApp.*;

@Configuration(proxyBeanMethods = false)
class Signing {
    @Bean
    RSAKey labSigningKey() throws Exception {
        return new RSAKeyGenerator(2048).keyID(UUID.randomUUID().toString()).generate();
    }

    @Bean
    JWKSource<SecurityContext> jwks(RSAKey key) {
        return new ImmutableJWKSet<>(new JWKSet(key));
    }

    @Bean
    JwtEncoder encoder(JWKSource<SecurityContext> source) {
        return new NimbusJwtEncoder(source);
    }

    @Bean
    OAuth2TokenCustomizer<JwtEncodingContext> tokenClaims() {
        return ctx -> {
            if (OAuth2TokenType.ACCESS_TOKEN.equals(ctx.getTokenType())) {
                ctx.getJwsHeader().type("at+jwt");
                ctx.getClaims().audience(List.of(API))
                        .claim("client_id", ctx.getRegisteredClient().getClientId());
            }
        };
    }

    @Bean
    JwtDecoder accessDecoder(RSAKey key) throws Exception {
        var decoder = NimbusJwtDecoder.withPublicKey(key.toRSAPublicKey())
                .signatureAlgorithm(SignatureAlgorithm.RS256)
                .validateType(false).build();
        // Delegate token type checking to the RFC 9068 validator below.
        decoder.setJwtValidator(JwtValidators.createAtJwtValidator()
                .issuer(ISSUER).audience(API).clientId(CLIENT).build());
        return decoder;
    }
}
```

한 프로세스 안에서 발급과 검증을 비교하려고 테스트용 애플리케이션 컨텍스트를 새로 만들 때 실습용 키 쌍을 만든다. 자원 서버 검증기는 공개키를 사용한다. 운영에서 자원 서버로 개인키를 복사하지 않는다. 키 저장·교체·공개키 배포와 권한을 별도로 관리한다.

**이 코드에서 특히 잘못 읽기 쉬운 한 줄**은 `validateType(false)`다. 이 옵션은 Nimbus 단계의 기본 유형 검사를 꺼 두고, 바로 뒤에서 `JwtValidators.createAtJwtValidator()`에 JWT 액세스 토큰 유형 검사를 맡기는 구성이다. 두 설정은 함께 읽는다. 유형 검증을 생략한 구성으로 복사하지 않는다. 9절에서 정상 서명이라도 다른 유형이면 거절되는지 확인한다.

### 8.3 실제 발급·교환 테스트

**`src/test/java/study/CodeFlowTest.java`**

```java
package study;

import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.util.JSONObjectUtils;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.util.UriComponentsBuilder;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static study.LabApp.*;

class CodeFlowTest extends SecurityFixture {
    @Autowired RSAKey key;

    static class Grant {
        String access;
        String id;
        String nonce;
    }

    String randomValue() {
        byte[] b = new byte[32];
        new SecureRandom().nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    MockHttpServletRequestBuilder authorize(MockHttpSession s, String state, String nonce) {
        return get(ISSUER + "/oauth2/authorize").secure(true).session(s)
                .queryParam("response_type","code").queryParam("client_id",CLIENT)
                .queryParam("redirect_uri",CALLBACK).queryParam("scope","openid rental.read")
                .queryParam("state",state).queryParam("nonce",nonce);
    }

    Grant issue(MockHttpSession s) throws Exception {
        var state = randomValue();
        var nonce = randomValue();
        var verifier = randomValue();
        var hash = MessageDigest.getInstance("SHA-256")
                .digest(verifier.getBytes(StandardCharsets.US_ASCII));
        String challenge = Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        var response = mvc.perform(authorize(s,state,nonce)
                .queryParam("code_challenge_method","S256").queryParam("code_challenge",challenge))
                .andExpect(status().is3xxRedirection()).andReturn().getResponse();
        var location = response.getRedirectedUrl();
        assertTrue(location != null && location.startsWith(CALLBACK + "?"));
        var query = UriComponentsBuilder.fromUriString(location).build().getQueryParams();
        assertTrue(state.equals(query.getFirst("state")), "state mismatch");
        assertTrue(query.getFirst("code") != null, "no code issued");
        var code = URLDecoder.decode(query.getFirst("code"), StandardCharsets.UTF_8);
        String body = mvc.perform(post(ISSUER + "/oauth2/token").secure(true)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("grant_type","authorization_code").param("code",code)
                .param("client_id",CLIENT).param("redirect_uri",CALLBACK)
                .param("code_verifier",verifier))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        var map = JSONObjectUtils.parse(body);
        var grant = new Grant();
        grant.access = (String) map.get("access_token");
        grant.id = (String) map.get("id_token");
        grant.nonce = nonce;
        assertNotNull(grant.access);
        assertNotNull(grant.id);
        return grant;
    }

    @Test
    void issuerMetadataMatchesConfiguration() throws Exception {
        mvc.perform(get(ISSUER + "/.well-known/openid-configuration").secure(true))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.issuer").value(ISSUER))
                .andExpect(jsonPath("$.authorization_endpoint").value(ISSUER + "/oauth2/authorize"))
                .andExpect(jsonPath("$.token_endpoint").value(ISSUER + "/oauth2/token"));
    }

    @Test
    void pkceFlowAndOidcIdentity() throws Exception {
        var grant = issue(login());
        var decoder = NimbusJwtDecoder.withPublicKey(key.toRSAPublicKey())
                .signatureAlgorithm(SignatureAlgorithm.RS256).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
        Jwt identity = decoder.decode(grant.id);
        assertEquals(List.of(CLIENT), identity.getAudience());
        assertTrue(grant.nonce.equals(identity.getClaimAsString("nonce")));
        assertEquals("u1", identity.getSubject());
        assertNotNull(identity.getExpiresAt());
        assertNotNull(identity.getIssuedAt());
        mvc.perform(get(A1).header("Authorization","Bearer " + grant.access))
                .andExpect(status().isOk()).andExpect(jsonPath("$.bike").value("B17"));
        mvc.perform(post(A1+REQUEST).header("Authorization","Bearer " + grant.access))
                .andExpect(status().isForbidden());
    }

    @Test
    void idTokenIsNotAcceptedAsApiCredential() throws Exception {
        var grant = issue(login());
        mvc.perform(get(A1).header("Authorization","Bearer " + grant.id))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void endingSessionDoesNotEraseIssuedAccessToken() throws Exception {
        var s = login();
        var grant = issue(s);
        mvc.perform(post("/logout").session(s).param("_csrf",csrfValue(s)))
                .andExpect(status().is3xxRedirection());
        assertTrue(s.isInvalid());
        mvc.perform(get(A1).header("Authorization","Bearer " + grant.access))
                .andExpect(status().isOk());
    }

    @Test
    void publicClientRequiresPkce() throws Exception {
        String state = randomValue();
        var result = mvc.perform(authorize(login(),state,randomValue()))
                .andExpect(status().is3xxRedirection()).andReturn().getResponse();
        String location = result.getRedirectedUrl();
        assertTrue(location != null && location.startsWith(CALLBACK + "?"));
        var q = UriComponentsBuilder.fromUriString(location).build().getQueryParams();
        assertFalse(q.containsKey("code"));
        assertTrue(state.equals(q.getFirst("state")));
        assertEquals("invalid_request",q.getFirst("error"));
    }
}
```

```bash
mvn -B -ntp -Dtest=CodeFlowTest test
```

| 실험 | 확인한 결과 | 별도 확인할 범위 |
|---|---|---|
| 발급자 메타데이터 | 설정한 발급자와 인가·토큰 엔드포인트가 일치한다. | 신뢰된 설정에서 출발한 실제 원격 Discovery와 TLS |
| 코드 교환 | 로그인 세션, PKCE S256, state 대조 후 실제 두 토큰을 발급한다. ID 토큰의 서명과 발급자, 대상, 주체, nonce 등을 확인한다. | 완전한 OIDC 클라이언트의 전체 검증, 여러 대상과 azp, 인증 정책별 추가 클레임 |
| API 사용 | 발급된 액세스 토큰으로 조회 200, 반납 범위 없는 변경 요청 403 | 계정별 동의, 범위 제한과 외부 리소스 서버 |
| 용도 분리 | 발급된 ID 토큰을 대여 API에서 사용하면 401이다. | 한 조건씩 분리하는 유형·대상 테스트는 9절에서 수행한다. |
| 세션 종료 | 포털 세션이 종료돼도 같은 액세스 토큰으로 조회가 가능하다. | 별도 토큰 폐기, 만료, 온라인 상태 확인과 현장 정책 |
| PKCE 누락 | 이 클라이언트 등록에서 인가 코드 없이 `invalid_request`가 반환된다. | 다른 제공자의 오류 응답 방식과 사용자 안내 |

표의 일부 행은 하나의 테스트 메서드 안에 함께 들어 있다. 기준 테스트는 총 5건이다. 실험에서 GET 인가 요청에는 `queryParam`을 사용하고 토큰 교환에는 폼 요청을 사용한다. 단순히 테스트 요청 객체의 매개변수만 추가한 것과 실제 쿼리 문자열이 생성된 경우를 구분한다.

이 테스트의 ID 토큰 확인은 한 발급자·한 대상의 제한된 예시다. 운영 환경의 로그인 클라이언트(Relying Party, RP)에서는 지원되는 OIDC 클라이언트 라이브러리로 전체 검증을 수행한다. 실제 키와 인가 코드를 결과에 출력하지 않는다. 코드 교환을 위해 만든 테스트 함수를 운영 로그인 구현으로 그대로 제공하지 않는다.

| ID | 실습 과제 | 통과 기준 |
|---|---|---|
| E01 | 발급자 메타데이터를 설정과 대조한다. | issuer와 두 엔드포인트가 정확하게 일치한다. |
| E02 | 한 거래의 state, nonce와 PKCE 수단을 설명한다. | 생성·보관·대조 위치, 만료·소비 책임과 실패 시 행동을 구별한다. |
| E03 | PKCE를 요구하는 클라이언트의 정상 등록과 누락을 비교한다. | 정상 교환과 코드 없는 오류를 분리해 검증한다. |
| E04 | 발급된 두 토큰을 올바른 수신자에 연결한다. | ID 토큰은 클라이언트에서 확인하고 액세스 토큰만 API 조회에 성공한다. |
| E05 | 포털 로그아웃 직후 같은 액세스 토큰을 시험한다. | 세션 종료와 API 자격 종료가 별개임을 실제 응답으로 보인다. |
| E06 | 표준 OIDC 클라이언트로 별도 로컬 로그인 예제를 만든다. | 등록 리다이렉트, 거래 상관관계, 취소·만료, 사용자 정보 subject 일치와 정리를 확인한다. |

## 9. 실습 F · JWT를 읽은 다음 무엇을 검증해야 할까?

### 9.1 서버가 먼저 정할 신뢰 조건

서명된 JWT의 내용은 읽을 수 있다. 읽었다는 사실은 출처와 유효성이 확인됐다는 뜻이 아니다. 이 예제는 인가 서버가 발급한 JWT 액세스 토큰을 이 자원 서버의 고정된 신뢰 조건에 맞춰 확인한다.

| 질문 | 이 예제의 기준 | 정책 변경 시 확인할 점 |
|---|---|---|
| 어떤 발급자를 신뢰하는가? | 등록한 `ISSUER`와 일치 | 여러 발급자는 각자의 신뢰 설정과 검증기를 구성한다. |
| 어떤 키와 알고리즘을 쓰는가? | 시험용 발급자 공개키와 RS256 | 허용할 알고리즘과 신뢰 출처는 서버가 정한다. 키 식별자는 그 범위 안의 선택 정보다. |
| 누구를 위한 어떤 토큰인가? | API 대상과 JWT 액세스 토큰 프로필 | ID 토큰, 다른 API용 토큰과 형식이 같아도 용도를 분리한다. |
| 어느 클라이언트가 받았는가? | 이 예제에 등록된 단일 클라이언트 | 모든 시스템이 단일 클라이언트로 제한되는 것은 아니다. 허용 목록과 위임 정책은 별도다. |
| 지금 사용할 수 있는가? | 유효 시작과 만료 시각을 확인 | 시간 동기화, 검증기의 허용 오차, 필수 클레임과 만료 전후를 시험한다. |
| 누가 어떤 동작을 하는가? | issuer와 subject를 해석하고 scope를 기능 권한으로 사용 | 권한이 있는 계정·지역과 객체를 현재 데이터로 재확인한다. |

시각 검사에서는 `iat` 발급 시각, `nbf` 유효 시작, `exp` 만료, `auth_time` 사용자 인증 시각을 구분한다. 토큰을 새로 발급했다고 사용자가 방금 다시 인증했다고 판단하지 않는다. RFC 9068을 채택한 검증기와 다른 제공자의 토큰 프로필을 혼용하지 않는다.

### 9.2 조건별 거절을 검증한다

**`src/test/java/study/TokenTest.java`**

```java
package study;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static study.LabApp.*;

class TokenTest extends SecurityFixture {
    void reject(String header) throws Exception {
        var req = get(A1);
        if (header != null) req.header("Authorization","Bearer " + header);
        var response = mvc.perform(req).andExpect(status().isUnauthorized())
                .andReturn().getResponse();
        assertTrue(response.getHeader("WWW-Authenticate").startsWith("Bearer"));
    }

    @Test
    void noCredential() throws Exception {
        reject(null);
    }

    @Test
    void independentTestKeyIsNotTrusted() throws Exception {
        var other = new Signing();
        var otherSigner = other.encoder(other.jwks(other.labSigningKey()));
        reject(signedBy(otherSigner,"u1",READ,ISSUER,API,"at+jwt",600,-30,CLIENT));
    }

    @Test
    void unexpectedIssuer() throws Exception {
        reject(signed("u1", READ, "https://second.example.test", API,
                      "at+jwt", 600, -30, CLIENT));
    }

    @Test
    void differentAudience() throws Exception {
        reject(signed("u1", READ, ISSUER, "https://stats.example.test",
                      "at+jwt", 600, -30, CLIENT));
    }

    @Test
    void differentTokenType() throws Exception {
        reject(signed("u1", READ, ISSUER, API, "JWT", 600, -30, CLIENT));
    }

    @Test
    void expired() throws Exception {
        reject(signed("u1", READ, ISSUER, API, "at+jwt", -600, -900, CLIENT));
    }

    @Test
    void notYetValid() throws Exception {
        reject(signed("u1", READ, ISSUER, API, "at+jwt", 1800, 600, CLIENT));
    }

    @Test
    void differentClient() throws Exception {
        reject(signed("u1", READ, ISSUER, API, "at+jwt", 600, -30, "stats-client"));
    }

    @Test
    void validButMissingReadScope() throws Exception {
        mvc.perform(get(A1).header("Authorization", "Bearer " + access("u1", WRITE)))
                .andExpect(status().isForbidden());
    }
}
```

```bash
mvn -B -ntp -Dtest=TokenTest test
```

실행 결과 중 앞의 8개 검사는 401과 Bearer 인증 안내를 확인한다. 자격 증명 누락, 별도 테스트 키, 불일치 발급자, 다른 대상, 다른 유형, 만료, 유효 시작 전, 다른 클라이언트를 각각 독립 사례로 둔다. 마지막 검사는 허용된 토큰이 있어도 조회 범위가 없으면 403임을 확인한다.

시간 실험은 분명하게 경계 밖인 값을 사용한다. 이 실행으로 정확한 허용 오차나 경계 정각의 동작까지 보장할 수 없다. 심화에서는 검증기에 고정한 시계를 제공해 경계 전·정각·후와 허용 오차를 검증한다. 시스템 전역의 시간을 변경하지 않는다.

### 9.3 운영에서 다른 결론이 필요한 상황

- **키 교체**는 새 공개키 배포와 전파 확인, 신규 서명 전환, 유효한 이전 토큰 처리, 구 키 종료 순으로 계획한다. 키 손상 의심 시에는 정상 교체와 다른 긴급 절차가 필요하다.
- **공개키 조회 장애**는 신뢰할 수 있는 캐시로 기존 서명을 검증할 수 있는 사례와 현재 키를 확인할 수 없는 사례로 나눈다. 검증 실패를 성공으로 바꾸지 않는다.
- **불투명 토큰**은 신뢰된 서버의 상태 확인 응답을 검토한다. `active` 값뿐 아니라 대상과 허용 범위 등 필요한 정책을 확인한다. 온라인 확인을 캐시하면 회수 반영이 늦어질 수 있다.
- **토큰 폐기**는 인가 서버가 철회를 처리한 시점, 자원 서버가 그 결과를 확인하는 시점과 실제 요청이 차단된 시점을 구분한다. 강한 회수가 필요하면 대상 서비스에서 강제할 경로와 장애 시 정책을 정의한다.

| ID | 실습 과제 | 통과 기준 |
|---|---|---|
| F01 | 자격 증명 누락과 검증용 키 불일치를 시험한다. | 서로 다른 원인으로 401이 나오며 민감 정보가 노출되지 않는다. |
| F02 | 발급자·대상·용도·클라이언트를 한 항목씩 바꾼다. | 네 조건이 각각 독립적으로 거절된다. |
| F03 | 만료와 유효 시작 전을 비교한다. | 토큰의 시간과 계정 상태를 구분한다. |
| F04 | 같은 경로에서 인증 오류와 범위 부족을 구분한다. | 401과 403의 원인과 클라이언트 처리 방식이 다르다. |
| F05 | 테스트 전용 시계를 둔 검증기를 추가한다. | 경계 전·정각·후와 시계 오차를 기록한다. |
| F06 | 로컬 공개키 교체와 온라인 상태 조회를 비교한다. | 키 공존·캐시·중단 시 허용 범위, 장애와 회수 반영 지연이 근거와 함께 제시된다. |

## 10. 실습 G · API 범위와 현재 대여 권한을 함께 확인한다

### 10.1 허용 정책을 먼저 적는다

| 주체 | 요청 | 기능 범위 | 현재 업무 조건 | 결과 |
|---|---|---|---|---|
| u1 | A의 R1 조회 | 조회 | 활성 소속·본인 | 200, B17 |
| u1 | A의 R2 조회 | 조회 | 같은 지역·타인 | 404 |
| u1 | B의 R1 조회 | 조회 | 다른 지역 | 404 |
| u3 | B의 R1 조회 | 조회 | 활성 소속·본인 | 200, B93 |
| m1 | A의 R2 조회 | 조회 | 활성 지역 관리자 | 200 |
| m1 | B의 R1 조회 | 조회 | 담당 지역 밖 | 404 |
| m1 | A의 R1 반납 요청 | 반납 | 관리자는 본인 대여자가 아님 | 404, 변경 없음 |
| u1 | A의 R1 반납 요청 | 조회만 | 본인 | 403, 변경 없음 |
| u1 | A의 R1 반납 요청 | 반납 | 활성 소속·본인 | 204, 대상 한 건 표시 |
| u1 | A의 R1 조회와 반납 요청 | 둘 다 | 소속 종료 | 모두 404, 변경 없음 |

권한 판단의 근거를 `검증된 주체 × 요청 기능 × 지역 × 대상 객체 × 현재 상태`로 적는다. 어느 하나라도 빠졌을 때 어떤 요청이 잘못 허용되거나 정상 이용자가 막힐지 반례를 만든다.

### 10.2 읽기와 변경의 실제 조건

**`src/test/java/study/Rentals.java`**

```java
package study;

import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

@Service
class Rentals {
    record View(String tenant, String rentalId, String bike, boolean requested) { }

    private final JdbcTemplate db;
    Rentals(JdbcTemplate db) { this.db = db; }

    private Jwt actor() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof Jwt jwt))
            throw new AccessDeniedException("validated access token required");
        return jwt;
    }

    @PreAuthorize("hasAuthority('SCOPE_rental.read')")
    public Optional<View> read(String tenant, String rental) {
        var who = actor();
        return db.query("""
                SELECT r.tenant,r.rental_id,r.bike,r.requested
                FROM rental r JOIN membership m ON m.tenant=r.tenant
                WHERE r.tenant=? AND r.rental_id=?
                  AND m.issuer=? AND m.subject_id=? AND m.active=TRUE
                  AND (m.app_role='MANAGER'
                    OR (m.app_role='RIDER' AND r.owner_issuer=m.issuer AND r.owner_id=m.subject_id))
                """, (rs,n) -> new View(rs.getString("tenant"), rs.getString("rental_id"),
                rs.getString("bike"), rs.getBoolean("requested")), tenant, rental,
                who.getClaimAsString("iss"), who.getSubject()).stream().findFirst();
    }

    @PreAuthorize("hasAuthority('SCOPE_rental.return')")
    public boolean requestReturn(String tenant, String rental) {
        var who = actor();
        String issuer = who.getClaimAsString("iss");
        return db.update("""
                UPDATE rental SET requested=TRUE
                WHERE tenant=? AND rental_id=? AND owner_issuer=? AND owner_id=?
                  AND EXISTS (SELECT 1 FROM membership m
                              WHERE m.tenant=rental.tenant AND m.active=TRUE
                                AND m.issuer=rental.owner_issuer
                                AND m.subject_id=rental.owner_id AND m.app_role='RIDER')
                """, tenant, rental, issuer, who.getSubject()) == 1;
    }
}
```

- `@PreAuthorize`는 프록시를 경유한 메서드 호출에서 기능 범위를 검사한다. `actor()`는 이 체인에서 인증된 JWT 주체를 전제로 한다. 일반 모의 사용자나 문자열 회원 번호로 그 출처를 대체하지 않는다.
- 조회에서는 검증한 발급자와 주체를 해당 지역의 활성 소속에 연결한다. 대여자 본인 또는 담당 관리자만 허용한다. 결과는 내부 소유자 정보 전체를 포함하지 않는 전용 응답이다.
- 변경에는 지역·대여 번호·소유자·활성 대여자 조건을 함께 둔다. 요청 본문에서 임의 사용자 번호를 받아 대여를 처리하지 않는다. 단일 UPDATE가 읽기 검사와 실제 변경을 분리한 경우의 틈을 줄여 준다.

이 SQL만으로 모든 권한 회수 경합이 해결됐다고 쓰지 않는다. 소속과 대여가 서로 다른 행이라면 DB가 보게 되는 시점과 트랜잭션 격리 방식이 중요하다. ‘소속 종료 커밋 뒤에는 어떤 과거 승인도 완료되면 안 된다’는 강한 요구에는 승인과 종료를 같은 일관성 경계에서 직렬화하거나 원천에서 버전과 권한을 조건부로 확인하는 대안을 검증한다.

`requested=TRUE`는 단순한 반납 요청 표시다. 응답 유실 뒤 재호출과 무관하게 장치 명령이나 지급이 한 번만 발생한다는 보장을 제공하지 않는다. 그 부분은 종합 프로젝트에서 별도 업무 키와 확인 상태를 추가한다.

### 10.3 거절 뒤 데이터도 확인한다

**`src/test/java/study/RentalTest.java`**

```java
package study;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static study.LabApp.ISSUER;

class RentalTest extends SecurityFixture {
    @Autowired Rentals service;

    String bearer(String sub, String scope) {
        return "Bearer " + access(sub,scope);
    }

    int changed() {
        return db.queryForObject("SELECT count(*) FROM rental WHERE requested=TRUE", Integer.class);
    }

    @Test
    void ownerReadsOnlyPublicFields() throws Exception {
        mvc.perform(get(A1).header("Authorization",bearer("u1", READ)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.bike").value("B17"))
                .andExpect(jsonPath("$.tenant").value("A"))
                .andExpect(jsonPath("$.rentalId").value("R1"))
                .andExpect(jsonPath("$.owner_id").doesNotExist())
                .andExpect(jsonPath("$.ownerId").doesNotExist());
    }

    @Test
    void outsideViewHasSameStatusAsAbsent() throws Exception {
        for (String path : new String[]{A2,B1,"/api/tenants/A/rentals/R9"}) {
            mvc.perform(get(path).header("Authorization",bearer("u1",READ)))
                    .andExpect(status().isNotFound()).andExpect(content().string(""));
        }
    }

    @Test
    void sameLocalIdResolvesInsideTenant() throws Exception {
        mvc.perform(get(B1).header("Authorization",bearer("u3", READ)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.bike").value("B93"));
    }

    @Test
    void localManagerCanReadButCannotReturn() throws Exception {
        var h = bearer("m1", READ + " " + WRITE);
        mvc.perform(get(A2).header("Authorization",h)).andExpect(status().isOk());
        mvc.perform(get(B1).header("Authorization",h)).andExpect(status().isNotFound());
        mvc.perform(post(A1 + REQUEST).header("Authorization",h)).andExpect(status().isNotFound());
        assertEquals(0,changed());
    }

    @Test
    void sameTokenAfterMembershipEnds() throws Exception {
        String h = bearer("u1",READ + " " + WRITE);
        mvc.perform(get(A1).header("Authorization",h)).andExpect(status().isOk());
        assertEquals(1, db.update("""
                UPDATE membership SET active=FALSE WHERE issuer=? AND subject_id='u1' AND tenant='A'
                """, ISSUER));
        mvc.perform(get(A1).header("Authorization",h)).andExpect(status().isNotFound());
        mvc.perform(post(A1+REQUEST).header("Authorization",h)).andExpect(status().isNotFound());
        assertEquals(0,changed());
    }

    @Test
    void readScopeAloneCannotRequestReturn() throws Exception {
        mvc.perform(post(A1+REQUEST).header("Authorization",bearer("u1",READ)))
                .andExpect(status().isForbidden());
        assertEquals(0,changed());
    }

    @Test
    void onlyOwnerCanRequestAndOnlyOneRowChanges() throws Exception {
        String h = bearer("u1",WRITE);
        for (String path : new String[]{A2,B1}) {
            mvc.perform(post(path+REQUEST).header("Authorization",h))
                    .andExpect(status().isNotFound());
        }
        assertEquals(0,changed());
        mvc.perform(post(A1+REQUEST).header("Authorization",h)).andExpect(status().isNoContent());
        assertEquals(1, changed());
        assertEquals(Boolean.TRUE,db.queryForObject("""
                SELECT requested FROM rental WHERE tenant='A' AND rental_id='R1'
                """, Boolean.class));
    }

    @Test
    @WithMockUser(authorities="SCOPE_rental.read")
    void directMethodWithoutWriteScopeIsDenied() {
        assertThrows(AccessDeniedException.class, () -> service.requestReturn("A","R1"));
        assertEquals(0,changed());
    }

    @Test
    @WithMockUser(authorities="SCOPE_rental.read")
    void mockPrincipalIsNotAValidatedJwt() {
        assertThrows(AccessDeniedException.class, () -> service.read("A","R1"));
    }
}
```

```bash
mvn -B -ntp -Dtest=RentalTest test
```

`sameTokenAfterMembershipEnds`에서 같은 문자열의 토큰을 다시 사용한다. 발급 이후 활성 소속을 종료하면 접근이 거절된다. 이것은 이 요청이 현재 DB를 조회한다는 증거다. 그 토큰을 받아들이는 모든 다른 시스템에서 동시 폐기됐다는 뜻은 아니다.

직접 서비스 호출 두 건에는 `@WithMockUser`를 사용한다. 하나는 변경 범위 부족을, 다른 하나는 유효한 JWT 주체가 없다는 사실을 확인한다. 서명 검증과 사용자 인증이 실제로 실행되는지 알고 싶다면 8~9절의 경로를 함께 봐야 한다.

| ID | 실습 과제 | 통과 기준 |
|---|---|---|
| G01 | 대여자 본인과 같은 지역의 타인을 비교한다. | 본인의 공개 필드만 반환하고 다른 건은 숨긴다. |
| G02 | 서로 다른 지역의 R1을 조회한다. | u1은 A의 B17, u3은 B의 B93에만 접근할 수 있다. |
| G03 | 지역 관리자의 범위와 동작을 바꾼다. | 담당 지역의 조회만 허용하고 대리 반납은 거절한다. |
| G04 | 토큰은 그대로 두고 소속을 종료한다. | 조회와 반납 요청을 모두 거절하고 변경 행은 0건이다. |
| G05 | 반납 권한 부족, 타인 건과 정상 요청을 차례로 확인한다. | 거절된 요청에서는 0건, 성공한 본인 요청에서만 A의 R1 표시가 바뀐다. |
| G06 | 직접 서비스 호출과 DB 권한 회수 경합을 따로 시험한다. | 메서드 인가 효과와 별개로 동시 변경의 선후·효력 시각·격리 수준을 확인한다. |

## 11. 실습 H · 갱신과 로그아웃의 효과를 나눠 본다

### 11.1 로그인 한 번으로 생기는 여러 상태

| 상태 | 확인하는 곳 | 종료가 필요할 때 | 그대로 남을 수 있는 것 |
|---|---|---|---|
| 앱 로그인 화면과 저장값 | 모바일·브라우저 | 해당 기기에서 정리 | 서버가 가진 세션과 이미 발급한 토큰 |
| 포털 세션 | 세션 저장소 | 무효화, 쿠키 정리 | 다른 기기 세션, API 토큰 |
| 외부 로그인 제공자의 세션 | 해당 제공자 | 지원하는 로그아웃 계약과 별도 처리 | 우리 서비스의 가입 정보와 별도 세션 |
| 갱신 권한 | 인가 서버 | 특정 기기 계열 또는 승인 범위에 맞게 종료 | 이미 발급된 액세스 토큰 |
| API 자격 | 자원 서버 | 만료·폐기 상태·현재 권한을 적용 | 이미 연결된 스트림과 진행 중인 업무 |
| 실시간 연결 | 연결을 소유한 서버 | 송신 차단, 재확인 또는 연결 종료 | 재접속할 수 있는 다른 자격과 기기 |
| 외부 계정 연결 | 계정 소유 서비스 | 별도 재확인과 연결 해제 | 과거 업무 기록, 다른 로그인 수단 |

서비스 탈퇴, 외부 계정 연결 해제, 이 기기 로그아웃과 전 기기 로그아웃은 요구하는 종료 범위가 다르다. 각 버튼의 사용자 설명, 성공 조건, 실패 후 확인 경로를 따로 작성한다.

### 11.2 엄격한 회전 정책의 비용

아래 프로그램은 실제 리프레시 토큰을 발행하지 않는다. `P0`과 `T0`은 두 기기의 가상 상태 행 이름이다. 원리만 재현하기 위해 SQLite 파일에서 계열별 현재 행과 과거 사용 여부를 보존한다. 8절의 인가 서버와 연결된 구현이 아니다.

```mermaid
stateDiagram-v2
    [*] --> Active
    Active --> Active : 현재 행 소비와 후속 행 생성
    Active --> Active : 저장 실패 시 전체 롤백
    Active --> Closed : 과거 행 재사용 감지
    Active --> Closed : 해당 기기 종료
    Closed --> Closed : 이후 갱신 거절
```

**`rotation.py`**

```python
"""State transitions only. Labels are row identifiers, not credentials."""
import sqlite3
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from tempfile import TemporaryDirectory
from threading import Barrier


def require(value):
    if not value:
        raise AssertionError("refresh invariant")


def start(file):
    db = sqlite3.connect(file)
    db.executescript("""
        CREATE TABLE family (id TEXT PRIMARY KEY, closed INT NOT NULL);
        CREATE TABLE marker (label TEXT PRIMARY KEY, fid TEXT NOT NULL, used INT NOT NULL);
        CREATE UNIQUE INDEX one_live ON marker(fid) WHERE used=0;
        INSERT INTO family VALUES('phone',0),('tablet',0);
        INSERT INTO marker VALUES('P0','phone',0),('T0','tablet',0);
    """)
    db.close()


def rotate(file, old, candidate, gate=None):
    db = sqlite3.connect(file, timeout=5, isolation_level=None)
    try:
        if gate:
            gate.wait(timeout=5)
        db.execute("BEGIN IMMEDIATE")
        row = db.execute("""
            SELECT fid,used,closed FROM marker JOIN family ON fid=id WHERE label=?
        """, (old,)).fetchone()
        if not row or row[2]:
            result = "DENIED"
        elif row[1]:
            db.execute("UPDATE family SET closed=1 WHERE id=?", (row[0],))
            result = "REUSE_CLOSED"
        else:
            db.execute("UPDATE marker SET used=1 WHERE label=?", (old,))
            db.execute("INSERT INTO marker VALUES(?,?,0)", (candidate,row[0]))
            result = "ROTATED"
        db.commit()
        return result
    except Exception:
        db.rollback()
        raise
    finally:
        db.close()


def live(file, family):
    db = sqlite3.connect(file)
    try:
        return db.execute("""
            SELECT count(*) FROM marker JOIN family ON fid=id
            WHERE fid=? AND used=0 AND closed=0
        """, (family,)).fetchone()[0]
    finally:
        db.close()


with TemporaryDirectory() as folder:
    file = Path(folder) / "lost.db"
    start(file)
    require(rotate(file,"P0","P1") == "ROTATED")
    require(live(file,"phone") == 1)
    require(rotate(file,"P0","P2") == "REUSE_CLOSED")
    require(rotate(file,"P1","P3") == "DENIED")
    require(rotate(file,"T0","T1") == "ROTATED")
    print("lost response: phone=closed tablet=active")

    file = Path(folder) / "race.db"
    start(file)
    gate = Barrier(2)
    with ThreadPoolExecutor(max_workers=2) as pool:
        jobs = [pool.submit(rotate,file,"P0",label,gate) for label in ("P1","P2")]
        results = sorted(job.result(timeout=10) for job in jobs)
    require(results == ["REUSE_CLOSED", "ROTATED"])
    require(live(file,"phone") == 0 and live(file,"tablet") == 1)
    print("race: rotated=1 reuse=1 usable_phone_successors=0")

    file = Path(folder) / "rollback.db"
    start(file)
    try:
        rotate(file,"P0","T0")
    except sqlite3.IntegrityError:
        require(rotate(file,"P0","P1") == "ROTATED")
        print("failed insert: initial marker usable after rollback")
    else:
        raise AssertionError("expected duplicate label")
```

```bash
python3 rotation.py
```

```text
lost response: phone=closed tablet=active
race: rotated=1 reuse=1 usable_phone_successors=0
failed insert: initial marker usable after rollback
```

첫 요청이 성공해 P1을 만들었지만 응답이 사라졌다고 가정한다. 사용자가 P0으로 다시 요청하면 서버는 정상 재시도와 별도의 재사용을 확정적으로 구분하기 어렵다. 위 정책은 해당 계열을 종료한다. P1의 행이 DB에 남아 있어도 닫힌 계열이라 사용할 수 없다. 태블릿 계열은 유지한다.

두 작업이 동시에 P0을 갱신해도 한 번만 새 행이 만들어진다. 이 정책에서 **성공 응답 한 건과 최종 사용 가능한 후속 행 0건**은 동시에 참일 수 있다. SQLite의 쓰기 직렬화에 의존한 실험이다. 여러 인스턴스나 Redis, 다른 DB에서도 같은 상황을 보장하려면 같은 원자성 조건과 실패 시 복구를 각각 검증해야 한다.

실제 운영의 공개 클라이언트가 갱신 토큰을 받는다면 RFC 9700의 송신자 제한 또는 회전 요구를 확인한다. 실제 자격 증명의 안전한 보관과 폐기, 계열 식별, 클라이언트 결합, 수명·비활성 정책과 보존 기간을 별도 설계한다. 이 실습의 강한 종료 정책이 유일한 구현이라고 단정하지 않는다.

### 11.3 앱과 서버가 나눠 할 일

- 앱의 동시 요청이 같은 갱신을 기다리도록 하고, 새 자격을 저장할 때 세대가 뒤로 돌아가지 않게 한다. 재인증이 확정되면 대기를 종료한다.
- 서버는 계열 상태 확인, 기존 값 소비, 후속 기록 생성을 일관되게 처리한다. 응답을 내보내기 전에 실제 커밋 결과를 확인한다.
- 401을 받았다는 이유만으로 모든 요청을 재전송하지 않는다. 갱신 가능한 오류인지 구분하고 횟수를 제한한다. 결과 미확정인 반납 요청은 상태 조회와 업무 식별자가 필요하다.
- 403이나 404를 갱신 반복으로 해결하지 않는다. API의 거절 이유와 사용자에게 허용된 후속 동작을 확인한다.

| ID | 실습 과제 | 통과 기준 |
|---|---|---|
| H01 | 앱·세션·토큰·연결 상태를 각각 나열한다. | 기기 로그아웃과 전 기기 종료의 대상이 분명하다. |
| H02 | 갱신 후 응답이 유실된 경우를 재현한다. | 닫힌 계열의 후속 행은 사용할 수 없고 다른 기기는 유지된다. |
| H03 | 두 연결에서 같은 행의 전환을 시도한다. | 전환 한 번, 재사용 처리 한 번, 해당 계열 활성 후속 행 0건을 확인한다. |
| H04 | 후속 기록 삽입 실패를 발생시킨다. | 기존 행 소비도 롤백되며 재시도가 정상 처리된다. |
| H05 | 여러 화면이 동시에 갱신을 요청하는 클라이언트 모델을 추가한다. | 한 번의 갱신 결과를 공유하고 무한 대기·무한 재시도가 없다. |
| H06 | 이 기기와 전 기기 로그아웃을 별도로 실행한다. | 세션·갱신·액세스·구독별 반영 시점과 남은 접근을 기록한다. |

## 12. 실습 I · WebSocket 연결 중에도 권한은 바뀐다

### 12.1 시간에 따라 달라지는 권한

u1은 휴대전화와 태블릿에서 A 지역 정보를 구독한다. 휴대전화의 자격은 실험 시각 60초에 만료된다. 현재 소속과 기기별 세션 상태를 확인하고, 지역 권한을 잃으면 해당 구독을 제거한다. 다시 권한을 얻었다고 구독이 자동 복구되지는 않는다. 아래는 그 정책을 **논리 시계로 검증하는 모델**이다.

**`channel.py`**

```python
"""Logical time in seconds. All grants in this model have been authenticated upstream."""
from dataclasses import dataclass


@dataclass(frozen=True)
class Grant:
    device: str
    uid: str
    expires: int


class Channel:
    def __init__(self, grant, now):
        if not allowed(grant, now):
            raise PermissionError("no active session")
        self.grant = grant
        self.topics = set()
        self.closed = False

    def check(self, now):
        if self.closed or not allowed(self.grant, now):
            self.topics.clear()
            self.closed = True
            return False
        return True

    def subscribe(self, now, region):
        if not self.check(now) or (self.grant.uid, region) not in regions:
            return False
        self.topics.add(region)
        return True

    def send(self, now, region):
        if not self.check(now):
            return "CLOSED"
        if (self.grant.uid, region) not in regions:
            self.topics.discard(region)
        return "DELIVER" if region in self.topics else "DENY"


def allowed(grant, now):
    return now < grant.expires and (grant.uid, grant.device) in sessions


def check(result, expected):
    if result != expected:
        raise AssertionError("unexpected authorization decision")


sessions = {("u1","phone"),("u1","tablet")}
regions = {("u1","A")}
phone = Channel(Grant("phone","u1",60),0)
tablet = Channel(Grant("tablet","u1",90),0)
check(phone.subscribe(1,"A"), True)
check(phone.subscribe(1,"B"), False)
check(phone.send(2,"A"), "DELIVER")
check(phone.send(2,"B"), "DENY")
regions.clear()
check(phone.send(3,"A"), "DENY")
regions.add(("u1","A"))
check(phone.send(4,"A"), "DENY")
check(phone.subscribe(5,"A"), True)
check(phone.send(59,"A"), "DELIVER")
check(phone.send(60,"A"), "CLOSED")
check(phone.send(61,"A"), "CLOSED")
print("subscription: A allowed B denied, removal drops A")
print("expiration: t59 deliver t60 closed")

again = Channel(Grant("phone","u1",120),62)
check(again.subscribe(63,"A"), True)
check(tablet.subscribe(63,"A"), True)
sessions.remove(("u1","phone"))
check(again.send(64,"A"), "CLOSED")
check(tablet.send(64,"A"), "DELIVER")
sessions.clear()
check(tablet.send(65,"A"), "CLOSED")
print("logout: phone only, then all devices closed")
```

```bash
python3 channel.py
```

```text
subscription: A allowed B denied, removal drops A
expiration: t59 deliver t60 closed
logout: phone only, then all devices closed
```

| 시각 | 사건 | 시스템이 확인할 사실 |
|---|---|---|
| 1~2초 | A 구독 허용, B 구독 거절 | 연결 인증 외에 구독 대상별 인가를 확인한다. |
| 3~5초 | A 소속 해제 후 다시 등록 | 기존 구독을 제거하고 명시적으로 다시 구독하기 전에는 보내지 않는다. |
| 59~61초 | 휴대전화 자격 만료 | 59초에 전달하고 60초부터 거절한다. 기존 연결을 되살리지 않는다. |
| 62~64초 | 새 자격으로 다시 연결한 뒤 휴대전화만 종료 | 전화 연결은 닫히고 태블릿의 접근은 유지된다. |
| 65초 | 모든 기기 상태 종료 | 태블릿도 다음 확인에서 닫힌다. |

이 모형은 다음 동작을 검사하는 시점에 `closed`를 바꾼다. 만료되는 순간 실제 서버가 네트워크 연결을 닫았다고 보고하지 않는다. 별도의 타이머가 없다면 조용한 소켓은 남아 있을 수 있다. 운영 설계에서는 만료 예약, 정책 변경 통지, 다음 송신의 권한 확인, 연결 정리와 재접속을 나눠 검증한다.

### 12.2 Spring과 실제 연결로 확장할 질문

1. 핸드셰이크에서 누구를 인증하고 브라우저의 Origin과 쿠키를 어떻게 처리하는가? 새 연결이 성립할 때 이전 자격을 재사용할 수 있는가?
2. 사용하는 WebSocket·STOMP 라이브러리가 연 연결에서 인증을 어떻게 유지하는가? CONNECT, SUBSCRIBE, SEND와 서버의 실제 발송이 각각 어느 구성요소에서 통제되는가?
3. 구독 경로에 적힌 지역과 서버가 확인한 사용자 지역을 대조하는가? 권한이 끝난 이후 대기 큐의 민감 메시지는 어떻게 처리하는가?
4. 1분마다 재확인한다면 그 사이에 회수된 권한은 얼마나 남을 수 있는가? 이벤트 유실, 서버 재시작과 지연을 포함해야 실제 상한을 말할 수 있다.
5. SSE와 푸시도 같은 정책으로 처리할 수 있는가? 알림을 눌렀을 때 최신 권한으로 원본을 재조회하도록 설계한다. 잠금 화면에 민감한 이동 내역이나 토큰을 담지 않는다.

Spring의 메시지 보안에서 수신 채널 정책을 설정했다는 이유로 모든 송신 경로가 자동 보호된다고 결론 내리지 않는다. 구독 시점과 실제 전송 시점의 권한이 달라질 수 있는 사례를 필수로 확인한다.

| ID | 실습 과제 | 통과 기준 |
|---|---|---|
| I01 | 인증된 연결에서 A·B 구독을 비교한다. | A 허용, B 거절과 송신 차단을 따로 확인한다. |
| I02 | 구독 후 소속을 해제하고 복구한다. | 구독이 제거되고 다시 요청하기 전에는 발송되지 않는다. |
| I03 | 59·60·61초에 상태를 확인한다. | 만료 경계에서 결과가 바뀌고 종료된 연결은 닫힌 상태를 유지한다. |
| I04 | 휴대전화 한 대만 로그아웃한다. | 해당 연결 차단과 다른 기기 유지가 확인된다. |
| I05 | 전 기기 로그아웃을 적용한다. | 모든 기기의 다음 인가가 거절된다. 실제 연결 종료 시각과 구분한다. |
| I06 | 로컬 WebSocket 예제를 구현해 별도로 검증한다. | 핸드셰이크·구독·송신·만료·연결 정리와 재연결을 실제로 관찰한다. |

## 13. 실습 J · 브라우저와 내부 서비스가 신뢰할 수 있는 범위

### 13.1 같은 로그인 기능의 세 가지 배치

| 선택 | 브라우저·기기에 남기는 상태 | 서버가 책임질 부분 | 선택을 재검토할 조건 |
|---|---|---|---|
| 서버 측 세션 | 보호된 세션 쿠키 | 세션 저장·회수, CSRF, 인증 강도와 권한 판단 | 서버 간 세션 공유, 다른 채널과 연동이 복잡해진다. |
| BFF, 프런트엔드 전용 백엔드 | BFF에 보내는 세션 쿠키를 쓰는 안 | 토큰 교환과 안전한 보관, 대상 API 제한, 세션 보호, CSRF와 대리 요청 통제 | 운영할 서버가 추가되고 사용자 요청마다 중계 비용이 생긴다. |
| 네이티브 앱 | OS 기능을 고려해 보호한 최소한의 자격과 앱 세션 | 공개 클라이언트 등록, PKCE와 리다이렉트, 기기별 갱신·로그아웃 | 분실 기기, 앱 재설치, 여러 기기와 토큰 회수 요구가 강하다. |

직접 API에 접근하는 SPA도 별도 대안으로 분석한다. 자바스크립트가 읽을 수 있는 저장소, 메모리의 수명, 스크립트의 요청 수행 권한, BFF와의 운영 차이를 비교한다. ‘JWT를 썼다’는 한 문장으로 저장 방식과 CSRF 보호를 결정하지 않는다. SSR과 CSR은 렌더링 결정이고, 자격 증명이 머무는 위치는 별도로 그린다.

### 13.2 게이트웨이와 대여 서비스의 책임

```mermaid
flowchart TD
    A["시민 앱"] --> G["게이트웨이"]
    G --> V{"외부 자격 유효?"}
    V -->|아니요| X["거절"]
    V -->|예| S["인증된 내부 호출"]
    S --> R["대여 서비스"]
    R --> P{"대상·지역·객체 권한 확인"}
    P -->|불충분| X
    P -->|허용| D["조건부 업무 처리"]
    D --> Q["승인 기록"]
    D --> E["후속 작업 기록"]
```

- 외부 요청의 `X-User-Id` 문자열을 독립된 인증 근거로 삼지 않는다. 중계 경계에서 신뢰하지 않는 입력을 제외하고 검증된 주체를 바탕으로 내부 전달 정보를 구성한다.
- 내부 API가 신뢰할 발신자와 대상, 위임한 사용자, 인증 방식과 직접 접근 경로를 명시한다. 네트워크 격리·서비스 인증·사용자 권한 확인의 책임을 각각 나눈다.
- 서비스 간 호출에 원래 사용자 토큰을 전달할 경우 수신 서비스가 적법한 대상인지 확인한다. 필요하면 대상이 제한된 자격으로 교환하거나 업무 위임 계약을 따로 설계한다.
- 서비스 계정은 명시된 자체 권한으로만 행동한다. 배치가 시민을 대신할 수 있는지, 관리자 위임의 근거·유효 기간·행위자와 대상 기록을 어디에 남길지 결정한다.
- 장치가 등록된 잠금장치라는 근거와 사용자가 해당 대여를 승인받았다는 근거를 섞지 않는다. 모의 장치에서 이미 처리한 명령 ID와 뒤늦은 확인을 구분한다.

### 13.3 캐시와 이벤트를 믿어도 되는 시점

| 업무 | 선택할 수 있는 경로 | 반드시 추가할 판단 |
|---|---|---|
| 공개 지도와 이용 가능 대수 | 로컬 캐시나 Redis | 허용할 오래된 값, 마지막 관측 시각, 비공개 데이터 제외 |
| 대여 확정·이용권 승인 | 권한 있는 원천 모듈의 조건부 판단, 동기 API 가능 | 단순 사전 조회 후 상태가 바뀌는 경합, 제한 시간, 실패 시 보류와 확인 절차 |
| 지자체 상태 변경 후 계정·캐시 반영 | 이벤트 발행, 소비와 대사 | 이벤트 지연·누락·중복·역전, 처리 위치, 다시 읽을 원천 |
| 기존 대여의 안전한 반납 | 반납 접수와 증거 확인을 별도 설계 | 신규 대여 차단과 기존 이용 종료의 정책을 나눈다. 인증·증거 확인 없이 임의 종료하지 않는다. |

Redis·Feign·Kafka라는 기술 이름만으로 최신성이나 최종 권한을 보장하지 않는다. 원천이 맞는지, 같은 시점에 확인과 변경을 결합할 수 있는지, 다음 요청에서 상태를 다시 평가하는지 먼저 검토한다.

**계산 문제**. 권한 정보의 캐시 수명은 60초이고 갱신된 지 10초 후 소속이 끝났다. 제거 이벤트가 유실되고, 만료 전 읽기가 수명을 늘리지 않고, 만료 즉시 최신 원천에서 다시 확인하며, 두 번째 캐시가 없다고 가정한다. 이 단일 캐시가 남길 수 있는 오래된 판단 구간은 최대 50초다. 이때 액세스 토큰이 5분 남아 있어도 해당 캐시의 50초를 무조건 더하지 않는다. 실제 승인에 쓰이는 검사들의 관계를 따라간다. 만료가 연장되거나 장애 중 이전 값을 계속 사용하면 50초를 상한으로 볼 수 없다.

| ID | 실습 과제 | 통과 기준 |
|---|---|---|
| J01 | 서버 세션·BFF·SPA·네이티브 앱을 같은 요구로 비교한다. | 브라우저와 서버의 자격 보유 위치, 전송 조건과 종료 책임을 그린다. |
| J02 | 게이트웨이와 대여 API의 신뢰 계약을 쓴다. | 발신자·대상·위임 사용자와 객체 접근을 각자 확인할 수 있다. |
| J03 | 사용자 위임과 서비스 계정 호출을 비교한다. | 배치가 사용자 권한을 임의 상속하지 않으며 위임 범위와 책임이 명시된다. |
| J04 | 캐시와 상태 변경 통지가 있는 사례를 계산한다. | 단일 캐시에서 50초가 나오는 전제와 상한이 깨지는 예를 설명한다. |
| J05 | 지자체 중지 시 신규 대여와 기존 반납을 나눈다. | 승인 억제와 안전한 접수·확인 절차를 구별한다. |
| J06 | 등록된 모의 장치와 사용자 요청의 검증을 분리한다. | 사용자·장치·명령별 근거, 유효 시간과 중복·미확정 처리 결과가 있다. |

## 14. 실습 K · 비밀값을 남기지 않고 권한 오류를 조사한다

### 14.1 로그의 용도를 분리한다

| 기록 | 주된 질문 | 설계 기준 |
|---|---|---|
| 운영 로그 | 어느 요청 단계에서 거절됐는가? | 고정된 동작명·분류·상태와 추적 식별자. 원본 요청 전체를 남기지 않는다. |
| 보안 감사 | 누가 어떤 권한으로 무엇을 변경했는가? | 접근 통제된 별도 저장소, 최소한의 행위자·대상 참조, 결정 근거·시각·변경 이력 |
| 지표 | 특정 실패 유형이나 지연이 증가했는가? | 낮은 종류 수의 라벨, 분모·기간·표본 수, 민감 정보 제외 |
| 추적 | 게이트웨이·대여·지자체 확인 중 어디에서 멈췄는가? | 제한된 문맥 전파와 허용된 속성. 추적 ID는 권한 근거가 아니다. |

유출되면 곤란한 값을 사후에 지우는 방법에만 의존하지 않는다. 동작 코드와 결과처럼 허용할 필드를 먼저 정하고, URL 쿼리·콜백·쿠키·인증 헤더·원문 토큰·비밀번호·CI·DI·연락처·상세 위치가 접근 로그나 오류 보고 도구에 별도로 들어가는지도 검토한다.

**`audit.py`**

```python
"""A narrow operational decision log. No raw HTTP or user-supplied identifiers."""
import json
from uuid import uuid4

ACTIONS = {"RENTAL_READ","RETURN_REQUEST"}
STATUS = {"ALLOWED": {200,204}, "UNAUTHENTICATED": {401},
          "INSUFFICIENT_SCOPE": {403}, "NOT_VISIBLE": {404}}


def decision(action, result, status):
    if action not in ACTIONS or status not in STATUS.get(result, set()):
        raise ValueError("unapproved event")
    if result == "ALLOWED" and status != (200 if action == "RENTAL_READ" else 204):
        raise ValueError("action mismatch")
    return json.dumps({"trace": uuid4().hex, "action": action,
                       "result": result, "status": status}, sort_keys=True)


def require(value):
    if not value:
        raise AssertionError("invalid audit record")


incoming = {"Authorization":"CANARY_A","Cookie":"CANARY_B",
            "identity":"CANARY_C","location":"CANARY_D"}
for action, result, status in [
    ("RENTAL_READ","ALLOWED",200),
    ("RETURN_REQUEST","ALLOWED",204),
    ("RENTAL_READ","UNAUTHENTICATED",401),
    ("RETURN_REQUEST","INSUFFICIENT_SCOPE",403),
    ("RENTAL_READ","NOT_VISIBLE",404)
]:
    record = decision(action,result,status)
    require(set(json.loads(record)) == {"trace","action","result","status"})
    require(all(value not in record for value in incoming.values()))
rejected = 0
for args in [("CANARY_A","ALLOWED",200), ("RENTAL_READ","CANARY_B",404),
             ("RENTAL_READ","ALLOWED",204), ("RETURN_REQUEST","NOT_VISIBLE",200)]:
    try:
        decision(*args)
    except ValueError:
        rejected += 1
require(rejected == 4)
print("decision events=5 fields=4 invalid combinations rejected=4")
```

```bash
python3 audit.py
```

```text
decision events=5 fields=4 invalid combinations rejected=4
```

이 코드는 운영 로그 함수를 호출할 때 받을 수 있는 값과 조합을 한정한다. 예제의 추적 번호는 함수 안에서 생성한다. 실제 요청 사이에서 전달되고 검증되는 추적 문맥은 별도 구현이다. 네 개의 표식이 예제 출력에 없다는 사실만으로 다른 로거, 프록시, 수집기와 백업까지 검증했다고 쓰지 않는다. 합성 표식만 사용해 전체 로컬 경로를 따로 검사한다.

### 14.2 운영자가 바로 쓰는 증상별 안내서

| 증상 | 먼저 확인할 것 | 피해야 할 결론 |
|---|---|---|
| 배포 뒤 여러 API에서 401 증가 | 발급자·대상·키 버전, 서버 시각, 메타데이터와 검증 설정 변경 | 전체 사용자 비밀번호 문제로 단정한다. |
| 포털 변경 요청만 403 | 세션 유지, 로그인 전후 CSRF 값, 전달 위치와 필터 체인 | 모든 경로의 CSRF 보호를 해제한다. |
| 일부 지역의 조회만 404 증가 | 지역별 소속 반영, 키 범위, 배포 변경과 실제 데이터 상태 | 응답만 보고 실제 미존재로 확정한다. |
| 재로그인이 반복됨 | 다중 화면 갱신, 정상 응답 유실, 기기별 회전 정책, 시간과 저장 실패 | 모든 401을 반복 갱신한다. |
| 로그아웃 뒤 알림 수신 | 연결 종료 통지, 발송 큐, 기기 등록 해제, 전송 시각과 표시 시각 | 기존 액세스 토큰만 폐기하면 모든 알림이 멈춘다고 가정한다. |

각 상황별로 영향 범위와 첫 관찰 시각, 읽기 전용 확인, 일시적 제한, 확인된 원인, 복구 후 재검증과 개선 담당을 남긴다. 키 손상 의심 시 정상 교체와 긴급 대응을 구분하고, 노출된 원문을 장애 보고서에 복사하지 않는다. 운영 작업은 전부 모의 사례로 다룬다.

### 14.3 비밀번호·MFA·복구의 운영 기준

1. 비밀번호는 프레임워크의 적절한 적응형 저장 방식과 검토한 파라미터를 사용한다. 처리 비용은 대상 환경의 지연과 동시 로그인 용량을 함께 재고, 기존 저장값의 단계적 이전을 설계한다.
2. 길이, 흔한 비밀번호 차단, 실패 시도 제한, 비밀번호 관리자 사용성, 복구 경로를 함께 검토한다. 특정 조직·관할의 요구와 NIST의 적용 범위를 표시한다. 권고를 임의의 국내 의무로 바꾸지 않는다.
3. MFA는 서로 다른 요소, 피싱 저항성, 등록과 복구 신뢰 수준을 살핀다. 비밀번호 두 개를 별도 인증 요소 두 가지로 세지 않는다. 인증 수단 교체와 고권한 작업은 최근 인증 근거와 사용자 알림을 함께 설계한다.
4. 계정 복구는 일회성, 짧고 정책에 맞는 유효 범위, 성공 후 무효화, 다른 기기 세션과 갱신 권한 정리까지 시험한다. 실패 응답으로 가입 여부가 과도하게 알려지지 않도록 검토한다.
5. 패스키는 등록과 인증을 구분하고 RP ID, 허용 출처, 서버가 생성한 요청과 응답의 연결, 사용자 확인 정책과 복구 수단을 검증된 구현으로 다룬다. 장치 내부의 생체 확인과 서버가 받는 결과의 차이를 설명한다.

| ID | 실습 과제 | 통과 기준 |
|---|---|---|
| K01 | 예제 로그 다섯 건과 부적합한 입력 네 개를 확인한다. | 허용한 필드 네 개만 있고 잘못된 입력이 거부된다. |
| K02 | 합성 민감값을 사용한 로컬 로그 점검을 추가한다. | 앱·테스트·프록시·오류 수집 경로의 확인 범위가 명시된다. |
| K03 | 비밀번호 저장 방식의 이전을 설계한다. | 도구와 버전, 비용 측정, 이전 가능한 로그인 조건과 실패 시 복구가 있다. |
| K04 | MFA 기기 교체와 계정 복구를 시뮬레이션한다. | 본인 재확인, 중복 복구 방지, 기존 인증 수단 조치와 알림을 검증한다. |
| K05 | 401·403·404 급증을 각각 모의한다. | 지표 분모와 구간, 실제 원인, 안전한 복구·중단 기준이 구별된다. |
| K06 | 비밀값 노출 의심과 인증 의존성 장애를 따로 연습한다. | 제한, 교체, 재로그인, 업무 대사와 재개 조건을 근거로 판단한다. |

## 15. 실습 L · 돌멩이 서비스 인증·인가 통합 프로젝트

### 15.1 프로젝트의 완성 형태

기준 예제를 별도 사본으로 확장한다. 인증 서버와 자원 서버의 논리 경계를 유지하고 검증 단계에서 서로 다른 로컬 프로세스로도 실행한다. 실제 사용자나 지자체의 계정, 실서비스 API, 물리적 잠금장치와 금전 거래는 사용하지 않는다.

| 단계 | 실제로 제작할 것 | 다음 단계에 필요한 증거 |
|---|---|---|
| 1. 계정과 범위 | 내부 회원과 외부 연결, 기기, 지역 소속, 역할, 위임·만료 데이터 | 소유권·허용 범위와 변경 책임이 명확하다. |
| 2. 로그인 | 로컬 OIDC 클라이언트, 인가 서버, 세션과 별도 대여 API | 인가 코드 교환, 클라이언트 로그인 결과 확인, 대상 API 권한 검증이 연결된다. |
| 3. 업무 적용 | 지도·대여·반납·보상·기사·관리자별 접근 정책 | 정상·거절 쌍과 응답 필드, DB·발송 작업의 부작용 검사가 있다. |
| 4. 회수와 운영 | 기기별 갱신, 소속 종료, 실시간 연결과 민감 작업 재인증 | 종료 요청부터 마지막 허용과 첫 거절까지 근거를 남긴다. |
| 5. 장애 훈련 | 인가 서버 지연, 캐시 불일치, 장치 확인 유실, 기존 세션 처리 | 운영 절차에 따라 안전한 축소와 재개를 검증한다. |

### 15.2 최소 권한 행렬

아래는 첫 가설이다. 팀이 승인한 실제 정책으로 소개하지 않는다. 미정은 허용과 구분한다. 역할만으로 접근이 결정되지 않도록 현재 소속, 할당, 대상 자원과 유효 시간도 확인한다.

| 동작 | 시민 | 배송·재배치 기사 | 지역 관리자 | 플랫폼 운영자 |
|---|---|---|---|---|
| 공개 지도 | 공개 정보 | 공개 정보 | 공개 정보 | 공개 정보 |
| 내 대여와 반납 요청 | 활성 소속·본인 | 업무 역할만으로 불가 | 대리 요청 불가 | 대리 요청 불가 |
| 재배치 업무 조회와 변경 | 불가 | 현재 배정된 건 | 담당 지역의 배정 관리 | 운영 역할만으로 불가 |
| 다른 시민의 대여 조사 | 불가 | 불가 | 담당 지역·허용된 필드·업무 근거 | 승인한 한시 위임 범위 |
| 보상 내역 | 본인 공개 내역 | 불가 | 담당 지역의 허용 범위 | 승인한 조사 목적만 |
| 권한 변경·지급 정정 | 불가 | 불가 | 별도 요청 절차 | 분리된 승인·최근 재인증·감사 기록 |

한 사람이 여러 역할을 갖는다면 현재 업무 모드와 행사 권한을 명시한다. 권한 결합·상충 규칙, 상위 운영자의 접근 범위와 기한, 자기 권한 상승과 자기 요청 승인 방지 조건을 설계한다.

### 15.3 사용자 관점에서 세 가지 사건을 끝까지 추적한다

**사건 1 · 로그인은 됐는데 대여가 거절된다.** 최근 지도에서는 A의 B17이 이용 가능으로 보인다. 판정 직전에 A의 신규 대여가 정지됐다. 로그인, 앱에 표시된 정보, 원천 상태와 대여 확보를 따로 확인한다. 대여 확정 전 정지와 확정 직후 정지를 비교하고 기존 대여의 반납을 안전하게 접수할 별도 경로를 제시한다.

**사건 2 · 휴대전화를 분실했다.** 다른 기기에서 본인을 재확인한 뒤 전화의 세션과 갱신 계열만 종료한다. 기존 액세스 자격, 연결, 구독, 푸시 등록이 실제로 언제 차단되는지 기록한다. 다음으로 전 기기 종료를 요청한다. 외부 제공자의 로그인 세션과 서비스 계정의 연결 관계는 별도 표에 표시한다.

**사건 3 · 본인인증과 계정 가입이 엇갈렸다.** 외부 계정 로그인은 성공했지만 이미 연결된 내부 계정이 있다. 이름이나 이메일만으로 자동 병합하지 않는다. 기존 계정 통제권 확인과 새 외부 계정 검증, 연결 동의, 고유 제약과 취소를 거친다. 두 지역의 로컬 ID가 같다는 이유로 마일리지 지갑을 합치지 않는다.

### 15.4 통합 인수 시험

| 조건 | 기대 결과 | 확인해야 할 증거 |
|---|---|---|
| 등록한 앱의 정상 로그인 | 인가 코드 교환 후 로그인·조회 가능 | 실제 콜백과 거래 대조, 토큰 용도, API 대상 |
| 사용자가 로그인 취소 | 앱은 인증 미완료 상태 | 세션·연결·지급 등 불필요한 기록이 생성되지 않는다. |
| 다른 API용 토큰 또는 ID 토큰 | 대여 API 거절 | 업무 데이터와 장치 명령 변화 없음 |
| 같은 지역의 다른 시민 | 비공개 정책 적용 | 단건뿐 아니라 목록·집계·검색·파일에서도 타인 데이터가 없다. |
| 다른 지역의 같은 R1 | 해당 지역 소속과 소유 관계로 판정 | 응답과 캐시 키, DB의 복합 식별자가 일치한다. |
| 지역 관리자의 대리 반납 | 거절 | 업무 상태 변화와 장치 명령 0건 |
| 세션 종료만 수행 | 세션 무효화 | 별도 액세스 자격이 남을 수 있음을 관찰한다. |
| 기기별·전 기기 회수 | 정의한 범위에만 적용 | 세션, 갱신, 액세스, 알림, 연결의 반영 시각을 각각 기록한다. |
| 유효 기간 안에 현재 소속 종료 | 업무 권한 제거 | 기존 JWT의 서명 검증과 지역 인가 실패를 구분한다. |
| 갱신 응답 유실과 두 화면의 동시 요청 | 정책에 따라 재확인하거나 단일 갱신 결과 공유 | 한 계열에 서로 다른 유효 후속 권한이 남지 않는다. |
| 반환 요청 후 장치 확인 유실 | 확정·실패·결과 미확정을 구분 | 기존 요청과 업무 키로 재조회하고 장치·금액을 임의 확정하지 않는다. |
| 권한 변경 이벤트 지연 | 정한 최대 지연과 비교 | 캐시 수명, 원천 재확인과 민감 작업 거절의 실제 근거 |
| 인증 인프라 장애 | 기능별 보류 또는 제한 | 인증·권한 검사를 생략하지 않고 보호한 상태로 재개한다. |
| 계정 복구와 비밀값 교체 | 기존 인증 수단별 종료·교체 | 폐기한 자격이 더 이상 통하지 않으며 기록에 민감한 원문이 없음을 확인한다. |

### 15.5 설계 결정 예시 · ADR-010

**결정할 질문**은 “JWT가 아직 유효한 동안에도 소속이 끝난 사용자의 대여 변경을 막을 수 있는가?”다.

- **전제**. 대여 변경은 지역 소속의 영향을 받는다. 시각과 허용 지연은 업무 담당자가 정해야 한다. 지도 표시와 변경 승인에 같은 최신성이 필요한지 검토한다.
- **제안**. 토큰을 검증한 자원 서버가 기능 범위를 확인하고, 대여 변경 경계에서 현재 유효한 소속과 소유권을 함께 확인한다. 소속 원천이 외부 모듈이라면 승인 효력 시각과 조건부 검증 계약을 추가한다.
- **대안**. 짧은 만료만 사용하는 안, 중앙 상태 조회, 권한 버전 캐시, 갱신 계열 종료를 비교한다. 종료할 자격과 차단하고 싶은 동작이 다르다는 점을 명시한다.
- **비용**. 추가 상태 조회의 지연과 원천 장애 영향을 감수한다. 이용량이 늘면 권한 판단 대기와 DB 연결 사용량을 측정한다.
- **증거**. 기준 시험에서 같은 토큰을 유지한 채 소속만 종료했을 때 접근이 거절됐다. 분산된 원천과 동시 승인 상황은 추가로 검증한다.
- **재검토 조건**. 측정한 차단 지연이 약속을 넘거나 원천 장애가 기존 이용자의 안전한 반납을 방해하면 승인 경계와 대체 절차를 재설계한다.

이 형식으로 외부 IdP와 직접 운영, 앱별 자격 보관, 갱신과 강제 로그아웃, 관리자 위임, 실시간 연결에 대한 결정을 각각 작성한다.

| ID | 실습 과제 | 통과 기준 |
|---|---|---|
| L01 | 시민·기사·지역 관리자·플랫폼 운영자의 권한 행렬을 만든다. | 주체·지역·담당 건·목적·시간과 금지 조건이 있다. |
| L02 | 로컬 클라이언트·인가 서버·대여 API를 분리해 연결한다. | 발급·로그인·검증 책임이 분리되고 브라우저와 HTTP 결과를 확인한다. |
| L03 | 지역 중지와 진행 중인 반납을 재현한다. | 신규 대여 제한과 기존 반납 증거 보전을 구분한다. |
| L04 | 분실 기기 회수와 전 기기 종료를 비교한다. | 대상별 종료 시각, 남은 권한과 최대 지연을 표로 제시한다. |
| L05 | 계정 연결 충돌·회수 정보 지연·장치 미확정을 각각 시험한다. | 권한 확장, 오지급, 중복 장치 동작이 없으며 조사·복구 경로가 있다. |
| L06 | 최종 설계를 시연하고 인수 문서로 재현한다. | 다른 개발자가 합성 입력으로 같은 정상·거절·복구 결과를 재확인할 수 있다. |

## 16. 집필 근거와 검증 내역

### 16.1 자료를 적용하는 순서

표준 요구사항은 규격의 해당 절에서 확인한다. 보안 권고가 갱신됐다면 적용 범위와 선행 규격을 함께 검토한다. 제품 동작은 실제 대상 버전의 레퍼런스와 자동화한 관찰 결과로 확인한다. OWASP와 NIST 문서는 판단을 보완할 근거다. 특정 관할의 법적 의무·서비스의 약관·본인확인기관 제공 계약은 해당 근거가 있어야 단정할 수 있다.

각 장에서 독자가 판단을 내릴 문장 가까이에 원문 링크와 관련 절을 둔다. 부록에는 문서명·버전·실제 확인일·적용 환경·불확실한 부분을 적는다. 인증·인가의 주요 기준은 아래처럼 구분한다.

- **OAuth**. RFC 6749의 기본 용어를 RFC 9700의 보안 권고와 함께 읽는다. 특히 9700의 2.1절과 4.14절의 코드·갱신 보호, 2.4절의 사용자 비밀번호 직접 전달 방식 금지를 확인한다. 과거 문서에 예제가 있다는 이유만으로 신규 도입을 추천하지 않는다.
- **규격의 상태**. OAuth 2.1과 브라우저 기반 앱 문서는 IETF 문서 추적기에서 집필일의 발행 상태와 후속 RFC를 확인한다. 초안에만 있는 내용을 확정 규격으로 설명하지 않는다.
- **OIDC**. Core 3.1.3.7절의 ID 토큰 확인, 5.3절의 사용자 정보와 5.7절의 클레임 안정성을 읽는다. 제공자가 실제로 지원하는 규격과 개별 로그인 계약을 분리한다.
- **자원 서버**. RFC 6750의 Bearer 응답, RFC 8725의 검증 원칙, RFC 9068 4절의 JWT 액세스 토큰 검증, RFC 9110 15.5절의 상태 의미를 연결한다.
- **Spring**. 아래 링크의 7.1 계열은 이후 패치 문서로 바뀔 수 있다. 예제에서 사용한 7.1.3과 차이가 있다면 실제 의존성, 해당 기능의 원문과 재시험 결과를 함께 적는다. 이 실습 조합을 운영용 최신 패치로 단정하지 않는다.

| 구분 | 확인할 표준·공식 자료 |
|---|---|
| OAuth 2.0과 자원 접근 | [RFC 6749 기본 프레임워크](https://www.rfc-editor.org/rfc/rfc6749.html) · [RFC 6750 Bearer 사용](https://www.rfc-editor.org/rfc/rfc6750.html) · [RFC 7636 PKCE](https://www.rfc-editor.org/rfc/rfc7636.html) · [RFC 8252 네이티브 앱](https://www.rfc-editor.org/rfc/rfc8252.html) |
| 보안 최신 권고와 발급자 | [RFC 9700 보안 BCP](https://www.rfc-editor.org/rfc/rfc9700.html) · [RFC 8414 인가 서버 메타데이터](https://www.rfc-editor.org/rfc/rfc8414.html) · [RFC 9207 응답 발급자 식별](https://www.rfc-editor.org/rfc/rfc9207.html) · [OAuth 2.1 문서 상태](https://datatracker.ietf.org/doc/draft-ietf-oauth-v2-1/) |
| 클라이언트와 위임 | [브라우저 앱 문서 상태](https://datatracker.ietf.org/doc/draft-ietf-oauth-browser-based-apps/) · [RFC 8628 입력 제한 기기](https://www.rfc-editor.org/rfc/rfc8628.html) · [RFC 8693 토큰 교환](https://www.rfc-editor.org/rfc/rfc8693.html) · [RFC 8707 대상 자원](https://www.rfc-editor.org/rfc/rfc8707.html) |
| 갱신과 자격 관리 | [RFC 7009 폐기](https://www.rfc-editor.org/rfc/rfc7009.html) · [RFC 7662 인트로스펙션](https://www.rfc-editor.org/rfc/rfc7662.html) · [RFC 9449 DPoP](https://www.rfc-editor.org/rfc/rfc9449.html) · [RFC 8705 상호 TLS](https://www.rfc-editor.org/rfc/rfc8705.html) |
| 토큰 형식·검증 | [RFC 7519 JWT](https://www.rfc-editor.org/rfc/rfc7519.html) · [RFC 8725 JWT 보안 BCP](https://www.rfc-editor.org/rfc/rfc8725.html) · [RFC 9068 JWT 액세스 토큰 프로필](https://www.rfc-editor.org/rfc/rfc9068.html) · [RFC 7515 JWS](https://www.rfc-editor.org/rfc/rfc7515.html) · [RFC 7516 JWE](https://www.rfc-editor.org/rfc/rfc7516.html) · [RFC 7517 JWK](https://www.rfc-editor.org/rfc/rfc7517.html) |
| OpenID Connect | [Core](https://openid.net/specs/openid-connect-core-1_0.html) · [Discovery](https://openid.net/specs/openid-connect-discovery-1_0.html) · [RP 시작 로그아웃](https://openid.net/specs/openid-connect-rpinitiated-1_0.html) · [백채널 로그아웃](https://openid.net/specs/openid-connect-backchannel-1_0.html) |
| HTTP 의미와 전송 | [RFC 9110 HTTP 의미](https://www.rfc-editor.org/rfc/rfc9110.html) · [RFC 9111 캐시](https://www.rfc-editor.org/rfc/rfc9111.html) · [RFC 9457 문제 상세 응답](https://www.rfc-editor.org/rfc/rfc9457.html) · [RFC 6265 쿠키](https://www.rfc-editor.org/rfc/rfc6265.html) · [RFC 6455 웹소켓](https://www.rfc-editor.org/rfc/rfc6455.html) |
| TLS와 채널 보안 | [RFC 8446 TLS 1.3](https://www.rfc-editor.org/rfc/rfc8446.html) · [RFC 9325 TLS 권고](https://www.rfc-editor.org/rfc/rfc9325.html) · [RFC 6797 HSTS](https://www.rfc-editor.org/rfc/rfc6797.html) · [전송 계층 보호](https://cheatsheetseries.owasp.org/cheatsheets/Transport_Layer_Security_Cheat_Sheet.html) |
| 신원·인증 보증 | [NIST SP 800-63-4](https://pages.nist.gov/800-63-4/) · [신원 확인](https://pages.nist.gov/800-63-4/sp800-63a.html) · [인증기 관리](https://pages.nist.gov/800-63-4/sp800-63b.html) · [연합 신원](https://pages.nist.gov/800-63-4/sp800-63c.html) |
| 패스키와 인증 수단 | [WebAuthn 2](https://www.w3.org/TR/webauthn-2/) · [WebAuthn 3 상태](https://www.w3.org/TR/webauthn-3/) · [FIDO 패스키](https://fidoalliance.org/passkeys/) · [RFC 6238 TOTP](https://www.rfc-editor.org/rfc/rfc6238.html) · [RFC 9106 Argon2](https://www.rfc-editor.org/rfc/rfc9106.html) |
| 계정 운영 | [인증](https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html) · [비밀번호 저장](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html) · [비밀번호 복구](https://cheatsheetseries.owasp.org/cheatsheets/Forgot_Password_Cheat_Sheet.html) · [다중 인증](https://cheatsheetseries.owasp.org/cheatsheets/Multifactor_Authentication_Cheat_Sheet.html) · [세션](https://cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html) |
| 접근 통제 | [인가](https://cheatsheetseries.owasp.org/cheatsheets/Authorization_Cheat_Sheet.html) · [인가 시험](https://cheatsheetseries.owasp.org/cheatsheets/Authorization_Testing_Automation_Cheat_Sheet.html) · [REST 보호](https://cheatsheetseries.owasp.org/cheatsheets/REST_Security_Cheat_Sheet.html) · [OAuth](https://cheatsheetseries.owasp.org/cheatsheets/OAuth2_Cheat_Sheet.html) |
| API 검토 범위 | [OWASP ASVS](https://owasp.org/www-project-application-security-verification-standard/) · [API 보안 목록](https://owasp.org/API-Security/editions/2023/en/0x11-t10/) · [객체 단위 인가](https://owasp.org/API-Security/editions/2023/en/0xa1-broken-object-level-authorization/) · [기능 단위 인가](https://owasp.org/API-Security/editions/2023/en/0xa5-broken-function-level-authorization/) |
| 브라우저 상태 | [쿠키 가이드](https://developer.mozilla.org/en-US/docs/Web/HTTP/Guides/Cookies) · [Set-Cookie](https://developer.mozilla.org/en-US/docs/Web/HTTP/Reference/Headers/Set-Cookie) · [동일 출처](https://developer.mozilla.org/en-US/docs/Web/Security/Same-origin_policy) · [CORS](https://developer.mozilla.org/en-US/docs/Web/HTTP/Guides/CORS) · [Fetch 표준](https://fetch.spec.whatwg.org/) |
| 웹 애플리케이션 | [CSRF](https://cheatsheetseries.owasp.org/cheatsheets/Cross-Site_Request_Forgery_Prevention_Cheat_Sheet.html) · [출력 보호](https://cheatsheetseries.owasp.org/cheatsheets/Cross_Site_Scripting_Prevention_Cheat_Sheet.html) · [CSP](https://cheatsheetseries.owasp.org/cheatsheets/Content_Security_Policy_Cheat_Sheet.html) · [헤더](https://cheatsheetseries.owasp.org/cheatsheets/HTTP_Headers_Cheat_Sheet.html) · [웹소켓 보호](https://cheatsheetseries.owasp.org/cheatsheets/WebSocket_Security_Cheat_Sheet.html) |
| 데이터와 운영 | [입력 검증](https://cheatsheetseries.owasp.org/cheatsheets/Input_Validation_Cheat_Sheet.html) · [SQL 바인딩](https://cheatsheetseries.owasp.org/cheatsheets/SQL_Injection_Prevention_Cheat_Sheet.html) · [파일 처리](https://cheatsheetseries.owasp.org/cheatsheets/File_Upload_Cheat_Sheet.html) · [민감 업무 승인](https://cheatsheetseries.owasp.org/cheatsheets/Transaction_Authorization_Cheat_Sheet.html) |
| 로그와 비밀 관리 | [로그 원칙](https://cheatsheetseries.owasp.org/cheatsheets/Logging_Cheat_Sheet.html) · [기록 분류](https://cheatsheetseries.owasp.org/cheatsheets/Logging_Vocabulary_Cheat_Sheet.html) · [비밀 관리](https://cheatsheetseries.owasp.org/cheatsheets/Secrets_Management_Cheat_Sheet.html) · [응답 캐싱](https://developer.mozilla.org/en-US/docs/Web/HTTP/Reference/Headers/Cache-Control) |
| 모바일·기기 보관 | [OWASP 모바일](https://owasp.org/www-project-mobile-app-security/) · [Android Keystore](https://developer.android.com/privacy-and-security/keystore) · [Apple Keychain](https://developer.apple.com/documentation/security/keychain-services) |
| 국내 본인확인과 제공자 | [KISA 용어 정리](https://identity.kisa.or.kr/web/main/contents/M010-05) · [카카오 이해하기](https://developers.kakao.com/docs/ko/kakaologin/common) · [카카오 활용하기](https://developers.kakao.com/docs/ko/kakaologin/utilize) · [카카오 REST API](https://developers.kakao.com/docs/ko/kakaologin/rest-api) |
| 제공자별 로그인 | [네이버 개발 가이드](https://developers.naver.com/docs/login/devguide/devguide.md) · [네이버 API 명세](https://developers.naver.com/docs/login/api/api.md) · [Google OIDC](https://developers.google.com/identity/openid-connect/openid-connect) |
| Spring Security 7.1 구조 | [필터 체인](https://docs.spring.io/spring-security/reference/7.1/servlet/architecture.html) · [Java 설정](https://docs.spring.io/spring-security/reference/7.1/servlet/configuration/java.html) · [인증 구조](https://docs.spring.io/spring-security/reference/7.1/servlet/authentication/architecture.html) · [폼 로그인](https://docs.spring.io/spring-security/reference/7.1/servlet/authentication/passwords/form.html) |
| Spring 세션과 인증 수단 | [세션 관리](https://docs.spring.io/spring-security/reference/7.1/servlet/authentication/session-management.html) · [로그아웃](https://docs.spring.io/spring-security/reference/7.1/servlet/authentication/logout.html) · [저장 형식](https://docs.spring.io/spring-security/reference/7.1/features/authentication/password-storage.html) · [MFA](https://docs.spring.io/spring-security/reference/7.1/servlet/authentication/mfa.html) · [패스키](https://docs.spring.io/spring-security/reference/7.1/servlet/authentication/passkeys.html) |
| Spring 접근 통제 | [요청 인가](https://docs.spring.io/spring-security/reference/7.1/servlet/authorization/authorize-http-requests.html) · [메서드 인가](https://docs.spring.io/spring-security/reference/7.1/servlet/authorization/method-security.html) · [메시지 보안](https://docs.spring.io/spring-security/reference/7.1/servlet/integrations/websocket.html) |
| Spring 브라우저 설정 | [CSRF](https://docs.spring.io/spring-security/reference/7.1/servlet/exploits/csrf.html) · [CORS](https://docs.spring.io/spring-security/reference/7.1/servlet/integrations/cors.html) · [응답 헤더](https://docs.spring.io/spring-security/reference/7.1/servlet/exploits/headers.html) |
| Spring 인가 서버 | [구성 시작](https://docs.spring.io/spring-security/reference/7.1/servlet/oauth2/authorization-server/getting-started.html) · [설정 모델](https://docs.spring.io/spring-security/reference/7.1/servlet/oauth2/authorization-server/configuration-model.html) · [등록과 승인](https://docs.spring.io/spring-security/reference/7.1/servlet/oauth2/authorization-server/core-model-components.html) · [엔드포인트](https://docs.spring.io/spring-security/reference/7.1/servlet/oauth2/authorization-server/protocol-endpoints.html) |
| Spring 자원 서버와 클라이언트 | [JWT](https://docs.spring.io/spring-security/reference/7.1/servlet/oauth2/resource-server/jwt.html) · [불투명 토큰](https://docs.spring.io/spring-security/reference/7.1/servlet/oauth2/resource-server/opaque-token.html) · [다중 발급자](https://docs.spring.io/spring-security/reference/7.1/servlet/oauth2/resource-server/multitenancy.html) · [OAuth 로그인](https://docs.spring.io/spring-security/reference/7.1/servlet/oauth2/login/core.html) · [클라이언트](https://docs.spring.io/spring-security/reference/7.1/servlet/oauth2/client/core.html) |
| Spring JWT 검증 API | [JwtValidators](https://docs.spring.io/spring-security/reference/7.1/api/java/org/springframework/security/oauth2/jwt/JwtValidators.html) · [AtJwtBuilder](https://docs.spring.io/spring-security/reference/7.1/api/java/org/springframework/security/oauth2/jwt/JwtValidators.AtJwtBuilder.html) · [공개키 빌더](https://docs.spring.io/spring-security/reference/7.1/api/java/org/springframework/security/oauth2/jwt/NimbusJwtDecoder.PublicKeyJwtDecoderBuilder.html) |
| Spring 테스트 | [MockMvc](https://docs.spring.io/spring-framework/reference/testing/mockmvc.html) · [보안 연동](https://docs.spring.io/spring-security/reference/7.1/servlet/test/mockmvc/setup.html) · [CSRF 검사](https://docs.spring.io/spring-security/reference/7.1/servlet/test/mockmvc/csrf.html) · [OAuth 검사](https://docs.spring.io/spring-security/reference/7.1/servlet/test/mockmvc/oauth2.html) · [Boot 4.1 테스트](https://docs.spring.io/spring-boot/4.1/reference/testing/spring-boot-applications.html) |

### 16.2 이 지시서를 작성하며 확인한 기준

| 범위 | 사전 확인한 결과 | 집필자가 새로 확인할 범위 |
|---|---|---|
| 기준 파일 | 원본 MD의 19개 파일을 별도 작업 폴더에 추출해 동일성을 대조했다. | 독자의 실제 환경에서 추출과 실행, 버전·플랫폼별 차이 |
| Spring Boot | 테스트 30건이 통과했다. 네 테스트 클래스를 각각 실행해도 같은 결과다. | 실제 서블릿 컨테이너, 포트, 네트워크, 브라우저와 외부 프록시 |
| 세션·CSRF·CORS | 로그인 시 모의 세션 ID 변경, CSRF 보호, 로그아웃, 사전 요청과 실제 조회 차이를 확인했다. | 쿠키를 저장·전송하는 브라우저 동작, 실제 TLS 검증, 교차 사이트 구성 |
| 로컬 발급 | MockMvc와 Spring의 인가 서버를 이용해 PKCE 코드 교환, OIDC 토큰 발급과 API 요청을 실행했다. | 별도 프로세스와 정식 클라이언트의 전체 흐름, 실기기 리다이렉트·표준 적합성 시험 |
| JWT와 인가 | 서명한 토큰의 키·발급자·대상·유형·시각·클라이언트, 범위와 현재 소속·역할·대여 객체 조건을 검사했다. | 원격 공개키 교체, 실제 폐기 전파, 타 서비스와 소속 변경 경합 |
| 계정과 갱신 | 합성 주체의 연결, SQLite의 동시 전환·재사용 종료·응답 유실·삽입 실패를 확인했다. 경합 실험을 10회 반복해 같은 결과를 얻었다. | 실제 리프레시 토큰 발급·재발급, 키 보관, 기기와 분산 저장 시스템 |
| 실시간 정책 | 논리 시계로 만료, 소속 상실, 구독 제거, 기기별·전체 종료를 검증했다. | 실제 WebSocket·SSE·푸시, 소켓 종료 시각과 대기 메시지 |
| 운영 기록 | 표식이 있는 합성 입력과 별개의 제한된 출력 함수에서 지정 필드와 잘못된 조합을 검사했다. | 프록시·외부 로그 수집·보존과 감사 시스템의 통합 점검 |
| 본인확인·종합 프로젝트 | 제공자별 근거와 설계·구현 과제, 인수 기준을 작성했다. | 실제 PASS·카카오·네이버·구글 연동과 운영 중인 지자체 환경은 검증하지 않았다. |

기준 실행은 Linux, OpenJDK 21, Maven 3.9.11, Spring Boot 4.1.3, Spring Framework 7.0.11, Spring Security 7.1.3, H2 2.4.240, Python 3.12에서 진행했다. 실제 사용자 계정과 운영 리소스를 사용하지 않았다. `src/test` 전용 프로젝트라 패키징된 업무 서버를 제공하는 예제가 아니다.

위 결과는 이 문서에 들어 있는 코드의 사전 검증이다. 다시 실행한 것처럼 옮겨 적지 않는다. 기본 검사를 반복 실행해도 서로 다른 테스트 수가 늘어나는 것은 아니다. 교재 제작의 72개 과제에는 추가 구현과 설계 작업, 운영 훈련이 포함된다.

## 17. 결과물, 문제 수준과 완료 기준

### 17.1 한 권의 합본과 부별 원고

새 작업의 전용 폴더는 `Auth_Security_A_to_Z/`다. 모든 문서는 UTF-8 Markdown을 기준으로 제공한다. 처음엔 `README.md`에서 독자의 목표에 맞는 장과 실습으로 바로 들어갈 수 있어야 한다.

| 파일 또는 경로 | 완성할 내용 |
|---|---|
| `README.md` | 첫 사례, 준비물, 시작과 종료, 독자별 경로, 장·오류·실습별 색인, 실행 여부 |
| `parts/01-foundations.md`부터 `parts/18-capstone.md`까지 | 부마다 네 장씩 00~71장. 처음 읽는 독자를 위한 설명, 반례, 실험·문제·근거 연결 |
| `Auth_Security_All_in_One.md` | 같은 원고를 합친 한 권. 목차, 본문, 핵심 예제와 그림, 문제·해설, 설계 결정과 근거 |
| `lab10/` | 기준 파일 19개, 환경 준비, 실행과 종료 방법. 추가 변형과 분리해 재현성을 보존한다. |
| `exercises/` | A~L의 72개 실습지, 추가 구현·비교안, 입력·예상·관찰·실패 진단과 정리 방법 |
| `exercises/verification.md` | 실습 ID마다 한 행. 실행 환경, 판정, 명령·테스트 이름, 증거, 한계와 재검증 경로 |
| `design/` | 인증 흐름, 신뢰 경계, 권한 행렬, 자격 증명 생명주기, 기기 종료 범위와 아키텍처 결정 기록 |
| `contracts/` | 요청·응답·오류와 필드 공개 계약, 클라이언트별 등록 조건, 내부 위임, 실시간 연결과 구독 정책 |
| `capstone/` | 로컬 통합 프로젝트, 모의 장치·가상 사용자, 실행 프로필, 인수 시험, 10분 시연 절차 |
| `operations/` | 소속 변경, 권한 회수, 장애·계정 복구, 키 교체, 최소 감사 기록과 안전한 운영 인수 |
| `workbook/questions.md`와 `workbook/solutions.md` | 장마다 독립 문제 한 개 이상과 같은 번호의 모범 풀이, 반례, 흔한 오답, 채점 기준 |
| `workbook/interview.md` | 장마다 독립 본문항 한 개 이상, 30초 답변, 심화 설명과 조건을 바꾼 꼬리 질문·해설 |
| `reference/glossary.md`, `reference/sources.md` | 용어의 원어·쉬운 뜻·정확한 경계, 관련 장과 표준·버전·확인일 |
| `PROGRESS.md` | 완료 지점, 실제 파일, 검증 상태, 남은 작업·제약, 다음 시작 위치 |

합본은 부별 원고에서 생성한다. 중복 제목, 상대 링크, 코드 블록과 표의 손상을 확인한다. 합본만 읽는 독자도 핵심 판단을 이해할 수 있어야 하며 실습 파일은 별도로 실행할 수 있어야 한다. 별도 HTML은 필요 없다.

색인은 ‘로그인 후 API 401’, ‘포털에서만 403’, ‘내 지역 관리자도 반납 불가’, ‘같은 R1의 다른 소유자’, ‘로그아웃했는데 API가 됨’, ‘여러 창에서 재로그인 반복’, ‘소속 종료 후 실시간 메시지 도착’ 등 실제 증상으로도 찾아갈 수 있게 한다. **증상 → 확인할 근거 → 관련 장 → 재현 실습 → 대응 절차** 순으로 연결한다.

### 17.2 독립 연습문제의 예시

**47장 문제 · 로그아웃 직후 60초 동안 몇 가지 상태가 남는가?**

12시 정각에 휴대전화의 브라우저 세션과 갱신 계열이 종료됐다. 다른 기기는 유지한다. 전화에서 로그인할 때 받은 액세스 토큰은 12시 04분에 만료된다. API X는 로컬 토큰 검증만 한다. API Y는 현재 기기의 세션 종료 상태도 확인한다. Y의 단일 캐시는 11시 59분 50초에 ‘활성’을 저장했고 수명은 60초다. 갱신 통지는 유실됐으며 캐시 항목은 읽어도 연장되지 않는다. 만료 시 원천에서 최신 상태를 읽는다.

휴대전화의 열린 소켓은 12시 00분 20초에 서버가 전달받은 기기 종료 사실로 즉시 닫는다. 그전에는 상태 재확인이 없다. 다른 필수 조건은 모두 만족하며 시계 오차는 없다고 가정한다. 기존 액세스 토큰을 가진 테스트 클라이언트로 각 대상을 관찰한다. 두 API와 기존 소켓이 각각 언제부터 동작을 거절할지 답하라.

**모범 풀이**

| 관찰 시각 | 전화 세션·갱신 | API X | API Y | 기존 소켓 |
|---|---|---|---|---|
| 12시 00분 10초 | 종료 | 허용 | 캐시상 허용 | 아직 열림 |
| 12시 00분 25초 | 종료 | 허용 | 캐시상 허용 | 종료 |
| 12시 00분 49초 | 종료 | 허용 | 캐시상 허용 | 종료 |
| 12시 00분 50초 | 종료 | 허용 | 최신 상태 확인 후 거절 | 종료 |
| 12시 04분 00초 | 종료 | 만료로 거절 | 거절 | 종료 |

X에서 남는 접근은 최대 240초다. Y에서는 캐시가 이미 10초 경과했으므로 남은 50초 후 기존 세션 종료가 반영된다. 기존 연결에 대한 영향은 20초다. 같은 사용자에게도 경로마다 다른 시간이 나온다. 다른 기기를 한꺼번에 종료하는 것은 이 문제의 요구를 위반한다.

흔한 오답은 ‘전부 즉시 차단된다’, ‘모두 토큰 만료까지 된다’, ‘240초와 50초를 더해야 한다’다. 실제 시스템에서는 시계 오차, 장애 중 오래된 값 사용 여부, 여러 캐시와 재연결 경로를 다시 점검한다. 이 계산은 7~12절의 실제 코드를 통합해 측정한 결과가 아니라 조건을 별도로 정한 연습문제다.

채점은 세션과 자격 구분 2점, X의 240초 2점, Y의 50초 및 전제 3점, 소켓의 20초 1점, 다른 기기 및 재접속·장애 한계 2점으로 한다.

### 17.3 면접 답변의 예시

**26장 본문항 · “게이트웨이에서 JWT를 검증했는데 대여 서비스가 왜 또 권한을 확인하나요?”**

**30초 답변**

“게이트웨이는 이 요청의 인증 정보가 유효한지 확인할 수 있습니다. 하지만 A 지역의 R1을 지금 이 사용자가 반납할 수 있는지는 대여 상태와 소속, 소유 관계를 알아야 판단할 수 있습니다. 그래서 대여 서비스에서는 신뢰할 수 있는 경로로 전달된 주체를 확인하고, 반납 범위와 현재 소속, 대상 대여의 소유 조건을 확인한 뒤에만 상태를 변경합니다.”

**심화 답변**에서는 내부 호출 인증을 어디서 담당하는지, 사용자 토큰을 다시 검증할지 별도 위임 정보를 쓸지, 직접 접근을 어떻게 통제할지, 소속 변경 경합과 기존 이용자의 반납을 어떤 정책으로 처리하는지까지 말한다.

| 추가 질문 | 답변에 필요한 근거 |
|---|---|
| “서명은 유효한데 왜 401이죠?” | 수신자, 발급자, 토큰 유형, 유효 시간, 허용 클라이언트와 신뢰 조건을 구체적으로 확인한다. |
| “관리자에게 모든 정보를 보여 주면 쉽지 않나요?” | 지역·업무·필드별 최소 권한, 위임 여부, 대리 처리와 감사 근거를 나눈다. |
| “중앙 권한 서버가 느리면 어떻게 할 건가요?” | 기능별 허용 지연, 짧은 캐시와 그 한계, 신규 대여와 기존 반납의 실패 정책을 비교한다. |
| “단위 테스트만으로 검증할 수 있나요?” | 직접 호출, 필터 체인, 서명 검증, 인가 서버, DB 변경, 브라우저·외부 연동의 검증 범위를 구분한다. |

꼬리 질문을 독립 본문항으로 중복 집계하지 않는다. 마지막 45분 설계 면접은 요구 확인 5분, 주체와 신뢰 경계 7분, 인증·토큰 흐름 10분, 인가·데이터 8분, 회수·장애 10분, 선택과 검증 5분으로 연습한다.

### 17.4 작업 시작과 이어 쓰기

1. 새 작업이면 시작 안내를 짧게 작성하고 바로 00장 본문, 첫 판정 실험, 예상과 결과, 복습 문제를 만든다. 01장부터 같은 깊이로 이어 간다.
2. 부별로 원고·실습·문제와 해설·근거·진행표를 함께 갱신한다. 뒤에서 구현할 과제가 있으면 관련 장과 완료 조건을 기록한다. 매 장을 마칠 때마다 사용자 확인을 요청하지 않는다.
3. 이어 쓰기라면 `PROGRESS.md`, 마지막 원고, 실제 생성 파일과 테스트 보고서를 먼저 대조한다. 이미 완성한 작업은 보존하고 첫 미완료 절부터 집필한다. 빈 파일이나 목차만 있는 장은 완료로 세지 않는다.
4. 실행 권한이나 환경이 부족한 부분은 원인과 필요한 환경을 표시한다. 사용 가능한 로컬 대안과 독립적인 나머지 장은 계속 완성한다. 외부 계정 생성, 조직 저장소 게시나 실제 운영 변경은 수행하지 않는다.
5. 출력·실행 한계로 멈춰야 한다면 작업물을 저장하고 다음 다섯 값을 남긴다. **마지막 완료 장·절, 실제 파일 경로, 검증 상태와 근거, 남은 제약, 바로 수행할 다음 작업과 통과 기준**이다. 파일 기능이 없는 환경에서는 경로를 제목으로 한 복사 가능한 원문과 진행 기록을 제공한다.

### 17.5 최종 검수표

- [ ] 18부에 네 장씩 00~71장이 빠짐없이 이어지고 장별 질문에 답하는 본문과 반례가 있다.
- [ ] 기준 파일 19개의 경로·출력과 실습 A01~L06의 고유 ID 72개가 맞는다. 설계 과제와 실행 검사를 구분했다.
- [ ] 인증, 신원 확인, 인가, OAuth, OIDC, 세션, JWT의 역할과 한계가 설명돼 있다.
- [ ] 정상과 거절을 비교하며 HTTP 상태·허용 응답 필드·실제 DB와 외부 효과를 각각 확인했다.
- [ ] 인가 코드·PKCE·state·nonce, 토큰별 대상과 검증, 계정 연결과 복구를 서로 다른 단계로 다뤘다.
- [ ] 세션 종료, 기기별 회수, 소속 종료, 전 기기 로그아웃, 외부 계정 해제와 탈퇴를 구분했다.
- [ ] 로컬 실험, 정책 모델, 실브라우저·분산 환경의 추가 검증을 분리했다. 미실행 항목에 성공을 표시하지 않았다.
- [ ] 공공자전거 사례에서 지자체 경계, 관리자 위임, 기존 대여 반납, 기기 분실과 회수 지연을 검토했다.
- [ ] 독립 연습문제와 면접 본문항이 각각 72개 이상이고 해설, 반례와 채점 또는 답변 기준이 있다.
- [ ] 최신 표준 상태·제품 버전과 작성일을 확인하고 민감한 값이 없는지 검토했다. 합본·부별 원고·코드·표·링크와 그림을 확인했다.

최종 보고는 첫 실행 방법과 기대값, 집필 완료 범위, 실제 검증 결과, 남은 한계와 다시 확인할 방법을 중심으로 짧게 작성한다. 교재가 완성된 범위와 실제 연동이 확인된 범위를 따로 보고한다.

**이제 00장을 집필하라.** 독자에게 가장 먼저 “조회는 됐는데 반납 요청이 왜 거절됐을까?”라고 묻는다. 답변에는 어떤 주체가 어떤 자원에 어떤 권한을 행사하려 했는지, 그리고 어떤 증거로 결과를 확인했는지 남겨라.
