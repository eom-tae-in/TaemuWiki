---
id: "42-03"
title: Wasm의 JS 상호운용
part: "[[42-00_Kotlin_Wasm_지도]]"
type: concept
level: 3
scope: platform
platforms: [wasm]
stability: experimental
prereq:
  - "[[42-02_wasmJs와_wasmWasi_타깃]]"
  - "[[41-03_JS_상호운용]]"
related:
  - "[[41-05_JS에서의_코루틴]]"
  - "[[42-05_Wasm_디버깅]]"
aliases: [JsAny, JsReference, JsString, JsArray, JsException, ExperimentalWasmJsInterop, toJsReference]
examples:
  - _examples/wasm-lab/door/src/wasmJsMain/kotlin/door/ReceiptPrinter.kt
  - _examples/wasm-lab/door/src/wasmJsMain/kotlin/door/Calls.kt
  - _examples/wasm-lab/door/src/wasmJsMain/kotlin/door/Exports.kt
  - _examples/wasm-lab/door/src/wasmJsTest/kotlin/door/DoorTest.kt
  - _examples/wasm-lab/door/use.mjs
sources:
  - kotlin-docs:wasm-js-interop
  - kotlin-docs:wasm-faq
  - kotlin-docs:wasm-overview
checked_kotlin: "2.5.0"
checked_on: 2026-12-25
status: review
tags: [kotlin/wasm]
---

# 42-03. Wasm의 JS 상호운용 — 문이 좁은 대신 문에서 걸러요

> **한 줄 요약**: Wasm과 자바스크립트 사이는 **숫자, 글자, 함수, `JsAny`** 만 지나가요. 코틀린 객체는 속을 볼 수 없는 **번호표**로 바꿔 건네요.

![[42-03_doors.svg]]

- `dynamic`이 없어요. 모르는 것은 `JsAny`로 받아 확인해요.
- 클래스와 리스트는 못 내보내요. 함수와 번호표로 바꿔요.
- 자바스크립트가 던진 것은 `JsException`이에요. `Exception`으로는 안 잡혀요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[41-03_JS_상호운용|JS 타깃의 상호운용]]으로 `external`과 `@JsExport`를 배웠어요.
> **이 노트**는 같은 이름의 도구가 Wasm에서 무엇이 달라지는지 봐요.
> **다음**은 이 차이까지 놓고 [[42-04_Wasm과_JS_선택_기준|둘 가운데 고르는]] 일이에요.
>
> 이 노트의 목표
> 1. 경계를 지날 수 있는 타입과 없는 타입을 가를 수 있어요.
> 2. 코틀린 객체를 자바스크립트에 맡기고 돌려받을 수 있어요.
> 3. 잘못된 값이 들어왔을 때 무슨 일이 나는지 말할 수 있어요.
>
> 읽는 시간 약 17분 · 회독 레벨 3

## 1. 왜 필요할까

JS 타깃에서는 코틀린도 자바스크립트가 돼요. 같은 나라 안이라 객체를 그냥 건네요.

Wasm은 다른 나라예요. 코틀린의 `Cart`는 Wasm 엔진이 관리하는 물건이고, 자바스크립트의 객체는 자바스크립트 엔진의 물건이에요. 국경에서 바꿔 줄 수 있는 것과 없는 것이 갈려요.

## 2. 직관

극장의 물품 보관소를 떠올려요.

- 동전과 쪽지는 창구로 바로 주고받아요. 숫자와 글자예요.
- 큰 가방은 안에 두고 **번호표**만 줘요. 손님은 번호표로 가방을 열 수 없어요.
- 가방이 필요하면 번호표를 다시 내밀어요. 안에서 꺼내 일하고 결과만 알려 줘요.

> [!tip] 🧩 비유가 깨지는 지점
> 보관소는 번호표를 잃어버려도 가방이 남아요. 여기서는 번호표를 아무도 안 들고 있으면 엔진이 물건까지 치워요.

## 3. 정확한 정의

> [!warning] 🧪 실험적 · Kotlin 2.5.0의 Wasm과 JS 상호운용 — [공식 문서](https://kotlinlang.org/docs/wasm-js-interop.html)
> Kotlin/Wasm은 안정이지만 이 부분은 아직이에요. `@OptIn(ExperimentalWasmJsInterop::class)`를 적어요. 바꿀 때는 옮겨 갈 길을 준다고 적혀 있어요.

![[42-03_allowed.svg]]

- **`JsAny`**: 자바스크립트에서 온 것 모두의 부모예요. `external interface`도 이것을 이어받아요.
- **`JsReference<T>`**: 코틀린 객체를 가리키는 번호표예요. 자바스크립트는 들고만 있어요.
- **`JsException`**: 자바스크립트가 던진 것을 코틀린에서 받은 모양이에요.

## 4. 가장 작은 예제

**코드: 자바스크립트 한 줄을 코틀린 함수로 만들어요.**

```kotlin title="Calls.kt" snippet="_examples/wasm-lab/door/src/wasmJsMain/kotlin/door/Calls.kt#snippet"
/** 자바스크립트 한 줄. 최상위 함수의 몸통 전체여야 한다 */
fun wonText(price: Int): String =
    js("price.toLocaleString('ko-KR') + '원'")

private fun emptyOptions(): ReceiptOptions = js("({})")
```

`js("…")`는 **최상위 함수의 몸통 전체**일 때만 돼요. 다른 코드 사이에 끼워 넣으면 컴파일 오류예요. 매개변수 `price`를 글자 안에서 그대로 쓰는 점은 같아요.

패키지를 쓸 때는 JS 타깃과 거의 똑같이 적어요. 부모로 `JsAny`를 붙이는 것만 달라요.

**코드: 영수증 패키지의 모양이에요.**

```kotlin title="ReceiptPrinter.kt" snippet="_examples/wasm-lab/door/src/wasmJsMain/kotlin/door/ReceiptPrinter.kt#declarations"
external interface ReceiptOptions : JsAny {
    var width: Int?
    var currency: String?
}

external fun printReceipt(
    title: String,
    options: ReceiptOptions = definedExternally,
): String
```

**코드: 설정 객체를 채워 부르면 돼요.**

```kotlin title="Calls.kt" snippet="_examples/wasm-lab/door/src/wasmJsMain/kotlin/door/Calls.kt#options"
fun narrowReceipt(title: String): String =
    printReceipt(title, emptyOptions().apply { width = 8 })
```

## 5. 실행 과정 따라가기

이제 장바구니를 자바스크립트에 내줘요. 클래스에 `@JsExport`를 붙이면 "클래스에는 못 붙인다"는 오류로 멈춰요.

![[42-03_ticket.svg]]

**코드: 만들기, 담기, 세기를 함수 셋으로 내보내요.**

```kotlin title="Exports.kt" snippet="_examples/wasm-lab/door/src/wasmJsMain/kotlin/door/Exports.kt#export"
/** 클래스는 못 내보낸다. 번호표(JsReference)와 함수만 내보낸다 */
@JsExport
fun newCart(): JsReference<Cart> = Cart().toJsReference()

@JsExport
fun addTo(cart: JsReference<Cart>, price: Int, count: Int) {
    cart.get().add(price, count)
}

@JsExport
fun totalOf(cart: JsReference<Cart>): Int = cart.get().total
```

`Cart`는 평범한 코틀린 클래스예요. 안쪽 코드는 문을 몰라도 돼요.

**코드: 자바스크립트에서는 번호표를 들고 다녀요.**

```js title="use.mjs" snippet="_examples/wasm-lab/door/use.mjs#use"
const cart = door.newCart()
door.addTo(cart, 5000, 3)

console.log(cart, door.totalOf(cart))
console.log(door.menuNames())
```

**결과: 번호표의 속은 비어 보이고, 합계는 맞아요.**

```text title="node use.mjs"
[Object: null prototype] {} 15000
[ '라떼', '모카' ]
```

둘째 줄은 리스트를 배열로 바꿔 내보낸 결과예요.

**코드: 리스트는 `JsArray`로, 글자는 `JsString`으로 바꿔요.**

```kotlin title="Exports.kt" snippet="_examples/wasm-lab/door/src/wasmJsMain/kotlin/door/Exports.kt#list"
@JsExport
fun menuNames(): JsArray<JsString> =
    listOf("라떼", "모카").map { it.toJsString() }.toJsArray()
```

## 6. 내부에서는

숫자는 그대로 지나가요. 글자는 자바스크립트의 글자를 가리키는 손잡이로 지나가고, 코틀린이 속을 볼 때 읽어요. 그래서 건네는 것 자체는 싸요.

> [!note]- ⚙️ 구현 세부 · Kotlin 2.5.0 — 문을 지나는 값, `_examples/wasm-lab/door`
> 이 모듈처럼 만들어 Node.js 24, M1에서 쟀어요. 자바스크립트 함수를 천만 번 부르는 데 38.5ms, 글자를 백만 번 만들어 받는 데 52.7ms였어요. 한 번에 몇 나노초에서 몇십 나노초예요.

그래도 리스트를 바꾸는 일은 원소를 하나씩 옮겨요. 점 만 개를 화면에 그린다면 점마다 부르지 말고 배열 하나로 모아 건네요.

## 7. 다른 개념과의 관계

| | JS 타깃 | Wasm |
|---|---|---|
| 모르는 값 | `dynamic` | `JsAny` |
| `js("…")` 자리 | 어디나 | 최상위 함수의 몸통 |
| `@JsExport` | 클래스와 함수 | 최상위 함수만 |
| 모듈 | 다섯 가지 | ES 모듈만 |
| `external enum` | 돼요 | 안 돼요 |

- **[[41-05_JS에서의_코루틴|코루틴]]**: `await()`가 그대로 있어요. 돌아온 값이 `JsAny`의 하나라 한 번 더 바꿔요.

**코드: 재고를 `Promise`로 물어봐요.**

```kotlin title="Calls.kt" snippet="_examples/wasm-lab/door/src/wasmJsMain/kotlin/door/Calls.kt#promise"
/** 자바스크립트 쪽 함수라고 하자. 숫자는 JsNumber로 받는다 */
private fun askStock(name: String): Promise<JsNumber> =
    js("Promise.resolve(name === '라떼' ? 3 : 0)")

suspend fun stockOf(name: String): Int =
    askStock(name).await<JsNumber>().toInt()
```

## 8. 실전 판단 기준과 대안

내보내는 모양은 이렇게 골라요.

| 건네려는 것 | 고를 것 |
|---|---|
| 숫자, 글자, 참거짓 | 그대로 |
| 상태를 가진 코틀린 객체 | `JsReference`와 함수 몇 개 |
| 화면이 읽을 자료 | JSON 글자 하나로 만들어 건네기 |
| 짧은 목록 | `JsArray` |

자료가 깊고 크면 셋째 줄이 편해요. [[36-02_kotlinx.serialization_기초|직렬화]]로 글자를 만들면 자바스크립트는 `JSON.parse`로 읽어요.

브라우저의 화면 함수는 `kotlinx-browser` 라이브러리에 적혀 있어요. 직접 적기 전에 거기에 있는지 봐요.

**자바스크립트 쪽이 던졌을 때도 정해 둬요.**

![[42-03_catch.svg]]

**코드: `JsException`으로 잡아요.**

```kotlin title="Calls.kt" snippet="_examples/wasm-lab/door/src/wasmJsMain/kotlin/door/Calls.kt#failure"
private fun readPrice(json: String): Int = js("JSON.parse(json).price")

/** 자바스크립트가 던진 것은 JsException으로 온다. Exception은 아니다 */
fun priceIn(json: String): Int? =
    try { readPrice(json) } catch (failure: JsException) { null }
```

## 9. 흔한 오해와 실패 사례

**오해 1 — "Wasm은 타입이 엄격하니 잘못된 값은 막힌다."** 막히는 것도 있고, 조용히 바뀌는 것도 있어요.

![[42-03_shaped.svg]]

**코드: 자바스크립트에서 이상한 값을 넣어 봐요.**

```js title="use.mjs" snippet="_examples/wasm-lab/door/use.mjs#odd"
console.log(door.half('5000'), door.half('오천'), door.half(4999.9))
try { door.hello(5000) } catch (error) { console.log(`${error}`) }
try { door.totalOf({}) } catch (error) { console.log(`${error}`) }
```

**결과: `'오천'`이 0원이 됐어요.**

```text title="node use.mjs"
2500 0 2499
RuntimeError: illegal cast
kotlin.ClassCastException: JsReference doesn't contain a Kotlin type
```

`Int`로 받는 순간 자바스크립트의 숫자 바꾸기 규칙이 적용돼요. 코틀린 코드에 왔을 때는 이미 멀쩡한 `Int`라 확인할 방법이 없어요. 의심스러우면 `JsAny?`로 받아요.

> [!warning] ⚠️ 함정: `String`이라고 적었는데 숫자가 왔어요
> `RuntimeError`가 나고, 코틀린의 `catch (e: Throwable)`로도 못 잡아요. 게다가 받을 때가 아니라 그 글자를 **처음 쓸 때** 나요. 자세한 것은 [[42-05_Wasm_디버깅|디버깅 노트]]에 있어요.

**오해 2 — "`as`로 확인하면 된다."** `external interface`로 바꾸는 `as`는 늘 성공해요. 실행할 때 남아 있는 타입 정보가 없어서예요. `is`는 아예 컴파일되지 않아요. 모양은 `js("typeof value === 'number'")` 같은 함수로 확인해요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 문을 지나는 횟수를 줄여요. 작은 부탁 천 번보다 큰 부탁 한 번이 나아요.
- **안전성**: 바깥에서 오는 돈과 수량은 `JsAny?`로 받아 종류를 확인하고 바꿔요.
- **유지보수**: `js` 타깃과 함께 쓸 코드라면 좁은 쪽인 Wasm의 규칙에 맞춰 `webMain`에 적어요.

`generateTypeScriptDefinitions()`를 켜면 타입스크립트 설명 파일도 나와요. 실험적이고, 번호표는 `unknown`으로 적혀요. 화면 쪽 동료에게는 "그 값은 들고만 있으라"고 알려 줘요.

## 11. 확인 문제

1. `@JsExport fun menus(): List<String>`이 컴파일되지 않아요. 두 가지로 고쳐 봐요.
2. 자바스크립트 콜백이 `TypeError`를 던져요. `catch (e: Exception)`으로 잡힐까요?
3. `external fun count(): Int`인데 실제로는 `undefined`를 줘요. 코틀린은 무엇을 받을까요?
4. 자바스크립트가 번호표 대신 `{}`를 넘겼어요. 어떻게 될까요?

> [!example]- 🧩 정답과 해설
> 1. `JsArray<JsString>`으로 바꾸거나, JSON 글자 하나로 만들어 `String`으로 내보내요.
> 2. 안 잡혀요. `JsException`은 `Exception`의 자식이 아니라 `Throwable`의 자식이에요. `JsException`으로 잡아요.
> 3. 0이에요. 아무 말도 안 나와요. `JsAny?`로 받으면 `null`이 와서 알아챌 수 있어요.
> 4. `get()`에서 `ClassCastException`이 나요. 이것은 코틀린의 예외라 잡을 수 있어요.

## 12. 핵심 정리

Wasm과 자바스크립트는 다른 나라라, 숫자와 글자와 함수와 `JsAny`만 지나가요. 코틀린 객체는 `JsReference`라는 번호표로 바꿔 건네고 함수로 일을 시켜요. 못 지나는 타입은 컴파일러가 알려 주지만, 값이 틀린 것은 0으로 바뀌거나 프로그램을 멈춰요. 중요한 값은 `JsAny?`로 받아 종류부터 확인하고, 자바스크립트가 던진 것은 `JsException`으로 잡아요.

> [!note]- 🔎 이 노트에서 확인한 방법
> 2.5.0 컴파일러로 만든 모듈을 Node.js 24에서 불렀고, 같은 내용을 테스트로 남겼어요. 못 지나는 타입과 `js("…")`의 자리는 일부러 틀려서 나온 오류로 확인했어요. `external enum`도 그렇게 확인했어요.

## 이 개념이 쓰이는 코틀린 노트

- [[42-99_Kotlin_Wasm_복습]] — 번호표로 만든 계산대
- [[44-03_expect와_actual]] — 웹 둘과 앱이 서로 다른 구현을 가질 때
- [[60-06_Compose_웹_타깃]] — Compose 화면에서 브라우저 함수 부르기
