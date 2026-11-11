---
id: "05-06"
title: "SpringApplication.run() 시작 과정 해부"
part: "05 Spring Boot 핵심"
track: "부트"
type: chapter
level: 심화
status: 완료
animation: 계획
star: false
verified: 2026-11-05
versions: "Spring Framework 7.0 · Spring Boot 4.1 (예제는 Boot 4.1.1 · JDK 21에서 실행 확인)"
tags: [spring, spring/boot]
---

# 05-06. SpringApplication.run() 시작 과정 해부

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: main()에서 서버가 뜨기까지 무슨 일이 순서대로 일어날까?
>
> 이 장을 마치면,
> - `SpringApplication` 생성자가 웹 타입·초기화자·리스너·메인 클래스를 정하는 과정을 **설명할 수 있어요**
> - `run()`의 단계를 순서대로 말하고 **시작 로그에서 짚을 수 있어요**
> - 빈 리스너가 받을 수 있는 시작 이벤트와 없는 이벤트를 구분해 **알맞은 훅을 고를 수 있어요**
> - 시작 작업을 Runner와 `ApplicationReadyEvent` 중 어디에 둘지 **정할 수 있어요**
> - `FailureAnalyzer`로 친절한 실패 메시지를 만들고, `BufferingApplicationStartup`으로 느린 단계를 **찾을 수 있어요**
>
> ⏱ 40분 · 난이도 🔴 심화 · 선수 지식: [[02-16_refresh_완전_해부|02-16 refresh()]], [[03-03_애플리케이션_이벤트|03-03 이벤트]], [[05-04_SpringBootApplication_해부|05-04 @SpringBootApplication]] · 📌 기준 Spring Framework 7.0 · Boot 4.1 (확인 2026-11-05)

> **한 줄 요약**: `SpringApplication`은 **생성자에서 판을 깔고**(웹 타입·초기화자·리스너), `run()`에서 **Environment 준비 → 컨텍스트 생성·준비 → `refresh()` 한 번 → Runner → 준비 완료**를 고정 순서로 돌리며 단계마다 이벤트를 방송해요. 앞쪽 네 이벤트는 빈이 생기기 전이라 **빈 리스너로는 못 받아요**.

🗺 **지금 어디쯤?** `스프링 부트` › `05 Spring Boot 핵심` › **SpringApplication.run() 시작 과정** — 앞 장에서 자동 구성이 `refresh()` 5단계 안에서 후보를 거르는 원리를 봤어요. 이 장에서는 그 `refresh()`를 **바깥에서 감싸는** `run()`을 따라가고, 다음 장에서는 'Environment 준비' 때 읽히는 **외부 설정**을 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **SpringApplication** | `main()`에서 스프링 앱을 띄우는 Boot의 **시작 담당 클래스** |
| **웹 애플리케이션 타입** | `NONE`·`SERVLET`·`REACTIVE`. 어떤 컨테이너와 Environment를 만들지 정해요 |
| **`spring.factories`** | jar 안 `META-INF/spring.factories`. "인터페이스 = 구현 목록" 형식의 **시작 부품 명부** |
| **초기화자(ApplicationContextInitializer)** | 컨테이너를 만든 뒤 `refresh()` **전에** 손볼 기회를 받는 콜백 |
| **부트스트랩 컨텍스트** | 컨테이너가 생기기 **전** Environment를 준비하는 동안만 쓰는 임시 보관함 |
| **Runner** | `ApplicationRunner`·`CommandLineRunner`. `refresh()` 뒤 **한 번** 도는 시작 작업 |
| **FailureAnalyzer** | 시작 실패 예외를 "설명(Description) + 조치(Action)"로 바꿔 주는 분석기 |
| **ApplicationStartup** | 시작 단계(`StartupStep`)를 이름·시간과 함께 기록하는 계측 API. 기본 구현은 아무것도 안 남겨요 |
| **가용성 상태** | 살아 있나(liveness) / 트래픽을 받아도 되나(readiness) ([[16-02_Health와_프로브\|16-02]]) |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**를 Boot 없이 띄우던 `main()`이에요. 컨테이너 **앞뒤 일**은 직접 했어요(`loadProperties`·`configureLogging`은 직접 짠 도우미).

```java
Properties props = loadProperties("cafe.properties");          // ① 설정 파일
configureLogging(props);                                        // ② 로깅은 컨테이너보다 먼저
var ctx = new AnnotationConfigApplicationContext();             // ③ 웹이면 다른 컨테이너
ctx.getEnvironment().getPropertySources().addFirst(new SimpleCommandLinePropertySource(args));
ctx.register(CafeConfig.class);
ctx.registerShutdownHook();
ctx.refresh();                                                  // ④ 실패하면 스택 트레이스 300줄
ctx.getBean(MenuCacheWarmer.class).warmUp();                    // ⑤ 시작 작업
```

1. **순서가 앱마다 달라요** — 로깅 설정을 파일에서 읽으려면 ①→②→③을 지켜야 해요.
2. **라이브러리가 끼어들 자리가 없어요** — 설정 서버 클라이언트가 먼저 할 일이 있어도 `main()`을 고쳐야 해요.
3. **실패가 불친절하고, '다 떴다'의 기준이 없어요** — 포트 충돌 한 줄을 수백 줄에서 찾고, ⑤ 도중의 요청을 막을 장치도 없어요.

**해결 아이디어**: 순서를 **한 클래스에 고정**하고, 단계마다 **이벤트**를 두고, 부품은 **명부**로 스스로 등록하게 하고, 실패는 **분석기**가 사람 말로 바꾸자.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> `refresh()`가 **카페 매니저**(컨테이너)의 개점 체크리스트라면, `SpringApplication`은 매니저보다 먼저 오는 본사의 **개점 총괄 담당자**예요.
> 1. 매장 형태(테이크아웃 `NONE` / 홀 `SERVLET`)를 보고, 협력 업체 **명부**에서 도우미(초기화자)와 방송 담당(리스너)을 불러요.
> 2. "개점 준비 시작!" **매장 방송** → 규정집(Environment) 확정 → 간판(배너).
> 3. 매니저를 세우고 본사 매뉴얼(1차 소스)을 건네면, 매니저가 체크리스트를 돌려 문(포트)을 열어요.
> 4. 진열대를 채우고(Runner) 안내판을 **'영업 중'**(readiness)으로 바꿔요. 문제가 생기면 **보고서 양식**(FailureAnalyzer)에 "원인 / 조치"를 적어요.
>
> **비유와 실제가 다른 점**: 매니저가 오기 전 방송은 **명부에 있는 사람**만 들어요. 직원(빈)은 아직 없거든요(오해 1). 또 실제 카페는 진열대를 채운 뒤 문을 열지만, Boot는 **문이 먼저 열리고** Runner가 돌아요. 손님을 막는 건 안내판이에요(오해 2).

---

## 4. 🟢 핵심 개념과 동작 원리

> [!todo] 🎬 애니메이션 계획 — `05-06-run-timeline.svg`
> 시작 타임라인 위로 이벤트가 하나씩 발행되고, 중간에 `refresh()`가 펼쳐지는 장면이에요. 아래 단계 설명이 그림의 각 장면과 1:1로 대응해요.

1. **생성자** — 1차 소스 저장, **웹 타입 추론**, 명부에서 초기화자·리스너 로딩, `main` 클래스 찾기. 이벤트는 아직 없어요.
2. **Starting** — 시계를 켜고 부트스트랩 컨텍스트와 이벤트 발행자를 준비한 뒤 `ApplicationStartingEvent`.
3. **Environment 준비** — 명령행 인자를 넣고 `ApplicationEnvironmentPreparedEvent`. 이걸 들은 Boot 리스너가 **`application.yml`을 읽고 로깅을 초기화**해요([[05-07_외부_설정과_우선순위|05-07]], [[05-09_로깅|05-09]]). 끝나면 `spring.main.*`을 묶어요.
4. **배너** 출력.
5. **컨텍스트 생성** — `SERVLET`이면 `AnnotationConfigServletWebServerApplicationContext`, `NONE`이면 `AnnotationConfigApplicationContext`.
6. **컨텍스트 준비** — 초기화자 → `ApplicationContextInitializedEvent` → 부트스트랩 컨텍스트 닫기 → `Starting …` 로그 → 1차 소스 등록 → `ApplicationPreparedEvent`.
7. **`refresh()`** — [[02-16_refresh_완전_해부|02-16]]의 12단계. 12단계에서 포트가 열리고 `ServletWebServerInitializedEvent`·`ContextRefreshedEvent`.
8. **Started** — `Started … in` 로그 → `ApplicationStartedEvent` → Liveness `CORRECT`.
9. **Runner** — `@Order` 순으로 **메인 스레드에서** 실행.
10. **Ready** — `ApplicationReadyEvent` → Readiness `ACCEPTING_TRAFFIC` → 컨텍스트 반환.

어디서든 예외가 나면 **종료 코드 계산 → `ApplicationFailedEvent` → FailureAnalyzer 보고 → `close()` → 예외 재던짐**이에요.

### 4.1 시작 이벤트 — 누가 받을 수 있나

설계 메모의 'ContextPrepared'는 실제 클래스 이름이 `ApplicationContextInitializedEvent`예요(발행 메서드가 `contextPrepared()`).

| # | 이벤트 | 시점 | 빈 리스너 |
|:-:|---|---|:-:|
| 1 | `ApplicationStartingEvent` | `run()` 직후 | ✖ |
| 2 | `ApplicationEnvironmentPreparedEvent` | Environment 확정, 컨텍스트 없음 | ✖ |
| 3 | `ApplicationContextInitializedEvent` | 초기화자 후, 설계도 로딩 전 | ✖ |
| 4 | `ApplicationPreparedEvent` | 소스 로딩 후, `refresh()` 직전 | ✖ |
| — | `ServletWebServerInitializedEvent` · `ContextRefreshedEvent` | `refresh()` 12단계 | ✔ |
| 5 | `ApplicationStartedEvent` → Liveness `CORRECT` | Runner 전 | ✔ |
| 6 | `ApplicationReadyEvent` → Readiness `ACCEPTING_TRAFFIC` | Runner 후 | ✔ |
| ✖ | `ApplicationFailedEvent` | 실패 시 | Runner 단계 실패만 ✔ |

1~4를 받으려면 `addListeners()`나 `spring.factories`(`org.springframework.context.ApplicationListener=…`)로 등록해요. 이 리스너는 4번 직전에 컨텍스트로도 옮겨져 5·6번까지 받아요.

### 4.2 생성자가 정하는 네 가지

| 정하는 것 | 방법 | 바꾸는 법 |
|---|---|---|
| 1차 소스 | 생성자 인자 ([[05-04_SpringBootApplication_해부\|05-04]]) | `setSources()`·`spring.main.sources` |
| 웹 타입 | `WebApplicationType.deduce()` | `setWebApplicationType()`·`spring.main.web-application-type` |
| 시작 부품 | 명부의 `BootstrapRegistryInitializer`·`ApplicationContextInitializer`·`ApplicationListener` | `add…()` 메서드 |
| 메인 클래스 | 호출 스택에서 `main` 메서드를 가진 **첫 프레임** | `setMainApplicationClass()` |

**웹 타입 추론(Boot 4.0.1+)**: 모듈이 명부에 등록한 `WebApplicationType.Deducer`에게 먼저 물어요. `spring-boot-webmvc`의 판정기가 `@Order(10)`으로 WebFlux 판정기보다 앞서서, **MVC와 WebFlux가 함께 있으면 `SERVLET`**이에요(`WebClient`를 쓰려고 WebFlux를 넣은 MVC 앱). 아무도 답하지 않으면 `jakarta.servlet.Servlet`과 `ConfigurableWebApplicationContext`가 둘 다 있을 때 `SERVLET`, 아니면 `NONE`이에요.

### 4.3 Runner · 실패 분석 · 시작 시간

- **Runner** — `CommandLineRunner`는 인자를 `String...` 그대로, `ApplicationRunner`는 `--key=value` 옵션과 나머지를 나눈 `ApplicationArguments`로 받아요. 두 종류는 **섞여서** `@Order` 순으로 돌고, 예외가 나면 시작이 실패해요.
- **FailureAnalyzer** — 명부의 분석기들에게 차례로 예외를 보여 주고, 처음 나온 결과를 `APPLICATION FAILED TO START` 상자로 찍어요. 아무도 못 하면 `Application run failed` + 스택 트레이스예요.
- **시작 시간** — `Started … in 2.015 seconds (process running for 2.347)`의 앞 숫자는 `run()` 호출부터, 괄호는 JVM 기동부터예요. 단계별로 보려면 `ApplicationStartup`을 `BufferingApplicationStartup`(Boot)이나 `FlightRecorderApplicationStartup`(Framework, JFR)으로 바꿔요. Boot 단계는 `spring.boot.application.*`, refresh 단계는 `spring.context.*`·`spring.beans.instantiate`로 남아요.

---

## 5. 🟡 코드로 보기

> Boot 4.1.1 · JDK 21, `spring-boot-starter-webmvc`(5.3은 `-actuator` 추가)로 실행했어요. `package`·`import`는 생략했고, 로그는 핵심 줄만 줄여 남겼어요. 시간은 실행마다 달라요.

### 5.1 최소 예제 — 이벤트 순서를 눈으로 보기

```java
@SpringBootApplication
public class CafeApplication {
    public static void main(String[] args) {
        SpringApplication app = new SpringApplication(CafeApplication.class);          // ①
        app.addBootstrapRegistryInitializer(registry ->
                registry.addCloseListener(e -> System.out.println("[부트스트랩] 닫힘")));
        app.addInitializers(ctx -> System.out.println("[초기화자] " + ctx.getClass().getSimpleName()));
        app.addListeners(new StartupEventPrinter());                                    // ②
        app.setBanner((env, source, out) -> out.println("[배너] ☕ Spring Café"));        // ③
        app.run(args);
    }
}

class StartupEventPrinter implements ApplicationListener<ApplicationEvent> {
    public void onApplicationEvent(ApplicationEvent event) {
        String name = switch (event) {
            case AvailabilityChangeEvent<?> e -> "AvailabilityChangeEvent → " + e.getState();
            case ApplicationEnvironmentPreparedEvent e ->
                    "ApplicationEnvironmentPreparedEvent (cafe.name=" + e.getEnvironment().getProperty("cafe.name") + ")";
            case SpringApplicationEvent e -> e.getClass().getSimpleName();
            case ContextRefreshedEvent e -> "ContextRefreshedEvent";
            case WebServerInitializedEvent e -> e.getClass().getSimpleName();
            default -> null;
        };
        if (name != null) System.out.println("[이벤트] " + name);
    }
}

@Component
class BeanEventListener {
    @EventListener
    void on(SpringApplicationEvent e) { System.out.println("  [빈 리스너] " + e.getClass().getSimpleName()); }   // ④
}

@Component @Order(1) class WarmUp implements ApplicationRunner {
    public void run(ApplicationArguments a) { System.out.println("[Runner 1] 옵션 " + a.getOptionNames() + ", 그 밖 " + a.getNonOptionArgs()); } }
@Component @Order(2) class Replay implements CommandLineRunner {
    public void run(String... a) { System.out.println("[Runner 2] " + Arrays.toString(a)); } }
// application.yml: cafe.name: "Spring Café 강남점" / 실행 인자: --server.port=0 --cafe.open=9 today
// 출력:
// [이벤트] ApplicationStartingEvent
// [이벤트] ApplicationEnvironmentPreparedEvent (cafe.name=Spring Café 강남점)
// [배너] ☕ Spring Café
// [초기화자] AnnotationConfigServletWebServerApplicationContext
// [이벤트] ApplicationContextInitializedEvent
// [부트스트랩] 닫힘
// INFO … : Starting CafeApplication using Java 21.0.12.1 with PID …
// [이벤트] ApplicationPreparedEvent
// INFO … : Tomcat started on port 37457 (http) with context path '/'
// [이벤트] ServletWebServerInitializedEvent
// [이벤트] ContextRefreshedEvent
// INFO … : Started CafeApplication in 2.015 seconds (process running for 2.347)
// [이벤트] ApplicationStartedEvent
//   [빈 리스너] ApplicationStartedEvent
// [이벤트] AvailabilityChangeEvent → CORRECT
// [Runner 1] 옵션 [cafe.open, server.port], 그 밖 [today]
// [Runner 2] [--server.port=0, --cafe.open=9, today]
// [이벤트] ApplicationReadyEvent
//   [빈 리스너] ApplicationReadyEvent
// [이벤트] AvailabilityChangeEvent → ACCEPTING_TRAFFIC
```

① 정적 `SpringApplication.run(...)`은 생성 + `run()`이에요. 인스턴스를 만들면 `run()` 전에 설정을 바꿀 수 있어요.
② 이렇게 넣은 리스너는 **모든** 이벤트를 받아요. 둘째 줄에 벌써 yml 값이 보이는 건 같은 방송을 먼저 들은 Boot 리스너가 파일을 읽었기 때문이에요(🔬 2).
③ 배너는 Environment 준비 **뒤**라 `${cafe.name}` 같은 값을 쓸 수 있어요. `Starting …` 로그는 초기화자보다도 뒤예요.
④ 빈 리스너는 Started부터 받아요. 앞의 네 이벤트는 **조용히** 놓쳐요.

### 5.2 생성자가 고른 것 들여다보기

`app.getWebApplicationType()`, `getInitializers()`, `getListeners()`와 `run()`이 돌려준 컨텍스트를 찍었어요.

| | `spring-boot-starter`만 | `-webmvc` | `-webmvc` + `--spring.main.web-application-type=none` |
|---|---|---|---|
| 웹 타입(생성자) | `NONE` | `SERVLET` | `SERVLET` |
| 초기화자 · 리스너 | 5 · 7개 | 6(+ `ServerPortInfoApplicationContextInitializer`) · 7개 | 6 · 7개 |
| 컨텍스트 | `AnnotationConfigApplicationContext` | `AnnotationConfigServletWebServerApplicationContext` | `AnnotationConfigApplicationContext` |
| Environment | `ApplicationEnvironment` | `ApplicationServletEnvironment` | `ApplicationEnvironment` |

셋째 열이 핵심이에요. 생성자 추론은 `SERVLET`이지만 Environment 준비 끝의 `spring.main.*` 바인딩이 **덮어써서** 컨텍스트는 `NONE`용이고, Environment도 일반 것으로 **변환**됐어요.

### 5.3 실무 예제 — Spring Café 개점 준비

캐시를 채운 뒤 손님을 받고 단계별 시간을 남겨요. (`Http.get(env, path)`는 `localhost:${local.server.port}`에 GET하는 도우미예요.)

```java
public static void main(String[] args) {
    SpringApplication app = new SpringApplication(CafeApplication.class);
    app.setApplicationStartup(new BufferingApplicationStartup(4096));            // ①
    app.addListeners((ApplicationListener<ApplicationFailedEvent>) e ->           // ② 실패 알림 (5.4)
            System.out.println("[알림] 개점 실패: " + e.getException().getClass().getSimpleName()));
    var context = app.run(args);
    System.out.println("[run() 반환 후] " + Http.get(context.getEnvironment(), "/actuator/health/readiness"));
}

@Component @Order(1)
class MenuCacheWarmer implements ApplicationRunner {
    public void run(ApplicationArguments args) throws Exception {
        Thread.sleep(300);                                                       // ③ 캐시 채우기 흉내
        System.out.println("[Runner] 메뉴 캐시 워밍업 완료");
    }
}

@Component @Order(2)
record TrafficProbe(Environment env) implements ApplicationRunner {              // ④ 실험용
    public void run(ApplicationArguments args) throws Exception {
        System.out.println("[Runner 중] " + Http.get(env, "/menus") + " · " + Http.get(env, "/actuator/health/readiness"));
    }
}

@Component
record OpeningAnnouncer(Environment env, BufferingApplicationStartup startup) {  // ⑤
    @EventListener
    void onReady(ApplicationReadyEvent event) throws Exception {
        System.out.println("[Ready 후] " + Http.get(env, "/actuator/health/readiness"));   // ⑥
        System.out.println("☕ 개점! 준비 시간 " + event.getTimeTaken().toMillis() + "ms");
        startup.getBufferedTimeline().getEvents().stream()                                 // ⑦
                .filter(e -> e.getStartupStep().getName().matches("spring\\.boot\\.application\\..*|spring\\.context\\.refresh"))
                .forEach(e -> System.out.printf("  %-45s %5dms%n", e.getStartupStep().getName(), e.getDuration().toMillis()));
    }
}
// 실행 인자: --server.port=0 --cafe.payment.api-key=test-key
// 출력:
// INFO … : Started CafeApplication in 1.928 seconds (process running for 2.347)
// [Runner] 메뉴 캐시 워밍업 완료
// [Runner 중] /menus → 200 [{"name":"아메리카노","price":4500},…] · /actuator/health/readiness → 503 {"status":"OUT_OF_SERVICE"}
// [Ready 후] /actuator/health/readiness → 503 {"status":"OUT_OF_SERVICE"}
// ☕ 개점! 준비 시간 2665ms
//   spring.boot.application.starting                 34ms
//   spring.boot.application.environment-prepared    313ms
//   spring.boot.application.context-prepared          0ms
//   spring.boot.application.context-loaded            8ms
//   spring.context.refresh                         1392ms
//   spring.boot.application.started                  85ms
// [run() 반환 후] /actuator/health/readiness → 200 {"status":"UP"}
```

① `run()` **전에** 불러야 해요. 컨텍스트에 전달돼 `applicationStartup` 빈이 되고, ⑤처럼 주입받을 수 있어요.
② 빈 리스너로는 놓치는 실패가 있어서 `addListeners()`로 걸어요(함정 1).
③ Runner는 메인 스레드에서 돌고, 끝나야 Ready가 나가요. "트래픽 전에 끝나야 하는 일"에 맞아요.
④ Runner 도중에도 **포트는 이미 열려** `/menus`가 200이에요. readiness는 `OUT_OF_SERVICE`(내부 `REFUSING_TRAFFIC`)라 readiness를 보는 쿠버네티스·로드밸런서만 요청을 보내지 않아요.
⑥ Ready 리스너 안에서도 readiness는 **아직** 503이에요(오해 3).
⑦ 타임라인은 단계가 **끝난 순서**로 쌓여 진행 중인 `ready`는 아직 없어요. `spring.beans.instantiate`를 정렬하면 느린 빈이 나와요(이 실행에선 `tomcatServletWebServerFactory` 107ms).

### 5.4 실무 예제 — 결제 키 누락을 친절하게 알리기

```java
@Component
class PaymentClient {
    PaymentClient(@Value("${cafe.payment.api-key:}") String apiKey) {
        if (apiKey.isBlank()) throw new PaymentKeyMissingException("cafe.payment.api-key");   // ①
    }
}

class PaymentKeyMissingFailureAnalyzer extends AbstractFailureAnalyzer<PaymentKeyMissingException> {
    protected FailureAnalysis analyze(Throwable rootFailure, PaymentKeyMissingException cause) {  // ②
        return new FailureAnalysis(
                "결제 대행사 API 키(" + cause.property() + ")가 설정되지 않아 PaymentClient를 만들 수 없어요.",
                "환경 변수 CAFE_PAYMENT_API_KEY를 설정하거나, 로컬에서는 application-local.yml에 키를 넣어 주세요.",
                cause);
    }
}
// META-INF/spring.factories   ③
// org.springframework.boot.diagnostics.FailureAnalyzer=cafe.PaymentKeyMissingFailureAnalyzer

// 키 없이 실행한 출력 (종료 코드 1):
// [알림] 개점 실패: BeanCreationException
// ***************************
// APPLICATION FAILED TO START
// ***************************
// Description:
// 결제 대행사 API 키(cafe.payment.api-key)가 설정되지 않아 PaymentClient를 만들 수 없어요.
// Action:
// 환경 변수 CAFE_PAYMENT_API_KEY를 설정하거나, 로컬에서는 application-local.yml에 키를 넣어 주세요.
```

① `property()` 접근자를 가진 `RuntimeException`이에요(생략). 던지면 `BeanCreationException` 등으로 여러 겹 감싸져요.
② `AbstractFailureAnalyzer<T>`가 원인 사슬에서 `T`를 찾아 줘요. 못 찾으면 `null`로 다음 분석기에 넘겨요. `BeanFactory`·`Environment`는 생성자 인자로 받아요.
③ 분석기는 빈이 아니라 명부에 등록해요. 컨텍스트가 생기기 전에도 실패할 수 있으니까요.

> [!note] 🕰 버전별 차이 — Boot 4.1의 `FailureAnalyzedException`
> 4.1.0부터는 `throw new FailureAnalyzedException(설명, 조치)`처럼 **예외가 분석 결과를 직접** 들고 다닐 수 있어요. 등록된 분석기가 모두 지나간 뒤 원인 사슬에서 찾아 같은 상자를 찍어요(실행 확인). 4.0 이하는 위의 분석기 방식이에요.

실패 지점만 바꿔 실행한 결과예요.

| 실패 상황 | 보고 | `addListeners()` 리스너 | 빈 `@EventListener` |
|---|---|:-:|:-:|
| 빈 생성 중, 분석 가능한 예외 (refresh 11단계) | 분석기 상자 | ✔ | ✖ |
| 빈 생성 중, 분석기 없는 예외 | `Application run failed` + 스택 트레이스 | ✔ | ✖ |
| 포트 충돌 (refresh 12단계) | `Web server failed to start. Port 18080 was already in use.` | ✔ | ✖ (WARN) |
| Runner에서 예외 | `Application run failed` + 스택 트레이스 | ✔ | ✔ |

> [!example] 🧪 직접 해보기
> 1. 5.3을 `--management.endpoints.web.exposure.include=health,startup`으로 띄우고 `/actuator/startup`을 GET, POST, 다시 GET 해 보세요. 실행 결과 GET은 289개 단계를 몇 번이든 보여 주지만(스냅숏), POST 뒤의 GET은 **0개**예요. POST는 버퍼를 **비워요**. 각 단계의 `parentId`로 트리를 다시 만들 수 있어요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`@Component`로 만든 `ApplicationListener<ApplicationStartingEvent>`도 불린다"
> **왜 그렇게 생각하기 쉬울까?** `ApplicationReadyEvent`는 `@Component` 리스너로 잘 받아지니까요.
> ✅ **사실**: 1~4번 이벤트는 `EventPublishingRunListener`가 **전용 방송기**로 `SpringApplication#getListeners()`에게만 보내요. 그 목록은 명부와 `addListeners()`로만 채워지고, 빈은 아직 없어요. 11장 문제 1처럼 **그냥 안 불려요**. Boot 문서도 이런 이벤트는 `@Bean`으로 등록할 수 없다고 적어요.

> [!failure] ❌ 오해 2: "Runner가 끝나야 포트가 열리니, Runner 동안엔 요청이 안 온다"
> **왜 그렇게 생각하기 쉬울까?** 문서가 Runner를 "시작 후, 트래픽을 받기 전 작업에 알맞다"고 설명하니까요.
> ✅ **사실**: 포트는 `refresh()` 12단계에서 **이미 열려요**(5.3 ④). 트래픽을 막는 건 **readiness 상태**이고, 그 신호를 보는 쪽(프로브, 로드밸런서)이 있어야 효과가 있어요.

> [!failure] ❌ 오해 3: "`ApplicationReadyEvent`를 받았으면 readiness는 이미 UP이다"
> **왜 그렇게 생각하기 쉬울까?** 이름이 'Ready'라서요.
> ✅ **사실**: `EventPublishingRunListener#ready()`는 Ready 이벤트를 **먼저** 발행하고, 리스너가 다 끝난 **뒤** `ACCEPTING_TRAFFIC`을 발행해요(5.3 ⑥). Ready 리스너의 동기 작업은 readiness 전환을 그만큼 늦춰요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 시작 실패 알림을 `@EventListener(ApplicationFailedEvent.class)` 빈으로
> **증상**: 빈 생성 실패나 포트 충돌 때 알림이 안 와요. 포트 충돌 때는 `Error calling ApplicationEventListener … has not been refreshed yet` WARN만 남아요.
> **원인**: `@EventListener`는 모든 싱글톤 생성 뒤에야 등록되고([[03-03_애플리케이션_이벤트|03-03]]), 실행할 때 컨텍스트에서 빈을 꺼내요. refresh가 실패하면 등록 전이거나(11단계) 빈을 못 꺼내요(12단계).
> **해결**: 실패 리스너는 `addListeners()`나 `spring.factories`로 등록해요.

> [!warning] ⚠️ 함정 2: Runner·Ready 리스너에서 오래 걸리는 일을 동기로
> **증상**: 배포 후 몇 분째 readiness가 `OUT_OF_SERVICE`이고, 쿠버네티스가 파드를 재시작해요.
> **원인**: Runner와 리스너는 **메인 스레드에서 차례로** 돌아요. 외부 API가 멈추면 시작도 멈춰요.
> **해결**: 트래픽 전 필수 작업만 Runner에 두고 **타임아웃**을 걸어요. 알림·통계는 Ready 이후 비동기로([[03-09_비동기와_스케줄링|03-09]]).

> [!warning] ⚠️ 함정 3: `spring.main.*`을 `@PropertySource`로 넣기
> **증상**: `@PropertySource` 파일에 `spring.main.banner-mode=off`를 적었는데 배너가 떠요.
> **원인**: `spring.main.*`은 Environment 준비 끝에 **한 번** 바인딩되는데, `@PropertySource`는 `refresh()` 5단계에서야 들어와요([[03-01_Environment와_프로파일|03-01]]).
> **해결**: `application.yml`·명령행·환경 변수에 두거나([[05-07_외부_설정과_우선순위|05-07]]), `run()` 전에 `setBannerMode()` 등을 불러요.

**베스트 프랙티스**

- **시작 작업의 자리** — 트래픽 전 필수면 Runner(+타임아웃), 다 뜬 뒤면 Ready + 비동기, 시작·종료가 짝이면 `SmartLifecycle`([[02-16_refresh_완전_해부|02-16]]), Environment를 바꾸려면 `EnvironmentPostProcessor`([[05-11_커스텀_자동_구성과_스타터|05-11]]).
- **초기 이벤트·실패 리스너는 명부로** — 라이브러리라면 사용자가 `main()`을 고치지 않아도 돼요.
- **반복되는 실패엔 분석기, 느리면 계측부터** — 운영 기본값은 `DEFAULT`로 두고 측정할 때만 `BufferingApplicationStartup`을 켜요.

---

## 8. 🔴 깊이 파기 — 내부 구현

**Boot 4.1.1 · Framework 7.0.9 소스**로 확인했어요. 핵심 줄만 남겼어요.

> [!info]- 🔬 소스 코드로 확인 1 — `run()` 본문과 두 준비 메서드 (펼치기)
> ```java
> Startup startup = Startup.create();
> DefaultBootstrapContext bootstrapContext = createBootstrapContext();
> SpringApplicationRunListeners listeners = getRunListeners(args);
> listeners.starting(bootstrapContext, this.mainApplicationClass);
> try {
>     ConfigurableEnvironment environment = prepareEnvironment(listeners, bootstrapContext, applicationArguments);
>     Banner printedBanner = printBanner(environment);
>     context = createApplicationContext();
>     prepareContext(bootstrapContext, context, environment, listeners, applicationArguments, printedBanner);
>     refreshContext(context);                     // 종료 훅 등록 → context.refresh()
>     afterRefresh(context, applicationArguments); // 빈 protected 훅
>     Duration timeTakenToStarted = startup.started();
>     /* Started 로그 */ listeners.started(context, timeTakenToStarted);
>     callRunners(context, applicationArguments);
> } catch (Throwable ex) { throw handleRunFailure(context, ex, listeners); }
> try { if (context.isRunning()) listeners.ready(context, startup.ready()); }
> catch (Throwable ex) { throw handleRunFailure(context, ex, null); }   // Ready 실패엔 Failed 이벤트 없음
> ```
> - **생성자**: `WebApplicationType.deduce()` → `SpringFactoriesLoader`로 세 부품(`@Order` 정렬) → `deduceMainApplicationClass()`(`StackWalker`).
> - **`prepareEnvironment()`**: 웹 타입별 Environment → 명령행 인자(**맨 앞**) → `environmentPrepared` → `bindToSpringApplication()`(`spring.main`) → `EnvironmentConverter`로 변환(5.2 셋째 열).
> - **`prepareContext()`**: `setEnvironment` → 순환 참조·오버라이딩 플래그 → `applyInitializers` → `contextPrepared` → `bootstrapContext.close()` → `Starting` 로그 → `springApplicationArguments` 싱글톤 → `load()`(`BeanDefinitionLoader`) → `contextLoaded`.
> - 컨텍스트는 `spring-boot-web-server`가 명부에 올린 `ServletWebServerApplicationContextFactory` 등이 자기 웹 타입일 때만 만들고, 아니면 `DefaultApplicationContextFactory`가 만들어요.
>
> 📁 `core/spring-boot/.../boot/SpringApplication.java`, `WebApplicationType.java` · `module/spring-boot-webmvc/.../WebMvcWebApplicationTypeDeducer.java`

> [!info]- 🔬 소스 코드로 확인 2 — 이벤트는 누가, 어떤 방송기로 보내나 (펼치기)
> `SpringApplicationRunListeners`는 메서드마다 `StartupStep`(`spring.boot.application.starting` … `ready`·`failed`)을 열고 닫으며 명부의 `EventPublishingRunListener`를 불러요.
> ```java
> public void contextLoaded(ConfigurableApplicationContext context) {
>     for (ApplicationListener<?> listener : this.application.getListeners()) {
>         context.addApplicationListener(listener);                 // 여기서 컨텍스트로 옮겨 감
>     }
>     multicastInitialEvent(new ApplicationPreparedEvent(this.application, this.args, context));
> }
> public void ready(ConfigurableApplicationContext context, Duration timeTaken) {
>     context.publishEvent(new ApplicationReadyEvent(this.application, this.args, context, timeTaken));
>     AvailabilityChangeEvent.publish(context, ReadinessState.ACCEPTING_TRAFFIC);   // Ready 리스너 뒤
> }
> ```
> - 1~4번은 `multicastInitialEvent()` — `application.getListeners()`만 담은 **전용** `SimpleApplicationEventMulticaster`로 방송해요(오해 1). 5·6번은 `context.publishEvent()`.
> - `failed()`: 컨텍스트가 활성이면 `publishEvent()`, 아니면 컨텍스트의 리스너들을 전용 방송기로 옮겨 `LoggingErrorHandler`와 함께 방송해요. 함정 1의 WARN이 이 처리기 로그예요.
> - 같은 방송을 듣는 Boot 리스너의 **순서**가 과정을 만들어요. EnvironmentPrepared에서 `EnvironmentPostProcessorApplicationListener`(`HIGHEST_PRECEDENCE + 10`)가 `ConfigDataEnvironmentPostProcessor`로 yml을 읽고, 다음으로 `LoggingApplicationListener`(`+ 20`)가 로깅을 초기화해요. 로깅 설정을 yml에 쓸 수 있는 이유예요.
> - 부트스트랩 컨텍스트는 `ConfigDataLoader` 등이 받는 `ConfigurableBootstrapContext`로, Environment를 만드는 **도중** 필요한 객체를 공유해요.
>
> 📁 `core/spring-boot/.../SpringApplicationRunListeners.java`, `context/event/EventPublishingRunListener.java`, `support/EnvironmentPostProcessorApplicationListener.java`, `context/logging/LoggingApplicationListener.java`

> [!info]- 🔬 소스 코드로 확인 3 — Runner, 실패 처리, 시간 재기 (펼치기)
> - `callRunners()`는 `getBeanNamesForType(Runner.class)`로 모아요. `Runner`는 두 인터페이스의 **패키지 전용 표식**(v3.2.0부터 확인)이라 한 줄로 섞여 정렬되고, `@Bean` 메서드의 `@Order`도 먹어요. 예외는 `ThrowingConsumer` 규칙대로 **런타임 예외는 그대로**, 체크 예외만 `IllegalStateException("Failed to execute ApplicationRunner")`로 감싸요.
> - `handleRunFailure()`: 종료 코드(`ExitCodeExceptionMapper` → `ExitCodeGenerator`) → `listeners.failed()` → `reportFailure()` → `context.close()`. `FailureAnalyzers`는 분석기를 `ArgumentResolver`(`BeanFactory`, `Environment`)로 만들고 **맨 끝에** `FailureAnalyzedException::analyze`를 덧붙여요.
> - `Startup.create()`: CRaC 클래스가 있으면 `CoordinatedRestoreAtCheckpointStartup`, 아니면 `StandardStartup`(`RuntimeMXBean#getUptime()`).
> - `StartupEndpoint`: GET(`@ReadOperation`) = 스냅숏, POST(`@WriteOperation`) = drain. `StartupEndpointAutoConfiguration`은 **설정된 구현이 `BufferingApplicationStartup`일 때만** 엔드포인트를 만들어요.
>
> 📁 `core/spring-boot/.../SpringApplication.java`, `Runner.java`, `diagnostics/FailureAnalyzers.java`, `diagnostics/FailureAnalyzedException.java`, `context/metrics/buffering/BufferingApplicationStartup.java` · `module/spring-boot-actuator/.../startup/StartupEndpoint.java`

> [!info]- 🔬 설계 의도 — 왜 '명부 + 이벤트'일까 (펼치기)
> - **`main()`을 고치지 않고 참여**: 로깅·설정 파일이 모두 명부의 리스너로 들어와요. `run()`에는 "yml을 읽어라"는 코드 없이 순서만 있어요.
> - **컨테이너 밖의 시간**: 로깅·설정은 컨테이너보다 먼저여야 해서 빈 없는 구간용 방송기를 뒀어요. 대가가 "빈 리스너는 못 받는다"예요.
> - **'뜬 것'과 '받을 준비'의 분리**: Started/Ready와 가용성 상태로 "살아 있지만 아직 트래픽은 거부"를 표현해요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 |
> |---|---|
> | Boot 1.0 (2014) | `SpringApplication`, `CommandLineRunner`, `SpringApplicationRunListener`, 명부 기반 부품 |
> | 1.3 · 1.4 | `ApplicationRunner`·`ApplicationReadyEvent` · `FailureAnalyzer` |
> | 1.5 | 옛 `ApplicationStartedEvent` → `ApplicationStartingEvent`로 이름 변경 |
> | 2.0 · 2.1 | `WebApplicationType`, **새** `ApplicationStartedEvent`(refresh 후 · Runner 전) · `ApplicationContextInitializedEvent` |
> | 2.3 ~ 2.6 | 가용성 상태(2.3) · `BootstrapRegistry`, `ApplicationContextFactory`, `BufferingApplicationStartup` + `startup` 엔드포인트(2.4) · `Duration timeTaken`, 단계 `…running` → `…ready`(2.6) |
> | 3.0 ~ 3.4 | `SpringApplicationHook`(3.0), `SpringApplication.from()`(3.1), `spring.main.keep-alive`·`Runner`(3.2), `logStartupInfo(context)`(3.4) |
> | **4.0** | 부트스트랩 클래스가 `org.springframework.boot.bootstrap`으로, `EnvironmentPostProcessor`가 `org.springframework.boot`로 이동 ([[16-08_부트_3에서_4_마이그레이션\|16-08]]) |
> | **4.0.1** | `deduce()` + 모듈별 `Deducer` (4.0.0까지 `deduceFromClasspath()`: WebFlux만 있고 MVC·Jersey가 없으면 REACTIVE) |
> | **4.1** | `FailureAnalyzedException`. 순환 참조·오버라이딩 허용 플래그를 초기화자 **전**에 설정(4.0.x는 뒤) |
>
> 뼈대(Environment → 컨텍스트 → refresh → Runner)는 1.x 그대로이고, 변화는 **이벤트 세분화**(1.5~2.3) → **계측·확장 지점**(2.4~3.x) → **판정의 모듈 위임**(4.0.1)으로 쌓였어요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 생성자: 1차 소스 · 웹 타입(MVC 우선) · 명부의 초기화자·리스너 · `main` 클래스.
> - `run()`: Starting → Environment(yml·로깅) → 배너 → 컨텍스트 생성·준비 → **`refresh()`** → Started → Runner → Ready.
> - 1~4번 이벤트는 **명부·`addListeners()` 리스너만** 받아요. 빈 리스너는 Started부터.
> - 포트는 refresh 12단계에서 열리고, 트래픽 신호는 Ready **뒤**의 `ACCEPTING_TRAFFIC`.
> - 🔑 **한 문장 암기**: "**명부로 부르고, 규정집을 만들고, 매니저를 세우고, 진열대를 채운 뒤 '영업 중'.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[02-16_refresh_완전_해부|02-16 refresh()]], [[03-01_Environment와_프로파일|03-01 Environment]], [[03-03_애플리케이션_이벤트|03-03 이벤트]], [[05-05_자동_구성의_원리|05-05 자동 구성]]
- 이 장을 기반으로 하는 개념: [[05-07_외부_설정과_우선순위|05-07 외부 설정]] → [[05-09_로깅|05-09 로깅]] → [[05-10_내장_웹_서버|05-10 내장 웹 서버]] → [[05-11_커스텀_자동_구성과_스타터|05-11 명부 확장]] → [[16-02_Health와_프로브|16-02 프로브]] → [[22-07_무중단_배포|22-07 무중단 배포]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** `spring-boot-starter`만으로 실행하면 A~H 중 무엇이 어떤 순서로 찍힐까요? (`main()`은 `SpringApplication.run(...)` 뒤에 `"H run() 반환"`을 찍어요.)

```java
@Component
class Quiz {
    @PostConstruct void init() { System.out.println("A @PostConstruct"); }
    @EventListener(ContextRefreshedEvent.class) void refreshed() { System.out.println("B ContextRefreshedEvent"); }
    @EventListener(ApplicationStartedEvent.class) void started() { System.out.println("C ApplicationStartedEvent"); }
    @EventListener(ApplicationReadyEvent.class) void ready() { System.out.println("D ApplicationReadyEvent"); }
}
@Component @Order(2) class SettlementRunner implements ApplicationRunner {
    public void run(ApplicationArguments args) { System.out.println("E ApplicationRunner @Order(2)"); } }
@Component @Order(1) class StockRunner implements CommandLineRunner {
    public void run(String... args) { System.out.println("F CommandLineRunner @Order(1)"); } }
@Component class StartingListener implements ApplicationListener<ApplicationStartingEvent> {
    public void onApplicationEvent(ApplicationStartingEvent e) { System.out.println("G ApplicationStartingEvent"); } }
```

> [!success]- 정답과 해설
> 실행 결과는 `A → B → (Started 로그) → C → F → E → D → H`예요. A는 refresh 11단계, B는 12단계, C·D는 `run()`이 보내요. Runner는 종류와 상관없이 **`@Order`로만** 섞여 정렬돼 F(1)가 E(2)보다 먼저예요. **G는 찍히지 않아요**(오해 1).

**문제 2. (버그 찾기)** 아래 `BootTimer`가 기록한 값으로 Ready 리스너에서 `now - BootTimer.startedAt`을 찍었더니 "시작 1782…ms"처럼 터무니없는 숫자가 나와요. 왜일까요?

```java
@Component
class BootTimer implements ApplicationListener<ApplicationStartingEvent> {
    static long startedAt;
    public void onApplicationEvent(ApplicationStartingEvent e) { startedAt = System.currentTimeMillis(); }
}
```

> [!success]- 정답과 해설
> `BootTimer`가 **한 번도 불리지 않아** `startedAt`이 0이라, 현재 시각(1970년부터의 밀리초)이 찍혔어요. `@Component`를 지우고 `app.addListeners(new BootTimer())`나 `spring.factories`로 등록하거나, 더 간단히 `report(ApplicationReadyEvent e)`에서 `e.getTimeTaken()`을 쓰세요.

**문제 3. (설계 선택)** 각 작업은 어디에 둘까요? (가) 인기 메뉴 캐시 채우기 — 손님 받기 전에 끝나야 함 (나) "강남점 개점" 슬랙 알림 — 실패해도 앱은 계속 (다) 시작 실패 시 운영팀 호출 — 포트 충돌이든 빈 오류든 (라) 사내 비밀 저장소의 DB 비밀번호를 Environment에 넣기 — `DataSource` 자동 구성보다 먼저

> [!success]- 정답과 해설
> - (가) **`ApplicationRunner` + 타임아웃**. Ready 전이고 그동안 readiness가 `REFUSING_TRAFFIC`이에요.
> - (나) **Ready 리스너 + 비동기**. 동기면 readiness가 늦어져요(오해 3).
> - (다) **`addListeners()`나 명부의 `ApplicationListener<ApplicationFailedEvent>`**(함정 1).
> - (라) **`EnvironmentPostProcessor`**(명부 등록). EnvironmentPrepared 단계라 자동 구성보다 훨씬 앞서요([[05-11_커스텀_자동_구성과_스타터|05-11]]).

---

## 12. 🎤 면접 질문

> [!question]- Q. `SpringApplication.run()`은 어떤 순서로 동작하나요?
> 생성자가 웹 타입을 추론하고 `spring.factories`에서 초기화자·리스너를 불러옵니다. `run()`은 Starting 이벤트 → Environment 준비(리스너가 설정 파일을 읽고 로깅 초기화) → 배너 → 웹 타입별 컨텍스트 생성 → 초기화자 실행 → 1차 소스 등록 → `refresh()` 한 번 → Started → Runner → Ready 순서입니다.
>
> ↳ **꼬리 질문**: `refresh()` 바깥에서 Boot가 더하는 일은? → Environment·로깅 준비, 컨텍스트 종류 선택, 종료 훅 등록, Runner, 가용성 상태 전환, 실패 분석입니다.

> [!question]- Q. 시작 이벤트 중 `@EventListener` 빈으로 받을 수 없는 것은?
> Starting, EnvironmentPrepared, ContextInitialized, Prepared입니다. 빈이 생기기 전에 전용 방송기로 `SpringApplication`의 리스너 목록에만 보내기 때문에 `addListeners()`나 `spring.factories`로 등록해야 합니다.
>
> ↳ **꼬리 질문**: `ApplicationFailedEvent`는? → Runner 단계 실패는 받지만, refresh 도중 실패는 놓칩니다.

> [!question]- Q. `ApplicationRunner`와 `CommandLineRunner`는 무엇이 다르고 언제 실행되나요?
> 둘 다 Started 뒤, Ready 앞에 메인 스레드에서 한 번, 섞여서 `@Order` 순으로 실행됩니다. 인자를 `String[]` 그대로 받느냐, 옵션을 나눈 `ApplicationArguments`로 받느냐가 다릅니다.
>
> ↳ **꼬리 질문**: Runner 도중 요청이 들어올 수 있나요? → 네, 포트는 이미 열려 있고 readiness 프로브를 쓰는 환경에서만 막힙니다.

> [!question]- Q. FailureAnalyzer는 무엇이고, 시작이 느릴 땐 무엇을 보나요?
> 실패 예외를 설명과 조치로 바꿔 보여 주는 확장 지점으로, `AbstractFailureAnalyzer<T>`를 상속해 `spring.factories`에 등록합니다(4.1부터 `FailureAnalyzedException`도 가능). 느릴 때는 `BufferingApplicationStartup` + `/actuator/startup`으로 단계와 느린 빈을 찾습니다.
>
> ↳ **꼬리 질문**: GET과 POST 차이는? → GET은 스냅숏, POST는 보여 준 뒤 버퍼를 비웁니다.

---

## ✅ 셀프 체크

- [ ] 생성자가 정하는 네 가지와 웹 타입 추론 규칙을 설명할 수 있다
- [ ] `run()`의 단계를 말하고 `Starting`·`Tomcat started`·`Started … in` 로그가 어느 단계인지 짚을 수 있다
- [ ] 빈 리스너로 받을 수 없는 이벤트를 알고 알맞은 등록 방법을 고를 수 있다
- [ ] 시작 작업을 Runner·Ready 리스너·`EnvironmentPostProcessor` 중 어디에 둘지 readiness와 함께 정할 수 있다
- [ ] 실패 분석기를 만들고 `BufferingApplicationStartup`·`/actuator/startup`으로 느린 단계를 찾을 수 있다

## 📚 참고 자료

- Spring Boot Reference (확인 2026-11-05): [SpringApplication](https://docs.spring.io/spring-boot/reference/features/spring-application.html) (Startup Failure · Application Events and Listeners · Web Environment · Runners · Application Startup tracking) · [Create Your Own FailureAnalyzer](https://docs.spring.io/spring-boot/how-to/application.html) · [Actuator API: startup](https://docs.spring.io/spring-boot/api/rest/actuator/startup.html)
- [Spring Framework Reference — Application Startup Tracking](https://docs.spring.io/spring-framework/reference/core/beans/context-introduction.html) — 확인 2026-11-05
- Spring Boot 위키 릴리스 노트(1.3 · 1.4 · 1.5 · 2.0 Migration · 2.4 · 2.6 · 3.2 · 4.0 Migration · 4.1) — 9장 표의 근거
- 소스 대조: `spring-boot` v4.1.1 — 8장 📁의 클래스들, `PortInUseFailureAnalyzer`, 모듈별 `spring.factories` / `spring-framework` v7.0.9 — `AbstractApplicationContext`, `ThrowingConsumer` / 태그 비교: spring-boot v3.0.0~v3.5.0(`Runner`), v4.0.0·v4.0.1·v4.0.6·v4.1.0(`SpringApplication`, `WebApplicationType`)
- 실행 확인: 5.1~5.4 전부(5.4 표의 실패 네 가지 포함), 🧪 1, 11장 문제 1 (Boot 4.1.1 · JDK 21)

---

⬅️ 이전: [[05-05_자동_구성의_원리|05-05 자동 구성의 원리]] · 🗺 [[05-00_부트_핵심_개요|파트 지도]] · ➡️ 다음: [[05-07_외부_설정과_우선순위|05-07 외부 설정]]
