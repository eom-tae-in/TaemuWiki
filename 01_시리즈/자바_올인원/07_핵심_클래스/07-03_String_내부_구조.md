---
id: "07-03"
title: String 내부 구조
part: "[[07-00_핵심_클래스_지도]]"
level: 3
since: "9"
checked_jdk: 25
status: review
prereq: ["[[07-01_String_기초와_불변성]]", "[[07-02_String_Pool과_intern]]", "[[01-06_문자의_표현]]"]
aliases: [String 메모리, String 크기, Compact Strings, 컴팩트 스트링, JEP 254, coder, LATIN1, UTF16, "byte[] value", CompactStrings, 해시 캐싱, hash caching, hashIsZero, String.hashCode 31, 해시 충돌, 문자열 중복 제거, String Deduplication, UseStringDeduplication, Compact Object Headers, 클래스 히스토그램, gcClassHistogram]
tags: [java/core-classes, java/string, java/jvm, level/3]
---

# 07-03. String 내부 구조 — `byte[]`, Compact Strings, 해시 캐싱, 중복 제거

> [!abstract] 🧭 이 노트의 자리
> **앞에서** `String`은 불변이고(07-01), 리터럴은 풀에서 공유된다는 걸 봤어요(07-02).
> **이 노트**에서는 `String` 객체를 열어 봐요. 글자가 실제로 어떤 배열에 몇 바이트로 들어 있는지 **JVM 안에서 직접 재고**, 영어만 있을 때와 한글이 섞였을 때 메모리가 어떻게 달라지는지(Compact Strings), `hashCode()`가 왜 두 번째부터 공짜인지, GC가 같은 내용의 배열을 어떻게 합쳐 주는지(문자열 중복 제거) 실험으로 확인해요.
> **다음**은 그 글자 하나하나, `char`와 유니코드예요: [[07-04_char와_유니코드|07-04 char와 유니코드]]
>
> **본편** 약 18분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3

## 1. 한 문장으로, 그리고 비유

> **JDK 9부터 `String`은 글자를 `byte[]`에 담고, `coder` 필드로 "한 글자 = 1바이트(LATIN1)"인지 "한 글자 = 2바이트(UTF16)"인지 표시해요. 모든 글자가 라틴-1(영어·숫자·서유럽 문자) 범위면 1바이트씩, 한 글자라도 벗어나면 전체를 2바이트씩 저장해요. 그리고 `hashCode()`는 처음 한 번만 계산해 필드에 저장해 둬요.**

> [!tip] 🏭 자바 공장 비유 — 칸 크기가 정해진 부품 상자
> 공장은 글자들을 **칸이 줄지어 있는 상자**(`byte[]`)에 담아요. 상자는 두 종류예요. 영어·숫자만 담는 **좁은 칸 상자**(칸당 1바이트)와 무엇이든 담는 **넓은 칸 상자**(칸당 2바이트). 상자 겉에 "좁은 칸/넓은 칸" 라벨(`coder`)을 붙여 둬요. 문제는 한 상자 안에서 칸 크기를 섞을 수 없다는 거예요. 영어 19글자에 `€` 하나만 들어가도 **상자 전체가 넓은 칸**이 돼요.
>
> **비유가 깨지는 지점**: 상자 말고도 **포장비**가 있어요. `String` 객체 자체와 배열의 머리(header)가 글자 수와 상관없이 수십 바이트를 차지해서, 짧은 문자열은 내용보다 포장이 더 커요(3절).

## 2. 왜 필요할까 — 힙의 큰 몫이 문자열이다

JDK 8까지 `String`은 `char[]`(글자당 2바이트)에 글자를 담았어요. 그런데 실제 애플리케이션의 힙을 조사해 보니 **문자열이 힙 사용량의 큰 부분**이었고, 그 대부분이 JSON 필드 이름, 키, URL, 로그처럼 **라틴-1 문자만** 담고 있었어요(JEP 254의 동기). 2바이트 중 1바이트는 항상 0이었던 거죠. JDK 9의 Compact Strings는 이 낭비를 없애려고 내부 표현을 바꿨어요. 공개 API는 하나도 바뀌지 않았고요.

한국어 서비스 개발자에게는 반대 방향의 교훈도 있어요. **한글이 들어간 문자열은 여전히 글자당 2바이트**예요. "JDK를 올리면 문자열 메모리가 절반"이 우리 데이터에서도 맞는지는 재 봐야 알아요.

## 3. 실제로 재 보기 — 20글자 문자열 10만 개

실습 `Layout.java`는 문자열 10만 개를 만들기 전과 후에 JVM 안에서 **클래스 히스토그램**(`jcmd <pid> GC.class_histogram`과 같은 기능)을 찍어서, 늘어난 `String`과 `byte[]`의 개수와 바이트를 나눠요.

```text
latin   "user-100000000000007"   String 하나당 24.0바이트   byte[] 하나당 40.0바이트
korean  "회원-10000000000000007"  String 하나당 24.0바이트   byte[] 하나당 56.0바이트
mixed   "user-10000000000007€"   String 하나당 24.0바이트   byte[] 하나당 56.0바이트
-XX:-CompactStrings  latin       String 하나당 24.0바이트   byte[] 하나당 56.0바이트
-XX:+UseCompactObjectHeaders latin  String 24.0바이트       byte[] 하나당 32.0바이트
```

| 경우 | `String` | `byte[]` | 합계 | 계산 |
|---|---|---|---|---|
| 라틴-1만 20글자 | 24 | 40 | **64B** | 배열 머리 16 + 글자 20×1 = 36 → 8의 배수로 40 |
| 한글 포함 20글자 | 24 | 56 | **80B** | 배열 머리 16 + 글자 20×2 = 56 |
| 끝에 `€` 하나 | 24 | 56 | **80B** | 한 글자 때문에 전체가 UTF16 |
| Compact Strings 끔 | 24 | 56 | **80B** | JDK 8처럼 항상 2바이트 |
| Compact Object Headers | 24 | 32 | **56B** | 배열 머리가 12바이트로 줄어 12 + 20 = 32 |

- **`String` 객체는 항상 24바이트**예요. 객체 머리 + `value` 참조 + `hash`(int) + `coder`·`hashIsZero`(1바이트씩, 그리고 JVM이 몰래 넣는 내부 플래그 1바이트)를 8바이트 단위로 맞춘 크기예요.
- **내용 배열**이 글자 수 × 1 또는 2바이트 + 배열 머리 16바이트예요. 객체는 8바이트 단위로 정렬되니 반올림돼요.
- **20글자 영어 문자열 하나에 64바이트**. 글자 자체는 20바이트인데 포장이 44바이트예요. 짧은 문자열 수백만 개를 들고 있는 캐시가 생각보다 큰 이유예요.
- `mixed`처럼 **한 글자만** 라틴-1 밖이어도 배열 전체가 2바이트 모드예요.
- JDK 25에서 정식 기능이 된 **Compact Object Headers**(JEP 519, 아직 기본은 꺼짐)를 켜면 객체 머리가 작아져 배열이 8바이트 줄었어요 → [[15-14_객체의_메모리_레이아웃|15-14 객체의 메모리 레이아웃]]

> [!warning] ⚠️ 함정: `length()`는 "바이트 수"도 "눈에 보이는 글자 수"도 아니에요
> 내부는 `byte[]`지만 `length()`는 `value.length >> coder`, 즉 **`char` 단위 개수**를 돌려줘요(UTF16이면 배열 길이를 2로 나눔). 그래서 위 세 문자열은 모두 `length()`가 20이에요. 한편 이모지처럼 `char` 두 개로 표현되는 글자는 `length()`가 2예요. 바이트 수가 필요하면 `getBytes(StandardCharsets.UTF_8).length`처럼 **인코딩을 정해서** 세야 해요 → [[07-04_char와_유니코드|07-04 char와 유니코드]]

**핵심 정리** — `String` 24바이트 + `byte[]`(16 + 글자 수 × 1 또는 2, 8바이트 정렬). 라틴-1만이면 1바이트, 한 글자라도 벗어나면 전체 2바이트. 짧은 문자열은 포장비가 내용보다 커요.

## 4. `hashCode()` — 한 번 계산하고 저장해 둔다

```text
1번째 hashCode() = 589003776  (27,667,276 ns)
2번째 hashCode() = 589003776  (269 ns)
3번째 hashCode() = 589003776  (244 ns)
복사본의 첫 hashCode()  (23,838,790 ns)
```

실습 `Hash.java`예요. 2천만 글자 문자열의 첫 `hashCode()`는 약 27ms가 걸렸지만, 두 번째부터는 약 0.0003ms예요. 계산 결과를 `hash` 필드에 저장해 두고 그대로 돌려주거든요. 불변이라 내용이 바뀌지 않으니 가능한 최적화예요(07-01). 다만 **객체마다** 따로 저장하니, 내용이 같아도 다른 객체(복사본)는 다시 계산해요.

계산 공식은 Javadoc에 정해져 있어요(자바 1.2부터 바뀌지 않았어요).

```text
s[0]×31^(n−1) + s[1]×31^(n−2) + … + s[n−1]      (int 범위를 넘으면 그냥 넘침)
```

```text
"Ab" = 2113, 직접 계산 = 2113, "BC" = 2113  ← 충돌!
```

공식이 공개돼 있고 단순하니 **같은 해시를 갖는 다른 문자열**을 쉽게 만들 수 있어요(`'A'×31 + 'b'` = `'B'×31 + 'C'`). 해시 충돌은 `equals`가 최종 판정하니 정확성 문제는 없지만, 일부러 충돌하는 키를 대량으로 보내는 공격(Hash DoS)이 있었어요. `HashMap`은 JDK 8부터 한 칸에 충돌이 많이 쌓이면 연결 리스트를 **트리로 바꿔서** 이 공격을 완화해요 → [[10-09_HashMap_동작_원리|10-09 HashMap 동작 원리]]

### 해시가 진짜 0이면? — `hashIsZero`

`hash` 필드의 기본값이 0이라, 예전에는 "0 = 아직 계산 안 함"으로 썼어요. 그러면 해시가 **진짜로 0인** 문자열은 매번 다시 계산했어요. JDK 13부터 `hashIsZero` 필드를 따로 둬서 이 경우도 캐시해요.

```text
"".hashCode() = 0
"f5a5a608".hashCode() = 0
해시 0인 2천만 글자, 1번째 hashCode() = 0  (26,116,763 ns)
해시 0인 2천만 글자, 2번째 hashCode() = 0  (263 ns)
```

> [!example]- 🔮 예측해 보기: 해시 0인 문자열을 이어 붙이면? (클릭해서 정답 확인)
> `"f5a5a608".hashCode()`가 0이라면, `"f5a5a608".repeat(2_500_000).hashCode()`는?
>
> **정답**: `0`
> **해설**: 공식을 풀면 `h(A+B) = h(A) × 31^len(B) + h(B)`예요. 두 조각의 해시가 모두 0이면 이어 붙인 결과도 0이에요. 실습은 이 성질로 "해시가 0인 거대한 문자열"을 만들어 `hashIsZero`의 효과를 보여 줘요. 공격자도 같은 성질을 이용해 해시가 같은 키를 무한히 만들 수 있어요.

**핵심 정리** — `hashCode()`는 객체마다 첫 호출 때 계산해 `hash`에 저장(진짜 0이면 `hashIsZero`). 공식(31 곱하기)이 공개돼 있어 충돌을 만들기 쉽지만, 정확성은 `equals`가 지켜요.

## 5. 문자열 중복 제거 — GC가 같은 내용의 배열을 합쳐 준다

DB나 JSON에서 읽은 "상태", "국가 코드" 같은 값은 내용은 몇 가지뿐인데 객체는 수십만 개예요. 07-02의 `intern()`이나 정규화 맵은 **코드를 고쳐야** 해요. G1 GC의 **문자열 중복 제거**는 코드를 고치지 않고 JVM 옵션 하나로 비슷한 효과를 내요.

```text
=== 기본 (내용 10가지, String 30만 개를 붙잡고 있음)
GC 여러 번 뒤 byte[] 39,024,136바이트
서로 같은 객체? false, equals? true

=== -XX:+UseStringDeduplication
GC 여러 번 뒤 byte[] 593,888바이트  (String 300,000개는 그대로)
서로 같은 객체? false, equals? true
```

실습 `Dedup.java`예요. 약 39MB였던 내용 배열이 0.6MB로 줄었어요. 동작 방식이 `intern()`과 달라요.

| | `intern()`·정규화 맵 | 문자열 중복 제거 |
|---|---|---|
| 무엇을 합치나 | **`String` 객체**를 대표 하나로 | 객체는 그대로, 안의 **`byte[]`만** 공유 |
| 코드 수정 | 필요 | 불필요(JVM 옵션) |
| `==` 결과 | 대표를 쓰면 `true` | 여전히 `false`(다른 객체) |
| 언제 | 호출하는 즉시 | GC가 오래 살아남은 문자열을 골라 **백그라운드에서** |
| 절약 | 객체 24B + 배열 | 배열만(객체 24B씩은 남음) |

오래 살아남는(GC를 몇 번 견딘) 문자열만 대상이라 금방 버려지는 문자열에는 비용을 쓰지 않아요. 처음엔 G1 전용이었고(Shenandoah도 일찍 지원), JDK 17에서 구현을 새로 만든 뒤 JDK 18에서 Serial·Parallel·ZGC도 지원하게 됐어요.

**핵심 정리** — `-XX:+UseStringDeduplication`: GC가 오래 사는 문자열의 같은 내용 `byte[]`를 하나로 합쳐요. 객체는 그대로라 `==`는 안 바뀌고, 코드 수정 없이 켤 수 있어요.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `String` = 24바이트 객체 + `byte[] value`(+ `coder`, `hash`, `hashIsZero`)
> 2. Compact Strings(9): 모두 라틴-1이면 글자당 1바이트(LATIN1), 한 글자라도 벗어나면 전체 2바이트(UTF16). 한글 문자열은 2바이트
> 3. 20글자 영어 문자열 ≈ 64바이트 — 짧은 문자열은 포장(머리·정렬)이 내용보다 큼
> 4. `length()` = `char` 수(`value.length >> coder`). 바이트 수는 인코딩을 정해서 `getBytes(…)`
> 5. `hashCode()`: 객체마다 첫 호출에 계산해 저장, 해시 0도 `hashIsZero`로 캐시(13). 공식 `31` 곱하기라 충돌 만들기 쉬움
> 6. `-XX:+UseStringDeduplication`: GC가 같은 내용의 `byte[]`를 합침(객체는 그대로)

## 7. ✅ 스스로 설명해 보기

- [ ] JDK 8과 JDK 9+의 `String` 내부 표현 차이를 말할 수 있다
- [ ] 영어 19글자 + `€` 하나인 문자열이 왜 2바이트 모드인지 말할 수 있다
- [ ] 두 번째 `hashCode()`가 빠른 이유와 `hashIsZero`가 필요한 이유를 말할 수 있다
- [ ] `intern()`과 문자열 중복 제거의 차이를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 대략 몇 바이트일까요? (JDK 25 기본 설정, 64비트) (클릭해서 정답 확인)
> ```java
> String a = "hello";          // 5글자, 라틴-1
> String b = "안녕하세요";      // 5글자, 한글
> ```
> 리터럴이라는 점은 무시하고, `String` 객체 + 내용 배열만 세어 보세요.
>
> **정답**: `a` ≈ 24 + 24 = **48바이트**, `b` ≈ 24 + 32 = **56바이트**
> **해설**: `a`의 배열은 머리 16 + 5 = 21 → 8의 배수로 24. `b`는 머리 16 + 5×2 = 26 → 32. `String` 객체는 둘 다 24예요. 짧을수록 머리와 정렬의 비중이 커서 "한글이면 2배"가 그대로 나타나지는 않아요. 정확한 숫자가 필요하면 실습처럼 클래스 히스토그램으로 재세요.

> [!example]- 🧩 퀴즈 2: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> (가) `-XX:+UseStringDeduplication`을 켜면 `new String("a") == new String("a")`가 `true`가 될 수 있다
> (나) `"Aa".hashCode() == "BB".hashCode()`는 `true`다
> (다) 한 번 `hashCode()`를 부른 `String`은 다른 스레드에서 불러도 다시 계산하지 않을 수 있다
> (라) 문자열에 한글이 하나라도 있으면 `length()`가 두 배가 된다
>
> **정답**: (나), (다)
> **해설**: (가) 중복 제거는 **배열만** 공유하고 객체는 그대로라 `==`는 절대 바뀌지 않아요. (나) `'A'×31 + 'a'` = 65×31 + 97 = 2112, `'B'×31 + 'B'` = 66×31 + 66 = 2112. 유명한 충돌 쌍이에요. (다) `hash` 필드는 동기화 없이 쓰이지만, 어느 스레드가 계산해도 같은 값이라 안전한 "무해한 경쟁"이에요(🔎). 다른 스레드가 이미 저장된 값을 보면 다시 계산하지 않고, 아직 못 봤으면 한 번 더 계산할 뿐이에요. (라) `length()`는 `char` 수라 인코딩 모드와 상관없어요.

> [!success] ➡️ 다음 노트
> [[07-04_char와_유니코드|07-04 char와 유니코드]] — `char`는 정말 "글자 하나"일까요? 코드 포인트, 서로게이트 쌍, 그리고 이모지의 `length()`가 2인 이유를 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`COMPACT_STRINGS`와 JIT, `StringLatin1`/`StringUTF16`으로 나뉜 구현, 무해한 데이터 경쟁, 중복 제거가 `final` 필드를 바꾸는 법) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/07-03/` (`Layout.java`, `Hash.java`, `Dedup.java`)

> [!todo] 🛠️ 실습 1 — 문자열 하나의 진짜 크기
> ```bash
> cd _examples/07-03
> javac -d out *.java
> java -cp out Layout latin
> java -cp out Layout korean
> java -XX:-CompactStrings -cp out Layout latin
> java -XX:+UseCompactObjectHeaders -cp out Layout latin
> ```
> 우리 서비스의 실제 데이터(이름, 주소, 상품명)로 `make`를 바꿔 재 보면 메모리 예측이 정확해져요.

> [!todo] 🛠️ 실습 2 — 해시 캐시와 중복 제거
> ```bash
> java -cp out Hash
> java -Xmx256m -cp out Dedup
> java -Xmx256m -XX:+UseStringDeduplication -cp out Dedup
> java -Xmx256m -XX:+UseStringDeduplication -Xlog:stringdedup -cp out Dedup   # GC 로그로 과정 보기
> ```

### 🔬 내부 동작

#### `COMPACT_STRINGS` — JIT가 접어 버리는 스위치

```java
static final boolean COMPACT_STRINGS;
static { COMPACT_STRINGS = true; }       // 실제 값은 JVM이 -XX:±CompactStrings에 따라 주입

byte coder() { return COMPACT_STRINGS ? coder : UTF16; }
public int length() { return value.length >> coder(); }
```

`static final`이라 JIT는 이 값을 상수로 보고, `-XX:-CompactStrings`면 LATIN1 분기를 통째로 없애요(06-13의 `$assertionsDisabled`와 같은 원리). 소스 주석에도 "JIT가 이 조건문을 접을 수 있다"고 적혀 있어요. 대부분의 메서드는 `isLatin1() ? StringLatin1.xxx(value) : StringUTF16.xxx(value)` 모양으로 **두 구현을 따로** 갖고 있고, `indexOf`·`equals`·`compareTo`·`hashCode` 같은 핵심 연산은 JVM이 CPU 명령(SIMD)으로 바꿔 실행하는 **인트린식**이에요. 두 모드를 섞어 비교할 때(`"abc".equals(utf16문자열)`)는 `coder`가 다르면 내용이 같을 수 없으니 바로 `false`예요. 같은 내용이면 항상 같은 모드로 만들어지거든요(라틴-1로 표현 가능한 내용은 언제나 LATIN1).

#### `hashCode()`의 무해한 데이터 경쟁

```java
public int hashCode() {
    int h = hash;
    if (h == 0 && !hashIsZero) {
        h = isLatin1() ? StringLatin1.hashCode(value) : StringUTF16.hashCode(value);
        if (h == 0) { hashIsZero = true; } else { hash = h; }
    }
    return h;
}
```

`synchronized`도 `volatile`도 없어요. 소스 주석이 이유를 설명해요. ① 한 객체에 대해 **두 필드 중 하나에만** 쓰고 ② 계산이 불변 상태에서 나오는 **멱등**(몇 번 해도 같은 값) 연산이라, 어떤 스레드가 어떤 순서로 읽어도 관찰 결과가 틀릴 수 없어요. 최악의 경우는 "다른 스레드가 한 번 더 계산"하는 것뿐이에요. 자바 메모리 모델에서 `int` 읽기·쓰기는 쪼개지지 않으니(`long`과 달리) 반쯤 쓰인 값을 볼 일도 없어요 → [[13-09_자바_메모리_모델(JMM)|13-09 자바 메모리 모델(JMM)]]

#### 중복 제거는 어떻게 `final` 필드를 바꾸나

`value`는 `final`인데 GC가 어떻게 다른 배열로 바꿔 끼울까요? `final`은 **자바 코드**의 규칙이고, GC는 JVM 내부라 객체의 필드를 직접 고쳐 쓸 수 있어요. 대신 안전한 조건을 지켜요. ① 젊은 GC에서 객체가 정해진 나이(`StringDeduplicationAgeThreshold`, 기본 3)에 이르거나 오래된 영역으로 옮겨질 때 **후보**로 골라 큐에 넣고 ② 별도의 중복 제거 스레드가 내용 배열의 해시로 표를 찾아 ③ 같은 내용의 배열이 이미 있으면 `value`가 그 배열을 가리키게 바꿔요. 배열 내용은 절대 바뀌지 않으니(불변) 바꿔 끼워도 어떤 코드도 차이를 볼 수 없어요. 실습 로그의 `deduped` 숫자가 이 과정이에요.

#### JDK 8 이전의 `String`

```java
// JDK 6           : char[] value; int offset; int count; int hash;   ← substring이 배열 공유(07-01)
// JDK 7u6 ~ 7u80 : char[] value; int hash; int hash32;     ← hash32는 8에서 제거
// JDK 8           : char[] value; int hash;
// JDK 9 ~ 12      : byte[] value; byte coder; int hash;
// JDK 13 ~        : byte[] value; byte coder; int hash; boolean hashIsZero;
```

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.2 | `hashCode()` 공식을 모든 글자를 쓰는 지금의 31 공식으로 고정 | JDK 1.2 |
| 7u6 | `offset`·`count` 제거 | JDK 7u6 |
| 8u20 | G1 문자열 중복 제거(`-XX:+UseStringDeduplication`) | JEP 192 |
| 8 | `HashMap` 충돌 칸의 트리화(Hash DoS 완화) | JEP 180 |
| 9 | Compact Strings: `byte[]` + `coder`, `-XX:-CompactStrings`로 끌 수 있음 | JEP 254 |
| 13 | `hashIsZero` 추가 | JDK-8221836 |
| 17 | 문자열 중복 제거 구현 재작성 | JDK-8254598 |
| 18 | 문자열 중복 제거를 Serial·Parallel·ZGC에서도 지원 | JDK-8272609·8267185·8267186 |
| 24 → 25 | Compact Object Headers 실험 → 정식(기본은 꺼짐) | JEP 450, JEP 519 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "Compact Strings는 내부적으로 UTF-8을 쓴다"
> **사실**: UTF-8이 아니라 **라틴-1(ISO-8859-1) 또는 UTF-16** 둘 중 하나예요. 라틴-1은 글자 하나가 항상 1바이트라 `charAt(i)`를 배열 인덱스 한 번으로 찾을 수 있어요. UTF-8은 글자마다 바이트 수가 달라서(1~4바이트) `charAt`이 느려지니 쓰지 않았어요(01-06).

> [!bug] 🙅 흔한 오해: "`String` 하나는 글자 수 × 2바이트다"
> **사실**: 그건 JDK 8의 **내용** 크기일 뿐이에요. 실제로는 `String` 객체 24바이트 + 배열 머리 16바이트 + 정렬이 붙어요. 20글자 영어 문자열이 64바이트였어요(3절). 캐시 용량을 글자 수로 추정하면 크게 틀려요(아래 사고).

### 🏭 20년차 실무 노트

- **메모리 추정은 재서 하세요.** `jcmd <pid> GC.class_histogram`(또는 실습의 MBean 호출)로 `java.lang.String`과 `[B`의 개수·바이트를 보면 우리 데이터 기준의 실제 크기가 나와요. 힙 덤프(16-16)의 "중복 문자열" 보고서는 중복 제거 효과를 미리 가늠하게 해 줘요.
- **중복 제거는 "오래 사는 중복 문자열"이 많을 때.** 대형 캐시, 메모리에 올린 참조 데이터처럼 같은 값이 수십만 번 반복되면 효과가 커요. 짧게 살고 버려지는 요청 처리 문자열에는 효과가 없고, 백그라운드 스레드의 CPU를 조금 써요. 켜기 전후로 GC 로그(`-Xlog:stringdedup`)와 힙 사용량을 비교하세요.
- **`-XX:-CompactStrings`는 거의 쓸 일이 없어요.** 문자열 대부분이 라틴-1 밖(한글, 일본어 등)이라 모드 확인 비용이 아깝다는 이유로 끄는 경우가 있었지만, 측정 없이 끌 옵션은 아니에요.

> [!danger] 🔥 실무 사고 — "캐시 최대 크기를 계산대로 잡았는데 힙이 터졌어요"
> **증상**: 상품명 로컬 캐시를 "항목 100만 개 × 평균 20글자 × 2바이트 = 40MB"로 계산하고 힙 1GB 서버에 올렸어요. 배포 후 GC 시간이 늘더니 결국 `OutOfMemoryError: Java heap space`가 났어요.
> **원인**: 계산에 **글자 내용**만 넣었어요. 실제로는 항목마다 키 `String`(24 + 배열), 값 `String`(24 + 배열), `HashMap`의 노드(32바이트), 배열 칸, 그리고 캐시 라이브러리의 접근 기록까지 붙어서 항목 하나가 300바이트를 넘었어요. 100만 개면 300MB가 넘었고, 다른 캐시와 겹치면서 힙이 부족해졌어요.
> **해결**: 클래스 히스토그램으로 항목당 실제 크기를 재서 최대 크기를 다시 잡고, 개수 대신 **추정 바이트 기준**(가중치)으로 제한하게 바꿨어요.
> **교훈**: 자바 객체의 크기는 "데이터 크기"가 아니라 **데이터 + 객체 머리 + 참조 + 정렬**이에요. 큰 숫자는 반드시 재서 확인하세요.

### 🎤 면접 포인트

> [!question]- Q. Compact Strings가 무엇인가요?
> **답변 뼈대**: JDK 9(JEP 254)에서 `String`의 내부 저장 방식을 `char[]`에서 `byte[]`와 `coder` 필드로 바꾼 최적화입니다. 문자열의 모든 문자가 라틴-1 범위면 문자당 1바이트(LATIN1), 하나라도 범위를 벗어나면 전체를 UTF-16으로 문자당 2바이트로 저장합니다. 대부분의 애플리케이션 문자열이 라틴-1이라 문자열 메모리를 크게 줄였고, 공개 API는 바뀌지 않았습니다. 한글처럼 라틴-1 밖의 문자가 있는 문자열은 예전과 같은 크기입니다.
> **꼬리 질문** → "`hashCode()`는 동기화 없이 캐시하는데 스레드 안전한가요?" → 계산이 불변 데이터에서 나오는 멱등 연산이고 `int` 쓰기는 원자적이라, 여러 스레드가 동시에 계산해도 같은 값을 쓸 뿐입니다. 최악의 경우 중복 계산만 일어나는 무해한 경쟁이고, 해시가 0인 경우는 `hashIsZero` 필드로 따로 기록합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, G1, 압축 OOP): `Layout.java`(MBean `gcClassHistogram`으로 전후 차이: String 24B, `byte[]` 40/56/56/56/32B), `Hash.java`(첫 호출 약 27ms → 두 번째 약 250ns, 해시 0 문자열도 캐시, `"Ab"`/`"BC"` 충돌), `Dedup.java`(`byte[]` 39,024,136 → 593,888바이트, `==`는 `false` 유지)
- JDK 25 `java.lang.String` 소스(`COMPACT_STRINGS` 주석, `coder()`, `length()`, `hashCode()`의 무해한 경쟁 주석), `StringLatin1`·`StringUTF16`
- `String.hashCode()` Javadoc(공식) · JEP 254 (Compact Strings) · JEP 192 (String Deduplication in G1) · JEP 180 · JEP 450 · JEP 519 · JDK-8221836 · JDK-8254598 · JDK-8267185
