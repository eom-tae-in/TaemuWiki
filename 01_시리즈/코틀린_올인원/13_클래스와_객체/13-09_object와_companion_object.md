---
id: "13-09"
title: object와 companion object
part: "[[13-00_클래스와_객체_지도]]"
type: concept
level: 2
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[13-01_클래스와_생성자]]"
  - "[[13-05_인터페이스와_기본_구현]]"
related:
  - "[[13-08_sealed_클래스와_닫힌_계층]]"
  - "[[12-09_fun_interface와_SAM_변환]]"
  - "[[14-02_const와_최상위_프로퍼티]]"
aliases: [object, 객체 선언, object declaration, 싱글턴, singleton, companion object, 동반 객체, 객체 식, object expression, 익명 객체, data object]
examples:
  - _examples/core/src/commonMain/kotlin/core/classes/Objects.kt
  - _examples/core/src/compileErrors/kotlin/core/classes/ObjectRules.kt
sources:
  - kotlin-docs:object-declarations
checked_kotlin: "2.4.21"
checked_on: 2026-12-23
status: review
tags: [kotlin/classes]
---

# 13-09. object와 companion object — 틀 없이 바로 만드는 객체

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[13-08_sealed_클래스와_닫힌_계층|sealed 클래스와 닫힌 계층]]에서 `data object Cash`를 썼어요.
> **이 노트**는 클래스와 객체를 한꺼번에 만드는 `object`의 세 가지 모습을 정리해요.
> **다음**은 클래스 안에 클래스를 두는 [[13-10_중첩_클래스와_inner_클래스|중첩 클래스와 inner 클래스]]예요.
>
> 이 노트의 목표
> 1. 객체 선언, `companion object`, 객체 식을 구별할 수 있어요.
> 2. 저마다 언제 만들어지는지 말할 수 있어요.
> 3. 싱글턴에 상태를 두면 생기는 문제를 피할 수 있어요.
>
> 읽는 시간 약 25분 · 회독 레벨 2

## 1. 왜 필요할까

영수증 번호를 매기는 기계는 가게에 **하나**여야 해요. 둘이면 번호가 겹쳐요. 클래스로 만들면 누군가 또 만들 수 있어요. 한편 "이번 한 번만 쓸 클릭 처리기"를 위해 이름을 짓고 클래스를 만들기는 번거로워요. 두 경우 모두, 틀(클래스)을 여러 번 쓸 생각이 없어요. 객체 하나면 돼요.

## 2. 직관

- **객체 선언** — 동네에 하나뿐인 **우체국**. 이름을 부르면 누구나 같은 곳에 가요.
- **`companion object`** — 클래스마다 하나씩 딸린 **안내 데스크**. 회원증을 만들기 전에도 물어볼 수 있어요.
- **객체 식** — 그 자리에서 쓰고 버리는 **종이컵**. 이름이 없고, 쓸 때마다 새것이에요.

## 3. 정확한 정의

| 모습 | 적는 법 | 몇 개 | 언제 만들어지나 |
|---|---|---|---|
| **객체 선언** | `object Catalog { … }` | 하나 | 처음 쓸 때 |
| **동반 객체** | `class User { companion object { … } }` | 클래스마다 하나 | 클래스가 준비될 때 |
| **객체 식** | `object : ClickListener { … }` | 실행할 때마다 새로 | 그 줄이 실행될 때 바로 |

`data object`는 객체 선언에 읽기 좋은 `toString`과 알맞은 `equals`, `hashCode`를 더한 것이에요.

> [!quote] 📜 명세 — [공식 문서 · 객체 선언과 객체 식](https://kotlinlang.org/docs/object-declarations.html)
> 객체 선언의 초기화는 처음 접근할 때 하고 스레드에 안전해요. 동반 객체는 자바의 정적 초기화처럼 대응하는 클래스가 로드될 때 초기화돼요. 객체 식은 쓰인 자리에서 바로 실행되고 초기화돼요. 객체 선언은 함수 안에 둘 수 없지만 다른 객체 선언이나 `inner`가 아닌 클래스 안에는 둘 수 있어요.

> [!tip] 🧩 비유가 깨지는 지점
> 안내 데스크 직원은 회원의 얼굴을 알아요. `companion object`는 **개별 객체를 몰라요.** 클래스에 딸렸을 뿐 어느 회원의 것도 아니라서, `name`을 물으면 "누구의 이름이요?"가 돼요.

## 4. 가장 작은 예제

```kotlin title="Objects.kt" snippet="_examples/core/src/commonMain/kotlin/core/classes/Objects.kt#singleton"
object ReceiptNumbers {
    private var last = 0
    fun next(): Int {
        last += 1
        return last
    }
}
```

`ReceiptNumbers.next()`를 어디서 부르든 같은 객체의 번호가 이어져요. 괄호 없이 이름이 곧 객체예요.

## 5. 실행 과정 따라가기

**① 처음 쓰는 순간 만들어져요.**

```kotlin title="Objects.kt" snippet="_examples/core/src/commonMain/kotlin/core/classes/Objects.kt#first-access"
val objectLog = mutableListOf<String>()

object Catalog {
    init { objectLog += "Catalog 준비" }
    val menus = listOf("라테", "모카")
}

fun firstAccess(): List<String> {
    objectLog += "시작"
    val count = Catalog.menus.size                          // 처음 쓰는 순간 만들어진다
    objectLog += "메뉴 $count"
    objectLog += "다시 ${Catalog.menus.first()}"             // 두 번째는 만들지 않는다
    return objectLog
}
```

기록은 `[시작, Catalog 준비, 메뉴 2, 다시 라테]`예요. `시작`이 먼저이고, 두 번째로 쓸 때는 준비가 다시 없어요.

**② 클래스에 딸린 자리예요.**

```kotlin title="Objects.kt" snippet="_examples/core/src/commonMain/kotlin/core/classes/Objects.kt#companion"
class User private constructor(val id: Int, val name: String) {
    companion object {
        const val MAX_NAME = 10
        private var nextId = 1

        fun create(name: String): User = User(nextId++, name.take(MAX_NAME))
    }
}
```

`User.create("하람")`처럼 **클래스 이름으로** 불러요. 생성자가 `private`이라 이 길로만 만들 수 있어요. 동반 객체는 자기 클래스의 `private` 생성자를 부를 수 있어요.

**③ 헷갈리면 이런 오류가 나요.**

```kotlin title="ObjectRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/classes/ObjectRules.kt#object-rules"
object Settings {
    val theme = "어둡게"
}

class Profile(val name: String) {
    companion object {
        fun shout(): String = name.uppercase() // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
    }
}

val another = Settings() // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
fun size() = object { val width = 3 }
val width = size().width // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
```

- `shout`에는 `name`이 없어요. 어느 `Profile`인지 모르니까요.
- `Settings()`는 새로 만들 수 없어요. 이름 그대로 써요.
- `size()`는 공개된 함수라서 이름 없는 타입 대신 `Any`를 돌려줘요. 그래서 `width`가 안 보여요.

## 6. 내부에서는

**동반 객체도 진짜 객체예요.** 자바의 `static`처럼 보이지만, 인터페이스를 구현하고 인자로 넘길 수 있어요.

```kotlin title="Objects.kt" snippet="_examples/core/src/commonMain/kotlin/core/classes/Objects.kt#companion-is-object"
interface Parser<T> {
    fun parse(text: String): T?
}

class Color(val rgb: Int) {
    companion object : Parser<Color> {
        override fun parse(text: String): Color? = text.removePrefix("#").toIntOrNull(16)?.let(::Color)
    }
}

fun <T> parseAll(texts: List<String>, parser: Parser<T>): List<T> = texts.mapNotNull(parser::parse)

fun companionAsValue(): List<Int> = parseAll(listOf("#ff0000", "빨강", "#0000ff"), Color).map { it.rgb }
```

`parseAll(…, Color)`에서 `Color`는 클래스가 아니라 **동반 객체**를 가리켜요. 결과에서 `빨강`은 읽지 못해 빠졌어요.

**객체 식은 주변의 변수를 붙잡아요.**

```kotlin title="Objects.kt" snippet="_examples/core/src/commonMain/kotlin/core/classes/Objects.kt#object-expression"
interface ClickListener {
    fun onClick(x: Int)
    fun onDoubleClick(x: Int) {}
}

fun objectExpression(): List<String> {
    val log = mutableListOf<String>()
    val listener = object : ClickListener {
        private var count = 0
        override fun onClick(x: Int) {
            count += 1
            log += "${count}번째 클릭 $x"
        }
    }
    listener.onClick(10)
    listener.onClick(20)
    listener.onDoubleClick(0)
    return log
}

fun localShape(): Int {
    val size = object {                                     // 이름 없는 묶음
        val width = 3
        val height = 4
    }
    return size.width * size.height
}
```

`listener`는 자기 상태 `count`를 갖고, 바깥의 `log`도 써요. 함수가 둘이고 상태도 있어서 람다로는 쓰기 어려운 경우예요. `localShape`의 `size`는 상위 타입도 이름도 없는 묶음이라 **그 함수 안에서만** `width`를 꺼낼 수 있어요.

**`object`와 `data object`의 차이예요.**

```kotlin title="Objects.kt" snippet="_examples/core/src/commonMain/kotlin/core/classes/Objects.kt#data-object"
object PlainEnd
data object End
```

`End`를 출력하면 `End`예요. `PlainEnd`는 JVM에서 `core.classes.PlainEnd@…`처럼 나와요. sealed 계층의 자료 없는 종류에는 `data object`가 좋아요.

> [!note] 🖥️ JVM에서는 — [공식 문서 · 객체 선언과 객체 식](https://kotlinlang.org/docs/object-declarations.html)
> 동반 객체의 멤버는 정적 메서드가 아니라 `User.Companion`이라는 객체의 메서드예요. 자바에서 `User.create(…)`로 부르게 하려면 `@JvmStatic`을 붙여요.

## 7. 다른 개념과의 관계

- **[[12-09_fun_interface와_SAM_변환|SAM 변환]]**: 추상 함수가 하나뿐이면 객체 식 대신 람다로 짧게 써요.
- **[[14-02_const와_최상위_프로퍼티|`const`와 최상위 프로퍼티]]**: 상수를 동반 객체에 둘지 파일에 둘지 정해요.
- **[[16-01_확장_함수|확장 함수]]**: 동반 객체가 있는 클래스에는 `User.Companion`에 확장을 더할 수 있어요.

## 8. 실전 판단 기준과 대안

| 상황 | 선택 |
|---|---|
| 상태 없는 도우미 함수 묶음 | 최상위 함수. `object`가 필요 없어요 |
| 상태 없이 인터페이스를 구현한 하나 | `object` |
| 감춘 생성자로 객체 만들기, 클래스에 딸린 상수 | `companion object` |
| 함수가 둘 이상인 일회용 구현 | 객체 식 |
| 함수가 하나인 일회용 구현 | 람다 |
| 데이터베이스 연결, 설정, 로그인 정보 | 보통 클래스로 만들고 **건네줘요** |

## 9. 흔한 오해와 실패 사례

**오해 1 — "`companion object`는 `static`이다."** 쓰는 모양은 비슷하지만 객체예요. 그래서 상속받고, 넘기고, 확장할 수 있어요.

**오해 2 — "`object`는 스레드에 안전하다."** 안전한 것은 **만드는 순간**뿐이에요. `ReceiptNumbers.next()`를 두 스레드가 함께 부르면 번호가 겹칠 수 있어요. [[04-05_공유_상태와_경쟁_조건|공유 상태와 경쟁 조건]]이에요.

> [!warning] ⚠️ 함정
> **`object`에 바뀌는 상태를 두면 시험이 서로 물들어요.** 첫 시험이 `ReceiptNumbers`를 5까지 올려 두면, 둘째 시험은 1이 아니라 6부터 시작해요. 따로 돌리면 되고 함께 돌리면 안 되는 시험이 이렇게 생겨요. 하나만 있어야 한다면 `class ReceiptNumbers`로 만들고, 프로그램을 시작할 때 **한 번만 만들어 건네주는** 방법이 나아요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 객체 식은 실행할 때마다 객체를 만들어요. 상태가 없고 자주 쓴다면 `object`로 하나만 둬요.
- **안전성**: 객체 식과 람다는 바깥을 붙잡아요. 오래 사는 곳에 등록했다면 뗄 때를 정해요. [[13-10_중첩_클래스와_inner_클래스|13-10]]에서 이어져요.
- **유지보수**: 어디서나 부를 수 있다는 것은 누가 바꿨는지 찾기 어렵다는 뜻이에요. 전역 상태는 되도록 적게 둬요.

## 11. 확인 문제

1. `object`에는 왜 생성자 매개변수를 적을 수 없을까요?
2. `class User`의 동반 객체에서 새 회원을 만드는 함수와, 그냥 최상위 함수 `createUser`는 무엇이 다를까요?
3. `val a = object { }`와 `val b = object { }`는 같은 객체일까요?

> [!example]- 🧩 정답과 해설
> 1. 부르는 사람이 직접 만드는 것이 아니라 처음 쓸 때 저절로 만들어지니, 인자를 건넬 사람이 없어요.
> 2. 동반 객체는 `User`의 `private` 생성자를 부를 수 있어요. 최상위 함수는 못 불러요. 그래서 "이 길로만 만들기"를 지킬 수 있어요.
> 3. 다른 객체예요. 객체 식은 실행될 때마다 새로 만들어요. 타입도 서로 달라요.

## 12. 핵심 정리

`object`는 클래스와 객체를 한꺼번에 만들어요. 객체 선언은 하나뿐이고 처음 쓸 때 만들어지며, 동반 객체는 클래스에 딸려 클래스 이름으로 부르고, 객체 식은 그 자리에서 새로 만들어져요. 동반 객체는 개별 객체의 프로퍼티를 모르지만 감춘 생성자를 부를 수 있어서 만들기 함수를 두기 좋아요. sealed 계층의 자료 없는 종류에는 `data object`를 써요. 하나뿐인 객체에 바뀌는 상태를 두면 동시성과 시험이 어려워지니, 만들어 건네주는 방법을 먼저 생각해요.

## 이 개념이 쓰이는 코틀린 노트

- [[14-02_const와_최상위_프로퍼티]] — 상수를 어디에 둘까
- [[13-10_중첩_클래스와_inner_클래스]] — 바깥을 붙잡는 클래스
- [[40-05_자바에서_코틀린_호출하기]] — `@JvmStatic`과 `Companion`
