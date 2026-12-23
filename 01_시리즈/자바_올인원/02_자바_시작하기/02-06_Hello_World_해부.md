---
id: "02-06"
title: Hello World 해부
part: "[[02-00_자바_시작하기_지도]]"
level: 1
since: ""
checked_jdk: 25
status: review
prereq: ["[[02-05_설치와_여러_버전_관리]]"]
aliases: [Hello World, main 메서드, public static void main, "String[] args", 명령줄 인자, System.out.println, 간결한 소스 파일, compact source file, 인스턴스 main, instance main method, void main, IO.println, 암묵적 클래스]
tags: [java/start, level/1]
---

# 02-06. Hello World 해부 — `public static void main`의 단어 하나하나

> [!abstract] 🧭 이 노트의 자리
> **앞에서** JDK를 설치하고 `java -version`으로 확인했어요([[02-05_설치와_여러_버전_관리|02-05]]).
> **이 노트**에서는 모든 자바 공부의 첫 코드인 Hello World를 **단어 단위로** 뜯어봐요. 그리고 자바 25에서 정식이 된 **간결한 소스 파일**(`void main()`만 쓰는 방식)이 무엇을 바꿨는지 봐요.
> **다음**에는 이 코드를 `javac`로 컴파일하고 `java`로 실행하는 과정을 자세히 봐요: [[02-07_javac와_java|02-07 javac와 java]]
>
> **본편** 약 15분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌱 Lv1 · 버전 ☕25+ (간결한 소스 파일)

## 1. 한 문장으로, 그리고 비유

> **자바 프로그램은 `main`이라는 약속된 이름의 메서드에서 시작해요. 전통적인 형태는 `public static void main(String[] args)`이고, 자바 25부터는 클래스 선언 없이 `void main()`만 써도 돼요.**

> [!tip] 🏭 자바 공장 비유 — 공장의 정문
> 공장(JVM)이 지시서를 받으면 맨 먼저 **"정문(main)이라고 적힌 페이지"** 를 찾아 거기서부터 일을 시작해요. 예전 규칙은 아주 엄격했어요. 정문은 **누구나 들어올 수 있게 열려 있고(`public`)**, **아직 직원이 한 명도 배치되지 않은 상태에서도 열 수 있어야 하고(`static`)**, **일이 끝나도 결과물을 돌려주지 않으며(`void`)**, **방문객이 들고 온 쪽지 묶음(`String[] args`)을 받아야** 했어요.
> 자바 25부터는 규칙이 느슨해져서 "정문" 표시만 있으면 돼요(`void main()`).
>
> **비유가 깨지는 지점**: 규칙이 느슨해졌다고 정문 찾는 순서가 없어진 건 아니에요. 정문이 여러 개면 정해진 **우선순위**대로 하나만 골라요(🔎 더 깊이).

## 2. 왜 필요할까 — 첫 줄부터 모르는 단어가 다섯 개

자바를 처음 배우면 이 코드를 "일단 외우세요"라는 말과 함께 만나요.

```java
public class Hello {
    public static void main(String[] args) {
        System.out.println("Hello, World!");
    }
}
```

출력 한 줄을 위해 `public`, `class`, `static`, `void`, `String[]`, `System.out`까지 모르는 단어가 잔뜩이에요. 그냥 외우면 나중에 "왜 `static` 메서드에서 필드를 못 쓰지?", "파일 이름은 왜 `Hello.java`여야 하지?" 같은 데서 막혀요. 단어마다 이유가 있으니, 지금 한 번 제대로 뜯어 두면 앞으로 계속 써먹어요. 그리고 자바 25는 처음 배우는 사람을 위해 이 의식을 크게 줄였어요(5장).

## 3. 단어 하나하나 뜯어보기

```java
public class Hello {                               // ①②
    public static void main(String[] args) {       // ③④⑤⑥⑦
        System.out.println("Hello, World!");       // ⑧
    }
}
```

| | 단어 | 뜻 | 자세히 |
|---|---|---|---|
| ① | `class Hello` | 자바 코드는 **클래스** 안에 들어가요. `Hello`는 클래스 이름이에요 | [[04-02_클래스와_객체\|04-02 클래스와 객체]] |
| ② | `public class` | 이 클래스를 어디서나 쓸 수 있게 공개해요. **`public` 클래스는 파일 이름과 같아야 해요**(`Hello.java`) | [[04-08_접근_제어자와_캡슐화\|04-08 접근 제어자와 캡슐화]] |
| ③ | `public` (메서드) | 이 메서드를 클래스 밖에서도 부를 수 있어요. 예전엔 JVM이 부를 수 있게 꼭 필요했어요 | |
| ④ | `static` | 객체를 만들지 않고 **클래스 이름으로 바로** 부르는 메서드예요. 프로그램이 막 시작했을 땐 아직 객체가 하나도 없으니까요 | [[04-05_static_완전_정복\|04-05 static 완전 정복]] |
| ⑤ | `void` | 이 메서드는 결과값을 돌려주지 않아요. 프로그램의 종료 코드는 `System.exit(n)`으로 따로 정해요 | |
| ⑥ | `main` | JVM이 시작점으로 찾는 **약속된 이름**이에요 | |
| ⑦ | `String[] args` | 실행할 때 명령줄에 적은 값들이 **문자열 배열**로 들어와요 | 아래 예시 |
| ⑧ | `System.out.println(...)` | `System` 클래스의 `out`(표준 출력, 보통 터미널 화면)에 한 줄을 출력해요 | 아래 설명 |

### `args` — 실행할 때 넘기는 값

```bash
java Args.java a b "c d"
```

```text
받은 개수: 3
args[0] = a
args[1] = b
args[2] = c d
```

공백으로 나뉘고, 따옴표로 묶으면 한 덩어리가 돼요. 아무것도 안 넘기면 `args`는 `null`이 아니라 **길이 0인 배열**이에요(실습 1).

### `System.out.println` — 점(`.`)을 따라 읽기

- `System`: `java.lang` 패키지의 클래스예요. `java.lang`은 **import 없이** 쓸 수 있어요.
- `.out`: `System` 클래스의 **`static` 필드**예요. 타입은 `PrintStream`(출력 담당 객체)이에요.
- `.println(...)`: `PrintStream`의 메서드로, 값을 출력하고 줄을 바꿔요(`print`는 줄을 안 바꿔요).

컴파일된 바이트코드를 보면 정확히 이 순서예요(`javap -c Hello`, JDK 25).

```text
0: getstatic     #7    // Field java/lang/System.out:Ljava/io/PrintStream;   ← System.out을 꺼내고
3: ldc           #13   // String Hello, World!                              ← 문자열을 올리고
5: invokevirtual #15   // Method java/io/PrintStream.println:(Ljava/lang/String;)V  ← println 호출
8: return
```

> [!warning] ⚠️ 함정: `public` 클래스 이름과 파일 이름이 다르면 컴파일 오류예요
> `Hello.java` 안에 `public class Greeting`이라고 쓰면 `class Greeting is public, should be declared in a file named Greeting.java` 오류가 나요. 대소문자도 정확히 같아야 해요(`hello.java` ≠ `Hello`). 한 파일에 `public` 클래스는 하나만 둘 수 있어요.

**핵심 정리** — `public static void main(String[] args)`는 "어디서나 부를 수 있고(`public`), 객체 없이 부르고(`static`), 결과를 돌려주지 않고(`void`), 명령줄 인자를 받는(`String[] args`) 시작점(`main`)"이에요.

## 4. main을 잘못 쓰면

JVM이 시작점을 못 찾으면 실행 자체가 안 돼요. JDK 25에서 직접 해 봤어요(실습 2).

| 코드 | 결과 |
|---|---|
| 메서드 이름이 `start` | `error: can't find main(String[]) or main() method in class: NoMain` |
| `private static void main(String[] a)` | 같은 오류 (`private`은 시작점이 될 수 없어요) |
| `public static int main(String[] a)` | 같은 오류 (반환 타입은 `void`여야 해요) |

> [!example]- 🔮 예측해 보기: 같은 클래스에 `public static void main(String[] a)`와 `static void main()`이 둘 다 있으면 무엇이 실행될까요? (생각한 뒤 펼치기)
> ```text
> String[] 버전
> ```
> **`String[]`을 받는 쪽**이 실행돼요. 자바 25의 실행 규칙은 우선순위가 정해져 있어서 `main(String[])`를 `main()`보다 먼저 찾아요. 시작점이 여러 개라고 모호해서 실패하지는 않아요.

## 5. 자바 25의 간결한 소스 파일

처음 배우는 사람에게 `public static void main(String[] args)`는 너무 많은 개념을 한꺼번에 요구해요. 그래서 자바 25에서 **간결한 소스 파일(compact source file)과 인스턴스 main 메서드**가 정식 기능이 됐어요(JEP 512).

```java
void main() {
    IO.println("Hello, World!");
    var langs = List.of("Java", "Kotlin");   // import 없이 java.base의 클래스를 바로 써요
    IO.println(langs);
}
```

```text
Hello, World!
[Java, Kotlin]
```

달라진 점은 네 가지예요.

1. **클래스 선언이 없어도 돼요.** 컴파일러가 파일 이름으로 클래스를 **알아서 만들어요**(암묵적으로 선언된 클래스). `javap`로 보면 `final class HelloCompact`가 생겨 있어요.
2. **`public`, `static`, `String[] args`가 없어도 돼요.** 그냥 `void main()`이면 시작점이에요.
3. **`IO.println`** 이 생겼어요. `java.lang.IO` 클래스라 import 없이 쓰고, `System.out.println`보다 짧아요. 입력은 `IO.readln("이름: ")`으로 받아요.
4. **`java.base` 모듈 전체를 자동으로 import**해서 `List`, `Map`, `Files` 같은 자주 쓰는 클래스를 import 없이 써요.

클래스 안에서도 **`static` 없는 main**(인스턴스 main)을 쓸 수 있어요.

```java
class InstanceMain {
    String greeting = "인스턴스 main에서 안녕!";
    void main() {                    // static이 아니라서
        IO.println(greeting);        // 필드를 바로 쓸 수 있어요
    }
}
```

이때 JVM은 **객체를 하나 만든 다음** 그 객체의 `main()`을 불러요.

> [!warning] ⚠️ 함정: 간결한 소스 파일은 자바 25 이상에서만 돼요
> 같은 `HelloCompact.java`를 JDK 21로 실행하면 이렇게 실패해요.
> ```text
> error: unnamed classes are a preview feature and are disabled by default.
> ```
> 21~24에서는 Preview 기능이었어요(02-04). 회사 프로젝트가 17·21이라면 전통적인 형태로 써야 해요. 이 정리본은 **두 가지를 모두** 보여 주되, 예제는 주로 어느 버전에서나 도는 전통적인 형태로 써요.

**핵심 정리** — 자바 25부터 `void main() { IO.println(...); }`만으로 프로그램이 돼요. 클래스·`public`·`static`·`args`·import가 생략되고, 컴파일러가 클래스를 대신 만들어요.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 시작점은 **`main`**. 전통 형태 `public static void main(String[] args)` = 공개 · 객체 없이 호출 · 반환 없음 · 명령줄 인자
> 2. **`public` 클래스 이름 = 파일 이름**(대소문자까지). 한 파일에 `public` 클래스는 하나
> 3. `args`는 명령줄 값의 문자열 배열(공백으로 나뉨, 따옴표로 묶음). 아무것도 없으면 **길이 0 배열**
> 4. `System.out.println` = `java.lang.System` 클래스의 static 필드 `out`(`PrintStream`)의 `println` 메서드
> 5. main을 못 찾으면 `can't find main(String[]) or main() method` — 이름·`private`·반환 타입 확인
> 6. **자바 25**: 간결한 소스 파일 + 인스턴스 main(JEP 512). `void main() { IO.println("…"); }`, `java.base` 자동 import. 21~24는 Preview

## 7. ✅ 스스로 설명해 보기

- [ ] `public`, `static`, `void`, `main`, `String[] args`가 각각 왜 필요했는지 말할 수 있다
- [ ] `System.out.println`을 클래스·필드·메서드로 나눠 설명할 수 있다
- [ ] 파일 이름과 `public` 클래스 이름의 규칙을 말할 수 있다
- [ ] 자바 25의 `void main()`이 전통적인 형태와 무엇이 다른지 말할 수 있다

> [!example]- 🧩 퀴즈 1: `java Args.java`처럼 아무 값도 넘기지 않으면 `args.length`는? 그리고 `args`는 `null`일까요? (클릭해서 정답 확인)
> **정답**: `args.length`는 0이고, `args`는 `null`이 아니에요.
> **해설**: JVM은 인자가 없을 때 **빈 배열**을 넘겨요. 그래서 `args.length`를 바로 검사해도 `NullPointerException`이 나지 않아요.

> [!example]- 🧩 퀴즈 2: 전통적인 `static void main` 안에서 같은 클래스의 일반 필드(`static`이 아닌 필드)를 바로 쓸 수 없는 이유는? (클릭해서 정답 확인)
> **정답**: `static` 메서드는 **객체 없이** 실행되는데, 일반 필드는 **객체마다** 있는 값이기 때문이에요.
> **해설**: 어느 객체의 필드인지 정할 수가 없어요. 그래서 예전에는 `new Hello().run()`처럼 객체를 만들어 넘어가는 코드를 썼어요. 자바 25의 인스턴스 main은 JVM이 객체를 먼저 만들어 주니 필드를 바로 쓸 수 있어요.

> [!success] ➡️ 다음 노트
> [[02-07_javac와_java|02-07 javac와 java]] — `java Hello.java` 한 줄로 실행했지만, 그 사이에는 컴파일과 실행이라는 두 단계가 숨어 있어요. 클래스패스는 또 뭘까?

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작 → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/02-06/` (`Hello.java`, `Args.java`, `HelloCompact.java`, `InstanceMain.java`)

> [!todo] 🛠️ 실습 1 — 네 가지 Hello 실행하기
> ```bash
> cd _examples/02-06
> java Hello.java
> java Args.java a b "c d"
> java HelloCompact.java          # JDK 25 이상
> java InstanceMain.java          # JDK 25 이상
> ```
> **바꿔 볼 것**: `Args.java`에 인자를 하나도 안 넘기고 실행해서 "받은 개수: 0"을 확인해요. `HelloCompact.java`에서 `IO.println(IO.readln("이름: "))`처럼 입력도 받아 봐요.

> [!todo] 🛠️ 실습 2 — 일부러 틀려 보기
> `Hello.java`를 복사해서 하나씩 바꿔 실행해 봐요.
> - `main` → `start`로 이름 바꾸기
> - `public static void main` → `private static void main`
> - `void` → `int` (그리고 `return 0;` 추가)
> - `public class Hello` → `public class Greeting` (파일 이름은 그대로)
>
> 앞의 셋은 `can't find main(String[]) or main() method`, 마지막은 컴파일 오류예요. 오류 메시지를 미리 한 번씩 봐 두면 나중에 당황하지 않아요.

> [!todo] 🛠️ 실습 3 — 컴파일러가 만든 클래스 보기
> ```bash
> javac -d out Hello.java HelloCompact.java
> javap -c -cp out Hello         # 3장의 바이트코드
> javap -p -cp out HelloCompact  # final class HelloCompact { HelloCompact(); void main(); }
> ```
> 간결한 소스 파일에도 **진짜 클래스**가 만들어진다는 걸 확인해요. 이름은 파일 이름이고, `final`이라 상속할 수 없고, 다른 코드에서 이름으로 부를 수는 없어요.

### 🔬 내부 동작

#### 자바 25의 시작점 찾기 규칙

`java` 런처는 실행할 클래스에서 이 순서로 시작점을 찾아요(JEP 512, 📜 JLS §12.1.4).

1. `static void main(String[])` (`private`이 아닌 것)
2. `static void main()` (`private`이 아닌 것)
3. 인스턴스 `void main(String[])` → 클래스에 `private`이 아닌 **인자 없는 생성자**가 있어야 하고, JVM이 객체를 만든 뒤 호출
4. 인스턴스 `void main()` → 위와 같음

`public`일 필요는 없지만 `private`이면 안 되고, 반환 타입은 언제나 `void`예요. 상속받은 `main`도 후보가 돼요.

#### `static`이 원래 필요했던 진짜 이유

JVM은 클래스를 불러온 직후, 아직 아무 객체도 없는 상태에서 프로그램을 시작해야 해요. 객체를 만들려면 어떤 생성자를 어떤 인자로 부를지 정해야 하는데, 옛 설계는 이 결정을 피하려고 "객체 없이 부를 수 있는(static) 메서드"를 시작점으로 정했어요. 자바 25는 "인자 없는 생성자가 있으면 그걸로 객체를 만들자"는 규칙을 추가해서 이 제약을 풀었어요.

#### `System.out`은 어떻게 준비될까

`System.out`은 JVM 시작 과정에서 `System` 클래스가 초기화될 때 표준 출력(파일 디스크립터 1)에 연결된 `PrintStream`으로 채워져요. 그래서 `final` 필드인데도 `System.setOut(...)`으로 바꿀 수 있는 특별한 필드예요(JVM 내부에서 값을 바꿔 줘요). 출력 인코딩은 `stdout.encoding` 설정을 따라요(01-06).

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | `public static void main(String[] args)` | 📜 JLS §12.1.4 |
| 5 | `String... args`(가변 인자)로도 쓸 수 있게 | |
| 11 | `java Hello.java` — 소스 파일 하나를 컴파일 없이 바로 실행 | JEP 330 |
| 21 → 24 | 이름 없는 클래스·인스턴스 main (🧪 Preview: 21, 22, 23, 24) | JEP 445, 463, 477, 495 |
| **25** | **간결한 소스 파일과 인스턴스 main 정식**, `java.lang.IO`, `java.base` 자동 import | JEP 512, JEP 511 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "자바 25에서는 `public static void main`을 더 이상 쓰지 않는다"
> **사실**: 전통적인 형태도 그대로 동작하고, 실제 프로젝트(여러 클래스, 패키지, 라이브러리)에서는 여전히 표준이에요. 간결한 소스 파일은 **학습·짧은 스크립트**를 위한 진입로예요. 프로그램이 커지면 평범한 클래스로 자연스럽게 옮겨 가도록 설계됐어요.

> [!bug] 🙅 흔한 오해: "`main`이 끝나면 프로그램이 끝난다"
> **사실**: `main`이 끝나도 **데몬이 아닌 다른 스레드**가 돌고 있으면 JVM은 계속 살아 있어요(01-08). 반대로 `System.exit()`는 다른 스레드가 있어도 JVM을 끝내요 → [[13-02_스레드_만들기|13-02 스레드 만들기]]

### 🏭 20년차 실무 노트

- **`main`은 얇게.** 실무 코드의 `main`은 설정을 읽고, 객체들을 조립하고, 시작 버튼을 누르는 몇 줄이면 충분해요. 로직을 `main`에 쌓으면 테스트하기 어려워요(Spring Boot의 `main`도 `SpringApplication.run(...)` 한 줄이에요).
- **종료 코드는 약속이에요.** 배치나 명령줄 도구는 성공이면 0, 실패면 0이 아닌 값을 `System.exit`로 돌려줘야 스케줄러·CI·셸 스크립트가 실패를 알아채요. 예외가 `main` 밖으로 던져지면 JVM은 스택 트레이스를 출력하고 **1**로 끝나요.
- **간결한 소스 파일은 운영 스크립트에도 쓸 만해요.** 셸 스크립트로 하던 간단한 자동화를 `java Script.java` 한 줄로 실행할 수 있어요(02-07의 shebang 실행과 함께).

### 🎤 면접 포인트

> [!question]- Q. main 메서드가 `public static void`인 이유는?
> **답변 뼈대**: JVM 런처가 클래스 밖에서 호출해야 해서 `public`, 프로그램 시작 시점에는 객체가 없으므로 객체 없이 호출할 수 있게 `static`, JVM이 반환값을 받지 않으므로 `void`입니다. 종료 상태는 `System.exit`로 전달합니다.
> **꼬리 질문** → "자바 25에서는 어떻게 바뀌었나요?" → JEP 512로 `private`이 아닌 인스턴스 `main()`과 인자 없는 `main()`도 허용되고, 클래스 선언 없는 간결한 소스 파일을 쓸 수 있습니다. 인스턴스 main은 JVM이 인자 없는 생성자로 객체를 만든 뒤 호출합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): 네 가지 Hello 실행 결과, `javap -c Hello`·`javap -p HelloCompact`, main 오류 메시지(`can't find main(String[]) or main() method in class`), 시작점이 둘일 때 `main(String[])` 선택, JDK 21.0.12에서 간결한 소스 파일 실행 시 Preview 오류
- 📜 JLS §12.1.4 (Invoke a main method), §7.6 (최상위 클래스와 파일 이름)
- JEP 330 (Launch Single-File Source-Code Programs, JDK 11), JEP 445·463·477·495 (Preview 회차), JEP 512 (Compact Source Files and Instance Main Methods, JDK 25), JEP 511 (Module Import Declarations, JDK 25)
