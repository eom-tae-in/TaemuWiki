---
id: "15-06"
title: reified 타입 매개변수
part: "[[15-00_제네릭_지도]]"
type: concept
level: 2
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[15-05_타입_소거]]"
  - "[[12-08_고차_함수]]"
related:
  - "[[17-02_inline_함수]]"
  - "[[22-03_리플렉션_기초]]"
aliases: [reified, 실체화된 타입 매개변수, reified type parameter, filterIsInstance, typeOf]
examples:
  - _examples/core/src/commonMain/kotlin/core/generics/Reified.kt
  - _examples/core/src/compileErrors/kotlin/core/generics/ReifiedRules.kt
sources:
  - kotlin-docs:inline-functions
  - kotlin-docs:generics
checked_kotlin: "2.4.21"
checked_on: 2026-12-23
status: review
tags: [kotlin/generics]
---

# 15-06. reified 타입 매개변수 — `T`가 무엇인지 물을 수 있어요

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[15-05_타입_소거|타입 소거]] 때문에 함수 안에서 `value is T`를 물을 수 없었어요.
> **이 노트**는 `inline`과 `reified`를 함께 써서 그 질문을 할 수 있게 해요.
> **다음**은 지금까지의 도구를 고르는 [[15-07_제네릭_API_설계|제네릭 API 설계]]예요.
>
> 이 노트의 목표
> 1. `reified`로 `is T`, `T::class`를 쓰는 함수를 만들 수 있어요.
> 2. 왜 `inline`이 꼭 필요한지 설명할 수 있어요.
> 3. `reified`로도 못 하는 일을 알아요.
>
> 읽는 시간 약 20분 · 회독 레벨 2

## 1. 왜 필요할까

여러 가지가 섞인 목록에서 "첫 번째 글자"를 찾는 함수를 만들고 싶어요. 함수 안에서 `item is T`를 못 쓰니 클래스를 인자로 넘겨요.

```kotlin title="Reified.kt" snippet="_examples/core/src/commonMain/kotlin/core/generics/Reified.kt#pass-the-class"
fun <T : Any> firstOf(items: List<Any>, type: KClass<T>): Any? = items.firstOrNull { type.isInstance(it) }
```

`firstOf(mixed, String::class)`처럼 써요. 되기는 하지만, 타입을 두 번 말하는 셈이고 결과도 `Any?`예요. `firstOf<String>(mixed)`라고만 쓰고 `String?`을 받고 싶어요.

## 2. 직관

식당의 조리법에 "**오늘의 생선**을 굽는다"라고 적혀 있어요. 조리법만 보면 무슨 생선인지 몰라요. 그런데 조리법을 복사해 주면서 빈칸에 "고등어"라고 **적어 넣은 사본**을 주면, 요리사는 고등어라는 것을 알아요. `inline`은 사본을 만드는 일이고, `reified`는 사본에 진짜 이름을 적는 일이에요.

## 3. 정확한 정의

`inline` 함수의 타입 매개변수 앞에 `reified`를 붙이면, 함수 안에서 그 타입을 보통 타입처럼 쓸 수 있어요.

| 할 수 있는 것 | 여전히 못 하는 것 |
|---|---|
| `value is T`, `value !is T` | `T()`로 객체 만들기 |
| `value as T`, `value as? T` | `T`의 companion object에 있는 것 부르기 |
| `T::class` | 클래스의 타입 매개변수에 붙이기 |
| `typeOf<T>()` | `inline`이 아닌 함수에 붙이기 |

> [!quote] 📜 명세 — [공식 문서 · reified 타입 매개변수](https://kotlinlang.org/docs/inline-functions.html#reified-type-parameters)
> `inline` 함수는 `reified` 타입 매개변수를 지원해요. 함수가 인라인되니 리플렉션 없이 `!is`와 `as` 같은 연산자를 쓸 수 있어요. `inline`이 아닌 함수는 가질 수 없어요. 실행 중의 표현이 없는 타입(`reified`가 아닌 타입 매개변수나 `Nothing`)은 인자로 쓸 수 없어요.

> [!tip] 🧩 비유가 깨지는 지점
> 조리법의 사본은 손님마다 새로 써야 해요. `inline`도 **부르는 자리마다** 함수의 몸을 복사해요. 짧은 조리법이면 괜찮지만 책 한 권이면 짐이 돼요.

## 4. 가장 작은 예제

```kotlin title="Reified.kt" snippet="_examples/core/src/commonMain/kotlin/core/generics/Reified.kt#smallest"
inline fun <reified T> firstOf(items: List<Any>): T? {
    for (item in items) {
        if (item is T) return item
    }
    return null
}

fun firstOfExamples(): List<Any?> {
    val mixed = listOf(1, "가", 2.5, "나")
    val word: String? = firstOf<String>(mixed)
    val number: Int? = firstOf(mixed)
    return listOf(word, number, firstOf<Boolean>(mixed))
}
```

`[가, 1, null]`이에요. `val number: Int? = firstOf(mixed)`처럼 받는 자리의 타입에서 추론되기도 해요.

## 5. 실행 과정 따라가기

`firstOf<String>(items)`라고 부른 자리에는 대략 이런 코드가 들어가요.

```kotlin title="Reified.kt" snippet="_examples/core/src/commonMain/kotlin/core/generics/Reified.kt#expanded"
fun firstWordExpanded(items: List<Any>): String? {
    for (item in items) {
        if (item is String) return item
    }
    return null
}
```

`T`가 있던 자리에 `String`이 적혔어요. 이제 `is String`이라는 평범한 질문이에요. 타입 정보를 실행 중까지 들고 간 것이 아니라, **컴파일할 때 적어 넣은** 거예요.

안 되는 것들이에요.

```kotlin title="ReifiedRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/generics/ReifiedRules.kt#reified-rules"
fun <reified T> plain(value: Any): Boolean = value is T // ❌ 컴파일 오류(REIFIED_TYPE_PARAMETER_NO_INLINE)

inline fun <reified T> countOf(items: List<Any>): Int = items.count { it is T }

fun <T> relay(items: List<Any>): Int = countOf<T>(items) // ❌ 컴파일 오류(TYPE_PARAMETER_AS_REIFIED)

inline fun <reified T> make(): T = T() // ❌ 컴파일 오류(TYPE_PARAMETER_IS_NOT_AN_EXPRESSION)
```

| 자리 | 메시지 |
|---|---|
| `fun <reified T>` | `Only type parameters of inline functions can be reified.` |
| `countOf<T>(items)` | `Cannot use 'T' as reified type parameter. Use a class instead.` |
| `T()` | `Type parameter 'T' is not an expression.` |

둘째가 중요해요. `relay`의 `T`는 이미 지워진 빈칸이라 적어 넣을 이름이 없어요. `relay`도 `inline fun <reified T>`여야 해요.

```kotlin title="Reified.kt" snippet="_examples/core/src/commonMain/kotlin/core/generics/Reified.kt#pass-along"
inline fun <reified T> countOf(items: List<Any>): Int = items.filterIsInstance<T>().size
```

## 6. 내부에서는

**안쪽의 타입 인자는 그래도 지워져요.**

```kotlin title="Reified.kt" snippet="_examples/core/src/commonMain/kotlin/core/generics/Reified.kt#nested-is-erased"
fun nestedExample(): Int {
    val lists: List<Any> = listOf(listOf(1, 2), "글자")
    val found = firstOf<List<String>>(lists)
    return found?.size ?: 0
}
```

`2`예요. `firstOf<List<String>>`이라고 물었는데 숫자 목록 `[1, 2]`가 나왔어요. 적어 넣은 질문이 `item is List<String>`이라도, 실행 중의 목록이 자기 원소 타입을 모르는 것은 그대로라 `is List`까지만 확인돼요. 여기에는 경고도 없어요.

**타입의 이름은 `T::class`와 `typeOf`로 얻어요.**

```kotlin title="Reified.kt" snippet="_examples/core/src/commonMain/kotlin/core/generics/Reified.kt#name-and-type"
inline fun <reified T> nameOf(): String = T::class.simpleName ?: "이름 없음"

inline fun <reified T> fullTypeOf(): String = typeOf<T>().toString()
```

`T::class`는 클래스만 알고, `typeOf<T>()`는 타입 인자와 `?`까지 알아요. `fullTypeOf<List<String?>>()`의 글자는 플랫폼마다 달라요. Kotlin 2.4.21에서 JS는 `List<String?>`, Wasm은 `kotlin.collections.List<kotlin.String?>`, `kotlin-reflect`가 없는 JVM은 `java.util.List<java.lang.String?> (Kotlin reflection is not available)`이었어요. 글자를 비교하는 데 쓰지 않아요.

## 7. 다른 개념과의 관계

- **[[17-02_inline_함수|`inline` 함수]]**: 몸을 복사하는 원리와 비용을 자세히 봐요.
- **[[22-03_리플렉션_기초|리플렉션]]**: `KClass`와 `KType`으로 더 할 수 있는 일이에요.
- **[[18-05_컬렉션_필터링|`filterIsInstance`]]**: 표준 라이브러리의 대표적인 `reified` 함수예요.

```kotlin title="Reified.kt" snippet="_examples/core/src/commonMain/kotlin/core/generics/Reified.kt#standard"
fun standardExamples(): List<Any> {
    val mixed: List<Any> = listOf(1, "가", 2, "나")
    val words: List<String> = mixed.filterIsInstance<String>()
    val array: Array<String> = words.toTypedArray()
    return listOf(words, array.size)
}
```

## 8. 실전 판단 기준과 대안

**큰 함수에는 얇은 껍데기로 써요.** 진짜 일은 `KClass`를 받는 보통 함수가 하고, `reified` 함수는 부르기 편하게만 해요.

```kotlin title="Reified.kt" snippet="_examples/core/src/commonMain/kotlin/core/generics/Reified.kt#thin-wrapper"
class Registry {
    private val makers = mutableMapOf<KClass<*>, () -> Any>()

    fun <T : Any> register(type: KClass<T>, maker: () -> T) {
        makers[type] = maker
    }

    @Suppress("UNCHECKED_CAST")
    fun <T : Any> create(type: KClass<T>): T? = makers[type]?.invoke() as T?
}

inline fun <reified T : Any> Registry.register(noinline maker: () -> T): Unit = register(T::class, maker)

inline fun <reified T : Any> Registry.create(): T? = create(T::class)

fun registryExample(): List<String?> {
    val registry = Registry()
    registry.register { Cat("나비") }
    return listOf(registry.create<Cat>()?.name, registry.create<Dog>()?.name)
}
```

`registry.create<Cat>()`처럼 부르고, 복사되는 것은 한 줄뿐이에요. 자바에서도 `KClass`를 받는 쪽을 부를 수 있어요.

| 상황 | 선택 |
|---|---|
| 타입으로 거르기, 찾기, 이름 얻기 | `reified` |
| 함수 몸이 큼 | `KClass`를 받는 함수 + `reified` 껍데기 |
| 타입마다 다른 객체를 만들어야 함 | 만드는 람다를 인자로 받기 |
| 자바에서 불러야 함 | `KClass`나 `Class`를 받는 함수 |

## 9. 흔한 오해와 실패 사례

**오해 1 — "`reified`는 리플렉션이라 느리다."** `is T`는 평범한 `is String`이 돼요. 느려질 까닭이 없어요.

**오해 2 — "`reified`를 붙이면 소거가 사라진다."** 6절처럼 겉의 타입만이에요.

> [!warning] ⚠️ 함정
> **추론에 맡긴 `reified` 함수는 조용히 다른 타입이 되기도 해요.** `val x = firstOf(mixed)`는 단서가 없어 오류가 나지만, `val x: Any? = firstOf(mixed)`는 `T`가 `Any`로 추론돼 무엇이든 첫째를 돌려줘요. "글자를 찾는다"는 뜻이 코드에 없으니까요. `reified` 함수는 `firstOf<String>(mixed)`처럼 타입을 적는 편이 읽기에도 좋아요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 부르는 자리마다 몸이 복사돼 프로그램이 커져요. 짧게 유지해요.
- **안전성**: `reified`로 확인한 `List<String>`은 확인된 것이 아니에요. 원소까지 봐야 해요.
- **유지보수**: 공개한 `inline` 함수의 몸은 쓰는 쪽의 코드에 박혀요. 고쳐도 다시 컴파일하기 전에는 옛 몸이 돌아요. 껍데기를 얇게 두는 까닭이 하나 더 있는 셈이에요.

## 11. 확인 문제

1. `inline fun <reified T> List<Any>.has(): Boolean`의 몸을 써 보세요.
2. `class Box<reified T>`는 될까요?
3. `mixed.filterIsInstance<List<Int>>()`의 결과를 믿고 합을 구하면 어떤 위험이 있을까요?

> [!example]- 🧩 정답과 해설
> 1. `any { it is T }`예요.
> 2. 안 돼요. 클래스는 부르는 자리에 복사되지 않아요. 만들 때 `KClass`를 받아 프로퍼티로 기억해요.
> 3. 글자 목록도 걸러지지 않고 들어와요. JVM에서는 합을 구하다가 `ClassCastException`이 나요.

## 12. 핵심 정리

`reified`는 `inline` 함수의 타입 매개변수에 붙여, 함수 안에서 `is T`와 `T::class`를 쓸 수 있게 해요. 함수의 몸이 부르는 자리에 복사되면서 `T`에 진짜 타입이 적히기 때문이에요. 그래서 `inline`이 아닌 함수나 클래스에는 못 붙이고, `T()`로 만들지도 못해요. `List<String>`의 `String`처럼 안쪽 타입 인자는 여전히 확인되지 않아요. 몸이 크면 `KClass`를 받는 함수를 두고 `reified`는 얇은 껍데기로 써요.

## 이 개념이 쓰이는 코틀린 노트

- [[17-02_inline_함수]] — 몸을 복사하는 원리
- [[18-05_컬렉션_필터링]] — `filterIsInstance`
- [[22-03_리플렉션_기초]] — `KClass`로 할 수 있는 일
