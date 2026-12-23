---
id: "11-09"
title: null 검사의 JVM 컴파일 (심화)
part: "[[11-00_null_안전성_지도]]"
type: deep-dive
level: 3
scope: implementation
platforms: [jvm]
stability: stable
prereq:
  - "[[11-07_플랫폼_타입_미리보기]]"
  - "[[40-02_JVM_바이트코드_읽기]]"
related:
  - "[[11-03_안전한_호출과_엘비스_연산자]]"
  - "[[11-05_lateinit과_지연_초기화]]"
  - "[[40-03_코틀린_구성_요소와_JVM_표현]]"
  - "[[40-04_코틀린에서_자바_호출하기]]"
aliases: [null 검사 생성 코드, checkNotNullParameter, checkNotNullExpressionValue, Xno-param-assertions, Intrinsics]
examples:
  - _examples/java-interop/src/main/kotlin/interop/compiled/NullChecks.kt
  - _examples/java-interop/src/main/java/interop/compiled/LooseMember.java
  - _examples/platform-jvm/bytecode-snapshots/2.5.0/null-checks.txt
sources:
  - kotlin-docs:java-to-kotlin-interop
  - kotlin-docs:java-interop
  - kotlin-stdlib:Intrinsics
  - kotlin-docs:whatsnew14
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/null-safety, kotlin/jvm]
---

# 11-09. null 검사의 JVM 컴파일 (심화) — 문마다 서 있는 검사

> **한 줄 요약**: JVM에는 null 안전성이 없어서, 컴파일러는 **자바가 들어올 수 있는 자리마다** null인지 묻는 명령을 넣어요.

![[11-09_doors.svg]]

- 검사는 `public`과 `internal` 함수의 첫머리, 그리고 자바에서 값을 받는 줄에 있어요.
- `private` 함수, `String?`, `Int`에는 없어요. 물을 까닭이 없어서예요.
- 메시지의 모양을 보면 **어느 검사가 멈췄는지** 알 수 있어요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[11-07_플랫폼_타입_미리보기|플랫폼 타입]]에서 자바의 값이 `String!`이 되고, `String` 자리에 넣을 때 멈춘다는 것을 봤어요.
> **이 노트**는 그 "멈춤"을 만드는 명령을 바이트코드에서 찾아요.
> **다음**은 [[11-99_null_안전성_복습|null 안전성 복습]]이에요.
>
> 이 노트의 목표
> 1. 함수의 모양을 보고 검사가 생기는지 말할 수 있어요.
> 2. 네 가지 null 오류 메시지를 보고 원인 코드를 구별할 수 있어요.
> 3. 검사를 끄는 옵션이 무엇을 잃게 하는지 설명할 수 있어요.
>
> 읽는 시간 약 13분 · 회독 레벨 3

> **분석 대상**: Kotlin 2.5.0, JDK 21, `jvmTarget` 21, 기본 옵션. 근거는 스냅숏 `null-checks.txt`와 `CompiledTest`예요.

## 1. 무엇을 확인하나

`fun shout(text: String)`에서 `text`는 null이 아니에요. 코틀린 코드끼리는 컴파일러가 지켜 줘요. 그런데 자바는 이 약속을 몰라요.

**코드: 자바가 null을 넘겨요.**

```java title="Meddler.java" snippet="_examples/java-interop/src/main/java/interop/compiled/Meddler.java#null-call"
public static String shoutNull() {
    return NullChecksKt.shout(null);
}
```

**결과: 함수 안의 첫 줄이 실행되기 전에 멈춰요.**

```text fragment
java.lang.NullPointerException: Parameter specified as non-null is null:
  method interop.compiled.NullChecksKt.shout, parameter text
```

우리가 쓴 적 없는 문장이에요. 누가 이 검사를 넣었고, 어디에 넣고 어디에는 안 넣을까요?

## 2. 확인하는 방법

다섯 함수를 컴파일해서 `javap -c -p`로 열어 봐요. 명령을 읽는 법은 [[40-02_JVM_바이트코드_읽기|바이트코드 읽기]]에 있어요.

**코드: 공개 범위와 타입을 하나씩 바꿨어요.**

```kotlin title="NullChecks.kt" snippet="_examples/java-interop/src/main/kotlin/interop/compiled/NullChecks.kt#doors"
fun shout(text: String): String = "$text!"
fun shoutMaybe(text: String?): String? = text
private fun whisper(text: String): String = "$text…"
internal fun hum(text: String): String = "$text~"
fun twice(count: Int): Int = count * 2
```

이 저장소에서는 `_examples/gradlew -p _examples :verifier:updateBytecodeSnapshots`가 같은 일을 해요.

## 3. 결과 읽기

### 매개변수의 검사는 명령 세 개예요

**결과: `shout`의 첫머리예요.**

```text title="null-checks.txt (NullChecksKt.shout)" snippet="_examples/platform-jvm/bytecode-snapshots/2.5.0/null-checks.txt#NullChecksKt.shout"
public static final java.lang.String shout(java.lang.String);
  Code:
     0: aload_0
     1: ldc           #_ // String text
     3: invokestatic  #_ // Method kotlin/jvm/internal/Intrinsics.checkNotNullParameter:(Ljava/lang/Object;Ljava/lang/String;)V
     6: aload_0
     7: invokedynamic #_ // InvokeDynamic #_:makeConcatWithConstants:(Ljava/lang/String;)Ljava/lang/String;
    12: areturn
```

1. `aload_0`: 받은 값을 꺼내요.
2. `ldc`: 매개변수의 이름 `"text"`를 꺼내요. 오류 메시지에 쓸 거예요.
3. `checkNotNullParameter`: 값이 null이면 `NullPointerException`을 던져요.

0번부터 5번까지 6바이트예요. 나머지가 우리가 쓴 본문이에요.

### 검사가 없는 함수도 있어요

**결과: `private fun whisper`예요. 곧바로 본문이에요.**

```text title="null-checks.txt (NullChecksKt.whisper)" snippet="_examples/platform-jvm/bytecode-snapshots/2.5.0/null-checks.txt#NullChecksKt.whisper"
private static final java.lang.String whisper(java.lang.String);
  Code:
     0: aload_0
     1: invokedynamic #_ // InvokeDynamic #_:makeConcatWithConstants:(Ljava/lang/String;)Ljava/lang/String;
     6: areturn
```

![[11-09_who-gets-a-check.svg]]

`internal`에 검사가 있는 까닭은 JVM에서 `public`이기 때문이에요. 자바가 부를 수 있으니 문을 지켜야 해요.

리플렉션으로 `whisper(null)`을 억지로 부르면 `null…`이 나와요. 검사가 정말 없다는 뜻이에요.

### 자바에서 받는 줄에도 있어요

**코드: 자바의 `name()`을 `String`으로 받아요.**

```kotlin title="NullChecks.kt" snippet="_examples/java-interop/src/main/kotlin/interop/compiled/NullChecks.kt#from-java"
fun nameLength(member: LooseMember): Int {
    val name: String = member.name()
    return name.length
}
```

**결과: 부른 바로 뒤에 검사가 있어요.**

```text fragment
 7: invokevirtual // LooseMember.name:()Ljava/lang/String;
10: dup
11: ldc           // String name(...)
13: invokestatic  // Intrinsics.checkNotNullExpressionValue
16: astore_1
```

`dup`은 값을 하나 더 복사해 둬요. 하나는 검사에 쓰고 하나는 `name`에 담아요. 이번에는 매개변수 이름 대신 **부른 식의 모양**(`name(...)`)을 적어 둬요.

### 연산자는 저마다 다르게 멈춰요

**코드: null을 만나면 멈추거나 비켜 가는 세 가지예요.**

```kotlin title="NullChecks.kt" snippet="_examples/java-interop/src/main/kotlin/interop/compiled/NullChecks.kt#operators"
fun force(text: String?): String = text!!
fun cast(value: Any?): String = value as String
fun lengthOrZero(text: String?): Int = text?.length ?: 0
```

**결과: 만들어진 명령과 null을 넣었을 때의 메시지예요.**

| 코드 | 명령 | 메시지 |
|---|---|---|
| `text!!` | `checkNotNull(값)` | 없음(`null`) |
| `value as String` | `checkNotNull(값, 글)` + `checkcast` | `null cannot be cast to non-null type kotlin.String` |
| `text?.length ?: 0` | `ifnull` | 멈추지 않아요 |
| `lateinit`을 일찍 읽음 | `ifnull` | `lateinit property title has not been initialized` |

`?.`와 `?:`는 함수를 부르지 않아요. `ifnull`이라는 갈림길 명령 하나로 끝나요. `!!`에 메시지가 없는 것도 보여요. 이유를 남기고 싶다면 `requireNotNull(x) { "이유" }`를 써요.

## 4. 언어 의미와의 연결

> [!quote] 📜 명세 — [유연한 타입](https://kotlinlang.org/spec/type-system.html#flexible-types)
> 유연한 타입의 값이 안전한지 컴파일할 때 증명할 수 없으면, 코틀린은 실행할 때 확인하는 코드를 만들어요.

공식 문서도 자바가 부르는 `public` 함수에 실행 중 검사를 만든다고 적어요([자바에서 코틀린 부르기](https://kotlinlang.org/docs/java-to-kotlin-interop.html#null-safety)). 그래서 이런 결과가 따라와요.

- **빨리 실패해요.** null이 필드에 저장되거나 다른 함수로 넘어가기 전에 멈춰요.
- **오류 목록의 맨 윗줄이 우리 함수예요.** 검사 함수(`Intrinsics`)의 줄은 일부러 지워요.
- **제네릭 안쪽은 못 봐요.** `List<String>`의 원소가 null인지는 들어올 때 묻지 않아요. 확인 문제 3에서 봐요.

> [!note]- ⚙️ 구현 세부 · Kotlin 2.5.0 — [Intrinsics.java](https://github.com/JetBrains/kotlin/blob/v2.5.0/libraries/stdlib/jvm/runtime/kotlin/jvm/internal/Intrinsics.java)
> `sanitizeStackTrace`가 호출 기록에서 `Intrinsics`의 줄들을 떼어 내요. `checkNotNullParameter`는 메시지에 적을 함수 이름도 그때의 호출 기록에서 찾아요. 이 비싼 일은 null일 때만 해요.

## 5. 버전·옵션에 따라 바뀔 수 있는 부분

검사를 끄는 옵션이 셋 있어요. 같은 파일을 옵션만 바꿔 컴파일하고 null을 넣어 봤어요.

| 옵션 | `shout(null)`을 자바가 부르면 | `name()`이 null이면 |
|---|---|---|
| 없음 | `…parameter text` | `name(...) must not be null` |
| `-Xno-param-assertions` | `null!`을 돌려줘요 | 그대로 |
| `-Xno-call-assertions` | 그대로 | `Cannot invoke "String.length()" because "name" is null` |

나머지 하나인 `-Xno-receiver-assertions`는 확장 함수를 부를 때 점 앞에 온 자바 값의 검사를 꺼요.

![[11-09_checks-off.svg]]

> [!warning] ⚠️ 함정: 검사가 느릴까 봐 끄기
> 셋을 다 꺼도 이 파일의 클래스 파일은 2,682바이트에서 2,563바이트가 됐을 뿐이에요. 대신 `null!`이라는 글이 데이터베이스까지 갈 수 있어요. 끄기 전에 [[40-08_JVM_성능_분석과_벤치마크|측정]]부터 해요.

- 검사 함수의 이름과 메시지는 공개 약속이 아니에요. 메시지를 글자 그대로 비교하는 코드는 쓰지 않아요.
- 예전에는 검사마다 던지는 예외가 달랐어요. 1.4.0부터 `!!`, 매개변수 검사, 자바 값 검사, `as`가 다 `NullPointerException`이에요([What's new in 1.4](https://kotlinlang.org/docs/whatsnew14.html#unified-exception-type-for-null-checks)).

## 6. 확인 문제

1. `internal fun save(user: User, memo: String?, count: Int)`에는 검사가 몇 개 생길까요?
2. 오류 메시지가 `getCity(...) must not be null`이에요. 어떤 코드를 찾아야 할까요?
3. `val names: List<String> = javaClient.names()`에서 목록 안에 null이 섞여 있어요. 이 줄에서 멈출까요?

> [!example]- 🧩 정답과 해설
> 1. 하나예요. `user`만 해당해요. `memo`는 null이 와도 되고 `count`는 null이 될 수 없는 `int`예요.
> 2. 자바의 `getCity()`를 부르고 결과를 null이 아닌 타입으로 받은 줄이에요. `city`처럼 프로퍼티 모양으로 불렀을 수도 있어요.
> 3. 아니요. 이 줄은 목록 자체가 null인지만 봐요. `val n = names[1]`도 지나가고 `println("n=$n")`은 `n=null`을 찍어요. `n.length`처럼 쓰거나 검사가 있는 함수에 넘길 때 멈춰요.

## 7. 핵심 정리

null 안전성은 컴파일러의 약속이고, JVM에서는 자바와 만나는 자리의 검사로 지켜져요. 밖에서 부를 수 있는 함수의 첫머리에 `checkNotNullParameter`가, 자바에서 값을 받는 줄에 `checkNotNullExpressionValue`가 있어요. `?.`는 갈림길 명령 하나예요. 검사는 끌 수 있지만, 그러면 null이 원인에서 먼 곳까지 가요.

## 이 개념이 쓰이는 코틀린 노트

- [[11-07_플랫폼_타입_미리보기]] — 검사가 필요한 까닭
- [[40-04_코틀린에서_자바_호출하기]] — 경계에서 null을 정리하는 법
- [[40-03_코틀린_구성_요소와_JVM_표현]] — 다른 문법이 바뀐 모습
- [[11-05_lateinit과_지연_초기화]] — `lateinit`의 검사가 필요한 자리
