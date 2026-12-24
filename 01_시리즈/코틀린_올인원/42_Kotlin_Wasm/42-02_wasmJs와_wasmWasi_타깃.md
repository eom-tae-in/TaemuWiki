---
id: "42-02"
title: wasmJs와 wasmWasi 타깃
part: "[[42-00_Kotlin_Wasm_지도]]"
type: concept
level: 2
scope: platform
platforms: [wasm]
stability: stable
since: "2.5.0"
prereq:
  - "[[42-01_WebAssembly_기초]]"
  - "[[41-02_JS_타깃_설정과_모듈]]"
related:
  - "[[07-05_안정성_단계와_opt-in]]"
  - "[[44-02_타깃과_소스셋]]"
  - "[[42-04_Wasm과_JS_선택_기준]]"
aliases: [wasmJs, wasmWasi, WASI, webMain, Wasmtime, 컴포넌트 모델]
examples:
  - _examples/wasm-lab/clock/build.gradle.kts
  - _examples/wasm-lab/clock/src/commonMain/kotlin/clock/Sign.kt
  - _examples/wasm-lab/clock/src/wasmJsMain/kotlin/clock/Main.kt
  - _examples/wasm-lab/clock/src/wasmWasiMain/kotlin/clock/Main.kt
sources:
  - kotlin-docs:wasm-overview
  - kotlin-docs:wasm-wasi
  - kotlin-docs:wasm-faq
  - kotlin-docs:components-stability
  - kotlin-docs:whatsnew2220
  - kotlin-docs:whatsnew2420
  - kotlin-docs:whatsnew25
checked_kotlin: "2.5.0"
checked_on: 2026-12-25
status: review
tags: [kotlin/wasm]
---

# 42-02. wasmJs와 wasmWasi 타깃 — 옆에 누가 있느냐로 갈려요

> **한 줄 요약**: Kotlin/Wasm의 타깃은 둘이에요. 옆에 **자바스크립트가 있으면** `wasmJs`, **WASI만 있으면** `wasmWasi`예요.

![[42-02_two.svg]]

- 웹 화면을 만든다면 고민 없이 `wasmJs`예요.
- 공통 코드는 두 타깃이 그대로 나눠 써요. 바깥에 부탁하는 코드만 갈려요.
- 2.5.0에서 안정이 된 것은 안쪽이에요. 자바스크립트와 주고받는 문은 아직 실험적이에요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** Wasm은 [[42-01_WebAssembly_기초|받은 함수로만 바깥에 닿는다]]는 것을 봤어요.
> **이 노트**는 그 함수를 누가 주느냐에 따라 타깃을 고르고 설정해요.
> **다음**은 자바스크립트가 옆에 있을 때 [[42-03_Wasm의_JS_상호운용|주고받는 방법]]이에요.
>
> 이 노트의 목표
> 1. 두 타깃이 각각 어디서 도는지 말할 수 있어요.
> 2. Gradle 파일에 타깃을 적고 돌려 볼 수 있어요.
> 3. 무엇이 안정이고 무엇이 아닌지 가려서 쓸 수 있어요.
>
> 읽는 시간 약 13분 · 회독 레벨 2

## 1. 왜 필요할까

`.wasm` 파일은 혼자서 시계도 못 봐요. 누군가 "지금 시각"을 돌려주는 함수를 건네야 해요.

브라우저에서는 자바스크립트가 건네줘요. 그런데 Wasm을 브라우저 밖에서도 돌리기 시작했어요. 서버의 작은 플러그인이나 기기 위의 프로그램이에요. 거기에는 자바스크립트가 없어요. 그래서 "바깥이 건네줄 함수의 이름표"를 따로 정했어요.

## 2. 직관

출장 요리사를 떠올려요. 요리법은 같아요. 주방이 달라요.

- `wasmJs`는 **집주인이 옆에 있는 주방**이에요. 무엇이든 물어보고 시킬 수 있어요.
- `wasmWasi`는 **규격이 정해진 공용 주방**이에요. 규격표에 있는 도구는 어느 지점에나 있고, 없는 것은 없어요.

> [!tip] 🧩 비유가 깨지는 지점
> 요리사 한 사람이 두 주방을 다닐 수 있어요. 코틀린은 두 번 컴파일해요. 파일이 따로 나오고 서로 바꿔 쓸 수 없어요.

## 3. 정확한 정의

- **`wasmJs`**: 브라우저와 Node.js에서 도는 타깃이에요. `.wasm`과 자바스크립트 파일이 함께 나와요.
- **WASI**: Wasm 프로그램이 시계, 파일, 표준 출력에 닿는 함수의 이름과 모양을 정한 표준이에요.
- **`wasmWasi`**: WASI만 있으면 도는 타깃이에요.

> [!info] 🖥️ 플랫폼: Wasm — [Kotlin/Wasm과 WASI](https://kotlinlang.org/docs/wasm-wasi.html)
> 지금 지원하는 것은 WASI 0.1(Preview 1)이에요. 0.2는 뒤의 버전에서 할 예정이에요. 공식 튜토리얼은 Node.js, Wasmtime, Deno, WasmEdge에서 돌리는 방법을 다뤄요.

**2.5.0의 "안정"에는 선이 있어요.**

![[42-02_stability.svg]]

`wasmWasi`는 안정 범위 안이지만 확인을 덜 받았어요. 문서에 따르면 코틀린 팀의 테스트가 `wasmJs`보다 좁고, IDE에서 멈춰 보는 기능이 없어요.

## 4. 가장 작은 예제

가게 문 앞의 팻말이에요. 규칙은 공통 코드에 둬요.

**코드: 공통 코드는 어디서 도는지 몰라요.**

```kotlin title="commonMain/Sign.kt" snippet="_examples/wasm-lab/clock/src/commonMain/kotlin/clock/Sign.kt#common"
/** 문 앞의 팻말. 9시부터 18시까지 연다 (한국 시각) */
fun signAt(now: Instant): String {
    val hour = ((now + 9.hours).epochSeconds / 3_600 % 24).toInt()
    val sign = if (hour in 9..<18) "열었어요" else "닫았어요"
    return "$sign ($hour 시)"
}
```

**코드: 타깃 둘을 켜요.**

```kotlin title="build.gradle.kts" snippet="_examples/wasm-lab/clock/build.gradle.kts#targets"
kotlin {
    wasmJs {
        nodejs()
        binaries.executable()
    }
    wasmWasi {
        nodejs()
        binaries.executable()
    }
}
```

`wasmWasi`를 적으려면 파일 맨 위에 옵트인이 필요해요.

```kotlin fragment
@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
```

## 5. 실행 과정 따라가기

두 타깃에 `main`을 하나씩 둬요.

**코드: 자바스크립트가 있으면 물어볼 수 있어요.**

```kotlin title="wasmJsMain/Main.kt" snippet="_examples/wasm-lab/clock/src/wasmJsMain/kotlin/clock/Main.kt#js"
/** 자바스크립트가 옆에 있으니 물어볼 수 있다 */
fun runtimeName(): String =
    js("typeof window === 'undefined' ? 'Node.js' : '브라우저'")

fun main() {
    println("${runtimeName()}: ${signAt(Clock.System.now())}")
}
```

**코드: WASI 쪽에는 물어볼 자바스크립트가 없어요.**

```kotlin title="wasmWasiMain/Main.kt" snippet="_examples/wasm-lab/clock/src/wasmWasiMain/kotlin/clock/Main.kt#wasi"
/** 옆에 자바스크립트가 없다. js("…")를 적으면 컴파일되지 않는다 */
fun main() {
    println("WASI: ${signAt(Clock.System.now())}")
}
```

**결과: 둘 다 Node.js에서 돌렸어요. 새벽 1시라 닫혀 있어요.**

```text title="wasmJs, wasmWasi"
Node.js: 닫았어요 (1 시)
WASI: 닫았어요 (1 시)
```

`Clock.System.now()`는 같은 글자인데, 부탁하는 곳이 달라요.

![[42-02_ask.svg]]

`wasmWasi`로 만든 파일이 바깥에 부탁하는 것은 넷뿐이에요.

**결과: [[42-01_WebAssembly_기초|앞 노트]]의 `imports.mjs`로 봤어요.**

```text title="node imports.mjs clock.wasm"
wasi_snapshot_preview1 fd_write
wasi_snapshot_preview1 poll_oneoff
wasi_snapshot_preview1 random_get
wasi_snapshot_preview1 clock_time_get
```

앞에서부터 글자 찍기, 기다리기, 난수, 시계예요.

## 6. 내부에서는

Gradle에서 돌리는 태스크의 이름은 타깃, 실행기, 하는 일을 이어 붙인 거예요.

| 하고 싶은 일 | 태스크 |
|---|---|
| Node.js에서 돌리기 | `wasmJsNodeDevelopmentRun` |
| 브라우저에서 열기 | `wasmJsBrowserDevelopmentRun` |
| 올릴 파일 만들기 | `wasmJsBrowserDistribution` |
| WASI 쪽을 Node.js로 | `wasmWasiNodeDevelopmentRun` |
| WASI 쪽 테스트 | `wasmWasiNodeTest` |

코드가 커지면 한 줄을 고쳐도 전체를 다시 묶느라 기다려요. 개발할 때만 모듈별로 나눠 묶을 수 있어요.

```text fragment
kotlin.wasm.compilationMode=multimodule-closed-world-only-in-dev
```

> [!note] 🕰️ Kotlin 2.4.20부터 — [컴파일 모드 고르기](https://kotlinlang.org/docs/whatsnew2420.html)
> `gradle.properties`에 적어요. 적지 않으면 하나로 묶는 `monolith`이고, 배포할 파일은 이것이 가장 작아요.

> [!warning] 🧪 실험적 · Kotlin 2.5.0의 webpack 없는 브라우저 모드 — [새 기능](https://kotlinlang.org/docs/whatsnew25.html)
> 지금까지는 webpack이 파일을 묶었어요. 브라우저가 ES 모듈을 바로 읽게 하는 모드가 새로 들어왔어요. 기본은 아직 webpack이에요.

## 7. 다른 개념과의 관계

`js`와 `wasmJs`를 함께 켜면 둘이 나눠 쓰는 폴더가 생겨요.

![[42-02_source-sets.svg]]

> [!note] 🕰️ Kotlin 2.2.20부터 — [`webMain`과 `webTest`](https://kotlinlang.org/docs/whatsnew2220.html)
> 기본 소스셋 구조를 쓰면 저절로 생겨요. 브라우저 함수를 부르는 코드를 두 번 쓰지 않아도 돼요.

- **[[44-02_타깃과_소스셋|타깃과 소스셋]]**: 이 나무 그림이 멀티플랫폼 전체로 넓어져요.
- **[[07-05_안정성_단계와_opt-in|안정성 단계]]**: "안정"과 "실험적"이 한 타깃 안에 섞여 있어요. 어느 부분을 쓰는지가 중요해요.

## 8. 실전 판단 기준과 대안

![[42-02_choose.svg]]

`wasmWasi`를 켜기 전에 쓰는 라이브러리가 있는지부터 봐요. 2026년 12월에 찾아본 결과예요.

| 라이브러리 | `wasmJs` | `wasmWasi` |
|---|---|---|
| kotlinx.coroutines 1.11.0 | 있어요 | 있어요 |
| kotlinx.serialization 1.13.0 | 있어요 | 있어요 |
| kotlinx-datetime 0.9.1 | 있어요 | 있어요 |
| Ktor 클라이언트 3.6.3 | 있어요 | 없어요 |

WASI 0.1에는 네트워크로 나가는 표준 길이 넉넉하지 않아요. HTTP 서버를 만들 생각이라면 [[39-03_목표별_플랫폼_선택|JVM]]이 맞아요.

> [!warning] 🧪 실험적 · Kotlin 2.4.0의 컴포넌트 모델 지원 — [Kotlin/Wasm 문서](https://kotlinlang.org/docs/wasm-overview.html)
> Wasm 모듈끼리 글자나 목록 같은 타입을 약속하고 이어 붙이는 방식이에요. WASI 0.2가 이 위에 서 있어요. 안정 범위에 들지 않아요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "`wasmWasi`는 브라우저 밖이니 Node.js는 `wasmWasi`다."** Node.js에는 자바스크립트가 있어요. npm 패키지를 쓸 거라면 `wasmJs`예요. `wasmWasi`를 Node.js에서 돌리는 것은 대개 테스트하기 쉬워서예요.

**오해 2 — "안정이 됐으니 실험 표시가 없다."** `js("…")`를 쓰면 `ExperimentalWasmJsInterop`을 옵트인하라는 경고가 나와요.

> [!warning] ⚠️ 함정: `js("…")`를 `commonMain`이나 `wasmWasiMain`에 적어요
> `wasmWasi`를 컴파일할 때 `unresolved reference 'js'`로 멈춰요. 자바스크립트를 부르는 코드는 `webMain`이나 `wasmJsMain`에 둬요.

**오해 3 — "같은 코드니 크기도 비슷하다."** 팻말 프로그램을 배포용으로 줄이면 `wasmJs`는 6,253바이트, `wasmWasi`는 30,635바이트였어요. 자바스크립트가 대신해 주던 일을 들고 다녀야 하는 만큼 커요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 두 타깃의 계산 속도를 가르는 것은 실행기예요. 쓸 실행기에서 직접 재요.
- **안전성**: WASI 프로그램에는 폴더도 허락한 것만 보여요. 실행할 때 필요한 것만 열어 줘요.
- **유지보수**: 실험적인 것은 한 파일에 모아요. 버전을 올릴 때 고칠 곳이 한 곳이 돼요.

> [!info] 🖥️ 플랫폼: Wasm — [예외 처리 방식의 기본값](https://kotlinlang.org/docs/wasm-faq.html)
> `wasmWasi`는 새 예외 처리 명령을 써요. 실행기가 오래돼 못 읽으면 `-Xwasm-use-new-exception-proposal=false`로 옛것을 쓰게 해요.

## 11. 확인 문제

1. 사진을 줄이는 라이브러리를 Kotlin/Wasm용으로 내놓고 싶어요. 어느 타깃을 켤까요?
2. `wasmJsMain`에 적은 `runtimeName()`을 `js` 타깃에서도 쓰고 싶어요. 어디로 옮길까요?
3. "2.5.0에서 안정이 됐으니 `@JsExport`한 함수의 모양도 바뀌지 않는다." 맞을까요?
4. `wasmWasi` 프로그램에서 회사 서버에 HTTP로 물어보고 싶어요. 무엇부터 확인할까요?

> [!example]- 🧩 정답과 해설
> 1. 계산만 하는 코드라면 둘 다예요. 먼저 `wasmJs`를 켜고, 브라우저 함수를 쓰지 않는 부분을 `wasmWasi`로도 테스트해요.
> 2. `webMain`이에요. 두 웹 타깃이 함께 써요.
> 3. 아니에요. 자바스크립트와 주고받는 부분은 안정 범위 밖이에요. 문서는 바꿀 때 옮겨 갈 길을 주겠다고 해요.
> 4. 쓰려는 HTTP 라이브러리가 `wasmWasi`를 지원하는지예요. Ktor 클라이언트 3.6.3은 아직이에요. 없으면 JVM이나 `wasmJs`를 골라요.

## 12. 핵심 정리

`wasmJs`는 자바스크립트 옆에서, `wasmWasi`는 WASI를 아는 실행기에서 돌아요. 공통 코드는 같고 바깥에 부탁하는 코드만 달라요. 웹이라면 `wasmJs`이고, `js`와는 `webMain`을 나눠 써요. 2.5.0에서 언어와 표준 라이브러리는 안정이 됐지만, 자바스크립트와의 문, `@WasmImport`와 `@WasmExport`, 컴포넌트 모델은 아직이에요.

> [!note]- 🔎 이 노트에서 확인한 방법
> 두 타깃을 2.5.0 컴파일러로 직접 만들어 Node.js 24에서 돌렸어요. Wasmtime과 WasmEdge는 없어서 돌려 보지 못했어요. 라이브러리의 있고 없음은 Maven Central에 그 이름의 파일이 있는지로 봤어요. 태스크 이름은 공식 문서에서 읽었고 Gradle로 돌려 보지는 않았어요.

## 이 개념이 쓰이는 코틀린 노트

- [[42-03_Wasm의_JS_상호운용]] — `wasmJs`의 문을 자세히
- [[44-02_타깃과_소스셋]] — 타깃이 여럿일 때의 폴더
- [[45-01_멀티플랫폼_프로젝트_구성]] — 웹을 다른 타깃과 함께 두기
