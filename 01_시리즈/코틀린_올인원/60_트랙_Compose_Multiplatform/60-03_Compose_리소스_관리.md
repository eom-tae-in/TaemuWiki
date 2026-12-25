---
id: "60-03"
title: Compose 리소스 관리
part: "[[60-00_트랙_Compose_Multiplatform_지도]]"
type: concept
level: 2
scope: platform
platforms: [common, jvm, android, wasm, native]
stability: stable
prereq:
  - "[[60-02_공유_UI_프로젝트_구성]]"
related:
  - "[[44-02_타깃과_소스셋]]"
  - "[[01-03_문자와_인코딩]]"
  - "[[60-06_Compose_웹_타깃]]"
aliases: [composeResources, Res 클래스, stringResource, painterResource, 다국어 문자열, 리소스 한정자]
examples:
  - _examples/cmp-lab/shared/src/commonMain/composeResources/values/strings.xml
  - _examples/cmp-lab/shared/src/commonMain/composeResources/values-en/strings.xml
  - _examples/cmp-lab/shared/src/commonMain/kotlin/cafe/Welcome.kt
  - _examples/cmp-lab/shared/src/jvmTest/kotlin/cafe/WelcomeTest.kt
  - _examples/cmp-lab/shared/build.gradle.kts
sources:
  - compose-docs:resources
  - compose-docs:resources-setup
  - compose-docs:resources-usage
  - compose-docs:web-resources
checked_kotlin: "2.5.0"
checked_on: 2026-12-25
status: review
tags: [kotlin/multiplatform]
---

# 60-03. Compose 리소스 관리 — 그림과 글을 이름으로 불러요

> **한 줄 요약**: 그림, 글, 글꼴을 `composeResources`에 넣으면 빌드가 **`Res`라는 목차**를 만들어요. 코드에서는 파일 이름 대신 목차의 이름을 불러요.

![[60-03_flow.svg]]

- 화면에 보이는 글은 코드가 아니라 `strings.xml`에 둬요. 번역은 폴더를 하나 더 만들면 돼요.
- 꼬리표 없는 기본 폴더에는 빠진 것이 없어야 해요.
- `files` 폴더만 경로를 글자로 적어요. 여기만 컴파일러가 도와주지 못해요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 화면을 [[60-02_공유_UI_프로젝트_구성|공유 모듈]]에 모았어요.
> **이 노트**는 그 화면이 쓰는 그림과 글도 한 곳에 모아요.
> **다음**은 화면이 여럿일 때 [[60-04_Compose_내비게이션과_수명_주기|오가는 길]]이에요.
>
> 이 노트의 목표
> 1. 글, 그림, 파일을 알맞은 폴더에 넣고 부를 수 있어요.
> 2. 기기의 언어와 테마에 따라 무엇이 골라지는지 말할 수 있어요.
> 3. 번역이 빠져서 앱이 멈추는 일을 막을 수 있어요.
>
> 읽는 시간 약 13분 · 회독 레벨 2

## 1. 왜 필요할까

안드로이드에는 `res` 폴더와 `R` 클래스가 있어요. iOS에는 다른 것이 있고, 데스크톱은 클래스패스에서 읽어요. 화면을 공유했는데 "주문하기"라는 글은 세 곳에 따로 있으면 번역할 때마다 하나가 빠져요.

그래서 Compose Multiplatform은 안드로이드의 방식을 본떠 공통 코드용 폴더를 따로 만들었어요.

## 2. 직관

도서관에서 책을 찾아요. "3층 왼쪽 끝 둘째 칸"이라고 적어 두면 책장을 옮긴 날 틀려요. **목차 카드의 이름**으로 찾으면 책장이 바뀌어도 돼요.

`Res`가 목차예요. 책이 없어지면 카드도 없어져서, 찾으러 가기 전에 알아요.

> [!tip] 🧩 비유가 깨지는 지점
> 목차는 같은 책의 번역본까지 묶어 놓아요. 한국어 독자와 영어 독자가 같은 이름을 불러도 다른 책을 받아요.

## 3. 정확한 정의

- **`composeResources`**: 소스셋 안의 리소스 폴더예요. 보통 `commonMain`에 둬요.
- **`Res`**: 빌드가 만드는 클래스예요. 파일 하나, 글 하나마다 이름이 하나씩 생겨요.
- **한정자**: 폴더 이름 뒤에 붙이는 꼬리표예요. `values-en`, `drawable-dark`처럼 언어, 테마, 화면 밀도를 적어요.

![[60-03_folders.svg]]

## 4. 가장 작은 예제

**코드: 기본 폴더의 글이에요.**

```xml title="values/strings.xml" snippet="_examples/cmp-lab/shared/src/commonMain/composeResources/values/strings.xml"
<resources>
    <string name="order_title">주문하기</string>
    <string name="greeting">%1$s 님, 어서 오세요</string>
    <plurals name="cups">
        <item quantity="other">%1$d잔</item>
    </plurals>
</resources>
```

**코드: 영어 폴더예요. 영어는 한 잔과 두 잔의 꼴이 달라요.**

```xml title="values-en/strings.xml" snippet="_examples/cmp-lab/shared/src/commonMain/composeResources/values-en/strings.xml"
<resources>
    <string name="order_title">Order</string>
    <string name="greeting">Welcome, %1$s</string>
    <plurals name="cups">
        <item quantity="one">%1$d cup</item>
        <item quantity="other">%1$d cups</item>
    </plurals>
</resources>
```

**코드: 화면은 언어를 묻지 않아요.**

```kotlin title="commonMain/Welcome.kt" snippet="_examples/cmp-lab/shared/src/commonMain/kotlin/cafe/Welcome.kt#screen"
@Composable
fun Welcome(name: String, count: Int) = Column {
    Image(painterResource(Res.drawable.cup), contentDescription = null)
    BasicText(stringResource(Res.string.order_title))
    BasicText(stringResource(Res.string.greeting, name))
    BasicText(pluralStringResource(Res.plurals.cups, count, count))
}
```

`pluralStringResource`에 `count`를 두 번 넘겨요. 앞의 것은 꼴을 고르는 수, 뒤의 것은 글에 끼워 넣을 수예요.

## 5. 실행 과정 따라가기

![[60-03_pick.svg]]

**코드: 기기의 언어를 바꿔 가며 확인해요.**

```kotlin title="jvmTest/WelcomeTest.kt" snippet="_examples/cmp-lab/shared/src/jvmTest/kotlin/cafe/WelcomeTest.kt#language"
@Test
fun koreanIsTheDefault() = welcomeIn(Locale.KOREAN, count = 1) {
    onNodeWithText("새벽 님, 어서 오세요").shown()
    onNodeWithText("1잔").shown()
}

@Test
fun englishCountsOneAndMany() {
    welcomeIn(Locale.ENGLISH, count = 1) { onNodeWithText("1 cup").shown() }
    welcomeIn(Locale.ENGLISH, count = 2) { onNodeWithText("2 cups").shown() }
}

@Test
fun frenchFallsBackToTheDefault() = welcomeIn(Locale.FRENCH, count = 2) {
    onNodeWithText("주문하기").shown()
}
```

> [!quote] 📜 명세 — [한정자를 고르는 순서](https://kotlinlang.org/docs/multiplatform/compose-multiplatform-resources-setup.html)
> 언어, 테마, 밀도의 차례로 거르고 하나만 남으면 그것을 써요. 언어가 맞는 것이 하나뿐이면 테마가 달라도 그것이 골라져요.

## 6. 내부에서는

빌드가 만든 코드를 열어 보면 `Res.drawable.cup` 안에 파일 두 개의 경로와 꼬리표가 들어 있어요. 실행할 때 지금 환경과 견줘 하나를 골라요. 글은 언어마다 작은 묶음 파일로 바뀌어요.

**코드: 라이브러리를 더하고, 만들어지는 패키지의 이름을 정해요.**

```kotlin title="shared/build.gradle.kts" snippet="_examples/cmp-lab/shared/build.gradle.kts#resources"
kotlin {
    sourceSets.commonMain.dependencies { implementation(libs.resources) }
}

compose.resources {
    packageOfResClass = "cafe.res"
}
```

적지 않으면 프로젝트와 모듈의 이름으로 긴 패키지가 생겨요. `Res`는 `internal`이라서 다른 모듈에서 부르지 못해요. 여러 모듈이 함께 쓰려면 `publicResClass = true`를 적어요.

## 7. 다른 개념과의 관계

- **[[44-02_타깃과_소스셋|소스셋]]**: 리소스도 소스셋을 따라가요. `jvmMain`에 두면 데스크톱에만 들어가요.
- **[[01-03_문자와_인코딩|문자와 인코딩]]**: `Res.readBytes`는 바이트를 줘요. 글로 읽으려면 `decodeToString()`을 불러요.
- **[[59-13_AGP와_코틀린|안드로이드의 `R` 클래스]]**: 앱 아이콘, 매니페스트의 글은 그대로 안드로이드의 `res`에 둬요.

> [!info] 🖥️ 플랫폼: Android — [안드로이드 라이브러리 타깃](https://kotlinlang.org/docs/multiplatform/compose-multiplatform-resources-setup.html)
> 공유 모듈에 `androidResources.enable = true`를 켜야 해요. 끈 채로도 컴파일되지만 앱에 리소스가 들어가지 않아 실행 중에 `MissingResourceException`이 나요.

## 8. 실전 판단 기준과 대안

**코드: 이름이 없는 파일은 경로로 읽어요.**

```kotlin title="commonMain/Welcome.kt" snippet="_examples/cmp-lab/shared/src/commonMain/kotlin/cafe/Welcome.kt#file"
suspend fun loadMenu(): Map<String, Int> {
    val csv = Res.readBytes("files/menu.csv").decodeToString()

    return csv.trim().lines().associate { line ->
        val (name, price) = line.split(",")
        name to price.toInt()
    }
}
```

- **글과 그림은 이름으로**: 지우거나 이름을 바꾸면 컴파일이 멈춰서 바로 알아요.
- **`files`는 꼭 필요할 때만**: 경로가 틀려도 컴파일돼요. 읽는 함수를 한 곳에 모으고 테스트를 하나 붙여요.
- **자주 바뀌는 것은 서버에**: 메뉴와 가격은 앱을 새로 내지 않고 바꿀 수 있어야 해요.
- **그림은 벡터로**: 아이콘은 벡터 XML 하나면 밀도별 파일이 필요 없어요. 사진은 WebP로 둬요.

## 9. 흔한 오해와 실패 사례

> [!warning] ⚠️ 함정: 번역 폴더에만 글을 더하면 다른 언어에서 멈춰요
> `values-en`에만 `closed`를 더해 봤어요. 컴파일은 통과했고 영어에서도 잘 나왔어요. 한국어로 바꾸자 `Resource with ID='string:closed' not found`로 멈췄어요. 새 글은 기본 폴더에 먼저 더해요.

![[60-03_hole.svg]]

**오해 1 — "안드로이드처럼 `%s`를 쓰면 된다."** 번호가 있는 `%1$s`만 바뀌어요. `%s 님`을 넣고 이름을 건넸더니 `%s 님`이 그대로 나왔어요.

**오해 2 — "SVG도 공통 폴더에 두면 된다."** 안드로이드는 SVG를 읽지 못해서 실행 중에 멈춰요. 벡터 XML로 바꾸거나 안드로이드가 빠진 소스셋에 둬요.

**오해 3 — "안드로이드의 벡터를 그대로 복사하면 된다."** `@android:color/white`처럼 안드로이드 리소스를 가리키는 색은 읽지 못해요. `#FFFFFF`처럼 값으로 적어요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 웹에서는 리소스를 내려받는 동안 빈칸이 보여요. 첫 화면의 그림은 [[60-06_Compose_웹_타깃|미리 받아 둬요]].
- **안전성**: 지원하는 언어마다 테스트를 하나씩 돌려요. 빠진 글은 그 언어의 기기에서만 드러나요.
- **유지보수**: 글의 이름은 내용이 아니라 자리로 지어요. `order_title`은 "주문하기"가 "주문"으로 바뀌어도 맞는 이름이에요.

## 11. 확인 문제

1. 기본 폴더가 한국어이고 `values-en`이 있어요. 독일어 기기에는 어떤 글이 나올까요?
2. `Res.string.greeting`을 지웠는데 부르는 코드가 남았어요. 언제 알게 될까요?
3. `"files/menus.csv"`라고 잘못 적었어요. 언제 알게 될까요?
4. "2 cup"이라고 나와요. 무엇을 고칠까요?

> [!example]- 🧩 정답과 해설
> 1. 한국어예요. 맞는 폴더가 없으면 기본 폴더로 돌아가요. 외국 손님이 많다면 기본을 영어로 두고 `values-ko`를 만들어요.
> 2. 컴파일할 때예요. 이름이 없어져서 찾을 수 없다고 나와요.
> 3. 그 파일을 읽는 순간이에요. `MissingResourceException`이 나요.
> 4. `<plurals>`로 바꾸고 `one`과 `other`를 나눠요. 부를 때 `pluralStringResource`에 수를 건네요.

## 12. 핵심 정리

리소스는 공유 모듈의 `composeResources`에 두고 `Res`의 이름으로 불러요. 언어와 테마는 폴더의 꼬리표로 나누고, 맞는 것이 없으면 기본 폴더로 돌아가요. 기본 폴더가 비면 실행 중에 멈춰요. `files`는 경로로 읽으니 테스트로 지켜요.

> [!note]- 🔎 이 노트에서 확인한 방법
> `cmp-lab`에서 기기의 언어를 한국어, 영어, 프랑스어로 바꿔 가며 데스크톱에서 테스트했어요. 함정 둘은 글을 잠깐 더해 되살려 봤어요. 안드로이드와 iOS의 동작, 어두운 테마의 그림은 공식 문서를 읽고 적었어요.

## 이 개념이 쓰이는 코틀린 노트

- [[60-06_Compose_웹_타깃]] — 리소스를 내려받는 웹
- [[60-07_Compose_데스크톱_배포]] — 앱 묶음에 들어가는 파일
- [[53-07_코틀린으로_표현하는_아키텍처]] — 글과 규칙의 자리 나누기
