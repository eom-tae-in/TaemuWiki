---
id: "10-03"
title: Iterable·Iterator
part: "[[10-00_컬렉션_프레임워크_지도]]"
level: 2
since: "1.2"
checked_jdk: 25
status: review
prereq: ["[[10-02_시간복잡도로_고르는_자료구조]]", "[[03-10_반복문]]"]
aliases: [Iterable, Iterator, 반복자, 이터레이터, 향상된 for문, for-each, 향상된 for문의 정체, hasNext, next, Iterator.remove, ListIterator, forEachRemaining, Iterable.forEach, NoSuchElementException, "for-each not applicable to expression type", entrySet 반복, Enumeration asIterator, Spliterator]
tags: [java/collections, level/2, interview]
---

# 10-03. Iterable·Iterator — 향상된 for문의 정체

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 연결 리스트를 `get(i)`로 돌면 O(n²), for-each로 돌면 O(n)이라는 걸 봤어요(10-02 퀴즈). 차이는 **반복자**에 있었어요.
> **이 노트**는 모든 컬렉션을 한 줄씩 훑는 공통 장치, `Iterable`과 `Iterator`를 다뤄요. 향상된 for문(for-each)이 컴파일되면 무엇이 되는지 바이트코드로 확인하고, 반복하면서 안전하게 지우는 `Iterator.remove`, 양방향으로 움직이며 고치는 `ListIterator`, 그리고 **내가 만든 클래스를 for-each에 쓰는 법**까지 익혀요.
> **다음**은 반복 중에 컬렉션이 바뀌면 생기는 일, fail-fast예요: [[10-04_fail-fast와_ConcurrentModificationException|10-04 fail-fast와 ConcurrentModificationException]]
>
> **본편** 약 25분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2

## 1. 한 문장으로, 그리고 비유

> **`Iterable`은 "반복자를 만들어 줄 수 있다"는 약속(`iterator()`)이고, `Iterator`는 "다음 것이 있나(`hasNext`)·다음 것을 줘(`next`)"를 하는 일회용 안내원이에요. for-each는 이 둘로 바뀌는 문법 설탕이에요.**

> [!tip] 🏭 자바 공장 비유 — 창고마다 다른 순회 안내원
> 창고 구조는 제각각이에요. 긴 선반은 칸 번호를 1씩 올리며 돌고, 고리로 이은 상자는 고리를 따라가고, 서가는 가나다순으로 나무를 타고 내려가요. 작업자가 창고마다 다른 순회법을 외우면 힘들겠죠. 그래서 모든 창고는 **순회 안내원**(`Iterator`)을 한 명씩 내보내 줘요(`iterator()`). 안내원은 창고 구조를 알고, 작업자는 "다음 있어요?(`hasNext`)", "다음 거 주세요(`next`)" 두 마디만 하면 돼요. 안내원은 **일회용**이라 한 바퀴 돌면 끝나고, 다시 돌려면 창고에 새 안내원을 요청해요.
>
> **비유가 깨지는 지점**: 진짜 안내원은 창고가 바뀌면 알아서 대처하겠지만, 자바의 반복자는 순회 중에 **다른 사람이 창고를 고치면** 대부분 바로 작업을 멈추고 예외를 던져요(10-04). 순회 중에 지우려면 안내원에게 직접 "이거 빼 주세요(`remove`)"라고 해야 해요.

## 2. for-each는 무엇으로 바뀔까

실습 `ForEach.java`의 두 메서드를 컴파일하고 `javap -c`로 보면 이래요.

```java
static int sumList(List<Integer> list) { int sum = 0; for (int x : list) sum += x; return sum; }
static int sumArray(int[] arr)         { int sum = 0; for (int x : arr)  sum += x; return sum; }
```

```text
sumList:
   3: invokeinterface List.iterator:()Ljava/util/Iterator;
  10: invokeinterface Iterator.hasNext:()Z
  15: ifeq          38
  19: invokeinterface Iterator.next:()Ljava/lang/Object;
  24: checkcast     java/lang/Integer
  27: invokevirtual Integer.intValue:()I
  35: goto          9
sumArray:
   5: arraylength
  13: if_icmpge     33
  19: iaload
  30: goto          10
```

자바 코드로 옮기면 이래요(JLS §14.14.2).

```java
// 컬렉션(Iterable)일 때
for (Iterator<Integer> it = list.iterator(); it.hasNext(); ) {
    int x = it.next();          // checkcast Integer(09-06) + 언박싱(07-11)
    sum += x;
}
// 배열일 때 — 반복자가 아니라 인덱스 루프
int[] a = arr;                      // 배열을 숨은 변수에 한 번 복사해 둬요(설명용 이름)
for (int i = 0; i < a.length; i++) {
    int x = a[i];
    sum += x;
}
```

그래서 for-each의 오른쪽에는 **배열이나 `Iterable`** 만 올 수 있어요. `Stream`이나 `Map`을 넣으면 컴파일 오류예요(실습 `NotIterable.java`).

```text
NotIterable.java:7: error: for-each not applicable to expression type
  required: array or java.lang.Iterable
  found:    Stream<String>
NotIterable.java:8: error: for-each not applicable to expression type
  required: array or java.lang.Iterable
  found:    Map<String,Integer>
```

`Map`은 `entrySet()`·`keySet()`·`values()` 뷰를 돌아요(10-01). 키와 값이 둘 다 필요하면 **`entrySet()`** 을 쓰세요. `keySet()`을 돌면서 `map.get(k)`를 부르면 같은 키를 두 번 찾는 셈이에요.

```java
for (Map.Entry<String, Integer> e : stock.entrySet()) use(e.getKey(), e.getValue());
stock.forEach((k, v) -> use(k, v));        // 8+: Map.forEach
```

**핵심 정리** — for-each = 컬렉션이면 `iterator()`·`hasNext()`·`next()` 루프, 배열이면 인덱스 루프. 오른쪽엔 배열이나 `Iterable`만. 맵은 `entrySet()`으로.

## 3. `Iterator`와 `Iterable`의 모양

```java
public interface Iterable<T> {                       // java.lang, 1.5
    Iterator<T> iterator();
    default void forEach(Consumer<? super T> action) { … }   // 8
    default Spliterator<T> spliterator() { … }                // 8 (스트림·병렬 처리용, 11장)
}
public interface Iterator<E> {                       // java.util, 1.2
    boolean hasNext();
    E next();                                        // 없으면 NoSuchElementException
    default void remove() { throw new UnsupportedOperationException("remove"); }   // 선택적 연산
    default void forEachRemaining(Consumer<? super E> action) { … }               // 8
}
```

- `Iterator`(1.2)가 먼저 생겼고, for-each(자바 5)를 만들면서 "반복자를 만들어 주는 것"인 `Iterable`이 `java.lang`에 추가됐어요. `Collection`이 `Iterable`을 상속하니 모든 컬렉션이 for-each에 쓰여요.
- 반복자는 **일회용**이에요. 다 쓴 반복자에 `next()`를 부르면 `NoSuchElementException`이에요. 다시 돌려면 `iterator()`로 새로 받아요.

```text
② 다 쓴 반복자 hasNext()=false, 새 반복자 hasNext()=true
   다 쓴 반복자에 next() → NoSuchElementException
⑥ 두 개 꺼낸 뒤 forEachRemaining → [3, 4, 5]
```

### 내가 만든 클래스를 for-each에 쓰기

`Iterable<T>`를 구현하면 돼요. 실습의 `Range`는 원소를 저장하지 않고 **계산해서** 내줘요.

```java
record Range(int from, int to) implements Iterable<Integer> {
    @Override public Iterator<Integer> iterator() {
        return new Iterator<>() {
            int next = from;
            @Override public boolean hasNext() { return next < to; }
            @Override public Integer next() {
                if (!hasNext()) throw new NoSuchElementException();   // 규약: 없으면 이 예외
                return next++;
            }
        };
    }
}
for (int i : new Range(3, 8)) …        // ① 3 4 5 6 7
```

반복자마다 자기 위치(`next`)를 따로 들고 있으니, 같은 `Range`로 for-each를 여러 번, 심지어 동시에 겹쳐 돌려도 서로 간섭하지 않아요. 이게 `Iterable`과 `Iterator`를 나눈 이유예요.

> [!example]- 🔮 예측해 보기: `Range`의 반복자로 `remove()`를 부르면? (클릭해서 정답 확인)
> ```java
> new Range(0, 2).iterator().remove();
> ```
> **정답**: `UnsupportedOperationException`이에요.
> **해설**: `Iterator.remove`는 **선택적 연산**이고(10-01), 기본 구현(자바 8의 default 메서드)이 `UnsupportedOperationException("remove")`를 던져요. `Range`는 저장한 원소가 없으니 지울 것도 없어서 재정의하지 않았어요. 자바 7까지는 `remove`가 default가 아니라서 반복자를 만들 때마다 이 예외를 던지는 `remove`를 직접 써야 했어요.

**핵심 정리** — `Iterable` = 반복자를 만드는 쪽(여러 번), `Iterator` = 한 바퀴 도는 쪽(일회용). `Iterable<T>`를 구현하면 내 클래스도 for-each 가능. `next()`는 끝에서 `NoSuchElementException`.

## 4. 반복하면서 지우기 — `Iterator.remove`

for-each 안에서 `list.remove(x)`를 부르면 대부분 `ConcurrentModificationException`이 나요(10-04). 반복 중에 지우려면 **반복자에게** 지워 달라고 해야 해요.

```java
List<String> words = new ArrayList<>(List.of("사과", "", "배", "", "감"));
for (Iterator<String> it = words.iterator(); it.hasNext(); )
    if (it.next().isEmpty()) it.remove();          // 방금 next()로 받은 원소를 지운다
// ③ [사과, 배, 감]
```

규칙이 있어요. `remove()`는 **`next()` 한 번에 한 번만**, 그리고 `next()` 뒤에만 부를 수 있어요. 어기면 `IllegalStateException`이에요.

자바 8부터는 대부분 이렇게 한 줄이면 돼요.

```java
words.removeIf(String::isEmpty);      // Collection.removeIf (8) — 내부에서 반복자·일괄 삭제로 처리
```

`ArrayList.removeIf`는 지울 위치를 먼저 표시해 두고 **한 번에 당겨** 정리해서, 반복자로 하나씩 지우는 것(지울 때마다 뒤를 당김, O(n²) 가능)보다 빨라요.

> [!warning] ⚠️ 함정: 인덱스 for문으로 지우면 원소를 건너뛰어요
> `for (int i = 0; i < list.size(); i++) if (조건) list.remove(i);`는 예외는 안 나지만, 지운 자리로 다음 원소가 당겨 와서 `i++`가 그 원소를 **건너뛰어요**. `["", "", "배"]`에서 빈 문자열을 지우면 `["", "배"]`가 남아요. 꼭 인덱스로 지워야 하면 **뒤에서부터** 돌거나, `removeIf`를 쓰세요.

**핵심 정리** — 반복 중 삭제는 `iterator.remove()`(next 뒤 한 번) 또는 `removeIf`. 인덱스 for문 + `remove(i)`는 원소를 건너뛴다.

## 5. `ListIterator` — 양방향, 제자리 고치기

`List`는 더 강한 반복자 `ListIterator`를 줘요. 뒤로도 가고(`hasPrevious`·`previous`), 지금 위치를 알고(`nextIndex`·`previousIndex`), 방금 지나온 원소를 바꾸거나(`set`) 그 자리에 끼워 넣을(`add`) 수 있어요.

```java
List<String> todo = new ArrayList<>(List.of("기획", "개발", "배포"));
ListIterator<String> li = todo.listIterator();
while (li.hasNext()) {
    String s = li.next();
    if (s.equals("개발")) { li.set("개발(완료)"); li.add("테스트"); }
}
while (li.hasPrevious()) … li.previousIndex() + ":" + li.previous() …
```

```text
④ set·add 후 → [기획, 개발(완료), 테스트, 배포] / 거꾸로 → 3:배포 2:테스트 1:개발(완료) 0:기획
```

`ListIterator`의 위치는 원소 **위**가 아니라 원소 **사이**에 있어요(커서). `next()`는 커서 뒤의 원소를 주고 커서를 한 칸 옮겨요. `add`는 커서 자리에 끼워 넣고, 끼운 원소 뒤로 커서를 옮겨요. 그래서 `add("테스트")` 뒤의 `next()`는 `"배포"`예요. `LinkedList`에서는 이 `add`·`remove`가 진짜 O(1)이에요. 위치를 이미 들고 있으니까요(10-06).

**핵심 정리** — `ListIterator` = 양방향 + 인덱스 + `set`·`add`. 커서는 원소 사이. `LinkedList`의 O(1) 중간 삽입은 이걸로만 가능.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. for-each = `Iterable`이면 `iterator()`·`hasNext()`·`next()` 루프, 배열이면 인덱스 루프(JLS §14.14.2)
> 2. for-each 오른쪽은 배열이나 `Iterable`만 → `Map`은 `entrySet()`(키·값 함께), `Stream`은 안 됨
> 3. `Iterable`(1.5, `java.lang`) = 반복자 공장, `Iterator`(1.2) = 일회용 안내원
> 4. `next()`는 끝에서 `NoSuchElementException`, `remove()`는 선택적 연산(기본 UOE), next 뒤 한 번만
> 5. `Iterable<T>` 구현 → 내 클래스도 for-each. 반복자마다 위치를 따로 가지므로 겹쳐 돌려도 OK
> 6. 반복 중 삭제: `iterator.remove()` 또는 `removeIf`(8). 인덱스 for + `remove(i)`는 건너뜀
> 7. `ListIterator`: 양방향, `set`·`add`, 커서는 원소 사이

## 7. ✅ 스스로 설명해 보기

- [ ] for-each가 컬렉션과 배열에서 각각 무엇으로 바뀌는지 말할 수 있다
- [ ] `Iterable`과 `Iterator`를 왜 나눴는지 설명할 수 있다
- [ ] 내 클래스를 for-each에 쓰려면 무엇을 구현해야 하는지 코드로 보일 수 있다
- [ ] 반복 중에 원소를 안전하게 지우는 두 가지 방법을 말할 수 있다
- [ ] `Map`의 키와 값을 함께 도는 가장 좋은 방법을 말할 수 있다

> [!example]- 🧩 퀴즈 1: 출력은? (클릭해서 정답 확인)
> ```java
> List<Integer> nums = new ArrayList<>(List.of(2, 2, 3, 4, 4));
> for (int i = 0; i < nums.size(); i++)
>     if (nums.get(i) % 2 == 0) nums.remove(i);
> System.out.println(nums);
> ```
> **정답**: `[2, 3, 4]`
> **해설**: i=0에서 `2`를 지우면 뒤가 당겨져 `[2, 3, 4, 4]`가 되고, i=1로 넘어가며 새로 0번에 온 `2`를 **건너뛰어요**. i=1의 `3`은 홀수, i=2의 `4`를 지우면 `[2, 3, 4]`, i=3은 크기 3이라 끝나요. 의도대로 짝수를 다 지우려면 `nums.removeIf(n -> n % 2 == 0)` → `[3]`이에요. 또 하나 조심할 것: `nums.remove(i)`는 `int`라서 **인덱스**로 지우는 `remove(int)`가 골라져요. 값 `2`를 지우려면 `nums.remove(Integer.valueOf(2))`예요(03-15의 오버로딩 해석).

> [!example]- 🧩 퀴즈 2: 이 `Iterable`은 for-each를 두 번 돌면 무엇을 출력할까? (클릭해서 정답 확인)
> ```java
> Iterator<String> shared = List.of("가", "나").iterator();
> Iterable<String> once = () -> shared;           // 같은 반복자를 매번 돌려준다
> for (String s : once) System.out.print(s);
> for (String s : once) System.out.print(s);
> ```
> **정답**: `가나` (두 번째 for-each는 아무것도 출력하지 않아요)
> **해설**: `Iterable`은 람다 하나로 만들 수 있는 함수형 인터페이스 모양이에요(`iterator()` 하나). 그런데 이 구현은 **같은 반복자**를 매번 돌려줘서, 첫 번째 for-each가 다 써 버린 반복자를 두 번째가 받아요. 그래서 `iterator()`는 호출될 때마다 **새** 반복자를 만들어야 해요. `(Iterable<T>) stream::iterator`로 스트림을 for-each에 넣는 요령도 **한 번만** 돌 수 있어요. 다만 두 번째 for-each는 조용히 끝나지 않고 `IllegalStateException: stream has already been operated upon or closed`가 나요.

> [!success] ➡️ 다음 노트
> [[10-04_fail-fast와_ConcurrentModificationException|10-04 fail-fast와 ConcurrentModificationException]] — 반복하는 도중에 컬렉션을 직접 고치면 왜 예외가 날까요? 반복자가 변경을 알아채는 장치 `modCount`를 그림으로 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`ArrayList.Itr`의 구조, 배열 for-each의 숨은 변수, 외부 반복 대 내부 반복, `Enumeration`과 `Spliterator`) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/10-03/` (`ForEach.java`, `Iterators.java`, `NotIterable.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/10-03
> javac -d out ForEach.java Iterators.java
> java -cp out Iterators         # ①~⑥ 내 Iterable, 일회용 반복자, remove, ListIterator, entrySet, forEachRemaining
> javap -c -cp out ForEach       # for-each가 반복자 루프·인덱스 루프로 바뀐 모습
> javac -d out NotIterable.java  # 일부러 실패: Stream·Map은 Iterable이 아님
> ```
> **변형 과제**
> 1. `Range`를 `record Range(int from, int to, int step)`으로 바꿔 `for (int i : new Range(0, 10, 3))`이 `0 3 6 9`를 내게 해 보세요. `step`이 음수면?
> 2. 퀴즈 1의 리스트를 `LinkedList`로 바꾸고 `Iterator.remove`로 짝수를 지워 보세요. `ArrayList`와 지우는 비용이 어떻게 다를까요?
> 3. `ForEach.sumArray`의 for-each 안에서 `arr = new int[]{100};`으로 배열 변수를 바꿔 보세요. 합계가 바뀌나요? `javap -c`로 이유를 찾아보세요.

### 🔬 내부 동작

#### `ArrayList.Itr`의 구조

JDK 25의 `ArrayList.iterator()`는 내부 클래스 `Itr`를 돌려줘요. 핵심 필드는 세 개예요.

```java
private class Itr implements Iterator<E> {
    int cursor;       // 다음에 돌려줄 원소의 인덱스
    int lastRet = -1; // 마지막으로 돌려준 원소의 인덱스(없으면 -1) → remove()가 지울 위치
    int expectedModCount = modCount;   // 반복자를 만들 때의 변경 횟수(10-04)
    public boolean hasNext() { return cursor != size; }
    …
}
```

- `remove()`는 `lastRet` 위치를 지우고 `cursor = lastRet; lastRet = -1;`로 되돌려요. `lastRet`이 -1이면(`next()` 전이거나 이미 지웠으면) `IllegalStateException`이에요. "next 뒤 한 번만" 규칙이 이 필드 하나로 구현돼 있어요.
- `expectedModCount`는 반복자가 만들어질 때의 변경 횟수를 기억해 뒀다가, `next()`마다 리스트의 `modCount`와 비교해요. 다르면 `ConcurrentModificationException`이에요. 이게 다음 노트의 주제예요.

#### 배열 for-each의 숨은 변수

JLS §14.14.2는 배열 for-each를 `T[] #a = 식; for (int #i = 0; #i < #a.length; #i++) { 변수 = #a[#i]; … }`로 정의해요. 배열을 **숨은 지역 변수 `#a`에 한 번 복사**해 두기 때문에, 루프 안에서 원래 배열 변수에 다른 배열을 대입해도 반복은 원래 배열을 끝까지 돌아요(변형 과제 3). 반면 배열의 **원소**를 바꾸면 그대로 보여요. 같은 배열 객체니까요.

#### 외부 반복과 내부 반복

`Iterator`로 `hasNext`·`next`를 부르며 도는 건 **외부 반복**(external iteration)이에요. 반복의 주도권이 쓰는 쪽에 있어요. 자바 8의 `forEach(action)`, `removeIf`, 스트림은 **내부 반복**이에요. "각 원소에 이걸 해 줘"라고 동작을 넘기면 컬렉션이 알아서 돌아요. 내부 반복이면 컬렉션이 자기 구조에 맞게 최적화할 수 있어요. `ArrayList.forEach`는 반복자를 만들지 않고 배열을 직접 돌면서 매 바퀴 루프 조건으로 `modCount`를 확인하고, 바뀌었으면 그 자리에서 멈춘 뒤 끝에서 CME를 던져요. 스트림이 병렬로 나눠 돌 수 있는 것도 내부 반복이라서예요(11-08).

#### `Enumeration`과 `Spliterator`

- **`Enumeration`**(1.0): 반복자의 조상이에요. `hasMoreElements`·`nextElement`만 있고 `remove`가 없어요. `Vector.elements()`, `Hashtable.keys()` 같은 레거시 API가 돌려줘요. 자바 9부터 `enumeration.asIterator()`로 반복자로 바꿀 수 있어요(10-20).
- **`Spliterator`**(8): "쪼갤 수 있는 반복자"예요. `trySplit()`으로 남은 원소를 둘로 나눠 여러 스레드가 나눠 돌 수 있게 해 주고, 원소 수·정렬 여부 같은 특성(`characteristics`)을 알려 줘요. 스트림의 밑바닥이에요(11장).

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | `Enumeration` | `@since 1.0` |
| 1.2 | `Iterator`, `ListIterator` | `@since 1.2` |
| 5 | 향상된 for문, `java.lang.Iterable` | JSR 201, JLS §14.14.2 |
| 8 | `Iterable.forEach`·`spliterator`, `Iterator.forEachRemaining`, `Iterator.remove`가 default 메서드로, `Collection.removeIf`, `Map.forEach` | JSR 335 |
| 9 | `Enumeration.asIterator()` | `@since 9` |

### 🔁 다른 언어로 치면

- **Python**: `for x in obj`는 `iter(obj)`로 반복자를 얻고 `next()`를 부르다 `StopIteration` 예외로 끝나요. 자바의 `Iterable.iterator()` ↔ `__iter__`, `next()` ↔ `__next__`예요. 다만 "다음이 있나?"(`hasNext`)를 묻지 않고 예외로 끝을 알려요. `yield`로 반복자를 쉽게 만드는 **제너레이터**가 있어서, 자바의 `Range` 같은 익명 클래스가 필요 없어요.
- **C#**: `foreach`는 `IEnumerable<T>.GetEnumerator()`로 바뀌고, `MoveNext()`·`Current`로 돌아요. `yield return`으로 반복자를 만들어요.
- **JavaScript**: `for…of`는 `[Symbol.iterator]()`를 불러 `{ value, done }`을 받아요. 제너레이터 `function*`이 있어요.
- **Kotlin**: `operator fun iterator()`만 있으면 어떤 객체든 `for`에 쓸 수 있고, `sequence { yield(…) }`로 지연 생성해요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "for-each는 인덱스 for문보다 느리다"
> **사실**: `ArrayList`에서는 둘 다 O(n)이고 JIT 후 차이는 거의 없어요. `LinkedList`에서는 for-each가 O(n), 인덱스 for문이 O(n²)이라 for-each가 압도적으로 빨라요. 배열의 for-each는 애초에 인덱스 루프로 컴파일돼요. 인덱스가 필요 없으면 for-each가 기본이에요.

> [!bug] 🙅 흔한 오해: "`Iterator.remove()`는 모든 반복자에서 된다"
> **사실**: 선택적 연산이에요. 불변 컬렉션(`List.of`)의 반복자, 직접 만든 반복자(재정의 안 했으면), `Collections.unmodifiableList`의 반복자는 `UnsupportedOperationException`을 던져요.

> [!bug] 🙅 흔한 오해: "for-each 변수에 대입하면 컬렉션 원소가 바뀐다"
> **사실**: `for (String s : list) s = s.trim();`은 지역 변수 `s`만 바꿔요. 컬렉션은 그대로예요. 원소를 바꾸려면 `list.replaceAll(String::trim)`(8)이나 `ListIterator.set`을 써요.

### 🏭 20년차 실무 노트

- **API는 필요한 만큼만 받으세요.** 한 번 훑기만 하는 메서드는 `Collection<T>`보다 `Iterable<T>`로 받으면, 호출자가 컬렉션이 아닌 것(DB 커서를 감싼 `Iterable`, 직접 만든 범위)도 넘길 수 있어요. 다만 크기(`size()`)나 여러 번 돌기가 필요하면 `Collection`이에요.
- **대용량은 "다 담은 리스트" 대신 반복자로 흘려보내세요.** 수백만 건을 `List`에 다 담아 돌려주면 메모리가 터져요. `Iterable`이나 `Stream`으로 한 건씩 꺼내 처리하면 메모리가 일정해요. 단, 그 뒤의 DB 커서·파일 같은 자원을 닫는 책임을 분명히 하세요(`Stream`은 `try-with-resources`, 06-06).
- **`Map`은 `entrySet()`으로.** `keySet()` + `get(k)`는 해시 계산과 탐색을 두 번 해요. 리뷰에서 자주 잡히는 작은 낭비예요.

> [!danger] 🔥 실무 사고 — "알림이 일부 회원에게만 두 번 갔어요"
> **증상**: 이벤트 알림 배치가 발송 대상 `List<Member>`를 인덱스 for문으로 돌며, 수신 거부한 회원을 `targets.remove(i)`로 빼고 나머지에게 보냈어요. 어느 날 수신 거부 회원이 연달아 있는 구간에서, 바로 뒤의 거부 회원이 **빠지지 않고** 알림을 받았다는 민원이 들어왔어요. 다른 단계의 재시도 로직과 겹쳐 일부는 두 번 받았어요.
> **원인**: 4절의 함정이에요. `remove(i)` 뒤에 다음 원소가 `i`로 당겨 오는데 `i++`가 그 원소를 건너뛰었어요. 거부 회원이 띄엄띄엄 있을 땐 드러나지 않다가 연달아 있을 때만 생겼어요.
> **해결**: `targets.removeIf(Member::isOptedOut)`로 바꿨어요. 걸러 내기와 보내기를 한 루프에서 하지 않고, 먼저 걸러 낸 목록을 만든 뒤 보내도록 단계를 나눴어요.
> **교훈**: 반복하면서 컬렉션의 구조를 바꾸지 마세요. 꼭 해야 하면 반복자의 `remove`나 `removeIf`를 쓰고, 가능하면 "거르기"와 "처리하기"를 분리하세요.

### 🎤 면접 포인트

> [!question]- Q. 향상된 for문은 내부적으로 어떻게 동작하나요? 반복 중에 원소를 지우려면?
> **답변 뼈대**: 향상된 for문은 컴파일러가 바꿔 주는 문법입니다. 대상이 `Iterable`이면 `iterator()`로 반복자를 얻어 `hasNext()`와 `next()`를 호출하는 루프가 되고, 배열이면 인덱스 루프가 됩니다. 그래서 배열이나 `Iterable`만 올 수 있고, 직접 만든 클래스도 `Iterable`을 구현하면 쓸 수 있습니다. 반복 중에 컬렉션의 `remove`를 직접 부르면 반복자가 변경을 감지해 `ConcurrentModificationException`을 던지므로, 반복자의 `remove()`를 쓰거나 자바 8의 `removeIf`를 씁니다. 인덱스 for문으로 지우면 당겨진 원소를 건너뛰는 버그가 생깁니다.
> **꼬리 질문** → "`Iterable`과 `Iterator`는 왜 나뉘어 있나요?" → `Iterator`는 현재 위치를 가진 일회용 객체이고, `Iterable`은 그런 반복자를 매번 새로 만들어 주는 쪽입니다. 그래서 같은 컬렉션을 여러 번, 또는 겹쳐서 반복해도 각 반복자가 자기 위치를 따로 가져 서로 간섭하지 않습니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4.1): `ForEach.java`(`javap -c`: `List.iterator`·`Iterator.hasNext`·`next`·`checkcast Integer`, 배열은 `arraylength`·`iaload`), `Iterators.java`(①~⑥), `NotIterable.java`(오류 2개), 퀴즈 1(`[2, 3, 4]`, `removeIf` → `[3]`), 퀴즈 2(`가나`)
- JDK 25 소스: `java.lang.Iterable`(`@since 1.5`, `forEach`·`spliterator` 1.8), `java.util.Iterator`(`@since 1.2`, default `remove`·`forEachRemaining`), `ListIterator`(1.2), `Enumeration`(1.0, `asIterator` 9), `ArrayList.Itr`
- JLS §14.14.2(향상된 for문) · JSR 201 · JSR 335
