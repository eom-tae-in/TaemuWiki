---
id: "49-03"
title: JVM에서 JUnit 사용하기
part: "[[49-00_테스트_지도]]"
type: concept
level: 1
scope: platform
platforms: [jvm]
stability: stable
prereq:
  - "[[49-02_kotlin.test와_어설션]]"
  - "[[08-03_첫_Gradle_프로젝트]]"
  - "[[33-01_runTest와_가상_시간]]"
related:
  - "[[46-03_Gradle_의존성_관리]]"
  - "[[49-04_power-assert_플러그인]]"
  - "[[58-15_스프링_테스트_구성]]"
aliases: [JUnit, JUnit 6, JUnit Jupiter, 매개변수 테스트, ParameterizedTest, "@Nested", TestInstance, useJUnitPlatform]
examples:
  - _examples/testing-lab/junit/build.gradle.kts
  - _examples/testing-lab/junit/src/main/kotlin/cafe/Cart.kt
  - _examples/testing-lab/junit/src/test/kotlin/cafe/ParameterizedDemoTest.kt
  - _examples/testing-lab/junit/src/test/kotlin/cafe/StructureTest.kt
  - _examples/testing-lab/junit/src/test/kotlin/cafe/SuspendDemoTest.kt
  - _examples/testing-lab/junit/src/test/kotlin/cafe/LostTest.kt
  - _examples/testing-lab/junit/src/test/kotlin/cafe/HandyTest.kt
sources:
  - kotlin-docs:jvm-test-using-junit
  - kotlin-docs:gradle-configure-project
  - junit-docs:overview
  - junit-docs:test-classes
  - junit-docs:parameterized
  - junit-docs:nested
  - junit-docs:lifecycle
  - junit-docs:release-notes
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/testing]
---

# 49-03. JVM에서 JUnit 사용하기 — `kotlin.test`로 쓰고 JUnit이 돌려요

> **한 줄 요약**: JVM에서 테스트를 찾아 실행하는 것은 JUnit이에요. 확인하는 말은 `kotlin.test`로 쓰고, **되풀이를 줄이는 기능만 JUnit에서 빌려 와요.**

![[49-03_who.svg]]

- 값만 다른 테스트는 표로 모아요. 한 줄이 테스트 하나가 돼요.
- 같은 준비를 하는 테스트는 `@Nested`로 묶어요.
- 버전은 BOM으로 맞춰요. 적지 않으면 예전 JUnit이 따라와요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[49-02_kotlin.test와_어설션|`kotlin.test`]]로 확인하는 말을 배웠어요. 어디서든 같은 말이에요.
> **이 노트**는 JVM에서 그 테스트를 실제로 돌리는 JUnit을 다뤄요.
> **다음**은 실패 메시지를 자세하게 만드는 [[49-04_power-assert_플러그인|power-assert]]예요.
>
> 이 노트의 목표
> 1. JUnit 6을 쓰도록 빌드 파일을 적을 수 있어요.
> 2. 되풀이하는 테스트를 표와 묶음으로 줄일 수 있어요.
> 3. 테스트가 조용히 빠지는 실수를 알아챌 수 있어요.
>
> 읽는 시간 약 17분 · 회독 레벨 1

## 1. 왜 필요할까

배송비 테스트를 네 개 썼어요. 넷은 숫자만 다르고 글자는 똑같아요. 장바구니 테스트 여섯 개는 첫 세 줄이 모두 "라떼를 담는다"예요.

`kotlin.test`는 일부러 작아요. JS에서도 되는 것만 담았으니까요. JVM에서만 돌릴 테스트라면 JUnit이 가진 도구를 더 쓸 수 있어요.

## 2. 직관

시험을 치르는 모습을 떠올려요.

- 문제지를 쓰는 말 = `kotlin.test`
- 교실을 찾아다니며 시험을 치르게 하고 채점표를 만드는 감독관 = JUnit
- 채점표를 모아 합격인지 정하는 교무실 = Gradle

같은 문제지를 다른 학교에 가져가면 감독관이 달라져요. JS에서는 Mocha나 Karma가 그 일을 해요.

> [!tip] 🧩 비유가 깨지는 지점
> 감독관은 문제지에 적힌 모양이 이상하면 물어봐요. JUnit은 모양이 맞지 않는 함수를 **경고만 남기고 건너뛰어요.** 9절에서 봐요.

## 3. 정확한 정의

**JUnit**은 JVM의 테스트 프레임워크예요. 세 부분으로 되어 있어요.

| 부분 | 하는 일 |
|---|---|
| JUnit Platform | 테스트를 찾고 실행하는 바탕이에요. Gradle과 IDE가 이것과 이야기해요 |
| JUnit Jupiter | 우리가 쓰는 어노테이션과 그것을 실행하는 엔진이에요 |
| JUnit Vintage | 옛 JUnit 3과 4의 테스트를 돌려요. 6부터는 쓰지 말라는 표시가 붙었어요 |

`kotlin.test`는 JUnit을 직접 알지 못해요. 사이를 이어 주는 작은 라이브러리가 따로 있고, Gradle 플러그인이 알맞은 것을 골라 넣어요.

> [!info] 🖥️ 플랫폼: JVM — [공식 문서 · Gradle 프로젝트 설정](https://kotlinlang.org/docs/gradle-configure-project.html)
> `kotlin("test")`만 적으면 테스트 태스크의 설정을 보고 이을 프레임워크를 골라요. `useJUnitPlatform()`이 있으면 JUnit 5 이상, 없으면 JUnit 4, `useTestNG()`면 TestNG예요.

## 4. 가장 작은 예제

**코드: JUnit 6을 쓰는 빌드 파일이에요.**

```kotlin title="junit/build.gradle.kts" snippet="_examples/testing-lab/junit/build.gradle.kts#junit"
dependencies {
    testImplementation(kotlin("test"))
    testImplementation(platform("org.junit:junit-bom:6.0.3"))
    testImplementation("org.junit.jupiter:junit-jupiter-params")
}

tasks.test { useJUnitPlatform() }
```

가운데 줄이 **BOM**이에요. JUnit의 여러 조각을 한 버전으로 맞춰요. 이 줄이 없으면 `kotlin("test")`가 데려온 JUnit 5.10.1이 그대로 쓰여요.

> [!note] 🕰️ JUnit 6.0부터 — [JUnit 6.0.0 릴리스 노트](https://docs.junit.org/6.0.0/release-notes.html)
> Java 17과 Kotlin 2.2가 최소예요. Java 11에서 돌려야 하는 프로젝트는 5에 머물러요. 이 시리즈는 공식 튜토리얼과 같은 6.0.3을 써요.

이제 값만 다른 테스트를 표로 모아요.

**코드: 표의 한 줄이 함수의 매개변수로 들어와요.**

```kotlin title="ParameterizedDemoTest.kt" snippet="_examples/testing-lab/junit/src/test/kotlin/cafe/ParameterizedDemoTest.kt#csv"
@ParameterizedTest
@CsvSource("0, 3000", "29999, 3000", "30000, 0")
fun feeDependsOnTotal(total: Int, fee: Int) {
    assertEquals(fee, shippingFee(total))
}
```

![[49-03_param.svg]]

글자로 적은 `"0, 3000"`을 JUnit이 `Int` 둘로 바꿔 넣어요. `@Test`는 붙이지 않아요. 둘을 함께 붙이면 매개변수에 넣을 값이 없는 테스트가 하나 더 생기고, 그것이 실패해요.

## 5. 실행 과정 따라가기

장바구니를 상황별로 묶어요.

**코드: 안쪽 클래스가 "라떼를 담으면"이라는 상황이에요.**

```kotlin title="StructureTest.kt" snippet="_examples/testing-lab/junit/src/test/kotlin/cafe/StructureTest.kt#nested"
class CartTest {
    private val cart = Cart()

    @Test
    fun `처음에는 비어 있다`() = assertEquals(0, cart.size)

    @Nested
    inner class `라떼를 담으면` {
        @BeforeEach
        fun addLatte() = cart.add("라떼")

        @Test
        fun `하나가 된다`() = assertEquals(1, cart.size)

        @Test
        fun `첫 메뉴가 라떼다`() = assertEquals("라떼", cart.first())
    }
}
```

![[49-03_nested.svg]]

**결과: 보고서가 문장처럼 읽혀요.**

```text title="테스트 보고서의 이름"
CartTest
  처음에는 비어 있다()
CartTest > 라떼를 담으면
  하나가 된다()
  첫 메뉴가 라떼다()
```

`inner`를 빼면 안 돼요. 안쪽 클래스가 바깥의 `cart`를 봐야 하기 때문이에요. 함수와 클래스의 이름을 백틱으로 감싸면 띄어쓰기를 넣을 수 있어요.

## 6. 내부에서는

### 테스트 함수마다 새 객체를 만들어요

![[49-03_lifecycle.svg]]

앞 테스트가 담은 라떼가 다음 테스트에 남지 않는 까닭이에요. 그래서 `private val cart = Cart()`라고만 적어도 안전해요.

준비가 비싸면 한 번만 하고 싶어요. 기본 방식에서는 `@BeforeAll`이 정적 함수여야 해서, 코틀린에서는 `companion object`와 `@JvmStatic`이 필요해요. 객체 하나를 함께 쓰면 그냥 함수로 적을 수 있어요.

**코드: 두 테스트가 같은 객체를 써요.**

```kotlin title="StructureTest.kt" snippet="_examples/testing-lab/junit/src/test/kotlin/cafe/StructureTest.kt#per-class"
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SharedServerTest {
    private var started = 0

    @BeforeAll
    fun startOnce() {
        started++
    }

    @Test
    fun first() = assertEquals(1, started)

    @Test
    fun second() = assertEquals(1, started)
}
```

### `suspend` 테스트도 돌려요

**코드: 같은 기다림인데 걸리는 시간이 달라요.**

```kotlin title="SuspendDemoTest.kt" snippet="_examples/testing-lab/junit/src/test/kotlin/cafe/SuspendDemoTest.kt#suspend"
@org.junit.jupiter.api.Test
suspend fun reallyWaits() {
    val took = measureTime { delay(200.milliseconds) }
    assertTrue(took >= 200.milliseconds)
}

@Test
fun skipsTheWait() = runTest {
    delay(10.minutes)
    assertEquals(600_000, currentTime)
}
```

![[49-03_suspend.svg]]

첫 테스트의 어노테이션을 눈여겨보세요. `kotlin.test`의 `@Test`를 `suspend` 함수에 붙이면 컴파일되지 않아요.

**결과: 컴파일러가 막아요.**

```text fragment
'suspend' functions annotated with '@kotlin.test.Test' are unsupported.
```

플랫폼마다 되는 약속이 아니라서예요. JUnit의 `@Test`를 직접 가져와야 해요.

> [!info] 🖥️ 플랫폼: JVM — [JUnit · 테스트 클래스와 메서드](https://docs.junit.org/6.0.3/writing-tests/test-classes-and-methods.html)
> 테스트와 `@BeforeEach` 같은 준비 함수를 `suspend`로 쓸 수 있어요. `kotlin-stdlib`, `kotlin-reflect`, `kotlinx-coroutines-core`가 클래스패스에 있어야 해요.

우리 예제에서 `kotlin-reflect`를 빼 보니 그 테스트만 실패하지 않고 **모듈의 테스트가 하나도 돌지 않았어요.**

## 7. 다른 개념과의 관계

- **[[33-01_runTest와_가상_시간|runTest]]**: 시간을 다루는 테스트의 기본이에요. `suspend` 테스트는 진짜 시간으로 기다려요.
- **[[46-03_Gradle_의존성_관리|버전 카탈로그]]**: BOM의 버전도 한곳에 적어요.
- **[[45-01_멀티플랫폼_프로젝트_구성|멀티플랫폼]]**: 공통 테스트에는 JUnit의 기능을 쓸 수 없어요. `kotlin.test`로 쓰고 표는 `for`로 돌려요.

## 8. 실전 판단 기준과 대안

![[49-03_choose.svg]]

표에 넣을 값은 세 곳에서 가져와요.

| 값이 | 쓰는 것 |
|---|---|
| 짧은 숫자와 글자예요 | `@CsvSource` |
| enum의 항목 전부예요 | `@EnumSource` |
| 리스트나 우리 객체예요 | `@MethodSource` |

**코드: enum은 매개변수의 타입만 보고 항목을 찾아요.**

```kotlin title="ParameterizedDemoTest.kt" snippet="_examples/testing-lab/junit/src/test/kotlin/cafe/ParameterizedDemoTest.kt#enum"
@ParameterizedTest
@EnumSource
fun everySizeHasPrice(size: Size) {
    assertTrue(latte(size) in 4_500..6_000)
}
```

나중에 `EXTRA_LARGE`를 더하면 테스트도 저절로 하나 늘어요.

**코드: 객체는 정적 함수가 만들어 줘요.**

```kotlin title="ParameterizedDemoTest.kt" snippet="_examples/testing-lab/junit/src/test/kotlin/cafe/ParameterizedDemoTest.kt#method"
@ParameterizedTest
@MethodSource("carts")
fun countsMenus(menus: List<String>, size: Int) {
    val cart = Cart().apply { menus.forEach(::add) }
    assertEquals(size, cart.size)
}

companion object {
    @JvmStatic
    fun carts() = listOf(
        arguments(emptyList<String>(), 0),
        arguments(listOf("라떼", "라떼"), 2),
    )
}
```

파일을 쓰는 테스트에는 `@TempDir`이 있어요. 테스트가 끝나면 폴더째 지워 줘요.

**코드: 매개변수로 빈 폴더를 받아요.**

```kotlin title="HandyTest.kt" snippet="_examples/testing-lab/junit/src/test/kotlin/cafe/HandyTest.kt#temp"
@Test
fun writesReceipt(@TempDir folder: Path) {
    val file = folder.resolve("receipt.txt")
    file.writeText("라떼 4500")
    assertEquals("라떼 4500", file.readText())
}
```

## 9. 흔한 오해와 실패 사례

**오해 1 — "빨간 줄이 없으니 다 통과했다."** 아예 실행되지 않은 테스트도 빨간 줄이 없어요.

**코드: 이 테스트는 한 번도 돌지 않아요.**

```kotlin title="LostTest.kt" snippet="_examples/testing-lab/junit/src/test/kotlin/cafe/LostTest.kt#lost"
class Lost {
    @Test
    fun neverRuns() = assertNotNull(Cart().first())
}
```

> [!warning] ⚠️ 함정: `=`로 적은 테스트가 사라져요
> `assertNotNull`은 확인한 값을 돌려줘요. `=`로 쓰면 함수의 반환 타입이 `String`이 되고, JUnit은 값을 돌려주는 함수를 테스트로 치지 않아요. 중괄호로 쓰거나 `: Unit`을 적어요. `assertFailsWith`도 똑같아요.

JUnit이 남기는 말은 경고 한 줄뿐이에요.

**결과: 빌드는 성공이고 이 줄만 있어요.**

```text title="테스트 로그"
[WARNING] @Test method 'public final java.lang.String cafe.Lost.neverRuns()'
must not return a value. It will not be executed.
```

**오해 2 — "`useJUnitPlatform()`은 없어도 된다."** 빼면 JUnit 4가 돌아요. 우리 예제로 해 보니 `@Test`는 돌았지만 `@Nested`와 `@ParameterizedTest`는 하나도 실행되지 않았고, `@BeforeAll`이 무시되어 `SharedServerTest`가 실패했어요.

**오해 3 — "테스트는 적은 순서대로 돈다."** JUnit은 순서를 약속하지 않아요. 우리 예제에서도 `second()`가 `first()`보다 먼저 돌았어요. 앞 테스트에 기대는 테스트는 언젠가 깨져요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: `PER_CLASS`로 줄어드는 것은 준비 시간이에요. 객체를 새로 만드는 비용은 신경 쓸 만큼이 아니에요.
- **안전성**: `PER_CLASS`를 쓰면 `@BeforeEach`에서 값을 되돌려요. 잊으면 순서에 따라 결과가 달라져요.
- **유지보수**: 표가 열 줄을 넘고 조건이 셋 이상이면 테스트가 규칙을 다시 구현하고 있는 거예요. 함수를 나눠요.

## 11. 확인 문제

1. 테스트를 썼는데 보고서의 개수가 늘지 않아요. 가장 먼저 무엇을 볼까요?
2. `@ParameterizedTest`와 `@Test`를 함께 붙이면 왜 안 될까요?
3. `@BeforeAll fun start()`를 적었더니 정적이어야 한다는 오류가 나요. 고치는 방법 두 가지는 무엇인가요?
4. 5분마다 새로 고치는 기능을 `suspend` 테스트로 확인하려고 해요. 무엇이 문제인가요?

> [!example]- 🧩 정답과 해설
> 1. 함수가 값을 돌려주는지 봐요. `=`로 적고 `assertNotNull`이나 `assertFailsWith`를 썼다면 중괄호로 바꿔요.
> 2. `@Test`는 매개변수에 넣을 값을 몰라요. 그 테스트 하나가 실패해요.
> 3. `companion object` 안에 `@JvmStatic`으로 옮기거나, 클래스에 `@TestInstance(PER_CLASS)`를 붙여요.
> 4. 정말로 5분을 기다려요. `runTest`를 쓰면 가상의 시간이라 바로 끝나요.

## 12. 핵심 정리

JVM에서는 JUnit이 테스트를 찾아 돌려요. `useJUnitPlatform()`과 BOM으로 JUnit 6에 맞추고, 확인하는 말은 `kotlin.test`로 써요. 값만 다르면 `@ParameterizedTest`, 준비가 같으면 `@Nested`예요. 객체는 함수마다 새로 만들어져요. `=`로 적은 테스트가 값을 돌려주면 조용히 빠지니 보고서의 개수를 봐요.

## 이 개념이 쓰이는 코틀린 노트

- [[49-04_power-assert_플러그인]] — 실패 메시지를 자세하게
- [[49-06_통합_테스트]] — 느린 테스트를 따로 돌리기
- [[33-01_runTest와_가상_시간]] — 코루틴의 테스트
- [[58-15_스프링_테스트_구성]] — 스프링이 JUnit에 더하는 것
