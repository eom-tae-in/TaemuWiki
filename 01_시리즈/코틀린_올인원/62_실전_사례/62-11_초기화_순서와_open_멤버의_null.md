---
id: "62-11"
title: 초기화 순서와 open 멤버의 null
part: "[[62-00_실전_사례_지도]]"
type: case
level: 2
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[13-02_객체_초기화_순서]]"
  - "[[13-04_상속과_오버라이드]]"
related:
  - "[[11-05_lateinit과_지연_초기화]]"
  - "[[13-05_인터페이스와_기본_구현]]"
aliases: [생성자에서 open 멤버, 부모 생성자의 검사, 자식 프로퍼티가 null]
examples:
  - _examples/case-lab/cafe/src/main/kotlin/cases/Discounts.kt
  - _examples/case-lab/cafe/src/test/kotlin/cases/CasesTest.kt
sources:
  - kotlin-docs:inheritance
  - kotlin-docs:classes
checked_kotlin: "2.5.0"
checked_on: 2026-12-25
status: review
tags: [kotlin/classes]
---

# 62-11. 초기화 순서와 open 멤버의 null — 검사가 아직 비어 있는 칸을 봤어요

> **한 줄 요약**: 부모의 `init`은 자식의 프로퍼티가 채워지기 **전에** 돌아서, 재정의할 수 있는 값을 거기서 읽으면 `null`이나 `0`이 보여요. 부모가 쓸 값은 생성자로 받아요.

![[62-11_order.svg]]

- `null`이 될 수 없는 `String`도 채워지기 전에는 `null`이에요.
- `Int`는 `0`으로 보여서 검사를 조용히 통과해요. 이쪽이 더 위험해요.
- 어떤 자식은 멀쩡하고 어떤 자식은 터져서 찾기 어려워요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[13-02_객체_초기화_순서|객체가 채워지는 순서]]를 배웠어요.
> **이 노트**는 몇 달 동안 잘 돌던 부모 클래스가 새 자식 하나에 무너진 사고예요.
> **다음** 사례는 컴파일러가 먼저 말려 주는 [[62-12_스마트_캐스트_불가_오류|스마트 캐스트 불가]]예요.
>
> 이 노트의 목표
> 1. 부모의 `init`이 자식의 무엇을 볼 수 있는지 말할 수 있어요.
> 2. 터지지 않는 쪽의 피해를 찾아낼 수 있어요.
> 3. 값을 생성자로 옮겨 순서를 바로잡을 수 있어요.
>
> 읽는 시간 약 10분 · 회독 레벨 2

## 1. 증상

카페의 할인을 클래스로 만들었어요. 이름이 비었거나 할인율이 이상하면 만들 때 막으려고, 부모에 검사를 넣었어요. 몇 달 동안 잘 돌았어요.

점심 할인을 더한 날 앱이 켜지다 멈췄어요. 이름은 분명히 적었어요.

**결과: 켜지다 멈춘 앱의 로그예요**

```text title="스택 트레이스의 앞부분"
java.lang.NullPointerException: Parameter specified as non-null is null:
  method kotlin.text.StringsKt__StringsKt.isBlank, parameter <this>
    at cases.Discount.<init>(Discounts.kt:11)
    at cases.LunchDiscount.<init>(Discounts.kt:26)
```

## 2. 재현

**코드: 부모가 만들어질 때 검사해요**

```kotlin title="Discounts.kt" snippet="_examples/case-lab/cafe/src/main/kotlin/cases/Discounts.kt#base"
abstract class Discount {
    abstract val name: String
    abstract val percent: Int

    init {
        require(percent in 0..100) { "할인율이 이상해요: $percent" }
        require(name.isNotBlank()) { "이름이 비었어요" }
    }

    fun apply(price: Int): Int = price - price * percent / 100
}
```

**코드: 하나는 되고 하나는 터져요**

```kotlin title="Discounts.kt" snippet="_examples/case-lab/cafe/src/main/kotlin/cases/Discounts.kt#children"
/** 지난달부터 있던 할인 */
class MorningDiscount : Discount() {
    override val name get() = "아침 할인"
    override val percent get() = 10
}

/** 오늘 더한 할인 */
class LunchDiscount : Discount() {
    override val name = "점심 할인"
    override val percent = 20
}
```

`MorningDiscount()`는 5,000원을 4,500원으로 잘 깎아요. `LunchDiscount()`는 만들어지지도 않아요. 컴파일할 때는 경고 하나 없었어요.

## 3. 원인 찾기

로그의 두 `<init>`을 아래부터 읽어요. 점심 할인을 만들기 시작했고, 그 안에서 부모의 생성자가 돌다가 멈췄어요. 자식의 차례는 오지도 않았어요.

> [!quote] 📜 명세 — [공식 문서 · 자식 클래스의 초기화 순서](https://kotlinlang.org/docs/inheritance.html#derived-class-initialization-order)
> 부모의 초기화가 먼저 끝나고 자식의 초기화가 시작돼요. 부모의 생성자가 도는 동안 자식이 선언하거나 재정의한 프로퍼티는 아직 채워지지 않았어요. 그러니 부모를 설계할 때 생성자, 프로퍼티의 처음 값, `init`에서 `open` 멤버를 쓰지 않아야 해요.

그럼 아침 할인은 왜 됐을까요?

![[62-11_getter-field.svg]]

아침 할인은 물어볼 때 계산하는 게터라 담아 둘 칸이 없어요. 우연히 살아남은 거예요. 다음 사람이 `get()`을 지우고 `=`로 바꾸면 그날 터져요.

### 조용한 쪽이 더 나빠요

로그에는 이름만 나왔어요. 그런데 할인율 검사가 이름 검사보다 **먼저** 있었어요. 할인율도 비어 있었을 텐데 왜 통과했을까요?

![[62-11_empty-values.svg]]

**코드: 검사가 있는데 200%가 만들어져요**

```kotlin title="Discounts.kt" snippet="_examples/case-lab/cafe/src/main/kotlin/cases/Discounts.kt#silent"
abstract class PercentOnly {
    abstract val percent: Int

    init {
        require(percent in 0..100) { "할인율이 이상해요: $percent" }
    }
}

class Mistyped : PercentOnly() {
    override val percent = 200
}
```

`Mistyped()`는 아무 일 없이 만들어지고, `percent`를 물으면 200이에요. 검사가 본 것은 0이었어요. 이 검사는 재정의한 값을 한 번도 제대로 본 적이 없어요.

## 4. 고치기

부모가 만들 때 쓸 값이면 부모의 생성자로 받아요. 인자는 부모가 시작하기 전에 계산이 끝나요.

**코드: 값이 먼저 오고 검사가 나중에 와요**

```kotlin title="Discounts.kt" snippet="_examples/case-lab/cafe/src/main/kotlin/cases/Discounts.kt#fixed"
abstract class CheckedDiscount(val name: String, val percent: Int) {
    init {
        require(percent in 0..100) { "할인율이 이상해요: $percent" }
        require(name.isNotBlank()) { "이름이 비었어요" }
    }
}

class CheckedMorning : CheckedDiscount(name = "아침 할인", percent = 10)
class CheckedLunch : CheckedDiscount(name = "점심 할인", percent = 20)
class CheckedMistyped : CheckedDiscount(name = "점심 할인", percent = 200)
```

`CheckedMistyped()`는 이제 "할인율이 이상해요: 200"이라며 막혀요. `open`과 `override`도 사라졌어요. 할인마다 다른 것이 값뿐이라면 자식 클래스도 필요 없어요. `CheckedDiscount`를 보통 클래스로 두고 값만 다르게 만들면 돼요.

> [!warning] ⚠️ 함정: `by lazy`로 미루면 숨을 뿐이에요
> 자식에서 `override val name by lazy { "점심 할인" }`으로 바꾸어도 터져요. `lazy`를 담은 칸도 아직 비어 있거든요. 부모 쪽 검사를 `by lazy`로 미루면 멈추지는 않지만, 만들 때 막겠다던 약속이 사라져요.

## 5. 다시 생기지 않게

**코드: 자식마다 한 번씩 만들어 봐요**

```kotlin title="CasesTest.kt" snippet="_examples/case-lab/cafe/src/test/kotlin/cases/CasesTest.kt#every-child"
@Test
fun everyDiscountCanBeMade() {
    val makers = listOf(::CheckedMorning, ::CheckedLunch)
    for (make in makers) assertTrue(make().percent in 0..100)
}
```

- **리뷰**: 부모의 `init`과 `=` 오른쪽에 `abstract`나 `open` 이름이 보이면 멈춰요. 그 안에서 부르는 함수가 다시 `open`을 읽는 것도 같아요.
- **도구**: IDE가 "생성자에서 final이 아닌 프로퍼티에 접근해요"라고 알려 줘요. 컴파일러 2.5.0은 이 코드에 아무 말도 안 해요.
- **설계**: 재정의를 받는 대신 값을 받아요. 재정의가 정말 필요하면 부모는 만들 때가 아니라 **쓸 때** 읽어요.

## 6. 확인 문제

1. 부모의 `init`에서 `println("$this")`를 했어요. 이것도 위험할까요?
2. `abstract val enabled: Boolean`을 부모의 `init`에서 읽어 "켜진 할인만 등록"했어요. 무슨 일이 생길까요?
3. 자식을 `class LunchDiscount(override val percent: Int) : Discount()`로 바꾸면 부모의 검사가 바른 값을 볼까요?

> [!example]- 🧩 정답과 해설
> 1. 네. `toString()`도 재정의할 수 있는 함수예요. 자식이 자기 프로퍼티를 넣어 재정의했다면 "이름 null"처럼 찍히거나 터져요.
> 2. 칸에 담은 자식은 `false`로 보여서 하나도 등록되지 않아요. 예외가 없으니 "할인이 안 먹어요"라는 신고로 알게 돼요.
> 3. 아니요. 자식의 주 생성자에 적었어도 칸에 담기는 때는 부모가 끝난 뒤예요. 부모의 생성자에 인자로 넘겨야 해요.

## 7. 핵심 정리

객체는 부모부터 채워져요. 부모의 생성자에서 재정의할 수 있는 멤버를 읽으면 아직 비어 있는 자식의 칸이 보여요. 글자는 `null`이라 터지고, 숫자와 참·거짓은 `0`과 `false`라 조용히 틀려요. 부모가 만들 때 필요한 값은 생성자로 받아요. 커스텀 게터로 재정의해서 잘 도는 것은 고쳐진 게 아니라 운이 좋은 거예요.

## 이 개념이 쓰이는 코틀린 노트

- [[13-02_객체_초기화_순서]] — 채워지는 순서의 전체 그림
- [[13-04_상속과_오버라이드]] — 재정의의 규칙
- [[11-05_lateinit과_지연_초기화]] — 늦게 채우는 정식 방법
- [[56-03_안티패턴_색인]] — 비슷한 함정 모음
