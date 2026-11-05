---
id: "11-13"
title: Collectors 완전 정복
part: "[[11-00_람다와_스트림_지도]]"
level: 3
since: "8"
checked_jdk: 25
status: review
prereq: ["[[11-11_최종_연산_총정리]]", "[[11-12_지연_평가와_파이프라인_내부]]", "[[10-09_HashMap_동작_원리]]"]
aliases: [Collectors, Collector, collect, 컬렉터, 가변 리덕션, mutable reduction, toMap, groupingBy, partitioningBy, teeing, joining, counting, summingInt, averagingInt, summarizingInt, mapping, filtering, flatMapping, reducing, collectingAndThen, toCollection, minBy, maxBy, Collector.of, 공급자, 누적자, 결합자, 마무리, supplier, accumulator, combiner, finisher, "Duplicate key", "element cannot be mapped to a null key", toMap null 값, 다운스트림 컬렉터]
tags: [java/stream, level/3, interview]
---

# 11-13. Collectors 완전 정복 — 모으고, 묶고, 나누고, 요약하기

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 최종 연산을 정리하며 "불변 값을 접을 땐 `reduce`, 가변 그릇에 모을 땐 `collect`"라고 했어요(11-11). 스트림이 원소를 Sink 사슬로 밀어 넣는 구조도 봤죠(11-12).
> **이 노트**는 `collect`에 넘기는 **`Collector`** 와 그 도구 상자 **`Collectors`** 를 정리해요. 먼저 `Collector`가 **공급자·누적자·결합자·마무리** 네 함수로 이뤄진 이유를 순차·병렬에서 호출 횟수로 확인해요. 그리고 실무에서 가장 많이 쓰고 가장 많이 사고 나는 세 가지, **`toMap`**(중복 키·`null` 값), **`groupingBy`**(다운스트림 컬렉터·맵 종류·`null` 키), **`partitioningBy`** 를 실험으로 파고들어요. `teeing`(12)·`filtering`·`flatMapping`(9)과, 직접 컬렉터를 만드는 `Collector.of`까지 다뤄요.
> **다음**은 박싱 없이 숫자를 다루는 기본형 스트림이에요: [[11-14_기본형_스트림|11-14 기본형 스트림]]
>
> **본편** 약 35분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3 · ⭐ 핵심 노트

## 1. 한 문장으로, 그리고 비유

> **`Collector`는 "빈 그릇 만들기(공급자) · 그릇에 원소 하나 넣기(누적자) · 그릇 두 개 합치기(결합자) · 그릇을 최종 결과로 바꾸기(마무리)" 네 함수를 한 묶음으로 만든 '모으는 방법'이고, `Collectors`는 리스트·맵·문자열·통계·그룹처럼 자주 쓰는 모으는 방법을 미리 만들어 둔 도구 상자예요.**

> [!tip] 🏭 자바 공장 비유 — 분류 창고의 작업 지침서
> 라인 끝의 분류 창고에는 작업 지침서(`Collector`)가 걸려 있어요. "① 빈 상자를 하나 가져온다 ② 부품이 오면 상자에 넣는다 ③ 작업자가 여럿이면 각자 채운 상자를 하나로 합친다 ④ 다 채운 상자에 라벨을 붙여 출하한다". `groupingBy`는 **부서별로 칸이 나뉜 선반**이에요. 부품이 오면 라벨(분류 함수)을 보고 그 칸의 상자에 넣는데, 칸마다 또 작은 지침서(다운스트림 컬렉터, "개수만 세라", "이름만 모아라")를 따를 수 있어요.
>
> **비유가 깨지는 지점**: 진짜 창고는 같은 라벨의 상자가 두 개면 그냥 쌓아 두지만, `toMap`은 **같은 키가 두 번 오면 멈춰 버려요**(예외). 합치는 방법을 지침서에 적어 두지 않았다면요(4절).

## 2. `Collector`의 정체 — 네 함수

`collect`는 11-11의 `reduce`와 비슷하게 원소를 하나로 모으지만, 매번 새 값을 만드는 대신 **가변 그릇에 넣어요**(가변 리덕션). 그 그릇을 어떻게 다룰지가 네 함수예요.

| 함수 | 타입 | 하는 일 | `toList()` 컬렉터라면 |
|---|---|---|---|
| **공급자**(supplier) | `Supplier<A>` | 빈 그릇 만들기 | `ArrayList::new` |
| **누적자**(accumulator) | `BiConsumer<A, T>` | 그릇에 원소 하나 넣기 | `List::add` |
| **결합자**(combiner) | `BinaryOperator<A>` | 병렬 조각의 그릇 둘을 합치기 | `(a, b) -> { a.addAll(b); return a; }` |
| **마무리**(finisher) | `Function<A, R>` | 그릇을 최종 결과로 바꾸기 | (그대로 — `IDENTITY_FINISH`) |

네 함수가 각각 몇 번 불리는지 세어 봤어요(실습 ⑩).

```text
⑩ 순차 collect: 결과 8 · 호출 횟수 {A=8, F=1, S=1}
⑩ 병렬 collect: 결과 8 · 호출 횟수 {A=8, C=3, F=1, S=4}
```

순차에서는 그릇 하나(S=1)에 8개를 넣고(A=8) 마무리 한 번(F=1)이에요. 결합자는 아예 안 불려요. 병렬에서는 소스가 네 조각으로 나뉘어 **조각마다 자기 그릇**(S=4)에 넣고, 그릇 넷을 세 번 합쳐(C=3) 하나로 만든 뒤 마무리해요. 그릇을 조각마다 따로 쓰니 스레드끼리 잠금 없이 안전하게 모을 수 있어요. 11-04 5절(실습 ④)에서 "바깥 변수를 바꾸는 우회 대신 `count`·`sum`·`reduce`·`collect`로 결과를 돌려받으라"고 한 이유가 이 구조예요.

`reduce`와의 차이도 여기서 보여요. `reduce`의 합치기는 **새 값을 돌려주는** 함수라 문자열을 이을 때마다 새 문자열을 만들었지만(11-11 ⑪), `collect`의 누적자는 **그릇을 고치는** 함수라 `StringBuilder` 하나에 계속 덧붙여요. 그래서 `joining()`이 200배 빨랐던 거예요.

**핵심 정리** — `Collector` = 공급자(빈 그릇) + 누적자(넣기) + 결합자(병렬 조각 합치기) + 마무리(결과로). 순차는 그릇 하나·결합자 안 씀, 병렬은 조각마다 그릇 → 결합. 가변 그릇에 넣으니 문자열·컬렉션 모으기에 맞다.

## 3. 기본 컬렉터 — 모으기, 잇기, 세기, 요약하기

```text
① 부서 집합 [개발, 디자인, 영업] · joining [민지, 준호, 서연, 도윤, 하은, 지호]
   counting 6(Long) · summingInt 32900 · averagingInt 5483.333333333333
   summarizingInt IntSummaryStatistics{count=6, sum=32900, min=4300, average=5483.333333, max=7100}
```

| 컬렉터 | 결과 | 메모 |
|---|---|---|
| `toList()`·`toSet()` | `List`·`Set` | 타입·수정 가능 여부 보장 안 함(11-11 2절) |
| `toUnmodifiableList()`·`Set`·`Map` (10) | 불변 컬렉션 | `null` 원소 거부 |
| `toCollection(TreeSet::new)` | 내가 고른 컬렉션 | 정렬·순서·수정 가능성이 필요할 때 |
| `joining()`·`joining(구분자, 앞, 뒤)` | `String` | **`CharSequence` 스트림에만**(아래 K1) |
| `counting()` | **`Long`** | `int`가 아니에요 |
| `summingInt`·`averagingInt`·`summarizingInt` (`Long`·`Double` 판도) | 합·평균(`Double`)·통계 | 기본형 스트림의 `sum`·`average`와 같은 일 |
| `minBy(비교자)`·`maxBy(비교자)` | `Optional<T>` | 그룹 안에서 쓸 때 진가(5절) |

`joining`은 `CharSequence`만 이어요. 숫자 스트림에 바로 쓰면 긴 오류가 나요(K1). 앞에 `map(String::valueOf)`를 두세요.

```text
errors/K1.java:6: error: no suitable method found for collect(Collector<CharSequence,CAP#1,String>)
        return xs.stream().collect(Collectors.joining(", "));
      (argument mismatch; Collector<CharSequence,CAP#2,String> cannot be converted to Collector<? super Integer,A,R#2>))
```

이 컬렉터들은 대부분 그 자체로 쓰기보다 **`groupingBy`의 다운스트림**으로 쓸 때 빛나요(5절). 통째로 합·평균이 필요하면 `mapToInt(…).sum()`·`summaryStatistics()`(11-14)가 더 짧아요.

**핵심 정리** — 모으기 `toList`·`toSet`·`toCollection`, 불변은 `toUnmodifiable*`(10), 잇기 `joining`(문자열 스트림만), 세기 `counting`(`Long`), 요약 `summing`·`averaging`·`summarizing`, 극값 `minBy`·`maxBy`(`Optional`).

## 4. `toMap` — 세 가지 함정

`toMap(키 함수, 값 함수)`는 원소마다 키와 값을 뽑아 맵을 만들어요. 간단해 보이지만 함정이 셋이에요(실습 ②).

```text
② 이름→급여 {민지=6200, 준호=5400, 서연=4800, 도윤=7100, 하은=4300, 지호=5100}
   부서→이름(중복 키, 병합 없음) → IllegalStateException: Duplicate key 개발 (attempted merging values 민지 and 준호)
   부서→이름(병합 a+"/"+b) → {개발=민지/준호/도윤, 디자인=서연/지호, 영업=하은}
   이름→보너스(null 값) → NullPointerException: null
   collect(HashMap::new, put, putAll)로는 → 준호=null (containsKey true)
```

**함정 1 — 중복 키는 예외예요.** 같은 키가 두 번 나오면 덮어쓰지 않고 `IllegalStateException: Duplicate key …`를 던져요. "키가 유일할 것"이 확실하지 않다면 세 번째 인자로 **병합 함수**를 주세요. `(a, b) -> a`(먼저 것 유지), `(a, b) -> b`(나중 것), `(a, b) -> a + "/" + b`(합치기), `Integer::sum`(더하기)처럼요. 같은 키 여러 개를 모두 모으고 싶다면 `toMap`이 아니라 `groupingBy`예요(5절).

**함정 2 — 값이 `null`이면 NPE예요.** `HashMap`은 `null` 값을 담을 수 있는데도, `toMap`은 값이 `null`이면 `NullPointerException`을 던져요. 병합 함수가 없는 판은 값을 `Objects.requireNonNull`로 검사하고, 있는 판은 `Map.merge`를 쓰는데 `merge`가 `null` 값을 거부하거든요(🔬). `null`을 꼭 담아야 하면 3인자 `collect(HashMap::new, (m, e) -> m.put(…), HashMap::putAll)`로 직접 모으거나, `null` 대신 `Optional`이나 기본값을 넣으세요.

**함정 3 — 맵 종류는 `HashMap`이고 순서가 없어요.** 넣은 순서나 키 순서가 필요하면 네 번째 인자로 **맵 공급자**를 줘요. `LinkedHashMap::new`(넣은 순서), `TreeMap::new`(키 순서). 네 번째 인자를 주려면 세 번째(병합 함수)도 줘야 해서 `toMap(키, 값, (a, b) -> a, LinkedHashMap::new)` 모양이 관용구예요.

> [!warning] ⚠️ 함정: "키가 겹칠 리 없다"는 데이터가 깨뜨려요
> `toMap(User::email, u -> u)`는 이메일이 유일하다는 가정 위에 서 있어요. 그 가정은 코드가 아니라 **데이터**가 지켜야 하는데, DB 제약이 빠졌거나, 대소문자만 다른 이메일이 들어오거나, 외부 시스템에서 중복 데이터를 받으면 운영 중에 `IllegalStateException`이 나요(🔥). 키가 유일하지 않을 수 있는 곳에서는 **병합 함수를 꼭 적고**, 그 병합이 "조용히 하나를 버리는" 것이라면 로그를 남기세요.

**핵심 정리** — `toMap`: ① 중복 키 → `IllegalStateException`(병합 함수로 해결) ② `null` 값 → NPE(직접 `collect`나 `Optional`) ③ 기본 `HashMap`(순서는 `LinkedHashMap::new`·`TreeMap::new`를 네 번째 인자로). 같은 키를 모두 모으려면 `groupingBy`.

## 5. `groupingBy` — 묶고, 칸마다 또 모으기

`groupingBy(분류 함수)`는 원소를 키별로 묶어 `Map<키, List<원소>>`를 만들어요. 진짜 힘은 두 번째 인자 **다운스트림 컬렉터**예요. 각 칸에 모인 원소를 **또 하나의 컬렉터로** 모아요(실습 ③).

```java
groupingBy(Emp::dept, mapping(Emp::name, toList()))                       // 부서별 이름 목록
groupingBy(Emp::dept, TreeMap::new, counting())                           // 부서별 인원, 부서명 순
groupingBy(Emp::dept, TreeMap::new,
        collectingAndThen(maxBy(comparingInt(Emp::salary)), o -> o.map(Emp::name).orElse("-")))   // 부서별 최고 연봉자
groupingBy(Emp::dept, TreeMap::new, groupingBy(Emp::city, TreeMap::new, counting()))              // 부서 → 도시 → 인원
```

```text
③ 부서별 이름 {개발=[민지, 준호, 도윤], 영업=[하은], 디자인=[서연, 지호]} (HashMap)
   부서별 인원(TreeMap) {개발=3, 디자인=2, 영업=1}
   부서별 최고 연봉자 {개발=도윤, 디자인=지호, 영업=하은}
   부서→도시→인원 {개발={부산=1, 서울=2}, 디자인={부산=1, 서울=1}, 영업={대전=1}}
```

SQL의 `GROUP BY dept`에 `COUNT(*)`·`MAX(salary)` 같은 집계를 붙이는 것과 같은 모양이에요. 자주 쓰는 다운스트림은 `counting`, `mapping(변환, 컬렉터)`, `summingInt`, `averagingInt`, `maxBy`, `toSet`, 그리고 결과를 한 번 더 바꾸는 `collectingAndThen(컬렉터, 마무리)`예요. 키 수가 정해지지 않은 결과는 `Map<String, Long>`처럼 다운스트림에 맞는 타입으로 받아야 해요. 다운스트림 없이 `groupingBy`만 쓰면 값이 `List`라서 `Map<Integer, Long>`에 담을 수 없어요(K2).

```text
errors/K2.java:6: error: incompatible types: inference variable R has incompatible bounds
    equality constraints: Map<K,List<T#2>>
    upper bounds: Map<Integer,Long>,Object
```

`groupingBy`에도 함정이 있어요.

- **기본 맵은 `HashMap`이라 순서가 없어요.** 실습 ⑪에서 과일 이름을 첫 글자로 묶었더니 키가 `[p, a, b, c, f, g, k, m]` 순서였어요. 넣은 순서(`p, a, k, b, …`)도 알파벳 순서도 아닌, 해시 칸 순서예요(10-09). 보고서처럼 순서가 중요하면 `TreeMap::new`나 `LinkedHashMap::new`를 **두 번째 인자**로 주세요.
- **분류 결과가 `null`이면 NPE예요.** 보너스(`null`인 사람이 있음)로 묶자 `NullPointerException: element cannot be mapped to a null key`가 났어요(실습 ⑧). `null`을 "없음" 같은 값으로 바꾸는 분류 함수를 쓰거나, 앞에서 걸러요.

> [!example]- 🔮 예측해 보기: "연봉 6000 이상인 사람을 부서별로" 두 방식은 결과가 같을까? (클릭해서 정답 확인)
> ```java
> emps.stream().filter(e -> e.salary() >= 6000).collect(groupingBy(Emp::dept, TreeMap::new, mapping(Emp::name, toList())));
> emps.stream().collect(groupingBy(Emp::dept, TreeMap::new, filtering(e -> e.salary() >= 6000, mapping(Emp::name, toList()))));
> ```
> **정답**: 달라요(실습 ④).
> ```text
> ④ filter→groupingBy {개발=[민지, 도윤]}
>    groupingBy(filtering) {개발=[민지, 도윤], 디자인=[], 영업=[]}
> ```
> **해설**: 먼저 `filter`하면 조건에 맞는 사람이 없는 부서는 **아예 키가 생기지 않아요**. 자바 9의 `filtering` 다운스트림은 모든 원소로 칸을 먼저 만든 뒤 칸 안에서 거르니, 해당자가 없는 부서도 **빈 칸**으로 남아요. "모든 부서를 보여 주되 0명이면 0명"인 보고서라면 `filtering`이에요. SQL의 `WHERE`(묶기 전 거르기)와 조건부 집계(`COUNT(*) FILTER (WHERE …)`·`SUM(CASE …)`)의 차이와 비슷해요.

**핵심 정리** — `groupingBy(분류, [맵 공급자], 다운스트림)`: 칸마다 `counting`·`mapping`·`maxBy`·`groupingBy`(다단계)로 또 모은다. 기본 `HashMap`(순서 없음) → `TreeMap::new`·`LinkedHashMap::new`. `null` 키는 NPE. `filter` 먼저는 빈 그룹이 사라지고, `filtering`은 빈 칸이 남는다.

## 6. `partitioningBy`·`teeing`, 그리고 다운스트림 도구들

**`partitioningBy(조건)`** 은 `groupingBy`의 참·거짓 전용판이에요. 차이는 **늘 두 칸**이 있다는 거예요(실습 ⑤, 퀴즈 1).

```text
⑤ 연봉 5000 이상? {false=[서연, 하은], true=[민지, 준호, 도윤, 지호]} · 빈 스트림 → {false=[], true=[]}
```

빈 스트림에서도 `false`·`true` 두 키가 다 있어요. `groupingBy(e -> e.salary() >= 5000)`이었다면 한쪽이 비면 그 키가 없어서 `get(true)`가 `null`이 될 수 있어요. 둘로 나누는 일이면 `partitioningBy`가 안전해요.

**`teeing(컬렉터1, 컬렉터2, 합치기)`**(자바 12)는 스트림을 **한 번만** 흘리면서 두 컬렉터에 동시에 넣고, 두 결과를 합쳐요(실습 ⑥). 이름은 배관의 T자 관(tee)에서 왔어요.

```java
emps.stream().collect(teeing(minBy(comparingInt(Emp::salary)), maxBy(comparingInt(Emp::salary)),
        (mn, mx) -> mn.orElseThrow().name() + "~" + mx.orElseThrow().name()));   // 하은~도윤
emps.stream().collect(teeing(summingInt(Emp::salary), counting(), (s, c) -> (double) s / c));   // 평균
```

최솟값과 최댓값, 합과 개수처럼 "두 번 돌려야 했던" 집계를 한 번에 해요. 스트림은 한 번만 쓸 수 있으니(11-08 ④), 소스를 다시 만들 수 없는 경우(파일·네트워크)에 특히 유용해요.

그 밖의 다운스트림 도구예요(실습 ⑦).

| 도구 | 하는 일 | 스트림 연산으로 치면 |
|---|---|---|
| `mapping(f, 컬렉터)` | 칸 안의 원소를 바꿔서 모으기 | `map` |
| `filtering(조건, 컬렉터)` (9) | 칸 안에서 거르기(빈 칸은 남음) | `filter` |
| `flatMapping(f, 컬렉터)` (9) | 칸 안의 원소를 펴서 모으기 | `flatMap` |
| `reducing(시작값, f, 합치기)` | 칸 안에서 접기 | `reduce` |
| `collectingAndThen(컬렉터, 마무리)` | 모은 결과를 한 번 더 바꾸기 | 최종 연산 뒤 처리 |

"스트림의 중간 연산을 칸 **안에서** 쓰고 싶을 때"의 도구들이라고 기억하면 쉬워요.

**핵심 정리** — `partitioningBy`는 늘 `true`·`false` 두 칸(빈 스트림에서도). `teeing`(12)은 한 번 흘려 두 컬렉터 결과를 합친다. `mapping`·`filtering`·`flatMapping`·`reducing`·`collectingAndThen`은 칸 안의 `map`·`filter`·`flatMap`·`reduce`·후처리.

## 7. 직접 만들기 — `Collector.of`

도구 상자에 없는 모으기는 네 함수를 직접 넘겨 만들어요. "연봉 상위 n명"을 크기 n짜리 힙(10-15)으로 모으는 컬렉터예요(실습 ⑨).

```java
static <T> Collector<T, ?, List<String>> topN(int n, Comparator<T> cmp, Function<T, String> label) {
    return Collector.<T, PriorityQueue<T>, List<String>>of(
            () -> new PriorityQueue<>(cmp),                                          // 공급자
            (pq, t) -> { pq.add(t); if (pq.size() > n) pq.poll(); },                  // 누적자: 넣고 넘치면 가장 작은 것 버림
            (a, b) -> { for (T t : b) { a.add(t); if (a.size() > n) a.poll(); } return a; },   // 결합자
            pq -> pq.stream().sorted(cmp.reversed()).map(label).toList());            // 마무리
}
// ⑨ 상위 2명(직접 만든 컬렉터) [도윤, 민지] · 병렬 [도윤, 민지]
```

`sorted().limit(n)`은 전부 정렬하지만(11-12 ④), 이 컬렉터는 그릇에 n개만 들고 다녀요. 직접 만들 때 지킬 약속은 하나예요. **순차로 모은 결과와, 아무 데서나 나눠 모은 뒤 결합자로 합친 결과가 같아야** 해요. 결합자를 대충 만들면(`(a, b) -> a`처럼 한쪽을 버리면) 순차에서는 결합자가 불리지 않으니 멀쩡하다가 병렬에서만 틀려요.

**핵심 정리** — `Collector.of(공급자, 누적자, 결합자, 마무리)`로 직접 만든다. 결합자는 병렬에서만 불리니 순차 테스트로는 못 잡는다 — "나눠 모아 합쳐도 같은 결과"를 지켜야 한다.

## 8. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `Collector` = 공급자·누적자·결합자·마무리. 병렬은 조각마다 그릇 → 결합자로 합침(잠금 없이 안전)
> 2. 기본: `toList`·`toSet`·`toCollection`, `toUnmodifiable*`(10), `joining`(문자열만), `counting`(`Long`), `summing`·`averaging`·`summarizing`
> 3. `toMap`: 중복 키 → `IllegalStateException`(병합 함수), `null` 값 → NPE, 순서는 `LinkedHashMap::new`
> 4. `groupingBy(분류, [맵], 다운스트림)`: `counting`·`mapping`·`maxBy`·다단계. 기본 `HashMap`(순서 없음), `null` 키 NPE
> 5. `filter` 후 묶기는 빈 그룹이 사라지고, `filtering`(9)은 빈 칸이 남음
> 6. `partitioningBy`는 늘 두 칸, `teeing`(12)은 한 번에 두 집계
> 7. `Collector.of`로 직접 — 결합자는 병렬에서만 불리니 "나눠 합쳐도 같은 결과"를 지킬 것

## 9. ✅ 스스로 설명해 보기

- [ ] `Collector`의 네 함수가 순차와 병렬에서 각각 몇 번 불리는지 설명할 수 있다
- [ ] `toMap`이 실패하는 두 경우와 각각의 해결법을 말할 수 있다
- [ ] 부서별 인원·부서별 이름 목록·부서별 최고 연봉자를 `groupingBy`로 쓸 수 있다
- [ ] `groupingBy` 결과의 순서가 넣은 순서가 아닌 이유와, 순서를 정하는 방법을 말할 수 있다
- [ ] `filter` 후 `groupingBy`와 `groupingBy(filtering)`의 차이를 결과로 설명할 수 있다
- [ ] `partitioningBy`와 `groupingBy(조건)`의 차이, `teeing`의 쓰임을 말할 수 있다

> [!example]- 🧩 퀴즈 1: 출력은? (클릭해서 정답 확인)
> ```java
> Map<Boolean, Long> m = Stream.of(1, 3, 5).collect(Collectors.partitioningBy(x -> x % 2 == 0, Collectors.counting()));
> System.out.println(m);
> ```
> **정답**: `{false=3, true=0}`
> **해설**: 짝수가 하나도 없지만 `partitioningBy`는 늘 `true`·`false` 두 칸을 만들어요. 빈 칸에도 다운스트림 컬렉터(`counting`)가 적용돼 `0`이 들어가요. 같은 일을 `groupingBy(x -> x % 2 == 0, counting())`으로 하면 `{false=3}`만 나와서 `m.get(true)`가 `null`이에요.

> [!example]- 🧩 퀴즈 2: 결과는? (클릭해서 정답 확인)
> ```java
> Stream.of("a", "bb", "cc").collect(Collectors.toMap(String::length, s -> s));
> ```
> **정답**: `IllegalStateException: Duplicate key 2 (attempted merging values bb and cc)`
> **해설**: `"bb"`와 `"cc"`의 키(길이)가 모두 2라 겹쳐요. 병합 함수가 없는 `toMap`은 덮어쓰지 않고 예외를 던져요. 길이별로 모두 모으려면 `groupingBy(String::length)` → `{1=[a], 2=[bb, cc]}`, 하나만 남기려면 `toMap(String::length, s -> s, (x, y) -> x)`예요. 참고로 자바 8의 이 메시지는 키 대신 **값**을 보여 주는 버그가 있었고, 자바 9에서 지금 모양으로 고쳐졌어요(JDK-8040892).

> [!success] ➡️ 다음 노트
> [[11-14_기본형_스트림|11-14 기본형 스트림]] — `IntStream`·`LongStream`·`DoubleStream`이에요. `mapToInt`로 바꾸면 무엇이 빨라지는지(박싱 비용을 직접 재 봐요), `range`·`sum`·`average`·`summaryStatistics`, 그리고 `boxed`·`mapToObj`로 다시 객체로 돌아가는 법을 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`CollectorImpl`과 특성 세 가지, `toMap`이 `null`을 거부하는 코드, `groupingBy`의 구현, `counting`의 정체, 동시 컬렉터) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/11-13/` (`CollectDemo.java`, 컴파일 오류 모음 `errors/K1~K2`, 퀴즈 확인 `quiz/Quiz.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/11-13
> javac -d out CollectDemo.java && java -cp out CollectDemo                 # ①~⑫ (⑩의 병렬 호출 수와 ⑫의 시간은 환경마다 달라요)
> for f in errors/K*.java; do echo "== $f"; javac -d out/err $f; done        # 컴파일 오류 두 가지
> javac -d quiz/qout quiz/Quiz.java && java -cp quiz/qout Quiz              # 퀴즈 1·2
> ```
> **변형 과제**
> 1. ⑨의 결합자를 `(a, b) -> a`로 바꾸고 순차·병렬 결과를 비교해 보세요. 순차에서는 왜 멀쩡할까요?
> 2. ③의 "부서별 최고 연봉자"를 `toMap(Emp::dept, e -> e, BinaryOperator.maxBy(comparingInt(Emp::salary)))`로 다시 써 보세요. `groupingBy` + `maxBy`와 무엇이 다른가요(`Optional`이 있나요)?
> 3. ⑪의 과일 목록에 몇 개를 더 넣어 키가 12개를 넘게 해 보세요. `HashMap`의 키 순서가 어떻게 바뀌나요? (힌트: 리사이즈, 10-09)

### 🔬 내부 동작

#### `CollectorImpl`과 특성 세 가지

`Collectors`의 컬렉터는 대부분 `CollectorImpl`이라는 레코드에 네 함수와 **특성**(`Characteristics`) 집합을 담은 거예요. 특성은 셋이에요.

- **`IDENTITY_FINISH`**: 마무리 함수가 "그대로"라서 그릇을 결과로 그냥 캐스트해도 됨. `toList`·`toMap`·`groupingBy`(다운스트림도 그럴 때)가 이래요. 스트림은 이 특성이 있으면 마무리를 부르지 않아요. 실습 ⑩의 직접 만든 컬렉터는 이 특성이 없어서 F=1이었어요.
- **`UNORDERED`**: 결과가 원소의 순서와 무관함(`toSet`·`toUnmodifiableSet`·`toConcurrentMap`·`groupingByConcurrent`. `counting`·`joining`은 이 특성을 선언하지 않아요). 병렬에서 순서를 지키는 수고를 덜 수 있어요.
- **`CONCURRENT`**: 여러 스레드가 **그릇 하나**에 동시에 넣어도 됨(`toConcurrentMap`·`groupingByConcurrent`). 병렬 스트림이 순서가 없거나 이 컬렉터가 `UNORDERED`이기도 하면, 조각마다 그릇을 만들지 않고 `ConcurrentHashMap` 하나에 모두 넣어서 결합 단계(맵 합치기)가 사라져요. 키가 많고 맵 합치기가 비쌀 때 이득이에요(11-15).

#### `toMap`이 `null`을 거부하는 코드

병합 함수가 없는 `toMap`의 누적자는 이래요(JDK 25 `Collectors`).

```java
return (map, element) -> {
    K k = keyMapper.apply(element);
    V v = Objects.requireNonNull(valueMapper.apply(element));     // null 값이면 여기서 NPE
    V u = map.putIfAbsent(k, v);
    if (u != null) throw duplicateKeyException(k, u, v);          // "Duplicate key %s (attempted merging values %s and %s)"
};
```

`putIfAbsent`의 반환값이 `null`이 아니면 "이미 있었다"로 판단하니, `null` 값을 허용하면 "없음"과 "`null`이 들어 있음"을 구분할 수 없어요. 그래서 값부터 막아요. 병합 함수가 있는 판은 `map.merge(키, 값, 병합)`을 쓰는데, `Map.merge`는 명세상 `null` 값을 받으면 NPE예요(병합 함수가 `null`을 돌려주면 "삭제"로 처리하는 메서드라, 값 인자 자리의 `null`은 금지예요). 실습 ②의 NPE 메시지가 `null`인 이유는 `requireNonNull`에 메시지를 주지 않아서예요.

#### `groupingBy`의 구현

`groupingBy`의 누적자는 한 줄로 요약돼요.

```java
K key = Objects.requireNonNull(classifier.apply(t), "element cannot be mapped to a null key");
A container = m.computeIfAbsent(key, k -> downstreamSupplier.get());   // 칸이 없으면 다운스트림의 빈 그릇
downstreamAccumulator.accept(container, t);                             // 그 칸의 다운스트림 누적자에 넣기
```

칸마다 다운스트림 컬렉터의 **그릇**이 하나씩 있고, 다 모은 뒤 다운스트림의 마무리가 "그대로"가 아니면 모든 칸에 `replaceAll`로 마무리를 적용해요. `counting()`의 칸은 `long[1]` 배열이었다가 마무리에서 `Long`이 돼요. 그래서 `groupingBy` 안의 `counting`은 원소마다 `Long`을 만들지 않아요. 병렬에서는 조각마다 맵을 만들고 결합자가 **같은 키의 그릇끼리** 다운스트림 결합자로 합쳐요.

#### `counting`의 정체

```java
public static <T> Collector<T, ?, Long> counting() {
    return summingLong(e -> 1L);
}
```

원소마다 1을 더하는 `summingLong`이에요. 결과가 `Long`인 이유고, `summingLong`의 그릇이 `long[1]`이라 박싱 없이 세요. `Stream.count()`와 달리 `SIZED` 건너뛰기는 없어요(11-08 🔬). 그룹 안이 아니라 전체 개수라면 `count()`가 더 짧고 빠를 수 있어요.

#### 큰 데이터에서 세기 — 세 방법

200만 개 정수를 1000개 키로 세어 봤어요(실습 ⑫).

```text
⑫ 200만 개 세기: groupingBy+counting 26.3 ms · toMap(merge) 28.3 ms · for+merge 39.1 ms (키 1000·1000·1000개)
   (다시 돌리면 43.6 · 45.5 · 57.7 ms — 세 방법이 비슷한 범위)
```

차이가 크지 않았어요. 셋 다 해시 맵에 키마다 값을 갱신하는 같은 일을 하니까요. 고르는 기준은 읽기 쉬움이고, "키별 개수"라는 의도가 이름에 드러나는 `groupingBy(…, counting())`이 대개 나아요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 8 | `Collector`·`Collectors`: `toList`·`toSet`·`toMap`·`groupingBy`·`partitioningBy`·`joining`·`counting`·`summing*`·`averaging*`·`summarizing*`·`mapping`·`reducing`·`collectingAndThen`·`toConcurrentMap`·`groupingByConcurrent` | JSR 335 |
| 9 | `filtering`·`flatMapping`. `toMap` 중복 키 메시지가 값 대신 **키와 두 값**을 보여 주도록 수정 | `Collectors` Javadoc `@since 9`, JDK-8040892 |
| 10 | `toUnmodifiableList`·`toUnmodifiableSet`·`toUnmodifiableMap` | `@since 10` |
| 12 | `teeing` | `@since 12` |
| 16 | `Stream.toList()`가 `collect(toList())`의 짧은 대안으로(11-11) | — |

### 🔁 다른 언어로 치면

- **SQL**: `groupingBy` + 다운스트림이 `GROUP BY` + 집계 함수, `filtering`이 조건부 집계(`COUNT(*) FILTER (WHERE …)`·`SUM(CASE …)`), 묶기 전 `filter`가 `WHERE`예요. `partitioningBy`는 `GROUP BY (조건)`인데 SQL은 빈 그룹 행을 만들지 않아요.
- **C#**: `GroupBy`(게으름)·`ToLookup`(즉시, 없는 키는 빈 시퀀스)·`ToDictionary`(중복 키면 `ArgumentException`). `ToDictionary`의 중복 키 예외가 `toMap`과 같아요.
- **Kotlin**: `groupBy`, `groupingBy { }.eachCount()`, `partition`(`Pair`로 두 리스트). 주의할 점은 `associateBy`·`associate`가 **중복 키면 나중 값으로 덮어써요**. 자바 `toMap`의 예외와 정반대라 두 언어를 오갈 때 헷갈려요.
- **Python**: `collections.Counter`가 `groupingBy(…, counting())`, `defaultdict(list)`가 `groupingBy`예요. `itertools.groupby`는 **이웃한** 같은 키만 묶어서 미리 정렬해야 한다는 점이 함정이에요.
- **JavaScript**: ES2024의 `Object.groupBy`·`Map.groupBy`가 `groupingBy`예요. 그 전에는 `reduce`로 직접 묶었어요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`toMap`은 같은 키가 오면 덮어쓴다"
> **사실**: 예외(`IllegalStateException: Duplicate key …`)예요(퀴즈 2). 덮어쓰려면 병합 함수 `(a, b) -> b`를 줘야 해요. 코틀린의 `associateBy`는 덮어써서 더 헷갈려요.

> [!bug] 🙅 흔한 오해: "`groupingBy` 결과는 원소가 나온 순서대로다"
> **사실**: 기본이 `HashMap`이라 키 순서는 해시 칸 순서예요(⑪). 각 칸 **안의 리스트**는 원소 순서를 지키지만, 칸들의 순서는 아니에요. `LinkedHashMap::new`나 `TreeMap::new`를 주세요.

> [!bug] 🙅 흔한 오해: "`counting()`은 `int`를 돌려준다"
> **사실**: `Long`이에요. 그래서 `Map<String, Integer>`로 받으면 컴파일 오류예요. `int`가 필요하면 `summingInt(e -> 1)`이나 `collectingAndThen(counting(), Long::intValue)`예요.

### 🏭 20년차 실무 노트

- **`toMap`엔 병합 함수를 습관처럼.** 정말 유일한 키(PK)가 아니면 세 번째 인자를 적고, 그 선택(먼저 것? 나중 것? 합치기?)을 코드 리뷰에서 이야기하세요. "유일할 것"이라는 가정은 데이터가 깨뜨려요(🔥).
- **보고서용 그룹은 `TreeMap`.** 화면·엑셀·로그에 나가는 그룹 결과가 실행마다 순서가 바뀌면 사용자는 버그로 느끼고, 테스트도 깨져요. 키 순서가 의미 있으면 `TreeMap::new`, 처음 나온 순서면 `LinkedHashMap::new`.
- **다운스트림이 세 겹을 넘으면 레코드로.** `groupingBy(a, groupingBy(b, collectingAndThen(…)))`처럼 겹칠수록 타입(`Map<String, Map<String, Optional<…>>>`)이 읽기 어려워져요. 중간 결과를 `record DeptCity(String dept, String city)` 같은 키로 한 번에 묶거나, 단계를 나눠 이름을 붙이세요.
- **`null` 키·값은 들어오기 전에.** `groupingBy`의 `null` 키, `toMap`의 `null` 값은 운영 데이터에서 처음 만나는 경우가 많아요. 분류 함수에서 `Optional.ofNullable(…).orElse("미지정")`처럼 기본값을 주거나, 앞에서 걸러 두세요.

> [!danger] 🔥 실무 사고 — "회원 한 명이 가입했을 뿐인데 로그인 서버가 전부 500이에요"
> **증상**: 어느 날 오후, 로그인 API가 모든 사용자에게 500 오류를 냈어요. 로그에는 `IllegalStateException: Duplicate key kim@example.com (attempted merging values User[id=1042…] and User[id=88213…])`가 찍혀 있었어요.
> **원인**: 로그인 서버는 5분마다 활성 회원 목록을 읽어 `users.stream().collect(toMap(User::email, u -> u))`로 캐시를 다시 만들고 있었어요. 이메일 유일 제약이 DB에 있었지만 대소문자를 구분하는 제약이라, 외부 SSO에서 `Kim@Example.com`으로 들어온 계정이 생기자 캐시 키를 소문자로 바꾸는 순간 두 계정이 같은 키가 됐어요. `toMap`은 덮어쓰지 않고 예외를 던졌고, 캐시 갱신이 실패하면서 빈 캐시로 남아 모든 로그인이 실패했어요.
> **해결**: 당장은 병합 함수에서 최근 로그인한 계정을 고르고 경고 로그를 남기게 했어요. 근본적으로는 DB 제약을 소문자 기준(함수 인덱스)으로 바꾸고 중복 계정을 정리했어요. 캐시 갱신이 실패하면 이전 캐시를 유지하도록 바꾼 것도 함께였어요.
> **교훈**: `toMap`의 두 인자짜리 판은 "키가 유일하다"는 **런타임 단언**이에요. 그 단언이 데이터에 의해 깨질 수 있는 곳이라면 병합 함수로 처리 방침을 코드에 적으세요.

### 🎤 면접 포인트

> [!question]- Q. `groupingBy`와 `partitioningBy`의 차이는? `toMap`을 쓸 때 주의할 점은?
> **답변 뼈대**: `groupingBy`는 분류 함수의 결과를 키로 원소를 묶어 맵을 만들고, 두 번째 인자로 다운스트림 컬렉터를 주면 각 그룹을 개수·합계·목록 등으로 다시 모을 수 있습니다. 기본 맵은 `HashMap`이라 순서가 없고, 분류 결과가 `null`이면 NPE가 납니다. `partitioningBy`는 조건의 참·거짓 두 그룹으로 나누는 특수한 경우인데, 원소가 없어도 항상 `true`와 `false` 두 키를 모두 가진다는 점이 다릅니다. `toMap`은 같은 키가 두 번 나오면 덮어쓰지 않고 `IllegalStateException`을 던지므로, 키가 유일하지 않을 수 있으면 병합 함수를 줘야 합니다. 또 값이 `null`이면 NPE가 나고, 기본 `HashMap`이라 순서가 필요하면 맵 공급자로 `LinkedHashMap`이나 `TreeMap`을 지정해야 합니다.
> **꼬리 질문** → "`Collector`는 어떻게 병렬에서 안전하게 모으나요?" → 공급자로 조각마다 별도의 그릇을 만들어 각자 누적한 뒤, 결합자로 그릇들을 합칩니다. 공유 상태가 없어 잠금이 필요 없고, `CONCURRENT` 특성의 컬렉터는 반대로 동시성 맵 하나에 함께 넣어 결합 단계를 없앱니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): `CollectDemo.java`(①~⑫, ⑩ 순차 S1·A8·F1 / 병렬 S4·A8·C3·F1, ⑫는 두 번 실행), `errors/K1~K2`의 javac 오류, 🔮(④), 퀴즈 1(`{false=3, true=0}`), 퀴즈 2(`Duplicate key 2 (attempted merging values bb and cc)`)
- JDK 25 소스 `java/util/stream/Collectors.java`: `uniqKeysMapAccumulator`(`requireNonNull`·`putIfAbsent`·`duplicateKeyException`), 병합 판 `toMap`의 `Map.merge`, `groupingBy`의 `"element cannot be mapped to a null key"`, `counting() = summingLong(e -> 1L)`, `@since` 9(`filtering`·`flatMapping`)·10(`toUnmodifiable*`)·12(`teeing`)
- `Collector` Javadoc(네 함수와 특성, 결합자의 결합 법칙·항등 조건) · `Map.merge` Javadoc(null 값 → NPE)
- [JDK-8040892](https://bugs.openjdk.org/browse/JDK-8040892)(toMap 중복 키 메시지, 9) · JSR 335
