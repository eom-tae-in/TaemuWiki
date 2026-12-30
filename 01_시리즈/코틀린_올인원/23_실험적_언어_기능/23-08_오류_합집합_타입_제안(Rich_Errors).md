---
id: "23-08"
title: 오류 합집합 타입 제안 (Rich Errors)
part: "[[23-00_실험적_언어_기능_지도]]"
type: concept
level: 3
scope: language
platforms: [common]
stability: preview
prereq:
  - "[[19-06_오류_모델링_선택_기준]]"
  - "[[13-08_sealed_클래스와_닫힌_계층]]"
related:
  - "[[19-02_검사_예외가_없는_이유]]"
  - "[[19-05_Result와_runCatching]]"
  - "[[23-05_미사용_반환값_검사기]]"
  - "[[07-04_코틀린이_진화하는_방식]]"
aliases: [Rich Errors, 오류 합집합 타입, error union types, 리치 에러, error object, 오류 타입 제안]
examples:
  - _examples/previews/src/main/kotlin/preview/ErrorsToday.kt
sources:
  - keep:rich-errors
  - keep:rich-errors-design
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/previews]
---

# 23-08. 오류 합집합 타입 제안 (Rich Errors) — 실패를 반환 타입 옆에

> **한 줄 요약**: `fun load(): User | NotFound`처럼 **성공 타입 옆에 실패를 나란히** 적자는 제안이에요. 2.5.0에서는 아직 쓸 수 없고, 이 노트는 무엇을 왜 바꾸려는지만 읽어요.

![[23-08_signature.svg]]

- 지금 쓸 수 있는 문법이 **아니에요.** 여기 나온 `|`는 컴파일되지 않아요.
- 되돌릴 수 있는 실패를 겨눠요. 예외를 없애려는 것이 아니에요.
- 토론 중이라 이름과 기호가 바뀔 수 있어요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[19-06_오류_모델링_선택_기준|오류 모델링 선택 기준]]은 `null`, sealed, `Result`, 예외 가운데 고르는 법을 다뤘어요.
> **이 노트**는 다섯째 선택지가 될지도 모르는 제안을 읽어요.
> **다음**은 나머지 실험 기능을 모아 보는 [[23-09_그_밖의_실험_기능|그 밖의 실험 기능]]이에요.
>
> 이 노트의 목표
> 1. 지금 네 가지 방법의 아쉬운 점을 하나씩 말할 수 있어요.
> 2. 제안서의 코드를 읽고 무슨 뜻인지 풀어 말할 수 있어요.
> 3. 지금 코드를 어떻게 써 두면 나중에 옮기기 쉬운지 알 수 있어요.
>
> 읽는 시간 약 15분 · 회독 레벨 3

## 1. 왜 필요할까

![[23-08_four.svg]]

`null`의 아쉬움부터 봐요.

**코드: 카드 주인이 없다고 해요. 왜일까요?**

```kotlin title="ErrorsToday.kt" snippet="_examples/previews/src/main/kotlin/preview/ErrorsToday.kt#null"
class Card(val owner: String)

fun findUser(id: Int): User? = if (id > 0) User("손님$id") else null

fun findCard(user: User): Card? = if (user.name.endsWith("1")) Card(user.name) else null

fun cardOwner(id: Int): String = findUser(id)?.let(::findCard)?.owner ?: "왜 없는지 몰라요"
```

회원이 없는 0번도, 카드가 없는 2번도 결과가 똑같아요. `?.`를 이어 부르는 사이에 **어디에서** 끊겼는지 사라졌어요.

`null`이 정말 값인 때도 있어요.

**코드: 빈 목록과 첫 값이 `null`인 목록을 못 가려요.**

```kotlin title="ErrorsToday.kt" snippet="_examples/previews/src/main/kotlin/preview/ErrorsToday.kt#first"
fun firstOf(items: List<String?>): String = when (items.firstOrNull()) {
    null -> "비었거나, 첫 값이 null"
    else -> "값이 있어요"
}
```

## 2. 직관

택배 조회 화면을 떠올려요. 물건이 오면 물건이 보이고, 못 오면 "주소 없음"이나 "부재중"이라는 **쪽지**가 보여요. 물건을 "성공 상자"에 다시 담아서 주지는 않아요.

제안은 이 모양을 닮았어요. 성공하면 `User` 그대로, 실패하면 이름이 적힌 쪽지예요. 받는 사람은 둘 가운데 무엇인지 보고 움직여요.

> [!tip] 🧩 비유가 깨지는 지점
> 쪽지에는 아무 말이나 쓸 수 있어요. 제안에서는 **쪽지로 쓰겠다고 미리 정한 타입**만 `|` 옆에 올 수 있어요. 아무 타입이나 섞는 문법이 아니에요.

## 3. 정확한 정의

**오류 합집합 타입**(error union type)은 "보통 타입 하나, 그리고 오류 타입 여럿"을 `|`로 이은 타입이에요. 오류 타입은 `error`라는 새 표시로 만들어요.

**코드: 제안서의 문법이에요. 지금은 컴파일되지 않아요.**

```kotlin fragment
error object NotFound
error class Offline(val code: Int)
fun load(id: Int): User | NotFound | Offline
```

| 규칙 | 까닭 |
|---|---|
| 보통 타입은 하나, 맨 왼쪽에만 | 성공이 무엇인지 헷갈리지 않게 |
| 오류 타입은 상속도, 타입 매개변수도 없어요 | 서로 겹치지 않아야 갈래를 나눌 수 있어요 |
| 오류 타입은 `Any`의 하위 타입이에요 | 이미 있는 타입 체계에 얹어요 |

> [!warning] 🧪 실험적 · Kotlin 2.5.0 — [KEEP · Rich Errors](https://github.com/Kotlin/KEEP/blob/main/proposals/KEEP-0462-rich-errors.md)
> 정확히는 실험 기능도 아니에요. 제안서의 상태는 "공개 토론"이에요. 2.5.0에 위의 코드를 넣으면 `the feature "rich errors" is unsupported`라는 오류가 나고, 켜는 공개 옵션도 없어요.

![[23-08_road.svg]]

## 4. 가장 작은 예제

오늘의 코틀린으로 같은 일을 하면 이래요.

**코드: 성공과 실패를 모두 sealed로 감쌌어요.**

```kotlin title="ErrorsToday.kt" snippet="_examples/previews/src/main/kotlin/preview/ErrorsToday.kt#sealed"
class User(val name: String)

sealed interface LoadResult {
    class Loaded(val user: User) : LoadResult
    data object NotFound : LoadResult
    class Offline(val code: Int) : LoadResult
}

fun load(id: Int): LoadResult = when {
    id < 0 -> LoadResult.Offline(503)
    id == 0 -> LoadResult.NotFound
    else -> LoadResult.Loaded(User("손님$id"))
}

fun greet(id: Int): String = when (val result = load(id)) {
    is LoadResult.Loaded -> "안녕, ${result.user.name}"
    LoadResult.NotFound -> "없는 손님"
    is LoadResult.Offline -> "연결 실패 ${result.code}"
}
```

제안대로라면 `Loaded`라는 껍데기가 사라져요.

**코드: 제안서의 문법으로 옮긴 `when`이에요.**

```kotlin fragment
when (val user = load(id)) { is User -> "안녕, ${user.name}"
    is NotFound -> "없는 손님"
    is Offline -> "연결 실패 ${user.code}" }
```

갈래를 빠뜨리면 컴파일되지 않는 것은 두 쪽이 같아요. 성공한 값을 꺼내는 `result.user` 한 단계가 없어졌어요.

## 5. 실행 과정 따라가기

이어 부르기에는 `|.`라는 새 기호를 제안해요. `?.`가 `null`에서 멈추듯, `|.`는 오류에서 멈춰요.

**코드: 두 함수가 저마다 다른 실패를 적었어요.**

```kotlin fragment
fun findUser(id: Int): User | NoUser
fun User.card(): Card | NoCard
val card = findUser(2)|.card()
```

`findUser(2)|.card()`는 두 갈래로 나뉘어요.

![[23-08_chain.svg]]

그래서 `card`의 타입은 `Card | NoUser | NoCard`예요.

1절의 코드와 달리 **어디에서 끊겼는지**가 타입에 남아 있어요. 두 함수가 같은 이름의 오류를 돌려주면 다시 헷갈려지니, 그런 곳에는 경고를 주자고 제안해요.

## 6. 내부에서는

오류는 예외처럼 **던져지지 않아요.** `return`으로 돌아오는 보통 값이에요. 그래서 스택을 거슬러 올라가지 않고, 부른 쪽이 바로 받아요.

어디까지 구현됐는지는 이렇게 확인했어요.

> [!note]- ⚙️ 구현 세부 · Kotlin 2.5.0 — [KEEP · Rich Errors](https://github.com/Kotlin/KEEP/blob/main/proposals/KEEP-0462-rich-errors.md)
> 2.5.0 컴파일러는 `error object`라는 글자를 알아보기는 해요. 문법 오류가 아니라 "지원하지 않는 기능"이라고 답하니까요. 필요한 표준 라이브러리 타입은 2.5.0에 들어 있지 않아서, 억지로 켜서 써 볼 만한 상태가 아니에요. `kotlinc -X`의 옵션 목록에도 없어요.

## 7. 다른 개념과의 관계

- **[[19-02_검사_예외가_없는_이유|검사 예외]]**: 자바의 `throws`를 되살리는 것이 아니라고 제안서가 못 박았어요. 오류는 값이라서 람다를 지나갈 때도 타입으로 따라와요.
- **[[19-05_Result와_runCatching|`Result`]]**: `Result<User>`에는 무슨 실패인지가 없어요. 제안은 그것을 타입에 적어요.
- **[[23-05_미사용_반환값_검사기|미사용 반환값 검사기]]**: 실패를 값으로 돌려주면 **버리기 쉬워져요.** 그래서 버린 결과를 잡는 검사기와 짝을 이루도록 설계했어요.

## 8. 실전 판단 기준과 대안

지금 할 일은 새 문법을 기다리는 것이 아니에요.

| 지금의 상황 | 할 일 |
|---|---|
| 실패의 까닭이 하나예요 | `T?`를 돌려줘요 |
| 까닭마다 다르게 다뤄요 | sealed 결과. 실패 이름을 **뜻 있게** 지어요 |
| 부른 쪽이 할 일이 없어요 | 예외를 던져요 |
| 여러 단계를 이어요 | 단계마다 `when`이나 일찍 `return`. 까닭이 사라지지 않게 해요 |

sealed의 실패 갈래에 `NotFound`, `Offline`처럼 뜻이 분명한 이름을 지어 두면, 나중에 무엇이 들어오든 옮기기 쉬워요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "코틀린에 유니언 타입이 생긴다."** 아니에요. `Int | String`처럼 아무 타입이나 잇는 것은 제안의 목표가 아니라고 적혀 있어요. 오류 타입만 이을 수 있어요.

**오해 2 — "예외가 없어진다."** 코드의 실수나 메모리 부족처럼 되돌릴 수 없는 것은 계속 예외예요.

> [!warning] ⚠️ 함정: 검색해서 나온 코드를 그대로 믿지 않아요
> 발표 영상이나 글마다 기호가 달라요. `|`와 `|.`도 토론을 거치며 바뀔 수 있어요. 날짜를 보고, 지금의 제안서와 비교해요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 정해진 것이 없어요. 기능이 나오기 전에는 말할 수 있는 숫자가 없어요.
- **안전성**: 흉내를 내려고 `Any`를 돌려주고 `is`로 나누지 않아요. 갈래를 다 적었는지 컴파일러가 봐 주지 않아요.
- **유지보수**: 이 제안을 기다리느라 지금의 설계를 미루지 않아요. 들어오지 않을 수도 있어요.

## 11. 확인 문제

1. `fun parse(text: String): Int | String`은 제안에서 허락될까요?
2. `?.`와 `|.`는 무엇이 닮고 무엇이 달라요?
3. 왜 "버린 반환값 검사"가 이 제안에 중요할까요?

> [!example]- 🧩 정답과 해설
> 1. 안 돼요. `String`은 오류 타입이 아니에요. `error class BadNumber(val text: String)`을 만들어 `Int | BadNumber`로 적어요.
> 2. 멈춰야 할 값을 만나면 뒤를 부르지 않는 점이 닮았어요. `?.`는 까닭 없는 `null`을 남기고, `|.`는 어떤 오류인지를 남겨요.
> 3. 예외는 무시하면 프로그램이 멈춰서라도 알려 줘요. 값으로 돌려준 실패는 받지 않으면 아무도 몰라요.

## 12. 핵심 정리

Rich Errors는 성공 타입 옆에 오류 타입을 `|`로 적어, 실패를 반환 타입에 드러내자는 제안이에요. `null`은 까닭을 잃고 sealed는 적을 것이 많다는 아쉬움에서 나왔어요. 2.5.0에는 없고 공개 토론 중이에요. 지금은 [[19-06_오류_모델링_선택_기준|선택 기준]]대로 `T?`, sealed, 예외를 골라 쓰고, 실패의 이름을 뜻 있게 지어 두면 돼요.

## 이 개념이 쓰이는 코틀린 노트

- [[19-06_오류_모델링_선택_기준]] — 지금 고를 수 있는 방법
- [[19-02_검사_예외가_없는_이유]] — 자바의 길과 다른 까닭
