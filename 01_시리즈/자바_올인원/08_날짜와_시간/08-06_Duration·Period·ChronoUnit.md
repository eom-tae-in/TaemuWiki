---
id: "08-06"
title: Duration·Period·ChronoUnit
part: "[[08-00_날짜와_시간_지도]]"
level: 2
since: "8"
checked_jdk: 25
status: review
prereq: ["[[08-05_Instant·ZonedDateTime·OffsetDateTime]]", "[[08-04_LocalDate·LocalTime·LocalDateTime]]"]
aliases: [Duration, Period, ChronoUnit, TemporalAmount, TemporalUnit, 시간 계산, 기간 계산, 두 날짜 사이, 날짜 차이, 며칠 차이, 경과 시간, Duration.between, Period.between, ChronoUnit.between, until, 만 나이 계산, 나이 계산, toHoursPart, toMinutesPart, normalized, truncatedTo, 하루 vs 24시간, PT2H30M, P1Y2M3D, ISO-8601 기간]
tags: [java/time, level/2]
---

# 08-06. Duration·Period·ChronoUnit — 시간의 양을 재는 세 가지 방법

> [!abstract] 🧭 이 노트의 자리
> **앞에서** `ZonedDateTime`에서 날짜 단위 계산은 벽시계 기준, 시간 단위 계산은 타임라인 기준이라는 걸 봤어요(08-05). 서머타임 날의 하루가 23시간일 수 있다는 것도요(08-01).
> **이 노트**에서는 시점이 아니라 **시간의 양**을 다뤄요. 초 단위로 정확히 재는 **`Duration`**, 달력 단위(연·월·일)로 세는 **`Period`**, 그리고 "한 단위로 몇 개인가"를 세는 **`ChronoUnit.between`이에요**. 같은 "하루"가 왜 둘로 나뉘는지, 두 날짜 사이를 셀 때 생기는 **잘림**과 **달의 끝** 문제, 만 나이 계산까지 실험으로 확인해요.
> **다음**은 날짜를 글자로, 글자를 날짜로 바꾸는 포맷터예요: [[08-07_DateTimeFormatter|08-07 DateTimeFormatter]]
>
> **본편** 약 20분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2

## 1. 한 문장으로, 그리고 비유

> **`Duration`은 "정확히 몇 초"(스톱워치로 잰 양), `Period`는 "몇 년 몇 개월 며칠"(달력을 넘긴 횟수)이고, `ChronoUnit.between`은 두 시점 사이에 "완전한 일·월·년이 몇 개 들어가나"를 세요.**

> [!tip] 🏭 자바 공장 비유 — 스톱워치와 달력 넘기기
> 공장에서 "작업 시간"을 잴 땐 **스톱워치**를 써요. 시작부터 끝까지 흐른 초가 전부예요. 이게 `Duration`이에요. 반면 "계약 기간 1년 2개월"은 **달력을 몇 장 넘기느냐**예요. 2월은 짧고 3월은 길어도 "한 장"은 한 장이죠. 이게 `Period`예요.
> 그래서 둘의 "하루"가 달라요. 스톱워치의 하루는 언제나 86,400초지만, 달력의 하루는 "다음 날 같은 시각까지"라서 서머타임 날에는 23시간일 수도 있어요.
>
> **비유가 깨지는 지점**: 스톱워치와 달리 `Duration`은 음수도 될 수 있어요(끝이 시작보다 앞이면). 그리고 달력 넘기기에는 "1월 31일에서 한 장 넘기면 2월 28일"이라는 말일 보정이 끼어서(08-04), 넘긴 장 수를 거꾸로 세면 결과가 어긋날 수 있어요(4절).

## 2. 왜 필요할까 — "얼마나"에도 두 가지가 있다

"세션은 30분 뒤 만료", "구독은 1개월 뒤 만료", "가입한 지 며칠", "만 나이 몇 살"은 모두 시간의 양이지만 성격이 달라요.

- **30분 뒤**: 서머타임이든 말일이든 상관없이 정확히 1,800초 뒤예요 → `Duration`
- **1개월 뒤**: 1월 31일 가입자는 2월 28일, 3월 15일 가입자는 4월 15일이에요. 초로는 매번 달라요 → `Period`
- **며칠 지났나**, **만 나이**: 두 날짜 사이에 완전한 일·년이 몇 개인가 → `ChronoUnit.between`, `Period.between`

이걸 하나의 `long` 밀리초로 계산하면(`30L * 24 * 60 * 60 * 1000`을 "한 달"로) 말일·윤년·서머타임에서 틀려요.

## 3. `Duration`과 `Period`

실습 `Amounts.java`예요.

```text
① PT2H30M = 150분 = 9000초, 부분: 2시간 30분, ofDays(1) = PT24H, 음수 PT-2H-30M → abs PT2H30M
   parse("PT1H30M") = 90분, 90분 ÷ 20분 = 4번, × 3 = PT4H30M
② P1Y14M45D → normalized P2Y2M45D (일은 달로 바꾸지 않음), toTotalMonths = 26, parse("P2Y3M") = 3개월 + 2년
```

| | `Duration` | `Period` |
|---|---|---|
| 담는 것 | 초(`long`) + 나노초(`int`) | 연·월·일(`int` 셋) |
| 단위 성격 | **시간 기반**(정확한 길이) | **날짜 기반**(달력 단위) |
| 문자열(ISO-8601) | `PT2H30M` (P=기간, T 뒤는 시간) | `P1Y2M3D` |
| "하루" | 정확히 24시간(`ofDays(1)` = `PT24H`) | 달력의 하루(23·25시간일 수 있음) |
| 함께 쓰는 타입 | `Instant`, `LocalTime`, `LocalDateTime`, `ZonedDateTime` | `LocalDate`, `LocalDateTime`, `ZonedDateTime` |

- `Duration`의 `toMinutes()`는 **전체**를 분으로(150분), `toMinutesPart()`(9+)는 "시간을 빼고 남은 분"(30분)이에요. "2시간 30분"처럼 표시할 땐 `toHours()` + `toMinutesPart()`를 써요(퀴즈 2).
- `Duration`끼리 나누면(`dividedBy(Duration)`, 9+) "몇 번 들어가나"를 `long`으로 줘요. 90분에 20분짜리 슬롯은 4개예요.
- `Period`는 연·월·일을 **따로** 저장해요. `normalized()`는 12개월을 1년으로 올려 주지만, **일을 달로 바꾸지는 않아요**(45일은 45일). 한 달이 며칠인지 정해져 있지 않으니까요.

**핵심 정리** — `Duration`은 정확한 초, `Period`는 달력 단위. `Duration`의 하루는 24시간, `Period`의 하루는 "다음 날 같은 시각". 표시는 `toXxxPart()`.

## 4. 두 시점 사이 재기 — `between`의 세 얼굴

```text
③ Duration.between(Instant) = PT27H15M30S, LocalTime 사이 = PT9H30M
   Period.between(입사, 오늘) = P2Y7M8D → 2년 7개월 8일
   Duration.between(LocalDate…) → Unsupported unit: Seconds
④ DAYS 952, WEEKS 136, MONTHS 31, YEARS 2 | until: 31, 거꾸로 -952
```

| 방법 | 결과 | 예 (2024-03-15 → 2026-10-23) |
|---|---|---|
| `Duration.between(a, b)` | 정확한 경과 시간 (초 단위가 있는 타입만) | `LocalDate`끼리는 **불가**(초가 없어서) |
| `Period.between(a, b)` | 연·월·일로 나눈 기간 (`LocalDate`만) | `P2Y7M8D` (2년 7개월 8일) |
| `ChronoUnit.X.between(a, b)` | X 단위의 **완전한** 개수 하나 | `DAYS` 952, `MONTHS` 31, `YEARS` 2 |

- `a.until(b, unit)`은 `unit.between(a, b)`와 같아요. 읽기 편한 쪽을 쓰면 돼요.
- 끝이 앞이면 **음수**가 나와요(−952). 순서를 바꿔 쓰는 실수를 조심하세요.
- `Period.between`의 "2년 7개월 8일"과 `MONTHS`의 31은 다른 질문의 답이에요. 사람에게 보여 줄 근속 기간은 `Period`, "몇 개월 이상이면 혜택" 같은 조건은 `MONTHS.between`이에요.

### 함정 1: 잘림 — 완전한 단위만 센다

```text
① 23:00 → 다음 날 01:00: DAYS.between(날짜시각) = 0, DAYS.between(날짜) = 1, HOURS = 2
```

`ChronoUnit.between`은 **완전히 채운 단위만** 세고 나머지는 버려요. 23시에 가입하고 2시간 뒤 새벽 1시면, 날짜시각 사이는 "0일"이지만 날짜는 바뀌었어요. "가입 며칠째"가 날짜 기준이라면 **`toLocalDate()`로 날짜만 뽑아서** 세야 해요. 어느 시간대의 날짜인지도 정해야 하고요(서울의 날짜 vs UTC의 날짜).

### 함정 2: 달의 끝 — 더하기와 세기가 어긋난다

```text
② 1/31→2/28: MONTHS 0, Period P28D | 1/31→3/1: MONTHS 1, Period P1M1D | 그런데 1/31.plusMonths(1) = 2026-02-28
```

`1/31.plusMonths(1)`은 2월 28일인데, 거꾸로 1월 31일에서 2월 28일까지를 세면 **0개월**이에요. "31일"에 닿지 않았으니 한 달을 채우지 못한 거예요. 더하기의 말일 보정(08-04)은 세기에는 없어서, `plus`로 만든 날짜를 `between`으로 되짚으면 다른 답이 나와요. "가입 후 1개월이 지났나"를 `MONTHS.between >= 1`로 판정하면 1월 31일 가입자는 2월 28일에 아직 아니고 3월 1일에야 조건을 채워요. 약관이 "1개월 = 다음 달 같은 날(없으면 말일)"이라면 `!today.isBefore(join.plusMonths(1))`로 판정해야 해요.

> [!warning] ⚠️ 함정: 만 나이를 `DAYS.between / 365`로 계산하지 마세요
> 윤년 때문에 생일 전후 며칠이 틀려요. 만 나이는 **`Period.between(생일, 오늘).getYears()`** 예요(또는 `ChronoUnit.YEARS.between`). 2월 29일생은 특히 조심하세요.
> ```text
> ③ 2000-02-29생, 2026-02-28 기준 만 나이 = 25
> ③ 2000-02-29생, 2026-03-01 기준 만 나이 = 26
> ③ 2000-02-29생, 2028-02-29 기준 만 나이 = 28
> ```
> `Period.between`은 평년의 2월 28일에는 아직 생일이 지나지 않은 것으로 세서 3월 1일에 나이를 올려요. 반면 `birth.plusYears(26)`은 2026-02-28로 맞춰요. 더하기와 세기가 또 어긋나는 거예요. 서비스의 정책(법·약관)이 정한 날짜에 맞춰 처리하고 테스트로 박아 두세요.

**핵심 정리** — `Duration.between`은 정확한 경과, `Period.between`은 연·월·일, `ChronoUnit.between`은 한 단위의 완전한 개수(나머지는 버림). 날짜 기준으로 세려면 날짜만 뽑아서. 말일 보정 때문에 `plus`와 `between`이 어긋난다.

## 5. 서머타임 위의 "하루" — `Period`와 `Duration`이 갈린다

> [!example]- 🔮 예측해 보기: 뉴욕 서머타임 시작 전날 정오에 "하루"를 두 가지로 더하면? (클릭해서 정답 확인)
> ```java
> ZonedDateTime sat = ZonedDateTime.of(2026, 3, 7, 12, 0, 0, 0, ZoneId.of("America/New_York"));
> System.out.println(sat.plus(Period.ofDays(1)).toLocalTime() + " " + sat.plus(Duration.ofDays(1)).toLocalTime());
> ```
> **정답**:
> ```text
> ④ +Period.ofDays(1)   = 12:00, +Duration.ofDays(1) = 13:00 | 그 사이 HOURS.between = 23, DAYS.between = 1
> ```
> **해설**: `Period`의 하루는 날짜 기반이라 벽시계에서 하루를 넘겨 정오를 유지해요. `Duration`의 하루는 정확히 24시간이라, 23시간짜리 날을 지나 13:00이 돼요. 08-05의 `plusDays` vs `plusHours(24)`와 같은 이야기예요. 그 사이를 세면 시간으로는 23, 일로는 1이에요.

그래서 단위를 고를 땐 **"사람의 달력으로 세나, 정확한 경과로 세나"** 를 먼저 정해요.

| 요구 | 쓸 것 |
|---|---|
| 토큰·세션 만료 30분, 타임아웃, 재시도 간격 | `Duration` (+ `Instant`) |
| "내일 같은 시각", "다음 달 같은 날", 구독 1개월 | `Period` / `plusDays`·`plusMonths` (+ `ZonedDateTime`/`LocalDate`) |
| "24시간 이내 취소 가능" | `Duration.ofHours(24)` — 약관이 "24시간"이면 정말 24시간 |

단위가 타입과 맞지 않으면 예외예요. `LocalDate`에는 초가 없어서 `Duration`(초 기반)을 더할 수 없고, `Instant`에는 연·월이 없어서 `Period.ofYears(1)`을 더할 수 없어요.

```text
⑤ LocalDate + 1시간 → Unsupported unit: Seconds
   Instant + 1년 → Unsupported unit: Years
   LocalDate + Duration.ofDays(2)? → UnsupportedTemporalTypeException: Unsupported unit: Seconds
```

`Duration.ofDays(2)`도 내부적으로는 "172,800초"라서 `LocalDate`에 더할 수 없어요. 날짜에 이틀을 더하려면 `plusDays(2)`나 `Period.ofDays(2)`예요.

## 6. 자르기 — `truncatedTo`

```text
⑥ truncatedTo: 초 2026-10-23T07:31:42Z, 시 2026-10-23T07:00:00Z, 일 2026-10-23T00:00:00Z | LocalTime 분 09:47
```

`truncatedTo(단위)`는 그 단위보다 작은 부분을 0으로 버려요. 로그를 초 단위로 맞추거나, "시간대별 통계"의 키를 만들 때 써요. `Instant`를 `DAYS`로 자르면 **UTC 기준** 자정이에요. 서울 기준 날짜로 묶으려면 `atZone(서울).toLocalDate()`가 맞아요(08-09).

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `Duration` = 정확한 초(+나노초), `PT2H30M`. `Period` = 연·월·일, `P1Y2M3D`
> 2. `Duration`의 하루는 24시간, `Period`의 하루는 "다음 날 같은 시각"(서머타임 날엔 23·25시간)
> 3. 표시는 `toHours()` + `toMinutesPart()`(9+). `Period.normalized()`는 월→연만, 일은 그대로
> 4. 사이 재기: `Duration.between`(정확한 경과) · `Period.between`(연·월·일, 날짜만) · `ChronoUnit.X.between`(X 단위 완전한 개수, 나머지 버림)
> 5. 날짜 기준으로 세려면 날짜만 뽑아서. 말일 보정 때문에 `plusMonths`와 `MONTHS.between`이 어긋난다
> 6. 만 나이 = `Period.between(생일, 오늘).getYears()`, 2월 29일생은 정책 확인
> 7. 단위·타입이 안 맞으면 예외(`LocalDate` + `Duration`, `Instant` + `Period`). `truncatedTo`로 자르기

## 8. ✅ 스스로 설명해 보기

- [ ] `Duration`과 `Period`의 차이를 "하루"를 예로 설명할 수 있다
- [ ] `ChronoUnit.between`이 잘라 버리는 것과, 날짜 기준으로 세는 방법을 말할 수 있다
- [ ] 1월 31일 기준 "1개월 경과" 판정이 `plusMonths`와 `MONTHS.between`에서 다른 이유를 말할 수 있다
- [ ] 만 나이를 올바르게 계산하는 코드를 쓸 수 있다

> [!example]- 🧩 퀴즈 1: 한 줄의 출력은? (클릭해서 정답 확인)
> ```java
> LocalDate a = LocalDate.of(2026, 1, 31), b = LocalDate.of(2026, 3, 1);
> System.out.println(Period.between(a, b) + " " + ChronoUnit.MONTHS.between(a, b) + " " + ChronoUnit.DAYS.between(a, b));
> ```
> **정답**: `P1M1D 1 29`
> **해설**: 완전한 달은 1개예요(3월 1일은 "1월 31일에서 한 달 뒤의 31일"을 지났으니까요). `Period.between`은 남은 일을 셀 때 시작일에 그 개월 수를 더한 날(1월 31일 + 1개월 = 말일 보정으로 2월 28일)부터 세서, 2월 28일 → 3월 1일 = 1일이에요. 전체 일수로는 2월의 28일 + 1일 = 29일이에요. 같은 두 날짜도 묻는 단위에 따라 답이 달라요.

> [!example]- 🧩 퀴즈 2: 135분을 "2시간 15분"으로 표시하려는 코드, 출력은? (클릭해서 정답 확인)
> ```java
> Duration d = Duration.ofMinutes(135);
> System.out.println(d.toHours() + "시간 " + d.toMinutes() + "분 / " + d.toHours() + "시간 " + d.toMinutesPart() + "분");
> ```
> **정답**: `2시간 135분 / 2시간 15분`
> **해설**: `toMinutes()`는 **전체** 길이를 분으로 바꿔 135예요. "시간을 빼고 남은 분"은 `toMinutesPart()`예요(자바 9+). 자바 8에서는 `d.toMinutes() % 60`으로 계산했어요.

> [!success] ➡️ 다음 노트
> [[08-07_DateTimeFormatter|08-07 DateTimeFormatter]] — 날짜를 `2026년 10월 23일`로 찍고, 사용자가 입력한 글자를 날짜로 읽어요. 연말에 `YYYY`를 쓰면 왜 다음 해가 찍힐까요?

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`Duration`의 표현과 정규화, `monthsUntil`의 32배 트릭, `Period`의 `equals`, 단위의 `isDateBased`·`isDurationEstimated`) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/08-06/` (`Amounts.java`, `Traps.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/08-06
> javac -d out *.java
> java -cp out Amounts
> java -cp out Traps
> ```
> **변형 과제**
> 1. `Traps`의 ④를 가을 전환일(2026-10-31 12:00, 뉴욕)로 바꿔 보세요. 이번엔 `Duration.ofDays(1)`이 11:00, 사이 시간은 25예요.
> 2. "남은 시간 3일 4시간 5분" 같은 카운트다운 문자열을 `Duration`의 `toDaysPart()`·`toHoursPart()`·`toMinutesPart()`로 만들어 보세요.
> 3. 생일 목록을 받아 "이번 달 생일자와 만 나이"를 출력해 보세요(2월 29일생 포함).

### 🔬 내부 동작

#### `Duration`의 표현

`Duration`은 `long seconds` + `int nanos`(0 ~ 999,999,999)예요(08-03의 필드 표). 음수도 이 둘로 표현해요. −90초는 "−90초 + 0나노"이고, −0.5초는 "−1초 + 500,000,000나노"처럼 **나노초는 항상 0 이상**으로 맞춰요. 그래서 음수 `Duration`의 부분 값은 이렇게 나와요.

```text
PT-1M-30S  toMinutesPart = -1, toSecondsPart = -30
```

`Duration.ofDays(n)`은 `n × 86,400`초로 바로 바꿔 저장해요. 그래서 "하루"라는 정보는 남지 않고, `LocalDate`처럼 초가 없는 타입에는 더할 수 없어요(5절 ⑤). 범위는 `long` 초라 ±2,920억 년쯤이고, 넘치면 `ArithmeticException: long overflow`예요(`Duration.ofDays(Long.MAX_VALUE)`).

#### `monthsUntil`의 32배 트릭

`ChronoUnit.MONTHS.between`이 "완전한 달"만 세는 방법은 이래요(`java.time.LocalDate`, JDK 25).

```java
private long monthsUntil(LocalDate end) {
    long packed1 = getProlepticMonth() * 32L + getDayOfMonth();   // 0년부터의 달 번호 × 32 + 일
    long packed2 = end.getProlepticMonth() * 32L + end.getDayOfMonth();
    return (packed2 - packed1) / 32;
}
```

일(1~31)이 32보다 작다는 점을 이용해 "달 번호"와 "일"을 숫자 하나로 묶은 뒤, 차이를 32로 나눠 **0 쪽으로 잘라요**. 1/31 → 2/28은 `(1×32 + (28−31)) / 32 = 29 / 32 = 0`개월, 1/31 → 3/1은 `(2×32 + (1−31)) / 32 = 34 / 32 = 1`개월이에요. 끝의 일이 시작의 일보다 작으면 한 달을 못 채운 것으로 치는 규칙이, 분기문 없이 나눗셈 한 번으로 구현돼 있어요. `YEARS.between`은 이 값을 12로 나눈 거예요.

#### `Period`의 `equals`는 구조 비교

```text
Period.ofMonths(12).equals(Period.ofYears(1)) = false
Duration.ofHours(24).equals(Duration.ofDays(1)) = true
```

`Period`는 연·월·일 세 필드를 그대로 비교해서, 12개월과 1년이 **다르다**고 해요(한 달의 길이가 정해져 있지 않아 둘을 같다고 단정할 수 없으니까요). 비교하려면 `normalized()`를 먼저 하거나 `toTotalMonths()`로 비교해요. 반면 `Duration`은 초로 저장하니 24시간과 1일이 같아요.

#### 단위의 두 가지 성질

`ChronoUnit`의 각 단위는 `isDateBased()`(일 이상)와 `isTimeBased()`(반나절 `HALF_DAYS` 이하), 그리고 `getDuration()`·`isDurationEstimated()`를 가져요. `DAYS`의 `getDuration()`은 `PT24H`지만 `isDurationEstimated()`가 `true`예요(08-01). 서머타임 때문에 "하루 = 24시간"은 추정이라는 뜻이에요. 08-05의 `ZonedDateTime.plus`가 `isDateBased()`로 벽시계 계산과 타임라인 계산을 가르는 것도 이 성질이에요. 그리고 `Duration`은 길이가 정확한 단위와, 예외적으로 24시간으로 취급하는 `DAYS`까지만 받아요. 그래서 `Duration.of(1, ChronoUnit.MONTHS)`는 `Unit must not have an estimated duration` 예외예요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 8 | `Duration`, `Period`, `ChronoUnit`, `TemporalAmount`·`TemporalUnit` | JSR 310 |
| 9 | `Duration.toDaysPart`·`toHoursPart`·`toMinutesPart`·`toSecondsPart`·`toMillisPart`·`toNanosPart`, `toSeconds`, `dividedBy(Duration)`, `truncatedTo` | JDK 9 |
| 18 | `Duration.isPositive` | JDK 18 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`Duration.ofDays(1)`과 `Period.ofDays(1)`은 같다"
> **사실**: `Duration.ofDays(1)`은 86,400초, `Period.ofDays(1)`은 "달력의 하루"예요. 시간대가 있는 시각에 더하면 서머타임 날에 한 시간 차이가 나요(5절). `LocalDate`에는 `Period`만 더할 수 있어요.

> [!bug] 🙅 흔한 오해: "`ChronoUnit.DAYS.between`은 날짜가 몇 번 바뀌었는지 센다"
> **사실**: 완전한 하루(다음 날 같은 시각까지)가 몇 번인지 세요. 23:00 → 다음 날 01:00은 0이에요. 날짜가 몇 번 바뀌었는지는 날짜끼리(`toLocalDate()`) 세야 해요.

> [!bug] 🙅 흔한 오해: "`Period.between`의 `getMonths()`가 전체 개월 수다"
> **사실**: `getMonths()`는 "연을 빼고 남은 달"이에요. 2년 7개월이면 7이에요. 전체 개월 수는 `toTotalMonths()`(31)나 `ChronoUnit.MONTHS.between`이에요. `getDays()`도 마찬가지로 "남은 일"이지 전체 일수가 아니에요.

### 🏭 20년차 실무 노트

- **설정값은 `Duration`으로 받으세요.** 타임아웃·캐시 TTL·재시도 간격을 `int timeoutMs`로 두면 단위를 헷갈려요(02-11). 스프링 부트는 `30s`, `5m`, `PT30S` 같은 문자열을 `Duration` 필드로 바로 바꿔 줘요. 메서드 파라미터도 `Duration`이면 호출하는 쪽에서 단위가 보여요.
- **"기간 조건"은 약관 문구를 코드로 그대로 옮기세요.** "가입일로부터 1개월"은 `join.plusMonths(1)`과 비교, "30일"은 `plusDays(30)`, "720시간"은 `Duration.ofHours(720)`. 단위를 바꿔 쓰는 순간(1개월 → 30일) 말일 가입자에게서 차이가 나요.
- **경과 시간 측정은 여전히 `nanoTime`.** `Duration.between(Instant.now(), …)`는 벽시계라 NTP 보정에 흔들려요(07-15). 측정한 나노초를 보기 좋게 바꿀 때만 `Duration.ofNanos(…)`를 써요.
- **"몇 일 남음" 표시는 사용자의 날짜로.** D-day 계산은 `DAYS.between(오늘(사용자 시간대), 마감일)`이에요. 서버 UTC 날짜로 세면 한국 오전 0~9시 사이에 하루씩 틀려요.

> [!danger] 🔥 실무 사고 — "첫 달 무료 체험이 1월 말 가입자만 최대 3일 짧아요"
> **증상**: "가입 후 1개월 무료" 프로모션에서, 1월 29\~31일 가입자의 무료 기간이 2월 28일에 끝났다는 항의가 들어왔어요. 반대로 같은 사람들이 "1개월 이상 이용자 쿠폰"은 3월 1일이 돼서야 받았어요. 두 기능이 서로 다른 날을 "1개월"로 봤어요.
> **원인**: 만료일은 `join.plusMonths(1)`(말일 보정 → 2월 28일)로 계산했고, 쿠폰 조건은 `ChronoUnit.MONTHS.between(join, today) >= 1`(완전한 한 달 → 3월 1일)로 계산했어요. 4절 함정 2의 어긋남이 두 팀 코드에 갈라져 들어갔어요.
> **해결**: "1개월 경과"를 하나의 메서드 `hasPassedOneMonth(join, today) = !today.isBefore(join.plusMonths(1))`로 통일하고, 약관에 "1개월 = 다음 달 같은 날, 그 날이 없으면 그달 말일"을 명시했어요. 1월 29\~31일 가입자를 경계 테스트에 넣었어요.
> **교훈**: 날짜 산술에서 "더하기"와 "세기"는 대칭이 아니에요. 같은 개념(1개월)은 **한 곳에서 한 가지 방법으로** 계산하고, 말일 가입자로 테스트하세요.

### 🎤 면접 포인트

> [!question]- Q. `Duration`과 `Period`의 차이는 무엇이고, 언제 무엇을 쓰나요?
> **답변 뼈대**: `Duration`은 초와 나노초로 정확한 시간의 길이를 나타내는 시간 기반 양이고, `Period`는 연·월·일로 달력 단위를 나타내는 날짜 기반 양입니다. 그래서 `Duration.ofDays(1)`은 항상 24시간이지만 `Period.ofDays(1)`은 "다음 날 같은 시각"이라 서머타임 전환일에는 23시간이나 25시간이 될 수 있습니다. 세션 만료나 타임아웃처럼 정확한 경과가 필요하면 `Duration`, 구독 1개월이나 다음 날 같은 시각처럼 사람의 달력 기준이면 `Period`나 `plusMonths`를 씁니다.
> **꼬리 질문** → "두 날짜 사이 개월 수를 셀 때 주의할 점은?" → `ChronoUnit.MONTHS.between`은 완전히 채운 달만 세고 나머지를 버리며, 1월 31일에서 2월 28일까지는 0개월입니다. 반면 `plusMonths(1)`은 말일 보정으로 2월 28일이 되므로 더하기와 세기가 일치하지 않습니다. 약관상 기준을 정해 한 가지 방법으로 일관되게 계산해야 합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4.1): `Amounts.java`(①\~④), `Traps.java`(①\~⑥: 잘림, 말일 0개월, 2월 29일생 나이, 서머타임 12:00 vs 13:00·23시간, 단위 불일치 예외, `truncatedTo`), 예측·퀴즈 코드, 음수 `Duration`의 부분 값, `long overflow`, `Period`·`Duration`의 `equals`
- JDK 25 소스: `java.time.LocalDate#monthsUntil`, `java.time.Duration`(`seconds`/`nanos` 표현), `java.time.temporal.ChronoUnit`(`isDateBased`, `isDurationEstimated`)
- `java.time.Duration`·`Period`·`ChronoUnit` Javadoc(@since 9: `toXxxPart`, `dividedBy(Duration)`, `truncatedTo`; @since 18: `isPositive`)
