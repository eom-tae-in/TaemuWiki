---
id: "08-08"
title: Clock
part: "[[08-00_날짜와_시간_지도]]"
level: 3
since: "8"
checked_jdk: 25
status: review
prereq: ["[[08-05_Instant·ZonedDateTime·OffsetDateTime]]", "[[07-15_Objects·System·Runtime]]"]
aliases: [Clock, InstantSource, 시계 주입, 시간 주입, 테스트 가능한 시간, testable time, now(clock), Clock.fixed, Clock.offset, Clock.tick, Clock.tickMillis, Clock.systemUTC, Clock.systemDefaultZone, Clock.system, 고정 시계, 조작 가능한 시계, MutableClock, 시간 의존성, 시간 경계 테스트, Instant.now 정밀도]
tags: [java/time, java/design, level/3]
---

# 08-08. Clock — "지금"을 주입하는 테스트 가능한 시간 설계

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 시점·양·문자열을 다루는 타입들을 모두 봤어요(08-04~08-07). 그 코드 곳곳에는 `LocalDate.now()`, `Instant.now()`가 있었죠. 벽시계와 단조 시계의 차이는 07-15에서 봤고요.
> **이 노트**에서는 그 "지금"을 **코드 밖에서 넣어 주는** 방법인 **`Clock`** 을 다뤄요. `now()`를 직접 부르면 왜 테스트가 어려워지는지, 고정 시계·앞당긴 시계·잘린 시계를 어떻게 쓰는지, 테스트에서 시간을 **앞으로 감는** 시계를 어떻게 만드는지, 그리고 시계의 **시간대가 "오늘"을 정한다**는 점을 실험으로 확인해요.
> **다음**은 08장의 총정리, 실제로 자주 터지는 시간대 버그들이에요: [[08-09_시간대_버그_사례집|08-09 시간대 버그 사례집]]
>
> **본편** 약 20분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3

## 1. 한 문장으로, 그리고 비유

> **`Clock`은 "지금이 언제이고 어느 시간대인가"를 알려 주는 객체이고, 코드가 `now()`를 직접 부르는 대신 `Clock`을 받아 `now(clock)`을 부르게 하면 운영에서는 진짜 시계를, 테스트에서는 원하는 순간에 멈춘 시계를 꽂을 수 있어요.**

> [!tip] 🏭 자바 공장 비유 — 벽에 박힌 시계 vs 꽂아 쓰는 시계
> 공장 직원이 **벽에 박힌 시계**(`LocalDate.now()`)만 보고 일하면, 검사관은 "12월 31일 23시 59분에 직원이 제대로 하는지" 확인하려고 그 시각까지 기다려야 해요. 대신 작업대마다 **꽂아 쓰는 탁상시계**(`Clock`)를 두면, 평소에는 본사 마스터 시계에 연결된 시계를 꽂고, 검사할 때는 바늘을 원하는 시각에 고정한 시계나 손으로 돌릴 수 있는 시계를 꽂으면 돼요. 직원(코드)은 바뀌지 않고 시계만 바뀌어요.
>
> **비유가 깨지는 지점**: `Clock`은 **벽시계** 쪽이에요. 경과 시간·타임아웃을 재는 스톱워치(`System.nanoTime`)는 `Clock`에 들어 있지 않아요(07-15). 그리고 탁상시계에는 **시간대 다이얼**이 붙어 있어서, 같은 순간이라도 다이얼에 따라 "오늘"이 달라져요(4절).

## 2. 왜 필요할까 — `now()`는 숨은 의존성이다

쿠폰 만료 판정을 이렇게 짰다고 해 봐요.

```java
// ❌ 숨은 의존성: 테스트에서 '오늘'을 바꿀 수 없다
boolean isExpired(LocalDate expiry) { return LocalDate.now().isAfter(expiry); }
```

이 메서드는 입력(`expiry`)만 보면 순수 함수 같지만, 실제로는 **보이지 않는 입력(현재 시각)** 을 하나 더 받아요. 그래서 이런 걸 테스트할 수 없어요.

- **경계**: "12월 31일 23:59:59에는 유효, 1초 뒤에는 만료"
- **특정 날짜**: 연말(`YYYY`, 08-07), 윤일, 서머타임 전환일(08-01)
- **시간의 흐름**: "30분 뒤 토큰이 만료되는가"

테스트가 실행되는 날에 따라 결과가 바뀌는 테스트(**깜빡이는 테스트**)도 생겨요. 자정 무렵 CI에서만 실패하는 테스트가 대표적이에요.

## 3. `Clock`의 종류

실습 `Clocks.java`예요.

```text
① systemUTC zone = Z, system(Asia/Seoul) zone = Asia/Seoul, systemDefaultZone zone = Asia/Seoul
② fixed: Instant.now = 2026-12-31T14:59:59Z, LocalDate.now = 2026-12-31, LocalDateTime.now = 2026-12-31T23:59:59, ZonedDateTime.now = 2026-12-31T23:59:59+09:00[Asia/Seoul]
   같은 순간, UTC 시계로: LocalDateTime.now = 2026-12-31T14:59:59  ← 벽시계가 9시간 다름
③ offset +1일 → 2027-01-01T23:59:59, +1초 → 2027-01-01T00:00 (해가 바뀜)
④ tickSeconds → 2026-10-23T07:31:42Z, tickMinutes → 2026-10-23T07:31:00Z, 마이크로초 → 2026-10-23T07:31:42.987654Z
```

| 시계 | 하는 일 | 쓰는 곳 |
|---|---|---|
| `Clock.systemUTC()` / `Clock.system(zone)` | 진짜 현재 순간 + 지정한 시간대 | 운영 코드에 주입 |
| `Clock.systemDefaultZone()` | 진짜 현재 순간 + **만드는 순간의** JVM 기본 시간대 | 인자 없는 `now()`가 내부에서 쓰는 것 |
| `Clock.fixed(instant, zone)` | **항상 같은 순간** | 테스트: 특정 날짜·경계 |
| `Clock.offset(clock, duration)` | 기준 시계를 일정량 앞당기거나 늦춤 | 테스트·시뮬레이션: "내일이라고 치고" |
| `Clock.tick(clock, duration)` / `tickMillis`(9+) | 정해진 단위로 **잘린** 시각 | 정밀도를 DB·외부 시스템과 맞출 때 |

- 모든 `now()`에는 **`now(Clock)` 버전**이 있어요. `Instant.now(clock)`, `LocalDate.now(clock)`, `ZonedDateTime.now(clock)` … `LocalDate.now()`·`ZonedDateTime.now()`처럼 인자 없는 `now()`는 사실 `now(Clock.systemDefaultZone())`이에요(`Instant.now()`만은 시간대가 필요 없으니 시스템 UTC 시계를 써요).
- ②처럼 시계 하나가 **순간과 시간대를 함께** 들고 있어요. 같은 고정 순간이라도 시간대를 UTC로 바꾸면 벽시계가 9시간 달라져요.
- ③의 `offset`은 기준 시계를 따라 흐르면서 일정량만 어긋나요. 고정 시계를 기준으로 쓰면 "1초 뒤 해가 바뀌는 순간"을 바로 만들 수 있어요.

**핵심 정리** — `Clock` = 순간 + 시간대. 운영은 `system(zone)`, 테스트는 `fixed`·`offset`. 모든 `now()`에 `now(clock)`이 있다.

## 4. 시계를 주입하는 설계

시계를 생성자로 받아 `now(clock)`만 부르게 바꿔요. 실습 `Testable.java`예요.

```java
// ✅ 시계를 주입받는다 (운영: Clock.system(서울), 테스트: 고정·조작 가능한 시계)
static class Coupon {
    private final Clock clock;
    Coupon(Clock clock) { this.clock = clock; }
    boolean isExpired(LocalDate expiry) { return LocalDate.now(clock).isAfter(expiry); }
}
```

이제 테스트에서 **경계를 정확히** 찍을 수 있어요. 아래 `MutableClock`은 테스트에서 시간을 앞으로 감을 수 있게 `Clock`을 상속한 작은 클래스예요(🔬 더 깊이).

```text
① 12/31 23:59:59 만료? false → 1초 뒤(2027-01-01T00:00) 만료? true
② 같은 순간, UTC 시계의 오늘 = 2026-12-31 → 만료? false  (서버 시간대에 기대면 한국 사용자에게 9시간 늦게 만료)
```

①은 "만료일 당일 마지막 1초까지는 유효"라는 규칙을 1초 단위로 확인해요. ②가 더 중요해요. 같은 순간(서울 1월 1일 0시)이라도 **시계의 시간대가 UTC면 "오늘"은 아직 12월 31일**이라 만료되지 않아요. 한국 사용자의 쿠폰이 9시간 늦게 만료되는 거죠. `LocalDate.now()`처럼 시간대를 안 쓰는 호출은 **서버 기본 시간대**를 "오늘"의 기준으로 쓰는데, 컨테이너 기본값은 보통 UTC예요(08-09). 주입하는 시계에 **업무 기준 시간대**(`Clock.system(ZoneId.of("Asia/Seoul"))`)를 담아 두면 이 문제가 사라져요.

> [!example]- 🔮 예측해 보기: 고정 시계에서 "1초 뒤"를 만들면? (클릭해서 정답 확인)
> ```java
> Clock fixed = Clock.fixed(Instant.parse("2026-12-31T14:59:59Z"), ZoneId.of("Asia/Seoul"));
> System.out.println(LocalDateTime.now(fixed) + " → " + LocalDateTime.now(Clock.offset(fixed, Duration.ofSeconds(1))));
> ```
> **정답**: `2026-12-31T23:59:59 → 2027-01-01T00:00`
> **해설**: UTC 14:59:59는 서울 23:59:59이고, 1초 앞당긴 시계는 서울의 새해 0시예요. 연말 정산, "올해의 마지막 주문", `YYYY` 버그(08-07) 같은 경계를 이렇게 바로 만들어 테스트해요. (`LocalDateTime.toString`은 0초를 생략해서 `00:00`으로 찍혀요.)

### 순간만 필요하면 `InstantSource`(17+)

```text
③ 토큰 만료 = 2026-10-23T08:00:00Z, Clock도 InstantSource? true
```

토큰 만료처럼 **시간대가 필요 없는** 코드는 `Clock`보다 좁은 인터페이스 **`InstantSource`** 를 받으면 돼요. `instant()`(와 `millis()`, 시간대를 붙여 `Clock`으로 바꾸는 `withZone`)만 있어서 "이 코드는 순간만 쓴다"는 게 타입에 드러나요. `Clock`이 `InstantSource`를 구현하니 운영에서는 `Clock`을 그대로 넘겨도 되고, 테스트에서는 `InstantSource.fixed(…)`를 넘겨요.

**핵심 정리** — `now()` 대신 생성자로 받은 `Clock`의 `now(clock)`. 시계의 시간대가 "오늘"을 정하니 업무 기준 시간대를 담아 주입한다. 순간만 필요하면 `InstantSource`.

## 5. 기본 시간대는 언제 읽힐까

```text
④ 같은 순간 2026-10-23T20:00Z, 기본 시간대 서울 → 2026-10-24, 뉴욕 → 2026-10-23
   기본 시간대를 바꾼 뒤: 미리 만든 시계 Asia/Seoul, 새로 만든 시계 America/New_York
```

- 인자 없는 `LocalDate.now()`는 **부를 때마다** `Clock.systemDefaultZone()`을 새로 만들어 그 순간의 기본 시간대를 읽어요. 그래서 누군가 실행 중에 `TimeZone.setDefault(…)`를 부르면 그 뒤의 모든 `now()`가 바뀌어요.
- 반면 **미리 만들어 둔** `Clock.systemDefaultZone()` 객체는 **만든 순간의 시간대**를 붙잡고 있어요. 기본 시간대에 기대는 시계를 빈(bean)으로 만들어 두면, 앱 시작 시점의 시간대로 고정되는 셈이에요.
- 결론은 같아요. 기본 시간대에 기대지 말고, **시간대를 명시한 시계**를 주입해요.

> [!warning] ⚠️ 함정: `Clock`으로 경과 시간을 재지 마세요
> `Clock.systemUTC().millis()`는 `System.currentTimeMillis()`와 같은 **벽시계**예요. NTP 보정으로 거꾸로 갈 수 있어서 타임아웃·벤치마크에는 맞지 않아요(07-15). 경과 시간은 `System.nanoTime()`이고, 테스트에서 경과 시간을 조작하고 싶다면 `nanoTime`을 감싼 별도 인터페이스(예: `LongSupplier nanoTicker`)를 주입해요.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `now()`는 숨은 입력(현재 시각) → 테스트할 수 없고, 실행 날짜에 따라 결과가 바뀐다
> 2. `Clock` = 순간 + 시간대. 모든 `now()`에 `now(clock)`이 있다
> 3. 운영: `Clock.system(업무 시간대)`, 테스트: `fixed`(멈춘 시계), `offset`(어긋난 시계), 직접 만든 감기 가능한 시계
> 4. 시계의 시간대가 "오늘"을 정한다 → 업무 기준 시간대를 담아 주입(UTC 서버 + `LocalDate.now()` = 9시간 어긋남)
> 5. 인자 없는 `now()`는 부를 때마다 기본 시간대를 읽고, 미리 만든 `systemDefaultZone()` 시계는 만든 때의 시간대를 유지
> 6. 순간만 필요하면 `InstantSource`(17+). `tick`으로 정밀도 맞추기
> 7. `Clock`은 벽시계 → 경과 시간은 `nanoTime`

## 7. ✅ 스스로 설명해 보기

- [ ] `LocalDate.now()`를 직접 부르는 코드가 테스트하기 어려운 이유를 말할 수 있다
- [ ] 시계를 주입하도록 코드를 바꾸고, 경계 시각을 테스트하는 방법을 말할 수 있다
- [ ] 같은 순간인데 시계의 시간대에 따라 `LocalDate.now(clock)`이 달라지는 예를 들 수 있다
- [ ] `Clock`과 `nanoTime`의 쓰임새를 구분할 수 있다

> [!example]- 🧩 퀴즈 1: 출력은? (클릭해서 정답 확인)
> ```java
> Clock f = Clock.fixed(Instant.parse("2026-10-23T16:00:00Z"), ZoneId.of("Asia/Seoul"));
> System.out.println(LocalDate.now(f) + " " + LocalDate.now(f.withZone(ZoneOffset.UTC)) + " " + Instant.now(f));
> ```
> **정답**: `2026-10-24 2026-10-23 2026-10-23T16:00:00Z`
> **해설**: UTC 16:00은 서울 다음 날 01:00이라 서울 시계의 오늘은 10월 24일, UTC 시계의 오늘은 10월 23일이에요. `Instant.now`는 시간대와 상관없이 같은 순간이에요. "오늘"을 묻는 코드는 반드시 어느 시간대의 오늘인지 정해야 해요.

> [!example]- 🧩 퀴즈 2: `Clock.fixed`를 주입해 "5초마다 재시도, 30초 지나면 포기" 로직을 테스트했더니 테스트가 끝나지 않아요. 왜일까요? (클릭해서 정답 확인)
> **정답**: 고정 시계는 **절대 흐르지 않아서** "30초가 지났나"가 영원히 `false`예요.
> **해설**: 시간의 흐름을 테스트하려면 테스트 코드가 시간을 직접 앞으로 감을 수 있는 시계(`MutableClock`처럼 `advance`가 있는 시계)를 주입하고, "재시도 → 시계 5초 감기 → 재시도…"를 테스트가 진행해요. 실제로 기다리는(`Thread.sleep`) 부분도 주입 가능한 대기 전략으로 빼 두면 테스트가 밀리초 만에 끝나요. 단, 타임아웃 판정이 경과 시간이라면 운영에서는 `nanoTime`을 써야 하니(⚠️ 함정), 그 부분은 별도의 틱 공급자를 주입하는 설계가 더 정확해요.

> [!success] ➡️ 다음 노트
> [[08-09_시간대_버그_사례집|08-09 시간대 버그 사례집]] — JVM 기본 시간대, DB와 JSON 직렬화, 서머타임, 배치 스케줄. 08장 전체를 실제 사고 사례로 묶어 정리해요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`Clock`을 직접 만들기, `systemUTC`가 읽는 OS 시계와 정밀도, `tick`의 쓰임) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/08-08/` (`Clocks.java`, `Testable.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/08-08
> javac -d out *.java
> java -cp out Clocks
> java -cp out Testable
> ```
> **변형 과제**
> 1. `Testable`의 `Coupon`을 "만료일의 **다음 날 0시(서울)부터** 만료"로 바꾸고, `MutableClock`으로 서머타임이 있는 시간대(뉴욕)에서도 경계가 맞는지 확인해 보세요.
> 2. `CouponHard`를 리팩터링 없이 테스트하려면 무엇이 필요할지 생각해 보고(정적 메서드 모킹), 시계 주입과 비교해 보세요.
> 3. `Clock.tick(Clock.systemUTC(), Duration.ofNanos(1000))`으로 만든 시계로 `Instant.now(clock)`을 여러 번 찍어 마이크로초 단위로 잘리는지 확인해 보세요.

### 🔬 내부 동작

#### `Clock`을 직접 만들기

`Clock`은 추상 클래스이고, 구현해야 할 메서드는 셋뿐이에요.

```java
static final class MutableClock extends Clock {
    private volatile Instant now; private final ZoneId zone;   // Clock은 스레드 안전해야 한다
    MutableClock(Instant start, ZoneId zone) { this.now = start; this.zone = zone; }
    void advance(Duration d) { now = now.plus(d); }
    @Override public ZoneId getZone() { return zone; }
    @Override public Clock withZone(ZoneId z) { return new MutableClock(now, z); }
    @Override public Instant instant() { return now; }
}
```

`millis()`는 기본 구현이 `instant().toEpochMilli()`예요. `Clock`의 명세(`@implSpec`)는 **"모든 구현은 스레드 안전해야 한다"** 고 요구해요. 그래서 이 테스트용 시계는 바뀌는 `now` 필드를 `volatile`로 두었어요(다른 스레드도 최신 값을 보게, 13장). JDK의 시계들은 모두 불변이라 이 요구를 저절로 만족해요. 테스트 라이브러리에도 비슷한 시계가 있지만(예: Guava 테스트의 `FakeTicker`는 `nanoTime` 쪽), 세 메서드짜리라 직접 만들어 쓰는 경우가 많아요.

`withZone`이 **새 시계**를 돌려주는 것에 주의하세요. 위 구현의 `withZone`은 그 순간의 `now`를 복사해서, 원래 시계를 `advance`해도 따라오지 않아요. 같이 움직여야 하면 시각 저장소를 공유하도록 만들어요.

#### `systemUTC`가 읽는 시계와 정밀도

시스템 시계의 `instant()`는 `VM.getNanoTimeAdjustment`라는 내부 호출로 OS의 **벽시계**(리눅스 `clock_gettime(CLOCK_REALTIME)`)를 읽어 초 + 나노초를 만들어요. 자바 8은 `System.currentTimeMillis()` 기반이라 **밀리초**까지였고, 자바 9부터 OS가 주는 더 높은 정밀도를 그대로 써요. 실습 ⑤가 이 환경(리눅스, JDK 25)의 결과예요.

```text
⑤ Instant.now() 2000번: 밀리초 단위 0, 마이크로초 단위 2, 나노초 단위 1998 | currentTimeMillis와 같은 시계? true
```

나노초 자리까지 채워져 나왔어요. 하지만 "나노초 **표시**"가 "나노초 **정확도**"는 아니고, 정밀도는 OS·하드웨어마다 달라요(다른 OS에서는 마이크로초·100나노초 단위로 나오기도 해요). 그리고 같은 순간을 DB에 넣었다 빼면 DB의 정밀도(예: PostgreSQL은 마이크로초)로 잘려서, `Instant.now()`로 만든 값과 **`equals`가 실패**하는 테스트가 자주 생겨요. 이럴 때 `Clock.tick(…, Duration.ofNanos(1000))`이나 `truncatedTo(ChronoUnit.MICROS)`로 처음부터 정밀도를 맞춰요(④의 `tick` 결과 `…42.987654Z`).

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 8 | `Clock`(`systemUTC`, `systemDefaultZone`, `fixed`, `offset`, `tick`), 모든 `now(Clock)` | JSR 310 |
| 9 | 시스템 시계가 밀리초보다 높은 정밀도 사용, `Clock.tickMillis` | JDK 9 |
| 17 | `InstantSource`(순간만 주는 인터페이스, `Clock`이 구현) | JDK 17 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "테스트에서 시간을 바꾸려면 `LocalDate.now()`를 모킹하면 된다"
> **사실**: 정적 메서드 모킹(`Mockito.mockStatic`)은 가능하지만, 스레드마다 범위가 제한되고 테스트가 구현 세부에 묶여요. 무엇보다 "이 코드는 현재 시각에 의존한다"는 사실이 숨어 있어요. `Clock`을 생성자로 받으면 의존성이 드러나고, 어떤 테스트 도구로도 쉽게 바꿀 수 있어요(21-06).

> [!bug] 🙅 흔한 오해: "`Clock.fixed`면 모든 시간 테스트가 된다"
> **사실**: 고정 시계는 흐르지 않아요. "30분 뒤 만료", "5초마다 재시도" 같은 **흐름**은 테스트가 직접 감을 수 있는 시계가 필요해요(퀴즈 2).

> [!bug] 🙅 흔한 오해: "`Instant.now()`는 나노초 정확도다"
> **사실**: 나노초 필드가 있고 리눅스에서는 값이 채워져 나오지만, 실제 정확도는 OS 시계와 NTP 상태에 달려 있어요. 서버 사이의 시계 차이는 보통 밀리초 단위예요. 분산 시스템에서 "어느 쪽이 먼저인가"를 벽시계 나노초로 판정하면 안 돼요.

### 🏭 20년차 실무 노트

- **`Clock`을 빈으로 하나만.** 스프링이라면 `@Bean Clock clock() { return Clock.system(ZoneId.of("Asia/Seoul")); }`처럼 업무 시간대를 담은 시계를 하나 등록하고 모든 서비스가 주입받게 해요. 테스트 설정에서는 이 빈만 고정·감기 가능한 시계로 바꿔요.
- **"인자 없는 `now()` 금지" 규칙.** ArchUnit이나 ErrorProne(`JavaTimeDefaultTimeZone`)으로 `LocalDate.now()`, `LocalDateTime.now()` 같은 기본 시간대 호출을 막아 두면, 시간대 버그와 테스트 불가능한 코드가 함께 줄어요.
- **경계 테스트 목록을 가지세요.** 자정 직전·직후, 월말(28·29·30·31일), 연말(12/28~31: `YYYY`), 윤일(2/29), 서머타임 전환일(해외 시간대가 있으면). 시계 주입이 되어 있으면 이 목록이 파라미터화 테스트 하나로 끝나요(21-04).
- **도메인에는 "시각을 인자로".** 가능하면 도메인 메서드가 `now`를 직접 구하지 말고 `isExpired(LocalDate today)`처럼 **오늘을 인자로** 받게 하고, 시계는 바깥(서비스 계층)에서 한 번만 읽어요. 한 요청 안에서 `now()`를 여러 번 부르면 자정·초 경계에서 값이 서로 달라지는 문제도 함께 사라져요.

> [!danger] 🔥 실무 사고 — "매일 자정 직후 5분 동안만 테스트가 깨져요"
> **증상**: CI가 하루에 한두 번, 늘 한국 시각 0시~0시 5분 사이에 실행된 빌드에서만 "오늘 주문 집계" 테스트가 실패했어요. 다시 돌리면 통과해서 "불안정한 테스트"로 무시되고 있었어요.
> **원인**: 테스트가 `LocalDate.now()`로 "오늘"을 구해 기대값을 만들고, 서비스는 내부에서 `LocalDateTime.now()`로 주문을 만들었어요. 테스트 실행이 자정을 걸치면 두 호출이 **서로 다른 날**을 봤어요. 게다가 CI 컨테이너는 UTC였고 서비스 설정은 서울이라, 오전 9시 전후에도 날짜가 갈렸어요.
> **해결**: 서비스가 `Clock`을 주입받게 바꾸고, 테스트는 `Clock.fixed`(서울 기준 날짜를 명시)로 실행했어요. 자정 직전·직후를 각각 고정한 테스트를 추가했어요.
> **교훈**: 깜빡이는 시간 테스트는 "운이 나쁜 실행"이 아니라 **숨은 시간 의존성**의 신호예요. 시계를 주입하면 테스트는 결정적이 되고, 경계 시각을 의도적으로 검증할 수 있어요.

### 🎤 면접 포인트

> [!question]- Q. 현재 시각에 의존하는 코드를 어떻게 테스트하나요?
> **답변 뼈대**: `LocalDate.now()`처럼 현재 시각을 직접 읽는 코드는 숨은 입력이 있어 결과가 실행 시점에 따라 달라지고 경계 조건을 테스트할 수 없습니다. 그래서 `java.time.Clock`을 생성자로 주입받아 `LocalDate.now(clock)`처럼 쓰고, 운영에서는 업무 시간대를 담은 `Clock.system(zone)`을, 테스트에서는 `Clock.fixed`나 시간을 앞으로 감을 수 있는 테스트용 시계를 넣습니다. 시계에는 시간대도 들어 있어서 같은 순간이라도 "오늘"이 달라지므로, 기본 시간대에 기대지 않고 명시적인 시간대를 담는 것이 중요합니다. 순간만 필요하면 자바 17의 `InstantSource`를 받을 수 있습니다.
> **꼬리 질문** → "경과 시간 측정에도 `Clock`을 쓰면 되나요?" → `Clock`은 벽시계라 NTP 보정으로 거꾸로 갈 수 있으므로 타임아웃이나 성능 측정에는 단조 시계인 `System.nanoTime`을 쓰고, 테스트가 필요하면 그 값을 공급하는 별도 인터페이스를 주입합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4.1, 리눅스): `Clocks.java`(①\~⑤: 시스템·고정·`offset`·`tick` 시계, `Instant.now()` 2,000회 정밀도 분포), `Testable.java`(①\~④: 경계 1초, UTC 시계의 "오늘", `InstantSource`, 기본 시간대 변경과 미리 만든 시계), 예측·퀴즈 코드
- `java.time.Clock` Javadoc("may use `System.currentTimeMillis()`, or a higher resolution clock", `tickMillis` @since 9), `java.time.InstantSource` Javadoc(@since 17)
- ErrorProne `JavaTimeDefaultTimeZone` · Mockito `mockStatic`
