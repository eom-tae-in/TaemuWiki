---
id: "04-18"
title: toString·clone·finalize
part: "[[04-00_객체지향_기본_지도]]"
level: 2
since: ""
checked_jdk: 25
status: review
prereq: ["[[04-16_Object_클래스]]", "[[04-17_equals와_hashCode]]"]
aliases: [toString, clone, Cloneable, CloneNotSupportedException, 얕은 복사, 깊은 복사, shallow copy, deep copy, 복사 생성자, copy constructor, finalize, finalization, JEP 421, Cleaner, try-with-resources, AutoCloseable, 객체 부활, resurrection, --finalization=disabled]
tags: [java/oop, java/lang, level/2]
---

# 04-18. toString·clone·finalize — 하나는 꼭 쓰고, 둘은 피하세요

> [!abstract] 🧭 이 노트의 자리
> **앞에서** `Object`의 11개 메서드 지도를 그리고(04-16), 그중 `equals`·`hashCode`를 깊이 봤어요([[04-17_equals와_hashCode|04-17]]).
> **이 노트**에서는 남은 세 메서드를 봐요. **`toString`** 은 거의 모든 클래스가 재정의해야 할 디버깅의 친구, **`clone`** 은 "망가진 설계"로 불리며 대안이 정석이 된 메서드, **`finalize`** 는 JDK에서 퇴장 중인 메서드예요. 각각 왜 그런지, 무엇을 대신 쓰는지 실험으로 확인해요.
> **다음**에는 클래스 안에 클래스를 넣는 네 가지 방법과, 그중 하나가 만드는 메모리 누수를 애니메이션으로 봐요: [[04-19_중첩_클래스_4종|04-19 중첩 클래스 4종]]
>
> **본편** 약 25분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2

## 1. 한 문장으로, 그리고 비유

> **`toString`은 객체를 사람이 읽을 문자열로 보여 주는 메서드라 거의 항상 재정의해요. `clone`은 생성자를 거치지 않고 필드를 통째로 얕게 복사하는 위험한 장치라 복사 생성자·팩터리로 대신해요. `finalize`는 GC가 언제 부를지 모르는 정리 메서드라 쓰지 않고, `try-with-resources`와 `Cleaner`로 대신해요.**

> [!tip] 🏭 자바 공장 비유 — 이름표, 복사기, 유언장
> - **`toString` = 물건의 이름표.** 기본 이름표는 "설계도 이름@번호"뿐이라 아무 정보가 없어요. 직접 쓴 이름표(`Order[id=42, status=PAID]`)는 문제가 생겼을 때 누구든 바로 알아봐요. 단, 이름표에 **금고 비밀번호**를 적으면 안 되겠죠.
> - **`clone` = 겉만 복사하는 복사기.** 서류철을 복사하면 겉표지는 새것인데, 안에 끼워 둔 **원본 서류**(배열·리스트)는 원래 서류철과 **같은 것**을 같이 가리켜요. 게다가 복사기는 **검수대(생성자)를 거치지 않아요.**
> - **`finalize` = 언제 읽힐지 모르는 유언장.** "내가 버려지면 문단속을 해 주세요"라고 써 두지만, 청소부(GC)가 **언제** 올지, **오기는 할지** 모르고, 유언장을 읽은 청소부가 물건을 **다시 살려 내기**까지 해요.
>
> **비유가 깨지는 지점**: 배열의 `clone()`만큼은 예외적으로 안전하고 편리해요(4절).

## 2. `toString` — 꼭 재정의하세요

### 왜?

로그, 예외 메시지, 디버거, 문자열 연결(`"주문: " + order`), `println`, 컬렉션 출력이 모두 `toString()`을 불러요. 기본 버전(`Member@6d06d69c`)은 장애가 난 순간 아무 도움이 안 돼요.

```java
static final class Member {
    private final long id;
    private final String email;
    private final String password;                    // 민감 정보!
    @Override public String toString() {
        return "Member[id=" + id + ", email=" + mask(email) + "]";   // 비밀번호는 빼고, 이메일은 가림
    }
}
```

```text
Member[id=7, email=t***@example.com]
Point[x=1, y=2]   ← record는 자동
null 출력 → null   (문자열 연결은 String.valueOf로 null을 "null"로)
```

### 잘 쓰는 규칙

- **식별에 필요한 정보는 넣고, 민감 정보는 빼요.** 비밀번호·토큰·주민번호·카드번호는 절대 넣지 않고, 이메일·전화번호는 가려요. `toString`은 로그로 흘러가 **수년간 보관**돼요.
- **연관 객체는 식별자만.** 상대 객체의 `toString`을 통째로 포함하면 양방향 관계에서 무한 재귀가 나요(04-16의 실무 사고).
- **형식에 프로그램이 기대게 하지 마세요.** `toString` 결과를 파싱하는 코드가 생기면 형식을 못 바꿔요. 기계가 읽을 형식이 필요하면 별도 메서드(`toJson()`)를 만들어요.
- **`record`는 `이름[필드=값, …]`을 자동으로** 만들어요. 민감 필드가 있는 `record`라면 `toString`을 직접 재정의해요.
- 문자열 연결에서 `null`은 `"null"`로 바뀌어 NPE가 안 나지만, `obj.toString()`을 **직접** 부르면 NPE예요. `String.valueOf(obj)`나 `Objects.toString(obj, "기본값")`을 써요(04-16).

## 3. `clone` — 왜 "망가진" 설계인가

`clone`을 쓰려면 이 모든 걸 해야 해요.
1. 클래스가 **`Cloneable`**(메서드 없는 마커 인터페이스, 04-13)을 구현해야 하고,
2. `Object`의 `protected clone()`을 `public`으로 **재정의**하고,
3. `super.clone()`이 던지는 **checked 예외** `CloneNotSupportedException`을 처리하고,
4. 반환값을 **캐스팅**해야 해요.

`Cloneable`을 안 구현하면 `super.clone()`이 예외를 던져요. 인터페이스가 **메서드를 정의하지 않고** 부모 클래스의 `protected` 메서드 동작만 바꾸는, 아주 이상한 구조예요.

```text
Cloneable 없이 clone() → java.lang.CloneNotSupportedException: ToStringClone$NotCloneable
```

그리고 진짜 문제는 동작이에요(`ToStringClone.java`).

```java
static class Team implements Cloneable {
    String name;
    String[] members;
    Team(String name, String... members) { …; System.out.println("(Team 생성자 실행)"); }
    @Override public Team clone() {
        try { return (Team) super.clone(); }                 // 필드를 그대로 복사(얕은 복사)
        catch (CloneNotSupportedException e) { throw new AssertionError(e); }
    }
}
Team a = new Team("백엔드", "민지", "태인");
Team b = a.clone();                                          // 생성자 출력이 안 나옴!
b.members[0] = "바뀜";
```

```text
    (Team 생성자 실행)                                       ← a를 만들 때 한 번뿐
b.members[0] 바꾼 뒤 a.members = [바뀜, 태인]   ← 배열을 공유(얕은 복사)
```

| 문제 | 설명 |
|---|---|
| **생성자를 건너뜀** | `Object.clone()`은 메모리를 통째로 복사해 객체를 만들어요. 생성자의 검사·초기화가 실행되지 않아 불변식이 깨질 수 있어요 |
| **얕은 복사** | 참조 필드(배열·리스트·가변 객체)는 **위치만** 복사돼 원본과 공유해요. 깊은 복사는 직접 해야 해요 |
| **`final` 필드와 충돌** | 깊은 복사를 하려면 `clone` 안에서 필드에 새 배열을 넣어야 하는데, `final` 필드는 다시 넣을 수 없어요 |
| **상속과 얽힘** | 부모가 `clone`을 제대로 구현하지 않으면 자식도 제대로 못 해요 |

### 대안: 복사 생성자·복사 팩터리

```java
Team(Team other) {                                           // 복사 생성자
    this(other.name, other.members.clone());                 // 생성자를 거치고, 깊이를 명시적으로 정함
}
// 복사 생성자 뒤 a.members = [바뀜, 태인], c.members = [바뀜, 독립]   ← 독립적
```

복사 생성자(또는 `static Team copyOf(Team t)`)는 **생성자를 거치니** 검사가 실행되고, `final` 필드도 정상적으로 채우고, 예외·캐스팅도 없어요. JDK도 이 방식을 써요(`new ArrayList<>(other)`, `List.copyOf(list)`, `new HashMap<>(map)`). 불변 객체라면 복사 자체가 필요 없어요(04-20).

> [!note] 배열의 `clone()`은 예외적으로 OK
> 배열은 언어 차원에서 `public`이고 예외도 없고 반환 타입도 자기 타입인 `clone()`을 가져요. `int[] copy = arr.clone();`은 기본형 배열이라면 완벽한 복사예요. 다만 **객체 배열**은 여전히 얕은 복사(원소 객체 공유)라는 점만 기억해요(03-11, 03-12).

## 4. `finalize` — 퇴장 중인 메서드

`finalize()`는 "GC가 이 객체를 치우기 전에 불러 주는 메서드"로 만들어졌어요. 파일·소켓 같은 자원을 닫는 마지막 안전망으로 쓰라는 의도였죠. 그런데 실제로는 이런 문제가 있었어요(`FinalizeVsCleaner.java`).

```text
1) finalize: 객체를 버리고 GC 요청
    finalize #1 (스레드: Finalizer)
    finalize #3 (스레드: Finalizer)      ← 순서 보장 없음
    finalize #2 (스레드: Finalizer)
   부활한 객체 수 = 1                    ← #2가 finalize 안에서 자기를 다시 살려 냄
```

| 문제 | 설명 |
|---|---|
| **언제 불릴지 모름** | GC가 돌아야 불리고, GC는 메모리가 부족할 때 돌아요. 파일 핸들이 먼저 바닥날 수 있어요. **불린다는 보장조차 없어요** |
| **순서 없음** | 여러 객체의 `finalize` 순서를 정할 수 없어요 |
| **부활** | `finalize` 안에서 `this`를 어딘가에 저장하면 객체가 **다시 살아나요.** 버그와 보안 공격의 통로가 됐어요 |
| **느린 GC** | `finalize`가 있는 객체는 GC 한 번에 치울 수 없고, 별도 `Finalizer` 스레드의 큐를 거쳐요. 그 스레드가 밀리면 메모리가 쌓여 `OutOfMemoryError`까지 가요 |
| **예외는 조용히 사라짐** | `finalize`에서 던진 예외는 무시돼요 |

그래서 JDK 9에서 `@Deprecated`, JDK 18(JEP 421)에서 **제거 예정**으로 표시됐어요. JDK 18부터는 `--finalization=disabled` 옵션으로 아예 끌 수 있어요. 위 실습을 이 옵션으로 돌리면 `finalize`는 **한 번도 불리지 않아요**(부활한 객체 수 = 0). 미래 버전에서는 이게 기본이 되고, 결국 메서드 자체가 사라질 예정이에요.

### 대안: `try-with-resources` + (필요하면) `Cleaner`

```java
try (NewResource r = new NewResource(10)) {      // AutoCloseable
    System.out.println("사용 중…");
}                                                // 블록이 끝나는 즉시 close()
// 정리 #10 (close로)
```

자원은 **쓰는 쪽이 명시적으로 닫는 것**이 정답이에요. `AutoCloseable`을 구현하고 `try-with-resources`로 쓰면, 예외가 나도 **블록이 끝나는 즉시** 확실히 닫혀요 → [[06-06_try-with-resources|06-06 try-with-resources]]

누군가 `close()`를 잊을 때를 대비한 **안전망**이 필요하면 JDK 9의 `java.lang.ref.Cleaner`를 써요. 정리 동작을 별도 객체(`Runnable`)로 등록해 두면, 객체에 닿을 수 없게 됐을 때 Cleaner 스레드가 그 동작을 실행해요.

```text
3) close를 잊은 경우: GC가 돌면 Cleaner가 안전망으로
    정리 #20 (Cleaner 안전망으로)
```

`finalize`와 달리 정리 동작이 **원래 객체를 참조하지 않아서 부활이 불가능**하고, `close()`에서 `cleanable.clean()`을 부르면 **딱 한 번만** 실행돼요. 그래도 GC 타이밍에 기대는 건 마찬가지라, Cleaner는 어디까지나 **안전망**이지 주된 정리 방법이 아니에요 → [[16-12_finalize의_문제와_Cleaner|16-12 finalize의 문제와 Cleaner]]

> [!example]- 🔮 예측해 보기: 배열 `clone()`, 둘 다 안전할까? (클릭해서 정답 확인)
> ```java
> String[] n1 = {"사과"};
> String[] n2 = n1.clone();
> n2[0] = "배";
>
> StringBuilder[] s1 = {new StringBuilder("사과")};
> StringBuilder[] s2 = s1.clone();
> s2[0].append("즙");
>
> System.out.println(n1[0] + " " + s1[0]);
> ```
> **정답**: `사과 사과즙`
> **해설**: `clone()`은 칸을 새로 만들지만 칸에 든 **위치**는 그대로 복사해요. `n2[0] = "배"`는 새 배열의 칸을 바꾼 거라 `n1`은 그대로예요. `s2[0].append(…)`는 두 배열이 **함께 가리키는 객체**를 고친 거라 `s1`에서도 보여요.
> **흔한 오해**: "배열 `clone()`은 괜찮다고 했으니 완전히 독립이다." 괜찮은 건 기본형이나 `String`처럼 **바뀌지 않는 값**이 들었을 때예요.
> **더 생각해 보기**: 이 노트의 `Team` 복사 생성자가 `members.clone()`으로 충분했던 것도 `members`가 `String[]`이라서예요. `StringBuilder[]`나 `Date[]`였다면 원소까지 하나씩 복사해야 해요.

**핵심 정리** — `toString`: 항상 재정의(민감 정보 제외, 연관 객체는 ID만). `clone`: 쓰지 말고 복사 생성자·팩터리(배열 `clone`은 OK). `finalize`: 쓰지 말고 `try-with-resources`, 안전망은 `Cleaner`.

## 5. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `toString`은 로그·디버거·문자열 연결이 부름 → **거의 항상 재정의**. `record`는 자동
> 2. `toString`에 **민감 정보 금지**, 연관 객체는 **식별자만**, 결과를 파싱하는 코드 금지
> 3. `clone`: `Cloneable` + `protected`→`public` + checked 예외 + 캐스팅. **생성자를 건너뛰고 얕게 복사**
> 4. 대안: **복사 생성자·복사 팩터리**(`new ArrayList<>(x)`, `List.copyOf`), 불변이면 복사 불필요. 배열 `clone()`은 OK(얕음 주의)
> 5. `finalize`: 시점·순서·실행 보장 없음, 부활, GC 지연 → 9 폐기 예고, 18 제거 예정(JEP 421), `--finalization=disabled`
> 6. 대안: **`AutoCloseable` + `try-with-resources`**, 안전망으로 **`Cleaner`**(9+)

## 6. ✅ 스스로 설명해 보기

- [ ] `toString`에 넣을 것과 넣지 말아야 할 것을 각각 말할 수 있다
- [ ] `clone`이 생성자를 건너뛰고 얕은 복사를 해서 생기는 문제를 예로 설명할 수 있다
- [ ] 복사 생성자가 `clone`보다 나은 이유 세 가지를 말할 수 있다
- [ ] `finalize`의 문제와, 그 대안 두 가지의 역할 차이를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 출력은? (클릭해서 정답 확인)
> ```java
> class Box implements Cloneable {
>     List<String> items = new ArrayList<>();
>     Box() { System.out.println("생성"); }
>     @Override public Box clone() throws CloneNotSupportedException { return (Box) super.clone(); }
> }
> Box a = new Box();
> a.items.add("사과");
> Box b = a.clone();
> b.items.add("배");
> System.out.println(a.items);
> ```
> **정답**:
> ```text
> 생성
> [사과, 배]
> ```
> **해설**: "생성"은 `a`를 만들 때 **한 번만** 찍혀요. `clone`은 생성자를 거치지 않아요. 그리고 `items` 리스트는 위치만 복사되어 `a`와 `b`가 **같은 리스트**를 공유하니, `b`에 넣은 "배"가 `a`에서도 보여요.

> [!example]- 🧩 퀴즈 2: 이 코드의 문제는? (클릭해서 정답 확인)
> ```java
> class LogFile {
>     private final FileOutputStream out;
>     LogFile(String path) throws IOException { out = new FileOutputStream(path); }
>     void write(String s) throws IOException { out.write(s.getBytes()); }
>     @Override protected void finalize() throws IOException { out.close(); }   // 버려지면 닫히겠지?
> }
> ```
> **정답**: 파일이 **언제 닫힐지 모르고**, 닫히지 않을 수도 있어요.
> **해설**: 요청마다 `new LogFile(...)`을 만들고 버리면, GC가 돌기 전까지 파일 핸들이 계속 쌓여 `Too many open files`가 먼저 터져요. 그리고 버퍼에 남은 내용이 기록되지 않을 수도 있어요. `LogFile implements AutoCloseable`로 바꾸고 `try (var log = new LogFile(p)) { … }`로 써요. `--finalization=disabled`(또는 미래의 기본값)에서는 아예 안 닫혀요.

> [!success] ➡️ 다음 노트
> [[04-19_중첩_클래스_4종|04-19 중첩 클래스 4종]] — 클래스 안의 클래스: `static` 중첩, 내부, 지역, 익명 클래스. 그리고 내부 클래스가 몰래 붙잡는 "바깥 객체 참조"가 메모리 누수가 되는 과정을 애니메이션으로 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`Object.clone`의 정체, 문자열 연결과 `toString`, `Finalizer` 스레드, Cleaner의 구조) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/04-18/` (`ToStringClone.java`, `FinalizeVsCleaner.java`)

> [!todo] 🛠️ 실습 1 — toString과 clone
> ```bash
> cd _examples/04-18
> java ToStringClone.java
> ```

> [!todo] 🛠️ 실습 2 — finalize를 끄면?
> ```bash
> java FinalizeVsCleaner.java
> java --finalization=disabled FinalizeVsCleaner.java
> ```
> 두 번째 실행에서는 `finalize` 줄이 하나도 안 나와요. 운영 중인 서비스를 이 옵션으로 돌려 보면, 아직 `finalize`에 기대는 라이브러리가 있는지 확인할 수 있어요(JFR의 `jdk.FinalizerStatistics` 이벤트로도 볼 수 있어요).

### 🔬 내부 동작

#### `Object.clone()`의 정체

`Object.clone()`은 `native` 메서드로, 같은 클래스의 새 객체를 할당한 뒤 **원본의 필드 영역을 메모리 그대로 복사**해요. 생성자도 필드 초기값도 실행되지 않으니, 생성자에서 하던 등록(예: 생성 개수 세기, 리스너 등록)이 복사본에서는 빠져요. 머리말의 해시·잠금 상태는 새로 시작하고요. 메모리 복사라서 빠르긴 하지만, 그 속도 때문에 감수할 위험이 너무 커요.

#### 문자열 연결은 `toString`을 어떻게 부를까

JDK 9부터 `"주문: " + order`는 `invokedynamic`으로 `StringConcatFactory`에 맡겨져요(JEP 280). 실행 중에 만들어진 연결 코드가 각 인자를 `String.valueOf(…)`로 바꾸는데, `null`이면 `"null"`, 아니면 `toString()`을 불러요. 그래서 연결에서는 NPE가 안 나요. 반대로 `toString()`이 느리거나 부작용(지연 로딩, 락)이 있으면 **로그 한 줄이 비싸져요.** `log.debug("x={}", x)`처럼 자리표시자를 쓰는 로깅은 해당 레벨이 꺼져 있으면 `toString()`을 부르지 않아요 → [[07-05_문자열_연결의_진화|07-05 문자열 연결의 진화]]

#### `Finalizer` 스레드가 밀리면

`finalize`를 재정의한 클래스의 객체는 만들어질 때부터 JVM이 따로 등록해 두고(`Finalizer` 참조), GC가 "닿을 수 없음"을 발견하면 바로 치우지 않고 **큐에 넣어요.** 우선순위가 낮은 `Finalizer` 스레드 하나가 큐에서 꺼내 `finalize()`를 부르고, 그다음 GC에서야 메모리가 회수돼요. 객체를 만드는 속도가 `finalize` 처리 속도보다 빠르면 큐가 끝없이 길어져 힙이 터져요. 이 이유 하나만으로도 성능에 민감한 코드에서 `finalize`는 금지였어요.

#### `Cleaner`의 구조

`Cleaner`는 내부적으로 **`PhantomReference`** 를 써요. 객체가 완전히 닿을 수 없게 되면 참조 큐에 알림이 오고, Cleaner 스레드가 등록된 정리 동작을 실행해요. 정리 동작은 **원래 객체를 참조하면 안 돼요**(참조하면 그 객체가 영원히 닿을 수 있어 정리가 안 돼요). 그래서 실습처럼 필요한 상태만 담은 `static` 중첩 클래스로 만들어요. 람다로 만들다 실수로 `this`를 잡는 게 흔한 버그예요 → [[16-11_참조의_4가지_강도|16-11 참조의 4가지 강도]]

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | `toString`, `clone`/`Cloneable`, `finalize` | JLS 1판 |
| 1.2 | `PhantomReference`·`ReferenceQueue` | |
| 5 | 공변 반환: `clone()`이 자기 타입 반환 가능 | |
| 7 | `try-with-resources`, `AutoCloseable` | JSR 334 |
| 9 | `finalize` `@Deprecated`, **`Cleaner`** 추가, 문자열 연결 `invokedynamic` | JEP 280 |
| 16 | `record`의 `toString` 자동 생성 | JEP 395 |
| 18 | `finalize` **제거 예정**, `--finalization=disabled` 옵션 | JEP 421 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`finalize`는 C++의 소멸자다"
> **사실**: C++ 소멸자는 객체가 범위를 벗어나는 **정확한 순간**에 실행돼요(RAII). 자바의 `finalize`는 GC가 언젠가(또는 영영 안) 부르는 콜백이에요. C++의 RAII에 해당하는 자바의 도구는 `try-with-resources`예요.

> [!bug] 🙅 흔한 오해: "`Cloneable`을 구현하면 `clone()`을 부를 수 있다"
> **사실**: `Cloneable`에는 메서드가 없고, `Object.clone()`은 `protected`예요. `Cloneable`은 `Object.clone()`이 예외를 던지지 않게 해 주는 **표시**일 뿐이라, 클래스가 `public clone()`을 직접 재정의하지 않으면 바깥에서 부를 수 없어요.

### 🏭 20년차 실무 노트

- **`toString`은 운영을 위한 기능이에요.** 장애 대응 때 로그 한 줄로 상황을 재구성할 수 있는지가 `toString`에 달려 있어요. 동시에 개인정보 유출의 가장 흔한 통로이기도 해요. 코드 리뷰에서 `toString`에 들어간 필드를 꼭 확인해요.
- **`clone`을 구현한 레거시 클래스를 상속하지 마세요.** 부모의 `clone`이 자식 필드를 깊게 복사해 줄 리 없어요. 복사가 필요하면 자식에 복사 생성자를 만들어요.
- **JDK 업그레이드 체크리스트에 `--finalization=disabled` 테스트를 넣어요.** 아직 `finalize`에 기대어 자원을 닫는 오래된 라이브러리가 있으면, 미래 버전에서 조용히 자원이 새기 시작해요.

> [!danger] 🔥 실무 사고 — "로그에 고객 카드번호가 3년 치 쌓여 있었어요"
> **증상**: 보안 점검에서 애플리케이션 로그 보관소에 고객 카드번호 전체와 CVC가 평문으로 남아 있는 게 발견됐어요. 결제 코드에는 카드번호를 로그로 찍는 줄이 없었어요.
> **원인**: 결제 요청 DTO에 Lombok `@Data`가 붙어 있어 **모든 필드를 담은 `toString()`** 이 자동 생성됐어요. 그리고 결제 실패 시 `log.warn("결제 실패: {}", request)`가 그 `toString()`을 불렀어요. 3년 전 DTO에 카드 필드가 추가될 때 아무도 `toString`을 의식하지 않았죠.
> **해결**: 민감 필드에 `@ToString.Exclude`를 붙이고, 카드번호는 처음부터 `MaskedCardNumber` 같은 **전용 타입**으로 감싸 그 타입의 `toString`이 항상 `****-****-****-1234`만 내게 했어요. 로그 수집 단계에 카드번호 패턴 탐지·마스킹 필터도 추가하고, 과거 로그는 파기했어요.
> **교훈**: `toString`은 **자동으로, 생각보다 많은 곳에서** 불려요. 자동 생성(`@Data`, `@ToString`, `record`)을 쓰는 클래스에 민감 필드를 넣을 때는 반드시 `toString`을 점검하고, 민감 값은 **타입 수준에서** 가리세요.

### 🎤 면접 포인트

> [!question]- Q. `clone()` 대신 복사 생성자를 권장하는 이유는?
> **답변 뼈대**: `clone()`은 `Cloneable`이라는 메서드 없는 마커 인터페이스와 `Object`의 `protected` 메서드에 의존하는 이상한 구조이고, checked 예외와 캐스팅이 필요합니다. 더 큰 문제는 생성자를 거치지 않고 메모리를 복사해 객체를 만들기 때문에 생성자의 검증이 실행되지 않고, 참조 필드는 얕게 복사되어 원본과 공유된다는 점입니다. 깊은 복사를 하려 해도 `final` 필드에는 다시 대입할 수 없습니다. 복사 생성자나 정적 복사 팩터리는 생성자를 거치고, 복사 깊이를 명시적으로 정하며, `final` 필드와도 잘 맞습니다. 단, 배열의 `clone()`은 간단하고 안전해 널리 쓰입니다.
> **꼬리 질문** → "`finalize()`를 쓰면 안 되는 이유와 대안은?" → 호출 시점·순서·실행 여부가 보장되지 않고, 객체 부활이 가능하며, GC를 지연시켜 메모리 문제를 일으키기 때문입니다. JDK 18부터 제거 예정입니다. 자원 정리는 `AutoCloseable`과 `try-with-resources`로 하고, 안전망이 필요하면 `Cleaner`를 사용합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): `ToStringClone.java` 출력(마스킹된 `toString`, `record` 자동 `toString`, `clone`이 생성자를 건너뛰고 배열 공유, 복사 생성자의 독립성, `CloneNotSupportedException`, 배열 `clone`), `FinalizeVsCleaner.java` 출력(`finalize` 순서 1·3·2와 `Finalizer` 스레드, 부활 1개, `try-with-resources`·`Cleaner` 안전망, `--finalization=disabled`에서 `finalize` 0회)
- `java.lang.Object#toString`·`#clone`·`#finalize`, `java.lang.Cloneable`, `java.lang.ref.Cleaner` Javadoc(JDK 25)
- JLS 25 §10.7 (배열의 `clone`), §12.6 (Finalization of Class Instances), §14.20.3 (try-with-resources), §15.18.1 (문자열 연결)
- JEP 280 (Indify String Concatenation), JEP 395, JEP 421 (Deprecate Finalization for Removal), JSR 334
- Joshua Bloch, *Effective Java* 3판 아이템 8(finalizer와 cleaner를 피하라), 12(toString), 13(clone)
