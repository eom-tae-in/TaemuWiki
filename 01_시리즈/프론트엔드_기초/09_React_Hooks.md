# 09. React Hooks — useEffect · useRef · 메모이제이션 · Context

> [!abstract] 이 장에서 얻는 것
> - Hook이 무엇이고, **규칙이 왜 있는지**
> - **useEffect**: 언제 실행되고, cleanup은 왜 필요하고, **언제 쓰면 안 되는지**
> - **useRef**, **useMemo/useCallback/memo**, **useContext**
> - **커스텀 훅**으로 로직 재사용하기
>
> ⏱ 30분 · 이전: [[08_React_기본]]

---

## 1. Hook이란?

**무엇?** 함수 컴포넌트에 **state, 생명주기, Context 같은 React 기능을 "걸어(hook)" 쓰게 해주는 함수**예요. 이름이 모두 `use`로 시작해요.

### 규칙 2가지 (ESLint가 검사해줘요)

1. **컴포넌트(또는 커스텀 훅)의 최상위에서만** 호출 — `if`, `for`, 중첩 함수 안에서 ❌
2. **React 함수 안에서만** 호출 — 일반 JS 함수에서 ❌

**왜?** React는 훅을 **이름이 아니라 호출 순서**로 구분해요.

```text
렌더 1:  useState('')→ 칸① │ useState(0)→ 칸② │ useEffect→ 칸③
렌더 2:  useState('')→ 칸① │ useState(0)→ 칸② │ useEffect→ 칸③   ✅ 같은 순서 → 같은 칸

if 안에 훅이 있어서 렌더 2에서 첫 훅을 건너뛰면?
렌더 2:  useState(0) → 칸① 😱 (엉뚱한 state를 꺼냄)
```

---

## 2. useState 복습

[[08_React_기본#5. State — 컴포넌트의 기억]]에서 다뤘어요. 한 가지만 더:

```jsx
// 초깃값 계산이 무거우면 함수로 넘기기 → 첫 렌더에만 실행
const [todos, setTodos] = useState(() => JSON.parse(localStorage.getItem('todos')) ?? []);
```

---

## 3. useEffect — 렌더링 바깥 세상과 동기화하기 ⭐⭐

**무엇?** 렌더링이 끝난 뒤(화면에 반영된 뒤) 실행할 코드를 등록하는 훅이에요. **React 밖의 시스템**(브라우저 API, 타이머, 구독, 외부 라이브러리)과 컴포넌트를 맞춰주는 용도예요.

**왜 렌더링 중에 하면 안 될까?** 렌더링(컴포넌트 함수 실행)은 **순수한 계산**이어야 해요. 같은 props·state면 같은 JSX를 반환하고, 바깥 세상을 건드리지 않아야 React가 안전하게 여러 번 실행하거나 건너뛸 수 있어요. 바깥을 건드리는 일(**부수 효과, side effect**)은 렌더링이 끝난 뒤로 미뤄요.

![[useeffect-lifecycle.svg]]

```jsx
useEffect(() => {
  // ① effect: 렌더 후 실행할 일
  const conn = connect(roomId);

  // ② cleanup: 다음 effect 실행 전 / 컴포넌트가 사라질 때 정리
  return () => conn.disconnect();
}, [roomId]); // ③ 의존성 배열: 이 값이 바뀔 때만 다시 실행
```

| 의존성 배열 | 실행 시점 |
|---|---|
| `[roomId]` | 마운트 + **roomId가 바뀔 때마다** |
| `[]` | 마운트 때 **한 번** (cleanup은 언마운트 때) |
| 생략 | **매 렌더마다** (거의 안 씀) |

> [!info] 정확한 실행 시점
> effect는 **커밋(실제 DOM 반영) 이후**에 실행돼요. 보통은 브라우저가 화면을 그린 다음이지만, 클릭 같은 입력으로 생긴 업데이트에서는 그리기 전에 실행되기도 해요. 그리기 전에 **반드시** 실행돼야 하는 DOM 측정은 `useLayoutEffect`를 써요(드묾).

### cleanup이 왜 필요할까?

정리하지 않으면 **이벤트 리스너·타이머·연결이 계속 쌓여요**(메모리 누수, 중복 실행).

```jsx
useEffect(() => {
  const handleResize = () => setWidth(window.innerWidth);
  window.addEventListener('resize', handleResize);
  return () => window.removeEventListener('resize', handleResize); // ✅ 꼭 짝 맞추기
}, []);
```

> [!info] 개발 모드에서 effect가 두 번 실행돼요
> StrictMode는 일부러 **마운트 → cleanup → 다시 마운트**를 해서, cleanup을 빠뜨린 코드를 드러나게 해요. 정상이고, 배포 빌드에선 한 번만 실행돼요.

### 오래된 값(stale closure) 함정

```jsx
useEffect(() => {
  const id = setInterval(() => {
    // setSeconds(seconds + 1);      // ❌ 첫 렌더의 seconds(0)만 기억 → 계속 1
    setSeconds((prev) => prev + 1);  // ✅ 함수형 업데이트 → 항상 최신 값 기준
  }, 1000);
  return () => clearInterval(id);
}, []);
```

effect 함수는 **만들어진 렌더의 값을 클로저로 기억**해요. → [[05_JavaScript_핵심동작]]의 2번(클로저)

### useEffect가 정말 필요한가? (가장 흔한 과용)

```mermaid
flowchart TD
    Q1{{"props·state로<br>계산할 수 있는 값?"}} -->|예| A1["렌더 중에 그냥 계산<br>(무거우면 useMemo)"]
    Q1 -->|아니오| Q2{{"클릭·제출 같은<br>사용자 행동의 결과?"}}
    Q2 -->|예| A2["이벤트 핸들러에서 처리"]
    Q2 -->|아니오| Q3{{"서버 데이터 조회?"}}
    Q3 -->|예| A3["TanStack Query 같은<br>데이터 패칭 도구 (10장)"]
    Q3 -->|아니오| Q4{{"외부 시스템과 동기화?<br>구독·타이머·브라우저 API"}}
    Q4 -->|예| A4["✅ useEffect + cleanup"]
```

```jsx
// ❌ 계산 가능한 값을 effect + state로
const [fullName, setFullName] = useState('');
useEffect(() => setFullName(`${first} ${last}`), [first, last]);   // 렌더가 2번 일어남

// ✅ 그냥 계산
const fullName = `${first} ${last}`;
```

> [!warning] useEffect로 직접 데이터를 불러올 때의 문제
> 로딩·에러 state를 매번 직접 만들어야 하고, 캐시가 없고, **경쟁 상태(race condition)** 가 생겨요. id를 빠르게 1 → 2로 바꾸면 **1번 응답이 늦게 도착해 2번 화면을 덮어쓸** 수 있어요. 그래서 실무에선 TanStack Query 같은 도구를 써요. → [[10_React_실전_구조#6. TanStack Query — 서버 상태 전문 도구]]
> ```jsx
> // 직접 해야 한다면 최소한 이렇게 (오래된 응답 무시)
> useEffect(() => {
>   let ignore = false;
>   getPost(id).then((data) => { if (!ignore) setPost(data); });
>   return () => { ignore = true; };
> }, [id]);
> ```

---

## 4. useRef — 다시 그리지 않는 기억 + DOM 접근

**무엇?** `.current`에 값을 담아두는 상자예요. 값이 **렌더 사이에 유지**되지만, **바뀌어도 리렌더링이 안 돼요.**

```jsx
// ① DOM 요소에 직접 접근 (포커스, 스크롤, 크기 측정)
function SearchInput() {
  const inputRef = useRef(null);
  useEffect(() => {
    inputRef.current.focus();         // 화면에 나타나자마자 입력창에 포커스
  }, []);
  return <input ref={inputRef} />;
}

// ② 화면과 상관없는 값 보관 (타이머 id, 이전 값)
const timerRef = useRef(null);
const handleChange = () => {
  clearTimeout(timerRef.current);               // ref 읽기·쓰기는 렌더 중이 아니라
  timerRef.current = setTimeout(save, 1000);    // 이벤트 핸들러나 effect 안에서
};
```

| | 렌더 사이에 값 유지 | 바뀌면 리렌더 | 쓰임 |
|---|---|---|---|
| `useState` | ✅ | ✅ | 화면에 보이는 값 |
| `useRef` | ✅ | ❌ | DOM 참조, 타이머 id, 화면에 안 보이는 값 |
| `let` 변수 | ❌ (매번 초기화) | ❌ | 렌더 중 임시 계산 |

---

## 5. 메모이제이션 — useMemo · useCallback · memo

**무엇?** 이전 결과를 **기억해 두고 재사용**하는 최적화예요. 리렌더 때마다 함수 안의 모든 계산과 함수 생성이 다시 일어나기 때문이에요.

```jsx
// useMemo: "값"을 기억 — 무거운 계산
const sortedPosts = useMemo(
  () => [...posts].sort((a, b) => b.createdAt.localeCompare(a.createdAt)),
  [posts],                    // posts가 바뀔 때만 다시 계산
);

// useCallback: "함수"를 기억 — 같은 함수 참조 유지
const handleSelect = useCallback((id) => setSelectedId(id), []);

// memo: "컴포넌트"를 기억 — props가 같으면 리렌더 건너뜀
const PostCard = memo(function PostCard({ post, onSelect }) {
  /* ... */
});
```

| 도구 | 기억하는 것 | 언제 의미 있나 |
|---|---|---|
| `useMemo` | 계산 **결과값** | 정렬·필터가 실제로 무거울 때, 객체를 deps/props로 넘길 때 |
| `useCallback` | **함수** 참조 | `memo`된 자식에게 넘기거나 effect의 deps에 넣을 때 |
| `memo` | 컴포넌트 **렌더 결과** | 부모가 자주 리렌더되는데 props는 잘 안 바뀌는 무거운 자식 |

> [!warning] 남용하지 마세요
> - 자식에게 넘기려고 `useCallback`을 썼는데 자식이 `memo`가 아니면 **아무 효과가 없어요.** (effect 의존성 용도는 예외)
> - 메모이제이션 자체도 비용(비교, 메모리)이에요. **측정해서 느릴 때** 쓰세요.
> - **React Compiler**(2025년 10월 v1.0 출시)를 켜면 빌드 시점에 **자동으로 메모이제이션**해줘서, 손으로 쓸 일이 줄어드는 추세예요. 그래도 원리는 면접 단골이에요.

---

## 6. useContext — props 없이 값 내려주기

**무엇?** 트리 아래 어디서든 **props를 거치지 않고** 값을 꺼내 쓰는 방법이에요. 로그인 사용자, 테마, 언어처럼 **앱 전체가 아는 값**에 써요.

```jsx
// 1) 만들기
const AuthContext = createContext(null);

// 2) 공급하기 (Provider로 감싼 범위 안에서만 사용 가능)
function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const value = useMemo(() => ({ user, setUser }), [user]);
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
  // React 19부터는 <AuthContext value={value}>로 바로 써도 돼요 (.Provider는 추후 지원 중단 예정)
}

// 3) 꺼내 쓰기 (몇 단계 아래든 상관없이)
function Header() {
  const { user } = useContext(AuthContext);
  return <p>{user ? `${user.name}님` : '로그인'}</p>;
}
```

```mermaid
flowchart TD
    P["AuthProvider<br>value = { user }"] --> App
    App --> Layout
    Layout --> Header["Header<br>useContext로 user 읽음"]
    Layout --> Page
    Page --> Card["Card<br>(user 몰라도 됨)"]
    P -.->|props 전달 없이 바로| Header
```

> [!tip] ☕ 백엔드로 치면
> Spring의 **의존성 주입**과 비슷해요. 필요한 곳에서 "주입해줘"라고 하면, 가장 가까운 Provider(컨테이너)가 값을 넣어줘요.

> [!warning] Context의 한계
> Context 값이 바뀌면 그 Context를 **쓰는 컴포넌트가 전부 리렌더링**돼요. 자주 바뀌는 값(입력 중인 글자, 서버 데이터 목록)을 넣으면 앱 전체가 버벅여요. Context는 **자주 안 바뀌는 전역 값** 전용이고, 복잡한 전역 상태는 Zustand 같은 라이브러리를 써요. → [[10_React_실전_구조]]

---

## 7. 커스텀 훅 — 로직을 함수로 빼서 재사용

**무엇?** 다른 훅들을 조합해 만든 **`use`로 시작하는 내 함수**예요. UI가 아니라 **로직**을 재사용해요.

```jsx
// hooks/useDebounce.js — 입력이 멈추고 delay 뒤의 값을 돌려줌
function useDebounce(value, delay = 300) {
  const [debounced, setDebounced] = useState(value);

  useEffect(() => {
    const id = setTimeout(() => setDebounced(value), delay);
    return () => clearTimeout(id);           // 새 입력이 오면 이전 예약 취소
  }, [value, delay]);

  return debounced;
}

// 사용하는 쪽은 "어떻게"는 몰라도 됨
function PostSearch() {
  const [keyword, setKeyword] = useState('');
  const debouncedKeyword = useDebounce(keyword);       // 타이핑 멈추고 0.3초 뒤 값
  const { data } = usePosts({ keyword: debouncedKeyword });
  /* ... */
}
```

> [!info] 커스텀 훅은 "로직"을 공유하지 "state"를 공유하지 않아요
> 두 컴포넌트가 같은 `useDebounce`를 불러도 **각자 독립된 state**를 가져요. 같은 데이터를 공유하려면 state 끌어올리기, Context, 또는 TanStack Query 캐시를 써요.

> [!tip] ☕ 백엔드로 치면
> 컨트롤러에서 공통 로직을 **Service로 추출**하는 것과 같아요. 컴포넌트는 화면에 집중하고, "데이터를 어떻게 가져오고 가공하나"는 훅으로 빼요.

---

## 8. React 19에서 새로 생긴 것 (알아만 두기)

| API | 한 줄 설명 |
|---|---|
| `useActionState` | 폼 제출 같은 **액션**의 결과·진행 중 상태를 한 번에 관리 |
| `useOptimistic` | 서버 응답 전에 화면을 **먼저 바꿔 보여주기**(낙관적 업데이트) |
| `useFormStatus` | 상위 `<form>`이 제출 중인지 읽기 |
| `use` | Promise나 Context를 읽기 (조건문 안에서도 호출 가능한 예외적인 훅) |
| `ref`를 props로 | `forwardRef` 없이 함수 컴포넌트가 `ref`를 props로 받음 |

---

## 9. 🎤 면접 포인트

> [!question]- Q. Hook의 규칙과 그 이유는?
> 컴포넌트·커스텀 훅의 최상위에서만, React 함수 안에서만 호출해야 합니다. React는 훅의 state를 **호출 순서**로 식별하기 때문에, 조건문·반복문 안에서 호출해 순서가 바뀌면 엉뚱한 state가 연결됩니다.

> [!question]- Q. useEffect의 의존성 배열과 cleanup을 설명해주세요.
> 의존성 배열의 값이 바뀔 때만 effect가 다시 실행되며, `[]`면 마운트 시 한 번, 생략하면 매 렌더마다 실행됩니다. effect가 반환한 cleanup 함수는 다음 effect 실행 전과 언마운트 시 호출되어 구독·타이머·리스너를 정리해 메모리 누수와 중복 실행을 막습니다.

> [!question]- Q. useEffect를 쓰지 말아야 하는 경우는?
> props·state로 계산 가능한 값(렌더 중 계산), 사용자 이벤트에 대한 처리(이벤트 핸들러), 서버 데이터 조회(데이터 패칭 라이브러리 권장)입니다. useEffect는 외부 시스템과의 동기화에 쓰는 탈출구입니다.

> [!question]- Q. useMemo와 useCallback의 차이, 그리고 React.memo는?
> useMemo는 계산 **결과값**을, useCallback은 **함수 참조**를 의존성이 바뀌기 전까지 재사용합니다. React.memo는 props가 얕은 비교로 같으면 컴포넌트 리렌더를 건너뜁니다. useCallback은 memo된 자식에 넘기거나 effect 의존성으로 쓸 때 의미가 있고, 남용하면 오히려 비용이 늘어납니다.

> [!question]- Q. useRef와 useState의 차이는?
> 둘 다 렌더 사이에 값을 유지하지만, useState는 값이 바뀌면 리렌더링을 일으키고 useRef는 `.current`를 바꿔도 리렌더링이 없습니다. useRef는 DOM 접근이나 타이머 id처럼 화면에 영향 없는 값에 씁니다.

> [!question]- Q. Context API의 장단점은?
> props drilling 없이 트리 어디서든 값을 쓸 수 있어 로그인 정보·테마 같은 전역 값에 편리하지만, 값이 바뀌면 해당 Context를 쓰는 모든 컴포넌트가 리렌더링되어 자주 바뀌는 상태에는 부적합합니다. 그런 경우 Context를 쪼개거나 Zustand 같은 상태 라이브러리를 씁니다.

> [!question]- Q. 커스텀 훅은 언제 만드나요?
> 여러 컴포넌트에서 같은 상태 로직(데이터 조회, 디바운스, 폼 처리 등)이 반복될 때 훅으로 추출합니다. 컴포넌트는 UI에 집중하고 로직은 테스트·재사용이 쉬워집니다. 훅은 로직을 공유할 뿐 state는 호출마다 독립적입니다.

---

## ✅ 셀프 체크

- [ ] 훅을 `if` 안에서 부르면 안 되는 이유를 "호출 순서"로 설명할 수 있다
- [ ] `[]`, `[id]`, 생략의 차이를 말할 수 있다
- [ ] cleanup이 실행되는 두 시점을 말할 수 있다
- [ ] "이건 useEffect 말고 그냥 계산하면 된다"를 구분할 수 있다
- [ ] useRef가 리렌더를 일으키지 않는다는 걸 안다
- [ ] `useDebounce` 같은 커스텀 훅을 직접 만들 수 있다

➡️ **다음:** [[10_React_실전_구조]]
