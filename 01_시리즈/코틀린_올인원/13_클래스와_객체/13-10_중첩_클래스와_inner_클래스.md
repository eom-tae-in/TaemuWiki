---
id: "13-10"
title: 중첩 클래스와 inner 클래스
part: "[[13-00_클래스와_객체_지도]]"
type: concept
level: 2
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[13-01_클래스와_생성자]]"
  - "[[02-03_객체_수명과_가비지_컬렉션]]"
related:
  - "[[13-09_object와_companion_object]]"
  - "[[12-06_클로저]]"
aliases: [중첩 클래스, nested class, inner 클래스, inner class, 내부 클래스, 외부 참조, 한정된 this]
examples:
  - _examples/core/src/commonMain/kotlin/core/classes/NestedInner.kt
  - _examples/core/src/compileErrors/kotlin/core/classes/NestedRules.kt
sources:
  - kotlin-docs:nested-classes
checked_kotlin: "2.4.21"
checked_on: 2026-12-23
status: review
tags: [kotlin/classes]
---

# 13-10. 중첩 클래스와 inner 클래스 — 안에 있다고 다 아는 사이는 아니다

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[13-09_object와_companion_object|object와 companion object]]에서 클래스 안에 객체를 뒀어요.
> **이 노트**는 클래스 안에 **클래스**를 두는 두 방법을 비교해요. 차이는 바깥 객체를 붙잡느냐예요.
> **다음**은 값 하나를 가볍게 감싸는 [[13-11_value_class|value class]]예요.
>
> 이 노트의 목표
> 1. 중첩 클래스와 `inner` 클래스를 만드는 법과 차이를 말할 수 있어요.
> 2. `this@바깥`으로 어느 객체인지 고를 수 있어요.
> 3. `inner`가 메모리를 오래 붙잡는 상황을 알아볼 수 있어요.
>
> 읽는 시간 약 15분 · 회독 레벨 2

## 1. 왜 필요할까

영수증(`Bill`)에는 줄(`Line`)이 있어요. `Line`이라는 이름은 너무 흔해서 밖에 두면 "무슨 줄?"이 돼요. `Bill` 안에 두면 `Bill.Line`이라 분명해요. 그런데 어떤 것은 이름만 안에 있으면 되고, 어떤 것은 바깥 객체의 자료까지 써야 해요. 둘을 구별하지 않으면, 필요 없는 바깥 객체를 끌고 다니다가 메모리가 새요.

## 2. 직관

- **중첩 클래스** — 회사 이름이 찍힌 **명함**이에요. 회사 것이라고 적혀 있을 뿐, 회사 문을 열 수는 없어요.
- **`inner` 클래스** — 회사 문에 줄로 묶인 **사원증**이에요. 안의 자료를 볼 수 있지만, 이 사원증이 남아 있는 한 회사도 문을 닫지 못해요.

## 3. 정확한 정의

| | 중첩 클래스 `class Line` | `inner class Cursor` |
|---|---|---|
| 바깥 객체 | 필요 없어요 | 꼭 있어야 해요 |
| 만드는 법 | `Bill.Line("라테", 4_500)` | `shelf.Cursor()` |
| 바깥의 프로퍼티 | 못 봐요 | `private`까지 볼 수 있어요 |
| 바깥을 붙잡나 | 아니요 | 네 |

`inner` 안에서 `this`는 안쪽 객체, `this@Outer`는 바깥 객체예요. 이런 모양을 **한정된 `this`** 라고 해요.

> [!quote] 📜 명세 — [공식 문서 · 중첩 클래스와 내부 클래스](https://kotlinlang.org/docs/nested-classes.html)
> `inner`로 표시한 중첩 클래스는 바깥 클래스의 멤버에 접근할 수 있고, 바깥 클래스의 객체에 대한 참조를 가져요. 인터페이스 안에 클래스를, 클래스 안에 인터페이스를 넣는 것도 돼요.

> [!tip] 🧩 비유가 깨지는 지점
> 명함은 회사가 없어지면 쓸모없어져요. 중첩 클래스의 객체는 바깥 객체가 **한 번도 만들어지지 않아도** 멀쩡해요. `Bill` 없이 `Bill.Line`만 백 개 만들 수 있어요.

## 4. 가장 작은 예제

```kotlin title="NestedInner.kt" snippet="_examples/core/src/commonMain/kotlin/core/classes/NestedInner.kt#nested"
class Bill(val id: Int, private val lines: List<Line>) {
    class Line(val menu: String, val price: Int)             // 바깥 객체와 상관없이 만든다

    val total: Int get() = lines.sumOf { it.price }
}
```

`Line`을 먼저 만들어 `Bill`에 넣어요. `Line`은 자기가 어느 `Bill`에 있는지 몰라요. 알 필요도 없고요.

## 5. 실행 과정 따라가기

**① 바깥이 필요한 경우예요.**

```kotlin title="NestedInner.kt" snippet="_examples/core/src/commonMain/kotlin/core/classes/NestedInner.kt#inner"
class Shelf(private val label: String) {
    private val books = mutableListOf<String>()

    inner class Cursor {
        private var index = 0
        fun next(): String? = books.getOrNull(index++)?.let { "$label: $it" }   // 바깥의 books와 label을 쓴다
    }

    fun add(title: String): Shelf {
        books += title
        return this
    }
}
```

"소설" 책장에 봄과 여름을 꽂고 `Cursor()`로 세 번 넘기면 `소설: 봄`, `소설: 여름`, `null`이에요. `Cursor`마다 자기 위치(`index`)는 따로 갖고, 책(`books`)은 함께 봐요.

**② 섞어 쓰면 막혀요.**

```kotlin title="NestedRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/classes/NestedRules.kt#nested-rules"
class Shelf(private val label: String) {
    class Card {
        fun text(): String = label // ❌ 컴파일 오류(INACCESSIBLE_OUTER_CLASS_RECEIVER)
    }
    inner class Cursor
}

val cursor = Shelf.Cursor() // ❌ 컴파일 오류(INNER_CLASS_CONSTRUCTOR_NO_RECEIVER)
```

- `Card`는 `inner`가 아니라서 `label`을 못 봐요. `Outer class 'class Shelf : Any' of non-inner class cannot be used as receiver.`
- `Shelf.Cursor()`는 어느 책장인지 없어서 안 돼요. `shelf.Cursor()`라고 불러요.

**③ 이름이 겹치면 고를 수 있어요.**

```kotlin title="NestedInner.kt" snippet="_examples/core/src/commonMain/kotlin/core/classes/NestedInner.kt#qualified-this"
class Outer(val name: String) {
    inner class Inner(val name: String) {
        fun names(): List<String> = listOf(name, this.name, this@Outer.name)
    }
}
```

`Outer("밖").Inner("안").names()`는 `[안, 안, 밖]`이에요. 그냥 `name`은 가장 안쪽의 것이에요.

## 6. 내부에서는

**`inner`에는 보이지 않는 프로퍼티가 하나 있어요.** 두 클래스를 견줘 봐요.

```kotlin title="NestedInner.kt" snippet="_examples/core/src/commonMain/kotlin/core/classes/NestedInner.kt#state-holder"
class Page(val text: String) {
    inner class Heavy { val length: Int get() = text.length }          // Page를 통째로 붙잡는다
    class Light(val length: Int)                                       // 필요한 값만 갖는다

    fun light(): Light = Light(text.length)
}
```

JVM으로 컴파일한 결과를 `javap -p`로 보면 이래요.

```text fragment
Page$Heavy   final core.classes.Page this$0;
Page$Light   private final int length;
```

`Heavy`는 `Page`를 가리키는 `this$0`를 갖고 있어요. `Heavy` 하나가 살아 있으면 `Page`와 그 안의 긴 글도 살아 있어요. `Light`는 숫자 하나만 가졌으니 `Page`는 언제든 치워질 수 있어요.

## 7. 다른 개념과의 관계

- **[[12-06_클로저|클로저]]**: 람다와 객체 식도 바깥 것을 쓰면 붙잡아요. `inner`는 그것을 클래스로 한 거예요.
- **[[02-03_객체_수명과_가비지_컬렉션|객체 수명]]**: 가리키는 것이 남아 있으면 치워지지 않는다는 규칙이 누수의 원인이에요.
- **[[13-08_sealed_클래스와_닫힌_계층|sealed 계층]]**: 종류를 중첩 클래스로 적는 대표적인 예예요.

## 8. 실전 판단 기준과 대안

| 물음 | 선택 |
|---|---|
| 이름만 바깥에 속하면 되나? | 중첩 클래스 |
| 바깥의 값 한두 개만 필요한가? | 중첩 클래스에 생성자로 넘겨요 |
| 바깥의 **바뀌는** 상태를 계속 봐야 하고, 바깥보다 오래 살지 않나? | `inner` |
| 여러 곳에서 쓰나? | 최상위 클래스로 꺼내요 |

기본은 중첩 클래스예요. 자바는 반대로 아무것도 안 적으면 바깥을 붙잡고, `static`을 적어야 떨어져요. 자바 코드를 옮길 때 확인해요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "안에 있으니 바깥 것을 쓸 수 있다."** `inner`가 있어야 해요. 중첩은 이름을 정리하는 일이에요.

**오해 2 — "바깥은 안쪽의 `private`을 볼 수 있다."** 자바와 달리 코틀린에서는 못 봐요. 안쪽에서 바깥의 `private`을 보는 것만 돼요.

> [!warning] ⚠️ 함정
> **화면 안의 `inner` 클래스를 오래 사는 곳에 등록하면 화면이 통째로 남아요.** 안드로이드 화면에 `inner class Handler`를 만들어 앱 전체의 알림 목록에 넣고 빼지 않으면, 화면을 닫아도 화면과 그 안의 그림이 메모리에 남아요. 화면을 열 때마다 하나씩 쌓여요. 뗄 때를 정하거나, 필요한 값만 넘긴 중첩 클래스로 바꿔요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: `inner` 객체를 많이 만들면 하나마다 참조 한 칸이 더 들어요. 만 개의 줄(`Line`)이라면 중첩으로 둬요.
- **안전성**: `inner`는 바깥의 `private` 상태를 바꿀 수 있어요. 누가 바꾸는지 추적하기 어려워지니 좁게 써요.
- **유지보수**: 두 단계 넘게 겹치면 `this@…`가 늘고 읽기 어려워요. 꺼낼 때예요.

## 11. 확인 문제

1. `Bill.Line` 안에서 `total`을 쓸 수 있을까요?
2. `Page`에 긴 글이 있고 `Heavy` 객체 하나를 전역 목록에 넣었어요. `Page`를 가리키던 변수를 모두 없애면 글은 치워질까요?
3. 연결 리스트의 `Node`는 중첩과 `inner` 중 무엇이 알맞을까요?

> [!example]- 🧩 정답과 해설
> 1. 못 써요. `inner`가 아니라서 어느 `Bill`인지 몰라요.
> 2. 안 치워져요. 전역 목록 → `Heavy` → `this$0` → `Page`로 이어져 있어요.
> 3. 중첩이에요. `Node`는 값과 다음 `Node`만 알면 돼요. `inner`로 하면 노드마다 리스트를 가리키는 참조가 하나씩 더 붙어요.

## 12. 핵심 정리

클래스 안에 적은 클래스는 기본이 중첩 클래스이고, 이름만 바깥에 속할 뿐 바깥 객체를 몰라요. `inner`를 붙이면 바깥 객체를 붙잡아 그 상태를 쓸 수 있고, 만들 때도 바깥 객체가 있어야 해요. 이름이 겹치면 `this@바깥`으로 골라요. 붙잡은 바깥은 안쪽이 살아 있는 동안 치워지지 않으니, 오래 사는 곳에 넣을 때 조심해요. 값 한두 개면 충분할 때는 중첩 클래스에 생성자로 넘겨요.

## 이 개념이 쓰이는 코틀린 노트

- [[13-08_sealed_클래스와_닫힌_계층]] — 종류를 안에 적기
- [[02-03_객체_수명과_가비지_컬렉션]] — 붙잡힌 객체가 남는 이유
- [[13-09_object와_companion_object]] — 안에 두는 객체
