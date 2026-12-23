---
id: "19-01"
title: Class 객체와 런타임 타입 정보
part: "[[19-00_리플렉션과_메타프로그래밍_지도]]"
level: 3
since: "1.0"
checked_jdk: 25
status: review
prereq: ["[[15-08_클래스_로딩_과정]]", "[[15-09_클래스_로더_계층과_부모_위임]]", "[[09-06_타입_소거]]", "[[04-19_중첩_클래스_4종]]"]
aliases: [Class 객체, java.lang.Class, 클래스 리터럴, getClass, Class.forName, RTTI, 런타임 타입 정보, getName, getSimpleName, getCanonicalName, getTypeName, descriptorString, isInstance, isAssignableFrom, getGenericSuperclass, ParameterizedType, 타입 토큰, 슈퍼 타입 토큰, TypeReference, isHidden, isSealed, getPermittedSubclasses, getNestHost, accessFlags]
tags: [java/reflection, level/3]
---

# 19-01. Class 객체와 런타임 타입 정보 — 모든 리플렉션의 입구

> [!abstract] 🧭 이 노트의 자리
> **앞에서**(15장) JVM이 클래스 파일을 읽어 메타스페이스에 클래스 정보를 만든다는 걸 봤어요. 자바 코드가 그 정보에 손을 대는 창구가 바로 `java.lang.Class` 객체예요.
> **이 노트**에서는 리플렉션의 출발점인 `Class`를 직접 만져 봐요. `String.class`, `"hi".getClass()`, `Class.forName("java.lang.String")`은 **같은 객체**였어요. 하지만 리터럴로 얻은 클래스는 초기화되지 않았고, `forName`은 초기화를 일으켰어요. 이름을 묻는 메서드가 다섯 개인데, 익명 클래스는 `getSimpleName()`이 **빈 문자열**, 람다는 `ClassLab$$Lambda/0x…`였어요. 같은 클래스 파일을 다른 로더로 읽자 이름이 같은데도 **다른 클래스**가 돼서 `class ClassLab$Point cannot be cast to class ClassLab$Point`라는 기묘한 오류가 났어요. 제네릭은 객체에서는 지워졌지만(`ArrayList<String>`과 `ArrayList<Integer>`의 `Class`가 같음), 필드·메서드·상위 타입 **선언에는 그대로 남아** `Map<String, List<Integer>>`까지 읽혔어요.
> **다음**은 이 `Class`로 필드·메서드·생성자를 다루는 리플렉션 API예요: [[19-02_리플렉션_API|19-02 리플렉션 API]]
>
> **본편** 약 25분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3

## 1. 한 문장으로, 그리고 비유

> **`Class` 객체는 JVM에 로드된 타입 하나를 자바 코드에서 다루게 해 주는 "명함"이에요. 로더와 이름 한 쌍마다 딱 하나 있고, 이름·종류·상위 타입·멤버·제네릭 선언 같은 런타임 타입 정보를 알려 주며, 리플렉션·프록시·직렬화·의존성 주입이 모두 여기서 시작해요.**

> [!tip] 🏭 자바 공장 비유 — 제품 설계도의 등록 카드
> 공장 문서실(메타스페이스)에는 제품마다 두꺼운 설계도가 있어요. 현장 직원(자바 코드)은 설계도를 직접 못 만지고, 안내 데스크에서 **등록 카드**(`Class` 객체)를 받아요. 카드에는 제품 이름, 종류(부품·완제품·묶음), 상위 제품, 부속 목록이 적혀 있고, 카드로 문서실에 질문할 수 있어요.
> - 같은 제품의 카드는 공장에 **한 장**뿐이에요. 누가 받아도 같은 카드예요.
> - 하지만 다른 **납품 업체**(클래스 로더)가 같은 이름의 설계도를 따로 가져오면, 카드가 두 장이 되고 서로 다른 제품으로 취급돼요.
>
> **비유가 깨지는 지점**: 카드에는 "상자에 무엇을 담는지"(제네릭 타입 인자)가 적혀 있지 않아요. `ArrayList<String>`과 `ArrayList<Integer>`는 같은 카드예요. 그런데 **설계도 안의 부속 목록**(필드·메서드 선언)에는 `Map<String, List<Integer>>`가 그대로 적혀 있어요(5절).

## 2. Class를 얻는 세 가지 — 그리고 초기화

```java
Class<?> c1 = String.class;                        // 클래스 리터럴: 컴파일할 때 이름을 앎
Class<?> c2 = "hi".getClass();                     // 객체의 실제 타입
Class<?> c3 = Class.forName("java.lang.String");   // 문자열로 — 실행 중에 이름이 정해질 때 (플러그인, JDBC 드라이버)
c1 == c2 && c2 == c3                               // → true (실측)
```

세 방법 모두 **같은 객체**를 돌려줘요. 한 로더 안에서 한 타입의 `Class`는 하나뿐이라 `==`로 비교해도 돼요.

다른 점은 **초기화**예요(15-08).

```text
Init.class 리터럴:
  얻었지만 초기화 안 됨: Init                  ← static 블록이 돌지 않음
Class.forName("ClassLab$Init"):
  (Init 초기화됨)                              ← static 블록 실행
```

`Class.forName(name)`은 초기화까지 하고, `Class.forName(name, false, loader)`나 리터럴은 로딩만 해요. 옛 JDBC 드라이버가 `Class.forName("com.mysql.jdbc.Driver")` 한 줄로 등록되던 이유가 이 초기화예요(드라이버의 `static` 블록이 `DriverManager`에 자신을 등록, 19-09).

기본형과 배열에도 `Class`가 있어요(실측).

```text
int.class=int · Integer.TYPE == int.class → true · void.class=void
int[].class.getSuperclass() = class java.lang.Object · 인터페이스 [Cloneable, Serializable]
```

**핵심 정리** — 리터럴·`getClass()`·`forName` 셋은 같은 `Class`를 줘요(실측 `true`). `forName(name)`은 초기화까지, 리터럴은 로딩만. 기본형·`void`·배열에도 `Class`가 있어요.

## 3. 이름이 다섯 개인 이유

종류별로 이름 다섯 가지를 찍었어요(실습 ②).

```text
종류               getName                        getSimpleName   getCanonicalName       getTypeName            descriptorString
최상위             ClassLab                       ClassLab        ClassLab               ClassLab               LClassLab;
정적 중첩          ClassLab$Nested                Nested          ClassLab.Nested        ClassLab$Nested        LClassLab$Nested;
지역               ClassLab$1Local                Local           null                   ClassLab$1Local        LClassLab$1Local;
익명               ClassLab$1                     (빈 문자열)      null                   ClassLab$1             LClassLab$1;
람다               ClassLab$$Lambda/0x…           ClassLab$$Lambda/0x…  null             ClassLab$$Lambda/0x…   LClassLab$$Lambda.0x…;
숨은 클래스         ClassLab$Gen/0x…               ClassLab$Gen/0x…      null             ClassLab$Gen/0x…       LClassLab$Gen.0x…;
동적 프록시         jdk.proxy1.$Proxy0             $Proxy0         jdk.proxy1.$Proxy0     jdk.proxy1.$Proxy0     Ljdk/proxy1/$Proxy0;
enum 상수(몸통 있음) ClassLab$Coin$1                (빈 문자열)      null                   ClassLab$Coin$1        LClassLab$Coin$1;
배열               [[Ljava.lang.String;           String[][]      java.lang.String[][]   java.lang.String[][]   [[Ljava/lang/String;
기본형 배열         [I                             int[]           int[]                  int[]                  [I
기본형             int                            int             int                    int                    I
```

| 메서드 | 쓰임 |
|---|---|
| `getName()` | **JVM이 쓰는 이름.** `Class.forName`에 넣는 이름. 중첩은 `$`, 배열은 `[L…;`·`[I` |
| `getSimpleName()` | 사람이 읽는 짧은 이름. 익명 클래스는 `""` |
| `getCanonicalName()` | 소스 코드에 쓰는 이름(`ClassLab.Nested`). 지역·익명·숨은 클래스는 소스에서 이름으로 부를 수 없어 `null` |
| `getTypeName()` | 로그·오류 메시지용. 배열을 `String[][]`처럼 |
| `descriptorString()` | 바이트코드의 타입 서술자(15-03). JDK 12+ |

- `Coin.TAILS.getClass()`는 `Coin`이 아니라 `ClassLab$Coin$1`이에요. 상수에 몸통이 있으면 익명 하위 클래스가 되거든요. 그래서 enum의 진짜 타입은 `getDeclaringClass()`로 물어요(실측 `Coin`, 05-02).
- 람다·숨은 클래스의 `/0x…`는 실행마다 바뀌는 번호예요. 로그나 캐시 키에 `getName()`을 쓰면 람다마다 키가 달라져요(18-11 사례 3).
- 이름 문자열로 클래스를 비교하지 마세요. 다음 절처럼 이름이 같아도 다른 클래스일 수 있어요.

**핵심 정리** — `getName`은 JVM 이름(`$`, `[L…;`), `getSimpleName`은 짧은 이름(익명은 `""`), `getCanonicalName`은 소스 이름(지역·익명·숨은 클래스는 `null`), `getTypeName`은 표시용, `descriptorString`은 바이트코드용이에요.

## 4. 같은 이름, 다른 로더

JVM에서 클래스의 정체는 **(정의한 로더, 이름)** 한 쌍이에요(15-09). 같은 클래스 파일을 부모 위임 없이 다른 로더로 다시 읽었어요(실습 ③).

```text
이름 같음 true · 같은 Class? false · 로더 app vs URLClassLoader
다른 로더의 Point 객체 instanceof Point → false
(Point) 캐스팅 → class ClassLab$Point cannot be cast to class ClassLab$Point
                 (ClassLab$Point is in unnamed module of loader java.net.URLClassLoader @…;
                  ClassLab$Point is in unnamed module of loader 'app')
```

"A는 A로 캐스팅할 수 없다"는 오류는 대개 이 상황이에요. 웹 애플리케이션 서버, 플러그인 시스템, 개발 도구의 핫 리로드(재시작 없이 클래스를 다시 읽기)에서 같은 클래스가 두 로더에 들어가면 생겨요. JDK 11부터 오류 메시지에 **로더 이름**을 넣어 줘서 원인을 바로 볼 수 있어요.

**핵심 정리** — 클래스의 정체 = (로더, 이름). 같은 이름이라도 로더가 다르면 다른 `Class`라서 `instanceof`가 `false`, 캐스팅이 실패해요(실측). 오류 메시지의 로더 이름을 보세요.

## 5. 종류와 제네릭을 묻기

**종류** — `Class`는 자기가 어떤 타입인지 대답해요(실습 ④).

```text
Shape        [interface, sealed→[Circle, Square], member]   둥지 주인 ClassLab   accessFlags [STATIC, INTERFACE, ABSTRACT]
Circle       [record, member]                               둥지 주인 ClassLab   accessFlags [STATIC, FINAL]
Coin         [enum, sealed→[Coin$1], member]                둥지 주인 ClassLab   accessFlags [STATIC, ENUM]
ClassLab$1   [anonymous]                                    둥지 주인 ClassLab   accessFlags []
ClassLab$$Lambda/0x…  [hidden, synthetic]                   둥지 주인 ClassLab   accessFlags [FINAL, SUPER, SYNTHETIC]
int[]        [array of int]                                 둥지 주인 자기        accessFlags [PUBLIC, FINAL, ABSTRACT]
```

- `isRecord()`(16)·`getRecordComponents()`, `isSealed()`·`getPermittedSubclasses()`(17), `isHidden()`(15), `getNestHost()`(11), `accessFlags()`(20) 같은 메서드가 새 언어 기능과 함께 늘었어요.
- 몸통이 있는 상수를 가진 enum은 **자동으로 sealed**예요. 허용된 하위 클래스가 그 익명 상수 클래스(`Coin$1`)예요(실측, 05-04).
- **둥지(nest)**: 중첩·내부·익명 클래스와 람다는 바깥 클래스(`ClassLab`)를 "둥지 주인"으로 둬서 서로의 `private` 멤버에 바로 접근해요(JDK 11, 04-19). 예전엔 컴파일러가 `access$000` 같은 다리 메서드를 만들었어요.

**타입 확인** — 세 가지 방법이 있어요.

```java
obj instanceof Shape                 // 컴파일할 때 타입을 앎
Shape.class.isInstance(obj)          // Class를 값으로 들고 있을 때
Shape.class.isAssignableFrom(Circle.class)   // 객체 없이 타입끼리: "Circle을 Shape 변수에 넣을 수 있나"
Shape.class.cast(obj)                // 실패하면 ClassCastException, 제네릭 메서드에서 안전한 캐스팅
```

**제네릭** — 타입 인자는 객체에서 지워지지만(09-06), 선언에는 서명(Signature 속성)으로 남아요(실습 ⑤).

```text
new ArrayList<String>().getClass() == new ArrayList<Integer>().getClass() → true
필드 table: getType() = java.util.Map · getGenericType() = java.util.Map<java.lang.String, java.util.List<java.lang.Integer>>
메서드 sorted: 타입 변수 [T extends [java.lang.Comparable<T>]] · 반환 java.util.List<T>
ArrayList.getGenericSuperclass() = java.util.AbstractList<E>
new TypeRef<Map<String, List<Integer>>>() {}.type() = java.util.Map<java.lang.String, java.util.List<java.lang.Integer>> (ParameterizedTypeImpl)
```

마지막 줄이 **슈퍼 타입 토큰** 기법이에요. `TypeRef<T>`의 **익명 하위 클래스**를 만들면, 그 하위 클래스의 선언("나는 `TypeRef<Map<…>>`을 상속한다")이 클래스 파일에 남아서 `getGenericSuperclass()`로 읽을 수 있어요. Jackson의 `TypeReference`, Spring의 `ParameterizedTypeReference`, Gson의 `TypeToken`이 모두 이 방법으로 `List<User>` 같은 타입을 JSON 라이브러리에 넘겨요.

```java
List<User> users = mapper.readValue(json, new TypeReference<List<User>>() {});   // {} 가 핵심
```

**핵심 정리** — `Class`는 종류(record·sealed·hidden·nest…)를 알려 줘요. 타입 확인은 `instanceof`·`isInstance`·`isAssignableFrom`·`cast`. 제네릭은 객체에서 지워지고 선언에 남아서, 익명 하위 클래스로 `List<User>` 같은 타입을 붙잡을 수 있어요(실측 `ParameterizedTypeImpl`).

## 6. Class 객체는 어디에 있고, 무엇이기도 한가

- **힙에 있는 거울**: 클래스의 진짜 정보(메서드 바이트코드, 상수 풀, vtable)는 메타스페이스의 `Klass` 구조체에 있고, 자바 코드가 보는 `Class`는 **힙에 있는 거울(mirror) 객체**예요(15-13, 15-14). `static` 필드도 이 거울 객체 안에 저장돼요(PermGen을 없애는 준비로 JDK 7 무렵 옮겨졌어요). 그래서 `Class` 객체를 붙잡고 있으면 그 클래스와 로더가 언로드되지 못해요(15-10, 18-11 사례 3).
- **락**: `Class`도 객체라 모니터가 있어요. `static synchronized` 메서드는 그 클래스의 `Class` 객체를 잠가요(실습 ⑥).

```text
static synchronized 실행 중에 synchronized (ClassLab.class)를 시도한 스레드 상태: BLOCKED
```

라이브러리 안에서 `synchronized (Foo.class)`를 쓰면, 같은 클래스의 모든 `static synchronized` 메서드와 **같은 락**을 공유해요. 바깥 코드도 `Foo.class`를 잠글 수 있어서 의도치 않은 경합·데드락의 원인이 돼요. 전용 `private static final Object LOCK`을 쓰는 게 안전해요(13-06).

**핵심 정리** — `Class`는 메타스페이스 정보의 힙 거울이고 `static` 필드가 그 안에 살아요. 붙잡으면 언로드가 막혀요. `static synchronized`는 `Class` 객체를 잠가요(실측 `BLOCKED`).

> [!example]- 🔮 예측해 보기: 플러그인 시스템에서 `plugin.jar`의 `ReportPlugin`을 `URLClassLoader`로 읽어 `(Plugin) clazz.getDeclaredConstructor().newInstance()`로 캐스팅했더니 `class com.acme.Plugin cannot be cast to class com.acme.Plugin`이 났어요. `plugin.jar` 안에도 `com.acme.Plugin` 인터페이스가 들어 있어요. 왜일까요? (클릭해서 정답 확인)
> **정답**: `plugin.jar`가 `Plugin` 인터페이스를 **자기 안에 또 담고** 있어서, 플러그인 로더가 그걸 직접 읽었어요. 그러면 `ReportPlugin`은 "플러그인 로더의 `Plugin`"을 구현하고, 호스트 코드의 캐스팅 대상은 "앱 로더의 `Plugin`"이라 서로 다른 타입이에요(4절, 실측 같은 이름 다른 로더 → `instanceof false`). 고치는 법은 ① 플러그인 jar에서 공용 인터페이스를 빼고(API jar는 호스트에만), ② 플러그인 로더의 **부모를 앱 로더**로 둬서 부모 위임으로 `Plugin`을 호스트 것으로 받게 하는 거예요(15-09). 오류 메시지 끝의 로더 이름 두 개가 증거예요.
> **흔한 오해**: "이름이 같으면 같은 클래스다" — 로더까지 같아야 같아요.
> **더 생각해 보기**: 모듈 시스템(20-03)과 `ServiceLoader`(19-09)는 이런 공용 API를 한 곳에 두는 구조를 표준으로 만들어요.

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 얻기: `X.class` · `obj.getClass()` · `Class.forName(이름)` → 같은 객체(실측) · `forName`만 초기화
> 2. 기본형·`void`·배열에도 `Class` · `int[]`의 상위는 `Object`, 인터페이스 `Cloneable`·`Serializable`
> 3. 이름 다섯: `getName`(JVM, `$`·`[L;`) · `getSimpleName`(익명 `""`) · `getCanonicalName`(지역·익명·숨은 `null`) · `getTypeName` · `descriptorString`
> 4. 몸통 있는 enum 상수의 `getClass()`는 익명 하위 클래스 → `getDeclaringClass()`
> 5. 정체 = (로더, 이름) → 다른 로더면 `instanceof false`, "A cannot be cast to A"(실측)
> 6. 종류: `isRecord`·`isSealed`·`getPermittedSubclasses`·`isHidden`·`getNestHost`·`accessFlags`
> 7. 타입 확인: `instanceof` · `isInstance` · `isAssignableFrom` · `cast`
> 8. 제네릭: 객체에선 지워짐(`ArrayList<String>.class == ArrayList<Integer>.class`), 선언엔 남음(`getGenericType`) → 슈퍼 타입 토큰 `new TypeReference<List<User>>() {}`
> 9. `Class` = 힙의 거울, `static` 필드가 그 안에 · 붙잡으면 언로드 불가 · `static synchronized`는 `Class`를 잠금

## 8. ✅ 스스로 설명해 보기

- [ ] `Class`를 얻는 세 방법과 초기화 차이를 말할 수 있다
- [ ] 이름 메서드 다섯 개의 차이와 각자의 쓰임을 설명할 수 있다
- [ ] "A cannot be cast to A" 오류가 왜 생기는지 설명할 수 있다
- [ ] 제네릭 정보가 어디에는 지워지고 어디에는 남는지, 슈퍼 타입 토큰이 왜 동작하는지 설명할 수 있다
- [ ] `static synchronized`와 `synchronized (X.class)`의 관계를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. `Foo.class`를 평가하면 `Foo`의 `static` 초기화 블록이 실행된다
> B. 같은 로더 안에서 `obj.getClass() == Foo.class`로 타입을 비교해도 된다
> C. 익명 클래스의 `getCanonicalName()`은 `null`이다
> D. `List<String>`과 `List<Integer>` 객체의 `getClass()`는 서로 다르다
> E. 같은 클래스 파일을 서로 다른 로더 두 개로 읽으면 `Class` 객체도 두 개가 된다
> **정답**: B, C, E
> **해설**: 리터럴은 로딩만 하고 초기화는 안 해요(A, 실측). 타입 인자는 객체에서 지워져 같은 `Class`예요(D, 실측 `true`).

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> public class Quiz {
>     static class Inner {}
>
>     public static void main(String[] args) {
>         class Local {}
>         Object anon = new Object() {};
>         Class<?>[] cs = { Inner.class, Local.class, anon.getClass(), Inner[].class, int[][].class };
>         for (Class<?> c : cs)
>             System.out.println(c.getName() + " | " + c.getSimpleName() + " | " + c.getCanonicalName());
>     }
> }
> ```
> **정답**:
> ```text
> Quiz$Inner | Inner | Quiz.Inner
> Quiz$1Local | Local | null
> Quiz$1 |  | null
> [LQuiz$Inner; | Inner[] | Quiz.Inner[]
> [[I | int[][] | int[][]
> ```
> **해설**: 중첩 클래스는 JVM 이름에 `$`, 소스 이름에 `.`을 써요. 지역 클래스는 컴파일러가 번호를 붙여 `Quiz$1Local`이 되고, 소스에서 바깥에서 부를 이름이 없어 정식 이름이 `null`이에요. 익명 클래스는 `Quiz$1`이고 짧은 이름이 **빈 문자열**이에요(가운데가 비어 있어요). 배열의 JVM 이름은 `[L원소;`, 기본형 2차원 배열은 `[[I`예요. 기본 세 번, Serial·Parallel·ZGC·`-Xint`로 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[19-02_리플렉션_API|19-02 리플렉션 API]] — `Class`에서 필드·메서드·생성자를 꺼내 읽고 부르고, `setAccessible`과 강한 캡슐화가 그 문을 어떻게 지키는지 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(거울 객체, 이름의 규칙, 제네릭 서명) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/19-01/` (`ClassLab.java` — ① 얻는 법과 초기화, ② 종류별 이름 다섯 가지, ③ 같은 이름 다른 로더, ④ 종류를 묻는 메서드, ⑤ 제네릭 정보, ⑥ `Class`는 락 / 퀴즈 확인 `quiz/Quiz.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/19-01
> javac -d out ClassLab.java && java -Dstdout.encoding=UTF-8 -cp out ClassLab
> javap -v -p -cp out 'ClassLab' | grep -A2 Signature        # 제네릭 서명이 클래스 파일에 남은 모습
> ```
> **변형 과제**
> 1. `TypeRef<T>`를 익명 하위 클래스 없이 `new TypeRef<List<String>>()`로 쓰면(추상이 아니게 바꿔서) `type()`이 어떻게 실패하는지 보세요.
> 2. `ClassLab.class.getNestMembers()`를 찍어 둥지에 누가 있는지 확인해 보세요. 람다 클래스도 있나요?
> 3. ③에서 다른 로더의 `Point`를 `Record`로는 캐스팅할 수 있을까요? 왜 그럴까요?

### 🔬 내부 동작

#### 거울 객체

HotSpot에서 클래스 하나는 메타스페이스의 `InstanceKlass`(C++ 구조체)와 힙의 `java.lang.Class` 인스턴스(거울) 한 쌍이에요. 둘은 서로를 가리켜요. `Klass`는 메서드·상수 풀·vtable·필드 배치를 갖고, 거울은 자바 코드가 쓰는 핸들이자 `static` 필드의 저장소예요. `obj.getClass()`는 객체 헤더의 클래스 포인터(15-14)로 `Klass`를 찾고 그 거울을 돌려줘서, JIT은 이걸 메모리 읽기 두 번으로 만들어요(인트린식). `Class.forName`은 로더에게 이름을 묻고(이미 로드됐으면 시스템 사전에서 찾아) 필요하면 초기화까지 해요(15-08). 기본형의 `Class`(`int.class`)는 대응하는 `Klass`가 없는 특별한 거울이에요.

#### 이름의 규칙

`getName()`은 클래스 파일에 적힌 이진 이름(`/`를 `.`로)이에요. 중첩 클래스의 `$`, 지역 클래스의 `$1Local`, 익명의 `$1`은 **컴파일러가** 정해요. 짧은 이름·정식 이름은 클래스 파일의 `InnerClasses` 속성(바깥 클래스와 소스에서의 이름)을 읽어 계산해요. 그래서 바이트코드를 직접 만든 클래스는 이 속성이 없으면 짧은 이름이 이상하게 나와요. 람다와 숨은 클래스는 정의할 때 이름 뒤에 `/0x…`(JVM이 붙인 번호)가 붙고, 서술자에서는 `.0x…`로 보여요(실측). 이 이름으로 `Class.forName`을 해도 찾을 수 없어요 — 숨은 클래스는 이름으로 찾을 수 없도록 만든 클래스예요(15-07, 19-07).

#### 제네릭 서명

`javac`는 제네릭 타입을 지운 서술자(`Ljava/util/Map;`)와 별도로, 원래의 제네릭 정보를 `Signature` 속성(`Ljava/util/Map<Ljava/lang/String;Ljava/util/List<Ljava/lang/Integer;>;>;`)으로 클래스·필드·메서드에 남겨요. JVM은 실행할 때 이 속성을 쓰지 않고, 리플렉션의 `getGenericType()`·`getGenericSuperclass()`가 이걸 파싱해 `ParameterizedType`·`TypeVariable`·`WildcardType` 객체로 돌려줘요. 지역 변수의 제네릭이나 `new ArrayList<String>()`의 인자는 어디에도 남지 않아서 실행 중에 알 수 없어요. 슈퍼 타입 토큰은 이 틈을 "익명 클래스의 상위 타입 선언"으로 우회해요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | `Class`, `getName`, `forName`, `isInstance` | |
| 1.1 | 리플렉션, 중첩 클래스 | |
| 5 | `Class<T>` 제네릭화, `getSimpleName`·`getCanonicalName`, `getGenericSuperclass`·`Type` 계층, `cast`, `isEnum`·`isAnonymousClass` | JSR 14 |
| 8 | `getTypeName`, PermGen 제거 → 메타스페이스 | JEP 122 |
| 11 | 둥지(`getNestHost`·`getNestMembers`), `ClassCastException`에 로더 이름 | JEP 181 |
| 12 | `descriptorString`, `componentType`·`arrayType` | JEP 334 |
| 15 | 숨은 클래스 `isHidden` | JEP 371 |
| 16 | `isRecord`·`getRecordComponents` | JEP 395 |
| 17 | `isSealed`·`getPermittedSubclasses` | JEP 409 |
| 20 | `accessFlags()` | |

### 🔁 다른 언어로 치면

- **C#**: `typeof(T)`·`obj.GetType()`·`Type.GetType("…")`이 같은 세 가지예요. 다른 점은 **제네릭이 지워지지 않아서** `typeof(List<string>) != typeof(List<int>)`예요. 슈퍼 타입 토큰 같은 우회가 필요 없어요.
- **Kotlin**: `Foo::class`(KClass)와 `Foo::class.java`(Class). `inline` 함수의 `reified` 타입 매개변수로 지워진 타입을 호출 지점에서 넘겨받을 수 있어요.
- **C++**: `typeid`와 RTTI가 있지만 이름·멤버를 조회하는 리플렉션은 거의 없어요(C++26의 정적 리플렉션이 컴파일 시간에 제공).

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`Foo.class`를 쓰면 클래스가 초기화된다"
> **사실**: 리터럴은 로딩만 해요. 초기화는 `forName(name)`이나 첫 사용 때예요(실측).

> [!bug] 🙅 흔한 오해: "클래스 이름이 같으면 같은 클래스다"
> **사실**: 정체는 (로더, 이름)이에요. 실측에서 이름이 같은 두 `Point`는 서로 캐스팅되지 않았어요.

> [!bug] 🙅 흔한 오해: "제네릭 정보는 실행 중에 전혀 알 수 없다"
> **사실**: 객체에선 지워지지만 필드·메서드·상위 타입 선언에는 남아요(실측 `Map<String, List<Integer>>`).

### 🏭 20년차 실무 노트

- **`Class`를 키로 쓰는 캐시는 로더 누수의 단골이에요.** 정적 `Map<Class<?>, X>`에 다른 로더의 클래스가 들어가면 그 로더 전체가 언로드되지 못해요. JDK의 `ClassValue`를 쓰면 클래스가 사라질 때 값도 함께 사라져요(15-10).
- **로그엔 `getName()`, 화면엔 `getSimpleName()`.** 하지만 익명 클래스의 `getSimpleName()`은 빈 문자열이라 로그 메시지가 이상해져요. 프록시·람다가 섞이는 프레임워크 코드에선 `getName()`이 안전해요.
- **"A cannot be cast to A"를 보면 로더부터.** 메시지의 두 로더 이름이 다르면 클래스 경로 중복(같은 jar가 두 곳)이나 플러그인 로더 구성을 의심해요(20-02).

> [!danger] 🔥 실무 사고 — 핫 리로드 뒤에만 나는 캐스팅 오류
> **증상**: 개발 서버에서 코드를 고치고 자동 재시작(Spring DevTools)이 된 뒤부터, 캐시에서 꺼낸 객체를 캐스팅할 때 `class com.acme.User cannot be cast to class com.acme.User (… loader 'app'; … loader RestartClassLoader)`가 났어요. 서버를 완전히 껐다 켜면 사라졌어요.
> **원인**: DevTools는 내 코드를 "재시작 로더"로, 라이브러리를 기본 로더로 읽어요. 재시작 전에 캐시 라이브러리(기본 로더 쪽, 메모리 캐시)에 들어간 `User` 객체는 **이전 재시작 로더의 `User`였고**, 재시작 후 코드는 새 로더의 `User`로 캐스팅했어요(4절).
> **해결**: 개발 환경의 메모리 캐시를 재시작 때 비우게 설정하고, 직렬화 기반 캐시는 역직렬화 때 현재 로더를 쓰게 했어요.
> **교훈**: 로더가 둘 이상인 환경(서버, 플러그인, 핫 리로드)에서는 "같은 클래스"를 로더까지 포함해 생각하세요.

### 🎤 면접 포인트

> [!question]- Q. 자바에서 런타임에 타입 정보를 어떻게 얻고, 제네릭 타입은 왜 알 수 없나요?
> **답변 뼈대**: 모든 타입에는 JVM이 하나씩 만든 `Class` 객체가 있고, `X.class`, `obj.getClass()`, `Class.forName`으로 얻습니다. 같은 로더 안에서는 하나뿐이라 `==`로 비교할 수 있지만, 정체는 로더와 이름의 쌍이라 다른 로더로 읽은 같은 이름의 클래스는 다른 타입입니다. 제네릭은 컴파일 후 타입 인자가 지워져서 `ArrayList<String>`과 `ArrayList<Integer>`의 `Class`가 같고, 객체만 보고는 타입 인자를 알 수 없습니다. 다만 필드·메서드·상위 타입 선언에는 `Signature` 속성으로 남아 `getGenericType`이나 `getGenericSuperclass`로 읽을 수 있고, Jackson의 `TypeReference`처럼 익명 하위 클래스를 만들어 상위 타입 선언으로 타입을 붙잡는 슈퍼 타입 토큰 기법이 이걸 이용합니다.
> **꼬리 질문** → "`Class.forName`과 클래스 리터럴의 차이는요?" → `forName(name)`은 로딩·링크·초기화까지 하고, 리터럴은 로딩만 해서 `static` 블록이 돌지 않습니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4.1, 리눅스 6.18 x86_64): `ClassLab.java`(① 세 방법의 동일성·리터럴 vs `forName` 초기화·기본형/배열 `Class`, ② 13종의 이름 다섯 가지, ③ 다른 로더의 `Point` — `instanceof false`·`ClassCastException` 메시지, ④ 10종의 종류 메서드·둥지 주인·`accessFlags`, ⑤ 제네릭 지움과 `getGenericType`·`getTypeParameters`·`getGenericSuperclass`·슈퍼 타입 토큰, ⑥ `static synchronized` 중 `synchronized (ClassLab.class)` → `BLOCKED`), 퀴즈 2(기본 세 번 + Serial·Parallel·ZGC·`-Xint` 동일)
- `java.lang.Class`·`java.lang.reflect.Type` API 문서(JDK 25), JVMS §4.7.9(Signature)·§4.7.6(InnerClasses)·§5.3(로더와 클래스의 정체), JEP 181·334·371·395·409
