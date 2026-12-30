---
id: "59-09"
title: Compose 컴파일러
part: "[[59-00_트랙_안드로이드_지도]]"
type: concept
level: 3
scope: implementation
platforms: [android]
stability: stable
prereq:
  - "[[59-06_컴포지션과_재구성]]"
  - "[[48-04_공식_컴파일러_플러그인]]"
related:
  - "[[48-05_컴파일러_플러그인_만들기]]"
  - "[[28-02_중단_함수의_상태_머신]]"
aliases: [Compose 컴파일러 플러그인, 안정성 추론, strong skipping, 강한 건너뛰기, Immutable]
examples:
  - _examples/android-lab/compose/src/main/kotlin/menu/Menu.kt
  - _examples/android-lab/compose/src/test/kotlin/paper/StabilityTest.kt
sources:
  - android-docs:compose-stability
  - android-docs:compose-strong-skipping
  - android-docs:compose-stability-diagnose
  - android-docs:compose-stability-fix
  - android-docs:compose-compiler-setup
  - kotlin-docs:compose-compiler-options
  - kotlin-docs:whatsnew24
  - kotlin-repo:compose-stability
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/android]
---

# 59-09. Compose 컴파일러 — 건너뛸 수 있는 함수로 바꿔 줘요

> **한 줄 요약**: 컴포저블이 저를 건너뛰거나 혼자 다시 실행될 수 있는 것은 **Compose 컴파일러 플러그인**이 함수에 코드를 덧붙이기 때문이에요. 이 플러그인은 받는 값의 타입이 **안정한지** 따져 견주는 방법도 정해요.

![[59-09_added.svg]]

- 플러그인의 버전은 코틀린 버전과 같아요.
- 이제 컴포저블은 대부분 건너뛸 수 있어요. 타입마다 견주는 방법이 달라요.
- 궁금하면 보고서를 켜서 컴파일러가 본 대로 읽어요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 값이 같은 자식은 [[59-06_컴포지션과_재구성|건너뛴다]]고 했어요.
> **이 노트**는 그 "같다"를 누가 어떻게 정하는지 봐요.
> **다음**은 이것을 알고 [[59-10_Compose_재구성_최적화|버벅임을 줄이는]] 방법이에요.
>
> 이 노트의 목표
> 1. 컴파일러가 덧붙이는 것 셋을 말할 수 있어요.
> 2. 클래스가 안정한지 맞히고 보고서로 확인할 수 있어요.
> 3. `@Immutable`을 붙일 때와 안 붙일 때를 가를 수 있어요.
>
> 읽는 시간 약 14분 · 회독 레벨 3

## 1. 왜 필요할까

메뉴의 내용은 그대로인데 쿠폰 줄이 계속 다시 실행돼요. 코드를 봐도 까닭이 안 보여요. `data class`라서 `equals`도 맞아요.

인터넷에는 "`@Immutable`을 다 붙이세요", "`List`는 쓰지 마세요"라는 글이 많아요. 언제 쓴 글인지에 따라 지금은 틀린 말도 있어요.

## 2. 직관

학교의 가정통신문이에요. 반마다 지난번 것과 견줘서 같으면 다시 안 나눠 줘요. 견주는 방법이 둘이에요.

내용을 믿을 수 있는 종이는 글을 읽어 견줘요. 누가 몰래 고칠 수 있는 종이는 글을 믿을 수 없으니, **바로 그 종이인지**만 봐요.

> [!tip] 🧩 비유가 깨지는 지점
> 글을 읽어 견주는 것이 늘 좋은 것은 아니에요. 천 쪽짜리라면 견주느니 다시 나눠 주는 편이 빨라요.

## 3. 정확한 정의

**안정한** 타입은 내용이 안 바뀌거나, 바뀌면 Compose가 알 수 있는 타입이에요. 숫자, 글, 람다, `MutableState`가 그래요. 그렇지 않으면 **불안정한** 타입이에요.

![[59-09_stable.svg]]

> [!info] 🖥️ 플랫폼: Android — [강한 건너뛰기](https://developer.android.com/develop/ui/compose/performance/stability/strongskipping)
> 다시 실행될 수 있는 컴포저블은 불안정한 값을 받아도 건너뛸 수 있어요. 안정한 값은 `equals`로, 불안정한 값은 같은 객체인지(`===`)로 견줘요. Kotlin 2.0.20부터 기본이에요.

## 4. 가장 작은 예제

플러그인은 한 줄로 켜요. 버전은 코틀린과 맞춰요.

**코드: 컴파일러가 본 것을 파일로 남기는 줄도 함께 적었어요.**

```kotlin title="build.gradle.kts" snippet="_examples/android-lab/compose/build.gradle.kts#report"
composeCompiler {
    reportsDestination = layout.buildDirectory.dir("compose-report")
}
```

**코드: 여섯 클래스를 준비했어요. `Coupon`은 이 플러그인을 안 켠 모듈에 있어요.**

```kotlin title="Menu.kt" snippet="_examples/android-lab/compose/src/main/kotlin/menu/Menu.kt#classes"
data class Menu(val name: String, val price: Int)

data class Draft(var name: String)

class Cart { var cups by mutableStateOf(0) }

data class Board(val title: String, val menus: List<Menu>)

@Immutable
data class PromisedBoard(val title: String, val menus: List<Menu>)

data class Ticket(val menu: Menu, val coupon: Coupon)
```

**결과: 보고서에서 첫 줄만 모았어요.**

```text title="android-lab:compose-classes.txt"
stable class menu.Menu
unstable class menu.Draft
stable class menu.Cart
runtime class menu.Board
stable class menu.PromisedBoard
unstable class menu.Ticket
```

`Draft`는 보통의 `var` 때문에, `Ticket`은 다른 모듈의 `Coupon` 때문에 불안정해요. `Cart`는 `var`인데도 안정해요. 상자가 바뀐 것을 알려 주니까요. `runtime`은 컴파일할 때 정하지 못했다는 뜻이에요.

## 5. 실행 과정 따라가기

부모를 한 번 더 실행했을 때 자식이 다시 실행되는지 봐요. 값은 부를 때마다 **새로 만들어요**. 내용은 같아요.

**코드: `ranAgain`은 부모를 한 번 더 실행하고, 다시 실행된 자식의 이름을 돌려줘요. `it`이 바뀌어서 부모가 다시 실행돼요.**

```kotlin title="StabilityTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/StabilityTest.kt#equal-but-new"
@Test
fun equalButNew() {
    assertEquals("", ranAgain { Text("$it"); ShowMenu(latte()) })
    assertEquals("", ranAgain { Text("$it"); ShowList(menus()) })
    assertEquals("Coupon", ranAgain { Text("$it"); ShowCoupon(coupon()) })
    assertEquals("Board", ranAgain { Text("$it"); ShowBoard(board()) })
}
```

`Coupon`과 `Board`만 다시 실행됐어요. 견주는 방법이 타입마다 달라서예요.

![[59-09_compare.svg]]

**코드: 이번에는 같은 객체를 줬어요. 불안정해도 건너뛰어요.**

```kotlin title="StabilityTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/StabilityTest.kt#same"
@Test
fun theSameObject() {
    val coupon = coupon()
    val board = board()
    assertEquals("", ranAgain { Text("$it"); ShowCoupon(coupon) })
    assertEquals("", ranAgain { Text("$it"); ShowBoard(board) })
}
```

그래서 첫 처방은 어노테이션이 아니에요. **새 객체를 자꾸 만들지 않는 것**이에요.

**코드: 한 번만 만들어 기억하면 쿠폰도 건너뛰어요.**

```kotlin title="StabilityTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/StabilityTest.kt#remembered"
@Test
fun rememberKeepsTheObject() {
    val ran = ranAgain {
        Text("$it")
        ShowCoupon(remember { coupon() })
    }
    assertEquals("", ran)
}
```

### List는 문서와 달랐어요

문서는 `List`가 불안정해서 `===`로 견준다고 해요. 그런데 위의 시험에서 `ShowList`는 새 목록을 받고도 건너뛰었어요. 정말 내용을 견줬는지 확인했어요.

**코드: 불리면 기록하는 `equals`를 가진 목록이에요.**

```kotlin title="StabilityTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/StabilityTest.kt#loud"
/** equals가 불리면 기록하는 목록 */
class LoudList(
    val menus: List<Menu>,
    val calls: MutableList<String>,
) : List<Menu> by menus {
    override fun hashCode() = menus.hashCode()
    override fun equals(other: Any?): Boolean {
        calls += "equals"
        return other is LoudList && menus == other.menus
    }
}

@Test
fun aListIsComparedWithEquals() {
    val calls = mutableListOf<String>()
    fun freshList(): List<Menu> = LoudList(menus(), calls)

    assertEquals("", ranAgain { Text("$it"); ShowList(freshList()) })
    assertEquals(listOf("equals"), calls)
}
```

> [!note]- ⚙️ 구현 세부 · Kotlin 2.5.0 — [Stability.kt](https://github.com/JetBrains/kotlin/blob/v2.5.0/plugins/compose/compiler-hosted/src/main/java/androidx/compose/compiler/plugins/kotlin/analysis/Stability.kt)
> 인터페이스는 안정하다고도 불안정하다고도 하지 않고 "모름"으로 둬요. 부르는 쪽은 불안정하다는 표시를 넘기지 않고, 받는 쪽은 표시가 없으니 `equals`를 써요. 약속된 동작이 아니라서 버전에 따라 달라질 수 있어요.

내용을 견준다고 공짜는 아니에요. 천 개짜리 목록이면 천 번 견줘요. 그래서 여기서도 같은 객체를 넘기는 편이 좋아요.

## 6. 내부에서는

**코드: 우리가 쓴 것은 이것뿐이에요.**

```kotlin title="Menu.kt" snippet="_examples/android-lab/compose/src/main/kotlin/menu/Menu.kt#one"
@Composable
fun MenuLine(name: String) {
    Text(name)
}
```

**결과: 바이트코드를 읽어 코틀린처럼 옮겨 적었어요. 추적용 줄은 뺐어요.**

```text title="MenuKt.class를 옮겨 적은 것"
fun MenuLine(name: String, composer: Composer, changed: Int) {
    composer.startRestartGroup(-758997252)
    name이 앞과 다른가? composer.changed(name)
    if (composer.shouldExecute(…)) Text(name, composer, …)
    else composer.skipToGroupEnd()
    composer.endRestartGroup()?.updateScope { 다시 부르는 람다 }
}
```

![[59-09_call.svg]]

- **composer**: 어디까지 그렸고 무엇을 기억하는지 적는 공책이에요. 컴포저블끼리 넘겨줘요.
- **changed**: 부모가 이미 견줘 본 값은 다시 견주지 말라고 건네는 표시예요.
- **updateScope**: 이 함수만 다시 부르는 방법을 공책에 적어 둬요.

[[28-02_중단_함수의_상태_머신|중단 함수]]에 `Continuation`이 붙는 것과 같은 방법이에요. 그래서 컴포저블도 보통 함수에서는 못 불러요. 넘겨줄 공책이 없으니까요.

### 람다도 기억해 줘요

**코드: 불안정한 `coupon`을 쓰는 람다를 매번 적었는데 `More`는 건너뛰었어요.**

```kotlin title="StabilityTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/StabilityTest.kt#lambda"
@Composable
fun More(onClick: () -> Unit) { ran += "More"; Button("더", onClick) }

@Test
fun lambdasAreRemembered() {
    val coupon = Coupon("첫 잔")
    assertEquals("", ranAgain { Text("$it"); More { ran += coupon.name } })
}
```

컴파일러가 람다를 `remember(coupon) { … }`처럼 감싸 줘요. 손으로 감싸던 시절의 글을 보면 지금은 안 해도 돼요.

## 7. 다른 개념과의 관계

- **[[48-04_공식_컴파일러_플러그인|컴파일러 플러그인]]**: 처리기처럼 새 파일을 만드는 것이 아니라 함수의 속을 바꿔요.
- **[[13-06_data_class|data class]]**: `equals`가 있다고 안정한 것은 아니에요. `var`가 하나라도 있으면 불안정해요.
- **[[59-02_안드로이드의_코틀린_지원|AGP]]**: 코틀린은 들어 있어도 Compose 플러그인은 따로 켜요.

## 8. 실전 판단 기준과 대안

![[59-09_fix.svg]]

알려 주는 방법은 셋이에요. 클래스에 `@Immutable`을 붙이거나, 그 모듈에도 플러그인을 켜거나, 설정 파일에 이름을 적어요.

**코드: 우리가 고칠 수 없는 클래스를 적는 파일이에요. `stabilityConfigurationFiles`로 알려 줘요.**

```text title="stability_config.conf"
// 이 클래스는 안 바뀐다고 믿어도 돼요
java.time.LocalDateTime
cafe.data.*
```

> [!info] 🖥️ 플랫폼: Android — [안정성 문제 고치기](https://developer.android.com/develop/ui/compose/performance/stability/fix)
> 어노테이션은 클래스를 바꾸지 않아요. 컴파일러와 하는 약속이고, `!!`와 비슷해요. 틀린 약속을 하면 화면이 안 바뀔 수 있어요. 큰 목록을 든 클래스에는 붙이지 않는 편이 나을 때가 많아요.

## 9. 흔한 오해와 실패 사례

> [!warning] ⚠️ 함정: `var`를 고치고 화면이 바뀌길 기다려요
> 같은 객체의 속만 바꾸면 견줄 때 "같은 객체"라서 건너뛰어요. 부모가 다시 실행돼도 안 바뀌어요.

**코드: 이름을 모카로 고쳤는데 화면은 라테예요.**

```kotlin title="StabilityTest.kt" snippet="_examples/android-lab/compose/src/test/kotlin/paper/StabilityTest.kt#mutated"
@Test
fun changingAVarIsNotNoticed() = paperTest { screen ->
    val draft = Draft("라테")
    var turn by mutableStateOf(0)
    screen.show { Text("$turn"); ShowDraft(draft) }

    draft.name = "모카"
    turn++
    screen.frame()
    assertEquals("1\n라테", screen.text())
}
```

- **"불안정한 값을 받으면 못 건너뛴다"**: Kotlin 2.0.20 앞의 이야기예요.
- **"`enableStrongSkippingMode = true`를 적는다"**: 이제 끄고 켤 수 없어요. 2.4.0에서 오류가 됐고 2.5.0에서 사라졌어요.
- **"Compose 컴파일러 버전을 표에서 찾는다"**: 코틀린 2.0부터 코틀린과 함께 나와요. 같은 버전을 적어요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 건너뛰는 것도 공짜가 아니에요. 값을 저장하고 견줘요. 건너뛴 횟수를 늘리는 것은 목표가 아니에요.
- **안전성**: `@Immutable`을 붙인 클래스에 나중에 `var`를 더해도 컴파일러는 경고하지 않아요.
- **유지보수**: 보고서는 출시 빌드로 뽑아요. 디버그 빌드에는 편집 중에 고치려고 넣는 코드가 섞여요.

> [!note] 🕰️ Kotlin 2.4부터 — [2.4.0의 새 기능](https://kotlinlang.org/docs/whatsnew24.html)
> 다른 파일의 `internal` 클래스가 안정한지는 실행할 때 정해요. 한 파일만 다시 컴파일해도 판단이 어긋나지 않게 하려는 것이에요. `OptimizeNonSkippingGroups`와 `PausableComposition` 표시는 2.6.0에서 사라질 예정이에요.

> [!note]- 🔎 이 노트에서 확인한 방법
> Kotlin 2.5.0의 Compose 플러그인으로 컴파일하고 보고서와 `javap` 출력을 읽었어요. 다시 실행된 것은 Compose 런타임 1.13.1에서 셌어요. 더 옛 버전의 `List` 비교는 돌려 보지 않았어요. 출시 빌드의 R8도 거치지 않았어요.

## 11. 확인 문제

1. `data class Seat(val row: Int, val tags: Set<String>)`는 보고서에 어떻게 나올까요?
2. `ViewModel`이 1초마다 내용이 같은 `Board`를 새로 만들어 내보내요. `ShowBoard`는 다시 실행될까요? 무엇부터 고칠까요?
3. `ShowMenu(Menu("라테", 4500))`처럼 안 바뀌는 값만 적었어요. 견주기는 할까요?
4. 코틀린을 2.5.0으로 올렸어요. Compose 플러그인은 무엇으로 맞출까요?

> [!example]- 🧩 정답과 해설
> 1. `Board`처럼 `runtime`이에요. `Set`도 인터페이스라 정하지 못해요.
> 2. 다시 실행돼요. `===`로 견주는데 새 객체예요. 내용이 같으면 앞의 객체를 다시 내보내게 고쳐요. `StateFlow`는 `equals`가 같으면 내보내지 않으니 이미 막아 줄 때도 많아요.
> 3. 안 해요. 안 바뀌는 값이라고 표시해서 넘기면 견주는 일도 건너뛰어요.
> 4. 2.5.0이에요. 같은 버전을 적어요.

## 12. 핵심 정리

Compose 컴파일러는 컴포저블에 공책과 표시를 받는 매개변수를 더하고, 값을 견줘 건너뛰는 줄과 다시 부르는 방법을 붙여요. 안정한 값은 `equals`로, 불안정한 값은 같은 객체인지로 견줘요.

대부분은 신경 쓰지 않아도 돼요. 버벅이면 보고서로 까닭을 찾고, 새 객체를 덜 만드는 것부터 해요. 안정하다고 약속하는 것은 작은 클래스에만 써요.

## 이 개념이 쓰이는 코틀린 노트

- [[59-10_Compose_재구성_최적화]] — 재고 줄이기
- [[59-13_AGP와_코틀린]] — 플러그인을 켜는 빌드 파일
- [[50-02_코틀린_스택_트레이스_읽기]] — 바뀐 함수의 오류 읽기
