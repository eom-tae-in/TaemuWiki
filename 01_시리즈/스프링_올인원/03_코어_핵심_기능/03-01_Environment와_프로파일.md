---
id: "03-01"
title: "Environment · Profile · PropertySource · @Value"
part: "03 코어 핵심 기능 — 컨테이너가 주는 서비스"
track: "코어"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-10-22
versions: "Spring Framework 7.0 · Spring Boot 4.1"
tags: [spring, spring/core]
---

# 03-01. Environment · Profile · PropertySource · @Value

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 설정 값은 어디서 와서, 어떻게 코드에 들어올까?
>
> 이 장을 마치면,
> - `Environment`가 **프로파일 + 프로퍼티** 두 가지를 맡는다는 것을 설명하고, 어떤 값이 **어느 PropertySource에서 왔는지 추적할 수 있어요**
> - `@PropertySource`로 파일을 추가하고, 파일이 겹칠 때 **누가 이기는지 예측할 수 있어요**
> - `@Value`의 `${키:기본값}`이 값을 못 찾을 때 **'조용히 통과'와 '시작 실패' 중 무엇이 일어날지 고를 수 있어요**
> - 프로파일을 켜는 방법을 고르고, `!prod & cloud` 같은 **프로파일 표현식을 읽고 쓸 수 있어요**
>
> ⏱ 35분 · 난이도 🟡 실무 · 선수 지식: [[02-12_컨테이너_확장_포인트|02-12 BFPP]], [[02-14_Conditional과_조건부_빈|02-14 @Profile의 정체]] (몰라도 읽을 수 있어요) · 📌 기준 Spring Framework 7.0.9 · Boot 4.1.1 (확인 2026-10-22)

> **한 줄 요약**: `Environment`는 **지금 켜진 프로파일**과 **이름 → 값 목록의 사슬(PropertySource 체인)을** 가진 설정 창구예요. 값은 사슬의 **앞에서부터 처음 찾은 것**이 이기고, `@Value("${…}")`는 그 창구에서 값을 꺼내 타입을 바꿔 넣어요.

🗺 **지금 어디쯤?** `스프링 코어` › `03 코어 핵심 기능` › **Environment와 프로파일** — 앞 파트에서 컨테이너가 빈을 만드는 [[02-16_refresh_완전_해부|전체 공정]]을 봤어요. 이 장에서는 그 공정 곳곳에서 쓰인 **설정 값이 어디서 오는지** 봐요. 다음 장에서는 설정 파일 같은 리소스를 읽는 [[03-02_Resource_추상화|Resource 추상화]]를 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **프로퍼티(property)** | `cafe.vip-rate=10`처럼 **이름 = 값** 한 쌍인 설정 값 |
| **PropertySource** | 프로퍼티를 꺼내 오는 **출처 하나**. 시스템 속성, 환경 변수, `.properties` 파일 … |
| **Environment** | 여러 PropertySource를 **우선순위 순서로 묶고**, 켜진 **프로파일**을 아는 설정 창구 |
| **프로파일(profile)** | `local`, `prod`처럼 실행 환경에 붙인 **이름표**. 켜진 이름표에 맞는 빈만 등록돼요 |
| **플레이스홀더 `${…}`** | "여기에 이 이름의 설정 값을 끼워 넣어라"는 자리 표시. `${cafe.vip-rate:10}`의 `:10`은 기본값 |
| **PSPC** | `PropertySourcesPlaceholderConfigurer`. `${…}`를 **엄격하게** 치환해 주는 BFPP |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**는 VIP 할인율, 결제사(토스/카카오), DB 주소가 **로컬과 운영에서 달라요**. 처음엔 이렇게 짰어요.

```java
int vipRate = Integer.parseInt(System.getProperty("cafe.vip-rate", "10"));   // JVM 옵션에서
String provider = System.getenv("CAFE_PAYMENT_PROVIDER");                    // 환경 변수에서
PaymentClient client = "local".equals(System.getenv("MODE"))                  // if로 환경 구분
        ? new PaymentClient("fake") : new PaymentClient(provider);
```

1. **출처마다 읽는 코드가 달라요** — JVM 옵션, 환경 변수, 파일을 각자 다른 API로 읽어요.
2. **누가 이기는지 제각각이에요** — 둘 다에 값이 있으면? 클래스마다 규칙이 달라요.
3. **기본값·형 변환이 반복돼요** — `parseInt`, `null` 체크가 곳곳에 퍼져요.
4. **환경 구분이 `if`로 흩어져요** — 가짜 결제 클라이언트를 고르는 `if`가 여기저기 생겨요.

**해결 아이디어**: 출처를 **순서 있는 목록 하나**(PropertySource 체인)로 묶고, 값은 **한 창구**(`Environment`)에서 이름으로 꺼내요. 환경 구분은 `if` 대신 **이름표(프로파일)를** 빈 등록 규칙에 붙여요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 매니저(컨테이너) 책상 위의 **매장 설정표 묶음**이 `Environment`예요.
> - 위에서부터 **사장님 쪽지**(명령줄 인자), **본사 공문**(JVM 시스템 속성), **지역 규정**(환경 변수), **매장 기본 매뉴얼**(설정 파일)이 겹쳐 있어요.
> - "VIP 할인율이 몇이지?"는 **위에서부터 넘겨 처음 나온 값**이 정답이에요. 쪽지 한 장이면 매뉴얼을 안 고쳐도 값이 바뀌어요.
> - 오늘의 **모드 이름표**(`local`, `prod`)가 프로파일이에요. "리허설" 이름표면 진짜 카드 단말기 대신 연습용을 설치해요.
>
> **비유와 실제가 다른 점**: 실제 `Environment`는 물을 때마다 사슬을 **순서대로 다시 조회**하고(복사본 없음), 값은 기본이 **문자열**이라 꺼낼 때 타입 변환이 붙어요. 프로파일은 빈을 **등록할 때 한 번** 판단돼서, 실행 중 이름표를 바꿔도 이미 뽑힌 직원은 그대로예요.

---

## 4. 🟢 핵심 개념과 동작 원리

```mermaid
flowchart LR
    V["① @Value('${cafe.vip-rate:10}')"] --> R["② 값 해석기<br>PSPC(엄격) 또는<br>기본 해석기(관대)"]
    R --> E["③ Environment"]
    E --> C["④ PropertySource 체인<br>앞에서부터 조회"]
    C -->|"처음 찾은 값"| T["⑤ 타입 변환<br>'10' → int 10"]
    C -->|"아무 데도 없음"| D["기본값 :10<br>없으면 예외 or 그대로"]
    T --> I["주입"]
    D --> I
```

1. **자리 표시** — `@Value`에 `${이름:기본값}`을 적어요.
2. **값 해석기** — 빈을 만들 때 컨테이너의 **embedded value resolver**가 `${…}`를 치환해요. PSPC가 등록돼 있으면 **엄격**(못 찾으면 예외), 없으면 컨테이너의 **관대한 기본 해석기**(못 찾으면 글자 그대로)가 맡아요.
3. **Environment에 질문** — 해석기는 `Environment`의 PropertySource 체인에 이름을 물어요.
4. **앞에서부터 조회** — 체인 앞쪽의 출처가 우선이에요. 처음 찾은 값에서 멈춰요.
5. **타입 변환** — 문자열을 필드 타입으로 바꿔요(`"10"` → `int`). 변환 규칙은 [[03-04_타입_변환|03-04]]에서 봐요.

### 4.1 Environment = 프로파일 + 프로퍼티

`Environment` 자바독은 이 인터페이스가 "Models two key aspects of the application environment: profiles and properties"라고 해요.

| 하는 일 | 대표 메서드 | 정의된 곳 |
|---|---|---|
| 값 꺼내기 | `getProperty(키)`, `getProperty(키, Integer.class)`, `getRequiredProperty(키)` | `PropertyResolver` |
| `${}` 치환 | `resolvePlaceholders(글)`(관대), `resolveRequiredPlaceholders(글)`(엄격) | `PropertyResolver` |
| 프로파일 묻기 | `getActiveProfiles()`, `getDefaultProfiles()`, `matchesProfiles("!prod & cloud")` | `Environment` |
| 고치기 | `getPropertySources()`, `setActiveProfiles(…)`, `setDefaultProfiles(…)` | `ConfigurableEnvironment` |

빈은 `Environment`를 주입받아 쓸 수 있지만, 자바독은 애플리케이션 빈이라면 직접 다루기보다 `${…}` 치환으로 값을 받으라고 권해요.

### 4.2 PropertySource 체인과 우선순위

`MutablePropertySources`는 PropertySource의 **순서 있는 목록**이고, `addFirst`·`addLast`·`addBefore`·`addAfter`·`replace`로 순서를 바꿔요.

| 환경 | 기본 체인 (위가 우선) |
|---|---|
| `StandardEnvironment` (일반 앱) | `systemProperties`(JVM `-D`) → `systemEnvironment`(OS 환경 변수) |
| `StandardServletEnvironment` (웹) | `servletConfigInitParams` → `servletContextInitParams` → (`jndiProperties`) → 위 두 개 |
| `@PropertySource` 파일 | 체인의 **맨 뒤(가장 낮음)에** 붙어요 |

시스템 속성이 앞인 이유(`StandardEnvironment` 자바독): 환경 변수는 한 서버의 여러 JVM이 같이 쓰지만 시스템 속성은 JVM마다 따로라, JVM 단위로 덮어쓰게 하려는 거예요.

**환경 변수 이름 규칙** — 셸은 변수 이름에 `.`·`-`를 못 쓰는 경우가 많아요. 그래서 `SystemEnvironmentPropertySource`는 `cafe.vip-rate`를 찾을 때 원래 이름 → `.`를 `_`로 → `-`를 `_`로 → 둘 다 → 같은 순서의 **대문자 버전**까지 확인해요. `CAFE_VIP_RATE`로도 찾히는 이유예요.

### 4.3 `@PropertySource` — 파일 추가하기

`@Configuration` 클래스에 붙여 `.properties`(또는 XML 형식 properties) 파일을 체인에 넣어요.

- **위치는 맨 뒤** — 시스템 속성·환경 변수가 언제나 파일보다 이겨요.
- **여러 개면 나중에 처리된 것이 이겨요** — 자바독: "the last `@PropertySource` annotation processed will 'win'". 두 번째부터는 앞서 넣은 것의 **앞**에 끼워져요(8장 🔬 3).
- **속성** — `ignoreResourceNotFound`(파일이 없어도 통과, 4.0), `encoding`(4.3), `factory`(다른 형식 읽기, 4.3), 위치의 `${…}` 치환, 6.1부터 `classpath*:` 와일드카드.
- **YAML은 기본으로 못 읽어요** — Boot 문서: "YAML files cannot be loaded by using the `@PropertySource`". 필요하면 `factory`를 직접 만들어야 해요.

### 4.4 `@Value` — `${}`와 `#{}`

| 문법 | 뜻 | 예 |
|---|---|---|
| `${cafe.name}` | 설정 값으로 **문자열 치환** | `"Spring Cafe"` |
| `${cafe.close:22:00}` | 없으면 기본값. **첫 `:`** 뒤 전부가 기본값 | `"22:00"` |
| `\${cafe.name}` | 이스케이프(6.2+) — 치환하지 않고 글자 그대로 | `"${cafe.name}"` |
| `#{…}` | **SpEL 계산** ([[03-07_SpEL\|03-07]]) | `#{${cafe.vip-rate} / 100.0}` |

`@Value`가 값을 **못 찾을 때**의 동작은 해석기에 따라 갈려요.

| 상황 | 해석기 | 못 찾으면 |
|---|---|---|
| 순수 스프링, PSPC 빈 없음 | 컨테이너 기본 해석기 (`resolvePlaceholders`) | **`"${cafe.owner}"` 글자 그대로 주입** |
| PSPC 빈 등록 (Spring Boot는 자동) | PSPC (`resolveRequiredPlaceholders`) | **시작 실패** — `Could not resolve placeholder 'cafe.owner' …` |

레퍼런스도 "A default lenient embedded value resolver is provided by Spring"이라며, 엄격하게 하려면 PSPC를 `static @Bean`으로 등록하라고 해요(`static`인 이유는 [[02-12_컨테이너_확장_포인트|02-12]] 함정 1). 쉼표로 구분된 값은 `String[]`로 바로 받을 수 있어요.

### 4.5 프로파일 활성화와 표현식

| 켜는 방법 | 예 |
|---|---|
| JVM 시스템 속성 | `java -Dspring.profiles.active=local,cloud …` |
| 환경 변수 | `SPRING_PROFILES_ACTIVE=local` (4.2의 이름 규칙 덕분) |
| 코드 (refresh 전) | `ctx.getEnvironment().setActiveProfiles("local")` |
| 테스트 | `@ActiveProfiles("test")` ([[11-03_TestContext_프레임워크\|11-03]]) |
| Spring Boot | `--spring.profiles.active=prod`, `application.yml`의 `spring.profiles.active` ([[05-07_외부_설정과_우선순위\|05-07]]) |

- **default 프로파일** — 켜진 프로파일이 **하나도 없을 때만** `default`가 켜진 것으로 취급돼요. 레퍼런스: "If any profile is enabled, the default profile does not apply." 이름은 `spring.profiles.default`로 바꿀 수 있어요.
- **표현식** — `!`(NOT), `&`(AND), `|`(OR), 괄호. **`&`와 `|`를 괄호 없이 섞으면 안 돼요**: `"a & b | c"`는 오류, `"(a & b) | c"`는 OK. `@Profile({"a", "b"})`처럼 여러 개를 주면 OR예요.
- `@Profile`이 `@Conditional`로 구현된 원리는 [[02-14_Conditional과_조건부_빈|02-14]]에서 봤어요.

### 4.6 Spring Boot 외부 설정과의 관계 (예고)

Boot는 같은 `Environment` 위에 출처를 **더 많이, 정해진 순서로** 얹어요. Boot 문서의 순서를 높은 우선순위부터 줄이면 이래요.

명령줄 인자 → `SPRING_APPLICATION_JSON` → 서블릿 파라미터 · JNDI → JVM 시스템 속성 → OS 환경 변수 → `random.*` → **설정 파일**(jar 밖이 안보다, 같은 위치면 `application-{profile}`이 `application`보다 우선) → `@PropertySource` → 기본 프로퍼티

`@PropertySource`는 **설정 파일보다 아래**이고, refresh 도중에야 들어가서 Boot가 그 전에 읽는 `logging.*`·`spring.main.*`에는 **너무 늦어요**(11장 문제 3). 자세한 규칙은 [[05-07_외부_설정과_우선순위|05-07]]과 [[05-08_ConfigurationProperties|05-08]]에서 다뤄요.

---

## 5. 🟡 코드로 보기

> 5.1·5.2는 컨테이너 없이 `spring-core`만으로 돌아가는 코드라 **v7.0.9 소스로 컴파일해 실제 실행한 출력**이에요. 5.3은 이 환경에서 컨테이너를 띄울 수 없어 **API를 소스와 대조**하고 출력을 계산했어요. `import`는 생략했어요.

### 5.1 PropertySource 체인 직접 만져 보기

```properties
# src/main/resources/cafe/base.properties
cafe.name=Spring Cafe
cafe.vip-rate=10
cafe.payment.provider=toss
cafe.open=08:00

# src/main/resources/cafe/local.properties
cafe.name=Spring Cafe (local)
```

```java
public class EnvironmentTour {
    public static void main(String[] args) throws Exception {
        System.setProperty("cafe.vip-rate", "20");                                       // ①
        StandardEnvironment env = new StandardEnvironment();
        MutablePropertySources sources = env.getPropertySources();

        PropertySourceProcessor processor = new PropertySourceProcessor(env, new DefaultResourceLoader());
        processor.processPropertySource(new PropertySourceDescriptor("classpath:cafe/base.properties"));   // ②
        processor.processPropertySource(new PropertySourceDescriptor("classpath:cafe/local.properties"));

        sources.addAfter("systemEnvironment",                                             // ③
                new SystemEnvironmentPropertySource("fakeOsEnv", Map.of("CAFE_PAYMENT_PROVIDER", "kakao")));

        sources.forEach(ps -> System.out.println("· " + ps.getName()));
        System.out.println(env.getProperty("cafe.vip-rate", Integer.class) + 1);          // ④
        System.out.println(env.getProperty("cafe.name"));
        System.out.println(env.getProperty("cafe.payment.provider"));
        System.out.println(env.resolvePlaceholders("${cafe.open}~${cafe.close:22:00}, owner=${cafe.owner}")); // ⑤
        try {
            env.resolveRequiredPlaceholders("owner=${cafe.owner}");                       // ⑥
        } catch (IllegalArgumentException ex) {
            System.out.println(ex.getClass().getSimpleName() + ": " + ex.getMessage());
        }
        System.out.println(env.resolvePlaceholders("literal \\${cafe.name}"));            // ⑦
    }
}
// 출력:
// · systemProperties
// · systemEnvironment
// · fakeOsEnv
// · class path resource [cafe/local.properties]
// · class path resource [cafe/base.properties]
// 21
// Spring Cafe (local)
// kakao
// 08:00~22:00, owner=${cafe.owner}
// PlaceholderResolutionException: Could not resolve placeholder 'cafe.owner' in value "owner=${cafe.owner}"
// literal ${cafe.name}
```

① `java -Dcafe.vip-rate=20`과 같은 효과예요.
② `PropertySourceProcessor`는 컨테이너가 `@PropertySource`를 처리할 때 **실제로 쓰는** 클래스예요(6.0+). 첫 파일은 맨 뒤, 두 번째 파일은 **첫 파일 앞**에 들어가요.
③ 실제 OS 환경 변수 대신 같은 이름 규칙의 출처를 끼웠어요. `cafe.payment.provider`가 `CAFE_PAYMENT_PROVIDER`로 찾혀요.
④ `20`은 시스템 속성에서 왔어요(파일의 10을 이김). `Integer.class`로 받아 바로 계산할 수 있어요.
⑤ `resolvePlaceholders`는 **관대**해요. 기본값이 있으면 쓰고(`22:00`), 없으면 `${cafe.owner}`를 **그대로 둬요**.
⑥ `resolveRequiredPlaceholders`는 **엄격**해요. PSPC와 Spring Boot가 이 경로예요.
⑦ 6.2부터 `\`로 시작하면 치환하지 않아요(자바 문자열에서는 `\\`로 적어요).

### 5.2 프로파일 판정 직접 해 보기

```java
public class ProfileTour {
    public static void main(String[] args) {
        StandardEnvironment plain = new StandardEnvironment();
        System.out.println(Arrays.toString(plain.getActiveProfiles())
                + " / " + Arrays.toString(plain.getDefaultProfiles()));                 // ①
        System.out.println(plain.matchesProfiles("default"));

        System.setProperty("spring.profiles.active", "local, cloud");                    // ②
        StandardEnvironment env = new StandardEnvironment();
        System.out.println(Arrays.toString(env.getActiveProfiles()));
        System.out.println(env.matchesProfiles("default"));                             // ③
        System.out.println(env.matchesProfiles("!prod & cloud"));                       // ④
        System.out.println(env.matchesProfiles("prod", "local"));                       // ⑤
        try {
            env.matchesProfiles("prod & cloud | staging");                              // ⑥
        } catch (IllegalArgumentException ex) {
            System.out.println(ex.getMessage());
        }
    }
}
// 출력:
// [] / [default]
// true
// [local, cloud]
// false
// true
// true
// Malformed profile expression [prod & cloud | staging]
```

① 아무것도 안 켜면 활성 목록이 비어서 `default`가 켜진 것으로 판정돼요.
② `spring.profiles.active`는 활성 목록이 빈 상태에서 **처음 물어볼 때** 읽혀요(공백 제거).
③ 하나라도 켜지면 `default`는 꺼져요. ④ `prod`가 아니고 `cloud`가 켜져 있어 참. ⑤ 인자 여러 개는 **OR**.
⑥ `&`와 `|`를 괄호 없이 섞으면 예외예요. `@Profile`에 쓰면 **시작이 실패**해요. `(prod & cloud) | staging`처럼 괄호로 묶어요. (프로파일 **이름** 자체는 `!`로 시작할 수 없어요 — `setActiveProfiles("!prod")`는 "must not begin with ! operator" 예외.)

### 5.3 ☕ Spring Café — 컨테이너 안에서 (`@PropertySource` + `@Value` + `@Profile`)

```java
@Configuration
@ComponentScan("cafe")
@PropertySource("classpath:cafe/base.properties")                                     // ①
@PropertySource(value = "classpath:cafe/local.properties", ignoreResourceNotFound = true)
public class AppConfig {                                                               // 패키지 cafe.config
    @Bean
    static PropertySourcesPlaceholderConfigurer placeholderConfigurer() {             // ②
        return new PropertySourcesPlaceholderConfigurer();
    }
}

public record PaymentClient(String provider) {}                                       // 결제사 이름만 가진 클라이언트

@Component
public class CafeSettings {
    private final String name;
    private final int vipRate;
    private final String[] openDays;

    public CafeSettings(@Value("${cafe.name}") String name,                           // ③
                        @Value("${cafe.vip-rate:10}") int vipRate,
                        @Value("${cafe.open-days:MON,TUE,WED}") String[] openDays) {
        this.name = name;
        this.vipRate = vipRate;
        this.openDays = openDays;
    }

    @Override
    public String toString() { return name + " / VIP " + vipRate + "% / " + Arrays.toString(openDays); }
}

@Configuration
public class PaymentConfig {                                                          // 패키지 cafe.payment
    @Bean
    @Profile("local")
    PaymentClient fakePaymentClient() { return new PaymentClient("fake"); }

    @Bean
    @Profile("!local")
    PaymentClient paymentClient(@Value("${cafe.payment.provider}") String provider) {  // ④
        return new PaymentClient(provider);
    }
}

public class CafeApp {
    public static void main(String[] args) {
        try (var ctx = new AnnotationConfigApplicationContext()) {
            ctx.getEnvironment().setActiveProfiles("local");                           // ⑤
            ctx.register(AppConfig.class);
            ctx.refresh();
            System.out.println(ctx.getBean(CafeSettings.class));
            System.out.println(ctx.getBean(PaymentClient.class));
        }
    }
}
// 출력:
// Spring Cafe (local) / VIP 10% / [MON, TUE, WED]
// PaymentClient[provider=fake]
```

① 반복해서 붙일 수 있고, 나중에 처리된 `local.properties`가 이겨요. 파일이 없는 서버에서는 `ignoreResourceNotFound`로 건너뛰어요.
② PSPC로 **엄격 모드**를 켰어요(BFPP라서 `static`). Spring Boot는 `PropertyPlaceholderAutoConfiguration`이 대신 등록해요.
③ **생성자 파라미터**의 `@Value`라 필드를 `final`로 둘 수 있어요. 파일에 없는 `cafe.open-days`는 기본값이 쉼표 기준 `String[]`이 됐어요.
④ `@Bean` 파라미터에도 `@Value`를 써요. `local`에서는 이 메서드가 등록되지 않아 `${cafe.payment.provider}`도 해석되지 않아요.
⑤ 프로파일은 `register`·`refresh` **전에** 켜요. 조건은 설정을 읽는 순간 평가돼요.

> [!example] 🧪 직접 해보기
> 1. 5.3에서 `setActiveProfiles("local")`을 지우고 `-Dcafe.payment.provider=kakao`로 실행해 보세요. 두 번째 줄이 `PaymentClient[provider=kakao]`가 돼요(시스템 속성이 파일의 `toss`를 이겨요).
> 2. `AppConfig`의 PSPC `@Bean`을 지우고 `CafeSettings`에 `@Value("${cafe.owner}") String owner`를 추가해 출력해 보세요. 시작은 **성공**하고 `owner`에는 `${cafe.owner}` 글자가 들어가요. PSPC를 되살리면 시작이 실패해요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`@Value` 값이 없으면 언제나 시작이 실패한다"
> **왜 그렇게 생각하기 쉬울까?** Spring Boot에서는 정말 그렇게 실패해요.
> ✅ **사실**: Boot가 PSPC를 자동 등록하기 때문이에요. **순수 스프링에서 PSPC가 없으면** 컨테이너의 기본 해석기가 `resolvePlaceholders`(관대)를 써서 `${cafe.owner}` 글자가 그대로 들어가요(`AbstractApplicationContext#finishBeanFactoryInitialization`). 레퍼런스의 "default lenient embedded value resolver"가 이거예요.

> [!failure] ❌ 오해 2: "`@PropertySource` 파일 값이 시스템 속성·환경 변수보다 우선한다"
> **왜 그렇게 생각하기 쉬울까?** 내 코드에 직접 적은 설정이니 가장 강할 것 같아요.
> ✅ **사실**: `@PropertySource`는 체인의 **맨 뒤**에 붙어요(5.1 출력). 그래서 운영 서버에서 `-D`나 환경 변수로 덮어쓸 수 있어요. Boot에서도 설정 파일(`application.yml`)보다 아래예요.

> [!failure] ❌ 오해 3: "프로파일 하나를 켜도 `default` 프로파일 빈은 함께 등록된다"
> **왜 그렇게 생각하기 쉬울까?** '기본'이라는 이름이 '항상'처럼 들려요.
> ✅ **사실**: `AbstractEnvironment#isProfileActive`는 "활성 목록에 있거나, **활성 목록이 비었을 때** 기본 목록에 있으면" 참이에요(5.2 ③). `local`을 켜는 순간 `@Profile("default")` 빈은 빠져요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 필드 `@Value`를 생성자에서 쓰기
> **증상**: 할인 비율이 늘 `0.0`이에요.
> ```java
> @Component
> public class VipRule {
>     @Value("${cafe.vip-rate}") private int vipRate;
>     private final double ratio;
>     public VipRule() { this.ratio = vipRate / 100.0; }   // 이 시점 vipRate는 아직 0
> }
> ```
> **원인**: 필드 주입은 **생성자가 끝난 뒤**(`populateBean`) 일어나요([[02-11_빈_생명주기와_콜백|02-11]]).
> **해결**: 5.3처럼 **생성자 파라미터**에 `@Value`를 붙이거나, 계산을 `@PostConstruct`로 옮겨요.

> [!warning] ⚠️ 함정 2: 한글이 깨지는 `.properties`
> **증상**: `cafe.greeting=어서 오세요`가 `ì´ì…` 같은 깨진 글자로 들어와요.
> **원인**: `encoding`을 주지 않으면 `java.util.Properties` 규칙대로 **ISO-8859-1**로 읽혀요(이 장의 실행 환경에서 확인: 없으면 깨지고 `"UTF-8"`이면 정상). Boot 문서도 "By default, properties files are imported using the ISO-8859-1 charset"이라고 해요.
> **해결**: `@PropertySource(value = "…", encoding = "UTF-8")`. Boot의 `spring.config.import`는 `[encoding=utf-8]`을 붙여요([[05-07_외부_설정과_우선순위|05-07]]).

**베스트 프랙티스**

- **값 몇 개는 `@Value`, 묶음은 `@ConfigurationProperties`** — `cafe.payment.*`처럼 관련 값이 여럿이면 타입 안전한 객체로 받아요([[05-08_ConfigurationProperties|05-08]]). Boot 문서 비교표에서 `@Value`는 느슨한 바인딩이 "Limited", 메타데이터 지원이 없고, SpEL은 `@Value`만 돼요. `@Value` 키는 **소문자 케밥 표기**(`cafe.vip-rate`)로 적으라고 권해요.
- **기본값은 '없어도 정말 괜찮을 때'만** — 결제 키에 `${cafe.payment.key:}`처럼 빈 기본값을 주면 운영에서 누락을 시작 시점에 못 잡아요.
- **비밀 값은 코드·저장소에 두지 않아요** — 환경 변수나 비밀 저장소로 주입해요. 체인 구조 덕분에 코드는 그대로예요.
- **`if (env.matchesProfiles("local"))`보다 `@Profile` 빈** — 환경 분기를 빈 등록 규칙으로 모으면 코드에 `if`가 퍼지지 않아요.

---

## 8. 🔴 깊이 파기 — 내부 구현

**Spring Framework 7.0.9 · Boot 4.1.1 소스**로 따라가요.

> [!info]- 🔬 소스 코드로 확인 1 — 인터페이스와 클래스 지도 (펼치기)
> ```
> PropertyResolver (getProperty, resolvePlaceholders …)
> ├─ Environment (getActiveProfiles, matchesProfiles 5.3.28, acceptsProfiles(Profiles) 5.1)
> │  └─ ConfigurableEnvironment (getPropertySources, setActiveProfiles, merge)
> │     └─ AbstractEnvironment ── MutablePropertySources + ConfigurablePropertyResolver(위임)
> │        └─ StandardEnvironment (systemProperties, systemEnvironment)
> │           └─ StandardServletEnvironment (servletConfig/Context InitParams, jndi)
> └─ ConfigurablePropertyResolver ← AbstractPropertyResolver ← PropertySourcesPropertyResolver
> ```
> `AbstractEnvironment`는 값 찾기를 `createPropertyResolver()`가 만든 `PropertySourcesPropertyResolver`에 **위임**해요. 부모 컨텍스트가 있으면 `setParent` 때 부모 `Environment`를 `merge`해요([[02-15_BeanDefinition과_컨텍스트_계층|02-15]]).
>
> **Boot**: `ApplicationEnvironment extends StandardEnvironment`는 `doGetActiveProfilesProperty()`·`doGetDefaultProfilesProperty()`를 **`null`로** 덮어써 프로파일을 Boot의 설정 파일 처리기가 정하게 하고, `createPropertyResolver()`를 `ConfigurationPropertySources.createPropertyResolver()`로 바꿔 `@Value`에도 Boot식 이름 해석을 얹어요.
>
> 📁 `spring-core/.../core/env/AbstractEnvironment.java`, `.../StandardEnvironment.java`, `spring-web/.../context/support/StandardServletEnvironment.java`, `spring-boot/.../ApplicationEnvironment.java`

> [!info]- 🔬 소스 코드로 확인 2 — 값 찾기: 앞에서부터, 처음 찾은 값 (펼치기)
> `PropertySourcesPropertyResolver#getProperty(key, targetValueType, resolveNestedPlaceholders)`의 핵심이에요.
> ```java
> for (PropertySource<?> propertySource : this.propertySources) {
>     Object value = propertySource.getProperty(key);
>     if (value != null) {
>         if (resolveNestedPlaceholders && value instanceof String string) {
>             value = resolveNestedPlaceholders(string);   // 값 안의 ${…}도 치환
>         }
>         logKeyFound(key, propertySource, value);
>         return convertValueIfNecessary(value, targetValueType);
>     }
> }
> return null;
> ```
> 값 **안의** `${…}`(예: `cafe.url=https://${cafe.host}`)도 이때 풀리고, 변환은 `DefaultConversionService`가 해요. 환경 변수 쪽은 `SystemEnvironmentPropertySource#checkPropertyName()`이 원래 이름, `.`→`_`, `-`→`_`, 둘 다를 보고, 없으면 `toUpperCase(Locale.ROOT)`로 한 번 더 봐요.
>
> 📁 `spring-core/.../core/env/PropertySourcesPropertyResolver.java`, `.../SystemEnvironmentPropertySource.java`

> [!info]- 🔬 소스 코드로 확인 3 — `@PropertySource`가 체인에 들어가는 순서 (펼치기)
> `ConfigurationClassParser#doProcessConfigurationClass()`가 `@PropertySource`를 만나면 `PropertySourceRegistry` → `PropertySourceProcessor#processPropertySource()`로 넘겨요. 위치의 `${…}`는 `resolveRequiredPlaceholders`로 풀고, `ResourcePatternResolver#getResources()`로 파일을 찾아요(6.1 와일드카드). 순서는 `addPropertySource()`가 정해요.
> ```java
> if (this.propertySourceNames.isEmpty()) {
>     propertySources.addLast(propertySource);           // 첫 파일: 맨 뒤
> }
> else {
>     String lastAdded = this.propertySourceNames.get(this.propertySourceNames.size() - 1);
>     propertySources.addBefore(lastAdded, propertySource); // 다음 파일: 직전 파일의 앞
> }
> ```
> 같은 `name`을 다시 쓰면 `CompositePropertySource`로 합쳐요. 이름을 주지 않으면 `ResourcePropertySource`가 `Resource#getDescription()`(`class path resource [cafe/base.properties]`)을 이름으로 써요.
>
> 📁 `spring-context/.../annotation/ConfigurationClassParser.java`, `.../annotation/PropertySourceRegistry.java`, `spring-core/.../io/support/PropertySourceProcessor.java`, `.../io/support/ResourcePropertySource.java`

> [!info]- 🔬 소스 코드로 확인 4 — 엄격한 PSPC vs 관대한 기본 해석기 (펼치기)
> - **PSPC**(BFPP, refresh 5단계): `postProcessBeanFactory()`가 `environmentProperties`(Environment 전체)·`localProperties`(PSPC 자체 파일)로 출처 목록을 만들고, `processProperties()`에서 해석기를 등록해요.
>   ```java
>   StringValueResolver valueResolver = strVal -> {
>       String resolved = (this.ignoreUnresolvablePlaceholders ?
>               propertyResolver.resolvePlaceholders(strVal) :
>               propertyResolver.resolveRequiredPlaceholders(strVal));
>       …
>   };
>   doProcessProperties(beanFactoryToProcess, valueResolver); // 설계도 값 치환 + addEmbeddedValueResolver
>   ```
>   `ignoreUnresolvablePlaceholders` 기본값이 `false`라 엄격해요. XML `<bean>`의 `${…}`까지 설계도 단계에서 바꾸는 게 PSPC만의 일이에요.
> - **기본 해석기**(refresh 11단계): `finishBeanFactoryInitialization()`이 `!beanFactory.hasEmbeddedValueResolver()`일 때만 `strVal -> getEnvironment().resolvePlaceholders(strVal)`을 등록해요.
> - **Boot**: `PropertyPlaceholderAutoConfiguration`이 `@ConditionalOnMissingBean(search = SearchStrategy.CURRENT)`으로 `static` PSPC를 등록해요.
> - `@Value` 주입은 `DefaultListableBeanFactory#doResolveDependency()`에서 `${}` → `#{}` → 타입 변환 순서([[03-07_SpEL|03-07]] 🔬 3). 실패 예외는 `PlaceholderParser`의 `PlaceholderResolutionException`(6.2+)이에요.
>
> 📁 `spring-context/.../support/PropertySourcesPlaceholderConfigurer.java`, `.../support/AbstractApplicationContext.java`, `spring-core/.../util/PlaceholderParser.java`, `spring-boot-autoconfigure/.../context/PropertyPlaceholderAutoConfiguration.java`

> [!info]- 🔬 소스 코드로 확인 5 — 프로파일 판정 (펼치기)
> ```java
> protected boolean isProfileActive(String profile) {
>     validateProfile(profile);                          // 빈 문자열, '!'로 시작 → 예외
>     Set<String> currentActiveProfiles = doGetActiveProfiles();
>     return (currentActiveProfiles.contains(profile) ||
>             (currentActiveProfiles.isEmpty() && doGetDefaultProfiles().contains(profile)));
> }
> ```
> `doGetActiveProfiles()`는 목록이 비어 있으면 그때 `spring.profiles.active`를 읽어 채워요(5.2 ②). 표현식은 `ProfilesParser`가 `StringTokenizer(expression, "()&|!", true)`로 쪼개 `and`/`or`/`not` 조합으로 만들고, 한 괄호 단계에서 연산자가 바뀌면 `assertWellFormed`가 "Malformed profile expression"을 던져요.
>
> 📁 `spring-core/.../core/env/AbstractEnvironment.java`, `.../core/env/ProfilesParser.java`, `.../core/env/Profiles.java`

> [!info]- 🔬 설계 의도 — 왜 '사슬'과 '이름표'일까 (펼치기)
> - **출처와 사용의 분리 + 순서로만 덮어쓰기**: 코드는 이름만 알고 값의 출처(파일·환경 변수)를 몰라요. 병합 규칙 없이 '먼저 찾은 값'만 쓰니 결과를 예측하기 쉽고, 우선순위는 사슬 순서로만 바꿔요.
> - **프로파일은 '등록 시점 조건'**: 실행 중 `if`가 아니라 설계도 단계 조건이라 AOT 빌드에서는 빌드 때 평가해 굳힐 수 있어요([[16-07_AOT와_네이티브_이미지|16-07]]).

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | Spring 3.1 | `Environment`, `PropertySource`, `MutablePropertySources`, `@Profile`, `@PropertySource`, `PropertySourcesPlaceholderConfigurer`, `StandardServletEnvironment` | 설정과 환경을 하나의 추상화로 |
> | Spring 4.0 | `@PropertySources`(반복 애노테이션), `ignoreResourceNotFound`, `@Profile` = `@Conditional` | 여러 파일·선택적 파일 |
> | Spring 4.3 | `@PropertySource`의 `encoding`·`factory` | 인코딩 지정, 다른 형식 읽기 |
> | Spring 5.1 · 5.3.28 | `Profiles.of()` 표현식·`acceptsProfiles(Profiles)`(5.1, `acceptsProfiles(String...)`은 deprecated), `matchesProfiles(String...)`(5.3.28) | `!`·`&`·`\|` 조합 |
> | Spring 6.0 | `PropertySourceProcessor`·`PropertySourceDescriptor` | `@PropertySource` 처리를 코어로 분리(AOT에서도 재사용) |
> | Spring 6.1 | `@PropertySource` 위치 와일드카드 | `classpath*:/config/*.properties` |
> | Spring 6.2 · 6.2.7 | 플레이스홀더 이스케이프 `\`·`PlaceholderResolutionException`·`setEscapeCharacter`(6.2), `spring.placeholder.escapeCharacter.default`(6.2.7) | `${…}`를 글자로 쓰기, 이스케이프 문자 전역 변경 |
> | Spring 7.0 | 이 장의 API에 대한 항목 없음(7.0 릴리스 노트 기준) | — |
>
> Boot 4.1은 프로파일 이름에 문자·숫자와 `-`·`_`·`.`·`+`·`@`만 허용하고 문자나 숫자로 시작·끝나게 검사해요(`spring.profiles.validate=false`로 끌 수 있어요).

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - `Environment` = **프로파일**(이름표) + **프로퍼티**(PropertySource 사슬). 값은 **앞에서부터 처음 찾은 것**.
> - 사슬: 시스템 속성 → 환경 변수(`CAFE_VIP_RATE`도 OK) → `@PropertySource`(맨 뒤, 나중 파일이 이김).
> - `@Value("${키:기본}")`: PSPC 있으면 **못 찾을 때 실패**(Boot), 없으면 **글자 그대로**(순수 스프링).
> - 프로파일: 하나라도 켜면 `default`는 꺼짐. `&`·`|`는 괄호 없이 섞지 않기.
> - 🔑 **한 문장 암기**: "**설정표는 위에서부터 넘긴다. 이름표가 없을 때만 default.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[02-12_컨테이너_확장_포인트|02-12 BFPP(PSPC)]], [[02-14_Conditional과_조건부_빈|02-14 @Profile = @Conditional]], [[02-16_refresh_완전_해부|02-16 refresh 5·11단계]]
- 이 장을 기반으로 하는 개념: [[03-02_Resource_추상화|03-02 Resource]](`classpath:` 위치), [[03-04_타입_변환|03-04 타입 변환]], [[03-07_SpEL|03-07 #{}]], [[05-07_외부_설정과_우선순위|05-07 Boot 외부 설정]], [[05-08_ConfigurationProperties|05-08 @ConfigurationProperties]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 5.1에서 `System.setProperty` 줄을 지우고, 두 `processPropertySource` 호출의 **순서를 바꿔**(`local` 먼저, `base` 나중) 실행했어요. 그리고 맨 앞에 `sources.addFirst(new MapPropertySource("popup", Map.of("cafe.vip-rate", "30")))`를 추가했어요. `env.getProperty("cafe.name") + " / " + env.getProperty("cafe.vip-rate")`는?

> [!success]- 정답과 해설
> **`Spring Cafe / 30`이에요**. 나중에 처리된 `base.properties`가 `local.properties` **앞**에 끼워져서 `cafe.name`은 base 값이 이겨요. `popup`은 `addFirst`로 맨 앞이라 시스템 속성보다도 우선해서 `30`이에요. (이 장의 실행 환경에서 확인한 결과예요.)

**문제 2. (출력 예측)** 활성 프로파일이 `local, cloud`일 때 각 결과는? (가) `matchesProfiles("local & !cloud")` (나) `matchesProfiles("!(prod | staging)")` (다) `matchesProfiles("default")` (라) `@Profile("prod & cloud | local")`인 빈이 있는 앱의 시작

> [!success]- 정답과 해설
> (가) **false** — `cloud`가 켜져 있어요. (나) **true**. (다) **false** — 활성 프로파일이 있으면 `default`는 꺼져요. (라) **시작 실패** — `Malformed profile expression [prod & cloud | local]`. `(prod & cloud) | local`처럼 괄호를 써요. (가)~(다)는 이 장의 실행 환경에서 확인했어요.

**문제 3. (버그 찾기)** Spring Boot 앱에서 아래 설정으로 결제 로그를 보려 했는데 DEBUG 로그가 안 나와요. `cafe.payment.provider` 값은 잘 읽혀요. 왜일까요?

```java
@Configuration
@PropertySource("classpath:cafe/payment.properties")   // logging.level.cafe.payment=DEBUG
public class PaymentConfig { }                           // cafe.payment.provider=kakao
```

> [!success]- 정답과 해설
> `@PropertySource`는 **refresh 도중**(5단계 설정 클래스 해석)에 `Environment`에 들어가요. 로깅 시스템은 그보다 앞서 설정되므로 `logging.*`이 늦어요(Boot 문서의 "too late to configure certain properties such as `logging.*` and `spring.main.*`"). 일반 값인 `cafe.payment.provider`는 빈을 만들 때 읽으니 문제가 없어요. 로깅 설정은 `application.yml`에 둬요.

---

## 12. 🎤 면접 질문

> [!question]- Q. 스프링의 `Environment`란 무엇인가요?
> 실행 환경의 두 측면, **프로파일과 프로퍼티**를 모델링한 인터페이스입니다. 프로퍼티는 시스템 속성·환경 변수·설정 파일 같은 `PropertySource`를 우선순위 목록으로 묶어 앞에서부터 처음 찾은 값을 돌려주고, 프로파일은 `@Profile` 빈 등록 여부를 정하는 활성 이름표입니다. 예를 들어 `-Dcafe.vip-rate=20`을 주면 설정 파일 값보다 먼저 찾혀 코드 수정 없이 할인율이 바뀝니다.
>
> ↳ **꼬리 질문**: `@PropertySource`로 넣은 값은 어디쯤에 위치하나요? → 체인의 맨 뒤입니다. 여러 개면 나중에 처리된 것이 앞에 끼워져 이깁니다. Boot에서는 `application.yml`보다도 낮습니다.

> [!question]- Q. `@Value("${...}")`에서 값을 못 찾으면 어떻게 되나요?
> 해석기에 따라 다릅니다. `PropertySourcesPlaceholderConfigurer`가 있으면 `resolveRequiredPlaceholders`로 엄격하게 처리해 시작이 실패하고, Spring Boot는 이를 자동 등록합니다. 순수 스프링에서 PSPC가 없으면 관대한 기본 해석기(`Environment#resolvePlaceholders`)가 `${키}` 글자를 그대로 주입합니다. 기본값은 `${키:기본값}`으로 줍니다.
>
> ↳ **꼬리 질문**: `${}`와 `#{}`의 차이는? → `${}`는 Environment 값으로 문자열을 치환하고, `#{}`는 SpEL을 평가합니다. 함께 쓰면 `${}` 치환 → `#{}` 평가 → 타입 변환 순서입니다.

> [!question]- Q. 프로파일은 어떻게 활성화하고, default 프로파일은 언제 적용되나요?
> `spring.profiles.active` 프로퍼티(JVM 옵션, 환경 변수 `SPRING_PROFILES_ACTIVE`, Boot 명령줄·설정 파일), 코드의 `setActiveProfiles`, 테스트의 `@ActiveProfiles`로 켭니다. default 프로파일은 **활성 프로파일이 하나도 없을 때만** 적용됩니다. `@Profile`에는 `!`, `&`, `|`, 괄호를 쓸 수 있지만 `&`와 `|`를 괄호 없이 섞으면 예외가 납니다.
>
> ↳ **꼬리 질문**: 실행 중에 프로파일을 바꾸면 빈이 바뀌나요? → 아닙니다. `@Profile`은 refresh의 설정 해석 단계에서 한 번 평가되는 등록 조건이라, 이미 등록된 빈은 그대로입니다.

---

## ✅ 셀프 체크

- [ ] `Environment`가 프로파일과 프로퍼티를 다룬다는 것을 설명하고, 값이 어느 PropertySource에서 왔는지 추적할 수 있다
- [ ] `@PropertySource` 파일이 체인의 어디에 들어가고, 여러 개일 때 누가 이기는지 예측할 수 있다
- [ ] `@Value`가 값을 못 찾을 때 PSPC 유무에 따라 무엇이 일어나는지 고를 수 있다
- [ ] 프로파일을 켜는 방법을 고르고, 표현식과 default 프로파일 규칙을 적용할 수 있다

## 📚 참고 자료

- [Spring Framework Reference — Environment Abstraction](https://docs.spring.io/spring-framework/reference/core/beans/environment.html) — 확인 2026-10-22
- [Spring Framework Reference — Using @Value](https://docs.spring.io/spring-framework/reference/core/beans/annotation-config/value-annotations.html) — 확인 2026-10-22
- [Spring Boot Reference — Externalized Configuration](https://docs.spring.io/spring-boot/reference/features/external-config.html) — 확인 2026-10-22
- [Spring Boot Reference — Profiles](https://docs.spring.io/spring-boot/reference/features/profiles.html) — 확인 2026-10-22
- 소스 대조 · 실행: `spring-framework` v7.0.9 — `AbstractEnvironment`, `StandardEnvironment`, `PropertySourcesPropertyResolver`, `SystemEnvironmentPropertySource`, `ProfilesParser`, `AbstractPropertyResolver`, `PlaceholderParser`, `PropertySourceProcessor`, `@PropertySource` 자바독, `PropertySourcesPlaceholderConfigurer`, `AbstractApplicationContext`, `PropertyEditorRegistrySupport` (5.1·5.2와 문제 1·2는 `spring-core` 소스로 컴파일해 실행) / `spring-boot` v4.1.1 — `ApplicationEnvironment`, `PropertyPlaceholderAutoConfiguration`

---

⬅️ 이전: [[02-16_refresh_완전_해부|02-16 ApplicationContext.refresh() 완전 해부]] · 🗺 [[03-00_코어_핵심_기능_개요|파트 지도]] · ➡️ 다음: [[03-02_Resource_추상화|03-02 Resource 추상화와 리소스 로딩]]
