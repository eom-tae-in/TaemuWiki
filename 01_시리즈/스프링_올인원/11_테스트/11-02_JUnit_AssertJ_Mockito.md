---
id: "11-02"
title: "JUnit 6 · AssertJ · Mockito 핵심"
part: "11 테스트"
track: "테스트"
type: chapter
level: 입문
status: 완료
animation: 없음
star: false
verified: 2026-12-23
versions: "Spring Framework 7.1 · Spring Boot 4.2 (예제는 Boot 4.2.1 · JUnit 6.1.3 · AssertJ 3.27.7 · Mockito 5.24.0 · JDK 21에서 실행 확인)"
tags: [spring, spring/test]
---

# 11-02. JUnit 6 · AssertJ · Mockito 핵심

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 테스트 코드를 술술 읽히게 쓰려면?
>
> 이 장을 마치면,
> - JUnit의 실행 순서와 **매개변수 테스트**를 쓸 수 있어요
> - 실패했을 때 **메시지만 보고 원인을 아는** 단언을 쓸 수 있어요
> - Mockito로 답을 정하고, 호출을 확인하고, 넘어간 값을 꺼낼 수 있어요
> - Mockito가 던지는 **대표 오류 세 가지**의 뜻을 알아요
>
> ⏱ 30분 · 난이도 🟢 입문 · 선수 지식: [[11-01_테스트_전략|11-01 테스트 전략]] · 📌 기준 JUnit 6.1 · AssertJ 3.27 · Mockito 5.24 (확인 2026-12-23)

> **한 줄 요약**: JUnit은 **언제 실행할지**, AssertJ는 **맞는지**, Mockito는 **대신 세울 것**을 맡아요. 셋 다 `spring-boot-starter-test` 하나에 들어 있어요. 스프링 없이도 쓰는 도구라 먼저 익혀 두면 뒤의 모든 장이 쉬워져요.

🗺 **지금 어디쯤?** `테스트` › `11 테스트` › **기본 도구** — 스프링 테스트는 이 셋 위에 얹혀요. 무엇을 테스트할지는 [[11-01_테스트_전략|앞 장]]에서 정했어요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **단언(assertion)** | "이 값이어야 한다"고 적는 문장. 아니면 테스트가 실패해요 |
| **생명주기 메서드** | 테스트 앞뒤에 자동으로 불리는 준비·정리 메서드 |
| **매개변수 테스트** | 값만 바꿔 같은 테스트를 여러 번 돌리는 것 |
| **스터빙(stubbing)** | 가짜 객체에게 "이렇게 물으면 이렇게 답해"라고 정하기 |
| **매처(matcher)** | `anyString()`처럼 "아무거나"를 뜻하는 인자 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

도구가 없으면 테스트는 `main` 메서드예요.

```java
public static void main(String[] args) {
    System.out.println(new HappyHour(clock).price(5000));     // 4000이 나오는지 눈으로 확인
}
```

- 눈으로 봐야 해서 **자동으로 돌릴 수 없어요**
- 하나가 예외로 멈추면 뒤는 **실행도 안 돼요**
- 무엇이 달랐는지 **메시지를 직접** 만들어야 해요

**해결 아이디어**: 찾아서 실행하는 일, 비교하고 설명하는 일, 대신 서 주는 일을 도구에 맡긴다.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 신입 바리스타 **실기 시험장**이에요.
>
> - **JUnit** = 시험 감독관. 순서대로 부르고, 자리를 치우고, 합격과 불합격을 적어요
> - **AssertJ** = 채점표. "우유 온도가 65도여야 하는데 **72도였어요**"까지 적어 줘요
> - **Mockito** = 손님 역할 배우. 정해 준 대사만 하고, **무슨 말을 들었는지** 기억해요
>
> **비유와 실제가 다른 점**: 배우는 대본에 없는 질문을 받으면 당황하지만, 목은 아무 말 없이 `null`이나 `0`, 빈 값을 돌려줘요. 그래서 대본을 빠뜨린 줄 모르고 지나가기 쉬워요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 실행 순서 (실행 확인)

테스트 메서드 둘과 `@Nested` 안의 하나를 돌린 결과예요.

```text
BeforeAll
BeforeEach 인스턴스 1 → a → AfterEach
BeforeEach 인스턴스 2 → b → AfterEach
BeforeEach 인스턴스 3 → Nested BeforeEach → c → AfterEach
AfterAll 인스턴스 3개
```

**테스트 메서드마다 클래스를 새로 만들어요.** 필드에 남은 값이 다음 테스트로 넘어가지 않게 하려는 거예요. `@TestInstance(PER_CLASS)`를 붙이면 하나를 돌려써서 필드 값이 이어졌어요(`n=1`, `n=2`).

### 4.2 세 도구가 만나는 자리

```mermaid
flowchart LR
    J["JUnit<br/>@Test를 찾아 실행"] --> G["given<br/>Mockito로 답 정하기"]
    G --> W["when<br/>진짜 코드 실행"]
    W --> T["then<br/>AssertJ로 결과 비교"]
    T --> V["필요하면<br/>Mockito로 호출 확인"]
```

---

## 5. 🟡 코드로 보기

### 5.1 JUnit — 구조와 매개변수 (실행 확인)

```java
class DeliveryFeeTest {

    @ParameterizedTest(name = "{0}원 → {1}원")
    @CsvSource({"9999, 3000", "10000, 0"})
    void 배달비(int amount, int fee) {
        assertThat(DeliveryFee.of(amount)).isEqualTo(fee);
    }

    @Nested
    class WhenSoldOut {                              // 상황별로 묶기
        @BeforeEach void soldOut() { … }
        @Test @DisplayName("주문하면 예외") void order() { … }
    }
}
```

```text
배달비(int, int)
├─ "9999"원 → "3000"원 ✔
└─ "10000"원 → "0"원 ✔
```

값을 주는 방법은 다양해요.

| 애노테이션 | 쓰임 |
|---|---|
| `@ValueSource` | 값 하나씩 |
| `@CsvSource` | 입력과 기대값을 한 줄에 |
| `@EnumSource` | enum 전부, 또는 `mode = EXCLUDE`로 일부 빼고 |
| `@NullAndEmptySource` | `null`과 빈 값 |
| `@MethodSource` | 객체처럼 복잡한 값. `Arguments.argumentSet("겨울 메뉴", …)`로 이름 붙이기 |
| `@ParameterizedClass` | 클래스 전체를 값마다 반복 |

그 밖에 자주 쓰는 것들이에요.

```java
@Test @Timeout(value = 200, unit = MILLISECONDS) void fast() { … }     // 넘으면 실패
@Test void file(@TempDir Path dir) { … }                               // 끝나면 지워지는 폴더
@Test @Disabled("이슈 고친 뒤 켜기") void off() { }                       // 이유를 꼭 적기
@Test @DefaultTimeZone("Asia/Seoul") void seoul() { … }                // 6.1부터 기본 제공
@Test @SetSystemProperty(key = "cafe.mode", value = "test") void p() { … }   // 끝나면 되돌림
```

### 5.2 AssertJ — 실패가 설명이 되게 (실행 확인)

```java
assertThat(menus).extracting(Menu::name, Menu::price)
    .containsExactly(tuple("라떼", 4500), tuple("모카", 5500));
```

```text
Expecting actual:
  [("라떼", 4500), ("모카", 5000)]
to contain exactly (and in same order):
  [("라떼", 4500), ("모카", 5500)]
but some elements were not found:
  [("모카", 5500)]
```

| 하고 싶은 일 | 코드 |
|---|---|
| 필드끼리 비교 | `assertThat(a).usingRecursiveComparison().ignoringFields("id").isEqualTo(b)` |
| 예외 확인 | `assertThatThrownBy(() -> …).isInstanceOf(X.class).hasMessageContaining("라떼")` |
| 예외가 안 나야 함 | `assertThatNoException().isThrownBy(() -> …)` |
| 여러 개를 끝까지 확인 | `SoftAssertions.assertSoftly(s -> { s.assertThat(…); s.assertThat(…); })` |
| 메시지에 설명 붙이기 | `assertThat(price).as("%s의 가격", name).isEqualTo(…)` |
| 금액(`BigDecimal`) | `isEqualByComparingTo("1.00")` |

### 5.3 Mockito — 정하고, 확인하고, 꺼내기 (실행 확인)

```java
@ExtendWith(MockitoExtension.class)
class MenuServiceTest {
    @Mock MenuRepository repository;
    @Mock Alarm alarm;
    @InjectMocks MenuService service;
    @Captor ArgumentCaptor<Menu> saved;

    @Test
    void 값을_올려_저장하고_알린다() {
        given(repository.find("라떼")).willReturn(Optional.of(latte));

        service.raise("라떼", 500);

        then(repository).should().save(saved.capture());
        assertThat(saved.getValue().price()).isEqualTo(5000);          // 넘어간 값을 꺼내 확인
        then(alarm).should().send("라떼 5000원", 1);
    }

    @Test
    void 없는_메뉴면_저장하지_않는다() {
        assertThatThrownBy(() -> service.raise("없음", 1)).isInstanceOf(NoSuchElementException.class);
        then(repository).should(never()).save(any());
    }
}
```

`given/then`은 `when/verify`와 같은 일을 하는 다른 이름이에요(`BDDMockito`). 팀에서 하나만 골라 써요.

두 번째 테스트는 스터빙을 안 했는데도 돌았어요. 목은 `Optional`에는 **빈 `Optional`**, 숫자에는 `0`, 목록에는 빈 목록, 그 밖에는 `null`을 돌려줘요.

> [!example] 🧪 직접 해보기
> 1. `containsExactly`를 `containsExactlyInAnyOrder`로 바꾸고 순서를 섞어 보세요.
> 2. `@CsvSource`에 `0, 3000`과 `-1, …`을 더해 보세요. 음수일 때의 규칙이 정해져 있나요?
> 3. `@Mock` 하나를 `new` 한 진짜 객체로 바꿔 보세요. 테스트가 더 짧아지나요?

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`assertThat(list.size() == 99)`도 확인이다"
> ✅ 이 테스트는 **통과**해요. `assertThat(…)`은 비교할 값을 받기만 한 거예요. 뒤에 `.isTrue()`가 있어야 확인이 돼요. `assertThat(list).hasSize(99)`로 쓰면 이런 실수가 안 생겨요.

> [!failure] ❌ 오해 2: "`new BigDecimal("1.0")`과 `new BigDecimal("1.00")`은 같다"
> ✅ `isEqualTo`는 실패해요. `BigDecimal`의 `equals`는 소수점 자릿수까지 봐요. 금액은 `isEqualByComparingTo`로 비교해요.

> [!failure] ❌ 오해 3: "`final` 클래스나 `static` 메서드는 목으로 못 만든다"
> ✅ Mockito 5는 둘 다 돼요. `final class Stamp`도 바로 목이 됐어요. 다만 `mockStatic`이 필요해졌다면 그 `static` 호출을 밖으로 빼는 편이 거의 항상 나아요. 실험에서 `mockStatic(LocalDate.class)` 안의 `LocalDate.of(…)`는 **`null`이** 돼 버렸어요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: `UnnecessaryStubbingException`
> **증상**: 확인은 다 통과했는데 `Unnecessary stubbings detected`로 실패해요.
> **원인**: 정해 놓고 **한 번도 쓰지 않은** 답이 있어요. 복사해 온 테스트에서 흔해요.
> **해결**: 그 줄을 지워요. `lenient()`로 끄는 건 마지막 수단이에요. `@BeforeEach`에 모든 답을 몰아넣지 않으면 잘 안 생겨요.

> [!warning] ⚠️ 함정 2: `PotentialStubbingProblem`
> **증상**: `Strict stubbing argument mismatch`.
> **원인**: `find("모카")`에 답을 정했는데 코드가 `find("라떼")`로 불렀어요. 예전이라면 조용히 `null`이 돌아와 엉뚱한 곳에서 터졌을 거예요.
> **해결**: 메시지에 정한 값과 불린 값이 나란히 나와요. 대부분 테스트나 코드 중 하나가 **정말로 틀린** 경우예요.

> [!warning] ⚠️ 함정 3: `Invalid use of argument matchers!`
> **증상**: `then(alarm).should().send(anyString(), 1)`이 실패해요.
> **원인**: 매처와 그냥 값을 섞었어요.
> **해결**: 하나라도 매처를 쓰면 전부 매처로. `send(anyString(), eq(1))`.

> [!warning] ⚠️ 함정 4: 한글 클래스 이름이 CI에서만 컴파일 실패
> **증상**: `error while writing …: bad filename`.
> **원인**: `@Nested class 품절이면`은 `…$품절이면.class`라는 **파일**이 돼요. CI 이미지의 로케일이 `POSIX`면 한글 파일 이름을 못 만들어요. 이 장의 실험에서도 똑같이 났고, `LC_ALL=C.UTF-8`을 주니 통과했어요.
> **해결**: 클래스 이름은 영어로 하고 `@DisplayName`에 한글을 적어요. 메서드 이름은 파일이 되지 않으니 한글이어도 괜찮아요.

> [!warning] ⚠️ 함정 5: `Mockito is currently self-attaching…` 경고
> **증상**: JDK 21 이상에서 테스트마다 경고가 나와요.
> **원인**: Mockito가 실행 중에 자바 에이전트를 붙여요. JDK는 앞으로 이 방식을 막을 예정이에요.
> **해결**: 처음부터 에이전트로 넣어요. 아래 설정으로 실제로 경고가 사라졌어요.
> ```xml
> <plugin><artifactId>maven-dependency-plugin</artifactId>
>   <executions><execution><goals><goal>properties</goal></goals></execution></executions></plugin>
> <plugin><artifactId>maven-surefire-plugin</artifactId>
>   <configuration><argLine>-javaagent:${org.mockito:mockito-core:jar}</argLine></configuration></plugin>
> ```

**베스트 프랙티스 정리**
- 단언은 **AssertJ 하나로** 통일해요. JUnit의 `assertEquals(기대, 실제)`는 순서를 바꿔 쓰기 쉬워요.
- 경계값은 매개변수 테스트로. 표처럼 읽혀서 빠진 경우가 눈에 보여요.
- `verify`는 되돌릴 수 없는 일에만. 조회를 `verify`하지 않아요.
- 테스트 메서드의 `private`은 금물이에요. JUnit 6은 **경고만 남기고 실행하지 않아요**.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 실행으로 확인 1 — `spy`에서 `given`이 진짜를 불러 버리는 이유 (펼치기)
> ```java
> List<String> list = spy(new ArrayList<>());
> given(list.get(5)).willReturn("x");          // IndexOutOfBoundsException
> willReturn("x").given(list).get(5);          // OK
> ```
> 자바는 인자를 먼저 계산해요. `given(…)`이 불리기 **전에** `list.get(5)`가 진짜로 실행돼요. 목이라면 `null`이 돌아올 뿐이지만 스파이는 진짜 메서드를 불러요. 순서를 뒤집은 `willReturn(…).given(list)`는 "다음 호출은 기록만 해"라고 먼저 말해 두는 방식이에요.
>
> 스파이가 필요하다면 클래스가 두 가지 일을 하고 있을 가능성이 높아요. 나누는 쪽을 먼저 생각해요.

> [!info]- 🔬 소스 코드로 확인 2 — 엄격한 스터빙은 언제 알려 주나 (펼치기)
> `PotentialStubbingProblem`은 **정한 곳과 불린 곳이 같은 소스 파일이면** 울리지 않아요. 테스트 안에서 직접 부른 것으로 보기 때문이에요. 처음 실험에서 서비스 클래스를 테스트 파일에 함께 적었더니 이 오류 대신 `NoSuchElementException`이 났고, 파일을 나누니 친절한 메시지가 나왔어요. 짧은 예제로 따라 해 볼 때 헷갈리기 쉬운 부분이에요.
>
> 📁 `org/mockito/internal/junit/DefaultStubbingLookupListener.java`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 JUnit 5에서 6으로
> | 버전 | 변화 | 할 일 |
> |---|---|---|
> | 5.13 | `@ParameterizedClass` | 클래스 단위 반복 |
> | **6.0** (2025-09) | Java 17, Kotlin 2.2 이상. Platform·Jupiter·Vintage가 **같은 버전 번호** | `junit-platform-*` 버전을 따로 적었다면 정리 |
> | 6.0 | Surefire 3.0 미만 지원 종료, `junit-platform-runner` 삭제 | 빌드 플러그인 확인 |
> | 6.0 | CSV 해석기 교체. `'foo'BAR`처럼 따옴표 뒤에 글자가 있으면 오류 | `@CsvSource`가 깨지면 이것부터 의심 |
> | 6.0 | 첫 실패에서 멈추기(`--fail-fast`), `@TestMethodOrder`가 `@Nested`에 상속 | |
> | **6.1** | `@DefaultLocale`, `@DefaultTimeZone`, `@SetSystemProperty` 내장 | JUnit Pioneer에서 옮기기 |

- 애노테이션 패키지는 여전히 `org.junit.jupiter.api`라서 5에서 6으로 올릴 때 테스트 코드는 대부분 그대로예요.
- Boot 4.0부터 JUnit 6이 기본이에요. `@MockBean`은 `@MockitoBean`으로 바뀌었어요([[11-05_테스트_대역_MockitoBean|11-05]]).

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - JUnit은 메서드마다 새 인스턴스.
> - `assertThat(…)` 뒤에 점이 없으면 확인하지 않은 거예요.
> - 금액은 `isEqualByComparingTo`.
> - 안 쓴 답, 다른 인자, 섞인 매처. Mockito의 세 가지 잔소리는 대개 옳아요.
> - 값 객체는 목이 아니라 진짜로.
> - 🔑 **한 문장 암기**: "**감독은 JUnit, 채점은 AssertJ, 배우는 Mockito.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[11-01_테스트_전략|11-01 테스트 전략]]
- 이 장을 기반으로 하는 개념: [[11-03_TestContext_프레임워크|11-03 컨텍스트 캐싱]], [[11-05_테스트_대역_MockitoBean|11-05 @MockitoBean]]

---

## 11. 🏋️ 연습 문제

**문제 1. (예측하기)** 결과는 통과일까요, 실패일까요?

```java
class CounterTest {
    int count = 0;
    @Test void first()  { count++; assertThat(count).isEqualTo(1); }
    @Test void second() { count++; assertThat(count).isEqualTo(1); }
}
```

> [!success]- 정답과 해설
> 둘 다 통과해요. 메서드마다 새 인스턴스라 `count`는 매번 0에서 시작해요. `static int count`였다면 나중에 실행된 쪽이 실패해요.

**문제 2. (고쳐 쓰기)** 실패 메시지가 `expected: true but was: false`뿐이에요. 고쳐 보세요.

```java
assertThat(orders.stream().anyMatch(o -> o.status().equals("PAID"))).isTrue();
```

> [!success]- 정답과 해설
> `assertThat(orders).extracting(Order::status).contains("PAID");`로 바꿔요. 실패하면 실제 상태 목록이 메시지에 나와서 디버거를 켤 필요가 없어요.

**문제 3. (설계)** `@BeforeEach`에 스터빙이 열두 줄 있고, 테스트마다 그중 두세 줄만 써요. 무슨 일이 생기고 어떻게 고칠까요?

> [!success]- 정답과 해설
> 모든 테스트에서 안 쓰인 스터빙이 생겨 `UnnecessaryStubbingException`이 나요. 급하게 `lenient()`를 붙이고 싶어지지만, 각 테스트에 필요한 두세 줄만 옮겨 적는 게 맞아요. 테스트 하나만 읽어도 조건이 다 보여요. 반복이 거슬리면 `latteExists()` 같은 이름의 작은 메서드로 묶어요.

---

## 12. 🎤 면접 질문

> [!question]- Q. JUnit은 왜 테스트 메서드마다 인스턴스를 새로 만드나요?
> 테스트 사이에 필드 상태가 공유되면 실행 순서에 따라 결과가 달라질 수 있기 때문입니다. 메서드마다 새 인스턴스를 만들어 독립성을 보장합니다. 준비 비용이 크면 PER_CLASS 생명주기로 바꿀 수 있지만 상태 초기화를 직접 책임져야 합니다.

> [!question]- Q. Mockito의 mock과 spy는 어떻게 다른가요?
> mock은 모든 메서드가 기본값을 반환하는 가짜 객체이고, spy는 실제 객체를 감싸 지정한 메서드만 바꿉니다. spy는 when 안의 호출이 실제로 실행되므로 doReturn이나 willReturn 형태로 스터빙해야 합니다.
> ↳ **꼬리 질문**: spy가 필요한 상황은 무엇을 뜻하나요? → 한 클래스가 여러 책임을 가진 신호일 수 있어, 바꿔야 하는 부분을 별도 의존성으로 분리하는 것을 먼저 검토합니다.

> [!question]- Q. 엄격한 스터빙(strict stubs)의 장점은 무엇인가요?
> 사용되지 않은 스터빙과 인자가 다른 호출을 테스트 실패로 알려 줍니다. 덕분에 테스트 코드에 불필요한 설정이 쌓이지 않고, 잘못된 인자로 기본값이 반환되어 엉뚱한 위치에서 실패하는 일을 막습니다. MockitoExtension을 사용하면 기본으로 적용됩니다.

---

## ✅ 셀프 체크

- [ ] 생명주기 메서드의 실행 순서를 적을 수 있다
- [ ] 매개변수 테스트를 세 가지 방식으로 쓸 수 있다
- [ ] 실패 메시지가 친절한 단언을 고를 수 있다
- [ ] Mockito 오류 세 가지의 원인을 안다

## 📚 참고 자료

- [JUnit 6.0.0 릴리스 노트](https://docs.junit.org/6.0.0/release-notes/) · [JUnit 6.1.0 릴리스 노트](https://docs.junit.org/6.1.0/release-notes.html)
- 실행 확인: `a2`(생명주기, 매개변수, 단언 실패 메시지, 목·스파이), `a3`(엄격한 스터빙, 6.1 기능, `@Timeout`, `private` 테스트), `mvnagent`(에이전트 설정 앞뒤 비교)
- `--fail-fast`와 CSV 오류는 릴리스 노트로만 확인했고 실행하지 않았어요

---

⬅️ 이전: [[11-01_테스트_전략|11-01 테스트 전략]] · 🗺 [[11-00_테스트_개요|파트 지도]] · ➡️ 다음: [[11-03_TestContext_프레임워크|11-03 Spring TestContext 프레임워크와 컨텍스트 캐싱]]
