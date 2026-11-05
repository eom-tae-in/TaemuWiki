---
id: "10-07"
title: Comparable과 Comparator
part: "[[10-00_컬렉션_프레임워크_지도]]"
level: 3
since: "1.2"
checked_jdk: 25
status: review
prereq: ["[[10-03_Iterable·Iterator]]", "[[09-04_바운디드_타입]]", "[[09-03_타입_추론과_다이아몬드_연산자]]"]
aliases: [Comparable, Comparator, compareTo, compare, 자연 순서, natural ordering, 비교자, 비교 체인, comparing, thenComparing, reversed, nullsFirst, nullsLast, naturalOrder, reverseOrder, comparingInt, 정렬 안정성, stable sort, "Comparison method violates its general contract", 뺄셈 비교 오버플로, equals와 일관된 순서, consistent with equals, Collator, CASE_INSENSITIVE_ORDER]
tags: [java/collections, level/3, interview]
---

# 10-07. Comparable과 Comparator — "무엇이 앞인가"를 정하는 두 가지 방법

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 리스트의 속(10-05·10-06)을 봤고, 바운드 `<T extends Comparable<? super T>>`가 "자기와 비교할 수 있는 타입"이라는 것도 익혔어요(09-04·09-09).
> **이 노트**는 정렬과 정렬된 컬렉션(`TreeMap`·`TreeSet`·`PriorityQueue`)의 기준이 되는 두 인터페이스를 다뤄요. 클래스가 스스로 정하는 **자연 순서** `Comparable`, 밖에서 주입하는 **비교 기준** `Comparator`예요. 자바 8의 `comparing`·`thenComparing`·`nullsLast`로 비교 체인을 조립하는 법, 그리고 실무에서 실제로 터지는 함정 넷 — **뺄셈 비교의 오버플로**, **`reversed()`의 범위**, **`equals`와 어긋난 순서**, **계약을 어긴 비교자** — 를 실험으로 확인해요.
> **다음**은 그 비교자를 받아 실제로 정렬하는 알고리즘의 속이에요: [[10-08_정렬_알고리즘_내부|10-08 정렬 알고리즘 내부]]
>
> **본편** 약 30분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3 · ⭐ 핵심 노트

## 1. 한 문장으로, 그리고 비유

> **`Comparable`은 "나는 이 순서로 줄 선다"는 객체 자신의 기본 순서(`compareTo`)이고, `Comparator`는 "이번엔 이 기준으로 줄 세워"라고 밖에서 건네는 별도의 심판(`compare`)이에요. 둘 다 음수·0·양수로 "앞·같음·뒤"를 알려 줘요.**

> [!tip] 🏭 자바 공장 비유 — 제품 규격 번호와 검사관의 기준표
> 공장 부품에는 **규격 번호**가 찍혀 있어 기본 정리 순서가 정해져 있어요(`Comparable`, 자연 순서). 볼트는 굵기 순, 버전은 1.2 < 1.10 순이에요. 그런데 출고 검사관은 그날그날 다른 **기준표**(`Comparator`)를 들고 와요. "오늘은 무게 순, 무게가 같으면 입고일 역순." 부품을 고치지 않고도 기준표만 바꿔 다르게 줄 세울 수 있어요.
>
> **비유가 깨지는 지점**: 검사관의 기준표는 **일관돼야** 해요. "A가 B보다 앞, B가 C보다 앞인데 C가 A보다 앞" 같은 모순된 기준표를 주면, 자바의 정렬은 줄을 엉망으로 세우거나 아예 `IllegalArgumentException`을 던지고 멈춰요(6절). 진짜 검사관이라면 눈치껏 넘어가겠지만, 정렬 알고리즘은 기준표를 그대로 믿어요.

## 2. `Comparable` — 자연 순서

```java
public interface Comparable<T> {        // java.lang, 1.2
    int compareTo(T o);                 // this가 o보다 앞이면 음수, 같으면 0, 뒤면 양수
}
```

`String`(사전 순), `Integer`(크기 순), `LocalDate`(날짜 순), 열거형(선언 순, 09-09)이 모두 `Comparable`이에요. 직접 만든 클래스도 구현하면 `Collections.sort(list)`, `TreeSet`, `Collections.max`가 그 순서를 써요. 실습 `Compare.java` ①의 버전 번호예요.

```java
record Version(int major, int minor) implements Comparable<Version> {
    private static final Comparator<Version> ORDER =
            Comparator.comparingInt(Version::major).thenComparingInt(Version::minor);
    @Override public int compareTo(Version o) { return ORDER.compare(this, o); }
}
```

```text
① 버전 자연 순서 → [0.9, 1.2, 1.10]  (문자열로 정렬하면 [0.9, 1.10, 1.2])
```

`compareTo` 안을 `Comparator` 상수로 구현하는 게 요즘의 깔끔한 방식이에요(『이펙티브 자바』 아이템 14). 필드를 직접 비교할 땐 `<`·`>`나 뺄셈 대신 `Integer.compare(a, b)`·`Double.compare`를 쓰세요(4절).

**`compareTo`의 계약**(JDK 문서)은 세 가지예요.

1. **반대칭**: `sgn(x.compareTo(y)) == -sgn(y.compareTo(x))` — x가 y보다 앞이면 y는 x보다 뒤
2. **추이성**: x > y이고 y > z면 x > z
3. **같으면 같게**: `x.compareTo(y) == 0`이면 모든 z에 대해 x와 y를 z와 비교한 결과의 부호가 같아요

그리고 **강력히 권장**되는 네 번째, "`compareTo`가 0이면 `equals`도 `true`"(equals와 일관됨)가 있어요. 이걸 어기면 생기는 일은 5절에서 봐요.

**핵심 정리** — `Comparable.compareTo` = 객체 자신의 기본 순서. 음수·0·양수. 반대칭·추이성 계약, `equals`와 일관되게 하는 게 권장.

## 3. `Comparator` — 밖에서 주는 기준과 비교 체인

`Comparator<T>`는 `int compare(T a, T b)` 하나짜리 함수형 인터페이스(11-03)예요. 자연 순서를 바꿀 수 없거나(남이 만든 클래스), 여러 기준이 필요할 때 써요. 자바 8부터는 정적·디폴트 메서드로 **조립**해요.

| 메서드 | 뜻 |
|---|---|
| `Comparator.comparing(키 추출)` | 키의 자연 순서로 비교 (`comparing(Emp::dept)`) |
| `comparing(키 추출, 키 비교자)` | 키를 그 비교자로 비교 (`comparing(Emp::name, String.CASE_INSENSITIVE_ORDER)`) |
| `comparingInt`·`comparingLong`·`comparingDouble` | 기본형 키 — 박싱 없이 비교 |
| `.thenComparing(…)` | 앞 기준이 같을 때의 다음 기준 |
| `.reversed()` | **지금까지의 체인 전체**를 뒤집기 |
| `Comparator.naturalOrder()`·`reverseOrder()` | 자연 순서·그 역순 |
| `Comparator.nullsFirst(c)`·`nullsLast(c)` | `null`을 앞·뒤로 보내고 나머지는 `c`로 |
| `Map.Entry.comparingByKey()`·`comparingByValue()` | 맵 항목 정렬 |

실습 ②: "부서 오름차순 → 연봉 내림차순(연봉 미정은 맨 뒤) → 이름"이에요.

```java
emps.sort(Comparator.comparing(Emp::dept)
        .thenComparing(Emp::salary, Comparator.nullsLast(Comparator.reverseOrder()))
        .thenComparing(Emp::name));
```

```text
② 부서 → 연봉↓(null 뒤) → 이름 → [도윤, 민수, 하늘, 서연, 지영]
```

개발팀(도윤 6200, 민수 5000, 하늘 `null`), 기획팀(서연 4800, 지영 4800 → 연봉이 같으니 이름순)이에요. `nullsLast` 없이 `salary`가 `null`인 원소를 비교하면 `NullPointerException`이에요.

> [!warning] ⚠️ 함정: `.reversed()`는 체인 전체를 뒤집어요
> ```text
> ⑦ comparing(부서).thenComparing(이름).reversed() → [지영, 서연, 하늘, 민수, 도윤] / 이름만 역순 → [하늘, 민수, 도윤, 지영, 서연]
> ```
> "부서순, 이름은 역순"을 원했는데 끝에 `.reversed()`를 붙이면 부서까지 뒤집혀요. 한 단계만 뒤집으려면 그 단계에 `thenComparing(Emp::name, Comparator.reverseOrder())`처럼 **역순 비교자를 넣으세요**. 그리고 `comparing(e -> e.dept()).reversed()`처럼 람다 뒤에 `.reversed()`를 붙이면 추론이 끊겨 `e`가 `Object`가 되는 문제도 있었죠(09-03). 메서드 참조(`Emp::dept`)를 쓰면 피할 수 있어요.

**핵심 정리** — `Comparator` = 밖에서 주는 기준. `comparing` → `thenComparing` → (`nullsFirst`/`nullsLast`, `reverseOrder`)로 조립. `reversed()`는 체인 전체를 뒤집는다.

## 4. 함정 ① — 뺄셈 비교자

옛 코드에서 흔히 보는 `(a, b) -> a - b`는 **정수 오버플로**(01-04) 때문에 틀려요.

```text
③ (a, b) -> a - b 로 정렬 → [-1, 0, 1, 2147483647, -2147483648]
   Integer::compare 로 정렬 → [-2147483648, -1, 0, 1, 2147483647]
```

`1 - Integer.MIN_VALUE`는 `2147483649`여야 하는데 `int`를 넘쳐 **음수**가 돼요. 그래서 "1이 MIN_VALUE보다 앞"이라는 거짓 답이 나오고, `MIN_VALUE`가 맨 뒤로 갔어요. 값의 범위가 작아서 평소엔 문제가 없다가, 특별한 값(최솟값, 센티널 값)이 들어오는 순간 정렬이 조용히 틀려요. 언제나 `Integer.compare(a, b)`, `Comparator.comparingInt(…)`를 쓰세요. `double`이라면 `Double.compare`예요(`-0.0`과 `NaN`까지 일관되게 처리해요, 01-05).

> [!example]- 🔮 예측해 보기: 키를 `long`으로 바꾼 `(a, b) -> (int) (a.time() - b.time())`는 안전할까? (클릭해서 정답 확인)
> **정답**: 안전하지 않아요. 두 가지 이유로 틀려요.
> **해설**: 첫째, `long` 뺄셈도 극단값에서 넘칠 수 있어요. 둘째, 더 흔한 문제는 `(int)` 캐스팅이에요. 차이가 `int` 범위(약 ±21억)를 넘으면 위쪽 비트가 잘려 부호가 아무렇게나 바뀌어요. 밀리초 타임스탬프의 차이는 25일만 넘어도 `int` 범위를 넘어요. `Comparator.comparingLong(Event::time)` 또는 `Long.compare`를 쓰세요.

**핵심 정리** — `a - b` 비교자는 오버플로로 틀린다. `Integer.compare`·`comparingInt`·`Long.compare`를 쓴다.

## 5. 함정 ② — `equals`와 어긋난 순서

`compareTo`가 0인데 `equals`는 `false`인 대표가 `BigDecimal`이에요(07-13).

```text
⑤ equals=false, compareTo=0 → HashSet 크기 2, TreeSet 크기 1
```

`1.0`과 `1.00`은 값은 같지만 scale이 달라 `equals`는 `false`예요. `HashSet`은 `equals`·`hashCode`로 같음을 판단하니 둘 다 들어가고, `TreeSet`은 **`compareTo`가 0이면 같은 원소**로 보니 하나만 들어가요. 정렬된 컬렉션(`TreeSet`·`TreeMap`)은 같음 판단까지 비교자에 맡긴다는 걸 기억하세요(10-12·10-13).

같은 이유로 `new TreeSet<>(String.CASE_INSENSITIVE_ORDER)`에 `"Apple"`과 `"apple"`을 넣으면 하나만 남아요. 의도한 거라면 좋은 중복 제거 도구지만, 의도하지 않았다면 데이터가 사라지는 버그예요.

**핵심 정리** — 정렬된 컬렉션의 같음 = `compare == 0`. `equals`와 어긋나면 `HashSet`과 `TreeSet`의 결과가 달라진다.

## 6. 함정 ③ — 계약을 어긴 비교자

같은 값에도 0을 돌려주지 않는 비교자 `(a, b) -> a < b ? -1 : 1`은 반대칭을 어겨요(`compare(1, 1)`과 `compare(1, 1)`이 둘 다 1이니 "1이 1보다 뒤"이면서 "1이 1보다 뒤"). 원소 32개짜리 리스트를 이걸로 정렬하면 이래요.

```text
⑧ (a, b) -> a < b ? -1 : 1 → IllegalArgumentException: Comparison method violates its general contract!
```

자바 7부터 `List.sort`·`Arrays.sort(Object[])`가 쓰는 **TimSort**(10-08)는 정렬된 덩어리(run)를 합치면서 비교 결과가 앞뒤가 맞는지 확인하고, 모순을 발견하면 이 예외를 던져요. 무서운 점은 **데이터에 따라 날 수도 안 날 수도 있다**는 거예요. TimSort는 원소가 32개 미만이면 덩어리를 합치지 않고 삽입 정렬만 해서, 작은 테스트 데이터로는 이 예외를 절대 못 봐요. 운영 데이터가 커진 어느 날 갑자기 터져요.

흔한 원인은 이래요.

- 같은 값에 0을 안 돌려줌(위 예), 무작위 비교(`(a, b) -> random.nextInt(3) - 1`로 "섞기")
- 비교 도중 키가 바뀜(다른 스레드가 수정, 시간에 따라 바뀌는 값 `System.currentTimeMillis()` 기준)
- `null`·`NaN`을 일관되지 않게 처리, 서로 다른 기준을 조건부로 섞기

> [!warning] ⚠️ 함정: `-Djava.util.Arrays.useLegacyMergeSort=true`로 덮기
> 자바 7 전환 때 이 예외가 쏟아지자 옛 병합 정렬로 돌아가는 숨은 옵션이 알려졌어요(JDK 25에도 남아 있어요). 하지만 그건 **틀린 비교자를 숨기는** 것일 뿐이에요. 예외가 안 날 뿐 정렬 결과는 여전히 엉터리예요. 비교자를 고치세요.

**핵심 정리** — 계약(반대칭·추이성·일관성)을 어긴 비교자는 TimSort에서 `IllegalArgumentException`을 내거나 조용히 틀린 결과를 낸다. 32개 미만에서는 예외가 안 나 테스트로 잡기 어렵다.

## 7. 그 밖에 알아 둘 것 — 안정성과 문자열 순서

**정렬 안정성**: `List.sort`·`Collections.sort`·`Arrays.sort(Object[])`는 **안정 정렬**(stable sort)이에요. 비교 결과가 0인 원소끼리는 원래 순서를 지켜요. 그래서 "이름순으로 정렬한 뒤 부서순으로 다시 정렬"하면 부서 안에서는 이름순이 유지돼요.

```text
④ 이름순 → 부서순(안정) → [도윤, 민수, 하늘, 서연, 지영]
```

다만 체인 하나(`comparing(dept).thenComparing(name)`)로 한 번에 정렬하는 게 의도가 더 분명하고 빨라요.

**문자열 순서**: `String.compareTo`는 UTF-16 코드 단위 순서(07-04)라 대문자가 소문자보다 앞이고, 악센트 문자는 뒤로 가요.

```text
⑥ 자연 순서     → [Apple, Zebra, banana, cherry, éclair, 가방, 나무]
   대소문자 무시 → [Apple, banana, cherry, Zebra, éclair, 가방, 나무]
   Collator(EN) → [Apple, banana, cherry, éclair, Zebra, 가방, 나무]
```

화면에 보여 줄 이름 목록처럼 **사람이 읽는 순서**가 필요하면 `java.text.Collator.getInstance(locale)`를 비교자로 쓰세요(07-16). 한글 완성형 음절은 코드 순서가 가나다순이라 자연 순서로도 대체로 맞지만, 영어·한글이 섞이거나 악센트가 있으면 `Collator`가 정답이에요.

**핵심 정리** — 객체 정렬은 안정 정렬(같으면 원래 순서). 사람이 읽는 문자열 순서는 `Collator`.

## 8. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `Comparable.compareTo` = 자연 순서(객체 스스로), `Comparator.compare` = 외부 기준. 음수·0·양수
> 2. 계약: 반대칭·추이성·일관성. `compareTo == 0` ⇔ `equals`가 권장(어기면 `HashSet`·`TreeSet` 결과가 다름)
> 3. 조립: `comparing(키)` → `thenComparing` → `nullsFirst/Last`, `reverseOrder`, 기본형은 `comparingInt`
> 4. `.reversed()`는 체인 전체를 뒤집는다 → 한 단계만이면 그 단계에 `reverseOrder()`
> 5. `a - b` 비교자 금지(오버플로) → `Integer.compare`, `long` 키는 `comparingLong`
> 6. 계약 위반 비교자 → TimSort `IllegalArgumentException`(32개 이상에서만) 또는 조용한 오정렬
> 7. 객체 정렬은 안정 정렬. 사람이 읽는 문자열 순서는 `Collator`

## 9. ✅ 스스로 설명해 보기

- [ ] `Comparable`과 `Comparator`의 차이와 각각을 쓰는 상황을 말할 수 있다
- [ ] "부서순 → 연봉 내림차순(null은 뒤) → 이름순" 비교자를 조립할 수 있다
- [ ] `(a, b) -> a - b`가 틀리는 입력을 예로 들 수 있다
- [ ] `BigDecimal` 1.0과 1.00이 `HashSet`과 `TreeSet`에서 다르게 동작하는 이유를 말할 수 있다
- [ ] "Comparison method violates its general contract!"의 원인과 작은 데이터로 재현이 안 되는 이유를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 출력은? (클릭해서 정답 확인)
> ```java
> List<String> words = new ArrayList<>(List.of("bb", "a", "ccc", "dd"));
> words.sort(Comparator.comparingInt(String::length).reversed().thenComparing(Comparator.naturalOrder()));
> System.out.println(words);
> ```
> **정답**: `[ccc, bb, dd, a]`
> **해설**: `comparingInt(length).reversed()`로 길이 내림차순(3, 2, 2, 1)을 만든 **뒤에** `thenComparing`을 붙였으니, `reversed()`는 길이 비교만 뒤집었고 같은 길이(`bb`, `dd`)끼리는 자연 순서(오름차순)예요. `.reversed()`의 범위는 "그 시점까지의 체인"이에요. 만약 `.reversed()`를 맨 끝으로 옮겨 `comparingInt(String::length).thenComparing(Comparator.naturalOrder()).reversed()`라고 썼다면, 같은 길이끼리도 역순이 되어 `[ccc, dd, bb, a]`가 돼요.

> [!example]- 🧩 퀴즈 2: `TreeMap`에 몇 개가 들어갈까? (클릭해서 정답 확인)
> ```java
> record P(String name, int age) {}
> Map<P, String> m = new TreeMap<>(Comparator.comparingInt(P::age));
> m.put(new P("민수", 30), "A");
> m.put(new P("지영", 30), "B");
> m.put(new P("도윤", 25), "C");
> System.out.println(m.size() + " " + m.get(new P("아무개", 30)));
> ```
> **정답**: `2 B`
> **해설**: `TreeMap`은 키의 같음을 **비교자**로 판단해요. 나이만 비교하니 30살인 민수와 지영은 "같은 키"예요. 두 번째 `put`은 새 항목을 만들지 않고 **값만 B로 바꿔요**(키 객체는 처음의 민수 그대로). 그리고 이름이 다른 "아무개(30)"로 조회해도 나이가 같으니 B가 나와요. 의도한 게 아니라면 `thenComparing(P::name)`으로 비교자를 `equals`와 맞추세요.

> [!success] ➡️ 다음 노트
> [[10-08_정렬_알고리즘_내부|10-08 정렬 알고리즘 내부]] — 비교자를 받은 `List.sort`는 실제로 어떻게 정렬할까요? 객체는 TimSort, 기본형 배열은 Dual-Pivot Quicksort를 쓰는 이유와 둘의 속을 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`comparing`이 만드는 람다, `nullsFirst`의 구현, TimSort의 모순 감지 위치, `Comparator` 직렬화와 상수) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/10-07/` (`Compare.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/10-07
> javac -d out Compare.java && java -cp out Compare      # ①~⑧
> ```
> **변형 과제**
> 1. ⑧의 리스트에서 원소 하나를 지워 31개로 만들어 보세요. 예외가 나나요? 정렬 결과는 맞나요?
> 2. ②에서 `Comparator.nullsLast(…)`를 빼고 실행해 보세요. 어느 줄에서 어떤 예외가 나나요?
> 3. ⑥에 `Collator.getInstance(Locale.KOREAN)`을 추가하고, `"가방"`, `"Apple"`, `"ㄱ"`, `"까치"`의 순서를 자연 순서와 비교해 보세요.

### 🔬 내부 동작

#### `comparing`이 만드는 것

JDK 25의 `Comparator.comparing`은 거의 한 줄이에요.

```java
public static <T, U extends Comparable<? super U>> Comparator<T> comparing(
        Function<? super T, ? extends U> keyExtractor) {
    Objects.requireNonNull(keyExtractor);
    return (Comparator<T> & Serializable)
        (c1, c2) -> keyExtractor.apply(c1).compareTo(keyExtractor.apply(c2));
}
```

- 비교할 때마다 **키를 두 번 추출**해요. 키 추출이 비싸면(문자열 가공, DB 조회) 정렬 한 번에 n log n × 2번 실행돼요. 그럴 땐 키를 미리 계산해 두세요(정렬 전에 `record (원소, 키)`로 감싸기).
- `(Comparator<T> & Serializable)` 교집합 캐스트(09-04)로 직렬화 가능한 람다를 만들어요. `TreeMap`을 직렬화할 때 비교자도 함께 직렬화돼야 하니까요.
- `comparingInt`는 `Integer.compare(keyExtractor.applyAsInt(c1), keyExtractor.applyAsInt(c2))`라 박싱이 없어요.

`thenComparing(other)`는 `(c1, c2) -> { int res = compare(c1, c2); return (res != 0) ? res : other.compare(c1, c2); }`예요. 첫 기준이 0일 때만 다음 기준을 봐요. `reversed()`는 `Collections.reverseOrder(this)`, 즉 `(a, b) -> cmp.compare(b, a)`로 **인자 순서를 뒤바꾼** 비교자예요. 그래서 "그 시점까지의 전체"가 뒤집혀요.

#### TimSort는 어디서 모순을 알아챌까

TimSort는 이미 정렬된 덩어리 둘을 합칠 때(`mergeLo`·`mergeHi`), "한쪽 덩어리가 계속 이기는" 구간을 빨리 건너뛰는 **질주 모드**(galloping)를 써요. 이때 "이 덩어리의 남은 원소는 모두 저쪽보다 작다"는 비교 결과를 믿고 위치를 계산하는데, 비교자가 모순되면 덩어리 하나가 예상보다 먼저 바닥나요. TimSort는 이 "있을 수 없는 상태"를 발견하면 `IllegalArgumentException("Comparison method violates its general contract!")`를 던져요. 덩어리를 합치지 않는 32개 미만(`MIN_MERGE = 32`)에서는 이 검사에 도달하지 않아요. 자세한 알고리즘은 10-08이에요.

#### 비교자를 상수로

`comparing(…)`은 호출할 때마다 새 람다 객체를 만들어요. 같은 비교자를 반복해서 쓴다면 `static final Comparator<Emp> BY_DEPT_SALARY = …;`처럼 상수로 두세요. 이름이 붙으니 읽기도 좋아요. ① `Version`이 `compareTo` 안에서 `ORDER` 상수를 쓴 것도 같은 이유예요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.2 | `Comparable`(`java.lang`), `Comparator`, `Collections.sort`(병합 정렬), `String.CASE_INSENSITIVE_ORDER` | `@since 1.2` |
| 5 | 두 인터페이스가 제네릭으로(`Comparable<T>`) | JSR 14 |
| 7 | 객체 정렬이 TimSort로 → 계약 위반 비교자가 `IllegalArgumentException`을 낼 수 있음, `Integer.compare`·`Long.compare` 추가 | JDK 7 |
| 8 | `Comparator.comparing`·`thenComparing`·`reversed`·`nullsFirst`·`naturalOrder` 등 조립 메서드, `List.sort` | JSR 335 |

### 🔁 다른 언어로 치면

- **Python**: 비교자 대신 **키 함수**를 주는 문화예요. `sorted(emps, key=lambda e: (e.dept, -e.salary, e.name))`. 튜플이 사전식으로 비교돼서 체인이 자연스러워요. 정렬은 TimSort의 원조(3.11부터는 Powersort 병합 규칙)이고 안정 정렬이에요.
- **Kotlin**: `sortedWith(compareBy<Emp>({ it.dept }, { it.name }))`, `thenByDescending` 등 자바 비교자를 감싼 DSL이 있어요.
- **C#**: `IComparable<T>`·`IComparer<T>`, LINQ의 `OrderBy(…).ThenByDescending(…)`. `List<T>.Sort`는 불안정 정렬(내부 정렬)이고, LINQ `OrderBy`는 안정 정렬이에요.
- **JavaScript**: `arr.sort((a, b) => a - b)`가 관용구지만, JS 숫자는 64비트 실수라 자바 같은 `int` 오버플로는 없어요. 자바에서 그대로 옮기면 안 돼요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`compareTo`는 -1, 0, 1만 돌려줘야 한다"
> **사실**: 계약은 **부호**만 봐요. -5든 -1이든 "앞"이에요. 그래서 호출하는 쪽에서 `== -1`로 비교하면 안 되고 `< 0`으로 비교해야 해요. `String.compareTo`는 실제로 문자 코드 차이(예: -2)를 돌려줘요.

> [!bug] 🙅 흔한 오해: "`Comparator`를 주면 `TreeSet`이 `equals`로 중복을 거른다"
> **사실**: `TreeSet`·`TreeMap`은 `equals`를 부르지 않고 **비교자(또는 `compareTo`)가 0인지**만 봐요(퀴즈 2). 비교자의 기준이 `equals`보다 느슨하면 다른 원소가 사라져요.

> [!bug] 🙅 흔한 오해: "예외가 안 나면 비교자가 올바르다"
> **사실**: TimSort는 모순을 **발견할 때만** 예외를 던져요. 32개 미만이거나 모순이 드러나지 않는 데이터에서는 예외 없이 틀린 순서를 돌려줘요. 비교자는 반대칭·추이성을 코드로 따져 보고, 경계값(같은 값, `null`, 최솟값)을 넣은 테스트로 확인하세요.

### 🏭 20년차 실무 노트

- **`compareTo`·`compare` 직접 구현은 `Comparator` 조립으로 바꾸세요.** 손으로 쓴 `if (a.x < b.x) return -1; …` 사슬은 `null` 처리와 같은 값 처리에서 실수가 잦아요. `comparing(…).thenComparing(…)`은 읽기 쉽고 계약을 지키기 쉬워요.
- **정렬 기준에 쓰는 키는 정렬 동안 바뀌지 않아야 해요.** 공유 객체를 정렬하는 도중 다른 스레드가 정렬 키를 고치거나, "남은 시간"처럼 시각에 따라 변하는 값을 비교 중에 계산하면 계약 위반이 돼요. 정렬 전에 키를 스냅숏으로 떠 두세요.
- **DB 정렬과 자바 정렬의 순서가 다를 수 있어요.** DB의 콜레이션(대소문자·악센트 무시, 한글 정렬 규칙)과 `String.compareTo`는 달라요. "DB에서 정렬해 가져온 목록을 자바에서 이진 탐색"하면 엇나갈 수 있으니, 기준을 한쪽으로 통일하세요.

> [!danger] 🔥 실무 사고 — "상품 목록 정렬이 가끔 500 에러를 내요"
> **증상**: 상품 검색 API가 대부분 정상인데, 인기 카테고리에서만 가끔 `IllegalArgumentException: Comparison method violates its general contract!`로 500을 냈어요. 같은 요청을 다시 보내면 성공하기도 했어요. 개발 환경의 테스트 데이터(상품 20개)로는 한 번도 재현되지 않았어요.
> **원인**: "추천 점수" 비교자가 `(a, b) -> a.score() > b.score() ? -1 : 1`이었어요. 점수가 같으면 0이 아니라 1을 돌려줘 반대칭이 깨졌어요. 점수가 같은 상품이 많고 목록이 32개를 넘는 인기 카테고리에서만 TimSort가 모순을 발견했어요. 게다가 점수 일부가 캐시 갱신으로 정렬 도중 바뀌어서 재현이 들쭉날쭉했어요.
> **해결**: `Comparator.comparingDouble(Product::score).reversed().thenComparing(Product::id)`로 바꿔 같은 점수는 상품 ID로 결정되게 했어요. 정렬 전에 점수를 읽어 스냅숏 레코드로 감싸, 정렬 중에 값이 바뀌지 않게 했어요. 같은 값·`NaN`·대량 데이터를 넣은 비교자 단위 테스트도 추가했어요.
> **교훈**: 비교자는 같은 값에 0을 돌려줘야 하고, 정렬하는 동안 기준이 흔들리면 안 돼요. 그리고 작은 테스트 데이터로는 TimSort의 계약 검사에 닿지 않는다는 걸 기억하세요.

### 🎤 면접 포인트

> [!question]- Q. `Comparable`과 `Comparator`의 차이는? 정렬 기준을 여러 개 쓰려면?
> **답변 뼈대**: `Comparable`은 클래스가 직접 구현해 `compareTo`로 자신의 자연 순서를 정의하는 인터페이스이고, `String`·`Integer`·`LocalDate` 등이 구현합니다. `Comparator`는 정렬 대상과 분리된 비교 기준 객체라, 클래스를 고칠 수 없거나 여러 기준이 필요할 때 씁니다. 자바 8부터는 `Comparator.comparing`으로 키 기준 비교자를 만들고 `thenComparing`으로 다음 기준을 잇고, `reverseOrder`나 `nullsLast`로 방향과 `null` 처리를 조립합니다. 주의할 점은 `reversed()`가 그때까지의 체인 전체를 뒤집는다는 것, 뺄셈으로 비교하면 오버플로가 난다는 것, 그리고 같은 값에 0을 돌려주지 않는 등 계약을 어기면 TimSort가 `IllegalArgumentException`을 던질 수 있다는 것입니다.
> **꼬리 질문** → "`compareTo`가 `equals`와 일관돼야 하는 이유는?" → `TreeSet`·`TreeMap` 같은 정렬된 컬렉션은 `equals` 대신 비교 결과가 0인지로 같음을 판단합니다. `BigDecimal`의 1.0과 1.00처럼 `compareTo`는 0인데 `equals`는 `false`이면 `HashSet`에는 두 개, `TreeSet`에는 한 개가 들어가 컬렉션마다 동작이 달라집니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4.1): `Compare.java`(①~⑧), 퀴즈 1(`[ccc, bb, dd, a]`), 퀴즈 2(`2 B`), ⑧은 원소 32개에서 예외(31개 이하는 삽입 정렬만)
- JDK 25 소스: `java.lang.Comparable`(계약, "strongly recommended … consistent with equals"), `java.util.Comparator`(`comparing`·`thenComparing`·`reversed`·`nullsFirst`), `java.util.TimSort`(`MIN_MERGE = 32`, "Comparison method violates its general contract!", `@author Josh Bloch`), `Arrays.LegacyMergeSort`(`java.util.Arrays.useLegacyMergeSort`)
- Joshua Bloch, 『Effective Java』 3판 아이템 14(Comparable을 구현할지 고려하라) · `java.text.Collator` API
