---
id: "21-07"
title: 통합 테스트와 Testcontainers
part: "[[21-00_로깅·테스트·코드_품질_지도]]"
level: 3
since: "Testcontainers 1.0 (2016)"
checked_jdk: 25
status: review
prereq: ["[[21-06_Mockito와_테스트_더블]]", "[[21-03_테스트의_기초]]"]
aliases: [통합 테스트, integration test, Testcontainers, 테스트 컨테이너, 임베디드 DB, H2, 메모리 DB, DB_CLOSE_DELAY, 트랜잭션 롤백 테스트, SQL 방언, dialect, PostgreSQL, ON CONFLICT, JSONB, NULL 정렬, 콜레이션, collation, WireMock, HTTP 스텁 서버, 계약 테스트, Ryuk, 싱글턴 컨테이너, "@ServiceConnection", "@DynamicPropertySource", Flyway, 마이그레이션]
tags: [java/testing, level/3, interview]
---

# 21-07. 통합 테스트와 Testcontainers — 진짜와 붙여 봐야 보이는 것

> [!abstract] 🧭 이 노트의 자리
> **앞에서**(21-06) 목은 "우리의 가정"을 재현할 뿐이고, 경계 너머는 어디선가 진짜로 확인해야 한다고 했어요. 그 "어디선가"가 **통합 테스트**예요.
> **이 노트**에서는 저장소 클래스를 메모리 DB(H2)에 붙여 진짜 SQL로 테스트했어요. 기본키 중복은 `SQLState 23505`, 음수 금액은 체크 제약 `23513`으로 잡혔고, 테스트마다 트랜잭션을 되돌려 흔적이 남지 않았어요. 그다음 **진짜 PostgreSQL 16을 테스트용으로 띄웠다 지웠어요**(약 0.7~0.9초 + 시작 0.1초). Testcontainers가 컨테이너로 하는 일을 프로세스로 한 거예요. 진짜 Testcontainers 2.0.5로도 돌려서, 테스트 JVM이 죽어도 컨테이너가 치워지는 것과 **태그만 다른 두 PostgreSQL 이미지가 문자열을 다르게 정렬하는 것**을 봤어요. 같은 SQL 일곱 개를 H2·H2(PostgreSQL 모드)·진짜 PostgreSQL에 돌리자 문자 정렬(`A,B,a,b` vs `a,A,b,B`), `ON CONFLICT` 업서트, `JSONB` 연산자에서 결과가 갈렸어요. 마지막으로 HTTP 스텁 서버를 띄워 외부 API의 500·느림·이상한 본문·꺼짐을 어댑터가 모두 하나의 예외로 바꾸는지 확인했어요.
> **다음**은 테스트를 어떻게 설계하고 먼저 쓰는지예요: [[21-08_좋은_테스트_설계와_TDD|21-08 좋은 테스트 설계와 TDD]]
>
> **본편** 약 35분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3

## 1. 한 문장으로, 그리고 비유

> **통합 테스트는 우리 코드를 진짜 DB·HTTP·메시지 브로커 같은 바깥 시스템과 붙여, SQL 문법·제약·직렬화·타임아웃처럼 단위 테스트의 가짜로는 볼 수 없는 것을 확인하는 테스트예요. Testcontainers는 그 바깥 시스템을 운영과 같은 종류·버전으로 테스트마다 컨테이너로 띄웠다 버려 주는 라이브러리라, "테스트용 DB는 H2인데 운영은 PostgreSQL" 같은 간극을 없애 줘요.**

> [!tip] 🏭 자바 공장 비유 — 시험 라인에 진짜 기계 붙이기
> 부품 검사(단위 테스트)를 다 통과한 포장기를, 이번엔 **진짜 컨베이어와 진짜 저울**에 붙여 돌려 봐요.
> - 진짜 기계를 붙여야 "포장기가 보내는 신호 형식이 컨베이어와 맞는지", "저울이 2초 늦게 답하면 어떻게 되는지"가 보여요.
> - 그런데 진짜 기계는 비싸고 공용이라, 시험할 때마다 **같은 모델의 새 기계를 빌려 와 붙였다 반납**하는 서비스(Testcontainers)를 써요. 매번 깨끗한 새 기계라 앞 시험의 흔적이 없어요.
>
> **비유가 깨지는 지점**: "비슷한 기계"면 될 것 같지만, 소프트웨어에서는 **비슷한 DB**(H2)와 **같은 DB**(PostgreSQL)가 같은 SQL에 다른 답을 내요(실측 4절). 대역 기계로 통과한 시험이 진짜 공장에서 실패하는 거예요. 그리고 진짜 기계를 붙인 시험은 부품 검사보다 수백~수천 배 느려서(21-03), 모든 걸 여기서 시험할 수는 없어요.

## 2. 무엇을 통합 테스트로 확인하나

단위 테스트(21-03~06)가 "우리 로직이 맞는가"라면, 통합 테스트는 "**우리 코드와 바깥 시스템이 맞물리는가**"예요.

| 경계 | 통합 테스트로만 보이는 것 |
|---|---|
| DB | SQL 문법·방언, 제약(기본키·외래키·체크), 인덱스·잠금, 트랜잭션 격리, 마이그레이션 스크립트, ORM 매핑 |
| HTTP API | 직렬화 형식(JSON 필드 이름·날짜 형식), 상태 코드 처리, 타임아웃·재시도, 연결 실패 |
| 메시지 브로커 | 메시지 형식, 전달 보장(중복·순서), 소비자 오프셋 |
| 파일·외부 저장소 | 경로·권한·인코딩·큰 파일 |

원칙은 21-06과 이어져요. **우리 프로세스 밖으로 나가는 어댑터**(저장소, HTTP 클라이언트 래퍼, 메시지 발행기)는 통합 테스트로 진짜와 확인하고, 그 어댑터를 쓰는 서비스는 단위 테스트에서 페이크·목으로 빠르게 확인해요. 통합 테스트는 어댑터 수만큼, 단위 테스트는 규칙 수만큼이에요.

**핵심 정리** — 통합 테스트는 "맞물림"을 확인해요. 바깥으로 나가는 어댑터는 통합 테스트로, 그 어댑터를 쓰는 로직은 단위 테스트로.

## 3. DB 통합 테스트 — 메모리 DB로 시작하기

JDBC 저장소(23장)를 H2 메모리 DB에 붙여 진짜 SQL로 돌렸어요.

```text
① H2 메모리 DB로 저장소 통합 테스트                                                  (실측)
DB 준비(첫 연결 + 스키마) 383~552 ms
저장하고_찾기              → 찾음 Order[id=A-1, status=PAID, amount=9000]
같은_id_두번_저장          → SQLException SQLState=23505 — Unique index or primary key violation …
음수_금액                  → SQLException SQLState=23513 — Check constraint violation …
다른_테스트의_흔적이_없나  → 남은 행 0
```

- **제약은 DB가 확인해요.** 기본키 중복(`23505`)과 `CHECK (amount >= 0)` 위반(`23513`)은 자바 코드가 아니라 DB의 규칙이라, 목으로는 확인할 수 없어요. `SQLState`는 앞 두 자리가 표준 분류라, `23`으로 시작하면 어느 DB든 **무결성 제약 위반**이에요. 뒤 세 자리까지 같다고 믿으면 안 돼요. 기본키 중복은 H2도 PostgreSQL도 `23505`였지만, 체크 제약 위반은 H2가 `23513`, PostgreSQL이 `23514`였어요(실측).
- **테스트마다 트랜잭션을 되돌리면** 서로 흔적이 남지 않아요(21-03의 독립성). 연결의 자동 커밋을 끄고 테스트가 끝나면 `rollback()`. 스프링의 `@Transactional` 테스트, `@DataJpaTest`가 기본으로 이렇게 해요. 단, 이 방법이 통하지 않는 경우가 있어요. 코드가 **별도 트랜잭션**(`REQUIRES_NEW`)을 열거나, **다른 스레드**에서 DB를 쓰거나(비동기 처리), 이미 커밋된 결과를 다른 연결에서 확인해야 하는 경우예요. 그땐 테스트 전에 테이블을 비우는 방식(TRUNCATE)을 써요.
- 메모리 DB에는 함정이 하나 있어요. H2 메모리 DB는 **마지막 연결이 닫히면 사라져요.** `DB_CLOSE_DELAY=-1`을 URL에 붙여야 JVM이 살아 있는 동안 유지돼요(퀴즈 2).

**핵심 정리** — 메모리 DB로 진짜 SQL·제약을 확인할 수 있어요(실측 23505·23513). 테스트마다 트랜잭션을 되돌리면 흔적이 없지만(실측), 별도 트랜잭션·다른 스레드에선 통하지 않아요.

## 4. "비슷한 DB"의 함정 — 같은 SQL, 다른 답

H2는 빠르고 설치가 필요 없지만 운영 DB가 아니에요. 테스트용으로 **진짜 PostgreSQL 16**을 띄워(`initdb` → 서버 시작, 5절) 같은 SQL 일곱 개를 세 곳에 돌렸어요. H2는 기본 모드와, 공식 문서가 권하는 PostgreSQL 호환 설정(`MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH`) 두 가지예요.

```text
② 같은 SQL, 세 DB                                                                              (실측)
확인                     | H2 기본       | H2 MODE=PostgreSQL | PostgreSQL 16 (ICU en-US)
문자 정렬 b,B,a,A        | A,B,a,b       | A,B,a,b            | a,A,b,B
NULL 정렬 1,NULL,2       | null,1,2      | 1,2,null           | 1,2,null
이름의 대소문자 (Orders)  | ORDERS        | orders             | orders
업서트 ON CONFLICT        | 오류 42000    | 오류 42000         | 8
JSONB ->>                | 오류 HY004    | 오류 42000         | 1
FOR UPDATE SKIP LOCKED   | 1             | 1                  | 1
중복 키 SQLState         | 오류 23505    | 오류 23505         | 오류 23505
```

- **문자 정렬**: H2는 문자 코드 순(대문자가 먼저)이고, PostgreSQL은 DB의 콜레이션(여기선 ICU 영어 규칙)을 따라 `a,A,b,B`예요. 호환 모드도 이건 못 맞췄어요. "이름순 목록"이 테스트와 운영에서 다르게 나와요. 한국어 정렬도 콜레이션에 따라 달라져요.
- **NULL 정렬**: H2 기본은 NULL이 먼저, PostgreSQL은 오름차순에서 NULL이 마지막이에요. 호환 설정(`DEFAULT_NULL_ORDERING=HIGH`)을 줘야 맞아요. 설정 하나 빠뜨리면 페이지네이션 결과가 달라져요.
- **식별자의 대소문자**: 따옴표 없는 이름을 H2는 대문자로, PostgreSQL은 소문자로 바꿔 저장해요. 메타데이터를 읽거나 따옴표를 섞어 쓰는 코드가 여기서 깨져요.
- **운영 DB 전용 문법**: `ON CONFLICT … DO UPDATE`(업서트)와 `JSONB` 연산자는 PostgreSQL에선 되고 H2에선 **문법 오류**예요. 이런 기능을 쓰는 순간 H2로는 그 저장소를 테스트할 수 없어요. 반대로 H2에서 테스트하려고 운영 DB의 좋은 기능을 포기하는 일도 생겨요.
- 같은 것도 있어요(`SKIP LOCKED`, 중복 키의 `SQLState`). 문제는 **어느 것이 다른지 미리 알 수 없다**는 거예요.

그래서 오늘날의 권장은 **운영과 같은 DB·같은 메이저 버전으로 통합 테스트**하는 거예요. 그걸 쉽게 해 주는 게 Testcontainers예요.

**핵심 정리** — 같은 SQL에 H2와 PostgreSQL이 정렬·NULL 순서·이름 대소문자·업서트·JSONB에서 다른 답을 냈어요(실측). 호환 모드도 일부만 맞춰요(실측). 운영과 같은 DB로 테스트하세요.

## 5. Testcontainers — 진짜를 띄웠다 버리기

Testcontainers는 테스트가 시작될 때 Docker로 컨테이너(예: `postgres:16`)를 띄우고, 준비될 때까지 기다리고, 접속 정보를 알려 주고, 테스트가 끝나면 지워요.

```java
@Testcontainers
class OrderRepositoryIT {
    @Container                                                          // static이면 클래스의 테스트들이 컨테이너 하나를 공유
    static final PostgreSQLContainer pg = new PostgreSQLContainer("postgres:16");

    @Test
    void 업서트로_재고를_더한다() throws SQLException {
        try (Connection c = DriverManager.getConnection(pg.getJdbcUrl(), pg.getUsername(), pg.getPassword())) {
            // 운영과 같은 PostgreSQL 16 — ON CONFLICT, JSONB, 콜레이션까지 그대로
        }
    }
}
```

먼저 Testcontainers가 하는 일을 **설치된 PostgreSQL 16을 프로세스로** 띄워 손으로 해 보고, 그다음 진짜로 돌렸어요.

```text
③ 테스트용 진짜 PostgreSQL 16                                              (실측, 실행마다 조금씩 다름)
initdb(빈 데이터 폴더 만들기)     약 680~920 ms
서버 시작(준비될 때까지 대기)     약 120~170 ms
멈추고 데이터 폴더 지우기         약 830~850 ms
```

```text
⑤ Testcontainers 2.0.5 (이미지는 미리 받아 둠)                             (실측, 실행마다 조금씩 다름)
첫 컨테이너      2,354 ms   ← Docker 연결 + 감시 컨테이너 Ryuk 포함
둘째 컨테이너      937 ms
컨테이너 안 포트 5432 → 호스트 포트 32769, 32770
jdbc:postgresql://localhost:32769/test?loggerLevel=OFF
떠 있는 이미지: [postgres:16, testcontainers/ryuk:0.14.0]
stop()             289 ms

⑦ static 필드 vs 인스턴스 필드 (테스트 3개씩)
static @Container (클래스가 공유)     컨테이너 #1, #1, #1    1,822 ms   ← 테스트마다 시작할 때 행 0 (롤백)
@Container (테스트마다 새로)          컨테이너 #2, #3, #4    3,779 ms

⑧ 테스트 JVM을 Runtime.halt로 즉사시키면
Ryuk 켬: 약 11초 뒤 컨테이너가 사라짐
Ryuk 끔: 20초가 지나도 컨테이너가 남아 있음
```

- **매번 새것.** 빈 DB에서 시작하니 앞 테스트의 흔적, 개발자 PC마다 다른 상태가 없어요(21-03의 반복 가능성).
- **포트 충돌이 없어요.** Testcontainers는 컨테이너의 5432를 호스트의 **무작위 빈 포트**에 연결하고 그 번호를 알려 줘요(`getJdbcUrl()`). 실습도 소켓 폴더와 별도 포트를 써서 기본 PostgreSQL과 부딪히지 않게 했어요. 테스트가 병렬로 돌아도 서로 안 부딪혀요.
- **비용은 시작 시간.** 실측으로 컨테이너 하나에 1초 안팎, 맨 처음엔 Docker 연결과 Ryuk까지 2초 남짓이었어요. 이미지 내려받기(처음 한 번)는 따로 더 걸려요. 그래서 컨테이너를 테스트마다가 아니라 **테스트 클래스(또는 전체 실행)마다 하나** 띄우는 게 표준이에요(`static` 필드, 여러 클래스가 공유하는 "싱글턴 컨테이너" 패턴). 그 대신 테스트끼리는 3절의 롤백이나 테이블 비우기로 격리해요.
- **뒷정리 보장.** 테스트 JVM이 비정상 종료해도 컨테이너가 남지 않게, Testcontainers는 감시용 작은 컨테이너(Ryuk)를 함께 띄워 JVM 연결이 끊기면 남은 컨테이너를 지워요. 실측 ⑧처럼 JVM이 즉사해도 십여 초 뒤에 치워졌고, Ryuk를 끄자 그대로 남았어요. CI에서 "권한 문제로 Ryuk를 껐다"면 남은 컨테이너를 치우는 일은 이제 여러분 몫이에요.
- **이미지 태그까지 운영과 맞추세요.** 버전이 같아도 태그가 다르면 다른 DB일 수 있어요. 같은 여섯 글자를 정렬해 봤어요.

  ```text
  ⑥ 문자 정렬 b,B,a,A,나,가                                                    (실측)
  postgres:16         가,나,a,A,b,B    datcollate=en_US.utf8   16.16 (Debian)
  postgres:16-alpine  A,B,a,b,가,나    datcollate=en_US.utf8   16.16
  둘 다 ORDER BY x COLLATE "en-US-x-icu" → a,A,b,B,가,나
  ```

  둘 다 설정은 똑같이 `en_US.utf8`이라고 말하는데 순서가 달라요. Alpine의 C 라이브러리(musl)는 로캘별 정렬 규칙을 지원하지 않아서 **문자 코드 순**이 되고, Debian(glibc)은 한글을 영문 앞에 놓았어요. 받기 가볍다고 테스트에만 `-alpine`을 쓰면, 4절에서 H2로 겪은 문제를 그대로 다시 겪어요. 정렬이 요구사항이면 마지막 줄처럼 ICU 콜레이션을 SQL에 적어 이미지에 기대지 않는 게 가장 튼튼해요.
- **스키마는 마이그레이션으로.** 테스트용 DB에 테이블을 손으로 만들지 말고, 운영에 쓰는 Flyway·Liquibase 마이그레이션을 그대로 돌려요. 마이그레이션 스크립트 자체도 테스트되는 셈이에요.
- 스프링 부트 3.1부터는 `@ServiceConnection`을 붙이면 컨테이너의 접속 정보를 데이터 소스 설정에 자동으로 연결해 줘요(이전엔 `@DynamicPropertySource`로 직접).

**핵심 정리** — Testcontainers = 운영과 같은 DB를 무작위 포트로 띄우고, 기다리고, 알려 주고, 지우기(실측: JVM이 즉사해도 Ryuk가 지움). 이미지 태그까지 운영과 맞춰요(실측: `-alpine`은 정렬이 다름). 컨테이너를 띄우는 데 1초 남짓이라 클래스·실행 단위로 공유하고 테스트끼리는 롤백·비우기로 격리해요.

## 6. HTTP 통합 — 실패 방식까지 확인하기

21-06의 🔮에서 "목은 우리가 상상한 실패만 재현한다"고 했어요. 외부 API 어댑터는 **진짜 HTTP**로 실패를 만들어 확인해요. JDK에 든 HTTP 서버로 스텁 서버를 띄웠어요(WireMock·MockWebServer가 하는 일).

```java
class RateClient {                                       // 우리 어댑터: 바깥의 온갖 실패를 RateUnavailable 하나로
    double usdKrw(String path) throws RateUnavailable {
        try {
            var r = http.send(request.timeout(Duration.ofMillis(300)), ofString());
            if (r.statusCode() != 200) throw new RateUnavailable("HTTP " + r.statusCode(), null);
            return Double.parseDouble(r.body().strip());
        } catch (HttpTimeoutException e) { throw new RateUnavailable("시간 초과", e);
        } catch (NumberFormatException e) { throw new RateUnavailable("이상한 본문", e);
        } catch (IOException e) { throw new RateUnavailable("연결 실패: " + e.getClass().getSimpleName(), e); }
    }
}
```

```text
④ HTTP 스텁 서버                                                              (실측)
/ok        → 환율 1350.5                                 180~240 ms (첫 연결)
/500       → RateUnavailable(HTTP 500)                     4 ms
/slow      → RateUnavailable(시간 초과)                   302~306 ms   ← 서버는 1초 걸리지만 300 ms에 끊음
/weird     → RateUnavailable(이상한 본문)                 11~15 ms
(서버 꺼짐) → RateUnavailable(연결 실패: ConnectException) 10~12 ms
```

- **타임아웃은 진짜 시간이 흘러야 확인돼요.** 300 ms 타임아웃이 정말 300 ms에 끊는지, 타임아웃 예외가 어떤 타입인지(`HttpTimeoutException`은 `IOException`의 하위라 `catch` 순서가 중요해요)는 목으로는 안 보여요.
- **실패의 종류를 한 예외로 모으는 것**이 어댑터의 일이에요. 서비스 단위 테스트는 이제 `RateUnavailable` 하나만 목으로 던지면 돼요(21-06의 "어댑터 뒤에 숨기기"). 어댑터가 정말 모든 실패를 그렇게 바꾸는지는 여기서 확인했고요.
- 스텁 서버는 상대 API의 **우리가 아는** 동작만 흉내 내요. 상대가 응답 형식을 바꾸면 모르고 통과해요. 이 간극은 **계약 테스트**(소비자가 기대하는 요청·응답을 공급자 쪽 빌드에서 진짜로 확인, Pact·Spring Cloud Contract)나, 상대가 제공하는 테스트용 환경(샌드박스)과의 주기적 확인으로 줄여요.

**핵심 정리** — HTTP 어댑터는 스텁 서버로 500·느림·이상한 본문·꺼짐을 진짜 HTTP로 만들어 확인해요(실측 다섯 경우 모두 `RateUnavailable`). 타임아웃은 진짜 시간으로만 확인돼요(실측 302 ms).

> [!example]- 🔮 예측해 보기: 회원 목록 API의 "이름순 정렬" 테스트가 CI(H2)에서는 늘 통과하는데, 운영(PostgreSQL)에서 "김가영, 강민수…"처럼 순서가 이상하다는 문의가 들어왔어요. 정렬은 SQL의 `ORDER BY name`으로 해요. 무엇이 다를까요? (클릭해서 정답 확인)
> **정답**: 정렬 규칙(콜레이션)이 DB마다 달라요. H2는 기본으로 문자 코드 순이고(실측: `A,B,a,b`), PostgreSQL은 DB를 만들 때 정한 콜레이션을 따라요(실측: ICU 영어 규칙이면 `a,A,b,B`). 운영 DB가 OS 로캘(`C`)이나 다른 ICU 규칙으로 만들어졌다면, 테스트 DB와 같은 데이터를 다른 순서로 돌려줘요. 한국어는 콜레이션에 따라 자모·완성형·영문과의 순서가 달라질 수 있어요. ① 통합 테스트를 운영과 같은 DB·같은 콜레이션 설정으로(Testcontainers + 같은 `initdb`·`CREATE DATABASE` 옵션) 돌리고, ② 정렬이 요구사항이면 `ORDER BY name COLLATE "ko-KR-x-icu"`처럼 콜레이션을 SQL에 명시해 환경에 기대지 않게 해요.
> **흔한 오해**: "`ORDER BY`는 어느 DB에서나 같은 순서다" — 숫자는 대개 그렇지만, 문자열과 NULL의 순서는 DB·설정마다 달라요(실측).
> **더 생각해 보기**: 자바의 `String.compareTo`도 문자 코드 순이라 H2와 같은 순서예요. 자바에서 한국어로 정렬하려면 `Collator.getInstance(Locale.KOREAN)`이 필요해요(07장).

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 통합 테스트 = 바깥 시스템과의 맞물림(SQL·제약·직렬화·타임아웃) · 바깥으로 나가는 어댑터는 통합, 로직은 단위
> 2. 메모리 DB로 진짜 SQL·제약 확인(실측 23505·23513) · 테스트마다 롤백(실측) — `REQUIRES_NEW`·다른 스레드엔 안 통함 · H2는 `DB_CLOSE_DELAY=-1`(퀴즈 2)
> 3. 같은 SQL, 다른 답: 문자 정렬·NULL 순서·이름 대소문자·`ON CONFLICT`·`JSONB`(실측) · 호환 모드는 일부만
> 4. 운영과 같은 DB·버전·**이미지 태그**로(실측: `postgres:16`과 `-alpine`의 정렬이 다름) → Testcontainers: 무작위 포트·대기·접속 정보·뒷정리(Ryuk, 실측)
> 5. 진짜 PostgreSQL 띄우기 1초 남짓(실측) → 클래스·실행 단위 공유(싱글턴 컨테이너) + 테스트끼리 롤백·비우기
> 6. 스키마는 운영 마이그레이션(Flyway·Liquibase)으로 · 스프링 `@ServiceConnection`
> 7. HTTP 어댑터는 스텁 서버로 500·느림·이상한 본문·꺼짐을 진짜로(실측) · 공급자 변경은 계약 테스트로

## 8. ✅ 스스로 설명해 보기

- [ ] 통합 테스트로만 확인할 수 있는 것을 DB와 HTTP에서 각각 두 가지씩 말할 수 있다
- [ ] 테스트마다 트랜잭션을 되돌리는 방식과 그 한계를 설명할 수 있다
- [ ] H2로 테스트하고 PostgreSQL로 운영할 때 생기는 문제를 예로 들 수 있다
- [ ] Testcontainers가 해 주는 일과, 시작 비용을 줄이는 구성을 말할 수 있다
- [ ] HTTP 어댑터의 실패 처리를 스텁 서버로 확인하는 방법을 설명할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. H2를 PostgreSQL 호환 모드로 두면 PostgreSQL과 같은 SQL 결과가 보장된다
> B. 테스트가 끝날 때 트랜잭션을 되돌리는 방식은 코드가 별도 트랜잭션(`REQUIRES_NEW`)으로 커밋한 데이터까지 지워 준다
> C. `SQLState`가 `23`으로 시작하면 DB가 달라도 무결성 제약 위반으로 볼 수 있다
> D. Testcontainers는 컨테이너 포트를 호스트의 무작위 포트에 연결해 테스트끼리의 포트 충돌을 피한다
> E. HTTP 클라이언트의 타임아웃 처리는 목으로 예외를 던지게 하면 진짜 HTTP로 확인한 것과 같다
> **정답**: C, D
> **해설**: 앞 두 자리는 표준 분류예요(C). 뒤 세 자리는 달라질 수 있어요(체크 제약 위반이 H2는 `23513`, PostgreSQL은 `23514`, 실측). 호환 모드에서도 문자 정렬·업서트·JSONB가 달랐어요(A, 실측). 별도 트랜잭션은 이미 커밋돼 되돌릴 수 없어요(B). 목은 타임아웃이 정말 그 시간에 그 예외 타입으로 나는지 확인하지 못해요(E, 실측 302 ms·`HttpTimeoutException`).

> [!example]- 🧩 퀴즈 2: H2 2.2로 실행했어요(`java -cp h2-2.2.220.jar Quiz.java`). 출력 세 줄은? (H2에서 "테이블 없음" 오류 코드는 `42104`예요) (클릭해서 정답 확인)
> ```java
> import java.sql.*;
>
> // 실행: java -cp h2-2.2.220.jar Quiz.java
> public class Quiz {
>     static String count(String url) {
>         try (Connection c = DriverManager.getConnection(url); Statement s = c.createStatement(); ResultSet rs = s.executeQuery("SELECT COUNT(*) FROM t")) {
>             rs.next();
>             return String.valueOf(rs.getInt(1));
>         } catch (SQLException e) {
>             return "오류 " + e.getErrorCode();
>         }
>     }
>
>     public static void main(String[] args) throws Exception {
>         for (String url : new String[] { "jdbc:h2:mem:a", "jdbc:h2:mem:b;DB_CLOSE_DELAY=-1" }) {
>             try (Connection c = DriverManager.getConnection(url); Statement s = c.createStatement()) {
>                 s.execute("CREATE TABLE t(id INT)");
>                 s.execute("INSERT INTO t VALUES (1), (2)");
>                 System.out.print(count(url) + " ");                      // 첫 연결이 열려 있는 동안
>             }
>             System.out.println(count(url));                              // 모든 연결을 닫은 뒤
>         }
>         try (Connection c = DriverManager.getConnection("jdbc:h2:mem:b;DB_CLOSE_DELAY=-1")) {
>             c.setAutoCommit(false);
>             c.createStatement().execute("INSERT INTO t VALUES (3)");
>             System.out.print(count("jdbc:h2:mem:b;DB_CLOSE_DELAY=-1") + " ");   // 다른 연결에서 본 커밋 전 값
>             c.rollback();
>         }
>         System.out.println(count("jdbc:h2:mem:b;DB_CLOSE_DELAY=-1"));
>     }
> }
> ```
> **정답**:
> ```text
> 2 오류 42104
> 2 2
> 2 2
> ```
> **해설**: H2 메모리 DB는 **마지막 연결이 닫히면 사라져요.** `mem:a`는 첫 연결이 열려 있는 동안엔 2행이 보이지만, 닫힌 뒤 새로 연결하면 빈 DB라 테이블이 없어요(`42104`). `DB_CLOSE_DELAY=-1`을 붙인 `mem:b`는 JVM이 끝날 때까지 유지돼서 닫은 뒤에도 2예요. 테스트 설정에서 연결 풀이 연결을 모두 닫는 순간 스키마가 사라지는 사고가 여기서 나요. 마지막 줄은 트랜잭션 격리예요. 자동 커밋을 끈 연결이 넣은 3번째 행은 커밋 전이라 **다른 연결에서 안 보여서** 2, 되돌린 뒤에도 2예요(3절의 "테스트마다 롤백"이 흔적을 남기지 않는 이유). 기본 세 번, Serial·Parallel·ZGC·`-Xint`로 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[21-08_좋은_테스트_설계와_TDD|21-08 좋은 테스트 설계와 TDD]] — 읽히는 테스트, 테스트 냄새, 그리고 테스트를 먼저 쓰는 TDD의 리듬을 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(Testcontainers의 생명주기, 컨테이너 재사용, 롤백 테스트의 함정) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/21-07/` (`IntegrationLab.java` — ① H2 저장소 통합 테스트와 롤백, ③ 진짜 PostgreSQL 16 띄우기·지우기, ② 같은 SQL 일곱 개를 세 DB에, ④ HTTP 스텁 서버와 어댑터 / `testcontainers/` 진짜 Testcontainers 실습 ⑤~⑧ / 퀴즈 확인 `quiz/Quiz.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/21-07
> java -cp <h2-2.2.220.jar> -Dstdout.encoding=UTF-8 IntegrationLab.java
> #   리눅스 root + PostgreSQL 16 서버 바이너리(-Dpgbin=…, 기본 /usr/lib/postgresql/16/bin) + psql 필요
> #   postgres 사용자로 initdb하고, 데이터는 -Dpgdir(기본 /tmp/pg21lab)에 만들었다가 끝나면 지움
> java -cp <h2-2.2.220.jar> quiz/Quiz.java
>
> cd testcontainers                                    # 진짜 Testcontainers 2.0.5 (Docker와 인터넷 필요)
> mvn -q test-compile exec:exec                        # ⑤ 띄우고 지우기 ⑥ 이미지 태그와 정렬 ⑦ static vs 인스턴스 ⑧ JVM 즉사와 Ryuk
> ```
> Testcontainers 2.0부터 모듈 이름과 패키지가 바뀌었어요. `org.testcontainers:postgresql` → `testcontainers-postgresql`, `junit-jupiter` → `testcontainers-junit-jupiter`, 클래스는 `org.testcontainers.containers.PostgreSQLContainer<?>` → `org.testcontainers.postgresql.PostgreSQLContainer`(타입 매개변수 없음)예요. 옛 예제를 복사할 때 가장 먼저 걸리는 부분이에요.
> **변형 과제**
> 1. ②에 "정수 나눗셈 `SELECT 7/2`", "`'a' || NULL`", "`SELECT CAST('2026-10-31 10:00:00.1234567' AS TIMESTAMP)`(초 이하 자릿수)"를 추가해 세 DB를 비교해 보세요. 어떤 건 같고 어떤 건 다른가요?
> 2. PostgreSQL을 `--icu-locale=ko-KR`로 만들고 `('가'),('나'),('A'),('a'),('1')`을 정렬해 보세요. H2의 순서와 비교해요.
> 3. ④의 `RateClient`에서 `catch (IOException e)`를 `catch (HttpTimeoutException e)`보다 **앞에** 두면 어떻게 되나요? 컴파일러가 무엇이라고 하나요?

### 🔬 내부 동작

#### Testcontainers의 생명주기

`@Container` 필드가 있으면 JUnit 5 확장(21-04의 확장 모델)이 `static` 필드는 `beforeAll`에서, 인스턴스 필드는 `beforeEach`에서 컨테이너를 `start()`해요. `start()`는 ① Docker에 연결(환경 변수·설정 파일·소켓을 차례로 찾음), ② 처음이면 Ryuk 감시 컨테이너를 띄우고, ③ 이미지를 확인·내려받고, ④ 컨테이너를 만들며 노출 포트를 무작위 호스트 포트에 연결하고, ⑤ **대기 전략**으로 준비될 때까지 기다려요(PostgreSQL 모듈은 로그에 "database system is ready to accept connections"가 두 번 나올 때까지 — 초기화 중 한 번 재시작하기 때문). 끝나면 `stop()`이 컨테이너를 지우고, JVM이 갑자기 죽어도 Ryuk가 연결 끊김을 보고 라벨이 붙은 컨테이너를 지워요. 실습 ③의 `initdb` → `pg_ctl start -w`(준비될 때까지 대기) → `stop` → 폴더 삭제가 이 순서를 프로세스로 흉내 낸 거예요.

#### 컨테이너 재사용

개발 중엔 테스트를 돌릴 때마다 컨테이너를 새로 띄우는 몇 초가 아까워요. `withReuse(true)`와 사용자 설정(`testcontainers.reuse.enable=true`)을 켜면, 같은 설정의 컨테이너가 이미 떠 있으면 그걸 재사용하고 테스트가 끝나도 지우지 않아요. 대신 **앞 실행의 데이터가 남아 있으니** 테스트 시작 때 스키마를 정리하는 단계가 필요하고, CI에서는 끄는 게 원칙이에요(매번 깨끗해야 하니까).

#### 롤백 테스트가 거짓말하는 경우

테스트를 트랜잭션 안에서 돌리고 되돌리면, **커밋 시점에만 일어나는 일**이 일어나지 않아요. 지연된 제약 검사(`DEFERRABLE INITIALLY DEFERRED`), 커밋 때 실행되는 트리거, JPA의 플러시(트랜잭션 끝에 SQL을 모아 보냄 — 플러시가 안 되면 SQL 오류가 아예 안 남), 커밋 후 이벤트(`@TransactionalEventListener(AFTER_COMMIT)`)가 대표적이에요. 그래서 "저장"을 확인하는 테스트에선 `flush()`를 직접 부르거나, 중요한 흐름은 실제로 커밋하고 테이블을 비우는 방식으로 확인해요.

### 🕰️ 버전별 변화

| 시기 | 변화 | 근거 |
|---|---|---|
| 2000년대 | HSQLDB·Derby·H2 같은 임베디드 DB로 DB 테스트 | |
| 2013~ | Docker 등장 — 진짜 서비스를 가볍게 띄울 수 있게 됨 | |
| 2015~2016 | Testcontainers(자바) 시작, JDBC URL 방식(`jdbc:tc:postgresql:…`)·모듈들 | |
| 2017~ | JUnit 5 확장(`@Testcontainers`·`@Container`) | |
| 2020 | 스프링 `@DynamicPropertySource`(5.2.5) — 컨테이너 접속 정보 주입 | |
| 2023 | 스프링 부트 3.1 `@ServiceConnection`, Testcontainers를 개발 실행에도 쓰는 기능 | |
| 2025 | Testcontainers 2.0 — 모듈 이름에 `testcontainers-` 접두어, 컨테이너 클래스가 모듈별 패키지로 | 2.0.5의 jar로 확인 |

### 🔁 다른 언어로 치면

- **Testcontainers는 여러 언어판이 있어요**: Go·.NET·Node.js·Python·Rust 등. "테스트 코드에서 컨테이너를 띄운다"는 발상이 자바에서 시작해 퍼졌어요.
- **Go**: 표준 라이브러리의 `httptest.NewServer`가 HTTP 스텁 서버를 한 줄로 띄워 줘요. 실습 ④를 언어 차원에서 지원하는 셈이에요.
- **Python(Django)**: 테스트마다 트랜잭션으로 감싸 되돌리는 `TestCase`와, 실제로 커밋하고 테이블을 비우는 `TransactionTestCase`를 나눠 둬서 3절의 두 방식을 고를 수 있어요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "H2를 PostgreSQL 모드로 쓰면 PostgreSQL을 테스트한 것이다"
> **사실**: 정렬·업서트·JSONB가 여전히 달랐어요(실측). 모드는 일부 문법을 흉내 낼 뿐이에요.

> [!bug] 🙅 흔한 오해: "통합 테스트는 느리니 최소한으로, E2E로 대신한다"
> **사실**: E2E는 더 느리고 실패 원인을 찾기 어려워요(21-03). 어댑터 하나를 진짜 DB와 붙이는 좁은 통합 테스트가 E2E보다 싸고 정확해요.

> [!bug] 🙅 흔한 오해: "롤백되는 테스트가 통과하면 커밋해도 된다"
> **사실**: 커밋 때만 일어나는 일(지연 제약, 플러시, 커밋 후 이벤트)은 롤백 테스트에서 일어나지 않아요.

### 🏭 20년차 실무 노트

- **통합 테스트는 이름으로 나누세요.** `*IT` 접미사나 `@Tag("integration")`으로 단위 테스트와 분리해, 로컬에선 단위만 빠르게, CI에선 둘 다 돌려요(Maven Failsafe·Gradle의 별도 테스트 스위트).
- **컨테이너 이미지 버전을 운영과 맞추고, 운영 업그레이드 때 함께 올리세요.** `postgres:latest`는 금지예요. 오늘 통과한 테스트가 내일 이미지가 바뀌어 깨져요(20-08의 고정).
- **CI 러너에서 Docker를 쓸 수 있게 미리 준비하세요.** Testcontainers 도입의 가장 흔한 걸림돌은 테스트 코드가 아니라 CI 환경(Docker 소켓, 권한, 사내 이미지 저장소 미러)이에요.
- **외부 API는 "스텁 서버 테스트 + 샌드박스 정기 확인"을 짝으로.** 스텁 서버는 빠르고 결정적이고, 샌드박스 확인(야간 작업)은 상대의 변경을 잡아요.

> [!danger] 🔥 실무 사고 — 테스트는 H2, 운영은 PostgreSQL, 배포 날 업서트가 터졌어요
> **증상**: 재고 동기화 기능을 배포하자 운영에서만 `ERROR: there is no unique or exclusion constraint matching the ON CONFLICT specification`이 나며 동기화가 멈췄어요. 테스트는 모두 통과했어요.
> **원인**: H2에서는 `ON CONFLICT`가 문법 오류라(4절 실측), 개발자가 테스트를 통과시키려고 저장소 코드에 "H2면 `MERGE`, 아니면 `ON CONFLICT`" 분기를 넣었어요. 테스트는 언제나 `MERGE` 경로만 돌았고, 운영의 `ON CONFLICT (sku)` 경로는 **한 번도 실행된 적이 없었어요**. 그런데 운영 테이블엔 `sku` 유일 제약이 없었고(마이그레이션 누락), `ON CONFLICT`는 그 제약을 요구했어요.
> **해결**: H2를 걷어 내고 Testcontainers로 운영과 같은 PostgreSQL 16을 띄워, 운영 마이그레이션(Flyway)을 그대로 적용하는 저장소 테스트로 바꿨어요. 바로 같은 오류가 재현됐고, 누락된 유일 제약 마이그레이션을 추가해 고쳤어요. "테스트용 DB를 위한 분기"는 금지 규칙으로 정했어요.
> **교훈**: 테스트를 통과시키려고 운영 코드에 **테스트 환경용 분기**를 넣는 순간, 운영 경로는 테스트되지 않아요. 테스트 환경을 운영에 맞춰야지, 운영 코드를 테스트 환경에 맞추면 안 돼요.

### 🎤 면접 포인트

> [!question]- Q. 테스트에서 H2 대신 Testcontainers를 쓰는 이유는 무엇인가요?
> **답변 뼈대**: H2 같은 임베디드 DB는 빠르고 설치가 필요 없지만 운영 DB와 SQL 방언과 동작이 다릅니다. 문자열 정렬 규칙, NULL 정렬 순서, 식별자의 대소문자, 업서트 문법, JSON 타입처럼 운영 DB 고유의 기능에서 결과가 달라서, H2로 통과한 테스트가 운영에서 실패할 수 있고 운영 전용 기능은 아예 테스트할 수 없습니다. Testcontainers는 운영과 같은 종류와 버전의 DB를 테스트 때 컨테이너로 띄우고, 무작위 포트로 연결 정보를 알려 주고, 끝나면 지워 주므로 이 간극을 없앱니다. 비용은 수 초의 시작 시간이라 컨테이너를 테스트 클래스나 전체 실행 단위로 공유하고, 테스트끼리는 트랜잭션 롤백이나 테이블 비우기로 격리하며, 스키마는 운영과 같은 마이그레이션으로 만듭니다.
> **꼬리 질문** → "테스트마다 트랜잭션을 롤백하는 방식의 한계는?" → 코드가 별도 트랜잭션이나 다른 스레드에서 커밋한 데이터는 되돌려지지 않고, 지연 제약 검사·플러시·커밋 후 이벤트처럼 커밋할 때만 일어나는 일이 일어나지 않아 문제를 놓칠 수 있습니다. 그런 흐름은 실제로 커밋하고 테이블을 비우는 방식으로 확인합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4.1, H2 2.2.220(데비안 패키지의 jar), PostgreSQL 16.15(우분투 패키지, ICU 콜레이션 `en-US`), 리눅스 6.18): `IntegrationLab.java`(① H2 저장소 테스트·`SQLState`·롤백, ③ `initdb`·`pg_ctl start -w`·`stop`·삭제 시간, ② 일곱 SQL을 H2 기본·H2 PostgreSQL 모드·PostgreSQL 16에, ④ `jdk.httpserver` 스텁 서버와 `HttpClient` 300 ms 타임아웃), 퀴즈 2(기본 세 번 + Serial·Parallel·ZGC·`-Xint` 동일). 
- 실행 확인(2026-12-23, JDK 25.0.5.1, Docker 29.10.1, Testcontainers 2.0.5, Ryuk 0.14.0, `postgres:16`·`postgres:16-alpine`(둘 다 16.16), pgjdbc 42.7.15, JUnit Jupiter 6.1.3): `testcontainers/`의 `TestcontainersLab`(⑤ 시작 시간·무작위 포트·Ryuk, ⑥ 두 이미지의 문자 정렬과 ICU 콜레이션, ⑦ `static`·인스턴스 `@Container`, 체크 제약의 `SQLState` 23514, ⑧ `Runtime.halt` 뒤 Ryuk 켬·끔)
- Testcontainers 문서(JUnit 5 통합, 대기 전략, Ryuk, 재사용, PostgreSQL 모듈), H2 문서(Compatibility — PostgreSQL 모드 권장 설정, `DB_CLOSE_DELAY`), PostgreSQL 16 문서(`INSERT … ON CONFLICT`, ICU 콜레이션, NULL 정렬 기본값), 스프링 부트 문서(`@ServiceConnection`)
