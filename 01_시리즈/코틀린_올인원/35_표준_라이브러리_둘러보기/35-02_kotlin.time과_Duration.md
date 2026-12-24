---
id: "35-02"
title: kotlin.time과 Duration
part: "[[35-00_표준_라이브러리_둘러보기_지도]]"
type: concept
level: 2
scope: language
platforms: [common]
stability: stable
since: "1.6"
prereq:
  - "[[35-01_표준_라이브러리_패키지_지도]]"
  - "[[14-04_연산자_오버로딩_규약]]"
related:
  - "[[27-03_타임아웃과_자원_정리]]"
  - "[[37-01_시각·날짜·시간대_개념]]"
aliases: [Duration, TimeSource, measureTime, TimeMark, TestTimeSource, 단조 시계, monotonic clock, 벽시계, wall clock]
examples:
  - _examples/core/src/commonMain/kotlin/core/stdlib/Times.kt
  - _examples/core/src/commonTest/kotlin/core/stdlib/TimesTest.kt
  - _examples/core/src/compileErrors/kotlin/core/stdlib/PlainNumber.kt
sources:
  - kotlin-docs:time-measurement
  - kotlin-api:duration
  - kotlin-api:kotlin.time.Clock
  - kotlin-docs:whatsnew23
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/stdlib]
---

# 35-02. kotlin.time과 Duration — 시간에는 단위를 붙이고, 재는 시계를 따로 써요

> **한 줄 요약**: 길이는 `5.minutes`처럼 **단위가 붙은 `Duration`** 으로 나타내고, 걸린 시간은 벽시계가 아니라 **뒤로 가지 않는 스톱워치**(`TimeSource`)로 재요.

![[35-02_two-questions.svg]]

- `Int`로 시간을 받지 않아요. 초인지 밀리초인지 **아무도 몰라요.**
- 벽시계의 두 시각을 빼서 걸린 시간을 구하지 않아요.
- 시계를 **매개변수로** 받으면 기다리지 않고 테스트해요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[35-01_표준_라이브러리_패키지_지도|패키지 지도]]에서 `kotlin.time`이라는 칸을 봤어요.
> **이 노트**는 길이를 나타내고, 재고, 시험하는 법이에요.
> **다음**은 [[35-03_난수·UUID·수학·인코딩|난수·UUID·수학·인코딩]]이에요. 날짜와 시간대는 [[37-01_시각·날짜·시간대_개념|37 파트]]에서 다뤄요.
>
> 이 노트의 목표
> 1. 시간의 길이를 `Duration`으로 주고받을 수 있어요.
> 2. `TimeSource`와 `Clock` 가운데 알맞은 것을 고를 수 있어요.
> 3. 시간에 기대는 코드를 기다리지 않고 테스트할 수 있어요.
>
> 읽는 시간 약 16분 · 회독 레벨 2

## 1. 왜 필요할까

**코드: 얼마 뒤에 알려 줄지 받아요.**

```kotlin title="Times.kt" snippet="_examples/core/src/commonMain/kotlin/core/stdlib/Times.kt#number"
fun remindLater(after: Int): String = "$after 뒤에 알려 드려요"
```

**코드: 부르는 쪽에는 숫자만 보여요.**

```kotlin fragment
remindLater(5)
```

이것을 보고 만든 사람은 5분을, 부르는 사람은 5초를 떠올려요. 둘 다 컴파일되고 둘 다 돌아가요. 천 배 틀린 타임아웃은 이렇게 생겨요.

## 2. 직관

부엌에 시계가 둘 있어요.

- **벽시계**는 "지금 몇 시"를 알려 줘요. 틀리면 누군가 맞춰요. 방금 9시였는데 8시 59분이 되기도 해요.
- **타이머**는 "얼마나 지났나"를 알려 줘요. 지금 몇 시인지는 몰라요. 대신 뒤로 가지 않아요.

달걀을 삶을 때 벽시계를 보다가 누가 시계를 맞추면 달걀을 망쳐요. 타이머를 써야 해요.

> [!tip] 🧩 비유가 깨지는 지점
> 타이머의 숫자는 그 타이머에서만 뜻이 있어요. 다른 컴퓨터나 다시 켠 프로그램의 숫자와 견줄 수 없어요. 저장해 두려면 벽시계의 시각이 필요해요.

## 3. 정확한 정의

| 타입 | 뜻 | 쓰는 곳 |
|---|---|---|
| `Duration` | 시간의 길이. 음수도 돼요 | 타임아웃, 간격 |
| `TimeSource` | 시간이 흐른 만큼 재는 것 | 걸린 시간 |
| `TimeMark` | `TimeSource`에서 찍은 한 점 | 시작, 마감 |
| `Instant` | 세계 어디서나 같은 한 순간 | 주문한 때 |
| `Clock` | 지금의 `Instant`를 알려 주는 것 | 기록 남기기 |

> [!quote] 📜 명세 — [공식 문서 · 시간 측정](https://kotlinlang.org/docs/time-measurement.html)
> 시간은 기본으로 단조 시간 원천으로 재요. 단조 시간은 앞으로만 가고, 시간대 같은 변화에 흔들리지 않아요.

> [!note] 🕰️ Kotlin 2.3부터 — [2.3 새 기능](https://kotlinlang.org/docs/whatsnew23.html)
> `Instant`와 `Clock`은 원래 `kotlinx-datetime`에 있었어요. 표준 라이브러리로 옮겨졌고 2.3.0에서 안정화됐어요. 옛 코드를 옮기는 법은 [[37-03_Instant·Clock_이전에_따른_변경|37-03]]에 있어요.

## 4. 가장 작은 예제

**코드: 받는 타입만 바꿨어요.**

```kotlin title="Times.kt" snippet="_examples/core/src/commonMain/kotlin/core/stdlib/Times.kt#duration"
fun remind(after: Duration): String = "$after 뒤에 알려 드려요"
```

이제 단위를 빠뜨릴 수 없어요.

**코드: 단위 없는 숫자는 컴파일러가 막아요.**

```kotlin title="PlainNumber.kt" snippet="_examples/core/src/compileErrors/kotlin/core/stdlib/PlainNumber.kt#plain"
val fine = remind(5.minutes)
val unclear = remind(5) // ❌ 컴파일 오류(ARGUMENT_TYPE_MISMATCH)
```

![[35-02_unit.svg]]

`Duration`은 셈도 해요.

| 쓰기 | 결과 |
|---|---|
| `5.minutes + 30.seconds` | `5m 30s` |
| `1.5.hours == 90.minutes` | `true` |
| `5.seconds / 2.seconds` | `2.5` |
| `25.hours` | `1d 1h` |
| `90.minutes.inWholeHours` | `1`. 남는 30분은 버려요 |

## 5. 실행 과정 따라가기

3분 동안만 열리는 문 암호를 만들어요.

**코드: 만들 때 마감을 찍어 두고, 지났는지 물어요.**

```kotlin title="Times.kt" snippet="_examples/core/src/commonMain/kotlin/core/stdlib/Times.kt#ticket"
class DoorCode(validFor: Duration, source: TimeSource = TimeSource.Monotonic) {
    private val end: TimeMark = source.markNow() + validFor

    fun opens(): Boolean = end.hasNotPassedNow()

    fun left(): Duration = (-end.elapsedNow()).coerceAtLeast(Duration.ZERO)
}
```

`markNow() + validFor`가 마감이에요. `source`를 밖에서 받는 것에 눈길을 주세요. 테스트에서는 **우리가 돌리는 시계**를 넣어요.

![[35-02_fake-time.svg]]

**코드: `+=`로 시간을 보내요.**

```kotlin title="TimesTest.kt" snippet="_examples/core/src/commonTest/kotlin/core/stdlib/TimesTest.kt#ticket"
@Test
fun theCodeStopsWorkingAfterThreeMinutes() {
    val time = TestTimeSource()
    val code = DoorCode(validFor = 3.minutes, source = time)
    time += 2.minutes
    assertTrue(code.opens())
    assertEquals(1.minutes, code.left())
    time += 1.minutes
    assertFalse(code.opens())
}
```

이 테스트는 3분이 아니라 순식간에 끝나요. 마지막 단언은 "딱 3분"이면 이미 지난 것이라는 규칙까지 고정해요.

그저 걸린 시간이 궁금할 때는 `measureTime { … }`이 가장 짧아요. 결과도 필요하면 `measureTimedValue`를 써요.

## 6. 내부에서는

벽시계로 재면 왜 안 될까요? 컴퓨터는 가끔 인터넷에서 정확한 시각을 받아 자기 시계를 맞춰요. 그때 시각이 뒤로 갈 수 있어요.

**코드: 벽시계로 재는 함수예요. 이렇게 쓰지 않아요.**

```kotlin title="Times.kt" snippet="_examples/core/src/commonMain/kotlin/core/stdlib/Times.kt#wall-clock"
fun elapsedByWallClock(clock: Clock, work: () -> Unit): Duration {
    val start = clock.now()
    work()
    return clock.now() - start
}
```

**코드: 일하는 동안 시계가 맞춰진 것을 흉내 냈어요.**

```kotlin title="TimesTest.kt" snippet="_examples/core/src/commonTest/kotlin/core/stdlib/TimesTest.kt#backwards"
@Test
fun aCorrectedClockMakesTimeGoBackwards() {
    val clock = ScriptedClock("2026-12-24T09:00:10Z", "2026-12-24T08:59:40Z")
    assertEquals((-30).seconds, elapsedByWallClock(clock) { })
}
```

![[35-02_backwards.svg]]

> [!note]- ⚙️ 구현 세부 · Kotlin 2.5.0 — [Duration](https://kotlinlang.org/api/core/kotlin-stdlib/kotlin.time/-duration/)
> `Duration`은 `Long` 하나를 감싼 [[13-11_value_class|value class]]예요. 약 146년까지는 나노초로, 그보다 길면 밀리초로 담아요. 1억 4,600만 년도 넘으면 `INFINITE`가 돼요. JVM의 스톱워치는 `System.nanoTime()`이에요.

## 7. 다른 개념과의 관계

- **[[27-03_타임아웃과_자원_정리|타임아웃]]**: `withTimeout(3.seconds)`, `delay(200.milliseconds)`처럼 코루틴도 `Duration`을 받아요.
- **[[33-01_runTest와_가상_시간|가상 시간]]**: 코루틴 테스트는 `delay`를 건너뛰어요. 이때 시간을 재려면 `testTimeSource`를 넘겨요.
- **[[40-08_JVM_성능_분석과_벤치마크|벤치마크]]**: `measureTime`은 대강 볼 때 써요. 두 방법의 빠르기를 견주는 도구가 아니에요.
- **`java.time.Duration`**: 이름은 같지만 다른 타입이에요. `toJavaDuration()`과 `toKotlinDuration()`으로 오가요.

## 8. 실전 판단 기준과 대안

| 하려는 일 | 고를 것 |
|---|---|
| 얼마나 걸렸는지 로그에 남기기 | `measureTime` |
| 마감이 지났는지 보기 | `TimeSource`와 `TimeMark` |
| 언제 주문했는지 저장하기 | `Clock`과 `Instant` |
| "다음 달 3일 오전 9시" | [[37-02_kotlinx-datetime_기초\|kotlinx-datetime]]. 달력은 표준 라이브러리에 없어요 |

순간을 기록하는 코드도 시계를 밖에서 받아요.

**코드: 기본값이 있어서 평소에는 신경 쓰지 않아도 돼요.**

```kotlin title="Times.kt" snippet="_examples/core/src/commonMain/kotlin/core/stdlib/Times.kt#receipt"
data class Receipt(val menu: String, val paidAt: Instant)

fun pay(menu: String, clock: Clock = Clock.System): Receipt = Receipt(menu, paidAt = clock.now())
```

## 9. 흔한 오해와 실패 사례

**오해 1 — "`1.days`는 내일 이맘때다."** `1.days`는 그냥 24시간이에요. 여름에 시계를 한 시간 당기는 나라에서는 하루가 23시간인 날이 있어요. "내일"은 달력의 말이에요.

**오해 2 — "`Duration`을 문자열로 저장했다 읽으면 된다."** `toString()`의 `1h 30m`도 `Duration.parse`로 읽을 수 있어요. 다른 언어와 주고받는다면 표준 모양인 `toIsoString()`(`PT1H30M`)을 써요. `90분`은 읽지 못해요.

> [!warning] ⚠️ 함정: `inWhole…`은 남는 것을 버려요
> `1_999.milliseconds.inWholeSeconds`는 `1`이에요. 요금이나 진행률을 이렇게 구하면 거의 2초가 1초가 돼요. 소수가 필요하면 `toDouble(DurationUnit.SECONDS)`를 써요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: `Duration`은 대개 객체를 만들지 않아요. 단위를 얻으려고 치르는 값은 없다고 봐도 돼요.
- **안전성**: 마감을 다른 컴퓨터에 넘길 때는 `TimeMark`가 아니라 남은 `Duration`이나 `Instant`로 넘겨요.
- **유지보수**: 설정 파일의 `timeout=30`도 같은 문제예요. `30s`로 적고 `Duration.parse`로 읽어요.

## 11. 확인 문제

1. `fun cacheFor(seconds: Long)`이라는 함수가 있어요. 이름에 단위가 있는데도 무엇이 아쉬울까요?
2. "마지막 로그인 뒤 30일이 지났나"를 `TimeSource.Monotonic`으로 확인하려고 해요. 왜 안 될까요?
3. 로그에 "처리 시간 -120ms"가 찍혔어요. 무엇을 의심할까요?
4. `DoorCode`의 `source`를 없애고 안에서 `TimeSource.Monotonic`을 바로 쓰면 테스트가 어떻게 달라지나요?

> [!example]- 🧩 정답과 해설
> 1. 부르는 쪽에서 `cacheFor(5 * 60 * 1000)`처럼 밀리초를 넣어도 컴파일돼요. `Duration`이면 부르는 자리에 단위가 보여요.
> 2. 프로그램을 다시 켜면 표시가 사라져요. 저장할 수 있는 `Instant`로 기록하고 `Clock`과 견줘요.
> 3. 벽시계로 시작과 끝을 재서 뺐을 거예요. `measureTime`으로 바꿔요.
> 4. 정말로 3분을 기다리거나, 유효 시간을 몇 밀리초로 줄여야 해요. 줄이면 느린 컴퓨터에서 가끔 실패해요.

## 12. 핵심 정리

길이는 `Duration`으로 주고받아 단위를 타입에 맡겨요. 걸린 시간과 마감은 뒤로 가지 않는 `TimeSource`로, 언제였는지는 `Clock`의 `Instant`로 다뤄요. 둘 다 밖에서 받게 만들면 시간을 마음대로 돌리며 시험할 수 있어요.

## 이 개념이 쓰이는 코틀린 노트

- [[27-03_타임아웃과_자원_정리]] — 기다릴 시간을 정하기
- [[37-01_시각·날짜·시간대_개념]] — 순간을 달력으로 바꾸기
- [[37-04_시간_의존_코드_테스트]] — 시계를 주입하는 법 자세히
