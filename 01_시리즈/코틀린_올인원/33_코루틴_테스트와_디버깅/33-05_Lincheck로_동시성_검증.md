---
id: "33-05"
title: Lincheck로 동시성 검증
part: "[[33-00_코루틴_테스트와_디버깅_지도]]"
type: concept
level: 3
scope: platform
platforms: [jvm]
stability: stable
prereq:
  - "[[32-02_원자적_연산_API와_선택_기준]]"
  - "[[32-05_플랫폼별_메모리_모델]]"
related:
  - "[[04-05_공유_상태와_경쟁_조건]]"
  - "[[33-01_runTest와_가상_시간]]"
aliases: [Lincheck, 린체크, 모델 체킹, model checking, 선형화 가능성, linearizability, 스레드 인터리빙]
examples:
  - _examples/concurrency/src/jvmTest/kotlin/conc/testing/LincheckTest.kt
  - _examples/concurrency/src/commonMain/kotlin/conc/sharing/Atomics.kt
sources:
  - kotlin-docs:lincheck-guide
  - kotlin-docs:lincheck-model-checking
  - kotlin-docs:lincheck-testing-strategies
  - kotlin-docs:lincheck-data-structures
  - kotlin-docs:lincheck-kmp
  - repo:lincheck-4.0
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/coroutines]
---

# 33-05. Lincheck로 동시성 검증 — 겹치는 순서를 도구가 골라 돌려요

> **한 줄 요약**: Lincheck는 스레드가 바뀌는 자리를 직접 정해 가며 코드를 여러 번 돌려서, 어쩌다 한 번 나는 동시성 버그를 찾고 틀린 순서까지 적어 줘요.

![[33-05_explore.svg]]

- JetBrains가 만드는 **JVM용** 테스트 도구예요. 4.0 기준으로 썼어요.
- 코드 조각을 통째로 시험하거나, 자료구조의 연산만 알려 주고 시나리오를 맡겨요.
- 통과는 "정해 둔 만큼 찾아봤는데 없었다"예요. 증명이 아니에요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 스레드 하나로 도는 `runTest`와 디버깅 도구를 배웠어요.
> **이 노트**는 스레드가 여럿이라 나는 버그를 일부러 만들어 내는 방법을 다뤄요.
> **다음**은 이 파트를 모아 푸는 [[33-99_코루틴_테스트와_디버깅_복습|복습]]이에요.
>
> 이 노트의 목표
> 1. 동시 실행 코드를 Lincheck로 시험하고 보고서를 읽을 수 있어요.
> 2. "선형화 가능성"이 무엇을 견주는지 설명할 수 있어요.
> 3. Lincheck가 못 찾는 것을 말할 수 있어요.
>
> 읽는 시간 약 18분 · 회독 레벨 3

## 1. 왜 필요할까

[[32-02_원자적_연산_API와_선택_기준|32-02]]에서 방문자 세기가 틀리는 것을 보려고 십만 번을 더했어요. 버그가 확실히 드러날 때까지 **많이** 돌린 거예요. 겹치는 틈이 더 좁은 코드라면 십만 번을 통과하고도 배포한 날 틀려요.

틀린 것을 봤다 해도 까닭은 안 알려 줘요. "100000이 아니라 78279"에서 어느 줄이 겹쳤는지는 알 수 없어요.

## 2. 직관

비밀번호 자물쇠를 생각해요. 아무 번호나 자꾸 돌려 보면 언젠가 열릴 수도 있어요. 000부터 차례로 돌리면 결국 찾고, 열린 번호가 무엇인지도 알아요.

스레드가 겹치는 순서도 "어디서 갈아타는가"의 조합이에요. 조합이 적으면 다 해 볼 수 있어요. Lincheck가 갈아타는 자리를 쥐고 하나씩 돌려 봐요.

## 3. 정확한 정의

**모델 체킹**은 가능한 실행 순서를 도구가 골라 가며 돌려 보고 틀린 것을 찾는 방법이에요.

> [!quote] 📜 명세 — [Lincheck 문서 · Model checking](https://kotlinlang.org/docs/lincheck-model-checking.html)
> 공유 메모리를 읽고 쓰는 곳, 잠그고 푸는 곳에 스레드를 바꾸는 명령을 끼워 넣어요. 입력이 같으면 결과도 같고, 살펴보는 순서의 수는 정해진 한도까지예요.

테스트 소스셋에만 넣어요. 멀티플랫폼 프로젝트라면 `jvmTest`예요.

```kotlin fragment
jvmTest.dependencies { implementation("org.jetbrains.lincheck:lincheck:4.0") }
```

3.0부터 패키지와 좌표가 `org.jetbrains.lincheck`로 바뀌었어요. `org.jetbrains.kotlinx.lincheck`로 시작하는 글은 그 전의 것이에요.

## 4. 가장 작은 예제

**코드: 두 스레드가 한 번씩만 더해요**

```kotlin title="LincheckTest.kt" snippet="_examples/concurrency/src/jvmTest/kotlin/conc/testing/LincheckTest.kt#counter"
private fun countTogether() = Lincheck.runConcurrentTest {
    var visitors = 0
    val first = thread { visitors++ }
    val second = thread { visitors++ }
    first.join()
    second.join()
    assertEquals(2, visitors)
}
```

십만 번이 아니라 두 번이에요. 보통 테스트라면 거의 통과할 코드인데 Lincheck는 약 0.1초 만에 실패를 찾았어요(JDK 21, Apple M1).

**결과: 틀린 순서를 적어 줘요 (본문 스레드의 칸은 줄였어요)**

```text fragment
AssertionFailedError: expected: <2> but was: <1>
|    Thread 1    |    Thread 2    |
|                |   visitors ➜ 0 |
|                |   switch       |
|   visitors ➜ 0 |                |
|   visitors = 1 |                |
|                |   visitors = 1 |
```

## 5. 실행 과정 따라가기

위에서 아래로 시간이 흘러요. `➜`는 읽기, `=`은 쓰기, `switch`는 스레드를 갈아탄 자리예요.

![[33-05_lost-visitor.svg]]

1. 스레드 2가 0을 읽어요. 여기서 Lincheck가 스레드를 바꿨어요.
2. 스레드 1이 0을 읽고 1을 써요. 할 일을 다 했어요.
3. 스레드 2가 돌아와서 **아까 읽은 0**에 1을 더해 1을 써요.
4. 둘이 더했는데 1이에요.

[[04-05_공유_상태와_경쟁_조건|4 파트]]에서 손으로 그렸던 표를 도구가 그려 줬어요. 같은 테스트를 다시 돌려도 같은 순서가 나오니 고친 다음 확인하기도 쉬워요.

## 6. 내부에서는

### 자료구조는 연산만 알려 줘요

자리를 파는 클래스를 시험하려면 "누가 먼저 몇 번 부를지"를 정해야 해요. 이것도 맡길 수 있어요.

**코드: 확인과 빼기가 떨어져 있어요**

```kotlin title="LincheckTest.kt" snippet="_examples/concurrency/src/jvmTest/kotlin/conc/testing/LincheckTest.kt#plain-seats"
class PlainSeats(private var left: Int) {
    fun take(): Boolean {
        if (left == 0) return false
        left--
        return true
    }
}
```

**코드: 시험할 연산에 표시만 해요**

```kotlin title="LincheckTest.kt" snippet="_examples/concurrency/src/jvmTest/kotlin/conc/testing/LincheckTest.kt#structure"
class PlainSeatsStructure {
    private val seats = PlainSeats(2)

    @Operation
    fun take() = seats.take()
}
```

`Lincheck.runConcurrentTest(PlainSeatsStructure::class)`를 부르면 시나리오를 무작위로 만들어 돌리고, 실패하면 가장 짧게 줄여 보여 줘요. 두 자리짜리를 세 번 판 시나리오가 나왔어요.

![[33-05_one-line.svg]]

정답을 적지 않았는데 틀린 것을 어떻게 알까요? 나온 결과를 **한 명씩 차례로 불렀을 때** 나올 수 있는지 견줘요. 이 성질이 **선형화 가능성**(linearizability)이에요. 어떤 차례로도 못 만드는 결과면 실패예요.

같은 시험을 [[32-02_원자적_연산_API와_선택_기준|32-02]]의 `SeatCounter`로 바꾸면 통과해요.

### 안 보이는 값도 찾을 수 있어요

기본 모델 체킹은 쓴 값이 바로 보인다고 가정해요. 그래서 [[32-05_플랫폼별_메모리_모델|`@Volatile`을 빠뜨린 버그]]는 통과해요. 4.0부터는 느슨한 자바 메모리 모델도 흉내 내요.

**코드: 값을 채우고 준비됐다고 알려요**

```kotlin title="LincheckTest.kt" snippet="_examples/concurrency/src/jvmTest/kotlin/conc/testing/LincheckTest.kt#boxes"
interface Box {
    fun put(value: Int)

    /** 준비됐으면 값을, 아니면 -1을 준다 */
    fun take(): Int
}

class PlainBox : Box {
    private var value = 0
    private var isReady = false
    override fun put(value: Int) { this.value = value; isReady = true }
    override fun take() = if (isReady) value else -1
}

class SafeBox : Box {
    private var value = 0
    @Volatile private var isReady = false
    override fun put(value: Int) { this.value = value; isReady = true }
    override fun take() = if (isReady) value else -1
}
```

**코드: 메모리 모델을 골라요**

```kotlin title="LincheckTest.kt" snippet="_examples/concurrency/src/jvmTest/kotlin/conc/testing/LincheckTest.kt#publication"
private fun publish(isVolatile: Boolean) = Lincheck.runConcurrentTest(memoryModel = MemoryModel.RelaxedJava) {
    val box = if (isVolatile) SafeBox() else PlainBox()
    var seen = -1
    val writer = thread { box.put(42) }
    val reader = thread { seen = box.take() }
    writer.join()
    reader.join()
    check(seen != 0)
}
```

| 상자 | 기본 | `RelaxedJava` |
|---|---|---|
| `PlainBox` | 통과 | 실패. 준비됐다는데 값이 0이에요 |
| `SafeBox` (`@Volatile`) | 통과 | 통과 |

> [!note]- ⚙️ 구현 세부 · Kotlin 2.5.0 · Lincheck 4.0 — [4.0 릴리스 노트](https://github.com/JetBrains/lincheck/releases/tag/lincheck-4.0)
> 느슨한 모델은 순서만 다르고 결과가 같은 실행을 묶어 건너뛰는 새 알고리즘(동적 부분 순서 축소)을 쓰고, `MemoryModel.RelaxedJava`를 고르면 저절로 켜져요. 문서의 모델 체킹 설명에는 아직 "순차 일관성만 가정한다"고 적혀 있어서, 이 기능은 릴리스 노트와 위의 실행 결과로 확인했어요(2026-12-24).

## 7. 다른 개념과의 관계

- [[33-01_runTest와_가상_시간]]: `runTest`는 **시간**을, Lincheck는 **스레드가 바뀌는 자리**를 손에 쥐어요.
- [[32-03_Mutex와_Semaphore]]: 자물쇠를 엇갈려 잡아 멈추는 것도 교착으로 보고해요.
- [[31-01_채널_기초]]: `kotlinx.coroutines`의 채널 같은 자료구조도 Lincheck로 시험해요.

## 8. 실전 판단 기준과 대안

| 상황 | 고를 것 |
|---|---|
| `Mutex`나 `StateFlow`로 충분한 앱 코드 | 필요 없어요. 만든 쪽이 이미 시험했어요 |
| 원자적 연산으로 직접 만든 자료구조 | 모델 체킹 |
| 연산이 길어 모델 체킹이 느려요 | 부하 시험(`stress()`). 빠르지만 순서는 안 알려 줘요 |
| 기다림과 취소의 순서 | `runTest` |

직접 만든 자료구조가 없다면 이 도구를 쓸 일도 거의 없어요. 가장 좋은 결론은 "직접 만들지 말자"일 때가 많아요.

## 9. 흔한 오해와 실패 사례

> [!warning] ⚠️ 함정: `Dispatchers.Default`에서 도는 코루틴을 그대로 시험해요
> Lincheck는 시험 안에서 만든 스레드만 쥘 수 있어요. 이미 떠 있는 공용 스레드의 일은 놓쳐요. 문서는 시험 안에서 고정 크기 스레드 풀을 만들어 디스패처로 쓰라고 해요.

- **"통과했으니 버그가 없다"**: 순서의 수는 코드 길이에 따라 폭발하듯 늘어요. 한도까지만 봤어요.
- **"Native도 이걸로 시험한다"**: JVM 바이트코드를 고쳐서 동작해요. 문서는 다른 플랫폼을 지원할 가능성이 낮다고 해요. 공통 코드는 JVM 타깃에서 시험해요.
- **"파일을 읽는 코드도 된다"**: 돌릴 때마다 달라지는 것(파일, 네트워크)이 섞이면 결과를 못 믿어요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 위의 시험들은 하나에 0.1초에서 2초가 걸렸어요. 시나리오 수와 스레드 수를 늘리면 금방 길어져요. 연산을 두셋으로 줄여서 시작해요.
- **유지보수**: 보고서의 글자를 단언하지 않아요. 실패하느냐만 확인해요. 버전이 바뀌면 모양이 달라져요.
- **안전성**: 시험 안에서 만든 스레드는 끝까지 기다려요(`join`). 안 그러면 본문이 먼저 끝나 확인이 틀려요.

## 11. 확인 문제

1. 보고서에서 `left ➜ 1`, `switch`, `left = 0`은 각각 무슨 뜻인가요?
2. 자리 한 개짜리를 두 스레드가 한 번씩 잡았어요. 결과가 `false`, `false`예요. 선형화 가능한가요?
3. `delay`가 들어간 재시도 함수의 버그를 찾으려고 해요. Lincheck가 맞을까요?

> [!example]- 🧩 정답과 해설
> 1. 1을 읽었다, 스레드를 갈아탔다, 0을 썼다예요.
> 2. 아니요. 차례로 부르면 먼저 부른 쪽은 `true`여야 해요.
> 3. 아니요. 시간이 문제이니 `runTest`예요. 스레드가 겹쳐 값이 틀리는 것이 의심될 때 Lincheck를 써요.

## 12. 핵심 정리

Lincheck는 스레드가 바뀌는 자리를 직접 골라 돌려서 동시성 버그를 찾고, 틀린 순서를 표로 보여 줘요. 자료구조는 연산만 알려 주면 차례로 부른 결과와 견줘 줘요. JVM 전용이고, 정해진 한도까지만 찾아요. 직접 만든 원자적 코드가 있을 때 꺼내는 도구예요.

## 이 개념이 쓰이는 코틀린 노트

- [[33-99_코루틴_테스트와_디버깅_복습]]
