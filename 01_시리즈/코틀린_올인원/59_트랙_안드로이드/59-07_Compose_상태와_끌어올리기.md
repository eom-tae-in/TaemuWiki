---
id: "59-07"
title: Compose 상태와 끌어올리기
part: "[[59-00_트랙_안드로이드_지도]]"
type: concept
level: 3
scope: platform
platforms: [android]
stability: stable
prereq:
  - "[[59-06_컴포지션과_재구성]]"
  - "[[14-07_위임_프로퍼티]]"
related:
  - "[[59-01_안드로이드_앱_모델과_수명_주기]]"
  - "[[59-11_단방향_데이터_흐름과_ViewModel]]"
  - "[[30-05_상태와_일회성_이벤트_설계]]"
aliases: [mutableStateOf, rememberSaveable, 상태 끌어올리기, state hoisting, stateless composable]
examples:
  - _examples/android-lab/compose/src/test/kotlin/paper/StateTest.kt
sources:
  - android-docs:compose-state
  - android-docs:compose-state-hoisting
  - android-docs:compose-state-saving
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/android]
---

# 59-07. Compose 상태와 끌어올리기 — 알리고, 기억하고, 한 곳에 둬요

> **한 줄 요약**: 화면의 값은 `remember { mutableStateOf(0) }`로 만들어요. `mutableStateOf`가 **바뀐 것을 알리고** `remember`가 **재구성에서 살아남게** 해요. 둘 이상이 쓰는 값은 함께 쓰는 부모로 올려요.

![[59-07_three.svg]]

- 보통 변수를 바꾸면 화면은 몰라요.
- 값은 부모가 들고, 자식에게는 값과 "눌렀어요"를 받을 함수를 줘요.
- 돌려도 남을 입력은 `rememberSaveable`로 둬요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 상태를 [[59-06_컴포지션과_재구성|읽은 함수]]가 다시 실행된다는 것을 봤어요.
> **이 노트**는 그 상태를 만들고 둘 곳을 정해요.
> **다음**은 화면이 뜰 때 [[59-08_Compose_부수_효과|일을 시작하는]] 방법이에요.
>
> 이 노트의 목표
> 1. `remember`와 `mutableStateOf`가 따로 하는 일을 말할 수 있어요.
> 2. 상태를 부모로 올려 자식을 다시 쓸 수 있게 만들 수 있어요.
> 3. 값마다 둘 곳을 고를 수 있어요.
>
> 읽는 시간 약 14분 · 회독 레벨 3

## 1. 왜 필요할까

버튼을 눌러도 숫자가 그대로예요. 디버거로 보면 변수는 분명히 바뀌었어요. Compose를 처음 쓰면 한 번은 겪는 일이에요.

조금 뒤에는 다른 문제를 만나요. 라테와 모카의 잔 수를 각자 들고 있어서 "모두 몇 잔"을 아무도 몰라요.

## 2. 직관

가게의 화이트보드예요. 숫자를 고쳐 적으면 보고 있던 사람이 알아채요. 주머니 속 수첩에 적으면 아무도 몰라요.

그리고 보드는 벽에 걸려 있어야 해요. 손님이 올 때마다 새 보드를 꺼내면 늘 0부터예요.

> [!tip] 🧩 비유가 깨지는 지점
> 벽도 영원하지 않아요. `remember`의 벽은 그 화면 조각이 사라지면 함께 없어져요.

## 3. 정확한 정의

- **mutableStateOf(값)**: 읽은 곳을 기억하고 바뀌면 알리는 상자예요. 타입은 `MutableState<T>`예요.
- **remember { }**: 처음 한 번만 블록을 실행하고, 재구성에서는 저장한 값을 돌려줘요.
- **상태 끌어올리기**: 상태를 부르는 쪽으로 옮기고, 자식은 값과 이벤트 함수만 받게 하는 일이에요.

> [!info] 🖥️ 플랫폼: Android — [Compose의 상태](https://developer.android.com/develop/ui/compose/state)
> `remember`는 값을 컴포지션에 저장하고, 부른 컴포저블이 컴포지션에서 빠지면 잊어요.

## 4. 가장 작은 예제

**코드: 셋 다 "더"를 누르면 1을 더해요. 다른 것은 변수를 만드는 줄뿐이에요.**

```kotlin title="StateTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/StateTest.kt#three"
@Composable
fun PlainVariable() {
    var cups = 0
    Text("${cups}잔")
    Button("더") { cups++ }
}

@Composable
fun StateWithoutRemember() {
    var cups by mutableStateOf(0)
    Text("${cups}잔")
    Button("더") { cups++ }
}

@Composable
fun RememberedState() {
    var cups by remember { mutableStateOf(0) }
    Text("${cups}잔")
    Button("더") { cups++ }
}
```

**코드: 두 번 눌렀어요. 마지막만 세요.**

```kotlin title="StateTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/StateTest.kt#two-clicks"
@Test
fun onlyTheLastOneCounts() {
    assertEquals("0잔", afterTwoClicks { PlainVariable() })
    assertEquals("0잔", afterTwoClicks { StateWithoutRemember() })
    assertEquals("2잔", afterTwoClicks { RememberedState() })
}
```

가운데 것은 억울해요. 누르면 알림이 가서 함수가 다시 실행돼요. 그런데 첫 줄이 새 상자를 0으로 만들어요. Android Studio의 Lint가 이 실수를 알려 줘요.

`by`는 [[14-07_위임_프로퍼티|위임]]이에요. `cups.value` 대신 `cups`라고 적게 해 줘요.

## 5. 실행 과정 따라가기

라테와 모카를 각자 세는 화면에서 "모두 몇 잔"을 보여 줘야 해요. 숫자를 부모로 올려요.

![[59-07_hoist.svg]]

**코드: `Counter`는 받은 값만 그리고, 눌렀다고 알리기만 해요. 한도를 정하는 것도 부모예요.**

```kotlin title="StateTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/StateTest.kt#owner"
@Composable
fun Counter(menu: String, cups: Int, onMore: () -> Unit) {
    Text("$menu ${cups}잔")
    Button("$menu 더", onMore)
}

@Composable
fun Cart() {
    var latte by remember { mutableIntStateOf(0) }
    var mocha by remember { mutableIntStateOf(0) }
    Column {
        Counter("라테", latte) { latte++ }
        Counter("모카", mocha) { if (mocha < 2) mocha++ }
        Text("모두 ${latte + mocha}잔")
    }
}
```

**코드: 모카를 세 번 눌렀지만 두 잔까지만 받았어요.**

```kotlin title="StateTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/StateTest.kt#hoisted"
@Test
fun theParentKnowsTheTotal() = paperTest { screen ->
    screen.show { Cart() }
    screen.click("라테 더")
    repeat(3) { screen.click("모카 더") }   // 모카는 두 잔까지

    assertEquals("모두 3잔", screen.text().lines().last())
}
```

값은 아래로, 이벤트는 위로 흘러요. `Counter`는 어디에 붙여도 되고, 값만 넣어서 시험할 수 있어요.

얼마나 올릴까요? 그 값을 읽는 컴포저블들이 **함께 가진 가장 가까운 부모**까지예요. 더 올리면 상관없는 화면까지 다시 실행돼요.

## 6. 내부에서는

### 목록은 바꿔도 모를 수 있어요

상자는 안에 든 것이 **다른 것으로 바뀔 때** 알려요. 안에 든 목록의 속이 바뀌는 것은 몰라요.

**코드: 보통 목록에 더하면 화면은 그대로예요. 지켜보는 목록은 알려 줘요.**

```kotlin title="StateTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/StateTest.kt#mutable-list"
@Test
fun anOrdinaryListTellsNobody() = paperTest { screen ->
    val ordinary = mutableListOf("라테")
    val watched = mutableStateListOf("라테")
    screen.show {
        Column {
            Text("보통 ${ordinary.size}")
            Text("지켜보는 ${watched.size}")
        }
    }

    ordinary += "모카"
    screen.frame()
    assertEquals("보통 1\n지켜보는 1", screen.text())

    watched += "모카"
    screen.frame()
    assertEquals("지켜보는 2", screen.text().lines().last())
}
```

`mutableStateOf(listOf("라테"))`에 두고 `menus = menus + "모카"`처럼 새 목록으로 바꿔도 돼요. 화면 바깥에서 온 자료라면 이쪽이 다루기 쉬워요.

### 돌려도 남기기

**코드: 이름은 `rememberSaveable`, 펼침은 `remember`로 뒀어요.**

```kotlin title="StateTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/StateTest.kt#rotate"
@Composable
fun OrderForm() {
    var open by remember { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    Text("이름 '$name' ${if (open) "펼침" else "접힘"}")
    Button("이름 쓰기") { name = "태무" }
    Button("펼치기") { open = true }
}
```

**코드: 저장한 것을 새 화면에 건넸어요. 이름만 남고 접혔어요.**

```kotlin title="StateTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/StateTest.kt#saved"
@Test
fun rotatingKeepsOnlyTheSaveable() {
    val app = @Composable { OrderForm() }
    val firstBundle = bundle()
    var saved: Map<String, List<Any?>> = emptyMap()
    paperTest { screen ->
        screen.showWith(firstBundle, app)
        screen.click("이름 쓰기")
        screen.click("펼치기")
        assertEquals("이름 '태무' 펼침", screen.text().lines().first())
        saved = firstBundle.performSave()
    }
    paperTest { newScreen ->
        newScreen.showWith(bundle(saved), app)
        assertEquals("이름 '태무' 접힘", newScreen.text().lines().first())
    }
}
```

`rememberSaveable`은 안드로이드가 화면을 없애기 전에 주는 [[59-01_안드로이드_앱_모델과_수명_주기|작은 가방]]에 값을 넣어요. 그래서 아무 객체나 넣을 수는 없어요.

**코드: 직접 만든 클래스를 넣었어요.**

```kotlin title="StateTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/StateTest.kt#cannot-save"
class Order(val menu: String, val cups: Int)

@Test
fun anOrdinaryClassCannotBeSaved() {
    val error = assertFailsWith<IllegalArgumentException> {
        paperTest { screen ->
            screen.showWith(bundle()) {
                val order = rememberSaveable { Order("라테", 2) }
                Text(order.menu)
            }
        }
    }
    println("== " + error.message)
}
```

**결과: 만드는 순간 멈춰요. 돌릴 때까지 기다리지 않아요.**

```text title="IllegalArgumentException"
… cannot be saved using the current SaveableStateRegistry. The default
implementation only supports types which can be stored inside the Bundle.
Please consider implementing a custom Saver for this class and pass it
to rememberSaveable().
```

**코드: 저장하고 되살리는 법을 알려 주면 돼요.**

```kotlin title="StateTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/StateTest.kt#saver"
private val orderSaver = listSaver<Order, Any>(
    save = { listOf(it.menu, it.cups) },
    restore = { Order(it[0] as String, it[1] as Int) },
)
```

[[59-14_Parcelize_플러그인|`@Parcelize`]]를 붙이는 방법도 있어요.

## 7. 다른 개념과의 관계

- **[[59-01_안드로이드_앱_모델과_수명_주기|구성 변경]]**: 돌리면 화면 객체가 새로 만들어져요. `remember`는 함께 사라져요.
- **[[30-02_StateFlow|StateFlow]]**: `ViewModel`이 내놓는 상태예요. 화면에서 [[59-04_수명_주기를_고려한_Flow_수집|모아서]] Compose의 상태로 바꿔요.
- **[[20-04_불변성_전략|불변]]**: 안 바뀌는 자료를 상자에 넣고 통째로 바꾸면 "속이 바뀌었는데 몰랐다"가 없어요.

## 8. 실전 판단 기준과 대안

![[59-07_where.svg]]

| 값 | 둘 곳 |
|---|---|
| 접힘, 움직임의 위치 | 그 컴포저블의 `remember` |
| 입력하던 글, 고른 탭 | `rememberSaveable` |
| 저장소에서 온 자료, 규칙이 있는 값 | [[59-11_단방향_데이터_흐름과_ViewModel\|`ViewModel`]] |

화면만의 값과 규칙이 많아지면 클래스로 묶어요.

**코드: 장바구니의 상태와 규칙을 한 클래스에 모았어요. 화면 없이도 시험할 수 있어요.**

```kotlin title="StateTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/StateTest.kt#holder"
class CartState {
    var latte by mutableIntStateOf(0)
        private set
    val total get() = latte * 4500

    fun more() { if (latte < 10) latte++ }
}

@Composable
fun CartScreen(cart: CartState = remember { CartState() }) {
    Counter("라테", cart.latte, cart::more)
    Text("${cart.total}원")
}
```

> [!info] 🖥️ 플랫폼: Android — [상태를 올릴 곳](https://developer.android.com/develop/ui/compose/state-hoisting)
> 상태는 쓰는 곳에 가장 가깝게 둬요. 그러면서 읽고 쓰는 컴포저블들의 가장 낮은 공통 조상까지는 올려요. 업무 규칙이 필요하면 그 조상이 `ViewModel`일 수도 있어요.

## 9. 흔한 오해와 실패 사례

> [!warning] ⚠️ 함정: 받은 값을 다시 `remember`해요
> `var cups by remember { mutableStateOf(initial) }`라고 적으면 처음 값만 들어가요. 부모가 새 값을 줘도 그대로예요. 값의 주인이 둘이 됐기 때문이에요. 주인을 하나로 정하고 나머지는 받기만 해요.

- **"`remember`면 돌려도 남는다"**: 재구성에서만 남아요.
- **"`rememberSaveable`에 목록을 통째로 둔다"**: 가방은 작고 앱 전체가 나눠 써요. 번호만 두고 자료는 저장소에서 다시 읽어요.
- **"상태는 전부 `ViewModel`에 둔다"**: 접힘 하나까지 올리면 코드만 늘어요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 숫자는 `mutableIntStateOf`를 써요. `Int`를 객체로 감싸지 않아요.
- **안전성**: 자식에게 `MutableState`를 통째로 넘기지 않아요. 누가 바꿨는지 찾기 어려워져요.
- **유지보수**: 이벤트 이름은 `onClick`보다 `onMore`처럼 뜻으로 지어요. 부모가 무엇을 할지 읽혀요.

> [!note]- 🔎 이 노트에서 확인한 방법
> Compose 런타임과 `runtime-saveable` 1.13.1을 JDK 21에서 돌렸어요. 가방은 글, 숫자, 목록만 받는 것으로 흉내 냈고, 돌리기는 저장한 값을 새 화면에 건네는 것으로 해 봤어요. 진짜 `Bundle`과 휴대폰은 쓰지 않았어요.

## 11. 확인 문제

1. `val cups = remember { 0 }`으로 두면 더할 수 있을까요?
2. 두 화면이 같은 `Counter`를 쓰는데 한쪽은 열 잔까지, 한쪽은 두 잔까지예요. 어디를 고칠까요?
3. 검색어를 `remember`에 뒀어요. 손님이 전화를 받고 왔더니 지워져 있어요. 왜 그럴 수 있고 어떻게 고칠까요?
4. `data class Order(var cups: Int)`를 `mutableStateOf`에 넣고 `order.cups++`를 했어요. 화면이 바뀔까요?

> [!example]- 🧩 정답과 해설
> 1. 못 해요. 기억만 하고 바꿀 상자가 없어요. `mutableIntStateOf(0)`을 넣어요.
> 2. `Counter`는 그대로예요. 부모가 주는 `onMore`에서 한도를 정해요.
> 3. 뒤에 있는 동안 시스템이 프로세스를 끝냈을 수 있어요. `rememberSaveable`에 둬요.
> 4. 안 바뀌어요. 상자 안의 객체는 그대로이고 속만 바뀌었어요. `val`로 두고 `order = order.copy(cups = order.cups + 1)`로 바꿔요.

## 12. 핵심 정리

`mutableStateOf`는 바뀐 것을 알리고 `remember`는 재구성에서 값을 지켜요. 돌리기와 프로세스 종료까지 견디려면 `rememberSaveable`에 작은 값만 둬요.

여럿이 쓰는 값은 가장 가까운 공통 부모로 올리고, 자식은 값과 이벤트 함수만 받아요. 그러면 값의 주인이 하나라 화면끼리 어긋나지 않아요.

## 이 개념이 쓰이는 코틀린 노트

- [[59-08_Compose_부수_효과]] — 상태에 맞춰 일을 시작하기
- [[59-11_단방향_데이터_흐름과_ViewModel]] — 화면 전체의 상태
- [[62-07_StateFlow가_반복_이벤트를_버리는_문제]] — 상태로 표현하기 어려운 소식
