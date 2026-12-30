---
id: "43-06"
title: Objective-C·Swift 상호운용
part: "[[43-00_Kotlin_Native_지도]]"
type: concept
level: 3
scope: platform
platforms: [native]
stability: beta
since: "1.3.0"
prereq:
  - "[[43-01_Native_실행_모델]]"
  - "[[19-01_예외_처리_기초]]"
  - "[[25-01_중단_함수(suspend)]]"
related:
  - "[[40-05_자바에서_코틀린_호출하기]]"
  - "[[41-03_JS_상호운용]]"
  - "[[43-03_Native_메모리_관리]]"
aliases: [Swift export, Swift 연동, Objective-C 헤더, "@Throws", "@ObjCName", KotlinInt, SKIE, SwiftPM import]
examples:
  - _examples/native-lab/shop/build.gradle.kts
  - _examples/native-lab/shop/src/commonMain/kotlin/cafe/Shop.kt
  - _examples/native-lab/shop/swift-framework/use/main.swift
  - _examples/native-lab/shop/swift-package/Sources/App/main.swift
sources:
  - kotlin-docs:native-objc-interop
  - kotlin-docs:native-swift-export
  - kotlin-docs:native-swift-export-mappings
  - kotlin-docs:native-swift-export-setup
  - kotlin-docs:whatsnew25
checked_kotlin: "2.5.0"
checked_on: 2026-12-30
status: review
tags: [kotlin/native]
---

# 43-06. Objective-C·Swift 상호운용 — Swift에서는 어떻게 보일까요?

> **한 줄 요약**: 코틀린 코드를 Swift에서 부르는 길은 둘이에요. **Objective-C를 거치는 오래된 길**과 **Swift로 바로 가는 새 길**(Swift export)이에요.

![[43-06_two-roads.svg]]

- 어느 길이든 부를 수는 있어요. 차이는 이름, 숫자, enum, 취소가 얼마나 Swift다운가예요.
- 예외는 `@Throws`에 적은 것만 Swift로 가요. 안 적은 예외는 앱을 꺼요.
- 코틀린에서 애플의 함수를 부르는 것도 돼요. `import platform.…`으로 바로 써요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[43-05_C_상호운용(cinterop)|C 라이브러리]]를 코틀린에서 불렀어요.
> **이 노트**는 거꾸로, 내 코틀린을 아이폰 개발자가 Swift에서 부르게 해요.
> **다음**은 그 코드를 [[43-07_Native_최종_바이너리|어떤 파일로 건네는지]]예요.
>
> 이 노트의 목표
> 1. 코틀린 선언이 Swift에서 어떤 이름과 타입으로 보일지 예상할 수 있어요.
> 2. 예외와 취소가 언어의 경계를 어떻게 넘는지 말할 수 있어요.
> 3. 두 길 가운데 하나를 고를 수 있어요.
>
> 읽는 시간 약 20분 · 회독 레벨 3

## 1. 왜 필요할까

주문 규칙을 코틀린으로 한 번 짜서 안드로이드와 아이폰이 함께 쓰기로 했어요. 그런데 아이폰 담당 동료가 이런 코드를 받았어요.

**코드: 라떼 값을 묻는 Swift예요. 왜 숫자에 점을 찍어야 할까요?**

```swift title="main.swift" snippet="_examples/native-lab/shop/swift-framework/use/main.swift#price"
let price: KotlinInt? = shop.priceOf(name: "라떼")
print(price!.int32Value + 500)
```

부를 수는 있는데 어딘가 어색해요. 코틀린 쪽에서는 `Int?` 하나였는데 말이에요. **내 코드가 저쪽에서 어떻게 보이는지** 모르면, 동료가 매번 이런 것을 견뎌요.

## 2. 직관

책을 번역하는 두 가지 방법을 떠올려요.

- 한국어를 영어로 옮기고, 그 영어판을 다시 프랑스어로 옮겨요. 영어에 없는 표현은 가는 길에 사라져요.
- 한국어를 프랑스어로 바로 옮겨요. 살릴 수 있는 표현이 많아요. 대신 번역가가 아직 신인이에요.

> [!tip] 🧩 비유가 깨지는 지점
> 번역본은 글일 뿐이지만, 여기서는 넘어간 뒤에도 같은 코틀린 코드가 돌아요. 모습이 어색해도 계산 결과는 같아요.

## 3. 정확한 정의

- **Objective-C를 거치는 길**: 코틀린이 Objective-C 헤더가 든 프레임워크를 만들어요. Swift는 그 헤더를 읽어요.
- **Swift export**: 코틀린이 Swift 모듈을 바로 만들어요. Objective-C 헤더가 없어요.

> [!warning] 🅱️ 베타 · Kotlin 2.5.0 — [Swift export](https://kotlinlang.org/docs/native-swift-export.html)
> 2.4.0에서 Alpha였고 2.5.0에서 Beta가 됐어요. 만들어진 Swift 코드는 iOS 18 이상을 목표로 해요. 못 내보내는 선언도 있으니 내 코드로 먼저 확인해요.

2.4.0에서 만든 글과 설정은 지금과 다를 수 있어요. 버전을 먼저 봐요.

## 4. 가장 작은 예제

**코드: 내보낼 타입들이에요.**

```kotlin title="Shop.kt" snippet="_examples/native-lab/shop/src/commonMain/kotlin/cafe/Shop.kt#types"
data class Menu(val name: String, val price: Int)

enum class Size { SMALL, LARGE }

sealed interface Payment {
    class Paid(val won: Int) : Payment
    class Refused(val reason: String) : Payment
}

class SoldOut(menu: String) : Exception("$menu 재료가 없어요")
```

**코드: 가게예요. 던지는 함수에는 `@Throws`를 적었어요.**

```kotlin title="Shop.kt" snippet="_examples/native-lab/shop/src/commonMain/kotlin/cafe/Shop.kt#shop"
class Shop {
    fun priceOf(name: String): Int? = if (name == "라떼") 5_000 else null

    fun total(menu: Menu, size: Size = Size.SMALL): Int =
        if (size == Size.LARGE) menu.price + 500 else menu.price

    @Throws(SoldOut::class)
    fun make(name: String): String =
        if (name == "모카") throw SoldOut(name) else "$name 나왔어요"

    fun pay(won: Int): Payment =
        if (won >= 5_000) Payment.Paid(won) else Payment.Refused("돈이 모자라요")
}
```

먼저 Objective-C를 거치는 길이에요.

**코드: 프레임워크를 만들라고 적어요.**

```kotlin title="build.gradle.kts" snippet="_examples/native-lab/shop/build.gradle.kts#framework"
listOf(macosArm64(), iosArm64(), iosSimulatorArm64()).forEach {
    it.binaries.framework { baseName = "CafeKit" }
}
```

**코드: Swift에서 써요. 결과를 고르는 `switch`를 봐요.**

```swift title="main.swift" snippet="_examples/native-lab/shop/swift-framework/use/main.swift#pay"
switch shop.pay(won: 3_000) {
case let paid as PaymentPaid: print("\(paid.won)원 받았어요")
case let refused as PaymentRefused: print(refused.reason)
default: fatalError("모르는 결과")
}
```

`sealed`인데도 `default`가 필요해요. "이 둘뿐"이라는 사실이 가는 길에 사라졌어요.

## 5. 실행 과정 따라가기

이제 같은 코틀린을 Swift export로 내보내요.

**코드: 모듈 이름과, 이름 앞에서 뗄 패키지를 적어요.**

```kotlin title="build.gradle.kts" snippet="_examples/native-lab/shop/build.gradle.kts#swift-export"
export {
    @OptIn(ExperimentalSwiftExportDsl::class)
    swift {
        moduleName = "Cafe"
        rootPackage = "cafe"
        swiftPackageIntegration {
            outputDirectory.set(layout.buildDirectory.dir("SwiftPackage"))
        }
    }
}
```

**코드: Swift 쪽이 이렇게 바뀌어요.**

```swift title="main.swift" snippet="_examples/native-lab/shop/swift-package/Sources/App/main.swift#pay"
switch shop.pay(won: 3_000).sealedType() {
case .paid(let paid): print("\(paid.value.won)원 받았어요")
case .refused(let refused): print(refused.value.reason)
}
```

라떼 값도 `Int32?`로 바로 와서 `price! + 500`이라고 쓰면 돼요. 그리고 `switch`에서 `default`가 없어졌어요. 결과의 종류를 하나 더 만들면 Swift 컴파일러가 빠진 곳을 알려 줘요.

![[43-06_names.svg]]

두 프로그램을 돌려 보니 출력은 똑같았어요.

**결과: 두 길 모두 이렇게 나와요.**

```text title="Swift에서 부른 결과"
5500
5500
모카 재료가 없어요
돈이 모자라요
어서 오세요
```

## 6. 내부에서는

### 예외

Swift는 "이 함수는 던져요"라고 적힌 함수만 `try`로 받아요. 코틀린에는 [[19-02_검사_예외가_없는_이유|그런 표시가 없어서]] `@Throws`로 알려 줘야 해요.

![[43-06_throws.svg]]

**코드: 표시를 깜빡한 함수예요.**

```kotlin title="Shop.kt" snippet="_examples/native-lab/shop/src/commonMain/kotlin/cafe/Shop.kt#refund"
/** @Throws가 없다. Swift가 이 예외를 받을 길이 없어 앱이 꺼진다 */
fun refund(won: Int): Int {
    require(won > 0) { "돌려줄 돈이 없어요" }
    return won
}
```

**결과: Swift에서 `do`와 `catch`로 감쌌는데도 앱이 꺼졌어요.**

```text title="Objective-C를 거친 쪽, 표준 오류에서"
Function doesn't have or inherit @Throws annotation and thus exception isn't
propagated from Kotlin to Objective-C/Swift as NSError.
Program will be terminated.
```

Swift 컴파일러는 미리 귀띔했어요. "`catch` 블록에 올 일이 없다"는 경고였어요. **이 경고가 보이면 코틀린 쪽에 `@Throws`가 빠진 거예요.** Swift export로 바꿔도 꺼지는 것은 같아요.

### 중단 함수와 취소

`suspend` 함수는 두 길 모두 Swift의 `async` 함수로 보여요. 그런데 그만두라고 할 때가 달라요.

**코드: 1초 볶는 일이에요. 그만두면 불부터 꺼요.**

```kotlin title="Shop.kt" snippet="_examples/native-lab/shop/src/commonMain/kotlin/cafe/Shop.kt#roast"
/** 다 볶을 때까지 기다린다. 그만두라고 하면 불부터 끈다 */
@Throws(CancellationException::class)
suspend fun roast(): String = try {
    delay(1_000)
    "다 볶았어요"
} finally {
    println("불을 껐어요")
}
```

![[43-06_cancel.svg]]

**결과: 0.1초 뒤에 Swift의 `task.cancel()`을 불렀어요.**

```text title="위는 Objective-C를 거친 쪽, 아래는 Swift export"
불을 껐어요
다 볶았어요

불을 껐어요
그만뒀어요
```

위쪽은 1초를 다 채우고 끝났어요. 화면을 닫아도 일이 계속 도는 셈이에요. Swift export는 취소가 코루틴까지 전해져요.

`Flow`도 비슷해요. Objective-C를 거치면 담긴 값의 타입이 사라져요. Swift export에서는 `for try await`로 바로 받아요.

**코드: 앞에 남은 사람 수를 받아요.**

```swift title="main.swift" snippet="_examples/native-lab/shop/swift-package/Sources/App/main.swift#flow"
for try await people in counter.waiting().asAsyncSequence() {
    print("앞에 \(people)명")
}
```

## 7. 다른 개념과의 관계

**코틀린에서 애플 쪽으로** 가는 길도 있어요. 애플의 프레임워크는 코틀린이 미리 선언을 만들어 뒀어요.

**코드: 애플의 Foundation을 그냥 불러요.**

```kotlin title="맥에서만 되는 코드" fragment
import platform.Foundation.NSProcessInfo
fun main() = println(NSProcessInfo.processInfo.operatingSystemVersionString)
```

- **다른 회사의 애플 라이브러리**: Swift 패키지를 Gradle에 적어 가져오는 기능이 2.5.0에서 [Beta](https://kotlinlang.org/docs/whatsnew25.html)가 됐어요. Objective-C로 보이는 선언만 쓸 수 있고, Swift만의 API는 못 불러요.
- **Swift만의 라이브러리**: 코틀린에 인터페이스를 두고 Swift에서 구현해 넣어요. [[53-07_코틀린으로_표현하는_아키텍처|의존성을 뒤집는]] 방법이에요.
- **[[40-05_자바에서_코틀린_호출하기|자바에서 부르기]]**: 거기도 `@Throws`와 이름 바꾸기가 나와요. 생각하는 법이 같아요.

## 8. 실전 판단 기준과 대안

| 상황 | 고를 길 |
|---|---|
| iOS 18 미만을 지원해요 | Objective-C를 거치는 길 |
| 지금 잘 도는 앱이 있어요 | 그대로 두고, 새 모듈에서 Swift export를 시험해요 |
| 새 앱이고 코루틴과 Flow를 많이 내보내요 | Swift export를 먼저 시험해요 |
| Objective-C 코드가 이 코드를 불러요 | Objective-C를 거치는 길 |

Objective-C를 거치는 길에서 이름과 Flow를 다듬어 주는 SKIE 같은 도구도 있어요. 코틀린 새 버전을 늦게 지원할 수 있어서, 올리기 전에 맞는 버전이 있는지 봐요.

어느 길이든 **내보내는 겉면을 작게** 해요. 화면이 쓸 함수 몇 개만 `public`으로 두고 나머지는 `internal`로 숨겨요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "기본값을 적었으니 Swift에서도 생략할 수 있다."** `total(menu, size = SMALL)`의 기본값은 두 길 모두 사라져요. 적은 수의 인자로 부르게 하려면 함수를 하나 더 만들어요.

**오해 2 — "Swift export로 바꾸면 이름만 조금 달라진다."** Swift 쪽 코드를 다시 써야 해요. enum의 `.large`가 `.LARGE`가 되고, `PaymentPaid`라는 이름은 사라져요.

> [!warning] ⚠️ 함정: 조용히 빠지는 선언
> Swift export는 못 옮기는 것을 말없이 뺄 때가 있어요. 문서에 따르면 `MutableList`는 지원하지 않고, 제네릭의 타입 인자는 지워져요. 코틀린 빌드가 성공했다고 끝이 아니에요. 만들어진 Swift 파일을 열어 내가 낸 함수가 다 있는지 봐요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 목록은 경계를 넘을 때 옮겨 담아요. 큰 목록을 자주 넘기지 말고 화면에 필요한 만큼만 줘요.
- **안전성**: 밖으로 나가는 함수마다 "던지나?"를 물어요. 던진다면 `@Throws`를 적거나 [[19-06_오류_모델링_선택_기준|결과를 값으로]] 돌려줘요.
- **유지보수**: 코틀린의 이름을 바꾸면 Swift가 깨져요. 이름을 지키며 바꾸려면 Objective-C 쪽에서 `@ObjCName`을 써요.

## 11. 확인 문제

1. Swift에서 `'catch' block is unreachable`이라는 경고가 나와요. 코틀린의 무엇을 볼까요?
2. 화면을 닫아도 내려받기가 계속돼요. Objective-C를 거쳐 `suspend` 함수를 부르고 있어요. 왜일까요?
3. 코틀린의 `Int?`가 Swift에서 `KotlinInt?`로 보여요. 어느 길을 쓰고 있을까요?
4. 결과의 종류가 하나 늘었는데 Swift가 아무 말도 없이 앱이 꺼졌어요. 어떤 코드였을까요?

> [!example]- 🧩 정답과 해설
> 1. 그 함수에 `@Throws`가 빠졌어요. 지금 던지면 앱이 꺼져요.
> 2. Swift의 `Task`만 취소되고 코루틴은 모르기 때문이에요. 코틀린 쪽에 "그만" 함수를 따로 두거나 Swift export를 써요.
> 3. Objective-C를 거치는 길이에요. 거기서는 숫자에 `null`을 담을 수 없어 상자에 넣어요.
> 4. `as`로 나누고 `default`에서 `fatalError`를 부른 코드예요. 그 길에서는 "이 둘뿐"이라는 것을 컴파일러가 몰라요.

## 12. 핵심 정리

코틀린을 Swift에 내보내는 길은 Objective-C를 거치는 것과 Swift export 둘이에요. Swift export는 enum, 널이 될 수 있는 숫자, 취소와 Flow가 Swift답게 보이지만 아직 Beta이고 iOS 18 이상이에요. 예외는 `@Throws`에 적은 것만 넘어가고, 나머지는 앱을 끝내요. 기본값은 어느 길에서도 넘어가지 않아요. 무엇을 고르든 내보내는 겉면을 작게 유지해요.

> [!note]- 🔎 이 노트에서 확인한 방법
> M1 맥에서 2.5.0과 Swift 6.3.3으로, 같은 코틀린 모듈을 두 길로 만들어 맥 프로그램에서 불렀어요. 예외로 꺼지는 것과 취소의 차이도 돌려서 봤어요. 터미널 출력은 폭에 맞춰 줄을 나눴어요. SKIE, Swift 패키지 가져오기, Swift에서 구현해 넣는 방법은 돌려 보지 않고 문서로 확인했어요.

## 이 개념이 쓰이는 코틀린 노트

- [[45-03_iOS_앱_연동]] — SwiftUI 화면에 붙이기
- [[45-02_코드_공유_전략]] — 어디까지 함께 쓸지
- [[45-06_멀티플랫폼의_흔한_함정]] — 경계에서 자주 나는 사고
