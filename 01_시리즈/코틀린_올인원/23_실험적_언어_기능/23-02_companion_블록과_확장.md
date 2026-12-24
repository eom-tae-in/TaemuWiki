---
id: "23-02"
title: companion 블록과 확장
part: "[[23-00_실험적_언어_기능_지도]]"
type: concept
level: 3
scope: language
platforms: [common]
stability: experimental
since: "2.5.0"
prereq:
  - "[[13-09_object와_companion_object]]"
  - "[[16-01_확장_함수]]"
related:
  - "[[40-05_자바에서_코틀린_호출하기]]"
  - "[[13-12_클래스와_객체의_JVM_컴파일(심화)]]"
  - "[[23-01_컬렉션_리터럴]]"
aliases: [companion 블록, companion 블록과 확장, companion block, companion extension, 코틀린 static]
examples:
  - _examples/previews/src/main/kotlin/preview/CompanionBlocks.kt
  - _examples/previews/src/compileErrors/kotlin/preview/CompanionBlockRules.kt
sources:
  - keep:companion-blocks
  - kotlin-docs:whatsnew25
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/previews]
---

# 23-02. companion 블록과 확장 — 객체 없이 타입 이름으로 부르기

> **한 줄 요약**: `companion { }`은 **객체를 만들지 않고** 타입 이름으로 부를 함수와 값을 두는 자리예요. `companion fun 타입.이름()`은 남이 만든 타입에도 그런 함수를 붙여 줘요.

![[23-02_object.svg]]

- `Temperature.Freezing`처럼 부르는 모양은 그대로예요.
- `LocalDate` 같은 **자바 클래스에도** 붙일 수 있어요.
- 2.5.0에 들어온 **실험 기능**이에요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[13-09_object와_companion_object|companion object]]로 타입 이름에 함수를 달았고, [[16-02_확장_프로퍼티|확장 프로퍼티]]에서 "companion이 없으면 못 붙인다"는 벽을 만났어요.
> **이 노트**는 그 벽을 없애는 새 문법이에요.
> **다음**은 [[23-03_다중_필드_value_class|다중 필드 value class]]예요.
>
> 이 노트의 목표
> 1. 객체가 필요한 자리인지 보고 둘 가운데 하나를 고를 수 있어요.
> 2. companion이 없는 타입에 companion 확장을 붙일 수 있어요.
> 3. 같은 이름이 여럿일 때 무엇이 불리는지 알 수 있어요.
>
> 읽는 시간 약 20분 · 회독 레벨 3

## 1. 왜 필요할까

`LocalDate.christmas(2026)`이라고 부르고 싶어요. 지금까지는 방법이 없었어요. companion object의 확장은 그 클래스에 companion object가 **있어야** 하는데, `LocalDate`는 자바 클래스라 없어요.

상수 하나를 두려고 `companion object`를 쓰면 JVM에서는 클래스와 객체가 하나씩 더 생겨요. 자바에서 부르는 쪽은 `Temperature.Companion.fromFahrenheit(…)`라고 써야 해요.

## 2. 직관

가게를 떠올려요. companion object는 가게 옆에 세운 **안내소 직원**이에요. 직원에게 묻고, 직원을 다른 곳으로 보낼 수도 있어요. 그 대신 월급이 나가요.

companion 블록은 가게 벽에 붙인 **안내판**이에요. 읽을 수만 있고 데려갈 수는 없지만, 사람을 두지 않아도 돼요. companion 확장은 남의 가게 이름으로 만든 안내 쪽지예요. 그 가게를 고치지 않고도 만들 수 있어요.

> [!tip] 🧩 비유가 깨지는 지점
> 안내판은 처음부터 붙어 있지만, 블록 안의 값은 **클래스를 처음 쓸 때** 만들어져요. 5절에서 순서를 확인해요.

## 3. 정확한 정의

- **companion 블록**(companion block): 클래스나 인터페이스 안에 `companion { }`로 적고, 그 안에 함수와 프로퍼티를 둬요.
- **companion 확장**(companion extension): 최상위에 `companion fun 타입.이름()`이나 `companion val 타입.이름`으로 적어요.

| | companion object | companion 블록 |
|---|---|---|
| 값으로 넘기기 | 돼요 (`Menu.Companion`) | 안 돼요 |
| 인터페이스 구현 | 돼요 | 안 돼요 |
| `init` 블록, 안쪽 클래스 | 돼요 | 안 돼요 |
| 연산자 함수 | 돼요 | `invoke`와 `of`만 |

> [!warning] 🧪 실험적 · Kotlin 2.5.0 — [Kotlin 2.5.0의 새 기능](https://kotlinlang.org/docs/whatsnew25.html)
> `-Xcompanion-blocks-and-extensions`를 켜면 둘 다, `-Xcompanion-blocks`를 켜면 블록만 쓸 수 있어요. 켜지 않으면 어떤 옵션이 필요한지 알려 주는 오류가 나요.

## 4. 가장 작은 예제

**코드: `companion object`에서 `object`만 뺀 모양이에요.**

```kotlin title="CompanionBlocks.kt" snippet="_examples/previews/src/main/kotlin/preview/CompanionBlocks.kt#block"
class Temperature(val celsius: Double) {
    companion {
        val Freezing: Temperature = Temperature(0.0)

        fun fromFahrenheit(value: Double) = Temperature((value - 32) * 5 / 9)
    }
}
```

`Temperature.Freezing.celsius`는 `0.0`이고 `Temperature.fromFahrenheit(212.0).celsius`는 `100.0`이에요.

확장은 두 종류예요. 앞에 `companion`이 있는지만 봐요.

**코드: 온도 하나를 보여 주는 확장과, 0도를 만드는 확장이에요.**

```kotlin fragment
fun Temperature.show() = "${celsius}도"
companion fun Temperature.zero() = Temperature(0.0)
```

![[23-02_attach.svg]]

**코드: 자바 클래스에도 붙여요.**

```kotlin title="CompanionBlocks.kt" snippet="_examples/previews/src/main/kotlin/preview/CompanionBlocks.kt#extension"
companion fun LocalDate.christmas(year: Int): LocalDate = LocalDate.of(year, 12, 25)

companion val Temperature.Boiling: Temperature get() = Temperature(100.0)
```

`LocalDate.christmas(2026)`은 `2026-12-25`예요. `LocalDate`에는 손대지 않았어요. 확장 안에서는 `this`가 없어요. 타입의 이름을 빌렸을 뿐, 어떤 날짜 하나를 받은 것이 아니니까요.

## 5. 실행 과정 따라가기

블록과 객체를 함께 둘 수도 있어요. 그러면 누가 대답할까요?

![[23-02_lookup.svg]]

**코드: 이름이 겹쳐요.**

```kotlin title="CompanionBlocks.kt" snippet="_examples/previews/src/main/kotlin/preview/CompanionBlocks.kt#both"
class Menu {
    companion {
        fun first() = "블록의 first"
    }

    companion object {
        fun first() = "객체의 first"
        fun second() = "객체의 second"
    }
}

fun whoAnswers() = listOf(Menu.first(), Menu.second(), Menu.Companion.first())
```

결과는 `[블록의 first, 객체의 second, 객체의 first]`예요.

1. `Menu.first()`: 블록에서 바로 찾았어요.
2. `Menu.second()`: 블록에 없고 확장에도 없어서 객체까지 갔어요.
3. `Menu.Companion.first()`: 객체라고 콕 집었어요.

이번에는 블록의 값이 **언제** 만들어지는지 봐요.

**코드: 만들어지는 순간마다 기록을 남겨요.**

```kotlin title="CompanionBlocks.kt" snippet="_examples/previews/src/main/kotlin/preview/CompanionBlocks.kt#order"
val openingLog = mutableListOf<String>()

class Shop {
    init { openingLog += "가게 만들기" }

    companion {
        val sign: String = "간판".also { openingLog += "블록의 sign" }
    }
}

companion fun Shop.hours(): String = "9시부터"
```

- `Shop.hours()`만 부르면 기록은 비어 있어요. companion 확장을 부르는 것은 `Shop`을 쓰는 것이 아니에요.
- `Shop()`을 만들면 `[블록의 sign, 가게 만들기]`가 돼요. 첫 객체를 만들기 전에 블록부터 준비해요.

## 6. 내부에서는

![[23-02_jvm.svg]]

> [!info] 🖥️ 플랫폼: JVM — [KEEP · Companion extensions and blocks](https://github.com/Kotlin/KEEP/blob/main/proposals/KEEP-0449-companions-block-extension.md)
> 블록의 함수는 그 클래스의 `static` 메서드가 돼요. 자바에서는 `Temperature.fromFahrenheit(212.0)`으로 불러요. `@JvmStatic`을 붙일 필요가 없어요. companion 확장은 수신 객체 자리의 매개변수 없이 파일 클래스의 `static` 메서드가 돼요. `CompanionBlocksKt.christmas(2026)`이에요.

언어 쪽에서 정한 것은 "객체가 없다"는 점이에요. `static`으로 만드는 것은 플랫폼마다 다를 수 있어요.

## 7. 다른 개념과의 관계

- **[[13-09_object와_companion_object|companion object]]**: 없어지지 않아요. 값으로 넘기거나 인터페이스를 구현해야 하면 여전히 이쪽이에요.
- **[[16-01_확장_함수|확장 함수]]**: 받는 값(`this`)이 있으면 보통 확장이에요. 없으면 companion 확장이에요.
- **[[40-05_자바에서_코틀린_호출하기|자바에서 부르기]]**: 지금 안정된 방법은 companion object와 `@JvmStatic`이에요.
- **[[23-01_컬렉션_리터럴|컬렉션 리터럴]]**: 블록 안에 `operator fun of`를 두면 대괄호로도 만들 수 있어요.

## 8. 실전 판단 기준과 대안

| 상황 | 지금 쓸 것 |
|---|---|
| 상수 하나 | 최상위 `const val`이나 companion object의 `const val` |
| 자바에서 부를 함수 | companion object + `@JvmStatic` |
| 남의 타입에 만드는 함수 | 최상위 함수. `christmasOf(2026)`처럼 이름에 뜻을 담아요 |
| 팩터리와 상수만 있는 새 클래스 | 안정된 뒤에 companion 블록 |

이미 있는 companion object를 서둘러 바꿀 까닭은 적어요. 제안서도 자리 잡은 코드에서는 얻는 것이 거의 없다고 말해요. 게다가 바꾸면 이미 컴파일된 프로그램이 찾던 `Companion`이 사라져요.

## 9. 흔한 오해와 실패 사례

**오해 — "companion 블록은 이름만 짧은 companion object다."** 객체가 없다는 차이가 곳곳에서 드러나요.

![[23-02_missing.svg]]

**코드: 객체가 없어서 안 되는 것들이에요.**

```kotlin title="CompanionBlockRules.kt" snippet="_examples/previews/src/compileErrors/kotlin/preview/CompanionBlockRules.kt#no-instance"
class Bread(val name: String) {
    companion {
        fun sample() = Bread("식빵")
        fun broken() = name // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
        init { println("준비") } // ❌ 컴파일 오류(ILLEGAL_COMPANION_BLOCK_MEMBER)
    }
}

val itself = Bread.Companion // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
val one = Bread("호밀빵").sample() // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
```

- `name`은 빵 **하나하나**의 이름이에요.
- `Bread.Companion`이라는 이름도 없어요.
- `Bread("호밀빵").sample()`처럼 값으로 부를 수도 없어요.

> [!warning] ⚠️ 함정: 블록 안에서 아래의 값을 먼저 쓰면
> 블록의 값은 위에서 아래로 만들어져요. 위쪽 값이 아래쪽 값을 부르면 아직 준비되지 않은 값을 읽어요. JVM에서는 숫자라면 0이 나와요. 제안서는 이런 코드의 결과를 정하지 않아요. 초깃값끼리 기대지 않게 해요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 객체 하나와 클래스 하나를 덜 만들어요. 클래스가 아주 많은 앱이 아니라면 체감하기 어려운 크기예요.
- **안전성**: 확장이 객체의 멤버보다 **먼저** 불려요. 이미 companion object에 있는 이름으로 companion 확장을 만들면 부르던 코드의 뜻이 바뀌어요. 이름을 겹치지 않아요.
- **유지보수**: 공개 라이브러리라면 실험 기능이 끝날 때까지 기다려요.

## 11. 확인 문제

1. `companion fun String.blank() = " "`는 어떻게 부를까요? `"가".blank()`는 될까요?
2. 로그 기록기를 companion object가 구현한 `Loggable` 인터페이스로 넘기고 있어요. 블록으로 바꿀 수 있을까요?
3. 블록과 객체에 모두 `first()`가 있어요. 객체의 것을 부르려면 어떻게 할까요?

> [!example]- 🧩 정답과 해설
> 1. `String.blank()`예요. 값으로는 못 불러요. 타입 이름에 붙은 함수예요.
> 2. 못 바꿔요. 넘길 객체도, 구현할 인터페이스도 블록에는 없어요.
> 3. `Menu.Companion.first()`처럼 이름을 다 적어요.

## 12. 핵심 정리

companion 블록은 타입 이름으로 부를 것을 두되 객체는 만들지 않아요. companion 확장은 companion이 없는 타입, 자바 클래스에도 그런 함수를 붙여요. 찾는 순서는 블록, 확장, 객체예요. 값으로 넘기거나 인터페이스를 구현해야 하면 companion object를 써요. 2.5.0에서는 실험 기능이라 옵션이 필요해요.

## 이 개념이 쓰이는 코틀린 노트

- [[16-02_확장_프로퍼티]] — companion object가 있어야 하는 지금의 방법
- [[13-09_object와_companion_object]] — 객체가 필요할 때
