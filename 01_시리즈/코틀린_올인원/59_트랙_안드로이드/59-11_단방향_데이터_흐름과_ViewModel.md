---
id: "59-11"
title: 단방향 데이터 흐름과 ViewModel
part: "[[59-00_트랙_안드로이드_지도]]"
type: concept
level: 2
scope: platform
platforms: [android]
stability: stable
prereq:
  - "[[59-04_수명_주기를_고려한_Flow_수집]]"
  - "[[59-07_Compose_상태와_끌어올리기]]"
related:
  - "[[30-05_상태와_일회성_이벤트_설계]]"
  - "[[53-07_코틀린으로_표현하는_아키텍처]]"
  - "[[20-04_불변성_전략]]"
aliases: [단방향 데이터 흐름, UDF, unidirectional data flow, UiState, SavedStateHandle]
examples:
  - _examples/android-lab/app/src/main/kotlin/cafe/OrderViewModel.kt
  - _examples/android-lab/app/src/main/kotlin/cafe/MenuViewModel.kt
  - _examples/android-lab/app/src/test/kotlin/cafe/OrderFlowTest.kt
sources:
  - android-docs:ui-layer
  - android-docs:ui-events
  - android-docs:state-production
  - android-docs:viewmodel
  - android-docs:viewmodel-savedstate
  - android-docs:architecture-recommendations
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/android]
---

# 59-11. 단방향 데이터 흐름과 ViewModel — 상태는 내려오고 사건은 올라가요

> **한 줄 요약**: 화면은 "눌렸어요"만 알리고, `ViewModel`이 규칙대로 **새 상태 하나**를 만들어 내려 줘요. 값을 고치는 곳이 하나라서 버그를 찾을 곳도 하나예요.

![[59-11_loop.svg]]

- 화면이 보는 것은 `uiState` 하나예요.
- 눌렀을 때는 `ViewModel`의 함수를 불러요.
- "주문됐어요" 같은 알림도 상태에 적어 둬요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[59-07_Compose_상태와_끌어올리기|상태를 부모로 끌어올리는]] 법과 [[59-04_수명_주기를_고려한_Flow_수집|보일 때만 모으는]] 법을 봤어요.
> **이 노트**는 그 상태를 화면 밖까지 끌어올려요.
> **다음**은 `ViewModel`이 자료를 받아 오는 [[59-12_데이터_계층과_로컬_DB|데이터 계층]]이에요.
>
> 이 노트의 목표
> 1. 버튼 한 번이 지나가는 길을 그릴 수 있어요.
> 2. 화면 상태를 `data class`와 `sealed` 중에서 고를 수 있어요.
> 3. 한 번짜리 알림을 잃어버리지 않게 다룰 수 있어요.
>
> 읽는 시간 약 13분 · 회독 레벨 2

## 1. 왜 필요할까

주문 버튼에 코드를 바로 적었어요. 서버를 부르고, 글을 바꾸고, 버튼을 잠가요. 잘 돼요.

그런데 휴대폰을 돌리자 "보내는 중"이 사라졌어요. 손님은 안 눌린 줄 알고 또 눌러요. 라테가 두 잔 나와요. 어디서 고쳐야 할까요? 버튼을 잠그는 코드가 세 군데에 흩어져 있어요.

## 2. 직관

식당의 주문 화면판을 떠올려요. 손님은 벨만 눌러요. 주방이 음식을 만들고 화면판의 숫자를 바꿔요. 손님이 화면판에 손을 대지는 않아요.

그래서 숫자가 틀리면 주방만 보면 돼요.

> [!tip] 🧩 비유가 깨지는 지점
> 화면판은 숫자 칸 하나를 바꿔요. 앱에서는 상태를 **통째로 새로 만들어** 바꿔 끼워요. 반만 바뀐 상태가 보이지 않게 하려는 거예요.

## 3. 정확한 정의

- **단방향 데이터 흐름**: 상태는 위에서 아래로, 사건은 아래에서 위로만 흐르게 하는 구조예요. 영어로 UDF라고 줄여요.
- **UI 상태**: 화면을 그리는 데 필요한 값을 모은 불변 객체예요. 이름은 보통 `화면이름UiState`예요.

> [!info] 🖥️ 플랫폼: Android — [아키텍처 권고](https://developer.android.com/topic/architecture/recommendations)
> 단방향 흐름, 화면마다 `uiState` 하나, `ViewModel`에서 화면으로 사건을 보내지 않기를 모두 **강하게 권장**해요. `ViewModel`은 화면 단위에만 쓰고, `Activity`나 `Context`를 들지 않게 해요.

"화면 단위에만"은 버튼이나 카드 같은 작은 부품에 `ViewModel`을 만들지 않는다는 뜻이에요. 부품은 값과 람다를 받아요.

## 4. 가장 작은 예제

**코드: 주문 화면의 상태예요. 주문할 수 있는지는 저장하지 않고 계산해요.**

```kotlin title="OrderViewModel.kt" snippet="_examples/android-lab/app/src/main/kotlin/cafe/OrderViewModel.kt#state"
data class OrderUiState(
    val cups: Int = 0,
    val sending: Boolean = false,
    val message: String? = null,
) {
    val canOrder get() = cups > 0 && !sending
}
```

**코드: 고칠 수 있는 상태는 안에 감추고, 읽기만 되는 쪽을 내놔요.**

```kotlin title="OrderViewModel.kt" snippet="_examples/android-lab/app/src/main/kotlin/cafe/OrderViewModel.kt#view-model"
class OrderViewModel(private val cashier: Cashier) : ViewModel() {
    private val state = MutableStateFlow(OrderUiState())
    val uiState: StateFlow<OrderUiState> = state.asStateFlow()

    fun addCup() = state.update { it.copy(cups = it.cups + 1) }

    fun messageShown() = state.update { it.copy(message = null) }

    fun order() {
        val now = state.value
        if (!now.canOrder) return
        state.update { it.copy(sending = true) }
        viewModelScope.launch { finish(now.cups) }
    }
```

`update`는 지금 값을 받아 새 값을 돌려주는 람다예요. 두 곳에서 한꺼번에 불러도 [[30-02_StateFlow|한쪽이 사라지지 않아요]].

**코드: 화면은 상태와 람다만 받아요. `ViewModel`이 있는지도 몰라요.**

```kotlin title="OrderScreen.kt" snippet="_examples/android-lab/app/src/main/kotlin/cafe/OrderScreen.kt#screen"
@Composable
fun OrderScreen(
    ui: OrderUiState,
    onAddCup: () -> Unit,
    onOrder: () -> Unit,
    onMessageShown: () -> Unit,
) = Column {
    Text("라테 ${ui.cups}잔")
    Button("한 잔 더", onAddCup)
    if (ui.canOrder) Button("주문", onOrder)
    if (ui.sending) Text("보내는 중")
    if (ui.message != null) Button(ui.message, onMessageShown)
}
```

**코드: 둘을 잇는 곳은 하나예요.**

```kotlin title="OrderScreen.kt" snippet="_examples/android-lab/app/src/main/kotlin/cafe/OrderScreen.kt#route"
@Composable
fun OrderRoute(viewModel: OrderViewModel) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    OrderScreen(
        ui = ui,
        onAddCup = viewModel::addCup,
        onOrder = viewModel::order,
        onMessageShown = viewModel::messageShown,
    )
}
```

이렇게 나누면 `OrderScreen`은 아무 상태나 넣어 미리 볼 수 있어요. `OrderUiState(cups = 99)`를 넣으면 99잔인 화면이 나와요.

## 5. 실행 과정 따라가기

기기 대신 글자로 그리는 작은 화면을 써요. 버튼은 `[ ]`로 보여요. 서버는 1초 뒤에 11번을 줘요.

**코드: 한 번 누를 때마다 화면이 어떻게 바뀌는지 봐요.**

```kotlin title="OrderFlowTest.kt" snippet="_examples/android-lab/app/src/test/kotlin/cafe/OrderFlowTest.kt#loop"
@Test
fun aClickGoesUpAndAStateComesDown() = mainTest {
    val phone = Phone(::Screen).apply { open() }
    val paper = paperOf(phone, phone.viewModel())
    assertEquals("라테 0잔\n[한 잔 더]", paper.text())

    paper.click("한 잔 더")
    assertEquals("라테 1잔\n[한 잔 더]\n[주문]", paper.text())

    paper.click("주문")
    assertEquals("라테 1잔\n[한 잔 더]\n보내는 중", paper.text())

    advanceTimeBy(1001)
    paper.frame()
    assertEquals("라테 0잔\n[한 잔 더]\n[대기 번호 11]", paper.text())
    paper.close()
}
```

`[주문]` 버튼이 나타났다 사라져요. 아무도 "버튼을 숨겨라"라고 하지 않았어요. 상태가 바뀌니 `canOrder`가 달라졌을 뿐이에요.

**코드: 보내는 사이에 휴대폰을 돌려도 답이 와요.**

```kotlin title="OrderFlowTest.kt" snippet="_examples/android-lab/app/src/test/kotlin/cafe/OrderFlowTest.kt#rotate"
@Test
fun theOrderSurvivesARotation() = mainTest {
    val phone = Phone(::Screen).apply { open() }
    phone.viewModel().run { addCup(); order() }
    advanceTimeBy(500)

    phone.rotate()
    advanceTimeBy(501)

    assertEquals("대기 번호 11", phone.viewModel().uiState.value.message)
}
```

**코드: 두 번 눌러도 한 번만 주문해요.**

```kotlin title="OrderFlowTest.kt" snippet="_examples/android-lab/app/src/test/kotlin/cafe/OrderFlowTest.kt#twice"
@Test
fun aDoubleClickOrdersOnce() = mainTest {
    val viewModel = OrderViewModel(slowCashier)
    viewModel.addCup()
    viewModel.order()
    viewModel.order()

    advanceTimeBy(2001)
    assertEquals(1, orders)
}
```

첫 번째가 `sending`을 **코루틴을 시작하기 전에** 바꿔 놨어요. 두 번째는 `canOrder`에서 돌아가요.

## 6. 내부에서는

화면의 상태가 여러 곳에서 올 때가 있어요. 메뉴 목록은 저장소에서, 검색어는 손님에게서 와요.

![[59-11_combine.svg]]

**코드: 검색어로 거른 목록이에요.**

```kotlin title="MenuViewModel.kt" snippet="_examples/android-lab/app/src/main/kotlin/cafe/MenuViewModel.kt#menu"
class MenuViewModel(
    menus: Flow<List<String>>,
    saved: SavedStateHandle,
) : ViewModel() {
    private val query = saved.getMutableStateFlow("query", "")

    val uiState: StateFlow<MenuUiState> =
        combine(menus, query) { names, word ->
            MenuUiState.Ready(names.filter { word in it })
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            initialValue = MenuUiState.Loading,
        )

    fun search(word: String) {
        query.value = word
    }
}
```

`stateIn`과 5초는 [[59-04_수명_주기를_고려한_Flow_수집|앞에서]] 봤어요. 새로 나온 것은 **SavedStateHandle**이에요. `ViewModel` 안에서 쓰는 작은 저장 가방이에요.

**코드: 프로세스가 사라졌다 돌아온 것처럼 가방만 옮겨 봤어요.**

```kotlin title="MenuFlowTest.kt" snippet="_examples/android-lab/app/src/test/kotlin/cafe/MenuFlowTest.kt#saved"
@Test
fun theWordSurvivesTheProcess() = mainTest {
    val before = SavedStateHandle()
    MenuViewModel(menus, before).search("라테")

    val bag = before.savedStateProvider().saveState()
    val after = SavedStateHandle.createHandle(bag, null)

    assertEquals("라테", after.get<String>("query"))
}
```

> [!info] 🖥️ 플랫폼: Android — [저장된 상태 모듈](https://developer.android.com/topic/libraries/architecture/viewmodel/viewmodel-savedstate)
> 화면이 멈출 때 저장해요. 멈춘 뒤에 쓴 값은 다시 앞으로 나왔다가 멈춰야 저장돼요. 작고 가벼운 값만 담고, 큰 것은 로컬 저장소에 둬요.

## 7. 다른 개념과의 관계

- **[[20-04_불변성_전략|불변 객체]]**: 상태가 불변이라 화면이 몰래 고칠 수 없어요. `copy`로만 새 상태를 만들어요.
- **[[53-07_코틀린으로_표현하는_아키텍처|아키텍처]]**: `ViewModel`은 화면 쪽의 어댑터예요. 가격 계산 같은 규칙은 도메인에 두고 불러 써요.
- **[[58-01_서버_요청_처리_모델|서버의 요청과 응답]]**: 서버는 한 번 답하고 잊어요. 화면은 계속 떠 있으니 "지금 상태"가 필요해요.

## 8. 실전 판단 기준과 대안

### 상태의 모양

![[59-11_shape.svg]]

**코드: 메뉴 화면은 받는 중이거나 다 받았거나 둘 중 하나예요.**

```kotlin title="MenuViewModel.kt" snippet="_examples/android-lab/app/src/main/kotlin/cafe/MenuViewModel.kt#ui-state"
sealed interface MenuUiState {
    data object Loading : MenuUiState
    data class Ready(val names: List<String>) : MenuUiState
}
```

주문 화면은 잔 수와 "보내는 중"이 함께 보여야 해서 `data class`로 했어요. `when`으로 가르면 [[13-08_sealed_클래스와_닫힌_계층|빠뜨린 경우를 컴파일러가 알려 줘요]].

### 누가 처리할까

| 사건 | 처리하는 곳 |
|---|---|
| 자세히 보기를 펼쳐요 | 화면. `remember`로 충분해요 |
| 주문해요, 새로 받아요 | `ViewModel`의 함수 |
| 주문이 끝나 다음 화면으로 가요 | `ViewModel`이 상태를 바꾸고, 화면이 보고 옮겨요 |

### 한 번짜리 알림

**코드: 끝난 결과를 상태에 적어요. 실패해도 잔 수는 남아요.**

```kotlin title="OrderViewModel.kt" snippet="_examples/android-lab/app/src/main/kotlin/cafe/OrderViewModel.kt#finish"
private suspend fun finish(cups: Int) {
    try {
        val number = cashier.order(cups)
        state.value = OrderUiState(message = "대기 번호 $number")
    } catch (offline: IOException) {
        state.update {
            it.copy(sending = false, message = "연결이 끊겼어요")
        }
    }
}
```

화면은 `message`를 보여 준 뒤 `messageShown()`을 불러요. 손님이 홈에 나가 있을 때 끝나도 돌아와서 볼 수 있어요. 담는 방법의 비교는 [[30-05_상태와_일회성_이벤트_설계|상태와 이벤트]]에 있어요.

## 9. 흔한 오해와 실패 사례

> [!warning] ⚠️ 함정: 실패했을 때 상태를 처음으로 되돌려요
> `state.value = OrderUiState(message = "연결이 끊겼어요")`로 적으면 고른 잔 수가 0이 돼요. 성공은 새로 만들고, 실패는 `copy`로 **바뀐 것만** 고쳐요.

**코드: 세 잔을 고르고 실패했어요. 알림을 닫아도 세 잔이에요.**

```kotlin title="OrderFlowTest.kt" snippet="_examples/android-lab/app/src/test/kotlin/cafe/OrderFlowTest.kt#offline"
@Test
fun aFailureKeepsTheCups() = mainTest {
    val viewModel = OrderViewModel { throw IOException("offline") }
    repeat(3) { viewModel.addCup() }
    viewModel.order()
    runCurrent()
    val failed = viewModel.uiState.value
    assertEquals(OrderUiState(cups = 3, message = "연결이 끊겼어요"), failed)

    viewModel.messageShown()
    assertEquals(OrderUiState(cups = 3), viewModel.uiState.value)
}
```

- **"`MutableStateFlow`를 그대로 내놔도 된다"**: 화면이 값을 바꿀 수 있게 돼요. 그러면 고치는 곳이 다시 둘이에요.
- **"`ViewModel`을 자식 컴포저블에 넘기면 편하다"**: 자식을 미리 볼 수도, 다른 화면에서 쓸 수도 없어요. 값과 람다를 넘겨요.
- **"`ViewModel`이 있으면 다 저장된다"**: 프로세스가 사라지면 함께 사라져요. 그래서 가방이 따로 있어요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 상태 하나에 다 모으면 값 하나가 바뀌어도 화면 함수가 다시 불려요. 대개 [[59-09_Compose_컴파일러|건너뛰기]]가 막아 줘요. 자주 바뀌는 값은 람다로 넘겨요.
- **안전성**: `catch (e: Exception)`으로 넓게 잡으면 [[27-02_CancellationException_다루기|취소]]까지 삼켜요. 예제처럼 기다리는 예외만 잡아요.
- **유지보수**: 화면이 작고 규칙이 없으면 `ViewModel` 없이도 돼요. 서버나 저장소를 만지는 순간 만들어요.

> [!note]- 🔎 이 노트에서 확인한 방법
> `androidx.lifecycle` 2.11.1과 `androidx.compose.runtime` 1.13.1을 JVM에서 돌렸어요. 휴대폰과 화면 그리기는 작은 클래스로 흉내 냈어요. `SavedStateHandle`도 진짜 라이브러리예요. 다만 시스템이 가방을 간직하는 일은 우리가 손으로 옮겼어요.

## 11. 확인 문제

1. `canOrder`를 생성자의 값으로 두지 않고 계산하게 한 까닭은 무엇일까요?
2. `order()`에서 `sending = true`를 `launch { }` 안으로 옮겼어요. 버튼을 빠르게 두 번 누르면 어떻게 될 수 있을까요?
3. 카드 하나를 펼치는 상태를 `ViewModel`에 뒀어요. 무엇이 아쉬울까요?
4. 검색어와 메뉴 목록 500개를 모두 `SavedStateHandle`에 담았어요. 어떻게 고칠까요?

> [!example]- 🧩 정답과 해설
> 1. 저장하면 `cups`와 어긋날 수 있어요. 계산하면 늘 맞아요.
> 2. 코루틴이 나중에 시작되면 두 번째 누름도 `canOrder`가 참이에요. 두 번 주문해요. 시작하기 전에 바꿔야 안전해요.
> 3. 화면만의 일인데 `ViewModel`이 커져요. 부품을 다른 화면에서 쓰기도 어려워요. `remember`나 `rememberSaveable`이면 돼요.
> 4. 검색어만 담아요. 목록은 [[59-12_데이터_계층과_로컬_DB|로컬 DB]]에서 다시 읽어요.

## 12. 핵심 정리

사건은 화면에서 `ViewModel`로 올라가고, 상태는 `ViewModel`에서 화면으로 내려와요. 상태는 불변 객체 하나로 만들어 `StateFlow`로 내놔요. 함께 있을 수 있는 값은 `data class`로, 하나만 되는 경우는 `sealed`로 나타내요. 알림도 상태에 적고, 보여 준 뒤 지워요. 화면 함수는 값과 람다만 받게 해서 어디서나 그려 볼 수 있게 해요.

## 이 개념이 쓰이는 코틀린 노트

- [[59-12_데이터_계층과_로컬_DB]] — `ViewModel`에 자료를 주는 곳
- [[59-15_안드로이드_테스트]] — `ViewModel`을 컴퓨터에서 시험하기
- [[60-04_Compose_내비게이션과_수명_주기]] — 화면이 여럿일 때의 `ViewModel`
