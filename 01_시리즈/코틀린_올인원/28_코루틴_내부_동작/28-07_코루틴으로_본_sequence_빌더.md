---
id: "28-07"
title: 코루틴으로 본 sequence 빌더
part: "[[28-00_코루틴_내부_동작_지도]]"
type: concept
level: 3
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[18-09_시퀀스와_지연_평가]]"
  - "[[28-03_중단과_재개의_동작_원리]]"
  - "[[28-04_kotlin.coroutines_저수준_API]]"
related:
  - "[[29-01_Flow가_필요한_이유]]"
  - "[[16-05_수신_객체_지정_람다]]"
  - "[[21-03_@DslMarker로_수신_객체_제한]]"
aliases: [SequenceScope, yieldAll, iterator 빌더, RestrictsSuspension, 제한된 중단, restricted suspension, 생성기, generator]
examples:
  - _examples/concurrency/src/commonMain/kotlin/conc/internals/Sequences.kt
sources:
  - kotlin-api:sequence-builder
  - kotlin-api:SequenceScope
  - kotlin-api:RestrictsSuspension
  - keep:coroutines
  - kotlin-stdlib:SequenceBuilder
checked_kotlin: "2.5.0"
checked_on: 2026-12-23
status: review
tags: [kotlin/coroutines]
---

# 28-07. 코루틴으로 본 sequence 빌더 — 스레드도 라이브러리도 없는 코루틴

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[18-09_시퀀스와_지연_평가|18-09]]의 `sequence { yield(…) }`를 "내놓고 그 자리에서 멈춘다"고만 알고 썼어요. 이제 멈추고 이어지는 원리를 알아요.
> **이 노트**는 그 빌더를 코루틴의 눈으로 다시 봐요. 코루틴이 비동기 전용이 아니라는 것과, 중단을 **일부러 제한하는** 방법을 배워요.
> **다음**은 28 파트를 정리하는 [[28-99_코루틴_내부_동작_복습|복습]]이에요.
>
> 이 노트의 목표
> 1. `sequence { }`가 도는 동안 누가 언제 실행되는지 순서를 말할 수 있어요.
> 2. 그 안에서 `delay`를 못 부르는 까닭을 설명할 수 있어요.
> 3. `sequence`와 `Flow`를 가르는 기준을 말할 수 있어요.
>
> 읽는 시간 약 14분 · 회독 레벨 3

## 1. 왜 필요할까

폴더 안의 폴더를 끝까지 훑어 이름을 하나씩 내놓고 싶어요. 재귀로 쓰면 쉬운데, 결과를 목록에 다 모아야 해요. 파일이 백만 개면 첫 이름을 보려고 백만 개를 기다려요. 하나씩 내놓으려고 `Iterator`를 직접 만들면 "지금 어느 폴더의 몇 번째인지"를 손으로 쌓아 관리해야 해요.

"어디까지 했는지 기억했다가 이어 하기"는 우리가 이미 아는 문제예요. **코루틴이 하는 일**이에요. 그래서 표준 라이브러리는 코루틴으로 이터레이터를 만들어요.

## 2. 직관

**회전초밥집의 주방장과 손님 한 사람**이에요. 주방장은 접시 하나를 내놓고 손을 멈춰요. 손님이 접시를 집어 "다음"이라고 해야 다음 접시를 만들어요. 둘이 같은 자리에서 **번갈아** 일해요. 주방에 사람이 더 필요하지도, 기다리는 시간이 생기지도 않아요.

손님이 두 접시만 먹고 일어나면 주방장은 셋째 접시를 영영 만들지 않아요.

## 3. 정확한 정의

**`sequence { }`** 는 중단 람다를 받아 `Sequence`를 만드는 함수예요. 람다의 수신 객체는 `SequenceScope<T>`이고, 여기에 중단 함수 두 가지가 있어요.

| 함수 | 하는 일 |
|---|---|
| `yield(값)` | 값 하나를 내놓고, 다음 값을 달라고 할 때까지 멈춰요 |
| `yieldAll(여럿)` | 이터레이터·컬렉션·시퀀스의 값을 차례로 내놓아요 |

`SequenceScope`에는 **`@RestrictsSuspension`** 이 붙어 있어요. 이 표시가 붙은 수신 객체의 람다 안에서는 그 수신 객체의 중단 함수만 부를 수 있어요. **제한된 중단(restricted suspension)** 이라고 해요.

> [!quote] 📜 명세 — [`RestrictsSuspension` API](https://kotlinlang.org/api/core/kotlin-stdlib/kotlin.coroutines/-restricts-suspension/)
> 이 표시가 붙은 클래스나 인터페이스를 수신 객체로 하는 확장 중단 함수는, 그 수신 객체의 멤버이거나 확장인 다른 중단 함수만 부를 수 있어요. 그 밖의 중단 함수는 부르지 못해요.

> [!tip] 🧩 비유가 깨지는 지점
> 손님이 일어나면 주방장은 불을 끄고 퇴근해요. `sequence`의 본문은 **퇴근하지 않아요.** 멈춘 채로 그냥 버려져요. 9절에서 이 차이가 문제를 일으켜요.

## 4. 가장 작은 예제

```kotlin title="Sequences.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/internals/Sequences.kt#take-turns"
fun passingPlates(): List<String> {
    val log = mutableListOf<String>()
    val plates = sequence {
        log += "주방: 첫 접시"
        yield("국")
        log += "주방: 둘째 접시"
        yield("밥")
        log += "주방: 문 닫음"
    }
    log += "손님: 앉음"
    for (plate in plates) log += "손님: $plate 먹음"
    return log
}
```

```text fragment
손님: 앉음
주방: 첫 접시
손님: 국 먹음
주방: 둘째 접시
손님: 밥 먹음
주방: 문 닫음
```

`sequence { }`를 만들 때 주방은 아무것도 안 했어요. `for`가 첫 값을 물었을 때 비로소 시작해요.

## 5. 실행 과정 따라가기

`for`는 `hasNext()`와 `next()`를 번갈아 불러요. 그 사이에 코루틴이 재개돼요.

| 손님이 부른 것 | 코루틴 | 돌아온 값 |
|---|---|---|
| `hasNext()` | 처음부터 `yield("국")`까지 | `true` |
| `next()` | 움직이지 않아요 | "국" |
| `hasNext()` | 이어서 `yield("밥")`까지 | `true` |
| `next()` | 움직이지 않아요 | "밥" |
| `hasNext()` | 이어서 본문 끝까지 | `false` |

`yield`가 값을 이터레이터의 필드에 넣고 표식을 돌려주면, 재개를 부른 `hasNext()`가 돌아와요. [[28-03_중단과_재개의_동작_원리|28-03]]의 "멈추면 부른 쪽으로 돌아간다"가 그대로예요. 스레드는 처음부터 하나예요.

멈춘 자리에서 지역 변수도 그대로라 상태를 손으로 관리하지 않아요.

```kotlin title="Sequences.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/internals/Sequences.kt#fibonacci"
val fibonacci: Sequence<Long> = sequence {
    var current = 0L
    var next = 1L
    while (true) {
        yield(current)
        val sum = current + next
        current = next
        next = sum
    }
}
```

1절의 폴더 훑기도 재귀 그대로 쓰면서 하나씩 나와요.

```kotlin title="Sequences.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/internals/Sequences.kt#folder"
class Folder(val name: String, val children: List<Folder> = emptyList())

fun Folder.walk(): Sequence<String> = sequence {
    yield(name)
    for (child in children) yieldAll(child.walk())
}
```

## 6. 내부에서는

> [!note] ⚙️ 구현 세부 · Kotlin 2.5.0 — [`SequenceBuilder.kt`](https://github.com/JetBrains/kotlin/blob/v2.5.0/libraries/stdlib/src/kotlin/collections/SequenceBuilder.kt)
> `SequenceBuilderIterator`라는 객체 **하나**가 세 역할을 해요. 바깥에는 `Iterator`, 본문에는 `SequenceScope`, 코루틴에는 완료 컨티뉴에이션이에요. `yield`는 내장 함수로 자기 컨티뉴에이션을 `nextStep`에 적고 표식을 돌려줘요. `hasNext()`는 `nextStep`을 꺼내 `resume(Unit)`해요. 그래서 값을 내놓을 때마다 새로 만드는 객체가 없어요.
>
> 본문이 예외를 던지면 `hasNext()`를 부른 쪽에서 그대로 나와요. 그 이터레이터를 또 쓰면 `Iterator has failed.`라는 `IllegalStateException`이 나요.

**왜 `delay`를 못 부르게 했을까요?** `hasNext()`는 보통 함수예요. 돌아올 때는 값이 있거나 끝나 있어야 해요. 본문이 `delay`에서 멈추면 `yield`도 끝도 아닌 상태로 돌아와, 답할 말이 없어요. 실행 중에 고장 나는 대신 **컴파일러가 처음부터 막아요.**

```kotlin title="RestrictedErrors.kt" snippet="_examples/concurrency/src/compileErrors/kotlin/conc/internals/RestrictedErrors.kt#restricted"
suspend fun waitForever(): Unit = suspendCoroutine { }

val impatient = sequence {
    yield(1)
    waitForever() // ❌ 컴파일 오류(ILLEGAL_RESTRICTED_SUSPENDING_FUNCTION_CALL)
}
```

## 7. 다른 개념과의 관계

**본문을 나누려면 `SequenceScope`의 확장 함수로 만들어요.** 확장이라서 제한을 지키며 `yield`를 부를 수 있어요.

```kotlin title="Sequences.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/internals/Sequences.kt#helper"
suspend fun SequenceScope<Int>.countDown(from: Int) {
    for (number in from downTo 1) yield(number)
}

val launchCount: Sequence<Int> = sequence {
    countDown(from = 3)
    yield(0)
}
```

**Flow는 이 제한을 푼 것**이에요. 값을 꺼내는 쪽도 중단 함수가 되어 기다릴 수 있어요.

| | `sequence { }` | `flow { }` |
|---|---|---|
| 값을 내놓기 | `yield` | `emit` |
| 꺼내는 쪽 | 보통 함수. `for`, `toList()` | 중단 함수. `collect` |
| 사이에 `delay`나 네트워크 | 컴파일 오류 | 돼요 |
| 취소 | 없어요 | 돼요 |
| 필요한 것 | 표준 라이브러리만 | `kotlinx.coroutines` |

- [[21-03_@DslMarker로_수신_객체_제한]] — 어노테이션으로 람다 안에서 할 수 있는 일을 좁히는 또 다른 예.
- [[29-01_Flow가_필요한_이유]] — 기다려야 하는 값의 흐름.

## 8. 실전 판단 기준과 대안

| 상황 | 고를 것 |
|---|---|
| 값이 이미 다 있고 작아요 | 목록 |
| 다음 값이 앞 값 하나로 정해져요 | `generateSequence` |
| 상태가 여럿이거나, 재귀이거나, 조건에 따라 내놓아요 | `sequence { }` |
| 값을 만들며 기다려야 해요 | `flow { }` |
| `Iterator`를 돌려주는 API를 구현해요 | `iterator { }` |

## 9. 흔한 오해와 실패 사례

- **"`sequence`는 백그라운드에서 미리 만들어 둔다."** 달라고 할 때 그 자리에서 만들어요. 오래 걸리는 계산이면 꺼내는 쪽이 그만큼 기다려요.
- **"두 번 돌아도 한 번만 계산한다."** 순회할 때마다 본문을 처음부터 다시 실행해요. 결과를 남기려면 `toList()`예요.

> [!warning] ⚠️ 함정
> **`sequence` 안에서 자원을 열기.** 끝까지 돌지 않으면 `finally`가 실행되지 않아요.
> ```kotlin title="Sequences.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/internals/Sequences.kt#left-open"
> fun leftOpen(): List<String> {
>     val log = mutableListOf<String>()
>     val lines = sequence {
>         log += "열기"
>         try {
>             yield("첫 줄")
>             yield("둘째 줄")
>         } finally {
>             log += "닫기"
>         }
>     }
>     log += lines.first()
>     return log
> }
> ```
> 결과는 `[열기, 첫 줄]`이에요. "닫기"가 없어요. `first()`는 하나만 꺼내고 가 버렸고, 멈춘 본문은 아무도 다시 부르지 않아요. 취소라는 것이 없기 때문이에요. 파일은 바깥에서 `use`로 열고 그 안에서 시퀀스를 끝까지 써요. `flow`라면 취소가 있어 `finally`가 실행돼요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 값마다 재개 한 번이 들어요. 숫자 수백만 개를 더하는 뜨거운 반복에서는 평범한 `for`가 빨라요. 측정하고 정해요.
- **안전성**: 이터레이터 하나를 여러 스레드가 함께 돌리지 않아요. 상태를 지키는 장치가 없어요.
- **유지보수**: 본문이 길어지면 7절처럼 확장 함수로 나눠요. 직접 만드는 빌더에도 기다리면 안 되는 이유가 있으면 `@RestrictsSuspension`을 붙여 규칙을 컴파일러에 맡겨요.

## 11. 확인 문제

1. `fibonacci.take(3).toList()`를 부르면 본문의 `yield`는 몇 번 불리나요?
2. `sequence { }` 안에서 `launch { }`나 `runBlocking { delay(10) }`은 될까요?
3. 폴더 훑기를 화면에 보여 주면서, 폴더마다 서버에 크기를 물어야 해요. 무엇을 쓸까요?

> [!example]- 🧩 정답과 해설
> 1. 세 번이에요. `take(3)`은 셋을 받은 뒤 더 묻지 않아요.
> 2. `launch`는 스코프가 없어 부를 수 없어요. `runBlocking`은 보통 함수라 컴파일은 돼요. 하지만 꺼내는 쪽의 스레드를 막아요. 규칙을 피해 간 것이지 해결한 것이 아니에요.
> 3. `flow { }`예요. 서버에 묻는 동안 기다려야 하고, 화면을 닫으면 멈춰야 해요.

## 12. 핵심 정리

`sequence { }`는 스레드도 `kotlinx.coroutines`도 쓰지 않는 코루틴이에요. `yield`에서 멈추고, 다음 값을 물으면 그 자리에서 이어져요. 값을 묻는 쪽이 보통 함수라 기다릴 수 없어서, `@RestrictsSuspension`이 다른 중단 함수를 컴파일할 때 막아요. 취소가 없어 끝까지 돌지 않으면 `finally`가 실행되지 않으니 자원은 바깥에서 관리해요. 기다림과 취소가 필요하면 `Flow`로 가요.

## 이 개념이 쓰이는 코틀린 노트

- [[28-99_코루틴_내부_동작_복습]]
- [[29-01_Flow가_필요한_이유]]
- [[29-02_Flow_기초]]
