---
id: "10-18"
title: Sequenced Collections
part: "[[10-00_컬렉션_프레임워크_지도]]"
level: 2
since: "21"
checked_jdk: 25
status: review
prereq: ["[[10-01_컬렉션_전체_지도]]", "[[10-14_Queue·Deque]]", "[[10-11_LinkedHashMap과_LRU_캐시]]"]
aliases: [Sequenced Collections, SequencedCollection, SequencedSet, SequencedMap, JEP 431, getFirst, getLast, addFirst, addLast, removeFirst, removeLast, reversed, firstEntry, lastEntry, pollFirstEntry, putFirst, putLast, sequencedKeySet, 순서 있는 컬렉션, 만남 순서, encounter order]
tags: [java/collections, level/2, java21]
---

# 10-18. Sequenced Collections — 자바 21이 "처음과 끝"에 이름을 붙였어요

> [!abstract] 🧭 이 노트의 자리
> **앞에서** `List`·`Deque`·`SortedSet`·`LinkedHashSet`·`LinkedHashMap`을 하나씩 봤어요. 모두 원소에 **정해진 순서**가 있는 컬렉션인데, 이상하게도 "첫 원소"와 "마지막 원소"를 꺼내는 방법이 제각각이었어요.
> **이 노트**는 자바 21(JEP 431)이 그 순서를 타입으로 드러낸 세 인터페이스 `SequencedCollection`·`SequencedSet`·`SequencedMap`을 다뤄요. `getFirst`·`getLast`·`addFirst`·`addLast`·`removeFirst`·`removeLast`·`reversed`라는 **같은 이름**이 어디에 붙었고 어디에는 안 붙었는지, `reversed()`가 복사가 아니라 **뷰**라는 점, 그리고 기존 코드와 부딪힌 사례까지 실험으로 확인해요.
> **다음**은 컬렉션을 다루는 정적 도구 상자예요: [[10-19_Collections·Arrays_유틸과_Arrays.asList_함정|10-19 Collections·Arrays 유틸과 Arrays.asList 함정]]
>
> **본편** 약 20분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2

## 1. 한 문장으로, 그리고 비유

> **원소에 처음부터 끝까지 정해진 순서(만남 순서, encounter order)가 있는 컬렉션은 자바 21부터 `SequencedCollection`이 되어 `getFirst()`·`getLast()`·`reversed()`처럼 이름이 같은 메서드로 양 끝을 다룰 수 있어요.**

> [!tip] 🏭 자바 공장 비유 — 줄마다 다르던 "맨 앞·맨 뒤" 표지판
> 공장에는 줄이 여러 종류 있어요. 번호표 줄(`List`), 양쪽 출입구 줄(`Deque`), 키 순서 진열대(`SortedSet`), 도착 순 명부(`LinkedHashSet`)… 그런데 "맨 앞 사람"을 부르는 방법이 줄마다 달랐어요. 어떤 줄은 "0번 나와요", 어떤 줄은 "첫 사람 나와요", 어떤 줄은 아예 맨 뒤 사람을 부를 방법이 없어서 처음부터 끝까지 걸어가야 했죠. 자바 21은 순서가 있는 모든 줄에 **같은 모양의 "맨 앞·맨 뒤·거꾸로 보기" 표지판**을 달았어요.
>
> **비유가 깨지는 지점**: 표지판이 같다고 모든 줄에서 같은 일을 할 수 있는 건 아니에요. 키 순서 진열대(`TreeSet`)에 "맨 앞에 세워 주세요"(`addFirst`)라고 하면 거절당해요. 자리는 키가 정하거든요(4절). 그리고 순서가 없는 줄(`HashSet`·`HashMap`)에는 표지판 자체가 없어요.

## 2. 문제 — 같은 질문, 제각각의 답

자바 20까지 "마지막 원소"를 꺼내는 방법이에요.

```java
list.get(list.size() - 1);            // List
deque.peekLast();                      // Deque  (getLast도 있음)
sortedSet.last();                      // SortedSet
String last = null;                    // LinkedHashSet — 마지막을 꺼낼 메서드가 없어서 끝까지 돌기
for (String s : linkedSet) last = s;
```

```text
① 예전 방식: c c c c
```

"거꾸로 돌기"도 마찬가지였어요. `List`는 `listIterator(size())`로 뒤에서부터, `Deque`는 `descendingIterator()`, `NavigableSet`은 `descendingSet()`, `LinkedHashSet`과 `LinkedHashMap`은 **방법이 아예 없었어요**. 그리고 이 컬렉션들을 한꺼번에 받는 공통 타입도 없었어요. `Collection`은 순서가 없는 `HashSet`까지 포함하고, `List`는 `Deque`를 포함하지 않으니까요.

**핵심 정리** — 순서가 있는 컬렉션인데도 양 끝 접근·역순 반복의 이름이 제각각이었고, 공통 타입이 없었다.

## 3. 해결 — 세 인터페이스

| 인터페이스 | 메서드 | 누가 구현하나 |
|---|---|---|
| `SequencedCollection<E>` | `getFirst`·`getLast`·`addFirst`·`addLast`·`removeFirst`·`removeLast`·`reversed()` | `List`, `Deque`, 그리고 아래 `SequencedSet` |
| `SequencedSet<E>` | 위와 같음, `reversed()`가 `SequencedSet` | `SortedSet`(→ `TreeSet`), `LinkedHashSet` |
| `SequencedMap<K,V>` | `firstEntry`·`lastEntry`·`pollFirstEntry`·`pollLastEntry`·`putFirst`·`putLast`·`reversed()`·`sequencedKeySet`·`sequencedValues`·`sequencedEntrySet` | `SortedMap`(→ `TreeMap`), `LinkedHashMap` |

자바 21은 이 세 인터페이스를 기존 계층의 **사이에 끼워** 넣었어요. `List`와 `Deque`가 `SequencedCollection`을 상속하게 됐고, `SortedSet`과 `LinkedHashSet`이 `SequencedSet`이, `SortedMap`과 `LinkedHashMap`이 `SequencedMap`이 됐어요. 그래서 이제 같은 이름으로 물어요.

```java
List<SequencedCollection<String>> all = List.of(list, deque, sorted, linked, List.of("a", "b", "c"));
for (SequencedCollection<String> sc : all) sb.append(sc.getFirst()).append(sc.getLast());
```

```text
② getFirst+getLast → ac ac ac ac ac
```

순서가 없는 컬렉션은 빠져요. 실습 ⑦이 `instanceof SequencedCollection`으로 확인했어요.

```text
⑦ HashSet❌ LinkedHashSet✅ TreeSet✅ ArrayList✅ ArrayDeque✅ PriorityQueue❌ List.of✅ Set.of❌ HashMap.keySet❌ LinkedHashMap.keySet✅
  HashMap instanceof SequencedMap? false / TreeMap? true
```

`PriorityQueue`는 꺼내는 순서는 있지만 반복 순서가 정해져 있지 않아서(10-15), `Set.of`는 일부러 순서를 섞어서(10-17) 빠졌어요. 메서드의 매개변수를 `SequencedCollection<E>`로 받으면 "순서가 있는 무엇이든"을 받는다는 뜻을 타입으로 말할 수 있어요.

**핵심 정리** — `SequencedCollection`(`List`·`Deque`), `SequencedSet`(`SortedSet`·`LinkedHashSet`), `SequencedMap`(`SortedMap`·`LinkedHashMap`). 순서가 없는 `HashSet`·`HashMap`·`PriorityQueue`·`Set.of`는 아님.

## 4. 메서드별로 알아 둘 것

**`reversed()`는 뷰예요.** 복사가 아니라 원본을 거꾸로 보는 창이라 O(1)이고, 뷰를 고치면 원본이 고쳐져요.

```java
List<String> rev = list.reversed();
rev.add("z");                       // 뒤집힌 뷰의 '끝' = 원본의 '앞'
```

```text
③ reversed() → [c, b, a, z] / 뷰에 add(z) 후 원본 [z, a, b, c] / reversed().reversed()==원본? true
```

뷰의 끝에 넣으니 원본의 **앞**에 들어갔어요. 원본을 제자리에서 뒤집는 `Collections.reverse(list)`(10-19)와는 전혀 달라요. 거꾸로 돌기만 하면 될 때 `for (var x : list.reversed())`가 가장 간단해요.

**순서를 정해 넣기**: `LinkedHashSet.addFirst`·`addLast`, `LinkedHashMap.putFirst`·`putLast`는 **이미 있는 원소·키를 그 위치로 옮겨요**. 그냥 `add`·`put`은 순서를 안 바꿨던 것(10-11·10-13)과 달라요.

```text
④ LinkedHashSet.addFirst(c) → [c, a, b] / LinkedHashMap.putFirst(z, 30) → {z=30, x=1, y=2} / firstEntry z=30 lastEntry y=2 / 키 역순 [y, x, z]
```

**`firstEntry()`는 스냅숏이에요.** 돌려주는 `Map.Entry`는 그 순간의 키·값을 담은 읽기 전용 객체라 `setValue`가 안 돼요. `pollFirstEntry()`는 꺼내면서 지워요.

```text
⑤ firstEntry().setValue → UnsupportedOperationException / pollFirstEntry → z=30 → {x=1, y=2}
```

**빈 컬렉션과 정렬된 컬렉션**: 비어 있으면 `getFirst`·`getLast`·`removeFirst`·`removeLast`는 `NoSuchElementException`이에요. `list.get(0)`의 `IndexOutOfBoundsException`과 예외가 달라요. 그리고 순서를 **비교자가 정하는** `TreeSet`·`TreeMap`은 `addFirst`·`addLast`·`putFirst`·`putLast`를 거부해요. 불변 컬렉션의 `reversed()` 뷰도 당연히 못 고쳐요.

```text
⑥ 빈 리스트 get(0) → IndexOutOfBoundsException / getFirst() → NoSuchElementException / TreeSet.addFirst → UnsupportedOperationException / List.of().reversed().add → UnsupportedOperationException
```

> [!example]- 🔮 예측해 보기: `LinkedHashMap`에서 이미 있는 키를 `put`하면 순서가 바뀔까? `putLast`면? (클릭해서 정답 확인)
> **정답**: `put`은 값만 바꾸고 순서는 그대로, `putLast`는 값을 바꾸면서 맨 뒤로 옮겨요.
> **해설**: `put`은 자바 1.4부터의 약속("이미 있는 키를 다시 넣어도 넣은 순서는 바뀌지 않는다", 10-11)을 지켜요. 위치를 바꾸고 싶다는 뜻은 21의 `putFirst`·`putLast`로 드러내요. 단, 접근 순서 모드(`accessOrder = true`)의 `LinkedHashMap`에서는 `put`·`get` 자체가 원소를 맨 뒤로 옮기니 주의하세요.

**핵심 정리** — `reversed()`는 쓰기가 원본에 반영되는 뷰. `LinkedHash*`의 `addFirst`·`putLast` 등은 기존 원소를 옮긴다. 빈 컬렉션은 `NoSuchElementException`, 정렬된 컬렉션의 위치 지정 넣기는 `UnsupportedOperationException`.

## 5. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 자바 21(JEP 431): 순서가 있는 컬렉션에 공통 타입 `SequencedCollection`·`SequencedSet`·`SequencedMap`
> 2. 메서드: `getFirst`·`getLast`·`addFirst`·`addLast`·`removeFirst`·`removeLast`·`reversed()` / 맵은 `firstEntry`·`lastEntry`·`pollFirstEntry`·`putFirst`·`putLast`·`sequencedKeySet`…
> 3. 구현: `List`·`Deque` / `SortedSet`·`LinkedHashSet` / `SortedMap`·`LinkedHashMap`. 아님: `HashSet`·`HashMap`·`PriorityQueue`·`Set.of`
> 4. `reversed()`는 **뷰**(O(1), 쓰기가 원본에 반영). 원본을 뒤집는 `Collections.reverse`와 다름
> 5. `LinkedHash*`의 `addFirst`·`putLast` 등은 기존 원소를 그 위치로 **옮김**
> 6. 빈 컬렉션 → `NoSuchElementException`, `TreeSet`·`TreeMap`의 위치 지정 넣기 → `UnsupportedOperationException`
> 7. `firstEntry()`는 읽기 전용 스냅숏

## 6. ✅ 스스로 설명해 보기

- [ ] 자바 21 전에 `LinkedHashSet`의 마지막 원소를 꺼내려면 어떻게 해야 했는지, 지금은 어떻게 하는지 말할 수 있다
- [ ] 세 인터페이스와 각각을 구현하는 컬렉션을 말할 수 있다
- [ ] `HashSet`과 `PriorityQueue`가 `SequencedCollection`이 아닌 이유를 말할 수 있다
- [ ] `list.reversed()`와 `Collections.reverse(list)`의 차이를 말할 수 있다
- [ ] `TreeSet.addFirst`가 왜 예외인지 설명할 수 있다

> [!example]- 🧩 퀴즈 1: 출력은? (클릭해서 정답 확인)
> ```java
> List<Integer> list = new ArrayList<>(List.of(1, 2, 3));
> List<Integer> r = list.reversed();
> r.removeFirst();
> r.addLast(9);
> System.out.println(list + " " + r);
> ```
> **정답**: `[9, 1, 2] [2, 1, 9]`
> **해설**: `r`은 `[3, 2, 1]`로 보이는 **뷰**예요. `r.removeFirst()`는 뷰의 맨 앞 = 원본의 맨 뒤인 3을 지워요 → 원본 `[1, 2]`. `r.addLast(9)`는 뷰의 맨 뒤 = 원본의 맨 앞에 9를 넣어요 → 원본 `[9, 1, 2]`. 뷰는 원본을 거꾸로 보여 주니 `[2, 1, 9]`예요.

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> var m = new LinkedHashMap<String, Integer>();
> m.put("a", 1); m.put("b", 2); m.put("c", 3);
> m.put("a", 10);
> m.putLast("b", 20);
> System.out.println(m + " " + m.firstEntry().getKey());
> ```
> **정답**: `{a=10, c=3, b=20} a`
> **해설**: `put("a", 10)`은 이미 있는 키라 값만 바뀌고 자리는 그대로예요(맨 앞). `putLast("b", 20)`은 값을 바꾸면서 `b`를 맨 뒤로 **옮겨요**. 그래서 순서는 a, c, b이고 첫 키는 `a`예요.

> [!success] ➡️ 다음 노트
> [[10-19_Collections·Arrays_유틸과_Arrays.asList_함정|10-19 Collections·Arrays 유틸과 Arrays.asList 함정]] — 정렬·검색·섞기·채우기 같은 정적 도구들과, 배열을 리스트로 바꾸는 `Arrays.asList`가 "크기만 고정된 창"이라서 생기는 함정을 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(디폴트 메서드로 끼워 넣기, `reversed()` 뷰의 구현, `LinkedList`의 공변 반환, 맵의 세 가지 뷰) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무(호환성 사고) → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/10-18/` (`SeqDemo.java`, JDK 21 이상)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/10-18
> javac -d out SeqDemo.java && java -cp out SeqDemo      # ①~⑧
> javac --release 17 -d out17 SeqDemo.java                # 자바 17 API로 컴파일하면? (getFirst 등이 없어서 오류)
> ```
> **변형 과제**
> 1. `TreeMap<Integer, String>`의 `reversed()`와 `descendingMap()`을 각각 출력해 보세요. 결과가 같나요? 둘은 같은 객체일까요?
> 2. `Collections.unmodifiableSequencedSet(new LinkedHashSet<>(…))`로 감싼 집합에 `reversed().addFirst(…)`를 해 보세요.
> 3. `List<SequencedCollection<Integer>>`에 `new PriorityQueue<>()`를 넣으려 하면 어떤 컴파일 오류가 나나요?

### 🔬 내부 동작

#### 디폴트 메서드로 끼워 넣기

`SequencedCollection`의 메서드는 대부분 **디폴트 메서드**예요(04-13). 예를 들어 `List`는 `getFirst`를 이렇게 구현해요.

```java
default E getFirst() {
    if (this.isEmpty()) throw new NoSuchElementException();
    else return this.get(0);
}
```

그래서 자바 21 전에 만든 `List` 구현체(다른 라이브러리의 리스트)도 다시 컴파일하지 않고 바로 `getFirst`를 얻어요. 추상 메서드는 `reversed()` 하나뿐이고, 자바가 기본 구현체마다 알맞은 뷰를 만들어 줬어요. `ArrayDeque`·`LinkedList`처럼 원래 `getFirst`가 있던 클래스는 자기 구현을 그대로 써요.

이 방식의 그늘도 있어요. 인터페이스에 새 디폴트 메서드를 더하면, 같은 이름·다른 반환형의 메서드를 이미 가진 클래스와 **충돌**해요. JEP 431은 이 위험을 미리 조사해 알려진 충돌을 정리했지만, 실무에서는 다른 언어(Kotlin)의 확장 함수와 부딪히는 사고가 났어요(🔥).

#### `reversed()` 뷰는 무엇을 돌려주나

`ArrayList.reversed()`는 `ReverseOrderListView`를 돌려줘요. `get(i)`를 원본의 `get(size() - 1 - i)`로, `add(e)`를 원본의 `add(0, e)`로 바꿔 부르는 얇은 감싸개예요. 그래서 만드는 건 O(1), 각 연산은 원본 연산의 비용 그대로예요(`ArrayList`의 앞에 넣기는 O(n)이라, 뒤집힌 뷰의 `add`는 O(n)이에요). 뷰의 `reversed()`는 새 뷰가 아니라 **원본**을 돌려줘요(③의 `true`). 다만 `List.of`처럼 불변 컬렉션이면 뷰도 고칠 수 없어요.

`NavigableSet`·`NavigableMap`은 원래 있던 `descendingSet()`·`descendingMap()`이 바로 그 뷰라서, `reversed()`가 그걸 그대로 돌려줘요(`default NavigableSet<E> reversed() { return this.descendingSet(); }`). `Deque`는 `ReverseOrderDequeView`라는 뷰를 줘요.

#### `LinkedList`의 공변 반환

`LinkedList`는 `List`이면서 `Deque`예요. 그런데 `List.reversed()`는 `List`를, `Deque.reversed()`는 `Deque`를 돌려준다고 선언하니, 둘을 모두 만족하려면 `LinkedList.reversed()`가 **둘 다인 타입**을 돌려줘야 해요. 그래서 반환형이 `LinkedList<E>`예요(공변 반환, 04-10).

```text
⑧ LinkedList.reversed()의 타입 → java.util.LinkedList$ReverseOrderLinkedListView [3, 2, 1]
```

같은 이유로 `List`와 `Deque`를 함께 구현한 **다른 라이브러리의 클래스**는 자바 21에서 다시 컴파일할 때 `reversed()`를 직접 재정의해야 해요. JEP 431이 밝힌 대표적인 소스 비호환이에요.

#### 맵의 세 가지 뷰

`SequencedMap`은 `keySet()`·`values()`·`entrySet()`의 순서 있는 버전 `sequencedKeySet()`·`sequencedValues()`·`sequencedEntrySet()`을 줘요. 실제 객체는 같을 때가 많지만(⑦에서 `LinkedHashMap.keySet()`도 `SequencedCollection`이었죠), 선언된 반환형이 `Set`이라 `reversed()`를 부르려면 `sequenced*` 쪽을 써야 해요. `lhm.sequencedKeySet().reversed()`가 "키를 거꾸로"예요(④).

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.2 | `SortedSet.first()`·`last()`, `SortedMap.firstKey()`·`lastKey()` | `@since 1.2` |
| 6 | `Deque.getFirst`·`getLast`·`descendingIterator`, `NavigableSet.descendingSet`, `NavigableMap.firstEntry`·`descendingMap` | `@since 1.6` |
| 21 | `SequencedCollection`·`SequencedSet`·`SequencedMap`을 기존 계층에 끼움, `Collections.unmodifiableSequenced*` | JEP 431 |

### 🔁 다른 언어로 치면

- **Kotlin**: 처음부터 `first()`·`last()`·`firstOrNull()`·`reversed()`·`asReversed()`가 확장 함수로 있었어요. `reversed()`는 **복사본**, `asReversed()`가 자바 21의 `reversed()` 같은 **뷰**예요.
- **Python**: `seq[0]`, `seq[-1]`, `reversed(seq)`(반복자). `dict`는 3.7부터 넣은 순서를 지키고 `reversed(d)`는 3.8부터 돼요.
- **C#**: LINQ의 `First()`·`Last()`·`Reverse()`가 모든 `IEnumerable<T>`에 붙어 있어요. 대신 `Last()`가 리스트가 아니면 끝까지 도는 O(n)일 수 있어요.
- **C++**: 시퀀스 컨테이너(`vector`·`deque`·`list`·`array`)는 `front()`·`back()`을 주고, 양방향 반복자를 가진 컨테이너(`set`·`map` 포함)는 `rbegin()`·`rend()`로 거꾸로 돌 수 있어요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`reversed()`는 뒤집힌 새 리스트를 만든다"
> **사실**: 원본을 거꾸로 보는 **뷰**예요(③). 원본이 바뀌면 뷰도 바뀌고, 뷰를 고치면 원본이 고쳐져요. 독립된 역순 리스트가 필요하면 `new ArrayList<>(list.reversed())`나 `List.copyOf(list.reversed())`로 복사하세요.

> [!bug] 🙅 흔한 오해: "`Collection`에도 `getFirst()`가 생겼다"
> **사실**: `Collection`이 아니라 `SequencedCollection`에 생겼어요. `Collection<E> c`로 받은 변수에서는 `getFirst()`를 못 불러요. 순서가 없는 컬렉션에서 "첫 원소"는 의미가 없으니까요. 꼭 하나 꺼내야 하면 `c.iterator().next()`예요.

### 🏭 20년차 실무 노트

- **매개변수 타입을 다시 보세요.** "순서가 중요한 컬렉션을 받는" 메서드가 지금까지 `List`나 `Collection`으로 받고 있었다면 `SequencedCollection`이 의도를 더 정확히 말해요. 반대로 순서가 상관없으면 여전히 `Collection`이 맞아요.
- **다른 JVM 언어·안드로이드와 함께 쓰는 라이브러리는 컴파일 대상 API를 고정하세요.** `javac --release 17`, Kotlin이면 `-Xjdk-release`처럼 **API 수준**을 맞추지 않으면, 빌드 JDK를 올리는 것만으로 새 메서드가 끼어들어 옛 런타임에서 깨질 수 있어요(🔥).

> [!danger] 🔥 실무 사고 — "JDK만 21로 올렸는데 옛 런타임에서 `NoSuchMethodError`"
> **증상**: 코드는 한 줄도 안 바꾸고 빌드 JDK만 17에서 21로 올렸는데, 그 결과물을 옛 런타임(JDK 17 서버, 안드로이드 15 미만 기기)에서 돌리자 `java.lang.NoSuchMethodError: 'java.lang.Object java.util.List.removeFirst()'`로 앱이 죽었어요.
> **원인**: Kotlin 코드의 `list.removeFirst()`는 원래 Kotlin 표준 라이브러리의 **확장 함수**를 부르고 있었어요. 그런데 JDK 21로 컴파일하자 `java.util.List`에 진짜 **멤버 메서드** `removeFirst()`가 생겼고, Kotlin은 "멤버가 확장보다 우선"이라 그쪽으로 연결해 버렸어요. 바이트코드 버전(`jvmTarget`)을 옛 버전으로 맞춰 둬도, 참조할 수 있는 **API 목록**은 빌드 JDK를 따라가서 막지 못했어요.
> **해결**: Kotlin 컴파일러에 `-Xjdk-release`(자바의 `--release`에 해당)를 줘서 컴파일할 때 보이는 JDK API를 대상 버전으로 제한했어요. 그러자 `removeFirst()`가 다시 확장 함수로 연결됐어요.
> **교훈**: 인터페이스에 메서드가 하나 늘어나는 것도 호환성 사건이에요. "바이트코드 버전"과 "쓸 수 있는 API 버전"은 다르고, 후자는 `--release`로 맞춰야 해요(20-09).

### 🎤 면접 포인트

> [!question]- Q. 자바 21의 Sequenced Collections는 무엇을 해결했나요?
> **답변 뼈대**: 자바에는 `List`·`Deque`·`SortedSet`·`LinkedHashSet`·`LinkedHashMap`처럼 순서가 정해진 컬렉션이 많았지만, 첫 원소와 마지막 원소를 꺼내거나 역순으로 도는 방법이 타입마다 달랐고, `LinkedHashSet`처럼 마지막 원소를 꺼낼 메서드가 아예 없는 경우도 있었습니다. 또 이들을 묶는 공통 타입이 없었습니다. JEP 431은 `SequencedCollection`·`SequencedSet`·`SequencedMap`을 기존 계층 사이에 넣어 `getFirst`·`getLast`·`addFirst`·`addLast`·`removeFirst`·`removeLast`·`reversed`와 맵의 `firstEntry`·`putFirst` 등을 통일했습니다. `reversed()`는 원본을 거꾸로 보는 뷰이고, `TreeSet`처럼 순서를 비교자가 정하는 컬렉션은 위치를 지정해 넣는 메서드에서 `UnsupportedOperationException`을 던집니다.
> **꼬리 질문** → "기존 코드와 충돌한 사례는?" → 새 메서드가 디폴트 메서드로 추가돼 같은 이름의 메서드와 부딪힐 수 있습니다. `List`와 `Deque`를 함께 구현한 클래스는 `reversed()`의 반환형을 맞춰 재정의해야 하고, Kotlin에서는 `removeFirst()` 확장 함수 호출이 JDK 21의 멤버 메서드로 연결돼 옛 런타임에서 `NoSuchMethodError`가 난 사례가 있습니다.

### 🔗 근거

- 실행 확인(JDK 25): `SeqDemo.java`(①~⑧), 퀴즈 1(`[9, 1, 2] [2, 1, 9]`), 퀴즈 2(`{a=10, c=3, b=20} a`)
- JDK 25 소스: `java.util.SequencedCollection`(디폴트 `addFirst`\~`removeLast`, 추상 `reversed()`), `SequencedMap`(`firstEntry`\~`sequencedEntrySet`), `List.getFirst`(빈 리스트면 `NoSuchElementException`), `LinkedList.reversed()`의 반환형 `LinkedList<E>`, `TreeSet.addFirst`의 `UnsupportedOperationException`
- JEP 431(Sequenced Collections) · [Jake Wharton, "Kotlin's JDK release compatibility flag"](https://jakewharton.com/kotlins-jdk-release-compatibility-flag/)
