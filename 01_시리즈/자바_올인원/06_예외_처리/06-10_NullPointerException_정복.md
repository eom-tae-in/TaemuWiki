---
id: "06-10"
title: NullPointerException 정복
part: "[[06-00_예외_처리_지도]]"
level: 2
since: "1.0"
checked_jdk: 25
status: review
prereq: ["[[06-09_스택_트레이스_읽는_법]]", "[[03-02_기본형_8가지]]"]
aliases: [NullPointerException, NPE, 널 포인터, "null", null 안전, null safety, Objects.requireNonNull, requireNonNullElse, Objects.equals, Optional, JSpecify, "@Nullable", "@NullMarked", NullAway, 십억 달러의 실수, billion-dollar mistake, 언박싱 NPE, 삼항 연산자 NPE, String.valueOf(null), List.of contains null, null 객체 패턴, null object pattern]
tags: [java/exception, java/null, level/2]
---

# 06-10. NullPointerException 정복 — `null` 전략, `Objects.requireNonNull`, JSpecify

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 도움말 NPE가 "무엇이 `null`이었는지" 알려 준다는 걸 봤어요([[06-09_스택_트레이스_읽는_법|06-09]]). 하지만 그건 **터진 뒤의** 진단이에요.
> **이 노트**에서는 NPE를 **애초에 줄이는** 전략을 정리해요. 먼저 코드에 `null`이 보이지 않는데도 NPE가 나는 열두 가지 함정(언박싱, 삼항 연산자, `String.valueOf(null)`, 불변 컬렉션의 `contains(null)` 등)을 직접 터뜨려 보고, 그다음 네 가지 방어선을 세워요. ① 입구에서 막기(`Objects.requireNonNull`), ② `null`을 돌려주지 않기(빈 컬렉션·`Optional`), ③ `null`과 안전하게 비교하기, ④ **`null` 가능성을 타입에 적고 도구로 검사하기(JSpecify)**. 마지막으로 Valhalla가 준비 중인 "널 불가 타입"까지 내다봐요.
> **다음**에는 지금까지의 예외 지식을 실무 원칙으로 정리해요: [[06-11_예외_처리_베스트_프랙티스와_안티패턴|06-11 예외 처리 베스트 프랙티스와 안티패턴]]
>
> **본편** 약 25분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2 · ⭐ 핵심

## 1. 한 문장으로, 그리고 비유

> **`NullPointerException`은 "아무 객체도 가리키지 않는 참조(`null`)"로 객체가 있어야만 할 수 있는 일(메서드 호출, 필드 접근, 언박싱, 배열 길이…)을 하려 할 때 나요. 줄이는 방법은 `null`이 들어오는 입구를 막고, `null`을 만들어 내보내지 않고, `null`일 수 있는 곳을 타입에 표시해 도구가 검사하게 하는 거예요.**

> [!tip] 🏭 자바 공장 비유 — 빈 상자 표시
> 공장의 운반 레일에는 상자 대신 **"빈 자리" 표시**(`null`)가 올 수도 있어요. 작업자가 그걸 상자인 줄 알고 열려고 하면 사고(NPE)가 나요. 사고를 줄이는 방법은 세 가지예요. ① 레일 **입구**에서 빈 자리를 걸러내기(`requireNonNull`), ② 내보낼 때 빈 자리 대신 **빈 상자**를 보내기(빈 리스트), ③ "이 레일엔 빈 자리가 올 수 있음"이라고 **레일에 표지판**을 붙이고 검사관이 확인하게 하기(`@Nullable`).
>
> **비유가 깨지는 지점**: 자바의 타입 자체는 표지판을 강제하지 않아요. `String` 타입 변수에는 언제나 `null`이 들어갈 수 있어요. 표지판(어노테이션)은 **컴파일러가 아니라 별도 검사 도구**가 읽어요(5절). 언어 차원의 표지판(`String!`)은 아직 제안 단계예요.

## 2. 왜 필요할까 — "십억 달러의 실수"

`null` 참조를 처음 만든 토니 호어는 2009년 강연에서 그것을 "**나의 십억 달러짜리 실수**"라고 불렀어요. 자바에서 NPE는 가장 흔한 예외이고, 운영 장애의 단골이에요. 문제는 `null`이 **타입에 드러나지 않는다**는 거예요. `String findName(long id)`만 보고는 `null`을 돌려줄 수 있는지 알 수 없어요. 그래서 호출자는 모든 반환값을 의심하거나(방어 코드 범벅), 믿다가 터지거나 둘 중 하나가 돼요.

## 3. 코드에 `null`이 안 보이는데 터지는 곳들

실습 `NullTraps.java`(`javac -g`로 컴파일, 도움말 NPE 메시지 포함)예요.

```text
① 언박싱: int n = map.get("배") → NPE: Cannot invoke "java.lang.Integer.intValue()" because the return value of "java.util.Map.get(Object)" is null
② 삼항 연산자: Integer x = true ? map.get("배") : 0 → NPE: (같은 메시지)
③ String.valueOf(null) → NPE: Cannot read the array length because "value" is null
④ String.valueOf((Object) null) → 정상 ("null" 출력)
⑤ List.of("a").contains(null) → NPE: null
⑥ new ArrayList<>(List.of("a")).contains(null) → 정상
⑦ List.of("a", null) → NPE: null
⑧ for (String s : (List<String>) null) → NPE: Cannot invoke "java.util.List.iterator()" because "list" is null
⑨ switch (status) — status가 null → NPE: Cannot invoke "String.hashCode()" because "s0$" is null
⑩ synchronized (lock) — lock이 null → NPE: Cannot enter synchronized block because "lock" is null
⑪ getOrDefault("별명", "없음") → null   ← 키가 있으면 null도 그대로!
⑫ "OK".equals(null) → false, Objects.equals(null, null) → true
```

| 함정 | 왜 | 대처 |
|---|---|---|
| ① 언박싱 | `Map.get`은 없으면 `null`, `int`에 넣으며 `intValue()` 호출(03-02) | `getOrDefault`, 또는 `Integer`로 받고 확인 |
| ② **삼항 연산자** | `? Integer : int`의 결과 타입이 `int`로 정해져서 **`Integer`에 넣는데도** 언박싱 | 양쪽을 같은 참조 타입으로(`: Integer.valueOf(0)`) |
| ③ `String.valueOf(null)` | `null`은 `char[]`에도 맞아서 **더 구체적인** `valueOf(char[])`가 선택됨(03-15) | `String.valueOf((Object) x)`, `Objects.toString(x)` |
| ⑤⑦ 불변 컬렉션 | `List.of`·`Set.of`·`Map.of`는 `null` 원소도, `null`에 대한 **질문**(`contains`)도 거부 | `null`을 아예 컬렉션에 두지 않기 |
| ⑧⑨⑩ 문법 속 호출 | 향상된 `for`(`iterator()`), 문자열 `switch`(`hashCode()`), `synchronized`(모니터) | 컬렉션은 빈 것으로, `switch`는 `case null`(05-06) |
| ⑪ `getOrDefault` | 키가 **있고** 값이 `null`이면 기본값이 아니라 `null` | 맵에 `null` 값을 넣지 않기 |

> [!example]- 🔮 예측해 보기: 출력은? (클릭해서 정답 확인)
> ```java
> Map<String, Integer> score = new HashMap<>();
> boolean vip = true;
> Integer bonus = vip ? score.get("태인") : Integer.valueOf(0);
> System.out.println(bonus);
> Integer bonus2 = vip ? score.get("태인") : 0;
> System.out.println(bonus2);
> ```
> **정답**: 첫 줄은 `null`이 출력되고, 둘째 줄에서 NPE가 나요.
> **해설**: 첫 삼항은 양쪽이 모두 `Integer`라 결과도 `Integer`, `null`이 그대로 들어가요. 둘째는 한쪽이 `int` 리터럴 `0`이라 결과 타입이 **`int`** 로 정해지고(JLS §15.25 숫자 조건식), `score.get(…)`의 `null`을 `int`로 언박싱하다 터져요. 코드에 `null`도 `int` 변수도 없는데 NPE가 나는 대표적인 함정이에요.

## 4. 방어선 ① ~ ③ — 막고, 내보내지 않고, 안전하게 비교하기

### ① 입구에서 막기 — 일찍 실패(06-05의 "일찍 던지기")

```java
record Member(String id, String email, List<String> roles) {
    Member {
        Objects.requireNonNull(id, "id");                                         // 메시지 = 이름
        Objects.requireNonNull(email, () -> "회원 " + id + "의 이메일이 없어요");   // 비싼 메시지는 Supplier로
        roles = List.copyOf(Objects.requireNonNullElse(roles, List.of()));        // null이면 기본값 (9+)
    }
}
```

```text
Member[id=m1, email=a@b.c, roles=[]]
① id
② 회원 m2의 이메일이 없어요
③ List.copyOf가 null 원소 거부: NullPointerException
④ checkIndex(5, 3) → Index 5 out of bounds for length 3
```

`null`이 **처음 들어오는 곳**(생성자, 공개 메서드의 입구)에서 막으면, 터지는 위치가 원인 바로 옆이 돼요. 막지 않으면 그 `null`이 객체 안에 저장됐다가 한참 뒤 전혀 다른 곳에서 터지고, 그때는 "누가 넣었는지"를 찾기 어려워요.

| 도우미(`java.util.Objects`) | 하는 일 | 버전 |
|---|---|---|
| `requireNonNull(x)` / `(x, "메시지")` / `(x, () -> 메시지)` | `null`이면 NPE, 아니면 `x` 반환 | 7 / 7 / 8 |
| `requireNonNullElse(x, 기본값)` / `…ElseGet(x, () -> …)` | `null`이면 기본값 | 9 |
| `checkIndex(i, 길이)` 등 | 범위 검사, 표준 메시지로 `IndexOutOfBoundsException` | 9 |
| `isNull`, `nonNull` | 스트림 필터용(`filter(Objects::nonNull)`) | 8 |

### ② `null`을 돌려주지 않기

- **컬렉션·배열**은 `null` 대신 **빈 것**을: `return List.of();` 호출자는 `for`로 그냥 돌면 돼요(『이펙티브 자바』 아이템 54).
- **"없을 수 있는 단일 값"** 은 `Optional<T>`로 돌려줘요. 반환 타입만 보고 "없을 수 있음"을 알 수 있고, `orElse`·`map`으로 처리를 강제해요. `Optional.of(null)`은 NPE, `null`일 수 있으면 `Optional.ofNullable` → [[11-17_Optional_제대로_쓰기|11-17 Optional 제대로 쓰기]]
- **기본 동작이 있는 경우**에는 `null` 객체 패턴: "아무것도 안 하는" 구현(`NoDiscount`, `NoOpListener`)을 돌려줘요.

### ③ `null`과 안전하게 비교하기

`"OK".equals(status)`(리터럴을 앞에), `Objects.equals(a, b)`(둘 다 `null`이어도 안전), `Objects.toString(x, "(없음)")`, `Objects.hash(…)`(04-17). 다만 이건 **증상 완화**예요. `null`이 왜 거기 있는지부터 묻는 게 먼저예요.

**핵심 정리** — NPE는 언박싱·삼항 연산자·오버로딩·불변 컬렉션·문법 속 호출처럼 `null`이 안 보이는 곳에서도 나요. 방어선은 입구에서 막기(`requireNonNull`), 내보내지 않기(빈 컬렉션·`Optional`·`null` 객체), 안전한 비교, 그리고 아래의 타입 표시예요.

## 5. 방어선 ④ — `null` 가능성을 타입에 적고 도구로 검사하기 (JSpecify)

자바 타입은 `null` 가능성을 표현하지 못하니, 그 정보를 **어노테이션**으로 붙이고 별도 도구가 검사하게 하는 방법이 오래 쓰여 왔어요. 문제는 어노테이션이 제각각(JSR-305, JetBrains, Android, Checker Framework…)이었다는 거예요. **JSpecify**는 구글·젯브레인·스프링·OpenJDK 쪽 사람들이 함께 만든 **표준 어노테이션** 묶음으로, 2024년 1.0이 나왔어요.

```java
@NullMarked                                   // 이 패키지(또는 클래스)에서는 "표시 없으면 null 불가"
package com.shop.member;
```

```java
import org.jspecify.annotations.Nullable;

public interface MemberRepository {
    Member findById(long id);                 // null을 돌려주지 않음 (기본)
    @Nullable Member findByEmail(String email);   // null일 수 있음 — 호출자가 검사해야 함
}

Member m = repo.findByEmail(email);
m.name();                                     // 🔴 NullAway/IntelliJ: "@Nullable 값의 역참조"
```

작은 Gradle 프로젝트에 NullAway를 붙여 컴파일해 봤어요(실습 3). `null`이 샐 수 있는 세 곳이 모두 **컴파일 오류**가 됐어요.

```text
Members.java:17: error: [NullAway] dereferenced expression 'findByEmail(email)' is @Nullable
        return "안녕 " + findByEmail(email).name();         // ① 검사 없이 역참조
Members.java:21: error: [NullAway] dereferenced expression 'm.email()' is @Nullable
        return m.email().split("@")[1];                     // ② @Nullable 필드를 검사 없이
Members.java:25: error: [NullAway] passing @Nullable parameter 'null' where @NonNull is required
        return new Member(null, null);                      // ③ name은 null 불가 (email은 괜찮음)
3 errors … BUILD FAILED
```

`Member m = findByEmail(email); return m == null ? "안녕 손님" : "안녕 " + m.name();`처럼 먼저 검사한 코드는 통과했어요. 도구가 `if`와 `? :`의 흐름을 따라가며 "여기서는 `null`이 아니다"를 알아내기 때문이에요. ③에서는 `@Nullable`을 붙인 `email` 자리의 `null`은 넘어가고, 표시가 없는 `name` 자리의 `null`만 걸렸어요. 표시가 없으면 `null` 불가라는 `@NullMarked`의 뜻 그대로예요.

- **`@NullMarked`**: 범위 안에서 표시 없는 타입은 "`null` 아님"이 기본. 그래서 `@Nullable`만 붙이면 돼요(표시가 훨씬 적어요).
- **검사는 도구가**: 컴파일러(`javac`)는 이 어노테이션을 검사하지 않아요(05-10: 어노테이션은 읽는 쪽이 의미를 줌). 빌드에서 **NullAway**(Error Prone 플러그인)나 IDE(IntelliJ)가 읽어서 경고·오류를 내요.
- **생태계**: 스프링 프레임워크 7은 코드베이스 전체에 JSpecify 어노테이션을 붙이고 빌드에서 NullAway로 검사해요. 스프링의 옛 `@Nullable`은 7에서 폐기 예정이 됐어요. Kotlin은 JSpecify 어노테이션을 자기 `null` 안전 타입(`String?`)으로 읽어요.

> [!warning] ⚠️ 함정: 어노테이션은 약속일 뿐, 실행 중에는 아무것도 막지 않아요
> `@NullMarked` 코드라도 검사 도구를 빌드에 붙이지 않았거나, 표시가 없는 옛 라이브러리에서 `null`이 들어오면 그대로 NPE가 나요. JSpecify는 "**컴파일 단계에서 대부분을 잡는**" 장치이고, 외부 입력(JSON·DB·HTTP)의 경계에서는 여전히 ①의 `requireNonNull`이 필요해요.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 숨은 NPE: 언박싱, **삼항 연산자 `? Integer : 0`**, `String.valueOf(null)`(char[] 선택), `List.of(…).contains(null)`, 향상된 `for`·문자열 `switch`·`synchronized`, `getOrDefault`의 `null` 값
> 2. ① 입구에서 막기: `Objects.requireNonNull(x, "이름")`, `requireNonNullElse`(9), 레코드의 간결 생성자
> 3. ② 내보내지 않기: 컬렉션은 빈 것, 단일 값은 `Optional`, 기본 동작은 `null` 객체
> 4. ③ 안전한 비교: `"리터럴".equals(x)`, `Objects.equals`, `Objects.toString(x, 기본)`
> 5. ④ JSpecify(1.0, 2024): `@NullMarked`(기본 null 불가) + `@Nullable`, 검사는 NullAway·IDE. 스프링 7이 채택
> 6. 어노테이션은 실행 중엔 아무것도 막지 않음 → 외부 입력 경계에서는 여전히 ①

## 7. ✅ 스스로 설명해 보기

- [ ] `Integer x = flag ? map.get(k) : 0;`이 NPE를 내는 이유를 설명할 수 있다
- [ ] `String.valueOf(null)`과 `String.valueOf((Object) null)`의 차이를 말할 수 있다
- [ ] "입구에서 막기"가 디버깅을 쉽게 만드는 이유를 말할 수 있다
- [ ] JSpecify의 `@NullMarked`와 `@Nullable`이 각각 무엇을 뜻하고 누가 검사하는지 말할 수 있다

> [!example]- 🧩 퀴즈 1: NPE가 나는 줄은? (클릭해서 정답 확인)
> ```java
> List<String> tags = List.of("java", "spring");
> Map<String, Long> views = new HashMap<>();
> String q = null;
>
> boolean a = tags.contains(q);                  // (가)
> long b = views.getOrDefault("x", 0L);          // (나)
> String c = String.valueOf(q);                  // (다)
> boolean d = "java".equals(q);                  // (라)
> long e = views.get("x");                       // (마)
> ```
> **정답**: (가)와 (마)
> **해설**: (가) 불변 리스트(`List.of`)는 `contains(null)`도 NPE. (나) 키가 없으니 `0L`, 언박싱해도 안전. (다) `q`는 `String` 타입 변수라 `valueOf(Object)`가 선택돼 `"null"`(③의 함정은 **리터럴 `null`** 을 직접 넘길 때). (라) 리터럴을 앞에 두면 안전. (마) `get`의 `null`을 `long`으로 언박싱하다 NPE.

> [!example]- 🧩 퀴즈 2: 이 API를 `null`에 안전하게 고쳐 보세요 (클릭해서 정답 확인)
> ```java
> public class CouponService {
>     public List<Coupon> findUsable(Member m) {
>         if (m.getCoupons() == null) return null;
>         return m.getCoupons().stream().filter(Coupon::usable).toList();
>     }
>     public Coupon findBest(Member m) {          // 쓸 수 있는 쿠폰이 없으면 null
>         …
>     }
> }
> ```
> **정답 예시**:
> ```java
> @NullMarked
> public class CouponService {
>     public List<Coupon> findUsable(Member m) {
>         Objects.requireNonNull(m, "member");
>         return m.coupons().stream().filter(Coupon::usable).toList();   // coupons()는 null 대신 빈 리스트를 돌려주게
>     }
>     public Optional<Coupon> findBest(Member m) { … }                   // "없음"은 Optional로
> }
> ```
> **해설**: ① 입력 `m`은 입구에서 막고, ② 컬렉션은 `null` 대신 빈 리스트(근본적으로는 `Member`가 `coupons`를 빈 리스트로 초기화), ③ "없을 수 있는 단일 값"은 `Optional`로 타입에 드러내고, ④ `@NullMarked`로 나머지는 `null` 불가가 기본이라는 걸 선언해요.

> [!success] ➡️ 다음 노트
> [[06-11_예외_처리_베스트_프랙티스와_안티패턴|06-11 예외 처리 베스트 프랙티스와 안티패턴]] — 지금까지 본 예외 지식을 "언제 잡고, 언제 던지고, 무엇을 남길지"의 실무 원칙과 흔한 안티패턴 목록으로 정리해요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(삼항 연산자의 타입 규칙, `String.valueOf(null)`의 오버로딩, 불변 컬렉션이 `null`을 거부하는 이유, JVM은 NPE를 어떻게 감지하나, 널 불가 타입의 미래) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/06-10/` (`NullTraps.java`, `FailFast.java`, 실습 3의 Gradle 프로젝트 `nullaway/`)

> [!todo] 🛠️ 실습 1 — 열두 가지 함정
> ```bash
> cd _examples/06-10
> javac -g -d out NullTraps.java && java -cp out NullTraps
> ```

> [!todo] 🛠️ 실습 2 — 입구에서 막기
> ```bash
> javac -d out FailFast.java && java -cp out FailFast
> ```

> [!todo] 🛠️ 실습 3 — JSpecify + NullAway를 내 프로젝트에 (Gradle)
> ```kotlin
> plugins {
>     java
>     id("net.ltgt.errorprone") version "5.2.0"      // javac 포크와 --add-exports를 알아서 처리해요
> }
> dependencies {
>     implementation("org.jspecify:jspecify:1.0.0")
>     errorprone("com.google.errorprone:error_prone_core:2.54.0")
>     errorprone("com.uber.nullaway:nullaway:0.14.4")
> }
> tasks.withType<JavaCompile>().configureEach {
>     options.errorprone {
>         error("NullAway")                          // 경고 대신 컴파일 오류로
>         option("NullAway:OnlyNullMarked", "true")  // @NullMarked 범위만 검사
>     }
> }
> ```
> ```bash
> cd _examples/06-10/nullaway
> gradle compileJava          # 오류 3개로 실패하는 게 정답. JDK 25에서는 Gradle 9.1 이상이 필요해요
> ```
> **변형 과제**
> 1. 오류 세 곳을 고쳐 `BUILD SUCCESSFUL`을 만들어 보세요. ①은 `requireNonNull`, ②는 `null`이면 `"(없음)"`, ③은 이름을 `"손님"`으로 바꾸면 통과해요(실측).
> 2. `legacy/OldMembers.java`에도 똑같은 실수(`nick(id).toUpperCase()`)가 있는데 오류가 안 나요. 이 패키지에는 `@NullMarked`가 없어서예요. `legacy`에도 `package-info.java`를 만들어 붙이면 어떻게 되나요?
>
> Maven으로 붙이는 설정은 [[21-10_정적_분석_도구|21-10 정적 분석 도구]]에 있어요.

### 🔬 내부 동작

#### 삼항 연산자의 타입 규칙 — 왜 `Integer`가 `int`가 되나

JLS §15.25는 조건 연산자 `? :`를 피연산자 타입에 따라 **불린·숫자·참조** 조건식으로 나눠요. 한쪽이 `Integer`, 다른 쪽이 `int`면 **숫자 조건식**이 되고, 결과 타입은 이항 숫자 승격(03-04)을 거친 `int`예요. 그래서 `Integer` 쪽을 언박싱하는 코드가 컴파일러에 의해 **삽입**돼요. 대입받는 변수가 `Integer`여도 이미 `int`로 계산한 뒤 다시 박싱하는 거예요. 양쪽을 `Integer`로 맞추면 "두 피연산자의 타입이 같으면 결과도 그 타입"(§15.25.2)이라 결과가 `Integer`가 되고 언박싱이 사라져요.

#### `String.valueOf(null)`이 `char[]`를 고르는 이유

`String.valueOf`에는 `(Object)`, `(char[])`, `(int)` 등 여러 오버로드가 있어요. 리터럴 `null`은 어떤 참조 타입에도 맞으니 `(Object)`와 `(char[])` 둘 다 후보인데, 오버로딩 해석은 **가장 구체적인** 메서드를 골라요(03-15). `char[]`는 `Object`의 하위 타입이라 더 구체적이죠. 그래서 `valueOf(char[] data)`가 불리고, 그 안의 `new String(data)` → `String(char[] value)` 생성자가 `value.length`를 읽다 NPE가 나요(메시지의 `"value"`가 그 생성자의 매개변수예요). 변수 `String q = null; String.valueOf(q)`는 컴파일 시점 타입이 `String`이라 `(Object)` 쪽이 선택돼서 괜찮아요.

#### 불변 컬렉션이 `contains(null)`까지 거부하는 이유

JDK 9의 `List.of`·`Set.of`·`Map.of`(JEP 269)는 `null` 원소를 허용하지 않기로 설계됐어요. `null`을 담을 수 없는 컬렉션에 "`null`이 들어 있나?"라고 묻는 건 **호출자의 버그일 가능성이 높다**고 보고, 조용히 `false`를 돌려주는 대신 NPE로 알려요. `Collection.contains`의 Javadoc도 "지정한 원소가 `null`이고 이 컬렉션이 `null` 원소를 허용하지 않으면 `NullPointerException`(선택적)"을 허용해요. 반면 `ArrayList`는 `null`을 담을 수 있으니 `false`를 돌려줘요(⑥). 같은 `List` 인터페이스라도 구현에 따라 다르다는 점이 함정이에요 → [[10-17_불변_컬렉션|10-17 불변 컬렉션]]

#### JVM은 NPE를 어떻게 감지하나

`getfield`, `invokevirtual` 같은 명령은 `null` 참조를 만나면 NPE를 던지도록 명세돼 있어요(JVMS). 그런데 JIT 컴파일된 코드가 매번 `if (ref == null)` 비교를 하면 느리겠죠. HotSpot은 많은 경우 이 검사를 **생략**하고, `null`(주소 0 근처)을 실제로 읽어서 **운영체제의 메모리 보호 신호**(SIGSEGV)가 나면 그걸 가로채 NPE로 바꿔요("암묵적 null 검사"). 정상 경로에는 비용이 0이고, NPE가 실제로 날 때만 비싸요. 그래서 NPE가 **자주** 나는 지점은 JIT이 명시적 검사로 다시 컴파일하거나, 06-09의 `OmitStackTraceInFastThrow` 같은 최적화가 붙어요 → [[17-05_JIT_관찰하기|17-05 JIT 관찰하기]]

#### 널 불가 타입의 미래

Valhalla 프로젝트는 값 객체(JEP 401, JDK 28 Preview 목표)와 함께 **널 불가·널 허용 타입**을 언어에 넣는 방안을 준비하고 있어요. 초안 JEP(JDK-8303099, "Null-Restricted and Nullable Types")은 `String!`(널 불가), `String?`(널 허용) 같은 표기를 제안하는데, 2026년 10월 기준 **아직 초안**이고 목표 버전이 없어요. 언어 차원의 표시가 들어오기 전까지는 JSpecify가 현실적인 표준이에요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 7 | `java.util.Objects`(`requireNonNull`, `equals`, `hash`, `toString`) | JDK 7 |
| 8 | `Optional`, `requireNonNull(x, Supplier)`, `Objects.isNull`·`nonNull` | JDK 8 |
| 9 | 불변 컬렉션 팩토리(`null` 거부), `requireNonNullElse(Get)`, `checkIndex` | JEP 269 |
| 14 / 15 | 도움말 NPE / 기본 켜짐 | JEP 358 (06-09) |
| 21 | 패턴 `switch`의 `case null` | JEP 441 (05-06) |
| 2024 | JSpecify 1.0(`@NullMarked`·`@Nullable`·`@NonNull`·`@NullUnmarked`) | jspecify.dev |
| 2025 | 스프링 프레임워크 7이 JSpecify + NullAway 채택 | Spring Framework 7 문서 |
| (초안) | 널 불가·널 허용 타입(`String!`/`String?`) | JDK-8303099 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "모든 곳에 `if (x != null)`을 넣으면 안전하다"
> **사실**: 방어 코드가 퍼지면 "`null`이면 어떻게 해야 하는가"가 매번 임의로 정해져요(조용히 넘어가기, 기본값, 빈 문자열…). 버그가 숨고, 결국 엉뚱한 곳에서 잘못된 결과가 나와요. `null`이 들어오면 안 되는 곳은 **입구에서 크게 실패**하게 하고, `null`이 정상인 곳은 **타입(`Optional`, `@Nullable`)으로 드러내는** 게 원칙이에요.

> [!bug] 🙅 흔한 오해: "`Optional`을 필드나 매개변수에도 쓰면 `null` 문제가 사라진다"
> **사실**: `Optional`은 **반환 타입**용으로 설계됐어요. 필드·매개변수·컬렉션 원소에 쓰면 `Optional` 자체가 `null`일 수 있고, 직렬화되지 않고, 할당 비용도 생겨요. 필드·매개변수의 `null` 가능성은 `@Nullable`로 표시하는 게 맞아요 → [[11-17_Optional_제대로_쓰기|11-17 Optional 제대로 쓰기]]

### 🏭 20년차 실무 노트

- **새 모듈은 `@NullMarked`로 시작해요.** 패키지 단위로 `package-info.java`에 붙이고 NullAway를 `OnlyNullMarked` 모드로 켜면, 오래된 코드는 그대로 두고 새 코드부터 점진적으로 `null` 안전을 넓힐 수 있어요.
- **경계에서 `null`을 정규화해요.** JSON 역직렬화, DB 조회 결과, 외부 API 응답을 도메인 객체로 바꾸는 곳에서 `null`을 빈 컬렉션·기본값·`Optional`로 바꾸거나 거부해요. 그 안쪽 도메인은 "`null` 없음"을 믿어요(05-09의 "경계에서 검증").
- **맵에 `null` 값을 넣지 마세요.** `get`의 `null`이 "키 없음"인지 "값이 `null`"인지 구별할 수 없게 되고, `getOrDefault`·`merge`·`computeIfAbsent`의 동작도 헷갈려요. `ConcurrentHashMap`은 아예 `null` 키·값을 거부해요 → [[14-11_동시성_컬렉션|14-11 동시성 컬렉션]]

> [!danger] 🔥 실무 사고 — "VIP 보너스 계산에서만 가끔 서버 오류가 나요"
> **증상**: 포인트 적립 API가 아주 드물게 500 오류를 냈어요. 로그의 NPE는 `Cannot invoke "java.lang.Integer.intValue()" because the return value of "java.util.Map.get(Object)" is null`였는데, 해당 줄은 `Integer bonus = member.isVip() ? bonusTable.get(member.grade()) : 0;`이었고 코드 어디에도 `int`는 없었어요.
> **원인**: 3절 ②의 삼항 연산자 함정이에요. 한쪽이 `int` 리터럴 `0`이라 식 전체의 타입이 `int`가 되어, VIP인데 보너스 표에 등급이 없는 경우(새로 추가된 등급) `null`을 언박싱하다 터졌어요. 테스트의 VIP 회원은 모두 표에 있는 등급이었어요.
> **해결**: `bonusTable.getOrDefault(member.grade(), 0)`으로 바꿔 표에 없는 등급의 기본값을 명시했어요. 그리고 등급을 `enum`으로 바꾸고 `EnumMap`을 써서 "모든 등급에 값이 있는지"를 시작 시 검증하게 했어요(05-02). 정적 분석(ErrorProne의 조건식 언박싱 경고, IntelliJ 검사)도 켰어요.
> **교훈**: 박싱 타입과 기본형이 섞인 식은 **컴파일러가 몰래 언박싱**을 넣을 수 있어요. `Integer`와 `int`가 한 식에 섞이면 의심하세요. 그리고 "표에 없으면?"은 `null`이 아니라 **명시적인 기본값이나 실패**로 답하세요.

### 🎤 면접 포인트

> [!question]- Q. `NullPointerException`을 줄이기 위해 어떤 전략을 쓰나요?
> **답변 뼈대**: 네 가지를 조합합니다. 첫째, `null`이 들어오면 안 되는 공개 메서드와 생성자의 입구에서 `Objects.requireNonNull`로 바로 실패시켜 원인 근처에서 드러나게 합니다. 둘째, `null`을 반환하지 않습니다. 컬렉션은 빈 컬렉션을, 없을 수 있는 단일 값은 `Optional`을 반환하고, 기본 동작이 있으면 null 객체 패턴을 씁니다. 셋째, 비교는 `Objects.equals`나 리터럴을 앞에 둔 `equals`로 안전하게 합니다. 넷째, JSpecify의 `@NullMarked`와 `@Nullable`로 `null` 가능성을 타입에 표시하고 NullAway나 IDE로 빌드 시점에 검사합니다. 또 언박싱, 삼항 연산자의 숫자 승격, 불변 컬렉션의 `contains(null)`처럼 `null`이 보이지 않는 곳에서 나는 NPE도 주의합니다.
> **꼬리 질문** → "`Optional`을 필드에 쓰면 안 되나요?" → `Optional`은 반환 타입용으로 설계되어 직렬화되지 않고, 필드 자체가 `null`일 수 있어 문제를 해결하지 못하며 할당 비용도 있습니다. 필드의 `null` 가능성은 `@Nullable`로 표시합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): `NullTraps.java`(12가지 함정과 도움말 NPE 메시지), `FailFast.java`(`requireNonNull` 세 형태, `requireNonNullElse`, `List.copyOf`의 `null` 거부, `checkIndex`, `Objects.toString`, `Optional.of(null)`)
- 실행 확인(2026-12-23, JDK 25.0.5.1, Gradle 9.9.4): `nullaway/`(`net.ltgt.errorprone` 5.2.0, Error Prone 2.54.0, NullAway 0.14.4, JSpecify 1.0.0에서 오류 3개로 실패, `@NullMarked`가 없는 `legacy` 패키지는 오류 없음, 세 곳을 고치면 성공)
- JLS 25 §15.25 (Conditional Operator `? :`: 숫자 조건식), §15.12.2.5 (Choosing the Most Specific Method), §5.1.8 (Unboxing Conversion)
- `java.util.Objects`, `java.util.List#of`, `java.util.Collection#contains` Javadoc(JDK 25) · JEP 269 (Convenience Factory Methods for Collections), JEP 358
- JSpecify 1.0.0 (InfoQ 2024-08-12 보도: `@Nullable`·`@NonNull`·`@NullMarked`·`@NullUnmarked`) · Spring Framework 7 레퍼런스 "Null-safety"(JSpecify + NullAway, 옛 `@Nullable` 폐기 예정, Kotlin 변환) · JDK-8303099 (JEP 초안 "Null-Restricted and Nullable Types (Preview)")
- Tony Hoare, "Null References: The Billion Dollar Mistake"(QCon London, 2009) · Joshua Bloch, 『Effective Java』 3판 아이템 54(빈 컬렉션 반환), 55(`Optional` 반환)
