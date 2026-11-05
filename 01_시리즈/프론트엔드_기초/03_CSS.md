# 03. CSS — 꾸미기와 배치

> [!abstract] 이 장에서 얻는 것
> - CSS 문법과 선택자, **어떤 스타일이 이기는지(우선순위)**
> - **박스 모델**과 `box-sizing`
> - 배치의 3대장: **display · Flexbox · Grid**, 그리고 **position**
> - 단위(rem 등)와 **반응형**, 실무 CSS 작성 방식
>
> ⏱ 30분 · 이전: [[02_HTML]]

---

## 1. CSS 문법

```css
선택자     속성        값
  │         │          │
.title  {  color:  #2563eb;  font-size: 24px;  }
        └──────── 선언 블록 ─────────────────────┘
```

**"누구에게(선택자) → 무엇을(속성) → 어떻게(값)"** 가 전부예요.

| 적용 방법 | 예시 | 쓰임 |
|---|---|---|
| 외부 파일 | `<link rel="stylesheet" href="style.css">` | ✅ 기본 |
| `<style>` 태그 | `<style> .title { ... } </style>` | 간단한 데모 |
| 인라인 | `<p style="color: red">` | 동적으로 계산되는 값만 |

---

## 2. 선택자 — 누구에게 적용할까

| 선택자 | 예시 | 뜻 |
|---|---|---|
| 태그 | `p { }` | 모든 `<p>` |
| 클래스 | `.card { }` | `class="card"`인 요소 (✅ 가장 많이 씀) |
| 아이디 | `#header { }` | `id="header"`인 요소 (페이지에 1개) |
| 자손 | `.card p { }` | `.card` **안의 모든** `p` |
| 자식 | `.card > p { }` | `.card` **바로 아래** `p` |
| 여러 개 | `h1, h2 { }` | `h1`과 `h2` 둘 다 |
| 가상 클래스 | `button:hover`, `li:first-child`, `input:focus` | 특정 **상태**일 때 |
| 가상 요소 | `.price::before { content: '₩'; }` | 요소의 **일부**나 앞/뒤에 내용 추가 |

---

## 3. 우선순위 — 어떤 스타일이 이길까 ⭐

같은 요소에 스타일이 여러 개 걸리면 CSS(**C**ascading Style Sheets)는 규칙대로 하나를 고릅니다.

```mermaid
flowchart TD
    A["같은 속성에 스타일이 여러 개?"] --> B{{"!important 있음?"}}
    B -->|예| W1["!important 승리<br>(되도록 쓰지 않기)"]
    B -->|아니오| C{{"인라인 style 있음?"}}
    C -->|예| W2["인라인 승리"]
    C -->|아니오| D{{"명시도 비교<br>id > class > tag"}}
    D -->|다름| W3["명시도 높은 쪽 승리"]
    D -->|같음| W4["나중에 선언된 쪽 승리"]
```

**명시도(Specificity)** 는 `(id 개수, class·속성·가상클래스 개수, 태그 개수)`로 계산해서 왼쪽부터 비교해요.

| 선택자 | 명시도 | |
|---|---|---|
| `p` | (0, 0, 1) | 가장 약함 |
| `.card p` | (0, 1, 1) | |
| `.card .title` | (0, 2, 0) | |
| `#main .title` | (1, 1, 0) | id 하나가 class 100개보다 셈 |

> [!info] 상속
> `color`, `font-*`, `line-height` 같은 **글자 관련 속성**은 부모 → 자식으로 물려받아요. `margin`, `padding`, `border`, `width` 같은 **박스 관련 속성**은 물려받지 않아요.

> [!warning] 실무 규칙
> 명시도 싸움을 피하려고 **클래스 하나짜리 선택자**를 주로 쓰고, `id` 선택자와 `!important`는 피해요.

---

## 4. 박스 모델 ⭐

**무엇?** 브라우저는 **모든 요소를 사각형 상자**로 봐요. 상자는 4겹이에요.

![[box-model.svg]]

```css
/* 실무에서는 거의 항상 이 한 줄로 시작해요 */
*, *::before, *::after {
  box-sizing: border-box;
}
```

**왜 `border-box`?** 기본값(`content-box`)은 `width: 200px`이 **내용 영역만** 가리켜서, padding·border를 더하면 실제 크기가 커져요. `border-box`는 **테두리까지 포함해 딱 200px**이라 계산이 쉬워요.

> [!info] margin 상쇄(collapse)
> 세로로 붙은 두 블록의 `margin`은 **더해지지 않고 큰 쪽 하나만** 적용돼요. (위 요소 `margin-bottom: 20px` + 아래 요소 `margin-top: 30px` → 간격 30px) 가로 margin이나 flex/grid 안에서는 일어나지 않아요.

---

## 5. display — 요소가 자리 잡는 방식

| 값 | 동작 | 너비·높이 |
|---|---|---|
| `block` | 한 줄 전체 차지, 세로로 쌓임 | 지정 가능 |
| `inline` | 글자처럼 옆으로 흐름 | 무시 |
| `inline-block` | 옆으로 흐르지만 | 지정 가능 |
| `none` | **아예 없는 것처럼** 사라짐 (공간도 없음) | — |
| `flex` | 자식들을 **1차원**(한 줄)으로 배치 | ↓ 6번 |
| `grid` | 자식들을 **2차원**(행·열)으로 배치 | ↓ 7번 |

> [!question]- `display: none` vs `visibility: hidden` vs `opacity: 0` (면접 단골)
> | | 공간 차지 | 클릭 가능 | 렌더 트리 |
> |---|---|---|---|
> | `display: none` | ❌ 사라짐 | ❌ | 제외 |
> | `visibility: hidden` | ✅ 자리 남음 | ❌ | 포함 |
> | `opacity: 0` | ✅ 자리 남음 | ✅ (투명하게 눌림) | 포함 |

---

## 6. Flexbox — 한 줄 배치의 정석 ⭐

**무엇?** 부모에 `display: flex`를 주면, **자식들이 한 줄(주축)을 따라** 정렬돼요. 가로 메뉴, 카드 안 정렬, 가운데 정렬 등 **배치의 80%** 는 Flexbox로 해결돼요.

![[flexbox.svg]]

| 부모(컨테이너) 속성 | 하는 일 | 자주 쓰는 값 |
|---|---|---|
| `flex-direction` | 주축 방향 | `row`(가로, 기본) / `column`(세로) |
| `justify-content` | **주축** 정렬 | `flex-start`, `center`, `space-between` |
| `align-items` | **교차축** 정렬 | `stretch`(기본), `center`, `flex-start` |
| `gap` | 아이템 사이 간격 | `16px` |
| `flex-wrap` | 넘치면 줄바꿈 | `wrap` |

| 자식(아이템) 속성 | 하는 일 |
|---|---|
| `flex: 1` | 남는 공간을 **나눠 가짐** (검색창을 꽉 채울 때) |
| `flex-shrink: 0` | 공간이 부족해도 **줄어들지 않음** (아이콘, 버튼) |

```css
/* 🎯 가운데 정렬의 정석 — 이것만 외워도 반은 해요 */
.center {
  display: flex;
  justify-content: center; /* 가로 가운데 */
  align-items: center;     /* 세로 가운데 */
}

/* 헤더: 로고는 왼쪽, 메뉴는 오른쪽 */
.header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
```

> [!example] 직접 해보기
> [Flexbox Froggy](https://flexboxfroggy.com/#ko) — 개구리를 연잎으로 옮기는 게임으로 Flexbox를 10분 만에 익힐 수 있어요(한국어 지원).

---

## 7. Grid — 행과 열이 있는 배치

**무엇?** **2차원**(가로 + 세로 동시) 배치예요. 카드 목록, 대시보드처럼 **격자** 모양에 써요.

```css
.post-list {
  display: grid;
  grid-template-columns: repeat(3, 1fr); /* 같은 너비 3칸 */
  gap: 16px;
}
```

```text
┌──────┐ ┌──────┐ ┌──────┐     1fr = "남은 공간의 1몫"
│ 카드1 │ │ 카드2 │ │ 카드3 │     repeat(3, 1fr) = 1fr 1fr 1fr
└──────┘ └──────┘ └──────┘
┌──────┐ ┌──────┐
│ 카드4 │ │ 카드5 │               ← 자동으로 다음 줄
└──────┘ └──────┘
```

| 언제? | 선택 |
|---|---|
| 한 방향 정렬 (메뉴, 버튼 묶음, 카드 내부) | **Flex** |
| 행·열 격자 (카드 그리드, 페이지 전체 레이아웃) | **Grid** |

---

## 8. position — 겹치고 고정하기

| 값 | 기준 | 쓰임 |
|---|---|---|
| `static` | (기본) 문서 흐름대로 | — |
| `relative` | **원래 자리**에서 이동. 자리는 그대로 차지 | `absolute` 자식의 **기준점** 만들기 |
| `absolute` | 가장 가까운 **position이 지정된 조상** 기준. 흐름에서 빠짐 | 카드 위 배지, 드롭다운 |
| `fixed` | **화면(뷰포트)** 기준. 스크롤해도 고정 | 상단 고정 헤더, 플로팅 버튼 |
| `sticky` | 스크롤하다 **지정 위치에 닿으면** 고정 | 표 머리글, 섹션 제목 |

```css
.card { position: relative; }          /* 기준점 */
.card .badge {
  position: absolute;                  /* .card 기준으로 */
  top: 8px;
  right: 8px;                          /* 오른쪽 위 모서리에 */
}
```

`z-index`는 겹칠 때 **누가 위에 올지** 정하는 값이에요(클수록 위). position이 static이 아닌 요소에 적용돼요.

---

## 9. 단위

| 단위 | 기준 | 쓰임 |
|---|---|---|
| `px` | 고정 크기 | 테두리, 아주 작은 값 |
| `%` | 부모 크기 | 너비 |
| `rem` | **루트(html) 글자 크기** (기본 16px) | ✅ 글자 크기, 간격 |
| `em` | **자기 글자 크기** (`font-size`에 쓰면 부모 기준) | 버튼 안 여백 등 (중첩되면 계산이 꼬임) |
| `vw` / `vh` | 화면 너비 / 높이의 1% | 전체 화면 섹션 (`min-height: 100vh`) |

> [!tip] 왜 rem?
> 사용자가 브라우저 기본 글자 크기를 키우면(시력이 약한 사용자) `rem`으로 만든 화면은 **함께 커져요**. `px`은 그대로라 접근성이 떨어져요.

---

## 10. 반응형 디자인

**무엇?** 화면 크기에 따라 **배치가 알아서 바뀌는** 것. 미디어 쿼리로 "화면이 ○○px 이상이면 이렇게"를 적어요.

```css
/* 모바일 퍼스트: 작은 화면이 기본 */
.post-list {
  display: grid;
  grid-template-columns: 1fr;            /* 📱 1열 */
  gap: 16px;
}

@media (min-width: 768px) {             /* 태블릿 이상 */
  .post-list { grid-template-columns: repeat(2, 1fr); }
}

@media (min-width: 1024px) {            /* 데스크톱 이상 */
  .post-list { grid-template-columns: repeat(3, 1fr); }
}
```

**왜 모바일 퍼스트?** 작은 화면의 단순한 스타일을 기본으로 두고, 큰 화면에서 **추가만** 하는 게 코드가 짧고 덜 꼬여요.

> [!example] 직접 해보기
> 개발자 도구(F12)에서 `Ctrl + Shift + M`(Mac `⌘ + ⇧ + M`)을 누르면 휴대폰 화면으로 볼 수 있어요.

---

## 11. CSS 변수와 실무 작성 방식

**CSS 변수**(커스텀 속성)로 색·간격을 한 곳에서 관리해요. "메인 색 바꿔주세요" 요청에 **한 줄만** 고치면 돼요.

```css
:root {
  --color-primary: #2563eb;
  --spacing-md: 16px;
}
.button { background: var(--color-primary); padding: var(--spacing-md); }
```

React 프로젝트에서는 클래스 이름 충돌을 막기 위해 아래 중 하나를 골라요.

| 방식 | 특징 | 예시 |
|---|---|---|
| **CSS Modules** | `.title` → `Card_title__x8a2` 처럼 이름을 자동으로 고유하게. 추가 설치 없음(Vite 기본) | `import styles from './Card.module.css'` |
| **Tailwind CSS** | 미리 만든 작은 클래스를 조합 | `<div className="flex gap-4 p-4">` |
| **CSS-in-JS** | JS 안에서 CSS 작성 (styled-components, Emotion) | ``const Box = styled.div`padding: 16px;` `` |
| **UI 라이브러리** | 완성된 컴포넌트 묶음 (MUI, shadcn/ui) | `<Button variant="contained">` |

---

## 12. 🎤 면접 포인트

> [!question]- Q. 박스 모델과 box-sizing을 설명해주세요.
> 모든 요소는 content, padding, border, margin 4겹의 상자입니다. `box-sizing: content-box`(기본)는 width가 내용 영역만 가리켜 padding·border만큼 실제 크기가 커지고, `border-box`는 width에 padding·border가 포함되어 계산이 직관적이라 실무에서 전역으로 설정합니다.

> [!question]- Q. CSS 우선순위는 어떻게 결정되나요?
> `!important` > 인라인 스타일 > 명시도(id > class·속성·가상클래스 > 태그) 순이고, 명시도가 같으면 나중에 선언된 것이 적용됩니다. 유지보수를 위해 단일 클래스 선택자를 주로 쓰고 `!important`는 피합니다.

> [!question]- Q. Flexbox와 Grid의 차이는?
> Flexbox는 한 방향(행 또는 열)의 **1차원** 배치, Grid는 행과 열을 동시에 다루는 **2차원** 배치입니다. 메뉴·버튼 정렬은 Flex, 카드 격자나 페이지 레이아웃은 Grid가 적합합니다.

> [!question]- Q. position의 relative와 absolute 차이는?
> `relative`는 원래 자리를 유지한 채 그 위치 기준으로 이동하고, `absolute`는 문서 흐름에서 빠져 **가장 가까운 position 지정 조상** 기준으로 배치됩니다. 보통 부모에 relative, 자식에 absolute를 줘서 배지 같은 요소를 겹쳐 놓습니다.

> [!question]- Q. em과 rem의 차이는?
> `em`은 요소 자신의 글자 크기 기준이고(`font-size`에 쓰면 부모 기준) 중첩되면 값이 누적되며, `rem`은 루트(html) 글자 크기 기준이라 어디서든 일정합니다. 사용자의 브라우저 글꼴 설정을 따르므로 접근성 측면에서도 rem을 선호합니다.

---

## ✅ 셀프 체크

- [ ] `.card .title`과 `#main p` 중 누가 이기는지 계산할 수 있다
- [ ] `width: 200px; padding: 20px; border: 5px solid;`의 실제 너비를 box-sizing별로 말할 수 있다
- [ ] Flex로 요소를 가로·세로 가운데 정렬할 수 있다
- [ ] 배지를 카드 오른쪽 위에 겹쳐 놓는 CSS를 쓸 수 있다
- [ ] 모바일 1열 → 데스크톱 3열 그리드를 만들 수 있다

➡️ **다음:** [[04_JavaScript_기본]]
