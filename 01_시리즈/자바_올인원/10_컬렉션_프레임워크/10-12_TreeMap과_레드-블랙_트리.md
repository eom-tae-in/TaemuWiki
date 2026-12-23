---
id: "10-12"
title: TreeMap과 레드-블랙 트리
part: "[[10-00_컬렉션_프레임워크_지도]]"
level: 4
since: "1.2"
checked_jdk: 25
status: review
prereq: ["[[10-07_Comparable과_Comparator]]", "[[10-09_HashMap_동작_원리]]", "[[01-10_자료구조와_시간복잡도_첫걸음]]"]
aliases: [TreeMap, 트리맵, 레드-블랙 트리, red-black tree, RB 트리, 균형 이진 탐색 트리, balanced BST, 회전, rotation, fixAfterInsertion, NavigableMap, SortedMap, floorKey, ceilingKey, lowerKey, higherKey, subMap, headMap, tailMap, descendingMap, pollFirstEntry, 범위 검색, buildFromSorted, ConcurrentSkipListMap]
tags: [java/collections, level/4, interview, lowlevel]
---

# 10-12. TreeMap과 레드-블랙 트리 — 늘 정렬된 채로 O(log n)

> [!abstract] 🧭 이 노트의 자리
> **앞에서** `HashMap`은 순서가 없고(10-09), `LinkedHashMap`은 넣은 순서만 기억한다는 걸 봤어요(10-11). 그리고 비교자가 "같음"까지 결정한다는 것도 익혔죠(10-07).
> **이 노트**는 키를 **정렬된 순서**로 유지하는 `TreeMap`이에요. 밑에는 **레드-블랙 트리**라는 균형 이진 탐색 트리가 있어서, 1부터 순서대로 백만 개를 넣어도 높이가 37에 머물고 모든 연산이 O(log n)이에요. 노드에 칠한 빨강·검정 두 색과 회전만으로 어떻게 균형을 지키는지 그림과 실제 `TreeMap` 내부 구조로 확인하고, `HashMap`으로는 할 수 없는 **"가장 가까운 키"·"범위" 검색**(`NavigableMap`)을 실무 예제로 익혀요.
> **다음**은 이 맵들을 그대로 빌려 쓰는 집합들이에요: [[10-13_Set_구현체|10-13 Set 구현체]]
>
> **본편** 약 35분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🔥 Lv4 · 🔬 로우레벨

## 1. 한 문장으로, 그리고 비유

> **`TreeMap`은 키를 비교 기준(`compareTo`·`Comparator`)으로 정렬해 레드-블랙 트리에 담는 맵이에요. 넣을 때마다 색과 회전으로 균형을 맞춰서, 찾기·넣기·지우기와 "22 이하에서 가장 큰 키" 같은 근접 검색이 모두 O(log n)이에요.**

> [!tip] 🏭 자바 공장 비유 — 늘 가나다순인 서가와 정리 담당
> `HashMap`이 이름표로 사물함 번호를 계산하는 창고라면, `TreeMap`은 **가나다순 서가**예요. 책을 꽂을 때마다 가운데부터 펼쳐 "앞이냐 뒤냐"를 물으며 자리를 찾아요(이진 탐색). 그래서 "ㅂ 이후 첫 책", "ㄷ~ㅅ 사이의 책" 같은 질문에 바로 답해요. 문제는 책이 한쪽으로만 쌓이면(가나다순으로 계속 들어오면) 서가가 한쪽으로 길게 기울어진다는 거예요. 그래서 이 서가에는 **정리 담당**이 있어서, 책을 꽂을 때마다 몇 가지 규칙(빨강·검정 표시)을 확인하고 어긋나면 칸 몇 개를 **돌려서**(회전) 다시 고르게 만들어요.
>
> **비유가 깨지는 지점**: 진짜 서가 정리는 시간이 많이 들지만, 레드-블랙 트리의 회전은 링크 몇 개만 바꾸는 O(1) 작업이고, 한 번 넣을 때 회전은 최대 두 번이에요. 정리 비용이 넣기 비용(O(log n))을 넘지 않아요.

## 2. 그림으로 먼저 — 10, 20, 30, 15, 25, 5, 1을 차례로 넣으면

🎬 그림으로 먼저 봐요.

![[10-12_rbtree.svg]]

> [!note] 🎬 장면 해설
> ① 뿌리는 검정, 새 노드는 언제나 빨강으로 넣어요. 빨강으로 넣으면 "경로마다 검정 수가 같다"는 규칙은 안 깨지고, 깨질 수 있는 건 "빨강 아래 빨강 금지" 하나뿐이에요.
> ② 30을 넣으면 빨강(20) 아래 빨강(30)이 생겨요. 부모 20의 형제(삼촌) 자리는 비어 있고, 빈 자리는 검정으로 쳐요.
> ③ 삼촌이 검정이면 **회전 + 색 바꾸기**: 할아버지 10을 중심으로 왼쪽 회전하고 색을 바꿔, 20이 검정 뿌리가 되고 10·30이 빨강 자식이 돼요.
> ④ 15를 넣으면 부모 10과 삼촌 30이 둘 다 빨강 → 회전 없이 **색만** 바꿔요(10·30 검정, 20 빨강 → 뿌리라 다시 검정).
> ⑤ 25와 5는 부모가 검정이라 그대로, 1을 넣을 땐 다시 색 바꾸기가 일어나 10이 빨강이 돼요. 실습 `TreeDump`가 출력한 `TreeMap` 내부 구조와 같아요.
> ⑥ 1~7을 순서대로 넣으면 단순 이진 탐색 트리는 한 줄(높이 7)이 되지만, `TreeMap`은 높이 4예요. 백만 개면 37 대 백만이에요.
> ⑦ `floorKey(22)`·`ceilingKey(22)`는 뿌리에서 높이만큼만 내려가며 후보를 기억해요.
> ⑧ 레드-블랙 트리의 다섯 규칙이에요.

실습 `TreeDump.java`는 리플렉션으로 `TreeMap`의 `root`부터 노드의 키·색·왼쪽·오른쪽을 따라가 그려요(`B` 검정, `R` 빨강, `·` 빈 자리).

```text
put 10 → 10B
put 20 → 10B[·, 20R]
put 30 → 20B[10R, 30R]
put 15 → 20B[10B[·, 15R], 30B]
put 25 → 20B[10B[·, 15R], 30B[25R, ·]]
put  5 → 20B[10B[5R, 15R], 30B[25R, ·]]
put  1 → 20B[10R[5B[1R, ·], 15B], 30B[25R, ·]]
```

## 3. 구조 — 정렬된 이진 탐색 트리

JDK 25의 `TreeMap` 노드예요.

```java
static final class Entry<K,V> implements Map.Entry<K,V> {
    K key;
    V value;
    Entry<K,V> left;
    Entry<K,V> right;
    Entry<K,V> parent;
    boolean color = BLACK;       // RED = false, BLACK = true
}
```

- **이진 탐색 트리**: 어떤 노드든 왼쪽 서브트리의 키는 모두 작고, 오른쪽은 모두 커요. `get(k)`는 뿌리에서 `compare(k, node.key)`의 부호를 보고 왼쪽·오른쪽으로 내려가요. 비교 횟수 = 높이예요.
- **비교로만 판단**: 해시를 쓰지 않아요. 키가 `Comparable`이거나 생성자에 `Comparator`를 줘야 하고, `compare`가 0이면 같은 키예요(10-07). `equals`는 부르지 않아요.
- **노드 하나 40바이트**(키·값·링크 3개·색, 10-02). `HashMap`(노드 32B + 칸 배열)과 비슷해요.
- **`parent` 링크**: 회전과 "다음 키로 이동"(반복자, `higherKey`)에 써요. 반복은 중위 순회라 **키 오름차순**이에요.

**핵심 정리** — `TreeMap` = 비교로 정렬된 이진 탐색 트리(노드 40B, 부모 링크 포함). 같음은 `compare == 0`, 반복은 키 오름차순.

## 4. 레드-블랙 트리 — 다섯 규칙과 두 가지 고치기

단순 이진 탐색 트리는 정렬된 순서로 넣으면 한 줄이 돼서(⑥) 모든 연산이 O(n)이에요. 레드-블랙 트리는 노드마다 빨강·검정을 칠하고 다섯 규칙을 지켜 높이를 제한해요.

| # | 규칙 |
|---|---|
| 1 | 모든 노드는 빨강 아니면 검정 |
| 2 | 뿌리는 검정 |
| 3 | 빈 자리(`null`)는 검정으로 친다 |
| 4 | 빨강 노드의 자식은 모두 검정 (빨강-빨강 금지) |
| 5 | 어느 노드에서 아래 빈 자리까지 가는 모든 경로의 검정 노드 수가 같다 |

규칙 4·5를 합치면 "가장 긴 경로(검정·빨강 번갈아)는 가장 짧은 경로(검정만)의 2배를 넘지 못해요". 그래서 높이 ≤ 2·log₂(n+1)이에요. 실측해 보면 이래요.

```text
n=1,000: 순서대로 넣은 트리 높이 17, 무작위로 넣은 트리 높이 12 (log2 n ≈ 10.0, 상한 2·log2(n+1) ≈ 19.9)
n=1,000,000: 순서대로 넣은 트리 높이 37, 무작위로 넣은 트리 높이 24 (log2 n ≈ 19.9, 상한 2·log2(n+1) ≈ 39.9)
```

최악의 입력인 "순서대로 넣기"도 상한(40) 안에 있어요. 백만 개에서 찾기는 비교 최대 37번이에요.

**넣을 때 고치기**(`fixAfterInsertion`)는 새 노드를 빨강으로 넣은 뒤 "부모도 빨강"인 동안 반복해요. 부모의 형제(**삼촌**)의 색에 따라 두 갈래예요.

| 삼촌 | 하는 일 | 효과 |
|---|---|---|
| **빨강** | 부모·삼촌을 검정으로, 할아버지를 빨강으로 (색만 바꾸기) | 문제를 할아버지로 올려 보내고 다시 검사(④⑤) |
| **검정**(없음 포함) | 필요하면 부모에서 한 번 회전해 일직선으로 만든 뒤, 할아버지에서 반대로 회전 + 색 바꾸기 | 그 자리에서 끝(③) |

색 바꾸기는 위로 올라가며 여러 번 일어날 수 있지만 회전은 **최대 두 번**이에요. 회전은 링크 세 개를 바꾸는 O(1) 작업이고, 이진 탐색 트리의 좌우 순서를 그대로 지켜요. 지우기(`fixAfterDeletion`)는 경우가 더 많지만 같은 원리로 O(log n)이에요.

> [!example]- 🔮 예측해 보기: 이미 정렬된 `TreeMap` 백만 개로 새 `TreeMap`을 만들 때, 하나씩 `put`하는 것과 `new TreeMap<>(sortedMap)` 중 무엇이 빠를까? 만들어진 트리의 높이는? (클릭해서 정답 확인)
> **정답**: 생성자가 약 6배 빨라요. 높이도 20 대 37로 더 낮아요.
> ```text
> 100만 개: 하나씩 put 115 ms · new TreeMap<>(sortedMap) 20 ms, 만들어진 트리 높이 20 (하나씩 넣으면 37)
> ```
> **해설**: `SortedMap`을 받는 생성자(와 빈 `TreeMap`에의 `putAll`)는 원소가 이미 정렬돼 있다는 걸 알고, `buildFromSorted`로 비교 없이 **거의 완벽한 균형 트리**를 한 번에 조립해요(O(n)). 맨 아래 층만 빨강으로 칠하면 규칙이 지켜져요. 하나씩 넣으면 매번 내려가고(O(log n)) 고치기를 해서 O(n log n)이고, 순서대로 넣는 최악의 모양이라 높이도 37이에요.

**핵심 정리** — 다섯 규칙 → 높이 ≤ 2·log₂(n+1). 새 노드는 빨강, 삼촌이 빨강이면 색 바꾸기(위로 전파), 검정이면 회전(최대 2번) + 색 바꾸기. 정렬된 입력도 O(log n).

## 5. `NavigableMap` — `HashMap`이 못 하는 일

`TreeMap`을 쓰는 진짜 이유는 정렬 덕분에 생기는 질문들이에요. `TreeMap`은 `NavigableMap`(자바 6)을 구현해요. 실습 `Navi.java`예요.

```text
① floorEntry 요금표: 0분→1000원 29분→1000원 30분→2000원 95분→3500원 500분→6000원
② 20 기준: lower=10 floor=20 ceiling=20 higher=30 / 22 기준: floor=20 ceiling=30 / 5 기준: floor=null
③ 오전 뷰 {09:00=회의, 10:30=리뷰, 11:00=면접} / 뷰에 14:00 넣기 → IllegalArgumentException: key out of range
④ 순위 {990=지영, 910=서연, 870=민수, 760=도윤}, 900점 이상 2명, 1등 990=지영
⑤ pollFirstEntry 반복 → ABC
```

| 메서드 | 뜻 | 예 |
|---|---|---|
| `floorKey(k)`·`floorEntry` | k **이하** 중 가장 큰 키 | 구간 요금표(①), 버전별 설정, 시간대별 정책 |
| `ceilingKey(k)` | k **이상** 중 가장 작은 키 | 다음 예약 가능 시각 |
| `lowerKey(k)`·`higherKey(k)` | k **미만**·**초과** (같은 키 제외) | 이전·다음 항목 |
| `headMap(k)`·`tailMap(k)`·`subMap(a, b)` | 범위 **뷰**(원본과 연결) | 오전 일정(③), 점수 구간 |
| `firstEntry`·`lastEntry`·`pollFirstEntry` | 최솟값·최댓값·꺼내기 | 작은 것부터 처리(⑤) |
| `descendingMap()`·`descendingKeySet()` | 역순 뷰 | 순위표 |

- 범위 뷰는 10-01의 뷰처럼 **원본과 연결**돼 있어요. 원본에 넣은 11:00 면접이 오전 뷰에 보이고, 뷰에 범위 밖 키(14:00)를 넣으면 `IllegalArgumentException: key out of range`예요.
- ④처럼 `Comparator.reverseOrder()`로 만들면 내림차순 맵이 되고, `headMap(900, true)`은 "비교자 기준으로 900 앞쪽", 즉 900점 **이상**이에요. 방향이 헷갈리면 `descendingMap()`을 쓰는 게 읽기 쉬워요.

> [!warning] ⚠️ 함정: 자연 순서 `TreeMap`에는 `null` 키를 넣을 수 없어요
> ```text
> ⑥ 자연 순서 TreeMap.put(null) → NullPointerException (compareTo를 부를 수 없어서)
>    nullsFirst 비교자면 → {null=0, a=1}
> ```
> `HashMap`은 `null` 키를 하나 허용하지만, `TreeMap`은 키를 비교해야 해서 `null.compareTo(…)`가 불가능해요. 꼭 필요하면 `Comparator.nullsFirst(…)`를 주세요. `get(null)`도 마찬가지로 예외예요.

**핵심 정리** — `floor`·`ceiling`·`lower`·`higher`로 가까운 키, `headMap`·`tailMap`·`subMap`으로 범위 뷰(원본 연결, 범위 밖 put 금지). 자연 순서면 `null` 키 불가.

## 6. 언제 `TreeMap`을 쓸까

| 필요 | 선택 | 이유 |
|---|---|---|
| 키로 찾기만 | `HashMap` | O(1), `TreeMap`은 O(log n) + 비교 비용 |
| 키 순서로 반복·출력 | `TreeMap` | 늘 정렬, 출력 때 정렬할 필요 없음 |
| 가까운 키·범위 검색 | `TreeMap` | `HashMap`은 불가능 |
| 한 번 만들고 범위 검색만 | 정렬된 배열 + `Arrays.binarySearch` | 메모리 적고 캐시 친화적 |
| 최솟값만 계속 꺼내기 | `PriorityQueue`(10-15) | 더 가볍고 빠름 |
| 여러 스레드 + 정렬 | `ConcurrentSkipListMap`(14-11) | `TreeMap`은 스레드 안전하지 않음 |

**핵심 정리** — 순서·근접·범위가 필요할 때 `TreeMap`. 찾기만이면 `HashMap`, 최솟값만이면 `PriorityQueue`, 읽기 전용이면 정렬 배열도 후보.

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `TreeMap` = 비교로 정렬된 레드-블랙 트리. 노드(키·값·left·right·parent·color) 40B
> 2. 같음은 `compare == 0`(`equals` 안 씀), 반복은 키 오름차순, 자연 순서면 `null` 키 불가
> 3. 다섯 규칙(뿌리 검정, 빨강-빨강 금지, 경로마다 검정 수 같음 …) → 높이 ≤ 2·log₂(n+1)
> 4. 넣기: 새 노드 빨강 → 삼촌 빨강이면 색 바꾸기(위로 전파), 검정이면 회전(최대 2번) + 색 바꾸기
> 5. 실측: 순서대로 백만 개도 높이 37(단순 BST면 백만). 모든 연산 O(log n)
> 6. `NavigableMap`: `floor`·`ceiling`·`lower`·`higher`, `headMap`·`tailMap`·`subMap`(뷰), `pollFirstEntry`, `descendingMap`
> 7. 정렬된 맵으로 만들기(`new TreeMap<>(sortedMap)`)는 O(n). 동시성은 `ConcurrentSkipListMap`

## 8. ✅ 스스로 설명해 보기

- [ ] 단순 이진 탐색 트리가 정렬된 입력에서 왜 느려지는지, 레드-블랙 트리가 그걸 어떻게 막는지 말할 수 있다
- [ ] 레드-블랙 규칙 4·5에서 높이 상한이 나오는 이유를 설명할 수 있다
- [ ] 삽입 후 "삼촌이 빨강"과 "삼촌이 검정"일 때 각각 무엇을 하는지 말할 수 있다
- [ ] `floorKey`·`ceilingKey`·`lowerKey`·`higherKey`의 차이를 예로 들 수 있다
- [ ] `HashMap` 대신 `TreeMap`을 써야 하는 상황을 두 가지 이상 말할 수 있다

> [!example]- 🧩 퀴즈 1: 출력은? (클릭해서 정답 확인)
> ```java
> TreeMap<Integer, String> grade = new TreeMap<>(Map.of(0, "F", 60, "D", 70, "C", 80, "B", 90, "A"));
> System.out.println(grade.floorEntry(59).getValue() + grade.floorEntry(60).getValue()
>         + grade.floorEntry(85).getValue() + grade.floorEntry(100).getValue()
>         + " " + grade.headMap(70).keySet() + " " + grade.tailMap(80, false).keySet());
> ```
> **정답**: `FDBA [0, 60] [90]`
> **해설**: `floorEntry(k)`는 k 이하 중 가장 큰 키: 59→0(F), 60→60(D), 85→80(B), 100→90(A). `headMap(70)`은 70 **미만**(기본 exclusive) → [0, 60]. `tailMap(80, false)`는 80 **초과** → [90]. `headMap(k)`는 미포함, `tailMap(k)`는 포함이 기본이라 헷갈리면 불리언 인자를 명시하세요.

> [!example]- 🧩 퀴즈 2: 빈 `TreeMap`에 1, 2, 3을 차례로 넣으면 회전은 몇 번 일어나고, 최종 모양은? (클릭해서 정답 확인)
> **정답**: 회전 **1번**, 최종 모양 `2B[1R, 3R]`이에요.
> **해설**: 1은 검정 뿌리, 2는 빨강 오른쪽 자식(부모가 검정이라 그대로). 3을 넣으면 빨강(2) 아래 빨강(3)이고, 삼촌(1의 왼쪽 자리)은 비어 있어 검정 → 부모·새 노드가 일직선(오른쪽-오른쪽)이라 할아버지 1에서 **왼쪽 회전 한 번** + 색 바꾸기로 2가 검정 뿌리가 돼요. 그림의 ②③(10, 20, 30)과 같은 경우예요. 꺾인 모양(예: 1, 3, 2)이면 회전이 두 번이에요.

> [!success] ➡️ 다음 노트
> [[10-13_Set_구현체|10-13 Set 구현체]] — `HashSet`·`LinkedHashSet`·`TreeSet`은 사실 지금까지 본 세 맵의 "키만 쓰는" 버전이에요. 내부를 열어 보고, 집합 연산과 정렬된 집합의 쓰임새를 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`fixAfterInsertion` 코드, 회전, 2-3-4 트리와의 관계, AVL과 비교, `buildFromSorted`, 범위 뷰의 구현, 스킵 리스트) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/10-12/` (`TreeDump.java`, `Navi.java`, `Build.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/10-12
> javac -d out TreeDump.java Navi.java Build.java
> java --add-opens java.base/java.util=ALL-UNNAMED -cp out TreeDump   # 삽입 과정과 높이
> java -cp out Navi                                                   # ①~⑥ NavigableMap
> java --add-opens java.base/java.util=ALL-UNNAMED -cp out Build      # O(n) 조립
> ```
> **변형 과제**
> 1. `TreeDump`에 1, 3, 2를 넣어 보세요. 퀴즈 2의 "꺾인 모양"에서 회전이 두 번 일어난 결과가 나오나요?
> 2. `TreeDump`에서 넣은 뒤 `t.remove(20)`(뿌리)을 하고 구조를 출력해 보세요. 누가 뿌리 자리에 올라오나요?
> 3. `Navi` ③의 `subMap` 뷰에서 `morning.clear()`를 부른 뒤 원본 `day`를 출력해 보세요.

### 🔬 내부 동작

#### `fixAfterInsertion` 그대로 읽기

JDK 25의 코드는 교과서(코멘, 라이저슨, 리베스트의 『Introduction to Algorithms』, 소스 주석에도 적혀 있어요) 그대로예요. 부모가 할아버지의 왼쪽 자식인 경우만 옮기면 이래요(오른쪽은 대칭).

```java
while (x != null && x != root && x.parent.color == RED) {
    Entry<K,V> y = rightOf(parentOf(parentOf(x)));       // 삼촌
    if (colorOf(y) == RED) {                             // 삼촌 빨강: 색만 바꾸고 위로
        setColor(parentOf(x), BLACK);
        setColor(y, BLACK);
        setColor(parentOf(parentOf(x)), RED);
        x = parentOf(parentOf(x));
    } else {                                             // 삼촌 검정: 회전
        if (x == rightOf(parentOf(x))) {                 // 꺾였으면 먼저 일직선으로
            x = parentOf(x);
            rotateLeft(x);
        }
        setColor(parentOf(x), BLACK);
        setColor(parentOf(parentOf(x)), RED);
        rotateRight(parentOf(parentOf(x)));
    }
}
root.color = BLACK;
```

`colorOf(null)`이 `BLACK`을 돌려주게 만들어 "빈 자리는 검정"(규칙 3)을 코드로 구현해요. 회전(`rotateLeft(p)`)은 `p`의 오른쪽 자식 `r`을 위로 올리고, `r`의 왼쪽 서브트리를 `p`의 오른쪽에 붙이고, 부모 링크를 고치는 링크 몇 개의 재배치예요.

#### 2-3-4 트리와의 관계

레드-블랙 트리는 **2-3-4 트리**(노드 하나에 키가 1~3개 들어가는 균형 트리)를 이진 트리로 표현한 거예요. 검정 노드와 그 빨강 자식들을 묶으면 2-3-4 트리의 노드 하나가 돼요. 그래서 "경로마다 검정 수가 같다"는 2-3-4 트리의 "모든 잎이 같은 깊이"와 같은 말이에요. "삼촌이 빨강이면 색 바꾸기"는 키가 4개로 넘친 2-3-4 노드를 쪼개 가운데 키를 위로 올리는 것과 같아요. 로버트 세지윅(Robert Sedgewick)의 왼쪽 기울어진 레드-블랙 트리(LLRB)는 이 대응을 더 단순하게 만든 변형이에요.

#### AVL 트리와 비교

| | AVL 트리 | 레드-블랙 트리 |
|---|---|---|
| 균형 조건 | 좌우 높이 차 ≤ 1 (엄격) | 검정 높이 같음, 빨강-빨강 금지 (느슨) |
| 높이 상한 | 약 1.44·log₂n | 2·log₂(n+1) |
| 조회 | 조금 더 빠름(더 낮음) | 조금 느림 |
| 삽입·삭제의 회전 | 삭제 때 O(log n)번까지 | 삽입 최대 2번, 삭제 최대 3번 |

갱신이 잦은 범용 맵에는 회전이 적은 레드-블랙 트리가 유리해서, 자바의 `TreeMap`과 `HashMap` 트리화(10-09), C++ `std::map`, 리눅스 커널의 스케줄러 등이 레드-블랙 트리를 써요.

#### `buildFromSorted` — 정렬된 입력을 O(n)에

`new TreeMap<>(sortedMap)`이나 빈 맵의 `putAll(sortedMap)`(비교자가 같을 때)은 원소 수 n으로 균형 트리의 모양을 미리 계산하고, 반복자에서 원소를 차례로 꺼내며 중위 순회 순서대로 노드를 채워요. `computeRedLevel(n)`이 맨 아래(꽉 차지 않은) 층을 계산해 그 층만 빨강으로 칠하면 다섯 규칙이 모두 지켜져요. 비교도 회전도 없이 O(n)이고, 높이는 log₂n + 1(백만 개에서 20)이에요. `TreeSet`의 `addAll`과 `clone`도 이 길을 써요.

#### 범위 뷰의 구현

`subMap`·`headMap`·`tailMap`은 원본을 복사하지 않고, 원본 `TreeMap`과 경계(lo, hi, 포함 여부)만 가진 `NavigableSubMap` 객체를 돌려줘요. `put`은 키가 경계 밖이면 `IllegalArgumentException: key out of range`를 던지고, `get`·`remove`·`containsKey`는 경계 밖이면 원본을 보지 않고 `null`·`false`를 돌려줘요. 경계 안이면 원본에 위임하고, 반복은 경계의 첫 노드를 O(log n)에 찾은 뒤 다음 노드로 걸어가다 경계를 넘으면 멈춰요. 그래서 뷰를 만드는 건 O(1)이고, 뷰의 `size()`는 원소를 세느라 O(뷰 크기)예요(센 값은 원본이 바뀔 때까지 기억해 둬요).

#### 동시성: 스킵 리스트

`TreeMap`은 스레드 안전하지 않아요. 레드-블랙 트리는 회전 한 번이 여러 노드를 동시에 바꿔서 잠금 없이 동시에 고치기가 어려워요. 그래서 동시성 정렬 맵 `ConcurrentSkipListMap`(자바 6)은 **스킵 리스트**를 써요. 정렬된 연결 리스트 위에 듬성듬성한 "고속도로" 층을 확률적으로 쌓아 평균 O(log n)에 찾고, 링크 하나씩을 CAS로 바꿔 잠금 없이 동시에 넣고 지워요(14-11).

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.2 | `TreeMap`(레드-블랙 트리, CLR 알고리즘), `SortedMap` | `@since 1.2` |
| 6 | `NavigableMap`(`floor`·`ceiling`·`lower`·`higher`·`descendingMap`·`pollFirstEntry`·포함 여부 지정 범위 뷰), `ConcurrentSkipListMap` | `@since 1.6` |
| 8 | `HashMap` 트리화에 레드-블랙 트리 채택 | JEP 180 |
| 21 | `SequencedMap` 구현(`firstEntry`·`reversed` 등). 단 `putFirst`·`putLast`는 정렬 순서와 충돌해 `UnsupportedOperationException` | JEP 431 |

### 🔁 다른 언어로 치면

- **C++**: `std::map`·`std::set`이 거의 모든 구현에서 레드-블랙 트리예요. `lower_bound`·`upper_bound`가 자바의 `ceilingKey`·`higherKey`에 해당해요.
- **Python**: 표준 라이브러리에 정렬 맵이 없어요. `bisect` 모듈로 정렬된 리스트를 이진 탐색하거나, 서드파티 `sortedcontainers`(리스트 기반)를 많이 써요.
- **C#**: `SortedDictionary<K,V>`(레드-블랙 트리)와 `SortedList<K,V>`(정렬 배열)가 있어요. 범위 검색 API는 자바보다 빈약해요.
- **Rust**: `BTreeMap`을 써요. 이진 트리가 아니라 노드에 키를 여러 개 넣는 **B-트리**라서 캐시 효율이 좋아요. 레드-블랙 트리보다 현대 CPU에 유리하다는 판단이에요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`TreeMap`은 넣을 때마다 전체를 정렬한다"
> **사실**: 정렬된 트리에 **자리를 찾아 넣는** 것뿐이에요(O(log n)). 전체를 다시 정렬하지 않아요. 균형을 맞추는 회전도 최대 두 번, 지역적이에요.

> [!bug] 🙅 흔한 오해: "`TreeMap`은 `equals`로 키를 비교한다"
> **사실**: `compareTo`·`compare`만 써요. 비교자가 0을 돌려주면 다른 객체라도 같은 키로 덮어써요(10-07 퀴즈 2). 그래서 비교자는 `equals`와 일관되게 만드는 게 좋아요.

> [!bug] 🙅 흔한 오해: "범위 검색이 필요하면 `HashMap`을 정렬해서 쓰면 된다"
> **사실**: 매번 정렬하면 O(n log n)이에요. 범위 질의가 반복되면 처음부터 `TreeMap`(갱신이 있을 때)이나 정렬 배열 + 이진 탐색(갱신이 없을 때)이 맞아요.

### 🏭 20년차 실무 노트

- **"구간 → 값" 표는 `TreeMap.floorEntry`가 정답이에요.** 요금 구간, 등급 컷, 날짜별로 바뀌는 환율·세율·정책 버전처럼 "이 값이 속한 구간"을 찾는 코드를 `if-else` 사다리나 리스트 선형 탐색으로 짜면, 구간이 늘수록 느리고 틀리기 쉬워요. 시작점을 키로 `TreeMap`에 넣고 `floorEntry`로 찾으세요.
- **범위 뷰를 오래 들고 있지 마세요.** `subMap`은 원본을 붙잡는 뷰라, 원본이 바뀌면 결과가 바뀌고 반복 중이면 CME예요(10-04). 결과를 저장하려면 `new TreeMap<>(view)`로 복사하세요(이것도 `buildFromSorted`라 O(k)예요).
- **복합 키는 비교자로.** `(날짜, 순번)` 같은 키는 `record`에 `Comparator.comparing(Key::date).thenComparing(Key::seq)`을 주면 `subMap`으로 "특정 날짜 전체" 같은 범위를 깔끔하게 꺼낼 수 있어요.

> [!danger] 🔥 실무 사고 — "같은 시각에 들어온 주문 몇 건이 사라졌어요"
> **증상**: 주문 체결 엔진이 대기 주문을 `TreeMap<Order, …>`에 가격·시각 순으로 담았어요. 체결 내역을 맞춰 보니, 바쁜 장 시작 직후 일부 주문이 체결도 취소도 되지 않고 사라져 있었어요. 예외나 로그는 없었어요.
> **원인**: 비교자가 `comparing(Order::price).thenComparing(Order::createdAt)`였는데, `createdAt`이 밀리초 단위라 같은 밀리초에 같은 가격으로 들어온 주문은 비교 결과가 0이었어요. `TreeMap`은 이들을 **같은 키**로 보고 나중 주문이 앞 주문의 값을 덮어썼어요(10-07의 퀴즈 2와 같은 원리). 장 시작처럼 주문이 몰리는 때만 겹쳤어요.
> **해결**: 비교자 끝에 유일한 값 `thenComparingLong(Order::sequenceNo)`(주문마다 증가하는 번호)를 추가해 `compare == 0`이 "진짜 같은 주문"일 때만 나오게 했어요. 같은 키가 이미 있으면 예외를 던지는 단언도 넣었어요.
> **교훈**: `TreeMap`·`TreeSet`의 비교자는 **같음의 기준**이기도 해요. 정렬 기준이 겹칠 수 있다면 마지막에 유일한 값으로 동점을 깨세요.

### 🎤 면접 포인트

> [!question]- Q. `TreeMap`은 어떻게 구현돼 있고, `HashMap`과 언제 구분해서 쓰나요?
> **답변 뼈대**: `TreeMap`은 키를 `Comparable`이나 `Comparator`로 비교해 정렬된 레드-블랙 트리에 저장합니다. 레드-블랙 트리는 노드에 빨강·검정 색을 칠하고, 빨강 노드가 연속되지 않으며 모든 경로의 검정 노드 수가 같다는 규칙을 지켜서 높이를 2·log₂(n+1) 이하로 유지하는 균형 이진 탐색 트리입니다. 삽입 후 규칙이 깨지면 삼촌 노드의 색에 따라 색 바꾸기나 최대 두 번의 회전으로 고칩니다. 그래서 조회·삽입·삭제가 모두 O(log n)이고 키 순서로 반복됩니다. 단순 조회만 필요하면 O(1)인 `HashMap`이 낫고, 키 순서 출력, `floorKey`·`ceilingKey` 같은 가까운 키 검색, `subMap` 같은 범위 검색이 필요하면 `TreeMap`을 씁니다.
> **꼬리 질문** → "AVL 트리 대신 레드-블랙 트리를 쓰는 이유는?" → AVL은 균형이 더 엄격해 조회가 조금 빠르지만 삽입·삭제 때 회전이 많을 수 있고, 레드-블랙 트리는 균형이 느슨한 대신 삽입 최대 2번·삭제 최대 3번의 회전으로 끝나 갱신이 잦은 범용 맵에 유리합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4.1): `TreeDump.java`(삽입 과정 7단계, 높이: 1천 17/12, 백만 37/24, 1\~7 → `2B[1B, 4R[3B, 6B[5R, 7R]]]`), `Navi.java`(①\~⑥), `Build.java`(115 ms vs 20 ms, 높이 37 vs 20), 퀴즈 1(`FDBA [0, 60] [90]`)
- JDK 25 소스: `java.util.TreeMap`(`Entry`, `RED = false`·`BLACK = true`, `fixAfterInsertion`, `rotateLeft`, `buildFromSorted`·`computeRedLevel`, `putFirst`의 `UnsupportedOperationException`, 주석의 "Cormen, Leiserson, and Rivest", `@author Josh Bloch and Doug Lea`)
- Cormen·Leiserson·Rivest·Stein, 『Introduction to Algorithms』 13장 · R. Sedgewick, "Left-leaning Red-Black Trees"(2008) · JEP 431
