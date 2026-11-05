---
id: "10-10"
title: HashMap 함정
part: "[[10-00_컬렉션_프레임워크_지도]]"
level: 3
since: "1.2"
checked_jdk: 25
status: review
prereq: ["[[10-09_HashMap_동작_원리]]", "[[04-17_equals와_hashCode]]"]
aliases: [HashMap 함정, 가변 키, mutable key, 유령 항목, hashCode equals 계약, equals만 재정의, 나쁜 hashCode, 상수 hashCode, 해시 충돌 공격, hash flooding, Aa BB 해시 충돌, Map Long Integer get null, 배열을 키로, BigDecimal 키, Double NaN 키, HashMap 동시성, HashMap 원소 손실, HashMap 스레드 안전, newHashMap]
tags: [java/collections, level/3, interview]
---

# 10-10. HashMap 함정 — 예외 없이 조용히 틀리는 여섯 가지

> [!abstract] 🧭 이 노트의 자리
> **앞에서** `HashMap`이 키의 `hashCode()`로 칸 번호를 계산하고, 같은 칸에서는 `equals()`로 찾는다는 걸 따라가 봤어요(10-09). 그 끝에서 "넣은 키를 바꾸면 왜 영영 못 찾을까?"라는 질문을 남겼죠.
> **이 노트**는 그 답을 포함해 `HashMap`·`HashSet`이 **예외 없이 조용히 틀리는** 함정 여섯 가지를 실험으로 재현해요. 가변 키의 유령 항목, `equals`만 재정의한 키, `Map<Long, …>`에 `int`로 묻기, 배열·`BigDecimal`·`Double` 같은 까다로운 키, 상수 `hashCode`가 만드는 수천 배 느림, 그리고 자바 8 이후에도 여전한 멀티스레드 원소 손실이에요.
> **다음**은 순서를 기억하는 해시맵과 그걸로 만드는 LRU 캐시예요: [[10-11_LinkedHashMap과_LRU_캐시|10-11 LinkedHashMap과 LRU 캐시]]
>
> **본편** 약 30분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3 · ⭐ 핵심 노트

## 1. 한 문장으로, 그리고 비유

> **`HashMap`은 "키가 넣을 때와 찾을 때 똑같은 `hashCode`와 `equals`를 낸다"는 약속 위에서만 동작해요. 그 약속이 깨지면 예외 대신 `null`, 중복, 사라진 원소, 극단적인 느림으로 조용히 틀려요.**

> [!tip] 🏭 자바 공장 비유 — 이름표로 사물함 번호를 계산하는 창고
> 사물함 창고는 물건의 **이름표**를 보고 "몇 번 사물함"인지 계산해서 넣어요(10-09). 찾을 때도 이름표로 같은 계산을 해서 그 사물함만 열어 봐요. 그런데 누군가 물건을 넣은 뒤 **이름표를 고쳐 쓰면**, 다음에 찾을 땐 다른 사물함 번호가 나와서 엉뚱한 사물함을 열어요. 물건은 원래 사물함에 그대로 있는데, 이름표로는 영영 못 찾아요. 창고 장부(`size`)에는 물건이 있다고 적혀 있고요.
>
> **비유가 깨지는 지점**: 진짜 창고 직원은 "이상하다"며 경보를 울리겠지만, `HashMap`은 아무 경보도 없어요. 예외도 경고도 없이 `null`을 돌려줄 뿐이에요. 그래서 이 함정들은 테스트에서 잘 안 보이고, 운영에서 "가끔 캐시를 못 찾는다", "가끔 원소가 사라진다"로 나타나요.

## 2. 함정 ① 가변 키 — 유령 항목

실습 `Pitfalls.java`의 `Point`는 `x`, `y`를 바꿀 수 있고, `equals`·`hashCode`를 `x`, `y`로 계산해요.

```java
Map<Point, String> shops = new HashMap<>();
Point p = new Point(1, 2);
shops.put(p, "본점");
p.x = 9;                                     // 넣은 뒤 키를 바꾼다
```

```text
① 키 변경 후: size=1, get(p)=null, get(new Point(1,2))=null, keySet=[(9,2)], containsKey(p)=false
   다시 되돌리면: get(p)=본점
   HashSet에서: 바꾼 뒤 contains(q)=false, remove(q)=false, 다시 add(q) → [(0,5), (0,5)] (같은 객체가 두 번!)
```

- `get(p)`: `p`의 **지금** 해시(9, 2 기준)로 다른 칸을 찾아서 `null`이에요.
- `get(new Point(1,2))`: 원래 칸은 맞게 찾지만, 그 칸의 노드는 `p`이고 `p`는 이제 `(9,2)`라 `equals`가 `false`예요.
- 그래서 **어떤 방법으로도** 꺼낼 수 없는 유령 항목이 생겨요. `size()`에는 잡히고 메모리도 차지해요. 키를 원래대로 되돌려야만 다시 찾아요.
- `HashSet`은 더 기묘해요. 바꾼 원소는 `contains`·`remove`가 안 되고, 같은 객체를 다시 `add`하면 **같은 객체가 두 번** 들어가요.

**규칙**: 맵의 키와 집합의 원소는 **넣은 뒤 `equals`·`hashCode`에 쓰는 필드가 바뀌면 안 돼요.** 가장 쉬운 방법은 불변 객체를 키로 쓰는 거예요. `String`, `Integer`, `LocalDate`, `record`(필드가 불변 타입일 때), `List.of(…)`가 좋은 키예요.

> [!warning] ⚠️ 함정: `ArrayList`나 엔티티 객체를 키로
> `Map<List<String>, V>`에 `ArrayList`를 키로 넣고 나중에 그 리스트에 `add`하면 똑같이 유령이 돼요(10-09의 🛠️ 실습). JPA 엔티티처럼 저장 후 ID가 채워지는 객체를 `HashSet`에 먼저 넣으면, ID를 `hashCode`에 쓰는 순간 같은 문제가 생겨요. 키는 불변으로, 엔티티는 넣기 전에 식별자를 확정하세요.

**핵심 정리** — 넣은 뒤 키의 `hashCode`가 바뀌면 다른 칸을 찾아 영영 못 꺼낸다(유령 항목). 키는 불변으로.

## 3. 함정 ② `equals`만 재정의

`equals`를 재정의하면 `hashCode`도 **반드시** 같은 필드로 재정의해야 해요(04-17). 계약은 "`equals`가 `true`인 두 객체는 `hashCode`가 같아야 한다"예요.

```text
② equals만 재정의: size=2, contains(new Sku("A-1"))=false, 두 객체 equals=true
```

`hashCode`를 재정의하지 않으면 `Object`의 기본 구현(객체마다 다른 값, 16장)을 써서, 내용이 같은 두 `Sku`가 **다른 칸**으로 가요. `HashSet`은 칸이 다르면 `equals`를 아예 부르지 않으니 둘 다 들어가고, `contains`도 다른 칸을 뒤져 `false`예요. 이게 "중복 제거가 안 돼요"의 대표 원인이에요. `record`를 쓰면 `equals`·`hashCode`가 모든 필드로 함께 생성돼서 이 실수가 원천 차단돼요(05-03).

**핵심 정리** — `equals`를 재정의하면 같은 필드로 `hashCode`도. 아니면 같은 키가 다른 칸으로 가서 중복·조회 실패.

## 4. 함정 ③ 키 타입이 다르면 절대 못 찾아요

```java
Map<Long, String> orders = new HashMap<>();
orders.put(42L, "주문42");
int id = 42;
orders.get(id);                              // ← 컴파일되고, null을 돌려줘요
```

```text
③ Map<Long,…>.get(int 42) = null, get(42L) = 주문42, Integer.valueOf(42).equals(42L) = false
```

`Map.get`의 매개변수는 `Object`라서(키 타입 `K`가 아니에요), `int 42`는 `Integer`로 박싱되어 그대로 들어가요(07-11). `Integer.equals`는 상대가 `Integer`일 때만 `true`라 `Long`인 키와는 영원히 같지 않아요. 컴파일러는 아무 경고도 하지 않아요. `get(Object)`, `containsKey(Object)`, `remove(Object)`가 모두 같은 구멍이에요.

> [!example]- 🔮 예측해 보기: `Set<Short> s`에 `short` 1을 넣고, `s.remove(1)`을 부르면? (클릭해서 정답 확인)
> ```java
> Set<Short> s = new HashSet<>();
> for (short i = 0; i < 5; i++) s.add(i);
> s.remove(1);   // 1은 int
> System.out.println(s.size());
> ```
> **정답**: `5`예요. 아무것도 지워지지 않아요.
> **해설**: `i`는 `short`라 `Short`로 박싱돼 들어가요. `s.remove(1)`의 `1`은 `int` 리터럴이라 `Integer`로 박싱되고, `Short.equals(Integer)`는 `false`예요. 블로크와 개프터의 『자바 퍼즐러』에 나오는 유명한 퍼즐이에요. 지우려면 `s.remove((short) 1)`이에요. IntelliJ 같은 IDE는 이런 "의심스러운 컬렉션 호출"을 경고해 주니 켜 두세요.

**핵심 정리** — `get`·`containsKey`·`remove`는 `Object`를 받아 타입 검사가 없다. `Long` 키에 `int`, `Short`에 `int`로 물으면 항상 실패.

## 5. 함정 ④ 까다로운 키 — 배열, `BigDecimal`, `Double`

```text
④ 배열 키: get(new int[]{1,2}) = null → 대신 List.of(1, 2)나 record를 키로: 벽
⑤ BigDecimal 1.0·1.00 → 키 2개 / Double 0.0·-0.0 → 영·음의 영, NaN으로 get → NaN (NaN == NaN은 false)
```

| 키 | 무엇이 문제 | 대안 |
|---|---|---|
| 배열(`int[]`, `String[]`) | 배열은 `equals`·`hashCode`를 재정의하지 않아 **같은 객체인지**로만 비교 | `List.of(…)`, `record`, 또는 `Arrays.hashCode`를 쓰는 래퍼 |
| `BigDecimal` | `equals`가 scale까지 봐서 `1.0`과 `1.00`이 다른 키(10-07의 `TreeMap`과 반대) | `stripTrailingZeros()`로 정규화한 값을 키로, 또는 `TreeMap` |
| `Double`·`Float` | `Double.equals`는 `0.0`과 `-0.0`을 **다르게**, `NaN`끼리는 **같게** 봐요(`==`와 반대) | 실수 키는 피하기. 금액·좌표는 정수 단위(원, 마이크로도)로 |

`Double`의 `equals`가 `==`와 다른 건 일부러 그런 거예요. `NaN`을 맵에 넣고 다시 찾을 수 있어야 하고, `hashCode`와 일관돼야 하거든요. 하지만 계산 결과로 나온 `-0.0`이 `0.0` 키를 못 찾는 건 흔한 버그예요(01-05).

**핵심 정리** — 배열은 내용 비교를 안 한다 → `List`·`record`로. `BigDecimal`은 scale까지, `Double`은 `-0.0`·`NaN`이 `==`와 다르게 비교된다.

## 6. 함정 ⑤ 나쁜 `hashCode` — 수천 배 느려져요

`hashCode`가 계약은 지키지만 **고르게 퍼지지 않으면** 같은 칸에 몰려요. 극단적인 예로 모든 객체가 `42`를 돌려주는 키를 실습 `BadHash.java`로 쟀어요(이 실습 컴퓨터 기준).

```text
n= 2,000  put+get 전체: 좋은 해시 0.6 ms · 상수 해시+Comparable 3.7 ms · 상수 해시(비교 불가) 15.7 ms
n=20,000  put+get 전체: 좋은 해시 1.8 ms · 상수 해시+Comparable 8.7 ms · 상수 해시(비교 불가) 3082.7 ms
```

- **좋은 해시**(`record`): 2만 개를 넣고 찾는 데 2 ms 안팎이에요. n=2,000 쪽은 JIT 워밍업 영향이 커서 두 줄의 비율로 복잡도를 읽긴 어려워요.
- **상수 해시 + `Comparable`**: 모두 한 칸에 몰렸지만, 자바 8의 **트리화**(10-09)가 그 칸을 레드-블랙 트리로 바꾸고 `compareTo`로 길을 찾아 O(log n)으로 버텨요.
- **상수 해시, 비교 불가**: 트리가 되어도 길을 정할 기준이 없어서, 찾을 때 **양쪽 가지를 다 뒤져야** 해요. 사실상 O(n)이라 n=2만에서 **3초**, 좋은 해시보다 약 1,700배 느려요.

`String`의 해시도 일부러 충돌을 만들기 쉬워요.

```text
⑥ "Aa".hashCode()=2112, "BB".hashCode()=2112, "AaAa"·"AaBB"·"BBAa"·"BBBB" → 2031744 2031744 2031744 2031744
```

`"Aa"`와 `"BB"`의 해시가 같으니, 이 둘을 k번 이어 붙이면 해시가 같은 문자열을 2ᵏ개 만들 수 있어요. 공격자가 HTTP 파라미터 이름으로 이런 문자열 수만 개를 보내 서버의 `HashMap`을 한 칸에 몰아넣는 게 **해시 충돌 공격**(hash flooding)이었어요. `String`은 `Comparable`이라 자바 8부터는 트리화로 O(log n)까지만 느려져요.

**핵심 정리** — `hashCode`는 고르게 퍼져야 한다. 몰리면 `Comparable` 키는 트리로 O(log n), 비교 불가 키는 사실상 O(n). `String`은 충돌을 만들기 쉬워서 외부 입력 키는 개수를 제한.

## 7. 함정 ⑥ 여러 스레드 — 자바 8 이후에도 원소가 사라져요

10-09에서 자바 7의 무한 루프 사고를 봤죠. 자바 8에서 그 형태는 사라졌지만, **`HashMap`은 여전히 스레드 안전하지 않아요.** 실습 `RaceMap.java`는 두 스레드가 **서로 다른 키** 5만 개씩을 같은 `HashMap`에 넣는 걸 20번 반복해요.

```text
HashMap: 20번 중 12번 원소 손실(가장 적게 남은 경우 25,423 / 100,000개)
ConcurrentHashMap: 100,000 / 100,000개
HashMap: 20번 중 14번 원소 손실(가장 적게 남은 경우 65,835 / 100,000개)
```

키가 겹치지 않는데도 20번 중 절반 넘는 시행에서 원소를 잃었고, 심할 땐 절반 넘게 사라졌어요. 두 스레드가 같은 칸에 동시에 노드를 붙이면 한쪽이 덮어쓰고, 리사이즈 중에 다른 스레드가 옛 배열에 넣으면 그 노드는 새 배열로 옮겨지지 않아요. 예외는 하나도 없었어요. 여러 스레드가 쓰는 맵은 `ConcurrentHashMap`이에요(14-11).

> [!warning] ⚠️ 함정: "읽기만 여럿이면 괜찮지 않나요?"
> 맵을 **다 만든 뒤 안전하게 공유하고**(예: `final` 필드에 담아 생성자에서 완성, 또는 `Map.copyOf`) 이후 아무도 쓰지 않는다면 여러 스레드가 읽어도 돼요. 하지만 한 스레드라도 쓰는 동안 다른 스레드가 읽으면, 읽는 쪽이 반쯤 바뀐 구조를 보고 엉뚱한 값이나 `null`을 받을 수 있어요(13장의 메모리 가시성).

**핵심 정리** — `HashMap`에 동시에 쓰면 예외 없이 원소가 사라진다(자바 8+도). 공유 쓰기는 `ConcurrentHashMap`, 읽기 전용 공유는 완성 후 불변으로.

## 8. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 넣은 뒤 키가 바뀌면 유령 항목(못 찾음, `size`엔 잡힘). 키는 불변(`String`·`record`·`List.of`)
> 2. `equals`를 재정의하면 같은 필드로 `hashCode`도 → 아니면 중복·조회 실패. `record`가 안전
> 3. `get`·`containsKey`·`remove`는 `Object`를 받는다 → `Map<Long,…>`에 `int`로 물으면 항상 `null`
> 4. 배열 키는 내용 비교 안 함, `BigDecimal`은 scale까지, `Double`은 `-0.0`≠`0.0`·`NaN`=`NaN`
> 5. 나쁜 `hashCode` → 한 칸에 몰림. `Comparable`이면 트리로 O(log n), 아니면 사실상 O(n)(실측 1,700배)
> 6. `"Aa"`·`"BB"`처럼 `String` 해시 충돌은 쉽게 만든다 → 외부 입력 키는 개수 제한
> 7. 동시 쓰기는 자바 8+에서도 원소 손실 → `ConcurrentHashMap`

## 9. ✅ 스스로 설명해 보기

- [ ] 키를 넣은 뒤 바꾸면 `get`이 실패하는 이유를 칸 번호 계산으로 설명할 수 있다
- [ ] `equals`만 재정의한 키가 `HashSet`에 두 번 들어가는 과정을 말할 수 있다
- [ ] `Map<Long, V>.get(42)`가 `null`인 이유를 박싱과 `equals`로 설명할 수 있다
- [ ] 상수 `hashCode`인 키가 `Comparable`일 때와 아닐 때 성능이 왜 다른지 말할 수 있다
- [ ] 자바 8 이후 `HashMap`을 여러 스레드가 쓰면 무엇이 잘못되는지 말할 수 있다

> [!example]- 🧩 퀴즈 1: 출력은? (클릭해서 정답 확인)
> ```java
> record Key(String name, List<String> tags) {}
> Map<Key, Integer> m = new HashMap<>();
> List<String> tags = new ArrayList<>(List.of("신상"));
> Key k = new Key("셔츠", tags);
> m.put(k, 100);
> tags.add("세일");
> System.out.println(m.get(k) + " " + m.size());
> ```
> **정답**: `null 1`
> **해설**: `record`는 필드로 `hashCode`를 만들지만, 필드 `tags`가 **가변 `ArrayList`** 라서 그 내용이 바뀌면 `k.hashCode()`도 바뀌어요. `record`라고 다 안전한 게 아니라 **필드까지 불변**이어야 해요. `record Key(String name, List<String> tags) { Key { tags = List.copyOf(tags); } }`처럼 컴팩트 생성자에서 불변 복사본으로 바꾸세요(05-03).

> [!example]- 🧩 퀴즈 2: 다음 중 `HashMap`의 키로 안전하지 않은 것을 모두 고르면? (클릭해서 정답 확인)
> (1) `String` (2) `int[]` (3) `LocalDate` (4) `StringBuilder` (5) `List.of("a", "b")` (6) `Double`(계산 결과)
>
> **정답**: (2), (4), (6)
> **해설**: (2) 배열은 내용이 같아도 다른 객체면 다른 키예요. (4) `StringBuilder`는 `equals`·`hashCode`를 재정의하지 않아서 배열과 같은 문제가 있고, 게다가 가변이에요. (6) 계산 결과로 나온 `-0.0`이나 미세한 오차(0.1 + 0.2)가 다른 키를 만들어요. (1)·(3)은 불변이고 `equals`·`hashCode`가 내용 기준이에요. (5) `List.of`는 불변 리스트이고 원소도 불변 `String`이라 안전해요.

> [!success] ➡️ 다음 노트
> [[10-11_LinkedHashMap과_LRU_캐시|10-11 LinkedHashMap과 LRU 캐시]] — `HashMap`에 "순서"를 더하면? 넣은 순서와 접근 순서를 기억하는 `LinkedHashMap`, 그리고 몇 줄로 만드는 LRU 캐시를 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(비교 불가 키의 트리 탐색, `tieBreakOrder`, `Object.hashCode`의 정체, 해시 충돌 공격의 역사, `Objects.hash`의 비용) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/10-10/` (`Pitfalls.java`, `BadHash.java`, `RaceMap.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/10-10
> javac -d out Pitfalls.java BadHash.java RaceMap.java
> java -cp out Pitfalls      # ①~⑥ 조용히 틀리는 경우들
> java -cp out BadHash       # 상수 hashCode의 비용(수 초)
> java -cp out RaceMap       # 동시 put의 원소 손실(실행마다 다름)
> ```
> **변형 과제**
> 1. `BadHash`의 `Const`에 `hashCode`를 `id % 16`으로 바꿔 보세요. 칸 16개에 고르게 몰리면 시간이 어떻게 변하나요?
> 2. `"Aa"`와 `"BB"`로 길이 20(10번 이어 붙이기)의 문자열 1,024개를 만들어 `HashMap<String, …>`에 넣고, 같은 개수의 무작위 문자열과 시간을 비교해 보세요.
> 3. `RaceMap`의 `HashMap`을 `Collections.synchronizedMap(new HashMap<>())`으로 바꿔 보세요. 손실이 사라지나요? `ConcurrentHashMap`과 시간은 어떤가요?

### 🔬 내부 동작

#### 비교 불가 키의 트리 탐색

트리화된 칸에서 `get`은 `TreeNode.find(h, k, kc)`로 찾아요. 해시가 다르면 해시로, 해시가 같으면 `Comparable`이고 같은 클래스일 때 `compareTo`로 왼쪽·오른쪽을 골라요. 그런데 해시가 같고 **비교할 방법이 없으면** 어느 쪽에 있는지 알 수 없어서, 오른쪽 가지를 먼저 재귀로 뒤지고 없으면 왼쪽으로 가요. 최악에는 트리 전체를 훑으니 O(n)이에요. `put`도 같은 키가 이미 있는지 확인하려고 `find`를 부르니, n개를 넣는 데 O(n²)이 돼요. 실습의 3초가 그거예요.

#### `tieBreakOrder` — 넣을 자리는 정해야 하니까

찾을 때와 달리 넣을 때는 어딘가에 놓아야 해요. 비교할 수 없는 두 키는 `tieBreakOrder`가 **클래스 이름**을 비교하고, 그래도 같으면 `System.identityHashCode`를 비교해 왼쪽·오른쪽을 정해요. 이 순서는 넣을 자리를 일관되게 정하는 데만 쓰이고 `get`의 길잡이는 못 돼요. 같은 내용의 다른 객체는 identityHashCode가 다르니까요.

#### `Object.hashCode`의 정체

`hashCode`를 재정의하지 않은 객체의 해시는 HotSpot에서 처음 호출될 때 **스레드별 의사 난수**(xorshift)로 만들어져 객체 헤더의 마크 워드에 저장돼요(16장). 주소가 아니에요. GC가 객체를 옮겨도 값이 바뀌지 않게 헤더에 박아 두는 거예요. 그래서 "내용이 같은 두 객체"라도 해시가 제각각이라 3절의 중복이 생겨요.

#### 해시 충돌 공격의 역사

2011년 말, 여러 언어(PHP, Java, Python, Ruby 등)의 웹 서버가 HTTP 파라미터를 해시 테이블에 넣는다는 점을 노린 공격이 공개됐어요(28C3, oCERT-2011-003). `"Aa"`/`"BB"` 같은 충돌 문자열 수만 개짜리 POST 요청 하나로 서버 CPU를 수십 초 붙잡을 수 있었어요. 자바는 7u6에서 문자열 키에 별도 해시를 쓰는 대안 해싱(`jdk.map.althashing.threshold`)을 임시로 넣었다가, 자바 8에서 그걸 걷어 내고 **트리화**(JEP 180)로 최악을 O(log n)으로 막았어요. 톰캣 등 서버는 파라미터 개수 제한(`maxParameterCount`)을 기본으로 켰어요.

#### `Objects.hash`의 비용

`Objects.hash(a, b, c)`는 가변인자라 호출마다 `Object[]` 배열을 만들고 기본형은 박싱해요(09-08). 대부분은 문제없지만, 맵에 수천만 번 넣는 뜨거운 경로라면 `31 * h + Integer.hashCode(x)`처럼 직접 계산하거나 `record`에 맡기세요. `record`의 `hashCode`는 `invokedynamic`으로 연결된 `ObjectMethods`가 필드를 직접 읽어 계산해서 배열을 만들지 않아요(05-03).

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.2 | `HashMap`(동기화 없음, `null` 키 허용), `equals`·`hashCode` 계약 | `@since 1.2` |
| 7u6 | 문자열 키의 대안 해싱(해시 충돌 공격 대응, 기본 꺼짐) | 7u6 릴리스 노트 |
| 8 | 트리화(충돌 칸을 레드-블랙 트리로), 대안 해싱 제거, 리사이즈 꼬리 삽입(무한 루프 형태 제거) | JEP 180 |
| 16 | `record`의 자동 `equals`·`hashCode` → 키 실수 감소 | JEP 395 |
| 19 | `HashMap.newHashMap(예상 개수)` | JDK 19 |

### 🔁 다른 언어로 치면

- **Python**: `dict`의 키는 **해시 가능(hashable)** 해야 하고, `list`·`dict`·`set`은 해시 불가라 키로 쓰면 바로 `TypeError`예요. 가변 키 문제를 언어가 막아 줘요(자바는 막지 않아요). 문자열 해시는 프로세스마다 무작위 소금을 쳐서(`PYTHONHASHSEED`) 충돌 공격을 막아요.
- **Kotlin**: `data class`가 자바의 `record`처럼 `equals`·`hashCode`를 만들어 줘요. 단, `var` 프로퍼티면 가변 키 문제가 그대로 있어요.
- **Rust**: `HashMap`의 키는 `Eq + Hash` 트레이트가 필요하고, 키를 맵에 넣으면 소유권이 맵으로 넘어가 **바꿀 수 없어요**(빌림 규칙). 기본 해셔(SipHash)는 충돌 공격에 강하게 설계돼 있어요.
- **Go**: 슬라이스·맵은 키로 쓸 수 없어서(컴파일 오류), 배열 키 문제가 언어 차원에서 막혀요. 대신 고정 길이 배열 `[2]int`는 값으로 비교돼 키가 돼요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`record`면 키로 무조건 안전하다"
> **사실**: `record`는 `equals`·`hashCode`를 필드로 만들어 줄 뿐, 필드가 가변(`List`, 배열, 가변 객체)이면 그 내용이 바뀔 때 해시도 바뀌어요(퀴즈 1). 배열 필드는 아예 참조 비교라 내용이 같아도 다른 키예요. 필드까지 불변이어야 안전해요.

> [!bug] 🙅 흔한 오해: "자바 8부터는 `HashMap`을 여러 스레드가 써도 괜찮다"
> **사실**: 자바 7의 무한 루프 **형태**만 사라졌어요. 실습처럼 원소 손실, 틀린 `size`, 깨진 구조는 그대로예요. 스레드 안전이 필요하면 `ConcurrentHashMap`이에요.

> [!bug] 🙅 흔한 오해: "`hashCode`가 같으면 같은 객체다"
> **사실**: `hashCode`는 칸을 고르는 힌트일 뿐이에요. 다른 객체도 해시가 같을 수 있고(`"Aa"`·`"BB"`), 그래서 같은 칸에서는 반드시 `equals`로 확인해요. 반대 방향(`equals`가 `true`면 해시도 같아야)만 계약이에요.

### 🏭 20년차 실무 노트

- **"가끔 캐시를 못 찾는다"면 키 타입부터 보세요.** `Long`과 `Integer`, `String`과 `UUID`, 대소문자 다른 문자열처럼 **같아 보이는 다른 키**가 가장 흔한 원인이에요. 정적 분석(IntelliJ의 "Suspicious collections method calls", Error Prone의 `CollectionIncompatibleType`)을 켜면 컴파일 단계에서 대부분 잡혀요.
- **엔티티를 `HashSet`에 넣는다면 `equals`·`hashCode` 전략을 정하세요.** 저장 전 ID가 `null`인 엔티티를 ID로 해시하면, 저장 후 ID가 생기는 순간 유령이 돼요. 비즈니스 키(주문 번호처럼 처음부터 정해지는 값)로 비교하거나, ID 기반이면 저장 후에만 컬렉션에 넣으세요.
- **외부 입력이 키가 되는 곳은 개수를 제한하세요.** JSON 객체의 키, HTTP 헤더·파라미터, 업로드된 CSV의 열 이름처럼 공격자가 키를 정할 수 있으면 해시 충돌 공격의 대상이에요. 파서·서버의 개수 제한 설정을 확인하세요.

> [!danger] 🔥 실무 사고 — "캐시 적중률이 0%인데 아무 오류가 없어요"
> **증상**: 주문 조회 API 앞에 `Map<Long, Order>` 로컬 캐시를 붙였는데, 배포 후에도 DB 조회량이 전혀 줄지 않았어요. 캐시 크기는 계속 늘었고(메모리 증가), 적중률 지표는 0%였어요. 예외나 경고는 하나도 없었어요.
> **원인**: 캐시에 넣는 쪽은 DB에서 읽은 `Long` ID를, 조회하는 쪽은 요청 경로 변수에서 파싱한 `int orderId`를 썼어요. `cache.get(orderId)`는 `Integer`로 박싱되어 `Long` 키와 절대 같지 않았어요(4절). 매 요청이 캐시를 놓치고 DB를 조회한 뒤, 같은 `Long` 키로 `put`해서 덮어쓰기만 반복했어요.
> **해결**: 조회 쪽 ID 타입을 `long`으로 통일하고, 캐시 접근을 `Order get(long id)`라는 메서드 하나로 감싸 `Object`를 받는 `get`을 직접 부르지 못하게 했어요. 정적 분석 규칙(`CollectionIncompatibleType`)을 빌드에 추가했어요.
> **교훈**: `Map.get(Object)`는 타입을 검사하지 않아요. 키 타입이 다른 조회는 예외 없이 "없음"이 돼요. 맵 접근은 타입이 정해진 메서드로 감싸 두세요.

### 🎤 면접 포인트

> [!question]- Q. `HashMap`의 키로 가변 객체를 쓰면 왜 문제인가요? `equals`와 `hashCode`는 왜 함께 재정의해야 하나요?
> **답변 뼈대**: `HashMap`은 키의 `hashCode`로 버킷을 정하고 그 버킷 안에서 `equals`로 키를 찾습니다. 키를 넣은 뒤 `hashCode` 계산에 쓰이는 필드가 바뀌면, 조회할 때 다른 버킷을 찾아가서 원래 항목을 찾을 수 없고, 원래 버킷의 노드는 `equals`도 맞지 않게 되어 어떤 방법으로도 꺼낼 수 없는 항목이 남습니다. 그래서 키는 불변 객체를 써야 합니다. `equals`와 `hashCode`의 계약은 `equals`가 같으면 `hashCode`도 같아야 한다는 것인데, `equals`만 재정의하면 내용이 같은 두 객체가 서로 다른 버킷으로 가서 `HashSet`에 중복으로 들어가고 `contains`도 실패합니다.
> **꼬리 질문** → "`hashCode`가 모두 같으면 어떻게 되나요?" → 모든 키가 한 버킷에 몰립니다. 자바 8부터는 버킷이 커지면 레드-블랙 트리로 바꾸는데, 키가 `Comparable`이면 `compareTo`로 길을 찾아 O(log n)을 유지하지만, 비교할 수 없으면 양쪽 가지를 모두 탐색해야 해서 사실상 O(n)으로 느려집니다. 실습에서 2만 개 기준 약 1,700배 차이가 났습니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4.1): `Pitfalls.java`(①~⑥), `BadHash.java`(시간은 실행마다 다름), `RaceMap.java`(20회 × 2번, 손실 횟수는 실행마다 다름), 퀴즈 1(`null 1`)
- JDK 25 소스: `java.util.HashMap`(`TreeNode.find`, `tieBreakOrder`, `putVal`), `Double.equals`(`doubleToLongBits` 비교), `Objects.hash`
- JEP 180 · oCERT-2011-003(해시 충돌 공격) · Joshua Bloch, 『Effective Java』 3판 아이템 11(equals를 재정의하려거든 hashCode도 재정의하라) · Joshua Bloch·Neal Gafter, 『Java Puzzlers』의 `Set<Short>` 퍼즐 · Error Prone `CollectionIncompatibleType`
