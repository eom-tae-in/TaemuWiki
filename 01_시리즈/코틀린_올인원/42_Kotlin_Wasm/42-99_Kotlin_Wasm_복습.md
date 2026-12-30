---
id: "42-99"
title: Kotlin Wasm 복습
part: "[[42-00_Kotlin_Wasm_지도]]"
type: review
level: 2
scope: platform
platforms: [wasm]
stability: stable
prereq:
  - "[[42-01_WebAssembly_기초]]"
  - "[[42-02_wasmJs와_wasmWasi_타깃]]"
  - "[[42-03_Wasm의_JS_상호운용]]"
  - "[[42-04_Wasm과_JS_선택_기준]]"
  - "[[42-05_Wasm_디버깅]]"
related:
  - "[[41-99_Kotlin_JS_복습]]"
aliases: [코틀린 Wasm 정리, Wasm 계산대]
examples:
  - _examples/wasm-lab/door/src/wasmJsMain/kotlin/door/review/Till.kt
  - _examples/wasm-lab/door/src/wasmJsTest/kotlin/door/review/TillTest.kt
  - _examples/wasm-lab/door/till.mjs
sources:
  - kotlin-docs:wasm-overview
  - kotlin-docs:wasm-js-interop
checked_kotlin: "2.5.0"
checked_on: 2026-12-25
status: review
tags: [kotlin/wasm]
---

# 42-99. Kotlin Wasm 복습

> **한 줄 요약**: Kotlin/Wasm은 **안쪽은 JVM을 닮고 바깥은 자바스크립트**인 곳이에요. 안쪽 코드는 그대로 두고, 둘이 만나는 문에만 신경을 써요.

![[42-99_map.svg]]

- 숫자, 예외, 범위 확인은 JVM에서 배운 대로예요.
- 문에서는 지날 수 있는 타입이 정해져 있어요.
- 고를 때는 화면, 브라우저, 하는 일의 차례로 물어요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 42 파트의 다섯 편으로 Wasm의 안과 밖을 봤어요.
> **이 노트**는 새로운 내용 없이, [[41-99_Kotlin_JS_복습|JS 복습의 계산대]]를 Wasm으로 옮기며 모아 봐요.
> **다음**은 가상 머신이 아예 없는 [[43-01_Native_실행_모델|Kotlin/Native]]예요.
>
> 이 노트의 목표
> 1. JS로 만든 코틀린을 Wasm으로 옮길 때 고칠 곳을 짚을 수 있어요.
> 2. 막힌 증상을 보고 문의 문제인지 안쪽의 문제인지 가를 수 있어요.
> 3. 두 웹 타깃 가운데 고른 까닭을 말할 수 있어요.
>
> 읽는 시간 약 11분 · 회독 레벨 2

## 1. 한 문장씩 떠올리기

오른쪽을 가리고 먼저 말해 봐요.

| 노트 | 한 문장 |
|---|---|
| [[42-01_WebAssembly_기초\|42-01 기초]] | 낮은 명령의 파일을 브라우저 안의 엔진이 돌려요 |
| [[42-02_wasmJs와_wasmWasi_타깃\|42-02 두 타깃]] | 옆에 자바스크립트가 있으면 `wasmJs`예요 |
| [[42-03_Wasm의_JS_상호운용\|42-03 상호운용]] | 숫자, 글자, 함수, `JsAny`, 번호표만 지나요 |
| [[42-04_Wasm과_JS_선택_기준\|42-04 고르기]] | Compose 화면이면 Wasm, HTML이면 JS예요 |
| [[42-05_Wasm_디버깅\|42-05 디버깅]] | 자리 번호를 소스 맵으로 되돌려요 |

## 2. 서로 이어지는 규칙

**엔진이 하는 일이 많을수록 새 브라우저가 필요해요.** 메모리 정리를 엔진에 맡겨서 파일이 작아졌고, 그 대신 Safari 18.2보다 오래된 곳을 잃었어요. 그래서 고르는 기준의 첫 줄이 브라우저예요.

**문은 값을 고쳐서라도 들여보내요.** 글자 `"오천"`이 `Int` 0이 되는 까닭이에요. 문을 지난 뒤에는 되돌아볼 방법이 없으니, 확인은 문 **앞**에서 해요.

**안쪽에서 난 일은 예외, 문에서 난 일은 셋 중 하나예요.** 조용한 0, `JsException`, 트랩. 마지막은 잡을 수 없으니 앞의 확인이 더 값져요.

## 3. 퀴즈

**퀴즈 1 — 증상으로 까닭 맞히기.**

1. 동료의 아이패드에서만 화면이 하얘요.
2. `RuntimeError: illegal cast`가 나는데 `catch`에는 아무것도 안 걸려요.
3. `unresolved reference 'js'`로 컴파일이 멈춰요.
4. 오류 보고에 `wasm-function[15]`만 적혀 있어요.

**퀴즈 2 — 고르기.** `js`, `wasmJs`, `wasmWasi`, 둘 다. 무엇을 켤까요?

1. 안드로이드 앱의 Compose 화면을 최신 브라우저에 올려요.
2. 같은 화면을 3년 된 전화기에서도 봐야 해요.
3. React 화면에 할인 규칙을 넣어요.
4. Wasmtime에서 도는 작은 변환기를 만들어요.

**퀴즈 3 — 결과 맞히기.** 문은 이렇게 생겼어요. `half('9')`, `half('구')`는 무엇을 줄까요?

```kotlin fragment
@JsExport
fun half(price: Int): Int = price / 2
```

**퀴즈 4 — 틀린 말 찾기.** 어느 것이 틀렸을까요?

1. "`1 / 0`은 Wasm에서 0이 돼요."
2. "번호표를 받은 자바스크립트는 그 안의 값을 읽을 수 없어요."
3. "2.5.0에서도 `js("…")`에는 옵트인이 필요해요."

> [!example]- 🧩 정답과 해설
> 1. ① iPadOS가 오래돼 WasmGC를 몰라요. ② 글자라고 적은 곳에 다른 것이 왔고, 엔진이 멈춘 트랩이에요. ③ `wasmWasi`나 공통 코드에 자바스크립트를 적었어요. ④ 배포용 빌드라 이름이 없어요. ([[42-01_WebAssembly_기초|42-01]], [[42-05_Wasm_디버깅|42-05]], [[42-02_wasmJs와_wasmWasi_타깃|42-02]])
> 2. ① `wasmJs`. ② 둘 다. ③ `js`. ④ `wasmWasi`. ([[42-04_Wasm과_JS_선택_기준|42-04]])
> 3. 4와 0이에요. 앞은 9로, 뒤는 0으로 바뀌어 들어와요. ([[42-03_Wasm의_JS_상호운용|42-03]])
> 4. 첫째예요. `ArithmeticException`이 나요. 0이 되는 것은 JS 타깃이에요. ([[41-04_JS에서_달라지는_동작|41-04]])

## 4. 한 프로그램으로 모아 보기

하나 남은 케이크를 파는 계산대를 Wasm으로 옮겨요. 결제 창은 여전히 자바스크립트의 것이에요.

![[42-99_till.svg]]

**코드: `dynamic`이 `JsAny?`가 됐어요.**

```kotlin title="Till.kt" snippet="_examples/wasm-lab/door/src/wasmJsMain/kotlin/door/review/Till.kt#outside"
/** 결제 창은 이미 자바스크립트로 있다. 무엇이 올지는 돌려 봐야 안다 */
external interface PayWindow : JsAny {
    fun ask(won: Int): Promise<JsAny?>
}

private fun isNumber(value: JsAny?): Boolean =
    js("typeof value === 'number'")

private fun wonFrom(raw: JsAny?): Int {
    require(isNumber(raw)) { "금액이 숫자가 아니에요" }
    return raw!!.unsafeCast<JsNumber>().toInt()
}
```

`Promise<JsNumber>`라고 적고 싶어져요. 그러면 확인할 자리가 사라져요.

**코드: 계산대는 `@JsExport`가 빠진 것 말고는 그대로예요.**

```kotlin title="Till.kt" snippet="_examples/wasm-lab/door/src/wasmJsMain/kotlin/door/review/Till.kt#till"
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

`catch (failure: Throwable)`은 여기서도 필요해요. 자바스크립트가 던진 것은 `Exception`이 아니에요.

**코드: 번호표를 내주는 함수와, 번호표를 받아 파는 함수예요.**

```kotlin title="Till.kt" snippet="_examples/wasm-lab/door/src/wasmJsMain/kotlin/door/review/Till.kt#export"
private val shop = CoroutineScope(SupervisorJob() + Dispatchers.Default)

@JsExport
fun openTill(payWindow: PayWindow, cakes: Int): JsReference<Till> =
    Till(payWindow, cakes).toJsReference()

@JsExport
fun sellCake(till: JsReference<Till>): Promise<JsAny?> =
    shop.promise { till.get().sellCake().toJsString() }
```

`suspend` 함수도 못 내보내니 `promise { }`로 감쌌어요. 스코프를 하나 만들어 둬서, 가게를 닫을 때 한꺼번에 취소할 수 있어요.

**코드: 자바스크립트에서 세 가지 결제 창을 물려 봐요.**

```js title="till.mjs" snippet="_examples/wasm-lab/door/till.mjs#till"
const till = openTill({ ask: async won => won }, 1)
console.log(await Promise.all([sellCake(till), sellCake(till)]))

const wrongType = openTill({ ask: async won => `${won}` }, 1)
console.log(await sellCake(wrongType))

const broken = openTill({ ask: async () => null.name }, 1)
console.log(await sellCake(broken))
```

**결과: 앞의 두 줄은 JS 때와 똑같고, 마지막 글만 길어졌어요. 끝은 줄였어요.**

```text title="node till.mjs"
[ '6500원을 받았어요', '다 팔렸어요' ]
결제 실패: 금액이 숫자가 아니에요
결제 실패: Non-Kotlin exception TypeError: Cannot read properties of null …
```

손님에게는 이 글을 그대로 보이지 않아요. 기록에 남기고, 화면에는 "다시 시도해 주세요"를 보여 줘요.

## 5. 스스로 확인하기

- [ ] 지원할 브라우저 목록을 보고 Kotlin/Wasm을 쓸 수 있는지 말할 수 있어요.
- [ ] 코틀린 클래스 하나를 번호표와 함수로 바꿔 자바스크립트에 내줄 수 있어요.
- [ ] 바깥에서 온 값을 `JsAny?`로 받아 종류를 확인하고 바꿀 수 있어요.
- [ ] 개발용 스택의 자리 번호에서 코틀린의 줄을 찾을 수 있어요.
- [ ] 계산대의 규칙을 `commonMain`으로 옮기고, `js`와 `wasmJs`에 문만 따로 둘 수 있어요.

## 6. 핵심 정리

Kotlin/Wasm의 안쪽은 JVM에서 배운 코틀린 그대로예요. 달라지는 곳은 둘이에요. 돌릴 수 있는 브라우저가 정해져 있고, 자바스크립트와는 좁은 문으로만 오가요. 문에서는 `JsAny?`로 받아 확인하고, 객체는 번호표로 건네고, `Throwable`로 잡아요. 규칙을 문에서 떼어 두면 JS와 Wasm을 바꿔 끼우는 일이 작아져요.

## 이 개념이 쓰이는 코틀린 노트

- [[43-01_Native_실행_모델]] — 가상 머신 없이 도는 코틀린
- [[45-02_코드_공유_전략]] — 규칙과 문을 나누는 방법
- [[60-06_Compose_웹_타깃]] — 화면까지 코틀린으로
