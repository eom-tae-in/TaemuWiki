---
id: "43-99"
title: Kotlin Native 복습
part: "[[43-00_Kotlin_Native_지도]]"
type: review
level: 3
scope: platform
platforms: [native]
stability: stable
prereq:
  - "[[43-01_Native_실행_모델]]"
  - "[[43-02_Native_타깃과_지원_등급]]"
  - "[[43-03_Native_메모리_관리]]"
  - "[[43-04_Native의_동시성]]"
  - "[[43-05_C_상호운용(cinterop)]]"
  - "[[43-06_Objective-C·Swift_상호운용]]"
  - "[[43-07_Native_최종_바이너리]]"
  - "[[43-08_Native_디버깅과_프로파일링]]"
related:
  - "[[42-99_Kotlin_Wasm_복습]]"
aliases: [코틀린 네이티브 정리, 마감 정산 도구]
examples:
  - _examples/native-lab/closing/build.gradle.kts
  - _examples/native-lab/closing/src/nativeMain/kotlin/Files.kt
  - _examples/native-lab/closing/src/nativeMain/kotlin/Main.kt
  - _examples/native-lab/closing/src/nativeTest/kotlin/ClosingTest.kt
sources:
  - kotlin-docs:native-overview
  - kotlin-docs:native-c-interop
  - kotlin-docs:native-target-support
checked_kotlin: "2.5.0"
checked_on: 2026-12-30
status: review
tags: [kotlin/native]
---

# 43-99. Kotlin Native 복습

> **한 줄 요약**: Kotlin/Native는 **안쪽은 평범한 코틀린**이에요. 새로 배울 것은 바깥과 닿는 네 곳, 곧 타깃, C, Swift, 내보내는 파일이에요.

![[43-99_map.svg]]

- 코루틴과 스레드의 규칙은 JVM에서 배운 대로예요.
- 메모리는 런타임이 치우지만 C와 Swift에 걸친 것은 내가 챙겨요.
- 만든 것마다 돌려 본 곳과 `dSYM`을 남겨요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 43 파트의 여덟 편으로 네이티브의 안과 밖을 봤어요.
> **이 노트**는 새로운 내용 없이, 처음에 나온 마감 도구를 제대로 만들며 모아 봐요.
> **다음**은 여러 플랫폼을 한 프로젝트에 담는 [[44-01_멀티플랫폼을_쓰는_이유|멀티플랫폼]]이에요.
>
> 이 노트의 목표
> 1. 증상을 보고 여덟 편 가운데 어디를 펼지 고를 수 있어요.
> 2. C를 부르는 코드와 코틀린다운 코드를 나눠 쓸 수 있어요.
> 3. 네이티브를 고른 까닭과 고르지 않은 까닭을 말할 수 있어요.
>
> 읽는 시간 약 14분 · 회독 레벨 3

## 1. 한 문장씩 떠올리기

오른쪽을 가리고 먼저 말해 봐요.

| 노트 | 한 문장 |
|---|---|
| [[43-01_Native_실행_모델\|43-01 실행 모델]] | 미리 기계어로 만들어 가상 머신 없이 켜요 |
| [[43-02_Native_타깃과_지원_등급\|43-02 타깃]] | 운영체제와 CPU의 짝마다 파일이 하나씩이에요 |
| [[43-03_Native_메모리_관리\|43-03 메모리]] | 못 닿는 것만 치우고, 애플 객체가 낀 고리는 못 풀어요 |
| [[43-04_Native의_동시성\|43-04 동시성]] | 객체는 나눠 쓰고, `Main`은 줄을 돌릴 사람이 있어야 해요 |
| [[43-05_C_상호운용(cinterop)\|43-05 C]] | 헤더를 읽어 주지만 빌린 메모리는 내가 돌려줘요 |
| [[43-06_Objective-C·Swift_상호운용\|43-06 Swift]] | `@Throws`에 적은 예외만 넘어가요 |
| [[43-07_Native_최종_바이너리\|43-07 바이너리]] | 받는 쪽이 그릇을 정해요 |
| [[43-08_Native_디버깅과_프로파일링\|43-08 디버깅]] | `dSYM`이 주소를 줄 번호로 되돌려요 |

## 2. 서로 이어지는 규칙

**런타임이 아는 것과 모르는 것이 갈려요.** 코틀린 객체는 런타임이 알아서 치워요. C가 준 메모리, 번호표로 맡긴 객체, 애플 객체가 낀 고리는 몰라요. 새는 메모리를 찾을 때는 경계부터 봐요.

**받지 않은 예외는 어디서든 프로그램을 끝내요.** 다른 스레드에서도, Swift로 넘어가는 자리에서도 같아요. JVM처럼 스레드 하나만 멈추고 넘어가지 않아요.

**최적화는 이름을 지워요.** 배포용은 함수를 합치고 안 쓰는 것을 버려서 작고 빨라요. 그 대신 죽었을 때 이름이 안 보여요. 그래서 `dSYM`이 한 묶음이에요.

## 3. 퀴즈

**퀴즈 1 — 증상으로 까닭 맞히기.**

1. 테스트가 끝나지 않고 멈춰 있어요. 코드에 `withContext(Dispatchers.Main)`이 있어요.
2. 도구를 받은 동료의 리눅스에서 "실행할 수 없는 형식"이라고 해요.
3. Swift에서 `catch`를 썼는데도 앱이 꺼져요.
4. 화면을 열고 닫을 때마다 메모리가 늘어요.

**퀴즈 2 — 고르기.** `executable`, `sharedLib`, XCFramework, klib. 무엇을 만들까요?

1. 파이썬 프로그램이 할인 계산을 부르고 싶어 해요.
2. 다른 팀의 코틀린 멀티플랫폼 앱이 써요.
3. 아이폰 팀이 코틀린 도구 없이 받고 싶어 해요.
4. 서버 관리자가 터미널에서 돌려요.

**퀴즈 3 — 누가 치우나요?** GC, 블록, 나 가운데 골라요.

1. `val menu = Menu("라떼", 5_000)`
2. `memScoped { alloc<Reading>() }`
3. `StableRef.create(orders)`
4. 문서에 "돌려준 글자는 `free`하세요"라고 적힌 C 함수의 결과

**퀴즈 4 — 틀린 말 찾기.** 어느 것이 틀렸을까요?

1. "객체를 다른 스레드에 넘기려면 먼저 얼려야 해요."
2. "맥에서 리눅스용 실행 파일을 만들 수 있어요."
3. "배포용에서 잰 속도가 진짜예요."

> [!example]- 🧩 정답과 해설
> 1. ① 메인 줄을 돌릴 사람이 없어요. ② 맥용 파일을 준 거예요. `linuxX64`나 `linuxArm64`로 만들어요. ③ 코틀린 함수에 `@Throws`가 빠졌어요. ④ 어딘가의 목록이나 코루틴이 화면을 붙잡고 있어요. ([[43-04_Native의_동시성|43-04]], [[43-02_Native_타깃과_지원_등급|43-02]], [[43-06_Objective-C·Swift_상호운용|43-06]], [[43-03_Native_메모리_관리|43-03]])
> 2. ① `sharedLib`. ② klib. ③ XCFramework. ④ `executable`. ([[43-07_Native_최종_바이너리|43-07]])
> 3. ① GC. ② 블록. ③ 나, `dispose()`로. ④ 나. ([[43-05_C_상호운용(cinterop)|43-05]])
> 4. 첫째예요. 1.7.20 전의 규칙이에요. 지금은 그냥 넘겨요. ([[43-04_Native의_동시성|43-04]])

## 4. 한 프로그램으로 모아 보기

계산대마다 하루치 판매 파일이 하나씩 나와요. 다 더해서 오늘 판 돈을 알려 주는 도구예요.

![[43-99_closing.svg]]

**코드: 맥용과 리눅스용을 함께 만들어요.**

```kotlin title="build.gradle.kts" snippet="_examples/native-lab/closing/build.gradle.kts#targets"
listOf(macosArm64(), linuxArm64()).forEach {
    it.binaries.executable {
        entryPoint = "main"
        binaryOption("smallBinary", "true")
    }
}
```

**코드: C의 파일 함수는 이 함수 밖으로 안 나가요.**

```kotlin title="Files.kt" snippet="_examples/native-lab/closing/src/nativeMain/kotlin/Files.kt#read"
/** C의 파일 함수와 널 포인터는 이 함수 밖으로 나가지 않는다 */
fun readLines(path: String): List<String> {
    val file = fopen(path, "r") ?: throw MissingFile(path)
    try {
        return memScoped {
            val line = allocArray<ByteVar>(LINE_SIZE)
            generateSequence { fgets(line, LINE_SIZE, file)?.toKString()?.trimEnd() }.toList()
        }
    } finally {
        fclose(file)
    }
}
```

- 파일을 못 열면 C는 널 포인터를 줘요. 여기서 코틀린 예외로 바꿔요.
- 줄을 담을 칸은 `memScoped`가, 파일은 `finally`가 돌려줘요.
- 나가는 것은 `List<String>`이에요. 부르는 쪽은 C를 몰라요.

**코드: 나머지는 평범한 코틀린이에요.**

```kotlin title="Main.kt" snippet="_examples/native-lab/closing/src/nativeMain/kotlin/Main.kt#total"
/** "라떼,5000,3"을 15000으로. 모양이 다르면 null */
fun wonOf(line: String): Int? {
    val (price, count) = line.split(",").drop(1).map { it.toIntOrNull() ?: return null }
        .takeIf { it.size == 2 } ?: return null
    return price * count
}

/** 계산대마다 파일이 하나다. 여러 스레드가 나눠 읽는다 */
suspend fun totalOf(paths: List<String>): Int = coroutineScope {
    paths.map { path ->
        async(Dispatchers.IO) { readLines(path).mapNotNull(::wonOf).sum() }
    }.awaitAll().sum()
}
```

**코드: 파일이 없으면 까닭을 말하고 2로 끝나요.**

```kotlin title="Main.kt" snippet="_examples/native-lab/closing/src/nativeMain/kotlin/Main.kt#main"
fun main(args: Array<String>) {
    val total = try {
        runBlocking { totalOf(args.toList()) }
    } catch (missing: MissingFile) {
        println(missing.message)
        exitProcess(2)
    }
    println("오늘 판 돈 ${total}원")
}
```

**결과: 맥에서 돌렸어요. 리눅스 컨테이너에서도 첫 줄이 같았어요.**

```text title="closing.kexe"
$ ./closing.kexe sales/counter-1.csv sales/counter-2.csv
오늘 판 돈 37500원
$ ./closing.kexe sales/none.csv; echo $?
sales/none.csv 파일이 없어요
2
```

첫 파일에는 라떼 15,000원과 모카 11,000원, 둘째 파일에는 케이크 6,500원과 라떼 5,000원이 있어요. 값이 없는 `봉투` 줄은 건너뛰어요.

이 도구가 네이티브여야 했을까요? 파일 하나로 건넬 수 있고 바로 켜져서 어울려요. 그런데 엑셀 파일을 읽어 달라는 부탁이 오면 이야기가 달라져요. 자바에는 그런 라이브러리가 많고 네이티브에는 적어요.

## 5. 스스로 확인하기

- [ ] 표의 오른쪽을 가리고 여덟 문장을 다 말했어요.
- [ ] `readLines`에서 `memScoped`를 빼면 무엇을 직접 해야 하는지 말할 수 있어요.
- [ ] 한 줄이 256바이트보다 길면 `readLines`가 어떻게 되는지 생각해 봤어요. `fgets`가 줄을 나눠 줘서 둘로 읽혀요.
- [ ] 이 도구를 윈도우용으로도 내라는 말을 들으면 무엇을 물을지 정했어요.

## 6. 핵심 정리

네이티브의 안쪽은 우리가 아는 코틀린이고, 새로 챙길 것은 경계에 있어요. 타깃마다 따로 만들고 그 운영체제에서 돌려 봐요. C와 만나는 코드는 함수 하나에 가두고 코틀린 타입만 내보내요. 예외는 경계에서 값이나 `@Throws`로 바꾸고, 배포한 파일의 `dSYM`을 보관해요. 까닭이 분명하지 않으면 JVM이 더 편한 선택이에요.

> [!note]- 🔎 이 노트에서 확인한 방법
> M1 맥에서 2.5.0으로 빌드하고 테스트 네 개를 통과했어요. 리눅스용(`linuxArm64`)은 도커의 Debian 13에서 켜서 같은 합계를 봤어요. 파일을 정말 여러 스레드가 나눠 읽었는지는 재지 않았어요.

## 이어서 볼 노트

- [[44-01_멀티플랫폼을_쓰는_이유]] — 네이티브가 한 타깃이 되는 곳
- [[45-03_iOS_앱_연동]] — 이 파트를 가장 많이 쓰는 자리
- [[42-99_Kotlin_Wasm_복습]] — 가상 머신이 없는 또 다른 길
