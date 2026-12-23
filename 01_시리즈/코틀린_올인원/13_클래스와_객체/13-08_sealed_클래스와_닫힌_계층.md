---
id: "13-08"
title: sealed 클래스와 닫힌 계층
part: "[[13-00_클래스와_객체_지도]]"
type: concept
level: 2
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[13-04_상속과_오버라이드]]"
  - "[[13-07_enum_class]]"
  - "[[09-06_if와_when]]"
related:
  - "[[13-06_data_class]]"
  - "[[13-05_인터페이스와_기본_구현]]"
  - "[[11-04_스마트_캐스트]]"
aliases: [sealed, sealed class, sealed interface, 닫힌 계층, 봉인된 클래스, 완전한 when, when 완전성]
examples:
  - _examples/core/src/commonMain/kotlin/core/classes/SealedHierarchies.kt
  - _examples/core/src/compileErrors/kotlin/core/classes/SealedRules.kt
viz: [core-sealed-when]
sources:
  - kotlin-docs:sealed-classes
checked_kotlin: "2.4.21"
checked_on: 2026-12-23
status: review
tags: [kotlin/classes]
---

# 13-08. sealed 클래스와 닫힌 계층 — 종류는 여기까지

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[13-07_enum_class|enum class]]로 값의 목록을 닫았어요.
> **이 노트**는 **종류**의 목록을 닫는 `sealed`예요. 종류마다 다른 자료를 담으면서도, `when`이 빠진 곳을 찾아 줘요.
> **다음**은 하나뿐인 객체를 만드는 [[13-09_object와_companion_object|object와 companion object]]예요.
>
> 이 노트의 목표
> 1. 종류마다 담는 것이 다른 자료를 sealed로 나타낼 수 있어요.
> 2. 컴파일러가 왜 `else` 없는 `when`을 허락하는지 설명할 수 있어요.
> 3. 있을 수 없는 상태를 아예 만들 수 없게 설계할 수 있어요.
>
> 읽는 시간 약 25분 · 회독 레벨 2

## 1. 왜 필요할까

화면 상태를 이렇게 담았어요. `loading: Boolean`, `items: List<String>?`, `error: String?`. 세 칸을 자유롭게 채울 수 있으니 "불러오는 중이면서 오류도 있고 목록도 있는" 상태를 만들 수 있어요. 그런 화면은 세상에 없는데, 코드는 그 경우를 어떻게 할지 매번 고민해야 해요. 필요한 것은 "불러오는 중, **또는** 목록, **또는** 오류"라는 말이에요.

## 2. 직관

- 보통 인터페이스는 **열린 모임**이에요. 누구든, 언제든 가입할 수 있어요. 그래서 "회원 전원"이라는 말을 할 수 없어요.
- `sealed`는 **창립 회원만 있는 모임**이에요. 명단이 문에 붙어 있어요. 그래서 "한 사람도 빠짐없이 불렀나?"를 확인할 수 있어요.

## 3. 정확한 정의

**`sealed`** 를 붙인 클래스나 인터페이스는 **직접** 이어받는 타입이 컴파일할 때 모두 알려져 있어요.

| | 규칙 |
|---|---|
| 직접 하위 타입의 자리 | 같은 **모듈**, 같은 **패키지**. 파일은 달라도 돼요 |
| `sealed class`의 생성자 | `protected`(기본) 또는 `private` |
| 직접 객체 만들기 | 안 돼요. 추상이에요 |
| 하위 타입이 될 수 없는 것 | 지역 클래스, 이름 없는 객체 |

`when`이 직접 하위 타입을 빠짐없이 맡으면 **완전(exhaustive)** 하다고 하고, `else`가 필요 없어요.

> [!quote] 📜 명세 — [공식 문서 · sealed 클래스와 인터페이스](https://kotlinlang.org/docs/sealed-classes.html)
> sealed 클래스의 모든 직접 하위 클래스는 컴파일할 때 알려져 있고, 정의한 모듈과 패키지 밖에서는 더할 수 없어요. 이 제한은 **간접** 하위에는 적용되지 않아요. 직접 하위가 `sealed`가 아니라면 자기 변경자가 허락하는 대로 이어받을 수 있어요. 멀티플랫폼 프로젝트에서는 직접 하위 클래스가 같은 소스셋에 있어야 해요.

> [!tip] 🧩 비유가 깨지는 지점
> 모임의 회원은 한 사람씩이에요. sealed의 종류는 회원이 아니라 **회원의 유형**이에요. `Payment.Card`라는 유형 하나에 카드 결제 객체는 수천 개일 수 있어요. 이것이 enum과의 가장 큰 차이예요.

## 4. 가장 작은 예제

```kotlin title="SealedHierarchies.kt" snippet="_examples/core/src/commonMain/kotlin/core/classes/SealedHierarchies.kt#sealed"
sealed interface Payment {
    data class Card(val number: String, val months: Int) : Payment
    data class Transfer(val bank: String) : Payment
    data object Cash : Payment
}
```

```kotlin title="SealedHierarchies.kt" snippet="_examples/core/src/commonMain/kotlin/core/classes/SealedHierarchies.kt#exhaustive"
fun receipt(payment: Payment): String = when (payment) {
    is Payment.Card -> "카드 ${payment.number.takeLast(4)}, ${payment.months}개월"
    is Payment.Transfer -> "${payment.bank} 이체"
    Payment.Cash -> "현금"
}
```

카드는 번호와 개월 수를, 이체는 은행을 담아요. `is Payment.Card`로 확인하면 [[11-04_스마트_캐스트|스마트 캐스트]] 덕분에 `payment.number`를 바로 꺼내요.

## 5. 실행 과정 따라가기

> [!viz] V40 · sealed 계층과 when 완전성
> 🌐 [웹에서 단계·일시정지·속도를 조절하며 보기](https://eom-tae-in.github.io/TaemuWiki/kotlin/viz/core-sealed-when/)
> **학습 목표**: sealed로 닫은 계층에서는 컴파일러가 직계 서브타입을 모두 알고 있어서 when이 빠짐없는지 검사할 수 있고, 종류를 더하면 고쳐야 할 곳이 컴파일 오류로 드러난다는 것을 설명할 수 있어요.
>
> > [!note]- 단계별 설명 (시나리오 1개 · 5단계)
> > **닫힌 계층과 빠짐없는 when**
> > 1. sealed interface Payment의 직계 종류는 셋이에요. 다른 모듈이나 다른 패키지에서 더할 수 없으니, 컴파일러는 이것이 전부라는 것을 알아요. (SealedHierarchies.kt 5행)
> > 2. when의 첫 가지가 Card를 맡아요. 남은 종류는 Transfer와 Cash예요. (SealedHierarchies.kt 14행)
> > 3. 둘째 가지가 Transfer를 맡아요. 하나 남았어요. (SealedHierarchies.kt 15행)
> > 4. 셋째 가지까지 있으면 빠진 종류가 없어요. else 없이도 when이 완전해요. (SealedHierarchies.kt 16행)
> >     - 🔮 세 가지를 다 적었어요. else도 적어야 할까요? → **아니요. 더 올 수 있는 종류가 없어요**. 계층이 닫혀 있으니 컴파일러가 세어 보고 빠짐없다고 판단해요. else를 적으면 오히려 이 검사를 잃어요.
> > 5. 다른 예에서 Point를 새로 더했어요. when은 그대로라 Point를 맡은 가지가 없어요. 실제 오류: NO_ELSE_IN_WHEN — 'when' expression must be exhaustive. Add the 'is Point' branch or an 'else' branch. (SealedHierarchies.kt 8·11행)
> >     - 🔮 종류를 하나 더하고 when을 고치지 않으면 어떻게 될까요? → **컴파일되지 않아요**. 빠진 가지가 있는 when 식은 컴파일되지 않아요. 고칠 곳을 실행 전에 모두 찾을 수 있어요.
> >
> > 화살표는 "이 종류는 Payment이다"라는 뜻이에요. 오류 문구는 SealedRules.kt를 Kotlin 2.4.21로 컴파일해 얻은 실제 메시지예요.

**① 종류를 더하면 고칠 곳이 드러나요.**

```kotlin title="SealedRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/classes/SealedRules.kt#sealed-rules"
sealed interface Payment {
    data class Card(val number: String) : Payment
    data object Cash : Payment
    data class Point(val amount: Int) : Payment
}

fun receipt(payment: Payment): String = when (payment) { // ❌ 컴파일 오류(NO_ELSE_IN_WHEN)
    is Payment.Card -> "카드"
    Payment.Cash -> "현금"
}

fun local() {
    class Coupon : Payment // ❌ 컴파일 오류(SEALED_SUPERTYPE_IN_LOCAL_CLASS)
}
```

`Point`를 더했더니 `'when' expression must be exhaustive. Add the 'is Point' branch or an 'else' branch.`가 나왔어요. 이 결제를 다루는 `when`이 스무 곳이라면 스무 곳을 모두 짚어 줘요. 함수 안에서 몰래 종류를 더하려는 시도도 `Local class cannot extend a sealed interface.`로 막혀요.

**② 조건을 덧붙일 수 있어요.**

```kotlin title="SealedHierarchies.kt" snippet="_examples/core/src/commonMain/kotlin/core/classes/SealedHierarchies.kt#guard"
fun fee(payment: Payment): Int = when (payment) {
    is Payment.Card if payment.months > 1 -> 500 * payment.months
    is Payment.Card -> 0
    is Payment.Transfer -> 100
    Payment.Cash -> 0
}
```

`if`가 붙은 가지는 "맡을 수도, 아닐 수도 있는" 가지예요. 그래서 완전한지 셀 때 치지 않아요. 바로 아래의 `is Payment.Card -> 0`을 지우면 컴파일되지 않아요.

**③ 있을 수 없는 상태를 없애요.**

```kotlin title="SealedHierarchies.kt" snippet="_examples/core/src/commonMain/kotlin/core/classes/SealedHierarchies.kt#impossible-states"
class LooseScreenState(val loading: Boolean, val items: List<String>?, val error: String?)

sealed interface ScreenState {
    data object Loading : ScreenState
    data class Loaded(val items: List<String>) : ScreenState
    data class Failed(val message: String) : ScreenState
}

fun render(state: ScreenState): String = when (state) {
    ScreenState.Loading -> "불러오는 중"
    is ScreenState.Loaded -> if (state.items.isEmpty()) "비어 있어요" else state.items.joinToString()
    is ScreenState.Failed -> "실패: ${state.message}"
}
```

`LooseScreenState(true, listOf("라테"), "오류")`는 만들 수 있지만, `ScreenState`로는 그런 말을 **적을 방법이 없어요.** `Loaded`이면 목록이 꼭 있으니 `null` 검사도 사라졌어요.

## 6. 내부에서는

**컴파일러가 세어 볼 수 있는 이유는 명단이 닫혀 있기 때문이에요.** 보통 인터페이스라면 내일 다른 모듈이 구현을 하나 더 만들 수 있어요. 그래서 셋을 다 적어도 "넷째가 올 수 있다"며 `else`를 달라고 해요. sealed는 같은 모듈과 패키지에서만 더할 수 있으니, 함께 컴파일할 때 명단이 확정돼요.

**여러 층으로 묶을 수 있어요.**

```kotlin title="SealedHierarchies.kt" snippet="_examples/core/src/commonMain/kotlin/core/classes/SealedHierarchies.kt#two-levels"
sealed interface AppError {
    sealed interface Network : AppError
    data object Timeout : Network
    data class Server(val code: Int) : Network
    data class Invalid(val field: String) : AppError
}

fun canRetry(error: AppError): Boolean = when (error) {
    is AppError.Network -> true                              // 두 종류를 한꺼번에
    is AppError.Invalid -> false
}
```

`is AppError.Network` 한 줄이 그 아래의 `Timeout`과 `Server`를 모두 맡아요. `canRetry`는 묶어서, 다른 함수는 하나씩 나눠 다룰 수 있어요.

## 7. 다른 개념과의 관계

- **[[13-07_enum_class|enum class]]**: 종류마다 담는 것이 같고 객체도 하나씩이면 enum이에요. enum이 sealed 인터페이스를 구현할 수도 있어요.
- **[[19-06_오류_모델링_선택_기준|오류 모델링]]**: 실패를 예외 대신 sealed 결과로 돌려주는 방법이에요.
- **[[20-03_대수적_데이터_타입|대수적 데이터 타입]]**: "있을 수 없는 상태를 없애기"를 넓혀 가요.

## 8. 실전 판단 기준과 대안

| 물음 | 선택 |
|---|---|
| 종류가 정해져 있고, 담는 것이 저마다 다른가? | sealed |
| 종류가 정해져 있고, 담는 것이 같은가? | enum |
| 다른 모듈이 종류를 더해야 하나? | 보통 인터페이스 |
| 함께 쓰는 상태나 생성자가 있나? | `sealed class` |
| 그렇지 않다면 | `sealed interface`. 한 타입이 여러 계층에 낄 수 있어요 |

**종류를 더하기 쉬운가, 할 일을 더하기 쉬운가?** sealed와 `when`은 새 **할 일**(함수)을 더하기 쉽고, 종류를 더하면 `when`마다 고쳐야 해요. 인터페이스의 함수를 오버라이드하는 방식은 반대예요. 자주 늘어나는 쪽이 무엇인지 보고 골라요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "sealed는 상속을 막는다."** 막는 것은 `final`이에요. sealed는 **누가 이어받을 수 있는지**를 정해요.

**오해 2 — "sealed의 하위 타입은 안에 적어야 한다."** 밖에 적어도 돼요. 안에 적으면 `Payment.Card`처럼 어디 것인지 이름에 드러날 뿐이에요.

> [!warning] ⚠️ 함정
> **`else`를 적는 순간 보호가 사라져요.** `else -> "현금"`으로 마무리한 `when`은 `Point`를 더해도 조용히 컴파일되고, 포인트 결제가 영수증에 "현금"으로 찍혀요. sealed를 다루는 `when`에는 종류를 모두 적고, 같은 일을 하는 종류는 `A, B ->`처럼 한 가지로 묶어요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: `is` 검사는 위에서 아래로 하나씩 해요. 종류가 열 개 안팎이면 신경 쓸 것이 없어요.
- **안전성**: 라이브러리에서 공개한 sealed 타입에 종류를 더하면, 쓰는 쪽의 `when`이 깨져요. 이미 컴파일된 코드는 실행 중에 "맡을 가지가 없다"는 예외를 만날 수 있어요.
- **유지보수**: 종류가 서른 개가 되면 `when`도 서른 줄이에요. 6절처럼 층으로 묶거나, 나누는 기준이 맞는지 다시 봐요.

## 11. 확인 문제

1. `sealed interface Shape`의 하위 타입을 다른 패키지의 파일에 두면 어떻게 될까요?
2. `fee`의 첫 가지 `is Payment.Card if payment.months > 1`과 둘째 가지의 순서를 바꾸면 결과는 어떻게 될까요?
3. 로그인 결과 "성공(회원 이름), 비밀번호 틀림(남은 횟수), 잠김"을 sealed로 적어 보세요.

> [!example]- 🧩 정답과 해설
> 1. 컴파일되지 않아요. 직접 하위 타입은 같은 모듈, 같은 패키지에 있어야 해요.
> 2. 위에 있는 `is Payment.Card -> 0`이 카드를 모두 맡아 버려서 할부 수수료가 늘 0원이 돼요. 좁은 조건을 위에 둬요.
> 3. `sealed interface LoginResult { data class Success(val name: String) : LoginResult; data class WrongPassword(val left: Int) : LoginResult; data object Locked : LoginResult }`예요.

## 12. 핵심 정리

`sealed`는 직접 이어받는 타입을 같은 모듈과 패키지 안으로 닫아서, 컴파일러가 종류의 명단을 모두 알게 해요. 그래서 `when`에 종류를 다 적으면 `else`가 필요 없고, 종류를 더하면 고칠 곳이 컴파일 오류로 드러나요. enum과 달리 종류마다 다른 자료를 담고 객체를 여럿 만들 수 있어요. 여러 칸의 조합 대신 "이것 또는 저것"으로 적으면 있을 수 없는 상태를 만들 수 없게 돼요. `else`를 적으면 이 보호를 잃으니 종류를 하나씩 적어요.

## 이 개념이 쓰이는 코틀린 노트

- [[13-09_object와_companion_object]] — `data object`로 자료 없는 종류 적기
- [[19-06_오류_모델링_선택_기준]] — 실패를 타입으로 나타내기
- [[20-03_대수적_데이터_타입]] — 상태를 닫힌 계층으로 설계하기
