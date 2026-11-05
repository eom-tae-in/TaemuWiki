---
id: "02-07"
title: javac와 java
part: "[[02-00_자바_시작하기_지도]]"
level: 1
since: ""
checked_jdk: 25
status: review
prereq: ["[[02-06_Hello_World_해부]]"]
aliases: [javac, java 명령, 컴파일, 클래스패스, classpath, -cp, -d, 패키지와 폴더, JAR, jar 명령, java -jar, 단일 파일 실행, source launcher, 다중 파일 실행, shebang, ClassNotFoundException, NoClassDefFoundError, Could not find or load main class]
tags: [java/start, level/1]
---

# 02-07. javac와 java — 만들고, 찾아서, 실행하기

> [!abstract] 🧭 이 노트의 자리
> **앞에서** Hello World의 단어 하나하나를 뜯어봤어요([[02-06_Hello_World_해부|02-06]]).
> **이 노트**에서는 그 코드를 **`javac`로 컴파일하고 `java`로 실행하는 두 단계**를 자세히 봐요. 특히 JVM이 클래스를 **어디서 찾는지**(클래스패스)와, 패키지가 왜 폴더와 같아야 하는지가 핵심이에요.
> **다음**에는 이 실행이 JVM 안에서 어떻게 흘러가는지, 프로그램의 일생 전체를 투어해요: [[02-08_자바_프로그램의_일생|02-08 자바 프로그램의 일생]]
>
> **본편** 약 17분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌱 Lv1

## 1. 한 문장으로, 그리고 비유

> **`javac`는 소스(`.java`)를 클래스 파일(`.class`)로 번역하고, `java`는 클래스패스에서 클래스 파일을 찾아 JVM에서 실행해요. 패키지 이름은 곧 폴더 경로라서, 클래스는 "클래스패스 + 패키지 폴더"에서 찾아요.**

> [!tip] 🏭 자바 공장 비유 — 번역실과 자재 창고 주소록
> 번역가(`javac`)는 원고(`.java`)를 공용어 지시서(`.class`)로 번역해 **창고 선반**에 꽂아 둬요. 선반 위치는 지시서의 **소속 부서 이름**(패키지) 그대로예요. `com.example` 부서의 지시서는 `com/example/` 선반에 꽂혀요.
> 공장(JVM)을 돌릴 때는 **창고 주소록**(클래스패스, `-cp`)을 줘요. 자재 반입 담당(클래스 로더)은 지시서가 필요할 때마다 주소록의 창고들을 차례로 뒤져서 "부서 이름 = 선반 위치"로 찾아와요. 주소록에 없는 창고는 절대 보지 않아요.
>
> **비유가 깨지는 지점**: 반입 담당은 지시서를 **처음 필요한 순간에** 가지러 가요. 그래서 창고에 지시서 하나가 빠져 있어도 시작은 멀쩡히 하다가, 그 지시서가 필요한 순간에야 멈춰요(4장).

## 2. 왜 필요할까 — "Could not find or load main class"

자바를 처음 배우면 거의 모두가 이 오류를 만나요.

```text
Error: Could not find or load main class com.example.App
Caused by: java.lang.ClassNotFoundException: com.example.App
```

파일은 분명히 있는데 JVM이 못 찾는다고 해요. 그리고 실무에서는 더 무서운 오류를 만나요.

```text
Exception in thread "main" java.lang.NoClassDefFoundError: com/example/Greeter
```

이건 프로그램이 **잘 시작한 뒤** 어느 순간 터져요. 두 오류 모두 원인은 하나예요. **JVM이 클래스를 찾는 규칙**을 모르는 거예요. 이 규칙만 알면 둘 다 1분 안에 고쳐요.

## 3. 컴파일과 실행 — 두 단계

![[02-07_compile-run.svg]]

> [!note] 🎬 장면 해설
> ① 소스는 **패키지 이름대로 폴더**에 둬요. `package com.example;`이면 `com/example/` 폴더예요. ② `javac -d out`은 클래스 파일도 패키지 폴더 구조 그대로 `out` 아래에 만들어요. ③ `java -cp out com.example.App`은 **클래스패스**(`out`)에서 `com/example/App.class`를 찾아 불러와요. ④ `App`이 `Greeter`를 처음 쓰는 순간, `Greeter.class`도 같은 방법으로 찾아 불러와요(지연 로딩). ⑤ 클래스패스에 `Greeter.class`가 없으면 그 순간 `NoClassDefFoundError`가 나요. ⑥ `java App.java`처럼 소스를 주면 메모리에서 컴파일하고 바로 실행해요. 디스크에 `.class`는 남지 않아요.

실습 프로젝트는 클래스 두 개예요(`App`이 `Greeter`를 써요).

```text
src/com/example/App.java        package com.example;  public class App { … new Greeter("자바") … }
src/com/example/Greeter.java    package com.example;  public class Greeter { … }
```

### 1단계: `javac`로 컴파일

```bash
javac -d out src/com/example/*.java
```

```text
out/com/example/App.class
out/com/example/Greeter.class
```

`-d out`은 "클래스 파일을 `out` 폴더 아래, **패키지 폴더 구조로** 만들어라"는 뜻이에요. `-d`를 빼면 소스 옆에 `.class`가 흩어져 생겨요.

### 2단계: `java`로 실행

```bash
java -cp out com.example.App
```

```text
안녕, 자바!
```

두 가지를 줘요.

- **`-cp out`**: 클래스패스. "클래스는 `out` 폴더에서 찾아라"
- **`com.example.App`**: 실행할 클래스의 **전체 이름**(패키지 포함). 파일 경로(`out/com/example/App.class`)가 아니에요

JVM은 `com.example.App`의 점(`.`)을 폴더 구분자로 바꿔 `out/com/example/App.class`를 찾아요.

> [!warning] ⚠️ 함정: 실행할 때는 "파일 경로"가 아니라 "클래스 이름"이에요
> 같은 폴더에서 이렇게 하면 모두 실패해요(이 노트를 쓸 때 실제로 실행한 결과예요).
> ```text
> $ java -cp out App              → Could not find or load main class App
>                                    (패키지까지 붙인 전체 이름이 필요해요)
> $ cd 다른폴더 && java com.example.App → Could not find or load main class com.example.App
>                                    (클래스패스가 없으면 "현재 폴더"에서만 찾아요)
> ```
> `java out/com/example/App.class`처럼 파일 경로를 주는 것도 안 돼요. "클래스패스 + 클래스 전체 이름" 조합으로 줘요.

**핵심 정리** — `javac -d out`으로 패키지 폴더 구조대로 만들고, `java -cp out 패키지.클래스`로 실행해요. JVM은 "클래스패스 + 패키지 폴더 + 클래스 이름.class"로 찾아요.

## 4. 클래스패스 — JVM이 클래스를 찾는 곳

**클래스패스(classpath)** 는 JVM이 클래스를 찾을 **폴더와 JAR 파일의 목록**이에요.

```bash
java -cp out:lib/gson.jar:lib/other.jar com.example.App     # 맥·리눅스: 콜론(:)으로 구분
java -cp "out;lib\gson.jar;lib\other.jar" com.example.App   # 윈도: 세미콜론(;)으로 구분
```

JVM은 클래스가 필요할 때마다 이 목록을 **앞에서부터** 뒤져서 처음 찾은 것을 써요(02-05의 PATH와 같은 원리예요). `-cp`를 주지 않으면 환경 변수 `CLASSPATH`를, 그것도 없으면 **현재 폴더(`.`)** 만 봐요.

### 두 오류의 차이

| 오류 | 언제 | 뜻 |
|---|---|---|
| `Could not find or load main class X` (`ClassNotFoundException`) | **시작할 때** | 실행하라고 한 클래스 자체를 못 찾았어요. 클래스 이름·패키지·`-cp`를 확인해요 |
| `NoClassDefFoundError: com/example/Greeter` | **실행 중에** | 컴파일할 때는 있던 클래스가 실행할 때 클래스패스에 없어요. 빠진 JAR·폴더를 확인해요 |

`Greeter.class`를 일부러 지우고 실행하면, `App`은 잘 불러오고 `main`을 시작한 뒤 **6번째 줄에서** 터져요(실습 2).

```text
Exception in thread "main" java.lang.NoClassDefFoundError: com/example/Greeter
	at com.example.App.main(App.java:6)
Caused by: java.lang.ClassNotFoundException: com.example.Greeter
```

JVM은 클래스를 **처음 필요할 때** 불러오기 때문이에요. 그래서 어떤 기능을 실제로 쓰기 전까지 문제가 드러나지 않아요.

> [!example]- 🔮 예측해 보기: `-Xlog:class+load` 옵션으로 실행하면 `App`과 `Greeter`는 어디서 불려 왔다고 나올까요? (생각한 뒤 펼치기)
> ```text
> [0.029s][info][class,load] com.example.App source: file:/…/out/
> [0.030s][info][class,load] com.example.Greeter source: file:/…/out/
> ```
> 둘 다 **클래스패스의 `out` 폴더**에서 왔다고 나와요. 이 옵션은 "이 클래스가 대체 어느 JAR에서 왔지?"를 확인할 때 실무에서 정말 많이 써요. 같은 클래스가 두 JAR에 들어 있으면 클래스패스 순서상 **앞의 것**이 이겨서, 엉뚱한 버전이 쓰이는 일이 생기거든요 → [[20-02_클래스패스와_의존성_지옥|20-02 클래스패스와 의존성 지옥]]

**핵심 정리** — 클래스패스는 클래스를 찾을 폴더·JAR 목록이에요. 시작할 때 못 찾으면 `ClassNotFoundException`, 실행 중에 못 찾으면 `NoClassDefFoundError`예요.

## 5. JAR — 클래스 파일 묶음

클래스 파일이 수백 개가 되면 폴더째 들고 다니기 불편해요. 그래서 **JAR**(Java ARchive)로 묶어요. JAR는 사실 **ZIP 파일**이에요(01-03의 `50 4B 03 04`).

```bash
jar --create --file app.jar --main-class com.example.App -C out .
java -jar app.jar
```

```text
안녕, 자바!
```

`--main-class`로 시작 클래스를 JAR 안의 **`META-INF/MANIFEST.MF`** 에 적어 두면, `java -jar app.jar`만으로 실행돼요. 라이브러리도 대부분 JAR로 배포되고, 클래스패스에 JAR를 넣으면 JAR 안의 폴더 구조를 클래스패스처럼 써요 → [[20-01_JAR_해부|20-01 JAR 해부]]

> [!warning] ⚠️ 함정: `java -jar`를 쓰면 `-cp`는 무시돼요
> `java -cp lib/gson.jar -jar app.jar`처럼 써도 `-cp`는 **조용히 무시**되고, 클래스패스는 JAR의 매니페스트(`Class-Path` 항목)만 따라요. 라이브러리까지 함께 쓰려면 매니페스트에 적거나, 모든 클래스를 하나로 합친 JAR(Fat JAR)를 만들거나, `-jar` 대신 `-cp app.jar:lib/* com.example.App`으로 실행해요.

## 6. 컴파일 없이 바로 실행 — 소스 파일 실행

작은 프로그램은 `javac` 단계를 건너뛸 수 있어요.

```bash
java src/com/example/App.java
```

```text
안녕, 자바!
```

- **자바 11부터**(JEP 330): 소스 파일 **하나**를 메모리에서 컴파일해 바로 실행해요. `.class` 파일은 만들지 않아요. 02-06까지의 실습이 모두 이 방식이었어요.
- **자바 22부터**(JEP 458): 그 파일이 **다른 소스 파일**(여기서는 `Greeter.java`)을 쓰면, 같은 소스 폴더 구조에서 찾아 함께 컴파일해요. JDK 21에서 같은 명령을 실행하면 `cannot find symbol … class Greeter`로 실패해요.

맥·리눅스에서는 첫 줄에 **shebang**을 적어 셸 스크립트처럼 실행할 수도 있어요.

```java
#!/usr/bin/env -S java --source 25
void main(String[] args) {
    IO.println("안녕, " + (args.length > 0 ? args[0] : "세상") + "!");
}
```

```bash
chmod +x greet && ./greet 태인        # → 안녕, 태인!
```

**핵심 정리** — `java 파일.java`는 메모리에서 컴파일하고 바로 실행해요(11+). 22부터는 다른 소스 파일도 찾아 함께 컴파일해요. 큰 프로젝트는 여전히 `javac`(실제로는 Maven·Gradle)로 빌드해요.

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. **`javac -d out 소스들`**: `.java` → `.class`, 패키지 폴더 구조 그대로 `out` 아래에
> 2. **`java -cp out 패키지.클래스`**: 클래스패스에서 "패키지 폴더/클래스.class"를 찾아 실행. 파일 경로가 아니라 **클래스 전체 이름**
> 3. **패키지 = 폴더**. `package com.example;` ↔ `com/example/`
> 4. **클래스패스** = 클래스를 찾는 폴더·JAR 목록(앞에서부터, 처음 찾은 것). 구분자는 맥·리눅스 `:`, 윈도 `;`. 없으면 현재 폴더만
> 5. 시작할 때 못 찾음 = `Could not find or load main class`(`ClassNotFoundException`), 실행 중 못 찾음 = **`NoClassDefFoundError`** (클래스는 처음 필요할 때 불러와요)
> 6. **JAR** = 클래스 묶음(ZIP). `--main-class` → `java -jar app.jar`. `-jar`면 `-cp`는 무시
> 7. **`java App.java`**: 컴파일 없이 바로 실행(11+), 여러 소스 파일(22+), shebang 스크립트

## 8. ✅ 스스로 설명해 보기

- [ ] `javac -d`와 `java -cp`가 각각 무엇을 하는지 말할 수 있다
- [ ] 패키지 이름과 폴더 구조의 관계를 설명할 수 있다
- [ ] `ClassNotFoundException`(시작 시)과 `NoClassDefFoundError`(실행 중)의 차이를 말할 수 있다
- [ ] 소스 파일을 바로 실행하는 방식의 장점과 한계를 말할 수 있다

> [!example]- 🧩 퀴즈 1: `out/com/example/App.class`가 있어요. `out` 폴더 **안에서** 실행하려면 명령은? (클릭해서 정답 확인)
> **정답**: `java com.example.App` (또는 `java -cp . com.example.App`)
> **해설**: `-cp`가 없으면 현재 폴더가 클래스패스예요. 현재 폴더(`out`) + `com/example/App.class`로 찾아요. `cd out/com/example && java App`은 안 돼요. 클래스 이름은 `App`이 아니라 `com.example.App`이니까요.

> [!example]- 🧩 퀴즈 2: 서버에서 앱이 잘 뜨고 대부분 기능이 되는데, "엑셀 내보내기" 버튼을 누를 때만 `NoClassDefFoundError: org/apache/poi/…`가 나요. 원인은? (클릭해서 정답 확인)
> **정답**: 엑셀 라이브러리(Apache POI) JAR가 **실행 클래스패스에 빠져** 있어요.
> **해설**: 컴파일할 때는 있었으니 빌드는 성공했고, JVM은 클래스를 처음 쓸 때 불러오니 시작도 멀쩡했어요. 엑셀 기능을 처음 쓰는 순간에야 클래스를 찾다가 실패했어요. 배포 패키지에 의존성이 모두 들어갔는지 확인해요.

> [!success] ➡️ 다음 노트
> [[02-08_자바_프로그램의_일생|02-08 자바 프로그램의 일생]] — `java`를 실행한 순간부터 프로그램이 끝날 때까지, JVM 안에서는 무슨 일이 차례로 일어날까? 클래스 로딩·스택·힙·JIT·GC를 한 번에 둘러봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작 → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/02-07/` (`src/com/example/App.java`, `src/com/example/Greeter.java`, `greet`)

> [!todo] 🛠️ 실습 1 — 컴파일하고 여러 방법으로 실행하기
> ```bash
> cd _examples/02-07
> javac -d out src/com/example/*.java
> find out -type f                          # 패키지 폴더 구조 확인
> java -cp out com.example.App              # 클래스패스 + 클래스 이름
> jar --create --file app.jar --main-class com.example.App -C out .
> jar --list --file app.jar                 # META-INF/MANIFEST.MF, com/example/…
> java -jar app.jar
> java src/com/example/App.java             # 소스 바로 실행 (JDK 22+: Greeter.java도 함께)
> ```

> [!todo] 🛠️ 실습 2 — 일부러 깨뜨려 보기
> ```bash
> java -cp out App                                   # 클래스 이름에 패키지가 빠짐
> (cd /tmp && java com.example.App)                  # 클래스패스가 없음
> mv out/com/example/Greeter.class /tmp/             # 의존 클래스를 치움
> java -cp out com.example.App                       # NoClassDefFoundError (App.java:6)
> mv /tmp/Greeter.class out/com/example/             # 되돌리기
> java -Xlog:class+load -cp out com.example.App | grep example    # 어디서 불려 왔나
> ```

> [!todo] 🛠️ 실습 3 — 자바 스크립트 파일(맥·리눅스, JDK 25)
> ```bash
> chmod +x greet
> ./greet 태인              # 안녕, 태인! (스크립트로 실행한 자바)
> ```
> 파일 이름에는 확장자가 없어도 되지만, **자바 이름 규칙에 맞아야** 해요. 간결한 소스 파일은 파일 이름으로 클래스를 만들기 때문에, `hello-script`처럼 `-`가 들어간 이름은 `error: bad file name: hello-script`로 실패해요(이 노트를 쓰다가 실제로 만난 오류예요).

### 🔬 내부 동작

#### `javac`가 하는 일

`javac`는 소스를 읽어 문법 검사(파싱) → 이름·타입 확인 → 상수 계산(01-04의 상수 접기) → 바이트코드 생성 순서로 일해요. 이때 다른 클래스(`Greeter`)를 쓰면, 그 클래스의 **소스나 클래스 파일을 찾아서** 타입을 확인해요. 그래서 컴파일할 때도 클래스패스(`-cp`)와 소스 경로(`--source-path`)가 필요해요. 실습에서는 `*.java`로 둘을 함께 줬어요.

`javac`는 사실 **자바로 만든 프로그램**이에요(`jdk.compiler` 모듈). 그래서 `java App.java`가 JVM 안에서 같은 컴파일러를 불러 메모리에서 컴파일할 수 있어요. 이 모듈이 없는 맞춤 런타임(02-02)에서는 소스 파일 실행이 안 돼요.

#### 클래스 로더 셋

JVM에는 클래스를 불러오는 담당이 셋 있어요.

| 클래스 로더 | 불러오는 것 |
|---|---|
| 부트스트랩 | `java.base` 등 핵심 모듈(`String`, `Object` …) |
| 플랫폼 | 그 밖의 표준 모듈(`java.sql` 등) |
| 애플리케이션(시스템) | **클래스패스**의 내 클래스와 라이브러리 |

`com.example.App`을 찾을 때 애플리케이션 로더는 먼저 **위쪽(부모) 로더에게 물어보고**, 거기에 없을 때 클래스패스를 뒤져요(부모 위임). 그래서 내가 `java.lang.String`이라는 클래스를 만들어도 표준 `String`을 덮어쓸 수 없어요 → [[15-09_클래스_로더_계층과_부모_위임|15-09 클래스 로더 계층과 부모 위임]]

#### 소스 파일 실행이 하는 일

`java App.java`는 내부적으로 ① `jdk.compiler`로 메모리에서 컴파일하고 ② 그 결과를 담는 **메모리 클래스 로더**를 만들어 ③ 첫 번째 클래스의 `main`을 실행해요. 자바 22부터는 ④ 컴파일러가 모르는 클래스를 만나면 **소스 파일의 패키지에서 계산한 소스 루트**(여기서는 `src`) 아래에서 해당 `.java`를 찾아 그때 컴파일해요(JEP 458).

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | `javac`, `java`, 클래스패스 | |
| 6 | 클래스패스 와일드카드 `lib/*`(그 폴더의 모든 JAR) | |
| 9 | 모듈 경로(`--module-path`) 추가 — 클래스패스와 별개의 새 찾기 방식 | JEP 261 |
| 11 | **소스 파일 하나 바로 실행**, shebang 지원 | JEP 330 |
| 22 | **여러 소스 파일로 된 프로그램 바로 실행** | JEP 458 |
| 25 | 간결한 소스 파일과 결합: `void main()` 스크립트 | JEP 512 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`CLASSPATH` 환경 변수를 꼭 설정해야 한다"
> **사실**: 오히려 **설정하지 않는 게** 좋아요. 전역 `CLASSPATH`는 모든 자바 실행에 끼어들어 엉뚱한 클래스를 불러오게 만들어요. 필요할 때 `-cp`로 주거나, 빌드 도구가 알아서 정하게 해요. 옛 문서의 "CLASSPATH 설정" 안내는 따르지 마세요.

> [!bug] 🙅 흔한 오해: "컴파일이 성공하면 실행할 때 클래스 문제는 없다"
> **사실**: 컴파일할 때의 클래스패스와 실행할 때의 클래스패스는 **따로**예요. 실행 환경에 JAR가 빠지거나 다른 버전이 들어가면 `NoClassDefFoundError`, `NoSuchMethodError`가 실행 중에 나요 → [[20-02_클래스패스와_의존성_지옥|20-02 클래스패스와 의존성 지옥]]

### 🏭 20년차 실무 노트

- **"어느 JAR에서 왔지?"는 `-Xlog:class+load`로.** 같은 클래스가 여러 JAR에 있어 엉뚱한 버전이 쓰일 때, 이 로그 한 줄이 범인을 알려 줘요. 코드에서는 `SomeClass.class.getProtectionDomain().getCodeSource().getLocation()`으로도 확인해요.
- **현업에서는 `javac`를 직접 치지 않아요.** Maven·Gradle이 소스 경로, 클래스패스, 의존성 다운로드, JAR 만들기까지 해 줘요. 하지만 빌드가 이상할 때 결국 이 노트의 규칙(패키지 = 폴더, 클래스패스 순서)으로 돌아와서 따지게 돼요 → [[20-06_Maven_핵심|20-06 Maven 핵심]]
- **`NoClassDefFoundError`는 두 종류예요.** 하나는 이 노트처럼 클래스 파일이 **없을 때**, 다른 하나는 클래스는 있는데 **static 초기화가 한 번 실패한 뒤** 다시 쓰려 할 때(`Could not initialize class X`)예요. 후자는 첫 번째 오류(`ExceptionInInitializerError`)를 로그에서 찾아야 원인이 보여요 → [[15-08_클래스_로딩_과정|15-08 클래스 로딩 과정]]

### 🎤 면접 포인트

> [!question]- Q. `ClassNotFoundException`과 `NoClassDefFoundError`의 차이는?
> **답변 뼈대**: `ClassNotFoundException`은 `Class.forName`이나 클래스 로더로 **이름을 주고 클래스를 찾을 때** 없으면 나는 체크 예외입니다(시작 클래스를 못 찾을 때도 이 원인이 붙습니다). `NoClassDefFoundError`는 컴파일 시점에는 있던 클래스를 **실행 중에 JVM이 링크하려는데** 찾지 못하거나, 그 클래스의 초기화가 이전에 실패했을 때 나는 `Error`입니다. 보통 실행 클래스패스에서 JAR가 빠졌거나 static 초기화 실패가 원인입니다.
> **꼬리 질문** → "클래스는 언제 로드되나요?" → 처음 사용될 때 지연 로딩됩니다. 그래서 문제가 그 기능을 실제로 쓸 때 드러납니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, JDK 21.0.12): `javac -d`의 출력 구조, `java -cp`의 성공·실패 메시지, `NoClassDefFoundError`(App.java:6), `jar --create --main-class`와 `java -jar`, `-Xlog:class+load` 출력, 소스 파일 실행(25는 성공, 21은 `cannot find symbol`), shebang 스크립트와 `bad file name` 오류
- JEP 261 (Module System), JEP 330 (Launch Single-File Source-Code Programs, JDK 11), JEP 458 (Launch Multi-File Source-Code Programs, JDK 22), JEP 512
- `java` 명령 문서(Java SE 25 Tool Reference): `-jar` 사용 시 `-cp`와 `CLASSPATH`가 무시됨
