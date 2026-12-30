---
id: "59-08"
title: Compose 부수 효과
part: "[[59-00_트랙_안드로이드_지도]]"
type: concept
level: 3
scope: platform
platforms: [android]
stability: stable
prereq:
  - "[[59-07_Compose_상태와_끌어올리기]]"
  - "[[25-03_CoroutineScope와_수명]]"
  - "[[27-01_협력적_취소]]"
related:
  - "[[59-03_수명_주기_연동_스코프]]"
  - "[[19-04_자원_관리와_use]]"
aliases: [LaunchedEffect, DisposableEffect, SideEffect, rememberCoroutineScope, rememberUpdatedState, snapshotFlow, produceState]
examples:
  - _examples/android-lab/compose/src/test/kotlin/paper/EffectTest.kt
sources:
  - android-docs:compose-side-effects
  - android-docs:compose-lifecycle
  - androidx:compose-runtime
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/android]
---

# 59-08. Compose 부수 효과 — 그리는 일과 하는 일을 나눠요

> **한 줄 요약**: 컴포저블의 본문은 몇 번이고 다시 실행돼요. 불러오기, 등록하기, 기록하기 같은 **일**은 본문에 두지 않고 `LaunchedEffect`나 `DisposableEffect`에 적어요. **키가 바뀔 때만** 다시 시작하고, 화면에서 빠지면 멈춰요.

![[59-08_choose.svg]]

- 화면이 뜨면 할 일은 `LaunchedEffect(키)`예요.
- 걸었으면 떼요. 떼는 줄은 `onDispose`에 적어요.
- 누른 뒤에 할 일은 `rememberCoroutineScope()`로 시작해요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[59-07_Compose_상태와_끌어올리기|상태]]를 두는 곳을 정했어요.
> **이 노트**는 그 상태를 채우고 바깥과 이어 주는 일을 적을 자리를 봐요.
> **다음**은 이런 함수를 가능하게 하는 [[59-09_Compose_컴파일러|컴파일러]]예요.
>
> 이 노트의 목표
> 1. 본문에 적은 일이 몇 번 실행되는지 셀 수 있어요.
> 2. `LaunchedEffect`의 키를 고를 수 있어요.
> 3. 옛 람다를 붙들고 있는 효과를 고칠 수 있어요.
>
> 읽는 시간 약 13분 · 회독 레벨 3

## 1. 왜 필요할까

"메뉴 화면을 봤다"를 기록하려고 컴포저블 첫 줄에 한 줄을 적었어요. 다음 날 기록을 보니 한 사람이 네 번, 열 번씩 봤대요. 재구성될 때마다 적혔어요.

서버에서 읽어 오는 줄을 본문에 두면 더 나빠요. 받은 값으로 상태를 바꾸고, 그래서 다시 실행되고, 또 읽어 와요.

## 2. 직관

연극의 대본과 무대 뒤예요. 대본은 몇 번이고 다시 읽을 수 있어요. 안개 기계는 막이 오를 때 한 번 켜고 막이 내리면 꺼요.

대본에 "안개 기계를 켠다"를 소리 내어 읽을 때마다 켜면 무대가 안개로 가득 차요.

> [!tip] 🧩 비유가 깨지는 지점
> 막이 내려오기 전에도 다시 켤 때가 있어요. 다른 장면으로 넘어가면 앞의 안개를 끄고 새로 켜요. 그 "장면"이 효과의 키예요.

## 3. 정확한 정의

**부수 효과**는 컴포저블의 바깥에 있는 것을 바꾸는 일이에요. **효과**는 화면을 내보내지 않고, 컴포지션이 끝난 뒤에 그런 일을 하는 컴포저블이에요.

| 효과 | 하는 일 | 멈추는 때 |
|---|---|---|
| `LaunchedEffect(키)` | 코루틴을 시작해요 | 키가 바뀌거나 빠질 때 취소 |
| `DisposableEffect(키)` | 등록해요 | 같은 때에 `onDispose` |
| `SideEffect` | 재구성이 끝날 때마다 바깥에 알려요 | 멈출 것이 없어요 |

> [!info] 🖥️ 플랫폼: Android — [Compose의 부수 효과](https://developer.android.com/develop/ui/compose/side-effects)
> 컴포저블은 부수 효과가 없는 것이 좋아요. 필요하면 효과 API를 써서 예측할 수 있는 때에 실행되게 해요. 효과 안의 일은 화면에 딸린 것이어야 해요.

## 4. 가장 작은 예제

**코드: 하나는 본문에, 하나는 효과에 기록을 적었어요.**

```kotlin title="EffectTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/EffectTest.kt#body"
@Composable
fun Naive(cups: Int) {
    log += "화면 열림 기록"
    Text("${cups}잔")
}

@Composable
fun Careful(cups: Int) {
    LaunchedEffect(Unit) { log += "화면 열림 기록" }
    Text("${cups}잔")
}
```

**코드: 숫자를 세 번 바꿨어요. 본문은 네 번, 효과는 한 번 적었어요.**

```kotlin title="EffectTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/EffectTest.kt#body-test"
private fun recordsAfterThreeCups(content: @Composable (Int) -> Unit): Int {
    log.clear()
    paperTest { screen ->
        var cups by mutableStateOf(0)
        screen.show { content(cups) }
        repeat(3) { cups++; screen.frame() }
    }
    return log.size
}

@Test
fun theBodyRunsEveryTime() {
    assertEquals(4, recordsAfterThreeCups { Naive(it) })
    assertEquals(1, recordsAfterThreeCups { Careful(it) })
}
```

키로 `Unit`을 주면 바뀔 일이 없어서, 들어올 때 한 번만 시작해요.

## 5. 실행 과정 따라가기

메뉴를 고르면 그 메뉴의 이야기를 읽어 와요. 1초 걸려요.

**코드: 키가 `menu`예요. 읽는 동안 멈추면 "취소"를 적어요.**

```kotlin title="EffectTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/EffectTest.kt#load"
private suspend fun load(menu: String): String {
    log += "$menu 묻기"
    try {
        delay(1000)
    } catch (e: CancellationException) {
        log += "$menu 취소"
        throw e
    }
    return "$menu 이야기"
}

@Composable
fun Story(menu: String) {
    var story by remember { mutableStateOf("불러오는 중") }
    LaunchedEffect(menu) {
        story = "불러오는 중"
        story = load(menu)
    }
    Text(story)
}
```

![[59-08_restart.svg]]

**코드: 라테를 읽다가 모카로 바꿨어요.**

```kotlin title="EffectTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/EffectTest.kt#restart"
@Test
fun aNewKeyStartsOver() = paperTest { screen ->
    var menu by mutableStateOf("라테")
    screen.show { Story(menu) }
    advanceTimeBy(400)

    menu = "모카"
    screen.frame()
    advanceTimeBy(1001)
    screen.frame()

    assertEquals(listOf("라테 묻기", "라테 취소", "모카 묻기"), log)
    assertEquals("모카 이야기", screen.text())
}
```

키를 `Unit`으로 뒀다면 모카를 골라도 라테의 이야기가 나와요. **블록에서 쓰는 값이 바뀌면 새로 시작해야 하나?** 그렇다면 키에 넣어요.

### 눌러서 시작하는 일

`LaunchedEffect`는 컴포저블이라 `onClick` 안에서 못 불러요.

**코드: 이 화면 조각에 묶인 스코프를 얻어 둬요. 조각이 빠지면 함께 취소돼요.**

```kotlin title="EffectTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/EffectTest.kt#click-scope"
@Composable
fun PayButton() {
    val scope = rememberCoroutineScope()
    var shown by remember { mutableStateOf("") }
    Button("결제") {
        scope.launch {
            shown = "보내는 중"
            delay(1000)
            shown = "끝"
        }
    }
    Text(shown)
}
```

결제처럼 끝까지 가야 하는 일은 여기서 시작하지 않아요. [[59-03_수명_주기_연동_스코프|더 오래 사는 스코프]]에 맡겨요.

## 6. 내부에서는

![[59-08_order.svg]]

### 걸고 떼기

**코드: 벨 소리를 듣는 화면이에요. 걸어 둔 것을 `onDispose`에서 떼요.**

```kotlin title="EffectTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/EffectTest.kt#listener"
class Bell {
    val listeners = mutableListOf<() -> Unit>()
    fun ring() = listeners.toList().forEach { it() }
}

@Composable
fun Rings(bell: Bell) {
    var count by remember { mutableStateOf(0) }
    DisposableEffect(bell) {
        val listener = { count++; Unit }
        bell.listeners += listener
        onDispose { bell.listeners -= listener }
    }
    Text("벨 ${count}번")
}
```

**코드: 화면에서 빠지니 듣는 사람이 0명이에요.**

```kotlin title="EffectTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/EffectTest.kt#dispose"
@Test
fun whatWasHungIsTakenDown() = paperTest { screen ->
    val bell = Bell()
    var open by mutableStateOf(true)
    screen.show { if (open) Rings(bell) }
    repeat(2) { bell.ring() }
    screen.frame()
    assertEquals("벨 2번", screen.text())

    open = false
    screen.frame()
    assertEquals(0, bell.listeners.size)
}
```

떼지 않으면 벨이 사라진 화면을 [[02-03_객체_수명과_가비지_컬렉션|계속 붙들어요]].

### 키가 있는 SideEffect

> [!note] 🕰️ Compose 1.12부터 — [Compose 런타임 출시 기록](https://developer.android.com/jetpack/androidx/releases/compose-runtime)
> `SideEffect`에도 키를 줄 수 있어요. 기다릴 것도 뗄 것도 없는 일에 써요.

**코드: 잔 수가 바뀔 때는 조용하고, 사람이 바뀔 때만 알려요.**

```kotlin title="EffectTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/EffectTest.kt#side-key"
@Test
fun aSideEffectCanHaveAKeyToo() = paperTest { screen ->
    var cups by mutableStateOf(0)
    var user by mutableStateOf("손님")
    screen.show {
        Text("$user ${cups}잔")
        val shownUser = user
        SideEffect(shownUser) { log += "기록기에 $shownUser" }
    }
    cups++
    screen.frame()
    user = "태무"
    screen.frame()
    assertEquals(listOf("기록기에 손님", "기록기에 태무"), log)
}
```

## 7. 다른 개념과의 관계

- **[[25-04_구조화된_동시성|구조화된 동시성]]**: 화면 조각이 부모예요. 조각이 빠지면 그 안에서 시작한 코루틴이 취소돼요.
- **[[19-04_자원_관리와_use|use]]**: 열었으면 닫는다는 생각이 같아요. 범위가 블록이 아니라 화면에 있는 동안이에요.
- **[[59-04_수명_주기를_고려한_Flow_수집|수명 주기]]**: `LaunchedEffect`는 홈 버튼에 멈추지 않아요. 보일 때만 할 일은 `LifecycleStartEffect`에 적어요.

## 8. 실전 판단 기준과 대안

값이 오는 방향으로 골라요.

- **바깥의 값을 상태로**: `produceState`예요. `remember`와 `LaunchedEffect`를 묶은 것이에요.
- **상태를 Flow로**: `snapshotFlow { }`예요. 읽은 상태가 바뀌고 결과도 달라지면 내보내요.

**코드: 앞의 `Story`를 한 줄로 줄였어요.**

```kotlin title="EffectTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/EffectTest.kt#produce"
@Composable
fun StoryInOneCall(menu: String) {
    val story by produceState("불러오는 중", menu) { value = load(menu) }
    Text(story)
}
```

**코드: 열 번 내렸는데 "세 줄을 넘었다"는 한 번만 적혀요.**

```kotlin title="EffectTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/EffectTest.kt#snapshot-flow"
@Test
fun aStateCanBecomeAFlow() = paperTest { screen ->
    var scroll by mutableStateOf(0)
    screen.show {
        LaunchedEffect(Unit) {
            snapshotFlow { scroll > 3 }
                .filter { it }
                .collect { log += "세 줄 넘게 내림" }
        }
    }
    repeat(10) { scroll++; screen.frame() }
    assertEquals(listOf("세 줄 넘게 내림"), log)
}
```

그보다 먼저 물어요. **효과가 정말 필요한가?** 자료를 읽어 오는 일은 대개 `ViewModel`이 어울려요. 돌려도 다시 안 읽어요.

## 9. 흔한 오해와 실패 사례

> [!warning] ⚠️ 함정: 키를 `Unit`으로 두고 람다를 불러요
> 효과는 시작할 때 본 람다를 붙들어요. 그 뒤에 부모가 새 람다를 줘도 옛것을 불러요.

**코드: 1초 뒤에 `onTimeout`을 부르는 두 화면이에요.**

```kotlin title="EffectTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/EffectTest.kt#stale"
@Composable
fun Splash(onTimeout: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(1000)
        onTimeout()
    }
}

@Composable
fun FreshSplash(onTimeout: () -> Unit) {
    val latest by rememberUpdatedState(onTimeout)
    LaunchedEffect(Unit) {
        delay(1000)
        latest()
    }
}
```

**코드: 기다리는 동안 이름이 "손님"에서 "태무"로 바뀌었어요. 앞의 것은 옛 이름을 불렀어요.**

```kotlin title="EffectTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/EffectTest.kt#stale-test"
@Test
fun theFirstLambdaIsRemembered() {
    assertEquals("손님", nameCalled { Splash(it) })
    assertEquals("태무", nameCalled { FreshSplash(it) })
}
```

`onTimeout`을 키에 넣으면 람다가 바뀔 때마다 1초를 처음부터 세요. 다시 시작하지 않고 새 값만 보고 싶을 때 `rememberUpdatedState`를 써요.

- **"`LaunchedEffect(true)`를 습관처럼 쓴다"**: 문서는 `while(true)`만큼 의심하라고 해요.
- **"상태를 바꾸려고 효과를 쓴다"**: `LaunchedEffect(cups) { total = cups * 4500 }`은 한 프레임 늦어요. 본문에서 바로 계산해요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 키에 매번 새로 만든 객체를 넣지 않아요. 재구성될 때마다 취소하고 다시 시작해요.
- **안전성**: `LaunchedEffect` 안에서 `Exception`을 통째로 잡으면 [[27-02_CancellationException_다루기|취소]]도 잡혀요. 다시 던져요.
- **유지보수**: 빈 `onDispose { }`는 잘못 고른 신호예요. 정리할 것이 없으면 다른 효과를 써요.

> [!note]- 🔎 이 노트에서 확인한 방법
> Compose 런타임 1.13.1의 진짜 효과들을 JDK 21에서 돌렸어요. 시간은 가상 시간이에요. 세 효과를 함께 적은 시험에서 차례는 본문, `DisposableEffect`, `SideEffect`, `LaunchedEffect`의 블록이었어요. 앞의 둘 사이의 차례에 기대는 코드는 적지 않는 편이 좋아요.

## 11. 확인 문제

1. `LaunchedEffect(menu, user)`에서 `user`만 바뀌면 어떻게 될까요?
2. 스낵바를 버튼을 누를 때 보여 주려고 해요. 무엇으로 시작할까요?
3. 위치를 듣는 화면이에요. 등록은 하는데 떼는 코드가 없어요. 무엇을 쓸까요?
4. 화면을 돌리면 `LaunchedEffect(Unit)`은 다시 시작할까요?

> [!example]- 🧩 정답과 해설
> 1. 앞의 코루틴을 취소하고 처음부터 다시 시작해요. 키가 하나라도 달라지면 그래요.
> 2. `rememberCoroutineScope()`로 얻은 스코프에서 `launch`해요.
> 3. `DisposableEffect`예요. `onDispose`에서 떼요. 보일 때만 들어야 하면 `LifecycleStartEffect`가 더 맞아요.
> 4. 네. 화면 객체가 새로 만들어지면 컴포지션도 새로 시작해요. 그래서 비싼 읽기는 `ViewModel`에 둬요.

## 12. 핵심 정리

본문은 언제든 다시 실행되니 일을 적지 않아요. 화면이 뜨면 시작할 일은 `LaunchedEffect`, 걸고 뗄 일은 `DisposableEffect`, 눌러서 시작할 일은 `rememberCoroutineScope`예요.

키가 바뀌면 앞의 일을 취소하고 새로 시작해요. 블록에서 쓰는 값 가운데 다시 시작해야 하는 것은 키에, 새 값만 보면 되는 것은 `rememberUpdatedState`에 둬요.

## 이 개념이 쓰이는 코틀린 노트

- [[59-11_단방향_데이터_흐름과_ViewModel]] — 읽어 오는 일을 옮길 곳
- [[59-15_안드로이드_테스트]] — 효과가 있는 화면을 시험하기
- [[27-03_타임아웃과_자원_정리]] — 취소될 때의 정리
