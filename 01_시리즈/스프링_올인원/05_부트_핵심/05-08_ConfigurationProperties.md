---
id: "05-08"
title: "@ConfigurationProperties: 타입 안전 설정"
part: "05 Spring Boot 핵심"
track: "부트"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-11-05
versions: "Spring Framework 7.0 · Spring Boot 4.1 (예제는 Boot 4.1.1 · JDK 21에서 실행 확인)"
tags: [spring, spring/boot]
---

# 05-08. @ConfigurationProperties: 타입 안전 설정

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 흩어진 @Value 대신 설정을 객체로 다루려면?
>
> 이 장을 마치면,
> - `@Value`와 `@ConfigurationProperties`의 차이를 **설명하고 상황에 맞게 고를 수 있어요**
> - record 생성자 바인딩과 세터 바인딩을 구분하고 **등록 방법을 고를 수 있어요**
> - 중첩·List·Map·`Duration`·`DataSize`로 설정 구조를 **설계하고 기본값을 정할 수 있어요**
> - `@Validated`로 잘못된 설정을 시작 시점에 막고, 실패 보고서를 읽어 **원인을 고칠 수 있어요**
> - configuration processor로 IDE 자동 완성을 켜고, 4.0 `@ConfigurationPropertiesSource`가 필요한 경우를 **설명할 수 있어요**
>
> ⏱ 40분 · 난이도 🟡 실무 · 선수 지식: [[05-07_외부_설정과_우선순위|05-07 외부 설정]], [[03-05_데이터_바인딩|03-05 데이터 바인딩]] · 📌 기준 Spring Framework 7.0 · Boot 4.1 (확인 2026-11-05)

> **한 줄 요약**: `@ConfigurationProperties`는 **한 프리픽스 아래의 키 묶음을 타입 있는 객체 하나로 바인딩**해 빈으로 만들어요. 이름 표기는 느슨하게 맞추고, 문자열은 `Duration`·`DataSize`·컬렉션으로 바꾸고, `@Validated`면 검증까지 해서 **잘못된 설정은 앱이 뜨기 전에** 실패해요.

🗺 **지금 어디쯤?** `스프링 부트` › `05 Spring Boot 핵심` › **@ConfigurationProperties** — 앞 장에서 설정 값이 어디서 오고 무엇이 이기는지 봤어요. 이 장에서는 그 값을 **타입 있는 객체로 받는 법**을 보고, 다음 장에서는 설정으로 가장 많이 조절하는 **로깅**을 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **프리픽스(prefix)** | 키 묶음의 공통 앞부분. `cafe.payment`면 `cafe.payment.*`가 한 객체로 들어가요 |
| **바인딩(binding)** | 이름 = 문자열 꾸러미를 객체의 필드·생성자 인자에 **꽂아 넣는 일** ([[03-05_데이터_바인딩\|03-05]]) |
| **생성자 바인딩(값 객체)** | 생성자 인자로 값을 넣어 **불변 객체**를 만드는 방식. record가 대표예요 |
| **JavaBean 바인딩** | 기본 생성자로 만든 뒤 **세터**로 값을 넣는 방식 |
| **느슨한 바인딩(relaxed binding)** | `connect-timeout`·`connectTimeout`·`CONNECTTIMEOUT`을 같은 이름으로 봐 주는 규칙 |
| **정규 형식(canonical form)** | 느슨한 바인딩의 기준 표기. **소문자 케밥**(`connect-timeout`) |
| **설정 메타데이터** | 어떤 키가 있고 타입·설명·기본값이 무엇인지 적은 JSON. IDE 자동 완성의 재료 |
| **애노테이션 프로세서** | 컴파일할 때 함께 돌며 코드를 읽어 파일을 만드는 javac 플러그인 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**는 결제 대행사(PG)와 연동해요. 처음에는 주소·제한 시간·재시도 횟수를 쓰는 곳마다 `@Value`로 꺼냈어요([[03-01_Environment와_프로파일|03-01]]).

```java
PaymentClient(@Value("${cafe.payment.base-url}") String baseUrl,
              @Value("${cafe.payment.connect-timeout:3000}") long connectTimeoutMs,   // ① 단위는 이름으로만
              @Value("${cafe.payment.retry.max-attempts:3}") int maxAttempts) { … }

RefundService(@Value("${cafe.payment.base-url}") String baseUrl,                     // ② 같은 키를 또
              @Value("${cafe.payment.retry.maxAttempts:3}") int maxAttempts) { … }   // ③ 표기가 다름
```

1. **키 문자열이 흩어져요** — ②처럼 같은 키를 여러 곳에 적어, 이름을 바꾸면 전부 찾아야 해요.
2. **표기가 어긋나도 조용해요** — ③은 파일의 `max-attempts`를 **못 찾고** 기본값 3으로 돌아요(5.1에서 확인).
3. **단위가 약속일 뿐이에요** — ①에 누가 `3s`를 쓰면 변환 오류예요.
4. **검증할 자리도, 키 목록도 없어요** — 재시도 0회를 막으려면 생성자마다 `if`를 쓰고, IDE는 어떤 키가 있는지 몰라요.

**해결 아이디어**: `cafe.payment.*`를 **설정 전용 클래스 하나**로 선언하고, 이름 맞추기·변환·검증·문서화는 프레임워크에 맡기자. 쓰는 쪽은 객체를 **주입만** 받아요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 본사 게시판(`Environment`)에 메모가 잔뜩 붙어 있어요. `@Value`는 직원마다 **메모를 직접 떼어 가는** 방식이라, 제목을 조금만 다르게 읽어도 못 찾고 단위는 각자 짐작해요.
>
> `@ConfigurationProperties`는 매니저가 메모를 **양식이 정해진 '결제 설정 카드' 한 장**에 옮겨 적어 건네는 방식이에요. 칸마다 형식(시간·용량·목록)이 있고, 출근 전에 **검수**(`@Validated`)해서 이상한 값이 있으면 매장을 열지 않아요. 카드 양식 목록(메타데이터)이 있어 메모를 쓰는 사람도 칸을 미리 알아요.
>
> **비유와 실제가 다른 점**: 카드는 **매장을 열 때 한 번** 만들어져요. 실행 중에 설정을 바꿔도 다시 써지지 않아요(실행 중 갱신은 [[20-03_Spring_Cloud_Config|20-03]]). 그리고 카드에 **없는 칸의 메모는 조용히 버려요** — 오타 키가 에러 없이 무시되는 이유예요(7장 함정 3).

---

## 4. 🟢 핵심 개념과 동작 원리

```mermaid
flowchart LR
    A["① 등록<br>스캔 · @Enable… · @Bean"] --> B{"② 쓸 생성자가 있나?"}
    B -->|"있음 (record 등)"| C["③ 빈을 만들 때<br>생성자 인자로 바인딩"]
    B -->|"없음"| D["③ 만든 직후<br>후처리기가 세터로 바인딩"]
    C --> E{"④ @Validated?"}
    D --> E
    E -->|"위반"| X["시작 실패 + 원인 보고서"]
    E -->|"통과 · 없음"| F["⑤ 일반 빈처럼 주입"]
```

1. **등록** — 설정 클래스는 그냥은 빈이 아니에요. 스캔이나 `@EnableConfigurationProperties(…)`가 설계도를 올려요.
2. **방식 결정** — 바인딩에 쓸 생성자가 있으면 **생성자 바인딩**, 없으면 **세터 바인딩**(4.2).
3. **바인딩** — Boot의 `Binder`가 프리픽스 아래 키를 찾아 이름을 맞추고 타입을 바꿔 넣어요. 생성자 방식은 빈을 **만드는 순간**, 세터 방식은 **만든 직후 초기화 전**이에요.
4. **검증** — `@Validated`면 제약을 검사해, 어기면 앱이 **시작하지 않고** 어느 키가 왜 틀렸는지 찍어요.
5. **주입** — 완성된 객체는 평범한 싱글톤 빈이에요.

### 4.1 `@Value`와 무엇이 다를까

| 기준 | `@Value("${…}")` | `@ConfigurationProperties` |
|---|---|---|
| 단위 | 키 **하나** (Framework 코어 기능) | 프리픽스 아래 **묶음** (Boot 기능) |
| 느슨한 바인딩 | **제한적** — 키를 정규 형식으로 적을 때만 | 지원 |
| 메타데이터(IDE 자동 완성) | 없음 | 지원 (5.5) |
| SpEL(`#{…}`) | 지원 ([[03-07_SpEL\|03-07]]) | **평가 안 함** (자바독: "SpEL expressions are not evaluated") |

Boot 문서는 "자기 컴포넌트용 키는 `@ConfigurationProperties` POJO로 묶으라"고 권해요. 검증(`@Validated`)도 이쪽만 돼요. 값 안의 `${…}`는 두 방식 모두 풀려요.

### 4.2 두 가지 바인딩 방식 — 생성자 vs 세터

| | 생성자 바인딩 (`VALUE_OBJECT`) | JavaBean 바인딩 (`JAVA_BEAN`) |
|---|---|---|
| 모양 | record, `final` 필드 + 생성자 | 기본 생성자 + getter/setter |
| 불변 | ✅ | ❌ |
| 기본값 | 파라미터에 `@DefaultValue("…")` | 필드 초기값 |
| 등록 | **스캔·`@EnableConfigurationProperties`만** | 어떤 방법이든 (`@Bean`·`@Component` 포함) |
| 쓰는 곳 | 내 설정 클래스 (기본 선택) | 수정할 수 없는 서드파티 클래스 (5.4) |

바인딩 생성자 판정 규칙(`DefaultBindConstructorProvider`): ① `@ConstructorBinding` 생성자 → ② `@Autowired` 생성자가 있으면 **안 함** → ③ 파라미터 있는 생성자가 하나뿐이면 그것 → ④ 여럿이면 `private`이 아닌 것이 하나뿐일 때만. record는 ③이에요([[01-06_제네릭_람다_모던_자바|01-06]]). 파라미터 이름이 곧 키라 `-parameters` 옵션이 필요한데 Boot 부모 POM·Gradle 플러그인이 켜 줘요. 예약어 키는 `@Name("import")`로 받아요.

### 4.3 등록 방법

| 방법 | 쓰는 곳 | 생성자 바인딩 |
|---|---|:-:|
| `@ConfigurationPropertiesScan` | 메인 클래스. 그 패키지 아래를 스캔 | ✅ |
| `@EnableConfigurationProperties(X.class)` | 자동 구성·조건부 등록 ([[05-11_커스텀_자동_구성과_스타터\|05-11]]) | ✅ |
| `@Bean` 메서드 + `@ConfigurationProperties` | 서드파티 클래스 | ❌ |
| `@Component` + `@ConfigurationProperties` | 다른 빈 주입이 꼭 필요한 예외 | ❌ |

앞의 두 방법은 빈 이름을 `프리픽스-클래스전체이름`(`cafe.payment-cafe.payment.PaymentProperties`)으로 지어요. `@ConfigurationPropertiesScan`은 `@SpringBootApplication`에 **들어 있지 않아요**(2.2.1에서 뺌, [[05-04_SpringBootApplication_해부|05-04]]).

### 4.4 이름 맞추기 — 느슨한 바인딩 요약

`record PaymentProperties(Duration connectTimeout)`의 `connectTimeout`에는 아래가 모두 들어가요.

| 표기 | 비고 |
|---|---|
| `cafe.payment.connect-timeout` | **케밥 — 파일에 권장** |
| `cafe.payment.connectTimeout` · `cafe.payment.connect_timeout` | 카멜 · 밑줄 |
| `CAFE_PAYMENT_CONNECTTIMEOUT` | 대문자 — **환경 변수에 권장** |

- **프리픽스는 반드시 케밥**이에요. `"cafe.couponPolicy"`는 시작 시 "Configuration property name 'cafe.couponPolicy' is not valid"로 실패해요(실행 확인).
- **Map 키에 `.`·`/`가 있으면** `"[/menu]"`처럼 대괄호로 감싸야 보존돼요(YAML은 따옴표까지).
- 환경 변수 이름 규칙(점 → `_`, 대시 제거, 목록은 `_0_`)과 소스 간 우선순위는 [[05-07_외부_설정과_우선순위|05-07]]에서 다뤄요.

### 4.5 타입 변환 — 문자열이 객체가 되기까지

| 필드 타입 | 설정 값 예 | 결과 |
|---|---|---|
| 중첩 객체 | `retry.max-attempts: 4` | `Retry[maxAttempts=4, …]` |
| `List`·`Set`·배열 | `visa, master` 또는 YAML 목록 | 쉼표로 나누고 앞뒤 공백 제거 |
| `Map<String, T>` | `merchants.gangnam.id: M-001` | 키 `gangnam` → 값 객체 |
| `enum` | `local-debit` | `LOCAL_DEBIT` — 대소문자·`-`·`_` 무시 |
| `Duration` | `2s`, `PT1.5S`, `500ms`, `1m` | 숫자만 쓰면 **밀리초** (`@DurationUnit`로 변경) |
| `DataSize` | `512KB`, `10MB` | 숫자만 쓰면 **바이트** (`@DataSizeUnit`) |

내 타입(예: `Money`)은 `Converter` 빈에 `@ConfigurationPropertiesBinding`을 붙여 받아요. 설정 바인딩은 MVC와 **다른 변환 서비스**를 써요([[03-04_타입_변환|03-04]]). 같은 `List`가 여러 설정 파일에 있으면 이긴 쪽으로 **통째 교체**되고, `Map`은 키 단위로 **합쳐져요**.

### 4.6 기본값과 검증

- **생성자 바인딩의 기본값**은 `@DefaultValue("3s")`예요. 값이 하나도 없는 중첩 record는 `null`이지만, **빈 `@DefaultValue`를** 붙이면 기본값 객체가 들어가요.
- **기본값은 `Environment`에 없어요.** 객체 안에만 있어서 `@Value`나 조건([[02-14_Conditional과_조건부_빈|02-14]])에서는 안 보여요.
- **검증**은 클래스에 `@Validated`, 필드에 `@NotNull`·`@Min` 같은 제약을 달아요(`spring-boot-starter-validation` 필요). 중첩 객체까지 내려가려면 그 필드에 **`@Valid`가** 있어야 해요(3.4부터). 제약 자체와 `@Valid`·`@Validated`의 차이는 [[03-06_검증_Validation|03-06]]에서 다뤄요.

---

## 5. 🟡 코드로 보기

> Boot 4.1.1(`spring-boot-starter` + `spring-boot-starter-validation`) · JDK 21에서 실행했어요. `package`·`import`는 생략했고, 출력은 해당 줄만 발췌했어요.

### 5.1 최소 예제 — record 하나와 스캔

```java
@SpringBootApplication
@ConfigurationPropertiesScan                                   // ① 설정 클래스 스캔
public class CafeApplication { /* main 생략 */ }

/**
 * 매장 기본 정보.
 * @param name 매장 이름
 * @param maxTables 최대 테이블 수
 */
@ConfigurationProperties("cafe.shop")                          // ② 프리픽스
public record ShopProperties(String name, @DefaultValue("20") int maxTables) {}   // ③

@Component
public class ShopRunner implements ApplicationRunner {
    private final ShopProperties shop;
    private final String kebab, camel;

    public ShopRunner(ShopProperties shop,                     // ④ 평범한 빈처럼 주입
                      @Value("${cafe.shop.max-tables:없음}") String kebab,
                      @Value("${cafe.shop.maxTables:없음}") String camel) {   // ⑤
        this.shop = shop; this.kebab = kebab; this.camel = camel;
    }

    public void run(ApplicationArguments args) {
        System.out.println(shop);
        System.out.println("@Value 케밥 키 = " + kebab + ", 카멜 키 = " + camel);
    }
}
// application.yml: cafe.shop.name: 스프링 카페 강남점, cafe.shop.max-tables: 12
// 출력:
// ShopProperties[name=스프링 카페 강남점, maxTables=12]
// @Value 케밥 키 = 12, 카멜 키 = 없음
```

① 이게 없으면 `ShopProperties`는 빈이 아니에요(6장 오해 1). ② 프리픽스는 케밥으로 적어요.
③ 생성자가 하나라 **생성자 바인딩**이에요. 키가 없으면 20이고, 자바독 `@param`은 5.5에서 메타데이터 설명이 돼요.
④ 쓰는 쪽은 키 문자열을 몰라요. ⑤ 2장의 ③과 같은 실수예요. `@Value`는 **케밥으로 적을 때만** 다른 표기를 찾아 줘서, 카멜 키는 `max-tables`를 못 찾았어요.

### 5.2 Spring Café 실무 — 결제 설정 묶음

```java
/**
 * 결제 대행사(PG) 연동 설정.
 * @param connectTimeout 연결 제한 시간
 * (나머지 @param 생략)
 */
@Validated                                                                       // ①
@ConfigurationProperties("cafe.payment")
public record PaymentProperties(
        @NotNull URI baseUrl,
        @DefaultValue("3s") Duration connectTimeout,
        @DurationUnit(ChronoUnit.SECONDS) @DefaultValue("5") Duration readTimeout,   // ②
        @Valid @DefaultValue Retry retry,                                         // ③
        @DefaultValue("1MB") DataSize maxReceiptSize,
        @DefaultValue("VISA,MASTER") List<CardBrand> cardBrands,                  // ④
        Map<String, @Valid Merchant> merchants) {                                 // ⑤

    /** @param maxAttempts 최대 시도 횟수 */
    public record Retry(@Min(1) @Max(5) @DefaultValue("3") int maxAttempts,
                        @DefaultValue("200ms") Duration backoff) {}

    public record Merchant(@NotBlank String id, @NotBlank String secretKey) {}
}

public enum CardBrand { VISA, MASTER, AMEX, LOCAL_DEBIT }

@Component
public class PaymentClient {
    private final PaymentProperties props;
    public PaymentClient(PaymentProperties props) { this.props = props; }        // ⑥
    // describe(): 각 값을 println (생략)
}
```

```yaml
cafe:
  payment:
    base-url: https://pg.example.com/v1
    connect-timeout: 2s
    read-timeout: 10                   # @DurationUnit(SECONDS) → 10초
    retry:
      max-attempts: 4                  # backoff는 기본값
    max-receipt-size: 512KB
    card-brands: visa, master, local-debit
    merchants:
      gangnam: { id: M-001, secret-key: "${PG_GANGNAM_KEY:local-dummy}" }   # ⑦
      pangyo:  { id: M-002, secret-key: local-dummy }
```

```text
// 출력:
connectTimeout = PT2S
readTimeout    = PT10S
retry          = Retry[maxAttempts=4, backoff=PT0.2S]
maxReceiptSize = 512KB
cardBrands     = [VISA, MASTER, LOCAL_DEBIT]
merchants      = [gangnam, pangyo] → gangnam.id=M-001
```

① `@Validated`가 있어야 제약이 검사돼요.
② `read-timeout: 10`이 `@DurationUnit` 덕분에 10**초**예요. 옛 숫자 설정을 `Duration`으로 옮길 때 써요.
③ `@Valid`가 있어야 `Retry` 안의 `@Min`까지 검사해요. 빈 `@DefaultValue`라 `retry`를 생략해도 `Retry[3, 200ms]`가 들어가요.
④ `local-debit`도 `LOCAL_DEBIT`이 돼요. ⑤ 맵 값의 `@Valid`로 **지점마다** 검사해요.
⑥ `PaymentClient`는 키·단위·검증을 몰라요. 테스트에선 `new`로 넣어요. ⑦ 비밀 키는 환경 변수로 넣어요.

### 5.3 잘못된 설정은 시작 전에 멈춘다

일부러 틀린 값을 주면 Boot의 **실패 분석기**(FailureAnalyzer, [[05-06_SpringApplication_실행_과정|05-06]])가 보고서를 찍어요.

```text
// connect-timeout: 3seconds (추가 설정 파일 bad.yml)
Failed to bind properties under 'cafe.payment.connect-timeout' to java.time.Duration:
    Property: cafe.payment.connect-timeout
    Value: "3seconds"
    Origin: URL [file:../cfg/bad.yml] - 3:22
    Reason: failed to convert java.lang.String to @org.springframework.boot.context.properties.bind.DefaultValue java.time.Duration (caused by java.lang.IllegalArgumentException: '3seconds' is not a valid duration)

// base-url 없이, secret-key: ""
Binding to target cafe.payment.PaymentProperties failed:
    Property: cafe.payment.baseUrl
    Value: "null"
    Reason: must not be null

    Property: cafe.payment.merchants[gangnam].secretKey
    Value: ""
    Reason: must not be blank
```

변환 실패는 **파일과 줄 번호**(`Origin`)까지 알려 줘요. enum에 없는 값(`card-brands=visa,jcb`)이면 Action에 허용 값 `AMEX`·`LOCAL_DEBIT`·`MASTER`·`VISA`를 나열해요. 검증 위반은 **한꺼번에** 모아 보여 주는데, 이 실행에서 값 객체의 검증 오류에는 `Origin` 줄이 없었어요.

### 5.4 서드파티 클래스에 값 넣기 — `@Bean` + `@ConfigurationProperties`

영수증 프린터 SDK의 `ReceiptPrinter`는 기본 생성자·세터만 있는 외부 클래스라 애노테이션을 붙일 수 없어요.

```java
@Configuration(proxyBeanMethods = false)
public class PrinterConfig {
    @Bean
    @ConfigurationProperties("cafe.printer")       // ① 메서드에 붙여요
    public ReceiptPrinter receiptPrinter() {
        return new ReceiptPrinter();               // ② SDK 필드 초기값: port 9100, paperWidth 58
    }
}
// application.yml: cafe.printer.host: 192.168.0.30, cafe.printer.paper-width: 80
// 출력:
// ReceiptPrinter[host=192.168.0.30, port=9100, paperWidth=80mm]
```

① 반환된 객체에 `cafe.printer.*`가 **세터로** 들어가요. ② 없는 `port`는 원래 값을 유지해요.

### 5.5 메타데이터 — IDE 자동 완성 켜기

`spring-boot-configuration-processor`를 애노테이션 프로세서로 돌리면(Maven은 `maven-compiler-plugin`의 `<annotationProcessorPaths>`, Gradle은 `annotationProcessor` 구성) 컴파일 때 `META-INF/spring-configuration-metadata.json`이 생기고, IDE가 이걸로 자동 완성·설명을 보여 줘요([[05-13_개발_생산성_도구|05-13]]). 5.1~5.4의 빌드 결과예요(발췌).

```json
{ "name": "cafe.payment.connect-timeout", "type": "java.time.Duration",
  "description": "연결 제한 시간", "sourceType": "cafe.payment.PaymentProperties", "defaultValue": "3s" },
{ "name": "cafe.payment.retry.max-attempts", "type": "java.lang.Integer",
  "description": "최대 시도 횟수", "sourceType": "cafe.payment.PaymentProperties$Retry", "defaultValue": 3 },
{ "name": "cafe.printer.port", "type": "java.lang.Integer",
  "sourceType": "cafe.printer.ReceiptPrinter", "defaultValue": 9100 }
```

- **설명**은 `@param`·필드 자바독, **기본값**은 `@DefaultValue`·필드 초기값에서 와요. **이번에 컴파일되는 소스**에서만 뽑혀서 `cafe.printer.*`에는 설명이 없어요.
- 못 잡는 키는 `META-INF/additional-spring-configuration-metadata.json`에 적어 합쳐요. Lombok과 함께면 Lombok 프로세서를 먼저 돌려요([[01-11_빌드_도구_Gradle_Maven|01-11]]).

**4.0 `@ConfigurationPropertiesSource`** — 중첩 타입이 **다른 모듈**에 있으면 소스가 없어 설명·기본값을 놓쳐요. 그 모듈에 프로세서를 넣고 타입에 이 애노테이션을 붙이면 타입별 JSON을 만들어 두고, 쓰는 쪽 프로세서가 가져다 써요. 바인딩에는 영향이 없는 **메타데이터 전용 힌트**예요. 공통 모듈의 `RetryPolicy`를 앱 모듈에서 `@NestedConfigurationProperty`로 써서 비교했어요([[05-12_멀티_모듈_프로젝트|05-12]]).

| 공통 모듈의 `RetryPolicy` | 앱 메타데이터 `cafe.notify.retry.max-attempts` |
|---|---|
| 애노테이션 없음 | 타입만 있고 설명·기본값 없음 |
| `@ConfigurationPropertiesSource`, Maven `compile`(모듈을 클래스 폴더로 참조) | `"description": "최대 시도 횟수."`, `"defaultValue": 3` |
| `@ConfigurationPropertiesSource`, Maven `package`(모듈을 jar로 참조) | 다시 설명·기본값 없음 |

마지막 줄은 jar 안에 JSON이 있는데도 그랬어요. **javac가 jar 속 `META-INF`를 보지 않기** 때문이에요(8절 🔬). 멀티 모듈은 `package` 결과의 JSON을 한 번 열어 확인하고, 빠진 설명은 `additional-spring-configuration-metadata.json`에 적어요.

> [!example] 🧪 직접 해보기
> 1. 5.2를 `CAFE_PAYMENT_CONNECTTIMEOUT=5s CAFE_PAYMENT_MERCHANTS_GANGNAM_ID=M-999`로 실행하면 `PT5S`, `gangnam.id=M-999`가 나와요(우선순위는 [[05-07_외부_설정과_우선순위|05-07]]).
> 2. `--cafe.payment.connect-timeout=PT1.5S --cafe.payment.max-receipt-size=2048 --cafe.payment.read-timeout=1m`로 바꿔 보세요. `PT1.5S`, `2KB`, `PT1M`이 나와요. 단위를 적으면 `@DurationUnit`보다 우선해요.
> 3. 코드에서 바로 꺼내 보세요. `Binder.get(environment).bind("cafe.payment.merchants", Bindable.mapOf(String.class, PaymentProperties.Merchant.class))`의 `pangyo`는 `Merchant[id=M-002, secretKey=local-dummy]`, 없는 키는 `isBound()`가 `false`예요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`@ConfigurationProperties`를 붙이면 빈이 된다"
> **왜 그렇게 생각하기 쉬울까?** `@Service`처럼 클래스에 붙이니까요.
> ✅ **사실**: 스테레오타입이 **아니라서** 등록하지 않아요. 그대로 주입하면 "Parameter 0 of constructor in pit.a.CouponIssueService required a bean of type 'pit.a.CouponProperties' that could not be found."로 실패해요(실행 확인). 스캔이나 `@EnableConfigurationProperties`로 등록해요.

> [!failure] ❌ 오해 2: "`@Value`도 느슨한 바인딩이 똑같이 된다"
> **왜 그렇게 생각하기 쉬울까?** 둘 다 같은 `Environment`에서 읽으니까요.
> ✅ **사실**: Boot 비교표에서 `@Value`의 느슨한 바인딩은 "Limited"예요. 키를 **소문자 케밥으로 적었을 때만** 다른 표기까지 찾아서, 5.1의 `@Value("${cafe.shop.maxTables}")`는 `max-tables`를 못 찾았어요.

> [!failure] ❌ 오해 3: "`@Validated`를 붙이면 중첩 객체까지 다 검증된다"
> **왜 그렇게 생각하기 쉬울까?** 3.3까지는 실제로 그랬어요.
> ✅ **사실**: 3.4부터 Bean Validation 표준대로 **`@Valid`가 붙은 필드만** 내려가요(3.4 릴리스 노트). 중첩 `Limit(@Min(1) int maxItems)`에서 `@Valid`를 빼고 `max-items: 0`을 주자 `Limit[maxItems=0]`이 **그대로 통과**했어요(실행 확인).

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: record 설정 클래스에 `@Component`
> **증상**: 시작하자마자 "CouponProperties is annotated with @ConstructorBinding but it is defined as a regular bean which caused dependency injection to fail." / Action: "… defined via @ConfigurationPropertiesScan or @EnableConfigurationProperties."(실행 확인)
> **원인**: `@Component`면 컨테이너가 **일반 빈처럼** `int dailyLimit`에 맞는 빈을 찾아 주입하려 해요. 메시지의 `@ConstructorBinding`은 "바인딩 생성자로 판정됐다"는 뜻이라 붙인 적이 없어도 나와요.
> **해결**: `@Component`를 지우고 스캔이나 `@EnableConfigurationProperties`로 등록해요.

> [!warning] ⚠️ 함정 2: 단위 없는 `Duration` 숫자
> **증상**: `pickup-timeout: 30`(30초 의도)인데 찍어 보면 `pickupTimeout=PT0.03S`예요(실행 확인).
> **원인**: `Duration`에 숫자만 쓰면 **밀리초**예요(`DataSize`는 바이트, `Period`는 일).
> **해결**: 설정에 단위를 붙여요(`30s`). 옛 숫자 설정과 호환하려면 `@DurationUnit(ChronoUnit.SECONDS)`로 기본 단위를 바꿔요.

> [!warning] ⚠️ 함정 3: 오타 난 키가 조용히 무시된다
> **증상**: `cancel-windw: 10m`처럼 오타를 냈는데 에러 없이 기본값으로 돌아요.
> **원인**: `ignoreUnknownFields`의 기본값이 `true`라 객체에 없는 키는 버려요.
> **해결**: 메타데이터로 IDE 경고를 받고(5.5), 필수 값은 `@NotNull`로 잡아요. 엄격하게 하려면 `ignoreUnknownFields = false` — "Reason: The elements [cafe.order.cancel-windw] were left unbound."와 파일·줄 번호를 찍어요(실행 확인). 다만 다른 버전용 키가 하나만 섞여도 시작이 막혀요.

**베스트 프랙티스**

- **record + 생성자 바인딩이 기본** — 불변이고 테스트에서 `new`로 만들기 쉬워요. 세터 방식은 서드파티 클래스에만.
- **설정 클래스는 값 상자로만** — Boot 문서는 다른 빈을 주입받지 말라고 권해요. 계산은 값을 주입받는 서비스에서 하고, `@ConfigurationPropertiesBinding` 변환기 `@Bean`은 아주 일찍 만들어지니 `static`으로 선언해요.
- **시간·크기는 `Duration`·`DataSize`** — `long timeoutMs`를 만들지 않아요. 단위가 타입에 들어가요.
- **비밀 값은 객체 안에서도 조심** — record의 `toString()`은 모든 필드를 찍어요. `/actuator/configprops`의 값 가리기는 [[16-01_Actuator|16-01]]에서 다뤄요.

---

## 8. 🔴 깊이 파기 — 내부 구현

**Boot v4.1.1 소스**로 따라가요. 경로는 `core/spring-boot`의 `org.springframework.boot.context.properties` 기준이에요.

> [!info]- 🔬 소스 코드로 확인 1 — 등록: 레지스트라와 기반 빈 (펼치기)
> 1. `@EnableConfigurationProperties`는 `@Import(EnableConfigurationPropertiesRegistrar.class)`예요([[02-13_Import와_Enable_원리|02-13]]). 기반 빈(`ConfigurationPropertiesBindingPostProcessor`, 바인더 팩토리)과 `MethodValidationExcludeFilter`를 등록하고, `value()`의 타입을 `ConfigurationPropertiesBeanRegistrar`에 넘겨요.
> 2. `@ConfigurationPropertiesScan`은 `@Import(ConfigurationPropertiesScanRegistrar.class)` + `@EnableConfigurationProperties`예요. `isComponent(type)`이면 건너뛰어요.
> 3. `ConfigurationPropertiesBeanRegistrar`가 이름(`prefix + "-" + type.getName()`)을 정하고 핵심 분기를 해요.
>    ```java
>    BindMethod bindMethod = ConfigurationPropertiesBean.deduceBindMethod(type);
>    BindMethodAttribute.set(definition, bindMethod);
>    if (bindMethod == BindMethod.VALUE_OBJECT) {
>        definition.setInstanceSupplier(() -> ConstructorBound.from(this.beanFactory, beanName, type));
>    }
>    ```
>    값 객체는 **인스턴스 공급자**로 만들어져 생성자 주입이 끼어들지 않아요. `@Component` record(함정 1)는 이 경로를 못 타고, 그 실패를 `NotConstructorBoundInjectionFailureAnalyzer`가 문장으로 바꿔요.
> 4. Boot 앱에는 `@EnableConfigurationProperties`만 붙은 `ConfigurationPropertiesAutoConfiguration`이 있어 기반 빈이 **항상** 등록돼요. 그래서 `@Bean`·`@Component` 방식도 바인딩돼요.
>
> 📁 `.../EnableConfigurationPropertiesRegistrar.java`, `.../ConfigurationPropertiesScanRegistrar.java`, `.../ConfigurationPropertiesBeanRegistrar.java`, `.../ConstructorBound.java`, `spring-boot-autoconfigure/.../context/ConfigurationPropertiesAutoConfiguration.java`

> [!info]- 🔬 소스 코드로 확인 2 — 바인딩 시점과 실패 보고 (펼치기)
> - **값 객체**: 빈 생성 때 `ConstructorBound.from()` → `ConfigurationPropertiesBinder#bindOrCreate()`. 키가 없어도 기본값 객체를 만들어요.
> - **세터 방식**: `ConfigurationPropertiesBindingPostProcessor#postProcessBeforeInitialization()`([[02-12_컨테이너_확장_포인트|02-12]])이 `hasBoundValueObject(beanName)`가 아닐 때만 바인딩해요. `PriorityOrdered`에 `HIGHEST_PRECEDENCE + 1`이라 `@PostConstruct`보다 **먼저**예요([[02-11_빈_생명주기와_콜백|02-11]]).
> - `ConfigurationPropertiesBean.get()`은 `@Bean` **팩토리 메서드의 애노테이션을 먼저** 찾고(5.4의 근거), 그 빈은 `JAVA_BEAN`으로 고정해 `withExistingValue(bean)`으로 이미 만든 객체에 넣어요.
> - 실패는 `ConfigurationPropertiesBindException`("Could not bind properties to 'X' : prefix=…")으로 감싸지고, 원인을 `BindFailureAnalyzer`·`BindValidationFailureAnalyzer`가 5.3의 보고서로 바꿔요.
>
> 📁 `.../ConfigurationPropertiesBindingPostProcessor.java`, `.../ConfigurationPropertiesBean.java`, `diagnostics/analyzer/BindFailureAnalyzer.java`

> [!info]- 🔬 소스 코드로 확인 3 — `Binder`, `BindHandler` 체인, 변환 서비스 (펼치기)
> `ConfigurationPropertiesBinder#getBindHandler()`는 애노테이션 속성에 따라 핸들러를 **감싸며** 쌓아요: `ConfigurationPropertiesBindHandler` → (`ignoreInvalidFields`면) `IgnoreErrorsBindHandler` → (`ignoreUnknownFields = false`면) `NoUnboundElementsBindHandler` → (검증기가 있으면) `ValidationBindHandler`. 검증은 `ValidationBindHandler#onFinish()`에서 하고 최상위(깊이 0)에서 모아 둔 `BindValidationException`을 던져, 위반이 **한 번에** 보여요.
>
> `Binder#bindObject()`는 ① 값이 바로 있나(`findProperty`) → ② `Map`·`Collection`·배열이면 `MapBinder`·`CollectionBinder`·`ArrayBinder` → ③ 값이 있으면 플레이스홀더 해석 후 변환 → ④ 아니면 `ValueObjectBinder`(생성자) 또는 `JavaBeanBinder`(세터) 순이에요. `ValueObjectBinder`는 하나도 바인딩되지 않으면 `null`을 돌려줘 중첩 객체가 `null`이 되고, 빈 `@DefaultValue`면 기본 객체를 만들어요(11장 문제 1). `JavaBeanBinder`는 비어 있는 중첩 객체에 세터가 없으면 "No setter found for property"로 실패해요(문제 2).
>
> 변환 서비스는 `ConversionServiceDeducer`가 골라요: 사용자 `conversionService` 빈이 있으면 그것만, 아니면 `@ConfigurationPropertiesBinding` 빈 모음 → `ApplicationConversionService`. 여기 든 `StringToDurationConverter`·`StringToDataSizeConverter`·`DelimitedStringToCollectionConverter`·`LenientStringToEnumConverterFactory`가 4.5 표의 정체예요.
>
> 📁 `.../ConfigurationPropertiesBinder.java`, `.../ConversionServiceDeducer.java`, `bind/Binder.java`, `bind/ValueObjectBinder.java`, `bind/JavaBeanBinder.java`, `bind/validation/ValidationBindHandler.java`, `convert/ApplicationConversionService.java`

> [!info]- 🔬 소스 코드로 확인 4 — 메타데이터 프로세서 (펼치기)
> - `ConfigurationMetadataAnnotationProcessor`(`@since 1.2.0`)는 `ConfigurationProperties`·`ConfigurationPropertiesSource`·`AutoConfiguration`·`Configuration`과 Actuator 엔드포인트 애노테이션을 처리해요.
> - 경로는 `MetadataStore` 상수예요: `META-INF/spring-configuration-metadata.json`, 타입별 `META-INF/spring/configuration-metadata/%s.json`, 타입별 추가 `…/configuration-metadata/additional/%s.json`. 4.1.1 레퍼런스의 한 문단은 마지막 경로를 `META-INF/spring/configuration/metadata/…`로 적어 소스와 달라요.
> - 다른 모듈 타입은 `ConfigurationPropertiesSourceResolver`가 `Filer#getResource(StandardLocation.CLASS_PATH, …)`로 읽어 비어 있는 설명·기본값만 채워요. 5.5의 jar 결과는 이 조회가 실패한 경우예요. javac의 jar 읽기(`JavacFileManager.ArchiveContainer`)는 **자바 식별자로 쓸 수 있는 폴더 이름만** 훑어서(`isValid()` → `SKIP_SUBTREE`) `-`가 든 `META-INF`를 건너뛰어요. 같은 파일을 클래스 폴더, jar의 `META-INF/`, jar의 `metainf/`에 두고 `getResource`를 불러 보니 jar의 `META-INF/`만 `FileNotFoundException`이었어요(JDK 21에서 실행 확인). 예외는 `resolveConfigurationMetadata()`가 삼켜서 경고도 없어요.
>
> 📁 `configuration-metadata/spring-boot-configuration-processor/.../ConfigurationMetadataAnnotationProcessor.java`, `.../MetadataStore.java`, `.../ConfigurationPropertiesSourceResolver.java`

> [!info]- 🔬 설계 의도 — 왜 Boot만의 `Binder`일까 (펼치기)
> - **바인딩은 Boot 고유, 변환·검증은 재사용**: 설정 바인딩은 Framework의 `DataBinder`([[03-05_데이터_바인딩|03-05]])가 아니라 2.0에서 새로 쓴 `Binder`가 해요. 1.x `RelaxedDataBinder`의 소스별 표기 불일치를 정규 형식 하나로 정리했어요(위키 "Relaxed Binding 2.0"). 변환은 `ConversionService`, 검증은 Spring `Validator`를 그대로 써요.
> - **시작 시점 실패 + 컴파일 시점 문서**: 바인딩·검증은 refresh 안에서 끝내 잘못된 설정을 트래픽 전에 드러내고, 메타데이터는 컴파일 때 jar에 넣어 실행 없이도 도구가 키를 알아요(AOT는 [[16-07_AOT와_네이티브_이미지|16-07]]).

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 |
> |---|---|
> | Boot 1.0 · 1.2 | `@ConfigurationProperties`·`@EnableConfigurationProperties` · 메타데이터 + 애노테이션 프로세서 |
> | **Boot 2.0** | `Binder`로 재작성, 정규 형식 기반 느슨한 바인딩, `Duration`, 검증에 `@Validated` 필수 |
> | Boot 2.1 · 2.3 | `DataSize` · `Period` |
> | **Boot 2.2** | 생성자 바인딩(`@ConstructorBinding`, `@DefaultValue`), `@ConfigurationPropertiesScan`(2.2.1부터 옵트인) |
> | Boot 2.4 · 2.6 | `@Name` · 생성자가 하나인 record는 `@ConstructorBinding` 불필요 |
> | **Boot 3.0** | 일반 클래스도 생성자가 하나면 `@ConstructorBinding` 불필요(`…properties.bind`로 이동), 주입은 `@Autowired`로 구분 |
> | Boot 3.4 · 3.5 | 중첩 검증은 `@Valid`가 있을 때만 · 추가 메타데이터의 `ignored.properties` |
> | **Boot 4.0** | `@ConfigurationPropertiesSource`, JSpecify 널 계약([[03-12_Null_Safety_JSpecify\|03-12]]) |
> | **Boot 4.1** | 값 객체의 `Optional` 파라미터는 `Optional.empty()`, 빈 프로퍼티(`security: {}`)로 기본값 객체 바인딩 |
>
> 변화는 **바인딩 엔진(2.0)**, **불변성(2.2~3.0)**, **메타데이터(1.2·4.0)** 세 줄기예요. 4.0 이전은 [[16-08_부트_3에서_4_마이그레이션|16-08]].

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - `@ConfigurationProperties("프리픽스")` = 키 묶음 → **타입 있는 객체 하나**. 등록은 스캔·`@EnableConfigurationProperties`·`@Bean`이 따로 해요.
> - 생성자가 하나면 **생성자 바인딩**(record, 기본값은 `@DefaultValue`), 아니면 세터. 생성자 바인딩은 `@Component`·`@Bean`에선 안 돼요.
> - 이름은 느슨하게(정규 형식 = 소문자 케밥), 값은 `Duration`(숫자면 ms)·`DataSize`(숫자면 B)·컬렉션·enum으로 변환.
> - `@Validated` + 제약 + 중첩엔 `@Valid` → 잘못된 설정은 **시작 전에** 실패. processor로 IDE 메타데이터.
> - 🔑 **한 문장 암기**: "**메모를 떼어 가지 말고, 검수된 설정 카드 한 장을 받는다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[03-01_Environment와_프로파일|03-01 @Value]], [[03-04_타입_변환|03-04 타입 변환]], [[03-05_데이터_바인딩|03-05 데이터 바인딩]], [[03-06_검증_Validation|03-06 검증]], [[05-07_외부_설정과_우선순위|05-07 외부 설정]]
- 이 장을 기반으로 하는 개념: [[07-04_클라이언트_실전_설정|07-04 HTTP 클라이언트 설정]] → [[05-11_커스텀_자동_구성과_스타터|05-11 스타터의 설정 프로퍼티]] → [[16-01_Actuator|16-01 configprops]] → [[20-03_Spring_Cloud_Config|20-03 실행 중 갱신]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 아래로 실행하면 `System.out.println(kiosk)`는 무엇을 찍을까요? (`Banner` 키는 YAML에 없어요.)

```java
@ConfigurationProperties("cafe.kiosk")
record KioskProperties(Duration idleTimeout,
                       @DurationUnit(ChronoUnit.SECONDS) Duration sessionTimeout,
                       DataSize menuImageLimit,
                       Banner banner,
                       @DefaultValue Banner footer) {
    record Banner(@DefaultValue("오늘의 추천") String text, @DefaultValue("5s") Duration rotate) {}
}
// application.yml: cafe.kiosk.idle-timeout: 30, session-timeout: 30, menu-image-limit: 10
```

> [!success]- 정답과 해설
> `KioskProperties[idleTimeout=PT0.03S, sessionTimeout=PT30S, menuImageLimit=10B, banner=null, footer=Banner[text=오늘의 추천, rotate=PT5S]]` (실행 확인)
> 단위 없는 `Duration`은 **밀리초**, `DataSize`는 **바이트**예요. `banner`는 키도 `@DefaultValue`도 없어 `null`이고(안쪽 `@DefaultValue`는 객체가 **만들어질 때만** 쓰여요), `footer`는 빈 `@DefaultValue` 덕분에 기본값 객체예요.

**문제 2. (버그 찾기)** 재고 알림 설정(`threshold: 3`, `channel.slack: "#stock"`)이 시작할 때 실패해요. 원인과 고치는 법은?

```java
@ConfigurationProperties("cafe.stock-alert")
class StockAlertProperties {
    private int threshold = 5;                  // getter·setter 있음 (생략)
    private Channel channel;                    // 초기화도, 세터도 없음
    public Channel getChannel() { return channel; }
    public static class Channel { /* slack 필드 + getter/setter */ }
}
```

> [!success]- 정답과 해설
> **세터 바인딩**인데 `channel`이 `null`이고 **세터가 없어** 새 `Channel`을 넣을 방법이 없어요. 보고서: "Reason: java.lang.IllegalStateException: No setter found for property: channel" (실행 확인).
> 고치는 법: ① `private final Channel channel = new Channel();`로 **미리 초기화**(미리 초기화된 중첩 객체는 세터 생략 가능). ② 더 낫게는 `record StockAlertProperties(@DefaultValue("5") int threshold, Channel channel)`로 바꿔요.

**문제 3. (설계 선택)** `@Value`, `@ConfigurationProperties`, `Environment`(또는 `Binder`) 중 무엇이 맞을까요?
- (A) 메뉴 컨트롤러 한 곳에서만 쓰는 "품절 메뉴 표시 여부" 하나
- (B) 결제 키 8개를 결제·환불·정산 서비스가 함께 씀
- (C) 사내 스타터([[05-11_커스텀_자동_구성과_스타터|05-11]])가 노출할 `cafe.audit.*`
- (D) 직접 만든 `Condition`([[02-14_Conditional과_조건부_빈|02-14]])에서 `cafe.payment.provider` 확인

> [!success]- 정답과 해설
> - (A) **`@Value("${cafe.menu.show-sold-out:false}")`로** 충분해요(키는 케밥).
> - (B) **`@ConfigurationProperties` record + `@Validated`**. 세 서비스는 객체를 주입받아요.
> - (C) **`@ConfigurationProperties` + 자동 구성의 `@EnableConfigurationProperties(AuditProperties.class)`**. 라이브러리는 사용자의 스캔에 기대지 않고, 메타데이터도 jar에 넣어요.
> - (D) **`Environment`**(구조가 있으면 `Binder`). 조건은 설계도 등록 단계라 설정 빈이 아직 없고, 클래스의 기본값은 `Environment`에 없으니 기본값도 직접 줘요.

---

## 12. 🎤 면접 질문

> [!question]- Q. `@Value`와 `@ConfigurationProperties`는 어떻게 다르고, 언제 무엇을 쓰나요?
> `@Value`는 Framework 기능으로 키 하나를 주입하고 SpEL을 씁니다. `@ConfigurationProperties`는 Boot 기능으로 묶음을 타입 있는 객체로 바인딩하며 느슨한 바인딩·변환·검증·IDE 메타데이터를 지원하지만 SpEL은 평가하지 않습니다. 키가 여럿이거나 여러 곳에서 쓰면 `@ConfigurationProperties`, 한두 개나 SpEL이면 `@Value`입니다.
>
> ↳ **꼬리 질문**: `@Value`의 느슨한 바인딩이 제한적이라는 건? → 키를 소문자 케밥으로 적을 때만 다른 표기를 찾습니다. `@Value("${a.itemPrice}")`는 `a.item-price`를 못 찾습니다.

> [!question]- Q. 생성자 바인딩은 언제 적용되고, record를 `@Component`로 등록하면 왜 실패하나요?
> `@ConstructorBinding` 생성자가 있거나 파라미터 있는 생성자가 하나뿐이면 적용되고, `@Autowired` 생성자가 있으면 적용하지 않습니다. record는 표시 없이 생성자 바인딩입니다. 다만 스캔이나 `@EnableConfigurationProperties`로 등록해야 Boot가 인스턴스 공급자(`ConstructorBound`)로 만들고, `@Component`면 컨테이너가 일반 생성자 주입을 시도해 `int`·`String` 빈을 찾다 실패합니다.
>
> ↳ **꼬리 질문**: 값은 언제 들어가나요? → 값 객체는 생성 때 `bindOrCreate()`로, 세터 방식은 `ConfigurationPropertiesBindingPostProcessor`가 `@PostConstruct`보다 먼저 넣습니다.

> [!question]- Q. 잘못된 설정으로 배포되는 것을 어떻게 막나요?
> `@Validated`와 제약 애노테이션으로 시작 시점에 검증하고, 중첩 객체에는 `@Valid`를 붙입니다(3.4부터 필수). 위반이 있으면 앱이 뜨지 않고 실패 분석기가 키·값·이유를 모아 보여 줍니다. 오타 키는 기본적으로 무시되므로 메타데이터로 IDE 경고를 받고, 필요하면 `ignoreUnknownFields = false`로 엄격하게 합니다.
>
> ↳ **꼬리 질문**: `ignoreUnknownFields = false`의 단점은? → 다른 버전용 키가 섞인 설정 하나로도 시작이 막혀, 설정과 코드의 배포 순서를 맞춰야 합니다.

> [!question]- Q. IDE에서 내 설정 키가 자동 완성되게 하려면? 다른 모듈의 타입을 쓰면요?
> `spring-boot-configuration-processor`를 애노테이션 프로세서로 추가하면 컴파일 때 `META-INF/spring-configuration-metadata.json`이 생기고, 자바독이 설명, 기본값이 `defaultValue`가 됩니다. 다른 모듈의 중첩 타입은 소스가 없어 설명·기본값을 못 뽑으므로, 4.0부터는 그 모듈에 프로세서를 넣고 타입에 `@ConfigurationPropertiesSource`를 붙입니다.

---

## ✅ 셀프 체크

- [ ] `@Value`와 `@ConfigurationProperties`의 차이(묶음·느슨한 바인딩·메타데이터·SpEL)를 말하고 상황에 맞는 쪽을 고를 수 있다
- [ ] 바인딩 생성자 판정 규칙으로 생성자/세터 바인딩을 구분하고, 스캔·`@EnableConfigurationProperties`·`@Bean` 중 등록 방법을 고를 수 있다
- [ ] 중첩·List·Map·`Duration`·`DataSize`와 `@DefaultValue`로 설정 클래스를 설계하고, 숫자만 쓴 값의 단위를 예측할 수 있다
- [ ] `@Validated`·`@Valid`로 시작 시점 검증을 걸고, 바인딩·검증 실패 보고서를 읽어 원인을 고칠 수 있다
- [ ] configuration processor로 메타데이터를 만들고, `@ConfigurationPropertiesSource`가 필요한 경우를 설명할 수 있다

## 📚 참고 자료

- Spring Boot Reference (확인 2026-11-05): [Type-safe Configuration Properties](https://docs.spring.io/spring-boot/reference/features/external-config.html#features.external-config.typesafe-configuration-properties) · [Configuration Metadata — Annotation Processor](https://docs.spring.io/spring-boot/specification/configuration-metadata/annotation-processor.html)
- Spring Boot 위키 (확인 2026-11-05): [Relaxed Binding 2.0](https://github.com/spring-projects/spring-boot/wiki/Relaxed-Binding-2.0), 릴리스 노트 1.2·1.3·2.0·2.1·2.2·2.3·2.4·2.6·3.0·3.4·3.5·4.0·4.1, 3.0 Migration Guide
- 소스 대조: `spring-boot` v4.1.1 — `context/properties` 패키지(`ConfigurationProperties`·`ConfigurationPropertiesSource`, 두 레지스트라, `ConfigurationPropertiesBeanRegistrar`·`ConfigurationPropertiesBean`·`ConstructorBound`·`ConfigurationPropertiesBindingPostProcessor`·`ConfigurationPropertiesBinder`·`ConversionServiceDeducer`), `bind/`(`Binder`·`ValueObjectBinder`·`JavaBeanBinder`·`DefaultBindConstructorProvider`·`ValidationBindHandler`), `ApplicationConversionService`, `BindFailureAnalyzer`, `ConfigurationPropertiesAutoConfiguration`, 프로세서의 `ConfigurationMetadataAnnotationProcessor`·`MetadataStore`·`ConfigurationPropertiesSourceResolver`
- 실행 확인 (Boot 4.1.1 · JDK 21): 5장 예제·출력·실패 보고서, 메타데이터 JSON과 멀티 모듈 비교, 🧪 1\~3, 4.4 프리픽스 오류, 오해 1·3, 함정 1\~3, 문제 1·2

---

⬅️ 이전: [[05-07_외부_설정과_우선순위|05-07 외부 설정]] · 🗺 [[05-00_부트_핵심_개요|파트 지도]] · ➡️ 다음: [[05-09_로깅|05-09 로깅]]
