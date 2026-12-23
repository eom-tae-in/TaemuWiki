---
id: "08-03"
title: 첫 Gradle 프로젝트
part: "[[08-00_개발_환경_지도]]"
type: concept
level: 1
scope: platform
platforms: [jvm]
stability: stable
prereq:
  - "[[08-02_JDK와_IDE_준비]]"
  - "[[05-03_빌드와_의존성_기초]]"
related:
  - "[[08-04_명령줄_컴파일과_실행]]"
  - "[[08-06_예제_저장소와_실습_활용법]]"
  - "[[09-01_프로그램의_기본_구조]]"
  - "[[49-01_테스트_기초]]"
aliases: [코틀린 Gradle 프로젝트 만들기, build.gradle.kts 읽기, 첫 코틀린 프로젝트, mainClass]
examples:
  - _examples/first-project/build.gradle.kts
  - _examples/first-project/settings.gradle.kts
  - _examples/first-project/src/main/kotlin/Main.kt
  - _examples/first-project/src/test/kotlin/MainTest.kt
sources:
  - kotlin-docs:jvm-get-started
  - kotlin-docs:jvm-gradle-project
  - kotlin-docs:gradle-configure-project
  - gradle-docs:gradle-basics
  - gradle-docs:wrapper-basics
  - gradle-docs:application-plugin
checked_kotlin: "2.4.21"
checked_on: 2026-12-23
status: review
tags: [kotlin/intro]
---

# 08-03. 첫 Gradle 프로젝트 — 폴더 하나에 담긴 약속 읽기

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[05-03_빌드와_의존성_기초|빌드와 의존성 기초]]에서 빌드 도구가 하는 일을 배웠고, [[08-02_JDK와_IDE_준비|JDK와 IDE 준비]]에서 도구를 갖췄어요.
> **이 노트**에서는 실제로 프로젝트를 만들고 실행하고 테스트해요. 그리고 자동으로 생긴 파일을 **한 줄씩 읽어서**, 문제가 생겼을 때 어느 파일을 볼지 알아둬요.
> **다음**은 [[08-04_명령줄_컴파일과_실행|명령줄 컴파일과 실행]]에서 Gradle이 뒤에서 하던 일을 직접 해 봐요.
>
> 이 노트의 목표
> 1. IntelliJ IDEA로 Gradle 프로젝트를 만들고, IDE와 터미널 양쪽에서 실행할 수 있어요.
> 2. 생성된 파일 각각의 역할을 한 문장으로 말할 수 있어요.
> 3. `ClassNotFoundException: Main` 같은 첫 실패를 보고 고칠 줄을 찾을 수 있어요.
>
> 읽는 시간 약 20분 · 회독 레벨 1

## 1. 왜 필요할까

코틀린 파일 하나는 Playground나 명령줄로도 실행할 수 있어요. 그런데 프로그램이 조금만 자라도 이런 질문이 생겨요.

- 파일이 열 개가 되면 어떤 순서로 번역하지?
- 테스트는 어디에 두고 어떻게 한꺼번에 돌리지?
- 친구의 컴퓨터에서도 같은 코틀린 버전으로 빌드되게 하려면?

프로젝트는 이 답을 **파일로 적어 둔 폴더**예요. 처음 만들면 내가 쓰지 않은 파일이 열 개 가까이 생겨서 겁이 나는데, 하나씩 보면 "무엇으로, 무엇을, 어떻게"를 적은 짧은 메모예요.

## 2. 직관

이사 간 집에 붙어 있는 안내문을 떠올려 봐요.

| 집 | 프로젝트 | 답하는 질문 |
|---|---|---|
| 현관 문패 | `settings.gradle.kts` | 이 집의 이름은? 방(모듈)은 몇 개? |
| 관리 규약 | `build.gradle.kts` | 어떤 도구와 재료를 쓰고, 어떤 규칙으로 만드나? |
| 공구함과 "이 공구를 쓰세요" 쪽지 | `gradlew`, `gradle/wrapper/` | 어떤 버전의 Gradle로 빌드하나? |
| 거실 | `src/main/kotlin` | 실제로 쓰는 코드는? |
| 점검표 | `src/test/kotlin` | 제대로 작동하는지 어떻게 확인하나? |
| 쓰레기통 | `build/` | 만들면서 나온 결과물. 비워도 다시 생겨요 |

다른 사람이 만든 프로젝트를 열었을 때도 순서는 같아요. 문패를 보고, 규약을 읽고, 거실로 들어가요.

## 3. 정확한 정의

- **Gradle 프로젝트**: `settings.gradle.kts`가 있는 폴더와 그 안의 빌드 스크립트, 소스를 묶은 단위예요.
- **빌드 스크립트(`build.gradle.kts`)**: 프로젝트를 어떻게 만들지 적은 파일이에요. 확장자 `.kts`는 코틀린 **스크립트**라는 뜻이고, 여기 적힌 것도 진짜 코틀린 코드예요.
- **플러그인(plugin)**: Gradle에 할 일을 더해 주는 부품이에요. `kotlin("jvm")`은 코틀린 번역을, `application`은 실행(`run`)을 더해요.
- **소스셋(source set)**: 함께 번역되는 소스 묶음이에요. 기본으로 `main`(제품 코드)과 `test`(테스트 코드)가 있고, `test`는 `main`을 볼 수 있지만 반대는 안 돼요.
- **래퍼(wrapper)**: 정해진 버전의 Gradle을 내려받아 실행해 주는 `gradlew` 스크립트예요. 그래서 Gradle을 따로 설치하지 않아요([[05-03_빌드와_의존성_기초|빌드와 의존성 기초]]).

> [!tip] 🧩 비유가 깨지는 지점
> 집의 안내문은 읽는 사람이 어겨도 집이 무너지지 않지만, 빌드 스크립트는 **그대로 실행되는 명령**이에요. 폴더 이름도 장식이 아니에요. `src/main/kotlin`을 `src/main/code`로 바꾸면 Gradle은 그 안의 파일을 찾지 못하고, 오류도 없이 "번역할 것이 없음"으로 넘어가요.

## 4. 가장 작은 예제

**IntelliJ IDEA에서 만들기**

1. **File → New → Project**에서 **Kotlin**을 골라요.
2. 이름을 `first-project`로 적어요.
3. **Build system**은 **Gradle**, **Gradle DSL**은 **Kotlin**을 골라요.
4. **JDK**는 21을 고르고, **Add sample code**를 켠 다음 **Create**를 눌러요.

처음에는 Gradle과 코틀린 컴파일러를 내려받느라 몇 분 걸려요. 아래쪽 진행 막대가 끝날 때까지 기다린 뒤, `Main.kt`를 열어 내용을 이렇게 바꿔요.

```kotlin title="Main.kt" snippet="_examples/first-project/src/main/kotlin/Main.kt#main"
fun greeting(name: String): String = "안녕, $name!"

fun main(args: Array<String>) {
    val name = args.firstOrNull() ?: "코틀린"
    println(greeting(name))
}
```

`fun main` 옆의 초록색 삼각형을 누르면 `안녕, 코틀린!`이 나와요. `args`는 실행할 때 넘겨받는 글자들이고, 아무것도 넘기지 않으면 `?:` 오른쪽의 `"코틀린"`을 써요.

**터미널에서 실행하기.** 프로젝트 폴더에서 이렇게 해요. 이 방법을 쓰려면 5절의 `application` 플러그인이 필요해요.

```bash
./gradlew run
```

```bash
./gradlew run --args="민지"
```

두 번째 명령은 `안녕, 민지!`를 출력해요. Windows의 명령 프롬프트에서는 `./gradlew` 대신 `gradlew.bat`을 써요.

> [!tip] 📁 완성된 폴더가 시리즈 안에 있어요
> `_examples/first-project` 폴더에 이 노트의 프로젝트가 통째로 있어요. 시리즈 폴더에서 `_examples/gradlew -p _examples/first-project run`으로 바로 실행돼요. 직접 만든 것이 안 될 때 비교해 보세요.

## 5. 실행 과정 따라가기

`build.gradle.kts`를 위에서부터 읽어요. IDE가 만들어 준 파일과 순서나 버전은 조금 달라도 뼈대는 같아요.

```kotlin title="build.gradle.kts" snippet="_examples/first-project/build.gradle.kts#plugins"
plugins {
    kotlin("jvm") version "2.4.21" // 코틀린 코드를 JVM용으로 컴파일하는 플러그인과 그 버전
    application                    // run 태스크를 더하는 Gradle 기본 플러그인
}
```

**① 어떤 도구를 쓰나.** 코틀린 버전이 여기 한 곳에 적혀요. 버전을 올릴 때도 이 줄을 고쳐요. `application`은 IDE의 삼각형만 쓴다면 없어도 되지만, 터미널에서 `run`을 하려면 필요해요.

```kotlin title="build.gradle.kts" snippet="_examples/first-project/build.gradle.kts#dependencies"
repositories {
    mavenCentral() // 라이브러리를 내려받을 곳
}

dependencies {
    testImplementation(kotlin("test")) // 테스트 코드에서만 쓰는 라이브러리
}
```

**② 무슨 재료를, 어디서 가져오나.** 표준 라이브러리(`kotlin-stdlib`)는 적지 않아도 플러그인이 넣어 줘요. `testImplementation`은 "테스트 코드에서만"이라는 뜻이라 완성된 프로그램에는 들어가지 않아요.

```kotlin title="build.gradle.kts" snippet="_examples/first-project/build.gradle.kts#settings"
kotlin {
    jvmToolchain(21) // 컴파일과 실행에 쓸 JDK 버전
}

application {
    mainClass = "MainKt" // run이 시작할 main 함수가 들어 있는 클래스
}

tasks.test {
    useJUnitPlatform() // 테스트를 JUnit 5 이상의 방식으로 실행
}
```

**③ 세부 규칙.** `mainClass`의 `MainKt`는 오타가 아니에요. `Main.kt`의 최상위 함수들은 JVM에서 `MainKt`라는 클래스에 담기거든요. 파일 이름이 `App.kt`라면 `AppKt`, 파일 맨 위에 `package shop`이 있다면 `shop.AppKt`가 돼요.

이제 `./gradlew run`을 입력하면 Gradle은 필요한 일을 순서대로 해요.

| 순서 | 태스크 | 하는 일 |
|---|---|---|
| 1 | (준비) | `settings.gradle.kts`와 `build.gradle.kts`를 실행해 할 일 목록을 만들어요 |
| 2 | `compileKotlin` | `src/main/kotlin`을 번역해 `build/classes/`에 넣어요 |
| 3 | `classes` | 실행에 필요한 파일이 모였는지 묶어 확인해요 |
| 4 | `run` | JVM을 띄워 `MainKt`의 `main`을 불러요 |

한 번 더 `run`을 하면 2번 옆에 `UP-TO-DATE`가 붙어요. 소스가 그대로라 번역을 건너뛰었다는 뜻이에요.

## 6. 내부에서는

**테스트는 다른 소스셋에 있어요.** 점검표도 같은 언어로 써요.

```kotlin title="MainTest.kt" snippet="_examples/first-project/src/test/kotlin/MainTest.kt#test"
import kotlin.test.Test
import kotlin.test.assertEquals

class MainTest {
    @Test
    fun `이름을 넣어 인사한다`() {
        assertEquals("안녕, 민지!", greeting("민지"))
    }
}
```

`./gradlew test`는 `main`을 번역하고, 그 결과를 재료로 `test`를 번역한 다음, `@Test`가 붙은 함수를 하나씩 불러요. 기대와 다르면 이렇게 알려 줘요. 아래는 기대값에서 쉼표를 빼 일부러 실패시킨 결과예요.

```text
MainTest > 이름을 넣어 인사한다() FAILED
    org.opentest4j.AssertionFailedError at MainTest.kt:8

1 test completed, 1 failed
```

이 짧은 글에는 "무엇이 어떻게 달랐는지"가 없어요. 이어서 나오는 `There were failing tests. See the report at: …/index.html`의 보고서를 열면 기대값과 실제 값이 나와요. IDE에서 실행하면 두 값을 나란히 보여 줘요.

**`.gradle/`과 `build/`는 만들어진 것이에요.** 지워도 다시 생기니 Git에 넣지 않아요. 반대로 `gradlew`, `gradlew.bat`, `gradle/wrapper/`는 **꼭 넣어요**. 이것이 있어야 저장소를 받은 사람이 아무것도 설치하지 않고 같은 Gradle로 빌드해요. IDE가 만들어 주는 `.gitignore`가 이 구분을 이미 해 둬요.

**`settings.gradle.kts`는 문패예요.**

```kotlin title="settings.gradle.kts" snippet="_examples/first-project/settings.gradle.kts#all"
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0" // 없는 JDK를 내려받는 방법
}

rootProject.name = "first-project"
```

`rootProject.name`이 프로젝트 이름이고, 위의 플러그인은 `jvmToolchain(21)`에 맞는 JDK가 컴퓨터에 없을 때 내려받을 곳을 알려 줘요. 모듈이 여러 개가 되면 여기에 `include(…)`가 늘어나요.

## 7. 다른 개념과의 관계

- **[[05-03_빌드와_의존성_기초|빌드와 의존성 기초]]**: 태스크, 의존성, 버전 충돌의 원리예요. 이 노트는 그 원리를 실제 파일에서 확인해요.
- **[[08-04_명령줄_컴파일과_실행|명령줄 컴파일과 실행]]**: `compileKotlin`과 `run`이 하는 일을 `kotlinc`와 `java`로 직접 해요.
- **[[09-01_프로그램의_기본_구조|프로그램의 기본 구조]]**: `main`, 패키지, 최상위 함수의 정확한 규칙이에요.
- **[[49-01_테스트_기초|테스트 기초]]**: `@Test`와 `assertEquals`로 무엇을 어떻게 검사할지 다뤄요.

## 8. 실전 판단 기준과 대안

| 상황 | 권장 | 이유 |
|---|---|---|
| 처음 만드는 콘솔 프로그램 | IntelliJ IDEA + Gradle(Kotlin DSL) | 테스트·라이브러리까지 그대로 자라요 |
| 의존성 없이 문법만 연습 | IntelliJ 빌드 시스템 또는 Playground | 내려받을 것이 없어 바로 시작해요. 대신 터미널과 CI에서 빌드하기는 어려워요 |
| IDE 없이 만들기 | `gradle init`의 `kotlin-application` | 터미널에서 질문에 답하면 폴더가 생겨요. Gradle이 먼저 설치돼 있어야 해요 |
| 회사가 Maven을 씀 | 새 프로젝트 화면에서 Maven | 코틀린은 Maven도 지원해요. 팀의 도구에 맞춰요 |
| 안드로이드·서버 프로젝트 | Android Studio, Spring Initializr 등의 생성기 | 필요한 플러그인과 버전의 짝을 맞춰 줘요 |

생성기로 만든 프로젝트는 만든 날의 버전을 담고 있어요. 이 시리즈의 결과와 맞춰 보고 싶다면 `kotlin("jvm") version`을 `2.4.21`로 바꿔요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "IDE에서 되면 터미널에서도 된다."** IDE의 삼각형은 열린 파일의 `main`을 직접 골라 실행하지만, `./gradlew run`은 `mainClass`에 적힌 것을 실행해요. 파일 이름을 바꾸면 IDE에서는 계속 되고 터미널에서만 실패해요.

**오해 2 — "빌드 스크립트는 복사해 붙이는 주문이다."** 코틀린 코드라서 IDE에서 `jvmToolchain`에 커서를 두고 선언으로 이동하거나 문서를 볼 수 있어요. 모르는 줄은 지우고 빌드해 보면 역할이 드러나요. Git에 커밋해 뒀다면 되돌리기도 쉬워요.

**오해 3 — "`build` 폴더의 JAR을 `java -jar`로 실행하면 된다."** 기본 JAR에는 시작 클래스 표시도, 코틀린 표준 라이브러리도 들어 있지 않아요. 나눠 줄 프로그램이 필요하면 `./gradlew installDist`를 써요. `build/install/`에 실행 스크립트와 필요한 라이브러리가 함께 모여요.

> [!warning] ⚠️ 함정
> **`mainClass`를 `"Main"`으로 적으면 이렇게 실패해요.**
>
> ```text
> > Task :run FAILED
> java.lang.ClassNotFoundException: Main
> ```
>
> 파일을 못 찾은 것이 아니라 `Main`이라는 **클래스**가 없는 거예요. `Main.kt`에 있는 최상위 `main`은 `MainKt`에 들어 있어요. 이 오류를 보면 소스보다 `build.gradle.kts`의 `mainClass`를 먼저 확인해요.

또 하나 자주 만나는 실패는 `repositories` 블록이 빠졌을 때예요. `Cannot resolve external dependency org.jetbrains.kotlin:kotlin-stdlib:2.4.21 because no repositories are defined.`라고 나와요. 내가 적지 않은 `kotlin-stdlib`가 언급되어 당황스럽지만, 플러그인이 넣은 표준 라이브러리를 받을 곳이 없다는 뜻이에요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 첫 빌드는 도구를 내려받아 느려요. 두 번째부터는 Gradle이 뒤에 남겨 둔 프로세스(데몬)와 이전 결과를 다시 써서 빨라져요. 느리다고 매번 `clean`을 붙이면 이 이점이 사라져요.
- **안전성**: 빌드 스크립트와 플러그인은 내 컴퓨터에서 실행되는 코드예요. 모르는 저장소를 받았다면 `build.gradle.kts`와 `settings.gradle.kts`부터 읽어요. API 키나 비밀번호는 빌드 스크립트에 적지 않아요.
- **유지보수**: 버전은 한 곳에만 적어요. 모듈이 늘어나면 버전 카탈로그(`gradle/libs.versions.toml`)로 모으는 것이 다음 단계예요. 이 시리즈의 `_examples`도 그 방식을 써요.

## 11. 확인 문제

1. `Main.kt`를 `Greeting.kt`로 바꾸고 맨 위에 `package hello`를 넣었어요. `mainClass`는 무엇으로 바꿔야 할까요?
2. 테스트에서는 `greeting("민지")`를 부를 수 있는데, `Main.kt`에서 `MainTest()`를 만들려고 하면 이름을 찾지 못해요. 왜일까요?
3. 친구가 저장소를 받아 `./gradlew run`을 했더니 `no such file or directory: ./gradlew`라고 해요. 나는 무엇을 빠뜨렸을까요?
4. `./gradlew run`을 두 번 연달아 실행했더니 두 번째에는 `compileKotlin UP-TO-DATE`가 나왔어요. 그런데 `안녕, 코틀린!`은 또 출력됐어요. 왜 `run`은 건너뛰지 않았을까요?

> [!example]- 🧩 정답과 해설
> 1. `"hello.GreetingKt"`예요. 패키지 이름, 점, 파일 이름에 `Kt`를 붙인 이름이에요.
> 2. 소스셋의 방향 때문이에요. `test`는 `main`의 결과를 재료로 번역되지만, `main`은 `test`를 몰라요. 제품 코드가 테스트에 기대지 않게 하려는 규칙이에요.
> 3. 래퍼 파일(`gradlew`, `gradlew.bat`, `gradle/wrapper/`)을 커밋하지 않았어요. 이 파일들은 만들어진 결과물이 아니라 소스와 함께 두는 도구예요.
> 4. `compileKotlin`은 "파일을 만드는" 태스크라 입력과 결과가 그대로면 건너뛰어도 돼요. `run`은 "실행하는 것 자체"가 목적이라 건너뛸 결과물이 없어요.

## 12. 핵심 정리

Gradle 프로젝트는 "무엇으로, 무엇을, 어떻게 만들지"를 파일로 적어 둔 폴더예요. `settings.gradle.kts`는 이름과 모듈을, `build.gradle.kts`는 플러그인·의존성·세부 규칙을 적고, 코드는 `src/main/kotlin`, 테스트는 `src/test/kotlin`에 둬요. `./gradlew run`은 번역한 뒤 `mainClass`를 실행하고, `Main.kt`의 최상위 `main`은 `MainKt` 클래스에 들어 있어요. 래퍼 파일은 Git에 넣고 `build/`와 `.gradle/`은 넣지 않아요. IDE에서는 되는데 터미널에서 안 되면 `mainClass`부터 확인해요.

## 이 개념이 쓰이는 코틀린 노트

- [[08-04_명령줄_컴파일과_실행]] — 같은 일을 손으로 해 보기
- [[08-06_예제_저장소와_실습_활용법]] — 여러 모듈로 된 이 시리즈의 빌드
- [[09-01_프로그램의_기본_구조]] — `MainKt`라는 이름이 생기는 이유
- [[49-01_테스트_기초]] — `src/test/kotlin`에 무엇을 쓸까
