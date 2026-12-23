---
id: "25-01"
title: 중단 함수 (suspend)
part: "[[25-00_코루틴_기초_지도]]"
type: concept
level: 1
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[24-02_코루틴의_멘탈_모델]]"
  - "[[12-01_함수_선언_기초]]"
related:
  - "[[04-03_블로킹·논블로킹과_동기·비동기]]"
  - "[[12-08_고차_함수]]"
  - "[[25-02_코루틴_빌더]]"
  - "[[28-02_중단_함수의_상태_머신]]"
aliases: [중단 함수, suspend, suspend function, suspending function, 중단 람다, suspend lambda, delay]
examples:
  - _examples/concurrency/src/commonMain/kotlin/conc/coroutines/SuspendBasics.kt
  - _examples/concurrency/src/jvmMain/kotlin/conc/coroutines/BlockOrSuspend.kt
  - _examples/concurrency/src/compileErrors/kotlin/conc/coroutines/SuspendRules.kt
viz: [conc-blocking-vs-suspending]
sources:
  - kotlin-docs:coroutines-basics#suspending-functions
  - kotlin-docs:coroutines-cancellation
  - kotlin-spec:coroutines
  - coroutines-api:delay
checked_kotlin: "2.5.0"
checked_on: 2026-12-23
status: review
tags: [kotlin/coroutines]
---

# 25-01. 중단 함수 (suspend) — 멈출 수 있다는 약속

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[24-02_코루틴의_멘탈_모델|코루틴은 스레드에 올라탔다 내려오는 일]]이라는 그림을 그렸어요.
> **이 노트**는 그 일을 적는 도구인 중단 함수의 규칙을 다뤄요. 어디서 부를 수 있고, 무엇을 약속하고, 무엇은 약속하지 않는지예요.
> **다음**은 중단 함수를 실제로 시작하는 [[25-02_코루틴_빌더|코루틴 빌더]]예요.
>
> 이 노트의 목표
> 1. 중단과 블로킹의 차이를 실행 순서로 설명할 수 있어요.
> 2. 중단 함수를 부를 수 있는 곳과 없는 곳을 가려낼 수 있어요.
> 3. `suspend`를 붙일 때와 붙이지 않을 때를 판단할 수 있어요.
>
> 읽는 시간 약 20분 · 회독 레벨 1

## 1. 왜 필요할까

기온을 받는 함수가 있어요. 답이 오기까지 0.1초를 기다려야 해요. 보통 함수로 쓰면 그 0.1초 동안 스레드가 붙잡혀요. 화면 스레드라면 화면이 굳고, 서버라면 스레드 하나가 놀아요.

우리가 원하는 것은 "여기서 기다려야 해요. 그동안 스레드는 가져가세요"라고 말할 수 있는 함수예요. 부르는 쪽은 여전히 보통 함수처럼 값을 받고요. 그 말을 하는 단어가 `suspend`예요.

## 2. 직관

보통 함수는 **전화 통화**예요. 끊을 때까지 수화기를 들고 있어야 해요. 중단 함수는 **보류 버튼이 있는 전화**예요. 상대가 자료를 찾는 동안 보류를 누르면 전화선(스레드)으로 다른 통화를 할 수 있고, 상대가 돌아오면 하던 말부터 이어 가요.

보류 버튼이 있다고 해서 매번 누르는 것은 아니에요. 바로 답이 나오면 그냥 이어서 말해요. `suspend`도 "멈춘다"가 아니라 "**멈출 수 있다**"예요.

## 3. 정확한 정의

**중단 함수(suspend function)** 는 `suspend`를 붙여 선언한 함수예요. 실행 도중에 멈췄다가(중단, suspension) 나중에 이어 갈(재개, resume) 수 있어요. 규칙은 셋이에요.

1. 중단 함수는 **다른 중단 함수나 중단 람다 안에서만** 부를 수 있어요.
2. 부르면 끝날 때까지 **다음 줄로 넘어가지 않아요**. 값을 돌려주거나 예외를 던지고 끝나요.
3. 멈춰 있는 동안 스레드를 **붙잡지 않아요**. 단, 안에서 부른 것들이 이 약속을 지킬 때만요.

> [!quote] 📜 명세 — [공식 문서 · 중단 함수](https://kotlinlang.org/docs/coroutines-basics.html#suspending-functions)
> 중단 함수는 코드의 구조를 바꾸지 않고 실행 중인 일을 멈췄다가 나중에 이어 가게 해 줘요. `suspend` 키워드는 언어에 있지만, 코루틴 기능의 대부분은 `kotlinx.coroutines` 라이브러리에 있어요.

중단 함수를 부르는 자리를 **중단 지점(suspension point)** 이라고 해요. 공식 문서는 중단 함수를 부르는 곳이 중단 지점이지만 매번 실제로 멈추지는 않는다고 덧붙여요. 이미 준비된 값을 기다리면 멈출 까닭이 없거든요.

> [!tip] 🧩 비유가 깨지는 지점
> 보류 버튼은 통화하는 사람이 눌러요. 중단은 함수 안쪽 깊은 곳(`delay`, 네트워크 라이브러리)에서 일어나고, 그 위의 중단 함수들이 줄줄이 함께 멈춰요. 내 함수에 `suspend`를 붙인다고 새 보류 버튼이 생기지는 않아요.

## 4. 가장 작은 예제

```kotlin title="SuspendBasics.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/coroutines/SuspendBasics.kt#first"
suspend fun temperature(city: String): Int {
    delay(100)
    return city.length * 10
}

suspend fun report(cities: List<String>): String {
    val lines = mutableListOf<String>()
    for (city in cities) {
        val degrees = temperature(city)
        lines += "$city ${degrees}도"
    }
    return lines.joinToString()
}
```

`delay(100)`은 100ms 동안 코루틴을 멈추는 라이브러리의 중단 함수예요. `report`는 `temperature`를 부르니 역시 `suspend`예요. 평범한 `for`와 `val`뿐이에요.

```kotlin fragment
println(report(listOf("서울", "제주도")))   // 서울 20도, 제주도 30도
```

걸린 시간은 200ms예요. **중단 함수는 순서대로 실행돼요.** 서울이 끝나야 제주도를 물어봐요. 겹치고 싶으면 따로 적어야 하고, 그 방법은 [[25-05_중단_함수_조합|25-05]]에서 배워요.

`main`도 중단 함수로 만들 수 있어요. 처음 실행해 볼 때 가장 간단해요.

```kotlin fragment
suspend fun main() {
    println(report(listOf("서울", "제주도")))
}
```

## 5. 실행 과정 따라가기

스레드 하나에 코루틴 둘을 올려요. 먼저 스레드를 재우는 `Thread.sleep`이에요.

```kotlin title="BlockOrSuspend.kt" snippet="_examples/concurrency/src/jvmMain/kotlin/conc/coroutines/BlockOrSuspend.kt#blocking"
fun twoBlocking(log: MutableList<String>) = runBlocking {
    launch {
        log += "커피: 물 붓기"
        Thread.sleep(200)
        log += "커피: 컵에 따르기"
    }
    launch {
        log += "토스트: 빵 넣기"
        Thread.sleep(100)
        log += "토스트: 잼 바르기"
    }
}
```

다음은 `sleep`만 `delay`로 바꾼 것이에요.

```kotlin title="BlockOrSuspend.kt" snippet="_examples/concurrency/src/jvmMain/kotlin/conc/coroutines/BlockOrSuspend.kt#suspending"
fun twoSuspending(log: MutableList<String>) = runBlocking {
    launch {
        log += "커피: 물 붓기"
        delay(200)
        log += "커피: 컵에 따르기"
    }
    launch {
        log += "토스트: 빵 넣기"
        delay(100)
        log += "토스트: 잼 바르기"
    }
}
```

찍히는 순서를 먼저 맞혀 보고 장면을 넘겨요.

> [!viz] V16 · 블로킹과 중단
> 🌐 [웹에서 단계·일시정지·속도를 조절하며 보기](https://eom-tae-in.github.io/TaemuWiki/kotlin/viz/conc-blocking-vs-suspending/)
> **학습 목표**: 스레드 하나에 코루틴이 둘일 때 Thread.sleep은 스레드째 멈춰 다른 코루틴을 막고, delay는 스레드를 놓아줘 다른 코루틴이 그 사이를 쓴다는 것을 실행 순서로 확인하고 예측할 수 있어요.
>
> > [!note]- 단계별 설명 (시나리오 2개 · 8단계)
> > **① Thread.sleep: 스레드째 멈춰요** — 끝나기까지 200 + 100 = 300ms예요. 두 일이 한 줄로 섰어요.
> > 1. 0ms. 커피 코루틴이 먼저 스레드에 올라탔어요. 토스트는 줄에 서 있어요. (BlockOrSuspend.kt 11행)
> > 2. 200ms. 커피가 자는 200ms 동안 스레드도 함께 잤어요. 그래서 토스트가 아니라 커피가 이어서 찍혔어요. (BlockOrSuspend.kt 13행)
> >     - 🔮 커피가 Thread.sleep(200)을 부르면 다음에 찍히는 줄은? → **커피: 컵에 따르기**. Thread.sleep은 스레드를 재워요. 하나뿐인 스레드가 자니 토스트를 태울 스레드가 없어요.
> > 3. 200ms. 커피가 끝나고 나서야 토스트가 시작돼요. (BlockOrSuspend.kt 16행)
> > 4. 300ms. 토스트가 자는 100ms도 스레드가 함께 기다렸어요. 코루틴을 둘 만든 보람이 없어요. (BlockOrSuspend.kt 18행)
> >
> > **② delay: 스레드를 놓아줘요** — 끝나기까지 200ms예요. 짧은 기다림이 긴 기다림 안에 겹쳤어요.
> > 1. 0ms. 시작은 똑같아요. 커피가 스레드에 올라탔어요. (BlockOrSuspend.kt 26행)
> > 2. 여전히 0ms예요. 커피가 delay(200)에서 내려오자 빈 스레드에 토스트가 바로 올라탔어요. (BlockOrSuspend.kt 31·27행)
> >     - 🔮 커피가 delay(200)을 부르면 다음에 찍히는 줄은? → **토스트: 빵 넣기**. delay는 코루틴만 멈추고 스레드는 놓아줘요. 줄에 서 있던 토스트가 바로 시작해요.
> > 3. 100ms. 토스트가 먼저 준비돼서 이어 가고 끝나요. 0~100ms 사이 스레드는 막힌 것이 아니라 비어 있었어요. (BlockOrSuspend.kt 33·27행)
> >     - 🔮 둘 다 멈춰 있어요. 먼저 다시 실행되는 쪽은? → **토스트. 먼저 준비되니까요**. 이어 가는 순서는 기다림이 끝나는 순서예요. 토스트는 100ms, 커피는 200ms예요.
> > 4. 200ms. 커피도 이어 가고 끝나요. 바꾼 것은 sleep을 delay로, 한 단어뿐이에요. (BlockOrSuspend.kt 28행)
> >
> > runBlocking의 스레드 하나에서 두 함수를 실제로 실행해 남긴 기록이에요. 로그의 순서와 줄 번호, 스레드 이름은 기록 그대로이고, 시각은 코드에 적힌 기다리는 시간을 더한 값이에요. 실제 실행에서는 조금씩 더 걸려요.

| | `Thread.sleep` | `delay` |
|---|---|---|
| 순서 | 커피, 커피, 토스트, 토스트 | 커피, 토스트, 토스트, 커피 |
| 걸린 시간 | 300ms | 200ms |
| 기다리는 동안 스레드 | 막혀 있어요 | 비어 있어요 |

두 함수 모두 "커피가 물을 붓고 200ms 뒤에 컵에 따른다"는 같아요. 달라진 것은 **그 200ms를 남이 쓸 수 있느냐**예요.

## 6. 내부에서는

컴파일러는 중단 함수에 눈에 안 보이는 매개변수를 하나 더해요. "끝나면 여기로 이어 가 줘"라는 객체, 컨티뉴에이션이에요. 중단 함수를 보통 함수에서 부를 수 없는 까닭이 이것이에요. **넘겨줄 컨티뉴에이션이 없거든요.**

부를 수 없는 곳에서 부르면 이렇게 돼요.

```kotlin title="SuspendRules.kt" snippet="_examples/concurrency/src/compileErrors/kotlin/conc/coroutines/SuspendRules.kt#call"
suspend fun temperature(city: String): Int {
    delay(100)
    return city.length * 10
}

fun printTemperature(city: String) {
    println(temperature(city)) // ❌ 컴파일 오류(ILLEGAL_SUSPEND_FUNCTION_CALL)
}
```

람다는 조금 더 섬세해요. `Comparator`에 넘기는 람다는 누가 언제 부를지 모르는 보통 람다라서 안 돼요.

```kotlin title="SuspendRules.kt" snippet="_examples/concurrency/src/compileErrors/kotlin/conc/coroutines/SuspendRules.kt#lambda"
suspend fun sortByTemperature(cities: List<String>): List<String> {
    val byTemperature = Comparator<String> { a, b ->
        temperature(a) - temperature(b) // ❌ 컴파일 오류(NON_LOCAL_SUSPENSION_POINT)
    }
    return cities.sortedWith(byTemperature)
}
```

그런데 `map`에 넘기는 람다 안에서는 돼요.

```kotlin title="SuspendBasics.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/coroutines/SuspendBasics.kt#inline-lambda"
suspend fun reportShort(cities: List<String>): String =
    cities.map { "$it ${temperature(it)}도" }.joinToString()
```

`map`은 [[17-02_inline_함수|inline 함수]]라 람다의 코드가 `reportShort` 안으로 그대로 들어와요. 컴파일러가 보기에는 `for` 안에서 부른 것과 같아요. `forEach`, `filter`, `let`, `repeat`도 마찬가지예요. 시퀀스의 `map`은 inline이 아니라서 안 돼요.

## 7. 다른 개념과의 관계

**함수 타입에도 `suspend`가 붙어요.** 중단 함수를 받는 고차 함수를 만들 수 있어요.

```kotlin title="SuspendBasics.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/coroutines/SuspendBasics.kt#suspend-type"
suspend fun <T> withFallback(fallback: T, block: suspend () -> T): T =
    try {
        block()
    } catch (_: IllegalStateException) {
        fallback
    }
```

```kotlin fragment
withFallback(0) { temperature("서울") }   // 20
withFallback(0) { error("고장") }         // 0
```

**인터페이스의 약속에도 들어가요.** 구현이 당장은 안 멈추더라도, 멈출 수 있는 구현이 있을 것 같으면 인터페이스에 `suspend`를 붙여요. 재정의할 때 빼거나 더할 수는 없어요.

```kotlin title="SuspendBasics.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/coroutines/SuspendBasics.kt#interface"
interface Storage {
    suspend fun load(key: String): String?
}

class MemoryStorage(private val items: Map<String, String>) : Storage {
    override suspend fun load(key: String): String? = items[key]
}
```

**프로퍼티에는 못 붙여요.** 프로퍼티는 "값을 읽는다"는 약속이라 기다림을 숨기면 안 돼요. 기다려야 하면 함수로 만들어요.

```kotlin title="SuspendRules.kt" snippet="_examples/concurrency/src/compileErrors/kotlin/conc/coroutines/SuspendRules.kt#property"
class City(val name: String) {
    suspend val degrees: Int // ❌ 컴파일 오류(WRONG_MODIFIER_TARGET)
        get() = 0
}
```

## 8. 실전 판단 기준과 대안

**`suspend`를 붙일까요?**

| 함수가 하는 일 | 붙일까요 |
|---|---|
| 다른 중단 함수를 불러요 | 붙여요. 안 붙이면 컴파일되지 않아요 |
| 계산만 해요 | 안 붙여요. 멈출 일이 없는데 부를 곳만 좁아져요 |
| 코루틴을 시작만 하고 바로 돌아와요 | 안 붙여요. `CoroutineScope`의 확장으로 써요 ([[25-03_CoroutineScope와_수명\|25-03]]) |
| 옛 블로킹 함수를 불러요 | `withContext`로 옮긴 뒤 붙여요 ([[34-03_블로킹_코드와_입출력_다루기\|34-03]]) |

**좋은 중단 함수의 약속.** 화면 스레드에서 불러도 화면을 굳히지 않아야 해요. 무거운 일이 안에 있으면 **안에서** 알맞은 디스패처로 옮겨요. 부르는 쪽이 "이건 어디서 불러야 하지?"를 고민하지 않게 하는 관례예요([[26-02_디스패처와_withContext|26-02]]).

## 9. 흔한 오해와 실패 사례

- **"`suspend`를 붙이면 백그라운드에서 돈다."** 부른 스레드에서 그대로 시작해요. 옮기는 일은 `withContext`가 해요.
- **"`suspend`를 붙이면 새 코루틴이 생긴다."** 지금 코루틴 안에서 실행돼요. 새로 만드는 것은 빌더예요.
- **"중단 함수는 부르자마자 돌아온다."** 부른 쪽에서 보면 끝나야 돌아와요. 바로 돌아오는 것은 `launch`예요.

> [!warning] ⚠️ 함정
> `suspend`는 스레드를 놓아준다는 **보증서가 아니에요**. 아래 함수는 `suspend`지만 안에 중단 지점이 하나도 없어요. 화면 스레드에서 큰 수로 부르면 화면이 굳고, 취소해도 끝까지 돌아요.
>
> ```kotlin title="SuspendBasics.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/coroutines/SuspendBasics.kt#busy"
> suspend fun busyWork(rounds: Int): Int {
>     var sum = 0
>     repeat(rounds) { sum += it % 3 }
>     return sum
> }
> ```

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 실제로 멈추지 않는 중단 함수 호출은 보통 호출에 가까워요. 그래도 아주 작은 함수를 수백만 번 부르는 안쪽 반복문이라면 보통 함수로 빼 둬요.
- **안전성**: 중단 지점을 사이에 두면 그동안 다른 코루틴이 공유 값을 바꿀 수 있어요. "읽고, 멈추고, 쓰는" 코드를 의심해요([[32-01_코루틴의_경쟁_조건|32-01]]).
- **유지보수**: `suspend`는 전염돼요. 맨 아래에 붙이면 위로 번져요. 순수한 계산을 `suspend`에서 떼어 내면 번지는 범위가 줄고 테스트도 쉬워져요([[20-02_코틀린의_함수형_프로그래밍|20-02]]).

## 11. 확인 문제

1. `cities.map { temperature(it) }`는 되는데 `cities.asSequence().map { temperature(it) }`는 왜 안 될까요?
2. 도시 셋의 기온을 `report`로 받으면 몇 ms 걸리나요? `temperature`를 `suspend`에서 떼고 `Thread.sleep(100)`으로 바꾸면요?
3. `suspend fun add(a: Int, b: Int) = a + b`를 리뷰한다면 뭐라고 할까요?

> [!example]- 🧩 정답과 해설
> 1. 목록의 `map`은 inline이라 람다가 부른 중단 함수 안으로 들어와요. 시퀀스의 `map`은 람다를 저장해 뒀다가 나중에 부르니 중단할 수 있는 자리가 아니에요. 이어지는 값마다 기다려야 하면 [[29-01_Flow가_필요한_이유|Flow]]예요.
> 2. 둘 다 300ms예요. 순서대로 기다리는 것은 같아요. 차이는 그 300ms 동안 스레드를 다른 일이 쓸 수 있느냐예요.
> 3. `suspend`를 빼자고 해요. 멈출 일이 없는데 부를 수 있는 곳만 줄어요.

## 12. 핵심 정리

`suspend`는 "멈출 수 있어요"라는 약속이에요. 중단 함수는 중단 함수나 중단 람다 안에서만 부르고, 부르면 순서대로 끝까지 기다려요. 블로킹은 스레드째 멈추고 중단은 스레드를 놓아줘요. `suspend` 자체는 스레드를 옮기지도, 코루틴을 만들지도, 계산을 비켜 주지도 않아요. 멈출 일이 없는 함수에는 붙이지 않아요.

## 이 개념이 쓰이는 코틀린 노트

- [[25-05_중단_함수_조합]]
- [[27-01_협력적_취소]]
- [[28-02_중단_함수의_상태_머신]]
- [[29-02_Flow_기초]]
