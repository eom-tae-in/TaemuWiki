---
id: "14-02"
title: const와 최상위 프로퍼티
part: "[[14-00_프로퍼티·규약·위임_지도]]"
type: concept
level: 2
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[14-01_프로퍼티와_접근자]]"
  - "[[13-09_object와_companion_object]]"
related:
  - "[[13-03_가시성_변경자와_모듈]]"
  - "[[22-01_어노테이션_기초]]"
  - "[[54-02_바이너리_호환성을_깨는_변경]]"
aliases: [const, 상수, 컴파일 타임 상수, compile-time constant, 최상위 프로퍼티, top-level property]
examples:
  - _examples/core/src/commonMain/kotlin/core/delegation/ConstAndTopLevel.kt
  - _examples/core/src/compileErrors/kotlin/core/delegation/ConstRules.kt
sources:
  - kotlin-docs:properties
  - kotlin-docs:whatsnew24
checked_kotlin: "2.5.0"
checked_on: 2026-12-23
status: review
tags: [kotlin/properties]
---

# 14-02. const와 최상위 프로퍼티 — 이름 붙인 숫자

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[14-01_프로퍼티와_접근자|프로퍼티와 접근자]]에서 값을 읽는 일이 사실은 게터를 부르는 일임을 봤어요.
> **이 노트**는 게터조차 부르지 않고 값이 그 자리에 **박히는** `const val`과, 클래스 밖에 두는 프로퍼티를 다뤄요.
> **다음**은 안과 밖에 다른 타입을 보여 주는 [[14-03_명시적_backing_field|명시적 backing field]]예요.
>
> 이 노트의 목표
> 1. `const val`에 쓸 수 있는 값과 자리를 말할 수 있어요.
> 2. `val`과 `const val`의 차이를 설명할 수 있어요.
> 3. 상수를 파일, 동반 객체, enum 중 어디에 둘지 고를 수 있어요.
>
> 읽는 시간 약 15분 · 회독 레벨 2

## 1. 왜 필요할까

코드 여기저기에 `3`이 있어요. 로그인 시도 횟수인지, 화면의 열 개수인지 알 수 없어요. 횟수를 5로 바꾸려면 어느 3을 고칠지 하나씩 읽어야 해요. 이름을 붙여 한 곳에 두면 해결돼요. 그런데 `@Deprecated("…")`처럼 **컴파일하는 동안** 값이 필요한 자리에는 보통 `val`이 들어가지 않아요. 실행하기 전에 이미 정해진 값이 필요해요.

## 2. 직관

- 보통 `val`은 **게시판에 붙인 전화번호**예요. 필요할 때마다 게시판에 가서 봐요.
- `const val`은 명함에 **인쇄된** 전화번호예요. 찍을 때 정해졌고, 게시판에 갈 필요가 없어요. 대신 번호가 바뀌면 이미 나눠 준 명함은 옛 번호예요.

## 3. 정확한 정의

**최상위 프로퍼티**는 클래스 밖, 파일에 바로 적은 프로퍼티예요. 프로그램에 하나뿐이에요.

**`const val`** 은 컴파일 타임 상수예요. 조건이 있어요.

| 조건 | 내용 |
|---|---|
| 자리 | 최상위, `object`, `companion object` |
| 타입 | `String`, 숫자·`Char`·`Boolean` 같은 기본 타입, 부호 없는 정수 |
| 값 | 컴파일할 때 계산할 수 있는 식 |
| 접근자 | 커스텀 게터를 못 적어요 |

> [!quote] 📜 명세 — [공식 문서 · 프로퍼티](https://kotlinlang.org/docs/properties.html#compile-time-constants)
> 컴파일러는 상수의 초기화 식을 컴파일할 때 계산해 두고, 프로퍼티를 쓰는 자리마다 게터를 부르는 대신 그 값을 넣어요. 상수는 어노테이션의 인자로도 쓸 수 있어요.

> [!tip] 🧩 비유가 깨지는 지점
> 게시판의 번호는 누군가 바꿔 적을 수 있어요. 최상위 `val`은 `const`가 아니어도 **다른 값으로 바꿔 넣을 수 없어요.** 차이는 바뀌느냐가 아니라 **언제 정해지느냐**예요.

## 4. 가장 작은 예제

```kotlin title="ConstAndTopLevel.kt" snippet="_examples/core/src/commonMain/kotlin/core/delegation/ConstAndTopLevel.kt#const"
const val MAX_LOGIN_TRIES = 3
const val LOGIN_GUIDE = "비밀번호는 ${MAX_LOGIN_TRIES}번까지 틀릴 수 있어요"

fun remaining(used: Int): Int = MAX_LOGIN_TRIES - used
```

상수로 다른 상수를 만들 수도 있어요. `LOGIN_GUIDE`는 `비밀번호는 3번까지 틀릴 수 있어요`예요. 이름은 관례로 대문자와 밑줄을 써요.

## 5. 실행 과정 따라가기

**① 컴파일하는 동안 필요한 자리예요.**

```kotlin title="ConstAndTopLevel.kt" snippet="_examples/core/src/commonMain/kotlin/core/delegation/ConstAndTopLevel.kt#annotation"
@Deprecated(OLD_PRICE_MESSAGE, ReplaceWith("priceOf(menu)"))
fun price(menu: String): Int = priceOf(menu)

const val OLD_PRICE_MESSAGE = "priceOf를 쓰세요"

fun priceOf(menu: String): Int = if (menu == "라테") 4_500 else 4_000
```

`price`를 쓰면 컴파일러가 경고에 `priceOf를 쓰세요`를 보여 줘요. 실행하기 전이니 상수여야 해요.

**② 조건을 어기면 이래요.**

```kotlin title="ConstRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/delegation/ConstRules.kt#const-rules"
const val NAMES = listOf("가") // ❌ 컴파일 오류(TYPE_CANT_BE_USED_FOR_CONST_VAL)
const val HOW_MANY = listOf("가").size // ❌ 컴파일 오류(CONST_VAL_WITH_NON_CONST_INITIALIZER)
const val NOW: Int get() = 3 // ❌ 컴파일 오류(CONST_VAL_WITH_GETTER)

class Settings {
    const val MAX = 3 // ❌ 컴파일 오류(CONST_VAL_NOT_TOP_LEVEL_OR_OBJECT)
}

val message = "고쳐 쓰세요"

@Deprecated(message) // ❌ 컴파일 오류(NON_CONST_VAL_USED_IN_CONSTANT_EXPRESSION)
fun old() {}
```

| 자리 | 메시지 |
|---|---|
| `NAMES` | `Const 'val' has type 'List<String>'. Only primitive types and 'String' are allowed.` |
| `HOW_MANY` | `Const 'val' initializer must be a constant value.` |
| `NOW` | `Const 'val' cannot have a getter.` |
| `Settings.MAX` | `Const 'val' is only allowed on top level, in named objects, in companion objects or companion blocks.` |
| `@Deprecated(message)` | `Only 'const val' can be used in constant expressions.` |

**함수를 부르면 다 안 되는 것은 아니에요.** 컴파일러가 대신 계산해 줄 수 있는 함수가 정해져 있어요. 글자를 다듬는 `trim()`, `uppercase()`, `lowercase()`가 그래요.

```kotlin title="ConstAndTopLevel.kt" snippet="_examples/core/src/commonMain/kotlin/core/delegation/ConstAndTopLevel.kt#const-functions"
const val APP_NAME = "  코틀린 가계부 ".trim()
const val LOG_TAG = "ledger".uppercase()
```

`listOf("가").size`나 `"가".repeat(3)`은 그 목록에 없어서 `HOW_MANY`처럼 오류예요. 직접 만든 함수도 안 돼요.

> [!note] 🕰️ Kotlin 2.5.0부터 — [개선된 컴파일 타임 상수](https://kotlinlang.org/docs/whatsnew25.html)
> 2.4에서는 같은 `trim()`이 `Const 'val' initializer must be a constant value.` 오류였고, `-Xintrinsic-const-evaluation` 옵션을 켜야 쓸 수 있는 [실험 기능](https://kotlinlang.org/docs/whatsnew24.html#improved-compile-time-constants)이었어요.

**③ 최상위 프로퍼티예요.**

```kotlin title="ConstAndTopLevel.kt" snippet="_examples/core/src/commonMain/kotlin/core/delegation/ConstAndTopLevel.kt#top-level"
val supportedLanguages: List<String> = listOf("ko", "en")   // 파일에 하나뿐인 프로퍼티
private var greetingCount = 0                                // 이 파일에서만 보인다

fun greet(language: String): String {
    greetingCount += 1
    val text = if (language in supportedLanguages && language == "ko") "안녕하세요" else "Hello"
    return "$text ($greetingCount)"
}
```

`greetingCount`는 `private`이라 이 파일 안에서만 바뀌어요. 그래도 프로그램 전체에 하나뿐인 상태라는 점은 같아요.

## 6. 내부에서는

**값이 박힌다는 것을 확인해 봐요.**

```kotlin title="ConstAndTopLevel.kt" snippet="_examples/core/src/commonMain/kotlin/core/delegation/ConstAndTopLevel.kt#const-in-object"
val configLog = mutableListOf<String>()

object Config {
    init { configLog += "Config 준비" }
    const val VERSION = 7
    val name: String = "앱"
}

fun constDoesNotTouchTheObject(): List<String> {
    configLog += "버전 ${Config.VERSION}"
    configLog += "이름 ${Config.name}"
    return configLog.toList()
}
```

기록은 `[버전 7, Config 준비, 이름 앱]`이에요. `Config.VERSION`을 읽었는데도 `Config`가 만들어지지 않았어요. 그 자리에 이미 7이 들어 있어서 `Config`에 갈 일이 없었던 거예요. `name`을 읽을 때에야 만들어졌어요.

> [!note] 🖥️ JVM에서는 — [공식 문서 · 자바에서 코틀린 호출하기](https://kotlinlang.org/docs/java-to-kotlin-interop.html#static-fields)
> 최상위 프로퍼티는 파일 이름으로 만든 클래스(`ConstAndTopLevelKt`)의 정적 필드와 게터가 돼요. `const val`은 게터 없이 공개된 정적 필드가 되어 자바에서도 바로 읽어요.

최상위 `val`은 그 파일의 것을 **처음 쓸 때** 채워져요(JVM에서는 파일 클래스가 준비될 때). 파일 안에서는 적힌 순서대로예요.

## 7. 다른 개념과의 관계

- **[[13-09_object와_companion_object|`companion object`]]**: 클래스에 딸린 상수를 두는 자리예요.
- **[[13-07_enum_class|enum]]**: 상수가 서로 "고를 수 있는 보기"라면 enum이 맞아요.
- **[[22-01_어노테이션_기초|어노테이션]]**: 상수만 받는 대표적인 자리예요.

## 8. 실전 판단 기준과 대안

| 상황 | 선택 |
|---|---|
| 고정된 숫자나 글자 | `const val` |
| 목록, 날짜, 객체 | 최상위 `val` 또는 `object`의 `val` |
| 이 파일에서만 씀 | `private const val` |
| 한 클래스의 이야기(`User.MAX_NAME`) | `companion object` 안의 `const val` |
| 관련된 보기 여럿 | `enum class` |
| 환경마다 다른 값(서버 주소) | 상수가 아니에요. 설정으로 받아요 |

## 9. 흔한 오해와 실패 사례

**오해 1 — "`val`이면 상수다."** `val startedAt = readClock()`은 바뀌지 않지만 실행할 때마다 달라요. 어노테이션에도 못 써요.

**오해 2 — "`const`를 붙이면 많이 빨라진다."** 게터 한 번을 아끼는 정도예요. JVM은 이미 그런 호출을 잘 없애요. `const`는 **뜻**과 **쓸 수 있는 자리** 때문에 붙여요.

> [!warning] ⚠️ 함정
> **라이브러리의 상수를 바꿔도, 쓰는 쪽을 다시 컴파일하지 않으면 옛 값이에요.** `lib`의 `const val LIMIT = 10`을 20으로 고쳐 새로 배포해도, 예전에 컴파일한 앱 안에는 10이 박혀 있어요. 버전마다 바뀔 수 있는 값은 `const` 없이 `val`로 공개해요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 최상위 `val`에 무거운 계산을 두면 처음 쓰는 순간이 느려져요. `lazy`로 미루거나 함수로 만들어요.
- **안전성**: 최상위 `var`는 누구나 바꾸는 전역 상태예요. 시험이 서로 물들고 여러 스레드에서 위험해요. 비밀 키를 상수로 적으면 컴파일된 파일에 그대로 남아요.
- **유지보수**: `Constants.kt` 하나에 상수 이백 개를 모으지 않아요. 쓰는 코드 옆에 둬요.

## 11. 확인 문제

1. `const val TAX = 0.1`과 `val TAX = 0.1`은 `price * TAX`에서 다른 결과를 낼까요?
2. `companion object { val MAX = 3 }`의 `MAX`를 어노테이션 인자로 쓰려면 무엇을 바꿀까요?
3. `const val WELCOME = "안녕 $userName"`이 안 되는 까닭은 무엇일까요?

> [!example]- 🧩 정답과 해설
> 1. 결과는 같아요. 하나는 값이 박혀 있고, 하나는 게터로 읽는 차이뿐이에요.
> 2. `const val MAX = 3`으로 바꿔요.
> 3. `userName`이 실행할 때 정해지는 값이라 컴파일러가 미리 계산할 수 없어요. 상수끼리만 이어 붙일 수 있어요.

## 12. 핵심 정리

`const val`은 컴파일할 때 정해져서 쓰는 자리마다 값이 그대로 들어가요. 최상위나 `object`에만 둘 수 있고, 글자와 기본 타입만 돼요. 어노테이션 인자처럼 실행 전에 값이 필요한 자리에는 `const`가 있어야 해요. 목록이나 객체는 최상위 `val`로 두고, 최상위 `var`는 전역 상태라서 되도록 피해요. 라이브러리에서 공개한 상수는 바꿔도 다시 컴파일하기 전에는 옛 값이 남아요.

## 이 개념이 쓰이는 코틀린 노트

- [[22-01_어노테이션_기초]] — 상수만 받는 인자
- [[54-02_바이너리_호환성을_깨는_변경]] — 박힌 상수가 남는 문제
- [[40-05_자바에서_코틀린_호출하기]] — 파일 클래스와 정적 필드
