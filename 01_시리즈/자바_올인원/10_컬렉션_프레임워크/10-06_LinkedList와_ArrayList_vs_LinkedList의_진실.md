---
id: "10-06"
title: LinkedList와 "ArrayList vs LinkedList"의 진실
part: "[[10-00_컬렉션_프레임워크_지도]]"
level: 3
since: "1.2"
checked_jdk: 25
status: review
prereq: ["[[10-05_ArrayList_내부_구조]]", "[[10-03_Iterable·Iterator]]", "[[01-02_CPU·메모리·저장장치]]"]
aliases: [LinkedList, 링크드리스트, 연결 리스트, 이중 연결 리스트, doubly linked list, Node, ArrayList vs LinkedList, ArrayList LinkedList 차이, 캐시 지역성, cache locality, 캐시 줄, cache line, 캐시 미스, node(index), ListIterator.add O(1), descendingIterator, LinkedList null 허용]
tags: [java/collections, level/3, interview]
---

# 10-06. LinkedList와 "ArrayList vs LinkedList"의 진실 — 교과서와 실측이 다른 이유

> [!abstract] 🧭 이 노트의 자리
> **앞에서** `ArrayList`가 배열 하나와 숫자 하나라는 걸 봤어요(10-05). 중간 삽입·삭제는 원소를 밀고 당기느라 O(n)이었죠.
> **이 노트**는 그 반대편 `LinkedList`를 열어요. 원소마다 **노드**를 만들어 앞뒤로 잇는 이중 연결 리스트라, 교과서는 "중간 삽입·삭제가 O(1)이라 `LinkedList`가 유리하다"고 해요. 그런데 실제로 재 보면 거의 모든 경우에 `ArrayList`가 이겨요. 왜 그런지 **"위치를 찾는 비용"** 과 **CPU 캐시**라는 두 가지 눈으로 풀고, `LinkedList`가 진짜 이기는 드문 경우까지 숫자로 확인해요.
> **다음**은 정렬의 기준을 정하는 두 인터페이스예요: [[10-07_Comparable과_Comparator|10-07 Comparable과 Comparator]]
>
> **본편** 약 30분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3

## 1. 한 문장으로, 그리고 비유

> **`LinkedList`는 원소마다 앞·뒤 노드를 가리키는 노드 객체를 만들어 사슬처럼 잇는 리스트예요. 위치를 이미 알고 있으면 넣고 빼기가 O(1)이지만, 위치를 찾으려면 사슬을 따라 걸어가야 해서(O(n)) 실전에서는 대개 `ArrayList`보다 느려요.**

> [!tip] 🏭 자바 공장 비유 — 고리로 이은 상자들
> `ArrayList`가 칸 번호가 붙은 **긴 선반**이라면, `LinkedList`는 창고 곳곳에 놓인 **상자들을 고리로 이은 사슬**이에요. 상자마다 "앞 상자 위치"와 "뒤 상자 위치"가 적혀 있어요. 사슬 중간에 새 상자를 끼우는 건 고리 몇 개만 바꾸면 돼서 쉬워요. 선반처럼 뒤의 물건을 밀 필요가 없죠. 하지만 "7번째 상자"를 찾으려면 첫 상자부터 고리를 따라 일곱 번 걸어가야 하고, 상자들이 창고 여기저기 흩어져 있어서 한 걸음 한 걸음이 멀어요.
>
> **비유가 깨지는 지점**: 진짜 창고에서는 걷는 거리가 문제지만, 컴퓨터에서는 **CPU 캐시**가 문제예요. CPU는 메모리를 64바이트 묶음으로 가져오는데, 선반(배열)은 한 번 가져오면 이웃 칸들이 함께 딸려 오고, 흩어진 상자(노드)는 그렇지 않아요. 같은 O(n)이라도 속도가 크게 달라지는 이유예요(5절).

## 2. 그림으로 먼저

🎬 그림으로 먼저 봐요.

![[10-06_linkedlist.svg]]

> [!note] 🎬 장면 해설
> ① 같은 원소 다섯 개를 담아도 모양이 전혀 달라요. `ArrayList`는 참조 배열 한 덩어리, `LinkedList`는 노드(prev·item·next) 다섯 개가 힙 여기저기에 있어요. 노드 하나가 24바이트예요(10-02).
> ② `get(2)`: 배열은 주소를 계산해 한 번에 가요. 연결 리스트는 `node(2)`가 **가까운 끝**을 골라 걸어가요. 2는 `size/2` 이상이라 `last`(E)에서 D → C로 가요. 가까운 끝을 골라도 O(n/2) = O(n)이에요.
> ③ 반복자로 위치를 이미 들고 있으면, 새 노드 하나를 만들고 링크 4개(`C.next`, `X.prev`, `X.next`, `D.prev`)만 바꿔요. 아무것도 밀지 않는 O(1)이에요. `LinkedList`가 빛나는 유일한 순간이에요.
> ④ 하지만 `list.add(3, "X")`처럼 **인덱스로** 넣으면 먼저 3번 노드까지 걸어가야 해요. 결국 O(n)이에요. `ArrayList.add(3, x)`도 O(n)이지만 블록 복사 한 번이라 대개 훨씬 빨라요.
> ⑤ CPU는 메모리를 64바이트 **캐시 줄** 단위로 가져와요. 배열은 한 줄에 참조 16개가 함께 오지만, 흩어진 노드는 노드마다 새 줄을 읽어야 할 수 있어요.
> ⑥ 실측: `LinkedList`가 이긴 건 "반복자로 위치를 들고 넣고 빼기" 두 칸뿐이었어요.
> ⑦ 다섯 줄 요약이에요.

## 3. 구조 — 노드, first, last

JDK 25의 `LinkedList`는 이렇게 생겼어요.

```java
public class LinkedList<E> extends AbstractSequentialList<E>
        implements List<E>, Deque<E>, Cloneable, java.io.Serializable {
    transient int size = 0;
    transient Node<E> first;
    transient Node<E> last;

    private static class Node<E> {
        E item;
        Node<E> next;
        Node<E> prev;
    }
}
```

- **이중 연결**: 노드마다 `next`와 `prev`가 있어서 양방향으로 걸을 수 있어요. 그래서 `addFirst`·`addLast`·`removeFirst`·`removeLast`가 모두 O(1)이에요.
- **`List`이면서 `Deque`**: 리스트로도 쓰고, 큐·스택·덱으로도 써요(10-01). `null`도 담을 수 있어요(`ArrayDeque`는 못 담아요, 10-14).

```text
① addFirst·addLast → [가, 나, 다, 라], getFirst=가, getLast=라
② push·pop(스택처럼 앞에서) → pop=0, pollLast=라 → [가, 나, 다]
③ LinkedList.add(null) → [가, 나, 다, null] (null 허용)
   ArrayDeque.add(null) → NullPointerException (poll()의 null이 '비었음' 신호라서)
```

인덱스로 노드를 찾는 `node(int index)`가 이 클래스의 약점이에요.

```java
Node<E> node(int index) {
    if (index < (size >> 1)) {             // 앞쪽 절반이면 first부터
        Node<E> x = first;
        for (int i = 0; i < index; i++) x = x.next;
        return x;
    } else {                               // 뒤쪽 절반이면 last부터
        Node<E> x = last;
        for (int i = size - 1; i > index; i--) x = x.prev;
        return x;
    }
}
```

`get(i)`, `set(i, x)`, `add(i, x)`, `remove(i)`가 모두 이걸 먼저 불러요. 그래서 인덱스가 들어가는 연산은 전부 O(n)이에요. `LinkedList`는 `RandomAccess`를 구현하지 않아요(10-01).

**핵심 정리** — `LinkedList` = 노드(prev·item·next) + `first`·`last`·`size`. 양 끝 O(1), 인덱스 연산은 `node(i)`로 걸어가서 O(n).

## 4. "중간 삽입 O(1)"의 진짜 의미

교과서의 "연결 리스트는 중간 삽입이 O(1)"은 **위치(노드)를 이미 알고 있을 때**의 이야기예요. 자바에서 그 위치를 들고 있는 방법은 반복자뿐이에요. 평범한 `Iterator.remove()`도 지금 노드를 떼어 내는 O(1)이고, `ListIterator`(10-03)는 그 자리에 `add`·`set`까지 할 수 있어요.

```java
ListIterator<Integer> it = linked.listIterator(linked.size() / 2);   // 가운데로 한 번 걸어가고
for (int i = 0; i < 100_000; i++) it.add(i);                        // 그 자리에 계속 O(1)로 끼우기
```

`linkBefore`의 실제 코드는 노드 하나를 만들고 링크를 바꾸는 게 전부예요.

```java
void linkBefore(E e, Node<E> succ) {
    final Node<E> pred = succ.prev;
    final Node<E> newNode = new Node<>(pred, e, succ);
    succ.prev = newNode;
    if (pred == null) first = newNode; else pred.next = newNode;
    size++;
    modCount++;
}
```

반면 `list.add(i, x)`는 매번 `node(i)`로 걸어간 뒤 끼워요. 걸어가는 데 O(n)이니 `ArrayList`와 같은 O(n)이고, 노드를 하나씩 따라가는 비용이 `ArrayList`의 블록 복사보다 훨씬 커요.

**핵심 정리** — O(1) 삽입·삭제는 `ListIterator`로 위치를 들고 있을 때만. 인덱스로 넣고 빼면 걸어가느라 O(n), 그리고 대개 `ArrayList`보다 느리다.

## 5. 실측 — 그리고 캐시

실습 `Versus.java`가 다섯 가지 작업을 쟀어요(이 실습 컴퓨터, 실행마다 조금씩 달라요).

```text
① 100만 개 for-each 합계: ArrayList 1.1 ms · LinkedList(연달아 할당) 2.2 ms · LinkedList(흩어 할당) 2.7 ms
② add(size/2, x) 20,000번(최종 20,000개): ArrayList 3.4 ms · LinkedList 190.4 ms
③ 원소 100,000개의 가운데에 100,000개 끼우기: ArrayList.add(i) 463.1 ms · LinkedList ListIterator.add 2.7 ms
④ 20만 개 중 짝수 지우기: ArrayList iterator.remove 915.4 ms · LinkedList iterator.remove 2.5 ms · ArrayList.removeIf 1.1 ms
⑤ 큐 offer+poll 100만 번: ArrayDeque 13.8 ms · LinkedList 19.7 ms
```

| 작업 | 이긴 쪽 | 이유 |
|---|---|---|
| ① 한 바퀴 돌기 | `ArrayList` (2배+) | 둘 다 O(n)이지만 배열은 연속 메모리 |
| ② 인덱스로 가운데에 넣기 | `ArrayList` (수십 배) | 둘 다 O(n), 걸어가기 ≫ 블록 복사 |
| ③ 반복자 위치에서 계속 넣기 | **`LinkedList`** | `LinkedList`만 O(1), `ArrayList`는 매번 밀기 |
| ④ 반복하며 지우기 | **`LinkedList`** (반복자) / `ArrayList.removeIf`가 최고 | `removeIf`는 한 번에 당겨 O(n) |
| ⑤ 큐 | `ArrayDeque` | 원형 버퍼, 노드 할당 없음(10-14) |

③④에서 `LinkedList`가 이겼지만, ④는 `removeIf`(10-03)가 1.1 ms로 더 빨라요. "반복하면서 많이 지우기"는 거의 언제나 `removeIf`나 "남길 것만 새 리스트에 모으기"로 바꿀 수 있어요. 결국 `LinkedList`가 꼭 필요한 건 ③처럼 **큰 리스트의 한 위치에서 끼우고 빼기를 아주 많이 반복**하는 드문 경우뿐이에요.

### 왜 같은 O(n)인데 2배 차이가 날까 — 캐시 지역성

CPU는 메모리(RAM)에서 값을 하나씩 가져오지 않아요. **64바이트짜리 캐시 줄** 단위로 가져와 CPU 안의 작은 고속 메모리(캐시)에 둬요(01-02). 캐시에 있으면 1ns 남짓, 없어서 RAM까지 가면(캐시 미스) 수십~백 ns가 걸려요.

- **배열**: 참조 4바이트가 나란히 있으니 캐시 줄 하나에 참조 16개가 들어와요. 다음 원소는 대개 이미 캐시에 있어요. CPU는 순서대로 읽는 패턴을 알아채고 **미리 가져오기**(prefetch)도 해요.
- **연결 리스트**: 다음 노드의 주소는 지금 노드를 읽어야 알 수 있어요. 노드가 흩어져 있으면 매번 새 캐시 줄을 기다려야 하고, 미리 가져오기도 어려워요.

실습 ①에서 `LinkedList`를 "연달아 할당"했을 때 2배 정도로 끝난 건, 노드를 순서대로 만들면 JVM이 노드를 메모리에 거의 연달아 놓아 주기 때문이에요(TLAB 할당, 04-02·15-15). 노드 사이에 다른 객체를 끼워 만든 "흩어 할당"은 조금 더 느려졌어요(2.2 → 2.7 ms). 이 실험에서는 차이가 작았지만, 원소가 L3 캐시를 넘을 만큼 많거나 노드가 힙 곳곳에 퍼질수록 차이는 커져요. 오래 쓰며 중간 삽입·삭제를 반복한 실전의 연결 리스트는 노드가 점점 더 흩어져요.

> [!example]- 🔮 예측해 보기: `LinkedList`에서 `for (int i = 0; i < list.size(); i++) list.get(i)`로 원소 10만 개를 돌면, for-each보다 몇 배 느릴까? (클릭해서 정답 확인)
> **정답**: 수천 배 이상 느려요. for-each는 O(n), 인덱스 루프는 O(n²)이에요.
> **해설**: `get(i)`마다 `node(i)`가 끝에서부터 걸어가요. 평균 n/4칸(가까운 끝을 고르니까)을 n번 걸으니 n²/4 = 25억 걸음이에요. for-each는 반복자가 다음 노드로 한 칸씩 가니 10만 걸음이에요. 10-02의 측정에서 `LinkedList.get(i)`가 n=10만일 때 한 번에 50µs였던 걸 떠올리면, 10만 번이면 약 5초예요. **연결 리스트는 반드시 반복자로** 도세요.

**핵심 정리** — 실측에서 `LinkedList`가 이기는 건 "반복자 위치에서 많이 넣고 빼기"뿐. 같은 O(n)도 캐시 지역성 때문에 배열이 더 빠르다.

## 6. 그래서 언제 무엇을 쓸까

| 하고 싶은 일 | 고를 것 |
|---|---|
| 목록 모으기, 번호로 꺼내기, 순서대로 돌기 | `ArrayList` |
| 큐(FIFO), 스택(LIFO), 양쪽 끝에서 넣고 빼기 | `ArrayDeque` (`null`을 담아야 하면 그때만 `LinkedList`) |
| 반복하면서 조건에 맞는 원소 지우기 | `ArrayList.removeIf` |
| 큰 리스트의 **한 위치에서** 수없이 끼우고 빼기 | `LinkedList` + `ListIterator` (드묾) |

`LinkedList`를 만든 조슈아 블로크도 2015년 트위터에 이렇게 썼어요. "Does anyone actually use LinkedList? I wrote it, and I never use it."(누가 `LinkedList`를 정말 쓰긴 하나요? 제가 만들었는데 저는 안 써요.)

> [!warning] ⚠️ 함정: "삽입·삭제가 많으면 `LinkedList`"라는 외운 공식
> 그 공식은 "위치를 이미 알 때"와 "캐시가 없는 이론 모델"에서만 맞아요. 삽입·삭제 위치를 인덱스나 값으로 찾는다면 `LinkedList`도 O(n)이고, 실제로는 더 느려요. 고르기 전에 "위치를 어떻게 찾는가"를 먼저 물으세요.

**핵심 정리** — 기본은 `ArrayList`, 큐·스택·덱은 `ArrayDeque`. `LinkedList`는 반복자로 한 위치에서 대량 삽입·삭제하는 드문 경우에만.

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `LinkedList` = 이중 연결 노드(prev·item·next, 24B) + `first`·`last`·`size`. `List`이자 `Deque`, `null` 허용
> 2. 양 끝 넣기·빼기 O(1). 인덱스 연산은 `node(i)`가 가까운 끝에서 걸어가서 O(n)
> 3. "중간 삽입 O(1)"은 `ListIterator`로 위치를 들고 있을 때만. `add(i, x)`는 O(n)
> 4. 실측: 돌기·인덱스 삽입·큐 모두 `ArrayList`/`ArrayDeque` 승. `LinkedList`는 반복자 위치 삽입·삭제만 승
> 5. 이유: 캐시 줄(64B) — 배열은 연속이라 한 번에 16개, 흩어진 노드는 매번 캐시 미스 위험
> 6. 반복하며 지우기는 `removeIf`가 최고. `LinkedList`는 반드시 반복자로 돌기(인덱스 루프는 O(n²))
> 7. 기본 `ArrayList`, 큐·스택 `ArrayDeque`, `LinkedList`는 거의 쓸 일 없음

## 8. ✅ 스스로 설명해 보기

- [ ] `LinkedList`의 노드 구조와 `node(index)`가 가까운 끝을 고르는 방식을 설명할 수 있다
- [ ] "연결 리스트의 중간 삽입은 O(1)"이 언제 참이고 언제 거짓인지 말할 수 있다
- [ ] 같은 O(n) 순회인데 `ArrayList`가 빠른 이유를 캐시 줄로 설명할 수 있다
- [ ] 큐가 필요할 때 `LinkedList`보다 `ArrayDeque`를 고르는 이유와 예외(`null`)를 말할 수 있다
- [ ] `LinkedList`가 실제로 이기는 작업을 하나 예로 들 수 있다

> [!example]- 🧩 퀴즈 1: 크기 1,000인 `LinkedList`에서 `get(10)`, `get(500)`, `get(990)`은 각각 몇 칸을 걸어갈까? (클릭해서 정답 확인)
> **정답**: `get(10)`은 `first`부터 **10칸**, `get(500)`은 `last`부터 **499칸**, `get(990)`은 `last`부터 **9칸**이에요.
> **해설**: `node(i)`는 `i < size >> 1`(=500)이면 앞에서, 아니면 뒤에서 걸어요. 500은 500보다 작지 않으니 뒤에서 출발해 `size - 1 - 500 = 499`칸이에요. 가운데가 가장 멀고(약 n/2), 양 끝은 가까워요. 그래서 `getFirst`·`getLast`는 O(1)이에요.

> [!example]- 🧩 퀴즈 2: 다음 중 `LinkedList`가 `ArrayList`보다 확실히 유리한 코드는? (클릭해서 정답 확인)
> ```java
> // (1) 끝에 100만 개 add
> // (2) 맨 앞에 100만 개 add(0, x)
> // (3) 인덱스로 가운데에 1만 개 add(size/2, x)
> // (4) for-each로 100만 개 합계
> ```
> **정답**: **(2)** 예요.
> **해설**: (2)에서 `ArrayList.add(0, x)`는 매번 전체를 한 칸씩 밀어 O(n), 합계 O(n²)이에요. `LinkedList.add(0, x)`는 `addFirst`와 같아서 O(1)이에요. 다만 앞에 넣기가 목적이라면 `ArrayDeque.addFirst`가 더 빠르고 메모리도 적게 써요. (1)은 둘 다 O(1)인데 `ArrayList`가 빨라요(노드 할당 없음, 10-05 실측 원소당 44 ns(용량을 미리 잡으면 19 ns) vs 113 ns). (3)은 둘 다 O(n), 실측상 `ArrayList`가 압도적이에요. (4)는 캐시 때문에 `ArrayList`가 빨라요.

> [!success] ➡️ 다음 노트
> [[10-07_Comparable과_Comparator|10-07 Comparable과 Comparator]] — 리스트를 다룰 줄 알게 됐으니 이제 정렬이에요. "무엇이 더 큰가"를 정하는 두 가지 방법과, 비교 체인·`null` 처리·정렬 안정성을 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`AbstractSequentialList`, 노드 해제와 GC, 캐시 계층의 숫자, 연결 리스트가 빛나는 다른 곳) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/10-06/` (`Versus.java`, `Basics.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/10-06
> javac -d out Versus.java Basics.java
> java -cp out Basics                # ①~⑤ Deque 연산, null 허용, 거꾸로 돌기
> java -Xmx3g -cp out Versus         # ①~⑤ 실측(1~2분)
> ```
> **변형 과제**
> 1. `Versus` ②의 횟수를 2천, 2만, 20만으로 바꿔 보세요. 두 리스트의 시간이 n에 따라 어떻게 늘어나나요?
> 2. `Versus` ①에 `-XX:+UseParallelGC`와 `-XX:+UseSerialGC`를 각각 줘 보세요. GC가 객체를 옮기는(압축) 방식에 따라 "흩어 할당"의 결과가 달라지나요?
> 3. `Basics`에서 `LinkedList`를 `ArrayDeque`로 바꾸면 어느 줄이 컴파일 오류가 나나요? (힌트: `ArrayDeque`는 `List`가 아니라 `get(i)`·`indexOf`가 없어요.)

### 🔬 내부 동작

#### `AbstractSequentialList` — "순차 접근"이라는 표시

`ArrayList`는 `AbstractList`(인덱스 기반 골격)를, `LinkedList`는 `AbstractSequentialList`(반복자 기반 골격)를 상속해요. `AbstractSequentialList`는 `get(i)`·`set`·`add`·`remove`를 모두 `listIterator(i)`로 구현해 두어서, "반복자를 잘 만드는 리스트"라면 나머지를 공짜로 얻어요. 10-01의 `AbstractList`(get·size로 나머지를 구현)와 정반대 방향의 골격이에요. 알고리즘들은 `RandomAccess` 유무로 두 방식을 구분해 전략을 바꿔요(10-01의 `binarySearch`).

#### 노드 해제와 GC

`unlink(node)`는 노드를 빼면서 `item`, `next`, `prev`를 모두 `null`로 지워요. `clear()`도 모든 노드를 돌며 링크를 끊어요. 소스 주석에는 "노드 사이 링크를 끊는 건 필요 없지만, 버려진 노드가 여러 세대(generation)에 걸쳐 있을 때 세대별 GC를 돕고, 살아 있는 반복자가 있어도 메모리를 확실히 풀어 준다"고 적혀 있어요(16장). `ArrayList`가 마지막 칸을 `null`로 지우는 것(10-05)과 같은 배려예요.

#### 캐시 계층의 숫자 감각

| 위치 | 대략적인 접근 시간 | 크기(예) |
|---|---|---|
| L1 캐시 | ~1 ns | 수십 KB |
| L2 캐시 | \~3\~5 ns | 수백 KB\~수 MB |
| L3 캐시 | \~10\~20 ns | 수십 MB |
| RAM | \~60\~100 ns | 수 GB 이상 |

원소 100만 개의 `LinkedList`는 노드만 24MB라 L3를 넘기 쉬워요. 노드를 하나 건널 때마다 RAM 접근이 생기면, 같은 100만 걸음이라도 배열보다 수십 배 느려질 수 있어요(01-02).

#### 연결 리스트가 빛나는 다른 곳

`LinkedList` 클래스는 쓸 일이 거의 없지만, **연결 리스트라는 아이디어**는 JDK 곳곳에 있어요.

- `LinkedHashMap`: 해시 테이블의 노드들을 넣은 순서로 잇는 이중 연결 리스트(10-11). 위치(노드)를 해시로 O(1)에 찾으니 연결 리스트의 약점이 사라져요.
- `HashMap`의 버킷: 같은 칸에 들어온 노드들을 잇는 단일 연결 리스트(10-09).
- `ConcurrentLinkedQueue`·`LinkedBlockingQueue`: 잠금 없는 큐나 생산자-소비자 큐(14장).

"위치를 다른 방법으로 O(1)에 찾을 수 있을 때" 연결 리스트는 강력해요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.2 | `LinkedList`(이중 연결 리스트, `List` 구현) | `@since 1.2` |
| 5 | `Queue` 구현(`offer`·`poll`·`peek`) | `@since 1.5` |
| 6 | `Deque` 구현(`addFirst`·`pollLast`·`push`·`pop`·`descendingIterator` 등), `ArrayDeque` 등장 | `@since 1.6` |
| 8 | `spliterator` | `@since 1.8` |
| 21 | `reversed()`(Sequenced) | JEP 431 |

### 🔁 다른 언어로 치면

- **C++**: `std::list`(이중 연결)와 `std::vector`. C++을 만든 비야네 스트롭스트룹(Bjarne Stroustrup)도 2012년 강연에서 "정렬된 순서로 중간에 끼워 넣는 작업조차 `vector`가 `list`보다 빠르다"는 측정을 보여 줬어요. 원인은 같은 캐시예요.
- **Python**: 내장 `list`는 동적 배열이고, 연결 리스트는 표준에 없어요. 양쪽 끝용으로는 `collections.deque`(블록 연결 구조)를 써요.
- **Lisp·Haskell·Scala**: 함수형 언어의 기본 리스트는 **단일 연결 불변 리스트**예요. 앞에 붙이기(cons)가 O(1)이고, 원본을 바꾸지 않고 꼬리를 공유할 수 있어서요. 이 경우 연결 리스트의 장점(구조 공유)이 진짜로 빛나요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "삽입·삭제가 많으면 `LinkedList`, 조회가 많으면 `ArrayList`"
> **사실**: 삽입·삭제 위치를 찾는 비용(O(n))과 캐시 효과를 빼먹은 공식이에요. 실측(5절)에서 인덱스 기반 삽입은 `ArrayList`가 수십 배(이 실행에서 약 56배) 빨랐어요. "반복자로 위치를 들고 있는가"가 진짜 질문이에요.

> [!bug] 🙅 흔한 오해: "`LinkedList`는 메모리를 필요한 만큼만 써서 더 절약된다"
> **사실**: `ArrayList`는 여유 칸(최대 약 33%)이 있어도 원소당 4\~6바이트예요. `LinkedList`는 원소마다 24바이트 노드를 만들어요. 원소가 많을수록 `LinkedList`가 4\~5배 더 써요(10-02).

> [!bug] 🙅 흔한 오해: "큐는 `LinkedList`로 만드는 것"
> **사실**: `Queue<T> q = new LinkedList<>()`는 오래된 예제에서 많이 보이지만, 자바 6부터는 `ArrayDeque`가 더 빠르고 메모리도 적게 써요(실측 ⑤). `null`을 넣어야 하거나 `List` 기능도 함께 필요할 때만 `LinkedList`예요.

### 🏭 20년차 실무 노트

- **코드 리뷰에서 `new LinkedList<>()`를 보면 이유를 물어보세요.** 대부분 "삽입·삭제가 많아서"라는 답이 나오는데, 실제 코드는 끝에 `add`하고 for-each로 도는 게 전부인 경우가 많아요. `ArrayList`로 바꾸면 메모리와 속도 모두 나아져요.
- **`LinkedList`를 인덱스로 도는 코드는 성능 시한폭탄이에요.** 메서드 매개변수가 `List`라서 안에서 `for (int i…) list.get(i)`를 쓰면, 누군가 `LinkedList`를 넘기는 순간 O(n²)이 돼요. 공용 메서드에서는 for-each(반복자)로 돌거나, 인덱스가 꼭 필요하면 `list instanceof RandomAccess`로 확인하세요.
- **"편집기 버퍼"처럼 한 위치에서 수없이 넣고 빼는 구조**라면 `LinkedList` + `ListIterator`가 맞을 수 있어요. 다만 그런 요구는 대개 **갭 버퍼**(gap buffer)나 **로프**(rope) 같은 전용 자료구조가 더 나아요.

> [!danger] 🔥 실무 사고 — "엑셀 업로드가 행 수에 따라 기하급수로 느려져요"
> **증상**: 대량 상품 등록 기능이 엑셀 행을 읽어 `List<Row>`에 담고 검증하는데, 1천 행은 순식간, 1만 행은 몇 초, 5만 행은 1분을 넘겨 타임아웃이 났어요. 행이 5배 늘 때 시간이 25배 늘었으니 O(n²)의 냄새예요. CPU 프로파일에서 시간 대부분이 `LinkedList.node(int)`에 있었어요.
> **원인**: 파서가 행을 `LinkedList`에 담아 돌려줬고("행을 계속 추가하니까 `LinkedList`"), 검증 코드는 `for (int i = 0; i < rows.size(); i++) validate(rows.get(i), i)`처럼 인덱스로 돌았어요. 행마다 `node(i)`가 걸어가서 전체가 O(n²)이었어요. 5만 행이면 약 6억 걸음이에요.
> **해결**: 파서의 반환을 `ArrayList`로 바꿨어요. 검증 루프도 인덱스가 필요하면 `ListIterator.nextIndex()`를 쓰게 고쳤어요. 5만 행이 1초 안에 끝났어요.
> **교훈**: `LinkedList`는 "추가가 많을 때" 고르는 게 아니에요. 그리고 `List` 타입만 보고는 `get(i)`의 비용을 알 수 없으니, 인덱스로 도는 공용 코드는 `RandomAccess`를 확인하거나 반복자를 쓰세요.

### 🎤 면접 포인트

> [!question]- Q. `ArrayList`와 `LinkedList`의 차이와, 각각 언제 쓰나요?
> **답변 뼈대**: `ArrayList`는 동적 배열이라 인덱스 접근이 O(1)이고, 끝에 추가는 분할 상환 O(1), 중간 삽입·삭제는 원소를 밀고 당겨 O(n)입니다. `LinkedList`는 이중 연결 리스트라 양 끝 추가·삭제가 O(1)이지만 인덱스 접근은 가까운 끝에서 노드를 따라가 O(n)입니다. 흔히 중간 삽입이 O(1)이라 `LinkedList`가 유리하다고 하지만, 그건 반복자로 위치를 이미 들고 있을 때만이고, 인덱스로 위치를 찾으면 O(n)입니다. 게다가 `LinkedList`는 원소마다 노드 객체를 만들어 메모리를 4~5배 쓰고, 노드가 흩어져 CPU 캐시 효율이 나빠서 실제로는 대부분의 작업에서 `ArrayList`가 빠릅니다. 그래서 기본은 `ArrayList`, 큐·스택은 `ArrayDeque`를 쓰고, `LinkedList`는 반복자로 한 위치에서 대량 삽입·삭제하는 드문 경우에만 씁니다.
> **꼬리 질문** → "같은 O(n) 순회인데 `ArrayList`가 빠른 이유는?" → CPU는 메모리를 64바이트 캐시 줄 단위로 가져오는데, 배열은 연속이라 한 번에 참조 16개를 가져오고 순차 접근을 미리 가져오기도 하지만, 연결 리스트는 다음 노드 주소를 알아야 다음을 읽을 수 있고 노드가 흩어져 있으면 캐시 미스가 반복되기 때문입니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4.1): `Versus.java`(①\~⑤, 실행마다 다름), `Basics.java`(①\~⑤), 퀴즈 1(`node(i)`의 걸음 수는 JDK 25 소스로 계산)
- JDK 25 소스: `java.util.LinkedList`(`Node`, `first`·`last`·`size`, `node(int)`, `linkBefore`, `unlink`, `clear`의 주석), `AbstractSequentialList`
- Joshua Bloch 트윗(2015-04-03, "Does anyone actually use LinkedList? I wrote it, and I never use it.") · 캐시 접근 시간은 일반적인 현대 x86 기준의 대략값
