---
id: "49-04"
title: power-assert 플러그인
part: "[[49-00_테스트_지도]]"
type: concept
level: 2
scope: platform
platforms: [common]
stability: experimental
prereq:
  - "[[49-02_kotlin.test와_어설션]]"
  - "[[48-04_공식_컴파일러_플러그인]]"
related:
  - "[[49-03_JVM에서_JUnit_사용하기]]"
  - "[[48-05_컴파일러_플러그인_만들기]]"
  - "[[22-01_어노테이션_기초]]"
aliases: [파워 어서트, "@PowerAssert", 소프트 어설션, 어설션 메시지]
examples:
  - _examples/testing-lab/power/build.gradle.kts
  - _examples/testing-lab/power/src/main/kotlin/cafe/Order.kt
  - _examples/testing-lab/power/src/test/kotlin/cafe/Findings.kt
  - _examples/testing-lab/power/src/test/kotlin/cafe/PowerAssertTest.kt
sources:
  - kotlin-docs:power-assert
  - kotlin-docs:components-stability
  - kotlin-api:kotlin-test
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/testing]
---

# 49-04. power-assert 플러그인 — 실패한 식이 스스로 설명해요

> **한 줄 요약**: power-assert는 실패한 식을 조각내 **조각마다 값을 달아 주는** 컴파일러 플러그인이에요. 테스트 코드는 그대로 두고 빌드 파일만 고쳐요.

![[49-04_what.svg]]

- 기본으로는 `assert`만 바꿔요. `assertTrue` 같은 것은 이름을 적어 줘야 해요.
- 식을 **변수로 빼지 말고 그 자리에** 적어요. 빼면 볼 것이 없어요.
- 아직 실험적이에요. 테스트에만 켜요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[48-04_공식_컴파일러_플러그인|공식 플러그인]] 목록에서 이름만 봤어요.
> **이 노트**는 켜고, 어떤 함수에 붙일지 고르고, 우리 함수에도 붙여요.
> **다음**은 바깥세상을 바꿔 끼우는 [[49-05_테스트_더블(페이크와_목)|페이크와 목]]이에요.
>
> 이 노트의 목표
> 1. 실패 메시지의 그림을 읽고 어디가 틀렸는지 짚을 수 있어요.
> 2. 붙일 함수를 고르고 설정할 수 있어요.
> 3. 실패를 모아 한 번에 보여 주는 함수를 만들 수 있어요.
>
> 읽는 시간 약 13분 · 회독 레벨 2

## 1. 왜 필요할까

밤에 돌린 테스트가 실패했어요. 남은 것은 한 줄이에요.

**결과: 무엇이 얼마였는지 알 수 없어요.**

```text fragment
Expected value to be true.
```

그래서 우리는 메시지를 손으로 적어요. `"합계가 만 원보다 커야 하는데 ${order.total}이에요"`처럼요. 확인할 식을 글로 한 번 더 쓰는 셈이에요. 식을 고치면 글도 고쳐야 하고, 대개 잊어요.

컴파일러는 그 식을 이미 알고 있어요. 그러니 대신 적게 해요.

## 2. 직관

수학 시험의 풀이 과정과 같아요. 답만 적힌 답안지는 "틀렸다"밖에 못 말해요. 풀이가 줄마다 있으면 어느 줄에서 어긋났는지 보여요.

power-assert는 식의 계산 중간값을 **풀이처럼** 적어 줘요.

> [!tip] 🧩 비유가 깨지는 지점
> 학생은 풀이를 적느라 시간을 더 써요. 플러그인은 맞은 문제의 풀이를 적지 않아요. 중간값을 들고만 있다가 **틀렸을 때만** 그려요.

## 3. 정확한 정의

**power-assert**는 정해 준 함수의 호출을 찾아, 인자로 넘긴 식의 중간값을 담은 메시지를 더하는 컴파일러 플러그인이에요.

> [!warning] 🧪 실험적 · power-assert 2.5.0 — [공식 문서 · Power-assert](https://kotlinlang.org/docs/power-assert.html)
> 설정의 이름과 메시지의 모양이 바뀔 수 있어요. 메시지의 글자를 통째로 비교하는 테스트는 쓰지 않는 편이 좋아요.

바꿀 수 있는 함수에는 조건이 있어요. **마지막 매개변수로 `String`이나 `() -> String`을 받아야 해요.** 거기에 메시지를 끼워 넣기 때문이에요. 자리가 없으면 컴파일할 때 `Unable to find overload of function`이라는 경고가 나와요.

## 4. 가장 작은 예제

**코드: 플러그인을 켜고 함수의 전체 이름을 적어요.**

```kotlin title="power/build.gradle.kts" snippet="_examples/testing-lab/power/build.gradle.kts#power"
plugins { kotlin("plugin.power-assert") }

@OptIn(ExperimentalKotlinGradlePluginApi::class)
powerAssert {
    functions = listOf(
        "kotlin.assert",
        "kotlin.test.assertTrue",
        "kotlin.test.assertEquals",
        "cafe.Findings.check",
    )
}
```

`kotlin("plugin.power-assert")`의 버전은 코틀린과 같아야 해요. 예제에서는 루트 빌드 파일에 한 번 적었어요.

**코드: 확인할 데이터예요.**

```kotlin title="Order.kt" snippet="_examples/testing-lab/power/src/main/kotlin/cafe/Order.kt#order"
data class Order(val guest: String, val prices: List<Int>) {
    val total: Int get() = prices.sum()
}
```

**결과: `assertTrue(order.total > 10_000)`이 실패하면 이렇게 나와요.**

```text title="실패 메시지"
assertTrue(order.total > 10_000)
           |     |     |
           |     9500  false
           Order(guest=다온, prices=[4500, 5000])
```

세로줄을 따라 읽어요. `order`는 이런 주문이고, `total`은 9500이고, 비교의 답은 `false`예요.

## 5. 실행 과정 따라가기

![[49-04_rewrite.svg]]

컴파일된 결과를 열어 보면 `assertTrue(식)`이 `assertTrue(식의 답) { 메시지 만들기 }`로 바뀌어 있어요. 메시지를 만드는 람다는 실패했을 때만 불려요.

조건을 `&&`로 이으면 어떻게 될까요?

**결과: 이름부터 틀리면 뒤의 합계에는 값이 없어요.**

```text title="실패 메시지"
assert(order.guest == "가람" && order.total > 10_000)
       |     |     |
       |     "다온"  false
       Order(guest=다온, prices=[4500, 5000])
```

![[49-04_short.svg]]

빈칸도 정보예요. 거기까지 가지도 못했다는 뜻이니까요.

## 6. 내부에서는

### 어디까지 바꿀지는 필터가 정해요

플러그인은 기본으로 **테스트를 컴파일할 때만** 일해요. 앱의 코드까지 바꾸려면 `compilationFilter`를 고쳐요.

**코드: 기본값은 `TESTS`예요.**

```kotlin fragment
powerAssert { compilationFilter = PowerAssertCompilationFilter.ALL }
```

오래된 글에는 소스셋 이름을 적는 `includedSourceSets`가 나와요. 지금은 쓰지 말라는 표시가 붙었어요.

### 우리 함수에도 붙일 수 있어요

실패를 만나면 바로 멈추지 않고, 모두 모았다가 한 번에 보여 주고 싶어요. **소프트 어설션**이라고 불러요.

**코드: 마지막에 메시지를 받는 함수를 만들어요.**

```kotlin title="Findings.kt" snippet="_examples/testing-lab/power/src/test/kotlin/cafe/Findings.kt#findings"
class Findings {
    val messages = mutableListOf<String>()

    fun check(passed: Boolean, message: () -> String = { "" }) {
        if (!passed) messages += message()
    }
}

fun checkAll(block: Findings.() -> Unit) {
    val messages = Findings().apply(block).messages
    if (messages.isNotEmpty()) throw AssertionError(messages.joinToString("\n"))
}
```

빌드 파일의 `functions`에 `cafe.Findings.check`를 적어 뒀어요. 셋을 확인하고 둘이 틀리게 해 봐요.

**코드: 하나가 틀려도 나머지를 계속 봐요.**

```kotlin title="PowerAssertTest.kt" snippet="_examples/testing-lab/power/src/test/kotlin/cafe/PowerAssertTest.kt#soft"
val message = messageOf {
    checkAll {
        check(order.guest.isEmpty())
        check(order.prices.size == 3) { "잔 수" }
        check(order.total > 0)
    }
}
```

**결과: 틀린 두 개가 함께 나와요. 우리가 적은 "잔 수"도 남아요.**

```text title="실패 메시지(앞부분만)"
check(order.guest.isEmpty())
      |     |     |
      |     "다온"  false
잔 수
check(order.prices.size == 3) { "잔 수" }
      |     |      |    |
      |     |      2    false
```

## 7. 다른 개념과의 관계

- **[[49-02_kotlin.test와_어설션|어설션 고르기]]**: `assertEquals`는 플러그인이 없어도 두 값을 보여 줘요. 플러그인은 그 값이 **어디서 나왔는지**를 더해요.
- **[[48-05_컴파일러_플러그인_만들기|컴파일러 플러그인]]**: 식을 조각내 바꾸는 일은 IR 단계에서 해요.
- **서드파티 어설션 라이브러리**: AssertJ나 Kotest는 `shouldBe` 같은 말을 따로 배워야 해요. 이쪽은 코틀린의 식을 그대로 써요.

## 8. 실전 판단 기준과 대안

![[49-04_choose.svg]]

처음에는 `kotlin.assert`, `kotlin.test.assertTrue`, `kotlin.test.assertEquals` 셋이면 충분해요.

함수를 만드는 쪽이라면 이름을 적게 하지 않아도 되는 길이 생겼어요.

**코드: 스티커를 붙이면 쓰는 쪽의 `functions`에 적지 않아도 돼요.**

```kotlin title="Findings.kt" snippet="_examples/testing-lab/power/src/test/kotlin/cafe/Findings.kt#annotated"
@OptIn(ExperimentalPowerAssert::class)
@PowerAssert
fun mustHold(passed: Boolean) {
    if (passed) return
    val picture = PowerAssert.explanation?.toDefaultMessage()
    throw AssertionError(picture ?: "약속이 깨졌어요")
}
```

> [!note] 🕰️ Kotlin 2.4.0부터 — [공식 문서 · Power-assert](https://kotlinlang.org/docs/power-assert.html)
> `@PowerAssert`와 `PowerAssert.explanation`이 들어왔어요. 플러그인을 켜지 않은 프로젝트나 자바에서 부르면 `explanation`이 null이니 대신 보여 줄 말을 준비해요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "식이 길면 변수로 빼는 것이 깔끔하다."** 읽기에는 좋지만 볼 것이 사라져요.

> [!warning] ⚠️ 함정: 변수로 빼면 그림이 비어요
> `val expensive = order.total > 10_000` 뒤에 `assertTrue(expensive)`라고 쓰면 메시지에 `false` 하나만 남아요. 플러그인은 **호출 안에 적힌 식**만 조각내요.

**오해 2 — "켰는데 왜 그대로지?"** `functions`에 이름이 없어서예요. 적기 시작하면 기본값인 `kotlin.assert`는 빠지니 그것도 함께 적어요.

**오해 3 — "`assert`가 안 돌아요."** `kotlin.assert`는 JVM에서 `-ea` 옵션이 있어야 확인해요. Gradle의 테스트에는 켜져 있어요. 앱을 그냥 실행할 때는 꺼져 있어요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 테스트의 식마다 중간값을 담는 변수가 늘어요. 느껴질 정도는 아니에요.
- **안전성**: 메시지에 객체의 `toString()`이 통째로 들어가요. 비밀번호나 개인정보가 든 객체라면 로그에 남아요. 앱 코드의 `require`에 붙이지 않는 까닭이에요.
- **유지보수**: 값이 길면 그림이 흐트러져요. `toString()`이 긴 객체는 필요한 값만 꺼내 확인해요.

## 11. 확인 문제

1. `functions = listOf("kotlin.test.assertTrue")`로 바꿨더니 `assert`의 메시지가 짧아졌어요. 왜일까요?
2. 메시지에서 `&&`의 뒤쪽에 값이 없어요. 플러그인이 고장 난 걸까요?
3. `fun verify(ok: Boolean)`을 `functions`에 적었지만 메시지가 없어요. 무엇이 모자라요?
4. 앱 코드의 `require(user.token.isValid())`에도 켜자는 제안이 나왔어요. 무엇을 걱정해야 할까요?

> [!example]- 🧩 정답과 해설
> 1. 목록을 적으면 기본값을 대신해요. `kotlin.assert`도 함께 적어요.
> 2. 앞이 거짓이라 뒤를 계산하지 않았어요. 값이 없는 것이 맞아요.
> 3. 메시지를 받을 자리가 없어요. 마지막에 `message: () -> String`을 더하거나 `@PowerAssert`를 붙여요.
> 4. 실패하면 `user`와 토큰의 내용이 예외 메시지에 들어가 로그에 남아요.

## 12. 핵심 정리

power-assert는 실패한 식의 중간값을 그림으로 보여 줘요. 빌드 파일에 붙일 함수의 전체 이름을 적고, 확인할 식은 변수로 빼지 않고 호출 안에 써요. 메시지를 만드는 일은 실패했을 때만 해요. 우리 함수도 마지막에 메시지를 받게 하면 붙일 수 있어요. 아직 실험적이니 테스트에서만 써요.

## 이 개념이 쓰이는 코틀린 노트

- [[48-04_공식_컴파일러_플러그인]] — 같은 방식으로 켜는 다른 플러그인
- [[48-05_컴파일러_플러그인_만들기]] — 호출을 찾아 바꾸는 원리
- [[49-07_속성_기반_테스트와_스냅숏_테스트]] — 실패한 예를 줄여 주는 다른 도움
- [[49-99_테스트_복습]] — 테스트 파트 정리
