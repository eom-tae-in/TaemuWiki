---
id: "60-01"
title: Compose Multiplatform 개요와 안정성
part: "[[60-00_트랙_Compose_Multiplatform_지도]]"
type: concept
level: 2
scope: platform
platforms: [common, jvm, android, wasm, native]
stability: stable
prereq:
  - "[[59-05_선언형_UI]]"
  - "[[44-01_멀티플랫폼을_쓰는_이유]]"
related:
  - "[[59-06_컴포지션과_재구성]]"
  - "[[45-01_멀티플랫폼_프로젝트_구성]]"
  - "[[60-02_공유_UI_프로젝트_구성]]"
aliases: [Compose Multiplatform, CMP, 컴포즈 멀티플랫폼, Skiko, Jetpack Compose와의 차이]
examples:
  - _examples/cmp-lab/shared/src/commonMain/kotlin/cafe/CupCounter.kt
  - _examples/cmp-lab/shared/src/commonTest/kotlin/cafe/CupCounterTest.kt
  - _examples/cmp-lab/desktopApp/build.gradle.kts
  - _examples/golden/cmp-origin.txt
sources:
  - kmp-docs:supported-platforms
  - compose-docs:versions
  - compose-docs:and-jetpack
  - compose-docs:android-only
  - compose-docs:platform-specifics
  - compose-docs:changelog
  - compose-docs:whats-new-1130
  - github:skiko
checked_kotlin: "2.5.0"
checked_on: 2026-12-25
status: review
tags: [kotlin/multiplatform]
---

# 60-01. Compose Multiplatform 개요와 안정성 — 화면까지 한 번만 적어요

> **한 줄 요약**: Compose Multiplatform은 안드로이드의 Jetpack Compose를 **iOS, 데스크톱, 웹으로 넓힌 것**이에요. 화면 함수를 공통 코드에 적으면 네 곳에서 같은 모습이 나와요.

![[60-01_canvas.svg]]

- 화면을 적는 법은 Jetpack Compose와 같아요. 배운 것을 그대로 써요.
- 안드로이드, iOS, 데스크톱은 안정판이고 웹은 베타예요.
- 화면을 함께 쓰는 것은 선택이에요. 규칙만 함께 쓰고 화면은 따로 그려도 돼요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 안드로이드의 [[59-05_선언형_UI|선언형 UI]]와 [[45-01_멀티플랫폼_프로젝트_구성|멀티플랫폼 프로젝트]]를 봤어요.
> **이 노트**는 둘을 합치면 무엇이 되고, 어디까지 믿고 쓸 수 있는지 봐요.
> **다음**은 [[60-02_공유_UI_프로젝트_구성|실제 프로젝트의 모양]]이에요.
>
> 이 노트의 목표
> 1. Jetpack Compose와 Compose Multiplatform의 관계를 설명할 수 있어요.
> 2. 플랫폼마다 안정성과 최소 버전을 찾을 수 있어요.
> 3. 우리 앱에서 화면까지 함께 쓸지 정할 수 있어요.
>
> 읽는 시간 약 13분 · 회독 레벨 2

## 1. 왜 필요할까

주문 화면을 안드로이드는 Compose로, iOS는 SwiftUI로, 관리자용 데스크톱은 Swing으로 그렸어요. 버튼 하나를 더할 때마다 세 번 적고 세 번 확인해요. 한 곳은 꼭 늦어요.

[[45-02_코드_공유_전략|규칙은 이미 함께 쓰고]] 있어요. 화면도 한 번만 적을 수 있을까요?

## 2. 직관

연극을 옮겨 다니며 공연해요. 극장마다 무대는 달라요. 대본과 배우는 같아요. 극단이 **무대 장치까지 직접 싣고 다니면** 어느 극장에서나 같은 장면이 나와요.

Compose Multiplatform이 싣고 다니는 무대 장치가 Skia예요. 크롬도 쓰는 그림 라이브러리예요.

> [!tip] 🧩 비유가 깨지는 지점
> 안드로이드에서는 장치를 싣고 가지 않아요. 거기에는 구글이 만든 Compose가 있어서 그것을 써요.

## 3. 정확한 정의

- **Jetpack Compose**: 구글이 만드는 안드로이드용 화면 도구예요.
- **Compose Multiplatform**: 젯브레인스가 Jetpack Compose의 코드를 받아 다른 플랫폼에서도 돌게 만든 것이에요.
- **Skiko**: 코틀린에서 Skia를 부르는 라이브러리예요. 안드로이드 밖에서 화면을 그려요.

| 플랫폼 | 안정성 | 최소 버전 |
|---|---|---|
| 안드로이드 | 안정 | API 24 |
| iOS | 안정 | iOS 14 |
| 데스크톱 | 안정 | JDK 11, macOS 13(Apple 칩), 윈도우 10, 우분투 20.04 |
| 웹 | 베타 | WasmGC가 되는 브라우저 |

> [!warning] 🅱️ 베타 · Compose Multiplatform 1.13.0 웹 — [플랫폼별 안정성](https://kotlinlang.org/docs/multiplatform/supported-platforms.html)
> 쓸 수 있지만 바뀔 수 있어요. 앞으로 바뀌는 것은 사용 중단 경고로 먼저 알려 줘요. [[60-06_Compose_웹_타깃|웹 타깃]]에서 따로 봐요.

> [!info] 🖥️ 플랫폼: Android — [1.13.0 변경 기록](https://github.com/JetBrains/compose-multiplatform/blob/master/CHANGELOG.md)
> 1.13.0부터 최소 API가 24이고 `compileSdk`는 37.1이어야 해요. 버전 안내 쪽에는 아직 API 21로 적혀 있어요. 어긋나면 변경 기록을 믿어요.

## 4. 가장 작은 예제

**코드: 안드로이드에서 쓰던 그대로예요. 놓인 곳만 `commonMain`이에요.**

```kotlin title="commonMain/CupCounter.kt" snippet="_examples/cmp-lab/shared/src/commonMain/kotlin/cafe/CupCounter.kt#card"
@Composable
fun CupCounter(menu: String) {
    var cups by remember { mutableIntStateOf(1) }

    Column(Modifier.background(Color(0xFFFFF3E0)).padding(16.dp)) {
        BasicText("$menu ${cups}잔")
        BasicText("한 잔 더", Modifier.clickable { cups++ })
    }
}
```

`import`도 `androidx.compose`로 시작해요. 패키지 이름을 바꾸지 않아서 안드로이드의 예제를 옮겨 오기 쉬워요.

**코드: 화면 테스트도 공통으로 적어요.**

```kotlin title="commonTest/CupCounterTest.kt" snippet="_examples/cmp-lab/shared/src/commonTest/kotlin/cafe/CupCounterTest.kt#test"
@OptIn(ExperimentalTestApi::class)
class CupCounterTest {
    @Test
    fun addsACup() = runComposeUiTest {
        setContent { CupCounter("라떼") }

        onNodeWithText("한 잔 더").performClick()

        onNodeWithText("라떼 2잔").assertExists()
    }
}
```

이 테스트는 창을 띄우지 않고 데스크톱에서 통과했어요. 같은 함수를 웹으로 만들어 크롬에서 열었더니 같은 카드가 나왔어요. 글꼴만 조금 달랐어요.

## 5. 실행 과정 따라가기

의존성은 `org.jetbrains.compose…`로 적어요. 그런데 받아 오는 파일은 타깃마다 달라요.

![[60-01_origin.svg]]

**결과: 데스크톱 앱이 받은 Compose 파일을 큰 것부터 봤어요.**

```text title="./gradlew :desktopApp:origin" snippet="_examples/golden/cmp-origin.txt#origin"
org.jetbrains.skiko:skiko-awt-runtime-all:0.156.1 43866KB
org.jetbrains.compose.foundation:foundation-desktop:1.13.0 5086KB
org.jetbrains.compose.ui:ui-desktop:1.13.0 3722KB
androidx.compose.runtime:runtime-desktop:1.13.0 2006KB
org.jetbrains.skiko:skiko-awt:0.156.1 1281KB
org.jetbrains.compose.foundation:foundation-layout-desktop:1.13.0 673KB
org.jetbrains.compose.ui:ui-graphics-desktop:1.13.0 639KB
org.jetbrains.compose.ui:ui-text-desktop:1.13.0 566KB
```

`runtime`은 `androidx`에서 왔어요. 화면을 그리지 않는 부분은 구글이 여러 플랫폼용을 직접 내요. 가장 큰 파일은 세 운영체제의 Skia를 다 담은 것이에요.

> [!quote] 📜 명세 — [Jetpack Compose와의 관계](https://kotlinlang.org/docs/multiplatform/compose-multiplatform-and-jetpack-compose.html)
> 안드로이드 타깃에서는 구글이 게시한 파일을 쓰고, 다른 타깃에서는 젯브레인스가 게시한 파일을 써요. 게시된 파일에 적힌 정보를 보고 Gradle이 골라요.

## 6. 내부에서는

![[60-01_release.svg]]

1.13.0은 2026년 12월 1일에 나왔고 Jetpack Compose 1.13.0을 바탕으로 해요. 번호가 비슷해도 늘 같지는 않아요. 1.12.2의 바탕은 1.12.1이었어요.

코틀린의 버전은 따로 맞추지 않아도 돼요. 다만 `org.jetbrains.kotlin.plugin.compose`는 [[59-09_Compose_컴파일러|컴파일러의 일부]]라서 코틀린과 같은 번호를 써요.

## 7. 다른 개념과의 관계

- **[[59-06_컴포지션과_재구성|컴포지션과 재구성]]**: 값이 바뀌면 다시 불리는 방식이 네 플랫폼에서 같아요. 같은 런타임이니까요.
- **[[44-03_expect와_actual|expect와 actual]]**: 화면 도구가 못 하는 일은 여기로 나가요. 권한, 카메라, 파일 저장이 그래요.
- **[[45-03_iOS_앱_연동|iOS 앱 연동]]**: 화면을 SwiftUI로 따로 그릴 때의 길이에요.

## 8. 실전 판단 기준과 대안

![[60-01_choose.svg]]

- **함께 쓰기 좋은 화면**: 주문, 목록, 설정처럼 우리만의 모양이 있는 화면이에요.
- **따로 그리기 좋은 화면**: 운영체제의 새 모양을 바로 따라가야 하는 화면이에요. 직접 그리는 방식이라 운영체제가 바뀌어도 저절로 바뀌지 않아요.
- **다른 도구**: Flutter도 직접 그려요. React Native는 운영체제의 부품을 불러요. 이미 코틀린으로 안드로이드 앱이 있다면 Compose 쪽이 옮길 것이 적어요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "Compose 글에 나온 것은 다 공통 코드에서 된다."** `LocalContext`, `Activity`, Hilt는 안드로이드에만 있어요. 공통 코드에서 부르면 이름을 찾지 못해요. [안드로이드 전용 목록](https://kotlinlang.org/docs/multiplatform/compose-android-only-components.html)에서 찾아봐요.

**오해 2 — "안정판이니 어디서나 똑같이 움직인다."** 데스크톱은 손가락 두 개로 벌리는 동작을 받지 못해요. 글자를 길게 눌렀을 때 나오는 메뉴도 운영체제의 것이에요.

**오해 3 — "웹에서도 되니 홈페이지를 이것으로 만들자."** HTML이 아니라 캔버스에 그려요. 작은 카드 하나에도 Skia를 함께 내려받아요. [[60-06_Compose_웹_타깃]]에서 크기를 재요.

> [!warning] ⚠️ 함정: 플러그인이 하나 빠지면 설정 단계에서 멈춰요
> `org.jetbrains.compose`만 켜면 `you should apply "org.jetbrains.kotlin.plugin.compose" plugin`이라고 나와요. 하나는 화면 라이브러리의 플러그인, 하나는 컴파일러의 플러그인이에요. 둘 다 켜요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 데스크톱과 웹에서는 앱에 Skia가 들어가요. 앱의 크기에 바닥값이 생겨요.
- **안전성**: 창을 띄우지 않는 화면 테스트를 공통으로 적어요. 플랫폼마다 눈으로 보는 일은 줄지만 없어지지는 않아요.
- **유지보수**: 안정판의 API는 사용 중단을 알리고 두 버전이 지나야 깨질 수 있어요. 버전을 건너뛰어 올리면 경고를 못 보고 지나가요.

## 11. 확인 문제

1. Jetpack Compose의 새 기능 소개를 봤어요. 우리 iOS 앱에서 바로 쓸 수 있을까요?
2. 안드로이드 타깃에서 `org.jetbrains.compose.foundation:foundation`을 적었어요. 실제로 화면을 그리는 코드는 누구의 것일까요?
3. 회사 소개 사이트를 만들려고 해요. Compose Multiplatform이 어울릴까요?
4. iOS 화면을 이미 SwiftUI로 만들었어요. 무엇부터 함께 쓰면 좋을까요?

> [!example]- 🧩 정답과 해설
> 1. 보통은 아니에요. 한 달에서 석 달쯤 뒤에 나오는 Compose Multiplatform을 기다려요. 안드로이드 전용 기능일 수도 있어요.
> 2. 구글이에요. 젯브레인스의 안드로이드용 파일은 `androidx`를 가리키는 껍데기예요.
> 3. 어울리지 않아요. 글이 많고 검색에 걸려야 하는 곳은 HTML이 나아요. 로그인한 뒤에 쓰는 도구라면 생각해 볼 수 있어요.
> 4. 규칙과 데이터예요. 화면은 새로 만드는 것부터 하나씩 Compose로 해 볼 수 있어요.

## 12. 핵심 정리

Compose Multiplatform은 Jetpack Compose를 네 플랫폼으로 넓힌 것이에요. 안드로이드에서는 구글의 파일을, 나머지에서는 Skia로 그리는 젯브레인스의 파일을 써요. 안드로이드, iOS, 데스크톱은 안정, 웹은 베타예요. 화면마다 함께 쓸지 따로 그릴지 고를 수 있어요.

> [!note]- 🔎 이 노트에서 확인한 방법
> Kotlin 2.5.0과 Compose Multiplatform 1.13.0으로 `cmp-lab`을 만들어 데스크톱에서 테스트하고, 웹 빌드를 크롬에서 열어 봤어요. 안드로이드와 iOS에서는 돌려 보지 않았어요. 안드로이드용 파일의 크기와 가리키는 곳은 Maven Central의 모듈 정보에서 읽었어요. 안정성과 버전은 2026년 12월 25일의 공식 문서를 봤어요.

## 이 개념이 쓰이는 코틀린 노트

- [[60-02_공유_UI_프로젝트_구성]] — 모듈과 의존성 나누기
- [[60-03_Compose_리소스_관리]] — 그림과 글을 함께 쓰기
- [[60-06_Compose_웹_타깃]] — 베타인 웹에서 확인할 것
- [[45-02_코드_공유_전략]] — 화면 말고 무엇을 함께 쓸지
