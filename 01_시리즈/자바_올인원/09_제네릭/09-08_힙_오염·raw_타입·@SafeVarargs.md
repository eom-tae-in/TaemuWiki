---
id: "09-08"
title: 힙 오염·raw 타입·@SafeVarargs
part: "[[09-00_제네릭_지도]]"
level: 3
since: "5"
checked_jdk: 25
status: review
prereq: ["[[09-07_제네릭의_한계와_우회]]", "[[03-15_오버로딩과_가변인자]]", "[[05-10_어노테이션_기초]]"]
aliases: [힙 오염, heap pollution, raw 타입, raw type, 로 타입, 원시 타입(제네릭), unchecked 경고, unchecked warning, unchecked conversion, unchecked cast, "Possible heap pollution from parameterized vararg type", "unchecked generic array creation for varargs parameter", 제네릭 가변인자, generic varargs, "@SafeVarargs", SafeVarargs, "@SuppressWarnings(\"unchecked\")", "-Xlint:unchecked", "-Xlint:rawtypes", "-Xlint:varargs", checkedList]
tags: [java/generics, level/3, interview]
---

# 09-08. 힙 오염·raw 타입·@SafeVarargs — 넣은 곳이 아니라 꺼낸 곳에서 터지는 버그

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 소거 때문에 실행 중에는 타입 인자를 검사할 수 없다는 걸 봤어요(09-06). 그래서 `(T)` 캐스트나 `(E[]) new Object[n]`처럼 **실행 중 검사가 없는 자리**에서 엉뚱한 값이 들어가면, 넣은 곳이 아니라 꺼낸 곳에서 터졌죠(09-07).
> **이 노트**는 그 현상에 이름을 붙여요. **힙 오염(heap pollution)** 이에요. 힙 오염이 들어오는 세 개의 문, **raw 타입**, **unchecked 캐스트·변환**, **제네릭 가변인자**를 차례로 보고, 컴파일러가 보내는 unchecked 경고를 읽는 법과 `@SuppressWarnings`·`@SafeVarargs`를 **언제, 얼마나 좁게** 쓰는지 정리해요.
> **다음**은 제네릭의 마지막, 고급 제네릭이에요: [[09-09_고급_제네릭|09-09 고급 제네릭]]
>
> **본편** 약 30분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3

## 1. 한 문장으로, 그리고 비유

> **힙 오염은 `List<String>` 같은 제네릭 타입의 변수가 실제로는 그 타입이 아닌 값을 담은 객체를 가리키는 상태예요. 컴파일러는 그 가능성이 있는 곳마다 unchecked 경고를 내고, 경고를 무시하면 나중에 엉뚱한 곳에서 `ClassCastException`이 터지거나 아예 조용히 틀린 결과가 나와요.**

> [!tip] 🏭 자바 공장 비유 — 검수원을 거치지 않는 뒷문
> 설계실 검수원(컴파일러)은 "문자열 전용" 라벨을 보고 잘못된 물건을 반려해요(09-01). 그런데 공장에는 제네릭이 생기기 전부터 쓰던 **뒷문**이 있어요. 라벨을 안 보는 옛 작업 지시서(raw 타입), "책임지고 통과시킴" 도장(unchecked 캐스트), 여러 물건을 한 바구니로 받는 창구(제네릭 가변인자)예요. 이 문으로 숫자가 문자열 상자에 들어가도, 라벨 없는 현장에서는 아무도 모르다가 **누군가 꺼내서 문자열로 쓰려는 순간** 검품 쪽지(`checkcast`)가 걸려요. 상자 안이 오염된 거예요.
>
> **비유가 깨지는 지점**: 공장의 뒷문은 경보 없이 열리지만, 자바의 뒷문은 열 때마다 컴파일러가 **경고**(`unchecked`, `rawtypes`)를 남겨요. JLS는 "unchecked 경고가 하나도 없으면(그리고 제네릭 배열을 위험하게 공유하지 않으면) 힙 오염은 생기지 않는다"고 보장해요. 경고가 곧 뒷문의 위치예요.

## 2. 힙 오염이 생기면 무슨 일이 일어날까

실습 `HeapPollution.java`예요. 옛 코드 `legacyAdd(List list)`가 raw 타입으로 받아 숫자를 넣어요.

```java
@SuppressWarnings({"rawtypes", "unchecked"})
static void legacyAdd(List list) { list.add(42); }

List<String> names = new ArrayList<>(List.of("자바"));
legacyAdd(names);
```

```text
① 오염 직후: size=2, [자바, 42]  ← 아무 예외 없음
   2글자: 자바
② for (String n : names) → class java.lang.Integer cannot be cast to class java.lang.String
③ ids=[42, 7], ids.contains(42L) = false  ← 42가 있는데 false
   long first = ids.get(0) → class java.math.BigDecimal cannot be cast to class java.lang.Long
```

- ① 넣는 순간에는 아무 일도 없어요. `ArrayList.add`는 `Object`를 받으니까요(09-06).
- ② 오염된 원소를 **`String`으로 꺼내는 곳**(for-each의 `checkcast`)에서야 터져요. 스택 트레이스는 `legacyAdd`가 아니라 이 루프를 가리켜요.
- ③ 더 무서운 경우예요. `List<Long>`이라고 믿은 리스트에 `BigDecimal`이 들어 있으면 `contains(42L)`은 **예외 없이 `false`** 예요. 비교는 `42L.equals(원소)`로 하는데, `Long.equals`는 상대가 `Long`이 아니면 `false`니까요. 버그가 "틀린 결과"로 조용히 퍼져요(실무 사고).

이 상태를 JLS §4.12.2는 이렇게 정의해요. **매개변수화된 타입의 변수가 그 타입이 아닌 객체를 가리키는 것.** 오염은 힙의 객체에 있고, 변수는 그걸 모른 채 들고 다녀요.

**핵심 정리** — 힙 오염 = 제네릭 타입이 거짓말을 하는 상태. 넣을 때 조용, 구체 타입으로 꺼낼 때 CCE, `equals` 기반 연산은 조용히 틀림.

## 3. 첫 번째 문 — raw 타입

**raw 타입**은 제네릭 타입에서 타입 인자를 뺀 이름이에요(`List`, `Map`, `Comparable`). 자바 5 이전 코드와 섞어 쓰려고 남겨 둔 출입구예요(09-06). raw 타입을 거치면 컴파일러가 **그 변수에 대한 검사를 꺼요.**

| 선언 | 무엇을 받나 | 넣기 | 꺼내기 | 경고 |
|---|---|---|---|---|
| `List<Object>` | `List<Object>`만(09-05) | 아무 객체나, **검사함** | `Object` | 없음 |
| `List<?>` | 모든 `List<…>` | `null`만 | `Object` | 없음 |
| raw `List` | 모든 `List<…>` | 아무 객체나, **검사 안 함** | `Object` | `rawtypes`, `unchecked` |

raw 타입은 생각보다 많이 지워요. 실습 `RawErrors.java` (a)예요.

```java
static class Holder<T> {
    List<String> names() { return List.of("자바"); }   // T와 상관없는 List<String>
}
Holder raw = new Holder<>();
for (String s : raw.names()) { }      // ✗ incompatible types: Object cannot be converted to String
Holder<?> wild = new Holder<>();
for (String s : wild.names()) { }     // ✓
```

`names()`는 `T`와 아무 관계 없는 `List<String>`을 돌려주는데도, raw `Holder`를 거치면 **인스턴스 멤버의 제네릭이 전부 지워져서** raw `List`가 돼요(JLS §4.8). raw 타입 하나가 그 객체를 통하는 모든 호출의 검사를 끄는 거예요. 타입 인자를 모르거나 상관없으면 raw 대신 `Holder<?>`를 쓰세요.

raw 타입을 써도 되는 곳은 두 군데예요. **클래스 리터럴**(`List.class`. `List<String>.class`는 없으니까)과 **`instanceof`**(`o instanceof List`)예요. `instanceof`는 자바 5부터 `o instanceof List<?>`로 써도 똑같이 동작해요(`List<?>`는 실체화 가능 타입이라서요, 09-07). 『이펙티브 자바』 아이템 26은 짧은 raw 쪽을 권해요. 자바 16부터는 `Collection<String> c`에 `c instanceof List<String>`처럼 안전하게 확인할 수 있는 제네릭 타입도 쓸 수 있어요(09-06).

> [!warning] ⚠️ 함정: raw 타입으로 받은 반환값을 제네릭 변수에 담기
> JPA의 `Query.getResultList()`, 옛 라이브러리의 `List getItems()`처럼 raw `List`를 돌려주는 API가 아직 있어요. `List<Long> ids = query.getResultList();`는 **unchecked 변환**으로 경고만 내고 통과해요. 실제 원소가 `Long`인지는 아무도 확인하지 않았어요(③). raw 반환값은 `List<?>`로 받고, 원소를 하나씩 확인하거나 변환하세요.

**핵심 정리** — raw 타입 = 검사를 끄는 출입구. 인스턴스 멤버의 제네릭까지 전부 지운다. 새 코드에서는 `List<?>`·`List<Object>`로 대체.

## 4. 두 번째 문 — unchecked 캐스트와 경고 읽기

컴파일러는 실행 중 검사가 빠지는 자리마다 **unchecked 경고**를 내요. 기본 설정에서는 unchecked 경고를 `Note: … uses unchecked or unsafe operations.`(파일이 여럿이면 `Note: Some input files use …`)라는 요약으로만 보여 주고, `rawtypes` 경고는 아예 보여 주지 않아요. `-Xlint:unchecked,rawtypes`(또는 `-Xlint:all`)로 켜서 줄마다 보세요.

| 경고 | 뜻 | 예 |
|---|---|---|
| `found raw type: List` (`rawtypes`) | raw 타입을 썼다 | `List list = …` |
| `unchecked call to add(E) as a member of the raw type List` | raw 타입으로 제네릭 메서드를 불렀다 | `rawList.add(42)` |
| `unchecked conversion` | raw 값을 제네릭 타입에 담았다 | `List<Long> ids = rawList` |
| `unchecked cast` | 실행 중 확인할 수 없는 캐스트 | `(T) o`, `(List<String>) obj` |
| `unchecked generic array creation for varargs parameter` | 제네릭 가변인자 호출(5절) | `listOf(a, b)` |
| `Possible heap pollution from parameterized vararg type` | 제네릭 가변인자 선언(5절) | `static <T> void f(T... a)` |

경고를 없앨 수 있으면 없애요. 정말 안전하다고 **증명할 수 있을 때만** `@SuppressWarnings("unchecked")`로 끄는데, 원칙이 두 개예요(『이펙티브 자바』 아이템 27).

1. **가장 좁은 범위에** — 클래스 전체가 아니라 **지역 변수 선언 하나**나 아주 짧은 메서드에 붙여요. 클래스에 붙이면 나중에 추가된 위험한 코드의 경고까지 사라져요.
2. **왜 안전한지 주석으로** — 다음 사람이 그 근거가 아직 유효한지 확인할 수 있게요.

```java
public <T> T[] toArray(T[] a) {
    if (a.length < size) {
        // a와 같은 런타임 타입의 배열을 만들므로 T[]로의 캐스트는 안전하다
        @SuppressWarnings("unchecked") T[] result = (T[]) Arrays.copyOf(elements, size, a.getClass());
        return result;
    }
    …
}
```

> [!example]- 🔮 예측해 보기: 같은 리스트를 `Collections.checkedList`로 감싸고 `legacyAdd`에 넘기면? (클릭해서 정답 확인)
> ```java
> List<String> guarded = Collections.checkedList(new ArrayList<>(), String.class);
> legacyAdd(guarded);
> ```
> **정답**: `legacyAdd` 안에서 바로 `ClassCastException: Attempt to insert class java.lang.Integer element into collection with element type class java.lang.String`이 나요. 스택 트레이스는 `HeapPollution.legacyAdd(HeapPollution.java:7)`, 즉 **오염시킨 곳**을 가리켜요.
> **해설**: `checkedList`는 `Class<E>`를 받아 두고 `add`할 때마다 `type.isInstance`로 검사해요(09-01·09-07의 타입 토큰). 힙 오염이 의심되는데 어디서 들어오는지 모를 때, 의심 가는 컬렉션을 잠시 `checked…`로 감싸면 범인을 찾을 수 있어요.

**핵심 정리** — unchecked 경고 = 실행 중 검사가 없는 자리. `-Xlint`로 켜서 읽고, 끌 때는 가장 좁게 + 이유 주석.

## 5. 세 번째 문 — 제네릭 가변인자

가변인자 `T... args`는 실제로는 배열 `T[] args`예요(03-15). 호출하면 컴파일러가 배열을 만들어 넘겨요. 그런데 09-07의 4절에서 봤듯이 `new List<String>[n]`은 금지예요. 그래서 자바는 제네릭 가변인자를 **허용은 하되 경고**하는 타협을 했어요. 실습 `Varargs.java`를 `-Xlint:all`로 컴파일하면 이래요.

```text
Varargs.java:6:  warning: [unchecked] Possible heap pollution from parameterized vararg type List<String>
Varargs.java:13: warning: [unchecked] Possible heap pollution from parameterized vararg type T
Varargs.java:15: warning: [unchecked] unchecked generic array creation for varargs parameter of type T[]
Varargs.java:34: warning: [unchecked] unchecked generic array creation for varargs parameter of type List<String>[]
```

선언 쪽(6·13번 줄)과 호출 쪽(15·34번 줄) 양쪽에서 경고가 나요. 실제 바이트코드는 `anewarray java/util/List`, 즉 **소거된 `List[]`** 를 만들어요. 이 배열 때문에 생기는 구멍이 두 개예요.

**구멍 (a) — 가변인자 배열에 저장하기**

```java
static void dangerous(List<String>... stringLists) {
    Object[] array = stringLists;
    array[0] = List.of(42);                // 배열 저장 검사는 "List인가?"만 본다 → 통과
    String s = stringLists[0].get(0);      // ClassCastException
}
```

09-07의 "제네릭 배열을 허용하면 생길 구멍"이 그대로 열려 있어요.

**구멍 (b) — 가변인자 배열을 밖으로 내보내기**

```java
static <T> T[] toArray(T... args) { return args; }
static <T> T[] firstTwo(T a, T b, T c) { return toArray(a, b); }   // 여기서 T는 아직 모름 → Object[]
String[] two = firstTwo("가", "나", "다");
```

```text
(a) dangerous → class java.lang.Integer cannot be cast to class java.lang.String
(b) String[] two = firstTwo(...) → class [Ljava.lang.Object; cannot be cast to class [Ljava.lang.String;
    Object[]로 받으면 → [가, 나] (Object[])
```

`firstTwo` 안에서 `toArray(a, b)`를 부를 때 컴파일러가 아는 건 `T`뿐이라 `Object[]`를 만들어요(바이트코드의 `anewarray java/lang/Object`). 그 배열이 `T[]`라는 이름으로 밖까지 흘러나가, `String[]`으로 받는 순간 터져요. 『이펙티브 자바』 아이템 32의 예제와 같은 구조예요.

### `@SafeVarargs` — "이 메서드는 두 구멍을 쓰지 않아요"라는 약속

가변인자 배열을 **읽기만 하고**(저장 ✗), **밖으로 내보내지 않으면**(노출 ✗) 안전해요. 그런 메서드에 `@SafeVarargs`(자바 7+)를 붙이면 선언·호출 양쪽의 경고가 사라져요.

```java
@SafeVarargs
static <T> List<T> flatten(List<? extends T>... lists) {
    List<T> result = new ArrayList<>();
    for (List<? extends T> l : lists) result.addAll(l);   // 읽기만 한다
    return result;                                        // 배열이 아니라 새 리스트를 돌려준다
}
```

- 붙일 수 있는 곳은 **재정의될 수 없는** 메서드뿐이에요. `static`, `final`, `private`(자바 9+) 메서드와 생성자요(05-10). 재정의되면 자식이 약속을 깰 수 있으니까요. 실습 `RawErrors.java` (b)(c)에서 오류 메시지를 확인해요.
- `@SafeVarargs`는 **약속**이지 검사가 아니에요. 컴파일러는 붙인 자리만 확인하고, 본문이 정말 안전한지는 보지 않아요.
- 표준 라이브러리의 `List.of(E...)`, `Set.of(E...)`, `Arrays.asList(T...)`, `Stream.of(T...)`, `Collections.addAll`, `EnumSet.of(E, E...)`에 붙어 있어요. 그래서 `Arrays.asList(list1, list2)`나 `Stream.of(list1, list2)`가 경고 없이 컴파일돼요. (`List.of(list1, list2)`도 경고가 없지만, 이건 원소 10개까지 따로 있는 고정 인자 오버로딩 `of(E, E)`가 불려서예요, 03-15)

> [!warning] ⚠️ 함정: 확신이 없으면 가변인자 대신 `List`를 받으세요
> `@SafeVarargs`를 붙였는데 본문이 배열을 저장하거나 반환하면, 경고 없이 힙 오염이 생겨요. JLS가 말하는 "배열의 위험한 공유"가 바로 이 경우라서, 경고 0개가 더 이상 오염 0을 뜻하지 않아요(넓게 붙인 `@SuppressWarnings`도 마찬가지예요). 확신이 없으면 `flattenAll(List<? extends List<? extends T>> lists)`처럼 **`List`를 받는 메서드**로 바꾸세요. 호출할 때 `List.of(…)`로 감싸야 하지만, 컴파일러가 안전을 보장해 줘요(아이템 32).

**핵심 정리** — 제네릭 가변인자 = 소거된 배열 → 저장하거나 노출하면 오염. 둘 다 안 하면 `@SafeVarargs`(static·final·private·생성자). 확신이 없으면 `List`로 받기.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 힙 오염: 제네릭 타입의 변수가 그 타입이 아닌 객체를 가리키는 상태(JLS §4.12.2)
> 2. 증상: 넣을 땐 조용, 구체 타입으로 꺼내는 곳에서 CCE, `equals` 기반 연산은 조용히 틀림
> 3. 들어오는 문: raw 타입, unchecked 캐스트·변환, 제네릭 가변인자 → 모두 **unchecked 경고**로 표시
> 4. raw 타입은 인스턴스 멤버의 제네릭까지 전부 지운다 → `List<?>`로 대체. 쓸 곳은 클래스 리터럴과 `instanceof`뿐
> 5. `-Xlint:unchecked,rawtypes`로 켜서 읽고, `@SuppressWarnings("unchecked")`는 지역 변수 하나 + 이유 주석
> 6. 제네릭 가변인자: 배열에 저장 ✗, 배열 노출 ✗ → `@SafeVarargs`(static·final·private·생성자, 약속일 뿐)
> 7. 오염 추적: `Collections.checkedList(…, Class)`로 감싸 넣는 순간 잡기

## 7. ✅ 스스로 설명해 보기

- [ ] 힙 오염을 정의하고, 예외가 오염된 곳이 아니라 꺼낸 곳에서 나는 이유를 말할 수 있다
- [ ] raw `List`, `List<Object>`, `List<?>`의 차이를 표로 그릴 수 있다
- [ ] 제네릭 가변인자의 두 구멍(저장, 노출)을 예로 들 수 있다
- [ ] `@SafeVarargs`를 붙일 수 있는 조건과 붙여도 되는 조건을 구분할 수 있다
- [ ] `@SuppressWarnings("unchecked")`를 어디에 어떻게 붙여야 하는지 말할 수 있다

> [!example]- 🧩 퀴즈 1: 다음 중 `@SafeVarargs`를 붙여도 **안전한** 메서드는? (클릭해서 정답 확인)
> ```java
> static <T> T[] asArray(T... a) { return a; }                                  // (1)
> static <T> List<T> asList(T... a) { return new ArrayList<>(Arrays.asList(a)); } // (2)
> static <T> void fillFirst(T value, T... a) { a[0] = value; }                    // (3)
> static <T> int count(T... a) { return a.length; }                              // (4)
> ```
> **정답**: (2)와 (4)예요.
> **해설**: (1)은 배열을 그대로 노출해요(구멍 b). (3)은 배열에 저장해요. `value`도 `T`라 괜찮아 보이지만, 호출하는 쪽이 `List<String>[] stringLists`를 직접 넘기며 `fillFirst(List.of(42), stringLists)`라고 쓰면 `T`가 두 리스트의 공통 상위 타입으로 추론돼 컴파일되고, `stringLists[0]`에 `[42]`가 들어가요. 그 뒤 `stringLists[0].get(0)`을 `String`으로 꺼내면 CCE예요(구멍 a, 실행 확인). 게다가 `@SafeVarargs`를 붙여도 `-Xlint:varargs`조차 경고하지 않아요. 배열 원소에 대입하는 건 배열을 "값으로 쓰는" 게 아니라서요. (2)는 배열을 읽어 **새 리스트에 복사**하고 배열 자체는 내보내지 않아요. (4)는 길이만 봐요. 참고로 (2)는 `-Xlint:varargs`로 컴파일하면 "배열을 다른 메서드에 넘긴다"는 이유로 `[varargs]` 경고가 나요. `Arrays.asList`가 `@SafeVarargs`인 걸 확인했다면 `@SuppressWarnings("varargs")`를 함께 붙여요(`List.of`의 JDK 소스가 그렇게 해요).

> [!example]- 🧩 퀴즈 2: 이 코드는 컴파일될까? 된다면 무엇이 출력될까? (클릭해서 정답 확인)
> ```java
> List<Integer> ints = new ArrayList<>(List.of(1, 2));
> List raw = ints;
> raw.add("셋");
> System.out.println(ints.size() + " " + ints);
> int sum = 0;
> for (int i : ints) sum += i;
> ```
> **정답**: 컴파일돼요. 기본 설정에선 `Note: … uses unchecked or unsafe operations.`만, `-Xlint:all`이면 `found raw type: List`와 `unchecked call to add(E) as a member of the raw type List` 두 경고가 나요. `3 [1, 2, 셋]`을 출력한 뒤, for-each에서 `class java.lang.String cannot be cast to class java.lang.Integer`로 터져요.
> **해설**: `raw.add("셋")`이 힙 오염을 일으켜요. `size()`와 `toString()`은 원소를 `Object`로만 다루니 문제가 없고, `int i`로 꺼내려면 `checkcast Integer` 후 언박싱해야 하니 거기서 터져요.

> [!success] ➡️ 다음 노트
> [[09-09_고급_제네릭|09-09 고급 제네릭]] — 제네릭의 기본기는 여기까지예요. 마지막으로 `Enum<E extends Enum<E>>`, `Comparable<T extends Comparable<T>>` 같은 재귀적 타입 바운드와, 와일드카드 캡처 도우미, 빌더의 `self()` 패턴 같은 고급 기법을 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(JLS의 보장, 가변인자의 컴파일 결과, raw 타입의 멤버 소거 규칙, `-Xlint:varargs`) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/09-08/` (`HeapPollution.java`, `Varargs.java`, `RawErrors.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/09-08
> javac -Xlint:all -d out HeapPollution.java Varargs.java    # Varargs의 경고 4개
> java -cp out HeapPollution    # ①~④ 조용한 오염, 꺼낼 때 CCE, contains=false, checkedList
> java -cp out Varargs          # (a)~(d) 저장 구멍, 노출 구멍, @SafeVarargs, List 대안
> javac -d out RawErrors.java   # 일부러 실패: 오류 3개
> javap -c -cp out Varargs | grep anewarray                  # 가변인자 배열의 실제 타입
> ```
> **변형 과제**
> 1. `HeapPollution`의 `legacyAdd`에서 `@SuppressWarnings`를 지우고 `-Xlint:all`로 컴파일해 경고 두 종류(`rawtypes`, `unchecked`)를 확인하세요.
> 2. `Varargs.toArray`에 `@SafeVarargs`를 붙이면 호출 쪽 경고가 사라지나요? 그래도 (b)는 터지나요? `@SafeVarargs`가 검사가 아니라 약속이라는 걸 확인해 보세요.
> 3. `firstTwo`를 `static String[] firstTwo(String a, String b, String c)`로 바꾸면 (b)가 왜 해결되는지 `javap`의 `anewarray`로 설명해 보세요.

### 🔬 내부 동작

#### JLS의 보장과 그 예외

JLS §4.12.2의 핵심 문장을 풀면 이래요. **컴파일 타임에 unchecked 경고가 나는 연산이 하나도 없고, 실체화 불가능한 원소 타입의 배열 변수를 위험하게 공유(aliasing)하지 않으면, 힙 오염은 생기지 않는다.** 앞 조건은 경고로 확인되지만, 뒤 조건은 컴파일러가 다 잡지 못해요. 그 대표 사례가 잘못 붙인 `@SafeVarargs`예요. 경고를 꺼 버렸으니 "경고 없음"이 더 이상 "오염 없음"을 뜻하지 않아요.

#### 가변인자 호출의 컴파일 결과

`dangerous(List.of("가"))`는 컴파일러가 이렇게 바꿔요.

```text
iconst_1
anewarray     java/util/List          ← new List[1] (소거된 배열)
dup
iconst_0
ldc           "가"
invokestatic  List.of:(Ljava/lang/Object;)Ljava/util/List;
aastore
invokestatic  dangerous:([Ljava/util/List;)V
```

소스에서는 `new List<String>[1]`을 쓸 수 없지만, 가변인자 호출에서는 컴파일러가 대신 `new List[1]`을 만들어요. 이 "뒷문 제네릭 배열 생성"이 두 구멍의 출발점이에요. `firstTwo` 안의 `toArray(a, b)`는 `T`의 소거인 `Object`로 `anewarray java/lang/Object`를 만들어요.

#### raw 타입의 멤버 소거 규칙

JLS §4.8은 raw 타입 `C`의 **생성자·인스턴스 메서드·인스턴스 필드**의 타입이 "제네릭 선언의 타입을 소거한 것"이라고 정해요. 그래서 `T`와 무관한 `List<String> names()`도 `List names()`가 돼요(`RawErrors` (a)). 반면 **정적 메서드·정적 필드**의 타입은 소거되지 않아요. 정적 멤버는 원래 타입 인자와 상관없으니까요. 같은 절에는 이런 문장도 있어요. "raw 타입은 레거시 코드와의 호환을 위한 양보일 뿐이며, … 향후 버전의 자바 언어는 raw 타입 사용을 금지할 수도 있다."

#### `-Xlint:varargs`

`@SafeVarargs`를 붙인 메서드가 가변인자 배열을 **값으로 쓰면**(반환, 대입, 다른 메서드에 전달) `-Xlint:varargs`가 `[varargs] Varargs method could cause heap pollution from non-reifiable varargs parameter a` 경고를 내요. 약속을 지키는지 컴파일러가 조금이나마 도와주는 장치예요. 전달받는 메서드가 안전하다는 걸 확인했다면 `@SuppressWarnings("varargs")`로 꺼요. JDK의 `List.of(E...)`·`Arrays.asList(T...)` 소스에 `@SafeVarargs`와 `@SuppressWarnings("varargs")`가 함께 붙어 있는 이유예요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 5 | 제네릭과 raw 타입, unchecked 경고, `@SuppressWarnings` | JSR 14, JLS §4.8, §5.1.9 |
| 7 | `@SafeVarargs` 도입, 제네릭 가변인자 경고를 **선언 쪽**에도 표시(`Possible heap pollution…`) | JSR 334(Project Coin) |
| 9 | `private` 인스턴스 메서드에도 `@SafeVarargs` 허용 | JEP 213 |
| 16 | `instanceof`에 안전하게 확인 가능한 제네릭 타입 허용(`c instanceof List<String>`, `c`가 `Collection<String>`일 때). `o instanceof List<?>`는 자바 5부터 가능 | JEP 394 |

### 🔁 다른 언어로 치면

- **Kotlin**: raw 타입이 없어요. 자바의 raw `List`는 Kotlin에서 `List<*>`(스타 프로젝션)로 보여서, 꺼낸 값은 `Any?`예요. 가변인자 `vararg items: T`는 `Array<out T>`라 저장 구멍이 막혀 있어요.
- **C#**: 제네릭이 실체화되어 있어서 raw 타입도, 힙 오염도 없어요. `List<string>`에 `int`가 들어갈 경로 자체가 없어요.
- **TypeScript**: `any`가 자바의 raw 타입 같은 역할이에요. `any`를 거치면 검사가 꺼지고, 틀린 값이 한참 뒤에 드러나요. `unknown`이 자바의 `List<?>`처럼 안전한 대체품이에요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`@SuppressWarnings("unchecked")`를 붙이면 안전해진다"
> **사실**: 경고만 숨길 뿐, 실행 중 검사가 없는 건 그대로예요. 안전하다는 **근거가 있을 때** 그 근거를 주석으로 남기고 가장 좁은 범위에 붙이는 거예요. 클래스 전체에 붙어 있다면 그 클래스는 힙 오염 검사가 꺼져 있다고 봐야 해요.

> [!bug] 🙅 흔한 오해: "`@SafeVarargs`를 붙이면 컴파일러가 안전한지 검사해 준다"
> **사실**: 컴파일러는 붙인 **자리**(가변인자인지, 재정의 불가인지)만 검사해요. 본문이 배열을 저장하거나 반환해도 오류가 나지 않아요(`-Xlint:varargs`가 일부를 경고할 뿐). 그래서 잘못 붙이면 경고 없는 힙 오염이 생겨요.

> [!bug] 🙅 흔한 오해: "raw `List`나 `List<Object>`나 똑같다"
> **사실**: `List<Object>`는 "무엇이든 담는다"고 선언한 제네릭 타입이라 검사가 살아 있어서 `List<String>`을 대입할 수 없어요. raw `List`는 검사를 끈 타입이라 무엇이든 대입되고 무엇이든 넣을 수 있어요. 그 차이가 힙 오염의 유무예요(3절 표).

### 🏭 20년차 실무 노트

- **빌드에서 `-Xlint:unchecked,rawtypes`를 켜고 새 경고를 막으세요.** 오래된 코드베이스는 경고가 수백 개라 다 고칠 수 없어요. 그래도 새로 생기는 경고는 리뷰에서 막거나(정적 분석, 경고 수 상한), 모듈 단위로 `-Werror`를 켜면 뒷문이 늘어나지 않아요.
- **raw 타입을 돌려주는 API는 경계에서 바로 감싸세요.** JPA 네이티브 쿼리, 옛 라이브러리, 리플렉션 결과처럼 raw 타입이나 `Object`가 들어오는 곳에 변환 메서드를 하나 두고 거기서 원소 타입을 확인·변환해요. 오염이 시스템 안쪽까지 퍼지면 찾기 어려워요.
- **"절대 실패할 리 없는" `contains`·`remove`·`Map.get`이 실패하면 힙 오염을 의심하세요.** `Long`과 `Integer`, `Long`과 `BigDecimal`처럼 값은 같아 보이고 `equals`는 다른 타입이 섞인 경우가 많아요. 디버거로 원소의 `getClass()`를 확인하면 바로 보여요.

> [!danger] 🔥 실무 사고 — "이미 정산한 주문이 또 정산됐어요"
> **증상**: 정산 배치가 같은 주문을 두 번 정산했어요. 이미 처리한 주문 ID를 `List<Long> processedIds`에 모아 두고 `processedIds.contains(order.getId())`로 거르는 코드였는데, 거르기가 한 번도 동작하지 않았어요. 예외도 로그도 없었어요. 며칠 뒤 다른 개발자가 같은 리스트를 `for (Long id : processedIds)`로 돌리다 `class java.math.BigDecimal cannot be cast to class java.lang.Long`을 만나고서야 원인이 드러났어요.
> **원인**: `processedIds`는 `em.createNativeQuery("SELECT order_id FROM settlement …").getResultList()`의 결과였어요. `getResultList()`는 raw `List`를 돌려주고, `List<Long>`에 담는 unchecked 변환 경고는 DAO 클래스 전체에 붙은 `@SuppressWarnings("unchecked")`에 묻혀 있었어요. 네이티브 쿼리의 숫자 컬럼은 DB·드라이버·JPA 구현(과 그 버전)에 따라 `BigDecimal`, `BigInteger`, `Long` 등 제각각으로 오는데, 이 팀의 환경(Oracle `NUMBER` 컬럼)에서는 `BigDecimal`이었어요. `Long`과 `BigDecimal`은 `equals`가 `false`라 `contains`가 늘 실패했어요(2절 ③).
> **해결**: 결과를 `List<?>`로 받아 `((Number) o).longValue()`로 명시 변환하는 메서드를 DAO 경계에 두고, 클래스 단위 `@SuppressWarnings`를 지웠어요. 처리 여부는 리스트가 아니라 DB의 유니크 제약으로도 막았어요.
> **교훈**: 힙 오염은 예외보다 **조용히 틀린 결과**로 더 자주 나타나요. raw 타입이 들어오는 경계에서 타입을 확정하고, `@SuppressWarnings`는 근거가 있는 한 줄에만 붙이세요.

### 🎤 면접 포인트

> [!question]- Q. 힙 오염이란 무엇이고, 어떻게 생기나요?
> **답변 뼈대**: 매개변수화된 타입의 변수가 그 타입이 아닌 객체를 가리키는 상태입니다. 예를 들어 `List<String>` 변수가 가리키는 리스트에 `Integer`가 들어 있는 경우입니다. 타입 소거 때문에 실행 중에는 타입 인자를 검사할 수 없어서, raw 타입을 거쳐 값을 넣거나, unchecked 캐스트를 하거나, 제네릭 가변인자 배열을 잘못 다루면 생깁니다. 넣을 때는 아무 일이 없다가, 나중에 그 값을 구체 타입으로 꺼내는 지점에서 컴파일러가 넣은 캐스트가 실패해 `ClassCastException`이 나서 원인 추적이 어렵습니다. 컴파일러는 이런 지점마다 unchecked 경고를 내기 때문에, 경고를 없애거나 안전이 증명된 곳에만 좁게 억제하는 게 기본 방어입니다.
> **꼬리 질문** → "`@SafeVarargs`는 언제 붙이나요?" → 제네릭 가변인자 메서드가 가변인자 배열에 값을 저장하지 않고, 배열 참조를 밖으로 노출하지 않을 때 붙입니다. 재정의되면 약속이 깨질 수 있어서 `static`, `final`, `private` 메서드와 생성자에만 붙일 수 있고, 컴파일러가 본문의 안전성을 검사하지는 않는 약속입니다. `List.of`, `Arrays.asList`가 예입니다. 확신이 없으면 가변인자 대신 `List`를 받는 게 안전합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4.1): `HeapPollution.java`(①\~④), `Varargs.java`(경고 4개, (a)\~(d)), `RawErrors.java`(오류 3개), `javap -c`(`anewarray java/util/List`, `anewarray java/lang/Object`), 퀴즈 1(`-Xlint:varargs` 경고), 퀴즈 2(`3 [1, 2, 셋]` 후 CCE)
- JLS §4.8(raw 타입), §4.12.2(힙 오염), §5.1.9(unchecked 변환), §9.6.4.7(`@SafeVarargs`), §15.12.4.2(가변인자 호출의 배열 생성)
- JDK 25 소스 `java.lang.SafeVarargs`(`@since 1.7`), `java.util.List.of`·`java.util.Arrays.asList`(`@SafeVarargs` + `@SuppressWarnings("varargs")`), `Collections.checkedList`
- JSR 334(Project Coin) · JEP 213 · Joshua Bloch, 『Effective Java』 3판 아이템 26(raw 타입은 사용하지 말라)·27(비검사 경고를 제거하라)·32(제네릭과 가변인수를 함께 쓸 때는 신중하라)
