---
id: "60-06"
title: Compose 웹 타깃
part: "[[60-00_트랙_Compose_Multiplatform_지도]]"
type: concept
level: 3
scope: platform
platforms: [common, wasm, js]
stability: beta
prereq:
  - "[[60-02_공유_UI_프로젝트_구성]]"
  - "[[42-04_Wasm과_JS_선택_기준]]"
related:
  - "[[60-03_Compose_리소스_관리]]"
  - "[[60-05_플랫폼_UI_상호운용]]"
  - "[[42-05_Wasm_디버깅]]"
  - "[[06-01_HTTP_기초]]"
aliases: [Compose for Web, 캔버스 렌더링, preloadImageVector, 대체 글꼴, 웹 접근성]
examples:
  - _examples/cmp-lab/webApp/build.gradle.kts
  - _examples/cmp-lab/webApp/src/wasmJsMain/kotlin/Web.kt
  - _examples/cmp-lab/webApp/src/wasmJsMain/resources/index.html
  - _examples/cmp-lab/shared/src/wasmJsMain/kotlin/cafe/WelcomeWhenReady.kt
  - _examples/golden/cmp-web.txt
sources:
  - kmp-docs:supported-platforms
  - compose-docs:viewport
  - compose-docs:web-resources
  - compose-docs:whats-new-190
  - compose-docs:whats-new-1130
  - compose-docs:accessibility
checked_kotlin: "2.5.0"
checked_on: 2026-12-25
status: review
tags: [kotlin/multiplatform]
---

# 60-06. Compose 웹 타깃 — 페이지가 아니라 앱을 브라우저에 띄워요

> **한 줄 요약**: Compose의 웹 화면은 HTML 글이 아니라 **캔버스에 그린 그림**이에요. 휴대폰과 같은 화면이 그대로 나오는 대신, 그리는 엔진을 먼저 받아야 하고 검색에 잡힐 글이 없어요.

![[60-06_layers.svg]]

- 로그인해서 오래 쓰는 앱에 어울려요. 글을 읽히는 페이지는 HTML로 만들어요.
- 첫 방문에 압축해서 4MB쯤 받아요. 서버에서 압축과 캐시를 꼭 켜요.
- 한글 글꼴은 처음 만난 순간 구글 서버에서 받아요. 싫으면 글꼴을 함께 실어요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 화면에 [[60-05_플랫폼_UI_상호운용|HTML 부품]]을 끼워 봤어요.
> **이 노트**는 그 화면 전체가 브라우저에서 어떻게 도는지 봐요.
> **다음**은 [[60-07_Compose_데스크톱_배포|데스크톱 설치 파일]]이에요.
>
> 이 노트의 목표
> 1. Compose 웹이 어울리는 서비스인지 판단할 수 있어요.
> 2. 첫 화면이 늦게 뜨는 까닭을 네 단계로 나눠 볼 수 있어요.
> 3. 글꼴과 그림이 깜빡이지 않게 준비할 수 있어요.
>
> 읽는 시간 약 14분 · 회독 레벨 3

## 1. 왜 필요할까

휴대폰용 주문 화면을 다 만들었어요. 가게 컴퓨터에서도 보고 싶은데 설치는 번거로워요. 웹으로도 띄우면 주소만 알려 주면 돼요.

[[42-04_Wasm과_JS_선택_기준|Wasm과 JS를 고르는 기준]]에서는 코드를 어느 쪽으로 바꿀지 물었어요. 여기서는 그 앞의 물음이에요. **이 화면을 캔버스에 그려도 괜찮을까요?**

## 2. 직관

보통의 웹 페이지는 **인쇄소에 원고를 보내는 것**과 같아요. 글과 제목을 보내면 브라우저가 알아서 짜 맞춰요. Compose 웹은 **화가를 보내는 것**이에요. 빈 종이만 달라고 하고 직접 다 그려요.

그래서 어디서나 같은 그림이 나와요. 대신 화가가 도착할 때까지 기다려야 해요.

> [!tip] 🧩 비유가 깨지는 지점
> 그림에는 글자가 없지만, Compose는 낭독기를 위해 보이지 않는 글을 따로 적어 둬요. 화가가 해설사도 데려오는 셈이에요.

## 3. 정확한 정의

- **캔버스**: 점을 찍어 그림을 그리는 HTML 요소예요. 안에 무엇이 그려졌는지 브라우저는 몰라요.
- **Skiko**: 그리는 엔진 Skia를 코틀린에서 부르는 라이브러리예요. 웹에서는 `.wasm` 파일로 와요.
- **`ComposeViewport`**: HTML 요소 하나를 잡아 그 안에 캔버스를 놓는 시작 함수예요.

> [!warning] 🅱️ 베타 · Compose Multiplatform 웹 1.13.0 — [지원 플랫폼](https://kotlinlang.org/docs/multiplatform/supported-platforms.html)
> 안드로이드, iOS, 데스크톱은 안정 단계이고 웹은 아직 베타예요. 올릴 때마다 화면을 다시 확인해요.

## 4. 가장 작은 예제

**코드: 시작하는 코드예요.**

```kotlin title="webApp/Web.kt" snippet="_examples/cmp-lab/webApp/src/wasmJsMain/kotlin/Web.kt#main"
fun main() = ComposeViewport {
    OrderScreen(listOf("라떼", "모카"), share = { window.alert(it) })
}
```

**코드: 페이지에는 스크립트 한 줄만 있어요.**

```html title="webApp/index.html" snippet="_examples/cmp-lab/webApp/src/wasmJsMain/resources/index.html"
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8">
    <title>한 잔 더</title>
    <style>html, body { margin: 0; height: 100%; }</style>
</head>
<body><script src="webApp.js"></script></body>
</html>
```

`height: 100%`를 빼먹지 않아요. `ComposeViewport`는 CSS를 대신 넣어 주지 않아요. 요소에 높이가 없으면 캔버스가 원하는 만큼 커지지 않아요.

## 5. 실행 과정 따라가기

![[60-06_first.svg]]

브라우저의 네트워크 기록으로 본 차례예요. `cup.xml`과 글 묶음은 화면이 부른 뒤에 왔고, 한글 글꼴 조각은 맨 마지막에 `fonts.gstatic.com`에서 왔어요.

![[60-06_weight.svg]]

**결과: 압축하기 전과 후의 크기예요.**

```text title="cmp-web.txt" snippet="_examples/golden/cmp-web.txt#web"
skiko.wasm    7241KB, 압축하면 2964KB
webApp.wasm   2133KB, 압축하면  736KB
webApp.js      706KB, 압축하면  101KB
```

엔진의 크기는 화면을 줄여도 그대로예요. 우리가 줄일 수 있는 것은 가운데 줄이에요.

## 6. 내부에서는

실행 중인 페이지를 열어 보면 캔버스 옆에 `cmp_a11y_root`라는 요소가 있어요. 누를 수 있는 글마다 `role="button"`인 `div`가 같은 자리에 놓여 있어요. 화면 낭독기는 이것을 읽어요.

> [!info] 🖥️ 플랫폼: Wasm — [웹의 접근성](https://kotlinlang.org/docs/multiplatform/whats-new-compose-190.html)
> 1.9.0부터 기본으로 켜져 있어요. 스크롤이 있는 묶음과 슬라이더, 끼워 넣은 HTML은 그때 기준으로 지원하지 않았어요.

`clickable`이면 단추로, 그림의 `contentDescription`은 설명으로 옮겨져요. 그러니 [[59-15_안드로이드_테스트|화면 테스트]]에서 쓰던 의미 정보를 채우면 낭독기에도 도움이 돼요.

## 7. 다른 개념과의 관계

- **[[42-05_Wasm_디버깅|Wasm 디버깅]]**: 브라우저의 요소 검사로는 단추를 고를 수 없어요. 소스 맵으로 코틀린 코드에서 멈춰요.
- **[[60-04_Compose_내비게이션과_수명_주기|내비게이션]]**: 주소창을 화면과 잇는 일은 따로 해야 해요. 하지 않은 예제는 라떼 화면에서 새로 고치자 첫 화면으로 돌아갔어요.
- **[[41-02_JS_타깃_설정과_모듈|Kotlin/JS]]**: 오래된 브라우저까지 받아야 하면 JS로도 만들어 함께 올려요. [[42-04_Wasm과_JS_선택_기준|호환 모드]]가 둘을 묶어 줘요.

## 8. 실전 판단 기준과 대안

![[60-06_fit.svg]]

망설여지면 섞어요. 소개와 글은 HTML 페이지로 두고, 로그인한 뒤의 `/app`부터 Compose로 띄워요. `ComposeViewport`는 페이지의 한 칸만 차지할 수도 있어요.

**코드: 그림이 준비된 다음에 화면을 보여 줘요.**

```kotlin title="wasmJsMain/WelcomeWhenReady.kt" snippet="_examples/cmp-lab/shared/src/wasmJsMain/kotlin/cafe/WelcomeWhenReady.kt#preload"
@Composable
fun WelcomeWhenReady(name: String) {
    val cup by preloadImageVector(Res.drawable.cup)

    if (cup == null) BasicText("여는 중") else Welcome(name, count = 1)
}
```

`preloadImageVector`는 받아 오는 동안 `null`이에요. 글꼴에는 `preloadFont`가 있어요. 첫 화면에 나오는 것만 미리 받아요. 다 기다리면 빈 화면이 길어져요.

## 9. 흔한 오해와 실패 사례

> [!warning] ⚠️ 함정: 글꼴을 싣지 않으면 한글이 늦게 나와요
> 웹에는 기본 한글 글꼴이 없어요. 모르는 글자를 만나면 Noto 글꼴 조각을 구글 서버에서 받아요. 예제에서도 화면을 옮기자 "뒤로"의 "뒤"가 잠깐 네모였어요. 바깥 인터넷이 막힌 사내망에서는 계속 네모예요. 쓸 글꼴을 [[60-03_Compose_리소스_관리|리소스]]에 넣어요.

**오해 1 — "웹이니까 검색에 나온다."** 페이지 소스에는 `script`뿐이에요. 실행한 뒤에도 `document.body.innerText`에서 화면의 글을 찾지 못했어요.

**오해 2 — "Wasm이라서 처음부터 빠르다."** 계산은 빨라도 받는 시간은 줄지 않아요. 느린 회선에서는 4MB가 몇 초예요.

**오해 3 — "휴대폰 화면을 그대로 띄우면 된다."** 마우스에는 올려놓기가 있고, 키보드에는 탭이 있어요. 넓은 창에서 [[60-02_공유_UI_프로젝트_구성|너비에 맞춘 배치]]도 필요해요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 서버에서 `.wasm`을 압축해서 보내요. 예제에서는 10MB가 3.8MB로 줄었어요. `.wasm`은 파일 이름에 내용의 지문이 들어 있어서 오래 캐시해도 돼요. `webApp.js`와 `index.html`은 이름이 그대로라 짧게 둬요.
- **안전성**: 앱에 넣은 비밀번호나 키는 누구나 내려받아 볼 수 있어요. 비밀은 서버에 둬요.
- **유지보수**: 대체 글꼴을 다른 곳에서 받게 하려면 `ComposeViewport`의 설정에서 `fontFallbackUrl`을 바꿔요. `null`이면 받지 않아요. 개인정보 방침에 구글 서버가 걸린다면 여기부터 봐요.

## 11. 확인 문제

1. 카페 소개 글과 오시는 길을 담은 사이트를 만들어요. Compose 웹이 어울릴까요?
2. 화면이 위쪽에 납작하게 나와요. 어디를 볼까요?
3. 사내망에 올렸더니 한글이 네모로 나와요. 까닭과 고칠 곳은 어디일까요?
4. 새로 배포했는데 손님 브라우저가 옛 화면을 보여 줘요. 무엇을 오래 캐시했을까요?

> [!example]- 🧩 정답과 해설
> 1. 어울리지 않아요. 검색으로 들어와 잠깐 보고 나가는 페이지예요. HTML로 만들어요.
> 2. `index.html`의 CSS예요. `html`과 `body`에 높이를 주지 않았을 거예요.
> 3. 대체 글꼴을 받는 구글 서버가 막혀 있어요. 한글 글꼴을 `composeResources`의 `font`에 넣고 화면에서 그 글꼴을 써요.
> 4. `index.html`이나 `webApp.js`예요. 둘은 이름이 바뀌지 않아서 매번 새 것인지 확인하게 해야 해요.

## 12. 핵심 정리

Compose 웹은 캔버스에 앱을 그려요. 화면은 다른 플랫폼과 같지만 첫 방문에 엔진을 받아야 하고, 검색에 잡힐 글이 없어요. 압축과 캐시를 켜고, 첫 화면의 그림과 글꼴은 미리 준비해요. 글을 읽히는 페이지는 HTML로 만들어요.

> [!note]- 🔎 이 노트에서 확인한 방법
> 배포용 결과를 만들어 크기를 재고, 이 컴퓨터의 브라우저에서 열어 받은 파일의 차례와 페이지의 요소를 살폈어요. 사내망에서 막히는 상황과 오래된 브라우저, 화면 낭독기로 읽는 일은 해 보지 않고 문서를 읽고 적었어요.

## 이 개념이 쓰이는 코틀린 노트

- [[42-04_Wasm과_JS_선택_기준]] — 같은 코드를 어느 쪽으로 바꿀지
- [[60-08_Compose_미리보기와_Hot_Reload]] — 화면을 고치며 바로 보기
- [[45-01_멀티플랫폼_프로젝트_구성]] — 웹 앱 모듈의 자리
