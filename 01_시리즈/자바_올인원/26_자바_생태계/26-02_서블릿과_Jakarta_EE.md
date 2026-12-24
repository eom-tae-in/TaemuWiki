---
id: "26-02"
title: 서블릿과 Jakarta EE
part: "[[26-00_자바_생태계_지도]]"
level: 3
since: ""
checked_jdk: 25
status: review
prereq: ["[[26-01_생태계_지도]]", "[[14-03_ThreadPoolExecutor_해부]]", "[[13-14_ThreadLocal]]", "[[22-02_TCP_소켓_프로그래밍]]"]
aliases: [서블릿, Servlet, HttpServlet, 서블릿 컨테이너, 서블릿 생명주기, init service destroy, 필터, Filter, FilterChain, 톰캣, Tomcat, maxThreads, acceptCount, maxConnections, 스레드 풀 고갈, Jakarta EE, 자카르타 EE, javax jakarta, 네임스페이스 변경, Servlet 6.1, Jakarta EE 11, CDI, JAX-RS, Jakarta REST, 애플리케이션 서버]
tags: [java/ecosystem, java/concurrency, level/3, interview]
---

# 26-02. 서블릿과 Jakarta EE — 자바 웹의 바닥

> [!abstract] 🧭 이 노트의 자리
> **앞에서**(26-01) 자바 생태계 지도를 그렸어요. 이 노트는 그 지도의 가장 아래, **서블릿**이에요. Spring MVC의 `@GetMapping`도, Jakarta REST의 `@GET`도 결국 톰캣 같은 서블릿 컨테이너가 부르는 `service()` 메서드 위에서 돌아가요. 서블릿의 생명주기, 톰캣의 스레드 모델, 그리고 `javax` → `jakarta` 이름 변경이 왜 생태계 전체를 흔들었는지 정리해요.
> **이 노트**에서는 먼저 **미니 서블릿 컨테이너**(소켓 수락 스레드 + 작업 스레드 풀 + 필터 체인)를 JDK만으로 만들어 속을 들여다보고, 더 깊이에서 **진짜 톰캣 11**로 같은 실험을 다시 해요. 요청 200개를 작업 스레드 4개가 처리하는 동안 서블릿 객체는 **1개**, `init`은 **1번**이었고, 그 객체의 필드를 동기화 없이 센 값은 200이 아니라 **55~71**이었어요. 작업 스레드 4개 + 대기열 2칸에 느린 요청 12개가 몰리자 **6개는 처리, 6개는 바로 503**이었어요. `ThreadLocal`을 지우지 않으면 헤더 없는 요청이 **앞사람의 이름**으로 보였고, `javax`로 컴파일한 앱은 `jakarta` 컨테이너에서 `NoClassDefFoundError`였어요.
> **다음**은 이 위에 올라가는 Spring을, 자바 기능만으로 직접 만들어 보며 해부해요: [[26-03_Spring은_자바의_어떤_기능으로_만들어졌나|26-03 Spring은 자바의 어떤 기능으로 만들어졌나]]
>
> **본편** 약 30분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3

## 1. 한 문장으로, 그리고 비유

> **서블릿은 "HTTP 요청 하나를 받아 응답 하나를 만드는" 자바 객체의 규격이에요. 서블릿 컨테이너(톰캣·Jetty)가 소켓을 열고 HTTP를 해석하고 스레드를 배정한 뒤 서블릿의 `service()`를 불러 줘요. 서블릿 객체는 보통 하나만 만들어 모든 요청 스레드가 함께 쓰므로, 서블릿 안의 필드는 공유 상태예요. Jakarta EE는 서블릿을 비롯한 이런 서버용 API 규격의 모음이고, 2020년(Jakarta EE 9)에 패키지 이름이 `javax.*`에서 `jakarta.*`로 바뀌었어요.**

> [!tip] 🏭 자바 공장 비유 — 접수 창구와 작업대
> - **수락 스레드(acceptor)** = 공장 정문의 **접수원**. 손님(연결)을 받아 대기표를 주기만 해요.
> - **작업 스레드 풀(maxThreads)** = 정해진 수의 **작업자**. 대기열의 손님을 한 명씩 맡아요.
> - **서블릿** = 작업자들이 함께 쓰는 **작업대 하나**. 작업대 위에 메모지(필드)를 두면 모든 작업자가 같은 메모지에 써요(①의 55~71).
> - **필터 체인** = 작업대로 가기 전 거치는 **검문소 줄**(로그, 권한 확인). 검문소가 막으면 작업대까지 가지 않아요(①의 403).
> - **ThreadLocal** = 작업자 **개인 주머니**. 손님이 바뀌어도 주머니를 비우지 않으면 앞 손님의 물건이 다음 손님에게 나가요(③).
>
> **비유가 깨지는 지점**: 공장 작업자는 손님 한 명을 끝까지 맡지만, 톰캣의 NIO 커넥터는 **연결**과 **스레드**를 분리해요. 연결 수천 개를 열어 둔 채, 데이터가 도착한 연결에만 작업 스레드를 잠깐 배정해요. 그래서 "동시 연결 수"(maxConnections 8192)와 "동시 처리 수"(maxThreads 200)가 다른 숫자예요(③).

## 2. 서블릿의 생명주기와 스레드

```text
① 생명주기와 스레드 — 서블릿 객체 하나를 작업 스레드 4개가 함께 써요              (실측, 네 번: 동기화 없는 값만 55~71로 달라짐)
  요청 200개를 동시에 → 처리한 스레드 [exec-1, exec-2, exec-3, exec-4] | 서블릿 객체 1개, init 1번
  같은 필드를 동기화 없이 센 값 58 vs AtomicInteger 200 ← 요청 200개 중 142번의 증가가 사라짐
  필터 체인: 로그 필터가 감싼 횟수 201번, /hello/admin → 403(권한 필터가 서블릿 전에 멈춤)
```

진짜 서블릿은 이렇게 써요. 톰캣 11에 올려 돌린 코드예요(`real/TomcatLab.java`, 결과는 ⑤).
```java
@WebServlet("/hello")                                     // Jakarta Servlet 6.1
public class HelloServlet extends HttpServlet {
    private String greeting;                              // 모든 요청이 공유: init에서 한 번만 쓰고 읽기만
    private int count;                                    // ✗ 요청마다 count++ 하면 경쟁 상태

    @Override public void init() { greeting = getServletConfig().getInitParameter("greeting"); }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("text/plain; charset=UTF-8");
        resp.getWriter().println(greeting + " " + req.getParameter("name"));
    }

    @Override public void destroy() { /* 자원 정리 */ }
}
```

- **생명주기는 세 단계.** 컨테이너가 서블릿 클래스를 로딩해 객체를 **하나** 만들고, `init()`을 **한 번** 부른 뒤(첫 요청 때 또는 `loadOnStartup`이면 시작할 때), 요청마다 `service()` → `doGet()`/`doPost()`를 부르고, 앱을 내릴 때 `destroy()`를 한 번 불러요. 실측도 요청 200개 동안 객체 1개, `init` 1번이었어요.
- **그래서 필드는 공유 상태예요.** 작업 스레드 4개가 같은 객체의 `service()`를 **동시에** 실행했어요. 필드에 `count++`를 하면 읽기·더하기·쓰기 사이에 다른 스레드가 끼어들어 증가가 사라져요. 실측은 200번 증가 중 129~145번이 사라졌어요(13-05의 경쟁 조건). 서블릿 필드는 `init`에서 정한 설정이나 스레드 안전한 객체(`AtomicInteger`, 불변 객체, 커넥션 **풀**)만 두고, 요청별 값은 지역 변수나 요청 객체(`request.setAttribute`)에 둬요. Spring의 컨트롤러·서비스 빈도 기본이 싱글톤이라 같은 규칙이에요(26-03).
- **필터는 서블릿을 감싸는 체인.** `Filter.doFilter(req, res, chain)` 안에서 `chain.doFilter()`를 부르면 다음 필터(마지막엔 서블릿)로 넘어가고, 부르지 않으면 거기서 멈춰요. 실측의 로그 필터는 모든 요청(201번)을 감쌌고, 권한 필터는 `/hello/admin`을 서블릿에 닿기 전에 403으로 막았어요. 인증·로깅·인코딩·CORS 같은 공통 일을 여기서 해요. 책임 연쇄 패턴이에요(25-05). Spring Security도 서블릿 필터 하나(`DelegatingFilterProxy`) 안에 자기 필터 체인을 넣은 구조예요.
- **URL → 서블릿 연결.** `@WebServlet("/hello")`이나 `web.xml`로 경로를 서블릿에 매핑해요. Spring MVC는 서블릿 **하나**(`DispatcherServlet`)를 `/`에 매핑해 두고, 그 안에서 `@GetMapping`을 보고 컨트롤러 메서드를 다시 고르는 방식이에요. 그래서 Spring MVC 앱도 아래는 서블릿이에요.

**핵심 정리** — 서블릿 객체 1개, `init` 1번, 요청마다 `service`, 끝날 때 `destroy`(실측). 모든 요청 스레드가 한 객체를 공유하니 필드는 공유 상태(실측 200 → 55~71). 필터 체인이 서블릿을 감싸고, Spring MVC는 `DispatcherServlet` 하나 위에서 돌아요.

## 3. 톰캣의 스레드 모델 — 스레드가 모자라면

```text
② 작업 스레드 4개 + 대기열 2칸에 200ms짜리 요청 12개가 한꺼번에 오면                (실측, 네 번 같은 개수)
  200 → 6개, 걸린 시간 216~418ms
  503 → 6개, 걸린 시간 21~24ms
  거절(503) 횟수 6 | 큰 숫자로 바꾸면: 톰캣 기본은 maxThreads 200, acceptCount 100
```

```text
 클라이언트 연결 ──→ [OS 대기열: acceptCount 100] ──→ Acceptor 스레드 ──→ Poller(NIO 셀렉터, 연결 최대 maxConnections 8192)
                                                                              │ 데이터가 도착한 연결만
                                                                              ▼
                                                    작업 스레드 풀(maxThreads 200, minSpareThreads 10) ──→ 필터 체인 ──→ 서블릿
```

- **미니 컨테이너의 구조.** 수락 스레드 하나가 `ServerSocket.accept()`로 연결을 받고, `ThreadPoolExecutor`(코어·최대 스레드 4, `ArrayBlockingQueue` 2칸)에 넘겨요(14-03). 작업자 4명이 200ms씩 일하는 동안 2개는 대기열에서 기다려 6개가 처리됐어요(216\~418ms, 뒤로 갈수록 기다린 시간이 더해져요). 나머지 6개는 `RejectedExecutionException`이 나서 수락 스레드가 바로 503을 보냈어요(네 번 실행에서 21\~52ms).
- **실제 톰캣은 한 층이 더 있어요.** 톰캣의 NIO 커넥터는 연결을 받는 Acceptor, 연결들을 셀렉터로 지켜보는 Poller, 실제 요청을 처리하는 작업 스레드 풀로 나뉘어요(22-06). 기본값은 `maxThreads` 200, `minSpareThreads` 10, `maxConnections` 8192(NIO), `acceptCount` 100(OS의 연결 대기열 길이), `connectionTimeout` 60000ms(배포판 `server.xml`은 20000ms)예요. 작업 스레드가 모두 바쁘면 요청은 내부 대기열에서 기다리고, 연결이 `maxConnections`를 넘으면 OS 대기열에 쌓이며, 그것마저 차면 연결이 거절되거나 시간 초과돼요. 즉 톰캣은 미니 컨테이너처럼 스스로 503을 바로 보내지 않아요. 진짜 톰캣 11에서 같은 요청 12개를 보내 보니 503은 하나도 없이 **12개 모두 200**이었고, 늦은 요청이 616ms까지 기다렸어요(⑥). 503은 보통 앞단 로드 밸런서나 앱의 동시 처리 제한이 보내요.
- **스레드 고갈이 진짜 장애예요.** 요청 하나가 느린 외부 API를 10초 기다리면, 그 동안 작업 스레드 하나가 묶여요. 초당 20개 요청이 그 경로로 오면 10초 만에 200개 스레드가 모두 묶이고, **빠른 요청까지** 기다리게 돼요. 해결은 ① 외부 호출에 짧은 타임아웃(22-05), ② 느린 일은 별도 풀로 격리(벌크헤드), ③ 요청당 스레드를 아끼는 가상 스레드예요. Spring Boot 3.2+는 `spring.threads.virtual.enabled=true`(Java 21+)로 톰캣 요청 처리를 가상 스레드에 맡길 수 있어요(14-15, 26-04).
- **스레드 수를 무작정 늘리지 않아요.** 플랫폼 스레드는 스택 메모리와 문맥 전환 비용이 있고(14-15), DB 커넥션 풀(보통 수십 개)보다 작업 스레드가 훨씬 많으면 결국 커넥션을 기다리는 줄이 생길 뿐이에요. 병목이 어디인지(스레드, 커넥션, CPU) 먼저 재요.

**핵심 정리** — 수락 → 대기열 → 작업 스레드 풀 → 필터 → 서블릿(실측: 4 + 2칸에 12개 → 6개 처리, 6개 503). 톰캣 기본 maxThreads 200·maxConnections 8192·acceptCount 100, 연결과 처리 스레드는 분리. 느린 외부 호출이 스레드를 묶는 것이 고갈의 흔한 원인이고, 타임아웃·격리·가상 스레드로 막아요.

## 4. 스레드 풀과 ThreadLocal — 지우지 않으면 앞사람이 보여요

```text
③ 스레드 풀 + ThreadLocal을 지우지 않으면 — 작업 스레드 1개로 차례로 요청                (실측, 네 번 같음)
  kim → kim | (헤더 없음) → kim | lee → lee | (헤더 없음) → lee ← 헤더 없는 요청이 앞사람으로 보임
```

```java
public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain) throws IOException, ServletException {
    CURRENT_USER.set(resolveUser(req));                  // 요청 시작: 이 스레드의 주머니에 넣고
    try {
        chain.doFilter(req, res);
    } finally {
        CURRENT_USER.remove();                           // 요청 끝: 반드시 비워요(예외가 나도)
    }
}
```

- **왜 생기나.** 실측 서블릿은 `X-User` 헤더가 있으면 `ThreadLocal`에 넣기만 하고 지우지 않았어요. 작업 스레드는 요청이 끝나도 죽지 않고 **다음 요청에 재사용**되니, 헤더 없는 다음 요청이 앞사람의 `kim`을 그대로 읽었어요(13-14). 실제 서비스라면 다른 사람의 주문 내역이 보이는 보안 사고예요.
- **생태계 곳곳이 ThreadLocal이에요.** Spring의 `RequestContextHolder`(현재 요청), Spring Security의 `SecurityContextHolder`(현재 사용자, 기본 전략), 트랜잭션 동기화(`TransactionSynchronizationManager`, 26-03), 로깅의 MDC(요청 ID, 21-02)가 모두 "현재 스레드 = 현재 요청"이라는 가정 위에 있어요. 프레임워크는 필터·인터셉터의 `finally`에서 이것들을 지워 줘요. 직접 `ThreadLocal`을 쓸 때만 조심하면 돼요.
- **가정이 깨지는 곳.** 요청 처리 중에 `CompletableFuture.supplyAsync`나 다른 스레드 풀로 일을 넘기면, 그 스레드에는 주머니가 비어 있어요(퀴즈 2). 그래서 MDC나 보안 문맥을 넘기려면 데코레이터로 복사해 주고, JDK 25의 `ScopedValue`(JEP 506)는 범위가 끝나면 자동으로 사라지는 대안이에요(14-18).

**핵심 정리** — 작업 스레드는 재사용되니 `ThreadLocal`은 요청 끝(`finally`)에서 `remove()`(실측: 지우지 않으면 앞사람 `kim`이 보임). Spring의 요청·보안·트랜잭션·MDC가 모두 ThreadLocal 기반이고, 다른 스레드로 넘기면 비어 있어요.

## 5. `javax` → `jakarta` — 이름 하나가 생태계를 흔든 이유

```text
④ javax → jakarta — 옛 이름으로 컴파일한 앱을 새 이름의 컨테이너에 올리면(연습용 가짜 API)   (실측, 네 번 같음)
  javax로 컴파일한 앱 → Exception in thread "main" java.lang.NoClassDefFoundError: javax/servlet/Servlet
  jakarta로 다시 컴파일한 앱 → hello jakarta
```

- **무슨 일이 있었나.** 2017년 Oracle이 Java EE를 Eclipse 재단에 넘겼고, 이름은 Jakarta EE가 됐어요. 그런데 `javax` 패키지 이름(Java 상표)은 넘기지 않아서, 규격을 **바꾸려면** 새 이름이 필요했어요. 그래서 Jakarta EE 8(2019)은 Java EE 8과 같은 `javax`로 내고, Jakarta EE 9(2020-12)에서 모든 API를 `jakarta.*`로 옮겼어요(기능 변화는 거의 없이 이름만).
- **왜 "다시 컴파일"인가.** 클래스 파일은 상위 타입과 호출 대상을 `javax/servlet/Servlet` 같은 **이름**으로 적어 둬요(15-03). 이름이 다른 클래스는 JVM에게 완전히 다른 클래스라서, `jakarta` 컨테이너에 `javax`로 컴파일한 앱을 올리면 클래스를 로딩하는 순간 `NoClassDefFoundError`예요(실측). 소스의 `import`를 바꿔 다시 컴파일하자 동작했어요. 내 코드만이 아니라 **의존하는 모든 라이브러리**가 `jakarta` 버전이어야 해요.
- **생태계의 갈림길.** 톰캣 9는 `javax`(Servlet 4.0), 톰캣 10.0부터 `jakarta`(Servlet 5.0)예요. Spring Framework 6·Boot 3(2022)이 `jakarta`로 넘어가면서 `javax.persistence` → `jakarta.persistence`, `javax.validation` → `jakarta.validation`처럼 엔티티와 검증 코드까지 일괄 변경이 필요했어요. 바이트코드를 변환해 주는 도구(Apache Tomcat의 Jakarta EE 마이그레이션 도구)나 소스를 바꿔 주는 레시피(OpenRewrite)가 이때 많이 쓰였어요.
- **헷갈리기 쉬운 `javax`.** 모든 `javax`가 바뀐 건 아니에요. **JDK 안의** `javax.sql`, `javax.crypto`, `javax.net.ssl`, `javax.annotation.processing`은 그대로예요. 바뀐 건 **Java EE에서 온** `javax.servlet`, `javax.persistence`, `javax.validation`, `javax.annotation`(`@PostConstruct`), `javax.inject`(→ `jakarta.inject`), `javax.transaction` 등이에요(26-01 퀴즈 2).

| 버전 | 패키지 | 서블릿 | 대표 톰캣 | 최소 Java |
|---|---|---|---|---|
| Java EE 8 (2017) · Jakarta EE 8 (2019) | `javax` | 4.0 | 9.0 | 8 |
| Jakarta EE 9 (2020) · 9.1 (2021) | `jakarta` | 5.0 | 10.0 | 8(9.1부터 11도 지원) |
| Jakarta EE 10 (2022) | `jakarta` | 6.0 | 10.1 | 11 |
| Jakarta EE 11 (2025) | `jakarta` | 6.1 | 11.0 | 17 |
| Jakarta EE 12 (개발 중, 2027 목표) | `jakarta` | 6.2(개발 중) | 12(개발 중) | 21 |

**핵심 정리** — Java 상표 때문에 Jakarta EE 9(2020)에서 `javax.*` → `jakarta.*`. 클래스 파일은 이름으로 참조하니 다시 컴파일해야 하고(실측 `NoClassDefFoundError`), 모든 의존 라이브러리가 함께 바뀌어야 해요. JDK의 `javax`(sql·crypto·net.ssl)는 그대로예요.

## 6. Jakarta EE 한 장 — 서블릿 말고 무엇이 있나

| 영역 | 규격(EE 11 기준) | 무엇을 정하나 | Spring에서 마주치는 모습 |
|---|---|---|---|
| 웹 | Servlet 6.1, Pages(JSP), WebSocket | HTTP 요청 처리, 필터, 세션 | Spring MVC의 바닥, `HttpServletRequest` |
| REST | RESTful Web Services(JAX-RS) | `@Path`·`@GET` 리소스 | Spring은 자체 `@RestController`를 씀 |
| 주입 | CDI, Dependency Injection(`@Inject`) | 빈의 범위·주입·이벤트 | Spring도 `jakarta.inject.Inject`를 인식 |
| 데이터 | Persistence(JPA) 3.2, Transactions, Data(EE 11 신규) | 엔티티 매핑, 트랜잭션 | Spring Data JPA + Hibernate |
| 검증·변환 | Validation 3.1, JSON Binding·Processing | `@NotNull`, JSON ↔ 객체 | `@Valid` 요청 검증 |
| 보안 | Security, Authentication | 인증·인가 규격 | Spring Security는 자체 방식 |

- **프로필은 세 가지.** 마이크로서비스용 **Core Profile**(CDI 일부, REST, JSON), 웹 앱용 **Web Profile**(서블릿, JPA, CDI 등), 전체 **Platform**이에요. Jakarta EE 11은 Core(2024-12), Web(2025-03), Platform(2025-06) 순으로 나왔고 Java 17 이상이 필요해요. WildFly·Open Liberty·Payara·GlassFish가 전체를 구현하고, 톰캣은 웹 쪽 일부(서블릿·JSP·WebSocket 등)만 구현해요.
- **Spring과의 관계.** Spring Boot 앱은 보통 "Jakarta EE 서버" 위가 아니라, 톰캣(서블릿 컨테이너)을 **jar 안에 넣고**(내장 톰캣) Spring이 나머지(DI, 트랜잭션, 보안)를 직접 해요. 그래도 서블릿·JPA·Validation 규격은 그대로 써서, Jakarta EE 버전이 곧 Spring의 기준선이 돼요(Spring Framework 7 = Jakarta EE 11).

**핵심 정리** — Jakarta EE = 웹(서블릿)·REST·CDI·JPA·Validation·보안 규격 모음, Core·Web·Platform 프로필. 톰캣은 웹 일부만, WildFly 등은 전체 구현. Spring Boot는 내장 톰캣 + 자기 DI지만 서블릿·JPA·Validation 규격 위에 있어요.

> [!example]- 🔮 예측해 보기: 성능을 높이려고 서블릿의 `init()`에서 DB `Connection`을 **하나** 열어 필드에 두고, 모든 요청이 그 연결로 쿼리를 보내게 했어요. 테스트에선 잘 됐는데, 운영에서 트래픽이 늘자 어떤 일이 생길까요? (클릭해서 정답 확인)
> **정답**: 두 가지가 터져요. ① **정확성** — `Connection`은 여러 스레드가 동시에 쓰도록 설계되지 않았고, 트랜잭션은 연결 단위라서 한 요청의 `setAutoCommit(false)`·`rollback()`이 같은 연결을 쓰는 다른 요청의 작업까지 되돌리거나 섞어요. ② **처리량** — 드라이버가 연결 하나에서 요청을 줄 세우므로, 작업 스레드 200개가 연결 하나 앞에서 기다려요. 스레드는 많아도 동시 처리는 사실상 1이에요. 해결은 **커넥션 풀**(HikariCP 등)을 필드에 두고, 요청마다 `try (Connection c = pool.getConnection())`로 빌려 쓰고 돌려주는 거예요(23-05).
> **흔한 오해**: "서블릿은 하나니까 필드에 두면 효율적이다" — 하나라서 **공유**되는 거예요. 공유해도 되는 건 스레드 안전하게 만든 객체(풀, 불변 설정)뿐이에요.
> **더 생각해 보기**: 같은 이유로 `SimpleDateFormat`을 서블릿 필드에 두면 어떤 문제가 생길까요? `DateTimeFormatter`는 왜 괜찮을까요?(08-07)

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 서블릿 = HTTP 요청 → 응답 규격, 컨테이너가 소켓·HTTP 해석·스레드 배정 후 `service()` 호출
> 2. 객체 1개·`init` 1번·요청마다 `service`·`destroy` 1번 → 필드는 공유 상태(실측 200 → 55~71)
> 3. 필터 체인이 서블릿을 감쌈(실측 403), Spring MVC는 `DispatcherServlet` 하나 위에서 동작
> 4. 톰캣: Acceptor → Poller(maxConnections 8192) → 작업 스레드(maxThreads 200), OS 대기열 acceptCount 100
> 5. 스레드가 모자라면 기다림·거절(실측 4 + 2칸 → 6개 처리, 6개 503), 느린 외부 호출이 고갈의 주범 → 타임아웃·격리·가상 스레드
> 6. 작업 스레드는 재사용 → ThreadLocal은 `finally`에서 `remove()`(실측 앞사람 `kim`)
> 7. Jakarta EE 9(2020) `javax` → `jakarta`, 다시 컴파일 필요(실측 `NoClassDefFoundError`), JDK의 `javax`는 그대로

## 8. ✅ 스스로 설명해 보기

- [ ] 서블릿의 생명주기와, 서블릿 필드가 위험한 이유를 설명할 수 있다
- [ ] 필터 체인이 동작하는 방식과 쓰임을 말할 수 있다
- [ ] 톰캣의 maxThreads·maxConnections·acceptCount가 각각 무엇을 정하는지 설명할 수 있다
- [ ] 스레드 풀 고갈이 생기는 과정과 막는 방법을 말할 수 있다
- [ ] `javax` → `jakarta` 변경의 이유와, 다시 컴파일해야 하는 이유를 설명할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. 서블릿 컨테이너는 보통 요청마다 서블릿 객체를 새로 만든다
> B. 필터에서 `chain.doFilter()`를 부르지 않으면 요청이 서블릿까지 가지 않는다
> C. 톰캣의 `maxConnections`와 `maxThreads`는 같은 값을 뜻하는 두 이름이다
> D. 작업 스레드 풀에서 `ThreadLocal`을 지우지 않으면 다음 요청이 앞 요청의 값을 볼 수 있다
> E. Jakarta EE 9에서 `javax.crypto`와 `javax.sql`도 `jakarta.*`로 바뀌었다
> **정답**: B, D
> **해설**: A — 객체는 하나, 요청마다 `service()`만 불러요(실측 객체 1개). C — 연결 수(8192)와 처리 스레드 수(200)는 달라요(NIO는 연결과 스레드를 분리). E — 바뀐 건 Java EE에서 온 API예요. JDK의 `javax`는 그대로예요.

> [!example]- 🧩 퀴즈 2: JDK 25에서 `java Quiz.java`로 실행해요. 출력 세 줄은? (클릭해서 정답 확인)
> ```java
> import java.util.concurrent.ExecutorService;
> import java.util.concurrent.Executors;
>
> public class Quiz {
>     static final ThreadLocal<String> USER = new ThreadLocal<>();
>     static final InheritableThreadLocal<String> TENANT = new InheritableThreadLocal<>();
>
>     public static void main(String[] args) throws Exception {
>         ExecutorService pool = Executors.newFixedThreadPool(1);
>         pool.submit(() -> USER.set("kim")).get();
>         String seen = pool.submit(() -> USER.get()).get();
>         pool.submit(USER::remove).get();
>         String after = pool.submit(() -> String.valueOf(USER.get())).get();
>         System.out.println(seen + " " + after + " " + USER.get());
>
>         String virt;
>         try (ExecutorService v = Executors.newVirtualThreadPerTaskExecutor()) {
>             v.submit(() -> USER.set("lee")).get();
>             virt = v.submit(() -> String.valueOf(USER.get())).get();
>         }
>         System.out.println(virt);
>
>         TENANT.set("main");
>         ExecutorService pool2 = Executors.newFixedThreadPool(1);
>         String first = pool2.submit(() -> TENANT.get()).get();
>         TENANT.set("changed");
>         String second = pool2.submit(() -> TENANT.get()).get();
>         System.out.println(first + " " + second);
>         pool.shutdown();
>         pool2.shutdown();
>     }
> }
> ```
> **정답**:
> ```text
> kim null null
> null
> main main
> ```
> **해설**: ① 스레드 1개짜리 풀이라 두 작업이 **같은 스레드**에서 돌아, 앞 작업이 넣은 `kim`이 다음 작업에 보여요(③의 누수와 같은 원리). `remove()` 뒤엔 `null`, `main` 스레드의 주머니는 처음부터 비어 있어 `null`. ② 가상 스레드 실행기는 작업마다 **새 스레드**라 앞 작업의 값이 없어요. 가상 스레드는 풀로 재사용하지 않는 게 원칙이라 이 누수가 구조적으로 사라져요(14-15). ③ `InheritableThreadLocal`은 스레드가 **만들어질 때** 부모 값을 복사해요. 풀의 스레드는 첫 `submit` 때 만들어지며 `main`을 복사했고, 그 뒤 부모가 값을 바꿔도 이미 만들어진 스레드에는 전해지지 않아요. 그래서 스레드 풀과 상속 ThreadLocal의 조합은 "처음 값이 굳는" 함정이 있어요. 기본 세 번과 Serial·Parallel·ZGC·`-Xint`에서 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[26-03_Spring은_자바의_어떤_기능으로_만들어졌나|26-03 Spring은 자바의 어떤 기능으로 만들어졌나]] — 컴포넌트 스캔, 생성자 주입, `@Transactional` 프록시, 자동 설정을 JDK 기능(클래스 파일 읽기·리플렉션·동적 프록시·클래스 경로 자원)만으로 직접 만들어 보며 Spring을 해부해요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(미니 컨테이너 해부, 톰캣 NIO 커넥터, 비동기 서블릿, 클래스 로더 격리) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/26-02/` (`MiniContainer.java` — ① 수락 스레드 + `ThreadPoolExecutor` + 필터 체인 + 서블릿 생명주기, ② 대기열이 차면 503, ③ `ThreadLocal` 누수, ④ 가짜 `javax`·`jakarta` API로 컴파일한 앱을 `work/`에서 실행; 만든 파일은 끝나면 지워요 / 퀴즈 확인 `quiz/Quiz.java`). **진짜 톰캣 11**은 `real/`에 있어요(`TomcatLab.java` ⑤~⑨, 메이븐 필요).

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/26-02
> java -Dstdout.encoding=UTF-8 MiniContainer.java
> java quiz/Quiz.java
> cd real && mvn -q dependency:get -Dartifact=javax.servlet:javax.servlet-api:4.0.1   # ⑨에서 쓰는 옛 API
> mvn -q compile exec:exec                                    # 진짜 톰캣
> ```
> **변형 과제**
> 1. ②의 `ThreadPoolExecutor`를 `Executors.newVirtualThreadPerTaskExecutor()`로 바꾸고 대기열 제한 대신 `Semaphore`로 동시 처리 수를 4로 묶어 보세요. 503 개수는 어떻게 바뀌나요?(14-15)
> 2. ③의 `WhoAmIServlet` 앞에 `try/finally`로 `CURRENT_USER.remove()`를 하는 필터를 추가하고, 헤더 없는 요청이 `익명`으로 바뀌는지 확인해 보세요.
> 3. ①의 `HelloServlet`에 `synchronized`를 붙인 버전과 `AtomicInteger`만 쓰는 버전을 만들어, 요청 200개를 처리하는 전체 시간을 비교해 보세요. 서블릿 전체를 잠그면 무엇을 잃나요?

#### 진짜 톰캣으로 다시

내장 톰캣 11.0.30을 코드로 띄우고, 미니 컨테이너와 같은 질문을 던졌어요.

```text
⑤ 진짜 톰캣 11.0.30.0 — 요청 400개, 요청마다 필드를 1,000번 증가, maxThreads 4
  응답 본문 "안녕 kim", 상태 {200=400}, 처리한 스레드 [http-nio-auto-1-exec-1, http-nio-auto-1-exec-2, http-nio-auto-1-exec-3, http-nio-auto-1-exec-4]
  서블릿 객체 1개, init 1번 | count++ 로 센 값 399930 vs AtomicInteger 401000
  /admin → 403 (필터에서 멈춤), 필터가 감싼 횟수 402
  톰캣을 내리면 destroy 1번
```

- **객체 하나, `init` 한 번, `destroy` 한 번.** 진짜 톰캣도 똑같았어요. 필드 `count++`는 요청이 짧으면 운 좋게 맞기도 해요(요청마다 100번씩 더했을 땐 손실이 없었어요). 1,000번씩 더하자 약 1,000번이 사라졌어요. **"테스트에선 맞았는데"가 경쟁 조건의 얼굴이에요.**

```text
⑥ 200ms짜리 요청 12개가 한꺼번에 — 진짜 톰캣은 503 대신 기다리게 해요
  maxThreads 4                                                  → {200=12}, 응답 시간 212~616ms, 모두 끝나기까지 627ms, 처리한 스레드 [플랫폼 스레드]
  maxThreads 4, maxConnections 4, acceptCount 2                 → {200=4, HttpConnectTimeoutException=5, HttpTimeoutException=3}, 응답 시간 211~214ms, 모두 끝나기까지 5007ms, 처리한 스레드 [플랫폼 스레드]
  maxThreads 4, maxConnections 4, acceptCount 2, keep-alive 없음 → {200=11, HttpConnectTimeoutException=1}, 응답 시간 206~1438ms, 모두 끝나기까지 2004ms, 처리한 스레드 [플랫폼 스레드]
```

- **톰캣은 503 대신 줄을 세워요.** 작업 스레드 4개가 12개를 넷씩 세 번에 나눠 맡아, 늦어도 0.6초 안에 모두 성공했어요.
- **연결 한도가 더 무서워요.** `maxConnections`를 4로 줄이자 4개만 성공하고 나머지는 **시간 초과**였어요. 일은 200ms면 끝나는데 왜 자리가 안 날까요? **keep-alive** 때문이에요. 응답을 보낸 뒤에도 연결이 살아 있어서 자리를 계속 차지해요. 연결을 바로 끊게 하자 대부분 처리됐어요(세 번은 12개 모두, 한 번은 11개. 나머지 하나는 OS 대기열이 넘쳐 연결부터 실패했어요).

```text
⑦ 200ms짜리 요청 1,000개가 한꺼번에 — 작업 스레드 200개(기본) vs 가상 스레드
  maxThreads 200, acceptCount 100(기본) → {200=1000}, 응답 시간 205~1269ms, 모두 끝나기까지 1368ms, 처리한 스레드 [플랫폼 스레드]
  가상 스레드,    acceptCount 100(기본) → {200=1000}, 응답 시간 246~1240ms, 모두 끝나기까지 1362ms, 처리한 스레드 [가상 스레드]
  maxThreads 200, acceptCount 1000      → {200=1000}, 응답 시간 230~1194ms, 모두 끝나기까지 1257ms, 처리한 스레드 [플랫폼 스레드]
  가상 스레드,    acceptCount 1000      → {200=1000}, 응답 시간 233~313ms, 모두 끝나기까지 349ms, 처리한 스레드 [가상 스레드]
```

- **가상 스레드도 문 앞은 넓혀 주지 않아요.** 1,000개가 한꺼번에 오면, 기본 `acceptCount` 100에서는 가상 스레드도 1.2초가 걸렸어요. OS 대기열이 넘쳐 **연결 자체가** 늦어졌기 때문이에요(리눅스는 넘친 연결 요청에 답하지 않고, 클라이언트 쪽 OS가 약 1초 뒤에 다시 보내요). 대기열을 1,000으로 늘리자 차이가 드러났어요. 작업 스레드 200개는 200개씩 다섯 번 돌아 1.2초, 가상 스레드는 **0.3초**였어요.

```text
⑧ ThreadLocal을 지우지 않는 서블릿 — 작업 스레드 1개
  kim → kim | (헤더 없음) → kim | lee → lee | (헤더 없음) → lee

⑨ javax로 컴파일한 서블릿을 진짜 톰캣 11에 올리면
  그대로 올림        → 500 java.lang.NoClassDefFoundError: javax/servlet/http/HttpServlet
  마이그레이션 도구로 변환 → 200 hello from jakarta.servlet.http.HttpServlet
```

- **ThreadLocal 누수도, `javax` 오류도 그대로예요.** 톰캣이 대신 막아 주지 않아요. 옛 jar를 고칠 수 없을 땐 톰캣 프로젝트의 마이그레이션 도구가 클래스 파일 속 이름을 바꿔 줘요. 다시 컴파일하지 않고도 200이 나왔어요.

### 🔬 내부 동작

#### 미니 컨테이너 해부

`MiniContainer`는 실제 컨테이너의 뼈대만 남겼어요. 수락 스레드가 `accept()`한 소켓을 `workers.execute()`로 넘기고, 풀이 거절하면(`RejectedExecutionException`) 그 자리에서 503을 써요. 작업 스레드는 요청 줄과 헤더를 읽어 `Request`를 만들고, 경로 접두사로 서블릿을 찾은 뒤, 처음이면 `synchronized` 블록 안에서 `init`을 한 번 부르고(이중 초기화 방지), 필터 목록을 재귀 람다로 이어 마지막에 `service`를 불러요. 실제 톰캣은 여기에 HTTP/1.1 keep-alive(연결 하나로 여러 요청), 청크 전송, HTTP/2, 세션, 웹 앱별 클래스 로더, JMX 모니터링이 더해진 거예요.

#### 톰캣 NIO 커넥터

`ServerSocket`으로 스레드 하나가 연결 하나를 맡는 블로킹 방식(BIO)은 연결이 많으면 스레드가 부족해요. 톰캣 8.0부터 기본인 NIO 커넥터는 `Selector`(22-06)로 수천 개 연결을 소수의 Poller 스레드가 지켜보다가, 요청 데이터가 읽힐 준비가 된 연결만 작업 스레드에 넘겨요. 그래서 keep-alive로 열어만 두고 쉬는 연결은 작업 스레드를 차지하지 않아요. 다만 서블릿 코드 자체는 여전히 **블로킹**이라, 요청을 처리하는 동안은 스레드 하나를 써요. 이 한계를 넘으려는 게 리액티브(WebFlux + Netty)와 가상 스레드예요(26-05).

#### 비동기 서블릿

Servlet 3.0(2009)은 `request.startAsync()`로 작업 스레드를 먼저 풀에 돌려주고, 나중에 다른 스레드가 응답을 완성하는 비동기 처리를 넣었어요. Servlet 3.1은 논블로킹 입출력(`ReadListener`·`WriteListener`)을 더했어요. Spring MVC의 `DeferredResult`·`Callable` 반환이 이 위에 있어요. 코드가 복잡해지는 대가로 스레드를 아끼는 방식인데, 가상 스레드가 나온 뒤로는 "블로킹 코드 그대로, 스레드는 싸게"가 더 단순한 선택이 됐어요.

#### 웹 앱마다 클래스 로더

전통적인 톰캣·EE 서버는 서버 하나에 `war` 여러 개를 올려요. 각 웹 앱은 **자기 클래스 로더**를 가져서, 앱 A의 Jackson 2.15와 앱 B의 Jackson 2.17이 충돌하지 않아요. 이 로더는 부모 위임을 일부 뒤집어(웹 앱 우선) `WEB-INF/lib`를 먼저 봐요(15-09·15-10). 앱을 내렸다 올릴 때 이 로더가 GC되지 않으면 Metaspace 누수가 생기는데, 흔한 원인이 지우지 않은 `ThreadLocal`과 드라이버 등록이에요(③). Spring Boot의 실행 가능한 jar는 앱 하나에 톰캣 하나라 이 문제가 거의 사라졌어요.

### 🕰️ 버전별 변화

| 시기 | 변화 |
|---|---|
| 1997 · 1999 | 서블릿 1.0 · J2EE 1.2(서블릿 2.2, `web.xml`과 war) |
| 2009 | Servlet 3.0(Java EE 6): `@WebServlet` 애너테이션, 비동기 서블릿 |
| 2013 · 2017 | Servlet 3.1(논블로킹 I/O) · Servlet 4.0(Java EE 8, HTTP/2) |
| 2014 · 2016 | 톰캣 8.0: NIO 커넥터가 기본 · 톰캣 8.5: BIO 커넥터 제거 |
| 2017 · 2019 | Java EE를 Eclipse 재단으로 이관 · Jakarta EE 8(`javax` 유지) |
| 2020 · 2021 | Jakarta EE 9(`jakarta`, Servlet 5.0, 톰캣 10.0) · 9.1(Java 11) |
| 2022 | Jakarta EE 10(Servlet 6.0, 톰캣 10.1), Spring 6·Boot 3이 `jakarta`로 |
| 2023 | JDK 21 가상 스레드, Boot 3.2 `spring.threads.virtual.enabled` |
| 2025 | Jakarta EE 11(Servlet 6.1, Java 17+, 톰캣 11), Spring Framework 7·Boot 4(Undertow 제외) |
| 2026 | 톰캣 11.0.27(2026-10), Jakarta EE 12·Servlet 6.2·톰캣 12 개발 중 |

### 🔁 다른 언어로 치면

- **Python**: WSGI(동기)·ASGI(비동기)가 서블릿 규격과 같은 자리예요. Gunicorn·Uvicorn이 컨테이너, Django·FastAPI가 그 위의 프레임워크예요. 프로세스·워커 수가 톰캣의 `maxThreads`에 해당해요.
- **C#/.NET**: ASP.NET Core의 Kestrel이 서버, 미들웨어 파이프라인이 필터 체인이에요. 요청마다 스레드를 막지 않는 `async/await`가 기본이라 스레드 고갈을 언어 차원에서 줄여요.
- **Go**: `net/http`가 연결마다 고루틴을 띄워요. 고루틴이 싸서 "요청당 하나"가 자연스러운데, 자바의 가상 스레드가 같은 모델을 JVM에 가져왔어요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "Spring Boot를 쓰면 서블릿은 몰라도 된다"
> **사실**: Spring MVC 앱의 모든 요청은 톰캣 작업 스레드에서 `DispatcherServlet.service()`로 시작해요. 스레드 고갈, ThreadLocal 누수, 필터 순서, 요청 크기 제한 같은 운영 문제는 대부분 이 층에서 생겨요.

> [!bug] 🙅 흔한 오해: "maxThreads를 1000으로 올리면 처리량이 5배가 된다"
> **사실**: 병목이 DB 커넥션 풀(예: 20개)이나 CPU라면 스레드만 늘려도 기다리는 줄이 길어질 뿐이고, 스레드마다 스택 메모리와 문맥 전환 비용이 붙어요. 병목을 먼저 찾고, 기다림이 많은 일이면 가상 스레드를 검토해요.

> [!bug] 🙅 흔한 오해: "`javax` → `jakarta`는 import만 바꾸면 끝"
> **사실**: 내 코드뿐 아니라 **모든 의존 라이브러리**가 `jakarta` 버전이어야 하고, 설정 파일(`persistence.xml`의 규격 이름, `web.xml` 스키마), 리플렉션으로 이름을 쓰는 코드, 문자열로 적힌 클래스 이름까지 바꿔야 해요. 하나라도 `javax`가 남으면 실측처럼 그 클래스를 처음 쓰는 순간 깨져요.

### 🏭 20년차 실무 노트

- **스레드 덤프가 첫 번째 도구예요.** "서버가 멈췄다"면 `jcmd <pid> Thread.print`로 작업 스레드(`http-nio-8080-exec-*`)들이 어디서 기다리는지 봐요(18-02·18-04). 200개가 모두 같은 외부 API 호출이나 커넥션 풀 대기에 서 있으면 원인이 바로 보여요.
- **타임아웃은 세 겹으로.** 연결 타임아웃, 읽기 타임아웃, 전체 요청 타임아웃을 외부 호출마다 설정하고, 그 합이 톰캣·로드 밸런서의 타임아웃보다 짧게 맞춰요. 기본값이 "무한"인 클라이언트가 의외로 많아요.
- **필터 순서는 명시적으로.** 인증 필터보다 로깅 필터가 먼저면 인증 실패도 로그에 남고, 뒤면 안 남아요. Spring에서는 `@Order`나 `FilterRegistrationBean`으로 순서를 정해 두고, 보안 관련 필터는 테스트로 순서를 고정해요.

> [!danger] 🔥 실무 사고 — 다른 사람의 장바구니가 보였어요
> **증상**: 로그인하지 않은 사용자가 장바구니 페이지에 들어가면, 가끔 **다른 사람의 장바구니**가 보인다는 신고가 들어왔어요. 재현하려 해도 개발 환경에서는 잘 안 됐어요.
> **원인**: 인증 필터가 로그인 사용자를 `ThreadLocal`에 넣고, 장바구니 서비스가 그 값을 읽었어요. 그런데 로그인 안 한 요청은 필터가 **아무것도 하지 않고** 통과시켰고, 값을 지우는 코드가 없었어요. 운영의 작업 스레드는 재사용되니, 그 스레드가 직전에 처리한 로그인 사용자의 ID가 남아 있었어요(③과 같은 구조). 개발 환경은 요청이 적어 같은 스레드에 앞사람이 남는 일이 드물었어요.
> **해결**: 필터에서 요청 시작 시 항상 `set`(로그인 안 했으면 익명 값), 끝에서 `finally { remove(); }`를 하게 바꾸고, "로그인 요청 직후 같은 스레드로 비로그인 요청"을 보내는 회귀 테스트를 넣었어요(퀴즈 2의 스레드 1개 풀이 이 테스트에 딱 맞아요).
> **교훈**: 스레드 풀 위의 `ThreadLocal`은 **요청이 끝날 때 반드시 비운다**. 값을 "넣는 경로"마다가 아니라, 모든 요청이 거치는 `finally` 한 곳에서 비우세요.

### 🎤 면접 포인트

> [!question]- Q. 서블릿 컨테이너가 요청을 처리하는 과정과, 서블릿을 스레드 안전하게 만드는 방법을 설명해 주세요.
> **답변 뼈대**: 톰캣 같은 서블릿 컨테이너는 Acceptor 스레드가 연결을 받고, NIO Poller가 여러 연결을 지켜보다가 요청 데이터가 도착한 연결을 작업 스레드 풀에 넘깁니다. 작업 스레드는 HTTP를 해석해 요청·응답 객체를 만들고, 필터 체인을 거쳐 URL에 매핑된 서블릿의 `service` 메서드를 호출합니다. 서블릿 객체는 하나만 만들어 `init`을 한 번 부르고 모든 요청이 공유하므로, 필드에 요청별 상태를 두면 경쟁 상태가 생깁니다. 그래서 요청별 값은 지역 변수나 요청 객체에 두고, 필드에는 불변 설정이나 커넥션 풀처럼 스레드 안전한 객체만 둡니다. 또 작업 스레드는 재사용되므로 `ThreadLocal`에 요청 정보를 넣었다면 필터의 `finally`에서 반드시 지웁니다. 스레드가 모두 느린 외부 호출에 묶이면 다른 요청도 기다리게 되므로, 타임아웃과 격리, 필요하면 가상 스레드로 대응합니다.
> **꼬리 질문** → "`javax`에서 `jakarta`로 바뀐 이유와 영향은?" → Java EE가 Eclipse 재단으로 넘어갔지만 `javax` 이름은 Oracle의 상표라 규격을 발전시키려면 새 이름이 필요했고, Jakarta EE 9에서 패키지를 일괄 변경했습니다. 클래스 파일은 클래스를 이름으로 참조하므로 다시 컴파일해야 하고, 모든 의존 라이브러리가 `jakarta` 버전이어야 해서 Spring Boot 3 업그레이드의 가장 큰 작업이 됐습니다.

### 🔗 근거

- 실행 확인(JDK 25.0.5.1, 톰캣 11.0.30, CPU 4개): `real/TomcatLab.java`(⑤~⑨, 다섯 번 실행. 시간과 ⑥ 셋째 줄의 성공 개수는 실행마다 조금 달랐고 표는 마지막 결과), `jakartaee-migration` 1.0.13
- 실행 확인(JDK 25.0.4.1): `MiniContainer.java`(① 서블릿 객체 1개·`init` 1번·동기화 없는 값 55~71 vs 200·필터 201번·403, ② 4 + 2칸에 12개 → 200 6개·503 6개, ③ ThreadLocal 누수, ④ `javax`로 컴파일한 앱의 `NoClassDefFoundError`; 네 번 실행), 퀴즈 2(기본 세 번 + Serial·Parallel·ZGC·`-Xint` 동일)
- 2026-10-30 확인: [Tomcat 11 HTTP 커넥터 설정(기본값)](https://tomcat.apache.org/tomcat-11.0-doc/config/http.html), [Tomcat 버전 표](https://tomcat.apache.org/whichversion.html), [Jakarta Servlet 6.1](https://jakarta.ee/specifications/servlet/6.1/), [Jakarta Servlet 6.2](https://jakarta.ee/specifications/servlet/6.2/), [Jakarta EE 11 출시](https://newsroom.eclipse.org/node/42318), [Jakarta EE 12](https://jakarta.ee/specifications/platform/12/), [Jakarta EE 9 발표](https://jakartaee.github.io/platform/jakartaee9/JakartaEE9), [Spring Boot 4.1 시스템 요구 사항](https://docs.spring.io/spring-boot/4.1/system-requirements.html), [Spring Boot 가상 스레드 설정](https://docs.spring.io/spring-boot/3.3/reference/features/task-execution-and-scheduling.html)
- Jakarta Servlet 명세(생명주기·필터·비동기 처리), JEP 444(가상 스레드)·506(Scoped Values)
