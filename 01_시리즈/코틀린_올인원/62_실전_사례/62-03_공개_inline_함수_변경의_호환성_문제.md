---
id: "62-03"
title: 공개 inline 함수 변경의 호환성 문제
part: "[[62-00_실전_사례_지도]]"
type: case
level: 2
scope: platform
platforms: [jvm]
stability: stable
prereq:
  - "[[17-02_inline_함수]]"
  - "[[17-05_inline_프로퍼티와_@PublishedApi]]"
related:
  - "[[54-02_바이너리_호환성을_깨는_변경]]"
  - "[[17-07_inline_함수의_JVM_바이트코드(심화)]]"
aliases: [고쳤는데 안 고쳐진 버그, 옛 inline 몸, 중간 라이브러리의 복사본]
examples:
  - _examples/case-lab/price-old/src/main/kotlin/price/Price.kt
  - _examples/case-lab/price-new/src/main/kotlin/price/Price.kt
  - _examples/case-lab/receipt/src/main/kotlin/receipt/ReceiptPrinter.kt
  - _examples/case-lab/cafe/src/test/kotlin/cases/CasesTest.kt
sources:
  - kotlin-docs:inline-functions
checked_kotlin: "2.5.0"
checked_on: 2026-12-25
status: review
tags: [kotlin/library, kotlin/functions]
---

# 62-03. 공개 inline 함수 변경의 호환성 문제 — 버그를 고쳐 배포했는데 영수증만 그대로예요

> **한 줄 요약**: 공개 `inline` 함수의 몸은 **부르는 쪽의 파일에 복사돼 있어요.** 라이브러리를 고쳐도, 그 함수를 부르는 쪽을 다시 컴파일하기 전에는 옛 몸이 돌아요.

![[62-03_three-jars.svg]]

- 앱을 다시 빌드해도 모자라요. 가운데 낀 라이브러리도 복사본을 가지고 있어요.
- 의존성 목록은 멀쩡해 보여요. 예외도 없이 옛 답이 나와요.
- 고칠 일이 생길 계산은 `inline`의 몸에 두지 않아요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[17-05_inline_프로퍼티와_@PublishedApi|inline 함수의 복사본]]이 남의 집에 남는다는 것을 배웠어요.
> **이 노트**는 그 집이 우리 앱이 아니라 **남이 만든 라이브러리**일 때의 사고예요.
> **다음** 사례부터는 코루틴이에요. [[62-04_Default_디스패처에서의_블로킹_호출|디스패처를 막는 호출]]로 이어져요.
>
> 이 노트의 목표
> 1. 고친 버그가 남아 있을 때 복사본을 의심할 수 있어요.
> 2. 클래스 파일에서 옛 몸을 찾아낼 수 있어요.
> 3. 다음 수정이 바로 닿게 함수를 나눌 수 있어요.
>
> 읽는 시간 약 9분 · 회독 레벨 2

## 1. 증상

할인가는 10원 아래를 버려야 하는데 안 버리는 버그가 있었어요. 가격 라이브러리를 1.0.1로 고쳐 올리고, 앱도 1.0.1로 바꿔 다시 빌드했어요.

![[62-03_screen-receipt.svg]]

손님이 보여 준 화면과 영수증이 5원 달라요.

## 2. 재현

**코드: 1.0의 할인 함수예요. 메뉴 가격을 람다로 받아 `inline`이에요**

```kotlin title="price 1.0 · Price.kt" snippet="_examples/case-lab/price-old/src/main/kotlin/price/Price.kt#fat"
/** 할인한 금액. 10원 아래는 버린다 */
inline fun discounted(percent: Int, price: () -> Int): Int =
    price() * (100 - percent) / 100
```

1.0.1에서는 끝에 `/ 10 * 10`만 붙였어요. 이름도 매개변수도 그대로예요.

**코드: 다른 팀의 영수증 라이브러리는 1.0과 함께 컴파일해 게시했어요**

```kotlin title="ReceiptPrinter.kt" snippet="_examples/case-lab/receipt/src/main/kotlin/receipt/ReceiptPrinter.kt#receipt"
class ReceiptPrinter(private val menuPrice: Int) {
    fun line(): String = "할인가 ${discounted(10) { menuPrice }}원"
}
```

**코드: 앱은 고친 판을 써요**

```kotlin title="cafe/build.gradle.kts" snippet="_examples/case-lab/cafe/build.gradle.kts#price"
implementation(project(":price-new"))   // 고친 판
implementation(project(":receipt"))
```

## 3. 원인 찾기

먼저 의존성부터 봐요. `./gradlew :cafe:dependencies`에는 1.0.1뿐이에요. 옛 판이 섞인 것이 아니에요.

그러면 영수증 라이브러리가 **무엇을 부르는지** 봐요.

**결과: `javap -c`로 본 영수증의 `line()`이에요**

```text title="ReceiptPrinter.line()에서 고른 줄"
 8: getfield      menuPrice:I
11: bipush        100
15: imul
18: idiv          // 여기서 끝나요. 10으로 다시 나누지 않아요
```

`discounted`를 부르는 줄이 없어요. 1.0의 식이 통째로 들어와 있어요. 실행할 때 1.0.1이 있든 없든 쳐다보지도 않아요.

어디서 온 식인지도 적혀 있어요. `javap -v`로 보면 클래스 파일 끝에 `SMAP`이라는 표가 있고, 거기에 `Price.kt`와 `price/PriceKt`가 남아 있어요. 디버거가 줄을 찾을 때 쓰는 표인데, 우리에게는 "누구의 몸을 복사했나"의 목록이에요.

> [!quote] 📜 명세 — [공식 문서 · 공개 API의 inline 함수](https://kotlinlang.org/docs/inline-functions.html#restrictions-for-public-api-inline-functions)
> 공개 `inline` 함수는 다른 모듈에서 부르는 자리에도 펼쳐져요. 그래서 함수를 선언한 모듈이 바뀌었는데 부르는 모듈을 다시 컴파일하지 않으면, 바이너리 호환이 깨질 위험이 생겨요.

문서가 말하는 위험은 대개 "없는 함수를 불러 멈추는 것"이에요. 이번에는 멈추지도 않았어요. 멀쩡히 돌면서 틀렸죠.

## 4. 고치기

오늘 할 일은 하나예요. **영수증 라이브러리를 1.0.1과 함께 다시 컴파일해서** 새 판을 올려요. 우리 것이 아니라면 만든 팀에 부탁해야 해요. 앱에서 할 수 있는 일이 없어요.

다음을 위해서는 몸을 얇게 나눠요.

**코드: 람다만 펼치고, 계산은 보통 함수에 맡겨요**

```kotlin title="price 1.0.1 · Price.kt" snippet="_examples/case-lab/price-new/src/main/kotlin/price/Price.kt#thin"
inline fun discountedThin(percent: Int, price: () -> Int): Int =
    cut(price(), percent)

@PublishedApi
internal fun cut(price: Int, percent: Int): Int =
    price * (100 - percent) / 100 / 10 * 10
```

![[62-03_fat-thin.svg]]

이렇게 만든 영수증은 1.0과 함께 컴파일했어도 1.0.1을 만나자 4,090원을 냈어요. 클래스 파일에는 `invokestatic price/PriceKt.cut`이 있어요.

> [!warning] ⚠️ 함정: 얇게 나누는 것도 오늘의 영수증은 못 고쳐요
> 이미 게시된 영수증에는 옛 식이 있고 `cut`을 부르는 줄이 없어요. 그리고 `cut`을 한번 내보내면 이름과 매개변수를 바꿀 수 없어요. 복사된 코드가 찾고 있으니까요. `internal`이라도 공개 약속으로 다뤄요.

## 5. 다시 생기지 않게

- **물음 하나**: "이 줄에 버그가 있으면, 라이브러리만 바꿔서 고칠 수 있어야 하나요?" 그렇다면 `inline`의 몸에서 꺼내요.
- **변경 기록**에 적어요. 공개 `inline`의 몸을 고쳤다면 "이 함수를 부르는 라이브러리도 다시 컴파일해 주세요"라고요.
- **바꿔 끼우는 테스트**를 둬요. 옛 판과 컴파일한 코드를 새 판과 함께 돌려요. ABI 검사 도구는 선언만 봐서 이 변화를 못 잡아요.

**코드: 얇은 쪽만 새 값이 나와요**

```kotlin title="CasesTest.kt" snippet="_examples/case-lab/cafe/src/test/kotlin/cases/CasesTest.kt#screen-and-receipt"
@Test
fun screenAndReceiptDisagree() {
    assertEquals("할인가 4090원", screenLine(4_550))
    assertEquals("할인가 4095원", ReceiptPrinter(4_550).line())   // 옛 몸
    assertEquals("할인가 4090원", ThinReceiptPrinter(4_550).line())
}
```

## 6. 확인 문제

1. 같은 모듈 안에서만 쓰는 `internal inline` 함수라면 이 사고가 날까요?
2. `const val VAT = 10`을 `11`로 고쳐 배포했어요. 비슷한 일이 생길까요?
3. 표준 라이브러리의 `map`과 `filter`도 공개 `inline`이에요. 왜 별문제가 없을까요?

> [!example]- 🧩 정답과 해설
> 1. 아니요. 부르는 쪽과 함수가 늘 함께 컴파일돼요.
> 2. 네. 상수의 값도 부르는 쪽에 복사돼요. 바뀔 수 있는 값은 `val`이나 함수로 내보내요.
> 3. 몸이 "돌면서 람다를 부르고 목록에 담기"라 고칠 일이 거의 없어서예요. 업무의 규칙처럼 바뀌는 것이 들어 있지 않아요.

## 7. 핵심 정리

공개 `inline` 함수를 고치면 그 함수를 부르는 코드가 모두 다시 컴파일돼야 고침이 닿아요. 가운데 낀 라이브러리가 옛 판과 컴파일돼 있으면 의존성 목록이 맞아도 옛 답이 나와요. `javap`으로 호출이 있는지 보면 바로 알 수 있어요. 람다를 받는 껍데기만 `inline`으로 두고, 고칠 일이 있는 계산은 보통 함수로 꺼내요.

## 이 개념이 쓰이는 코틀린 노트

- [[17-05_inline_프로퍼티와_@PublishedApi]] — 몸을 줄이는 두 가지 길
- [[54-02_바이너리_호환성을_깨는_변경]] — 멈추는 변경과 조용히 바뀌는 변경
- [[17-07_inline_함수의_JVM_바이트코드(심화)]] — 복사된 몸과 `SMAP`
- [[17-06_inline_사용_판단_기준]] — 애초에 붙일지 정하기
