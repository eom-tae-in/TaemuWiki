---
id: "10-11"
title: LinkedHashMap과 LRU 캐시
part: "[[10-00_컬렉션_프레임워크_지도]]"
level: 3
since: "1.4"
checked_jdk: 25
status: review
prereq: ["[[10-09_HashMap_동작_원리]]", "[[10-06_LinkedList와_ArrayList_vs_LinkedList의_진실]]"]
aliases: [LinkedHashMap, 링크드해시맵, 넣은 순서, insertion order, 접근 순서, access order, accessOrder, LRU, LRU 캐시, Least Recently Used, removeEldestEntry, afterNodeAccess, afterNodeInsertion, 캐시 제거 정책, eviction, LinkedHashSet, putFirst, putLast, newLinkedHashMap, Caffeine]
tags: [java/collections, level/3, interview]
---

# 10-11. LinkedHashMap과 LRU 캐시 — 해시맵에 순서 사슬을 달면

> [!abstract] 🧭 이 노트의 자리
> **앞에서** `HashMap`의 반복 순서는 칸 번호 순서라 "약속되지 않는다"는 걸 봤어요(10-09). 그리고 연결 리스트는 "위치를 다른 방법으로 O(1)에 찾을 수 있을 때" 빛난다고 했죠(10-06).
> **이 노트**는 그 둘을 합친 `LinkedHashMap`이에요. 해시 칸으로 O(1)에 찾고, 같은 엔트리들을 **이중 연결 사슬**로 이어 **넣은 순서**(또는 **접근 순서**)를 기억해요. 생성자 인자 하나와 메서드 하나(`removeEldestEntry`)를 재정의하면 **LRU 캐시**가 몇 줄로 완성돼요. 면접 단골인 "LRU 캐시를 구현해 보세요"의 자바식 정답이에요.
> **다음**은 순서를 "정렬"로 지키는 맵, `TreeMap`과 그 밑의 레드-블랙 트리예요: [[10-12_TreeMap과_레드-블랙_트리|10-12 TreeMap과 레드-블랙 트리]]
>
> **본편** 약 25분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3

## 1. 한 문장으로, 그리고 비유

> **`LinkedHashMap`은 `HashMap`의 엔트리들을 `before`·`after` 링크로 한 줄로 이어, 찾기는 해시로 O(1)에 하고 반복은 그 줄을 따라 넣은 순서(또는 최근 접근 순서)로 하는 맵이에요.**

> [!tip] 🏭 자바 공장 비유 — 사물함 + 입고 순서 줄
> `HashMap` 창고(10-09)는 이름표로 사물함 번호를 계산해 넣어서 찾기가 빨라요. 하지만 "들어온 순서대로 보여 주세요"라고 하면 대답을 못 해요. `LinkedHashMap` 창고는 물건마다 **앞뒤 물건을 가리키는 끈**을 하나 더 달아요. 사물함 배치는 그대로 두고, 끈만 따라가면 들어온 순서가 나와요. **접근 순서 모드**에서는 누가 물건을 꺼내 볼 때마다 그 물건의 끈을 풀어 **줄 맨 뒤**에 다시 묶어요. 그러면 줄 맨 앞에는 늘 "가장 오래 아무도 안 본 물건"이 남아요. 창고가 꽉 차면 그것부터 내보내면 돼요(LRU).
>
> **비유가 깨지는 지점**: 진짜 창고라면 "꺼내 보기"는 아무것도 바꾸지 않지만, 접근 순서 모드의 `get`은 끈을 다시 묶는 **구조 변경**이에요. 그래서 반복하는 도중에 `get`을 부르면 `ConcurrentModificationException`이 나고(10-04), 여러 스레드가 동시에 `get`만 해도 위험해요.

## 2. 그림으로 먼저

🎬 그림으로 먼저 봐요.

![[10-11_lru.svg]]

> [!note] 🎬 장면 해설
> ① `put`하면 엔트리가 해시 칸(찾기용)에 들어가고, 동시에 순서 사슬(반복용)의 맨 뒤에 이어져요. 엔트리 하나가 두 구조에 함께 속해요.
> ② 반복은 사슬을 따라가서 넣은 순서 A → B → C예요. `HashMap`이었다면 칸 번호 순서로 돌아서, 넣은 순서와 같다는 보장이 없어요. 그림의 칸 번호(B → A → C)는 설명용 가정이에요. 실제로 `"A"`·`"B"`·`"C"`는 해시값이 연달아 있어 우연히 칸 1·2·3에 들어가고, `HashMap`도 `[A, B, C]`로 나와요(①의 과일 예처럼 보통은 뒤섞여요).
> ③ 이미 있는 키를 다시 `put`하면 값만 바뀌고 순서는 그대로예요.
> ④ 접근 순서 모드(`new LinkedHashMap<>(16, 0.75f, true)`)에서 `get("A")`은 A를 사슬 맨 뒤로 옮기고 `modCount`를 올려요. 맨 앞이 "가장 오래 안 쓴 것"이 돼요.
> ⑤ `put("D")` 직후 `removeEldestEntry(맨 앞 = B)`가 `true`를 돌려주면(크기 > 3), B를 해시 칸과 사슬 양쪽에서 지워요.
> ⑥ 최대 3개 LRU에 A B C A D B E를 차례로 요청하면 실습 결과와 같은 상태 변화가 나와요.
> ⑦ 다섯 줄 요약이에요.

## 3. 구조 — 노드에 끈 두 개

JDK 25의 `LinkedHashMap`은 `HashMap`을 상속하고, 노드에 링크 두 개를 더해요.

```java
public class LinkedHashMap<K,V> extends HashMap<K,V> implements SequencedMap<K,V> {
    static class Entry<K,V> extends HashMap.Node<K,V> {
        Entry<K,V> before, after;               // 순서 사슬
    }
    transient LinkedHashMap.Entry<K,V> head;    // 가장 오래된 쪽
    transient LinkedHashMap.Entry<K,V> tail;    // 가장 최근 쪽
    final boolean accessOrder;                  // false: 넣은 순서, true: 접근 순서
}
```

`HashMap`의 `put`·`remove`는 그대로 쓰고, `get`·`getOrDefault`는 접근 순서 모드에서 접근을 기록하도록 재정의해요. 그리고 `HashMap`이 남겨 둔 **세 개의 갈고리 메서드**와 노드를 만드는 메서드(`newNode` 등)를 재정의해요.

| 갈고리 | 언제 불리나 | `LinkedHashMap`이 하는 일 |
|---|---|---|
| `afterNodeAccess(e)` | 기존 키를 `get`·`put` 등으로 건드렸을 때 | 접근 순서 모드면 `e`를 사슬 맨 뒤로, `modCount++` |
| `afterNodeInsertion(evict)` | 새 키를 넣은 직후 | `removeEldestEntry(head)`가 `true`면 `head`를 지움 |
| `afterNodeRemoval(e)` | 지운 직후 | 사슬에서도 `e`를 떼어냄 |

비용은 엔트리당 참조 2개, 실측으로 노드가 8바이트 커져요.

```text
HashMap.Node = 32B, LinkedHashMap.Entry = 40B (before·after 참조 2개 추가)
```

반복이 사슬을 따라가니, 칸 배열이 아무리 커도 **원소 수만큼만** 걸어요. 큰 용량에 원소가 몇 개 없는 `HashMap`의 반복이 칸 수만큼 걸리는 것과 달라요(10-09).

**핵심 정리** — `LinkedHashMap` = `HashMap` + `before`·`after` 사슬(엔트리 40B). `HashMap`의 갈고리 3개로 순서를 관리. 반복은 사슬 따라 O(n).

## 4. 두 가지 순서 — 넣은 순서와 접근 순서

실습 `Lhm.java`예요.

```text
① HashMap 순서 [체리, 가지, 사과, 바나나, 딸기] / LinkedHashMap 순서 [바나나, 사과, 체리, 가지, 딸기]
② 있는 키 다시 put → 순서 그대로 [바나나, 사과, 체리, 가지, 딸기], 값만 99
③ 접근 순서 모드: get(바나나)·get(체리) 후 → [사과, 가지, 딸기, 바나나, 체리]  (맨 뒤가 가장 최근)
```

- **넣은 순서**(기본): 처음 넣은 순간이 순서를 정해요. 다시 `put`해도 그대로예요. JSON 응답의 필드 순서 유지, "선택한 순서대로 보여 주기" 같은 곳에 써요.
- **접근 순서**(`accessOrder = true`): `get`, `getOrDefault`, 기존 키의 `put`·`putIfAbsent`, `compute`·`computeIfAbsent`·`computeIfPresent`·`merge`가 "접근"이에요(`replace`는 값이 실제로 바뀔 때만). JDK 문서는 "이 밖의 메서드는 접근을 만들지 않는다"고 못 박아 둬요. 접근한 엔트리를 맨 뒤로 옮겨요. **`containsKey`는 접근이 아니에요.** 그리고 반복(`keySet`·`entrySet`)으로 보는 것도 접근이 아니에요.

자바 21부터는 `SequencedMap`(10-18)이라 `putFirst`·`putLast`로 위치를 직접 정하고, `firstEntry`·`pollFirstEntry`·`reversed()`도 써요.

```text
⑥ 21: putFirst·putLast → {a=1, b=2, c=3}, firstEntry=a=1, pollLastEntry=c=3, reversed={b=2, a=1}
```

> [!warning] ⚠️ 함정: 접근 순서 모드에서는 `get`도 구조 변경이에요
> ```text
> ⑤ 접근 순서 모드에서 반복 중 get → ConcurrentModificationException (get도 구조 변경!)
> ```
> 접근 순서 맵을 `for (k : map.keySet()) map.get(k)`처럼 돌면 첫 `get`이 엔트리를 옮기며 `modCount`를 올려 다음 `next()`에서 CME예요. 키와 값을 함께 보려면 `entrySet()`을 도세요. 반복으로 보는 건 접근이 아니라 순서가 바뀌지 않아요.

**핵심 정리** — 기본은 넣은 순서(다시 `put`해도 유지). `(cap, lf, true)`면 접근 순서(`get`류가 맨 뒤로, `containsKey`는 제외). 접근 순서 모드의 `get`은 구조 변경.

## 5. LRU 캐시 몇 줄로 만들기

**LRU**(Least Recently Used)는 "가장 오래 안 쓴 것부터 내보내는" 캐시 정책이에요. 접근 순서 모드에서는 사슬 맨 앞이 바로 그 대상이니, 크기를 넘으면 맨 앞을 지우게만 하면 돼요.

```java
static final class LruCache<K, V> extends LinkedHashMap<K, V> {
    private final int max;
    LruCache(int max) { super(16, 0.75f, true); this.max = max; }      // 접근 순서
    @Override protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
        return size() > max;                                           // 넘치면 맨 앞(eldest)을 지워라
    }
}
```

```text
④ LRU(최대 3): A→[A] B→[A, B] C→[A, B, C] A→[B, C, A] D→[C, A, D] B→[A, D, B] E→[D, B, E]
```

`removeEldestEntry`는 새 키를 `put`한 **직후** 불리고, `eldest`(사슬 맨 앞)를 지울지 `true`/`false`로만 답해요. 직접 `remove`를 부를 필요가 없어요. JDK 문서의 예제도 거의 똑같은 한 줄(`return size() > MAX_ENTRIES;`)이에요.

> [!example]- 🔮 예측해 보기: 이 LRU에서 "있는지 확인"을 `containsKey`로 하면 어떻게 될까? (클릭해서 정답 확인)
> ```java
> if (!cache.containsKey(key)) cache.put(key, load(key));
> return cache.get(key);   // ← 이 get이 접근으로 처리돼요
> ```
> **정답**: 이 코드는 결과적으로는 맞게 동작해요. 마지막 `get`이 접근을 기록하니까요. 하지만 `if (cache.containsKey(key)) return cached;`처럼 `containsKey`로 확인하고 다른 경로(예: 별도의 값 저장소)에서 값을 꺼낸다면, 그 키는 **최근 사용으로 기록되지 않아** 자주 쓰여도 먼저 쫓겨나요.
> **해설**: 접근 순서를 바꾸는 건 `get`·`put` 계열뿐이에요. `containsKey`, `keySet().contains`, 반복은 순서를 바꾸지 않아요. LRU에서는 "확인 + 꺼내기"를 `get` 한 번(없으면 `null`)으로 하거나 `computeIfAbsent(key, this::load)`로 쓰는 게 깔끔해요.

**핵심 정리** — LRU = 접근 순서 모드 + `removeEldestEntry`에서 `size() > max`. 사용 기록은 `get`·`put`·`compute`류로만 남는다.

## 6. 언제 쓰고, 언제 다른 걸 쓸까

| 필요 | 선택 |
|---|---|
| 맵이지만 넣은 순서대로 보여 주기(설정, JSON 필드, 폼 입력 순서) | `LinkedHashMap` |
| 집합이지만 넣은 순서 유지(중복 제거하며 순서 보존) | `LinkedHashSet`(내부가 `LinkedHashMap`, 10-13) |
| 단일 스레드의 작은 LRU 캐시(파서 내부, 테스트, 스크립트) | `LinkedHashMap` + `removeEldestEntry` |
| 서버에서 여러 스레드가 쓰는 캐시, 만료 시간·통계·적중률 최적화 | **Caffeine** 같은 캐시 라이브러리 |
| 키 정렬 순서 | `TreeMap`(10-12) |

> [!warning] ⚠️ 함정: `LinkedHashMap` LRU를 그대로 여러 스레드에서
> 접근 순서 모드에서는 `get`조차 사슬을 고쳐요. 여러 스레드가 동시에 `get`만 해도 사슬이 끊기거나 꼬일 수 있어요. `Collections.synchronizedMap(new LruCache<>(n))`으로 감싸면 안전하지만 모든 접근이 잠금 하나로 줄을 서서 느려져요. 서버 캐시는 동시성과 제거 정책(Window TinyLFU)이 설계된 Caffeine을 쓰세요(14장).

**핵심 정리** — 순서 있는 맵·집합이 필요하면 `LinkedHashMap`·`LinkedHashSet`. 작은 단일 스레드 LRU는 직접, 서버 캐시는 Caffeine.

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `LinkedHashMap` = `HashMap` + `before`·`after` 이중 연결 사슬(`head`·`tail`). 엔트리 40B
> 2. 찾기는 해시 칸 O(1), 반복은 사슬 따라 원소 수만큼 O(n)
> 3. 기본은 넣은 순서(다시 `put`해도 유지), `new LinkedHashMap<>(cap, lf, true)`면 접근 순서
> 4. 접근 = `get`·`getOrDefault`·기존 키 `put`·`compute`류·`merge`. `containsKey`·반복은 접근 아님
> 5. 접근 순서 모드의 `get`은 구조 변경(`modCount++`) → 반복 중 `get` 금지, 스레드 공유 금지
> 6. LRU = 접근 순서 + `removeEldestEntry(eldest) { return size() > max; }`
> 7. 21+: `putFirst`·`putLast`·`firstEntry`·`pollFirstEntry`·`reversed()`. 서버 캐시는 Caffeine

## 8. ✅ 스스로 설명해 보기

- [ ] `LinkedHashMap`이 `HashMap`에 무엇을 더해 순서를 기억하는지 말할 수 있다
- [ ] 넣은 순서 모드와 접근 순서 모드의 차이를 예로 들 수 있다
- [ ] `removeEldestEntry`가 언제 불리고 무엇을 결정하는지 말할 수 있다
- [ ] LRU 캐시를 `LinkedHashMap`으로 5줄 안에 만들 수 있다
- [ ] 접근 순서 모드의 `LinkedHashMap`을 여러 스레드가 쓰면 안 되는 이유를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 출력은? (클릭해서 정답 확인)
> ```java
> Map<String, Integer> m = new LinkedHashMap<>(16, 0.75f, true);
> m.put("a", 1); m.put("b", 2); m.put("c", 3);
> m.get("a");
> m.put("b", 20);
> m.containsKey("c");
> System.out.println(m.keySet());
> ```
> **정답**: `[c, a, b]`
> **해설**: 처음 순서는 a, b, c. `get("a")`로 a가 맨 뒤 → b, c, a. 기존 키 `put("b", 20)`도 접근이라 b가 맨 뒤 → c, a, b. `containsKey("c")`는 접근이 아니라서 그대로예요. 넣은 순서 모드(`new LinkedHashMap<>()`)였다면 `[a, b, c]` 그대로였을 거예요.

> [!example]- 🧩 퀴즈 2: 최대 2개 LRU 캐시(`LruCache<>(2)`)에 다음 순서로 썼어요. 마지막에 남은 키는? (클릭해서 정답 확인)
> ```java
> cache.put("x", 1);
> cache.put("y", 2);
> cache.get("x");
> cache.put("z", 3);
> cache.put("y", 22);
> ```
> **정답**: `[z, y]`
> **해설**: x, y → `get(x)`로 y, x → `put(z)`로 y, x, z가 되는 순간 크기 3 > 2라 맨 앞 y를 제거 → x, z. 마지막 `put("y", 22)`는 y가 **이미 쫓겨났으니 새 키**예요. x, z, y가 되고 다시 크기 초과로 맨 앞 x를 제거 → z, y. "최근에 넣었던 y"가 사라졌다가 새로 들어온 거라 값도 22예요.

> [!success] ➡️ 다음 노트
> [[10-12_TreeMap과_레드-블랙_트리|10-12 TreeMap과 레드-블랙 트리]] — 순서를 "넣은 때"가 아니라 "키의 크기"로 지키고 싶다면? 항상 정렬된 상태를 O(log n)에 유지하는 `TreeMap`과 그 밑의 레드-블랙 트리를 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`putMode`와 21의 위치 지정, 트리화된 칸과 사슬, `removeEldestEntry`의 규칙, LRU 말고 다른 제거 정책) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/10-11/` (`Lhm.java`, `EntrySize.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/10-11
> javac -d out Lhm.java && java -cp out Lhm        # ①~⑥
> # 엔트리 크기: 10-02의 SizeAgent를 먼저 만들어 두고
> javac -cp ../10-02/agent/out -d out EntrySize.java
> java -javaagent:../10-02/agent/size-agent.jar -cp out:../10-02/agent/out EntrySize
> ```
> **변형 과제**
> 1. `LruCache`에 "적중 수·실패 수"를 세는 필드를 더하고, 요청 순서 A B C A D B E A의 적중률을 계산해 보세요.
> 2. `removeEldestEntry`에서 `eldest`의 값이 특정 조건(예: "고정됨")이면 `false`를 돌려주게 바꿔 보세요. 그 경우 맵 크기는 어떻게 되나요?
> 3. 접근 순서 맵에서 `entrySet()`으로 돌며 `entry.getValue()`를 읽으면 CME가 나나요? `map.get`과 무엇이 다를까요?

### 🔬 내부 동작

#### `putMode`와 21의 위치 지정

JDK 21에서 `putFirst`·`putLast`가 생기며 `LinkedHashMap`에 `putMode` 필드가 생겼어요. `putFirst(k, v)`는 `putMode = PUT_FIRST`로 바꾼 뒤 평범한 `put`을 부르고, `finally`에서 되돌려요. 그러면 `put` 안에서 불리는 `afterNodeAccess`(기존 키)나 새 노드 연결이 "맨 앞으로" 동작해요. 그래서 **넣은 순서 모드에서도** `putLast("A", 99)`는 A를 맨 뒤로 옮겨요(③의 함정 해결법). 갈고리를 이용해 기존 `put` 경로를 그대로 재사용하는, 상속 구조를 잘 활용한 설계예요.

#### 트리화된 칸과 사슬

충돌이 심한 칸은 `HashMap`에서 레드-블랙 트리로 바뀌어요(10-09). `LinkedHashMap`에서는 트리 노드(`HashMap.TreeNode`)가 `LinkedHashMap.Entry`를 상속하도록 계층이 짜여 있어서, 트리가 되어도 `before`·`after` 사슬은 그대로 유지돼요. 그래서 트리화 여부와 상관없이 반복 순서가 지켜져요. `TreeNode`가 일반 `HashMap`에서도 쓰이지만 `LinkedHashMap.Entry`를 상속하는 이유가 바로 이거예요(그래서 일반 `HashMap`의 트리 노드는 쓰지 않는 `before`·`after` 필드를 달고 있어요).

#### `removeEldestEntry`의 규칙

- 새 키를 넣었을 때만 불려요(`put`, `putAll`, `putIfAbsent`, `computeIfAbsent` 등으로 **새 엔트리**가 생긴 직후). 기존 키의 값을 바꿀 땐 불리지 않아요.
- 메서드 안에서 직접 맵을 고쳐도 되지만, 그랬다면 **반드시 `false`** 를 돌려줘야 해요. `true`를 돌려주면 맵이 `eldest`를 또 지우려 해서 결과가 정의되지 않아요(JDK 문서).
- 맵이 비어 있다가 첫 원소를 넣으면 `eldest`가 방금 넣은 그 엔트리예요. `size() > 0`처럼 잘못 쓰면 넣자마자 지워져요.

#### LRU 말고 다른 제거 정책

LRU는 "최근에 쓴 건 또 쓴다"는 가정이에요. 한 번 훑고 지나가는 대량 조회(배치, 크롤링)가 끼어들면 자주 쓰는 항목까지 밀어내는 약점이 있어요. 그래서 실무 캐시는 사용 **빈도**까지 보는 정책을 써요. Caffeine의 **Window TinyLFU**는 작은 LRU 창과 빈도 추정(Count-Min Sketch)으로 "새로 들어온 항목이 쫓아낼 항목보다 자주 쓰일 것 같을 때만" 받아들여서 적중률이 높아요. `LinkedHashMap`으로는 LRU와 FIFO(넣은 순서 모드 + `removeEldestEntry`)까지만 쉽게 만들 수 있어요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.4 | `LinkedHashMap`·`LinkedHashSet`, 접근 순서 모드, `removeEldestEntry` | `@since 1.4` |
| 8 | `HashMap` 재작성(트리화)에 맞춰 갈고리 구조 정리, `TreeNode`가 `LinkedHashMap.Entry` 상속 | JEP 180 |
| 19 | `LinkedHashMap.newLinkedHashMap(예상 개수)` | `@since 19` |
| 21 | `SequencedMap` 구현: `putFirst`·`putLast`·`firstEntry`·`pollFirstEntry`·`reversed`·`sequencedKeySet` 등 | JEP 431 |

### 🔁 다른 언어로 치면

- **Python**: `dict`가 3.7부터 넣은 순서를 언어 차원에서 보장해요(기본이 `LinkedHashMap`인 셈). LRU는 `functools.lru_cache` 데코레이터가 있고, `collections.OrderedDict`의 `move_to_end`·`popitem(last=False)`로 직접 만들 수도 있어요.
- **JavaScript**: `Map`이 넣은 순서를 지켜요. LRU는 `get`할 때 `delete` 후 다시 `set`해서 맨 뒤로 보내는 식으로 만들어요.
- **C++**: 표준에 순서 있는 해시맵이 없어서 `std::list` + `std::unordered_map<K, list::iterator>`로 LRU를 직접 짜는 게 면접 단골이에요. `LinkedHashMap`이 바로 그 조합을 한 클래스로 만든 거예요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`LinkedHashMap`은 연결 리스트라 조회가 O(n)이다"
> **사실**: 조회는 `HashMap`과 똑같이 해시 칸으로 O(1)이에요. 연결 사슬은 **순서 기억**과 반복에만 쓰여요. 엔트리를 해시로 찾은 뒤 사슬에서 떼고 붙이는 것도 O(1)이에요(이중 연결이라 앞뒤를 알아요).

> [!bug] 🙅 흔한 오해: "`LinkedHashMap`은 `put`할 때마다 순서가 갱신된다"
> **사실**: 기본(넣은 순서) 모드에서는 **처음 넣은 때**만 순서를 정해요. 다시 `put`해도 그대로예요. 갱신되게 하려면 접근 순서 모드이거나, 21의 `putLast`, 또는 `remove` 후 `put`이에요.

> [!bug] 🙅 흔한 오해: "LRU 캐시는 `LinkedHashMap`이면 충분하다"
> **사실**: 단일 스레드의 작은 캐시라면 충분해요. 하지만 여러 스레드, 만료 시간, 크기 대신 무게 기준, 통계, 비동기 로딩이 필요한 서버 캐시는 Caffeine 같은 전용 라이브러리가 훨씬 안전하고 적중률도 높아요.

### 🏭 20년차 실무 노트

- **"순서대로 보여 줘야 하는 맵"은 처음부터 `LinkedHashMap`.** 화면 필터 목록, 엑셀 열 매핑, 설정 파일의 키 순서처럼 사람이 보는 순서가 있는 맵을 `HashMap`으로 만들면, 원소가 늘거나 JDK가 바뀌는 날 순서가 뒤섞여요. `Collectors.toMap`의 기본도 `HashMap`이라, 순서가 필요하면 `toMap(k, v, (a, b) -> a, LinkedHashMap::new)`로 지정하세요(11장).
- **직접 만든 LRU에는 크기만이 아니라 "값의 크기"도 고려하세요.** 이미지·문서처럼 값 크기가 제각각이면 개수 기준 LRU는 메모리를 예측할 수 없어요. 무게(바이트) 기준 제거가 필요하면 Caffeine의 `maximumWeight`를 쓰세요.
- **접근 순서 맵은 디버거·로깅도 조심.** 디버거의 "값 보기"나 로그에서 `map.get`을 부르면 순서가 바뀌어 버그 재현이 달라질 수 있어요. 로그는 `toString()`(반복이라 접근 아님)으로 찍으세요.

> [!danger] 🔥 실무 사고 — "캐시를 붙였더니 가끔 `NullPointerException`과 무한 대기가 나요"
> **증상**: 상품 이미지 URL을 변환하는 서비스에 `LinkedHashMap` 기반 LRU(`removeEldestEntry`, 최대 1만 개)를 붙였어요. 부하 테스트에서 처리량은 좋아졌는데, 몇 시간에 한 번씩 엉뚱한 `NullPointerException`이 나고, 드물게 요청 스레드 하나가 CPU를 100% 쓰며 멈추지 않았어요.
> **원인**: 캐시가 여러 요청 스레드에 공유됐는데 동기화가 없었어요. 접근 순서 모드라 `get`마다 사슬을 고치는데, 두 스레드가 동시에 엔트리를 옮기며 `before`·`after` 링크가 끊기거나 고리가 됐어요. 끊긴 링크는 NPE로, 고리는 반복(로그 출력의 `toString`)이 끝나지 않는 현상으로 나타났어요.
> **해결**: 캐시를 Caffeine(`maximumSize(10_000)`)으로 교체했어요. 급하게는 `Collections.synchronizedMap`으로 감싸 증상을 없앴지만, 모든 `get`이 잠금 하나에 줄을 서서 처리량이 크게 떨어졌기 때문이에요.
> **교훈**: 접근 순서 `LinkedHashMap`은 읽기조차 쓰기예요. 공유 캐시는 동시성이 설계된 라이브러리를 쓰세요.

### 🎤 면접 포인트

> [!question]- Q. LRU 캐시를 구현해 보세요. 자바 표준 라이브러리로는 어떻게 하나요?
> **답변 뼈대**: LRU는 가장 오래 사용하지 않은 항목부터 제거하는 정책이라, 키로 O(1)에 찾는 해시 테이블과 사용 순서를 O(1)에 갱신하는 이중 연결 리스트가 필요합니다. 자바에서는 `LinkedHashMap`이 이 조합을 제공합니다. 생성자의 세 번째 인자 `accessOrder`를 `true`로 주면 `get`이나 `put`으로 접근한 엔트리가 연결 리스트의 맨 뒤로 이동해 맨 앞이 가장 오래 안 쓴 항목이 되고, `removeEldestEntry`를 재정의해 `size() > max`일 때 `true`를 돌려주면 새 항목을 넣은 직후 맨 앞 항목이 자동으로 제거됩니다. 단, 접근 순서 모드에서는 `get`도 구조를 바꾸므로 스레드 안전하지 않고, 실무의 공유 캐시는 Caffeine 같은 라이브러리를 씁니다.
> **꼬리 질문** → "직접 구현한다면?" → `HashMap<K, Node>`와 직접 만든 이중 연결 리스트로, `get`은 해시로 노드를 찾아 리스트에서 떼어 맨 뒤에 붙이고, `put`은 새 노드를 맨 뒤에 붙인 뒤 크기를 넘으면 맨 앞 노드를 리스트와 해시 양쪽에서 지웁니다. 모든 연산이 O(1)입니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4.1): `Lhm.java`(①~⑥), `EntrySize.java`(32B → 40B, 10-02의 `SizeAgent`), 퀴즈 1(`[c, a, b]`), 퀴즈 2(`[z, y]`)
- JDK 25 소스: `java.util.LinkedHashMap`(`Entry`, `head`·`tail`, `accessOrder`, `afterNodeAccess`·`afterNodeInsertion`·`afterNodeRemoval`, `putMode`·`putFirst`·`putLast`, `removeEldestEntry` 문서와 예제), `HashMap.TreeNode extends LinkedHashMap.Entry`
- JEP 431 · Caffeine 문서(Window TinyLFU) · Einziger·Friedman·Manes, "TinyLFU: A Highly Efficient Cache Admission Policy"(2017)
