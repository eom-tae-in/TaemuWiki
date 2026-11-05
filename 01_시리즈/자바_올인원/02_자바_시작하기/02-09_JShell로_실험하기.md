---
id: "02-09"
title: JShell로 실험하기
part: "[[02-00_자바_시작하기_지도]]"
level: 1
since: "9"
checked_jdk: 25
status: review
prereq: ["[[02-08_자바_프로그램의_일생]]"]
aliases: [JShell, jshell, REPL, 자바 REPL, 스니펫, snippet, /vars, /methods, /imports, /list, /save, /open, /reset, /reload, jsh 스크립트, JShell API, jdk.jshell, import module java.base]
tags: [java/start, tool, level/1]
---

# 02-09. JShell로 실험하기 — 파일 없이 한 줄씩 바로 실행하는 자바 실험실

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 자바 프로그램이 컴파일 → 로딩 → 실행 → 종료까지 어떤 일생을 사는지 봤어요([[02-08_자바_프로그램의_일생|02-08]]).
> **이 노트**에서는 그 긴 과정을 건너뛰고 **자바 코드를 한 줄씩 바로 실행해 보는 도구, JShell**을 익혀요. 앞으로 "정말 그래?" 싶은 건 전부 JShell로 확인할 거예요. 이 책의 수많은 🔮 예측해 보기를 직접 확인하는 실험실이에요.
> **다음**에는 진짜 프로젝트를 다루는 도구인 IDE와, 실행을 한 줄씩 멈춰 보는 디버거를 써 봐요: [[02-10_IntelliJ와_디버거_첫걸음|02-10 IntelliJ와 디버거 첫걸음]]
>
> **본편** 약 15분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌱 Lv1

## 1. 한 문장으로, 그리고 비유

> **JShell은 자바 코드 조각(스니펫)을 한 줄 입력하면 바로 실행해서 결과를 보여 주는 대화형 도구(REPL)예요. 파일·클래스·`main`·컴파일 명령 없이 자바를 실험할 수 있어요. 자바 9부터 JDK에 들어 있어요.**

> [!tip] 🏭 자바 공장 비유 — 공장 옆 시험 작업장
> 원래는 원고를 다 쓰고(`.java`), 번역가에게 맡기고(`javac`), 공장을 돌려야(`java`) 결과를 볼 수 있어요. 한 문장만 확인하고 싶어도 이 과정을 다 거쳐야 하죠.
> **시험 작업장**(JShell)에서는 원고 **한 문장**을 내밀면 상주 번역가가 그 자리에서 번역해서, 옆의 **작은 시험 공장**에서 바로 돌려 결과를 보여 줘요. 앞에서 만든 부품(변수·메서드)은 작업장에 계속 남아 있어서, 다음 문장에서 이어 쓸 수 있어요.
>
> **비유가 깨지는 지점**: 번역가는 문장을 그대로 번역하지 않고, 문장마다 **보이지 않는 작은 클래스로 감싸서** 번역해요. 그래서 JShell에는 일반 자바 파일과 다른 편의 규칙(세미콜론 생략, 예외 처리 생략 등)이 있어요. 여기서 되는 코드가 파일에서는 안 될 수 있어요(4장).

## 2. 왜 필요할까 — 한 줄 확인하는 데 파일 하나

`0.1 + 0.2`가 정말 `0.30000000000000004`인지 확인하고 싶다고 해 봐요. JShell이 없으면 이렇게 해야 해요.

```java
// Test.java 파일을 만들고
public class Test {
    public static void main(String[] args) {
        System.out.println(0.1 + 0.2);
    }
}
// javac Test.java → java Test (또는 java Test.java)
```

파이썬이나 자바스크립트는 처음부터 `python`, `node`를 치면 바로 한 줄씩 실행하는 창이 떴어요. 이런 창을 **REPL**(Read-Eval-Print Loop: 읽고 → 실행하고 → 출력하고 → 반복)이라고 해요. 자바는 20년 넘게 이게 없어서 "배우기 어렵다", "간단한 확인도 번거롭다"는 말을 들었고, **자바 9(2017)** 에서 JShell이 생겼어요(JEP 222).

JShell에서는 이렇게 끝나요.

```text
jshell> 0.1 + 0.2
$1 ==> 0.30000000000000004
```

## 3. 시작하고, 실험하고, 끝내기

터미널에서 `jshell`을 치면 시작해요(JDK의 `bin`에 들어 있어요. 02-05에서 설치한 JDK면 바로 돼요). 끝낼 때는 `/exit`예요.

```text
$ jshell
|  Welcome to JShell -- Version 25.0.4.1
|  For an introduction type: /help intro

jshell> 1 + 2
$1 ==> 3

jshell> int x = 10
x ==> 10

jshell> x * 3
$3 ==> 30

jshell> $1 + $3
$4 ==> 33

jshell> String greet(String n) { return "안녕, " + n; }
|  created method greet(String)

jshell> greet("태인")
$6 ==> "안녕, 태인"

jshell> /exit
|  Goodbye
```

(이 노트를 쓸 때 JDK 25로 실제 실행한 결과예요.)

읽는 법은 세 가지만 알면 돼요.

- **식**(값이 나오는 코드)을 치면 `$숫자 ==> 값`으로 보여 줘요. `$1`, `$3`은 JShell이 만든 **임시 변수**라서, 다음 줄에서 `$1 + $3`처럼 다시 쓸 수 있어요. 번호는 입력한 조각(스니펫)의 번호예요(`int x = 10`이 2번이라 `$2`는 없어요).
- **선언**(변수·메서드·클래스)은 JShell에 계속 남아 있어서 다음 줄에서 이어 써요.
- 문장 끝의 **세미콜론 `;`은 생략**해도 돼요. JShell이 알아서 붙여요.

> [!example]- 🔮 예측해 보기: `jshell>`에 `Integer.MAX_VALUE + 1`을 치면 무엇이 나올까요? 01-04를 떠올려 보세요. (생각한 뒤 펼치기)
> `$1 ==> -2147483648`이 나와요. `int`의 최댓값에 1을 더하면 2의 보수 표현에서 맨 앞 비트(부호 비트)가 1이 되면서 **가장 작은 음수**로 넘어가요(오버플로). 자바는 이걸 오류로 알려 주지 않아요. 넘침을 잡고 싶으면 `Math.addExact(Integer.MAX_VALUE, 1)`처럼 쓰면 `ArithmeticException: integer overflow`가 나요. 이런 걸 바로바로 확인하는 게 JShell의 쓸모예요.

**핵심 정리** — `jshell`로 시작, `/exit`로 끝. 식은 `$번호`로 결과가 남고, 선언은 세션 내내 남아요. 세미콜론은 생략 가능해요.

## 4. 명령어 — `/`로 시작하면 JShell에게 하는 말

자바 코드가 아니라 **JShell 자체에 내리는 명령**은 `/`로 시작해요. 자주 쓰는 것만 추리면 이래요.

| 명령 | 하는 일 |
|---|---|
| `/help` | 도움말. `/help intro`는 입문 안내, `/help shortcuts`는 단축키 |
| `/vars` · `/methods` · `/types` | 지금까지 만든 변수 · 메서드 · 클래스(레코드·인터페이스 등) 목록 |
| `/imports` | 지금 적용된 import 목록 |
| `/list` | 지금까지 입력한 코드 조각을 번호와 함께 보기 |
| `/edit 이름` | 메서드 같은 여러 줄 코드를 편집 창에서 고치기 |
| `/drop 이름` | 만든 것 지우기 |
| `/save 파일` · `/open 파일` | 지금까지 입력한 코드를 파일로 저장 · 파일에서 불러와 실행 |
| `/reset` | 모두 지우고 처음 상태로 |
| `/reload` | 처음 상태에서 지금까지 입력한 것을 다시 실행 |
| `/history` | 입력한 모든 줄(명령 포함) 보기 |
| `/!` | 바로 앞 조각 다시 실행 |

키보드 단축키도 셋은 꼭 알아 두세요.

| 키 | 하는 일 |
|---|---|
| `Tab` | **자동 완성.** `"abc".` 다음에 `Tab`을 누르면 쓸 수 있는 메서드 목록이, 한 번 더 누르면 설명(문서)이 나와요 |
| `Shift+Tab` 뗀 뒤 `v` | 방금 친 **식을 변수 선언으로** 바꿔 줘요(타입을 대신 적어 줘요) |
| `Shift+Tab` 뗀 뒤 `i` | 모르는 이름에 필요한 **import를 찾아 제안**해요 |

특히 `Tab`은 **API 사전**처럼 쓸 수 있어요. `String`에 어떤 메서드가 있는지 모를 때 `"".` 치고 `Tab`을 누르는 게 검색보다 빨라요.

## 5. JShell만의 편의 규칙 — 그리고 함정

JShell은 실험하기 편하라고 일반 자바 파일과 **다른 규칙**을 몇 가지 써요.

| 편의 규칙 | 예 | 일반 `.java` 파일이라면 |
|---|---|---|
| 세미콜론 생략 | `int x = 10` | 컴파일 오류 |
| 클래스·`main` 없이 바로 | `System.out.println(1)` | 클래스 안 메서드 안에 써야 해요 |
| **체크 예외 처리 생략** | `Thread.sleep(10)` 그냥 실행 | `try-catch`나 `throws`가 필요해요 → [[06-04_checked_vs_unchecked\|06-04 checked vs unchecked]] |
| **나중에 정의해도 됨** | 아래 예 | 지역 변수는 선언 전에 못 써요 |
| **다시 선언하면 바뀜** | `int x = 1` 뒤에 `String x = "a"` | 같은 이름 두 번은 컴파일 오류 |
| 기본 import | `List.of(1, 2)`, `new BigDecimal("0.1")`을 import 없이 | `java.lang` 말고는 import 필요 |
| 예외가 나도 안 죽음 | NPE가 나도 다음 줄을 계속 입력 | 처리 안 한 예외는 프로그램을 끝내요 |

"나중에 정의해도 됨"은 이런 거예요.

```text
jshell> double area(int r) { return PI * r * r; }
|  created method area(int), however, it cannot be invoked until variable PI is declared

jshell> area(2)
|  attempted to call method area(int) which cannot be invoked until variable PI is declared

jshell> double PI = 3.14
jshell> area(2)
$4 ==> 12.56

jshell> double PI = Math.PI          ← 다시 선언하면 area도 새 PI를 써요
jshell> area(2)
$6 ==> 12.566370614359172
```

메서드를 먼저 만들고 필요한 걸 나중에 채워 넣으면서 다듬어 갈 수 있어요. 실험할 때는 아주 편하죠.

> [!warning] ⚠️ 함정: "JShell에서 됐으니 파일에서도 된다"가 아니에요
> 위 표의 편의 규칙은 **JShell에서만** 통해요. JShell에서 다듬은 코드를 `.java` 파일로 옮기면 세미콜론, 체크 예외 처리, import, 선언 순서를 직접 맞춰야 해요. JShell은 **아이디어와 API를 확인하는 곳**이고, 완성된 코드는 파일(그리고 IDE)에서 써요.

> [!warning] ⚠️ 함정: 패키지 없는 내 클래스는 JShell에서 못 불러요
> `jshell --class-path out`으로 내 클래스 폴더를 줄 수 있어요. 그런데 02-08의 `Life`처럼 **`package` 선언이 없는 클래스**는 `cannot find symbol`이 나요. JShell의 코드 조각은 사실 `REPL`이라는 패키지 안에서 실행되는데, 자바는 이름 있는 패키지에서 **이름 없는 패키지(기본 패키지)** 의 클래스를 쓸 수 없게 막거든요. 02-07의 `com.example.Greeter`처럼 패키지가 있으면 `import com.example.*` 후 잘 써져요.

**핵심 정리** — JShell은 편의 규칙(세미콜론·예외 처리 생략, 나중 정의, 재선언, 기본 import) 덕분에 실험이 빨라요. 대신 그 코드를 파일로 옮길 땐 일반 자바 규칙을 다시 지켜야 해요.

## 6. 실험실로 쓰기 — 이 책을 공부하는 방법

이 책을 읽다가 🔮 예측해 보기나 "정말?" 싶은 문장이 나오면, JShell을 옆에 띄워 놓고 바로 쳐 보세요. 1장에서 본 것들도 몇 초면 확인돼요.

```text
jshell> "자바☕".length()
$1 ==> 3
jshell> "😀".length()                      ← 01-06: 이모지 하나가 char 두 개(서로게이트 쌍)
$2 ==> 2
jshell> new BigDecimal("0.1").add(new BigDecimal("0.2"))      ← 01-05: 정확한 소수 계산
$3 ==> 0.3
jshell> Runtime.version()
$4 ==> 25.0.4.1+1-1-24.04.4-Ubuntu
```

실험을 **파일로 남겨** 두고 싶으면 `.jsh` 스크립트를 만들어요. 실습 파일 `experiments.jsh`가 그 예예요.

```bash
jshell experiments.jsh          # 파일의 조각을 차례로 실행 (마지막 줄 /exit로 끝)
```

> [!example]- 🔮 예측해 보기: `experiments.jsh`에 `0.1 + 0.2`라고만 적어 두고 `jshell experiments.jsh`로 실행하면, 화면에 `0.30000000000000004`가 나올까요? (생각한 뒤 펼치기)
> **안 나와요.** 파일에서 불러온 조각은 실행은 되지만 `$1 ==> …` 같은 **결과 표시를 하지 않아요**(이 노트를 쓰다가 실제로 확인했어요. `--feedback normal` 옵션을 줘도 마찬가지였어요). 그래서 스크립트에서는 `System.out.println(0.1 + 0.2);`처럼 직접 출력해요. 한 줄씩 직접 칠 때만 결과가 자동으로 보인다고 기억하세요.

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. **JShell** = 자바 REPL(☕9+). `jshell`로 시작, `/exit`로 끝. 파일·클래스·`main`·컴파일 없이 한 줄씩 실행
> 2. 식 → `$번호 ==> 값`(임시 변수로 재사용), 선언(변수·메서드·클래스) → 세션 내내 남음
> 3. **`/`로 시작 = JShell 명령**: `/vars` `/methods` `/imports` `/list` `/edit` `/drop` `/save` `/open` `/reset` `/help`
> 4. **`Tab` = 자동 완성 + 문서**, `Shift+Tab` → `v`(변수로), `i`(import 제안)
> 5. 편의 규칙: 세미콜론·체크 예외 처리 생략, 나중 정의, 재선언, 기본 import(25는 `java.base` 모듈 전체). **파일로 옮길 땐 다시 일반 규칙**
> 6. 내 클래스는 `--class-path`로. 단, **패키지가 있는** 클래스만
> 7. `.jsh` 스크립트로 실험을 저장·재실행. 스크립트에서는 결과가 자동으로 안 보이니 `println`

## 8. ✅ 스스로 설명해 보기

- [ ] REPL이 무엇이고, JShell이 언제(몇 버전) 생겼는지 말할 수 있다
- [ ] `$3 ==> 30`이 무슨 뜻인지 읽을 수 있다
- [ ] JShell 명령(`/…`)과 자바 코드의 차이를 말하고, 자주 쓰는 명령 다섯 개를 말할 수 있다
- [ ] JShell에서 되던 코드가 `.java` 파일에서 안 될 수 있는 이유 두 가지를 말할 수 있다

> [!example]- 🧩 퀴즈 1: JShell에서 `int count = 5`를 입력한 뒤 `String count = "다섯"`을 입력하면? (클릭해서 정답 확인)
> **정답**: 오류 없이 `count`가 **문자열 변수로 바뀌어요**(`count ==> "다섯"`).
> **해설**: JShell은 같은 이름을 다시 선언하면 **앞의 선언을 새 것으로 바꿔요**(재선언). 실험하면서 값이나 타입을 바꿔 보기 편하라는 규칙이에요. 일반 자바 파일에서 같은 범위에 같은 이름의 변수를 두 번 선언하면 `variable count is already defined` 컴파일 오류예요.

> [!example]- 🧩 퀴즈 2: 친구가 "JShell에서 `Thread.sleep(1000)`이 잘 됐는데, 파일에 그대로 넣으니 컴파일이 안 돼"라고 해요. 오류 메시지와 이유는? (클릭해서 정답 확인)
> **정답**: `unreported exception InterruptedException; must be caught or declared to be thrown`
> **해설**: `Thread.sleep`은 체크 예외 `InterruptedException`을 던질 수 있다고 선언돼 있어서, 일반 자바에서는 `try-catch`로 잡거나 메서드에 `throws`를 붙여야 해요. JShell은 실험 편의를 위해 이 검사를 대신 처리해 줬을 뿐이에요.

> [!success] ➡️ 다음 노트
> [[02-10_IntelliJ와_디버거_첫걸음|02-10 IntelliJ와 디버거 첫걸음]] — JShell은 한 줄 실험실이에요. 파일 여러 개짜리 진짜 프로그램은 IDE에서 만들고, 실행을 한 줄씩 멈춰 변수를 들여다보는 **디버거**로 02-08의 스택 프레임을 눈으로 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작 → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/02-09/` (`experiments.jsh`, `JShellApi.java`)

> [!todo] 🛠️ 실습 1 — 첫 세션과 명령어
> ```text
> jshell
> 0.1 + 0.2
> int x = 10
> x * 3                          ← $3 ==> 30
> List.of(3, 1, 2)               ← import 없이 List
> /vars                          ← 만든 변수 목록
> /list                          ← 입력한 조각 번호
> "hello".                       ← 여기서 Tab, 한 번 더 Tab (문서)
> /imports                       ← 25: import module java.base; 21: 패키지 10개
> /save my.jsh                   ← 저장
> /reset                         ← 전부 지움
> /open my.jsh                   ← 다시 불러오기
> /exit
> ```

> [!todo] 🛠️ 실습 2 — 스크립트 실행
> ```bash
> cd _examples/02-09
> jshell experiments.jsh
> ```
> 실수의 근사값(01-05), `int` 넘침(01-04), 이모지의 `length()`(01-06), 재귀 메서드, 예외가 나도 다음 줄이 계속 실행되는 것까지 한 번에 확인돼요.

> [!todo] 🛠️ 실습 3 — 내 클래스 불러오기
> ```bash
> cd _examples/02-07 && javac -d out src/com/example/*.java
> jshell --class-path out
> ```
> ```text
> jshell> import com.example.*
> jshell> new Greeter("JShell").greet()
> $2 ==> "안녕, JShell!"
> ```
> 02-08의 `Life`(패키지 없음)로 똑같이 해 보고 `cannot find symbol`이 나는 것도 확인해 보세요.

> [!todo] 🛠️ 실습 4 — JShell을 코드에서 쓰기
> ```bash
> java JShellApi.java
> ```
> ```text
> int x = 20;  → 상태=VALID, 값=20, 예외=없음
> x * 2 + 2    → 상태=VALID, 값=42, 예외=없음
> x / 0        → 상태=VALID, 값=null, 예외=EvalException
> ```

### 🔬 내부 동작

#### JVM이 둘이에요 — 도구와 실행 엔진

`jshell`을 띄우면 JVM이 **두 개** 떠요. 하나는 입력을 받고 컴파일하는 **JShell 도구**의 JVM이고, 다른 하나는 내 코드 조각을 실제로 실행하는 **실행 엔진** JVM이에요.

```mermaid
flowchart LR
    U["⌨️ 입력<br>int x = 10"] --> T["JShell 도구 JVM<br>조각을 클래스로 감싸 컴파일"]
    T -- "바이트코드 전달 (JDI)" --> E["실행 엔진 JVM<br>클래스를 불러와 실행"]
    E -- "결과·예외" --> T
    T --> O["🖥️ x ==> 10"]
```

JShell 안에서 `ProcessHandle.current().parent().get().info().command()`를 실행해 보면, 내 코드가 도는 프로세스의 **부모가 `jshell`** 이라고 나와요. 그래서 옵션도 둘로 나뉘어요. `-J옵션`은 도구 JVM에, `-R옵션`은 실행 엔진 JVM에 가요(예: `-R-Xmx512m`).

이렇게 나눈 덕분에 내 코드가 JVM을 망가뜨려도 JShell은 살아남아요.

```text
jshell> int keep = 1
jshell> System.exit(0)
|  State engine terminated.
|  Restore definitions with: /reload -restore
jshell> keep                   ← 실행 엔진이 새로 떴으니 keep은 사라졌어요
|  Error: cannot find symbol
```

`System.exit`은 실행 엔진 JVM만 끝내고, JShell은 새 엔진을 띄워 계속 받아요. `/reload -restore`로 전에 입력한 것을 다시 실행할 수 있어요. (`--execution local`을 주면 한 JVM 안에서 실행해요.)

#### 조각은 보이지 않는 클래스로 감싸져요

JShell은 조각 하나하나를 `REPL.$JShell$11` 같은 이름의 **감싼 클래스(wrapper class)** 의 **static 멤버**로 만들어 컴파일해요. 증거가 두 개 있어요.

```text
jshell> Object o = null
jshell> o.toString()
|  Exception java.lang.NullPointerException: Cannot invoke "Object.toString()" because "REPL.$JShell$11.o" is null
                                                                                         ↑ 감싼 클래스의 static 필드 o
jshell> this.getClass()
|  Error: non-static variable this cannot be referenced from a static context
                                                     ↑ 조각이 static 문맥에 있어요
```

이 구조 때문에 앞에서 본 편의 규칙이 가능해요. 다시 선언하면 새 감싼 클래스를 만들어 이름을 그쪽으로 돌리고, 그 이름을 쓰던 조각(위의 `area`)도 다시 컴파일해요. 감싼 클래스가 `REPL` 패키지에 있어서 기본 패키지의 클래스를 못 쓰는 것도 같은 이유예요(5장 함정).

#### JShell은 라이브러리예요

`jshell` 명령은 `jdk.jshell` 모듈의 **JShell API** 위에 만든 화면일 뿐이에요. 실습 4처럼 `JShell.create()`로 내 프로그램 안에서 자바 조각을 실행할 수 있어요. IDE의 JShell 콘솔이나 교육용 도구들이 이 API를 써요. `x / 0`의 결과에서 보듯, 조각 자체는 문법상 올바르게 실행(VALID)됐지만 실행 중 예외(`EvalException`, 원래 예외를 감싼 것)가 났다는 걸 따로 알려 줘요.

#### 기본 import는 "시작 스크립트"예요

JShell은 시작할 때 **시작 스크립트**를 몰래 실행해요. `/list -start`로 볼 수 있어요. JDK 25에서는 딱 한 줄, `import module java.base;`예요. `java.base` 모듈이 공개하는 모든 패키지(`java.util`, `java.io`, `java.math`, `java.time` …)를 한 번에 import하는 **모듈 import 선언**이에요 → [[04-07_패키지와_import|04-07 패키지와 import]]. JDK 21까지는 `java.util.*`, `java.io.*` 같은 패키지 import 10줄이었어요. `jshell --startup DEFAULT --startup PRINTING`을 주면 `println(…)`, `printf(…)` 같은 짧은 출력 메서드를 더해 줘요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 9 (2017) | **JShell 등장**, `jdk.jshell` API | JEP 222 |
| 11 | (대안) `java Hello.java`로 소스 파일 바로 실행 — 파일 하나짜리 실험은 이것도 편해요 | JEP 330 |
| 21 | 기본 시작 스크립트: 패키지 import 10줄(`java.util.*`, `java.io.*`, `java.math.*` …) | 직접 확인 |
| 25 | 모듈 import 선언이 정식 기능이 되면서 기본 시작 스크립트가 `import module java.base;`로 | JEP 511, 직접 확인 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "JShell로 성능을 재 보면 된다"
> **사실**: JShell의 코드는 감싼 클래스 안에서, 다른 JVM에서, JIT 웜업(02-08)도 안 된 채로 돌아요. 한두 번 시간을 재 본 값은 실제 성능과 거의 관계가 없어요. 성능 비교는 JMH 같은 벤치마크 도구로 해요 → [[17-09_마이크로벤치마크와_JMH|17-09 마이크로벤치마크와 JMH]]

> [!bug] 🙅 흔한 오해: "JShell은 초보자 장난감이다"
> **사실**: 숙련자일수록 더 자주 써요. 정규식 하나, 날짜 포맷 하나, 처음 쓰는 라이브러리의 메서드 하나를 확인할 때 프로젝트를 실행하는 것보다 JShell이 훨씬 빨라요. 의존성 JAR들을 `--class-path`로 주면 프로젝트의 라이브러리도 그대로 실험할 수 있어요.

### 🏭 20년차 실무 노트

- **라이브러리 실험실로 쓰세요.** Maven 프로젝트라면 `mvn dependency:build-classpath -Dmdep.outputFile=cp.txt` 후 `jshell --class-path "$(cat cp.txt):target/classes"`로 프로젝트의 모든 의존성을 올려 놓고 API를 시험해요 → [[20-06_Maven_핵심|20-06 Maven 핵심]]
- **정규식·포맷은 JShell에서 먼저.** `"2026-10-23".matches("\\d{4}-\\d{2}-\\d{2}")`처럼 한 줄로 확인하고 코드에 넣으면, 이스케이프 실수로 테스트를 몇 번씩 돌리는 일이 줄어요 → [[07-10_정규표현식|07-10 정규표현식]]
- **IDE에도 있어요.** IntelliJ에는 프로젝트 클래스패스를 그대로 쓰는 JShell 콘솔(Tools → JShell Console)이 있고, 비슷한 용도로 "Scratch 파일"도 많이 써요 → [[02-10_IntelliJ와_디버거_첫걸음|02-10 IntelliJ와 디버거 첫걸음]]

> [!danger] 🔥 실무 사고 — "JShell에서 확인했는데 운영에서 결과가 달라요"
> **증상**: 알림 문구에 쓸 시간 포맷 `DateTimeFormatter.ofPattern("a h:mm")`을 JShell로 확인했더니 `오후 3:00`이 나와서 그대로 배포했어요. 운영 서버의 알림에는 `PM 3:00`이 찍혔고, 날짜 계산도 9시간씩 어긋났어요.
> **원인**: JShell(실행 엔진 JVM)은 **내 노트북의 기본값**(한국어 로케일, `Asia/Seoul` 시간대)으로 돌았고, 운영 컨테이너는 영어 로케일과 `UTC`였어요. 같은 코드도 기본 로케일·시간대에 따라 결과가 달라져요. 숫자도 독일 로케일이면 `String.format("%,.2f", 1234567.891)`이 `1.234.567,89`가 돼요.
> **해결**: 코드에 로케일과 시간대를 **명시**했어요(`ofPattern("a h:mm", Locale.KOREAN)`, `ZoneId.of("Asia/Seoul")`). 운영 환경을 흉내 낼 때는 `jshell -R-Duser.language=en -R-Duser.country=US -R-Duser.timezone=UTC`로 실행 엔진의 기본값을 바꿔서 확인해요(이 노트를 쓰며 둘 다 실제로 확인했어요).
> **교훈**: 실험 환경의 **기본값**도 실험 조건이에요. 로케일·시간대·문자 인코딩처럼 "기본값에 기대는 코드"는 운영과 같은 조건으로 확인해요 → [[07-16_Locale과_국제화|07-16 Locale과 국제화]], [[08-03_java.time_설계_철학|08-03 java.time 설계 철학]]

### 🎤 면접 포인트

> [!question]- Q. JShell은 무엇이고, 내부적으로 코드 조각을 어떻게 실행하나요?
> **답변 뼈대**: 자바 9에 추가된 REPL로, 클래스나 `main` 없이 코드 조각을 바로 실행합니다. 내부적으로는 조각마다 감싼 클래스(wrapper class)의 static 멤버로 만들어 `javac`로 컴파일하고, 기본 설정에서는 별도의 실행 JVM에 JDI로 바이트코드를 보내 실행합니다. 그래서 `System.exit`을 호출해도 도구는 살아 있고, 재선언 시 의존하는 조각을 다시 컴파일할 수 있습니다. `jdk.jshell` 모듈의 API로 프로그램 안에서도 사용할 수 있습니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, JDK 21.0.12): 첫 세션 출력(`$1 ==> 3`, `created method greet(String)`), `/vars`·`/methods`·`/list` 출력, `/imports`(25: `import java.base`, `/list -start`: `import module java.base;` / 21: 패키지 10개), 앞으로 참조 메시지(`cannot be invoked until variable PI is declared`), `/drop`, NPE 메시지의 `REPL.$JShell$11.o`, `this` 오류, 실행 엔진의 부모 프로세스가 `jshell`, `System.exit` 후 `State engine terminated`, `--execution local`, `PRINTING` 시작 스크립트, 기본 패키지 클래스 `cannot find symbol`·패키지 클래스는 성공, 스크립트 실행 시 결과 미표시(`--feedback normal`도 동일), `/help shortcuts`, JShell API 예제, 로케일·시간대별 `오후 3:00`/`PM 3:00`/`1.234.567,89`
- JEP 222 (jshell: The Java Shell), JEP 330, JEP 511 (Module Import Declarations)
- Java SE 25 Tool Reference: `jshell`
