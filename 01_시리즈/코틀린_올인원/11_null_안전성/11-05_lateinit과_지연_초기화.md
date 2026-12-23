---
id: "11-05"
title: lateinit과 지연 초기화
part: "[[11-00_null_안전성_지도]]"
type: concept
level: 1
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[11-02_nullable_타입]]"
  - "[[09-02_val과_var]]"
related:
  - "[[14-08_lazy와_표준_위임]]"
  - "[[13-01_클래스와_생성자]]"
  - "[[13-02_객체_초기화_순서]]"
  - "[[49-01_테스트_기초]]"
aliases: [lateinit, 지연 초기화, late initialization, lazy 초기화, UninitializedPropertyAccessException, isInitialized]
examples:
  - _examples/core/src/commonMain/kotlin/core/nullsafety/LateInitialization.kt
  - _examples/core/src/compileErrors/kotlin/core/nullsafety/LateinitRules.kt
sources:
  - kotlin-docs:properties
  - kotlin-docs:delegated-properties
checked_kotlin: "2.4.21"
checked_on: 2026-12-23
status: review
tags: [kotlin/null-safety]
---

# 11-05. lateinit과 지연 초기화 — 나중에 채우는 값

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[11-02_nullable_타입|nullable 타입]]을 배웠어요. 그런데 "지금은 없지만 쓸 때는 꼭 있는" 값도 있어요.
> **이 노트**는 그런 값을 물음표 없이 다루는 `lateinit`과 `lazy`를 비교하고, 언제 무엇을 고를지 정해요.
> **다음**은 [[11-06_제네릭과_nullability|제네릭과 nullability]]예요. `lazy`가 움직이는 원리는 [[14-08_lazy와_표준_위임|lazy와 표준 위임]]이 대표 설명이에요.
>
> 이 노트의 목표
> 1. `lateinit var`과 `by lazy`가 각각 언제 채워지는지 설명할 수 있어요.
> 2. 채우기 전에 읽으면 무슨 일이 생기는지 알 수 있어요.
> 3. 둘 다 쓰지 않고 생성자로 해결할 수 있는 경우를 알아볼 수 있어요.
>
> 읽는 시간 약 20분 · 회독 레벨 1

## 1. 왜 필요할까

음악 재생기를 만들어요. 노래는 사용자가 고른 **뒤에** 정해져요. 만들 때는 넣을 값이 없으니 `var song: String? = null`로 시작하면 어떨까요?

그러면 재생, 멈춤, 가사 보기까지 `song`을 쓰는 곳마다 `?.`나 `?:`를 붙여야 해요. 고르기 전에는 재생 단추를 누를 수도 없는데 말이에요. **없을 수 있는 값**이 아니라 **나중에 채울 값**인데, 타입이 다른 이야기를 하고 있어요.

## 2. 직관

- **`lateinit`** 은 **예약석 팻말**이에요. "여기에는 손님이 꼭 와요"라는 약속이고, 자리를 채우는 것은 **나**예요. 오기 전에 말을 걸면 곤란해져요.
- **`lazy`** 는 **주문이 들어오면 만드는 요리**예요. 만드는 법을 적어 두고, 처음 주문이 왔을 때 한 번 만들어요. 다음 주문에는 만들어 둔 것을 내줘요.

## 3. 정확한 정의

| | `lateinit var x: T` | `val x by lazy { … }` |
|---|---|---|
| 누가 채우나요? | 내가, 바깥에서 대입해서 | 처음 읽을 때 저절로 |
| 여러 번 바꿀 수 있나요? | 네 (`var`) | 아니요 (`val`) |
| 채우기 전에 읽으면? | 예외 | 그때 만들어요 |
| 못 쓰는 타입 | nullable, `Int` 같은 원시 타입 | 없음 |

- **`lateinit`** 을 쓸 수 있는 곳: 클래스 본문의 프로퍼티, 최상위 프로퍼티, 지역 변수예요. 주 생성자 안에는 못 써요.
- **`UninitializedPropertyAccessException`**: 채우기 전의 `lateinit`을 읽을 때 나는 예외예요.

> [!quote] 📜 명세 — [공식 문서 · 늦게 초기화하는 프로퍼티](https://kotlinlang.org/docs/properties.html)
> non-null 프로퍼티는 보통 생성자에서 초기화해야 해요. `lateinit`은 의존성 주입이나 테스트의 준비 함수처럼 나중에 채우는 경우를 위한 것이에요. 직접 만든 getter나 setter가 있으면 쓸 수 없고, 타입은 non-null이면서 원시 타입이 아니어야 해요.

> [!tip] 🧩 비유가 깨지는 지점
> 예약석은 눈으로 보면 비었는지 알아요. `lateinit`은 타입만 보면 **평범한 `String`** 이라서, 읽는 사람도 컴파일러도 아직 비었는지 몰라요. 물음표를 없앤 만큼 확인할 책임이 사람에게 넘어온 거예요.

## 4. 가장 작은 예제

```kotlin title="LateInitialization.kt" snippet="_examples/core/src/commonMain/kotlin/core/nullsafety/LateInitialization.kt#lateinit"
class Player {
    lateinit var song: String                // 아직 값이 없다. 타입은 String이지 String?가 아니다

    fun choose(title: String) {
        song = title
    }

    fun play(): String = "재생: ${song.uppercase()}"     // null 검사가 필요 없다
}
```

`choose("kotlin")` 다음의 `play()`는 `재생: KOTLIN`이에요. 고르지 않고 `play()`를 부르면 이런 예외가 나요.

```text fragment
kotlin.UninitializedPropertyAccessException: lateinit property song has not been initialized
```

`NullPointerException`보다 나은 점은 **어느 프로퍼티인지** 말해 준다는 거예요.

## 5. 실행 과정 따라가기

**① `lazy`는 처음 읽을 때 한 번만 계산해요.**

```kotlin title="LateInitialization.kt" snippet="_examples/core/src/commonMain/kotlin/core/nullsafety/LateInitialization.kt#lazy"
class Report(private val rows: List<Int>) {
    var computed: Int = 0
        private set

    val total: Int by lazy {                 // 처음 읽을 때 한 번 계산하고 기억한다
        computed += 1
        rows.sum()
    }
}
```

`Report(listOf(1, 2, 3))`을 만들어 따라가 봐요.

| 하는 일 | `total` | `computed` |
|---|---|---|
| 만든 직후 | 아직 계산하지 않음 | 0 |
| `total`을 처음 읽기 | 계산해서 6 | 1 |
| `total`을 다시 읽기 | 기억해 둔 6 | 1 |

아무도 `total`을 읽지 않으면 계산은 일어나지 않아요.

**② 채워졌는지 물을 수도 있어요.**

```kotlin title="LateInitialization.kt" snippet="_examples/core/src/commonMain/kotlin/core/nullsafety/LateInitialization.kt#is-initialized"
class Recorder {
    private lateinit var file: String

    fun open(name: String) {
        file = name
    }

    fun close(): String = if (::file.isInitialized) "$file 닫음" else "열린 파일 없음"
}
```

`::file`은 "프로퍼티의 값"이 아니라 "프로퍼티 그 자체"를 가리키는 표현이에요. 정리하는 함수(`close`)처럼 **열린 적이 없을 수도 있는** 자리에 어울려요. 이 검사가 여기저기 필요하다면 `String?`가 더 정직한 타입이에요.

**③ 쓸 수 없는 경우예요.**

```kotlin title="LateinitRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/nullsafety/LateinitRules.kt#lateinit-rules"
class LateinitRules {
    lateinit var count: Int // ❌ 컴파일 오류(INAPPLICABLE_LATEINIT_MODIFIER)
    lateinit var memo: String? // ❌ 컴파일 오류(INAPPLICABLE_LATEINIT_MODIFIER)
    lateinit val title: String // ❌ 컴파일 오류(INAPPLICABLE_LATEINIT_MODIFIER)
}
```

| 줄 | 메시지 |
|---|---|
| `count: Int` | `'lateinit' modifier is not allowed on properties of primitive types.` |
| `memo: String?` | `'lateinit' modifier is not allowed on properties of a type with nullable upper bound.` |
| `val title` | `'lateinit' modifier is allowed only on mutable properties.` |

## 6. 내부에서는

**`lateinit`은 "비었음"을 null로 기억해요.** 저장하는 자리에는 처음에 null이 들어 있고, 읽을 때마다 null이면 예외를 내는 검사가 붙어요. `Int`에 못 쓰는 이유가 여기서 나와요. JVM의 `int`에는 null을 넣을 자리가 없어요. `String?`에 못 쓰는 이유도 같아요. null이 "아직 안 채움"인지 "없음으로 채움"인지 구별할 수 없으니까요.

**`lazy`는 만드는 법을 담은 객체예요.** `by lazy { … }`는 람다를 품은 작은 객체를 하나 만들고, 읽기를 그 객체에 맡겨요. 처음 만드는 동안 다른 스레드가 끼어들지 못하게 잠그는 것이 기본 동작이에요. 자세한 것은 [[14-08_lazy와_표준_위임|lazy와 표준 위임]]에 있어요.

**만들다 실패하면 다음에 다시 시도해요.**

```kotlin title="LateInitialization.kt" snippet="_examples/core/src/commonMain/kotlin/core/nullsafety/LateInitialization.kt#lazy-failure"
class Settings(private val read: () -> String) {
    val theme: String by lazy { read() }
}

fun lazyAfterFailure(): List<String> {
    var attempts = 0
    val settings = Settings {
        attempts += 1
        if (attempts == 1) error("아직 준비 안 됨") else "어두운 테마"
    }
    val first = runCatching { settings.theme }.exceptionOrNull()?.message ?: "성공"
    return listOf(first, settings.theme, "시도 ${attempts}번")
}
```

결과는 `[아직 준비 안 됨, 어두운 테마, 시도 2번]`이에요. 예외가 나면 값을 기억하지 않고, 다음에 읽을 때 람다를 처음부터 다시 실행해요.

## 7. 다른 개념과의 관계

- **[[13-01_클래스와_생성자|클래스와 생성자]]**: 만들 때 받는 것이 첫 번째 선택이에요.
- **[[49-01_테스트_기초|테스트 기초]]**: 테스트마다 새로 준비하는 객체를 `lateinit`에 담는 관례가 있어요.
- **[[09-02_val과_var|val과 var]]**: 지역 `val`은 선언과 대입을 나눠도 컴파일러가 확인해 줘요. 그때는 `lateinit`이 필요 없어요.

## 8. 실전 판단 기준과 대안

위에서부터 차례로 물어요.

| 질문 | 선택 |
|---|---|
| 만들 때 값을 받을 수 있나요? | **생성자 매개변수.** 가장 좋아요 |
| 이미 가진 값으로 계산할 수 있고, 비싸거나 안 쓸 수도 있나요? | `by lazy` |
| 이미 가진 값으로 싸게 계산하나요? | `val x = …` 또는 `val x get() = …` |
| 틀(프레임워크)이 나중에 채워 주나요? | `lateinit var` |
| 쓰는 도중에 없는 때가 정말 있나요? | `T?` |

1절의 재생기도 다시 생각하면 첫 줄로 풀려요. "고른 뒤의 재생기"를 **다른 클래스**로 만들면 돼요.

```kotlin title="LateInitialization.kt" snippet="_examples/core/src/commonMain/kotlin/core/nullsafety/LateInitialization.kt#constructor-first"
class PlayerWithSong(private val song: String) {        // 만들 때 받으면 빈 상태가 아예 없다
    fun play(): String = "재생: ${song.uppercase()}"
}

class EmptyPlayer {
    fun choose(title: String): PlayerWithSong = PlayerWithSong(title)
}
```

`PlayerWithSong`에는 노래가 없는 때가 **존재하지 않아요.** 예외도, 검사도 필요 없어요. 순서를 지켜야 하는 규칙이 타입이 된 거예요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "`lateinit`은 물음표를 없애는 요령이다."** 채우는 때를 확실히 아는 경우에만이에요. 모르면서 쓰면 NPE의 이름만 바뀐 거예요.

**오해 2 — "`lazy`는 늘 최신 값을 준다."** 한 번 계산한 값을 계속 줘요. 바뀌는 값(현재 시각, 남은 개수)에 쓰면 처음 값에 멈춰 있어요. 그때는 getter예요.

**오해 3 — "지역 변수에도 `lateinit`이 필요하다."** `val label: String`을 선언하고 `if`의 갈래마다 넣으면 충분해요. 빠진 갈래가 있으면 컴파일러가 알려 줘요.

> [!warning] ⚠️ 함정
> **`lazy`의 람다가 바뀌는 값을 읽으면, 결과가 "언제 처음 읽었는지"에 달려요.** `val greeting by lazy { "안녕, $name" }`에서 `name`이 `var`라면, 로그를 찍느라 `greeting`을 먼저 읽은 날과 아닌 날의 결과가 달라요. 디버거에서 값을 들여다보는 것만으로도 계산이 일어날 수 있어요. `lazy` 안에서는 바뀌지 않는 값만 읽어요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: `lazy`에는 객체 하나와 읽을 때의 확인이 들어요. 글자 몇 개를 잇는 정도라면 바로 계산하는 편이 싸요.
- **안전성**: `lateinit var`은 `var`라서 누구나 다시 바꿀 수 있어요. `private`이나 `private set`으로 좁혀요.
- **유지보수**: `lateinit`이 한 클래스에 셋 넘게 있으면 "채우는 순서"가 숨은 규칙이 돼요. 그 규칙을 아는 사람이 떠나면 아무도 고치지 못해요.

## 11. 확인 문제

1. `lateinit var retryCount: Int`가 안 될 때 대안 두 가지는 무엇일까요?
2. `val config by lazy { readFile() }`이고 파일이 없어서 예외가 났어요. 파일을 만든 뒤 `config`를 다시 읽으면 어떻게 될까요?
3. `lateinit var user: User`를 로그아웃할 때 비우고 싶어요. 무엇이 잘못됐을까요?

> [!example]- 🧩 정답과 해설
> 1. `var retryCount: Int = 0`처럼 뜻이 맞는 시작 값을 두거나, 생성자로 받아요. "아직 모름"이 필요하면 `Int?`예요.
> 2. 다시 읽기를 시도해서 성공해요. 실패는 기억하지 않아요.
> 3. `lateinit`은 한번 채우면 비울 수 없어요. 비워야 하는 때가 있다는 것은 "없을 수 있다"는 뜻이니 `User?`가 맞아요. 로그인한 상태와 아닌 상태를 다른 타입으로 나누면 더 좋아요.

## 12. 핵심 정리

나중에 채울 값에는 물음표 대신 `lateinit var`이나 `by lazy`를 쓸 수 있어요. `lateinit`은 내가 바깥에서 채우고, 채우기 전에 읽으면 어느 프로퍼티인지 알려 주는 예외가 나요. `lazy`는 처음 읽을 때 한 번 계산해서 기억하고, 계산에 실패하면 다음에 다시 시도해요. 둘 다 "아직 비었음"을 타입에서 숨기는 방법이라서, 생성자로 받을 수 있는지를 먼저 물어요. 도중에 없는 때가 정말 있다면 `T?`가 정직한 선택이에요.

## 이 개념이 쓰이는 코틀린 노트

- [[14-08_lazy와_표준_위임]] — `lazy`의 원리와 잠금 방식
- [[13-02_객체_초기화_순서]] — 만드는 도중에 읽히는 값
- [[49-01_테스트_기초]] — 테스트 준비 코드
