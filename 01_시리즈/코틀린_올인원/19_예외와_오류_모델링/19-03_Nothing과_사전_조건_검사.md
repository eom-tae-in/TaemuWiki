---
id: "19-03"
title: Nothing과 사전 조건 검사
part: "[[19-00_예외와_오류_모델링_지도]]"
type: concept
level: 2
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[19-01_예외_처리_기초]]"
  - "[[10-02_타입_계층(Any,_Unit,_Nothing)]]"
related:
  - "[[11-04_스마트_캐스트]]"
  - "[[22-05_계약(contracts)]]"
aliases: [사전 조건, require, check, error 함수]
examples:
  - _examples/core/src/commonMain/kotlin/core/failures/Preconditions.kt
sources:
  - kotlin-docs:exceptions
  - kotlin-api:kotlin.require
checked_kotlin: "2.4.21"
checked_on: 2026-12-23
status: review
tags: [kotlin/errors]
---

# 19-03. Nothing과 사전 조건 검사 — 잘못된 값은 문 앞에서

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[19-02_검사_예외가_없는_이유|컴파일러가 예외를 강요하지 않는다]]는 것을 봤어요. 그러니 어디서 던질지 우리가 정해야 해요.
> **이 노트**는 함수의 첫 줄에서 "이 값으로는 일할 수 없어요"를 말하는 도구들이에요.
> **다음**은 연 것을 꼭 닫는 [[19-04_자원_관리와_use|자원 관리]]예요.
>
> 이 노트의 목표
> 1. `require`, `check`, `error`를 구별해 쓸 수 있어요.
> 2. 검사한 뒤에 타입이 좁혀지는 까닭을 말할 수 있어요.
> 3. `Nothing`을 돌려주는 함수를 만들어 `?:`와 함께 쓸 수 있어요.
>
> 읽는 시간 약 18분 · 회독 레벨 2

## 1. 왜 필요할까

지갑에서 -500원을 쓰면 어떻게 될까요? 검사가 없으면 `balance -= -500`이 되어 돈이 **늘어요.** 오류는 한참 뒤에, 전혀 다른 곳에서 "잔액이 안 맞아요"로 나타나요. 잘못된 값은 들어온 **그 자리에서** 막아야 까닭을 찾을 수 있어요.

## 2. 직관

놀이기구 입구를 떠올려요.

- **`require`**: "키가 120cm 이상이어야 해요." **손님**을 봐요. 못 타면 손님 쪽 문제예요.
- **`check`**: "지금 기구가 멈춰 있나?" **우리 기구**의 상태를 봐요. 안 맞으면 아직 때가 아니에요.
- **`error`**: "이 문으로 들어올 수는 없는데?" 있을 수 없는 일이 일어났을 때 바로 멈춰요.

## 3. 정확한 정의

| 함수 | 보는 것 | 거짓이면 던지는 것 |
|---|---|---|
| `require(조건) { 메시지 }` | 받은 인자 | `IllegalArgumentException` |
| `check(조건) { 메시지 }` | 객체의 상태, 호출할 때인지 | `IllegalStateException` |
| `requireNotNull(값)`, `checkNotNull(값)` | `null`인지. 아니면 그 값을 돌려줘요 | 위와 같은 짝 |
| `error(메시지)` | 조건 없이 바로 | `IllegalStateException` |
| `TODO(까닭)` | 아직 안 만든 자리 | `NotImplementedError` |

`error`와 `TODO`의 반환 타입은 **`Nothing`**, 곧 "돌아오지 않는다"예요.

> [!quote] 📜 명세 — [공식 문서 · 사전 조건 함수](https://kotlinlang.org/docs/exceptions.html#throw-exceptions-with-precondition-functions)
> `require()`는 사용자 입력이 올바른지, `check()`는 객체나 변수의 상태가 올바른지 확인해요. `error()`는 있어서는 안 되는 상태나 조건을 알려요. 조건이 맞지 않으면 프로그램의 흐름을 이어 갈 수 없을 때 알맞아요.

> [!tip] 🧩 비유가 깨지는 지점
> 입구 직원은 손님을 돌려보내고 다음 손님을 받지만, `require`는 예외를 던져요. 잡는 곳이 없으면 프로그램이 끝나요. 흔히 일어나는 거절이라면 예외가 아니라 [[19-06_오류_모델링_선택_기준|값으로 답하는]] 편이 나아요.

## 4. 가장 작은 예제

```kotlin title="Preconditions.kt" snippet="_examples/core/src/commonMain/kotlin/core/failures/Preconditions.kt#smallest"
class Wallet(initial: Int) {
    var balance: Int = initial
        private set
    private var locked = false

    init {
        require(initial >= 0) { "처음 금액은 0 이상이어야 해요: $initial" }
    }

    fun lock() {
        locked = true
    }

    fun spend(amount: Int) {
        require(amount > 0) { "쓸 금액은 0보다 커야 해요: $amount" }
        check(!locked) { "잠긴 지갑이에요" }
        check(amount <= balance) { "잔액이 모자라요: $balance < $amount" }
        balance -= amount
    }
}
```

| 부르기 | 결과 |
|---|---|
| `Wallet(-1)` | `IllegalArgumentException: 처음 금액은 0 이상이어야 해요: -1` |
| `spend(0)` | `IllegalArgumentException`. 인자가 잘못됐어요 |
| `spend(2_000)` (잔액 1000) | `IllegalStateException`. 금액은 멀쩡한데 지갑의 **상태**가 안 돼요 |

`init`의 `require` 덕분에 "금액이 음수인 지갑"은 세상에 있을 수 없어요.

## 5. 실행 과정 따라가기

`spend(2_000)`을 따라가요.

1. `require(amount > 0)`은 통과해요.
2. `check(!locked)`도 통과해요.
3. `check(amount <= balance)`가 거짓이에요. 그제야 중괄호 안의 메시지를 만들고, 예외를 던져요.
4. `balance -= amount`는 실행되지 않아요. 지갑은 그대로예요.

검사를 **고치기 전에** 다 하는 것이 요령이에요. 반쯤 고친 상태가 남지 않아요.

메시지는 실패했을 때만 만들어요. 확인해 볼 수 있어요.

```kotlin title="Preconditions.kt" snippet="_examples/core/src/commonMain/kotlin/core/failures/Preconditions.kt#lazy-message"
fun checkAll(numbers: List<Int>, log: MutableList<String>) {
    require(numbers.isNotEmpty()) {
        log += "메시지 만들기"
        "비었어요"
    }
}
```

통과하면 `log`가 비어 있어요. 그래서 메시지에 긴 문자열을 넣어도 평소에는 비용이 없어요.

## 6. 내부에서는

`require`는 [[17-02_inline_함수|`inline`]] 함수예요. 부른 자리에 `if (!조건) throw …`로 펼쳐져요.

검사한 뒤에는 타입까지 좁혀져요.

```kotlin title="Preconditions.kt" snippet="_examples/core/src/commonMain/kotlin/core/failures/Preconditions.kt#smart-cast"
fun shout(text: String?): String {
    require(text != null) { "글이 필요해요" }
    return text.uppercase()
}

fun firstWord(text: String?): String {
    val sure = requireNotNull(text) { "글이 필요해요" }
    return sure.substringBefore(' ')
}
```

`require(text != null)`이 정상으로 끝났다면 `text`는 `null`이 아니에요. 컴파일러가 이것을 아는 까닭은 `require`에 **계약**이 적혀 있어서예요. 보통 함수로 똑같이 만들면 [[11-04_스마트_캐스트|스마트 캐스트]]가 안 돼요. 자세한 것은 [[22-05_계약(contracts)|22-05]]에서 봐요.

## 7. 다른 개념과의 관계

**`Nothing`을 돌려주는 함수**를 직접 만들 수 있어요.

```kotlin title="Preconditions.kt" snippet="_examples/core/src/commonMain/kotlin/core/failures/Preconditions.kt#nothing"
fun fail(message: String): Nothing = throw IllegalArgumentException(message)

fun nameLength(name: String?): Int {
    val sure = name ?: fail("이름이 필요해요")
    return sure.length
}
```

`fail(…)`은 돌아오지 않으니, `?:` 뒤에 두면 `sure`의 타입이 `String`이 돼요. 반환 타입을 `Unit`으로 적으면 컴파일러가 "돌아올 수도 있다"고 보아 `sure`를 쓸 수 없어요.

`when`에서 있을 수 없는 갈래에는 `error`가 어울려요.

```kotlin title="Preconditions.kt" snippet="_examples/core/src/commonMain/kotlin/core/failures/Preconditions.kt#error-in-when"
fun shippingFee(zone: String): Int = when (zone) {
    "서울" -> 3_000
    "제주" -> 6_000
    else -> error("모르는 지역이에요: $zone")
}
```

지역이 정해져 있다면 문자열 대신 [[13-07_enum_class|enum]]으로 받는 편이 더 나아요. 그러면 `else`가 필요 없어요.

## 8. 실전 판단 기준과 대안

차례로 물어요.

1. **타입으로 막을 수 있나요?** `String?` 대신 `String`, 글자 대신 `enum`. 가장 좋아요.
2. **부른 사람의 실수인가요?** `require`.
3. **부른 때가 잘못됐나요?** `check`.
4. **흔히 일어나고, 부른 쪽이 처리할 일인가요?** 예외 말고 `null`이나 sealed 결과. "잔액 부족"은 가게에서 날마다 일어나요. 화면에 보여 줄 일이라면 값으로 돌려줘요.

아직 못 만든 함수에는 `TODO()`를 둬요. 어떤 반환 타입이든 컴파일되고, 부르면 바로 알 수 있어요.

```kotlin title="Preconditions.kt" snippet="_examples/core/src/commonMain/kotlin/core/failures/Preconditions.kt#todo"
fun refund(orderId: Int): Int = TODO("주문 $orderId 환불은 아직이에요")
```

## 9. 흔한 오해와 실패 사례

**오해 1 — "`require`와 `check`는 이름만 다르다."** 예외의 종류가 달라요. 받는 쪽은 "내가 준 값이 틀렸나, 때가 틀렸나"를 구별할 수 있어요.

**오해 2 — "`assert`도 같다."** JVM의 `assert`는 실행할 때 `-ea` 옵션을 켜야만 검사해요. 켜지 않으면 `assert(false)`도 그냥 지나가요. 지켜야 하는 조건에는 쓰지 않아요.

> [!warning] ⚠️ 함정
> **메시지 없는 `require(조건)`은 단서가 없어요.** 로그에 `Failed requirement.`만 남아요. 받은 값을 메시지에 넣어요. 다만 비밀번호나 카드 번호는 빼요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 조건은 부를 때마다 계산해요. 큰 목록을 통째로 훑는 조건은 자주 부르는 함수에 넣지 않아요.
- **안전성**: 사용자가 보낸 값은 바깥 경계에서 먼저 확인해요. `require`는 우리 코드끼리의 약속을 지키는 마지막 문이에요.
- **유지보수**: 검사는 함수의 맨 위에 모아요. 읽는 사람에게는 사용 설명서가 돼요.

## 11. 확인 문제

1. 닫힌 파일에 쓰려고 했어요. `require`와 `check` 중 무엇일까요?
2. `fun half(n: Int): Int`에 짝수만 받고 싶어요. 첫 줄을 써 보세요.
3. `val id = params["id"] ?: error("id가 없어요")`에서 `id`의 타입은요? (`params`는 `Map<String, String>`)

> [!example]- 🧩 정답과 해설
> 1. `check`예요. 쓰려는 값이 아니라 파일의 상태가 문제예요.
> 2. `require(n % 2 == 0) { "짝수여야 해요: $n" }`이에요.
> 3. `String`이에요. `error`의 타입이 `Nothing`이라 `null`인 경우가 사라져요.

## 12. 핵심 정리

잘못된 값은 들어온 자리에서 막아요. 인자가 틀리면 `require`, 상태가 틀리면 `check`, 있을 수 없는 자리면 `error`, 아직 못 만든 자리면 `TODO`예요. 메시지에는 받은 값을 넣고, 고치기 전에 검사를 끝내요. 검사가 끝나면 컴파일러가 타입을 좁혀 줘요. `Nothing`은 돌아오지 않는다는 표시라서 `?:` 뒤에 둘 수 있어요. 타입으로 막을 수 있으면 그것이 먼저예요.

## 이 개념이 쓰이는 코틀린 노트

- [[19-06_오류_모델링_선택_기준]] — 예외와 값 사이에서 고르기
- [[22-05_계약(contracts)]] — `require`가 타입을 좁히는 원리
