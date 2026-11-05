---
id: "10-05"
title: ArrayList 내부 구조
part: "[[10-00_컬렉션_프레임워크_지도]]"
level: 3
since: "1.2"
checked_jdk: 25
status: review
prereq: ["[[10-02_시간복잡도로_고르는_자료구조]]", "[[03-11_배열_기초]]", "[[10-04_fail-fast와_ConcurrentModificationException]]"]
aliases: [ArrayList, 어레이리스트, 동적 배열, dynamic array, elementData, 용량, capacity, size vs capacity, 1.5배 성장, grow, ArraysSupport.newLength, 분할 상환, amortized O(1), DEFAULT_CAPACITY, 지연 할당, ensureCapacity, trimToSize, System.arraycopy, new ArrayList(n), 초기 용량]
tags: [java/collections, level/3, interview]
---

# 10-05. ArrayList 내부 구조 — 배열 하나와 숫자 하나, 그리고 가끔의 이사

> [!abstract] 🧭 이 노트의 자리
> **앞에서** `ArrayList`가 `get(i)`는 O(1), 끝에 넣기는 "분할 상환 O(1)"이라는 걸 표로 봤고(10-02), 그 안의 `modCount`가 반복자를 지켜 주는 것도 봤어요(10-04).
> **이 노트**는 가장 많이 쓰는 컬렉션인 `ArrayList`의 속을 열어요. 정체는 **`Object[]` 배열 하나와 `int size` 하나**예요. 처음엔 배열조차 없다가 첫 `add`에서 10칸을 만들고, 가득 차면 **1.5배 큰 배열로 이사**해요. 실제로 용량이 어떻게 늘어나는지 리플렉션으로 들여다보고, 100만 번 넣을 때 복사가 원소당 몇 번인지 세어서 "분할 상환 O(1)"을 숫자로 확인해요.
> **다음**은 그 반대편, 노드를 고리로 잇는 `LinkedList`와 둘의 진짜 비교예요: [[10-06_LinkedList와_ArrayList_vs_LinkedList의_진실|10-06 LinkedList와 "ArrayList vs LinkedList"의 진실]]
>
> **본편** 약 30분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3 · ⭐ 핵심 노트

## 1. 한 문장으로, 그리고 비유

> **`ArrayList`는 원소의 참조를 담는 배열(`elementData`)과 실제로 쓰는 칸 수(`size`)로 이루어진 "늘어나는 배열"이에요. 배열이 가득 차면 1.5배 큰 새 배열을 만들어 원소를 모두 복사해요.**

> [!tip] 🏭 자바 공장 비유 — 칸이 정해진 선반과 이사
> 긴 선반 하나에 칸 번호가 붙어 있어요. "7번 칸"은 바로 찾아가요(`get(7)`). 선반 끝 빈 칸에 물건을 놓는 것도 금방이에요(`add`). 문제는 칸이 다 찼을 때예요. 선반은 늘릴 수 없으니, **1.5배 긴 새 선반**을 들여와 물건을 전부 옮기고 옛 선반은 버려요(이사). 이사는 비싸지만 드물어요. 칸이 10 → 15 → 22 → 33…으로 늘어서, 이사할 때마다 다음 이사까지 여유가 점점 커지거든요.
>
> **비유가 깨지는 지점**: 진짜 선반에는 물건이 놓이지만, `ArrayList`의 칸에는 물건(객체)이 아니라 **물건이 있는 위치(참조)** 만 적혀요. 객체 자체는 힙의 다른 곳에 있어요. 그래서 이사할 때 옮기는 건 4바이트짜리 참조뿐이라, 생각보다 훨씬 빨라요.

## 2. 그림으로 먼저 — 지연 할당, 가득, 이사, 당기기

🎬 그림으로 먼저 봐요.

![[10-05_arraylist.svg]]

> [!note] 🎬 장면 해설
> ① `new ArrayList<>()`는 아직 배열을 만들지 않아요. 기본 생성자로 만든 빈 `ArrayList`들이 함께 쓰는 길이 0짜리 배열(`DEFAULTCAPACITY_EMPTY_ELEMENTDATA`)을 가리켜요. 만들고 안 쓰는 리스트가 많아서 할당을 미루는 거예요(**지연 할당**).
> ② 첫 `add`에서 비로소 `Object[10]`을 만들고 0번 칸에 넣어요. `size`는 1이에요.
> ③ 10개를 넣으면 `size`(쓰는 칸 수)와 `elementData.length`(가진 칸 수 = **용량**)가 같아져요. 더 넣을 자리가 없어요.
> ④ 11번째 `add`에서 **이사**해요. 새 용량은 `10 + (10 >> 1) = 15`. `Arrays.copyOf`로 10개를 옮기고 11번째를 넣어요. 옛 배열은 아무도 가리키지 않아 가비지가 돼요.
> ⑤ 용량은 10 → 15 → 22 → 33 → 49…로 늘어요. 100만 개를 넣는 동안 용량은 30번 바뀌고(원소를 복사하는 이사는 29번), 복사한 원소는 원소당 평균 2.4번이에요. 가끔 비싸도 평균은 상수 = **분할 상환 O(1)**.
> ⑥ `remove(0)`은 1번 칸부터 끝까지를 `System.arraycopy`로 한 칸씩 당기고(O(n)), 비게 된 마지막 칸을 `null`로 지워요. 용량은 그대로예요.
> ⑦ 다섯 줄 요약이에요.

**핵심 정리** — `ArrayList` = `Object[] elementData` + `int size`. 처음엔 빈 배열, 첫 `add`에서 10칸, 가득 차면 1.5배로 이사.

## 3. 구조 — 배열 하나와 숫자 하나

JDK 25의 `ArrayList`에서 중요한 필드는 둘이에요.

```java
transient Object[] elementData;   // 원소 참조를 담는 배열 (길이 = 용량)
private int size;                 // 실제로 쓰는 칸 수
private static final int DEFAULT_CAPACITY = 10;
```

그래서 기본 연산이 이렇게 단순해요.

```java
public E get(int index) {
    Objects.checkIndex(index, size);      // 0 ≤ index < size 확인 (용량이 아니라 size!)
    return elementData(index);            // (E) elementData[index]
}
public boolean add(E e) {
    modCount++;                           // 10-04
    add(e, elementData, size);
    return true;
}
private void add(E e, Object[] elementData, int s) {
    if (s == elementData.length) elementData = grow();   // 가득 차면 이사
    elementData[s] = e;
    size = s + 1;
}
```

`get(i)`가 O(1)인 이유는 배열 칸 접근 한 번이라서예요. 배열은 메모리에 연속으로 놓여 있으니 `i`번째 칸의 주소를 곱셈 한 번으로 계산해요(03-11).

실습 `Growth.java`는 리플렉션으로 `elementData.length`를 들여다보며, 용량이 바뀌는 순간만 기록해요.

```text
① new ArrayList<>()  : 0 → 10 → 15 → 22 → 33 → 49 → 73 → 109 → 163 → 244
② new ArrayList<>(0) : 0 → 1 → 2 → 3 → 4 → 6 → 9 → 13 → 19 → 28 → 42
③ new ArrayList<>(100): 100 → 150 → 225
```

- ① 기본 생성자는 0에서 시작해 첫 `add`에 **10**으로 뛰어요. 그다음부터는 `+ 절반`(1.5배, 소수점 버림)이에요.
- ② `new ArrayList<>(0)`은 "용량 0으로 시작"을 **명시**한 거라 10으로 뛰지 않아요. 1 → 2 → 3 → 4(절반이 0이면 최소 1씩)를 거쳐 1.5배가 돼요. 두 빈 배열 상수(`EMPTY_ELEMENTDATA`와 `DEFAULTCAPACITY_EMPTY_ELEMENTDATA`)를 따로 둔 게 이 차이를 구분하려는 거예요.
- ③ 처음부터 용량을 정하면 그 크기부터 1.5배로 늘어요.

> [!warning] ⚠️ 함정: `new ArrayList<>(10)`은 원소 10개짜리 리스트가 아니에요
> 용량만 10칸 잡을 뿐 `size`는 0이에요. 그래서 `new ArrayList<String>(10).set(0, "x")`는 `IndexOutOfBoundsException: Index 0 out of bounds for length 0`이에요. `get`·`set`의 범위는 언제나 **`size`** 기준이에요. 미리 채운 리스트가 필요하면 `new ArrayList<>(Collections.nCopies(10, null))`처럼 원소를 넣어서 만드세요.

**핵심 정리** — `get(i)`=배열 칸 하나(O(1)), 범위 검사는 `size` 기준. 용량은 기본 0→10→1.5배, `new ArrayList<>(0)`은 1→2→3→4→1.5배.

## 4. 분할 상환 O(1) — 숫자로 확인하기

이사할 때마다 원소를 전부 복사하는데 어떻게 `add`가 O(1)일까요? 직접 세어 봤어요.

```text
④ 100만 개 add: 용량 늘리기 30번, 복사한 원소 합계 2,430,972개(원소당 2.43번), 마지막 용량 1,215,487
```

100만 번 넣는 동안 용량 변화는 30번(0→10 다음, 복사가 있는 이사는 29번)뿐이고, 복사한 원소를 다 더해도 243만 개, **원소 하나당 2.4번**이에요. n이 1천만, 1억이 돼도 이 비율은 거의 같아요. 용량이 일정한 **비율**(1.5배)로 늘면, 마지막 이사에서 복사한 양이 전체의 대부분을 차지하고 그 앞의 이사들은 등비수열로 줄어들거든요.

```
복사 합계 ≈ 마지막 이사에서 복사한 양 × (1 + 2/3 + (2/3)² + …) = 마지막 이사에서 복사한 양 × 3 ≈ 최종 용량 × 2   (등비급수, 공비 2/3)
```

그래서 원소 하나당 비용은 "자기 칸에 쓰기 1번 + 이사 때 복사 평균 약 2번"인 **상수**예요. 이렇게 "가끔 비싼 연산의 비용을 많은 싼 연산에 나눠 평균을 내는 분석"을 **분할 상환 분석**(amortized analysis)이라고 해요.

> [!example]- 🔮 예측해 보기: 용량을 1.5배가 아니라 "10칸씩" 늘리면 어떻게 될까? (클릭해서 정답 확인)
> **정답**: `add`가 분할 상환 O(n)이 되어, n개를 넣는 데 O(n²)이 걸려요.
> **해설**: 10칸씩 늘리면 10개마다 이사하고, k번째 이사에서 10k개를 복사해요. n개를 넣으면 복사 합계는 10 + 20 + … + n ≈ n²/20이에요. 원소당 n/20번 복사라 n이 커질수록 원소당 비용도 커져요. 비율(곱하기)로 늘리는 게 핵심이고, 더하기로 늘리면 망가져요. 레거시 `Vector`는 `capacityIncrement`를 주면 더하기로 늘릴 수 있는데(기본은 2배), 그래서 함부로 쓰면 안 돼요(10-20).

### 미리 크기를 알면 이사가 없어요

실습 `Amortized.java`는 1천만 번 `add`를 세 가지로 재요(이 실습 컴퓨터 기준).

```text
1천만 번 add (중앙값): 기본 ArrayList 438 ms · new ArrayList<>(n) 190 ms · LinkedList 1127 ms
원소 하나당: 43.8 ns · 19.0 ns · 112.7 ns
```

용량을 미리 잡으면 이사(복사와 옛 배열의 가비지)가 사라져 2배 가까이 빨라졌어요. `LinkedList`는 원소마다 노드 객체를 만들어서(10-02) 가장 느려요. 넣을 개수를 안다면 `new ArrayList<>(n)`, 이미 만든 리스트에 대량으로 넣기 전이라면 `list.ensureCapacity(n)`을 쓰세요.

**핵심 정리** — 1.5배 성장 → 100만 번 add에 복사는 원소당 약 2.4번 → 분할 상환 O(1). 크기를 알면 `new ArrayList<>(n)`으로 이사 제거.

## 5. 중간에 넣고 빼기 — 밀고 당기기

끝이 아닌 곳의 `add(i, e)`와 `remove(i)`는 뒤의 원소를 한 칸씩 밀거나 당겨야 해서 O(n)이에요. JDK는 이걸 반복문이 아니라 `System.arraycopy` 한 번으로 해요. JVM이 메모리 블록 복사로 처리하는 인트린식이라 원소당 비용이 아주 작아요(10-02에서 n=1천일 때 `remove(0)`이 생각보다 빨랐던 이유).

```java
private void fastRemove(Object[] es, int i) {
    modCount++;
    final int newSize;
    if ((newSize = size - 1) > i)
        System.arraycopy(es, i + 1, es, i, newSize - i);   // 뒤를 한 칸 당기기
    es[size = newSize] = null;                            // 마지막 칸 비우기
}
```

```text
⑤ remove(0) 후 elementData = [나, 다, null], size = 2
⑥ 1000개 후 clear() → 용량 1234, trimToSize() → 용량 0
```

- **마지막 칸을 `null`로**: 안 지우면 배열이 그 객체를 계속 가리켜서, 리스트에서는 빠졌는데 가비지 컬렉터는 못 가져가요. 직접 만든 배열 기반 자료구조에서 이걸 빼먹는 게 대표적인 메모리 누수예요(『이펙티브 자바』 아이템 7).
- **용량은 줄지 않아요**: `remove`·`clear`는 칸을 비울 뿐 배열을 줄이지 않아요. 한때 크게 불어났던 리스트를 오래 들고 있으면 빈 칸이 메모리를 차지해요. 줄이려면 `trimToSize()`, 아니면 새 리스트로 바꾸세요.

> [!warning] ⚠️ 함정: 앞에서 하나씩 빼는 큐로 쓰기
> `while (!list.isEmpty()) process(list.remove(0));`는 매번 남은 원소를 전부 당겨서 O(n²)이에요(10-02 퀴즈). 앞에서 꺼내는 일이 많으면 `ArrayDeque`(10-14)를 쓰세요. 원형 버퍼라 앞에서 빼도 아무것도 당기지 않아요.

**핵심 정리** — 중간 `add`/`remove` = `System.arraycopy`로 밀고 당기기(O(n), 하지만 빠른 편). 지운 칸은 `null`, 용량은 그대로(`trimToSize`로 줄이기).

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `ArrayList` = `Object[] elementData`(참조 배열) + `int size`. 용량 = 배열 길이, 크기 = `size`
> 2. 기본 생성자는 빈 배열 공유(지연 할당) → 첫 `add`에서 10칸
> 3. 가득 차면 `새 용량 = 옛 용량 + 옛 용량 >> 1`(1.5배)로 `Arrays.copyOf` 이사
> 4. 100만 번 add에 복사 원소당 약 2.4번 → `add`는 분할 상환 O(1). 크기를 알면 `new ArrayList<>(n)`
> 5. `get`·`set` O(1)(범위는 `size` 기준), 중간 `add`·`remove` O(n)(`System.arraycopy`)
> 6. 지운 칸은 `null`로(누수 방지), 용량은 안 줄어듦 → `trimToSize()`
> 7. 앞에서 자주 빼면 `ArrayDeque`, `new ArrayList<>(10)`은 크기 0

## 7. ✅ 스스로 설명해 보기

- [ ] `ArrayList`의 두 핵심 필드와 `size`·용량의 차이를 말할 수 있다
- [ ] 기본 생성자로 만든 리스트의 용량이 0 → 10 → 15 → 22로 느는 이유를 코드로 설명할 수 있다
- [ ] `add`가 분할 상환 O(1)인 이유를 "등비급수"나 "원소당 복사 횟수"로 설명할 수 있다
- [ ] `remove`가 마지막 칸을 `null`로 만드는 이유를 말할 수 있다
- [ ] 용량을 미리 잡아야 하는 상황과 방법을 말할 수 있다

> [!example]- 🧩 퀴즈 1: 기본 생성자로 만든 `ArrayList`에 원소 25개를 `add`하면, 이사(배열 복사)는 몇 번이고 최종 용량은? (클릭해서 정답 확인)
> **정답**: 복사가 있는 이사 **3번**(10→15, 15→22, 22→33), 최종 용량 **33**이에요.
> **해설**: 1번째 add에서 0→10(이건 새로 만드는 것이라 복사할 원소가 없어요), 11번째에서 10→15(10개 복사), 16번째에서 15→22(15개 복사), 23번째에서 22→33(22개 복사). 복사가 있는 이사는 3번, 복사한 원소는 10 + 15 + 22 = 47개예요. 25개를 넣는 데 원소당 약 1.9번 복사했네요.

> [!example]- 🧩 퀴즈 2: 두 리스트에 원소 5개를 넣은 뒤의 용량은? (클릭해서 정답 확인)
> ```java
> ArrayList<Integer> a = new ArrayList<>();
> ArrayList<Integer> b = new ArrayList<>(List.of());    // 빈 컬렉션으로 만들기
> for (int i = 0; i < 5; i++) { a.add(i); b.add(i); }
> ```
> **정답**: `a`는 **10**, `b`는 **6**이에요(`b`의 용량 변화: 1 → 2 → 3 → 4 → 6).
> **해설**: 컬렉션을 받는 생성자는 그 컬렉션이 비어 있으면 `EMPTY_ELEMENTDATA`를 써요. 이건 `new ArrayList<>(0)`과 같은 "명시적으로 0" 표시라 첫 `add`에서 10으로 뛰지 않고 조금씩 늘어나요. 둘 다 결과는 같은 리스트지만, 원소를 많이 넣을 예정이면 `b` 쪽이 초반에 이사를 더 자주 해요. 차이는 작지만, "빈 배열이 두 종류"라는 구현 세부를 보여 주는 예예요.

> [!success] ➡️ 다음 노트
> [[10-06_LinkedList와_ArrayList_vs_LinkedList의_진실|10-06 LinkedList와 "ArrayList vs LinkedList"의 진실]] — 배열 대신 노드를 고리로 이으면 중간 삽입이 O(1)이라는데, 실제로는 왜 거의 항상 `ArrayList`가 이길까요? 캐시 지역성까지 재 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`grow`와 `ArraysSupport.newLength`, 배열 최대 길이, 컬렉션 생성자의 복사, 직렬화의 `transient`, 왜 1.5배인가) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/10-05/` (`Growth.java`, `Amortized.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/10-05
> javac -d out Growth.java Amortized.java
> java --add-opens java.base/java.util=ALL-UNNAMED -cp out Growth   # ①~⑥ 내부 배열 들여다보기
> java -Xmx2g -cp out Amortized                                      # 1천만 번 add 비교(수십 초)
> ```
> `--add-opens`는 모듈 시스템이 막아 둔 `java.util` 내부 필드를 리플렉션으로 열어 보기 위한 옵션이에요(20장). 실무 코드에서 이렇게 내부를 건드리면 안 돼요.
> **변형 과제**
> 1. `Growth` ④를 `new ArrayList<>(1_000_000)`로 바꾸면 이사 횟수가 몇 번이 되나요? 1,000,001번째 `add`에서는?
> 2. `Amortized`에 `list.ensureCapacity(n)`을 먼저 부르는 경우를 추가해 보세요. `new ArrayList<>(n)`과 같은 효과인가요?
> 3. `-Xlog:gc`를 붙여 `Amortized`를 돌려 보세요. 기본 `ArrayList`와 `new ArrayList<>(n)`의 GC 횟수가 어떻게 다른가요?

### 🔬 내부 동작

#### `grow`와 `ArraysSupport.newLength`

```java
private Object[] grow(int minCapacity) {
    int oldCapacity = elementData.length;
    if (oldCapacity > 0 || elementData != DEFAULTCAPACITY_EMPTY_ELEMENTDATA) {
        int newCapacity = ArraysSupport.newLength(oldCapacity,
                minCapacity - oldCapacity, /* minimum growth */
                oldCapacity >> 1           /* preferred growth */);
        return elementData = Arrays.copyOf(elementData, newCapacity);
    } else {
        return elementData = new Object[Math.max(DEFAULT_CAPACITY, minCapacity)];
    }
}
```

`newLength(old, minGrowth, prefGrowth)`는 `old + max(minGrowth, prefGrowth)`를 돌려줘요. 보통은 `prefGrowth`(절반)가 이기니 1.5배이고, `addAll`로 한꺼번에 많이 넣어 절반보다 더 필요하면 `minGrowth`(딱 필요한 만큼)가 이겨요. 용량 0·1일 땐 절반이 0이라 `minGrowth`(1)만큼 늘어서 `new ArrayList<>(0)`이 1 → 2 → 3 → 4로 늘었던 거예요.

#### 배열의 최대 길이

자바 배열의 길이는 `int`라 이론상 `Integer.MAX_VALUE`(약 21억)까지지만, JVM은 배열 헤더 때문에 그보다 조금 작은 크기만 허용하는 경우가 있어요. 그래서 `ArraysSupport.SOFT_MAX_ARRAY_LENGTH = Integer.MAX_VALUE - 8`을 넘지 않게 늘리고, 그 이상이 꼭 필요할 때만 정확히 필요한 만큼 시도해요(`hugeLength`). 그것도 넘치면 `OutOfMemoryError: Required array length … is too large`예요. 실제로는 그 전에 힙이 먼저 바닥나요. 참조 21억 개면 배열만 8GB예요.

#### 컬렉션 생성자의 복사

```java
public ArrayList(Collection<? extends E> c) {
    Object[] a = c.toArray();
    if ((size = a.length) != 0) {
        if (c.getClass() == ArrayList.class) elementData = a;            // ArrayList.toArray()는 이미 새 복사본
        else elementData = Arrays.copyOf(a, size, Object[].class);       // 다른 컬렉션은 Object[]로 한 번 더 복사
    } else elementData = EMPTY_ELEMENTDATA;
}
```

다른 컬렉션의 `toArray()`가 `Object[]`가 아니라 `String[]` 같은 하위 타입 배열을 돌려줄 수도 있어서(자바 8까지의 `Arrays.asList(...).toArray()`가 그랬어요. JDK-6260652로 자바 9에서 고침), 그대로 쓰면 나중에 `Integer`를 넣을 때 `ArrayStoreException`이 날 수 있었어요. 예전 생성자는 "배열 타입이 `Object[]`가 아닐 때만" 다시 복사했는데, 2020년 보안 업데이트부터는 `c.getClass() == ArrayList.class`가 아니면 **무조건** `Object[]`로 복사해요. 남이 만든 컬렉션의 `toArray()`가 자기 내부 배열을 그대로 내줄 수도 있어서(그러면 바깥에서 새 리스트 속을 고칠 수 있어요) 믿지 않는 거예요. 이 생성자로 만든 리스트의 용량은 원소 수와 같아요(여유 칸 없음).

#### `transient elementData`와 직렬화

`elementData`는 `transient`라 기본 직렬화에서 빠져요. 대신 `writeObject`가 `size`와 **실제 원소 `size`개만** 써요. 용량 100만짜리 배열에 원소가 3개면 3개만 저장되니, 빈 칸을 직렬화하는 낭비가 없어요. 읽을 때는 정확히 `size` 크기의 배열을 만들어요(12장).

#### 왜 1.5배일까

성장 비율 r에는 맞바꿈이 있어요.

| 비율 | 원소당 평균 복사(약 1/(r−1)) | 이사 직후 낭비 공간(최대) |
|---|---|---|
| 2배 | 약 1번 | 최대 50% |
| 1.5배 | 약 2번 | 최대 33% |
| 1.25배 | 약 4번 | 최대 20% |

자바는 `Vector`(2배)보다 메모리를 아끼는 1.5배를 골랐어요. 복사는 `Arrays.copyOf`(메모리 블록 복사)라 싸고, 낭비 공간은 원소 수에 비례해 계속 남으니까요. 실습의 "원소당 2.43번"은 1/(1.5−1) = 2에 마지막 이사 직후의 여유분이 더해진 값이에요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | `Vector`(2배 성장, 동기화) | 레거시(10-20) |
| 1.2 | `ArrayList`(동기화 없음, 1.5배 성장) | `@since 1.2` |
| 1.4 | `RandomAccess` 표시 | `@since 1.4` |
| 7u40·8 | 기본 생성자의 지연 할당(빈 배열 공유, 첫 `add`에서 10칸) | JDK-7143928 |
| 8 | `forEach`·`removeIf`(비트 집합으로 한 번에 정리)·`replaceAll`·`sort`(배열을 직접 정렬) | JSR 335 |
| 9 | `Arrays.asList(...).toArray()`가 항상 `Object[]`를 돌려주게 고침 | JDK-6260652 |
| 2020 보안 업데이트 | 컬렉션 생성자가 `ArrayList`가 아닌 컬렉션의 배열은 무조건 `Object[]`로 복사(8·11 업데이트에도 반영) | — |
| 21 | `getFirst`·`getLast`·`removeFirst`·`removeLast`·`reversed`(Sequenced) | JEP 431 |

### 🔁 다른 언어로 치면

- **C++ `std::vector`**: 같은 동적 배열이에요. 성장 비율은 구현마다 달라서 GCC(libstdc++)·Clang(libc++)은 2배, MSVC는 1.5배예요. 원소를 **값 그대로** 담아서 `vector<int>`는 박싱이 없어요.
- **Python `list`**: 동적 배열이고 약 1.125배 + 상수만큼 여유를 둬요. `append`가 분할 상환 O(1)인 것도 같아요.
- **C# `List<T>`**: 빈 리스트는 용량 0, 첫 추가에서 4, 그 뒤 2배로 늘어요.
- **Go slice**: `append`가 용량을 넘으면 작을 땐 2배, 커지면 점점 1.25배에 가깝게 늘려요(Go 1.18부터의 공식).

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`remove`하면 메모리가 줄어든다"
> **사실**: 칸을 비우고 `null`로 지울 뿐 배열 길이(용량)는 그대로예요. 100만 개를 넣었다 `clear()`해도 용량 1,215,487칸, 약 4.86MB짜리 배열은 남아요(⑥의 용량 1234). 줄이려면 `trimToSize()`나 새 리스트예요.

> [!bug] 🙅 흔한 오해: "`ArrayList`는 원소 객체들을 배열에 연속으로 담는다"
> **사실**: 연속으로 놓이는 건 **참조**뿐이에요. `Integer`·`String` 객체들은 힙 여기저기에 있어요. 그래서 원소를 꺼내 쓰면 결국 참조를 따라 다른 메모리를 읽어요. 진짜 값이 연속으로 놓이는 건 `int[]` 같은 기본형 배열이에요(Valhalla의 값 객체가 이 차이를 줄이려는 거예요, 09-07).

> [!bug] 🙅 흔한 오해: "`ArrayList`는 스레드 안전하다"
> **사실**: 동기화가 전혀 없어요. 여러 스레드가 동시에 `add`하면 같은 칸에 덮어써서 원소가 사라지거나, 이사 도중에 끼어들어 `ArrayIndexOutOfBoundsException`이나 `null` 원소가 생겨요. 공유하려면 `CopyOnWriteArrayList`, `Collections.synchronizedList`, 또는 잠금이에요(14-11).

### 🏭 20년차 실무 노트

- **크기를 아는 변환에는 용량을 주세요.** `List<Dto> result = new ArrayList<>(entities.size());`처럼 다른 컬렉션을 변환할 땐 크기를 이미 알아요. 스트림의 `toList()`도 내부에서 크기를 아는 경우가 많아요(11장).
- **오래 사는 버퍼 리스트는 피크 용량을 기억해요.** 재사용하는 리스트가 한 번 크게 불어나면 `clear()` 후에도 큰 배열을 들고 있어요. 스레드마다 하나씩 들고 있으면 곱하기가 돼요. 큰 피크 뒤에는 새 리스트를 만들거나 `trimToSize()`.
- **`subList`는 뷰예요.** `bigList.subList(0, 10)`을 캐시에 넣으면 원본 큰 리스트 전체가 함께 붙잡혀요(그리고 원본이 바뀌면 CME, 10-04). 작게 잘라 오래 보관하려면 `new ArrayList<>(bigList.subList(0, 10))`이나 `List.copyOf(…)`로 복사하세요.

> [!danger] 🔥 실무 사고 — "트래픽이 지나갔는데 힙이 안 내려가요"
> **증상**: 주문 수집 서비스가 작업 스레드 64개마다 `ThreadLocal<List<Order>>` 버퍼를 두고, 일괄 저장 후 `buffer.clear()`로 비워 재사용했어요. 블랙프라이데이 피크가 지난 뒤에도 힙 사용량이 피크 수준에서 내려오지 않아 GC가 잦아지고 응답이 느려졌어요.
> **원인**: 피크 때 버퍼마다 수십만 건이 쌓여 내부 배열이 수 MB로 늘었어요. `clear()`는 칸을 `null`로 비울 뿐 배열을 줄이지 않아서, 64개 스레드가 각자 피크 크기의 빈 배열을 계속 들고 있었어요. 힙 덤프에서 "거의 비어 있는 거대한 `Object[]`" 64개가 보였어요(18장).
> **해결**: 저장 후 버퍼 크기가 일정 기준(예: 1만)을 넘었으면 `clear()` 대신 새 `ArrayList`로 교체하도록 바꿨어요. 버퍼의 최대 크기도 제한해 그 이상은 즉시 저장하게 했어요.
> **교훈**: `ArrayList`의 용량은 "역대 최대"를 기억해요. 오래 사는 컬렉션은 커진 뒤 줄어들 기회를 직접 만들어 주세요.

### 🎤 면접 포인트

> [!question]- Q. `ArrayList`는 내부적으로 어떻게 동작하나요? `add`의 시간복잡도는?
> **답변 뼈대**: `ArrayList`는 `Object[]` 배열과 실제 원소 수인 `size`로 구성된 동적 배열입니다. 기본 생성자는 빈 배열을 공유하다가 첫 `add`에서 용량 10의 배열을 만들고, 배열이 가득 차면 기존 용량의 1.5배 크기로 새 배열을 만들어 `Arrays.copyOf`로 원소를 복사합니다. 그래서 대부분의 `add`는 O(1)이고 가끔 O(n)의 복사가 일어나지만, 용량이 일정 비율로 늘기 때문에 전체 복사량이 원소 수에 비례해 분할 상환 O(1)입니다. 인덱스 조회와 수정은 O(1)이고, 중간 삽입·삭제는 `System.arraycopy`로 원소를 밀고 당겨야 해서 O(n)입니다. 삭제 시 마지막 칸을 `null`로 비워 메모리 누수를 막고, 용량은 줄지 않으므로 필요하면 `trimToSize`를 씁니다.
> **꼬리 질문** → "왜 2배가 아니라 1.5배인가요?" → 성장 비율이 클수록 복사 횟수는 줄지만 비어 있는 칸이 많아져 메모리를 낭비합니다. 1.5배는 원소당 평균 복사 약 2번, 최대 낭비 약 3분의 1로 둘 사이를 절충한 값입니다. 원소 수를 미리 알면 초기 용량을 지정해 복사를 아예 없앨 수 있습니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4.1): `Growth.java`(①~⑥, `--add-opens`), `Amortized.java`(1천만 번 add, 실행마다 다름), 퀴즈 1(25개 → 용량 33), 퀴즈 2(`new ArrayList<>(List.of())` → 1 2 3 4 6), `new ArrayList<String>(10).set(0, …)` → `IndexOutOfBoundsException: Index 0 out of bounds for length 0`
- JDK 25 소스: `java.util.ArrayList`(`elementData`, `DEFAULT_CAPACITY`, 두 빈 배열 상수, `grow`, `add`, `fastRemove`, `trimToSize`, 컬렉션 생성자, `writeObject`), `jdk.internal.util.ArraysSupport`(`newLength`, `SOFT_MAX_ARRAY_LENGTH`, `hugeLength`)
- JDK-7143928(빈 `ArrayList`·`HashMap` 최적화) · JDK-6260652(`toArray`가 `Object[]`가 아닐 수 있는 문제) · Joshua Bloch, 『Effective Java』 3판 아이템 7(다 쓴 객체 참조를 해제하라)
