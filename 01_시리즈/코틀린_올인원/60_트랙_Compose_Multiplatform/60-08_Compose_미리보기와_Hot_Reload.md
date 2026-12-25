---
id: "60-08"
title: Compose 미리보기와 Hot Reload
part: "[[60-00_트랙_Compose_Multiplatform_지도]]"
type: concept
level: 2
scope: platform
platforms: [common, jvm, android]
stability: stable
prereq:
  - "[[60-02_공유_UI_프로젝트_구성]]"
  - "[[59-07_Compose_상태와_끌어올리기]]"
related:
  - "[[60-07_Compose_데스크톱_배포]]"
  - "[[59-15_안드로이드_테스트]]"
  - "[[52-01_IntelliJ_IDEA_활용]]"
  - "[[47-04_증분_컴파일과_ABI]]"
aliases: ["@Preview", PreviewParameter, Compose Hot Reload, JetBrains Runtime, 코드 갈아 끼우기]
examples:
  - _examples/cmp-lab/shared/src/commonMain/kotlin/cafe/MenuPreview.kt
  - _examples/cmp-lab/shared/src/commonTest/kotlin/cafe/MenuPreviewTest.kt
  - _examples/cmp-lab/desktopApp/src/main/kotlin/HotBoard.kt
  - _examples/cmp-lab/hot.sh
  - _examples/golden/cmp-hot.txt
sources:
  - compose-docs:previews
  - compose-docs:hot-reload
  - compose-docs:hot-reload-limits
checked_kotlin: "2.5.0"
checked_on: 2026-12-25
status: review
tags: [kotlin/multiplatform]
---

# 60-08. Compose 미리보기와 Hot Reload — 고치고 바로 봐요

> **한 줄 요약**: 화면 조각의 모양은 **미리보기**로, 앱의 움직임은 켜 둔 채 코드를 갈아 끼우는 **Hot Reload**로 확인해요. 상태를 든 함수를 고치면 그 상태는 처음으로 돌아가요.

![[60-08_ways.svg]]

- 미리보기에는 안드로이드 타깃이, Hot Reload에는 데스크톱 타깃이 있어야 해요.
- 컴파일이 실패해도 앱은 꺼지지 않아요. 고쳐서 다시 저장하면 돼요.
- 이상하게 보이면 앱을 다시 켜요. 갈아 끼운 앱은 처음부터 켠 앱과 다를 수 있어요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 앱을 [[60-07_Compose_데스크톱_배포|설치 파일]]로 묶었어요.
> **이 노트**는 만드는 동안의 기다림을 줄여요.
> **다음**은 다른 트랙이에요. 데이터를 다루는 [[61-01_대화형·노트북_환경]]으로 넘어가요.
>
> 이 노트의 목표
> 1. 미리보기에 넣을 예시 값을 고를 수 있어요.
> 2. 코드를 갈아 끼웠을 때 어떤 상태가 남는지 말할 수 있어요.
> 3. 갈아 끼운 결과를 언제 믿지 말아야 하는지 알아요.
>
> 읽는 시간 약 13분 · 회독 레벨 2

## 1. 왜 필요할까

주문을 다섯 번 눌러야 나오는 화면이 있어요. 글자 간격을 한 칸 고쳤어요. 앱을 다시 켜고, 다시 다섯 번 눌러요. 마음에 안 들어서 또 고쳐요.

고치는 데는 3초, 보러 가는 데는 1분이에요. 이 1분을 없애요.

## 2. 직관

미리보기는 **진열장의 음식 모형**이에요. 손님이 없어도 접시에 담긴 모습을 볼 수 있어요. Hot Reload는 **공연 중에 배우의 옷을 갈아입히는 일**이에요. 이야기는 이어지고 옷만 바뀌어요.

> [!tip] 🧩 비유가 깨지는 지점
> 배우의 역할까지 바꾸면 이야기를 이어 갈 수 없어요. 그때는 그 장면만 처음부터 다시 해요.

## 3. 정확한 정의

- **`@Preview`**: 이 컴포저블을 IDE에 그려 달라는 표시예요. 앱을 켜지 않아요.
- **Hot Reload**: 실행 중인 앱의 클래스를 새 것으로 바꾸고 화면을 다시 그리는 도구예요.
- **JetBrains Runtime(JBR)**: 실행 중에 클래스의 모양까지 바꿀 수 있게 고친 자바예요. Hot Reload는 이 자바 위에서 돌아요.

![[60-08_setup.svg]]

Compose Multiplatform 1.10부터 Hot Reload는 플러그인에 들어 있고 처음부터 켜져 있어요. 안드로이드의 `@Preview`도 그때부터 공통 코드에서 그대로 써요.

## 4. 가장 작은 예제

**코드: 같은 화면을 두 너비로 봐요.**

```kotlin title="commonMain/MenuPreview.kt" snippet="_examples/cmp-lab/shared/src/commonMain/kotlin/cafe/MenuPreview.kt#preview"
@Preview(name = "휴대폰", widthDp = 360)
@Preview(name = "가게 컴퓨터", widthDp = 900)
@Composable
fun MenuBoardPreview() {
    MenuBoard(listOf("라떼", "모카", "말차"))
}
```

미리보기 함수는 매개변수가 없는 보통의 컴포저블이에요. 서버나 ViewModel 대신 **글로 적은 예시 값**을 건네요.

**코드: 곤란한 값을 모아 한꺼번에 봐요.**

```kotlin title="commonMain/MenuPreview.kt" snippet="_examples/cmp-lab/shared/src/commonMain/kotlin/cafe/MenuPreview.kt#samples"
class MenuSamples : PreviewParameterProvider<List<String>> {
    override val values = sequenceOf(
        emptyList(),
        listOf("아주아주 긴 이름의 계절 한정 라떼"),
        List(30) { "메뉴 $it" },
    )
}

@Preview
@Composable
fun MenuBoardSamples(
    @PreviewParameter(MenuSamples::class) menus: List<String>,
) = MenuBoard(menus)
```

빈 목록, 긴 이름, 많은 메뉴예요. 화면은 대개 이 셋에서 깨져요.

**코드: 켜 둔 앱에 코드를 갈아 끼울 때는 이렇게 켜요.**

```bash fragment
./gradlew :desktopApp:hotRun --auto
```

`--auto`를 붙이면 저장할 때마다 바뀌어요. 빼면 `reload` 태스크를 부를 때만 바뀌어요.

## 5. 실행 과정 따라가기

![[60-08_swap.svg]]

창을 하나 켜 두고 코드를 고쳐 봤어요. `Board`가 잔 수를 들고, `Label`이 보여 줘요.

**코드: 앱을 켠 채로 이 파일을 고쳐요.**

```kotlin title="desktopApp/HotBoard.kt" snippet="_examples/cmp-lab/desktopApp/src/main/kotlin/HotBoard.kt#board"
val shop = "한 잔 더"

@Composable
fun Board() {
    var cups by remember {
        println("상태를 만듦")
        mutableStateOf(0)
    }
    LaunchedEffect(Unit) { cups += 3 }
    Label(cups)
}

@Composable
fun Label(cups: Int) {
    val line = "$shop: ${cups}잔 남음"
    SideEffect { println(line) }
}
```

**결과: 처음 켰을 때예요.**

```text title="cmp-hot.txt" snippet="_examples/golden/cmp-hot.txt#start"
상태를 만듦
한 잔 더: 0잔 남음
한 잔 더: 3잔 남음
```

**결과: `Label`의 "남음"을 "있어요"로 고쳤어요. 3잔이 그대로예요.**

```text title="cmp-hot.txt" snippet="_examples/golden/cmp-hot.txt#label"
한 잔 더: 3잔 있어요
```

**결과: `Board`의 마지막 줄을 `Label(cups * 10)`으로 고쳤어요. 상태를 새로 만들었어요.**

```text title="cmp-hot.txt" snippet="_examples/golden/cmp-hot.txt#board"
상태를 만듦
두 잔 더: 0잔 있어요
두 잔 더: 50잔 있어요
```

두 결과 사이에 가게 이름과 효과 속의 숫자도 고쳤어요. 그래서 이름이 다르고, 3이 아니라 5를 더했어요.

## 6. 내부에서는

![[60-08_keep.svg]]

Compose는 [[59-06_컴포지션과_재구성|함수마다 자리를 정해 값을 기억]]해요. 함수의 몸통이 바뀌면 옛 자리의 값을 믿을 수 없어요. 그래서 그 함수의 자리를 비우고 다시 불러요. 안쪽 함수만 바뀌면 바깥의 자리는 멀쩡해요.

`LaunchedEffect` 속의 코드는 이미 실행이 끝났어요. 클래스는 바뀌었지만 다시 부를 까닭이 없으니 조용해요. 다음에 시작할 때 새 코드가 돌아요.

## 7. 다른 개념과의 관계

- **[[59-07_Compose_상태와_끌어올리기|상태 끌어올리기]]**: 상태를 위로 올리고 그리는 함수를 나눠 두면 고쳐도 상태가 남아요. 미리보기도 쉬워져요.
- **[[47-04_증분_컴파일과_ABI|증분 컴파일]]**: 갈아 끼우기가 빠른 것은 바뀐 파일만 컴파일하기 때문이에요. 여러 곳에서 쓰는 파일을 고치면 느려져요.
- **[[59-15_안드로이드_테스트|화면 테스트]]**: 미리보기는 사람이 봐요. 깨진 것을 자동으로 알려 주지 않아요.

## 8. 실전 판단 기준과 대안

예시 값은 테스트에서도 써요.

**코드: 미리보기의 예시마다 화면을 그려 봐요.**

```kotlin title="commonTest/MenuPreviewTest.kt" snippet="_examples/cmp-lab/shared/src/commonTest/kotlin/cafe/MenuPreviewTest.kt#samples"
@Test
fun drawsEverySample() = runComposeUiTest {
    var menus by mutableStateOf(emptyList<String>())
    setContent { MenuBoard(menus) }

    for (sample in MenuSamples().values) {
        menus = sample
        sample.firstOrNull()?.let { onNodeWithText(it).assertExists() }
    }
}
```

미리보기를 만들 화면은 이렇게 골라요.

1. 여러 화면에서 쓰는 부품부터 만들어요.
2. 비었을 때, 넘칠 때, 실패했을 때가 다른 화면을 만들어요.
3. ViewModel을 통째로 받는 함수에는 만들지 않아요. 상태만 받는 함수를 하나 떼어 내요.

휴대폰에만 있는 기능은 Hot Reload로 볼 수 없어요. 카메라나 알림은 기기에서 확인해요.

> [!info] 🖥️ 플랫폼: JVM — [Hot Reload](https://kotlinlang.org/docs/multiplatform/compose-hot-reload.html)
> 1.12.0부터는 AI 도구가 켜진 앱의 화면을 보고 눌러 볼 수 있게 `hotMcpServer` 태스크도 들어 있어요.

## 9. 흔한 오해와 실패 사례

> [!warning] ⚠️ 함정: ViewModel에 든 옛 값은 그대로 남아요
> ViewModel은 화면 바깥에 살아서 저절로 비워지지 않아요. 상태의 모양을 바꿨다면 앱을 다시 켜요. 이 한계는 [도구의 문서](https://github.com/JetBrains/compose-hot-reload/blob/v1.3.0/docs/Known_limitations.md)에도 적혀 있어요.

**오해 1 — "아무 자바로나 된다."** JBR이 없는 채로 켜자 `Failed to find suitable JetBrains Runtime 25 installation`이라며 멈췄어요. IDE의 단추로 켜면 IDE에 든 것을 써요. 터미널에서는 따로 정해 줘야 해요.

**오해 2 — "미리보기가 잘 나오면 앱에서도 잘 나온다."** 예시 값에 없는 경우는 보이지 않아요. 실제 서버에서 온 이상한 값이 나오면 예시에 더해요.

**오해 3 — "저장했는데 안 바뀌면 고장이다."** 컴파일 오류가 있으면 옛 모습 그대로예요. 예제에서도 괄호를 빼먹자 앱은 조용했고 터미널에만 오류가 나왔어요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 스크롤이 매끄러운지는 여기서 재지 않아요. 갈아 끼울 준비를 한 앱은 배포한 앱과 달라요. [[60-07_Compose_데스크톱_배포|묶은 앱]]으로 재요.
- **안전성**: 미리보기의 예시 값에 진짜 손님의 이름과 전화번호를 적지 않아요. 저장소에 그대로 남아요.
- **유지보수**: 옛 `org.jetbrains.compose.ui.tooling.preview.Preview`는 1.10부터 사용 중단됐어요. `androidx`로 시작하는 것으로 바꿔요.

## 11. 확인 문제

1. `Label`에 색을 더했더니 잔 수가 남아 있어요. `Board`에 간격을 더하자 0잔이 됐어요. 왜 다를까요?
2. `LaunchedEffect` 안의 주소를 고쳤는데 새 주소로 요청하지 않아요. 어떻게 할까요?
3. 안드로이드와 iOS만 있는 프로젝트에서 Hot Reload를 쓰고 싶어요. 무엇을 더할까요?
4. `OrderScreen(viewModel)`의 미리보기가 서버를 부르려다 실패해요. 어떻게 바꿀까요?

> [!example]- 🧩 정답과 해설
> 1. 잔 수는 `Board`가 기억해요. `Board`의 몸통이 바뀌면 그 자리를 비우고 다시 만들어요.
> 2. 이미 끝난 효과라서 다시 돌지 않아요. 그 화면을 나갔다 들어오거나 앱을 다시 켜요.
> 3. 데스크톱 타깃과 `main` 함수를 더해요. 공통 화면을 거기서 띄워요.
> 4. 상태와 함수만 받는 컴포저블을 떼어 내고, 미리보기는 그쪽에 만들어요.

## 12. 핵심 정리

미리보기는 화면 조각을 예시 값으로 보여 주고, Hot Reload는 켜 둔 앱의 코드를 갈아 끼워요. 고친 함수가 든 상태는 처음으로 돌아가고 바깥의 상태는 남아요. 효과 속의 코드와 ViewModel은 저절로 다시 시작하지 않아요. 헷갈리면 앱을 다시 켜요.

> [!note]- 🔎 이 노트에서 확인한 방법
> Hot Reload는 이 컴퓨터의 IDE에 들어 있는 JBR 25로 앱을 켜고, 코드를 고친 뒤 `reload` 태스크를 불러 출력을 모았어요. `--auto`와 `hotMcpServer`는 돌려 보지 않았어요. 미리보기는 공통 코드가 컴파일되고 예시 값이 테스트를 지나는 것까지 봤고, IDE에 그려진 모습은 문서를 읽고 적었어요.

## 이 개념이 쓰이는 코틀린 노트

- [[52-02_Android_Studio와_VS_Code]] — 미리보기를 보여 주는 IDE
- [[59-05_선언형_UI]] — 값만 바꿔 화면을 여러 벌 만드는 까닭
- [[51-05_CI_파이프라인_구성]] — 사람이 보지 못한 것을 잡는 자리
