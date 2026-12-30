---
id: "17-02"
title: inline 함수
part: "[[17-00_inline_함수_지도]]"
type: concept
level: 2
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[17-01_람다의_런타임_비용]]"
  - "[[12-08_고차_함수]]"
related:
  - "[[17-03_비지역_반환]]"
  - "[[15-06_reified_타입_매개변수]]"
  - "[[16-06_스코프_함수]]"
aliases: [inline 함수, 인라인 함수, inline function, 인라인 전개, inlining]
examples:
  - _examples/core/src/commonMain/kotlin/core/inlining/InlineFunctions.kt
  - _examples/core/src/compileErrors/kotlin/core/inlining/InlineRules.kt
viz: [core-inline-expansion]
sources:
  - kotlin-docs:inline-functions
checked_kotlin: "2.5.0"
checked_on: 2026-12-23
status: review
tags: [kotlin/inline]
---

# 17-02. inline 함수 — 부르지 않고 펼쳐 넣기

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[17-01_람다의_런타임_비용|람다의 비용]]이 객체와 간접 호출이라는 것을 봤어요.
> **이 노트**는 함수의 몸을 부른 자리에 **복사해 넣어** 그 비용을 없애는 `inline`이에요. 복사한다는 사실에서 이 파트의 나머지가 다 나와요.
> **다음**은 복사된 람다 안의 `return`이 바깥 함수를 끝내는 [[17-03_비지역_반환|비지역 반환]]이에요.
>
> 이 노트의 목표
> 1. `inline` 함수를 부른 자리가 어떤 코드로 바뀌는지 손으로 펼칠 수 있어요.
> 2. 무엇이 좋아지고 무엇이 나빠지는지 말할 수 있어요.
> 3. `inline`이 안 되는 경우를 알아요.
>
> 읽는 시간 약 20분 · 회독 레벨 2

## 1. 왜 필요할까

앞뒤로 기록을 남기는 함수 `logged(log, "차") { … }`를 만들었어요. 어디에나 쓰고 싶은데, 부를 때마다 람다 객체가 생기고 간접 호출이 한 번 더 있어요. 그렇다고 기록하는 두 줄을 스무 곳에 복사하면 고칠 때 스무 곳을 고쳐야 해요.

**쓰는 사람은 함수로, 실행은 복사한 것처럼** 할 수 없을까요? 복사를 컴파일러에게 시키면 돼요.

## 2. 직관

요리책에 "기본 육수 내기(12쪽 참고)"라고 적혀 있어요. 보통 함수는 **12쪽으로 갔다가 돌아오는** 거예요. `inline`은 인쇄소가 책을 찍을 때 "12쪽 참고" 자리에 **12쪽의 글을 그대로 넣어** 찍는 거예요. 읽는 사람은 책장을 넘기지 않아요. 대신 책이 두꺼워져요.

## 3. 정확한 정의

```kotlin fragment
inline fun <T> logged(log: MutableList<String>, name: String, block: () -> T): T { … }
```

함수 앞에 `inline`을 붙이면, 컴파일러가 **함수의 몸과 넘긴 람다의 몸을 부른 자리에 넣어요.** 이것을 **인라인 전개**라고 해요.

> [!quote] 📜 명세 — [공식 문서 · inline 함수](https://kotlinlang.org/docs/inline-functions.html)
> `inline` 변경자는 함수 자신과 함수에 넘긴 람다에 모두 영향을 줘요. 둘 다 부른 자리에 인라인돼요. 인라인하면 만들어지는 코드가 커질 수 있어요. 큰 함수를 피하는 식으로 알맞게 하면 성능에서 이득을 봐요.

> [!tip] 🧩 비유가 깨지는 지점
> 책에 넣은 글은 글자 그대로지만, 컴파일러는 **뜻을 지키며** 넣어요. 함수 안의 변수 이름이 부른 쪽의 변수와 같아도 섞이지 않고, 인자로 넘긴 식은 한 번만 계산돼요. 단순한 찾아 바꾸기가 아니에요.

## 4. 가장 작은 예제

```kotlin title="InlineFunctions.kt" snippet="_examples/core/src/commonMain/kotlin/core/inlining/InlineFunctions.kt#smallest"
inline fun <T> logged(log: MutableList<String>, name: String, block: () -> T): T {
    log += "$name 시작"
    val result = block()
    log += "$name 끝"
    return result
}

fun makeTea(log: MutableList<String>): Int {
    val cups = logged(log, "차") {
        log += "물 붓기"
        2
    }
    return cups + 1
}
```

`makeTea`를 컴파일하면 대략 이런 코드가 돼요.

```kotlin title="InlineFunctions.kt" snippet="_examples/core/src/commonMain/kotlin/core/inlining/InlineFunctions.kt#expanded"
fun makeTeaExpanded(log: MutableList<String>): Int {
    log += "차 시작"
    log += "물 붓기"
    val result = 2
    log += "차 끝"
    val cups = result
    return cups + 1
}
```

`logged`를 부르는 줄도, 람다도 없어졌어요. 두 함수의 결과와 기록이 같다는 것을 테스트로 확인했어요.

## 5. 실행 과정 따라가기

> [!viz] V06 · inline 전개와 비지역 return
> 🌐 [웹에서 단계·일시정지·속도를 조절하며 보기](https://eom-tae-in.github.io/TaemuWiki/kotlin/viz/core-inline-expansion/)
> **학습 목표**: inline 함수를 부른 자리에 함수의 몸과 람다의 몸이 펼쳐진다는 것을 말하고, 그래서 람다 안의 return이 바깥 함수를 끝낸다는 것을 예측할 수 있어요.
>
> > [!note]- 단계별 설명 (시나리오 3개 · 11단계)
> > **① 펼쳐진 모습**
> > 1. 위는 우리가 쓴 코드, 아래는 컴파일러가 만드는 모양을 손으로 옮긴 코드예요. makeTea가 시작됐어요. (InlineFunctions.kt 12·22행)
> > 2. logged를 부르는 줄이에요. 부르는 대신 logged의 첫 줄이 여기 펼쳐져 있어요. 새 프레임은 쌓이지 않아요. (InlineFunctions.kt 13·6·23행)
> >     - 🔮 logged를 만나면 호출 스택은 어떻게 될까요? → **그대로예요. logged의 코드가 makeTea 안에 있어요**. inline 함수는 부른 자리에 몸이 복사돼요. JVM에서 스택 추적을 찍어 보면 logged라는 이름이 나오지 않아요.
> > 3. block()이 있던 자리에는 람다의 몸이 들어가요. 람다 객체도 만들지 않아요. 마지막 식 2가 result예요. (InlineFunctions.kt 14·7·24·25행)
> > 4. logged의 나머지 줄이 이어져요. $name은 "차"로 채워졌어요. (InlineFunctions.kt 8·26행)
> > 5. logged의 결과가 cups에 담기고, makeTea는 3을 돌려줘요. 처음부터 끝까지 프레임은 하나였어요. (InlineFunctions.kt 17·27·28행)
> >
> > **② 람다 안의 return**
> > 1. 같은 logged에 return이 든 람다를 넘겼어요. 첫 줄 "일 시작"이 기록돼요. (NonLocalReturn.kt 61행, InlineFunctions.kt 6행)
> > 2. 람다의 return은 펼쳐진 뒤에 leaveLogged의 return이 돼요. 그래서 leaveLogged가 끝나요. (NonLocalReturn.kt 62행, InlineFunctions.kt 7행)
> >     - 🔮 이 return은 무엇을 끝낼까요? → **leaveLogged 전체를 끝내요**. 람다의 몸이 leaveLogged 안에 펼쳐져 있으니, 그 자리의 return은 leaveLogged의 return이에요.
> > 3. "일 끝"은 기록되지 않았어요. logged의 나머지 줄까지 건너뛴 거예요. (InlineFunctions.kt 8행)
> >
> > **③ finally는 지나가요**
> > 1. 이번에는 몸을 try와 finally로 감싼 loggedSafely예요. "일 시작"이 기록돼요. (NonLocalReturn.kt 78·69행)
> > 2. return으로 나가려고 해요. 나가기 전에 감싸고 있는 finally를 먼저 지나가요. "일 끝"이 기록돼요. (NonLocalReturn.kt 79·73행)
> >     - 🔮 이번에는 "일 끝"이 기록될까요? → **네. finally는 나가는 길에 실행돼요**. return이든 예외든, try를 벗어날 때 finally를 거쳐요.
> > 3. leaveSafely가 "중간에 나감"을 돌려주고 끝났어요. 뒷정리도 빠지지 않았어요. (NonLocalReturn.kt 79행)
> >
> > 기록의 순서와 결과는 실제로 실행해 테스트로 확인했어요(InliningTest). 펼친 코드는 이해를 돕기 위해 손으로 쓴 것이고, 실제 컴파일러는 표시용 변수를 몇 개 더 만들어요.

펼치는 순서를 손으로 해 봐요.

1. `logged`의 몸을 부른 자리에 옮겨요.
2. 매개변수를 넘긴 값으로 바꿔요. `$name`은 `차`예요.
3. `block()`이 있는 자리에 람다의 몸을 넣어요. 람다의 마지막 식 `2`가 `block()`의 값이에요.
4. `return result`는 `logged`의 결과이니 `cups`에 담겨요.

**이름은 섞이지 않아요.**

```kotlin title="InlineFunctions.kt" snippet="_examples/core/src/commonMain/kotlin/core/inlining/InlineFunctions.kt#own-names"
fun ownNames(log: MutableList<String>): Int {
    val result = 10
    return logged(log, "계산") { result + 1 }
}
```

`logged` 안에도 `result`가 있지만 람다의 `result`는 바깥의 10이에요. 결과는 11이에요.

**인자는 한 번만 계산해요.**

```kotlin title="InlineFunctions.kt" snippet="_examples/core/src/commonMain/kotlin/core/inlining/InlineFunctions.kt#evaluated-once"
inline fun twice(value: Int, block: (Int) -> Unit) {
    block(value)
    block(value)
}

fun evaluatedOnce(log: MutableList<String>): List<String> {
    fun next(): Int {
        log += "계산"
        return 7
    }
    twice(next()) { log += "받음 $it" }
    return log
}
```

`[계산, 받음 7, 받음 7]`이에요. `value`가 두 번 쓰였지만 `next()`는 한 번 불렸어요.

## 6. 내부에서는

> [!note] 🖥️ JVM에서는 — [공식 문서](https://kotlinlang.org/docs/inline-functions.html)
> 람다 안에서 바깥 변수를 바꾸는 코드를 두 가지로 컴파일해 봤어요(2.5.0). 보통 함수에 넘기면 `Ref$IntRef` 상자를 만들고 `invokedynamic`으로 함수 객체를 얻어요. `inline` 함수에 넘기면 둘 다 없고, 변수를 더하는 명령(`iadd`)만 남아요. 스택 추적에도 `logged`라는 이름이 나오지 않아요.

`inline`이어도 펼쳐지지 않는 경우가 있어요. 람다를 **직접 쓰지 않고 변수로** 넘기면, 컴파일할 때 그 안을 볼 수 없으니 함수 객체를 그대로 불러요.

```kotlin title="InlineFunctions.kt" snippet="_examples/core/src/commonMain/kotlin/core/inlining/InlineFunctions.kt#function-value"
fun withFunctionValue(log: MutableList<String>, block: () -> Int): Int = logged(log, "받은 값", block)
```

`logged`의 몸은 펼쳐지지만 `block`은 여전히 간접 호출이에요. `withFunctionValue`도 `inline`으로 만들면 끝까지 펼쳐져요.

## 7. 다른 개념과의 관계

- **[[15-06_reified_타입_매개변수|`reified`]]**: 복사하면서 타입 이름을 적어 넣을 수 있어요. `inline`이라서 되는 일이에요.
- **[[16-06_스코프_함수|스코프 함수]]**: `let`, `apply`, `also`가 부담 없는 까닭이에요.
- **[[13-11_value_class|value class]]**: 이름에 "인라인"이 들어가지만 다른 기능이에요. 함수의 몸이 아니라 감싼 객체를 없애요.

## 8. 실전 판단 기준과 대안

| 좋아지는 것 | 나빠지는 것 |
|---|---|
| 람다 객체와 간접 호출이 없어져요 | 부른 자리마다 코드가 늘어요 |
| 람다에서 `return`으로 나갈 수 있어요 | 공개 함수의 몸을 바꿔도 이미 컴파일된 곳은 옛 코드예요([[17-05_inline_프로퍼티와_@PublishedApi\|17-05]]) |
| `reified`를 쓸 수 있어요 | `private` 멤버를 쓰는 데 제한이 생겨요 |

**작은 함수이고, 람다를 받으면** `inline`이 어울려요. 람다도 `reified`도 없으면 붙이지 않아요. 컴파일러도 이득이 적다고 경고해요. 자세한 기준은 [[17-06_inline_사용_판단_기준|17-06]]에서 다뤄요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "`inline`을 붙이면 무엇이든 빨라진다."** 람다가 없는 작은 함수는 실행 환경이 알아서 펼칠 때가 많아요. 큰 함수에 붙이면 코드만 커져요.

**안 되는 것들이에요.** 자기를 부르는 함수는 끝없이 펼쳐야 하니 안 되고, 오버라이드할 수 있는 멤버는 실행할 때까지 어느 몸을 펼칠지 모르니 안 돼요.

```kotlin title="InlineRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/inlining/InlineRules.kt#inline-limits"
inline fun countDown(number: Int): Int =
    if (number == 0) 0 else countDown(number - 1) // ❌ 컴파일 오류(RECURSION_IN_INLINE)

open class Screen {
    open inline fun draw(block: () -> Unit) = block() // ❌ 컴파일 오류(DECLARATION_CANT_BE_INLINED)
}
```

> [!warning] ⚠️ 함정
> **`inline` 함수가 `inline` 함수를 부르면 곱으로 늘어요.** 열 줄짜리 함수를 세 번 부르는 `inline` 함수를 스무 곳에서 부르면 육백 줄이에요. `inline` 함수의 몸은 짧게 두고, 긴 일은 보통 함수로 빼서 그것을 부르게 해요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 가장 큰 이득은 반복문 안에서 불리는, 람다를 받는 작은 함수에서 나와요.
- **안전성**: 람다를 직접 쓰면 `return`이 바깥 함수를 끝낼 수 있어요. 뒷정리는 `finally`에 둬요([[17-03_비지역_반환|17-03]]).
- **유지보수**: 스택 추적에 함수 이름이 안 나와요. IDE는 펼쳐진 줄을 원래 파일로 이어 보여 주지만, 다른 도구에서는 줄 번호가 낯설 수 있어요.

## 11. 확인 문제

1. `inline fun twice(block: () -> Unit) { block(); block() }`을 `twice { print("가") }`로 부른 자리는 어떤 코드가 될까요?
2. `val task = { print("가") }; twice(task)`는 어떻게 다를까요?
3. `numbers.filter { it > 0 }.map { it * 2 }`에서 만들어지는 객체는 무엇일까요?

> [!example]- 🧩 정답과 해설
> 1. `print("가"); print("가")`예요.
> 2. `twice`의 몸은 펼쳐지지만 `task`는 함수 객체로 남아 `task()`를 두 번 불러요.
> 3. 람다 객체는 없어요. `filter`가 만든 목록과 `map`이 만든 목록, 이렇게 목록 둘이에요.

## 12. 핵심 정리

`inline` 함수는 부르는 대신 함수의 몸과 람다의 몸을 부른 자리에 펼쳐 넣어요. 그래서 람다 객체와 간접 호출이 없어지고, `return`으로 나가기와 `reified`가 가능해져요. 대신 부른 자리마다 코드가 늘어요. 직접 쓴 람다만 펼쳐지고, 변수로 넘긴 함수 값은 그대로 불러요. 작고 람다를 받는 함수에 붙이고, 재귀 함수와 오버라이드할 수 있는 멤버에는 붙일 수 없어요.

## 이 개념이 쓰이는 코틀린 노트

- [[17-04_noinline과_crossinline]] — 일부 람다만 펼치기
- [[18-04_컬렉션_변환_연산]] — 대부분이 `inline`
- [[17-07_inline_함수의_JVM_바이트코드(심화)]] — 전과 후의 바이트코드
