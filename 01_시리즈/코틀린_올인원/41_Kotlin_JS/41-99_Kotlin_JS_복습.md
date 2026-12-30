---
id: "41-99"
title: Kotlin JS 복습
part: "[[41-00_Kotlin_JS_지도]]"
type: review
level: 2
scope: platform
platforms: [js]
stability: stable
prereq:
  - "[[41-01_JS_실행_모델]]"
  - "[[41-02_JS_타깃_설정과_모듈]]"
  - "[[41-03_JS_상호운용]]"
  - "[[41-04_JS에서_달라지는_동작]]"
  - "[[41-05_JS에서의_코루틴]]"
related:
  - "[[41-06_생성된_JS_코드_분석(심화)]]"
  - "[[40-99_Kotlin_JVM과_자바_상호운용_복습]]"
aliases: [코틀린 JS 정리, JS 계산대]
examples:
  - _examples/js-lab/menu/src/jsMain/kotlin/menu/review/Till.kt
  - _examples/js-lab/menu/src/jsTest/kotlin/menu/review/TillTest.kt
  - _examples/js-lab/menu/till.mjs
sources:
  - kotlin-docs:js-overview
  - kotlin-docs:js-interop
  - kotlin-docs:js-to-kotlin-interop
checked_kotlin: "2.5.0"
checked_on: 2026-12-25
status: review
tags: [kotlin/js]
---

# 41-99. Kotlin JS 복습

> **한 줄 요약**: Kotlin/JS는 코틀린의 문법을 **남의 부엌**에 들고 가는 일이에요. 스레드 하나, 숫자 한 종류, 타입 없는 이웃. 이 셋을 기억하면 나머지가 따라와요.

![[41-99_map.svg]]

- 긴 일은 나누고, 기다리는 일은 맡겨요.
- 바깥에서 온 값은 문 앞에서 한 번 확인해요.
- 공통 코드의 테스트는 JVM과 JS 양쪽에서 돌려요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 41 파트의 여섯 편으로 코틀린이 자바스크립트 위에서 사는 모습을 봤어요.
> **이 노트**는 새로운 내용 없이, 자바스크립트가 쓰는 계산대 하나에 모아 봐요.
> **다음**은 같은 브라우저에 다른 형식으로 들어가는 [[42-01_WebAssembly_기초|WebAssembly]]예요.
>
> 이 노트의 목표
> 1. 웹에서만 나는 이상한 증상을 보고 까닭을 짚을 수 있어요.
> 2. 자바스크립트와 만나는 문을 안전하게 만들 수 있어요.
> 3. 스레드가 하나여도 조심할 곳을 말할 수 있어요.
>
> 읽는 시간 약 12분 · 회독 레벨 2

## 1. 한 문장씩 떠올리기

오른쪽을 가리고 먼저 말해 봐요.

| 노트 | 한 문장 |
|---|---|
| [[41-01_JS_실행_모델\|41-01 실행 모델]] | 한 작업을 끝까지 하고 다음을 꺼내요 |
| [[41-02_JS_타깃_설정과_모듈\|41-02 타깃과 모듈]] | 돌릴 곳, 만들 것, 묶는 모양을 정해요 |
| [[41-03_JS_상호운용\|41-03 상호운용]] | `external`로 들이고 `@JsExport`로 내요 |
| [[41-04_JS에서_달라지는_동작\|41-04 달라지는 동작]] | 숫자가 한 종류이고 범위 밖이 조용해요 |
| [[41-05_JS에서의_코루틴\|41-05 코루틴]] | 기다림은 편해지고 스레드는 그대로예요 |
| [[41-06_생성된_JS_코드_분석(심화)\|41-06 생성된 코드]] | 크기는 배포용을 눌러서 재요 |

## 2. 서로 이어지는 규칙

**엔진이 확인하지 않는 것은 아무도 확인하지 않아요.** 타입, 범위, 이름의 오타. JVM이 대신 해 주던 일이라 빠진 것을 모르기 쉬워요. 그래서 바깥에서 온 값은 문 앞에서 봐요.

**멈추는 곳이 곧 남이 들어오는 곳이에요.** 멈추는 곳이 없으면 자물쇠 없이도 안전하고, 화면은 서요. 멈추는 곳을 두면 화면은 살고, 앞에서 확인한 것을 다시 믿을 수 없어요.

**이름은 내보낸 것만 약속이에요.** 나머지는 컴파일러가 마음대로 바꾸고 지워요. 그 덕에 파일이 작아져요.

## 3. 퀴즈

**퀴즈 1 — 증상으로 까닭 맞히기.** 웹에서만 이래요.

1. `5.0`이 `5`로 보여요.
2. `catch (e: Exception)`이 있는데 화면이 멈췄어요.
3. 가격 5000에 1을 더했더니 50001이에요.
4. 라이브러리를 `import`만 했는데 인사말이 찍혀요.

**퀴즈 2 — 차례 맞히기.** 무엇부터 찍힐까요?

```kotlin fragment
setTimeout({ println("가") }, 0)
println("나")
```

**퀴즈 3 — 고르기.** 무엇을 쓸까요?

1. 지도 패키지의 함수를 서른 곳에서 불러요.
2. 이미지 하나를 바꾸는 데 4초가 걸려요.
3. 서버가 준 JSON을 목록으로 바꿔요.

**퀴즈 4 — 틀린 말 찾기.** 어느 것이 틀렸을까요?

1. "`yield()`를 넣으면 화면이 그려질 틈이 생겨요."
2. "`Int`가 넘칠 때의 결과는 JVM과 같아요."
3. "`@JsExport`를 붙인 것은 안 써도 파일에 남아요."

> [!example]- 🧩 정답과 해설
> 1. ① 숫자가 한 종류라 소수인지 몰라요. ② 자바스크립트가 던진 오류는 `Exception`이 아니에요. ③ 글자 `"5000"`이 확인 없이 `Int` 자리에 들어왔어요. ④ `executable()`로 만들어 `main`이 실행됐어요. ([[41-04_JS에서_달라지는_동작|41-04]], [[41-03_JS_상호운용|41-03]], [[41-02_JS_타깃_설정과_모듈|41-02]])
> 2. "나"가 먼저예요. 0ms라도 지금 하는 일이 끝나야 불려요. ([[41-01_JS_실행_모델|41-01]])
> 3. ① `external` 선언. ② 웹 워커나 서버. ③ `kotlinx.serialization`. ([[41-05_JS에서의_코루틴|41-05]], [[36-02_kotlinx.serialization_기초|36-02]])
> 4. 첫째 문장이에요. `yield()`는 코루틴끼리만 자리를 바꿔요. ([[41-05_JS에서의_코루틴|41-05]])

## 4. 한 프로그램으로 모아 보기

웹 화면은 자바스크립트로 있고, 계산대만 코틀린으로 짜요. 결제 창도 자바스크립트의 것이에요.

**코드: 결제 창에서 온 값은 문 앞에서 확인해요.**

```kotlin title="Till.kt" snippet="_examples/js-lab/menu/src/jsMain/kotlin/menu/review/Till.kt#outside"
/** 결제 창은 이미 자바스크립트로 있다. 무엇이 올지는 돌려 봐야 안다 */
@JsExport
external interface PayWindow {
    fun ask(won: Int): Promise<dynamic>
}

private fun wonFrom(raw: dynamic): Int {
    require(jsTypeOf(raw) == "number") { "금액이 숫자가 아니에요" }
    return raw.unsafeCast<Double>().toInt()
}
```

`Promise<dynamic>`이라고 적은 것이 솔직한 선언이에요. `Promise<Int>`라고 적으면 확인할 마음이 사라져요.

![[41-99_till.svg]]

**코드: 계산대예요. 그림의 차례 그대로예요.**

```kotlin title="Till.kt" snippet="_examples/js-lab/menu/src/jsMain/kotlin/menu/review/Till.kt#till"
@JsExport
class Till(private val payWindow: PayWindow, private var cakes: Int) {
    suspend fun sellCake(): String {
        if (cakes == 0) return "다 팔렸어요"
        cakes -= 1
        return try {
            "${wonFrom(payWindow.ask(6_500).await())}원을 받았어요"
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Throwable) {
            cakes += 1
            "결제 실패: ${failure.message}"
        }
    }
}
```

읽을 곳이 셋이에요.

1. **확인과 빼기가 붙어 있어요.** 그 사이에 멈추는 곳이 없어서 둘에게 팔 수 없어요.
2. **`Throwable`로 잡아요.** 결제 창에서 `TypeError`가 나도 케이크가 돌아와요.
3. **취소는 다시 던져요.** `Throwable`은 취소까지 잡으니 [[27-02_CancellationException_다루기|취소를 먼저 갈라]] 줘요.

취소했을 때 케이크는 일부러 되돌리지 않았어요. 기다림을 그만뒀을 뿐, 결제가 끝났는지는 모르거든요. 이런 판단은 가게가 정할 일이라 코드에 드러나게 둬요.

**코드: 자바스크립트에서 세 가지 결제 창을 물려 봐요.**

```js title="till.mjs" snippet="_examples/js-lab/menu/till.mjs#till"
const till = new Till({ ask: async won => won }, 1)
console.log(await Promise.all([till.sellCake(), till.sellCake()]))

const wrongType = new Till({ ask: async won => `${won}` }, 1)
console.log(await wrongType.sellCake())

const broken = new Till({ ask: async () => null.name }, 1)
console.log(await broken.sellCake())
```

**결과: 하나 남은 케이크는 한 번만 팔리고, 이상한 답은 문 앞에서 걸려요.**

```text title="node till.mjs"
[ '6500원을 받았어요', '다 팔렸어요' ]
결제 실패: 금액이 숫자가 아니에요
결제 실패: Cannot read properties of null (reading 'name')
```

## 5. 스스로 확인하기

- [ ] `main`이 끝난 뒤에 무엇이 불릴지 말할 수 있어요.
- [ ] 자바스크립트 함수 하나를 `external`로 적고, 온 값을 확인하는 문을 만들 수 있어요.
- [ ] JVM과 답이 다른 코드를 세 가지 이상 댈 수 있어요.
- [ ] 결제 창이 3초 안에 답하지 않으면 포기하게 `Till`을 고칠 수 있어요. 케이크를 되돌릴지도 정해 봐요.
- [ ] 배포용 파일의 크기를 재고, 줄일 곳을 까닭과 함께 고를 수 있어요.

## 6. 핵심 정리

Kotlin/JS의 어려움은 문법이 아니라 바탕에 있어요. 스레드가 하나이고, 숫자가 한 종류이고, 이웃에는 타입이 없어요. 문 앞에서 확인하고, 확인과 고치기를 붙이고, `Throwable`로 잡고, 양쪽에서 테스트해요. 이 네 가지 습관이면 웹에서도 코틀린답게 쓸 수 있어요.

## 이 개념이 쓰이는 코틀린 노트

- [[42-01_WebAssembly_기초]] — 같은 브라우저, 다른 형식
- [[45-01_멀티플랫폼_프로젝트_구성]] — 웹을 다른 타깃과 함께 두기
- [[60-06_Compose_웹_타깃]] — 화면까지 코틀린으로
