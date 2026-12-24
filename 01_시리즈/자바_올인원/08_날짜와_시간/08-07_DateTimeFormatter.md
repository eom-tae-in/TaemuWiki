---
id: "08-07"
title: DateTimeFormatter
part: "[[08-00_날짜와_시간_지도]]"
level: 2
since: "8"
checked_jdk: 25
status: review
prereq: ["[[08-05_Instant·ZonedDateTime·OffsetDateTime]]", "[[07-16_Locale과_국제화]]"]
aliases: [DateTimeFormatter, 날짜 포맷, 날짜 파싱, 날짜 문자열 변환, ofPattern, 패턴 문자, yyyy vs YYYY, YYYY 버그, week-based-year, 주 기반 연도, uuuu, mm vs MM, hh vs HH, ResolverStyle, STRICT, SMART, LENIENT, ofLocalizedDate, FormatStyle, ISO_LOCAL_DATE, ISO_INSTANT, DateTimeFormatterBuilder, parseCaseInsensitive, parseLenient, parseBest, parseDefaulting, DateTimeParseException, NNBSP, 좁은 줄바꿈 없는 공백, CLDR 42, withZone, localizedBy]
tags: [java/time, level/2, interview]
---

# 08-07. DateTimeFormatter — 날짜를 글자로, 글자를 날짜로

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 날짜·시각 타입과 저장 전략을 정리했어요(08-04·08-05). 로캘에 따라 숫자와 날짜 모양이 달라진다는 것도 봤고요(07-16).
> **이 노트**에서는 시간 객체와 문자열 사이를 오가는 **`DateTimeFormatter`** 를 다뤄요. 기계끼리 주고받는 **ISO 형식**, 사람이 정하는 **패턴**, 로캘에 맡기는 **지역화 포맷**을 쓰는 법과, 연말마다 사고를 내는 **`YYYY`**, 대소문자 하나 차이(`mm`/`MM`, `hh`/`HH`), **2월 30일을 조용히 2월 28일로 읽는** 기본 해석 규칙, 그리고 JDK 20부터 영어 시각에 끼어든 **눈에 안 보이는 공백**을 실험으로 확인해요.
> **다음**은 "지금"을 코드 밖에서 주입하는 방법이에요: [[08-08_Clock|08-08 Clock]]
>
> **본편** 약 25분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2

## 1. 한 문장으로, 그리고 비유

> **`DateTimeFormatter`는 시간 객체를 문자열로 찍고(`format`) 문자열을 시간 객체로 읽는(`parse`) 불변·스레드 안전한 규칙표이고, 어떤 글자를 쓰느냐(패턴)와 어느 나라 말로 쓰느냐(로캘)에 따라 결과가 달라져요.**

> [!tip] 🏭 자바 공장 비유 — 날짜 도장과 판독기
> 08-02의 `SimpleDateFormat`이 찍을 때마다 글자를 갈아 끼우던 활판이었다면, `DateTimeFormatter`는 **한 번 새겨 두면 바뀌지 않는 도장**이에요. 여러 직원이 동시에 같은 도장을 써도 안전해요. 같은 도장은 **판독기**도 겸해서, 도장 모양대로 적힌 글자를 읽어 날짜로 되돌려 줘요.
> 도장에는 "몇 년"을 새기는 칸이 두 종류 있어요. 달력의 연도(`yyyy`)와 **주 단위로 센 연도**(`YYYY`)예요. 1년 중 대부분은 같지만, 연말 며칠은 주 단위 연도가 벌써 다음 해예요. 칸을 잘못 새기면 12월 말에만 다음 해가 찍혀요.
>
> **비유가 깨지는 지점**: 도장은 로캘을 품고 있어요. 같은 패턴이라도 서버의 기본 로캘에 따라 `Oct`/`10월`이 바뀌고, `YYYY`가 바뀌는 날짜도 달라져요. 그리고 판독기는 기본 설정에서 생각보다 **관대해서**, 2월 30일을 오류 없이 2월 28일로 읽어요(5절).

## 2. 왜 필요할까 — 글자로 바뀌는 순간 사고가 난다

시간 객체 안에서는 타입이 실수를 막아 줘요. 하지만 화면에 보여 주고, 로그에 남기고, API로 보내고, 사용자 입력을 받는 순간 **문자열**이 돼요. 이때 생기는 사고는 대부분 세 가지예요.

- **기계용 문자열을 사람용 모양으로** 보내기: 받는 쪽이 `2026. 10. 23. 오후 4:30`을 파싱하지 못해요 → ISO 형식을 써요(3절)
- **패턴 글자 실수**: `YYYY`, `mm`, `hh`. 테스트하는 날에는 맞다가 특정 날짜에만 틀려요(4절)
- **관대한 파싱**: 잘못된 입력이 조용히 다른 날짜가 돼요(5절)

## 3. 세 가지 포맷 — ISO, 패턴, 지역화

실습 `Formats.java`예요.

```text
① ISO_LOCAL_DATE      2026-10-23
   ISO_OFFSET_DATE_TIME 2026-10-23T16:30:05.123+09:00
   ISO_ZONED_DATE_TIME  2026-10-23T16:30:05.123+09:00[Asia/Seoul]
   ISO_INSTANT          2026-10-23T07:30:05.123Z
   BASIC_ISO_DATE       20261023+0900   RFC_1123 Fri, 23 Oct 2026 16:30:05 +0900
② 2026-10-23 16:30:05.123 | 2026년 10월 23일 (금) 오후 4시 30분 | Friday, October 23, 2026 4:30 PM
③ ko_KR  FULL=2026년 10월 23일 금요일 | MEDIUM=2026. 10. 23. 오후 4:30:05 | SHORT=오후 4:30
③ en_US  FULL=Friday, October 23, 2026 | MEDIUM=Oct 23, 2026, 4:30:05 PM | SHORT=4:30 PM
③ de_DE  FULL=Freitag, 23. Oktober 2026 | MEDIUM=23.10.2026, 16:30:05 | SHORT=16:30
③ ja_JP  FULL=2026年10月23日金曜日 | MEDIUM=2026/10/23 16:30:05 | SHORT=16:30
```

| 종류 | 만드는 법 | 쓰는 곳 |
|---|---|---|
| **ISO 상수** | `DateTimeFormatter.ISO_LOCAL_DATE`, `ISO_OFFSET_DATE_TIME`, `ISO_INSTANT` … | 기계끼리: API·JSON·로그·DB 문자열. 각 타입의 `toString`/`parse` 기본값이기도 해요(08-03) |
| **패턴** | `ofPattern("uuuu-MM-dd HH:mm", 로캘)` | 정해진 모양이 필요할 때: 파일 이름, 외부 시스템 규격, 화면 고정 형식 |
| **지역화** | `ofLocalizedDate(FormatStyle.FULL)` + `withLocale(로캘)` | 사람에게 보여 줄 때. 나라마다 알맞은 순서·구분자·이름을 CLDR 데이터가 정해요(07-16) |

- **기계용은 ISO, 사람용은 지역화**가 기본 원칙이에요. 패턴은 그 사이 "모양이 정해져 있을 때" 써요.
- 패턴의 `E`(요일)·`MMMM`(달 이름)·`a`(오전/오후)는 **로캘의 말**로 찍혀요. `ofPattern(패턴)`처럼 로캘을 안 주면 **JVM 기본 로캘**을 쓰니, 서버마다 결과가 달라질 수 있어요. 기계용 패턴에는 `Locale.ROOT`(또는 `Locale.US`)를 명시해요.
- 포맷터는 **불변**이라 `static final` 상수로 만들어 공유해요. `ofPattern`은 호출할 때마다 패턴을 해석하니 반복문 안에서 매번 만들지 않아요.

### `Instant`를 찍으려면 시간대를 줘야 해요

```text
⑤ 패턴으로 Instant 포맷 → Unsupported field: Year
   withZone(Asia/Seoul) → 2026-10-23 16:30, withZone(UTC) → 2026-10-23 07:30
```

`Instant`에는 연·월·일이 없어서(08-05) 패턴으로 바로 찍을 수 없어요. 포맷터에 `withZone(zone)`을 주면 그 시간대의 벽시계로 바꿔 찍어요. 어느 시간대로 찍었는지가 결과에 드러나지 않으니, 로그에는 `ISO_INSTANT`(UTC, `Z` 표시)를 쓰는 게 안전해요.

**핵심 정리** — 기계용은 ISO 상수, 사람용은 지역화 포맷, 고정 모양은 패턴(로캘 명시). 포맷터는 불변이라 상수로 공유. `Instant`는 `withZone`으로.

## 4. 패턴 글자 — 대소문자 하나가 사고를 낸다

### `yyyy`와 `YYYY`

`y`는 **연도**(달력의 해)이고, `Y`는 **주 기반 연도(week-based-year)** 예요. 주 기반 연도는 "그 날짜가 속한 **주**가 몇 년의 주인가"라서, 연말 며칠은 다음 해의 첫 주에 속할 수 있어요. 실습 `Letters.java`로 2025년 12월 27일부터 2026년 1월 1일까지를 `YYYY`로 찍어 봐요.

```text
① YYYY ko_KR (주 시작 SUNDAY, 첫 주 최소 1일) 12월 27→2025  28→2026✗ 29→2026✗ 30→2026✗ 31→2026✗ 1→2026
① YYYY en_US (주 시작 SUNDAY, 첫 주 최소 1일) 12월 27→2025  28→2026✗ 29→2026✗ 30→2026✗ 31→2026✗ 1→2026
① YYYY en_GB (주 시작 MONDAY, 첫 주 최소 4일) 12월 27→2025  28→2025  29→2026✗ 30→2026✗ 31→2026✗ 1→2026
   yyyy는 언제나: 2025-12-29
```

- 1년 중 대부분은 `YYYY`와 `yyyy`가 같아서, **테스트하는 날에는 버그가 안 보여요.** 연말 며칠(해에 따라 연초 며칠)에만 1년이 틀려요.
- 주 기반 연도는 **로캘의 주 규칙**을 따라요. 한국·미국은 "일요일 시작, 1월 1일이 든 주가 1주차"라 12월 28일부터, 영국(ISO 8601과 같은 규칙)은 "월요일 시작, 4일 이상 걸친 주가 1주차"라 12월 29일부터 바뀌었어요. **같은 코드가 서버 로캘에 따라 다른 날 깨져요**(🔥 실무 사고).
- 주 기반 연도는 `YYYY-'W'ww`(2026-W01)처럼 **주차와 함께** 쓸 때만 의미가 있어요. 날짜(`MM-dd`)와 함께 쓰는 `YYYY`는 거의 항상 버그예요.

### 대소문자 하나 차이

```text
② 2026-02-05 15:07:09 → MM=02 vs mm=07 | HH=15 vs hh=03 | dd=05 vs DD=36 | ss=09 vs SS=00 |
   DD(올해 며칠째) 2026-12-31 → 365, hh 오전·오후 없이 15시 → 03:07 (03시인지 15시인지 모름)
```

| 글자 | 뜻 | 헷갈리는 짝 |
|---|---|---|
| `y` / `u` | 연도(연호 기준) / 연도(부호 있음) | `Y` 주 기반 연도 |
| `M` | 월 (`MMM` = Oct/10월, `MMMM` = October) | `m` **분** |
| `d` | 일 | `D` **올해 몇 번째 날**(1~366) |
| `H` | 시(0\~23) | `h` 시(1\~12, **`a`와 함께**만), `k` 시(1\~24) |
| `m` | 분 | `M` 월 |
| `s` | 초 | `S` **초의 분수**(소수점 아래) |
| `E` | 요일 (`E` = 금/Fri, `EEEE` = 금요일/Friday) | `e`/`c` 로캘 기준 요일 숫자 |
| `a` | 오전/오후 | `B` 하루 중 때(오후, 밤, in the afternoon) |

`hh`를 `a` 없이 쓰면 03:07이 새벽 3시인지 오후 3시인지 알 수 없어요. 24시간제는 `HH`예요.

### 시간대·오프셋 글자

```text
③ VV    → Asia/Seoul
③ z     → KST
③ zzzz  → Korean Standard Time
③ O     → GMT+9
③ XXX   → +09:00
③ xx    → +0900
③ Z     → +0900
   'X' 와 'x' 의 차이(UTC일 때): XXX → Z, xxx → +00:00
```

기계용으로는 시간대 ID(`VV`)나 오프셋(`XXX`)을 쓰고, `z`(약어)는 **사람에게 보여 줄 때만** 써요. 08-01에서 봤듯 약어는 겹치고 파싱하면 모호해요. `X`는 UTC일 때 `Z`를, `x`는 `+00:00`을 찍어요. 받는 쪽이 `Z`를 모르면 `xxx`를 써요.

**핵심 정리** — `yyyy`(연도) ≠ `YYYY`(주 기반 연도, 연말에 다음 해). `MM` 월/`mm` 분, `HH` 24시간/`hh`는 `a`와 함께, `dd` 일/`DD` 연중 일수. 기계용 시간대는 `VV`·`XXX`.

## 5. 파싱 — 생각보다 관대한 기본값

> [!example]- 🔮 예측해 보기: `ofPattern("uuuu-MM-dd")`로 "2026-02-30"을 읽으면? (클릭해서 정답 확인)
> ```java
> LocalDate d = LocalDate.parse("2026-02-30", DateTimeFormatter.ofPattern("uuuu-MM-dd"));
> System.out.println(d);
> ```
> **정답**: `2026-02-28` — **예외 없이** 2월 28일이 돼요.
> **해설**: `ofPattern`으로 만든 포맷터의 기본 해석 방식은 **`SMART`** 예요. `SMART`는 일을 1\~31 범위로만 검사하고, 그달에 없는 날(29\~31일)은 **그달 말일로 바꿔요**. 그래서 2월 30일, 4월 31일이 오류 없이 말일이 돼요. 반면 `ISO_LOCAL_DATE`(그리고 `LocalDate.parse(문자열)`)는 `STRICT`라 거부해요. 사용자 입력 검증에 `ofPattern`을 그대로 쓰면 잘못된 날짜가 통과해요.

실습 `Parsing.java`로 세 가지 해석 방식(`ResolverStyle`)을 비교해요.

```text
① STRICT  yyyy-MM-dd "2026-02-30" → ✗ Text '2026-02-30' could not be parsed: Unable to obtain LocalDate from TemporalAccessor: {YearOfEra=2026, MonthOfYear=2, DayOfMonth=30},ISO of type java.time.format.Parsed
① STRICT  uuuu-MM-dd "2026-02-30" → ✗ Text '2026-02-30' could not be parsed: Invalid date 'FEBRUARY 30'
① SMART   yyyy-MM-dd "2026-02-30" → 2026-02-28
① SMART   uuuu-MM-dd "2026-02-30" → 2026-02-28
① LENIENT yyyy-MM-dd "2026-02-30" → 2026-03-02
① LENIENT uuuu-MM-dd "2026-02-30" → 2026-03-02
   ISO_LOCAL_DATE(STRICT) "2026-02-30" → ✗ Text '2026-02-30' could not be parsed: Invalid date 'FEBRUARY 30'
```

| 방식 | 2월 30일 | 쓰는 곳 |
|---|---|---|
| `STRICT` | 거부 | **입력 검증**. ISO 상수의 기본값 |
| `SMART` | 2월 28일(말일로) | `ofPattern`의 기본값. 범위를 크게 벗어난 값(13월, 32일)만 거부 |
| `LENIENT` | 3월 2일(넘침) | 옛 `Calendar`처럼 넘겨 계산. 거의 쓰지 않음 |

- 엄격하게 읽으려면 `.withResolverStyle(ResolverStyle.STRICT)`를 붙여요. 이때 **연도는 `uuuu`** 로 써야 해요. `yyyy`는 "연호(서기/기원전) 안의 연도"라서, 연호(`G`)가 없으면 `STRICT`가 어느 해인지 확정하지 못하고 실패해요(첫 줄). 2월 30일 때문이 아니에요. 멀쩡한 `"2026-02-28"`도 `STRICT` + `yyyy`로는 같은 메시지로 실패해요.
- 실패 메시지는 **어디서 틀렸는지(인덱스)** 를 알려 줘요. `"2026/10/23"`은 인덱스 4(`/`), `"2026-10-23 16:30"`을 ISO로 읽으면 인덱스 10(공백, `T`가 와야 함)에서 실패해요.

```text
② ✗ Text '2026/10/23' could not be parsed at index 4
   ✗ Text '2026-10-23 16:30' could not be parsed at index 10
③ "23 Oct 2026" → 2026-10-23, "23 OCT 2026" → ✗ Text '23 OCT 2026' could not be parsed at index 3
   parseCaseInsensitive → 2026-10-23, 한국어 로캘로 "23 Oct 2026" → ✗ Text '23 Oct 2026' could not be parsed at index 3
```

파싱은 기본적으로 **대소문자를 구분**하고 **로캘의 말**만 알아들어요. `OCT`를 받으려면 `DateTimeFormatterBuilder().parseCaseInsensitive()`, 영어 달 이름을 받으려면 영어 로캘이 필요해요.

> [!warning] ⚠️ 함정: JDK 20부터 영어 시각의 `PM` 앞은 보통 공백이 아니에요
> ```text
> ④ "4:30 PM" 의 PM 앞 문자 = U+202F (NARROW NO-BREAK SPACE)
> ④ "4:30 PM"(U+0020) → ✗ Text '4:30 PM' could not be parsed at index 4
>    "4:30\u202FPM" → 16:30
>    parseLenient() → 16:30, 패턴 "h:mm a" → 16:30
> ```
> JDK 20이 로캘 데이터를 **CLDR 42**로 올리면서, 미국 영어 등의 시각 포맷에서 `PM` 앞 공백이 **좁은 줄바꿈 없는 공백(U+202F)** 으로 바뀌었어요. 눈으로는 똑같아 보여서, 사람이 친 `"4:30 PM"`(보통 공백)을 지역화 포맷으로 파싱하면 실패하고, 반대로 찍은 문자열을 다른 시스템이 못 읽기도 해요. 옛 데이터로 돌리는 `-Djava.locale.providers=COMPAT` 우회는 **JDK 23에서 제거**됐어요(JDK 25에서는 "COMPAT locale provider has been removed" 경고만 나요). 대신 JDK 23부터 `parseLenient()`가 여러 종류의 공백을 같은 것으로 봐 줘요. 기계가 읽을 문자열은 처음부터 지역화 포맷이 아니라 ISO나 고정 패턴(`Locale.ROOT`)으로 만들어요.

**핵심 정리** — `ofPattern`은 `SMART`라 2월 30일을 말일로 읽는다. 검증은 `STRICT` + `uuuu`. 파싱은 대소문자·로캘·공백 종류까지 정확히 맞아야 한다. 기계용 문자열에 지역화 포맷을 쓰지 않는다.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `DateTimeFormatter`는 불변·스레드 안전 → `static final`로 공유(`SimpleDateFormat`과 반대)
> 2. 기계용은 ISO 상수, 사람용은 `ofLocalizedXxx(FormatStyle)` + 로캘, 고정 모양은 `ofPattern(…, 로캘 명시)`
> 3. `yyyy`(연도) vs `YYYY`(주 기반 연도) — 연말 며칠만 다음 해, 로캘에 따라 날짜도 다름
> 4. `MM` 월/`mm` 분, `HH`(24시간)/`hh`(+`a`), `dd` 일/`DD` 연중 일수, `S`는 초의 분수
> 5. `ofPattern`의 기본은 `SMART` → 2월 30일이 2월 28일로. 검증은 `STRICT` + `uuuu`
> 6. `Instant`는 `withZone`이 있어야 패턴으로 찍힌다. 로그는 `ISO_INSTANT`
> 7. JDK 20+ 영어 시각의 `PM` 앞은 U+202F → 지역화 포맷을 기계용으로 쓰지 않는다

## 7. ✅ 스스로 설명해 보기

- [ ] `yyyy`와 `YYYY`가 다른 결과를 내는 날짜와 그 이유를 말할 수 있다
- [ ] `ofPattern`으로 사용자 입력을 검증할 때 생기는 문제와 해결법을 말할 수 있다
- [ ] 기계용·사람용 문자열에 각각 어떤 포맷을 써야 하는지 말할 수 있다
- [ ] `DateTimeFormatter`를 상수로 공유해도 되는 이유를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 2026년 12월 28일(월요일), 한국 로캘 서버의 출력은? (클릭해서 정답 확인)
> ```java
> LocalDate d = LocalDate.of(2026, 12, 28);
> System.out.println(d.format(DateTimeFormatter.ofPattern("YYYY-MM-dd", Locale.KOREA))
>         + " " + d.format(DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.KOREA)));
> ```
> **정답**: `2027-12-28 2026-12-28`
> **해설**: 한국 로캘의 주는 일요일에 시작하고, 1월 1일이 든 주가 다음 해 1주차예요. 2027년 1월 1일(금)이 든 주는 2026년 12월 27일(일)에 시작하니, 12월 28일의 주 기반 연도는 2027이에요. "2027년 12월 28일"이라는 **1년 뒤 날짜**가 찍혀요. 결제일·만료일에 이런 값이 들어가면 큰 사고가 나요.

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> LocalDateTime t = LocalDateTime.of(2026, 10, 23, 16, 7);
> System.out.println(t.format(DateTimeFormatter.ofPattern("yyyy-mm-dd hh:MM")));
> ```
> **정답**: `2026-07-23 04:10`
> **해설**: `mm`은 **분**(07), `hh`는 12시간제 시(16시 → 04), `MM`은 **월**(10)이에요. 월과 분이 뒤바뀌고 오후 정보도 사라졌어요. 의도한 패턴은 `yyyy-MM-dd HH:mm`이에요. 분이 마침 월과 같은 숫자인 시각에 테스트하면 놓치기 쉬워요.

> [!success] ➡️ 다음 노트
> [[08-08_Clock|08-08 Clock]] — `LocalDate.now()`가 코드 곳곳에 박혀 있으면 "12월 31일 23시 59분"을 어떻게 테스트할까요? 시간을 주입하는 `Clock`이에요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(파싱의 두 단계: 필드 모으기와 해석, `DateTimeFormatterBuilder`, 선택 구간과 `parseBest`, 숫자 체계와 `localizedBy`, 로캘 데이터의 버전) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/08-07/` (`Formats.java`, `Letters.java`, `Parsing.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/08-07
> javac -d out *.java
> java -cp out Formats
> java -cp out Letters
> java -cp out Parsing
> java -Duser.language=en -Duser.country=GB -cp out Formats   # 기본 로캘을 바꿔 보기
> ```
> **변형 과제**
> 1. `Letters`의 날짜 범위를 2026-12-25 ~ 2027-01-03으로 바꿔, 올해 연말엔 어느 날부터 `YYYY`가 틀리는지 확인해 보세요.
> 2. "2026-10-23", "2026/10/23", "20261023" 세 형식을 모두 받는 포맷터를 `DateTimeFormatterBuilder`의 `appendOptional`로 만들어 보세요.
> 3. `ofPattern("uuuu-MM-dd")`에 `.withResolverStyle(ResolverStyle.STRICT)`를 붙여 "2028-02-29"(윤일)와 "2026-02-29"를 읽어 보세요.

### 🔬 내부 동작

#### 파싱은 두 단계

`parse`는 문자열을 바로 `LocalDate`로 만들지 않아요.

1. **필드 모으기**: 패턴의 각 부분이 문자열에서 값을 읽어 `Parsed`라는 임시 객체에 `{YearOfEra=2026, MonthOfYear=2, DayOfMonth=30}`처럼 모아요.
2. **해석(resolve)**: 모은 필드를 `ResolverStyle`과 달력 규칙으로 조합해 날짜·시각을 만들어요. 2월 30일을 거부할지(STRICT), 말일로 바꿀지(SMART), 넘길지(LENIENT)가 여기서 정해져요.

실습 ①의 STRICT + `yyyy` 실패 메시지에 이 내부가 그대로 보여요. `{YearOfEra=2026, …},ISO of type java.time.format.Parsed`, 즉 "연호 안의 연도(YearOfEra)는 있는데 연호(Era)가 없어서 연도를 확정하지 못했다"는 뜻이에요. `SMART`는 연호가 없으면 서기로 가정해 주지만, `STRICT`는 가정하지 않아요. 그래서 엄격 모드에서는 연호와 상관없는 `u`(proleptic year)를 써요.

`ResolverStyle.SMART`의 Javadoc도 "ISO 달력에서 연-월과 일을 해석할 때 일을 1~31로 확인하고, 마지막 유효일을 넘는 값은 마지막 유효일로 바꾼다"고 적고 있어요. 5절의 2월 28일은 버그가 아니라 **명세된 동작**이에요.

#### `DateTimeFormatterBuilder` — 패턴으로 안 되는 것

`ofPattern`도 내부적으로는 빌더를 써요. 빌더를 직접 쓰면 이런 것들이 돼요.

- `parseCaseInsensitive()` / `parseLenient()`: 대소문자 무시, 관대한 파싱(공백 종류 무시 포함, 23+)
- `appendOptional(formatter)`, `optionalStart()`·`optionalEnd()`: 있어도 되고 없어도 되는 구간
- `parseDefaulting(ChronoField.HOUR_OF_DAY, 0)`: 입력에 없는 필드의 기본값(날짜만 들어와도 `LocalDateTime`으로 읽기)
- `appendValue(ChronoField.YEAR, 4)`, `appendLiteral('-')`: 필드 단위로 조립(패턴 글자를 외울 필요 없음)

패턴의 대괄호 `[ ]`가 선택 구간이에요. 실습 ⑤는 선택 구간이 있는 포맷터와 `parseBest`로, 입력에 들어 있는 정보만큼 가장 구체적인 타입을 골라 받아요.

```text
⑤ 2026-10-23 → LocalDate 2026-10-23
⑤ 2026-10-23T16:30 → LocalDateTime 2026-10-23T16:30
⑤ 2026-10-23T16:30+09:00 → OffsetDateTime 2026-10-23T16:30+09:00
```

#### 숫자 체계 — `withLocale`과 `localizedBy`

```text
localizedBy(ar-EG) → ٢٠٢٦-١٠-٢٣  |  withLocale(ar-EG) → 2026-10-23
```

`withLocale`은 달 이름·요일 같은 **글자**만 그 로캘로 바꾸고, 숫자는 기본 `DecimalStyle`(ASCII 0~9)을 유지해요. `localizedBy`(10+)는 숫자 체계까지 그 로캘을 따라 아랍 숫자 등으로 찍어요. 기계가 읽을 문자열이 `localizedBy`를 거치면 파싱이 깨지니, 사람에게 보여 줄 때만 써요.

#### 지역화 포맷은 JDK 버전마다 바뀔 수 있어요

`ofLocalizedXxx`와 `E`·`MMMM`·`a`의 글자는 JDK에 들어 있는 **CLDR 데이터**에서 와요(07-16). JDK 9에서 CLDR이 기본이 되면서(JEP 252) 많은 로캘의 출력이 바뀌었고, JDK 20의 CLDR 42에서는 공백 문자가 바뀌었어요(⚠️ 함정). JDK를 올릴 때마다 CLDR도 올라가니, **지역화 포맷의 문자열을 테스트에서 하드코딩으로 비교하면** 업그레이드 때 깨져요. 테스트는 "포맷 → 파싱 → 값 비교"로 하거나, 고정 패턴과 `Locale.ROOT`를 써요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 8 | `DateTimeFormatter`(불변·스레드 안전), `ResolverStyle`, `DateTimeFormatterBuilder` | JSR 310 |
| 9 | CLDR이 기본 로캘 데이터 → 지역화 포맷 출력 변화 | JEP 252 |
| 10 | `localizedBy(Locale)`(숫자 체계까지 지역화) | JDK 10 |
| 16 | 패턴 글자 `B`(하루 중 때: "오후", "in the afternoon") | JDK 16 |
| 20 | CLDR 42: 영어 등의 시각 포맷에서 `a` 앞 공백이 U+202F로 | JDK 20 |
| 23 | `COMPAT` 로캘 데이터 제거, 관대한 파싱에서 공백 종류를 느슨하게 비교 | JDK 23 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`YYYY`도 연도니까 써도 된다"
> **사실**: `YYYY`는 **주 기반 연도**라 연말 며칠은 다음 해, 해에 따라 연초 며칠은 전해가 돼요. 날짜와 함께 쓰는 연도는 언제나 `yyyy`(또는 `uuuu`)예요. ErrorProne의 `MisusedWeekYear` 검사가 이 실수를 잡아 줘요.

> [!bug] 🙅 흔한 오해: "포맷터로 파싱되면 올바른 날짜다"
> **사실**: `ofPattern`의 기본값(`SMART`)은 2월 30일을 2월 28일로 바꿔 받아요. 입력 검증에는 `STRICT`를 명시하고, 사용자에게는 무엇이 틀렸는지 알려 줘야 해요.

> [!bug] 🙅 흔한 오해: "날짜 문자열 모양은 JDK가 바뀌어도 그대로다"
> **사실**: ISO 상수와 고정 패턴의 숫자 부분은 그대로지만, 지역화 포맷과 달·요일 이름·오전/오후 표기는 CLDR 데이터를 따라 JDK 버전마다 바뀔 수 있어요(JDK 9, JDK 20의 사례).

### 🏭 20년차 실무 노트

- **포맷터는 한곳에 상수로.** `TimeFormats.API = DateTimeFormatter.ISO_OFFSET_DATE_TIME`, `TimeFormats.FILE = ofPattern("uuuuMMdd_HHmmss", Locale.ROOT)`처럼 모아 두면 `YYYY`·`mm` 실수가 리뷰 한 곳에서 걸러지고, 로캘 누락도 막을 수 있어요.
- **API 계약은 ISO-8601(RFC 3339)로.** `"2026-10-23T16:30:00+09:00"`처럼 오프셋까지 포함한 문자열을 표준으로 두면, 받는 쪽 언어가 무엇이든 파싱 라이브러리가 기본으로 알아들어요. 사람용 문자열을 API로 보내면 상대가 로캘·공백 문제를 떠안아요.
- **입력 검증은 STRICT + 친절한 메시지.** `DateTimeParseException`의 인덱스(`getErrorIndex()`)로 "몇 번째 글자가 틀렸어요"를 알려 줄 수 있어요. 2월 29일 같은 경계값을 테스트에 넣으세요.
- **연말 테스트를 달력에 넣으세요.** `Clock`을 주입해(08-08) 12월 28\~31일, 1월 1\~3일로 날짜 관련 테스트를 돌리는 케이스를 두면 `YYYY`류 버그가 배포 전에 잡혀요.

> [!danger] 🔥 실무 사고 — "12월 29일, API 키 생성일이 1년 뒤로 찍혀요"
> **증상**: 영국 정부의 결제 서비스 GOV.UK Pay에서 2020년 12월 29일(성탄 연휴 뒤 첫 근무일), API 키를 만드는 자동 테스트가 실패했어요. 화면의 생성일이 2020년이 아니라 **2021년**으로 찍혔어요. 개발자의 노트북에서는 재현되지 않았어요.
> **원인**: 날짜 포맷 패턴에 `yyyy` 대신 `YYYY`(주 기반 연도)가 쓰였어요. 개발자 노트북의 기본 로캘은 `en_GB`(월요일 시작, ISO 규칙 → 12월 29일은 아직 2020)였지만, 서비스가 돌던 Docker 컨테이너의 기본 로캘은 `en_US`(일요일 시작 → 12월 27일부터 2021)였어요. 같은 코드가 환경에 따라 다른 날짜를 찍었어요(4절 실험과 같은 차이).
> **해결**: 패턴을 `yyyy`로 고쳤어요. 고칠 것은 그 한 글자뿐이었어요.
> **교훈**: `YYYY`는 1년 중 며칠만, 그것도 **로캘에 따라 다른 날** 틀려서 평소 테스트로는 안 잡혀요. 연도에는 `yyyy`/`uuuu`, 기계용 포맷에는 로캘을 명시하고, 정적 분석(`MisusedWeekYear`)을 켜 두세요. (출처: [GOV.UK 기술 블로그, 2021](https://technology.blog.gov.uk/2021/03/24/how-we-fixed-a-strange-week-year-bug))

### 🎤 면접 포인트

> [!question]- Q. 날짜 포맷 패턴에서 `yyyy`와 `YYYY`의 차이는 무엇이고 왜 위험한가요?
> **답변 뼈대**: `yyyy`는 달력의 연도이고 `YYYY`는 주 기반 연도, 즉 그 날짜가 속한 주가 몇 년의 주인지를 나타냅니다. 연말 며칠은 다음 해 1주차에 속할 수 있어서 `YYYY`로 찍으면 12월 말에 다음 해가 나오고, 주의 시작 요일과 첫 주 규칙이 로캘마다 달라 바뀌는 날짜도 환경마다 다릅니다. 1년 중 대부분은 같은 값이라 테스트에서 놓치기 쉬워 실제 장애 사례가 많습니다. 날짜에는 `yyyy`나 `uuuu`를 쓰고 `YYYY`는 주차(`ww`)와 함께 쓸 때만 씁니다.
> **꼬리 질문** → "`SimpleDateFormat`과 `DateTimeFormatter`의 차이는?" → `SimpleDateFormat`은 내부 `Calendar`를 작업 공간으로 쓰는 가변 객체라 스레드 안전하지 않고, `DateTimeFormatter`는 불변이라 상수로 공유할 수 있습니다. 기본 해석도 다른데, `SimpleDateFormat`은 기본이 lenient라 2월 30일을 3월 2일로 넘기고(`setLenient(false)`로 엄격하게), `DateTimeFormatter.ofPattern`은 기본이 `SMART`라 2월 28일로 맞춥니다. 그래서 검증에는 `ResolverStyle.STRICT`와 `uuuu`를 씁니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4.1): `Formats.java`(①\~⑤: ISO 상수, 패턴, 4개 로캘 지역화, U+202F, `withZone`), `Letters.java`(①\~③: `YYYY` 로캘별, 대소문자 짝, 시간대 글자), `Parsing.java`(①\~⑤: `ResolverStyle` × `yyyy`/`uuuu`, 실패 인덱스, 대소문자·로캘, 공백·`parseLenient`, `parseBest`), 예측·퀴즈 코드, `B` 패턴, `localizedBy(ar-EG)`, `-Djava.locale.providers=COMPAT`의 제거 경고
- `java.time.format.DateTimeFormatter`(패턴 글자 표, `localizedBy` @since 10), `ResolverStyle#SMART` Javadoc("converting any value beyond the last valid day-of-month to be the last valid day-of-month"), JEP 252
- CLDR 42와 공백 변화·JDK 23의 관대한 공백 비교: [nipafx, "JDK 20-23: Support For Unicode CLDR Version 42"](https://nipafx.dev/unicode-cldr-42/) · [Spring Framework wiki, "Date and Time Formatting with JDK 20 and higher"](https://github.com/spring-projects/spring-framework/wiki/Date-and-Time-Formatting-with-JDK-20-and-higher) · JDK-8324665
- `YYYY` 사고: [GOV.UK Technology blog, "How we fixed a strange 'week year' bug" (2021-03-24)](https://technology.blog.gov.uk/2021/03/24/how-we-fixed-a-strange-week-year-bug) · [ErrorProne MisusedWeekYear](https://errorprone.info/api/latest/com/google/errorprone/bugpatterns/MisusedWeekYear.html)
