---
id: "07-06"
title: StringBuilder와 StringBuffer
part: "[[07-00_핵심_클래스_지도]]"
level: 2
since: "1.0"
checked_jdk: 25
status: review
prereq: ["[[07-05_문자열_연결의_진화]]", "[[07-01_String_기초와_불변성]]"]
aliases: [StringBuilder, StringBuffer, 가변 문자열, mutable string, capacity, 용량, ensureCapacity, setLength, trimToSize, insert, delete, reverse, repeat, contentEquals, compareTo, 메서드 체이닝, 스레드 안전 문자열, synchronized, 락 제거, lock elision, AbstractStringBuilder, inflate]
tags: [java/core-classes, java/string, java/concurrency, level/2]
---

# 07-06. StringBuilder와 StringBuffer — 용량은 어떻게 커지고, 언제 무엇을 쓰나

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 반복문에서 문자열을 쌓을 땐 `StringBuilder`를 쓰라고 했어요(07-05).
> **이 노트**에서는 그 `StringBuilder`를 제대로 써요. 버퍼가 **어떤 규칙으로** 커지는지 직접 재 보고, 편집 API와 비교의 함정을 확인하고, 형님뻘인 `StringBuffer`와의 차이(동기화)가 실제로 어떤 결과와 비용을 만드는지 여러 스레드 실험과 속도 측정으로 봐요.
> **다음**은 `String`이 가진 메서드 총정리예요: [[07-07_String_API_총정리|07-07 String API 총정리]]
>
> **본편** 약 15분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2

## 1. 한 문장으로, 그리고 비유

> **`StringBuilder`는 내용을 바꿀 수 있는 문자열 버퍼예요. 내부 배열(용량)이 모자라면 대략 두 배로 키워 옮겨 담아요. `StringBuffer`는 같은 기능에 모든 메서드를 `synchronized`로 잠근 옛 버전(1.0)이고, `StringBuilder`(5)는 그 잠금을 뺀 버전이에요. 한 스레드에서 쓰는 거의 모든 경우 `StringBuilder`가 정답이에요.**

> [!tip] 🏭 자바 공장 비유 — 화이트보드, 그리고 자물쇠 달린 화이트보드
> `String`이 인쇄된 명함이라면(07-01) `StringBuilder`는 **화이트보드**예요. 쓰고, 지우고, 중간에 끼워 넣고, 다 되면 사진을 찍어(`toString()`) 명함으로 남겨요. 칸이 모자라면 **두 배 큰 보드**를 가져와 옮겨 적어요. `StringBuffer`는 같은 보드에 **자물쇠**를 달아서, 한 번에 한 사람만 펜을 잡게 했어요. 여러 사람이 동시에 쓸 때는 안전하지만, 혼자 쓸 때도 매번 자물쇠를 여닫아야 해요.
>
> **비유가 깨지는 지점**: 똑똑한 공장장(JIT)은 "이 보드는 이 방 밖으로 나간 적이 없다"는 걸 알아채면 **자물쇠를 아예 떼어 버려요**(락 제거). 그래서 `StringBuffer`가 늘 느린 건 아니에요(5절).

## 2. 왜 필요할까

- **누적**: 반복문에서 문자열을 쌓으면 `+=`는 O(n²)이에요(07-05). 빌더는 버퍼를 키워 가며 쌓으니 전체 O(n)이에요.
- **편집**: 중간에 끼워 넣기(`insert`), 지우기(`delete`), 바꾸기(`replace`), 뒤집기(`reverse`)를 새 문자열을 계속 만들지 않고 할 수 있어요.
- **옛 코드 읽기**: 오래된 코드와 라이브러리에는 `StringBuffer`가 많아요. 바꿔도 되는지 판단하려면 차이를 알아야 해요.

## 3. 버퍼는 어떻게 커질까

실습 `Capacity.java`예요.

```text
① 처음 capacity=16, new StringBuilder("abc").capacity()=19
② 커지는 순간: 16→34(length 17) 34→70(length 35) 70→142(length 71) 142→286(length 143)
               286→574(length 287) 574→1150(length 575)
③ 빈 빌더에 100글자 한 번에: capacity=100
④ new StringBuilder(1000): 끝까지 capacity=1000
⑤ setLength(0) 뒤 length=0, capacity=1150
⑥ trimToSize() 뒤 capacity=0
```

- **`length()`는 글자 수, `capacity()`는 버퍼 크기**예요. 기본 생성자는 16칸, 문자열을 주면 그 길이 + 16칸으로 시작해요.
- 모자라면 **기존 × 2 + 2**로 키워요(16 → 34 → 70 → …). 한 번에 더 많이 필요하면 필요한 만큼 키워요(③).
- 키울 때마다 새 배열에 **복사**하지만, 두 배씩 커지니 복사량을 다 더해도 최종 길이의 몇 배 수준이에요. 한 글자 붙이기의 평균 비용은 일정해요(분할 상환 O(1), 10-05의 `ArrayList`와 같은 원리).
- **크기를 대략 안다면 처음부터 정해 주세요**(④). 키우기·복사가 아예 없어요. 예: `new StringBuilder(rows.size() * 40)`.
- 이미 만든 빌더라면 `ensureCapacity(1000)`으로 "앞으로 이만큼은 들어가게" 미리 키울 수 있어요. 빈 빌더(16칸)에 `ensureCapacity(20)`을 부르면 20이 아니라 34(16 × 2 + 2), `ensureCapacity(1000)`이면 1000이 돼요(실측). 줄이지는 않아요.
- ⑤ `setLength(0)`은 **내용만** 지워요. 버퍼(1150칸)는 그대로 남아요. 빌더를 재사용하면 할당은 줄지만, 한 번 커진 버퍼가 계속 메모리를 잡고 있어요. `trimToSize()`는 버퍼를 내용 크기에 맞춰 줄여요.

> [!warning] ⚠️ 함정: 재사용하는 빌더가 메모리를 붙잡는다
> "할당을 줄이자"며 `ThreadLocal<StringBuilder>`나 필드에 빌더를 두고 `setLength(0)`으로 재사용하는 코드가 있어요. 어쩌다 한 번 10MB짜리 요청이 지나가면 그 스레드의 빌더는 **10MB 버퍼를 계속** 들고 있어요. 스레드가 200개면 2GB가 될 수도 있어요. 요즘 JVM에서 짧게 사는 빌더 할당은 매우 싸니(TLAB, 04-02) 재사용은 측정으로 효과가 확인될 때만 하고, 할 때는 크기 상한을 두세요.

**핵심 정리** — 기본 16칸, 모자라면 `×2+2`(또는 필요한 만큼). 크기를 알면 생성자로 미리. `setLength(0)`은 버퍼를 줄이지 않아요.

## 4. 편집 API와 비교의 함정

```java
StringBuilder sb = new StringBuilder("Hello World");
sb.insert(5, ",");                        // Hello, World
sb.replace(7, 12, "Java");                // Hello, Java
sb.append('!').append(25);                // Hello, Java!25
sb.deleteCharAt(sb.length() - 1);         // Hello, Java!2
sb.delete(sb.length() - 1, sb.length());  // Hello, Java!
sb.setCharAt(0, 'h');                     // hello, Java!
```

```text
① hello, Java! (length 12)
② reverse: 😀나가
③ repeat(21+): ababab----
④ a.equals(b)=false, a.compareTo(b)==0 → true, "same".contentEquals(a)=true, a.toString().equals(b.toString())=true
⑤ append가 돌려준 건 같은 객체? true
```

- 범위를 받는 메서드(`delete`, `replace`, `substring`)는 `String`처럼 **시작은 포함, 끝은 제외**예요.
- ② `reverse()`는 서로게이트 쌍을 한 덩어리로 다뤄서 이모지가 깨지지 않아요(07-04).
- ③ JDK 21부터 `repeat(CharSequence, n)`, `repeat(int codePoint, n)`이 있어요.
- ⑤ `append`, `insert` 등은 **자기 자신**을 돌려줘요. 그래서 `sb.append(a).append(b)`처럼 이어 쓸 수 있어요(메서드 체이닝). 새 객체가 아니에요.
- ④ **`StringBuilder`는 `equals`를 재정의하지 않아요.** 내용이 같아도 `false`예요(07-01 퀴즈). 내용 비교는 `compareTo(…) == 0`(11+), `"문자열".contentEquals(sb)`, 또는 `toString()` 후 `equals`로 하세요.

> [!example]- 🔮 예측해 보기: 출력은? (클릭해서 정답 확인)
> ```java
> StringBuilder sb = new StringBuilder("ab");
> StringBuilder same = sb.append("c");
> same.append("d");
> String snapshot = sb.toString();
> sb.append("e");
> System.out.println(sb + " " + same + " " + snapshot);
> ```
> **정답**: `abcde abcde abcd`
> **해설**: `append`는 같은 객체를 돌려주니 `sb`와 `same`은 **하나의 빌더**예요. `toString()`은 그 순간의 내용을 **복사한 새 `String`** 이라, 이후 빌더가 바뀌어도 `snapshot`은 그대로예요. 빌더는 공유하면 같이 바뀌고, 결과 문자열은 불변이에요.

**핵심 정리** — 편집 메서드는 자기 자신을 반환(체이닝). `toString()`은 그 순간의 불변 사본. `equals`는 내용 비교가 아니니 `compareTo`·`contentEquals`로.

## 5. `StringBuilder` vs `StringBuffer`

### 여러 스레드가 같이 쓰면

실습 `Threads.java`는 스레드 4개가 같은 빌더에 `'x'`를 10만 번씩 붙여요. 정상이라면 40만 글자예요.

```text
StringBuilder  기대 길이 400,000 → 실제 157,876, 예외 0개
StringBuffer   기대 길이 400,000 → 실제 400,000, 예외 0개
StringBuilder  기대 길이 400,000 → 실제 148,967, 예외 0개
StringBuffer   기대 길이 400,000 → 실제 400,000, 예외 0개
StringBuilder  기대 길이 400,000 → 실제 363,505, 예외 0개
StringBuffer   기대 길이 400,000 → 실제 400,000, 예외 0개
```

`StringBuilder`는 매번 **글자를 잃어버렸어요.** `append`가 "현재 길이 읽기 → 그 자리에 쓰기 → 길이 늘리기"로 이루어지는데, 여러 스레드가 같은 길이를 읽고 같은 자리에 덮어쓰기 때문이에요. 버퍼를 키우는 순간과 겹치면 `ArrayIndexOutOfBoundsException`이 나기도 해요. `StringBuffer`는 메서드마다 잠그니 정확히 40만이에요 → [[13-05_경쟁_조건과_임계_영역|13-05 경쟁 조건과 임계 영역]]

### 혼자 쓸 때의 비용

```text
(2천만 번 append, 대략적 비교)
         local: Builder   │ Buffer      shared: Builder │ Buffer
1회차      89 ms         │  564 ms           68 ms     │  558 ms
3회차      63 ms         │   34 ms           50 ms     │  555 ms
5회차      62 ms         │   65 ms           76 ms     │  530 ms
```

실습 `Speed.java`예요. 한 스레드만 쓰는데도 `StringBuffer`는 **잠금 비용**을 내요. 흥미로운 건 `local` 쪽이에요. 메서드 안에서만 쓰고 밖으로 나가지 않는 `StringBuffer`는 JIT이 충분히 최적화한 3회차부터 `StringBuilder`만큼 빨라졌어요. JIT이 "이 객체는 다른 스레드가 볼 수 없다"(탈출 분석)는 걸 증명하고 **잠금을 지운** 거예요. 반면 `static` 필드에 둔 `shared` 버퍼는 다른 스레드가 볼 수 있으니 잠금이 남아 끝까지 7~8배 느렸어요 → [[17-03_JIT_최적화_기법|17-03 JIT 최적화 기법]]

### 그래서 무엇을 쓰나

| 상황 | 선택 |
|---|---|
| 메서드 안에서 문자열 쌓기(거의 모든 경우) | **`StringBuilder`** |
| 여러 스레드가 결과를 모아야 함 | 스레드마다 자기 `StringBuilder` → 마지막에 합치기, 또는 `ConcurrentLinkedQueue`·`Collectors.joining` |
| 옛 API가 `StringBuffer`를 요구(`Matcher.appendReplacement` 옛 버전 등) | `StringBuffer`(JDK 9부터 `StringBuilder` 버전도 있음) |

> [!warning] ⚠️ 함정: `StringBuffer`라고 "여러 단계 작업"까지 안전하진 않아요
> 메서드 **하나하나**가 잠길 뿐이에요. `if (buf.length() < 100) buf.append(x);`는 `length()`와 `append()` 사이에 다른 스레드가 끼어들 수 있어요. 여러 단계를 한 덩어리로 지키려면 바깥에서 따로 잠가야 해요. 그래서 실무에서 공유 `StringBuffer`가 정답인 경우는 드물어요.

**핵심 정리** — 공유하면 `StringBuilder`는 글자를 잃고, `StringBuffer`는 메서드 단위로 안전. 혼자 쓰면 `StringBuffer`는 잠금 비용(JIT이 지우기도 함). 기본은 `StringBuilder`, 스레드 간에는 빌더를 공유하지 말기.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `StringBuilder` = 가변 문자열 버퍼(5+), `StringBuffer` = 같은 기능 + 모든 메서드 `synchronized`(1.0)
> 2. 기본 용량 16, 모자라면 `×2+2` 또는 필요한 만큼 → 크기를 알면 `new StringBuilder(n)`
> 3. `setLength(0)`은 내용만 지움(버퍼 유지) — 재사용 빌더는 큰 버퍼를 붙잡을 수 있음
> 4. `append`·`insert` 등은 자기 자신 반환(체이닝), `toString()`은 불변 사본
> 5. `equals` 미재정의 → `compareTo`(11+)·`contentEquals`로 비교
> 6. 공유 시 `StringBuilder`는 글자 유실·예외, `StringBuffer`도 여러 단계 작업은 보장 못 함
> 7. 혼자 쓰면 `StringBuilder`. 탈출하지 않는 `StringBuffer`는 JIT이 잠금을 지우기도 함

## 7. ✅ 스스로 설명해 보기

- [ ] `length()`와 `capacity()`의 차이, 그리고 용량이 커지는 규칙을 말할 수 있다
- [ ] 빌더를 `setLength(0)`으로 재사용할 때의 메모리 위험을 말할 수 있다
- [ ] 두 빌더의 내용을 비교하는 올바른 방법을 말할 수 있다
- [ ] `StringBuffer`가 필요한 경우와 그래도 부족한 경우를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 용량 변화 (클릭해서 정답 확인)
> ```java
> StringBuilder sb = new StringBuilder("hello");      // length 5
> System.out.print(sb.capacity() + " ");
> sb.append("x".repeat(17));                           // length 22
> System.out.print(sb.capacity() + " ");
> sb.append("y".repeat(40));                           // length 62
> System.out.println(sb.capacity());
> ```
> **정답**: `21 44 90`
> **해설**: 문자열을 주면 길이 + 16 = 21칸으로 시작해요. 22칸이 필요해지면 21 × 2 + 2 = 44(필요한 22보다 크니 44). 62칸이 필요해지면 44 × 2 + 2 = 90. 규칙은 "**두 배 + 2와 필요한 크기 중 큰 쪽**"이에요.

> [!example]- 🧩 퀴즈 2: 이 캐시의 버그는? (클릭해서 정답 확인)
> ```java
> Set<StringBuilder> seen = new HashSet<>();
> StringBuilder key = new StringBuilder();
> for (String part : List.of("a", "b", "a")) {
>     key.setLength(0);
>     key.append("user:").append(part);
>     if (!seen.add(key)) System.out.println("중복: " + key);
> }
> System.out.println(seen.size());
> ```
> **정답**: 두 번째부터 매번 `중복: user:b`, `중복: user:a`를 출력하고 크기는 `1`이에요.
> **해설**: 처음에 `key` 객체가 그대로 들어갔고, `StringBuilder`는 `equals`·`hashCode`가 "같은 객체인가" 기준이라 같은 객체를 다시 넣으면 항상 "이미 있음"이에요. 게다가 들어간 키의 **내용이 계속 바뀌어요**(07-01의 가변 키 문제). 집합에는 `key.toString()`(불변 `String`)을 넣어야 해요. 그러면 출력은 `중복: user:a` 한 번, 크기는 `2`예요.

> [!success] ➡️ 다음 노트
> [[07-07_String_API_총정리|07-07 String API 총정리]] — `strip`과 `trim`, `isBlank`, `lines`, `repeat`, `formatted`… 버전별로 추가된 메서드를 한 번에 정리해요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`AbstractStringBuilder`의 필드와 UTF16 승격, 용량 계산, `toString`의 복사, `StringBuffer`의 `toStringCache`, 잠금 제거) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/07-06/` (`Capacity.java`, `Api.java`, `Threads.java`, `Speed.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/07-06
> javac -d out *.java
> java -cp out Capacity
> java -cp out Api
> java -cp out Threads        # 실행할 때마다 StringBuilder 쪽 숫자가 달라요
> java -cp out Speed
> java -XX:-EliminateLocks -cp out Speed    # 잠금 제거를 끄면 local Buffer도 끝까지 느림(이 기계 500~600ms)
> ```

### 🔬 내부 동작

#### `AbstractStringBuilder` — 둘의 공통 부모

`StringBuilder`와 `StringBuffer`는 모두 `AbstractStringBuilder`를 상속해요(5부터). JDK 25의 필드는 이래요.

```java
byte[] value;          // 버퍼(String처럼 LATIN1 또는 UTF16, 07-03)
byte coder;            // 0 = LATIN1, 1 = UTF16
boolean maybeLatin1;   // UTF16인데 지운 적이 있어 다시 LATIN1로 줄일 수 있을지도
int count;             // 실제 글자 수 = length()
```

빌더도 처음엔 1바이트 모드(LATIN1)예요. 라틴-1 밖의 글자(한글, 이모지)를 **하나라도** 붙이는 순간 버퍼 전체를 2바이트 모드로 **승격**(inflate)하고, 그 뒤로는 돌아가지 않아요. `toString()`은 빌더가 LATIN1이면 그대로 복사하고, UTF16이면서 글자를 지운 적이 있으면(`maybeLatin1`) 그때 다시 1바이트로 **압축을 시도**해요. 그래서 "같은 내용이면 같은 `coder`"라는 `String`의 약속(07-03 🔬)이 지켜져요.

#### 용량 계산

```java
int length = ArraysSupport.newLength(oldLength, growth, oldLength + (2 << coder));
```

"필요한 만큼(`growth`)"과 "기존 길이 + 2글자분"(즉 글자 수로 두 배 + 2) 중 큰 쪽만큼 늘려요. `ArraysSupport.newLength`는 `ArrayList`도 쓰는 공용 계산으로, 배열 최대 길이(06-14의 `Integer.MAX_VALUE - 8`)를 넘지 않게 조정해요.

#### `toString()`은 항상 복사

```java
public String toString() {
    if (length() == 0) return "";
    // Create a copy, don't share the array
    return new String(this, null);
}
```

빌더의 배열을 `String`에 그대로 넘기면, 빌더를 계속 고칠 때 "불변"이어야 할 `String`이 바뀌어 버려요(07-01). 그래서 항상 복사해요. `StringBuffer`는 `toStringCache` 필드에 마지막 결과의 배열을 기억해 두고, 내용이 바뀌지 않았다면 그 배열을 **같이 쓰는 새 `String`** 을 돌려줘요. 배열 복사는 아끼지만 `String` 객체는 매번 새로 만들어서 `buf.toString() == buf.toString()`은 `false`예요(모든 수정 메서드가 이 캐시를 비워요).

#### 잠금 제거(lock elision)

C2 컴파일러는 **탈출 분석**으로 객체가 메서드 밖(필드, 다른 스레드)으로 나가지 않는다는 걸 증명하면, 그 객체에 대한 `synchronized`를 지워요(`-XX:+EliminateLocks`, 기본 켜짐). 실습의 `local` `StringBuffer`가 3회차부터 빨라진 이유예요. 처음 두 회차가 느렸던 건 C2가 먼저 **반복문만** 따로 컴파일(OSR, 실행 중인 반복문을 기계어로 갈아 끼우기)했기 때문이에요. 그때는 `StringBuffer`가 이미 인터프리터에서 만들어진 상태라 "이 메서드 안에서만 쓰인다"를 증명할 수 없어 잠금이 남았고, 메서드 전체가 C2로 컴파일된 3회차부터 잠금이 사라졌어요(`-XX:+PrintCompilation`으로 확인). 예전에는 **편향 잠금**(biased locking)이 "한 스레드만 쓰는 잠금"을 싸게 만들어 줬지만, JDK 15에서 기본으로 꺼지고(JEP 374) 이후 제거됐어요. 그래서 `static` 필드처럼 탈출하는 `StringBuffer`는 매번 실제 잠금 비용을 내요(`shared` 약 530ms) → [[13-07_synchronized의_내부|13-07 synchronized의 내부]]

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | `StringBuffer`(모든 메서드 `synchronized`) | JDK 1.0 |
| 5 | `StringBuilder`, 공통 부모 `AbstractStringBuilder`, `+`가 `StringBuilder`로 컴파일 | JDK 5 |
| 9 | 내부 `byte[]` + `coder`(Compact Strings) | JEP 254 |
| 11 | `StringBuilder`·`StringBuffer`가 `Comparable` 구현(`compareTo`) | JDK 11 |
| 15 | 편향 잠금 기본 꺼짐 → 탈출하는 `StringBuffer`의 잠금 비용이 그대로 드러남 | JEP 374 |
| 15 | `CharSequence.isEmpty()` 기본 메서드 | JDK 15 |
| 21 | `repeat(CharSequence, int)`, `repeat(int, int)` | JDK 21 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`StringBuffer`는 스레드 안전하니 공유해도 된다"
> **사실**: 메서드 **하나** 단위로만 안전해요. "확인하고 붙이기", "여러 번 붙여서 한 줄 만들기"처럼 여러 호출이 한 덩어리여야 하는 작업은 다른 스레드의 글자가 중간에 끼어들 수 있어요. 공유 버퍼보다 **스레드마다 따로 만들고 합치는** 설계가 안전하고 빨라요.

> [!bug] 🙅 흔한 오해: "`StringBuilder`를 재사용하면 항상 빠르다"
> **사실**: 짧게 쓰고 버리는 빌더의 할당은 TLAB 덕분에 매우 싸고, 젊은 세대 GC는 죽은 객체를 거의 비용 없이 치워요(16-04). 재사용은 버퍼가 크고 자주 만들어지는 특수한 경우에만 의미가 있고, 큰 버퍼를 붙잡는 부작용이 있어요(3절 함정).

### 🏭 20년차 실무 노트

- **초기 용량은 "대략"이면 충분해요.** 정확히 맞출 필요는 없고, 자릿수만 맞아도 키우기·복사가 대부분 사라져요. `rows.size() * 평균 행 길이` 정도면 돼요.
- **`StringBuffer`를 발견하면 공유되는지부터 보세요.** 메서드 지역 변수라면 `StringBuilder`로 바꿔도 동작이 같아요. 필드나 다른 스레드에 넘겨진다면, 바꾸기 전에 실제로 동시 접근이 있는지 확인하세요.
- **로그·직렬화 라이브러리의 "빌더 풀"은 크기 상한을 확인하세요.** 큰 요청 한 번에 커진 버퍼가 스레드 수만큼 남는 메모리 문제는 실제로 자주 보고돼요.

> [!danger] 🔥 실무 사고 — "로그 줄이 서로 섞여서 찍혀요"
> **증상**: 배치 작업의 진행 로그가 `[작업3] 처[작업1] 처리 완료리 완료`처럼 섞여서 남았어요. 가끔 `ArrayIndexOutOfBoundsException`도 났어요.
> **원인**: 진행 상황을 모으는 공용 `StringBuilder` 필드에 여러 작업 스레드가 `append`하고 있었어요. 한 줄을 만들 때 `append`를 서너 번 나눠 불렀는데, 스레드끼리 그 사이에 끼어들었어요. `StringBuffer`로 바꿔 예외는 사라졌지만 **줄이 섞이는 문제는 그대로**였어요(메서드 단위로만 잠기니까요).
> **해결**: 각 스레드가 자기 줄을 지역 `StringBuilder`로 완성한 뒤 `String`으로 만들어 동시성 큐에 넣고, 출력은 한 곳에서 했어요. 사실 이런 진행 로그는 로깅 프레임워크(줄 단위로 안전하게 기록)에 맡기는 게 정답이었어요.
> **교훈**: "스레드 안전한 클래스"를 써도 **여러 호출을 묶은 작업**은 안전하지 않아요. 공유를 없애는 게 잠그는 것보다 쉬워요.

### 🎤 면접 포인트

> [!question]- Q. `String`, `StringBuilder`, `StringBuffer`의 차이는?
> **답변 뼈대**: `String`은 불변이라 변경할 때마다 새 객체가 생기고, 대신 공유·캐싱·스레드 안전성의 이점이 있습니다. `StringBuilder`와 `StringBuffer`는 내부 버퍼를 직접 수정하는 가변 클래스로, 버퍼가 부족하면 대략 두 배로 늘려 복사합니다. `StringBuffer`는 JDK 1.0부터 있던 클래스로 모든 메서드가 `synchronized`라 메서드 단위로 스레드 안전하지만 잠금 비용이 있고, JDK 5에서 동기화를 뺀 `StringBuilder`가 추가됐습니다. 단일 스레드에서는 `StringBuilder`를 쓰고, 여러 스레드라도 빌더를 공유하기보다 스레드별로 만들고 결과를 합치는 편이 좋습니다.
> **꼬리 질문** → "`StringBuffer`는 항상 느린가요?" → 객체가 메서드 밖으로 탈출하지 않으면 JIT이 탈출 분석으로 잠금을 제거해 `StringBuilder`와 비슷해질 수 있습니다. 하지만 필드처럼 공유 가능한 객체는 잠금 비용이 그대로 남습니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, 2코어): `Capacity.java`(16→34→70→…→1150, 한 번에 100글자는 100, `setLength(0)` 후 1150 유지, `trimToSize` 후 0), `Api.java`(①\~⑤), `Threads.java`(`StringBuilder` 14\~36만 / `StringBuffer` 40만), `Speed.java`(shared Buffer 약 530ms vs Builder 50\~90ms, local Buffer는 3회차부터 비슷, `-XX:-EliminateLocks`면 local Buffer도 500\~600ms 유지), 퀴즈 1·2와 예측 코드 실행
- JDK 25 소스: `AbstractStringBuilder`(필드, `maybeLatin1` 주석, `newCapacity`), `StringBuilder.toString()`("Create a copy, don't share the array"), `StringBuffer.toStringCache`, `String(AbstractStringBuilder, Void)`의 압축 시도
- `StringBuilder`·`StringBuffer` Javadoc(동기화 설명, `@since 21`의 `repeat`) · JEP 254 · JEP 374
