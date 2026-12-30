---
id: "43-03"
title: Native 메모리 관리
part: "[[43-00_Kotlin_Native_지도]]"
type: concept
level: 3
scope: platform
platforms: [native]
stability: stable
since: "1.7.20"
prereq:
  - "[[43-01_Native_실행_모델]]"
  - "[[02-03_객체_수명과_가비지_컬렉션]]"
related:
  - "[[40-07_JVM_메모리와_GC]]"
  - "[[43-06_Objective-C·Swift_상호운용]]"
  - "[[39-02_언어_보장과_플랫폼_차이]]"
aliases: [네이티브 GC, CMS, 동시 마크 스윕, ARC, 참조 계수, WeakReference, autoreleasepool, 순환 참조 누수]
examples:
  - _examples/native-lab/memory/build.gradle.kts
  - _examples/native-lab/memory/src/nativeMain/kotlin/Orders.kt
  - _examples/native-lab/memory/src/nativeMain/kotlin/Main.kt
  - _examples/native-lab/memory/src/nativeTest/kotlin/LeakTest.kt
  - _examples/native-lab/memory/src/nativeTest/kotlin/CycleTest.kt
sources:
  - kotlin-docs:native-memory-manager
  - kotlin-docs:native-arc-integration
  - kotlin-docs:native-binary-options
  - kotlin-docs:native-migration-guide
checked_kotlin: "2.5.0"
checked_on: 2026-12-30
status: review
tags: [kotlin/native]
---

# 43-03. Native 메모리 관리 — 못 닿는 것만 치워요

> **한 줄 요약**: 네이티브도 안 쓰는 객체를 **알아서 치워요**. 다만 어딘가에서 아직 가리키는 객체는 못 치우고, Swift와 서로 가리키는 고리는 풀지 못해요.

![[43-03_reach.svg]]

- 치우는 일은 다른 스레드가 해요. 내 코드는 아주 잠깐씩만 멈춰요.
- 메모리가 새는 까닭은 대개 JVM과 같아요. 전역 목록에서 안 뺀 것이에요.
- 치우는 때는 정해져 있지 않아요. Swift처럼 "마지막 참조가 사라진 순간"이 아니에요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 실행 파일 안에 [[43-01_Native_실행_모델|메모리를 치우는 런타임]]이 들어 있는 것을 봤어요.
> **이 노트**는 그 런타임이 무엇을 언제 치우고, 무엇을 못 치우는지 봐요.
> **다음**은 [[43-04_Native의_동시성|여러 스레드]]가 같은 객체를 쓸 때예요.
>
> 이 노트의 목표
> 1. 객체가 남는지 치워지는지 참조를 따라가 말할 수 있어요.
> 2. 새는 객체를 잡는 테스트를 쓸 수 있어요.
> 3. Swift와 코틀린에 걸친 고리를 알아보고 끊을 수 있어요.
>
> 읽는 시간 약 17분 · 회독 레벨 3

## 1. 왜 필요할까

주문 화면을 열고 닫기를 되풀이했더니 아이폰이 점점 느려지다 앱이 꺼졌어요. 코틀린은 메모리를 알아서 치운다고 했는데요.

치우는 쪽도 규칙이 있어요. **아직 쓸 수 있는 객체는 치우지 않아요.** 내 눈에는 닫힌 화면이라도, 어느 목록에 남아 있으면 "아직 쓸 수 있는 것"이에요.

## 2. 직관

문 닫은 뒤의 카페를 떠올려요.

- 청소하는 사람은 손님이 앉은 자리에서 시작해요. 손님이 든 컵, 그 컵이 놓인 쟁반에 "쓰는 중" 스티커를 붙여요.
- 스티커가 없는 것은 전부 치워요. 물건 하나하나에 "버려도 되나요?"를 묻지 않아요.
- 손님이 자리에 두고 간 가방은 못 치워요. 자리표에 이름이 남아 있으니까요.

> [!tip] 🧩 비유가 깨지는 지점
> 카페는 문을 닫고 청소해요. 네이티브는 손님이 있는 동안 옆에서 치워요. 그래서 스티커를 붙이는 사이에 새로 온 컵까지 챙기는 장치가 따로 있어요.

## 3. 정확한 정의

- **추적형 가비지 컬렉션(tracing GC)**: 전역 변수와 지금 쓰는 지역 변수에서 출발해, 따라갈 수 있는 객체에 표시하고 나머지를 치워요.
- **동시 마크 스윕(CMS)**: 표시하는 일(mark)과 치우는 일(sweep)을 앱의 스레드와 **동시에** 해요.
- **참조 계수(ARC)**: Swift와 Objective-C의 방식이에요. 나를 가리키는 수를 세다가 0이 되면 그 자리에서 치워요.

![[43-03_concurrent.svg]]

> [!info] 🍎 플랫폼: Native — [메모리 관리](https://kotlinlang.org/docs/native-memory-manager.html)
> 객체는 스레드들이 함께 쓰는 힙에 있고 어느 스레드에서나 닿을 수 있어요. 지금의 GC는 세대를 나누지 않는 동시 마크 스윕이고, 메모리가 늘어난 정도나 시간을 보고 따로 도는 스레드에서 시작해요.

> [!note]- 🕰️ 버전별 변화 (2.4.0까지)
> - **1.7.20**: 지금의 메모리 관리자가 기본이 됐어요.
> - **1.9.20**: 옛 관리자가 없어졌어요. 객체를 얼려야 나눌 수 있던 [[43-04_Native의_동시성|시절의 이야기]]예요.
> - **2.4.0**: 동시 마크 스윕이 기본이 됐어요. 그전에는 표시하는 동안 모두 멈췄어요.

## 4. 가장 작은 예제

**코드: 화면이 새 주문을 받아 보려고 자기를 등록해요.**

```kotlin title="Orders.kt" snippet="_examples/native-lab/memory/src/nativeMain/kotlin/Orders.kt#screen"
class Order(val number: Int, val lines: List<String>)

/** 화면이 새 주문을 받아 보려고 자기를 등록한다 */
object OrderFeed {
    private val screens = mutableListOf<Screen>()
    fun open(screen: Screen) { screens += screen }
    fun close(screen: Screen) { screens -= screen }
}

class Screen { val orders = List(1_000) { Order(it, listOf("라떼 $it")) } }
```

닫을 때 `close`를 깜빡하면 `OrderFeed`가 화면을 계속 가리켜요. 화면이 든 주문 1,000개도 함께 남아요.

**코드: 정말 치워졌는지 테스트로 물어봐요.**

```kotlin title="LeakTest.kt" snippet="_examples/native-lab/memory/src/nativeTest/kotlin/LeakTest.kt#leak"
private fun visit(closes: Boolean): WeakReference<Screen> {
    val screen = Screen()
    OrderFeed.open(screen)
    if (closes) OrderFeed.close(screen)
    return WeakReference(screen)
}

@Test
fun closedScreenIsCollected() {
    val screen = visit(closes = true)
    GC.collect()
    assertNull(screen.value)
}

@Test
fun forgottenScreenStays() {
    val screen = visit(closes = false)
    GC.collect()
    assertNotNull(screen.value)
}
```

`WeakReference`는 가리키지만 붙잡지는 않는 참조예요. 객체가 치워지면 `value`가 `null`이 돼요. 두 테스트가 모두 통과해요. **닫은 화면은 사라지고, 잊은 화면은 남아요.**

화면을 만드는 일을 `visit`으로 따로 뺀 까닭이 있어요. 테스트 함수의 지역 변수가 화면을 들고 있으면, 그것도 "지금 쓰는 것"이라 안 치워져요.

## 5. 실행 과정 따라가기

주문 500만 개를 만들고 마지막 10만 개만 남기는 일을 시켜 봤어요.

**코드: 바쁜 하루예요.**

```kotlin title="Main.kt" snippet="_examples/native-lab/memory/src/nativeMain/kotlin/Main.kt#busy"
/** 오백만 잔을 만들고 마지막 십만 잔만 들고 있는다 */
fun busyDay(): Int {
    val recent = ArrayDeque<Order>()
    repeat(5_000_000) { number ->
        recent.addLast(Order(number, listOf("라떼")))
        if (recent.size > 100_000) recent.removeFirst()
    }
    return recent.sumOf { it.lines.size }
}
```

**코드: 청소할 때마다 기록을 남기게 켜요.**

```kotlin title="build.gradle.kts" snippet="_examples/native-lab/memory/build.gradle.kts#log"
binaries.executable("log", listOf(RELEASE)) {
    entryPoint = "main"
    freeCompilerArgs += "-Xruntime-logs=gc=info"
}
```

**결과: 두 번째 청소의 기록이에요. 앞머리와 몇 줄은 뺐어요.**

```text title="표준 오류로 나온 GC 로그"
Epoch #2: Started. Time since last GC 3053 microseconds.
Epoch #2: Mark: 238407 objects.
Epoch #2: Sweep: swept 82607 objects, kept 238407 objects
Epoch #2: Mutators pause time #1: 169 microseconds.
Epoch #2: Mutators pause time #2: 105 microseconds.
Epoch #2: Finished. Total GC epoch time is 6907 microseconds.
```

1. 23만여 개에 "쓰는 중" 표시를 했어요.
2. 표시가 없는 8만여 개를 치웠어요.
3. 청소는 6.9ms 걸렸지만, 내 코드가 멈춘 것은 0.169ms와 0.105ms예요.

72번의 청소를 모아 보니 멈춤의 가운데 값이 0.011ms와 0.015ms, 가장 긴 것이 0.173ms였어요. 화면 한 장을 그리는 16ms에 견주면 아주 짧아요.

그런데 로그에는 이런 줄도 있었어요. `Pausing the mutators until epoch 2 is done`. **쓰레기를 너무 빨리 만들면** 청소가 따라잡을 때까지 내 코드를 세워요. 메모리가 끝없이 늘지 않게 막는 장치예요. 짧은 멈춤만 믿고 한꺼번에 객체를 쏟아 내면 여기서 느려져요.

## 6. 내부에서는

청소 방법은 빌드할 때 고를 수 있어요.

**코드: 같은 프로그램을 네 가지로 만들어요.**

```kotlin title="build.gradle.kts" snippet="_examples/native-lab/memory/build.gradle.kts#gc"
for (gc in listOf("cms", "pmcs", "stwms", "noop")) {
    binaries.executable(gc, listOf(RELEASE)) {
        entryPoint = "main"
        binaryOption("gc", gc)
    }
}
```

![[43-03_kinds.svg]]

> [!note]- ⚙️ 구현 세부 · Kotlin 2.5.0 — GC 네 종류의 비교, `_examples/native-lab/memory`
> 이 일에서는 `pmcs`가 기본보다 조금 빨랐어요. 쓰레기만 쏟아 내는 프로그램이라, 동시에 치우는 이점보다 따라잡느라 멈춘 시간이 컸던 것으로 보여요. 까닭까지 재지는 않았어요. 화면이 있는 앱에서는 멈춤이 짧은 쪽이 중요해요. 문서는 문제가 있을 때 `kotlin.native.binary.gc=pmcs`로 되돌려 보라고 해요.

`noop`은 아예 안 치워요. 두 배 넘게 빠르지만 메모리를 769MB나 썼어요. 금방 끝나는 도구나 시험에만 써요.

## 7. 다른 개념과의 관계

아이폰 앱에서는 두 방식이 한 프로그램에 함께 있어요.

![[43-03_arc.svg]]

- Swift 객체를 코틀린에 건네면, **코틀린의 다음 청소 때까지** 살아 있어요. Swift의 `deinit`이 늦게 불려요.
- 코틀린끼리 서로 가리키는 고리는 풀려요. 그런데 고리에 Swift나 Objective-C 객체가 하나라도 끼면 안 풀려요.

**코드: 고리 둘을 만들고 청소를 시켜요.**

```kotlin title="CycleTest.kt" snippet="_examples/native-lab/memory/src/nativeTest/kotlin/CycleTest.kt#cycle"
class Box { var inside: Any? = null }

private fun kotlinCycle(): WeakReference<Box> {
    val box = Box()
    box.inside = Box().also { it.inside = box }
    return WeakReference(box)
}

private fun appleCycle(): WeakReference<Box> {
    val box = Box()
    box.inside = NSMutableArray().also { it.addObject(box) }
    return WeakReference(box)
}

@Test
fun kotlinCycleIsCollected() {
    val box = kotlinCycle()
    GC.collect()
    assertNull(box.value)
}

@Test
fun appleCycleStays() {
    val box = appleCycle()
    repeat(3) { GC.collect() }
    assertNotNull(box.value)
}
```

`NSMutableArray`는 애플의 목록이에요. 상자가 목록을 들고 목록이 상자를 들어요. 세 번을 치워도 상자가 남았어요. 코틀린은 애플 객체의 속을 볼 수 없어서 "누가 아직 쓰나 보다" 하고 둬요.

- **[[40-07_JVM_메모리와_GC|JVM의 GC]]**: 찾아서 치우는 생각은 같아요. JVM은 젊은 객체와 늙은 객체를 나누고, 고를 수 있는 종류도 훨씬 많아요.

## 8. 실전 판단 기준과 대안

| 상황 | 할 일 |
|---|---|
| 화면이 이벤트를 받아 봐요 | 닫을 때 빼는 코드를 함께 써요. 코루틴이면 스코프를 취소해요 |
| 코틀린이 Swift 객체를, 그 객체가 코틀린을 가리켜요 | 한쪽을 약한 참조로 바꿔요 |
| 반복문에서 애플 함수를 수없이 불러요 | 반복문의 몸통을 `autoreleasepool { }`로 감싸요 |
| 메모리가 늘기만 해요 | GC 로그의 `kept`가 자라는지 봐요 |
| 파일이나 연결을 닫아야 해요 | GC에 맡기지 말고 [[19-04_자원_관리와_use\|`use`]]로 닫아요 |

옵션부터 만지지 말고 **무엇이 붙잡고 있는지**부터 찾아요. 새는 것은 어떤 GC로도 안 치워져요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "GC가 있으니 메모리는 안 샌다."** GC는 못 닿는 것만 치워요. 닿는데 안 쓰는 것이 새는 메모리예요.

**오해 2 — "`GC.collect()`를 자주 부르면 메모리가 준다."** 새는 것은 그대로이고 일만 늘어요. 직접 부르는 자리는 테스트예요.

> [!warning] ⚠️ 함정: 메모리 크기를 비교하는 누수 테스트
> 공식 문서에는 청소 전후의 크기가 같은지 보는 예제가 있어요. 이 노트의 화면으로 그대로 해 보니, 새지 않는데도 3,538,944바이트와 2,359,296바이트로 달라서 실패했어요. 크기는 덩어리째 재어져 앞선 일의 영향을 받아요. 약한 참조가 비었는지 묻는 쪽이 흔들리지 않아요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 크기가 큰 객체보다 수가 많은 객체가 힘들어요. 표시할 것이 늘어요.
- **안전성**: 치워지는 시점에 기대는 코드를 쓰지 않아요. `deinit`에서 저장하는 Swift 코드는 코틀린을 거치면 늦어져요.
- **유지보수**: GC 옵션을 바꿨다면 까닭과 잰 값을 빌드 파일 옆에 적어 둬요. 코틀린을 올릴 때마다 다시 재요.

## 11. 확인 문제

1. 화면을 닫을 때 `OrderFeed.close(this)`를 불렀는데도 화면이 남아요. 더 볼 곳은 어디일까요?
2. 코틀린 객체 둘이 서로를 가리켜요. 아무도 안 쓰면 치워질까요?
3. 코틀린 화면 상태가 Swift의 델리게이트를 들고, 델리게이트가 화면 상태를 들어요. 어떻게 될까요?
4. GC 로그에서 `kept`가 청소할 때마다 1만씩 늘어요. 무슨 뜻일까요?

> [!example]- 🧩 정답과 해설
> 1. 그 화면을 가리키는 다른 곳이에요. 취소하지 않은 코루틴, 전역 캐시, 넘겨준 람다가 흔해요.
> 2. 치워져요. 출발점에서 닿지 않으면 고리째 치워요.
> 3. 안 치워져요. 애플 객체가 낀 고리예요. Swift 쪽을 `weak`로 두거나 코틀린 쪽을 약한 참조로 바꿔요.
> 4. 닿을 수 있는 객체가 계속 쌓이고 있어요. 새는 것인지, 원래 늘어야 하는 자료인지 확인해요.

## 12. 핵심 정리

네이티브의 GC는 출발점에서 닿는 객체에 표시하고 나머지를 옆 스레드에서 치워요. 멈춤은 아주 짧지만, 쓰레기를 너무 빨리 만들면 따라잡을 때까지 세워요. 새는 메모리는 닿는데 안 쓰는 객체이고, 약한 참조로 테스트할 수 있어요. Swift와는 저절로 맞물리지만, 애플 객체가 낀 고리는 직접 끊어야 해요.

> [!note]- 🔎 이 노트에서 확인한 방법
> M1 맥에서 2.5.0의 배포용 빌드로 쟀어요. 시간과 메모리는 세 번의 가운데 값이고, 멈춤은 로그 한 번의 청소 72번을 모은 것이에요. 고리와 누수는 테스트로 남겼어요. Swift의 `deinit`이 늦어지는 것과 `autoreleasepool`은 공식 문서로 확인하고 직접 재지 않았어요.

## 이 개념이 쓰이는 코틀린 노트

- [[43-08_Native_디버깅과_프로파일링]] — 메모리가 늘 때 보는 도구
- [[45-03_iOS_앱_연동]] — 화면이 닫힐 때 수집을 멈추기
- [[59-03_수명_주기_연동_스코프]] — 안드로이드의 같은 문제
