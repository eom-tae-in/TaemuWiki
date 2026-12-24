---
id: "04-16"
title: Object 클래스
part: "[[04-00_객체지향_기본_지도]]"
level: 1
since: ""
checked_jdk: 25
status: review
prereq: ["[[04-09_상속과_super]]", "[[04-11_다형성]]"]
aliases: [Object, java.lang.Object, 최상위 클래스, 모든 클래스의 조상, Object 메서드, getClass, hashCode, equals, toString, clone, finalize, wait, notify, notifyAll, java.util.Objects, Objects.equals, Objects.hash, requireNonNull]
tags: [java/oop, java/lang, level/1]
---

# 04-16. Object 클래스 — 모든 객체가 물려받는 11개의 메서드

> [!abstract] 🧭 이 노트의 자리
> **앞에서** `extends`가 없으면 `extends Object`가 들어간다는 것(04-09), 그리고 `Point@251a69d7` 같은 출력이 `Object`에서 온다는 것(04-02)을 봤어요.
> **이 노트**에서는 그 `Object` 클래스를 한 장의 **지도**로 정리해요. 모든 객체가 갖는 11개 메서드가 각각 무슨 역할이고, 언제 재정의해야 하고, 어느 노트에서 깊이 다루는지 연결해요. `Object`의 짝꿍인 `java.util.Objects` 도구 상자도 봐요.
> **다음**에는 11개 중 가장 중요하고 가장 많이 틀리는 두 메서드, `equals`와 `hashCode`를 애니메이션으로 봐요: [[04-17_equals와_hashCode|04-17 equals와 hashCode]]
>
> **본편** 약 15분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌱 Lv1

## 1. 한 문장으로, 그리고 비유

> **`java.lang.Object`는 자바의 모든 클래스(배열 포함)의 최상위 조상이에요. 필드는 하나도 없고, 모든 객체가 갖춰야 할 기본 능력인 메서드 11개, 즉 자기 소개(`toString`), 같음 판단(`equals`·`hashCode`), 정체 확인(`getClass`), 복제(`clone`), 스레드 대기·깨우기(`wait`·`notify`)를 물려줘요.**

> [!tip] 🏭 자바 공장 비유 — 모든 직원의 기본 근로 계약서
> 공장에 들어오는 **모든 물건**(객체)은 부서와 상관없이 **기본 계약서**(`Object`)에 서명한 상태예요. 계약서에는 "이름표를 보여 줄 수 있다"(`toString`), "다른 물건과 같은지 답할 수 있다"(`equals`), "보관함 번호를 댈 수 있다"(`hashCode`), "어느 설계도로 만들어졌는지 말할 수 있다"(`getClass`) 같은 기본 조항이 있어요.
> 기본 조항의 내용은 아주 단순해요. "같은지"는 "**나 자신인지**"만 보고, 이름표는 "**설계도 이름@번호**"만 적혀 있어요. 그래서 대부분의 부서(클래스)는 자기 물건에 맞게 **조항을 고쳐 써요**(재정의).
>
> **비유가 깨지는 지점**: 몇몇 조항(`getClass`, `wait`, `notify`)은 `final`이라 **고쳐 쓸 수 없어요.** JVM 자체가 처리하는 조항이라서예요.

## 2. 왜 필요할까 — "모든 것"을 다루는 코드

`Object`가 공통 조상이라서 이런 코드가 가능해요.

```java
List<Object> mixed = List.of("문자열", 42, new Point(1, 2), arr.length);
System.out.println(mixed);       // [문자열, 42, Point[x=1, y=2], 2]
```

`println`은 넘겨받은 게 무엇이든 `toString()`을 부르고, `HashMap`은 키가 무엇이든 `hashCode()`와 `equals()`를 불러요. **어떤 객체든 이 메서드들이 있다고 보장**되니까, 라이브러리가 아직 존재하지도 않는 여러분의 클래스를 다룰 수 있어요. 제네릭이 생기기 전(JDK 1.4까지) 컬렉션은 모두 `Object`로 원소를 받았어요 → [[09-01_제네릭이_필요한_이유|09-01 제네릭이 필요한 이유]]

## 3. 메서드 지도

JDK 25의 `Object`가 선언한 메서드를 리플렉션으로 뽑아 봤어요(실습 `ObjectMap.java`).

```text
protected native Object Object.clone() throws CloneNotSupportedException
public boolean Object.equals(Object)
protected void Object.finalize() throws Throwable            @Deprecated(since=9, forRemoval=true)
public final native Class<?> Object.getClass()
public native int Object.hashCode()
public final native void Object.notify()
public final native void Object.notifyAll()
public String Object.toString()
public final void Object.wait() throws InterruptedException
public final void Object.wait(long) throws InterruptedException
public final void Object.wait(long,int) throws InterruptedException
Object의 필드 수 = 0, 부모 = null
```

| 메서드 | 기본 동작 | 재정의? | 깊이 보기 |
|---|---|---|---|
| `boolean equals(Object)` | **같은 객체인가**(`this == obj`) | 값으로 비교할 클래스는 **반드시** | [[04-17_equals와_hashCode\|04-17 equals와 hashCode]] |
| `int hashCode()` | 객체마다 다른 **정체성 해시**(주소 아님, 04-02) | `equals`를 재정의하면 **반드시 같이** | [[04-17_equals와_hashCode\|04-17 equals와 hashCode]] |
| `String toString()` | `클래스이름@해시16진수` | 거의 항상 권장(로그·디버깅) | [[04-18_toString·clone·finalize\|04-18 toString·clone·finalize]] |
| `Class<?> getClass()` | 실행 중 객체의 **실제 클래스** | ❌ `final` | [[19-01_Class_객체와_런타임_타입_정보\|19-01 Class 객체와 런타임 타입 정보]] |
| `Object clone()` | 필드를 그대로 복사한 얕은 복사본(`Cloneable`일 때만) | 비권장(대안: 복사 생성자) | [[04-18_toString·clone·finalize\|04-18 toString·clone·finalize]] |
| `void finalize()` | 아무것도 안 함 | ❌ **쓰지 마세요**(9 폐기 예고, 18부터 제거 예정 표시) | [[16-12_finalize의_문제와_Cleaner\|16-12 finalize의 문제와 Cleaner]] |
| `wait()` ×3, `notify()`, `notifyAll()` | 이 객체의 모니터로 스레드 대기·깨우기 | ❌ `final` | [[13-08_wait·notify\|13-08 wait·notify]] |

크게 세 묶음으로 기억하면 쉬워요.
1. **같음과 이름**(`equals`, `hashCode`, `toString`): 재정의하라고 **열어 둔** 메서드. 클래스를 만들 때마다 고민해요.
2. **정체와 생명**(`getClass`, `clone`, `finalize`): JVM이 처리. `clone`·`finalize`는 설계 실수로 꼽혀 피하는 게 정석이에요.
3. **스레드 협력**(`wait`, `notify`, `notifyAll`): 모든 객체가 잠금(모니터)이 될 수 있어서 `Object`에 있어요. 요즘은 `java.util.concurrent`의 도구를 더 많이 써요.

> [!note] `Object`에는 필드가 없어요
> `new Object()`는 데이터가 하나도 없는 객체예요. 그래도 머리말(04-02) 때문에 HotSpot 기본 설정에서 **16바이트**(머리말 12 + 정렬 4), Compact Object Headers를 켜면 **8바이트**예요(`ObjectSize.java`를 `jcmd GC.class_histogram`으로 확인: 100만 개에 16,001,024 / 8,000,512바이트). 동기화용 잠금 객체로 `private final Object lock = new Object();`를 흔히 만드는 이유도 "가장 가벼운 객체"이기 때문이에요.

## 4. 배열과 인터페이스도 `Object`

- **배열**: `int[]`, `String[]`도 객체라서 부모가 `Object`예요. 그래서 `arr.toString()`이 `[I@672872e1`처럼 나와요(03-11). 배열은 `toString`·`equals`를 재정의하지 않으니 내용 출력·비교는 `Arrays.toString`·`Arrays.equals`를 써요.
- **인터페이스**: 인터페이스는 `Object`를 상속하지 않지만, 인터페이스 타입 변수로도 `toString()`, `equals()`, `hashCode()`를 부를 수 있어요. 인터페이스를 구현하는 객체는 **결국 클래스의 객체**라 반드시 `Object`의 메서드를 가지고 있으니까요. 언어가 인터페이스에 `Object`의 `public` 메서드를 **암묵적 멤버**로 넣어 줘요(JLS §9.2). 람다도 마찬가지예요.

```text
int[]의 부모 = java.lang.Object, toString = [I@672872e1
인터페이스 변수로 Object 메서드 호출: g.hashCode() == g.hashCode() → true, g.getClass().isHidden() = true
```

## 5. `java.util.Objects` — `Object` 메서드를 안전하게 부르는 도구

`Object`의 메서드는 **`null`에서 부르면 NPE**예요. `a.equals(b)`는 `a`가 `null`이면 터지죠. JDK 7의 `java.util.Objects`(끝에 s)가 이걸 감싸 줘요.

| 메서드 | 하는 일 |
|---|---|
| `Objects.equals(a, b)` | 둘 다 `null`이면 `true`, 하나만 `null`이면 `false`, 아니면 `a.equals(b)` |
| `Objects.hash(x, y, …)` | 여러 필드로 `hashCode` 계산(04-17) |
| `Objects.hashCode(o)` | `null`이면 0 |
| `Objects.toString(o, "기본값")` | `null`이면 기본값 |
| `Objects.requireNonNull(o, "메시지")` | `null`이면 **그 자리에서** 메시지와 함께 NPE |
| `Objects.checkIndex(i, n)` (9+) | 범위 밖이면 `IndexOutOfBoundsException` |

```text
Objects.equals(null, b) = false, Objects.hash(1, 2) = 994, Objects.toString(null, "없음") = 없음
Objects.requireNonNull → point는 필수예요
```

`requireNonNull`은 생성자에서 특히 유용해요. 잘못된 `null`을 **받는 순간** 막으면, 나중에 엉뚱한 곳에서 NPE가 나는 것보다 원인을 훨씬 빨리 찾아요.

> [!example]- 🔮 예측해 보기: `Objects.equals`는 배열 내용도 비교해 줄까? (클릭해서 정답 확인)
> ```java
> int[] a = {1, 2}, b = {1, 2};
> System.out.println(a.equals(b) + " " + Objects.equals(a, b)
>         + " " + Objects.deepEquals(a, b) + " " + Arrays.equals(a, b));
> ```
> **정답**: `false false true true`
> **해설**: 배열은 `equals`를 재정의하지 않아서 `Object`의 것(같은 객체인가)을 써요. `Objects.equals(a, b)`는 `null`만 막아 줄 뿐 결국 `a.equals(b)`를 부르니 똑같이 `false`예요. `Objects.deepEquals`는 둘 다 배열이면 `Arrays`의 비교로 넘겨서 내용까지 봐요.
> **흔한 오해**: "`Objects.equals`는 안전한 비교니까 배열도 알아서 해 준다." 안전하다는 건 `null`에 대해서만이에요.
> **더 생각해 보기**: 배열 필드가 있는 `record`도 같은 함정에 빠져요. 자동으로 만들어진 `equals`가 배열을 `==`처럼 비교하거든요. 필드를 `List`로 바꾸는 게 가장 간단해요.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `Object` = 모든 클래스·배열의 최상위 조상. 필드 0개, 메서드 11개
> 2. 재정의하라고 열어 둔 것: `equals`(기본: 같은 객체인가), `hashCode`(정체성 해시), `toString`(`이름@해시`)
> 3. `final`이라 못 바꾸는 것: `getClass`, `wait`×3, `notify`, `notifyAll`
> 4. 피하는 것: `clone`(복사 생성자·팩터리로), `finalize`(폐기 예정 → `try-with-resources`, `Cleaner`)
> 5. 배열도 `Object`(내용 출력·비교는 `Arrays.*`), 인터페이스 변수로도 `Object`의 `public` 메서드 호출 가능
> 6. `new Object()` = 16바이트(COH 8바이트), 잠금용 객체로 흔히 사용
> 7. `null` 안전 버전은 `java.util.Objects`: `equals`·`hash`·`toString`·`requireNonNull`

## 7. ✅ 스스로 설명해 보기

- [ ] `Object`의 메서드를 세 묶음으로 나누고 각 묶음의 대표 메서드를 말할 수 있다
- [ ] `equals`의 기본 동작이 무엇이고, 왜 대부분의 값 클래스가 재정의하는지 말할 수 있다
- [ ] 인터페이스 타입 변수로 `toString()`을 부를 수 있는 이유를 말할 수 있다
- [ ] `Objects.equals`가 `a.equals(b)`보다 안전한 이유를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 출력은? (클릭해서 정답 확인)
> ```java
> class Box { int v; Box(int v) { this.v = v; } }
> Box a = new Box(1), b = new Box(1);
> System.out.println(a.equals(b) + " " + a.equals(a) + " " + (a.hashCode() == b.hashCode()));
> ```
> **정답**: `false true false` (마지막은 거의 항상 `false`)
> **해설**: `Box`는 `equals`를 재정의하지 않았으니 `Object`의 기본 동작, 즉 "**같은 객체인가**"로 비교해요. 내용이 같아도 `a`와 `b`는 다른 객체예요. 정체성 해시는 객체마다 따로 정해지니 보통 달라요(우연히 같을 수는 있어요). 값으로 비교하려면 `equals`와 `hashCode`를 함께 재정의하거나 `record`로 만들어요 → [[04-17_equals와_hashCode|04-17 equals와 hashCode]]

> [!example]- 🧩 퀴즈 2: 아래 중 컴파일 오류가 나는 것은? (클릭해서 정답 확인)
> ```java
> class A {
>     @Override public String toString() { return "A"; }        // ①
>     @Override public Class<?> getClass() { return A.class; }  // ②
>     @Override public boolean equals(A other) { return true; } // ③
>     @Override protected void finalize() { }                    // ④
> }
> ```
> **정답**: ②, ③
> **해설**: ②의 `getClass()`는 `final`이라 재정의할 수 없어요. ③은 매개변수가 `Object`가 아니라 `A`라서 **재정의가 아니라 오버로딩**이고, `@Override`가 그걸 잡아 줘요(04-10). ④는 컴파일은 되지만 폐기 예정인 `finalize`를 재정의해 경고가 나와요. 쓰지 마세요.

> [!success] ➡️ 다음 노트
> [[04-17_equals와_hashCode|04-17 equals와 hashCode]] — "같다"에는 두 종류(동일성·동등성)가 있어요. `equals`와 `hashCode`의 계약, 그 계약이 깨지면 `HashMap`과 `HashSet`에서 무슨 일이 생기는지 애니메이션으로 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(native 메서드와 인트린식, `getClass()`의 특별한 타입, 모든 객체가 모니터인 대가) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/04-16/` (`ObjectMap.java`, `ObjectSize.java`)

> [!todo] 🛠️ 실습 1 — Object 메서드 지도와 Objects
> ```bash
> cd _examples/04-16
> java ObjectMap.java
> ```

> [!todo] 🛠️ 실습 2 — 빈 객체 하나의 크기
> ```bash
> javac -d out ObjectSize.java && java -cp out ObjectSize &
> jcmd $(pgrep -f ObjectSize) GC.class_histogram | grep "java.lang.Object "
> #  1:  1000064  16001024  java.lang.Object (java.base@25.0.4.1)
> ```

### 🔬 내부 동작

#### `native` 메서드와 인트린식

`getClass`, `hashCode`, `clone`, `notify`, `notifyAll`은 `native`예요. 자바 코드가 아니라 JVM 안의 C++ 코드로 구현돼요. 하지만 실제로 뜨거운 코드에서는 JIT이 이들을 **인트린식**(직접 기계어로 바꿔 넣는 특별 처리)으로 다뤄요. 예를 들어 `getClass()`는 머리말의 클래스 포인터를 읽는 명령 몇 개가 되고, `hashCode()`는 머리말의 해시 칸을 읽어요(처음 호출 때만 계산해서 기록). `Object()` 생성자도 아무것도 안 하는 인트린식이라, `new Object()`는 사실상 할당만 해요.

JDK 25에서 `wait` 세 개는 모두 `native`가 아닌 것도 보이죠. 내부의 `private native wait0(long)`을 부르는 자바 코드로 바뀌었고, 그 안에서 "지금 스레드가 가상 스레드인가?"를 확인해 인터럽트 상태를 따로 처리해요. 가상 스레드(JDK 21)를 지원하려고 생긴 변화예요 → [[14-15_가상_스레드|14-15 가상 스레드]]

#### `getClass()`의 반환 타입은 특별해요

선언은 `Class<?>`인데, 컴파일러는 `x.getClass()`의 타입을 **`Class<? extends |X|>`** 로 취급해요(JLS §4.3.2). 그래서 `String s = …; Class<? extends String> c = s.getClass();`가 캐스팅 없이 돼요. 언어 명세에 이름이 박힌 몇 안 되는 메서드예요.

#### 모든 객체가 잠금인 대가

자바는 **모든 객체**를 `synchronized`의 잠금으로 쓸 수 있게 했고, 그래서 `wait`/`notify`가 `Object`에 있어요. 이 결정 때문에 모든 객체의 머리말(마크 워드)에 잠금 상태를 담을 공간이 필요해졌어요. 20년 넘게 HotSpot은 이 비용을 줄이려고 편향 잠금(15에서 기본 끔, 이후 제거), 경량 잠금 개선 등을 거쳤고, Compact Object Headers(25)도 이 머리말을 줄이는 작업이에요. 반면 Valhalla의 **값 객체**(04-02)는 정체성이 없어서 잠금으로 쓸 수 없어요 → [[13-07_synchronized의_내부|13-07 synchronized의 내부]]

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | `Object`와 11개 메서드의 원형 | JLS 1판 |
| 5 | `getClass()` 반환 타입 규칙(`Class<? extends \|X\|>`), 공변 반환으로 `clone()`이 자기 타입 반환 가능 | JSR 14 |
| 7 | `java.util.Objects`(`equals`, `hash`, `requireNonNull` …) | |
| 9 | `finalize()` `@Deprecated`, `Objects.checkIndex` 등 추가 | |
| 18 | `finalize()` **제거 예정**(`forRemoval=true`) | JEP 421 |
| 21 | 가상 스레드 지원으로 `wait()`의 내부 구현 변화 | JEP 444 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`Object`의 `hashCode()`는 메모리 주소다"
> **사실**: HotSpot 기본 설정은 스레드별 난수로 만든 값을 머리말에 저장해요. GC가 객체를 옮겨도 그대로예요. "주소의 함수일 수 있다"는 오래된 문서 표현과, 그런 방식을 쓰던 옛 구현 때문에 생긴 오해예요(04-02).

> [!bug] 🙅 흔한 오해: "인터페이스도 `Object`를 상속한다"
> **사실**: 인터페이스는 클래스를 상속하지 않아요(`Interface.class.getSuperclass()`는 `null`). 다만 언어가 `Object`의 `public` 메서드를 인터페이스의 암묵적 멤버로 넣어 주고, 실행 중의 객체는 언제나 클래스의 인스턴스라서 `Object`의 메서드를 가진 것처럼 쓸 수 있을 뿐이에요.

### 🏭 20년차 실무 노트

- **새 클래스를 만들면 `toString`부터.** 로그와 디버거에서 `Order@1b6d3586` 대신 `Order[id=42, status=PAID]`가 보이면 장애 분석 시간이 확 줄어요. 단, 비밀번호·토큰 같은 민감 정보는 `toString`에서 빼요(04-18).
- **값 클래스는 `record`로.** `equals`·`hashCode`·`toString`을 손으로 쓰면 필드를 추가할 때 하나를 빼먹기 쉬워요. 데이터를 담는 클래스라면 `record`가 셋을 정확히 만들어 줘요 → [[05-03_record|05-03 record]]
- **잠금 객체는 `private final Object lock = new Object();`** 로 따로 두고 `this`나 `String` 리터럴로 `synchronized` 하지 마세요. 외부 코드가 같은 객체로 잠가 버리면 교착 상태가 생겨요 → [[13-06_synchronized와_모니터|13-06 synchronized와 모니터]]

> [!danger] 🔥 실무 사고 — "로그를 찍었더니 장애가 커졌어요"
> **증상**: 주문 처리 장애를 분석하려고 `log.info("order=" + order)`를 추가했는데, 배포 뒤 오히려 응답이 느려지고 일부 요청이 `StackOverflowError`로 실패했어요.
> **원인**: `Order`와 `Customer`가 서로를 필드로 가지는 양방향 관계였고, 두 클래스 모두 IDE로 생성한 `toString()`이 **상대의 `toString()`을 그대로 포함**했어요. `order.toString()` → `customer.toString()` → `order.toString()` → … 무한 재귀였어요. 그 전에는 아무도 `toString()`을 부르지 않아 드러나지 않았고, 로그 한 줄이 방아쇠가 됐어요. (JPA 엔티티라면 `toString()`이 지연 로딩 컬렉션을 건드려 **DB 쿼리**까지 날려요.)
> **해결**: 연관 객체는 `toString()`에서 **식별자만** 출력하도록 바꿨어요(`customerId=7`). Lombok `@ToString`을 쓰는 곳은 연관 필드를 `@ToString.Exclude`로 뺐어요.
> **교훈**: `Object`의 메서드(`toString`, `equals`, `hashCode`)는 **라이브러리·로거·디버거가 언제든 부를 수 있는** 메서드예요. 객체 그래프를 따라가지 말고, 자기 필드만으로 계산하세요.

### 🎤 면접 포인트

> [!question]- Q. `Object` 클래스의 주요 메서드와 각각의 역할을 설명해 주세요.
> **답변 뼈대**: `Object`는 모든 클래스의 최상위 클래스로, `equals`(기본은 참조 동일성 비교), `hashCode`(기본은 정체성 해시), `toString`(클래스명@해시)을 제공하며 값 의미를 갖는 클래스는 이 셋을 재정의합니다. `getClass`는 런타임 클래스를 반환하는 `final` 메서드이고, `clone`은 `Cloneable`을 구현한 경우 얕은 복사를 수행하지만 설계 문제로 복사 생성자나 팩터리가 권장됩니다. `finalize`는 JDK 9에서 폐기 예고, 18부터 제거 예정으로 표시되어 사용하지 않아야 합니다. `wait`, `notify`, `notifyAll`은 모든 객체가 모니터가 될 수 있기 때문에 `Object`에 있으며 `final`입니다.
> **꼬리 질문** → "`equals`를 재정의할 때 반드시 함께 해야 하는 것은?" → `hashCode`도 재정의해야 합니다. 같은 객체로 판단되는 두 객체는 같은 해시 코드를 가져야 한다는 계약 때문이며, 어기면 `HashMap`·`HashSet`에서 찾지 못합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): `ObjectMap.java` 출력(`Object`의 메서드 11개와 수식어, `finalize`의 `@Deprecated(since=9, forRemoval=true)`, 필드 0개, `int[]`의 부모, 람다의 `isHidden() = true`, `Objects` 결과), `ObjectSize.java` + `jcmd GC.class_histogram`(16,001,024 / COH 8,000,512바이트)
- JLS 25 §4.3.2 (The Class Object), §8.1.4 (Object가 직접 부모가 없는 유일한 클래스), §9.2 (Interface Members), §10.8 (Class Objects for Arrays)
- `java.lang.Object`, `java.util.Objects` Javadoc(JDK 25), JEP 421 (Deprecate Finalization for Removal), JEP 444 (Virtual Threads)
