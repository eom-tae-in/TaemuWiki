---
id: "53-04"
title: 공개 API에 opt-in 요구하기
part: "[[53-00_API와_모듈_설계_지도]]"
type: concept
level: 3
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[07-05_안정성_단계와_opt-in]]"
  - "[[22-02_표준_어노테이션]]"
  - "[[53-01_라이브러리_API_가이드라인]]"
related:
  - "[[53-05_API_단계적_폐기]]"
  - "[[54-03_ABI_검증]]"
  - "[[13-05_인터페이스와_기본_구현]]"
aliases: [공개 API의 opt-in, 실험 API 내놓기, 상속 동의, opt-in requirement, 표식의 졸업]
examples:
  - _examples/library-lab/bangeum/src/main/kotlin/bangeum/Markers.kt
  - _examples/library-lab/bangeum/src/main/kotlin/bangeum/AgoWords.kt
  - _examples/library-lab/bangeum/src/main/kotlin/bangeum/Rounding.kt
sources:
  - kotlin-docs:opt-in-requirements
  - kotlin-docs:evolution-principles
  - kotlin-docs:whatsnew21
checked_kotlin: "2.5.0"
checked_on: 2026-12-25
status: review
tags: [kotlin/engineering]
---

# 53-04. 공개 API에 opt-in 요구하기 — 써 보되 알고 쓰게 해요

> **한 줄 요약**: 아직 자신 없는 API는 **표식**을 붙여 내놓아요. 동의한 사람만 쓸 수 있으니, 바꿔도 놀라는 사람이 없어요.

![[53-04_life.svg]]

- 표식에는 "실험"이라는 말 대신 **무엇이 바뀔 수 있는지** 적어요.
- 쓰는 것은 괜찮고 **구현**만 위험할 때는 `@SubclassOptInRequired`를 써요.
- 안정이 되면 표식을 떼요. 표식 클래스는 지우지 않아요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 남이 만든 [[07-05_안정성_단계와_opt-in|실험 API에 동의]]하는 법과 [[22-02_표준_어노테이션|표식을 만드는 문법]]을 봤어요.
> **이 노트**는 라이브러리를 내놓는 사람으로서 표식을 언제 붙이고 언제 떼는지 다뤄요.
> **다음**은 떠나는 API를 [[53-05_API_단계적_폐기|단계를 밟아 보내는]] 방법이에요.
>
> 이 노트의 목표
> 1. 기능마다 표식을 따로 두고 알맞은 글을 적을 수 있어요.
> 2. 쓰는 사람과 구현하는 사람에게 다른 동의를 받을 수 있어요.
> 3. 표식을 떼는 날 아무도 깨지지 않게 할 수 있어요.
>
> 읽는 시간 약 13분 · 회독 레벨 3

## 1. 왜 필요할까

"약 3시간 전"처럼 올려 적는 함수를 만들었어요. 2시간 30분을 어느 쪽으로 볼지 아직 정하지 못했어요. 써 본 사람의 말을 듣고 싶어요.

그냥 공개하면 그날부터 약속이에요. 다음 판에서 규칙을 바꾸면 누군가의 화면이 달라져요. 감춰 두면 써 볼 사람이 없어요.

둘 사이의 길이 필요해요. **써도 되지만, 바뀔 수 있다는 것을 알고 쓰는** 길이에요.

## 2. 직관

빵집의 **시식 접시**와 같아요. "다음 주에 맛이 바뀔 수 있어요"라고 적혀 있어요. 먹어 본 사람은 맛이 바뀌어도 놀라지 않아요. 진열대의 빵은 달라요. 어제와 같은 맛이라고 믿고 사요.

> [!tip] 🧩 비유가 깨지는 지점
> 시식 접시의 글은 안 읽고 먹을 수 있어요. `ERROR` 표식은 서명하지 않으면 컴파일이 안 돼요. 그래서 "몰랐다"는 말이 나오지 않아요.

## 3. 정확한 정의

**opt-in 요구**(opt-in requirement)는 표식이 붙은 선언을 쓰려면 동의를 적게 하는 장치예요. 표식은 `@RequiresOptIn`을 붙인 어노테이션 클래스예요.

**코드: 라이브러리가 내놓는 표식이에요.**

```kotlin title="Markers.kt" snippet="_examples/library-lab/bangeum/src/main/kotlin/bangeum/Markers.kt#experimental"
/** 새로 내놓은 기능이다. 이름과 결과가 바뀔 수 있다. */
@RequiresOptIn(
    message = "새 기능이에요. 다음 판에서 이름과 결과가 바뀔 수 있어요.",
)
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
public annotation class ExperimentalAgoApi
```

> [!quote] 📜 명세 — [opt-in 요구](https://kotlinlang.org/docs/opt-in-requirements.html)
> 표식은 매개변수가 없고, `BINARY`나 `RUNTIME`으로 남아야 해요. 엄격함은 `ERROR`가 기본이고 `WARNING`도 있어요. 따로 움직이는 기능이 여럿이면 표식도 따로 두라고 권해요.

엄격함을 `WARNING`으로 낮추면 경고를 안 보고 지나갈 수 있어요. 나중에 바꿀 생각이 있다면 `ERROR`로 둬요.

## 4. 가장 작은 예제

**코드: 표식을 붙인 함수예요.**

```kotlin title="Rounding.kt" snippet="_examples/library-lab/bangeum/src/main/kotlin/bangeum/Rounding.kt#rounding"
/** 2시간 40분을 `약 3시간 전`으로 적는다. */
@ExperimentalAgoApi
public fun Duration.toRoundedAgoText(): String =
    if (this < 1.hours) toAgoText()
    else "약 ${toDouble(DurationUnit.HOURS).roundToLong()}시간 전"
```

**결과: 동의 없이 부른 앱이 보는 글이에요.**

```text fragment
A.kt:4:23: error: 새 기능이에요. 다음 판에서 이름과 결과가 바뀔 수 있어요.
```

`message`에 적은 글이 **그대로** 오류가 돼요. 컴파일러가 앞뒤에 아무 말도 붙이지 않으니, 이 한 줄만 읽고도 알 수 있게 적어요.

**코드: 동의하고 써요.**

```kotlin title="EvolvingApiTest.kt" snippet="_examples/library-lab/bangeum/src/test/kotlin/bangeum/EvolvingApiTest.kt#opt-in-test"
@OptIn(ExperimentalAgoApi::class)
@Test
fun roundsLongTimes() {
    val elapsed = 2.hours + 40.minutes
    assertEquals("약 3시간 전", elapsed.toRoundedAgoText())
    assertEquals("3분 전", 3.minutes.toRoundedAgoText())
}
```

## 5. 실행 과정 따라가기

이번에는 말투를 바꿔 끼우는 인터페이스예요. 다음 판에서 `hoursAgo`를 더하고 싶어요. 누구에게 무슨 일이 생길까요?

![[53-04_who.svg]]

넘기는 사람은 새 함수가 있는 줄도 몰라요. 구현한 사람은 `hoursAgo`가 없어서 컴파일이 안 돼요. 그래서 위험한 쪽에만 물어요.

**코드: 인터페이스에는 상속용 표식을 붙이고, 쓰는 함수에는 아무것도 안 붙여요.**

```kotlin title="AgoWords.kt" snippet="_examples/library-lab/bangeum/src/main/kotlin/bangeum/AgoWords.kt#words"
/** 지난 시간을 다른 말로 적는 규칙. */
@SubclassOptInRequired(ExperimentalForInheritanceAgoApi::class)
public interface AgoWords {
    /** 1분이 안 됐을 때. */
    public fun justNow(): String

    /** [minutes]는 1 이상이다. */
    public fun minutesAgo(minutes: Long): String
}

/** 안정이다. 넘기기만 하는 데는 동의가 필요 없다. */
public fun Duration.toAgoText(words: AgoWords): String =
    if (this < 1.minutes) words.justNow()
    else words.minutesAgo(inWholeMinutes)
```

**결과: 동의 없이 구현하면 이렇게 나와요. 이번에는 앞에 설명이 붙어요.**

```text fragment
B.kt:2:18: error: this class or interface requires opt-in to be implemented:
구현하면 다음 판에서 채울 함수가 늘 수 있어요.
```

`3.minutes.toAgoText(EnglishWords)`는 동의 없이 컴파일돼요. 표식이 다르니 두 가지 위험을 따로 알릴 수 있어요.

> [!note] 🕰️ Kotlin 2.1.0부터 — [확장에 동의 요구하기](https://kotlinlang.org/docs/whatsnew21.html)
> `@SubclassOptInRequired`가 들어왔어요. `kotlinx.coroutines`의 `SharedFlow`가 이렇게 쓰고 있어요. 누구나 받아 쓰지만, 직접 구현하려면 동의해야 해요.

## 6. 내부에서는

동의가 **어디까지 번지는지**가 중요해요. 구현한 사람이 다시 열린 인터페이스를 만들면 세 갈래가 있어요.

| 구현한 쪽에 붙인 것 | 그것을 또 구현하는 사람은 |
|---|---|
| `@OptIn(표식::class)` | 아무것도 몰라요. 위험을 여기서 떠안았어요 |
| `@SubclassOptInRequired(표식::class)` | 구현할 때 동의해야 해요 |
| `@표식` | 쓰기만 해도 동의해야 해요 |

라이브러리 안에서 남의 실험 API를 쓸 때도 같아요. 그것이 바뀌어도 내 결과를 지킬 수 있으면 `@OptIn`으로 끊어요. 지킬 수 없으면 내 API에도 표식을 붙여 넘겨요.

> [!warning] ⚠️ 함정: 안에 든 클래스로는 번지지 않아요
> `@SubclassOptInRequired`를 붙인 클래스 안에 중첩 클래스가 있으면, 그 클래스를 상속할 때는 동의를 묻지 않아요. 필요하면 하나하나 붙여요.

## 7. 다른 개념과의 관계

- **[[53-05_API_단계적_폐기|단계적 폐기]]**: 떠나는 것을 알려요. 표식은 들어오는 것을 알려요.
- **[[54-03_ABI_검증|ABI 검증]]**: 표식이 붙은 것은 기록에서 뺄 수 있어요. 약속하지 않은 것이 바뀌었다고 빌드가 멈추지 않아요.
- **`internal`**: 우리 모듈만 써요. 표식은 남도 쓰게 하되 경계선을 그어요.
- **이름이 `experimental`인 패키지**: 공식 라이브러리가 표식과 함께 쓰는 관례예요. 안정이 되면 패키지가 바뀌어서 쓰던 사람이 import를 고쳐야 해요. 표식만 쓰면 그럴 일이 없어요.

## 8. 실전 판단 기준과 대안

![[53-04_choose.svg]]

글은 **결과**를 적어요.

| 이렇게 말고 | 이렇게 |
|---|---|
| 실험적인 API | 다음 판에서 이름과 결과가 바뀔 수 있어요 |
| 주의 필요 | 닫지 않으면 파일이 잠긴 채로 남아요 |
| 내부용 | 우리 플러그인만 써요. 말없이 사라질 수 있어요 |

둘째 줄처럼 실험은 아니지만 **조심해야 하는 API**에도 써요. `kotlinx.coroutines`의 `GlobalScope`에 붙은 `@DelicateCoroutinesApi`가 그런 표식이에요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "표식을 붙였으니 막 바꿔도 된다."** 깨도 된다는 약속이지, 알리지 않아도 된다는 약속은 아니에요. 변경 기록에는 적어요.

**오해 2 — "안정이 됐으니 표식 클래스도 지우자."** 지우면 `@OptIn(ExperimentalAgoApi::class)`라고 적어 둔 앱이 모두 컴파일되지 않아요.

**결과: 표식 클래스를 지운 판으로 다시 컴파일했어요.**

```text fragment
error: unresolved reference 'ExperimentalAgoApi'.
```

공식 안내는 이렇게 권해요. 함수에서는 표식을 떼고, 표식 클래스는 남긴 채 `@Deprecated`를 붙여요. 그러면 동의를 적어 둔 앱은 경고만 봐요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 실행할 때는 하는 일이 없어요. 컴파일할 때만 봐요.
- **안전성**: 자바 컴파일러는 이 표식을 몰라요. 자바에서 부르면 아무 말도 안 나와요. 자바 사용자가 있으면 문서에도 적어요.
- **유지보수**: 표식마다 졸업할 조건을 적어 둬요. "두 판 동안 모양이 안 바뀌면 뗀다"처럼요. 안 그러면 몇 년째 실험인 API가 생겨요.

## 11. 확인 문제

1. 새 기능 둘을 `@ExperimentalAgoApi` 하나로 묶어 내놓았어요. 하나만 먼저 안정이 됐어요. 어떤 점이 불편할까요?
2. 인터페이스에 본문이 있는 함수를 더하면 구현한 사람이 깨지지 않아요. 그래도 `@SubclassOptInRequired`를 붙일 까닭이 있을까요?
3. 동료가 모듈 전체에 `optIn.add("bangeum.ExperimentalAgoApi")`를 켰어요. 무엇을 잃을까요?

> [!example]- 🧩 정답과 해설
> 1. 표식을 떼는 것 자체는 하나만 할 수 있어요. 그런데 쓰는 사람은 한 기능만 믿고 동의할 수 없었어요. 동의 하나에 둘이 딸려 오니까요. 기능마다 표식을 두면 받아들일 위험을 고를 수 있어요.
> 2. 있어요. 본문을 적을 수 없는 함수를 더할 수도 있고, 이미 있는 함수들의 약속이 바뀔 수도 있어요. 함께 맞물려 움직여야 하는 함수들이라면 구현하기 자체가 어렵고요.
> 3. 실험 API를 어디서 쓰는지 안 보여요. 다음 판에서 바뀌었을 때 볼 곳을 찾기 어렵고, 새 코드가 모르고 써도 알려 주지 않아요.

## 12. 핵심 정리

자신 없는 API는 표식을 붙여 내놓고, `message`에는 무엇이 바뀔 수 있는지 적어요. 그 글이 그대로 오류가 돼요. 쓰는 것은 안정인데 구현이 위험하면 `@SubclassOptInRequired`로 구현하는 사람에게만 물어요. 기능마다 표식을 따로 둬요. 안정이 되면 함수에서 떼고, 표식 클래스는 폐기 표시를 달아 남겨요.

> [!note]- 🔎 이 노트에서 확인한 방법
> 라이브러리를 컴파일해 두고, 동의 없이 쓰는 앱과 구현하는 앱을 따로 컴파일해 글을 옮겼어요. 번지는 세 갈래도 하나씩 컴파일해 봤어요. 졸업은 세 판으로 해 봤어요. 표식을 그대로 둔 판, 폐기한 판, 지운 판이에요. 이미 컴파일된 앱은 셋 모두에서 돌았고, 다시 컴파일할 때만 달랐어요.

## 이 개념이 쓰이는 코틀린 노트

- [[55-04_버전_정책과_변경_기록]] — 표식이 붙은 것을 바꾼 판의 번호
- [[38-07_공식_라이브러리_목록과_안정성]] — 공식 라이브러리들의 표식
