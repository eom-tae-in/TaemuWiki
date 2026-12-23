---
id: "13-06"
title: data class
part: "[[13-00_클래스와_객체_지도]]"
type: concept
level: 1
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[13-01_클래스와_생성자]]"
  - "[[10-06_동등성과_equals·hashCode]]"
related:
  - "[[14-05_구조_분해_선언]]"
  - "[[13-11_value_class]]"
  - "[[02-02_값과_참조]]"
aliases: [데이터 클래스, data class, copy, componentN, ConsistentCopyVisibility]
examples:
  - _examples/core/src/commonMain/kotlin/core/classes/DataClasses.kt
  - _examples/core/src/compileErrors/kotlin/core/classes/DataClassRules.kt
sources:
  - kotlin-docs:data-classes
checked_kotlin: "2.5.0"
checked_on: 2026-12-23
status: review
tags: [kotlin/classes]
---

# 13-06. data class — 내용이 곧 정체인 자료

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[13-05_인터페이스와_기본_구현|인터페이스와 기본 구현]]으로 할 수 있는 일을 약속했어요.
> **이 노트**는 반대로 **담고 있는 것**이 전부인 클래스, `data class`를 봐요. 비교와 출력, 복사를 컴파일러가 만들어 줘요.
> **다음**은 값이 몇 가지로 정해진 [[13-07_enum_class|enum class]]예요.
>
> 이 노트의 목표
> 1. `data`를 붙이면 무엇이 생기는지 말할 수 있어요.
> 2. 주 생성자 밖의 프로퍼티와 얕은 복사의 함정을 피할 수 있어요.
> 3. 규칙이 있는 자료를 `copy`로 깨뜨리지 못하게 할 수 있어요.
>
> 읽는 시간 약 25분 · 회독 레벨 1

## 1. 왜 필요할까

책 정보를 담는 클래스를 만들고 `println(book)`을 했더니 `PlainBook@1b6d3586` 같은 글자가 나와요. 내용이 같은 책 둘을 비교하면 `false`예요. `Set`에 넣으면 같은 책이 두 권이 돼요. 이것을 고치려면 `equals`, `hashCode`, `toString`을 직접 써야 하고, 프로퍼티를 하나 더할 때마다 셋을 모두 고쳐야 해요. 하나를 빠뜨리면 오류도 없이 비교가 틀려요.

## 2. 직관

- 보통 클래스의 객체는 **사람**이에요. 이름과 나이가 같아도 다른 사람이에요.
- `data class`의 객체는 **메모지**예요. 적힌 내용이 같으면 같은 메모예요. 고치고 싶으면 원본에 덧칠하지 않고, 한 줄만 바꿔 **새로 옮겨 적어요**(`copy`).

## 3. 정확한 정의

`data class Book(val title: String, val pages: Int)`에 생기는 것은 이래요.

| 생기는 것 | 하는 일 |
|---|---|
| `equals` / `hashCode` | 주 생성자의 프로퍼티가 모두 같으면 같아요 |
| `toString` | `Book(title=코틀린, pages=300)` |
| `component1()`, `component2()` | 적힌 순서대로 꺼내요. [[14-05_구조_분해_선언\|구조 분해]]가 써요 |
| `copy(…)` | 적은 것만 바꾼 새 객체를 만들어요 |

> [!quote] 📜 명세 — [공식 문서 · data 클래스](https://kotlinlang.org/docs/data-classes.html)
> 주 생성자에 매개변수가 하나 이상 있어야 하고, 모두 `val`이나 `var`여야 해요. `abstract`, `open`, `sealed`, `inner`일 수 없어요. 컴파일러는 주 생성자에 선언한 프로퍼티만 써서 함수를 만들어요. `equals`, `hashCode`, `toString`을 본문에 직접 적으면 그것을 쓰고, `componentN`과 `copy`는 직접 구현할 수 없어요.

> [!tip] 🧩 비유가 깨지는 지점
> 메모지를 옮겨 적으면 두 장은 서로 상관없어요. `copy`는 **한 겹만** 옮겨 적어요. 메모에 "냉장고 옆 상자"라고 적혀 있었다면, 새 메모도 **같은 상자**를 가리켜요. 상자 속을 바꾸면 양쪽에서 바뀐 것으로 보여요.

## 4. 가장 작은 예제

```kotlin title="DataClasses.kt" snippet="_examples/core/src/commonMain/kotlin/core/classes/DataClasses.kt#generated"
data class Book(val title: String, val pages: Int)

class PlainBook(val title: String, val pages: Int)

fun generated(): List<Any> {
    val book = Book("코틀린", 300)
    val (title, pages) = book                               // component1(), component2()
    return listOf(
        book.toString(),
        book == Book("코틀린", 300),
        PlainBook("코틀린", 300) == PlainBook("코틀린", 300),
        setOf(book, Book("코틀린", 300)).size,
        book.copy(pages = 320),
        "$title $pages",
    )
}
```

| 식 | 결과 |
|---|---|
| `book.toString()` | `Book(title=코틀린, pages=300)` |
| `book == Book("코틀린", 300)` | `true` |
| `PlainBook(…) == PlainBook(…)` | `false` |
| `setOf(…).size` | `1` |
| `book.copy(pages = 320)` | `Book(title=코틀린, pages=320)` |

## 5. 실행 과정 따라가기

**① 본문에 적은 프로퍼티는 끼지 못해요.**

```kotlin title="DataClasses.kt" snippet="_examples/core/src/commonMain/kotlin/core/classes/DataClasses.kt#body-property"
data class Photo(val file: String) {
    var likes: Int = 0                                      // 주 생성자 밖이라 비교에 안 들어간다
}

fun bodyProperty(): List<Any> {
    val first = Photo("a.png").apply { likes = 10 }
    val second = Photo("a.png").apply { likes = 99 }
    return listOf(first == second, first.toString(), first.copy().likes)
}
```

결과는 `[true, Photo(file=a.png), 0]`이에요. `likes`가 10과 99로 다른데도 **같다**고 하고, 출력에도 없고, `copy`는 0으로 되돌아갔어요. 비교에서 일부러 빼고 싶을 때만 쓰는 방법이에요.

**② `copy`는 얕아요.**

```kotlin title="DataClasses.kt" snippet="_examples/core/src/commonMain/kotlin/core/classes/DataClasses.kt#shallow-copy"
data class Team(val name: String, val members: MutableList<String>)

fun shallowCopy(): List<List<String>> {
    val blue = Team("청팀", mutableListOf("다온"))
    val copied = blue.copy(name = "홍팀")
    copied.members += "하람"                                 // 같은 목록을 나눠 갖고 있다
    return listOf(blue.members, copied.members)
}
```

홍팀에만 하람을 넣었는데 두 팀 모두 `[다온, 하람]`이에요. 목록을 가리키는 **참조**를 복사했을 뿐이라서요. `members`가 `List`였다면 이런 일이 생기지 않아요. `copy(members = members + "하람")`이라고 새 목록을 만들게 되니까요.

**③ 규칙이 있는 자료예요.**

```kotlin title="DataClasses.kt" snippet="_examples/core/src/commonMain/kotlin/core/classes/DataClasses.kt#invariant"
@ConsistentCopyVisibility
data class Email private constructor(val value: String) {
    companion object {
        fun of(text: String): Email? {
            val trimmed = text.trim().lowercase()
            return if ("@" in trimmed) Email(trimmed) else null
        }
    }
}
```

`Email.of`를 거쳐야만 만들 수 있게 생성자를 감췄어요. 이때 `copy`가 옆문이 될 수 있어서 `@ConsistentCopyVisibility`를 붙여요.

```kotlin title="DataClassRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/classes/DataClassRules.kt#data-class-rules"
data class Empty() // ❌ 컴파일 오류(DATA_CLASS_WITHOUT_PARAMETERS)
data class Loose(title: String) // ❌ 컴파일 오류(DATA_CLASS_NOT_PROPERTY_PARAMETER)

@ConsistentCopyVisibility
data class Email private constructor(val value: String) {
    companion object {
        fun of(text: String): Email? = if ("@" in text) Email(text) else null
    }
}

fun broken(email: Email): Email = email.copy(value = "골뱅이 없음") // ❌ 컴파일 오류(INVISIBLE_REFERENCE)
```

마지막 줄은 `Cannot access 'fun copy(value: String = ...): Email': it is private in …`로 막혀요. 어노테이션이 없으면 Kotlin 2.5.0에서도 **경고만** 나오고 `email.copy(value = "골뱅이 없음")`이 실제로 돼요. 경고에는 `This will become an error in a future release.`라고 적혀 있어요. 버전을 못 박지 않았으니, 기다리지 말고 지금 어노테이션을 붙여요.

## 6. 내부에서는

**특별한 객체가 아니라 함수가 더 적힌 클래스예요.** 컴파일러가 `equals`를 "타입이 같은가 → 프로퍼티를 하나씩 `==`로 비교"로 써 줘요. `hashCode`는 같은 프로퍼티로 계산해서 [[10-06_동등성과_equals·hashCode|둘의 약속]]이 저절로 지켜져요. 프로퍼티를 더하면 다시 컴파일할 때 함께 바뀌어요.

**배열은 내용으로 비교하지 않아요.** `==`가 배열에서는 "같은 배열인가"를 보기 때문이에요. `data class Image(val bytes: ByteArray)` 둘은 내용이 같아도 다르다고 나와요. `List`를 쓰거나 `equals`와 `hashCode`를 직접 적어요.

**값을 검사하는 `init`은 `copy`도 지나가요.**

```kotlin title="DataClasses.kt" snippet="_examples/core/src/commonMain/kotlin/core/classes/DataClasses.kt#validated"
data class Order(val menu: String, val count: Int) {
    init {
        require(count > 0) { "수량은 1 이상이어야 해요: $count" }   // copy도 여기를 지난다
    }
}
```

`copy`는 안에서 생성자를 부르기 때문에 `Order("라테", 1).copy(count = 0)`은 예외로 끝나요.

## 7. 다른 개념과의 관계

- **[[14-05_구조_분해_선언|구조 분해]]**: `val (title, pages) = book`이 `componentN`을 불러요.
- **[[13-11_value_class|value class]]**: 값 하나만 감쌀 때 더 가벼운 선택이에요.
- **[[13-08_sealed_클래스와_닫힌_계층|sealed 계층]]**: 종류마다 다른 자료를 `data class`로 담아요.

## 8. 실전 판단 기준과 대안

| 상황 | 선택 |
|---|---|
| 내용이 같으면 같은 것(주소, 좌표, 화면 상태, 응답) | `data class`, 프로퍼티는 `val` |
| 번호로 구별하는 것(회원, 주문)이고 내용이 계속 바뀜 | 보통 클래스. 비교는 번호로 |
| 값 하나에 뜻을 붙이기 | [[13-11_value_class\|value class]] |
| 자료 없이 이름만 | `data object` |
| 이름 없이 둘만 잠깐 묶기 | `Pair`. 함수 밖으로 나가면 이름 있는 `data class` |

**비밀은 출력에서 감춰요.** 자동으로 만든 `toString`은 `private` 프로퍼티까지 모두 보여 줘요.

```kotlin title="DataClasses.kt" snippet="_examples/core/src/commonMain/kotlin/core/classes/DataClasses.kt#hide-secret"
data class Login(val user: String, val password: String) {
    override fun toString(): String = "Login(user=$user, password=***)"
}
```

기록에는 `Login(user=다온, password=***)`만 남아요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "`data class`는 바뀌지 않는다."** `var`를 적으면 바뀌어요. 바뀌지 않게 하는 것은 `val`과 읽기 전용 타입이에요.

**오해 2 — "자료를 담으면 무조건 `data class`다."** 데이터베이스에서 온 회원처럼 같은 회원인데 별명이 바뀌는 것은, 내용으로 비교하면 "다른 회원"이 돼 버려요.

> [!warning] ⚠️ 함정
> **`Set`이나 `Map`의 열쇠로 넣은 뒤에 바꾸면 잃어버려요.**
>
> ```kotlin title="DataClasses.kt" snippet="_examples/core/src/commonMain/kotlin/core/classes/DataClasses.kt#broken-key"
> data class Tag(var name: String)
>
> fun brokenKey(): Set<Tag> {
>     val tag = Tag("여행")
>     val tags = hashSetOf(tag)
>     tag.name = "바다"                                        // 넣은 뒤에 바꿨다
>     return tags
> }
> ```
>
> 목록에 분명히 하나가 있는데, JVM에서 `Tag("바다") in tags`는 `false`이고 **그 객체 자신**을 물어도 `false`예요. 넣을 때의 해시 자리와 지금의 해시 자리가 달라졌기 때문이에요. 열쇠가 될 자료는 `val`로만 만들어요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 목록 만 개를 담은 `data class`를 `==`로 비교하면 만 개를 훑을 수 있어요. 자주 비교한다면 담는 양을 봐요.
- **안전성**: 바깥에서 온 자료는 `init`의 `require`나 만들기 함수로 검사해요. `copy`가 옆문이 되지 않게 해요.
- **유지보수**: 라이브러리로 공개한 `data class`에 프로퍼티를 더하면 생성자, `copy`, `componentN`의 모양이 모두 바뀌어, 이미 컴파일된 코드가 깨질 수 있어요. [[54-02_바이너리_호환성을_깨는_변경|호환성을 깨는 변경]]에서 다뤄요.

## 11. 확인 문제

1. `data class P(val x: Int, val y: Int)`의 두 프로퍼티 순서를 바꾸면, `val (x, y) = p`는 어떻게 될까요?
2. `data class Cart(val items: List<String>)`에 물건을 하나 더한 새 장바구니를 만드는 식을 적어 보세요.
3. `Photo`에서 `likes`도 비교에 넣으려면 어떻게 할까요?

> [!example]- 🧩 정답과 해설
> 1. 컴파일은 되지만 `x`에 `y` 값이 들어가요. 구조 분해는 이름이 아니라 순서를 봐요. 타입까지 같으면 알아채기 어려워요.
> 2. `cart.copy(items = cart.items + "사과")`예요. `+`가 새 목록을 만들어서 원본은 그대로예요.
> 3. 주 생성자로 옮겨요. `data class Photo(val file: String, val likes: Int = 0)`이에요.

## 12. 핵심 정리

`data class`는 주 생성자의 프로퍼티로 비교, 출력, 구조 분해, 복사를 만들어 주는 클래스예요. 본문에 적은 프로퍼티는 그 어디에도 끼지 않아요. `copy`는 한 겹만 복사해서, 안에 든 변경 가능한 목록은 나눠 갖게 돼요. 프로퍼티는 `val`과 읽기 전용 타입으로 두고, 해시 열쇠로 쓸 자료는 바꾸지 않아요. 생성자를 감췄다면 `@ConsistentCopyVisibility`로 `copy`도 함께 감춰요.

## 이 개념이 쓰이는 코틀린 노트

- [[14-05_구조_분해_선언]] — `componentN`을 쓰는 문법
- [[13-08_sealed_클래스와_닫힌_계층]] — 종류마다 다른 자료
- [[54-02_바이너리_호환성을_깨는_변경]] — 공개한 자료를 바꿀 때
