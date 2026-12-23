---
id: "05-01"
title: "Spring Boot는 왜 태어났나"
part: "05 Spring Boot 핵심"
track: "부트"
type: chapter
level: 입문
status: 완료
animation: 없음
star: true
verified: 2026-11-05
versions: "Spring Framework 7.0 · Spring Boot 4.1 (예제는 Boot 4.1.1 · JDK 21에서 실행 확인)"
tags: [spring, spring/boot]
---

# 05-01. Spring Boot는 왜 태어났나

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 스프링이 있는데 왜 부트가 따로 필요했을까?
>
> 이 장을 마치면,
> - 2013년 무렵 스프링 셋업의 고통(XML 설정 · 버전 맞추기 · WAR 배포)을 **예로 설명할 수 있어요**
> - 부트의 4대 핵심(스타터 · 자동 구성 · 내장 서버 · Actuator)이 각각 어떤 고통을 푸는지 **짝지을 수 있어요**
> - Opinionated defaults와 Convention over Configuration을 구분하고, 기본값을 **언제 따르고 어떻게 바꿀지 고를 수 있어요**
> - "부트는 새 프레임워크가 아니라 스프링을 조립하는 도구"라는 말을 **실행 결과로 보여 줄 수 있어요**
> - Boot 1 → 4의 큰 전환점을 **연도와 이유로 말할 수 있어요**
>
> ⏱ 35분 · 난이도 🟢 입문 · ⭐ 핵심 · 선수 지식: [[02-01_스프링의_탄생과_철학|02-01 스프링의 철학]], [[01-10_서블릿과_서블릿_컨테이너|01-10 서블릿 컨테이너]] (몰라도 읽을 수 있어요) · 📌 기준 Spring Framework 7.0 · Boot 4.1 (확인 2026-11-05)

> **한 줄 요약**: 스프링은 무엇이든 만들 수 있는 **부품 상자**였지만 조립은 개발자 몫이었어요. 부트는 그 조립을 대신해요 — **스타터**로 서로 맞는 부품을, **자동 구성**으로 배선을, **내장 서버**로 실행을, **Actuator**로 운영 계기판을 미리 맞춰 두고, 내가 다르게 하고 싶으면 **비켜 줘요**.

🗺 **지금 어디쯤?** `부트` › `05 Spring Boot 핵심` › **Spring Boot는 왜 태어났나** — 04 파트까지 IoC 컨테이너·핵심 기능·AOP라는 스프링의 **엔진**을 봤어요. 이 장에서는 그 엔진을 **누가, 왜 대신 조립하게 됐는지** 큰 그림을 잡아요. 다음 장 [[05-02_프로젝트_생성과_구조|05-02]]에서는 start.spring.io로 만든 프로젝트의 파일을 하나하나 열어 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **Spring Boot** | 스프링 앱을 빠르게 만들고 바로 실행하도록 **조립을 대신해 주는** 스프링 프로젝트 |
| **WAR(Web Application Archive)** | 외부 서블릿 컨테이너(톰캣 등)에 **올려야** 실행되는 웹 앱 묶음 |
| **내장 서버(embedded server)** | 앱 안에 라이브러리로 들어 있어 **앱이 직접 띄우는** 웹 서버 |
| **실행 가능한 jar** | 코드와 모든 의존성을 담아 `java -jar`로 실행하는 jar (uber · fat jar) |
| **전이 의존성(transitive dependency)** | 내가 넣은 라이브러리가 **다시 필요로 하는** 라이브러리 |
| **BOM(Bill of Materials)** | "이 라이브러리들은 이 버전끼리 쓰세요"라는 **버전 목록** |
| **스타터(starter)** | 기능 하나에 필요한 의존성을 묶은 **세트 의존성** |
| **자동 구성(auto-configuration)** | 클래스패스와 설정을 보고 필요한 빈을 **조건부로** 등록하는 기능 |
| **Actuator** | 상태 확인·메트릭 같은 **운영 기능**을 엔드포인트로 제공하는 부트 모듈 |
| **Opinionated defaults** | 프레임워크가 "보통은 이게 좋다"고 **미리 골라 둔 기본 선택** |
| **Convention over Configuration** | 약속된 **이름·위치**를 따르면 설정을 적지 않아도 되는 원칙 |

---

## 2. 🟢 왜 필요할까 — 2013년의 Spring Café

2013년 가을, ☕ **Spring Café**의 메뉴 조회 API를 당시 최신인 Spring 3.2로 만든다고 해 볼게요. 비즈니스 코드는 컨트롤러 하나인데, 그걸 띄우려면 이만큼 준비해야 했어요. (당시 방식을 요약한 설정이라 실행하지 않았어요. 버전은 그 시기 Maven Central에 실제로 올라온 것 — `spring-webmvc 3.2.4.RELEASE`(2013-08-06), `jackson-databind 2.2.3`(2013-08-23) — 이에요.)

```xml
<!-- ① pom.xml — 버전을 하나하나 내가 고른다 (packaging: war) -->
<dependency><groupId>org.springframework</groupId><artifactId>spring-webmvc</artifactId><version>3.2.4.RELEASE</version></dependency>
<dependency><groupId>com.fasterxml.jackson.core</groupId><artifactId>jackson-databind</artifactId><version>2.2.3</version></dependency> <!-- 맞는 버전? -->
<dependency><groupId>commons-dbcp</groupId><artifactId>commons-dbcp</artifactId><version>1.4</version></dependency>
<!-- spring-jdbc, mysql-connector-java, javax.servlet-api(provided) … 도 각각 버전을 적어요 -->

<!-- ② web.xml — 톰캣에게 스프링을 소개한다 -->
<listener><listener-class>org.springframework.web.context.ContextLoaderListener</listener-class></listener>
<servlet>
    <servlet-name>dispatcher</servlet-name>
    <servlet-class>org.springframework.web.servlet.DispatcherServlet</servlet-class>
    <load-on-startup>1</load-on-startup>
</servlet>
<servlet-mapping><servlet-name>dispatcher</servlet-name><url-pattern>/</url-pattern></servlet-mapping>

<!-- ③ applicationContext.xml · dispatcher-servlet.xml (기본 위치) — 배선을 손으로 -->
<bean id="dataSource" class="org.apache.commons.dbcp.BasicDataSource" destroy-method="close">
    <property name="url" value="${db.url}"/> <!-- driverClassName, username, password … -->
</bean>
<bean id="transactionManager" class="org.springframework.jdbc.datasource.DataSourceTransactionManager">
    <property name="dataSource" ref="dataSource"/>
</bean>
<tx:annotation-driven/>
<mvc:annotation-driven/>
<context:component-scan base-package="cafe"/>
```

④ 배포는 `cafe.war`를 운영 톰캣의 `webapps/`에 복사하고 재시작하는 일이었어요. 포트·스레드 수는 앱이 아니라 **톰캣의 `conf/server.xml`에** 있었고요.

고통을 정리하면 이래요.

1. **설정 지옥** — 컨트롤러 하나에 XML이 세 개예요. 프로젝트마다 거의 같아서 새 프로젝트는 지난 것을 **복사**해 시작했어요.
2. **버전 지옥** — 라이브러리마다 버전을 직접 골라요. 하나를 올리면 전이 의존성이 어긋나 `NoSuchMethodError`가 **실행 중에야** 터지곤 했어요.
3. **배포 지옥** — 서버 설정이 톰캣 쪽에 따로 있어 "내 PC 톰캣과 운영 톰캣이 달라서" 생기는 문제가 흔했고, 한 줄 고쳐 확인하는 데 빌드·복사·재시작이 필요했어요.
4. **운영 기능은 각자** — 헬스 체크 URL과 지표를 팀마다 직접 만들었어요.

이 고통은 공개 요청으로도 정리됐어요. 2012-10-17에 열린 Spring Framework 이슈 **SPR-9888**("Improved support for 'containerless' web application architectures")은 "web.xml and other Servlet oriented configuration concepts", ".war directory structure", "Container implementation specific items (e.g. ports, thread pools, etc.)"를 부담으로 꼽고, 앱을 "a simple main() method"로 띄우자고 제안했어요(9장).

**해결 아이디어**: "반복하는 조립은 프레임워크가 **기본값으로 미리** 해 두고, 개발자는 **다른 부분만** 적자. 앱은 `main()` 하나로 뜨고, 서버 설정도 앱 안에 두자."

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> **2013년의 점주**는 장비를 업체마다 따로 골라 규격을 맞추고(버전), 배선도 직접 하고(XML), 쇼핑몰 건물(외부 톰캣)에 **입점 신청**을 해야 매장을 열어요.
>
> **프랜차이즈 본사(Spring Boot)는** **표준 매장 세팅 키트**(자동 구성)를 줘요. 메뉴별 **장비 패키지**(스타터)를 고르면 규격이 맞는 장비가 함께 오고(BOM), 장비를 내려놓으면 **배선이 저절로** 연결돼요. 디저트 장비가 없으면 디저트 배선은 안 해요(조건부). 키트에는 **매장 건물까지** 들어 있어 어디서든 펴면 영업하고(내장 서버), 매장 **계기판과 CCTV**(Actuator)도 달려 있어요. 점주가 **자기 머신을 들여오면** 키트의 기본 머신은 빠져요.
>
> **비유와 실제가 다른 점**: 키트는 한 번 설치하면 끝이지만, 자동 구성은 **앱을 띄울 때마다** 클래스패스와 설정을 다시 보고 판단해요. 또 부트는 **조립만** 하고, 실제로 주문을 받는 직원은 스프링 프레임워크의 빈이에요(5.3). 스타터가 없는 라이브러리는 예전처럼 직접 설정해요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 부트의 4대 핵심 — 고통 하나에 해법 하나

2장의 고통 네 개를 부트의 핵심 네 개가 하나씩 맡아요.

| 핵심 | 푸는 고통 | 한 줄 설명 | 자세히 |
|---|---|---|---|
| **스타터 + BOM** | 버전 지옥 | `spring-boot-starter-webmvc` 하나로 MVC·톰캣·Jackson·로깅이 **서로 맞는 버전**으로 와요 | [[05-03_스타터와_의존성_관리\|05-03]] |
| **자동 구성** | 설정 지옥 | 클래스패스를 보고 `DispatcherServlet`·JSON 변환기 같은 빈을 **조건이 맞을 때만** 등록해요 | [[05-05_자동_구성의_원리\|05-05]] |
| **내장 서버** | 배포 지옥 | 톰캣이 앱 안에 있어 `java -jar` 하나로 떠요. 포트도 앱 설정에 적어요 | [[05-10_내장_웹_서버\|05-10]], [[16-05_실행_가능한_JAR_구조\|16-05]] |
| **Actuator** | 운영 기능 각자 | `/actuator/health` 같은 운영 엔드포인트를 의존성만으로 제공해요 | [[16-01_Actuator\|16-01]] |

공식 목표에는 **외부 설정**(같은 jar를 설정 파일·환경 변수만 바꿔 쓰는 기능)도 있어요([[05-07_외부_설정과_우선순위|05-07]]).

`spring-boot-starter-webmvc` **하나만** 넣고 `mvn dependency:tree`를 돌린 결과예요(Boot 4.1.1, 발췌).

```text
\- spring-boot-starter-webmvc:4.1.1
   +- spring-boot-starter:4.1.1 → spring-boot-starter-logging → logback-classic:1.5.38   ← 로깅
   +- spring-boot-starter-jackson:4.1.1 → … → tools.jackson.core:jackson-databind:3.1.5 ← JSON
   +- spring-boot-starter-tomcat:4.1.1 → … → tomcat-embed-core:11.0.24                  ← 내장 톰캣
   +- spring-boot-http-converter:4.1.1 → spring-core · spring-context · spring-web:7.0.9 ← 프레임워크
   \- spring-boot-webmvc:4.1.1 → spring-webmvc:7.0.9
```

한 줄로 jar 39개(그중 6개는 코드 없는 스타터)가 **버전까지 맞춰져** 들어왔어요. 버전은 라이브러리 196종을 등록한 `spring-boot-dependencies` BOM이 정해요. 구조는 [[05-03_스타터와_의존성_관리|05-03]]의 몫이에요.

### 4.2 Opinionated defaults — "의견은 갖되, 금방 비켜 준다"

부트 문서는 "We take an opinionated view of the Spring platform and third-party libraries"라고 소개하고, 목표로 "**Be opinionated out of the box but get out of the way quickly as requirements start to diverge from the defaults.**"를 꼽아요. 프레임워크가 "무엇이든 괜찮아요"라며 선택을 열어 둔다면, 부트는 "이유가 없으면 이걸 쓰세요"라는 **의견**을 더해요.

| 결정할 것 | 기본 선택 | 근거 (Boot 4.1.1) | 바꾸려면 |
|---|---|---|---|
| 서블릿 웹 서버 | Tomcat 11.0.x | `starter-webmvc` → `starter-tomcat` | Jetty 스타터 ([[05-10_내장_웹_서버\|05-10]]) |
| 포트 | 8080 | `AbstractConfigurableWebServerFactory`의 `port = 8080` | `server.port` |
| JSON | Jackson 3 | `starter-webmvc` → `starter-jackson` | `spring.jackson.*`, Gson·JSON-B 스타터 |
| 커넥션 풀 | HikariCP | `starter-jdbc` "with the HikariCP connection pool" | `spring.datasource.type` ([[08-01_JDBC와_커넥션_풀\|08-01]]) |
| Actuator 웹 노출 | `health`만 | `EndpointExposure.WEB("health")` | `management.endpoints.web.exposure.include` |

기본값에서 벗어나는 방법은 세 단계예요. 가벼운 것부터 써요.

1. **프로퍼티로 값만 바꾸기** — `server.port=9090`. 손잡이만 돌려요.
2. **내 빈을 등록하기** — "Auto-configuration is non-invasive." 내 `DataSource` 빈이 있으면 "the default embedded database support backs away"예요([[05-05_자동_구성의_원리|05-05]]).
3. **빼거나 바꾸기** — 스타터 교체나 자동 구성 `exclude`([[05-04_SpringBootApplication_해부|05-04]]).

### 4.3 Convention over Configuration — "약속된 자리에 두면 찾아 준다"

**Convention over Configuration**은 Ruby on Rails 같은 웹 프레임워크가 내세워 널리 알려진 원칙이에요. 위치를 적는 대신 **약속된 이름과 위치**를 따르면 프레임워크가 찾아요. 부트의 약속(4.1.1 소스): `application.yml`은 클래스패스 루트·`config/`나 실행 폴더에 두면 읽히고(`ConfigDataEnvironment`), `static/`·`public/`의 파일은 정적 리소스가 되고(`WebProperties.Resources`), 메인 클래스의 패키지가 스캔의 시작점이에요([[05-04_SpringBootApplication_해부|05-04]]).

두 말은 초점이 달라요. **Opinionated defaults는 "무엇을 쓸지"**(기술·값)를, **Convention over Configuration은 "어디에 두면 찾을지"**(이름·위치)를 정해요. 참고로 부트 문서는 'convention over configuration' 대신 'opinionated'라는 말을 써요.

### 4.4 부트는 새 프레임워크가 아니라 '조립 도구'

층으로 그리면 **내 코드 → Spring Boot(조립) → Spring Framework(IoC·AOP·MVC) + 서드파티(Tomcat·Jackson·HikariCP)예요**. 문서 첫 문장은 "Spring Boot helps you to create stand-alone, production-grade **Spring-based** applications"이고, 시스템 요구 사항은 Spring Framework 7.0.9 이상이에요. 그래서 5.3의 빈 목록에서 요청을 받는 빈은 프레임워크의 `DispatcherServlet`, JSON을 만드는 빈은 Jackson의 `JsonMapper`예요. 02~04 파트의 지식이 부트 앱에서 **그대로** 쓰여요.

---

## 5. 🟡 코드로 보기

> 모든 예제는 실제로 빌드·실행했어요(Boot 4.1.1 · Framework 7.0.9 · OpenJDK 21.0.12, 로그의 시각·PID는 지움). `Menu`는 [[00-04_Spring_Café_예제_도메인|00-04]]의 레코드예요.

### 5.1 최소 예제 — 부트로 메뉴 API 띄우기

```xml
<parent><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-parent</artifactId><version>4.1.1</version></parent> <!-- ① -->
<dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-webmvc</artifactId></dependency>           <!-- ② -->
<plugin><groupId>org.springframework.boot</groupId><artifactId>spring-boot-maven-plugin</artifactId></plugin>                     <!-- ③ -->
```

```java
package cafe;
// import 생략 (SpringApplication, SpringBootApplication, GetMapping, RestController, List)

@SpringBootApplication                                       // ④ 설정 + 컴포넌트 스캔 + 자동 구성
public class CafeApplication {
    public static void main(String[] args) {
        SpringApplication.run(CafeApplication.class, args);  // ⑤ 컨테이너와 톰캣을 함께 띄운다
    }
}

record Menu(String name, int price) {}

@RestController
class MenuController {
    @GetMapping("/menus")
    List<Menu> menus() {
        return List.of(new Menu("아메리카노", 4_500), new Menu("라떼", 5_000));
    }
}
```

```text
$ mvn -q package -DskipTests && java -jar target/spring-cafe-minimal-0.0.1.jar
 :: Spring Boot ::                (v4.1.1)
INFO --- [main] o.s.boot.tomcat.TomcatWebServer : Tomcat started on port 8080 (http) with context path '/'
INFO --- [main] cafe.CafeApplication            : Started CafeApplication in 1.717 seconds

$ curl -s localhost:8080/menus
[{"name":"아메리카노","price":4500},{"name":"라떼","price":5000}]
```

① 부모 POM이 BOM을 물려줘서 ② 스타터에 버전을 적지 않아요. ③ 플러그인이 실행 가능한 jar로 묶어요. 결과물은 jar 하나(약 19.9MB, 라이브러리 jar 34개 포함)라 톰캣을 따로 설치하지 않아요.
④ 이 애노테이션의 속은 [[05-04_SpringBootApplication_해부|05-04]]에서 열어요.
⑤ `run()`이 컨테이너를 refresh하는 도중에 톰캣이 떠요([[05-06_SpringApplication_실행_과정|05-06]]). 포트 8080과 JSON 응답은 4.2의 **기본값**이에요.

### 5.2 같은 API를 부트 없이 — Spring Framework 7만으로

부트를 빼고 **같은 일**을 스프링 7 코드로 해 보면 부트의 몫이 보여요.

```xml
<!-- 부모 POM도 BOM도 없다: 버전을 전부 내가 고른다 -->
<dependency><groupId>org.springframework</groupId><artifactId>spring-webmvc</artifactId><version>7.0.9</version></dependency>
<dependency><groupId>org.apache.tomcat.embed</groupId><artifactId>tomcat-embed-core</artifactId><version>11.0.24</version></dependency>
<dependency><groupId>tools.jackson.core</groupId><artifactId>jackson-databind</artifactId><version>3.1.5</version></dependency>
```

```java
// package·import 생략 (org.apache.catalina.*, org.springframework.web.* 등)
public class NoBootCafe {
    public static void main(String[] args) throws Exception {
        var spring = new AnnotationConfigWebApplicationContext();          // ① 컨테이너를 직접 만든다
        spring.register(WebConfig.class);

        Tomcat tomcat = new Tomcat();                                      // ② 톰캣·커넥터를 직접 만든다
        tomcat.setPort(Integer.parseInt(System.getProperty("port", "8080")));
        tomcat.getConnector();
        Context root = tomcat.addContext("", new File(".").getAbsolutePath());

        Tomcat.addServlet(root, "dispatcher", new DispatcherServlet(spring)); // ③ DispatcherServlet 직접 등록
        root.addServletMappingDecoded("/", "dispatcher");

        tomcat.start();
        System.out.println("톰캣 시작, 포트 " + tomcat.getConnector().getLocalPort());
        tomcat.getServer().await();                                        // ④ 종료 신호까지 대기
    }
}

@Configuration
@EnableWebMvc                                                              // ⑤ MVC 인프라를 직접 켠다
@ComponentScan
class WebConfig {}
// Menu, MenuController는 5.1과 같아요
```

```text
$ java -Dport=0 -cp target/classes:<의존성 jar들> cafe.NoBootCafe
INFO: Starting Servlet engine: [Apache Tomcat/11.0.24]
톰캣 시작, 포트 35287
$ curl -s localhost:35287/menus
[{"name":"아메리카노","price":4500},{"name":"라떼","price":5000}]
$ curl -s -i localhost:35287/nope | head -1
HTTP/1.1 404
```

①②③ 5.1의 `run()` 한 줄이 하던 일을 손으로 했어요. ④ `-Dport`도 **내가 만든** 규칙이에요. ⑤ `@EnableWebMvc`가 MVC 인프라를 켜고, 클래스패스에 Jackson 3가 있으면 스프링 7이 JSON 변환기를 넣어요. 결과는 같지만 빠진 게 많아요.

| | 부트 없이 (5.2) | 부트 (5.1) |
|---|---|---|
| 버전 | 3개를 직접 고름. 나머지는 각 POM 마음대로 (`commons-logging 1.3.5`, `micrometer-observation 1.16.7`) | BOM이 전부 맞춤 (`1.3.6`, `1.17.1`) |
| 설정 바꾸기 | 직접 만든 `-Dport`뿐 | `server.*` 프로퍼티, 설정 파일·환경 변수 |
| 로그 | JDK 기본 로거(JUL) 형식 그대로 | Logback으로 통일 |
| 404 · 종료 · 패키징 | 본문 없음 · 그냥 끊김 · 클래스패스 직접 조립 | JSON 에러 본문 · Graceful shutdown · jar 하나 |

### 5.3 Spring Café 실무 — 4대 핵심을 한 앱에서 확인하기

5.1에 Actuator 스타터와 설정 파일을 더하고, 시작 후 "누가 무슨 빈을 만들었는지" 찍어 봐요.

```xml
<dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-actuator</artifactId></dependency> <!-- ① -->
```

```yaml
# src/main/resources/application.yml  ← ② 약속된 위치라 경로를 어디에도 적지 않아요
spring:
  application:
    name: spring-cafe
```

```java
// import 생략 (5.1 + ConfigurableApplicationContext)
@SpringBootApplication
public class CafeApplication {
    public static void main(String[] args) {
        ConfigurableApplicationContext ctx = SpringApplication.run(CafeApplication.class, args);
        System.out.println("등록된 빈: " + ctx.getBeanDefinitionCount() + "개");        // ③
        for (String name : List.of("menuController", "dispatcherServlet",
                "tomcatServletWebServerFactory", "jacksonJsonMapper", "healthEndpoint")) {
            System.out.println(" - " + name + " → " + ctx.getType(name).getName()); // ④
        }
    }
}
```

```text
$ java -jar target/spring-cafe-0.0.1.jar --server.port=0
INFO --- [spring-cafe] [main] o.s.b.a.e.web.EndpointLinksResolver : Exposing 1 endpoint beneath base path '/actuator'
INFO --- [spring-cafe] [main] o.s.boot.tomcat.TomcatWebServer     : Tomcat started on port 38175 (http) with context path '/'
등록된 빈: 258개
 - menuController → cafe.MenuController
 - dispatcherServlet → org.springframework.web.servlet.DispatcherServlet
 - tomcatServletWebServerFactory → org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory
 - jacksonJsonMapper → tools.jackson.databind.json.JsonMapper
 - healthEndpoint → org.springframework.boot.health.actuate.endpoint.HealthEndpoint

GET /menus           → 200 [{"name":"아메리카노","price":4500},{"name":"라떼","price":5000}]
GET /actuator/health → 200 {"groups":["liveness","readiness"],"status":"UP"}
GET /actuator/beans  → 404 {"timestamp":"…","status":404,"error":"Not Found","path":"/actuator/beans"}
GET /nope            → 404 {"timestamp":"…","status":404,"error":"Not Found","path":"/nope"}
```

① 의존성 하나로 `/actuator/health`가 생겼어요(Boot 4부터 `liveness`·`readiness` 그룹도 기본, [[16-02_Health와_프로브|16-02]]). ② 앱 이름이 로그의 `[spring-cafe]`로 찍혔어요 — 4.3의 관례예요.
③ 내가 만든 클래스는 둘인데 빈은 **258개**예요(Actuator 없는 5.1은 146개). 나머지는 자동 구성이 등록했어요.
④ 빈의 **타입**을 보세요. `DispatcherServlet`은 프레임워크, `JsonMapper`는 Jackson 클래스예요. 부트 자신의 클래스는 서버를 **만드는** 조립 담당(`TomcatServletWebServerFactory`)과 상태를 **보여 주는** 운영 담당(`HealthEndpoint`)이에요.

`/actuator/beans`의 404도 의견이에요(웹 노출 기본값은 `health`뿐).

> [!example] 🧪 직접 해보기
> 1. 5.3의 앱을 `--debug`로 실행하면 `CONDITIONS EVALUATION REPORT`가 찍혀요. 이 환경에서는 `Positive matches` 125개, `Negative matches` 93개 항목이었어요. 읽는 법은 [[05-05_자동_구성의_원리|05-05]]에서 배워요.
> 2. `management.endpoints.web.exposure.include: health,beans`를 넣으면 `/actuator/beans`가 열려요. 운영 노출 범위는 [[16-01_Actuator|16-01]]에서 정해요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "Spring Boot는 스프링을 대체하는 새 프레임워크다"
> **왜 그렇게 생각하기 쉬울까?** 요즘 스프링 공부는 부트 프로젝트로 시작하고, 이름도 따로 있으니까요.
> ✅ **사실**: 부트는 스프링 **위의** 조립 도구예요(4.4). 5.3처럼 일하는 객체는 프레임워크·서드파티 클래스라서, 부트 앱의 이상 동작도 02~04 파트의 원리(빈 등록·프록시·조건)로 설명돼요.

> [!failure] ❌ 오해 2: "XML 설정을 없앤 건 부트다"
> **왜 그렇게 생각하기 쉬울까?** 부트 이전 = XML, 이후 = 애노테이션으로 기억하니까요.
> ✅ **사실**: XML을 줄인 건 **프레임워크**예요. 2.5 애노테이션 DI, 3.0 `@Configuration`·`@Bean`, 3.1 `@EnableWebMvc`·`WebApplicationInitializer`(둘 다 `@since 3.1`, `web.xml` 없이 등록)로 2013년에 이미 XML 없이 쓸 수 있었어요([[00-02_스프링의_역사와_버전|00-02]]). 부트가 없앤 건 **조립 코드를 쓰는 일 자체**예요 — 5.2는 XML이 없어도 길었죠.

> [!failure] ❌ 오해 3: "부트 앱은 WAR로 배포할 수 없고, 내장 서버는 개발용이다"
> **왜 그렇게 생각하기 쉬울까?** 부트 소개가 늘 `java -jar`로 시작하니까요.
> ✅ **사실**: 문서는 "`java -jar` or more traditional war deployments"를 모두 지원해요(WAR는 `SpringBootServletInitializer`, 11장 문제 3). 내장 톰캣도 **같은 톰캣**(이 장의 실행에서 Apache Tomcat/11.0.24)이고, 문서 첫 문장이 "production-grade"예요. 연결 방식의 차이는 [[01-10_서블릿과_서블릿_컨테이너|01-10]]에 있어요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 부트가 맞춘 버전을 함부로 덮어쓴다
> **증상**: Spring Framework 버전만 올렸더니 시작할 때 `NoSuchMethodError`가 나요.
> **원인**: BOM의 버전들은 **함께 테스트된 조합**이에요. 문서: "Each release of Spring Boot is associated with a base version of the Spring Framework. We **highly** recommend that you do not specify its version."
> **해결**: 버전은 부트를 올려서 바꿔요. 보안 패치처럼 꼭 하나만 바꿔야 하면 BOM 프로퍼티로 바꾸고 `dependency:tree`로 확인해요([[05-03_스타터와_의존성_관리|05-03]]).

> [!warning] ⚠️ 함정 2: Boot 4에서 라이브러리 jar만 넣었더니 자동 구성이 안 된다
> **증상**: Boot 3에서는 `flyway-core`만으로 마이그레이션이 돌았는데, Boot 4에서는 조용히 아무 일도 안 일어나요(11장 문제 2).
> **원인**: Boot 4는 자동 구성을 기술별 모듈로 나눠서, 마이그레이션 가이드대로 "You now need to replace that with `spring-boot-starter-flyway`"예요.
> **해결**: 기술마다 `spring-boot-starter-<기술>`을 써요. 급하면 `spring-boot-starter-classic`으로 모든 자동 구성을 올린 뒤 정리해요([[16-08_부트_3에서_4_마이그레이션|16-08]]).

> [!warning] ⚠️ 함정 3: 기본값의 이유를 모르고 바꾼다
> **증상**: 디버깅용 `management.endpoints.web.exposure.include: "*"`를 그대로 배포해 빈 목록 등이 외부에 열렸어요.
> **원인**: 문서: "For security purposes, only the `/health` endpoint is exposed over HTTP by default." 기본값에는 이유가 있어요.
> **해결**: 기본값을 바꾸는 설정은 프로파일별로 나누고([[05-07_외부_설정과_우선순위|05-07]]), 운영 노출 목록은 필요한 것만 적어요.

**베스트 프랙티스**

- **기본값부터 따르기** — 바꿀 이유가 생기면 **프로퍼티 → 내 빈 → 제외·교체** 순으로, 가벼운 손잡이부터 써요.
- **의존성은 스타터로, 버전은 BOM에** — 직접 버전을 적는 라이브러리는 BOM에 없는 것만으로 줄여요.
- **"왜 이 빈이 생겼지?"는 추측하지 않기** — `--debug` 보고서로 확인해요. `/actuator/conditions`도 같은 정보를 주지만 기본은 노출되지 않아요(이 장의 앱에서 404).
- **지원 기간 안의 버전 쓰기** — 일정은 [[00-02_스프링의_역사와_버전|00-02]], 전략은 [[22-09_버전_업그레이드_전략|22-09]].

---

## 8. 🔴 깊이 파기 — 내부 구현

자동 구성의 처리 순서는 [[05-05_자동_구성의_원리|05-05]], `run()`의 단계는 [[05-06_SpringApplication_실행_과정|05-06]]에 맡기고, 여기서는 "조립 도구"와 "비켜 주는 기본값"이 **소스 어디에 박혀 있는지** Boot 4.1.1 · Framework 7.0.9로 확인해요.

> [!info]- 🔬 소스 코드로 확인 1 — 5.2의 ①②③을 부트가 대신하는 곳 (펼치기)
> - **① 순서가 뒤집혀요**: **컨테이너가 refresh 중에 서버를 만들어요.** `ServletWebServerApplicationContext#onRefresh()` → `createWebServer()` → `factory.getWebServer(getSelfInitializer())` — [[02-16_refresh_완전_해부|02-16]]의 `onRefresh()` 훅이에요.
> - **② 톰캣 만들기**: `TomcatServletWebServerFactory#getWebServer()`가 `createTomcat(tempDirs)` → `prepareContext(...)` → `getTomcatWebServer(tomcat)`을 불러요. `createTomcat`(부모 `TomcatWebServerFactory`)은 5.2와 같은 `new Tomcat()`이에요.
> - **③ DispatcherServlet**: `DispatcherServletAutoConfiguration`의 `@Bean(name = DEFAULT_DISPATCHER_SERVLET_BEAN_NAME) DispatcherServlet dispatcherServlet(WebMvcProperties)`가 `new DispatcherServlet()` 후 `spring.mvc.*` 값을 옮겨 담아요. 서블릿 컨텍스트 등록은 `DispatcherServletRegistrationBean`이 해요. 부트가 새로 만든 건 **누가 언제 `new` 할지 정하는 조립 코드**예요.
>
> 📁 `module/spring-boot-tomcat/.../TomcatServletWebServerFactory.java`·`TomcatWebServerFactory.java`, `module/spring-boot-web-server/.../ServletWebServerApplicationContext.java`, `module/spring-boot-webmvc/.../DispatcherServletAutoConfiguration.java`

> [!info]- 🔬 소스 코드로 확인 2 — "의견은 기본값으로, 손잡이는 프로퍼티로, 비키는 건 조건으로" (펼치기)
> 1. **의견 = 코드의 기본값**: `AbstractConfigurableWebServerFactory`의 `private int port = 8080;`. 8080은 설정 파일이 아니라 **팩토리 필드의 초깃값**이에요.
> 2. **손잡이 = 프로퍼티**: `ServerProperties`(`@ConfigurationProperties("server")`)의 `port`는 기본 `null`인 `@Nullable Integer`예요. `ServletWebServerFactoryCustomizer#customize()`의 `map.from(this.serverProperties::getPort).to(factory::setPort)`는 Boot 4 `PropertyMapper`가 `null`이면 호출하지 않아서(4.0 마이그레이션 가이드) **값을 적었을 때만** 덮어써요.
> 3. **비켜 주기 = 조건**: 기본 빈에는 "없을 때만"이 붙어 있어요.
>    ```java
>    // JacksonAutoConfiguration: @AutoConfiguration @ConditionalOnClass(JsonMapper.class)
>    @Bean @Primary @ConditionalOnMissingBean
>    JsonMapper jacksonJsonMapper(JsonMapper.Builder builder) { … }
>    // TomcatServletWebServerAutoConfiguration
>    @ConditionalOnMissingBean(value = ServletWebServerFactory.class, search = SearchStrategy.CURRENT)
>    TomcatServletWebServerFactory tomcatServletWebServerFactory(…) { … }
>    ```
>    조건의 원리는 [[02-14_Conditional과_조건부_빈|02-14]]에서 봤어요.
>
> 📁 `module/spring-boot-web-server/.../AbstractConfigurableWebServerFactory.java`·`ServerProperties.java`·`ServletWebServerFactoryCustomizer.java`, `module/spring-boot-jackson/.../JacksonAutoConfiguration.java`, `module/spring-boot-tomcat/.../TomcatServletWebServerAutoConfiguration.java`

> [!info]- 🔬 소스 코드로 확인 3 — "클래스패스가 곧 설정"은 부트만의 발명일까? (펼치기)
> 아니에요. 5.2에서 `@EnableWebMvc`만으로 JSON이 된 건 `WebMvcConfigurationSupport`(v7.0.9)의 `JACKSON_PRESENT = ClassUtils.isPresent("tools.jackson.databind.ObjectMapper", classLoader);` 덕분이에요. 부트는 이 발상을 **앱 전체로** 넓혔어요. `SpringApplication` 생성자의 `WebApplicationType.deduce()`는 4.0.1부터 모듈의 `WebApplicationType.Deducer`에 먼저 묻고, 답이 없으면 `jakarta.servlet.Servlet`과 `ConfigurableWebApplicationContext`가 **둘 다** 있을 때만 `SERVLET`이에요. 웹 스타터 없이 `spring-boot-starter`만 두면 웹 타입 `NONE`, `AnnotationConfigApplicationContext`로 뜨고 톰캣 없이 끝나요(실행 확인). 그리고 이런 판단을 `@ConditionalOn*` 조건으로 모든 자동 구성에 붙이고 결과를 보고서로 남겨요.
>
> 📁 `spring-webmvc/.../WebMvcConfigurationSupport.java` (v7.0.9), `core/spring-boot/.../WebApplicationType.java`·`SpringApplication.java`

> [!info]- 🔬 설계 의도 — 부트가 받아들인 트레이드오프 (펼치기)
> 목표의 "radically faster … getting-started experience"와 "Absolutely no code generation (when not targeting native image)"를 함께 고른 대가가 있어요.
> - **보이지 않는 조립** — 5.3의 빈 258개 대부분을 내가 만들지 않았어요. "왜 이게 있지?"는 조건 평가 보고서로 답해요. 자동 구성도 평범한 `@Configuration` 클래스라 직접 읽을 수 있어요.
> - **시작 시 판단 비용** — 코드를 생성하지 않으니 매 시작마다 조건을 평가해요. 빌드 시점에 미리 판단하는 AOT·네이티브 이미지가 예외예요([[16-07_AOT와_네이티브_이미지|16-07]]).
> - **클래스패스 사고** — 끌려온 jar 하나로 자동 구성이 켜질 수 있었어요. Boot 4에서는 "features that only relied on a third-party dependency to work can require an additional starter"(4.0 마이그레이션 가이드)라서 **스타터를 명시**하는 쪽이 됐어요(7장 함정 2).

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 사건 | 의미 |
> |---|---|---|
> | 2012-10-17 | SPR-9888 등록(하위 작업 "Support embedded servlet containers"), 2013-08-06 닫힘 | 고통이 공개 요구로 |
> | 2012-10-21 | `spring-boot` 첫 커밋 "first commit"(Phillip Webb). 2013-04엔 `spring run app.groovy` CLI 커밋도 | 나흘 뒤 시작 |
> | **2014-04-01** | **Boot 1.0** — `SpringApplication`·`@EnableAutoConfiguration`(`@since 1.0.0`), 자동 구성 **27개** | 작은 키트 |
> | 1.2 · 1.3 | `@SpringBootApplication` · DevTools | 메인 클래스 관례 |
> | **2018-03-01** | **Boot 2.0** — Java 8 기준, Framework 5, WebFlux·내장 Netty, Actuator `@Endpoint` + Micrometer, 기본 풀 Tomcat Pool → **HikariCP** | 리액티브·운영 기능 재정비 |
> | 2.7 | `@AutoConfiguration`, `AutoConfiguration.imports` (`spring.factories` 등록 deprecated) | 등록 방식 정리 |
> | **2022-11-24** | **Boot 3.0** — Java 17 기준, Framework 6, `javax` → **`jakarta`**(EE 10 호환), GraalVM 네이티브 이미지, Observation, `spring.factories` 자동 구성 등록 제거 | 표준 이전 ([[01-12_Jakarta_EE와_자바_표준\|01-12]]) |
> | 3.1 · 3.2 · 3.4 | Docker Compose·ServiceConnection · 가상 스레드·`RestClient` · Graceful shutdown 기본 켜짐 | 개발·운영 기본값 강화 |
> | **2025-11-20** | **Boot 4.0** — **모듈화**("smaller focused modules rather than several large jars"), **Jackson 3**, Jakarta EE 11·Servlet 6.1, Undertow 제거, JSpecify, API 버저닝, HTTP 서비스 클라이언트, classic 스타터 | 키트를 기술별로 쪼갬 |
> | 2026-06-10 | Boot 4.1 — Spring gRPC 지원 등 (4.1.1은 2026-08-20) | 현재 기준 |
>
> 날짜는 Maven Central 게시일·GitHub, 기능은 Boot 위키 릴리스 노트로 확인했어요.

모듈화의 크기는 `spring-boot-autoconfigure` jar로 보여요(Maven Central): 1.0.0 **186KB** → 2.0.0 1.1MB → 3.0.0 1.6MB → 3.5.0 **2.07MB** → 4.0.0 **369KB** → 4.1.1 373KB. 4.1.1에서 이 jar에 남은 자동 구성은 12개이고, 나머지는 모듈 96곳의 `AutoConfiguration.imports`에 나뉘어 모두 321개예요(소스에서 셈). 키트가 너무 커지자 **필요한 상자만 받게** 나눈 거예요. 자세히는 [[05-03_스타터와_의존성_관리|05-03]]·[[16-08_부트_3에서_4_마이그레이션|16-08]].

Java 기준선·패키지·모듈 구조는 바뀌었지만, **"기본값을 주고, 사용자가 다르게 하면 비켜 준다"는** 축은 1.0의 `@ConditionalOnMissingBean`부터 그대로예요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 부트 이전: **XML 배선 복붙 · 버전 직접 맞추기 · WAR와 외부 톰캣 · 운영 기능 각자 구현**.
> - 4대 핵심: **스타터+BOM**(버전) · **자동 구성**(배선) · **내장 서버**(실행) · **Actuator**(운영), 덤으로 외부 설정.
> - Opinionated defaults = "**무엇을** 쓸지", Convention over Configuration = "**어디에** 두면 찾을지". 바꾸는 순서는 프로퍼티 → 내 빈 → 제외·교체.
> - 부트는 스프링 **위의 조립 도구** — 일하는 빈은 `DispatcherServlet`·`JsonMapper` 같은 프레임워크·서드파티 클래스.
> - 🔑 **한 문장 암기**: "**부트는 스프링을 바꾸지 않는다. 스프링을 조립하고, 내가 원하면 비켜 준다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[02-01_스프링의_탄생과_철학|02-01 스프링의 철학]], [[01-10_서블릿과_서블릿_컨테이너|01-10 서블릿 컨테이너와 WAR]], [[01-11_빌드_도구_Gradle_Maven|01-11 빌드 도구와 BOM]], [[02-14_Conditional과_조건부_빈|02-14 @Conditional]]
- 이 장을 기반으로 하는 개념: [[05-02_프로젝트_생성과_구조|05-02 프로젝트 구조]] → [[05-03_스타터와_의존성_관리|05-03 스타터·BOM]] → [[05-04_SpringBootApplication_해부|05-04 @SpringBootApplication]] → [[05-05_자동_구성의_원리|05-05 자동 구성]] → [[05-10_내장_웹_서버|05-10 내장 서버]] → [[16-01_Actuator|16-01 Actuator]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 5.3의 앱(`starter-webmvc` + `starter-actuator`, Actuator 설정 없음)에 아래 요청을 보내면 상태 코드는?
① `GET /menus` ② `GET /actuator/health` ③ `GET /actuator/beans` ④ `GET /actuator/info`

> [!success]- 정답과 해설
> ① **200** ② **200** ③ **404** ④ **404**. 웹 노출 기본값은 `health` 하나라서(`EndpointExposure.WEB("health")`) `beans`·`info`는 404예요. 시작 로그의 "Exposing 1 endpoint"가 힌트예요(네 값 모두 실행 확인).

**문제 2. (버그 찾기)** Boot 3.5 프로젝트를 4.1로 올렸어요. 앱은 뜨는데 `db/migration`의 Flyway 스크립트가 더 이상 실행되지 않아요. 원인은?

```xml
<dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-webmvc</artifactId></dependency>
<dependency><groupId>org.flywaydb</groupId><artifactId>flyway-core</artifactId></dependency>
```

> [!success]- 정답과 해설
> Boot 4에서 Flyway 자동 구성은 `spring-boot-flyway` 모듈에 있어요. `flyway-core`만으로는 그 모듈이 없어 **자동 구성 후보조차 되지 않아요**. `spring-boot-starter-flyway`로 바꾸세요(4.0 마이그레이션 가이드). 기능이 **조용히** 빠지니 업그레이드 후 `--debug` 보고서를 확인해요.

**문제 3. (설계 선택)** 회사 규정상 모든 웹 앱은 운영팀의 외부 톰캣에 WAR로 올려야 해요. 팀원이 "그럼 부트는 못 쓰겠네요"라고 해요. 어떻게 답할까요?

> [!success]- 정답과 해설
> 쓸 수 있어요. 메인 클래스가 `SpringBootServletInitializer`를 상속해 `configure()`를 재정의하면 외부 컨테이너가 부트 앱을 시작해요("traditional war deployments"). 스타터·자동 구성·Actuator는 그대로예요. 단, Boot 4.1은 **Servlet 6.1 이상**(예: Tomcat 11)이 필요하니 운영 톰캣 버전부터 확인하고, 포트·스레드 설정은 다시 톰캣 몫이 된다고 알려 줘요.

---

## 12. 🎤 면접 질문

> [!question]- Q. Spring Boot는 왜 만들어졌나요?
> 부트 이전에는 프로젝트마다 DispatcherServlet·DataSource 같은 인프라 빈을 직접 조립하고, 라이브러리 버전을 맞추고, WAR를 외부 컨테이너에 배포해야 했습니다. 부트는 이 반복을 의견이 담긴 기본값으로 대신하고 스타터·내장 서버·Actuator를 제공해, `main()` 하나로 뜨는 운영 수준의 앱을 빠르게 만들게 합니다.
>
> ↳ **꼬리 질문**: 스프링과 부트의 관계는? → 부트는 스프링 위에서 조립만 맡습니다. Boot 4.1은 Framework 7.0.9 이상을 요구하고, 요청 처리는 `DispatcherServlet` 같은 프레임워크 빈이 합니다.

> [!question]- Q. Spring Boot의 핵심 기능을 설명해 주세요.
> 스타터(기능별 의존성 묶음, BOM이 버전 관리), 자동 구성(클래스패스·기존 빈·프로퍼티를 조건으로 빈 등록), 내장 서버(앱 안의 톰캣으로 jar 하나 배포), Actuator(health·metrics 등 운영 엔드포인트)입니다. 여기에 외부 설정이 더해집니다.
>
> ↳ **꼬리 질문**: 스타터와 자동 구성의 차이는? → 스타터는 **무엇을 클래스패스에 넣을지**(의존성), 자동 구성은 **클래스패스를 보고 어떤 빈을 만들지**(설정)입니다.

> [!question]- Q. "Opinionated"하다는 건 무슨 뜻이고, 기본값은 어떻게 바꾸나요?
> 톰캣·Jackson·HikariCP·포트 8080처럼 대부분의 프로젝트에 맞는 선택을 미리 해 둔다는 뜻입니다. 값은 프로퍼티로, 구현은 같은 타입의 빈을 등록해서(`@ConditionalOnMissingBean`인 기본 빈이 물러남), 기능은 `exclude`나 스타터 교체로 바꿉니다.
>
> ↳ **꼬리 질문**: Convention over Configuration과의 차이는? → 앞은 기술·값의 기본 선택, 뒤는 `application.yml`·`static/`처럼 약속된 위치를 따르면 찾아 주는 것입니다.

> [!question]- Q. Boot 3와 Boot 4의 가장 큰 변화는 무엇인가요?
> 3.0은 Java 17 기준, Framework 6, `javax` → `jakarta` 이전, GraalVM 네이티브 이미지가 핵심입니다. 4.0은 autoconfigure jar를 `spring-boot-<기술>` 모듈로 나눈 모듈화, Jackson 3, Jakarta EE 11·Servlet 6.1(Undertow 제거), JSpecify가 핵심입니다.
>
> ↳ **꼬리 질문**: 3 → 4 업그레이드는? → 3.5 최신 패치에서 deprecation을 정리하고, `spring-boot-properties-migrator`로 프로퍼티 변경을 진단하고, 깨진 부분은 `spring-boot-starter-classic`으로 일단 띄운 뒤 필요한 스타터로 바꿉니다.

---

## ✅ 셀프 체크

- [ ] 2013년 스프링 셋업의 XML 설정·버전 맞추기·WAR 배포 고통을 Spring Café 예로 설명할 수 있다
- [ ] 스타터·자동 구성·내장 서버·Actuator가 각각 어떤 고통을 푸는지 짝지을 수 있다
- [ ] Opinionated defaults와 Convention over Configuration을 구분하고, 기본값을 바꾸는 세 단계를 고를 수 있다
- [ ] 부트 앱의 빈 목록에서 `DispatcherServlet`·`JsonMapper`를 가리키며 "부트는 조립 도구"임을 보여 줄 수 있다
- [ ] Boot 1.0(2014) · 2.0(2018) · 3.0(2022, Jakarta) · 4.0(2025, 모듈화·Jackson 3)의 전환점을 이유와 함께 말할 수 있다

## 📚 참고 자료

- Spring Boot Reference — [Overview](https://docs.spring.io/spring-boot/index.html) · [System Requirements](https://docs.spring.io/spring-boot/system-requirements.html) · [Build Systems](https://docs.spring.io/spring-boot/reference/using/build-systems.html) · [Auto-configuration](https://docs.spring.io/spring-boot/reference/using/auto-configuration.html) · [Actuator Endpoints](https://docs.spring.io/spring-boot/reference/actuator/endpoints.html) · [Graceful Shutdown](https://docs.spring.io/spring-boot/reference/web/graceful-shutdown.html) · [Traditional Deployment](https://docs.spring.io/spring-boot/how-to/deployment/traditional-deployment.html) — 확인 2026-11-05 (로컬 `.adoc` 원본 대조)
- [Spring Boot 위키 릴리스 노트](https://github.com/spring-projects/spring-boot/wiki) — 1.2 · 1.3 · 2.0 · 2.7 · 3.0 · 3.1 · 3.2 · 3.4 · 4.0 · 4.1, 3.0 · 4.0 Migration Guide — 확인 2026-11-05
- [spring.io Blog — Modularizing Spring Boot (2025-10-28)](https://spring.io/blog/2025/10/28/modularizing-spring-boot/) — 4.0 마이그레이션 가이드가 가리키는 글 (사이트 접근 불가로 본문 미확인)
- [spring-framework #14521 — SPR-9888](https://github.com/spring-projects/spring-framework/issues/14521) — 본문·등록일·닫힌 날 확인 2026-11-05 (댓글 미확인) · `spring-boot` 첫 커밋 `80b151e2b3` (GitHub 커밋 검색)
- Maven Central 게시일·크기: `spring-boot`·`spring-boot-autoconfigure` 각 버전(1.0.0은 jar 안 `spring.factories`까지), `spring-webmvc` 3.2.4.RELEASE, `jackson-databind` 2.2.3 — 확인 2026-11-05
- 소스 대조: `spring-boot` v4.1.1 — `spring-boot-dependencies`·스타터 빌드 파일, `SpringApplication`, `WebApplicationType`, 8장 📁의 클래스들, `EndpointExposure`, `WebProperties`, `ConfigDataEnvironment`, `DataSourceProperties`, `SpringBootServletInitializer`, 모듈별 `AutoConfiguration.imports` / `spring-framework` v7.0.9 — `WebMvcConfigurationSupport`, `WebApplicationInitializer`·`@EnableWebMvc` 자바독
- 실행 확인: 5.1 `CafeApplication`, 5.2 `NoBootCafe`(spring-webmvc 7.0.9 · tomcat-embed-core 11.0.24 · jackson-databind 3.1.5), 5.3 `CafeApplication`(+ actuator, `--debug` 포함), 웹 스타터 없는 `spring-boot-starter` 앱, `mvn dependency:tree` (Boot 4.1.1 · JDK 21)

---

⬅️ 이전: [[04-08_실무_AOP_패턴|04-08 실무 AOP 패턴 모음]] · 🗺 [[05-00_부트_핵심_개요|파트 지도]] · ➡️ 다음: [[05-02_프로젝트_생성과_구조|05-02 프로젝트 생성과 구조]]
