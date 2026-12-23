---
id: "17-06"
title: inline 사용 판단 기준
part: "[[17-00_inline_함수_지도]]"
type: practice
level: 3
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[17-02_inline_함수]]"
  - "[[17-04_noinline과_crossinline]]"
  - "[[17-05_inline_프로퍼티와_@PublishedApi]]"
related:
  - "[[15-06_reified_타입_매개변수]]"
  - "[[40-08_JVM_성능_분석과_벤치마크]]"
aliases: [inline 판단 기준, NOTHING_TO_INLINE, inline 남용]
examples:
  - _examples/core/src/commonMain/kotlin/core/inlining/InlineChoice.kt
sources:
  - kotlin-docs:inline-functions
checked_kotlin: "2.4.21"
checked_on: 2026-12-23
status: review
tags: [kotlin/inline]
---

# 17-06. inline 사용 판단 기준 — 붙일 까닭이 있을 때만

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[17-05_inline_프로퍼티와_@PublishedApi|공개 `inline`의 위험]]까지, `inline`이 하는 일을 모두 봤어요.
> **이 노트**는 새 문법 없이, 함수 하나를 앞에 두고 **붙일지 말지** 정하는 기준이에요.
> **다음**은 이 파트를 모아 보는 [[17-99_inline_함수_복습|inline 함수 복습]]이에요.
>
> 이 노트의 목표
> 1. 네 가지 물음으로 `inline`을 붙일지 정할 수 있어요.
> 2. "이득이 적다"는 경고가 무엇을 말하는지 알아요.
> 3. 큰 함수를 얇은 껍데기와 알맹이로 나눌 수 있어요.
>
> 읽는 시간 약 12분 · 회독 레벨 3

## 1. 판단이 필요한 상황

캐시에서 찾고, 없으면 만들어 넣는 함수예요. 찾기, 검사하기, 세기, 넣기를 다 하니 스무 줄쯤 돼요. 블록을 받으니 `inline`을 붙이고 싶은데, 스무 곳에서 불러요. 붙이면 스무 줄이 스무 번 복사되고, 안 붙이면 람다 객체가 생겨요.

## 2. 비교표

| 물음 | 예 | 아니요 |
|---|---|---|
| `reified`가 필요한가? | 붙여야 해요 | 다음 물음으로 |
| 블록에서 `return`, `break`로 나가게 해 주고 싶은가? | 붙여야 해요 | 다음 물음으로 |
| 람다를 받고, 안쪽 반복에서 자주 불리는가? | 붙일 만해요 | 다음 물음으로 |
| 그냥 빨라질 것 같아서인가? | 붙이지 않아요 | 붙이지 않아요 |

앞의 둘은 **기능** 때문이고, 셋째만 **성능** 때문이에요.

## 3. 판단 기준

### 하나. 껍데기만 펼치고 알맹이는 부르게 해요

```kotlin title="InlineChoice.kt" snippet="_examples/core/src/commonMain/kotlin/core/inlining/InlineChoice.kt#thin-shell"
class Cache {
    private val values = mutableMapOf<String, String>()

    var saves = 0
        private set

    fun find(key: String): String? = values[key]

    fun save(key: String, value: String): String {
        require(key.isNotBlank()) { "열쇠가 비었어요" }
        saves++
        values[key] = value
        return value
    }

    inline fun getOrSave(key: String, make: () -> String): String = find(key) ?: save(key, make())
}
```

- 펼쳐지는 것은 `getOrSave`의 한 줄이에요. 찾고, 없으면 블록을 부르고, 저장을 맡겨요.
- 검사하고 세고 넣는 일은 `save`에 한 벌만 있어요.
- `find`와 `save`가 공개라서 `private` 상태를 열 필요도 없어요.

고칠 일이 생겨도 `save`만 고치면 돼요. 앱을 다시 컴파일하지 않아도 새 `save`가 불려요.

### 둘. 필요할 때만 만드는 값은 블록으로 받아요

```kotlin title="InlineChoice.kt" snippet="_examples/core/src/commonMain/kotlin/core/inlining/InlineChoice.kt#lazy-message"
inline fun debug(enabled: Boolean, log: MutableList<String>, message: () -> String) {
    if (enabled) log += message()
}
```

기록이 꺼져 있으면 글자를 만들지도 않아요. `inline`이라 람다 객체도 없고요. 꺼진 기록은 `if` 하나의 값만 내요. `require(조건) { 메시지 }`가 이런 모양이에요.

### 셋. 경고를 읽어요

```kotlin title="InlineChoice.kt" snippet="_examples/core/src/commonMain/kotlin/core/inlining/InlineChoice.kt#nothing-to-inline"
@Suppress("NOTHING_TO_INLINE")
inline fun Int.plusTax(): Int = this + this / 10
```

`@Suppress`를 지우면 이런 경고가 나와요.

```text fragment
Expected performance impact from inlining is insignificant.
Inlining works best for functions with parameters of function types.
```

"펼칠 람다가 없으니 이득이 거의 없다"는 뜻이에요. 대개는 경고를 끄지 말고 **`inline`을 떼요.** 재 봐서 이득을 확인했을 때만 끄고, 숫자를 남겨요.

## 4. 안티패턴

**유틸리티마다 `inline` 붙이기.** 습관처럼 붙이면 앱의 크기가 늘고, 고친 것이 다시 컴파일한 곳에만 닿아요.

**`noinline`만 남은 `inline` 함수.** 람다가 전부 `noinline`이면 펼칠 것이 없어요. `inline`을 떼요.

**긴 `inline` 함수.** 열 줄을 넘으면 껍데기와 알맹이로 나눌 수 있는지 봐요.

> [!warning] ⚠️ 함정
> **공개한 뒤에 붙이고 떼는 것은 공짜가 아니에요.** 붙이면 몸이 부르는 쪽에 복사되기 시작하고, 떼면 `return`을 쓰던 부르는 쪽이 컴파일되지 않아요. 라이브러리의 첫 공개 전에 정해요.

## 5. 관련 노트

- [[17-01_람다의_런타임_비용]] — 없애려는 비용이 무엇인지
- [[15-06_reified_타입_매개변수]] — 꼭 붙여야 하는 까닭 하나
- [[40-08_JVM_성능_분석과_벤치마크]] — 재는 방법
- [[54-02_바이너리_호환성을_깨는_변경]] — 공개한 뒤의 변경

## 6. 확인 문제

1. `inline fun formatWon(amount: Int): String = "%,d원"…` 같은 함수에 `inline`이 필요할까요?
2. 데이터베이스 트랜잭션을 여는 `transaction { }` 함수는 어떨까요?
3. `inline fun <reified T> parse(text: String): T { … 마흔 줄 … }`은 어떻게 고칠까요?

> [!example]- 🧩 정답과 해설
> 1. 필요 없어요. 람다도 `reified`도 없어요.
> 2. 성능 때문이라면 필요 없어요. 데이터베이스가 훨씬 느려요. 블록 안에서 `return`을 쓰게 해 주고 싶으면 붙이되, 나가는 길에 되돌릴지 저장할지를 `finally`까지 생각해 정해요.
> 3. `inline fun <reified T : Any> parse(text: String): T = parse(text, T::class)`처럼 한 줄 껍데기만 남기고, 마흔 줄은 `KClass`를 받는 보통 함수로 옮겨요.

## 7. 핵심 정리

`reified`가 필요하거나 블록에서 바로 나가게 하고 싶으면 `inline`을 붙여요. 람다를 받고 안쪽 반복에서 자주 불리는 작은 함수에도 어울려요. 그 밖에는 붙이지 않고, "이득이 적다"는 경고가 나오면 끄기보다 `inline`을 떼요. 몸이 길면 펼칠 껍데기 한 줄과 부를 알맹이로 나눠요. 공개한 뒤에는 붙이는 것도 떼는 것도 부르는 쪽에 영향을 줘요.
