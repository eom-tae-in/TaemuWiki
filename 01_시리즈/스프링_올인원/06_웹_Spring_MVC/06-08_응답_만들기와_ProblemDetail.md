---
id: "06-08"
title: "응답 만들기: ResponseEntity · 상태 코드 · ProblemDetail"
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

# 06-08. 응답 만들기: ResponseEntity · 상태 코드 · ProblemDetail

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 일관된 성공·실패 응답을 어떻게 설계할까?
>
> 이 장을 마치면,
> - `@ResponseBody`·`@ResponseStatus`·`ResponseEntity` 중 상태·헤더·본문을 정하기에 맞는 것을 **고를 수 있어요**
> - 생성·삭제·충돌·검증 실패에 맞는 상태 코드를 **고를 수 있어요**
> - RFC 9457 Problem Details의 다섯 필드와 확장 속성을 **설명하고**, `ProblemDetail`·`ErrorResponseException`으로 **만들 수 있어요**
> - `spring.mvc.problemdetails.enabled`와 `problemDetail.*` 메시지 코드로 스프링 오류까지 같은 모양으로 맞추고 **번역할 수 있어요**
> - 공통 봉투와 'HTTP 그대로' 방식의 트레이드오프를 **설명하고**, 목록·페이징 응답 모양을 **정할 수 있어요**
>
> ⏱ 35분 · 난이도 🟡 실무 · 선수 지식: [[01-09_HTTP_핵심|01-09 HTTP 핵심]], [[06-06_HttpMessageConverter|06-06 HttpMessageConverter]] · 📌 기준 Spring Framework 7.0 · Boot 4.1 (확인 2026-11-05)

> **한 줄 요약**: 결과의 종류는 **HTTP 상태 코드**가, 실패의 내용은 **RFC 9457 `ProblemDetail`** 한 가지 모양이 말하게 해요. 상태·헤더까지 정하려면 `ResponseEntity`를 반환하고, 실패는 `ErrorResponseException`을 던진 뒤 `spring.mvc.problemdetails.enabled=true`로 스프링이 만드는 오류까지 같은 모양으로 맞춰요.

🗺 **지금 어디쯤?** `웹` › `06 Spring Web MVC` › **응답 만들기** — 앞 장에서 객체가 JSON이 되는 규칙(Jackson 3)을 봤어요. 이 장에서는 그 JSON에 **상태 코드와 헤더를 붙여 응답을 완성**하고 실패 응답의 표준 모양을 정해요. 다음 장에서는 잘못된 입력을 걸러 내는 **검증**과 그 오류 응답을 다뤄요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **상태 코드(status code)** | 응답 첫 줄의 세 자리 숫자. 2xx 성공, 4xx 요청 쪽 잘못, 5xx 서버 쪽 잘못([[01-09_HTTP_핵심\|01-09]]) |
| **`Location` 헤더** | 새로 만든 자원의 주소를 알려 주는 응답 헤더. 201과 짝이에요 |
| **`ResponseEntity`** | 상태 코드·헤더·본문을 **한 객체**에 담아 반환하는 스프링 타입 |
| **`@ResponseStatus`** | 메서드나 예외 클래스에 **고정** 상태 코드를 붙이는 애노테이션 |
| **Problem Details(RFC 9457)** | HTTP API 오류 본문의 표준. 다섯 필드와 미디어 타입 `application/problem+json`을 정해요 |
| **`ProblemDetail`** | 그 표준 본문을 담는 스프링 클래스(6.0+) |
| **`ErrorResponse` · `ErrorResponseException`** | "나는 이 상태·헤더·본문으로 응답돼야 해"를 아는 예외의 **계약** · 그 기본 구현 |
| **확장 속성(extension member)** | 표준 다섯 필드 밖에 API가 덧붙이는 필드. 예: `orderId` |
| **봉투(envelope)** | 모든 응답을 `{"success","data","error"}` 같은 공통 껍데기로 감싸는 방식 |
| **메시지 코드** | `MessageSource`에서 문구를 찾는 키. 언어별 파일에 같은 키로 번역을 둬요([[03-08_국제화_MessageSource\|03-08]]) |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**의 첫 주문 API는 이렇게 응답했어요.

```java
// 옛 주문 조회 API (읽기용 예시)
@GetMapping("/orders/{id}")
Map<String, Object> find(@PathVariable long id) {
    Map<String, Object> result = new HashMap<>();
    Order order = orderRepository.findById(id);
    if (order == null) {
        result.put("result", "FAIL");                 // ① 실패인데 상태는 200
        result.put("message", "주문이 없습니다");       // ② 사람용 문장 하나
        return result;
    }
    result.put("result", "SUCCESS");
    result.put("data", order);
    return result;
}
```

① 모든 응답이 200이라 모니터링의 오류율은 늘 0%였고, 캐시와 재시도 라이브러리도 실패를 몰랐어요.
② 앱은 `message`에 "없습니다"가 있는지 **문자열을 검사**했어요. 문구를 고치자 앱이 깨졌어요.

팀이 늘자 결제 팀은 `{"error":"…"}`, 메뉴 팀은 `{"code":"E001","msg":"…"}`를 썼고, 스프링이 막은 요청(없는 주소, 깨진 JSON)은 Boot 기본 형식 `{"timestamp","status","error","path"}`였어요. 클라이언트는 오류 형식 네 가지를 알아야 했고, 영어 키오스크에도 한국어 문장이 나갔어요.

**해결 아이디어**: 결과의 종류는 **HTTP 상태 코드**가 말하게 하고, 실패 본문은 업계 표준 **하나**(RFC 9457)로 통일하고, 사람이 읽을 문장은 **메시지 파일**에서 언어별로 꺼내자. 스프링은 셋 모두에 도구를 줘요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 픽업대에서 손님에게 건네는 것은 세 가지예요. **진동벨 메시지**(상태 코드: "준비 완료"·"주문 없음"), 컵의 **라벨**(헤더: "7번 주문은 /orders/7에서 조회"), 그리고 **음료**(본문)예요. 바리스타가 음료만 내밀면(`@ResponseBody`) 벨은 늘 "준비 완료"로 울려요. 벨 메시지와 라벨까지 직접 정하려면 **픽업 쟁반**(`ResponseEntity`)에 셋을 함께 담아 내요.
>
> 문제가 생기면 본사가 정한 **표준 사고 안내 카드**(`ProblemDetail`)를 건네요. 사고 종류(`type`), 종류별 고정 제목(`title`), 벨 메시지(`status`), 이번 건 설명(`detail`), 해당 주문(`instance`) 칸에, 여백 메모(확장 속성)를 더해요. 문장은 **언어별 문구집**(`MessageSource`)에서 골라 영어 손님에게는 영어 카드가 나가요.
>
> **비유와 실제가 다른 점**: 스프링은 예외가 `ErrorResponse`이고 그걸 받을 처리기(`ResponseEntityExceptionHandler`)가 있을 때만 카드를 자동으로 써요. Boot 기본값에는 그 처리기가 없어서 옛 양식 `{"timestamp",…}`이 나가요(7장 함정 1). 그리고 모든 음료를 같은 **포장 상자**(봉투)에 넣으면 상자 스티커와 진동벨이 서로 다른 말을 할 수 있어요(7장 함정 2).

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 응답의 세 조각을 정하는 도구

| 컨트롤러가 하는 일 | 상태 | 헤더 | 언제 |
|---|---|---|---|
| 객체 반환 (`@RestController` = `@ResponseBody`) | 200 | 못 정함 | 늘 200인 조회 |
| + `@ResponseStatus(HttpStatus.NO_CONTENT)` | 고정 | 못 정함 | 상태만 바뀔 때. `void` + 204 |
| `ResponseEntity<T>` 반환 | 실행 중 결정 | `Location`·`ETag`·`Cache-Control` 등 | 201 + `Location`, 있으면 200 없으면 404 |
| `ProblemDetail` 반환 | 본문의 `status` | — | 실패를 값으로 돌려줄 때 |
| `ErrorResponseException` 등 던지기 | 예외에 담김 | 예외에 담김 | 서비스 깊은 곳의 실패(4.3) |

`ResponseEntity`는 `ok(body)`, `created(uri)`, `accepted()`, `noContent()`, `notFound()`, `status(…)`, 비면 404인 `of(Optional)`로 시작해 `.header()`·`.eTag()`·`.cacheControl()`을 붙이고 `.body()`나 `.build()`로 끝내요. `@ResponseStatus`에 `reason`을 주면 `sendError()`로 서블릿 오류 페이지 흐름에 넘어가서, 자바독도 REST API에는 `ResponseEntity`를 권해요.

### 4.2 상태 코드 고르기 — 자주 쓰는 것만

| 코드 | 언제 | Spring Café 예 |
|---|---|---|
| 200 OK | 성공 + 본문 | 메뉴 조회 |
| 201 Created | 생성. **`Location`에 새 주소** | `POST /orders` → `Location: …/orders/7` |
| 202 Accepted | 접수만, 처리는 나중 | 정산 재계산 요청 |
| 204 No Content | 성공, 본문 없음 | 메뉴 삭제 |
| 400 Bad Request | 요청 **형식** 오류 | 깨진 JSON([[06-04_요청_데이터_받기\|06-04]]) |
| 401 · 403 | 인증 없음 · 권한 없음 | [[12-07_보안_예외_처리\|12-07]] |
| 404 Not Found | 대상이 없음 | 없는 주문 번호 |
| 405 Method Not Allowed | 메서드가 틀림. `Allow` 헤더 | `DELETE /menus` |
| 409 Conflict | 현재 **상태와 충돌** | 결제된 주문 취소 |
| 422 Unprocessable Content | 형식은 맞는데 **의미**가 틀림 | 수량 0 (400과의 선택은 [[06-09_요청_검증\|06-09]]) |
| 500 | 서버 잘못. 내부 사정은 숨김 | DB 장애 |

리소스·메서드 설계 전반과 멱등성은 [[06-19_REST_API_설계_실전|06-19]]에서 다뤄요.

### 4.3 RFC 9457 Problem Details — 실패 응답의 표준 모양

| 필드 | 뜻 | 규칙 |
|---|---|---|
| `type` | 문제 **종류**를 가리키는 URI | 없으면 `"about:blank"`(= 상태 코드 그 자체)로 봐요. 설명 문서 주소를 두면 좋아요 |
| `title` | 종류의 짧은 **제목** | 같은 `type`이면 같은 제목(번역만 예외) |
| `status` | HTTP 상태 코드 | 실제 응답 상태와 같아야 해요 |
| `detail` | **이번 건**의 설명 | 사람용. 클라이언트가 파싱하지 않게 |
| `instance` | 이번 발생을 가리키는 URI | 스프링 7.0은 비어 있으면 요청 경로를 넣어요. **7.1부터는 자동으로 안 넣어요**(부트 4.2에서 실행 확인, [[23-02_2단계_REST_API\|23-02]]) |
| 확장 속성 | 그 밖의 필드 | 프로그램이 읽을 값(`orderId`, `currentStatus`)은 여기에 |

RFC 9457(2023)은 RFC 7807(2016)을 대체했고 JSON 모양은 같아요. 스프링에는 세 타입이 있어요.

- **`ProblemDetail`** — 다섯 필드 + `properties` 맵을 담는 **그릇**. `forStatusAndDetail()`로 만들고 `setProperty()`로 확장 속성을 넣어요. `title`이 없으면 상태의 기본 문구(`Not Found`)를 돌려줘요.
- **`ErrorResponse`** — 상태·헤더·`ProblemDetail`·**메시지 코드**를 내놓는 계약. 스프링 MVC가 던지는 예외(`NoResourceFoundException` …)가 **모두** 구현해요.
- **`ErrorResponseException`** — 우리 예외의 부모로 쓰는 기본 구현. `ResponseStatusException`도 이걸 상속해요.

그럼 던진 예외는 누가 `ProblemDetail` 응답으로 바꿀까요?

```mermaid
flowchart LR
    E["ErrorResponse 예외<br>(우리 예외 · MVC 예외)"] --> Q{"ResponseEntityExceptionHandler<br>빈이 있나?"}
    Q -->|"있음"| R["메시지 코드로 type·title·detail 갱신<br>→ application/problem+json"]
    Q -->|"없음 (Boot 기본)"| S["DefaultHandlerExceptionResolver<br>sendError(status)"]
    S --> B["Boot /error<br>{timestamp, status, error, path}"]
    P["컨트롤러·@ExceptionHandler가<br>ProblemDetail 반환"] --> J["그대로 problem+json<br>(메시지 코드 번역 없음)"]
```

1. 예외가 `ErrorResponse`면 상태와 본문 재료는 이미 예외 안에 있어요.
2. `ResponseEntityExceptionHandler`를 상속한 `@ControllerAdvice`가 있으면 메시지 코드로 문구를 고쳐 problem+json으로 써요. Boot는 **`spring.mvc.problemdetails.enabled=true`**일 때 이 처리기를 등록해요(기본값 `false`).
3. 없으면 상태 코드만 서블릿 오류로 넘어가고 Boot `/error`가 옛 형식 본문을 만들어요.
4. `ProblemDetail`을 직접 반환하면 늘 problem+json이지만 메시지 코드 번역은 없어요(6장 오해 2).

여러 처리기의 우선순위와 `@ControllerAdvice` 설계는 [[06-10_예외_처리_전략|06-10]]에서 다뤄요.

### 4.4 메시지 코드로 문구 바꾸기 · 번역하기

`ErrorResponse`는 예외 클래스의 **전체 이름(FQCN)**으로 메시지 코드 세 개를 내놓아요.

| 필드 | 메시지 코드 | 인자 |
|---|---|---|
| `type` | `problemDetail.type.<FQCN>` (6.1+) | — |
| `title` | `problemDetail.title.<FQCN>` | — |
| `detail` | `problemDetail.<FQCN>` (예외에 따라 `.접미사`) | 예외마다 달라요. 405는 `{0}` 요청 메서드, `{1}` 지원 메서드 목록 |

처리기가 `MessageSource`에서 코드를 찾아 **있으면** 덮어써요. 로케일은 요청의 `Accept-Language`예요. MVC 예외의 기본 문구(`No static resource nope.`)는 내부 구조를 드러내서 레퍼런스도 바꾸길 권해요.

### 4.5 성공 응답 — 봉투로 감쌀까, HTTP 그대로 쓸까

| | 봉투 `{"success","data","error"}` | HTTP 그대로 (상태 코드 + 자원 + `ProblemDetail`) |
|---|---|---|
| 클라이언트 | 모든 응답을 한 모양으로 파싱 | 상태 코드로 분기, 성공 본문은 자원 그대로 |
| 상태 표현 | 상태 코드와 `success`가 **이중** → 어긋날 위험 | 한 곳뿐 |
| 인프라·표준 | 모니터링·캐시·재시도가 봉투 안을 몰라요(200 통일은 최악). 사내 규약 | 그대로 이해해요. RFC 9457·OpenAPI로 표현 |

이 장의 권장은 **HTTP 그대로**예요. 단, **목록**은 맨 배열 대신 객체(`{"content":[…], "page":{…}}`)로 내요. '목록이라는 자원'의 모양이라 나중에 페이지 정보를 더해도 클라이언트가 깨지지 않아요. 봉투가 꼭 필요하면 상태 코드는 진짜로 두고 `ProblemDetail`·문자열은 감싸지 않아요(함정 2).

---

## 5. 🟡 코드로 보기

> Boot 4.1.1(JDK 21, `spring-boot-starter-webmvc`) 앱 하나에 띄워 `curl -i`로 받은 **실제 응답**이에요(`Date` 같은 헤더는 줄였어요). 패키지는 `cafe`이고 `package`·`import`는 생략했어요.

### 5.1 최소 예제 — 201 + Location, 404, 204

```java
record Menu(Long id, String name, int price) {}
record MenuCreateRequest(String name, int price) {}

@RestController
@RequestMapping("/menus")
class MenuController {
    private final Map<Long, Menu> menus = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    @PostMapping
    ResponseEntity<Menu> create(@RequestBody MenuCreateRequest request) {
        Menu menu = new Menu(sequence.incrementAndGet(), request.name(), request.price());
        menus.put(menu.id(), menu);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()   // ① 지금 요청 주소 + /{id}
                .path("/{id}").buildAndExpand(menu.id()).toUri();
        return ResponseEntity.created(location).body(menu);                 // ② 201 + Location + 본문
    }

    @GetMapping("/{id}")
    ResponseEntity<Menu> find(@PathVariable long id) {
        return ResponseEntity.of(Optional.ofNullable(menus.get(id)));      // ③ 있으면 200, 없으면 404
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)                                   // ④ 고정 상태
    void delete(@PathVariable long id) {
        menus.remove(id);
    }
}
```

```text
POST   /menus {"name":"아메리카노","price":4500}
       → 201  Location: http://localhost:37637/menus/1
              {"id":1,"name":"아메리카노","price":4500}
GET    /menus/1 → 200 {"id":1,"name":"아메리카노","price":4500}
GET    /menus/9 → 404 (Content-Length: 0)
DELETE /menus/1 → 204
```

① 요청의 스킴·호스트·포트·경로에서 시작해서 `Location`이 절대 URI가 됐어요.
② 생성 응답의 정석이에요. 클라이언트는 `Location`으로 바로 조회해요.
③ `Optional`이 비면 **본문 없는 404**예요. 이유까지 알리려면 5.2처럼 예외를 던져요.
④ `void`에 고정 상태라 204로 끝나요. `POST`에 `@ResponseStatus(HttpStatus.CREATED)`를 붙여도 201은 나왔지만(실행 확인) `Location`은 넣을 수 없어요.

### 5.2 실무 예제 — 주문 오류를 ProblemDetail로

```java
class OrderNotFoundException extends ErrorResponseException {
    OrderNotFoundException(long orderId) {
        super(HttpStatus.NOT_FOUND, problem(orderId), null,
              null, new Object[] {orderId});                                  // ① detail 코드 · 인자
    }

    private static ProblemDetail problem(long orderId) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "Order " + orderId + " not found");
        problem.setType(URI.create("https://api.springcafe.example/problems/order-not-found"));  // ② 종류
        problem.setProperty("orderId", orderId);                              // ③ 확장 속성
        return problem;
    }
}
// OrderNotCancelableException(409)도 같은 모양: type …/order-not-cancelable, 확장 속성 orderId·currentStatus

@RestController
@RequestMapping("/orders")
class OrderController {
    // orders: 1번 ORDERED, 2번 PAID 주문 / cancel(): ORDERED가 아니면 OrderNotCancelableException (생략)
    @GetMapping("/{id}")
    OrderResponse find(@PathVariable long id) {
        OrderResponse order = orders.get(id);
        if (order == null) throw new OrderNotFoundException(id);              // ④ 던지기만
        return order;
    }
}
```

```properties
# application.properties
# ⑤ MVC 예외와 ErrorResponse 예외를 ProblemDetail로
spring.mvc.problemdetails.enabled=true
# ⑥ 7장 함정 3
spring.messages.fallback-to-system-locale=false

# messages.properties (기본 = 한국어)
problemDetail.title.cafe.OrderNotFoundException=주문 없음
problemDetail.cafe.OrderNotFoundException=주문 {0}번을 찾을 수 없어요.
problemDetail.title.cafe.OrderNotCancelableException=취소할 수 없는 주문
problemDetail.cafe.OrderNotCancelableException=주문 {0}번은 {1} 상태라 취소할 수 없어요.

# messages_en.properties
problemDetail.title.cafe.OrderNotFoundException=Order Not Found
problemDetail.cafe.OrderNotFoundException=Order #{0} does not exist.
```

```text
GET /orders/9 (Accept-Language: ko) → 404 Content-Type: application/problem+json
  {"detail":"주문 9번을 찾을 수 없어요.","instance":"/orders/9","status":404,"title":"주문 없음",
   "type":"https://api.springcafe.example/problems/order-not-found","orderId":9}
GET /orders/9 (Accept-Language: en) → 404
  {"detail":"Order #9 does not exist.","instance":"/orders/9","status":404,"title":"Order Not Found", … ,"orderId":9}
POST /orders/2/cancel (ko) → 409
  {"detail":"주문 2번은 PAID 상태라 취소할 수 없어요.","instance":"/orders/2/cancel","status":409,
   "title":"취소할 수 없는 주문","type":"…/order-not-cancelable","orderId":2,"currentStatus":"PAID"}
```

① 마지막 두 인자는 detail 메시지 코드(`null`이면 기본 `problemDetail.<FQCN>`)와 `{0}`에 들어갈 인자예요. 숫자 인자는 함정 4를 보세요.
② `type`이 문제 종류의 식별자예요. 앱은 이 URI로 분기하고, 개발자는 이 주소의 문서를 읽어요.
③ `properties` 맵은 Jackson 믹스인 덕분에 **최상위 필드**로 펼쳐져요. 표준 필드(알파벳순) 뒤에 붙었어요.
④ 컨트롤러는 던지기만 해요. 상태·본문은 예외가 들고 있고, ⑤가 등록한 처리기가 응답을 써요.
⑤ 끄면 어떻게 되는지는 5.3에서 봐요. 메시지 파일만 없으면 생성자의 `"Order 9 not found"`와 `"title":"Not Found"`가 나갔어요.
⑥ 한국어를 기본 파일에 둘 때 필요해요(함정 3). 영어 키가 없는 409는 `en` 요청에도 한국어였어요.

### 5.3 problemdetails를 켜고 끌 때 — 404 · 405

메시지 파일 없이 프로퍼티만 바꿨어요. `/nope`은 없는 주소, `/menus`는 GET·POST만 있어요.

```text
# spring.mvc.problemdetails.enabled=false (기본)
GET /nope     → 404 application/json  {"timestamp":"…","status":404,"error":"Not Found","path":"/nope"}
DELETE /menus → 405 Allow: POST, GET  {"timestamp":"…","status":405,"error":"Method Not Allowed","path":"/menus"}
GET /orders/9 → 404 application/json  {"timestamp":"…","status":404,"error":"Not Found","path":"/orders/9"}

# =true
GET /nope     → 404 application/problem+json
                {"detail":"No static resource nope.","instance":"/nope","status":404,"title":"Not Found"}
DELETE /menus → 405 Allow: POST, GET  application/problem+json
                {"detail":"Method 'DELETE' is not supported.","instance":"/menus","status":405,"title":"Method Not Allowed"}
GET /orders/9 → 404 application/problem+json (5.2와 같은 모양)
```

끄면 이유가 사라져요(Boot `/error`는 기본으로 메시지를 숨겨요). 켜면 표준 모양에 이유가 담기고 `Allow` 헤더는 그대로예요(순서는 실행마다 달랐어요). 내부가 드러나는 기본 문구는 4.4의 코드로 바꿔요.

```properties
problemDetail.org.springframework.web.servlet.resource.NoResourceFoundException=요청한 주소를 찾을 수 없어요.
problemDetail.org.springframework.web.HttpRequestMethodNotSupportedException=이 주소는 {0} 요청을 받지 않아요. 가능한 메서드: {1}
```

```text
GET /nope     → 404 {"detail":"요청한 주소를 찾을 수 없어요.","instance":"/nope","status":404,"title":"Not Found"}
DELETE /menus → 405 {"detail":"이 주소는 DELETE 요청을 받지 않아요. 가능한 메서드: [GET, POST]", … }
```

켜도 그대로인 것이 둘 있었어요. `@ResponseStatus(CONFLICT)`를 붙인 예외는 409, 아무도 처리하지 않은 `IllegalStateException`은 500으로 둘 다 `{"timestamp",…}`였어요(6장 오해 1).

### 5.4 페이징 응답 — 세 가지 모양

Spring Data의 `Page`를 그대로 반환하면 어떻게 될까요? `spring-boot-data-commons`를 추가하고 메뉴 3개를 `size=2`로 잘랐어요(`page()` 도우미는 생략).

```java
record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {
    static <T> PageResponse<T> from(Page<T> p) {
        return new PageResponse<>(p.getContent(), p.getNumber(), p.getSize(), p.getTotalElements(), p.getTotalPages());
    }
}

@GetMapping("/raw")   Page<Menu> raw(Pageable pageable)          { return page(pageable); }                    // ①
@GetMapping("/model") PagedModel<Menu> model(Pageable pageable)  { return new PagedModel<>(page(pageable)); }  // ②
@GetMapping("/own")   PageResponse<Menu> own(Pageable pageable)  { return PageResponse.from(page(pageable)); } // ③
```

```text
GET /paged/raw?size=2   → {"content":[…],"empty":false,"first":true,"last":false,"number":0,"numberOfElements":2,
                           "pageable":{…},"size":2,"sort":{…},"totalElements":3,"totalPages":2}
  WARN … Serializing PageImpl instances as-is is not supported, meaning that there is no guarantee about the stability of the resulting JSON structure!
GET /paged/model?size=2 → {"content":[…],"page":{"size":2,"number":0,"totalElements":3,"totalPages":2}}
GET /paged/own?size=2   → {"content":[…],"page":0,"size":2,"totalElements":3,"totalPages":2}
```

① `PageImpl`의 속성이 다 나가고, 모양이 안정적이지 않다는 경고가 찍혀요. ② Spring Data가 안정된 모양으로 약속하는 DTO, ③ 우리 규약대로 정한 모양이에요. ②·③ 중 하나를 팀 규약으로 정해요. 직렬화 모드 설정(`spring.data.web.pageable.serialization-mode`)과 키셋 페이징은 [[10-03_페이징과_정렬|10-03]]에서 다뤄요.

> [!example] 🧪 직접 해보기
> 1. 5.2 앱을 `--spring.mvc.problemdetails.enabled=false`로 띄우고 `GET /orders/9`를 보내 보세요(함정 1).
> 2. 주문 번호 `1004`로 조회해 `detail`을 보세요(함정 4).

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`spring.mvc.problemdetails.enabled=true`면 모든 오류가 ProblemDetail이 된다"
> **왜 그렇게 생각하기 쉬울까?** 이름이 'Problem Details를 켠다'로 읽히니까요.
> ✅ **사실**: Boot가 등록하는 것은 `ResponseEntityExceptionHandler`를 상속한 빈 `@ControllerAdvice` 하나이고, 그 `@ExceptionHandler` 목록은 스프링 MVC 예외와 `ErrorResponseException`뿐이에요. 그래서 5.3의 `@ResponseStatus` 예외와 처리되지 않은 예외는 옛 형식이었어요. 우리 예외는 `ErrorResponseException`을 상속하고, 나머지는 [[06-10_예외_처리_전략|06-10]]의 전역 처리기가 맡아요. 7.1에는 이 빈틈을 메우는 옵션이 생겨요(9장).

> [!failure] ❌ 오해 2: "`problemDetail.*` 코드를 메시지 파일에 넣으면 어디서 만든 ProblemDetail이든 번역된다"
> **왜 그렇게 생각하기 쉬울까?** 코드 규칙이 예외 클래스 이름만으로 정해지니 자동일 것 같아서요.
> ✅ **사실**: MVC에서 코드를 푸는 `ErrorResponse#updateAndGetBody(MessageSource, Locale)`를 부르는 곳은 `ResponseEntityExceptionHandler`와 `ErrorResponse.Builder#build(MessageSource, Locale)`뿐이에요. 컨트롤러의 `@ExceptionHandler`에서 `return ex.getBody();`로 돌려주니 `"detail":"Order 9 not found","title":"Not Found"`였고, `return ex.updateAndGetBody(messageSource, locale);`로 바꾸자 `"주문 9번을 찾을 수 없어요."`가 나왔어요.

> [!failure] ❌ 오해 3: "`title`에 이번 오류의 자세한 내용을 넣으면 된다"
> **왜 그렇게 생각하기 쉬울까?** 화면에 제목처럼 크게 보여 주니까요.
> ✅ **사실**: RFC 9457의 `title`은 **종류(`type`)의 요약**이라 같은 종류면 같아야 해요(번역 제외). 이번 건의 설명은 `detail`이고, 이것도 사람용이라 파싱하지 말라고 해요. 앱이 분기할 값은 5.2의 `orderId`·`currentStatus`처럼 확장 속성에, 종류 구분은 `type` URI에 둬요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: `ErrorResponseException`을 던졌는데 `{"timestamp",…}`이 나간다
> **증상**: 5.2 예외를 던졌는데 응답이 `{"timestamp":"…","status":404,"error":"Not Found","path":"/orders/9"}`예요. `type`도 `orderId`도 없어요.
> **원인**: Boot 기본값(`false`)에는 `ResponseEntityExceptionHandler`가 없어요. `DefaultHandlerExceptionResolver`가 `sendError(404, detail)`만 하고 `/error`가 본문을 새로 만들어요. 로그엔 `Resolved [cafe.OrderNotFoundException: 404 NOT_FOUND, …]` WARN만 남아요.
> **해결**: 프로퍼티를 켜거나, `ResponseEntityExceptionHandler`를 상속한 `@ControllerAdvice`를 직접 만들어요. 직접 만들면 Boot의 처리기는 `@ConditionalOnMissingBean`으로 물러나요.

> [!warning] ⚠️ 함정 2: 전역 봉투가 오류 응답과 문자열 응답을 망친다
> **증상**: 모든 응답을 `ResponseBodyAdvice`로 `ApiResponse(true, body, null)`에 담았더니 (가) 404가 `{"success":true,"data":{"detail":"주문 9번을…",…}}`, (나) 빈 `Optional`의 404가 `{"success":true,"data":null,"error":null}`, (다) `String` 반환 API가 `ClassCastException: class cafe.ApiResponse cannot be cast to class java.lang.String`으로 500이었어요.
> **원인**: 범위 없는 어드바이스는 `@ControllerAdvice` 처리기가 반환한 `ProblemDetail`까지 상태 코드를 모른 채 감싸요. 문자열은 `StringHttpMessageConverter`를 **먼저** 고른 뒤 본문이 바뀌어 타입이 어긋나요(8장 🔬 1).
> **해결**: 봉투를 안 쓰는 게 가장 깔끔해요. 써야 하면 `supports()`에서 `ProblemDetail`·`ResponseEntity`·`StringHttpMessageConverter`를 빼고, `basePackages`로 범위를 좁히고, 상태 코드는 진짜로 둬요.

> [!warning] ⚠️ 함정 3: 한국어로 요청했는데 영어 문구가 나간다
> **증상**: `messages.properties`(한국어)와 `messages_en.properties`만 두었더니 `Accept-Language: ko` 요청에 `"Order #9 does not exist."`가 나갔어요.
> **원인**: `messages_ko`가 없으면 Boot 기본값 `spring.messages.fallback-to-system-locale=true` 때문에 **서버 JVM 로케일**(이 서버는 `en_US`)의 `messages_en`으로 가요.
> **해결**: 이 값을 `false`로 두거나 `messages_ko.properties`를 만들어요. 원리는 [[03-08_국제화_MessageSource|03-08]]에 있어요.

> [!warning] ⚠️ 함정 4: 주문 1004번이 "1,004번"이 된다
> **증상**: `{0}`에 `long 1004`를 넘겼더니 `"Order #1,004 does not exist."`였어요.
> **원인**: 메시지 인자는 `java.text.MessageFormat`이 끼워 넣고, 숫자에는 천 단위 구분 기호를 붙여요.
> **해결**: 식별자는 `String.valueOf(orderId)`로 넘기거나 `{0,number,#}`를 써요.

**베스트 프랙티스**

- **생성은 201 + `Location`, 삭제는 204, 실패는 4xx·5xx** — 봉투 안 `success`로 상태 코드를 대신하지 않아요.
- **실패 본문은 `ProblemDetail` 하나로** — 프로퍼티를 켜고, 우리 예외는 `ErrorResponseException`을 상속하고, `type` URI 목록을 API 문서에 실어요([[06-20_API_문서화|06-20]]).
- **기본 문구는 메시지 코드로 덮기** — 스프링 내부를 드러내지 않고, 500의 `detail`에는 예외 메시지를 넣지 않아요.
- **공통 필드는 인터셉터로** — `WebMvcConfigurer#addErrorResponseInterceptors()`(6.2+)에 넣은 `ErrorResponse.Interceptor`가 Boot 처리기의 404·405에도 `timestamp`를 붙였어요. 추적 ID를 넣기 좋아요.
- **프록시 뒤라면** `server.forward-headers-strategy`로 `Location`의 호스트를 바로잡아요.

---

## 8. 🔴 깊이 파기 — 내부 구현

반환값과 예외가 응답이 되는 길을 **Framework 7.0.9 · Boot 4.1.1 소스**로 따라가요. 반환값 처리기 전체 구조는 [[06-05_ArgumentResolver와_ReturnValueHandler|06-05]]에서 다뤄요.

> [!info]- 🔬 소스 코드로 확인 1 — 반환값이 응답이 되는 길 (펼치기)
> - `HttpEntityMethodProcessor#supportsReturnType()`은 `HttpEntity`(단 `RequestEntity` 제외) **또는 `ErrorResponse`·`ProblemDetail`** 타입을 받아요. `ProblemDetail`이면 `ResponseEntity.of(detail).build()`로 바꿔 `status`를 응답 상태로 써요.
> - `handleReturnValue()`: 본문이 `ProblemDetail`이면 `instance`가 `null`일 때 `URI.create(…getRequestURI())`로 채우고, `ResponseEntity` 상태와 `detail.getStatus()`가 다르면 `logger.warn(…)`(문제 1), 끝으로 `invokeErrorResponseInterceptors(detail, …)`를 불러요.
> - `@ResponseStatus` 메서드는 `ServletInvocableHandlerMethod#setResponseStatus()`가 메서드 실행 **직후** 상태를 정하고, `reason`이 있으면 `response.sendError(status, reason)`이에요. 예외 클래스의 `@ResponseStatus`는 `ResponseStatusExceptionResolver#applyStatusAndReason()`이 역시 `sendError()`로 처리해요(5.3에서 옛 형식이 나온 이유).
> - `AbstractMessageConverterMethodProcessor#writeWithMessageConverters()`: `Accept`와 맞는 타입이 없고 값이 `ProblemDetail`이면 `PROBLEM_MEDIA_TYPES`로 다시 골라요("For ProblemDetail, fall back on RFC 9457 format"). 컨버터를 고른 **다음** `getAdvice().beforeBodyWrite(…)`로 본문을 바꾸고 `converter.write(body, …)`를 불러요(함정 2-다).
> - JSON 모양: `JacksonJsonHttpMessageConverter`(Jackson 3) 생성자가 `addMixIn(ProblemDetail.class, ProblemDetailJacksonMixin.class)`를 해요. 믹스인의 `@JsonInclude(NON_EMPTY)`로 `null`인 `type`이 빠지고, `getProperties()`의 `@JsonAnyGetter`로 확장 속성이 최상위에 펼쳐지고, `@JsonAnySetter`로 역직렬화 때 모르는 필드가 맵에 들어가요(클라이언트 쪽은 [[07-02_RestClient|07-02]]). `getMediaTypesForProblemDetail()`이 `application/problem+json`을 내놓아요.
>
> 📁 `spring-webmvc/.../mvc/method/annotation/HttpEntityMethodProcessor.java`, `.../AbstractMessageConverterMethodProcessor.java`, `.../ServletInvocableHandlerMethod.java` / `spring-web/.../http/converter/json/ProblemDetailJacksonMixin.java`, `.../JacksonJsonHttpMessageConverter.java`

> [!info]- 🔬 소스 코드로 확인 2 — 예외가 ProblemDetail이 되는 길 (펼치기)
> 1. **Boot**: `WebMvcAutoConfiguration.ProblemDetailsErrorHandlingConfiguration`(`@ConditionalOnBooleanProperty("spring.mvc.problemdetails.enabled")`)이 `@ConditionalOnMissingBean(ResponseEntityExceptionHandler.class)` + `@Order(0)`으로 등록하는 클래스는 본문이 비어 있어요: `@ControllerAdvice class ProblemDetailsExceptionHandler extends ResponseEntityExceptionHandler { }`.
> 2. `ResponseEntityExceptionHandler#handleException()`은 `@ExceptionHandler({HttpRequestMethodNotSupportedException.class, …, ErrorResponseException.class, …})` 목록을 `instanceof`로 갈라요. 예: `handleErrorResponseException()` → `handleExceptionInternal(ex, null, headers, status, request)`.
> 3. `handleExceptionInternal()`: 응답이 이미 커밋됐으면 `null`, `body == null && ex instanceof ErrorResponse`면 `errorResponse.updateAndGetBody(this.messageSource, LocaleContextHolder.getLocale())`, 끝으로 `createResponseEntity()`. 이 `ResponseEntity`가 다시 🔬 1의 `HttpEntityMethodProcessor`를 지나요.
> 4. `ErrorResponse#updateAndGetBody()`는 `type` → `detail`(인자 포함) → `title` 순으로 `messageSource.getMessage(code, args, null, locale)`를 불러 `null`이 아닌 값만 덮어써요(`MessageSource`는 `MessageSourceAware`로 받음).
> 5. **꺼져 있으면**: `DefaultHandlerExceptionResolver#handleErrorResponse()`가 헤더를 복사하고 `response.sendError(status, detail)`. 이후 Boot `BasicErrorController`가 `/error`에서 본문을 만들어요.
>
> 📁 `spring-boot-webmvc/.../autoconfigure/WebMvcAutoConfiguration.java`, `.../ProblemDetailsExceptionHandler.java` / `spring-webmvc/.../ResponseEntityExceptionHandler.java`, `.../DefaultHandlerExceptionResolver.java` / `spring-web/.../web/ErrorResponse.java`

> [!info]- 🔬 설계 의도 — 왜 '예외가 자기 응답을 안다'일까 (펼치기)
> - **`ErrorResponse` 계약**: 예외가 상태·헤더·본문·메시지 코드를 스스로 내놓아서, 처리기 **하나**가 수십 종의 예외를 같은 방식으로 다뤄요.
> - **코드 규칙 = 클래스 이름**: 코드 수정 없이 메시지 파일만으로 문구·번역·`type`을 덮어써요.
> - **opt-in**: 켜면 기존 클라이언트가 보던 오류 본문이 바뀌어서 Boot 기본값은 `false`예요. 새 프로젝트는 처음부터 켜는 편이 싸요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | Spring 3.0 ~ 3.2 | `@ResponseStatus`, `ResponseEntity`(3.0.2), `ServletUriComponentsBuilder`(3.1), `ResponseEntityExceptionHandler`(3.2) | 상태·헤더 제어, MVC 예외 공통 처리 |
> | Spring 4.1 | `ResponseEntity.ok()`·`created()` 빌더, `ResponseBodyAdvice` | 지금의 빌더 API, 봉투 도구 |
> | Spring 5.0 | `ResponseStatusException` | 애노테이션 없이 상태를 담아 던지기 |
> | **Spring 6.0 · Boot 3.0** | `ProblemDetail`·`ErrorResponse`·`ErrorResponseException`(RFC 7807), 모든 MVC 예외가 `ErrorResponse` · `spring.mvc.problemdetails.enabled`(기본 `false`) | 표준 오류 본문 |
> | Spring 6.1 · 6.2 | `type` 메시지 코드, `NoResourceFoundException`으로 404 일관 처리 · `ErrorResponse.Interceptor`, 자바독 표기 RFC 9457 | 커스터마이즈, 공통 필드 |
> | **Spring 7.0 · Boot 4.0** | `HttpStatus.UNPROCESSABLE_CONTENT`·`CONTENT_TOO_LARGE`(RFC 9110 이름, 옛 이름 deprecated), `ResponseEntity.unprocessableContent()` · 처리기가 `spring-boot-webmvc` 모듈로 | 표준 용어, 모듈화 |
> | Spring 7.1 (예정, RC2 대조) | `instance` **자동 설정 중단** · `WebMvcConfigurer#configureProblemDetails()`에서 `renderUnhandledExceptions(true)`로 처리 안 된 예외도 problem+json(500은 메시지 숨김), 브라우저용 `ErrorResponseViewResolver` | 오해 1의 빈틈을 프레임워크가 메움 |
>
> 7.1 릴리스 노트는 요청 경로가 RFC의 '발생 식별 URI'에 맞지 않는다("A plain request path doesn't meet that definition")는 이유로 `instance` 자동 설정을 껐어요. 필요하면 직접 넣거나 `ErrorResponse.Interceptor`로 채워요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 고정 상태는 `@ResponseStatus`, 실행 중에 정하면 `ResponseEntity`(201은 `created(uri)`로 `Location`까지).
> - 실패 본문은 RFC 9457: `type`(종류) · `title`(종류 제목) · `status` · `detail`(이번 건) · `instance` + 확장 속성.
> - 우리 예외는 `ErrorResponseException` 상속 + `spring.mvc.problemdetails.enabled=true` → MVC 예외까지 problem+json. `@ResponseStatus` 예외·처리 안 된 예외는 빠져요(7.0).
> - 문구·번역은 `problemDetail.title.<FQCN>`·`problemDetail.<FQCN>` — `ResponseEntityExceptionHandler`를 거칠 때만.
> - 봉투보다 HTTP 그대로, 목록은 객체로, `Page`는 그대로 내보내지 않기.
> - 🔑 **한 문장 암기**: "**상태는 상태 코드가, 실패는 ProblemDetail이, 문장은 메시지 파일이 말한다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[01-09_HTTP_핵심|01-09 HTTP 상태 코드]], [[06-06_HttpMessageConverter|06-06 메시지 컨버터]], [[06-07_JSON과_Jackson_3|06-07 Jackson 3]], [[03-08_국제화_MessageSource|03-08 MessageSource]]
- 이 장을 기반으로 하는 개념: [[06-09_요청_검증|06-09 검증 오류 응답]] → [[06-10_예외_처리_전략|06-10 예외 처리]] → [[06-19_REST_API_설계_실전|06-19 REST 설계]] · [[10-03_페이징과_정렬|10-03 페이징]] · [[12-07_보안_예외_처리|12-07 보안 오류]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** `GET /orders/1/mismatch`의 상태 줄, 본문, 로그는?

```java
@GetMapping("/{id}/mismatch")
ResponseEntity<ProblemDetail> mismatch(@PathVariable long id) {
    return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ProblemDetail.forStatus(HttpStatus.NOT_FOUND));
}
```

> [!success]- 정답과 해설
> 상태 줄은 **400**, 본문은 `{"instance":"/orders/1/mismatch","status":404,"title":"Not Found"}`예요. 응답 상태는 `ResponseEntity`가 정하고 본문의 `status`는 고쳐지지 않아요. 로그에는 `HttpEntityMethodProcessor`의 WARN `… but its status doesn't match the ProblemDetail status: 404`가 남아요(실행 확인). 상태를 한 곳에서만 정하려면 `ResponseEntity.of(problem).build()`나 `ProblemDetail` 자체를 반환해요.

**문제 2. (버그 찾기)** `spring.mvc.problemdetails.enabled=true`인데 환불 API만 `{"timestamp":"…","status":409,"error":"Conflict","path":"/orders/2/refund"}`를 내요. 원인과 고치는 법은?

```java
@ResponseStatus(value = HttpStatus.CONFLICT, reason = "이미 결제된 주문이에요")
class AlreadyPaidException extends RuntimeException {}
```

> [!success]- 정답과 해설
> 이 예외는 `ErrorResponse`가 아니라서 Boot의 처리기가 받지 않아요. `ResponseStatusExceptionResolver`가 `sendError(409, reason)`을 하고 Boot `/error`가 옛 형식을 만들어요(사유도 숨겨요). `ErrorResponseException`을 상속하도록 바꾸거나(`super(HttpStatus.CONFLICT)` + `problemDetail.cafe.AlreadyPaidException` 메시지), 그 자리에서 `throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 결제된 주문이에요")`로 던져요. 후자는 `{"detail":"이미 결제된 주문이에요",…,"status":409,"title":"Conflict"}`였어요(실행 확인).

**문제 3. (설계 선택)** 각각 어떻게 응답할까요?
- (A) 쿠폰 발급 `POST /members/7/coupons`
- (B) 장바구니 비우기 `DELETE /carts/7/items`
- (C) "모든 응답을 200 + `{"success","data","error"}`로 통일하자"는 제안

> [!success]- 정답과 해설
> **(A) 201 + `Location: …/members/7/coupons/{couponId}` + 발급된 쿠폰** — 선착순 마감이면 409 + `ProblemDetail`이에요.
> **(B) 204, 본문 없음** — 이미 비어 있어도 같은 결과예요(멱등성은 [[06-19_REST_API_설계_실전|06-19]]).
> **(C) 반대** — 200 통일은 모니터링·캐시·재시도를 속여요. 파싱 편의가 목적이면 실패 본문을 `ProblemDetail` 하나로 통일하는 것으로 충분해요. 꼭 써야 하면 상태 코드는 진짜로 두고 `ProblemDetail`은 감싸지 않아요(함정 2).

---

## 12. 🎤 면접 질문

> [!question]- Q. `@ResponseBody`, `@ResponseStatus`, `ResponseEntity`는 어떻게 다른가요?
> `@ResponseBody`는 반환 객체를 본문으로 쓰고 상태는 200입니다. `@ResponseStatus`는 상태를 고정하고, `ResponseEntity`는 상태·헤더·본문을 실행 중에 정합니다. `Location` 헤더가 필요하거나 상태가 조건에 따라 바뀌면 `ResponseEntity`를 씁니다.
>
> ↳ **꼬리 질문**: 201 응답에는 무엇을 담나요? → 새 자원 주소를 담은 `Location` 헤더와 만든 자원입니다. `ServletUriComponentsBuilder`로 URI를 만들고, 프록시 뒤라면 `server.forward-headers-strategy`로 호스트를 바로잡습니다.

> [!question]- Q. RFC 9457 Problem Details를 설명해 주세요.
> HTTP API 오류 본문의 표준입니다. `type`(종류 URI, 없으면 about:blank), `title`(종류의 요약), `status`, `detail`(이번 건 설명), `instance`(발생 식별 URI)와 확장 속성을 정하고, 미디어 타입은 `application/problem+json`입니다. 클라이언트는 `type`과 확장 속성으로 분기하고 `detail`은 파싱하지 않습니다.
>
> ↳ **꼬리 질문**: `title`과 `detail`의 차이는? → `title`은 같은 `type`이면 같은 고정 제목, `detail`은 이번 건의 설명입니다.

> [!question]- Q. 스프링 부트에서 오류 응답을 ProblemDetail로 통일하려면?
> `spring.mvc.problemdetails.enabled=true`로 `ResponseEntityExceptionHandler` 기반 처리기를 켜면 MVC 예외와 `ErrorResponseException`이 problem+json이 됩니다. 업무 예외는 `ErrorResponseException`을 상속하고, 문구·번역은 `problemDetail.<FQCN>` 메시지 코드로 바꿉니다.
>
> ↳ **꼬리 질문**: `@ResponseStatus`를 붙인 예외는? → `ErrorResponse`가 아니라 Boot `/error`의 기본 형식이 나갑니다(7.0 기준).

> [!question]- Q. 공통 응답 래퍼(봉투)를 어떻게 생각하나요?
> 파싱은 쉽지만 상태가 상태 코드와 `success` 두 곳에 있어 어긋날 수 있고, 200으로 통일하면 모니터링·캐시·재시도가 실패를 모릅니다. 저는 상태 코드 + 자원 + `ProblemDetail`을 쓰고 목록만 객체로 감쌉니다.
>
> ↳ **꼬리 질문**: `ResponseBodyAdvice`로 `String` 반환값을 감싸면? → 컨버터가 `StringHttpMessageConverter`로 먼저 정해진 뒤 본문이 바뀌어 `ClassCastException`이 납니다.

---

## ✅ 셀프 체크

- [ ] `@ResponseStatus`·`ResponseEntity`로 201 + `Location`, 404, 204 응답을 만들 수 있다
- [ ] 상황에 맞는 상태 코드(200~500)를 고르고 이유를 말할 수 있다
- [ ] Problem Details의 다섯 필드와 확장 속성을 설명하고 `ErrorResponseException` 하위 예외로 만들 수 있다
- [ ] problemdetails를 켜고 끌 때의 404·405 차이와, 메시지 코드가 번역되는 조건을 설명할 수 있다
- [ ] 봉투와 HTTP 그대로의 트레이드오프를 말하고 목록·페이징 응답 모양을 정할 수 있다

## 📚 참고 자료

- [Spring Framework Reference — Error Responses](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-ann-rest-exceptions.html), [ResponseEntity](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-methods/responseentity.html) — 확인 2026-11-05
- [Spring Boot Reference — Servlet Web: Error Handling](https://docs.spring.io/spring-boot/reference/web/servlet.html#web.servlet.spring-mvc.error-handling) — 확인 2026-11-05
- [RFC 9457 — Problem Details for HTTP APIs](https://www.rfc-editor.org/rfc/rfc9457), [RFC 9110 — HTTP Semantics](https://www.rfc-editor.org/rfc/rfc9110) — 확인 2026-11-05
- [Spring Framework 7.1 Release Notes](https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.1-Release-Notes)(프리뷰) — 확인 2026-11-05
- 소스 대조: `spring-framework` v7.0.9 — `ProblemDetail`·`ProblemDetailJacksonMixin`·`JacksonJsonHttpMessageConverter`, `ErrorResponse`·`ErrorResponseException`·`ResponseStatusException`, `ResponseEntity`·`HttpStatus`·`@ResponseStatus`, `HttpEntityMethodProcessor`·`AbstractMessageConverterMethodProcessor`·`ServletInvocableHandlerMethod`, `ResponseEntityExceptionHandler`·`DefaultHandlerExceptionResolver`·`ResponseStatusExceptionResolver`, 각 타입의 `@since` / v7.1.0-RC2 `ProblemDetailsConfigurer` / `spring-boot` v4.1.1 — `WebMvcAutoConfiguration`·`ProblemDetailsExceptionHandler`·`MessageSourceProperties`·`DataWebProperties`
- 실행 확인: 5장 전 요청, ProblemDetail 기본·확장·ko/en 번역, problemdetails 켬/끔 404·405·409·500, 페이징 세 모양, 오해 1·2, 함정 1~4, 인터셉터, 문제 1·2 (Boot 4.1.1 · JDK 21)

---

⬅️ 이전: [[06-07_JSON과_Jackson_3|06-07 JSON 다루기]] · 🗺 [[06-00_Spring_MVC_개요|파트 지도]] · ➡️ 다음: [[06-09_요청_검증|06-09 요청 검증]]
