# 08. React 기본 — 컴포넌트 · props · state · 렌더링

> [!abstract] 이 장에서 얻는 것
> - React를 쓰는 이유: **선언형 UI** (`UI = f(state)`)
> - **컴포넌트, JSX, props, state** — React의 4가지 기본 재료
> - 화면이 **언제, 어떻게 다시 그려지는지** (리렌더링, Virtual DOM, 재조정)
> - **단방향 데이터 흐름**, `key`, 제어 컴포넌트
>
> ⏱ 35분 · 이전: [[07_개발도구와_빌드]]

---

## 1. React는 왜 쓸까 — 명령형 vs 선언형

**무엇?** React는 **화면(UI)을 컴포넌트 단위로 만드는 JavaScript 라이브러리**예요.

**왜?** DOM을 직접 다루면 "어떻게 바꿀지"를 하나하나 지시해야 해요(**명령형**). 화면이 복잡해지면 "지금 화면이 어떤 상태인지" 추적하기가 지옥이 돼요.

```js
// 😵 명령형 (바닐라 JS): 화면을 "어떻게" 바꿀지 직접 지시
let count = 0;
button.addEventListener('click', () => {
  count += 1;
  label.textContent = `count: ${count}`;
  if (count > 5) label.classList.add('warning');
  // 기능이 늘수록: 다른 곳 숫자도 바꾸고, 버튼도 비활성화하고, ...
});
```

```jsx
// 😌 선언형 (React): 상태가 이럴 때 화면은 "이렇다"만 선언
function Counter() {
  const [count, setCount] = useState(0);
  return (
    <>
      <p className={count > 5 ? 'warning' : ''}>count: {count}</p>
      <button onClick={() => setCount(count + 1)}>+1</button>
    </>
  );
}
```

> **`UI = f(state)`** — 화면은 상태를 넣으면 나오는 함수의 결과예요. 개발자는 **상태만 바꾸고**, DOM을 어떻게 고칠지는 React가 알아서 해요.

> [!tip] ☕ 백엔드로 치면
> Thymeleaf 템플릿에 Model을 넣으면 HTML이 나오죠? React 컴포넌트도 "템플릿 + 데이터 → 화면"이에요. 다른 점은 **데이터가 바뀌면 자동으로 다시 렌더링**된다는 것. 또, SQL처럼 "무엇을 원하는지"만 쓰고 "어떻게"는 엔진에 맡기는 **선언형**이라는 점도 같아요.

---

## 2. 컴포넌트 — 화면 조각을 돌려주는 함수

**무엇?** **JSX(화면 조각)를 반환하는 함수**예요. 레고 블록처럼 작게 만들어 조립해요.

```jsx
function PostCard({ title, author }) {   // 이름은 반드시 대문자로 시작 (PascalCase)
  return (
    <article className="card">
      <h3>{title}</h3>
      <p>{author}</p>
    </article>
  );
}

// 사용: HTML 태그처럼
<PostCard title="React 렌더링 정리" author="태인" />
```

```mermaid
flowchart TD
    App --> Header
    App --> PostListPage
    App --> Footer
    PostListPage --> SearchBar
    PostListPage --> CategoryTabs
    PostListPage --> PostList
    PostList --> C1["PostCard"]
    PostList --> C2["PostCard"]
    PostList --> C3["PostCard …"]
```

**왜 나눌까?** 재사용(카드 하나 만들어 100번 사용), 관심사 분리(각자 자기 일만), 테스트·수정 범위 축소.

---

## 3. JSX — JavaScript 안의 HTML 비슷한 문법

JSX는 HTML이 아니라 **JS 함수 호출로 변환되는 문법**이에요.

```jsx
<h1 className="title">안녕</h1>
// ↓ 빌드 도구가 변환
jsx('h1', { className: 'title', children: '안녕' })   // → 화면 설명용 JS 객체
```

| 규칙 | ✅ | ❌ |
|---|---|---|
| `{}` 안엔 JS **표현식** | `<p>{user.name}</p>`, `{count * 2}` | `{if (a) {...}}` (문장은 불가) |
| `class` → `className` | `<div className="box">` | `<div class="box">` |
| 이벤트·속성은 camelCase | `onClick`, `htmlFor`, `tabIndex` | `onclick`, `for` |
| 반드시 **하나의 부모**로 감싸기 | `<>…</>` (Fragment) | 형제 요소 두 개를 그냥 반환 |
| 모든 태그는 닫기 | `<img />`, `<input />` | `<img>` |
| style은 **객체** | `style={{ marginTop: 8 }}` | `style="margin-top: 8px"` |

---

## 4. Props — 부모가 건네주는 읽기 전용 값

**무엇?** 부모 컴포넌트가 자식에게 넘기는 값이에요. 함수의 **매개변수**예요.

```jsx
function Button({ children, variant = 'primary', onClick }) {  // 구조 분해 + 기본값
  return (
    <button type="button" className={variant} onClick={onClick}>
      {children}
    </button>
  );
}

<Button variant="secondary" onClick={handleSave}>저장</Button>
//                                               └ children: 태그 사이 내용
```

> [!warning] props는 읽기 전용
> 자식은 받은 props를 **절대 직접 수정하지 않아요** (`props.title = '...'` ❌). 바꾸고 싶으면 부모가 준 **함수를 호출해서 부모에게 요청**해요. → 7번

> [!tip] ☕ 백엔드로 치면
> 메서드 파라미터로 받은 **불변 DTO(record)** 예요. 함수(콜백)도 넘길 수 있다는 점이 다르죠 — 전략 패턴처럼 "이 일이 생기면 이걸 호출해"를 넘겨요.

---

## 5. State — 컴포넌트의 기억

**무엇?** 컴포넌트가 **기억하는 값**이고, **바뀌면 화면이 다시 그려지는** 값이에요.

```jsx
import { useState } from 'react';

function LikeButton() {
  const [liked, setLiked] = useState(false);
  //     ────  ────────           ─────
  //     현재값  바꾸는 함수         초깃값

  return (
    <button onClick={() => setLiked(!liked)}>
      {liked ? '♥ 좋아요 취소' : '♡ 좋아요'}
    </button>
  );
}
```

**왜 그냥 변수(`let liked`)는 안 될까?**
1. 컴포넌트는 렌더링마다 **함수가 처음부터 다시 실행**돼서 `let` 변수는 매번 초기화돼요.
2. 일반 변수를 바꿔도 React는 **다시 그려야 하는지 몰라요.** `setState`가 "다시 그려줘"라는 신호예요.

### state 규칙 3가지

```jsx
// ① 직접 수정 금지 → set 함수로 "새 값"을 넣기 (불변성)
❌ todos.push(newTodo);            ✅ setTodos([...todos, newTodo]);
❌ user.name = '이';               ✅ setUser({ ...user, name: '이' });

// ② state는 그 렌더의 "스냅샷" — set 직후에 바로 바뀌지 않아요
const handleClick = () => {
  setCount(count + 1);
  setCount(count + 1);
  setCount(count + 1);
  console.log(count);              // 여전히 0 (이번 렌더의 값)
};                                  // 결과: 1 증가 (셋 다 count=0을 보고 1로 설정)

// ③ 이전 값 기준으로 바꿀 땐 함수형 업데이트
setCount((prev) => prev + 1);      // 세 번 쓰면 3 증가
```

①이 왜 중요한지는 [[04_JavaScript_기본]]의 7번(값 vs 참조, 불변성)에서 다뤘어요. React는 **참조(주소)가 바뀌어야** 변경을 알아채요.

> [!info] 배칭(Batching)
> 한 이벤트 안에서 `set`을 여러 번 불러도 React는 **모아서 한 번만** 다시 그려요. 그래서 "setState는 비동기처럼 동작한다"고 말해요.

---

## 6. 렌더링 — 언제, 어떻게 다시 그려질까 ⭐⭐

![[react-rerender.svg]]

| 단계 | 하는 일 |
|---|---|
| **Trigger** | state가 바뀜 (`setCount`) |
| **Render** | 컴포넌트 **함수를 다시 호출**해 새 화면 설명(**Virtual DOM**)을 만듦 |
| **Reconcile** (재조정) | 이전 Virtual DOM과 **비교(diffing)** 해서 바뀐 곳을 찾음 |
| **Commit** | 바뀐 부분만 **실제 DOM에 반영** → 브라우저가 다시 그림 |

> [!info] "렌더링"이라는 말의 함정
> React에서 **렌더 = 컴포넌트 함수를 실행하는 것**이에요. 렌더가 일어나도 결과가 같으면 실제 DOM은 **전혀 안 바뀔 수 있어요.**

**Virtual DOM이란?** 화면 모양을 담은 **가벼운 JS 객체 트리**예요. 실제 DOM 조작은 비싸니까, 먼저 JS 객체끼리 비교해서 **꼭 필요한 변경만** 실제 DOM에 적용해요.

### 컴포넌트가 다시 렌더링되는 3가지 경우

1. **자기 state가 바뀔 때** (이전 값과 `Object.is`로 비교해 같으면 건너뜀)
2. **부모가 다시 렌더링될 때** — props가 그대로여도 자식은 기본적으로 같이 렌더링돼요 (막고 싶으면 `memo` → [[09_React_Hooks]])
3. **구독 중인 Context 값이 바뀔 때**

> "props가 바뀌어서"는 사실 2번(부모가 새 props로 다시 렌더링)의 결과예요.

---

## 7. 단방향 데이터 흐름과 상태 끌어올리기

![[props-down-events-up.svg]]

- **데이터는 위 → 아래**(props)로만 흘러요.
- 자식이 값을 바꾸려면 **부모가 내려준 함수를 호출**해요(이벤트는 아래 → 위).
- **형제끼리 같은 값**이 필요하면, 그 state를 **공통 부모로 끌어올려요**(Lifting State Up).

```jsx
function PostListPage() {
  const [category, setCategory] = useState('프론트엔드');   // 공통 부모가 소유

  return (
    <>
      <CategoryTabs selected={category} onSelect={setCategory} />
      <PostList category={category} />
    </>
  );
}
```

**왜 한 방향?** 값이 어디서 바뀌는지 **추적이 쉬워요.** 버그가 나면 "이 state를 가진 컴포넌트"만 보면 돼요.

> [!warning] Props Drilling
> 쓰지도 않는 중간 컴포넌트들이 props를 3~4단계 계속 전달만 하는 상황이에요. 컴포넌트 구성을 바꾸거나(children 활용), **Context**를 고려해요. → [[09_React_Hooks#6. useContext — props 없이 값 내려주기]]

---

## 8. 이벤트 처리

```jsx
function SearchBar({ onSearch }) {
  const handleSubmit = (event) => {
    event.preventDefault();          // 폼 기본 제출(새로고침) 막기
    onSearch(keyword);
  };
  return <form onSubmit={handleSubmit}>…</form>;
}
```

| ❌ 실수 | ✅ 고치기 | 이유 |
|---|---|---|
| `onClick={handleClick()}` | `onClick={handleClick}` | `()`를 붙이면 **렌더링 중에 바로 실행**돼요 |
| `onClick={onDelete(id)}` | `onClick={() => onDelete(id)}` | 인자가 필요하면 화살표 함수로 감싸기 |

이름 짓기 관례: 컴포넌트 **안의 함수는 `handle~`**, **props로 받는 함수는 `on~`**.

---

## 9. 조건부 렌더링과 리스트

```jsx
// 조건부
{isLoggedIn && <p>환영해요</p>}                  // 참일 때만
{isBookmarked ? '★' : '☆'}                       // 둘 중 하나
if (isLoading) return <Spinner />;               // 위에서 먼저 반환 (early return)

// 리스트: map + key
<ul>
  {posts.map((post) => (
    <li key={post.id}>{post.title}</li>
  ))}
</ul>
```

> [!warning] `&&` 앞에 숫자를 두지 마세요
> `{items.length && <List />}` — 길이가 0이면 화면에 **`0`이 찍혀요.** → `{items.length > 0 && <List />}`

### key는 왜 필요할까 ⭐

**무엇?** 리스트에서 각 항목을 구분하는 **고유한 이름표**예요. React는 key로 "이전 렌더의 어떤 항목이 지금의 어떤 항목인지" 짝을 맞춰요.

```text
[index를 key로 쓰다가 첫 번째 항목을 삭제하면]

삭제 전   key=0 'CSS 정리'  [입력칸: 메모A]     key=1 'JS 정리'  [입력칸: 메모B]
삭제 후   key=0 'JS 정리'   [입력칸: 메모A] 😱   ← React는 key=0을 "같은 항목"으로 보고
                                                    입력칸 상태를 그대로 재사용
```

- ✅ `key={post.id}` — 데이터의 **고유 id**
- ❌ `key={index}` — 순서가 바뀌거나 삭제·추가되면 상태가 엉뚱한 항목에 붙어요
- ❌ `key={Math.random()}` — 매번 바뀌어서 **매 렌더마다 전부 새로 만들어요**(느리고 상태 초기화)

---

## 10. 폼: 제어 컴포넌트 vs 비제어 컴포넌트

```jsx
// 제어(Controlled): 값의 주인 = React state
const [email, setEmail] = useState('');
<input value={email} onChange={(e) => setEmail(e.target.value)} />

// 비제어(Uncontrolled): 값의 주인 = DOM. 필요할 때 ref로 꺼냄
const emailRef = useRef(null);
<input ref={emailRef} defaultValue="" />
// 제출 시: emailRef.current.value
```

| | 제어 컴포넌트 | 비제어 컴포넌트 |
|---|---|---|
| 값 보관 | state | DOM |
| 장점 | 입력할 때마다 검증·포맷팅·조건부 버튼 활성화 쉬움 | 코드 간단, 입력마다 리렌더 없음 |
| 쓰임 | 대부분의 폼 | 파일 업로드, 단순 폼, 폼 라이브러리(React Hook Form) |

---

## 11. 🎤 면접 포인트

> [!question]- Q. React를 사용하는 이유는?
> 상태에 따라 화면이 어떻게 보여야 하는지만 **선언**하면 DOM 갱신은 React가 처리해서(`UI = f(state)`) 복잡한 UI의 상태 추적이 쉬워집니다. 컴포넌트 단위로 재사용·분리가 가능하고, 생태계가 크며, 단방향 데이터 흐름으로 데이터 변화를 예측하기 쉽습니다.

> [!question]- Q. Virtual DOM과 재조정(Reconciliation)을 설명해주세요.
> Virtual DOM은 UI 구조를 표현한 JS 객체 트리입니다. state가 바뀌면 컴포넌트를 다시 실행해 새 트리를 만들고, 이전 트리와 비교해 바뀐 곳을 찾는 과정이 재조정(Reconciliation), 그 변경만 실제 DOM에 반영하는 단계가 커밋(Commit)입니다. 재조정에서는 요소 타입이 다르면 하위 트리를 새로 만들고, 리스트는 key로 항목을 식별합니다.

> [!question]- Q. props와 state의 차이는?
> props는 부모가 넘겨주는 **읽기 전용** 입력값이고, state는 컴포넌트가 **스스로 소유하고 변경**하는 값입니다. 둘 다 바뀌면 리렌더링이 일어나며, 자식이 부모 데이터를 바꾸려면 props로 받은 콜백을 호출합니다.

> [!question]- Q. 컴포넌트는 언제 리렌더링되나요?
> 자신의 state가 바뀔 때, 부모가 리렌더링될 때(props가 같아도 기본적으로), 구독 중인 Context 값이 바뀔 때입니다. 불필요한 리렌더는 `memo`, state 위치 조정 등으로 줄입니다.

> [!question]- Q. 리스트에 key가 필요한 이유와 index를 쓰면 안 되는 이유는?
> React가 이전·다음 렌더에서 같은 항목을 식별해 재사용하기 위해서입니다. index를 쓰면 삭제·정렬·삽입 시 같은 index가 다른 데이터를 가리키게 되어, 컴포넌트 상태(입력값 등)가 엉뚱한 항목에 남거나 불필요한 재생성이 일어납니다. 고유하고 변하지 않는 id를 씁니다.

> [!question]- Q. setState를 연속으로 호출하면 왜 한 번만 반영되나요?
> state는 각 렌더 시점의 스냅샷이라, 같은 핸들러 안의 `count`는 모두 같은 값입니다. 또 React가 여러 업데이트를 모아 한 번에 처리(배칭)합니다. 이전 값 기준으로 누적하려면 `setCount(prev => prev + 1)` 형태의 함수형 업데이트를 씁니다.

> [!question]- Q. 제어 컴포넌트와 비제어 컴포넌트의 차이는?
> 제어 컴포넌트는 입력값을 React state로 관리하고 `value`+`onChange`로 동기화하며, 비제어 컴포넌트는 값을 DOM이 갖고 필요할 때 ref로 읽습니다. 실시간 검증이 필요하면 제어, 단순하거나 성능이 중요하면 비제어를 씁니다.

---

## ✅ 셀프 체크

- [ ] 명령형과 선언형의 차이를 코드 예시로 설명할 수 있다
- [ ] `let` 변수 대신 state를 써야 하는 이유 2가지를 말할 수 있다
- [ ] Render → Reconcile → Commit 흐름을 그림 없이 설명할 수 있다
- [ ] 형제 컴포넌트가 같은 값을 써야 할 때 어떻게 하는지 안다
- [ ] `onClick={handle()}`이 왜 버그인지 안다
- [ ] index key가 왜 위험한지 예시로 설명할 수 있다

➡️ **다음:** [[09_React_Hooks]]
