---
id: "08-02"
title: 레거시 Date·Calendar
part: "[[08-00_날짜와_시간_지도]]"
level: 2
since: "1.0"
checked_jdk: 25
status: review
prereq: ["[[08-01_시간이란_무엇인가]]", "[[04-20_불변_객체]]"]
aliases: [java.util.Date, Date, Calendar, GregorianCalendar, SimpleDateFormat, DateFormat, TimeZone, 레거시 날짜 API, 옛 날짜 API, SimpleDateFormat 스레드 안전, SimpleDateFormat thread safety, lenient, 관대한 날짜 계산, java.sql.Date, java.sql.Timestamp, Timestamp equals, Date.from, Date.toInstant, toZonedDateTime, GregorianCalendar.from, BuddhistCalendar, 그레고리력 전환, Julian Gregorian cutover]
tags: [java/time, level/2, interview]
---

# 08-02. 레거시 Date·Calendar — 무엇이 문제였나

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 순간과 벽시계 시각, 오프셋과 시간대를 구분했어요(08-01).
> **이 노트**에서는 자바 1.0~7 시절의 날짜 API(`Date`, `Calendar`, `SimpleDateFormat`)가 그 구분을 어떻게 뒤섞었는지 실험으로 확인해요. 1900년 기준 연도, 0부터 세는 달, 바꿀 수 있는 날짜, 그리고 **여러 스레드가 함께 쓰면 날짜가 뒤섞이는** `SimpleDateFormat`이에요. 새 코드에서는 쓰지 않지만 JDBC·오래된 라이브러리·레거시 코드에서 계속 만나므로, 함정과 **`java.time`으로 건너가는 다리**를 알아 둬요.
> **다음**은 이 실패에서 배운 새 설계예요: [[08-03_java.time_설계_철학|08-03 java.time 설계 철학]]
>
> **본편** 약 20분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2

## 1. 한 문장으로, 그리고 비유

> **`java.util.Date`는 이름과 달리 "날짜"가 아니라 시간대 없는 한 순간(1970년부터의 밀리초)을 담은 바꿀 수 있는 객체이고, `Calendar`와 `SimpleDateFormat`도 바꿀 수 있는 내부 상태를 들고 있어서, 쓰기 어렵고 여러 스레드에서 위험해요.**

> [!tip] 🏭 자바 공장 비유 — 연필로 쓴 메모지와 글자를 갈아 끼우는 활판
> 옛 날짜 부서는 순간을 **연필로 쓴 메모지**(`Date`)에 적어 돌렸어요. 메모지를 받은 사람이 지우개로 지우고 다시 쓸 수 있어서, 넘겨준 쪽의 기록까지 바뀌어요. 게다가 메모지를 소리 내 읽어 줄 때는 **읽는 사람이 서 있는 지점의 벽시계**로 읽어 줬어요(`toString`).
> 날짜를 글자로 찍는 `SimpleDateFormat`은 **활판 인쇄기**예요. 한 장을 찍을 때마다 판 위의 글자(연·월·일)를 갈아 끼우고 찍어요. 두 직원이 한 대를 동시에 쓰면, 한 사람이 글자를 반쯤 바꿨을 때 다른 사람이 찍어서 **두 날짜가 섞인** 인쇄물이 나와요.
>
> **비유가 깨지는 지점**: 실제로는 "지우개질"이 아니라 `setTime` 같은 메서드 호출이고, 활판이 섞이는 건 두 스레드가 같은 객체의 필드(`calendar`, `numberFormat`)를 동시에 바꾸기 때문이에요. 그리고 이 섞임은 **매번 일어나지 않아서**(부하가 높을 때만) 테스트에서 잘 안 잡혀요.

## 2. 왜 아직 배울까 — 피할 수 없는 경계

`java.time`은 자바 8(2014)에 나왔지만, 그 전 20년 동안의 코드와 라이브러리는 `Date`로 이야기해요. 오래된 JDBC 코드의 `java.sql.Timestamp`, 레거시 사내 라이브러리의 `Date` 파라미터, 옛 프레임워크 설정의 `SimpleDateFormat` 패턴을 지금도 매일 만나요. 그래서 목표는 두 가지예요.

1. 옛 API의 **함정을 알아보는 눈**(코드 리뷰에서 바로 잡기)
2. 경계에서 **즉시 `java.time`으로 바꾸는 법**(6절)

## 3. `Date` — 이름은 날짜, 실체는 순간

> [!example]- 🔮 예측해 보기: `new Date(2026, 10, 23)`은 몇 년 몇 월 며칠? (클릭해서 정답 확인)
> ```java
> Date d = new Date(2026, 10, 23);   // "2026년 10월 23일"을 의도
> System.out.println(d);
> ```
> **정답**: `Tue Nov 23 00:00:00 KST 3926` — **3926년 11월** 23일
> **해설**: 이 생성자의 연도는 **1900년부터 센 값**이라 2026 + 1900 = 3926년이고, 달은 **0부터** 세서 10이 11월이에요. 2026년 10월 23일을 만들려면 `new Date(126, 9, 23)`이라고 써야 했어요. 이 생성자는 자바 1.1에서 이미 deprecated됐지만 컴파일은 여전히 돼요(경고만 나요).

실습 `DateProblems.java`로 `Date`의 문제를 하나씩 봐요.

```text
① new Date(2026, 10, 23) = Tue Nov 23 00:00:00 KST 3926
   getYear() = 126  (2026년인데 126)
② 기본 시간대 Asia/Seoul → Fri Oct 23 16:30:00 KST 2026   getTime=1792740600000
② 기본 시간대 America/New_York → Fri Oct 23 03:30:00 EDT 2026   getTime=1792740600000
② 기본 시간대 UTC → Fri Oct 23 07:30:00 UTC 2026   getTime=1792740600000
③ 생성 후 원본 변경 → 회의 시작 = 0  (0이 됨!)
```

| 문제 | 무슨 일이 생기나 |
|---|---|
| **1900 기준 연도, 0 기준 달** (①) | `getYear()`가 126을 돌려줘요. 달은 0~11이라 "10월"을 쓰려면 9를 넣어야 해요 |
| **이름과 실체가 다름** (②) | 안에 든 건 `getTime()`의 밀리초 하나, 즉 08-01의 **순간**이에요. 시간대도, 날짜도 없어요. 그런데 `toString`은 **JVM 기본 시간대**로 바꿔서 찍어요. 같은 객체가 서버 설정에 따라 다른 날짜로 보여서, "이 `Date`에 시간대가 들어 있다"는 오해를 낳아요 |
| **가변** (③) | `setTime`으로 값을 바꿀 수 있어요. `final Date start` 필드여도 **참조만** 고정이라, 생성자에 넘긴 원본을 호출자가 바꾸면 객체 안의 값도 바뀌어요. 그래서 `Date`를 필드에 담을 땐 늘 **방어적 복사**(`new Date(d.getTime())`)가 필요했어요(04-20) |

③의 코드는 이래요. `final`인데도 회의 시작 시각이 바뀌었어요.

```java
static class Meeting {
    final Date start;                              // final이어도 안의 값은 바뀐다
    Meeting(Date start) { this.start = start; }   // ❌ 방어적 복사 없음
}
Date start = new Date(1792740600000L);
Meeting m = new Meeting(start);
start.setTime(0);                                  // 호출자가 원본을 바꾸면 m.start도 0
```

**핵심 정리** — `Date`는 순간(밀리초 하나)을 담은 **가변** 객체. 연도는 1900 기준, 달은 0 기준. `toString`은 기본 시간대로 찍을 뿐 객체에 시간대는 없다.

## 4. `Calendar` — 고치려다 더 복잡해진 계산기

자바 1.1은 `Date`의 날짜 계산 메서드들을 deprecated하고, 계산은 **`Calendar`** 가 맡게 했어요. 시간대와 로캘을 받아 "몇 년 몇 월 며칠"을 계산하는 범용 계산기예요. 하지만 새 문제가 생겼어요.

```text
④ Calendar.OCTOBER = 9, set(2026, 1, 30) → 2026-03-02 (2월 30일이 3월 2일로)
   setLenient(false) → java.lang.IllegalArgumentException: MONTH: 1 -> 2
⑤ th-TH 로캘: BuddhistCalendar, YEAR = 2569 / ko-KR: GregorianCalendar
```

- **달은 여전히 0부터**예요. `Calendar.OCTOBER`의 값이 9예요. 상수를 쓰면 괜찮지만, 숫자로 쓰는 순간 한 달씩 틀려요.
- **관대한(lenient) 계산이 기본**이에요. 2월 30일을 넣으면 오류 대신 조용히 **3월 2일**로 넘겨요. 사용자 입력 검증에서 `13월 45일`이 통과하는 이유예요. `setLenient(false)`로 엄격하게 할 수 있지만, 오류는 값을 넣을 때가 아니라 **읽을 때**(`getTime()`) 터지고 메시지도 알아보기 어려워요.
- **`Calendar.getInstance()`는 로캘에 따라 다른 달력**을 줘요. 태국어 로캘이면 불기 연도의 `BuddhistCalendar`가 와서 `YEAR`가 **2569**예요. 서버 기본 로캘이 바뀌면 연도가 543년 튀는 거죠.
- 그리고 `Date`처럼 **가변**이고, 밀리초와 필드 배열(연·월·일…) 두 표현을 함께 들고 필요할 때 서로 맞춰 계산하는 **무거운 객체**예요(🔬 지연 계산).

**핵심 정리** — `Calendar`도 달은 0부터, 잘못된 날짜를 조용히 넘기는 lenient가 기본, 로캘에 따라 달력이 바뀌고, 가변이며 무겁다.

## 5. `SimpleDateFormat` — 함께 쓰면 날짜가 섞인다

옛 코드에서 가장 흔한 실수는 **포맷터를 `static`으로 하나 만들어 공유**하는 거예요. "매번 만들면 비싸니까 재사용하자"는 좋은 의도였죠. 실습 `SdfRace.java`는 8개 스레드가 같은 포맷터로 4가지 날짜를 각 2만 번씩 파싱하고 다시 포맷해서, 원래 문자열이 돌아오는지 세요.

```text
== 1회차
   SimpleDateFormat 공유 : 16만 번 중 틀린 결과 36215, 예외 2349 [2000-02-29→1999-12-31, 2026-01-15→2026-01-23, NumberFormatException, 2026-01-15→2028-07-15, 1999-12-31→0001-12-31]
   DateTimeFormatter 공유: 16만 번 중 틀린 결과 0, 예외 0
== 2회차
   SimpleDateFormat 공유 : 16만 번 중 틀린 결과 33426, 예외 361 [1999-12-31→1999-12-15, 2000-02-29→2000-02-31, ArrayIndexOutOfBoundsException]
   DateTimeFormatter 공유: 16만 번 중 틀린 결과 0, 예외 0
```

- 결과의 **약 20%가 다른 날짜**로 바뀌었어요. `2000-02-29`가 `1999-12-31`(다른 스레드의 입력)로, `2026-01-15`가 입력에 없던 조합(`2026-01-23`, `2028-07-15`)으로 섞였어요. 가끔은 `NumberFormatException`, `ArrayIndexOutOfBoundsException` 같은 엉뚱한 예외도 나요.
- 횟수는 **실행마다 달라요**(36215 → 33426 → 31208). 스레드가 하나거나 부하가 낮으면 거의 안 나타나서, 개발·테스트 환경에서는 멀쩡하다가 운영의 피크 시간에만 터져요.
- 같은 조건에서 `java.time`의 `DateTimeFormatter`는 **0건**이에요. 불변 객체라 공유해도 안전해요(08-07).

**왜 섞일까요?** `SimpleDateFormat`은 부모 클래스 `DateFormat`에서 물려받은 `Calendar calendar`와 `NumberFormat numberFormat` 필드를 **작업 공간**으로 써요. 포맷할 때는 `calendar.setTime(date)`로 날짜를 넣고 연·월·일을 하나씩 꺼내 쓰는데, 그 사이에 다른 스레드가 `setTime`을 하면 앞부분은 내 날짜, 뒷부분은 남의 날짜가 돼요. Javadoc에도 "Date formats are not synchronized. 스레드마다 따로 만들라"고 적혀 있어요.

> [!warning] ⚠️ 함정: `static final SimpleDateFormat`은 코드 리뷰에서 바로 고치세요
> `final`은 참조만 고정할 뿐, 객체 안의 작업 공간은 계속 바뀌어요(③의 `Date`와 같은 이야기). 고치는 방법은 셋이에요.
> 1. **`DateTimeFormatter`로 바꾸기**(가장 좋아요, 불변이라 `static final` 공유 OK) — 값도 `LocalDate` 등으로 바꿔요
> 2. 바꿀 수 없다면 **호출할 때마다 `new SimpleDateFormat(...)`** — 생각보다 싸요
> 3. `ThreadLocal<SimpleDateFormat>` — 스레드마다 하나씩. 스레드 풀에서는 정리 문제가 있어서(13-14) 최후의 수단이에요
> `synchronized`로 감싸는 방법도 있지만 모든 요청이 한 줄로 서서 병목이 돼요.

**핵심 정리** — `SimpleDateFormat`은 내부 `Calendar`를 작업 공간으로 쓰는 가변 객체라, 공유하면 날짜가 섞이고 엉뚱한 예외가 난다. 부하에서만 드러난다. `DateTimeFormatter`(불변)로 바꾼다.

## 6. `java.time`으로 건너가는 다리

자바 8은 옛 타입에 **변환 메서드**를 추가했어요. 원칙은 하나예요. **레거시 API와 만나는 경계에서 즉시 `java.time`으로 바꾸고, 안쪽 코드는 `java.time`만 쓴다.** 실습 `Bridge.java`예요.

```text
① Date → Instant: 2026-10-23T07:30:00Z, 되돌리기 equals: true
② GregorianCalendar → 2026-10-23T16:30+09:00[Asia/Seoul], 되돌리기 Asia/Seoul
③ TimeZone → ZoneId: America/New_York, ZoneId → TimeZone: Asia/Seoul
④ Timestamp → Instant 2026-10-23T07:30:00Z, → LocalDateTime(기본 시간대) 2026-10-23T16:30, sql.Date → LocalDate 2026-10-23
⑤ legacy.equals(ts) = true, ts.equals(legacy) = false  ← equals 계약 위반(04-17)
```

| 옛 타입 | 실체 | 짝이 되는 `java.time` | 변환 |
|---|---|---|---|
| `java.util.Date` | 순간 | `Instant` | `date.toInstant()` / `Date.from(instant)` |
| `GregorianCalendar` | 순간 + 시간대 | `ZonedDateTime` | `cal.toZonedDateTime()` / `GregorianCalendar.from(zdt)` |
| `TimeZone` | 시간대 | `ZoneId` | `tz.toZoneId()` / `TimeZone.getTimeZone(zoneId)` |
| `java.sql.Timestamp` | 순간(나노초까지) | `Instant` / `LocalDateTime` | `ts.toInstant()`, `ts.toLocalDateTime()` / `Timestamp.from(instant)`, `Timestamp.valueOf(localDateTime)` |
| `java.sql.Date` | 날짜(로 쓰려는 순간) | `LocalDate` | `d.toLocalDate()` / `java.sql.Date.valueOf(localDate)` |

- 짝을 맞출 때는 **실체**를 보세요. `Date`의 실체는 순간이라 `LocalDateTime`이 아니라 `Instant`가 짝이에요. `LocalDateTime`으로 가려면 시간대를 **명시적으로** 골라야 해요(`instant.atZone(zone).toLocalDateTime()`).
- ④의 `Timestamp.toLocalDateTime()`처럼 **기본 시간대를 몰래 쓰는** 변환이 있어요. 서버 시간대가 바뀌면 결과가 달라져요(08-09).
- ⑤처럼 `Timestamp`는 `Date`를 상속했지만 `equals`가 대칭이 아니에요(`Timestamp` Javadoc이 직접 경고해요). 같은 컬렉션에 섞어 넣지 마세요.
- JDBC 4.2(자바 8)부터는 `rs.getObject(col, LocalDateTime.class)`, `ps.setObject(i, offsetDateTime)`처럼 **`java.time`을 직접 주고받을 수 있어서**, `java.sql.Timestamp`를 거칠 필요가 점점 줄었어요 → [[23-01_JDBC_아키텍처|23-01 JDBC 아키텍처]]

**핵심 정리** — 경계에서 즉시 변환. `Date`↔`Instant`, `Calendar`↔`ZonedDateTime`, `TimeZone`↔`ZoneId`, `sql.Date`↔`LocalDate`. 기본 시간대를 몰래 쓰는 변환을 조심한다.

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `Date`의 실체는 **순간**(에포크 밀리초). 시간대 없음, `toString`만 기본 시간대로 찍음
> 2. 연도는 1900 기준(`getYear()` = 126), 달은 0 기준(`Calendar.OCTOBER` = 9). 대부분의 메서드가 1.1에서 deprecated
> 3. `Date`·`Calendar`는 **가변** → 필드에 담을 땐 방어적 복사, `final`로도 막을 수 없음
> 4. `Calendar`는 lenient가 기본(2월 30일 → 3월 2일), 로캘에 따라 다른 달력(태국 → 불기 2569년)
> 5. `SimpleDateFormat`은 스레드 안전하지 않음 → 공유하면 날짜가 섞임(부하에서만). `DateTimeFormatter`로
> 6. 경계에서 즉시 `java.time`으로: `toInstant`·`Date.from`·`toZonedDateTime`·`toZoneId`·`toLocalDate`

## 8. ✅ 스스로 설명해 보기

- [ ] `Date`가 "날짜"가 아니라 "순간"인 이유와 `toString`이 오해를 부르는 이유를 말할 수 있다
- [ ] `SimpleDateFormat`을 공유하면 안 되는 이유를 내부 구조로 설명할 수 있다
- [ ] `final Date` 필드가 불변이 아닌 이유를 말할 수 있다
- [ ] 레거시 타입 다섯 가지를 각각 어떤 `java.time` 타입으로 바꾸는지 말할 수 있다

> [!example]- 🧩 퀴즈 1: 출력은? (클릭해서 정답 확인)
> ```java
> Calendar c = Calendar.getInstance(TimeZone.getTimeZone("Asia/Seoul"));
> c.clear();
> c.set(2026, 12, 1);
> System.out.printf("%tF %d%n", c, c.get(Calendar.MONTH));
> ```
> **정답**: `2027-01-01 0`
> **해설**: 달이 0부터라 12는 "13번째 달"이에요. lenient 기본값 때문에 오류 없이 다음 해 1월로 넘어가고, 그 1월의 `MONTH` 값은 0이에요. "12월 1일"을 의도했다면 `c.set(2026, Calendar.DECEMBER, 1)`(= 11)이라고 써야 해요.

> [!example]- 🧩 퀴즈 2: 이 코드 리뷰, 무엇을 지적할까? (클릭해서 정답 확인)
> ```java
> @Service
> public class OrderService {
>     private static final SimpleDateFormat FMT = new SimpleDateFormat("yyyy-MM-dd");
>     public String orderDay(Order o) { return FMT.format(o.getCreatedAt()); }   // createdAt은 Date
> }
> ```
> **정답**: 두 가지예요. ① 스프링 서비스는 **싱글턴**이라 여러 요청 스레드가 `FMT`를 동시에 써요. `SimpleDateFormat`은 스레드 안전하지 않아서 부하가 몰리면 다른 주문의 날짜가 찍히거나 예외가 나요. ② 패턴에 시간대가 없어서 **JVM 기본 시간대**로 날짜를 잘라요. 서버 시간대가 UTC면 한국 시각 새벽 0~9시 주문이 전날로 찍혀요.
> **해설**: `private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");`로 바꾸고, `o.getCreatedAt().toInstant().atZone(ZoneId.of("Asia/Seoul"))`처럼 **시간대를 명시**해서 포맷하세요. 둘 다 `java.time`으로 바꾸면 한 번에 해결돼요.

> [!success] ➡️ 다음 노트
> [[08-03_java.time_설계_철학|08-03 java.time 설계 철학]] — 이 실패들을 겪은 뒤 `java.time`은 어떤 원칙으로 다시 설계됐을까요? 불변, "개념마다 타입 하나", 그리고 Joda-Time의 교훈이에요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`Date`의 두 필드, `SimpleDateFormat`이 섞이는 지점, `Calendar`의 지연 계산, 1582년의 사라진 열흘) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/08-02/` (`DateProblems.java`, `SdfRace.java`, `Bridge.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/08-02
> javac -d out *.java
> java -cp out DateProblems
> java -cp out SdfRace          # 틀린 결과 수는 실행마다 달라요
> java -cp out Bridge
> ```
> **변형 과제**
> 1. `SdfRace`의 스레드 수를 1로 바꿔 보세요. 틀린 결과가 0이 돼요. "단일 스레드 테스트로는 못 잡는다"는 걸 확인해요.
> 2. `SdfRace`에서 `SDF`를 `ThreadLocal.withInitial(() -> new SimpleDateFormat("yyyy-MM-dd"))`로 바꿔 보세요. 역시 0이 돼요.
> 3. `DateProblems`를 `java -Duser.timezone=UTC -cp out DateProblems`로 실행해 ①의 출력이 어떻게 바뀌는지 보세요.

### 🔬 내부 동작

#### `Date`의 두 필드

JDK 25의 `java.util.Date`는 이렇게 생겼어요.

```java
private transient long fastTime;              // 에포크 밀리초 — 이게 실체
private transient BaseCalendar.Date cdate;     // 연·월·일 등으로 풀어 둔 캐시(필요할 때만)
```

평소에는 `fastTime` 하나만 써요. `getYear()` 같은 deprecated 메서드를 부르면 그때 기본 시간대로 연·월·일을 계산해 `cdate`에 담아 둬요. 즉 `Date` 안의 "날짜"는 **기본 시간대에 기댄 계산 결과**일 뿐이에요. `toString()`도 같은 식으로 기본 시간대를 써서 `EEE MMM dd HH:mm:ss zzz yyyy` 형식으로 찍어요(실습의 `KST`, `EDT`가 그 `zzz`예요). 직렬화는 `fastTime`만 써요(`writeObject`에서 `getTimeImpl()`을 `long`으로 저장).

#### `SimpleDateFormat`이 섞이는 지점

`format(Date)`의 흐름을 단순화하면 이래요(`java.text.SimpleDateFormat`, JDK 25).

```java
private StringBuf format(Date date, StringBuf toAppendTo, FieldDelegate delegate) {
    calendar.setTime(date);                       // ① 공유 필드에 내 날짜를 넣고
    for (패턴의 각 글자) {
        subFormat(..., calendar.get(필드) ...);    // ② 연·월·일을 하나씩 꺼내 쓴다
    }
}
```

①과 ② 사이, 또는 ②의 반복 중간에 다른 스레드가 같은 `calendar`에 `setTime`을 하면, 내 결과에 남의 연도나 일이 섞여요. 실습의 `2026-01-15→2026-01-23`이 바로 앞부분은 내 것, 뒷부분은 남의 것인 경우예요. 숫자를 쓰고 읽는 `numberFormat`(`DecimalFormat`)도 내부 버퍼(`DigitList`)를 공유해서, 버퍼가 엉키면 `NumberFormatException`이나 `ArrayIndexOutOfBoundsException`처럼 **날짜와 무관해 보이는 예외**가 나요. `parse`도 `CalendarBuilder`로 값을 모은 뒤 공유 `calendar`에 반영하므로 같은 문제가 있어요.

#### `Calendar`의 지연 계산

`Calendar`는 "에포크 밀리초(`time`)"와 "필드 배열(`fields[]`: 연, 월, 일, 시…)" 두 표현을 함께 들고, 어느 쪽이 최신인지를 `isTimeSet`, `areFieldsSet` 같은 플래그로 관리해요. `set(MONTH, 1)`은 필드만 바꾸고 표시만 해 둬요. 실제 계산(`computeTime()`)은 `getTime()`이나 `get()`을 부를 때 일어나요. 그래서 lenient가 꺼져 있어도 잘못된 값이 **`set` 시점이 아니라 읽는 시점에** 예외가 되고(실습 ④), 메시지도 `MONTH: 1 -> 2`처럼 "계산 결과 필드가 바뀌었다"는 형태예요. 여러 필드를 바꾸면 순서에 따라 결과가 달라지는 미묘한 동작도 이 구조에서 나와요.

#### 1582년 10월의 사라진 열흘

```text
⑥ GregorianCalendar 1582-10-10 → 1582-10-20  /  java.time LocalDate.of(1582,10,10) = 1582-10-10
```

유럽은 1582년 10월 4일(율리우스력) 다음 날을 10월 15일(그레고리력)로 정해 열흘을 건너뛰었어요. `GregorianCalendar`는 이름과 달리 **전환 이전은 율리우스력, 이후는 그레고리력**으로 계산하는 하이브리드라, 10월 5~14일은 존재하지 않는 날이고 lenient 계산이 10일을 20일로 밀었어요. 반면 `java.time`은 그레고리력 규칙을 과거로 그대로 늘린 **ISO 달력(proleptic Gregorian)** 이라 1582-10-10이 그대로 있어요. 오래된 날짜(족보, 역사 데이터)를 두 API 사이에서 변환하면 **열흘씩 어긋날 수 있다**는 뜻이에요. 일반 업무 데이터에서는 만날 일이 없어요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | `java.util.Date`(날짜 계산·파싱 메서드까지 포함) | JDK 1.0 |
| 1.1 | `Calendar`·`GregorianCalendar`·`TimeZone`·`DateFormat`·`SimpleDateFormat` 추가, `Date`의 연·월·일 생성자와 `getYear`류 대부분 deprecated | JDK 1.1 |
| 1.1 | `java.sql.Date`·`Time`·`Timestamp`(JDBC 1.0) | JDBC |
| 6 | `Calendar.getInstance`가 `ja_JP_JP` 로캘에 일본 연호 달력 제공 | JDK 6 |
| 8 | `java.time`(JSR 310) + 다리 메서드: `Date.from`/`toInstant`, `GregorianCalendar.from`/`toZonedDateTime`, `TimeZone.toZoneId`, `Timestamp.from`/`toInstant`/`valueOf(LocalDateTime)`/`toLocalDateTime`, `java.sql.Date.valueOf(LocalDate)`/`toLocalDate` | JSR 310 |
| 8 | JDBC 4.2: `setObject`/`getObject`로 `java.time` 직접 주고받기 | JDBC 4.2 |

`Date`·`Calendar`는 deprecated되지 않았어요(너무 널리 쓰여서). 다만 새 코드에서 쓸 이유는 없어요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`Date`를 출력하면 KST가 나오니 `Date`에 시간대가 들어 있다"
> **사실**: `Date`에는 밀리초 하나뿐이에요. `KST`는 `toString`이 **출력하는 순간의 JVM 기본 시간대**를 붙인 거예요. 같은 객체를 기본 시간대가 UTC인 서버에서 출력하면 `UTC`가 붙고 시각도 9시간 달라요(실습 ②).

> [!bug] 🙅 흔한 오해: "`java.sql.Date`는 시간이 없는 날짜 타입이다"
> **사실**: `java.sql.Date`는 `java.util.Date`를 상속한, 여전히 **밀리초를 담는 순간**이에요. "시간 부분은 기본 시간대 기준 0시로 맞춰 둔다"는 **관례**가 있을 뿐이에요. 그래서 기본 시간대가 다른 JVM 사이에서 주고받으면 날짜가 하루 밀리기도 해요. 진짜 "시간 없는 날짜"는 `LocalDate`예요.

> [!bug] 🙅 흔한 오해: "`SimpleDateFormat`은 `synchronized`로 감싸면 그만이다"
> **사실**: 정확성은 지켜지지만, 모든 요청이 포맷터 하나 앞에 줄을 서요. 날짜 포맷이 많은 API 서버에서는 눈에 띄는 병목이 돼요. 불변인 `DateTimeFormatter`가 정답이에요.

### 🏭 20년차 실무 노트

- **"`java.util.Date` 금지" 린트 규칙을 거세요.** 새 코드에서 `Date`·`Calendar`·`SimpleDateFormat`이 들어오지 못하게 ArchUnit·Checkstyle·ErrorProne으로 막고, 경계(외부 라이브러리, 레거시 DAO)에만 예외를 둬요.
- **경계에 변환 계층을 두세요.** 레거시 라이브러리가 `Date`를 요구하면, 그 호출을 감싸는 어댑터 안에서만 `Date.from(instant)`를 쓰고 바깥에는 `Instant`만 노출해요. 변환이 코드 곳곳에 흩어지면 시간대 버그가 숨을 곳이 늘어나요.
- **레거시 마이그레이션은 "타입부터, 의미 확인과 함께".** `Date` 필드를 바꿀 때 먼저 "이건 순간인가, 날짜인가, 벽시계 시각인가"를 정해요. 생일 같은 날짜를 `Date`로 담아 두던 코드는 `LocalDate`로, 이벤트 발생 시각은 `Instant`로 가야 해요(08-04·08-05).
- **Apache Commons Lang의 `FastDateFormat`** 은 스레드 안전한 `SimpleDateFormat` 대체품으로 레거시 코드에서 자주 보여요. 새 코드라면 `DateTimeFormatter`가 표준이에요.

> [!danger] 🔥 실무 사고 — "주문 날짜가 가끔 엉뚱한 날로 저장돼요"
> **증상**: 하루 수십 건, 주문 목록의 "주문일"이 다른 주문의 날짜로 찍히거나 `2026-02-31` 같은 있을 수 없는 날짜가 보였어요. 간헐적으로 `NumberFormatException: multiple points`도 로그에 남았어요. 개발 환경에서는 한 번도 재현되지 않았어요.
> **원인**: 공통 유틸 클래스에 `public static final SimpleDateFormat DATE_FMT`가 있었고, 모든 요청 스레드가 이걸로 파싱·포맷했어요. 점심·저녁 피크에만 동시 호출이 겹쳐 내부 `calendar`가 섞였어요(실습과 같은 현상).
> **해결**: 즉시 조치로 호출마다 `new SimpleDateFormat`을 쓰게 바꾸고, 이후 타입을 `LocalDate`·`Instant`로 옮기면서 `DateTimeFormatter` 상수로 바꿨어요. 이미 잘못 저장된 날짜는 주문 생성 이벤트 로그(원본 타임스탬프)로 복구했어요.
> **교훈**: "스레드 안전하지 않은 가변 객체를 `static`으로 공유"는 부하에서만 터지는 대표 버그예요. Javadoc의 "not synchronized" 한 줄을 확인하는 습관, 그리고 이런 클래스를 린트로 막는 규칙이 재발을 막아요(13-13).

### 🎤 면접 포인트

> [!question]- Q. `SimpleDateFormat`이 스레드 안전하지 않은 이유와 해결 방법은?
> **답변 뼈대**: `SimpleDateFormat`은 부모인 `DateFormat`의 `Calendar`와 `NumberFormat` 필드를 포맷·파싱 중의 작업 공간으로 씁니다. 예를 들어 `format`은 공유 `calendar`에 `setTime`을 한 뒤 필드를 하나씩 읽는데, 그 사이 다른 스레드가 `setTime`을 하면 결과가 섞이거나 내부 버퍼가 엉켜 엉뚱한 예외가 납니다. 해결은 불변이고 스레드 안전한 `java.time.format.DateTimeFormatter`로 바꾸는 것이고, 레거시 코드에서 당장 바꿀 수 없다면 호출마다 새로 만들거나 `ThreadLocal`로 스레드별 인스턴스를 씁니다. `synchronized`는 병목이 되어 권하지 않습니다.
> **꼬리 질문** → "`java.util.Date`의 설계 문제는?" → 이름과 달리 시간대 없는 순간(에포크 밀리초)을 담는데 `toString`이 기본 시간대로 출력해 혼동을 주고, 가변이라 방어적 복사가 필요하며, 연도는 1900 기준·월은 0 기준이라 실수가 잦았습니다. 그래서 자바 8에서 불변이고 개념별로 타입이 나뉜 `java.time`이 도입됐습니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4.1): `DateProblems.java`(①\~⑥, 3926년, 기본 시간대별 `toString`, 가변 필드, lenient 3월 2일과 `MONTH: 1 -> 2`, `BuddhistCalendar` 2569, 1582-10-10 → 10-20), `SdfRace.java`(8스레드 × 2만 번, 틀린 결과 31,208\~36,215·예외 184\~2,349, `DateTimeFormatter` 0건, 3회), `Bridge.java`(①\~⑤), 예측·퀴즈 코드
- JDK 25 소스: `java.text.DateFormat`(`protected Calendar calendar`, `protected NumberFormat numberFormat`, "Date formats are not synchronized"), `java.text.SimpleDateFormat#format`(`calendar.setTime`), `java.util.Date`(`fastTime`, `cdate`)
- `java.sql.Timestamp` Javadoc(`equals`가 `Date.equals`와 대칭이 아님), `java.util.GregorianCalendar` Javadoc(율리우스력–그레고리력 전환 1582-10-15), JSR 310 · JDBC 4.2
