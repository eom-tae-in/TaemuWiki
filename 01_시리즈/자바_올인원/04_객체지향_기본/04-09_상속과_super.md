---
id: "04-09"
title: 상속과 super
part: "[[04-00_객체지향_기본_지도]]"
level: 2
since: ""
checked_jdk: 25
status: review
prereq: ["[[04-04_생성자와_this]]", "[[04-06_객체_초기화_순서]]", "[[04-08_접근_제어자와_캡슐화]]"]
aliases: [상속, inheritance, extends, super, super(), 부모 클래스, 자식 클래스, 슈퍼클래스, 서브클래스, 상위 클래스, 하위 클래스, is-a, 단일 상속, 다중 상속, 다이아몬드 문제, diamond problem, Object 클래스, 생성자 연쇄]
tags: [java/oop, level/2]
---

# 04-09. 상속과 super — 물려받고, 덧붙이고, 부모에게 맡기기

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 접근 제어자로 무엇을 감추고 무엇을 보여 줄지 정했어요([[04-08_접근_제어자와_캡슐화|04-08]]). 초기화 순서에서 `extends`와 `super()`도 잠깐 봤고요([[04-06_객체_초기화_순서|04-06]]).
> **이 노트**에서는 **상속**을 제대로 배워요. 자식이 부모에게서 무엇을 물려받고 무엇은 못 받는지, `super`로 부모를 부르는 두 가지 방법, 자식 객체가 메모리에 어떻게 생겼는지, 그리고 자바가 **클래스 다중 상속을 막은 이유**까지 봐요.
> **다음**에는 물려받은 메서드를 자식이 다시 정의하는 오버라이딩의 규칙을 봐요: [[04-10_메서드_오버라이딩|04-10 메서드 오버라이딩]]
>
> **본편** 약 25분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2

## 1. 한 문장으로, 그리고 비유

> **상속은 `class Dog extends Animal`처럼 기존 클래스(부모)의 필드와 메서드를 물려받아 새 클래스(자식)를 만드는 방법이에요. 자식 객체 안에는 부모 몫이 통째로 들어 있고, 자식은 거기에 자기 것을 덧붙이거나 부모의 동작을 바꿀 수 있어요. 자바의 클래스는 부모를 딱 하나만 가질 수 있어요.**

> [!tip] 🏭 자바 공장 비유 — 기본 붕어빵 틀에 장식 틀 덧대기
> **기본 붕어빵 틀**(`Animal`)이 이미 있어요. "슈크림 왕붕어빵"을 만들고 싶으면 처음부터 틀을 새로 깎지 않고, 기본 틀에 **장식 틀을 덧대요**(`extends`). 그러면 기본 틀의 모양(부모 필드)과 굽는 법(부모 메서드)은 그대로 쓰고, 왕관 모양(자식 필드)과 슈크림 넣기(자식 메서드)만 추가하면 돼요.
> 구울 때는 **기본 틀 부분부터** 반죽을 채우고(부모 생성자), 그다음 장식 부분을 채워요(자식 생성자). 장식 담당 직원은 기본 틀 담당에게 "기본 부분은 이 반죽으로 채워 주세요"(`super(name)`)라고 **부탁**해야 해요.
>
> **비유가 깨지는 지점**: 진짜 붕어빵은 틀이 두 개여도 섞어 덧댈 수 있지만, 자바 클래스는 **기본 틀을 하나만** 고를 수 있어요(5절). 그리고 상속은 "코드 재사용 도구"이기 전에 **"자식은 부모의 한 종류다(is-a)"라는 약속**이에요(🔎 실무 노트).

## 2. 왜 필요할까 — 복사해서 붙여 넣은 클래스들

개, 고양이, 새 클래스를 따로 만들면 `name`, `energy`, `eat()`가 클래스마다 **복사**돼요. `eat()`의 규칙이 바뀌면 세 곳을 다 고쳐야 하고, 하나를 빼먹으면 동물마다 동작이 달라져요. 그리고 "동물 목록"을 하나의 배열에 담을 방법도 없어요. `Dog[]`, `Cat[]`, `Bird[]`가 따로 놀아요.

상속은 공통 부분을 `Animal` 한 곳에 두고, 각 동물은 **다른 점만** 쓰게 해 줘요. 그리고 `Dog`도 `Cat`도 `Animal`이라서 `Animal[]` 하나에 함께 담을 수 있어요. 이게 다음다음 노트의 **다형성**으로 이어져요 → [[04-11_다형성|04-11 다형성]]

## 3. 상속의 기본

실습 `Inherit.java`예요.

```java
static class Animal {
    private final String name;               // private: 자식 객체 안에 있지만 자식이 직접 못 만짐
    protected int energy = 10;
    Animal(String name) { this.name = name; }  // 기본 생성자 없음!
    String name() { return name; }
    void eat() { energy += 5; … }
    String describe() { return "동물 " + name; }
}

static class Dog extends Animal {
    private final String breed;
    Dog(String name, String breed) {
        super(name);                         // ① 부모 생성자 호출
        this.breed = breed;
    }
    void bark() { System.out.println(name() + ": 멍!"); }
    @Override String describe() {
        return super.describe() + " (견종: " + breed + ")";   // ② 부모 메서드 호출
    }
}
```

```text
new Dog("바둑이", "진돗개")
  Animal 생성자: 바둑이
  Dog 생성자: 진돗개
  바둑이 먹는 중 → 에너지 15          ← 물려받은 eat()
  바둑이: 멍!                         ← 내 bark()
  describe() → 동물 바둑이 (견종: 진돗개)
상속 사슬: Dog → Animal → Object
Dog도 Animal이다? true, Object다? true
```

### 무엇을 물려받나

| | 물려받나? | 설명 |
|---|---|---|
| `public`·`protected` 필드·메서드 | ✅ | 자식에서 이름으로 바로 사용 |
| 패키지 전용 멤버 | 같은 패키지면 ✅ | 다른 패키지의 자식에게는 안 보임(04-08) |
| `private` 필드 | **객체 안에는 있지만 접근 ❌** | `name has private access in Animal`. 부모가 준 메서드(`name()`)로 사용 |
| `private` 메서드 | ❌ | 자식에게 안 보이고, 재정의도 안 됨 |
| 생성자 | ❌ | 생성자는 멤버가 아니라 상속되지 않음. `super(...)`로 **호출**만(04-04) |
| `static` 멤버 | 이름으로 접근은 ✅ | 하지만 재정의가 아니라 숨김(04-05, 04-10) |

`private` 필드가 "물려받지 않는다"고 하면 헷갈려요. 정확히는 **자식 객체 안에 그 칸은 분명히 있지만**(🔎 더 깊이의 메모리 배치), 자식 **코드**가 그 이름에 접근할 수 없다는 뜻이에요. 부모가 자기 칸을 스스로 관리하게 하는 캡슐화예요.

### 모든 클래스의 조상, `Object`

`extends`를 안 쓰면 컴파일러가 `extends Object`를 넣어요. 그래서 모든 클래스는 위로 올라가면 결국 `java.lang.Object`에 닿고, 모든 객체는 `toString()`, `equals()`, `hashCode()`, `getClass()`를 가져요 → [[04-16_Object_클래스|04-16 Object 클래스]]

## 4. `super`의 두 가지 쓰임

### ① `super(...)` — 부모 생성자 호출

자식 생성자는 반드시 부모 생성자를 **먼저** 불러서 부모 몫을 초기화해야 해요(04-06의 순서). 안 쓰면 컴파일러가 `super();`(인자 없는 부모 생성자)를 넣어요. 그래서 부모에 **인자 없는 생성자가 없으면** 오류가 나요.

```java
class Animal { Animal(String name) {} }
class Dog extends Animal { Dog() { } }
// error: constructor Animal in class Animal cannot be applied to given types;
```

컴파일러가 넣은 `super();`에 맞는 생성자가 `Animal`에 없기 때문이에요. 자식 생성자에서 `super("이름")`을 직접 불러야 해요. JDK 24까지는 `super(...)`가 **첫 문장**이어야 했고, JDK 25부터는 앞에 검사·계산 문장을 둘 수 있어요(04-04의 유연한 생성자 본문).

### ② `super.메서드()` — 부모 버전 부르기

자식이 부모 메서드를 재정의(`@Override`)한 뒤에도 **부모의 원래 버전**이 필요할 때가 있어요. `Dog.describe()`는 `super.describe()`로 "동물 바둑이"를 받아 자기 정보를 덧붙였어요. 부모 코드를 복사하지 않고 **확장**하는 방법이에요.

| | `this` | `super` |
|---|---|---|
| 생성자 호출 | `this(...)`: 내 다른 생성자 | `super(...)`: 부모 생성자 |
| 멤버 접근 | `this.x`: 내 필드(가려진 필드 구분) | `super.x`: 부모의 필드(자식이 같은 이름으로 가렸을 때) |
| 메서드 호출 | `this.m()`: 재정의된 **최종** 버전(객체 타입 기준) | `super.m()`: **바로 위 부모의** 버전 |

> [!example]- 🔮 예측해 보기: `super.describe()`는 "가상" 호출일까? (클릭해서 정답 확인)
> `javap -c`로 보면 두 호출이 다른 명령으로 컴파일돼요.
> ```text
> Dog.describe() 안의 super.describe()  →  invokespecial  Inherit$Animal.describe   ← 부모 것을 콕 집어서
> main의 d.describe()                    →  invokevirtual  Inherit$Dog.describe     ← 객체 타입을 보고 고름
> ```
> **정답**: 아니에요. `super.m()`은 "**바로 위 부모의 이 메서드**"로 정해져 있어서 `invokespecial`(가상이 아닌 호출)이에요. 그래서 손자 클래스가 `describe()`를 또 재정의해도, `Dog` 안의 `super.describe()`는 언제나 `Animal`의 것을 불러요. 반면 보통 호출(`invokevirtual`)은 실행 중에 객체의 실제 클래스를 보고 골라요 → [[04-11_다형성|04-11 다형성]]

## 5. 왜 자바는 클래스 다중 상속을 막았을까

```java
class C extends A, B {}     // error: '{' expected  — 문법 자체가 없어요
```

C++은 클래스가 부모를 여럿 가질 수 있어요. 자바는 1995년 설계 때 이걸 **일부러 뺐어요.** 대표적인 이유가 **다이아몬드 문제**예요.

```mermaid
flowchart TB
    A["Device<br>필드 power<br>start()"] --> B["Printer extends Device<br>start(): 용지 확인"]
    A --> C["Scanner extends Device<br>start(): 램프 예열"]
    B --> D["Copier extends Printer, Scanner ❌<br>copier.start()는 어느 쪽?<br>Device 몫 power는 1개? 2개?"]
    C --> D
```

복합기(`Copier`)가 프린터와 스캐너를 둘 다 물려받으면
1. **어느 `start()`?** 두 부모가 같은 메서드를 다르게 재정의했으면 무엇을 실행해야 할지 정할 수 없어요.
2. **상태가 몇 벌?** `Device`의 필드 `power`가 프린터 경로와 스캐너 경로로 **두 번** 들어와요. 하나로 합칠지 둘로 둘지, 부모 생성자는 몇 번 부를지… C++은 이를 위해 "가상 상속"이라는 복잡한 규칙을 둬요.

자바는 이 복잡함 대신 규칙을 단순하게 했어요.
- **클래스(상태 + 구현)는 부모 하나만** → 객체 안의 부모 몫이 항상 한 줄로 쌓이고, 생성자 순서도 한 줄이에요(04-06).
- **인터페이스(약속)는 여러 개** → "프린터 **기능**과 스캐너 **기능**을 둘 다 한다"는 건 인터페이스로 표현해요. 인터페이스는 원래 필드(상태)가 없어서 2번 문제가 없고, JDK 8의 `default` 메서드로 생긴 1번 문제는 "**자식이 직접 정하라**"는 규칙으로 풀었어요 → [[04-13_인터페이스|04-13 인터페이스]]

**핵심 정리** — 자바는 "구현의 다중 상속"을 막고 "타입의 다중 상속"(인터페이스)만 허락해요. 객체 모양과 초기화 순서가 언제나 한 줄이라 이해하기 쉬워요.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `class Dog extends Animal` → `Dog` 객체 안에 `Animal` 몫이 통째로 있음. 자식은 덧붙이거나 재정의
> 2. 물려받음: `public`·`protected`(·같은 패키지면 패키지 전용) 멤버. **`private`은 칸은 있지만 접근 불가**, 생성자는 상속 안 됨
> 3. `extends`가 없으면 `extends Object` → 모든 클래스의 조상은 `Object`
> 4. `super(...)`: 부모 생성자 호출. 생략하면 `super()` 자동 → 부모에 인자 없는 생성자 없으면 **컴파일 오류**
> 5. `super.m()`: 바로 위 부모 버전(`invokespecial`), `this.m()`/`m()`: 객체의 최종 버전(`invokevirtual`)
> 6. 클래스는 **단일 상속**(다이아몬드 문제 회피), 인터페이스는 여러 개
> 7. `final` 클래스는 상속 불가(`cannot inherit from final String`)

## 7. ✅ 스스로 설명해 보기

- [ ] `private` 필드가 "자식 객체 안에 있지만 접근할 수 없다"는 말을 메모리 그림으로 설명할 수 있다
- [ ] 부모에 기본 생성자가 없을 때 생기는 컴파일 오류와 해결법을 말할 수 있다
- [ ] `super.describe()`와 `describe()`의 차이를 말할 수 있다
- [ ] 자바가 클래스 다중 상속을 막은 이유를 다이아몬드 그림으로 설명할 수 있다

> [!example]- 🧩 퀴즈 1: 출력은? (클릭해서 정답 확인)
> ```java
> class A { String who() { return "A"; } String hello() { return "hello " + who(); } }
> class B extends A { @Override String who() { return "B"; } }
> class C extends B { @Override String who() { return "C"; } String parent() { return super.who(); } }
>
> C c = new C();
> System.out.println(c.hello());
> System.out.println(c.parent());
> ```
> **정답**:
> ```text
> hello C
> B
> ```
> **해설**: `hello()`는 `A`에 있지만, 그 안의 `who()`는 **객체의 실제 타입(`C`)** 의 버전이 불려요. `parent()` 안의 `super.who()`는 `C`의 **바로 위 부모 `B`** 의 버전이에요(`A`까지 가지 않아요).

> [!example]- 🧩 퀴즈 2: 아래 코드의 문제와 해결법은? (클릭해서 정답 확인)
> ```java
> public class Shape {
>     private final String name;
>     public Shape(String name) { this.name = name; }
> }
> public class Circle extends Shape {
>     private final double r;
>     public Circle(double r) { this.r = r; }
> }
> ```
> **정답**: `Circle` 생성자에 컴파일러가 `super();`를 넣는데 `Shape()`가 없어서 **컴파일 오류**예요.
> **해설**: `public Circle(double r) { super("원"); this.r = r; }`처럼 부모 생성자를 직접 불러요. 부모에 기본 생성자를 억지로 추가하는 건 `name`이 `null`인 `Shape`를 허락하게 되니 좋은 해결이 아니에요.

> [!success] ➡️ 다음 노트
> [[04-10_메서드_오버라이딩|04-10 메서드 오버라이딩]] — 자식이 부모 메서드를 다시 정의할 때 지켜야 할 규칙(시그니처, 반환 타입, 접근 제어자, 예외), `@Override`, 그리고 `static` 메서드와 필드는 왜 "재정의"가 아니라 "숨김"인지 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(자식 객체의 메모리 배치, 메서드 찾기, 클래스 파일의 상속 정보) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/04-09/` (`Inherit.java`, `SubLayout.java`)

> [!todo] 🛠️ 실습 1 — 상속 동작과 바이트코드
> ```bash
> cd _examples/04-09
> java Inherit.java
> javac -d out Inherit.java && javap -c -cp out 'Inherit$Dog'   # super(...)·super.describe() = invokespecial
> ```

> [!todo] 🛠️ 실습 2 — 자식 객체 안의 부모 몫 (⚙️ HotSpot, 관찰만)
> ```bash
> javac --add-exports java.base/jdk.internal.misc=ALL-UNNAMED -d out SubLayout.java
> java  --add-exports java.base/jdk.internal.misc=ALL-UNNAMED -cp out SubLayout
> ```
> ```text
> Animal.name   @16
> Animal.energy @12
> Dog.breed     @20
> Dog.age       @24
> ```

### 🔬 내부 동작

#### 자식 객체는 "부모 몫 + 내 몫"이 한 줄로

실습 2의 결과를 그림으로 보면 이래요.

```text
Dog 객체 (32바이트)
+0   머리말 (마크 워드 8 + 클래스 포인터 4)   ← "나는 Dog"
+12  energy  ┐
+16  name    ┘ Animal 몫 (private name도 여기 있음!)
+20  breed   ┐
+24  age     ┘ Dog 몫
+28  빈칸 → 8의 배수로
```

부모의 필드가 **앞에**, 자식의 필드가 **뒤에** 이어 붙어요. 부모 클래스 안에서 필드 배치가 정해진 뒤 자식은 그 뒤로만 붙이기 때문에, `Animal`의 코드가 `energy`를 "+12에서 읽어"라고 컴파일되어도 `Dog`, `Cat`, 손자 클래스 객체 모두에서 **같은 위치**에 있어요. 단일 상속이라서 가능한 단순함이에요. 다중 상속이었다면 부모마다 위치가 엇갈려 조정 비용이 생겨요.

#### 메서드는 "아래에서 위로" 찾아요

`d.eat()`는 `Dog`에 `eat()`가 없지만 잘 실행돼요. `javap`를 보면 `invokevirtual Inherit$Dog.eat`로, 일단 **`Dog`의 `eat`** 이라고 적혀 있어요. JVM은 처음 실행할 때 `Dog`에서 찾고, 없으면 `Animal`, 그다음 `Object`로 **위로 올라가며** 찾아 연결해요(해석, JVMS §5.4.3.3). 한 번 찾은 결과는 기억해 두고, 실제 호출 때는 객체의 클래스가 가진 **메서드 테이블(vtable)** 에서 바로 꺼내요 → [[04-11_다형성|04-11 다형성]]

#### 클래스 파일에는 부모가 하나만 적혀요

클래스 파일 구조에는 `super_class` 항목이 **딱 하나**, `interfaces` 항목은 **배열**이에요(JVMS §4.1). 단일 상속·다중 인터페이스라는 언어 규칙이 파일 형식에까지 박혀 있어요. `Object`만 `super_class`가 비어 있어요(0).

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | 단일 클래스 상속, `super`, 모든 클래스의 조상 `Object` | JLS 1판 |
| 5 | `@Override` 어노테이션, 공변 반환 타입 | → [[04-10_메서드_오버라이딩\|04-10 메서드 오버라이딩]] |
| 8 | 인터페이스 `default` 메서드: 구현의 다중 상속이 제한적으로 가능해지며 충돌 규칙 추가 | → [[04-13_인터페이스\|04-13 인터페이스]] |
| 17 | `sealed` 클래스: 상속할 수 있는 자식을 명시적으로 제한 | JEP 409 → [[05-04_sealed_클래스\|05-04 sealed 클래스]] |
| 25 | 유연한 생성자 본문: `super(...)` 앞에 검사·계산 가능 | JEP 513 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "자식 객체를 만들면 부모 객체도 따로 하나 만들어진다"
> **사실**: 객체는 **하나**예요. 그 안에 부모 몫 칸과 자식 몫 칸이 함께 있을 뿐이에요(위 메모리 그림). 부모 생성자는 "부모 객체를 만드는" 게 아니라 **같은 객체의 부모 몫을 채우는** 일을 해요. `this`도 부모 생성자 안에서나 자식 생성자 안에서나 같은 객체예요(`getClass()`는 둘 다 `Dog`).

> [!bug] 🙅 흔한 오해: "상속은 코드 재사용을 위한 것이다"
> **사실**: 상속의 본질은 **"자식은 부모의 한 종류다(is-a)"** 라는 타입 관계예요. 코드 재사용만이 목적이면 상속보다 **합성**(필드로 갖고 일을 맡기기)이 대개 더 안전해요. "`Stack extends Vector`"(스택이 벡터의 한 종류?)는 JDK 자체의 유명한 실수로 꼽혀요. 스택인데 중간 원소를 `insertElementAt`으로 넣을 수 있게 됐거든요 → [[04-21_상속보다_합성|04-21 상속보다 합성]]

### 🏭 20년차 실무 노트

- **상속 깊이는 얕게.** 3단계를 넘는 상속 사슬은 동작 하나를 이해하려고 파일 네 개를 오가게 만들어요. 프레임워크가 요구하는 경우(예: 템플릿 메서드 기반 추상 클래스)가 아니면 인터페이스 + 합성을 먼저 생각해요.
- **상속을 허락할 거면 설계하고 문서화하고, 아니면 막아요.** 자식이 재정의해도 되는 메서드와 그때 지켜야 할 규칙을 Javadoc에 적고(`@implSpec`), 상속을 고려하지 않은 클래스는 `final`로 닫아요 → [[04-15_final_총정리|04-15 final 총정리]]
- **`@Override`는 항상 붙여요.** 부모 메서드 이름을 잘못 쓰거나 매개변수 타입이 달라 **재정의가 아니라 새 메서드**가 되는 실수를 컴파일러가 잡아 줘요 → [[04-10_메서드_오버라이딩|04-10 메서드 오버라이딩]]

> [!danger] 🔥 실무 사고 — "라이브러리를 올렸더니 우리 메서드가 엉뚱한 때 불려요"
> **증상**: 사내 공통 프레임워크를 새 버전으로 올린 뒤, 배치 작업이 시작할 때마다 DB에서 수십만 건을 두 번씩 읽어 시작 시간이 몇 분씩 늘었어요.
> **원인**: 우리 `ReportJob`은 프레임워크의 `AbstractJob`을 상속하고, 자기 필요로 `protected void prepare()`라는 메서드를 만들어 `run()` 안에서 불렀어요. 새 버전의 `AbstractJob`이 **같은 이름·같은 시그니처의 `prepare()` 훅을 추가**하고 실행 전에 자동으로 부르기 시작했어요. 우리 `prepare()`는 의도치 않게 그 훅을 **재정의**한 셈이 되어, 프레임워크가 한 번, 우리 `run()`이 한 번, 두 번 불렸어요. 컴파일 오류도 경고도 없었어요.
> **해결**: 메서드 이름을 `loadReportData()`로 바꾸고, 프레임워크 훅을 쓸 때는 반드시 `@Override`를 붙이도록 규칙을 정했어요. 장기적으로는 `AbstractJob` 상속 대신 프레임워크가 제공하는 인터페이스 구현 + 합성 구조로 바꿨어요.
> **교훈**: **내가 통제하지 못하는 클래스를 상속하면, 그 클래스의 변경이 내 클래스의 의미를 바꿔요**(깨지기 쉬운 기반 클래스 문제). 상속은 같은 팀이 함께 관리하는 클래스 사이에서, 또는 상속용으로 설계·문서화된 클래스에만 쓰세요 → [[04-21_상속보다_합성|04-21 상속보다 합성]]

### 🎤 면접 포인트

> [!question]- Q. 자바가 클래스의 다중 상속을 지원하지 않는 이유는?
> **답변 뼈대**: 다중 상속을 허용하면 두 부모가 같은 메서드를 다르게 구현했을 때 어느 것을 쓸지 모호해지고, 공통 조상의 필드가 여러 경로로 중복되는 다이아몬드 문제가 생깁니다. 이를 해결하려면 C++의 가상 상속 같은 복잡한 규칙이 필요합니다. 자바는 언어를 단순하게 유지하기 위해 상태와 구현을 가진 클래스는 단일 상속만 허용하고, 타입(계약)은 인터페이스로 여러 개 구현할 수 있게 했습니다. Java 8의 default 메서드로 생기는 충돌은 구현 클래스가 명시적으로 재정의하도록 강제해 해결합니다.
> **꼬리 질문** → "자식 클래스는 부모의 private 필드를 상속하나요?" → 자식 객체의 메모리에는 부모의 private 필드도 포함되지만, 자식 클래스의 코드에서는 접근할 수 없으므로 언어 규칙상 '상속되지 않는 멤버'입니다. 부모가 제공하는 메서드를 통해서만 사용합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): `Inherit.java` 출력, 오류 메시지 `constructor Animal in class Animal cannot be applied to given types`·`name has private access in Animal`·`'{' expected`(`extends A, B`)·`cannot inherit from final String`, `javap -c`의 `invokespecial Animal."<init>"`·`invokespecial Animal.describe`·`invokevirtual Dog.eat/describe`, `SubLayout.java`의 필드 위치(`energy@12 name@16 breed@20 age@24`)
- JLS 25 §8.1.4 (Superclasses and Subclasses), §8.2 (Class Members), §8.8.7 (Constructor Body, 암묵적 `super()`), §15.11.2 (super로 필드 접근), §15.12.4 (메서드 호출의 실행 시간 평가)
- JVMS 25 §4.1 (ClassFile: `super_class`, `interfaces`), §5.4.3.3 (Method Resolution), §6.5 `invokespecial`·`invokevirtual`
- JEP 409 (Sealed Classes), JEP 513 (Flexible Constructor Bodies)
