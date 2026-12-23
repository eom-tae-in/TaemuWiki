---
id: "06-03"
title: "핸들러 매핑과 @RequestMapping"
part: "06 Spring Web MVC"
track: "웹"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-11-05
versions: "Spring Framework 7.0 · Spring Boot 4.1 (예제는 Boot 4.1.1 · JDK 21에서 실행 확인)"
tags: [spring, spring/web]
---

# 06-03. 핸들러 매핑과 @RequestMapping

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: URL과 메서드는 어떻게 연결될까?
>
> 이 장을 마치면,
> - `@RequestMapping`과 축약형으로 경로·메서드·`params`·`headers`·`consumes`·`produces` 조건을 **선언할 수 있어요**
> - `{id}`·`*`·`**`·`{*path}` 패턴과 구체성 규칙으로 **어느 메서드가 고를지 예측할 수 있어요**
> - 시작 실패·500·404·405·415·400을 보고 **어긋난 조건을 진단할 수 있어요**
> - `RequestMappingHandlerMapping`의 등록·조회 과정과 다른 `HandlerMapping`과의 우선순위를 **설명할 수 있어요**
> - 트레일링 슬래시·접미사 매칭이 사라진 역사를 알고 `AntPathMatcher` 시절 코드를 **옮길 수 있어요**
>
> ⏱ 35분 · 난이도 🟡 실무 · 선수 지식: [[06-02_DispatcherServlet_흐름|06-02 DispatcherServlet 흐름]], [[01-09_HTTP_핵심|01-09 HTTP 핵심]] · 📌 기준 Spring Framework 7.0 · Boot 4.1 (확인 2026-11-05)

> **한 줄 요약**: 스프링은 시작할 때 `@Controller` 메서드마다 **매핑 정보**(`RequestMappingInfo`: 경로 + 조건)를 등록하고, 요청이 오면 **조건이 모두 맞는 후보 중 가장 구체적인 것**을 골라요. 하나도 안 맞으면 어긋난 조건에 따라 404·405·415·406·400으로 답해요.

🗺 **지금 어디쯤?** `웹` › `06 Spring Web MVC` › **핸들러 매핑과 @RequestMapping** — 앞 장에서 `DispatcherServlet`이 `HandlerMapping` → `HandlerAdapter` → 결과 처리로 요청을 넘기는 흐름을 봤어요. 이 장은 첫 단계 **"이 요청은 누가 맡지?"**만 확대해요. 다음 장에서는 고른 메서드의 파라미터에 요청 값을 넣어요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **핸들러(handler)** | 요청을 실제로 처리하는 대상. 애노테이션 방식에서는 컨트롤러의 **메서드 하나**(`HandlerMethod`) |
| **핸들러 매핑(HandlerMapping)** | 요청을 보고 맡을 핸들러를 **찾아 주는** 부품. `DispatcherServlet`이 여러 개를 순서대로 물어봐요 |
| **요청 매핑 · 축약 애노테이션** | "이 URL·이 조건이면 이 핸들러"라는 연결 규칙(`@RequestMapping`) · HTTP 메서드를 미리 정해 둔 `@GetMapping` 등 |
| **매칭 조건** | 경로 외에 요청이 만족해야 할 조건: HTTP 메서드, 파라미터(`params`), 헤더(`headers`), 보내는 형식(`consumes`), 받고 싶은 형식(`produces`) |
| **경로 패턴** | `/menus/{id}`처럼 변수·와일드카드가 들어간 URL 틀. 스프링 7은 미리 파싱한 **`PathPattern`**으로 맞춰요 |
| **구체성(specificity)** | 여러 패턴이 맞을 때 "더 좁게 맞는" 정도. 가장 구체적인 매핑이 이겨요 |
| **트레일링 슬래시(trailing slash)** | URL 끝의 `/`. `/menus/1`과 `/menus/1/`은 스프링 6.0부터 **다른 주소**예요 |
| **405 / 415 / 406** | 메서드가 안 맞음(Method Not Allowed) / 보낸 본문 형식이 안 맞음(Unsupported Media Type) / 원하는 응답 형식을 못 줌(Not Acceptable) |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

[[06-01_웹_애플리케이션의_진화|06-01]]에서 만든 미니 프론트 컨트롤러는 `Map<String, CafeHandler>`에 `"GET /orders"` 같은 **문자열 키**로 핸들러를 찾았어요. ☕ **Spring Café**의 메뉴 API가 늘자 이 방식이 금방 한계에 부딪혔어요.

1. **경로 변수** — `/menus/1`, `/menus/2`, …를 키 하나로 못 나타내요. `startsWith`와 `substring`으로 숫자를 잘라 내는 코드가 생겨요.
2. **조건** — "등록은 JSON 본문만", "`?category=TEA`면 분류 조회"를 키에 넣을 수 없어 핸들러 안에 `if`가 쌓여요.
3. **정확한 실패 응답** — 키가 없으면 무조건 404예요. 메서드가 틀린 건지(405), 형식이 틀린 건지(415) 클라이언트는 알 수 없어요.
4. **여러 개가 맞을 때** — `/menus/signature`와 `/menus/*` 중 누가 이기는지 규칙이 없어요.
5. **실수를 늦게 발견** — 같은 키를 두 번 `put`하면 앞의 것이 **조용히** 덮어써져요.

**해결 아이디어**: 메서드 위에 **조건을 선언**하고, 프레임워크가 시작할 때 모아 **검증**해 두고, 요청마다 **정해진 규칙**으로 가장 알맞은 하나를 고르자. 이게 `@RequestMapping`과 `RequestMappingHandlerMapping`이에요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 카운터의 **주문 접수 직원**(`DispatcherServlet`)은 주문서를 받으면 벽의 **담당자 배치표**(`HandlerMapping`)부터 봐요. 한 줄에는 메뉴(경로), 매장·포장·배달 같은 주문 방식(HTTP 메서드), "샷 추가" 같은 옵션(`params`), 주문서 양식(`consumes`), 담아 줄 그릇(`produces`)과 **담당 바리스타**(핸들러 메서드)가 적혀 있어요.
>
> 배치표는 **개점 전에** 만들어요. 같은 줄이 두 번 있으면 개점 점검에서 걸려 문을 열지 않아요(시작 실패). 여러 줄이 맞으면 **더 구체적인 줄**이 이겨요: "시그니처 라떼 담당" > "라떼 담당" > "그 밖의 모든 주문 담당". 메뉴는 있는데 배달을 안 받으면 "그 방식은 안 돼요"(405), 양식이 틀리면 "이 양식만 받아요"(415)예요. 배치표는 여러 장이라 순서대로 넘겨 보고, 마지막 장은 "진열대(정적 파일)에서 찾아보기"예요.
>
> **비유와 실제가 다른 점**: 사람은 "아메리카노요."처럼 끝에 뭔가 붙어도 알아듣지만, 스프링 7은 `/menus/1/`을 **다른 주소**로 봐요. 배치표를 위에서부터 읽지도 않아요 — 패턴 없는 주소는 **색인**으로 바로 찾아요. 그리고 직원은 담당을 **고르기만** 하고, 일을 시키는 건 `HandlerAdapter`예요([[06-02_DispatcherServlet_흐름|06-02]]).

---

## 4. 🟢 핵심 개념과 동작 원리

```mermaid
flowchart LR
    subgraph START["앱 시작 때 한 번"]
        A["@Controller 빈"] --> B["메서드마다<br>RequestMappingInfo"]
        B --> C["MappingRegistry<br>등록 + 중복 검사"]
    end
    subgraph REQ["요청마다"]
        D["GET /api/menus/1"] --> E["조건이 모두 맞는<br>후보 모으기"]
        E --> F["가장 구체적인<br>하나 고르기"]
        F --> G["HandlerMethod<br>→ HandlerAdapter"]
    end
    C -.-> E
```

1. **등록** — 시작할 때 `RequestMappingHandlerMapping`이 `@Controller` 빈의 매핑 메서드마다 경로와 조건을 묶은 `RequestMappingInfo`를 만들어요. **완전히 같은** 매핑이 이미 있으면 시작이 실패해요.
2. **후보 모으기** — 요청이 오면 경로와 모든 조건이 **다** 맞는 매핑만 후보가 돼요.
3. **고르기** — 후보가 여럿이면 구체성 규칙으로 1등을 골라요. 1등과 2등이 똑같이 구체적이면 요청이 실패해요(500).
4. **실패 응답** — 후보가 없으면 경로만 맞았던 매핑을 다시 보고 **어긋난 조건**에 맞는 예외(405·415·406·400)를 던져요. 경로도 안 맞으면 다음 `HandlerMapping`에 넘겨요.

### 4.1 `@RequestMapping`과 축약형

`@RequestMapping`은 클래스(공통 접두사·조건)와 메서드(세부) 양쪽에 붙고, 둘은 합쳐져요(`combine`): `/api/menus` + `/{id}` = `/api/menus/{id}`.

| 애노테이션 | 정체 | 생긴 버전 |
|---|---|---|
| `@RequestMapping` | 모든 조건을 가진 원본. `method`를 안 쓰면 **모든 HTTP 메서드**를 받아요 | 2.5 |
| `@GetMapping` · `@PostMapping` · `@PutMapping` · `@DeleteMapping` · `@PatchMapping` | `@RequestMapping(method = …)`을 메타 애노테이션으로 단 **합성 애노테이션** | 4.3 |

축약형의 속성은 `@AliasFor`로 원본에 전달돼요([[01-03_애노테이션과_리플렉션|01-03]]). 레퍼런스는 메서드에는 축약형, 클래스에는 `@RequestMapping`을 권해요. `@GetMapping`은 **HEAD도 자동으로** 받고, OPTIONS에는 `Allow` 헤더로 답해요.

### 4.2 매칭 조건 — 무엇을 보고, 안 맞으면 무엇이 되나

| 속성 | 요청의 어디를 보나 | 예 | 경로는 맞는데 이것만 틀리면 |
|---|---|---|---|
| `path`(=`value`) | URL 경로 | `"/{id}"` | (경로가 틀리면 다음 매핑으로 → 결국 404) |
| `method` | HTTP 메서드 | 축약형이 대신 지정 | **405** + `Allow` 헤더 |
| `consumes` | 요청 `Content-Type` | `"application/json"` | **415** + `Accept` 헤더 |
| `produces` | 요청 `Accept` | `"text/plain"` | **406** |
| `params` | 쿼리·폼 파라미터 | `"category"`, `"!category"`, `"grade=VIP"` | **400** |
| `headers` | 요청 헤더 | `"X-Store-Role=OWNER"` | **404** (전용 오류가 없어요) |
| `version` (7.0) | API 버전 | `"1.2+"` | [[06-16_API_버저닝\|06-16]]에서 다뤄요 |

`consumes`·`produces`는 클래스와 메서드에 모두 있으면 메서드 쪽이 **덮어쓰고**, 나머지 조건은 합쳐져요. 고른 메서드에 값을 넣는 일(`@PathVariable` …)은 [[06-04_요청_데이터_받기|06-04]], 실제 응답 형식을 정하는 콘텐츠 협상은 [[06-06_HttpMessageConverter|06-06]]의 몫이에요.

### 4.3 경로 패턴 — `PathPattern` 문법

| 패턴 | 뜻 | 예 |
|---|---|---|
| `?` | 글자 하나 | `/t?st` → `/test` |
| `*` | 한 세그먼트(`/`와 `/` 사이) 안의 0글자 이상 | `/menus/*` → `/menus/latte` (`/menus/a/b`는 ✗) |
| `**` | 0개 이상의 세그먼트. **끝이나 처음에만, 하나만** | `/static/**` → `/static`, `/static/css/a.css` |
| `{id}` | 세그먼트 하나를 변수로 | `/menus/{id}` → `id=1` |
| `{id:\d+}` | 정규식에 맞는 세그먼트만 변수로 | `/menus/abc`는 ✗ |
| `{*path}` | 나머지 경로 전부를 변수로(앞의 `/` 포함) | `/images/{*path}` → `path=/coffee/a.png` |

`PathPattern`은 패턴을 시작 때 **미리 파싱**하고, 요청 경로도 세그먼트 단위로 파싱해 맞춰요. 옛 **`AntPathMatcher`**는 문자열끼리 매번 비교했어요.

| | `AntPathMatcher` (옛 방식) | `PathPattern` (기본) |
|---|---|---|
| 비교 대상 | 문자열 ↔ 문자열 | 파싱된 패턴 ↔ 파싱된 경로(`PathContainer`) |
| 인코딩·`;` 처리 | 문자열이라 까다로움 | 세그먼트 단위로 처리 |
| `**` | 중간도 허용 (`/api/**/menus`) | 처음·끝에 하나만 · `{*path}` 지원 |
| 7.0 상태 | 웹 매칭용 설정 **deprecated(제거 예정)** | 기본값 |

`AntPathMatcher` 클래스 자체는 `spring-core`에 남아 클래스패스 리소스 패턴(`classpath*:**/*.xml`)에 계속 쓰여요. 사라지는 건 **HTTP 요청 매칭**에 쓰는 것뿐이에요.

### 4.4 여러 매핑이 맞으면 — 구체성 규칙

먼저 **경로**를 비교하고, 경로가 똑같이 구체적이면 **조건**을 비교해요.

1. **catch-all은 맨 뒤** — `**`나 `{*path}`로 끝나는 패턴은 언제나 가장 덜 구체적이에요.
2. **점수가 낮을수록 구체적** — 변수 하나 1점, 와일드카드 `*` 하나 100점, 리터럴 0점이에요.
3. **점수가 같으면 긴 패턴** — 변수는 이름과 상관없이 길이 1로 세요.
4. **경로가 같으면 조건** — `params`가 많은 쪽, `headers`가 많은 쪽, 더 구체적인 `consumes`·`produces`, 메서드를 **명시한** 쪽 순이에요.

| `GET /api/menus/signature`에 맞는 패턴 | 종류 | 점수 | 순위 |
|---|---|---|---|
| `/api/menus/signature` | 리터럴 | 0 | 1 |
| `/api/menus/{id}` | 변수 | 1 | 2 |
| `/api/menus/*` | 와일드카드 | 100 | 3 |
| `/api/menus/**` | catch-all | — | 4 (항상 마지막) |

### 4.5 `HandlerMapping`은 여러 개 — 우선순위

`DispatcherServlet`은 `HandlerMapping`들을 `order`가 작은 순으로 물어보고 **처음 null이 아닌 답**을 써요. Boot 4.1.1 앱에서 실제 목록을 출력해 보니 이랬어요.

| order | `HandlerMapping` | 맡는 것 |
|---|---|---|
| -1 | `RouterFunctionMapping` | 함수형 `RouterFunction` ([[06-17_함수형_엔드포인트\|06-17]]) |
| 0 | **`RequestMappingHandlerMapping`** | `@RequestMapping` 메서드 — 이 장의 주인공 |
| 2 | `WelcomePageHandlerMapping` (Boot) | `/` 요청에 `index.html`·`index` 템플릿 |
| 2 | `BeanNameUrlHandlerMapping` | 이름이 `/`로 시작하는 빈(옛 `Controller` 등) |
| `MAX_VALUE - 10` | `WelcomePageNotAcceptableHandlerMapping` (Boot) | 웰컴 페이지를 못 받는 `/` 요청에 406 |
| `MAX_VALUE - 1` | `SimpleUrlHandlerMapping` | 정적 리소스 `/**`, `/webjars/**` |

Boot는 정적 리소스 패턴(`spring.mvc.static-path-pattern`, 기본 `/**`)을 마지막에 깔아 둬요. 그래서 컨트롤러가 못 찾은 요청은 **정적 리소스 핸들러가 받았다가** 파일이 없어 `NoResourceFoundException` → 404가 돼요. 로그에 이 핸들러가 보이면 "어떤 컨트롤러 매핑에도 안 맞았다"는 뜻이에요.

---

## 5. 🟡 코드로 보기

> Boot 4.1.1 앱(`spring-boot-starter-webmvc`, JDK 21)에서 실행했고 `package`·`import`는 생략했어요. `Menu`는 [[00-04_Spring_Café_예제_도메인|00-04]]의 `Menu`에 `id`와 분류를 더했어요. 출력은 `curl`로 받은 실제 응답을 줄인 거예요.

### 5.1 최소 예제 — 메뉴 API 세 개

```java
record Menu(long id, String name, String category, int price) {}

@RestController
@RequestMapping("/api/menus")                                       // ① 공통 접두사
class MenuController {
    private final Map<Long, Menu> menus = new ConcurrentHashMap<>(Map.of(
            1L, new Menu(1, "아메리카노", "COFFEE", 4_500),
            2L, new Menu(2, "라떼", "COFFEE", 5_000),
            3L, new Menu(3, "얼그레이", "TEA", 4_800)));

    @GetMapping                                                     // ② GET /api/menus
    List<Menu> list() {
        return menus.values().stream().sorted(Comparator.comparingLong(Menu::id)).toList();
    }

    @GetMapping("/{id}")                                            // ③ GET /api/menus/1
    Menu find(@PathVariable long id) {
        Menu menu = menus.get(id);
        if (menu == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return menu;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)       // ④ JSON 본문만
    ResponseEntity<Menu> create(@RequestBody Menu menu) {
        menus.put(menu.id(), menu);
        return ResponseEntity.status(HttpStatus.CREATED).body(menu);
    }
}
```

```text
GET     /api/menus/1                             → 200 {"id":1,"name":"아메리카노","category":"COFFEE","price":4500}
DELETE  /api/menus/1                             → 405  Allow: GET
POST    /api/menus   (Content-Type: text/plain)  → 415  Accept: application/json
POST    /api/menus   (Content-Type: application/json, 모카) → 201 {"id":4,"name":"모카",…}
GET     /api/menus/1/                            → 404
OPTIONS /api/menus/1                             → 200  Allow: GET,HEAD,OPTIONS
HEAD    /api/menus/1                             → 200  Content-Length: 66

WARN  DefaultHandlerExceptionResolver : Resolved [….HttpRequestMethodNotSupportedException: Request method 'DELETE' is not supported]
WARN  DefaultHandlerExceptionResolver : Resolved [….HttpMediaTypeNotSupportedException: Content-Type 'text/plain' is not supported]
```

①② 클래스 경로가 앞에 붙고, 경로를 안 쓴 메서드는 `/api/menus` 그대로예요.
③ `DELETE /api/menus/1`은 경로는 맞지만 메서드가 `GET`뿐이라 **405**와 `Allow: GET`이 와요. 예외를 응답으로 바꾸는 리졸버는 [[06-10_예외_처리_전략|06-10]]에서 다뤄요.
④ `text/plain`으로 보내면 **415**와 `Accept: application/json`이 와요. 끝에 `/`가 붙은 `/api/menus/1/`은 어떤 매핑과도 맞지 않아 **404**예요(6장 오해 2).

### 5.2 실무 예제 — 조건과 구체성으로 API 넓히기

메뉴 API에 시그니처 메뉴, 분류별 조회, 영수증 프린터용 텍스트, 메뉴 이미지, 점주 전용 품절 처리가 필요해졌어요. 5.1의 `MenuController`에 더해요.

```java
    @GetMapping("/signature")                                          // ① 리터럴 > {id}
    Menu signature() { return menus.get(2L); }

    @GetMapping(params = "category")                                   // ② ?category= 가 있을 때만
    List<Menu> byCategory(@RequestParam String category) {
        return list().stream().filter(m -> m.category().equals(category)).toList();
    }

    @GetMapping(path = "/{id}", produces = MediaType.TEXT_PLAIN_VALUE) // ③ Accept: text/plain 전용
    String receiptLine(@PathVariable long id) {
        Menu m = find(id);
        return m.name() + " ..... " + m.price() + "원";
    }

    @GetMapping("/images/{*path}")                                     // ④ 나머지 경로 전부
    String image(@PathVariable String path) { return "이미지 경로: " + path; }

    @PostMapping(path = "/{id}/sold-out", headers = "X-Store-Role=OWNER") // ⑤ 헤더 조건
    String soldOut(@PathVariable long id) { return find(id).name() + " 품절 처리"; }
```

```text
GET  /api/menus/signature                         → 200 {"id":2,"name":"라떼",…}
GET  /api/menus?category=TEA                      → 200 [{"id":3,"name":"얼그레이",…}]
GET  /api/menus/1   (Accept: */*, curl 기본)       → 200 {"id":1,"name":"아메리카노",…}
GET  /api/menus/1   (Accept: text/plain)          → 200 아메리카노 ..... 4500원
GET  /api/menus/images/coffee/americano.png       → 200 이미지 경로: /coffee/americano.png
POST /api/menus/1/sold-out (X-Store-Role: OWNER)  → 200 아메리카노 품절 처리
POST /api/menus/1/sold-out (헤더 없음 또는 STAFF)  → 404
```

① `/signature`는 `/{id}`에도 맞지만 리터럴(0점)이 변수(1점)를 이겨요. 이 매핑이 없었다면 `"signature"`를 `long`으로 바꾸다 **400**이 났을 거예요.
② `?category=TEA`에는 `list()`와 `byCategory()`가 모두 맞아요. 경로가 같으니 `params`가 **더 많은** `byCategory()`가 이겨요. 파라미터가 없으면 `byCategory()`는 후보에서 빠져요.
③ `produces`만 다른 두 메서드가 공존해요. `produces`가 없으면 `*/*`로 취급해서, `Accept: */*`와 **정확히 같은** `find()`가 이겨요.
④ `{*path}`는 앞의 `/`까지 포함해 나머지를 통째로 담아요.
⑤ 헤더 조건이 어긋나면 전용 응답이 없어 **404**예요. "권한 없음"이 "주소 없음"으로 보이니 실제 권한은 시큐리티로 막아요([[13-06_인가_아키텍처|13-06]]).

시작 로그에서 등록된 매핑을 볼 수 있어요(🧪 1번). 출력 형식은 `RequestMappingInfo#toString()`이에요.

```text
c.MenuController:
	{GET [/api/menus/signature]}: signature()
	{GET [/api/menus]}: list()
	{GET [/api/menus/{id}]}: find(long)
	{POST [/api/menus], consumes [application/json]}: create(Menu)
	{GET [/api/menus/images/{*path}]}: image(String)
	{GET [/api/menus], params [category]}: byCategory(String)
	{GET [/api/menus/{id}], produces [text/plain]}: receiptLine(long)
	{POST [/api/menus/{id}/sold-out], headers [X-Store-Role=OWNER]}: soldOut(long)
```

### 5.3 같은 매핑을 두 번 — 시작 실패

관리자 화면용 컨트롤러를 따로 만들면서 같은 매핑을 선언했어요.

```java
@RestController
@RequestMapping("/api/menus")
class MenuAdminController {
    @GetMapping("/{id}")                         // MenuController#find와 경로·조건이 완전히 같아요
    String findForAdmin(@PathVariable long id) { return "관리자용 " + id; }
}
```

```text
ERROR o.s.boot.SpringApplication : Application run failed
org.springframework.beans.factory.BeanCreationException: Error creating bean with name 'requestMappingHandlerMapping' …:
Ambiguous mapping. Cannot map 'menuController' method
cafe.MenuController#find(long)
to {GET [/api/menus/{id}]}: There is already 'menuAdminController' bean method
cafe.MenuAdminController#findForAdmin(long) mapped.
```

`RequestMappingInfo`(경로 문자열과 모든 조건)가 **같으면** 두 번째 등록이 거부돼 앱이 뜨지 않아요. 요청 때 터지는 것보다 나아요. 경로를 나누거나(`/admin/api/menus/{id}`) 조건을 달리해서 고쳐요.

> [!example] 🧪 직접 해보기
> 1. `--logging.level._org.springframework.web.servlet.HandlerMapping.Mappings=debug`로 띄우면 위 매핑 목록이 찍혀요. 앞의 `_`는 숨긴 로거라는 뜻이라 `org.springframework.web=debug`로는 안 나와요([[05-09_로깅|05-09]]).
> 2. `--logging.level.org.springframework.web=debug`로 `GET /api/menus/1/`을 보내면 `SimpleUrlHandlerMapping : Mapped to ResourceHttpRequestHandler […]`에 이어 `NoResourceFoundException: No static resource api/menus/1`이 찍혀요. 4.5의 "마지막 배치표"예요.
> 3. `GET /api/menus/abc`를 보내 보세요. `{id}`에는 맞지만 `long` 변환에 실패해 **400**(`MethodArgumentTypeMismatchException`)이에요. `find()`와 `receiptLine()`의 경로를 `/{id:\\d+}`로 바꾸면 숫자가 아닌 세그먼트는 후보에서 빠져 **404**가 돼요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "같은 URL에는 메서드를 하나만 매핑할 수 있다"
> **왜 그렇게 생각하기 쉬울까?** 5.3처럼 같은 주소를 두 번 쓰면 시작이 실패하니까요.
> ✅ **사실**: 중복 검사의 기준은 **`RequestMappingInfo` 전체**예요. 5.2에서 `list()`·`byCategory()`(`params`), `find()`·`receiptLine()`(`produces`)이 같은 경로에 공존했어요. 경로와 **모든 조건이 같을 때만** 시작이 실패해요.

> [!failure] ❌ 오해 2: "`/menus/1`과 `/menus/1/`은 같은 주소다"
> **왜 그렇게 생각하기 쉬울까?** 스프링 5.x까지는 트레일링 슬래시 매칭이 기본으로 켜져 있어 둘 다 같은 메서드로 갔어요.
> ✅ **사실**: 6.0에서 기본값이 `false`가 되며 deprecated됐고, 7.0에서 `setUseTrailingSlashMatch()` 자체가 **삭제**됐어요(7.0 릴리스 노트). 5.1에서 `/api/menus/1/`은 404였어요. 슬래시를 붙이는 클라이언트는 함정 3처럼 **명시적으로** 처리해요.

> [!failure] ❌ 오해 3: "`@GetMapping`과 `@PostMapping`을 같이 붙이면 둘 다 받는다"
> **왜 그렇게 생각하기 쉬울까?** 애노테이션은 붙인 만큼 적용될 것 같으니까요.
> ✅ **사실**: 한 요소에는 매핑 애노테이션이 **하나만** 유효해요. 실행해 보니 `GET`은 200, `POST`는 405였고, 시작 로그에 `Multiple @RequestMapping annotations found on … but only the first will be used` WARN이 찍혔어요. `@RequestMapping(method = {GET, POST})`로 쓰거나 메서드를 나눠요.

> [!failure] ❌ 오해 4: "매핑이 안 맞으면 무조건 404다"
> **왜 그렇게 생각하기 쉬울까?** '못 찾았다'는 404의 이미지가 강해서요.
> ✅ **사실**: 경로가 맞는 매핑이 있으면 `handleNoMatch()`가 **어긋난 조건**에 따라 405 → 415 → 406 → 400 순으로 골라요(4.2 표). 응답 코드가 곧 단서예요. `headers`만 예외라 404예요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 시작은 되는데 요청하면 500 — 변수 이름만 다른 패턴
> **증상**: 주문 번호 조회와 회원 이름 조회를 같은 모양으로 만들었더니, 앱은 잘 뜨는데 `/api/orders/7`도 `/api/orders/taein`도 500이에요.
> ```java
> @GetMapping("/{orderId}")    String byId(@PathVariable long orderId)
> @GetMapping("/{memberName}") String byMember(@PathVariable String memberName)
> ```
> ```text
> java.lang.IllegalStateException: Ambiguous handler methods mapped for '/api/orders/7':
>   {java.lang.String cafe.OrderController.byId(long), java.lang.String cafe.OrderController.byMember(java.lang.String)}
> ```
> **원인**: 시작 때 중복 검사는 패턴 **문자열**로 비교해서 둘을 다른 매핑으로 봐요. 요청 때는 둘 다 맞고 점수(1점)도 같아 1등을 못 골라요. 경로 변수의 **타입은 매칭에 쓰이지 않아요**.
> **해결**: 경로를 의미로 나눠요(`/api/orders/{id}`, `/api/members/{name}/orders`). 같은 자리를 써야 하면 정규식(`{orderId:\d+}`)으로 겹치지 않게 해요.

> [!warning] ⚠️ 함정 2: 옛 `AntPathMatcher` 패턴이 시작을 막는다
> **증상**: 오래된 프로젝트를 Boot 4로 올렸더니 시작 시 이렇게 실패해요.
> ```text
> Invalid mapping pattern detected:
> /api/**/menus
>      ^
> {*...} or ** pattern elements should be placed at the start or end of the pattern
>
> Action:
> Fix this pattern in your application or switch to the legacy parser implementation with 'spring.mvc.pathmatch.matching-strategy=ant_path_matcher'.
> ```
> **원인**: `PathPattern`은 `**`를 **처음이나 끝에만** 허용해요. Boot의 실패 분석기가 옛 파서로 돌아가는 법을 알려 주지만, 그 속성은 Boot 4.0부터 deprecated이고 4.2에서 제거될 예정이에요.
> **해결**: 패턴을 고쳐요. 실제로 받는 경로가 몇 개뿐이면 명시하고, 앞쪽이 정말 가변이면 7.0부터 되는 `/**/menus`를 써요.

> [!warning] ⚠️ 함정 3: 업그레이드 후 슬래시 붙은 호출만 404
> **증상**: 스프링 5에서 7로 올린 뒤, 모바일 앱 구버전이 부르는 `/api/menus/`만 404예요.
> **원인**: 트레일링 슬래시 매칭이 6.0에 꺼지고 7.0에 없어졌어요(오해 2).
> **해결**: 6.2의 **`UrlHandlerFilter`**로 명시적으로 고쳐요. 아래 설정으로 실행하니 `/api/menus/1/`과 `/api/menus/`가 모두 200이었어요.
> ```java
> @Bean
> FilterRegistrationBean<UrlHandlerFilter> urlHandlerFilter() {
>     return new FilterRegistrationBean<>(UrlHandlerFilter
>             .trailingSlashHandler("/api/**").wrapRequest()   // 끝 '/'를 떼고 계속 (또는 .redirect(…))
>             .build());
> }
> ```
> 자바독은 이 필터를 **보안 필터 앞**에 두라고 해요([[06-11_필터_인터셉터_AOP|06-11]]).

**베스트 프랙티스**

- **메서드에는 축약형, 클래스에는 공통 경로** — `@RequestMapping`만 쓰면 모든 HTTP 메서드를 받아 405 대신 엉뚱한 처리가 돼요.
- **매핑은 의미로 나누고 조건은 보조로** — `params`·`headers`로 갈라 놓은 매핑은 문서와 클라이언트가 헷갈려요. 표현만 다를 때 `produces`를 써요.
- **접두사는 한곳에서** — `PathMatchConfigurer#addPathPrefix("/v1", HandlerTypePredicate.forAnnotation(RestController.class))`로 모든 REST 컨트롤러 앞에 붙여요(실행 확인: `/v1/api/menus/1` 200). 버전을 경로로 할지는 [[06-16_API_버저닝|06-16]]에서 골라요.
- **404·405 진단은 매핑 로그부터** — 🧪 1·2번으로 "등록이 안 됐나, 조건이 틀렸나, 다른 매핑이 가져갔나"를 가려요.
- **옛 매칭 옵션 금지** — `setPathMatcher`·`setUrlPathHelper`·`ant-path-matcher`는 모두 제거 예정이에요.

---

## 8. 🔴 깊이 파기 — 내부 구현

`@GetMapping` 한 줄의 등록과 선택을 **Framework 7.0.9 소스**로 따라가 볼게요. `doDispatch()` 전체는 [[06-02_DispatcherServlet_흐름|06-02]]에서 봐요.

> [!info]- 🔬 소스 코드로 확인 1 — 시작할 때: 등록 (펼치기)
> 호출 순서: `RequestMappingHandlerMapping#afterPropertiesSet()`(`BuilderConfiguration`에 `PathPatternParser` 등 설정) → `AbstractHandlerMethodMapping#initHandlerMethods()` → 빈마다 `processCandidateBean()` → `isHandler()` → `detectHandlerMethods()` → `getMappingForMethod()` → `registerHandlerMethod()` → `MappingRegistry#register()`.
> - `isHandler()`는 `AnnotatedElementUtils.hasAnnotation(beanType, Controller.class)`예요. 6.0부터 타입의 `@RequestMapping`만으로는 핸들러가 아니에요(11장 문제 2).
> - `getMappingForMethod()`는 `@RequestMapping`(6.1부터 `@HttpExchange`도)의 속성을 `RequestMappingInfo.paths(…).methods(…)…build()`로 옮기고, `typeInfo.combine(info)`로 타입 쪽과 합친 뒤 경로 접두사를 붙여요.
> - `MappingRegistry#register()`는 **쓰기 잠금**(`ReentrantReadWriteLock`) 안에서 `validateMethodMapping()`으로 중복을 막아요(`"Ambiguous mapping. Cannot map '…' method …"`). 이어서 패턴 없는 경로(`getDirectPaths()`)를 `pathLookup` 색인에 넣고 `@CrossOrigin` 설정을 기록해요.
> - `registerMapping()`·`unregisterMapping()`은 public이라 실행 중에도 매핑을 바꿀 수 있어요(레퍼런스 "Explicit Registrations").
>
> 📁 `spring-webmvc/.../servlet/handler/AbstractHandlerMethodMapping.java`, `.../mvc/method/annotation/RequestMappingHandlerMapping.java`, `.../mvc/method/RequestMappingInfo.java`

> [!info]- 🔬 소스 코드로 확인 2 — 요청 때: 조회와 실패 처리 (펼치기)
> 호출 순서: `DispatcherServlet#getHandler()`(매핑 목록을 순서대로, 처음 non-null) → `AbstractHandlerMapping#getHandler()` → `RequestMappingInfoHandlerMapping#getHandlerInternal()` → `AbstractHandlerMethodMapping#getHandlerInternal()` → `initLookupPath()`(파싱된 `RequestPath`, `;` 이후 제거) → 읽기 잠금 → `lookupHandlerMethod()`.
> ```java
> List<T> directPathMatches = this.mappingRegistry.getMappingsByDirectPath(lookupPath);  // ① 색인
> if (directPathMatches != null) addMatchingMappings(directPathMatches, matches, request);
> if (matches.isEmpty()) addMatchingMappings(this.mappingRegistry.getRegistrations().keySet(), matches, request);  // ② 전체
> matches.sort(comparator);                                                              // ③ 정렬
> if (comparator.compare(bestMatch, secondBestMatch) == 0) throw new IllegalStateException("Ambiguous handler methods …");
> ```
> - ② 패턴 매핑은 **전부 순회**해요. `{id}` 패턴이 수천 개면 요청마다 그만큼 비교해요.
> - 후보 판정은 `RequestMappingInfo#getMatchingCondition()`(조건 하나라도 null이면 탈락), 정렬은 `compareTo()`: (HEAD 특례) → 경로 → params → headers → consumes → produces → version → 메서드 → 커스텀 조건. CORS 프리플라이트에서는 모호해도 예외 대신 `PREFLIGHT_AMBIGUOUS_MATCH`를 돌려줘요([[06-12_CORS|06-12]]).
> - `handleMatch()`는 요청 속성에 `BEST_MATCHING_PATTERN_ATTRIBUTE`(`/api/menus/{id}`)와 `URI_TEMPLATE_VARIABLES_ATTRIBUTE`(`{id=1}`)를 남겨요. `@PathVariable`은 이걸 읽고([[06-05_ArgumentResolver와_ReturnValueHandler|06-05]]), `ServerHttpObservationFilter`의 관측 컨텍스트도 이 패턴을 받아 메트릭 `uri` 태그가 `/api/menus/{id}`로 찍혀요.
> - `handleNoMatch()`는 `PartialMatchHelper`로 **경로가 맞는** 매핑만 모아 405(`HttpRequestMethodNotSupportedException`, OPTIONS면 `Allow` 응답) → 415 → 406 → 400(`UnsatisfiedServletRequestParameterException`) 순으로 던져요. 헤더 검사는 없어 null → 다음 `HandlerMapping`이에요.
>
> 📁 `.../servlet/handler/AbstractHandlerMapping.java`, `.../handler/AbstractHandlerMethodMapping.java`, `.../mvc/method/RequestMappingInfoHandlerMapping.java`, `.../mvc/condition/ProducesRequestCondition.java`

> [!info]- 🔬 소스 코드로 확인 3 — `PathPattern`의 점수 (펼치기)
> `PathPatternParser#parse()`는 패턴을 `PathElement` 사슬(`CaptureVariablePathElement`=`{id}`, `WildcardPathElement`=`*`, `CaptureSegmentsPathElement`=`{*path}` …)로 바꾸고, `PathPattern` 생성자가 점수를 미리 계산해요.
> ```java
> // PathElement: WILDCARD_WEIGHT = 100, CAPTURE_VARIABLE_WEIGHT = 1
> SPECIFICITY_COMPARATOR = Comparator.nullsLast(
>     Comparator.<PathPattern>comparingInt(p -> p.isCatchAll() ? 1 : 0)            // catch-all은 뒤로
>         .thenComparingInt(p -> p.isCatchAll() ? scoreByNormalizedLength(p) : 0)  // 그중 긴 것 먼저
>         .thenComparingInt(PathPattern::getScore)                                 // 점수 낮은 것 먼저
>         .thenComparingInt(PathPattern::scoreByNormalizedLength));                // 긴 것 먼저
> ```
> - `PathPattern#equals()`는 **패턴 문자열**(과 구분자·대소문자 옵션)만 비교해요. 그래서 `/{orderId}`와 `/{memberName}`은 등록 때 다른 매핑이에요(함정 1).
> - 레퍼런스의 "변수 1, 와일드카드 1, `**` 2" 설명은 `AntPathMatcher` 비교기 기준이에요.
> - `hasPatternSyntax()`가 거짓인 패턴(점수 0, catch-all·`?` 없음)만 `pathLookup` 색인에 들어가요.
>
> 📁 `spring-web/.../web/util/pattern/PathPattern.java`, `.../PathElement.java`, `.../PatternParseException.java`

> [!info]- 🔬 설계 의도 — 검증은 시작 때, 조회는 빠르게, 규칙은 명시적으로 (펼치기)
> - **빨리 실패**: 완전한 중복은 시작 때 막아요. "어떤 요청이 둘 다에 맞는가"는 모든 URL을 시험해야 알 수 있어 요청 때로 미뤄요(함정 1).
> - **파싱은 한 번, 모호성은 0**: 미리 파싱한 구조로 인코딩 문제를 줄이고, `**`를 처음·끝에 하나만 허용해 구체성을 항상 정할 수 있게 했어요(`PathPattern` 자바독).
> - **관대함 걷어 내기**: 접미사 매칭(`/menus.json`)은 확장자로 응답 형식을 바꿔 RFD(Reflected File Download) 위험이 있었고(레퍼런스 "Suffix Match and RFD"), 트레일링 슬래시 매칭은 한 핸들러에 URL을 여러 개 몰래 대응시켰어요. 둘 다 "등록한 그대로만, 변환은 명시적으로"로 정리됐어요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | Spring 2.5 (2007) | `@RequestMapping` | 상속 없는 애노테이션 컨트롤러 |
> | 3.0 · 3.1 | `{id}`·`@PathVariable` · `RequestMappingHandlerMapping`/`RequestMappingInfo` | 지금의 조건 모델 |
> | 4.3 | `@GetMapping` 등 축약형 | 메서드별 선언 |
> | 5.0 · 5.3 | `PathPattern`(WebFlux 기본) · MVC 선택 가능, 직접 경로 색인, 접미사 매칭 기본 해제 | 파싱된 패턴으로 |
> | Boot 2.6 | `matching-strategy` 기본값 `path-pattern-parser` | Boot 앱이 먼저 바뀜 |
> | 6.0 | Framework 기본 `PathPatternParser`, **트레일링 슬래시 매칭 기본 해제·deprecated**, 타입 `@RequestMapping`만으론 컨트롤러 아님 | 명시적 매핑 |
> | 6.1 · 6.2 | `RouterFunctionMapping` order 3 → **-1**, 서버 쪽 `@HttpExchange` · `UrlHandlerFilter` | 함수형 먼저, 슬래시 이행 도구 |
> | **7.0** | 접미사·트레일링 슬래시 옵션, `matchOptionalTrailingSeparator` **삭제**, MVC의 `PathMatcher` deprecated, **앞쪽 `**`**(`/**/pages`) 허용, `version` 속성 | `AntPathMatcher` 졸업 |
> | **Boot 4.0 / 4.2** | `ant-path-matcher` deprecated / `spring.mvc.pathmatch.matching-strategy` 속성 전체가 deprecated("Path matching is no longer configurable") | Boot 쪽 마무리 |
> | **7.1 (2026-11 예정)** | RFC 10008 **HTTP `QUERY`**(본문 있는 멱등 조회), `HandlerMappingIntrospector` 제거 | 7.0.9엔 `QUERY` 없음 |
>
> 7.1의 `QUERY`는 최소 지원이라 축약형 없이 `@RequestMapping(method = RequestMethod.QUERY, consumes = …)`로 써요(7.1 릴리스 노트 미리보기). `HandlerMappingIntrospector`는 Spring Security가 MVC와 경로 매칭을 맞추던 SPI예요([[13-13_시큐리티_6에서_7_마이그레이션|13-13]]).

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 시작 때 `@Controller` 메서드마다 `RequestMappingInfo`(경로 + 조건)를 `MappingRegistry`에 등록. **완전히 같으면 시작 실패**.
> - 요청 때 조건이 **모두** 맞는 후보 중 가장 구체적인 것: catch-all 꼴찌, 변수 1점·`*` 100점, 같으면 긴 패턴, 다음은 조건 많은 쪽. 동점이면 500.
> - 안 맞으면 405 → 415 → 406 → 400, 경로도 안 맞으면 다음 `HandlerMapping`(결국 정적 리소스 → 404).
> - 7.0은 `PathPattern`만 남기는 중: 트레일링 슬래시·접미사 매칭 삭제, `**`는 처음·끝에만.
> - 🔑 **한 문장 암기**: "**개점 전에 배치표를 검사하고, 주문이 오면 가장 구체적인 담당을 고르고, 없으면 왜 없는지 말해 준다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[06-02_DispatcherServlet_흐름|06-02 DispatcherServlet 흐름]], [[01-09_HTTP_핵심|01-09 HTTP 메서드·상태 코드·헤더]], [[01-03_애노테이션과_리플렉션|01-03 합성 애노테이션]]
- 이 장을 기반으로 하는 개념: [[06-04_요청_데이터_받기|06-04 값 받기]] → [[06-05_ArgumentResolver와_ReturnValueHandler|06-05 리졸버]] → [[06-06_HttpMessageConverter|06-06 콘텐츠 협상]] · [[06-16_API_버저닝|06-16 version]] · [[06-17_함수형_엔드포인트|06-17 RouterFunction]] · [[06-19_REST_API_설계_실전|06-19 URI 설계]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 아래 컨트롤러에 다섯 요청을 보내면 각각 어느 메서드(A~E)가 받을까요?

```java
@RestController
@RequestMapping("/quiz")
class QuizController {
    @GetMapping("/coupons/{code}")                 String a() { return "A"; }
    @GetMapping("/coupons/welcome")                String b() { return "B"; }
    @GetMapping("/coupons/*")                      String c() { return "C"; }
    @GetMapping("/coupons/**")                     String d() { return "D"; }
    @GetMapping("/coupons/{code}/members/{name}")  String e() { return "E"; }
}
```
`/quiz/coupons/welcome` · `/quiz/coupons/SPRING10` · `/quiz/coupons/SPRING10/members/taein` · `/quiz/coupons/SPRING10/history` · `/quiz/coupons`

> [!success]- 정답과 해설
> **B · A · E · D · D**예요(실행 확인).
> - `welcome`: A(1점)·B(0점)·C(100점)·D(catch-all) 중 리터럴 **B**.
> - `SPRING10`: A·C·D 중 1점인 **A**. **C는 A가 있는 한 절대 못 이겨요**.
> - `SPRING10/members/taein`: E(2점)와 D 중 catch-all은 꼴찌라 **E**.
> - `SPRING10/history`: 세그먼트가 둘이라 **D**뿐이에요.
> - `/quiz/coupons`: `**`는 **0개 세그먼트**에도 맞아서 **D**예요.

**문제 2. (버그 찾기)** 쿠폰 조회 API를 만들었는데 `GET /api/coupons/WELCOME`이 404예요. 시작 로그에 오류도 없어요. 원인은?

```java
@Component
@ResponseBody
@RequestMapping("/api/coupons")
class CouponController {
    @GetMapping("/{code}")
    String find(@PathVariable String code) { return "쿠폰 " + code; }
}
```

> [!success]- 정답과 해설
> `isHandler()`는 타입에 **`@Controller`**(또는 그걸 품은 `@RestController`)가 있는지만 봐요. 6.0부터 타입의 `@RequestMapping`만으로는 컨트롤러로 감지하지 않아요. 빈은 만들어지지만 매핑이 **하나도 등록되지 않아** 요청이 정적 리소스 핸들러까지 내려가 404가 돼요(실행 확인). `@RestController`로 바꾸면 돼요. 🧪 1번 매핑 로그에 `CouponController`가 없는 게 단서예요.

**문제 3. (설계 선택)** 스프링 5에서 7로 올리는데, 구버전 모바일 앱이 `GET /api/menus/`와 `POST /api/orders/`(JSON 본문)를 끝 슬래시를 붙여 불러요. 앱 강제 업데이트까지 석 달이 걸려요. 어떻게 할까요?

> [!success]- 정답과 해설
> 컨트롤러마다 `@GetMapping({"", "/"})`를 다는 건 지저분하고 빠뜨리기 쉬워요. **`UrlHandlerFilter.trailingSlashHandler("/api/**").wrapRequest()`**가 알맞아요. 서버 안에서 끝 `/`를 떼고 계속 처리하니 `POST`와 본문이 그대로예요. `redirect(PERMANENT_REDIRECT)`(308)는 왕복이 늘고 구버전 앱이 리다이렉트를 제대로 따르는지 확인해야 해요. 앞단 프록시 재작성도 좋아요. 어느 쪽이든 **보안 필터 앞**에 두고, 석 달 뒤 지우기 쉽게 범위를 `/api/**`로 좁혀요.

---

## 12. 🎤 면접 질문

> [!question]- Q. 스프링 MVC는 URL과 컨트롤러 메서드를 어떻게 연결하나요?
> 시작할 때 `RequestMappingHandlerMapping`이 `@Controller` 빈의 메서드마다 경로와 조건을 묶은 `RequestMappingInfo`를 만들어 `MappingRegistry`에 등록하고, 완전한 중복이면 시작을 실패시킵니다. 요청이 오면 리터럴 경로는 색인으로, 패턴은 전체 순회로 후보를 찾아 조건이 모두 맞는 것 중 가장 구체적인 `HandlerMethod`를 돌려줍니다.
>
> ↳ **꼬리 질문**: 아무것도 안 맞으면? → 경로가 맞는 매핑이 있으면 어긋난 조건에 따라 405·415·406·400, 없으면 null을 돌려 다음 `HandlerMapping`으로 갑니다. Boot에서는 정적 리소스 핸들러가 받아 404가 됩니다.

> [!question]- Q. 여러 매핑이 동시에 맞으면 어떻게 고르나요?
> 경로를 먼저 비교합니다. catch-all(`**`, `{*path}`)은 가장 뒤, 그다음 점수(변수 1, 와일드카드 100)가 낮은 쪽, 같으면 긴 패턴입니다. 경로가 같으면 params·headers 수, consumes·produces 구체성, 메서드 명시 여부 순입니다.
>
> ↳ **꼬리 질문**: `/{orderId}`와 `/{memberName}`을 같이 두면? → 등록은 되지만 요청 때 동점이라 `Ambiguous handler methods`로 500이 납니다. 경로 변수 타입은 매칭에 쓰이지 않습니다.

> [!question]- Q. `PathPattern`과 `AntPathMatcher`의 차이는?
> `AntPathMatcher`는 문자열끼리 매번 비교하고, `PathPattern`은 미리 파싱한 패턴을 파싱된 경로와 세그먼트 단위로 맞춰 인코딩 처리가 정확하고 빠릅니다. `{*path}`를 지원하고 `**`를 처음·끝에 하나만 허용해 구체성 비교의 모호함을 없앴습니다. 6.0부터 기본이고, 7.0에서 MVC의 `PathMatcher` 사용은 deprecated입니다.
>
> ↳ **꼬리 질문**: `/api/**/menus` 같은 옛 패턴은? → 시작이 실패합니다. 받는 경로를 명시하거나 `/**/menus`처럼 앞쪽 `**`(7.0)로 바꿉니다.

> [!question]- Q. 트레일링 슬래시 매칭은 어떻게 바뀌었고, 어떻게 대처하나요?
> `/menus`와 `/menus/`를 암묵적으로 같은 핸들러에 대응시키던 규칙이 6.0에서 기본 해제·deprecated, 7.0에서 삭제됐습니다. 프록시 재작성, 6.2의 `UrlHandlerFilter`, 또는 꼭 필요한 경로만 두 개 선언하는 식으로 명시적으로 처리합니다.
>
> ↳ **꼬리 질문**: 접미사 매칭은? → `/menus.json`처럼 확장자로 응답 형식을 바꾸던 기능으로, RFD 위험 때문에 5.3에서 기본 해제, 7.0에서 삭제됐습니다. 형식은 `Accept` 헤더로 협상합니다.

---

## ✅ 셀프 체크

- [ ] 축약형과 클래스·메서드 `@RequestMapping` 결합으로 경로와 다섯 가지 조건을 선언할 수 있다
- [ ] 리터럴·`{id}`·`*`·`**`·`{*path}`가 섞인 매핑에서 이길 메서드를 점수 규칙으로 예측할 수 있다
- [ ] `Ambiguous mapping`(시작 실패)·`Ambiguous handler methods`(500)·404·405·415·406·400의 원인 조건을 짚을 수 있다
- [ ] `MappingRegistry` 등록·`lookupHandlerMethod` 조회 흐름과 `HandlerMapping` 순서를 설명할 수 있다
- [ ] 트레일링 슬래시·접미사 매칭 삭제와 `AntPathMatcher` deprecated의 역사를 말하고 옛 코드를 옮길 수 있다

## 📚 참고 자료

- [Spring Framework Reference — Mapping Requests](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-requestmapping.html) · [Path Matching (MVC Config)](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-config/path-matching.html) — 확인 2026-11-05
- Spring Framework 위키 — 5.3 · 6.0 · 6.1 · 6.2 · 7.0 · 7.1(미리보기) 릴리스 노트, Spring Boot 위키 — 2.6 릴리스 노트, 4.2.0-M1 설정 변경 목록 — 확인 2026-11-05
- 소스 대조: `spring-framework` v7.0.9 — `RequestMapping`·`GetMapping`·`RequestMethod`, `AbstractHandlerMapping`, `AbstractHandlerMethodMapping`, `RequestMappingHandlerMapping`, `RequestMappingInfo(HandlerMapping)`, `*RequestCondition`, `PathPattern`·`PathElement`·`PatternParseException`, `PathMatchConfigurer`, `WebMvcConfigurationSupport`, `UrlHandlerFilter`, `AntPathMatcher` / `spring-boot` v4.1.1 — `WebMvcAutoConfiguration`, `WebMvcProperties`, `WelcomePage(NotAcceptable)HandlerMapping`
- 실행 확인: 5장 응답·매핑 로그·시작 실패, 함정 1~3, 오해 3, `HandlerMapping` 순서, `addPathPrefix`, 🧪 2·3, 문제 1·2 (Boot 4.1.1 · JDK 21). 406은 소스 대조만 했어요.

---

⬅️ 이전: [[06-02_DispatcherServlet_흐름|06-02 DispatcherServlet 요청 처리 흐름 완전 해부]] · 🗺 [[06-00_Spring_MVC_개요|파트 지도]] · ➡️ 다음: [[06-04_요청_데이터_받기|06-04 요청 데이터 받기]]
