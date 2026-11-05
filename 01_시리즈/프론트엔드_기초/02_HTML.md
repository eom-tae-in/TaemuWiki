# 02. HTML — 화면의 뼈대

> [!abstract] 이 장에서 얻는 것
> - 태그·요소·속성이라는 **HTML의 문법**
> - HTML이 브라우저 안에서 **DOM 트리**가 되는 과정
> - **시맨틱 태그**를 써야 하는 이유, 블록 vs 인라인
> - 폼과 접근성 기본
>
> ⏱ 15분 · 이전: [[01_웹_동작_원리]]

---

## 1. HTML 문법: 태그 · 요소 · 속성

**무엇?** HTML(HyperText Markup Language)은 "이건 제목, 이건 링크"처럼 내용에 **이름표(태그)** 를 붙이는 언어예요. 프로그래밍 언어가 아니라 **마크업 언어**라서 계산이나 반복은 못 해요.

```text
     속성 이름     속성 값
	    │          │
   <a  href="https://example.com"  target="_blank">  예시 사이트   </a>
   └──────────── 여는 태그 ──────────────────────────┘ └─ 내용 ─┘ └닫는 태그┘
   └──────────────────────── 요소(element) 전체 ─────────────────────────┘
```

- **태그**: `<a>`, `</a>` 처럼 꺾쇠로 감싼 이름표
- **요소**: 여는 태그 + 내용 + 닫는 태그 전체
- **속성**: 태그에 붙이는 추가 정보 (`href`, `class`, `id`, `src` …)
- 내용이 없는 태그는 닫는 태그가 없어요: `<img src="logo.png" alt="로고">`, `<input>`, `<br>`

---

## 2. 기본 문서 구조

```html
<!DOCTYPE html>                 <!-- "최신 HTML5 규칙으로 읽어줘" -->
<html lang="ko">                <!-- 문서 언어: 스크린 리더·번역기가 사용 -->
  <head>                        <!-- 화면에 안 보이는 정보 -->
    <meta charset="UTF-8" />    <!-- 한글 깨짐 방지 -->
    <meta name="viewport" content="width=device-width, initial-scale=1.0" />
    <title>기술 블로그</title> <!-- 브라우저 탭 제목 -->
    <link rel="stylesheet" href="style.css" />
  </head>
  <body>                        <!-- 화면에 보이는 내용 -->
    <h1>기술 블로그</h1>
    <script type="module" src="main.js"></script>
  </body>
</html>
```

> [!warning] viewport 메타 태그를 빼먹지 마세요
> 없으면 모바일 브라우저가 화면을 "PC 크기(약 980px)로 그린 다음 축소"해서 글자가 깨알같이 보여요. 반응형 CSS도 제대로 동작하지 않아요. → [[03_CSS#10. 반응형 디자인]]

---

## 3. DOM — HTML이 객체가 된 것 ⭐

**무엇?** DOM(Document Object Model)은 브라우저가 HTML을 읽어서 만든 **트리 모양의 객체**예요. HTML은 "글자 파일"이고, DOM은 "메모리에 올라간 살아있는 객체"예요.

```html
<body>
  <header><h1>글 목록</h1></header>
  <main>
    <ul>
      <li>React 렌더링 정리</li>
      <li>CORS 완전 정복</li>
    </ul>
  </main>
</body>
```

```mermaid
flowchart TD
    body["body"] --> header["header"]
    body --> main["main"]
    header --> h1["h1"]
    h1 --> t1(["'글 목록'"])
    main --> ul["ul"]
    ul --> li1["li"]
    ul --> li2["li"]
    li1 --> t2(["'React 렌더링 정리'"])
    li2 --> t3(["'CORS 완전 정복'"])
```

**왜 중요할까?** JavaScript는 HTML 파일이 아니라 **DOM을 조작**해요. 버튼을 눌러 목록에 항목을 추가하면 DOM이 바뀌고, 브라우저가 그걸 다시 그려요. React도 결국 DOM을 바꾸는 도구예요.

> [!tip] ☕ 백엔드로 치면
> XML을 파싱해서 만든 **DOM 객체(org.w3c.dom.Document)** 와 같은 개념이에요. 실제로 이름도 같아요. "문서를 트리 객체로 만들고, 노드를 찾고(querySelector), 붙이고(appendChild), 지운다(remove)."

> [!example] 직접 해보기
> 아무 사이트에서 `F12` → **Elements** 탭에 보이는 것이 DOM이에요. 글자를 더블클릭해 고쳐보면 화면이 바로 바뀌어요(새로고침하면 원래대로). Console에서 아래도 실행해보세요.
> ```js
> document.querySelector('h1').textContent = 'DOM을 바꿨다!';
> document.body.style.background = 'lightyellow';
> ```

---

## 4. 블록 요소 vs 인라인 요소

| | 블록 (block) | 인라인 (inline) |
|---|---|---|
| 배치 | **한 줄을 통째로** 차지, 위→아래로 쌓임 | **글자처럼** 옆으로 흐름 |
| 너비·높이 지정 | 가능 | 무시됨 (내용만큼) |
| 대표 태그 | `div`, `p`, `h1~h6`, `ul`, `li`, `section`, `form` | `span`, `a`, `strong`, `em`, `img`*, `button`* |

\* `img`, `button`, `input`은 인라인처럼 흐르지만 크기 지정이 되는 **inline-block** 성격이에요. 배치는 CSS `display`로 언제든 바꿀 수 있어요. → [[03_CSS#5. display — 요소가 자리 잡는 방식]]

---

## 5. 시맨틱 태그 — 의미에 맞는 태그 고르기 ⭐

**무엇?** `div`처럼 의미 없는 상자 대신, **역할이 드러나는 태그**를 쓰는 거예요.

```text
┌───────────────── <header> 로고, 메뉴 ─────────────────┐
│  <nav> 전체 글 · 태그 · 북마크 </nav>                 │
├──────────────────────────────────────┬────────────────┤
│ <main> 페이지의 핵심 내용 (1개만)    │ <aside>        │
│   <section> 프론트엔드               │  인기 글       │
│     <article> 글 카드 1 </article>   │  (곁가지 정보) │
│     <article> 글 카드 2 </article>   │                │
│   </section>                         │                │
├──────────────────────────────────────┴────────────────┤
│ <footer> 회사 정보, 저작권                            │
└───────────────────────────────────────────────────────┘
```

| 태그 | 의미 |
|---|---|
| `header` / `footer` | 머리말 / 꼬리말 |
| `nav` | 주요 이동 메뉴 |
| `main` | 페이지의 핵심 내용 (페이지당 1개) |
| `section` | 주제별 묶음 (보통 제목 `h2`를 가짐) |
| `article` | 그 자체로 독립적인 콘텐츠 (게시글, 카드) |
| `aside` | 본문과 관련은 있지만 곁가지인 내용 |

**왜 쓸까?**
1. **접근성**: 화면을 못 보는 사용자의 스크린 리더가 "메뉴로 이동", "본문으로 이동"을 할 수 있어요.
2. **SEO**: 검색엔진이 어떤 게 핵심 내용인지 이해해요.
3. **가독성**: `<div class="header">`보다 `<header>`가 코드만 봐도 명확해요.

```html
❌ <div class="title" onclick="go()">글 보기</div>
✅ <h2>글 보기</h2>
✅ <button type="button">글 보기</button>
```

---

## 6. 자주 쓰는 태그 한 장 요약

| 분류 | 태그 | 메모 |
|---|---|---|
| 제목 | `h1` ~ `h6` | `h1`은 페이지에 1개, 순서대로(h2 → h3) 사용 |
| 글 | `p`, `strong`(중요), `em`(강조), `br` | 굵게 보이려고 `strong`을 쓰진 않아요. 모양은 CSS로 |
| 링크 | `<a href="...">` | 다른 페이지로 **이동** |
| 버튼 | `<button>` | 어떤 **동작** 실행 |
| 목록 | `ul`(순서 없음), `ol`(순서 있음), `li` | 메뉴도 보통 `ul` |
| 이미지 | `<img src alt>` | `alt` = 이미지를 못 볼 때 대신 읽히는 설명 |
| 표 | `table`, `thead`, `tbody`, `tr`, `th`, `td` | 표 형태 데이터에만 (레이아웃용 X) |
| 묶음 | `div`(블록), `span`(인라인) | 의미 없는 상자. 시맨틱 태그가 없을 때만 |

> [!warning] 링크 vs 버튼
> **이동하면 `<a>`, 동작하면 `<button>`.** "삭제", "저장", "모달 열기"는 버튼이에요. `<div onclick>`으로 만들면 Tab으로 포커스도 안 되고 Enter·Space도 안 먹어요. `<a href="#">`로 흉내 내면 키보드로 눌리긴 하지만, 스크린 리더가 '링크'로 읽고 Space로는 동작하지 않으며 주소에 `#`이 붙고 화면이 맨 위로 튀어요.

---

## 7. 폼(Form) — 사용자 입력 받기

```html
<form action="/api/login" method="post">
  <label for="email">이메일</label>
  <input id="email" name="email" type="email" required />

  <label for="pw">비밀번호</label>
  <input id="pw" name="password" type="password" minlength="8" required />

  <button type="submit">로그인</button>
</form>
```

| 포인트 | 설명 |
|---|---|
| `name` | 서버로 보낼 때의 **키 이름** (`email=...&password=...`) |
| `type` | `email`, `password`, `number`, `date`, `checkbox` 등 → 모바일 키패드·기본 검증이 달라짐 |
| `<label for="id">` | 라벨을 누르면 입력창에 포커스, 스크린 리더가 읽어줌 |
| `required`, `minlength` | 브라우저 기본 검증 |
| `<button>`의 기본 `type` | **`submit`** 이에요! 폼 안의 일반 버튼은 `type="button"`을 꼭 적기 |

> [!tip] ☕ 백엔드로 치면
> `name="email"` 이 컨트롤러의 `@RequestParam("email")`, 혹은 DTO 필드명과 매칭되는 키예요. React 앱에서는 보통 폼 기본 제출을 막고(`event.preventDefault()`), JS로 JSON을 만들어 API를 호출해요.

> [!warning] 프론트 검증은 "편의", 서버 검증은 "필수"
> `required`나 JS 검증은 개발자 도구로 쉽게 우회돼요. **최종 검증은 항상 서버(@Valid)에서.** 프론트 검증은 사용자를 빨리 안내하기 위한 UX예요.

---

## 8. 접근성(a11y) 기본 5가지

**접근성**(Accessibility, 줄여서 a11y)은 장애가 있거나, 마우스 없이 키보드만 쓰거나, 느린 환경의 사용자도 **똑같이 쓸 수 있게** 만드는 거예요.

1. 이미지에 `alt` (장식용 이미지면 `alt=""`)
2. 입력창에 `<label>`
3. 클릭되는 건 `<button>` / `<a>` (div 금지)
4. 아이콘만 있는 버튼엔 이름: `<button aria-label="닫기">✕</button>`
5. 시맨틱 태그와 올바른 제목 순서 (`h1 → h2 → h3`)

---

## 9. 🎤 면접 포인트

> [!question]- Q. 시맨틱 태그란 무엇이고 왜 사용하나요?
> 요소의 **의미와 역할**을 나타내는 태그(`header`, `nav`, `main`, `article` 등)입니다. 스크린 리더가 구조를 이해할 수 있어 **접근성**이 좋아지고, 검색엔진이 핵심 내용을 파악해 **SEO**에 유리하며, 코드 **가독성**도 높아집니다.

> [!question]- Q. DOM이 무엇인가요?
> 브라우저가 HTML을 파싱해 만든 **트리 구조의 객체 모델**입니다. JavaScript는 DOM API로 노드를 찾고, 추가·수정·삭제해 화면을 바꿉니다. HTML은 초기 설계도, DOM은 현재 상태라고 볼 수 있습니다.

> [!question]- Q. 블록 요소와 인라인 요소의 차이는?
> 블록 요소는 한 줄 전체를 차지하고 위아래로 쌓이며 너비·높이를 지정할 수 있습니다. 인라인 요소는 내용만큼만 차지하며 옆으로 흐르고 너비·높이 지정이 적용되지 않습니다. CSS `display`로 바꿀 수 있습니다.

> [!question]- Q. 웹 접근성을 위해 신경 쓰는 것은?
> 이미지 `alt`, 입력창 `label`, 클릭 요소에 `button`/`a` 사용, 아이콘 버튼의 `aria-label`, 시맨틱 태그와 제목 순서, 충분한 색 대비, 키보드만으로 조작 가능한지 확인합니다.

---

## ✅ 셀프 체크

- [ ] HTML 파일과 DOM의 차이를 말할 수 있다
- [ ] `div` 대신 쓸 수 있는 시맨틱 태그 5개를 말할 수 있다
- [ ] `<a>`와 `<button>`을 언제 쓰는지 구분할 수 있다
- [ ] 폼 안 버튼의 기본 `type`이 `submit`이라는 걸 기억한다

➡️ **다음:** [[03_CSS]]
