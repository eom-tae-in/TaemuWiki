---
id: "04-15"
title: final 총정리
part: "[[04-00_객체지향_기본_지도]]"
level: 2
since: ""
checked_jdk: 25
status: review
prereq: ["[[03-01_변수와_상수]]", "[[04-10_메서드_오버라이딩]]", "[[04-05_static_완전_정복]]"]
aliases: [final, final 클래스, final 메서드, final 필드, final 변수, final 매개변수, blank final, 빈 final, effectively final, 사실상 final, 상수 변수, final과 불변, final 리플렉션, JEP 500, Prepare to Make Final Mean Final, TrustFinalNonStaticFields]
tags: [java/oop, java/keyword, level/2]
---

# 04-15. final 총정리 — "바꿀 수 없다"의 네 가지 얼굴

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 재정의를 막는 `final` 메서드(04-10), 상수를 만드는 `static final`(04-05), 상속할 수 없는 `final String`(04-09)을 조각조각 만났어요.
> **이 노트**에서는 `final`을 **클래스·메서드·필드·지역 변수** 네 자리에서 한 번에 정리하고, 람다가 요구하는 **사실상 final**, 그리고 가장 흔한 오해인 "**`final`이면 불변**"을 깨요. JVM과 JIT이 `final`을 얼마나 믿는지, JDK 26부터 바뀌는 리플렉션 규칙까지 봐요.
> **다음**에는 모든 클래스의 조상, `Object` 클래스의 메서드 지도를 봐요: [[04-16_Object_클래스|04-16 Object 클래스]]
>
> **본편** 약 20분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2

## 1. 한 문장으로, 그리고 비유

> **`final`은 붙은 자리에 따라 "더 이상 바꿀 수 없음"을 뜻해요. 클래스는 상속 금지, 메서드는 재정의 금지, 변수(필드·지역 변수·매개변수)는 한 번 정한 값(위치) 재대입 금지. 단, 변수가 가리키는 객체의 내용까지 막지는 않아요.**

> [!tip] 🏭 자바 공장 비유 — 봉인 스티커
> 공장에서 **봉인 스티커**(`final`)를 어디에 붙이느냐에 따라 의미가 달라요.
> - **설계도 보관함**(클래스)에 붙이면: 이 설계도를 바탕으로 **개조 설계도를 만들 수 없음**(상속 금지).
> - **작업 지침서의 한 페이지**(메서드)에 붙이면: 개조 설계도에서도 **이 페이지는 고쳐 쓸 수 없음**(재정의 금지).
> - **위치표**(변수)에 붙이면: 이 위치표는 **다른 창고 칸을 가리키게 바꿀 수 없음**(재대입 금지).
>
> **비유가 깨지는 지점**: 위치표를 봉인해도 **그 칸 안의 물건**은 얼마든지 바꿀 수 있어요. `final List`에 `add`가 되는 이유예요. 물건 자체를 못 바꾸게 하려면 **불변 객체**가 필요해요(5절, 04-20).

## 2. 왜 필요할까 — "이건 안 바뀐다"는 약속

- **읽는 사람에게**: 메서드가 50줄인데 `final`이 붙은 변수라면, 중간에 값이 바뀌는지 **추적할 필요가 없어요.**
- **설계자에게**: `String`이 상속 가능했다면 누군가 `EvilString extends String`을 만들어 `equals`를 바꿔치기할 수 있었을 거예요. 보안·캐시·해시가 `String`의 동작에 기대고 있으니 상속을 막아야 했어요.
- **컴파일러와 JVM에게**: 재대입이 없다는 약속은 람다 캡처(4절), 스레드 간 안전한 공개(🔎), JIT 최적화(🔎)의 전제가 돼요.

## 3. 네 자리의 `final`

| 자리 | 의미 | 위반 시 (JDK 25) |
|---|---|---|
| `final class Money` | **상속 금지** | `cannot inherit from final Money` |
| `final String id()` | **재정의 금지** | `id() in … cannot override id() in Base; overridden method is final` |
| `final long amount;` (필드) | **정확히 한 번** 대입 | 안 넣으면 `might not have been initialized`, 다시 넣으면 `cannot assign a value to final variable` |
| `final int copy = i;` (지역 변수·매개변수) | 재대입 금지 | `final parameter p may not be assigned` |

### `final` 클래스

`String`, `Integer` 등 박싱 클래스, `LocalDate`, `Math` 같은 JDK 핵심 클래스가 `final`이에요. 이유는 크게 두 가지예요.
- **불변성과 보안을 지키려고**: 하위 클래스가 메서드를 재정의해 "불변이 아닌 척"하는 걸 원천 차단(04-20).
- **상속을 설계하지 않았으니까**: 상속은 부모의 내부 구현에 자식을 묶는 강한 결합이에요. 상속을 고려하지 않은 클래스는 닫아 두는 게 안전해요(04-09, 04-21).

### `final` 메서드

재정의를 막아요. 템플릿 메서드의 **뼈대**(04-12의 `render()`)처럼 부모가 반드시 지켜야 할 절차에 써요. `private` 메서드와 `static` 메서드는 어차피 재정의가 안 되니 `final`을 붙일 이유가 없어요.

### `final` 필드 — 정확히 한 번

```java
static final class Money {
    private final long amount;                   // "빈 final": 선언 때 값이 없음
    Money(long amount) { this.amount = amount; } // 모든 생성자가 끝날 때까지 정확히 한 번
}
```

컴파일러는 **모든 경로**를 따라가며 `final` 필드가 정확히 한 번 채워지는지 검사해요(확정 대입, JLS 16장).

```java
final int x;  A(boolean b) { if (b) x = 1; }          // error: variable x might not have been initialized
final int x;  A() { x = 1; x = 2; }                   // error: variable x might already have been assigned
```

`static final` 필드는 선언 때 또는 `static` 블록에서 한 번 채워요(04-05). 초기값이 리터럴 같은 **상수 식**이면 **상수 변수**가 되어, 쓰는 쪽 코드에 값이 복사돼요(03-01, 04-05).

### `final` 지역 변수·매개변수

재대입만 막아요. 실무에서는 "모든 지역 변수에 `final`"을 강제하는 팀도, "아무 데도 안 붙이는" 팀도 있어요. 자바는 아래의 **사실상 final** 덕분에 붙이지 않아도 대부분의 혜택을 받을 수 있어요.

## 4. 사실상 final (effectively final)

`final`을 안 붙였어도 **한 번 대입된 뒤 다시 바뀌지 않는** 지역 변수·매개변수는 **사실상 final**이에요(JDK 8+). 람다와 익명·지역 클래스는 바깥 지역 변수를 **사실상 final인 것만** 쓸 수 있어요.

```java
int counter = 0;                                   // 한 번도 안 바뀜 → 사실상 final
String greeting = "안녕";
Supplier<String> s = () -> greeting + " " + counter;    // OK → "안녕 0"

int n = 0; n++;
Runnable r = () -> System.out.println(n);
// error: local variables referenced from a lambda expression must be final or effectively final
```

**왜 이런 제약이 있을까요?** 지역 변수는 **스택 프레임**에 살아서 메서드가 끝나면 사라져요(03-16). 그런데 람다는 메서드가 끝난 뒤에도 살아서 나중에(심지어 다른 스레드에서) 실행될 수 있어요. 그래서 자바는 람다를 만들 때 지역 변수의 **값을 복사**해 넣어요. 원본이 나중에 바뀌면 복사본과 어긋나니, 아예 "**바뀌지 않는 변수만** 캡처할 수 있다"고 규칙을 정한 거예요.

반복문에서 자주 걸려요.

```java
for (int i = 0; i < 3; i++) {
    list.add(() -> i * 10);           // ❌ i는 계속 바뀜
}
for (int i = 0; i < 3; i++) {
    final int copy = i;               // ✅ 반복마다 새 변수
    list.add(() -> copy * 10);        // → 0 10 20
}
```

향상된 `for`의 변수(`for (String name : names)`)는 반복마다 새로 선언되는 셈이라 바로 캡처할 수 있어요.

> [!example]- 🔮 예측해 보기: 배열로 감싸면 바꿀 수 있을까? (클릭해서 정답 확인)
> ```java
> int[] count = {0};
> Runnable r = () -> count[0]++;
> r.run(); r.run();
> System.out.println(count[0]);
> ```
> **정답**: `2`
> **해설**: 캡처된 건 **배열 변수 `count`(위치)** 이고, 그 변수는 바뀌지 않으니 사실상 final이에요. 배열 **안의 값**은 얼마든지 바꿀 수 있어요. 5절의 "final ≠ 불변"과 같은 원리예요. 이 꼼수는 동작하지만 여러 스레드에서 쓰면 안전하지 않아요. 필요하면 `AtomicInteger`를 써요 → [[14-10_원자적_연산과_CAS|14-10 원자적 연산과 CAS]]

## 5. `final` ≠ 불변 — 가장 흔한 오해

```java
static final List<String> NAMES = new ArrayList<>();
NAMES.add("final 리스트에 추가");           // ✅ 된다!
// NAMES = new ArrayList<>();             // ❌ 이건 안 됨
```

`final`이 막는 건 **변수에 다른 위치를 넣는 것**뿐이에요. 변수가 가리키는 객체가 **가변**(`ArrayList`, 배열, `Date`)이면 내용은 마음대로 바뀌어요.

| | 변수 재대입 | 객체 내용 변경 |
|---|---|---|
| `final List<String> a = new ArrayList<>();` | ❌ | ✅ |
| `List<String> b = List.of("x");` | ✅ | ❌ (불변 리스트) |
| `final List<String> c = List.of("x");` | ❌ | ❌ ← 진짜 상수 |

"절대 안 바뀌는 값"을 만들려면 **`final` 변수 + 불변 객체** 둘 다 필요해요 → [[04-20_불변_객체|04-20 불변 객체]]

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `final` 클래스 = 상속 금지(`String`, `Integer`, `LocalDate`), `final` 메서드 = 재정의 금지
> 2. `final` 필드 = **정확히 한 번** 대입(빈 final은 모든 생성자 경로에서), `static final` + 상수 식 = 상수 변수(값 복사)
> 3. `final` 지역 변수·매개변수 = 재대입 금지. 바이트코드는 안 바뀜(컴파일러 검사용)
> 4. **사실상 final**: 한 번 대입 후 안 바뀌는 지역 변수. 람다·익명·지역 클래스는 이것만 캡처(값 복사이기 때문)
> 5. `for (int i …)`의 `i`는 캡처 불가 → `final int copy = i;`
> 6. **`final` ≠ 불변**: 위치만 고정, 객체 내용은 가변일 수 있음 → `final` + 불변 객체
> 7. 리플렉션으로 `final` 인스턴스 필드 수정은 JDK 25까지 허용, 26부터 경고(JEP 500), 언젠가 기본 금지 예정

## 7. ✅ 스스로 설명해 보기

- [ ] `final`의 네 자리와 각각이 막는 것을 말할 수 있다
- [ ] 람다가 사실상 final 변수만 캡처할 수 있는 이유를 스택과 복사로 설명할 수 있다
- [ ] `final List`에 `add`가 되는 이유와 진짜 상수 리스트를 만드는 법을 말할 수 있다
- [ ] 빈 final 필드가 컴파일 오류가 나는 두 가지 경우를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 컴파일 오류가 나는 줄은? (클릭해서 정답 확인)
> ```java
> void f(List<String> items) {
>     String prefix = "#";
>     int total = 0;
>     for (String it : items) {
>         Runnable r1 = () -> System.out.println(prefix + it);   // ①
>         total += it.length();
>     }
>     Runnable r2 = () -> System.out.println(total);             // ②
>     final List<String> copy = new ArrayList<>(items);
>     Runnable r3 = () -> copy.add("끝");                        // ③
> }
> ```
> **정답**: ②
> **해설**: ①의 `prefix`는 안 바뀌고, 향상된 `for`의 `it`은 반복마다 새 변수라 둘 다 사실상 final이에요. ②의 `total`은 반복문에서 `+=`로 바뀌어서 ❌. ③의 `copy`는 `final`이고, `add`는 **객체 내용**을 바꾸는 것이라 캡처에 문제없어요.

> [!example]- 🧩 퀴즈 2: 이 클래스는 정말 바뀌지 않을까요? (클릭해서 정답 확인)
> ```java
> public final class Team {
>     private final String name;
>     private final List<String> members;
>     public Team(String name, List<String> members) { this.name = name; this.members = members; }
>     public List<String> members() { return members; }
> }
> ```
> **정답**: 아니요. `members`가 바뀔 수 있어요.
> **해설**: 클래스가 `final`이고 필드도 전부 `final`이지만, ① 생성자로 받은 리스트를 **호출한 쪽이 계속 갖고 있다가** 바꿀 수 있고, ② `members()`가 내부 리스트를 **그대로 내줘서** 받은 쪽이 바꿀 수 있어요. `this.members = List.copyOf(members);`로 받으면 둘 다 해결돼요(불변 복사본) → [[04-20_불변_객체|04-20 불변 객체]]

> [!success] ➡️ 다음 노트
> [[04-16_Object_클래스|04-16 Object 클래스]] — 모든 클래스가 물려받는 `Object`의 메서드 11개(`equals`, `hashCode`, `toString`, `getClass`, `wait`/`notify`…)가 각각 어떤 역할이고 어디서 자세히 다루는지 지도를 그려요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(바이트코드, JMM의 final 보장, JIT은 final을 얼마나 믿나, 리플렉션과 JEP 500) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/04-15/` (`Finals.java`, `RecordFinal.java`, `rules/`, `bytecode/`)

> [!todo] 🛠️ 실습 1 — final의 네 얼굴, 사실상 final, 리플렉션
> ```bash
> cd _examples/04-15
> java Finals.java
> ```
> ```text
> NAMES = [final 리스트에 추가]
> 람다: 안녕 0
> 반복문 캡처: 0 10 20
> 리플렉션 후 Money.amount = 999999
> static final 수정 → IllegalAccessException
> ```

> [!todo] 🛠️ 실습 2 — `final` 지역 변수는 바이트코드를 바꾸지 않는다
> ```bash
> javac -d /tmp/p bytecode/plain/F1.java && javac -d /tmp/f bytecode/final/F1.java
> cmp /tmp/p/F1.class /tmp/f/F1.class && echo "똑같아요"
> ```

### 🔬 내부 동작

#### `final` 지역 변수는 컴파일러만 아는 표시

실습 2처럼 `final`을 붙인 지역 변수·매개변수와 안 붙인 것은 **클래스 파일이 바이트 단위까지 같아요.** 바이트코드의 지역 변수 칸에는 `final` 같은 속성이 없거든요(매개변수만은 `javac -parameters`로 컴파일하면 `MethodParameters` 속성에 `final` 표시가 남아 리플렉션으로 볼 수 있어요). 그래서 "`final` 지역 변수가 더 빠르다"는 말은 사실이 아니에요. 순수하게 **사람과 컴파일러를 위한** 표시예요.

반면 **필드·메서드·클래스의 `final`** 은 클래스 파일에 `ACC_FINAL` 플래그로 남고, JVM이 실행 중에도 검사해요(`final` 클래스를 상속한 클래스 파일을 로딩하면 `VerifyError: Cannot inherit from final class`).

#### JMM의 `final` 필드 보장

생성자에서 `final` 필드에 값을 넣고, 생성자가 **정상적으로 끝난 뒤** 객체가 다른 스레드에 전달되면, 그 스레드는 `final` 필드를 **반드시 완성된 값으로** 봐요. 동기화 없이도요(JLS §17.5). 일반 필드에는 이런 보장이 없어서, 다른 스레드가 0이나 `null`을 볼 수도 있어요. 불변 객체가 스레드에 안전한 근거가 이거예요. 단, 생성자 안에서 `this`를 밖으로 흘리면(04-04) 이 보장이 깨져요 → [[13-11_final_필드와_안전한_공개|13-11 final 필드와 안전한 공개]]

#### JIT은 `final`을 얼마나 믿을까 (⚙️ HotSpot)

- **`static final` 필드**: C2가 **상수로 믿고** 값을 코드에 박아 넣어요(04-05).
- **`final` 인스턴스 필드**: 일반적으로는 **믿지 않아요.** 아래처럼 리플렉션으로 바뀔 수 있기 때문이에요. 예외적으로 `record`의 필드, 숨은 클래스(람다 등), JDK 내부의 일부 필드(`@Stable`)는 믿어요. 실험용 옵션 `-XX:+UnlockExperimentalVMOptions -XX:+TrustFinalNonStaticFields`(기본 `false`)도 있어요.

"`final`이 진짜 final이 아니라서" JIT이 손해를 보고 있는 셈이고, 이걸 고치려는 게 다음 절의 JEP 500이에요.

#### 리플렉션과 `final` — JDK 26부터 바뀌어요

JDK 25까지는 `setAccessible(true)`만 하면 **일반 클래스의 `final` 인스턴스 필드**를 바꿀 수 있어요(실습 1의 `Money.amount = 999999`). 직렬화·DI·테스트 라이브러리가 오랫동안 이 구멍을 써 왔어요. 하지만 다음은 이미 막혀 있어요.
- `static final` 필드: `IllegalAccessException`
- `record`의 필드: `IllegalAccessException: Can not set final int field R.x to (int)5` (`RecordFinal.java`)
- JDK 내부(모듈) 클래스의 필드: 강한 캡슐화로 `InaccessibleObjectException`(04-08)

**JDK 26**의 JEP 500("Prepare to Make Final Mean Final")은 남은 구멍을 닫는 첫걸음이에요. `final` 필드를 리플렉션으로 바꾸면 **경고**를 내고(`--illegal-final-field-mutation=warn`이 기본), 미래 릴리스에서 기본값을 **금지(`deny`)** 로 바꿀 예정이에요. 꼭 필요한 모듈은 `--enable-final-field-mutation=모듈이름`으로 명시적으로 허락해야 해요. 그러면 JVM이 `final` 인스턴스 필드도 상수처럼 믿고 최적화할 길이 열려요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | `final` 클래스·메서드·필드·지역 변수 | JLS 1판 |
| 1.1 | 빈 final(선언 때 초기값 없는 `final`), 지역·익명 클래스는 `final` 지역 변수만 캡처 | Inner Classes Spec |
| 5 | JMM 재정의: `final` 필드의 안전한 공개 보장 | JSR 133 |
| 8 | **사실상 final** 도입: `final`을 안 써도 캡처 가능 | JSR 335 |
| 16 | `record` 필드는 리플렉션으로도 수정 불가 | JEP 395 |
| 26 | `final` 필드의 리플렉션 수정에 경고, 향후 기본 금지 예정 | JEP 500 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`final`을 붙이면 성능이 좋아진다"
> **사실**: 지역 변수의 `final`은 바이트코드조차 바꾸지 않아요(실습 2). 메서드·클래스의 `final`도 JIT이 클래스 계층 분석(CHA, 04-11)으로 이미 아는 경우가 대부분이라 차이가 거의 없어요. `final`은 **설계와 가독성**을 위해 붙이세요. 성능 효과가 확실한 건 `static final` 상수 정도예요.

> [!bug] 🙅 흔한 오해: "`final` 변수는 상수다"
> **사실**: 자바에서 "상수 변수"는 **`final` + 원시 타입 또는 `String` + 컴파일 타임 상수 식으로 초기화**된 경우만이에요(JLS §4.12.4). `final long now = System.currentTimeMillis();`는 `final`이지만 상수 변수가 아니고, `final List`는 내용이 바뀌어요.

### 🏭 20년차 실무 노트

- **필드는 기본이 `final`.** 생성 뒤 바뀔 이유가 없는 필드(의존 객체, 식별자, 설정)는 모두 `final`로 두면 생성자에서 빠뜨린 초기화를 컴파일러가 잡아 주고, 스레드 안전성도 따라와요. 스프링에서도 필드 주입 대신 **생성자 주입 + `final` 필드**가 권장돼요.
- **클래스는 상속을 설계했을 때만 열어요.** 공개 라이브러리라면 상속용으로 설계·문서화하지 않은 클래스는 `final`로 두세요. 나중에 여는 건 쉽지만 닫는 건 사용자 코드를 깨뜨려요.
- **JDK 26 이상으로 올릴 땐 `final` 필드 경고를 확인해요.** 오래된 직렬화·매핑·목(mock) 라이브러리가 `final` 필드를 리플렉션으로 바꾸고 있을 수 있어요. 지금은 경고지만 미래 버전에서 실패로 바뀌어요.

> [!danger] 🔥 실무 사고 — "상수를 바꿨는데 일부 서버에만 반영됐어요"
> **증상**: 공통 라이브러리의 `public static final int MAX_UPLOAD_MB = 10;`을 50으로 올려 배포했는데, 업로드 API 서버는 여전히 10MB에서 막고 관리자 서버는 50MB를 허용했어요.
> **원인**: `static final` + 리터럴이라 **상수 변수**였고, 업로드 API 서버의 코드에는 컴파일할 때 값 **10이 복사되어** 박혀 있었어요(03-01, 04-05). 라이브러리 JAR만 바꾸고 API 서버는 **다시 컴파일하지 않았기** 때문이에요. 관리자 서버는 그 주에 다시 빌드돼서 50이 들어갔고요.
> **해결**: 모든 사용처를 다시 빌드해 배포했고, 운영 중 바뀔 수 있는 값은 `static final` 상수가 아니라 **설정 값**(환경 변수·설정 서버)으로 옮겼어요. 라이브러리의 공개 상수는 "절대 안 바뀔 값"(단위 변환, 프로토콜 상수)만 남겼어요.
> **교훈**: `final`의 종류에 따라 **값이 사는 곳**이 달라요. 상수 변수는 "쓰는 쪽 클래스 파일"에 살아요. 바뀔 수 있는 값을 공개 상수로 만들지 마세요.

### 🎤 면접 포인트

> [!question]- Q. `final` 키워드의 쓰임과, "effectively final"이 무엇인지 설명해 주세요.
> **답변 뼈대**: `final`은 클래스에 붙으면 상속을, 메서드에 붙으면 재정의를, 변수에 붙으면 재대입을 막습니다. `final` 필드는 생성자가 끝날 때까지 정확히 한 번 초기화되어야 하고, JMM은 정상 생성된 객체의 `final` 필드가 다른 스레드에 완성된 값으로 보이도록 보장합니다. 단 `final`은 참조를 고정할 뿐 객체 내용을 불변으로 만들지 않습니다. effectively final은 `final`을 쓰지 않았지만 초기화 후 재대입되지 않는 지역 변수로, 람다와 익명·지역 클래스는 지역 변수의 값을 복사해 캡처하기 때문에 이런 변수만 캡처할 수 있습니다.
> **꼬리 질문** → "`String`이 `final`인 이유는?" → 불변성을 하위 클래스가 깨지 못하게 하기 위해서입니다. 문자열은 해시 키, 클래스 이름, 경로, 보안 검사 등에 쓰이므로, 재정의로 동작이 바뀌면 캐시·보안·스레드 안전성이 모두 흔들립니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): `Finals.java` 출력, `rules/E1~E6` 오류 메시지(`must be final or effectively final`, `might not have been initialized`, `cannot assign a value to final variable x`, `might already have been assigned`, `final parameter p may not be assigned`), `RecordFinal.java`의 `IllegalAccessException: Can not set final int field R.x to (int)5`, `bytecode/` 두 클래스 파일 동일(`cmp`), `-XX:+PrintFlagsFinal`의 `TrustFinalNonStaticFields = false {experimental}`
- JLS 25 §4.12.4 (final Variables, 상수 변수와 사실상 final), §8.1.1.2 (final Classes), §8.3.1.2 (final Fields), §8.4.3.3 (final Methods), §15.27.2 (람다 몸통의 지역 변수 사용), 16장 (Definite Assignment), §17.5 (final Field Semantics)
- JSR 133, JSR 335, JEP 395, JEP 500 (Prepare to Make Final Mean Final, JDK 26)
