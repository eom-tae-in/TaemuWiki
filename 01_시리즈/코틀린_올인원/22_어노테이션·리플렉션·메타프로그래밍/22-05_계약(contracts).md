---
id: "22-05"
title: 계약 (contracts)
part: "[[22-00_어노테이션·리플렉션·메타프로그래밍_지도]]"
type: concept
level: 2
scope: language
platforms: [common]
stability: experimental
prereq:
  - "[[11-04_스마트_캐스트]]"
  - "[[12-08_고차_함수]]"
  - "[[19-03_Nothing과_사전_조건_검사]]"
related:
  - "[[22-02_표준_어노테이션]]"
  - "[[17-02_inline_함수]]"
  - "[[23-05_미사용_반환값_검사기]]"
aliases: [코틀린 계약, contract, contracts, callsInPlace, returns implies, InvocationKind, ExperimentalContracts, holdsIn, returnsNotNull]
examples:
  - _examples/core/src/commonMain/kotlin/core/meta/Contracts.kt
  - _examples/core/src/compileErrors/kotlin/core/meta/ContractRules.kt
sources:
  - keep:contracts
  - kotlin-api:kotlin.contracts
  - repo:kotlin-contract-builder
  - kotlin-docs:whatsnew2220
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/meta]
---

# 22-05. 계약 (contracts) — 함수가 알아낸 것을 부른 쪽에 알려요

> **한 줄 요약**: 계약은 "이 함수가 참을 돌려주면 이 값은 `null`이 아니다"처럼 **함수 밖에서도 믿어도 되는 약속**을 적는 문법이에요. 컴파일러는 그 약속을 믿고 타입을 좁혀 줘요.

![[22-05_promise.svg]]

- `require`, `isNullOrEmpty`, `let`이 똑똑해 보이는 까닭이 계약이에요.
- 계약은 **적은 사람이 책임져요.** 틀려도 컴파일러가 못 잡는 것이 있어요.
- 쓰는 것은 자유롭고, **직접 만들 때만** 동의(`@OptIn`)가 필요해요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[11-04_스마트_캐스트|스마트 캐스트]]와 [[19-03_Nothing과_사전_조건_검사|`require`]]를 쓰면서 "계약이 있어서 된다"고만 하고 지나갔어요.
> **이 노트**는 그 계약을 읽고 직접 적어요.
> **다음**은 코드를 다루는 코드 전체를 보는 [[22-06_메타프로그래밍_지도|메타프로그래밍 지도]]예요.
>
> 이 노트의 목표
> 1. 표준 함수의 계약을 읽고 무엇이 보장되는지 말할 수 있어요.
> 2. 검사 함수와 블록을 받는 함수에 계약을 적을 수 있어요.
> 3. 계약을 적으면 안 되는 때를 알 수 있어요.
>
> 읽는 시간 약 20분 · 회독 레벨 2

## 1. 왜 필요할까

`if (name != null && name.isNotBlank())`을 여러 곳에서 쓰다가 함수로 뽑았어요.

**코드: 뽑았더니 컴파일이 안 돼요.**

```kotlin title="ContractRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/meta/ContractRules.kt#no-contract"
fun String?.hasText(): Boolean = this != null && isNotBlank()

fun tag(name: String?): Int = if (name.hasText()) name.length else 0 // ❌ 컴파일 오류(UNSAFE_CALL)

fun run(block: () -> Unit) = block()

fun sum(): Int {
    val sum: Int
    run { sum = 6_000 } // ❌ 컴파일 오류(CAPTURED_VAL_INITIALIZATION)
    return sum // ❌ 컴파일 오류(UNINITIALIZED_VARIABLE)
}
```

오류가 두 종류예요.

- `hasText()`가 참이면 `name`은 `null`이 아니에요. 우리는 알지만 **컴파일러는 몰라요.**
- `run`은 블록을 바로 한 번 불러요. 컴파일러는 안 부를 수도, 두 번 부를 수도 있다고 봐요.

함수로 뽑기 전에는 됐던 일이에요. 컴파일러는 함수를 부르는 쪽을 볼 때 **함수의 이름과 타입만 보고 본문은 보지 않아요.**

## 2. 직관

식당 문에 "재료를 확인했어요"라는 도장이 있으면 손님은 주방에 들어가지 않고 믿어요. 매번 주방을 들여다보면 식당이 돌아가지 않아요.

계약이 그 도장이에요. 함수가 안에서 확인한 것을 **문 앞에** 적어 둬요. 컴파일러는 도장만 보고 지나가요.

> [!tip] 🧩 비유가 깨지는 지점
> 식당 도장은 관청이 검사하고 찍어 줘요. 계약은 **우리가 직접** 찍어요. 거짓 도장을 찍어도 말리는 사람이 없을 때가 있어요.

## 3. 정확한 정의

**계약**(contract)은 함수 본문의 첫 줄에 `contract { }`로 적는 약속이에요.

![[22-05_kinds.svg]]

| 적는 것 | 뜻 |
|---|---|
| `returns(true) implies (조건)` | 참을 돌려줬다면 조건이 맞아요 |
| `returns() implies (조건)` | 예외 없이 끝났다면 조건이 맞아요 |
| `returnsNotNull() implies (조건)` | `null` 아닌 값을 돌려줬다면 조건이 맞아요 |
| `callsInPlace(블록, 횟수)` | 블록을 함수 안에서만, 이 횟수만큼 불러요 |

횟수는 `EXACTLY_ONCE`, `AT_LEAST_ONCE`, `AT_MOST_ONCE`, `UNKNOWN` 가운데 골라요.

> [!warning] 🧪 실험적 · Kotlin 2.5.0 — [표준 라이브러리 · kotlin.contracts](https://kotlinlang.org/api/core/kotlin-stdlib/kotlin.contracts/)
> 계약을 **직접 적으려면** `@OptIn(ExperimentalContracts::class)`가 필요해요. 표준 함수의 계약 덕을 보는 데에는 동의가 필요 없어요. 조건은 `null` 검사, `is` 검사, `Boolean` 매개변수와 그 조합만 적을 수 있어요.

## 4. 가장 작은 예제

**코드: 참이면 `null`이 아니라고 약속해요.**

```kotlin title="Contracts.kt" snippet="_examples/core/src/commonMain/kotlin/core/meta/Contracts.kt#returns-true"
fun String?.isFilled(): Boolean {
    contract { returns(true) implies (this@isFilled != null) }
    return this != null && isNotBlank()
}

fun nameTag(name: String?): String = if (name.isFilled()) "${name.length}글자 이름표" else "빈 이름표"
```

`nameTag`의 `if` 안에서 `name`은 `String`이에요. `?.`도 `!!`도 필요 없어요. `this@isFilled`는 확장 함수의 수신 객체, 곧 `name`이에요.

거짓일 때는 아무 약속도 하지 않았어요. `isFilled()`가 거짓이면 `null`일 수도, 빈칸뿐일 수도 있으니까요.

## 5. 실행 과정 따라가기

검사에 실패하면 예외를 던지는 함수예요.

**코드: 무사히 끝나면 결제된 것이에요.**

```kotlin title="Contracts.kt" snippet="_examples/core/src/commonMain/kotlin/core/meta/Contracts.kt#returns"
sealed interface Payment
class Paid(val amount: Int) : Payment
class Waiting(val reason: String) : Payment

fun requirePaid(payment: Payment) {
    contract { returns() implies (payment is Paid) }
    if (payment !is Paid) throw IllegalStateException("아직 결제 전이에요")
}

fun receipt(payment: Payment): String {
    requirePaid(payment)
    return "${payment.amount}원 영수증"
}
```

`receipt`를 컴파일러의 눈으로 따라가요.

1. `payment`는 `Payment`예요. `amount`가 있는지 몰라요.
2. `requirePaid(payment)`를 만나요. 본문은 보지 않고 계약만 읽어요.
3. "무사히 끝나면 `Paid`"라고 적혀 있어요.
4. 다음 줄에 왔다는 것은 무사히 끝났다는 뜻이에요. 여기서부터 `payment`는 `Paid`예요.
5. `payment.amount`를 허락해요.

다음은 블록의 횟수예요.

**코드: 블록을 정확히 한 번 부른다고 약속해요.**

```kotlin title="Contracts.kt" snippet="_examples/core/src/commonMain/kotlin/core/meta/Contracts.kt#calls-in-place"
fun <T> logged(name: String, log: MutableList<String>, block: () -> T): T {
    contract { callsInPlace(block, InvocationKind.EXACTLY_ONCE) }
    log += "$name 시작"
    return block().also { log += "$name 끝" }
}

fun total(log: MutableList<String>): Int {
    val sum: Int
    logged("합계", log) { sum = 1_500 + 4_500 }
    return sum
}
```

`sum`은 `val`이에요. 한 번만 넣을 수 있어요. 블록이 정확히 한 번 불린다는 약속이 있으니 컴파일러는 "여기서 값이 정해졌다"고 믿고 `return sum`을 허락해요.

## 6. 내부에서는

`contract { }` 블록은 **실행되지 않아요.** 컴파일러가 읽어 함수의 설명에 적어 두고, 다른 모듈에서도 그 설명을 봐요.

그럼 약속이 거짓이면 어떻게 될까요?

![[22-05_lie.svg]]

**코드: 늘 참을 돌려주면서 `null`이 아니라고 했어요.**

```kotlin title="Contracts.kt" snippet="_examples/core/src/commonMain/kotlin/core/meta/Contracts.kt#lie"
fun String?.pretendFilled(): Boolean {
    contract { returns(true) implies (this@pretendFilled != null) }
    return true
}

fun broken(name: String?): Int = if (name.pretendFilled()) name.length else 0
```

경고 하나 없이 컴파일돼요. JVM에서 `broken(null)`을 부르면 `NullPointerException`이 나요. 코틀린이 막아 주던 바로 그 사고예요.

> [!note]- ⚙️ 구현 세부 · Kotlin 2.5.0 — [ContractBuilder 소스](https://github.com/JetBrains/kotlin/blob/v2.5.0/libraries/stdlib/src/kotlin/contracts/ContractBuilder.kt)
> 2.5.0 컴파일러는 `callsInPlace`의 횟수가 본문과 다르면 `wrong invocation kind`라는 **경고**를 내요. 블록을 두 번 부르면서 `EXACTLY_ONCE`라고 적은 경우예요. `returns … implies`의 거짓말은 경고도 없었어요. 두 경우 모두 직접 컴파일해 확인했어요.

## 7. 다른 개념과의 관계

- **[[11-04_스마트_캐스트|스마트 캐스트]]**: 계약의 결과로 일어나는 일이에요.
- **[[17-02_inline_함수|인라인 함수]]**: `run`, `let` 같은 표준 함수는 인라인이면서 계약도 있어요. 둘은 따로예요. 인라인이 아니어도 계약을 적을 수 있어요.
- **[[23-05_미사용_반환값_검사기|미사용 반환값 검사기]]**: 2.4.0과 2.5.0에 생긴 `returnsResultOf`, `returnsParameter`를 읽어요. 돌려준 값을 버려도 되는지 판단할 때 써요.

2.2.20에는 두 가지 형태가 더해졌어요. 인자가 `null`이 아니면 결과도 `null`이 아니라는 약속이에요.

**코드: 조건을 왼쪽에 적어요.**

```kotlin title="Contracts.kt" snippet="_examples/core/src/commonMain/kotlin/core/meta/Contracts.kt#extended"
@OptIn(ExperimentalExtendedContracts::class)
fun trimmed(text: String?): String? {
    contract { (text != null) implies returnsNotNull() }
    return text?.trim()
}

fun shortName(name: String): Int = trimmed(name).length
```

나머지 하나는 "블록 안에서는 이 조건이 맞다"예요.

**코드: 블록 안에서 타입이 좁혀져요.**

```kotlin title="Contracts.kt" snippet="_examples/core/src/commonMain/kotlin/core/meta/Contracts.kt#holds-in"
@OptIn(ExperimentalExtendedContracts::class)
fun showIf(condition: Boolean, block: () -> Unit) {
    contract {
        condition holdsIn block
        callsInPlace(block, InvocationKind.AT_MOST_ONCE)
    }
    if (condition) block()
}

fun lengthIfText(value: Any?): Int {
    var length = 0
    showIf(value is String) { length = value.length }
    return length
}
```

> [!warning] 🧪 실험적 · Kotlin 2.5.0 — [Kotlin 2.2.20의 새 기능](https://kotlinlang.org/docs/whatsnew2220.html)
> 이 두 형태는 `ExperimentalExtendedContracts`까지 동의해야 해요. 2.2.20 문서에는 컴파일러 옵션도 필요하다고 나오지만, 2.5.0에서는 옵션 없이 돼요. 넣으면 "필요 없는 인자"라는 경고가 나와요.

## 8. 실전 판단 기준과 대안

사실 계약을 직접 적을 일은 드물어요. 먼저 더 쉬운 길을 봐요.

| 상황 | 알맞은 것 |
|---|---|
| `null`이면 예외를 던지고 싶어요 | `requireNotNull(name)`의 **반환값**을 써요 |
| 검사한 뒤 값이 필요해요 | `String?`을 돌려주는 함수와 `?.let` |
| 종류를 좁히고 싶어요 | sealed와 `when` |
| 같은 검사를 온 프로젝트에서 되풀이해요 | 계약을 적은 함수 |

마지막 줄까지 가기 전에 한 번 더 바꿔 봐요.

![[22-05_instead.svg]]

`fun paid(payment: Payment): Paid`처럼 **좁혀진 값을 돌려주는 함수**면 타입이 약속을 대신해요.

## 9. 흔한 오해와 실패 사례

적을 수 있는 자리와 내용이 정해져 있어요.

**코드: 셋 다 컴파일되지 않아요.**

```kotlin title="ContractRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/meta/ContractRules.kt#places"
interface Checker {
    fun ok(value: Any?): Boolean {
        contract { returns(true) implies (value is String) } // ❌ 컴파일 오류(CONTRACT_NOT_ALLOWED)
        return value is String
    }
}

fun late(value: Any?): Boolean {
    println("먼저 한 줄")
    contract { returns(true) implies (value is String) } // ❌ 컴파일 오류(CONTRACT_NOT_ALLOWED)
    return value is String
}

fun big(value: Int): Boolean {
    contract { returns(true) implies (value > 3) } // ❌ 컴파일 오류(ERROR_IN_CONTRACT_DESCRIPTION)
    return value > 3
}
```

- 덮어쓸 수 있는 함수에는 못 적어요. 하위 클래스가 약속을 지킨다는 보장이 없어요.
- 첫 줄이 아니면 안 돼요.
- `value > 3` 같은 조건은 못 적어요. 타입을 좁히는 데 쓸 수 있는 조건만 돼요.

> [!warning] ⚠️ 함정: `holdsIn`만 적으면 아무 일도 없어요
> 블록이 언제 불리는지 모르면 컴파일러는 조건도 믿지 않아요. `callsInPlace`를 함께 적어야 해요. 빠뜨려도 계약 줄에는 오류가 없고, 쓰는 쪽에서 엉뚱한 오류가 나요.

**코드: 계약이 있는데도 `length`를 못 찾아요.**

```kotlin title="ContractRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/meta/ContractRules.kt#holds-in-alone"
@OptIn(ExperimentalExtendedContracts::class)
fun showIf(condition: Boolean, block: () -> Unit) {
    contract { condition holdsIn block }
    if (condition) block()
}

fun length(value: Any?) = showIf(value is String) {
    println(value.length) // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
}
```

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 실행되지 않으니 비용이 없어요.
- **안전성**: 본문을 고칠 때 계약도 같이 봐요. `isNotBlank`를 지우다 `this != null`까지 지우면, 계약만 남아 거짓말이 돼요.
- **유지보수**: 계약은 공개한 약속이에요. 나중에 약속을 지우면 쓰던 쪽의 코드가 컴파일되지 않아요.

## 11. 확인 문제

1. `isFilled()`가 **거짓**일 때 `name`이 `null`이라고 약속해도 될까요?
2. 블록을 나중에 부르려고 목록에 넣어 두는 함수에 `callsInPlace`를 적어도 될까요?
3. `requirePaid`를 계약 없이 같은 일을 하도록 바꿔 봐요.

> [!example]- 🧩 정답과 해설
> 1. 안 돼요. 빈칸뿐인 글자도 거짓이에요. `returns(false) implies (this@isFilled == null)`은 거짓말이에요.
> 2. 안 돼요. `callsInPlace`는 함수가 끝난 뒤에는 부르지 않는다는 뜻이에요.
> 3. `fun paid(payment: Payment): Paid = payment as? Paid ?: throw IllegalStateException("아직 결제 전이에요")`처럼 좁혀진 값을 돌려줘요. 쓰는 쪽은 `paid(payment).amount`예요.

## 12. 핵심 정리

컴파일러는 함수를 부를 때 본문을 보지 않아요. 계약은 본문에서 알아낸 사실을 밖으로 알려 주는 약속이에요. `returns … implies`는 타입을 좁히고, `callsInPlace`는 블록의 횟수를 알려 `val` 초기화를 돕게 해요. 약속이 거짓이면 컴파일러도 속아요. 좁혀진 값을 돌려주는 함수로 바꿀 수 있으면 그쪽이 더 안전해요.

## 이 개념이 쓰이는 코틀린 노트

- [[11-04_스마트_캐스트]] — 계약이 일으키는 일
- [[19-03_Nothing과_사전_조건_검사]] — `require`의 계약
- [[49-02_kotlin.test와_어설션]] — `assertIs`, `assertNotNull`의 계약
