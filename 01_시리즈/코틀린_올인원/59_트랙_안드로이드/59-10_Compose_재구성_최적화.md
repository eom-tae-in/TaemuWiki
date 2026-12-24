---
id: "59-10"
title: Compose 재구성 최적화
part: "[[59-00_트랙_안드로이드_지도]]"
type: concept
level: 3
scope: platform
platforms: [android]
stability: stable
prereq:
  - "[[59-06_컴포지션과_재구성]]"
  - "[[59-09_Compose_컴파일러]]"
related:
  - "[[57-01_성능_문제_해결]]"
  - "[[40-08_JVM_성능_분석과_벤치마크]]"
aliases: [derivedStateOf, computedStateOf, 상태 늦게 읽기, backwards write, 역방향 쓰기]
examples:
  - _examples/android-lab/compose/src/test/kotlin/paper/PerformanceTest.kt
sources:
  - android-docs:compose-performance
  - android-docs:compose-bestpractices
  - android-docs:compose-phases
  - android-docs:compose-stability-diagnose
  - androidx:compose-runtime
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/android]
---

# 59-10. Compose 재구성 최적화 — 먼저 재고, 늦게 읽어요

> **한 줄 요약**: 버벅임은 대개 **자주 바뀌는 값을 너무 위에서 읽어서** 생겨요. 출시 빌드로 재 본 다음, 값을 쓰는 자리에서 읽고, 답이 바뀔 때만 알리게 하고, 비싼 계산은 한 번만 해요.

![[59-10_order.svg]]

- 디버그 빌드로 잰 느낌은 믿지 않아요.
- 스크롤 값은 값이 아니라 읽는 람다로 넘겨요.
- 읽은 상태를 같은 본문에서 고치지 않아요. 끝없이 다시 실행돼요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[59-09_Compose_컴파일러|건너뛰는 조건]]을 봤어요.
> **이 노트**는 버벅이는 화면에서 무엇을 어떤 차례로 고칠지 봐요.
> **다음**은 화면 전체의 [[59-11_단방향_데이터_흐름과_ViewModel|구조]]예요.
>
> 이 노트의 목표
> 1. 재구성 횟수를 줄이는 방법 넷을 고를 수 있어요.
> 2. `derivedStateOf`가 필요한 때와 아닌 때를 가를 수 있어요.
> 3. 역방향 쓰기를 찾아 고칠 수 있어요.
>
> 읽는 시간 약 12분 · 회독 레벨 3

## 1. 왜 필요할까

목록을 내리면 제목이 조금씩 접히는 화면이에요. 손가락을 따라 뚝뚝 끊겨요. 1초에 60번 그린다면 한 번에 쓸 시간은 약 16밀리초예요.

제목을 조금 옮기려고 화면 전체의 함수를 프레임마다 다시 실행하고 있었어요.

## 2. 직관

공장의 온도계예요. 사장이 온도를 1초마다 보고 직원에게 전하면 사장은 다른 일을 못 해요. 직원이 온도계를 직접 보면 사장은 한 번만 말하면 돼요.

"30도를 넘으면 알려 줘"라고 해 두면 직원도 1초마다 볼 일이 없어요.

> [!tip] 🧩 비유가 깨지는 지점
> Compose에서는 "직접 본다"가 람다 하나예요. 온도계를 옮기지 않고 보는 자리만 옮겨요.

## 3. 정확한 정의

- **상태 늦게 읽기**: 상태를 읽는 줄을 그 값을 쓰는 가장 안쪽으로 미루는 일이에요.
- **파생 상태**: 다른 상태로 계산한 값이에요. `derivedStateOf`나 `computedStateOf`로 만들면 **결과가 바뀔 때만** 알려요.
- **역방향 쓰기**: 컴포저블이 이미 읽은 상태를 같은 본문에서 고치는 일이에요.

> [!info] 🖥️ 플랫폼: Android — [성능 모범 사례](https://developer.android.com/develop/ui/compose/performance/bestpractices)
> 비싼 계산은 `remember`에 두고, 목록에는 키를 주고, 빠르게 바뀌는 상태는 파생 상태로 거르고, 읽기는 되도록 미루고, 역방향 쓰기는 하지 말라고 권해요.

## 4. 가장 작은 예제

**코드: 하나는 부모가 스크롤 값을 읽고, 하나는 읽는 람다를 넘겨요.**

```kotlin title="PerformanceTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/PerformanceTest.kt#screens"
@Composable
fun EagerScreen(scroll: MutableIntState) {
    ran += "화면"
    Title(scroll.intValue)
}

@Composable
fun LazyScreen(scroll: MutableIntState) {
    ran += "화면"
    LazyTitle { scroll.intValue }
}

@Composable
fun Title(offset: Int) { ran += "제목"; Text("제목 -$offset") }

@Composable
fun LazyTitle(offset: () -> Int) { ran += "제목"; Text("제목 -${offset()}") }
```

![[59-10_scroll.svg]]

**코드: 100칸을 내리고 세었어요.**

```kotlin title="PerformanceTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/PerformanceTest.kt#deferred"
@Test
fun readingLateRunsLess() {
    val eager = afterScrolling { EagerScreen(it) }
    assertEquals(mapOf("화면" to 101, "제목" to 101), eager)

    val lazy = afterScrolling { LazyScreen(it) }
    assertEquals(mapOf("화면" to 1, "제목" to 101), lazy)
}
```

화면 안에 다른 것이 많을수록 차이가 커요. 부모가 실행되면 자식을 하나씩 견줘야 하니까요.

## 5. 실행 과정 따라가기

"30칸을 넘으면 맨 위로 버튼을 보여 줘요." 답은 예와 아니요뿐이에요.

**코드: 앞의 것은 칸마다, 뒤의 둘은 답이 바뀔 때만 다시 실행돼요.**

```kotlin title="PerformanceTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/PerformanceTest.kt#buttons"
@Composable
fun EveryStep(scroll: MutableIntState) {
    ran += "버튼"
    if (scroll.intValue > 30) Text("맨 위로")
}

@Composable
fun OnlyWhenItFlips(scroll: MutableIntState) {
    ran += "버튼"
    val showButton by remember { derivedStateOf { scroll.intValue > 30 } }
    if (showButton) Text("맨 위로")
}

@Composable
fun WithoutCache(scroll: MutableIntState) {
    ran += "버튼"
    val showButton by remember { computedStateOf { scroll.intValue > 30 } }
    if (showButton) Text("맨 위로")
}
```

**코드: 101번이 2번이 됐어요. 처음 한 번과 뒤집힌 한 번이에요.**

```kotlin title="PerformanceTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/PerformanceTest.kt#flips"
@Test
fun onlyWhenTheAnswerChanges() {
    assertEquals(mapOf("버튼" to 101), afterScrolling { EveryStep(it) })
    assertEquals(mapOf("버튼" to 2), afterScrolling { OnlyWhenItFlips(it) })
    assertEquals(mapOf("버튼" to 2), afterScrolling { WithoutCache(it) })
}
```

둘은 계산한 값을 저장하느냐가 달라요. `derivedStateOf`는 저장해 두고 다시 써요. `computedStateOf`는 읽을 때마다 계산해요.

> [!note] 🕰️ Compose 1.13부터 — [Compose 런타임 출시 기록](https://developer.android.com/jetpack/androidx/releases/compose-runtime)
> `computedStateOf`가 생겼어요. 견주기 하나 같은 가벼운 계산은 저장하는 값이 더 비싸서, 대부분은 이쪽을 쓰라고 권해요. 계산이 무겁거나 한 번에 여러 번 읽으면 `derivedStateOf`예요.

## 6. 내부에서는

한 프레임은 세 단계예요. 상태를 어느 단계에서 읽었는지도 적어 둬요.

![[59-10_phases.svg]]

그래서 제목을 옮기기만 한다면 컴포지션을 아예 건너뛸 수 있어요. `Modifier.offset(y = …)` 대신 `Modifier.offset { … }`로 적으면 블록 안의 읽기가 배치 단계의 것이 돼요. 색만 바뀌면 `drawBehind { }`예요.

> [!info] 🖥️ 플랫폼: Android — [Compose의 단계](https://developer.android.com/develop/ui/compose/phases)
> 컴포지션, 배치, 그리기의 차례로 흘러요. 단계마다 어떤 상태를 읽었는지 따로 지켜보고, 바뀌면 필요한 단계만 다시 해요.

## 7. 다른 개념과의 관계

- **[[57-01_성능_문제_해결|느린 까닭 가르기]]**: 재고, 짐작을 하나 세우고, 다시 재는 차례가 같아요.
- **[[18-09_시퀀스와_지연_평가|지연 평가]]**: 쓸 때까지 미룬다는 생각이 같아요. 여기서는 읽기를 미뤄요.
- **[[29-03_Flow_연산자|distinctUntilChanged]]**: 파생 상태는 이 연산자처럼 같은 결과를 걸러요.

## 8. 실전 판단 기준과 대안

### 비싼 계산

**코드: 잔 수만 바뀌는데 한쪽은 목록을 매번 정렬해요.**

```kotlin title="PerformanceTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/PerformanceTest.kt#sort"
private fun sorted(menus: List<String>): List<String> {
    ran += "정렬"
    return menus.sorted()
}

@Composable
fun SortsEveryTime(menus: List<String>, cups: Int) = Column {
    Text("${cups}잔")
    sorted(menus).forEach { Text(it) }
}

@Composable
fun SortsOnce(menus: List<String>, cups: Int) = Column {
    Text("${cups}잔")
    remember(menus) { sorted(menus) }.forEach { Text(it) }
}
```

열 번 누르는 동안 위는 11번, 아래는 1번 정렬했어요. 더 좋은 자리는 `ViewModel`이에요. 화면은 정렬된 것을 받기만 해요.

### 목록의 키

**코드: 메뉴 50개 위에 하나를 더 넣었어요. 키가 없으면 51개, 있으면 1개가 실행돼요.**

```kotlin title="PerformanceTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/PerformanceTest.kt#add-top"
@Composable
fun ByPlace(menus: List<String>) = Column {
    menus.forEach { Row(it) }
}

@Composable
fun ByKey(menus: List<String>) = Column {
    menus.forEach { key(it) { Row(it) } }
}

@Test
fun aKeySavesTheRest() {
    assertEquals(51, runAfterAdding { ByPlace(it) })
    assertEquals(1, runAfterAdding { ByKey(it) })
}
```

| 증상 | 먼저 볼 것 |
|---|---|
| 스크롤이나 움직임에서 끊김 | 그 값을 어디서 읽는지 |
| 글을 칠 때마다 느림 | 본문의 정렬과 거르기 |
| 항목 하나를 바꿨는데 목록이 다 실행됨 | `key` |
| 가만히 있는데 뜨거움 | 역방향 쓰기 |
| 앱을 켤 때만 느림 | 재구성이 아니에요. 기준선 프로필을 봐요 |

## 9. 흔한 오해와 실패 사례

> [!warning] ⚠️ 함정: 읽고 나서 고쳐요
> 본문에서 읽은 상태를 아래 줄에서 고치면 "바뀌었으니 다시"가 끝나지 않아요. 오류도 없이 배터리만 써요.

**코드: 아무도 만지지 않는데 프레임마다 실행돼요.**

```kotlin title="PerformanceTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/PerformanceTest.kt#backwards"
@Composable
fun CountsItself() {
    ran += "본문"
    var opened by remember { mutableIntStateOf(0) }
    Button("열기") { opened++ }
    Text("${opened}번 열림")
    opened++   // 읽은 뒤에 고친다
}

@Test
fun writingAfterReadingNeverSettles() = paperTest { screen ->
    screen.show { CountsItself() }
    screen.click("열기")
    ran.clear()
    repeat(10) { screen.frame() }   // 아무도 만지지 않는다
    assertEquals(10, ran.size)
}
```

고치는 줄은 `onClick` 같은 이벤트로 옮겨요.

- **"두 상태를 이어 붙이니 `derivedStateOf`를 쓴다"**: `"$first $last"`는 입력이 바뀔 때마다 결과도 바뀌어요. 거를 것이 없으니 그냥 계산해요.
- **"재구성 횟수가 0이면 빠르다"**: 건너뛰는 데도 견주는 값이 들어요. 큰 목록의 `equals`는 다시 실행하는 것보다 느릴 수 있어요.
- **"디버그 빌드가 느리니 Compose가 느리다"**: 디버그 빌드는 최적화를 안 해요. 출시 빌드와 R8을 켜고 봐요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 횟수는 실마리이고 시간이 답이에요. 진짜 휴대폰에서 Macrobenchmark로 프레임 시간을 재요.
- **안전성**: 람다로 읽기를 미루면 값이 언제 읽히는지 코드에서 덜 보여요. 자주 바뀌는 값에만 써요.
- **유지보수**: 왜 이렇게 적었는지와 잰 값을 함께 남겨요. 까닭을 모르면 다음 사람이 보기 좋게 되돌려요.

> [!note]- 🔎 이 노트에서 확인한 방법
> 실행 횟수는 Compose 런타임 1.13.1을 JDK 21에서 돌려 센 값이에요. 프레임은 테스트가 불렀어요. 배치와 그리기 단계, 프레임 시간, 배터리는 재지 않았고 공식 문서를 따랐어요.

## 11. 확인 문제

1. `Title(scroll.intValue)`를 `LazyTitle { scroll.intValue }`로 바꿨는데 제목은 여전히 101번 실행돼요. 더 줄이려면?
2. `val isValid by remember { derivedStateOf { name.length > 2 } }`는 쓸 만할까요?
3. `remember { menus.sorted() }`라고 적었더니 새 메뉴가 안 보여요. 왜일까요?
4. 재구성 횟수를 절반으로 줄였는데 프레임 시간은 그대로예요. 무엇을 볼까요?

> [!example]- 🧩 정답과 해설
> 1. 배치 단계에서 읽어요. `Modifier.offset { }`의 블록으로 옮기면 컴포지션이 없어져요.
> 2. 네. 글자마다 바뀌는 이름에서 예와 아니요만 뽑아요. 계산이 가벼우니 1.13부터는 `computedStateOf`가 더 어울려요.
> 3. 키가 없어서 처음 결과를 계속 써요. `remember(menus) { … }`로 적어요.
> 4. 배치와 그리기, 그림 읽기, 화면 스레드에서 하는 다른 일을 추적으로 봐요. 재구성이 원인이 아니었어요.

## 12. 핵심 정리

버벅이면 출시 빌드로 먼저 재요. 자주 바뀌는 값은 쓰는 자리에서 읽고, 예와 아니요처럼 드물게 바뀌는 답은 파생 상태로 걸러요. 비싼 계산은 `remember`나 `ViewModel`에 두고 목록에는 키를 줘요.

읽은 상태를 본문에서 고치지 않아요. 횟수가 아니라 프레임 시간이 줄었는지로 끝을 정해요.

## 이 개념이 쓰이는 코틀린 노트

- [[59-15_안드로이드_테스트]] — 화면을 시험하고 재기
- [[57-01_성능_문제_해결]] — 느린 까닭을 가르는 차례
- [[59-13_AGP와_코틀린]] — 출시 빌드의 설정
