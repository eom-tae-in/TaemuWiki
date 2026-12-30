---
id: "17-07"
title: inline 함수의 JVM 바이트코드 (심화)
part: "[[17-00_inline_함수_지도]]"
type: deep-dive
level: 3
scope: implementation
platforms: [jvm]
stability: stable
prereq:
  - "[[17-02_inline_함수]]"
  - "[[40-02_JVM_바이트코드_읽기]]"
related:
  - "[[17-01_람다의_런타임_비용]]"
  - "[[12-10_람다와_클로저의_JVM_컴파일(심화)]]"
  - "[[15-06_reified_타입_매개변수]]"
  - "[[62-03_공개_inline_함수_변경의_호환성_문제]]"
aliases: [인라인 바이트코드, SMAP, SourceDebugExtension, $i$f$, 인라인 줄 번호]
examples:
  - _examples/java-interop/src/main/kotlin/interop/compiled/InlineShapes.kt
  - _examples/platform-jvm/bytecode-snapshots/2.5.0/inline-shapes.txt
sources:
  - kotlin-docs:inline-functions
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/functions, kotlin/jvm]
---

# 17-07. inline 함수의 JVM 바이트코드 (심화) — 베껴 넣은 코드와 이상한 줄 번호

> **한 줄 요약**: `inline` 함수는 부르는 자리에 **본문이 통째로 베껴져서** 객체도 호출도 사라지고, 대신 오류 목록의 줄 번호가 파일 끝을 넘어가요.

![[17-07_before-after.svg]]

- 람다 객체, 캡처 상자, 숫자 상자가 한꺼번에 없어져요.
- 오류 목록에 `Main.kt:1047`처럼 **없는 줄**이 나오면 베껴 넣은 코드예요.
- 베낀 코드는 부르는 쪽에 남아요. 라이브러리를 새로 배포해도 **옛 본문이 그대로** 돌아요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[17-01_람다의_런타임_비용|람다의 비용]]과 [[17-02_inline_함수|inline 함수]]가 그 비용을 없앤다는 것을 배웠어요.
> **이 노트**는 전과 후의 바이트코드를 나란히 놓고, 디버깅할 때 보이는 흔적을 읽어요.
> **다음**은 [[17-99_inline_함수_복습|inline 함수 복습]]이에요.
>
> 이 노트의 목표
> 1. 바이트코드에서 베껴 넣은 부분을 알아볼 수 있어요.
> 2. 파일보다 큰 줄 번호의 원래 자리를 찾을 수 있어요.
> 3. `reified`가 왜 `inline`에서만 되는지 설명할 수 있어요.
>
> 읽는 시간 약 15분 · 회독 레벨 3

> **분석 대상**: Kotlin 2.5.0, JDK 21, 기본 옵션. 근거는 스냅숏 `inline-shapes.txt`와 `CompiledTest`예요.

## 1. 무엇을 확인하나

운영 서버의 오류 목록에 이런 줄이 있어요.

```text fragment
java.lang.IllegalStateException: 이름이 비었어요
  at interop.compiled.InlineShapesKt.crashInside(InlineShapes.kt:47)
```

`InlineShapes.kt`를 열어 보니 **41줄에서 끝나요**. 47번째 줄은 어디일까요? 먼저 "베껴 넣는다"가 어떤 모습인지 보고, 이 줄을 찾아요.

## 2. 확인하는 방법

**코드: 본문이 같은 두 함수예요. `inline`만 달라요.**

```kotlin title="InlineShapes.kt" snippet="_examples/java-interop/src/main/kotlin/interop/compiled/InlineShapes.kt#functions"
fun repeatPlain(times: Int, action: (Int) -> Unit) {
    for (index in 0 until times) action(index)
}

inline fun repeatInlined(times: Int, action: (Int) -> Unit) {
    for (index in 0 until times) action(index)
}
```

**코드: 부르는 쪽도 이름만 달라요.**

```kotlin title="InlineShapes.kt" snippet="_examples/java-interop/src/main/kotlin/interop/compiled/InlineShapes.kt#callers"
fun sumPlain(times: Int): Int {
    var sum = 0
    repeatPlain(times) { sum += it }
    return sum
}

fun sumInlined(times: Int): Int {
    var sum = 0
    repeatInlined(times) { sum += it }
    return sum
}
```

`javap -c -p`에 `-l`을 더하면 줄 번호와 지역 변수의 이름도 나와요.

## 3. 결과 읽기

### 전: 상자와 람다 객체

**결과: `sumPlain`이에요.**

```text fragment
 0: new           // Ref$IntRef      ← sum을 담을 상자
10: invokedynamic // 람다 객체
15: invokestatic  // repeatPlain:(ILFunction1;)V
18: aload_1
19: getfield      // Ref$IntRef.element
```

그리고 `repeatPlain` 안에서 돌 때마다 `Integer.valueOf`로 숫자를 감싸고 `invoke`를 불러요. 상자 하나, 람다 하나, 숫자 상자 여러 개예요.

### 후: 반복문만

**결과: `sumInlined`의 가운데예요.**

```text fragment
 9: iload     4   // index
11: iload_2       // times
12: if_icmpge 33  // 다 돌았으면 나가요
22: iload_1       // sum
23: iload     5   // it
25: iadd
26: istore_1
```

`new`도 `invoke`도 없어요. 손으로 쓴 `for`와 거의 같아요.

지역 변수의 이름에는 베낀 흔적이 남아요. 디버거에서도 이 이름이 보여요.

| 이름 | 뜻 |
|---|---|
| `index$iv` | 베껴 온 함수의 지역 변수 |
| `$i$f$repeatInlined` | "여기부터 `repeatInlined`의 본문"이라는 표시 |
| `$i$a$-repeatInlined-…` | "여기부터 넘긴 람다의 본문"이라는 표시 |

뒤의 두 변수에는 0만 들어가고 아무도 읽지 않아요. 디버거가 자리를 알아보는 데 써요.

### 없는 줄 번호의 정체

**코드: 41줄짜리 파일의 마지막 함수들이에요. `check`는 35번 줄에 있어요.**

```kotlin title="InlineShapes.kt" snippet="_examples/java-interop/src/main/kotlin/interop/compiled/InlineShapes.kt#crash"
inline fun <T> labeled(name: String, block: () -> T): T {
    check(name.isNotEmpty()) { "이름이 비었어요" }
    return block()
}

fun crashInside(): Int = labeled("") { 1 }
fun crashInLambda(): Int = labeled("계산") { "열".toInt() }
```

클래스 파일의 줄 번호 표에는 파일 이름을 하나만 적을 수 있어요. 다른 파일의 함수를 베껴 오면 원래 줄 번호를 그대로 쓸 수 없어요. 그래서 **파일 끝 뒤의 번호**를 붙이고, 진짜 자리를 적은 대응표를 따로 남겨요. 같은 파일에서 베낄 때도 똑같이 해요.

![[17-07_fake-lines.svg]]

**결과: 클래스 파일 끝의 대응표(SMAP)예요.**

```text fragment
1#1,42:1      ← 1번 파일의 1~42번은 그대로
35#1:47       ← 47은 1번 파일의 35번 줄
39#1:47       ← 47을 베껴 넣은 자리는 39번 줄
```

47번은 `check`가 있는 35번 줄이고, 부른 자리는 39번 줄 `crashInside`예요. IntelliJ IDEA는 이 표를 읽어 알맞은 줄로 데려가요. JVM이 찍는 글은 표를 안 읽어서 47로 나와요.

넘긴 람다 안에서 난 오류는 달라요. `crashInLambda`의 오류는 40번 줄, 원래 자리로 나와요. 람다의 본문은 이 파일에 있던 코드니까요.

### reified는 베낄 때 채워요

**코드: 타입을 물어보는 함수예요.**

```kotlin title="InlineShapes.kt" snippet="_examples/java-interop/src/main/kotlin/interop/compiled/InlineShapes.kt#reified"
inline fun <reified T> Any.isA(): Boolean = this is T
fun isText(value: Any): Boolean = value.isA<String>()
```

![[17-07_reified.svg]]

함수 원본에는 `reifiedOperationMarker(3, "T")`라는 표시와 `instanceof Object`가 있어요. 부르는 자리에 베낄 때 표시를 지우고 `Object`를 `String`으로 바꿔요. 베끼지 않으면 바꿀 기회가 없어요. `reified`가 `inline`에만 되는 까닭이에요.

## 4. 언어 의미와의 연결

- **"람다에서 `return`하면 바깥 함수가 끝난다"**: 람다의 본문이 바깥 함수 안에 있으니 그냥 `return`이에요([[17-03_비지역_반환|비지역 반환]]).
- **"공개 `inline` 함수는 `private` 멤버를 못 쓴다"**: 본문이 다른 클래스로 베껴지면 `private`에 닿을 수 없어요([[17-05_inline_프로퍼티와_@PublishedApi|@PublishedApi]]).
- **"함수가 크면 `inline`하지 않는다"**: 부르는 곳마다 본문이 통째로 늘어나요.

## 5. 버전·옵션에 따라 바뀔 수 있는 부분

> [!warning] ⚠️ 함정: 라이브러리의 inline 함수를 고쳤는데 안 고쳐졌어요
> 본문은 부르는 쪽의 클래스 파일 안에 있어요. 라이브러리만 새 버전으로 바꾸면, 다시 컴파일하지 않은 쪽은 **옛 본문**을 계속 써요. 버그를 고쳤다면 부르는 쪽도 다시 컴파일해야 해요.

- 지역 변수의 이름 규칙(`$iv`, `$i$f$`)과 SMAP의 모양은 약속이 아니에요.
- `inline` 함수도 평범한 메서드로 하나 남아 있어요. 자바는 그것을 불러요. 이때는 아무것도 베끼지 않으니 비용도 그대로예요. `reified`가 있는 함수는 자바에서 못 부르게 숨겨요.
- JVM도 스스로 메서드를 베껴 넣어 빠르게 해요. `inline`이 없다고 늘 느린 것은 아니에요([[40-08_JVM_성능_분석과_벤치마크|측정하는 법]]).

## 6. 확인 문제

1. 200줄짜리 `Order.kt`에서 `at OrderKt.pay(Order.kt:512)`가 나왔어요. 무엇부터 의심할까요?
2. `noinline`을 붙인 람다가 하나 있으면 `sumInlined`에는 무엇이 다시 생길까요?
3. 라이브러리의 `inline fun log(…)`에서 글의 모양을 바꿔 배포했어요. 앱을 다시 빌드하지 않으면 로그는 어떤 모양일까요?

> [!example]- 🧩 정답과 해설
> 1. `pay` 안에서 부른 `inline` 함수예요. `require`, `check`, `use`, `map` 같은 표준 함수도 들어가요. IDE에 오류 목록을 붙여 넣으면 진짜 자리로 데려가요.
> 2. 람다 객체예요. 람다가 바깥 `var`를 바꾼다면 상자(`Ref`)도 다시 생겨요.
> 3. 옛 모양이에요. 앱의 클래스 파일에 옛 본문이 들어 있어요.

## 7. 핵심 정리

`inline`은 함수의 본문과 람다의 본문을 부르는 자리에 베껴 넣어요. 그래서 람다 객체와 상자가 사라지고, `reified`의 `T`를 진짜 타입으로 바꿀 수 있어요. 베껴 온 줄은 파일 끝 뒤의 번호를 받고, 진짜 자리는 대응표에 있어요. 본문이 부르는 쪽에 남으니, 고친 뒤에는 부르는 쪽도 다시 컴파일해요.

## 이 개념이 쓰이는 코틀린 노트

- [[17-06_inline_사용_판단_기준]] — 언제 쓸지 정하기
- [[12-10_람다와_클로저의_JVM_컴파일(심화)]] — 베끼지 않는 람다의 모습
- [[15-06_reified_타입_매개변수]] — `reified`의 쓰임
- [[62-03_공개_inline_함수_변경의_호환성_문제]] — 옛 본문이 남아서 생긴 사고
