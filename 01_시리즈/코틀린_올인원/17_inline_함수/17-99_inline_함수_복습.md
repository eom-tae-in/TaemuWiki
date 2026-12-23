---
id: "17-99"
title: inline 함수 복습
part: "[[17-00_inline_함수_지도]]"
type: review
level: 2
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[17-02_inline_함수]]"
  - "[[17-03_비지역_반환]]"
related:
  - "[[16-99_확장과_수신_객체_복습]]"
  - "[[18-01_컬렉션_계층과_읽기_전용]]"
aliases: [inline 정리, inline 퀴즈]
examples:
  - _examples/core/src/commonMain/kotlin/core/inlining/InlineReview.kt
sources:
  - kotlin-docs:inline-functions
checked_kotlin: "2.4.21"
checked_on: 2026-12-23
status: review
tags: [kotlin/inline]
---

# 17-99. inline 함수 복습

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 17 파트의 여섯 편으로, 블록을 넘기는 값과 그것을 없애는 방법을 봤어요.
> **이 노트**는 새로운 내용 없이, "**부른 자리에 복사된다**"는 한 문장에서 규칙들을 다시 꺼내 봐요.
> **다음**은 `inline` 함수들이 가장 많이 사는 곳, [[18-01_컬렉션_계층과_읽기_전용|컬렉션]]이에요.
>
> 이 노트의 목표
> 1. 여섯 편의 핵심을 한 문장씩 말할 수 있어요.
> 2. "복사된다"에서 네 가지 결과를 이끌어 낼 수 있어요.
> 3. 중간에 나가도 안전한 블록 함수를 읽을 수 있어요.
>
> 읽는 시간 약 15분 · 회독 레벨 2

## 1. 한 문장씩 떠올리기

오른쪽을 가리고 먼저 말해 봐요.

| 노트 | 한 문장 |
|---|---|
| [[17-01_람다의_런타임_비용\|17-01 비용]] | 객체, 상자, 간접 호출, 박싱. 많이 돌 때만 문제예요 |
| [[17-02_inline_함수\|17-02 `inline`]] | 함수의 몸과 람다의 몸을 부른 자리에 넣어요 |
| [[17-03_비지역_반환\|17-03 `return`]] | 펼쳐진 람다의 `return`은 바깥 함수를 끝내요 |
| [[17-04_noinline과_crossinline\|17-04 두 낱말]] | 저장하면 `noinline`, 안쪽에서 부르면 `crossinline` |
| [[17-05_inline_프로퍼티와_@PublishedApi\|17-05 공개 API]] | 남의 집에 복사되니 숨긴 것을 못 써요 |
| [[17-06_inline_사용_판단_기준\|17-06 기준]] | 껍데기만 펼치고 알맹이는 불러요 |

## 2. 서로 이어지는 규칙

**"부른 자리에 복사된다"에서 나오는 것들이에요.**

| 복사되니까 | 그래서 |
|---|---|
| 람다 객체가 필요 없어요 | 할당과 간접 호출이 없어져요 |
| 람다의 글자가 바깥 함수 안에 있어요 | `return`, `break`, `continue`가 바깥에 닿아요 |
| 복사할 때 타입을 적어 넣을 수 있어요 | `reified`가 돼요 |
| 람다가 물건으로 남지 않아요 | 저장하려면 `noinline` |
| 다른 모듈에도 복사돼요 | `private`을 못 쓰고, 옛 몸이 남아요 |
| 어느 몸인지 컴파일할 때 알아야 해요 | 재귀와 오버라이드에는 못 붙여요 |

**람다에서 나가는 말이에요.**

| 람다를 받는 함수 | `return` | `return@이름` |
|---|---|---|
| `inline`, 보통 매개변수 | 돼요. 바깥 함수가 끝나요 | 돼요 |
| `inline`, `crossinline` | 안 돼요 | 돼요 |
| `inline`, `noinline` | 안 돼요 | 돼요 |
| `inline`이 아님 | 안 돼요 | 돼요 |

## 3. 퀴즈

결과를 먼저 종이에 적어요.

**퀴즈 1 — 나가기.** `[1, 2, 3, 4]`와 `[1, 2]`를 넣은 결과를 적어요.

```kotlin title="InlineReview.kt" snippet="_examples/core/src/commonMain/kotlin/core/inlining/InlineReview.kt#quiz-return"
inline fun <T> each(items: List<T>, action: (T) -> Unit) {
    for (item in items) action(item)
}

fun quizReturn(numbers: List<Int>): String {
    each(numbers) { number ->
        if (number == 1) return@each
        if (number == 3) return "셋에서 나감"
    }
    return "끝까지 감"
}
```

**퀴즈 2 — 순서.** `task`는 [[17-04_noinline과_crossinline|17-04]]의 함수, `logged`는 [[17-02_inline_함수|17-02]]의 함수예요. 기록 다섯 줄을 순서대로 적어요.

```kotlin title="InlineReview.kt" snippet="_examples/core/src/commonMain/kotlin/core/inlining/InlineReview.kt#quiz-order"
fun quizOrder(): List<String> {
    val log = mutableListOf<String>()
    val later = task(log) { log += "몸" }
    logged(log, "바깥") { later.run() }
    return log
}
```

**퀴즈 3 — 낱말 고르기.** `inline` 함수의 람다 `f`에 무엇이 필요할까요? ① `list.forEach { f(it) }` ② `handlers.add(f)` ③ `Runnable { f() }` ④ `f(); f()`

**퀴즈 4 — 고치기.** 공개 라이브러리의 `inline fun tax(price: Int): Int = price / 10`을 어떻게 하는 것이 좋을까요?

> [!example]- 🧩 정답과 해설
> 1. `셋에서 나감`과 `끝까지 감`이에요. `return@each`는 1을 건너뛸 뿐이고, 맨 `return`은 `quizReturn`을 끝내요. ([[17-03_비지역_반환|17-03]])
> 2. `[바깥 시작, 시작, 몸, 끝, 바깥 끝]`이에요. `task(log) { }`는 만들기만 해요. 몸은 `later.run()`에서 돌아요. ([[17-04_noinline과_crossinline|17-04]])
> 3. ① 필요 없어요. `forEach`가 `inline`이에요. ② `noinline` ③ `crossinline` ④ 필요 없어요.
> 4. `inline`을 떼요. 람다가 없어 이득이 없고, 세율이 바뀌면 다시 컴파일하지 않은 앱에 옛 식이 남아요. ([[17-05_inline_프로퍼티와_@PublishedApi|17-05]])

## 4. 한 프로그램으로 모아 보기

여러 건을 결제하다가 하나라도 안 되면 처음으로 되돌리는 장부예요. 블록이 끝나는 세 가지 길을 모두 다뤄요.

```kotlin title="InlineReview.kt" snippet="_examples/core/src/commonMain/kotlin/core/inlining/InlineReview.kt#ledger"
class Ledger(balance: Int) {
    var balance = balance
        private set

    fun withdraw(amount: Int) {
        check(amount <= balance) { "잔액이 모자라요" }
        balance -= amount
    }

    fun restore(saved: Int) {
        balance = saved
    }

    inline fun <T> transaction(block: Ledger.() -> T): T? {
        val saved = balance
        var done = false
        try {
            val result = block()
            done = true
            return result
        } catch (_: IllegalStateException) {
            return null
        } finally {
            if (!done) restore(saved)
        }
    }
}

fun payAll(ledger: Ledger, prices: List<Int>): String {
    val paid = ledger.transaction {
        for (price in prices) {
            if (price == 0) return "0원짜리가 있어 그만둠"
            withdraw(price)
        }
        prices.size
    }
    return if (paid == null) "모두 취소" else "$paid 건 결제"
}
```

잔액 100에서 시작해요.

| 부른 것 | 돌려준 것 | 잔액 | 블록이 끝난 길 |
|---|---|---|---|
| `[10, 20]` | 2 건 결제 | 70 | 끝까지 갔어요 |
| `[30, 50]` | 모두 취소 | 70 | 50에서 예외 |
| `[30, 0]` | 0원짜리가 있어 그만둠 | 70 | 0에서 `return` |

찾아봐요.

- `transaction`이 `inline`이라 블록 안의 `return`이 `payAll`을 끝내요.
- 그 `return`은 `done = true`를 **건너뛰어요.** 하지만 `finally`는 지나가니, `done`이 거짓이라는 것을 보고 되돌려요. `catch`만 있었다면 셋째 줄에서 30이 빠진 채로 남았을 거예요.
- 블록의 타입이 `Ledger.() -> T`라 `withdraw`를 그냥 불러요([[16-05_수신_객체_지정_람다|16-05]]).
- `restore`가 공개인 것이 걸려요. 공개 `inline` 함수가 쓰려면 열려 있어야 하거든요. `@PublishedApi internal`로 바꾸면 소스에서는 숨길 수 있어요.

## 5. 실습

[[실습_17_inline_함수]]에 문제 여섯 개가 있어요.

```bash
_examples/gradlew -p _실습 :17-inline:test
```

## 6. 스스로 확인하기

- [ ] `inline` 함수를 부르는 코드를 손으로 펼칠 수 있어요.
- [ ] 람다를 변수로 넘기면 왜 펼쳐지지 않는지 말할 수 있어요.
- [ ] `forEach`에서 `return`과 `return@forEach`의 차이를 예로 들 수 있어요.
- [ ] 비지역 반환이 있어도 뒷정리가 되는 함수를 쓸 수 있어요.
- [ ] `noinline`과 `crossinline`을 오류 메시지로 구별할 수 있어요.
- [ ] 라이브러리의 `inline` 함수를 고쳤는데 앱이 그대로인 까닭을 설명할 수 있어요.
