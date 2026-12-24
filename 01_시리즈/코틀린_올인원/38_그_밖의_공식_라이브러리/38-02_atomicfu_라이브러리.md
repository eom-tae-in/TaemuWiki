---
id: "38-02"
title: atomicfu 라이브러리
part: "[[38-00_그_밖의_공식_라이브러리_지도]]"
type: concept
level: 3
scope: platform
platforms: [common]
stability: beta
prereq:
  - "[[32-02_원자적_연산_API와_선택_기준]]"
related:
  - "[[32-03_Mutex와_Semaphore]]"
  - "[[40-08_JVM_성능_분석과_벤치마크]]"
  - "[[47-01_컴파일러_단계_개요]]"
aliases: [kotlinx-atomicfu, kotlinx.atomicfu, atomicfu 플러그인]
examples:
  - _examples/libraries/src/commonMain/kotlin/libs/VisitorCounter.kt
  - _examples/libraries/src/commonTest/kotlin/libs/VisitorCounterTest.kt
  - _examples/libraries/src/jvmMain/kotlin/libs/CopyCost.kt
  - _examples/libraries/src/jvmTest/kotlin/libs/CopyCostTest.kt
  - _examples/libraries/src/compileErrors/kotlin/libs/AtomicMisuse.kt
  - _examples/platform-jvm/bytecode-snapshots/2.5.0/atomic-shapes.txt
sources:
  - repo:kotlinx-atomicfu
  - kotlin-api:kotlin.concurrent.atomics
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/stdlib]
---

# 38-02. atomicfu 라이브러리 — 원자적 값의 객체를 컴파일할 때 없애요

> **한 줄 요약**: atomicfu는 원자적 값을 객체처럼 쓰게 해 주고, 컴파일러 플러그인이 그것을 **보통 필드로** 바꿔요. 객체가 아주 많은 라이브러리에서 메모리를 아껴요.

![[38-02_two-shapes.svg]]

- 쓰는 법은 표준 라이브러리의 원자적 값과 거의 같아요.
- 필드로 바꿀 수 있게 **돌려쓰지 못하게** 막는 규칙이 있어요.
- 앱을 만든다면 대개 필요 없어요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[32-02_원자적_연산_API와_선택_기준|원자적 연산]]의 뜻과 `compareAndSet`을 배웠어요.
> **이 노트**는 같은 일을 객체 없이 하는 라이브러리를 봐요.
> **다음**은 [[38-03_영속_컬렉션_라이브러리|영속 컬렉션]]이에요. 바꾸지 않고 나눠 쓰는 쪽으로 가요.
>
> 이 노트의 목표
> 1. atomicfu가 무엇을 아끼는지 숫자로 말할 수 있어요.
> 2. 플러그인을 붙이고 카운터를 만들어요.
> 3. 컴파일러가 막는 코드의 까닭을 설명해요.
>
> 읽는 시간 약 12분 · 회독 레벨 3

## 1. 왜 필요할까

`AtomicInteger`는 정수 하나를 담은 **객체**예요. 정수는 4바이트인데 객체로 감싸면 머리글이 붙어요.

카운터가 열 개라면 아무 일도 아니에요. 코루틴 라이브러리는 달라요. 코루틴마다 상태를 하나씩 두는데, 코루틴은 수십만 개가 될 수 있어요. 상태마다 객체가 하나 더 생기면 메모리도, 치우는 일도 늘어요.

## 2. 직관

사물함마다 자물쇠를 따로 사서 걸 수도 있고, 문에 자물쇠가 달린 사물함을 살 수도 있어요. 잠그는 능력은 같아요. 뒤쪽은 물건이 하나 줄어요.

atomicfu는 우리가 "자물쇠를 건 사물함"처럼 적은 코드를, 컴파일할 때 "자물쇠가 달린 사물함"으로 바꿔 줘요.

> [!tip] 🧩 비유가 깨지는 지점
> 따로 산 자물쇠는 떼어서 친구에게 줄 수 있어요. 문에 달린 자물쇠는 못 떼요. atomicfu의 값도 변수에 옮겨 담거나 함수에 넘기지 못해요(9절).

## 3. 정확한 정의

| 이름 | 하는 일 |
|---|---|
| `atomic(0)` | 원자적 값을 만들어요. 프로퍼티의 첫 값 자리에만 써요 |
| `value` | 읽거나 써요 |
| `incrementAndGet()` | 하나 늘리고 새 값을 줘요 |
| `update { … }` | 본 값에서 새 값을 계산해 바꿔요. 그새 바뀌었으면 다시 해요 |
| `loop { … }` | 값을 읽어 블록을 되풀이해요. 직접 빠져나와야 해요 |

표준 라이브러리는 `incrementAndFetch`처럼 `Fetch`로 끝나고, atomicfu는 자바처럼 `Get`으로 끝나요.

> [!warning] 🅱️ 베타 · atomicfu 0.33.0 — [kotlinx-atomicfu의 README](https://github.com/Kotlin/kotlinx-atomicfu)
> 0.33.0은 **베타**예요. 안에 있는 `kotlinx.atomicfu.locks`는 따로 실험적이에요. 원자적 배열은 이 버전에서 쓰지 말라는 표시가 붙었고, 표준 라이브러리의 배열을 권해요.

## 4. 가장 작은 예제

라이브러리만 더하면 안 되고 **Gradle 플러그인**을 붙여요.

```kotlin fragment
plugins { id("org.jetbrains.kotlinx.atomicfu") version "0.33.0" }
```

**코드: 가게 안의 손님을 세요.**

```kotlin title="VisitorCounter.kt" snippet="_examples/libraries/src/commonMain/kotlin/libs/VisitorCounter.kt#counter"
class VisitorCounter {
    private val inside = atomic(0)

    fun enter(): Int = inside.incrementAndGet()

    fun leave() = inside.update { now -> if (now > 0) now - 1 else 0 }
}
```

`leave()`는 0 아래로 내려가지 않게 계산해요. 보고, 계산하고, 바꾸는 일이 한 덩어리라서 다른 스레드가 끼어들면 다시 계산해요.

## 5. 실행 과정 따라가기

![[38-02_transform.svg]]

정말 상자가 사라졌는지 클래스 파일을 열어 봐요.

**결과: atomicfu로 만든 클래스에는 `int` 필드가 있어요.**

```text title="atomic-shapes.txt" snippet="_examples/platform-jvm/bytecode-snapshots/2.5.0/atomic-shapes.txt#VisitorCounter.header"
public final class libs.VisitorCounter {
  private volatile int inside$volatile;

  private static final java.util.concurrent.atomic.AtomicIntegerFieldUpdater inside$volatile$FU;
```

**결과: 표준 라이브러리로 만든 클래스에는 객체 필드가 있어요.**

```text title="atomic-shapes.txt" snippet="_examples/platform-jvm/bytecode-snapshots/2.5.0/atomic-shapes.txt#StandardCounter.header"
public final class libs.StandardCounter {
  private final java.util.concurrent.atomic.AtomicInteger inside;
```

`AtomicIntegerFieldUpdater`는 "이 클래스의 저 필드를 원자적으로 바꾸는 도구"예요. `static`이라서 카운터가 백만 개여도 하나뿐이에요.

**코드: 카운터 하나가 몇 바이트인지 재요.**

```kotlin title="CopyCost.kt" snippet="_examples/libraries/src/jvmMain/kotlin/libs/CopyCost.kt#counter-size"
fun bytesPerCounter(): Pair<Long, Long> {
    val count = 100_000
    val fields = arrayOfNulls<VisitorCounter>(count)
    val objects = arrayOfNulls<StandardCounter>(count)
    val asField = allocatedBytes { repeat(count) { fields[it] = VisitorCounter() } }
    val asObject = allocatedBytes { repeat(count) { objects[it] = StandardCounter() } }
    return asField / count to asObject / count
}
```

JDK 21에서 재니 16바이트와 32바이트였어요. 백만 개라면 16MB 차이예요.

## 6. 내부에서는

바꾸는 방법이 둘이에요.

- **컴파일러 플러그인**: 컴파일하는 동안 바꿔요.
- **클래스 파일 고치기**: 컴파일이 끝난 클래스 파일을 열어 고쳐요. 옛 방식이에요.

0.33.0의 Gradle 플러그인은 따로 켜지 않으면 JVM에서 **옛 방식**을 써요. 아래 설정으로 컴파일러 플러그인을 켜요.

```properties fragment
kotlinx.atomicfu.enableJvmIrTransformation=true
```

> [!note]- ⚙️ 구현 세부 · Kotlin 2.5.0 — [Atomicfu compiler plugin](https://github.com/Kotlin/kotlinx-atomicfu)
> Native와 JS에도 비슷한 이름의 설정이 있어요. README는 JS에서 보통 값으로 바꾼다고 적어요. 그런데 우리가 돌려 본 2.5.0과 0.33.0의 조합에서는 설정을 켜도 JS 결과물에 상자가 그대로 남았어요. 동작은 맞고 아끼는 효과만 없었어요.

자바스크립트는 스레드 하나로 돌아서 상자가 남아도 답은 틀리지 않아요.

## 7. 다른 개념과의 관계

- **[[32-02_원자적_연산_API와_선택_기준|표준 라이브러리의 원자적 값]]**: 뜻이 같아요. 다른 것은 메모리의 모양과 이름이에요.
- **[[32-03_Mutex와_Semaphore|Mutex]]**: 값 둘을 함께 지켜야 하면 원자적 값으로는 안 돼요.
- **[[47-01_컴파일러_단계_개요|컴파일러의 단계]]**: 플러그인이 컴파일러의 가운데 단계에 끼어들어 코드를 바꿔요.

## 8. 실전 판단 기준과 대안

![[38-02_choose.svg]]

바깥에 값을 보여 줘야 하면 위임을 써요. 원자적 값은 숨기고 읽는 길만 열어요.

**코드: 자리가 찰 때까지만 앉혀요.**

```kotlin title="VisitorCounter.kt" snippet="_examples/libraries/src/commonMain/kotlin/libs/VisitorCounter.kt#seats"
class SeatMap(private val limit: Int) {
    private val _taken = atomic(0)
    val taken: Int by _taken

    fun sit(): Boolean = _taken.addUpTo(limit)

    private inline fun AtomicInt.addUpTo(max: Int): Boolean {
        loop { now ->
            if (now >= max) return false
            if (compareAndSet(now, now + 1)) return true
        }
    }
}
```

- `by _taken`은 `taken`을 읽을 때 `_taken`의 값을 읽게 해요.
- `addUpTo`는 `private inline`이라서 플러그인이 풀어낼 수 있어요.

**코드: 여덟 스레드가 만 번씩 들어와요.**

```kotlin title="CopyCostTest.kt" snippet="_examples/libraries/src/jvmTest/kotlin/libs/CopyCostTest.kt#threads"
val counter = VisitorCounter()
val seats = SeatMap(limit = 500)
Executors.newFixedThreadPool(8).run {
    repeat(8) {
        execute { repeat(10_000) { counter.enter(); seats.sit() } }
    }
    shutdown()
    assertTrue(awaitTermination(10, TimeUnit.SECONDS))
}
assertEquals(80_001, counter.enter())
assertEquals(500, seats.taken)
```

손님은 한 명도 빠지지 않고, 자리는 500에서 멈춰요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "객체처럼 보이니 객체처럼 넘기면 된다."** 컴파일이 끝나면 없는 객체라서 컴파일러가 막아요.

**코드: 네 가지 실수를 한 번에 봐요.**

```kotlin title="AtomicMisuse.kt" snippet="_examples/libraries/src/compileErrors/kotlin/libs/AtomicMisuse.kt#misuse"
class Desk {
    private val waiting = atomic(0)
    val shown = atomic(0) // ❌ 컴파일 오류(PUBLIC_ATOMICS_ARE_FORBIDDEN)

    fun call(): Int {
        val copy = waiting // ❌ 컴파일 오류(ATOMIC_LOCALS_ARE_FORBIDDEN, ATOMIC_PROPERTY_ACCESS_WITHOUT_OPERATION)
        return copy.decrementAndGet()
    }

    fun pass() = bump(waiting) // ❌ 컴파일 오류(ATOMIC_PROPERTY_ACCESS_WITHOUT_OPERATION)
}

fun bump(number: AtomicInt): Int = number.incrementAndGet() // ❌ 컴파일 오류(ATOMIC_VALUE_PARAMETERS_ARE_FORBIDDEN)
```

- 공개하면 다른 모듈이 상자를 찾는데, 상자가 없어요.
- 지역 변수나 매개변수에 담으려면 상자가 있어야 해요.

> [!warning] ⚠️ 함정: 옛 방식에서는 컴파일이 통과해요
> 위의 검사는 컴파일러 플러그인이 해요. 켜지 않은 프로젝트에서는 같은 실수가 더 늦게, 더 알기 어려운 오류로 나타나요.

**오해 2 — "atomicfu가 더 빠르다."** 아끼는 것은 객체와 메모리예요. 여러 스레드가 값 하나에 몰리면 어느 쪽이든 느려요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 객체가 몇 개나 생기는지 먼저 세요. 천 개라면 16KB를 아끼려고 플러그인을 하나 들이는 셈이에요.
- **안전성**: 원자적인 것은 연산 하나예요. `if (count.value < 10) count.incrementAndGet()`은 두 연산이라 틈이 있어요.
- **유지보수**: 빌드에 플러그인이 하나 늘면 코틀린을 올릴 때 확인할 것도 하나 늘어요. Maven은 0.34.0부터 지원하지 않는다고 예고했어요.

## 11. 확인 문제

1. 앱의 "좋아요" 수를 세는 카운터가 하나 있어요. atomicfu를 들일까요?
2. `val copy = waiting`은 왜 막을까요?
3. `if (seats.value < limit) seats.incrementAndGet()`에서 자리가 넘칠 수 있는 까닭은 무엇일까요?

> [!example]- 🧩 정답과 해설
> 1. 아니에요. 객체 하나를 아끼려고 플러그인을 들일 까닭이 없어요. 표준 라이브러리의 `AtomicInt`나 자바의 `AtomicInteger`로 충분해요.
> 2. 컴파일이 끝나면 `waiting`은 객체가 아니라 `int` 필드예요. 변수에 담으면 필드가 아니라 숫자의 사본이 되어 원래 것을 못 바꿔요.
> 3. 두 스레드가 함께 499를 보고 둘 다 늘릴 수 있어요. 본 값이 그대로일 때만 바꾸는 `compareAndSet`이나 `update`로 묶어요.

## 12. 핵심 정리

atomicfu는 원자적 값을 필드로 바꿔 객체를 아끼는 라이브러리예요. 그래서 `private val`로 두고, 담거나 넘기지 않고, 바로 연산해요. 객체가 수십만 개인 라이브러리에서 값을 하고, 보통의 앱에는 표준 라이브러리나 자바의 원자적 타입이 알맞아요.

## 이 개념이 쓰이는 코틀린 노트

- [[32-02_원자적_연산_API와_선택_기준]] — 원자적 연산의 뜻
- [[38-07_공식_라이브러리_목록과_안정성]] — 베타 라이브러리를 들일 때의 기준
