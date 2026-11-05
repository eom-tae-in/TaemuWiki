---
id: "03-12"
title: 다차원 배열과 Arrays 유틸
part: "[[03-00_기본_문법_지도]]"
level: 2
since: ""
checked_jdk: 25
status: review
prereq: ["[[03-11_배열_기초]]"]
aliases: [다차원 배열, 2차원 배열, 배열의 배열, 가변 배열, jagged array, 얕은 복사, 깊은 복사, Arrays, Arrays.toString, deepToString, Arrays.sort, binarySearch, Arrays.equals, deepEquals, Arrays.fill, setAll, Arrays.asList, System.arraycopy, copyOf, 듀얼 피벗 퀵소트, TimSort, Comparison method violates its general contract]
tags: [java/basics, level/2]
---

# 03-12. 다차원 배열과 Arrays 유틸 — 배열의 배열, 그리고 배열 도구 상자

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 배열이 힙의 객체이고, 배열 변수에는 위치(참조)가 들어 있다는 걸 봤어요([[03-11_배열_기초|03-11]]).
> **이 노트**에서는 그 그림을 한 단계 넓혀 **2차원 배열이 사실은 "배열의 배열"** 이라는 것, 그래서 행마다 길이가 달라도 되고(가변 배열) 복사할 땐 얕은/깊은 복사를 구분해야 한다는 것을 봐요. 그리고 출력·복사·비교·정렬·검색·채우기를 해 주는 **`java.util.Arrays`** 를 정리해요. 정렬 알고리즘이 무엇인지, `Arrays.asList`의 함정까지요.
> **다음**에는 코드를 이름 붙인 단위로 묶는 메서드로 넘어가요: [[03-13_메서드_기초|03-13 메서드 기초]]
>
> **본편** 약 17분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2

## 1. 한 문장으로, 그리고 비유

> **자바의 2차원 배열은 "배열의 위치를 담은 배열"이에요. 그래서 행마다 다른 길이를 가질 수 있고, `clone()`은 바깥 배열만 복사해요(얕은 복사). 배열을 출력·비교·정렬·검색·복사할 땐 직접 반복문을 쓰기보다 `Arrays`의 메서드를 써요.**

> [!tip] 🏭 자바 공장 비유 — 사물함 줄의 목록표
> 1차원 배열이 "사물함 한 줄"이라면, 2차원 배열은 **"사물함 줄들의 위치를 적은 목록표"** 예요. 목록표 1번 칸에는 1번 줄 사물함의 위치, 2번 칸에는 2번 줄의 위치가 적혀 있어요. 그래서 줄마다 칸 수가 달라도 괜찮아요.
> 목록표를 복사(`clone()`)하면 **목록표만** 새로 생기고, 거기 적힌 사물함 줄들은 원래 것 그대로예요. 사물함까지 새로 만들려면 줄마다 따로 복사해야 해요.
>
> **비유가 깨지는 지점**: C의 2차원 배열은 진짜로 **하나의 큰 격자**(모든 칸이 한 덩어리로 이어짐)인데, 자바는 그렇지 않아요. 줄들이 힙의 서로 다른 곳에 있을 수 있어요. 그래서 열 방향으로 훑으면 캐시 효율이 크게 떨어져요(01-02에서 잰 행/열 순회 차이).

## 2. 왜 필요할까 — 직접 짜면 버그, 도구를 쓰면 한 줄

배열을 다루는 일은 늘 비슷해요. 내용 출력, 같은지 비교, 정렬, 값 찾기, 복사, 채우기. 이걸 매번 `for`문으로 직접 짜면 하나 차이 실수가 나고(03-10), 정렬 같은 건 직접 짜면 느리고 틀리기 쉬워요. `java.util.Arrays`에는 이 모든 게 **잘 검증되고 최적화된** 메서드로 들어 있어요. 그리고 2차원 배열은 1차원의 "위치 복사" 함정(03-11)이 **한 겹 더** 숨어 있어서, 구조를 정확히 알아야 안전해요.

## 3. 2차원 배열 = 배열의 배열

```java
int[][] grid = new int[3][4];     // 3행 4열, 모두 0
grid[1][2] = 7;                   // 1행 2열
int rows = grid.length;           // 3  (바깥 배열의 길이 = 행 수)
int cols = grid[0].length;        // 4  (0번 행 배열의 길이)
```

메모리에서는 이렇게 생겼어요.

```text
스택                힙
grid ● ──────▶ [ ● | ● | ● ]          ← 바깥 배열: int[] 세 개의 "위치"를 담음 (int[][])
                 │   │   └──▶ [0, 0, 0, 0]     ← 2번 행 (int[])
                 │   └──────▶ [0, 0, 7, 0]     ← 1번 행
                 └──────────▶ [0, 0, 0, 0]     ← 0번 행
```

그래서 `Arrays.toString(grid)`는 행 배열들의 위치를 찍어 `[[I@…, [I@…, [I@…]`처럼 나오고, 안까지 찍으려면 **`Arrays.deepToString(grid)`** 를 써요(`[[0, 0, 0, 0], [0, 0, 7, 0], [0, 0, 0, 0]]`).

### 가변 배열 — 행마다 길이가 달라도 돼요

```java
int[][] triangle = new int[4][];        // 행 수만 정하고, 행 배열은 아직 없음(null)
for (int r = 0; r < 4; r++) {
    triangle[r] = new int[r + 1];       // r번 행은 칸 r+1개
}
// 파스칼 삼각형 → [[1], [1, 1], [1, 2, 1], [1, 3, 3, 1]]
```

`new int[4][]`처럼 **뒤 크기를 비워 두면** 바깥 배열만 만들어지고 칸은 `null`이에요. 그래서 2차원 배열을 다룰 땐 열 수를 `grid[0].length`로 가정하지 말고 **행마다 `grid[r].length`** 를 쓰는 게 안전해요.

> [!example]- 🔮 예측해 보기: `int[][] grid = new int[1000][1000];`은 객체를 몇 개 만들까요? (생각한 뒤 펼치기)
> **1,001개**예요. 바깥 배열 1개 + 행 배열 1,000개. 각 행 배열마다 머리말(16바이트, 03-11)이 붙고, 바깥 배열에는 위치 1,000개가 들어가요. 그리고 행 배열들이 메모리에 반드시 붙어 있다는 보장도 없어요. 그래서 성능이 아주 중요한 수치 계산은 2차원 배열 대신 **1차원 배열 하나**(`new int[1000 * 1000]`)를 쓰고 `grid[r * 1000 + c]`로 계산하기도 해요. 칸이 한 덩어리로 이어져서 캐시 효율이 좋아요.

## 4. 복사 — 얕은 복사와 깊은 복사

```java
int[][] shallow = grid.clone();     // 바깥 배열만 복사: 행 배열은 공유!
shallow[1][2] = 99;                 // → grid[1][2]도 99

int[][] deep = new int[grid.length][];
for (int r = 0; r < grid.length; r++) {
    deep[r] = grid[r].clone();      // 행마다 새로 복사
}
deep[1][2] = 0;                     // → grid는 그대로
```

| 복사 | 무엇이 새로 생기나 | 원본과 공유하는 것 |
|---|---|---|
| `b = a` | 아무것도(위치만 복사) | 전부 |
| **얕은 복사** `a.clone()`, `Arrays.copyOf` | 바깥 배열 | 칸에 든 **위치가 가리키는 것**(행 배열, 객체) |
| **깊은 복사** | 바깥 + 안쪽까지 전부 | 없음 |

기본형 1차원 배열(`int[]`)은 칸에 값이 직접 있으니 얕은 복사가 곧 깊은 복사예요. **2차원 배열과 객체 배열**에서만 차이가 나요.

### 복사 도구

```java
Arrays.copyOf(src, 7)            // 길이 7짜리 새 배열 (모자란 칸은 기본값) → [1, 2, 3, 4, 5, 0, 0]
Arrays.copyOfRange(src, 1, 4)    // [1, 4) 구간 → [2, 3, 4]
System.arraycopy(src, 0, dst, 1, 4)   // 이미 있는 배열 dst에 덮어쓰기 (겹쳐도 안전)
```

`System.arraycopy`는 같은 배열 안에서 **겹치는 구간**을 옮겨도 올바르게 복사해 줘요(실습: `[1,2,3,4,5]` → `[1,1,2,3,4]`). `ArrayList`가 중간에 원소를 끼워 넣거나 지울 때 속에서 쓰는 게 바로 이거예요.

## 5. 비교·정렬·검색·채우기

### 비교

| 메서드 | 하는 일 |
|---|---|
| `a == b` | 같은 배열인가(위치) |
| `Arrays.equals(a, b)` | 길이와 각 칸이 같은가 |
| `Arrays.deepEquals(g1, g2)` | 2차원 이상: 안쪽 배열 내용까지 |
| `Arrays.mismatch(a, b)` (9+) | 처음 다른 인덱스(같으면 -1) |
| `Arrays.compare(a, b)` (9+) | 사전 순 비교(음수·0·양수) |

2차원 배열에 `Arrays.equals`를 쓰면 행 배열들의 **위치**를 비교해서, 내용이 같아도 `false`예요(실습). 2차원 이상은 `deepEquals`.

### 정렬과 검색

```java
int[] nums = {5, 3, 9, 1, 7};
Arrays.sort(nums);                          // [1, 3, 5, 7, 9]
Arrays.binarySearch(nums, 7);               // 3
Arrays.binarySearch(nums, 4);               // -3  ← 없으면 -(넣을 자리) - 1

Integer[] boxed = {5, 3, 9, 1, 7};
Arrays.sort(boxed, Comparator.reverseOrder());   // [9, 7, 5, 3, 1]
```

- `binarySearch`는 **정렬된 배열에서만** 맞는 답을 줘요. 정렬 안 된 배열에 쓰면 엉뚱한 값이 나와도 오류가 없어요. 못 찾으면 음수인데, `-(결과) - 1`이 "넣어야 할 자리"예요(-3 → 2번 자리에 4를 넣으면 정렬이 유지돼요).
- **역순 정렬**처럼 비교 기준을 바꾸는 `Comparator`는 **객체 배열**에만 돼요. `int[]`를 역순으로 하려면 정렬한 뒤 뒤집거나, `Integer[]`로 바꾸거나, 스트림을 써요.
- `String` 정렬은 **문자 코드 순**이라 대문자가 소문자보다, 영어가 한글보다 앞에 와요(`[Apple, banana, 바나나, 사과]`). 사람이 기대하는 가나다순·대소문자 무시 정렬은 `Collator`나 `String.CASE_INSENSITIVE_ORDER`를 써요 → [[07-16_Locale과_국제화|07-16 Locale과 국제화]]

### 채우기

```java
Arrays.fill(arr, -1);              // 모든 칸을 -1로
Arrays.setAll(arr, i -> i * i);    // (8+) 인덱스로 계산: [0, 1, 4, 9, 16]
```

> [!warning] ⚠️ 함정: `Arrays.fill(grid, row)`는 같은 행을 공유해요
> 2차원 배열의 모든 행을 같은 내용으로 채우겠다고 `Arrays.fill(grid, new int[4])`라고 쓰면, **행 배열 하나**의 위치가 모든 칸에 들어가요. 한 행을 바꾸면 모든 행이 바뀌어요. 행마다 새 배열을 만들려면 반복문이나 `Arrays.setAll(grid, i -> new int[4])`를 써요.

## 6. `Arrays.asList`의 두 함정

배열을 `List`로 바꿀 때 `Arrays.asList`를 많이 써요. 그런데 결과는 평범한 `ArrayList`가 아니에요.

```java
String[] arr = {"가", "나", "다"};
List<String> view = Arrays.asList(arr);
view.set(0, "A");        // ✅ 원본 배열도 바뀜 → arr = [A, 나, 다]
view.add("라");          // 💥 UnsupportedOperationException
```

**① 배열을 보여 주는 창(view)이에요.** 새 리스트가 아니라 원본 배열 위에 씌운 `List` 모양의 창이라, `set`은 배열에 그대로 반영되고, 길이를 바꾸는 `add`·`remove`는 안 돼요. 독립적인 리스트가 필요하면 `new ArrayList<>(Arrays.asList(arr))`이나 `List.of(...)`(불변)을 써요.

**② 기본형 배열은 원소가 하나인 리스트가 돼요.**

```java
int[] prim = {1, 2, 3};
List<int[]> oops = Arrays.asList(prim);     // List<Integer>가 아니라 List<int[]>!  size() = 1
List<Integer> ok = Arrays.stream(prim).boxed().toList();   // [1, 2, 3]
```

`asList`는 가변 인자(`T...`)를 받는데, 제네릭 `T`는 기본형이 될 수 없어서 `int[]` **배열 하나**를 원소 하나로 받아요 → [[03-15_오버로딩과_가변인자|03-15 오버로딩과 가변인자]], [[09-07_제네릭의_한계와_우회|09-07 제네릭의 한계와 우회]]

**핵심 정리** — 출력은 `toString`/`deepToString`, 비교는 `equals`/`deepEquals`, 정렬은 `sort`, 검색은 정렬 후 `binarySearch`, 복사는 `copyOf`/`arraycopy`. `asList`는 **배열 위의 창**이고, 기본형 배열에는 쓰지 마세요.

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. **2차원 배열 = 배열의 배열**: 바깥 배열 칸에 행 배열의 위치. 행 수 `g.length`, 열 수 `g[r].length`
> 2. **가변 배열**: `new int[n][]` 후 행마다 다른 길이. 행끼리 메모리가 이어져 있다는 보장 없음
> 3. **얕은 복사**(`clone`, `copyOf`)는 바깥만 새로, 안쪽은 공유. 2차원·객체 배열은 **깊은 복사**를 직접
> 4. 출력 `toString`/**`deepToString`**, 비교 `equals`/**`deepEquals`**, `mismatch`·`compare`(9+)
> 5. `sort`(기본형: 듀얼 피벗 퀵소트 계열, 객체: TimSort·안정), `Comparator`는 객체 배열만
> 6. **`binarySearch`는 정렬된 배열에서만**, 없으면 `-(넣을 자리) - 1`
> 7. `fill`, `setAll`(8+), `System.arraycopy`(겹쳐도 안전)
> 8. **`Arrays.asList`** = 배열 위의 창(`set` 반영, `add` 불가), `int[]`는 원소 1개 리스트가 됨

## 8. ✅ 스스로 설명해 보기

- [ ] 2차원 배열의 메모리 구조를 그림으로 그리고, 가변 배열이 가능한 이유를 말할 수 있다
- [ ] 2차원 배열에서 `clone()`이 왜 얕은 복사인지 설명하고 깊은 복사 코드를 쓸 수 있다
- [ ] `Arrays.equals`와 `deepEquals`를 언제 쓰는지 말할 수 있다
- [ ] `binarySearch`의 음수 결과를 해석할 수 있다
- [ ] `Arrays.asList`의 두 함정을 말할 수 있다

> [!example]- 🧩 퀴즈 1: 게임 보드를 되돌리기(undo) 위해 `int[][] saved = board.clone();`으로 저장해 뒀어요. 그다음 `board[2][3] = 1`로 수를 두고, 되돌리려고 `board = saved;`를 했더니 수가 그대로 남아 있어요. 왜일까요? (클릭해서 정답 확인)
> **정답**: `clone()`이 **얕은 복사**라서 `saved`와 `board`가 **같은 행 배열들**을 공유했어요. `board[2][3] = 1`은 공유된 2번 행을 바꿨으니 `saved[2][3]`도 1이에요.
> **해설**: 저장할 땐 행마다 복사하는 깊은 복사가 필요해요(`for (r…) saved[r] = board[r].clone();`). 이런 "되돌리기" 버그는 테스트에서 잘 안 보이다가 실제 사용에서 드러나요.

> [!example]- 🧩 퀴즈 2: `int[] data = {40, 10, 30, 20};`에서 `Arrays.binarySearch(data, 30)`의 결과는 믿을 수 있을까요? (클릭해서 정답 확인)
> **정답**: **믿을 수 없어요.** 정렬되지 않은 배열이라 결과가 **정해져 있지 않아요**(명세: "정렬되지 않았으면 결과는 정의되지 않음").
> **해설**: 이진 탐색은 "가운데 값보다 크면 오른쪽 절반만 본다"는 가정 위에 있어서, 정렬이 안 돼 있으면 있는 값도 못 찾거나 엉뚱한 위치를 줘요. 예외도 나지 않아요. 먼저 `Arrays.sort(data)`를 하거나, 한 번만 찾는다면 그냥 처음부터 훑는 게 맞아요(O(n)이지만 정렬은 O(n log n)이니까요).

> [!success] ➡️ 다음 노트
> [[03-13_메서드_기초|03-13 메서드 기초]] — 지금까지 `main` 안에 모든 코드를 썼어요. 이제 코드를 이름 붙인 단위로 묶어 다시 쓰는 메서드를 정의하고, 매개변수와 반환을 정확히 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작 → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/03-12/ArraysUtil.java`

> [!todo] 🛠️ 실습 1 — 다차원 배열과 Arrays 전부
> ```bash
> cd _examples/03-12
> java ArraysUtil.java
> ```
> `toString` vs `deepToString`, 파스칼 삼각형(가변 배열), 얕은/깊은 복사, 복사 도구 셋, 비교 다섯 가지, 정렬·검색, 채우기, `asList`의 함정까지 한 번에 나와요.

> [!todo] 🛠️ 실습 2 — 행 순회 vs 열 순회 다시 보기
> 01-02의 실습 `RowVsColumn.java`(행/열 순회 속도 비교)를 다시 실행해 보세요. 2차원 배열이 "배열의 배열"이라는 걸 알고 나면, 열 방향 순회가 왜 매번 **다른 행 배열로 점프**해서 느린지 그림이 그려져요 → [[01-02_CPU·메모리·저장장치|01-02]]

### 🔬 내부 동작

#### `Arrays.sort`의 알고리즘

| 대상 | 알고리즘(JDK 25) | 안정 정렬? |
|---|---|---|
| 기본형 배열(`int[]` 등) | **듀얼 피벗 퀵소트**(Yaroslavskiy·Bentley·Bloch) + 작은 구간은 삽입 정렬, 이미 정렬된 구간(run)은 병합, 재귀가 너무 깊어지면 **힙 정렬**로 전환, `byte`·`char` 등은 계수 정렬도 | 상관없음(같은 값은 구별 불가) |
| 객체 배열(`Integer[]`, `String[]` …) | **TimSort**(병합 정렬 + 삽입 정렬, 이미 정렬된 run을 활용) | **안정** — 같은 값의 원래 순서 유지 |

기본형은 같은 값끼리 구별할 방법이 없어서 안정성이 필요 없고, 그래서 평균적으로 더 빠른 퀵소트 계열을 써요. 객체는 "이름순으로 정렬한 다음 나이순으로 다시 정렬" 같은 일이 흔해서, 같은 나이끼리 이름순이 유지되는 **안정 정렬**이 중요해요. JDK 소스의 `DualPivotQuicksort`는 재귀 깊이가 한도를 넘으면 힙 정렬로 바꿔서, 퀵소트의 최악 O(n²)을 피하고 **항상 O(n log n)** 을 보장해요. `Arrays.parallelSort`(8+)는 큰 배열을 나눠 여러 코어에서 정렬해요 → [[10-08_정렬_알고리즘_내부|10-08 정렬 알고리즘 내부]]

#### TimSort가 던지는 예외 하나

TimSort는 비교 결과가 **일관된다고 가정**하고 최적화해요. 비교 함수가 `compare(a, b) > 0`인데 `compare(b, a) > 0`처럼 모순되면, 정렬 도중에 이렇게 터질 수 있어요.

```text
java.lang.IllegalArgumentException: Comparison method violates its general contract!
```

자바 6까지 쓰던 병합 정렬은 이런 비교 함수에도 조용히 "어떤 결과"를 냈는데, 자바 7에서 TimSort로 바뀌며 **모순을 발견하면 예외**를 던지게 됐어요. 그래서 자바 7로 올리자마자 이 예외가 쏟아진 회사가 많았어요(🔥 실무 사고).

#### 복사·비교는 하드웨어가 해요

`System.arraycopy`는 자바 코드가 아니라 **네이티브 메서드**이고, HotSpot은 이걸 인트린식으로 바꿔 CPU의 대량 복사 명령(SIMD)으로 처리해요. `Arrays.equals`·`mismatch`도 JDK 내부의 `ArraysSupport.vectorizedMismatch`를 써서 **여러 바이트를 한 번에** 비교해요. 그래서 `for`문으로 직접 비교하는 것보다 빠른 경우가 많아요. 표준 도구를 써야 하는 또 하나의 이유예요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | 다차원 배열(배열의 배열), `System.arraycopy` | |
| 1.2 | `java.util.Arrays`(`sort`, `binarySearch`, `equals`, `fill`, `asList`) | |
| 5 | `toString`, `deepToString`, `deepEquals`, `hashCode` | |
| 6 | `copyOf`, `copyOfRange` | |
| 7 | 기본형 정렬 → **듀얼 피벗 퀵소트**, 객체 정렬 → **TimSort**(모순된 비교 함수에 예외) | |
| 8 | `parallelSort`, `setAll`, `parallelPrefix`, `Arrays.stream` | |
| 9 | `mismatch`, `compare`, 범위 지정 `equals` | |
| 14 | 듀얼 피벗 퀵소트 개선(병합·힙 정렬 결합, 병렬 정렬 개선) | `DualPivotQuicksort`의 `@since 1.7 * 14` |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "자바의 2차원 배열은 C처럼 한 덩어리 격자다"
> **사실**: 자바에는 진짜 다차원 배열이 없어요. "배열의 배열"이라 행이 따로따로 객체예요. 그래서 가변 배열이 되고, 행 하나를 통째로 바꿔 끼울 수도 있어요(`grid[1] = new int[10]`). 대신 메모리가 이어져 있다는 보장이 없어요.

> [!bug] 🙅 흔한 오해: "`Arrays.asList`로 만든 리스트는 `ArrayList`다"
> **사실**: 이름이 같은 `Arrays`의 내부 클래스(`java.util.Arrays$ArrayList`)예요. `java.util.ArrayList`와 달리 크기를 못 바꿔요. `getClass()`를 찍어 보면 차이가 보여요.

### 🏭 20년차 실무 노트

- **비즈니스 코드에서는 2차원 배열보다 객체를 써요.** `String[][] rows`로 표 데이터를 다루면 `rows[i][3]`이 무슨 열인지 아무도 몰라요. `record Row(String name, int qty, …)`의 리스트로 바꾸면 이름이 생기고 컴파일러가 도와줘요. 2차원 배열은 **격자 자체가 의미인** 곳(게임 보드, 이미지 픽셀, 행렬, 동적 계획법 표)에서 써요.
- **정렬 비교 함수는 "빼기"로 만들지 않아요.** `(a, b) -> a.age - b.age`는 값이 크면 넘쳐서(03-07) 순서가 뒤집혀요. `Comparator.comparingInt(Person::age)`나 `Integer.compare(a, b)`를 써요.

> [!danger] 🔥 실무 사고 — "자바 버전을 올렸더니 정렬에서 예외가 나요"
> **증상**: 자바 6에서 7로 올린 뒤, 상품 목록 정렬 화면이 가끔 `IllegalArgumentException: Comparison method violates its general contract!`로 터졌어요. 같은 데이터로 다시 시도하면 될 때도 있었어요.
> **원인**: 비교 함수가 "재고가 0이면 무조건 뒤로" 같은 규칙을 대충 구현해서, 어떤 두 상품은 `compare(a, b)`와 `compare(b, a)`가 **둘 다 양수**였어요(모순). 자바 6의 병합 정렬은 그냥 넘어갔지만, 자바 7의 TimSort는 이 모순을 발견하면 예외를 던져요. 데이터 순서에 따라 모순이 드러날 때만 터져서 "가끔"이었어요.
> **해결**: 비교 함수를 `Comparator.comparing(...).thenComparing(...)`으로 다시 짜서 반대칭성과 추이성을 보장했어요. (임시 방편으로 옛 병합 정렬을 쓰는 `-Djava.util.Arrays.useLegacyMergeSort=true` 옵션도 있었지만, 그건 모순을 숨길 뿐이에요.)
> **교훈**: 비교 함수는 **수학적 규칙**(a<b면 b>a, a<b이고 b<c면 a<c)을 지켜야 해요. 정렬 예외는 정렬의 버그가 아니라 **비교 함수의 버그**가 드러난 거예요 → [[10-08_정렬_알고리즘_내부|10-08 정렬 알고리즘 내부]]

### 🎤 면접 포인트

> [!question]- Q. `Arrays.sort`는 기본형과 객체 배열에 각각 어떤 알고리즘을 쓰고, 왜 다르게 쓰나요?
> **답변 뼈대**: 기본형 배열은 듀얼 피벗 퀵소트(작은 구간은 삽입 정렬, 정렬된 run은 병합, 재귀가 깊어지면 힙 정렬로 전환해 O(n log n) 보장)를, 객체 배열은 TimSort를 씁니다. 기본형은 같은 값을 구별할 수 없어 안정성이 필요 없으므로 빠른 퀵소트 계열을 쓰고, 객체는 여러 기준으로 차례로 정렬하는 경우가 많아 같은 키의 원래 순서를 보존하는 안정 정렬이 필요하기 때문입니다. TimSort는 이미 정렬된 구간을 활용해 실제 데이터에서 빠르고, 비교 함수가 모순되면 `IllegalArgumentException`을 던질 수 있습니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): `ArraysUtil.java` 출력 전체(`deepToString`, 파스칼 삼각형, 얕은 복사 후 `grid[1][2] = 99`, 깊은 복사 후 유지, `copyOf`·`copyOfRange`·겹치는 `arraycopy` `[1, 1, 2, 3, 4]`, `equals`/`deepEquals`/`mismatch`/`compare`, `binarySearch(4) = -3`, 역순 `Integer[]`, 문자열 코드 순 정렬, `fill`·`setAll`, `asList` 반영·`UnsupportedOperationException`·`asList(int[]).size() = 1`)
- JDK 25 소스: `java/util/DualPivotQuicksort.java`(클래스 주석: 혼합 삽입 정렬, run 병합, 힙 정렬, 계수 정렬, `@since 1.7 * 14`, `MAX_RECURSION_DEPTH` → `heapSort`), `java/util/Arrays.java`(`TimSort.sort` 호출, `LegacyMergeSort`)
- JLS 25 §10.2, §10.6 (Array Initializers), `java.util.Arrays` Javadoc (Java SE 25)
