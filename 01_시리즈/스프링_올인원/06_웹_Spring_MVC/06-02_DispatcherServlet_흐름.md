---
id: "06-02"
title: "DispatcherServlet 요청 처리 흐름 완전 해부"
part: "06 Spring Web MVC"
track: "웹"
type: chapter
level: 실무
status: 완료
animation: 계획
star: true
verified: 2026-11-05
versions: "Spring Framework 7.0 · Spring Boot 4.1 (예제는 Boot 4.1.1 · JDK 21에서 실행 확인)"
tags: [spring, spring/web]
---

# 06-02. DispatcherServlet 요청 처리 흐름 완전 해부

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 요청 하나가 컨트롤러에 닿고 응답이 되기까지 정확히 어떤 경로를 지날까?
>
> 이 장을 마치면,
> - `doDispatch()`의 단계(핸들러 찾기 → `preHandle` → 어댑터 → 실행 → `postHandle` → 결과 처리 → `afterCompletion`)를 **순서대로 설명할 수 있어요**
> - 특수 빈 8가지와 단계별 확장 포인트를 **짝지을 수 있어요**
> - 초기화(`initStrategies`·`DispatcherServlet.properties`)와 Boot의 자동 등록을 **설명할 수 있어요**
> - 인터셉터 순서와 `postHandle`·`afterCompletion`의 한계를 로그로 **확인하고 함정을 피할 수 있어요**
> - 루트/서블릿 컨텍스트 계층과 Boot의 단일 컨텍스트를 **구분할 수 있어요**
>
> ⏱ 40분 · 난이도 🟡 실무 · 선수 지식: [[06-01_웹_애플리케이션의_진화|06-01 웹 애플리케이션의 진화]], [[01-10_서블릿과_서블릿_컨테이너|01-10 서블릿 컨테이너]] · 📌 기준 Spring Framework 7.0 · Boot 4.1 (확인 2026-11-05)

> **한 줄 요약**: `DispatcherServlet`은 일을 직접 하지 않고 **정해진 순서로 부품에게 묻는 지휘자**예요. HandlerMapping이 "누가", HandlerAdapter가 "어떻게 부를지", HttpMessageConverter·ViewResolver가 "어떻게 내보낼지", HandlerExceptionResolver가 "실패하면 무엇을"에 답하고, 인터셉터는 그 사이에 끼어들어요.

🗺 **지금 어디쯤?** `웹` › `06 Spring Web MVC` › **DispatcherServlet 흐름** — 앞 장에서 프론트 컨트롤러가 왜 생겼는지 봤어요. 이 장에서는 그 입구 안에서 요청 한 통이 지나는 **전체 경로**를 실제 로그로 따라가고, 다음 장부터 경로의 정거장(핸들러 매핑 → 인자 처리 → 메시지 변환 …)을 하나씩 확대해요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **DispatcherServlet** | 스프링 MVC의 **입구 서블릿**. 모든 요청을 받아 아래 부품들에게 차례로 맡겨요 |
| **핸들러(handler)** | 요청을 실제로 처리하는 객체. `@RequestMapping` 메서드(`HandlerMethod`)가 대표예요 |
| **HandlerMapping** | 요청을 보고 "이 요청은 이 핸들러"를 찾아 주는 부품 |
| **HandlerInterceptor** | 핸들러 앞뒤에 끼어드는 공통 처리기. `preHandle`·`postHandle`·`afterCompletion` 세 시점 |
| **HandlerExecutionChain** | 핸들러 + 이 요청에 걸릴 인터셉터 목록을 묶은 **실행 꾸러미** |
| **HandlerAdapter** | 모양이 다른 핸들러도 같은 `handle()`로 부르게 해 주는 **어댑터** |
| **ModelAndView** | "화면 이름 + 화면에 넘길 데이터". `@ResponseBody` 응답이면 `null`이에요 |
| **ViewResolver · View** | 뷰 이름을 화면 객체로 바꾸는 부품 · HTML 등을 그려 응답에 쓰는 객체 |
| **HttpMessageConverter** | 객체 ↔ 요청·응답 본문(JSON 등) 변환기 |
| **HandlerExceptionResolver** | 처리 중 난 예외를 응답(상태 코드·오류 본문·오류 화면)으로 바꾸는 부품 |
| **특수 빈(special bean)** | `DispatcherServlet`이 찾아 쓰는 위 부품 빈들. 갈아 끼울 수 있어 **전략(strategy)이라고도** 해요 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

[[06-01_웹_애플리케이션의_진화|06-01]] 5.2의 미니 프론트 컨트롤러는 입구를 하나로 모았지만, **단계가 한 메서드에 굳어** 있었어요.

```java
// 06-01의 CafeFrontServlet#service 요약 (읽기용)
CafeHandler handler = handlers.get(req.getMethod() + " " + req.getPathInfo());  // 찾기: Map 하나뿐
try {
    json.writeValue(resp.getWriter(), handler.handle(req));                     // 부르기: CafeHandler만, 결과: JSON만
} catch (NoSuchElementException e) {                                            // 예외: catch 목록 고정
    error(resp, 404, "주문이 없어요");
}
```

☕ Spring Café가 커지자 이 메서드를 매주 고쳤어요.

1. **찾는 규칙이 하나** — `/menus/{name}` 같은 경로 변수, 정적 파일을 넣으려면 입구를 고쳐요.
2. **핸들러·결과 모양이 하나** — 옛 코드는 못 부르고, 점주 화면용 HTML이 필요해지자 분기가 섞였어요.
3. **공통 처리·예외 규칙이 하드코딩** — 요청 로그, '점검 중' 차단, 새 예외의 `catch`를 모두 입구에 넣었어요.

**해결 아이디어**: **순서는 입구에 고정하고, 단계마다 '방법'은 인터페이스로 빼서 빈으로 갈아 끼우자.** 템플릿 메서드와 전략 패턴의 조합이에요([[01-02_스프링_속_디자인_패턴|01-02]]). 이게 `DispatcherServlet`과 특수 빈이에요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 카운터의 **주문 접수 직원**(`DispatcherServlet`)은 음료를 만들지 않고, 주문서마다 같은 순서로 움직여요.
> 1. **담당자 배치표**(HandlerMapping)에서 "라떼는 바리스타 김"과 들러야 할 **주방 입구 체크 담당**(인터셉터)을 찾아요. 둘을 묶은 게 **작업 지시서**(HandlerExecutionChain)예요.
> 2. 체크 담당들이 차례로 확인해요(`preHandle`). 한 명이라도 "주문 마감"이면 끝나요.
> 3. 직원마다 일 받는 방식이 달라, **직원 유형별 업무 요령 카드**(HandlerAdapter)대로 주문을 넘겨요.
> 4. 테이크아웃이면 **통역사**(HttpMessageConverter)가 컵에 담고, 매장 식사면 **플레이팅 담당**(ViewResolver·View)이 접시에 담아요.
> 5. 사고가 나면 **사고 처리 담당**(HandlerExceptionResolver)이 손님에게 할 말을 정해요.
> 6. 끝나면 체크 담당들이 **들어온 역순으로** 뒷정리해요(`afterCompletion`).
>
> **비유와 실제가 다른 점**: 접수 직원은 한 명(서블릿 인스턴스 하나)인데 손님 수백 명을 **동시에** 응대해요 — 요청마다 스레드가 같은 순서를 밟아요. 테이크아웃(`@ResponseBody`)은 바리스타 손에서 이미 컵에 담겨, 뒤의 체크 담당(`postHandle`)이 스티커를 붙이기엔 늦을 수 있어요(7장 함정 1). 그리고 배치표·요령 카드는 바꿔도 **순서는 못 바꿔요**.

---

## 4. 🟢 핵심 개념과 동작 원리

> [!todo] 🎬 애니메이션 계획 — `06-02-dispatcher-flow.svg`
> 요청 봉투가 DispatcherServlet을 중심으로 매핑 → 어댑터 → 컨트롤러 → 변환기 부서를 돌고 응답 봉투가 되어 나가는 장면. 아래 단계 설명이 그림의 각 장면과 1:1로 대응해요.

`GET /api/menus/라떼` 한 통을 따라가요(5.1에서 실제 로그로 확인해요).

1. **입구** — 필터를 통과한 요청이 와요. `FrameworkServlet`이 요청·로케일을 스레드에 묶고([[01-07_동시성_기초와_ThreadLocal|01-07]]), `doService()`가 `doDispatch()`를 불러요.
2. **매핑 부서** — `getHandler()`가 HandlerMapping들에게 차례로 물어요. `RequestMappingHandlerMapping`이 `MenuController#find(String)`을 찾고, 경로에 맞는 인터셉터를 붙여 `HandlerExecutionChain`으로 줘요. 아무도 못 찾으면 `NoHandlerFoundException`(404)이에요.
3. **앞 체크** — `applyPreHandle()`이 `preHandle()`을 **등록 순서대로** 불러요. 하나라도 `false`면 이미 통과한 인터셉터의 `afterCompletion()`만 부르고 끝내요.
4. **어댑터 부서** — `getHandlerAdapter()`가 어댑터마다 `supports(handler)`를 묻고, 처음 "예"라고 한 것을 골라요. `HandlerMethod`면 `RequestMappingHandlerAdapter`예요.
5. **컨트롤러 → 변환기 부서** — `ha.handle()`이 인자를 만들어 컨트롤러를 부르고, `@ResponseBody`면 **이 안에서** `HttpMessageConverter`가 JSON을 쓴 뒤 `ModelAndView`로 `null`을 돌려줘요.
6. **뒤 체크** — `applyPostHandle()`이 `postHandle()`을 **역순으로** 불러요. 예외가 났으면 건너뛰어요.
7. **결과 처리** — `processDispatchResult()`가 예외면 HandlerExceptionResolver들에게 묻고, `ModelAndView`가 있으면 `render()`로 ViewResolver → View를 거쳐 그려요.
8. **응답 봉투** — `afterCompletion()`을 역순으로 부르고 응답이 나가요.

```mermaid
flowchart TD
    A["요청 (필터 통과)"] --> B["② getHandler"]
    B -->|못 찾음| N["NoHandlerFoundException"]
    B --> C["③ preHandle A → B"]
    C -->|false| S["통과한 것만 afterCompletion, 종료"]
    C --> D["④ getHandlerAdapter"]
    D --> E["⑤ ha.handle<br>@ResponseBody면 여기서 본문 작성"]
    E --> F["⑥ postHandle B → A"]
    E -.->|예외| G
    N -.-> G
    F --> G["⑦ processDispatchResult<br>예외 → Resolver · ModelAndView → render"]
    G --> H["⑧ afterCompletion B → A"]
```

### 4.1 특수 빈 — 각 단계의 '방법'을 정하는 전략

| 전략 인터페이스 | 빈이 없을 때 기본값 (`DispatcherServlet.properties`) | Boot 4.1.1 앱에서 실제로 잡힌 것 (5.3) |
|---|---|---|
| `MultipartResolver` | 없음 (멀티파트 처리 안 함) | `StandardServletMultipartResolver` |
| `LocaleResolver` | `AcceptHeaderLocaleResolver` | 같음 |
| `HandlerMapping` (목록) | `BeanNameUrlHandlerMapping`, `RequestMappingHandlerMapping`, `RouterFunctionMapping` | 6개 (정적 리소스·웰컴 페이지용 포함) |
| `HandlerAdapter` (목록) | `HttpRequestHandlerAdapter`, `SimpleControllerHandlerAdapter`, `RequestMappingHandlerAdapter`, `HandlerFunctionAdapter` | 같은 4개 |
| `HandlerExceptionResolver` (목록) | `ExceptionHandlerExceptionResolver`, `ResponseStatusExceptionResolver`, `DefaultHandlerExceptionResolver` | Boot의 `DefaultErrorAttributes` + 기본 3개를 담은 `HandlerExceptionResolverComposite` |
| `RequestToViewNameTranslator` | `DefaultRequestToViewNameTranslator` | 같음 |
| `ViewResolver` (목록) | `InternalResourceViewResolver` | 4개 (`ContentNegotiatingViewResolver` 등) |
| `FlashMapManager` | `SessionFlashMapManager` | 같음 |

- **목록형 네 가지**는 타입이 맞는 빈을 **부모 컨텍스트까지 전부** 모아 `@Order`로 정렬하고, 요청마다 앞에서부터 물어 **처음 답한 것**을 써요.
- **단일형 네 가지**는 **정해진 빈 이름**(`multipartResolver`, `localeResolver`, `viewNameTranslator`, `flashMapManager`)으로만 찾아요(11장 문제 2).
- 기본값 파일은 빈이 **하나도 없을 때만** 써요("Not meant to be customized by application developers."). Boot에서는 `WebMvcAutoConfiguration`이 모두 만들어 두므로 쓰이지 않아요.

### 4.2 초기화와 Boot의 등록

`DispatcherServlet`도 서블릿이라 `init()`이 **한 번** 불려요. 그때 `initStrategies()`가 위 표 순서로 특수 빈을 찾아 필드에 담고, 요청 처리 중에는 이 목록만 돌아요. 시점은 **load-on-startup**이 정해요. Boot 기본값 `spring.mvc.servlet.load-on-startup=-1`이면 **첫 요청 때**라, 실행해 보니 `Initializing Servlet 'dispatcherServlet'`이 첫 요청 스레드에서 찍혔어요. `=1`이면 `Tomcat started` **전에** 찍혀요.

등록은 `DispatcherServletAutoConfiguration`이 해요([[05-05_자동_구성의_원리|05-05]]). `dispatcherServlet` **빈**을 만들고, `DispatcherServletRegistrationBean`이 톰캣 시작 때 그 서블릿을 `spring.mvc.servlet.path`(기본 `/`)에 등록해요([[01-10_서블릿과_서블릿_컨테이너|01-10]] 4.6). 빈이라서 `ApplicationContextAware`로 Boot 컨텍스트를 주입받아요.

### 4.3 HandlerExecutionChain과 인터셉터 순서

인터셉터 A, B를 이 순서로 등록하면 이렇게 돌아요.

```text
preHandle        A → B → (핸들러)
postHandle       B → A          ← 핸들러에서 예외가 나면 건너뜀
afterCompletion  B → A          ← preHandle이 true였던 것만, 예외가 나도 실행
```

체인은 "어디까지 통과했나"를 기억해서, B가 `false`면 A의 `afterCompletion`만 불러요. 체인은 HandlerMapping이 만들어요. 등록 방법과 필터·AOP 비교는 [[06-11_필터_인터셉터_AOP|06-11]]에서 다뤄요.

### 4.4 컨텍스트 계층 — 루트/서블릿, 그리고 Boot

전통 구성(WAR + `WebApplicationInitializer`)에서는 `ContextLoaderListener`가 **루트 컨텍스트**(서비스·리포지토리)를, `DispatcherServlet`이 자기 **서블릿 컨텍스트**(컨트롤러·특수 빈)를 만들고 루트를 부모로 둬요(`getRootConfigClasses()`·`getServletConfigClasses()`). 자식은 부모 빈을 보지만 반대는 안 돼요. 특수 빈을 `beansOfTypeIncludingAncestors`로 찾는 이유예요. Boot는 **컨텍스트 하나**예요. 5.3에서 찍어 보니 `servlet ctx == root ctx ? true, parent=null`이었어요. 이중 스캔 함정은 [[02-15_BeanDefinition과_컨텍스트_계층|02-15]]에서 다뤄요.

### 4.5 단계별 확장 포인트

| 단계 | 확장 포인트 | 자세히 |
|---|---|---|
| 입구 밖 · 앞뒤 공통 처리 | `Filter` · `HandlerInterceptor` | [[06-11_필터_인터셉터_AOP\|06-11]] |
| 핸들러 찾기 | `HandlerMapping`, `@RequestMapping` 조건, `RouterFunction`, API 버전 | [[06-03_핸들러_매핑과_RequestMapping\|06-03]], [[06-17_함수형_엔드포인트\|06-17]], [[06-16_API_버저닝\|06-16]] |
| 인자·반환값 | `HandlerMethodArgumentResolver`, `HandlerMethodReturnValueHandler` | [[06-05_ArgumentResolver와_ReturnValueHandler\|06-05]] |
| 본문 변환 | `HttpMessageConverter`, `ResponseBodyAdvice` | [[06-06_HttpMessageConverter\|06-06]], [[06-08_응답_만들기와_ProblemDetail\|06-08]] |
| 예외 → 응답 | `HandlerExceptionResolver`, `@ExceptionHandler` | [[06-10_예외_처리_전략\|06-10]] |
| 화면 그리기 | `ViewResolver`, `View` | [[06-14_뷰_렌더링_SSR\|06-14]] |
| 비동기 · 멀티파트 | `AsyncHandlerInterceptor` · `MultipartResolver` | [[06-15_비동기_요청_처리\|06-15]], [[06-13_파일_업로드와_다운로드\|06-13]] |

---

## 5. 🟡 코드로 보기

> Boot 4.1.1 · JDK 21 · `spring-boot-starter-webmvc` 한 앱으로 실행했어요. 모든 파일은 `package cafe;`이고 `import`는 생략했어요. 로그는 핵심 줄만 남기고 타임스탬프·스레드를 지웠어요.

### 5.1 최소 예제 — 요청 한 통을 로그로 따라가기

```java
record MenuResponse(String name, int price) {}

@RestController
@RequestMapping("/api/menus")
class MenuController {
    private final Map<String, Integer> prices = Map.of("아메리카노", 4_500, "라떼", 5_000);

    @GetMapping("/{name}")
    MenuResponse find(@PathVariable String name) {
        System.out.println("    [컨트롤러] find(" + name + ")");
        Integer price = prices.get(name);
        if (price == null) throw new MenuNotFoundException(name);     // 5.2
        return new MenuResponse(name, price);
    }
}

class StepLogInterceptor implements HandlerInterceptor {               // ① 세 시점을 찍는 인터셉터
    private final String name;
    StepLogInterceptor(String name) { this.name = name; }

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) {
        System.out.println("  [" + name + "] preHandle   handler=" + handler);
        return true;
    }

    @Override
    public void postHandle(HttpServletRequest req, HttpServletResponse res, Object handler, ModelAndView mv) {
        System.out.println("  [" + name + "] postHandle  mv=" + mv + ", committed=" + res.isCommitted());
    }

    @Override
    public void afterCompletion(HttpServletRequest req, HttpServletResponse res, Object handler, Exception ex) {
        System.out.println("  [" + name + "] afterCompletion status=" + res.getStatus() + ", ex=" + ex);
    }
}

@Configuration
class WebConfig implements WebMvcConfigurer {
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new StepLogInterceptor("A")).addPathPatterns("/api/**");   // ② 등록 순서 A, B
        registry.addInterceptor(new StepLogInterceptor("B")).addPathPatterns("/api/**");
        registry.addInterceptor(new MaintenanceInterceptor()).addPathPatterns("/api/orders/**"); // 5.2
    }
}
```

`application.properties`에 `logging.level.org.springframework.web=TRACE`를 두고(③) `GET /api/menus/라떼`를 보낸 실제 출력이에요.

```text
DispatcherServlet : GET "/api/menus/%EB%9D%BC%EB%96%BC", parameters={}, headers={masked} in DispatcherServlet 'dispatcherServlet'
RequestMappingHandlerMapping : Mapped to cafe.MenuController#find(String)              ← ④
  [A] preHandle   handler=cafe.MenuController#find(String)
  [B] preHandle   handler=cafe.MenuController#find(String)
HandlerMethod : Arguments: [라떼]                                                        ← ⑤
    [컨트롤러] find(라떼)
RequestResponseBodyMethodProcessor : Writing [MenuResponse[name=라떼, price=5000]]
  [B] postHandle  mv=null, committed=false
  [A] postHandle  mv=null, committed=false
DispatcherServlet : No view rendering, null ModelAndView returned.                       ← ⑥
  [B] afterCompletion status=200, ex=null
  [A] afterCompletion status=200, ex=null
DispatcherServlet : Completed 200 OK, headers={masked}
// 응답: 200 application/json {"name":"라떼","price":5000}
```

① 세 메서드는 모두 `default`라 필요한 것만 구현해도 돼요.
② `addPathPatterns`로 등록하면 경로가 맞을 때만 체인에 들어가요(`MappedInterceptor`).
③ 레퍼런스는 TRACE를 "debugging any issue"용으로 설계했다고 해요([[05-09_로깅|05-09]]).
④ `getHandler()` 결과예요. 이어서 `preHandle`이 A → B로 돌아요.
⑤ 여기부터 `ha.handle()` 안이에요. 인자를 만들고 컨트롤러를 부른 뒤, 반환값 처리기가 JSON을 **썼어요**. `postHandle`보다 **먼저**예요.
⑥ `ModelAndView`가 `null`이라 `processDispatchResult()`가 렌더링을 건너뛰었어요.

### 5.2 실무 예제 — 예외가 날 때, `preHandle`이 막을 때

같은 앱에 예외 처리기와 '주문 시스템 점검 중' 인터셉터를 더했어요. `/api/orders/{id}`에는 평범한 `OrderController`가 있어요.

```java
class MenuNotFoundException extends RuntimeException {
    MenuNotFoundException(String name) { super("없는 메뉴: " + name); }
}

@RestControllerAdvice
class CafeExceptionHandler {
    @ExceptionHandler
    ProblemDetail menuNotFound(MenuNotFoundException e) {                 // ① 예외 → RFC 9457 응답
        System.out.println("    [예외 처리] " + e.getMessage());
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }
}

class MaintenanceInterceptor implements HandlerInterceptor {
    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws Exception {
        System.out.println("  [점검] preHandle → false (주문 시스템 점검 중)");
        res.sendError(503, "주문 시스템 점검 중");                           // ② 막을 땐 응답도 직접
        return false;
    }
}
```

DEBUG 레벨로 두 요청을 보낸 실제 출력이에요.

```text
# GET /api/menus/모카 → 404 application/problem+json {"detail":"없는 메뉴: 모카",…}
  [A] preHandle …   [B] preHandle …
    [컨트롤러] find(모카)
ExceptionHandlerExceptionResolver : Using @ExceptionHandler cafe.CafeExceptionHandler#menuNotFound(MenuNotFoundException)
    [예외 처리] 없는 메뉴: 모카
  [B] afterCompletion status=404, ex=null                                  ← ③
  [A] afterCompletion status=404, ex=null

# GET /api/orders/1 → 503 {"status":503,"error":"Service Unavailable",…}
  [A] preHandle …   [B] preHandle …
  [점검] preHandle → false (주문 시스템 점검 중)
  [B] afterCompletion status=503, ex=null                                  ← ④
  [A] afterCompletion status=503, ex=null
DispatcherServlet : "ERROR" dispatch for GET "/error", parameters={}       ← ⑤
```

① `processDispatchResult()`가 리졸버를 차례로 물어 `ExceptionHandlerExceptionResolver`가 처리했어요([[06-10_예외_처리_전략|06-10]]).
② `false`는 "응답은 인터셉터가 처리했다"는 뜻이에요(7장 함정 3).
③ `postHandle`이 **없어요**. 리졸버가 처리한 예외라 `afterCompletion`의 `ex`도 `null`이에요(6장 오해 2).
④ 컨트롤러는 안 불렸고, `true`였던 B, A만 역순으로 정리했어요.
⑤ `sendError(503)`라서 톰캣이 `/error`로 **한 번 더** 디스패치해 Boot의 `BasicErrorController`가 JSON을 만들었어요. `/error`는 `/api/**`가 아니라 인터셉터가 안 걸려요.

### 5.3 Boot 설정과 특수 빈 들여다보기

| 설정 | 기본값 | 효과 |
|---|---|---|
| `spring.mvc.servlet.path` | `/` | 매핑 경로. `/cafe`면 `/cafe/*`로 등록 (PathPatternParser 매칭과 함께 못 씀) |
| `spring.mvc.servlet.load-on-startup` | `-1` | `0` 이상이면 시작 때 초기화 |

학습용으로 `ApplicationReadyEvent` 때 `DispatcherServlet`의 private 필드를 리플렉션으로 읽어 찍었어요(운영 코드엔 금지).

```text
// 기본 실행: getHandlerMappings() == null → 아직 initStrategies 전
// --spring.mvc.servlet.load-on-startup=1:
handlerMappings = [RouterFunctionMapping, RequestMappingHandlerMapping, WelcomePageHandlerMapping, BeanNameUrlHandlerMapping, WelcomePageNotAcceptableHandlerMapping, SimpleUrlHandlerMapping]
handlerAdapters = [RequestMappingHandlerAdapter, HandlerFunctionAdapter, HttpRequestHandlerAdapter, SimpleControllerHandlerAdapter]
handlerExceptionResolvers = [DefaultErrorAttributes, HandlerExceptionResolverComposite]
viewResolvers = [ContentNegotiatingViewResolver, BeanNameViewResolver, ViewResolverComposite, InternalResourceViewResolver]
servlet ctx == root ctx ? true, parent=null, type=AnnotationConfigServletWebServerApplicationContext
```

> [!example] 🧪 직접 해보기
> 1. `java -jar target/*.jar --server.port=0`으로 띄우고 5.1·5.2의 요청을 보내 보세요.
> 2. `--spring.mvc.log-request-details=true`(기본 `false`)와 TRACE로 `/api/menus/라떼?size=L`을 보내면 `parameters={size:[L]}`와 헤더 값이 그대로 찍혀요. 개인정보가 남으니 운영에선 꺼요.
> 3. 없는 주소 `/api/nothing`을 보내기 전에 A, B가 찍힐지 예측해 보세요(11장 문제 1).

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "모든 응답은 마지막에 ViewResolver를 거친다"
> **왜 그렇게 생각하기 쉬울까?** 흐름 그림의 마지막 단계가 "렌더링"이니까요.
> ✅ **사실**: `@ResponseBody`·`ResponseEntity`는 HandlerAdapter **안에서** 메시지 컨버터가 본문을 쓰고 끝나요. `RequestMappingHandlerAdapter#getModelAndView()`가 처리 완료된 요청엔 `null`을 돌려줘, 5.1처럼 `No view rendering, null ModelAndView returned.`가 찍혀요. ViewResolver는 뷰 이름을 반환하는 `@Controller`([[06-14_뷰_렌더링_SSR|06-14]])에서 일해요.

> [!failure] ❌ 오해 2: "`afterCompletion`의 `ex`로 컨트롤러 예외를 다 기록할 수 있다"
> **왜 그렇게 생각하기 쉬울까?** "예외가 나도 실행된다"는 설명 때문에요.
> ✅ **사실**: 자바독은 `ex`가 "does not include exceptions that have been handled through an exception resolver"라고 해요. 5.2의 모카 요청은 `status=404, ex=null`이었어요. 처리된 예외까지 기록하려면 예외 처리기 안에서 남겨요.

> [!failure] ❌ 오해 3: "`DispatcherServlet`은 앱이 뜰 때 준비된다"
> **왜 그렇게 생각하기 쉬울까?** `Started CafeApplication`이 찍히면 끝난 것 같아서요.
> ✅ **사실**: 특수 빈 객체는 시작 때 만들어지지만, 그것들을 모으는 `initStrategies()`는 Boot 기본값에서 **첫 요청 때** 돌아요. 5.3처럼 서버가 뜬 직후엔 `getHandlerMappings()`가 `null`이에요. 앞당기려면 `spring.mvc.servlet.load-on-startup=1`을 줘요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: `postHandle`에서 넣은 응답 헤더가 가끔 사라진다
> **증상**: `postHandle`에서 넣은 헤더가 메뉴 하나 조회에는 붙는데, 메뉴 2,000개 목록에는 없어요.
> **원인**: `@ResponseBody`는 `postHandle` **전에** 본문을 써요. 30바이트 응답은 톰캣 버퍼에 남아(`committed=false`) 헤더가 붙었고, 큰 응답은 이미 전송이 시작돼(`committed=true`) 빠졌어요. 레퍼런스도 "too late to change the response"라고 해요.
> **해결**: 헤더는 `ResponseEntity`, `ResponseBodyAdvice`([[06-08_응답_만들기와_ProblemDetail|06-08]]), 또는 필터에서 넣어요.

> [!warning] ⚠️ 함정 2: `afterCompletion`으로 접근 로그를 남겼더니 500이 200으로 찍힌다
> **증상**: 재고 API가 `IllegalStateException`을 던져 손님은 500을 받았는데, 인터셉터 로그는 `status=200`이에요.
> **원인**: 처리되지 않은 예외는 `ex`로 넘어오지만 그 시점엔 오류 응답이 **아직 없어요**. 실행해 보니 `afterCompletion status=200, ex=java.lang.IllegalStateException: …` 뒤에 톰캣의 `/error` 디스패치가 500을 만들었어요.
> **해결**: 상태·지연 시간 기록은 필터나 관측 기능([[16-04_Observation과_분산_추적|16-04]])에서 남겨요.

> [!warning] ⚠️ 함정 3: `preHandle`에서 `false`만 반환하면 200 빈 응답
> **증상**: 점검 중 차단을 붙였는데 손님 앱이 "성공"으로 처리해요.
> **원인**: 응답을 안 쓰고 `false`만 돌려주니 실제로 `HTTP/1.1 200`, `Content-Length: 0`이 나갔어요.
> **해결**: 5.2처럼 상태와 본문을 직접 쓰거나 예외를 던져요. `preHandle`은 `doDispatch()`의 예외 처리 범위 안이라 `@ExceptionHandler`까지 가요.

> [!warning] ⚠️ 함정 4: `@EnableWebMvc`를 붙였더니 정적 파일이 404
> **증상**: `@EnableWebMvc`를 붙였더니 `/index.html`이 안 나와요.
> **원인**: `WebMvcAutoConfiguration`은 `@ConditionalOnMissingBean(WebMvcConfigurationSupport.class)`라 **통째로 물러나요**. 실행해 보니 HandlerMapping이 `[RouterFunctionMapping, RequestMappingHandlerMapping, BeanNameUrlHandlerMapping]` 3개로 줄었어요(정적 리소스·웰컴 페이지 매핑이 빠짐).
> **해결**: Boot에서는 `WebMvcConfigurer`만 구현해요. `@EnableWebMvc`는 MVC 설정을 "complete control"할 때만 써요(Boot 문서).

**베스트 프랙티스**

- **장애 분석은 TRACE 한 번** — 매핑·인자·컨버터·렌더링 여부가 한 화면에 나와요. 운영 기본은 INFO예요.
- **특수 빈은 바꾸지 말고 손보기** — `WebMvcConfigurer` 콜백(인자 리졸버·컨버터·인터셉터)을 써요.
- **흐름 테스트는 MockMvc로** — 실제 `DispatcherServlet`으로 매핑·인터셉터·예외 처리까지 검증해요([[11-06_웹_계층_테스트|11-06]]).

---

## 8. 🔴 깊이 파기 — 내부 구현

**Framework 7.0.9 · Boot 4.1.1** 소스로 확인해요. 서블릿 상속과 `processRequest()`는 [[06-01_웹_애플리케이션의_진화|06-01]] 8장에서 봤어요.

> [!info]- 🔬 소스 코드로 확인 1 — 초기화: `init()`에서 `initStrategies()`까지 (펼치기)
> 호출 순서: `HttpServletBean#init()` → `FrameworkServlet#initServletBean()` → `initWebApplicationContext()` → `onRefresh(wac)` → `DispatcherServlet#initStrategies()` → `initMultipartResolver()` … `initFlashMapManager()`.
> - `initWebApplicationContext()`는 ① 주입된 컨텍스트(Boot — `setApplicationContext()`, 자바독 "Primarily added to support use in embedded servlet containers") ② `contextAttribute` 속성 ③ `createWebApplicationContext(rootContext)`(전통 구성) 순으로 정해요.
> - 기본 전략은 빈이 없을 때만 읽어요.
> ```java
> ClassPathResource resource = new ClassPathResource(DEFAULT_STRATEGIES_PATH, DispatcherServlet.class);
> defaultStrategies = PropertiesLoaderUtils.loadProperties(resource);   // "DispatcherServlet.properties"
> Object strategy = createDefaultStrategy(context, clazz);              // getAutowireCapableBeanFactory().createBean(clazz)
> ```
> 그래서 기본 전략은 빈으로 등록되지 않지만 주입·`Aware` 콜백은 받아요. `initHandlerMappings()`는 매핑 중 하나라도 `usesPathPatterns()`면 요청 경로를 한 번만 파싱해 캐시하게 해요([[06-03_핸들러_매핑과_RequestMapping|06-03]]).
>
> 📁 `spring-webmvc/.../web/servlet/HttpServletBean.java`, `.../FrameworkServlet.java`, `.../DispatcherServlet.java`(+`.properties`)

> [!info]- 🔬 소스 코드로 확인 2 — `doDispatch()` 7.0.9 (펼치기)
> ```java
> try {
>     try {
>         processedRequest = checkMultipart(request);
>         mappedHandler = getHandler(processedRequest);                          // ②
>         if (mappedHandler == null) { noHandlerFound(processedRequest, response); return; }
>         if (!mappedHandler.applyPreHandle(processedRequest, response)) { return; } // ③
>         HandlerAdapter ha = getHandlerAdapter(mappedHandler.getHandler());     // ④
>         mv = ha.handle(processedRequest, response, mappedHandler.getHandler()); // ⑤
>         if (asyncManager.isConcurrentHandlingStarted()) { return; }            // 비동기: 06-15
>         applyDefaultViewName(processedRequest, mv);
>         mappedHandler.applyPostHandle(processedRequest, response, mv);         // ⑥
>     }
>     catch (Exception ex) { dispatchException = ex; }
>     catch (Throwable err) { // As of 4.3, we're processing Errors thrown from handler methods as well
>         dispatchException = new ServletException("Handler dispatch failed: " + err, err);
>     }
>     processDispatchResult(processedRequest, response, mappedHandler, mv, dispatchException); // ⑦⑧
> }
> catch (Exception ex) {
>     triggerAfterCompletion(processedRequest, response, mappedHandler, ex);     // 처리 못 한 예외: ex 전달 후 다시 던짐
> }
> ```
> `processDispatchResult()`: 예외면 `processHandlerException()`이 (커밋 전이면) `Content-Type`·버퍼를 지우고 리졸버를 차례로 불러 처음 `null`이 아닌 `ModelAndView`를 써요. 빈 `ModelAndView`는 "응답을 이미 썼다"는 뜻이라 렌더링하지 않고, 아무도 처리 못 하면 `throw ex`. 그다음 `mv`가 있으면 `render()`(ViewResolver를 차례로 물음), 마지막에 `triggerAfterCompletion(request, response, null)` — 오해 2의 `null`이 여기서 와요.
>
> 📁 `spring-webmvc/.../web/servlet/DispatcherServlet.java`, `.../mvc/method/annotation/RequestMappingHandlerAdapter.java`

> [!info]- 🔬 소스 코드로 확인 3 — 체인 만들기와 인터셉터 인덱스 (펼치기)
> 매핑들의 공통 부모 `AbstractHandlerMapping#getHandler()`는 `getHandlerInternal()` → 기본 핸들러 → `getHandlerExecutionChain()` 순서예요. `MappedInterceptor`는 `matches(request)`일 때만, 나머지는 무조건 넣어요. 7.0부터 API 버전이 있으면 내부 `ApiVersionDeprecationHandlerInterceptor`도 붙이고([[06-16_API_버저닝|06-16]]), CORS 설정이나 사전 요청이면 `getCorsHandlerExecutionChain()`으로 바꿔요([[06-12_CORS|06-12]]).
> ```java
> boolean applyPreHandle(HttpServletRequest request, HttpServletResponse response) throws Exception {
>     for (int i = 0; i < this.interceptorList.size(); i++) {
>         HandlerInterceptor interceptor = this.interceptorList.get(i);
>         if (!interceptor.preHandle(request, response, this.handler)) {
>             triggerAfterCompletion(request, response, null);   // interceptorIndex부터 0까지 역순
>             return false;
>         }
>         this.interceptorIndex = i;                              // 통과 기록
>     }
>     return true;
> }
> ```
> `applyPostHandle()`은 역순이고, `afterCompletion`의 예외는 `logger.error`로만 남겨 다른 인터셉터의 정리를 막지 않아요. 비동기가 시작되면 대신 `afterConcurrentHandlingStarted()`가 불려요.
>
> 📁 `spring-webmvc/.../web/servlet/HandlerExecutionChain.java`, `.../handler/AbstractHandlerMapping.java`

> [!info]- 🔬 소스 코드로 확인 4 — Boot 자동 구성 (펼치기)
> - `DispatcherServletAutoConfiguration`: `@AutoConfigureOrder(Ordered.HIGHEST_PRECEDENCE)`, `@ConditionalOnWebApplication(type = SERVLET)`, `@ConditionalOnClass(DispatcherServlet.class)`.
> - `dispatcherServlet` 빈: 그 이름의 빈이 이미 있으면 물러나고(`DefaultDispatcherServletCondition`), `spring.mvc.*` 값 4개(OPTIONS·TRACE 디스패치, 요청 처리 이벤트, 요청 상세 로깅)를 넣어요.
> - `dispatcherServletRegistration` 빈: `DispatcherServletRegistrationBean`이 `getServletUrlMapping()`(`/` → `/`, `/cafe` → `/cafe/*`)으로 매핑하고, `addUrlMappings()`는 "URL Mapping cannot be changed on a DispatcherServlet registration"으로 막아요.
> - `WebMvcAutoConfiguration`: `@ConditionalOnMissingBean(WebMvcConfigurationSupport.class)`(함정 4), 그 안의 `localeResolver`는 `@ConditionalOnMissingBean(name = "localeResolver")`(문제 2).
>
> 📁 `spring-boot/module/spring-boot-webmvc/.../webmvc/autoconfigure/DispatcherServletAutoConfiguration.java`, `.../DispatcherServletRegistrationBean.java`, `.../DispatcherServletPath.java`, `.../WebMvcAutoConfiguration.java`

> [!info]- 🔬 설계 의도 — 왜 '고정된 순서 + 갈아 끼우는 부품'일까 (펼치기)
> - **템플릿 메서드 + 전략**: 순서는 `doDispatch()`에 고정, 방법은 인터페이스 빈이에요(자바독: "this allows for using any handler interface"). 그래서 20년 된 `Controller` 인터페이스와 함수형 라우터가 같은 입구를 써요.
> - **목록형과 단일형**: "여럿 중 처음 답한 것"이 자연스러운 단계는 목록, 하나여야 하는 단계는 이름으로 찾아요.
> - **인터셉터는 '핸들러를 아는' 공통 처리**: 매핑 **뒤**에 돌아 `handler`를 받지만, 응답 커밋 시점은 직접 챙겨야 해요. 레퍼런스는 보안에는 필터 체인을 권해요("not ideally suited as a security layer").

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 |
> |---|---|
> | 1.0 (2004) | `DispatcherServlet`, `HandlerExecutionChain`·`HandlerInterceptor`(`@since 20.06.2003`) — 뼈대는 처음부터 |
> | Spring 3.1 ~ 4.3 | `RequestMappingHandlerMapping`·`…Adapter`(3.1), `AsyncHandlerInterceptor`(3.2), `FrameworkServlet#setApplicationContext`·`NoHandlerFoundException`(4.0), 핸들러의 `Error`도 예외 처리(4.3) |
> | Spring 5.3 · 6.1 | `HandlerAdapter#getLastModified` deprecated(5.3.9) · `throwExceptionIfNoHandlerFound` 기본 `true`·deprecated, `NoResourceFoundException` — 404를 예외 처리로 통일 |
> | **Spring 7.0** | `ThemeResolver` 제거(특수 빈 9 → 8), `getLastModified`와 Last-Modified 검사 제거, **`preHandle`이 어댑터 선택보다 앞으로**, `noHandlerFound`는 항상 예외, 매핑 체인에 API 버전 처리 |
> | **Boot 4.0** | `DispatcherServletAutoConfiguration`이 `org.springframework.boot.autoconfigure.web.servlet` → `spring-boot-webmvc` 모듈의 `org.springframework.boot.webmvc.autoconfigure`로 이동(`@since 4.0.0`) |
>
> 6.2.12의 `doDispatch()`는 `getHandler()` → `getHandlerAdapter()` → GET·HEAD면 `getLastModified()`로 304 검사 → `applyPreHandle()` → `handle()`이었고, 7.0.0부터 `preHandle`이 어댑터 선택 앞으로 왔어요(두 태그 소스 대조, 릴리스 노트에는 Theme 제거만 명시). HTTP 캐싱은 핸들러가 `WebRequest#checkNotModified`로 해요. 레퍼런스 init-param 표에는 `throwExceptionIfNoHandlerFound`가 남아 있지만 7.0.9 소스에는 설정자가 없어요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 순서: **getHandler → preHandle → getHandlerAdapter → handle → postHandle → processDispatchResult(예외 처리·렌더) → afterCompletion**.
> - 특수 빈 8가지 — 목록형 4개는 타입으로 전부 찾아 정렬, 단일형 4개는 정해진 이름으로. 없을 때만 `DispatcherServlet.properties`.
> - 인터셉터: `preHandle` 정순, 나머지 역순. 예외면 `postHandle` 없음, 처리된 예외면 `ex`는 `null`. `@ResponseBody`는 어댑터 안에서 이미 써져요.
> - Boot: 빈으로 만들어 `/`에 등록, 컨텍스트 하나, 초기화는 첫 요청 때.
> - 🔑 **한 문장 암기**: "**찾고, 체크하고, 맞춰 부르고, 내보내고, 역순으로 정리한다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[06-01_웹_애플리케이션의_진화|06-01 프론트 컨트롤러]], [[01-10_서블릿과_서블릿_컨테이너|01-10 서블릿 등록]], [[01-02_스프링_속_디자인_패턴|01-02 템플릿 메서드·전략]], [[02-15_BeanDefinition과_컨텍스트_계층|02-15 컨텍스트 계층]]
- 이 장을 기반으로 하는 개념: [[06-03_핸들러_매핑과_RequestMapping|06-03 핸들러 매핑]] → [[06-05_ArgumentResolver와_ReturnValueHandler|06-05 인자·반환값]] → [[06-10_예외_처리_전략|06-10 예외 처리]] → [[06-11_필터_인터셉터_AOP|06-11 인터셉터]] → [[15-09_WebFlux_아키텍처|15-09 DispatcherHandler]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 5장 앱에 컨트롤러가 없는 주소 `GET /api/nothing`을 보내요. A·B 인터셉터는 무엇을 찍고, 응답 상태는 무엇일까요?

> [!success]- 정답과 해설
> ```text
> SimpleUrlHandlerMapping : Mapped to ResourceHttpRequestHandler [classpath [META-INF/resources/], …]
>   [A] preHandle   handler=ResourceHttpRequestHandler […]
>   [B] preHandle   handler=ResourceHttpRequestHandler […]
> DefaultHandlerExceptionResolver : Resolved [...NoResourceFoundException: No static resource api/nothing for request '/api/nothing'.]
>   [B] afterCompletion status=404, ex=null
>   [A] afterCompletion status=404, ex=null
> ```
> Boot의 정적 리소스 매핑(`/**`)이 **핸들러를 찾아 주므로** `noHandlerFound()`까지 가지 않고 인터셉터도 돌아요. 파일이 없어 `NoResourceFoundException`이 나고 `DefaultHandlerExceptionResolver`가 404로 바꾼 뒤, `/error` 디스패치가 Boot JSON을 만들어요. `/**`에 건 인터셉터는 정적 파일 요청에도 돌아요.

**문제 2. (버그 찾기)** 메뉴 설명을 항상 한국어로 내려고 아래 빈을 추가했는데, `Accept-Language: en` 요청에 영어 메시지가 나와요. 왜일까요?

```java
@Bean
LocaleResolver cafeLocaleResolver() { return new FixedLocaleResolver(Locale.KOREA); }
```

> [!success]- 정답과 해설
> `LocaleResolver`는 단일형이라 **이름 `localeResolver`로만** 찾아요. Boot의 `localeResolver` 빈은 `@ConditionalOnMissingBean(name = "localeResolver")`라 그대로 만들어지고, `DispatcherServlet`은 그걸 써요. 띄워 보니 `localeResolver = AcceptHeaderLocaleResolver`였어요. 메서드 이름을 `localeResolver()`로 바꾸세요.

**문제 3. (설계 선택)** 세 요구를 어디에 둘까요? (가) 모든 요청의 상태 코드와 처리 시간 기록 (나) `/api/orders/**`만 점검 중이면 503 (다) 메뉴 응답마다 `X-Menu-Version` 헤더

> [!success]- 정답과 해설
> (가) **필터나 관측 기능** — 모든 요청을 감싸고 완성된 응답의 상태를 봐야 해요(함정 2). (나) **인터셉터 `preHandle`** — 경로로 골라 핸들러 전에 막되, 응답을 쓰거나 예외를 던져요(함정 3). (다) **`ResponseEntity`나 `ResponseBodyAdvice`** — 본문 전에 넣어야 해요(함정 1).

---

## 12. 🎤 면접 질문

> [!question]- Q. DispatcherServlet의 요청 처리 흐름을 설명해 주세요.
> 프론트 컨트롤러인 `DispatcherServlet`은 `doDispatch()`에서 HandlerMapping으로 핸들러와 인터셉터 묶음(`HandlerExecutionChain`)을 찾고, `preHandle`을 정순으로 실행한 뒤 HandlerAdapter로 핸들러를 호출합니다. 이어서 `postHandle`을 역순으로 부르고, `processDispatchResult()`에서 예외면 HandlerExceptionResolver로, `ModelAndView`가 있으면 ViewResolver·View로 렌더링한 뒤 `afterCompletion`을 역순으로 부릅니다. `@ResponseBody`는 어댑터 안에서 HttpMessageConverter가 본문을 쓰므로 렌더링이 없습니다.
>
> ↳ **꼬리 질문**: HandlerAdapter는 왜 필요한가요? → 애노테이션 메서드, `Controller` 인터페이스, 함수형 `HandlerFunction`처럼 모양이 달라도 `DispatcherServlet`은 `supports()`·`handle()`만 알면 되게 하는 어댑터 패턴입니다.

> [!question]- Q. 인터셉터 세 메서드는 언제, 어떤 순서로 불리나요?
> `preHandle`은 핸들러 전 등록 순서대로, `postHandle`은 핸들러 정상 종료 후 역순으로, `afterCompletion`은 렌더링까지 끝난 뒤 역순으로 불립니다. `preHandle`이 `false`면 이미 통과한 인터셉터의 `afterCompletion`만 부릅니다.
>
> ↳ **꼬리 질문**: `afterCompletion`의 예외가 `null`인데 404가 났다면? → 리졸버가 처리한 예외는 넘어오지 않습니다. 처리되지 않은 예외는 넘어오지만 그때 상태 코드는 아직 오류로 바뀌기 전입니다.

> [!question]- Q. DispatcherServlet은 특수 빈을 어떻게 찾고, 없으면 어떻게 하나요?
> 초기화 때 `initStrategies()`가 8가지 전략을 찾습니다. HandlerMapping·HandlerAdapter·HandlerExceptionResolver·ViewResolver는 타입으로 전부 찾아 정렬하고, 나머지 넷은 정해진 빈 이름으로 찾습니다. 없으면 `DispatcherServlet.properties`의 기본 구현을 씁니다.
>
> ↳ **꼬리 질문**: Boot에서는 언제 초기화되나요? → `spring.mvc.servlet.load-on-startup=-1`이 기본이라 첫 요청 때입니다.

> [!question]- Q. Spring Boot에서 DispatcherServlet은 어떻게 등록되고, 컨텍스트 계층은 어떻게 되나요?
> `DispatcherServletAutoConfiguration`이 `dispatcherServlet` 빈과 `DispatcherServletRegistrationBean`을 만들고, 톰캣 시작 때 서블릿이 `spring.mvc.servlet.path`(기본 `/`)에 등록됩니다. 서블릿이 빈이라 Boot 컨텍스트를 주입받아, 루트/서블릿 2층 없이 컨텍스트 하나로 동작합니다.
>
> ↳ **꼬리 질문**: Boot 앱에 `@EnableWebMvc`를 붙이면? → `WebMvcAutoConfiguration`이 물러나 정적 리소스 매핑 등 Boot 기본 MVC 구성이 빠집니다.

---

## ✅ 셀프 체크

- [ ] `doDispatch()`의 단계를 순서대로 말하고, 5.1 로그의 각 줄이 어느 단계인지 짚을 수 있다
- [ ] 특수 빈 8가지를 목록형·단일형으로 나누고, 단계별 확장 포인트와 다루는 장을 짝지을 수 있다
- [ ] `initStrategies()`·`DispatcherServlet.properties`와 Boot의 자동 등록·load-on-startup을 설명할 수 있다
- [ ] 인터셉터 순서를 예측하고 `postHandle` 헤더·`afterCompletion` 상태·`preHandle` false 함정을 피할 수 있다
- [ ] 전통 구성의 루트/서블릿 컨텍스트와 Boot의 단일 컨텍스트 차이를 설명할 수 있다

## 📚 참고 자료

- [Spring Framework Reference — DispatcherServlet](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-servlet.html) (Context Hierarchy · Special Bean Types · Processing · Interception · Logging) — 확인 2026-11-05
- [Spring Boot How-to — Spring MVC](https://docs.spring.io/spring-boot/how-to/spring-mvc.html), [Spring Framework 7.0 Release Notes](https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.0-Release-Notes) — 확인 2026-11-05
- 소스 대조: `spring-framework` v7.0.9 — `DispatcherServlet`(+`.properties`), `FrameworkServlet`, `HttpServletBean`, `HandlerExecutionChain`, `HandlerInterceptor`, `AbstractHandlerMapping`, `RequestMappingHandlerAdapter` / v7.0.0·v6.2.12 `DispatcherServlet` / `spring-boot` v4.1.1 — `DispatcherServletAutoConfiguration`, `DispatcherServletRegistrationBean`, `WebMvcProperties`, `WebMvcAutoConfiguration` / v3.5.0 패키지 경로
- 실행 확인: 5장 앱 로그(TRACE·DEBUG, `load-on-startup=1`), 함정 1~4, 문제 1·2 (Boot 4.1.1 · JDK 21)

---

⬅️ 이전: [[06-01_웹_애플리케이션의_진화|06-01 웹 애플리케이션의 진화]] · 🗺 [[06-00_Spring_MVC_개요|파트 지도]] · ➡️ 다음: [[06-03_핸들러_매핑과_RequestMapping|06-03 핸들러 매핑과 @RequestMapping]]
