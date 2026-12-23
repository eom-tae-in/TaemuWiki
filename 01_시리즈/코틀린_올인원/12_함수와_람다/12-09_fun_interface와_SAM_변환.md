---
id: "12-09"
title: fun interface와 SAM 변환
part: "[[12-00_함수와_람다_지도]]"
type: concept
level: 3
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[12-04_함수_타입]]"
  - "[[12-08_고차_함수]]"
related:
  - "[[13-05_인터페이스와_기본_구현]]"
  - "[[10-07_타입_별칭(typealias)]]"
  - "[[40-04_코틀린에서_자바_호출하기]]"
aliases: [fun interface, 함수형 인터페이스, functional interface, SAM 변환, SAM conversion, 단일 추상 메서드, Runnable, Comparator]
examples:
  - _examples/core/src/commonMain/kotlin/core/functions/FunInterfaces.kt
  - _examples/core/src/jvmMain/kotlin/core/functions/JavaSam.kt
  - _examples/core/src/compileErrors/kotlin/core/functions/FunInterfaceRules.kt
sources:
  - kotlin-docs:fun-interfaces
  - kotlin-docs:java-interop
checked_kotlin: "2.4.21"
checked_on: 2026-12-23
status: review
tags: [kotlin/functions]
---

# 12-09. fun interface와 SAM 변환 — 이름이 있는 함수 계약

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[12-04_함수_타입|함수 타입]]과 [[12-08_고차_함수|고차 함수]]로 할 일을 주고받았어요.
> **이 노트**는 함수 하나짜리 인터페이스에 이름을 붙이고, 그 자리에 람다를 바로 넘기는 **`fun interface`** 와 **SAM 변환**이에요.
> **다음**은 이 파트를 모아 보는 [[12-99_함수와_람다_복습|함수와 람다 복습]]이에요. 바이트코드가 궁금하면 [[12-10_람다와_클로저의_JVM_컴파일(심화)|JVM 컴파일]]로 가요.
>
> 이 노트의 목표
> 1. `fun interface`를 선언하고 람다로 만들 수 있어요.
> 2. 함수 타입, `typealias`, `fun interface` 중 하나를 고를 수 있어요.
> 3. 자바 인터페이스 자리에 람다가 들어가는 이유를 설명할 수 있어요.
>
> 읽는 시간 약 20분 · 회독 레벨 3

## 1. 왜 필요할까

`fun canJoin(name: String, email: String, nameRule: (String) -> Boolean, emailRule: (String) -> Boolean)`을 만들었어요. 두 규칙은 타입이 똑같아서, 순서를 바꿔 넘겨도 컴파일러가 모르고 지나가요. 규칙에 **이름**이 있다면 막아 줄 수 있어요. 그렇다고 인터페이스를 만들면 쓸 때마다 `object : NameRule { override fun … }`을 적어야 해요. 이름도 있고 람다처럼 가볍기도 하면 좋겠어요.

## 2. 직관

함수 타입 `(String) -> Boolean`은 **규격만 적힌 콘센트**예요. 규격이 맞으면 아무거나 꽂혀요. `fun interface`는 규격에 **"이름 검사용"이라는 이름표**까지 붙인 콘센트예요. 플러그를 새로 만드는 대신, 람다를 주면 이름표를 붙여 꽂아 줘요. 이 "이름표 붙이기"가 SAM 변환이에요.

## 3. 정확한 정의

- **`fun interface`(함수형 인터페이스)**: 추상 함수가 **딱 하나**인 인터페이스예요. 본문이 있는 함수는 더 있어도 돼요.
- **SAM(Single Abstract Method) 변환**: 그 추상 함수와 모양이 맞는 람다나 함수 참조를, 인터페이스를 구현한 객체로 바꿔 주는 일이에요.
- 만드는 방법은 둘이에요. `PriceRule { it / 2 }`처럼 이름을 적거나, 인자 자리에 람다를 넘기면 저절로 바뀌어요.

> [!quote] 📜 명세 — [공식 문서 · 함수형 인터페이스](https://kotlinlang.org/docs/fun-interfaces.html)
> 추상 멤버 함수가 하나뿐인 인터페이스를 함수형 인터페이스라고 해요. 추상이 아닌 멤버 함수는 여럿 가질 수 있어요. 객체 식은 실행될 때마다 새 인스턴스를 만들지만, SAM 변환은 새로 만들 수도 있고 있던 것을 다시 쓸 수도 있어요.

> [!tip] 🧩 비유가 깨지는 지점
> 이름표가 다른 콘센트에는 규격이 같아도 꽂을 수 없어요. 이미 만들어진 `IsValidEmail` **객체**는 `IsValidName` 자리에 못 들어가요. 하지만 이름표가 없는 **람다**는 어느 쪽에나 들어가요. 이름이 지켜 주는 것은 객체이지 람다가 아니에요.

## 4. 가장 작은 예제

```kotlin title="FunInterfaces.kt" snippet="_examples/core/src/commonMain/kotlin/core/functions/FunInterfaces.kt#fun-interface"
fun interface PriceRule {
    fun apply(price: Int): Int

    fun preview(price: Int): String = "$price → ${apply(price)}"      // 본문이 있는 함수는 더 있어도 된다
}

val halfPrice = PriceRule { it / 2 }                                  // SAM 변환
```

`halfPrice.preview(10_000)`은 `10000 → 5000`이에요. `apply`는 람다가 채웠고, `preview`는 인터페이스가 처음부터 갖고 있었어요. 함수 타입으로는 이렇게 딸린 함수를 줄 수 없어요.

## 5. 실행 과정 따라가기

**① 넘기는 방법 셋이에요.**

```kotlin title="FunInterfaces.kt" snippet="_examples/core/src/commonMain/kotlin/core/functions/FunInterfaces.kt#three-ways"
fun charge(price: Int, rule: PriceRule): Int = rule.apply(price)

fun addThousand(price: Int): Int = price + 1_000

fun threeWays(): List<Int> = listOf(
    charge(10_000, object : PriceRule {
        override fun apply(price: Int): Int = price - 500
    }),
    charge(10_000) { it - 500 },                                      // 인자 자리에서 저절로 변환
    charge(10_000, ::addThousand),                                    // 함수 참조도 된다
)
```

`[9500, 9500, 11000]`이에요. 첫째와 둘째는 같은 일을 해요. `charge`가 `PriceRule`을 원하니 컴파일러가 람다를 바꿔 넣었어요. `val rule: (Int) -> Int`처럼 함수 타입 변수에 담긴 값도 똑같이 바꿔 넣어 줘요.

**② 이름이 다르면 섞이지 않아요.**

```kotlin title="FunInterfaces.kt" snippet="_examples/core/src/commonMain/kotlin/core/functions/FunInterfaces.kt#distinct-types"
fun interface IsValidName { fun check(text: String): Boolean }
fun interface IsValidEmail { fun check(text: String): Boolean }

fun canJoin(name: String, email: String, nameRule: IsValidName, emailRule: IsValidEmail): Boolean =
    nameRule.check(name) && emailRule.check(email)
```

**③ 규칙을 어기면 이렇게 돼요.**

```kotlin title="FunInterfaceRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/functions/FunInterfaceRules.kt#fun-interface-rules"
interface OrdinaryRule { fun apply(price: Int): Int }

fun interface TwoJobs { // ❌ 컴파일 오류(FUN_INTERFACE_WRONG_COUNT_OF_ABSTRACT_MEMBERS)
    fun open()
    fun close()
}

fun interface IsValidName { fun check(text: String): Boolean }
fun interface IsValidEmail { fun check(text: String): Boolean }

fun useRule(rule: OrdinaryRule) {}
fun useName(rule: IsValidName) {}

fun funInterfaceRules(emailRule: IsValidEmail) {
    useRule { price: Int -> price / 2 } // ❌ 컴파일 오류(ARGUMENT_TYPE_MISMATCH)
    useName(emailRule) // ❌ 컴파일 오류(ARGUMENT_TYPE_MISMATCH)
}
```

| 자리 | 이유 |
|---|---|
| `TwoJobs` | 추상 함수가 둘이라 람다가 어느 쪽인지 정할 수 없어요 |
| `useRule { … }` | `fun`이 없는 **코틀린** 인터페이스에는 람다를 넘길 수 없어요 |
| `useName(emailRule)` | 모양이 같아도 이름이 다른 타입이에요 |

## 6. 내부에서는

**자바의 함수 하나짜리 인터페이스는 `fun`이 없어도 돼요.** 자바에는 `fun interface`라는 말이 없으니, 코틀린은 추상 메서드가 하나인 자바 인터페이스를 모두 SAM 변환의 대상으로 봐요.

> [!note] 🖥️ JVM에서는 — [공식 문서 · 자바의 SAM 변환](https://kotlinlang.org/docs/java-interop.html#sam-conversions)
> ```kotlin title="JavaSam.kt" snippet="_examples/core/src/jvmMain/kotlin/core/functions/JavaSam.kt#java-sam"
> fun javaSam(): List<Any> {
>     val log = mutableListOf<String>()
>     val task = Runnable { log += "실행" }                 // 자바 인터페이스도 람다로 만든다
>     task.run()
>
>     val byLength = Comparator<String> { a, b -> a.length - b.length }
>     val sorted = listOf("코틀린", "고", "자바").sortedWith(byLength)
>
>     val pool = Executors.newSingleThreadExecutor()
>     val answer = pool.submit(Callable { 6 * 7 }).get()    // 어느 인터페이스인지 이름을 적어 고른다
>     pool.shutdown()
>     return listOf(log.single(), sorted, answer)
> }
> ```
>
> `submit`은 `Runnable`을 받는 것과 `Callable`을 받는 것 두 가지가 있어요. `Callable { 6 * 7 }`처럼 **이름을 적으면** 어느 쪽인지 분명해져요.

**같은 글자의 람다라도 같은 객체가 아니에요.** 등록한 것을 풀 때 문제가 돼요.

```kotlin title="FunInterfaces.kt" snippet="_examples/core/src/commonMain/kotlin/core/functions/FunInterfaces.kt#listener-identity"
fun interface Listener {
    fun onEvent(name: String)
}

class EventSource {
    private val listeners = mutableListOf<Listener>()
    fun add(listener: Listener) { listeners += listener }
    fun remove(listener: Listener): Boolean = listeners.remove(listener)
}

fun removeByLambda(): List<Boolean> {
    val source = EventSource()
    var count = 0
    source.add { count += 1 }
    val sameCode = source.remove { count += 1 }                       // 같은 글자, 다른 객체

    val kept = Listener { count += 1 }                                // 이름을 붙여 갖고 있으면
    source.add(kept)
    return listOf(sameCode, source.remove(kept))                      // 뺄 수 있다
}
```

결과는 `[false, true]`예요. 첫 번째 `remove`는 글자만 같은 **다른** 람다를 넘겨서 아무것도 빼지 못했어요. 이름을 붙여 갖고 있던 `kept`는 뺄 수 있었어요.

## 7. 다른 개념과의 관계

- **[[12-04_함수_타입|함수 타입]]**: 이름 없는 계약이에요. 대부분은 이것으로 충분해요.
- **[[10-07_타입_별칭(typealias)|`typealias`]]**: 이름만 붙일 뿐 새 타입이 아니에요. 섞이는 것을 막지 못해요.
- **[[13-05_인터페이스와_기본_구현|인터페이스]]**: 함수가 둘 이상 필요해지면 `fun`을 떼고 평범한 인터페이스로 키워요.

## 8. 실전 판단 기준과 대안

| | 함수 타입 | `typealias` | `fun interface` |
|---|---|---|---|
| 새 타입인가 | 아니요 | 아니요 | 네 |
| 모양이 같은 다른 것과 섞이나 | 섞여요 | 섞여요 | 막아요(객체일 때) |
| 딸린 함수를 가질 수 있나 | 아니요 | 아니요 | 네 |
| 다른 인터페이스를 이어받나 | 아니요 | 아니요 | 네 |
| 자바에서 쓰기 | `Function1`로 보여요 | `Function1`로 보여요 | 자연스러워요 |

- 받아서 바로 부르고 끝이면 **함수 타입**이에요.
- 긴 함수 타입이 되풀이될 뿐이면 **`typealias`** 예요.
- 계약의 이름이 중요하거나, 딸린 함수가 필요하거나, 자바 코드가 함께 쓰면 **`fun interface`** 예요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "`fun interface`를 쓰면 잘못된 람다를 막아 준다."** 막는 것은 다른 이름의 객체예요. `canJoin(이름, 메일, { "@" in it }, { it.isNotBlank() })`처럼 람다의 **내용**을 바꿔 넣은 것은 컴파일돼요. 매개변수 이름을 붙여 넘기는 것이 함께 필요해요.

**오해 2 — "인터페이스에 함수가 하나면 모두 `fun`을 붙인다."** 나중에 함수가 늘 것 같으면 붙이지 않아요. 붙인 뒤에 추상 함수를 하나 더하면, 람다로 쓰던 곳이 모두 깨져요.

> [!warning] ⚠️ 함정
> **SAM 변환이 만든 객체의 정체성에 기대지 않아요.** 바깥 변수를 쓰지 않는 람다는 같은 객체를 다시 쓰기도 하고, 쓰는 람다는 부를 때마다 새로 만들기도 해요. `===`로 비교하거나 `Set`에 넣어 "등록한 횟수"를 세는 코드는 어긋날 수 있어요. 부를 때마다 다른 객체가 필요하면 `object : Listener { … }`를, 나중에 풀어야 하면 변수에 담아 둔 하나를 써요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 함수 타입과 큰 차이가 없어요. 다만 `inline` 함수의 람다처럼 펼쳐지지는 않아요.
- **안전성**: 자바 API에 넘긴 람다는 다른 스레드에서 불릴 수 있어요. 바깥 `var`를 바꾸는 람다라면 [[04-05_공유_상태와_경쟁_조건|경쟁 조건]]을 떠올려요.
- **유지보수**: 공개 라이브러리에서 매개변수를 함수 타입에서 `fun interface`로 바꾸면, 람다나 함수 타입 변수를 넘기던 소스 코드는 그대로 컴파일돼요. 그러나 이미 컴파일된 코드에게는 다른 함수라서 다시 빌드해야 해요. 처음에 정하는 편이 좋아요.

## 11. 확인 문제

1. `fun interface Parser { fun parse(text: String): Int; fun name(): String }`이 안 되는 이유와 고치는 방법은 무엇일까요?
2. `source.add { … }`로 등록한 리스너를 나중에 풀고 싶다면 어떻게 등록해야 할까요?
3. 정렬 기준 하나를 받아 바로 쓰는 `fun <T> smallest(items: List<T>, by: (T) -> Int)`를 `fun interface`로 바꿀 필요가 있을까요?

> [!example]- 🧩 정답과 해설
> 1. 추상 함수가 둘이에요. `name()`에 본문을 주거나(`fun name(): String = "이름 없음"`), `fun`을 떼고 평범한 인터페이스로 만들어요.
> 2. `val listener = Listener { … }`처럼 이름을 붙여 담아 두고, `add(listener)`와 `remove(listener)`에 같은 것을 넘겨요.
> 3. 없어요. 바로 부르고 끝나며 매개변수 이름 `by`가 뜻을 알려 줘요. 함수 타입이면 `inline`의 이득도 볼 수 있어요.

## 12. 핵심 정리

`fun interface`는 추상 함수가 하나뿐인 인터페이스이고, 그 자리에 람다나 함수 참조를 넘기면 SAM 변환으로 객체가 돼요. 이름 있는 새 타입이라서 모양이 같은 다른 계약의 객체와 섞이지 않고, 딸린 함수도 가질 수 있어요. 자바의 함수 하나짜리 인터페이스에는 저절로 되고, 코틀린 인터페이스에는 `fun`을 적어야 돼요. 변환으로 만든 객체는 다시 쓰일 수도, 새로 만들어질 수도 있으니 풀어야 할 리스너는 변수에 담아 둬요. 바로 부르고 끝나는 일이라면 함수 타입이 더 간단해요.

## 이 개념이 쓰이는 코틀린 노트

- [[13-05_인터페이스와_기본_구현]] — 함수가 여럿인 계약
- [[18-07_정렬과_원소_조회]] — `Comparator`를 람다로 만들기
- [[40-04_코틀린에서_자바_호출하기]] — 자바 API에 람다 넘기기
