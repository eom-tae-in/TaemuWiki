---
id: "09-06"
title: if와 when
part: "[[09-00_기본_문법과_제어_흐름_지도]]"
type: concept
level: 1
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[03-01_식과_문]]"
  - "[[09-05_기본_연산자]]"
related:
  - "[[10-04_타입_검사와_캐스트]]"
  - "[[11-04_스마트_캐스트]]"
  - "[[13-07_enum_class]]"
  - "[[13-08_sealed_클래스와_닫힌_계층]]"
aliases: [when 식, if 식, 가드 조건, 완전성 검사, exhaustive when, 코틀린 조건문]
examples:
  - _examples/core/src/commonMain/kotlin/core/basics/Branches.kt
  - _examples/core/src/compileErrors/kotlin/core/basics/BranchRules.kt
sources:
  - kotlin-docs:control-flow
  - kotlin-docs:whatsnew22
  - kotlin-docs:whatsnew23
  - kotlin-docs:coding-conventions
  - kotlin-spec:expressions
  - keep:guards
checked_kotlin: "2.4.21"
checked_on: 2026-12-23
status: review
tags: [kotlin/basics]
---

# 09-06. if와 when — 갈림길에서 값을 들고 나오기

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[03-01_식과_문|식과 문]]에서 "식은 값을 준다"는 것을, [[09-05_기본_연산자|기본 연산자]]에서 참·거짓을 만드는 법을 봤어요.
> **이 노트**는 그 참·거짓으로 길을 나누는 `if`와 `when`이에요. 코틀린에서는 둘 다 **값을 주는 식**이고, `when`은 빠뜨린 경우를 컴파일러가 찾아 줘요.
> **다음**은 [[09-07_반복문과_범위|반복문과 범위]]예요.
>
> 이 노트의 목표
> 1. `if`와 `when`의 결과를 바로 `val`에 담을 수 있어요.
> 2. 갈래의 순서가 결과를 바꾸는 이유를 설명할 수 있어요.
> 3. `else`를 쓸 때와 쓰지 않을 때를 구별할 수 있어요.
>
> 읽는 시간 약 25분 · 회독 레벨 1

## 1. 왜 필요할까

주문 상태가 네 가지인 앱에 "환불됨"이 새로 생겼어요. 상태마다 다른 문구를 보여 주는 곳이 열두 군데예요. 열한 군데를 고치고 한 군데를 빠뜨렸더니, 환불한 손님에게 "배송 중이에요"가 나갔어요.

사람은 이런 것을 늘 빠뜨려요. 코틀린의 `when`은 **모아 둔 경우를 다 다뤘는지** 컴파일러가 확인하게 할 수 있어요. 빠뜨린 열두 번째 자리가 컴파일 오류로 나타나요. 이 노트의 뒷부분이 그 이야기예요.

## 2. 직관

- **`if`** 는 **갈림길**이에요. 질문 하나에 예·아니요로 나뉘어요.
- **`when`** 은 **우편물 분류함**이에요. 봉투를 하나 들고 왼쪽 칸부터 보면서 "여기 맞나?"를 물어요. **처음 맞는 칸**에 넣고 끝나요. 뒤에 더 잘 맞는 칸이 있어도 보지 않아요.
- `else`는 "아무 데도 안 맞으면 여기"라고 적힌 마지막 칸이에요.

갈림길 끝에는 **결과물**이 놓여 있어요. 코틀린에서는 어느 길로 가든 그 결과물을 들고 나와 이름을 붙일 수 있어요.

## 3. 정확한 정의

- **`if` 식**: `if (조건) A else B`. 조건이 참이면 A, 거짓이면 B의 값이에요. 값으로 쓸 때는 `else`가 있어야 해요. 갈래가 블록이면 **마지막 식**이 그 갈래의 값이에요.
- **`when` 식**: 위에서부터 조건을 보고 처음 맞는 갈래의 값을 줘요.
- **대상(subject)**: `when (x)`의 `x`예요. 갈래에서 `값`, `in 범위`, `is 타입`으로 비교해요. 대상 없이 `when { 조건 -> … }`으로도 써요.
- **가드 조건(guard condition)**: 갈래의 조건 뒤에 `if`로 붙이는 추가 질문이에요.
- **완전성(exhaustiveness)**: 가능한 경우를 빠짐없이 다룬 상태예요. `Boolean`, `enum class`, `sealed` 타입처럼 경우의 수가 정해진 대상은 `else` 없이도 완전할 수 있어요.

> [!quote] 📜 명세 — [공식 문서 · 조건과 반복](https://kotlinlang.org/docs/control-flow.html)
> `when`을 식으로 쓰면 가능한 모든 경우를 다뤄야 해요. 가드가 붙은 갈래의 코드는 앞의 조건과 가드가 모두 참일 때만 실행돼요.

> [!tip] 🧩 비유가 깨지는 지점
> 진짜 분류함은 봉투를 한 번에 훑어 맞는 칸을 찾지만, `when`은 **위에서부터 차례로** 물어요. 그래서 넓은 조건을 위에 두면 아래의 좁은 조건은 기회를 얻지 못해요(5절).

## 4. 가장 작은 예제

```kotlin title="Branches.kt" snippet="_examples/core/src/commonMain/kotlin/core/basics/Branches.kt#if-expression"
fun ticketPrice(age: Int): Int = if (age < 19) 8_000 else 12_000

fun ticketPriceWithNotice(age: Int, notices: MutableList<String>): Int {
    val price = if (age < 19) {
        notices += "학생증을 보여 주세요"
        8_000
    } else {
        12_000
    }
    return price
}
```

첫 함수는 `if`의 값이 그대로 함수의 결과예요. 코틀린에 `조건 ? A : B`라는 삼항 연산자가 없는 이유이기도 해요. `if`가 그 일을 해요.

두 번째 함수처럼 갈래 안에서 다른 일을 해도 돼요. 블록의 **마지막 줄**(`8_000`)이 그 갈래의 값이에요.

여러 값과 비교할 때는 `when`이 깔끔해요.

```kotlin title="Branches.kt" snippet="_examples/core/src/commonMain/kotlin/core/basics/Branches.kt#when-subject"
fun season(month: Int): String = when (month) {
    12, 1, 2 -> "겨울"
    in 3..5 -> "봄"
    in 6..8 -> "여름"
    in 9..11 -> "가을"
    else -> "없는 달: $month"
}
```

쉼표는 "이 중 하나", `in 3..5`는 "3부터 5 사이"예요. 자바의 옛 `switch`처럼 다음 칸으로 흘러내리지 않아서 `break`를 쓰지 않아요.

## 5. 실행 과정 따라가기

**① 순서가 답을 바꿔요.** 점수 95점을 두 함수에 넣어 봐요.

```kotlin title="Branches.kt" snippet="_examples/core/src/commonMain/kotlin/core/basics/Branches.kt#when-no-subject"
fun grade(score: Int): String = when {
    score >= 90 -> "A"
    score >= 80 -> "B"
    else -> "C"
}

fun gradeInWrongOrder(score: Int): String = when {
    score >= 80 -> "B"
    score >= 90 -> "A"
    else -> "C"
}
```

| 순서 | `grade(95)` | `gradeInWrongOrder(95)` |
|---|---|---|
| 첫 갈래 | `95 >= 90` 참 → **A** | `95 >= 80` 참 → **B** |
| 둘째 갈래 | 보지 않음 | 보지 않음. A는 영원히 나오지 않아요 |

컴파일러는 이 실수를 알려 주지 않아요. **좁은 조건을 위에, 넓은 조건을 아래에** 둬요.

**② 타입으로 나누기.**

```kotlin title="Branches.kt" snippet="_examples/core/src/commonMain/kotlin/core/basics/Branches.kt#when-type"
fun describe(value: Any?): String = when (value) {
    null -> "값이 없음"
    is String -> "글자 ${value.length}개"
    is List<*> -> "원소 ${value.size}개"
    else -> "그 밖의 값"
}
```

`is String` 갈래 안에서는 `value`를 바로 `String`으로 쓸 수 있어요. 컴파일러가 조건을 통과했다는 사실을 기억해 주는 것을 [[11-04_스마트_캐스트|스마트 캐스트]]라고 해요.

**③ 대상에 이름 붙이기.** 계산한 결과를 갈래 안에서도 써야 하면 `when` 안에서 바로 선언해요.

```kotlin title="Branches.kt" snippet="_examples/core/src/commonMain/kotlin/core/basics/Branches.kt#when-variable"
fun parsedLabel(input: String): String = when (val number = input.toIntOrNull()) {
    null -> "숫자가 아님"
    0 -> "영"
    else -> "두 배는 ${number * 2}"
}
```

`number`는 이 `when` 안에서만 살아 있어요. `null` 갈래를 위에서 처리했으니 `else`에서는 `null`이 아니라는 것도 컴파일러가 알아요.

## 6. 내부에서는

**가드 조건 — 같은 종류를 한 번 더 나누기.** 결제 수단이 카드인지 현금인지로 나눈 다음, 카드가 승인됐는지까지 봐야 한다면 이렇게 써요.

```kotlin title="Branches.kt" snippet="_examples/core/src/commonMain/kotlin/core/basics/Branches.kt#guard"
sealed interface Payment
class Card(val approved: Boolean) : Payment
class Cash(val amount: Int) : Payment

fun payWith(payment: Payment, price: Int): String = when (payment) {
    is Card if payment.approved -> "카드로 결제했어요"
    is Card -> "카드가 거절됐어요"
    is Cash if payment.amount < price -> "${price - payment.amount}원이 모자라요"
    is Cash -> "거스름돈 ${payment.amount - price}원"
}
```

`payWith(Card(false), 5_000)`은 첫 갈래의 `is Card`는 맞지만 가드가 거짓이라 **다음 갈래로** 내려가요. 두 번째 `is Card`가 나머지 카드를 받아요. 이 가드 없는 갈래를 지우면 "카드인데 승인되지 않은 경우"가 비어서 컴파일 오류가 나요. 컴파일러는 가드의 내용까지 계산하지 않기 때문이에요.

> [!note] 🕰️ Kotlin 2.2.0부터 — [가드 조건](https://kotlinlang.org/docs/whatsnew22.html)
> 2.1에서 실험 기능으로 나와 2.2.0에서 안정 기능이 됐어요. 대상이 있는 `when`에서만 쓸 수 있고, 쉼표로 조건을 여러 개 적은 갈래에는 붙일 수 없어요.

**컴파일러가 빠진 경우를 찾는 법.** `Role`은 값이 셋뿐인 `enum`이라 컴파일러가 전부 셀 수 있어요.

```kotlin title="Branches.kt" snippet="_examples/core/src/commonMain/kotlin/core/basics/Branches.kt#exhaustive"
enum class Role { ADMIN, MEMBER, GUEST }

fun homeMenu(role: Role): String = when (role) {
    Role.ADMIN -> "관리 화면"
    Role.MEMBER -> "내 화면"
    Role.GUEST -> "둘러보기"
}
```

나중에 `Role.OWNER`를 더하면 이 함수가 컴파일되지 않고, `Add the 'OWNER' branch or an 'else' branch.`라는 안내가 나와요. 1절의 열두 번째 자리를 찾아 주는 것이 이 기능이에요.

**앞에서 걸러 낸 경우도 기억해요.** 손님을 먼저 돌려보냈다면 아래에서는 둘만 다루면 돼요.

```kotlin title="Branches.kt" snippet="_examples/core/src/commonMain/kotlin/core/basics/Branches.kt#data-flow"
fun editMenu(role: Role): String {
    if (role == Role.GUEST) return "로그인이 필요해요"
    return when (role) {
        Role.ADMIN -> "모든 글 고치기"
        Role.MEMBER -> "내 글 고치기"
    }
}
```

> [!note] 🕰️ Kotlin 2.3.0부터 — [데이터 흐름 기반 완전성 검사](https://kotlinlang.org/docs/whatsnew23.html)
> 2.2의 언어 규칙으로 번역하면 같은 코드에서 `GUEST` 갈래가 없다는 오류가 나요. 그때는 도달하지 않는 갈래를 적거나 `else`를 써야 했어요.

> [!info] ⚙️ 구현 세부 · Kotlin 2.4.21 — 근거: `_examples/core/src/commonMain/kotlin/core/basics/Branches.kt`를 JVM 21 대상으로 컴파일한 결과
> `homeMenu`는 번호표를 보고 한 번에 건너뛰는 명령(`tableswitch`)으로, `season`은 비교를 차례로 하는 명령으로 번역돼요. 어느 쪽이든 "위에서부터 처음 맞는 갈래"라는 결과는 같아요.

## 7. 다른 개념과의 관계

- **[[13-07_enum_class|enum class]]** 와 **[[13-08_sealed_클래스와_닫힌_계층|sealed 클래스와 닫힌 계층]]**: 경우의 수를 닫아서 완전성 검사를 받을 수 있게 하는 타입이에요.
- **[[10-04_타입_검사와_캐스트|타입 검사와 캐스트]]**: `is`와 `as`의 규칙이에요.
- **[[03-06_상태_머신_기초|상태 머신 기초]]**: 상태와 사건을 `when`으로 나누면 상태 머신의 표가 그대로 코드가 돼요.

## 8. 실전 판단 기준과 대안

| 상황 | 권장 |
|---|---|
| 갈래가 둘 | `if` / `else` |
| 갈래가 셋 이상 | `when`. [코딩 규칙](https://kotlinlang.org/docs/coding-conventions.html)도 같은 권장이에요 |
| 한 값을 여러 값과 비교 | 대상이 있는 `when` |
| 서로 관계없는 조건들 | 대상이 없는 `when` |
| 잘못된 입력을 일찍 걸러 내기 | `if (…) return …`을 앞에 두고, 본론은 들여쓰지 않기 |
| 값이 `null`이면 기본값 | `?:`가 더 짧아요 |

**`else`를 쓸까 말까?** 우리가 정한 닫힌 목록(`enum`, `sealed`)이면 **쓰지 않아요.** 새 값이 생겼을 때 컴파일러의 도움을 받으려는 거예요. `else -> "기타"`를 넣는 순간 그 도움이 사라져요. 숫자나 문자열처럼 셀 수 없는 대상, 또는 앞으로 늘어날 수 있는 남의 라이브러리 값이면 `else`를 써요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "`when`은 `switch`의 다른 이름이다."** 값 비교만이 아니라 범위, 타입, 아무 조건이나 쓸 수 있고, 결과를 값으로 줘요. 다만 `when (score) { score >= 90 -> … }`처럼 대상과 조건을 함께 적으면 컴파일 오류예요. 조건마다 따로 물으려면 괄호 안의 대상을 지워요.

**오해 2 — "`else`가 없으면 아무것도 안 하니 괜찮다."** 식으로 쓰거나 대상이 `enum`·`sealed`·`Boolean`이면 컴파일러가 막아요. 하지만 `Int`나 `String`을 **문으로** 나누면 빠뜨려도 조용히 지나가요. 예상하지 못한 값이라면 `else -> error("모르는 값: $code")`로 드러내요.

컴파일러가 막아 주는 실수들이에요.

```kotlin title="BranchRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/basics/BranchRules.kt#branch-rules"
fun branchRules(signal: Signal, score: Int) {
    val label = if (score > 90) "A" // ❌ 컴파일 오류(INVALID_IF_AS_EXPRESSION)
    val action = when (signal) { // ❌ 컴파일 오류(NO_ELSE_IN_WHEN)
        Signal.RED -> "멈춰요"
        Signal.GREEN -> "가요"
    }
    when (score) {
        1, 2 if signal == Signal.RED -> println("?") // ❌ 컴파일 오류(COMMA_IN_WHEN_CONDITION_WITH_WHEN_GUARD)
    }
}
```

> [!warning] ⚠️ 함정
> **`else`는 뒤에 오는 계산까지 다 가져가요.** 회원은 배송비가 0원이고, 포장비는 누구나 내야 해요. 첫 함수는 `else (3_000 + wrapping)`으로 읽혀서 회원의 포장비가 사라져요.
>
> ```kotlin title="Branches.kt" snippet="_examples/core/src/commonMain/kotlin/core/basics/Branches.kt#else-takes-the-rest"
> fun deliveryWrong(isMember: Boolean, wrapping: Int): Int = if (isMember) 0 else 3_000 + wrapping
>
> fun delivery(isMember: Boolean, wrapping: Int): Int = (if (isMember) 0 else 3_000) + wrapping
> ```
>
> `if` 식을 더 큰 계산에 끼워 넣을 때는 괄호로 감싸거나, `val fee = if …`로 이름을 먼저 붙여요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 갈래의 순서를 속도 때문에 바꿀 일은 거의 없어요. 갈래의 조건에서 데이터베이스를 부르는 것처럼 비싼 일을 하고 있다면 먼저 `val`로 계산해 둬요.
- **안전성**: 권한을 나누는 `when`에서 `else -> 허용`은 위험해요. 모르는 역할은 **거절**하는 쪽을 기본으로 해요.
- **유지보수**: 갈래 하나가 열 줄을 넘으면 함수로 빼요. `when`은 한눈에 들어오는 표일 때 가장 빛나요.

## 11. 확인 문제

1. `season(2)`, `season(8)`, `season(0)`의 결과는 무엇일까요?
2. 아래에서 `label`의 타입과, `score`가 70일 때의 값은 무엇일까요?

   ```kotlin fragment
   val label = if (score >= 60) { println("통과"); "합격" } else "불합격"
   ```
3. `payWith`에서 두 번째 갈래 `is Card -> …`를 맨 위로 옮기면 무슨 일이 생길까요?

> [!example]- 🧩 정답과 해설
> 1. `겨울`, `여름`, `없는 달: 0`이에요. 2는 첫 갈래의 `12, 1, 2`에, 8은 `in 6..8`에 맞아요. 0은 어디에도 맞지 않아 `else`로 가요.
> 2. 두 갈래가 모두 문자열이라 타입은 `String`이에요. 70이면 먼저 `통과`를 출력하고, 블록의 마지막 식인 `"합격"`이 값이 돼요.
> 3. 승인된 카드도 거절됐다고 나와요. 가드 없는 `is Card`가 카드를 전부 먼저 가져가서 아래의 가드 갈래에는 차례가 오지 않아요. 5절의 "좁은 조건을 위에"와 같은 문제예요.

## 12. 핵심 정리

`if`와 `when`은 값을 주는 식이라서 결과를 바로 `val`에 담거나 돌려줄 수 있어요. `when`은 위에서부터 처음 맞는 갈래만 실행하므로 좁은 조건을 위에 둬요. 같은 종류를 더 나누고 싶으면 갈래 뒤에 `if`로 가드 조건을 붙여요. `enum`과 `sealed`처럼 경우의 수가 닫힌 대상은 `else` 없이 적어서, 새 값이 생겼을 때 컴파일러가 빠진 자리를 알려 주게 해요. 셀 수 없는 대상이면 `else`에서 모르는 값을 드러내요.

## 이 개념이 쓰이는 코틀린 노트

- [[11-04_스마트_캐스트]] — 갈래 안에서 타입이 좁혀지는 규칙
- [[13-08_sealed_클래스와_닫힌_계층]] — 완전성 검사를 제대로 쓰는 설계
- [[20-03_대수적_데이터_타입]] — `when`과 닫힌 타입으로 도메인 표현하기
