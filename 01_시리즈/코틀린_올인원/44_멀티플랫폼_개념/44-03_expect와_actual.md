---
id: "44-03"
title: expect와 actual
part: "[[44-00_멀티플랫폼_개념_지도]]"
type: concept
level: 2
scope: platform
platforms: [common, jvm, js, wasm, native]
stability: stable
prereq:
  - "[[44-02_타깃과_소스셋]]"
  - "[[13-05_인터페이스와_기본_구현]]"
related:
  - "[[10-07_타입_별칭(typealias)]]"
  - "[[49-05_테스트_더블(페이크와_목)]]"
  - "[[45-06_멀티플랫폼의_흔한_함정]]"
aliases: [expect, actual, 기대 선언, 실제 선언, expect class, expected declaration, 플랫폼 API 호출]
examples:
  - _examples/kmp-lab/printer/src/commonMain/kotlin/Platform.kt
  - _examples/kmp-lab/printer/src/commonMain/kotlin/ReceiptBox.kt
  - _examples/kmp-lab/printer/src/commonMain/kotlin/ReceiptLock.kt
  - _examples/kmp-lab/printer/src/jvmMain/kotlin/Platform.jvm.kt
  - _examples/kmp-lab/printer/src/jvmMain/kotlin/FileReceiptBox.kt
  - _examples/kmp-lab/printer/src/commonTest/kotlin/TillTest.kt
viz: [kmp-expect-actual]
sources:
  - kmp-docs:expect-actual
  - kmp-docs:multiplatform-connect-to-apis
  - kotlin-docs:coding-conventions
  - kotlin-docs:whatsnew20
checked_kotlin: "2.5.0"
checked_on: 2026-12-25
status: review
tags: [kotlin/multiplatform]
---

# 44-03. expect와 actual — 공통에는 약속, 플랫폼에는 몸

> **한 줄 요약**: 공통 코드에 `expect`로 **이런 것이 있을 것**이라고 적고, 타깃마다 `actual`로 **진짜 몸**을 적으면 컴파일러가 둘을 이어 줘요.

![[44-03_pair.svg]]

- 짝은 **컴파일할 때** 지어져요. 빠뜨리면 그 타깃의 파일이 만들어지지 않아요.
- 함수와 프로퍼티는 안정이고, `expect class`는 아직 베타예요.
- 하는 일이 여럿이면 인터페이스로 받고, 만드는 함수만 `expect`로 둬요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 플랫폼에 기대는 코드는 [[44-02_타깃과_소스셋|아래 칸에 두고, 위 칸은 아래를 모른다]]는 것을 봤어요.
> **이 노트**는 위 칸에서 아래 칸의 코드를 부르는 정해진 길을 봐요.
> **다음**은 남이 만든 라이브러리를 [[44-04_멀티플랫폼_의존성|어느 칸에 적을지]]예요.
>
> 이 노트의 목표
> 1. `expect`와 `actual`을 적고 짝이 맞는지 가려낼 수 있어요.
> 2. 짝이 맞지 않을 때의 오류를 읽고 고칠 곳을 찾을 수 있어요.
> 3. `expect`와 인터페이스 가운데 알맞은 것을 고를 수 있어요.
>
> 읽는 시간 약 15분 · 회독 레벨 2

## 1. 왜 필요할까

계산대는 공통 코드예요. 팔 때마다 `4,500원`이라고 적어야 하는데, 세 자리마다 쉼표를 찍는 도구는 자바와 브라우저가 따로 갖고 있어요.

앞 노트에서는 `main`이 플랫폼마다 따로 있어서 거기서 `jvmWon`과 `webWon`을 골라 불렀어요. 계산대가 커지면 그럴 수 없어요. 공통 코드 한가운데서 "원으로 적어 줘"라고 말하고 싶어요.

## 2. 직관

콘센트예요. 집을 지을 때 "여기 콘센트가 있다"고 도면에 적어요. 나라마다 구멍 모양은 다르지만, 도면대로 지은 집이라면 전기는 들어와요. 콘센트를 빠뜨린 집은 검사를 통과하지 못해요.

> [!tip] 🧩 비유가 깨지는 지점
> 콘센트는 살면서 바꿔 달 수 있어요. `actual`은 컴파일할 때 하나로 정해지고 실행 중에 바꿀 수 없어요. 바꿔 끼울 것이 필요하면 뒤에서 볼 인터페이스를 써요.

## 3. 정확한 정의

- **`expect` 선언**: 공통 소스셋에 적는, 몸이 없는 선언이에요.
- **`actual` 선언**: 플랫폼 소스셋에 적는, 같은 이름과 같은 모양의 진짜 선언이에요.
- 켜 둔 타깃마다 짝이 **하나씩** 있어야 해요. 중간 소스셋에 하나 적으면 그 아래 타깃들이 함께 써요.

| 적을 수 있는 것 | 단계 |
|---|---|
| 함수, 프로퍼티 | 안정 |
| 클래스, 인터페이스, `object`, `enum`, 어노테이션 | 베타 |

> [!warning] 🅱️ 베타 · Kotlin 2.5.0의 `expect class` — [expect와 actual 문서](https://kotlinlang.org/docs/multiplatform/multiplatform-expect-actual.html)
> 쓰면 경고가 나와요. 알고 쓴다면 컴파일러 옵션 `-Xexpect-actual-classes`로 경고를 꺼요.

## 4. 가장 작은 예제

**코드: 공통에는 이름과 타입만 있어요.**

```kotlin title="commonMain/Platform.kt" snippet="_examples/kmp-lab/printer/src/commonMain/kotlin/Platform.kt#expect"
expect val deviceName: String

expect fun won(amount: Int): String
```

**코드: JVM의 몸이에요.**

```kotlin title="jvmMain/Platform.jvm.kt" snippet="_examples/kmp-lab/printer/src/jvmMain/kotlin/Platform.jvm.kt#actual"
import java.text.NumberFormat
import java.util.Locale

actual val deviceName: String =
    "Java ${System.getProperty("java.specification.version")}"

actual fun won(amount: Int): String =
    NumberFormat.getIntegerInstance(Locale.KOREA).format(amount) + "원"
```

**코드: 웹의 몸은 `webMain`에 하나만 뒀어요.**

```kotlin fragment
@OptIn(ExperimentalWasmJsInterop::class)
actual fun won(amount: Int): String =
    js("amount.toLocaleString('ko-KR') + '원'")
```

`deviceName`은 `js`와 `wasmJs`가 다르니 `jsMain`과 `wasmJsMain`에 따로 적었어요. 두 선언의 짝이 서로 다른 칸에 있어도 돼요.

## 5. 실행 과정 따라가기

계산대는 `won`이 어디서 오는지 몰라요.

**코드: 공통 코드가 약속만 보고 불러요.**

```kotlin title="commonMain/ReceiptBox.kt" snippet="_examples/kmp-lab/printer/src/commonMain/kotlin/ReceiptBox.kt#till"
class Till(private val box: ReceiptBox) {
    fun sell(name: String, price: Int) = box.save("$name · ${won(price)}")

    fun report(): String = "[$deviceName] " + box.all().joinToString()
}
```

**결과: 세 타깃에서 돌렸어요.**

```text title="printer 모듈"
[Java 21] 아메리카노 · 4,500원, 케이크 세트 · 12,000원
[Kotlin/JS] 아메리카노 · 4,500원, 케이크 세트 · 12,000원
[Kotlin/Wasm] 아메리카노 · 4,500원, 케이크 세트 · 12,000원
```

> [!viz] V30 · expect/actual 연결
> 🌐 [웹에서 단계·일시정지·속도를 조절하며 보기](https://eom-tae-in.github.io/TaemuWiki/kotlin/viz/kmp-expect-actual/)
> **학습 목표**: 공통 코드의 expect 선언이 컴파일할 때 어느 플랫폼의 actual과 짝지어지는지 따라가고, 짝이 없거나 모양이 다르면 언제 어떤 오류가 나는지 예측할 수 있어요.
>
> > [!note]- 단계별 설명 (시나리오 3개 · 9단계)
> > **① 짝이 맞을 때**
> > 1. 공통 코드에는 "이런 함수가 있을 것"이라는 약속만 있어요. 몸이 없어요. 실제 몸은 jvmMain과 webMain에 하나씩 있어요. (Platform.kt 4행)
> > 2. 계산대 코드는 약속만 보고 won(price)를 불러요. 어느 몸이 올지 모르고, 알 필요도 없어요. (ReceiptBox.kt 12행, Platform.kt 4행)
> > 3. JVM으로 컴파일해요. commonMain과 jvmMain이 함께 들어와서 expect와 actual이 짝이 돼요. 자바의 NumberFormat을 쓰는 몸이 불려요. (ReceiptBox.kt 12행, Platform.jvm.kt 8행)
> >     - 🔮 어느 actual을 부를지는 언제 정해질까요? → **컴파일할 때**. 타깃마다 따로 컴파일하고, 그때 그 타깃의 actual만 들어와요. 실행할 때 고를 것이 남지 않아요.
> > 4. JS로 컴파일해요. 이번에는 webMain의 몸과 짝이 돼요. 부르는 쪽은 한 글자도 바뀌지 않았어요. (ReceiptBox.kt 12행, Platform.web.kt 3행)
> > 5. Wasm으로 컴파일해도 같은 webMain의 몸이에요. 타깃이 셋인데 actual은 둘로 충분했어요. (ReceiptBox.kt 12행, Platform.web.kt 3행)
> >     - 🔮 타깃이 JVM, JS, Wasm 셋이에요. won의 actual은 몇 개 필요할까요? → **둘이어도 돼요**. js와 wasmJs는 webMain을 나눠 써요. 거기 하나 적으면 두 타깃의 짝이 채워져요.
> >
> > **② 짝이 없을 때**
> > 1. 타깃은 jvm과 js인데 actual은 jvmMain에만 적었어요. JVM으로는 아무 문제 없이 컴파일돼요. (Won.kt 2행, Won.jvm.kt 5행)
> > 2. JS로 컴파일하면 멈춰요. 오류: The 'expect' declaration 'won' from '<commonMain> for JS' has no 'actual' declaration in module '<broken:no-actual> for JS'. (Won.kt 2행)
> >     - 🔮 같은 코드를 JS로 컴파일하면? → **컴파일되지 않아요**. 짝은 컴파일할 때 찾아요. 없으면 그 타깃의 파일이 아예 만들어지지 않아요.
> >
> > **③ 모양이 다를 때**
> > 1. 이번에는 actual이 있어요. 이름도 반환 타입도 같아요. 컴파일러는 선언의 모양을 하나씩 견줘요. (Won.kt 2행, Won.jvm.kt 2행)
> > 2. 인자 타입이 달라서 짝으로 보지 않아요. 오류: 'public final actual fun won(amount: Long): String' has no corresponding 'expect' declaration (Won.kt 2행, Won.jvm.kt 2행)
> >     - 🔮 Long은 Int보다 넓어요. 이 actual은 짝이 될까요? → **안 돼요. 글자 그대로 같아야 해요**. 넣을 수 있느냐가 아니라 같은 선언이냐를 봐요. 같은 까닭으로 패키지가 달라도 짝이 되지 않아요.
> >
> > 짝이 맞는 쪽의 코드와 결과는 예제 모듈 printer를 JVM, JS, Wasm에서 돌려 확인했어요. 오류 문장은 일부러 틀리게 적은 모듈 (kmp-lab/broken)을 Kotlin 2.5.0으로 컴파일해 받은 그대로예요.

## 6. 내부에서는

![[44-03_when.svg]]

JVM으로 만든 결과물에는 `Platform_jvmKt` 클래스에 `won(int)`가 하나 있어요. `expect`가 적힌 `Platform.kt`에서 나온 것은 없어요. 약속은 컴파일이 끝나면 할 일을 다 해요.

파일 이름에 `.jvm`을 붙인 데는 까닭이 있어요. 두 파일이 다 `Platform.kt`이고 공통 쪽에도 최상위 함수가 있으면, JVM에서 클래스 이름이 겹쳐요.

**결과: 이름을 같게 했을 때의 오류예요.**

```text title="오류"
duplicate JVM class name 'PlatformKt' generated from: PlatformKt, PlatformKt
```

> [!info] 🖥️ 플랫폼: JVM — [파일 이름 짓기](https://kotlinlang.org/docs/coding-conventions.html)
> 코딩 규칙은 최상위 선언이 있는 플랫폼 파일에 소스셋 이름을 붙이라고 해요. `Platform.jvm.kt`, `Platform.web.kt`처럼요.

## 7. 다른 개념과의 관계

- **[[13-05_인터페이스와_기본_구현|인터페이스]]**: 둘 다 약속과 몸을 나눠요. 인터페이스의 몸은 실행할 때 정해지고 여럿일 수 있어요. `expect`의 몸은 컴파일할 때 정해지고 타깃마다 하나예요.
- **[[10-07_타입_별칭(typealias)|타입 별칭]]**: 플랫폼에 이미 있는 클래스를 `actual typealias`로 이어요.
- **[[12-02_기본_인자와_이름_있는_인자|기본 인자]]**: `expect` 쪽에 적은 값이 타깃마다 쓰여요.

이미 있는 타입을 잇는 모습이에요. 번호표를 하나씩 뽑는 `Counter`가 잠금을 써요.

**코드: 공통이 바라는 잠금의 모양이에요.**

```kotlin title="commonMain/ReceiptLock.kt" snippet="_examples/kmp-lab/printer/src/commonMain/kotlin/ReceiptLock.kt#expect"
expect class ReceiptLock() {
    fun lock()
    fun unlock()
}
```

**코드: JVM에는 꼭 맞는 것이 이미 있어요.**

```kotlin fragment
actual typealias ReceiptLock = java.util.concurrent.locks.ReentrantLock
```

감싸는 클래스가 생기지 않아요. 만들어진 `Counter`의 필드 타입이 곧 `ReentrantLock`이에요. 웹은 스레드가 하나라서 아무 일도 하지 않는 `lock()`과 `unlock()`을 적었어요.

## 8. 실전 판단 기준과 대안

영수증 상자는 하는 일이 둘이에요. 저장하고, 모두 꺼내요. 플랫폼마다 저장하는 곳도 달라요.

**코드: 약속은 인터페이스로, `expect`는 만드는 함수 하나로.**

```kotlin title="commonMain/ReceiptBox.kt" snippet="_examples/kmp-lab/printer/src/commonMain/kotlin/ReceiptBox.kt#box"
interface ReceiptBox {
    fun save(line: String)
    fun all(): List<String>
}

expect fun openReceiptBox(): ReceiptBox
```

**코드: JVM은 파일에 저장해요.**

```kotlin title="jvmMain/FileReceiptBox.kt" snippet="_examples/kmp-lab/printer/src/jvmMain/kotlin/FileReceiptBox.kt#box"
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.appendText
import kotlin.io.path.readLines

class FileReceiptBox(private val file: Path) : ReceiptBox {
    override fun save(line: String) = file.appendText(line + "\n")
    override fun all(): List<String> = file.readLines()
}

actual fun openReceiptBox(): ReceiptBox {
    val file = Files.createTempFile("receipts", ".txt")
    file.toFile().deleteOnExit()
    return FileReceiptBox(file)
}
```

웹의 `MemoryReceiptBox`는 목록에 담아요. 이렇게 두면 테스트에서 셋째 상자를 끼울 수 있어요.

**코드: 공통 테스트가 가짜 상자를 넣어요.**

```kotlin title="commonTest/TillTest.kt" snippet="_examples/kmp-lab/printer/src/commonTest/kotlin/TillTest.kt#fake"
private class FakeBox : ReceiptBox {
    val saved = mutableListOf<String>()
    override fun save(line: String) { saved += line }
    override fun all(): List<String> = saved
}

@Test
fun savesOneLineForEachSale() {
    val box = FakeBox()
    Till(box).sell("아메리카노", 4_500)
    assertEquals(listOf("아메리카노 · 4,500원"), box.saved)
}
```

![[44-03_interface.svg]]

앱이 이미 [[53-07_코틀린으로_표현하는_아키텍처|시작하는 곳에서 구현을 만들어 넘긴다면]] `expect`가 아예 없어도 돼요. 안드로이드의 `Activity`나 서버의 `main`에서 만든 상자를 공통 코드에 건네요.

![[44-03_choose.svg]]

## 9. 흔한 오해와 실패 사례

![[44-03_mismatch.svg]]

타깃이 `jvm`과 `js`인데 `actual`을 JVM에만 적었어요. JVM으로는 잘 컴파일돼요.

**결과: JS로 컴파일하면 멈춰요. 모듈 이름은 줄였어요.**

```text title="compileKotlinJs"
e: Won.kt:2:1 The 'expect' declaration 'won' from '<commonMain> for JS'
   has no 'actual' declaration in module '<no-actual> for JS'.
```

오류는 `expect`가 있는 줄을 가리켜요. 고칠 곳은 거기가 아니라 `for JS`가 말하는 쪽이에요.

**결과: `actual`의 인자를 `Long`으로 적으면 이렇게 알려 줘요.**

```text title="compileKotlinJvm"
e: Won.jvm.kt:2:12 'public final actual fun won(amount: Long): String'
   has no corresponding 'expect' declaration
The following declaration is incompatible because
  parameter types are different:
    expect fun won(amount: Int): String
```

**오해 1 — "실행할 때 어느 플랫폼인지 보고 고른다."** 고르는 코드는 없어요. `if (플랫폼 == …)`과 다르게, 다른 플랫폼의 몸은 결과물에 들어 있지도 않아요.

**오해 2 — "`actual`은 `expect`와 똑같은 것만 적을 수 있다."** `actual` 클래스에 함수를 더 적어도 돼요. 공통 코드에서 보이지 않을 뿐이에요.

> [!warning] ⚠️ 함정: `expect enum`을 `when`으로 나누면서 `else`를 뺐어요
> `actual` 쪽에 항목이 더 있을 수 있어서 공통 코드의 `when`은 다 적은 것으로 보지 않아요. `else`가 필요해요. 항목이 어디서나 같다면 공통에 평범한 `enum`을 둬요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: `expect`를 거쳐 부르는 비용은 없어요. 인터페이스를 거치면 여느 가상 호출과 같아요.
- **안전성**: 컴파일러가 보는 것은 **모양**뿐이에요. 웹의 `won`이 `4500원`을 돌려줘도 컴파일돼요. 공통 테스트로 결과를 맞춰요.
- **유지보수**: `expect`가 늘면 플랫폼을 하나 더 켤 때 채울 것도 늘어요. 공통 라이브러리에 이미 있는지부터 봐요.

**코드: 타깃마다 도는 약속 확인이에요.**

```kotlin title="commonTest/PlatformTest.kt" snippet="_examples/kmp-lab/printer/src/commonTest/kotlin/PlatformTest.kt#contract"
@Test
fun writesWonTheSameWayEverywhere() {
    assertEquals("0원", won(0))
    assertEquals("4,500원", won(4_500))
    assertEquals("1,234,567원", won(1_234_567))
}

@Test
fun keepsLinesInOrder() {
    val box = openReceiptBox()
    box.save("첫째")
    box.save("둘째")
    assertEquals(listOf("첫째", "둘째"), box.all())
}
```

## 11. 확인 문제

1. `jvm`, `js`, `wasmJs`를 켠 모듈이에요. `expect fun now(): Long` 하나에 `actual`은 적어도 몇 개 필요할까요?
2. 팀원이 `actual fun tip(percent: Int = 10)`이라고 적었더니 멈췄어요. 기본값은 어디에 적어야 할까요?
3. 결제 창을 여는 일은 여는 것, 취소, 결과 받기 셋이고 테스트에서는 진짜 창을 열고 싶지 않아요. 무엇으로 적을까요?
4. 현재 시각이 필요해서 `expect fun now()`를 적으려고 해요. 그 전에 할 일은 무엇일까요?

> [!example]- 🧩 정답과 해설
> 1. 둘이에요. `jvmMain`에 하나, `webMain`에 하나면 세 타깃이 채워져요.
> 2. `expect` 쪽이에요. `actual`에 적으면 `'actual' function cannot have default argument values`로 멈춰요.
> 3. 인터페이스예요. 하는 일이 여럿이고 테스트에서 가짜를 끼워야 해요. 만드는 함수만 `expect`로 두거나 시작하는 곳에서 넘겨요.
> 4. 공통에 이미 있는지 찾는 일이에요. 표준 라이브러리의 `kotlin.time.Clock.System.now()`가 공통 코드에서 돼요.

## 12. 핵심 정리

`expect`는 공통의 약속, `actual`은 플랫폼의 몸이에요. 컴파일러가 이름과 타입과 패키지를 보고 짝을 짓고, 없으면 그 타깃의 컴파일을 멈춰요. 작은 함수에는 `expect`가 간단해요. 하는 일이 여럿이거나 바꿔 끼워야 하면 인터페이스로 받아요. 모양이 맞아도 결과는 다를 수 있으니 공통 테스트로 확인해요.

> [!note]- 🔎 이 노트에서 확인한 방법
> `printer`를 JVM, JS, Wasm에서 돌리고 공통 테스트 넷을 세 곳에서 통과시켰어요. 오류 문장은 일부러 틀리게 적은 모듈을 2.5.0으로 컴파일해 받았어요. JVM 결과물은 `javap`로 열어 봤어요. 네이티브는 2026-12-30에 `native-lab/printer`에서 맥용 `actual`을 이어 같은 테스트 넷을 통과시켰어요. 아이폰에서는 돌려 보지 않았어요.

## 이 개념이 쓰이는 코틀린 노트

- [[45-02_코드_공유_전략]] — 어디까지 공통에 둘지
- [[45-04_멀티플랫폼_테스트]] — 타깃마다 도는 테스트
- [[37-01_시각·날짜·시간대_개념]] — `expect` 없이 쓰는 공통 시계
