---
id: "31-99"
title: 채널과 select 복습
part: "[[31-00_채널과_select_지도]]"
type: review
level: 2
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[31-04_select_식]]"
  - "[[31-05_채널과_Flow_선택_기준]]"
related:
  - "[[30-99_핫_스트림_복습]]"
  - "[[32-01_코루틴의_경쟁_조건]]"
aliases: [채널 정리, 채널 퀴즈, 인쇄실 예제]
examples:
  - _examples/concurrency/src/commonMain/kotlin/conc/channels/ChannelReview.kt
exercises: [31-channels-select]
sources:
  - coroutines-api:Channel
  - coroutines-api:select
  - coroutines-api:BufferOverflow
checked_kotlin: "2.5.0"
checked_on: 2026-12-23
status: review
tags: [kotlin/coroutines]
---

# 31-99. 채널과 select 복습

> **한 줄 요약**: 채널을 쓸 때는 자리 수, 가득 찼을 때, 닫는 사람, 꺼내는 사람을 정하고, 여러 채널을 한 코루틴이 다루면 `select`를 더해요.

![[31-99_four-decisions.svg]]

- 끝나지 않는 코드의 까닭은 대개 하나예요. **아무도 닫지 않았거나, 아무도 꺼내지 않아요.**
- 버퍼는 멈춤을 미뤄 줄 뿐이에요. 빨라지려면 꺼내는 사람을 늘려요.
- `select`는 하나만 고르고, 고르지 않은 일은 그대로 돌아가요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 31 파트의 다섯 편으로 코루틴끼리 값을 건네는 방법을 배웠어요.
> **이 노트**는 새로운 내용 없이, 채널이 멈추는 때와 끝나는 때를 예측하고, 급한 일을 먼저 처리하는 인쇄실을 읽어요.
> **다음**은 여러 코루틴이 같은 값을 고칠 때 생기는 일, 32 파트의 [[32-01_코루틴의_경쟁_조건|코루틴의 경쟁 조건]]이에요.
>
> 이 노트의 목표
> 1. 용량과 규칙만 보고 남을 값을 적을 수 있어요.
> 2. 끝나지 않는 채널 코드의 까닭을 찾을 수 있어요.
> 3. 채널과 `select`로 일을 줄 세우는 클래스를 읽을 수 있어요.
>
> 읽는 시간 약 18분 · 회독 레벨 2

## 1. 한 문장씩 떠올리기

오른쪽을 가리고 먼저 말해 봐요.

| 노트 | 한 문장 |
|---|---|
| [[31-01_채널_기초\|31-01 채널 기초]] | 값 하나는 한 명이 받고, 넣는 쪽과 꺼내는 쪽이 서로 기다려요 |
| [[31-02_채널_용량과_오버플로_정책\|31-02 용량]] | 가득 차면 기다리거나, 버리거나, 끝없이 쌓아요 |
| [[31-03_produce와_파이프라인\|31-03 produce]] | 넣는 코루틴이 끝나면 채널도 닫혀요 |
| [[31-04_select_식\|31-04 select]] | 함께 기다리다 먼저 된 하나를 골라요 |
| [[31-05_채널과_Flow_선택_기준\|31-05 선택 기준]] | 한 명이 맡으면 채널, 모두에게 알리면 Flow예요 |

## 2. 서로 이어지는 규칙

**끝을 알리는 방법이 네 가지예요.** 누가 부르고, 남은 값이 어떻게 되는지가 달라요.

| 일어난 일 | 부르는 쪽 | 버퍼에 남은 값 | 꺼내는 쪽의 `for` |
|---|---|---|---|
| `close()` | 넣는 쪽 | 받을 수 있어요 | 조용히 끝나요 |
| `close(원인)` | 넣는 쪽 | 받을 수 있어요 | 다 받은 뒤 그 예외가 나요 |
| `cancel()` | 꺼내는 쪽 | 버려져요 | `CancellationException`이 나요 |
| `produce` 블록이 끝남 | 저절로 | 받을 수 있어요 | 조용히 끝나요 |

**꺼내는 방법은 받는 사람 수로 골라요.** 한 명이면 `consumeEach`가 뒷정리까지 해 줘요. 여럿이면 `for`예요. 한 명의 실패가 나머지의 일감을 치우지 않아요.

## 3. 퀴즈

**퀴즈 1 — 몇 개가 들어갈까요?** 아래 함수에 네 가지 채널을 넣었을 때의 결과(성공한 수, 남은 값)를 적어요.

```kotlin title="ChannelReview.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/channels/ChannelReview.kt#quiz-fits"
fun quizFits(box: Channel<Int>): Pair<Int, List<Int>> {
    val success = (1..5).count { box.trySend(it).isSuccess }
    val left = generateSequence { box.tryReceive().getOrNull() }.toList()
    return success to left
}
```

① `Channel()` ② `Channel(3)` ③ `Channel(Channel.CONFLATED)` ④ `Channel(2, BufferOverflow.DROP_LATEST)`

**퀴즈 2 — 닫은 뒤.** `log`에 담기는 네 줄을 적어요.

```kotlin title="ChannelReview.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/channels/ChannelReview.kt#quiz-close"
suspend fun quizClose(log: MutableList<String>) {
    val box = Channel<String>(capacity = 3)
    box.send("가")
    box.send("나")
    box.close()
    log += "넣기 ${box.trySend("다").isSuccess}"
    box.consumeEach { log += it }
    log += "꺼내기 ${box.tryReceive().isClosed}"
}
```

**퀴즈 3 — 누가 닫나요?** `log`에는 무엇이 담길까요? 어떻게 고칠까요?

```kotlin title="ChannelReview.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/channels/ChannelReview.kt#quiz-who-closes"
suspend fun quizWhoCloses(log: MutableList<String>) = coroutineScope {
    val box = Channel<String>(capacity = 10)
    launch { box.send("빠른 사람"); box.close() }
    launch {
        delay(100.milliseconds)
        try { box.send("느린 사람") } catch (e: ClosedSendChannelException) { log += "느린 사람: 닫혀 있어요" }
    }
    for (item in box) log += item
}
```

**퀴즈 4 — 고치기.** 이 함수는 찾은 다음에도 끝나지 않아요. 왜일까요?

```kotlin fragment
suspend fun firstBig(): Int = coroutineScope {
    produce { var i = 0; while (true) send(i++) }.let { for (n in it) if (n > 100) return@let n; 0 }
}
```

> [!example]- 🧩 정답과 해설
> 1. ① `(0, [])`: 받는 사람이 없으니 하나도 못 넣어요. ② `(3, [1, 2, 3])`. ③ `(5, [5])`: 모두 성공하고 최신만 남아요. ④ `(5, [1, 2])`: 버려져도 성공이라고 답해요. ([[31-02_채널_용량과_오버플로_정책|31-02]])
> 2. `넣기 false`, `가`, `나`, `꺼내기 true`예요. 닫힌 뒤에는 넣을 수 없지만 남은 것은 꺼낼 수 있어요. ([[31-01_채널_기초|31-01]])
> 3. `빠른 사람`, `느린 사람: 닫혀 있어요`예요. 먼저 끝난 쪽이 닫아 버렸어요. 두 `launch`를 `coroutineScope`로 묶고 그 뒤에서 한 번 닫아요. ([[31-03_produce와_파이프라인|31-03]])
> 4. 값을 찾고 나와도 끝없이 만드는 코루틴은 `send`에서 기다려요. `coroutineScope`는 그 자식이 끝나기를 기다려요. 채널을 변수에 담아 `cancel()`하거나 `consume { }`로 감싸요. 콜드 `Flow`와 `first { it > 100 }`이면 저절로 멈춰요. ([[31-03_produce와_파이프라인|31-03]])

## 4. 한 프로그램으로 모아 보기

![[31-99_print-room.svg]]

사무실의 프린터는 한 대예요. 여럿이 부탁하고, 급한 것은 먼저 뽑아요. 부탁한 사람은 자기 것이 나올 때까지 기다려요.

**코드: 부탁 하나에 "다 됐어요"를 알릴 자리를 붙여요**

```kotlin title="ChannelReview.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/channels/ChannelReview.kt#print-job"
private class PrintJob(val title: String, val pages: Int, parent: Job) {
    val printed = CompletableDeferred<String>(parent)
}
```

**코드: 두 줄과 프린터를 맡은 코루틴 하나예요**

```kotlin title="ChannelReview.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/channels/ChannelReview.kt#print-room"
class PrintRoom(private val scope: CoroutineScope, private val printPage: suspend (String) -> Unit) {
    private val urgent = Channel<PrintJob>(capacity = 2)
    private val normal = Channel<PrintJob>(capacity = 2)

    init {
        scope.launch { while (true) print(nextJob() ?: break) }
    }

    suspend fun request(title: String, pages: Int, isUrgent: Boolean = false): String {
        val job = PrintJob(title, pages, scope.coroutineContext.job)
        (if (isUrgent) urgent else normal).send(job)
        return job.printed.await()
    }

    fun close() {
        urgent.close()
        normal.close()
    }

    private suspend fun nextJob(): PrintJob? = select {
        urgent.onReceiveCatching { it.getOrNull() ?: normal.receiveCatching().getOrNull() }
        normal.onReceive { it }
    }

    private suspend fun print(job: PrintJob) {
        repeat(job.pages) { printPage(job.title) }
        job.printed.complete("${job.title} ${job.pages}쪽")
    }
}
```

찾아봐요.

- **채널 두 개가 `private`**: 밖에서는 `request`와 `close`만 보여요. 채널을 쓴다는 것도 몰라요.
- **`capacity = 2`**: 셋째 부탁부터는 `request`가 줄에 서지도 못하고 기다려요. 부탁이 끝없이 쌓이지 않아요.
- **`urgent`가 위**: 둘 다 있으면 급한 것부터예요. 급한 부탁이 끊이지 않으면 보통 부탁은 굶어요. 여기서는 그러기로 정했어요.
- **`nextJob`의 `?:`**: 급한 줄이 닫혀 비면 그 절이 늘 골라져요. 그때는 보통 줄만 봐요. 둘 다 닫혀 비면 `null`이 되고 `break`로 끝나요.
- **`CompletableDeferred(parent)`**: 결과 하나를 돌려줄 자리예요. 부모를 정해 두어서, 인쇄실의 스코프가 취소되면 기다리던 사람도 함께 풀려나요.

한 쪽에 100ms가 걸리게 하고 불러 봤어요. 60ms에 접수를 마감했어요.

| 부탁 | 넣은 시각 | 나온 시각 | 까닭 |
|---|---|---|---|
| 보고서 3쪽 | 0ms | 300ms | 먼저 와서 바로 시작 |
| 사진 2쪽 | 0ms | 600ms | 보통 줄에서 기다림 |
| 입장권 1쪽(급함) | 50ms | 400ms | 하던 보고서가 끝난 다음 새치기 |

접수를 마감해도 받아 둔 부탁은 모두 나왔어요. `close()`는 "더는 안 받아요"이지 "그만해요"가 아니에요. 인쇄 중인 것을 끊고 싶었다면 스코프를 취소해야 해요.

## 5. 실습

[[실습_31_채널과_select]]에 문제 다섯 개가 있어요.

```bash
_examples/gradlew -p _실습 :31-channels-select:test
```

## 6. 스스로 확인하기

- [ ] 용량 0, `n`, `CONFLATED`, `UNLIMITED`에서 `send`가 멈추는 때를 말할 수 있어요.
- [ ] `close`와 `cancel`을 누가 언제 부르는지 설명할 수 있어요.
- [ ] 일꾼 여럿이 일을 나눠 맡는 코드를 채널로 쓸 수 있어요.
- [ ] 넣는 쪽이 여럿일 때 닫는 자리를 정할 수 있어요.
- [ ] `select`에서 아래 절이 굶는 까닭과 고치는 방법을 말할 수 있어요.
- [ ] 채널로 쓴 코드를 Flow로 바꿀 수 있는지 판단할 수 있어요.
