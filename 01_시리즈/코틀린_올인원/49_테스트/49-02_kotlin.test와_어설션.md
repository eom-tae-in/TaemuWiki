---
id: "49-02"
title: kotlin.test와 어설션
part: "[[49-00_테스트_지도]]"
type: concept
level: 1
scope: platform
platforms: [common]
stability: stable
prereq:
  - "[[49-01_테스트_기초]]"
  - "[[08-03_첫_Gradle_프로젝트]]"
related:
  - "[[49-03_JVM에서_JUnit_사용하기]]"
  - "[[49-04_power-assert_플러그인]]"
  - "[[10-06_동등성과_equals·hashCode]]"
aliases: [kotlin.test, 어설션, assertion, assertEquals, assertFailsWith, BeforeTest, AfterTest, 멀티플랫폼 테스트]
examples:
  - _examples/core/src/commonMain/kotlin/core/testing/Scores.kt
  - _examples/core/src/commonTest/kotlin/core/testing/AssertionsTest.kt
sources:
  - kotlin-api:kotlin-test
  - kotlin-docs:multiplatform-run-tests
  - kotlin-docs:jvm-test-using-junit
checked_kotlin: "2.4.21"
checked_on: 2026-12-23
status: review
tags: [kotlin/testing]
---

# 49-02. kotlin.test와 어설션 — 기대를 문장으로 적기

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[49-01_테스트_기초|테스트 하나]]를 준비, 실행, 확인으로 나눠 썼어요.
> **이 노트**는 마지막 "확인"에 쓰는 문장들과, 테스트의 앞뒤를 정리하는 어노테이션이에요. JVM, JS, Wasm, Native에서 같은 코드를 써요.
> **다음**은 지금까지 배운 것으로 작은 프로그램을 완성하는 체크포인트예요([[00-04_프로그래밍_입문_경로|프로그래밍 입문 경로]]). JVM 전용 기능은 [[49-03_JVM에서_JUnit_사용하기|49-03]]에서 이어져요.
>
> 이 노트의 목표
> 1. 확인하려는 것에 맞는 어설션을 고를 수 있어요.
> 2. 실패 메시지를 읽고 어디가 틀렸는지 말할 수 있어요.
> 3. 테스트마다 필요한 준비와 정리를 어노테이션으로 쓸 수 있어요.
>
> 읽는 시간 약 20분 · 회독 레벨 1

## 1. 왜 필요할까

`assertTrue(parseScore("다온: 90") == Valid("다온", 90))`이 실패하면 메시지는 `Expected value to be true.`예요. 무엇이 나왔는지는 알 수 없어서 다시 `println`을 넣어요. `assertEquals`로 쓰면 기대한 값과 나온 값을 함께 보여 줘요. **어떤 문장으로 확인하느냐**가 고치는 시간을 정해요.

## 2. 직관

시험 채점과 같아요. "틀렸음"이라고만 적힌 답안지보다 "정답은 3, 네 답은 4"라고 적힌 답안지가 낫지요. 어설션을 고르는 일은 채점표에 무엇을 적을지 고르는 일이에요.

## 3. 정확한 정의

`kotlin.test`가 주는 것은 두 가지예요. 테스트를 표시하는 **어노테이션**과, 확인하는 **함수**예요.

| 확인하고 싶은 것 | 함수 |
|---|---|
| 두 값이 같아요 (`==`) | `assertEquals(기대, 실제)` |
| 같은 객체예요 (`===`) | `assertSame(기대, 실제)` |
| 참이에요, 거짓이에요 | `assertTrue`, `assertFalse` |
| `null`이에요, 아니에요 | `assertNull`, `assertNotNull` |
| 이 타입이에요 | `assertIs<타입>(값)` |
| 들어 있어요 | `assertContains(모음, 원소)` |
| 배열의 내용이 같아요 | `assertContentEquals(기대, 실제)` |
| 이 예외를 던져요 | `assertFailsWith<예외> { … }` |
| 여기 오면 안 돼요 | `fail("까닭")` |

> [!quote] 📜 명세 — [공식 API · kotlin.test](https://kotlinlang.org/api/core/kotlin-test/)
> 테스트 프레임워크는 `Asserter`라는 클래스 뒤에 가려져 있어요. 테스트에서는 그것을 바로 쓰지 말고, 거기로 일을 넘기는 최상위 어설션 함수를 써요. JVM에는 JUnit, JUnit 5, TestNG로 이어 주는 모듈이 있고, JS는 Jasmine, Mocha, Jest를 바로 지원해요.

> [!tip] 🧩 비유가 깨지는 지점
> 채점자는 끝까지 다 매기지만, 어설션은 **첫 번째 틀린 곳에서 멈춰요.** 한 테스트 안의 뒤쪽 확인은 실행되지 않아요. 그래서 한 테스트에는 한 가지 이야기만 담아요.

## 4. 가장 작은 예제

확인할 코드예요.

```kotlin title="Scores.kt" snippet="_examples/core/src/commonMain/kotlin/core/testing/Scores.kt#scores"
sealed interface ParsedScore {
    data class Valid(val name: String, val score: Int) : ParsedScore

    data class Invalid(val reason: String) : ParsedScore
}

fun parseScore(line: String): ParsedScore {
    val cells = line.split(":").map { it.trim() }
    if (cells.size != 2) return ParsedScore.Invalid("칸이 ${cells.size}개예요")
    val score = cells[1].toIntOrNull() ?: return ParsedScore.Invalid("숫자가 아니에요: ${cells[1]}")
    return ParsedScore.Valid(cells[0], score)
}

fun averageScore(scores: List<Int>): Double {
    require(scores.isNotEmpty()) { "점수가 없어요" }
    return scores.average()
}

fun bestName(scores: List<ParsedScore.Valid>): String? = scores.maxByOrNull { it.score }?.name
```

```kotlin title="AssertionsTest.kt" snippet="_examples/core/src/commonTest/kotlin/core/testing/AssertionsTest.kt#equals"
@Test
fun dataClassesCompareAtOnce() {
    assertEquals(ParsedScore.Valid("다온", 90), parseScore("다온: 90"))
}

@Test
fun decimalsNeedTolerance() {
    assertEquals(0.3, averageScore(listOf(1, 2)) / 5, absoluteTolerance = 1e-9)
    assertEquals(0.3, 0.1 + 0.2, absoluteTolerance = 1e-9)
}
```

- **데이터 클래스**는 한 번에 비교해요. 칸마다 `assertEquals`를 쓰지 않아도 돼요.
- **소수**는 `0.1 + 0.2`가 `0.30000000000000004`라서 `==`로는 달라요. 얼마까지 같다고 볼지 `absoluteTolerance`로 정해요([[01-02_비트·바이트와_숫자_표현|01-02]]).

## 5. 실행 과정 따라가기

`assertEquals(3, 4, "합계")`가 실패하면 이런 메시지가 나와요. 직접 실행해 본 결과예요.

| 플랫폼 | 메시지 |
|---|---|
| JVM (JUnit 5) | `합계 ==> expected: <3> but was: <4>` |
| JS, Wasm | `합계. Expected <3>, actual <4>.` |

읽는 순서예요.

1. 맨 앞의 **내가 적은 말**(`합계`)로 어느 확인인지 찾아요.
2. `expected`는 첫 인자, `actual`은 둘째 인자예요. **기대를 먼저** 써야 메시지가 맞아요.
3. 스택 트레이스에서 내 테스트 파일의 줄 번호를 눌러요.

메시지의 모양은 플랫폼마다 다르니, 메시지 전체를 다른 테스트로 확인하는 일은 피해요.

## 6. 내부에서는

어설션은 실패하면 `AssertionError`를 던져요. 그리고 어떤 것은 성공했을 때 **컴파일러에게도** 알려 줘요.

```kotlin title="AssertionsTest.kt" snippet="_examples/core/src/commonTest/kotlin/core/testing/AssertionsTest.kt#narrowing"
@Test
fun assertionsNarrowTypes() {
    val parsed = parseScore("다온: 구십")
    assertIs<ParsedScore.Invalid>(parsed)
    assertContains(parsed.reason, "구십")

    val best = bestName(listOf(ParsedScore.Valid("다온", 90), ParsedScore.Valid("가람", 95)))
    assertNotNull(best)
    assertTrue(best.startsWith("가"))
    assertNull(bestName(emptyList()))
}
```

`assertIs<Invalid>(parsed)` 다음 줄에서는 `parsed.reason`을 바로 써요. `assertNotNull(best)` 다음에는 `best`가 `String`이에요. [[11-04_스마트_캐스트|스마트 캐스트]]가 되는 까닭은 이 함수들이 "무사히 끝났다면 이 타입이다"라는 [[22-05_계약(contracts)|계약]]을 갖고 있어서예요.

예외를 확인하는 `assertFailsWith`는 잡은 예외를 **돌려줘요.**

```kotlin title="AssertionsTest.kt" snippet="_examples/core/src/commonTest/kotlin/core/testing/AssertionsTest.kt#fails"
@Test
fun emptyScoresFail() {
    val error = assertFailsWith<IllegalArgumentException> { averageScore(emptyList()) }
    assertEquals("점수가 없어요", error.message)
}
```

아무 예외도 안 나거나 다른 예외가 나면 테스트가 실패해요.

## 7. 다른 개념과의 관계

**준비와 정리.** 테스트마다 앞뒤로 할 일은 어노테이션을 붙여요.

```kotlin title="AssertionsTest.kt" snippet="_examples/core/src/commonTest/kotlin/core/testing/AssertionsTest.kt#lifecycle"
class LifecycleTest {
    private val log = mutableListOf<String>()

    @BeforeTest
    fun open() {
        log += "준비"
    }

    @Test
    fun first() {
        log += "첫째"
        assertEquals(listOf("준비", "첫째"), log)
    }

    @Test
    fun second() {
        log += "둘째"
        assertEquals(listOf("준비", "둘째"), log)
    }

    @Ignore
    @Test
    fun notYet() {
        assertTrue(false)
    }

    @AfterTest
    fun close() {
        log.clear()
    }
}
```

- `@BeforeTest`는 테스트마다 **앞에서**, `@AfterTest`는 **뒤에서** 실행돼요. 테스트가 실패해도 뒤의 것은 실행돼요.
- `first`와 `second`의 `log`가 섞이지 않아요. 테스트마다 클래스의 새 객체를 만들기 때문이에요. 그래서 준비할 것이 값뿐이면 어노테이션 없이 `private val`로 충분해요.
- `@Ignore`는 건너뛰어요. 결과에 "건너뜀"으로 남아요. 까닭과 함께, 잠깐만 써요.

**여러 플랫폼에서 한 번에.** 멀티플랫폼 프로젝트에서는 `commonTest`에 쓴 테스트가 타깃마다 실행돼요. 이 시리즈의 예제도 그렇게 확인해요.

```kotlin fragment
kotlin { sourceSets { commonTest.dependencies {
    implementation(kotlin("test"))
} } }
```

| 하고 싶은 것 | 명령 |
|---|---|
| JVM 프로젝트의 테스트 | `./gradlew test` |
| 멀티플랫폼의 테스트를 다 | `./gradlew allTests` |
| 멀티플랫폼의 JVM만 | `./gradlew jvmTest` |
| 하나만 | `./gradlew jvmTest --tests '*LifecycleTest.first'` |

JVM만 쓰는 프로젝트라면 `dependencies`에 `testImplementation(kotlin("test"))`를 더해요([[08-03_첫_Gradle_프로젝트|08-03]]).

## 8. 실전 판단 기준과 대안

**가장 많이 알려 주는 어설션**을 골라요.

| 이렇게 쓰지 말고 | 이렇게 써요 |
|---|---|
| `assertTrue(a == b)` | `assertEquals(b, a)` |
| `assertTrue(x is Valid)` | `assertIs<Valid>(x)` |
| `assertTrue(list.contains(3))` | `assertContains(list, 3)` |
| `assertEquals(null, x)` | `assertNull(x)` |
| `try { … fail() } catch …` | `assertFailsWith<…> { … }` |

**같은 모양의 확인이 여러 개면** 표로 만들어 돌려요. 이때는 어느 줄이 실패했는지 알 수 있게 메시지를 꼭 넣어요.

```kotlin title="AssertionsTest.kt" snippet="_examples/core/src/commonTest/kotlin/core/testing/AssertionsTest.kt#table"
@Test
fun manyBrokenLines() {
    val cases = mapOf(
        "다온" to "칸이 1개예요",
        "다온: 90: 하나 더" to "칸이 3개예요",
        "다온: 구십" to "숫자가 아니에요: 구십",
    )
    for ((line, reason) in cases) {
        assertEquals(ParsedScore.Invalid(reason), parseScore(line), "입력: $line")
    }
}
```

다른 도구도 있어요. [[49-04_power-assert_플러그인|power-assert]]는 `assert(a == b)`만 써도 중간값을 다 보여 주고, JUnit은 입력마다 따로 세어 주는 [[49-03_JVM에서_JUnit_사용하기|매개변수 테스트]]를 줘요. 공통 코드라면 `kotlin.test`부터 시작해요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "배열도 `assertEquals`로 비교하면 된다."** 배열의 `==`는 같은 객체인지를 봐요. 내용이 같아도 실패해요.

```kotlin title="AssertionsTest.kt" snippet="_examples/core/src/commonTest/kotlin/core/testing/AssertionsTest.kt#arrays"
@Test
fun arraysCompareByContent() {
    assertContentEquals(intArrayOf(1, 2), intArrayOf(1, 2))
}
```

**오해 2 — "1과 1L은 같으니 통과한다."** 타입을 `Any`로 다루다 `Int`와 `Long`을 견주면 실패해요. JS와 Wasm의 메시지는 `Expected <1>, actual <1>.`이라 더 헷갈려요. 두 값이 똑같아 보이는데 실패하면 **타입**을 의심해요.

> [!warning] ⚠️ 함정
> **`assertFailsWith`의 블록에 준비 코드를 넣지 않아요.** 준비하다가 같은 예외가 나도 통과해 버려요. 준비는 밖에서 하고, 블록에는 예외가 나야 할 **한 줄**만 둬요. `Exception`처럼 넓은 타입으로 확인하는 것도 같은 까닭으로 피해요.

## 10. 주의점 — 성능·안전성·유지보수

- **유지보수**: 메시지는 "합계가 틀림"보다 **입력값**을 적는 편이 도움이 돼요. 기대와 실제는 이미 나오니까요.
- **안전성**: 테스트 이름은 플랫폼의 이름 규칙을 따라요. 영어 이름이 가장 넓게 통해요. 백틱으로 감싼 한글 이름은 JVM, JS, Wasm에서 실행해 봤고 잘 됐어요.
- **성능**: `@BeforeTest`에 무거운 준비를 두면 테스트 수만큼 되풀이돼요. 꼭 필요한 테스트에서만 만들어요.

## 11. 확인 문제

1. `assertEquals(shippingFee(30_000), 0)`이 실패하면 메시지가 왜 헷갈릴까요?
2. "목록이 비지 않았고 첫 원소가 `가`"를 확인하는 문장을 써 보세요.
3. 아래 테스트가 버그를 놓치는 까닭은요?

```kotlin fragment
val error = assertFailsWith<Exception> {
    averageScore(parseAll(brokenText)) }
```

> [!example]- 🧩 정답과 해설
> 1. 기대와 실제가 뒤바뀌었어요. `expected: <3000> but was: <0>`처럼 나와서, 배송비가 0으로 잘못 나온 것으로 읽혀요.
> 2. `assertEquals("가", list.firstOrNull())`이면 돼요. 비었으면 `null`이 나와 실패하고, 메시지에도 보여요.
> 3. `parseAll`이 먼저 실패해도 통과해요. 예외 타입도 너무 넓어요. 준비를 밖으로 빼고 `IllegalArgumentException`으로 좁혀요.

## 12. 핵심 정리

`kotlin.test`는 어노테이션과 어설션을 줘서, 플랫폼과 프레임워크가 달라도 같은 테스트 코드를 쓰게 해요. 기대를 먼저, 실제를 나중에 써요. 실패했을 때 가장 많이 알려 주는 어설션을 골라요. `assertIs`와 `assertNotNull`은 뒤의 코드에서 타입까지 좁혀 주고, `assertFailsWith`는 잡은 예외를 돌려줘요. 테스트마다 새 객체가 만들어지고, 앞뒤의 일은 `@BeforeTest`와 `@AfterTest`에 둬요. 소수는 허용 오차를, 배열은 `assertContentEquals`를 써요.

## 이 개념이 쓰이는 코틀린 노트

- [[08-06_예제_저장소와_실습_활용법]] — 이 시리즈의 채점 테스트가 `kotlin.test`예요
- [[49-03_JVM에서_JUnit_사용하기]] — JVM 전용 기능
