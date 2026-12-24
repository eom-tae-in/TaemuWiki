---
id: "23-02"
title: "2단계: 메뉴 · 주문 REST API (Boot + MVC)"
part: "23 ☕ 실전 프로젝트 — Spring Café 키우기"
track: "실전"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-12-23
versions: "Spring Boot 4.2.1 · Spring Framework 7.1.1 · springdoc 3.3.0 · Gradle 8.14.3 · JDK 21.0.13"
tags: [spring, spring/project]
---

# 23-02. 2단계: 메뉴 · 주문 REST API (Boot + MVC)

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 이 단계에서 무엇을 만들고, 어떤 개념을 복습할까?
>
> 이 장을 마치면,
> - 1단계의 순수 스프링 코드를 **스프링 부트로 옮기고**, 부트가 어떤 줄을 지워 주는지 짚을 수 있어요
> - 메뉴와 주문을 **HTTP로** 보고, 등록하고, 주문할 수 있어요
> - 없는 회원, 겹친 메뉴, 틀린 입력에 **모두 같은 모양의 오류**를 돌려줄 수 있어요
> - 설정 값의 오타를 **켜지는 순간에** 잡을 수 있어요
> - 코드와 어긋나지 않는 API 문서를 만들 수 있어요
>
> ⏱ 약 60분 · 난이도 🟡 실무 · 선수 지식: [[23-01_1단계_순수_Java에서_스프링으로|23-01 1단계]], [[06-08_응답_만들기와_ProblemDetail|06-08 ProblemDetail]], [[06-09_요청_검증|06-09 요청 검증]], [[05-08_ConfigurationProperties|05-08 설정 묶음]] · 📌 기준 Boot 4.2.1 (확인 2026-12-23)

> **한 줄 요약**: 1단계의 주문 규칙은 그대로 두고 **입구만** 새로 달아요. 컨트롤러는 HTTP를 우리 말로 바꾸고, 예외 처리기는 우리 말을 HTTP로 바꿔요. 그 사이의 서비스는 웹이 생긴 줄도 몰라요.

🗺 **지금 어디쯤?** `실전` › `23 Spring Café 키우기` › **2단계** — 1단계에서 컨테이너가 조립하는 카페를 만들었어요. 이번엔 손님이 밖에서 주문할 수 있게 문을 열어요. 다음 단계에서는 앱을 꺼도 주문이 남도록 데이터베이스를 붙여요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **REST API** | 주소와 동작(GET, POST)으로 다른 프로그램과 이야기하는 창구 |
| **스타터** | 필요한 라이브러리를 한 묶음으로 가져오는 이름 하나 |
| **요청 · 응답 객체** | 바깥과 주고받는 모양만 담은 `record`. 안쪽의 `Menu`와 따로 둬요 |
| **`ProblemDetail`** | 오류를 담는 표준 모양(RFC 9457). `title`, `status`, `detail`이 있어요 |
| **`Location` 헤더** | "방금 만든 것은 이 주소에 있어요"라는 알림 |
| **OpenAPI** | API 설명서를 기계가 읽을 수 있게 적는 표준. Swagger UI가 이걸 화면으로 보여 줘요 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

1단계의 카페에는 문이 없어요. `main`이 시나리오를 한 번 읊고 꺼져요. 손님이 주문하려면 자바 코드를 고쳐 다시 실행해야 해요.

문만 달면 될 것 같지만, 처음 여는 가게가 흔히 겪는 일이 있어요.

1. **오류가 제각각** — 없는 회원이면 500, 없는 주소면 HTML, 틀린 입력이면 긴 영어 문장이 나가요. 앱 개발자는 오류마다 다른 코드를 짜요
2. **안쪽이 새어 나감** — `Member`를 그대로 JSON으로 내보냈더니, 나중에 비밀번호 칸을 추가하는 날 그것도 함께 나가요
3. **문서가 거짓말** — 손으로 쓴 문서에는 `200`인데 실제로는 `201`이에요

이 단계의 목표는 "되는 API"가 아니라 **남이 믿고 쓸 수 있는 API**예요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 주방(서비스)은 그대로예요. 앞에 **주문 창구**(컨트롤러)를 하나 내요.
> 창구 직원은 손님의 말을 주방 말로 바꿔요. "아아요!"를 "아메리카노 하나"로요. 이름이 비었거나 가격이 이상하면 주방에 보내지 않고 **그 자리에서** 돌려보내요(검증).
> 주방이 "그런 손님 없는데?" 하고 소리치면, **안내 담당**(예외 처리기)이 정중한 안내문으로 바꿔 건네요. 안내문은 언제나 같은 양식이에요.
> 창구 옆 **메뉴판**(API 문서)은 창구를 보고 자동으로 그려져요.
>
> **비유와 실제가 다른 점**: 사람은 "아아"를 알아서 이해하지만, 창구는 **정해진 모양만** 알아들어요. 그리고 창구 직원은 한 명이 아니라 요청마다 다른 스레드예요. 여러 손님을 동시에 맞으니 창구에 손님 이름을 적어 두면(필드에 저장하면) 섞여요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 이번에 걷는 길

| 걸음 | 하는 일 | ✅ 체크포인트 | 복습 |
|---|---|---|---|
| 0 | 부트로 옮기기 | `Tomcat started on port 8080` | [[05-04_SpringBootApplication_해부\|05-04]] |
| 1 | 메뉴 API | 등록하면 `201`과 `Location` | [[06-03_핸들러_매핑과_RequestMapping\|06-03]], [[06-08_응답_만들기와_ProblemDetail\|06-08]] |
| 2 | 주문 API | 태인 3,500원, 민지 4,500원 | [[06-04_요청_데이터_받기\|06-04]] |
| 3 | 검증과 오류 모양 통일 | 어떤 오류든 `application/problem+json` | [[06-09_요청_검증\|06-09]], [[06-10_예외_처리_전략\|06-10]] |
| 4 | 할인 정책을 설정 값으로 | 오타를 넣으면 **안 켜짐** | [[05-08_ConfigurationProperties\|05-08]] |
| 5 | API 문서 | 문서의 `201`과 실제 `201`이 같음 | [[06-20_API_문서화\|06-20]] |

### 4.2 요청 하나가 지나는 길

```mermaid
flowchart LR
    C["손님"] -->|"POST /api/orders"| W["OrderController<br>모양 검사"]
    W --> S["OrderService<br>주문 규칙"]
    S --> R["저장소 3개"]
    S -.->|"NotFoundException"| E["ApiExceptionHandler"]
    W -.->|"검증 실패"| E
    E -->|"problem+json"| C
    W -->|"201 + Location"| C
```

화살표의 방향을 보세요. 서비스에서 컨트롤러로 가는 화살표가 없어요. **주문 규칙은 HTTP를 몰라요.** 그래서 6단계에서 카프카로 주문이 들어와도, 9단계에서 AI가 주문해도 같은 서비스를 써요.

### 4.3 1단계와의 약속

1단계의 끝에 약속을 하나 적어 뒀어요. "없는 회원이면 `IllegalArgumentException("회원 없음: …")`을 던진다." 이 약속을 깨지 않으면서 뜻을 좁혀요.

```java
/** 찾는 것이 없을 때. 1단계의 약속(IllegalArgumentException)을 지키면서 뜻을 더 좁혔어요. */
public class NotFoundException extends IllegalArgumentException { … }
```

`IllegalArgumentException`을 통째로 404로 바꾸면 안 되는 이유가 있어요. 이 예외는 자바와 라이브러리도 던져요. 우리 코드의 버그까지 "없는 주문이에요"로 둔갑해요.

---

## 5. 🟡 코드로 보기

전체 코드는 시리즈 폴더의 `_examples/23-02/`에 있어요. 자바 파일 28개, 580줄쯤이에요. 여기서는 새로 생긴 곳만 봐요. (이 장의 출력은 모두 실행 확인)

### 5.1 0걸음 — 부트로 옮기기

```groovy
// build.gradle
plugins {
    id 'java'
    id 'org.springframework.boot' version '4.2.1'                    // ① bootRun, bootJar
}

dependencies {
    implementation platform(org.springframework.boot.gradle.plugin.SpringBootPlugin.BOM_COORDINATES)   // ② 버전 목록

    implementation 'org.springframework.boot:spring-boot-starter-webmvc'
    implementation 'org.springframework.boot:spring-boot-starter-validation'
    implementation 'org.springframework.boot:spring-boot-starter-aspectj'      // ③ 1단계의 @Aspect
    implementation 'org.springdoc:springdoc-openapi-starter-webmvc-ui:3.3.0'   // ④ 부트가 버전을 모르는 것

    testImplementation 'org.springframework.boot:spring-boot-starter-webmvc-test'
    testRuntimeOnly 'org.junit.platform:junit-platform-launcher'
}
```

1단계의 `AppConfig`와 `CafeApp`은 **지워요.** 대신 이거 하나예요.

```java
@SpringBootApplication
public class CafeApplication {
    public static void main(String[] args) {
        SpringApplication.run(CafeApplication.class, args);
    }
}
```

| 1단계에 있던 줄 | 이제 누가 하나 |
|---|---|
| `@Configuration`, `@ComponentScan` | `@SpringBootApplication` 안에 들어 있어요 |
| `@EnableAspectJAutoProxy` | ③이 있으면 자동 구성이 켜요 |
| `new AnnotationConfigApplicationContext(…)` | `SpringApplication.run` |
| 스프링과 AspectJ의 버전 | ② |
| `play()`의 회원·메뉴 등록 | `SampleData`(`ApplicationRunner`). 3단계에서 사라져요 |

✅ **체크포인트 0**

```text
cafe.discount.DiscountConfig     : 할인 정책: FixedDiscountPolicy
o.s.boot.tomcat.TomcatWebServer  : Tomcat started on port 8080 (http) with context path '/'
cafe.CafeApplication             : Started CafeApplication in 3.046 seconds
```

### 5.2 1걸음 — 메뉴 API

```java
@RestController
@RequestMapping("/api/menus")
public class MenuController {
    private final MenuService menuService;      // 생성자는 생략

    @GetMapping
    public List<MenuResponse> list() {
        return menuService.menus().stream().map(MenuResponse::from).toList();
    }

    @GetMapping("/{name}")
    public MenuResponse one(@PathVariable String name) {
        return MenuResponse.from(menuService.menu(name));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)                                                     // ①
    public ResponseEntity<MenuResponse> register(@Valid @RequestBody MenuRequest request, UriComponentsBuilder uri) {
        Menu menu = menuService.register(new Menu(request.name(), request.price()));
        URI location = uri.path("/api/menus/{name}").encode().buildAndExpand(menu.name()).toUri();   // ②
        return ResponseEntity.created(location).body(MenuResponse.from(menu));
    }

    public record MenuRequest(@NotBlank @Size(max = 30) String name,
                              @NotNull @Positive @Max(1_000_000) Integer price) {}          // ③

    public record MenuResponse(String name, int price) {
        static MenuResponse from(Menu menu) { return new MenuResponse(menu.name(), menu.price()); }
    }
}
```

① 상태 코드는 `ResponseEntity.created`가 이미 정해요. 이 줄은 **문서를 위한** 거예요(5.6). ② `.encode()`가 한글과 공백을 안전한 글자로 바꿔요. ③ `int`가 아니라 `Integer`예요. 이유는 5.4에서 봐요.

✅ **체크포인트 1**

```text
POST /api/menus  {"name":"바닐라 라떼","price":5500}
{"name":"바닐라 라떼","price":5500}
[201] Location: http://localhost:8080/api/menus/%EB%B0%94%EB%8B%90%EB%9D%BC%20%EB%9D%BC%EB%96%BC
```

등록에는 함정이 하나 있어요. "있나 보고, 없으면 저장"을 **두 번에 나눠** 하면 두 사람이 동시에 같은 메뉴를 올릴 수 있어요. 그래서 저장소의 약속을 바꿨어요.

```java
// MenuRepository — save() 대신
boolean saveIfAbsent(Menu menu);

// MemoryMenuRepository
return store.putIfAbsent(menu.name(), menu) == null;      // 확인과 저장을 한 번에
```

3단계에서는 데이터베이스의 **유일 제약**이 같은 일을 해요. 약속의 모양을 미리 맞춰 둔 거예요.

### 5.3 2걸음 — 주문 API

조회하려면 번호가 필요해요. `Order`에 `id`를 더하고 `OrderRepository`를 만들었어요. 그런데 1단계에서 "주문 규칙은 한 글자도 안 바뀐다"고 했던 `createOrder`는 어떻게 됐을까요?

```java
public Order createOrder(String memberName, String menuName) {
    Member member = memberRepository.findByName(memberName)
            .orElseThrow(() -> new NotFoundException("회원 없음: " + memberName));       // 예외 이름만
    Menu menu = menuRepository.findByName(menuName)
            .orElseThrow(() -> new NotFoundException("메뉴 없음: " + menuName));
    int discount = discountPolicy.discount(member, menu.price());                       // 규칙은 그대로
    return orderRepository.save(new Order(null, member.name(), menu.name(), menu.price(), discount));   // 저장 추가
}
```

이름과 순서, 할인 계산은 그대로예요. 1단계에서 만든 `OrderServiceTest`도 저장소 하나를 더 넣어 주는 것 말고는 **고치지 않고 통과**했어요. 약속을 지킨 덕분이에요.

✅ **체크포인트 2** — [[00-04_Spring_Café_예제_도메인|00-04]]의 기준 시나리오와 같은 숫자예요.

```text
POST /api/orders {"memberName":"태인","menuName":"아메리카노"}
{"id":1,"memberName":"태인","menuName":"아메리카노","price":4500,"discount":1000,"finalPrice":3500}
[201] Location: http://localhost:8080/api/orders/1

POST /api/orders {"memberName":"민지","menuName":"아메리카노"}
{"id":2, … ,"discount":0,"finalPrice":4500}
```

### 5.4 3걸음 — 오류를 한 가지 모양으로

```java
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {          // ① 스프링의 오류도 함께 맡는다

    @ExceptionHandler
    @ResponseStatus(HttpStatus.NOT_FOUND)
    ProblemDetail notFound(NotFoundException e) {
        return problem(HttpStatus.NOT_FOUND, "찾을 수 없어요", e.getMessage());
    }

    @ExceptionHandler
    @ResponseStatus(HttpStatus.CONFLICT)
    ProblemDetail conflict(ConflictException e) {
        return problem(HttpStatus.CONFLICT, "지금은 할 수 없어요", e.getMessage());
    }

    @Override                                                                       // ② 검증 실패에 칸 이름을 담는다
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException e,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail body = problem(HttpStatus.BAD_REQUEST, "입력을 확인해 주세요", "잘못된 칸이 " + e.getErrorCount() + "개 있어요");
        body.setProperty("errors", e.getFieldErrors().stream()
                .map(f -> new FieldProblem(f.getField(), f.getDefaultMessage())).toList());
        return handleExceptionInternal(e, body, headers, status, request);
    }
    …
}
```

①이 중요해요. 이 클래스를 물려받으면 깨진 JSON, 없는 주소, 틀린 메서드처럼 **우리가 던지지 않은 오류**도 같은 모양으로 나가요.

✅ **체크포인트 3** — 일곱 가지를 일부러 틀려 봤어요. 모두 `Content-Type: application/problem+json`이에요.

| 한 일 | 상태 | `detail` |
|---|---|---|
| 없는 회원으로 주문 | 404 | `회원 없음: 유령` |
| 이미 있는 메뉴 등록 | 409 | `이미 있는 메뉴: 아메리카노` |
| 이름은 공백, 가격은 -5 | 400 | `잘못된 칸이 2개 있어요` (+ `errors`) |
| 깨진 JSON | 400 | `Failed to read request` |
| `/api/orders/abc` | 400 | `Failed to convert 'id' with value: 'abc'` |
| `DELETE /api/menus` | 405 | `Method 'DELETE' is not supported.` |
| `/nope` | 404 | `No static resource nope.` |

검증 안내는 손님의 언어를 따라가요. `Accept-Language: ko`를 보내면 이렇게 나와요.

```json
{"detail":"잘못된 칸이 2개 있어요","status":400,"title":"입력을 확인해 주세요",
 "errors":[{"field":"price","reason":"0보다 커야 합니다"},{"field":"name","reason":"공백일 수 없습니다"}]}
```

> [!info]- 💡 `int price`로 뒀을 때 생긴 이상한 안내
> 처음에는 `int`로 만들었어요. 가격을 **아예 안 보냈더니** "0보다 커야 합니다"가 나왔어요. 빠진 칸이 0으로 채워진 뒤 검사됐거든요. 반대로 `"price":null`은 Jackson 3이 읽기 단계에서 거절해서 이유 없는 `Failed to read request`가 나왔고요. 손님은 자기가 뭘 틀렸는지 알 수 없어요. `Integer`와 `@NotNull`로 바꾸니 두 경우 모두 `"field":"price","reason":"must not be null"`이에요.

### 5.5 4걸음 — 할인 정책을 설정 값으로

1단계에서는 `@Profile("!rate")`를 썼고, `rat`이라고 잘못 적으면 **조용히** 정액 할인이 됐어요. 그 함정을 메워요.

```java
@Validated
@ConfigurationProperties("cafe.discount")
public record DiscountProperties(@DefaultValue("fixed") Type policy,
                                 @DefaultValue("10") @Min(1) @Max(50) int ratePercent) {
    public enum Type { FIXED, RATE }                                   // 허용하는 값은 이 둘뿐
}

@Bean
public DiscountPolicy discountPolicy(DiscountProperties properties) {
    DiscountPolicy policy = switch (properties.policy()) {             // 하나를 빠뜨리면 컴파일이 안 돼요
        case FIXED -> new FixedDiscountPolicy();
        case RATE -> new RateDiscountPolicy(properties.ratePercent());
    };
    log.info("할인 정책: {}", policy.getClass().getSimpleName());        // 무엇이 골라졌는지 남긴다
    return policy;
}
```

1단계의 실행 방법도 살려 뒀어요. `application-rate.yml`에 `cafe.discount.policy: rate`를 적어 두면 `--spring.profiles.active=rate`가 그대로 통해요. 태인의 아메리카노가 4,050원이 됐어요.

✅ **체크포인트 4** — 오타를 내면 켜지지 않고, **가능한 값까지** 알려 줘요.

```text
$ java -jar spring-cafe.jar --cafe.discount.policy=rat
APPLICATION FAILED TO START

    Property: cafe.discount.policy
    Value: "rat"
    Origin: "cafe.discount.policy" from property source "commandLineArgs"

Action:  Update your application's configuration. The following values are valid:
    FIXED
    RATE
```

`--cafe.discount.rate-percent=99`도 `must be less than or equal to 50`이라며 안 켜져요. 99% 할인으로 하루를 보내는 것보다 안 켜지는 게 훨씬 싸요.

### 5.6 5걸음 — 거짓말하지 않는 문서

springdoc을 넣으면 `/swagger-ui.html`에 화면이 생겨요. 그런데 처음 나온 문서를 자세히 보니 틀린 곳이 있었어요.

| | 처음 문서 | 실제 |
|---|---|---|
| `POST /api/orders`의 성공 | `200` | **`201`** |
| 오류 응답 | 없음 | 404, 409 |
| 응답 형식 | `*/*` | `application/json` |

도구는 코드를 **읽을 뿐 실행하지 않아요.** `ResponseEntity.created(…)`가 201이라는 걸 알 길이 없죠. 그래서 메서드와 예외 처리기에 `@ResponseStatus`를 달고, 형식은 설정으로 알려 줬어요.

```yaml
springdoc:
  default-produces-media-type: application/json
```

✅ **체크포인트 5**

```text
post /api/orders   201 application/json · 404, 409 application/problem+json
get  /api/menus    200 application/json · 404, 409 application/problem+json
```

아직 완벽하지는 않아요. 메뉴 목록 조회는 409가 날 일이 없는데도 적혀 있어요. 예외 처리기에 단 표시가 **모든 API에** 붙기 때문이에요. 공개 API라면 메서드마다 `@ApiResponse`로 정확히 적고, 우리끼리 쓰는 API라면 이 정도에서 멈춰도 좋아요. 검증 규칙(`maxLength: 30`, `maximum: 1000000`)은 애노테이션에서 자동으로 옮겨졌어요.

> [!example] 🧪 직접 해보기
> 1. `ApiExceptionHandler`가 `ResponseEntityExceptionHandler`를 물려받지 않게 바꾸고 깨진 JSON을 보내 보세요. 모양이 어떻게 달라지나요?
> 2. `MenuResponse` 대신 `Menu`를 그대로 돌려주게 바꾼 다음, `Menu`에 `int cost`(원가)를 추가해 보세요. 무엇이 새어 나가나요?
> 3. `PATCH /api/menus/{name}`으로 가격 바꾸기를 추가해 보세요. 동시에 두 명이 바꾸면 어떻게 될까요?

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해: "record가 두 벌이면 낭비다. `Menu` 하나로 요청도 응답도 하자"
> ✅ **사실**: 지금은 똑같이 생겼지만 **바뀌는 이유가 달라요.** 3단계에서 `Menu`는 테이블을 따라 바뀌고, 응답은 앱 화면을 따라 바뀌어요. 하나로 묶으면 테이블을 고칠 때마다 이미 깔린 앱이 깨져요.

> [!failure] ❌ 오해: "컨트롤러에서 `try-catch`로 오류를 바꾸는 게 읽기 쉽다"
> ✅ **사실**: 컨트롤러가 하나일 때만 그래요. 열 개가 되면 404의 모양이 열 가지가 돼요. 그리고 `try-catch`는 컨트롤러에 **도착하기 전에** 난 오류(깨진 JSON)를 못 잡아요.

> [!failure] ❌ 오해: "`@Valid`를 달았으니 값은 이제 안전하다"
> ✅ **사실**: `@Valid`는 **모양**만 봐요. "그런 회원이 있나", "이미 있는 메뉴인가"는 지금 상태를 봐야 알 수 있어요. 그건 서비스의 일이에요. 게다가 6단계의 카프카처럼 컨트롤러를 안 거치는 길도 생겨요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] 함정 1. API 문서가 운영에도 열려 있어요
> **증상**: 누구나 `/swagger-ui.html`에서 우리 API를 다 보고 눌러 볼 수 있어요.
> **원인**: 기본이 켜짐이에요. springdoc 3은 켜질 때 경고를 남겨요. `SpringDoc /swagger-ui.html endpoint is enabled by default…`
> **해결**: 운영 프로파일에 `springdoc.api-docs.enabled=false`와 `springdoc.swagger-ui.enabled=false`를 두거나, 5단계에서 점주만 볼 수 있게 잠가요.

> [!warning] 함정 2. 프레임워크 7.1에서 `instance`가 사라졌어요
> **증상**: 부트 4.1에서는 오류 응답에 `"instance":"/api/orders/9"`가 있었는데, 4.2로 올리니 없어요.
> **원인**: 7.0까지는 스프링이 요청 주소를 자동으로 채웠고, 7.1에서 그 코드가 빠졌어요(두 버전의 소스로 확인).
> **해결**: 필요하면 `ErrorResponse.Interceptor`나 예외 처리기에서 `setInstance(…)`로 직접 넣어요. 요청 주소 대신 **추적 번호**를 넣는 편이 문의받을 때 더 쓸모 있어요([[16-04_Observation과_분산_추적|16-04]]).

> [!warning] 함정 3. 메모리 저장소로 운영을 시작해요
> **증상**: 재시작하면 주문이 사라지고, 서버를 두 대로 늘리면 방금 한 주문이 "없음"이에요.
> **원인**: 저장소가 이 서버의 메모리예요. 옆 서버는 몰라요.
> **해결**: 이 단계는 연습이에요. 3단계에서 저장소 구현만 갈아 끼워요. 컨트롤러는 안 고쳐요.

> [!tip] ✅ 이 단계의 결정 기록
> 포트폴리오에는 코드만큼 **왜 그렇게 했는지**가 중요해요. 짧게라도 남겨요.
> | 결정 | 대신 버린 것 | 이유 |
> |---|---|---|
> | 요청·응답을 따로 둠 | `Menu`를 그대로 사용 | 바뀌는 이유가 달라서 |
> | 예외는 뜻으로 이름 짓기 | `HttpStatus`를 담은 예외 | 서비스가 HTTP를 모르게 하려고 |
> | 설정 값 + enum | `@Profile` | 오타를 켜질 때 잡으려고 |
> | 확인과 저장을 한 번에 | 조회 후 저장 | 동시에 등록해도 안전하게 |

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 깊이 보기 1 — 검증 실패가 problem+json이 되기까지 (펼치기)
> 1. `RequestResponseBodyMethodProcessor`가 JSON을 `MenuRequest`로 바꾸고, `@Valid`를 보고 검증해요
> 2. 틀린 칸이 있으면 `MethodArgumentNotValidException`. 이때 **컨트롤러 메서드는 아직 불리지 않았어요**
> 3. `ExceptionHandlerExceptionResolver`가 `@RestControllerAdvice`에서 맡을 메서드를 찾아요. 부모의 `handleException`이 받아서 종류별 메서드로 나눠 주고, 우리가 덮어쓴 ②가 불려요
> 4. `ProblemDetail`을 돌려주면 메시지 변환기가 `application/problem+json`을 먼저 골라 써요
>
> 컨트롤러에 온 적이 없으니 1단계의 `⏱` 로그도 안 찍혀요. 실제로 검증에 실패한 요청의 로그에는 `MenuService` 줄이 없었어요.

> [!info]- 🔬 깊이 보기 2 — `rat`은 어디서 막혔을까 (펼치기)
> 설정을 `record`에 담는 `Binder`가 글자를 enum으로 바꿔요. 이때 `fixed`, `FIXED`, `Fixed`는 모두 `FIXED`로 알아들어요. 소문자와 대문자, `-`와 `_`를 무시하고 비교하거든요([[05-07_외부_설정과_우선순위|05-07]]). 못 바꾸면 `BindException`이 나고, 부트의 실패 분석기가 enum의 값 목록까지 꺼내 보여 줘요.
> `@Validated`는 그다음이에요. 바꾸는 데 성공한 값(`99`)을 규칙(`@Max(50)`)에 대 봐요. 둘 다 빈을 만드는 중에 일어나서 앱이 켜지기 **전에** 멈춰요.

> [!info]- 🔬 깊이 보기 3 — `Location`의 주소는 누가 정할까 (펼치기)
> `UriComponentsBuilder`를 메서드 인자로 받으면, 스프링이 **지금 온 요청**의 프로토콜, 호스트, 포트를 채워서 줘요. 그래서 `localhost:8080`이 나왔어요.
> 앞에 로드 밸런서가 있으면 문제가 생겨요. 요청은 로드 밸런서에서 온 것처럼 보이니 `http://10.0.1.7:8080/…` 같은 안쪽 주소가 나가요. `server.request.header.forwarded.strategy=framework`(4.1까지는 `server.forward-headers-strategy`)를 주면 `X-Forwarded-Host`를 보고 바깥 주소로 만들어요. 7단계에서 배포할 때 다시 만나요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 같은 API를 시대마다 만든다면
> | 시기 | 달랐던 점 |
> |---|---|
> | 스프링 3.0 (2009) | `@ResponseBody`를 메서드마다. 오류는 각자 만든 클래스 |
> | 4.0 (2013) | `@RestController` |
> | 부트 1.0 (2014) | 톰캣이 jar 안으로. WAR 배포가 없어도 됨 |
> | 6.0 · 부트 3 (2022) | `ProblemDetail`이 생김 |
> | 부트 4.0 (2025) | `starter-web`이 `starter-webmvc`로, `starter-aop`가 `starter-aspectj`로. Jackson 3 |
> | 7.1 · 부트 4.2 (2026) | `ProblemDetail`의 `instance` 자동 채움이 없어짐 |

> [!quote] 📜 설계 이야기 — 오류에도 표준이 있다
> 오래도록 오류의 모양은 회사마다 달랐어요. `{"code": -1}`, `{"success": false}`, `{"error": {"msg": …}}`. 2016년에 RFC 7807이 "오류도 문서다"라며 공통 모양을 제안했고, 2023년 RFC 9457로 다듬어졌어요. 스프링은 2022년에 이걸 받아들였어요.
> 표준을 쓰면 우리가 문서를 덜 쓰고, 상대가 코드를 덜 써요. 새 모양을 발명하고 싶을 때는 **표준에 칸을 더하는 것**(`errors`처럼)으로 충분한지 먼저 봐요.

---

## 10. 🧠 기억 고리

> [!summary] 세 문장으로 줄이면
> 1. 주문 규칙은 그대로 두고 **입구만** 달아요. 서비스는 HTTP를 몰라야 해요.
> 2. 오류는 예외 처리기 한 곳에서 **한 가지 모양**으로 나가요.
> 3. 틀린 설정은 **켜질 때**, 틀린 입력은 **창구에서** 막아요.

🔑 **열쇳말**: 주방은 그대로, 창구만 새로

🔗 **연결 고리**
- 이 장이 다시 꺼낸 개념: [[05-04_SpringBootApplication_해부|05-04 @SpringBootApplication]], [[05-08_ConfigurationProperties|05-08 설정 묶음]], [[06-07_JSON과_Jackson_3|06-07 Jackson 3]], [[06-08_응답_만들기와_ProblemDetail|06-08 ProblemDetail]], [[06-09_요청_검증|06-09 요청 검증]], [[06-10_예외_처리_전략|06-10 예외 처리 전략]]
- 이어지는 장: 앱을 꺼도 주문이 남게 [[23-03_3단계_영속성과_트랜잭션|23-03 3단계 영속성과 트랜잭션]]

### 다음 단계로 넘기는 것

- `OrderService`, `MenuService`의 메서드와 두 예외(`NotFoundException` 404, `ConflictException` 409)
- 저장소 인터페이스 셋. 3단계에서 구현을 JPA로 바꿔요
- 아직 한 주문에 메뉴 하나뿐이고 재고가 없어요. 3단계에서 **주문 항목과 재고**가 생기면서 요청 모양도 바뀌어요

---

## 11. 🏋️ 연습 문제

**문제 1. (예측하기)** `{"memberName":"태인","menuName":"   "}`로 주문했어요. 상태 코드는 무엇이고, `⏱ OrderService.createOrder` 로그는 찍힐까요?

> [!success]- 정답과 해설
> 400이고, 로그는 안 찍혀요. `@NotBlank`가 창구에서 막아서 서비스까지 가지 않아요. 만약 `"menuName":"없는 메뉴"`였다면 모양은 맞으니 서비스까지 가서 404가 되고, 로그도 찍혀요.

**문제 2. (설계하기)** 점주가 "오늘은 카페라떼 품절"을 표시하고 싶대요. 품절인 메뉴를 주문하면 어떤 상태 코드와 예외가 어울릴까요? 어디를 고쳐야 할까요?

> [!success]- 정답과 해설
> 메뉴는 **있지만 지금 상태로는** 안 되는 거라 404가 아니라 409, `ConflictException("품절: 카페라떼")`가 어울려요. 고칠 곳은 `Menu`(품절 여부), 품절을 바꾸는 API, `OrderService`의 확인 한 줄이에요. `ApiExceptionHandler`는 **안 고쳐요.** 예외를 뜻으로 나눠 둔 덕분이에요. 응답에 품절 여부를 보여 줄지는 `MenuResponse`에서 따로 정하고요.

**문제 3. (디버깅)** 동료가 `ApiExceptionHandler`에 `@ExceptionHandler(Exception.class)`를 추가해 모든 오류를 500 problem+json으로 바꿨어요. 그 뒤로 운영에서 원인 모를 500이 나는데 로그에 아무것도 없어요. 왜일까요?

> [!success]- 정답과 해설
> 예외를 **받아서 처리했기 때문**이에요. 아무도 안 받은 예외는 톰캣이 스택 트레이스를 로그에 남기지만, 처리기가 받으면 "해결된 일"이 돼요. 전부 받는 처리기를 두려면 반드시 `log.error("처리하지 못한 오류", e)`로 원인을 남기고, 응답에는 추적 번호만 넣어요. `e.getMessage()`를 그대로 내보내면 SQL이나 내부 주소가 새어 나갈 수 있어요.

---

## 12. 🎤 면접 질문

> [!question] Q1. REST API의 예외 처리를 어떻게 설계했나요?
> 서비스는 HTTP를 모르도록 의미를 담은 예외를 던지고, `@RestControllerAdvice` 한 곳에서 상태 코드와 RFC 9457 `ProblemDetail`로 바꿉니다. `ResponseEntityExceptionHandler`를 상속해 역직렬화 실패나 405처럼 프레임워크가 내는 오류도 같은 형식으로 통일했습니다. 검증 오류에는 필드 이름과 사유 목록을 확장 속성으로 담았습니다.
> ↳ **꼬리 질문**: `IllegalArgumentException`을 그대로 404로 매핑하지 않은 이유는? → 라이브러리나 버그에서도 나오는 예외라, 내부 오류가 404로 가려집니다.

> [!question] Q2. 엔티티나 도메인 객체를 응답으로 직접 반환하지 않는 이유는 무엇인가요?
> 변경 이유가 다르기 때문입니다. 내부 모델은 저장 구조와 규칙에 따라, 응답은 클라이언트와의 계약에 따라 바뀝니다. 직접 반환하면 새 필드가 의도치 않게 노출되고, 내부 리팩터링이 API 변경이 됩니다. JPA를 쓰면 지연 로딩 문제도 생깁니다.

> [!question] Q3. 설정 값을 `@Value` 대신 `@ConfigurationProperties`로 받은 이유는 무엇인가요?
> 관련 값을 타입이 있는 불변 객체로 묶고, enum과 Bean Validation으로 잘못된 값을 애플리케이션 시작 시점에 거부할 수 있기 때문입니다. 실제로 오타를 넣으면 가능한 값 목록과 함께 기동이 실패합니다. 프로파일의 부정 조건으로 기본값을 고르던 방식은 오타가 조용히 기본 정책으로 처리되는 문제가 있었습니다.

---

## ✅ 셀프 체크

- [ ] 1단계의 어느 줄이 사라졌고 누가 대신하는지 말할 수 있어요
- [ ] 다섯 체크포인트를 내 컴퓨터에서 모두 봤어요
- [ ] 새 예외를 하나 만들어 알맞은 상태 코드로 연결할 수 있어요
- [ ] 문서의 상태 코드가 실제와 같은지 확인하는 법을 알아요
- [ ] 이 단계의 결정 네 가지를 이유와 함께 설명할 수 있어요

## 📚 참고 자료

- Spring Framework 레퍼런스 "Error Responses", Spring Boot 레퍼런스 "Type-safe Configuration Properties", springdoc-openapi 문서
- RFC 9457 "Problem Details for HTTP APIs"
- 소스 대조: spring-webmvc 7.0.12와 7.1.1의 `HttpEntityMethodProcessor`(`instance` 자동 채움)
- **실행 확인**: 5절의 모든 요청과 응답, 설정 오타, `int`와 `Integer`의 차이, 고치기 전후의 OpenAPI 문서. Gradle 8.14.3, JDK 21에서 `gradle test bootJar`
- **실행하지 않은 것**: 로드 밸런서 뒤에서의 `Location` 주소

---
⬅️ 이전: [[23-01_1단계_순수_Java에서_스프링으로|23-01 1단계]] · 🗺 [[23-00_실전_프로젝트_개요|파트 지도]] · ➡️ 다음: [[23-03_3단계_영속성과_트랜잭션|23-03 3단계]]
