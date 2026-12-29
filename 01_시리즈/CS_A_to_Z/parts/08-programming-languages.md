---
title: 08. 프로그래밍 언어론
part: "08"
tags: [cs]
aliases: [프로그래밍 언어론, 바이트코드, JVM, JIT, GC, 가비지 컬렉션, 클로저, AST, 클래스 로딩, 유한 오토마타]
checked: 2026-12-23
env: JDK 25, GCC 14, Python 3
---

# 08 · 프로그래밍 언어론: Java 소스가 실행되고 객체가 사라질 때까지 누가 무엇을 할까요?

**`javac`가 옮기고, JVM이 실행하고, 닿지 않게 된 객체는 GC가 거둬요.**

![Hold.java를 javac가 바이트코드로 옮기고 JVM이 실행해 힙에 객체를 만들며, 닿지 않게 되면 GC가 거두는 순서](assets/cs08_글자에서_빈자리까지.svg)

- Java는 언제나 값을 복사해서 넘겨요. 객체의 경우 그 값이 참조예요.
- 자주 쓰는 코드만 실행 중에 기계어가 돼요. 그래서 처음이 느려요.
- GC가 언제 거두는지는 언어가 약속하지 않아요.

**읽고 나면 할 수 있는 것**

- 오류를 보고 어느 단계(글자, 문법, 타입, 클래스 로딩, 실행)에서 났는지 말할 수 있어요.
- 짧은 바이트코드를 스택을 그리며 읽을 수 있어요.
- 객체를 넘긴 뒤 무엇이 바뀌고 무엇이 안 바뀌는지 예측할 수 있어요.
- 메모리가 계속 늘 때 누수인지, 힙이 작은 것인지 구분할 수 있어요.
- "언어의 약속"과 "이 JVM의 선택"을 나눠서 말할 수 있어요.

**이동** [← 07 데이터베이스](07-databases.md) · [로드맵](../README.md) · [용어 사전](../GLOSSARY.md) · [면접 문제집](../INTERVIEW.md) · [09 객체지향 및 설계 →](09-design.md)

## 이 파트의 목차

> [!note]- 펼치면 항목과 소절로 바로 갈 수 있어요
> - [01 정의와 등장 배경: 누가 이 글자를 실행하나요?](#^p08-s01)
> - [02 선수 지식](#^p08-s02)
> - [03 기초 개념: 변수에 든 것은 객체일까요?](#^p08-s03)
>   - [3.1 Java는 먼저 옮기고, 해석하다가, 자주 쓰면 또 옮겨요](#^p08-s03-1) · 소스에서 실행까지
>   - [3.2 글자는 낱말이 되고, 낱말은 나무가 돼요](#^p08-s03-2) · 어휘 분석·구문 분석·AST
>   - [3.3 어떤 메서드가 불릴지는 실제 객체가 정해요](#^p08-s03-3) · 타입과 바인딩
>   - [3.4 객체를 대입하면 참조만 복사돼요](#^p08-s03-4) · 값과 참조
>   - [3.5 클로저는 만들어진 곳의 변수를 함께 기억해요](#^p08-s03-5) · 스코프와 클로저
> - [04 핵심 개념: 메서드가 끝나면 무엇이 사라지고 무엇이 남을까요?](#^p08-s04)
>   - [4.1 예외는 연 순서의 반대로 닫으며 올라가요](#^p08-s04-1) · 함수 호출과 예외
>   - [4.2 바이트코드는 스택에 넣고 꺼내며 계산해요](#^p08-s04-2) · 바이트코드와 스택 머신
>   - [4.3 클래스는 처음 쓸 때 한 번만 초기화돼요](#^p08-s04-3) · 클래스 로딩과 초기화
>   - [4.4 힙은 함께 쓰고, 스택은 스레드마다 따로예요](#^p08-s04-4) · JVM 실행 영역
>   - [4.5 다 쓴 메모리를 치우는 방법마다 놓치는 것이 있어요](#^p08-s04-5) · 메모리 관리 방식
> - [05 내부 동작 원리: 객체를 넘기면 원본이 바뀔까요?](#^p08-s05)
>   - [5.1 소스 한 줄이 명령 여섯 개로 나뉘어요 (완료 과제)](#^p08-s05-1) · 한 줄이 바이트코드로 실행되기까지
>   - [5.2 Java는 객체를 넘길 때도 값을 복사해요 (완료 과제)](#^p08-s05-2) · 참조를 넘긴 뒤 벌어지는 일
>   - [5.3 GC는 살아 있는 것을 찾고 나머지를 버려요](#^p08-s05-3) · 객체가 사라지기까지
> - [06 심화 개념: 방금 배포한 서버는 왜 느릴까요?](#^p08-s06)
>   - [6.1 자주 불리는 메서드만 기계어가 돼요](#^p08-s06-1) · 인터프리터와 JIT
>   - [6.2 GC는 멈춤, 처리량, 메모리를 맞바꿔요](#^p08-s06-2) · GC와 일시 정지
>   - [6.3 정규식의 원리는 되돌아가지 않는 기계예요](#^p08-s06-3) · 정규 언어와 유한 오토마타
> - [07 대안과 트레이드오프: 어떤 언어와 실행기를 고를까](#^p08-s07)
> - [08 코드와 실습: 직접 읽어 보는 JVM](#^p08-s08)
> - [09 실무 적용](#^p08-s09)
> - [10 장애와 해결: 이틀에 한 번 서버가 느려지다 죽어요](#^p08-s10)
> - [11 다른 CS 분야와의 연결](#^p08-s11)
> - [12 흔한 오해](#^p08-s12)
> - [13 면접과 꼬리 질문](#^p08-s13)
> - [14 복습 문제와 해설](#^p08-s14)
> - [15 핵심 요약과 근거](#^p08-s15)

<a id="^p08-s01"></a>

## 01 정의와 등장 배경: 누가 이 글자를 실행하나요? ^p08-s01

### `bike.hold()`를 CPU는 몰라요

CPU가 아는 것은 [02번 3.3 명령어 집합](02-architecture.md#^p02-s03-3)에서 본 명령뿐이에요. 그래서 이 글자를 CPU의 명령까지 이어 주는 프로그램이 있어야 해요. 우리가 `new`만 하고 지우지 않은 객체도 그 프로그램이 치워요.

### 언어는 규칙이고, 실행기는 프로그램이에요

![int는 32비트라는 것과 닿지 않는 객체를 거둔다는 것은 언어의 약속, 기본 GC와 참조의 크기는 실행기의 선택으로 나눈 그림](assets/cs08_약속과_선택.svg)

**프로그래밍 언어**는 사람이 뜻을 적는 **규칙**이에요. **실행기(컴파일러, 인터프리터, 런타임)는** 그 규칙대로 컴퓨터를 움직이는 **프로그램**이에요. 선택에 기대면 버전을 올리거나 환경을 바꿀 때 깨져요.

| 문장 | 누구의 말인가 |
|---|---|
| "`int`는 32비트이고 넘치면 감겨요" | Java 언어의 약속. 어떤 JVM이든 같아요 |
| "닿을 수 없는 객체의 자리는 자동으로 거둬요" | 약속. 다만 **언제, 어떻게**는 약속하지 않아요 |
| "객체의 참조는 4바이트예요" | HotSpot JVM의 선택. 설정에 따라 바뀌어요 |
| "기본 GC는 G1이에요" | 이 버전, 이 환경의 선택. 컨테이너의 크기만 바꿔도 바뀌어요([GC와 일시 정지](#^p08-s06-2)) |

<a id="^p08-s02"></a>

## 02 선수 지식 ^p08-s02

| 필요한 것 | 짧은 복습 | 돌아갈 곳 |
|---|---|---|
| 프로그램과 프로세스 | 파일로 있는 것과 실행 중인 것 | [03번 3.2 프로세스와 스레드](03-operating-systems.md#^p03-s03-2) |
| 레지스터와 명령 | CPU는 한 명령씩 읽고 실행해요 | [02번 3.3 명령어 집합](02-architecture.md#^p02-s03-3) |
| 스레드와 스택 | 스레드마다 자기 스택이 있어요 | [03번 3.2 프로세스와 스레드](03-operating-systems.md#^p03-s03-2) |
| 스택 자료구조 | 마지막에 넣은 것을 먼저 꺼내요 | [04번 3.4 스택·큐·덱](04-data-structures.md#^p04-s03-4) |
| 그래프 탐색 | 출발점에서 닿는 것을 모두 찾아요 | [05번 4.4 BFS·DFS·위상 정렬](05-algorithms.md#^p05-s04-4) |

**진단 질문**

- 메서드에 객체를 넘기고 그 안에서 매개변수에 `new`로 새 객체를 넣으면, 부른 쪽의 변수도 바뀔까요? 바뀐다고 생각했다면 [08번 5.2 참조를 넘긴 뒤 벌어지는 일](08-programming-languages.md#^p08-s05-2)가 이 파트의 핵심이에요.
- 두 객체가 서로를 가리키고 있으면 GC가 못 치울까요? 헷갈리면 [08번 5.3 객체가 사라지기까지](08-programming-languages.md#^p08-s05-3)에서 확인해요.

<a id="^p08-s03"></a>

## 03 기초 개념: 변수에 든 것은 객체일까요? ^p08-s03

**아니요. 객체는 힙에 있고, 변수에는 그 객체를 가리키는 참조가 들어 있어요.**

![스택의 b17과 same이 힙의 Bike 객체 하나를 함께 가리키고, n에는 7이라는 값이 바로 들어 있는 그림](assets/cs08_이름_둘에_객체_하나.svg)

- 글자는 토큰, 나무, 바이트코드로 바뀌고 단계마다 거절하는 오류가 달라요.
- 어떤 메서드가 불릴지는 실행할 때 실제 객체가 정해요.
- `==`는 같은 객체인지, `equals`는 내용이 같은지 물어요.

<a id="^p08-s03-1"></a>

### 3.1 Java는 먼저 옮기고, 해석하다가, 자주 쓰면 또 옮겨요 ^p08-s03-1

![Hold.java를 javac가 Hold.class로 옮기고 JVM이 해석해 실행하며, 자주 쓰는 부분은 JIT가 기계어로 바꾸는 그림](assets/cs08_해석과_JIT.svg)

**컴파일**은 한 언어를 다른 언어로 **미리 옮기는** 것이고, **인터프리트**는 읽으면서 **바로 실행하는** 것이에요. 둘은 언어의 성질이 아니라 **실행 방법**이에요.

| 방법 | 언제 기계어가 되나 | 좋은 점 | 대가 | 예 |
|---|---|---|---|---|
| 미리 컴파일(AOT) | 실행 전 | 바로 빠르게 시작 | CPU 종류마다 따로 만듦 | C, Go, Rust |
| 해석 | 안 됨. 해석기가 대신 움직임 | 어디서나 바로 | 느림 | 셸, CPython의 기본 |
| 바이트코드 + JIT | 실행 중, 자주 쓰는 것만 | 이식성과 속도, 실제 쓰임새를 보고 최적화 | 처음에 느림(예열) | Java, JavaScript |

**"Python은 느린 언어"라는 말은 정확하지 않아요.** **CPython이라는 실행기**가 대개 해석하기 때문이에요. 같은 Python 코드를 JIT가 있는 다른 실행기로 돌리면 달라져요.

<a id="^p08-s03-2"></a>

### 3.2 글자는 낱말이 되고, 낱말은 나무가 돼요 ^p08-s03-2

![version + 2 * 3이라는 글자가 낱말 다섯 개로 끊기고, 더하기 아래에 곱하기가 있는 나무로 묶이는 그림](assets/cs08_글자에서_나무까지.svg)

컴파일러의 앞부분은 우리가 문장을 읽는 순서와 비슷해요.

1. **어휘 분석(lexing)**: 글자를 낱말로 끊어요. 낱말 하나를 **토큰**이라고 해요.
2. **구문 분석(parsing)**: 낱말이 문법에 맞게 모였는지 보고 **나무 모양**으로 묶어요. 이것이 **AST(추상 구문 나무)예요.**
3. **의미 분석**: 이름이 무엇을 가리키는지, 타입이 맞는지 확인해요.

> [!quote]- 실제 출력 전체: 글자, 토큰, 나무, 명령, 결과
> ```text title="labs/08/Mini.out"
> [1] 소스     version + 2 * 3
> [2] 토큰     [이름(version), 기호(+), 수(2), 기호(*), 수(3)]
> [3] 나무
>     +
>       version
>       *
>         2
>         3
> [4] 명령과 실행 (version = 7)
>     load version  스택(위→아래) [7]
>     push 2        스택(위→아래) [2, 7]
>     push 3        스택(위→아래) [3, 2, 7]
>     mul           스택(위→아래) [6, 7]
>     add           스택(위→아래) [13]
>     결과 13
> [5] 어느 단계에서 거절될까요?
>     version # 1    어휘 오류: 9번째 글자 '#'
>     version + * 3  구문 오류: 값이 올 자리에 기호(*)
>     speed + 1      이름 오류: speed이(가) 무엇인지 몰라요
> ```

**우선순위는 규칙의 층으로 적어요.** 합은 곱을 `+`로 이은 것, 곱은 값을 `*`로 이은 것이에요.

**코드: 합의 규칙이 곱의 규칙을 불러요**

```java
Node sum() {                                       // 합 = 곱 ("+" 곱)*
    Node left = product();
    while (peek("+")) { at++; left = new Bin('+', left, product()); }
    return left;
}
```

> [!quote]- 코드 전체: 구문 분석기
> ```java title="labs/08/Mini.java#parser"
> sealed interface Node permits Num, Name, Bin {}
> record Num(int value) implements Node {}
> record Name(String id) implements Node {}
> record Bin(char op, Node left, Node right) implements Node {}
>
> static class Parser {
>     final List<Token> tokens; int at = 0;
>     Parser(List<Token> tokens) { this.tokens = tokens; }
>
>     Node parse() {
>         Node n = sum();
>         if (at < tokens.size()) throw new IllegalArgumentException("구문 오류: " + tokens.get(at) + " 앞에서 식이 끝났어야 해요");
>         return n;
>     }
>     Node sum() {                                                      // 합 = 곱 ("+" 곱)*
>         Node left = product();
>         while (peek("+")) { at++; left = new Bin('+', left, product()); }
>         return left;
>     }
>     Node product() {                                                  // 곱 = 값 ("*" 값)*
>         Node left = atom();
>         while (peek("*")) { at++; left = new Bin('*', left, atom()); }
>         return left;
>     }
>     Node atom() {                                                     // 값 = 수 | 이름 | "(" 합 ")"
>         if (at == tokens.size()) throw new IllegalArgumentException("구문 오류: 값이 올 자리에서 식이 끝났어요");
>         Token t = tokens.get(at++);
>         if (t.kind().equals("수")) return new Num(Integer.parseInt(t.text()));
>         if (t.kind().equals("이름")) return new Name(t.text());
>         if (t.text().equals("(")) {
>             Node inside = sum();
>             if (!peek(")")) throw new IllegalArgumentException("구문 오류: 닫는 괄호가 없어요");
>             at++;
>             return inside;
>         }
>         throw new IllegalArgumentException("구문 오류: 값이 올 자리에 " + t);
>     }
>     boolean peek(String text) { return at < tokens.size() && tokens.get(at).text().equals(text); }
> }
> ```

![version # 1은 모르는 글자라 어휘 오류, version + * 3은 순서가 틀려 구문 오류, speed + 1은 없는 이름이라 이름 오류가 나는 결과](assets/cs08_거절되는_단계.svg)

없는 이름은 의미 분석에서 걸려요. `javac`의 오류도 이렇게 나눠 읽으면 어디를 볼지 알 수 있어요. JSON을 읽다 난 오류도, SQL의 `syntax error at or near`와 `column does not exist`도 같은 구분이에요.

<a id="^p08-s03-3"></a>

### 3.3 어떤 메서드가 불릴지는 실제 객체가 정해요 ^p08-s03-3

![컴파일할 때는 변수의 타입 Notifier에 send(String)이 있는지 확인하고, 실행할 때는 실제 객체 SmsNotifier의 send를 부르는 그림](assets/cs08_두_번_고르는_메서드.svg)

**타입**은 "이 값으로 무엇을 할 수 있는가"의 약속이에요. 언제 확인하느냐로 나눠요.

| 구분 | 뜻 | 예 |
|---|---|---|
| 정적 타입 | 실행하기 전에 변수와 식의 타입을 확인 | Java, Kotlin, Go |
| 동적 타입 | 실행하면서 **값의** 타입을 확인 | Python, JavaScript |

**"강한 타입, 약한 타입"은 다른 축이에요.** 타입이 안 맞을 때 **알아서 바꿔 주느냐**의 정도예요. Python은 동적이지만 `"7" + 1`을 거절하고, JavaScript는 `"71"`로 만들어요. 정해진 정의가 없어서 면접에서는 구체적인 동작으로 말하는 편이 안전해요.

**바인딩(binding)은** 이름과 대상을 잇는 일이에요. 그림의 메서드 고르기도 바인딩이고, 두 번에 나눠 일어나요.

```java
Notifier n = new SmsNotifier();   // 변수의 타입은 Notifier, 객체의 타입은 SmsNotifier
n.send("확보됐어요");              // 어떤 send가 불릴까요?
```

- **컴파일할 때**: `Notifier`에서 **어떤 모양의 메서드**인지 정해요. 같은 이름이 여럿이면(오버로딩) 여기서 골라요.
- **실행할 때**: 실제 객체의 것을 골라요(오버라이딩). 이것을 **동적 디스패치**라고 해요. 다형성(09번)이 이 위에 서 있어요.

<a id="^p08-s03-4"></a>

### 3.4 객체를 대입하면 참조만 복사돼요 ^p08-s03-4

![Bike same = b17으로 참조를 복사하고 same.version을 100으로 바꾸니 b17.version도 100이 되는 결과](assets/cs08_별명으로_고치기.svg)

Java의 변수에 담기는 것은 두 종류예요.

- **기본 타입 값**: `int`, `long`, `boolean` 같은 8가지. 변수에 값 자체가 있어요.
- **참조**: 객체가 있는 곳을 가리키는 값. **객체는 변수 안에 없어요.**

두 이름이 한 객체를 가리키는 것을 **별명(aliasing)이라고** 해요. `==`는 참조가 같은지 물어요. `equals`는 내용이 같은지 묻는데, 정의하지 않으면 `==`와 같아요.

**참조는 집 주소를 적은 쪽지와 비슷해요.** 쪽지를 복사해도 집은 하나예요. **쪽지와 다른 점은** 둘이에요. 쪽지의 주소는 사람이 읽고 고칠 수 있지만 Java의 참조는 숫자로 꺼내거나 더할 수 없어요. 그리고 GC가 집을 옮기면 **모든 쪽지를 알아서 고쳐 줘요.**

<a id="^p08-s03-5"></a>

### 3.5 클로저는 만들어진 곳의 변수를 함께 기억해요 ^p08-s03-5

![Java는 값을 복사해 B17 B18 B19를, Python은 변수를 기억해 B19 세 번을, 기본값으로 붙잡으면 B17 B18 B19를 출력하는 비교](assets/cs08_언어마다_다른_클로저.svg)

**스코프(scope)는** 이름이 통하는 범위예요. Java는 중괄호로 범위가 정해지고, 안쪽에서 바깥 이름을 볼 수 있어요. 코드의 **적힌 위치**로 정해지기 때문에 정적 스코프라고 해요.

**클로저(closure)는** 함수가 자기가 만들어진 곳의 변수를 함께 기억하는 거예요. 아래 `counter()`는 이미 끝났는데 안의 `count`는 살아 있고, `a`와 `b`는 서로 다른 `count`를 기억해서 `a: 1 2 3,  b: 1`이 나와요.

**코드: 끝난 메서드의 변수를 기억하는 람다**

```java
static IntSupplier counter() {
    int[] count = {0};                    // 배열의 참조는 안 바뀌고, 안의 값만 바뀌어요
    return () -> ++count[0];
}
```

> [!quote]- 코드와 실제 출력 전체: Java의 클로저
> ```java title="labs/08/Closure.java#code"
> static IntSupplier counter() {
>     int[] count = {0};                    // 배열의 참조는 안 바뀌고, 안의 값만 바뀌어요
>     return () -> ++count[0];
> }
>
> public static void main(String[] args) {
>     IntSupplier a = counter(), b = counter();
>     System.out.println("a: " + a.getAsInt() + " " + a.getAsInt() + " " + a.getAsInt() + ",  b: " + b.getAsInt());
>
>     var prints = new ArrayList<Supplier<String>>();
>     for (String id : List.of("B17", "B18", "B19")) prints.add(() -> id);   // 돌 때마다 새 id
>     for (var p : prints) System.out.print(p.get() + " ");
>     System.out.println();
> }
> ```
>
> ```text title="labs/08/Closure.out"
> a: 1 2 3,  b: 1
> B17 B18 B19
> ```

**Java는 다시 대입하는 변수를 람다에 못 쓰게 해요.** 람다가 쓰는 바깥 지역 변수는 `final`이거나 **한 번도 다시 대입하지 않은** 것이어야 해요. Java는 변수가 아니라 **값을 복사해서** 담기 때문이에요. 나중에 원본이 바뀌면 둘이 어긋나니 아예 금지해요. 위 코드의 `int[]`는 이 조건을 피하는 우회예요. 여러 스레드가 함께 쓰면 [11번 3.2 원자성·가시성·순서](11-concurrency.md#^p11-s03-2)의 경쟁 상태가 되니 조심하세요.

**Python은 값이 아니라 변수를 기억해요.** 함수가 불릴 때 변수 `bike`를 찾아보니 반복이 끝난 뒤의 값이라 셋 다 `B19`예요. 문법이 비슷하다고 뜻까지 같다고 믿으면 안 돼요.

> [!quote]- 코드와 실제 출력 전체: Python의 클로저
> ```python title="labs/08/closure.py"
> prints = []
> for bike in ["B17", "B18", "B19"]:
>     prints.append(lambda: bike)                 # 값이 아니라 변수 bike를 기억해요
> print(*[p() for p in prints])
> prints = [lambda bike=bike: bike for bike in ["B17", "B18", "B19"]]   # 만들 때의 값을 붙잡아요
> print(*[p() for p in prints])
> ```
>
> ```text title="labs/08/closure_py.out"
> B19 B19 B19
> B17 B18 B19
> ```

<a id="^p08-s04"></a>

## 04 핵심 개념: 메서드가 끝나면 무엇이 사라지고 무엇이 남을까요? ^p08-s04

**프레임의 지역 변수는 사라지고, 힙의 객체는 닿는 동안 남아요.**

![approve 메서드가 끝나면 프레임과 지역 변수는 사라지지만, 정적 맵이 가리키는 결과 객체는 힙에 남고 아무도 안 가리키는 자전거 객체는 거둬지는 그림](assets/cs08_사라지는_것과_남는_것.svg)

- 예외는 프레임을 접으면서 받아 줄 곳을 찾아요.
- 클래스는 처음 쓸 때 한 번 초기화돼요. 실패하면 그다음부터 오류 이름이 달라져요.
- 힙은 모든 스레드가 함께 쓰고, 스택은 스레드마다 따로예요.

<a id="^p08-s04-1"></a>

### 4.1 예외는 연 순서의 반대로 닫으며 올라가요 ^p08-s04-1

![연결을 열고 문장을 연 뒤 예외가 나면 문장, 연결 순서로 닫고 finally를 거쳐 main의 catch가 자전거 갱신 실패를 받는 순서](assets/cs08_연_순서의_반대로.svg)

메서드를 부르면 JVM은 그 스레드의 스택에 **프레임(frame)을** 하나 쌓아요. 매개변수와 지역 변수, 계산용 작은 스택이 들어 있어요. 끝나면 버려요. 끝없는 재귀는 스택을 다 써서 `StackOverflowError`가 나요.

> [!quote]- 코드 전체: 연결과 문장을 열고 승인하다가 실패하기
> ```java title="labs/08/Unwind.java#code"
> record Resource(String name) implements AutoCloseable {
>     Resource { System.out.println("  열기 " + name); }
>     public void close() { System.out.println("  닫기 " + name); throw new IllegalStateException(name + " 닫기 실패"); }
> }
>
> static void approve() {
>     try (var connection = new Resource("연결"); var statement = new Resource("문장")) {
>         System.out.println("  승인하다가 문제가 생김");
>         throw new RuntimeException("자전거 갱신 실패");
>     } finally {
>         System.out.println("  approve의 finally");
>     }
> }
> ```

> [!quote]- 실제 출력 전체: 닫힌 순서와 덧붙은 예외
> ```text title="labs/08/Unwind.out"
>   열기 연결
>   열기 문장
>   승인하다가 문제가 생김
>   닫기 문장
>   닫기 연결
>   approve의 finally
>   main이 받은 것: 자전거 갱신 실패
>     덧붙은 것: 문장 닫기 실패
>     덧붙은 것: 연결 닫기 실패
>   끝없는 재귀: 수천 번 이상 들어간 뒤 StackOverflowError
> ```

- **닫다가 또 실패해도 원래 예외가 살아남아요.** `try-with-resources`는 처음 예외를 던지고 나머지를 덧붙여 줘요. `finally`에 `close()`를 직접 쓰면 나중 예외가 **진짜 원인을 덮어써요.**
- **예외를 삼키면 롤백이 안 돼요.** 저장 중 고장(T6)에서 예외가 위로 올라가야 롤백돼요. 중간에서 `catch`하고 삼키면 바깥은 성공한 줄 알고 커밋해요.

**예상한 결과는 값으로, 어쩔 수 없는 일은 예외로 알려요.** "이미 다른 사람이 빌렸다"는 고장이 아니니 결과 타입으로 돌려주고, DB 연결이 끊긴 것은 예외로 던져요. Go처럼 오류를 늘 값으로 돌려주는 언어도 있어요. 놓치기 어려운 대신 코드가 길어져요.

<a id="^p08-s04-2"></a>

### 4.2 바이트코드는 스택에 넣고 꺼내며 계산해요 ^p08-s04-2

![7, 2, 3을 차례로 스택에 넣고 mul이 2와 3을 꺼내 6을, add가 7과 6을 꺼내 13을 넣는 모습](assets/cs08_스택으로_계산하기.svg)

**바이트코드**는 JVM이라는 **가상의 CPU**의 명령이에요. 진짜 CPU와 달리 레지스터가 없어서, 레지스터 개수가 다른 어떤 CPU로도 옮길 수 있어요.

그림은 실습 1에서 만든 작은 언어의 명령이고, 진짜 바이트코드도 거의 같아요.

| 명령 | 뜻 |
|---|---|
| `aload_0`, `iload_0` | 0번 지역 변수의 참조(a) 또는 정수(i)를 스택에 넣기 |
| `iconst_1` | 정수 1을 넣기 |
| `iadd` | 둘을 꺼내 더한 결과를 넣기 |
| `getfield`, `putfield` | 객체의 필드를 읽기, 쓰기 |
| `astore_0`, `istore_0` | 스택의 맨 위를 0번 지역 변수에 넣기 |
| `new`, `invokespecial` | 객체 자리를 만들기, 생성자를 부르기 |

<a id="^p08-s04-3"></a>

### 4.3 클래스는 처음 쓸 때 한 번만 초기화돼요 ^p08-s04-3

![상수 MAX를 읽으면 초기화 없이 20, WAIT를 읽으면 초기화한 뒤 2, 초기화에 실패하는 클래스는 처음에 ExceptionInInitializerError, 두 번째부터 NoClassDefFoundError가 나는 결과](assets/cs08_두_번째부터_다른_이름.svg)

JVM은 클래스를 **처음 필요할 때** 읽고, 이런 단계를 거쳐요.

1. **로딩**: `.class`를 찾아 읽어요.
2. **링크**: 바이트코드가 규칙에 맞는지 검증하고, 정적 필드의 자리를 기본값(0, `null`)으로 만들어요.
3. **초기화**: `static` 필드의 대입과 `static {}` 블록을 적힌 순서대로 실행해요. **딱 한 번**이에요.

**초기화가 일어나는 때는 언어가 정해 놨어요.** 인스턴스를 만들 때, 정적 메서드를 부를 때, 정적 필드에 쓰거나 **상수가 아닌** 정적 필드를 읽을 때예요. 배열만 만들 때는 일어나지 않고, 자식을 만들면 부모가 먼저 초기화돼요.

> [!quote]- 코드와 실제 출력 전체: 초기화가 일어나는 때와 안 일어나는 때
> ```java title="labs/08/Init.java"
> /** 클래스가 언제 초기화되는지 봐요. */
> public class Init {
>     static class Limits {
>         static final int MAX = 20;                         // 컴파일할 때 값이 정해지는 상수
>         static final Integer WAIT = Integer.valueOf(2);    // 실행해야 값이 정해짐
>         static { System.out.println("    Limits 초기화"); }
>     }
>     static class Parent { static { System.out.println("    Parent 초기화"); } }
>     static class Child extends Parent { static { System.out.println("    Child 초기화"); } }
>     static class Broken { static final int N = Integer.parseInt("스무개"); }
>
>     public static void main(String[] args) {
>         System.out.println("[1] 상수 MAX 읽기");        System.out.println("    " + Limits.MAX);
>         System.out.println("[2] 배열만 만들기");         System.out.println("    길이 " + new Limits[3].length);
>         System.out.println("[3] 상수가 아닌 WAIT 읽기");  System.out.println("    " + Limits.WAIT);
>         System.out.println("[4] 자식 만들기");           new Child(); new Child();
>         System.out.println("[5] 초기화에 실패하는 클래스를 두 번 쓰기");
>         for (int i = 0; i < 2; i++)
>             try { System.out.println(Broken.N); } catch (Throwable t) { System.out.println("    " + t.getClass().getSimpleName()); }
>     }
> }
> ```
>
> ```text title="labs/08/Init.out"
> [1] 상수 MAX 읽기
>     20
> [2] 배열만 만들기
>     길이 3
> [3] 상수가 아닌 WAIT 읽기
>     Limits 초기화
>     2
> [4] 자식 만들기
>     Parent 초기화
>     Child 초기화
> [5] 초기화에 실패하는 클래스를 두 번 쓰기
>     ExceptionInInitializerError
>     NoClassDefFoundError
> ```

- **상수를 바꾸면 쓰는 쪽도 다시 컴파일해야 해요.** `MAX = 20`은 컴파일할 때 값이 정해져서 **쓰는 쪽에 20이 박혀요.** 라이브러리만 갈아 끼우면 다시 컴파일하지 않은 쪽은 옛 값을 써요.
- **`NoClassDefFoundError`를 보면 맨 처음 오류를 찾아요.** 초기화에 실패하면 처음에는 `ExceptionInInitializerError`, **그 뒤로는 `NoClassDefFoundError`가** 나요. 클래스 파일은 멀쩡히 있는데 "라이브러리가 빠졌나?"만 찾으면 시간을 버려요.

JVM은 초기화를 스레드에 안전하게 해요. 여러 스레드가 동시에 처음 쓰면 하나가 초기화하고 나머지는 기다려요. 그래서 정적 필드로 하나만 두는 객체는 따로 잠글 필요가 없어요.

<a id="^p08-s04-4"></a>

### 4.4 힙은 함께 쓰고, 스택은 스레드마다 따로예요 ^p08-s04-4

![스레드 1과 2가 저마다 스택을 갖고, 힙의 객체와 메서드 영역의 클래스 정보는 함께 쓰는 그림](assets/cs08_함께_쓰는_힙.svg)

JVM 명세가 정한 구역이에요.

| 구역 | 누구 것 | 담는 것 | 넘치면 |
|---|---|---|---|
| 힙 | 모든 스레드가 공유 | 모든 객체와 배열 | `OutOfMemoryError: Java heap space` |
| 메서드 영역 | 공유 | 클래스 정보, 메서드의 코드 | `OutOfMemoryError: Metaspace` (HotSpot) |
| JVM 스택 | 스레드마다 | 프레임. 지역 변수와 계산 스택 | `StackOverflowError` |
| pc 레지스터 | 스레드마다 | 지금 실행하는 명령의 위치 | - |
| 네이티브 스택 | 스레드마다 | C로 된 코드가 쓰는 스택 | 위와 비슷 |

**지역 변수라서 안전하다는 말은 참조가 밖으로 나가면 깨져요.** 지역 변수는 다른 스레드가 볼 수 없지만, **지역 변수가 가리키는 객체**는 힙에 있어요. 참조를 얻은 스레드는 누구나 볼 수 있어요([11번 3.2 원자성·가시성·순서](11-concurrency.md#^p11-s03-2)).

**프로세스의 메모리는 힙보다 커요.** 힙을 512MB로 정해도 메타스페이스, 스레드 스택, JIT가 만든 코드, GC의 장부가 더 있어요. 컨테이너 한도를 512MB로 같이 정하면 [03번의 메모리 부족](03-operating-systems.md#^p03-s06-3) 종료를 당해요. 이때는 Java의 `OutOfMemoryError` 없이 프로세스가 그냥 사라져요.

<a id="^p08-s04-5"></a>

### 4.5 다 쓴 메모리를 치우는 방법마다 놓치는 것이 있어요 ^p08-s04-5

![x와 y가 서로 가리킬 때 참조 세기는 수가 1이라 남기고, 추적하는 GC는 출발점에서 닿지 않아 치우는 비교](assets/cs08_서로_가리키는_둘.svg)

| 방식 | 언제 치우나 | 좋은 점 | 대가 | 예 |
|---|---|---|---|---|
| 손으로 | 프로그래머가 `free` | 정확히 원할 때, 가볍게 | 잊거나, 너무 일찍 지움 | C |
| 참조 세기 | 가리키는 수가 0이 되는 순간 | 바로 치워짐 | 셀 때마다 비용, 순환을 못 치움 | CPython, Swift |
| 추적(GC) | 가끔 모아서, 닿는 것만 남김 | 순환도 치움, 할당이 빠름 | 멈춤, 여유 메모리가 더 필요 | Java, Go |
| 소유권 | 소유자의 범위가 끝날 때. 컴파일러가 확인 | 실행 중 비용이 거의 없고 안전 | 배우기 어렵고 코드가 제약됨 | Rust |

![free로 돌려준 뒤 b->version을 읽자 AddressSanitizer가 heap-use-after-free를 알리는 결과](assets/cs08_돌려준_뒤에_읽기.svg)

> [!quote]- 코드와 실제 출력 전체: AddressSanitizer가 알려 준 두 줄
> ```c title="labs/08/uaf.c"
> #include <stdio.h>
> #include <stdlib.h>
> struct bike { int version; };
> int main(void) {
>     struct bike *b = malloc(sizeof *b);
>     b->version = 7;
>     free(b);                          /* 돌려줬는데 */
>     printf("%d\n", b->version);       /* 다시 읽어요 */
> }
> ```
>
> ```text title="labs/08/uaf.out"
> ==12==ERROR: AddressSanitizer: heap-use-after-free on address 0x502000000010 at pc 0x000000401240 bp 0x7ffda704f050 sp 0x7ffda704f048
> READ of size 4 at 0x502000000010 thread T0
>     #0 0x40123f in main /w/uaf.c:8
> freed by thread T0 here:
>     #1 0x401208 in main /w/uaf.c:7
>     #1 0x4011b7 in main /w/uaf.c:5
> SUMMARY: AddressSanitizer: heap-use-after-free /w/uaf.c:8 in main
> ```

**검사 도구가 없었다면 대개 그럴듯한 값이 나오고 조용히 넘어가요.** 이런 버그가 보안 구멍이 돼요.

> [!quote]- 코드와 실제 출력 전체: CPython의 참조 수가 변하는 모습
> ```python title="labs/08/refcount.py"
> import gc, sys, weakref
> class Bike: pass
> gc.disable()                                    # 참조 세기만 남겨요
> b = Bike(); w = weakref.ref(b)
> print("[1] 참조 수:", sys.getrefcount(b) - 1)     # 물어보느라 잠깐 늘어난 하나를 빼요
> other = b
> print("[2] 별명을 하나 더 만들면:", sys.getrefcount(b) - 1)
> del b, other
> print("[3] 둘 다 지우면 바로 사라졌나?", w() is None)
> x, y = Bike(), Bike(); x.friend, y.friend = y, x; w = weakref.ref(x)
> del x, y
> print("[4] 서로 가리키면 사라졌나?", w() is None)
> gc.collect()
> print("[5] 순환을 찾는 수집기를 돌리면?", w() is None)
> ```
>
> ```text title="labs/08/refcount.out"
> [1] 참조 수: 1
> [2] 별명을 하나 더 만들면: 2
> [3] 둘 다 지우면 바로 사라졌나? True
> [4] 서로 가리키면 사라졌나? False
> [5] 순환을 찾는 수집기를 돌리면? True
> ```

**참조 세기는 순환을 못 치워서** CPython은 순환을 찾는 수집기를 따로 둬요.

**Java에도 누수가 있어요.** GC는 "닿을 수 없는 것"만 치워요. "**다시는 안 쓸 것**"은 몰라요. 정적 맵에 넣고 잊으면 영원히 닿아요([장애와 해결](#^p08-s10)의 메모리 누수).

<a id="^p08-s05"></a>

## 05 내부 동작 원리: 객체를 넘기면 원본이 바뀔까요? ^p08-s05

**가리키는 객체를 고치면 바뀌고, 매개변수에 새 객체를 넣으면 안 바뀌어요.**

![change는 넘겨받은 참조가 가리키는 같은 객체를 고쳐 부른 쪽에 보이고, reassign은 자기 매개변수만 새 객체로 바꿔 부른 쪽은 그대로인 비교](assets/cs08_넘긴_뒤_바뀌는_것.svg)

- `version + 1` 한 줄은 명령 여섯 개예요. 읽기와 쓰기 사이에 틈이 있어요.
- Java는 언제나 값을 복사해서 넘겨요.
- GC는 쓰레기를 찾지 않아요. 살아 있는 것을 찾고 나머지를 버려요.

<a id="^p08-s05-1"></a>

### 5.1 소스 한 줄이 명령 여섯 개로 나뉘어요 (완료 과제) ^p08-s05-1

![aload_0 두 번, getfield로 7을 읽고, iconst_1과 iadd로 8을 만든 뒤 putfield로 힙에 쓰는 명령 여섯 개](assets/cs08_한_줄이_여섯_명령.svg)

`b.version = b.version + 1`이 7을 8로 바꾸는 과정이에요. `B17`은 객체를 가리키는 참조예요.

> [!quote]- 코드 전체: 넘겨받아 바꾸는 세 메서드
> ```java title="labs/08/Passing.java#code"
> static class Bike { String status = "AVAILABLE"; int version = 7; }
>
> static void change(Bike b)   { b.status = "HELD"; b.version = b.version + 1; }
>
> static void reassign(Bike b) { b = new Bike(); b.status = "HELD"; }
>
> static void number(int n)    { n = n + 1; }
> ```

> [!quote]- 실제 바이트코드 전체: `javap -c`로 본 세 메서드
> ```text title="labs/08/Passing.javap"
>   static void change(Passing$Bike);
>     Code:
>          0: aload_0
>          1: ldc           #7                  // String HELD
>          3: putfield      #9                  // Field Passing$Bike.status:Ljava/lang/String;
>          6: aload_0
>          7: aload_0
>          8: getfield      #15                 // Field Passing$Bike.version:I
>         11: iconst_1
>         12: iadd
>         13: putfield      #15                 // Field Passing$Bike.version:I
>         16: return
>
>   static void reassign(Passing$Bike);
>     Code:
>          0: new           #10                 // class Passing$Bike
>          3: dup
>          4: invokespecial #19                 // Method Passing$Bike."<init>":()V
>          7: astore_0
>          8: aload_0
>          9: ldc           #7                  // String HELD
>         11: putfield      #9                  // Field Passing$Bike.status:Ljava/lang/String;
>         14: return
>
>   static void number(int);
>     Code:
>          0: iload_0
>          1: iconst_1
>          2: iadd
>          3: istore_0
>          4: return
> ```

> [!note]- 명령마다 스택과 힙에 든 값 (`change`의 6번 위치부터)
> | 위치 | 명령 | 계산 스택 (왼쪽이 위) | 힙의 version |
> |---|---|---|---|
> | 6 | `aload_0` | `[B17]` | 7 |
> | 7 | `aload_0` | `[B17] [B17]` | 7 |
> | 8 | `getfield version` | `7 [B17]` | 7 |
> | 11 | `iconst_1` | `1 7 [B17]` | 7 |
> | 12 | `iadd` | `8 [B17]` | 7 |
> | 13 | `putfield version` | (비어 있음) | **8** |

**`version++`이라고 줄여 써도 틈은 그대로예요.** 읽은 뒤 쓰기 전에 다른 스레드가 끼어들 수 있어요. CPU 명령에서 본 틈([02번 5.1 코드 한 줄의 여행](02-architecture.md#^p02-s05-1))이 여기에도 있고, 막는 방법은 [11번 3.2 원자성·가시성·순서](11-concurrency.md#^p11-s03-2)에서 다뤄요.

`aload_0`이 두 번인 것은 마지막 `putfield`도 "어느 객체의" 필드에 쓸지 알아야 하기 때문이에요.

<a id="^p08-s05-2"></a>

### 5.2 Java는 객체를 넘길 때도 값을 복사해요 (완료 과제) ^p08-s05-2

![number와 reassign을 부른 뒤에는 AVAILABLE 7 그대로이고, change를 부른 뒤에만 HELD 8이 되는 결과](assets/cs08_세_메서드의_결과.svg)

**복사되는 값이 참조일 뿐이에요.** 그 참조를 따라가 객체를 고치면 부른 쪽에도 보이고, 자기 칸의 참조만 바꾸면 안 보여요.

> [!quote]- 부르는 코드와 실제 출력 전체: 세 메서드를 부른 뒤의 상태
> ```java title="labs/08/Passing.java#main"
> public static void main(String[] args) {
>     Bike b17 = new Bike();
>     number(b17.version);
>     System.out.println("number 뒤    " + b17.status + ", " + b17.version);
>     reassign(b17);
>     System.out.println("reassign 뒤  " + b17.status + ", " + b17.version);
>     change(b17);
>     System.out.println("change 뒤    " + b17.status + ", " + b17.version);
>     Bike same = b17;
>     same.version = 100;
>     System.out.println("별명으로 바꾼 뒤 " + b17.version + ", 같은 객체인가? " + (same == b17));
> }
> ```
>
> ```text title="labs/08/Passing.out"
> number 뒤    AVAILABLE, 7
> reassign 뒤  AVAILABLE, 7
> change 뒤    HELD, 8
> 별명으로 바꾼 뒤 100, 같은 객체인가? true
> ```

**바이트코드도 달라요.** `reassign`의 `astore_0`은 **자기 프레임의 0번 칸**에만 써요. `change`의 `putfield`는 힙의 객체에 써요.

**"객체는 참조로 넘긴다"는 말은 틀려요.** 정말 참조로 넘기는(call by reference) 언어라면 `reassign`이 부른 쪽의 변수까지 바꿔야 해요. C++의 `Bike&`가 그래요. 면접에서는 "참조라는 값을 복사해서 넘긴다"고 말하세요.

**받은 리스트를 고치는 메서드는 부른 쪽의 데이터를 바꿔요.** 의도한 것이면 이름에 드러내고, 아니면 `List.copyOf`로 복사하거나 `record`처럼 바꿀 수 없는 타입을 쓰세요. 다만 `record`도 안에 담은 배열이나 리스트의 **내용**까지 얼려 주지는 않아요.

<a id="^p08-s05-3"></a>

### 5.3 GC는 살아 있는 것을 찾고 나머지를 버려요 ^p08-s05-3

![지역 변수에서 승인 R1과 자전거 B17로, 정적 맵에서 캐시된 결과로 닿고, 서로만 가리키는 x와 y는 닿지 않는 그림](assets/cs08_닿으면_살아_있어요.svg)

그래프 탐색([05번 4.4 BFS·DFS·위상 정렬](05-algorithms.md#^p05-s04-4))과 같은 일이에요.

1. **출발점(GC 루트)을** 모아요. 실행 중인 메서드의 지역 변수, 정적 필드, 실행 중인 스레드 등이에요.
2. 거기서 참조를 따라 **닿는 것을 모두** 표시해요.
3. 표시되지 않은 자리를 거둬요. 많은 GC는 살아남은 것을 한쪽으로 옮겨 빈자리를 모아요.

![지역 변수를 비우거나 서로만 가리키면 치워지고, 정적 맵에 넣고 잊으면 남으며, 맵에서 빼면 치워지는 결과](assets/cs08_치워졌나.svg)

> [!quote]- 코드와 실제 출력 전체: 다섯 경우에 치워졌는지
> ```java title="labs/08/Reach.java"
> import java.lang.ref.WeakReference;
> import java.util.*;
>
> /** 닿을 수 있으면 남고, 닿을 수 없으면 치워져요. System.gc()는 부탁일 뿐이라 여러 번 확인해요. */
> public class Reach {
>     static class Bike { final byte[] load = new byte[1_000_000]; Bike friend; }
>     static final Map<String, Bike> CACHE = new HashMap<>();
>
>     static boolean gone(WeakReference<?> w) throws InterruptedException {
>         for (int i = 0; i < 20 && w.get() != null; i++) { System.gc(); Thread.sleep(20); }
>         return w.get() == null;
>     }
>
>     public static void main(String[] args) throws Exception {
>         Bike kept = new Bike();
>         var a = new WeakReference<>(kept);
>         System.out.println("[1] 지역 변수가 가리키는 중      치워졌나? " + gone(a) + " (쓰는 중: " + kept.load.length + ")");
>         kept = null;
>         System.out.println("[2] 지역 변수를 비운 뒤          치워졌나? " + gone(a));
>
>         Bike x = new Bike(), y = new Bike();
>         x.friend = y; y.friend = x;
>         var b = new WeakReference<>(x);
>         x = y = null;
>         System.out.println("[3] 둘이 서로만 가리킬 때        치워졌나? " + gone(b));
>
>         CACHE.put("A/B17", new Bike());
>         var c = new WeakReference<>(CACHE.get("A/B17"));
>         System.out.println("[4] static 맵에 넣고 잊었을 때    치워졌나? " + gone(c));
>         CACHE.remove("A/B17");
>         System.out.println("[5] 맵에서 뺀 뒤                치워졌나? " + gone(c));
>     }
> }
> ```
>
> ```text title="labs/08/Reach.out"
> [1] 지역 변수가 가리키는 중      치워졌나? false (쓰는 중: 1000000)
> [2] 지역 변수를 비운 뒤          치워졌나? true
> [3] 둘이 서로만 가리킬 때        치워졌나? true
> [4] static 맵에 넣고 잊었을 때    치워졌나? false
> [5] 맵에서 뺀 뒤                치워졌나? true
> ```

**닿을 수 없게 된 순간 바로 치운다는 약속은 없어요.** `System.gc()`도 부탁일 뿐이에요. 그래서 파일이나 DB 연결을 "객체가 사라질 때 닫히겠지"에 맡기면 안 돼요. 연결은 20개뿐인데 GC는 **메모리가 부족해야** 움직여요. 연결이 먼저 바닥나요. `try-with-resources`로 직접 닫아요.

<a id="^p08-s06"></a>

## 06 심화 개념: 방금 배포한 서버는 왜 느릴까요? ^p08-s06

**처음에는 해석하고, 자주 쓰는 코드만 나중에 기계어로 바꾸기 때문이에요.**

![check 메서드 한 번에 걸린 시간이 첫 묶음 53.1ns에서 천 번째 묶음 1.2ns로 줄고, 해석만 하면 28.7ns인 막대](assets/cs08_쓸수록_빨라지는_코드.svg)

- 성능을 잴 때 처음 몇천 번은 버려요.
- 작은 컨테이너에서는 노트북과 다른 GC로 돌 수 있어요. GC와 힙은 직접 적어요.
- 사용자가 보낸 글자에는 되돌아가기가 폭발하는 정규식을 쓰지 않아요.

[JIT](#^p08-s06-1)와 [GC](#^p08-s06-2)는 서버의 지연을 볼 때 필요해요. [오토마타](#^p08-s06-3)는 정규식을 직접 짜거나 받을 때 읽으면 돼요.

<a id="^p08-s06-1"></a>

### 6.1 자주 불리는 메서드만 기계어가 돼요 ^p08-s06-1

![바이트코드를 해석하다가 자주 불리면 가볍게 한 번, 더 자주 불리면 공들여 기계어로 바꾸고, 가정이 깨지면 해석으로 되돌아가는 그림](assets/cs08_해석에서_기계어로.svg)

HotSpot JVM은 처음에 바이트코드를 해석하면서 **무엇이 자주 불리는지** 세요. 자주 쓰는 메서드를 골라 기계어로 바꾸는 것이 **JIT(just-in-time) 컴파일**이에요.

> [!quote]- 실제 출력 전체: 묶음마다 걸린 시간과 변환 기록
> ```text title="labs/08/Jit.out"
> [기본]
>      1번째 묶음  한 번에   53.1 ns
>     10번째 묶음  한 번에   16.0 ns
>    100번째 묶음  한 번에    3.0 ns
>    300번째 묶음  한 번에    2.9 ns
>   1000번째 묶음  한 번에    1.2 ns
> [-Xint: 해석만]
>      1번째 묶음  한 번에   18.5 ns
>     10번째 묶음  한 번에   24.1 ns
>    100번째 묶음  한 번에   21.6 ns
>    300번째 묶음  한 번에   24.2 ns
>   1000번째 묶음  한 번에   28.7 ns
> [-XX:+PrintCompilation에서 check가 나온 줄]
> 28    8       3       Jit::check (21 bytes)
> 55   92       4       Jit::check (21 bytes)
>     1056    8       3       Jit::check (21 bytes)   made not entrant: not used
> ```

**처음부터 다 바꾸지 않는 이유가 있어요.** 바꾸는 데도 시간이 들고, 대부분의 코드는 몇 번 안 쓰여요. 그리고 실행하면서 봐야 아는 것이 있어요. "여기서는 늘 `SmsNotifier`만 온다"를 알면 가상 호출을 없애고 그 자리에 내용을 붙여 넣을 수 있어요(인라이닝). 이 가정이 깨져 해석으로 되돌아가는 것을 역최적화라고 해요.

**예열 전에 트래픽을 다 보내면 첫 몇 분의 지연이 튀어요.** 트래픽을 조금씩 늘리거나, 받기 전에 대표 요청을 미리 돌려요.

**`main`에서 한 번 재고 비교하는 것은 거의 언제나 틀린 측정이에요.** JMH라는 도구가 이 문제를 대신 다뤄 줘요.

<a id="^p08-s06-2"></a>

### 6.2 GC는 멈춤, 처리량, 메모리를 맞바꿔요 ^p08-s06-2

![가장 긴 멈춤이 Serial 407ms, G1 165ms, ZGC 0.4ms이고 그동안 만든 객체는 3,646만, 5,430만, 3,757만 개인 비교](assets/cs08_세_GC의_멈춤과_양.svg)

객체를 옮기는 동안 프로그램이 그 객체를 만지면 안 돼요. 그래서 GC는 어느 순간 **모든 애플리케이션 스레드를 멈춰요.** 이것을 stop-the-world라고 해요. 멈추는 동안 들어온 요청은 모두 그만큼 늦어져요. [17번 3.2 평균과 백분위](17-performance.md#^p17-s03-2)의 p99가 튀는 흔한 이유예요.

**세대별 수집**은 "대부분의 객체는 금방 죽는다"는 관찰에 기대요. 새 객체를 작은 구역(young)에 모아 자주, 빨리 치우고, 오래 살아남은 것만 큰 구역(old)으로 옮겨 가끔 치워요. 요청 하나를 처리하며 만든 객체는 응답과 함께 죽으니 서버에 잘 맞아요.

> [!quote]- 실제 출력 전체: 살아 있는 배열 200만 개를 두고 세 GC를 돌린 기록
> ```text title="labs/08/gc.out"
> Serial  멈춤   13번, 합계   3436 ms, 가장 긴 멈춤  406.90 ms
>         만든 객체 3,646만 개, 1,000개를 만드는 가장 긴 시간 407.3 ms
> G1      멈춤   45번, 합계   1424 ms, 가장 긴 멈춤  165.28 ms
>         만든 객체 5,430만 개, 1,000개를 만드는 가장 긴 시간 165.8 ms
> Z       멈춤   39번, 합계      6 ms, 가장 긴 멈춤    0.41 ms
>         만든 객체 3,757만 개, 1,000개를 만드는 가장 긴 시간 3.9 ms
> ```

| GC | 전략 |
|---|---|
| Serial | 멈추고 스레드 하나로 |
| G1 | 힙을 조각내어 목표 시간 안에 일부씩 |
| ZGC | 거의 모든 일을 실행 중에 함께 |

![ZGC에서 전체를 멈춘 가장 긴 시간 0.41ms와, 자리를 기다린 main 스레드의 138.4ms를 견준 막대](assets/cs08_자리를_기다린_스레드.svg)

> [!quote]- 실제 기록: 같은 명령을 다시 돌렸을 때 나온 Allocation Stall
> ```text title="labs/08/gc_stall.out"
> [3.617s]Allocation Stall (main) 103.278ms
> [4.246s]Allocation Stall (main) 30.707ms
> [5.672s]Allocation Stall (main) 138.409ms
> ```

**"멈춤 시간"만 보고 있으면 이 지연이 안 보여요.** 치우는 속도보다 만드는 속도가 빨라서 빈자리가 없었던 거예요. ZGC는 힙에 여유를 더 줘야 해요.

![JDK 25는 CPU 하나나 메모리 1GB면 Serial, CPU 2개와 2GB면 G1을 고르고, JDK 27은 모두 G1을 고르는 표](assets/cs08_컨테이너마다_다른_GC.svg)

> [!quote]- 실제 출력 전체: 컨테이너와 JDK에 따른 기본 GC와 최대 힙
> ```text title="labs/08/default_gc.out"
> JDK 25  --cpus=1 --memory=1g  →  UseSerialGC 최대 힙 256 MB
> JDK 25  --cpus=2 --memory=1g  →  UseSerialGC 최대 힙 256 MB
> JDK 25  --cpus=2 --memory=2g  →  UseG1GC     최대 힙 512 MB
> JDK 27  --cpus=1 --memory=1g  →  UseG1GC     최대 힙 256 MB
> JDK 27  --cpus=2 --memory=1g  →  UseG1GC     최대 힙 256 MB
> JDK 27  --cpus=2 --memory=2g  →  UseG1GC     최대 힙 512 MB
> ```

JDK 25는 CPU가 하나이거나 메모리가 1,792MB보다 작으면 Serial을 골라요. 그래서 운영 서버에는 GC와 힙 크기를 **명시적으로 적고**, 시작 로그의 `Using ...`으로 확인해요. 최대 힙도 메모리의 4분의 1이 기본이라 대부분의 컨테이너에는 너무 작아요.

<a id="^p08-s06-3"></a>

### 6.3 정규식의 원리는 되돌아가지 않는 기계예요 ^p08-s06-3

![시작에서 대문자를 읽으면 글자 상태, 숫자를 읽으면 합격 상태로 가고 숫자가 더 와도 머물며, 그 밖의 글자는 실패로 가는 기계](assets/cs08_자전거_번호_기계.svg)

어휘 분석기가 토큰을 알아보는 원리예요. 자전거 번호 규칙인 "대문자 하나 뒤에 숫자 하나 이상"을 **상태와 이동**으로 그린 거예요.

**유한 오토마타(finite automaton)는** 상태가 정해진 개수뿐이고, 글자를 하나 읽을 때마다 다음 상태로 옮겨 가는 기계예요. 끝났을 때 합격 상태에 있으면 받아들여요.

**코드: 상태와 이동을 표 하나로**

```java title="labs/08/Automaton.java#dfa"
//                          대문자 숫자 그 밖
static final int[][] NEXT = {{1,   3,   3},      // 0 시작
                             {3,   2,   3},      // 1 글자 하나를 봄
                             {3,   2,   3},      // 2 숫자까지 봄 (여기서 끝나면 합격)
                             {3,   3,   3}};     // 3 실패. 다시 못 나와요

static boolean isBikeId(String s) {
    int state = 0;
    for (int i = 0; i < s.length(); i++) {
        char c = s.charAt(i);
        state = NEXT[state][c >= 'A' && c <= 'Z' ? 0 : c >= '0' && c <= '9' ? 1 : 2];
    }
    return state == 2;
}
```

**글자마다 한 번씩만 봐요.** 길이가 n이면 n번이고, 되돌아가지 않아요.

이런 기계로 알아볼 수 있는 글자들의 모임을 **정규 언어(regular language)라고** 하고, 정규식은 그것을 짧게 적는 방법이에요. 정규식으로 적을 수 있는 것과 유한 오토마타로 알아볼 수 있는 것은 정확히 같아요.

**이 기계는 세지 못해요.** 괄호가 몇 겹이든 짝이 맞는지 확인하려면 연 개수를 기억해야 하는데, 상태가 유한하니 어느 깊이부터는 구분을 못 해요. 그래서 어휘 분석은 오토마타로, 괄호가 겹치는 **구문 분석은 스택(재귀)으로** 해요. HTML이나 JSON을 정규식 하나로 읽으면 안 되는 이유예요.

![정규식 (.*a){12}는 a가 20개, 24개, 26개일 때 53, 201, 706ms로 늘고, (a+)+는 26개에서도 4.5ms인 막대](assets/cs08_되돌아가는_정규식.svg)

**많은 언어의 정규식 도구는 안 맞으면 되돌아가서 다른 방법을 다시 해 봐요.** 이름만 정규식이지 "앞에 나온 것과 같은 것(`\1`)"처럼 정규 언어를 넘는 기능도 지원하기 때문이에요.

> [!quote]- 실제 출력 전체: 자전거 번호 판정과 정규식 세 개의 시간
> ```text title="labs/08/Automaton.out"
>   "B17"  true
>   "B"    false
>   "17B"  false
>   "B17x" false
>   ""     false
>   a를 n개 쓰고 끝에 !를 붙여 일부러 실패시켜요
>   n=20   a+    0.8 ms   (a+)+    0.2 ms   (.*a){12}   53.3 ms
>   n=24   a+    0.1 ms   (a+)+    1.0 ms   (.*a){12}  201.4 ms
>   n=26   a+    0.1 ms   (a+)+    4.5 ms   (.*a){12}  705.6 ms
> ```

사용자가 보낸 글자에 이런 식을 쓰면 요청 하나로 CPU를 오래 붙잡을 수 있어요. 이것을 정규식 서비스 거부(ReDoS)라고 해요. 입력 길이를 먼저 제한하고, 겹쳐 반복하는 식을 피하세요.

**유명한 예가 안전하다고 모든 식이 안전하지는 않아요.** `(a+)+`는 여러 글에서 위험한 예로 들지만 JDK 25에서는 빨랐어요. JDK의 [소스](https://github.com/openjdk/jdk25u/blob/master/src/java.base/share/classes/java/util/regex/Pattern.java)를 보면 이런 반복에서 되돌아가기가 폭발하지 않게 막는 최적화가 있고, `\1`처럼 앞의 묶음을 다시 가리키는 식에서는 그 최적화를 꺼요.

<a id="^p08-s07"></a>

## 07 대안과 트레이드오프: 어떤 언어와 실행기를 고를까 ^p08-s07

| 고를 것 | 이럴 때 | 포기하는 것 |
|---|---|---|
| Java/Kotlin + JVM | 오래 도는 서버, 큰 팀, 많은 라이브러리 | 시작 시간, 메모리 |
| Java + GraalVM Native Image(미리 컴파일) | 자주 껐다 켜는 작은 작업 | 실행 중 최적화, 일부 리플렉션, 긴 빌드 |
| Go | 빠른 시작, 작은 배포물, 단순한 언어 | 세밀한 타입 표현 |
| Rust | 멈춤이 없어야 하고 메모리가 빠듯할 때 | 배우는 시간, 개발 속도 |
| Python | 분석, 자동화, 빠르게 시도하기 | CPU를 많이 쓰는 계산의 속도 |

![승인 요청 80ms 가운데 대부분은 DB를 기다리는 시간이고 계산은 2ms 남짓인 막대](assets/cs08_계산은_아주_조금.svg)

**대여 승인 서버라면** 언어는 **팀이 잘 다루는 것과 운영 도구**로 고르고, 정말 계산이 병목인 부분만 따로 떼어 내세요.

**정적 타입과 동적 타입의 선택**도 정답이 없어요. 여럿이 오래 고칠 코드에는 정적 타입이 실수를 일찍 알려 주고, 잠깐 쓸 분석 스크립트에는 동적 타입이 빨라요.

<a id="^p08-s08"></a>

## 08 코드와 실습: 직접 읽어 보는 JVM ^p08-s08

**준비.** JDK 25가 필요해요. 실습 5와 6의 일부는 Docker와 Python 3을 써요. `labs/08` 폴더에서 실행해요.

### 실습 1. 작은 언어를 만들어 글자가 결과가 되는 과정을 봐요

```bash
java Mini.java
```

결과는 [글자와 나무](#^p08-s03-2)에 있어요. **바꿔 보기.** `-`를 더해 보세요. 고칠 곳이 셋이에요. 기호 목록, 합의 규칙, 명령. `7 - 2 - 3`이 2가 나오는지(왼쪽부터) 꼭 확인하세요. 꺼내는 순서를 거꾸로 하면 답이 달라져요.

### 실습 2. 참조를 넘긴 뒤 바이트코드로 확인해요 (완료 과제)

```bash
javac -d out Passing.java && java -cp out Passing
javap -c -p -cp out Passing
```

명령마다 [스택에 든 값의 표](#^p08-s05-1)를 가린 채, `reassign`의 명령을 한 줄씩 실행하며 스택과 0번 칸을 그려 보세요. **바꿔 보기.** `b.version = b.version + 1`을 `b.version++`로 바꾸면 명령이 어떻게 달라질까요? `dup`이 나오지만, 읽고 더하고 쓰는 세 단계는 그대로예요.

### 실습 3. 초기화, 예외, 클로저를 차례로 실행해요

`java Init.java`, `java Unwind.java`, `java Closure.java`, `python3 closure.py`를 실행해요. 결과는 [클래스 초기화](#^p08-s04-3), [예외](#^p08-s04-1), [클로저](#^p08-s03-5)에 있어요.

### 실습 4. 닿지 않으면 치워지는지 확인해요

`java Reach.java`의 결과는 [GC](#^p08-s05-3)에 있어요. **이 실습의 한계.** `System.gc()`는 부탁이라 다른 JVM이나 설정에서는 지역 변수를 비워도 `false`로 나올 수 있어요. 그래도 규칙이 틀린 것은 아니에요. **치워도 된다**는 것이지 치웠다는 것이 아니니까요.

### 실습 5. 쓸수록 빨라지는지, 얼마나 멈추는지 재요

```bash
java Jit.java                 # 소스로 바로 실행하면 컴파일러가 먼저 도니 숫자가 조금 달라요
java -Xint Jit.java
bash gc.sh                    # 20초쯤 걸려요
bash default_gc.sh            # Docker 필요
```

**바꿔 보기.** `gc.sh`의 힙을 512MB에서 2GB로 늘리면 ZGC의 `Allocation Stall`이 사라지는지, G1의 멈춤 횟수가 주는지 보세요.

### 실습 6. 누수를 만들고 고쳐요

`bash leak.sh`의 결과는 [장애와 해결](#^p08-s10)에 있어요. 힙을 64MB로 제한한 프로그램 안에서만 일어나는 일이라 컴퓨터에는 해가 없어요.

<a id="^p08-s09"></a>

## 09 실무 적용 ^p08-s09

- **힙과 GC를 명시해요.** `-XX:MaxRAMPercentage`로 컨테이너 메모리의 몇 %를 힙으로 쓸지 정하고, 남는 몫을 스택과 메타스페이스에 남겨요. 70% 안팎에서 시작해 실제 사용량을 보고 조정하는 팀이 많아요. 정답이 아니라 출발점이에요.
- **GC 로그를 늘 켜요.** `-Xlog:gc*:file=gc.log:time:filecount=5,filesize=10m`은 부담이 작고, 사고가 난 뒤에는 되돌아가 켤 수 없어요.
- **`-XX:+HeapDumpOnOutOfMemoryError`를 켜요.** 힙 덤프에는 회원 정보와 토큰이 그대로 들어 있어요. 저장 위치의 권한을 막고 지우는 절차를 정해요.
- **버전을 올릴 때 "선택"이 바뀌었는지 확인해요.** 기본 GC, 기본 문자 집합처럼 명세가 약속하지 않은 것들이에요.

**구조를 바꿔야 하는 신호.** 힙을 두 배로 늘렸는데 멈춤이 길어지기만 한다면, 살아 있는 데이터 자체가 많은 거예요. GC를 바꾸는 것보다 **메모리에 그만큼 들고 있을 이유가 있는지**를 먼저 물어요.

<a id="^p08-s10"></a>

## 10 장애와 해결: 이틀에 한 번 서버가 느려지다 죽어요 ^p08-s10

**증상.** 배포한 지 이틀쯤 되면 응답이 점점 느려지고, 몇 시간 뒤 `OutOfMemoryError`로 죽어요. 다시 켜면 멀쩡해요. 요청량은 그대로예요.

| 원인 후보 | 그렇다면 보여야 할 것 | 구분하는 관측값 |
|---|---|---|
| **누수.** 안 쓰는 객체가 계속 닿음 | **GC 직후** 사용량의 바닥이 계속 올라가요 | GC 로그의 `->` 뒤 숫자 |
| **원래 작은 힙** | 바닥은 평평한데 천장에 가까워요. 켠 지 얼마 안 돼도 느려요 | 같은 로그, 시작 직후의 상태 |
| **늘어난 트래픽** | 요청량이 늘어야 해요 | 요청량 그대로. **제거** |
| **늘어나는 힙 밖의 메모리** | 프로세스는 크는데 힙은 평평해요. 오류 없이 사라져요 | `OutOfMemoryError: Java heap space`가 떴으니 **제거** |

**핵심은 GC 직후를 보는 거예요.** 평소의 톱니 모양은 정상이에요. 골짜기의 높이를 이어 봐야 해요. 멱등 결과를 정적 맵에 쌓기만 하는 코드로 작게 재현했어요.

![GC 직후 사용량이 쌓기만 하면 28MB에서 63MB까지 올라 한도 64MB에 닿고, 2,000개만 남기면 3MB에 머무는 꺾은선](assets/cs08_올라가는_바닥.svg)

> [!quote]- 코드와 실제 출력 전체: GC 직후 사용량과 객체 순위
> ```java title="labs/08/Leak.java"
> import java.util.*;
>
> /** 멱등 결과를 메모리에 쌓아요. 인자로 limit을 주면 그만큼만 남기고 오래된 것부터 버려요. */
> public class Leak {
>     record Result(String approvalId, byte[] body) {}
>     static Map<String, Result> results;
>
>     public static void main(String[] args) throws Exception {
>         int limit = args.length > 0 ? Integer.parseInt(args[0]) : Integer.MAX_VALUE;
>         results = new LinkedHashMap<>() {
>             protected boolean removeEldestEntry(Map.Entry<String, Result> e) { return size() > limit; }
>         };
>         for (int i = 0; i < 100_000; i++) {
>             results.put("U1:k" + i, new Result("R" + i, new byte[1_000]));
>             if (i % 20 == 0) Thread.sleep(1);                      // 요청이 조금씩 들어오는 흉내
>         }
>         System.out.println("  끝까지 처리함");
>     }
> }
> ```
>
> ```text title="labs/08/leak.out"
> [그냥 쌓기]
>   GC 직후 사용량(MB): 28 46 46 55 56 60 62 63 63 63
>   Full GC 9번
> Exception: java.lang.OutOfMemoryError thrown from the UncaughtExceptionHandler in thread "main"
> [2,000개만 남기기]
>   GC 직후 사용량(MB): 3 3 3
>   Full GC 0번
>   끝까지 처리함
> [2.5초 뒤, 그냥 쌓는 쪽의 객체 순위]
> -------------------------------------------------------
>    1:        144857       48937280  [B (java.base@25.0.5.1)
>    2:         99418        2386032  java.lang.String (java.base@25.0.5.1)
>    3:         45361        1814440  java.util.LinkedHashMap$Entry (java.base@25.0.5.1)
>    4:         45361        1088664  Leak$Result
>    5:           255         285808  [Ljava.util.HashMap$Node; (java.base@25.0.5.1)
> ```

**죽기 전에 느려진 것은** 거둘 것이 없는데 계속 치우느라 시간을 다 썼기 때문이에요. Full GC를 아홉 번 하고도 자리를 못 만들었어요.

**객체 순위에서는 우리 클래스 이름을 찾아요.** `byte[]`가 1등인 것은 거의 언제나 그래서 단서가 못 돼요. 우리 클래스(`Leak$Result`)과 그것을 붙잡은 `LinkedHashMap$Entry`의 수가 똑같이 45,361개인 것이 단서예요. 맵에 넣고 안 뺐다는 뜻이에요.

**긴급 완화.** 인스턴스를 하나씩 다시 켜요. 그 전에 `jcmd <pid> GC.class_histogram`이나 힙 덤프로 **증거를 남겨요.** 다시 켜면 증거도 사라져요.

**근본 해결.** 2,000개만 남기면 바닥은 평평해져요. 그런데 **멱등 결과는 이렇게 버리면 안 돼요.** 밀려난 키로 다시 오면 새 승인을 시도하게 돼요. 원본은 DB에 두고([07번 4.5 스키마와 승인 SQL](07-databases.md#^p07-s04-5)) 메모리에는 없어도 되는 것만 둬야 해요. 여기서 누수를 고치는 올바른 답은 "크기를 제한한다"가 아니라 "이 데이터를 메모리에 두지 않는다"예요.

**재검증.** 이틀을 기다리지 말고, 작은 힙으로 며칠 치 요청을 몰아서 보낸 뒤 GC 직후 사용량이 평평한지 확인해요. 응답 유실(T2)처럼 같은 키로 다시 보내는 시험이 재시작 뒤에도 통과하는지도 확인해요.

<a id="^p08-s11"></a>

## 11 다른 CS 분야와의 연결 ^p08-s11

- **[04번 3.4 스택·큐·덱](04-data-structures.md#^p04-s03-4)과 [05번 4.4 BFS·DFS·위상 정렬](05-algorithms.md#^p05-s04-4)**: 구문 분석과 호출은 스택이고, GC는 그래프 탐색이에요.
- **[03번 운영체제](03-operating-systems.md#^p03-s04-3)**: JVM의 힙은 운영체제가 준 가상 메모리 위의 구역이에요.
- **[09번 설계](09-design.md#^p09-s03-2)**: 동적 디스패치가 있어서 인터페이스로 구현을 갈아 끼울 수 있어요.
- **[11번 동시성](11-concurrency.md#^p11-s03-2)**: `version + 1`이 여러 명령인 것과 JIT의 재배치가 경쟁 상태의 재료예요.
- **[17번 성능](17-performance.md#^p17-s03-2)**: GC 멈춤과 예열이 지연 분포의 꼬리를 만들어요.

"B17이 확보됐다"를 두 층에서 보면, 업무의 눈으로는 **대여가 승인됐다**이고, JVM의 눈으로는 **`putfield`가 힙에 있는 `version` 4바이트를 고쳤다**예요. 이 객체의 값이 바뀐 것만으로는 DB도, 다른 인스턴스도 몰라요. 메모리의 객체는 **원본이 아니라 사본**이에요.

<a id="^p08-s12"></a>

## 12 흔한 오해 ^p08-s12

**"Java는 객체를 참조로 넘겨요(call by reference)."**

- 그럴듯한 이유: 메서드 안에서 객체를 바꾸면 밖에서도 보여서요.
- 반례: `reassign(b17)` 뒤에도 `b17`은 그대로였어요.
- 정확한 표현: "언제나 값으로 넘겨요. 객체의 경우 그 값이 참조예요."

**"Java는 GC가 있어서 메모리 누수가 없어요."**

- 그럴듯한 이유: `free`를 안 해도 되니까요.
- 반례: 정적 맵에 쌓기만 한 코드가 메모리를 다 썼어요([장애와 해결](#^p08-s10)).
- 정확한 표현: "닿을 수 없는 것만 치워요. 안 쓰지만 닿는 것은 남아요."

**"`System.gc()`를 부르면 메모리가 바로 정리돼요."**

- 그럴듯한 이유: 이름이 명령처럼 생겼고 실습에서도 되는 것 같아서요.
- 반례: 명세는 부탁이라고만 해요. 끄는 설정(`-XX:+DisableExplicitGC`)도 있어요.
- 정확한 표현: "JVM에게 권하는 거예요. 코드의 정확함이 여기에 기대면 안 돼요."

**"Java는 인터프리터 언어라 느려요."**

- 그럴듯한 이유: 바이트코드를 해석한다고 배워서요.
- 반례: 실습 5에서 자주 쓰는 코드는 기계어가 되어 수십 배 빨라졌어요.
- 정확한 표현: "처음에는 해석하고 자주 쓰는 부분은 기계어로 바꿔요. 그래서 처음이 느려요."

**"`NoClassDefFoundError`는 jar가 빠졌다는 뜻이에요."**

- 그럴듯한 이유: 이름 그대로 클래스가 없다는 것 같아서요.
- 반례: 초기화에 실패하는 클래스를 두 번째로 쓰니 이 오류가 났어요([클래스 로딩과 초기화](#^p08-s04-3)). 클래스는 있었어요.
- 정확한 표현: "빠졌거나, **앞서 초기화에 실패했거나**예요. 로그의 첫 `ExceptionInInitializerError`를 찾아요."

<a id="^p08-s13"></a>

## 13 면접과 꼬리 질문 ^p08-s13

### Q08-01 객체를 넘기면 원본이 바뀌나요 (개념형)

Java는 객체를 참조로 넘긴다고 들었어요. 그러면 메서드 안에서 매개변수에 새 객체를 대입하면 부른 쪽의 변수도 바뀌나요?

> [!success]- 30초 답변
> 바뀌지 않습니다. Java는 언제나 값을 복사해서 넘깁니다. 객체를 넘길 때 복사되는 값이 참조일 뿐입니다. 그래서 복사된 참조를 따라가 객체의 필드를 바꾸면 부른 쪽에서도 보이지만, 매개변수에 새 객체를 대입하는 것은 자기 지역 변수를 바꾸는 것이라 부른 쪽에는 영향이 없습니다.

이어서 물을 만한 질문이에요.

- `String`을 넘겨 이어 붙이면 왜 밖에서 안 바뀌나요?
- `record`를 쓰면 안전한가요?
- 정말 참조로 넘기는 언어는요?

심화 설명과 채점 기준은 [문제집의 Q08-01](../INTERVIEW.md#^q08-01)에 있어요.

### Q08-02 예외가 지나간 길을 따라가기 (추적형)

아래 코드에서 자전거 갱신이 실패하면 화면에 무엇이 어떤 순서로 찍히고, DB에는 무엇이 남나요? `Tx`의 `close()`는 커밋하지 않았으면 롤백해요.

```java
void approve() {
    try (Tx tx = begin()) {                 // 열 때 "시작", 닫을 때 "롤백" 또는 아무것도 안 찍음
        saveApproval();                     // "승인 저장"
        try { updateBike(); }               // 여기서 예외. "자전거 갱신"은 안 찍힘
        catch (RuntimeException e) { log("실패: " + e.getMessage()); }
        tx.commit();                        // "커밋"
    } finally { log("끝"); }
}
```

> [!success]- 30초 답변
> 시작, 승인 저장, 실패, 커밋, 끝 순서로 찍힙니다. 안쪽 `catch`가 예외를 삼켰기 때문에 바깥은 성공한 것처럼 커밋까지 갑니다. DB에는 자전거는 AVAILABLE인데 승인만 있는 어긋난 상태가 남습니다. 안쪽 `catch`를 없애거나 로그 뒤에 다시 던지면, 커밋을 건너뛰고 닫힐 때 롤백되어 아무것도 남지 않습니다.

이어서 물을 만한 질문이에요.

- 다시 던지면 순서는요?
- `finally`에서 `return`하면요?
- Spring의 `@Transactional`에서도 같나요?

심화 설명과 채점 기준은 [문제집의 Q08-02](../INTERVIEW.md#^q08-02)에 있어요.

### Q08-03 배포 직후 몇 분만 느려요 (장애·설계형)

대여 서버를 배포할 때마다 처음 3분 정도 p99가 80ms에서 1초로 튀고 저절로 좋아져요. 무엇을 의심하고 어떻게 구분하겠어요? 배포를 어떻게 바꾸겠어요?

> [!success]- 30초 답변
> 새 JVM의 예열을 먼저 의심합니다. 처음에는 클래스를 불러오고 바이트코드를 해석하다가 자주 쓰는 코드부터 기계어로 바꾸기 때문입니다. 다만 커넥션 풀을 새로 채우는 것, 빈 캐시, 작은 힙에서의 잦은 GC도 같은 모양이라 GC 로그, 풀의 대기 시간, 캐시 적중률, CPU를 함께 보겠습니다. 배포는 대표 요청으로 미리 데운 뒤 준비됨을 알리고, 트래픽을 조금씩 늘리도록 바꾸겠습니다.

이어서 물을 만한 질문이에요.

- 예열 요청으로 대여 승인을 보내도 되나요?
- 아예 미리 컴파일하면요?
- 세 대를 한꺼번에 바꾸면요?

심화 설명과 채점 기준은 [문제집의 Q08-03](../INTERVIEW.md#^q08-03)에 있어요.

<a id="^p08-s14"></a>

## 14 복습 문제와 해설 ^p08-s14

답을 먼저 적어 본 뒤에 풀이를 펼쳐요.

**1. 개념 설명.** "언어의 약속"과 "실행기의 선택"을 GC로 예를 들어 나눠 보세요. 선택에 기대면 어떤 일이 생기나요?

> [!success]- 풀이
> 약속은 "닿을 수 있는 객체는 치우지 않는다", "메모리를 자동으로 거둔다"예요. 언제 거두는지, 어떤 방법인지, 얼마나 멈추는지는 선택이에요. 선택에 기댄 예로 "객체가 사라질 때 연결이 닫히겠지"가 있어요. 개발 노트북의 작은 힙에서는 GC가 자주 돌아 문제가 안 보이다가, 힙이 큰 운영 서버에서 연결이 바닥나요. 작은 컨테이너의 기본 GC가 달라지는 것도 같은 종류예요.

**2. 결과 예측.** 아래 코드의 출력은 무엇인가요? 줄마다 이유를 말하세요.

```java
static void swap(Bike a, Bike b) { Bike t = a; a = b; b = t; a.version = 1; }
Bike x = new Bike(); x.version = 7;
Bike y = new Bike(); y.version = 9;
swap(x, y);
System.out.println(x.version + " " + y.version);
```

> [!success]- 풀이
> `7 1`이에요. `swap` 안에서 a와 b는 참조의 복사본이라 서로 바꿔도 x와 y는 그대로예요. 바꾼 뒤의 a는 y가 가리키는 객체를 가리켜요. 그래서 `a.version = 1`은 **y의 객체**를 바꿔요. "바뀌지 않는다"와 "바뀐다"가 한 메서드에 같이 있는 문제예요.

**3. 바이트코드.** `iload_0`, `iconst_2`, `imul`, `iconst_3`, `iadd`, `ireturn`은 어떤 식을 계산하나요? 0번 변수가 5일 때 스택을 단계마다 적으세요.

> [!success]- 풀이
> `n * 2 + 3`이에요. 스택은 `5` → `2 5` → `10` → `3 10` → `13` → 반환이에요. 곱셈이 먼저 나온 것은 나무에서 곱셈이 아래에 있기 때문이에요.

**4. 진단.** 컨테이너가 이유 없이 자꾸 다시 켜져요. 애플리케이션 로그는 중간에 뚝 끊기고 `OutOfMemoryError`는 없어요. 컨테이너 한도는 1GB, `-Xmx`도 1GB예요. 무엇을 의심하고 어떻게 확인하며 어떻게 고칠까요?

> [!success]- 풀이
> 힙만 1GB인데 한도도 1GB라서, 힙이 차오르면 스택과 메타스페이스 같은 나머지가 한도를 넘겨 **커널이 프로세스를 죽인 것**을 의심해요. JVM은 자기 힙이 아직 남았으니 `OutOfMemoryError`를 던질 기회가 없어요. `docker inspect`의 `OOMKilled`나 종료 코드 137, Kubernetes라면 `kubectl describe pod`의 `Last State`로 확인해요. `-Xmx`를 줄이거나(예: 700MB) 한도를 늘려 여유를 남겨요. 137은 `SIGKILL`을 받았다는 뜻일 뿐이라, 누가 보냈는지는 `OOMKilled`로 확인해야 해요.

<a id="^p08-s15"></a>

## 15 핵심 요약과 근거 ^p08-s15

**내 말로 설명할 수 있어야 할 문장**

- 언어는 규칙이고 실행기는 그 규칙을 지키는 프로그램이에요.
- 글자는 토큰, 나무, 바이트코드로 바뀌고 단계마다 잡는 오류가 달라요.
- Java는 언제나 값을 복사해서 넘기고, 객체의 경우 그 값이 참조예요.
- 한 줄의 `version + 1`은 읽기, 더하기, 쓰기로 나뉘어요.
- 클래스는 처음 쓸 때 한 번 초기화되고, 실패하면 다음부터는 다른 이름의 오류가 나요.
- GC는 살아 있는 것을 찾고 나머지를 거둬요. 안 쓰지만 닿는 것은 못 치워요.
- 누수는 GC 직후 사용량의 바닥이 올라가는 것으로 알아봐요.
- 짧은 멈춤에는 처리량이나 메모리라는 값이 따라와요.

**확인한 자료** (모두 2026-12-23에 확인)

| 자료 | 뒷받침하는 내용 |
|---|---|
| [JVM 명세 SE 25, 2장](https://docs.oracle.com/javase/specs/jvms/se25/html/jvms-2.html) | 실행 영역의 구분, 프레임, GC 방식을 정하지 않는다는 것, 두 오류의 조건 |
| [Java 언어 명세 SE 25, 12장](https://docs.oracle.com/javase/specs/jls/se25/html/jls-12.html) | 초기화를 일으키는 조건, 초기화의 잠금, 닿을 수 있는 객체의 정의 |
| [Java 언어 명세 SE 25, 4장](https://docs.oracle.com/javase/specs/jls/se25/html/jls-4.html) | 참조의 뜻, 정적 타입 |
| [Java 튜토리얼, 인자 넘기기](https://docs.oracle.com/javase/tutorial/java/javaOO/arguments.html) | 참조 타입도 값으로 넘긴다는 설명 |
| [GC 튜닝 가이드 25, 기본 선택](https://docs.oracle.com/en/java/javase/25/gctuning/ergonomics.html) | 서버급 컴퓨터의 기준(CPU 2개, 1,792MB)과 기본 힙 크기 |
| [GC 튜닝 가이드 25, G1](https://docs.oracle.com/en/java/javase/25/gctuning/garbage-first-g1-garbage-collector1.html) | 세대와 구역, 목표 멈춤 시간이 보장이 아니라는 것 |
| [Python 데이터 모델](https://docs.python.org/3/reference/datamodel.html) | CPython의 참조 세기와 순환 수집 |

**직접 확인한 것.** 이 파트의 출력은 모두 JDK 25.0.5, GCC 14, Python 3에서 실행했어요. JDK 27의 기본 GC는 공식 이미지(27.0.1.1)를 실행해 확인했어요. **확인하지 않은 것.** 시간과 멈춤은 CPU 4개짜리 가상 머신에서 잰 값이라 배율과 순서만 참고하세요. GraalVM, Go, Rust는 실행하지 않았어요.

**다음 파트로 이어지는 질문.** 코드가 어떻게 실행되는지는 알았어요. 그런데 알림이 문자에서 카카오톡으로 바뀌고 요금 정책이 지역마다 달라지면, 어디까지 고쳐야 할까요? [09번 객체지향 및 설계](09-design.md#^p09-s01)로 이어져요.

**이동** [← 07 데이터베이스](07-databases.md) · [로드맵](../README.md) · [용어 사전](../GLOSSARY.md) · [면접 문제집](../INTERVIEW.md) · [09 객체지향 및 설계 →](09-design.md)
