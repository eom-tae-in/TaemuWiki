---
id: "11-17"
title: Optional 제대로 쓰기
part: "[[11-00_람다와_스트림_지도]]"
level: 2
since: "8"
checked_jdk: 25
status: review
prereq: ["[[06-10_NullPointerException_정복]]", "[[11-07_함수_합성과_고차_함수]]", "[[11-11_최종_연산_총정리]]"]
aliases: [Optional, 옵셔널, Optional.of, Optional.ofNullable, Optional.empty, orElse, orElseGet, orElseThrow, get, isPresent, isEmpty, ifPresent, ifPresentOrElse, Optional.or, Optional.stream, Optional.map, Optional.flatMap, Optional.filter, OptionalInt, OptionalDouble, "No value present", 값 기반 클래스, value-based class, Optional 안티패턴, Optional 필드, Optional 매개변수, "NotSerializableException: java.util.Optional", "orElse vs orElseGet"]
tags: [java/stream, java/null, level/2, interview]
---

# 11-17. Optional 제대로 쓰기 — "없을 수도 있음"을 타입으로

> [!abstract] 🧭 이 노트의 자리
> **앞에서** `findFirst`·`max`·`reduce(합치기)`가 결과를 `Optional`로 돌려주는 걸 봤어요(11-11). 그리고 NPE를 줄이는 전략으로 "없을 수 있는 단일 값은 `Optional`로 돌려준다"고 했죠(06-10).
> **이 노트**는 `Optional`을 **제대로** 쓰는 법을 정리해요. 만들기(`of`·`ofNullable`·`empty`), 꺼내기(`orElse`·`orElseGet`·`orElseThrow`), 이어 쓰기(`map`·`flatMap`·`filter`·`or`)를 실험으로 확인하고, 실무에서 가장 흔한 실수인 **`orElse` vs `orElseGet`** 의 차이를 호출 횟수로 보여 줘요. 그리고 `Optional`을 필드·매개변수·컬렉션에 쓰면 안 되는 이유를 직렬화 실패와 할당 비용으로 확인해요.
> **다음**은 11장의 마무리, 스트림을 쓰며 빠지기 쉬운 함정과 디버깅이에요: [[11-18_스트림_안티패턴과_디버깅|11-18 스트림 안티패턴과 디버깅]]
>
> **본편** 약 25분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2 · ⭐ 핵심 노트

## 1. 한 문장으로, 그리고 비유

> **`Optional<T>`는 값이 "하나 있거나, 없거나"를 담는 작은 상자예요. 메서드가 `null` 대신 이 상자를 돌려주면, 호출하는 쪽은 반환 타입만 보고 "없을 수 있다"를 알고, 상자를 열기 전에 "없으면 어떻게 할지"를 반드시 정하게 돼요.**

> [!tip] 🏭 자바 공장 비유 — 내용물 표시 창이 달린 택배 상자
> 예전 창고는 부품이 없으면 **빈손**(`null`)으로 돌아왔어요. 받는 사람이 확인을 깜빡하고 빈손으로 조립하다가 사고가 났죠(NPE). `Optional`은 **창이 달린 상자**예요. 상자는 늘 오고(절대 `null`이 아님), 창으로 보면 부품이 있는지 없는지 보여요. 상자를 받은 사람은 "있으면 도색해서(map), 없으면 예비 부품으로(orElse)"처럼 **없는 경우까지 정한 지시서**를 붙여야 내용물을 꺼낼 수 있어요.
>
> **비유가 깨지는 지점**: 상자 자체도 물건이라 만들고 버리는 비용이 들어요(🔬). 그래서 부품을 **보관하는 선반**(필드)이나 **주고받는 손**(매개변수)에 상자를 쓰라는 게 아니라, 창고가 **응답할 때만** 쓰는 포장이에요(5절).

## 2. 만들기와 꺼내기

| 만들기 | 언제 | 메모 |
|---|---|---|
| `Optional.of(값)` | 값이 **절대** `null`이 아닐 때 | `null`이면 그 자리에서 NPE(①) |
| `Optional.ofNullable(값)` | `null`일 수도 있을 때 | `null`이면 빈 상자 |
| `Optional.empty()` | 없음을 돌려줄 때 | |

```text
① of("a") Optional[a] · ofNullable(null) Optional.empty · empty() Optional.empty · of(null) → NullPointerException: null
```

꺼내는 방법은 "없을 때 어떻게 할지"에 따라 골라요.

| 꺼내기 | 없으면 | 쓰는 자리 |
|---|---|---|
| `orElse(기본값)` | 기본값 | 기본값이 **이미 있는 값·상수**일 때 |
| `orElseGet(() -> 계산)` | 계산해서 기본값 | 기본값을 **만드는 데 비용**이 들 때 |
| `orElseThrow()` (10) | `NoSuchElementException` | "없으면 버그"인 자리 |
| `orElseThrow(() -> 예외)` | 내가 고른 예외 | "없으면 이 예외"(404 등) |
| `ifPresent(동작)` / `ifPresentOrElse(동작, 없을 때)` (9) | 아무것도 안 함 / 다른 동작 | 값으로 무언가 **하기만** 할 때 |
| `get()` | `NoSuchElementException` | 쓰지 마세요 — Javadoc도 `orElseThrow()`를 권해요 |

```text
⑥ get() → NoSuchElementException: No value present · orElseThrow() → NoSuchElementException: No value present · orElseThrow(공급자) → IllegalStateException: 사용자 없음: u9
```

`get()`과 `orElseThrow()`는 하는 일이 똑같아요. 차이는 **이름이 의도를 말하느냐**예요. `get()`은 "그냥 꺼낸다"로 읽혀서 "없을 수 있다"를 잊게 만들고, `orElseThrow()`는 "없으면 던진다"가 이름에 있어요. 그래서 자바 10에 `orElseThrow()`가 추가됐고 `get()`의 Javadoc에는 "선호되는 대안은 `orElseThrow()`"라고 적혀 있어요.

**핵심 정리** — 만들기: `of`(null 아님 확실)·`ofNullable`·`empty`. 꺼내기: `orElse`(상수 기본값)·`orElseGet`(계산 기본값)·`orElseThrow`(없으면 예외)·`ifPresent(OrElse)`(하기만). `get()` 대신 `orElseThrow()`.

## 3. `orElse` vs `orElseGet` — 가장 흔한 실수

둘 다 "없으면 기본값"이지만 결정적인 차이가 있어요(실습 ②).

```java
Optional<String> present = Optional.of("값");
present.orElse(expensiveDefault());           // 값이 있는데도 expensiveDefault()가 불려요
present.orElseGet(OptDemo::expensiveDefault); // 값이 있으면 안 불려요
```

```text
② 값이 있을 때: orElse → 값 (기본값 계산 1번) · orElseGet → 값 (추가 계산 0번)
```

`orElse(expensiveDefault())`는 평범한 메서드 호출이에요. 자바는 메서드를 부르기 **전에** 인자를 먼저 계산하니(03-14), `Optional`에 값이 있든 없든 `expensiveDefault()`는 **항상** 실행돼요. 결과를 버릴 뿐이에요. `orElseGet`은 **계산하는 방법**(`Supplier`)을 넘기니, 값이 없을 때만 그 방법을 불러요. 11-07에서 본 "함수를 값으로 넘기기"의 효과가 바로 이거예요.

> [!example]- 🔮 예측해 보기: `orElse(createNewUser())`에서 `createNewUser()`가 DB에 새 사용자를 저장한다면, 사용자가 이미 있을 때 무슨 일이 생길까? (클릭해서 정답 확인)
> **정답**: 이미 있는 사용자를 찾았는데도 **새 사용자가 DB에 저장돼요**. 반환값만 버려질 뿐이에요.
> **해설**: `findByEmail(email).orElse(createNewUser(email))`은 "없으면 만든다"처럼 읽히지만, 실제로는 "**늘 만들고**, 있으면 만든 걸 버린다"예요. 기본값을 만드는 일에 **부수 효과**(저장, 전송, 로그)나 **비용**(쿼리, 큰 객체 생성)이 있으면 반드시 `orElseGet(() -> createNewUser(email))`이에요. 상수·이미 계산된 변수(`orElse("기본")`, `orElse(0)`)는 `orElse`가 더 간단해요(🔥).

**핵심 정리** — `orElse(x)`의 `x`는 **값이 있어도 항상** 계산된다(인자는 호출 전에 평가). 기본값 계산에 비용이나 부수 효과가 있으면 `orElseGet(() -> …)`. 상수·이미 있는 값이면 `orElse`.

## 4. 이어 쓰기 — `map`·`flatMap`·`filter`·`or`

`Optional`의 진짜 힘은 **열지 않고 이어서 처리하기**예요. "사용자의 주소의 도시"를 구하는데, 사용자도 주소도 도시도 없을 수 있다면(실습 ③),

```java
// null 검사로 쓰면
String city = "(도시 모름)";
User u = DB.get(id);
if (u != null && u.address() != null && u.address().city() != null) city = u.address().city();

// Optional로 쓰면
String city = findUser(id)                    // Optional<User>
        .flatMap(OptDemo::addressOf)          // Optional<Address> — Optional을 돌려주는 메서드는 flatMap
        .map(Address::city)                   // Optional<String> — 그냥 값을 돌려주는 메서드는 map(null이면 빈 상자)
        .orElse("(도시 모름)");
// ③ u1→서울  u2→(도시 모름)  u3→(도시 모름)  u9→(도시 모름)
```

- **`map(f)`**: 값이 있으면 `f`를 적용해 새 상자에 담아요. `f`가 `null`을 돌려주면 **빈 상자**가 돼요(`Optional.of("x").map(s -> null)` → `Optional.empty`). 그래서 `Address::city`가 `null`이어도 안전했어요.
- **`flatMap(f)`**: `f`가 **`Optional`을 돌려줄 때** 써요. `map`을 쓰면 상자 안에 상자(`Optional<Optional<Address>>`)가 생겨요(O2). 11-10에서 스트림의 `flatMap`이 "스트림의 스트림"을 폈던 것과 같은 생각이에요.
- **`filter(조건)`**: 조건에 안 맞으면 빈 상자(실습 ④).
- **`or(() -> 다른 Optional)`**(9): 비어 있으면 **다른 `Optional`** 로 대체해요. "캐시에 없으면 DB에서"처럼 대체 출처를 이을 때 써요(실습 ⑤). `orElseGet`이 값을 돌려준다면 `or`은 상자를 돌려줘서 뒤에 더 이을 수 있어요.

```text
O2.java:8: error: incompatible types: inference variable U has incompatible bounds
        return user.map(this::addressOf);
    equality constraints: Address
    lower bounds: Optional<Address>
```

`Optional`은 스트림과도 이어져요. `opt.stream()`(9)은 값이 있으면 원소 1개, 없으면 0개짜리 스트림이라, `Optional`들의 스트림에서 **값만 골라내기**가 `flatMap(Optional::stream)` 한 줄이에요(실습 ⑤, 11-09).

```text
⑤ … · stream으로 값만 모으기 [민지, 서연] · isEmpty true
```

**핵심 정리** — `map`(값 → 값, `null`이면 빈 상자), `flatMap`(값 → `Optional`, 상자 겹침 방지), `filter`(조건), `or`(9, 다른 `Optional`로 대체), `stream()`(9, `flatMap(Optional::stream)`으로 값만). 열지 않고 이어 쓰다가 마지막에 한 번 꺼낸다.

## 5. 쓰지 말아야 할 곳

`Optional`의 Javadoc 첫머리는 이렇게 시작해요. "`Optional`은 주로 **'결과 없음'을 나타낼 분명한 필요**가 있고 `null`을 쓰면 오류가 나기 쉬운 곳의 **메서드 반환 타입**으로 쓰기 위한 것이다." 반환 타입 말고 다른 곳에 쓰면 이런 일이 생겨요.

- **필드**: `Optional`은 `Serializable`이 아니에요. 필드에 넣은 레코드를 직렬화하자 `NotSerializableException: java.util.Optional`이 났어요(실습 ⑦). JPA 엔티티·JSON 매핑 같은 프레임워크도 대개 `Optional` 필드를 기대하지 않아요. 필드는 `null`을 허용하고, **게터에서** `Optional.ofNullable(field)`로 돌려주세요.
- **매개변수**: `void send(Optional<String> cc)`는 호출하는 쪽이 `Optional.empty()`·`Optional.of(x)`를 매번 만들어야 하고, 그래도 누군가 `null`을 넘길 수 있어서 검사가 하나 더 늘어요. 오버로딩(`send()`·`send(cc)`)이나 `@Nullable` 표시(06-10)가 나아요.
- **컬렉션**: `Optional<List<T>>`·`List<Optional<T>>`는 "없음"을 두 겹으로 표현해요. 없으면 **빈 리스트**를 돌려주세요(06-10, 『이펙티브 자바』 아이템 54).
- **`Optional` 변수 자체에 `null`**: Javadoc은 "`Optional` 타입 변수는 절대 `null`이면 안 된다"고 해요. `Optional`을 돌려주는 메서드가 `null`을 돌려주면 받는 쪽은 상자를 열기도 전에 NPE예요.
- **정체 비교·잠금**: `Optional`은 **값 기반 클래스**(value-based class)예요. 같은 값이면 같은 객체라는 보장이 없어서 `==` 비교나 `synchronized`에 쓰면 안 돼요. `Optional.of("a") == Optional.of("a")`는 `false`였고(실습 ⑨), `Optional.empty() == Optional.empty()`는 지금은 `true`지만 Javadoc이 "싱글턴이라는 보장이 없다"고 경고해요. 잠금으로 쓰면 javac가 경고해요(O3).

```text
O3.java:6: warning: [identity] attempt to synchronize on an instance of a value-based class
```

> [!warning] ⚠️ 함정: `isPresent()` + `get()`은 `null` 검사를 옮겨 적은 것뿐이에요
> `if (opt.isPresent()) { use(opt.get()); } else { use(def); }`는 `if (x != null)`과 똑같은 코드예요. 길어지기만 하고, `isPresent()` 검사를 빠뜨려도 컴파일러가 막아 주지 않아요. `opt.ifPresentOrElse(this::use, () -> use(def))`, `use(opt.orElse(def))`, `opt.map(…).orElse(…)`처럼 **"없을 때"를 함께 적는** 메서드를 쓰세요. IntelliJ 같은 IDE도 이 모양을 경고해 줘요.

**핵심 정리** — `Optional`은 **반환 타입** 전용. 필드(직렬화 안 됨, 게터에서 감싸기)·매개변수(오버로딩·`@Nullable`)·컬렉션(빈 컬렉션)에는 쓰지 않는다. `Optional` 변수는 절대 `null` 금지, `==`·`synchronized` 금지(값 기반 클래스). `isPresent()`+`get()` 대신 "없을 때"를 함께 적는 메서드.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `Optional` = 값이 하나 있거나 없음을 담는 상자, **메서드 반환 타입**용
> 2. 만들기 `of`(null 아님)·`ofNullable`·`empty`. `of(null)`은 NPE
> 3. 꺼내기: `orElse`(상수)·`orElseGet`(계산)·`orElseThrow`(10)·`ifPresentOrElse`(9). `get()`은 쓰지 말 것
> 4. `orElse(x)`의 `x`는 값이 있어도 **항상 계산** → 비용·부수 효과가 있으면 `orElseGet`
> 5. 이어 쓰기: `map`(null이면 빈 상자)·`flatMap`(Optional 반환 함수)·`filter`·`or`(9)·`stream`(9)
> 6. 필드·매개변수·컬렉션에는 쓰지 않기(직렬화 안 됨, 이중 표현), 빈 컬렉션은 빈 컬렉션으로
> 7. `Optional` 변수에 `null` 금지, `==`·`synchronized` 금지, `isPresent()`+`get()` 대신 한 줄 처리

## 7. ✅ 스스로 설명해 보기

- [ ] `Optional`이 해결하려는 문제를 `null` 반환과 비교해 설명할 수 있다
- [ ] `orElse`와 `orElseGet`의 차이를 "인자는 호출 전에 평가된다"로 설명할 수 있다
- [ ] `map`과 `flatMap` 중 무엇을 쓸지, 메서드의 반환 타입을 보고 고를 수 있다
- [ ] 사용자 → 주소 → 도시를 `null` 검사 없이 `Optional` 사슬로 쓸 수 있다
- [ ] `Optional`을 필드·매개변수에 쓰면 안 되는 이유를 두 가지 이상 말할 수 있다
- [ ] `get()` 대신 `orElseThrow()`를 쓰는 이유를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 출력은? (클릭해서 정답 확인)
> ```java
> int[] calls = {0};
> Supplier<String> make = () -> { calls[0]++; return "new"; };
> Optional<String> o = Optional.of("old");
> o.orElse(make.get());
> o.orElseGet(make);
> System.out.println(calls[0]);
> ```
> **정답**: `1`
> **해설**: `o.orElse(make.get())`은 `orElse`를 부르기 전에 인자 `make.get()`을 먼저 계산해서 `calls`가 1이 돼요(값 `"old"`가 있어서 결과는 버려져요). `o.orElseGet(make)`는 공급자 자체를 넘기니, 값이 있으면 부르지 않아요. 그래서 합계 1번이에요.

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> Optional<String> p = Optional.of("  ");
> System.out.println(p.map(String::trim).filter(s -> !s.isEmpty()).orElse("빈 값"));
> ```
> **정답**: `빈 값`
> **해설**: 상자에는 공백 두 칸이 들어 있어요(비어 있지 않음). `map(String::trim)`이 `""`로 바꾸고, `filter(s -> !s.isEmpty())`가 조건에 안 맞아 빈 상자를 만들어요. 그래서 `orElse("빈 값")`이 나와요. "`null`도 아니고 공백도 아닌 값"을 검증하는 사슬로 자주 쓰는 모양이에요.

> [!success] ➡️ 다음 노트
> [[11-18_스트림_안티패턴과_디버깅|11-18 스트림 안티패턴과 디버깅]] — 11장의 마무리예요. 람다 안의 부수 효과, checked 예외를 람다에서 다루는 법, 너무 긴 체인, `peek` 디버깅과 IDE 스트림 디버거, 그리고 지금까지 배운 함정을 한곳에 모은 점검표를 정리해요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`Optional`의 구현, 할당 비용과 탈출 분석, 기본형 `Optional`, 값 기반 클래스와 Valhalla) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/11-17/` (`OptDemo.java`, 컴파일 오류·경고 모음 `errors/O1~O3`, 퀴즈 확인 `quiz/Quiz.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/11-17
> javac -d out OptDemo.java && java -cp out OptDemo                      # ①~⑩ (⑧의 시간은 실행마다 달라요)
> java -XX:-DoEscapeAnalysis -cp out OptDemo | grep ⑧                    # 탈출 분석을 끄면 Optional 할당이 그대로 남아요
> for f in errors/O*.java; do echo "== $f"; javac -d out/err $f; done     # 오류 두 가지 + 경고 하나
> javac -d quiz/qout quiz/Quiz.java && java -cp quiz/qout Quiz           # 퀴즈 1·2
> ```
> **변형 과제**
> 1. ③의 사슬을 `findUser(id).map(User::address).map(Address::city)`로 바꿔 보세요. `addressOf` 없이도 되나요? `flatMap`이 꼭 필요한 건 언제일까요?
> 2. ②의 `expensiveDefault()`에 `Thread.sleep(100)`을 넣고, 값이 있는 `Optional` 1000개에 `orElse`·`orElseGet`을 각각 써서 시간을 재 보세요.
> 3. `record Member(String name, String nickname)`에 `Optional<String> nickname()`을 돌려주는 메서드를 추가하되 필드는 `String`으로 두는 모양을 만들어 보세요. 직렬화가 되나요?

### 🔬 내부 동작

#### `Optional`의 구현

`Optional`은 필드 하나(`private final T value`)짜리 `final` 클래스예요. 값이 `null`이면 빈 상자예요. `empty()`는 미리 만든 `EMPTY` 상수를 돌려주고(그래서 지금은 `==`가 `true`였어요), `of`는 `Objects.requireNonNull`로 값을 검사해요. `map`은 `isEmpty() ? empty() : Optional.ofNullable(mapper.apply(value))`예요. `ofNullable`을 쓰는 덕분에 `mapper`가 `null`을 돌려주면 빈 상자가 돼요. `flatMap`은 `mapper`가 돌려준 `Optional`을 그대로 돌려주되, 그게 `null`이면 NPE를 던져요. 클래스에 `@jdk.internal.ValueBased`가 붙어 있어서, 이 애너테이션을 보고 javac가 O3의 경고를 내요.

#### 할당 비용과 탈출 분석

`Optional`을 돌려주면 값이 있을 때마다 상자 객체 하나(16바이트)가 생겨요. 뜨거운 반복문에서 1천만 번 조회해 봤어요(실습 ⑧, 값은 `Integer` 캐시 안의 수라 박싱 할당 없음).

```text
⑧ 첫 번째: Optional 반환 125.2 ms·25 MB · null 반환 61.7 ms·0 MB
⑧ 세 번째: Optional 반환 22.3 ms·0 MB · null 반환 10.7 ms·0 MB
   -XX:-DoEscapeAnalysis로 끄면: 세 번째에도 Optional 반환 37.7 ms·133 MB · null 반환 9.6 ms·0 MB
```

데워진 뒤에는 `Optional` 할당이 **0 MB**였어요. JIT가 `lookupOptional`을 호출한 곳에 끼워 넣고(인라인), 상자가 메서드 밖으로 나가지 않는 걸 확인해 객체를 만들지 않고 값만 쓰도록 바꿨어요(탈출 분석과 스칼라 치환, 17-03). 탈출 분석을 끄자 133 MB가 그대로 남았어요. 그래서 "반환 타입의 `Optional`은 비싸다"는 대개 걱정할 일이 아니에요. 다만 상자를 **필드나 컬렉션에 저장하면** 탈출하니 지워지지 않아요. 5절의 규칙이 성능과도 맞물려 있는 셈이에요. 데워진 뒤에도 시간이 두 배쯤이었던 건 분기와 메서드 구조 차이 때문이고, 10M번에 10 ms 차이라 실무에서는 거의 보이지 않아요.

#### 기본형 `Optional`

`OptionalInt`·`OptionalLong`·`OptionalDouble`은 박싱 없이 기본형 하나를 담아요. 기본형 스트림의 `max`·`average`(11-14)가 이걸 돌려줘요. 대신 기능이 적어서 `map`·`flatMap`·`filter`·`or`이 **없어요**(O1). 변환이 필요하면 `opt.stream().boxed().findFirst()`(9)로 `Optional<Integer>`로 바꾸거나, `orElse`·`orElseThrow`로 바로 꺼내 쓰세요(실습 ⑩).

```text
O1.java:6: error: cannot find symbol
        return IntStream.of(3, 9, 4).max().map(x -> x * 2);
  symbol:   method map((x)->x * 2)
  location: class OptionalInt
```

#### 값 기반 클래스와 Valhalla

`Optional`·`LocalDate`·`Integer` 같은 값 기반 클래스는 "정체(identity)에 기대지 말 것"을 약속받은 클래스예요. 지금은 평범한 객체지만, Project Valhalla가 진행 중인 **값 클래스**(JEP 401, 미리보기 제안)가 도입되면 이런 클래스가 정체 없는 값이 되어, 상자를 힙에 따로 만들지 않고 바로 담을 수 있게 될 전망이에요. 그때 `==`나 `synchronized`에 기댄 코드는 깨지거나 예외가 나요. 지금 javac가 경고하는 이유예요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 8 | `Optional`, `OptionalInt`·`Long`·`Double`, `map`·`flatMap`·`filter`·`orElse`·`orElseGet`·`orElseThrow(공급자)`·`ifPresent` | JSR 335 |
| 9 | `ifPresentOrElse`, `or`, `stream()` | `Optional` Javadoc `@since 9` |
| 10 | 인자 없는 `orElseThrow()` (`get()`의 이름 있는 대안) | `@since 10` |
| 11 | `isEmpty()` | `@since 11` |
| 16 | 값 기반 클래스에 `synchronized` 하면 javac 경고 | JEP 390 |

### 🔁 다른 언어로 치면

- **Kotlin**: 타입 시스템에 `null` 가능성이 들어 있어요(`String?`). `?.`(안전 호출)·`?:`(엘비스)가 `map`·`orElse`를 대신하고, 상자 객체가 없어서 비용도 없어요. 자바의 `Optional` 사슬 `find(id).flatMap(::addr).map(Address::city).orElse("-")`가 `find(id)?.addr?.city ?: "-"`예요.
- **Scala**: `Option[T]`(`Some`·`None`)이 언어 전반에서 쓰여요. 필드나 매개변수에 써도 자연스러운 문화라 자바와 쓰임새가 달라요.
- **Rust**: `Option<T>`(`Some`·`None`)이 `null`을 아예 대신해요. `?` 연산자로 없으면 바로 반환하고, 컴파일러가 "없는 경우" 처리를 강제해요. 상자 비용도 없어요(값 타입).
- **C#**: `Nullable<T>`(`int?`)와 참조 타입의 null 가능성 주석(`string?`), `?.`·`??` 연산자로 다뤄요.
- **Haskell**: `Maybe a`가 원조예요. `Optional`의 `map`·`flatMap`이 `fmap`·`>>=`에 해당해요(11-01의 "모나드 같은 것").

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`Optional`을 쓰면 NPE가 사라진다"
> **사실**: `Optional`을 돌려주는 메서드가 `null`을 돌려주거나, `Optional.of(null)`을 하거나, `get()`을 검사 없이 부르면 여전히 예외예요. `Optional`은 "없을 수 있음"을 **타입에 드러내는** 도구이지 마법이 아니에요. 필드·매개변수의 `null`은 06-10의 전략(입구에서 막기, `@Nullable`)으로 다뤄요.

> [!bug] 🙅 흔한 오해: "`orElse`와 `orElseGet`은 같다"
> **사실**: `orElse`의 인자는 값이 있어도 **항상** 계산돼요(②). 부수 효과나 비용이 있으면 결과가 달라지거나(🔮) 느려져요.

> [!bug] 🙅 흔한 오해: "`Optional`은 상자를 만드니 성능에 나쁘다"
> **사실**: 반환 타입으로 쓰고 바로 꺼내는 흔한 모양은 JIT의 탈출 분석이 상자를 지워서 할당이 0이었어요(⑧). 문제는 필드·컬렉션처럼 **오래 저장할 때**예요.

### 🏭 20년차 실무 노트

- **조회 메서드 이름 규칙과 함께.** `findById`는 `Optional<T>`(없을 수 있음), `getById`는 `T`(없으면 예외)처럼 이름으로 약속을 나누면 호출하는 쪽이 헷갈리지 않아요. Spring Data의 `findById`가 `Optional`을 돌려주는 것도 같은 생각이에요.
- **컨트롤러 끝에서 `orElseThrow`로 HTTP 상태로.** `repo.findById(id).map(Dto::from).orElseThrow(() -> new NotFoundException(id))`처럼 쓰면 "없음 → 404"가 한 줄로 드러나요.
- **`orElse(…)` 안에 메서드 호출이 있으면 리뷰에서 멈추세요.** 상수·지역 변수가 아니라 `orElse(repo.save(…))`, `orElse(newObject())`, `orElse(log…())`처럼 **호출**이 들어 있으면 거의 항상 `orElseGet`이어야 해요(🔥). 정적 분석 도구(Sonar 등)에도 이 규칙이 있어요.
- **Optional을 JSON·DB에 매핑하지 마세요.** Jackson은 모듈을 붙여야 `Optional` 필드를 다루고, JPA 엔티티 필드는 `Optional`을 지원하지 않아요. 도메인 필드는 `null`(또는 기본값)로 두고 게터에서 감싸는 게 경계를 깔끔하게 해요.

> [!danger] 🔥 실무 사고 — "로그인할 때마다 사용자가 하나씩 늘어나요"
> **증상**: 소셜 로그인 도입 후, 같은 사람이 로그인할 때마다 회원 테이블에 행이 하나씩 늘어났어요. 화면에는 첫 회원 정보가 정상으로 보여서 한참 몰랐고, 통계의 "신규 가입자 수"가 이상하게 높아서야 발견됐어요.
> **원인**: `Member m = memberRepo.findByEmail(email).orElse(memberRepo.save(new Member(email)));`였어요. 읽으면 "없으면 저장"이지만, `orElse`의 인자 `memberRepo.save(…)`는 **값이 있어도 먼저 실행**돼요(실습 ②, 🔮). 이메일 유일 제약이 없어서 저장은 매번 성공했고, 반환값만 버려졌어요.
> **해결**: `orElseGet(() -> memberRepo.save(new Member(email)))`로 바꾸고, 이메일에 유일 제약을 걸고, 중복 행을 정리했어요. 정적 분석 규칙("`orElse` 인자에 메서드 호출")을 CI에 켰어요.
> **교훈**: `orElse`는 "없으면 이걸 써"가 아니라 "**이걸 미리 만들어 두고**, 없으면 써"예요. 기본값을 만드는 데 무언가를 **하는** 코드가 있으면 `orElseGet`이에요.

### 🎤 면접 포인트

> [!question]- Q. `Optional`은 언제 쓰고, `orElse`와 `orElseGet`은 어떻게 다른가요?
> **답변 뼈대**: `Optional`은 메서드가 결과를 돌려주지 못할 수 있을 때 `null` 대신 반환 타입으로 쓰도록 설계된 컨테이너입니다. 반환 타입만 보고 결과가 없을 수 있음을 알 수 있고, `map`·`flatMap`·`filter`로 값을 꺼내지 않고 처리를 이어 가다가 `orElse`·`orElseGet`·`orElseThrow`로 없을 때의 처리를 함께 적게 됩니다. 필드나 매개변수, 컬렉션에는 쓰지 않는 게 원칙인데, 직렬화되지 않고 `Optional` 자체가 `null`일 수 있으며 없음을 이중으로 표현하게 되기 때문입니다. `orElse`는 인자로 값을 받아서, 자바가 메서드 호출 전에 인자를 평가하기 때문에 `Optional`에 값이 있어도 기본값 표현식이 항상 실행됩니다. `orElseGet`은 `Supplier`를 받아 값이 없을 때만 실행하므로, 기본값을 만드는 데 비용이나 저장 같은 부수 효과가 있으면 `orElseGet`을 써야 합니다.
> **꼬리 질문** → "`get()`은 왜 피하나요?" → 값이 없으면 `NoSuchElementException`을 던지는데 이름이 그 위험을 드러내지 않아서입니다. 같은 동작이 필요하면 자바 10의 `orElseThrow()`를 써서 의도를 드러내는 게 권장됩니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): `OptDemo.java`(①~⑩, ⑧은 두 번 실행 + `-XX:-DoEscapeAnalysis`), `errors/O1~O3`의 javac 오류·경고, 🔮(`orElse` 인자의 선평가), 퀴즈 1(`1`), 퀴즈 2(`빈 값`)
- JDK 25 소스 `java/util/Optional.java`: 클래스 API Note("primarily intended for use as a method return type…", "should never itself be null"), `empty()` API Note(싱글턴 보장 없음), `get()` API Note(선호 대안 `orElseThrow()`), `@since` 9(`ifPresentOrElse`·`or`·`stream`)·10(`orElseThrow()`)·11(`isEmpty`), `@jdk.internal.ValueBased`
- JEP 390(Warnings for Value-Based Classes) · JEP 401(Value Classes and Objects, 미리보기 제안) · Joshua Bloch, 『이펙티브 자바』 3판 아이템 54·55
