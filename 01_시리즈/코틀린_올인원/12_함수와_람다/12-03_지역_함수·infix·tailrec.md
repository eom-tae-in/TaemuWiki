---
id: "12-03"
title: 지역 함수·infix·tailrec
part: "[[12-00_함수와_람다_지도]]"
type: concept
level: 2
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[12-01_함수_선언_기초]]"
  - "[[12-02_기본_인자와_이름_있는_인자]]"
  - "[[02-01_변수와_메모리]]"
related:
  - "[[12-06_클로저]]"
  - "[[14-04_연산자_오버로딩_규약]]"
  - "[[16-01_확장_함수]]"
aliases: [지역 함수, local function, infix, 중위 표기, 중위 함수, tailrec, 꼬리 재귀, tail recursion, 재귀 함수]
examples:
  - _examples/core/src/commonMain/kotlin/core/functions/LocalInfixTailrec.kt
  - _examples/core/src/compileErrors/kotlin/core/functions/InfixTailrecRules.kt
sources:
  - kotlin-docs:functions
checked_kotlin: "2.5.0"
checked_on: 2026-12-23
status: review
tags: [kotlin/functions]
---

# 12-03. 지역 함수·infix·tailrec — 특별한 모양의 함수 셋

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[12-02_기본_인자와_이름_있는_인자|기본 인자와 이름 있는 인자]]로 함수를 부르는 방법을 넓혔어요.
> **이 노트**는 함수 안에 숨기는 **지역 함수**, 점과 괄호 없이 부르는 **`infix`**, 쌓이지 않는 재귀 **`tailrec`** 를 봐요.
> **다음**은 [[12-04_함수_타입|함수 타입]]이에요.
>
> 이 노트의 목표
> 1. 한 함수에서만 쓰는 반복을 지역 함수로 뽑을 수 있어요.
> 2. `infix`가 어울리는 이름과 아닌 이름을 가릴 수 있어요.
> 3. 재귀가 꼬리 재귀인지 판단하고 `tailrec`을 붙일 수 있어요.
>
> 읽는 시간 약 20분 · 회독 레벨 2

## 1. 왜 필요할까

세 가지 불편이 있어요.

- 가입 검사 함수 안에서 "틀리면 목록에 메시지를 더한다"가 세 번 되풀이돼요. 밖으로 빼자니 다른 데서는 쓸 일이 없어요.
- `"언어".to("코틀린")`은 맞는 코드지만 읽기가 어색해요.
- 1부터 백만까지 더하는 함수를 재귀로 짰더니 `StackOverflowError`로 멈춰요.

## 2. 직관

- **지역 함수**는 요리하다 옆에 붙여 둔 **메모**예요. 이 요리가 끝나면 볼 일이 없어요.
- **`infix`** 는 두 값 사이에 놓는 **말**이에요. "10 퍼센트 of 25,000"처럼 읽혀요.
- **`tailrec`** 은 **이어달리기**예요. 바통을 넘긴 주자는 집에 가도 돼요. 보통 재귀는 **줄 서서 기다리기**예요. 뒷사람의 답이 올 때까지 앞사람이 모두 서 있어야 해요.

## 3. 정확한 정의

| 이름 | 무엇 | 조건 |
|---|---|---|
| **지역 함수** | 함수 안에 선언한 함수 | 선언한 함수 안에서만 보여요. 바깥 변수를 읽고 바꿀 수 있어요 |
| **`infix` 함수** | `a 이름 b`로 부를 수 있는 함수 | 멤버나 확장 함수, 매개변수 하나, `vararg`와 기본값 없음 |
| **`tailrec` 함수** | 컴파일러가 반복문으로 바꾸는 재귀 함수 | 자기를 부르는 것이 **마지막 일**이어야 해요 |

> [!quote] 📜 명세 — [공식 문서 · 함수](https://kotlinlang.org/docs/functions.html)
> `tailrec`은 함수가 마지막 연산으로 자기를 부를 때만 쓸 수 있어요. 재귀 호출 뒤에 할 일이 더 있거나, `try`/`catch`/`finally` 안에 있거나, 함수가 `open`이면 쓸 수 없어요. `infix` 호출의 우선순위는 산술 연산자, 타입 변환, `rangeTo`보다 낮고 `&&`, `||`, `is`, `in`보다 높아요.

> [!tip] 🧩 비유가 깨지는 지점
> 이어달리기에서는 주자가 정말로 여러 명이에요. `tailrec` 함수는 컴파일된 뒤에 **주자가 한 명**이에요. 같은 사람이 출발선으로 돌아가 바통(매개변수)만 바꿔 들고 다시 뛰어요. 그래서 자리를 하나만 써요.

## 4. 가장 작은 예제

```kotlin title="LocalInfixTailrec.kt" snippet="_examples/core/src/commonMain/kotlin/core/functions/LocalInfixTailrec.kt#local"
fun checkSignUp(name: String, email: String): List<String> {
    val problems = mutableListOf<String>()

    fun check(ok: Boolean, message: String) {        // checkSignUp 안에서만 보인다
        if (!ok) problems += message                 // 바깥의 problems를 쓴다
    }

    check(name.isNotBlank(), "이름이 비었어요")
    check(name.length <= 10, "이름이 너무 길어요")
    check("@" in email, "이메일 모양이 아니에요")
    return problems
}
```

`checkSignUp(" ", "메일")`은 `[이름이 비었어요, 이메일 모양이 아니에요]`예요. `check`는 `problems`를 매개변수로 받지 않았어요. 바깥 함수의 변수를 그대로 써요. 이런 성질을 [[12-06_클로저|클로저]]라고 해요.

## 5. 실행 과정 따라가기

**① 재귀를 안에 숨겨요.**

```kotlin title="LocalInfixTailrec.kt" snippet="_examples/core/src/commonMain/kotlin/core/functions/LocalInfixTailrec.kt#local-recursion"
class Folder(val name: String, val files: Int, val children: List<Folder> = emptyList())

fun countFiles(root: Folder): Int {
    var total = 0

    fun visit(folder: Folder) {
        total += folder.files
        for (child in folder.children) visit(child)
    }

    visit(root)
    return total
}
```

부르는 쪽은 `countFiles(집)`만 알면 돼요. 누적용 `total`과 방문 함수 `visit`는 밖에서 보이지 않아요.

**② 두 값 사이에 놓아요.**

```kotlin title="LocalInfixTailrec.kt" snippet="_examples/core/src/commonMain/kotlin/core/functions/LocalInfixTailrec.kt#infix"
class Schedule {
    val entries = mutableListOf<String>()

    infix fun add(entry: String): Schedule {
        entries += entry
        return this
    }
}

infix fun Int.percentOf(total: Int): Int = total * this / 100

fun infixCalls(): List<Any> = listOf(
    10 percentOf 25_000,                              // 10.percentOf(25_000)과 같다
    (Schedule() add "회의" add "점심").entries,
    "언어" to "코틀린",                                // to도 infix 함수다
)
```

`10 percentOf 25_000`은 2,500이에요. `infix`가 붙어도 `10.percentOf(25_000)`으로 부를 수 있어요. `to`, `until`, `downTo`, `step`, `shl`도 언어의 특별한 문법이 아니라 `infix` 함수예요.

**③ 재귀가 쌓이는 모습이에요.**

```kotlin title="LocalInfixTailrec.kt" snippet="_examples/core/src/commonMain/kotlin/core/functions/LocalInfixTailrec.kt#recursion"
fun sumTo(n: Int): Long = if (n == 0) 0 else n + sumTo(n - 1)          // 돌아와서 더할 일이 남는다

tailrec fun sumToTail(n: Int, soFar: Long = 0): Long =
    if (n == 0) soFar else sumToTail(n - 1, soFar + n)                 // 부르고 나면 할 일이 없다
```

| `sumTo(3)` | `sumToTail(3)` |
|---|---|
| `3 + sumTo(2)` — 답을 기다려요 | `sumToTail(2, 3)` |
| `3 + (2 + sumTo(1))` | `sumToTail(1, 5)` |
| `3 + (2 + (1 + sumTo(0)))` — 넷이 줄 서 있어요 | `sumToTail(0, 6)` |
| `3 + (2 + (1 + 0))` → 6 | `6` |

`sumTo`는 돌아와서 **더하는 일**이 남아 있어서 앞의 호출을 치울 수 없어요. `sumToTail`은 지금까지의 합을 매개변수로 넘기니 돌아올 이유가 없어요. JVM에서 `sumTo(1_000_000)`은 `StackOverflowError`로 끝나고, `sumToTail(1_000_000)`은 500,000,500,000을 돌려줘요.

## 6. 내부에서는

**`tailrec`은 반복문이 돼요.** `sumToTail`은 이 함수와 같은 일을 하도록 컴파일돼요.

```kotlin title="LocalInfixTailrec.kt" snippet="_examples/core/src/commonMain/kotlin/core/functions/LocalInfixTailrec.kt#as-loop"
fun sumToLoop(n: Int): Long {
    var soFar = 0L
    var rest = n
    while (rest != 0) {
        soFar += rest
        rest -= 1
    }
    return soFar
}
```

호출이 아예 없으니 [[02-01_변수와_메모리|스택]]이 쌓이지 않아요.

**`tailrec`을 잘못 붙이면 오류가 아니라 경고예요.** `sumTo`에 `tailrec`을 붙이면 컴파일은 되고 이렇게 말해요.

```text fragment
warning: a function is marked as tail-recursive but no tail calls are found.
warning: recursive call is not a tail call.
```

실행하면 평범한 재귀라서 큰 수에서 똑같이 멈춰요. 이 경고는 꼭 읽어야 해요.

**문법을 어기면 오류예요.**

```kotlin title="InfixTailrecRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/functions/InfixTailrecRules.kt#infix-tailrec-rules"
infix fun join(a: String): String = a // ❌ 컴파일 오류(INAPPLICABLE_INFIX_MODIFIER)

fun outer(): Int {
    fun helper(): Int = 1
    return helper()
}

fun other(): Int = helper() // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
```

```kotlin title="TailrecOpenRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/functions/TailrecOpenRules.kt#tailrec-open-rules"
open class Counter {
    tailrec open fun down(n: Int): Int = if (n == 0) 0 else down(n - 1) // ❌ 컴파일 오류(TAILREC_ON_VIRTUAL_MEMBER_ERROR)
}
```

`open` 함수에 `tailrec`을 못 붙이는 이유는, 하위 클래스가 오버라이드하면 "자기를 부른다"가 더는 사실이 아닐 수 있기 때문이에요(`Tailrec is prohibited on open and abstract members.`).

## 7. 다른 개념과의 관계

- **[[12-06_클로저|클로저]]**: 지역 함수가 바깥 변수를 붙잡는 원리예요. 람다도 똑같아요.
- **[[14-04_연산자_오버로딩_규약|연산자 오버로딩]]**: `+`, `[]`, `in` 같은 **기호**를 함수로 만드는 방법이에요. `infix`는 **단어**예요.
- **[[16-01_확장_함수|확장 함수]]**: `Int.percentOf`처럼 이미 있는 타입에 `infix` 함수를 더할 때 써요.

## 8. 실전 판단 기준과 대안

| 상황 | 선택 |
|---|---|
| 한 함수 안에서만 되풀이되고 바깥 변수를 여럿 씀 | 지역 함수 |
| 지역 함수가 열 줄을 넘거나 따로 시험하고 싶음 | `private` 함수로 꺼내기 |
| 두 값이 **대등한 짝**이고 이름이 전치사처럼 읽힘 | `infix`(`to`, `until`, `shouldBe`) |
| 동작을 시키는 함수, 결과가 중요한 함수 | 평범한 함수. `user save db`는 어색해요 |
| 단순한 누적 | 반복문이나 `sum()`, `fold` |
| 상태가 매개변수 몇 개로 바뀌며 이어짐 | `tailrec` |
| 나무 모양을 양쪽으로 내려감 | 평범한 재귀. 깊이가 크면 직접 스택을 만들어요 |

`countFiles`의 `visit`는 자식마다 부르니 꼬리 재귀가 될 수 없어요. 폴더 깊이가 수십이라면 괜찮고, 수만이 될 수 있다면 `ArrayDeque`로 바꿔요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "마지막 줄에서 자기를 부르면 꼬리 재귀다."** `return n + sumTo(n - 1)`은 마지막 줄이지만, 마지막 **일**은 더하기예요.

**오해 2 — "지역 함수는 부를 때마다 새로 컴파일돼서 느리다."** 컴파일은 한 번이에요. 바깥 변수를 바꾸는 지역 함수는 그 변수를 담을 작은 객체가 하나 필요할 뿐이에요.

> [!warning] ⚠️ 함정
> **`infix`는 산술보다 늦게 묶여요.**
>
> ```kotlin title="LocalInfixTailrec.kt" snippet="_examples/core/src/commonMain/kotlin/core/functions/LocalInfixTailrec.kt#infix-precedence"
> fun infixPrecedence(): List<Any> = listOf(
>     1 shl 2 + 3,                                      // 1 shl (2 + 3)
>     (1 shl 2) + 3,
>     10 percentOf 100 + 100,                           // 10 percentOf (100 + 100)
>     0 until 2 * 2,                                    // 0 until (2 * 2)
> )
> ```
>
> 결과는 `[32, 7, 20, 0..3]`이에요. `10 percentOf 100 + 100`은 "100의 10퍼센트에 100을 더한 110"이 아니라 "200의 10퍼센트인 20"이에요. 섞어 쓸 때는 괄호를 쳐요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: `tailrec`은 반복문과 같은 속도예요. 재귀가 자연스러운 문제라면 망설일 이유가 없어요.
- **안전성**: 사용자가 준 자료(중첩된 JSON, 폴더)를 재귀로 돌면 깊이를 공격자가 정할 수 있어요. 최대 깊이를 두거나 반복문으로 바꿔요.
- **유지보수**: `infix`를 늘리면 처음 보는 사람은 그것이 문법인지 함수인지 몰라요. 팀 코드에서는 몇 개만 골라 써요.

## 11. 확인 문제

1. `tailrec fun factorial(n: Int): Long = if (n <= 1) 1 else n * factorial(n - 1)`은 꼬리 재귀일까요? 아니라면 고쳐 보세요.
2. `infix fun log(message: String)`을 파일 맨 바깥에 쓰면 왜 안 될까요?
3. `1 to 2 + 3`의 값은 무엇일까요?

> [!example]- 🧩 정답과 해설
> 1. 아니에요. 돌아와서 `n *`을 해야 해요. `tailrec fun factorial(n: Int, soFar: Long = 1): Long = if (n <= 1) soFar else factorial(n - 1, soFar * n)`이면 돼요.
> 2. `infix`는 왼쪽에 놓을 **수신 객체**가 있어야 해요. 그래서 멤버 함수나 확장 함수에만 붙일 수 있어요.
> 3. `(1, 5)`예요. `to`는 `+`보다 늦게 묶이니 `1 to (2 + 3)`이에요.

## 12. 핵심 정리

지역 함수는 한 함수에서만 쓰는 일을 그 안에 숨기고, 바깥 변수를 그대로 써요. `infix`는 매개변수가 하나인 멤버나 확장 함수를 두 값 사이에 놓고 부르게 하며, 산술보다 늦게 묶여요. 재귀 호출이 마지막 일이면 `tailrec`을 붙여 스택이 쌓이지 않는 반복문으로 바꿀 수 있어요. 돌아와서 할 일이 남았다면 그 일을 매개변수에 실어 넘겨요. 꼬리 재귀가 아닌데 붙이면 오류가 아니라 경고만 나오니 경고를 읽어요.

## 이 개념이 쓰이는 코틀린 노트

- [[12-06_클로저]] — 바깥 변수를 붙잡는 함수
- [[14-04_연산자_오버로딩_규약]] — 기호로 부르는 함수
- [[16-01_확장_함수]] — `infix` 함수를 더하는 흔한 방법
