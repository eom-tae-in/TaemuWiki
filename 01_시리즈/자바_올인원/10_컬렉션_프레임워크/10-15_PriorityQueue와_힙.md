---
id: "10-15"
title: PriorityQueue와 힙
part: "[[10-00_컬렉션_프레임워크_지도]]"
level: 3
since: "1.5"
checked_jdk: 25
status: review
prereq: ["[[10-14_Queue·Deque]]", "[[10-07_Comparable과_Comparator]]", "[[10-12_TreeMap과_레드-블랙_트리]]"]
aliases: [PriorityQueue, 우선순위 큐, 힙, heap, 이진 힙, binary heap, 최소 힙, 최대 힙, min-heap, max-heap, siftUp, siftDown, heapify, 상위 k개, top-k, 힙 정렬, 다익스트라]
tags: [java/collections, level/3, interview]
---

# 10-15. PriorityQueue와 힙 — "가장 급한 것"을 O(log n)에 꺼내는 법

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 먼저 온 것을 먼저 꺼내는 큐(`ArrayDeque`, 10-14)와, 모든 원소를 정렬 상태로 유지하는 `TreeSet`·`TreeMap`(10-12·10-13)을 봤어요.
> **이 노트**는 그 둘 사이에 있는 **우선순위 큐** `PriorityQueue`예요. 들어온 순서가 아니라 **가장 작은(급한) 것부터** 꺼내요. 비결은 배열 하나를 이진 트리처럼 쓰는 **힙**(heap)이에요. "맨 위가 가장 작다"는 것만 보장하는 **부분 정렬**이라, 전체를 정렬해 두는 것보다 훨씬 가벼워요. 넣고 꺼낼 때 원소가 오르내리는 과정을 그림으로 보고, 반복 순서·같은 우선순위·가변 원소의 함정과 "상위 k개" 같은 실전 패턴을 실험으로 확인해요.
> **다음**은 특별한 목적을 위한 맵들이에요: [[10-16_특수_목적_Map|10-16 특수 목적 Map]]
>
> **본편** 약 30분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3

## 1. 한 문장으로, 그리고 비유

> **`PriorityQueue`는 넣은 순서와 상관없이 언제나 "가장 작은 것"(비교자 기준으로 가장 앞서는 것)을 먼저 꺼내 주는 큐이고, 속은 "부모가 자식보다 작거나 같다"는 규칙만 지키는 배열, 즉 최소 힙이에요.**

> [!tip] 🏭 자바 공장 비유 — 응급실 대기실과 반장 규칙
> 공장 의무실은 도착 순서가 아니라 **위급한 순서**로 진료해요. 그런데 대기자 전원을 위급도 순으로 한 줄로 세워 두면, 새 환자가 올 때마다 줄 전체를 고쳐 세워야 해요. 그래서 의무실은 **피라미드 반장 규칙**을 써요. "각 반장은 자기 바로 아래 두 사람보다 위급하다." 이것만 지키면 꼭대기는 언제나 가장 위급한 사람이에요. 새 환자는 맨 아래에 세웠다가 자기 반장보다 위급하면 자리를 바꾸며 올라가요. 꼭대기 환자가 진료실에 들어가면 맨 끝 사람을 꼭대기에 세우고, 아래 둘 중 더 위급한 사람과 자리를 바꾸며 내려보내요. 피라미드 높이만큼만 움직이면 돼요.
>
> **비유가 깨지는 지점**: 피라미드는 "옆 사람끼리 누가 더 위급한지"는 전혀 모르는 **부분 정렬**이에요. 그래서 대기실 명단(반복·`toString`)을 앞에서부터 읽으면 위급도 순서가 아니에요(4절). 그리고 위급도가 같은 두 사람 중 누가 먼저 들어갈지는 정해져 있지 않아요. 먼저 온 사람이 먼저라는 보장이 없어요(5절).

## 2. 쓰는 법 — 최소 힙이 기본

```java
PriorityQueue<Integer> min = new PriorityQueue<>(List.of(5, 1, 8, 3, 9, 2));      // 자연 순서: 작은 것부터
PriorityQueue<Integer> max = new PriorityQueue<>(Comparator.reverseOrder());       // 큰 것부터
max.addAll(List.of(5, 1, 8, 3, 9, 2));
```

```text
① 최소 힙 poll 순서 → 1 2 3 5 8 9 / 최대 힙 → 9 8 5 3 2 1
```

`Queue`의 메서드(10-14)를 그대로 써요. `offer`로 넣고, `poll`로 가장 작은 것을 꺼내고, `peek`으로 꺼내지 않고 봐요. 순서의 기준은 원소의 `compareTo`(자연 순서) 또는 생성자에 준 `Comparator`예요(10-07). 객체라면 `new PriorityQueue<>(Comparator.comparing(Task::deadline))`처럼 기준을 줘요.

| 연산 | 비용 | 이유(3절) |
|---|---|---|
| `peek()` | O(1) | 맨 위(배열 0번 칸)가 최솟값 |
| `offer(e)` | O(log n) | 맨 끝에 두고 위로 올리기(siftUp) |
| `poll()` | O(log n) | 맨 위를 빼고 맨 끝을 올린 뒤 아래로 내리기(siftDown) |
| `new PriorityQueue<>(컬렉션)` | O(n) | 한꺼번에 힙 만들기(heapify, 🔬) |
| `contains`·`remove(Object)` | O(n) | 순서가 부분적이라 다 훑어야 해요 |

`null`은 넣을 수 없어요(`poll`의 `null`이 "비었다"는 뜻이니까요, 10-14). 비교자 없이 `Comparable`이 아닌 객체를 넣으면 **첫 번째 원소부터** `ClassCastException`이에요.

```text
⑦ offer(null) → NullPointerException / 비교 불가 원소 하나 offer → ClassCastException
```

**핵심 정리** — `PriorityQueue` = 가장 작은 것부터 꺼내는 큐. 기본은 최소 힙, `Comparator.reverseOrder()`면 최대 힙. `peek` O(1), `offer`·`poll` O(log n).

## 3. 그림으로 — 배열 하나로 만든 트리

🎬 그림으로 먼저 봐요.

![[10-15_heap.svg]]

> [!note] 🎬 장면 해설
> ① 배열 `[1, 3, 2, 7, 4, 5]`를 위에서 아래로, 왼쪽에서 오른쪽으로 채우면 트리가 돼요. i번 칸의 부모는 (i − 1) / 2번, 자식은 2i + 1번과 2i + 2번이에요. 규칙은 "부모 ≤ 자식" 하나뿐이에요.
> ② `offer(0)`은 일단 배열 맨 끝(6번 칸)에 둬요. 트리에서 다음 빈자리예요.
> ③ 부모(2번 칸의 2)보다 작으니 자리를 바꿔요(siftUp).
> ④ 새 부모(0번 칸의 1)보다도 작아 루트까지 올라가요. 비교는 올라간 층수만큼, 많아야 트리 높이 log₂ n번이에요.
> ⑤ `poll()`은 루트의 0을 돌려주고, 빈 루트에 배열 맨 끝 원소(2)를 옮겨요.
> ⑥ 2는 두 자식(3, 1) 중 작은 1보다 크니 자리를 바꾸고, 새 자리의 자식 5보다는 작으니 멈춰요(siftDown).
> ⑦ 형제끼리는 순서가 없어서, 배열 순서 `[1, 3, 2, 7, 4, 5]`는 꺼내는 순서 1, 2, 3, 4, 5, 7과 달라요.
> ⑧ 다섯 줄 요약이에요.

실습 ③이 리플렉션으로 실제 배열(`queue` 필드)을 본 결과예요. 그림과 같아요.

```text
③ 처음        queue = [1, 3, 2, 7, 4, 5] (배열 길이 11)
③ offer(0) 후 queue = [0, 3, 1, 7, 4, 5, 2] (배열 길이 11)
③ poll()=0 후 queue = [1, 3, 2, 7, 4, 5] (배열 길이 11)
```

원소가 n개인 완전 이진 트리의 높이는 log₂ n이라, 100만 개여도 20층이에요. `offer`·`poll`이 O(log n)인 이유예요. 그리고 트리인데도 노드 객체나 포인터가 없어요. 칸 번호 계산(`(k - 1) >>> 1`, `(k << 1) + 1`)만으로 부모·자식을 찾으니, `TreeMap`(노드당 40바이트, 10-12)보다 메모리가 훨씬 적고 원소가 배열에 모여 있어 캐시에도 유리해요. 기본 배열 길이는 11이고, 가득 차면 `ArrayDeque`와 같은 규칙(64칸 미만이면 약 2배, 이상이면 1.5배)으로 늘어나요.

> [!example]- 🔮 예측해 보기: 힙에서 두 번째로 작은 원소는 어디에 있을까? (클릭해서 정답 확인)
> **정답**: 루트의 두 자식(1번 또는 2번 칸) 중 하나예요.
> **해설**: 두 번째로 작은 원소의 부모는 그보다 작거나 같아야 하니, 부모가 될 수 있는 건 최솟값(루트)뿐이에요. 그래서 반드시 루트의 자식이에요. 그림 ①에서도 두 번째로 작은 2는 2번 칸에 있고, 1번 칸의 3보다 뒤에 있어요. 세 번째로 작은 원소는 루트의 자식이거나 손자일 수 있어서 위치를 좁히기가 더 어려워요. 힙이 "맨 위 하나"만 싸게 알려 주는 구조라는 뜻이에요.

**핵심 정리** — 힙 = 배열로 만든 완전 이진 트리 + "부모 ≤ 자식". `offer`는 맨 끝에서 위로(siftUp), `poll`은 맨 끝을 루트로 옮겨 아래로(siftDown). 높이 log₂ n만큼만 움직인다.

## 4. 함정 — 반복 순서는 우선순위 순서가 아니에요

> [!warning] ⚠️ 함정: `for-each`·`toString`·`stream()`은 배열 순서예요
> ```text
> ② toString → [1, 3, 2, 7, 4, 5] / poll 순서 → 1 2 3 4 5 7
> ```
> `PriorityQueue`의 반복자는 내부 배열을 0번 칸부터 그대로 훑어요. Javadoc도 "반복자는 어떤 특정한 순서로도 원소를 돌려준다고 보장하지 않는다"고 적어요. 맨 앞 하나만 맞고 나머지는 형제끼리 뒤섞여 있어요. 우선순위 순서로 보고 싶으면 **복사본에서 `poll`을 반복**하거나(`new PriorityQueue<>(pq)`는 O(n) 복사), Javadoc이 권하는 대로 배열로 꺼내 정렬하세요(`Arrays.sort(pq.toArray())`). 디버깅 로그에 `pq.toString()`을 찍고 "순서가 틀렸다"고 오해하는 일이 아주 흔해요.

**핵심 정리** — 우선순위 순서는 `poll`로만 얻는다. 반복·출력·스트림은 배열 순서.

## 5. 같은 우선순위는 먼저 온 순서가 아니에요

```java
PriorityQueue<Task> tasks = new PriorityQueue<>(Comparator.comparingInt(Task::priority));
for (String s : List.of("A", "B", "C", "D", "E", "F")) tasks.offer(new Task(s, 1));
tasks.offer(new Task("급함", 0));
```

```text
④ 우선순위 1인 A~F를 넣고 0인 '급함'을 넣은 뒤 poll → 급함 C F E D A B
```

`급함`이 맨 먼저인 건 맞아요. 그런데 우선순위가 같은 A~F는 `C F E D A B`라는 엉뚱한 순서로 나왔어요. 힙은 **안정적이지 않아요**(10-07의 안정 정렬과 반대). siftUp·siftDown이 같은 값끼리의 상대 순서를 신경 쓰지 않거든요. "같은 우선순위면 먼저 온 것부터"가 필요하면 **도착 번호**를 두 번째 기준으로 넣으세요.

```java
record Ticket(int priority, long seq, String body) {}
AtomicLong seq = new AtomicLong();
PriorityQueue<Ticket> q = new PriorityQueue<>(
        Comparator.comparingInt(Ticket::priority).thenComparingLong(Ticket::seq));
q.offer(new Ticket(1, seq.getAndIncrement(), "A"));    // 같은 우선순위는 seq가 작은 것부터
```

이렇게 하면 비교 결과가 0이 되는 일이 없어져서 순서가 완전히 정해져요.

**핵심 정리** — 힙은 불안정. 같은 우선순위의 FIFO가 필요하면 `thenComparingLong(seq)`로 도착 번호를 기준에 더한다.

## 6. 함정 — 안에 든 원소의 우선순위를 바꾸면 힙이 깨져요

> [!warning] ⚠️ 함정: 넣은 뒤에 비교 기준 필드를 바꾸지 마세요
> ```text
> ⑥ d를 0으로 바꾼 뒤 peek → a1 / poll 순서 → a1 d0 b2 c3
> ```
> 우선순위 4였던 `d`를 큐 안에서 0으로 바꿨더니, `peek`은 여전히 `a1`이고 `d0`은 두 번째로 나왔어요. 힙은 `offer`·`poll` 때만 규칙을 맞춰요. 원소가 제자리에서 바뀌면 그 사실을 알 길이 없어서 "부모 ≤ 자식" 규칙이 깨진 채로 남아요. `HashSet`의 가변 원소 함정(10-13)과 같은 뿌리예요. 우선순위를 바꾸려면 **`remove(e)` → 값 변경 → `offer(e)`** 순서로 하세요(`remove(Object)`는 찾느라 O(n)). 원소는 불변 레코드로 두고 새 원소를 넣는 편이 더 안전해요(🔬 "지연 삭제").

**핵심 정리** — 큐 안에서 원소의 비교 기준을 바꾸면 힙이 깨진다. 빼고 바꾸고 다시 넣거나, 불변 원소 + 새로 넣기.

## 7. 힙으로 푸는 문제들과 실측

**상위 k개**: 100만 개 중 가장 큰 5개가 필요하다고 전부 정렬(O(n log n))할 필요는 없어요. **크기 k짜리 최소 힙**을 두고, 힙의 최솟값보다 큰 원소가 오면 최솟값을 빼고 넣어요. 힙에는 "지금까지 본 것 중 큰 k개"가 남고, 그중 가장 작은 것이 맨 위에서 문지기를 해요. 비용은 O(n log k)이고, 메모리는 k개뿐이라 끝없이 흘러오는 데이터(스트림, 로그)에도 쓸 수 있어요.

```java
PriorityQueue<Integer> topK = new PriorityQueue<>();           // 최소 힙
for (int v : data) {
    if (topK.size() < 5) topK.offer(v);
    else if (v > topK.peek()) { topK.poll(); topK.offer(v); }
}
```

```text
⑤ 100만 개 중 상위 5 (힙) → [2147474276, 2147467292, 2147451888, 2147446724, 2147440408] / 정렬로 확인 → (같은 5개)
```

가장 **작은** k개라면 거꾸로 크기 k짜리 **최대 힙**을 써요. 헷갈리면 "맨 위 = 탈락 후보"라고 기억하세요.

그 밖에 힙이 단골인 곳이에요.

- **여러 정렬된 목록 합치기**(k-way merge): 각 목록의 맨 앞 원소를 힙에 넣고, 꺼낸 원소의 목록에서 다음 원소를 넣어요. 큰 로그 파일 여러 개를 시간순으로 합칠 때예요.
- **다익스트라 최단 경로·A\* 탐색**: "지금까지 가장 가까운 정점"을 매번 꺼내요.
- **이벤트 시뮬레이션·타이머**: "가장 이른 시각의 일"을 꺼내요. 자바의 `DelayQueue`·`ScheduledThreadPoolExecutor`도 속은 힙이에요(14장).
- **실시간 중앙값**: 작은 절반은 최대 힙, 큰 절반은 최소 힙에 나눠 담고 두 맨 위를 봐요.

**한꺼번에 만들기가 더 싸요.** 실습 ⑧은 원소 100만 개로 힙을 만드는 두 방법의 비교 횟수를 셌어요.

```text
⑧ 무작위 100만 개: 생성자(heapify) 비교 1,881,428번 25 ms · offer 100만 번 비교 2,278,908번 55 ms · poll 100만 번 비교 34,914,091번 440 ms
⑧ 내림차순 100만 개: 생성자(heapify) 비교 1,999,974번 16 ms · offer 100만 번 비교 17,951,445번 163 ms · poll 100만 번 비교 34,402,891번 189 ms
```

- **생성자**(`new PriorityQueue<>(컬렉션)`)는 아래층부터 한꺼번에 힙을 만들어 언제나 **2n번 이하**예요(O(n), 🔬).
- **`offer`를 하나씩**: 무작위 데이터면 대개 한두 층에서 멈춰 원소당 2.3번이지만, 내림차순(최소 힙의 최악)이면 새 원소가 매번 루트까지 올라가 원소당 18번(≈ log₂ n)이에요.
- **`poll`**은 매번 바닥까지 내려가며 한 층에 2번씩 비교해 원소당 약 35번이에요. 힙에서 모두 꺼내는 건 사실상 **힙 정렬**이고, `Arrays.sort`보다 느려요. 전체 정렬이 목적이면 정렬을 쓰세요.

**핵심 정리** — 상위 k개 = 크기 k 힙, O(n log k). 이미 있는 원소로 만들 땐 생성자(O(n)). 전부 정렬된 순서가 필요하면 힙 말고 정렬.

## 8. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `PriorityQueue` = 가장 작은 것부터 꺼내는 큐. 최대 힙은 `Comparator.reverseOrder()`
> 2. 속은 배열 최소 힙: 부모 `(i−1)/2`, 자식 `2i+1`·`2i+2`, 규칙은 "부모 ≤ 자식" 하나
> 3. `peek` O(1), `offer`(siftUp)·`poll`(siftDown) O(log n), `contains`·`remove(Object)` O(n), 생성자 heapify O(n)
> 4. 반복·`toString`·스트림은 **배열 순서** → 우선순위 순서는 `poll`로만
> 5. 불안정: 같은 우선순위의 FIFO가 필요하면 도착 번호를 두 번째 기준으로
> 6. 큐 안의 원소의 기준을 바꾸면 힙이 깨짐 → `remove` → 변경 → `offer`, 또는 불변 원소
> 7. 상위 k개 = 크기 k짜리 반대 방향 힙, O(n log k). `null` 금지, 스레드 공유는 `PriorityBlockingQueue`

## 9. ✅ 스스로 설명해 보기

- [ ] 배열 칸 번호로 부모·자식을 찾는 공식과 "부모 ≤ 자식" 규칙을 말할 수 있다
- [ ] `offer`와 `poll`이 각각 원소를 어떻게 움직이는지, 왜 O(log n)인지 설명할 수 있다
- [ ] `PriorityQueue`를 `for-each`로 돌면 왜 정렬 순서가 아닌지 말할 수 있다
- [ ] 같은 우선순위를 먼저 온 순서로 꺼내는 비교자를 만들 수 있다
- [ ] 100만 개 중 상위 10개를 O(n log k)로 구하는 코드를 쓸 수 있다

> [!example]- 🧩 퀴즈 1: 출력은? (클릭해서 정답 확인)
> ```java
> PriorityQueue<String> pq = new PriorityQueue<>(Comparator.comparingInt(String::length));
> pq.addAll(List.of("ccc", "a", "bb", "dddd"));
> System.out.println(pq.peek() + " " + pq.size());
> pq.poll(); pq.offer("e");
> System.out.println(pq.poll() + " " + pq.poll());
> ```
> **정답**: 첫 줄 `a 4`, 둘째 줄 `e bb`
> **해설**: 기준이 문자열 **길이**라 가장 짧은 `a`가 맨 위예요. `peek`은 꺼내지 않으니 크기는 4 그대로예요. `poll`로 `a`를 꺼내고 길이 1인 `e`를 넣으면, 다시 가장 짧은 `e`가 먼저, 그다음 길이 2인 `bb`가 나와요. 넣은 시점이 늦어도 우선순위가 앞서면 먼저 나와요.

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> PriorityQueue<Integer> h = new PriorityQueue<>(Comparator.reverseOrder());
> for (int v : new int[]{7, 2, 9, 4, 1, 8}) { h.offer(v); if (h.size() > 3) h.poll(); }
> System.out.println(h.peek() + " " + h.size());
> ```
> **정답**: `4 3`
> **해설**: 최대 힙에 넣고 크기가 3을 넘으면 **가장 큰 것**을 버려요. 그러면 끝까지 남는 건 가장 작은 3개 `{1, 2, 4}`예요. 최대 힙이니 맨 위(`peek`)는 그중 가장 큰 4예요. "가장 작은 k개는 최대 힙, 가장 큰 k개는 최소 힙"이고, 맨 위는 언제나 "다음에 탈락할 후보"예요.

> [!success] ➡️ 다음 노트
> [[10-16_특수_목적_Map|10-16 특수 목적 Map]] — 키가 열거형일 때 배열로 바뀌는 `EnumMap`, `equals` 대신 `==`로 비교하는 `IdentityHashMap`, 키가 쓰이지 않으면 저절로 사라지는 `WeakHashMap`을 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(실제 코드는 "구멍"을 옮겨요, heapify가 O(n)인 이유, `remove(Object)`와 반복자의 `remove`, 생성자가 비교자를 물려받는 규칙, 지연 삭제와 감소 연산) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/10-15/` (`PQDemo.java`, `Heapify.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/10-15
> javac -d out PQDemo.java Heapify.java
> java --add-opens java.base/java.util=ALL-UNNAMED -cp out PQDemo   # ①~⑦ (③은 리플렉션)
> java -Xmx1g -cp out Heapify                                        # ⑧ 비교 횟수와 시간
> ```
> **변형 과제**
> 1. ④의 비교자에 도착 번호를 더해(5절) 다시 실행해 보세요. A~F가 넣은 순서로 나오나요?
> 2. ⑧에 "오름차순 100만 개"를 추가해 보세요. 최소 힙에 오름차순으로 `offer`하면 원소당 비교가 몇 번일까요? 예상한 뒤 확인하세요.
> 3. ⑤를 "가장 작은 5개"로 바꿔 보세요. 어떤 힙을 써야 하고, `if` 조건은 어떻게 바뀌나요?

### 🔬 내부 동작

#### 실제 코드는 "자리 바꾸기"가 아니라 "구멍 옮기기"예요

그림은 자리를 바꾸는(swap) 모습으로 그렸지만, JDK 25의 `siftUpComparable`은 이래요.

```java
private static <T> void siftUpComparable(int k, T x, Object[] es) {
    Comparable<? super T> key = (Comparable<? super T>) x;
    while (k > 0) {
        int parent = (k - 1) >>> 1;
        Object e = es[parent];
        if (key.compareTo((T) e) >= 0) break;     // 부모보다 크거나 같으면 멈춤
        es[k] = e;                                 // 부모를 아래로 내리고
        k = parent;                                // 구멍이 위로 올라감
    }
    es[k] = key;                                   // 마지막 자리에 한 번만 씀
}
```

새 원소를 매번 배열에 쓰지 않고 손에 든 채로, 부모들을 한 칸씩 내려 **빈 자리(구멍)** 를 위로 올린 뒤 마지막에 한 번만 써요. 자리 바꾸기는 한 단계에 쓰기 2번이지만 이건 1번이라 더 빨라요. `siftDown`도 같아요. `>>> 1`은 2로 나누기, `(k << 1) + 1`은 2k + 1이에요(03-06). 첫 원소를 넣을 때도 `(Comparable) x` 캐스트를 먼저 하기 때문에, 비교할 상대가 없는데도 `ClassCastException`이 나요(⑦).

`siftDown`에는 `int half = n >>> 1;`이라는 줄이 있어요. 칸 번호가 n/2 이상이면 자식이 없는 잎(leaf)이라 거기서 멈춰요. 완전 이진 트리에서는 원소의 절반이 잎이에요.

#### heapify가 O(n)인 이유

```java
private void heapify() {
    final Object[] es = queue;
    int n = size, i = (n >>> 1) - 1;               // 마지막 "자식 있는" 칸부터
    for (; i >= 0; i--) siftDownComparable(i, (E) es[i], es, n);
}
```

배열을 그대로 두고, 자식이 있는 마지막 칸부터 0번까지 거꾸로 siftDown해요. 아래층 작은 힙들이 먼저 완성되고, 그 위에서 합쳐지는 방식이에요. 비용을 따져 보면 원소의 절반(잎)은 아예 안 움직이고, 4분의 1은 많아야 1층, 8분의 1은 2층… 내려가요. 합은 n × (1/4 + 2/8 + 3/16 + …) = n × 1, 비교는 층마다 2번이니 **2n번 이하**예요. 실습 ⑧의 1,881,428번(무작위)·1,999,974번(내림차순)이 그 상한 200만 번 아래에 있어요. 하나씩 `offer`하면 원소마다 "현재 높이"만큼 올라갈 수 있어서 최악이 n log n이에요.

#### `remove(Object)`와 반복자의 `remove`

`remove(o)`는 `indexOf`로 배열을 훑어 칸 i를 찾고(O(n)), `removeAt(i)`로 지워요. 맨 끝 원소를 i번 칸으로 옮긴 뒤 먼저 siftDown하고, 움직이지 않았으면 siftUp해요. 옮겨 온 원소가 그 자리의 자식보다 클 수도, 부모보다 작을 수도 있거든요.

반복자로 지울 때는 더 까다로워요. 맨 끝 원소가 **이미 지나간 앞쪽 칸**으로 올라오면 반복자가 그 원소를 영영 못 보게 돼요. 그래서 `PriorityQueue.Itr`에는 `forgetMeNot`이라는 작은 `ArrayDeque`가 있어서, 이렇게 앞으로 밀려난 원소를 따로 모아 두었다가 배열을 다 돈 뒤에 돌려줘요. 이름 그대로 "날 잊지 마"예요. `PriorityQueue`는 `modCount`를 갖고 있어서 fail-fast도 지켜요(10-04).

#### 생성자는 비교자를 물려받기도, 버리기도 해요

```java
public PriorityQueue(Collection<? extends E> c) {
    if (c instanceof SortedSet<?> ss)        → ss의 비교자를 쓰고, 이미 정렬돼 있으니 그대로 복사
    else if (c instanceof PriorityQueue<?> pq) → pq의 비교자를 쓰고, 이미 힙이니 그대로 복사
    else                                      → 비교자 없음(자연 순서) + heapify
}
```

(실제 코드를 줄인 의사 코드예요.) 그래서 최대 힙 `max`를 `new PriorityQueue<>(max)`로 복사하면 최대 힙이지만, 같은 원소를 `new PriorityQueue<>(new ArrayList<>(max))`로 만들면 **최소 힙**이 돼요. 비교자를 유지하려면 `new PriorityQueue<>(cmp)`를 만든 뒤 `addAll`하세요(이 경우는 하나씩 `offer`라 O(n log n)이에요).

#### 지연 삭제 — "감소 연산"이 없을 때

다익스트라는 "이 정점까지의 거리가 줄었다"며 큐 안 원소의 우선순위를 낮추는 **감소 연산**(decrease-key)을 원해요. `PriorityQueue`에는 그런 연산이 없고, 6절대로 `remove` 후 `offer`는 O(n)이에요. 실무와 알고리즘 대회에서는 **지연 삭제**(lazy deletion)를 써요. 거리가 줄면 새 `(거리, 정점)`을 그냥 또 넣고, 꺼낼 때 "이미 처리한 정점이거나 기록된 거리보다 큰, 낡은 항목"이면 버려요. 큐에 중복이 쌓이지만 각 연산이 O(log n)으로 유지돼요.

```java
while (!pq.isEmpty()) {
    Node cur = pq.poll();
    if (cur.dist() > dist[cur.v()]) continue;      // 낡은 항목은 건너뛰기
    for (Edge e : graph[cur.v()]) { … if (nd < dist[e.to()]) { dist[e.to()] = nd; pq.offer(new Node(e.to(), nd)); } }
}
```

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 5 | `PriorityQueue`·`PriorityBlockingQueue`·`DelayQueue`(속은 힙) | JSR 166, `@since 1.5` |
| 8 | `PriorityQueue(Comparator)` 생성자(그 전에는 용량을 함께 줘야 했어요), `spliterator` | `@since 1.8` |
| 21 | `SequencedCollection`에 들어가지 않아요. 순서가 "꺼내는 순서"뿐이라 `getFirst`·`reversed`가 의미 없어서예요 | JEP 431 |

### 🔁 다른 언어로 치면

- **Python**: `heapq` 모듈이 **리스트를 힙처럼 다루는 함수**를 줘요(`heappush`·`heappop`·`heapify`). 3.13까지는 최소 힙 함수만 있어서 최대 힙은 값에 `-`를 붙이는 게 관용구였고, 3.14부터는 `heappush_max`·`heappop_max` 같은 최대 힙 함수도 생겼어요. `heapq.nlargest(k, data)`가 이 노트의 "상위 k개"예요.
- **C++**: `std::priority_queue`는 기본이 **최대 힙**이에요(자바와 반대). 최소 힙은 `std::greater<>`를 줘요. `std::make_heap`·`push_heap`·`pop_heap`으로 배열을 직접 힙으로 쓸 수도 있어요.
- **C#**: .NET 6부터 `PriorityQueue<TElement, TPriority>`가 생겼어요. 원소와 우선순위를 따로 받고, 속은 자식이 4개인 4진 힙이에요. 역시 불안정해요.
- **Go**: `container/heap`은 인터페이스(`Len`·`Less`·`Swap`·`Push`·`Pop`)를 직접 구현한 슬라이스에 힙 연산을 해 줘요.
- **Kotlin**: 따로 없이 `java.util.PriorityQueue`를 그대로 써요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "자료구조 힙과 JVM 힙 메모리는 관계가 있다"
> **사실**: 이름만 같아요. 자료구조 힙은 이 노트의 "부모 ≤ 자식" 트리이고, JVM 힙은 `new`로 만든 객체가 사는 메모리 영역이에요(16장). 메모리 영역의 "힙"은 "아무렇게나 쌓아 둔 더미"라는 일반적인 뜻에서 왔어요.

> [!bug] 🙅 흔한 오해: "`PriorityQueue`는 정렬된 컬렉션이다"
> **사실**: 맨 앞 하나만 보장하는 부분 정렬이에요(4절). 정렬 상태로 유지하며 범위 검색까지 하려면 `TreeSet`·`TreeMap`이에요. 대신 `TreeSet`은 중복을 못 넣고(비교 결과 0이면 같은 원소, 10-13) 노드가 무거워요. "중복 허용 + 가장 작은 것만 자주 꺼냄"이면 `PriorityQueue`, "정렬 순서로 훑기·범위 검색"이면 `TreeSet`이에요.

> [!bug] 🙅 흔한 오해: "`PriorityQueue`는 스레드 안전하다(큐니까)"
> **사실**: 아니에요. 여러 스레드가 함께 쓰려면 `PriorityBlockingQueue`(비면 `take`가 기다림, 14-12)를 쓰세요. 크기 제한이 없는 큐라는 점도 기억하세요.

### 🏭 20년차 실무 노트

- **`Comparable`보다 명시적 `Comparator`를 주세요.** `new PriorityQueue<>()`에 `Order`를 넣으면 `Order.compareTo`가 "우선순위"가 되는데, 그 `compareTo`는 다른 팀이 화면 정렬용으로 바꿀 수도 있어요. 큐의 기준은 `new PriorityQueue<>(BY_DEADLINE)`처럼 큐를 만드는 곳에 드러내세요.
- **우선순위 큐는 굶주림(starvation)을 만들 수 있어요.** 높은 우선순위 작업이 끝없이 들어오면 낮은 우선순위 작업은 영영 안 나와요. 대기 시간이 길수록 우선순위를 올리는 **에이징**(aging)을 기준에 섞거나, 우선순위별 큐를 두고 번갈아 꺼내세요.
- **큐 크기를 관찰하세요.** 생산이 소비보다 빠르면 `PriorityQueue`는 끝없이 커져요. 크기를 지표로 내보내고, 상한을 넘으면 낮은 우선순위부터 버리거나 받기를 멈추는 정책을 정해 두세요.

> [!danger] 🔥 실무 사고 — "VIP로 승급한 고객의 문의가 몇 시간째 대기 중이에요"
> **증상**: 고객 문의 티켓을 `PriorityQueue<Ticket>`(기준: 고객 등급 → 접수 시각)로 처리하는데, 대기 중에 VIP로 승급된 고객의 티켓이 일반 티켓들보다도 늦게 처리됐어요. 반대로 등급이 내려간 고객의 티켓이 앞쪽에 끼어들기도 했어요.
> **원인**: 등급 변경 이벤트가 큐 안에 있는 `Ticket` 객체의 `grade` 필드를 **직접 바꾸고** 있었어요. 힙은 넣고 뺄 때만 자리를 맞추니, 제자리에서 바뀐 티켓은 옛 등급의 위치에 그대로 있었어요. 게다가 그 티켓이 루트 근처에 있으면 그 아래 가지 전체의 순서가 함께 어긋났어요.
> **해결**: `Ticket`을 불변 레코드로 바꾸고, 등급이 바뀌면 새 티켓을 넣으면서 "티켓 ID → 최신 버전 번호" 맵을 갱신했어요. 꺼낼 때 버전이 낡은 티켓은 버렸어요(지연 삭제, 🔬). 큐 크기가 조금 늘었지만 순서는 정확해졌어요.
> **교훈**: 정렬 기준이 되는 필드는 컬렉션 안에 있는 동안 바뀌면 안 돼요. `HashSet`의 해시, `TreeMap`의 키, `PriorityQueue`의 우선순위 모두 같은 원칙이에요.

### 🎤 면접 포인트

> [!question]- Q. `PriorityQueue`는 어떻게 구현돼 있고, 각 연산의 시간 복잡도는?
> **답변 뼈대**: 배열 기반의 이진 최소 힙입니다. i번 칸의 부모는 (i−1)/2, 자식은 2i+1과 2i+2이고, 부모가 자식보다 작거나 같다는 규칙만 유지하므로 루트가 항상 최솟값이라 `peek`은 O(1)입니다. `offer`는 배열 끝에 넣고 부모보다 작은 동안 올리는 siftUp으로, `poll`은 루트를 꺼낸 뒤 마지막 원소를 루트로 옮겨 작은 자식과 비교하며 내리는 siftDown으로 처리해 둘 다 O(log n)입니다. `contains`·`remove(Object)`는 선형 탐색이라 O(n)이고, 컬렉션으로 생성하면 아래에서부터 heapify해 O(n)에 만듭니다. 반복 순서는 배열 순서라 정렬 순서가 아니고, 같은 우선순위끼리는 순서가 보장되지 않는 불안정 구조입니다.
> **꼬리 질문** → "n개 중 가장 큰 k개를 구하는 효율적인 방법은?" → 크기 k짜리 최소 힙을 유지하면서, 새 원소가 힙의 최솟값보다 크면 최솟값을 꺼내고 넣습니다. 시간은 O(n log k), 메모리는 O(k)라 전체 정렬(O(n log n))보다 빠르고 스트리밍 데이터에도 쓸 수 있습니다.

### 🔗 근거

- 실행 확인(JDK 25): `PQDemo.java`(①~⑦), `Heapify.java`(⑧), 퀴즈 1(`a 4` / `e bb`), 퀴즈 2(`4 3`)
- JDK 25 소스: `java.util.PriorityQueue`(`DEFAULT_INITIAL_CAPACITY = 11`, `grow`의 `oldCapacity < 64 ? oldCapacity + 2 : oldCapacity >> 1`, `siftUpComparable`·`siftDownComparable`의 `half = n >>> 1`, `heapify`, `poll`, `removeAt`, `Itr.forgetMeNot`, `PriorityQueue(Collection)`의 `SortedSet`·`PriorityQueue` 분기, `@since 1.5`, `PriorityQueue(Comparator)` `@since 1.8`, "The Iterator provided in method iterator() and the Spliterator … are not guaranteed to traverse the elements of the priority queue in any particular order. If you need ordered traversal, consider using Arrays.sort(pq.toArray())")
- J. W. J. Williams, "Algorithm 232: Heapsort"(1964, 이진 힙) · R. W. Floyd, "Algorithm 245: Treesort 3"(1964, O(n) 힙 만들기)
