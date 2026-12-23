---
id: "21-03"
title: "@DslMarker로 수신 객체 제한"
part: "[[21-00_DSL과_타입_안전_빌더_지도]]"
type: concept
level: 2
scope: language
platforms: [common]
stability: stable
since: "1.1"
prereq:
  - "[[21-02_타입_안전한_빌더]]"
  - "[[16-03_수신_객체와_this_해석]]"
related:
  - "[[21-05_암시적_수신_객체와_이름_해석(심화)]]"
  - "[[22-01_어노테이션_기초]]"
  - "[[28-07_코루틴으로_본_sequence_빌더]]"
aliases: [DslMarker, "@DslMarker", DSL 표시 어노테이션, DSL_SCOPE_VIOLATION, 수신 객체 제한]
examples:
  - _examples/core/src/commonMain/kotlin/core/dsl/SafeHtml.kt
  - _examples/core/src/compileErrors/kotlin/core/dsl/DslRules.kt
sources:
  - kotlin-docs:type-safe-builders
  - keep:dsl-marker
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/dsl]
---

# 21-03. @DslMarker로 수신 객체 제한 — 안쪽에서는 안쪽 것만

> **한 줄 요약**: 같은 `@DslMarker` 표시를 붙인 블록이 겹치면, 안쪽 블록에서는 **가장 가까운 객체의 함수만** 그냥 부를 수 있어요.

![[21-03_leak.svg]]

- 블록이 겹치면 바깥 객체의 함수도 함께 보여요. 그래서 엉뚱한 곳에 붙어요.
- 어노테이션 하나를 만들어 **DSL의 수신 객체 클래스마다** 붙이면 컴파일러가 막아요.
- 정말 바깥을 부르고 싶으면 `this@이름.`을 적어요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[21-02_타입_안전한_빌더|HTML 빌더]]를 만들었어요. 넣을 수 있는 것만 함수로 뒀으니 안전해 보였어요.
> **이 노트**는 그 빌더에서 벌어지는 조용한 사고를 보고, 표시 하나로 막아요.
> **다음**은 이 조각들로 쓸 만한 DSL을 설계하는 [[21-04_DSL_설계와_실제_사례|21-04]]예요.
>
> 이 노트의 목표
> 1. 바깥 수신 객체가 새어 들어오는 버그를 알아볼 수 있어요.
> 2. 표시를 만들고 알맞은 자리에 붙일 수 있어요.
> 3. 표시가 막지 않는 것을 말할 수 있어요.
>
> 읽는 시간 약 16분 · 회독 레벨 2

## 1. 왜 필요할까

메뉴 "김밥" 아래에 작은 목록으로 "참치"를 넣고 싶어요. 지난 노트의 빌더로 적었어요.

**코드: `li` 안에 `ul`을 넣었어요.**

```kotlin title="SafeHtml.kt" snippet="_examples/core/src/commonMain/kotlin/core/dsl/SafeHtml.kt#leak"
fun leaked(): String = html {
    ul {
        li {
            +"김밥"
            ul { li { +"참치" } }
        }
    }
}
```

`Li`에는 `ul` 함수를 만든 적이 없어요. 그러니 컴파일 오류가 날 것 같아요. 그런데 **컴파일이 돼요.**

**결과: 참치가 김밥 안이 아니라 앞에 따로 나왔어요.**

```text fragment
<body><ul><li>참치</li></ul><ul><li>김밥</li></ul></body>
```

## 2. 직관

방 안에서 "불 꺼 줘"라고 말했어요. 방에는 스위치가 없어서, 거실에 있던 사람이 **거실 불**을 껐어요. 말한 사람은 방의 불을 뜻했는데도요.

코틀린의 겹친 블록이 이래요. 안쪽에서 답할 수 없으면 바깥에서 답할 사람을 찾아요. `@DslMarker`는 방문을 닫는 일이에요. 거실에 부탁하려면 "거실, 불 꺼 줘"라고 이름을 불러야 해요.

> [!tip] 🧩 비유가 깨지는 지점
> 방문을 닫으면 아무 소리도 안 나가요. 표시는 **같은 표시가 붙은** 바깥만 막아요. 표시가 없는 바깥 객체는 여전히 들어요.

## 3. 정확한 정의

수신 객체 지정 람다가 겹치면 바깥 `this`도 **암시적 수신 객체**로 남아요([[16-03_수신_객체와_this_해석|16-03]]). 안쪽에 없는 이름은 바깥에서 찾아요.

> [!quote] 📜 명세 — [공식 문서 · 범위 제어](https://kotlinlang.org/docs/type-safe-builders.html#scope-control-dslmarker)
> `@DslMarker`가 붙은 어노테이션 클래스를 DSL 표시라고 해요. DSL에 쓰는 모든 수신 객체의 타입에 같은 표시를 붙이면, 컴파일러는 가장 가까운 수신 객체의 멤버만 부르게 해요. 바깥 수신 객체의 멤버도 부를 수 있지만 그 수신 객체를 직접 적어야 해요.

## 4. 가장 작은 예제

준비물을 적는 종이를 만들어요. 종이(`Sheet`) 안에 묶음(`Section`)이 있어요.

**코드: 표시를 만들어 종이에 붙여요.**

```kotlin title="SafeHtml.kt" snippet="_examples/core/src/commonMain/kotlin/core/dsl/SafeHtml.kt#marker"
@DslMarker
@Target(AnnotationTarget.CLASS, AnnotationTarget.TYPE)
annotation class SheetDsl

@SheetDsl
class Sheet {
    private val lines = mutableListOf<String>()

    fun line(text: String) { lines += text }

    fun section(title: String, block: Section.() -> Unit) {
        lines += Section(title).apply(block).lines()
    }

    fun lines(): List<String> = lines.toList()
}
```

`@Target`은 이 표시를 클래스와 타입에만 붙일 수 있게 정한 거예요. 안쪽 블록의 수신 객체에도 같은 표시를 붙여요.

**코드: 묶음에도 같은 표시가 있어요.**

```kotlin title="SafeHtml.kt" snippet="_examples/core/src/commonMain/kotlin/core/dsl/SafeHtml.kt#marked-section"
@SheetDsl
class Section(private val title: String) {
    private val items = mutableListOf<String>()

    fun item(text: String) { items += "  - $text" }

    fun lines(): List<String> = listOf(title) + items
}

fun sheet(block: Sheet.() -> Unit): List<String> = Sheet().apply(block).lines()
```

걸음은 둘이에요. `@DslMarker`를 붙인 **내 어노테이션**을 만들고, 그것을 수신 객체가 되는 클래스마다 붙여요.

**코드: 묶음 안에서 종이의 함수를 불러요.**

```kotlin title="DslRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/dsl/DslRules.kt#outer-call"
val mixed = sheet {
    section("준비물") {
        item("우산")
        line("도시락") // ❌ 컴파일 오류(DSL_SCOPE_VIOLATION)
    }
}
```

**결과: 2.5.0의 메시지예요.**

```text fragment
'fun line(text: String): Unit' cannot be called in this context
with an implicit receiver. Use an explicit receiver if necessary.
```

"암시적 수신 객체로는 부를 수 없으니, 필요하면 적어라"라는 말이에요.

## 5. 실행 과정 따라가기

`section { }` 블록 안에서 이름을 찾을 때 컴파일러가 보는 것이에요.

![[21-03_fence.svg]]

일부러 바깥을 부르고 싶을 때가 있어요. 그때는 이름표를 적어요.

**코드: 묶음 안에서 일부러 종이에 적어요.**

```kotlin title="SafeHtml.kt" snippet="_examples/core/src/commonMain/kotlin/core/dsl/SafeHtml.kt#explicit"
val planned: List<String> = sheet {
    section("준비물") {
        item("우산")
        this@sheet.line("비가 오면 실내로")
    }
}
```

`planned`는 `[비가 오면 실내로, 준비물, - 우산]`이에요. 안내 글이 묶음보다 먼저 나왔어요. 묶음은 블록이 **끝난 뒤**에 종이에 붙기 때문이에요.

## 6. 내부에서는

표시는 컴파일할 때만 일해요. 실행되는 코드는 표시가 없을 때와 같고, 느려지지도 않아요.

막는 기준은 "함수가 어디에 정의됐나"가 아니라 **"누구를 수신 객체로 쓰나"**예요. 그래서 바깥 객체의 확장 함수도 막혀요.

**코드: 확장도, 남의 클래스 블록도 막혀요.**

```kotlin title="DslRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/dsl/DslRules.kt#extension-too"
fun Sheet.divider() = line("----")

val divided = sheet {
    section("준비물") {
        divider() // ❌ 컴파일 오류(DSL_SCOPE_VIOLATION)
    }
    memo {
        append("늦지 않기")
        line("새 줄") // ❌ 컴파일 오류(DSL_SCOPE_VIOLATION)
    }
}
```

`memo`의 블록은 `StringBuilder`가 수신 객체예요. 표준 라이브러리의 클래스에는 표시를 붙일 수 없어요. 그래서 **함수 타입**에 붙였어요.

**코드: 수신 객체의 타입 바로 앞에 적어요.**

```kotlin title="SafeHtml.kt" snippet="_examples/core/src/commonMain/kotlin/core/dsl/SafeHtml.kt#foreign"
fun Sheet.memo(block: @SheetDsl StringBuilder.() -> Unit) = line(buildString(block))
```

이렇게 쓰려면 표시를 만들 때 `@Target`에 `AnnotationTarget.TYPE`이 있어야 해요.

## 7. 다른 개념과의 관계

- **[[22-01_어노테이션_기초|어노테이션]]**: 코드에 붙이는 이름표예요. `@DslMarker`는 "어노테이션에 붙이는 어노테이션"이에요.
- **[[28-07_코루틴으로_본_sequence_빌더|@RestrictsSuspension]]**: 람다 안에서 할 수 있는 일을 어노테이션으로 좁히는 다른 예예요.
- **[[16-07_컨텍스트_매개변수|컨텍스트 매개변수]]**: 문맥에서 채우는 값도 같은 표시에 걸려요. 표시가 붙은 바깥 객체를 문맥으로 쓰는 함수를 안쪽에서 부르면 오류예요.

## 8. 실전 판단 기준과 대안

![[21-03_where.svg]]

수신 객체가 되는 클래스가 **둘 이상 겹치는 DSL이면** 처음부터 붙여요. 나중에 붙이면 이미 바깥을 부르던 코드가 한꺼번에 깨져요.

실제로 그런 일이 있어요. Ktor 3.6.3의 라우팅은 표시가 [주석 처리된 채](https://github.com/ktorio/ktor/blob/3.6.3/ktor-server/ktor-server-core/common/src/io/ktor/server/routing/RoutingNode.kt) 남아 있어요. 다시 붙이자는 [변경 제안](https://github.com/ktorio/ktor/pull/5058)에는 "쓰던 코드를 깨뜨리는 변경"이라고 적혀 있고, 2026-12-24에도 열려 있어요. 그동안은 `get` 처리 블록 안에 `get`을 또 적는 실수를 컴파일러가 막지 못해요.

공통 부모 클래스가 있으면 부모에만 붙여도 돼요. 하위 클래스에도 이어져요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "함수에 붙이면 그 함수만 막힌다."** 효과가 없어요. 2.5.0은 이렇게 경고해요.

```text fragment
applying DSL marker annotation 'Q' to target 'member function' has no effect.
DSL marker annotations must only be applied to types.
```

**오해 2 — "안쪽 블록에서는 아무것도 못 부른다."** 람다라고 다 막히지 않아요. `forEach`의 블록에는 수신 객체가 없어서 `this`가 그대로예요.

**코드: 여전히 `Section`의 `item`이에요.**

```kotlin title="SafeHtml.kt" snippet="_examples/core/src/commonMain/kotlin/core/dsl/SafeHtml.kt#plain-lambda"
val counted: List<String> = sheet {
    section("간식") {
        listOf("귤", "빵").forEach { item(it) }
    }
}
```

> [!warning] ⚠️ 함정: 하나라도 빼먹으면 그 블록이 뚫려요
> 표시는 붙은 것끼리만 서로를 막아요. 새 클래스 `Table`을 만들며 표시를 잊으면, `table { }` 안에서는 바깥의 `line`이 다시 보여요. 공통 부모에 붙이면 잊을 일이 줄어요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 실행에는 영향이 없어요.
- **안전성**: 표시는 같은 표시끼리만 막아요. 두 라이브러리의 DSL을 겹쳐 쓰면 서로의 바깥이 보여요.
- **유지보수**: 이미 공개한 DSL에 표시를 더하는 것은 **쓰는 쪽을 깨뜨리는 변경**이에요. 큰 버전을 올릴 때 해요.

## 11. 확인 문제

1. `leaked()`가 컴파일 오류가 되게 하려면 어디에 무엇을 붙일까요?
2. 화면 클래스 `Screen`의 메서드에서 `sheet { section("…") { helper() } }`를 불러요. `helper`는 `Screen`의 함수예요. 막힐까요?
3. 표시를 `Sheet`에만 붙이고 `Section`에는 잊었어요. `section` 안의 `line`은요?

> [!example]- 🧩 정답과 해설
> 1. `@DslMarker annotation class HtmlDsl`을 만들어 공통 부모인 `Tag`에 붙여요. `Body`, `Ul`, `Li`에 다 이어져요.
> 2. 막히지 않아요. `Screen`에는 표시가 없어요. DSL 안에서 내 클래스의 도우미를 쓸 수 있는 까닭이에요.
> 3. 컴파일돼요. 가장 가까운 `Section`에 표시가 없으니 `Sheet`가 표시를 가진 것 가운데 가장 가까운 수신 객체예요.

## 12. 핵심 정리

수신 객체 지정 람다가 겹치면 바깥 객체의 함수도 보여서, 안쪽에 넣으려던 것이 바깥에 붙을 수 있어요. `@DslMarker`를 붙인 어노테이션을 만들어 DSL의 수신 객체 타입에 달면, 같은 표시 가운데 가장 가까운 것만 그냥 부를 수 있어요. 표시는 클래스와 함수 타입에서 듣고, 함수에 붙이면 효과가 없어요. 바깥이 필요하면 `this@이름`을 적어요.

## 이 개념이 쓰이는 코틀린 노트

- [[21-04_DSL_설계와_실제_사례]] — 처음부터 울타리를 두는 설계
- [[21-05_암시적_수신_객체와_이름_해석(심화)]] — 이름을 찾는 순서 전체
- [[16-05_수신_객체_지정_람다]] — 겹친 블록의 `this`
