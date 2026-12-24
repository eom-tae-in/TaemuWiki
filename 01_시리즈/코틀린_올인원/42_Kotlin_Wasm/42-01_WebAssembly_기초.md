---
id: "42-01"
title: WebAssembly 기초
part: "[[42-00_Kotlin_Wasm_지도]]"
type: concept
level: 2
scope: platform
platforms: [wasm]
stability: stable
since: "2.5.0"
prereq:
  - "[[06-04_브라우저_실행_환경]]"
  - "[[39-01_플랫폼별_컴파일_파이프라인]]"
related:
  - "[[40-01_JVM_기초]]"
  - "[[41-01_JS_실행_모델]]"
  - "[[42-02_wasmJs와_wasmWasi_타깃]]"
aliases: [WebAssembly, 웹어셈블리, Wasm, WasmGC, wat 파일, 선형 메모리, linear memory]
examples:
  - _examples/wasm-lab/counter/src/wasmJsMain/kotlin/counter/Counter.kt
  - _examples/wasm-lab/counter/imports.mjs
sources:
  - kotlin-docs:wasm-overview
  - kotlin-docs:wasm-faq
  - kotlin-docs:whatsnew25
  - wasm-spec:core-introduction
  - wasm-spec:gc-overview
  - wasm-docs:features
checked_kotlin: "2.5.0"
checked_on: 2026-12-25
status: review
tags: [kotlin/wasm]
---

# 42-01. WebAssembly 기초 — 브라우저 안에 가상 머신이 하나 더 있어요

> **한 줄 요약**: WebAssembly는 어느 컴퓨터에서나 같은 뜻인 **낮은 수준의 명령 파일**이에요. 코틀린은 그 파일을 만들고, 브라우저 안의 엔진이 돌려요.

![[42-01_layers.svg]]

- 숫자는 JVM처럼 나뉘어 있어요. `Int`는 32비트, `Long`은 64비트 그대로예요.
- 혼자서는 계산밖에 못 해요. 화면도 시계도 바깥에 부탁해요.
- 코틀린은 메모리를 엔진이 치우는 방식을 써요. 그래서 새 브라우저가 필요해요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 같은 소스가 [[39-01_플랫폼별_컴파일_파이프라인|플랫폼마다 다른 결과물]]이 되는 것을 봤어요.
> **이 노트**는 그 가운데 `.wasm` 파일을 열어, 무엇이 들었고 무엇이 있어야 도는지 봐요.
> **다음**은 이 파일을 [[42-02_wasmJs와_wasmWasi_타깃|어디서 돌릴지]] 정하는 일이에요.
>
> 이 노트의 목표
> 1. Wasm이 자바스크립트와도 JVM과도 어떻게 다른지 말할 수 있어요.
> 2. 짧은 함수가 어떤 명령이 되는지 읽을 수 있어요.
> 3. 내 손님의 브라우저에서 돌지 판단할 수 있어요.
>
> 읽는 시간 약 13분 · 회독 레벨 2

## 1. 왜 필요할까

브라우저가 아는 말은 오래도록 자바스크립트 하나였어요. 다른 언어로 웹을 만들려면 자바스크립트로 옮겨야 했고, 옮기면서 뜻이 달라지는 곳이 생겨요. [[41-04_JS에서_달라지는_동작|숫자가 한 종류]]뿐인 것이 대표예요.

그래서 브라우저 회사들이 모여, 특정 언어의 것이 아닌 낮은 수준의 형식을 하나 정했어요. C도 Rust도 코틀린도 그것으로 옮길 수 있어요.

## 2. 직관

공장의 로봇 팔을 떠올려요. 로봇은 "라떼 세 잔 값을 내 줘"를 몰라요. "5000을 올려", "3을 올려", "둘을 곱해"만 알아요.

- 사람이 쓴 요리법이 코틀린 소스예요.
- 로봇이 읽는 동작 목록이 `.wasm` 파일이에요.
- 로봇은 상자 안에 있어요. 밖의 물건은 창구로 부탁해서 받아요.

> [!tip] 🧩 비유가 깨지는 지점
> 로봇은 목록을 한 줄씩 읽으며 움직여요. 브라우저의 엔진은 목록 전체를 먼저 확인하고 그 컴퓨터의 기계어로 바꾼 뒤 돌려요. 그래서 빨라요.

## 3. 정확한 정의

> [!quote] 📜 명세 — [WebAssembly Core, Introduction](https://webassembly.github.io/spec/core/intro/introduction.html)
> 안전하고, 어디서나 돌고, 낮은 수준인 코드 형식이에요. 실행이 빠르고 파일이 작은 것을 목표로 해요. 둘레의 환경에는 직접 닿을 수 없고, 바깥이 건네준 함수를 불러서만 닿아요.

- **WebAssembly(Wasm)**: 위의 형식과 그 명령의 뜻을 정한 표준이에요.
- **모듈**: `.wasm` 파일 하나예요. 바깥에 부탁할 것과 바깥에 내줄 것의 목록이 들어 있어요.
- **WasmGC**: "칸이 둘인 물건을 하나 만들어 줘"라고 부탁하는 명령들이에요. 치우는 일은 엔진의 [[02-03_객체_수명과_가비지_컬렉션|가비지 컬렉터]]가 해요.

![[42-01_memory.svg]]

> [!note] 🕰️ Kotlin 2.5.0부터 — [Kotlin/Wasm이 안정 단계](https://kotlinlang.org/docs/whatsnew25.html)
> 2.2.20에서 베타였다가 2.5.0에서 안정이 됐어요. 빠진 것이 몇 있어요. [[42-02_wasmJs와_wasmWasi_타깃|다음 노트]]에서 나눠 봐요.

## 4. 가장 작은 예제

**코드: 라떼 세 잔의 값을 내요.**

```kotlin title="Counter.kt" snippet="_examples/wasm-lab/counter/src/wasmJsMain/kotlin/counter/Counter.kt#counter"
class Menu(val name: String, val price: Int)

fun total(price: Int, count: Int): Int = price * count
fun totalOf(menu: Menu, count: Int): Int = total(menu.price, count)

fun main() {
    println(totalOf(Menu("라떼", 5_000), 3))
}
```

**코드: 읽을 수 있는 글로도 만들어 달라고 해요.**

```kotlin title="build.gradle.kts" snippet="_examples/wasm-lab/counter/build.gradle.kts#target"
kotlin {
    wasmJs {
        nodejs()
        binaries.executable()
        compilerOptions {
            // 읽을 수 있는 글도 함께 만든다
            freeCompilerArgs.add("-Xwasm-generate-wat")
        }
    }
}
```

`.wasm`은 숫자 덩어리라 눈으로 못 읽어요. 같은 내용을 글로 적은 것이 `.wat` 파일이에요.

**결과: `total` 함수예요. 이름 뒤에 붙은 번호는 지우고 옮겼어요.**

```text title="counter.wat"
(func $counter.total
    (param $0_price i32)
    (param $1_count i32) (result i32)
    local.get $0_price
    local.get $1_count
    i32.mul
    return)
```

`i32`는 32비트 정수예요. 코틀린의 `Int`가 그대로 왔어요.

## 5. 실행 과정 따라가기

Wasm은 [[40-02_JVM_바이트코드_읽기|JVM 바이트코드]]처럼 쟁반(스택) 하나를 두고 일해요.

![[42-01_stack.svg]]

브라우저가 이 파일을 돌리는 차례예요.

1. `counter.mjs`를 읽어요. 이 자바스크립트가 `.wasm` 파일을 받아 와요.
2. 엔진이 명령을 확인해요. 쟁반에 숫자가 하나뿐인데 곱하려는 곳이 있으면 여기서 거절해요.
3. 기계어로 바꿔요. 파일을 받는 동안 앞부분부터 바꿀 수 있어요.
4. 부탁한 함수들을 이어 주고 `main`을 불러요.

## 6. 내부에서는

무엇을 부탁하는지는 파일을 열면 보여요.

**코드: 모듈이 가져오는 것을 찍어 봐요.**

```js title="imports.mjs" snippet="_examples/wasm-lab/counter/imports.mjs#imports"
const file = readFileSync(process.argv[2])
const module = new WebAssembly.Module(file, {
  builtins: ['js-string'], importedStringConstants: "'",
})
for (const { module: place, name } of WebAssembly.Module.imports(module)) {
  console.log(place, name)
}
```

**결과: 배포용으로 줄인 파일이에요. 열한 줄 가운데 앞의 다섯이에요.**

```text title="node imports.mjs counter.wasm"
js_code kotlin.createJsError
js_code kotlin.wasm.internal.jsThrow
js_code kotlin.wasm.internal.isNullish
js_code kotlin.wasm.internal.itoa32_$external_fun
js_code kotlin.io.printlnImpl
```

마지막 줄이 우리의 `println`이에요. 나머지는 예외를 던지고 숫자를 글자로 바꾸는 데 써요.

![[42-01_imports.svg]]

클래스도 볼까요? `Menu`는 칸이 둘인데 만들어진 물건은 칸이 여섯이에요.

> [!note]- ⚙️ 구현 세부 · Kotlin 2.5.0 — `Menu`의 여섯 칸, `_examples/wasm-lab/counter`
> 앞의 네 칸은 어떤 함수를 부를지 찾는 표 둘, 타입 정보, 해시를 적어 둘 칸이에요. 이 모듈의 `.wat` 파일에서 봤어요. 그 뒤에 `name`과 `price`가 와요. 배포용으로 줄이면 안 쓰는 칸이 사라질 수 있어요.

`main` 하나짜리 이 프로그램의 `.wasm`은 27,510바이트예요. 배포용으로 줄이면 1,740바이트가 돼요. 줄이는 일은 `wasm-opt`라는 도구가 해요.

## 7. 다른 개념과의 관계

- **[[40-01_JVM_기초|JVM]]**: 둘 다 쟁반을 쓰는 가상 머신이에요. JVM에는 큰 표준 라이브러리가 딸려 있고, Wasm에는 아무것도 없어요. 그래서 파일에 넣어 가요.
- **[[41-01_JS_실행_모델|JS 실행 모델]]**: 브라우저에서 둘은 같은 스레드에 살아요. 한 작업이 길면 화면이 서는 것도 같아요.
- **[[39-02_언어_보장과_플랫폼_차이|플랫폼 차이]]**: 숫자, 0으로 나누기, 배열의 범위가 JVM과 같게 나와요.

> [!info] 🖥️ 플랫폼: Wasm — [배열의 범위 확인](https://kotlinlang.org/docs/wasm-faq.html)
> 범위 밖을 읽으면 `IndexOutOfBoundsException`이에요. 빠르게 하려고 이 확인을 끄는 옵션이 있는데, 끄면 코틀린이 잡을 수 없는 멈춤이 돼요. 켜 두는 것이 기본이에요.

## 8. 실전 판단 기준과 대안

**손님의 브라우저가 먼저예요.**

![[42-01_browsers.svg]]

버전은 엔진이 WasmGC를 받아들인 때와 같아요. 사내 도구처럼 브라우저를 정할 수 있으면 걱정이 적어요. 오래된 기기가 섞이면 [[42-04_Wasm과_JS_선택_기준|JS로 만든 것을 함께]] 둬요.

못 도는 엔진을 만나면 만들어진 `.mjs`가 이렇게 알려 줘요.

```text fragment
Please make sure that your runtime environment supports the latest
version of Wasm GC and Exception-Handling proposals.
```

예외를 다루는 명령에는 옛것과 새것이 있어요. `wasmJs`는 더 많은 브라우저에서 돌도록 옛것이 기본이에요. 새것은 `-Xwasm-use-new-exception-proposal`로 켜요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "Wasm이 자바스크립트를 대신한다."** 대신하지 못해요. 화면을 고치려면 자바스크립트 함수를 불러야 하고, `.wasm`을 불러오는 것부터 자바스크립트예요.

**오해 2 — "Wasm이면 빠르다."** 일에 따라 달라요. `Long` 계산은 크게 빨라지고, 글자를 다루는 일은 오히려 느렸어요. [[42-04_Wasm과_JS_선택_기준|재어 본 숫자]]가 있어요.

**오해 3 — "컴파일된 파일이라 비밀이 지켜진다."** `.wat`으로 되돌려 읽는 데 명령 한 줄이면 돼요. 열쇠나 비밀번호를 넣지 않아요.

> [!warning] ⚠️ 함정: `.wasm` 파일을 더블 클릭한 HTML에서 열어요
> 브라우저는 내 컴퓨터의 파일을 바로 열 때 `.wasm`을 받아 오지 못하게 막아요. 개발할 때도 작은 웹 서버를 거쳐요. Gradle의 브라우저 실행 태스크가 서버를 함께 띄워 줘요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 첫 화면까지의 시간에는 내려받는 크기가 들어가요. 배포용으로 만들고, 눌러서 보내는지 확인해요.
- **안전성**: 상자 밖으로는 못 나가요. 하지만 상자 안의 계산이 틀리는 것은 막아 주지 않아요.
- **유지보수**: 컴파일러가 새 Wasm 기능을 쓰기 시작하면 필요한 브라우저도 올라가요. 코틀린을 올릴 때 [지원 표](https://webassembly.org/features/)를 함께 봐요.

## 11. 확인 문제

1. `.wasm` 파일이 가져오는 목록에 네트워크 함수가 없어요. 이 모듈이 몰래 어딘가로 정보를 보낼 수 있을까요?
2. JVM에서는 `Int.MAX_VALUE + 1`이 음수가 돼요. Wasm에서는요?
3. 옛 언어들은 WasmGC 없이도 Wasm으로 옮겨졌어요. 어떻게 메모리를 치웠을까요?
4. 사내 태블릿이 iPadOS 17이에요. Kotlin/Wasm으로 만든 화면이 뜰까요?

> [!example]- 🧩 정답과 해설
> 1. 스스로는 못 해요. 다만 함께 온 자바스크립트가 대신 보낼 수는 있어요. 둘을 같이 봐야 해요.
> 2. 똑같이 음수예요. `i32`도 32비트에서 넘쳐요.
> 3. 바이트 배열 하나를 받아 스스로 나눠 쓰고, 청소하는 코드도 파일에 넣었어요. 그만큼 파일이 커져요.
> 4. 안 떠요. Safari 18.2부터예요. 태블릿을 올리거나 JS로 만든 것을 함께 둬요.

## 12. 핵심 정리

WebAssembly는 쟁반에 값을 올리고 계산하는 낮은 명령의 모음이고, 브라우저가 확인하고 기계어로 바꿔 돌려요. 숫자의 뜻은 JVM과 같아요. 바깥일은 가져온 함수로만 할 수 있어서, 브라우저에서는 늘 자바스크립트와 짝을 지어요. 코틀린은 물건을 엔진에 맡기는 WasmGC를 쓰고, 그래서 Chrome 119, Firefox 120, Safari 18.2부터 돌아요.

> [!note]- 🔎 이 노트에서 확인한 방법
> 2.5.0 컴파일러를 직접 불러 만든 파일을 Node.js 24에서 돌렸어요. 줄인 크기는 Gradle 플러그인이 쓰는 `wasm-opt` 옵션을 그대로 써서 쟀어요. 브라우저 버전은 공식 문서와 WebAssembly의 지원 표에서 읽었고, 오래된 브라우저에서 돌려 보지는 않았어요.

## 이 개념이 쓰이는 코틀린 노트

- [[42-02_wasmJs와_wasmWasi_타깃]] — 부탁할 상대가 다른 두 타깃
- [[42-05_Wasm_디버깅]] — 만들어진 명령에서 코틀린의 줄로 돌아오기
- [[60-06_Compose_웹_타깃]] — 화면까지 Wasm으로
