---
tags: [java, spring, kotlin]
---
# 5부. Spring에서 HTTP 요청을 검증하는 법 ^part-5

이전: [[TE-4부_테스트_대역과_변경하기_쉬운_설계|4부]] · [[TE_학습_로드맵|학습 로드맵]] · 다음: [[TE-6부_저장소와_트랜잭션_테스트|6부]]

> [!abstract] 5부에서 할 수 있게 되는 일
> 지금까지는 객체를 직접 만들어 불렀어요. 이제 **요청이 들어와 응답이 나가기까지**를 다뤄요. Spring을 언제 켜야 하는지, 요청의 약속을 어떻게 고정하는지, 거절이 정말 거절인지, MockMvc로는 보이지 않는 결함이 무엇인지를 실제로 돌려 확인해요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-16\|16장]] | 테스트할 때 Spring을 언제 띄워야 할까? | 물음에 맞는 가장 작은 범위를 고르고, 느려지는 까닭을 찾아요 |
| [[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-17\|17장]] | 컨트롤러 테스트는 어디까지 실행할까? | 요청과 응답의 약속을 글자 그대로 고정해요 |
| [[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-18\|18장]] | 성공 응답만 보면 권한 문제도 찾을 수 있을까? | 인증 없음, 권한 없음, 허용을 나눠 확인하고 거절 뒤도 봐요 |
| [[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-19\|19장]] | MockMvc가 통과해도 실제 HTTP에서 실패할까? | 실제 포트에서만 보이는 결함을 가려내요 |

> [!note] 5부부터는 도커가 필요해요
> 실습은 `_실습/backend/`에 있어요. Spring Boot 4.1.3을 쓰고, 진짜 MySQL 8.4를 컨테이너로 띄워요. `./show bike.ch17.ApiContractTest`처럼 클래스 하나씩 돌려요.

---

## 16장. 테스트할 때 Spring을 언제 띄워야 할까? ^te-16

### 먼저 답부터

**확인하려는 것이 Spring이 하는 일일 때만 띄워요. 띄우더라도 물음이 닿는 곳까지만요.**

![[te-16-1_범위마다_켜지는_것.svg]]

- 요금 계산처럼 **우리 코드만의 일**은 `new`로 만들어 확인해요.
- `@Valid`, JSON, 트랜잭션처럼 **Spring이 끼어드는 일**은 Spring을 켜야 보여요.
- 켜는 시간은 **설정이 다를 때마다** 다시 들어요. 같은 설정이면 다시 써요.

### 어떤 일이 있었나요

> 모든 테스트에 `@SpringBootTest`가 붙어 있었어요. 요금 계산을 한 줄 고쳐도 확인에 4분이 걸려서 다들 푸시하고 기다렸어요. 반대로 옆 팀은 Spring이 느리다며 컨트롤러도 `new`로 만들어 시험했어요. 빈 자전거 번호를 막는 `@NotBlank`가 **한 번도 실행된 적이 없다**는 것을 운영에서 알았어요.

이 장을 마치면 물음마다 실행 범위를 고르고, 테스트가 느려진 까닭을 켠 횟수에서 찾을 수 있어요. 의존성을 밖에서 받는 설계([[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-14|14장]])를 알면 돼요.

### 지킬 약속: 필요한 만큼만 진짜로

| 항목 | 이 장의 내용 |
|---|---|
| 입력 | 같은 앱을 여섯 범위로 켠 테스트 하나씩 |
| 처음 상태 | 새 자바 프로세스. 아무것도 켜져 있지 않음 |
| 일어나는 일 | 테스트를 한 번, 이어서 한 번 더 돌려요 |
| 기대 결과 | 범위마다 무엇이 진짜인지 말할 수 있어요 |
| 있으면 안 되는 일 | 실행되지 않은 부품을 확인했다고 믿기 |

### Spring이 켜진다는 것은 객체 묶음이 만들어진다는 뜻이에요

Spring은 시작할 때 컨트롤러, 서비스, DB 연결 같은 객체를 만들어 서로 이어 놓아요. 이 객체 하나하나를 **빈**(bean), 묶음 전체를 **컨텍스트**(ApplicationContext)라고 불러요. 테스트에서 "Spring을 띄운다"는 말은 이 묶음을 만든다는 뜻이에요.

**코드: 객체만. Spring이 없어요**

```java src=ScopeTests#plain
static class Plain {
    @Test void 번호를_다듬는다() {
        var command = new ApproveCommand("A", "U1", "k1", " b17 ");
        assertThat(command.bikeNumber()).isEqualTo("B17");
    }
}
```

**코드: 웹 조각만**

```java src=ScopeTests#web
@WebMvcTest(ApprovalController.class) @Import(SecurityConfig.class)
static class WebSlice {
    @Autowired MockMvcTester mvc;
    @MockitoBean ApprovalDesk desk;  // 서비스는 대역이에요

    @Test void 빈_번호는_400이다() {
        String json = "application/json", empty = "{\"bikeId\":\"\"}";
        var result = Ask.approval(mvc, "A", "test-U1", "k1", json, empty);
        assertThat(result).hasStatus(400);
    }
    @AfterAll static void beans(@Autowired ApplicationContext c) { Cost.beans(c); }
}
```

**코드: 전체. 서비스와 DB까지 진짜예요**

```java src=ScopeTests#full
@SpringBootTest @AutoConfigureMockMvc @Import(MySqlConfig.class)
static class Full {
    @Autowired MockMvcTester mvc;

    @Test void 토큰이_없으면_401이다() {
        assertThat(Ask.approval(mvc, "A", null)).hasStatus(401);
    }
    @AfterAll static void beans(@Autowired ApplicationContext c) { Cost.beans(c); }
}
```

| 표시 | 켜는 것 | 만든 빈 | 놓치는 것 |
|---|---|---:|---|
| 없음 | 아무것도 | 0개 | Spring이 하는 일 전부 |
| `@SpringJUnitConfig` | 적어 준 설정만 | 9개 | 적지 않은 것 전부 |
| `@WebMvcTest` | 컨트롤러, JSON, 입력 검사, 필터 | 170개 | 대역으로 바꾼 서비스와 DB |
| `@DataJpaTest` | 엔티티, 저장소, DB 연결 | 99개 | 서비스의 순서, 요청 처리 |
| `@SpringBootTest` | 앱 전체. 요청은 흉내 냄 | 310개 | 포트와 톰캣 |
| `@SpringBootTest(RANDOM_PORT)` | 앱 전체와 진짜 포트 | 308개 | 앞단의 프록시, 다른 서비스 |

`@WebMvcTest`나 `@DataJpaTest`처럼 앱의 한 부분만 켜는 것을 **조각**(slice) 테스트라고 해요.

> [!quote]- 코드와 실행 기록 원본: 여섯 범위의 시간
> ```java src=ScopeTests#small
> @SpringJUnitConfig(classes = Numbers.class)
> static class SmallSpring {
>     @Autowired Supplier<String> numbers;
>     @Test void 승인_번호가_칸에_들어간다() { assertThat(numbers.get()).hasSizeLessThanOrEqualTo(24); }
>     @AfterAll static void beans(@Autowired ApplicationContext c) { Cost.beans(c); }
> }
> ```
> ```java src=ScopeTests#jpa
> @DataJpaTest @Import(MySqlConfig.class) @AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
> static class JpaSlice {
>     @Autowired BikeRepository bikes;
>     @Test void 저장하고_찾는다() {
>         bikes.saveAndFlush(new Bike(new BikeId("A", "N1"), Bike.State.AVAILABLE, 7));
>         assertThat(bikes.findById(new BikeId("A", "N1"))).isPresent();
>     }
>     @AfterAll static void beans(@Autowired ApplicationContext c) { Cost.beans(c); }
> }
> ```
> ```java src=ScopeTests#port
> @SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT) @AutoConfigureRestTestClient
> @Import(MySqlConfig.class)
> static class Port {
>     @Autowired RestTestClient client;
> 
>     @Test void 다른_지역이면_403이다() {
>         Ask.approval(client, "B", "k1").expectStatus().isForbidden();
>     }
>     @AfterAll static void beans(@Autowired ApplicationContext c) { Cost.beans(c); }
> }
> ```
> 범위마다 새 자바 프로세스에서 두 번씩 돌렸어요. 시간은 컴퓨터마다 달라요. 순서와 비율만 보세요.
> ```text out=backend/16-cost
> Plain | 처음 0.4초 | 다시 0.01초 | 빈 0개
> SmallSpring | 처음 2.2초 | 다시 0.02초 | 빈 9개
> WebSlice | 처음 5.0초 | 다시 0.04초 | 빈 170개
> MySQL 준비 16.0초
> JpaSlice | 처음 6.8초 | 다시 0.04초 | 빈 99개
> MySQL 준비 9.2초
> Full | 처음 7.0초 | 다시 0.02초 | 빈 310개
> MySQL 준비 8.9초
> Port | 처음 7.3초 | 다시 0.03초 | 빈 308개
> ```

### 설정이 똑같으면 켜 둔 것을 다시 써요

#### 실행 직전: 테스트 클래스를 일곱 번 돌리면 Spring은 몇 번 켜질까요?

모두 같은 부모를 물려받고, 몇 개는 설정을 조금씩 더했어요.

**코드: 부모와 똑같은 둘**

```java src=CacheTests#base
@WebMvcTest(ApprovalController.class) @Import(SecurityConfig.class)
static abstract class Base {
    @MockitoBean ApprovalDesk desk;
    @Test void t() {}
}
static class A extends Base {}
static class B extends Base {}  // A와 똑같아요
```

**코드: 설정을 하나씩 더한 넷**

```java src=CacheTests#other
@TestPropertySource(properties = "note=1")
static class 속성을_더함 extends Base {}

@ActiveProfiles("test")
static class 프로필을_바꿈 extends Base {}

static class 대역을_하나_더 extends Base { @MockitoBean AttemptLog log; }

@DirtiesContext  // 끝나면 버려요
static class 버리고_끝냄 extends Base {}
```

#### 실행 직후: 일곱 번 가운데 다섯 번 켜졌어요

![[te-16-2_다시_쓰면_거의_공짜.svg]]

처음 한 번은 클래스를 읽어 들이느라 유난히 길고, 그다음부터는 켤 때마다 0.5초가 안 걸려요. DB와 톰캣까지 켜는 전체 테스트라면 한 번이 몇 초예요.

**정확히 말하면** Spring은 컨텍스트를 만든 **설정 묶음을 열쇠로** 적어 두고, 열쇠가 같으면 다시 써요. 열쇠에는 설정 클래스, 켜진 프로필, `@TestPropertySource`의 속성, `@DynamicPropertySource`, 그리고 **`@MockitoBean`으로 바꾼 빈**이 들어가요. 테스트 클래스마다 다른 빈을 대역으로 바꾸면 그만큼 새로 켜요. **같은 빈을 바꿔도 필드 이름이 다르면** 새로 켜는 것도 확인했어요. 한쪽은 `desk`, 한쪽은 `service`라고 적었더니 0.5초쯤을 다시 썼어요.

| 느려지는 습관 | 바꾸는 방법 |
|---|---|
| 클래스마다 `@MockitoBean` 조합이 달라요 | 자주 쓰는 조합을 부모 클래스 하나로 모아요 |
| 데이터가 섞여서 `@DirtiesContext`를 붙여요 | 컨텍스트를 버리지 말고 데이터를 되돌려요([[TE-6부_저장소와_트랜잭션_테스트#^te-21\|21장]]) |
| 테스트마다 속성을 하나씩 바꿔요 | 그 설정을 받는 객체를 `new`로 만들어 시험해요 |
| 테스트 클래스마다 프로세스를 나눠요 | 열쇠를 적은 곳이 프로세스 안이라 나누면 다시 쓰지 못해요 |

기본으로 32개까지 들고 있고, 넘치면 오래 안 쓴 것부터 닫아요. Spring Framework 7부터는 다른 컨텍스트로 넘어갈 때 쉬는 쪽의 예약 작업과 메시지 수신을 **잠시 멈춰요.** 그 전 버전에서는 안 쓰는 컨텍스트의 예약 작업이 뒤에서 계속 돌며 다른 테스트의 데이터를 건드릴 수 있었어요.

> [!quote]- 실행 기록 원본: 켠 횟수
> 기록 끝의 `필드_이름만_다름`은 필드 이름만 다르게 적은 클래스예요.
> ```java src=CacheTests#name
> /** 바꾼 빈은 같고 필드 이름만 달라요. */
> @WebMvcTest(ApprovalController.class) @Import(SecurityConfig.class)
> static class 필드_이름만_다름 { @MockitoBean ApprovalDesk service; @Test void t() {} }
> ```
> ```text out=backend/16-cache
> A: 새로 켬, 3.6초
> B: 다시 씀, 0.0초
> 속성을_더함: 새로 켬, 0.4초
> 프로필을_바꿈: 새로 켬, 0.4초
> 대역을_하나_더: 새로 켬, 0.3초
> 버리고_끝냄: 다시 씀, 0.0초
> A: 새로 켬, 0.3초
> 필드_이름만_다름: 새로 켬, 0.3초
> 켠 횟수 6, 남아 있는 컨텍스트 5
> ```
> 여러분의 프로젝트에서는 로그 `org.springframework.test.context.cache`를 `DEBUG`로 켜면 켠 횟수(missCount)와 다시 쓴 횟수(hitCount)가 나와요.

### 물음이 범위를 정해요

![[te-16-3_물음에_맞는_범위.svg]]

작은 범위로 대부분을 확인하고, **부품이 이어지는 자리**만 넓은 범위로 한두 번 확인해요. 같은 검증을 다섯 범위에서 되풀이하지는 않아요. 요금 여덟 가지는 객체로, "그 요금이 응답에 실린다"는 웹 조각으로 한 번이면 돼요.

**`@Mock`과 `@MockitoBean`은 달라요.** `@Mock`([[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-13|13장]])은 그냥 객체예요. `@MockitoBean`은 **컨텍스트 안의 빈을 바꿔 끼워요.** Spring 없이 도는 테스트에는 `@Mock`이면 충분해요. 예전의 `@MockBean`은 Spring Boot 4에서 없어졌어요.

### 테스트를 시험해요: 정말 진짜가 켜졌나요?

범위를 믿기 전에 한 번 확인해요. `@WebMvcTest`에서 `@NotBlank`를 지우면 빈 번호 테스트가 실패해야 해요. DB 조각이라면 연결된 제품 이름을 찍어 봐요([[TE-6부_저장소와_트랜잭션_테스트#^te-22|22장]]). `No qualifying bean of type …`으로 실패하면 결함이 아니라, 그 범위가 켜지 않는 빈을 찾고 있는 거예요.

### 무엇을 고를까요

| 방법 | 고를 때 | 대가 |
|---|---|---|
| `new`로 직접 | 계산, 규칙, 순서 | Spring이 하는 일은 못 봐요 |
| 조각 | 요청의 약속, 매핑과 쿼리 | 빠진 설정을 직접 넣어야 해요([[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-18\|18장]]) |
| 전체 + MockMvc | 서비스와 트랜잭션이 이어지는지 | 느리고, 실패한 자리를 찾기 어려워요 |
| 전체 + 실제 포트 | 톰캣과 오류 화면, 커밋된 결과 | 데이터를 직접 치워야 해요([[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-19\|19장]]) |

> [!note]- 실험 카드: 설정이 갈라져 느려진 테스트
> | 항목 | 내용 |
> |---|---|
> | 지킬 약속 | 같은 설정이면 Spring을 한 번만 켜요 |
> | 잘못될 경우 | 클래스 수만큼 켜서 몇 분씩 걸려요 |
> | 실행 범위 | 웹 조각 클래스 일곱 개, 한 프로세스 |
> | 준비와 행동 | 속성, 프로필, 대역을 하나씩 바꾼 클래스를 차례로 돌려요 |
> | 기대값의 출처 | Spring 문서의 캐시 열쇠 목록 |
> | 오류 신호 | 켠 횟수 5. 똑같은 설정이었다면 1 |
> | 놓칠 수 있는 위험 | 병렬 실행, 여러 프로세스로 나눈 빌드 |
> | 다음 확인 | 빌드 작업을 나누는 방법 [[TE-10부_성능과_지속적_통합#^te-38|38장]] |

### 스스로 확인하기

**핵심 세 문장**

1. Spring을 켜는 까닭은 입력 검사, JSON, 트랜잭션처럼 Spring이 하는 일을 확인하기 위해서예요.
2. 범위를 넓히면 진짜가 늘지만 켜는 시간과 실패 원인을 찾는 시간도 늘어요.
3. 컨텍스트는 설정이 똑같을 때만 다시 쓰이므로 대역과 속성의 조합을 줄이면 빨라져요.

**직접 바꿔 볼 과제**: `CacheTests`의 `대역을_하나_더`와 똑같은 대역을 쓰는 클래스를 하나 더 만들고 `Count`에 넣어 보세요. 켠 횟수는 5일까요, 6일까요?

**면접 질문**: "@SpringBootTest와 슬라이스 테스트를 어떤 기준으로 나눠 씁니까?" → [[TE_면접_질문#^iv-16|면접 질문 16]]

문제 풀기는 [[TE_연습문제#^ex-16|연습문제 16]].

**다음 장으로 넘어갈 기준**: 가지고 있는 `@SpringBootTest` 하나를 골라 "이 물음에 필요한 진짜 부품"을 적고, 더 작은 범위로 옮길 수 있는지 정하면 넘어가요.

### 출처

- [Spring Framework 7.0 컨텍스트 캐시](https://docs.spring.io/spring-framework/reference/7.0.6/testing/testcontext-framework/ctx-management/caching.html): 열쇠에 들어가는 것, 기본 32개. [쉬는 컨텍스트 멈추기](https://docs.spring.io/spring-framework/reference/7.0.6/testing/testcontext-framework/ctx-management/context-pausing.html).
- [Spring Boot 4.1 앱 테스트](https://docs.spring.io/spring-boot/4.1/reference/testing/spring-boot-applications.html): 조각마다 켜는 것, `MOCK`과 `RANDOM_PORT`.
- 직접 실행: `bike.ch16`. **증거의 수준**: 한 JVM과 실제 MySQL. 시간은 이 책을 쓴 컴퓨터에서 한 번 잰 값이에요.

---

## 17장. 컨트롤러 테스트는 어디까지 실행할까? ^te-17

### 먼저 답부터

**요청 글자가 들어와 객체가 되고, 결과가 다시 글자로 나가는 데까지요. 서비스는 대역으로 바꿔요.**

![[te-17-1_요청이_지나는_문.svg]]

- 컨트롤러 테스트가 지키는 것은 **다른 사람과 맺은 약속**이에요. 필드 이름, 상태, 오류 코드가 그것이에요.
- 요청과 응답은 **글자 그대로** 적어요. 제품 클래스로 만들면 이름이 바뀌어도 몰라요.
- 거절할 때는 **서비스를 부르지 않았는지**도 봐요.

### 어떤 일이 있었나요

> 응답 필드를 snake_case로 통일하자며 설정 한 줄을 바꿨어요. 컨트롤러 테스트는 모두 초록색이었어요. 배포하고 10분 뒤 앱에서 승인 번호가 모두 빈칸으로 나왔어요. 테스트가 응답을 **서버의 클래스로 다시 읽어서** 비교했기 때문에, 이름이 바뀐 것을 양쪽이 사이좋게 받아들였어요.

이 장을 마치면 요청과 응답의 약속을 테스트로 고정하고, 약속이 바뀌었을 때만 실패하게 만들 수 있어요. 웹 조각([[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-16|16장]])을 알면 돼요.

### 지킬 약속: 대여 승인 API

| 항목 | 이 장의 내용 |
|---|---|
| 입력 | `POST /tenants/A/approvals`, 헤더 `Idempotency-Key`, 본문 `{"bikeId":"B17"}` |
| 처음 상태 | 로그인한 U1은 A 지역 사용자. 서비스는 대역 |
| 일어나는 일 | 요청을 읽고, 검사하고, 서비스를 부르고, 응답을 적어요 |
| 기대 결과 | 201과 `{"approvalId":"R1","bikeId":"B17","heldVersion":8,"state":"HELD"}` |
| 있으면 안 되는 일 | 틀린 입력으로 서비스를 부르기, 이유 없는 400 |

### new로 부르면 입력 검사가 실행되지 않아요

![[te-17-3_직접_부르면_건너뛰는_검사.svg]]

**코드: 컨트롤러를 직접 불렀어요**

```java src=DirectCallTests#direct
var controller = new ApprovalController(desk);
// 빈 번호
controller.approve("A", () -> "U1", "k1", new ApprovalController.Request(""));
// 그대로 넘어갔어요
verify(desk).approve(new ApproveCommand("A", "U1", "k1", ""));
```

빈 번호가 서비스까지 갔고, 테스트는 통과했어요. `@NotBlank`와 `@Valid`는 **표시일 뿐**이에요. 그 표시를 읽고 검사하는 것은 Spring MVC라서, MVC를 거치지 않으면 아무 일도 일어나지 않아요.

### 약속을 글자 그대로 적어요

**코드: 웹 조각을 켜고 서비스를 바꿔요**

```java src=ApiContractTest#head
@WebMvcTest(ApprovalController.class)      // 컨트롤러와 MVC만 켜요
@Import(SecurityConfig.class)              // 보안 설정은 직접 넣어야 해요
class ApiContractTest {
    @Autowired MockMvcTester mvc;
    @MockitoBean ApprovalDesk desk;        // 서비스는 대역으로 바꿔요
```

**코드: 올바른 요청**

```java src=ApiContractTest#ok
@Test void 올바른_요청은_약속한_본문과_201을_준다() {
    when(desk.approve(any())).thenReturn(approved());

    assertThat(post("k1", "application/json", "{\"bikeId\":\"B17\"}"))
            .hasStatus(201).bodyJson().isStrictlyEqualTo("""
            {"approvalId":"R1","bikeId":"B17","heldVersion":8,"state":"HELD"}""");

    var sent = ArgumentCaptor.forClass(ApproveCommand.class);
    verify(desk).approve(sent.capture());  // 서비스에 넘어간 값도 봐요
    // 지역, 사용자, 키, 자전거
    var expected = new ApproveCommand("A", "U1", "k1", "B17");
    assertThat(sent.getValue()).isEqualTo(expected);
}
```

`MockMvcTester`는 요청을 만들어 MVC에 넣고 응답을 AssertJ([[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-10|10장]])로 확인하는 도구예요. `isStrictlyEqualTo`는 필드가 **하나라도 더 있거나 빠지면** 실패해요. 서비스에 넘어간 값(`sent`)까지 보는 것은, 응답이 맞아도 `tenant`와 `rider`를 뒤바꿔 넘기는 결함이 있을 수 있어서예요.

요청을 만드는 줄은 되풀이되니 도우미로 뺐어요. 본문은 여전히 글자로 넘겨요.

> [!quote]- 코드 원본: 요청을 보내는 도우미
> ```java src=Ask#mvc
> /** MockMvc로 보내요. 토큰이나 키가 null이면 그 헤더를 빼요. */
> public static MvcTestResult approval(MockMvcTester mvc, String tenant, String token,
>                                      String key, String type, String body) {
>     var request = mvc.post().uri("/tenants/" + tenant + "/approvals");
>     if (token != null) request.header("Authorization", "Bearer " + token);
>     if (key != null) request.header("Idempotency-Key", key);
>     return request.contentType(type).content(body).exchange();
> }
> ```

**코드: 거절하는 요청 일곱 가지**

```java src=ApiContractTest#bad
@ParameterizedTest(name = "{0}")
@CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
        번호가 없음 | k1 | json | {}                 | 400 | INVALID_INPUT
        번호가 빈칸 | k1 | json | {"bikeId":" "}     | 400 | INVALID_INPUT
        이름이 다름 | k1 | json | {"bike_id":"B17"}  | 400 | INVALID_INPUT
        목록을 넣음 | k1 | json | {"bikeId":["B17"]} | 400 | UNREADABLE_BODY
        JSON이 끊김 | k1 | json | {"bikeId":         | 400 | UNREADABLE_BODY
        JSON이 아님 | k1 | xml  | {"bikeId":"B17"}   | 415 | JSON_ONLY
        키가 없음   |    | json | {"bikeId":"B17"}   | 400 | KEY_REQUIRED
        """)
void 거절(String why, String key, String type, String body,
        int status, String code) {
    assertThat(post(key, "application/" + type, body))
            .hasStatus(status).bodyJson().isStrictlyEqualTo(Json.code(code));

    verify(desk, never()).approve(any());  // 서비스를 부르지 않았어요
}
```

| 보낸 것 | 답 | 까닭 |
|---|---|---|
| `{}` · 빈칸 · `bike_id` | 400 `INVALID_INPUT` | 읽기는 했지만 `bikeId`가 비어 있어요 |
| `{"bikeId":["B17"]}` · 끊긴 JSON | 400 `UNREADABLE_BODY` | 객체로 바꾸지 못했어요 |
| `application/xml` | 415 `JSON_ONLY` | 읽어 보지도 않아요 |
| 키 헤더 없음 | 400 `KEY_REQUIRED` | 같은 요청인지 알아볼 수 없어요 |

이름을 틀린 `bike_id`는 **모르는 필드라서 버려지고**, 비어 있는 `bikeId`가 걸렸어요. 필수가 아닌 필드였다면 조용히 지나갔을 거예요.

> [!quote]- 코드와 실행 기록 원본: ApiContractTest.java
> ```java src=ApiContractTest#refused
> @ParameterizedTest
> @CsvSource({"KEY_REUSED, 409", "BIKE_UNAVAILABLE, 409", "BIKE_CHANGED, 409", "BIKE_NOT_FOUND, 404"})
> void 서비스의_거절이_상태와_코드로_바뀐다(Refused.Code code, int status) {
>     when(desk.approve(any())).thenThrow(new Refused(code));
>     assertThat(post("k1", "application/json", Json.B17))
>             .hasStatus(status).bodyJson().isStrictlyEqualTo(Json.code(code.name()));
> }
> ```
> ```text out=backend/17-contract
> ✓ 올바른_요청은_약속한_본문과_201을_준다
> ✓ 거절(String, String, String, String, int, String) > "번호가 없음"
> ✓ 거절(String, String, String, String, int, String) > "번호가 빈칸"
> ✓ 거절(String, String, String, String, int, String) > "이름이 다름"
> ✓ 거절(String, String, String, String, int, String) > "목록을 넣음"
> ✓ 거절(String, String, String, String, int, String) > "JSON이 끊김"
> ✓ 거절(String, String, String, String, int, String) > "JSON이 아님"
> ✓ 거절(String, String, String, String, int, String) > "키가 없음"
>   숫자 17을 보내면: 201
> ✓ 글자_자리에_숫자를_넣으면
> ✓ 긴_키는_400이다
> ✓ 서비스의_거절이_상태와_코드로_바뀐다(Code, int) > [1] code = "KEY_REUSED", status = "409"
> ✓ 서비스의_거절이_상태와_코드로_바뀐다(Code, int) > [2] code = "BIKE_UNAVAILABLE", status = "409"
> ✓ 서비스의_거절이_상태와_코드로_바뀐다(Code, int) > [3] code = "BIKE_CHANGED", status = "409"
> ✓ 서비스의_거절이_상태와_코드로_바뀐다(Code, int) > [4] code = "BIKE_NOT_FOUND", status = "404"
> 발견 14, 성공 14, 실패 0, 건너뜀 0
> 종료 코드 0
> ```
> 오류를 약속한 모양으로 바꾸는 코드예요.
> ```java src=ApiErrors#errors
> @ExceptionHandler(Refused.class)
> ResponseEntity<Body> refused(Refused e) {
>     var status = e.code == Refused.Code.BIKE_NOT_FOUND ? HttpStatus.NOT_FOUND : HttpStatus.CONFLICT;
>     return ResponseEntity.status(status).body(new Body(e.code.name()));
> }
> @ExceptionHandler({MethodArgumentNotValidException.class, HandlerMethodValidationException.class})
> @ResponseStatus(HttpStatus.BAD_REQUEST)
> Body invalid() { return new Body("INVALID_INPUT"); }
> 
> @ExceptionHandler(HttpMessageNotReadableException.class) @ResponseStatus(HttpStatus.BAD_REQUEST)
> Body unreadable() { return new Body("UNREADABLE_BODY"); }
> 
> @ExceptionHandler(MissingRequestHeaderException.class) @ResponseStatus(HttpStatus.BAD_REQUEST)
> Body noKey() { return new Body("KEY_REQUIRED"); }
> 
> @ExceptionHandler(HttpMediaTypeNotSupportedException.class) @ResponseStatus(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
> Body notJson() { return new Body("JSON_ONLY"); }
> ```
> 헤더에 `@Size`를 붙이면 입력 오류가 `HandlerMethodValidationException`으로 나와요. 본문만 검사할 때의 `MethodArgumentNotValidException`과 이름이 달라서, 둘 다 적지 않으면 한쪽은 약속한 코드 없이 나가요.

### 숫자 17은 거절되지 않았어요

`{"bikeId":17}`을 보내면 400일 것 같지만 **201**이 나왔어요. JSON을 읽는 Jackson이 숫자를 글자 `"17"`로 바꿔 줬거든요. 결함일까요? **약속에 없으면 판단할 수 없어요.** 받아 줄지 정하고, 정한 쪽을 테스트로 적어요. 막기로 했다면 Jackson의 형 변환 설정을 바꿔요.

이런 자리를 찾으려면 "될 것 같은 입력"이 아니라 **헷갈리는 입력**을 실제로 보내 봐야 해요.

### 제품 클래스로 비교하면 함께 틀려요

#### 실행 직전: 필드 이름 규칙을 통째로 바꾸면 어떤 테스트가 알아챌까요?

설정 `spring.jackson.property-naming-strategy=SNAKE_CASE` 한 줄로 `bikeId`가 `bike_id`가 돼요.

**코드: 제품 클래스를 거치는 두 검사**

```java src=RenamedTests#weak
@Test void 상태만_본다() {
    assertThat(post(productRequest())).hasStatus(201);
}
@Test void 제품_클래스로_읽어_비교한다() throws Exception {
    String text = post(productRequest()).getResponse().getContentAsString();

    // 서버의 클래스로 다시 읽어요
    Response body = json.readValue(text, Response.class);
    assertThat(body).isEqualTo(new Response("R1", "B17", 8, "HELD"));
}
String productRequest() { return json.writeValueAsString(new Request("B17")); }
```

#### 실행 직후: 글자로 적은 테스트만 실패했어요

![[te-17-2_이름이_바뀐_응답.svg]]

요청도 제품 클래스로 만들었기 때문에 **보내는 쪽까지 함께** 바뀌었어요. 실제 앱은 서버의 클래스를 쓰지 않아요. 앱이 보내고 받는 것은 글자예요.

> [!quote]- 코드와 실행 기록 원본: RenamedTests.java
> ```java src=RenamedTests#strong
> @Test void 글자_그대로_보내고_비교한다() {
>     assertThat(post("{\"bikeId\":\"B17\"}"))
>             .hasStatus(201).bodyJson().isStrictlyEqualTo("""
>             {"approvalId":"R1","bikeId":"B17","heldVersion":8,"state":"HELD"}""");
> }
> ```
> `./show bike.ch17.RenamedTests -Dspring.jackson.property-naming-strategy=SNAKE_CASE`
> ```text out=backend/17-renamed
> ✓ 상태만_본다
> ✓ 제품_클래스로_읽어_비교한다
> ✕ 글자_그대로_보내고_비교한다
>     AssertionFailedError: [HTTP status code] 
>     expected: 201
>      but was: 400
>     at RenamedTests.java:44
> 발견 3, 성공 2, 실패 1, 건너뜀 0
> 종료 코드 1
> ```

### Kotlin으로 쓰면

Kotlin에는 요청을 묶음으로 적는 문법이 따로 있어요. 확인하는 내용은 같아요.

```kotlin src=KotlinContractTest#kotlin
@Test fun `올바른 요청은 201과 약속한 본문을 준다`() {
    val command = ApproveCommand("A", "U1", "k1", "B17")
    whenever(desk.approve(any())).thenReturn(Approval("R1", command, 8))

    mvc.post("/tenants/A/approvals") {
        header("Authorization", "Bearer test-U1")
        header("Idempotency-Key", "k1")
        contentType = MediaType.APPLICATION_JSON
        content = """{"bikeId":"B17"}"""
    }.andExpect {
        status { isCreated() }
        jsonPath("$.approvalId") { value("R1") }
        jsonPath("$.heldVersion") { value(8) }
    }
}
```

`lateinit`은 "나중에 채워진다"는 표시예요. 대역은 Spring이 넣어 주니까요. 요청 본문은 `"""` 세 개로 감싸면 따옴표를 그대로 적을 수 있어요. 여기의 `any()`는 mockito-kotlin의 것이에요([[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-13|13장]]).

> [!quote]- 실행 기록 원본: KotlinContractTest.kt
> ```text out=backend/17-kotlin
> ✓ 올바른 요청은 201과 약속한 본문을 준다
> 발견 1, 성공 1, 실패 0, 건너뜀 0
> 종료 코드 0
> ```

### 테스트를 시험해요: 약속을 하나씩 깨 봐요

`@NotBlank`를 지워요. 비어 있는 번호 셋이 실패해야 해요. 응답 record에 필드를 하나 더해요. `isStrictlyEqualTo`가 실패해야 해요. 필드 추가를 **허용하는 약속**이라면 `isLenientlyEqualTo`를 써요. 무엇을 허용할지는 [[TE-7부_외부_API와_메시지_계약#^te-25|25장]]에서 정해요.

모든 요청이 403이라면 결함이 아니라 보안 설정을 가져오지 않은 거예요([[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-18|18장]]).

### 무엇을 고를까요

| 도구 | 어울리는 자리 |
|---|---|
| `MockMvcTester` | 새로 쓰는 테스트. AssertJ와 같은 모양이고 예외도 결과로 담아요 |
| `MockMvc`의 `perform(…).andExpect(…)` | 이미 있는 테스트. 지금도 잘 동작해요 |
| `RestTestClient` | 같은 테스트를 실제 포트에도 돌리고 싶을 때([[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-19\|19장]]) |
| `@JsonTest` | 날짜나 금액의 JSON 모양만 많이 확인할 때 |

문자열 비교가 길어지면 응답 본문을 파일에 두는 것도 좋아요. 갱신할 때 달라진 줄을 읽는 것은 똑같아요([[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-15|15장]]).

> [!note]- 실험 카드: 테스트와 함께 바뀐 필드 이름
> | 항목 | 내용 |
> |---|---|
> | 지킬 약속 | 응답 필드는 `approvalId`, `bikeId`, `heldVersion`, `state` |
> | 잘못될 경우 | 앱이 값을 읽지 못해 빈칸을 보여줘요 |
> | 실행 범위 | 웹 조각. 서비스는 대역 |
> | 준비와 행동 | 이름 규칙을 바꾼 설정으로 세 검사를 돌려요 |
> | 기대값의 출처 | 앱과 맺은 API 문서의 예시 |
> | 오류 신호 | `expected: 201 but was: 400` |
> | 놓칠 수 있는 위험 | 옛 앱과 새 서버가 섞여 도는 기간, 앱이 읽는 방법 |
> | 다음 확인 | 소비자와 맺는 계약 [[TE-7부_외부_API와_메시지_계약#^te-25|25장]] |

### 스스로 확인하기

**핵심 세 문장**

1. 컨트롤러 테스트는 요청 글자를 객체로, 결과를 응답 글자로 바꾸는 자리와 오류 응답을 지켜요.
2. 컨트롤러를 `new`로 부르면 `@Valid`, JSON 변환, 예외 처리기가 실행되지 않아요.
3. 요청과 응답을 글자로 적어야 이름이 바뀐 것을 알아채고, 거절할 때는 서비스를 부르지 않았는지도 확인해야 해요.

**직접 바꿔 볼 과제**: 키를 65글자로 보내면 400이 나와요. 칸의 길이는 64예요. `@Size`를 지우고 진짜 DB까지 이어진 테스트로 보내면 무엇이 나올까요? 예상을 적고 확인해 보세요.

**면접 질문**: "컨트롤러 테스트에서 무엇을 검증하고 무엇을 검증하지 않습니까?" → [[TE_면접_질문#^iv-17|면접 질문 17]]

문제 풀기는 [[TE_연습문제#^ex-17|연습문제 17]].

**다음 장으로 넘어갈 기준**: 가지고 있는 컨트롤러 테스트에서 제품 클래스로 만든 요청이나 응답을 하나 골라 글자로 바꾸면 넘어가요.

### 출처

- [Spring Boot 4.1 앱 테스트](https://docs.spring.io/spring-boot/4.1/reference/testing/spring-boot-applications.html): `@WebMvcTest`가 켜는 것.
- [Spring Framework 7 MockMvc](https://docs.spring.io/spring-framework/reference/testing/mockmvc.html): `MockMvcTester`와 Kotlin 문법.
- 201을 재전송에도 유지하는 것, 오류 코드의 이름은 이 책의 실습 API가 정한 약속이에요.
- 직접 실행: `bike.ch17`. **증거의 수준**: 한 JVM, 가짜 서블릿, 서비스 대역.

---

## 18장. 성공 응답만 보면 권한 문제도 찾을 수 있을까? ^te-18

### 먼저 답부터

**아니요. 거절해야 할 요청을 보내 봐야 해요. 그리고 거절한 이유까지 맞아야 해요.**

![[te-18-1_네_환경의_판정.svg]]

- 권한 결함은 **되면 안 되는 것이 되는** 결함이라, 성공하는 요청으로는 보이지 않아요.
- 보안 필터를 끄고 통과한 테스트는 권한을 확인한 것이 아니에요.
- 403이라는 숫자만 같고 **이유가 다를** 수 있어요. 코드까지 봐요.

### 어떤 일이 있었나요

> A 지역 사용자가 주소의 `A`를 `B`로 바꿔 보냈더니 B 지역 자전거가 잡혔어요. 테스트는 40개였지만 모두 자기 지역에 요청해 201을 확인하는 것이었어요. 누군가 "보안 때문에 테스트가 자꾸 403이 난다"며 `addFilters = false`를 붙여 둔 것도 그때 발견했어요.

이 장을 마치면 인증 없음, 권한 없음, 허용을 나눠 확인하고, 테스트가 어느 문까지 지났는지 말할 수 있어요. 웹 조각([[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-17|17장]])을 알면 돼요.

### 지킬 약속: 누구인지 먼저, 그다음 권한

![[te-18-2_두_문.svg]]

| 항목 | 이 장의 내용 |
|---|---|
| 입력 | 토큰 없음, 모르는 토큰, A 지역의 U1이 A와 B에 요청 |
| 처음 상태 | B 지역의 B17은 `AVAILABLE`, 버전 7 |
| 일어나는 일 | 토큰으로 누구인지 알아내고, 주소의 지역과 견줘요 |
| 기대 결과 | 401, 401, A는 201, B는 403 |
| 있으면 안 되는 일 | B 지역의 상태가 응답에 드러나기, B17이 바뀌기, 자물쇠 명령 |

**401**은 "누구인지 모르겠어요", **403**은 "누구인지는 알지만 안 돼요"예요. 권한을 **입력 검사보다 먼저** 확인해야 해요. 남의 지역에 보낸 틀린 요청에 "그런 자전거는 없어요"라고 답하면, 있는 번호를 하나씩 알아낼 수 있어요.

### 진짜 필터를 지나게 해요

**코드: 토큰부터 규칙까지 진짜예요**

```java src=AccessTests#real
@Nested @WebMvcTest(ApprovalController.class) @Import(SecurityConfig.class)
class 진짜_필터 extends Base {
    @Test void 토큰이_없으면_401() { refused("A", null, 401, "LOGIN_REQUIRED"); }
    @Test void 모르는_토큰은_401() { refused("A", "test-X", 401, "LOGIN_REQUIRED"); }
    @Test void 다른_지역이면_403() { refused("B", "test-U1", 403, "WRONG_TENANT"); }
    @Test void 자기_지역이면_201() { allowed(ask("A", "test-U1")); }

    void refused(String tenant, String token, int status, String code) {
        assertThat(ask(tenant, token))
                .hasStatus(status).bodyJson().isStrictlyEqualTo(Json.code(code));
        verify(desk, never()).approve(any());  // 서비스까지 가지 않아요
    }
}
```

`@Import(SecurityConfig.class)`가 있어야 해요. 웹 조각은 컨트롤러와 필터는 스스로 찾지만, `@Configuration` 안의 `@Bean`으로 만든 **보안 규칙은 찾지 못해요.**

> [!quote]- 코드 원본: 보안 설정과 실습용 토큰
> ```java src=security/SecurityConfig#chain
> @Bean SecurityFilterChain api(HttpSecurity http) throws Exception {
>     return http
>             .addFilterBefore(new TokenFilter(), UsernamePasswordAuthenticationFilter.class)
>             .authorizeHttpRequests(r -> r
>                     // 오류 화면은 통과
>                     .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
>                     .requestMatchers("/tenants/{tenant}/**").access(SecurityConfig::sameTenant)
>                     .anyRequest().denyAll())
>             .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
>             .csrf(c -> c.disable())  // 쿠키가 아니라 헤더의 토큰으로 알아보니 꺼요
>             .exceptionHandling(e -> e
>                     .authenticationEntryPoint((q, a, x) -> JsonError.write(a, 401, "LOGIN_REQUIRED"))
>                     .accessDeniedHandler((q, a, x) -> JsonError.write(a, 403, "WRONG_TENANT")))
>             .build();
> }
> 
> /** 주소의 지역과 사용자의 지역이 같을 때만 들어와요. */
> private static AuthorizationDecision sameTenant(Supplier<? extends Authentication> who,
>                                                 RequestAuthorizationContext request) {
>     String needed = "TENANT_" + request.getVariables().get("tenant");
>     return new AuthorizationDecision(who.get().getAuthorities().stream()
>             .anyMatch(a -> a.getAuthority().equals(needed)));
> }
> ```
> ```java src=TokenFilter#token
> @Override protected void doFilterInternal(HttpServletRequest q, HttpServletResponse a,
>                                           FilterChain next) throws ServletException, IOException {
>     String header = q.getHeader("Authorization");
>     if (header != null && header.startsWith("Bearer test-")) {
>         String rider = header.substring("Bearer test-".length());
>         String tenant = TENANT_OF.get(rider);
>         if (tenant != null) login(rider, tenant);
>     }
>     next.doFilter(q, a);
> }
> private static void login(String rider, String tenant) {
>     var authorities = List.of(new SimpleGrantedAuthority("TENANT_" + tenant));
>     SecurityContextHolder.getContext().setAuthentication(
>             UsernamePasswordAuthenticationToken.authenticated(rider, null, authorities));
> }
> ```
> 실습용이라 토큰 `test-U1`을 그대로 이름으로 읽어요. 진짜 서비스는 서명을 확인하거나 발급한 곳에 물어봐요.

### 편한 방법마다 건너뛰는 문이 있어요

#### 실행 직전: "다른 지역이면 403" 테스트는 어느 환경에서 믿을 수 있을까요?

**코드: 필터를 끔**

```java src=AccessTests#off
@Nested @WebMvcTest(ApprovalController.class)
@AutoConfigureMockMvc(addFilters = false)
class 필터를_끔 extends Base {
    @Test void 다른_지역이면_403() {
        assertThat(mvc.post().uri("/tenants/B/approvals").principal(() -> "U1")
                .header("Idempotency-Key", "k1").contentType("application/json")
                .content(Json.B17)).hasStatus(403);
    }
}
```

**코드: 보안 설정을 빠뜨림**

```java src=AccessTests#noimport
@Nested @WebMvcTest(ApprovalController.class)  // SecurityConfig를 빠뜨렸어요
@WithMockUser(username = "U1", authorities = "TENANT_A")
class 설정을_안_가져옴 extends Base {
    @Test void 자기_지역이면_201() { allowed(ask("A", "test-U1")); }
    @Test void 다른_지역이면_403() { forbidden(ask("B", "test-U1")); }
}
```

**코드: 로그인한 셈 침**

```java src=AccessTests#mockuser
@Nested @WebMvcTest(ApprovalController.class) @Import(SecurityConfig.class)
@WithMockUser(username = "U1", authorities = "TENANT_A")  // 이미 로그인한 셈 쳐요
class 로그인한_셈_침 extends Base {
    @Test void 다른_지역이면_403() { forbidden(ask("B", null)); }
    @Test void 토큰이_없는데_201() { allowed(ask("A", null)); }
}
```

#### 실행 직후: 숫자가 맞아도 이유가 틀릴 수 있어요

| 환경 | 다른 지역 | 자기 지역 | 무슨 일이 있었나 |
|---|---|---|---|
| 진짜 필터 | 403 | 201 | 토큰을 읽고 규칙으로 판단했어요 |
| 필터를 끔 | **201** | 201 | 문이 하나도 없어요 |
| 보안 설정을 빠뜨림 | 403 | **403** | 우리 규칙 대신 Spring Boot의 기본 보안이 켜져, CSRF 확인에서 막혔어요 |
| 로그인한 셈 침 | 403 | 201 | 규칙은 진짜지만 **토큰 없이도** 통과해요 |

보안 설정을 빠뜨린 환경이 가장 위험해요. "다른 지역이면 403"만 있었다면 **초록색**이었을 거예요. 허용되는 요청의 201을 함께 확인했기 때문에 드러났어요.

**CSRF**는 로그인한 브라우저를 속여 몰래 요청을 보내게 하는 공격이에요. 브라우저가 쿠키를 **저절로** 붙이기 때문에 생겨요. 우리 API는 앱이 헤더에 토큰을 직접 넣어야 하므로 꺼 뒀어요. 쿠키로 로그인하는 화면이라면 켜 두고, 테스트에서 `with(csrf())`로 확인 값을 함께 보내요.

> [!quote]- 코드와 실행 기록 원본: AccessTests.java
> ```text out=backend/18-access
> ✕ 필터를_끔 > 다른_지역이면_403
>     AssertionFailedError: [HTTP status code] 
>     expected: 403
>      but was: 201
>     at AccessTests.java:57
> ✓ 로그인한_셈_침 > 다른_지역이면_403
> ✓ 로그인한_셈_침 > 토큰이_없는데_201
> ✓ 진짜_필터 > 토큰이_없으면_401
> ✓ 진짜_필터 > 다른_지역이면_403
> ✓ 진짜_필터 > 자기_지역이면_201
> ✓ 진짜_필터 > 모르는_토큰은_401
> ✕ 지역_규칙을_뺀_결함 > 다른_지역이면_403
>     AssertionFailedError: [HTTP status code] 
>     expected: 403
>      but was: 201
>     at AccessTests.java:31
> ✓ 지역_규칙을_뺀_결함 > 자기_지역이면_201
> ✓ 설정을_안_가져옴 > 다른_지역이면_403
> ✕ 설정을_안_가져옴 > 자기_지역이면_201
>     AssertionFailedError: [HTTP status code] 
>     expected: 201
>      but was: 403
>     at AccessTests.java:30
> 발견 11, 성공 8, 실패 3, 건너뜀 0
> 종료 코드 1
> ```
> 지역 규칙을 뺀 결함이에요. 로그인만 하면 누구나 들어가요.
> ```java src=AccessTests#weak
> @TestConfiguration static class LoginOnly {
>     @Bean SecurityFilterChain api(HttpSecurity http) throws Exception {
>         // 지역을 안 봐요
>         return http.authorizeHttpRequests(r -> r.anyRequest().authenticated())
>                 .csrf(c -> c.disable()).build();
>     }
> }
> @Nested @WebMvcTest(ApprovalController.class) @Import(LoginOnly.class)
> @WithMockUser(username = "U1", authorities = "TENANT_A")
> class 지역_규칙을_뺀_결함 extends Base {
>     @Test void 자기_지역이면_201() { allowed(ask("A", null)); }
>     @Test void 다른_지역이면_403() { forbidden(ask("B", null)); }
> }
> ```

### 거절한 뒤에 아무 일도 없었는지 봐요

![[te-18-3_거절_뒤에_볼_것.svg]]

응답이 403이어도 **처리한 다음에** 막았다면 자전거는 이미 바뀌었어요. 이번에는 진짜 MySQL까지 이어서 확인해요.

**코드: C05 · 다른 지역 요청**

```java src=RefusedLeavesNothingTest#c05
@Test void 다른_지역은_거절하고_아무것도_남기지_않는다() {
    var result = Ask.approval(mvc, "B", "test-U1");

    assertThat(result).hasStatus(403)
            // 이것 말고는 없어요
            .bodyText().isEqualTo("{\"code\":\"WRONG_TENANT\"}");
    assertThat(Seed.bike(jdbc, "B", "B17")).isEqualTo("AVAILABLE 7");
    assertThat(Seed.approvals(jdbc)).isZero();
    verifyNoInteractions(lock);  // 자물쇠 명령 없음
}
```

본문을 통째로 비교한 까닭은 **남의 정보가 섞여 나가지 않았는지** 보기 위해서예요. "코드가 `WRONG_TENANT`인가"만 물으면 옆에 자전거 상태가 함께 실려도 몰라요.

> [!quote]- 실행 기록 원본: RefusedLeavesNothingTest
> ```text out=backend/18-nothing
> ✓ 다른_지역은_거절하고_아무것도_남기지_않는다
> 발견 1, 성공 1, 실패 0, 건너뜀 0
> 종료 코드 0
> ```

### 테스트를 시험해요: 규칙을 빼 봐요

지역 규칙을 `anyRequest().authenticated()`로 바꿔요. "다른 지역이면 403"이 `expected: 403 but was: 201`로 실패해야 해요. 그대로 초록색이면 테스트가 다른 문에서 막히고 있는 거예요. 응답 코드가 `WRONG_TENANT`인지 봐요.

### 무엇을 고를까요

| 방법 | 확인하는 것 | 쓰는 자리 |
|---|---|---|
| 진짜 토큰을 헤더에 | 토큰 읽기와 규칙 | 로그인 방식마다 한 묶음 |
| `@WithMockUser`, `with(user(…))` | 규칙만 | 권한의 종류가 많아 표로 늘릴 때 |
| `addFilters = false` | 둘 다 아니에요 | 쓰지 않는 편이 나아요. 권한과 상관없는 JSON만 볼 때라도 오해를 남겨요 |
| 전체 앱 + DB | 거절 뒤의 데이터 | 중요한 거절마다 한 번 |

권한의 경우의 수는 **결정표**([[TE-2부_입력과_정답을_설계하는_방법#^te-05|05장]])로 뽑아요. 사용자의 지역, 요청한 지역, 토큰이 있는지를 줄로 세우면 빠뜨린 칸이 보여요.

> [!note]- 실험 카드: 다른 지역의 자전거를 잡는 요청
> | 항목 | 내용 |
> |---|---|
> | 지킬 약속 | 자기 지역에서만 대여해요 |
> | 잘못될 경우 | 주소의 지역만 바꿔 남의 지역 자전거를 잡아요 |
> | 실행 범위 | 웹 조각의 진짜 필터, 전체 앱과 MySQL |
> | 준비와 행동 | A 지역의 U1이 B 지역 B17을 요청해요 |
> | 기대값의 출처 | 사용자는 A 지역에서만 대여한다는 약속 |
> | 오류 신호 | `expected: 403 but was: 201` |
> | 놓칠 수 있는 위험 | 만료된 토큰, 지역이 바뀐 사용자, 관리자 화면의 다른 길 |
> | 다음 확인 | 실제 포트에서도 같은 답인지 [[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-19|19장]] |

### 스스로 확인하기

**핵심 세 문장**

1. 권한 결함은 거절돼야 할 요청을 실제로 보내야 보이고, 허용되는 요청도 함께 봐야 엉뚱한 이유의 403을 가려내요.
2. 필터를 끄거나 로그인한 셈 치면 건너뛴 문이 생기므로, 무엇을 확인하지 않았는지 적어요.
3. 거절 뒤에는 응답에 남의 정보가 없고, 데이터와 외부 명령도 그대로인지 확인해요.

**직접 바꿔 볼 과제**: B 지역에 **없는** 자전거 번호로 요청하면 어떤 답이 나와야 하나요? 404가 나온다면 무엇이 새어 나간 것인가요?

**면접 질문**: "인가 로직은 어떻게 테스트합니까?" → [[TE_면접_질문#^iv-18|면접 질문 18]]

문제 풀기는 [[TE_연습문제#^ex-18|연습문제 18]].

**다음 장으로 넘어갈 기준**: 가지고 있는 API 하나에 401, 403, 성공을 나란히 적고, 거절 뒤 데이터까지 확인하는 테스트를 하나 쓰면 넘어가요.

### 출처

- [Spring Boot 4.1 테스트 방법](https://docs.spring.io/spring-boot/4.1/how-to/testing.html): `@WebMvcTest`가 `@Configuration`의 `SecurityFilterChain`을 찾지 못하니 `@Import`하라는 설명, `@WithMockUser` 예시.
- [Spring Security CSRF](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html): 기본으로 켜지는 보호와 끄는 기준.
- 직접 실행: `bike.ch18`. **증거의 수준**: 가짜 서블릿, 실제 MySQL. 토큰은 실습용이에요.

---

## 19장. MockMvc가 통과해도 실제 HTTP에서 실패할까? ^te-19

### 먼저 답부터

**실패해요. 톰캣과 오류 화면은 MockMvc가 지나지 않는 길에 있어요.**

![[te-19-1_두_길.svg]]

- 실습 앱에서도 하나가 나왔어요. 서버 오류가 실제로는 **500이 아니라 401**로 나갔어요.
- 입력의 종류는 MockMvc로 많이 확인하고, 실제 포트는 **이어지는 자리**에 몇 개만 써요.
- 실제 포트에서는 테스트가 데이터를 되돌려 주지 못해요. 직접 치워요.

### 어떤 일이 있었나요

> DB가 잠깐 끊긴 날, 앱 사용자들이 모두 로그아웃됐어요. 서버 로그에는 500에 해당하는 예외가 있는데, 앱이 받은 것은 **401**이었어요. 앱은 401을 받으면 토큰을 지우게 되어 있었어요. MockMvc 테스트는 "예외가 나면 500"을 확인하고 있었고, 그날도 초록색이었어요.

이 이야기의 앞부분은 꾸민 것이지만 **결함은 이 책의 실습 앱에 실제로 있던 것**이에요. 똑같은 테스트를 실제 포트에 돌리다 발견했어요. 실행 범위([[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-16|16장]])와 보안 규칙([[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-18|18장]])을 알면 돼요.

### 지킬 약속: 어느 길로 보내도 같은 답

| 항목 | 이 장의 내용 |
|---|---|
| 입력 | 다른 지역 요청, 안에서 예외가 나는 요청, 키가 10,000글자인 요청 |
| 처음 상태 | 같은 앱, 같은 대역 |
| 일어나는 일 | 셋을 MockMvc와 실제 포트로 보내요 |
| 기대 결과 | 403, 500, 400 |
| 있으면 안 되는 일 | 길에 따라 답이 달라지기 |

### 같은 테스트를 두 길로 돌려요

#### 실행 직전: 셋 중 무엇이 달라질까요?

`RestTestClient`는 똑같은 테스트로 MockMvc에도, 실제 포트에도 요청을 보낼 수 있는 도구예요. 테스트를 부모 클래스에 한 번만 쓰고, 환경만 바꿔 물려받아요.

**코드: 요청 셋**

```java src=TwoWaysTests#same
static abstract class SameRequests {
    @Autowired RestTestClient client;  // 두 환경이 같은 클라이언트를 써요
    @MockitoBean ApprovalDesk desk;

    @Test void 다른_지역이면_403() { assertEquals(403, send("B", "k1")); }

    @Test void 긴_키는_400() { assertEquals(400, send("A", "k".repeat(10_000))); }

    @Test void 예상_못한_예외는_500() {
        when(desk.approve(any())).thenThrow(new IllegalStateException("DB 끊김"));
        assertEquals(500, send("A", "k1"));
    }
```

**코드: 두 환경**

```java src=TwoWaysTests#two
@Nested @SpringBootTest @AutoConfigureMockMvc @AutoConfigureRestTestClient
@Import(MySqlConfig.class)
class 가짜_서블릿 extends SameRequests {}

@Nested @SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient @Import(MySqlConfig.class)
class 실제_포트 extends SameRequests {}
```

#### 실행 직후: 옛 설정의 실제 포트에서만 500이 401이 됐어요

![[te-19-2_같은_요청_다른_답.svg]]

긴 키는 상태가 같아도 **본문이 달라요.** 톰캣이 헤더를 읽다가 먼저 거절해서 우리 코드까지 오지 않았고, 약속한 JSON 대신 HTML이 나갔어요. 앱은 400을 받았을 때 본문이 JSON이 아닐 수도 있다고 생각해야 해요.

> [!quote]- 실행 기록 원본: TwoWaysTests
> ```text out=backend/19-two
>   받은 것: 400 {"code":"INVALID_INPUT"}
> ✓ 가짜_서블릿 > 긴_키는_400
>   받은 것: 403 {"code":"WRONG_TENANT"}
> ✓ 가짜_서블릿 > 다른_지역이면_403
>   받은 것: 500 jakarta.servlet.ServletException: Request processing failed: java.lang.IllegalStateExcep
> ✓ 가짜_서블릿 > 예상_못한_예외는_500
>   받은 것: 400 <!doctype html><html lang="en"><head><title>HTTP Status 400 – Bad Request</title><style 
> ✓ 실제_포트 > 긴_키는_400
>   받은 것: 403 {"code":"WRONG_TENANT"}
> ✓ 실제_포트 > 다른_지역이면_403
>   받은 것: 500 {"timestamp":…,"status":500,"error":"Internal Server Error","path":"/tenants/A/approvals
> ✓ 실제_포트 > 예상_못한_예외는_500
>   받은 것: 400 <!doctype html><html lang="en"><head><title>HTTP Status 400 – Bad Request</title><style 
> ✓ 실제_포트_옛_설정 > 긴_키는_400
>   받은 것: 403 {"code":"WRONG_TENANT"}
> ✓ 실제_포트_옛_설정 > 다른_지역이면_403
>   받은 것: 401 {"code":"LOGIN_REQUIRED"}
> ✕ 실제_포트_옛_설정 > 예상_못한_예외는_500
>     AssertionFailedError: expected: <500> but was: <401>
>     at TwoWaysTests.java:33
>   받은 것: 400 {"code":"INVALID_INPUT"}
> ✓ 가짜_서블릿_옛_설정 > 긴_키는_400
>   받은 것: 403 {"code":"WRONG_TENANT"}
> ✓ 가짜_서블릿_옛_설정 > 다른_지역이면_403
>   받은 것: 500 jakarta.servlet.ServletException: Request processing failed: java.lang.IllegalStateExcep
> ✓ 가짜_서블릿_옛_설정 > 예상_못한_예외는_500
> 발견 12, 성공 11, 실패 1, 건너뜀 0
> 종료 코드 1
> ```
> `MockMvc.perform`으로 부르면 처리하지 못한 예외는 응답이 아니라 **예외로** 튀어나와요. `RestTestClient`는 그것을 500으로 바꿔 보여준 거예요.
> ```java src=PerformThrowsTest#throws
> @Test void 처리하지_못한_예외가_그대로_튀어나온다() {
>     when(desk.approve(any())).thenThrow(new IllegalStateException("DB 끊김"));
>     var request = post("/tenants/A/approvals").header("Authorization", "Bearer test-U1")
>             .header("Idempotency-Key", "k1").contentType("application/json").content(Json.B17);
> 
>     // 500이 아니에요
>     assertThrows(ServletException.class, () -> mvc.perform(request));
> }
> ```

### 500이 401이 된 길

![[te-19-3_500이_401이_되는_길.svg]]

컨트롤러에서 처리하지 못한 예외가 나오면 톰캣은 요청을 `/error`로 **한 번 더** 보내 오류 화면을 만들게 해요. 이 두 번째 여행에도 보안 규칙이 적용돼요. 그런데 토큰을 읽는 필터는 요청마다 한 번만 돌아서 이번에는 쉬었고, 규칙은 "누구인지 모르는 사람"으로 보고 401로 막았어요.

**코드: 고친 한 줄**

```java
.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()     // 오류 화면은 막지 않아요
```

**정확히 말하면** 이 앱의 토큰 필터는 직접 만든 것이라, 알아낸 사용자를 요청에 저장해 두지 않았어요. Spring Security가 주는 토큰 필터는 저장해서 오류 화면까지 가져가지만, 규칙이 `/error`를 허용하지 않으면 그때도 막혀요. 그래서 문서도 오류 화면을 허용하라고 적어요.

MockMvc에는 오류 화면으로 다시 보내는 일이 없어요. 이 결함은 `@ExceptionHandler(Exception.class)`로 모든 예외를 처리하면 덜 보이지만, 필터에서 난 예외는 여전히 이 길로 가요.

### 실제 포트에서는 누가 되돌리나요

![[te-19-4_누가_되돌리나.svg]]

테스트에 `@Transactional`을 붙이면 끝날 때 되돌려 줘요. 그런데 되돌리는 것은 **테스트의 트랜잭션**뿐이에요. 실제 포트에서는 서버가 다른 스레드에서 자기 트랜잭션을 열고 커밋해요.

```text out=backend/19-who
  가짜_서블릿: 끝난 뒤 승인 0건
✓ 가짜_서블릿 > 승인을_한_번_요청한다
  실제_포트: 끝난 뒤 승인 1건
✓ 실제_포트 > 승인을_한_번_요청한다
발견 2, 성공 2, 실패 0, 건너뜀 0
```

> [!quote]- 코드 원본: 끝난 뒤에 남은 것을 세는 테스트
> ```java src=WhoRollsBackTests#tx
> @Test @Transactional void 승인을_한_번_요청한다() {
>     Ask.approval(client, "A", "k1").expectStatus().isCreated();
> }
> @AfterTransaction void 끝난_뒤에_남은_것() {
>     String where = getClass().getSimpleName();
>     System.out.println("  " + where + ": 끝난 뒤 승인 " + Seed.approvals(jdbc) + "건");
>     Seed.reset(jdbc);
> }
> ```

### 실제 포트의 테스트는 처음부터 끝까지 한 줄기로

**코드: C01 · 승인 하나가 끝까지 이어지는지**

```java src=RealHttpTest#c01
@BeforeEach void seed() { Seed.reset(jdbc); }  // 치우는 일은 테스트의 책임이에요

@Test void 승인하면_자전거_한_대만_잡히고_명령이_한_번_나간다() {
    String body = Ask.approval(client, "A", "k1").expectStatus().isCreated()
            .expectBody(String.class).returnResult().getResponseBody();

    String id = jdbc.sql("SELECT approval_id FROM approval")
            .query(String.class).single();  // 한 건이 아니면 여기서 실패해요
    assertEquals(Json.held(id), body);  // 저장된 번호를 응답했어요
    assertEquals("HELD 8", Seed.bike(jdbc, "A", "B17"));
    assertEquals("AVAILABLE 7", Seed.bike(jdbc, "A", "B18"));
    assertEquals("AVAILABLE 7", Seed.bike(jdbc, "B", "B17"));
    verify(lock).send(id, "B17");
}
```

응답만 믿지 않고 **다른 연결로** DB를 읽어 확인해요. 응답의 승인 번호가 저장된 번호와 같은지, 요청하지 않은 자전거 두 대가 그대로인지, 자물쇠 명령이 한 번 나갔는지를 봐요. 이런 테스트는 중요한 흐름마다 하나면 충분해요. 입력의 종류는 [[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-17|17장]]에서 이미 확인했어요.

데이터를 치우는 자리는 **끝이 아니라 시작**(`@BeforeEach`)이에요. 테스트가 중간에 죽으면 끝에 둔 정리는 실행되지 않아요.

> [!quote]- 실행 기록 원본: RealHttpTest
> ```text out=backend/19-real
> ✓ 승인하면_자전거_한_대만_잡히고_명령이_한_번_나간다
> 발견 1, 성공 1, 실패 0, 건너뜀 0
> 종료 코드 0
> ```

### 테스트를 시험해요: 고친 줄을 되돌려요

`DispatcherType.ERROR` 줄을 지우고 두 환경을 다시 돌려요. 실제 포트에서만 `expected: <500> but was: <401>`이 나와야 해요. 둘 다 통과하면 예외가 처리기에서 끝나 오류 화면까지 가지 않은 거예요.

`Connection refused`는 결함이 아니라 준비 문제예요. 서버가 켜졌는지, 고정된 포트를 쓰고 있지 않은지 봐요([[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-09|09장]]).

### 무엇을 고를까요

| 확인할 것 | MockMvc | 실제 포트 |
|---|---|---|
| 입력의 종류, 오류 코드 | **여기서** 많이 | 하나만 |
| 처리하지 못한 예외의 응답 | 볼 수 없어요 | **여기서** |
| 헤더 크기, 압축, 연결 끊김 | 볼 수 없어요 | **여기서** |
| 커밋된 결과, 커밋 뒤의 명령 | 되돌리는 테스트에서는 안 보여요([[TE-6부_저장소와_트랜잭션_테스트#^te-21\|21장]]) | **여기서** |
| 데이터 정리 | `@Transactional`로 되돌림 | 시작할 때 직접 |

실제 포트의 테스트도 끝은 아니에요. 앞단의 프록시, 인증서, 진짜 장치는 아직 없어요.

> [!note]- 실험 카드: 서버 오류가 로그인 오류로 바뀌는 응답
> | 항목 | 내용 |
> |---|---|
> | 지킬 약속 | 서버 안의 오류는 500이에요 |
> | 잘못될 경우 | 앱이 401을 받고 로그아웃시켜요 |
> | 실행 범위 | 전체 앱. MockMvc와 실제 포트 |
> | 준비와 행동 | 서비스 대역이 예외를 던지게 하고 같은 요청을 두 길로 보내요 |
> | 기대값의 출처 | 401은 누구인지 모를 때만 쓴다는 약속 |
> | 오류 신호 | 실제 포트에서만 `expected: <500> but was: <401>` |
> | 놓칠 수 있는 위험 | 프록시가 바꾸는 상태, 응답을 쓰다가 끊긴 연결 |
> | 다음 확인 | 우리가 부르는 쪽일 때의 오류 [[TE-7부_외부_API와_메시지_계약#^te-24|24장]] |

### 스스로 확인하기

**핵심 세 문장**

1. MockMvc는 톰캣과 오류 화면을 지나지 않아서, 그 길에서 바뀌는 상태와 본문을 보여주지 못해요.
2. 실제 포트의 테스트는 서버가 따로 커밋하므로, 데이터를 시작할 때 직접 정리해야 해요.
3. 입력의 종류는 MockMvc로 많이, 이어지는 흐름은 실제 포트로 하나씩 확인해요.

**직접 바꿔 볼 과제**: 보안 필터 안에서 예외를 던지게 바꿔 보세요. `@ExceptionHandler`가 있어도 실제 포트의 답은 무엇인가요?

**면접 질문**: "MockMvc 테스트가 모두 통과했는데 운영에서 응답이 다르다면 어디를 의심합니까?" → [[TE_면접_질문#^iv-19|면접 질문 19]]

문제 풀기는 [[TE_연습문제#^ex-19|연습문제 19]].

**다음 장으로 넘어갈 기준**: 가지고 있는 앱에서 서비스가 예외를 던지게 하고, 실제 포트로 받은 상태와 본문을 적어 보면 넘어가요.

### 출처

- [Spring Boot 4.1 앱 테스트](https://docs.spring.io/spring-boot/4.1/reference/testing/spring-boot-applications.html): 오류 화면은 MockMvc로 직접 시험할 수 없음, `RANDOM_PORT`에서는 서버의 트랜잭션이 되돌려지지 않음.
- [Spring Security 요청 인가](https://docs.spring.io/spring-security/reference/servlet/authorization/authorize-http-requests.html): 오류와 전달(dispatch)에도 규칙이 적용된다는 설명과 `dispatcherTypeMatchers`.
- 직접 실행: `bike.ch19`. **증거의 수준**: 실제 포트의 HTTP, 실제 MySQL. 프록시와 다른 서비스는 없어요.

---
