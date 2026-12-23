---
id: "04-17"
title: equals와 hashCode
part: "[[04-00_객체지향_기본_지도]]"
level: 2
since: ""
checked_jdk: 25
status: review
prereq: ["[[04-16_Object_클래스]]", "[[04-10_메서드_오버라이딩]]"]
aliases: [equals, hashCode, 동일성, 동등성, identity, equality, ==와 equals, equals 계약, hashCode 계약, 반사성, 대칭성, 추이성, 일관성, Objects.hash, 해시 충돌, 가변 키, HashSet contains false, record equals, BigDecimal equals]
tags: [java/oop, java/collections, level/2]
---

# 04-17. equals와 hashCode — "같다"의 두 가지 뜻과 그 계약

> [!abstract] 🧭 이 노트의 자리
> **앞에서** `Object`의 메서드 지도를 그렸어요([[04-16_Object_클래스|04-16]]). `equals`의 기본은 "같은 객체인가", `hashCode`의 기본은 객체마다 다른 정체성 해시였죠.
> **이 노트**에서는 "**같은 객체**"(동일성)와 "**같은 값**"(동등성)을 구별하고, 값으로 비교하는 클래스가 지켜야 할 **`equals`와 `hashCode`의 계약**을 봐요. `HashMap`이 두 메서드를 어떻게 쓰는지 애니메이션으로 따라가고, 계약이 깨졌을 때 컬렉션에서 생기는 일을 실험으로 확인해요.
> **다음**에는 `Object`의 나머지 세 메서드 `toString`·`clone`·`finalize`를 봐요: [[04-18_toString·clone·finalize|04-18 toString·clone·finalize]]
>
> **본편** 약 30분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2 · ⭐ 핵심

## 1. 한 문장으로, 그리고 비유

> **`==`는 두 참조가 같은 객체인지(동일성), `equals`는 두 객체가 같은 값을 뜻하는지(동등성)를 물어요. `hashCode`는 해시 기반 컬렉션이 객체를 빨리 찾으려고 쓰는 "구역 번호"라서, `equals`로 같은 두 객체는 반드시 같은 `hashCode`를 내야 해요.**

> [!tip] 🏭 자바 공장 비유 — 물류 창고의 구역 번호와 신분 확인
> 거대한 물류 창고(`HashMap`)는 물건을 넣을 때 **구역 번호**(`hashCode`)부터 계산해 그 구역에 둬요. 찾을 때도 같은 계산으로 구역을 정하고, 그 구역에 있는 물건만 **하나씩 신분 확인**(`equals`)해요. 덕분에 창고 전체를 뒤지지 않아요.
> 그런데 "같은 물건"인데 구역 번호를 다르게 계산하면? 엉뚱한 구역을 뒤지다 "없음"이라고 답해요. 구역 번호가 같다고 같은 물건은 아니에요(같은 구역에 여러 물건이 있을 수 있죠). 하지만 **같은 물건이면 구역 번호는 반드시 같아야** 해요. 이게 계약의 핵심이에요.
>
> **비유가 깨지는 지점**: 진짜 물건은 창고에 넣은 뒤 모양이 바뀌지 않지만, 자바 객체는 넣은 뒤 필드를 바꿀 수 있어요. 그러면 구역 번호가 바뀌어 **넣어 둔 물건을 영영 못 찾는** 일이 생겨요(5절).

## 2. 왜 필요할까 — 컬렉션은 `equals`와 `hashCode`로 "같음"을 판단해요

```java
Set<Point> visited = new HashSet<>();
visited.add(new Point(1, 2));
visited.contains(new Point(1, 2));    // true여야 할 것 같지만…
```

`contains`, `remove`, `indexOf`, `Map.get`, `distinct()`처럼 "같은 것을 찾는" 동작은 대부분 **`equals`(와 해시 컬렉션이면 `hashCode`)를 불러요**(예외: `TreeSet`·`TreeMap`은 `compareTo`, `IdentityHashMap`은 `==`). `Object`의 기본 `equals`는 "같은 객체인가"라서, 좌표가 같은 **새** `Point`는 "다른 것"이에요. 값으로 다뤄야 하는 클래스(좌표, 금액, 주문 번호, 이메일…)는 두 메서드를 **함께** 재정의해야 컬렉션과 제대로 어울려요.

## 3. 동일성(`==`) vs 동등성(`equals`)

| | `==` (참조끼리) | `equals` |
|---|---|---|
| 묻는 것 | **같은 객체**인가(위치가 같은가) | **같은 값**을 뜻하는가 |
| 바꿀 수 있나 | ❌ 언어가 정함 | ✅ 클래스가 정의(재정의) |
| `Object`의 기본 | — | `this == obj` (동일성과 같음) |
| `null` | `null == null`은 `true` | `x.equals(null)`은 `false`, `null.equals(x)`는 NPE |

참조 타입을 `==`로 비교하는 건 "같은 객체인지"가 정말 궁금할 때뿐이에요. 문자열과 박싱된 숫자를 `==`로 비교하는 실수가 특히 흔해요. 리터럴 문자열은 같은 객체를 공유하고(문자열 풀), `Integer`는 기본으로 -128~127만 캐시되어 **우연히** `==`가 `true`가 나오기도 하거든요 → [[07-02_String_Pool과_intern|07-02 String Pool과 intern]], [[07-11_래퍼_클래스와_오토박싱|07-11 래퍼 클래스와 오토박싱]]

## 4. 🎬 `HashMap`은 두 메서드를 어떻게 쓸까

![[04-17_equals-hashcode.svg]]

> [!note] 🎬 장면 해설
> ① `put`은 키의 `hashCode()`(994)로 **칸 번호**(2)를 계산해 그 칸에 저장해요.
> ② `get`은 같은 계산으로 칸을 찾고, 그 칸의 키와 **해시가 같은지** 본 뒤 `equals`로 확인해요. 내용이 같은 **새** 객체로도 찾아져요.
> ③ `hashCode`를 재정의하지 않으면 새 객체의 해시는 제각각이라 **엉뚱한 칸**으로 가요. 칸이 비어 있으니 `equals`는 **불려 보지도 못하고** `null`이에요.
> ④ `equals`만 재정의하지 않으면 같은 칸까지는 와도, 기본 `equals`가 "같은 객체인가?"로 답해 `false`예요.
> ⑤⑥ `"Aa"`와 `"BB"`는 해시가 둘 다 2112라 **같은 칸에 줄을 서요**(충돌). 그래도 `equals`로 하나씩 확인하니 정확히 찾아요. 충돌은 느려질 뿐 틀리지 않아요.
> ⑦ 넣은 뒤 키의 필드를 바꾸면 해시가 바뀌어(1118 → 14번 칸) 찾지 못해요. 2번 칸의 항목은 **아무도 못 꺼내는 고아**가 돼요.
> ⑧ 그래서 계약: **`equals`가 같으면 `hashCode`도 같아야** 해요. 반대(해시가 같으면 `equals`도 같다)는 필요 없어요.

실습 `EqualsHash.java`에서 네 가지 클래스로 확인했어요. `a`와 `b`는 **내용이 같은 서로 다른 객체**예요.

```text
NoOverride  a.equals(b)=false 해시같음=false contains(b)=false add 두 번 뒤 size=2
EqualsOnly  a.equals(b)=true  해시같음=false contains(b)=false add 두 번 뒤 size=2   ← equals만 재정의
Good        a.equals(b)=true  해시같음=true  contains(b)=true  add 두 번 뒤 size=1
record      a.equals(b)=true  해시같음=true  contains(b)=true  add 두 번 뒤 size=1
```

`EqualsOnly`가 가장 위험해요. `a.equals(b)`는 `true`인데 `HashSet`에서는 못 찾고, **중복이 들어가요.** 직접 `equals`를 불러 보는 테스트는 통과하니 버그가 숨어 있다가 운영에서 터져요.

## 5. 계약 — 지켜야 할 규칙들

### `equals`의 계약 (null이 아닌 x, y, z에 대해)

| 규칙 | 뜻 |
|---|---|
| **반사성** | `x.equals(x)`는 `true` |
| **대칭성** | `x.equals(y)`와 `y.equals(x)`는 같은 답 |
| **추이성** | `x.equals(y)`이고 `y.equals(z)`면 `x.equals(z)` |
| **일관성** | 객체가 안 바뀌면 몇 번을 불러도 같은 답 |
| **null 아님** | `x.equals(null)`은 `false`(예외 ❌) |

대칭성과 추이성은 생각보다 쉽게 깨져요(`Contract.java`).

```java
// 대칭성 위반: 다른 타입(String)과도 "같다"고 답함
ci.equals("java") → true,   "java".equals(ci) → false
list.contains("java") → false     ← ArrayList는 o.equals(원소)로 부름: 어느 쪽 equals가 불리느냐에 따라 결과가 달라짐

// 추이성 위반: 상속으로 비교 필드(color) 추가
red.equals(plain) → true, plain.equals(blue) → true, red.equals(blue) → false
```

**다른 타입과 같다고 하지 말 것**, 그리고 **상속으로 비교 필드를 추가하지 말 것**. 값 클래스는 `final`로 닫거나 `record`로 만들고, 필드를 더하고 싶으면 상속 대신 **합성**(새 클래스가 `Point`를 필드로 가짐)을 써요 → [[04-21_상속보다_합성|04-21 상속보다 합성]]

### `hashCode`의 계약

1. **`equals`가 같으면 `hashCode`도 같아야** 해요(필수). 깨지면 해시 컬렉션이 고장 나요.
2. 객체가 안 바뀌면 같은 값을 돌려줘야 해요(한 실행 안에서).
3. `equals`가 다르면 `hashCode`가 **달라도 되고 같아도 돼요**(충돌 허용). 다만 잘 퍼질수록 빨라요.

### 제대로 만드는 법

```java
static final class Good {
    final int x, y;
    @Override public boolean equals(Object o) {
        if (this == o) return true;                              // ① 같은 객체면 바로 true (빠른 길)
        return o instanceof Good p && x == p.x && y == p.y;      // ② 타입 확인(null도 여기서 false) ③ 필드 비교
    }
    @Override public int hashCode() { return Objects.hash(x, y); }   // ④ equals에 쓴 필드로만
}
```

- **`equals`에 쓴 필드만으로 `hashCode`를 계산해요.** `equals`에 안 쓴 필드를 `hashCode`에 넣으면 규칙 1이 깨져요.
- 매개변수 타입은 반드시 **`Object`**(04-10의 `equals(BadPoint)` 사고), `@Override` 필수.
- 손으로 쓰지 말고 **`record`** 를 쓰면 모든 필드로 정확한 `equals`·`hashCode`가 자동으로 생겨요(실제 코드는 실행 중에 JDK가 만들어 연결, 🔎 더 깊이). 일반 클래스라면 IDE의 생성 기능을 써요.

> [!warning] ⚠️ 함정 세 가지: 가변 키, 실수(double), BigDecimal
> ```text
> 가변 키 변경 후: get(k)=null, get(new(1,2))=null, size=1, containsValue(보물)=true
> 0.0 == -0.0 → true,  Double.valueOf(0.0).equals(-0.0) → false
> NaN == NaN → false,  Double.valueOf(NaN).equals(NaN) → true
> 1.0 equals 1.00 → false, compareTo → 0, HashSet 크기 2 vs TreeSet 크기 1
> ```
> - **가변 키**: 해시 컬렉션에 넣은 뒤 `equals`·`hashCode`에 쓰이는 필드를 바꾸면 그 항목은 **고아**가 돼요(⑦). 키는 불변 객체로 → [[04-20_불변_객체|04-20 불변 객체]]
> - **`double` 필드**: `==`로 비교하면 `NaN`이 자기 자신과 다르고 `-0.0`과 `0.0`이 같다고 나와 계약이 꼬여요. `Double.compare(a, b) == 0`과 `Double.hashCode(d)`를 써요(`record`는 이렇게 해 줘요).
> - **`BigDecimal`**: `equals`는 **값과 소수 자릿수(scale)** 까지 봐서 `1.0`과 `1.00`이 달라요. 반면 `compareTo`는 값만 봐서 같다고 해요. 그래서 `HashSet`(equals 기준)과 `TreeSet`(compareTo 기준)이 다른 답을 내요 → [[07-13_BigInteger와_BigDecimal|07-13 BigInteger와 BigDecimal]]

> [!example]- 🔮 예측해 보기: `equals(Pt)`라고 쓰면 어디까지 동작할까? (클릭해서 정답 확인)
> ```java
> class Pt {
>     final int x;
>     Pt(int x) { this.x = x; }
>     public boolean equals(Pt o) { return o != null && x == o.x; }     // 매개변수가 Object가 아님
> }
> Pt p = new Pt(1), q = new Pt(1);
> Object o = q;
> System.out.println(p.equals(q) + " " + p.equals(o) + " " + List.of(p).contains(q));
> ```
> **정답**: `true false false`
> **해설**: `equals(Pt)`는 재정의가 아니라 **오버로딩**이에요. 어느 메서드를 부를지는 **컴파일할 때 변수 타입**으로 정해지니, `Pt` 변수를 넘기면 내가 만든 것이, `Object` 변수를 넘기면 `Object.equals`(같은 객체인가)가 불려요. 컬렉션은 언제나 `equals(Object)`를 부르니 `contains`는 `false`예요.
> **흔한 오해**: "직접 `equals`를 불러 봤더니 `true`니까 잘 만들었다." 단위 테스트에서 `p.equals(q)`만 확인하면 이 버그는 통과해요. `assertEquals(p, q)`나 `Set`에 넣어 보는 테스트가 필요해요.
> **더 생각해 보기**: `@Override`를 붙였다면 컴파일러가 바로 막아 줬을 거예요. `record`로 만들면 이 실수 자체가 없어져요.

**핵심 정리** — 값 클래스는 `equals`·`hashCode`를 **반드시 함께**, 같은 필드로, `Object` 매개변수로. 가장 쉬운 정답은 `record`. 해시 컬렉션의 키는 불변으로.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `==` = 같은 객체(동일성), `equals` = 같은 값(동등성). `Object.equals`의 기본은 `==`
> 2. 해시 컬렉션: `hashCode`로 **칸**을 찾고 → 해시 비교 → `equals`로 **확인**
> 3. **`equals`가 같으면 `hashCode`도 같아야**(필수). 해시가 같아도 `equals`는 다를 수 있음(충돌 OK)
> 4. `equals`만 재정의 → `HashSet`에 중복, `contains` 실패. 둘은 **항상 함께**
> 5. `equals` 계약: 반사·대칭·추이·일관·`null`이면 `false`. 다른 타입과 같다 하지 말 것, 상속으로 비교 필드 추가 금지
> 6. 만드는 법: `this == o` → `instanceof` 패턴 → 필드 비교, `Objects.hash(같은 필드)`. 가장 좋은 건 **`record`**
> 7. 함정: 가변 키(고아 항목), `double`(`Double.compare`), `BigDecimal`(`1.0` ≠ `1.00`, `compareTo`는 같음)

## 7. ✅ 스스로 설명해 보기

- [ ] `HashMap.get`이 `hashCode`와 `equals`를 쓰는 순서를 애니메이션 없이 설명할 수 있다
- [ ] `equals`만 재정의했을 때 `HashSet`에서 생기는 두 가지 문제를 말할 수 있다
- [ ] 상속으로 비교 필드를 추가하면 추이성이 깨지는 예를 들 수 있다
- [ ] 가변 키가 위험한 이유를 칸 번호로 설명할 수 있다

> [!example]- 🧩 퀴즈 1: `set.size()`는? (클릭해서 정답 확인)
> ```java
> record Email(String value) {}
> Set<Object> set = new HashSet<>();
> set.add(new Email("a@x.com"));
> set.add(new Email("a@x.com"));
> set.add("a@x.com");
> set.add(new Email("A@x.com"));
> ```
> **정답**: `3`
> **해설**: 두 `Email("a@x.com")`은 `record`의 `equals`로 같아 하나로 합쳐져요. 문자열 `"a@x.com"`은 **타입이 다르니** 다른 원소예요(대칭성을 지키려면 이래야 해요). `"A@x.com"`은 대소문자가 달라 다른 값이에요. 이메일을 대소문자 무시로 비교하고 싶다면 생성자에서 **소문자로 정규화**해 저장하는 게 정석이에요(`equals`를 비틀지 말고).

> [!example]- 🧩 퀴즈 2: 이 `hashCode`는 계약을 지킬까요? (클릭해서 정답 확인)
> ```java
> @Override public int hashCode() { return 42; }
> ```
> **정답**: **지켜요.** 하지만 성능이 최악이에요.
> **해설**: 모든 객체가 같은 해시면 "`equals`가 같으면 해시가 같다"는 규칙은 당연히 만족해요. 대신 모든 키가 **한 칸에 몰려** `HashMap`이 사실상 리스트(또는 트리)가 돼요. 원소가 많으면 `get`이 O(1)에서 O(n)으로 느려져요. 트리화도 도움이 안 돼요. 해시가 전부 같으면 트리는 키가 `Comparable`일 때만 순서를 정할 수 있고, 아니면 결국 양쪽 가지를 다 뒤지거든요. 계약은 "정확성", 고른 분산은 "성능"의 문제예요 → [[10-09_HashMap_동작_원리|10-09 HashMap 동작 원리]]

> [!success] ➡️ 다음 노트
> [[04-18_toString·clone·finalize|04-18 toString·clone·finalize]] — 디버깅의 친구 `toString`을 잘 쓰는 법, 왜 `clone`은 "망가진 설계"로 불리는지, 그리고 `finalize`가 퇴장하게 된 이유를 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`HashMap`의 칸 계산과 비교 순서, `record`의 equals, `String`의 해시 캐시와 HashDoS, 정체성 해시) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/04-17/` (`EqualsHash.java`, `Contract.java`)

> [!todo] 🛠️ 실습 1 — 계약이 깨지면 컬렉션에서 생기는 일
> ```bash
> cd _examples/04-17
> java EqualsHash.java
> java Contract.java
> ```

> [!todo] 🛠️ 실습 2 — `record`의 equals는 어떻게 만들어질까
> ```bash
> javac -d out EqualsHash.java && javap -c -p -v -cp out 'EqualsHash$Point' | grep -E "invokedynamic|BootstrapMethods" -A1
> ```

### 🔬 내부 동작

#### `HashMap`의 칸 계산과 비교 순서

`HashMap`은 칸 번호를 이렇게 계산해요(JDK 25 `HashMap.hash`).

```java
int h = key.hashCode();
int hash = h ^ (h >>> 16);          // 위쪽 16비트를 아래로 섞기
int index = (table.length - 1) & hash;   // 칸 수가 2의 거듭제곱이라 나머지 대신 & (03-06)
```

칸 수가 16이면 해시의 **아래 4비트**만 칸 번호에 쓰여서, 위쪽 비트만 다른 해시들이 한 칸에 몰릴 수 있어요. `h ^ (h >>> 16)`은 위쪽 비트를 아래로 섞어 그걸 줄여요. 그리고 칸 안에서 키를 찾을 때는 **해시 값 비교 → 같은 객체(`==`) 확인 → `equals`** 순서로 봐요. 해시가 다르면 `equals`는 부르지도 않아서, `equals`가 비싼 객체라도 대부분의 비교는 정수 비교 한 번으로 끝나요. 한 칸에 8개 넘게 몰리면(그리고 칸이 64개 이상이면) 연결 리스트를 **트리**로 바꿔, 키들의 해시가 서로 다르거나 `Comparable`이라면 최악을 O(log n)으로 막아요 → [[10-09_HashMap_동작_원리|10-09 HashMap 동작 원리]]

#### `record`의 `equals`·`hashCode`는 `invokedynamic`

`record Point(int x, int y)`의 `equals`를 `javap`로 열면 본문이 `invokedynamic … ObjectMethods`(부트스트랩 인자 `"x;y"`) 한 줄이에요. 컴파일러가 코드를 직접 쓰는 대신, **처음 호출될 때** JDK의 `java.lang.runtime.ObjectMethods`가 필드 목록을 보고 비교 코드를 만들어 연결해요. 그래서 실험에서 `record Point(1,2).hashCode()`가 `33`(`31 * 1 + 2`)으로, `Objects.hash(1, 2)`의 `994`와 달랐어요. `record`의 해시 계산 방식은 **명세되지 않은 구현 세부**라 특정 값에 기대면 안 돼요 → [[15-07_invokedynamic과_MethodHandle|15-07 invokedynamic과 MethodHandle]]

#### `String`의 해시는 한 번만 계산해요

`String.hashCode()`는 `s[0]*31^(n-1) + … + s[n-1]` 공식이고, 계산한 값을 객체 안 필드에 **캐시**해요. 문자열은 불변이라 가능한 일이에요. 반면 공식이 공개되어 있어 "해시가 같은 문자열"을 대량으로 만들기 쉬워요(`"Aa"`·`"BB"`처럼 이어 붙이면 2ⁿ개). 공격자가 이런 키를 대량으로 보내 `HashMap`을 리스트로 만들어 서버 CPU를 태우는 공격(HashDoS)이 2011년 여러 언어를 덮쳤어요. 자바는 먼저 JDK 7u6에서 문자열 키용 대체 해시(기본 꺼짐)를 넣었다가, JDK 8에서 **트리화**(JEP 180)로 대응 방식을 바꾸며 그 대체 해시를 없앴어요.

#### 정체성 해시는 머리말에

재정의하지 않은 `hashCode()`(= `System.identityHashCode(o)`)는 처음 불릴 때 만들어져 객체 머리말에 기록돼요(04-02). 그래서 GC가 객체를 옮겨도 그대로예요. 값과 상관없이 "이 객체"를 키로 쓰고 싶을 땐 `IdentityHashMap`을 써요 → [[10-16_특수_목적_Map|10-16 특수 목적 Map]]

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | `Object.equals`·`hashCode`와 계약 | JLS 1판 |
| 1.2 | 컬렉션 프레임워크: `HashMap`·`HashSet` 추가(1.0의 `Hashtable`부터 이미 계약에 의존) | |
| 7 | `Objects.equals`·`Objects.hash` | |
| 8 | `HashMap` 칸 트리화(충돌 공격 대응) | JEP 180 |
| 16 | `record`: `equals`·`hashCode`·`toString` 자동 생성(`invokedynamic`) | JEP 395 |
| 28(예정) | 값 객체(Preview): 정체성이 없는 객체의 `==`는 필드 값 비교 | JEP 401 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`hashCode`가 같으면 같은 객체(또는 같은 값)다"
> **사실**: 해시는 `int`(약 43억 가지)라서 서로 다른 값이 같은 해시를 갖는 건 피할 수 없어요(`"Aa"`·`"BB"`). 해시가 같다는 건 "**같을 수도 있으니 `equals`로 확인해 봐**"라는 뜻일 뿐이에요.

> [!bug] 🙅 흔한 오해: "`equals`는 `getClass()`로 비교해야 정확하다"
> **사실**: `getClass() != o.getClass()`를 쓰면 대칭성·추이성은 지키지만, 부모 타입 객체와 **아무 필드도 안 바꾼 자식** 객체가 영원히 다르다고 나와요(예: 프록시나 익명 하위 클래스). 프레임워크가 만든 하위 클래스(JPA 프록시 등)와도 비교가 깨져요. 값 클래스라면 `final` + `instanceof`(또는 `record`)가 대부분의 경우 정답이에요. 상속 계층에서 값 비교가 꼭 필요하면 설계부터 다시 봐요.

### 🏭 20년차 실무 노트

- **값 객체는 `record`, 엔티티는 식별자로.** 주문·회원처럼 "**같은 대상인가**"가 중요한 엔티티는 비즈니스 식별자(주문 번호)로 비교하고, 금액·주소처럼 "**같은 값인가**"가 중요한 값 객체는 모든 필드로 비교해요.
- **Lombok `@Data`/`@EqualsAndHashCode`를 엔티티에 쓰지 마세요.** 모든 필드(연관 객체·컬렉션 포함)를 비교에 넣어 지연 로딩을 건드리거나, 양방향 관계에서 무한 재귀(04-16 사고와 같은 모양)가 나요.
- **`equals`를 바꾸면 `compareTo`도 확인해요.** `TreeSet`·`TreeMap`은 `equals`가 아니라 `compareTo`로 같음을 판단해요. 둘이 다르면 `HashSet`과 `TreeSet`이 다른 결과를 내요(`BigDecimal` 사례) → [[10-07_Comparable과_Comparator|10-07 Comparable과 Comparator]]

> [!danger] 🔥 실무 사고 — "저장한 주문 항목이 Set에서 안 지워져요"
> **증상**: 주문 수정 화면에서 항목을 삭제했는데, 저장 후 다시 열면 항목이 그대로 있었어요. 신규 주문에서만 생기고, 한 번 조회해 온 주문에서는 멀쩡했어요.
> **원인**: JPA 엔티티 `OrderItem`의 `equals`·`hashCode`를 **DB가 만들어 주는 `id`** 로 구현했어요. 새 항목은 `id`가 `null`인 상태로 `Set<OrderItem>`에 들어가 "`null` 기준 해시"의 칸에 저장됐고, 저장(`persist`)되면서 `id`가 채워지자 **해시가 바뀌었어요.** 그 뒤의 `items.remove(item)`은 새 해시의 칸을 뒤졌고, 항목은 옛 칸에 고아로 남아 지워지지 않았어요(애니메이션 ⑦과 같은 구조).
> **해결**: 생성 시점에 정해지고 바뀌지 않는 **비즈니스 키**(또는 애플리케이션이 만드는 UUID)로 `equals`·`hashCode`를 구현했어요. 그런 키가 없는 경우에는 `hashCode`를 클래스마다 고정값으로 두고 `equals`는 `id`가 있을 때만 비교하는 방식을 썼어요.
> **교훈**: `hashCode`에 쓰는 필드는 객체가 해시 컬렉션 안에 있는 **동안 절대 바뀌면 안 돼요.** "나중에 채워지는 값"(DB 생성 ID, 지연 계산 값)은 해시의 재료가 될 수 없어요.

### 🎤 면접 포인트

> [!question]- Q. `equals`를 재정의할 때 `hashCode`도 재정의해야 하는 이유는?
> **답변 뼈대**: `hashCode` 계약상 `equals`로 같은 두 객체는 같은 해시 코드를 반환해야 합니다. `HashMap`·`HashSet`은 해시 코드로 버킷을 먼저 찾고 그 안에서 `equals`로 비교하는데, `hashCode`를 재정의하지 않으면 논리적으로 같은 객체가 서로 다른 정체성 해시를 가져 다른 버킷으로 가게 되고, `equals`는 호출되지도 않습니다. 그 결과 `contains`·`get`이 실패하고 같은 값이 중복 저장됩니다. 반대로 해시가 같은 다른 객체(충돌)는 허용되며 `equals`로 구별됩니다.
> **꼬리 질문** → "`equals` 구현 시 `instanceof`와 `getClass()` 중 무엇을 쓰나요?" → 값 클래스를 `final`로 만들고 `instanceof`를 쓰는 것이 일반적입니다. `instanceof`는 하위 클래스가 비교 필드를 추가하면 대칭성·추이성이 깨질 수 있고, `getClass()`는 계약은 지키지만 프록시 등 하위 클래스와의 비교가 항상 실패해 리스코프 치환 원칙을 어깁니다. Java 16 이후에는 `record`를 쓰는 것이 가장 간단합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): `EqualsHash.java` 출력(네 클래스 비교, `Good` 994 / `record` 33, 가변 키 고아, `"Aa"`/`"BB"` 2112, `-0.0`·`NaN`, `BigDecimal` `HashSet` 2 vs `TreeSet` 1), `Contract.java` 출력(대칭성·추이성 위반, `ArrayList.contains`), `javap`의 `invokedynamic … ObjectMethods`와 부트스트랩 인자 `x;y`, JDK 25 `ArrayList.indexOf`의 `o.equals(es[i])`
- `java.lang.Object#equals`·`#hashCode`, `java.lang.runtime.ObjectMethods` Javadoc, JDK 25 `HashMap.java` 소스(`hash()`, `getNode`, 구현 노트의 트리화 조건), `java.math.BigDecimal#equals` Javadoc(JDK 25)
- JLS 25 §8.10.3 (Record Members: 암묵적 `equals`·`hashCode`), JEP 180 (Handle Frequent HashMap Collisions with Balanced Trees), JEP 395, JEP 401
- Joshua Bloch, *Effective Java* 3판 아이템 10·11 (대칭성의 `CaseInsensitiveString`, 추이성의 `ColorPoint` 예)
