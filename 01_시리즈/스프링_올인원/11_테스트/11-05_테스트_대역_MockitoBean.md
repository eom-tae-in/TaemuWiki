---
id: "11-05"
title: "테스트 대역: @MockitoBean · @MockitoSpyBean · @TestBean"
part: "11 테스트"
track: "테스트"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-12-23
versions: "Spring Framework 7.1 · Spring Boot 4.2 (예제는 Boot 4.2.1 · Framework 7.1.1 · Mockito 5.24 · JDK 21에서 실행 확인)"
tags: [spring, spring/test]
---

# 11-05. 테스트 대역: @MockitoBean · @MockitoSpyBean · @TestBean

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 컨테이너 안의 빈을 가짜로 바꾸려면?
>
> 이 장을 마치면,
> - 목, 스파이, 직접 만든 대역 가운데 **무엇으로 바꿀지** 고를 수 있어요
> - 같은 타입의 빈이 둘일 때 **어느 것이 바뀌는지** 알아요
> - 시작할 때 이미 불린 목이 왜 `0`이나 `null`을 줬는지 설명할 수 있어요
> - `@MockBean`을 쓰던 코드를 옮길 수 있어요
>
> ⏱ 25분 · 난이도 🟡 실무 · 선수 지식: [[11-02_JUnit_AssertJ_Mockito|11-02 JUnit·AssertJ·Mockito]], [[11-03_TestContext_프레임워크|11-03 컨텍스트 캐싱]] · 📌 기준 Spring Framework 7.1 (확인 2026-12-23)

> **한 줄 요약**: 스프링이 들고 있는 빈을 테스트에서만 바꿔 끼우는 세 가지예요. **`@MockitoBean`은 통째로 가짜, `@MockitoSpyBean`은 진짜에 귀 달기, `@TestBean`은 내가 만든 대역**이에요. 바꿀 때마다 컨텍스트가 늘 수 있으니 밖으로 나가는 문 몇 개에만 써요.

🗺 **지금 어디쯤?** `테스트` › `11 테스트` › **빈 바꿔 끼우기** — 스프링 없는 테스트라면 `new`로 넣으면 돼요. 이 장은 **컨테이너가 이미 이어 놓은** 빈을 바꾸는 이야기예요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **빈 오버라이드** | 테스트가 컨테이너의 빈을 다른 것으로 바꿔 끼우는 일 |
| **목(mock)** | 정해 준 답만 하는 가짜 |
| **스파이(spy)** | 진짜로 일하면서 무엇이 불렸는지 기억하는 것 |
| **리셋** | 테스트가 끝난 뒤 정해 준 답과 기록을 지우는 것 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ 주문 흐름을 통째로 테스트하고 싶은데, 그 안에 **진짜 결제 API**가 있어요. 테스트를 돌릴 때마다 카드가 긁히면 곤란해요.

예전에는 테스트 전용 설정에 같은 이름의 빈을 하나 더 등록해 덮어썼어요.

- 어느 테스트가 무엇을 덮었는지 **한눈에 안 보여요**
- 테스트마다 다른 답을 주려면 설정 클래스가 계속 늘어요

**해결 아이디어**: 테스트 클래스의 **필드에 애노테이션**을 붙이면, 컨텍스트를 만들 때 그 자리를 바꿔 끼우고 필드에도 넣어 주자.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 매장 전체 리허설에서 **한 사람만 바꾸는** 일이에요.
>
> - **`@MockitoBean`** = 결제 담당을 **대본만 읽는 배우**로 교체
> - **`@MockitoSpyBean`** = 원래 직원에게 **녹음기**를 달기. 일은 그대로 해요
> - **`@TestBean`** = 우리가 훈련시킨 **대타**. "환율은 언제나 1,500원"이라고 알고 있어요
>
> **비유와 실제가 다른 점**: 리허설 중간에 배우에게 대본을 줄 수 있지만, **문 열기 전에** 이미 질문을 받았다면 늦어요. 목은 컨텍스트가 뜬 뒤에야 답을 배우기 때문이에요(7절 함정 1).

---

## 4. 🟢 핵심 개념과 동작 원리

| | `@MockitoBean` | `@MockitoSpyBean` | `@TestBean` |
|---|---|---|---|
| 하는 일 | 빈을 목으로 교체 | 있는 빈을 감싸기 | 정적 메서드가 만든 객체로 교체 |
| 원래 빈이 없으면 | **목을 새로 등록** | 실패 | 실패 |
| 시작할 때부터 답을 줌 | ❌ | 진짜가 답함 | ✅ |
| 테스트 끝나면 | 리셋 | 리셋 | 그대로 |
| 어울리는 곳 | 외부 API | 진짜로 하되 호출 확인, 일부러 실패시키기 | 시간(`Clock`), 고정 값 |

```mermaid
flowchart LR
    A["빈 정의 읽기"] --> B["바꿔 끼우기<br/>(정의를 교체)"]
    B --> C["빈 생성과 주입<br/>@PostConstruct 실행"]
    C --> D["테스트 필드에 넣기"]
    D --> E["테스트 메서드<br/>given(…)으로 답 정하기"]
    E --> F["리셋"]
```

---

## 5. 🟡 코드로 보기

### 5.1 밖으로 나가는 문을 목으로 (실행 확인)

```java
@SpringBootTest
class PriceServiceTest {
    @MockitoBean RateClient rateClient;              // 환율 API
    @Autowired PriceService priceService;            // 진짜. 안에는 목이 들어 있음

    @Test
    void 환율을_곱한다() {
        given(rateClient.rate()).willReturn(1000);
        assertThat(priceService.krw(2)).isEqualTo(2000);
    }
}
```

다음 테스트에서 `rateClient.rate()`를 부르니 `0`이었어요. 앞 테스트의 답이 **지워진** 거예요.

7.1부터는 생성자 파라미터에도 붙여요. 필드를 `final`로 둘 수 있어요.

```java
PriceServiceTest(@MockitoBean RateClient rateClient, @Autowired PriceService priceService) { … }
```

### 5.2 진짜로 일하게 두고 지켜보기 (실행 확인)

```java
@MockitoSpyBean MenuRepository repository;

@Test
void 저장에_실패하면_예외가_올라온다() {
    willThrow(new IllegalStateException("DB down")).given(repository).save(any());
    assertThatThrownBy(() -> menuService.add("모카")).hasMessage("DB down");
}
```

평소에는 진짜 DB에 저장하다가 **이 테스트에서만** 실패하게 만들었어요. 실제로 일으키기 어려운 오류를 흉내 낼 때 좋아요. 스파이에는 `given(repository.save(…))`이 아니라 `willThrow(…).given(repository)` 순서로 써요([[11-02_JUnit_AssertJ_Mockito|11-02]] 8절).

`@Cacheable` 메서드가 **정말 한 번만** 실행되는지도 이렇게 확인했어요.

```java
menuService.name(1L);
menuService.name(1L);
then(menuService).should(times(1)).name(1L);        // 두 번째는 캐시가 대답
```

### 5.3 직접 만든 대역 (실행 확인)

```java
@SpringBootTest
class ChristmasTest {
    @TestBean Clock clock;                                           // 필드 이름과 같은 정적 메서드를 찾음
    static Clock clock() {
        return Clock.fixed(Instant.parse("2026-12-25T00:00:00Z"), ZoneOffset.UTC);
    }

    @TestBean(methodName = "fixedRate") RateClient rateClient;       // 이름을 따로 적을 수도
    static RateClient fixedRate() { return () -> 1500; }
}
```

`menuService.today()`는 `2026-12-25`, `priceService.krw(2)`는 3000이었어요. 목보다 코드가 짧고 읽기 쉬운 경우가 많아요.

### 5.4 같은 타입의 빈이 둘일 때 (실행 확인)

`PayClient` 빈이 `tossPay`와 `kakaoPay` 둘 있어요.

| 쓴 코드 | 결과 |
|---|---|
| `@MockitoBean PayClient tossPay;` | `tossPay`만 목, `kakaoPay`는 진짜 |
| `@MockitoBean(name = "tossPay") PayClient pay;` | 이름을 적었으니 필드 이름은 자유 |
| `@MockitoBean PayClient pay;` | 시작 실패: `Unable to select a bean to override: found 2 beans…` |

**필드 이름이 빈 이름처럼 쓰여요.** 그래서 필드 이름을 바꾸면 다른 컨텍스트가 되기도 해요([[11-03_TestContext_프레임워크|11-03]]).

> [!example] 🧪 직접 해보기
> 1. `@MockitoBean`을 `@TestBean`으로 바꿔 보세요. 줄 수가 어떻게 달라지나요?
> 2. `@MockitoBean(enforceOverride = true)`를 붙이고 있지도 않은 인터페이스를 넣어 보세요.
> 3. 내 테스트에서 `@MockitoBean`이 붙은 타입을 모아 세어 보세요. 그중 정말 밖으로 나가는 것은 몇 개인가요?

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`@Mock`과 `@MockitoBean`은 같은 것이다"
> ✅ `@Mock`은 Mockito가 만든 객체일 뿐 스프링은 몰라요. `@SpringBootTest`에서 `@Mock`을 붙여도 빈은 **그대로 진짜**예요. 반대로 스프링 없는 테스트에서 `@MockitoBean`은 아무 일도 안 해요.

> [!failure] ❌ 오해 2: "오타를 내면 실패로 알려 주겠지"
> ✅ `@MockitoBean`은 바꿀 빈이 없으면 **조용히 새 목을 만들어요**. 바꾼 줄 알았는데 진짜가 그대로 돌 수 있어요. `enforceOverride = true`를 붙이면 `there are no beans of type …`로 실패해요.

> [!failure] ❌ 오해 3: "안 쓴 답은 Mockito가 잔소리해 준다"
> ✅ 그건 `MockitoExtension`의 일이에요. `@MockitoBean`에 정해 둔 답을 쓰지 않았는데도 테스트는 **통과**했어요. 스프링 테스트에서는 스스로 치워야 해요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 시작할 때 읽은 값이 `0`이나 `null`
> **증상**: 목에 답을 정했는데 서비스의 값이 이상해요.
> **원인**: `@PostConstruct`나 생성자에서 이미 목을 불렀어요. `given(…)`은 그 **뒤에** 실행돼요. 실험에서도 시작할 때 읽은 환율이 `0`이었어요.
> **해결**: `@TestBean`을 써요. 같은 자리에서 `1500`이 나왔어요. 처음부터 답을 아는 객체라서 순서 문제가 없어요.

> [!warning] ⚠️ 함정 2: `@MockitoBean`이 테스트를 느리게 만든다
> **증상**: 목을 하나 더할 때마다 빌드가 몇 초씩 늘어요.
> **원인**: 목의 조합이 컨텍스트 열쇠의 일부예요.
> **해결**: 공용 애노테이션에 `@MockitoBean(types = {PayClient.class, MailClient.class})`로 모아요([[11-03_TestContext_프레임워크|11-03]] 5.2).

> [!warning] ⚠️ 함정 3: 프로토타입 빈이 한 개가 된다
> **증상**: 매번 새 객체여야 하는데 테스트에서는 늘 같은 것이 나와요.
> **원인**: 목으로 바꾸면 **싱글톤**이 돼요. 로그에도 `Converting 'prototype' scoped bean definition 'ticket' to a singleton`이 남아요. 7.0부터는 이렇게라도 바꿀 수 있고, 6.2에서는 지원하지 않았어요.
> **해결**: 객체마다 다르다는 점이 중요하면 바꾸지 말고 진짜를 써요.

> [!warning] ⚠️ 함정 4: Boot 4에서 `@MockBean`이 사라졌다
> **증상**: `cannot find symbol: class MockBean`.
> **원인**: Boot 3.4에서 deprecated, 4.0에서 삭제됐어요.
> **해결**: 아래 표대로 옮겨요. `@Configuration` 안에 적던 `@MockBean`은 그대로 옮길 수 없어요. 테스트 클래스나 공용 애노테이션으로 올려요.

| 예전 (Boot) | 지금 (Framework) |
|---|---|
| `@MockBean` | `@MockitoBean` |
| `@SpyBean` | `@MockitoSpyBean` |
| `@MockBean(classes = X.class)` | `@MockitoBean(types = X.class)` |
| `reset = MockReset.NONE` | 그대로 (`…bean.override.mockito.MockReset`) |

**베스트 프랙티스 정리**
- 바꾸는 것은 **우리 앱 밖으로 나가는 문**(결제, 메일, 외부 API)뿐. 우리 서비스와 리포지토리는 진짜로.
- 시간은 `Clock` 빈으로 만들고 `@TestBean`으로 고정해요.
- 답이 늘 같으면 `@TestBean`, 테스트마다 다르면 `@MockitoBean`.
- 외부 API는 목보다 **가짜 서버**(`MockRestServiceServer`, WireMock)가 낫기도 해요. JSON 변환과 오류 처리까지 확인할 수 있어요.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 언제 바꿔 끼우나 (펼치기)
> `BeanOverrideBeanFactoryPostProcessor`가 일해요. 이름 그대로 **빈이 만들어지기 전**, 정의만 있는 단계에서 바꿔요.
>
> 1. 테스트 클래스에서 `@BeanOverride`가 붙은 애노테이션을 모아요. 셋 다 이 메타 애노테이션을 달고 있어요.
> 2. 이름이 있으면 이름으로, 없으면 타입으로 빈을 찾아요. 둘 이상이면 한정자, `@Primary`, **필드 이름** 순서로 좁혀요.
> 3. 전략에 따라 처리해요. `REPLACE`는 없으면 실패, `REPLACE_OR_CREATE`는 없으면 등록, `WRAP`은 만들어진 뒤 감싸요.
>
> 그래서 진짜 `RealPay`의 생성자는 아예 불리지 않아요. 바꿔치기가 아니라 **처음부터 다른 것**을 만드는 셈이에요.
>
> 📁 `org/springframework/test/context/bean/override/BeanOverrideBeanFactoryPostProcessor.java`

> [!info]- 🔬 실행으로 확인 2 — 스파이와 스프링 프록시의 앞뒤 (펼치기)
> `@Transactional`과 `@Cacheable`이 있는 서비스를 스파이로 만들고 클래스 이름을 찍었어요.
> ```text
> MenuService$$SpringCGLIB$$0        ← 바깥은 스프링 프록시, 안쪽 대상이 스파이
> ```
> 순서가 `캐시·트랜잭션 프록시 → 스파이 → 진짜 코드`라서 두 가지가 가능해요.
>
> - 캐시가 대답하면 스파이까지 오지 않아요. 5.2의 `times(1)`이 통과한 이유예요.
> - 서비스가 **자기 메서드를 직접 부른 것**도 기록돼요. `add()` 안의 `log()` 호출을 `should().log("라떼")`로 확인했어요. 스프링 AOP는 못 잡는 호출([[04-06_프록시의_한계와_함정|04-06]])이지만 스파이는 대상 객체 자신이라 잡아요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | Boot 1.4 | `@MockBean`, `@SpyBean` | Boot의 기능으로 시작 |
> | Framework 6.2 | `@MockitoBean`, `@MockitoSpyBean`, `@TestBean` | 빈 오버라이드가 **프레임워크 기본 기능**으로 |
> | Boot 3.4 | `@MockBean` deprecated | |
> | Framework 7.0 | 싱글톤이 아닌 빈도 지원 | 목은 싱글톤이 됨 |
> | **Boot 4.0** | `@MockBean`, `@SpyBean`, `MockitoTestExecutionListener` 삭제 | `@Mock`을 쓰려면 `MockitoExtension`을 직접 |
> | **Framework 7.1** | 생성자 파라미터에도 사용 | `final` 필드 |

- `@BeanOverride`는 공개된 확장 지점이에요. EasyMock처럼 다른 도구용 애노테이션을 직접 만들 수도 있어요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 가짜로 교체 `@MockitoBean`, 녹음기 달기 `@MockitoSpyBean`, 대타 세우기 `@TestBean`.
> - 시작할 때 필요한 답은 `@TestBean`으로.
> - 타입이 겹치면 필드 이름이 빈 이름.
> - 없는 빈도 조용히 만들어요. 걱정되면 `enforceOverride`.
> - 앱 밖으로 나가는 문에만.
> - 🔑 **한 문장 암기**: "**목은 늦게 배우고, 대타는 배우고 온다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[02-12_컨테이너_확장_포인트|02-12 컨테이너 확장 포인트]], [[11-03_TestContext_프레임워크|11-03 컨텍스트 캐싱]]
- 이 장을 기반으로 하는 개념: [[11-06_웹_계층_테스트|11-06 웹 계층 테스트]], [[11-11_빠르고_안정적인_테스트|11-11 빠른 테스트]]

---

## 11. 🏋️ 연습 문제

**문제 1. (예측하기)** `RateClient`를 `@MockitoBean`으로 바꾸고 첫 줄에서 `given(rateClient.rate()).willReturn(1000)`이라고 했어요. `PriceService`가 `@PostConstruct`에서 환율을 읽어 필드에 저장한다면 그 필드는 얼마일까요?

> [!success]- 정답과 해설
> `0`이에요. 컨텍스트가 뜨는 동안에는 아직 답을 정하지 않아서 목의 기본값이 들어가요. `@TestBean`으로 바꾸면 처음부터 원하는 값이에요.

**문제 2. (고치기)** 업그레이드한 뒤 `@SpringBootTest` 클래스의 `@Mock` 필드가 `null`이에요.

> [!success]- 정답과 해설
> Boot 3까지는 `MockitoTestExecutionListener`가 `@Mock`을 채워 줬는데 4.0에서 사라졌어요. `@ExtendWith(MockitoExtension.class)`를 붙이면 채워져요. 다만 그 목은 빈이 아니니, 빈을 바꾸려던 거라면 `@MockitoBean`이 맞아요.

**문제 3. (설계)** 리뷰에서 `@SpringBootTest` 하나에 `@MockitoBean`이 아홉 개 붙은 테스트를 봤어요. 우리 서비스 여섯, 외부 클라이언트 셋이에요. 무엇이라고 제안할까요?

> [!success]- 정답과 해설
> 서비스 여섯을 가짜로 둔다면 이어져 있는지 확인하는 테스트가 아니에요. 한 클래스의 로직을 보려는 거라면 스프링 없이 `new`와 `@Mock`으로 내려요. 흐름을 보려는 거라면 서비스는 진짜로 두고 외부 셋만 남긴 뒤, 그 셋을 공용 `@IntegrationTest`로 옮겨요. 두 가지를 섞은 지금이 가장 느리면서 확인하는 것은 적은 상태예요.

---

## 12. 🎤 면접 질문

> [!question]- Q. @Mock과 @MockitoBean의 차이는 무엇인가요?
> @Mock은 Mockito가 생성하는 목 객체로 스프링 컨테이너와 무관하며 단위 테스트에서 직접 주입해 사용합니다. @MockitoBean은 ApplicationContext의 빈을 목으로 교체하므로 컨테이너가 주입하는 모든 곳에 목이 들어갑니다. 그 대신 컨텍스트 캐시 키가 달라져 새 컨텍스트가 생길 수 있습니다.

> [!question]- Q. @MockitoSpyBean은 언제 사용하나요?
> 실제 동작은 유지하면서 호출 여부를 확인하거나 특정 메서드만 실패하게 만들 때 사용합니다. 예를 들어 캐시가 적용되어 실제 메서드가 한 번만 실행되는지 확인하거나, 저장 실패 시의 처리를 검증할 수 있습니다.
> ↳ **꼬리 질문**: 스터빙할 때 주의할 점은요? → when 안에 호출을 넣으면 실제 메서드가 실행되므로 doThrow나 willThrow를 먼저 쓰는 형태를 사용해야 합니다.

> [!question]- Q. @TestBean이 @MockitoBean보다 나은 경우는 언제인가요?
> 컨텍스트가 시작되는 동안 값이 필요한 경우입니다. 목은 테스트 메서드에서 스터빙하기 전까지 기본값을 반환하지만, @TestBean은 정적 팩토리 메서드가 완성된 객체를 제공합니다. 고정된 Clock처럼 답이 항상 같은 대역에도 적합합니다.

---

## ✅ 셀프 체크

- [ ] 세 애노테이션을 언제 쓰는지 구분할 수 있다
- [ ] 같은 타입의 빈이 둘일 때 원하는 것을 바꿀 수 있다
- [ ] 시작 시점의 함정을 피할 수 있다
- [ ] `@MockBean`을 옮기는 방법을 안다

## 📚 참고 자료

- [Spring Boot 4.0 마이그레이션 가이드](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide)(`@MockBean` 삭제) · [Spring Framework 7.0 릴리스 노트](https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.0-Release-Notes)(싱글톤이 아닌 빈)
- 소스 대조: `spring-test` 7.1.1 — `BeanOverrideBeanFactoryPostProcessor`, `MockitoBean`(생성자 파라미터 설명), `BeanOverrideHandler`
- 실행 확인: `a8`(리셋, 시작 시점, 이름으로 고르기, 없는 빈, 스파이와 캐시, 생성자 파라미터, 프로토타입)
- WireMock과 `@Mock` 필드가 `null`이 되는 경우는 이 장에서 실행하지 않았어요

---

⬅️ 이전: [[11-04_SpringBootTest와_슬라이스_테스트|11-04 @SpringBootTest와 슬라이스 테스트]] · 🗺 [[11-00_테스트_개요|파트 지도]] · ➡️ 다음: [[11-06_웹_계층_테스트|11-06 웹 계층 테스트]]
