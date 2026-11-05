---
id: "10-04"
title: fail-fast와 ConcurrentModificationException
part: "[[10-00_컬렉션_프레임워크_지도]]"
level: 3
since: "1.2"
checked_jdk: 25
status: review
prereq: ["[[10-03_Iterable·Iterator]]"]
aliases: [fail-fast, 페일 패스트, ConcurrentModificationException, CME, modCount, expectedModCount, checkForComodification, 구조 변경, structural modification, 반복 중 삭제, for-each remove 예외, 뒤에서 두 번째 원소 삭제, weakly consistent, 약한 일관성, fail-safe, 스냅숏 반복자, computeIfAbsent 재귀, subList ConcurrentModificationException]
tags: [java/collections, level/3, interview]
---

# 10-04. fail-fast와 ConcurrentModificationException — 반복자는 변경 횟수를 기억해요

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 반복자가 일회용 안내원이고, 반복 중에 지우려면 반복자의 `remove()`를 써야 한다는 걸 봤어요(10-03).
> **이 노트**는 "왜 그래야 하는지"를 파헤쳐요. 컬렉션은 구조가 바뀔 때마다 **`modCount`** 를 1씩 올리고, 반복자는 만들 때의 값을 기억했다가 매번 비교해요. 다르면 `ConcurrentModificationException`(CME)을 던져 **"반복 중에 누가 구조를 바꿨다"** 는 버그를 즉시 알려 줘요. 이름에 "Concurrent"가 들어 있지만 대부분은 **스레드 하나**에서 생긴다는 것, 예외가 안 나는 함정, 그리고 이 장치가 동시성 보호가 아니라는 것까지 봐요.
> **다음**은 가장 많이 쓰는 컬렉션의 속사정, `ArrayList`예요: [[10-05_ArrayList_내부_구조|10-05 ArrayList 내부 구조]]
>
> **본편** 약 25분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3

## 1. 한 문장으로, 그리고 비유

> **fail-fast 반복자는 만들어질 때 컬렉션의 변경 횟수(`modCount`)를 기억해 두고, `next()`를 부를 때마다 지금 값과 비교해서 다르면 바로 `ConcurrentModificationException`을 던지는 반복자예요. "이상하면 조용히 넘어가지 말고 즉시 실패하라"는 뜻이에요.**

> [!tip] 🏭 자바 공장 비유 — 재고 대장의 개정 번호
> 창고(컬렉션)에는 재고 대장이 있고, 선반 배치가 바뀔 때마다(넣기·빼기) 대장의 **개정 번호**가 하나씩 올라가요. 순회 안내원(반복자)은 출발할 때 개정 번호를 수첩에 적어 두고, 다음 칸으로 갈 때마다 대장의 번호와 수첩을 대조해요. 번호가 다르면 "내가 도는 동안 누가 선반을 바꿨다 — 지금 위치를 믿을 수 없다"며 **즉시 작업을 멈추고 경보**를 울려요. 안내원에게 직접 "이거 빼 주세요"라고 하면, 안내원이 빼면서 수첩의 번호도 고쳐 적으니 경보가 울리지 않아요.
>
> **비유가 깨지는 지점**: 진짜 대조는 매번 하지만, 자바의 반복자는 **`next()`에서만** 대조하고 `hasNext()`에서는 하지 않아요. 그래서 마지막 직전에 선반이 바뀌면 경보 없이 순회가 끝나 버리기도 해요(4절). 그리고 이 개정 번호는 여러 작업자가 동시에 쓰는 상황을 막아 주는 자물쇠가 **아니에요**(5절).

## 2. 그림으로 먼저 — `modCount`와 `expectedModCount`

🎬 그림으로 먼저 봐요.

![[10-04_fail-fast.svg]]

> [!note] 🎬 장면 해설
> ① for-each는 `list.iterator()`로 반복자를 만들어요(10-03). 반복자는 그 순간 리스트의 `modCount`(0)를 `expectedModCount`에 적어 둬요.
> ② `next()`는 먼저 `checkForComodification()`으로 두 숫자를 비교해요. 같으면 `cursor` 자리의 `"가"`를 주고 `cursor`를 1로 옮겨요.
> ③ 루프 안에서 `list.remove("가")`를 직접 부르면, 리스트는 뒤 원소를 한 칸씩 당기고 `modCount`를 1로 올려요. 반복자의 기억은 0 그대로예요.
> ④ 다음 `next()`에서 1 ≠ 0이라 `ConcurrentModificationException`이에요. 검사가 없었다면 `cursor` 1의 `"다"`를 줘서 당겨진 `"나"`를 **조용히 건너뛰었을** 거예요. 예외는 그걸 막아 주는 경보예요.
> ⑤ 반복자의 `it.remove()`는 지운 뒤 `cursor`를 되돌리고 `expectedModCount`를 `modCount`에 맞춰요(1 == 1). 그래서 다음 `next()`가 `"나"`를 정확히 줘요.
> ⑥ 함정: 뒤에서 두 번째(`"다"`)를 지우면 `size`가 3, `cursor`도 3이 돼서 `hasNext()`가 `false`예요. `hasNext()`는 비교를 하지 않으니 예외 없이 끝나고 `"라"`는 한 번도 보지 못해요.
> ⑦ 다섯 줄 요약이에요.

실습 `FailFast.java`의 ①이 ④ 장면 그대로예요.

```text
① for-each 중 list.remove("가") → ConcurrentModificationException @ ArrayList$Itr.checkForComodification
```

JDK 25의 `ArrayList.Itr`는 이렇게 생겼어요.

```java
private class Itr implements Iterator<E> {
    int cursor;                          // 다음에 줄 인덱스
    int lastRet = -1;                    // 마지막으로 준 인덱스
    int expectedModCount = modCount;     // 만들 때의 변경 횟수
    public boolean hasNext() { return cursor != size; }   // ← 비교 없음
    public E next() {
        checkForComodification();                         // ← 여기서 비교
        …
    }
    final void checkForComodification() {
        if (modCount != expectedModCount) throw new ConcurrentModificationException();
    }
}
```

`modCount`는 `AbstractList`의 `protected transient int modCount` 필드예요. `HashMap`·`TreeMap`·`PriorityQueue`는 `AbstractList`를 상속하지 않지만 각자 같은 이름의 필드를 두고 같은 방식으로 fail-fast 반복자를 줘요. 예외도 있어요. `ArrayDeque`에는 `modCount`가 아예 없고, 반복자가 "있어야 할 칸이 비어 있으면(null)" CME를 던지는 정도로만 지켜요. 그래서 for-each 중 `removeFirst()`는 예외 없이 지나가요(JDK 25 실험: `[2, 3, 4, 5]`가 남음). `add`·`removeLast`는 CME가 났지만, 이것도 보장이 아니라 우연에 가까워요.

**핵심 정리** — 구조 변경마다 `modCount++`, 반복자는 `expectedModCount`로 기억, `next()`에서 비교 → 다르면 CME. 반복자의 `remove()`는 기억까지 맞춘다.

## 3. 무엇이 "구조 변경"일까

`modCount`는 **크기가 바뀌거나 반복 순서가 흐트러지는 변경**에만 올라가요. 값만 바꾸는 건 구조 변경이 아니에요.

```text
③ for-each 중 list.set(0, "A") → 예외 없음 [A, 나, 다]
④ keySet 반복 중 put(있는 키) → 예외 없음 / put(새 키) → ConcurrentModificationException @ HashMap$HashIterator.nextNode
```

| 연산 | 구조 변경? |
|---|---|
| `add`, `remove`, `clear`, `addAll`, `removeIf`(지운 게 있으면) | ✅ |
| `ArrayList.set(i, x)`, 이미 있는 키의 `HashMap.put`, `Map.Entry.setValue` | ❌ (값만 바뀜) |
| `ArrayList.sort`, `replaceAll` | ⚠️ 구조 변경은 아니지만 JDK가 `modCount`를 올려요(자바 8부터). `replaceAll` 쪽에는 "언젠가 지울 증가"라는 `TODO(8203662)` 주석이 달려 있어요 |
| `LinkedHashMap`(접근 순서 모드)의 `get` | ✅ (순서가 바뀜, 10-11) |

예외가 나는 곳은 for-each만이 아니에요. 실습의 나머지도 같은 장치예요.

```text
⑤ list.forEach 안에서 add → ConcurrentModificationException @ ArrayList.forEach, 리스트 [1, 2, 3, 99]
⑥ 부모에 add 후 subList.size() → ConcurrentModificationException @ ArrayList$SubList.checkForComodification
⑦ 재귀 computeIfAbsent(fib) → ConcurrentModificationException @ HashMap.computeIfAbsent
```

- ⑤ `forEach(람다)`도 내부에서 `modCount`를 확인해요. 원소는 이미 추가된 뒤라는 것도 보세요(`[1, 2, 3, 99]`).
- ⑥ `subList`는 뷰(10-01)라서, 부모 리스트의 구조가 바뀌면 그 뒤로 뷰를 쓰는 순간 CME예요.
- ⑦ 메모이제이션을 `memo.computeIfAbsent(n, k -> fib(k-1) + fib(k-2))`로 짜면, 계산 함수 안에서 같은 맵에 또 넣게 돼요. `HashMap`은 자바 9부터 계산 전후의 `modCount`를 비교해 CME를 던져요(자바 8에서는 예외 없이 맵이 조용히 깨질 수 있었어요).

> [!example]- 🔮 예측해 보기: `CopyOnWriteArrayList`를 for-each로 돌면서 `add`하면? (클릭해서 정답 확인)
> ```java
> List<String> g = new CopyOnWriteArrayList<>(List.of("가", "나"));
> for (String s : g) g.add(s + "'");
> ```
> **정답**: 예외도 무한 루프도 없어요. `⑨ … 본 원소 [가, 나], 리스트 [가, 나, 가', 나']`
> **해설**: `CopyOnWriteArrayList`는 변경할 때마다 내부 배열을 **통째로 복사**해 새 배열로 바꿔요. 반복자는 만들 때의 배열을 붙잡고 있어서(스냅숏) 그 뒤의 변경을 보지 못하고, 그래서 CME도 없어요. 이런 반복자를 **fail-safe**(또는 스냅숏 반복자)라고 불러요. 대신 쓰기마다 O(n) 복사라 읽기가 압도적으로 많은 곳(리스너 목록 등)에만 써요(14-11).

**핵심 정리** — 구조 변경(크기·순서) = `modCount++`. `set`·있는 키 `put`은 아님. `forEach`, `subList`, `computeIfAbsent`도 같은 장치로 CME.

## 4. 함정 — 예외가 나지 않는 경우

### 뒤에서 두 번째 원소를 지우면

```text
② for-each 중 list.remove("다") → 예외 없음, 본 원소 [가, 나, 다], 남은 리스트 [가, 나, 라]
```

`"다"`를 꺼낸 뒤 `cursor`는 3이에요. 지우면 `size`도 3이 되고, `hasNext()`는 `cursor != size`만 보니 `false`를 돌려 루프가 끝나요. `next()`가 불리지 않으니 비교도 일어나지 않아요. 결과는 **예외 없이 `"라"`를 건너뛴** 루프예요. "테스트에서는 잘 돌았는데" 버그의 전형이에요. 테스트 데이터에서 지울 원소가 하필 뒤에서 두 번째였다면 예외를 한 번도 못 봤을 테니까요.

> [!warning] ⚠️ 함정: "예외가 안 났으니 반복 중 삭제가 괜찮다"
> 예외가 안 난 건 운이에요. 지울 위치에 따라 CME가 나거나, 조용히 원소를 건너뛰어요. 반복 중 삭제는 **항상** `iterator.remove()`나 `removeIf`로 하세요. 이 규칙에는 예외가 없어요.

### 다른 스레드가 바꿀 때

실습 `Race.java`는 한 스레드가 2천 개짜리 `ArrayList`를 for-each로 도는 동안 다른 스레드가 50개를 추가하는 걸 300번 반복해요. 세 번 실행한 결과예요.

```text
300번 시도 결과: {ConcurrentModificationException=2, 예외 없음=298}
300번 시도 결과: {예외 없음=300}
300번 시도 결과: {ConcurrentModificationException=8, 예외 없음=292}
```

대부분 "예외 없음"이에요. 두 스레드의 실행 시점이 겹치지 않았거나, 겹쳤어도 `modCount` 변경이 다른 스레드에 **보이지 않았기** 때문이에요(`modCount`는 `volatile`이 아니라서 메모리 가시성이 보장되지 않아요, 13장). `ArrayList` 문서는 이렇게 못 박아 둬요.

> "Fail-fast iterators throw ConcurrentModificationException on a best-effort basis. Therefore, it would be wrong to write a program that depended on this exception for its correctness: *the fail-fast behavior of iterators should be used only to detect bugs.*"

**핵심 정리** — `hasNext()`는 비교하지 않아 "뒤에서 두 번째 삭제"는 예외 없이 원소를 건너뜀. 멀티스레드에서는 CME가 날 수도 안 날 수도 있음(최선의 노력). CME에 기대는 코드는 틀린 코드.

## 5. 이름의 오해 — "Concurrent"인데 스레드 하나

`ConcurrentModificationException`의 "Concurrent"는 "**반복과 변경이 겹쳤다**"는 뜻이지 "여러 스레드"라는 뜻이 아니에요. 실제 CME의 대부분은 실습 ①처럼 **한 스레드 안에서** 반복 중에 컬렉션을 고친 코드에서 나요.

| 상황 | 해결 |
|---|---|
| 한 스레드, 반복 중 삭제 | `iterator.remove()`, `removeIf` |
| 한 스레드, 반복 중 추가 | 추가할 것을 따로 모았다가 반복이 끝난 뒤 `addAll`, 또는 `ListIterator.add` |
| 한 스레드, 맵을 돌며 값 바꾸기 | `entry.setValue`, `map.replaceAll((k, v) -> …)` |
| 재귀 `computeIfAbsent` | 재귀 결과를 먼저 계산한 뒤 `put`, 또는 메모이제이션을 맵 연산 밖에서 |
| 여러 스레드가 읽고 쓰기 | `ConcurrentHashMap`·`CopyOnWriteArrayList` 같은 동시성 컬렉션(14-11), 또는 잠금 |

동시성 컬렉션의 반복자는 fail-fast가 아니에요. `CopyOnWriteArrayList`는 반복자를 만든 순간의 배열을 그대로 도는 **스냅숏** 반복자라 이후 변경을 전혀 보지 않아요. `ConcurrentHashMap` 같은 나머지 대부분은 **약한 일관성**(weakly consistent)이라, 반복 중 변경이 있어도 예외를 던지지 않고 변경을 반영할 수도 안 할 수도 있다고 약속해요(14-11).

**핵심 정리** — CME의 "Concurrent"는 "반복과 변경의 겹침". 대부분 단일 스레드 버그. 멀티스레드는 fail-fast가 아니라 동시성 컬렉션이나 잠금으로 푼다.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 컬렉션은 구조 변경(크기·순서)마다 `modCount++`. `set`·있는 키 `put`은 구조 변경이 아님
> 2. fail-fast 반복자: 만들 때 `expectedModCount = modCount`, `next()`·`remove()`에서 비교 → 다르면 CME
> 3. 반복 중 삭제는 `iterator.remove()`(기억까지 맞춤) 또는 `removeIf`
> 4. `hasNext()`는 비교 안 함 → 뒤에서 두 번째를 지우면 예외 없이 마지막 원소를 건너뜀
> 5. `forEach` 람다, 부모가 바뀐 `subList`, 재귀 `computeIfAbsent`(9+)도 CME
> 6. "Concurrent" = 반복과 변경의 겹침. 대부분 단일 스레드 버그
> 7. 최선의 노력일 뿐 → 멀티스레드 안전 장치 아님. 동시성 컬렉션은 약한 일관성(예외 없음)

## 7. ✅ 스스로 설명해 보기

- [ ] `modCount`와 `expectedModCount`로 CME가 나는 과정을 설명할 수 있다
- [ ] `iterator.remove()`가 안전한 이유를 필드 수준에서 말할 수 있다
- [ ] 반복 중 삭제가 예외 없이 원소를 건너뛰는 경우를 예로 들 수 있다
- [ ] "구조 변경"과 아닌 것을 구분할 수 있다
- [ ] CME를 멀티스레드 동기화 수단으로 쓰면 안 되는 이유를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 각각 CME가 날까? (클릭해서 정답 확인)
> ```java
> List<Integer> a = new ArrayList<>(List.of(1, 2, 3, 4));
> // (1)
> for (Integer x : a) if (x == 1) a.remove(x);
> // (2) a를 다시 [1, 2, 3, 4]로 만든 뒤
> for (Integer x : a) if (x == 3) a.remove(x);
> // (3) a를 다시 [1, 2, 3, 4]로 만든 뒤
> for (int i = 0; i < a.size(); i++) if (a.get(i) == 1) a.remove(i);
> // (4) Map<String,Integer> m = new HashMap<>(Map.of("a", 1, "b", 2));
> for (var e : m.entrySet()) e.setValue(e.getValue() * 10);
> ```
> **정답**: (1) CME, (2) 예외 없음(`4`를 건너뜀), (3) 예외 없음(반복자를 안 쓰니까. 대신 원소를 건너뛸 수 있음, 10-03), (4) 예외 없음(값만 바뀜, 결과 `{a=10, b=20}`)
> **해설**: (2)는 `3`이 뒤에서 두 번째라 4절의 함정이에요. (3)은 반복자가 없으니 `modCount` 비교도 없어요. 대신 인덱스가 당겨지는 문제가 있죠. (4)의 `setValue`는 구조 변경이 아니라서 맵을 돌며 값을 고치는 정석이에요. 참고로 (1)의 `a.remove(x)`는 `x`가 `Integer`라 **값으로** 지우는 `remove(Object)`가 골라져요.

> [!example]- 🧩 퀴즈 2: 이 메모이제이션은 왜 실패할까? 어떻게 고칠까? (클릭해서 정답 확인)
> ```java
> static Map<Integer, Long> memo = new HashMap<>();
> static long fib(int n) {
>     if (n < 2) return n;
>     return memo.computeIfAbsent(n, k -> fib(k - 1) + fib(k - 2));
> }
> fib(30);
> ```
> **정답**: `ConcurrentModificationException`(at `HashMap.computeIfAbsent`)이 나요. 계산 함수 안의 `fib(k - 1)`이 같은 맵에 `computeIfAbsent`로 값을 넣어서, 바깥 `computeIfAbsent`가 보기엔 계산 도중에 맵의 구조가 바뀌었기 때문이에요.
> **해설**: `computeIfAbsent`의 계산 함수는 **그 맵을 고치면 안 된다**고 문서에 적혀 있어요. 고치는 법은 재귀 계산을 맵 연산 밖으로 빼는 거예요.
> ```java
> Long cached = memo.get(n);
> if (cached != null) return cached;
> long v = fib(n - 1) + fib(n - 2);
> memo.put(n, v);
> return v;
> ```
> `ConcurrentHashMap`에서 같은 코드를 쓰면 자바 9부터 `IllegalStateException: Recursive update`가 나요(14-11).

> [!success] ➡️ 다음 노트
> [[10-05_ArrayList_내부_구조|10-05 ArrayList 내부 구조]] — `modCount`가 사는 곳, `ArrayList`의 속을 열어 봐요. 배열이 가득 차면 어떻게 늘어나는지(1.5배), 그 복사 비용이 왜 평균 O(1)인지 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`next()`의 이중 방어, `forEach`·`removeIf`의 검사 위치, `HashMap`의 계산 전후 비교, fail-fast의 비용) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/10-04/` (`FailFast.java`, `Race.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/10-04
> javac -d out FailFast.java Race.java
> java -cp out FailFast      # ①~⑨ 단일 스레드 CME와 예외가 안 나는 경우
> java -cp out Race          # 멀티스레드: 실행할 때마다 결과가 달라요
> ```
> **변형 과제**
> 1. `FailFast` ②를 `LinkedList`로 바꿔 보세요. 뒤에서 두 번째를 지울 때 결과가 같은가요? `LinkedList.ListItr.hasNext()`의 구현(`nextIndex < size`)을 찾아보세요.
> 2. ②를 `HashMap`의 `keySet()`으로 바꿔 보세요. 해시맵의 반복자는 `hasNext()`가 `next != null`이라 결과가 어떻게 달라질까요?
> 3. `Race`의 리더 루프를 `synchronized (list) { … }`로, 라이터의 `add`도 `synchronized (list)`로 감싸면 결과가 어떻게 바뀌나요?

### 🔬 내부 동작

#### `next()`의 이중 방어

`ArrayList.Itr.next()`는 `modCount` 비교 말고도 방어선이 하나 더 있어요.

```java
public E next() {
    checkForComodification();
    int i = cursor;
    if (i >= size) throw new NoSuchElementException();
    Object[] elementData = ArrayList.this.elementData;
    if (i >= elementData.length) throw new ConcurrentModificationException();   // ← 두 번째 방어
    cursor = i + 1;
    return (E) elementData[lastRet = i];
}
```

다른 스레드가 원소를 지우고 `trimToSize()`로 배열까지 줄였는데 `modCount` 변경이 아직 보이지 않는 경우, `cursor`가 배열 길이를 넘을 수 있어요. 그대로 접근하면 `ArrayIndexOutOfBoundsException`이 날 텐데, 이걸 CME로 바꿔 "동시 변경"이라는 원인을 알려 줘요. `remove()`도 내부의 `IndexOutOfBoundsException`을 잡아 CME로 바꿔요.

#### `forEach`·`removeIf`는 어디서 검사할까

자바 8의 `ArrayList.forEach`는 반복자를 만들지 않고 배열을 직접 돌면서, 루프 조건에 `modCount == expectedModCount`를 넣고 끝에서 한 번 더 확인해요.

```java
for (int i = 0; modCount == expectedModCount && i < size; i++) action.accept(elementAt(es, i));
if (modCount != expectedModCount) throw new ConcurrentModificationException();
```

그래서 람다 안에서 리스트를 바꾸면 그다음 원소부터는 돌지 않고 CME를 던져요(실습 ⑤). `removeIf`는 지울 위치를 비트 집합에 먼저 표시하고, 술어(predicate) 호출이 다 끝난 뒤 한 번에 당겨요. 술어 안에서 리스트를 바꾸면 역시 CME예요.

#### `HashMap`의 계산 전후 비교

`HashMap.computeIfAbsent`·`compute`·`merge`는 사용자 함수를 부르기 전 `int mc = modCount;`를 저장하고, 부른 뒤 `if (mc != modCount) throw new ConcurrentModificationException();`으로 확인해요(JDK 25 소스). 계산 함수가 같은 맵을 고치면, 함수가 돌아온 뒤 넣으려는 칸의 위치(버킷 배열이 리사이즈됐을 수도 있음)를 더는 믿을 수 없기 때문이에요. 자바 8에서는 이 검사가 없어서, 재귀 `computeIfAbsent`가 `get`으로 찾을 수 없는 항목을 만드는 등 맵을 조용히 망가뜨렸어요(JDK-8071667, 자바 9에서 CME로 바뀜).

#### fail-fast의 비용

`modCount` 증가는 필드 하나의 `++`이고, 비교는 `int` 두 개의 비교예요. JIT 후에는 거의 공짜에 가까워요. 대신 `modCount`는 `volatile`이 아니라서 멀티스레드 감지는 보장하지 못해요. 감지를 보장하려면 모든 접근을 동기화해야 하는데, 그 비용을 단일 스레드 사용자 모두에게 물릴 수는 없었던 거예요. "버그 탐지용 경보, 비용은 최소"라는 설계예요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.2 | 컬렉션 프레임워크의 fail-fast 반복자, `ConcurrentModificationException`, `modCount` | `@since 1.2` |
| 5 | `java.util.concurrent`의 약한 일관성 반복자(`ConcurrentHashMap`), 스냅숏 반복자(`CopyOnWriteArrayList`) | JSR 166 |
| 8 | `forEach`·`removeIf`·`replaceAll`·`sort`에서도 `modCount` 검사 | JSR 335 |
| 9 | `HashMap.computeIfAbsent` 등이 계산 함수의 맵 변경을 CME로 감지, `ConcurrentHashMap`은 `IllegalStateException("Recursive update")` | JDK-8071667 · JDK-8062841 |

### 🔁 다른 언어로 치면

- **Python**: `for k in d: d[k2] = …`처럼 딕셔너리를 돌면서 크기를 바꾸면 `RuntimeError: dictionary changed size during iteration`이에요. 자바의 CME와 같은 발상이에요. 반면 리스트를 돌면서 지우면 예외 없이 원소를 건너뛰어요(자바의 인덱스 for문 + `remove(i)`와 같은 문제).
- **C#**: `foreach` 중에 `List<T>`를 고치면 `InvalidOperationException: Collection was modified`예요. 내부에 `_version` 필드가 있어 자바의 `modCount`와 같은 원리인데, 더 엄격해요. 인덱서로 값만 바꿔도(`list[0] = x`) 버전이 오르고, 마지막 원소 다음의 `MoveNext`에서도 버전을 확인해서 "끝에서 지우면 그냥 지나가는" 구멍이 없어요.
- **C++**: 반복자 무효화(iterator invalidation)가 **정의되지 않은 동작**이에요. 경보도 없이 엉뚱한 메모리를 읽을 수 있어요. 자바의 fail-fast가 얼마나 친절한지 알 수 있는 비교예요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "CME는 멀티스레드에서만 난다"
> **사실**: 이름 때문에 생긴 오해예요. 대부분 스레드 하나에서 for-each 안에 `remove`/`add`를 부른 코드에서 나요. 스택 트레이스에 다른 스레드의 흔적이 없다면 반복 루프 안을 먼저 보세요.

> [!bug] 🙅 흔한 오해: "CME가 안 나면 동시 접근이 안전하다는 뜻이다"
> **사실**: fail-fast는 최선의 노력이에요. `Race` 실습처럼 대부분은 예외 없이 지나가고, 그사이 데이터가 깨질 수 있어요(`ArrayList`에 동시에 `add`하면 원소가 사라지거나 `null`이 끼어요). 여러 스레드가 쓰면 동시성 컬렉션이나 잠금을 쓰세요.

> [!bug] 🙅 흔한 오해: "`Collections.synchronizedList`로 감싸면 for-each도 안전하다"
> **사실**: `synchronizedList`는 메서드 하나하나를 동기화할 뿐, 반복 **전체**를 묶어 주지 않아요. 문서에도 "반복할 때는 사용자가 직접 `synchronized (list) { … }`로 감싸야 한다"고 적혀 있어요. 감싸지 않으면 다른 스레드의 변경으로 CME가 날 수 있어요(14-11).

### 🏭 20년차 실무 노트

- **CME 스택 트레이스는 "어디서 반복했는가"를 가리켜요.** 맨 위는 `checkForComodification`, 그 아래가 `Itr.next`, 그다음 프레임이 for-each가 있는 여러분 코드의 줄이에요. 변경은 그 루프 **안**(직접 또는 루프에서 부른 메서드 깊숙이)에서 일어났어요. 루프 안에서 부르는 메서드가 같은 컬렉션을 건드리는지 찾으세요. 이벤트 리스너 목록을 돌며 이벤트를 쏘는데, 리스너가 자기 자신을 등록 해제하는 게 대표적이에요.
- **리스너 목록에는 `CopyOnWriteArrayList`.** 등록·해제는 드물고 순회(이벤트 발송)는 잦은 리스너 목록은 스냅숏 반복자가 정답이에요. 순회 중 해제해도 예외가 없고, 다음 발송부터 반영돼요.
- **CME를 `catch`로 삼키지 마세요.** "가끔 CME가 나서 `try-catch`로 감쌌다"는 코드는 버그를 숨긴 것이에요. 원인은 반복 중 변경이고, 그대로 두면 원소가 빠지거나 데이터가 깨져요.

> [!danger] 🔥 실무 사고 — "만료 세션 정리가 가끔만 실패해요"
> **증상**: 웹 서버의 세션 정리 스케줄러가 `Map<String, Session> sessions`(`HashMap`)를 돌며 만료된 세션을 `sessions.remove(id)`로 지웠어요. 대부분은 잘 돌았는데, 가끔 `ConcurrentModificationException`으로 스케줄러 작업이 죽고, 그 뒤로 만료 세션이 쌓여 메모리가 늘었어요. 스케줄 작업이 예외로 죽으면 다음 실행이 취소되는 것도 몰랐어요(14-04).
> **원인**: 두 가지가 겹쳤어요. 첫째, 정리 루프 자체가 for-each 안에서 `sessions.remove`를 불렀어요(단일 스레드 CME, 지운 세션이 마침 반복 순서상 맨 마지막 하나뿐이면 예외 없이 지나갔어요. `HashMap`의 `hasNext()`는 "다음 노드가 있나"만 보거든요). 둘째, 요청 처리 스레드들이 같은 `HashMap`에 세션을 넣고 있었어요(멀티스레드 경쟁, CME가 날 수도 안 날 수도 있음).
> **해결**: 맵을 `ConcurrentHashMap`으로 바꾸고, 정리는 `sessions.values().removeIf(Session::isExpired)`로 바꿨어요. 스케줄 작업 본문은 `try-catch`로 감싸 로그를 남기고 다음 실행이 계속되게 했어요.
> **교훈**: CME는 "반복 중 변경" 버그의 신호예요. 단일 스레드라면 `removeIf`로, 여러 스레드가 함께 쓰는 컬렉션이라면 동시성 컬렉션으로 원인을 고치세요.

### 🎤 면접 포인트

> [!question]- Q. `ConcurrentModificationException`은 언제, 어떻게 발생하나요?
> **답변 뼈대**: `ArrayList`·`HashMap` 같은 컬렉션은 원소 추가·삭제처럼 구조가 바뀔 때마다 `modCount`를 증가시킵니다. 반복자는 생성될 때의 값을 `expectedModCount`로 저장해 두고, `next()`를 호출할 때마다 둘을 비교해서 다르면 `ConcurrentModificationException`을 던집니다. 이름과 달리 대부분 단일 스레드에서 for-each 안에서 컬렉션의 `remove`·`add`를 직접 호출할 때 발생하고, 반복자의 `remove()`나 `removeIf`를 쓰면 기대값도 함께 갱신되어 안전합니다. 다만 이 fail-fast 동작은 최선의 노력일 뿐이라 `hasNext()`에서는 비교하지 않아 예외 없이 원소를 건너뛰는 경우가 있고, 멀티스레드 상황에서는 감지를 보장하지 않으므로 동시성 컬렉션을 써야 합니다.
> **꼬리 질문** → "fail-fast와 fail-safe(약한 일관성)의 차이는?" → fail-fast는 반복 중 변경을 감지하면 즉시 예외를 던지고, `CopyOnWriteArrayList`의 반복자는 생성 시점의 스냅숏을 돌아 변경을 보지 않으며, `ConcurrentHashMap`의 반복자는 약한 일관성이라 예외 없이 변경을 반영할 수도 안 할 수도 있습니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4.1): `FailFast.java`(①~⑨), `Race.java`(300회 × 3번, 실행마다 다름), 퀴즈 1·2
- JDK 25 소스: `java.util.ArrayList`(`Itr`, `forEach`, 클래스 Javadoc의 fail-fast 문단), `AbstractList.modCount`, `HashMap.computeIfAbsent`·`compute`·`merge`의 `mc != modCount` 검사, `ConcurrentModificationException`(`@since 1.2`)
- JDK-8071667(HashMap.computeIfAbsent의 재귀 변경) · `Collections.synchronizedList` Javadoc(반복 시 수동 동기화)
