---
id: "62-05"
title: GlobalScope로 인한 코루틴 누수
part: "[[62-00_실전_사례_지도]]"
type: case
level: 2
scope: language
platforms: [common, jvm]
stability: stable
prereq:
  - "[[25-03_CoroutineScope와_수명]]"
  - "[[25-04_구조화된_동시성]]"
related:
  - "[[34-04_코루틴_안티패턴]]"
  - "[[33-04_코루틴_디버깅]]"
aliases: [코루틴 누수 찾기, 메모리 누수와 코루틴, DelicateCoroutinesApi, WeakReference로 누수 확인]
examples:
  - _examples/concurrency/src/commonMain/kotlin/conc/cases/GlobalLeak.kt
  - _examples/concurrency/src/jvmMain/kotlin/conc/cases/LeakedMemory.kt
  - _examples/concurrency/src/jvmTest/kotlin/conc/cases/CasesJvmTest.kt
sources:
  - coroutines-api:GlobalScope
  - kotlinx-coroutines:debug-readme
  - detekt:coroutines-rules
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/coroutines]
---

# 62-05. GlobalScope로 인한 코루틴 누수 — 닫은 화면이 계속 말을 걸어요

> **한 줄 요약**: `GlobalScope`로 시작한 코루틴은 화면을 닫아도 계속 돌면서 요청을 보내고 화면 객체까지 붙들고 있으니, 화면이 자기 스코프를 갖고 닫힐 때 취소해요.

![[62-05_closed-but-asking.svg]]

- 끝나지 않는 코루틴은 **일**과 **메모리**를 함께 새게 해요.
- `GlobalScope`에는 끌 수 있는 손잡이가 없어요.
- 살아 있는 코루틴의 목록을 뽑으면 어디서 새는지 줄 번호까지 나와요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[25-03_CoroutineScope와_수명|스코프가 코루틴의 수명을 쥔다]]는 것을 배웠어요.
> **이 노트**는 스코프 없이 띄운 코루틴이 쌓이는 사고를 숫자로 확인하고 고쳐요.
> **다음** 사례는 취소를 오류로 착각하는 [[62-06_runCatching이_취소를_삼키는_문제|runCatching]]이에요.
>
> 이 노트의 목표
> 1. 요청 수와 메모리 양쪽에서 누수를 확인할 수 있어요.
> 2. 새는 코루틴이 시작된 줄을 찾을 수 있어요.
> 3. 일의 주인에 맞는 스코프를 고를 수 있어요.
>
> 읽는 시간 약 12분 · 회독 레벨 2

## 1. 증상

주문 상태를 보여 주는 화면이에요. 열려 있는 동안 서버에 "다 됐나요?"를 되풀이해 물어요.

- 앱을 오래 켜 둔 손님의 요청이 유난히 많아요. 화면을 열고 닫을 때마다 늘어요.
- 앱의 메모리가 천천히 올라가고, 한나절 쓰면 죽어요.
- 앱을 다시 켜면 말끔해져요. 그래서 테스트하는 사람은 못 찾았어요.

## 2. 재현

**코드: 화면을 열면 묻기 시작해요**

```kotlin title="GlobalLeak.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/cases/GlobalLeak.kt#leak"
class LeakyBoard(private val shop: Shop) : OrderBoard {
    private var status = ""

    override fun open() {
        GlobalScope.launch {
            while (!shop.closed) { status = shop.orderStatus(); delay(20.milliseconds) }
        }
    }

    override fun close() { status = "" }   // 화면만 지우고 묻는 일은 못 멈춘다
}
```

`close()`를 쓰려다 막혀요. 멈추라고 말할 대상이 없어요.

**코드: 30번 열고 닫은 뒤, 화면이 하나도 없는 0.2초를 세요**

```kotlin title="GlobalLeak.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/cases/GlobalLeak.kt#count"
/** 화면을 여러 번 열고 닫은 뒤, 아무 화면도 없는 200ms 동안 가게에 몇 번 묻는지 */
suspend fun askedAfterClosing(times: Int, newBoard: (Shop) -> OrderBoard): Int {
    val shop = Shop()
    repeat(times) { newBoard(shop).apply { open(); close() } }
    delay(50.milliseconds)
    val before = shop.asked
    delay(200.milliseconds)
    return (shop.asked - before).also { shop.closed = true }
}
```

209번이에요. 화면은 하나도 없는데 서른 개의 코루틴이 20ms마다 묻고 있어요.

## 3. 원인 찾기

### 살아 있는 코루틴을 어디에 멈춰 있는지로 묶어요

**코드: [[33-04_코루틴_디버깅|디버그 프로브]]로 목록을 뽑아 줄 번호별로 세요**

```kotlin title="CasesJvmTest.kt" snippet="_examples/concurrency/src/jvmTest/kotlin/conc/cases/CasesJvmTest.kt#probes"
@Test
fun probesCountTheLeak() = DebugProbes.withDebugProbes {
    runBlocking {
        val shop = Shop()
        repeat(30) { LeakyBoard(shop).apply { open(); close() } }
        delay(50.milliseconds)
        val places = DebugProbes.dumpCoroutinesInfo()
            .mapNotNull { info -> info.lastObservedStackTrace().firstOrNull { "conc.cases" in it.className } }
            .groupingBy { "${it.fileName}:${it.lineNumber}" }.eachCount()
        println(places)
        shop.closed = true
        assertTrue(30 in places.values)
    }
}
```

**결과: 같은 줄에 서른 개가 모여 있어요**

```text fragment
{CasesJvmTest.kt:41=1, GlobalLeak.kt:43=30}
```

앞의 하나는 테스트 자신이에요. `GlobalLeak.kt`의 43번째 줄이 `open()` 안의 `delay`예요. 정상이라면 열린 화면의 수와 같아야 해요.

### 화면 객체도 못 버려요

닫은 화면은 아무도 안 쓰니 [[02-03_객체_수명과_가비지_컬렉션|가비지 컬렉션]]이 치워야 해요. 정말 그런지 약한 참조로 확인해요. 약한 참조는 객체를 가리키기만 하고 붙들지는 않아요.

**코드: 가비지 컬렉션 뒤에도 남은 화면을 세요**

```kotlin title="LeakedMemory.kt" snippet="_examples/concurrency/src/jvmMain/kotlin/conc/cases/LeakedMemory.kt#weak"
/** 닫은 화면 가운데 쓰레기 수집 뒤에도 메모리에 남아 있는 것의 수 */
suspend fun aliveAfterClosing(times: Int, newBoard: () -> OrderBoard): Int {
    val closed = List(times) { WeakReference(newBoard().apply { open(); close() }) }
    delay(100.milliseconds)
    System.gc()
    delay(100.milliseconds)
    return closed.count { it.get() != null }
}
```

닫은 화면 서른 개가 **모두** 남아 있어요. 코루틴의 람다가 `status`를 고치려고 화면을 붙들고 있기 때문이에요.

![[62-05_who-holds.svg]]

> [!quote] 📜 명세 — [`GlobalScope` API](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines/-global-scope/)
> `GlobalScope`에는 `Job`이 없어요. 그래서 여기서 시작한 코루틴을 한꺼번에 취소할 수도, 모두 끝나기를 기다릴 수도 없어요.

## 4. 고치기

**코드: 화면이 스코프를 가지고, 닫을 때 취소해요**

```kotlin title="GlobalLeak.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/cases/GlobalLeak.kt#fixed"
class Board(private val shop: Shop) : OrderBoard {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var status = ""

    override fun open() {
        scope.launch {
            while (isActive) { status = shop.orderStatus(); delay(20.milliseconds) }
        }
    }

    override fun close() = scope.cancel()
}
```

다시 세면 요청은 0번, 남은 화면은 0개예요. 안드로이드라면 `viewModelScope`가 이 일을 해 줘요.

> [!warning] ⚠️ 함정: 이름만 바꾼 `GlobalScope`
> `CoroutineScope(Dispatchers.Default).launch { … }`는 `GlobalScope`와 똑같이 새요. 스코프를 변수에 담지 않아서 취소할 수 없으니까요. 공식 문서도 이렇게 바꾸지 말라고 콕 집어 말해요.

화면이 닫혀도 끝나면 안 되는 일이라면 답이 달라요.

![[62-05_whose-work.svg]]

## 5. 다시 생기지 않게

- **컴파일러**: `GlobalScope`를 쓰면 "delicate API"라는 경고가 나와요. [[46-04_Kotlin_Gradle_플러그인(KGP)|경고를 오류로]] 바꿔 두면 까닭을 적고 `@OptIn`을 붙여야만 쓸 수 있어요.
- **테스트**: 화면을 열고 닫은 뒤 요청 수가 늘지 않는지 봐요. 2절의 코드를 그대로 쓰면 돼요.
- **린트**: detekt에 [`GlobalCoroutineUsage`](https://detekt.dev/docs/rules/coroutines/) 규칙이 있어요. 기본으로는 꺼져 있으니 켜요.
- **리뷰**: `launch`를 보면 "누가 이것을 끝내나요?"를 물어요.

## 6. 확인 문제

1. 프로브의 목록에서 `ChatRoom.kt:58`에 코루틴 412개가 멈춰 있고, 지금 열린 채팅방은 3개예요. 무엇을 확인할까요?
2. 앱을 끌 때 방문 기록을 서버로 보내는 일을 `GlobalScope.launch`로 했더니 가끔 안 가요. `GlobalScope`는 안 꺼지는데 왜일까요?
3. `LeakyBoard`의 람다가 `status`를 고치지 않고 `shop`만 쓴다면 화면 객체도 샐까요?

> [!example]- 🧩 정답과 해설
> 1. 58번째 줄의 코루틴을 시작한 스코프가 채팅방을 닫을 때 취소되는지 봐요. 409개는 닫힌 방의 것이에요.
> 2. `GlobalScope`는 프로그램을 붙들어 두지 않아요. JVM에서는 데몬 스레드에서 돌아서 `main`이 끝나면 함께 사라져요. 끝까지 보내려면 끄기 전에 `join`으로 기다려요.
> 3. `shop`이 화면의 프로퍼티라서 여전히 새요. `shop`을 읽으려면 화면 객체가 필요해요. 지역 변수에 옮겨 담고 그것만 쓰면 남은 화면이 0개가 돼요. 둘 다 돌려서 확인했어요. 그래도 요청은 계속 새요.

## 7. 핵심 정리

`GlobalScope`의 코루틴은 화면을 닫아도 돌고, 람다가 쓰는 객체까지 메모리에 붙들어요. 열고 닫기를 되풀이한 뒤 요청 수와 남은 객체를 세면 드러나요. 디버그 프로브로 살아 있는 코루틴을 줄 번호별로 묶으면 새는 곳이 나와요. 화면의 일은 화면의 스코프에, 더 오래 살 일은 앱의 스코프에 맡겨요.

## 이 개념이 쓰이는 코틀린 노트

- [[25-03_CoroutineScope와_수명]] — 스코프가 수명을 쥔다는 뜻
- [[34-04_코루틴_안티패턴]] — 끈을 끊는 다른 모양들
- [[33-04_코루틴_디버깅]] — 디버그 프로브 쓰는 법
- [[59-01_안드로이드_앱_모델과_수명_주기]] — 화면의 수명
