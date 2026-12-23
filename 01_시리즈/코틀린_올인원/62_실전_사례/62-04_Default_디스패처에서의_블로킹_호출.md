---
id: "62-04"
title: Default 디스패처에서의 블로킹 호출
part: "[[62-00_실전_사례_지도]]"
type: case
level: 2
scope: platform
platforms: [jvm]
stability: stable
prereq:
  - "[[26-02_디스패처와_withContext]]"
  - "[[04-03_블로킹·논블로킹과_동기·비동기]]"
related:
  - "[[28-06_디스패처_내부_동작]]"
  - "[[34-03_블로킹_코드와_입출력_다루기]]"
  - "[[04-06_스레드_풀과_스케줄링]]"
aliases: [디스패처 고갈, dispatcher starvation, 스레드 덤프 읽기, 심장 박동 테스트]
examples:
  - _examples/concurrency/src/jvmMain/kotlin/conc/cases/BlockedDefault.kt
  - _examples/concurrency/src/jvmTest/kotlin/conc/cases/CasesJvmTest.kt
sources:
  - coroutines-api:Dispatchers.Default
  - coroutines-api:Dispatchers.IO
  - kotlinx-coroutines:debug-readme
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/coroutines]
---

# 62-04. Default 디스패처에서의 블로킹 호출 — 가격을 물었더니 덧셈이 멈췄어요

> **한 줄 요약**: 스레드를 붙잡는 호출이 `Dispatchers.Default`의 일꾼을 모두 차지하면 상관없는 일까지 줄을 서니, 막는 호출을 가진 **그 함수 안에서** `Dispatchers.IO`로 옮겨요.

![[62-04_sum-waits.svg]]

- `suspend`를 붙인다고 막는 호출이 안 막는 호출이 되지는 않아요.
- 느려진 곳과 범인이 다른 곳이에요. **스레드 덤프**가 범인을 알려 줘요.
- 손님이 코어 수보다 적으면 멀쩡해서, 개발할 때는 안 보여요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[26-02_디스패처와_withContext|디스패처]]를 고르는 법과 [[04-03_블로킹·논블로킹과_동기·비동기|막는 호출]]이 무엇인지 배웠어요.
> **이 노트**는 둘을 잘못 섞은 사고 하나를 증상부터 수정까지 따라가요.
> **다음** 사례는 아무도 끄지 않는 코루틴인 [[62-05_GlobalScope로_인한_코루틴_누수|GlobalScope 누수]]예요.
>
> 이 노트의 목표
> 1. 스레드 덤프에서 디스패처가 막힌 모양을 알아볼 수 있어요.
> 2. 막는 호출을 어디에서 옮길지 정할 수 있어요.
> 3. 같은 실수를 잡는 테스트를 쓸 수 있어요.
>
> 읽는 시간 약 12분 · 회독 레벨 2

## 1. 증상

카페 주문 서버예요. 점심때면 이런 신고가 와요.

- 장바구니 합계를 구하는 화면이 1초씩 걸려요. 숫자 몇 개를 더하는 일이에요.
- 서버의 CPU 사용률은 5%도 안 돼요.
- 어제 다른 팀이 "가게에 가격 물어보기" 기능을 넣었어요. 합계 화면은 건드리지 않았대요.
- 개발자의 컴퓨터에서는 다시 일어나지 않아요.

## 2. 재현

**코드: 새로 들어온 기능이에요**

```kotlin title="BlockedDefault.kt" snippet="_examples/concurrency/src/jvmMain/kotlin/conc/cases/BlockedDefault.kt#blocking-client"
/** 오래된 라이브러리예요. 답이 올 때까지 스레드를 붙잡아요 */
fun askShopBlocking(menu: String): Int {
    Thread.sleep(300)
    return menu.length * 1_500
}

suspend fun price(menu: String): Int = askShopBlocking(menu)   // suspend를 붙였으니 괜찮겠지?
```

**코드: 손님이 가격을 묻는 동안 덧셈을 하나 시켜요**

```kotlin title="BlockedDefault.kt" snippet="_examples/concurrency/src/jvmMain/kotlin/conc/cases/BlockedDefault.kt#busy-server"
/** 손님들이 가격을 묻는 동안, 아무 상관 없는 덧셈이 끝나기까지 걸린 시간 */
suspend fun sumWhileAsking(customers: Int, ask: suspend (String) -> Int): Duration = coroutineScope {
    val asking = List(customers) { async(Dispatchers.Default) { ask("라떼") } }
    delay(50.milliseconds)
    val waited = measureTime { withContext(Dispatchers.Default) { cart.sum() } }
    asking.awaitAll()
    waited
}
```

코어가 8개인 애플 M1에서 돌렸어요. 손님이 4명이면 덧셈은 1.5ms 만에 끝나요. 32명이면 **1.15초**예요. 혼자 눌러 보는 개발자는 볼 수 없는 문제예요.

## 3. 원인 찾기

### CPU가 노는데 느리면 스레드가 무엇을 기다리는지 봐요

막혀 있는 서버에 물어봐요. `12345`는 서버의 프로세스 번호예요.

```bash
jcmd 12345 Thread.print
```

**결과: 일꾼 하나의 모습이에요. 여덟이 모두 똑같아요**

```text fragment
"DefaultDispatcher-worker-1" #20 daemon prio=5 …
   java.lang.Thread.State: TIMED_WAITING (sleeping)
	at java.lang.Thread.sleep0(Native Method)
	at java.lang.Thread.sleep(Thread.java:509)
	at conc.cases.BlockedDefaultKt.askShopBlocking(BlockedDefault.kt:19)
	at conc.cases.BlockedDefaultKt.price(BlockedDefault.kt:23)
```

![[62-04_read-dump.svg]]

덧셈은 덤프 어디에도 없어요. 아직 시작도 못 하고 줄에 서 있으니까요.

### `suspend`는 약속이지 마법이 아니에요

`price`는 중단 함수지만 안에 **중단하는 곳이 없어요.** `askShopBlocking`이 0.3초 동안 스레드를 쥐고 있어요.

`Default`의 일꾼은 코어 수만큼이에요. 여덟이 모두 답을 기다리면 아홉째 일은 0.3초를 기다리고, 앞에 32개가 있으면 네 번을 기다려요. 0.3초의 네 배인 1.2초가 우리가 본 값이에요.

> [!info] 🖥️ 플랫폼: JVM — [`Dispatchers.Default`](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines/-dispatchers/-default.html)
> `Default`의 병렬성은 CPU 코어 수와 같고, 적어도 2예요. 계산하는 일에 맞춘 수라서, 기다리는 일을 맡기면 금방 바닥나요.

## 4. 고치기

**코드: 막는 호출을 가진 함수가 스스로 옮겨요**

```kotlin title="BlockedDefault.kt" snippet="_examples/concurrency/src/jvmMain/kotlin/conc/cases/BlockedDefault.kt#fixed"
private val shopCalls = Dispatchers.IO.limitedParallelism(20)   // 가게 서버가 견디는 만큼

suspend fun priceOffDefault(menu: String): Int = withContext(shopCalls) { askShopBlocking(menu) }
```

![[62-04_moved.svg]]

옮기는 곳은 부르는 쪽이 아니라 **함수 안**이에요. 부르는 쪽이 스무 군데라도 한 번만 고치면 되고, 아무도 잊을 수 없어요. 스무 명으로 제한한 까닭은 가게 서버예요. 우리가 안 막힌다고 백 명을 보내면 저쪽이 쓰러져요.

> [!warning] ⚠️ 함정: 고친 것처럼 보이는 세 가지
> - **`async`로 감싸기**: 같은 일꾼이 막혀요. 자리가 바뀌지 않았어요.
> - **일꾼 수 늘리기**: 손님이 더 오면 똑같아요. 언제 터지는지만 미뤄요.
> - **서버 늘리기**: CPU가 놀고 있는데 돈만 두 배예요.

가장 좋은 것은 막지 않는 클라이언트로 바꾸는 거예요. 당장 못 바꿀 때의 답이 `IO`예요. 고르는 순서는 [[34-03_블로킹_코드와_입출력_다루기|34-03]]에 있어요.

## 5. 다시 생기지 않게

자리가 하나뿐인 곳에서 함수를 돌리고, 그동안 다른 코루틴이 끼어들 수 있었는지 세요.

**코드: 20ms마다 뛰는 심장을 옆에 둬요**

```kotlin title="BlockedDefault.kt" snippet="_examples/concurrency/src/jvmMain/kotlin/conc/cases/BlockedDefault.kt#heartbeat"
/** 자리가 하나뿐인 곳에서 일을 시키고, 그동안 다른 코루틴이 몇 번 끼어들었는지 센다 */
suspend fun heartbeatsDuring(work: suspend () -> Unit): Int = coroutineScope {
    val single = Dispatchers.Default.limitedParallelism(1)
    var beats = 0
    val heart = launch(single) { while (true) { delay(20.milliseconds); beats++ } }
    withContext(single) { work(); beats }.also { heart.cancel() }
}
```

**코드: 막는 함수 옆에서는 심장이 한 번도 못 뛰어요**

```kotlin title="CasesJvmTest.kt" snippet="_examples/concurrency/src/jvmTest/kotlin/conc/cases/CasesJvmTest.kt#heartbeat-test"
@Test
fun priceLetsOthersRun() = runBlocking<Unit> {
    assertEquals(0, heartbeatsDuring { price("라떼") })              // 막는 코드: 아무도 못 끼어든다
    assertTrue(heartbeatsDuring { priceOffDefault("라떼") } > 5)     // 고친 코드
}
```

- **도구**: `kotlinx-coroutines-debug`에는 [BlockHound와 이어 주는 기능](https://github.com/Kotlin/kotlinx.coroutines/blob/1.11.0/kotlinx-coroutines-debug/README.md)이 들어 있어요. 막으면 안 되는 자리에서 막는 호출을 하면 찾아 줘요.
- **리뷰**: `suspend fun`의 본문에 중단 함수 호출이 하나도 없으면 물어봐요. "이 안에서 무엇을 기다리나요?"
- **운영**: CPU가 낮은데 응답이 느리다는 알림을 만들어요. 이 사고의 지문이에요.

## 6. 확인 문제

1. 덤프에 `DefaultDispatcher-worker` 여덟이 모두 `RUNNABLE`이고 맨 위가 `SocketDispatcher.read0`이에요. 계산이 바쁜 걸까요?
2. `price`를 부르는 곳을 `withContext(Dispatchers.IO) { price(it) }`로 고쳤어요. 돌아가요. 무엇이 아쉬울까요?
3. 재현 코드에서 `delay(50.milliseconds)`를 `Default` 위에서 불렀더니 덧셈이 늘 빨랐어요. 왜일까요?

> [!example]- 🧩 정답과 해설
> 1. 아니에요. 소켓에서 답을 기다리는 중이에요. JVM은 운영체제의 함수 안에서 기다리는 스레드를 `RUNNABLE`로 보여 줘요. 상태만 보지 말고 맨 위 함수를 봐요.
> 2. 다음에 `price`를 부르는 사람이 같은 실수를 해요. 옮기는 일은 `price` 안에 있어야 해요.
> 3. `delay`가 끝나도 다시 돌 일꾼이 없어요. 일꾼이 빌 때까지 기다린 **다음에** 시계를 켜서 빠르게 나온 거예요. 실제로 처음에 이렇게 재서 문제가 없는 줄 알았어요. 재는 쪽은 막힌 자리 밖에 둬요.

## 7. 핵심 정리

상관없는 일이 함께 느려지고 CPU는 논다면 디스패처가 막혔는지 의심해요. 스레드 덤프에서 일꾼이 모두 같은 함수에 멈춰 있으면 그 함수가 범인이에요. 막는 호출을 가진 함수 안에서 `Dispatchers.IO`로 옮기고, 상대 서버가 견딜 만큼으로 수를 제한해요. 자리가 하나인 디스패처와 심장 박동으로 막는지를 테스트해요.

## 이 개념이 쓰이는 코틀린 노트

- [[26-02_디스패처와_withContext]] — 어디에서 돌릴지 고르기
- [[28-06_디스패처_내부_동작]] — 일꾼이 늘고 줄어드는 규칙
- [[34-03_블로킹_코드와_입출력_다루기]] — 막는 코드를 옮기는 전체 그림
- [[04-06_스레드_풀과_스케줄링]] — 스레드 풀이 고갈되는 까닭
