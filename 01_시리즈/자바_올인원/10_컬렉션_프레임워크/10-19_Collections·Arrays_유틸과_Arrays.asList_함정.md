---
id: "10-19"
title: Collections·Arrays 유틸과 Arrays.asList 함정
part: "[[10-00_컬렉션_프레임워크_지도]]"
level: 2
since: "1.2"
checked_jdk: 25
status: review
prereq: ["[[10-05_ArrayList_내부_구조]]", "[[10-17_불변_컬렉션]]", "[[03-11_배열_기초]]"]
aliases: [Collections, Arrays, Arrays.asList, 유틸리티 클래스, 고정 크기 리스트, Arrays$ArrayList, binarySearch, 이진 탐색, nCopies, frequency, disjoint, rotate, swap, shuffle, reverse, Collections.addAll, deepToString, deepEquals, mismatch, Arrays.compare, setAll, copyOfRange, 2차원 배열 fill 함정]
tags: [java/collections, level/2, interview]
---

# 10-19. Collections·Arrays 유틸과 Arrays.asList 함정 — 공구 벽의 쓸 만한 것들, 그리고 "크기만 고정된 창"

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 컬렉션 구현체들의 속을 하나씩 봤어요. 그런데 실무 코드에는 `new ArrayList<>()`만큼이나 `Collections.xxx(…)`와 `Arrays.xxx(…)`가 자주 나와요.
> **이 노트**는 이 두 **유틸리티 클래스**(정적 메서드만 모아 둔 클래스) 중 자주 쓰는 도구를 정리하고, 그중 가장 많은 사고를 내는 **`Arrays.asList`** 를 집중해서 봐요. `Arrays.asList`는 배열을 "복사한 리스트"가 아니라 **배열 위에 씌운 크기 고정 창**이라서, `add`가 안 되고 배열과 서로 값이 비치고, 기본형 배열을 넘기면 원소가 하나뿐인 리스트가 돼요. 이진 탐색의 반환값, 같은 객체로 칸을 채우는 함정까지 실험으로 확인해요.
> **다음**은 자바 1.0 시절의 컬렉션들이에요: [[10-20_레거시_컬렉션|10-20 레거시 컬렉션]]
>
> **본편** 약 25분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2

## 1. 한 문장으로, 그리고 비유

> **`Collections`는 컬렉션을, `Arrays`는 배열을 다루는 정적 도구 모음이고, 그중 `Arrays.asList(배열)`은 배열을 복사하지 않고 그 위에 `List` 모양의 창을 씌운 것이라 크기는 못 바꾸고 내용은 배열과 함께 바뀌어요.**

> [!tip] 🏭 자바 공장 비유 — 공구 벽과 진열 창
> 공장 벽에는 공구가 걸려 있어요. 뒤집개(`reverse`), 회전 테이블(`rotate`), 세는 기계(`frequency`), 찾는 돋보기(`binarySearch`)… 공구는 부품을 "가지고" 있지 않고, 부품을 가져다 대면 작업만 해 줘요(정적 메서드). 그중 `Arrays.asList`는 공구라기보다 **진열 창**이에요. 창고 선반(배열) 앞에 "목록" 모양의 유리창을 붙인 거라, 창 너머로 물건을 바꿔 끼울 수는 있지만(`set`) 선반 칸 수를 늘리거나 줄일 수는 없어요(`add`·`remove` 불가). 누가 선반에서 직접 물건을 바꾸면 창에도 그대로 보여요.
>
> **비유가 깨지는 지점**: 진짜 창이라면 아무 선반에나 붙일 수 있겠지만, `Arrays.asList`는 **객체 배열**에만 제대로 붙어요. `int[]` 같은 기본형 배열을 주면 선반 전체를 물건 **하나**로 보고 원소 한 개짜리 목록을 만들어요(3절).

## 2. 자주 쓰는 도구 한눈에

| `Collections` | 하는 일 | | `Arrays` | 하는 일 |
|---|---|---|---|---|
| `sort(list)` | 정렬(= `list.sort`) | | `sort`·`parallelSort` | 배열 정렬(10-08) |
| `reverse` | 제자리 뒤집기 | | `toString`·`deepToString` | 출력용 문자열 |
| `shuffle` | 섞기(피셔-예이츠) | | `equals`·`deepEquals` | 내용 비교 |
| `swap(list, i, j)` | 두 칸 바꾸기 | | `hashCode`·`deepHashCode` | 내용 기반 해시 |
| `rotate(list, d)` | d칸 돌리기 | | `fill`·`setAll` | 채우기·함수로 채우기 |
| `frequency(c, x)` | x의 개수 | | `copyOf`·`copyOfRange` | 복사(길이 조정) |
| `disjoint(a, b)` | 겹치는 원소가 없나 | | `binarySearch` | 정렬된 배열에서 찾기 |
| `max`·`min` | 최댓값·최솟값 | | `mismatch`·`compare`(9) | 처음 다른 칸·사전식 비교 |
| `nCopies(n, x)` | x를 n번 담은 불변 리스트 | | `asList` | 배열 위의 고정 크기 리스트 |
| `addAll(c, a, b, …)` | 여러 원소를 한 번에 넣기 | | `stream` | 배열 스트림(11장) |
| `unmodifiable*`·`synchronized*`·`checked*` | 감싸기(10-17·14-11·09-08) | | | |

실습 ⑥·⑦이 몇 가지를 돌려 본 결과예요.

```text
⑥ frequency(1)=2 disjoint=true max=5 / rotate(2) → [1, 3, 5, 1, 4] / swap(0,4) → [4, 3, 5, 1, 1] / reverse → [1, 1, 5, 3, 4] / nCopies(3,"ab") → ababab
⑦ toString [[I… vs deepToString [[1, 2], [3]] / equals(2차원)=false deepEquals=true / mismatch=2 compare=-1 / copyOfRange(a,1,3)=[2, 3] / setAll(i*i)=[0, 1, 4, 9, 16]
```

- `rotate(list, 2)`는 원소를 오른쪽으로 두 칸씩 밀고 넘친 것을 앞으로 돌려요(`[5, 1, 4, 1, 3]` → `[1, 3, 5, 1, 4]`).
- 2차원 배열에 `Arrays.toString`을 쓰면 안쪽 배열의 **주소 같은 문자열**(`[[I@…`)이 나와요. 중첩 배열은 `deepToString`·`deepEquals`예요. 1차원이라도 `==`나 `arr.equals(…)`는 내용을 비교하지 않으니(03-11) `Arrays.equals`를 써요.
- `mismatch(a, b)`는 처음으로 다른 칸 번호(같으면 -1), `compare`는 사전식 비교 결과예요(자바 9).
- `Arrays.setAll(arr, i -> i * i)`처럼 칸 번호로 값을 계산해 채울 수 있어요.

**핵심 정리** — `Collections`는 리스트 조작·집계·감싸기, `Arrays`는 배열 출력·비교·복사·검색. 중첩 배열은 `deep*`.

## 3. `Arrays.asList` — 크기만 고정된 창

```java
String[] arr = {"a", "b", "c"};
List<String> view = Arrays.asList(arr);
view.set(0, "A");          // 리스트를 고치면 배열이 바뀌고
arr[2] = "C";              // 배열을 고치면 리스트가 바뀌어요
```

```text
① 배열 [A, b, C] · 리스트 [A, b, C] / add → UnsupportedOperationException / remove → UnsupportedOperationException / 클래스 java.util.Arrays$ArrayList
```

`Arrays.asList`가 돌려주는 건 `java.util.ArrayList`가 **아니라**, 이름만 같은 `Arrays`의 내부 클래스 `Arrays$ArrayList`예요. 받은 배열을 **복사하지 않고 그대로** 필드에 들고 있어서(O(1)), 리스트와 배열이 같은 칸을 공유해요. 그래서 이런 규칙이 생겨요.

| 연산 | `Arrays.asList` | 이유 |
|---|---|---|
| `get`·`set`·`sort`·`replaceAll`·`Collections.reverse` | ✅ | 칸 안의 값만 바꿈 |
| `add`·`remove`·`clear`·`addAll` | ❌ `UnsupportedOperationException` | 배열 길이는 못 바꿈 |
| 원본 배열을 고치면 | 리스트에도 보임 | 같은 배열 |
| `null` 원소 | ✅ | 배열이 허용하니까 |

스택 트레이스에 `java.util.Arrays$ArrayList`나 `AbstractList.add`에서 난 `UnsupportedOperationException`이 보이면 십중팔구 이 창에 `add`한 거예요. 크기를 바꿀 리스트가 필요하면 **복사**하세요.

```text
⑧ 배열 0번을 99로 바꾼 뒤: asList [99, 1, 2] · new ArrayList(asList) [3, 1, 2] · List.of(배열) [3, 1, 2] / Collections.addAll → [7, 8, 9]
```

| 원하는 것 | 쓸 것 |
|---|---|
| 배열을 잠깐 리스트로 보기(복사 없이) | `Arrays.asList(arr)` |
| 크기를 바꿀 수 있는 독립 리스트 | `new ArrayList<>(Arrays.asList(arr))` |
| 바꿀 수 없는 독립 리스트 | `List.of(arr)`(`null` 불가, 10-17) |
| 기존 리스트에 여러 개 추가 | `Collections.addAll(list, a, b, c)` |

> [!warning] ⚠️ 함정: 기본형 배열을 넘기면 원소가 하나예요
> ```text
> ② Arrays.asList(int[]) 크기 1 (원소 타입 int[]) / Arrays.stream(int[]).boxed().toList() → [1, 2, 3] / Arrays.asList(Integer[]) → [1, 2, 3]
> ```
> `Arrays.asList(T... a)`의 `T`는 참조 타입이어야 해요. `int[]`를 주면 `T`가 `int`가 될 수 없으니 **`int[]` 자체가 원소 하나**인 `List<int[]>`가 돼요(09-01). 컴파일 오류도 경고도 없이 크기 1짜리 리스트가 나와서, `contains(2)`가 `false`가 되는 식으로 조용히 틀려요. 기본형 배열은 `Arrays.stream(arr).boxed().toList()`(11장)나 `IntStream`으로 다루세요. `List.of(int[])`도 같은 이유로 원소 하나예요.

> [!example]- 🔮 예측해 보기: `Arrays.asList("x", "y").removeIf(s -> s.equals("z"))`는 예외일까? (클릭해서 정답 확인)
> **정답**: 예외 없이 `false`예요. 지울 게 있으면 그때 예외예요.
> **해설**: `Arrays$ArrayList`는 `removeIf`를 따로 구현하지 않아서 `Collection`의 기본 구현을 써요. 그 구현은 반복자로 돌면서 조건에 맞는 원소가 **있을 때만** `remove()`를 부르는데, 그 `remove()`가 막혀 있어요.
> ```text
> ③ removeIf(일치 없음) → false / removeIf(일치 있음) → UnsupportedOperationException / 고칠 수 있는 복사 → [x, y, z]
> ```
> 그래서 테스트 데이터에 지울 원소가 없으면 통과하고, 운영 데이터에서 터져요. "고정 크기 리스트에 크기를 바꾸는 메서드를 부르면 데이터에 따라 터진다"고 기억하세요.

**핵심 정리** — `Arrays.asList` = 복사 없는 고정 크기 창. `set`·정렬은 되고 `add`·`remove`는 안 되며 배열과 내용을 공유. 기본형 배열은 원소 하나가 되니 스트림으로. 독립 리스트가 필요하면 복사.

## 4. 이진 탐색 — 정렬돼 있어야 하고, 반환값을 읽을 줄 알아야 해요

`Arrays.binarySearch`·`Collections.binarySearch`는 **정렬된** 배열·리스트에서 O(log n)으로 찾아요. 반환값은 찾으면 칸 번호, 없으면 **`-(넣을 자리) - 1`** 이에요.

```text
④ binarySearch(30)=2 · (25)=-3 → 넣을 자리 2 / 정렬 안 된 배열에서 (40) → -5
```

- 25가 없으니 -3이고, `-(-3) - 1 = 2`번 자리에 넣으면 정렬이 유지돼요. 그냥 `-(넣을 자리)`가 아니라 `-1`을 더 빼는 건, 넣을 자리가 0일 때도 음수(-1)가 나와 "없음"을 구별하려는 거예요.
- 정렬되지 않은 배열에서는 **있는 40도 못 찾았어요**. 예외도 없이 틀린 답을 줘요. 정렬과 이진 탐색은 **같은 비교 기준**으로 해야 해요. 비교자로 정렬했다면 `binarySearch(arr, key, comparator)`로 찾으세요.
- 같은 값이 여러 개면 그중 **아무 칸**이나 돌려줘요. 첫 번째나 마지막 칸이 필요하면 경계를 찾는 이진 탐색(lower bound·upper bound)을 직접 쓰거나, 값마다 개수를 `TreeMap<값, 개수>`로 관리하세요(10-12).

**핵심 정리** — 이진 탐색은 정렬된 데이터에만. 없으면 `-(넣을 자리) - 1`. 정렬 안 된 데이터에서는 조용히 틀린다.

## 5. 같은 객체로 여러 칸 채우기

> [!warning] ⚠️ 함정: `nCopies`·`Arrays.fill`에 가변 객체를 주면 모든 칸이 같은 객체예요
> ```text
> ⑤ nCopies(3, new ArrayList) 후 0번에 add → [[한 줄에만?], [한 줄에만?], [한 줄에만?]] / Arrays.fill(2차원, new int[3]) 후 [0][0]=7 → [[7, 0, 0], [7, 0, 0], [7, 0, 0]]
> ```
> `Collections.nCopies(3, new ArrayList<>())`는 `new ArrayList<>()`를 **한 번** 실행해 그 참조 하나를 세 칸에 담아요. `Arrays.fill(grid, new int[3])`도 같은 배열 하나를 세 행에 넣어요. 그래서 한 칸을 고치면 모든 칸이 바뀌어요. 칸마다 새 객체가 필요하면 `Arrays.setAll(grid, i -> new int[3])`, `Stream.generate(ArrayList::new).limit(3).toList()`처럼 **만드는 함수**를 주세요. 2차원 배열은 처음부터 `new int[3][3]`으로 만들면 행마다 다른 배열이에요(03-11).

**핵심 정리** — `nCopies`·`fill`은 같은 참조를 복제한다. 칸마다 새 객체는 `setAll`·`Stream.generate`로.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `Collections` = 리스트 도구(`reverse`·`shuffle`·`rotate`·`swap`·`frequency`·`max`·`nCopies`·`addAll`·감싸기)
> 2. `Arrays` = 배열 도구(`toString`·`equals`·`fill`·`setAll`·`copyOf`·`binarySearch`·`mismatch`·`compare`). 중첩 배열은 `deep*`
> 3. `Arrays.asList` = 복사 없는 **고정 크기 창**: `set`·`sort`는 ✅, `add`·`remove`는 ❌, 배열과 내용 공유
> 4. `Arrays.asList(int[])`는 원소 하나짜리 `List<int[]>` → `Arrays.stream(arr).boxed().toList()`
> 5. 고정 크기 리스트의 `removeIf`는 지울 게 있을 때만 터짐 → 데이터에 따라 실패
> 6. `binarySearch`: 정렬 필수, 없으면 `-(넣을 자리) - 1`, 같은 기준(비교자)으로
> 7. `nCopies`·`Arrays.fill`에 가변 객체 → 모든 칸이 같은 객체. 칸마다 새로는 `setAll`

## 7. ✅ 스스로 설명해 보기

- [ ] `Arrays.asList`가 `java.util.ArrayList`와 무엇이 다른지, 왜 `add`가 안 되는지 말할 수 있다
- [ ] `Arrays.asList(new int[]{1, 2, 3}).size()`가 1인 이유를 제네릭으로 설명할 수 있다
- [ ] 배열을 독립적이고 크기를 바꿀 수 있는 리스트로 바꾸는 코드를 쓸 수 있다
- [ ] `binarySearch`가 음수를 돌려줄 때 넣을 자리를 계산할 수 있다
- [ ] `Arrays.fill(grid, new int[3])`가 왜 버그인지 설명할 수 있다

> [!example]- 🧩 퀴즈 1: 출력은? (클릭해서 정답 확인)
> ```java
> String[] a = {"x", "y", "z"};
> List<String> l = Arrays.asList(a);
> Collections.reverse(l);
> System.out.println(Arrays.toString(a) + " " + l.size());
> ```
> **정답**: `[z, y, x] 3`
> **해설**: `Collections.reverse`는 원소를 `set`으로 맞바꿔 뒤집어요. 크기를 바꾸지 않으니 고정 크기 리스트에서도 돼요. 그리고 `l`은 배열 `a` 위의 창이라 뒤집힌 결과가 **배열에도** 그대로 반영돼요.

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> int[] b = {1, 3, 5, 7};
> System.out.println(Arrays.binarySearch(b, 5) + " " + Arrays.binarySearch(b, 4) + " " + Arrays.binarySearch(b, 9));
> ```
> **정답**: `2 -3 -5`
> **해설**: 5는 2번 칸에 있어요. 4는 없고, 넣을 자리는 2번(3과 5 사이)이라 `-(2) - 1 = -3`이에요. 9도 없고, 넣을 자리는 맨 끝인 4번이라 `-(4) - 1 = -5`예요. 넣을 자리를 되살리려면 `-(결과) - 1`이에요.

> [!success] ➡️ 다음 노트
> [[10-20_레거시_컬렉션|10-20 레거시 컬렉션]] — `Vector`·`Hashtable`·`Stack`·`Enumeration`은 왜 아직 JDK에 있고, 왜 새 코드에 쓰지 말라고 할까요? 레거시 API를 만났을 때 다루는 법을 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`Arrays$ArrayList`의 정체, 리스트 종류에 따라 알고리즘을 바꾸는 문턱값, 피셔-예이츠 섞기, `rotate`의 두 방법) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/10-19/` (`UtilDemo.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/10-19
> javac -d out UtilDemo.java && java -cp out UtilDemo      # ①~⑧
> ```
> **변형 과제**
> 1. ①에서 `view.sort(Comparator.reverseOrder())`를 해 보세요. 예외가 나나요? 배열은 어떻게 되나요?
> 2. ⑤의 `nCopies`를 `Stream.generate(ArrayList::new).limit(3).toList()`로 바꿔 다시 실행해 보세요.
> 3. `Arrays.asList(1, 2, 3).toArray()`와 `new ArrayList<>(List.of(1, 2, 3)).toArray()`의 실제 배열 타입(`getClass()`)을 출력해 보세요.

### 🔬 내부 동작

#### `Arrays$ArrayList`의 정체

```java
@SafeVarargs @SuppressWarnings("varargs")
public static <T> List<T> asList(T... a) { return new ArrayList<>(a); }   // ← Arrays 안의 private static class ArrayList

private static class ArrayList<E> extends AbstractList<E> implements RandomAccess, java.io.Serializable {
    private final E[] a;                          // 받은 배열을 그대로(복사 없이)
    ArrayList(E[] array) { a = Objects.requireNonNull(array); }
    public E set(int index, E element) { E oldValue = a[index]; a[index] = element; return oldValue; }
    …
}
```

`AbstractList`를 상속해 `get`·`set`·`size`와 몇몇 읽기·제자리 연산(`indexOf`·`sort`·`replaceAll` 등)만 재정의하고, `add`·`remove`는 재정의하지 않아서 `AbstractList`의 기본 구현인 "`UnsupportedOperationException` 던지기"가 그대로 남아요. 필드가 `final E[] a`라 배열을 갈아 끼울 수도 없어요. 가변 인자 메서드라서 `Arrays.asList(1, 2, 3)`처럼 쓰면 컴파일러가 만든 배열을 감싸요(03-15). `@SafeVarargs`가 붙은 이유는 09-08에서 봤어요. 자바 9부터는 `toArray()`가 원래 배열 타입(`String[]` 등)이 아니라 언제나 `Object[]`를 돌려줘요(JDK-6260652, 10-05).

#### 리스트 종류에 따라 알고리즘을 바꿔요

`Collections`의 알고리즘은 리스트가 `RandomAccess`(인덱스 접근이 빠름, 10-01)인지, 크기가 얼마인지 보고 방법을 골라요. JDK 25 소스의 문턱값이에요.

```java
private static final int BINARYSEARCH_THRESHOLD   = 5000;
private static final int REVERSE_THRESHOLD        =   18;
private static final int SHUFFLE_THRESHOLD        =    5;
private static final int ROTATE_THRESHOLD         =  100;
…
```

예를 들어 `binarySearch`는 `RandomAccess`이거나 5,000개 미만이면 `get(mid)`로 찾고, 아니면(큰 `LinkedList`) **반복자를 앞뒤로 움직이며** 찾아요. 비교는 O(log n)번이지만 이동은 O(n)이라, 큰 연결 리스트에서 이진 탐색을 하는 건 별 이득이 없어요(10-06). `shuffle`은 큰 비-`RandomAccess` 리스트면 배열로 꺼내 섞은 뒤 다시 써 넣어요.

#### 섞기는 피셔-예이츠

`shuffle`은 뒤에서부터 각 칸을 "앞쪽 아직 안 정한 칸들 중 무작위 하나"와 바꾸는 **피셔-예이츠**(Fisher–Yates) 방식이라, 모든 순열이 같은 확률로 나오고 O(n)이에요. "각 칸을 전체 중 아무 칸과 바꾸기"는 비슷해 보여도 순열 확률이 고르지 않은 흔한 잘못이에요. 무작위 원천은 `shuffle(list, rnd)`로 줄 수 있고, 자바 21부터는 `RandomGenerator`를 받는 오버로드도 생겼어요. 보안이 걸린 섞기(추첨, 카드 게임 등)라면 `SecureRandom`을 주세요(07-14).

#### `rotate`의 두 방법

`RandomAccess`이거나 100개 미만이면 원소를 제자리로 하나씩 옮겨 가는 **순환 이동**(cycle)을 써요. 큰 연결 리스트면 "앞 토막 뒤집기 → 뒤 토막 뒤집기 → 전체 뒤집기"의 **세 번 뒤집기**로 해요. `Collections.rotate(list.subList(i, j + 1), -1)`처럼 서브리스트에 쓰면 "i번 원소를 j번 자리로 옮기기" 같은 일을 한 줄로 할 수 있어요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.2 | `Collections`·`Arrays`, `Arrays.asList`·`sort`·`binarySearch`·`fill`, `Collections.reverse`·`shuffle`·`nCopies` | `@since 1.2` |
| 1.4 | `Collections.rotate`·`swap`·`indexOfSubList` | `@since 1.4` |
| 5 | `Arrays.toString`·`deepToString`·`deepEquals`·`hashCode`, `Collections.frequency`·`disjoint`·`addAll`, `asList`가 가변 인자로 | `@since 1.5` |
| 6 | `Arrays.copyOf`·`copyOfRange` | `@since 1.6` |
| 8 | `Arrays.setAll`·`parallelSort`·`stream` | `@since 1.8` |
| 9 | `Arrays.mismatch`·`compare`·범위 `equals`, `Arrays.asList().toArray()`가 `Object[]` | `@since 9`, JDK-6260652 |
| 21 | `Collections.shuffle(list, RandomGenerator)` | `@since 21` |

### 🔁 다른 언어로 치면

- **Python**: 리스트 메서드와 내장 함수가 이 일을 해요. `reversed`·`random.shuffle`·`list.count(x)`·`bisect.bisect_left`(이진 탐색, 넣을 자리를 그대로 돌려줘요). `[[]] * 3`이 이 노트 5절과 똑같은 함정이에요(세 칸이 같은 리스트).
- **C++**: `<algorithm>`의 `std::reverse`·`std::rotate`·`std::shuffle`·`std::lower_bound`가 반복자 범위에 작동해요. 자바의 "정적 도구 모음"과 같은 발상이에요.
- **C#**: `Array.Sort`·`Array.BinarySearch`(없으면 넣을 자리의 비트 보수 `~index`를 돌려줘요. 자바의 `-(넣을 자리) - 1`과 같은 값이에요)와 LINQ.
- **Kotlin**: `arrayOf(…).asList()`가 자바 `Arrays.asList`와 같은 "창"이고, `toList()`·`toMutableList()`가 복사예요. `IntArray.asList()`는 기본형 배열도 제대로 감싸 줘요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`Arrays.asList`는 `ArrayList`를 만들어 준다"
> **사실**: 이름이 같은 `Arrays`의 **내부** 클래스예요(🔬). `instanceof java.util.ArrayList`는 `false`이고, 크기가 고정돼 있어요. `ArrayList`가 필요하면 `new ArrayList<>(Arrays.asList(…))`예요.

> [!bug] 🙅 흔한 오해: "`Arrays.asList`는 불변 리스트다"
> **사실**: **크기만** 고정이에요. `set`·`sort`·`replaceAll`은 되고, 원본 배열이 바뀌면 같이 바뀌어요. 진짜 불변은 `List.of`(10-17)예요.

> [!bug] 🙅 흔한 오해: "`Collections.sort`와 `list.sort`는 다르다"
> **사실**: 자바 8부터 `Collections.sort(list)`는 `list.sort(null)`을 부를 뿐이에요. `ArrayList.sort`는 내부 배열을 직접 정렬하고, 다른 리스트는 배열로 꺼내 정렬한 뒤 다시 써 넣어요(10-08).

### 🏭 20년차 실무 노트

- **API에서 `Arrays.asList` 결과를 그대로 반환하지 마세요.** 받는 쪽은 `List`라 `add`가 될 거라 믿어요. 반환값은 `List.of`(불변임이 명확)나 `new ArrayList<>(…)`(가변임이 명확)로 정하세요.
- **테스트 픽스처의 `Arrays.asList`를 조심하세요.** 테스트에서 `Arrays.asList(…)`로 만든 리스트를 서비스에 넘기면, 서비스가 리스트에 `add`하는 경로에서 테스트만 실패하거나, 반대로 서비스가 `removeIf`로 지울 게 없는 테스트 데이터에서는 통과하다 운영에서 터져요(3절 🔮). 테스트 데이터도 운영과 같은 종류의 리스트로 만드세요.
- **`Arrays.toString`을 로그에 쓰세요.** 배열을 그냥 문자열에 더하면 `[I@1b6d3586` 같은 값이 찍혀요. 로그·예외 메시지에 배열을 넣을 땐 `Arrays.toString`(중첩이면 `deepToString`)이에요.

> [!danger] 🔥 실무 사고 — "특정 고객사의 주문만 저장이 안 돼요"
> **증상**: 주문 저장 API가 대부분 정상인데, 한 고객사의 주문만 `UnsupportedOperationException`으로 실패했어요. 로그의 스택 트레이스는 `AbstractList.add`를 거쳐 `Arrays$ArrayList`에서 끝났어요.
> **원인**: 주문 항목 목록을 만드는 공통 코드가 `Arrays.asList(items)`로 리스트를 만들어 넘겼어요. 대부분의 고객사는 그대로 저장됐지만, 그 고객사는 "사은품 자동 추가" 설정이 켜져 있어서 저장 직전에 `orderItems.add(gift)`를 불렀어요. 고정 크기 창에 `add`한 거예요. 그 설정을 켠 테스트는 없었어요.
> **해결**: 공통 코드를 `new ArrayList<>(List.of(items))`로 바꿔 가변 리스트임을 분명히 했어요. 그리고 "리스트를 받아 고치는" 메서드들은 받은 리스트를 고치지 않고 새 리스트를 만들어 돌려주도록 정리했어요.
> **교훈**: `List` 타입만 보고는 그 리스트가 `add`를 받는지 알 수 없어요. 가변성이 중요하면 만드는 쪽이 종류를 분명히 정하고, 받는 쪽은 받은 컬렉션을 고치지 않는 편이 안전해요.

### 🎤 면접 포인트

> [!question]- Q. `Arrays.asList`로 만든 리스트에 `add`하면 어떻게 되나요? 이유는?
> **답변 뼈대**: `UnsupportedOperationException`이 납니다. `Arrays.asList`는 `java.util.ArrayList`가 아니라 `Arrays`의 내부 클래스로, 받은 배열을 복사하지 않고 그대로 감싼 고정 크기 리스트이기 때문입니다. 그래서 `set`이나 정렬처럼 크기를 바꾸지 않는 연산은 되고, 리스트와 원본 배열이 같은 저장소를 공유해 한쪽 변경이 다른 쪽에 보입니다. 또 `int[]` 같은 기본형 배열을 넘기면 제네릭 타입 `T`가 기본형이 될 수 없어서 배열 전체가 원소 하나인 `List<int[]>`가 됩니다. 크기를 바꿀 리스트가 필요하면 `new ArrayList<>(Arrays.asList(arr))`, 불변 리스트면 `List.of(arr)`, 기본형 배열이면 `Arrays.stream(arr).boxed().toList()`를 씁니다.
> **꼬리 질문** → "`Collections.binarySearch`가 음수를 돌려주면?" → 찾는 값이 없다는 뜻이고, 값은 `-(넣을 자리) - 1`입니다. 그래서 `-(결과) - 1`이 정렬을 유지하며 넣을 위치입니다. 정렬되지 않은 리스트에서는 결과가 정의되지 않습니다.

### 🔗 근거

- 실행 확인(JDK 25): `UtilDemo.java`(①~⑧), 퀴즈 1(`[z, y, x] 3`), 퀴즈 2(`2 -3 -5`), `Arrays.asList(1, 2, 3).replaceAll(…)`·`sort(null)` 정상 동작
- JDK 25 소스: `java.util.Arrays`(`asList`, 내부 `private static class ArrayList`의 `final E[] a`·`set`, `mismatch`·`compare` `@since 9`), `java.util.Collections`(`BINARYSEARCH_THRESHOLD = 5000` 등 문턱값, `binarySearch`의 `RandomAccess` 분기, `shuffle`의 피셔-예이츠 설명, `shuffle(List, RandomGenerator)` `@since 21`, `rotate`의 `rotate1`·`rotate2`)
- Joshua Bloch, 『Effective Java』 3판 아이템 28(배열보다는 리스트를 사용하라)
