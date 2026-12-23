---
id: "10-06"
title: 동등성과 equals·hashCode
part: "[[10-00_타입_시스템_지도]]"
type: concept
level: 1
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[02-02_값과_참조]]"
  - "[[09-05_기본_연산자]]"
  - "[[10-02_타입_계층(Any,_Unit,_Nothing)]]"
related:
  - "[[13-06_data_class]]"
  - "[[18-08_맵과_집합]]"
  - "[[10-05_숫자_타입_자세히_보기]]"
  - "[[20-04_불변성_전략]]"
aliases: [동등성, equality, 구조적 동등성, 참조 동등성, equals, hashCode, 해시 코드, 이퀄스 규약, ==와 ===]
viz: [core-equality]
examples:
  - _examples/core/src/commonMain/kotlin/core/types/Equality.kt
  - _examples/core/src/compileErrors/kotlin/core/types/EqualityRules.kt
sources:
  - kotlin-docs:equality
  - kotlin-spec:built-in-types
  - kotlin-docs:numbers
  - kotlin-docs:data-classes
checked_kotlin: "2.5.0"
checked_on: 2026-12-23
status: review
tags: [kotlin/types]
---

# 10-06. 동등성과 equals·hashCode — "같다"는 말의 두 가지 뜻

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[02-02_값과_참조|값과 참조]]에서 변수 두 개가 한 객체를 가리킬 수 있다는 것을, [[09-05_기본_연산자|기본 연산자]]에서 `==`를 봤어요.
> **이 노트**는 "같다"를 **내용이 같다**와 **같은 물건이다**로 나누고, 직접 만든 클래스에서 무엇을 같다고 볼지 정하는 방법이에요. 이 시리즈에서 동등성의 대표 설명이에요.
> **다음**은 [[10-07_타입_별칭(typealias)|타입 별칭]]이에요.
>
> 이 노트의 목표
> 1. `==`와 `===`가 각각 무엇을 묻는지 말할 수 있어요.
> 2. `equals`와 `hashCode`를 함께 정해야 하는 이유를 해시 테이블로 설명할 수 있어요.
> 3. 배열, 목록, 숫자를 비교할 때 조심할 자리를 알 수 있어요.
>
> 읽는 시간 약 25분 · 회독 레벨 1 (6절은 레벨 2)

## 1. 왜 필요할까

쿠폰 번호가 `WINTER`인 쿠폰을 이미 썼는지 확인해요. 사용한 쿠폰의 목록에 같은 번호의 쿠폰이 분명히 들어 있는데, `used.contains(coupon)`이 `false`래요. 손님은 쿠폰을 몇 번이고 다시 써요.

사람은 "번호가 같으면 같은 쿠폰"이라고 생각해요. 컴퓨터는 "다른 객체니까 다른 쿠폰"이라고 판단했어요. **무엇을 같다고 볼지 말해 준 적이 없기** 때문이에요.

## 2. 직관

같은 책을 산 두 사람이 있어요.

- "우리 **같은 책** 읽고 있네!" — 내용이 같다는 뜻이에요. **`==`** 예요.
- "그거 **내 책**이야." — 바로 그 한 권이라는 뜻이에요. **`===`** 예요.

그런데 "같은 책"의 기준은 정하기 나름이에요. 제목이 같으면 같은 책일까요? 개정판은요? 그 기준을 정하는 것이 **`equals`** 예요.

**`hashCode`** 는 도서관의 **서가 번호**예요. 책을 찾을 때 온 도서관을 뒤지지 않고 서가 번호부터 봐요. 같은 책인데 서가 번호가 다르게 매겨지면, 책은 있는데 영영 찾지 못해요.

## 3. 정확한 정의

| 연산 | 묻는 것 | 바꿀 수 있나요? |
|---|---|---|
| `a == b` | **구조적 동등성**: `equals`가 같다고 하는가? | `equals`를 오버라이드해서 |
| `a === b` | **참조 동등성**: 같은 객체인가? | 없음 |
| `a != b`, `a !== b` | 위의 반대 | |

`a == b`는 null까지 처리해 줘요. `a`가 null이 아니면 `a.equals(b)`, null이면 "`b`도 null인가?"예요.

`equals`를 오버라이드할 때 지켜야 하는 약속은 이래요.

| 약속 | 뜻 |
|---|---|
| 반사성 | 자기 자신과는 같아요 |
| 대칭성 | a가 b와 같으면 b도 a와 같아요 |
| 추이성 | a와 b가 같고 b와 c가 같으면 a와 c도 같아요 |
| 일관성 | 객체가 그대로면 답도 그대로예요 |
| null | null이 아닌 객체는 null과 같지 않아요 |
| **`hashCode`와의 약속** | **`equals`로 같으면 `hashCode`도 같아요** |

> [!quote] 📜 명세 — [공식 문서 · 동등성](https://kotlinlang.org/docs/equality.html) · [코틀린 명세 · kotlin.Any](https://kotlinlang.org/spec/built-in-types-and-their-semantics.html)
> `a == b`는 `a?.equals(b) ?: (b === null)`로 풀이돼요. `equals`를 오버라이드하지 않은 클래스는 `Any`에서 참조 동등성을 물려받아요. 두 값이 `equals`로 같으면 `hashCode`는 일관되게 같은 결과를 내야 해요.

> [!tip] 🧩 비유가 깨지는 지점
> 서가 번호가 같다고 같은 책은 아니에요. 다른 책도 같은 서가에 꽂혀요. `hashCode`도 그래요. **해시가 같아도 다른 값일 수 있어요.** 약속은 한 방향뿐이에요. "같으면 해시도 같다"이지 "해시가 같으면 같다"가 아니에요.

## 4. 가장 작은 예제

```kotlin title="Equality.kt" snippet="_examples/core/src/commonMain/kotlin/core/types/Equality.kt#two-questions"
class Coupon(val code: String)

fun twoQuestions(): List<Boolean> {
    val first = Coupon("WINTER")
    val sameObject = first
    val sameCode = Coupon("WINTER")
    return listOf(first == sameObject, first === sameObject, first == sameCode, first === sameCode)
}
```

결과는 `[true, true, false, false]`예요. `Coupon`은 `equals`를 정하지 않아서 `==`도 "같은 객체인가?"로 답했어요. 1절의 문제예요.

> [!viz] V03 · `==`와 `===`
> 🌐 [웹에서 단계·일시정지·속도를 조절하며 보기](https://eom-tae-in.github.io/TaemuWiki/kotlin/viz/core-equality/)
> **학습 목표**: ==는 equals에게 "같다고 볼까?"를 묻고 ===는 "같은 객체인가?"를 묻는다는 것을 구별하고, equals를 정의하지 않은 클래스에서 두 질문의 답이 같아지는 이유와, 숫자를 상자에 담으면 ===의 답이 달라지는 이유를 설명할 수 있어요.
>
> > [!note]- 단계별 설명 (시나리오 3개 · 11단계)
> > **① equals를 정하지 않은 클래스**
> > 1. 쿠폰 객체 A를 만들고 first가 가리켜요. (Equality.kt 8행)
> > 2. sameObject는 같은 객체 A를 가리켜요. 이름이 둘, 객체는 하나예요. (Equality.kt 9행)
> > 3. sameCode는 글자가 같은 새 객체 B를 가리켜요. (Equality.kt 10행)
> > 4. first === sameObject는 "같은 객체인가?"를 물어요. 화살표 둘이 모두 A로 가니 참이에요. first == sameObject도 참이에요. (Equality.kt 11행)
> > 5. first == sameCode는 거짓이에요. Coupon은 equals를 따로 정하지 않아서, Any에게서 물려받은 equals가 "같은 객체인가?"로 답해요. (Equality.kt 5·11행)
> >     - 🔮 코드가 똑같은 두 쿠폰을 ==로 비교하면? → **거짓. equals를 정하지 않았으니까요**. ==는 equals를 불러요. 무엇을 같다고 볼지는 클래스가 정하고, 정하지 않으면 같은 객체일 때만 참이에요.
> >
> > **② equals를 정한 클래스**
> > 1. 좌표가 같은 Point 객체 두 개를 ==로 비교해요. a == b는 a.equals(b)를 부르는 것과 같아요(a가 null이 아닐 때). (Equality.kt 17행)
> > 2. 먼저 같은 객체인지 봐요. 같은 객체라면 내용을 볼 필요가 없어요. 여기서는 A와 B가 달라서 다음 줄로 가요. (Equality.kt 18행)
> > 3. other가 Point인지 확인해요. 다른 종류라면 거짓이에요. 확인한 뒤에는 other의 x와 y를 볼 수 있어요. (Equality.kt 19행)
> > 4. x끼리, y끼리 비교해서 모두 같으니 참이에요. 객체는 둘이지만 이 클래스는 "좌표가 같으면 같다"고 정했어요. (Equality.kt 20행)
> >     - 🔮 Point(1, 2) == Point(1, 2)와 Point(1, 2) === Point(1, 2)의 답은? → **참, 거짓**. ==는 우리가 정한 equals를 따르고, ===는 정할 수 없어요. 객체가 둘이면 거짓이에요.
> >
> > **③ 상자에 담긴 숫자** — 위의 "층"에서 JVM을 고르면 실제로 만들어지는 객체를 볼 수 있어요.
> > 1. 언어의 눈으로 보면 first와 second는 둘 다 정수 100이에요. ==의 답은 참이에요. (Equality.kt 85·86행)
> >     - JVM (실제 구현): JVM에서 Any 자리에 들어가는 숫자는 Integer 객체로 감싸져요. 100처럼 작은 수(-128~127)는 미리 만들어 둔 객체를 함께 써요. 그래서 화살표 둘이 같은 객체로 가요.
> > 2. 10,000도 마찬가지로 둘 다 정수 10,000이고, ==의 답은 참이에요. 그런데 숫자를 ===로 비교한 답은 언어가 약속하지 않아요. 층을 JVM으로 바꿔 보세요. (Equality.kt 87행)
> >     - 🔮 JVM에서 boxedIdentity(10_000)의 결과는? → **(true, false)**. 값은 같으니 ==는 참이고, 상자가 둘이라 ===는 거짓이에요. 100에서는 (true, true)였어요. 숫자는 ==로 비교해요.
> >     - JVM (실제 구현): 10,000은 미리 만들어 둔 범위 밖이라 감쌀 때마다 새 객체가 생겨요. ==는 값을 비교해서 참, ===는 다른 객체라 거짓이에요.
> >
> > 언어 층은 변수와 객체의 관계만 그린 개념 모델이에요. JVM 층은 숫자를 객체로 감쌀 때(박싱) 생기는 일을 그렸고, 결과는 TypesJvmTest가 JVM 21에서 확인해요. 다른 플랫폼에서는 숫자를 감싸는 방식이 달라요.

기준을 정하는 가장 쉬운 방법은 `data class`예요.

```kotlin title="Equality.kt" snippet="_examples/core/src/commonMain/kotlin/core/types/Equality.kt#data-class"
data class Seat(val row: Char, val number: Int)
```

`data`라는 말 하나로 주 생성자의 프로퍼티를 비교하는 `equals`와, 짝이 맞는 `hashCode`가 만들어져요. 그래서 `Seat('A', 3) == Seat('A', 3)`이 참이에요.

## 5. 실행 과정 따라가기

직접 정하면 이렇게 돼요.

```kotlin title="Equality.kt" snippet="_examples/core/src/commonMain/kotlin/core/types/Equality.kt#with-equals"
class Point(val x: Int, val y: Int) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Point) return false
        return x == other.x && y == other.y
    }

    override fun hashCode(): Int = 31 * x + y

    override fun toString(): String = "($x, $y)"
}
```

`Point(1, 2) == Point(1, 2)`를 따라가 봐요.

| 줄 | 묻는 것 | 답 |
|---|---|---|
| `this === other` | 같은 객체인가? (빠른 길) | 아니요, 계속 |
| `other !is Point` | 종류가 다른가? null인가? | 아니요, 계속. 아래에서는 `other`가 `Point`예요 |
| `x == other.x && y == other.y` | 좌표가 같은가? | **참** |

매개변수의 타입이 `Point`가 아니라 **`Any?`** 인 것을 꼭 봐요. `fun equals(other: Point)`라고 쓰면 `Any`의 것을 바꾼 것이 아니라 새 함수를 하나 더 만든 것이라서, `==`가 부르지 않아요. `override`를 붙이면 컴파일러가 이 실수를 잡아 줘요.

`hashCode`는 `equals`가 보는 것과 **같은 재료**로 만들어요. 여기서는 `x`와 `y`예요.

## 6. 내부에서는

**`hashSet`이 값을 찾는 순서**를 알면 `hashCode`의 약속이 보여요.

1. 찾는 값의 `hashCode`로 **어느 칸**을 볼지 정해요.
2. 그 칸에 있는 값들과 `equals`로 비교해요.

1번에서 엉뚱한 칸으로 가면 2번의 기회가 오지 않아요.

```kotlin title="Equality.kt" snippet="_examples/core/src/commonMain/kotlin/core/types/Equality.kt#broken-hash"
class BrokenPoint(val x: Int, val y: Int) {
    private val identity = nextIdentity++

    override fun equals(other: Any?): Boolean = other is BrokenPoint && x == other.x && y == other.y

    override fun hashCode(): Int = identity   // equals가 같다고 해도 매번 다른 값

    companion object {
        private var nextIdentity = 0
    }
}
```

`BrokenPoint(1, 2) == BrokenPoint(1, 2)`는 참이에요. 그런데 JVM에서 `hashSetOf`에 둘을 넣으면 크기가 **2**예요. "같은 것은 하나만"이라는 집합의 약속이 깨졌어요.

**넣은 뒤에 바뀌면 잃어버려요.**

```kotlin title="Equality.kt" snippet="_examples/core/src/commonMain/kotlin/core/types/Equality.kt#mutable-key"
class MutableTag(var name: String) {
    override fun equals(other: Any?): Boolean = other is MutableTag && name == other.name
    override fun hashCode(): Int = name.hashCode()
}

fun lostInTheSet(): List<Boolean> {
    val tag = MutableTag("초안")
    val tags = hashSetOf(tag)
    val before = tag in tags
    tag.name = "완료"
    return listOf(before, tag in tags, tags.first() === tag)
}
```

JVM에서의 결과는 `[true, false, true]`예요. 이름을 바꾸니 해시도 바뀌어 다른 칸을 찾아갔어요. 집합 안에 **분명히 있는데**(셋째 값) 없다고 해요(둘째 값). 같은 코드를 JavaScript로 돌렸더니 둘째 값이 `true`였어요. 우연히 같은 자리에서 찾은 거예요. 약속을 어긴 코드의 결과는 플랫폼과 크기에 따라 달라져요. **집합의 원소나 맵의 키로는 바뀌지 않는 값**을 써요.

> [!note] 🖥️ JVM에서는 — [숫자의 박싱과 캐시](https://kotlinlang.org/docs/numbers.html#boxing-and-caching-numbers-on-the-jvm)
> 숫자를 `Any`나 `Int?`에 담으면 객체로 감싸져요. -128~127은 미리 만들어 둔 객체를 함께 쓰고, 그 밖은 새로 만들 수 있어요. 그래서 `===`의 답이 100에서는 참, 10,000에서는 거짓이 돼요. 숫자와 문자열은 `==`로 비교해요.

## 7. 다른 개념과의 관계

- **[[13-06_data_class|data class]]**: `equals`와 `hashCode`를 만들어 주는 클래스예요. 무엇이 비교에 들어가고 빠지는지 다뤄요.
- **[[18-08_맵과_집합|맵과 집합]]**: `hashCode`를 실제로 쓰는 곳이에요.
- **[[20-04_불변성_전략|불변성 전략]]**: 바뀌지 않는 값이 키로 안전한 이유예요.
- **[[10-05_숫자_타입_자세히_보기|숫자 타입 자세히 보기]]**: `NaN`과 `-0.0`의 비교 규칙이에요.

## 8. 실전 판단 기준과 대안

| 이 클래스는 무엇인가요? | 선택 |
|---|---|
| **값**: 내용이 곧 그것 (좌표, 금액, 좌석) | `data class`나 value class |
| **존재**: 내용이 바뀌어도 그것 (연결, 화면, 계좌) | 아무것도 하지 않기. 참조 동등성이 맞아요 |
| 기준이 특별함 (대소문자 무시, ID만 비교) | 직접 `equals`와 `hashCode`. 또는 비교용 키를 따로 만들기 |

세 번째 줄은 먼저 다시 생각해요. "ID만 같으면 같은 회원"으로 정하면, 이름이 바뀐 회원을 바뀌지 않았다고 판단하는 코드가 생겨요. `members.distinctBy { it.id }`나 `associateBy { it.id }`처럼 **쓰는 자리에서** 기준을 말하는 방법이 대개 더 분명해요.

`===`를 쓰는 자리는 드물어요. `equals` 안의 빠른 길, 같은 객체를 다시 받았는지 확인하는 캐시 정도예요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "`===`가 더 엄격하니 더 정확하다."** 다른 질문이에요. 숫자와 문자열에 쓰면 우연에 기대는 코드가 돼요.

**오해 2 — "배열도 `==`로 비교된다."** 배열은 `equals`를 정하지 않아서 같은 객체일 때만 참이에요. 목록과 달라요.

```kotlin title="Equality.kt" snippet="_examples/core/src/commonMain/kotlin/core/types/Equality.kt#arrays"
fun arrays(): List<Boolean> {
    val a = intArrayOf(1, 2)
    val b = intArrayOf(1, 2)
    return listOf(a == b, a.contentEquals(b), a.toList() == b.toList())
}
```

결과는 `[false, true, true]`예요. 배열은 `contentEquals`로 비교해요. 컴파일러도 `a == b`에 `'==' on arrays compares only references`라는 경고를 내요. `data class`에 배열 프로퍼티를 넣으면 이 문제가 따라 들어와요.

**오해 3 — "목록의 종류가 다르면 다르다."** 목록끼리는 **원소와 순서**를, 집합끼리는 **원소**만 봐요.

```kotlin title="Equality.kt" snippet="_examples/core/src/commonMain/kotlin/core/types/Equality.kt#collections"
fun collections(): List<Boolean> = listOf(
    listOf(1, 2) == mutableListOf(1, 2),
    listOf(1, 2) == listOf(2, 1),
    setOf(1, 2) == setOf(2, 1),
    (setOf(1, 2) as Any) == (listOf(1, 2) as Any),
)
```

결과는 `[true, false, true, false]`예요. 만든 방법은 상관없지만 목록과 집합은 서로 같지 않아요.

컴파일러가 막아 주는 비교도 있어요. 같을 수 없는 두 타입을 `==`로 비교하면 오류예요.

```kotlin title="EqualityRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/types/EqualityRules.kt#equality-rules"
fun equalityRules(count: Int, name: String): Boolean {
    return count == name // ❌ 컴파일 오류(EQUALITY_NOT_APPLICABLE)
}
```

> [!warning] ⚠️ 함정
> **`Any`로 올라간 `1`과 `1L`은 같지 않아요.** `val a: Any = 1`, `val b: Any = 1L`에서 `a == b`는 거짓이에요. `Int`의 `equals`는 상대가 `Int`인지부터 봐요. JSON이나 데이터베이스에서 온 숫자를 `Map<Any, …>`의 키로 쓰면 이 문제로 못 찾는 일이 생겨요. 키의 타입을 하나로 맞춰요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: `hashCode`는 자주 불려요. 큰 목록 전체로 해시를 계산하는 키는 느려질 수 있어요. 늘 같은 수를 돌려주는 `hashCode`는 약속은 지키지만, 모두 한 칸에 몰려 목록을 뒤지는 것과 같아져요.
- **안전성**: 비밀번호나 토큰을 비교할 때는 `==`보다 걸리는 시간이 일정한 비교 함수를 써요. 몇 글자까지 맞았는지가 시간으로 새어 나갈 수 있어요.
- **유지보수**: 프로퍼티를 더할 때 `equals`와 `hashCode`에도 더했는지 확인해요. `data class`면 저절로 돼요. 이것이 직접 쓰지 않는 가장 큰 이유예요.

## 11. 확인 문제

1. 1절의 쿠폰 문제를 한 단어로 고쳐 보세요.
2. `equals`는 `id`만 비교하고 `hashCode`는 `id`와 `name`으로 만들었어요. 어떤 약속이 깨질까요?
3. `val a = "코틀린"; val b = buildString { append("코틀"); append("린") }`에서 `a == b`는 무엇일까요? `a === b`의 답에 기대도 될까요?

> [!example]- 🧩 정답과 해설
> 1. `class Coupon` 앞에 `data`를 붙여요. 번호가 같으면 같은 쿠폰이 되고 `contains`가 찾아내요.
> 2. "같으면 해시도 같다"가 깨져요. `id`가 같고 이름이 다른 두 객체는 `equals`로 같은데 해시가 달라서, 집합에 둘 다 들어가고 찾기에 실패해요. 반대로 `equals`가 `id`와 `name`을 보고 `hashCode`가 `id`만 쓰는 것은 약속을 지켜요.
> 3. `a == b`는 참이에요. 글자가 같으니까요. `===`는 문자열을 어떻게 만들고 재사용하는지에 달려 있어 기대면 안 돼요.

## 12. 핵심 정리

`==`는 `equals`에게 "같다고 볼까?"를 묻고, `===`는 "같은 객체인가?"를 물어요. 직접 만든 클래스는 따로 정하지 않으면 둘의 답이 같아서, 내용이 같아도 다르다고 해요. 값을 나타내는 클래스는 `data class`로 만들고, 직접 쓴다면 `equals`와 `hashCode`를 같은 재료로 함께 정해요. 같은 두 값의 해시가 다르거나 넣은 뒤에 값이 바뀌면, 집합과 맵은 있는 것도 찾지 못해요. 배열은 `contentEquals`로, 숫자와 문자열은 `==`로 비교해요.

## 이 개념이 쓰이는 코틀린 노트

- [[13-06_data_class]] — `equals`와 `hashCode`를 만들어 주는 클래스
- [[18-08_맵과_집합]] — 해시로 찾는 컬렉션
- [[13-11_value_class]] — 값으로만 비교되는 클래스
