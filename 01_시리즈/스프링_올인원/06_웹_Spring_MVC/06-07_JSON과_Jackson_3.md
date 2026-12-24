---
id: "06-07"
title: "JSON 다루기: Jackson 3 완전 정복"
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

# 06-07. JSON 다루기: Jackson 3 완전 정복

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 날짜 포맷·null 처리·다형 타입은 어떻게 제어할까?
>
> 이 장을 마치면,
> - Jackson 3에서 바뀐 패키지·불변 `JsonMapper`·언체크 예외·기본값을 **설명할 수 있어요**
> - `spring.jackson.*`·`JsonMapperBuilderCustomizer`·애노테이션 중 설정을 둘 곳을 **고를 수 있어요**
> - 날짜·시간대·null·이름 전략·알 수 없는 속성을 원하는 모양으로 **제어할 수 있어요**
> - `@JsonTypeInfo`로 다형 타입을 받고, 클래스 이름 기반 다형성이 왜 위험한지 **설명할 수 있어요**
> - `@JsonView`·`@JacksonComponent`로 응답을 다듬고, 엔티티 직접 반환 같은 함정을 **찾아 고칠 수 있어요**
>
> ⏱ 40분 · 난이도 🟡 실무 · 선수 지식: [[06-06_HttpMessageConverter|06-06 HttpMessageConverter]], [[06-04_요청_데이터_받기|06-04 요청 데이터 받기]] · 📌 기준 Spring Framework 7.0 · Boot 4.1 (확인 2026-11-05)

> **한 줄 요약**: JSON 모양은 **Boot가 만든 `JsonMapper` 빈 하나**가 정해요. 앱 전체 규칙은 `spring.jackson.*`와 `JsonMapperBuilderCustomizer`로, 타입별 예외는 `@JsonFormat`·`@JsonInclude`·`@JsonView`·`@JsonTypeInfo` 같은 애노테이션으로 선언해요. Boot 4는 **Jackson 3**라 패키지·기본값이 바뀌었어요.

🗺 **지금 어디쯤?** `웹` › `06 Spring Web MVC` › **JSON 다루기** — 앞 장에서 **Jackson 컨버터가 뽑히는 지점**을 봤어요. 이 장에서는 그 안의 매퍼가 객체를 **어떤 모양의 JSON으로** 바꾸는지 제어하고, 다음 장에서는 그 JSON을 담는 응답(`ResponseEntity`·상태 코드·`ProblemDetail`)을 설계해요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **직렬화 / 역직렬화(serialization / deserialization)** | 자바 객체 → JSON 글자 / JSON 글자 → 자바 객체. 응답을 쓸 때가 직렬화, `@RequestBody`를 읽을 때가 역직렬화 |
| **Jackson** | 스프링이 기본으로 쓰는 JSON 라이브러리. 3.x부터 패키지가 `tools.jackson`이에요 |
| **매퍼(mapper) · `JsonMapper`** | 변환 규칙을 모두 들고 실제 변환을 하는 객체. `ObjectMapper`의 JSON 전용 하위 타입이에요 |
| **빌더 · 불변(immutable)** | 설정을 모아 `build()`로 완성품을 만드는 방식 / 만든 뒤 못 바꾸는 성질 |
| **기능 플래그(feature)** | `SerializationFeature.INDENT_OUTPUT`처럼 켜고 끄는 동작 스위치 |
| **ISO-8601** | `2026-11-05T09:30:00+09:00`처럼 날짜·시간을 쓰는 국제 표준 문자열 |
| **이름 전략(naming strategy)** | 자바 `menuName`을 JSON `menu_name`(snake_case)처럼 바꾸는 규칙 |
| **다형 타입(polymorphic type)** | 한 자리에 여러 하위 타입(카드 결제·포인트 결제)이 올 수 있는 것. JSON 안의 **타입 ID**로 구분해요 |
| **JSON 뷰(JSON View)** | 같은 객체에서 상황(손님용·점주용)에 맞는 필드만 골라 쓰는 기능 |
| **언체크 예외(unchecked exception)** | `RuntimeException` 계열. `try`나 `throws`를 강제하지 않아요 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**의 첫 메뉴 API는 JSON을 문자열로 이어 붙였어요.

```java
// 손으로 만든 JSON (읽기용 예시)
String json = "{\"menuName\":\"" + menu.name() + "\",\"price\":" + menu.price()
        + ",\"orderedAt\":\"" + order.orderedAt() + "\"}";        // ①
```

① 메뉴 이름에 `"`가 들어가면 JSON이 깨지고, 필드가 늘 때마다 이 줄을 고쳐야 했어요. 요청 JSON 읽기는 더 어려웠어요.

Jackson을 넣자 변환은 자동이 됐지만, 이번엔 **기본 규칙이 팀 규칙과 달라서** 고생했어요.

1. **날짜** — Jackson 2 맨 기본은 `LocalDateTime`을 모듈 없이 못 쓰고, 모듈을 넣으면 `[2026,11,5,9,30]` 배열이었어요.
2. **null·이름** — 앱 팀은 `"description":null`을 빼 달라, 프론트 팀은 `menu_name`(snake_case)으로 달라고 해요.
3. **결제 수단** — 카드·포인트 결제 JSON은 필드가 달라요. 한 엔드포인트로 받고 싶어요.
4. **노출** — 점주용 원가(`costPrice`)가 손님 응답에도 섞여 나가요.
5. **업그레이드** — Boot 4로 올렸더니 필드 순서가 바뀌고, `quantity`를 빼먹은 주문이 400이 됐어요.

**해결 아이디어**: 규칙은 **매퍼 한 곳**에 모으고, 타입마다 다른 부분은 **애노테이션으로 선언**하자. 컨트롤러는 객체만 돌려줘요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 주문서를 주방 언어로 바꾸는 **통역사**(`HttpMessageConverter`, [[06-06_HttpMessageConverter|06-06]])는 **번역 지침서**(`JsonMapper`)를 들고 일해요. 지침서 표지에는 본사가 정한 **매장 공통 규칙**(`spring.jackson.*`)이 적혀 있어요. "날짜는 `2026-11-05T09:30` 꼴로", "빈 칸은 옮기지 말 것", "이름은 밑줄로 이어 쓰기" 같은 것들이에요.
>
> 특정 주문서 칸에는 **포스트잇 메모**(애노테이션)가 붙어 있어요. "이 칸은 손님용 영수증엔 옮기지 마세요(`@JsonView`)"처럼요. 포스트잇이 표지 규칙보다 우선해요. 결제 주문서는 맨 위 "결제 수단" 칸을 보고 **카드용·포인트용 양식 중 하나**를 골라요(`@JsonTypeInfo`). 정해진 양식 목록 안에서만이에요.
>
> **비유와 실제가 다른 점**: 지침서는 **인쇄된 책**이라 고치려면 새 판을 찍어요(`rebuild()`). 매장에 **한 권**(`@Primary JsonMapper` 빈)뿐이라 모든 컨트롤러와 `RestClient`가 같은 걸 봐요. 손님이 적어 낸 양식 이름대로 아무 양식이나 찍어 주는 통역사는 위험해요(4.4).

---

## 4. 🟢 핵심 개념과 동작 원리

```mermaid
flowchart LR
    A["컨트롤러가 돌려준<br>MenuDetail 객체"] --> B["JacksonJsonHttpMessageConverter<br>(06-06에서 선택)"]
    B --> C["JsonMapper 빈<br>(불변)"]
    P["spring.jackson.*<br>JsonMapperBuilderCustomizer<br>JacksonModule 빈"] -.->|"시작할 때 한 번"| C
    D["타입의 애노테이션<br>@JsonProperty · @JsonView …"] -.->|"타입을 처음 볼 때"| C
    C --> E["JSON 응답 본문"]
```

1. **시작할 때 조립** — Boot가 `JsonMapper.Builder`에 프로퍼티·커스터마이저·모듈 빈을 적용하고 `build()`해서 **불변 `JsonMapper` 빈 하나**를 만들어요.
2. **컨버터에 꽂기** — 그 매퍼로 `JacksonJsonHttpMessageConverter`를 만들어 MVC와 `RestClient` 양쪽에 넣어요.
3. **요청마다** — 컨버터가 매퍼에서 `ObjectReader`·`ObjectWriter`를 꺼내 써요. 메서드의 `@JsonView`는 이때 **힌트**로 넘어가요.
4. **타입마다** — 매퍼는 클래스를 처음 볼 때 애노테이션을 읽어 직렬화기를 만들고 캐시해요. 애노테이션이 전역 규칙보다 우선해요.

### 4.1 Jackson 3에서 바뀐 것

| 바뀐 것 | Jackson 2 | Jackson 3 |
|---|---|---|
| 그룹 · 패키지 | `com.fasterxml.jackson.core` · `com.fasterxml.jackson.databind` | `tools.jackson.core` · `tools.jackson.databind` |
| 애노테이션 | `com.fasterxml.jackson.annotation` | **그대로**(2.x jar 공유). 단 `@JsonSerialize`·`@JsonDeserialize`·`@JsonNaming`은 `tools.jackson.databind.annotation`으로 |
| 매퍼 | `new ObjectMapper()` 뒤 `configure()`로 **언제든 변경** | `JsonMapper.builder()…build()` 뒤 **불변**. 바꾸려면 `rebuild()` |
| 예외 | `JsonProcessingException extends IOException`(체크) | `JacksonException extends RuntimeException`(언체크) |
| `java.time`·`Optional`·생성자 파라미터 이름 | 별도 모듈 3개(jsr310·jdk8·parameter-names) | **databind에 내장** |
| 직렬화기 | `JsonSerializer`·`JsonDeserializer`·`SerializerProvider` | `ValueSerializer`·`ValueDeserializer`·`SerializationContext` |

Jackson 3.0은 2025년 10월, 첫 장기 지원(LTS) 줄은 3.1이에요. Boot 4.1.1은 3.1.5(+`jackson-annotations` 2.21)를 써요.

### 4.2 기본값이 바뀐 것 — 실행으로 확인

| 항목 | Jackson 2 맨 기본 | Boot 3 (Jackson 2) | **Boot 4 = Jackson 3 기본** |
|---|---|---|---|
| `LocalDateTime` 쓰기 | 모듈 없으면 예외, 있으면 `[2026,11,5,9,30]` | `"2026-11-05T09:30:00"` | `"2026-11-05T09:30:00"` |
| `java.util.Date` 쓰기 | `1793838600000` | `"…00.000+00:00"` | `"…00.000Z"` |
| 알 수 없는 속성 | 예외 | 무시 | 무시 |
| 일반 클래스의 속성 순서 | 선언 순 | 선언 순 | **알파벳 순** (record는 선언 순 그대로) |
| `int`에 null·누락 | `0` | `0` | **예외 → 400** |
| enum 쓰기·읽기 | `name()` | `name()` | **`toString()`** |
| 값 뒤에 남는 글자(`{…}}`) | 무시 | 무시 | **예외** |
| `@JsonView` 없는 속성 | 뷰에 포함 | 제외 | 제외 |
| 필드 없는 객체 | 예외 | 예외 | `{}` |
| `Object` 필드 + 클래스 이름 타입 ID | 허용 | 허용 | **거부** |

Boot 3 열은 Boot 4.1.1에 `spring.jackson.use-jackson2-defaults=true`를 켜서 재현했어요(마지막 행만 Jackson 2.21.5로 확인, 호환 모드에서도 거부). 날짜가 ISO 문자열인 건 Boot 3도 같았어요. Boot 3 사용자에게 **새로 보이는 변화는 굵은 행**이에요.

### 4.3 어디서 제어할까 — 세 층

| 층 | 범위 | 언제 |
|---|---|---|
| `spring.jackson.*` 프로퍼티 | 앱 전체 | 이름 전략·null 제외·시간대·기능 플래그처럼 **프로퍼티가 있는 것** |
| `JsonMapperBuilderCustomizer` 빈 | 앱 전체 | 프로퍼티가 없는 설정(타입별 형식, 믹스인, 타입 검증기). Boot 자체 커스터마이저는 순서 0 |
| 애노테이션 | 타입 · 필드 | 그 타입만 다르게. 전역 규칙보다 우선 |

자주 쓰는 `spring.jackson.*` 프로퍼티예요. 대소문자와 `-`·`_`는 느슨한 바인딩이 맞춰 줘요([[05-07_외부_설정과_우선순위|05-07]]).

- `property-naming-strategy: SNAKE_CASE` · `default-property-inclusion: non_null`(또는 `non_empty` 등)
- `time-zone: Asia/Seoul` — 지정하지 않으면 **UTC**(JVM 시간대가 아니에요)
- `serialization.*`·`deserialization.*`·`mapper.*`·`datatype.datetime.*`·`datatype.enum.*` — 기능 플래그
- `json.read.*`·`json.write.*` — JSON 전용(예: `json.read.allow-single-quotes`)
- `read.*`·`write.*` (**4.1 신규**) — JSON·XML·CBOR 공통(예: `read.strict-duplicate-detection`)
- `use-jackson2-defaults: true` — 4.2 표의 Boot 3 열과 같은 기본값

애노테이션은 대부분 `com.fasterxml.jackson.annotation` 패키지예요.

| 애노테이션 | 하는 일 |
|---|---|
| `@JsonProperty("menu_id")` | 이 속성의 JSON 이름 |
| `@JsonIgnore` · `@JsonIgnoreProperties(ignoreUnknown = true)` | 이 속성 빼기 · 이 타입만 모르는 속성 무시 |
| `@JsonFormat(pattern = "yyyy-MM-dd HH:mm", timezone = "Asia/Seoul")` | 날짜·숫자의 모양 |
| `@JsonInclude(NON_NULL)` · `NON_EMPTY` | null이면 · null이거나 비어 있으면 쓰지 않기 |
| `@JsonView(MenuView.Public.class)` | 이 뷰가 켜졌을 때만 쓰기 |
| `@JsonTypeInfo` + `@JsonSubTypes` | 다형 타입 ID와 허용 목록 |

record는 따로 할 일이 없어요. 컴포넌트 이름이 속성 이름이고 표준 생성자로 역직렬화하며, 컴포넌트의 애노테이션도 먹혀요(`@JsonProperty("menu_id") long id` → `{"menu_id":7}` 실행 확인).

### 4.4 다형 타입과 보안

`@JsonTypeInfo`는 JSON 안의 **타입 ID**를 보고 어느 하위 타입으로 만들지 정해요. ID를 정하는 방식이 핵심이에요.

- `Id.NAME` — `"method":"card"`처럼 **논리 이름**을 써요. 이름은 `@JsonSubTypes`의 **닫힌 목록**에서만 찾아요. 없는 이름이면 400이에요.
- `Id.CLASS` — `["java.util.ArrayList", …]`처럼 **클래스 이름**을 데이터에 써요. 요청자가 고른 클래스를 Jackson이 만들어 줘요.

`Id.CLASS`에 `Object` 같은 넓은 타입이 겹치면, 생성자나 setter에 부작용이 있는 클래스(가젯)를 골라 원격 코드 실행까지 갈 수 있어요. Jackson 2 시절 이런 CVE가 줄줄이 나와 2.10에 **타입 검증기**(`PolymorphicTypeValidator`)가 생겼어요. Jackson 3는 애노테이션 방식에도 기본 검증기를 걸어 `Object`·`Serializable` 같은 **넓은 기반 타입을 거부**해요. 자바 직렬화의 같은 문제는 [[24-03_역직렬화_취약점과_Log4Shell|자바 24-03]]에 있어요.

Jackson 3는 **sealed 타입**의 `permits` 목록도 하위 타입 목록으로 써요. `@JsonSubTypes`가 없으면 단순 클래스 이름(`"FixedCoupon"`)이 ID예요.

---

## 5. 🟡 코드로 보기

> 5.1은 순수 Jackson 3 프로그램, 5.2\~5.3은 `spring-boot-starter-webmvc` 하나인 Boot 4.1.1 앱이에요. 5.2\~5.3의 `package`·`import`는 생략했어요.

### 5.1 최소 예제 — Jackson 3 맨손으로

```java
import java.time.LocalDateTime;
import tools.jackson.databind.SerializationFeature;               // 3.x 패키지
import tools.jackson.databind.exc.MismatchedInputException;
import tools.jackson.databind.json.JsonMapper;

public class Jackson3Basics {
    public static class Receipt {                                   // 선언 순서 menu → amount → orderedAt
        public String menu = "라떼";
        public int amount = 5000;
        public LocalDateTime orderedAt = LocalDateTime.of(2026, 11, 5, 9, 30);
    }
    public record OrderLine(String menu, int quantity) {}

    public static void main(String[] args) {                        // throws 절이 없어요
        JsonMapper mapper = JsonMapper.builder().build();            // ①
        System.out.println(mapper.writeValueAsString(new Receipt())); // ②
        System.out.println(mapper.readValue(                         // ③
                "{\"menu\":\"라떼\",\"quantity\":2,\"memo\":\"얼음 적게\"}", OrderLine.class));
        try {
            mapper.readValue("{\"menu\":\"라떼\"}", OrderLine.class); // ④
        } catch (MismatchedInputException e) {
            System.out.println(e.getOriginalMessage());
        }
        JsonMapper pretty = mapper.rebuild()                         // ⑤
                .enable(SerializationFeature.INDENT_OUTPUT).build();
        System.out.println(mapper == pretty);
        System.out.println(mapper.isEnabled(SerializationFeature.INDENT_OUTPUT));
    }
}
// 출력 (jackson-databind 3.1.5, JDK 21):
// {"amount":5000,"menu":"라떼","orderedAt":"2026-11-05T09:30:00"}
// OrderLine[menu=라떼, quantity=2]
// Cannot map `null` into type `int` (set `DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES` to 'false' to allow)
// false
// false
```

① 빌더로 만들어요. 모듈 등록 없이 `java.time`이 돼요.
② ISO 날짜, **알파벳 순** 속성이에요. Jackson 2.21.5(+`JavaTimeModule`)는 `{"menu":"라떼","amount":5000,"orderedAt":[2026,11,5,9,30]}`이었어요.
③ 모르는 `memo`는 버려요. Jackson 2 맨 기본은 `UnrecognizedPropertyException`이었어요.
④ `int quantity`가 **없으면 실패**해요. Jackson 2는 `0`을 넣었어요.
⑤ `rebuild()`는 설정을 복사한 **새 빌더**라 원래 매퍼는 그대로예요. 예외가 언체크라 `try`도 강제되지 않아요.

### 5.2 Boot 4.1 기본 출력 — 날짜와 시간대

```java
record TimeSample(LocalDate releasedOn, LocalDateTime brewedAt, OffsetDateTime orderedAt,
                  Instant paidAt, Duration brewTime, Date legacyDate) {}
record PickupRequest(OffsetDateTime pickupAt) {}

@RestController
class TimeController {
    @GetMapping("/time")
    TimeSample time() {
        Instant paid = Instant.parse("2026-11-05T00:30:00Z");
        return new TimeSample(LocalDate.of(2026, 11, 5), LocalDateTime.of(2026, 11, 5, 9, 30),
                OffsetDateTime.parse("2026-11-05T09:30:00+09:00"), paid, Duration.ofSeconds(90), Date.from(paid));
    }

    @PostMapping("/pickups")
    String pickup(@RequestBody PickupRequest request) { return request.pickupAt().toString(); }  // ①
}
```

```text
# 기본
GET  /time    → {"releasedOn":"2026-11-05","brewedAt":"2026-11-05T09:30:00","orderedAt":"2026-11-05T09:30:00+09:00",
                 "paidAt":"2026-11-05T00:30:00Z","brewTime":"PT1M30S","legacyDate":"2026-11-05T00:30:00.000Z"}
POST /pickups {"pickupAt":"2026-11-05T09:30:00+09:00"} → 2026-11-05T00:30Z
# use-jackson2-defaults=true → legacyDate만 "…00.000+00:00"
# time-zone=Asia/Seoul       → legacyDate "2026-11-05T09:30:00.000+09:00", /pickups → 2026-11-05T09:30+09:00
```

① 읽은 값을 그대로 찍어 봐요. **`+09:00`로 보냈는데 UTC(`00:30Z`)로** 들어왔어요. `DateTimeFeature.ADJUST_DATES_TO_CONTEXT_TIME_ZONE`(기본 켜짐)이 매퍼 시간대로 맞추기 때문이에요(7장 함정 3).

`LocalDate`·`LocalDateTime`은 그대로, `Instant`는 늘 `Z`, `Duration`은 ISO 기간(`PT1M30S`)이에요. `spring.jackson.time-zone`은 `java.util.Date`와 오프셋 있는 타입의 **변환 기준**에만 영향을 줘요.

### 5.3 실무 예제 — Spring Café API 규칙 세우기

```yaml
# application.yml
spring:
  jackson:
    property-naming-strategy: SNAKE_CASE           # ① menuName → menu_name
    default-property-inclusion: non_null           # ② null 속성은 쓰지 않기
    time-zone: Asia/Seoul                          # ③ Date·오프셋 변환 기준
    deserialization:
      fail-on-unknown-properties: true             # ④ 모르는 속성이면 400
```

```java
// 결제 — 한 엔드포인트, 두 모양
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "method")                 // ⑤
@JsonSubTypes({
    @JsonSubTypes.Type(value = CardPayment.class, name = "card"),
    @JsonSubTypes.Type(value = PointPayment.class, name = "point")
})
sealed interface PaymentRequest permits CardPayment, PointPayment {}
record CardPayment(long orderId, String cardNumber, int installments) implements PaymentRequest {}
record PointPayment(long orderId, int points) implements PaymentRequest {}

// 메뉴 — 손님용·점주용 뷰
class MenuView { interface Public {} interface Admin extends Public {} }
record MenuDetail(@JsonView(MenuView.Public.class) String menuName,
                  @JsonView(MenuView.Public.class) int price,
                  @JsonView(MenuView.Admin.class) int costPrice,
                  String supplier) {}                                            // ⑥ 뷰 표시 없음

// 회원 — 전화번호 가리기
record PhoneNumber(String value) {}
record JoinRequest(String name, PhoneNumber phone) {}
@JsonInclude(JsonInclude.Include.NON_EMPTY)                                     // ⑦
record MemberResponse(String name, String grade, PhoneNumber phone, String nickname, List<String> coupons) {}

@JacksonComponent                                                               // ⑧
class PhoneNumberJson {
    static class Serializer extends ValueSerializer<PhoneNumber> {
        @Override
        public void serialize(PhoneNumber phone, JsonGenerator gen, SerializationContext ctxt) {
            String v = phone.value();
            gen.writeString(v.substring(0, 4) + "****" + v.substring(8));       // 010-****-5678
        }
    }
    static class Deserializer extends ValueDeserializer<PhoneNumber> {
        @Override
        public PhoneNumber deserialize(JsonParser p, DeserializationContext ctxt) {
            String d = p.getString().replaceAll("[^0-9]", "");
            if (d.length() != 11)
                return (PhoneNumber) ctxt.handleWeirdStringValue(PhoneNumber.class, p.getString(), "11자리가 아니에요");
            return new PhoneNumber(d.substring(0, 3) + "-" + d.substring(3, 7) + "-" + d.substring(7));
        }
    }
}

@Configuration(proxyBeanMethods = false)
class CafeJacksonConfig {
    @Bean
    JsonMapperBuilderCustomizer longIdAsString() {                              // ⑨
        JsonFormat.Value asString = JsonFormat.Value.forShape(JsonFormat.Shape.STRING);
        return builder -> builder
                .withConfigOverride(Long.class, o -> o.setFormat(asString))
                .withConfigOverride(long.class, o -> o.setFormat(asString));
    }
}
// 컨트롤러(생략): GET /menus/{id}엔 @JsonView(MenuView.Public.class), GET /admin/menus/{id}엔 Admin.class
```

```text
POST /payments {"method":"card","order_id":7,"card_number":"1234-5678","installments":3} → 카드 결제: 주문 7, 3개월
POST /payments {"method":"bitcoin","order_id":9} → [400] Could not resolve type id 'bitcoin' as a subtype of `cafe.PaymentRequest`: known type ids = [card, point]
GET  /menus/1       → {"menu_name":"라떼","price":5000}
GET  /admin/menus/1 → {"menu_name":"라떼","price":5000,"cost_price":1800}
GET  /members/1     → {"name":"태인","grade":"VIP","phone":"010-****-5678"}
POST /members {"name":"민지","phone":"0109876"} → [400] … from String "0109876": 11자리가 아니에요
GET  /orders/1      → {"order_id":"1234567890123456789","menu_name":"라떼","quantity":2}
POST /orders {"memberName":"태인","menuName":"라떼","quantity":2} → [400] Unrecognized property "memberName" (class cafe.OrderRequest), not marked as ignorable
```

① 요청·응답 **양쪽**에 적용돼 요청도 `order_id`로 보내요.
② null만 빼요. 빈 리스트 `[]`는 남아요.
③ 읽은 오프셋 값이 `+09:00`로 유지되고, 오류 응답의 `timestamp`도 `+09:00`가 됐어요.
④ 기본(무시)이면 camelCase 요청이 **조용히 null**이 돼요(6장 오해 2). 켜 두니 400과 함께 문제 속성이 로그에 남았어요.
⑤ 타입 ID는 `method`의 **논리 이름**이고, 목록 밖 이름은 400이에요. sealed라 컨트롤러는 `switch`로 빠짐없이 나눠요.
⑥ `@JsonView`가 없는 `supplier`는 **어느 뷰에도 안 나와요**(`DEFAULT_VIEW_INCLUSION` 꺼짐). 뷰 없는 메서드에선 4개가 다 나왔어요.
⑦ 이 타입만 null과 빈 값(`nickname`, `coupons`)을 빼요. 애노테이션이 전역 `non_null`보다 우선해요.
⑧ `@JacksonComponent`(옛 `@JsonComponent`)는 `@Component`라 스캔되고, 안쪽 클래스까지 등록돼요. 역직렬화가 `PhoneNumber[value=010-9876-5432]`로 정규화했고, `handleWeirdStringValue`로 실패를 알리면 400이에요.
⑨ 프로퍼티에 없는 설정은 커스터마이저로 해요. JavaScript `Number`는 2^53을 넘는 정수를 정확히 못 담아 큰 ID는 문자열로 내보내요.

> [!example] 🧪 직접 해보기
> 1. `@JsonSubTypes`를 지우고 sealed만 남겨 보세요. `"method":"CardPayment"`는 200, `"card"`는 `known type ids = [CardPayment, PointPayment]`로 400이에요.
> 2. `--spring.jackson.use-jackson2-defaults=true`로 띄우고 `quantity` 없는 주문을 보내면 400 대신 `"quantity":0`이 와요.
> 3. `"menuName"`이 두 번 든 요청은 기본으로 **뒤 값**(`모카`)이 이겨요. `--spring.jackson.read.strict-duplicate-detection=true`면 `Duplicate Object property "menuName"`으로 400이에요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "Boot 4로 올리면 날짜가 숫자 배열에서 ISO 문자열로 바뀐다"
> **왜 그렇게 생각하기 쉬울까?** Jackson 3의 대표 변화가 `WRITE_DATES_AS_TIMESTAMPS` 기본값 `false`라서요.
> ✅ **사실**: Boot는 2.0부터 이 기능을 꺼서 **원래 ISO 문자열**이었어요(Boot 2.0 마이그레이션 가이드). Boot 3 → 4의 날짜 변화는 `java.util.Date`의 `+00:00` → `Z` 정도이고, 더 큰 변화는 4.2 표의 굵은 행이에요.

> [!failure] ❌ 오해 2: "모르는 속성은 무시되니 클라이언트가 이름을 틀려도 안전하다"
> **왜 그렇게 생각하기 쉬울까?** 400이 안 나서요.
> ✅ **사실**: 틀린 이름은 무시되고 **그 자리가 null**로 남아요. camelCase 앱에 snake_case로 보냈더니 `{"memberName":null,"menuName":null,"quantity":2}`로 200이었어요. 스프링은 Jackson 2 시절부터 이 기능을 꺼 왔어요. 공개 API면 무시가 맞지만, 주문·결제처럼 틀리면 안 되는 입력은 `fail-on-unknown-properties: true`나 검증([[06-09_요청_검증|06-09]])으로 막아요.

> [!failure] ❌ 오해 3: "`@JsonTypeInfo`는 보안 구멍이라 쓰면 안 된다"
> **왜 그렇게 생각하기 쉬울까?** Jackson 역직렬화 CVE 소식이 대부분 "다형 타입"과 함께 나왔어요.
> ✅ **사실**: 위험한 건 **데이터가 클래스 이름을 고르는** 방식(`Id.CLASS`, `activateDefaultTyping`)이에요. `Id.NAME` + 닫힌 목록은 목록 밖 이름을 400으로 거절해요. `Object` 필드에 `Id.CLASS`를 붙이고 `["java.util.ArrayList",[1,2]]`를 보내 보니 Jackson 2.21.5는 그대로 만들었고, Jackson 3는 `InvalidDefinitionException`으로 거부했어요(Boot에선 500).

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: JPA 엔티티를 응답으로 그대로 반환
> **증상**: 주문 조회가 가끔 느려지거나, 양방향 연관에서 `Document nesting depth (501) exceeds the maximum allowed (500…)`로 500이에요([[09-06_연관관계_기초|09-06]] 실행 확인).
> **원인**: 직렬화는 getter를 **끝까지 따라가요**. 양방향 참조는 무한 중첩, 지연 로딩은 추가 쿼리나 예외가 돼요([[09-10_프록시와_지연_로딩|09-10]], [[09-16_OSIV|09-16]]). 엔티티를 고치면 **API도 바뀌고** 내부 값이 새기도 해요.
> **해결**: 응답은 **record DTO**로 만들어요. `@JsonIgnore` 땜질은 DB 모델과 API 계약을 한 클래스에 묶어요.

> [!warning] ⚠️ 함정 2: Boot 4로 올린 뒤 "필드 누락"이 400
> **증상**: 예전엔 `quantity`를 빼면 `0`이던 주문이 400이에요. 로그는 `Cannot map null into type int`예요.
> **원인**: Jackson 3는 `FAIL_ON_NULL_FOR_PRIMITIVES`가 켜져 **null과 누락 모두** 원시 타입에 넣지 않아요.
> **해결**: 선택 값이면 `Integer`로 받아 기본값을 정하고, 필수면 지금 동작이 맞아요([[06-09_요청_검증|06-09]]). 옛 동작은 `spring.jackson.deserialization.fail-on-null-for-primitives=false`예요.

> [!warning] ⚠️ 함정 3: `+09:00`로 받은 시각이 UTC로 바뀜
> **증상**: 픽업 시각 `09:30+09:00`을 저장했다 보여 주니 `00:30Z`, 손님 화면엔 "새벽 0시 30분"이에요.
> **원인**: `ADJUST_DATES_TO_CONTEXT_TIME_ZONE`이 읽을 때 오프셋을 매퍼 시간대(기본 UTC)로 바꿔요. 순간은 같지만 표시용 오프셋은 사라져요.
> **해결**: 내부는 `Instant`로 다루고 화면에서 바꾸는 게 원칙이에요. 오프셋을 보존하려면 `spring.jackson.datatype.datetime.adjust-dates-to-context-time-zone=false`(실행: `09:30+09:00` 유지)나 시간대 별도 필드예요. 더 많은 사례는 [[08-09_시간대_버그_사례집|자바 08-09]]에 있어요.

> [!warning] ⚠️ 함정 4: 매퍼를 직접 만들거나 `ObjectMapper` 빈으로 바꾸기
> **증상**: 서비스에서 직접 만든 매퍼엔 snake_case가 안 먹어요. `ObjectMapper` 빈을 정의해도 응답이 그대로예요.
> **원인**: Boot 설정은 **Boot가 만든 빈**에만 들어가고, 자동 구성은 `JsonMapper` 빈이 있을 때만 물러나요.
> **해결**: `JsonMapper`를 **주입**해서 쓰고, 변형이 필요하면 주입받은 `JsonMapper.Builder`(프로토타입 빈)나 `rebuild()`로 만들어요. 통째로 바꾸려면 `@Primary JsonMapper` 빈을 정의하되, 그러면 `spring.jackson.*`이 전부 꺼져요.

**베스트 프랙티스**

- **API 계약은 요청·응답 record DTO로** — 엔티티와 분리해요.
- **이름 전략·null 규칙은 전역 한 번** — 클래스마다 `@JsonProperty`를 흩뿌리지 않아요.
- **시각은 `Instant`·`OffsetDateTime`, 표시 형식은 클라이언트에서** — `@JsonFormat(pattern)`은 레거시 연동 때만.
- **업그레이드 뒤엔 JSON 스냅샷 테스트**로 순서·enum 변화를 잡아요([[11-06_웹_계층_테스트|11-06]]).

---

## 8. 🔴 깊이 파기 — 내부 구현

**Boot 4.1.1 · Framework 7.0.9 · jackson-databind 3.1.5 소스**로 따라가 볼게요.

> [!info]- 🔬 소스 코드로 확인 1 — Boot가 `JsonMapper`를 조립하는 순서 (펼치기)
> `JacksonAutoConfiguration`은 `JsonFactory` → **프로토타입** `JsonMapper.Builder`(커스터마이저 빈을 `orderedStream()` 순으로 적용) → `@Primary @ConditionalOnMissingBean JsonMapper jacksonJsonMapper(builder)` 순으로 빈을 만들어요. 프로퍼티를 적용하는 건 순서 0인 `StandardJsonMapperBuilderCustomizer`이고, `AbstractMapperBuilderCustomizer#customize()`는 ① `use-jackson2-defaults`면 `configureForJackson2()` + Boot 3식 끄기 3개(`WRITE_DATES_AS_TIMESTAMPS`·`FAIL_ON_UNKNOWN_PROPERTIES`·`DEFAULT_VIEW_INCLUSION`) ② `findAndAddModules()` ③ 포함 규칙·시간대 ④ 기능 플래그 ⑤ 날짜 형식·이름 전략 ⑥ `JacksonModule` 빈 순이에요. 호환 모드가 **맨 앞**이라 개별 프로퍼티가 이겨요.
>
> 컨버터는 `JacksonHttpMessageConvertersConfiguration`이 `preferred-json-mapper`가 `jackson`(기본)일 때 서버·클라이언트 빌더 모두에 `withJsonConverter(new JacksonJsonHttpMessageConverter(this.jsonMapper))`로 넣어요.
>
> 📁 `module/spring-boot-jackson/.../JacksonAutoConfiguration.java`, `module/spring-boot-http-converter/.../JacksonHttpMessageConvertersConfiguration.java`

> [!info]- 🔬 소스 코드로 확인 2 — 컨버터 안: 뷰 힌트와 예외 번역 (펼치기)
> `AbstractJacksonHttpMessageConverter#readJavaType()`은 `mapper.readerFor(javaType)`에 `JSON_VIEW_HINT`가 있으면 `withView()`를 붙여 읽어요. 예외는 두 갈래로 번역해요.
> ```java
> catch (InvalidDefinitionException ex) { throw new HttpMessageConversionException("Type definition error: " + ex.getType(), ex); }
> catch (JacksonException ex) { throw new HttpMessageNotReadableException("JSON parse error: " + ex.getOriginalMessage(), ex, inputMessage); }
> ```
> 앞은 타입 정의 문제라 500, 뒤는 입력 문제라 400이에요. 그래서 모르는 타입 ID·원시 null은 400, 검증기가 거부한 `Object` 기반 타입은 **500**이었어요. 쓰기는 힌트의 뷰로 `mapper.writerWithView(jsonView)`를 써요.
>
> 뷰 힌트는 `JsonViewResponseBodyAdvice#determineWriteHints()`가 메서드의 `@JsonView`(클래스 **하나**만 허용)를 `Map`으로 넘긴 거예요. Jackson 2 방식인 `MappingJacksonValue` 래퍼는 `canWrite()`에서 `UnsupportedOperationException("MappingJacksonValue is not supported, use hints instead")`라 500이었어요(레퍼런스의 예제는 Jackson 2 컨버터용).
>
> 📁 `spring-web/.../converter/AbstractJacksonHttpMessageConverter.java`, `spring-webmvc/.../annotation/JsonViewResponseBodyAdvice.java`

> [!info]- 🔬 소스 코드로 확인 3 — Jackson 3의 다형 타입 방어와 호환 모드 (펼치기)
> - `MapperBuilder`: `DEFAULT_TYPE_VALIDATOR = new DefaultBaseTypeLimitingValidator()`. `isUnsafeBaseType()`(`Object`·`Serializable`·`Closeable`·`Cloneable`·`javax.sql.DataSource` 등)이면 "denies resolution of all subtypes of base type …"로 막아요. 허용 목록은 `BasicPolymorphicTypeValidator`로 만들어요.
> - `JacksonAnnotationIntrospector#findSubtypes()`: `@JsonSubTypes`가 없고 `clazz.isSealed()`면 `findSubtypesByPermittedSubclasses()`로 permits 목록을 `NamedType`으로 바꿔요(3.0 신규).
> - `MapperBuilder#configureForJackson2()`: 날짜·기간 타임스탬프 켬, `FAIL_ON_NULL_FOR_PRIMITIVES`·`FAIL_ON_TRAILING_TOKENS` 끔, `FAIL_ON_UNKNOWN_PROPERTIES` 켬, enum `toString` 끔, 알파벳 정렬 끔, `FAIL_ON_EMPTY_BEANS` 켬 등이에요. **타입 검증기는 그대로**라 호환 모드에서도 `Object` + `Id.CLASS`는 거부됐어요(실행 확인).
>
> 📁 `jackson-databind` 3.1.5 `cfg/MapperBuilder.java`, `jsontype/DefaultBaseTypeLimitingValidator.java`, `introspect/JacksonAnnotationIntrospector.java`

> [!info]- 🔬 소스 코드로 확인 4 — `@JacksonComponent` 등록과 설계 의도 (펼치기)
> `JacksonComponentModule`(Jackson `SimpleModule`, 빈)의 `afterPropertiesSet()` → `registerJacksonComponents()`가 부모 빈 팩토리까지 `getBeansWithAnnotation(JacksonComponent.class)`를 모아요. 빈이 `ValueSerializer`·`ValueDeserializer`·`KeyDeserializer`면 바로, **안쪽 구체 클래스**는 `BeanUtils.instantiateClass()`로 만들어 등록해요. 대상 타입은 제네릭에서 읽어요(`ResolvableType…resolveGeneric()`). 안쪽 클래스는 빈이 아니라 **주입을 못 받으니**, 의존성이 필요하면 바깥 클래스 자체를 직렬화기로 만들어요.
>
> **설계 의도**: Jackson 2에선 공유 `ObjectMapper`에 누가 `configure()`를 부르면 앱 전체가 바뀌었어요. 빌더로 굳히면 "설정은 시작할 때 한 번"이 타입으로 강제돼요. 기본값도 "조용히 넘어가면 비싼 버그"(원시 null·뒤따르는 토큰·넓은 다형 타입)는 실패로, 스프링이 이미 바꿔 쓰던 값(모르는 속성 무시)은 라이브러리 기본으로 옮겼어요.
>
> 📁 `module/spring-boot-jackson/.../JacksonComponentModule.java`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | Boot 2.0 (2018) | `WRITE_DATES_AS_TIMESTAMPS` 기본 끔 | Boot 앱의 날짜는 이때부터 ISO 문자열 |
> | Jackson 2.10 (2019-09) | `PolymorphicTypeValidator`, `activateDefaultTyping(ptv, …)` | 다형 역직렬화 CVE 대응 |
> | Jackson 2.12 (2020-11) | record 지원 | 생성자 기반 DTO |
> | Jackson 2.15 (2023-04) | `StreamReadConstraints`(길이·중첩 한도) | 악성 입력 방어 |
> | **Jackson 3.0** (2025-10) | `tools.jackson`, 불변 매퍼, 언체크 예외, 내장 `java.time`, 기본값 변경, sealed 하위 타입 | 메이저 전환. 3.1(2026-02)이 첫 LTS |
> | **Framework 7.0** (2025-11) | `JacksonJsonHttpMessageConverter`, 뷰는 힌트로. `MappingJackson2HttpMessageConverter`·`Jackson2ObjectMapperBuilder`·`MappingJacksonValue`는 deprecated(삭제 예정) | Jackson 2는 이행용 |
> | **Boot 4.0** (2025-11) | `spring-boot-jackson` 모듈, `JsonMapper` 빈, `@JacksonComponent`·`@JacksonMixin`·`JsonMapperBuilderCustomizer`로 이름 변경, `use-jackson2-defaults`, 모듈 전부 자동 등록, JSON 전용 `read.*`·`write.*` → `json.read.*`·`json.write.*`, deprecated `spring-boot-jackson2`(`spring.jackson2.*`) | Jackson 3 전환 |
> | **Boot 4.1** | `read.*`·`write.*`가 **형식 공통** 기능으로 다시 등장, `factory.constraints.*`, `JsonFactoryBuilderCustomizer`, 빈을 쓰는 `HandlerInstantiator` | 세밀한 한도·확장 |
>
> 같은 `spring.jackson.read.*`라도 Boot 3에선 JSON 전용, 4.0에선 없음, 4.1에선 형식 공통이에요. 업그레이드 절차는 [[16-08_부트_3에서_4_마이그레이션|16-08]]에서 다뤄요.

**Jackson 2와 같이 살기**는 세 단계예요. ① Jackson 3로 가되 Boot 3처럼 → `use-jackson2-defaults`. ② Jackson 2 코드를 당장 못 바꿈 → `spring-boot-jackson2` + `spring.http.converters.preferred-json-mapper=jackson2`. ③ Jackson 2 전용 라이브러리 → 패키지가 달라 공존해요(BOM이 2.21.5도 관리). 애노테이션은 같아 한 DTO를 두 매퍼가 읽어요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - JSON 모양은 **불변 `JsonMapper` 빈 하나**가 정해요. 전역은 `spring.jackson.*`·커스터마이저, 타입별은 애노테이션.
> - Jackson 3: `tools.jackson`(애노테이션은 그대로), 빌더·`rebuild()`, 언체크 예외, 내장 `java.time`.
> - Boot 3 → 4: 일반 클래스 **알파벳 순**, 원시 null·누락 **400**, enum **`toString()`**. 되돌리려면 `use-jackson2-defaults`.
> - 날짜는 ISO·UTC, 읽은 오프셋은 매퍼 시간대로. 모르는 속성은 무시(틀린 이름 = 조용한 null).
> - 다형 입력은 `Id.NAME` + 닫힌 목록(sealed). 넓은 타입 + 클래스 이름은 Jackson 3가 거부.
> - 🔑 **한 문장 암기**: "**지침서는 한 권, 표지는 프로퍼티, 예외는 포스트잇, 양식은 목록 안에서만.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[06-06_HttpMessageConverter|06-06 컨버터 선택]], [[06-04_요청_데이터_받기|06-04 @RequestBody]], [[05-05_자동_구성의_원리|05-05 자동 구성]]
- 이 장을 기반으로 하는 개념: [[06-08_응답_만들기와_ProblemDetail|06-08 응답과 ProblemDetail]] → [[06-09_요청_검증|06-09 요청 검증]] → [[07-02_RestClient|07-02 RestClient(같은 매퍼)]] → [[16-08_부트_3에서_4_마이그레이션|16-08 Boot 4 마이그레이션]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** Boot 4.1 기본 설정에서 아래 객체를 반환하면 응답 JSON은?

```java
enum Category { COFFEE, TEA; @Override public String toString() { return name().toLowerCase(); } }
class MenuCard {
    public String name = "라떼";
    public Integer price = 5000;
    public Category category = Category.COFFEE;
    public String description = null;
}
```

> [!success]- 정답과 해설
> `{"category":"coffee","description":null,"name":"라떼","price":5000}`이에요(실행 확인). 일반 클래스라 **알파벳 순**, enum은 `toString()`, null은 기본 포함이에요. `use-jackson2-defaults=true`면 `{"name":"라떼","price":5000,"category":"COFFEE","description":null}`이었어요. 이 enum은 이제 `"COFFEE"`로 **못 읽어요**(`not one of the values accepted for Enum class: [tea, coffee]`). 이름을 고정하려면 상수에 `@JsonProperty("COFFEE")`를 붙여요.

**문제 2. (버그 찾기)** `property-naming-strategy=SNAKE_CASE`와 `default-property-inclusion=non_null`을 켰어요. 옛 앱이 `{"memberName":"태인","menuName":"라떼","quantity":2}`를 보내자 서버는 200으로 `{"quantity":2}`를 돌려줬고, 주문은 이름 없이 저장됐어요. 왜일까요?

> [!success]- 정답과 해설
> 이름 전략은 **읽기에도** 적용돼 서버는 `member_name`을 기다려요. `memberName`은 모르는 속성이라 **조용히 무시**돼 두 필드가 null이 됐고, 응답에선 `non_null`이 그 null마저 지워 문제가 숨었어요(실행 확인). `fail-on-unknown-properties: true`로 400을 내고(5.3 ④), 필수 필드는 검증으로 막아요([[06-09_요청_검증|06-09]]). 이행 기간엔 `@JsonAlias("memberName")`으로 두 이름을 다 받을 수 있어요.

**문제 3. (설계 선택)** 쿠폰 발급 요청이 정액·정률·증정 세 종류예요. A: `Id.CLASS`로 클라이언트가 `"@class":"cafe.FixedCoupon"`을 보냄. B: `Id.NAME` + sealed 인터페이스. C: 종류별 엔드포인트 3개. 무엇을 고를까요?

> [!success]- 정답과 해설
> **B**가 기본 선택이에요. 논리 이름이라 패키지를 바꿔도 API가 안 깨지고, 목록 밖 값은 400, sealed라 `switch` 누락은 컴파일 오류예요. **A**는 내부 클래스 이름이 API에 새고, 기반 타입이 넓어지면 4.4의 위험이 생겨요(Jackson 3는 `Object` 같은 넓은 타입만 막아 줘요). **C**는 종류마다 검증·권한이 크게 다를 때 맞아요. 문서([[06-20_API_문서화|06-20]])는 단순해지지만 공통 처리가 흩어져요.

---

## 12. 🎤 면접 질문

> [!question]- Q. Spring Boot 4에서 Jackson 3로 바뀌며 무엇이 달라졌나요?
> 패키지가 `tools.jackson`으로 바뀌었고(애노테이션만 예전 패키지), 매퍼는 빌더로 만드는 불변 `JsonMapper`, 예외는 언체크, `java.time`은 내장이 됐습니다. Boot 사용자에게는 일반 클래스 속성의 알파벳 정렬, 원시 타입 null·누락 시 400, enum의 `toString()` 사용이 눈에 띄고, `@JsonComponent`는 `@JacksonComponent`가 됐습니다.
>
> ↳ **꼬리 질문**: 당장 감당이 안 되면? → `use-jackson2-defaults=true`로 Boot 3식 기본값을 쓰고, Jackson 2 코드가 남았다면 deprecated `spring-boot-jackson2`로 이행 기간을 버팁니다.

> [!question]- Q. 응답 JSON의 날짜 형식과 시간대는 어떻게 제어하나요?
> 기본은 ISO-8601 문자열, 매퍼 시간대는 UTC입니다. 앱 전체는 `spring.jackson.time-zone`·`datatype.datetime.*`, 필드 하나는 `@JsonFormat`으로 바꿉니다. 읽은 `OffsetDateTime`은 매퍼 시간대로 조정되니 오프셋이 필요하면 조정을 끄거나 시간대를 따로 받습니다.
>
> ↳ **꼬리 질문**: 서버 내부 시각 타입은? → 순간은 `Instant`로 다루고, 보여 줄 때 지역 시간대로 바꿉니다.

> [!question]- Q. 다형 타입 역직렬화는 왜 위험하고, 어떻게 안전하게 쓰나요?
> JSON이 클래스 이름을 고르면(`Id.CLASS`, 기본 타이핑) 공격자가 부작용 있는 클래스를 만들게 할 수 있어 원격 코드 실행 CVE가 반복됐습니다. 논리 이름(`Id.NAME`)과 닫힌 목록(`@JsonSubTypes`·sealed)을 쓰면 목록 밖은 거절됩니다. 클래스 이름이 꼭 필요하면 `BasicPolymorphicTypeValidator`로 허용 패키지를 적습니다.
>
> ↳ **꼬리 질문**: 모르는 타입 ID와 거부된 기반 타입의 응답 차이는? → 앞은 `HttpMessageNotReadableException`으로 400, 뒤는 `InvalidDefinitionException`이라 500입니다.

> [!question]- Q. `@JsonView`와 용도별 DTO 중 무엇을 쓰나요?
> 필드는 같고 노출 범위만 다르면 `@JsonView`가 편합니다. 다만 뷰 표시가 없는 필드는 뷰가 켜지면 빠지고, 뷰가 늘수록 한 클래스가 여러 API 계약을 떠안으니 모양이 달라지면 DTO를 나눕니다. 엔티티는 어느 쪽이든 직접 내보내지 않습니다.

---

## ✅ 셀프 체크

- [ ] Jackson 3의 패키지·불변 `JsonMapper`·언체크 예외와, Boot 3 → 4에서 보이는 기본값 변화를 설명할 수 있다
- [ ] 설정을 `spring.jackson.*`·`JsonMapperBuilderCustomizer`·애노테이션 중 어디에 둘지 고를 수 있다
- [ ] 날짜·시간대·null·snake_case·알 수 없는 속성 처리를 설정하고 그 결과를 예측할 수 있다
- [ ] `@JsonTypeInfo(use = NAME)` + sealed로 다형 입력을 받고, 클래스 이름 기반 방식의 위험을 설명할 수 있다
- [ ] `@JsonView`·`@JacksonComponent`로 응답을 다듬고, 엔티티 직접 반환·매퍼 직접 생성 같은 함정을 고칠 수 있다

## 📚 참고 자료

- [Spring Boot Reference — JSON](https://docs.spring.io/spring-boot/reference/features/json.html) · [Customize the Jackson JsonMapper](https://docs.spring.io/spring-boot/how-to/spring-mvc.html#howto.spring-mvc.customize-jackson-jsonmapper) — 확인 2026-11-05
- [Spring Framework Reference — Jackson JSON](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-methods/jackson.html) — 확인 2026-11-05
- Spring Boot 위키: [4.0 Migration Guide](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide) · [4.1 Release Notes](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.1-Release-Notes) · [2.0 Migration Guide](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-2.0-Migration-Guide)의 Jackson 절 — 확인 2026-11-05
- [Jackson 3 Migration Guide](https://github.com/FasterXML/jackson/blob/main/jackson3/MIGRATING_TO_JACKSON_3.md) — 확인 2026-11-05
- 소스 대조: `spring-boot` v4.1.1 — `JacksonAutoConfiguration`, `JacksonProperties`, `JacksonComponentModule`, `JacksonHttpMessageConvertersConfiguration`, `Jackson2AutoConfiguration` / `spring-framework` v7.0.9 — `AbstractJacksonHttpMessageConverter`, `JsonViewResponseBodyAdvice`, `AbstractMappingJacksonResponseBodyAdvice`, `Jackson2ObjectMapperBuilder`·`MappingJacksonValue` / `jackson-databind` 3.1.5 — `MapperBuilder`, `DefaultBaseTypeLimitingValidator`, `JacksonAnnotationIntrospector` / Maven Central 릴리스 날짜
- 실행 확인: `Jackson3Basics`, Jackson 2.21.5 대 3.1.5 비교(4.2 표 전부·시간대 조정), Boot 앱의 기본·`use-jackson2-defaults`·5.3 설정 응답, `read.strict-duplicate-detection`, `MappingJacksonValue`, 문제 1·2 (Boot 4.1.1 · JDK 21)

---

⬅️ 이전: [[06-06_HttpMessageConverter|06-06 HttpMessageConverter와 콘텐츠 협상]] · 🗺 [[06-00_Spring_MVC_개요|파트 지도]] · ➡️ 다음: [[06-08_응답_만들기와_ProblemDetail|06-08 응답 만들기]]
