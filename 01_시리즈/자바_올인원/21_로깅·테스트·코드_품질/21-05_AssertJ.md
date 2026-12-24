---
id: "21-05"
title: AssertJ
part: "[[21-00_로깅·테스트·코드_품질_지도]]"
level: 2
since: "AssertJ 1.0 (2013, FEST-Assert에서 갈라짐)"
checked_jdk: 25
status: review
prereq: ["[[21-04_JUnit_5·6]]", "[[09-09_고급_제네릭]]"]
aliases: [AssertJ, 유창한 단언, fluent assertion, assertThat, isEqualTo, as, describedAs, containsExactly, extracting, usingRecursiveComparison, assertThatThrownBy, SoftAssertions, 소프트 단언, Hamcrest, Matcher, MatcherAssert, Google Truth, 실패 메시지, CheckReturnValue, 자기 타입 제네릭, self type]
tags: [java/testing, level/2]
---

# 21-05. AssertJ — 실패했을 때 무엇이 틀렸는지 말해 주는 단언

> [!abstract] 🧭 이 노트의 자리
> **앞에서**(21-03·04) 테스트의 구조와 JUnit을 봤어요. 테스트가 실패하는 순간 개발자가 가장 먼저 보는 건 **실패 메시지**예요.
> **이 노트**에서는 같은 실패("장바구니에 '노트'가 없음")를 네 가지 단언으로 써 봤어요. `assertTrue`는 메시지가 **`null`** 한 단어였고, `assertEquals(true, …)`는 `expected:<true> but was:<false>`, Hamcrest는 "노트를 포함한 컬렉션을 기대했는데 책·펜이었다"까지 말해 줬어요. AssertJ의 설계를 **직접 만든 미니 AssertJ**로 뜯어보고, 진짜 AssertJ 3.27.7로 같은 결과가 나오는지 확인했어요. 자기 타입 제네릭으로 `.isNotNull().startsWith("A-").contains("17")`처럼 이어 썼고, AssertJ의 대표 함정 두 가지도 그대로 나왔어요. 단언 없이 `assertThat(x)`만 쓰면 **조용히 통과**했고, `as("설명")`을 단언 **뒤에** 붙이면 설명이 사라졌어요. 소프트 단언은 틀린 두 필드를 한꺼번에 보고했어요.
> **다음**은 진짜 의존성을 대신하는 가짜들이에요: [[21-06_Mockito와_테스트_더블|21-06 Mockito와 테스트 더블]]
>
> **본편** 약 25분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2

## 1. 한 문장으로, 그리고 비유

> **AssertJ는 `assertThat(실제값)`으로 시작해 `.isEqualTo(기대값)`, `.containsExactly(…)`처럼 영어 문장처럼 이어 쓰는 단언 라이브러리예요. 타입마다 알맞은 단언 메서드를 IDE 자동 완성으로 보여 주고, 실패하면 "무엇을 기대했고 실제로는 무엇이었는지"를 타입에 맞게 자세히 말해 줘요.**

> [!tip] 🏭 자바 공장 비유 — 검사 기록지의 양식
> 검사원이 "불합격" 도장만 찍은 기록지(`assertTrue` → `null`)를 받으면, 무엇이 문제인지 다시 재 봐야 해요. 좋은 기록지는 "**길이 10.0 mm 기대, 실측 10.3 mm**, 허용 오차 0.1 mm"처럼 적혀 있어요.
> - AssertJ는 검사 대상의 **종류에 맞는 양식**을 꺼내 줘요. 볼트에는 길이·나사산 칸이, 상자에는 수량·순서 칸이 있는 양식이요(`String`에는 `startsWith`, `List`에는 `containsExactly`).
> - 양식 맨 위에 **무엇을 검사하는지 이름**(`as("결제 금액")`)을 먼저 적어요.
>
> **비유가 깨지는 지점**: 진짜 검사원은 양식을 꺼냈으면 뭔가 적어요. AssertJ는 양식만 꺼내고(`assertThat(x)`) 아무 칸도 안 채우면 **검사를 안 한 것**인데도 합격으로 처리돼요(실측). 그리고 검사 결과를 다 적은 **다음에** 이름을 붙이면, 그 이름은 이미 제출된 기록지에 반영되지 않아요(실측).

## 2. 실패 메시지가 전부다

장바구니가 `["책", "펜"]`인데 "노트"가 있다고 기대한 테스트를 네 가지로 썼어요.

```text
① 같은 실패, 네 가지 단언                                                           (실측)
JUnit assertTrue(cart.contains("노트"))         : null
JUnit assertEquals(true, cart.contains("노트")) : expected:<true> but was:<false>
Hamcrest assertThat(cart, hasItem("노트"))      : Expected: a collection containing "노트"
                                                       but: was "책", was "펜"
미니 AssertJ assertThat(cart).containsExactly("책", "펜", "노트")
                                                : expected exactly (in order):
                                                   [책, 펜, 노트]
                                                  but was:
                                                   [책, 펜]
```

- `assertTrue(조건)`은 조건이 `false`였다는 것 말고는 아무것도 몰라요. 단언 메서드에 **값이 아니라 판정 결과**를 넘겼으니까요. 실패하면 메시지는 `null`, 장바구니에 뭐가 들어 있었는지 알려면 디버거를 켜야 해요.
- `assertEquals(true, …)`도 마찬가지예요. `true`와 `false`를 비교했다는 것만 알려 줘요.
- Hamcrest와 AssertJ는 **실제값 자체**를 받고, "무엇을 기대하는지"를 단언(매처·메서드)이 알고 있어요. 그래서 실패할 때 기대와 실제를 그 타입에 맞는 모양으로 보여 줄 수 있어요.

원칙은 하나예요. **단언에 판정 결과(`boolean`)를 넘기지 말고, 실제값을 넘기세요.** CI에서 테스트가 실패했을 때 로그 한 줄만 보고 원인을 짐작할 수 있느냐가 단언의 품질이에요.

**핵심 정리** — `assertTrue(조건)`의 실패 메시지는 `null`이었어요(실측). 실제값을 단언에 넘겨야 기대·실제를 보여 줘요(실측 Hamcrest·AssertJ식).

## 3. AssertJ 문법 한눈에

```java
import static org.assertj.core.api.Assertions.*;

assertThat(order.id()).isNotNull().startsWith("A-").hasSize(4);              // 문자열
assertThat(order.amount()).as("결제 금액").isBetween(1L, 5_000L);            // 설명은 단언 앞에
assertThat(cart).hasSize(2).containsExactly("책", "펜");                     // 순서까지
assertThat(cart).containsExactlyInAnyOrder("펜", "책");                      // 순서 무관
assertThat(orders).extracting(Order::status).containsOnly("PAID");           // 필드만 뽑아서
assertThat(orders).filteredOn(o -> o.amount() > 100).hasSize(2);             // 거른 뒤
assertThat(0.1 + 0.2).isCloseTo(0.3, within(1e-9));                          // 실수는 오차 범위로 (03-07)
assertThat(actualDto).usingRecursiveComparison().ignoringFields("id").isEqualTo(expectedDto);   // equals 없이 필드별

assertThatThrownBy(() -> calc.finalPrice(-1, false))                          // 예외
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("0 이상");
assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> stock.take(99));

SoftAssertions.assertSoftly(softly -> {                                      // 모아서 한꺼번에 (5절)
    softly.assertThat(order.id()).isEqualTo("A-18");
    softly.assertThat(order.amount()).isEqualTo(9_500L);
});
```

진짜 AssertJ의 실패 메시지는 이렇게 생겼어요. 2절의 `null` 한 단어와 비교해 보세요.

```text
⑦ AssertJ 3.27.7의 실패 메시지                                               (실측)
assertThat(cart).containsExactly("책", "노트")
    Expecting actual:
      ["책", "펜"]
    to contain exactly (and in same order):
      ["책", "노트"]
    but some elements were not found:
      ["노트"]                                   ← 빠진 것
    and others were not expected:
      ["펜"]                                     ← 남는 것
assertThat(orders).extracting(Order::status).containsOnly("PAID")
    … but the following element(s) were unexpected:
      ["CANCELLED"]
assertThat(order.amount()).as("결제 금액").isBetween(1L, 5_000L)
    [결제 금액]
    Expecting actual:
      9000L
    to be between:
      [1L, 5000L]
```

- **읽는 순서가 문장 순서예요.** `assertEquals(기대, 실제)`는 인자 순서를 헷갈리기 쉬웠지만(21-03), `assertThat(실제).isEqualTo(기대)`는 헷갈릴 수가 없어요. 21-04 🔮의 "메시지 위치" 함정도 없고요.
- **타입이 단언을 고른다.** `assertThat`은 오버로드가 **101개**라(3.27.7에서 센 값), 넘긴 값의 타입에 맞는 단언 객체(`StringAssert`, `ListAssert`, `OptionalAssert`, `LocalDateAssert`…)를 돌려줘요. IDE에서 `.`을 찍으면 그 타입에 쓸 수 있는 단언만 보여요.
- `isEqualTo`는 `equals`, `isSameAs`는 `==`(같은 객체)예요. `equals`가 없는 DTO를 필드별로 비교하려면 `usingRecursiveComparison()`을 써요. 다르면 **어느 필드가** 다른지 짚어 줘요. 단, 필드가 `BigDecimal` 같은 JDK 타입이면 그 타입의 `equals`로 비교해서 `1.0`과 `1.00`을 다르다고 봐요.

  ```text
  assertThat(a).usingRecursiveComparison().isEqualTo(c)   → 다른 곳 2개             (실측)
      field/property 'name' differ:   actual "책",  expected "펜"
      field/property 'price' differ:  actual 1.0,   expected 1.00      ← 값은 같은데 다르다고 나옴
  ```

  이럴 땐 `.withComparatorForType(BigDecimal::compareTo, BigDecimal.class)`로 비교 방법을 바꿔 줘요. 그러자 다른 곳이 `name` 하나로 줄었어요(실측).
- 실수는 `isEqualTo`로 비교하지 마세요. `0.1 + 0.2`는 `0.3`이 아니에요(03-07). `isCloseTo(…, within(오차))`나, 돈이면 `BigDecimal`의 `isEqualByComparingTo`를 써요(`BigDecimal("1.0")`과 `"1.00"`은 `equals`로 다름, 07-13).

**핵심 정리** — `assertThat(실제)` → 타입별 단언 → `.isEqualTo(기대)`. 설명은 `as()`로 앞에, 실수는 오차로, `equals` 없는 객체는 재귀 비교로, 예외는 `assertThatThrownBy`로.

## 4. 이어 쓰기의 비밀 — 자기 타입 제네릭

`assertThat(id).isNotNull().startsWith("A-")`에서 `isNotNull()`은 모든 단언의 공통 부모에 있는 메서드인데, 그 반환값에 `String` 전용인 `startsWith`를 이어 부를 수 있어요. 공통 부모가 **자기 하위 타입을 반환 타입으로** 알고 있어서예요. 미니 AssertJ로 같은 구조를 만들었어요.

```java
// SELF = "나를 상속한 구체 타입" — AssertJ의 AbstractAssert<SELF, ACTUAL>와 같은 모양
static abstract class AbstractAssert<SELF extends AbstractAssert<SELF, A>, A> {
    final A actual;
    @SuppressWarnings("unchecked") final SELF self = (SELF) this;
    SELF as(String d) { description = d; return self; }
    SELF isNotNull() { if (actual == null) fail("expected: not null"); return self; }
    SELF isEqualTo(Object expected) { … return self; }
}
static final class StringAssert extends AbstractAssert<StringAssert, String> {
    StringAssert startsWith(String p) { … return this; }
}
static StringAssert assertThat(String a) { return new StringAssert(a); }
```

```text
② 체이닝                                                                  (실측)
assertThat(o.id()).isNotNull().startsWith("A-").contains("17")      → (통과)
assertThat(o.amount()).as("결제 금액").isBetween(1, 5_000)          → [결제 금액] expected 9000 to be between [1, 5000]
```

`isNotNull()`의 반환 타입이 `SELF`, 즉 `StringAssert`라서 다음에 `startsWith`가 보여요. 이 "자기 타입을 타입 매개변수로 받는" 모양(F-bounded 제네릭)은 `Enum<E extends Enum<E>>`, `Comparable<T>`와 같은 발상이에요(09-09 재귀적 타입 바운드). 빌더 패턴에서 상속한 빌더가 부모의 메서드를 이어 쓸 때도 같은 기법을 써요.

**핵심 정리** — 공통 단언이 `SELF`(하위 타입)를 돌려줘서 타입별 단언을 이어 쓸 수 있어요(실측 체이닝). `Enum<E extends Enum<E>>`와 같은 자기 타입 제네릭이에요.

## 5. 함정 두 개, 도구 두 개

```text
③ 함정                                                                       (실측)
단언 없는 assertThat(o.status())     : (통과)                        ← 아무것도 검사 안 함
as()를 단언 뒤에 붙이면              : expected: "REFUNDED" but was: "PAID"
as()를 단언 앞에 붙이면              : [주문 상태] expected: "REFUNDED" but was: "PAID"

④ 소프트 단언 — 세 필드 중 둘이 틀림
일반(첫 실패에서 멈춤): [id] expected: "A-18" but was: "A-17"
소프트(모아서 보고):    2 개 실패: [id] expected: "A-18" but was: "A-17" --- [amount] expected: 9500 but was: 9000

⑤ extracting — 주문 목록에서 상태만 뽑아 비교
expected exactly (in order): [PAID, PAID, PAID] but was: [PAID, CANCELLED, PAID]
```

- **단언 없는 `assertThat`.** `assertThat(x)`는 단언 객체를 **만들기만** 해요. 그 뒤에 `.isEqualTo(…)` 같은 메서드를 부르지 않으면 아무것도 검사하지 않고 테스트는 초록불이에요. 리팩터링하다 줄을 지우거나 자동 완성을 덜 써서 흔히 생겨요. 진짜 AssertJ로 해도 똑같이 통과했어요(실측). 대신 AssertJ는 `Assertions` 클래스에 `@CheckReturnValue`를 달아 두어서(3.27.7의 클래스 파일에서 확인), SpotBugs·Error Prone(21-10)이 "반환값을 버렸다"고 경고해 줘요. 정적 분석을 켜 두는 이유예요.
- **늦게 붙인 `as()`.** 단언은 호출되는 **순간** 판정하고 실패하면 바로 예외를 던져요. 그 뒤에 붙은 `as("주문 상태")`는 실행될 기회조차 없어요(성공했다면 이미 판정이 끝난 뒤라 쓸모가 없고요). `as()`는 반드시 단언 **앞**에 써요.
- **소프트 단언**은 실패해도 멈추지 않고 모았다가 마지막에 한꺼번에 보고해요. 한 객체의 여러 필드, 응답 하나의 여러 속성을 볼 때 "고치고 돌리고 다음 실패 보고"를 반복하지 않게 해 줘요. JUnit의 `assertAll`(21-04)과 같은 목적이에요. 주의할 점이 하나 있어요. `new SoftAssertions()`를 직접 만들어 쓰면 마지막에 **`assertAll()`을 꼭 불러야** 해요. 빠뜨리면 실패를 모아만 두고 테스트는 통과해요(실측). `assertSoftly(softly -> …)`는 끝에서 알아서 불러 주니 이쪽을 쓰세요. 단, 앞의 단언이 실패하면 뒤가 의미 없는 경우(`isNotNull` 다음 필드 접근)엔 쓰지 마세요.
- **`extracting`은** 목록에서 비교할 필드만 뽑아요. 객체 전체를 비교하면 실패 메시지에 모든 필드가 쏟아져 나와 무엇이 다른지 찾기 어려워요. 상태만 보면 `CANCELLED` 하나가 바로 보여요.

**핵심 정리** — `assertThat`만 쓰고 단언을 안 부르면 조용히 통과(실측) → 정적 분석으로 막기. `as()`는 단언 앞에(실측). 여러 필드는 소프트 단언(실측 2개 동시 보고), 목록은 `extracting`(실측).

## 6. Hamcrest — 조합하는 매처

AssertJ 이전부터 쓰인 **Hamcrest**는 "기대 조건"을 **매처 객체**로 만들어 조합해요. JUnit 4와 함께 쓰여 왔고, 이 환경에 있어서 직접 돌렸어요(퀴즈 2).

```java
import static org.hamcrest.CoreMatchers.*;
import static org.hamcrest.MatcherAssert.assertThat;

assertThat(id, both(startsWith("A-")).and(endsWith("7")));
assertThat(nums, hasItems(1, 2));
assertThat(id, anyOf(nullValue(), containsString("-1")));
```

- 매처는 값이라서 **조합**(`both…and`, `anyOf`, `not`)하거나 직접 만들어 재사용하기 좋아요. Mockito의 인자 매처, REST Assured의 응답 검사가 Hamcrest 매처를 받아요.
- JUnit 4.13은 자기 `Assert.assertThat`을 폐기 예고하고 Hamcrest의 `MatcherAssert.assertThat`을 쓰라고 해요(실습 컴파일에서 경고가 났어요). Jupiter에는 `assertThat`이 아예 없어요. AssertJ나 Hamcrest를 함께 쓰라는 뜻이에요.
- 단점은 자동 완성이에요. `assertThat(x, ` 다음에 올 매처는 타입이 아니라 **정적 import**로 찾아야 해서, 어떤 매처가 있는지 외워야 해요. AssertJ가 인기를 얻은 가장 큰 이유가 이거예요. 구글의 **Truth**도 AssertJ와 같은 "`assertThat(실제).메서드`" 스타일이에요.

**핵심 정리** — Hamcrest는 매처를 조합하는 방식(실측), AssertJ는 타입별 메서드를 이어 쓰는 방식. 새 프로젝트는 자동 완성이 되는 AssertJ가 일반적이고, 매처를 받는 API(Mockito 등)엔 Hamcrest가 남아 있어요.

> [!example]- 🔮 예측해 보기: 주문 금액을 확인하는 테스트 `assertThat(order.amount(), is(9000))`이 실패하는데, 메시지가 `Expected: is <9000> but: was <9000L>`이에요. 9000과 9000이 다르다니, 무슨 일일까요? (클릭해서 정답 확인)
> **정답**: `order.amount()`는 `long`이라 박싱하면 `Long`, `9000`은 `int`라 박싱하면 `Integer`예요. `is(9000)`은 `equals`로 비교하는데 `Long.equals(Integer)`는 **타입이 달라 항상 `false`예요**(07-11). 메시지의 `9000L`의 `L`이 그 힌트예요(퀴즈 2의 6번과 같은 상황). ① `is(9000L)`로 기대값을 `long`으로 쓰거나, ② AssertJ라면 `assertThat(order.amount()).isEqualTo(9000)`처럼 써도 `LongAssert`가 `long`끼리 비교해 줘서 통과해요(실측, AssertJ 3.27.7).
> **흔한 오해**: "숫자는 숫자끼리 같으면 같다" — 박싱된 래퍼의 `equals`는 **타입까지** 같아야 해요. `Integer.valueOf(1).equals(Long.valueOf(1))`은 `false`예요.
> **더 생각해 보기**: 컴파일러가 이걸 왜 못 막았을까요? Hamcrest의 `assertThat(T actual, Matcher<? super T>)`에서 `T`가 `Object`로 추론되면 `Matcher<Integer>`도 들어갈 수 있어요(09장 타입 추론). 타입이 넓어지는 곳에서 이런 실수가 숨어요.

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 단언의 품질 = 실패 메시지 · `assertTrue(조건)` → `null`(실측) · 판정 결과가 아니라 실제값을 넘기기
> 2. AssertJ: `assertThat(실제)` → 타입별 단언 → `.isEqualTo(기대)` · 문장 순서라 인자 순서 헷갈림 없음
> 3. 자주 쓰는 것: `containsExactly`·`InAnyOrder`, `extracting`, `filteredOn`, `isCloseTo(within)`, `usingRecursiveComparison`, `assertThatThrownBy`
> 4. 이어 쓰기 = 자기 타입 제네릭 `AbstractAssert<SELF, ACTUAL>`(실측 미니 AssertJ)
> 5. 함정: 단언 없는 `assertThat`은 조용히 통과(실측) → `@CheckReturnValue` + 정적 분석 · `as()`는 단언 앞에(실측)
> 6. 소프트 단언은 실패를 모아 한꺼번에(실측) · `extracting`으로 비교 대상 줄이기(실측)
> 7. Hamcrest: 매처 조합(실측), JUnit 4.13 `Assert.assertThat` 폐기 → `MatcherAssert` · `Long` vs `Integer` `equals` 함정(실측)

## 8. ✅ 스스로 설명해 보기

- [ ] `assertTrue(조건)`보다 `assertThat(실제).…`가 나은 이유를 실패 메시지로 설명할 수 있다
- [ ] AssertJ의 이어 쓰기가 가능한 이유(자기 타입 제네릭)를 말할 수 있다
- [ ] AssertJ의 두 가지 함정과 막는 법을 말할 수 있다
- [ ] 소프트 단언을 쓰기 좋은 경우와 쓰면 안 되는 경우를 말할 수 있다
- [ ] Hamcrest와 AssertJ의 차이를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. `assertThat(result);`처럼 단언 메서드를 부르지 않으면 AssertJ는 `result`가 `null`이 아닌지 기본으로 확인한다
> B. `assertThat(x).isEqualTo(y).as("설명")`의 `as`는 실패 메시지에 반영되지 않는다
> C. `assertThat(0.1 + 0.2).isEqualTo(0.3)`은 통과한다
> D. 소프트 단언은 여러 단언의 실패를 모아 마지막에 한꺼번에 보고한다
> E. `usingRecursiveComparison()`은 `equals`를 구현하지 않은 객체도 필드별로 비교할 수 있게 해 준다
> **정답**: B, D, E
> **해설**: 단언 없는 `assertThat`은 아무것도 검사하지 않아요(A, 실측 통과). `0.1 + 0.2`는 `0.30000000000000004`라 `isEqualTo(0.3)`은 실패해요(C, 03-07). `isCloseTo(0.3, within(…))`를 써요.

> [!example]- 🧩 퀴즈 2: Hamcrest 1.3으로 실행했어요(`java -cp hamcrest-core-1.3.jar Quiz.java`). 출력 여섯 줄은? (클릭해서 정답 확인)
> ```java
> import org.hamcrest.Matcher;
>
> import java.util.*;
>
> import static org.hamcrest.CoreMatchers.*;
> import static org.hamcrest.MatcherAssert.assertThat;
>
> // 실행: java -cp "hamcrest-core-1.3.jar" Quiz.java
> public class Quiz {
>     static <T> void check(String label, T actual, Matcher<? super T> m) {
>         try { assertThat(actual, m); System.out.println(label + " 통과"); }
>         catch (AssertionError e) { System.out.println(label + " 실패:" + e.getMessage().replace("\n", "|")); }
>     }
>
>     @SuppressWarnings("unchecked")
>     public static void main(String[] args) {
>         String id = "A-17";
>         List<Integer> nums = List.of(3, 1, 2);
>         check("1", id, both(startsWith("A-")).and(endsWith("7")));
>         check("2", nums, hasItems(1, 2));
>         check("3", nums, is(Arrays.asList(1, 2, 3)));
>         check("4", id, anyOf(nullValue(), containsString("-1")));
>         check("5", new String("A-17"), not(sameInstance(id)));
>         check("6", 9000L, is(9000));
>     }
> }
> ```
> **정답**:
> ```text
> 1 통과
> 2 통과
> 3 실패:|Expected: is <[1, 2, 3]>|     but: was <[3, 1, 2]>
> 4 통과
> 5 통과
> 6 실패:|Expected: is <9000>|     but: was <9000L>
> ```
> **해설**: 1은 "A-"로 시작하고 "7"로 끝나서 통과. 2의 `hasItems`는 순서와 상관없이 "이것들을 포함하는가"라 통과. 3의 `is(리스트)`는 `equals`라 **순서까지** 같아야 해서 `[3, 1, 2]`는 실패(순서 무관하게 보려면 Hamcrest 라이브러리의 `containsInAnyOrder`, AssertJ의 `containsExactlyInAnyOrder`). 4는 `anyOf`라 하나만 맞아도 통과("-1"이 들어 있음). 5의 `new String`은 내용은 같아도 다른 객체라 `not(sameInstance)`가 통과(07장 문자열 상수 풀). 6은 `Long` 9000과 `Integer` 9000의 `equals`가 `false`라 실패하고, 메시지의 `9000L`이 힌트예요(🔮). 기본 세 번, Serial·Parallel·ZGC·`-Xint`로 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[21-06_Mockito와_테스트_더블|21-06 Mockito와 테스트 더블]] — DB·외부 API 대신 넣는 가짜들(스텁·목·스파이·페이크)과, Mockito가 그걸 만드는 원리를 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(실패 메시지가 만들어지는 곳, 소프트 단언의 수집, `@CheckReturnValue`) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/21-05/` (`AssertLab.java` — ① 네 가지 단언의 실패 메시지, ② 미니 AssertJ 체이닝, ③ 함정 두 가지, ④ 소프트 단언, ⑤ `extracting` / `assertj/` 진짜 AssertJ 3.27.7 실습 ⑥~⑨ / 퀴즈 확인 `quiz/Quiz.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/21-05
> java -cp "<junit-4.13.2.jar>:<hamcrest-core-1.3.jar>" -Dstdout.encoding=UTF-8 AssertLab.java
> java -cp "<hamcrest-core-1.3.jar>" -Dstdout.encoding=UTF-8 quiz/Quiz.java
>
> cd assertj                                          # 진짜 AssertJ 3.27.7 (Maven, 인터넷 필요)
> mvn -q test-compile exec:exec                       # ⑥ 문법 ⑦ 실패 메시지 ⑧ 재귀 비교 ⑨ 함정과 소프트 단언
> ```
> **변형 과제**
> 1. 미니 AssertJ에 `OptionalAssert`를 추가해 `assertThat(opt).isPresent().hasValue("A-17")`을 지원해 보세요. `isPresent()`의 반환 타입이 `SELF`여야 `hasValue`가 이어지는지 확인해요.
> 2. 미니 `ListAssert.containsExactly`의 실패 메시지를 AssertJ처럼 "빠진 것: [노트], 남는 것: []"까지 보여 주게 고쳐 보세요. 좋은 실패 메시지를 만드는 데 얼마나 많은 코드가 드는지 느낄 수 있어요.
> 3. `assertj/`의 ⑧에서 재귀 비교에 `Dto`에 `double` 필드를 하나 더하고 `0.1 + 0.2`와 `0.3`을 넣어 보세요. 재귀 비교는 둘을 같다고 볼까요? 출력의 `DoubleComparator[precision=1.0E-15]` 줄이 힌트예요.
> 4. 퀴즈의 6번을 `is(9000L)`로 고치고, `check("7", 9000L, equalTo((Object) 9000))`도 넣어 보세요. 왜 컴파일러가 막지 못하나요?

### 🔬 내부 동작

#### 실패 메시지는 어디서 만들어지나

AssertJ의 단언 메서드는 판정이 틀리면 `Failures`가 `ErrorMessageFactory`(예: `ShouldContainExactly`)로 메시지를 만들어 예외를 던져요. 메시지 안의 값 표현은 `Representation`이 맡아서, 문자열엔 따옴표, 배열·컬렉션은 펼쳐서, 날짜는 ISO 형식으로 보여 줘요(`Assertions.useRepresentation`으로 바꿀 수 있어요). 기대·실제가 단순한 값이면 `org.opentest4j.AssertionFailedError`(21-04)에 둘을 담아 던져서, IDE가 "비교" 창을 띄울 수 있어요. 결국 "좋은 실패 메시지"는 라이브러리가 타입마다 미리 써 둔 수백 개의 메시지 양식이에요(변형 과제 2).

#### 소프트 단언은 어떻게 모으나

`SoftAssertions`는 `assertThat`이 돌려주는 단언 객체를 **프록시**(19-05의 동적 프록시와 같은 발상, AssertJ는 ByteBuddy로 클래스를 만듦)로 감싸요. 프록시는 단언 메서드 호출을 가로채 `AssertionError`를 잡아 목록에 넣고, 호출이 끝난 척 돌려줘요. `assertAll()`(또는 `assertSoftly` 람다의 끝)에서 모은 오류를 하나의 `AssertJMultipleFailuresError`로 던져요. 미니 구현(`Soft.check`)은 이걸 람다로 단순화한 거예요.

#### `@CheckReturnValue`와 정적 분석

AssertJ는 `assertThat`과 단언 클래스에 `@CheckReturnValue`를 붙여 둬요. 이 애너테이션 자체는 아무 일도 안 하지만, SpotBugs(`RV_RETURN_VALUE_IGNORED`)와 Error Prone(`CheckReturnValue`)이 "반환값을 쓰지 않았다"를 오류·경고로 잡아요(21-10). 단언 없는 `assertThat(x);`는 반환값(단언 객체)을 버리는 문장이라 여기에 걸려요. 런타임에는 막을 방법이 없어서(객체를 만들기만 했을 뿐 잘못한 건 없으니까요) 정적 분석이 유일한 방어선이에요.

### 🕰️ 버전별 변화

| 시기 | 변화 | 근거 |
|---|---|---|
| 2006~ | Hamcrest — 매처 라이브러리, JUnit 4.4부터 `assertThat` | |
| 2007~ | FEST-Assert — 유창한 단언의 원조 | |
| 2013 | AssertJ — FEST-Assert 2.x에서 갈라져 나옴 | |
| 2016~ | AssertJ 3.x — Java 8 람다(`assertThatThrownBy`, `extracting(Order::status)`) | |
| 2019 | Hamcrest 2.1 — 여러 jar를 `org.hamcrest:hamcrest` 하나로 | |
| 2020 | JUnit 4.13 — `Assert.assertThat` 폐기 예고(→ `MatcherAssert.assertThat`) | 실습 컴파일 경고 |
| 2020~ | AssertJ `usingRecursiveComparison` 정식, `SoftAssertionsExtension`(JUnit 5) | |

### 🔁 다른 언어로 치면

- **JavaScript(Jest)**: `expect(actual).toEqual(expected)` — AssertJ와 같은 "실제값 먼저, 단언은 메서드" 스타일이에요. 객체 비교 실패 시 차이를 색으로 보여 주는 것까지 닮았어요.
- **Python(pytest)**: 평범한 `assert a == b`를 쓰지만, pytest가 바이트코드를 고쳐서 실패 시 양쪽 값과 차이를 자세히 보여 줘요. 단언 라이브러리 없이 좋은 메시지를 얻는 방법이에요.
- **Kotlin**: Kotest·Strikt 같은 라이브러리가 `actual shouldBe expected`처럼 중위 함수로 더 문장 같은 단언을 써요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "단언은 통과만 하면 어떻게 쓰든 같다"
> **사실**: 실패했을 때가 단언의 존재 이유예요. `assertTrue`는 실패 메시지가 `null`이었어요(실측).

> [!bug] 🙅 흔한 오해: "`assertThat(x)`를 쓰면 무언가 확인된다"
> **사실**: 단언 메서드를 이어 부르지 않으면 아무것도 확인하지 않고 통과해요(실측). 정적 분석으로 막으세요.

> [!bug] 🙅 흔한 오해: "`as()`는 아무 데나 붙여도 된다"
> **사실**: 단언이 판정하기 **전에** 붙어야 해요. 뒤에 붙이면 반영되지 않아요(실측).

### 🏭 20년차 실무 노트

- **한 프로젝트엔 단언 스타일 하나.** JUnit 단언, Hamcrest, AssertJ가 섞이면 읽는 사람이 세 문법을 오가야 해요. 새 프로젝트면 AssertJ로 통일하고, 정적 import 자동 완성을 IDE에 등록해 두세요.
- **도메인 단언을 만들어 쓰세요.** `assertThat(order).isPaid().hasTotal(9_000)`처럼 도메인 단어로 된 단언(AssertJ의 사용자 정의 단언, 또는 도우미 메서드)은 테스트를 명세처럼 읽히게 해요. 실패 메시지도 도메인 말로 나와요.
- **테스트 실패 메시지를 PR 리뷰에서 보세요.** 일부러 틀리게 고쳐 실패 메시지가 원인을 말해 주는지 확인하는 습관이, 6개월 뒤 새벽의 CI 실패를 빨리 끝내 줘요.

> [!danger] 🔥 실무 사고 — 리팩터링 후 테스트 80개가 아무것도 확인하지 않았어요
> **증상**: 응답 DTO를 바꾸는 큰 리팩터링 뒤, 일부러 넣은 버그(금액 필드를 0으로)가 테스트를 모두 통과했어요.
> **원인**: 리팩터링 중 IDE의 "사용하지 않는 코드 정리"와 손 편집이 섞이면서, 여러 테스트에서 `assertThat(response.amount()).isEqualTo(9_000);`의 뒤쪽이 지워지고 `assertThat(response.amount());`만 남았어요. 문법적으로 완전한 문장이라 컴파일도 됐고, 단언을 부르지 않으니 모두 통과했어요(5절 실측). 정적 분석은 테스트 소스에 꺼져 있었어요.
> **해결**: Error Prone의 `CheckReturnValue` 검사를 테스트 소스에도 켜자 80여 군데가 한 번에 드러났어요. 단언을 복구하자 그중 몇 개는 실제로 실패했어요. 리팩터링 사이에 생긴 진짜 버그였어요. 이후 "테스트 소스에도 정적 분석"을 빌드 기본값으로 바꿨어요.
> **교훈**: 테스트 코드도 정적 분석 대상이에요. 그리고 "모든 테스트 통과"가 버그를 못 잡았다면, 테스트가 정말 무언가를 확인하는지부터 의심하세요(21-09 뮤테이션 테스트).

### 🎤 면접 포인트

> [!question]- Q. AssertJ를 쓰는 이유는 무엇인가요?
> **답변 뼈대**: 가장 큰 이유는 실패 메시지와 가독성입니다. `assertTrue(list.contains(x))`처럼 판정 결과를 넘기면 실패해도 무엇이 들어 있었는지 알 수 없지만, AssertJ는 `assertThat(list).contains(x)`처럼 실제값을 넘기므로 기대와 실제를 타입에 맞게 보여 줍니다. `assertThat(실제).isEqualTo(기대)`처럼 문장 순서로 읽혀 인자 순서를 헷갈리지 않고, 타입별로 알맞은 단언이 IDE 자동 완성으로 나옵니다. 컬렉션의 `containsExactly`, 필드를 뽑는 `extracting`, `equals` 없이 필드별로 비교하는 `usingRecursiveComparison`, 예외를 다루는 `assertThatThrownBy`, 여러 실패를 모으는 소프트 단언도 유용합니다. 주의할 점은 `assertThat`만 쓰고 단언 메서드를 부르지 않으면 아무것도 확인하지 않는다는 것과, `as()` 설명은 단언 앞에 붙여야 한다는 것입니다.
> **꼬리 질문** → "AssertJ의 체이닝은 어떻게 구현돼 있나요?" → 공통 부모 `AbstractAssert<SELF, ACTUAL>`가 자기 하위 타입을 `SELF`로 받아, 공통 메서드가 `SELF`를 반환하게 합니다. 그래서 공통 메서드 다음에도 하위 타입 전용 메서드를 이어 부를 수 있습니다. `Enum<E extends Enum<E>>`와 같은 자기 타입 제네릭입니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4.1, JUnit 4.13.2·hamcrest-core 1.3 — 설치된 Gradle 8.14.3의 `lib`, 리눅스 6.18): `AssertLab.java`(① `assertTrue`·`assertEquals`·Hamcrest·미니 AssertJ의 실패 메시지, ② 자기 타입 제네릭 체이닝, ③ 단언 없는 `assertThat`·늦은 `as()`, ④ 소프트 단언, ⑤ `extracting`, `Assert.assertThat` 폐기 경고), 퀴즈 2(기본 세 번 + Serial·Parallel·ZGC·`-Xint` 동일). 미니 AssertJ는 AssertJ의 설계(`AbstractAssert<SELF, ACTUAL>`, `as`, 소프트 단언)를 따라 직접 만든 것
- 실행 확인(2026-12-23, JDK 25.0.5.1, AssertJ 3.27.7, 두 번 실행해 출력 동일): `assertj/`의 `AssertjLab`(⑥ 3절 문법, ⑦ `as()`·`containsExactly`·`extracting`·예외·실수의 실패 메시지, ⑧ 재귀 비교와 `BigDecimal`, ⑨ 단언 없는 `assertThat`·소프트 단언·`assertAll()` 누락, `assertThat` 오버로드 수), `javap`로 본 `Assertions`의 `@CheckReturnValue`
- AssertJ 공식 문서(Core assertions guide, Soft assertions, Recursive comparison, `@CheckReturnValue`), Hamcrest 문서, JUnit 4.13 릴리스 노트(`Assert.assertThat` 폐기)
