---
id: "30-03"
title: SharedFlow
part: "[[30-00_핫_스트림_지도]]"
type: concept
level: 2
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[30-01_콜드_스트림과_핫_스트림]]"
  - "[[29-05_Flow_버퍼링과_배압]]"
related:
  - "[[30-02_StateFlow]]"
  - "[[30-05_상태와_일회성_이벤트_설계]]"
  - "[[31-02_채널_용량과_오버플로_정책]]"
aliases: [SharedFlow, MutableSharedFlow, tryEmit, replay 캐시, extraBufferCapacity, 공유 흐름]
examples:
  - _examples/concurrency/src/commonMain/kotlin/conc/hot/SharedFlows.kt
  - _examples/concurrency/src/commonMain/kotlin/conc/hot/Subscribers.kt
viz: [conc-state-shared-flow]
sources:
  - coroutines-api:SharedFlow
  - coroutines-api:MutableSharedFlow
  - coroutines-api:MutableSharedFlow-function
  - coroutines-api:onSubscription
checked_kotlin: "2.5.0"
checked_on: 2026-12-23
status: review
tags: [kotlin/coroutines]
---

# 30-03. SharedFlow — 듣고 있는 모두에게 알리는 방송

> **한 줄 요약**: `SharedFlow`는 `emit`한 값을 그때 듣고 있는 모두에게 하나도 빠짐없이 나눠 주고, 늦게 온 사람에게는 정해 둔 개수만큼만 다시 들려줘요.

![[30-03_replay-for-latecomer.svg]]

- `emit`은 구독자 **모두**에게 가요. 같은 값도 또 가요.
- 구독자가 한 명도 없으면 값은 사라져요. `replay`만큼만 남아요.
- 느린 구독자가 있으면 `emit`이 **기다려요.** 기다리기 싫으면 버퍼와 넘칠 때의 규칙을 정해요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 지금 값을 하나 들고 있는 `StateFlow`를 봤어요.
> **이 노트**는 더 일반적인 핫 흐름이에요. 값을 들고 있는 대신, 일어난 일을 모두에게 전해요. 늦은 사람과 느린 사람을 어떻게 대할지 직접 정해요.
> **다음**은 콜드 흐름을 핫으로 바꾸는 [[30-04_stateIn과_shareIn|stateIn과 shareIn]]이에요.
>
> 이 노트의 목표
> 1. `replay`가 누구에게 무엇을 주는지 말할 수 있어요.
> 2. 느린 구독자가 있을 때 `emit`과 `tryEmit`이 어떻게 되는지 예측할 수 있어요.
> 3. 버퍼와 넘칠 때의 규칙을 상황에 맞게 고를 수 있어요.
>
> 읽는 시간 약 16분 · 회독 레벨 2

## 1. 왜 필요할까

대화방에 "안녕"을 두 번 보냈어요. `StateFlow`에 담으면 둘째 "안녕"은 같은 값이라 사라지고, 빠르게 온 말은 건너뛰어요. 말은 **상태가 아니라 일어난 일**이라 하나하나 전해야 해요.

리스너 목록을 직접 만들 수도 있어요. 그러면 등록과 해제, 스레드 안전, 느린 리스너를 다 챙겨야 해요. `SharedFlow`가 그 일을 대신해요.

## 2. 직관

학교의 **종**이에요. 종은 그때 학교에 있는 반 모두에게 들려요. 아무도 없는 방학에 울린 종은 누구도 못 들어요. 늦게 등교한 학생에게 아침 종을 다시 들려주지도 않아요. 필요하면 게시판에 마지막 공지 두 장을 붙여 둘 수는 있어요. 그것이 `replay = 2`예요.

## 3. 정확한 정의

```kotlin fragment
MutableSharedFlow<T>(replay = 0, extraBufferCapacity = 0, onBufferOverflow = BufferOverflow.SUSPEND)
```

| 매개변수 | 정하는 것 | 기본값 |
|---|---|---|
| `replay` | 새 구독자에게 먼저 줄 마지막 값의 개수 | 0 |
| `extraBufferCapacity` | 느린 구독자를 위해 `replay` 말고 더 쌓아 둘 칸 | 0 |
| `onBufferOverflow` | 칸이 다 찼을 때. `SUSPEND`(기다림), `DROP_OLDEST`(오래된 것 버림), `DROP_LATEST`(새것 버림) | `SUSPEND` |

> [!quote] 📜 명세 — [`SharedFlow`](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.flow/-shared-flow/)
> 새 구독자는 먼저 `replay` 캐시의 값을 받고, 그다음에 새로 내보내는 값을 받아요. 버퍼가 넘치는 일은 새 값을 받을 준비가 안 된 구독자가 하나라도 있을 때만 생겨요. 구독자가 없으면 최근 `replay`개만 저장되고, `emit`은 기다리지 않아요.

> [!tip] 🧩 비유가 깨지는 지점
> 종은 한 반이 시끄럽다고 멈춰 기다리지 않아요. 기본 설정의 `SharedFlow`는 **가장 느린 구독자가 앞의 값을 받을 때까지** 다음 종을 못 쳐요.

## 4. 가장 작은 예제

**코드: 안에서는 울리고, 밖에는 듣기만 하게 내놔요**

```kotlin title="SharedFlows.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/hot/SharedFlows.kt#bell"
class SchoolBell {
    private val _rings = MutableSharedFlow<String>()
    val rings: SharedFlow<String> = _rings.asSharedFlow()

    suspend fun ring(what: String) = _rings.emit(what)
}
```

**코드: 아무도 없을 때 한 번, 두 반이 듣는 동안 두 번**

```kotlin title="SharedFlows.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/hot/SharedFlows.kt#bell-use"
suspend fun ringThree(log: MutableList<String>) = coroutineScope {
    val bell = SchoolBell()
    bell.ring("아무도 없을 때")
    val classes = listOf("1반", "2반").map { room -> launch { bell.rings.collect { log += "$room $it" } } }
    delay(10.milliseconds)
    bell.ring("수업 시작")
    bell.ring("점심")
    delay(10.milliseconds)
    classes.forEach { it.cancel() }
}
```

**실행 결과: 두 반이 두 번씩**

```text fragment
1반 수업 시작
2반 수업 시작
1반 점심
2반 점심
```

`아무도 없을 때`는 어디에도 없어요. 오류도 나지 않았어요.

## 5. 실행 과정 따라가기

앞 노트에서 본 시각화의 뒤쪽 두 시나리오예요. 200ms의 두 번째 "안녕"이 전해지는지, 400ms에 온 준호가 `replay`에 따라 무엇을 받는지 봐요.

> [!viz] V25 · StateFlow와 SharedFlow
> 🌐 [웹에서 단계·일시정지·속도를 조절하며 보기](https://eom-tae-in.github.io/TaemuWiki/kotlin/viz/conc-state-shared-flow/)
> **학습 목표**: 전광판(StateFlow)과 대화방(SharedFlow)에 늦게 온 사람이 무엇을 받는지, 같은 값을 두 번 넣으면 몇 번 전해지는지, 느린 사람이 무엇을 건너뛰는지 시각과 함께 예측할 수 있어요.
>
> > [!note]- 단계별 설명 (시나리오 4개 · 21단계)
> > **① StateFlow: 늦게 온 사람** — 전광판에 1, 1, 2를 차례로 넣고, 준호는 400ms에 와요.
> > 1. 아직 아무도 골을 안 넣었는데 민지가 0을 받았어요. StateFlow에는 처음부터 값이 있어요. (Subscribers.kt 14행)
> > 2. 값이 바뀌자 민지가 받아요. (Subscribers.kt 17·14행)
> > 3. 1이 들어 있는데 또 1을 넣었어요. 민지에게는 아무 일도 없어요. 상태는 달라지지 않았으니까요. (Subscribers.kt 17행)
> >     - 🔮 1이 들어 있는 전광판에 1을 또 넣어요. 민지에게 1이 또 갈까요? → **안 간다**. StateFlow는 equals로 견줘서 같으면 무시해요.
> > 4. 2로 바뀌었어요. (Subscribers.kt 17·14행)
> > 5. 늦게 온 준호는 지금 값인 2를 바로 받아요. 0과 1은 못 받지만, 지금 점수를 아는 데는 충분해요. (Subscribers.kt 21행)
> >     - 🔮 400ms에 온 준호가 처음 받는 값은? → **2 하나**. 새 구독자는 지금 값 하나를 받아요.
> >
> > **② StateFlow: 느린 사람** — 전광판은 100ms마다 바뀌고, 민지는 하나를 보는 데 250ms가 걸려요.
> > 1. 민지가 0을 보기 시작해요. (Subscribers.kt 31행)
> > 2. 전광판은 민지를 기다리지 않아요. (Subscribers.kt 34행)
> > 3. 1은 아무도 못 본 채 2로 바뀌었어요. (Subscribers.kt 34행)
> > 4. 고개를 든 민지에게는 2가 보여요. 1은 건너뛰었어요. (Subscribers.kt 31행)
> >     - 🔮 민지가 0을 다 보고 고개를 들었어요. 다음에 받는 값은? → **2**. 쌓아 두지 않아요. 지금 값만 있어요.
> > 5. 또 바뀌고 있어요. (Subscribers.kt 34행)
> > 6. 마지막 값이에요. (Subscribers.kt 34행)
> > 7. 3을 건너뛰고 4를 받았어요. 중간은 놓쳐도 마지막 값은 꼭 받아요. (Subscribers.kt 31행)
> >
> > **③ SharedFlow: replay = 0** — 대화방에 세 번 말하고, 준호는 400ms에 들어와요.
> > 1. 첫 말이에요. 듣고 있던 민지가 받아요. (Subscribers.kt 48·45행)
> > 2. 같은 말을 또 했는데 이번에도 전해졌어요. SharedFlow는 앞 값과 같은지 보지 않아요. (Subscribers.kt 48·45행)
> >     - 🔮 "안녕"을 한 번 더 보내요. 민지는? → **또 받는다**. 대화에서는 같은 말을 두 번 하는 것도 일어난 일이에요. StateFlow와 다른 점이에요.
> > 3. 세 번째 말이에요. (Subscribers.kt 48·45행)
> > 4. 400ms에 들어온 준호는 그동안 조용했어요. 들어온 뒤의 말부터 받아요. (Subscribers.kt 54·45·52행)
> >     - 🔮 400ms에 들어온 준호가 처음 받는 말은? → **갈게**. replay가 0이면 지난 말은 어디에도 남아 있지 않아요.
> >
> > **④ SharedFlow: replay = 2** — 같은 대화방인데 마지막 두 마디를 남겨 둬요.
> > 1. 첫 말이에요. 듣고 있던 민지가 받아요. (Subscribers.kt 48·45행)
> > 2. 같은 말을 또 했는데 이번에도 전해졌어요. SharedFlow는 앞 값과 같은지 보지 않아요. (Subscribers.kt 48·45행)
> >     - 🔮 "안녕"을 한 번 더 보내요. 민지는? → **또 받는다**. 대화에서는 같은 말을 두 번 하는 것도 일어난 일이에요. StateFlow와 다른 점이에요.
> > 3. 세 번째 말이에요. (Subscribers.kt 48·45행)
> > 4. 들어오자마자 남아 있던 두 마디를 차례로 받아요. 이미 받은 민지에게는 다시 가지 않아요. (Subscribers.kt 52행)
> >     - 🔮 replay = 2인 방에 준호가 들어와요. → **마지막 두 마디를 받는다**. replay는 새로 온 사람에게만, 마지막 몇 개를 보여 주는 거예요.
> > 5. 이제부터는 둘이 똑같이 받아요. (Subscribers.kt 54·45·52행)
> >
> > 네 상황을 가상 시각 위에서 실제로 실행한 기록이에요. 시각, 순서, 줄 번호는 기록 그대로이고, "들고 있는 값" 줄은 코드에서 정한 값(지금 값과 replay)으로 그렸어요.

`replay = 2`여도 준호는 **세 마디 중 마지막 두 마디**만 받았어요. 이미 받은 민지에게는 다시 가지 않아요.

## 6. 내부에서는

### 값은 한 줄로 서 있고, 구독자마다 읽을 자리를 기억해요

`SharedFlow`는 값을 나눠 담지 않아요. 줄은 하나이고, 구독자마다 "다음에 읽을 자리"가 있어요. 가장 뒤처진 구독자가 읽은 칸은 지워도 돼요. 단, 마지막 `replay`개는 새로 올 사람을 위해 남겨요.

줄이 다 찼는데 뒤처진 구독자가 있으면 넘친 것이에요. 그때 어떻게 할지가 `onBufferOverflow`예요.

### 느린 사람 하나가 `emit`을 붙잡아요

![[30-03_slow-one-holds-emit.svg]]

값 하나에 100ms가 걸리는 구독자와 바로 받는 구독자에게 네 개를 보냈어요. 10ms에 보내기 시작해서, 아래 표의 시각은 그림보다 10ms씩 커요.

**코드: 버퍼와 넘칠 때의 규칙만 바꿔 가며 불러요**

```kotlin title="SharedFlows.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/hot/SharedFlows.kt#slow-one"
suspend fun slowListener(extra: Int, overflow: BufferOverflow, log: MutableList<String>) = coroutineScope {
    val news = MutableSharedFlow<Int>(extraBufferCapacity = extra, onBufferOverflow = overflow)
    val fast = launch { news.collect { log += "빠름 $it" } }
    val slow = launch { news.collect { delay(100.milliseconds); log += "느림 $it" } }
    delay(10.milliseconds)
    for (number in 1..4) news.emit(number)
    log += "다 보냄"
    delay(500.milliseconds)
    fast.cancel()
    slow.cancel()
}
```

| 부른 방법 | "다 보냄"의 시각 | 빠른 구독자 | 느린 구독자 |
|---|---|---|---|
| `slowListener(0, SUSPEND)` | 310ms | 1, 2, 3, 4 | 1, 2, 3, 4 |
| `slowListener(4, SUSPEND)` | 10ms | 1, 2, 3, 4 | 1, 2, 3, 4 |
| `slowListener(1, DROP_OLDEST)` | 10ms | 4 | 4 |

`DROP_OLDEST`의 줄은 뜻밖이에요. 빠른 구독자도 4만 받았어요. 네 개를 **쉬지 않고** 넣어서, 빠른 구독자도 받으러 올 틈이 없었어요. 버리는 규칙은 느린 사람만 골라서 적용되지 않아요.

### `tryEmit`은 기다리지 않는 대신 실패할 수 있어요

콜백처럼 중단할 수 없는 곳에서는 `emit` 대신 `tryEmit`을 불러요. 기다려야 하는 상황이면 `false`를 돌려주고 값을 버려요.

**코드: 버퍼가 없는 것과 한 칸 있는 것**

```kotlin title="SharedFlows.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/hot/SharedFlows.kt#try-emit"
suspend fun tryEmits(): List<Boolean> = coroutineScope {
    val plain = MutableSharedFlow<Int>()
    val buffered = MutableSharedFlow<Int>(extraBufferCapacity = 1)
    val nobody = plain.tryEmit(1)
    val listeners = listOf(plain, buffered).map { flow -> launch { flow.collect { delay(100.milliseconds) } } }
    delay(10.milliseconds)
    val results = listOf(nobody, plain.tryEmit(2), buffered.tryEmit(2), buffered.tryEmit(3))
    listeners.forEach { it.cancel() }
    results
}
```

결과는 `[true, false, true, false]`예요.

| 부른 곳 | 결과 | 까닭 |
|---|---|---|
| 버퍼 없음, 듣는 사람 없음 | `true` | 기다릴 사람이 없어요. 값은 사라졌어요 |
| 버퍼 없음, 듣는 사람 있음 | `false` | 넘겨줄 칸이 없어요 |
| 한 칸, 첫 값 | `true` | 칸에 넣었어요 |
| 한 칸, 이어서 둘째 값 | `false` | 칸이 찼어요 |

## 7. 다른 개념과의 관계

- [[30-02_StateFlow]]: `replay = 1`에 같은 값을 거르는 특별한 `SharedFlow`예요.
- [[31-02_채널_용량과_오버플로_정책]]: 넘칠 때의 규칙은 채널과 같은 `BufferOverflow`를 써요.
- [[29-08_callbackFlow와_channelFlow]]: 콜백을 흐름으로 바꾸는 다른 길이에요. 받는 사람마다 따로 등록해요.

## 8. 실전 판단 기준과 대안

| 상황 | 설정 |
|---|---|
| 하나도 잃으면 안 되고, 보내는 쪽이 기다려도 됨 | 기본값. `emit`을 써요 |
| 보내는 쪽이 `suspend`가 아님 | `extraBufferCapacity`를 넉넉히 두고 `tryEmit`의 결과를 확인해요 |
| 최신 것만 중요하고 기다리면 안 됨 | `extraBufferCapacity = 1, onBufferOverflow = DROP_OLDEST` |
| 늦게 온 사람도 최근 것을 봐야 함 | `replay = n` |
| 듣는 사람이 없을 때 온 것도 처리해야 함 | `SharedFlow`가 아니에요. [[31-01_채널_기초\|채널]]이나 상태에 담아요 |

듣는 사람이 생길 때까지 기다렸다 보내고 싶으면 `subscriptionCount`를 봐요.

**코드: 첫 구독자가 오면 보내기**

```kotlin title="SharedFlows.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/hot/SharedFlows.kt#count"
suspend fun whenSomeoneComes(log: MutableList<String>) = coroutineScope {
    val news = MutableSharedFlow<String>()
    val sender = launch {
        news.subscriptionCount.first { it > 0 }
        news.emit("첫 소식")
    }
    log += "듣는 사람 ${news.subscriptionCount.value}명"
    delay(100.milliseconds)
    log += "받음 ${news.first()}"
    sender.join()
}
```

## 9. 흔한 오해와 실패 사례

> [!warning] ⚠️ 함정: 구독하기 전에 보내서 답을 놓치기
> "질문을 보내고, 답이 오는 `SharedFlow`를 `first()`로 기다리기"를 이 순서로 쓰면, 답이 구독보다 먼저 와서 **영원히 기다릴 수 있어요.** 구독이 된 다음에 보내야 해요.

`onSubscription`의 블록은 구독자로 등록된 **다음에** 실행돼요. 여기서 질문을 보내면 답을 놓치지 않아요.

**코드: 등록된 다음에 물어봐요**

```kotlin title="SharedFlows.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/hot/SharedFlows.kt#on-subscription"
suspend fun askAfterReady(log: MutableList<String>) {
    val answers = MutableSharedFlow<String>()
    val answer = answers
        .onSubscription { log += "물어봄"; emit("(기다리는 중)") }
        .first()
    log += answer
}
```

> [!quote] 📜 명세 — [`onSubscription`](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.flow/on-subscription.html)
> 블록은 구독이 등록된 뒤에 불려요. 그래서 블록 안에서 일어난 일 때문에 원래 흐름에 나온 값은 이 수집자에게 전달되는 것이 보장돼요. `onStart`는 등록되기 전에 불려서 이 보장이 없어요.

### `replay`를 크게 하면 새로 온 사람이 옛 값을 또 받아요

![[30-03_whose-slots.svg]]

화면을 돌리면 새 구독자가 돼요. `replay`가 있으면 이미 본 알림까지 또 떠요. 느린 사람이 문제라면 `replay`가 아니라 `extraBufferCapacity`를 늘려요.

### 그 밖의 오해

- **"`emit`이 돌아오면 모두 처리했다"**: 받았다는 뜻이지 처리를 끝냈다는 뜻이 아니에요. 버퍼가 있으면 아직 받지도 않았을 수 있어요.

## 10. 주의점 — 성능·안전성·유지보수

- **구독자가 많으면**: `emit` 한 번의 일은 구독자 수에 비례해요. 공식 문서에 적힌 성질이에요.
- **`tryEmit`의 결과를 버리지 않기**: `false`는 값이 사라졌다는 뜻이에요. 적어도 기록을 남겨요.
- **앱 전체가 쓰는 방송 하나를 만들지 않기**: 누가 보내고 누가 듣는지 찾기 어려워져요. 기능마다 작은 `SharedFlow`를 둬요.
- **오류는 값으로**: `SharedFlow`는 실패로 끝날 수 없어요. 실패를 알리려면 실패를 나타내는 값을 보내요.

## 11. 확인 문제

1. `replay = 1`인 흐름에 구독자가 없을 때 1, 2, 3을 `emit`했어요. 그 뒤에 온 사람은 무엇을 받나요?
2. 버퍼가 없는 `SharedFlow`에 1초씩 걸리는 구독자가 하나 있어요. 세 번째 `emit`은 언제 돌아오나요?
3. `StateFlow`를 쓰면 안 되고 `SharedFlow`를 써야 하는 예를 하나 들어요.

> [!example]- 🧩 정답과 해설
> 1. 3이에요. 구독자가 없으면 최근 `replay`개만 남아요. `emit` 세 번은 모두 바로 돌아왔어요.
> 2. 약 2초 뒤예요. 첫 값은 바로 가져가고, 둘째는 첫 값의 처리가 끝나는 1초에, 셋째는 2초에 가져가요. 위의 표에서 100ms짜리 구독자가 네 번째를 310ms에 가져간 것과 같아요.
> 3. 버튼을 두 번 누른 일처럼 같은 값이 이어져도 두 번 전해야 하는 것, 채팅처럼 중간 값을 건너뛰면 안 되는 것이에요.

## 12. 핵심 정리

`SharedFlow`는 `emit`한 값을 구독 중인 모두에게 전하고, 같은 값도 거르지 않아요. 새로 온 구독자는 `replay`개를 먼저 받아요. 느린 구독자가 있으면 `emit`이 기다리고, `extraBufferCapacity`와 `onBufferOverflow`로 이를 바꿔요. 구독자가 없을 때의 값은 `replay`에 남은 것 말고는 사라져요.

## 이 개념이 쓰이는 코틀린 노트

- [[30-04_stateIn과_shareIn]]
- [[30-05_상태와_일회성_이벤트_설계]]
- [[31-05_채널과_Flow_선택_기준]]
