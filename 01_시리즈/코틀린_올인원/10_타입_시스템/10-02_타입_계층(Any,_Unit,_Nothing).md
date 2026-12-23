---
id: "10-02"
title: 타입 계층 (Any, Unit, Nothing)
part: "[[10-00_타입_시스템_지도]]"
type: concept
level: 1
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[10-01_타입이_하는_일]]"
  - "[[03-02_타입_기초]]"
related:
  - "[[11-02_nullable_타입]]"
  - "[[13-04_상속과_오버라이드]]"
  - "[[15-03_변성(out과_in)]]"
  - "[[19-03_Nothing과_사전_조건_검사]]"
aliases: [타입 계층, type hierarchy, Any, Unit, Nothing, 최상위 타입, 최하위 타입, 공통 상위 타입, 서브타입과 서브클래스]
viz: [core-type-hierarchy]
examples:
  - _examples/core/src/commonMain/kotlin/core/types/TypeHierarchy.kt
  - _examples/core/src/compileErrors/kotlin/core/types/HierarchyRules.kt
sources:
  - kotlin-spec:type-system
  - kotlin-spec:built-in-types
  - kotlin-docs:exceptions
checked_kotlin: "2.4.21"
checked_on: 2026-12-23
status: review
tags: [kotlin/types]
---

# 10-02. 타입 계층 (Any, Unit, Nothing) — 맨 위, 맨 아래, 그리고 "돌려줄 것 없음"

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[03-02_타입_기초|타입 기초]]에서 "`A`를 `B` 자리에 쓸 수 있으면 `A`는 `B`의 서브타입"이라는 관계를 배웠어요.
> **이 노트**는 코틀린의 타입 전체를 그 관계로 이어 그린 지도예요. 맨 위에는 `Any?`, 맨 아래에는 `Nothing`이 있어요. 이 시리즈에서 세 타입 `Any`, `Unit`, `Nothing`의 대표 설명이에요.
> **다음**은 [[10-03_타입_추론|타입 추론]]에서 컴파일러가 이 지도를 써서 타입을 찾는 방법을 봐요.
>
> 이 노트의 목표
> 1. `Any?`부터 `Nothing`까지의 지도를 그리고 `Int?`의 자리를 찍을 수 있어요.
> 2. `Unit`과 `Nothing`의 차이를 "돌아오는가"로 설명할 수 있어요.
> 3. 서브타입과 서브클래스가 다르다는 것을 예로 보여 줄 수 있어요.
>
> 읽는 시간 약 25분 · 회독 레벨 1 (6절의 공통 상위 타입은 레벨 2)

## 1. 왜 필요할까

아래 코드는 왜 컴파일될까요?

```kotlin fragment
val port: Int = text?.toIntOrNull() ?: throw IllegalArgumentException("포트가 필요해요")
```

`port`는 `Int`여야 해요. `?:`의 왼쪽은 `Int`가 될 수 있지만, 오른쪽의 `throw`는 숫자가 아니에요. 그런데도 오류가 없어요. `throw`에도 타입이 있고, 그 타입이 **어떤 자리에도 들어갈 수 있는** 특별한 것이기 때문이에요.

이런 "이상하게 잘 되는 코드"의 이유가 타입의 지도에 있어요.

## 2. 직관

물건을 담는 상자를 크기 순서로 세워 봐요.

- **`Any?`** 는 **가장 큰 상자**예요. 무엇이든 들어가고, 비어 있어도 돼요.
- **`Any`** 는 그다음이에요. 무엇이든 들어가지만 비어 있으면 안 돼요.
- `Number`, `String` 같은 상자는 더 작고, `Int` 상자는 더 작아요.
- 작은 상자에 들어가는 물건은 큰 상자에도 들어가요. 그래서 `Int`를 `Any` 자리에 놓을 수 있어요.
- **`Nothing`** 은 **아무것도 담을 수 없는 상자**예요. 세상에 이 상자에 담긴 물건은 하나도 없어요. 그래서 "이 상자의 물건은 어느 상자에나 들어간다"는 말에 반대할 사례가 없어요.

**`Unit`** 은 크기의 이야기가 아니에요. 심부름을 다녀온 사람이 내미는 **"다녀왔어요" 도장**이에요. 가져온 물건은 없지만, 돌아왔다는 사실은 있어요. `Nothing`은 심부름을 갔다가 **돌아오지 않는** 사람이에요.

## 3. 정확한 정의

| 타입 | 자리 | 값 |
|---|---|---|
| `Any?` | 맨 위 | 어떤 값이든, 그리고 `null` |
| `Any` | null이 아닌 타입의 맨 위 | null이 아닌 값이면 무엇이든. `equals`, `hashCode`, `toString`이 있어요 |
| `Unit` | 보통 타입 중 하나 | 딱 하나, `Unit` |
| `Nothing` | 맨 아래 | **없음** |
| `Nothing?` | nullable 타입의 맨 아래 | 딱 하나, `null` |

> [!quote] 📜 명세 — [코틀린 명세 · 타입 시스템](https://kotlinlang.org/spec/type-system.html)
> `kotlin.Any`는 null이 될 수 없는 모든 타입의 공통 상위 타입이고, `kotlin.Nothing`은 올바른 코틀린 타입 전부의 공통 하위 타입이에요. `Nothing`의 값은 실행 중에 존재할 수 없어요. 서브타입 관계는 "대신 쓸 수 있는가"예요. `S`가 `T`의 서브타입이면 `T`가 필요한 자리에 `S`의 값을 안전하게 쓸 수 있어요.

지도에서 한 칸 올라가는 길은 두 종류예요. `Int` → `Number` → `Any`처럼 **더 넓은 종류**로 가거나, `Int` → `Int?`처럼 **null도 허락하는 쪽**으로 가요.

> [!viz] V11 · 타입 계층 (Any·Nothing·nullable)
> 🌐 [웹에서 단계·일시정지·속도를 조절하며 보기](https://eom-tae-in.github.io/TaemuWiki/kotlin/viz/core-type-hierarchy/)
> **학습 목표**: 서브타입 관계를 "위로 갈 수 있는 화살표"로 따라가며, 어떤 값을 어느 자리에 넣을 수 있는지 판단하고, Nothing이 맨 아래에 있어서 throw가 어떤 타입의 자리에도 들어간다는 것을 설명할 수 있어요.
>
> > [!note]- 단계별 설명 (시나리오 3개 · 13단계)
> > **① 위로 올라가기**
> > 1. 화살표는 "이 타입의 값을 저 자리에 쓸 수 있다"는 뜻이에요. 맨 위는 Any?, 맨 아래는 Nothing이에요.
> > 2. 숫자 1의 타입은 Int예요. Number를 지나 Any, 그리고 Any?까지 올라갈 수 있어요. 그래서 List<Any?>에 담겨요. (TypeHierarchy.kt 12행)
> > 3. String은 String?의 자리에 들어가요. 클래스는 하나지만 타입은 둘이고, null을 허락하는 쪽이 위예요. (TypeHierarchy.kt 56행)
> >     - 🔮 String?를 받는 함수에 String을 넣을 수 있을까요? → **돼요. String에서 String?로 가는 길이 있어요**. null일 수도 있는 자리에 null이 아닌 값을 넣는 것은 늘 안전해요.
> > 4. 거꾸로 내려갈 수는 없어요. Any?의 값은 null일 수 있어서 Any 자리에 들어가지 못해요. 실제 오류: INITIALIZER_TYPE_MISMATCH — Initializer type mismatch: expected 'Any', actual 'Any?'. (TypeHierarchy.kt 6행)
> > 5. Int에서 Long으로 가는 길도 없어요. 두 타입은 Number 아래에 나란히 있어요. 실제 오류: INITIALIZER_TYPE_MISMATCH — Initializer type mismatch: expected 'Long', actual 'Int'. (TypeHierarchy.kt 8행)
> >     - 🔮 Int를 Long 자리에 그대로 넣을 수 있을까요? → **안 돼요. 나란히 있는 타입이에요**. 담을 수 있는 수의 크기와 서브타입 관계는 다른 이야기예요. 코틀린은 변환을 적게 해요.
> >
> > **② 맨 아래의 Nothing**
> > 1. fail은 예외를 던지고 돌아오지 않아요. 결과의 타입은 Nothing, 지도의 맨 아래예요. 이 타입의 값은 세상에 하나도 없어요. (TypeHierarchy.kt 29행)
> > 2. text ?: fail(…)에서 왼쪽은 String, 오른쪽은 Nothing이에요. Nothing에서 String으로 가는 길이 있어서 전체가 String이 돼요. (TypeHierarchy.kt 32행)
> >     - 🔮 text ?: fail("…")의 타입은 무엇일까요? → **String**. null이면 fail이 돌아오지 않으니, 값이 나왔다면 String이에요.
> > 3. 같은 fail을 Int가 필요한 자리에도 써요. Nothing은 Int 아래에도 있어요. 함수 하나가 어느 자리에나 들어가요. (TypeHierarchy.kt 33행)
> > 4. null의 타입은 Nothing?예요. 위로 가면 Int?와 String?에 닿지만 Int나 String으로 가는 길은 없어요. null을 담으려면 물음표가 필요한 이유예요. (TypeHierarchy.kt 42행)
> >     - 🔮 null을 넣을 수 있는 자리는 어디일까요? → **String?와 Int?**. Nothing?에서 위로 가는 화살표는 물음표가 붙은 타입에만 이어져요.
> >
> > **③ 갈래가 만나는 자리**
> > 1. if의 두 갈래가 모두 Int예요. 만나는 자리도 Int예요. (TypeHierarchy.kt 64행)
> > 2. 한쪽은 Int, 한쪽은 null(Nothing?)이에요. 둘 다 올라갈 수 있는 가장 가까운 자리는 Int?예요. (TypeHierarchy.kt 65행)
> >     - 🔮 if (flag) 1 else null의 타입은 무엇일까요? → **Int?**. Any?에도 둘 다 들어가지만, 컴파일러는 가장 가까운 자리를 골라요.
> > 3. error("끝")의 타입은 Nothing이에요. Nothing은 이미 Int 아래에 있으니 만나는 자리는 Int 그대로예요. (TypeHierarchy.kt 66행)
> > 4. Int와 String은 이 지도에서 Any까지 올라가야 만나요. 실제 컴파일러는 둘이 함께 가진 성질(비교할 수 있음 등)까지 기억하지만, 숫자로도 글자로도 바로 쓸 수 없다는 점은 같아요. (TypeHierarchy.kt 67행)
> >
> > 서브타입 관계의 일부만 골라 그린 지도예요. 화살표는 "이 타입의 값을 저 타입의 자리에 쓸 수 있다"는 뜻이고, 실제로는 클래스마다 상자가 하나씩 더 있어요. 갈 수 없는 길은 HierarchyRules.kt의 실제 컴파일 오류로 확인했어요.

> [!tip] 🧩 비유가 깨지는 지점
> 상자를 옮겨 담으면 물건이 이사를 가지만, `Int`를 `Any` 자리에 넣어도 값은 그대로예요. 달라지는 것은 **컴파일러가 그 값을 무엇으로 알고 있는가**뿐이에요. 큰 상자에 넣는 순간 "숫자로 할 수 있는 일"을 쓸 수 없게 돼요. 다시 꺼내 쓰려면 무엇인지 확인해야 해요([[10-04_타입_검사와_캐스트|타입 검사와 캐스트]]).

## 4. 가장 작은 예제

**`Any` — 무엇이든.** 종류가 섞인 목록의 원소 타입은 맨 위로 올라가요.

```kotlin title="TypeHierarchy.kt" snippet="_examples/core/src/commonMain/kotlin/core/types/TypeHierarchy.kt#any"
fun kindOf(value: Any?): String = when (value) {
    null -> "null"
    is Int -> "정수 $value"
    is String -> "문자열 $value"
    else -> "그 밖의 값 $value"
}

val mixedBag: List<Any?> = listOf(1, "둘", null, 4.0)
```

**`Unit` — 돌려줄 것이 없지만 돌아는 와요.**

```kotlin title="TypeHierarchy.kt" snippet="_examples/core/src/commonMain/kotlin/core/types/TypeHierarchy.kt#unit"
fun greetTo(name: String, out: StringBuilder) {
    out.append("안녕, ").append(name)
}

fun unitIsAValue(): String {
    val result: Unit = greetTo("민지", StringBuilder())
    return "결과: $result"
}

fun <T> runTwice(action: () -> T): List<T> = listOf(action(), action())
```

`greetTo`처럼 반환 타입을 적지 않은 블록 함수는 `Unit`을 돌려줘요. 값이라서 변수에 담을 수 있고, 출력하면 `kotlin.Unit`이에요. 이 덕분에 `runTwice`는 결과가 있는 일(`{ 7 }`)과 없는 일(`{ }`)을 **같은 방법으로** 다룰 수 있어요. `T`가 `Unit`이 될 뿐이에요.

**`Nothing` — 돌아오지 않아요.**

```kotlin title="TypeHierarchy.kt" snippet="_examples/core/src/commonMain/kotlin/core/types/TypeHierarchy.kt#nothing"
fun fail(message: String): Nothing = throw IllegalStateException(message)

fun portOf(text: String?): Int {
    val value: String = text ?: fail("포트가 비어 있어요")
    return value.toIntOrNull() ?: fail("숫자가 아니에요: $value")
}
```

`fail`은 예외를 던지므로 정상적으로 끝나는 일이 없어요. 반환 타입을 `Nothing`으로 적으면 컴파일러도 그 사실을 알게 돼요.

## 5. 실행 과정 따라가기

`portOf`의 첫 줄에서 컴파일러가 하는 생각을 따라가 봐요.

| 식 | 타입 | 이유 |
|---|---|---|
| `text` | `String?` | 매개변수 선언 |
| `fail("…")` | `Nothing` | 함수의 반환 타입 |
| `text ?: fail("…")` | `String` | null이 아닌 왼쪽은 `String`, 오른쪽은 `Nothing`. 둘의 공통 상위 타입은 `String` |
| `value` | `String` | 그래서 null 걱정이 없어요 |

만약 `fail`의 반환 타입이 `Unit`이었다면 셋째 줄의 공통 상위 타입이 `Any`가 되어 `val value: String`에서 컴파일 오류가 나요. **예외만 던지는 함수의 반환 타입은 `Nothing`으로 적어요.**

`Nothing`이 어디에나 들어간다는 성질은 빈 목록에서도 쓰여요.

```kotlin title="TypeHierarchy.kt" snippet="_examples/core/src/commonMain/kotlin/core/types/TypeHierarchy.kt#nothing-fits-everywhere"
fun nothingFitsEverywhere(flag: Boolean): Int {
    val number: Int = if (flag) 1 else throw IllegalArgumentException("flag가 거짓이에요")
    val emptyNumbers: List<Int> = emptyList<Nothing>()
    val emptyNames: List<String> = emptyList<Nothing>()
    val missing: String? = null
    return number + emptyNumbers.size + emptyNames.size + (missing?.length ?: 0)
}
```

`List<Nothing>`은 "원소가 될 수 있는 값이 없는 목록", 즉 빈 목록이에요. 숫자 목록 자리에도, 이름 목록 자리에도 들어가요. 틀린 원소가 나올 일이 없으니까요.

## 6. 내부에서는

**서브타입은 서브클래스가 아니에요.** 클래스를 상속하지 않았는데도 서브타입 관계가 생기는 경우가 두 가지 보여요.

```kotlin title="TypeHierarchy.kt" snippet="_examples/core/src/commonMain/kotlin/core/types/TypeHierarchy.kt#subtype-not-subclass"
fun lengthOrZero(text: String?): Int = text?.length ?: 0

fun joinAll(values: List<Any>): String = values.joinToString("+")

fun subtypeNotSubclass(): List<Any> {
    val name: String = "코틀린"
    val names: List<String> = listOf("가", "나")
    return listOf(
        lengthOrZero(name),   // String은 String?의 서브타입
        joinAll(names),       // List<String>은 List<Any>의 서브타입
    )
}
```

| 관계 | 서브타입? | 상속? |
|---|---|---|
| `Int` → `Number` | ✓ | ✓ 클래스 상속 |
| `String` → `String?` | ✓ | ✗ 같은 클래스예요 |
| `List<String>` → `List<Any>` | ✓ | ✗ 같은 `List`예요 |
| `MutableList<String>` → `MutableList<Any>` | **✗** | ✗ |

클래스는 **코드로 쓴 설계도**이고, 타입은 **자리에 맞는지를 정하는 규칙**이에요. 클래스 `String` 하나에서 타입 `String`과 `String?`가 나와요. 넷째 줄이 안 되는 이유는 넣을 수도 있는 목록이기 때문이에요. 된다면 `Any`로 본 목록에 숫자를 넣어 버릴 수 있어요. 자세한 규칙은 [[15-03_변성(out과_in)|변성]]에서 봐요.

**갈래가 만나면 공통 상위 타입으로 올라가요.** `if`의 두 갈래가 다른 타입이면, 컴파일러는 둘 다 들어갈 수 있는 가장 가까운 윗자리를 찾아요.

```kotlin title="TypeHierarchy.kt" snippet="_examples/core/src/commonMain/kotlin/core/types/TypeHierarchy.kt#common-supertype"
fun commonSupertypes(flag: Boolean): List<String> {
    val sameKind = if (flag) 1 else 2             // Int
    val withNull = if (flag) 1 else null          // Int?
    val withThrow = if (flag) 1 else error("끝")   // Int
    val mixed = if (flag) 1 else "하나"            // Int와 String의 공통 상위 타입
    return listOf("${sameKind + 1}", "${withNull?.plus(1)}", "${withThrow + 1}", mixed.toString())
}
```

`null`의 타입은 `Nothing?`예요. `Int`와 `Nothing?`를 함께 담는 가장 가까운 자리가 `Int?`라서 둘째 줄이 그렇게 돼요. 마지막 줄의 타입은 `Int`와 `String`이 함께 가진 성질(비교할 수 있음 등)을 모은 것인데, 그대로 쓰는 일은 거의 없어요. 이런 타입이 보이면 두 갈래가 정말 한 변수에 담겨야 하는지 다시 생각해요.

> [!info] ⚙️ 구현 세부 · Kotlin 2.4.21 — 근거: `_examples/core/src/commonMain/kotlin/core/types/TypeHierarchy.kt`를 JVM 21 대상으로 컴파일한 결과
> JVM에서 `Any`는 `java.lang.Object`로, `Unit`을 돌려주는 함수는 대개 `void` 메서드로, `Nothing`을 돌려주는 함수는 `Void`를 돌려주는 메서드로 번역돼요. 타입의 뜻은 코틀린의 것이고, 플랫폼에는 가장 가까운 모양으로 담겨요.

## 7. 다른 개념과의 관계

- **[[11-02_nullable_타입|nullable 타입]]**: 타입마다 `T`와 `T?`가 한 쌍으로 있는 이유를 다뤄요.
- **[[19-03_Nothing과_사전_조건_검사|Nothing과 사전 조건 검사]]**: `error()`, `TODO()`, `require`를 실제로 쓰는 법이에요.
- **[[09-08_return·break·continue와_레이블|return·break·continue와 레이블]]**: 세 가지 점프의 타입도 `Nothing`이에요.
- **[[13-08_sealed_클래스와_닫힌_계층|sealed 클래스와 닫힌 계층]]**: 직접 계층을 설계할 때 `Nothing`을 "이쪽은 비어 있음"으로 써요.

## 8. 실전 판단 기준과 대안

| 상황 | 쓰는 타입 |
|---|---|
| 돌려줄 값이 없음 | `Unit`. 함수 선언에서는 적지 않아요 |
| 예외만 던지거나 끝나지 않음 | `Nothing`. **꼭 적어요.** 적지 않은 블록 함수는 `Unit`이 돼요 |
| 정말 아무 값이나 받음 (로그, 출력) | `Any?` |
| 몇 가지 종류만 받음 | `Any` 대신 공통 인터페이스나 `sealed` 타입 |
| "아직 안 만들었어요" | `TODO("이유")`. 결과가 `Nothing`이라 어떤 반환 타입에도 들어가요 |

`Any`를 매개변수로 쓰고 싶어지면 "이 안에서 무엇을 할 건가요?"를 물어요. `is`로 종류를 나누고 있다면 더 좁은 타입이 숨어 있는 거예요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "`Any`에는 null도 담긴다."** `null`은 `Any?`에만 들어가요. 그래서 맨 위는 `Any`가 아니라 `Any?`예요.

**오해 2 — "`Unit`은 자바의 `void`와 같다."** 역할은 비슷하지만 `void`는 값이 없고 `Unit`에는 값이 하나 있어요. 이 차이 덕분에 `() -> T`의 `T`에 들어갈 수 있어요.

**오해 3 — "`Nothing`은 null이다."** `null`에는 타입 `Nothing?`가 있고, `Nothing`에는 값이 아예 없어요. "값이 없음을 뜻하는 값"과 "값이 만들어지지 않음"은 달라요.

```kotlin title="HierarchyRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/types/HierarchyRules.kt#hierarchy-rules"
fun hierarchyRules(names: MutableList<String>, maybe: Any?) {
    val something: Any = maybe // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
    val anything: MutableList<Any> = names // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
    val big: Long = names.size // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
}
```

셋째 오류를 봐요. `Int`가 담는 수는 `Long`에 다 들어가지만, 코틀린은 두 타입을 **나란히** 놓았어요. 위아래 관계가 아니라서 변환을 적어야 해요.

> [!warning] ⚠️ 함정
> **`Nothing`을 돌려주는 함수 뒤의 코드는 실행되지 않아요.** `fail("…")` 다음 줄에 정리하는 코드를 적어도 Kotlin 2.4.21은 기본 설정에서 아무 말도 하지 않아요. 추가 검사를 켜는 `-Wextra` 옵션을 줘야 `unreachable code`라는 경고가 나와요. 정리가 필요하면 `try`–`finally`나 `use`를 써요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: JVM에서 숫자를 `Any`나 `Int?` 자리에 두면 객체로 감싸질 수 있어요(박싱). 큰 반복에서만 신경 쓰면 돼요([[10-05_숫자_타입_자세히_보기|숫자 타입 자세히 보기]]).
- **안전성**: `Any`로 올라간 값은 컴파일러의 도움을 잃어요. 들어온 뒤에는 가능한 한 빨리 구체적인 타입으로 내려와요.
- **유지보수**: 실패를 모아 처리하는 함수(`fail`, `notFound`)의 반환 타입을 `Nothing`으로 두면, 쓰는 쪽에서 `return`이나 쓸모없는 기본값을 적지 않아도 돼요.

## 11. 확인 문제

1. `Int?`에서 출발해 위로 올라가면 어떤 타입들을 거쳐 `Any?`에 닿을까요?
2. `val x = if (ready) "완료" else TODO("아직")`에서 `x`의 타입은 무엇일까요?
3. 다음 중 맞는 것은? ㉠ `List<Nothing>`에는 원소를 하나 담을 수 있다 ㉡ `Unit`은 `Any`의 서브타입이다 ㉢ `Nothing?`에 담을 수 있는 값은 `null`뿐이다

> [!example]- 🧩 정답과 해설
> 1. `Int?` → `Number?` → `Any?`예요. `Int?`에는 null이 들어갈 수 있으니 null을 허락하지 않는 `Number`나 `Any`로는 갈 수 없어요.
> 2. `String`이에요. `TODO()`의 타입은 `Nothing`이고, `String`과 `Nothing`의 공통 상위 타입은 `String`이에요. `ready`가 거짓이면 `x`에 무엇이 담기는 것이 아니라 예외가 나요.
> 3. ㉡과 ㉢이에요. ㉠은 틀렸어요. `Nothing`의 값을 만들 방법이 없으니 원소도 넣을 수 없어요. `Unit`은 특별해 보이지만 지도에서는 `String`처럼 `Any` 아래의 보통 타입이에요.

## 12. 핵심 정리

코틀린의 타입 지도는 `Any?`가 맨 위, `Nothing`이 맨 아래예요. 위로 가는 길은 더 넓은 종류로 가거나 null을 허락하는 쪽으로 가는 두 가지예요. `Unit`은 "돌려줄 것 없이 돌아옴", `Nothing`은 "돌아오지 않음"이라서, 예외만 던지는 함수에는 `Nothing`을 적어요. 서브타입은 "대신 쓸 수 있는가"의 관계라서 상속이 없어도 생겨요. 갈래의 타입이 다르면 공통 상위 타입이 되고, `Nothing`은 어느 쪽에도 영향을 주지 않아요.

## 이 개념이 쓰이는 코틀린 노트

- [[10-03_타입_추론]] — 공통 상위 타입으로 식의 타입 찾기
- [[11-02_nullable_타입]] — `T`와 `T?`의 짝
- [[15-03_변성(out과_in)]] — 제네릭 타입 사이의 서브타입 관계
- [[19-03_Nothing과_사전_조건_검사]] — `Nothing`을 돌려주는 함수들
