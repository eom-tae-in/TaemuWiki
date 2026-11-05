---
id: "03-06"
title: "검증: Bean Validation · @Validated · 메서드 검증"
part: "03 코어 핵심 기능 — 컨테이너가 주는 서비스"
track: "코어"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-10-22
versions: "Spring Framework 7.0 · Spring Boot 4.1 · Jakarta Validation 3.1 · Hibernate Validator 9"
tags: [spring, spring/core]
---

# 03-06. 검증: Bean Validation · @Validated · 메서드 검증

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 잘못된 값은 어디서, 어떻게 막아야 할까?
>
> 이 장을 마치면,
> - Jakarta Validation과 Hibernate Validator의 관계를 설명하고, `@NotNull`·`@NotBlank`·`@Size`·`@Email`·`@Pattern`을 **값의 상태에 맞게 고를 수 있어요**
> - 스프링 `Validator` 인터페이스와 Bean Validation이 `LocalValidatorFactoryBean`으로 이어지는 **구조를 설명할 수 있어요**
> - `@Valid`와 `@Validated`를 구분하고, **검증 그룹으로 생성·수정 규칙을 나눌 수 있어요**
> - 메서드 검증이 **프록시로 동작하는 원리와 예외 종류**를 설명할 수 있어요
> - 커스텀 제약과 메시지를 만들고, **입력 형식 검증과 업무 규칙의 책임을 계층별로 나눌 수 있어요**
>
> ⏱ 40분 · 난이도 🟡 실무 · 선수 지식: [[03-05_데이터_바인딩|03-05 데이터 바인딩]], [[04-01_AOP가_필요한_이유|04-01 AOP]] (몰라도 읽을 수 있어요) · 📌 기준 Spring Framework 7.0.9 · Boot 4.1.1 · Jakarta Validation 3.1 · Hibernate Validator 9.0 (확인 2026-10-22)

> **한 줄 요약**: **형식은 입구에서, 규칙은 안쪽에서.** 빈 값·길이·패턴 같은 **형식**은 데이터 클래스에 Bean Validation 애노테이션으로 **한 번 선언**하고, 스프링이 `@Valid`·`@Validated` 자리에서 실행해 `BindingResult`나 예외로 알려 줘요. 재고·등급 같은 **업무 규칙**은 서비스와 도메인 코드가 책임져요.

🗺 **지금 어디쯤?** `스프링 코어` › `03 코어 핵심 기능` › **검증** — 앞 장에서 요청 값을 객체에 넣는 [[03-05_데이터_바인딩|데이터 바인딩]]을 봤어요. 이 장은 넣은 값이 **올바른지** 확인해요. 다음 장에서는 `@PreAuthorize` 같은 문자열 규칙을 실행하는 [[03-07_SpEL|SpEL]]을 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **Bean Validation (Jakarta Validation)** | "이 칸은 비면 안 됨" 같은 규칙을 **애노테이션으로 선언**하는 자바 표준. 패키지는 `jakarta.validation` |
| **제약(constraint)** | 규칙 하나. `@NotBlank`, `@Size(max = 20)` 같은 애노테이션 |
| **Hibernate Validator** | 표준을 실제로 실행하는 **구현체**. Spring Boot의 `spring-boot-starter-validation`에 들어 있어요 |
| **`@Valid` / `@Validated`** | "여기서 검증해!" 표시. 표준 것 / 스프링 것(그룹 지정 가능) |
| **검증 그룹** | 같은 객체라도 상황(생성·수정)마다 다른 규칙을 쓰려고 제약에 붙이는 이름표 |
| **메서드 검증** | 서비스 메서드의 **파라미터·반환값**을 호출 전후에 검증하는 것. 스프링에서는 AOP 프록시가 해요 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café** 주문 API는 이렇게 시작했어요.

```java
@PostMapping("/api/orders")
public Order order(@RequestBody OrderRequest request) {
    if (request.memberName() == null || request.memberName().isBlank()) throw new IllegalArgumentException("이름은 필수예요");
    if (request.quantity() < 1 || request.quantity() > 20) throw new IllegalArgumentException("수량은 1~20잔이에요");
    return orderService.order(request);
}
```

1. **곳곳에 복사돼요** — 주문 API, 관리자 화면, 배치가 같은 `if`를 각자 들고 있다가 한 곳만 고치면 규칙이 갈라져요.
2. **첫 오류에서 멈춰요** — 이름과 수량이 둘 다 틀려도 하나만 알려 줘요.
3. **메시지가 제각각이에요** — 화면마다 다른 문구, 다국어 지원은 손도 못 대요.
4. **무엇을 어디서 막을지 흐려요** — "재고가 있나?"까지 컨트롤러 `if`로 들어오기 시작해요.

**해결 아이디어**: 형식 규칙은 **데이터 클래스에 애노테이션으로 한 번만** 적고(표준), 실행은 프레임워크가 **정해진 지점**에서 해요. 위반은 전부 모아 **코드와 메시지 키**로 돌려줘요. 업무 규칙은 서비스로 보내요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 주문서 양식의 칸 옆에 **검수 스티커**가 붙어 있어요 — "필수", "1~20잔", "쿠폰은 CAFE-0000 형식". 이게 **제약 애노테이션**이에요.
> - **접수 데스크 검수원**(컨트롤러의 `@Valid`)이 스티커대로 전부 확인하고 틀린 칸마다 **빨간 표시**(`BindingResult`)를 해요.
> - 주방 직원(서비스) 앞의 **매장 규칙 담당자**([[00-04_Spring_Café_예제_도메인|00-04]]의 AOP 비유)는 다른 경로로 온 주문서도 다시 확인해요(**메서드 검증**).
> - "재고가 남았나?", "VIP 전용인가?"는 스티커로 알 수 없어서 주방과 매니저(**서비스·도메인**)가 판단해요.
>
> **비유와 실제가 다른 점**: 스티커는 런타임에 남는 **애노테이션 메타데이터**이고, 검수원은 Hibernate Validator가 리플렉션으로 읽어 실행해요. 규칙 담당자(프록시)는 **바깥에서 들어오는 호출에만** 서 있어서, 직원이 자기 메서드를 직접 부르면 확인을 건너뛰어요(7장 함정 1).

---

## 4. 🟢 핵심 개념과 동작 원리

```mermaid
flowchart LR
    R["요청"] --> B["① 바인딩<br>03-05"]
    B --> T["② 검증 지점<br>@Valid · @Validated"]
    T --> A["③ 스프링 어댑터<br>LocalValidatorFactoryBean"]
    A --> H["④ Hibernate Validator<br>제약 실행"]
    H --> V["⑤ 위반 → FieldError<br>코드 · 메시지 인자"]
    V --> X["⑥ BindingResult로 받기<br>또는 예외 (400)"]
    S["서비스 호출"] --> P["⑦ 메서드 검증 프록시<br>@Validated 클래스"]
    P --> A
```

1. **바인딩** — 요청 값이 객체에 들어가요([[03-05_데이터_바인딩|03-05]]).
2. **검증 지점** — 파라미터의 `@Valid`(또는 `@Validated`)가 "여기서 검증"을 알려요.
3. **어댑터** — `LocalValidatorFactoryBean`은 표준 `jakarta.validation.Validator`이면서 **스프링 `Validator`**예요.
4. **제약 실행** — Hibernate Validator가 애노테이션대로 검사하고, 중첩 객체는 `@Valid`를 따라 내려가요.
5. **변환** — 위반 보고(`ConstraintViolation`)를 `FieldError`로 바꿔요. 코드는 제약 이름에서 출발해 `NotBlank.orderRequest.memberName` → … → `NotBlank`로 펼쳐져요.
6. **결과 전달** — 바로 뒤에 `BindingResult`가 있으면 거기에 담고, 없으면 예외(`MethodArgumentNotValidException`)로 400 응답이 돼요([[06-09_요청_검증|06-09]]).
7. **메서드 검증** — 서비스 클래스에 `@Validated`가 있으면 **AOP 프록시**가 메서드 호출 전에 파라미터를, 호출 후에 반환값을 같은 엔진으로 검증해요.

### 4.1 표준과 구현체

| | 무엇 | 이 장의 기준 |
|---|---|---|
| **Jakarta Validation 3.1** | 표준 API·애노테이션 (`jakarta.validation.*`) | Jakarta EE 11 대상, Java 17 이상, "Clarify Java Records support" |
| **Hibernate Validator 9.0** | 표준 구현체 | Jakarta Validation 3.1.1 구현, Java 17 이상 |
| **Spring Framework 7.0** | 연결·실행 지점 | 최소 기준 "Bean Validation 3.1 (Hibernate Validator 9.0/9.1)" (7.0 릴리스 노트) |
| **Spring Boot 4.1** | 자동 구성 | `spring-boot-starter-validation`을 넣으면 검증기와 메서드 검증이 켜져요 |

Boot는 구현체가 클래스패스에 있을 때만 검증을 켜요(8장 🔬 4). **API만 있으면 검증은 일어나지 않아요**.

### 4.2 제약 애노테이션 고르기

| 제약 | 막는 것 | `null`이면? |
|---|---|---|
| `@NotNull` | `null` | 거부 |
| `@NotEmpty` | `null`, 빈 문자열·빈 컬렉션 | 거부 |
| `@NotBlank` | `null`, 앞뒤 공백을 빼면 빈 문자열(`" "`) | 거부 |
| `@Size(min, max)` | 문자열 길이·컬렉션 크기 범위 밖 | **통과** |
| `@Min`·`@Max`·`@Positive` … | 숫자 범위 밖 | **통과** |
| `@Email` | 이메일 형식이 아님 | **통과** |
| `@Pattern(regexp)` | 정규식 불일치 | **통과** |
| `@Past`·`@Future` … | 날짜가 과거·미래가 아님 | **통과** |

표준 명세는 제약을 설계할 때 "an `@Email` constraint will return `true` on a null object"처럼 **`null`은 통과시키고 필수 여부는 `@NotNull` 계열에 맡기라**고 해요. 그래서 "선택 입력이지만 오면 형식 확인"은 `@Email` 하나, "필수 + 형식"은 `@NotBlank @Email`처럼 **조합**해요. `@NotEmpty`·`@NotBlank`·`@Email`은 Bean Validation 2.0에서 표준 제약이 됐어요.

### 4.3 스프링 `Validator` 인터페이스와 연결 구조

스프링에는 Bean Validation 통합(3.0) 전부터 있던 **자체 `Validator`** 인터페이스(`org.springframework.validation.Validator`)가 있어요. `supports(Class)`와 `validate(Object, Errors)` 두 메서드뿐이고, 6.1부터 `Validator.forInstanceOf(…)`·`forType(…)`으로 람다로 만들고 `validateObject(…)`로 바로 실행할 수 있어요.

- **`SpringValidatorAdapter`** — 표준 검증기를 스프링 `Validator`(정확히는 그룹 힌트를 받는 `SmartValidator`)로 감싸요.
- **`LocalValidatorFactoryBean`** — 위 어댑터 + 표준 `ValidatorFactory` 생성기. Spring Boot는 이걸 `defaultValidator`라는 이름으로 등록하고, Boot 앱에서는 MVC·메서드 검증이 모두 이걸 써요.
- 그래서 **같은 객체에 애노테이션 검증과 코드 검증(스프링 `Validator`)을 함께** 걸 수 있어요(`DataBinder#addValidators`).

### 4.4 `@Valid` vs `@Validated`

| | `@Valid` (`jakarta.validation`) | `@Validated` (`org.springframework.validation.annotation`) |
|---|---|---|
| 그룹 지정 | 불가 (Default 그룹) | **가능** `@Validated(OnCreate.class)` |
| 중첩 객체 검증 표시 | **가능** (필드·파라미터에 붙여 내려감) | 아니요 |
| 컨트롤러 파라미터 | 검증 실행 | 검증 실행 + 그룹 |
| 클래스에 붙이면 | 의미 없음 | **메서드 검증 대상 표시**(프록시 생성 지점) |
| 메서드에 붙이면 | — | 그 메서드의 그룹 지정(단독으로는 프록시를 만들지 않음) |

컨트롤러 파라미터에서는 둘 다 "검증 힌트"로 읽혀요(`ValidationAnnotationUtils#determineValidationHints`). 중첩 객체는 언제나 **필드에 `@Valid`**를 붙여야 내려가요.

### 4.5 검증 그룹 — 생성과 수정의 규칙이 다를 때

메뉴 **생성** 땐 `id`가 없어야, **수정** 땐 꼭 있어야 해요. 같은 `MenuRequest`에 두 규칙을 그룹으로 나눠 달아요(5.3).

- 그룹을 적지 않은 제약은 **`Default` 그룹**이에요(명세: "If no group is specified … the `Default` group is considered declared").
- `@Validated(OnCreate.class)`는 **`OnCreate` 그룹만** 검사해요. 그룹 없는 제약도 보려면 `@Validated({OnCreate.class, Default.class})` 또는 `interface OnCreate extends Default {}`.

### 4.6 메서드 검증 — 서비스 입구 지키기

`MethodValidationPostProcessor`(BPP)가 **클래스에 `@Validated`가 붙은 빈**을 AOP 프록시로 감싸요. 프록시는 호출 전 파라미터, 호출 후 반환값을 검증해요.

| 위반 시 예외 | 언제 |
|---|---|
| `jakarta.validation.ConstraintViolationException` | 기본값 |
| `MethodValidationException` (6.1) | `setAdaptConstraintViolations(true)` — 위반을 `MessageSourceResolvable` 오류로 바꿔 파라미터별로 묶어 줘요. Boot는 `spring.validation.method.adapt-constraint-violations=true` |

Spring MVC는 6.1부터 이 기능을 **AOP 없이 내장**해요. 컨트롤러 파라미터에 **제약을 직접**(`@Min`, `@NotBlank`) 붙이면 메서드 검증이 돌고 `HandlerMethodValidationException`이 나요. 단, 컨트롤러에 클래스 수준 `@Validated`가 있으면 내장 기능 대신 AOP가 돌아요(7장 함정 2).

### 4.7 계층별 검증 책임

| 계층 | 무엇을 | 어떻게 | 예 |
|---|---|---|---|
| 컨트롤러(입구) | **입력 형식** | Bean Validation + `@Valid` | 이름 필수, 수량 1~20, 쿠폰 형식 |
| 서비스 | **업무 규칙**(상태·조회 필요) | 코드 + 의미 있는 예외 | 재고 부족, VIP 전용 메뉴, 쿠폰 중복 사용 |
| 도메인 객체 | **불변식**(항상 참) | 생성자·메서드 안의 검사 | `Order`의 금액은 음수가 될 수 없음 |
| 데이터베이스 | **최후 방어선** | `NOT NULL`, `UNIQUE`, `CHECK` | 같은 쿠폰 두 번 발급 막기 |

형식 검증은 "**다시 보내면 고칠 수 있는** 오류"(400)이고, 업무 규칙 위반은 "**지금 상태로는 안 되는** 요청"(409·422 등)이에요. 섞으면 오류 응답의 의미도 섞여요([[06-10_예외_처리_전략|06-10]]).

---

## 5. 🟡 코드로 보기

> 5.1은 `spring-context` **v7.0.9 소스로 컴파일해 실제 실행한 출력**이에요. 5.2~5.4는 Hibernate Validator와 웹 환경이 필요해 실행하지 못했고, **스프링 소스·레퍼런스와 대조**했어요(출력 대신 오류 코드를 적었어요). `import`는 생략했어요.

### 5.1 스프링 `Validator` — 코드로 쓰는 규칙 (6.1+ 람다형)

```java
public record OrderRequest(String memberName, String menuName, int quantity) {}

static final Validator ORDER_RULES = Validator.forInstanceOf(OrderRequest.class, (order, errors) -> {   // ①
    ValidationUtils.rejectIfEmptyOrWhitespace(errors, "memberName", "required", "이름을 입력해 주세요"); // ②
    if (order.quantity() < 1) {
        errors.rejectValue("quantity", "min", new Object[] {1}, "1잔 이상 주문해 주세요");             // ③
    }
});

Errors errors = ORDER_RULES.validateObject(new OrderRequest(" ", "라떼", 0));                      // ④
errors.getFieldErrors().forEach(e ->
        System.out.println(e.getField() + " → " + Arrays.toString(e.getCodes()) + " / " + e.getDefaultMessage()));
System.out.println(ORDER_RULES.supports(OrderRequest.class) + " / " + ORDER_RULES.supports(String.class));

OrderForm form = new OrderForm();                                                                  // 03-05의 폼
DataBinder binder = new DataBinder(form, "orderForm");
binder.addValidators(Validator.forInstanceOf(OrderForm.class, (f, e) -> {                         // ⑤
    if (f.getLines().isEmpty()) {
        e.reject("emptyOrder", "메뉴를 하나 이상 담아 주세요");
    }
}));
binder.bind(new MutablePropertyValues(Map.of("memberName", "민지")));
binder.validate();
BindingResult result = binder.getBindingResult();
System.out.println(result.getGlobalError().getCode() + " " + Arrays.toString(result.getGlobalError().getCodes()));
// 출력:
// memberName → [required] / 이름을 입력해 주세요
// quantity → [min] / 1잔 이상 주문해 주세요
// true / false
// emptyOrder [emptyOrder.orderForm, emptyOrder]
```

① `forInstanceOf`는 `supports()`를 "그 타입의 인스턴스면 참"으로 만들어 줘요. 클래스를 따로 만들 필요가 없어요.
② 공백만 있는 값도 비었다고 봐요.
③ 칸 오류(`rejectValue`)에 코드·메시지 인자·기본 메시지를 줘요.
④ 6.1의 `validateObject()`는 가벼운 `SimpleErrors`를 돌려줘서 코드가 **펼쳐지지 않아요**(`[required]`). `failOnError(IllegalArgumentException::new)`로 예외로 바꿀 수도 있어요(레퍼런스).
⑤ `DataBinder`에 붙이면 `BindingResult`가 `emptyOrder.orderForm`처럼 코드를 **펼쳐 줘요**. `reject`는 객체 전체 오류(글로벌 오류)라, 여러 칸을 함께 보는 규칙에 좋아요.

### 5.2 Bean Validation — record에 선언하고 컨트롤러에서 실행

```java
public record DeliveryRequest(@NotBlank String address) {}

public record OrderRequest(
        @NotBlank String memberName,                         // ① null · "" · " " 모두 거부
        @NotBlank @Size(max = 20) String menuName,
        @Min(1) @Max(20) int quantity,
        @Email String receiptEmail,                          // ② 선택 입력: null이면 통과
        @Valid @NotNull DeliveryRequest delivery) {}         // ③ 중첩 검증은 @Valid로

@RestController
public class OrderApiController {
    @PostMapping("/api/orders")
    Order order(@Valid @RequestBody OrderRequest request) {  // ④ 위반 → MethodArgumentNotValidException → 400
        return orderService.order(request);
    }
}

@Controller
public class OrderPageController {
    @PostMapping("/orders")
    String order(@Valid @ModelAttribute OrderRequest request, BindingResult result) {   // ⑤ 결과로 받기
        if (result.hasErrors()) {
            return "order-form";
        }
        orderService.order(request);
        return "redirect:/orders/done";
    }
}
```

`{"memberName":" ","menuName":"라떼","quantity":0,"delivery":{"address":""}}`를 보내면 위반은 세 칸이에요.

| 칸 | 오류 코드 (구체 → 일반) |
|---|---|
| `memberName` | `NotBlank.orderRequest.memberName` → `NotBlank.memberName` → `NotBlank.java.lang.String` → `NotBlank` |
| `quantity` | `Min.orderRequest.quantity` → … → `Min.int` → `Min` |
| `delivery.address` | `NotBlank.orderRequest.delivery.address` → … → `NotBlank` |

① `@NotBlank`는 앞뒤 공백을 지운 뒤 길이가 0이면 거부해요.
② `receiptEmail`이 없으면(`null`) 통과, 있으면 형식을 봐요.
③ `@Valid`가 없으면 `delivery` 안의 `@NotBlank`는 **보지도 않아요**. `@NotNull`은 "배송 정보 자체가 없음"을 막아요.
④ `BindingResult`가 없으면 예외로 끝나요. 응답 형식은 [[06-09_요청_검증|06-09]]·[[06-08_응답_만들기와_ProblemDetail|06-08]]에서 다뤄요.
⑤ 화면(SSR)에서는 `BindingResult`로 받아 폼을 다시 보여 줘요. 바인딩 단계에서 실패한 칸(예: `quantity=두 잔` → `typeMismatch`)은 `SpringValidatorAdapter`가 **제약 오류를 중복으로 만들지 않아요**.

### 5.3 그룹과 메서드 검증 — 서비스 입구 지키기

```java
public interface OnCreate {}
public interface OnUpdate {}

public record MenuRequest(
        @Null(groups = OnCreate.class) @NotNull(groups = OnUpdate.class) Long id,   // ① 상황별 규칙
        @NotBlank(groups = {OnCreate.class, OnUpdate.class}) String name,
        @Positive(groups = {OnCreate.class, OnUpdate.class}) int price) {}

@Service
@Validated                                                     // ② 메서드 검증 대상 표시 (필수)
public class MenuService {

    @Validated(OnCreate.class)                                 // ③ 이 메서드는 OnCreate 그룹
    public Menu create(@Valid MenuRequest request) {
        return new Menu(request.name(), request.price());
    }

    @Validated(OnUpdate.class)
    public Menu update(@Valid MenuRequest request) { /* id로 찾아 변경 */ return null; }

    public Menu findByName(@NotBlank String name) { /* 조회 */ return null; }   // ④ Default 그룹

    public @NotNull Menu findCheapest() { /* 조회 */ return null; }             // ⑤ 반환값 제약
}
```

① 생성 땐 `id`가 없어야(`@Null`), 수정 땐 있어야(`@NotNull`) 해요.
② 클래스 수준 `@Validated`가 있어야 프록시가 생겨요. Boot는 `MethodValidationPostProcessor`를 자동 등록해요.
③ 메서드의 `@Validated`는 **그룹만** 바꿔요. `create(new MenuRequest(7L, "라떼", 5_000))`은 `id`가 있어 `ConstraintViolationException`이에요.
④ 그룹 지정이 없으면 클래스의 `@Validated`(Default)를 따라요. `findByName(" ")`은 호출 **전에** 예외예요.
⑤ `null`을 돌려주면 호출 **뒤에** 예외 — "`null`을 돌려주지 않는다"는 계약이에요.

### 5.4 커스텀 제약과 메시지 국제화

```java
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = CouponCodeValidator.class)           // ① 실행할 검증기
public @interface CouponCode {
    String message() default "{cafe.coupon.code.invalid}";      // ② 메시지 키
    Class<?>[] groups() default {};                             // ③ 명세가 요구하는 세 속성
    Class<? extends Payload>[] payload() default {};
}

public class CouponCodeValidator implements ConstraintValidator<CouponCode, String> {
    private static final Pattern FORMAT = Pattern.compile("CAFE-\\d{4}");

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        return value == null || FORMAT.matcher(value).matches();   // ④ null은 @NotNull의 몫
    }
}

public record CouponApplyRequest(@NotBlank @CouponCode String code) {}
```

```properties
# messages.properties (Spring Boot) — 두 종류의 키
cafe.coupon.code.invalid=쿠폰 번호는 CAFE-0000 형식이에요       # ⑤ 제약 메시지 템플릿 {…}
NotBlank.couponApplyRequest.code=쿠폰 번호를 입력해 주세요       # ⑥ 스프링 오류 코드
typeMismatch.int=숫자를 입력해 주세요
```

① 스프링의 `LocalValidatorFactoryBean`은 `SpringConstraintValidatorFactory`로 검증기를 **빈처럼 생성**해 `@Autowired`도 받게 해요(레퍼런스: "benefit from dependency injection like any other Spring bean").
② `{…}`는 메시지 **키**예요. 명세 관례는 "애노테이션 전체 클래스 이름 + `.message`"예요.
③ 모든 제약이 가져야 하는 세 속성이에요. ④ `null`은 통과(4.2), 필수는 `@NotBlank`의 몫이에요.
⑤ 순수 Hibernate Validator는 `ValidationMessages.properties`에서 찾고, **Spring Boot는 앱의 `MessageSource`로 먼저 풀어요**("The application's `MessageSource` is used when resolving `{parameters}` in constraint messages").
⑥ 화면·에러 응답은 4장 ⑤의 **펼쳐진 코드**로 `MessageSource`를 찾고, 가장 구체적인 키가 이겨요([[03-08_국제화_MessageSource|03-08]]).

> [!example] 🧪 직접 해보기
> 1. 5.1의 `OrderRequest`를 `new OrderRequest("태인", "라떼", 3)`으로 바꿔 `validateObject(…).hasErrors()`를 출력해 보세요(`false`). `failOnError(IllegalArgumentException::new)`도 붙여 보세요.
> 2. Boot 프로젝트(`spring-boot-starter-web` + `spring-boot-starter-validation`)에서 5.2의 API에 위 JSON을 보내고 400 응답 본문의 `errors`(또는 `detail`)를 살펴보세요. 그다음 `messages.properties`에 `NotBlank.orderRequest.memberName=주문자 이름을 입력해 주세요`를 넣고 다시 보내 보세요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`@Email`(또는 `@Size`, `@Pattern`)만 붙이면 빈 값도 막힌다"
> **왜 그렇게 생각하기 쉬울까?** '이메일 칸 검증'이라는 이름이 필수까지 포함하는 것처럼 들려요.
> ✅ **사실**: 대부분의 표준 제약은 **`null`을 통과**시켜요(명세의 예: "an `@Email` constraint will return `true` on a null object"). 필수라면 `@NotBlank @Email`처럼 필수 제약을 **함께** 붙여요.

> [!failure] ❌ 오해 2: "`@Validated(OnCreate.class)`를 쓰면 그룹 없는 제약도 같이 검사된다"
> **왜 그렇게 생각하기 쉬울까?** 그룹이 '추가 규칙'처럼 느껴져요.
> ✅ **사실**: 그룹을 지정하면 **그 그룹만** 검사해요. 그룹 없는 제약은 `Default` 그룹이라 빠져요. `@Validated({OnCreate.class, Default.class})`나 `interface OnCreate extends Default {}`로 함께 보세요(스프링 테스트 코드도 `@Validated({MyGroup.class, Default.class})`를 써요).

> [!failure] ❌ 오해 3: "메서드에 `@Validated`만 붙이면 메서드 검증이 된다"
> **왜 그렇게 생각하기 쉬울까?** 그 메서드를 검증하라는 표시처럼 보여요.
> ✅ **사실**: `@Validated` 자바독: 메서드 수준은 그룹을 바꿀 뿐 "does not serve as a pointcut; a class-level annotation is nevertheless necessary". `MethodValidationPostProcessor`는 `AnnotationMatchingPointcut(Validated.class, true)`로 **클래스**를 골라요.

> [!failure] ❌ 오해 4: "컨트롤러 파라미터에 `@Valid`만 있어도 MVC 메서드 검증이 켜진다"
> **왜 그렇게 생각하기 쉬울까?** 둘 다 '검증'이니까요.
> ✅ **사실**: 레퍼런스: "by itself `@Valid` does not lead to method validation." `@Valid`만 있으면 **그 객체만** 검증(`MethodArgumentNotValidException`)하고, 파라미터에 **제약**(`@NotBlank`, `@Min`)이 붙어야 메서드 검증(`HandlerMethodValidationException`)이 돌아요. 그래서 두 예외를 모두 처리해요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 같은 클래스 안에서 부르면 메서드 검증이 안 된다
> **증상**: 컨트롤러가 부를 땐 막히던 `findByName(" ")`이, 같은 서비스의 다른 메서드가 부르면 그냥 실행돼요.
> **원인**: 메서드 검증은 **프록시**가 해요. `this.findByName()`은 프록시를 거치지 않는 내부 호출이에요. 레퍼런스도 "Method validation relies on AOP Proxies"라며 프록시의 한계를 따르라고 해요.
> **해결**: 검증이 필요한 진입점은 **다른 빈을 통해** 부르거나, 내부 경로에서는 명시적으로 검사해요. 원리는 [[04-06_프록시의_한계와_함정|04-06]]에서 봐요.

> [!warning] ⚠️ 함정 2: 컨트롤러에 클래스 수준 `@Validated`를 붙였더니 400이 500이 됐다
> **증상**: `@PathVariable @Min(1) Long id`를 어기면 400이 아니라 500(`ConstraintViolationException`)이 나요.
> **원인**: 클래스에 `@Validated`가 있으면 **AOP 메서드 검증**이 먼저 돌아 표준 예외를 던져요. MVC 내장 검증(6.1)의 `HandlerMethodValidationException`을 우회한 거예요.
> **해결**: 레퍼런스 권고대로 컨트롤러의 클래스 수준 `@Validated`를 **지워요**. 그룹이 필요하면 파라미터에 `@Validated(OnCreate.class)`를 붙여요.

> [!warning] ⚠️ 함정 3: 업무 규칙을 커스텀 제약에 몰아넣기
> **증상**: 재고를 조회하는 커스텀 제약이 있는데, 동시 주문에서는 검증을 통과하고도 재고가 음수가 돼요.
> **원인**: 검증 시점과 처리 시점이 달라요. "검사 후 처리"는 트랜잭션·락 없이 동시성을 보장하지 못해요.
> **해결**: 상태 의존 규칙은 **서비스에서, 처리와 같은 트랜잭션 안에서** 확인해요([[08-04_트랜잭션_기초_DB관점|08-04]]). 커스텀 제약은 **값만 보고 판단할 수 있는 형식**에 써요.

**베스트 프랙티스**

- **입력은 record + 제약, 업무 규칙은 서비스**(4.7), **필수 + 형식은 조합**(`@NotBlank @Email`).
- **메시지는 키·코드로** — 문구를 애노테이션에 하드코딩하지 말고 `messages.properties`에서 관리해요.
- **두 예외를 함께 처리** — `MethodArgumentNotValidException`과 `HandlerMethodValidationException`을 같은 응답 형식으로([[06-09_요청_검증|06-09]]).
- **서비스 메서드 검증은 '공용 입구'에** — 여러 진입점(API·배치·메시지 소비자)이 공유하는 서비스에 두면 효과가 커요.

---

## 8. 🔴 깊이 파기 — 내부 구현

**Spring Framework 7.0.9 · Boot 4.1.1 소스**로 따라가요.

> [!info]- 🔬 소스 코드로 확인 1 — 위반이 `FieldError`가 되는 곳 `SpringValidatorAdapter` (펼치기)
> `processConstraintViolations()`의 핵심이에요.
> ```java
> if (!failedFields.contains(field)) {                   // 바인딩에 실패한 칸은 건너뜀
>     String errorCode = determineErrorCode(cd);        // 애노테이션 단순 이름: "NotBlank"
>     Object[] errorArgs = getArgumentsForConstraint(errors.getObjectName(), field, cd);
>     String[] errorCodes = bindingResult.resolveMessageCodes(errorCode, field);  // 코드 펼치기
>     bindingResult.addError(new ValidationFieldError(…, errorCodes, errorArgs, violation, this));
> }
> ```
> `getArgumentsForConstraint()`는 첫 인자로 **칸 이름(해석 가능한 메시지)**을, 이어서 애노테이션 속성(`message`·`groups`·`payload` 제외)을 **이름의 알파벳순**으로 넣어요. `@Size(min = 1, max = 10)`이면 `{0}`=칸, `{1}`=max, `{2}`=min이에요 — 레퍼런스 예시 "`Size.person.name=… between {2} and {1} …`"이 이 순서예요.
>
> 📁 `spring-context/.../validation/beanvalidation/SpringValidatorAdapter.java`, `.../LocalValidatorFactoryBean.java`

> [!info]- 🔬 소스 코드로 확인 2 — 메서드 검증 프록시 (펼치기)
> 1. `MethodValidationPostProcessor#afterPropertiesSet()`이 `new AnnotationMatchingPointcut(this.validatedAnnotationType, true)`(**클래스** 애노테이션 기준) + `createMethodValidationAdvice()`로 어드바이저를 만들고, 부모 `AbstractAdvisingBeanPostProcessor`가 프록시를 씌워요([[04-03_스프링_AOP_구조|04-03]]).
> 2. `MethodValidationInterceptor#invoke()`:
>    ```java
>    Class<?>[] groups = determineValidationGroups(invocation);   // 메서드 @Validated → 없으면 클래스
>    violations = this.validationAdapter.invokeValidatorForArguments(target, method, arguments, groups);
>    if (!violations.isEmpty()) { throw new ConstraintViolationException(violations); }
>    Object returnValue = invocation.proceed();
>    violations = this.validationAdapter.invokeValidatorForReturnValue(target, method, returnValue, groups);
>    ```
>    `adaptViolations`가 켜지면 `applyArgumentValidation()`·`applyReturnValueValidation()`이 `MethodValidationException`을 던져요.
>
> 📁 `spring-context/.../beanvalidation/MethodValidationPostProcessor.java`, `.../MethodValidationInterceptor.java`, `.../MethodValidationAdapter.java`, `.../annotation/ValidationAnnotationUtils.java`

> [!info]- 🔬 소스 코드로 확인 3 — MVC가 검증을 부르는 두 길 (펼치기)
> - **파라미터 단위**: `validateIfApplicable()`(`ModelAttributeMethodProcessor`, `AbstractMessageConverterMethodArgumentResolver`)이 `@Valid`·`@Validated` 힌트로 `binder.validate(hints)`를 부르고, 바로 뒤에 `BindingResult`가 없으면 `MethodArgumentNotValidException`을 던져요.
> - **메서드 단위(6.1)**: `HandlerMethod#shouldValidateArguments()`가 참이면 `HandlerMethodValidator`가 `MethodValidationAdapter`로 검증하고 위반은 `HandlerMethodValidationException`이 돼요. 자바독: 클래스에 `@Validated`가 있으면 이 메서드는 `false`를 돌려 "deferring to method validation via AOP proxy"(함정 2의 근거).
>
> 📁 `spring-web/.../method/annotation/ModelAttributeMethodProcessor.java`, `spring-webmvc/.../annotation/AbstractMessageConverterMethodArgumentResolver.java`, `spring-web/.../method/HandlerMethod.java`, `.../method/annotation/HandlerMethodValidationException.java`

> [!info]- 🔬 소스 코드로 확인 4 — Spring Boot 자동 구성 (펼치기)
> `ValidationAutoConfiguration`(Boot 4.1의 `spring-boot-validation` 모듈):
> - 조건: `@ConditionalOnClass(ExecutableValidator.class)` + `@ConditionalOnResource(resources = "classpath:META-INF/services/jakarta.validation.spi.ValidationProvider")` — **구현체가 있어야** 켜져요.
> - `static LocalValidatorFactoryBean defaultValidator(…)`: `@ConditionalOnMissingBean(Validator.class)`, `MessageInterpolatorFactory(applicationContext)`로 만든 보간기 사용 → 내부의 `MessageSourceMessageInterpolator`가 `{키}`를 앱 `MessageSource`로 먼저 풀어요(이 생성자는 Boot 2.6.0부터).
> - `static MethodValidationPostProcessor methodValidationPostProcessor(…)`: `spring.aop.proxy-target-class`(기본 `true`)·`spring.validation.method.adapt-constraint-violations`(기본 `false`)를 읽고, 검증기는 `ObjectProvider`로 **늦게** 받아요(BPP가 일반 빈을 일찍 만들지 않게, [[02-12_컨테이너_확장_포인트|02-12]]).
> - 커스텀 검증기는 `SpringConstraintValidatorFactory#getInstance()`가 `beanFactory.createBean(key)`로 만들어 **의존성 주입**이 돼요.
>
> 📁 `spring-boot-validation/.../autoconfigure/ValidationAutoConfiguration.java`, `spring-boot/.../validation/MessageInterpolatorFactory.java`, `spring-context/.../beanvalidation/SpringConstraintValidatorFactory.java`

> [!info]- 🔬 설계 의도 — 왜 표준 + 어댑터 + 프록시일까 (펼치기)
> - **선언은 표준, 실행은 프레임워크**: 제약을 `jakarta.validation`으로 적으면 JPA·Hibernate·다른 프레임워크와도 같은 규칙을 공유해요. 스프링은 실행 시점(바인딩 직후, 메서드 호출 전후)과 결과 형식(`Errors`·`MessageSourceResolvable`)만 맡아요.
> - **오류를 '코드'로**: 위반을 문자열이 아닌 펼쳐진 코드 + 인자로 바꿔 두면, 국제화와 화면·API 응답 형식을 나중에 자유롭게 고를 수 있어요.
> - **메서드 검증은 AOP의 교과서 사례**: 흩어지는 횡단 관심사를 프록시 하나로 입구에 세워요. 6.1 MVC가 같은 엔진을 AOP 없이 내장한 건 컨트롤러에서 프록시 한계를 피하려는 선택이에요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | Spring 3.0 이전부터 | 스프링 자체 `Validator`·`Errors` | 표준 통합 전부터 있던 코드형 검증 |
> | Spring 3.0 | `LocalValidatorFactoryBean`, `SpringConstraintValidatorFactory` | Bean Validation(JSR-303) 통합, 검증기에 DI |
> | Bean Validation 1.1 | 메서드 검증 표준화 | Boot 문서: "The method validation feature supported by Bean Validation 1.1" |
> | Spring 3.1 | `@Validated`, `MethodValidationPostProcessor`, `MethodArgumentNotValidException` | 그룹 지정, 서비스 메서드 검증 |
> | Bean Validation 2.0 | `@Email`·`@NotEmpty`·`@NotBlank`·`@Positive`·`@PastOrPresent` 등 9개 표준 제약 추가 | 명세 2.3절 "What's new in 2.0" |
> | Jakarta Validation 3.x | `javax.validation` → `jakarta.validation` | Spring 6 / Boot 3부터 jakarta 패키지 ([[01-12_Jakarta_EE와_자바_표준\|01-12]]) |
> | Spring 6.1 | `Validator.forInstanceOf`·`forType`·`validateObject`, `SimpleErrors`, `MethodValidationAdapter`, `MethodValidationException`·`setAdaptConstraintViolations`, MVC 내장 메서드 검증(`HandlerMethodValidationException`) | 코드형 검증 간소화, 파라미터별 오류 결과, AOP 없는 컨트롤러 검증 |
> | Jakarta Validation 3.1 · Spring 7.0 | Jakarta EE 11, Java 17+, record 지원 명확화 / 7.0 최소 기준 "Bean Validation 3.1 (Hibernate Validator 9.0/9.1)" | 이 장의 기준 |
>
> 흐름은 "**코드로 검사(`Validator`) → 애노테이션으로 선언(Bean Validation) → 입구마다 자동 실행(MVC·메서드 검증) → 결과를 구조화(6.1)**"예요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - **형식은 입구(Bean Validation), 규칙은 서비스·도메인, 최후 방어선은 DB.**
> - 대부분의 제약은 `null`을 통과 → 필수는 `@NotNull`/`@NotBlank`와 **조합**.
> - `@Valid` = 중첩 검증 표시(그룹 없음), `@Validated` = 그룹 + 클래스에 붙이면 **메서드 검증 대상**.
> - 메서드 검증은 **프록시**: 내부 호출 우회, 클래스 수준 `@Validated` 필수, 기본 예외 `ConstraintViolationException`.
> - 🔑 **한 문장 암기**: "**스티커(제약)는 데이터에, 검수(실행)는 입구에, 판단(업무 규칙)은 주방에.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[03-05_데이터_바인딩|03-05 바인딩과 BindingResult]], [[04-01_AOP가_필요한_이유|04-01 AOP]], [[02-12_컨테이너_확장_포인트|02-12 BPP]]
- 이 장을 기반으로 하는 개념: [[03-08_국제화_MessageSource|03-08 오류 메시지 국제화]], [[06-09_요청_검증|06-09 요청 검증과 에러 응답]], [[06-10_예외_처리_전략|06-10 예외 처리]], [[04-06_프록시의_한계와_함정|04-06 프록시 함정]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 5.2의 `OrderRequest`에 아래 JSON을 보냈어요. 위반이 나는 칸을 모두 고르세요.

```json
{"memberName":"민지","menuName":"","quantity":21,"receiptEmail":null,"delivery":null}
```

> [!success]- 정답과 해설
> **`menuName`(`NotBlank`), `quantity`(`Max`), `delivery`(`NotNull`)** 세 칸이에요. `menuName`의 `@Size(max = 20)`은 빈 문자열이 범위 안이라 통과해요. `receiptEmail`은 `null`이라 `@Email`을 통과해요. `delivery`는 `null`이라 `@Valid`로 내려갈 대상이 없고 `@NotNull`만 걸려요 — 안쪽 `address` 오류는 생기지 않아요.

**문제 2. (버그 찾기)** 메뉴 수정 API에서 이름을 빈칸으로 보냈는데 검증을 통과했어요. 원인과 해결은?

```java
public record MenuRequest(@NotNull(groups = OnUpdate.class) Long id,
                          @NotBlank String name) {}

@PutMapping("/menus/{id}")
Menu update(@Validated(OnUpdate.class) @RequestBody MenuRequest request) { … }
```

> [!success]- 정답과 해설
> `@NotBlank`에 그룹이 없어 **`Default` 그룹** 소속인데, `@Validated(OnUpdate.class)`는 `OnUpdate` 그룹**만** 검사해요. 고치는 방법은 셋이에요: `@Validated({OnUpdate.class, Default.class})`, `interface OnUpdate extends Default {}`, 또는 `@NotBlank(groups = {OnCreate.class, OnUpdate.class})`처럼 그룹을 명시(5.3).

**문제 3. (설계 선택)** 아래 규칙을 어디서 검증할지 고르세요: (가) 쿠폰 번호는 `CAFE-0000` 형식 (나) 쿠폰은 회원당 한 번만 사용 (다) 주문 금액은 음수가 될 수 없음 (라) 같은 쿠폰 번호가 두 번 발급되면 안 됨

> [!success]- 정답과 해설
> (가) **입력 형식** → `@CouponCode`(5.4). (나) **업무 규칙**(이력 조회) → 서비스, 사용 처리와 같은 트랜잭션 안에서. (다) **도메인 불변식** → `Order` 생성자·메서드. (라) **최후 방어선** → DB `UNIQUE`(서비스 검사만으로는 동시 발급을 못 막아요, [[19-06_동시성_제어_실전|19-06]]).

---

## 12. 🎤 면접 질문

> [!question]- Q. `@Valid`와 `@Validated`의 차이는?
> `@Valid`는 Jakarta Validation 표준 애노테이션으로 해당 객체 검증과 **중첩 객체로의 전파**를 표시하며 그룹을 지정할 수 없습니다. `@Validated`는 스프링 애노테이션으로 **검증 그룹**을 지정할 수 있고, 클래스에 붙이면 `MethodValidationPostProcessor`가 그 빈을 **메서드 검증 프록시**로 감쌉니다. 그래서 중첩 필드에는 `@Valid`를, 그룹이 필요한 파라미터나 서비스 클래스에는 `@Validated`를 씁니다.
>
> ↳ **꼬리 질문**: 메서드에만 `@Validated`를 붙이면? → 그 메서드의 그룹만 바뀔 뿐 프록시가 생기지 않아 검증되지 않습니다. 클래스 수준 `@Validated`가 필요합니다.

> [!question]- Q. 스프링의 메서드 검증은 어떻게 동작하나요?
> `MethodValidationPostProcessor`가 클래스에 `@Validated`가 붙은 빈을 AOP 프록시로 감싸고, `MethodValidationInterceptor`가 호출 전에 파라미터, 호출 후에 반환값을 `ExecutableValidator`로 검증합니다. 위반 시 기본적으로 `ConstraintViolationException`, 6.1부터 설정에 따라 `MethodValidationException`을 던집니다. Spring Boot는 이 후처리기를 자동 등록합니다.
>
> ↳ **꼬리 질문**: 같은 클래스 안에서 호출하면? → 프록시를 거치지 않아 검증되지 않습니다. 다른 빈을 통해 호출하거나 명시적으로 검사해야 합니다.

> [!question]- Q. 검증은 어느 계층에서 해야 하나요?
> 입력 형식(필수, 길이, 패턴)은 컨트롤러 입구에서 Bean Validation으로, 상태 조회가 필요한 업무 규칙(재고, 중복 사용)은 서비스에서 처리와 같은 트랜잭션 안에서, 항상 참이어야 하는 불변식은 도메인 객체 생성자에서, 동시성까지 보장해야 하는 유일성은 DB 제약으로 막습니다. 형식 오류는 400, 업무 규칙 위반은 409·422처럼 응답 의미도 구분됩니다.

---

## ✅ 셀프 체크

- [ ] Jakarta Validation과 Hibernate Validator의 관계를 설명하고, 값의 상태에 맞는 제약(`null` 관례 포함)을 고를 수 있다
- [ ] 스프링 `Validator`와 Bean Validation이 `LocalValidatorFactoryBean`으로 이어지는 구조를 설명할 수 있다
- [ ] `@Valid`와 `@Validated`를 구분하고 그룹으로 생성·수정 규칙을 나눌 수 있다
- [ ] 메서드 검증의 프록시 원리, 내부 호출 함정, 예외 종류를 설명할 수 있다
- [ ] 커스텀 제약·메시지를 만들고 검증 책임을 계층별로 나눌 수 있다

## 📚 참고 자료

- [Spring Framework Reference — Java Bean Validation](https://docs.spring.io/spring-framework/reference/core/validation/beanvalidation.html) — 확인 2026-10-22
- [Spring Framework Reference — Validation Using Spring's Validator Interface](https://docs.spring.io/spring-framework/reference/core/validation/validator.html) — 확인 2026-10-22
- [Spring Framework Reference — Web MVC Validation](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-validation.html) — 확인 2026-10-22
- [Spring Boot Reference — Validation](https://docs.spring.io/spring-boot/reference/io/validation.html) — 확인 2026-10-22
- [Jakarta Validation 3.1](https://jakarta.ee/specifications/bean-validation/3.1/) · [명세 문서](https://jakarta.ee/specifications/bean-validation/3.1/jakarta-validation-spec-3.1.html) — 확인 2026-10-22
- [Hibernate Validator 9.0 Reference](https://docs.hibernate.org/validator/9.0/reference/en-US/html_single/) — 확인 2026-10-22
- [Spring Framework 7.0 Release Notes](https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.0-Release-Notes) — Bean Validation 3.1 기준선, 확인 2026-10-22
- 소스 대조 · 실행: `spring-framework` v7.0.9 — `Validator`, `SimpleErrors`, `SpringValidatorAdapter`, `LocalValidatorFactoryBean`, `SpringConstraintValidatorFactory`, `MethodValidationPostProcessor`, `MethodValidationInterceptor`, `ValidationAnnotationUtils`, `HandlerMethod` (5.1은 소스로 컴파일해 실행) / `spring-boot` v4.1.1 — `ValidationAutoConfiguration`, `MessageInterpolatorFactory`

---

⬅️ 이전: [[03-05_데이터_바인딩|03-05 데이터 바인딩]] · 🗺 [[03-00_코어_핵심_기능_개요|파트 지도]] · ➡️ 다음: [[03-07_SpEL|03-07 SpEL]]
