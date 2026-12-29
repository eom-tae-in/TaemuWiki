---
id: "10-14"
title: Queue·Deque
part: "[[10-00_컬렉션_프레임워크_지도]]"
level: 2
since: "1.5"
checked_jdk: 25
status: review
prereq: ["[[10-05_ArrayList_내부_구조]]", "[[10-06_LinkedList와_ArrayList_vs_LinkedList의_진실]]", "[[10-02_시간복잡도로_고르는_자료구조]]"]
aliases: [Queue, Deque, ArrayDeque, 큐, 덱, 스택, Stack, FIFO, LIFO, offer, poll, peek, push, pop, 원형 버퍼, circular buffer, ring buffer, head, tail, EmptyStackException, NoSuchElementException, 양방향 큐, descendingIterator]
tags: [java/collections, level/2, interview]
---

# 10-14. Queue·Deque — 줄 서기와 쌓기, 그리고 배열 하나로 도는 원형 버퍼

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 목록(`List`)과 집합(`Set`)을 봤어요. `ArrayList`는 앞에서 빼면 전체를 당겨야 해서 O(n)이었고(10-05), `LinkedList`는 양 끝은 빠르지만 노드가 무겁고 흩어져 있었죠(10-06).
> **이 노트**는 "양 끝에서만 넣고 빼는" 일에 특화된 인터페이스 `Queue`(줄 서기, 먼저 온 것이 먼저)와 `Deque`(양쪽 끝을 다 쓰는 줄, 스택도 됨)를 다뤄요. 주인공은 **`ArrayDeque`예요**. 배열 하나를 **원형**으로 돌려써서 앞·뒤 넣기와 빼기가 모두 O(1)이고, 큐로도 스택으로도 자바의 기본 선택이에요. 그리고 오래된 `Stack` 클래스를 왜 쓰지 말라고 하는지 실험으로 확인해요.
> **다음**은 "먼저 온 순서"가 아니라 "급한 순서"로 꺼내는 큐예요: [[10-15_PriorityQueue와_힙|10-15 PriorityQueue와 힙]]
>
> **본편** 약 25분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2

## 1. 한 문장으로, 그리고 비유

> **`Queue`는 뒤로 넣고 앞에서 꺼내는 줄(FIFO), `Deque`는 양쪽 끝 모두에서 넣고 꺼낼 수 있는 줄이에요. 한쪽 끝만 쓰면 스택(LIFO)이 돼요. 구현은 거의 언제나 `ArrayDeque`예요.**

> [!tip] 🏭 자바 공장 비유 — 회전 초밥 레일
> 공장 식당에 접시 자리가 8개인 **원형 레일**이 있어요. 요리사는 "다음 빈자리"(tail)에 접시를 올리고, 손님은 "맨 앞 접시"(head)를 집어 가요. 접시를 집어 가도 다른 접시를 앞으로 당기지 않아요. 표지판 두 개(head, tail)만 옮기면 돼요. 레일 끝에 닿으면 다시 처음 자리로 이어지니, 빈자리를 계속 다시 써요. 새치기 손님용 접시는 head 표지판 바로 앞에 올려요(`addFirst`). 자리가 다 차면 더 큰 레일로 갈아 끼워요.
>
> **비유가 깨지는 지점**: 진짜 레일은 접시가 **움직이고** 손님이 제자리에 있지만, `ArrayDeque`에서는 원소가 **배열 칸에 가만히** 있고 두 칸 번호(head, tail)만 움직여요. 그리고 레일을 갈아 끼울 때(`grow`)는 접시를 모두 새 레일로 옮겨야 해서, 그 순간만큼은 O(n)이에요.

## 2. `Queue` — 같은 일을 하는 메서드가 두 벌

`Queue<E>`(자바 5)는 "넣기·꺼내기·들여다보기" 세 가지를 **두 벌**로 줘요. 실패했을 때 예외를 던지는 쪽과 특별한 값을 돌려주는 쪽이에요.

| 하는 일 | 실패하면 예외 | 실패하면 `false`·`null` |
|---|---|---|
| 뒤에 넣기 | `add(e)` | `offer(e)` |
| 앞에서 꺼내기 | `remove()` | `poll()` |
| 앞을 들여다보기 | `element()` | `peek()` |

```text
① poll=null peek=null / remove → NoSuchElementException / element → NoSuchElementException
② [손님1, 손님2, 손님3] → peek=손님1, poll=손님1, poll=손님2 → 남은 [손님3]
```

빈 큐에서 `poll`·`peek`는 `null`을 돌려주고, `remove`·`element`는 `NoSuchElementException`을 던져요. "비어 있을 수 있는 게 정상"인 흐름(`while ((job = q.poll()) != null)`)에는 `poll`을, "비어 있으면 버그"인 곳에는 `remove`를 쓰면 의도가 드러나요. `add`와 `offer`의 차이는 크기 제한이 있는 큐(`ArrayBlockingQueue` 같은, 14-12)에서 나타나요. 가득 차면 `add`는 `IllegalStateException`, `offer`는 `false`예요. `ArrayDeque`처럼 크기 제한이 없는 큐에서는 둘이 같아요.

**핵심 정리** — `Queue` = 뒤로 넣고 앞에서 꺼내기(FIFO). 예외 쪽(`add`·`remove`·`element`)과 값 쪽(`offer`·`poll`·`peek`) 두 벌.

## 3. `Deque` — 양쪽 끝, 그리고 스택

`Deque<E>`(자바 6, "덱"이라고 읽어요)는 `Queue`를 넓혀 **양쪽 끝** 모두에 같은 두 벌을 줘요. 이름 뒤에 `First`·`Last`가 붙어요.

| | 앞쪽(First) — 예외 / 값 | 뒤쪽(Last) — 예외 / 값 |
|---|---|---|
| 넣기 | `addFirst` / `offerFirst` | `addLast` / `offerLast` |
| 꺼내기 | `removeFirst` / `pollFirst` | `removeLast` / `pollLast` |
| 들여다보기 | `getFirst` / `peekFirst` | `getLast` / `peekLast` |

그리고 **스택용 이름** 세 개가 있는데, 모두 **앞쪽** 끝을 써요.

| 스택 | 같은 동작 |
|---|---|
| `push(e)` | `addFirst(e)` |
| `pop()` | `removeFirst()` |
| `peek()` | `peekFirst()` |

```text
③ push 1,2,3 → [3, 2, 1] / pop=3 peek=2 → [2, 1]
```

`Deque`를 출력하면 맨 앞(스택의 꼭대기)부터 나와서 `[3, 2, 1]`이에요. 큐로 쓸 때 `Queue`의 `offer`는 `offerLast`, `poll`은 `pollFirst`예요. 즉 **큐도 스택도 꺼내는 쪽은 앞**이에요.

> [!warning] ⚠️ 함정: 한 `Deque`에 `push`와 `offer`를 섞으면 순서가 꼬여요
> ```java
> Deque<Integer> d = new ArrayDeque<>();
> d.push(1); d.offer(2); d.push(3);      // push는 앞에, offer는 뒤에
> System.out.println(d);                  // [3, 1, 2]
> ```
> `push`는 앞에, `offer`·`add`는 뒤에 넣어요. 그런데 `poll`과 `pop`은 둘 다 앞에서 꺼내요. "`poll`은 반대쪽에서 꺼내겠지"라고 생각하면 틀려요. 한 `Deque`는 **큐로만** 쓰거나(`offer`·`poll`) **스택으로만** 쓰거나(`push`·`pop`) 정하세요. 양쪽을 의도적으로 쓸 때는 `First`·`Last`가 붙은 이름으로 방향을 드러내세요.

**핵심 정리** — `Deque` = 양쪽 끝 × (넣기·꺼내기·보기) × (예외·값). 스택 메서드 `push`·`pop`·`peek`는 앞쪽. 큐의 `poll`도 앞쪽.

## 4. 그림으로 먼저 — `ArrayDeque`의 원형 버퍼

🎬 그림으로 먼저 봐요.

![[10-14_deque.svg]]

> [!note] 🎬 장면 해설
> ① `new ArrayDeque<>(7)`은 칸 8개짜리 배열을 만들어요. 칸 하나는 늘 비워 두는 규칙이라 "원소 수 + 1"칸이에요. head와 tail이 같으면 비어 있다는 뜻이에요.
> ② `addLast`는 tail 칸에 쓰고 tail을 하나 올려요.
> ③ `pollFirst`는 head 칸을 꺼내고 `null`로 지운 뒤 head를 하나 올려요. C와 D는 그대로예요. `ArrayList.remove(0)`처럼 당기지 않아요.
> ④ 7번 칸 다음에 tail은 0번으로 돌아와요. 앞쪽 빈 칸을 다시 써요. 이렇게 끝과 처음을 이어 쓰는 배열을 **원형 버퍼**(ring buffer)라고 해요.
> ⑤ `addFirst`는 head를 하나 **내리고** 그 칸에 써요. 0번 아래로 내려가면 맨 끝 칸으로 가요.
> ⑥ 넣은 직후 head와 tail이 같아지면 가득 찬 거예요. 즉시 큰 배열로 복사하고, 배열 끝에 걸쳐 있던 앞 토막(Z…H)을 새 배열의 뒤쪽으로 밀어 순서를 지켜요.
> ⑦ 다섯 줄 요약이에요.

실습 ⑥은 리플렉션으로 실제 배열을 열어 본 결과예요. 그림과 똑같아요.

```text
⑥ new ArrayDeque<>(7)    칸[_ _ _ _ _ _ _ _] head=0 tail=0 길이=8 → []
⑥ addLast A,B,C,D        칸[A B C D _ _ _ _] head=0 tail=4 길이=8 → [A, B, C, D]
⑥ pollFirst ×2           칸[_ _ C D _ _ _ _] head=2 tail=4 길이=8 → [C, D]
⑥ addLast E,F,G,H        칸[_ _ C D E F G H] head=2 tail=0 길이=8 → [C, D, E, F, G, H]
⑥ addFirst Z             칸[_ Z C D E F G H] head=1 tail=0 길이=8 → [Z, C, D, E, F, G, H]
⑥ addLast I (가득 → grow)  칸[I _ _ _ _ _ _ _ _ _ _ Z C D E F G H] head=11 tail=1 길이=18 → [Z, C, D, E, F, G, H, I]
```

JDK 25의 핵심 코드는 이게 전부예요.

```java
public void addLast(E e) {
    if (e == null) throw new NullPointerException();
    final Object[] es = elements;
    es[tail] = e;
    if (head == (tail = inc(tail, es.length)))   // 한 칸 앞으로, 끝이면 0으로
        grow(1);                                 // 가득 → 즉시 늘리기
}
public E pollFirst() {
    final Object[] es; final int h;
    E e = elementAt(es = elements, h = head);
    if (e != null) { es[h] = null; head = inc(h, es.length); }
    return e;
}
static final int inc(int i, int modulus) { if (++i >= modulus) i = 0; return i; }
```

`%` 연산 대신 "넘으면 0으로"라는 비교 한 번으로 원형을 만들어요. 양쪽 끝의 넣기·꺼내기가 모두 O(1)이고(늘릴 때만 O(n), 평균은 분할 상환 O(1)), 배열 하나에 원소가 연달아 있어서 `LinkedList`처럼 노드를 만들지도, 흩어진 메모리를 따라가지도 않아요.

> [!example]- 🔮 예측해 보기: `new ArrayDeque<>()`는 배열을 몇 칸 만들까? (클릭해서 정답 확인)
> **정답**: 17칸이에요(JDK 25). 원소 16개를 담을 수 있어요.
> **해설**: "칸 하나는 늘 비워 둔다"는 규칙 때문에 `16 + 1`칸을 만들어요. 자바 11까지는 16칸이라 문서의 "16개"와 달리 15개만 담고 늘어났는데, 자바 12에서 고쳤어요(JDK-8206123). `ArrayList`처럼 첫 `add`까지 미루는 지연 할당은 없어요. 그리고 `ArrayDeque`는 칸이 2의 거듭제곱일 필요가 없어요. 자바 8까지는 2의 거듭제곱이라 `& (길이 - 1)`로 원형을 만들었는데, 자바 9에서 지금 방식으로 바뀌었어요(🕰️).

**핵심 정리** — `ArrayDeque` = 배열 + head + tail. 칸 번호만 움직여 양 끝이 O(1), 끝을 넘으면 0번으로(원형), 가득 차면 키우고 앞 토막을 뒤로.

## 5. `Stack` 클래스를 쓰지 않는 이유

자바 1.0의 `java.util.Stack`은 지금도 있지만, Javadoc이 직접 이렇게 말해요. "더 완전하고 일관된 LIFO 스택 연산은 `Deque` 인터페이스와 그 구현체가 제공하니, 이 클래스보다 그것을 쓰세요. 예: `Deque<Integer> stack = new ArrayDeque<Integer>();`"

이유는 세 가지예요.

**① 스택이 아닌 것까지 다 돼요.** `Stack`은 `Vector`를 **상속**해요(`class Stack<E> extends Vector<E>`). 그래서 `Vector`의 모든 메서드가 열려 있어요.

```text
④ Stack push 1,2,3 → [1, 2, 3] (for-each: 1 2 3) / add(0, 99) → [99, 1, 2, 3] get(0)=99 pop=3
```

맨 밑에 끼워 넣기(`add(0, 99)`), 가운데 읽기(`get(1)`)가 다 돼요. "꼭대기만 만진다"는 스택의 약속을 타입이 지켜 주지 못해요. "스택은 일종의 벡터다(is-a)"라는 상속 대신 "벡터를 갖고 있다(has-a)"라는 구성을 썼어야 했던, 『이펙티브 자바』 아이템 18("상속보다는 컴포지션")의 대표 반례예요(04-21).

**② 순서가 거꾸로 보여요.** `Stack`은 배열 끝을 꼭대기로 쓰니 출력·반복이 **밑에서부터** `[1, 2, 3]`이에요. `Deque`는 꼭대기부터 `[3, 2, 1]`이에요(③). 스택을 위에서부터 훑는 코드를 `Stack`에서 `ArrayDeque`로 옮기면 반복 순서가 뒤집히니 주의하세요.

**③ 느려요.** 모든 연산이 `synchronized` 메서드를 거쳐요(`pop`·`peek`·`search`는 직접, `push`·`empty`는 `Vector`의 `synchronized` 메서드를 통해서, 13장). 혼자 쓰는 스택에도 잠금을 잡았다 놓아요.

```text
⑨ 스택 push·pop 5,000,000번씩: ArrayDeque 84 ms · Stack 421 ms · LinkedList 371 ms
  큐 offer·poll 5,000,000번씩(크기 1,000 유지): ArrayDeque 23 ms · LinkedList 52 ms
```

이 실험에서 `Stack`은 `ArrayDeque`보다 5배 느렸어요. `pop` 한 번이 `pop` → `peek` → `elementAt`, `removeElementAt`으로 `synchronized` 메서드를 여러 겹 거쳐요. JIT가 혼자만 쓰는 객체의 잠금을 지워 주기도 하지만(잠금 제거, 17장) 늘 그렇게 되는 건 아니에요. `LinkedList`는 `push`마다 노드 객체를 만들어서 느려요(10-06).

`ArrayDeque`로 옮길 때 하나 더 챙기세요. **빈 스택에서 `pop()`할 때 나는 예외가 달라요.** `Stack`은 `EmptyStackException`, `ArrayDeque`는 `NoSuchElementException`이에요(실측 `EmptyPop.java`). 둘은 부모·자식 사이가 아니라서, `catch (EmptyStackException e)`를 그대로 두면 옮긴 뒤엔 못 잡아요. 예외 대신 `null`을 받고 싶으면 `poll()`을 써요.

> [!example]- 🔮 예측해 보기: 스레드 여러 개가 함께 쓰는 스택이라면 `Stack`(동기화됨)이 정답일까? (클릭해서 정답 확인)
> **정답**: 아니에요. 동기화가 "메서드 하나씩"이라 실전 코드에는 부족해요.
> **해설**: `if (!stack.empty()) stack.pop();`처럼 두 메서드를 잇는 순간, 그 사이에 다른 스레드가 마지막 원소를 꺼내 갈 수 있어요(확인 후 행동 경쟁, 13장). 결국 바깥에서 따로 잠가야 하니 메서드마다 붙은 잠금은 비용만 남아요. 여러 스레드가 함께 쓰는 줄은 `ConcurrentLinkedDeque`(잠금 없음, 14-11)나 `LinkedBlockingDeque`(비면 기다림, 14-12)처럼 동시성용으로 설계된 것을 쓰세요.

**핵심 정리** — 스택은 `Deque<E> stack = new ArrayDeque<>()`. `Stack`은 `Vector` 상속이라 약속이 새고, 반복이 밑에서부터이고, 연산마다 잠금이라 느리다.

## 6. `ArrayDeque` vs `LinkedList`, 그리고 `null`

`LinkedList`도 `Deque`를 구현해서 큐·스택으로 쓸 수 있어요. 하지만 원소마다 24바이트 노드를 만들고 노드가 흩어져 있어서, 실측(⑨)에서 큐는 2배, 스택은 4배쯤 느렸어요. `ArrayDeque` Javadoc도 "스택으로는 `Stack`보다, 큐로는 `LinkedList`보다 빠를 가능성이 높다"고 적어요.

`LinkedList`가 나은 경우는 드물어요. 반복자로 가운데를 많이 넣고 빼거나(10-06), `null` 원소가 꼭 필요할 때 정도예요. 그런데 그 `null`이 사실은 함정이에요.

> [!warning] ⚠️ 함정: 큐에 `null`을 넣으면 "비었다"와 구별할 수 없어요
> ```text
> ⑤ ArrayDeque.offer(null) → NullPointerException / LinkedList.offer(null) 후 poll=null size=0 (꺼낸 null인지 빈 큐인지 구별 불가)
> ```
> `poll`·`peek`는 비었을 때 `null`을 돌려주니, 원소가 `null`이면 "비어서 `null`"인지 "`null`을 꺼냈는지" 알 수 없어요. `ArrayDeque`는 아예 `null`을 거부해요. 빈 칸 표시로 `null`을 쓰는 구조라서이기도 하지만, 덕분에 이 모호함이 원천 차단돼요. "값 없음"을 넣어야 한다면 `Optional`이나 전용 표식 객체를 쓰세요(11-17).

| 상황 | 고를 것 |
|---|---|
| 큐(FIFO), 스택(LIFO), 양쪽 끝 작업 | **`ArrayDeque`** (기본값) |
| 우선순위 순서로 꺼내기 | `PriorityQueue` (10-15) |
| 여러 스레드, 비면 기다리기·가득 차면 막기 | `ArrayBlockingQueue`·`LinkedBlockingQueue`·`LinkedBlockingDeque` (14-12) |
| 여러 스레드, 잠금 없이 | `ConcurrentLinkedQueue`·`ConcurrentLinkedDeque` (14-11) |
| 가운데를 반복자로 자주 넣고 빼기 | `LinkedList` (드묾, 10-06) |

`ArrayDeque`에는 `get(i)` 같은 인덱스 접근이 없어요. `contains`·`remove(Object)`는 앞에서부터 훑는 O(n)이에요. "양 끝만 쓴다"는 용도에 집중한 구조예요.

**핵심 정리** — 큐·스택은 `ArrayDeque`. `LinkedList`보다 빠르고 가볍다. 큐에 `null` 금지(`poll`의 `null`과 구별 불가). 스레드 공유는 동시성 큐로.

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `Queue` = FIFO. `add`·`remove`·`element`(예외) vs `offer`·`poll`·`peek`(`false`·`null`)
> 2. `Deque` = 양쪽 끝 × 두 벌. 스택 메서드 `push`·`pop`·`peek`는 **앞쪽**, 큐의 `poll`도 앞쪽
> 3. 한 `Deque`에 `push`와 `offer`를 섞지 말기 → 큐로만 또는 스택으로만
> 4. `ArrayDeque` = 배열 + head + tail, 원형 버퍼. 양 끝 O(1), 가득 차면 grow(작으면 약 2배, 64칸부터 1.5배)
> 5. 칸 하나는 늘 비움 → 기본 17칸(원소 16개). `null` 금지
> 6. `Stack` 금지: `Vector` 상속(약속이 샘), 반복이 밑에서부터, 연산마다 `synchronized`(느림)
> 7. `LinkedList`보다 `ArrayDeque`. 스레드 공유는 `ConcurrentLinkedDeque`·`BlockingQueue`

## 8. ✅ 스스로 설명해 보기

- [ ] `offer`와 `add`, `poll`과 `remove`의 차이를 말할 수 있다
- [ ] `Deque`의 `push`·`pop`·`poll`·`offer`가 각각 어느 끝을 쓰는지 말할 수 있다
- [ ] `ArrayDeque`가 앞에서 꺼내도 원소를 당기지 않는 이유를 head·tail로 설명할 수 있다
- [ ] `Stack` 대신 `ArrayDeque`를 쓰라는 이유 세 가지를 말할 수 있다
- [ ] 큐에 `null`을 넣으면 안 되는 이유를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 출력은? (클릭해서 정답 확인)
> ```java
> Deque<Integer> d = new ArrayDeque<>();
> d.push(1); d.offer(2); d.push(3);
> System.out.println(d + " " + d.poll() + " " + d.pop() + " " + d);
> ```
> **정답**: `[3, 1, 2] 3 1 [2]`
> **해설**: `push`는 앞에, `offer`는 뒤에 넣어서 `[3, 1, 2]`예요. 그다음 `poll`(= `pollFirst`)은 앞의 3을, `pop`(= `removeFirst`)도 앞의 1을 꺼내요. 남은 건 `[2]`예요. 문자열 연결은 왼쪽부터 평가되니, 처음 `d`를 문자열로 바꿀 때는 아직 셋 다 들어 있어요.

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> Queue<Integer> q = new ArrayDeque<>(List.of(1, 2, 3));
> q.add(q.remove() * 10);
> q.offer(q.poll() + q.peek());
> System.out.println(q);
> ```
> **정답**: `[3, 10, 5]`
> **해설**: 첫 줄은 앞의 1을 꺼내 10을 뒤에 넣어요 → `[2, 3, 10]`. 둘째 줄의 인자 `q.poll() + q.peek()`는 왼쪽부터 평가해요(03-05). `poll`이 2를 꺼내면 맨 앞은 3이 되고, `peek`는 3을 봐요. 5를 뒤에 넣어 `[3, 10, 5]`예요.

> [!success] ➡️ 다음 노트
> [[10-15_PriorityQueue와_힙|10-15 PriorityQueue와 힙]] — 먼저 온 순서가 아니라 "가장 작은(급한) 것부터" 꺼내는 큐예요. 배열 하나를 이진 트리처럼 쓰는 **힙**이 O(log n)으로 그 일을 해내는 과정을 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(빈 칸 하나의 이유, `grow` 규칙, 가운데 지우기의 "짧은 쪽", 반복자와 fail-fast, 21의 `reversed`, 덱으로 푸는 문제들) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/10-14/` (`QueueDemo.java`, `Perf.java`, `EmptyPop.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/10-14
> javac -d out QueueDemo.java Perf.java
> java --add-opens java.base/java.util=ALL-UNNAMED -cp out QueueDemo   # ①~⑧ (⑥·⑧은 리플렉션)
> java -Xmx1g -cp out Perf                                              # ⑨ 실측
> java EmptyPop.java                                                    # 빈 스택의 pop: Stack과 ArrayDeque의 예외
> ```
> **변형 과제**
> 1. ⑥에서 `new ArrayDeque<>(7)` 대신 `new ArrayDeque<>(63)`으로 시작해 64개를 넣어 보세요. 늘어난 길이는 몇인가요? 64칸 이상에서의 규칙(1.5배)과 맞나요?
> 2. ⑧에서 `remove("E")`(뒤쪽에 가까운 원소)로 바꿔 보세요. 이번에는 어느 쪽 원소가 움직이나요?
> 3. ⑨의 `Stack`을 `-XX:-EliminateLocks`로 다시 재 보세요. 잠금 제거가 꺼지면 시간이 어떻게 변하나요?

### 🔬 내부 동작

#### 칸 하나를 늘 비워 두는 이유

head와 tail 두 숫자만으로는 "비었다"와 "가득 찼다"가 똑같이 `head == tail`로 보여요. 해결책은 두 가지예요. 원소 수를 따로 세거나, 칸 하나를 영원히 비워 "`head == tail`이면 비었다"로만 쓰는 거예요. `ArrayDeque`는 후자예요. 넣은 직후 `head == tail`이 되면 그 즉시 `grow`해서 그 상태가 오래 남지 않게 해요. `size()`는 따로 저장하지 않고 `sub(tail, head, 길이)`로 계산해요. 그리고 비어 있는 칸은 언제나 `null`이라, 꺼낼 때 `null`이면 "비었다"로 판단해요. `null` 원소를 금지하는 진짜 이유예요.

#### `grow`의 규칙과 앞 토막 밀기

```java
int jump = (oldCapacity < 64) ? (oldCapacity + 2) : (oldCapacity >> 1);   // 작으면 약 2배, 크면 1.5배
final Object[] es = elements = Arrays.copyOf(elements, newCapacity);
if (tail < head || (tail == head && es[head] != null)) {                    // 감겨 있으면
    int newSpace = newCapacity - oldCapacity;
    System.arraycopy(es, head, es, head + newSpace, oldCapacity - head);    // 앞 토막을 끝으로
    for (int i = head, to = (head += newSpace); i < to; i++) es[i] = null;
}
```

`Arrays.copyOf`는 배열을 그대로 복사할 뿐이라, 배열 끝에 걸쳐 있던 앞 토막(head부터 옛 끝까지)과 0번부터 시작하는 뒤 토막 사이에 새 빈 공간이 생겨요. 그래서 앞 토막을 새 배열의 끝으로 밀어 다시 이어 붙여요(그림 ⑥: 8칸 → 18칸, head 1 → 11). 칸이 작을 때 2배 가까이 늘리는 건 작은 덱이 자주 늘어나는 비용을 줄이려는 것이고, 64칸부터 1.5배인 건 `ArrayList`와 같은 메모리 절약이에요(10-05).

#### 가운데 지우기는 "짧은 쪽"을 움직여요

`remove(Object)`·`removeFirstOccurrence`·반복자의 `remove`는 내부 `delete(i)`를 불러요. 소스 주석이 "원소 이동이 가장 적게 최적화한다"고 적은 대로, 지울 칸 **앞쪽 원소 수와 뒤쪽 원소 수를 비교해 짧은 쪽**을 한 칸씩 옮겨요.

```text
⑧ [A..F]에서 remove(B)     칸[_ A C D E F _ _] head=1 tail=6 길이=8 → [A, C, D, E, F]
```

B 앞에는 A 하나, 뒤에는 넷이라 A를 오른쪽으로 한 칸 옮기고 head를 올렸어요. `ArrayList.remove(i)`는 언제나 뒤쪽을 당기지만(10-05), `ArrayDeque`는 양쪽 다 열린 구조라 짧은 쪽을 고를 수 있어요. 그래도 원소를 찾는 데 O(n)이 들어요.

#### 반복자와 fail-fast — `modCount`가 없어요

`ArrayDeque`에는 `modCount`가 없어요(10-04). 반복자는 시작할 때 원소 수(`remaining`)를 기억하고, 다음 칸이 `null`이면 `ConcurrentModificationException`을 던지는 정도로만 변경을 감지해요. 그래서 반복 중 `removeFirst()`처럼 앞에서 꺼내는 변경은 예외 없이 지나가기도 해요. 반복 중에 바꾸지 말고, 지우려면 반복자의 `remove()`나 `removeIf`를 쓰세요.

#### 21의 `reversed()` — 뒤집힌 뷰

자바 21에서 `Deque`는 `SequencedCollection`을 상속해 `reversed()`를 얻었어요(10-18). 복사본이 아니라 **뷰**라서, 뷰의 앞에 넣으면 원본의 뒤에 들어가요. 그 전부터 있던 `descendingIterator()`는 뒤에서부터 도는 반복자예요.

```text
⑦ reversed()=[Z, C, B, A] → 뷰에 addFirst(Z) 후 원본 [A, B, C, Z] / descendingIterator ZCBA
```

#### 덱으로 푸는 문제들

- **너비 우선 탐색(BFS)**: 방문할 칸을 `offer`, 꺼낼 칸을 `poll`. 미로의 최단 거리, 트리의 층별 순회.
- **괄호 검사·되돌리기·DFS**: 스택(`push`·`pop`). 브라우저의 "뒤로 가기", 편집기의 실행 취소.
- **0-1 BFS**: 비용 0인 간선은 `addFirst`, 1인 간선은 `addLast`로 넣으면 다익스트라 없이 최단 거리.
- **슬라이딩 윈도 최댓값**: 덱에 "앞으로 최댓값이 될 수 있는 원소의 인덱스"만 단조 감소로 유지하면 창마다 O(1)(전체 O(n)).
- **최근 N개만 보관**: `if (d.size() == N) d.pollFirst(); d.offerLast(x);` — 고정 크기 기록, 이동 평균.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | `Stack`(`Vector` 상속, `push`·`pop`·`peek`·`empty`·`search`) | `@since 1.0` |
| 5 | `Queue`·`PriorityQueue`, `LinkedList`가 `Queue` 구현, `java.util.concurrent`의 `ConcurrentLinkedQueue`·`BlockingQueue` | JSR 166 |
| 6 | `Deque`·`ArrayDeque`, `LinkedList`가 `Deque` 구현, `LinkedBlockingDeque` | `@since 1.6` |
| 7 | `ConcurrentLinkedDeque`·`LinkedTransferQueue` | `@since 1.7` |
| 9 | `ArrayDeque` 재작성: 칸이 2의 거듭제곱일 필요 없음, `grow` 규칙(64칸 미만 약 2배, 이상 1.5배) | JDK 8·9 소스 비교 |
| 12 | 기본 생성자 16칸 → 17칸(문서대로 원소 16개) | JDK-8206123 |
| 21 | `Deque`가 `SequencedCollection` 상속 → `reversed()` | JEP 431 |

### 🔁 다른 언어로 치면

- **Python**: `collections.deque`가 덱이에요. `deque(maxlen=N)`이면 가득 찼을 때 반대쪽을 자동으로 버려서 "최근 N개"가 한 줄이에요. 스택은 보통 리스트의 `append`·`pop`을 써요. 스레드 간 큐는 `queue.Queue`예요.
- **C++**: `std::deque`는 고정 크기 블록들을 이어 붙인 구조라 인덱스 접근도 O(1)이에요. `std::stack`·`std::queue`는 다른 컨테이너를 감싸는 어댑터(기본 내부 컨테이너는 `std::deque`)라서 스택·큐 연산만 노출해요. 자바 `Stack`이 놓친 "구성" 방식이에요.
- **C#**: `Queue<T>`(내부는 원형 버퍼)와 `Stack<T>`(배열)이 따로 있어요. 표준 라이브러리에 양방향 덱 클래스는 없어요.
- **Kotlin**: `kotlin.collections.ArrayDeque`(1.4)는 원형 버퍼이면서 `MutableList`라 인덱스 접근도 돼요.
- **Go**: 표준 덱이 없어요. 슬라이스를 스택으로 쓰고, 큐는 슬라이스나 `container/list`, 성능이 필요하면 직접 만든 원형 버퍼를 써요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "큐는 `LinkedList`로 만드는 것"
> **사실**: 교과서가 연결 리스트로 큐를 설명해서 `Queue<X> q = new LinkedList<>()`가 습관처럼 퍼졌지만, 자바 6부터는 `ArrayDeque`가 더 빠르고 가벼워요(⑨). `LinkedList`는 원소마다 노드를 만들어요.

> [!bug] 🙅 흔한 오해: "`ArrayDeque`에서 앞에서 꺼내면 `ArrayList`처럼 원소를 당긴다"
> **사실**: head 칸 번호만 하나 올려요(③·⑥). 그래서 `ArrayList.remove(0)`(O(n))과 달리 O(1)이에요. 원소가 움직이는 건 `grow`할 때와 가운데를 지울 때뿐이에요.

> [!bug] 🙅 흔한 오해: "`Stack`은 스레드 안전하니 동시성 코드에 좋다"
> **사실**: 메서드 하나하나만 잠가서 "비었는지 보고 꺼내기" 같은 조합은 여전히 경쟁해요(5절 🔮). 동시성에는 `ConcurrentLinkedDeque`·`BlockingDeque`처럼 그 용도로 설계된 것을 쓰세요.

### 🏭 20년차 실무 노트

- **`Deque` 타입으로 받고, 이름으로 용도를 밝히세요.** `Deque<Node> stack`, `Deque<Job> queue`처럼 변수 이름에 역할을 쓰고, 그 역할의 메서드만 쓰세요. 코드 리뷰에서 `push`와 `offer`가 섞인 덱을 보면 거의 버그예요.
- **`ArrayDeque`는 스레드 안전하지 않아요.** 여러 스레드가 작업 큐로 함께 쓰면 head·tail이 엉켜 작업이 사라지거나 같은 작업이 두 번 나가요. 생산자-소비자는 `BlockingQueue`(14-12)예요.
- **줄어들지 않아요.** `ArrayDeque`도 `ArrayList`처럼 배열을 줄이지 않아요. 순간적으로 수백만 개가 쌓였던 큐는 비워도 큰 배열을 계속 쥐고 있어요. 오래 사는 큐라면 크기에 상한을 두거나, 다 비웠을 때 새 객체로 바꾸세요.

> [!danger] 🔥 실무 사고 — "알림 발송 워커가 가끔 일을 반쯤 하고 멈춰요"
> **증상**: 배치가 알림 작업을 큐에 담아 워커에 넘기는데, 가끔 일부만 발송되고 워커가 "작업 없음"으로 끝났어요. 로그에는 오류가 하나도 없었고, 남은 작업은 다음 배치 때 한꺼번에 나갔어요.
> **원인**: 큐는 `LinkedList`였고, 워커는 `while ((job = queue.poll()) != null) send(job);`이었어요. 그런데 작업을 만드는 쪽이 수신 거부 사용자에 대해 `null`을 그대로 큐에 넣고 있었어요. `LinkedList`는 `null`을 받아 주고, 워커는 꺼낸 `null`을 "큐가 비었다"로 읽고 루프를 끝냈어요.
> **해결**: 큐를 `ArrayDeque`로 바꿨더니 `null`을 넣는 순간 `NullPointerException`이 나서 진짜 원인(만드는 쪽의 `null`)이 바로 드러났어요. 만드는 쪽에서 수신 거부 사용자를 걸렀고, 워커는 `isEmpty()`로 종료를 판단하게 했어요.
> **교훈**: `poll`의 `null`은 "비었다"는 신호예요. 큐에 `null`이 들어갈 수 있으면 그 신호가 거짓말을 해요. `null`을 거부하는 컬렉션은 버그를 일찍, 시끄럽게 드러내 줘요.

### 🎤 면접 포인트

> [!question]- Q. 자바에서 스택이 필요하면 무엇을 쓰나요? `Stack` 클래스를 쓰지 않는 이유는?
> **답변 뼈대**: `Deque<E> stack = new ArrayDeque<>()`를 쓰고 `push`·`pop`·`peek`를 씁니다. `Stack` 클래스는 자바 1.0 시절 클래스로 `Vector`를 상속해서 `add(0, x)`나 `get(i)`처럼 스택이 아닌 연산까지 열려 있어 추상화가 새고, 반복 순서도 밑에서부터입니다. 또 모든 연산이 `synchronized` 메서드를 거쳐서 혼자 쓸 때도 잠금 비용이 드는데, 메서드 단위 잠금이라 동시성 문제를 실제로 해결해 주지도 못합니다. `Stack`의 Javadoc도 `Deque`를 쓰라고 권합니다. `ArrayDeque`는 배열을 원형 버퍼로 써서 양 끝 연산이 O(1)이고 노드를 만들지 않아 `LinkedList`보다도 빠릅니다.
> **꼬리 질문** → "`ArrayDeque`는 앞에서 꺼낼 때 어떻게 O(1)인가요?" → 배열과 head·tail 두 인덱스를 두고, 꺼낼 때는 head 칸을 비우고 head를 하나 올릴 뿐 다른 원소를 옮기지 않습니다. 인덱스가 배열 끝을 넘으면 0으로 돌아가는 원형 구조라 앞쪽 빈 칸을 재사용하고, 가득 차면 더 큰 배열로 복사하면서 끝에 걸친 앞 토막을 뒤로 옮겨 순서를 유지합니다.

### 🔗 근거

- 실행 확인(2026-12-30, JDK 25.0.5.1): `EmptyPop.java`(빈 스택의 예외 두 가지)
- 실행 확인(JDK 25): `QueueDemo.java`(①~⑧), `Perf.java`(⑨), 퀴즈 1(`[3, 1, 2] 3 1 [2]`), 퀴즈 2(`[3, 10, 5]`), 3절 함정 예(`[3, 1, 2]`)
- JDK 25 소스: `java.util.ArrayDeque`(`elements`·`head`·`tail`, `16 + 1`, `inc`·`dec`·`sub`, `addFirst`·`addLast`·`pollFirst`, `grow`의 `jump`, `delete(i)`의 "least element motion", `DeqIterator`), `java.util.Stack`(`extends Vector`, `synchronized pop`·`peek`, "should be used in preference to this class"), `Vector`(`synchronized elementAt`·`removeElementAt`), `Queue` `@since 1.5`, `Deque` `@since 1.6`
- [JDK-8206123 — ArrayDeque 기본 생성자 용량](https://bugs.openjdk.org/browse/JDK-8206123) · [JDK 9 GA의 ArrayDeque 소스](https://github.com/openjdk/jdk/blob/jdk-9%2B181/jdk/src/java.base/share/classes/java/util/ArrayDeque.java) · [JDK 12의 ArrayDeque 소스](https://github.com/openjdk/jdk/blob/jdk-12%2B33/src/java.base/share/classes/java/util/ArrayDeque.java)
- Joshua Bloch, 『Effective Java』 3판 아이템 18(상속보다는 컴포지션을 사용하라) · JEP 431
