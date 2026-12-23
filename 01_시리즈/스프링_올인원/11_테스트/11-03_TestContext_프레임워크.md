---
id: "11-03"
title: "Spring TestContext 프레임워크와 컨텍스트 캐싱"
part: "11 테스트"
track: "테스트"
type: chapter
level: 심화
status: 완료
animation: 완료
star: false
verified: 2026-12-23
versions: "Spring Framework 7.1 · Spring Boot 4.2 (예제는 Boot 4.2.1 · Framework 7.1.1 · JUnit 6.1.3 · JDK 21에서 실행 확인)"
tags: [spring, spring/test]
---

# 11-03. Spring TestContext 프레임워크와 컨텍스트 캐싱 🎬

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 테스트가 왜 이렇게 느려졌고, 어떻게 빨라질까?
>
> 이 장을 마치면,
> - 컨텍스트가 **재사용되는 조건**을 정확히 말할 수 있어요
> - 캐시를 깨는 코드를 한눈에 찾아낼 수 있어요
> - `@DirtiesContext`가 왜 비싼지, 무엇으로 바꿀지 알아요
> - 7.0에서 생긴 **일시정지**가 무엇을 막아 주는지 설명할 수 있어요
>
> ⏱ 30분 · 난이도 🔴 심화 · 선수 지식: [[11-02_JUnit_AssertJ_Mockito|11-02 JUnit·AssertJ·Mockito]], [[02-03_BeanFactory와_ApplicationContext|02-03 ApplicationContext]] · 📌 기준 Spring Framework 7.1 (확인 2026-12-23)

> **한 줄 요약**: 스프링 테스트의 느림은 대부분 **컨텍스트를 띄우는 시간**이에요. 스프링은 설정이 똑같은 테스트끼리 컨텍스트를 돌려써요. 설정이 한 글자라도 다르면 새로 띄워요. 그러니 빠른 테스트의 비결은 **설정의 가짓수를 줄이는 것**이에요.

🗺 **지금 어디쯤?** `테스트` › `11 테스트` › **TestContext와 캐싱** — `@SpringBootTest`를 배우기 전에, 그 밑에서 컨텍스트를 관리하는 층부터 봐요. 이걸 알면 뒤의 장들이 왜 그렇게 권하는지 이해돼요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **TestContext 프레임워크** | 테스트에 스프링 컨텍스트를 대 주는 스프링의 테스트 기반 |
| **`SpringExtension`** | JUnit과 스프링을 잇는 다리. `@SpringBootTest` 안에 들어 있어요 |
| **캐시 열쇠(key)** | "이 설정이면 이 컨텍스트"를 가리는 값 묶음 |
| **`@DirtiesContext`** | "이 컨텍스트는 더러워졌으니 버려 줘"라는 표시 |
| **일시정지(pause)** | 지금 안 쓰는 컨텍스트의 스케줄러와 리스너를 멈춰 두기 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ 통합 테스트 클래스가 100개예요. 컨텍스트를 띄우는 데 5초가 걸려요.

- 클래스마다 새로 띄우면 **500초**, 확인할 일은 1초도 안 걸리는데 8분을 기다려요
- 직접 `static` 변수에 담아 돌려쓰면, 설정이 다른 테스트가 **남의 컨텍스트**를 쓰는 사고가 나요

**해결 아이디어**: 설정이 정말로 같은지 스프링이 비교해서, **같을 때만** 돌려쓴다.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> **교육용 카페 세트장**을 빌려 쓰는 연습이에요. 세트장을 짓는 데 반나절이 걸려요.
>
> - 주문서에 "기본 세트"라고 적은 팀은 **지어 둔 것을 이어서** 써요
> - "기본 세트에 **가짜 카드 단말기**"라고 적으면 세트장을 하나 더 지어요
> - 쓰고 나서 "벽을 부쉈어요"(`@DirtiesContext`)라고 하면 **헐고 다시** 지어요
> - 안 쓰는 세트장은 불과 음악을 꺼 둬요(일시정지)
>
> **비유와 실제가 다른 점**: 사람이라면 "의자 색만 다르니 그냥 씁시다" 하겠지만, 스프링은 주문서의 **글자가 다르면** 무조건 새로 지어요. 실제로 결과가 같은지는 따지지 않아요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 재사용되는 장면

![[11-03-context-cache.svg]]

1. **① OrderTest** — 캐시가 비어 있어 새로 띄우고 넣어 둬요.
2. **② MenuTest** — 설정이 같아서 바로 써요.
3. **③ PayTest** — `@MockitoBean`이 있어 열쇠가 달라요. 1번을 멈추고 2번을 새로 띄워요.
4. **④ StockTest** — 기본 설정으로 돌아왔으니 멈춰 둔 1번을 깨워 써요.
5. **⑤ 끝** — JVM이 끝날 때 모두 닫아요.

### 4.2 열쇠는 무엇으로 만들어지나

아래가 **모두** 같아야 같은 컨텍스트예요.

| 열쇠의 재료 | 달라지는 예 |
|---|---|
| 설정 클래스 | `classes = …`, 클래스 안의 `@TestConfiguration`, `@Import` |
| 프로파일 | `@ActiveProfiles("test")` |
| 프로퍼티 | `@SpringBootTest(properties = …)`, `@TestPropertySource` |
| 맞춤 장치(customizer) | `@MockitoBean`, `@DynamicPropertySource`, `webEnvironment`, 슬라이스 애노테이션 |
| 컨텍스트 로더, 초기화 클래스, 부모 | 거의 건드릴 일 없음 |

테스트 **클래스 이름**은 재료가 아니에요. 그래서 여러 클래스가 나눠 쓸 수 있어요.

### 4.3 캐시의 규칙

- 캐시는 **JVM 하나 안에서만** 살아요. 빌드 도구가 테스트를 여러 JVM으로 나누면 캐시도 나뉘어요.
- 최대 **32개**까지 담고, 넘치면 가장 오래 안 쓴 것을 닫아요(`spring.test.context.cache.maxSize`).
- 7.0부터 다른 컨텍스트로 넘어갈 때 **안 쓰는 것을 일시정지**해요(`spring.test.context.cache.pause`).

---

## 5. 🟡 코드로 보기

### 5.1 무엇이 캐시를 깨나 (실행 확인)

컨텍스트가 뜰 때마다 번호를 붙여 봤어요. 위에서부터 차례로 실행했어요.

| 테스트 클래스의 설정 | 쓴 컨텍스트 |
|---|---|
| `@SpringBootTest` | #1 새로 |
| `@SpringBootTest` | #1 |
| `+ @MockitoBean Pay pay` | **#2 새로** |
| `+ @MockitoBean Pay pay` (똑같음) | #2 |
| `+ @MockitoBean Pay payment` (**필드 이름만 다름**) | **#3 새로** |
| `+ @MockitoBean Mail mail` | **#4 새로** |
| `+ @MockitoBean` 둘 다 | **#5 새로** |
| `+ properties = "a=1"` | **#6 새로** |
| `+ @ActiveProfiles("test")` | **#7 새로** |
| `@SpringBootTest` | #1 |
| `+ 내부 @TestConfiguration` (빈 클래스인데도) | **새로** |
| `+ @DynamicPropertySource` | **새로** |

다섯 번째 줄이 가장 뜻밖이에요. 하는 일은 같은데 **필드 이름이 달라서** 새로 떴어요. 이름이 빈을 고르는 단서로 쓰이기 때문이에요.

`@TestPropertySource(properties = "x=1")`과 `@SpringBootTest(properties = "x=1")`도 값이 같은데 서로 다른 컨텍스트를 만들었어요.

### 5.2 가짓수를 줄이는 방법 (실행 확인)

목을 클래스마다 따로 적지 말고 **팀 공용 애노테이션** 하나로 모아요.

```java
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@SpringBootTest
@MockitoBean(types = {PaymentClient.class, MailClient.class})     // 밖으로 나가는 것만
public @interface IntegrationTest {}

@IntegrationTest class OrderFlowTest  { @Autowired PaymentClient payment; … }
@IntegrationTest class RefundFlowTest { @Autowired MailClient mail; … }
```

두 클래스는 쓰는 목이 달라도 **같은 컨텍스트**를 썼어요. `@Nested` 클래스도 바깥 클래스의 컨텍스트를 이어 써요.

### 5.3 `@DirtiesContext`의 값 (실행 확인)

```text
@DirtiesContext 클래스   → #1을 쓰고 닫음
다음 기본 클래스         → #8 새로
AFTER_EACH_TEST_METHOD, 메서드 3개 → #8, #11, #12  (메서드마다 새로)
```

버리는 비용은 **다음 사람**이 내요. 그 테스트 하나만 보면 느려 보이지 않아서 찾기 어려워요.

### 5.4 캐시가 얼마나 맞았는지 보기 (실행 확인)

```properties
logging.level.org.springframework.test.context.cache=debug
```

```text
Spring test ApplicationContext cache statistics:
[DefaultContextCache… size = 9, maxSize = 32, …, hitCount = 230, missCount = 12, failureCount = 0]
```

**`missCount`가 컨텍스트를 새로 띄운 횟수**예요. 이 숫자를 줄이는 게 목표예요. `hitCount`는 테스트 한 번에도 여러 번 늘어나서 크기에 큰 뜻은 없어요.

> [!example] 🧪 직접 해보기
> 1. 내 프로젝트에 위 로그를 켜고 전체 테스트를 돌려 마지막 `missCount`를 적어 두세요.
> 2. `@DirtiesContext`를 검색해 보세요. 왜 붙였는지 아는 사람이 있나요?
> 3. `-Dspring.test.context.cache.maxSize=1`로 돌려 보세요. 얼마나 느려지나요?

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "테스트 클래스를 합치면 빨라진다"
> ✅ 설정이 같다면 클래스가 100개여도 한 번만 떠요. 합칠 것은 클래스가 아니라 **설정**이에요.

> [!failure] ❌ 오해 2: "`@DirtiesContext`를 붙이면 DB도 깨끗해진다"
> ✅ 컨텍스트를 버릴 뿐이에요. 내장 DB는 컨텍스트와 함께 사라지지만 **PostgreSQL의 데이터는 그대로** 남아요. DB 정리는 롤백이나 비우기로 해요([[11-07_데이터_계층_테스트|11-07]]).

> [!failure] ❌ 오해 3: "컨텍스트를 돌려쓰면 테스트끼리 섞인다"
> ✅ 상태가 없는 빈이라면 안전해요. `@MockitoBean`의 목은 테스트마다 **자동으로 초기화**돼요([[11-05_테스트_대역_MockitoBean|11-05]]). 문제가 되는 건 필드에 값을 쌓는 빈과 캐시예요. 그건 테스트 문제이기 전에 운영에서도 위험한 코드예요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 테스트가 늘수록 느려지다가 메모리까지 모자란다
> **증상**: CI에서 `OutOfMemoryError`나 `too many connections`가 나요.
> **원인**: 설정이 제각각이라 컨텍스트가 32개까지 쌓였어요. 저마다 커넥션 풀을 10개씩 들고 있어요.
> **해결**: `missCount`부터 줄여요. 급하면 `maxSize`를 낮추고 테스트 프로파일의 풀 크기를 줄여요.

> [!warning] ⚠️ 함정 2: 안 쓰는 컨텍스트가 메시지를 가로챈다
> **증상**: 카프카 리스너 테스트가 가끔 실패해요. 메시지를 **다른 컨텍스트의 리스너**가 먼저 받아 갔어요.
> **원인**: 6.x까지는 캐시에 들어간 컨텍스트가 뒤에서 계속 돌았어요.
> **해결**: 7.0부터는 기본으로 일시정지돼요. 직접 만든 `SmartLifecycle`이 멈추면 안 되는 것이라면 `isPauseable()`에서 `false`를 돌려줘요.

> [!warning] ⚠️ 함정 3: 포크 설정 때문에 캐시가 무용지물
> **증상**: `missCount`는 1인데 전체는 느려요.
> **원인**: 빌드에서 클래스마다 새 JVM을 띄워요(Surefire의 `reuseForks=false`, Gradle의 `forkEvery = 1`).
> **해결**: 특별한 이유가 없으면 끄고, JVM을 돌려쓰게 해요.

> [!warning] ⚠️ 함정 4: 7.0으로 올린 뒤 `@Nested` 테스트의 리스너가 이상하다
> **증상**: 직접 만든 `TestExecutionListener`가 엉뚱한 클래스를 받아요.
> **원인**: 7.0부터 `SpringExtension`이 **테스트 메서드 범위**의 컨텍스트를 써요.
> **해결**: 리스너에서 `getTestClass()` 대신 `getTestInstance().getClass()`를 봐요. 당장 고치기 어려우면 맨 바깥 클래스에 `@SpringExtensionConfig(useTestClassScopedExtensionContext = true)`를 붙여 예전 방식으로 돌려요.

**베스트 프랙티스 정리**
- 통합 테스트용 공용 애노테이션을 **하나**, 많아야 둘만 둬요.
- 공용이 안 되는 프로퍼티는 `application-test.yml`로 옮겨요. 클래스마다 `properties = …`를 적지 않아요.
- `@DirtiesContext`를 쓰고 싶어지면 "무엇이 더러워졌나"를 먼저 찾아 그것만 되돌려요.
- `missCount`를 CI 로그에 남겨 늘어나는 순간을 알아채요.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 열쇠를 비교하는 코드 (펼치기)
> 열쇠는 `MergedContextConfiguration` 객체이고, `equals`가 다음을 차례로 비교해요.
> ```java
> locations, classes, contextInitializerClasses, activeProfiles,
> propertySourceDescriptors, propertySourceProperties,
> contextCustomizers, parent, contextLoader(클래스 이름)
> ```
> `@MockitoBean`은 `contextCustomizers`에 들어가요. 그 안의 비교가 5.1의 뜻밖의 결과를 만들어요.
> ```java
> // BeanOverrideHandler.equals
> if (this.beanName != null) return true;                                    // 이름으로 지정했으면 여기서 끝
> return Objects.equals(fieldOrParameterName(), that.fieldOrParameterName())  // 아니면 필드 이름까지 비교
>         && this.qualifierAnnotations.equals(that.qualifierAnnotations);
> ```
> 그래서 `@MockitoBean(name = "pay")`처럼 빈 이름을 적으면 필드 이름이 달라도 같은 컨텍스트를 써요. 실행해서 확인했어요.
>
> 📁 `org/springframework/test/context/MergedContextConfiguration.java`, `bean/override/BeanOverrideHandler.java`

> [!info]- 🔬 실행으로 확인 2 — 일시정지 세 가지 (펼치기)
> 시작과 멈춤을 출력하는 `SmartLifecycle` 빈으로 기본 → 기본 → 목 → 기본 순서를 돌렸어요.
>
> | `spring.test.context.cache.pause` | 관찰한 동작 |
> |---|---|
> | (기본) `on_context_switch` | 다른 컨텍스트로 **넘어갈 때만** #1을 멈추고, 돌아오면 다시 시작 |
> | `always` | 같은 컨텍스트를 이어 쓰는 두 클래스 사이에도 멈췄다 시작 |
> | `never` | 끝까지 둘 다 실행 |
>
> 7.0이 처음 나왔을 때는 늘 멈추는 방식이었고, 7.0.3에서 "바뀔 때만"으로 다듬어졌어요. 멈췄다 켜는 데도 시간이 들기 때문이에요.
>
> 📁 `org/springframework/test/context/cache/ContextCache.java`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | Framework 2.5 | TestContext 프레임워크, 컨텍스트 캐시 | 오늘까지 이어지는 구조 |
> | 4.3 | 최대 32개, LRU로 내보내기 | 메모리 보호 |
> | 5.0 | JUnit Jupiter용 `SpringExtension` | `@RunWith` 없이 |
> | **7.0** | 안 쓰는 컨텍스트 일시정지, 테스트 메서드 범위, **JUnit 4 지원 deprecated** | `SpringRunner`는 `SpringExtension`으로 |
> | 7.0.3 | 바뀔 때만 일시정지 | 불필요한 재시작 제거 |
> | **7.1** | 기본 설정 클래스를 상위 클래스와 바깥 클래스에서도 찾음 | 예전에 무시되던 내부 설정이 **적용될 수 있어** 결과가 달라질 수 있음 |

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 느림의 정체는 컨텍스트를 **새로 띄운 횟수**(`missCount`).
> - 열쇠: 설정 클래스 + 프로파일 + 프로퍼티 + 목과 맞춤 장치.
> - `@MockitoBean`은 조합마다 하나씩. 공용 애노테이션으로 모아요.
> - `@DirtiesContext`의 값은 다음 테스트가 치러요.
> - 7.0부터 안 쓰는 컨텍스트는 잠들어요.
> - 🔑 **한 문장 암기**: "**설정이 같으면 한 번, 한 글자라도 다르면 또 한 번.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[02-03_BeanFactory와_ApplicationContext|02-03 ApplicationContext]], [[11-02_JUnit_AssertJ_Mockito|11-02 JUnit]]
- 이 장을 기반으로 하는 개념: [[11-04_SpringBootTest와_슬라이스_테스트|11-04 슬라이스 테스트]], [[11-05_테스트_대역_MockitoBean|11-05 @MockitoBean]], [[11-11_빠르고_안정적인_테스트|11-11 빠른 테스트]]

---

## 11. 🏋️ 연습 문제

**문제 1. (예측하기)** 컨텍스트는 몇 번 뜰까요?

```java
@SpringBootTest class A { }
@SpringBootTest @ActiveProfiles("test") class B { }
@SpringBootTest @MockitoBean(types = Mail.class) class C { }
@SpringBootTest class D { }
@SpringBootTest @ActiveProfiles("test") class E { }
```

> [!success]- 정답과 해설
> 세 번이에요. A와 D, B와 E가 나눠 쓰고 C는 혼자예요. B의 `test` 프로파일을 모두가 쓰게 하고 `Mail`을 공용 목으로 옮기면 한 번으로 줄일 수 있어요.

**문제 2. (원인 찾기)** 어떤 클래스에 `@DirtiesContext`가 있고 "캐시 값이 남아서 붙임"이라는 주석이 있어요. 어떻게 바꿀까요?

> [!success]- 정답과 해설
> 컨텍스트를 버리는 대신 `@AfterEach`에서 `cacheManager.getCache("menu").clear()`를 불러요. 5초짜리 비용이 1ms가 돼요. 여러 곳에서 필요하면 캐시를 비우는 `TestExecutionListener`나 공용 상위 클래스로 옮겨요.

**문제 3. (설계)** 팀에 `@SpringBootTest` 클래스가 120개, `missCount`가 41이에요. 첫 주에 무엇을 할까요?

> [!success]- 정답과 해설
> 먼저 디버그 로그로 41개의 차이가 무엇인지 모아요. 대개 `@MockitoBean` 조합이 대부분이에요. 밖으로 나가는 클라이언트 몇 개를 공용 애노테이션의 목으로 모으고, 클래스마다 적힌 `properties`를 `application-test.yml`로 옮겨요. 남은 것 가운데 규칙만 확인하는 테스트는 스프링 없는 단위 테스트로 내려요. 한꺼번에 하지 말고 `missCount`가 줄어드는 것을 보며 나눠 합쳐요.

---

## 12. 🎤 면접 질문

> [!question]- Q. 스프링 테스트의 컨텍스트 캐싱은 어떻게 동작하나요?
> 테스트의 설정 정보를 모은 MergedContextConfiguration을 키로 ApplicationContext를 정적 캐시에 보관하고, 키가 같으면 재사용합니다. 키에는 설정 클래스, 활성 프로파일, 프로퍼티, ContextCustomizer 등이 포함됩니다. 캐시는 JVM 단위로 유지되며 기본 최대 크기는 32이고 LRU 방식으로 제거됩니다.

> [!question]- Q. @MockitoBean을 많이 쓰면 왜 테스트가 느려지나요?
> 빈을 목으로 교체하려면 컨텍스트의 빈 구성이 달라져야 하므로 교체 목록이 캐시 키의 일부가 됩니다. 조합이 다를 때마다 새 컨텍스트가 생성됩니다. 자주 쓰는 목을 공통 애노테이션이나 상위 클래스에 모아 조합의 수를 줄이면 개선됩니다.
> ↳ **꼬리 질문**: 같은 타입을 목으로 만드는데도 컨텍스트가 새로 뜰 수 있나요? → 빈 이름을 지정하지 않으면 필드 이름도 비교에 포함되므로 필드 이름이 다르면 새로 생성됩니다.

> [!question]- Q. @DirtiesContext는 언제 사용하고 어떤 비용이 있나요?
> 테스트가 컨텍스트의 상태를 되돌릴 수 없게 바꾼 경우에 사용합니다. 해당 컨텍스트가 캐시에서 제거되어 같은 설정을 쓰는 다음 테스트가 새로 띄워야 합니다. 대부분은 바뀐 상태만 직접 초기화하는 방법으로 대체할 수 있습니다.

---

## ✅ 셀프 체크

- [ ] 캐시 열쇠의 재료 네 가지를 말할 수 있다
- [ ] 필드 이름만 다른 `@MockitoBean`이 왜 새 컨텍스트를 만드는지 안다
- [ ] `missCount`를 확인하고 줄일 수 있다
- [ ] 일시정지가 막아 주는 문제를 설명할 수 있다

## 📚 참고 자료

- [Spring Framework 7.0 릴리스 노트](https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.0-Release-Notes) · [7.1 릴리스 노트](https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.1-Release-Notes)
- 소스 대조: `spring-test` 7.1.1 — `MergedContextConfiguration`, `BeanOverrideHandler`, `ContextCache`, `SpringExtension`
- 실행 확인: `a4`(열쇠가 달라지는 경우 12가지, `@DirtiesContext`, 일시정지 세 방식, 최대 크기 1), `a5`(공용 애노테이션, 이름 지정, `@Nested`)
- 함정 2~4의 상황과 7.1의 기본 설정 찾기 변화는 릴리스 노트와 소스로 확인했고 재현하지는 않았어요

---

⬅️ 이전: [[11-02_JUnit_AssertJ_Mockito|11-02 JUnit 6 · AssertJ · Mockito 핵심]] · 🗺 [[11-00_테스트_개요|파트 지도]] · ➡️ 다음: [[11-04_SpringBootTest와_슬라이스_테스트|11-04 @SpringBootTest와 슬라이스 테스트]]
