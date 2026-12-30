---
id: "08-02"
title: JDK와 IDE 준비
part: "[[08-00_개발_환경_지도]]"
type: concept
level: 1
scope: platform
platforms: [jvm]
stability: stable
prereq:
  - "[[08-01_Kotlin_Playground로_시작하기]]"
  - "[[05-01_터미널·경로·환경_변수]]"
related:
  - "[[01-04_소스_코드에서_실행까지]]"
  - "[[07-06_코틀린_플랫폼_개요]]"
  - "[[08-03_첫_Gradle_프로젝트]]"
  - "[[08-04_명령줄_컴파일과_실행]]"
aliases: [JDK, JRE, IntelliJ IDEA, Android Studio, K2 모드, Kotlin Language Server, 코틀린 IDE, 클래스 파일 버전]
examples:
  - _examples/core/src/commonMain/kotlin/core/intro/env/ClassFileVersion.kt
sources:
  - kotlin-docs:kotlin-ide
  - kotlin-docs:kotlin-lsp
  - kotlin-docs:jvm-get-started
  - kotlin-docs:whatsnew25
  - java-spec:class-file-format
  - jetbrains-blog:idea-2025-1
  - jetbrains-blog:idea-2026-2-fixes
  - jetbrains-blog:idea-lsp-1-0
  - gradle-docs:compatibility
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/intro]
---

# 08-02. JDK와 IDE 준비 — 내 컴퓨터에 부엌 차리기

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[08-01_Kotlin_Playground로_시작하기|Kotlin Playground로 시작하기]]에서 서버가 빌려주는 환경으로 코드를 실행했어요.
> **이 노트**에서는 그 환경을 내 컴퓨터에 갖춰요. **JDK가 왜 필요한지**, 어떤 버전을 받을지, **IDE**는 무엇을 해 주는지 알아봐요.
> **다음**은 [[08-03_첫_Gradle_프로젝트|첫 Gradle 프로젝트]]에서 이 환경으로 프로젝트를 만들고 실행해요.
>
> 이 노트의 목표
> 1. JVM, JDK, 코틀린 컴파일러, IDE가 각각 무슨 일을 하는지 한 문장씩 말할 수 있어요.
> 2. 내 컴퓨터에 어떤 JDK가 있는지 확인하고, 프로젝트에 맞는 버전을 고를 수 있어요.
> 3. `UnsupportedClassVersionError`를 만났을 때 원인과 고칠 곳을 말할 수 있어요.
>
> 읽는 시간 약 20분 · 회독 레벨 1

## 1. 왜 필요할까

코틀린을 배우려고 하는데 안내 글마다 "먼저 **자바** 개발 도구(JDK)를 설치하세요"라고 해요. 자바를 배우려는 것이 아닌데 왜일까요? 이 질문에 답하지 못한 채 설치를 끝내면 나중에 이런 일을 겪어요.

- 컴퓨터에 JDK가 세 개 깔려 있는데 무엇이 쓰이는지 몰라요.
- 어제까지 되던 프로그램이 다른 컴퓨터에서 `UnsupportedClassVersionError`를 내며 켜지지 않아요.
- IDE에서는 실행되는데 터미널에서는 안 돼요.

셋 다 "누가 번역하고 누가 실행하는가"를 나눠서 생각하면 풀려요.

## 2. 직관

식당을 차린다고 생각해 봐요.

| 식당 | 개발 환경 | 하는 일 |
|---|---|---|
| 가스레인지 | JVM | 불을 내서 실제로 조리(실행)해요 |
| 주방 설비 한 벌(가스레인지 + 냄비 + 계량 도구) | JDK | 조리에 필요한 것과, 만들고 살펴보는 도구가 함께 들어 있어요 |
| 외국어 레시피를 주방의 말로 옮기는 번역가 | 코틀린 컴파일러 | 코틀린을 JVM이 아는 바이트코드로 바꿔요 |
| 재료 손질을 돕고 실수를 바로 알려 주는 보조 요리사 | IDE | 자동 완성, 오류 표시, 실행 단추, 디버거를 줘요 |

번역가가 아무리 뛰어나도 가스레인지가 없으면 음식은 나오지 않아요. 코틀린을 JVM에서 실행하려면 JDK가 필요한 이유가 이것이에요. 게다가 **이 번역가 자신도 이 주방에서 일해요**. 코틀린 컴파일러도 JVM에서 도는 프로그램이거든요.

## 3. 정확한 정의

- **JVM(Java Virtual Machine)**: 바이트코드를 실행하는 프로그램이에요([[01-04_소스_코드에서_실행까지|소스 코드에서 실행까지]]).
- **JDK(Java Development Kit)**: JVM에 자바 표준 라이브러리와 개발 도구(`java`, `javac`, `javap`, 디버거 연결 기능 등)를 더한 묶음이에요. 실행에 필요한 부분만 따로 부를 때는 **JRE**라고 해요.
- **코틀린 컴파일러**: `.kt`를 `.class`(JVM 바이트코드) 등으로 번역해요. JDK에 들어 있지 않고, IDE나 Gradle이 필요할 때 가져와요.
- **IDE(통합 개발 환경)**: 편집기에 컴파일, 실행, 디버깅, 검색을 합친 프로그램이에요.
- **K2 모드**: IntelliJ IDEA가 코드를 분석할 때 컴파일러와 같은 새 분석 엔진(K2)을 쓰는 방식이에요. [2025.1부터 기본](https://blog.jetbrains.com/idea/2025/04/intellij-idea-2025-1/)이고, 예전 방식인 K1 모드는 [2026.2에서 완전히 없어졌어요](https://blog.jetbrains.com/idea/2026/07/whats-fixed-intellij-idea-2026-2/). 새로 설치했다면 따로 할 일이 없어요.

> [!tip] 🧩 비유가 깨지는 지점
> 식당에는 보통 가스레인지가 하나지만, 컴퓨터에는 JDK를 **여러 개** 둘 수 있어요. 그리고 번역할 때 쓰는 JDK와 실행할 때 쓰는 JDK가 달라도 돼요. 문제는 비유와 달리 "불의 세기"가 아니라 **버전 숫자**에서 생겨요. 번역 결과에 "Java 21 이상에서 실행하세요"라는 표시가 찍히고, 그보다 낮은 JVM은 실행을 거절해요.

## 4. 가장 작은 예제

내 컴퓨터에 JDK가 있는지부터 확인해요. 터미널에 이렇게 입력해요.

```bash
java -version
```

```text
openjdk version "21.0.12.1" 2026-08-18 LTS
```

앞의 `21`이 자바의 **주 버전**이에요. 뒤의 숫자는 보안·버그 수정 차수라 달라도 괜찮아요. `command not found`가 나오면 JDK가 없거나, 있어도 `PATH`에 없는 거예요([[05-01_터미널·경로·환경_변수|터미널·경로·환경 변수]]).

**없어도 당황하지 않아요.** IntelliJ IDEA로 시작한다면 새 프로젝트를 만드는 화면에서 바로 받을 수 있어요. 순서는 이래요.

1. [IntelliJ IDEA](https://www.jetbrains.com/idea/)를 설치하고 실행해요. 코틀린 플러그인이 들어 있어서 따로 받을 것은 없어요.
2. **File → New → Project**에서 왼쪽 목록의 **Kotlin**을 골라요.
3. **JDK** 목록을 열어 21을 골라요. 목록에 없으면 **Download JDK**를 눌러 버전 21을 받아요. 공급사(vendor)는 Eclipse Temurin, Amazon Corretto 등 무엇이든 괜찮아요.
4. **Add sample code**를 켠 채 **Create**를 눌러요.
5. `Main.kt`의 `fun main()` 왼쪽에 있는 초록색 삼각형을 눌러 실행해요.

아래 창에 글자가 나오면 준비가 끝난 거예요. 이 화면에서 고르는 나머지 항목(빌드 시스템 등)은 다음 노트에서 다뤄요.

## 5. 실행 과정 따라가기

버전이 어긋나면 어떤 일이 생기는지 따라가 봐요. Java 21용으로 번역한 프로그램을 Java 17이 깔린 서버로 옮겼어요.

```text
java.lang.UnsupportedClassVersionError: HelloKt has been compiled by a more recent version
of the Java Runtime (class file version 65.0), this version of the Java Runtime only
recognizes class file versions up to 61.0
```

| 단계 | 일어난 일 |
|---|---|
| ① 번역 | 컴파일러가 `HelloKt.class`를 만들면서 앞부분에 숫자 **65**(Java 21)를 적었어요 |
| ② 복사 | 파일을 서버로 옮겼어요. 숫자는 그대로예요 |
| ③ 실행 | Java 17의 JVM이 파일을 열어 숫자부터 확인해요. 자신이 아는 가장 큰 수는 **61**(Java 17)이에요 |
| ④ 거절 | 65는 모르는 형식이라 `main`을 시작하기도 전에 멈춰요 |

이 숫자가 **클래스 파일 주 버전**이에요. 자바 버전에 44를 더한 값이라 17은 61, 21은 65예요. 이 규칙을 코드로 적으면 이래요.

```kotlin title="ClassFileVersion.kt" snippet="_examples/core/src/commonMain/kotlin/core/intro/env/ClassFileVersion.kt#class-version"
/** `.class` 파일의 7·8번째 바이트에 든 주 버전(major version)을 읽는다. */
fun classFileMajor(bytes: List<Int>): Int {
    require(bytes.take(4) == listOf(0xCA, 0xFE, 0xBA, 0xBE)) { "클래스 파일이 아니에요" }
    return bytes[6] * 256 + bytes[7]
}

/** 주 버전 65는 Java 21이다. 둘의 차이는 44로 일정하다. */
fun requiredJava(major: Int): Int = major - 44

fun canRun(major: Int, installedJava: Int): Boolean = requiredJava(major) <= installedJava
```

`canRun(major = 65, installedJava = 17)`은 `false`, `canRun(major = 61, installedJava = 21)`은 `true`예요. **낮은 버전용으로 번역한 것은 높은 JVM에서 실행되지만, 반대는 안 돼요.** 고치는 길도 둘이에요. 서버의 자바를 21로 올리거나, 번역할 때 "Java 17용으로 만들라"고 정하는 것이에요. 뒤의 방법은 Gradle의 `jvmToolchain(17)`이나 컴파일러의 `-jvm-target 17`로 해요.

> [!info] 🖥️ JVM — [클래스 파일 형식의 버전](https://docs.oracle.com/javase/specs/jvms/se21/html/jvms-4.html)
> 클래스 파일은 `CA FE BA BE`라는 네 바이트로 시작하고, 그 뒤에 부 버전과 주 버전이 두 바이트씩 와요. JVM 명세의 표 4.1-A에 자바 버전과 주 버전의 짝이 있어요. 이 시리즈의 예제가 65로 번역된다는 것은 `ClassFileVersionJvmTest`가 실제 `.class` 파일을 읽어 확인해요.

## 6. 내부에서는

JDK는 코틀린 개발에서 **세 가지 역할**로 쓰여요. 이 셋을 섞어 생각하면 혼란스러워요.

| 역할 | 누가 정하나 | 확인하는 법 |
|---|---|---|
| ① 컴파일러와 Gradle을 **돌리는** JDK | `JAVA_HOME`, IDE의 Gradle JVM 설정 | `_examples/gradlew --version`의 `Launcher JVM`, `Daemon JVM` |
| ② 코드가 **쓸 수 있는** 자바 API의 JDK | Gradle의 `jvmToolchain(…)` | 빌드 스크립트 |
| ③ 완성된 프로그램을 **실행하는** JVM | 실행하는 컴퓨터의 `java` | 그 컴퓨터에서 `java -version` |

①에는 하한이 있어요. Gradle 9는 [실행에 JVM 17 이상](https://docs.gradle.org/current/userguide/compatibility.html)을 요구해요. 코틀린 컴파일러도 [2.5.0부터](https://kotlinlang.org/docs/whatsnew25.html) JDK 17 이상에서 돌려요. 더 낮은 JDK로 돌리면 오류가 나고, 잠시 피하는 옵션도 2.5.20에서 사라질 예정이에요. 그래서 **개발용 JDK로 8이나 11을 새로 고를 이유는 거의 없어요.** ③이 Java 8이어야 하는 프로젝트라도, 21로 개발하면서 결과물만 8용으로 만들 수 있어요.

IDE도 하는 일이 둘로 나뉘어요. 글자를 치는 동안 빨간 줄을 긋는 것은 IDE 안의 **분석기**이고, 실행 단추를 눌렀을 때 번역하는 것은 프로젝트에 적힌 **코틀린 컴파일러**예요. 둘의 버전이 크게 다르면 "IDE에는 빨간 줄이 있는데 빌드는 성공"하는 일이 생겨요. 이때 기준은 빌드 결과이고, IDE를 업데이트하면 대개 맞춰져요.

## 7. 다른 개념과의 관계

- **[[01-04_소스_코드에서_실행까지|소스 코드에서 실행까지]]**: 번역과 실행이 나뉜다는 큰 그림이에요. 이 노트의 ①~③은 그 그림에서 JDK가 서는 자리예요.
- **[[07-06_코틀린_플랫폼_개요|코틀린 플랫폼 개요]]**: 브라우저용(JS·Wasm)이나 네이티브 프로그램은 실행할 때 JVM이 필요 없어요. 그래도 컴파일러와 Gradle은 JVM에서 돌기 때문에 개발할 때는 JDK가 필요해요.
- **[[08-04_명령줄_컴파일과_실행|명령줄 컴파일과 실행]]**: IDE가 대신해 주던 번역과 실행을 손으로 해 봐요.

## 8. 실전 판단 기준과 대안

**어떤 편집기를 쓸까** (2026년 12월 24일 확인, [공식 안내](https://kotlinlang.org/docs/kotlin-ide.html))

| 도구 | 코틀린 지원 | 이럴 때 |
|---|---|---|
| IntelliJ IDEA | JetBrains 공식. 플러그인이 함께 들어 있어요 | 처음 배울 때, 서버·콘솔 프로그램. **이 시리즈의 기본 선택**이에요 |
| Android Studio | 공식. IntelliJ IDEA를 바탕으로 해요 | 안드로이드 앱을 만들 때 |
| VS Code + Kotlin by JetBrains 확장 | 공식이지만 **Alpha**. 무료 | 이미 VS Code에 익숙하고 바뀌는 것을 감수할 때 |
| VS Code + Java and Kotlin by IntelliJ IDEA 확장 | [공식. 1.0 정식](https://blog.jetbrains.com/idea/2026/10/intellij-idea-s-java-and-kotlin-for-cursor-and-vs-code-hits-1-0/). 30일 뒤에는 구독이 필요해요 | 자바와 섞인 회사 프로젝트를 VS Code에서 열 때 |
| 그 밖의 편집기 | 커뮤니티 지원 또는 언어 서버 연결 | 그 편집기를 꼭 써야 할 때 |

> [!warning] 🧪 Alpha · 2.5.0 기준 — [Kotlin Language Server](https://kotlinlang.org/docs/kotlin-lsp.html)
> 무료 확장이 쓰는 언어 서버는 Alpha 단계예요. Gradle과 Maven을 쓰는 JVM 프로젝트를 지원하고, 멀티플랫폼 지원은 개발 중이에요. 공식 문서도 가장 좋은 개발 경험은 IntelliJ IDEA와 Android Studio라고 안내해요. 편집기를 고르는 이야기는 [[52-02_Android_Studio와_VS_Code|Android Studio와 VS Code]]에서 이어져요.

**어떤 JDK를 쓸까**

| 상황 | 권장 | 이유 |
|---|---|---|
| 처음 배움, 새 프로젝트 | 21 | 장기 지원(LTS) 버전이고 이 시리즈의 기준이에요 |
| 팀 프로젝트에 들어감 | 빌드 스크립트의 `jvmToolchain` 값 | 팀이 이미 정해 둔 답이에요 |
| 더 새로운 LTS(25)를 쓰고 싶음 | Gradle·코틀린·라이브러리가 지원하는지 확인한 뒤 | 도구가 새 자바를 늦게 지원하는 경우가 있어요 |
| 공급사를 모르겠음 | 아무 OpenJDK 배포판 | 같은 OpenJDK 소스에서 나와서 배우는 데 차이가 없어요. 회사에서는 지원 정책을 확인해요 |

## 9. 흔한 오해와 실패 사례

**오해 1 — "자바를 알아야 코틀린을 쓸 수 있다."** JDK는 실행 환경으로 필요한 것이지 자바 문법을 알아야 한다는 뜻이 아니에요. 자바 코드를 한 줄도 쓰지 않고 프로그램을 만들 수 있어요.

**오해 2 — "JDK는 높을수록 좋으니 가장 새것을 받는다."** 번역한 결과를 돌릴 곳이 그 버전을 지원해야 해요. 5절의 실패가 바로 "내 컴퓨터가 서버보다 새것"이라서 생긴 일이에요.

**오해 3 — "새 JDK를 설치했으니 이제 그것이 쓰인다."** 터미널은 `PATH`와 `JAVA_HOME`, IDE는 프로젝트 설정, Gradle은 `jvmToolchain`을 봐요. 설치만으로 이 셋이 바뀌지는 않아요. 무엇이 쓰이는지는 추측하지 말고 6절의 표대로 **물어봐서** 확인해요.

> [!warning] ⚠️ 함정
> **도구가 없는데 "버전이 안 맞는다"고 오해하기 쉬워요.** IDE가 `Project JDK is not defined`라고 하면 버전 문제가 아니라 아무 JDK도 고르지 않은 상태예요. **File → Project Structure → Project → SDK**에서 21을 고르면 돼요. 반대로 `UnsupportedClassVersionError`는 JDK가 **있지만 낮은** 경우예요. 이때 다시 설치하기 전에 `java -version`으로 어떤 것이 실행됐는지부터 봐요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: IDE는 메모리를 많이 써요. 큰 프로젝트에서 느리면 쓰지 않는 플러그인을 끄고, 다른 프로젝트 창을 닫아요.
- **안전성**: JDK와 IDE는 공식 배포처나 IDE의 다운로드 기능으로 받아요. 처음 여는 프로젝트를 "신뢰(Trust)"할지 묻는 창이 뜨면, 출처를 모르는 코드는 신뢰하지 않은 채 열어요. 빌드 스크립트는 여는 것만으로도 실행될 수 있는 **코드**이기 때문이에요.
- **유지보수**: "내 컴퓨터에는 21이 깔려 있다"를 믿지 말고 빌드 스크립트에 `jvmToolchain(21)`을 적어요. 그러면 다른 사람의 컴퓨터와 CI에서도 같은 버전을 써요. 서버에 어떤 자바가 있는지도 프로젝트 문서에 적어 둬요.

## 11. 확인 문제

1. 코틀린으로 브라우저용 프로그램만 만들 거예요. 실행하는 사람의 컴퓨터에 JDK가 필요할까요? 개발하는 내 컴퓨터에는요?
2. `class file version 61.0 … only recognizes class file versions up to 55.0`이라는 오류를 봤어요. 번역한 자바 버전과 실행한 자바 버전은 각각 얼마인가요?
3. `java -version`은 17을 보여 주는데 Gradle로 만든 프로그램은 Java 21용이에요. 어떻게 이런 일이 가능할까요?
4. IDE에는 빨간 줄이 있는데 Gradle 빌드는 성공해요. 무엇을 믿고, 무엇을 해 볼까요?

> [!example]- 🧩 정답과 해설
> 1. 실행하는 사람에게는 필요 없어요. 브라우저가 실행하니까요. 개발하는 컴퓨터에는 필요해요. 코틀린 컴파일러와 Gradle이 JVM에서 돌기 때문이에요.
> 2. 61 − 44 = **17**로 번역했고, 55 − 44 = **11**에서 실행했어요. 실행하는 쪽을 17 이상으로 올리거나 11용으로 번역해야 해요.
> 3. 6절의 역할이 달라서예요. 터미널의 `java`는 17이지만, Gradle은 `jvmToolchain(21)`을 보고 컴퓨터에 있는 다른 JDK 21을 찾아(또는 내려받아) 번역해요. 다만 이 결과물을 그 터미널의 `java`로 실행하면 5절의 오류가 나요.
> 4. 빌드 결과를 믿어요. 실제 프로그램을 만드는 것은 프로젝트에 적힌 컴파일러예요. IDE를 업데이트하거나 Gradle 프로젝트를 다시 불러오면(Reload) 대개 사라져요.

## 12. 핵심 정리

코틀린을 JVM에서 실행하려면 실행기인 JVM이 필요하고, JDK는 그 JVM에 표준 라이브러리와 개발 도구를 더한 묶음이에요. 코틀린 컴파일러와 Gradle도 JVM에서 돌기 때문에 다른 플랫폼용으로 개발할 때도 JDK를 갖춰요. 번역 결과에는 필요한 자바 버전이 숫자로 찍히므로, 낮은 버전용은 높은 JVM에서 실행되지만 반대는 `UnsupportedClassVersionError`로 실패해요. 처음이라면 IntelliJ IDEA와 JDK 21로 시작하고, 버전은 빌드 스크립트에 적어 모두가 같은 것을 쓰게 해요. 문제가 생기면 "컴파일러를 돌리는 JDK, 코드가 쓰는 JDK, 프로그램을 실행하는 JVM" 중 어느 것의 이야기인지부터 나눠요.

## 이 개념이 쓰이는 코틀린 노트

- [[08-03_첫_Gradle_프로젝트]] — `jvmToolchain(21)`을 적는 자리
- [[08-04_명령줄_컴파일과_실행]] — `java`로 직접 실행하고 `-jvm-target` 바꿔 보기
- [[09-01_프로그램의_기본_구조]] — IDE에서 실행할 첫 프로그램
- [[52-01_IntelliJ_IDEA_활용]] — 이름 바꾸기, 빠른 수정, 바이트코드 창
