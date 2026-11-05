# 05. JavaScript 핵심 동작 — 클로저 · this · 이벤트 루프

> [!abstract] 이 장에서 얻는 것
> - **스코프와 클로저**: 함수가 변수를 "기억"하는 원리
> - **this**: Java와 완전히 다르게 정해지는 이유
> - **싱글 스레드 + 이벤트 루프**: JS가 멈추지 않고 비동기를 처리하는 방법
> - **Promise / async-await**, DOM **이벤트 전파**와 위임, debounce·throttle
>
> ⏱ 40분 · 이전: [[04_JavaScript_기본]] · 면접에서 **가장 많이 묻는 장**이에요.

---

## 1. 스코프 — 변수가 보이는 범위

**무엇?** 변수에 접근할 수 있는 범위예요. 안쪽에서는 바깥 변수가 보이지만, 바깥에서는 안쪽 변수가 안 보여요.

```js
const app = '블로그앱';              // 전역 스코프

function outer() {
  const user = '태인';            // outer 함수 스코프

  function inner() {
    const page = 1;               // inner 함수 스코프
    console.log(app, user, page); // ✅ 안쪽에서 바깥은 다 보임
  }
  inner();
  // console.log(page);           // ❌ 바깥에서 안쪽은 안 보임
}
```

```mermaid
flowchart LR
    I["inner 스코프<br>page"] -->|없으면 바깥으로| O["outer 스코프<br>user"] -->|없으면 바깥으로| G["전역 스코프<br>app"] -->|없으면| E["ReferenceError"]
```

이렇게 안 → 밖으로 찾아 나가는 연결을 **스코프 체인**이라고 해요.

**렉시컬 스코프**: 스코프는 함수를 **어디서 호출했는지가 아니라, 어디에 작성(정의)했는지**로 정해져요. 이게 다음의 클로저로 이어져요.

---

## 2. 클로저 — 함수는 태어난 곳을 기억한다 ⭐

**무엇?** 함수가 **자신이 만들어진 환경(바깥 변수)을 기억**해서, 바깥 함수가 끝난 뒤에도 그 변수에 접근할 수 있는 것이에요.

![[closure.svg]]

**왜 필요할까?**
- **상태 숨기기(캡슐화)**: `count`는 `counter()`로만 바꿀 수 있어요. 밖에서 `count = 999` 같은 조작이 불가능해요(Java의 `private` 필드 역할).
- **콜백에 값 들고 가기**: `setTimeout`, 이벤트 리스너 콜백이 나중에 실행될 때도 만들어질 때의 변수를 써요.
- **React 훅의 기반**: 컴포넌트 안의 이벤트 핸들러는 그 렌더 시점의 state를 클로저로 기억해요. → [[08_React_기본#5. State — 컴포넌트의 기억]]

> [!warning] 클로저 함정: 오래된 값(stale closure)
> 클로저는 **만들어질 때의 값**을 봐요. React에서 `setInterval` 안에서 state를 읽으면 계속 처음 값만 보이는 버그가 대표적이에요. 해결책은 [[09_React_Hooks]]에서 다뤄요.

---

## 3. this — 누가 불렀는지로 정해진다

**무엇?** Java의 `this`는 항상 "그 객체 자신"이지만, JS의 `this`는 **함수가 호출되는 방식**에 따라 매번 달라져요.

| 호출 방식 | `this` | 예시 |
|---|---|---|
| 객체의 메서드로 호출 | 점(`.`) 앞의 객체 | `user.hello()` → `user` |
| 그냥 함수로 호출 | strict·모듈: `undefined` / 비엄격: 전역 객체(`window`) | `hello()` |
| `new`로 호출 | 새로 만들어진 객체 | `new User()` |
| `call` / `apply` / `bind` | 직접 지정한 값 | `hello.call(admin)` |
| **화살표 함수** | **자기 `this`가 없음 → 바깥의 `this`** | 콜백 안에서 유용 |

```js
const user = {
  name: '태인',
  hello() {
    return `안녕, ${this.name}`;
  },
};

user.hello();          // '안녕, 태인'  ← 점 앞의 user가 this
const fn = user.hello;
fn();                  // ❌ 점 없이 불러서 this를 잃어버림
                       //    strict·모듈: this=undefined → TypeError
                       //    콘솔(비엄격): this=window → '안녕, ' 출력
```

```js
const timer = {
  seconds: 0,
  start() {
    setInterval(() => {
      this.seconds += 1;  // ✅ 화살표 함수 → start()의 this(timer)를 그대로 씀
    }, 1000);
  },
};
```

> [!tip] 실무 요약
> React 함수 컴포넌트에서는 `this`를 거의 안 써요. "콜백은 화살표 함수로 쓴다"만 기억해도 대부분 해결돼요. 다만 **면접에서는 위 표를 그대로 묻습니다.**

---

## 4. 프로토타입 — JS식 상속 (짧게)

JS 객체는 숨겨진 링크 `[[Prototype]]`로 **다른 객체를 가리키고**, 자기에게 없는 속성은 그쪽에서 찾아요.

```js
const arr = [1, 2, 3];
arr.map((n) => n * 2);   // arr 자체엔 map이 없음 → Array.prototype에서 찾아서 실행
```

```mermaid
flowchart LR
    A["arr<br>[1, 2, 3]"] -->|"[[Prototype]]"| B["Array.prototype<br>map, filter, push…"] -->|"[[Prototype]]"| C["Object.prototype<br>toString, hasOwnProperty…"] --> D["null (끝)"]
```

`class` 문법도 내부적으로는 이 **프로토타입 체인**으로 동작해요(문법 설탕). Java처럼 클래스를 "복사"하는 게 아니라 "**위임(링크로 찾아가기)**" 하는 방식이에요.

---

## 5. 싱글 스레드와 비동기

**무엇?** JS는 **한 번에 한 가지 일만** 하는 싱글 스레드 언어예요.

> [!tip] ☕ 백엔드로 치면
> Spring MVC(Tomcat)는 요청마다 **스레드를 하나씩** 줘서, 한 스레드가 DB를 기다리며 멈춰 있어도(블로킹) 다른 요청은 다른 스레드가 처리해요. 브라우저의 JS는 스레드가 **딱 하나**예요. 이 하나가 멈추면 **클릭·스크롤·화면 그리기까지 전부 멈춰요.**

```js
// ❌ 3초 동안 페이지가 완전히 얼어요 (버튼도, 스크롤도 안 됨)
const start = Date.now();
while (Date.now() - start < 3000) {}
```

**그럼 서버 응답(1초)을 어떻게 기다릴까?** 기다리는 일은 **브라우저(Web API)에 맡기고**, JS는 다른 일을 하다가, 끝나면 **콜백을 받아** 처리해요.

> 🧑‍🍳 **1인 카페 사장님** 비유: 커피 머신(브라우저)에 추출을 맡기고, 그동안 다음 손님 주문을 받아요. 머신이 "띵!" 하면(콜백) 커피를 건네요. 사장님이 머신 앞에서 멍하니 기다리면(블로킹) 가게가 멈춰요.

---

## 6. 이벤트 루프 — 비동기 처리 순서 ⭐⭐

![[event-loop.svg]]

| 구성 요소 | 하는 일 |
|---|---|
| **Call Stack** | 지금 실행 중인 함수들. 한 번에 하나씩 |
| **Web APIs** | 브라우저가 대신 처리하는 일 (타이머, 네트워크, 이벤트 감지) |
| **Microtask Queue** | `Promise.then/catch/finally`, `await` 다음 코드 |
| **Task Queue** (매크로태스크) | `setTimeout`, `setInterval`, 클릭 같은 이벤트 콜백 |
| **Event Loop** | 콜 스택이 비면 큐에서 다음 일을 꺼내 넣는 관리자 |

**규칙 한 줄:** 콜 스택이 비면 → **마이크로태스크 큐를 전부** 비우고 → (필요하면 화면 렌더링) → **태스크 큐에서 하나** 꺼내 실행 → 반복.

그래서 `setTimeout(..., 0)`은 "0초 뒤 실행"이 아니라 **"지금 하던 일과 Promise 처리가 다 끝난 뒤 실행"** 이에요.

> [!example]- 🧩 퀴즈: 출력 순서는? (클릭해서 정답 확인)
> ```js
> console.log('A');
> setTimeout(() => console.log('B'), 0);
> (async () => {
>   console.log('C');
>   await null;
>   console.log('D');
> })();
> console.log('E');
> ```
> **정답: A → C → E → D → B**
> - `A`: 동기 코드
> - `C`: async 함수도 **첫 `await` 전까지는 동기적으로** 바로 실행
> - `E`: 동기 코드
> - `D`: `await` 뒤의 코드는 **마이크로태스크**
> - `B`: `setTimeout`은 **태스크** → 가장 나중

---

## 7. Promise — "나중에 결과를 줄게"라는 약속

**무엇?** 비동기 작업의 **미래 결과를 담는 객체**예요. 상태는 셋 중 하나예요.

```mermaid
stateDiagram-v2
    [*] --> pending: fetch() 등 비동기 시작
    pending --> fulfilled: 성공 resolve(값)
    pending --> rejected: 실패 reject(에러)
    fulfilled --> [*]: then 콜백 실행
    rejected --> [*]: catch 콜백 실행
```

```js
fetch('/api/posts')                  // Promise 반환
  .then((res) => res.json())            // 성공하면 다음 단계로
  .then((data) => console.log(data))
  .catch((err) => console.error(err))   // 어느 단계에서든 실패하면 여기로
  .finally(() => console.log('끝'));    // 성공/실패 상관없이
```

| 여러 Promise 다루기 | 동작 | 쓰임 |
|---|---|---|
| `Promise.all([...])` | **모두** 성공하면 결과 배열, 하나라도 실패하면 즉시 실패 | 화면에 필요한 API 여러 개 동시 호출 |
| `Promise.allSettled([...])` | 성공·실패 상관없이 **전부 끝날 때까지** 기다림 | 일부 실패해도 나머지는 보여줄 때 |
| `Promise.race([...])` | **가장 먼저** 끝난 것 | 타임아웃 구현 |
| `Promise.any([...])` | **가장 먼저 성공**한 것 | 여러 서버 중 빠른 곳 |

> [!tip] ☕ 백엔드로 치면
> `CompletableFuture`와 거의 같아요. `then` ≈ `thenApply/thenCompose`, `catch` ≈ `exceptionally`, `Promise.all` ≈ `CompletableFuture.allOf`.

---

## 8. async / await — Promise를 동기 코드처럼

**무엇?** Promise를 `.then` 체인 대신 **위에서 아래로 읽히게** 쓰는 문법이에요. 동작은 똑같아요.

```js
async function loadPost(id) {        // async 함수는 항상 Promise를 반환
  try {
    const res = await fetch(`/api/posts/${id}`); // 결과가 올 때까지 "이 함수만" 잠시 멈춤
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    return await res.json();
  } catch (error) {
    console.error('불러오기 실패', error);
    throw error;                        // 호출한 쪽에서도 알 수 있게 다시 던지기
  }
}
```

> [!info] await는 스레드를 막지 않아요
> `await`는 **그 async 함수의 남은 부분**을 마이크로태스크로 미뤄두고 빠져나와요. 그동안 JS는 클릭 처리, 화면 그리기 같은 다른 일을 계속해요.

```js
// ❌ 서로 상관없는 요청을 순서대로 → 1초 + 1초 = 2초
const user = await getUser();
const posts = await getPosts();

// ✅ 동시에 출발 → 약 1초
const [user2, posts2] = await Promise.all([getUser(), getPosts()]);
```

> [!warning] 자주 하는 실수
> - `await`를 빼먹으면 값 대신 **Promise 객체**가 들어와요 (`Promise {<pending>}`).
> - `array.forEach(async (x) => await ...)`는 **기다려주지 않아요.** 순서대로면 `for...of`, 동시에면 `Promise.all(array.map(...))`.

---

## 9. DOM 이벤트 — 전파와 위임

```js
const button = document.querySelector('#save');

button.addEventListener('click', (event) => {
  event.preventDefault();      // 기본 동작 막기 (폼 제출, 링크 이동 등)
  console.log(event.target);   // 실제로 클릭된 요소
});
```

**이벤트 전파**: 버튼을 클릭하면 이벤트는 버튼에서만 끝나지 않고, **위에서 내려왔다가(캡처링) 다시 올라가요(버블링).**

![[event-bubbling.svg]]

| 용어 | 뜻 |
|---|---|
| `event.target` | 이벤트가 **처음 발생한** 요소 (실제로 클릭한 것) |
| `event.currentTarget` | 지금 리스너가 **붙어 있는** 요소 |
| `stopPropagation()` | 전파를 여기서 멈춤 (꼭 필요할 때만) |
| `preventDefault()` | 브라우저 **기본 동작**만 막음 (전파는 계속) |

**이벤트 위임(Delegation)**: 버튼 100개에 리스너 100개를 붙이는 대신, **부모 하나에** 붙이고 `event.target`으로 구분해요. 나중에 추가된 버튼도 자동으로 처리돼요.

```js
document.querySelector('#list').addEventListener('click', (event) => {
  const button = event.target.closest('button[data-id]');
  if (!button) return;                 // 버튼이 아닌 곳을 클릭했으면 무시
  deletePost(button.dataset.id);     // <button data-id="3"> → '3'
});
```

> [!info] React도 이벤트 위임을 써요
> `onClick`을 1,000개 써도 React는 내부적으로 **루트 요소 하나**에 리스너를 달아 처리해요.

---

## 10. debounce vs throttle — 이벤트 폭주 막기

검색창 입력, 스크롤, 창 크기 변경은 **1초에 수십 번** 이벤트가 발생해요. 매번 API를 부르면 서버가 힘들어요.

```text
입력 이벤트:  ●●●●●●●●●●●●●●●●●●●  (멈춤) ...........
debounce   :                                  ◆      ← 입력이 멈추고 300ms 뒤 딱 1번
throttle   :  ◆         ◆         ◆                  ← 300ms마다 최대 1번씩
```

| | debounce | throttle |
|---|---|---|
| 동작 | 마지막 이벤트 후 **일정 시간 조용하면** 1번 | **일정 간격마다** 최대 1번 |
| 예시 | 검색어 자동완성, 입력 검증 | 스크롤 위치 감지, 무한 스크롤 |

```js
// debounce = 클로저 + setTimeout 조합 (앞에서 배운 개념이 다 들어있어요)
function debounce(fn, delay) {
  let timerId;                          // 클로저로 기억
  return (...args) => {
    clearTimeout(timerId);              // 이전 예약 취소
    timerId = setTimeout(() => fn(...args), delay);
  };
}

const search = debounce((keyword) => fetchPosts(keyword), 300);
input.addEventListener('input', (e) => search(e.target.value));
```

---

## 11. 🎤 면접 포인트

> [!question]- Q. 클로저란 무엇이고 어디에 쓰나요?
> 함수가 자신이 **정의된 렉시컬 환경**을 기억해서, 바깥 함수가 끝난 뒤에도 그 변수에 접근할 수 있는 것입니다. 상태를 외부에서 직접 못 바꾸게 숨기는 캡슐화, debounce 같은 유틸, 콜백에서 값 유지 등에 쓰이고, React 훅과 이벤트 핸들러도 클로저로 렌더 시점의 값을 기억합니다.

> [!question]- Q. this는 어떻게 결정되나요?
> 함수가 **호출되는 방식**으로 결정됩니다. 메서드 호출이면 점 앞의 객체, 일반 함수로 호출하면 strict 모드(ES 모듈·class 포함)에선 undefined, 비엄격 모드에선 전역 객체(브라우저는 window), `new`면 새 객체, `call/apply/bind`면 지정한 값입니다. 화살표 함수는 자신의 this가 없어 **정의된 위치의 바깥 this**를 사용합니다.

> [!question]- Q. 이벤트 루프를 설명해주세요.
> JS는 싱글 스레드라 콜 스택에서 한 번에 하나씩 실행합니다. 타이머·네트워크 같은 비동기 작업은 브라우저 Web API가 처리하고, 완료된 콜백은 큐에 들어갑니다. 이벤트 루프는 콜 스택이 비면 **마이크로태스크 큐(Promise)를 모두** 처리한 뒤, **태스크 큐(setTimeout 등)에서 하나**를 꺼내 실행하는 과정을 반복합니다.

> [!question]- Q. setTimeout(fn, 0)과 Promise.then 중 무엇이 먼저 실행되나요?
> Promise.then이 먼저입니다. Promise 콜백은 **마이크로태스크**, setTimeout 콜백은 **태스크(매크로태스크)** 이고, 이벤트 루프는 마이크로태스크 큐를 먼저 비우기 때문입니다.

> [!question]- Q. Promise와 async/await의 차이는?
> async/await는 Promise 위에서 동작하는 문법으로, 동작은 같지만 비동기 코드를 동기 코드처럼 위에서 아래로 읽히게 해주고 `try/catch`로 에러를 처리할 수 있습니다. 서로 독립적인 요청은 `await`를 연달아 쓰지 말고 `Promise.all`로 병렬 처리합니다.

> [!question]- Q. 이벤트 버블링과 이벤트 위임이란?
> 버블링은 자식에서 발생한 이벤트가 부모 → 조상으로 전파되는 것입니다(그 전에 위에서 아래로 내려오는 캡처링 단계가 있음). 이벤트 위임은 이 특성을 이용해 부모 하나에 리스너를 달고 `event.target`으로 실제 대상을 구분하는 기법으로, 리스너 수를 줄이고 동적으로 추가된 요소도 처리할 수 있습니다.

> [!question]- Q. debounce와 throttle의 차이는?
> debounce는 이벤트가 멈춘 뒤 일정 시간이 지나면 **마지막 한 번**만 실행하고(검색 자동완성), throttle은 **일정 간격마다 최대 한 번** 실행합니다(스크롤 처리).

---

## ✅ 셀프 체크

- [ ] `makeCounter` 예제가 왜 1, 2를 출력하는지 그림 없이 설명할 수 있다
- [ ] `const fn = user.hello; fn();`이 왜 실패하는지 안다
- [ ] 퀴즈(A C E D B)의 순서를 이유와 함께 말할 수 있다
- [ ] 독립적인 API 두 개를 `Promise.all`로 동시에 호출할 수 있다
- [ ] `target`과 `currentTarget`의 차이를 안다

➡️ **다음:** [[06_브라우저_통신과_보안]]
