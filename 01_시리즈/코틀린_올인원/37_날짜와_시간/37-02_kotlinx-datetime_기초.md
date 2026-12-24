---
id: "37-02"
title: kotlinx-datetime 기초
part: "[[37-00_날짜와_시간_지도]]"
type: concept
level: 2
scope: platform
platforms: [common]
stability: beta
prereq:
  - "[[37-01_시각·날짜·시간대_개념]]"
related:
  - "[[46-03_Gradle_의존성_관리]]"
  - "[[36-05_KSerializer로_직렬화기_만들기]]"
  - "[[37-03_Instant·Clock_이전에_따른_변경]]"
aliases: [kotlinx-datetime, LocalDate, LocalDateTime, TransitionHandler, TimeZoneContext, YearMonth, DateTimeUnit, 날짜 형식]
examples:
  - _examples/datetime/src/commonMain/kotlin/dates/Calendar.kt
  - _examples/datetime/src/commonTest/kotlin/dates/CalendarTest.kt
  - _examples/datetime/src/compileErrors/kotlin/dates/AddToLocal.kt
sources:
  - repo:kotlinx-datetime
  - repo:kotlinx-datetime-changelog
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/stdlib]
---

# 37-02. kotlinx-datetime 기초 — 달력 계산에는 어느 달력인지 적어요

> **한 줄 요약**: `kotlinx-datetime`은 날짜와 시간대를 타입으로 다루는 공식 라이브러리예요. 순간을 **시간대로 읽어** 달력으로 바꾸고, 더하고, 글로 적어요.

![[37-02_map.svg]]

- 날짜끼리의 계산은 `LocalDate`로 해요.
- 월말에서 시작하는 반복은 **첫날에서 세어** 더해요.
- 없는 시각을 만났을 때의 규칙을 **우리가** 정해요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[37-01_시각·날짜·시간대_개념|시각과 시간대]]의 뜻을 나눴어요.
> **이 노트**는 라이브러리의 타입으로 책 모임의 달력을 만들어요.
> **다음**은 [[37-03_Instant·Clock_이전에_따른_변경|Instant·Clock 이전]]이에요. 인터넷의 옛 예제가 왜 안 되는지 알게 돼요.
>
> 이 노트의 목표
> 1. 순간, 날짜, 시각 사이를 오갈 수 있어요.
> 2. 날짜를 더하고 세고, 월말에서 틀리지 않아요.
> 3. 우리말 형식으로 적고, 들어온 글을 안전하게 읽어요.
>
> 읽는 시간 약 17분 · 회독 레벨 2

## 1. 왜 필요할까

표준 라이브러리의 `kotlin.time`은 순간과 길이까지만 다뤄요. "다음 주 목요일", "이번 달 마지막 날"은 달력이 있어야 답해요.

직접 만들면 금방 틀려요.

```kotlin fragment
val nextYear = now + 365.days      // 윤년이면 하루 어긋나요
```

## 2. 직관

탁상 달력과 벽시계를 떠올려요. `LocalDate`는 달력의 한 칸이고, `LocalTime`은 시곗바늘이에요. 둘을 나란히 놓으면 `LocalDateTime`이에요.

달력을 넘겨 "3주 뒤 같은 요일"을 짚는 것은 쉬워요. 그런데 달력만 봐서는 그때가 세계의 어느 순간인지 몰라요. 달력이 걸린 **방이 어디인지** 알아야 해요.

> [!tip] 🧩 비유가 깨지는 지점
> 종이 달력에는 새벽 2시 30분이 늘 있어요. 진짜 세계에는 그 시각이 없는 날이 있어요. 라이브러리가 "어떻게 할까요?"라고 꼭 묻는 까닭이에요(5절).

## 3. 정확한 정의

| 타입 | 담는 것 | 예 |
|---|---|---|
| `LocalDate` | 해, 달, 날 | 생일 |
| `LocalTime` | 시, 분, 초 | 알람 |
| `LocalDateTime` | 둘 다. 시간대는 없어요 | 공연 시작 |
| `YearMonth` | 해와 달 | 카드 유효 기간 |
| `TimeZone` | 어느 곳의 규칙 | `Asia/Seoul` |
| `DateTimeUnit` | 더할 단위 | `DAY`, `MONTH` |
| `DatePeriod` | 달력으로 센 차이 | 1년 1개월 24일 |

순간을 나타내는 `Instant`는 여기에 없어요. 표준 라이브러리의 `kotlin.time`에 있어요.

> [!warning] 🧪 실험적 · Kotlin 2.5.0 — [kotlinx-datetime의 README](https://github.com/Kotlin/kotlinx-datetime)
> 0.9.1은 **베타**이고, README는 API가 바뀔 수 있다고 적어요. 실제로 0.9.0에서 시간대를 얻는 방법이 바뀌었어요. 인터넷의 예제가 안 되면 버전부터 봐요.

## 4. 가장 작은 예제

```kotlin fragment
implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.9.1")
```

**코드: 날짜 하나에 물어볼 수 있는 것이에요.**

```kotlin title="CalendarTest.kt" snippet="_examples/datetime/src/commonTest/kotlin/dates/CalendarTest.kt#parts"
val day = LocalDate(2026, 12, 24)

assertEquals(DayOfWeek.THURSDAY, day.dayOfWeek)
assertEquals(LocalDate(2026, 12, 31), day.yearMonth.lastDay)
assertEquals("2026-12-24T20:00", day.atTime(LocalTime(20, 0)).toString())
```

**코드: 며칠 남았는지 세요.**

```kotlin title="Calendar.kt" snippet="_examples/datetime/src/commonMain/kotlin/dates/Calendar.kt#d-day"
fun dDay(today: LocalDate, event: LocalDate): String {
    val days = today.daysUntil(event)
    return when {
        days > 0 -> "D-$days"
        days == 0 -> "D-DAY"
        else -> "D+${-days}"
    }
}
```

날짜끼리는 시간대가 필요 없어요. `today`를 정할 때만 필요해요. `clock.todayIn(zone)`이 그 일을 해요.

## 5. 실행 과정 따라가기

모임이 시작하는 순간을 구해요. 저장해 둔 것은 그곳의 시각과 시간대 이름이에요.

**코드: 이름으로 규칙을 찾아 순간으로 바꿔요.**

```kotlin title="Calendar.kt" snippet="_examples/datetime/src/commonMain/kotlin/dates/Calendar.kt#start"
fun startOf(meeting: Meeting, zones: TimeZoneContext): Instant =
    meeting.startsAt.toInstant(zones.get(meeting.zoneId), TransitionHandler.USE_OFFSET_BEFORE)
```

`zones`에는 `TimeZoneContext.System`을 건네요. 이 컴퓨터가 아는 시간대의 목록이에요. 매개변수로 받아 두면 다른 목록으로 바꿔 끼울 수 있어요.

마지막 매개변수가 **없는 시각의 규칙**이에요. 뉴욕의 2027년 3월 14일 새벽 2시 30분은 없어요.

![[37-02_handlers.svg]]

**코드: 같은 시각을 세 가지 규칙으로 풀어요.**

```kotlin title="CalendarTest.kt" snippet="_examples/datetime/src/commonTest/kotlin/dates/CalendarTest.kt#handlers"
val missing = LocalDateTime(2027, 3, 14, 2, 30)

fun resolved(handler: TransitionHandler) = missing.toInstant(newYork, handler).toLocalDateTime(newYork).time

assertEquals(LocalTime(3, 30), resolved(TransitionHandler.USE_OFFSET_BEFORE))
assertEquals(LocalTime(3, 0), resolved(TransitionHandler.FIND_EARLIEST_VALID_TIME))
assertFailsWith<IllegalArgumentException> { resolved(TransitionHandler.REJECT_TRANSITIONS) }
```

- 알람이라면 조금 늦더라도 울려야 하니 `USE_OFFSET_BEFORE`가 무난해요. 자바의 `java.time`도 이렇게 해요.
- 테스트에 적어 둔 시각이라면 `REJECT_TRANSITIONS`로 실수를 잡아요.

## 6. 내부에서는

JVM에서는 `java.time`이 일해요. `kotlinx.datetime.LocalDate`가 자바의 `LocalDate`를 감싸고 있어요. 다른 플랫폼에서는 코틀린으로 옮긴 코드가 계산해요.

시간대의 목록은 컴퓨터가 가진 것을 빌려요. 그래서 오래된 컴퓨터는 옛 규칙으로 답할 수 있어요.

> [!info] 🖥️ 플랫폼: JS — [시간대 데이터베이스](https://github.com/Kotlin/kotlinx-datetime#timezone-databases)
> 브라우저는 시간대의 목록을 내주지 않아요. 기본으로는 `SYSTEM`이라는 지금 이곳의 시간대만 있어요. `Asia/Seoul`을 이름으로 찾으려면 `kotlinx-datetime-zoneinfo`를 더하고 `TimeZoneContext.Bundled`를 써요.

그 묶음은 1MB쯤이에요. 웹 화면이라면 꼭 필요한지 먼저 생각해요.

## 7. 다른 개념과의 관계

- **[[35-02_kotlin.time과_Duration|Duration]]**: `Instant`에는 `Duration`을 바로 더해요. `LocalDate`에는 `DateTimeUnit.DAY`처럼 달력의 단위로 더해요.
- **[[36-05_KSerializer로_직렬화기_만들기|직렬화]]**: 직렬화기가 이미 있어서 날짜를 그대로 프로퍼티로 둬요.
- **[[46-03_Gradle_의존성_관리|의존성]]**: 공개 함수가 `LocalDate`를 주고받으면 `api`로 더해야 쓰는 쪽도 봐요.

**코드: 날짜와 순간이 글로 적히는 모양이에요.**

```kotlin title="CalendarTest.kt" snippet="_examples/datetime/src/commonTest/kotlin/dates/CalendarTest.kt#serialized"
val invitation = Invitation("별밤 책 모임", LocalDate(2026, 12, 24), Instant.parse("2026-12-20T09:00:00Z"))

assertEquals(
    """{"title":"별밤 책 모임","day":"2026-12-24","sentAt":"2026-12-20T09:00:00Z"}""",
    Json.encodeToString(invitation),
)
```

## 8. 실전 판단 기준과 대안

사람에게 보여 줄 때는 형식을 만들어 둬요.

**코드: 우리말 초대장의 형식이에요.**

```kotlin title="Calendar.kt" snippet="_examples/datetime/src/commonMain/kotlin/dates/Calendar.kt#format"
private val koreanDays = DayOfWeekNames("월", "화", "수", "목", "금", "토", "일")

val invitationFormat = LocalDateTime.Format {
    monthNumber(Padding.NONE)
    chars("월 ")
    day(Padding.NONE)
    chars("일(")
    dayOfWeek(koreanDays)
    chars(") ")
    amPmMarker("오전", "오후")
    char(' ')
    amPmHour(Padding.NONE)
    char(':')
    minute()
}
```

**코드: 저녁 8시를 적어요.**

```kotlin title="CalendarTest.kt" snippet="_examples/datetime/src/commonTest/kotlin/dates/CalendarTest.kt#format"
val evening = LocalDateTime(2026, 12, 24, 20, 0)

assertEquals("12월 24일(목) 오후 8:00", evening.format(invitationFormat))
assertEquals("20261224", evening.date.format(LocalDate.Formats.ISO_BASIC))
```

형식은 한 번 만들어 `val`에 둬요. 라이브러리에는 나라마다의 달 이름이 들어 있지 않아요. 여러 나라 말로 보여 줘야 한다면 플랫폼의 기능을 써요.

| 상황 | 고를 것 |
|---|---|
| 컴퓨터끼리 주고받아요 | `toString()`과 `parse`. 국제 표준(ISO 8601) 모양이에요 |
| 정해진 모양의 글이에요 | `LocalDate.Format { … }` |
| 여러 나라의 말로 보여 줘요 | JVM의 `DateTimeFormatter`, 브라우저의 `Intl` |
| JVM에서만 돌고 이미 `java.time`을 써요 | 그대로 `java.time` |

## 9. 흔한 오해와 실패 사례

**오해 1 — "`LocalDateTime`에 두 시간을 더하면 된다."** 그런 함수는 없어요.

**코드: 어느 곳의 두 시간인지 몰라서 막아요.**

```kotlin title="AddToLocal.kt" snippet="_examples/datetime/src/compileErrors/kotlin/dates/AddToLocal.kt#add"
fun ending(start: LocalDateTime): LocalDateTime = start + 2.hours // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
```

순간으로 바꾸고, 더하고, 다시 읽어요. 중간에 서머타임이 끼어도 맞아요.

> [!warning] ⚠️ 함정: 월말에서 한 달씩 이어 더해요
> 2월에서 28일로 줄어든 날짜는 3월에도 28일이에요.

![[37-02_month-end.svg]]

**코드: 몇 달째인지로 세면 돌아와요.**

```kotlin title="Calendar.kt" snippet="_examples/datetime/src/commonMain/kotlin/dates/Calendar.kt#payments"
fun paymentDays(first: LocalDate, count: Int): List<LocalDate> =
    List(count) { months -> first.plus(months, DateTimeUnit.MONTH) }
```

**코드: 두 방법의 3월을 견줘요.**

```kotlin title="CalendarTest.kt" snippet="_examples/datetime/src/commonTest/kotlin/dates/CalendarTest.kt#payments"
val first = LocalDate(2027, 1, 31)

assertEquals("[2027-01-31, 2027-02-28, 2027-03-31]", paymentDays(first, 3).toString())

val february = first.plus(1, DateTimeUnit.MONTH)
assertEquals("2027-03-28", february.plus(1, DateTimeUnit.MONTH).toString())
```

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 형식 객체와 시간대는 되풀이해 만들지 않아요.
- **안전성**: 밖에서 온 글은 `parseOrNull`로 읽어요. 없는 날짜도 걸러 줘요.
- **유지보수**: `TimeZoneContext.System.currentTimeZone()`은 서버를 옮기면 달라져요. 서버 코드에서는 시간대를 설정이나 사용자 정보에서 받아요.

**코드: 읽을 수 없는 글은 `null`이에요.**

```kotlin title="CalendarTest.kt" snippet="_examples/datetime/src/commonTest/kotlin/dates/CalendarTest.kt#parse"
assertEquals(LocalDate(2026, 12, 24), LocalDate.parse("2026-12-24"))
assertNull(LocalDate.parseOrNull("2026-2-3"))
assertNull(LocalDate.parseOrNull("2027-02-29"))
assertFailsWith<IllegalArgumentException> { LocalDate.parse("내일") }
```

## 11. 확인 문제

1. `LocalDate(2028, 2, 29).plus(1, DateTimeUnit.YEAR)`는 무엇일까요?
2. 이번 달의 목요일을 모두 구하려면 어떤 타입에서 시작하면 편할까요?
3. 회원이 `"2026-2-3"`이라고 적었어요. `LocalDate.parse`가 실패해요. 어떻게 할까요?

> [!example]- 🧩 정답과 해설
> 1. `2029-02-28`이에요. 없는 날이면 그 달의 마지막 날로 맞춰요.
> 2. `YearMonth`예요. `month.days.filter { it.dayOfWeek == DayOfWeek.THURSDAY }`면 돼요.
> 3. 표준 모양은 두 자리를 채워요. 사람이 적는 칸이라면 `monthNumber(Padding.NONE)`을 쓰는 형식을 만들거나, 달력에서 고르게 해요.

## 12. 핵심 정리

날짜는 `LocalDate`, 순간은 `Instant`로 두고 시간대로 오가요. 순간으로 바꿀 때는 없는 시각의 규칙을 함께 정해요. 반복하는 날짜는 첫날에서 세고, 글은 `parseOrNull`로 읽고, 사람에게는 형식을 만들어 보여 줘요. 아직 베타라서 버전을 올릴 때 바뀐 점을 읽어요.

## 이 개념이 쓰이는 코틀린 노트

- [[37-03_Instant·Clock_이전에_따른_변경]] — 옛 코드를 옮기기
- [[37-04_시간_의존_코드_테스트]] — 달력 계산을 시험하기
- [[38-07_공식_라이브러리_목록과_안정성]] — 다른 공식 라이브러리의 단계
