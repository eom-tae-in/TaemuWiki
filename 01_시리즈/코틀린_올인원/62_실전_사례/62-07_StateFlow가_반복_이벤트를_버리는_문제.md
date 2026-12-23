---
id: "62-07"
title: StateFlow가 반복 이벤트를 버리는 문제
part: "[[62-00_실전_사례_지도]]"
type: case
level: 2
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[30-02_StateFlow]]"
  - "[[30-05_상태와_일회성_이벤트_설계]]"
related:
  - "[[30-03_SharedFlow]]"
  - "[[31-05_채널과_Flow_선택_기준]]"
aliases: [알림이 한 번만 떠요, 스낵바가 안 떠요, 같은 값 무시, StateFlow 이벤트]
examples:
  - _examples/concurrency/src/commonMain/kotlin/conc/cases/RepeatedEvents.kt
  - _examples/concurrency/src/commonTest/kotlin/conc/cases/CasesTest.kt
sources:
  - coroutines-api:StateFlow
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/coroutines]
---

# 62-07. StateFlow가 반복 이벤트를 버리는 문제 — 두 번째 "담았어요"가 안 떠요

> **한 줄 요약**: `StateFlow`는 지금 상태를 알려 주는 도구라 같은 값이 또 오면 버리니, "일어난 일"을 담으려면 번호를 붙여 서로 다른 값으로 만들고 보여 준 뒤에 지워요.

![[62-07_three-presses.svg]]

- 같은 글이 두 번 오면 `StateFlow`는 **달라진 것이 없다**고 봐요.
- `null`로 지웠다가 다시 넣어도 소용없어요. 받는 쪽은 마지막 값만 봐요.
- 상태라면 `StateFlow`, 일어난 일이라면 **번호**가 필요해요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[30-02_StateFlow|StateFlow]]가 같은 값을 거른다는 것과 [[30-05_상태와_일회성_이벤트_설계|이벤트를 상태로 다루는 설계]]를 배웠어요.
> **이 노트**는 그 설계를 모르고 만든 코드가 어떻게 고장 나고, 급히 고친 코드가 왜 또 고장 나는지 봐요.
> **다음** 사례는 이름만 보고 넘긴 [[62-08_SupervisorJob을_인자로_넘기는_실수|SupervisorJob]]이에요.
>
> 이 노트의 목표
> 1. 알림이 사라지는 두 가지 까닭을 구별할 수 있어요.
> 2. 급한 고치기 두 가지가 왜 부족한지 설명할 수 있어요.
> 3. 하나도 잃지 않는 알림을 만들 수 있어요.
>
> 읽는 시간 약 11분 · 회독 레벨 2

## 1. 증상

메뉴를 누르면 아래에 "담았어요"가 떴다 사라지는 화면이에요.

- 첫 번째는 떠요. 이어서 눌러도 안 떠요. 장바구니에는 잘 담겼어요.
- 손님은 안 담긴 줄 알고 또 눌러요. 라떼가 넉 잔이 돼요.
- 다른 화면에 다녀오면 이미 봤던 "담았어요"가 또 떠요.

## 2. 재현

**코드: 알림을 상태에 담았어요**

```kotlin title="RepeatedEvents.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/cases/RepeatedEvents.kt#cart"
class CartModel {
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun add() { _message.value = "담았어요" }
}
```

**코드: 단추를 세 번 누르고 화면에 뜬 것을 모아요**

```kotlin title="RepeatedEvents.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/cases/RepeatedEvents.kt#press"
/** 단추를 세 번 누르고, 화면에 뜬 알림을 모은다 */
suspend fun toastsAfterThreePresses(messages: Flow<String?>, press: suspend () -> Unit): List<String> = coroutineScope {
    val shown = mutableListOf<String>()
    val screen = launch { messages.filterNotNull().collect { shown += it } }
    repeat(3) { delay(100.milliseconds); press() }
    delay(100.milliseconds)
    screen.cancel()
    shown
}
```

세 번 눌렀는데 `[담았어요]` 하나예요.

## 3. 원인 찾기

`add()`에 로그를 넣으면 세 번 다 찍혀요. `collect` 안에 넣으면 한 번이에요. 값은 그 사이에서 사라졌어요.

![[62-07_same-value.svg]]

> [!quote] 📜 명세 — [`StateFlow` API](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.flow/-state-flow/)
> `StateFlow`의 값은 `equals`로 비교해서 합쳐요. 새 값이 이전 값과 같으면 수집하는 쪽에 전하지 않아요. 수집하는 쪽이 느리면 중간 값을 건너뛰지만, 가장 최근 값은 꼭 받아요.

온도계를 생각하면 자연스러워요. 24도에서 또 24도라면 알릴 것이 없어요. "담았어요"는 온도가 아니라 **초인종**이에요. 두 번 울리면 두 번 들려야 해요. 도구를 잘못 골랐어요.

셋째 증상도 까닭이 같아요. 상태는 새로 온 사람에게 지금 값을 바로 알려 줘요. 돌아온 화면은 남아 있던 "담았어요"를 받아요.

## 4. 고치기

### 급히 고친 코드 둘

**코드: 한 번 지웠다가 다시 넣어요**

```kotlin title="RepeatedEvents.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/cases/RepeatedEvents.kt#clear-first"
class ClearingCartModel {
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun add() {
        _message.value = null         // 지웠다가
        _message.value = "담았어요"    // 다시 넣으면 새 값이겠지?
    }
}
```

여전히 `[담았어요]` 하나예요. 두 줄이 쉬지 않고 이어져서 받는 쪽이 `null`을 볼 틈이 없어요.

![[62-07_blink.svg]]

더 나쁜 것은 **가끔 된다**는 점이에요. 받는 쪽이 다른 스레드에서 돌면 운 좋게 `null`을 볼 때가 있어요. 내 컴퓨터에서 되면 고쳤다고 믿게 돼요.

**코드: 거르지 않는 `SharedFlow`로 바꿔요**

```kotlin title="RepeatedEvents.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/cases/RepeatedEvents.kt#shared"
class SharedCartModel {
    private val _messages = MutableSharedFlow<String>()
    val messages: Flow<String> = _messages.asSharedFlow()

    suspend fun add() = _messages.emit("담았어요")
}
```

세 번 다 떠요. 대신 **화면이 없을 때 생긴 알림**은 아무도 못 받아요. 화면을 돌리는 짧은 사이에 결제가 끝나면 "결제했어요"가 사라져요.

### 번호를 붙이고, 보여 준 것은 지워요

**코드: 서로 다른 값이 되니 거를 수 없어요**

```kotlin title="RepeatedEvents.kt" snippet="_examples/concurrency/src/commonMain/kotlin/conc/cases/RepeatedEvents.kt#numbered"
data class Toast(val id: Int, val text: String)

class NumberedCartModel {
    private val _toasts = MutableStateFlow(emptyList<Toast>())
    val toasts: StateFlow<List<Toast>> = _toasts.asStateFlow()

    fun add() = _toasts.update { it + Toast(id = (it.lastOrNull()?.id ?: 0) + 1, "담았어요") }
    fun shown(toast: Toast) = _toasts.update { it - toast }
}
```

화면은 맨 앞의 알림을 띄우고 `shown()`을 불러요. 지운 것은 돌아와도 다시 안 뜨고, 못 본 것은 남아 있어요. 증상 셋이 한꺼번에 고쳐져요.

> [!warning] ⚠️ 함정: 알림마다 이렇게 만들 필요는 없어요
> 먼저 상태로 보여 줄 수 있는지 봐요. 장바구니 그림 옆의 숫자가 2에서 3이 되면 "담았어요"가 없어도 알아요. 숫자는 상태라서 `StateFlow`가 딱 맞아요.

## 5. 다시 생기지 않게

**코드: 화면이 없을 때 한 번, 있을 때 두 번 누르고 번호를 봐요**

```kotlin title="CasesTest.kt" snippet="_examples/concurrency/src/commonTest/kotlin/conc/cases/CasesTest.kt#numbered-test"
@Test
fun everyPressShowsAToast() = runTest {
    val cart = NumberedCartModel()
    cart.add()   // 화면이 아직 없을 때도
    val shown = mutableListOf<Int>()
    backgroundScope.launch {
        cart.toasts.collect { toasts -> toasts.firstOrNull()?.let { shown += it.id; cart.shown(it) } }
    }
    repeat(2) { cart.add() }
    delay(100.milliseconds)
    assertEquals(listOf(1, 2, 3), shown)
}
```

- **테스트**: 알림을 테스트할 때는 **같은 일을 두 번** 시켜요. 한 번만 시키면 이 사고는 안 보여요.
- **리뷰**: `StateFlow<String?>`나 `StateFlow<Event?>`가 보이면 물어봐요. "같은 것이 두 번 오면요?"
- **이름**: `message`보다 `toasts`나 `pendingMessages`라고 지어요. 쌓이는 것이라는 뜻이 보여요.

## 6. 확인 문제

1. "담았어요"와 "쿠폰을 썼어요"를 쉬지 않고 이어서 넣었어요. 글이 서로 다른데 `CartModel` 방식에서 둘 다 뜰까요?
2. 누가 `data class Toast(val text: String)`에서 번호를 뺐어요. 무엇이 다시 고장 날까요?
3. 재생 시간을 0.1초마다 `StateFlow<Int>`(초)에 넣어요. 같은 초가 열 번씩 와요. 이것도 고쳐야 할까요?

> [!example]- 🧩 정답과 해설
> 1. 뒤의 것만 떠요. 이번에는 같은 값이라서가 아니라 받는 쪽이 중간 값을 건너뛰어서예요. 3절의 "느리면 건너뛴다"가 이것이에요.
> 2. 처음 사고가 되돌아와요. 화면이 하나를 지운 바로 그 순간에 또 담으면 목록은 `[담았어요]`, `[]`, `[담았어요]`로 바뀌어요. 화면은 가운데를 못 보고 "아까와 같은 목록"이라며 넘어가요. 돌려 보니 알림 하나가 목록에 남은 채 끝까지 안 떴어요.
> 3. 아니에요. 화면이 보여 주는 초가 그대로면 다시 그릴 까닭이 없어요. 걸러 주는 덕에 이득을 봐요. 상태에는 맞는 도구예요.

## 7. 핵심 정리

`StateFlow`는 같은 값이면 전하지 않고, 받는 쪽이 느리면 중간 값을 건너뛰어요. 그래서 일어난 일을 담으면 두 번째 알림이 사라져요. `null`로 지웠다 넣어도 받는 쪽은 못 보고, `SharedFlow`는 화면이 없을 때의 것을 잃어요. 번호를 붙여 목록에 쌓고 보여 준 뒤에 지우면 하나도 잃지 않아요.

## 이 개념이 쓰이는 코틀린 노트

- [[30-02_StateFlow]] — 같은 값을 거르는 규칙
- [[30-05_상태와_일회성_이벤트_설계]] — 처음부터 바르게 설계하기
- [[31-05_채널과_Flow_선택_기준]] — 채널이 맞는 경우
- [[59-07_Compose_상태와_끌어올리기]] — 화면이 상태를 그리는 방식
