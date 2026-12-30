---
id: "40-09"
title: jvmTarget과 툴체인
part: "[[40-00_Kotlin_JVM과_자바_상호운용_지도]]"
type: concept
level: 3
scope: platform
platforms: [jvm]
stability: stable
prereq:
  - "[[40-01_JVM_기초]]"
  - "[[46-04_Kotlin_Gradle_플러그인(KGP)]]"
related:
  - "[[40-05_자바에서_코틀린_호출하기]]"
  - "[[40-10_JVM_백엔드_코드_생성(심화)]]"
  - "[[57-03_코틀린_버전_업그레이드]]"
aliases: [jvmTarget, Xjdk-release, UnsupportedClassVersionError, 자바 버전 고르기]
examples:
  - _examples/java-interop/src/main/kotlin/interop/jvm/Workers.kt
  - _examples/java-interop/src/compileErrors/kotlin/interop/JdkApiRules.kt
  - _examples/java-interop/src/compileErrors/kotlin/interop/RecordRules.kt
sources:
  - kotlin-docs:gradle-configure-project
  - kotlin-docs:compiler-reference
  - kotlin-docs:jvm-records
  - kotlin-docs:whatsnew25
  - java-spec:class-file-format
  - openjdk:jep-444
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/jvm]
---

# 40-09. jvmTarget과 툴체인 — 읽을 수 있는 파일과 쓸 수 있는 함수

> **한 줄 요약**: `jvmTarget`은 **클래스 파일의 모양**만 정하고 **어떤 자바 함수가 보이는지**는 툴체인이 정하니, 낮은 JVM에서도 돌리려면 둘을 함께 낮춰야 해요.

![[40-09_numbers.svg]]

- 서버처럼 내가 실행하는 프로그램은 **셋을 같은 숫자로** 맞춰요.
- 남이 쓰는 라이브러리는 `jvmTarget`과 `-Xjdk-release`를 함께 낮춰요.
- 코틀린 문법의 대부분은 `jvmTarget`과 관계없이 쓸 수 있어요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[46-04_Kotlin_Gradle_플러그인(KGP)|Kotlin Gradle 플러그인]]에서 `jvmToolchain`과 `jvmTarget`을 적는 자리를 봤어요.
> **이 노트**는 두 숫자가 어긋날 때 생기는 일을 직접 일으켜 보고, 숫자를 고르는 기준을 세워요.
> **다음**은 `jvmTarget`에 따라 달라지는 바이트코드를 여는 [[40-10_JVM_백엔드_코드_생성(심화)|JVM 백엔드 코드 생성]]이에요.
>
> 이 노트의 목표
> 1. `UnsupportedClassVersionError`와 `NoSuchMethodError`의 까닭을 구별할 수 있어요.
> 2. 앱과 라이브러리에 맞는 숫자를 고를 수 있어요.
> 3. 자바의 레코드, `sealed`, 가상 스레드를 코틀린에서 쓰는 조건을 말할 수 있어요.
>
> 읽는 시간 약 17분 · 회독 레벨 3

## 1. 왜 필요할까

내 컴퓨터에는 JDK 21이 있고 서버에는 JVM 17이 있어요. "그럼 `jvmTarget`을 17로 적으면 되겠네" 하고 빌드했어요. 테스트도 통과했어요.

그런데 서버에서 어떤 단추를 누를 때만 `NoSuchMethodError`가 나요. 분명히 17로 맞췄는데 왜 그럴까요?

## 2. 직관

외국에 보낼 편지를 쓴다고 생각해요.

- **편지지의 크기**: 받는 나라의 우편함에 들어가야 해요. `jvmTarget`이에요.
- **편지에 적은 가게 이름**: 받는 나라에 그 가게가 있어야 찾아가요. 자바의 함수가 이것이에요.

편지지를 작게 접어도, 적힌 가게가 그 나라에 없으면 소용없어요. 우편함은 가게 이름까지 검사하지 않아요.

> [!tip] 🧩 비유가 깨지는 지점
> 편지는 받는 사람이 끝까지 읽어 봐야 문제를 알아요. JVM도 비슷해서, 없는 함수를 부르는 **그 줄에 닿을 때** 멈춰요. 다만 컴파일러에게 "그 나라의 가게만 보여 줘"라고 부탁하면 쓰는 동안 막을 수 있어요.

## 3. 정확한 정의

| 말 | 정하는 것 | 적는 곳 |
|---|---|---|
| **툴체인** | 컴파일과 테스트에 쓸 JDK. 보이는 자바 함수도 따라와요 | `jvmToolchain(21)` |
| **`jvmTarget`** | 만들 클래스 파일의 버전 | `compilerOptions` |
| **`-Xjdk-release`** | 보이는 자바 함수와 클래스 파일의 버전을 **함께** | `freeCompilerArgs` |

클래스 파일에는 버전 숫자가 적혀 있어요. 자바 17은 61, 21은 65, 25는 69예요. JVM은 자기보다 큰 숫자의 파일을 읽지 않아요.

> [!quote] 📜 명세 — [자바 가상 머신 명세 4.1](https://docs.oracle.com/javase/specs/jvms/se21/html/jvms-4.html)
> 자바 21의 JVM은 주 버전 45부터 65까지의 클래스 파일을 읽어요.

Kotlin 2.5.0의 `jvmTarget`은 1.8과 9부터 28까지예요. 명령줄에서 아무것도 안 적으면 1.8이고, Gradle에서는 툴체인의 숫자를 따라가요.

## 4. 가장 작은 예제

**코드: 가벼운 스레드를 하나 켜요. 자바 21에서 생긴 함수예요.**

```kotlin title="Workers.kt" snippet="_examples/java-interop/src/main/kotlin/interop/jvm/Workers.kt#worker"
fun startWorker(work: () -> Unit): Thread = Thread.ofVirtual().start(work)
```

JDK 21로 컴파일하되 `jvmTarget`만 17로 낮췄어요. 오류 없이 컴파일돼요. JVM 17에서 실행했어요.

**결과: 파일은 읽었지만 함수가 없어요.**

```text fragment
java.lang.NoSuchMethodError: 'java.lang.Thread$Builder$OfVirtual java.lang.Thread.ofVirtual()'
```

이번에는 `jvmTarget`을 21로 두고 JVM 17에서 실행했어요.

**결과: 파일을 읽지도 못해요.**

```text fragment
java.lang.UnsupportedClassVersionError: … (class file version 65.0), this version of the
Java Runtime only recognizes class file versions up to 61.0
```

![[40-09_failures.svg]]

1절의 문제가 왼쪽이 아니라 오른쪽이었어요. 테스트가 JDK 21에서 돌았으니 못 잡은 거예요.

## 5. 실행 과정 따라가기

보이는 함수까지 17로 낮춰 볼게요. 옵션 하나면 돼요.

```kotlin fragment
kotlin { compilerOptions { jvmTarget = JvmTarget.JVM_17; freeCompilerArgs.add("-Xjdk-release=17") } }
```

**코드: 같은 함수가 이제 컴파일되지 않아요.**

```kotlin title="JdkApiRules.kt" snippet="_examples/java-interop/src/compileErrors/kotlin/interop/JdkApiRules.kt#jdk-release"
fun startWorker(work: Runnable): Thread =
    Thread.ofVirtual().start(work) // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
```

서버에서 날 오류가 내 컴퓨터로 당겨졌어요. 툴체인을 17로 바꿔도 같은 효과예요. 그때는 테스트도 17에서 돌아서 더 든든해요.

두 숫자를 다르게 적으면 어떻게 될까요?

**결과: `-Xjdk-release=17`과 `jvmTarget` 21을 함께 적었어요.**

```text fragment
error: '-Xjdk-release=17' option conflicts with '-jvm-target 21'.
```

컴파일러가 어긋난 짝을 받아 주지 않아요. 그래서 위의 코드처럼 둘 다 17로 적어요.

## 6. 내부에서는

지금 도는 JVM의 버전과 클래스 파일에 적힌 버전은 직접 읽어 볼 수 있어요.

**코드: 클래스 파일의 여섯째, 일곱째 바이트가 주 버전이에요.**

```kotlin title="Workers.kt" snippet="_examples/java-interop/src/main/kotlin/interop/jvm/Workers.kt#runtime"
fun javaVersion(): Int = Runtime.version().feature()

fun classFileVersion(type: Class<*>): Int {
    val path = "/" + type.name.replace('.', '/') + ".class"
    val bytes = type.getResourceAsStream(path)!!.use { it.readNBytes(8) }
    return bytes[6].toUByte().toInt() * 256 + bytes[7].toUByte().toInt()
}
```

이 저장소의 예제에서는 `javaVersion()`이 21, `classFileVersion(…)`이 65예요. 라이브러리가 왜 안 읽히는지 알아볼 때도 이 숫자를 봐요.

그럼 `jvmTarget`을 올리면 무엇이 달라질까요?

![[40-09_unlocks.svg]]

문법이 아니라 **번역된 모양**이 달라져요. 실제 차이는 [[40-10_JVM_백엔드_코드_생성(심화)|다음 노트]]에서 열어 봐요. 문법에 영향을 주는 것은 `@JvmRecord` 정도예요.

**코드: `jvmTarget` 11에서는 붙일 수 없어요.**

```kotlin title="RecordRules.kt" snippet="_examples/java-interop/src/compileErrors/kotlin/interop/RecordRules.kt#record"
@JvmRecord // ❌ 컴파일 오류(JVM_RECORDS_ILLEGAL_BYTECODE_TARGET)
data class Seat(val row: Int, val name: String)
```

### 자바의 새 기능과 코틀린

![[40-09_java-features.svg]]

가상 스레드는 문법이 아니라 함수라서 `jvmTarget`과 관계없어요. 코루틴과 무엇이 다른지는 [[24-04_코루틴과_다른_비동기_방식_비교|비동기 방식 비교]]에 있어요.

`sealed`는 17 이상으로 컴파일하면 하위 타입의 목록을 클래스 파일에도 적어요. 그러면 자바의 `switch`가 빠진 경우를 알아채요.

**코드: 코틀린의 `sealed interface Shape`를 자바의 `switch`로 갈라요.**

```java fragment
return switch (shape) { case Circle c -> c.getR(); case Square q -> q.getS(); };
```

`Shape`를 17로 컴파일했을 때는 통과해요. 11로 컴파일하면 자바 컴파일러가 이렇게 말해요.

```text fragment
error: the switch expression does not cover all possible input values
```

## 7. 다른 개념과의 관계

- **[[46-04_Kotlin_Gradle_플러그인(KGP)|Kotlin Gradle 플러그인]]**: 자바와 코틀린의 숫자가 다르면 빌드를 멈추는 검사를 다뤄요.
- **[[18-13_컬렉션_인터페이스의_JVM_매핑(심화)|컬렉션의 JVM 매핑]]**: 새 JDK로 컴파일했더니 `removeFirst()`가 다른 함수로 이어지는 예가 있어요.
- **[[40-07_JVM_메모리와_GC|메모리와 GC]]**: 실행하는 JVM만 올려도 GC가 좋아져요. 다시 컴파일할 필요가 없어요.
- **[[57-03_코틀린_버전_업그레이드|버전 올리기]]**: JDK와 코틀린을 한 번에 올리지 않는 까닭이에요.

## 8. 실전 판단 기준과 대안

| 만드는 것 | 툴체인 | `jvmTarget` | `-Xjdk-release` |
|---|---|---|---|
| 서버 앱 | 서버와 같은 숫자 | 적지 않아요 | 필요 없어요 |
| 공개 라이브러리 | 최신 LTS | 약속한 가장 낮은 숫자 | 같은 숫자로 |
| 안드로이드 앱 | 안드로이드 문서를 따라요 | 안드로이드 문서를 따라요 | 쓰지 않아요 |
| 명령줄 도구 | 최신 LTS | 쓰는 사람의 JVM에 맞춰요 | 같은 숫자로 |

**LTS**는 오래 고쳐 주기로 약속한 버전이에요. 2026년 12월에는 17, 21, 25가 널리 쓰여요. 새 서버라면 25나 21에서 시작해요.

라이브러리의 숫자를 올리는 것은 쓰는 사람에게 "JVM을 바꾸세요"라고 말하는 일이에요. 큰 버전을 올릴 때 하고, 바뀐 점에 적어요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "`jvmTarget`을 높이면 빨라진다."** 실행 속도는 거의 다 실행하는 JVM이 정해요. 17로 컴파일한 파일도 JVM 25에서 돌리면 25의 JIT과 GC를 써요.

**오해 2 — "코틀린 2.5를 쓰려면 새 JVM이 필요하다."** `jvmTarget` 1.8로도 컴파일돼요. 코틀린의 버전과 자바의 버전은 따로 움직여요.

> [!warning] ⚠️ 함정: 테스트는 통과했는데 서버에서만 멈춰요
> 툴체인 21로 테스트하면 21의 함수가 다 있어요. 그래서 없는 함수를 부르는 줄이 드러나지 않아요. 지원하는 **가장 낮은 JVM에서도 테스트를 한 번** 돌려요. 컴파일러 옵션과 테스트, 두 겹으로 막는 거예요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 실행하는 JVM을 올리는 것이 `jvmTarget`을 올리는 것보다 효과가 커요. 먼저 그쪽을 해 봐요.
- **안전성**: 지원이 끝난 JVM에는 보안 고침이 오지 않아요. 낮은 숫자를 지키는 기한을 정해 둬요.
- **유지보수**: 숫자를 여러 모듈에 흩어 적지 않아요. [[46-05_멀티_모듈과_컨벤션_플러그인|컨벤션 플러그인]] 한곳에 둬요.

## 11. 확인 문제

1. 라이브러리를 `jvmTarget` 17, 툴체인 25로 만들어요. JVM 17에서 생길 수 있는 오류와 막는 방법을 말해 보세요.
2. `class file version 69.0 … up to 65.0`이라는 오류가 났어요. 무엇으로 만들어서 어디에서 돌렸나요?
3. `jvmToolchain(21)`만 적힌 프로젝트에 `-Xjdk-release=17`만 더하면 어떻게 될까요?
4. 코틀린의 `sealed interface`를 자바 21 코드가 `switch`로 갈라요. 라이브러리의 `jvmTarget`을 얼마로 해야 할까요?

> [!example]- 🧩 정답과 해설
> 1. 18부터 25 사이에 생긴 함수를 부르면 `NoSuchMethodError`가 나요. `-Xjdk-release=17`을 함께 적고, JVM 17에서도 테스트해요.
> 2. 자바 25용으로 만든 파일을 JVM 21에서 돌렸어요. 69는 25, 65는 21이에요.
> 3. Gradle이 툴체인을 따라 `jvmTarget`을 21로 넘기니 짝이 어긋나서 컴파일이 멈춰요. `jvmTarget`도 17로 적어요.
> 4. 17 이상이에요. 그래야 하위 타입의 목록이 클래스 파일에 적혀요.

## 12. 핵심 정리

`jvmTarget`은 클래스 파일의 버전이고, 보이는 자바 함수는 툴체인이나 `-Xjdk-release`가 정해요. 앞의 것이 높으면 파일을 못 읽고, 뒤의 것이 높으면 그 줄에서 멈춰요. 앱은 셋을 같게 두고, 라이브러리는 둘을 함께 낮추고 가장 낮은 JVM에서도 테스트해요.

## 이 개념이 쓰이는 코틀린 노트

- [[40-10_JVM_백엔드_코드_생성(심화)]] — 숫자에 따라 달라지는 바이트코드
- [[57-03_코틀린_버전_업그레이드]] — 버전을 올리는 순서
