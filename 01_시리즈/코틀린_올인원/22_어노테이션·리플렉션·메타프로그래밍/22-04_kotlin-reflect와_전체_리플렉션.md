---
id: "22-04"
title: kotlin-reflect와 전체 리플렉션
part: "[[22-00_어노테이션·리플렉션·메타프로그래밍_지도]]"
type: concept
level: 2
scope: platform
platforms: [jvm]
stability: stable
prereq:
  - "[[22-01_어노테이션_기초]]"
  - "[[22-03_리플렉션_기초]]"
related:
  - "[[22-06_메타프로그래밍_지도]]"
  - "[[22-07_코틀린_메타데이터(심화)]]"
  - "[[40-03_코틀린_구성_요소와_JVM_표현]]"
aliases: [kotlin-reflect, 전체 리플렉션, memberProperties, primaryConstructor, callBy, isAccessible, KParameter, createInstance]
examples:
  - _examples/metaprogramming/src/main/kotlin/meta/reflect/FullReflection.kt
  - _examples/metaprogramming/src/test/kotlin/meta/MetaTest.kt
sources:
  - kotlin-docs:reflection
  - kotlin-docs:js-reflection
  - kotlin-api:kotlin.reflect.KClass
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/meta]
---

# 22-04. kotlin-reflect와 전체 리플렉션 — 처음 보는 클래스를 다루는 법

> **한 줄 요약**: `kotlin-reflect`를 더하면 **미리 모르는 클래스**의 칸을 훑고 객체까지 만들 수 있어요. 대신 JVM에서만 되고, 실수는 실행 중에야 드러나요.

![[22-04_from-map.svg]]

- `call`은 순서대로, `callBy`는 **이름표로** 인자를 건네요.
- 의존성이 없으면 컴파일은 되고 **실행 중에** 터져요.
- 앱에서 직접 쓰기보다 **라이브러리 속**에서 만나요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[22-03_리플렉션_기초|리플렉션 기초]]로 이미 아는 클래스를 카드로 다뤘어요.
> **이 노트**는 코드를 쓸 때 몰랐던 클래스를 훑고, 만들고, 붙은 스티커를 읽어요.
> **다음**은 컴파일러에게 사실을 알려 주는 [[22-05_계약(contracts)|계약]]이에요.
>
> 이 노트의 목표
> 1. 맵 하나로 아무 클래스의 객체나 만드는 함수를 읽을 수 있어요.
> 2. 어노테이션을 읽어 값을 검사할 수 있어요.
> 3. 리플렉션을 쓰지 말아야 할 때를 말할 수 있어요.
>
> 읽는 시간 약 20분 · 회독 레벨 2

## 1. 왜 필요할까

서버가 이런 데이터를 보내요. 이름이 `menu`인 값은 `라떼`, `count`는 `2`예요. 이걸로 `Order("라떼", 2)`를 만들고 싶어요.

`Order` 하나라면 손으로 적어요. 그런데 JSON 라이브러리는 **우리 클래스를 본 적이 없어요.** 라이브러리가 먼저 만들어졌고, `Order`는 우리가 나중에 만들었으니까요. 그래도 객체를 만들어 줘야 해요.

이럴 때 실행 중에 물어요. "너는 어떤 칸이 있니? 무엇이 꼭 필요하니?"

**코드: 물어볼 클래스예요.**

```kotlin title="FullReflection.kt" snippet="_examples/metaprogramming/src/main/kotlin/meta/reflect/FullReflection.kt#order"
data class Order(val menu: String, val count: Int = 1, val memo: String? = null)
```

## 2. 직관

새 가구를 샀어요. 처음 보는 모양이지만 조립 설명서가 들어 있어요. 부품 목록을 읽고, 가진 부품과 짝을 맞추고, 순서대로 끼우면 돼요.

`kotlin-reflect`가 그 설명서예요. 어떤 클래스든 부품 목록(`parameters`)과 끼우는 방법(`callBy`)이 있어요.

> [!tip] 🧩 비유가 깨지는 지점
> 가구는 부품이 안 맞으면 끼우기 전에 알아요. 리플렉션은 **끼워 본 뒤에** 알아요. 컴파일러가 미리 봐 주지 않아요.

## 3. 정확한 정의

카드에 물어볼 수 있는 것이 두 단계로 나뉘어요.

![[22-04_jar.svg]]

자세한 쪽은 따로 받는 라이브러리예요. 쓰지 않는 앱이 무거워지지 않게 떼어 놓은 거예요.

**코드: Gradle에 한 줄을 더해요.**

```kotlin fragment
dependencies {
    implementation(kotlin("reflect"))
}
```

> [!info] 🖥️ 플랫폼: JVM — [공식 문서 · 리플렉션](https://kotlinlang.org/docs/reflection.html)
> JVM에서는 전체 리플렉션에 필요한 실행 부품이 `kotlin-reflect.jar`로 따로 나와요. 리플렉션을 쓰지 않는 앱의 실행 클래스패스를 작게 하려는 거예요.

| 플랫폼 | 되는 것 |
|---|---|
| JVM + `kotlin-reflect` | 이 노트의 전부 |
| JVM, 표준 라이브러리만 | `simpleName`, `isInstance`, `Book::title`의 값 읽기, 자바 리플렉션 |
| JS | `simpleName`, `isInstance`, `cast`, `typeOf`, 인자 없는 생성자의 `createInstance` |
| Wasm, Native | 공통 표준 라이브러리에 있는 `KClass`, `KType`, 참조 |

## 4. 가장 작은 예제

생성자의 부품 목록을 읽어요.

**코드: 매개변수마다 이름, 타입, 생략해도 되는지를 물어요.**

```kotlin title="FullReflection.kt" snippet="_examples/metaprogramming/src/main/kotlin/meta/reflect/FullReflection.kt#describe"
fun describe(type: KClass<*>): List<String> =
    type.primaryConstructor!!.parameters.map { parameter ->
        val optional = if (parameter.isOptional) " (안 줘도 돼요)" else ""
        "${parameter.name}: ${parameter.type}$optional"
    }
```

**결과: `describe(Order::class)`예요.**

```text fragment
menu: kotlin.String
count: kotlin.Int (안 줘도 돼요)
memo: kotlin.String? (안 줘도 돼요)
```

기본값이 있는지(`isOptional`), 물음표가 붙었는지까지 알아요. 자바의 리플렉션으로는 알 수 없는 것들이에요.

## 5. 실행 과정 따라가기

이제 맵으로 객체를 만들어요.

**코드: 아무 클래스나 맵으로 만들어요.**

```kotlin title="FullReflection.kt" snippet="_examples/metaprogramming/src/main/kotlin/meta/reflect/FullReflection.kt#from-map"
fun <T : Any> fromMap(type: KClass<T>, values: Map<String, Any?>): T {
    val constructor = requireNotNull(type.primaryConstructor) { "${type.simpleName}에는 주 생성자가 없어요" }
    val arguments = constructor.parameters.filter { it.name in values }.associateWith { values[it.name] }
    val missing = constructor.parameters.filter { it !in arguments && !it.isOptional }.map { it.name }
    require(missing.isEmpty()) { "${type.simpleName}을 만들려면 $missing 값이 필요해요" }
    return constructor.callBy(arguments)
}
```

`fromMap(Order::class, mapOf("menu" to "라떼"))`을 따라가요.

1. 주 생성자를 찾아요. 없는 클래스면 여기서 멈춰요.
2. 부품 목록에서 맵에 있는 이름만 골라 짝을 지어요. `menu`와 `"라떼"`예요.
3. 짝이 없으면서 생략할 수도 없는 것을 찾아요. 없으니 지나가요.
4. `callBy`가 생성자를 불러요. 안 건넨 `count`와 `memo`에는 **기본값**이 들어가요.
5. `Order(menu=라떼, count=1, memo=null)`이 나와요.

`callBy` 대신 `call("라떼")`를 부르면 "3개가 필요한데 1개를 받았다"며 실패해요. `call`은 기본값을 몰라요.

> [!note]- ⚙️ 구현 세부 · Kotlin 2.5.0 — [공식 문서 · 리플렉션](https://kotlinlang.org/docs/reflection.html)
> 맵에 `"memo" to null`이 **있는 것**과 `memo`가 **없는 것**은 달라요. 있으면 `null`을 건네고, 없으면 기본값을 써요. 위 코드가 `values[이름] != null`이 아니라 `in`으로 확인하는 까닭이에요.

## 6. 내부에서는

`isOptional`이나 물음표 정보는 바이트코드에 그대로 있지 않아요. 컴파일러가 클래스마다 붙여 둔 [[22-07_코틀린_메타데이터(심화)|`@Metadata`]]를 `kotlin-reflect`가 풀어 읽어요.

그래서 **처음 한 번이 느려요.**

![[22-04_first.svg]]

이 컴퓨터에서 프로퍼티 목록을 처음 물었을 때 약 0.2초, 같은 것을 다시 물었을 때는 1만분의 1초도 안 걸렸어요. 한 번 재 본 값이라 크기만 참고해요.

private 칸도 읽을 수 있지만 먼저 문을 열어야 해요.

**코드: `isAccessible`로 문을 열어요.**

```kotlin title="FullReflection.kt" snippet="_examples/metaprogramming/src/main/kotlin/meta/reflect/FullReflection.kt#private"
class Safe(private val code: String)

fun peek(safe: Safe): Any? {
    val property = Safe::class.memberProperties.first { it.name == "code" }
    property.isAccessible = true
    return property.get(safe)
}
```

그 줄이 없으면 `IllegalCallableAccessException`이 나요. private으로 숨긴 까닭이 있으니, 테스트나 도구가 아니면 열지 않아요.

## 7. 다른 개념과의 관계

앞에서 약속한 대로 [[22-01_어노테이션_기초|스티커]]를 읽어 검사해요.

**코드: 스티커가 붙은 칸만 골라 글자 수를 재요.**

```kotlin title="FullReflection.kt" snippet="_examples/metaprogramming/src/main/kotlin/meta/reflect/FullReflection.kt#validate"
@Target(AnnotationTarget.PROPERTY)
annotation class MaxLength(val value: Int)

class SignUp(@MaxLength(8) val nickname: String, @MaxLength(40) val bio: String)

fun problems(input: Any): List<String> = input::class.memberProperties.mapNotNull { property ->
    val limit = property.findAnnotation<MaxLength>() ?: return@mapNotNull null
    val text = property.getter.call(input) as String
    if (text.length > limit.value) "${property.name}은 ${limit.value}자까지예요. 지금은 ${text.length}자예요" else null
}
```

`problems(...)`는 어떤 클래스의 객체를 줘도 돼요. 칸이 늘어도 이 함수는 그대로예요. 검증 라이브러리들이 이런 모양이에요.

- **[[14-07_위임_프로퍼티|위임 프로퍼티]]**: `Settings::theme.apply { isAccessible = true }.getDelegate(settings)`로 위임 객체를 꺼낼 수 있어요.
- **[[40-03_코틀린_구성_요소와_JVM_표현|JVM 표현]]**: `property.javaGetter`, `property.javaField`로 자바 쪽 카드를 얻어요.

## 8. 실전 판단 기준과 대안

| 상황 | 알맞은 것 |
|---|---|
| 클래스가 몇 개뿐이에요 | 손으로 적은 함수 |
| JSON으로 바꾸고 싶어요 | `kotlinx.serialization` 같은 라이브러리 |
| 여러 플랫폼에서 돌아야 해요 | [[22-06_메타프로그래밍_지도\|컴파일할 때 만드는 방법]] |
| JVM에서만 돌고, 어떤 클래스가 올지 몰라요 | 전체 리플렉션 |

직접 쓰게 되면 **한 함수에 가둬요.** `fromMap`처럼 들어오고 나가는 곳의 타입을 또렷하게 두면, 바깥 코드는 리플렉션을 몰라도 돼요.

## 9. 흔한 오해와 실패 사례

실수는 이렇게 모여 있어요.

![[22-04_late.svg]]

**코드: 앞의 둘은 컴파일돼요. 마지막 줄만 컴파일러가 막아요.**

```kotlin fragment
constructor.call("라떼")                                          // 3개 가운데 1개만 줬어요
fromMap(Order::class, mapOf("menu" to "라떼", "count" to "둘"))   // 숫자 자리에 글자예요
Order("라떼", "둘")                                               // ❌ 컴파일 오류
```

**오해 1 — "컴파일되면 `kotlin-reflect`가 있는 것이다."** `User::class.members`는 의존성이 없어도 컴파일돼요. 실행하면 이런 오류가 나요.

**결과: 라이브러리 없이 `members`를 읽었어요.**

```text fragment
KotlinReflectionNotSupportedError: Kotlin reflection implementation is not found at runtime.
Make sure you have kotlin-reflect.jar in the classpath
```

**오해 2 — "`memberProperties`는 적은 순서대로 나온다."** 순서는 약속되어 있지 않아요. 순서가 필요하면 주 생성자의 `parameters`를 써요. 이쪽은 적은 순서예요.

> [!warning] ⚠️ 함정: 코드를 줄이는 도구가 이름을 바꿨어요
> 안드로이드의 R8은 쓰이지 않는 것처럼 보이는 클래스와 이름을 지우거나 바꿔요. 리플렉션은 글자로 찾으니 도구 눈에는 "안 쓰는 코드"예요. 개발할 때는 되다가 출시한 앱에서만 터져요. 지키라는 규칙을 적거나, 리플렉션을 쓰지 않는 방법으로 바꿔요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 카드를 얻는 일이 비싸고, 얻은 카드로 부르는 일은 그보다 싸요. 카드를 찾아 두고 다시 써요. 자주 부르는 안쪽 반복문에는 넣지 않아요.
- **안전성**: 바깥에서 온 글자로 클래스나 함수를 고르게 하지 않아요. 보낸 사람이 우리 프로그램의 아무 클래스나 만들 수 있게 돼요. 허락한 목록에서만 골라요.
- **유지보수**: 이름을 바꿔도 컴파일러가 안 알려 줘요. 리플렉션을 쓰는 함수마다 테스트를 둬요.

## 11. 확인 문제

1. `fromMap(Order::class, mapOf("count" to 2))`는 어떻게 될까요?
2. `mapOf("menu" to "라떼", "count" to "둘")`은 어느 줄에서 실패할까요?
3. `problems`에서 `property.findAnnotation`이 `null`이면 왜 바로 건너뛸까요?

> [!example]- 🧩 정답과 해설
> 1. `menu`에는 기본값이 없어요. `require`가 "Order을 만들려면 [menu] 값이 필요해요"라며 `IllegalArgumentException`을 던져요.
> 2. 마지막의 `callBy`예요. 이름은 맞으니 짝짓기는 통과하고, 생성자를 부를 때 `Int` 자리에 글자가 들어가서 실패해요.
> 3. 스티커가 없는 칸은 검사할 규칙이 없어요. 글자가 아닌 칸일 수도 있으니 `as String`까지 가지 않게 해요.

## 12. 핵심 정리

`kotlin-reflect`를 더하면 JVM에서 처음 보는 클래스의 생성자와 프로퍼티를 훑고 부를 수 있어요. `primaryConstructor`의 `parameters`로 필요한 것을 알아내고, `callBy`로 이름을 맞춰 객체를 만들어요. 어노테이션을 읽어 규칙을 적용할 수도 있어요. 실수가 실행 중에 드러나고 처음 한 번이 느리니, 한 함수에 가두고 테스트해요.

## 이 개념이 쓰이는 코틀린 노트

- [[22-06_메타프로그래밍_지도]] — 리플렉션 말고 다른 길
- [[22-07_코틀린_메타데이터(심화)]] — 설명서가 적힌 곳
- [[14-10_위임_프로퍼티의_JVM_컴파일(심화)]] — 위임 객체를 꺼내는 자리
