---
id: "42-04"
title: Wasm과 JS 선택 기준
part: "[[42-00_Kotlin_Wasm_지도]]"
type: practice
level: 2
scope: platform
platforms: [js, wasm]
stability: stable
prereq:
  - "[[41-04_JS에서_달라지는_동작]]"
  - "[[42-02_wasmJs와_wasmWasi_타깃]]"
  - "[[42-03_Wasm의_JS_상호운용]]"
related:
  - "[[39-03_목표별_플랫폼_선택]]"
  - "[[38-05_kotlinx-benchmark_사용법]]"
  - "[[60-06_Compose_웹_타깃]]"
aliases: [Wasm JS 비교, 웹 타깃 고르기, 호환 모드, compatibility mode]
examples:
  - _examples/wasm-lab/race/src/commonMain/kotlin/race/Work.kt
  - _examples/wasm-lab/race/src/commonMain/kotlin/race/Race.kt
  - _examples/wasm-lab/race/src/commonTest/kotlin/race/WorkTest.kt
sources:
  - kotlin-docs:web-overview
  - kotlin-docs:wasm-overview
  - kotlin-docs:wasm-faq
  - compose-docs:whats-new-190
checked_kotlin: "2.5.0"
checked_on: 2026-12-25
status: review
tags: [kotlin/wasm, kotlin/js]
---

# 42-04. Wasm과 JS 선택 기준 — 빠르기보다 화면이 먼저 갈라요

> **한 줄 요약**: 웹의 화면을 **HTML로 만들면 Kotlin/JS**, 앱과 함께 쓰는 **Compose 화면이면 Kotlin/Wasm**이에요. 빠르기는 그다음에, 내 일로 재어 보고 정해요.

![[42-04_choose.svg]]

- 이미 있는 자바스크립트와 자주 오가면 JS가 편해요.
- `Long` 계산이 많으면 Wasm이 훨씬 빨라요. 글자를 다루는 일은 반대였어요.
- 못 정하겠으면 둘 다 만들어요. 코드는 한 벌이에요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 두 타깃을 [[41-04_JS에서_달라지는_동작|JS의 다른 동작]]과 [[42-03_Wasm의_JS_상호운용|Wasm의 좁은 문]]까지 따로 봤어요.
> **이 노트**는 둘을 나란히 놓고 고르는 기준을 세워요.
> **다음**은 고른 뒤에 막혔을 때 필요한 [[42-05_Wasm_디버깅|디버깅]]이에요.
>
> 이 노트의 목표
> 1. 화면을 그리는 방법으로 먼저 가를 수 있어요.
> 2. 빠르기와 크기를 직접 재고 읽을 수 있어요.
> 3. 오래된 브라우저를 어떻게 할지 정할 수 있어요.
>
> 읽는 시간 약 13분 · 회독 레벨 2

## 1. 판단이 필요한 상황

카페의 주문 앱을 코틀린으로 만들었어요. 안드로이드와 아이폰에서 잘 돌아요. 이제 웹에도 올려 달라고 해요.

회의에서 두 사람이 말해요. "Wasm이 빠르다던데요." "자바스크립트가 안전하지 않나요?" 둘 다 맞고, 둘 다 아직 물어볼 것을 안 물었어요. **화면은 누가 그리나요?**

### 화면을 그리는 두 가지 방법

- **HTML로**: 브라우저가 글자와 버튼을 알아요. 찾기, 번역, 화면 읽어 주기, 검색 엔진이 그대로 돼요.
- **Compose Multiplatform으로**: 앱의 화면을 그대로 가져와요. 브라우저가 보기에는 큰 그림판 하나예요.

공식 문서도 이 갈래로 권해요. 웹의 화면을 따로 만들고 규칙만 나누면 Kotlin/JS, 화면까지 나누면 Kotlin/Wasm이에요.

> [!info] 🖥️ 플랫폼: JS와 Wasm — [웹 개발 방법 고르기](https://kotlinlang.org/docs/web-overview.html)
> 화면은 따로 두고 규칙만 나누면 Kotlin/JS, 규칙과 화면을 모두 나누면 Kotlin/Wasm, 웹만의 화면을 코틀린으로 만들면 Kotlin/JS를 권해요.

## 2. 비교표

| | Kotlin/JS | Kotlin/Wasm (`wasmJs`) |
|---|---|---|
| 도는 브라우저 | `es5`까지 낮출 수 있어요 | Chrome 119, Firefox 120, Safari 18.2부터 |
| 숫자와 예외 | JVM과 다른 곳이 있어요 | JVM과 거의 같아요 |
| 자바스크립트와 오가기 | 객체를 그대로 건네요 | 숫자, 글자, 번호표만 |
| 내보낼 수 있는 것 | 클래스와 함수 | 함수만 |
| 어울리는 화면 | HTML, React | Compose Multiplatform |

### 빠르기

같은 계산을 양쪽에서 돌려 봤어요.

**코드: 숫자만 다루는 일 둘이에요.**

```kotlin title="Work.kt" snippet="_examples/wasm-lab/race/src/commonMain/kotlin/race/Work.kt#numbers"
fun intWork(): Int {
    var sum = 0
    for (i in 0..<50_000_000) sum = sum * 31 + i
    return sum
}

fun longWork(): Long {
    var sum = 0L
    for (i in 0..<20_000_000) sum = sum * 31 + i
    return sum
}
```

**코드: 일곱 번 돌려 가운데 값을 봐요.**

```kotlin title="Race.kt" snippet="_examples/wasm-lab/race/src/commonMain/kotlin/race/Race.kt#race"
/** 일곱 번 돌려 가운데 값을 본다. 처음 몇 번은 엔진이 준비 중이다 */
fun middleMillis(work: () -> Any): Int =
    List(7) { measureTime { work() } }.sorted()[3]
        .toDouble(DurationUnit.MILLISECONDS).toInt()

fun main() {
    println("Int   ${middleMillis { intWork() }}ms")
    println("Long  ${middleMillis { longWork() }}ms")
    println("객체  ${middleMillis { treeWork() }}ms")
    println("목록  ${middleMillis { listWork() }}ms")
    println("글자  ${middleMillis { textWork() }}ms")
}
```

![[42-04_race.svg]]

| 단위 ms | Wasm, 크롬 | JS, 크롬 | Wasm, Node | JS, Node | JVM |
|---|---|---|---|---|---|
| `Int` 5천만 번 | 48 | 346 | 47 | 47 | 48 |
| `Long` 2천만 번 | 19 | 352 | 19 | 402 | 19 |
| 작은 객체 만들기 | 17 | 18 | 21 | 22 | 9 |
| 목록 거르고 묶기 | 33 | 19 | 54 | 32 | 16 |
| 글자 잇고 나누기 | 96 | 41 | 86 | 37 | 12 |

읽는 법이 셋이에요.

1. **`Long`은 Wasm이 이겨요.** Wasm은 64비트 정수를 바로 계산하고, JS는 `BigInt`를 거쳐요.
2. **글자와 목록은 JS가 이겼어요.** 자바스크립트 엔진은 글자를 다루는 솜씨를 오래 갈고닦았어요.
3. **같은 엔진 계열도 답이 달라요.** `Int`의 JS는 크롬에서 느리고 Node.js에서는 같았어요. 까닭은 확인하지 못했어요.

그러니 "Wasm이 몇 배 빠르다"는 말은 무슨 일을 어디서 쟀는지 없으면 쓸모가 없어요.

### 크기

**눌러서(gzip) 보내는 크기예요. 배포용으로 줄인 뒤에 쟀어요.**

![[42-04_size.svg]]

정규식이 눈에 띄어요. JS는 브라우저의 정규식을 빌려 쓰고, Wasm은 코틀린으로 쓴 정규식을 들고 가요. 대신 [[41-04_JS에서_달라지는_동작|JVM과 똑같은 답]]이 나와요.

## 3. 판단 기준

위에서부터 물어요. 먼저 걸리는 것이 답이에요.

1. **지원할 브라우저가 WasmGC보다 오래됐나요?** JS이거나, 아래의 둘 다예요.
2. **화면을 이미 자바스크립트로 만들었나요?** JS예요. 규칙만 코틀린으로 옮겨요.
3. **검색에 걸리거나 글을 읽는 페이지인가요?** HTML이 맞고, JS예요.
4. **앱의 Compose 화면을 그대로 쓰나요?** Wasm이에요.
5. **화면 없이 무거운 계산만 하나요?** 그 계산을 양쪽에서 재고 골라요.

### 둘 다 만들기

![[42-04_fallback.svg]]

**호환 모드**라고 불러요. Compose 앱이라면 태스크 하나가 두 결과를 한 폴더에 묶어 줘요.

```bash fragment
./gradlew composeCompatibilityBrowserDistribution
```

> [!note] 🕰️ Compose Multiplatform 1.9.0부터 — [웹 배포를 하나로](https://kotlinlang.org/docs/multiplatform/whats-new-compose-190.html)
> Wasm의 새 기능을 모르는 브라우저가 오면 JS 쪽을 받아요. 만드는 시간은 두 번 들어요.

둘 다 켜면 테스트도 양쪽에서 돌려요. 숫자의 답이 다를 수 있는 쪽은 JS예요.

**코드: 빠르기는 달라도 답은 같아야 해요.**

```kotlin title="WorkTest.kt" snippet="_examples/wasm-lab/race/src/commonTest/kotlin/race/WorkTest.kt"
package race

import kotlin.test.Test
import kotlin.test.assertEquals

/** 빠르기는 달라도 답은 어디서나 같아야 한다 */
class WorkTest {
    @Test
    fun answersAreTheSame() {
        assertEquals(1_542_256_704, intWork())
        assertEquals(8_603_312_673_916_688_000, longWork())
        assertEquals(20 * 131_071, treeWork())
        assertEquals(500_001, textWork())
        assertEquals(66_673, listWork())
    }
}
```

## 4. 안티패턴

> [!warning] ⚠️ 함정: 개발용 빌드로 크기와 빠르기를 재요
> 정리하지 않은 한 줄짜리 `.wasm`은 707,929바이트였어요. 배포용은 154바이트이고, 이어 주는 자바스크립트가 5,776바이트예요. 재는 것은 배포용만이에요.

- **글을 읽는 블로그를 Compose로 만들기**: 브라우저의 찾기와 번역이 글자를 못 봐요. HTML로 만들어요.
- **작은 함수를 Wasm으로 옮겨 자바스크립트에서 백만 번 부르기**: 문을 지나는 시간이 쌓여요. 묶어서 한 번에 시켜요.
- **남의 벤치마크 그림만 보고 고르기**: 그림의 일과 내 일이 달라요. 가장 느린 화면 하나를 골라 직접 재요.
- **`commonMain`에 `dynamic`이나 `js("…")`를 넣으려고 애쓰기**: 웹의 것은 [[42-02_wasmJs와_wasmWasi_타깃|`webMain`]]에 둬요.

> [!note]- 🔎 이 노트에서 확인한 방법
> M1 맥, Node.js 24, 크롬의 화면 없는 모드에서 2.5.0의 배포용 결과를 쟀어요. JS는 `es2020`이고, `.wasm`은 Gradle 플러그인과 같은 옵션으로 줄였어요. 다른 컴퓨터와 브라우저에서는 숫자가 달라요. Compose 화면과 호환 모드의 태스크는 돌려 보지 않고 문서로 확인했어요.

## 5. 관련 노트

- [[39-03_목표별_플랫폼_선택]] — 웹이 맞는지부터 묻는 자리
- [[38-05_kotlinx-benchmark_사용법]] — 더 꼼꼼하게 재는 방법
- [[60-06_Compose_웹_타깃]] — Compose 화면을 웹에 올리기

## 6. 확인 문제

1. 사내 재고 화면이에요. 모두 최신 크롬을 쓰고, 안드로이드 앱의 Compose 화면이 이미 있어요. 무엇을 고를까요?
2. React로 만든 쇼핑몰에 할인 규칙만 코틀린으로 넣고 싶어요. 무엇을 고를까요?
3. "정규식을 많이 쓰니 Wasm이 유리하다." 어디가 틀렸을까요?
4. 문서 검색 화면을 만들어요. 글자를 자르고 잇는 일이 대부분이에요. 재 보지 않고 Wasm으로 정해도 될까요?

> [!example]- 🧩 정답과 해설
> 1. Kotlin/Wasm이에요. 브라우저를 정할 수 있고 화면을 다시 쓸 수 있어요.
> 2. Kotlin/JS예요. React가 객체를 그대로 받아요.
> 3. Wasm은 정규식 엔진을 파일에 넣어 가서 커져요. 한 번 쓰면 그만큼 늘어요. 유리한 것은 크기가 아니라 JVM과 같은 답이에요.
> 4. 안 돼요. 여기서 잰 글자 일은 JS가 두 배 넘게 빨랐어요. 내 검색 코드로 재고 정해요.

## 7. 핵심 정리

화면을 HTML로 그리거나 자바스크립트와 자주 오가면 Kotlin/JS, Compose 화면을 나눠 쓰면 Kotlin/Wasm이에요. 빠르기는 일마다 달라서, `Long` 계산은 Wasm이 크게 앞서고 글자 다루기는 JS가 앞섰어요. 크기도 무엇을 쓰느냐가 더 크게 갈라요. 오래된 브라우저가 섞이면 둘 다 만들어 브라우저가 고르게 하고, 숫자를 볼 때는 꼭 배포용으로 재요.
