---
id: "38-04"
title: kotlinx.html로 HTML 만들기
part: "[[38-00_그_밖의_공식_라이브러리_지도]]"
type: concept
level: 2
scope: platform
platforms: [common]
stability: stable
prereq:
  - "[[21-02_타입_안전한_빌더]]"
  - "[[21-03_@DslMarker로_수신_객체_제한]]"
related:
  - "[[21-04_DSL_설계와_실제_사례]]"
  - "[[58-03_Ktor_개요]]"
  - "[[41-01_JS_실행_모델]]"
aliases: [createHTML, appendHTML, TagConsumer, HTML DSL, HTML 이스케이프]
examples:
  - _examples/libraries/src/commonMain/kotlin/libs/MenuPage.kt
  - _examples/libraries/src/commonTest/kotlin/libs/MenuPageTest.kt
  - _examples/libraries/src/compileErrors/kotlin/libs/HtmlNesting.kt
sources:
  - repo:kotlinx-html
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/stdlib]
---

# 38-04. kotlinx.html로 HTML 만들기 — 태그가 함수라서 페이지도 코드처럼 나눠요

> **한 줄 요약**: kotlinx.html은 태그마다 함수를 준비해 둔 공식 DSL이에요. 글 속의 특수 문자를 알아서 바꿔 주고, 페이지를 **함수로 쪼개** 다시 쓸 수 있어요.

![[38-04_flow.svg]]

- `+"글"`은 화면에 보일 글이에요. 태그로 해석되지 않아요.
- 확장 함수로 조각을 만들어 여러 페이지에서 써요.
- **주소와 `unsafe`**는 지켜 주지 않아요. 우리가 확인해요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[21-02_타입_안전한_빌더|타입 안전한 빌더]]로 작은 HTML 빌더를 직접 만들었어요.
> **이 노트**는 같은 원리로 만든 진짜 라이브러리를 써요.
> **다음**은 [[38-05_kotlinx-benchmark_사용법|kotlinx-benchmark]]예요. 코드가 얼마나 빠른지 여러 플랫폼에서 재요.
>
> 이 노트의 목표
> 1. 카페의 메뉴 페이지를 만들어요.
> 2. 조각을 확장 함수로 떼어 내요.
> 3. 라이브러리가 막는 것과 못 막는 것을 구별해요.
>
> 읽는 시간 약 13분 · 회독 레벨 2

## 1. 왜 필요할까

HTML은 글이에요. 글이니까 문자열로 이어 붙여도 돼요.

```kotlin fragment
val page = "<p>${name}님, 어서 오세요</p>"
```

손님이 이름 칸에 `<script>`로 시작하는 글을 적으면 어떨까요? 브라우저는 그것을 **실행할 코드**로 읽어요. 남의 브라우저에서 코드가 도는 이런 공격을 **XSS**라고 해요.

닫는 태그를 빼먹는 실수도 문자열에서는 아무도 말해 주지 않아요.

## 2. 직관

받아쓰기를 시키는 장면이에요. 우리는 "목록 시작, 항목, 라떼, 항목 끝"이라고 불러 주고, 받아 적는 사람이 꺾쇠괄호를 그려요. 부르는 사람은 괄호를 빼먹을 수 없어요. 적는 사람이 하니까요.

받아 적는 사람은 이름에 꺾쇠괄호가 들어 있으면 **글자로 보이는 표기**로 바꿔 적어요.

> [!tip] 🧩 비유가 깨지는 지점
> 사람은 이상한 말을 들으면 되물어요. 이 라이브러리는 "목록 바로 안에 문단"처럼 어색한 구조도 시키는 대로 적어요(9절).

## 3. 정확한 정의

| 이름 | 하는 일 |
|---|---|
| `createHTML()` | HTML을 문자열로 만들어요 |
| `appendHTML()` | 이미 있는 곳에 이어 적어요. 파일이나 응답에 바로 써요 |
| `+"글"` | 글을 넣어요. 특수 문자는 바꿔 적어요 |
| `classes`, `id`, `href` | 그 태그에 붙이는 값이에요 |
| `UL`, `LI`, `DIV` | 태그마다의 타입이에요 |
| `FlowContent` | 문단이나 목록이 들어갈 수 있는 자리의 공통 타입이에요 |

0.12.0은 [안정 단계](https://github.com/Kotlin/kotlinx.html)예요. 공통 코드에서 쓰고, 문자열뿐 아니라 브라우저의 화면 요소도 만들어요.

## 4. 가장 작은 예제

```kotlin fragment
implementation("org.jetbrains.kotlinx:kotlinx-html:0.12.0")
```

**코드: 이름을 넣은 인사말이에요.**

```kotlin title="MenuPage.kt" snippet="_examples/libraries/src/commonMain/kotlin/libs/MenuPage.kt#first"
fun greeting(name: String): String =
    createHTML(prettyPrint = false).p { +"${name}님, 어서 오세요" }
```

**결과: 이름이 `<b>`여도 글자로 보여요.**

```text fragment
<p>&lt;b&gt;님, 어서 오세요</p>
```

`&lt;`는 "여기에 `<` 모양을 보여 주세요"라는 뜻이에요. 브라우저가 태그로 읽지 않아요.

## 5. 실행 과정 따라가기

메뉴 페이지를 만들어요. 먼저 조각이에요.

**코드: 메뉴 한 줄과 메뉴 목록을 함수로 만들어요.**

```kotlin title="MenuPage.kt" snippet="_examples/libraries/src/commonMain/kotlin/libs/MenuPage.kt#parts"
fun UL.menuLine(item: MenuItem) = li {
    if (item.soldOut) classes = setOf("sold-out")
    +"${item.name} ${item.price}원"
}

fun FlowContent.menuList(items: List<MenuItem>) = ul {
    items.forEach { menuLine(it) }
}
```

- `UL.menuLine`은 `ul` 안에서만 불려요. 다른 곳에서는 이름이 안 보여요.
- `FlowContent.menuList`는 `body`에도 `div`에도 넣을 수 있어요.

**코드: 조각을 페이지에 끼워요.**

```kotlin title="MenuPage.kt" snippet="_examples/libraries/src/commonMain/kotlin/libs/MenuPage.kt#page"
fun menuPage(items: List<MenuItem>): String = buildString {
    append("<!DOCTYPE html>\n")
    appendHTML().html {
        head { title("오늘의 메뉴") }
        body {
            h1 { +"오늘의 메뉴" }
            menuList(items)
        }
    }
}
```

**결과: `body` 안쪽이에요.**

```html fragment
<h1>오늘의 메뉴</h1>
<ul>
  <li>라떼 5000원</li>
  <li class="sold-out">식혜 4000원</li>
</ul>
```

`<!DOCTYPE html>`은 태그가 아니라서 라이브러리가 넣어 주지 않아요. 첫 줄에 직접 적어요.

`if`와 `forEach`가 그냥 코틀린이라는 점이 이 방식의 힘이에요. 품절 표시나 반복을 위한 새 문법을 배울 필요가 없어요.

## 6. 내부에서는

태그 함수는 나무를 만들지 않아요. 여는 태그를 만나면 바로 적고, 블록을 실행하고, 닫는 태그를 적어요. 받아 적는 쪽이 `TagConsumer`예요.

그래서 큰 페이지도 메모리에 통째로 쌓아 두지 않아요. 대신 순서가 중요해요.

![[38-04_late.svg]]

**코드: 글을 쓴 다음에 `class`를 붙이려고 해요.**

```kotlin title="MenuPage.kt" snippet="_examples/libraries/src/commonMain/kotlin/libs/MenuPage.kt#late-attribute"
fun lateAttribute(): String = createHTML(prettyPrint = false).p {
    +"먼저 쓴 글"
    classes = setOf("late")
}
```

**결과: 실행하면 예외가 나요.**

```text fragment
IllegalStateException: You can't change tag attribute because it was already passed to the downstream
```

여는 태그 `<p>`가 이미 나갔다는 말이에요.

## 7. 다른 개념과의 관계

- **[[21-03_@DslMarker로_수신_객체_제한|`@DslMarker`]]**: 태그 클래스에 `@HtmlTagMarker`가 붙어 있어요. 안쪽 블록에서 바깥 태그의 함수를 몰래 부르지 못해요.
- **[[21-04_DSL_설계와_실제_사례|DSL 설계]]**: 블록마다 `this`가 무엇인지 보면 처음 보는 태그도 읽을 수 있어요.
- **[[58-03_Ktor_개요|Ktor]]**: 서버의 응답으로 이 DSL을 바로 쓰는 플러그인이 있어요.

[[실습_21_DSL과_타입_안전_빌더|21 파트의 실습]]에서 만든 빌더를 이 라이브러리로 옮겨 보면 무엇을 대신해 주는지 잘 보여요.

## 8. 실전 판단 기준과 대안

| 상황 | 고를 것 |
|---|---|
| 코틀린 서버가 작은 페이지나 메일을 만들어요 | kotlinx.html |
| 디자이너가 HTML 파일을 직접 고쳐요 | 템플릿 엔진 |
| 누르면 바뀌는 화면이에요 | [[60-01_Compose_Multiplatform_개요와_안정성\|Compose]]나 웹 프레임워크 |
| HTML을 읽어 내용을 뽑아요 | 읽기 전용 라이브러리. kotlinx.html은 만들기만 해요 |

## 9. 흔한 오해와 실패 사례

![[38-04_check.svg]]

**오해 1 — "타입 안전하니 틀린 HTML은 못 만든다."** 막는 것도 있고 못 막는 것도 있어요.

**코드: 이 두 실수는 컴파일러가 잡아요.**

```kotlin title="HtmlNesting.kt" snippet="_examples/libraries/src/compileErrors/kotlin/libs/HtmlNesting.kt#nesting"
val inside = createHTML().ul {
    li {
        li { +"항목 속 항목" } // ❌ 컴파일 오류(DSL_SCOPE_VIOLATION)
    }
}
val wrongAttribute = createHTML().div {
    href = "https://kotlinlang.org" // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
}
```

**코드: 이 둘은 컴파일되고 그대로 나와요.**

```kotlin title="HtmlNesting.kt" snippet="_examples/libraries/src/compileErrors/kotlin/libs/HtmlNesting.kt#allowed"
val notHtml = createHTML(prettyPrint = false).ul { p { +"항목이 아닌 문단" } }
val linkInLink = createHTML(prettyPrint = false).a { a { +"링크 속 링크" } }
```

목록 바로 안의 문단도, 링크 속 링크도 HTML 규칙에는 어긋나요. 중요한 페이지는 HTML 검사기로 한 번 더 봐요.

> [!warning] ⚠️ 함정: 글이 아닌 자리는 지켜 주지 않아요
> `unsafe`는 적은 그대로 내보내요. 손님이 적은 글을 여기에 넣으면 1절의 공격이 돌아와요.

**코드: 손님의 후기를 그대로 넣어요.**

```kotlin title="MenuPage.kt" snippet="_examples/libraries/src/commonMain/kotlin/libs/MenuPage.kt#unsafe"
fun rawText(review: String): String =
    createHTML(prettyPrint = false).div { unsafe { +review } }
```

주소도 조심해요. 손님이 적은 홈페이지 주소가 `javascript:`로 시작하면, 누르는 순간 코드가 돌아요.

**코드: 라이브러리는 주소의 뜻을 몰라요.**

```kotlin title="MenuPage.kt" snippet="_examples/libraries/src/commonMain/kotlin/libs/MenuPage.kt#link"
fun homepageLink(address: String): String =
    createHTML(prettyPrint = false).a(href = address) { +"홈페이지" }
```

`https://`나 `http://`로 시작하는지 우리가 먼저 확인해요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 큰 페이지는 `createHTML()`로 문자열을 만들지 말고 `appendHTML()`로 응답에 바로 적어요.
- **안전성**: `unsafe`는 우리가 쓴 글에만 써요. 코드 검토에서 `unsafe`를 찾아보면 위험한 곳이 모두 나와요.
- **유지보수**: 조각 함수가 어떤 태그 안에 들어가는지 수신 객체로 적어요. `FlowContent`처럼 넓은 타입이 다시 쓰기 좋아요.

`prettyPrint`를 켜면 줄을 나누고 들여 써요. 눈으로 볼 때 좋고, 내보낼 때는 꺼서 글자 수를 줄여요.

## 11. 확인 문제

1. 회원의 한 줄 소개를 `div { +intro }`로 보여 줘요. 소개에 `<img …>`가 들어 있으면 어떻게 보일까요?
2. `li`를 만드는 조각 함수의 수신 객체는 무엇이 좋을까요?
3. 회원이 적은 홈페이지 주소를 `a(href = address)`에 넣었어요. 무엇을 더 해야 할까요?

> [!example]- 🧩 정답과 해설
> 1. 그림이 아니라 `<img …>`라는 글자가 보여요. `+`가 특수 문자를 바꿔 적었어요.
> 2. `UL`이에요. 목록 밖에서는 부를 수 없게 돼요. `FlowContent`로 하면 `li` 함수가 안 보여서 만들 수 없어요.
> 3. 주소가 `https://`나 `http://`로 시작하는지 확인하고, 아니면 링크로 만들지 않아요.

## 12. 핵심 정리

kotlinx.html은 태그를 함수로 부르면 차례로 받아 적어요. 글 속의 특수 문자를 바꿔 주고, 조각을 확장 함수로 나누게 해 줘요. 붙이는 값은 글보다 먼저 적고, `unsafe`와 주소는 우리가 확인해요.

## 이 개념이 쓰이는 코틀린 노트

- [[21-04_DSL_설계와_실제_사례]] — 널리 쓰는 DSL을 읽는 눈
- [[38-07_공식_라이브러리_목록과_안정성]] — 안정 단계의 공식 라이브러리
