---
id: "17-04"
title: noinline과 crossinline
part: "[[17-00_inline_함수_지도]]"
type: concept
level: 3
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[17-02_inline_함수]]"
  - "[[17-03_비지역_반환]]"
related:
  - "[[13-09_object와_companion_object]]"
  - "[[17-06_inline_사용_판단_기준]]"
aliases: [noinline, crossinline]
examples:
  - _examples/core/src/commonMain/kotlin/core/inlining/NoinlineCrossinline.kt
  - _examples/core/src/compileErrors/kotlin/core/inlining/InlineRules.kt
sources:
  - kotlin-docs:inline-functions
checked_kotlin: "2.4.21"
checked_on: 2026-12-23
status: review
tags: [kotlin/inline]
---

# 17-04. noinline과 crossinline — 오류가 알려 주는 두 낱말

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[17-03_비지역_반환|비지역 반환]]이 펼쳐진 람다에서만 된다는 것을 봤어요.
> **이 노트**는 `inline` 함수의 람다 매개변수에 붙이는 `noinline`과 `crossinline`이에요. 외울 것이 아니라, **컴파일 오류가 왜 나는지** 알면 저절로 골라져요.
> **다음**은 `inline`을 프로퍼티와 공개 API에 쓰는 [[17-05_inline_프로퍼티와_@PublishedApi|inline 프로퍼티와 `@PublishedApi`]]예요.
>
> 이 노트의 목표
> 1. 두 오류 메시지를 보고 어느 낱말이 필요한지 알아요.
> 2. 각 낱말이 무엇을 포기하는지 말할 수 있어요.
> 3. 낱말 없이 설계를 바꾸는 편이 나은 때를 알아요.
>
> 읽는 시간 약 15분 · 회독 레벨 3

## 1. 왜 필요할까

`inline` 함수를 만들다 보면 이런 오류를 만나요.

```kotlin title="InlineRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/inlining/InlineRules.kt#parameter-rules"
inline fun keep(block: () -> Unit): () -> Unit = block // ❌ 컴파일 오류(USAGE_IS_NOT_INLINABLE)

inline fun later(block: () -> Unit): () -> Unit = { block() } // ❌ 컴파일 오류(NON_LOCAL_RETURN_NOT_ALLOWED)
```

IDE는 `noinline`이나 `crossinline`을 붙이라고 권해요. 시키는 대로 하면 오류는 사라져요. 그런데 두 낱말은 하는 일이 정반대에 가까워요.

## 2. 직관

펼쳐진 람다는 **공중에 흩어진 글자**예요. 물건이 아니에요. 그래서 두 가지가 곤란해요.

- 글자를 **상자에 넣거나 남에게 줄 수 없어요.** 넣으려면 물건으로 남겨 둬야 해요 → `noinline`
- 글자를 **다른 방으로 옮겨 적으면**, "나가세요"라는 말이 어느 방에서 나가라는 뜻인지 어긋나요. 옮겨 적으려면 그 말을 안 쓰기로 약속해야 해요 → `crossinline`

## 3. 정확한 정의

| | 람다의 몸 | 할 수 있는 것 | 포기하는 것 |
|---|---|---|---|
| (없음) | 펼쳐져요 | `inline` 함수 안에서 바로 부르기, 다른 `inline` 함수에 넘기기 | 값으로 다루기 |
| `noinline` | 펼쳐지지 않아요 | 저장, 돌려주기, 아무 함수에나 넘기기 | 비용 절약, 비지역 반환 |
| `crossinline` | 펼쳐져요 | 안쪽 람다나 객체 안에서 부르기 | 비지역 반환 |

> [!quote] 📜 명세 — [공식 문서 · noinline](https://kotlinlang.org/docs/inline-functions.html#noinline)
> 인라인할 수 있는 람다는 `inline` 함수 안에서 부르거나 인라인할 수 있는 인자로 넘기는 것만 돼요. `noinline` 람다는 필드에 저장하거나 넘겨주는 등 마음대로 다룰 수 있어요. 지역 객체나 안쪽 함수처럼 다른 실행 문맥에서 람다를 부르는 `inline` 함수는, 그 매개변수가 비지역 반환을 쓸 수 없다고 `crossinline`으로 표시해요.

> [!tip] 🧩 비유가 깨지는 지점
> `crossinline`이라고 해서 **비용이 다 사라지는 것은 아니에요.** 몸은 펼쳐지지만, 펼쳐지는 곳이 안쪽 람다나 객체의 몸이에요. 그 안쪽 객체는 여전히 만들어져요.

## 4. 가장 작은 예제

버튼을 누를 때 할 일은 **저장**해 둬야 해요.

```kotlin title="NoinlineCrossinline.kt" snippet="_examples/core/src/commonMain/kotlin/core/inlining/NoinlineCrossinline.kt#noinline"
class Buttons {
    private val actions = mutableListOf<() -> Unit>()

    fun keep(action: () -> Unit) {
        actions += action
    }

    fun clickAll() = actions.forEach { it() }
}

inline fun addButton(buttons: Buttons, label: () -> String, noinline onClick: () -> Unit): String {
    buttons.keep(onClick)
    return "버튼 ${label()}"
}
```

`label`은 그 자리에서 불러 펼쳐지고, `onClick`은 목록에 들어가야 하니 객체로 남아요. 한 함수에서 매개변수마다 다르게 정할 수 있어요.

## 5. 실행 과정 따라가기

이번에는 람다를 저장하지 않지만, **다른 함수의 몸 안**에서 불러요.

```kotlin title="NoinlineCrossinline.kt" snippet="_examples/core/src/commonMain/kotlin/core/inlining/NoinlineCrossinline.kt#crossinline"
interface Task {
    fun run()
}

inline fun task(log: MutableList<String>, crossinline body: () -> Unit): Task = object : Task {
    override fun run() {
        log += "시작"
        body()
        log += "끝"
    }
}

fun taskExample(): List<String> {
    val log = mutableListOf<String>()
    val task = task(log) {
        if (log.size > 5) return@task
        log += "일 ${log.size}"
    }
    log += "만들기만 함"
    task.run()
    task.run()
    return log
}
```

결과는 `[만들기만 함, 시작, 일 2, 끝, 시작, 일 5, 끝]`이에요.

1. `task(log) { … }`는 객체를 만들 뿐, 몸을 실행하지 않아요. 그래서 "만들기만 함"이 먼저예요.
2. `task.run()`이 불릴 때 비로소 몸이 돌아요. 이때 `taskExample`의 `task(log)` 줄은 이미 지나갔어요.
3. 몸에 `return`이 있었다면 무엇을 끝낼까요? `run`이 불리는 때와 장소를 알 수 없으니 뜻이 정해지지 않아요. 그래서 막아요.

`return@task`는 돼요. 람다 자신만 끝내니까요. 맨 `return`은 부르는 쪽에서 오류가 나요.

```kotlin title="InlineRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/inlining/InlineRules.kt#crossinline-return"
inline fun safeLater(crossinline block: () -> Unit): () -> Unit = { block() }

fun tryToLeave() {
    safeLater { return } // ❌ 컴파일 오류(RETURN_NOT_ALLOWED)
}
```

## 6. 내부에서는

오류 메시지가 까닭을 그대로 말해 줘요.

| 메시지 | 뜻 | 붙일 것 |
|---|---|---|
| `Illegal usage of inline parameter 'block: () -> Unit'. Add 'noinline' modifier…` | 펼쳐진 것을 값으로 쓰려고 했어요 | `noinline` |
| `Cannot inline 'block: () -> Unit' here: it might contain non-local returns. Add 'crossinline' modifier…` | 다른 실행 문맥에서 부르는데 `return`이 들어 있을지도 몰라요 | `crossinline` |

둘째 메시지의 "들어 있을지도"가 중요해요. 지금 넘긴 람다에 `return`이 없어도 막아요. 앞으로 부를 **누군가**가 쓸 수 있으니 선언에서 약속해 두라는 거예요.

## 7. 다른 개념과의 관계

- **[[12-06_클로저|클로저]]**: `noinline` 람다는 보통 람다예요. 붙잡은 변수가 함께 살아남아요.
- **[[13-09_object와_companion_object|객체 식]]**: `crossinline`이 가장 자주 필요한 자리예요. `inline` 함수가 `object : Task { }`를 만들 때요.

## 8. 실전 판단 기준과 대안

1. 람다를 저장하거나 돌려주나요? → `noinline`
2. 다른 람다, 지역 함수, 객체 안에서 부르나요? → `crossinline`
3. 람다 매개변수가 전부 `noinline`이 됐나요? → **`inline`을 떼요.** 얻는 것이 없어요
4. 하나뿐인 람다가 `crossinline`인가요? → 어차피 안쪽 객체가 생기니, 정말 `inline`이 필요한지 다시 봐요

`null`일 수 있는 함수 타입의 매개변수는 펼칠 수 없어서 `noinline`이 필요해요. 선택 콜백이 그래요.

```kotlin title="NoinlineCrossinline.kt" snippet="_examples/core/src/commonMain/kotlin/core/inlining/NoinlineCrossinline.kt#noinline-default"
inline fun <T> tryOrNull(block: () -> T, noinline onFailure: ((Throwable) -> Unit)? = null): T? =
    try {
        block()
    } catch (failure: IllegalArgumentException) {
        onFailure?.invoke(failure)
        null
    }
```

## 9. 흔한 오해와 실패 사례

**오해 1 — "`noinline`은 느린 것, `crossinline`은 빠른 것이다."** 빠르기가 아니라 **무엇을 하려는지**로 갈려요. 저장하려면 `crossinline`으로는 안 돼요.

**오해 2 — "`crossinline`을 붙이면 람다에서 아예 못 나간다."** `return@함수이름`은 돼요.

> [!warning] ⚠️ 함정
> **이미 공개한 함수에 `crossinline`을 나중에 붙이면 남의 코드가 깨져요.** 부르는 쪽에서 `return`을 쓰고 있었다면 컴파일되지 않아요. 몸을 고치다가 IDE가 권하는 대로 붙이기 전에, 부르는 쪽을 찾아봐요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: `crossinline` 람다의 몸은 안쪽 객체의 클래스마다 복사돼요. 크면 코드가 많이 늘어요.
- **안전성**: `noinline`으로 저장한 람다는 화면이나 큰 객체를 붙잡을 수 있어요. 언제 버릴지 정해요.
- **유지보수**: 두 낱말이 한 함수에 섞여 있으면 함수가 하는 일이 많다는 신호일 때가 있어요. 만드는 일과 부르는 일을 나눠 봐요.

## 11. 확인 문제

1. `inline fun retry(times: Int, block: () -> Unit) { repeat(times) { block() } }`에는 낱말이 필요할까요?
2. `inline fun onExit(block: () -> Unit) { hooks += block }`은 어떻게 고칠까요?
3. `inline fun lazyOf(noinline make: () -> Int) = lazy(make)`에서 `inline`은 필요할까요?

> [!example]- 🧩 정답과 해설
> 1. 필요 없어요. `repeat`이 `inline`이라 `block()`이 다른 실행 문맥으로 나가지 않아요. 부르는 쪽의 `return`도 돼요.
> 2. 저장하니 `noinline`이에요. 그런데 람다가 하나뿐이고 그것이 `noinline`이면 `inline`을 떼는 것이 맞아요.
> 3. 필요 없어요. 펼칠 람다가 없어요. 보통 함수로 둬요.

## 12. 핵심 정리

`inline` 함수의 람다는 펼쳐져 사라지니 값으로 다룰 수 없어요. 저장하거나 돌려주려면 `noinline`으로 객체를 남겨요. 안쪽 람다나 객체에서 부르려면 `crossinline`으로 비지역 반환을 막고 펼쳐요. 어느 쪽인지는 오류 메시지가 알려 주지만, 붙이기 전에 `inline` 자체가 필요한지 먼저 물어요. 나중에 `crossinline`을 붙이는 것은 부르는 쪽을 깨는 변경이에요.

## 이 개념이 쓰이는 코틀린 노트

- [[17-06_inline_사용_판단_기준]] — `inline`을 떼야 하는 신호
- [[25-02_코루틴_빌더]] — 람다가 나중에 실행되는 대표 사례
