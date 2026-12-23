---
id: "11-04"
title: "@SpringBootTest와 슬라이스 테스트"
part: "11 테스트"
track: "테스트"
type: chapter
level: 실무
status: 완료
animation: 없음
star: true
verified: 2026-12-23
versions: "Spring Framework 7.1 · Spring Boot 4.2 (예제는 Boot 4.2.1 · JUnit 6.1.3 · JDK 21에서 실행 확인)"
tags: [spring, spring/test]
---

# 11-04. @SpringBootTest와 슬라이스 테스트 ⭐

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 전체를 띄울까, 일부만 띄울까?
>
> 이 장을 마치면,
> - 확인하려는 것에 맞는 **슬라이스**를 고를 수 있어요
> - 슬라이스에 어떤 빈이 **들어오고 안 들어오는지** 예측할 수 있어요
> - `webEnvironment` 네 가지의 차이를 설명할 수 있어요
> - Boot 4에서 `MockMvc`가 갑자기 주입되지 않는 이유를 알아요
>
> ⏱ 30분 · 난이도 🟡 실무 · 선수 지식: [[11-03_TestContext_프레임워크|11-03 컨텍스트 캐싱]], [[05-05_자동_구성의_원리|05-05 자동 구성]] · 📌 기준 Spring Boot 4.2 (확인 2026-12-23)

> **한 줄 요약**: `@SpringBootTest`는 **내 앱을 통째로**, 슬라이스는 **한 층만** 띄워요. 같은 앱에서 빈 수가 255개와 34개로 갈렸어요. 한 층의 연결만 확인한다면 슬라이스, 층과 층이 이어지는지 확인한다면 `@SpringBootTest`예요.

🗺 **지금 어디쯤?** `테스트` › `11 테스트` › **전체와 슬라이스** — 컨텍스트가 재사용되는 규칙([[11-03_TestContext_프레임워크|11-03]]) 위에서, 이번에는 **무엇을 담아 띄울지**를 정해요. 웹과 데이터 각각의 자세한 사용법은 [[11-06_웹_계층_테스트|11-06]]과 [[11-07_데이터_계층_테스트|11-07]]에 있어요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **슬라이스 테스트** | 웹, DB, JSON처럼 한 층에 필요한 빈만 띄우는 테스트 |
| **`webEnvironment`** | 진짜 웹 서버를 띄울지 정하는 옵션 |
| **MockMvc** | 서버 없이 스프링 MVC에 요청을 넣어 보는 도구 |
| **`@TestConfiguration`** | 테스트에서만 더하는 설정 |
| **테스트 스타터** | `spring-boot-starter-webmvc-test`처럼 기술별 테스트 도구 묶음 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ 메뉴 조회 API의 응답 JSON 필드 이름을 확인하고 싶어요. 그런데 앱을 띄우려니 DB, 메시지 브로커, 결제 클라이언트까지 다 필요해요.

- 상관없는 설정 때문에 테스트가 **시작도 못 해요**
- 필요한 빈만 골라 직접 설정을 짜면, **운영과 다른 설정**을 테스트하게 돼요

**해결 아이디어**: Boot가 이미 아는 "웹에 필요한 자동 구성", "JPA에 필요한 자동 구성"을 **층별로 묶어** 애노테이션 하나로 고르게 하자.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> - **`@SpringBootTest`** = 매장 문을 열고 **전체 리허설**
> - **`@WebMvcTest`** = **주문 카운터만** 켜기. 주방은 "네, 라떼요"라고 말해 주는 대역
> - **`@DataJpaTest`** = **창고만** 열기. 카운터는 불이 꺼져 있어요
> - **`@JsonTest`** = **영수증 프린터만** 켜기
>
> **비유와 실제가 다른 점**: 카운터만 켰을 때 주방 담당을 부르면 매장에서는 누가 와서 대답하지만, 슬라이스에서는 **빈이 없어서 시작부터 실패**해요. 대역을 꼭 세워 줘야 해요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 슬라이스마다 무엇이 뜨나 (실행 확인)

같은 앱(컨트롤러 둘, 서비스, 리포지토리, 필터, 외부 API 클라이언트)을 띄워 봤어요.

| 테스트 | 빈 수 | 컨트롤러 | 예외 처리기·필터 | 서비스 | 리포지토리 | `DataSource` |
|---|---|---|---|---|---|---|
| `@JsonTest` | 34 | — | — | — | — | — |
| `@RestClientTest(PayClient.class)` | 52 | — | — | — | — | — |
| `@DataJpaTest` | 80 | — | — | — | ✅ | ✅ |
| `@WebMvcTest(MenuController.class)` | 134 | **지정한 것만** | ✅ | — | — | — |
| `@SpringBootTest(webEnvironment = NONE)` | 171 | ✅ | ✅ | ✅ | ✅ | ✅ |
| `@SpringBootTest` | 255 | ✅ | ✅ | ✅ | ✅ | ✅ |

`@WebMvcTest`가 담는 것은 `@Controller`, `@ControllerAdvice`, `Filter`, `WebMvcConfigurer`, `HandlerInterceptor`, `HandlerMethodArgumentResolver`, `Converter`, `HttpMessageConverter`예요. **`@Service`, `@Component`, `@Repository`는 안 담아요.**

### 4.2 고르는 순서

```mermaid
flowchart TD
    Q{"무엇을 확인하나?"}
    Q -->|"규칙, 계산"| U["스프링 없이 new"]
    Q -->|"주소, 파라미터, 상태 코드"| W["@WebMvcTest"]
    Q -->|"매핑, 쿼리"| D["@DataJpaTest, @JdbcTest"]
    Q -->|"외부 API 호출"| R["@RestClientTest"]
    Q -->|"JSON 모양"| J["@JsonTest"]
    Q -->|"층과 층의 연결"| S["@SpringBootTest"]
```

### 4.3 `webEnvironment`

| 값 | 서버 | 부르는 방법 |
|---|---|---|
| `MOCK` (기본) | 안 뜸. 가짜 서블릿 환경 | `MockMvc`, `RestTestClient` |
| `RANDOM_PORT` | **진짜 Tomcat**, 빈 포트 | `RestTestClient` |
| `DEFINED_PORT` | 진짜, 정한 포트 | 포트가 겹치기 쉬워 피해요 |
| `NONE` | 웹 환경 자체가 없음 | 배치, 메시지 처리 |

---

## 5. 🟡 코드로 보기

### 5.1 의존성 — Boot 4부터 기술별로 (실행 확인)

```xml
<dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-webmvc-test</artifactId><scope>test</scope></dependency>
<dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-data-jpa-test</artifactId><scope>test</scope></dependency>
```

모든 테스트 스타터에 JUnit, AssertJ, Mockito가 들어 있어서 `spring-boot-starter-test`를 따로 적지 않아도 돼요.

### 5.2 웹 층만 (실행 확인)

```java
@WebMvcTest(MenuController.class)
class MenuControllerTest {
    @MockitoBean MenuService menuService;          // 서비스는 안 뜨니 대역을 세움
    @Autowired MockMvcTester mvc;

    @Test
    void 메뉴를_돌려준다() {
        given(menuService.get(1L)).willReturn(new Menu("라떼", 4500));
        assertThat(mvc.get().uri("/menus/1")).hasStatusOk()
            .bodyJson().extractingPath("$.name").isEqualTo("라떼");
    }

    @Test
    void 없으면_404() {
        given(menuService.get(9L)).willThrow(new NoSuchElementException("menu 9"));
        assertThat(mvc.get().uri("/menus/9")).hasStatus(HttpStatus.NOT_FOUND);     // @RestControllerAdvice까지 동작
    }
}
```

### 5.3 JSON과 외부 API (실행 확인)

```java
@JsonTest
class MenuJsonTest {
    @Autowired JacksonTester<Menu> json;
    @Test void 가격은_숫자() throws Exception {
        assertThat(json.write(new Menu("라떼", 4500))).extractingJsonPathNumberValue("$.price").isEqualTo(4500);
    }
}

@RestClientTest(PayClient.class)
class PayClientTest {
    @Autowired PayClient payClient;
    @Autowired MockRestServiceServer server;       // 진짜로 나가지 않고 여기서 대답
    @Test void 결제_상태를_읽는다() {
        server.expect(requestTo("https://pay.example.com/p/7"))
              .andRespond(withSuccess("{\"status\":\"PAID\"}", MediaType.APPLICATION_JSON));
        assertThat(payClient.status("7")).isEqualTo("PAID");
    }
}
```

`@RestClientTest`는 `RestClient.Builder`를 **주입받아** 만든 클라이언트에만 통해요. `RestClient.create()`로 만들면 진짜로 밖에 나가요.

### 5.4 전체를 띄워 흐름 확인 (실행 확인)

```java
@SpringBootTest(webEnvironment = RANDOM_PORT)
@AutoConfigureRestTestClient
class MenuFlowTest {
    @Autowired RestTestClient client;
    @Autowired MenuRepository repository;

    @Test
    void 저장한_메뉴를_API로_읽는다() {
        Menu saved = repository.save(new Menu("모카", 5000));
        client.get().uri("/menus/{id}", saved.getId()).exchange()
              .expectStatus().isOk()
              .expectBody().jsonPath("$.name").isEqualTo("모카");
    }
}
```

### 5.5 설정을 더하거나 바꾸기 (실행 확인)

| 방법 | 결과 |
|---|---|
| 테스트 안의 `@TestConfiguration static class` | 앱 설정에 **더함** |
| 바깥 파일의 `@TestConfiguration` | 저절로 안 잡힘. `@Import`해야 함 |
| 테스트 안의 `@Configuration static class` | 앱 설정을 **대신함**. 빈이 10개뿐이었어요 |
| 슬라이스에 `@Import(MenuService.class)` | 그 빈 하나만 더함 |

세 번째가 함정이에요. `Test` 네 글자를 빠뜨렸을 뿐인데 내 앱이 통째로 사라져요.

> [!example] 🧪 직접 해보기
> 1. `@WebMvcTest`에서 `@MockitoBean`을 지워 보세요. 어떤 메시지로 실패하나요?
> 2. `@WebMvcTest(MenuController.class)`에서 클래스 지정을 빼 보세요. 무엇이 더 필요해지나요?
> 3. `logging.level.org.springframework.test.context.cache=debug`를 켜고, 5.2와 5.4가 컨텍스트를 몇 개 만드는지 세어 보세요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`@SpringBootTest`를 붙이면 `MockMvc`도 들어온다"
> ✅ Boot 4부터 아니에요. `@AutoConfigureMockMvc`가 있어야 해요. 없이 주입받으니 `null`(필수라면 시작 실패)이었어요. `RestTestClient`도 `@AutoConfigureRestTestClient`가 필요해요.

> [!failure] ❌ 오해 2: "슬라이스가 언제나 더 빠르다"
> ✅ 하나만 보면 그래요. 하지만 슬라이스마다 **다른 컨텍스트**예요. 컨트롤러 30개를 `@WebMvcTest(X.class)`로 하나씩 나누면 컨텍스트도 30개예요. `@SpringBootTest` 하나를 100개 클래스가 나눠 쓰는 쪽이 더 빠를 수 있어요.

> [!failure] ❌ 오해 3: "`@SpringBootTest`에 `@Transactional`을 붙이면 언제나 롤백된다"
> ✅ `RANDOM_PORT`에서는 서버가 **다른 스레드, 다른 트랜잭션**으로 일해요. 테스트에서 저장만 하고 커밋하지 않은 메뉴를 API로 읽으니 **404**가 나왔어요. 반대로 API가 저장한 것은 롤백되지 않고 남아요. `MOCK`에서는 같은 스레드라 200이었어요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: `Unable to find a @SpringBootConfiguration`
> **증상**: 테스트가 시작하자마자 이 메시지로 실패해요.
> **원인**: Boot는 테스트 클래스의 **패키지에서 위로** 올라가며 `@SpringBootApplication`을 찾아요. 테스트가 다른 패키지에 있어요.
> **해결**: 테스트를 앱과 같은 패키지 아래에 둬요. 멀티 모듈에서 앱 클래스가 없는 모듈이라면 `src/test`에 빈 `@SpringBootApplication` 클래스를 하나 만들어요.

> [!warning] ⚠️ 함정 2: 슬라이스인데 엉뚱한 빈을 찾는다
> **증상**: `@WebMvcTest`가 `EntityManagerFactory`를 찾으며 실패해요.
> **원인**: 메인 클래스에 `@EnableJpaAuditing`이나 `@EnableBatchProcessing`을 붙였어요. 메인 클래스는 **모든 슬라이스**가 읽어요.
> **해결**: 그런 애노테이션은 별도 `@Configuration` 클래스로 옮겨요. 슬라이스는 그 클래스를 건너뛰어요. JPA 감사가 필요한 `@DataJpaTest`에서는 `@Import`로 더해요.

> [!warning] ⚠️ 함정 3: 시큐리티가 빠지거나 끼어든다
> **증상**: `@WebMvcTest`에서 갑자기 401이나 403이 나와요.
> **원인**: 시큐리티 필터는 슬라이스에도 들어와요. 내 `SecurityFilterChain` 설정이 함께 안 들어왔다면 기본 설정으로 막혀요.
> **해결**: `@Import(SecurityConfig.class)`로 내 설정을 넣고, 로그인한 사용자는 `@WithMockUser`로 만들어요([[13-12_시큐리티_테스트|13-12]]).

> [!warning] ⚠️ 함정 4: Boot 4로 올린 뒤 `import`가 줄줄이 깨진다
> **증상**: `package org.springframework.boot.test.autoconfigure.web.servlet does not exist`.
> **원인**: 테스트 지원이 기술별 모듈로 나뉘며 패키지가 바뀌었어요. `@WebMvcTest`는 이제 `org.springframework.boot.webmvc.test.autoconfigure`에 있어요.
> **해결**: 해당 기술의 테스트 스타터를 넣고 `import`를 다시 걸어요. 한꺼번에 옮기기 어려우면 `spring-boot-starter-test-classic`으로 먼저 넘어간 뒤 하나씩 바꿔요.

**베스트 프랙티스 정리**
- 흐름 확인은 공용 `@IntegrationTest` 하나로 모아 컨텍스트를 나눠 써요([[11-03_TestContext_프레임워크|11-03]]).
- `@WebMvcTest`는 컨트롤러가 하는 일(주소, 검증, 상태 코드, JSON)만. 업무 규칙은 여기서 확인하지 않아요.
- 메인 클래스는 `@SpringBootApplication` 하나만 붙은 채로 비워 둬요.
- 새 코드에 `TestRestTemplate`을 쓰지 않아요. **4.2에서 deprecated**됐고 4.4에서 사라져요. `RestTestClient`를 써요([[11-06_웹_계층_테스트|11-06]]).

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 슬라이스가 빈을 고르는 두 개의 체 (펼치기)
> 첫 번째 체는 **자동 구성**이에요. `@WebMvcTest`에는 `@AutoConfigureWebMvc`, `@AutoConfigureMockMvc`가 붙어 있고, 각각 어떤 자동 구성 클래스를 쓸지 `.imports` 파일에 적어 두었어요. 전체 자동 구성은 꺼요.
>
> 두 번째 체는 **컴포넌트 스캔**이에요. `@SpringBootApplication`의 스캔에는 `TypeExcludeFilter`가 걸려 있고, 슬라이스가 여기에 자기 필터를 끼워요.
> ```java
> // WebMvcTypeExcludeFilter
> includes.add(ControllerAdvice.class);
> includes.add(WebMvcConfigurer.class);
> includes.add(jakarta.servlet.Filter.class);
> includes.add(HandlerInterceptor.class);
> includes.add(Controller.class);
> // …
> ```
> 목록에 없는 타입은 스캔에서 빠져요. 그런데 4.1의 실험에서는 `@Component Helper`가 웹 슬라이스에 있었어요. `WebMvcConfigurer`를 구현한 설정 클래스가 `@Bean`으로 만들고 있었기 때문이에요. **담긴 설정 클래스의 `@Bean`은 모두** 따라 들어와요.
>
> 📁 `org/springframework/boot/webmvc/test/autoconfigure/WebMvcTypeExcludeFilter.java`

> [!info]- 🔬 Boot 4.2의 슬라이스 전체 목록 (펼치기)
> 모듈의 클래스 목록에서 직접 뽑았어요.
>
> | 층 | 애노테이션 |
> |---|---|
> | 웹 | `@WebMvcTest` `@WebFluxTest` `@GraphQlTest` `@WebServiceServerTest` |
> | HTTP 클라이언트 | `@RestClientTest` `@WebClientTest` `@WebServiceClientTest` |
> | 관계형 DB | `@DataJpaTest` `@DataJdbcTest` `@JdbcTest` `@JooqTest` |
> | 그 밖의 저장소 | `@DataMongoTest` `@DataRedisTest` `@DataElasticsearchTest` `@DataCassandraTest` `@DataCouchbaseTest` `@DataLdapTest` |
> | 형식 | `@JsonTest` |
>
> 딱 맞는 것이 없으면 `@SpringBootTest(classes = …)`에 필요한 `@AutoConfigure…`를 붙여 직접 조립해요. 4.1에서는 이렇게 조립할 때 진짜 서버를 더하는 `@AutoConfigureWebServer`가 생겼어요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | Boot 1.4 | `@SpringBootTest`, 슬라이스 첫 등장 | 설정을 손으로 짜지 않음 |
> | Boot 3.4 | `MockMvcTester`, `@MockBean` deprecated | AssertJ 방식, `@MockitoBean`으로 |
> | **Boot 4.0** | 테스트 모듈 분리와 패키지 이동, `@SpringBootTest`의 `MockMvc`·`TestRestTemplate` 자동 제공 중단, `@MockBean` 삭제, `RestTestClient` | 필요한 것만 명시 |
> | Boot 4.1 | `@AutoConfigureWebServer` | 직접 조립하는 테스트용 |
> | **Boot 4.2** | `TestRestTemplate` deprecated (4.4에서 삭제) | `RestTestClient`로 |

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 한 층이면 슬라이스, 층 사이면 `@SpringBootTest`.
> - `@WebMvcTest`에는 서비스가 없어요. 대역을 세워요.
> - `@TestConfiguration`은 더하기, `@Configuration`은 바꿔치기.
> - `RANDOM_PORT`에서는 테스트의 롤백이 서버까지 닿지 않아요.
> - Boot 4: `@AutoConfigureMockMvc`를 직접 붙여요.
> - 🔑 **한 문장 암기**: "**확인할 층만 켜고, 이웃은 대역으로.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[05-05_자동_구성의_원리|05-05 자동 구성]], [[11-03_TestContext_프레임워크|11-03 컨텍스트 캐싱]]
- 이 장을 기반으로 하는 개념: [[11-06_웹_계층_테스트|11-06 웹 계층 테스트]], [[11-07_데이터_계층_테스트|11-07 데이터 계층 테스트]], [[13-12_시큐리티_테스트|13-12 시큐리티 테스트]]

---

## 11. 🏋️ 연습 문제

**문제 1. (예측하기)** `MenuController`가 `MenuService`를 쓰고, `MenuService`가 `MenuRepository`를 써요. `@WebMvcTest(MenuController.class)`에서 `MenuRepository`를 `@MockitoBean`으로 만들었어요. 될까요?

> [!success]- 정답과 해설
> 실패해요. `MenuService` 빈이 없어서예요. 대역은 **바로 옆 이웃**에 세워야 해요. `MenuService`를 목으로 만들거나, 진짜 서비스를 쓰고 싶다면 `@Import(MenuService.class)`를 더하고 리포지토리를 목으로 둬요.

**문제 2. (고르기)** 요청 하나로 주문이 저장되고, 커밋된 뒤 이벤트 리스너가 메일을 보내요. 무엇으로 테스트할까요?

> [!success]- 정답과 해설
> `@SpringBootTest`예요. 층 넷이 이어져야 하고 **커밋이 실제로 일어나야** 해요. 그래서 테스트에 `@Transactional`을 붙이면 안 돼요. 붙이면 롤백되어 커밋 뒤 리스너가 불리지 않아요([[11-07_데이터_계층_테스트|11-07]]). 메일 클라이언트만 목으로 두고 호출을 확인해요.

**문제 3. (설계)** 컨트롤러 40개에 `@WebMvcTest(각각)`이 있고 빌드에서 2분이 걸려요. 줄일 방법 두 가지를 비교해 보세요.

> [!success]- 정답과 해설
> ① 공용 상위 클래스에 `@WebMvcTest`(전체 컨트롤러)와 모든 서비스의 `@MockitoBean(types = …)`을 모아 컨텍스트를 하나로 줄여요. 새 서비스가 생길 때마다 목록을 고쳐야 하는 게 단점이에요. ② 대부분을 `@SpringBootTest` + `MockMvcTester`의 공용 컨텍스트로 옮겨요. 목이 줄고 진짜 연결을 확인하지만 테스트 데이터를 준비해야 해요. 두 방법 모두 핵심은 **컨텍스트 수를 줄이는 것**이에요.

---

## 12. 🎤 면접 질문

> [!question]- Q. @WebMvcTest와 @SpringBootTest의 차이는 무엇인가요?
> @WebMvcTest는 컨트롤러, 예외 처리기, 필터, MVC 설정 등 웹 계층의 빈만 등록하고 서비스와 리포지토리는 등록하지 않으므로 협력 객체를 목으로 대체해야 합니다. @SpringBootTest는 애플리케이션 전체 컨텍스트를 구성해 계층 간 연결을 검증합니다. 전자는 요청 매핑과 직렬화 검증에, 후자는 핵심 흐름 검증에 사용합니다.

> [!question]- Q. webEnvironment의 MOCK과 RANDOM_PORT는 어떻게 다른가요?
> MOCK은 실제 서버 없이 모의 서블릿 환경에서 같은 스레드로 요청을 처리하고, RANDOM_PORT는 내장 서버를 임의 포트로 띄워 실제 HTTP로 통신합니다. RANDOM_PORT에서는 서버가 별도의 트랜잭션을 사용하므로 테스트의 @Transactional 롤백이 적용되지 않습니다.
> ↳ **꼬리 질문**: 실제 서버가 꼭 필요한 경우는 언제인가요? → 서블릿 컨테이너의 오류 페이지, 압축, 커넥션 설정처럼 서버 자체의 동작을 확인할 때입니다.

> [!question]- Q. @TestConfiguration과 @Configuration을 테스트에서 쓸 때의 차이는요?
> 테스트 클래스 안의 정적 @Configuration은 애플리케이션 설정을 대체하고, @TestConfiguration은 기존 설정에 추가됩니다. 최상위 클래스로 선언한 @TestConfiguration은 컴포넌트 스캔에서 제외되므로 @Import로 명시해야 합니다.

---

## ✅ 셀프 체크

- [ ] 여섯 가지 확인 목적에 맞는 애노테이션을 고를 수 있다
- [ ] `@WebMvcTest`에 담기는 타입과 안 담기는 타입을 안다
- [ ] `RANDOM_PORT`에서 롤백이 안 되는 이유를 설명할 수 있다
- [ ] Boot 4에서 달라진 네 가지를 말할 수 있다

## 📚 참고 자료

- [Spring Boot 4.0 마이그레이션 가이드](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide) · [4.1 릴리스 노트](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.1-Release-Notes)
- 소스 대조: `spring-boot-webmvc-test`, `spring-boot-resttestclient`, `spring-boot-web-server-test` 4.2.1
- 실행 확인: `a6`(슬라이스별 빈, 웹·JPA·JSON·클라이언트 슬라이스, 세 가지 환경), `a7`(`MockMvc` 기본 제공 여부, 설정 더하기와 바꾸기, 커밋 전 데이터가 보이는지)
- 함정 2와 3은 개념 설명이고 이 장에서 실행하지 않았어요. 시큐리티 쪽은 13-12에서 다뤄요

---

⬅️ 이전: [[11-03_TestContext_프레임워크|11-03 Spring TestContext 프레임워크와 컨텍스트 캐싱]] · 🗺 [[11-00_테스트_개요|파트 지도]] · ➡️ 다음: [[11-05_테스트_대역_MockitoBean|11-05 테스트 대역]]
