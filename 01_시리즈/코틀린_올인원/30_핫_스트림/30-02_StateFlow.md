---
id: "30-02"
title: StateFlow
part: "[[30-00_핫_스트림_지도]]"
type: concept
level: 2
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[30-01_콜드_스트림과_핫_스트림]]"
  - "[[13-06_data_class]]"
related:
  - "[[30-03_SharedFlow]]"
  - "[[30-04_stateIn과_shareIn]]"
  - "[[29-05_Flow_버퍼링과_배압]]"
aliases: [StateFlow, MutableStateFlow, asStateFlow, 상태 흐름]
examples:
  - _examples/concurrency/src/commonMain/kotlin/conc/hot/StateFlows.kt
  - _examples/concurrency/src/commonMain/kotlin/conc/hot/Subscribers.kt
  - _examples/concurrency/src/compileErrors/kotlin/conc/hot/StateFlowErrors.kt
viz: [conc-state-shared-flow]
sources:
  - coroutines-api:StateFlow
  - coroutines-api:MutableStateFlow
  - coroutines-api:update
  - android-docs:stateflow-sharedflow
checked_kotlin: "2.5.0"
checked_on: 2026-12-23
status: review
tags: [kotlin/coroutines]
---

# 30-02. StateFlow — 지금 값을 늘 하나 들고 있는 흐름

> **한 줄 요약**: `StateFlow`는 지금 값을 하나 들고 있다가, 새로 온 사람에게 바로 보여 주고, 값이 달라질 때마다 알려 줘요.

![[30-02_state-latest-only.svg]]

- 처음 값이 꼭 있어요. 그래서 언제든 `.value`로 지금 값을 읽어요.
- **같은 값**(`equals`)을 넣으면 아무 일도 없어요. 느린 사람은 중간 값을 건너뛰고 마지막 값을 받아요.
- 값을 고칠 때는 `update { it.copy(…) }`로 **새 값**을 만들어요. 들어 있는 목록을 직접 고치면 아무도 몰라요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 받는 사람과 따로 살아 있는 핫 흐름을 봤어요.
> **이 노트**는 핫 흐름 가운데 "지금 어떤가"를 담는 것이에요. 화면, 장바구니, 로그인처럼 하나뿐인 상태에 써요.
> **다음**은 "무슨 일이 일어났나"를 알리는 [[30-03_SharedFlow|SharedFlow]]예요.
>
> 이 노트의 목표
> 1. 새 구독자와 느린 구독자가 받는 값을 예측할 수 있어요.
> 2. 읽기 전용으로 내놓고 안전하게 고치는 클래스를 쓸 수 있어요.
> 3. 값을 바꿨는데 화면이 안 바뀌는 까닭을 찾을 수 있어요.
>
> 읽는 시간 약 15분 · 회독 레벨 2

## 1. 왜 필요할까

점수를 `var score = 0`에 두면 언제든 읽을 수 있어요. 하지만 바뀐 것을 화면이 알 방법이 없어요. 반대로 콜백이나 보통의 흐름은 바뀔 때 알려 주지만, 막 켜진 화면이 **"지금 몇 점이지?"를** 물을 수 없어요.

`StateFlow`는 둘을 합친 것이에요. **읽을 수 있는 변수이면서, 바뀌면 알려 주는 흐름**이에요.

## 2. 직관

경기장의 **전광판**이에요. 늦게 들어온 사람도 고개만 들면 지금 점수를 알아요. 지난 점수는 적혀 있지 않아요. 매점에 다녀온 사람은 그사이의 점수를 못 봤지만, 지금 점수는 정확히 알아요.

## 3. 정확한 정의

| 이름 | 하는 일 |
|---|---|
| `StateFlow<T>` | 읽기 전용이에요. `value`로 읽고 `collect`로 지켜봐요 |
| `MutableStateFlow<T>(처음 값)` | 고칠 수 있어요. `value = …`나 `update { … }`로 바꿔요 |
| `asStateFlow()` | 고칠 수 있는 것을 읽기 전용으로 감싸요 |

> [!quote] 📜 명세 — [`StateFlow`](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.flow/-state-flow/)
> 상태 흐름에는 항상 값이 있어서 `value`로 언제든 안전하게 읽을 수 있어요. 바뀐 값은 항상 합쳐져요. 느린 수집자는 빠른 갱신을 건너뛰지만, 가장 최근에 내보낸 값은 항상 받아요. 새 값이 앞의 값과 `equals`로 같으면 내보내지 않아요. 상태 흐름은 끝나지 않고 실패를 나타낼 수도 없어요.

> [!tip] 🧩 비유가 깨지는 지점
> 전광판은 누가 숫자를 지웠다 다시 써도 깜박임이 보여요. `StateFlow`는 **같은 값을 다시 넣으면 깜박이지도 않아요.** "같은 일이 또 일어났다"를 전할 수 없어요.

## 4. 가장 작은 예제

**코드: 안에서는 고치고, 밖에는 읽기 전용으로 내놔요**

```kotlin title="StateFlows.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/hot/StateFlows.kt#scoreboard"
class Scoreboard {
    private val _score = MutableStateFlow(0)
    val score: StateFlow<Int> = _score.asStateFlow()

    fun goal() = _score.update { it + 1 }
}
```

- `_score`는 이 클래스만 고쳐요. 이름 앞의 밑줄은 "밖에 내놓는 짝이 있다"는 관례예요.
- `score`의 타입은 `StateFlow<Int>`라서 밖에서 바꿀 수 없어요.

읽는 데는 코루틴이 필요 없어요. `board.score.value`는 보통의 프로퍼티예요.

**코드: 바꾸기 전과 뒤를 읽어요**

```kotlin title="StateFlows.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/hot/StateFlows.kt#read-now"
suspend fun readNow(): List<Int> {
    val board = Scoreboard()
    val before = board.score.value
    board.goal()
    board.goal()
    return listOf(before, board.score.value, board.score.first())
}
```

결과는 `[0, 2, 2]`예요. `first()`도 기다리지 않고 지금 값을 바로 돌려줬어요.

밖에서 점수를 고치려고 하면 컴파일이 안 돼요.

**코드: 읽기 전용이라 막혀요**

```kotlin title="StateFlowErrors.kt" snippet="_examples/concurrency/src/compileErrors/kotlin/conc/hot/StateFlowErrors.kt#read-only"
class Scoreboard {
    private val _score = MutableStateFlow(0)
    val score: StateFlow<Int> = _score.asStateFlow()
}

fun cheat(board: Scoreboard) {
    board.score.value = 99 // ❌ 컴파일 오류(VAL_REASSIGNMENT)
}
```

**컴파일러의 말**

```text fragment
'val' cannot be reassigned.
```

## 5. 실행 과정 따라가기

`StateFlow: 늦게 온 사람`에서는 1을 두 번 넣은 200ms와 준호가 온 400ms를, `StateFlow: 느린 사람`에서는 민지가 건너뛴 값을 봐요. `SharedFlow`로 시작하는 두 시나리오는 다음 노트에서 써요.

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

늦게 온 준호는 0과 1을 몰라도 괜찮아요. 상태에서 중요한 것은 **어떻게 여기까지 왔나**가 아니라 **지금 어떤가**예요. 지나온 값이 하나하나 중요하면 `StateFlow`에 담을 것이 아니에요.

## 6. 내부에서는

### 값은 한 칸이고, 사람마다 "마지막으로 본 값"을 기억해요

`StateFlow`에는 줄이 없어요. 값이 바뀌면 구독자를 깨우고, 깬 구독자는 **그때 칸에 있는 값**을 읽어요. 읽은 값이 자기가 마지막으로 받은 값과 같으면 받지 않은 것으로 쳐요. 그래서 바쁜 사이에 `2 → 5 → 2`로 돌아오면 바뀐 줄도 몰라요.

공식 문서는 `StateFlow`를 다음 `SharedFlow`와 똑같이 움직인다고 설명해요.

```kotlin fragment
val shared = MutableSharedFlow<Int>(replay = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
shared.tryEmit(0)                          // 처음 값
val state = shared.distinctUntilChanged()  // 같은 값은 거르기
```

### `update`는 다른 코루틴이 끼어들면 다시 계산해요

![[30-02_lost-goal.svg]]

`_score.value = _score.value + 1`은 읽기와 쓰기 두 걸음이라 그 사이에 다른 스레드가 끼어들 수 있어요. `update { it + 1 }`에서는 늦은 쪽이 새 값 4를 다시 읽고 **블록을 한 번 더 불러서** 5를 써요.

> [!quote] 📜 명세 — [`update`](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.flow/update.html)
> 값을 한 덩어리의 동작으로 바꿔요. 값을 동시에 바꾸는 곳이 있으면 블록이 여러 번 불릴 수 있어요.

그래서 블록에는 계산만 넣어요. 서버에 보내거나 목록에 적는 일을 넣으면 두 번 일어날 수 있어요. 이렇게 확인하고 바꾸는 방식은 [[32-02_원자적_연산_API와_선택_기준]]에서 더 다뤄요.

## 7. 다른 개념과의 관계

- [[29-05_Flow_버퍼링과_배압]]: 중간 값을 건너뛰는 것이 `conflate`예요. `StateFlow`에는 처음부터 들어 있어요.
- [[13-06_data_class]]: `equals`와 `copy`를 만들어 줘서 상태를 담기에 좋아요.
- [[29-03_Flow_연산자]]: `combine`으로 여러 상태를 합쳐요.

**코드: 두 전광판을 합친 흐름**

```kotlin title="StateFlows.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/hot/StateFlows.kt#derived"
fun total(home: StateFlow<Int>, away: StateFlow<Int>): Flow<String> =
    combine(home, away) { ours, theirs -> "$ours : $theirs" }
```

결과의 타입은 `StateFlow`가 아니라 `Flow`예요. 연산자를 거치면 콜드 흐름이 되고 `value`가 없어져요. 다시 상태로 만들려면 [[30-04_stateIn과_shareIn|stateIn]]을 써요.

## 8. 실전 판단 기준과 대안

| 담을 것 | 고를 것 |
|---|---|
| 지금 값이 중요하고, 같은 값은 무시해도 됨 | `StateFlow` |
| 같은 값이 또 와도 전해야 함. 버튼 눌림, 새 메시지 | [[30-03_SharedFlow\|SharedFlow]]나 [[31-01_채널_기초\|채널]] |
| 바뀐 것을 알릴 필요가 없음 | 보통의 `var`나 `val` |
| 조건이 될 때까지 기다림 | `state.first { 조건 }` |

여러 값이 함께 바뀌면 흐름을 여러 개 두지 말고 **데이터 클래스 하나**에 담아요. 물건은 바뀌었는데 쿠폰은 옛것인 중간 상태가 보이지 않아요.

**코드: 장바구니 상태를 한 덩어리로**

```kotlin title="StateFlows.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/hot/StateFlows.kt#cart"
data class Cart(val items: List<String> = emptyList(), val coupon: Boolean = false)

class CartModel {
    private val _cart = MutableStateFlow(Cart())
    val cart: StateFlow<Cart> = _cart.asStateFlow()

    fun add(item: String) = _cart.update { it.copy(items = it.items + item) }

    fun useCoupon() = _cart.update { it.copy(coupon = true) }
}
```

**코드: 세 골이 날 때까지 기다리기**

```kotlin title="StateFlows.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/hot/StateFlows.kt#wait-until"
suspend fun waitForWin(score: StateFlow<Int>): Int = score.first { it >= 3 }
```

## 9. 흔한 오해와 실패 사례

### 들어 있는 목록을 직접 고치면 화면이 안 바뀌어요

![[30-02_same-list-or-new.svg]]

> [!warning] ⚠️ 함정: `MutableList`를 담고 내용을 바꾸기
> 오류도 경고도 없이 화면만 그대로라서 찾기 어려워요.

**코드: 목록에 "배"를 넣고, 같은 목록을 다시 넣어 봐요**

```kotlin title="StateFlows.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/hot/StateFlows.kt#mutable-trap"
suspend fun mutableTrap(): List<String> = coroutineScope {
    val seen = mutableListOf<String>()
    val items = MutableStateFlow(mutableListOf("사과"))
    val watching = record(items, seen)
    delay(10.milliseconds)
    items.value.add("배")
    items.value = items.value
    delay(10.milliseconds)
    watching.cancel()
    seen
}
```

본 것은 `[[사과]]`뿐이에요. 고친 것은 목록의 **내용**이고, `StateFlow`가 들고 있는 것은 목록 **그 자체**예요. 같은 목록을 다시 넣어도 앞 값과 같으니 무시돼요.

**코드: 새 목록을 만들어 넣어요**

```kotlin title="StateFlows.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/hot/StateFlows.kt#immutable"
suspend fun immutableList(): List<String> = coroutineScope {
    val seen = mutableListOf<String>()
    val items = MutableStateFlow(listOf("사과"))
    val watching = record(items, seen)
    delay(10.milliseconds)
    items.update { it + "배" }
    delay(10.milliseconds)
    watching.cancel()
    seen
}
```

이번에는 `[[사과], [사과, 배]]`를 봤어요. 상태에는 `List`처럼 바꿀 수 없는 것만 담아요.

### 그 밖의 오해

- **"넣은 만큼 전해진다"**: 1, 2, 3을 연달아 넣으면 3만 받을 수 있어요. 횟수가 중요하면 `StateFlow`가 아니에요.
- **"다 끝나면 `collect`가 돌아온다"**: 끝이 없어요. 끝이 필요하면 `Finished` 같은 상태를 만들고 `first { it is Finished }`로 기다려요.
- **"값이 없는 처음을 표현할 수 없다"**: `null`이나 `Loading`을 처음 값으로 둬요. 0이나 빈 목록을 넣으면 "없음"과 "아직 모름"이 섞여요.

## 10. 주의점 — 성능·안전성·유지보수

- **비교 비용**: 넣을 때마다 `equals`를 불러요. 아주 큰 목록을 자주 바꾸면 비교도 그만큼 해요.
- **`equals`가 엉뚱한 클래스**: 규칙을 어긴 `equals`에서는 동작이 정해져 있지 않다고 문서에 적혀 있어요. 배열을 담은 데이터 클래스도 조심해요. 배열은 내용이 같아도 다르다고 나와서 같은 상태가 또 전해져요.
- **예외를 담을 수 없음**: 실패도 값이에요. `sealed interface`로 상태의 종류를 만들어요. ([[19-06_오류_모델링_선택_기준]])
- **직접 구현하지 않기**: `StateFlow` 인터페이스는 앞으로 함수가 더해질 수 있어서 상속하지 말라고 정해져 있어요. `MutableStateFlow(…)`로 만들어요.

## 11. 확인 문제

1. `MutableStateFlow(5)`를 아무도 수집하지 않는데 7을 넣었어요. 그 뒤에 온 구독자는 무엇을 받나요?
2. 구독자가 바쁜 사이에 1에서 2로 바꿨다가 다시 1로 돌렸어요. 구독자는 무엇을 받나요?
3. `_cart.value = _cart.value.copy(coupon = true)`를 두 스레드가 부르는 코드에서 `update`로 바꾸라고 해요. 왜일까요?

> [!example]- 🧩 정답과 해설
> 1. 7이에요. 지금 값 하나만 있어요. 5는 덮였어요.
> 2. 아무것도 안 받아요. 고개를 들었을 때의 값이 마지막으로 본 1과 같아요.
> 3. 읽고 나서 쓰기 전에 다른 스레드가 물건을 넣으면, 옛 장바구니의 복사본으로 덮어서 그 물건이 사라져요. `update`는 그사이에 바뀌었으면 새 값으로 다시 계산해요.

## 12. 핵심 정리

`StateFlow`는 지금 값을 하나 들고 있고, `value`로 언제든 읽을 수 있어요. 새 구독자는 지금 값을 바로 받고, 느린 구독자는 중간을 건너뛰어 마지막 값을 받아요. `equals`로 같은 값은 전하지 않으니, 상태에는 바꿀 수 없는 값을 담고 새로 만들어 넣어요. 고칠 때는 `update`를 쓰고, 밖에는 `asStateFlow()`로 읽기 전용만 내놔요.

## 이 개념이 쓰이는 코틀린 노트

- [[30-04_stateIn과_shareIn]]
- [[30-05_상태와_일회성_이벤트_설계]]
- [[32-02_원자적_연산_API와_선택_기준]]
