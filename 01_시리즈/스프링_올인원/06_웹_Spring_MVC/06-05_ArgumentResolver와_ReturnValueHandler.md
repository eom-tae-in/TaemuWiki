---
id: "06-05"
title: "ArgumentResolver와 ReturnValueHandler — 마법의 정체"
part: "06 Spring Web MVC"
track: "웹"
type: chapter
level: 심화
status: 완료
animation: 계획
star: false
verified: 2026-11-05
versions: "Spring Framework 7.0 · Spring Boot 4.1 (예제는 Boot 4.1.1 · JDK 21에서 실행 확인)"
tags: [spring, spring/web]
---

# 06-05. ArgumentResolver와 ReturnValueHandler — 마법의 정체

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 컨트롤러 파라미터에 무엇을 선언해도 값이 들어오는 원리는?
>
> 이 장을 마치면,
> - `RequestMappingHandlerAdapter` → `ServletInvocableHandlerMethod#invokeAndHandle`로 이어지는 호출 한 번의 순서를 **설명할 수 있어요**
> - 리졸버 목록의 네 구역과 "처음 손든 하나 + 캐시" 규칙으로 어느 리졸버가 뽑힐지 **예측할 수 있어요**
> - `@LoginMember` 리졸버와 커스텀 `ReturnValueHandler`를 만들어 `WebMvcConfigurer`로 **등록할 수 있어요**
> - `ModelAndViewContainer`의 `requestHandled` 표시와 `WebDataBinder`·`@InitBinder`가 하는 일을 **설명할 수 있어요**
> - 커스텀이 기본 뒤에 있어 무시되거나, 등록을 잊어 `@ModelAttribute`로 새는 문제를 **찾아 고칠 수 있어요**
>
> ⏱ 40분 · 난이도 🔴 심화 · 선수 지식: [[06-02_DispatcherServlet_흐름|06-02 DispatcherServlet 흐름]], [[06-04_요청_데이터_받기|06-04 요청 데이터 받기]] · 📌 기준 Spring Framework 7.0 · Boot 4.1 (확인 2026-11-05)

> **한 줄 요약**: 어댑터는 파라미터마다 **리졸버 목록을 앞에서부터** 물어 처음 "제가 할게요" 한 리졸버에게 값을 받고(선택은 캐시), 메서드를 부른 뒤 반환값은 **반환값 핸들러 목록**에서 처음 손든 핸들러가 본문으로 쓰거나 모델·뷰로 바꿔요. 커스텀은 이 목록에 끼워 넣는 것이라 **위치**가 결과를 정해요.

🗺 **지금 어디쯤?** `웹` › `06 Spring Web MVC` › **ArgumentResolver와 ReturnValueHandler** — 앞 장에서 파라미터 **선언법**을 익혔어요. 이 장에서는 그 선언을 처리하는 리졸버·핸들러 목록을 열고 직접 만들어 끼워요. 다음 장에서는 `@RequestBody`·`@ResponseBody` 뒤에서 본문을 바꾸는 `HttpMessageConverter`를 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **HandlerMethod** | 컨트롤러 빈 + 실행할 메서드. 여기에 "인자를 만들어 **호출까지**" 하는 능력을 더한 것이 `InvocableHandlerMethod`(MVC용 `ServletInvocableHandlerMethod`) |
| **MethodParameter** | 파라미터 하나(또는 반환 타입)의 정보: 타입·애노테이션·이름·위치 |
| **ArgumentResolver** | `HandlerMethodArgumentResolver`. "이 파라미터 제가 맡을 수 있나요?"(`supportsParameter`) + "값 만들기"(`resolveArgument`) |
| **ReturnValueHandler** | `HandlerMethodReturnValueHandler`. "이 반환 타입 제가 맡나요?"(`supportsReturnType`) + "응답으로 처리"(`handleReturnValue`) |
| **컴포지트(composite)** | 여러 리졸버를 **한 리졸버처럼** 보이게 묶은 객체. 안에서 목록을 순서대로 돌아요 |
| **ModelAndViewContainer** | 호출 한 번 동안 모델·뷰 이름·"응답 이미 씀" 표시를 담는 **메모장** |
| **WebDataBinder** | 요청 문자열을 타입으로 바꾸고 객체에 채우는 도구([[03-05_데이터_바인딩\|03-05]]) |
| **@InitBinder** | 컨트롤러가 자기 `WebDataBinder`를 손보는 메서드 |
| **catch-all** | 앞에서 아무도 안 맡은 파라미터를 받아 주는 **마지막 리졸버들** |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ Spring Café의 주문·쿠폰·스탬프 API 20개는 모두 **로그인 회원**이 필요해요. 처음엔 이렇게 짰어요.

```java
// 회원이 필요한 API마다 반복되던 코드 (읽기용)
@GetMapping("/orders/me")
String myOrders(@RequestHeader(name = "X-Member-Id", required = false) Long memberId) {
    if (memberId == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);  // ①
    Member member = memberRepository.findById(memberId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED)); // ②
    return orderService.findByMember(member);                                          // ③
}
```

①② 이 네 줄이 20곳에 복사됐어요. ③ 진짜 일은 한 줄뿐이에요.

1. **인증 방식 변경** — 헤더 → 세션 → JWT로 바뀔 때마다 20곳을 고쳐요.
2. **누락 = 보안 구멍** — 한 곳이라도 검사를 빼먹으면 비회원 주문이 열려요.
3. **시그니처가 거짓말** — 메서드는 '회원'이 필요한데 선언엔 `Long memberId`만 보여요.

**해결 아이디어**: "파라미터 하나를 채우는 방법"을 작은 **전략 객체**로 빼서 목록에 등록하자. 스프링이 `@RequestParam`·`@RequestBody`를 처리하는 방식이 바로 이것이고, 우리 것(`@LoginMember Member member`)도 같은 목록에 끼울 수 있어요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 바리스타(컨트롤러 메서드)의 레시피 카드에는 **준비물 목록**(파라미터)이 있어요([[06-04_요청_데이터_받기|06-04]]). 주방 앞에는 **준비 담당 직원들이 정해진 순서로 줄**을 서 있어요(리졸버 목록). 준비물 하나마다 맨 앞 직원부터 "이거 챙길 수 있어요?"라고 묻고, **처음 손든 직원**이 챙겨 와요. 손든 직원은 **배정표**에 적어 두고 다음 주문부턴 묻지 않아요(캐시).
>
> 음료가 완성되면 이번엔 **내보내기 담당 줄**(반환값 핸들러)이 받아요. 테이크아웃이면 **통역사**(`HttpMessageConverter`)가 컵에 담아 바로 내보내고(`@ResponseBody`), 매장 식사면 **플레이팅 담당**(뷰)에게 넘겨요. 주문마다 한 장씩 쓰는 **주문 진행표**(`ModelAndViewContainer`)의 "손님께 이미 나감 ✔" 칸이 체크되면 플레이팅은 건너뛰어요.
>
> **비유와 실제가 다른 점**: 줄 순서는 실력이 아니라 **코드에 고정된 등록 순서**예요. 새로 뽑은 직원(커스텀)은 맨 앞이 아니라 **기본 담당들 뒤, 마지막 '뭐든 받는' 담당 앞**에 서요. 그리고 배정표는 손님이 아니라 **준비물 칸** 단위라서, 손님이 누구든 같은 칸은 같은 직원이 맡아요(6장 오해 2).

---

## 4. 🟢 핵심 개념과 동작 원리

> [!todo] 🎬 애니메이션 계획 — `06-05-argument-resolvers.svg`
> 컨트롤러 메서드 시그니처의 파라미터마다 리졸버들이 '이건 내가 처리할게' 하고 손드는 장면. 아래 단계 설명이 그림의 각 장면과 1:1로 대응해요.

`order(@LoginMember Member member, @RequestBody OrderRequest request)`가 불리는 과정이에요(5.2에서 실행).

1. **준비** — `DispatcherServlet`이 고른 `RequestMappingHandlerAdapter`([[06-02_DispatcherServlet_흐름|06-02]])가 `ServletInvocableHandlerMethod`를 만들고 리졸버·반환값 핸들러 컴포지트, `WebDataBinderFactory`, 빈 `ModelAndViewContainer`를 쥐여 줘요.
2. **첫 파라미터에 손들기** — `member`를 리졸버 줄 맨 앞부터 `supportsParameter()`로 물어요. 1~25번은 "아니요", 26번 `LoginMemberArgumentResolver`가 처음 "예".
3. **값 만들기 · 배정 기록** — 그 리졸버의 `resolveArgument()`가 `Member`를 만들고, 컴포지트는 "이 파라미터 → 26번"을 캐시해요.
4. **둘째 파라미터와 호출** — `request`는 8번이 `@RequestBody`를 보고 손들어 JSON을 읽어요. 인자 배열이 차면 리플렉션으로 메서드를 불러요.
5. **반환값 손들기** — `@RestController`라서 반환값 핸들러 12번(`@ResponseBody`)이 맡아 본문을 쓰고 진행표에 `requestHandled = true`를 체크해요.
6. **진행표 확인** — 체크가 있으면 어댑터는 `null`을, 없으면 모델·뷰 이름으로 만든 `ModelAndView`를 `DispatcherServlet`에 돌려줘요.

### 4.1 리졸버 목록 — 네 구역과 순서

Framework 7.0.9의 `getDefaultArgumentResolvers()`는 아래 순서로 쌓아요. 번호는 5.1에서 실제 앱이 출력한 값이에요.

| 구역 | 번호 | 대표 리졸버 | 손드는 조건 |
|---|---|---|---|
| ① 애노테이션 | 1~15 | `@RequestParam`·`@PathVariable`·`@ModelAttribute`·`@RequestBody`·`@RequestPart`·`@RequestHeader`·`@CookieValue` 등 처리기 | 그 **애노테이션**이 있음 |
| ② 타입 | 16~25 | `ServletRequest…`(요청·세션·`Locale`·`Principal`·`InputStream` …), `HttpEntity`, `Model`·`Map`, `Errors`, `ApiVersion`(7.0) 등 | 파라미터 **타입** |
| ③ 커스텀 | 26~ | `addArgumentResolvers()`로 넣은 것 (넣은 순서대로) | 직접 정함 |
| ④ catch-all | 마지막 3개 | `Principal` → 생략형 `@RequestParam`(단순 타입) → 생략형 `@ModelAttribute`(나머지) | 애노테이션 없음 + 타입 규칙 |

규칙은 두 가지예요. **처음 `true`를 답한 하나만** 쓰고, 그 선택을 `MethodParameter`를 키로 **캐시**해요. 커스텀은 ①②보다 **뒤**라서 기본이 맡는 파라미터는 못 가져가고(7장 함정 1), ④보다 **앞**이라 애노테이션 없는 객체 파라미터는 가져갈 수 있어요. ④가 "생략 규칙"의 정체예요([[06-04_요청_데이터_받기|06-04]] 8장).

### 4.2 반환값 핸들러 목록

| 구역 | 대표 | 하는 일 |
|---|---|---|
| 단일 목적 타입 | `ModelAndView`, `Model`, `View`, `SseEmitter` 등, `StreamingResponseBody`, `ResponseEntity`, `HttpHeaders`, `Callable`·`DeferredResult` 등 | 타입이 곧 의도 (비동기는 [[06-15_비동기_요청_처리\|06-15]]) |
| 애노테이션 | `@ModelAttribute`, **`@ResponseBody`**(클래스에 붙어도 됨 → `@RestController` 전체) | 메시지 컨버터로 본문 쓰기 ([[06-06_HttpMessageConverter\|06-06]]) |
| 다목적 | `String`·`void` → **뷰 이름**, `Map` → 모델 | [[06-14_뷰_렌더링_SSR\|06-14]] |
| 커스텀 | `addReturnValueHandlers()`로 넣은 것 | |
| catch-all | 단순 타입이 아니면 **모델 속성**으로 | |

`@RestController`에서는 `@ResponseBody` 처리기가 거의 모든 반환값을 먼저 가져가서 커스텀 반환값 핸들러가 불리지 않아요(6장 오해 3). 이 컴포지트엔 캐시가 없고, 비동기 값이면 비동기 전용 핸들러만 후보로 봐요.

### 4.3 `ModelAndViewContainer` — 호출 하나의 메모장

리졸버와 핸들러는 서로를 모르고, 이 메모장으로만 이야기해요.

| 칸 | 누가 쓰나 |
|---|---|
| 모델(`ModelMap`) | `Model`·`Map` 파라미터 리졸버(이 모델을 그대로 건넴, 11장 문제 1), `@ModelAttribute` 처리기·메서드 |
| 뷰 이름 / 뷰 · 상태 | `String`·`ModelAndView` 반환값 핸들러 |
| **`requestHandled`** | 본문을 직접 쓴 쪽이 `true`로: `@ResponseBody`·`ResponseEntity` 핸들러, `HttpServletResponse` 파라미터 리졸버 |

어댑터는 마지막에 `requestHandled`가 `true`면 `null`, 아니면 모델·뷰로 `ModelAndView`를 만들어요. 커스텀 반환값 핸들러가 이 표시를 빠뜨리면 이미 쓴 응답 뒤에 **뷰 렌더링이 또 시작돼요**(11장 문제 2).

### 4.4 `WebDataBinder`와 `@InitBinder`

변환이 필요한 리졸버(`@RequestParam`·`@PathVariable`·`@RequestHeader`·`@ModelAttribute` 등)는 값마다 `WebDataBinderFactory#createBinder()`로 **바인더를 새로 받아요**. 바인더는 이 순서로 설정돼요.

1. **전역 초기화** — MVC 설정의 `ConversionService`·`Validator`(`WebBindingInitializer`).
2. **`@ControllerAdvice`의 `@InitBinder`** — 모든(또는 지정한) 컨트롤러에.
3. **그 컨트롤러의 `@InitBinder`** — `@InitBinder("orderForm")`처럼 이름을 주면 그 바인더에만.

그래서 `@InitBinder`는 요청당 한 번이 아니라 **바인더마다**, 즉 파라미터마다 불려요(5.4). `@InitBinder` 메서드는 작은 리졸버 목록(기본 13개 + 커스텀)으로 인자를 받아 `@ModelAttribute`·`@RequestBody`를 못 쓰고, 반환형은 `void`여야 해요. 변환·바인딩 엔진은 [[03-04_타입_변환|03-04]]·[[03-05_데이터_바인딩|03-05]]에서 다뤘어요.

---

## 5. 🟡 코드로 보기

> Boot 4.1.1 · JDK 21 · `spring-boot-starter-webmvc` 한 앱이에요. `package cafe;`와 `import`는 생략했어요. `Member`·`Grade`는 [[00-04_Spring_Café_예제_도메인|00-04]]의 것, `MemberRepository`는 `1 → 태인(VIP)`, `2 → 민지(BASIC)` 메모리 맵이에요. 로그는 핵심 줄만 남겼어요.

### 5.1 실제 앱의 목록 출력하기

```java
@Component
class ResolverDump implements ApplicationRunner {
    private final RequestMappingHandlerAdapter adapter;            // ① Boot가 만든 어댑터 빈
    ResolverDump(RequestMappingHandlerAdapter adapter) { this.adapter = adapter; }

    @Override
    public void run(ApplicationArguments args) {
        List<?> list = adapter.getArgumentResolvers();              // ② 읽기 전용 목록
        System.out.println("== argumentResolvers (" + list.size() + ")");
        for (int i = 0; i < list.size(); i++)
            System.out.printf("%2d %s%n", i + 1, list.get(i).getClass().getSimpleName());
        // getReturnValueHandlers()도 같은 방식으로 출력
    }
}
```

```text
== argumentResolvers (30)                         (구역 표시는 덧붙인 것)
 1 RequestParamMethodArgumentResolver             ① 애노테이션
 2 RequestParamMapMethodArgumentResolver
 3 PathVariableMethodArgumentResolver
 4 PathVariableMapMethodArgumentResolver
 5 MatrixVariableMethodArgumentResolver
 6 MatrixVariableMapMethodArgumentResolver
 7 ServletModelAttributeMethodProcessor
 8 RequestResponseBodyMethodProcessor
 9 RequestPartMethodArgumentResolver
10 RequestHeaderMethodArgumentResolver
11 RequestHeaderMapMethodArgumentResolver
12 ServletCookieValueMethodArgumentResolver
13 ExpressionValueMethodArgumentResolver
14 SessionAttributeMethodArgumentResolver
15 RequestAttributeMethodArgumentResolver
16 ServletRequestMethodArgumentResolver           ② 타입
17 ServletResponseMethodArgumentResolver
18 HttpEntityMethodProcessor
19 RedirectAttributesMethodArgumentResolver
20 ModelMethodProcessor
21 MapMethodProcessor
22 ErrorsMethodArgumentResolver
23 SessionStatusMethodArgumentResolver
24 UriComponentsBuilderMethodArgumentResolver
25 ApiVersionMethodArgumentResolver
26 LoginMemberArgumentResolver                    ③ 커스텀 (5.2)
27 MemberLocaleArgumentResolver                      (7장 함정 1)
28 PrincipalMethodArgumentResolver                ④ catch-all
29 RequestParamMethodArgumentResolver
30 ServletModelAttributeMethodProcessor
== returnValueHandlers (16)
 1~10 ModelAndView… Model… View… ResponseBodyEmitter… StreamingResponseBody… ResponseEntity…
      HttpHeaders… Callable… DeferredResult… AsyncTask…          (이름 뒷부분 생략)
11 ServletModelAttributeMethodProcessor
12 RequestResponseBodyMethodProcessor
13 ViewNameMethodReturnValueHandler
14 MapMethodProcessor
15 ReceiptReturnValueHandler                      ← 커스텀 (5.3)
16 ServletModelAttributeMethodProcessor
```

① `@EnableWebMvc` 없이 Boot의 MVC 자동 구성이 만든 빈이에요.
② 커스텀이 없으면 28개예요. 같은 클래스가 두 번(1·29번, 7·30번) 나오는 건 애노테이션용과 catch-all용이에요.

같은 앱에 `spring-boot-starter-security`와 `spring-boot-data-commons`를 더하니 36개가 됐어요(이름 줄임).

```text
 1 data.web.ProxyingHandlerMethodArgumentResolver        ← 맨 앞에 끼어듦 (8장 🔬 3)
27 data.web.Sort…  28 data.web.Pageable…  29 data.web.Proxying…
30 security…AuthenticationPrincipal…  31 (옛 패키지의 같은 이름)  32 security…CurrentSecurityContext…  33 security…CsrfToken…
```

`Pageable`([[10-03_페이징과_정렬|10-03]])과 `@AuthenticationPrincipal`([[12-05_SecurityContext|12-05]])도 커스텀 구역의 리졸버일 뿐이에요.

### 5.2 실무 예제 — `@LoginMember`로 회원 주입

```java
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)                                   // ① 실행 중에 읽어야 함
public @interface LoginMember {}

class LoginMemberArgumentResolver implements HandlerMethodArgumentResolver {
    private final MemberRepository memberRepository;
    LoginMemberArgumentResolver(MemberRepository memberRepository) { this.memberRepository = memberRepository; }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {      // ② 애노테이션 + 타입 둘 다
        boolean supports = parameter.hasParameterAnnotation(LoginMember.class)
                && parameter.getParameterType() == Member.class;
        System.out.printf("supportsParameter(%s %s) → %s%n",
                parameter.getParameterType().getSimpleName(), parameter.getParameterName(), supports);
        return supports;
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                  NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        String header = webRequest.getHeader("X-Member-Id");              // ③ 지금은 헤더, 나중엔 세션·토큰
        if (header == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "로그인이 필요해요"); // ④
        Member member = memberRepository.findById(Long.parseLong(header))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "없는 회원이에요"));
        System.out.println("resolveArgument → " + member);
        return member;
    }
}

@Configuration
class WebConfig implements WebMvcConfigurer {
    private final MemberRepository memberRepository;
    WebConfig(MemberRepository memberRepository) { this.memberRepository = memberRepository; }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new LoginMemberArgumentResolver(memberRepository));  // ⑤ 커스텀 구역에 추가
    }
}

@RestController
class OrderController {
    @GetMapping("/orders/me")
    String me(@LoginMember Member member) { return member.name() + "(" + member.grade() + ")"; }

    @PostMapping("/orders")
    String order(@LoginMember Member member, @RequestBody OrderRequest request) {   // ⑥ 기본과 섞어 쓰기
        int discount = member.grade() == Grade.VIP ? 1_000 : 0;
        return "%s님 주문: %s x%d, 결제 %d원".formatted(member.name(), request.menu(),
                request.quantity(), 4_500 * request.quantity() - discount);
    }
}
```

```text
GET  /orders/me  X-Member-Id: 1  → 태인(VIP) [200]
     supportsParameter(Member member) → true / resolveArgument → Member[name=태인, grade=VIP]
GET  /orders/me  X-Member-Id: 2  → 민지(BASIC) [200]
     resolveArgument → Member[name=민지, grade=BASIC]          ← supportsParameter는 안 불림 (캐시)
GET  /orders/me  (헤더 없음)      → 401 · DEBUG Could not resolve parameter [0] in …: 401 UNAUTHORIZED "로그인이 필요해요"
POST /orders     X-Member-Id: 1, {"menu":"아메리카노","quantity":2} → 태인님 주문: 아메리카노 x2, 결제 8000원 [200]
     TRACE HandlerMethod : Arguments: [Member[name=태인, grade=VIP], OrderRequest[menu=아메리카노, quantity=2]]
```

① `RUNTIME`이 아니면 `hasParameterAnnotation()`이 못 봐요.
② 애노테이션만 보면 `@LoginMember String name` 같은 실수도 받아 버려요.
③ 회원을 **어디서** 꺼내는지가 한 곳에 모여, 인증 방식이 바뀌어도 컨트롤러는 그대로예요.
④ 리졸버의 예외도 예외 리졸버로 가고([[06-10_예외_처리_전략|06-10]]) 메서드는 불리지 않아요.
⑤ 기본을 대체하지 않고 **목록에 더해요**. `@ExceptionHandler` 메서드 인자에도 쓰여요.
⑥ 26번(커스텀)과 8번(`@RequestBody`)이 각자 손들었어요. 인자 배열은 `HandlerMethod` 로거를 TRACE로 두면 보여요. 비로그인 허용은 `@LoginMember(required = false)` 같은 속성을 읽어 `null`을 돌려주면 돼요(실행 결과 `Arguments: [null]`).

### 5.3 커스텀 `ReturnValueHandler` — 영수증 반환

`Receipt`를 반환하면 손님용 텍스트 영수증과 `X-Receipt-No` 헤더로 응답하게 해 볼게요.

```java
record Receipt(long orderId, String memberName, List<String> lines, int total) {}

class ReceiptReturnValueHandler implements HandlerMethodReturnValueHandler {
    @Override
    public boolean supportsReturnType(MethodParameter returnType) {
        return Receipt.class.isAssignableFrom(returnType.getParameterType());
    }

    @Override
    public void handleReturnValue(Object returnValue, MethodParameter returnType,
                                  ModelAndViewContainer mavContainer, NativeWebRequest webRequest) throws Exception {
        mavContainer.setRequestHandled(true);                                  // ① "응답은 내가 썼다"
        Receipt r = (Receipt) returnValue;
        HttpServletResponse response = webRequest.getNativeResponse(HttpServletResponse.class);
        response.setContentType("text/plain;charset=UTF-8");
        response.setHeader("X-Receipt-No", String.valueOf(r.orderId()));
        String text = "[Spring Café 영수증 #" + r.orderId() + "]\n" + String.join("\n", r.lines())
                + "\n합계 " + r.total() + "원 · " + r.memberName() + "\n";
        response.getOutputStream().write(text.getBytes(StandardCharsets.UTF_8));
    }
}
// WebConfig에 추가: addReturnValueHandlers(handlers) { handlers.add(new ReceiptReturnValueHandler()); }

@Controller                                                                    // ② @RestController가 아님
class ReceiptController {
    @GetMapping("/receipts/{orderId}")
    Receipt receipt(@PathVariable long orderId, @LoginMember Member member) {
        return new Receipt(orderId, member.name(), List.of("아메리카노 x2  9000", "VIP 할인  -1000"), 8_000);
    }
}
// OrderController(@RestController)에도 Receipt를 돌려주는 GET /api/receipts/{orderId}를 둠
```

```text
GET /receipts/42  X-Member-Id: 1  → 200, X-Receipt-No: 42, Content-Type: text/plain;charset=UTF-8
[Spring Café 영수증 #42]
아메리카노 x2  9000
VIP 할인  -1000
합계 8000원 · 태인
GET /api/receipts/42 (@RestController) → {"orderId":42,"memberName":"태인","lines":["아메리카노 x2  9000"],"total":8000} [200]
```

① 4.3의 `requestHandled`예요. 빠지면? 11장 문제 2.
② `@RestController` 쪽은 12번 `@ResponseBody` 처리기가 먼저 손들어 **JSON**이 나갔어요.

### 5.4 `@InitBinder` — 파라미터마다 불린다

[[06-04_요청_데이터_받기|06-04]] 함정 2("빈 문자열은 '없음'이 아니다")를 바인더 설정으로 막아 볼게요.

```java
@RestController
class MenuController {
    @InitBinder
    void trimStrings(WebDataBinder binder) {
        System.out.println("@InitBinder → objectName=" + binder.getObjectName());
        binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));  // ① 앞뒤 공백 제거, 빈 값은 null
    }

    @GetMapping("/menus")
    String list(@RequestParam String category, @RequestParam(defaultValue = "20") int size) {
        return "category=[%s], size=%d".formatted(category, size);
    }
}
```

```text
GET /menus?category=coffee          → category=[coffee], size=20 [200]
      @InitBinder → objectName=category
      @InitBinder → objectName=size                      ← 요청 하나에 두 번
GET /menus?category=%20coffee%20&size=5 → category=[coffee], size=5 [200]
GET /menus?category=&size=5         → 400
      MissingServletRequestParameterException: Required request parameter 'category'
      for method parameter type String is present but converted to null
```

① `true`는 "빈 문자열이면 `null`로"예요. 변환 결과가 `null`이라 필수 검사에 걸려 400이 됐어요. `objectName`이 파라미터 이름이라 `@InitBinder("category")`로 좁힐 수 있고, 모든 컨트롤러에 쓰려면 `@ControllerAdvice`에 둬요.

> [!example] 🧪 직접 해보기
> 1. 5.1의 `ResolverDump`를 넣고 `java -jar target/*.jar --server.port=0`으로 띄운 뒤, 의존성을 하나씩 더하며 목록이 어떻게 바뀌는지 비교해 보세요.
> 2. `ReceiptController`를 `@RestController`로 바꾸면? (실행 결과 영수증 대신 **JSON**이에요. 5.3 ②)

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`addArgumentResolvers`로 `@RequestBody`·`@RequestParam` 처리도 바꿀 수 있다"
> **왜 그렇게 생각하기 쉬울까?** "리졸버를 추가한다"는 이름이 기존 동작을 덮어쓸 것 같아서요.
> ✅ **사실**: 커스텀은 ①애노테이션·②타입 구역 **뒤**에 들어가요. `WebMvcConfigurer` 자바독도 "This does not override the built-in support … configure `RequestMappingHandlerAdapter` directly."라고 해요. 본문 읽기 전·후에 끼어들려면 `RequestBodyAdvice`·`HttpMessageConverter`([[06-06_HttpMessageConverter|06-06]])가 맞는 자리예요.

> [!failure] ❌ 오해 2: "`supportsParameter`는 요청마다 불리니, 요청을 보고 맡을지 정할 수 있다"
> **왜 그렇게 생각하기 쉬울까?** 짝인 `resolveArgument`가 요청마다 불리니까요.
> ✅ **사실**: 컴포지트가 `MethodParameter`별로 선택을 **캐시**해요. 5.2에서 `/orders/me`를 두 번 불렀더니 `supportsParameter`는 첫 요청에만 찍혔어요. 그래서 `supportsParameter`는 시그니처(애노테이션·타입)만 보고, 요청에 따라 달라지는 일("비로그인이면 `null`")은 `resolveArgument` 안에서 해요.

> [!failure] ❌ 오해 3: "반환값 핸들러를 등록하면 어느 컨트롤러에서든 쓰인다"
> **왜 그렇게 생각하기 쉬울까?** "타입만 맞으면 손든다"고 생각해서요.
> ✅ **사실**: `@ResponseBody` 처리기(12번)가 커스텀(15번)보다 **앞**이고, `@RestController`는 클래스에 `@ResponseBody`가 있어 모든 메서드가 12번에 잡혀요. 5.3에서 같은 `Receipt`가 `@Controller`에서는 영수증, `@RestController`에서는 JSON이었어요. REST 응답 모양은 `ResponseEntity`·`ResponseBodyAdvice`([[06-08_응답_만들기와_ProblemDetail|06-08]])·메시지 컨버터로 바꿔요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 내 리졸버가 불리지 않는다 — 기본 리졸버가 먼저 가져감
> **증상**: 회원이 설정한 언어로 메뉴판을 보여 주려고 `@MemberLocale Locale locale` 리졸버를 만들었어요. 민지(영어 설정)가 `Accept-Language: ko`로 오면 `ko`가 들어와요.
> ```text
> GET /menus/board  X-Member-Id: 2, Accept-Language: ko → 메뉴판 언어=ko   (MemberLocaleArgumentResolver 로그 없음)
> GET /menus/board2 (@MemberLocale PreferredLanguage)   → 메뉴판 언어=en   (MemberLocaleArgumentResolver → en)
> ```
> **원인**: 16번 `ServletRequestMethodArgumentResolver`는 `Locale.class == paramType`이면 **애노테이션과 무관하게** 손들어, 27번 커스텀까지 오지 않아요. `HttpServletRequest`·`HttpSession`·`InputStream`·`TimeZone`·`ZoneId`·`HttpMethod`·`Principal`(애노테이션 없을 때)도 같아요.
> **해결**: ① 기본이 모르는 **전용 타입**(`record PreferredLanguage(Locale locale)`)으로 받아요(위 `board2`). ② `Locale`이라면 정답은 사실 **`LocaleResolver`** 교체예요([[06-02_DispatcherServlet_흐름|06-02]] 특수 빈). ③ 목록 맨 앞에 끼우기(8장 🔬 3)는 최후의 수단이에요.

> [!warning] ⚠️ 함정 2: 등록을 잊으면 에러가 아니라 `@ModelAttribute`가 된다
> **증상**: 새 모듈에서 `WebConfig`가 빠졌는데 앱이 잘 뜨고, 이렇게 동작해요.
> ```text
> GET  /orders/me  X-Member-Id: 2                       → null(null) [200]
> GET  /orders/me?name=해커&grade=VIP  X-Member-Id: 2   → 해커(VIP) [200]
> POST /orders?name=해커&grade=VIP  (로그인 헤더 없음)   → 해커님 주문: 아메리카노 x2, 결제 8000원 [200]
> ```
> **원인**: 아무도 손들지 않은 `Member`는 단순 타입이 아니라 30번 catch-all `@ModelAttribute`가 맡아, **쿼리 파라미터로 `Member`를 만들어** 넣어요. 401이 아니라 **VIP 할인을 받는 비회원 주문**이 됐어요.
> **해결**: 리졸버 등록을 공용 설정(사내 스타터 등)에 두고, "헤더 없으면 401"을 웹 계층 테스트로 고정해요([[11-06_웹_계층_테스트|11-06]]).

**베스트 프랙티스**

- **전용 애노테이션 + 전용 타입** — `supportsParameter`에서 둘 다 확인하면 기본과 겹치지 않고(함정 1) 실수도 걸러요(5.2 ②).
- **기존 리졸버부터** — 인증 정보는 Spring Security의 `@AuthenticationPrincipal`, 페이징은 `Pageable`이 이미 있어요.
- **리졸버는 상태 없이** — 어댑터에 하나만 등록돼 모든 요청 스레드가 같이 써요. 요청 값은 지역 변수에만([[01-07_동시성_기초와_ThreadLocal|01-07]]).
- **반환값 핸들러는 마지막 선택지** — `ResponseEntity`·`ResponseBodyAdvice`·`HttpMessageConverter`가 먼저예요.
- **`@InitBinder`는 좁게** — 컨트롤러 하나의 특수 규칙만. 전역 변환은 `WebMvcConfigurer#addFormatters()`로.
- **목록을 출력해 확인** — 의존성을 바꿨으면 5.1처럼 실제 순서를 찍어 봐요.

---

## 8. 🔴 깊이 파기 — 내부 구현

**Framework 7.0.9 · Boot 4.1.1 소스**로 확인한 호출 순서예요.

> [!info]- 🔬 소스 코드로 확인 1 — 어댑터에서 `invokeAndHandle`까지 (펼치기)
> `handleInternal()` → `invokeHandlerMethod()`: `getDataBinderFactory()`·`getModelFactory()`(컨트롤러별 캐시, `@ControllerAdvice` 것을 **앞에**) → `createInvocableHandlerMethod()` → `new ModelAndViewContainer()` → `initModel()` → `invokeAndHandle()` → `getModelAndView()`.
> ```java
> // ServletInvocableHandlerMethod#invokeAndHandle (요약)
> Object returnValue = invokeForRequest(webRequest, mavContainer, providedArgs);
> setResponseStatus(webRequest);                                  // @ResponseStatus
> if (returnValue == null) {
>     if (isRequestNotModified(webRequest) || getResponseStatus() != null || mavContainer.isRequestHandled()) {
>         mavContainer.setRequestHandled(true); return;
>     }
> } else if (StringUtils.hasText(getResponseStatusReason())) { mavContainer.setRequestHandled(true); return; }
> mavContainer.setRequestHandled(false);
> this.returnValueHandlers.handleReturnValue(returnValue, getReturnValueType(returnValue), mavContainer, webRequest);
> ```
> `invokeForRequest()` = `getMethodArgumentValues()` → (6.1+) `applyArgumentValidation()`([[06-09_요청_검증|06-09]]) → `doInvoke(args)`. 인자 해석은 파라미터마다 미리 주어진 인자(`providedArgs`, 예: `@InitBinder`의 `WebDataBinder`) → 없으면 `supportsParameter()` 거짓일 때 `IllegalStateException("… No suitable resolver")`, 참이면 `resolveArgument()`예요.
>
> 📁 `spring-webmvc/.../mvc/method/annotation/RequestMappingHandlerAdapter.java`, `.../ServletInvocableHandlerMethod.java`, `spring-web/.../method/support/InvocableHandlerMethod.java`

> [!info]- 🔬 소스 코드로 확인 2 — 두 컴포지트의 차이 (펼치기)
> ```java
> // HandlerMethodArgumentResolverComposite#getArgumentResolver
> HandlerMethodArgumentResolver result = this.argumentResolverCache.get(parameter);  // ConcurrentHashMap(256)
> if (result == null) {
>     for (HandlerMethodArgumentResolver resolver : this.argumentResolvers) {
>         if (resolver.supportsParameter(parameter)) {
>             result = resolver;
>             this.argumentResolverCache.put(parameter, result);
>             break;
> ```
> - `supportsParameter()`·`resolveArgument()` 모두 이 메서드를 거쳐요. `MethodParameter#equals()`가 클래스·실행 대상·인덱스·중첩 수준으로 비교해서 요청마다 새 객체여도 같은 칸을 찾아요(오해 2).
> - `HandlerMethodReturnValueHandlerComposite`는 **캐시가 없고**, `selectHandler()`가 `isAsyncReturnValue()`면 `AsyncHandlerMethodReturnValueHandler`만 후보로 둬요. 없으면 `"Unknown return value type: …"`.
>
> 📁 `spring-web/.../method/support/HandlerMethodArgumentResolverComposite.java`, `.../HandlerMethodReturnValueHandlerComposite.java`

> [!info]- 🔬 소스 코드로 확인 3 — 목록은 언제, 어디서 조립될까 (펼치기)
> 1. `WebMvcConfigurationSupport#requestMappingHandlerAdapter()`가 `setCustomArgumentResolvers(getArgumentResolvers())`를 해요. `final`인 `getArgumentResolvers()`는 `addArgumentResolvers()`(모든 `WebMvcConfigurer`에 위임)로 채우고, 같은 목록을 `ExceptionHandlerExceptionResolver`에도 넣어요. Spring Security도 이 길로 네 개를 더해요(`WebMvcSecurityConfiguration`).
> 2. `RequestMappingHandlerAdapter#afterPropertiesSet()`이 리졸버가 `null`이면 `getDefaultArgumentResolvers()`(커스텀은 `// Custom arguments` 자리)로 컴포지트를 만들고, `@InitBinder`용·반환값용도 같은 식으로 만들어요.
> 3. **기본 순서를 바꾸는 길**: `setArgumentResolvers(list)`는 기본을 **통째로 대체**해요(Boot에선 `WebMvcRegistrations`로 어댑터 하위 클래스도 가능). Spring Data(`ProjectingArgumentResolverRegistrar`)는 `BeanPostProcessor#postProcessAfterInitialization()`(= `afterPropertiesSet` 뒤)에서 목록을 복사해 **0번에 자기 리졸버를 넣고** `setArgumentResolvers()`로 바꿔요. 같은 방식으로 함정 1의 리졸버를 맨 앞에 넣었더니 `/menus/board`가 `en`이 됐어요. 대신 모든 파라미터가 그 리졸버를 **먼저** 거치니 `supportsParameter()`가 아주 좁아야 해요([[02-12_컨테이너_확장_포인트|02-12]]).
>
> 📁 `spring-webmvc/.../config/annotation/WebMvcConfigurationSupport.java`, `spring-boot-webmvc/.../WebMvcRegistrations.java`, `spring-data-commons` 4.1.1, `spring-security-config` 7.1.1

> [!info]- 🔬 소스 코드로 확인 4 — 바인더 하나가 만들어지는 순서 (펼치기)
> `DefaultDataBinderFactory#createBinderInternal()`: `createBinderInstance()`(MVC는 `ExtendedServletRequestDataBinder`) → `initializer.initBinder()`(전역) → `initBinder()`. `InitBinderDataBinderFactory#initBinder()`는 `value`가 비었거나 `objectName`을 포함하는 `@InitBinder`만 `invokeForRequest(request, null, dataBinder)`로 부르고, 반환값이 있으면 `"@InitBinder methods must not return a value (should be void)"`예요. 바인더를 만드는 곳은 `AbstractNamedValueMethodArgumentResolver`(값마다)·`ModelAttributeMethodProcessor`(속성마다)·`ModelFactory#updateBindingResult()`(렌더링 전)예요.
>
> 📁 `spring-web/.../bind/support/DefaultDataBinderFactory.java`, `.../method/annotation/InitBinderDataBinderFactory.java`

> [!info]- 🔬 설계 의도 — 왜 '목록 + 첫 승자'일까 (펼치기)
> - **전략 + 컴포지트**: 작은 전략들을 컴포지트가 하나처럼 보이게 해서 어댑터는 30개를 몰라도 돼요([[01-02_스프링_속_디자인_패턴|01-02]]).
> - **명시가 추측보다 먼저**: 애노테이션 → 타입 → 커스텀 → catch-all 순이라 커스텀이 `@RequestBody` 같은 명시 선언을 가로채지 못해요. 대가가 함정 1이에요.
> - **같은 모양의 반복**: `spring-messaging`([[06-18_WebSocket과_STOMP|06-18]])과 WebFlux에도 같은 이름의 인터페이스가 있어요. WebFlux 것은 `Mono<Object>`를 돌려주는 다른 인터페이스예요([[15-09_WebFlux_아키텍처|15-09]]).

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | Spring 2.5 (2007) | `AnnotationMethodHandlerAdapter`, 2.5.2 `WebArgumentResolver` | 처리 로직이 어댑터 안에 몰림 |
> | **Spring 3.1 (2011)** | `RequestMappingHandlerAdapter`, `HandlerMethodArgumentResolver`·`ReturnValueHandler`, 두 컴포지트, `ModelAndViewContainer`, `WebMvcConfigurer#addArgumentResolvers` | 오늘의 '리졸버 목록' 구조 |
> | Spring 3.2 | `AnnotationMethodHandlerAdapter` deprecated | |
> | Spring 4.2 | `AsyncHandlerMethodReturnValueHandler` | 비동기 반환값 우선 선택 |
> | Spring 5.0 | `AnnotationMethodHandlerAdapter` **삭제** (jar 확인: 4.3.30엔 있고 5.0.0엔 없음) | 3.1 구조만 남음 |
> | Spring 5.3.1 | `PrincipalMethodArgumentResolver`를 catch-all에 | 커스텀 애노테이션 붙은 `Principal`은 커스텀이 먼저 받게 |
> | Spring 6.1 | `invokeForRequest()`에 메서드 검증(`HandlerMethodValidator`) | 인자 해석 뒤, 호출 전 |
> | Spring 6.2.9 | `ResponseEntityReturnValueHandler` | `ResponseEntity` 전용 분리 |
> | **Spring 7.0** | 타입 구역에 `ApiVersionMethodArgumentResolver` | API 버전을 인자로 ([[06-16_API_버저닝\|06-16]]) |
>
> 3.1의 "목록 + 첫 승자 + 커스텀은 중간" 구조가 15년째 그대로이고, 변화는 **목록에 한두 줄씩** 더해지는 모양이에요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - `RequestMappingHandlerAdapter` → `ServletInvocableHandlerMethod#invokeAndHandle`: 인자 해석 → (검증) → 호출 → 반환값 처리 → `requestHandled`면 `null`, 아니면 `ModelAndView`.
> - 리졸버 목록: **애노테이션 → 타입 → 커스텀 → catch-all**. 처음 손든 하나, `MethodParameter`별 캐시.
> - 반환값 목록: 타입 → 애노테이션(`@ResponseBody`) → 다목적 → 커스텀 → catch-all. `@RestController`에선 커스텀이 못 받음.
> - 커스텀은 `WebMvcConfigurer#addArgumentResolvers`·`addReturnValueHandlers`로 **추가**. 등록을 잊으면 `@ModelAttribute`로 샘.
> - `@InitBinder`는 바인더가 만들어질 때마다(파라미터마다) 불림.
> - 🔑 **한 문장 암기**: "**줄 선 담당자 중 처음 손든 하나가 맡고, 새 담당자는 기본 뒤·마지막 앞에 선다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[06-02_DispatcherServlet_흐름|06-02 HandlerAdapter]], [[06-04_요청_데이터_받기|06-04 파라미터 선언]], [[03-05_데이터_바인딩|03-05 데이터 바인딩]], [[01-03_애노테이션과_리플렉션|01-03 리플렉션]]
- 이 장을 기반으로 하는 개념: [[06-06_HttpMessageConverter|06-06 메시지 컨버터]] → [[06-09_요청_검증|06-09 메서드 검증]] → [[06-10_예외_처리_전략|06-10 @ExceptionHandler]] · [[06-15_비동기_요청_처리|06-15 비동기 반환값]] · [[12-05_SecurityContext|12-05 @AuthenticationPrincipal]] · [[10-03_페이징과_정렬|10-03 Pageable]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 5.1의 앱에서 `GET /quiz?name=민지&grade=BASIC&menu=latte`를 `X-Member-Id: 1`, `Accept-Language: en`으로 보내면 `a`~`d`에는 무엇이, 몇 번 리졸버로 들어갈까요?

```java
@GetMapping("/quiz")
String quiz(@LoginMember Member a, Member b, Locale c, Map<String, String> d) { … }
```

> [!success]- 정답과 해설
> 실행 결과: `a=Member[name=태인, grade=VIP], b=Member[name=민지, grade=BASIC], c=en, d={member=Member[name=민지, grade=BASIC], org.springframework.validation.BindingResult.member=… 0 errors}`
> - `a` — 26번 `@LoginMember`.
> - `b` — 26번이 거절(`supportsParameter(Member b) → false`)하고 30번 catch-all `@ModelAttribute`가 **쿼리로 만들었어요**(함정 2와 같은 원리).
> - `c` — 16번 타입 리졸버가 `Accept-Language`로.
> - `d` — 애노테이션 없는 `Map`은 21번 `MapMethodProcessor`가 **모델**(`ModelAndViewContainer`의 `ModelMap`)을 줘요. 그래서 `b`가 `member`라는 이름으로 바인딩 결과와 함께 들어 있고 `menu=latte`는 없어요. 요청 파라미터 전부는 `@RequestParam Map`이에요([[06-04_요청_데이터_받기|06-04]]).

**문제 2. (버그 찾기)** 5.3의 핸들러에서 `mavContainer.setRequestHandled(true)`를 지웠더니 `/receipts/42`가 404예요. `X-Receipt-No: 42` 헤더는 있는데 본문은 JSON 오류예요. 왜일까요?

> [!success]- 정답과 해설
> DEBUG 로그(발췌)가 답이에요.
> ```text
> InternalResourceView : View name [receipts/42], model {}
> InternalResourceView : Forwarding to [receipts/42]
> DispatcherServlet : "FORWARD" dispatch for GET "/receipts/receipts/42"
> ResourceHttpRequestHandler : Resource not found for path [receipts/receipts/42]
> ```
> 표시가 없어 어댑터가 `ModelAndView`를 돌려줬고, `DispatcherServlet`이 요청 경로로 **기본 뷰 이름** `receipts/42`를 붙여 렌더링했어요. 기본 `InternalResourceViewResolver`가 **포워드**하며 커밋 전 응답 버퍼(영수증)를 지웠고, 그런 리소스가 없어 404예요. 헤더만 남은 이유예요.

**문제 3. (설계 선택)** 각각 무엇으로 풀까요? (커스텀 리졸버 / 커스텀 반환값 핸들러 / 다른 방법)
- (A) 모든 매장 API가 헤더 `X-Store-Id`로 매장을 찾아 `Store` 객체가 필요해요.
- (B) `@RestController`의 모든 응답을 `{"data": …}`로 감싸고 싶어요.
- (C) 쿼리의 `2026.11.05` 형식 날짜를 `LocalDate`로 받고 싶어요.

> [!success]- 정답과 해설
> **(A) 커스텀 리졸버** — `@CurrentStore Store store`. `@LoginMember`와 같은 구조예요.
> **(B) `ResponseBodyAdvice`** — `@RestController`에선 커스텀 반환값 핸들러가 불리지 않아요(오해 3). 감쌀지 말지는 [[06-08_응답_만들기와_ProblemDetail|06-08]]에서 다뤄요.
> **(C) 변환** — `@DateTimeFormat(pattern = "yyyy.MM.dd")`나 `Formatter`([[03-04_타입_변환|03-04]]). 리졸버는 "어디서 꺼내나", 바인더·포매터는 "어떻게 바꾸나"를 맡아요.

---

## 12. 🎤 면접 질문

> [!question]- Q. 컨트롤러 파라미터에 값이 들어오는 원리를 설명해 주세요.
> `RequestMappingHandlerAdapter`가 `ServletInvocableHandlerMethod#invokeAndHandle()`을 부르면, 파라미터마다 리졸버 컴포지트가 목록을 앞에서부터 `supportsParameter()`로 묻고 처음 참을 답한 리졸버의 `resolveArgument()`로 값을 만듭니다. 선택은 `MethodParameter`별로 캐시합니다. 목록이 애노테이션 → 타입 → 커스텀 → catch-all 순이라 애노테이션을 생략하면 catch-all이 `@RequestParam`·`@ModelAttribute`로 처리합니다.
>
> ↳ **꼬리 질문**: 아무 리졸버도 맡지 않으면? → catch-all 때문에 드물지만, 없으면 `IllegalStateException`("No suitable resolver")입니다.

> [!question]- Q. 커스텀 `HandlerMethodArgumentResolver`는 어떻게 만들고, 목록의 어디에 들어가나요?
> `supportsParameter()`에서 전용 애노테이션과 타입을 확인하고 `resolveArgument()`에서 값을 만들어, `WebMvcConfigurer#addArgumentResolvers()`로 등록합니다. 기본 애노테이션·타입 리졸버 뒤, catch-all 앞에 들어가서 `Locale`처럼 기본이 맡는 타입은 가로챌 수 없습니다.
>
> ↳ **꼬리 질문**: 꼭 맨 앞에 두려면? → `BeanPostProcessor`에서 목록을 복사해 앞에 넣고 `setArgumentResolvers()`로 교체합니다(Spring Data 방식).

> [!question]- Q. `@ResponseBody`와 뷰 이름 반환은 내부에서 어떻게 갈리나요?
> 반환값 핸들러 목록에서 갈립니다. `RequestResponseBodyMethodProcessor`는 `@ResponseBody`를 보고 메시지 컨버터로 본문을 쓴 뒤 `setRequestHandled(true)`를 해서 어댑터가 `null`을 돌려줍니다. `String`은 `ViewNameMethodReturnValueHandler`가 뷰 이름으로 기록해 `ModelAndView`로 렌더링됩니다.
>
> ↳ **꼬리 질문**: `@RestController`에서 커스텀 반환값 핸들러가 안 불리는 이유는? → `@ResponseBody` 처리기가 커스텀보다 앞에 있어서입니다.

> [!question]- Q. `@InitBinder`는 언제, 몇 번 실행되나요?
> `WebDataBinder`가 만들어질 때마다입니다. `@RequestParam` 같은 값은 값마다, `@ModelAttribute`는 속성마다 바인더를 만들어 요청 하나에 여러 번 불릴 수 있습니다. 순서는 전역 `WebBindingInitializer` → `@ControllerAdvice`의 `@InitBinder` → 컨트롤러의 `@InitBinder`이고, `@InitBinder("이름")`으로 대상을 좁힙니다.

---

## ✅ 셀프 체크

- [ ] `invokeHandlerMethod()` → `invokeAndHandle()` → 인자 해석·호출·반환값 처리·`ModelAndView` 판정 순서를 그림 없이 설명할 수 있다
- [ ] 리졸버 목록의 네 구역과 캐시 규칙으로 파라미터마다 어떤 리졸버가 뽑힐지 예측할 수 있다
- [ ] `@LoginMember` 리졸버와 커스텀 `ReturnValueHandler`를 만들어 `WebMvcConfigurer`로 등록할 수 있다
- [ ] `ModelAndViewContainer`의 `requestHandled`와 `@InitBinder`의 실행 시점을 설명할 수 있다
- [ ] 기본에 가로채이는 커스텀, 등록 누락으로 생기는 `@ModelAttribute` 바인딩을 진단하고 고칠 수 있다

## 📚 참고 자료

- [Spring Framework Reference — Method Arguments](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-methods/arguments.html) · [Return Values](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-methods/return-types.html) · [`@InitBinder`](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-initbinder.html) — 확인 2026-11-05
- 소스 대조: `spring-framework` v7.0.9 — `RequestMappingHandlerAdapter`, `(Servlet)InvocableHandlerMethod`, 두 컴포지트, `ModelAndViewContainer`, `ModelFactory`, `ServletRequestMethodArgumentResolver`, `PrincipalMethodArgumentResolver`, `MapMethodProcessor`, `RequestResponseBodyMethodProcessor`, `(InitBinder|Default)DataBinderFactory`, `WebMvcConfigurationSupport`, `WebMvcConfigurer`, `@since` / `spring-boot` v4.1.1 `WebMvcRegistrations` / `spring-data-commons` 4.1.1 · `spring-security-config` 7.1.1 / Maven Central `spring-webmvc` 3.1.4·3.2.18·4.3.30·5.0.0 jar
- 실행 확인: 목록 출력(기본, +Security·Data), 5.2~5.4 전 요청, `supportsParameter` 캐시, 함정 1·2, 맨 앞 끼우기, 문제 1·2 (Boot 4.1.1 · JDK 21)

---

⬅️ 이전: [[06-04_요청_데이터_받기|06-04 요청 데이터 받기]] · 🗺 [[06-00_Spring_MVC_개요|파트 지도]] · ➡️ 다음: [[06-06_HttpMessageConverter|06-06 HttpMessageConverter와 콘텐츠 협상]]
