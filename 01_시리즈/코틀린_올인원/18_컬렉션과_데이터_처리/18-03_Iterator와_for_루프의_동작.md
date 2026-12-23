---
id: "18-03"
title: Iterator와 for 루프의 동작
part: "[[18-00_컬렉션과_데이터_처리_지도]]"
type: concept
level: 2
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[09-07_반복문과_범위]]"
  - "[[18-01_컬렉션_계층과_읽기_전용]]"
  - "[[13-05_인터페이스와_기본_구현]]"
related:
  - "[[18-09_시퀀스와_지연_평가]]"
aliases: [Iterator, 반복자, Iterable, for 루프의 동작, ConcurrentModificationException, 반복 중 삭제]
examples:
  - _examples/core/src/commonMain/kotlin/core/collections/Iterators.kt
  - _examples/core/src/compileErrors/kotlin/core/collections/CollectionRules.kt
sources:
  - kotlin-docs:iterators
  - kotlin-docs:control-flow
checked_kotlin: "2.4.21"
checked_on: 2026-12-23
status: review
tags: [kotlin/collections]
---

# 18-03. Iterator와 for 루프의 동작 — "다음 것 있어요? 주세요"

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[18-02_컬렉션_만들기|컬렉션을 만들었어요]].
> **이 노트**는 `for`가 컬렉션을 어떻게 하나씩 꺼내는지 봐요. 알고 나면 **내 클래스도 `for`로 돌 수 있고**, "도는 중에 지우면 왜 오류가 날까"에 답할 수 있어요.
> **다음**은 `for` 없이 목록을 바꾸는 [[18-04_컬렉션_변환_연산|변환 연산]]이에요.
>
> 이 노트의 목표
> 1. `for`를 `hasNext()`와 `next()`로 풀어 쓸 수 있어요.
> 2. 직접 만든 타입을 `for`로 돌 수 있게 해요.
> 3. 도는 중에 원소를 지우는 올바른 방법을 알아요.
>
> 읽는 시간 약 20분 · 회독 레벨 2

## 1. 왜 필요할까

목록에서 짝수를 지우려고 `for` 안에서 `remove`를 불렀더니, 어떤 때는 되고 어떤 때는 `ConcurrentModificationException`이 나요. 심지어 플랫폼에 따라 **오류 없이 틀린 결과**가 나오기도 해요. 까닭을 알려면 `for`의 속을 봐야 해요.

## 2. 직관

책갈피예요. 책(목록)에 책갈피(반복자)를 끼우고 "다음 쪽 있어요?", "다음 쪽 주세요"를 되풀이해요. 책 하나에 책갈피를 여러 개 끼울 수 있고, 저마다 다른 곳을 가리켜요. 읽는 도중에 누가 책장을 찢으면, 책갈피가 가리키던 곳이 어긋나요.

## 3. 정확한 정의

**반복자**(`Iterator<T>`)는 함수 두 개를 가진 객체예요.

| 함수 | 하는 일 |
|---|---|
| `hasNext()` | 남은 것이 있는지 알려 줘요 |
| `next()` | 다음 것을 주고, 한 칸 나아가요 |

`iterator()`로 새 반복자를 주는 타입이 `Iterable<T>`예요. `List`와 `Set`은 `Iterable`이에요.

> [!quote] 📜 명세 — [공식 문서 · 반복자](https://kotlinlang.org/docs/iterators.html)
> 반복자가 마지막 원소를 지나면 더는 원소를 꺼내는 데 쓸 수 없고, 앞의 위치로 되돌릴 수도 없어요. 다시 돌려면 새 반복자를 만들어요. 컬렉션에 `for`를 쓰면 반복자를 암시적으로 얻어요.

> [!tip] 🧩 비유가 깨지는 지점
> 책갈피는 앞으로 옮길 수 있지만 보통의 반복자는 **앞으로만** 가요. 뒤로도 가려면 `ListIterator`가 필요한데, 쓸 일이 드물어요.

## 4. 가장 작은 예제

두 함수는 같은 일을 해요. `for`는 아래쪽을 짧게 쓴 거예요.

```kotlin title="Iterators.kt" snippet="_examples/core/src/commonMain/kotlin/core/collections/Iterators.kt#smallest"
fun spellFor(words: List<String>): String {
    var line = ""
    for (word in words) line += word
    return line
}

fun spellIterator(words: List<String>): String {
    var line = ""
    val iterator = words.iterator()
    while (iterator.hasNext()) {
        val word = iterator.next()
        line += word
    }
    return line
}
```

`for`에 넣을 수 있는 것은 "컬렉션"이 아니라 **`iterator()`를 가진 것**이에요. 없으면 컴파일러가 이렇게 말해요.

```kotlin title="CollectionRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/collections/CollectionRules.kt#not-iterable"
class Box(val size: Int)

fun loopRules(box: Box) {
    for (item in box) println(item) // ❌ 컴파일 오류(ITERATOR_MISSING)
}
```

## 5. 실행 과정 따라가기

직접 만들어 봐요. 셋부터 거꾸로 세는 타입이에요.

```kotlin title="Iterators.kt" snippet="_examples/core/src/commonMain/kotlin/core/collections/Iterators.kt#countdown"
class Countdown(private val start: Int) : Iterable<Int> {
    override fun iterator(): Iterator<Int> = object : Iterator<Int> {
        private var next = start

        override fun hasNext(): Boolean = next > 0

        override fun next(): Int {
            if (!hasNext()) throw NoSuchElementException("더 셀 수가 없어요")
            return next--
        }
    }
}
```

`for (n in Countdown(3))`은 이렇게 흘러요.

1. `Countdown(3).iterator()`를 **한 번** 불러 반복자를 얻어요. `next`는 3이에요.
2. `hasNext()`가 참이라 `next()`를 불러요. 3을 주고 2가 돼요.
3. 2와 1도 같아요. `next`가 0이 되면 `hasNext()`가 거짓이라 끝나요.

`Iterable`을 구현한 덕에 `toList()`, `sum()`, `map { }`도 공짜로 생겨요. 모두 `Iterable`의 확장 함수거든요.

남이 만든 클래스에는 `iterator`를 **확장 연산자**로 붙일 수도 있어요. `for`는 되지만, `Iterable`이 아니라서 `map`은 안 돼요.

```kotlin title="Iterators.kt" snippet="_examples/core/src/commonMain/kotlin/core/collections/Iterators.kt#operator-only"
class Week(val days: List<String>)

operator fun Week.iterator(): Iterator<String> = days.iterator()
```

## 6. 내부에서는

> [!note] 🖥️ JVM에서는 — [공식 문서](https://kotlinlang.org/docs/control-flow.html)
> 배열과 숫자 범위를 도는 `for`는 반복자 객체를 만들지 않고, 번호를 하나씩 올리는 반복문으로 컴파일돼요. 목록을 도는 `for`는 `Iterator`를 써요.

**도는 중에 목록이 바뀌었는지** 확인하는 방법은 플랫폼마다 달라요. 아래 함수에 `[2, 4, 6]`을 넣어 봤어요(2.4.21).

```kotlin title="Iterators.kt" snippet="_examples/core/src/commonMain/kotlin/core/collections/Iterators.kt#remove-while-looping"
fun removeWrong(numbers: MutableList<Int>) {
    for (number in numbers) {
        if (number % 2 == 0) numbers.remove(number)
    }
}

fun removeByIterator(numbers: MutableList<Int>) {
    val iterator = numbers.iterator()
    while (iterator.hasNext()) {
        if (iterator.next() % 2 == 0) iterator.remove()
    }
}

fun removeAllEven(numbers: MutableList<Int>) {
    numbers.removeAll { it % 2 == 0 }
}
```

| 플랫폼 | `removeWrong([2, 4, 6])` |
|---|---|
| JVM, Wasm | `ConcurrentModificationException` |
| JS | `[4]`. 오류 없이 4를 건너뛰었어요 |

2를 지우면 4가 첫 칸으로 당겨져요. 그런데 책갈피는 둘째 칸으로 가니 4를 못 보고 6으로 넘어간 거예요. JVM과 Wasm의 목록은 고친 횟수를 세어 두었다가 어긋나면 예외를 던져요. JS의 목록은 확인하지 않아요.

## 7. 다른 개념과의 관계

- **[[14-04_연산자_오버로딩_규약|연산자 규약]]**: `iterator`, `hasNext`, `next`는 이름으로 약속된 연산자예요.
- **[[17-03_비지역_반환|`forEach`의 `return`]]**: `for`는 `break`와 `continue`가 자연스러워요. 중간에 멈춰야 하면 `for`를 써요.
- **[[18-09_시퀀스와_지연_평가|시퀀스]]**: 반복자를 이용해 "달라고 할 때만" 계산해요.

## 8. 실전 판단 기준과 대안

| 하려는 일 | 방법 |
|---|---|
| 조건에 맞는 것 지우기 | `numbers.removeAll { it % 2 == 0 }` |
| 새 목록을 만들어도 됨 | `numbers.filterNot { it % 2 == 0 }`. 가장 안전해요 |
| 지우면서 다른 일도 함 | 반복자의 `remove()` |
| 번호도 필요함 | `for ((index, item) in items.withIndex())` |

```kotlin title="Iterators.kt" snippet="_examples/core/src/commonMain/kotlin/core/collections/Iterators.kt#with-index"
fun numbered(items: List<String>): List<String> = buildList {
    for ((index, item) in items.withIndex()) add("${index + 1}. $item")
}
```

`for (i in 0..<items.size) items[i]`보다 이쪽이 나아요. 번호로 꺼내기가 느린 목록에서도 괜찮고, 번호를 잘못 쓸 일이 없어요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "`ConcurrentModificationException`은 스레드 문제다."** 이름 때문에 그렇게 들리지만, 스레드 하나에서도 나요. "도는 동안 고쳤다"는 뜻이에요.

**오해 2 — "예외가 안 나면 괜찮은 거다."** JVM에서도 `[1, 2, 3]`에서 2를 지우면 예외 없이 `[1, 3]`이 나와요. 끝에서 두 번째를 지우면 "남은 것이 없다"고 보고 조용히 끝나거든요. 3은 살펴보지도 않았어요.

> [!warning] ⚠️ 함정
> **반복자를 두 번 쓰지 않아요.** 한 번 끝까지 간 반복자는 되돌아가지 않아요. 반복자를 변수에 담아 두 곳에 넘기면 둘째는 빈손이에요. 반복자 대신 `Iterable`이나 목록을 넘겨요.

```kotlin title="Iterators.kt" snippet="_examples/core/src/commonMain/kotlin/core/collections/Iterators.kt#one-way"
fun oneWay(): List<Boolean> {
    val iterator = listOf(1, 2).iterator()
    while (iterator.hasNext()) iterator.next()
    return listOf(iterator.hasNext(), listOf(1, 2).iterator().hasNext())
}
```

`[false, true]`예요. 다 쓴 반복자는 끝이고, 새로 얻은 반복자는 처음부터예요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 반복자의 `remove()`를 `ArrayList`에서 되풀이하면 지울 때마다 뒤를 당겨요. `removeAll { }`은 한 번에 훑으며 정리해요.
- **안전성**: `next()`는 남은 것이 없으면 `NoSuchElementException`을 던져야 해요. 직접 만들 때 잊지 않아요.
- **유지보수**: 반복자를 손으로 만들기보다 `sequence { yield(…) }`가 짧아요([[18-09_시퀀스와_지연_평가|18-09]]).

## 11. 확인 문제

1. `for (x in list) { }`에서 `iterator()`는 몇 번 불릴까요?
2. 맵에서 값이 0인 짝을 모두 지우려면 어떻게 할까요?
3. `Countdown(3)`을 두 번 돌면 둘째에도 3부터 나올까요?

> [!example]- 🧩 정답과 해설
> 1. 한 번이에요. 그 뒤로 `hasNext()`와 `next()`를 되풀이해요.
> 2. `stock.values.removeAll { it == 0 }`이나 `stock.entries.removeAll { it.value == 0 }`이에요. 새 맵이면 `filterValues { it != 0 }`이고요.
> 3. 네. `iterator()`를 부를 때마다 새 반복자가 `start`부터 시작해요. 상태를 `Countdown`이 아니라 반복자에 둔 까닭이에요.

## 12. 핵심 정리

`for`는 `iterator()`로 반복자를 얻고, `hasNext()`가 참인 동안 `next()`를 부르는 것을 짧게 쓴 거예요. 반복자는 한 방향으로만 가고 다시 쓸 수 없어요. `Iterable`을 구현하면 `for`와 컬렉션 함수를 모두 쓸 수 있어요. 도는 중에 그 목록을 직접 고치면 플랫폼에 따라 예외가 나거나 조용히 틀려요. 지울 때는 `removeAll { }`이나 `filter`를 써요.

## 이 개념이 쓰이는 코틀린 노트

- [[18-09_시퀀스와_지연_평가]] — 반복자 위에 세운 지연 계산
- [[18-04_컬렉션_변환_연산]] — `for`를 대신하는 함수들
