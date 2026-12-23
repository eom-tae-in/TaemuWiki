---
id: "17-05"
title: inline 프로퍼티와 @PublishedApi
part: "[[17-00_inline_함수_지도]]"
type: concept
level: 3
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[17-02_inline_함수]]"
  - "[[13-03_가시성_변경자와_모듈]]"
  - "[[14-01_프로퍼티와_접근자]]"
related:
  - "[[54-02_바이너리_호환성을_깨는_변경]]"
  - "[[17-06_inline_사용_판단_기준]]"
aliases: [inline 프로퍼티, inline property, PublishedApi, 공개 inline 함수, inline 함수의 호환성]
examples:
  - _examples/core/src/commonMain/kotlin/core/inlining/PublishedApi.kt
  - _examples/core/src/compileErrors/kotlin/core/inlining/PublicInlineRules.kt
sources:
  - kotlin-docs:inline-functions
checked_kotlin: "2.4.21"
checked_on: 2026-12-23
status: review
tags: [kotlin/inline]
---

# 17-05. inline 프로퍼티와 @PublishedApi — 복사본이 남의 집에 남을 때

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[17-04_noinline과_crossinline|`noinline`과 `crossinline`]]으로 람다 매개변수를 다뤘어요.
> **이 노트**는 `inline`을 프로퍼티에 붙이는 법과, **공개** `inline` 함수의 몸이 다른 모듈에 복사될 때 생기는 제한이에요.
> **다음**은 언제 `inline`을 붙일지 정하는 [[17-06_inline_사용_판단_기준|판단 기준]]이에요.
>
> 이 노트의 목표
> 1. 게터에 `inline`을 붙일 수 있는 조건을 알아요.
> 2. 공개 `inline` 함수에서 `private`을 못 쓰는 까닭을 설명할 수 있어요.
> 3. `inline` 함수의 몸을 고칠 때 생기는 호환성 문제를 알아요.
>
> 읽는 시간 약 15분 · 회독 레벨 3

## 1. 왜 필요할까

측정 도구를 만들었어요. 기록 목록은 `private`으로 숨기고, 블록을 받는 공개 함수는 `inline`으로 만들었더니 오류가 나요.

```kotlin title="PublicInlineRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/inlining/PublicInlineRules.kt#public-api"
class Metrics {
    private val secret = mutableListOf<String>()
    internal val records = mutableListOf<String>()

    inline fun first(name: String, block: () -> Unit) {
        block()
        secret += name // ❌ 컴파일 오류(NON_PUBLIC_CALL_FROM_PUBLIC_INLINE)
    }

    inline fun second(name: String, block: () -> Unit) {
        block()
        records += name // ❌ 컴파일 오류(NON_PUBLIC_CALL_FROM_PUBLIC_INLINE)
    }
}
```

같은 클래스 안에서 자기 `private` 프로퍼티를 쓰는데 왜 안 될까요?

## 2. 직관

우리 집 조리법에 "**안방 금고**의 소금을 넣는다"라고 적혀 있어요. 내가 요리할 때는 문제없어요. 그런데 이 조리법을 이웃들의 요리책에 **그대로 인쇄**해 주면, 이웃은 우리 집 금고를 열 수 없어요. 남의 책에 인쇄될 조리법에는 남도 쓸 수 있는 재료만 적어야 해요.

## 3. 정확한 정의

`public`이나 `protected`인 `inline` 함수의 몸은 **부르는 모듈에 복사돼요.** 그래서 그 몸에는 다른 모듈에서도 닿을 수 있는 것만 쓸 수 있어요.

| 몸에서 쓰는 것 | 공개 `inline` 함수에서 |
|---|---|
| `public` 선언 | 돼요 |
| `private`, `internal` 선언 | 안 돼요 |
| `@PublishedApi internal` 선언 | 돼요 |

> [!quote] 📜 명세 — [공식 문서 · 공개 API inline 함수의 제한](https://kotlinlang.org/docs/inline-functions.html#restrictions-for-public-api-inline-functions)
> 공개 API인 `inline` 함수는 다른 모듈의 부른 자리에도 인라인돼요. 그래서 선언한 모듈이 바뀌었는데 부르는 모듈을 다시 컴파일하지 않으면 바이너리 호환성이 깨질 위험이 있어요. 비공개 API가 바뀌어 생기는 위험을 없애려고, 공개 API `inline` 함수의 몸에서는 비공개 선언을 쓸 수 없어요. `internal` 선언에 `@PublishedApi`를 붙이면 쓸 수 있어요.

> [!tip] 🧩 비유가 깨지는 지점
> `private`인 클래스 안의 `inline` 함수나, `private`인 `inline` 함수에는 이 제한이 없어요. 남의 책에 인쇄될 일이 없으니까요. `inline`이라서가 아니라 **공개라서** 생기는 제한이에요.

## 4. 가장 작은 예제

**`inline` 프로퍼티**는 게터의 몸을 펼치는 프로퍼티예요.

```kotlin title="PublishedApi.kt" snippet="_examples/core/src/commonMain/kotlin/core/inlining/PublishedApi.kt#inline-property"
inline val Int.isEven: Boolean
    get() = this % 2 == 0

inline val <reified T : Any> T.typeName: String
    get() = T::class.simpleName ?: "이름 없음"
```

`4.isEven`이 있는 자리에 `4 % 2 == 0`이 들어가요. 둘째 프로퍼티처럼 `reified`를 쓰려고 붙이는 경우가 가장 쓸모 있어요. 저장하는 프로퍼티에는 붙일 수 없어요. 펼칠 게터가 없으니까요.

```kotlin title="PublicInlineRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/inlining/PublicInlineRules.kt#inline-property"
inline val limit: Int = 3 // ❌ 컴파일 오류(INLINE_PROPERTY_WITH_BACKING_FIELD)
```

## 5. 실행 과정 따라가기

측정 도구를 고치는 두 길이에요.

**① `@PublishedApi internal`로 열어 줘요.**

```kotlin title="PublishedApi.kt" snippet="_examples/core/src/commonMain/kotlin/core/inlining/PublishedApi.kt#published-api"
class Metrics {
    @PublishedApi
    internal val records = mutableListOf<String>()

    val names: List<String> get() = records.toList()

    inline fun <T> record(name: String, block: () -> T): T {
        val result = block()
        records += name
        return result
    }
}
```

코틀린 소스에서는 여전히 `internal`이라 다른 모듈에서 `metrics.records`라고 쓸 수 없어요. 하지만 컴파일된 결과에서는 **공개**예요. 복사된 코드가 닿아야 하니까요.

**② 몸을 줄여 공개 함수에게 맡겨요.**

```kotlin title="PublishedApi.kt" snippet="_examples/core/src/commonMain/kotlin/core/inlining/PublishedApi.kt#small-body"
class SteadyMetrics {
    private val records = mutableListOf<String>()

    val names: List<String> get() = records.toList()

    fun add(name: String) {
        records += name
    }

    inline fun <T> record(name: String, block: () -> T): T = block().also { add(name) }
}
```

목록은 `private`으로 남고, 복사되는 것은 "블록을 부르고 `add`를 부른다"뿐이에요. `add`를 공개해도 괜찮다면 이쪽이 나아요.

## 6. 내부에서는

**옛 복사본이 남는다는 것**을 직접 확인해 봤어요. 라이브러리의 첫 판에 두 함수를 뒀어요.

```kotlin fragment
inline fun version(): String = "첫 판"
fun plainVersion(): String = "첫 판"
```

앱을 첫 판에 맞춰 컴파일한 다음, 앱은 그대로 두고 라이브러리만 둘째 판으로 바꿔 실행했어요(2.4.21, JVM).

| 부른 함수 | 출력 |
|---|---|
| `version()` | 첫 판 |
| `plainVersion()` | 둘째 판 |

`inline` 함수의 글자는 앱 안에 이미 복사돼 있었어요. 라이브러리의 버그를 고쳐도, **앱을 다시 컴파일하기 전까지** 옛 버그가 살아 있는 거예요.

## 7. 다른 개념과의 관계

- **[[13-03_가시성_변경자와_모듈|가시성]]**: `@PublishedApi internal`은 소스에서는 `internal`, 결과물에서는 공개인 특별한 자리예요.
- **[[54-01_소스·바이너리·동작_호환성|호환성]]**: `inline` 함수의 몸은 구현이 아니라 **공개한 약속의 일부**처럼 다뤄야 해요.
- **[[09-02_val과_var|`const val`]]**: 상수도 값이 복사돼요. 바꾸면 같은 일이 생겨요.

## 8. 실전 판단 기준과 대안

| 상황 | 선택 |
|---|---|
| 앱 안에서만 쓰는 함수 | 편하게 `internal inline`. 제한도 위험도 없어요 |
| 라이브러리의 공개 함수 | 몸을 한두 줄로. 일은 보통 함수에게 |
| 숨긴 상태가 꼭 필요함 | `@PublishedApi internal`. 앞으로 못 지운다고 생각해요 |
| 람다도 `reified`도 없는 게터 | `inline`을 붙이지 않아요 |

## 9. 흔한 오해와 실패 사례

**오해 1 — "`@PublishedApi`는 공개 문서에 올린다는 표시다."** 문서와는 상관없어요. 복사된 코드가 닿을 수 있게 여는 표시예요.

**오해 2 — "`internal`이니 마음대로 바꿔도 된다."** `@PublishedApi`가 붙으면 아니에요. 이미 컴파일된 앱이 그 이름을 부르고 있어요. 지우거나 이름을 바꾸면 앱이 실행 중에 멈춰요.

> [!warning] ⚠️ 함정
> **보안이나 계산식의 수정은 `inline` 안에 두지 않아요.** 할인 계산을 공개 `inline` 함수에 넣어 두면, 식을 고친 라이브러리를 배포해도 다시 빌드하지 않은 서비스는 옛 식으로 계산해요. 고칠 가능성이 있는 것은 보통 함수에 둬요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 짧은 게터는 `inline`이 아니어도 실행 환경이 펼칠 때가 많아요. 숫자를 재 보기 전에는 붙이지 않아요.
- **안전성**: `@PublishedApi`로 연 가변 목록은 자바 코드에서도 닿아요. 숨겼다고 믿지 않아요.
- **유지보수**: 라이브러리라면 바이너리 호환성 검사 도구를 켜요. `@PublishedApi` 선언도 공개 API로 쳐서 바뀐 것을 알려 줘요([[54-02_바이너리_호환성을_깨는_변경|54-02]]).

## 11. 확인 문제

1. `inline var volume: Int = 3`은 될까요?
2. `internal inline fun debug(block: () -> Unit) { if (enabled) block() }`에서 `private val enabled`를 써도 될까요?
3. 라이브러리의 공개 `inline` 함수에서 `private` 함수 하나를 부르고 싶어요. 두 가지 방법을 말해 보세요.

> [!example]- 🧩 정답과 해설
> 1. 안 돼요. 값을 저장하는 자리가 있어요. `Inline property cannot have a backing field.`예요.
> 2. 돼요. `debug`가 공개 API가 아니라서 제한이 없어요.
> 3. 그 함수를 `@PublishedApi internal`로 바꾸거나, 공개 함수로 만들어요. 셋째 길은 `inline`을 떼는 거예요.

## 12. 핵심 정리

게터만 있는 프로퍼티에는 `inline`을 붙일 수 있고, 주로 `reified`를 쓰려고 붙여요. 공개 `inline` 함수의 몸은 부르는 모듈에 복사되니 `private`과 `internal` 선언을 쓸 수 없어요. `@PublishedApi internal`로 열 수 있지만, 그때부터 공개한 것처럼 지켜야 해요. 라이브러리를 고쳐도 다시 컴파일하지 않은 앱에는 옛 몸이 남아요. 그래서 공개 `inline` 함수의 몸은 짧게 두고, 바뀔 수 있는 일은 보통 함수에 맡겨요.

## 이 개념이 쓰이는 코틀린 노트

- [[17-06_inline_사용_판단_기준]] — 얇은 껍데기 만들기
- [[53-01_라이브러리_API_가이드라인]] — 공개 API의 약속
- [[54-02_바이너리_호환성을_깨는_변경]] — 깨지는 변경의 목록
