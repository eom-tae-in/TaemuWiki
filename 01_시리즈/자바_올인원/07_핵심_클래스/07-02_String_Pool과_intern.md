---
id: "07-02"
title: String Pool과 intern
part: "[[07-00_핵심_클래스_지도]]"
level: 2
since: "1.0"
checked_jdk: 25
status: review
prereq: ["[[07-01_String_기초와_불변성]]", "[[03-03_리터럴]]", "[[04-17_equals와_hashCode]]"]
aliases: [String Pool, 문자열 풀, 문자열 상수 풀, string constant pool, StringTable, intern, String.intern, 리터럴 vs new, new String, 문자열 == 비교, 컴파일 타임 상수, constant expression, 상수 접기, constant folding, ldc, StringTableSize, VM.stringtable, 문자열 중복 제거, canonicalization]
tags: [java/core-classes, java/string, java/jvm, level/2]
---

# 07-02. String Pool과 intern — 리터럴과 new, 그리고 `==`가 "가끔" 맞는 이유

> [!abstract] 🧭 이 노트의 자리
> **앞에서** `String`은 불변이라 마음 놓고 공유할 수 있다고 했어요(07-01).
> **이 노트**에서는 그 공유를 실제로 해 주는 장치, **문자열 풀**을 봐요. 리터럴과 `new String()`이 메모리에서 어떻게 다른지 애니메이션으로 보고, 어떤 식이 풀의 객체가 되는지(컴파일 타임 상수), `intern()`이 정확히 무엇을 하는지, 풀이 힙의 어디에 있고 GC는 어떻게 되는지 실험으로 확인해요. 결론은 하나예요: **문자열 내용 비교는 언제나 `equals`**.
> **다음**은 `String`의 안쪽, `byte[]`와 Compact Strings예요: [[07-03_String_내부_구조|07-03 String 내부 구조]]
>
> **본편** 약 18분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2

## 1. 한 문장으로, 그리고 비유

> **문자열 풀은 JVM이 "내용 → 대표 `String` 객체"를 기억해 두는 표예요. 소스의 문자열 리터럴(과 컴파일 타임 상수식)은 항상 이 표의 대표 객체를 쓰고, `new String(…)`이나 실행 중에 만든 문자열은 표와 상관없는 별개 객체예요. `intern()`은 "이 내용의 대표를 달라"는 요청이에요.**

> [!tip] 🏭 자바 공장 비유 — 견본 보관실
> 공장에 **견본 보관실**이 있어요. 설계도(소스)에 `"java"` 라벨이 적혀 있으면, 작업자는 새로 인쇄하지 않고 보관실의 `"java"` 견본을 **가리키기만** 해요. 견본이 없으면 그때 하나 만들어 보관실에 둬요. 반면 `new String("java")`는 "보관실 견본을 보고 **새로 하나 인쇄해 와**"라는 주문이라, 내용은 같아도 다른 물건이에요. `intern()`은 손에 든 물건을 들고 보관실에 가서 "이거랑 같은 견본 있어요?"라고 묻는 거예요. 있으면 그 견본을 받고, 없으면 내 것을 견본으로 등록해요.
>
> **비유가 깨지는 지점**: 진짜 보관실의 견본은 영원히 남지만, 문자열 풀의 대표 객체는 **아무도 쓰지 않으면 GC가 치워요**(5절).

## 2. 왜 필요할까 — 같은 문자열이 수만 번 나온다

`"id"`, `"name"`, `"UTF-8"`, `"application/json"`, 로그 형식 문자열… 프로그램과 라이브러리 곳곳에 같은 리터럴이 수없이 등장해요. JDK 자체에도 `"java"` 같은 문자열이 클래스마다 들어 있죠. 리터럴마다 객체를 따로 만들면 같은 내용이 메모리에 수만 벌 생겨요. 불변이니 하나만 만들어 모두가 가리키게 하면 돼요. 그게 문자열 풀이에요.

부작용도 있어요. 리터럴끼리는 같은 객체라서 **`==`가 `true`로 나와요.** 그래서 "문자열을 `==`로 비교해도 되던데?"라는 착각이 생기고, 그 코드가 운영에서 DB나 네트워크에서 온 문자열을 만나는 순간 깨져요(실무 사고).

## 3. 🎬 리터럴, new, intern을 메모리에서 보기

![[07-02_string-pool.svg]]

> [!note] 🎬 장면 해설
> ① `a = "java"` — JVM이 풀에서 `"java"`를 찾아요. 없으면 만들어 등록하고, 있으면 그걸 써요. 어느 쪽이든 `a`는 풀의 대표를 가리켜요(사실 `"java"`는 JDK가 이미 넣어 둔 상태예요, 5절).
> ② `b = "java"` — 풀에 이미 있으니 **같은 객체**를 받아요. `a == b`는 `true`.
> ③ `c = new String("java")` — 풀 **밖에** 새 객체를 만들어요. 인자 `"java"`는 풀의 리터럴이고, 내용 배열(`byte[]`)은 불변이라 둘이 같이 써요(JDK 소스의 `String(String original)` 생성자).
> ④ `a == c`는 다른 객체라 `false`, 내용을 비교하는 `a.equals(c)`는 `true`.
> ⑤ `d = c.intern()` — 풀에서 내용이 같은 대표를 찾아 돌려줘요. `a == d`는 `true`. `c` 자신은 풀에 들어가지 않아요.
> ⑥ 실행 중에 만든 `"kotlin"`을 `intern()` — 풀에 없던 내용이면 **그 객체 자신**이 대표로 등록돼요.
> ⑦ `e = null` — 아무도 가리키지 않는 풀 문자열은 GC가 치우고 풀 항목도 지워요. 풀은 **힙 안**에 있거든요.

실습 `Pool.java`의 앞부분이 그대로 확인해 줘요.

```text
① a == b            : true
② a == c            : false
③ a.equals(c)       : true
④ a == c.intern()   : true
⑤ c == c.intern()   : false  ← c 자신은 풀에 안 들어감
```

## 4. 어떤 식이 풀의 객체가 될까 — 컴파일 타임 상수

리터럴만 풀의 객체가 되는 게 아니에요. **컴파일러가 컴파일할 때 값을 확정할 수 있는 문자열 식**(컴파일 타임 상수식)은 javac가 미리 합쳐서 **하나의 리터럴**로 만들어 버려요(상수 접기).

```java
static final String STATIC_CONST = "va";
static String notConst() { return "va"; }

final String ja = "ja";      // final + 상수로 초기화 → "상수 변수"
String jaVar = "ja";         // 그냥 변수
```

```text
⑥ "ja" + "va"        : true
⑦ final ja + "va"    : true
⑧ ja + STATIC_CONST  : true
⑨ jaVar + "va"       : false  ← 실행 중에 만든 새 객체
⑩ ja + notConst()    : false
⑪ (jaVar+"va").intern(): true
```

| 식 | 컴파일 타임 상수? | 결과 |
|---|---|---|
| `"ja" + "va"` | ✅ 리터럴끼리 | 풀의 `"java"` |
| `ja + "va"` (`final String ja = "ja"`) | ✅ 상수 변수 + 리터럴 | 풀의 `"java"` |
| `ja + STATIC_CONST` | ✅ 둘 다 상수 변수 | 풀의 `"java"` |
| `jaVar + "va"` (`final` 아님) | ❌ 변수 값은 실행해 봐야 앎 | 실행 중 새 객체 |
| `ja + notConst()` | ❌ 메서드 호출 | 실행 중 새 객체 |

`javap -c`로 보면 ⑥⑦⑧은 아예 `ldc "java"`(상수 풀에서 꺼내기) 한 줄이고, ⑨⑩은 실행 중에 문자열을 합치는 `invokedynamic makeConcatWithConstants`예요(07-05). **`final`이 붙고 상수로 초기화된** 지역 변수·필드만 "상수 변수"예요(04-15). `final`이어도 `final String x = notConst();`처럼 메서드 결과로 초기화하면 상수가 아니에요.

> [!example]- 🔮 예측해 보기: 출력은? (클릭해서 정답 확인)
> ```java
> String s1 = "hello";
> String s2 = "hel" + "lo";
> String s3 = "hel";
> String s4 = s3 + "lo";
> String s5 = s4.intern();
> System.out.println((s1 == s2) + " " + (s1 == s4) + " " + (s1 == s5) + " " + s1.equals(s4));
> ```
> **정답**: `true false true true`
> **해설**: `s2`는 리터럴끼리라 컴파일할 때 `"hello"`가 돼요. `s3`는 `final`이 아니라서 `s3 + "lo"`는 실행 중에 만든 새 객체예요. `intern()`은 풀의 대표(`s1`과 같은 객체)를 돌려줘요. 내용은 넷 다 같으니 `equals`는 언제나 `true`예요.

> [!warning] ⚠️ 함정: 실행 중에 생긴 문자열은 풀과 상관없어요
> 파일·네트워크·DB·사용자 입력에서 읽은 문자열, `substring`·`toUpperCase`·`String.valueOf`·`StringBuilder.toString`의 결과는 모두 **풀 밖의 새 객체**예요. 테스트에서 리터럴로 넣으면 `==`가 우연히 맞고, 운영 데이터에서는 틀려요. 문자열 비교는 **무조건 `equals`**, `null`일 수 있으면 `"DONE".equals(status)` 또는 `Objects.equals(a, b)`예요(03-08).

**핵심 정리** — 풀의 객체: 리터럴 + 컴파일 타임 상수식(리터럴, 상수 변수끼리의 `+`). 실행 중에 만든 문자열은 풀 밖. `==`가 맞는 건 "같은 객체"일 때뿐이니 내용 비교는 `equals`.

## 5. `intern()` — "이 내용의 대표를 주세요"

`intern()`의 규칙은 Javadoc에 정확히 적혀 있어요. 풀에 `equals`로 같은 문자열이 있으면 **그 풀의 문자열**을 돌려주고, 없으면 **이 객체를 풀에 추가하고 이 객체를** 돌려줘요.

```text
⑫ fresh.intern() == fresh : true       ← 풀에 없던 내용 → 자기 자신이 등록됨
⑬ after == fresh          : true       ← 그 뒤의 리터럴 "풀에없던문자열"도 fresh를 가리킴
```

- ⑫⑬: 실행 중에 만든 `fresh`가 풀의 대표가 됐어요. 그 **뒤에** 실행된 같은 내용의 리터럴도 `fresh`를 받았어요. HotSpot은 리터럴을 클래스를 로딩할 때가 아니라 **처음 쓰는 순간** 풀에서 찾아오거든요(🔎 더 깊이).
- 그런데 우리가 리터럴로 쓴 적이 없는데도 **이미 풀에 있는** 문자열이 있어요. 실습 `PrePooled.java`는 `"java"` 리터럴 없이 조각을 실행 중에 이어 붙여 `intern()`해 봐요.

```text
=== 기본 실행                       === -Xshare:off (CDS 끔)
java     이미 풀에 있었나? true      java     이미 풀에 있었나? false
String   이미 풀에 있었나? true      String   이미 풀에 있었나? true
kotlin   이미 풀에 있었나? false     kotlin   이미 풀에 있었나? false
```

`"String"`은 JVM이 시작하면서 JDK 클래스들이 이미 리터럴로 썼고, `"java"`는 JDK와 함께 배포되는 **CDS 아카이브**에 미리 들어 있던 문자열이에요(🔎 더 깊이). 같은 코드도 **"그 내용이 풀에 이미 있었느냐"**, 심지어 **JVM 옵션**에 따라 `intern()` 결과가 달라지니, `intern()` 결과와 원래 객체의 `==`에 의존하는 코드는 쓰면 안 돼요.

### 언제 `intern()`을 쓰나 — 거의 안 써요

`intern()`의 쓸모는 **같은 내용이 아주 많이 반복되는 문자열을 하나로 합쳐 메모리를 줄이는 것**(중복 제거)이에요. 예를 들어 1000만 줄짜리 파일에서 읽은 "국가 코드" 열은 내용이 200가지뿐인데 객체는 1000만 개예요. 그런데 직접 비교해 보면 더 나은 방법이 있어요.

```text
(중복이 많은 200만 개 문자열, 서로 다른 내용 1000가지)
1회차  intern:  193 ms (객체 1000개)   맵:   60 ms (객체 1000개)
3회차  intern:  151 ms (객체 1000개)   맵:   42 ms (객체 1000개)
```

실습 `InternCost.java`예요(JMH가 아닌 대략적 비교, 숫자는 기계마다 달라요). 결과 객체 수는 같지만 직접 만든 `ConcurrentHashMap` 기반 정규화가 이 실험에서 3배쯤 빨랐어요. `intern()`은 JVM 내부의 네이티브 표를 거치고, 그 표는 **JVM 전체가 함께 쓰는** 자원이에요. 그래서 실무에서는 ① 필요한 범위에서만 쓰는 정규화 맵(또는 Guava `Interners`)을 쓰거나 ② G1의 **문자열 중복 제거**(`-XX:+UseStringDeduplication`, 코드 수정 없이 GC가 같은 내용의 `byte[]`를 합침)를 켜요 → [[07-03_String_내부_구조|07-03 String 내부 구조]]

> [!warning] ⚠️ 함정: "intern했으니 `==`로 비교해도 된다"
> 모든 문자열을 빠짐없이 `intern()`했다면 `==`가 맞긴 해요. 하지만 한 군데라도 빠지면 조용히 틀려요. 그리고 `equals`는 첫 단계에서 `this == other`를 먼저 확인하니, 같은 객체라면 이미 충분히 빨라요. `==` 비교로 얻는 이득은 없고 위험만 있어요.

### `new String("hello")`는 객체를 몇 개 만드나

면접 단골이에요. **`String` 객체는 1개 또는 2개**예요. `"hello"` 리터럴이 아직 풀에 없다면 그 줄을 처음 실행할 때 풀의 대표 객체가 하나 생기고, `new`가 풀 밖에 하나를 더 만들어요. 이미 풀에 있었다면 `new`의 1개뿐이에요. 내용 배열(`byte[]`)은 둘이 **같이 써서** 1개예요(장면 ③). 결국 `new String("리터럴")`은 쓸 이유가 없는 코드예요. 그냥 리터럴을 쓰세요.

**핵심 정리** — `intern()`: 풀에 같은 내용이 있으면 그 대표, 없으면 자기 자신을 등록. 중복 제거 용도지만 실무에서는 정규화 맵이나 G1 문자열 중복 제거가 보통 더 나아요. `new String("리터럴")`은 쓸 이유가 없어요.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 문자열 풀 = JVM의 "내용 → 대표 `String`" 표. 리터럴은 항상 대표 객체를 씀(클래스가 달라도 같은 객체)
> 2. 컴파일 타임 상수식(`"a"+"b"`, 상수 변수끼리의 `+`)도 javac가 합쳐 리터럴로 → 풀의 객체
> 3. `new String(…)`, 변수가 낀 `+`, 메서드 결과, 입력에서 읽은 문자열 = 풀 밖의 새 객체
> 4. `intern()`: 같은 내용이 풀에 있으면 그 대표, 없으면 자신을 등록(JDK 7+)
> 5. 풀은 JDK 7부터 일반 힙 안 → 아무도 안 쓰는 풀 문자열은 일반 객체처럼 GC 대상(그 전엔 PermGen, 전체 GC 때만)
> 6. 중복 제거는 정규화 맵·G1 문자열 중복 제거가 보통 더 나음. `new String("리터럴")`은 쓰지 않기
> 7. **문자열 내용 비교는 언제나 `equals`**

## 7. ✅ 스스로 설명해 보기

- [ ] 리터럴 두 개의 `==`가 `true`인 이유와, 그걸 믿으면 안 되는 이유를 말할 수 있다
- [ ] 어떤 `+` 식이 풀의 객체가 되는지 예를 들어 말할 수 있다
- [ ] `intern()`이 풀에 없는 내용을 만났을 때 하는 일을 말할 수 있다
- [ ] `new String("hello")`가 만드는 객체 수를 설명할 수 있다

> [!example]- 🧩 퀴즈 1: `true`가 몇 개일까요? (클릭해서 정답 확인)
> ```java
> static final String PREFIX = "order-";
> static String prefix() { return "order-"; }
>
> final String id = "42";
> String idVar = "42";
> String target = "order-42";
>
> System.out.println(target == PREFIX + id);          // (가)
> System.out.println(target == PREFIX + idVar);       // (나)
> System.out.println(target == prefix() + id);        // (다)
> System.out.println(target == (PREFIX + idVar).intern());   // (라)
> System.out.println(target == new String("order-42").intern()); // (마)
> ```
> **정답**: 3개 — (가), (라), (마)
> **해설**: (가)는 상수 변수끼리라 컴파일할 때 `"order-42"`가 돼요. (나)는 `idVar`가 `final`이 아니고, (다)는 메서드 호출이라 실행 중 새 객체예요. (라)(마)는 `intern()`이 풀의 대표, 즉 `target`과 같은 객체를 돌려줘요. 그리고 이 문제를 푸는 데 머리를 쓰지 않으려면? 그냥 `equals`를 쓰면 다섯 개 모두 `true`예요.

> [!example]- 🧩 퀴즈 2: 이 테스트는 통과하는데 운영에서는 왜 실패할까요? (클릭해서 정답 확인)
> ```java
> boolean isDone(Order o) { return o.status() == "DONE"; }
>
> @Test void done() { assertTrue(isDone(new Order("DONE"))); }   // 통과
> ```
> 운영에서는 `status`를 DB에서 읽어 와요.
>
> **정답**: 테스트의 `"DONE"`과 `isDone` 안의 `"DONE"`은 둘 다 리터럴이라 풀의 **같은 객체**여서 `==`가 `true`예요. 운영에서 DB 드라이버가 만든 `"DONE"`은 실행 중에 만든 **다른 객체**라 `false`가 돼요.
> **해설**: 테스트가 "우연한 같은 객체"를 확인하고 있었던 거예요. `return "DONE".equals(o.status());`로 고치세요. 근본적으로는 상태를 문자열 대신 `enum`으로 바꾸면(05-01) 오타도, 비교 실수도 컴파일러가 막아 줘요. 정적 분석(IntelliJ "String comparison using '=='", Error Prone `StringEquality`)도 이 코드를 잡아요.

> [!success] ➡️ 다음 노트
> [[07-03_String_내부_구조|07-03 String 내부 구조]] — `String` 안의 `byte[]`와 `coder`, 라틴-1이면 메모리가 절반이 되는 Compact Strings(9), 해시 캐싱, 그리고 G1의 문자열 중복 제거를 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`ldc`가 풀을 찾는 순간, HotSpot의 StringTable, 풀의 GC를 `jcmd`로 확인, CDS가 미리 넣어 둔 문자열) → 버전별 변화(PermGen에서 힙으로) → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/07-02/` (`Pool.java`, `PrePooled.java`, `PoolGc.java`, `InternCost.java`)

> [!todo] 🛠️ 실습 1 — 풀의 규칙과 바이트코드
> ```bash
> cd _examples/07-02
> javac -d out *.java
> java -cp out Pool
> javap -c -cp out Pool | grep -E "ldc|makeConcat|intern"
> ```
> ⑥⑦⑧ 자리에 `ldc #… // String java`가 보이면 javac가 상수식을 미리 합친 거예요.

> [!todo] 🛠️ 실습 2 — 풀도 GC된다
> ```bash
> java -cp out PoolGc keep &      # 출력된 pid로
> jcmd <pid> VM.stringtable        # Number of entries 확인
> java -cp out PoolGc drop &
> jcmd <pid> VM.stringtable
> ```

### 🔬 내부 동작

#### 리터럴은 "처음 쓸 때" 풀에서 찾아와요

클래스 파일의 상수 풀(03-03 🔬)에는 `"java"`가 **글자(Utf8)** 로만 들어 있어요. 리터럴을 쓰는 줄은 바이트코드로 `ldc #9`예요. HotSpot은 이 상수가 **처음 쓰이는 순간**(지연 해석) 내부의 **StringTable**(문자열 풀의 실체)에서 같은 내용을 찾고, 없으면 `String` 객체를 만들어 등록한 뒤, 그 참조를 **그 클래스의 해석된 참조 칸에 저장**해요(상수 풀 항목마다 한 번). 그 뒤로는 표를 찾지 않고 저장된 참조를 바로 써요. JVMS는 미리 해석하는 구현도 허용하지만, HotSpot은 이렇게 늦게 해요. 그래서 실습 ⑬처럼, 리터럴이 실행되기 **전에** 같은 내용을 `intern()`해 두면 리터럴이 그 객체를 받게 돼요. 07-01의 `Tamper` 실험에서 늦게 실행된 `Late`의 리터럴만 새 객체를 받은 것도 같은 이유예요.

#### StringTable — 힙에 있는 객체들을 가리키는 네이티브 해시 표

StringTable은 자바 객체가 아니라 JVM이 C++로 관리하는 **해시 표**예요. 표 자체는 네이티브 메모리에 있고, 표가 가리키는 `String` 객체들은 **힙**에 있어요. 표의 항목은 객체를 "약하게" 붙잡아서, 다른 곳에서 아무도 그 문자열을 가리키지 않으면 GC가 객체를 치우고 표의 항목도 정리해요. 실습 `PoolGc`의 `jcmd … VM.stringtable` 결과예요.

```text
=== keep (백만 개를 intern하고 리스트로 붙잡음)
Number of entries       :   1000028 =  16000448 bytes, each 16
Total footprint         :           =  75396560 bytes

=== drop (intern만 하고 놓음, System.gc() 후)
Number of entries       :        28 =       448 bytes, each 16
Total footprint         :           =   2099408 bytes
```

백만 개를 넣었다가 놓으니 GC 뒤에 28개만 남았어요. 버킷 수는 `-XX:StringTableSize`(JDK 25 기본 65536)로 시작하고, 항목이 많아지면 표가 스스로 커져요.

#### 시작하자마자 풀에 8000여 개 — CDS

같은 `jcmd` 출력에는 `Shared String Table … Number of entries : 8292`가 따로 보여요. JDK는 자주 쓰는 클래스들을 미리 분석한 **CDS 아카이브**(클래스 데이터 공유)를 함께 배포하는데, 그 안에 JDK 클래스들이 쓰는 문자열 리터럴 객체도 미리 만들어 들어 있어요. JVM이 시작할 때 이걸 그대로 매핑해서 풀에 넣으니, 실습 `PrePooled`의 `"java"`처럼 우리가 쓰기 전부터 풀에 있는 문자열이 많아요(`-Xshare:off`로 CDS를 끄면 `"java"`는 없어요) → [[17-07_시작_시간_최적화|17-07 시작 시간 최적화]]

#### PermGen 시절의 `intern()` — JDK 6과 7+의 차이

JDK 6까지 문자열 풀은 힙이 아니라 **PermGen**(클래스 정보가 사는 고정 크기 영역)에 있었어요. `intern()`은 풀에 없는 문자열을 만나면 **PermGen에 복사본을 만들어** 등록했어요. 그래서 실습 ⑫(`fresh.intern() == fresh`)가 JDK 6에서는 `false`였고, 입력 문자열을 마구 `intern()`하면 작은 PermGen이 넘쳐 `OutOfMemoryError: PermGen space`가 났어요. 그 시절에도 풀 항목은 약한 참조라 GC가 되긴 했지만, PermGen은 **전체 GC 때만** 수집되고 크기가 고정이라 쉽게 넘쳤어요. JDK 7에서 풀이 일반 힙으로 옮겨지면서 복사 대신 **그 객체 자체를 등록**하게 됐고, 풀 문자열도 보통 객체처럼 젊은 GC에서도 정리될 수 있게 됐어요(06-14의 Metaspace 이야기와 이어져요).

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | 문자열 리터럴 공유, `String.intern()` | JLS 1 §3.10.5 |
| 7 | 문자열 풀이 PermGen → 일반 힙으로. `intern()`은 복사 대신 객체 자체를 등록 | JDK-6962931 |
| 7u40 | 기본 `StringTableSize`가 1009 → 60013(64비트) | JDK-8009928 |
| 8 | PermGen 제거(풀은 이미 힙에 있었음) | JEP 122 |
| 9 | CDS 아카이브에 문자열 객체 저장(시작하자마자 풀에 있음, 처음엔 G1 전용) | JEP 250 |
| 9 | 문자열 연결이 `invokedynamic`으로(상수식은 여전히 javac가 접음) | JEP 280 |
| 11 | StringTable이 동시성 해시 표로 바뀌고 크기가 자동 조절, 기본 버킷 65536 | JDK-8195097 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "문자열 풀은 클래스 파일의 상수 풀이다"
> **사실**: 이름이 비슷해서 헷갈려요. **상수 풀**은 클래스 파일마다 있는 "이 클래스가 쓰는 상수 목록"이고(03-03 🔬, 15-03), 거기엔 글자만 있어요. **문자열 풀**은 JVM 전체에 하나 있는 실행 중 `String` 객체들의 표예요. `ldc`가 처음 실행될 때 상수 풀의 글자를 들고 문자열 풀에 가서 객체를 받아 와요.

> [!bug] 🙅 흔한 오해: "풀에 들어간 문자열은 영원히 남아서 메모리 누수다"
> **사실**: 풀의 항목은 객체를 약하게 붙잡아서, 아무도 쓰지 않으면 GC가 치워요(JDK 6에서도 PermGen을 수집할 때 치웠고, JDK 7부터는 일반 힙이라 더 자주)(실습 `PoolGc`: 백만 개 → 28개). 다만 리터럴은 그 클래스가 붙잡고 있으니 클래스가 언로드되기 전까지는 남아요.

### 🏭 20년차 실무 노트

- **"문자열 `==`" 탐지는 도구에게.** IntelliJ 검사와 Error Prone `StringEquality`, SonarQube 규칙이 모두 잡아요. 코드 리뷰에서 눈으로 찾는 것보다 확실해요.
- **상태·종류를 문자열로 비교하고 있다면 `enum`을 의심하세요.** `"DONE"`, `"CANCELED"` 같은 값이 코드 여러 곳에서 비교되고 있다면 `enum`으로 바꾸면 비교(`==`가 오히려 정답), 오타, `switch` 완전성까지 한 번에 해결돼요(05-01, 05-06).
- **대량 데이터의 중복 문자열은 측정 후에.** 힙 덤프(16-16)의 "중복 문자열" 보고서로 낭비가 실제로 큰지 먼저 보고, 크다면 파싱 단계의 정규화 맵이나 `-XX:+UseStringDeduplication`을 써요. 무작정 모든 입력에 `intern()`을 거는 건 JDK 6 시절의 습관이에요.

> [!danger] 🔥 실무 사고 — "주문이 '완료'로 바뀌지 않아요"
> **증상**: 배송이 끝난 주문들이 화면에 계속 "배송 중"으로 보였어요. 테스트는 모두 통과했고, 로그에도 상태가 `DONE`으로 찍혀 있었어요.
> **원인**: 상태 전이 코드에 `if (order.getStatus() == "DONE") markComplete(order);`가 있었어요. 단위 테스트는 `new Order("DONE")`처럼 리터럴로 객체를 만들어서 풀의 같은 객체끼리 비교했고 통과했어요. 운영에서는 `status`가 JDBC 드라이버가 만든 새 `String`이라 `==`가 항상 `false`였어요.
> **해결**: `"DONE".equals(order.getStatus())`로 고치고, 상태를 `enum OrderStatus`로 바꿔 DB 매핑에서 변환하게 했어요. 빌드에 `StringEquality` 검사를 오류 수준으로 추가했어요.
> **교훈**: 리터럴끼리의 `==`는 **우연히** 맞아요. 테스트 데이터가 운영 데이터와 "같은 경로로 만들어지는지"도 테스트의 일부예요.

### 🎤 면접 포인트

> [!question]- Q. `String s = "a"`와 `String s = new String("a")`의 차이는?
> **답변 뼈대**: 리터럴은 JVM의 문자열 풀에 있는 대표 객체를 참조합니다. 같은 내용의 리터럴은 클래스가 달라도 같은 객체라 `==`가 `true`입니다. `new String("a")`는 풀의 리터럴을 인자로 받아 힙에 항상 새 객체를 만들기 때문에 `==`는 `false`이고, 내용 비교인 `equals`만 `true`입니다. 내부 `byte[]`는 불변이라 공유합니다. `intern()`을 호출하면 풀의 대표 객체를 얻을 수 있습니다.
> **꼬리 질문** → "문자열 풀은 어디에 있나요?" → JDK 7부터 일반 힙에 있고, JVM 내부의 StringTable이라는 해시 표가 이 객체들을 가리킵니다. 그 전에는 고정 크기의 PermGen에 있고 전체 GC 때만 수집돼서 `intern()` 남용이 PermGen OOM을 일으켰습니다. 지금은 쓰지 않는 풀 문자열이 일반 객체처럼 GC됩니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): `Pool.java`(①\~⑬), `PrePooled.java`(기본/`-Xshare:off`), `javap -c`(⑥⑦⑧은 `ldc "java"`, ⑨⑩은 `makeConcatWithConstants`), `PoolGc.java` + `jcmd VM.stringtable`(keep 1,000,028 / drop 28, 공유 표 8,292), `InternCost.java`(intern 151\~193ms vs 맵 42\~60ms, 2코어 리눅스), `-XX:+PrintFlagsFinal`(`StringTableSize=65536`, `UseStringDeduplication=false`)
- JDK 25 `java.lang.String` 소스·Javadoc(`intern()` 규칙, `String(String original)`이 `value`를 공유)
- JLS 25 §3.10.5 (String Literals: 같은 내용의 리터럴은 같은 인스턴스), §15.29 (Constant Expressions), §4.12.4 (상수 변수)
- JVMS 25 §5.1 (런타임 상수 풀과 문자열 리터럴), §6.5 `ldc`
- JDK-6962931 · JDK-8009928 · JDK-8195097 · JEP 122 · JEP 250 · JEP 280
