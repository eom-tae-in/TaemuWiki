---
id: "60-04"
title: Compose 내비게이션과 수명 주기
part: "[[60-00_트랙_Compose_Multiplatform_지도]]"
type: concept
level: 3
scope: platform
platforms: [common, jvm, android, wasm, native]
stability: stable
prereq:
  - "[[60-02_공유_UI_프로젝트_구성]]"
  - "[[59-07_Compose_상태와_끌어올리기]]"
related:
  - "[[59-01_안드로이드_앱_모델과_수명_주기]]"
  - "[[59-04_수명_주기를_고려한_Flow_수집]]"
  - "[[59-11_단방향_데이터_흐름과_ViewModel]]"
  - "[[13-08_sealed_클래스와_닫힌_계층]]"
aliases: [Navigation 3, NavDisplay, 뒤로 가기 목록, back stack, 공통 ViewModel]
examples:
  - _examples/cmp-lab/shared/src/commonMain/kotlin/cafe/CafeApp.kt
  - _examples/cmp-lab/shared/src/commonTest/kotlin/cafe/CafeAppTest.kt
  - _examples/cmp-lab/shared/build.gradle.kts
sources:
  - compose-docs:navigation-3
  - compose-docs:navigation
  - compose-docs:navigation-routing
  - compose-docs:viewmodel
  - compose-docs:lifecycle
  - android-docs:navigation-3-basics
  - android-docs:navigation-3-save-state
checked_kotlin: "2.5.0"
checked_on: 2026-12-25
status: review
tags: [kotlin/multiplatform]
---

# 60-04. Compose 내비게이션과 수명 주기 — 지나온 화면을 목록에 적어요

> **한 줄 요약**: 지나온 화면을 **목록 하나**에 적고 맨 끝의 것을 보여 줘요. 앞으로 가면 더하고, 뒤로 가면 빼요. 화면의 `ViewModel`은 목록에서 빠질 때 함께 사라져요.

![[60-04_stack.svg]]

- 화면을 가리키는 값은 `@Serializable`인 작은 데이터예요. 번호만 담고 내용은 담지 않아요.
- `ViewModel`이 화면을 따라가게 하려면 장식 하나를 직접 넣어요.
- 데스크톱에서는 `kotlinx-coroutines-swing`을 함께 넣어요. 빠지면 앱만 죽고 테스트는 통과해요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 화면 하나를 [[60-02_공유_UI_프로젝트_구성|공유 모듈]]에 담았어요.
> **이 노트**는 화면이 둘 이상일 때 오가는 길과, 화면마다 가진 상태의 수명을 봐요.
> **다음**은 화면 안에 [[60-05_플랫폼_UI_상호운용|플랫폼의 부품]]을 넣는 일이에요.
>
> 이 노트의 목표
> 1. 화면 이동을 목록을 고치는 일로 설명할 수 있어요.
> 2. 상태를 `remember`, `ViewModel`, `rememberSaveable` 가운데 어디에 둘지 고를 수 있어요.
> 3. 보이지 않는 화면이 하던 일을 멈추게 할 수 있어요.
>
> 읽는 시간 약 16분 · 회독 레벨 3

## 1. 왜 필요할까

메뉴 목록에서 라떼를 누르면 라떼 화면이 나와요. 뒤로 가면 목록이 나와야 해요. `if`로 화면 둘을 바꾸는 것까지는 쉬워요.

화면이 열 개가 되면 물음이 늘어요. 뒤로 가면 어디일까요? 라떼 화면에서 고른 잔 수는 언제 잊을까요? 앱이 뒤에 있는 동안에도 서버에 계속 물을까요?

## 2. 직관

책상에 종이를 쌓아요. 새 종이를 위에 올리면 그것만 보여요. 치우면 아래 종이가 다시 보여요. **아래 종이는 덮였을 뿐 버린 것이 아니에요.**

> [!tip] 🧩 비유가 깨지는 지점
> 덮인 화면은 그리지도 않아요. 돌아오면 처음부터 다시 그려요. 그래서 그리는 동안만 기억하던 것은 잃어요.

## 3. 정확한 정의

- **뒤로 가기 목록(back stack)**: 지나온 화면을 가리키는 값의 목록이에요. 맨 끝이 지금 화면이에요.
- **`NavDisplay`**: 그 목록을 지켜보다가 맨 끝의 화면을 그리는 컴포저블이에요. Navigation 3 라이브러리에 있어요.
- **수명 주기**: 화면이 지금 어떤 처지인지 나타내는 상태예요. [[59-01_안드로이드_앱_모델과_수명_주기|안드로이드의 것]]을 다른 플랫폼도 빌려 써요.

![[60-04_states.svg]]

## 4. 가장 작은 예제

**코드: 화면마다 값을 하나씩 만들어요.**

```kotlin title="commonMain/CafeApp.kt" snippet="_examples/cmp-lab/shared/src/commonMain/kotlin/cafe/CafeApp.kt#screens"
@Serializable
sealed interface Screen : NavKey

@Serializable
data object MenuList : Screen

@Serializable
data class MenuDetail(val menu: String) : Screen
```

`MenuDetail`은 메뉴의 이름만 들고 가요. 값과 재고는 도착한 화면이 다시 찾아요. 통째로 넘기면 그사이 바뀐 가격을 모르게 돼요.

**코드: 값과 화면을 이어요.**

```kotlin title="commonMain/CafeApp.kt" snippet="_examples/cmp-lab/shared/src/commonMain/kotlin/cafe/CafeApp.kt#app"
@Composable
fun CafeApp(screens: MutableList<Screen> = rememberScreens()) = NavDisplay(
    backStack = screens,
    entryDecorators = listOf(
        rememberSaveableStateHolderNavEntryDecorator(),
        rememberViewModelStoreNavEntryDecorator(),
    ),
    entryProvider = entryProvider {
        entry<MenuList> { Menus(open = { screens += MenuDetail(it) }) }
        entry<MenuDetail> { Cups(it.menu, back = screens::back) }
    },
)
```

이동하는 코드는 `screens += …`뿐이에요. 우리가 가진 목록이라서 [[18-01_컬렉션_계층과_읽기_전용|컬렉션]] 다루듯 고쳐요.

**코드: 라이브러리는 이만큼 더해요.**

```kotlin title="shared/build.gradle.kts" snippet="_examples/cmp-lab/shared/build.gradle.kts#navigation"
kotlin {
    sourceSets.commonMain.dependencies { implementation(libs.bundles.navigation) }
    sourceSets.jvmMain.dependencies { implementation(libs.coroutines.swing) }
}
```

묶음 `navigation`에는 `navigation3-ui`와 [[59-01_안드로이드_앱_모델과_수명_주기|수명 주기]] 라이브러리 셋이 들어 있어요.

## 5. 실행 과정 따라가기

**코드: 누르면 더해지고, 뒤로 가면 빠져요.**

```kotlin title="commonTest/CafeAppTest.kt" snippet="_examples/cmp-lab/shared/src/commonTest/kotlin/cafe/CafeAppTest.kt#stack"
@Test
fun openingAMenuPushesAScreen() = runComposeUiTest {
    val screens = mutableStateListOf<Screen>(MenuList)
    setContent { CafeApp(screens) }

    tap("라떼")
    assertEquals(listOf(MenuList, MenuDetail("라떼")), screens.toList())

    tap("뒤로")
    assertEquals(listOf<Screen>(MenuList), screens.toList())
}
```

라떼를 여닫는 동안 수명 주기 이벤트를 적어 봤어요. 열 때는 목록 화면이 멈춘 뒤에 라떼 화면이 `RESUMED`가 됐어요. 뒤로 가자 라떼 화면이 사라지고, **맨 마지막에** `ViewModel`이 지워졌어요.

> [!warning] ⚠️ 함정: 마지막 화면까지 빼면 앱이 멈춰요
> 목록이 비면 `NavDisplay backstack cannot be empty`라는 오류가 나요. 첫 화면은 남겨요.

**코드: 하나 남았으면 빼지 않아요.**

```kotlin title="commonMain/CafeApp.kt" snippet="_examples/cmp-lab/shared/src/commonMain/kotlin/cafe/CafeApp.kt#back"
fun MutableList<Screen>.back() {
    if (size > 1) removeLastOrNull()
}
```

## 6. 내부에서는

`NavDisplay`는 화면마다 겉옷을 입혀요. 이 겉옷을 `NavEntryDecorator`라고 해요. 하나는 `rememberSaveable`의 값을, 다른 하나는 `ViewModel`을 화면별로 맡아 둬요.

**코드: 화면이 자기 `ViewModel`을 만들어요.**

```kotlin title="commonMain/CafeApp.kt" snippet="_examples/cmp-lab/shared/src/commonMain/kotlin/cafe/CafeApp.kt#viewmodel"
class CupsViewModel : ViewModel() {
    val cups: StateFlow<Int>
        field = MutableStateFlow(1)

    fun add() = cups.update { it + 1 }
}

@Composable
private fun Cups(menu: String, back: () -> Unit) {
    val model = viewModel { CupsViewModel() }
    val cups by model.cups.collectAsStateWithLifecycle()

    Column {
        BasicText("$menu ${cups}잔", Modifier.clickable { model.add() })
        BasicText("뒤로", Modifier.clickable(onClick = back))
    }
}
```

`viewModel { … }`에 만드는 법을 꼭 적어요. JVM이 아닌 곳에는 [[22-03_리플렉션_기초|리플렉션]]으로 생성자를 찾아 부르는 길이 없어요.

> [!info] 🖥️ 플랫폼: JVM — [공통 ViewModel](https://kotlinlang.org/docs/multiplatform/compose-viewmodel.html)
> 데스크톱에는 `Dispatchers.Main`이 기본으로 없어요. `kotlinx-coroutines-swing`이 채워 줘요. 빼고 돌려 보니 화면 테스트는 통과했는데, 테스트 밖에서 그리자 `Module with the Main dispatcher is missing`으로 죽었어요.

## 7. 다른 개념과의 관계

플랫폼마다 수명 주기를 움직이는 신호가 달라요.

| 상태 변화 | 데스크톱 | 웹 | iOS |
|---|---|---|---|
| 앞에서 물러남 | 창이 초점을 잃음 | 탭이 초점을 잃음 | 앱이 비활성이 됨 |
| 안 보이게 됨 | 창을 최소화 | 다른 탭으로 감 | 뒤로 보냄 |
| 끝남 | 창을 닫음 | 신호가 오지 않음 | 화면이 떼어짐 |

웹에는 끝나는 신호가 없어요. 탭을 닫을 때 저장하겠다는 계획은 통하지 않아요. 바뀔 때마다 저장해요.

- **[[59-04_수명_주기를_고려한_Flow_수집|수명 주기를 고려한 수집]]**: `collectAsStateWithLifecycle`이 공통 코드에도 있어요. 화면이 안 보이면 수집을 멈춰요.
- **[[59-11_단방향_데이터_흐름과_ViewModel|단방향 데이터 흐름]]**: 화면 하나에 `ViewModel` 하나라는 짝은 그대로예요.

## 8. 실전 판단 기준과 대안

![[60-04_keep.svg]]

- **`remember`**: 펼침 여부처럼 잃어도 되는 것이에요.
- **`ViewModel`**: 서버에서 받은 목록, 진행 중인 요청이에요.
- **`rememberSaveable`**: 쓰던 글, 고른 번호처럼 작고 다시 만들 수 없는 것이에요.

뒤로 가기 목록 자체도 저장해요.

**코드: 앱이 되살아나도 같은 화면에서 시작해요.**

```kotlin title="commonMain/CafeApp.kt" snippet="_examples/cmp-lab/shared/src/commonMain/kotlin/cafe/CafeApp.kt#remember"
@Composable
fun rememberScreens(): SnapshotStateList<Screen> =
    rememberSerializable(serializer = SnapshotStateListSerializer()) {
        mutableStateListOf(MenuList)
    }
```

[[13-08_sealed_클래스와_닫힌_계층|닫힌 계층]]이라서 [[36-04_다형성_직렬화|직렬화]]가 화면의 종류를 다 알아요. 화면이 여러 모듈에 흩어져 있으면 어떤 타입이 있는지 `SerializersModule`에 등록해요.

**라이브러리는 둘이에요.** 새 앱은 Navigation 3로 시작해요. 먼저 나온 `navigation-compose`는 `NavHost`에 길을 그려 두고 `navigate()`로 옮겨요. 이미 쓰고 있다면 급히 바꿀 까닭은 없어요.

> [!warning] 🧪 실험적 · navigation-compose 2.10.0 — [브라우저 주소와 잇기](https://kotlinlang.org/docs/multiplatform/compose-navigation-routing.html)
> 웹의 주소창과 뒤로 가기 단추를 잇는 `bindToBrowserNavigation()`은 `navigation-compose`에만 있고 실험 단계예요. Navigation 3에는 아직 없어요. 주소가 중요한 웹 앱이라면 이것이 고르는 기준이 돼요.

## 9. 흔한 오해와 실패 사례

> [!warning] ⚠️ 함정: 겉옷을 빼면 라떼의 잔 수가 모카에 나와요
> `rememberViewModelStoreNavEntryDecorator()`를 빼고 라떼를 두 잔으로 만든 뒤 모카를 열었어요. 모카도 두 잔이었어요. 두 화면이 앱에 하나뿐인 `ViewModel`을 나눠 썼기 때문이에요.

![[60-04_owner.svg]]

**코드: 다시 열면 한 잔이어야 해요. 겉옷이 빠지면 이 테스트가 실패해요.**

```kotlin title="commonTest/CafeAppTest.kt" snippet="_examples/cmp-lab/shared/src/commonTest/kotlin/cafe/CafeAppTest.kt#fresh"
@Test
fun leavingAScreenForgetsItsCups() = runComposeUiTest {
    setContent { CafeApp() }

    tap("라떼")
    tap("라떼 1잔")
    tap("뒤로")
    tap("라떼")

    onNodeWithText("라떼 1잔").assertExists()
}
```

**오해 1 — "`ViewModel`에 두면 앱이 꺼져도 남는다."** 메모리에 있을 뿐이에요. 안드로이드가 뒤에 있던 앱을 정리하면 함께 사라져요. 남아야 하는 것은 [[59-12_데이터_계층과_로컬_DB|데이터 계층]]에 써요.

**오해 2 — "화면에 메뉴 객체를 통째로 넘기는 편이 빠르다."** 목록은 저장될 때 글자로 바뀌어요. 큰 객체를 담으면 저장이 느려지고, 되살아난 화면은 옛 값을 보여 줘요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 위치나 가격처럼 계속 바뀌는 것은 `collectAsStateWithLifecycle`로 받아요. 창을 최소화하면 멈춰요.
- **안전성**: 결제가 끝난 화면으로 뒤로 가지 않게, 끝난 뒤에는 목록을 첫 화면만 남기고 비워요.
- **유지보수**: `screens`를 화면 깊숙이 넘기지 않아요. 화면에는 `open`, `back` 같은 함수를 건네고, 이동하는 규칙은 `CafeApp` 한 곳에 모아요.

## 11. 확인 문제

1. 라떼 화면에서 모카 화면을 열고 뒤로 갔어요. 라떼의 `ViewModel`은 살아 있을까요?
2. 데스크톱 앱이 켜자마자 `Dispatchers.Main`이 없다며 죽어요. 테스트는 다 통과했어요. 무엇이 빠졌을까요?
3. 주문이 끝난 화면에서 뒤로 가면 결제 화면이 또 나와요. 어떻게 막을까요?
4. 웹에서 탭을 닫을 때 `ON_DESTROY`에서 저장하려고 해요. 왜 안 될까요?

> [!example]- 🧩 정답과 해설
> 1. 살아 있어요. 라떼는 덮였을 뿐 목록에 남아 있었어요. 잔 수도 그대로예요.
> 2. `jvmMain`의 `kotlinx-coroutines-swing`이에요.
> 3. 주문이 끝나면 목록에서 결제 화면을 빼고 완료 화면을 더해요. 목록이 우리 것이라서 원하는 대로 고칠 수 있어요.
> 4. 웹의 수명 주기는 `DESTROYED`까지 가지 않아요. 값이 바뀔 때 저장해요.

## 12. 핵심 정리

화면 이동은 목록에 더하고 빼는 일이에요. 목록에는 화면을 찾을 번호만 담고, 첫 화면은 남겨요. `ViewModel`은 겉옷을 입혀야 화면을 따라 사라져요. 수명 주기는 플랫폼마다 신호가 다르고, 웹에는 끝나는 신호가 없어요. 데스크톱에는 `kotlinx-coroutines-swing`을 넣어요.

> [!note]- 🔎 이 노트에서 확인한 방법
> `cmp-lab`에서 이동, 되살리기, 다시 열기를 데스크톱의 화면 테스트로 돌렸고, 웹은 컴파일까지 확인했어요. 함정 셋은 코드를 잠깐 바꿔 되살려 봤어요. iOS와 안드로이드의 신호, 브라우저 주소 연결은 공식 문서를 읽고 적었어요.

## 이 개념이 쓰이는 코틀린 노트

- [[60-06_Compose_웹_타깃]] — 브라우저 안에서 도는 화면
- [[60-07_Compose_데스크톱_배포]] — 창을 여닫는 데스크톱 앱
- [[59-03_수명_주기_연동_스코프]] — `viewModelScope`가 끝나는 때
