---
id: "14-03"
title: 명시적 backing field
part: "[[14-00_프로퍼티·규약·위임_지도]]"
type: concept
level: 2
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[14-01_프로퍼티와_접근자]]"
  - "[[13-03_가시성_변경자와_모듈]]"
related:
  - "[[18-01_컬렉션_계층과_읽기_전용]]"
  - "[[30-02_StateFlow]]"
aliases: [명시적 backing field, explicit backing field, 명시적 뒷받침 필드, backing property, 뒷받침 프로퍼티]
examples:
  - _examples/core/src/commonMain/kotlin/core/delegation/ExplicitBackingFields.kt
  - _examples/core/src/compileErrors/kotlin/core/delegation/BackingFieldRules.kt
sources:
  - kotlin-docs:properties
  - kotlin-docs:whatsnew23
  - kotlin-docs:whatsnew24
checked_kotlin: "2.4.21"
checked_on: 2026-12-23
status: review
tags: [kotlin/properties]
---

# 14-03. 명시적 backing field — 안에서는 고치고 밖에서는 읽기만

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[14-02_const와_최상위_프로퍼티|const와 최상위 프로퍼티]]까지, 프로퍼티의 타입은 하나였어요.
> **이 노트**는 밖에 보이는 타입과 안에 저장된 타입을 **다르게** 하는 문법이에요. Kotlin 2.4.0부터 안정 기능이에요.
> **다음**은 `+`나 `[]`를 우리 타입에 붙이는 [[14-04_연산자_오버로딩_규약|연산자 오버로딩 규약]]이에요.
>
> 이 노트의 목표
> 1. `_items`와 `items`를 두 번 적던 까닭을 설명할 수 있어요.
> 2. `field = …`로 한 번에 적을 수 있어요.
> 3. 이 문법이 지켜 주는 것과 지켜 주지 못하는 것을 구별할 수 있어요.
>
> 읽는 시간 약 15분 · 회독 레벨 2

## 1. 왜 필요할까

장바구니 안에서는 물건을 더해야 하니 `MutableList`가 필요해요. 밖에는 읽기만 되는 `List`로 보여 주고 싶어요. 프로퍼티의 타입은 하나라서, 지금까지는 프로퍼티를 **둘** 만들었어요.

```kotlin title="ExplicitBackingFields.kt" snippet="_examples/core/src/commonMain/kotlin/core/delegation/ExplicitBackingFields.kt#before"
class OldCart {
    private val _items = mutableListOf<String>()            // 안에서 쓰는 이름
    val items: List<String> get() = _items                  // 밖에 보이는 이름

    fun add(item: String) {
        _items += item
    }
}
```

프로퍼티가 다섯 개면 열 줄이 되고, 안에서 `_items`와 `items` 중 무엇을 써야 할지 매번 헷갈려요.

## 2. 직관

가게의 **진열창**이에요. 밖에서는 유리 너머로 보기만 하고, 안의 직원은 문을 열고 물건을 넣어요. 물건은 한 벌이에요. 예전에는 "직원용 진열장"과 "손님용 진열장"에 이름을 따로 붙였다면, 이제는 진열장 하나에 **유리**만 끼워요.

## 3. 정확한 정의

프로퍼티 아래에 `field = 초기값`을 적으면, 저장되는 자리의 타입을 프로퍼티의 타입과 다르게 정해요. 이것이 **명시적 backing field**예요.

| 보는 곳 | 보이는 타입 |
|---|---|
| 클래스 밖 | 프로퍼티의 타입 (`List<String>`) |
| 클래스 안 | 저장된 타입 (`MutableList<String>`) |

> [!quote] 📜 명세 — [공식 문서 · 프로퍼티](https://kotlinlang.org/docs/properties.html#explicit-backing-fields)
> 명시적 backing field를 쓰려면 프로퍼티가 커스텀 게터를 갖지 않고, `val`이고, `open`이 아니고, 위임 프로퍼티나 컴파일 타임 상수가 아니어야 해요. 저장하는 타입은 프로퍼티 타입의 서브타입이어야 하고, 가시성은 `private`이에요.

> [!tip] 🧩 비유가 깨지는 지점
> 진열창의 유리는 깨지 않는 한 못 넘어가요. 이 문법의 유리는 **타입으로만** 막아요. `cart.items as MutableList<String>`으로 되돌리면 밖에서도 고칠 수 있어요. 실수는 막지만 작정한 사람은 못 막아요.

## 4. 가장 작은 예제

```kotlin title="ExplicitBackingFields.kt" snippet="_examples/core/src/commonMain/kotlin/core/delegation/ExplicitBackingFields.kt#after"
class Cart {
    val items: List<String>
        field = mutableListOf<String>()                     // 밖에는 List, 안에서는 MutableList

    fun add(item: String) {
        items.add(item)
    }
}
```

1절과 하는 일이 같아요. 이름이 하나로 줄었고, 클래스 안에서 `items.add(…)`를 바로 불러요.

## 5. 실행 과정 따라가기

**① 밖에서는 막혀요.**

```kotlin title="BackingFieldRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/delegation/BackingFieldRules.kt#backing-field-rules"
class Cart {
    val items: List<String>
        field = mutableListOf<String>()
}

class Wrong {
    var changing: List<String> // ❌ 컴파일 오류(VAR_PROPERTY_WITH_EXPLICIT_BACKING_FIELD)
        field = mutableListOf<String>()
}

fun outside(cart: Cart) {
    cart.items.add("사과") // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
}
```

- 밖에서 `add`를 부르면 `Unresolved reference 'add' on receiver of type 'List<String>'.`이에요. 밖에서 본 타입은 `List`니까요.
- `var`에는 못 써요. `Only 'val' properties with explicit backing fields are supported.`

**② 받아 둔 목록은 함께 바뀌어요.**

```kotlin title="ExplicitBackingFields.kt" snippet="_examples/core/src/commonMain/kotlin/core/delegation/ExplicitBackingFields.kt#same-object"
fun sameObject(): List<List<String>> {
    val cart = Cart()
    cart.add("사과")
    val seen = cart.items
    val copied = cart.items.toList()
    cart.add("배")
    return listOf(seen, copied)
}
```

`[[사과, 배], [사과]]`예요. `seen`은 진열창 너머의 **같은 목록**이라 배가 늘어난 것이 보여요. `copied`는 그때 찍은 사진이에요.

## 6. 내부에서는

**필드는 하나뿐이에요.** JVM에서 확인하면 `Cart`의 필드는 `items` 하나예요. 목록이 아닌 예가 차이를 더 잘 보여 줘요.

```kotlin title="ExplicitBackingFields.kt" snippet="_examples/core/src/commonMain/kotlin/core/delegation/ExplicitBackingFields.kt#observable"
interface Reading {
    val current: Int
}

class MutableReading(override var current: Int) : Reading

class Sensor {
    val reading: Reading
        field = MutableReading(0)

    fun measure(value: Int) {
        reading.current = value                             // 클래스 안에서는 MutableReading으로 보인다
    }
}
```

필드 `reading`의 타입은 `MutableReading`이고, 게터 `getReading()`이 돌려주는 타입은 `Reading`이에요. 같은 객체를 좁은 타입으로 내보낼 뿐, 감싸거나 복사하지 않아요.

클래스 안에서 `reading.current = value`가 되는 것은 컴파일러가 "여기서 이 프로퍼티는 사실 `MutableReading`"임을 알고 [[11-04_스마트_캐스트|스마트 캐스트]]하기 때문이에요.

## 7. 다른 개념과의 관계

- **[[30-02_StateFlow|`StateFlow`]]**: `MutableStateFlow`를 안에 두고 `StateFlow`로 보여 주는 화면 코드에서 가장 많이 쓰여요.
- **[[18-01_컬렉션_계층과_읽기_전용|읽기 전용 컬렉션]]**: `List`가 "못 바꾸는 목록"이 아니라 "바꾸는 함수가 안 보이는 목록"인 까닭이에요.
- **[[14-01_프로퍼티와_접근자|접근자]]**: 게터에서 `field`를 쓰던 것의 다음 단계예요.

## 8. 실전 판단 기준과 대안

| 하고 싶은 일 | 선택 |
|---|---|
| 안에서는 가변, 밖에서는 읽기 전용(같은 객체) | 명시적 backing field |
| 내보낼 때 정렬하거나 복사 | `private val _users`와 `val users get() = _users.sorted()` |
| 값 자체를 밖에서 못 바꾸게 | `var x … private set` |
| 하위 클래스가 바꿔야 함(`open`) | 프로퍼티 둘로 나누기 |

`_이름` 방식은 여전히 맞는 코드예요. 게터에서 무언가를 해야 하면 그 방식만 돼요.

> [!note] 🕰️ 버전 (Kotlin 2.3.0 실험 → 2.4.0 안정)
> Kotlin 2.3.0에서 옵션을 켜야 쓰는 실험 기능으로 나왔고, [2.4.0에서 안정 기능](https://kotlinlang.org/docs/whatsnew24.html#stable-features)이 됐어요. 그보다 낮은 버전을 쓰는 프로젝트라면 `_이름` 방식을 써요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "이제 밖에서 바꿀 방법이 없다."** 캐스트로 되돌릴 수 있고, 안에서 바뀐 것은 밖에서 보여요. 진짜로 고정하려면 `toList()`로 복사해요.

**오해 2 — "하위 클래스에서도 가변 타입으로 보인다."** 저장 타입은 `private`이에요. 그 클래스 안에서만 보여요.

> [!warning] ⚠️ 함정
> **게터를 함께 적을 수 없어요.** 정렬해서 내보내려고 `get() = field.toList()`를 붙이면 `properties with explicit backing fields cannot have accessors.`라는 오류가 나요. "저장은 가변, 내보낼 때는 복사"가 필요하면 프로퍼티 둘로 나눠요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 복사가 없어서 가벼워요. 반대로 말하면, 받은 쪽이 훑는 동안 안에서 바뀌면 JVM에서 `ConcurrentModificationException`이 날 수 있어요.
- **안전성**: 여러 스레드가 함께 보는 목록이라면 읽기 전용 타입만으로는 부족해요. 바뀌지 않는 목록을 통째로 갈아 끼우는 방법을 봐요([[20-04_불변성_전략|불변성 전략]]).
- **유지보수**: 한 프로젝트에서 두 방식을 섞으면 읽는 사람이 헷갈려요. 새 코드의 기준을 정하고, 옛 코드는 고칠 일이 있을 때 옮겨요.

## 11. 확인 문제

1. `val names: List<String>` 아래에 `field = arrayListOf<String>()`이라고 적어도 될까요?
2. `val size: Int` 아래에 `field = "글자"`라고 적으면 어떨까요?
3. 화면에 보여 줄 목록을 "내보낸 순간의 모습"으로 고정하려면 어떻게 할까요?

> [!example]- 🧩 정답과 해설
> 1. 돼요. `ArrayList`는 `List`의 서브타입이에요. 안에서는 `ArrayList`로 보여요.
> 2. 안 돼요. 저장 타입은 프로퍼티 타입의 서브타입이어야 해요. `String`은 `Int`가 아니에요.
> 3. `private val _names = mutableListOf<String>()`과 `val names: List<String> get() = _names.toList()`로 나눠요.

## 12. 핵심 정리

명시적 backing field는 프로퍼티 하나에 밖에서 볼 타입과 안에서 쓸 타입을 따로 정하는 문법이에요. `_items`와 `items`를 짝지어 적던 일이 `field = mutableListOf()` 한 줄로 줄어요. 저장된 객체는 하나라서 안에서 바꾼 것이 밖에서도 보이고, 캐스트로 되돌리는 것은 막지 못해요. `val`에만 쓸 수 있고 커스텀 게터와 함께 쓸 수 없어요. 내보낼 때 복사하거나 다듬어야 하면 예전처럼 프로퍼티를 둘로 나눠요.

## 이 개념이 쓰이는 코틀린 노트

- [[30-02_StateFlow]] — 화면 상태를 읽기 전용으로 내보내기
- [[18-01_컬렉션_계층과_읽기_전용]] — `List`와 `MutableList`의 관계
- [[20-04_불변성_전략]] — 정말로 바뀌지 않게 하기
