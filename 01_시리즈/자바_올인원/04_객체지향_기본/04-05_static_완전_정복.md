---
id: "04-05"
title: static 완전 정복
part: "[[04-00_객체지향_기본_지도]]"
level: 2
since: ""
checked_jdk: 25
status: review
prereq: ["[[04-03_필드와_메서드]]", "[[04-04_생성자와_this]]", "[[02-08_자바_프로그램의_일생]]"]
aliases: [static, 정적, static 필드, static 메서드, static 블록, 정적 초기화 블록, 클래스 변수, 클래스 메서드, 클래스 초기화, "<clinit>", ExceptionInInitializerError, "NoClassDefFoundError: Could not initialize class", 유틸리티 클래스, 지연 초기화, 홀더 관용구, StableValue, LazyConstant, 전역 상태]
tags: [java/oop, java/jvm, level/2]
---

# 04-05. static 완전 정복 — 언제 만들어지고 어디에 사나

> [!abstract] 🧭 이 노트의 자리
> **앞에서** `static` 멤버는 "클래스에 하나", 인스턴스 멤버는 "객체마다 하나"라고 나눴어요([[04-03_필드와_메서드|04-03]]). 생성자가 객체를 올바르게 채운다는 것도 봤어요([[04-04_생성자와_this|04-04]]).
> **이 노트**에서는 `static`을 끝까지 파요. `static` 칸은 **언제** 생기고(첫 사용 때 한 번), **어디에** 살고(Class 객체 안), **언제까지** 사는지(클래스가 살아 있는 한), 그리고 그 성질 때문에 생기는 장점과 사고를 봐요.
> **다음**에는 `static` 블록, 인스턴스 블록, 생성자가 상속까지 얽힐 때 정확히 어떤 순서로 실행되는지 봐요: [[04-06_객체_초기화_순서|04-06 객체 초기화 순서]]
>
> **본편** 약 25분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2

## 1. 한 문장으로, 그리고 비유

> **`static` 멤버는 객체가 아니라 클래스에 붙어요. 클래스를 처음 쓰는 순간 딱 한 번 만들어져 Class 객체 안에 살고, 객체를 몇 개 만들든 버리든 상관없이 클래스가 살아 있는 동안 하나로 유지돼요.**

> [!tip] 🏭 자바 공장 비유 — 가게 문 열 때 설치하는 계산대
> 붕어빵 가게(클래스)는 **첫 손님이 올 때**(첫 사용) 문을 열고, 그때 **계산대와 판매 카운터**(`static` 필드)를 딱 한 번 설치해요. 개업 준비(`static` 블록)도 그때 한 번 해요.
> 붕어빵(객체)은 주문마다 새로 굽고, 다 먹으면 치워져요(GC). 하지만 계산대는 붕어빵과 상관없이 **가게가 문을 닫을 때까지** 그대로예요.
> "오늘 판매량 알려 주세요"(`static` 메서드)는 붕어빵 하나 없이도 계산대만 보면 답할 수 있어요. 대신 계산대 직원은 **특정 붕어빵의 소가 뭔지는** 몰라요(`this`가 없음).
>
> **비유가 깨지는 지점**: 진짜 가게는 문을 닫기도 하지만, 일반 애플리케이션의 클래스는 **프로그램이 끝날 때까지** 거의 안 닫혀요(클래스 언로딩은 특별한 경우만, 🔎 더 깊이). 그래서 `static`에 쌓은 것은 사실상 영원히 남아요.

## 2. 왜 필요할까 — 객체와 상관없는 것들

어떤 데이터와 기능은 특정 객체의 것이 아니에요.

- **상수**: 원주율 `Math.PI`는 원 객체마다 다른 값이 아니에요.
- **계산 도구**: `Math.max(3, 7)`을 하려고 `new Math()`를 할 이유가 없어요. 실제로 `Math`의 생성자는 `private`이라 객체를 못 만들어요.
- **객체를 만들어 주는 창구**: `List.of(1, 2, 3)`, `Integer.valueOf("42")`처럼 객체가 생기기 **전에** 불러야 하는 메서드.
- **프로그램의 시작점**: `main`은 아직 아무 객체도 없을 때 불려야 해서 전통적으로 `static`이에요(JDK 25부터는 인스턴스 `main`도 돼요, 04-03).

이런 것을 객체에 두면 쓸 때마다 의미 없는 객체를 만들어야 하고, 객체마다 같은 값을 복사해 메모리를 낭비해요. `static`은 "**클래스 자체가 가진 것**"을 표현하는 방법이에요.

## 3. 🎬 static은 어디에, 언제 생길까

![[04-05_static-vs-instance.svg]]

> [!note] 🎬 장면 해설
> ① 프로그램이 시작돼도 `Counter`를 아직 안 썼다면 설계도도, `static` 칸도 **없어요**. 자바는 클래스를 필요할 때 불러와요.
> ② `Counter`를 **처음 쓰는 순간** 클래스 로더가 설계도를 **메타스페이스**(메서드 영역)에 올리고, 힙에는 그 클래스를 대표하는 **`Counter.class` 객체**(`java.lang.Class`)가 생겨요. `static` 칸 `total`은 **이 Class 객체 안**에 만들어지고, 일단 0이에요(준비 단계).
> ③ **클래스 초기화**: `static int total = 100;`과 `static { … }` 블록이 실행돼요. 프로그램 전체에서 **딱 한 번**이에요.
> ④⑤ `new Counter()`를 할 때마다 인스턴스 칸 `count`를 가진 객체가 생겨요. `total`은 여전히 **하나**예요.
> ⑥ `a.inc()`는 `a`의 `count`만 올리고, 모두가 함께 쓰는 `total`도 올려요.
> ⑦ `static` 메서드 `Counter.report()`는 `this` 없이 불려서 `total`만 볼 수 있어요. 어느 객체의 `count`인지 모르니까요.
> ⑧ 객체들을 버리면 GC 대상이 되지만, `total`은 **Class 객체가 살아 있는 한** 계속 남아요.

정말 Class 객체 안에 있을까요? JDK 내부 API로 `static` 필드가 들어 있는 객체를 물어봤어요(`StaticWhere.java`, ⚙️ HotSpot).

```text
static 필드 total이 들어 있는 객체 = class StaticWhere$Counter
그 객체 == Counter.class ? true
Class 객체 안의 위치 = +120, 지금 그 칸의 값 = 0  ← 칸은 있지만 아직 초기화 전(준비 단계의 0)
Counter.total을 한 번 읽은 뒤 그 칸의 값 = 7
```

`static` 필드의 집은 **힙에 있는 `Counter.class` 객체**이고, 칸이 생긴 뒤에도 **처음 사용하기 전까지는 0**이었다가 사용하는 순간 초기값(7)이 들어갔어요. 애니메이션 ②③ 그대로예요.

> [!note] "static은 메서드 영역에 있다"는 말
> 교과서는 흔히 `static` 변수가 **메서드 영역**(클래스 데이터를 두는 곳)에 있다고 설명해요. "클래스에 속한 데이터"라는 뜻으로는 맞아요. JVM 명세 자체는 메서드 영역에 클래스별 구조(상수 풀, 필드·메서드 정보, 코드)를 둔다고만 하고 `static` 값의 위치는 정하지 않아요. 다만 HotSpot은 JDK 7부터 `static` 필드의 실제 값을 **힙의 Class 객체 안**에 둬요. "클래스에 속한 데이터"라는 뜻은 같고, 실제 집 주소만 다른 거예요(🔎 더 깊이).

## 4. 클래스 초기화는 "처음 쓸 때" 한 번

`static` 블록에 출력문을 넣고, 클래스를 여러 방식으로 건드려 봤어요(`StaticLife.java`).

```java
static class Config {
    static final int MAX = 10;                        // 컴파일 타임 상수
    static int count;
    static {
        System.out.println("★ [Config의 static 블록 실행] count = " + count + " (아직 기본값)");
        count = 100;
    }
    static void hello() { … }
}
```

```text
1) Config.MAX 읽기 → 10
2) new Config[3] (배열만)
3) Config.class 꺼내기 → Config
4) Config.hello() 호출
    ★ [Config의 static 블록 실행] count = 0 (아직 기본값)
    Config.hello(), count = 100
5) 다시 Config.hello() 호출
    Config.hello(), count = 100
6) new Config() → 객체를 만들어도 static 블록은 다시 안 돎
```

`static` 블록은 4번에서 **처음이자 마지막으로** 실행됐어요. 1~3번은 클래스를 "건드린" 것 같지만 초기화를 일으키지 않았어요.

| 초기화를 **일으키는** 것 (JLS §12.4.1, 시작 클래스는 §12.1) | 일으키지 **않는** 것 |
|---|---|
| `new Config()` | **컴파일 타임 상수** 읽기(`Config.MAX`) — 컴파일러가 값 `10`을 미리 박아 넣음 |
| `static` 메서드 호출(`Config.hello()`) | 배열 만들기(`new Config[3]`) — 칸만 만들고 객체는 없음 |
| `static` 필드 읽기·쓰기(상수 제외) | 클래스 리터럴(`Config.class`) |
| 하위 클래스의 초기화(부모 먼저) | 변수 선언(`Config c;`) |
| `Class.forName("…Config")`, `main`이 있는 시작 클래스 | |

> [!example]- 🔮 예측해 보기: 1번에서 왜 static 블록이 안 돌았을까? (클릭해서 정답 확인)
> **정답**: `static final int MAX = 10;`은 **컴파일 타임 상수**라서, 쓰는 쪽 코드에 값 자체가 복사돼요. `javap -c`로 `main`을 보면 `Config`를 읽는 명령이 아예 없고, 문자열까지 미리 합쳐져 있어요.
> ```text
> 3: ldc  #15   // String 1) Config.MAX 읽기 → 10
> ```
> 실행 중에 `Config`를 만지지 않으니 초기화도 안 일어나요. 반대로 `static final long STARTED = System.nanoTime();`처럼 **실행해 봐야 아는 값**은 상수가 아니라서, 읽으면 초기화가 일어나요. 이 "값 복사" 때문에 상수를 바꾸면 쓰는 쪽도 다시 컴파일해야 해요(03-01, 종합문제 03의 3번).

**핵심 정리** — 클래스는 **진짜로 처음 사용할 때**(객체 생성, `static` 메서드 호출, 상수 아닌 `static` 필드 접근) 한 번 초기화돼요. 그 전까지 `static` 칸은 0이고, `static` 블록은 안 돌아요.

## 5. static 블록과 static 메서드

### static 블록 — 한 번만 하는 준비

```java
class CountryCodes {
    static final Map<String, String> NAMES;
    static {                                          // 여러 줄이 필요한 초기화
        Map<String, String> m = new HashMap<>();
        m.put("KR", "대한민국");
        m.put("JP", "일본");
        NAMES = Map.copyOf(m);                        // 바꿀 수 없는 맵으로
    }
}
```

- 클래스 초기화 때 **위에서 아래로**, `static` 필드의 초기값과 **쓴 순서대로 섞여** 실행돼요. 블록이 여러 개여도 순서대로예요.
- 한 줄로 쓸 수 있으면 `static final Map<…> NAMES = Map.of("KR", "대한민국", …);`처럼 필드 초기값이 더 읽기 좋아요. 블록은 예외 처리나 반복이 필요할 때 써요.
- 정확한 실행 순서(인스턴스 블록, 생성자, 상속과 섞일 때)는 [[04-06_객체_초기화_순서|04-06 객체 초기화 순서]]

### static 메서드 — this가 없는 메서드

- `this`가 없어서 인스턴스 멤버를 바로 못 써요(04-03). 객체가 필요하면 **매개변수로** 받아요.
- **재정의가 안 돼요.** 자식 클래스가 같은 `static` 메서드를 만들면 부모 것을 **가릴**(hiding) 뿐, 객체 타입에 따라 골라지지 않아요 → [[04-10_메서드_오버라이딩|04-10 메서드 오버라이딩]]
- **유틸리티 클래스**: `static` 메서드만 모은 클래스는 생성자를 `private`으로 막아 객체를 못 만들게 해요(`Math`, `Collections`, `Arrays`가 그래요).

```java
final class Prices {
    private Prices() {}                               // 객체 생성 금지
    static long withTax(long price) { return price * 110 / 100; }
}
```

> [!warning] ⚠️ 함정: 자바에는 "static 지역 변수"가 없어요
> C에서는 함수 안에 `static int calls = 0;`을 쓰면 호출 사이에 값이 유지돼요. 자바에서 메서드 안에 `static`을 쓰면 컴파일 오류예요(`illegal start of expression`). 호출 사이에 값을 남기고 싶으면 필드로 올려요. 그만큼 "이 값은 누가 공유하나"를 의식하게 만드는 설계예요.

## 6. static의 그림자 — 공유, 수명, 초기화 실패

`static`의 세 가지 성질은 장점이자 사고의 원인이에요.

| 성질 | 좋은 점 | 사고 |
|---|---|---|
| **모두가 공유** | 객체마다 복사하지 않음 | 바뀌는 `static` 필드 = **전역 변수**. 누가 바꿨는지 추적 불가, 스레드끼리 경쟁, 테스트끼리 상태가 샘 |
| **클래스만큼 오래 삶** | 한 번 만들어 계속 씀 | `static` 컬렉션에 계속 넣으면 **절대 안 치워짐** → 메모리 누수 |
| **첫 사용 때 한 번 초기화** | 필요할 때까지 미룸, 스레드 안전 | 초기화가 실패하면 그 클래스는 **영영 못 씀** |

세 번째가 특히 헷갈려요. `static` 초기화에서 예외가 나면 이렇게 돼요(`BrokenInit.java`).

```java
static class Settings {
    static final int PORT = Integer.parseInt(System.getProperty("app.port", "eighty"));   // 숫자가 아님!
}
```

```text
1번째 시도 → java.lang.ExceptionInInitializerError
        원인 → java.lang.NumberFormatException: For input string: "eighty"
2번째 시도 → java.lang.NoClassDefFoundError: Could not initialize class BrokenInit$Settings
        원인 → java.lang.ExceptionInInitializerError: Exception java.lang.NumberFormatException: For input string: "eighty" [in thread "main"]
```

처음에는 진짜 원인(`NumberFormatException`)을 감싼 `ExceptionInInitializerError`가 나요. 그 뒤로는 JVM이 그 클래스를 "**초기화 실패**" 상태로 기억해서, 쓸 때마다 **`NoClassDefFoundError`** 를 던져요. 이름만 보면 "클래스 파일이 없다"는 뜻 같아서 엉뚱한 곳(JAR 누락)을 찾게 돼요. **"Could not initialize class"가 붙어 있으면 클래스 파일은 있고, `static` 초기화가 실패한 것**이에요. 원인은 맨 처음 난 `ExceptionInInitializerError`에 있어요(최근 JDK는 위처럼 원인을 이어 붙여 줘요).

> [!warning] ⚠️ 함정: 초기화는 스레드 안전, 그 뒤의 값 변경은 아니에요
> 여러 스레드가 동시에 클래스를 처음 써도 JVM이 **잠금을 걸어 한 스레드만** 초기화하고, 나머지는 끝날 때까지 기다려요(`OnceOnly.java`: 8개 스레드, `static` 블록은 한 번). 그래서 `static final` 필드에 초기화 때 넣은 값은 모든 스레드에 안전하게 보여요. 하지만 그 뒤에 **바뀌는** `static` 필드(`static int count; count++`)는 아무 보호가 없어요 → [[13-05_경쟁_조건과_임계_영역|13-05 경쟁 조건과 임계 영역]]

**핵심 정리** — `static`에는 바뀌지 않는 것(상수, 순수 계산)을 두세요. 바뀌는 상태를 `static`에 두면 전역 변수, 누수, 동시성 문제가 한꺼번에 따라와요.

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `static` = **클래스에 하나**. 객체 없이 `클래스.이름`으로 사용
> 2. **언제**: 클래스를 **처음 사용할 때** 로딩·링킹(칸 생성, 0) → 초기화(초기값·`static` 블록, **딱 한 번**)
> 3. 초기화를 일으키는 것: `new`, `static` 메서드 호출, 상수 아닌 `static` 필드 접근, 하위 클래스 초기화, `Class.forName`. 안 일으키는 것: **컴파일 타임 상수**, 배열 생성, `X.class`
> 4. **어디에**: 개념상 메서드 영역, HotSpot에선 **힙의 Class 객체 안**(JDK 7+). 설계도(코드·배치)는 메타스페이스
> 5. **언제까지**: 클래스가 언로딩될 때까지 = 보통 **프로그램 끝까지**
> 6. `static` 메서드: `this` 없음, 재정의 불가(숨김만), 유틸리티 클래스는 `private` 생성자
> 7. 초기화 실패 → 처음 `ExceptionInInitializerError`, 이후 `NoClassDefFoundError: Could not initialize class`
> 8. 초기화 자체는 스레드 안전(한 번), 이후 값 변경은 보호 없음. 바뀌는 `static` = 전역 변수
> 9. 자바엔 `static` 지역 변수 없음

## 8. ✅ 스스로 설명해 보기

- [ ] `static` 필드가 언제 0으로 생기고 언제 초기값이 들어가는지 애니메이션 순서로 설명할 수 있다
- [ ] `Config.MAX`를 읽어도 `static` 블록이 안 도는 이유를 말할 수 있다
- [ ] `NoClassDefFoundError: Could not initialize class`를 봤을 때 무엇을 찾아야 하는지 말할 수 있다
- [ ] 바뀌는 `static` 필드가 위험한 이유 세 가지를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 출력 순서는? (클릭해서 정답 확인)
> ```java
> class A {
>     static { System.out.println("A 초기화"); }
>     static int x = 1;
>     static void hi() { System.out.println("hi " + x); }
> }
> public class Main {
>     public static void main(String[] args) {
>         System.out.println("시작");
>         A[] arr = new A[2];
>         A.hi();
>         A.hi();
>     }
> }
> ```
> **정답**:
> ```text
> 시작
> A 초기화
> hi 1
> hi 1
> ```
> **해설**: 배열 생성은 초기화를 일으키지 않아요. 첫 `A.hi()`에서 초기화가 일어나 `static` 블록이 돌고 `x = 1`이 실행된 뒤 `hi`가 실행돼요. 두 번째 호출에서는 초기화가 없어요.

> [!example]- 🧩 퀴즈 2: 이 코드의 문제는? (클릭해서 정답 확인)
> ```java
> class RequestLog {
>     static final List<String> LOGS = new ArrayList<>();
>     static void record(String line) { LOGS.add(line); }
> }
> // 모든 HTTP 요청마다 RequestLog.record(요청 내용) 호출
> ```
> **정답**: 메모리 누수(그리고 동시성 문제)
> **해설**: `LOGS`는 클래스가 살아 있는 동안, 즉 서버가 켜져 있는 내내 살아 있어요. 요청마다 문자열이 쌓이기만 하고 **아무도 안 지우니** 언젠가 `OutOfMemoryError`가 나요. 게다가 `ArrayList`는 여러 스레드가 동시에 `add`하면 깨져요. `final`은 "다른 리스트로 바꿔치기 금지"일 뿐 내용 추가는 막지 않아요. 로그는 로깅 라이브러리에 맡기고, 꼭 모아야 하면 크기 제한이 있는 구조를 써요 → [[16-13_자바_메모리_누수_패턴|16-13 자바 메모리 누수 패턴]]

> [!success] ➡️ 다음 노트
> [[04-06_객체_초기화_순서|04-06 객체 초기화 순서]] — `static` 블록, 인스턴스 블록, 필드 초기값, 생성자, 그리고 부모 클래스까지 얽히면 정확히 어떤 순서로 실행될까요? 애니메이션으로 한 줄씩 따라가요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`<clinit>`, Class 객체 속 static, 초기화 잠금, 언로딩, JIT과 상수) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/04-05/` (`StaticLife.java`, `BrokenInit.java`, `OnceOnly.java`, `StaticWhere.java`, `LazyStable.java`)

> [!todo] 🛠️ 실습 1 — 초기화 시점과 실패
> ```bash
> cd _examples/04-05
> java StaticLife.java
> java BrokenInit.java
> java -Dapp.port=8080 BrokenInit.java      # 이번엔 성공: 8080 두 번
> java OnceOnly.java
> ```

> [!todo] 🛠️ 실습 2 — static 필드의 진짜 집 (⚙️ HotSpot)
> ```bash
> javac --add-exports java.base/jdk.internal.misc=ALL-UNNAMED -d out StaticWhere.java
> java  --add-exports java.base/jdk.internal.misc=ALL-UNNAMED -cp out StaticWhere
> java  -XX:+UseCompactObjectHeaders --add-exports java.base/jdk.internal.misc=ALL-UNNAMED -cp out StaticWhere
> ```
> Compact Object Headers를 켜면 Class 객체의 머리말이 줄어 위치가 +120 → +112로 당겨져요. `static` 칸이 정말 **보통 객체의 필드처럼** Class 객체 안에 놓여 있다는 증거예요.

> [!todo] 🛠️ 실습 3 — `<clinit>` 들여다보기
> ```bash
> javac -d out StaticLife.java && javap -c -p -cp out 'StaticLife$Config'
> ```
> `static {};`라는 메서드 하나에 `STARTED = System.nanoTime()`과 `static` 블록 내용이 **쓴 순서대로** 들어 있어요. 상수 `MAX`는 여기 없어요(아래 설명).

### 🔬 내부 동작

#### 클래스의 일생: 로딩 → 링킹 → 초기화

```text
로딩     : .class 바이트를 읽어 설계도(Klass)를 메타스페이스에, Class 객체를 힙에
링킹     : 검증(바이트코드가 안전한가) → 준비(static 칸을 만들고 0으로) → 해석(이름을 실제 위치로, 보통 필요할 때)
초기화   : <clinit> 실행 = static 초기값 + static 블록 (쓴 순서대로)
```

컴파일러는 `static` 필드 초기값과 `static` 블록을 모아 **`<clinit>`** 이라는 특별한 메서드 하나로 만들어요(`javap`에는 `static {};`로 보여요). 컴파일 타임 상수(`static final int MAX = 10`)는 `<clinit>`에 코드가 없고, 클래스 파일의 **`ConstantValue` 속성**으로 들어가 초기화 절차 초반에 JVM이 채워요. 자세한 절차는 → [[15-08_클래스_로딩_과정|15-08 클래스 로딩 과정]]

#### static 필드가 Class 객체 안에 사는 이유 (⚙️ HotSpot)

JDK 6까지 HotSpot은 `static` 필드를 클래스 메타데이터와 함께 **PermGen**(힙의 특별 구역)에 뒀어요. JDK 7에서 PermGen을 없애는 준비로 `static` 필드를 **`java.lang.Class` 객체 안**으로 옮겼고(JDK-7017732), JDK 8에서 PermGen이 메타스페이스로 바뀌었어요(JEP 122). 덕분에 `static` 필드에 담긴 객체 참조는 GC가 평범한 객체 필드처럼 다뤄요. `Class` 객체 자체는 클래스 로더가 붙잡고 있어서 쉽게 치워지지 않고요.

#### 초기화 잠금과 "홀더" 관용구

JVMS §5.5는 클래스마다 **초기화 잠금**을 두고, 한 스레드만 `<clinit>`을 실행하게 해요. 다른 스레드는 기다렸다가 결과(성공 또는 실패)를 함께 받아요. 이걸 이용한 게 지연 초기화 싱글톤의 정석인 **홀더 관용구**예요.

```java
class Registry {
    private Registry() { /* 비싼 준비 */ }
    private static class Holder { static final Registry INSTANCE = new Registry(); }
    static Registry get() { return Holder.INSTANCE; }   // 처음 get() 할 때 Holder가 초기화됨
}
```

`Registry`가 로딩돼도 `Holder`는 `get()`을 처음 부를 때 초기화돼요. 잠금은 JVM이 해 주고, 초기화가 끝난 뒤에는 잠금 비용도 없어요 → [[25-03_생성_패턴|25-03 생성 패턴]]

> [!warning] ⚠️ 클래스 초기화 교착 상태
> 스레드 1이 `A`를 초기화하며 `B`를 쓰고, 동시에 스레드 2가 `B`를 초기화하며 `A`를 쓰면, 서로의 초기화 잠금을 기다리다 **영원히 멈춰요.** CPU는 놀고 있는데 요청이 멈춰 있어서, 스레드 덤프에서 두 스레드가 서로의 클래스 초기화를 기다리는 모양을 찾아야 원인이 보여요. `static` 초기화에서는 **다른 클래스를 되도록 건드리지 않는 게** 안전해요. 특히 부모 클래스의 `static` 초기화에서 자식 클래스를 참조하는 코드는 피하세요.

#### static은 언제 사라지나 — 클래스 언로딩

클래스는 그 클래스를 불러온 **클래스 로더가 통째로 닿을 수 없게 될 때만** 언로딩돼요. JDK 자체 클래스와 애플리케이션 클래스 로더의 클래스는 사실상 프로그램 끝까지 살아요. 톰캣처럼 애플리케이션을 다시 배포하는 서버는 앱마다 클래스 로더를 따로 써서 재배포 때 옛 클래스를 버리는데, 옛 클래스의 객체를 어딘가(예: JDK 쪽 `static` 필드, 살아 있는 스레드)가 붙잡고 있으면 클래스 로더 전체가 안 치워져 **메타스페이스가 새는** 사고가 나요 → [[15-10_커스텀_클래스_로더와_클래스_언로딩|15-10 커스텀 클래스 로더와 클래스 언로딩]]

#### JIT에게 `static final`은 진짜 상수

C2 JIT은 초기화가 끝난 클래스의 `static final` 필드 값을 **상수로 믿고** 코드에 박아 넣어요(상수 접기). 예를 들어 `static final boolean DEBUG = Boolean.getBoolean("debug");`는 컴파일 타임 상수가 아니지만, JIT 이후에는 `if (DEBUG)` 분기가 통째로 사라져요. 반면 `final`이 아닌 `static` 필드는 언제 바뀔지 모르니 상수로 박아 넣을 수 없어요(반복문 밖으로 읽기를 옮기는 정도의 최적화만 해요). "한 번 정하면 안 바뀌는 값"은 `static final`로 두는 게 의미도, 성능도 좋아요.

#### 처음 쓸 때 한 번 계산하는 상수 — StableValue → LazyConstant

`static final`은 클래스 초기화 때 **반드시** 값을 정해야 해요. 비싼 객체라면 "실제로 쓸 때까지 미루면서도 JIT이 상수로 믿어 주는" 칸이 있으면 좋겠죠. JDK 25에 그걸 위한 API가 Preview로 들어왔어요(`LazyStable.java`).

```java
static final Supplier<Report> REPORT = StableValue.supplier(Report::new);   // 아직 안 만듦
REPORT.get();   // 처음 부를 때 한 번 만들고, 이후엔 같은 객체 (스레드 안전)
```

```text
1) 프로그램 시작 — Report는 아직 없음
    (비싼 Report 생성!)
2) 첫 사용: true
3) 두 번째 사용: true (같은 객체, 다시 안 만듦)
```

JDK 26에서 이름이 **`LazyConstant`** 로 바뀌었고 JDK 27에서 3차 Preview예요. 정식이 되기 전까지는 API가 바뀔 수 있으니, 실무에서는 홀더 관용구를 써요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | `static` 필드·메서드·블록, 클래스 초기화 규칙 | JLS 1판 |
| 5 | `static import` | → [[04-07_패키지와_import\|04-07 패키지와 import]] |
| 7 | (⚙️ HotSpot) `static` 필드를 PermGen에서 **Class 객체 안**으로 이동 | JDK-7017732 |
| 8 | PermGen 제거, 클래스 메타데이터는 메타스페이스로 | JEP 122 |
| 16 | 내부 클래스(inner class)도 `static` 멤버 선언 가능 | JEP 395 |
| 24 | AOT 클래스 로딩·링킹: 미리 로딩·링킹한 클래스를 캐시에서 꺼내 시작 시간 단축(초기화는 여전히 첫 사용 때) | JEP 483 |
| 25 | 인스턴스 `main` 정식 → `static`을 몰라도 시작 가능. `StableValue` Preview | JEP 512, JEP 502 |
| 26 | `LazyConstant`로 이름 변경, 2차 Preview | JEP 526 |
| 27 | `LazyConstant` 3차 Preview | JEP 531 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "static 변수는 프로그램이 시작할 때 전부 만들어진다"
> **사실**: 클래스를 **처음 쓸 때** 만들어지고 초기화돼요. 한 번도 안 쓰는 클래스의 `static` 블록은 영영 안 돌아요. 그래서 "프로그램 시작 시 무언가를 등록하려고" `static` 블록에 넣었는데, 그 클래스를 아무도 안 써서 등록이 안 되는 버그가 생겨요. (예전 JDBC 드라이버가 `Class.forName("com.mysql…Driver")`를 요구했던 이유가 이거예요. 지금은 `ServiceLoader`가 자동으로 찾아 줘요.)

> [!bug] 🙅 흔한 오해: "static 메서드는 오버라이딩된다"
> **사실**: 자식이 같은 이름의 `static` 메서드를 만들면 **숨김**이에요. `Parent p = new Child(); p.staticMethod();`는 **변수 타입(`Parent`)** 의 메서드를 불러요. 객체 타입으로 고르는 동적 바인딩은 인스턴스 메서드에만 있어요 → [[04-10_메서드_오버라이딩|04-10 메서드 오버라이딩]]

> [!bug] 🙅 흔한 오해: "`static final List`면 안전한 상수다"
> **사실**: `final`은 **변수가 다른 리스트를 가리키지 못하게** 할 뿐, 리스트 내용은 바꿀 수 있어요(퀴즈 2). 진짜 상수 컬렉션은 `List.of(...)`, `Map.copyOf(...)`처럼 **불변 컬렉션**으로 만들어요 → [[04-20_불변_객체|04-20 불변 객체]]

### 🏭 20년차 실무 노트

- **`static`의 정당한 용도는 셋**: 불변 상수(`static final` + 불변 타입), 상태 없는 순수 함수(유틸리티), 객체를 만들어 주는 팩터리 메서드. 그 밖의 `static`, 특히 바뀌는 `static` 필드는 코드 리뷰에서 이유를 물어요.
- **테스트하기 어려운 코드의 1순위가 `static`이에요.** `static` 메서드 안에서 `LocalDateTime.now()`나 DB를 직접 부르면 테스트에서 바꿔 끼울 방법이 없어요. 바뀔 수 있는 협력자는 **객체로 만들어 생성자로 받는** 쪽이 테스트도, 교체도 쉬워요(스프링이 하는 일이 이거예요).
- **로거는 예외적으로 `private static final`** 이 관례예요(`private static final Logger log = …`). 클래스마다 하나면 충분하고, 상태가 바뀌지 않기 때문이에요.

> [!danger] 🔥 실무 사고 — "JAR는 분명히 있는데 NoClassDefFoundError가 나요"
> **증상**: 새 환경(스테이징)에 배포한 뒤 결제 API가 전부 `NoClassDefFoundError: Could not initialize class com.shop.pay.PgClient`로 실패했어요. 팀은 "클래스가 없다"는 이름만 보고 몇 시간 동안 JAR 구성, 클래스패스, 빌드 설정을 뒤졌어요.
> **원인**: `PgClient`의 `static` 필드가 환경 변수에서 PG 키를 읽어 `Base64`로 디코딩했는데, 스테이징에 그 환경 변수가 없어 `static` 초기화에서 `NullPointerException`이 났어요. **첫 실패**는 서버 기동 직후 백그라운드 워밍업 스레드에서 `ExceptionInInitializerError`로 났고, 그 스레드의 예외 로그가 묻혀 아무도 못 봤어요. 그 뒤의 모든 요청은 `NoClassDefFoundError`만 받았어요.
> **해결**: 환경 변수를 넣고, `static` 초기화에서 외부 설정을 읽던 코드를 **설정 객체를 생성자로 받는** 구조로 바꿨어요. 설정이 없으면 **애플리케이션 기동 단계에서** 명확한 메시지로 실패하게 했어요.
> **교훈**: `Could not initialize class`는 "**파일은 있고, `static` 초기화가 실패했다**"는 뜻이에요. 로그에서 **맨 처음** 난 `ExceptionInInitializerError`를 찾으세요. 그리고 실패할 수 있는 일(설정 읽기, 네트워크, 파일)은 `static` 초기화에 두지 마세요. 한 번 실패하면 재시작 전까지 복구가 안 돼요.

### 🎤 면접 포인트

> [!question]- Q. static 변수는 언제, 어디에 생성되나요?
> **답변 뼈대**: 클래스가 처음 능동적으로 사용될 때(인스턴스 생성, static 메서드 호출, 상수가 아닌 static 필드 접근 등) 클래스 로딩과 링킹이 일어나고, 링킹의 준비 단계에서 static 변수가 기본값으로 만들어진 뒤, 초기화 단계에서 `<clinit>`이 실행되어 초기값과 static 블록이 적용됩니다. 흔히 메서드 영역에 있다고 설명하고 JVM 명세는 정확한 위치를 정하지 않는데, HotSpot은 JDK 7부터 static 필드를 힙에 있는 해당 클래스의 `java.lang.Class` 객체 안에 저장합니다. 클래스가 언로딩될 때까지 살아 있어서, 일반 애플리케이션에서는 사실상 프로그램 종료까지 유지됩니다.
> **꼬리 질문** → "홀더 관용구 싱글톤이 스레드 안전한 이유는?" → JVM이 클래스 초기화를 클래스별 잠금으로 한 번만 수행하도록 보장하고, 초기화 완료가 다른 스레드에 안전하게 공개되기 때문입니다. 또 Holder 클래스는 `get()`이 처음 호출될 때 초기화되므로 지연 초기화도 됩니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): `StaticLife.java` 출력, `javap`의 `static {};`(`<clinit>`) 내용과 `ldc "1) Config.MAX 읽기 → 10"`(상수 접기), `BrokenInit.java`의 `ExceptionInInitializerError` → `NoClassDefFoundError: Could not initialize class` + `[in thread "main"]` 원인, `OnceOnly.java`(8스레드, 블록 1회), `StaticWhere.java`(`staticFieldBase == Counter.class`, +120 / COH +112, 초기화 전 0 → 후 7), `LazyStable.java`(`--enable-preview`), 메서드 안 `static` 선언 시 `illegal start of expression`
- JLS 25 §8.3.1.1 (static Fields), §8.4.3.2 (static Methods), §8.7 (Static Initializers), §12.4 (Initialization of Classes and Interfaces), §12.4.1 (When Initialization Occurs), §12.4.2 (Detailed Initialization Procedure), §4.12.4 (상수 변수), §13.1·§15.29 (상수의 인라인과 상수 식), §12.1 (시작 클래스)
- JVMS 25 §2.9.2 (Class Initialization Methods), §4.7.2 (ConstantValue), §5.4.2 (Preparation), §5.5 (Initialization)
- JDK-7017732 (Move static fields into Class to prepare for perm gen removal), JEP 122, JEP 395, JEP 483, JEP 502 (Stable Values, Preview), JEP 512, JEP 526 (Lazy Constants, Second Preview), JEP 531 (Lazy Constants, Third Preview)
