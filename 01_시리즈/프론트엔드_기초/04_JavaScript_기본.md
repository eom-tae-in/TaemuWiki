# 04. JavaScript 기본 — Java 개발자가 헷갈리는 것 위주로

> [!abstract] 이 장에서 얻는 것
> - Java와 **이름만 비슷한** JavaScript의 핵심 차이
> - `const/let/var`, 타입, `===`, truthy/falsy
> - 함수·화살표 함수, 객체·배열 문법 (구조 분해, 스프레드, `?.`, `??`)
> - 배열 메서드(`map/filter/reduce`)와 **불변성** — React의 기초 체력
>
> ⏱ 30분 · 이전: [[03_CSS]]

---

## 1. Java vs JavaScript 한눈에

| | Java | JavaScript |
|---|---|---|
| 타입 | **정적** (컴파일 때 결정) | **동적** (실행 중 결정, 변수에 아무 값이나) |
| 실행 | 컴파일 → JVM | 브라우저/Node.js 엔진이 바로 실행 (JIT) |
| 함수 | 클래스 안의 메서드 | 함수가 **값**(1급 객체). 변수에 담고, 인자로 넘김 |
| 객체 | 클래스로 찍어냄 | `{}`로 **바로** 만듦 (클래스 없이도 OK) |
| 동시성 | 멀티 스레드 | **싱글 스레드** + 비동기 → [[05_JavaScript_핵심동작]] |
| 숫자 | `int`, `long`, `double`… | `number` 하나 (64비트 실수) + `bigint` |

> [!tip] ☕ 정적 타입이 그립다면
> 실무에서는 대부분 **TypeScript**(JS + 타입)를 써요. Java 개발자에게는 오히려 TS가 더 편해요. 다만 TS도 결국 JS로 변환되어 실행되므로, JS 동작 원리를 먼저 알아야 해요. → [[07_개발도구와_빌드#7. TypeScript — 타입을 더한 JavaScript]]

---

## 2. 변수: `const` · `let` · `var`

```js
const name = '태인';   // 재할당 불가 (기본으로 이걸 쓰기)
let count = 0;         // 재할당 가능 (바뀌어야 할 때만)
count = 1;
var old = '쓰지 마세요'; // 옛날 방식
```

| | `const` | `let` | `var` |
|---|---|---|---|
| 재할당 | ❌ | ✅ | ✅ |
| 스코프 | **블록** `{}` | **블록** `{}` | **함수** (if/for 블록을 무시) |
| 선언 전 사용 | 에러 (TDZ) | 에러 (TDZ) | `undefined` (조용히 통과 → 버그) |

> [!warning] `const`는 "값 불변"이 아니라 "재할당 불가"
> ```js
> const user = { name: '김' };
> user.name = '이';   // ✅ 가능 (객체 내부는 바뀜)
> user = {};          // ❌ TypeError (다른 객체로 교체는 불가)
> ```
> Java의 `final` 참조 변수와 똑같아요.

**호이스팅(Hoisting)이란?** JS 엔진은 코드를 실행하기 전에 선언을 먼저 훑어서 등록해요. 그래서 선언이 **끌어올려진(hoist)** 것처럼 보여요. `var`는 `undefined`로 초기화되어 선언 전에도 접근되고, `let/const`는 등록만 되고 초기화 전까지 **접근 금지 구간(TDZ, Temporal Dead Zone)** 에 있어서 에러가 나요.

```js
console.log(a); // undefined  ← var: 버그를 숨김
var a = 1;

console.log(b); // ReferenceError ← let: 실수를 바로 알려줌
let b = 2;
```

---

## 3. 타입

| 원시 타입 (7) | 예시 |
|---|---|
| `string` | `'안녕'`, `"hi"`, `` `템플릿 ${name}` `` |
| `number` | `42`, `3.14`, `NaN`, `Infinity` |
| `bigint` | `9007199254740993n` |
| `boolean` | `true`, `false` |
| `undefined` | "값이 아직 할당되지 않음" |
| `null` | "값이 **없음**을 의도적으로 표시" |
| `symbol` | 고유한 키 (거의 안 씀) |

그 외 **전부 객체**예요: `{}`, `[]`, 함수, `Date`, …

> [!warning] 알아두면 덜 당황하는 것들
> ```js
> typeof null        // 'object'  ← 언어 초기의 버그가 그대로 남은 것
> typeof []          // 'object'  → 배열 확인은 Array.isArray([])
> 0.1 + 0.2          // 0.30000000000000004 (Java double과 같은 이유)
> '5' + 1            // '51'  (문자열 이어붙이기)
> '5' - 1            // 4     (숫자로 변환)
> ```

### `==` vs `===`

```js
0 == '0'       // true  ← 타입을 멋대로 바꿔서 비교
0 === '0'      // false ← 타입까지 같아야 true
null == undefined   // true
null === undefined  // false
```

**규칙: 항상 `===` / `!==`를 쓰세요.** (ESLint가 잡아줘요)

### truthy / falsy

`if (값)`에서 **거짓으로 취급되는 값은 딱 8개**예요. 나머지는 전부 참이에요.

```js
false, 0, -0, 0n, '', null, undefined, NaN   // ← falsy
'0', 'false', [], {}                          // ← 모두 truthy! (빈 배열·객체도 참)
```

---

## 4. 함수

```js
// ① 함수 선언문
function add(a, b) {
  return a + b;
}

// ② 화살표 함수 (실무에서 가장 많이 씀)
const add2 = (a, b) => a + b;              // 한 줄이면 return 생략
const toObj = (id) => ({ id });            // 객체를 바로 반환할 땐 () 로 감싸기

// ③ 기본값 매개변수
const greet = (name = '손님') => `안녕하세요, ${name}님`;
```

**함수는 값이에요.** 변수에 담고, 다른 함수에 넘기고(콜백), 함수에서 반환할 수 있어요.

```js
const numbers = [3, 1, 2];
numbers.sort((a, b) => a - b);  // 정렬 기준 "함수"를 넘김
```

> [!tip] ☕ 백엔드로 치면
> Java의 람다 `(a, b) -> a - b`와 같아요. 차이는 JS는 `Comparator` 같은 **함수형 인터페이스가 필요 없다**는 것. 함수 자체가 객체예요.

> [!info] 화살표 함수 vs 일반 함수
> 문법만 짧은 게 아니라 **`this`가 다르게 동작**해요(화살표 함수는 자기 `this`가 없음). → [[05_JavaScript_핵심동작#3. this — 누가 불렀는지로 정해진다]]

---

## 5. 객체와 배열 — 매일 쓰는 문법 6가지

```js
const post = {
  id: 1,
  title: 'CORS 완전 정복',
  author: { name: '태인' },
  tags: ['브라우저', '보안'],
};
```

| 문법 | 코드 | 결과 / 뜻 |
|---|---|---|
| **구조 분해** (객체) | `const { title, id } = post;` | 필요한 속성만 꺼내 변수로 |
| **구조 분해** (배열) | `const [first, second] = post.tags;` | `'브라우저'`, `'보안'` |
| **스프레드** `...` | `const copy = { ...post, title: '수정' };` | 복사하면서 일부만 바꾼 **새 객체** |
| **나머지** `...` | `const { id, ...rest } = post;` | `id` 빼고 나머지를 `rest`로 |
| **옵셔널 체이닝** `?.` | `post.author?.name` | 중간이 `null/undefined`면 에러 대신 `undefined` |
| **널 병합** `??` | `post.likes ?? 0` | 왼쪽이 `null/undefined`일 때만 오른쪽 |
| **템플릿 리터럴** | `` `${title} (${author.name})` `` | 문자열 안에 값 넣기 |

> [!warning] `||` vs `??`
> ```js
> const count = 0;
> count || 10   // 10  ← 0을 falsy로 보고 버림 (버그!)
> count ?? 10   // 0   ← null/undefined일 때만 기본값
> (`||`는 falsy일 때, `??`는 `null`·`undefined`일 때 오른쪽!)
> ```

---

## 6. 배열 메서드 — Java Stream과 거의 같아요 ⭐

```js
const posts = [
  { id: 1, title: 'CSS 박스 모델', category: '프론트엔드', likes: 20 },
  { id: 2, title: 'Spring 트랜잭션', category: '백엔드', likes: 70 },
  { id: 3, title: 'React 렌더링', category: '프론트엔드', likes: 100 },
];

posts.filter((p) => p.category === '프론트엔드');   // [CSS 박스 모델, React 렌더링]
posts.map((p) => p.title);                          // ['CSS 박스 모델', 'Spring 트랜잭션', 'React 렌더링']
posts.find((p) => p.id === 2);                      // { id: 2, ... } (없으면 undefined)
posts.some((p) => p.likes > 50);                    // true
posts.reduce((sum, p) => sum + p.likes, 0);         // 190

// 체이닝
posts
  .filter((p) => p.category === '프론트엔드')
  .map((p) => p.title);                             // ['CSS 박스 모델', 'React 렌더링']
```

| JS | Java Stream | 반환 |
|---|---|---|
| `map` | `map` | **새 배열** (같은 길이) |
| `filter` | `filter` | **새 배열** (조건 통과한 것만) |
| `find` | `filter().findFirst()` | 요소 1개 or `undefined` |
| `some` / `every` | `anyMatch` / `allMatch` | boolean |
| `reduce` | `reduce` | 값 1개 |
| `includes` | `contains` | boolean |
| `forEach` | `forEach` | 없음 (부수효과용) |

> [!tip] React에서 가장 많이 쓰는 건 `map`과 `filter`
> 목록 화면 = `posts.map((p) => <PostCard key={p.id} post={p} />)` 이에요. → [[08_React_기본]]

---

## 7. 값 vs 참조, 그리고 불변성 ⭐

**무엇?** 원시 타입은 **값이 복사**되고, 객체·배열은 **주소(참조)가 복사**돼요. Java와 같아요.

```js
const a = { count: 1 };
const b = a;          // 주소만 복사 → 같은 객체를 가리킴
const c = { ...a };   // 새 객체를 만들어 내용 복사
b.count = 2;
console.log(a.count); // 2 😱 (a와 b는 같은 객체)
console.log(c.count); // 1   (c는 별개의 객체)
```

```mermaid
flowchart LR
    subgraph S["변수"]
        a["a"]
        b["b"]
        c["c (스프레드 복사)"]
    end
    subgraph H["메모리의 객체"]
        o1["{ count: 2 }"]
        o2["{ count: 1 }"]
    end
    a --> o1
    b --> o1
    c --> o2
```

**왜 중요할까?** React는 "**이전 객체와 새 객체가 같은 주소인가?**"(정확히는 `Object.is`, 객체라면 사실상 `===`)로 변경 여부를 빠르게 판단해요. 기존 객체를 직접 고치면 주소가 같아서 **변경을 눈치채지 못해요.** 그래서 항상 **새 객체/배열을 만들어서** 교체해요. 이게 **불변성(Immutability)** 이에요.

```js
// ❌ 원본 수정 (mutate)
todos.push(newTodo);
user.name = '이';

// ✅ 새로 만들기
const nextTodos = [...todos, newTodo];                  // 추가
const removed  = todos.filter((t) => t.id !== targetId); // 삭제
const updated  = todos.map((t) => (t.id === id ? { ...t, done: true } : t)); // 수정
const nextUser = { ...user, name: '이' };
```

### 얕은 복사 vs 깊은 복사

```js
const original = { name: '김', address: { city: '서울' } };

const shallow = { ...original };          // 1단계만 복사
shallow.address.city = '부산';
original.address.city;                    // '부산' 😱 (안쪽 객체는 공유)

const deep = structuredClone(original);   // 끝까지 전부 복사
```

---

## 8. 모듈: `import` / `export`

파일 하나 = 모듈 하나. 다른 파일에서 쓰려면 **내보내고(export) → 가져와요(import)**.

```js
// utils/format.js
export function formatDate(d) { /* ... */ }      // named export (여러 개 가능)
export const PAGE_SIZE = 20;

// components/Button.jsx
export default function Button() { /* ... */ }   // default export (파일당 1개)
```

```js
import Button from './components/Button';               // default: 이름 마음대로
import { formatDate, PAGE_SIZE } from './utils/format'; // named: 이름 정확히
import axios from 'axios';                              // npm 패키지
```

> [!tip] ☕ 백엔드로 치면
> Java의 `import com.example.util.DateUtils;`와 같아요. 차이는 `public`이 없고 **`export`한 것만 밖에서 보인다**는 것.

---

## 9. class는? (짧게)

JS에도 `class`가 있지만, 내부적으로는 **프로토타입**(객체가 다른 객체를 참조해 기능을 물려받는 방식)으로 동작해요. → [[05_JavaScript_핵심동작#4. 프로토타입 — JS식 상속 (짧게)]]

```js
class Counter {
  #count = 0;                 // # = private 필드
  increase() { this.#count += 1; return this.#count; }
}
```

요즘 React는 **함수 + 객체 리터럴** 위주라 class를 직접 쓸 일은 많지 않아요.

---

## 10. 🎤 면접 포인트

> [!question]- Q. var, let, const의 차이는?
> `var`는 함수 스코프이고 선언 전 접근 시 `undefined`가 되며 재선언도 됩니다. `let`·`const`는 블록 스코프이고 선언 전 접근 시 TDZ 때문에 에러가 납니다. `const`는 재할당이 불가하지만 객체 내부 값은 바꿀 수 있습니다. 기본은 `const`, 재할당이 필요할 때만 `let`을 씁니다.

> [!question]- Q. 호이스팅이란?
> 실행 전에 선언을 스코프 최상단에 등록하는 동작입니다. `var`와 함수 선언문은 초기화까지 되어 선언 전에도 접근되지만, `let`·`const`·`class`는 등록만 되고 초기화 전까지 TDZ에 있어 접근하면 ReferenceError가 납니다.

> [!question]- Q. `==`와 `===`의 차이는?
> `==`는 타입을 강제 변환한 뒤 비교하고, `===`는 타입과 값을 모두 비교합니다. 예측 불가능한 변환을 피하기 위해 `===`를 사용합니다.

> [!question]- Q. null과 undefined의 차이는?
> `undefined`는 변수가 선언됐지만 값이 할당되지 않은 상태(엔진이 넣는 값)이고, `null`은 "값이 없음"을 개발자가 **의도적으로** 넣은 값입니다.

> [!question]- Q. 얕은 복사와 깊은 복사의 차이는?
> 얕은 복사는 1단계만 새로 만들고 중첩 객체는 참조를 공유합니다(스프레드, `Object.assign`). 깊은 복사는 중첩 객체까지 모두 새로 만듭니다(`structuredClone`). React 상태를 바꿀 때는 바뀌는 경로의 객체를 모두 새로 만들어야 합니다.

> [!question]- Q. 불변성을 왜 지켜야 하나요? (React 관점)
> React는 이전 상태와 새 상태를 `Object.is`(대부분 `===`와 같은 참조 비교)로 비교해 변경을 감지합니다. 원본을 직접 수정하면 참조가 같아 변경을 감지하지 못해 화면이 갱신되지 않거나, 메모이제이션이 잘못 동작합니다. 그래서 스프레드·`map`·`filter`로 새 객체를 만들어 교체합니다.

---

## ✅ 셀프 체크

- [ ] `const` 객체의 속성을 바꿀 수 있는 이유를 설명할 수 있다
- [ ] `[] ? 'a' : 'b'`의 결과를 안다 (`'a'`)
- [ ] `count || 10`과 `count ?? 10`의 차이를 안다
- [ ] 배열에서 항목 추가·삭제·수정을 **원본을 건드리지 않고** 쓸 수 있다
- [ ] `filter → map` 체이닝으로 원하는 목록을 만들 수 있다

➡️ **다음:** [[05_JavaScript_핵심동작]]
