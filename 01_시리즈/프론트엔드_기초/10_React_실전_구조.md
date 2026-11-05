# 10. React 실전 구조 — 라우팅 · API · 상태 관리

> [!abstract] 이 장에서 얻는 것
> - 실제 프로젝트의 **레이어 구조와 폴더 구조** (Spring 레이어와 비교)
> - **React Router**로 페이지 나누기, SPA 배포 시 **새로고침 404** 문제
> - **axios 인스턴스 + 인터셉터**로 API 계층 만들기
> - "이 값은 어디에 둘까?" — **상태 관리 지도**와 **TanStack Query**
> - 화면의 **4가지 상태**와 코드 작성 규칙
>
> ⏱ 35분 · 이전: [[09_React_Hooks]] · 예시는 "기술 블로그(게시글·북마크)" 기준이에요.

---

## 1. 전체 구조 한눈에

```mermaid
flowchart TD
    Page["Page<br>PostListPage<br>화면 조립 + 훅 호출"] --> Comp["Component<br>PostList, PostCard<br>받은 데이터를 보여주기만"]
    Page --> Hook["Custom Hook<br>usePosts<br>로딩·에러·캐시 (TanStack Query)"]
    Hook --> Api["API 함수<br>getPosts<br>어느 주소로 어떻게 요청할지"]
    Api --> Inst["axiosInstance<br>baseURL · 토큰 첨부 · 공통 에러 처리"]
    Inst --> Server[("Spring Boot API")]

    classDef ui fill:#F3F0FF,stroke:#7048E8,color:#1F2328
    classDef logic fill:#E7F0FF,stroke:#2F6FEB,color:#1F2328
    classDef net fill:#FFF0E6,stroke:#E8590C,color:#1F2328
    class Page,Comp ui
    class Hook logic
    class Api,Inst net
```

> [!tip] ☕ 백엔드 레이어와 비교
> | 프론트엔드 | 백엔드 | 하는 일 |
> |---|---|---|
> | Page | Controller | 요청(URL)을 받아 필요한 것들을 조립 |
> | Component | View (템플릿 조각) | 데이터를 화면으로 표현 |
> | Custom Hook | Service | 상태·비즈니스 로직 |
> | API 함수 | Repository / HTTP Client (Feign, RestClient) | 외부(서버)와 통신 |
> | axiosInstance + 인터셉터 | RestTemplate 설정 + Interceptor/Filter | 모든 요청의 공통 처리 |
>
> **의존 방향은 한쪽으로만**: Page → Hook → API. 컴포넌트에서 axios를 직접 부르지 않아요(컨트롤러에서 SQL을 직접 안 쓰는 것처럼).

---

## 2. 폴더 구조

```text
src/
├── api/              서버 통신 함수 (axiosInstance.js, postApi.js, authApi.js)
├── components/
│   ├── common/       어디서나 쓰는 기본 조각 (Button, Modal, LoadingSpinner)
│   ├── layout/       공통 뼈대 (Header, Footer, MainLayout)
│   └── post/         게시글 기능 전용 조각 (PostCard, PostFilter)
├── hooks/            커스텀 훅 (usePosts.js, useAuth.js)
├── pages/            URL과 1:1로 연결되는 화면 (post/PostListPage.jsx)
├── routes/           라우터 설정 (Router.jsx, ProtectedRoute.jsx)
├── contexts/         전역 Context (AuthProvider.jsx)
├── constants/        고정 값 (routes.js, messages.js)
├── utils/            React와 무관한 순수 함수 (formatDate.js)
├── styles/           전역 스타일 (reset.css, variables.css)
├── App.jsx
└── main.jsx
```

**"이 파일 어디에 둬요?"** 위에서부터 답해보세요.

```mermaid
flowchart TD
    Q1{{"URL과 연결되는 화면?"}} -->|예| P["pages/기능명/XxxPage.jsx"]
    Q1 -->|아니오| Q2{{"서버에 요청하는 함수?"}}
    Q2 -->|예| A["api/기능명Api.js"]
    Q2 -->|아니오| Q3{{"use로 시작하고 훅을 사용?"}}
    Q3 -->|예| H["hooks/useXxx.js"]
    Q3 -->|아니오| Q4{{"JSX를 반환하는 화면 조각?"}}
    Q4 -->|"예: 특정 기능 전용"| C1["components/기능명/"]
    Q4 -->|"예: 어디서나 사용"| C2["components/common/"]
    Q4 -->|아니오| U["utils/ 또는 constants/"]
```

> [!tip] 처음엔 기능 폴더에 두세요
> "나중에 다른 데서도 쓸지도" 하고 처음부터 `common/`에 넣으면 common이 잡동사니 창고가 돼요. **실제로 두 곳 이상에서 쓰게 될 때** 옮겨요.

---

## 3. 라우팅 — React Router

**무엇?** URL에 따라 **어떤 페이지 컴포넌트를 보여줄지** 정하는 규칙표예요. SPA라서 서버에 새 HTML을 요청하지 않고, 브라우저 안에서 컴포넌트만 바꿔 끼워요. → [[01_웹_동작_원리#4. MPA vs SPA — 페이지를 이동할 때]]

```jsx
// routes/Router.jsx  (React Router v7: 예전 'react-router-dom' 대신 'react-router')
import { createBrowserRouter } from 'react-router';
import { RouterProvider } from 'react-router/dom';

const router = createBrowserRouter([
  {
    element: <MainLayout />,                    // 헤더·푸터 공통 틀 (path 없음 = 감싸기만)
    children: [
      { path: '/', element: <MainPage /> },
      { path: '/posts', element: <PostListPage /> },
      { path: '/posts/:postId', element: <PostDetailPage /> },
      {
        element: <ProtectedRoute />,            // 로그인 검사 문
        children: [{ path: '/bookmarks', element: <BookmarkPage /> }],
      },
      { path: '*', element: <NotFoundPage /> }, // 그 외 모든 주소 → 404
    ],
  },
  { path: '/login', element: <LoginPage /> },   // 레이아웃 없는 페이지
]);

export default function Router() {
  return <RouterProvider router={router} />;
}
```

```jsx
// components/layout/MainLayout.jsx
import { Outlet } from 'react-router';

function MainLayout() {
  return (
    <>
      <Header />
      <main><Outlet /></main>   {/* ← 주소에 맞는 자식 페이지가 여기에 끼워짐 */}
      <Footer />
    </>
  );
}
```

| 도구 | 쓰임 | Spring으로 치면 |
|---|---|---|
| `path: '/posts/:postId'` | 주소 패턴 | `@GetMapping("/posts/{postId}")` |
| `useParams()` | `:postId` 값 꺼내기 (⚠️ 항상 **문자열**) | `@PathVariable` |
| `useSearchParams()` | `?keyword=react&page=2` 읽기·쓰기 | `@RequestParam` |
| `<Link to="/posts">` | 앱 안 이동 (새로고침 없음) | — |
| `useNavigate()` | 코드로 이동 (로그인 성공 후 등) | `redirect:` |
| `<Navigate to="/login" />` | 렌더 중 즉시 이동 | 302 리다이렉트 |

> [!warning] 앱 안 이동에 `<a href>`를 쓰면
> 페이지 전체가 새로고침돼서 SPA의 장점(상태 유지, 빠른 전환)이 사라져요. 앱 안은 `<Link>`, **외부 사이트만** `<a href target="_blank" rel="noopener noreferrer">`.

> [!warning] 프론트의 로그인 검사(ProtectedRoute)는 보안이 아니에요
> 사용자를 헤매지 않게 **안내**하는 것뿐이에요. 데이터 보호는 **반드시 서버 API**에서 인증·인가로 해요.

### ⭐ 배포했더니 새로고침하면 404가 나요

`/posts/3`에서 새로고침하면 브라우저는 서버에 `GET /posts/3`을 요청해요. 하지만 서버에는 그런 파일이 없어요(SPA는 `index.html` 하나뿐). 그래서 **서버가 "모르는 경로는 전부 `index.html`을 돌려주도록"** 설정해야 해요. 그러면 React Router가 URL을 보고 알맞은 페이지를 그려요.

```nginx
# Nginx
location / {
  try_files $uri $uri/ /index.html;
}
```

Spring Boot에 함께 배포한다면, `/api/**`가 아니고 확장자 없는 경로를 `forward:/index.html`로 넘기는 컨트롤러를 둬요.

---

## 4. API 통신 계층

### axiosInstance — 공통 설정을 한 곳에

```js
// api/axiosInstance.js
import axios from 'axios';

const axiosInstance = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL, // 절대 주소면 Vite 프록시를 건너뜀 → 서버 CORS 설정 필요
  timeout: 5000,
  // withCredentials: true,  // 쿠키(세션) 인증이면
});

// 📤 요청 인터셉터: 모든 요청이 "나가기 전에" 실행
axiosInstance.interceptors.request.use((config) => {
  const token = getAccessToken();
  if (token) config.headers.Authorization = `Bearer ${token}`;
  return config;
});

// 📥 응답 인터셉터: 모든 응답이 "도착한 뒤에" 실행
axiosInstance.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response?.status === 401) {
      removeAccessToken();
      window.location.href = '/login';   // 컴포넌트 밖이라 useNavigate를 못 씀
    }
    return Promise.reject(error);        // ⚠️ 삼키지 말고 다시 던지기 → 화면에서 에러 표시
  },
);

export default axiosInstance;
```

> [!tip] ☕ 백엔드로 치면
> 인터셉터는 Spring의 `HandlerInterceptor`·`Filter`와 같은 자리예요. **모든 요청에 토큰 붙이기, 401이면 로그인으로 보내기**를 API 함수마다 반복하지 않고 한 곳에서 처리해요.

### 기능별 API 함수

```js
// api/postApi.js
import axiosInstance from '@/api/axiosInstance';

export const getPosts = async (params) => {
  const { data } = await axiosInstance.get('/api/posts', { params }); // ?keyword=…&page=…
  return data;
};

export const getPost = async (postId) => {
  const { data } = await axiosInstance.get(`/api/posts/${postId}`);
  return data;
};
```

> [!info] 백엔드가 아직 없다면: Mock 먼저
> API 함수 안에서만 가짜 데이터를 반환하면, 나중에 진짜 API로 바꿔도 **페이지 코드는 그대로**예요. 가짜 데이터 모양은 **API 명세의 응답 예시와 똑같이** 만들어요.
> ```js
> export const getPosts = async () => {
>   await new Promise((r) => setTimeout(r, 500));  // 로딩 흉내
>   return [{ id: 1, title: 'React 렌더링 정리', category: '프론트엔드' }];
> };
> ```

---

## 5. 상태 관리 지도 — 이 값은 어디에 둘까? ⭐

| 종류 | 예시 | 보관 방법 |
|---|---|---|
| **로컬 상태** | 모달 열림, 입력 중인 글자 | `useState` |
| **공유 상태** (형제끼리) | 선택된 탭 | 공통 부모의 `useState` + props |
| **URL 상태** | 검색어, 필터, 페이지 번호 | `useSearchParams` |
| **서버 상태** | 글 목록, 내 정보 | **TanStack Query** |
| **전역 상태** | 로그인 사용자, 테마 | Context (복잡하면 Zustand) |

```mermaid
flowchart TD
    Q1{{"서버(DB)에서 온 데이터?"}} -->|예| S["서버 상태 → TanStack Query"]
    Q1 -->|아니오| Q2{{"새로고침·링크 공유해도<br>유지돼야 하나?"}}
    Q2 -->|예| U["URL 상태 → useSearchParams"]
    Q2 -->|아니오| Q3{{"앱 거의 전체에서 필요?"}}
    Q3 -->|예| G["전역 상태 → Context / Zustand"]
    Q3 -->|아니오| Q4{{"형제 컴포넌트가 같이 씀?"}}
    Q4 -->|예| L["공통 부모의 useState + props"]
    Q4 -->|아니오| M["그 컴포넌트의 useState"]
```

> [!warning] 가장 흔한 실수 두 가지
> 1. **뭐든 전역에 넣기** → "이 값 누가 바꿨지?" 추적 불가. 상태는 **쓰는 곳에서 가장 가까운 곳에.**
> 2. **서버 데이터를 useState에 복사하기** → 서버와 화면 데이터가 두 군데서 관리되며 어긋남. 서버 데이터는 캐시 도구에 맡겨요.

**왜 서버 상태를 따로 볼까?** 서버 데이터는 **내 것이 아니라 빌려온 사본**이에요. 다른 사용자가 바꿀 수도 있고, 시간이 지나면 낡아요. 그래서 "언제 다시 가져올지, 캐시를 얼마나 믿을지, 로딩·에러는 어떻게 할지"라는 **전혀 다른 문제**를 풀어야 해요.

---

## 6. TanStack Query — 서버 상태 전문 도구

**무엇?** 서버 데이터를 **가져오기 + 캐싱 + 다시 가져오기 + 로딩·에러 상태**까지 관리해주는 라이브러리예요(예전 이름 React Query).

**왜?** useEffect로 직접 하면 매번 이걸 다 손으로 짜야 해요.

```jsx
// 😵 직접: 페이지마다 반복 + 캐시 없음 + 경쟁 상태 위험
const [data, setData] = useState(null);
const [isLoading, setIsLoading] = useState(true);
const [error, setError] = useState(null);
useEffect(() => { /* fetch, then, catch, finally, ignore 플래그 … */ }, [params]);

// 😌 TanStack Query
const { data, isPending, isError, error, refetch } = usePosts(params);
```

### 캐시는 이렇게 동작해요

```mermaid
sequenceDiagram
    participant C as 컴포넌트
    participant Q as Query 캐시
    participant S as 서버
    C->>Q: ['posts', {category: '프론트엔드'}] 데이터 줘
    Q->>S: 캐시에 없음 → GET /api/posts?category=프론트엔드
    S-->>Q: 글 목록
    Q-->>C: data (isPending → false)
    Note over C,Q: 다른 페이지 갔다가 돌아옴
    C->>Q: 같은 key 다시 요청
    Q-->>C: 캐시 데이터 즉시 반환 (로딩 화면 없음)
    alt staleTime이 지났다면
        Q->>S: 뒤에서 조용히 다시 가져오기 (isFetching)
        S-->>Q: 최신 데이터
        Q-->>C: 화면 자동 갱신
    end
```

### 설정 → 조회 → 변경

```jsx
// main.jsx — 앱 전체에 캐시 설치
const queryClient = new QueryClient({
  defaultOptions: { queries: { staleTime: 60 * 1000, retry: 1 } },
});
<QueryClientProvider client={queryClient}><App /></QueryClientProvider>
```

```js
// hooks/usePosts.js — 조회는 useQuery, 커스텀 훅으로 감싸기
export const postKeys = {
  all: ['posts'],
  list: (params) => ['posts', 'list', params],
  detail: (id) => ['posts', 'detail', id],
};

export function usePosts(params) {
  return useQuery({
    queryKey: postKeys.list(params),   // 캐시 이름표: params가 바뀌면 자동으로 새로 조회
    queryFn: () => getPosts(params),  // 가져오는 방법: 우리가 만든 API 함수
  });
}
```

```js
// hooks/useBookmarks.js — 변경은 useMutation
export function useAddBookmark() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (postId) => createBookmark(postId),
    onSuccess: () => {
      // "북마크 목록 캐시는 이제 낡았어" → 자동으로 다시 가져옴
      queryClient.invalidateQueries({ queryKey: ['bookmarks'] });
    },
  });
}
```

| 용어 | 뜻 |
|---|---|
| `queryKey` | 캐시의 **이름표**. 배열로, 조건(params)까지 포함 |
| `queryFn` | 데이터를 가져오는 함수 (API 함수) |
| `staleTime` | 데이터를 **신선하다고 믿는 시간** (기본 0 = 바로 낡음 취급) |
| `gcTime` | 아무도 안 쓰는 캐시를 **메모리에 남겨두는 시간** (기본 5분) |
| `isPending` | 아직 데이터가 **하나도 없음** (첫 로딩) |
| `isFetching` | 뒤에서 **가져오는 중** (이미 데이터가 있어도 true일 수 있음) |
| `invalidateQueries` | "이 캐시 낡았음" 표시 → 쓰는 화면이 있으면 다시 조회 |

> [!tip] ☕ 백엔드로 치면
> `@Cacheable`(조회 캐시) + `@CacheEvict`(변경 후 무효화)를 **화면 쪽에서** 하는 것과 같아요. `queryKey`가 캐시 키, `invalidateQueries`가 evict예요.

### 전역 상태 라이브러리는?

서버 데이터를 TanStack Query로 빼고 나면, 진짜 **클라이언트 전역 상태**는 생각보다 적어요(로그인 정보, 테마 정도).

| 도구 | 특징 |
|---|---|
| **Context** | React 내장. 자주 안 바뀌는 값에 적합 |
| **Zustand** | 가볍고 간단. 필요한 값만 구독해 리렌더 최소화 → 요즘 많이 씀 |
| **Redux Toolkit** | 규칙이 엄격하고 도구가 풍부. 큰 팀·복잡한 상태 |

---

## 7. 화면의 4가지 상태 ⭐

서버 데이터를 보여주는 화면은 **반드시 4가지를 모두** 처리해요. 신입이 가장 많이 빠뜨리는 부분이에요.

| 상태 | 언제 | 보여줄 것 |
|---|---|---|
| ⏳ 로딩 | 데이터 기다리는 중 | 스피너, 스켈레톤 |
| ❌ 에러 | 요청 실패 | 에러 메시지 + **다시 시도** 버튼 |
| 📭 빈 화면 | 성공했는데 0개 | "조건에 맞는 글이 없어요" |
| ✅ 성공 | 데이터 있음 | 실제 목록 |

```jsx
function PostListSection({ params }) {
  const { data: posts, isPending, isError, error, refetch } = usePosts(params);

  if (isPending) return <LoadingSpinner />;
  if (isError) return <ErrorMessage message={getErrorMessage(error)} onRetry={refetch} />;
  if (posts.length === 0) return <EmptyState message="조건에 맞는 글이 없어요." />;

  return <PostList posts={posts} />;
}
```

위에서 하나씩 걸러 먼저 `return`하는 방식을 **얼리 리턴(early return)** 이라고 해요. 중첩 삼항 연산자보다 훨씬 읽기 쉬워요.

---

## 8. 코드 작성 규칙 한 장 요약

**이름 짓기**

| 대상 | 규칙 | 예시 |
|---|---|---|
| 컴포넌트·파일 | PascalCase | `PostCard.jsx` |
| 변수·함수 | camelCase | `postList`, `formatDate` |
| 상수 | UPPER_SNAKE_CASE | `MAX_PAGE_SIZE`, `ROUTES` |
| 커스텀 훅 | `use` + 이름 | `usePosts` |
| boolean | `is / has / can` | `isLoading`, `hasError` |
| 내부 이벤트 함수 | `handle` + 대상 + 동작 | `handleSubmit`, `handleBookmarkClick` |
| 이벤트 props | `on` + 동작 | `onSelect`, `onBookmark` |
| API 함수 | HTTP 동사 대응 | `getPosts`, `createBookmark`, `deleteBookmark` |
| URL 경로 | 소문자 kebab-case | `/my-page`, `/posts/:postId` |

**컴포넌트 안 코드 순서** (어떤 파일을 열어도 같은 위치에서 찾게)

```jsx
// 1. import: 외부 라이브러리 → 내부(@/) → 스타일
// 2. 컴포넌트 선언 (props는 구조 분해 + 기본값)
function PostCard({ post, isBookmarked = false, onBookmark }) {
  // 3. 훅 (useState, useNavigate, 커스텀 훅)
  // 4. 계산 값 (const formattedDate = formatDate(post.createdAt))
  // 5. 이벤트 함수 (const handleClick = () => { ... })
  // 6. return JSX
}
// 7. export default
```

---

## 9. 🎤 면접 포인트

> [!question]- Q. 상태 관리를 어떻게 나누시나요?
> 상태의 출처와 범위로 나눕니다. 서버에서 온 데이터는 TanStack Query 같은 서버 상태 도구로, 검색어·필터처럼 공유·새로고침 시 유지돼야 하는 값은 URL로, 로그인 정보처럼 앱 전체가 쓰는 값은 Context나 Zustand로, 나머지는 사용하는 컴포넌트에 가장 가까운 곳의 useState로 둡니다.

> [!question]- Q. 서버 상태와 클라이언트 상태의 차이는?
> 클라이언트 상태는 브라우저가 소유하고 동기적으로 바뀌는 값(모달 열림, 입력값)이고, 서버 상태는 서버가 소유하며 비동기로 가져온 사본이라 다른 사용자에 의해 바뀌거나 낡을 수 있습니다. 그래서 서버 상태는 캐싱, 재조회 시점, 중복 요청 제거, 로딩·에러 관리가 필요합니다.

> [!question]- Q. TanStack Query를 쓰는 이유는?
> 로딩·에러 상태, 캐싱, 같은 요청 중복 제거, 오래된 데이터 백그라운드 재조회, 변경 후 캐시 무효화, 재시도를 선언적으로 처리해줍니다. useEffect로 직접 구현할 때의 반복 코드와 경쟁 상태 문제를 줄여줍니다.

> [!question]- Q. SPA를 배포했는데 새로고침하면 404가 나는 이유는?
> 클라이언트 라우팅 경로(`/posts/3`)로 새로고침하면 브라우저가 그 경로를 서버에 직접 요청하는데, 서버에는 해당 파일이 없기 때문입니다. 서버(Nginx `try_files`, Spring forward 등)에서 API가 아닌 경로는 `index.html`로 응답하도록 설정하면 React Router가 경로를 처리합니다.

> [!question]- Q. 토큰을 모든 요청에 붙이고 401을 처리하는 방법은?
> axios 인스턴스의 요청 인터셉터에서 `Authorization` 헤더를 공통으로 붙이고, 응답 인터셉터에서 401이면 토큰 재발급을 시도하거나 로그아웃 후 로그인 페이지로 보냅니다. 에러는 삼키지 않고 다시 reject해 화면에서도 처리할 수 있게 합니다.

> [!question]- Q. 컴포넌트를 나누는 기준은?
> 같은 UI가 두 곳 이상에서 쓰일 때, 이름 붙일 수 있는 독립 역할(검색창, 카드)이 있을 때, 파일이 너무 길어지거나 조건 분기가 복잡할 때 나눕니다. 반대로 한 번만 쓰이는 아주 작은 조각을 과하게 쪼개지는 않습니다. 데이터 조회는 페이지·훅에, 표현은 컴포넌트에 두어 역할을 분리합니다.

---

## ✅ 셀프 체크

- [ ] Page / Component / Hook / API의 역할을 Spring 레이어에 빗대 설명할 수 있다
- [ ] `/posts/:postId`의 값을 꺼내는 훅과, 그 값이 문자열이라는 걸 안다
- [ ] SPA 새로고침 404를 서버 설정으로 해결하는 원리를 안다
- [ ] 인터셉터로 토큰 첨부·401 처리를 한 곳에서 하는 이유를 안다
- [ ] 어떤 값이든 "어디에 둘지" 순서도로 결정할 수 있다
- [ ] 로딩·에러·빈 화면·성공 4가지를 모두 처리한 화면을 만들 수 있다

➡️ **다음:** [[11_면접_질문_모음]]
