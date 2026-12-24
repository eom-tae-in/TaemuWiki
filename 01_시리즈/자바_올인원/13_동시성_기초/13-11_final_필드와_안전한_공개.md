---
id: "13-11"
title: final 필드와 안전한 공개
part: "[[13-00_동시성_기초_지도]]"
level: 4
since: "5"
checked_jdk: 25
status: review
prereq: ["[[13-10_volatile_완전_정복]]", "[[13-09_자바_메모리_모델(JMM)]]", "[[04-06_객체_초기화_순서]]"]
aliases: [final 필드, final field semantics, final 필드 의미, 안전한 공개, safe publication, 안전하지 않은 공개, unsafe publication, this 탈출, this escape, this-escape, 생성자 탈출, 불변 객체, immutable object, 사실상 불변, effectively immutable, 동결, freeze, 정적 팩터리, Xlint this-escape, JEP 513, Flexible Constructor Bodies, 유연한 생성자 본문, JEP 500, final 리플렉션]
tags: [java/concurrency, level/4, deep]
---

# 13-11. final 필드와 안전한 공개 — 생성자가 끝나기 전에 내보내지 마세요

> [!abstract] 🧭 이 노트의 자리
> **앞에서** DCL에서는 `volatile`이 없으면 덜 만들어진 객체가 보일 수 있다고 했어요. 그리고 🔮에서 `final` 필드에는 특별한 보장이 있다고 예고했어요(13-10).
> **이 노트**는 그 보장을 정확히 봐요. `final` 필드는 생성자가 끝나는 순간 "얼어붙고", 그 뒤에 참조를 얻은 스레드는 경쟁이 있어도 언 값을 봐요. 단, **생성자 안에서 `this`가 밖으로 새면** 이 보장이 사라져요. 생성자 첫 줄에서 `this`를 내보내자 다른 스레드가 `final int x`를 0으로 봤다가 200 ms 뒤 42로 봤어요. 생성자에서 리스너를 등록하자 100 ms 동안 `NullPointerException`이 50번 났어요. 마지막으로 객체를 안전하게 공개하는 네 가지 방법과 불변 객체 만드는 법을 정리해요.
> **다음**은 락을 잘못 쓰면 생기는 멈춤이에요: [[13-12_데드락·라이브락·기아|13-12 데드락·라이브락·기아]]
>
> **본편** 약 30분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🔥 Lv4 · 🔬 로우레벨

## 1. 한 문장으로, 그리고 비유

> **생성자가 정상적으로 끝난 뒤에 공개된 객체라면, 다른 스레드는 공개 방법에 데이터 경쟁이 있더라도 그 객체의 `final` 필드(와 그 필드로 닿는 객체의 생성 당시 상태)를 올바른 값으로 봐요. 하지만 생성자 안에서 `this`를 밖으로 내보내면 이 보장이 없어지고, `final`이 아닌 필드는 처음부터 이런 보장이 없어서 따로 안전하게 공개해야 해요.**

> [!tip] 🏭 자바 공장 비유 — 출고 봉인
> 공장에서 상자(객체)를 만들 때, `final` 칸은 **출고 직전에 봉인**돼요(생성자 끝의 동결). 봉인된 상자를 받은 사람은 어떤 경로로 받았든 봉인된 칸의 내용을 정확히 봐요. 그래서 불변 객체는 아무렇게나 건네도 안전해요.
>
> 문제는 **포장이 끝나기 전에 상자를 내보내는** 경우예요. 포장 직원이 상자를 반쯤 채운 채 게시판에 "이 상자 쓰세요"라고 붙이거나(`static` 필드에 `this`), 배송 기사에게 미리 주소를 알려 주면(리스너 등록, 스레드 시작), 받는 쪽은 빈 칸을 보게 돼요. 봉인은 출고 때 하는 것이라, 출고 전에 나간 상자는 봉인의 보호를 받지 못해요.
>
> **비유가 깨지는 지점**: 진짜 봉인은 상자 전체를 덮지만, `final`은 **그 칸 하나와, 그 칸이 가리키는 물건의 출고 당시 모습**만 봉인해요. `final List` 칸에 든 목록에 출고 뒤에 항목을 추가하면 그 추가분은 봉인 밖이에요.

## 2. 공개 — 객체를 다른 스레드가 볼 수 있게 하기

객체의 참조를 다른 스레드가 얻을 수 있는 곳에 두는 걸 **공개**(publication)라고 해요. 공유 필드에 대입하기, 컬렉션에 넣기, 메서드가 돌려주기, 다른 스레드에 넘기기가 모두 공개예요.

```java
public static Holder holder;                 // 평범한 공유 필드
void init() { holder = new Holder(42); }      // ← 안전하지 않은 공개
```

`holder`를 락 없이 읽는 스레드와 `init()` 사이에는 happens-before가 없어요(13-09). 그러면 읽는 스레드는 ① 아직 `null`을 보거나, ② 참조는 봤지만 `Holder`의 필드는 기본값(0)을 볼 수 있어요. 13-10에서 이렇게 공개한 객체를 500만 번씩 확인했을 때 이 x86 기계에서는 덜 만들어진 객체가 0번이었지만, JMM은 허용하고 쓰기 순서를 바꾸는 프로세서에서는 나올 수 있어요.

이 문제를 피하는 길은 두 가지예요. **공개를 안전하게** 하거나(4절), 공개 방법과 상관없이 안전한 **불변 객체**로 만들거나(3절, 5절)요.

**핵심 정리** — 공개는 참조를 다른 스레드가 얻을 수 있게 하는 것. happens-before 없이 공개하면 다른 스레드는 `null`이나 기본값이 든 객체를 볼 수 있다. 해결은 안전한 공개 또는 불변 객체.

## 3. `final` 필드의 특별한 보장

JLS §17.5는 `final` 필드에 별도 규칙을 둬요. 자바 명세의 예를 줄이면 이래요.

```java
class FinalFieldExample {
    final int x;
    int y;
    static FinalFieldExample f;

    FinalFieldExample() { x = 3; y = 4; }

    static void writer() { f = new FinalFieldExample(); }      // 평범한 필드로 공개 (데이터 경쟁)
    static void reader() {
        if (f != null) {
            int i = f.x;   // 반드시 3
            int j = f.y;   // 0일 수도 있음
        }
    }
}
```

`f`를 평범한 필드로 공개해서 데이터 경쟁이 있는데도, `f`가 `null`이 아니면 `f.x`는 반드시 3이에요. `final`이 아닌 `y`는 0일 수 있어요.

원리는 **동결**(freeze)이에요. 생성자가 끝나는 순간 그 객체의 `final` 필드가 얼어붙고, 다른 스레드가 이 객체의 참조를 **동결 뒤에** 얻었다면 언 값을 봐요. 보장은 `final` 필드가 가리키는 객체까지 이어져요. `final int[] arr`에 생성자에서 채운 값, `final Map map`에 생성자에서 넣은 항목도 함께 보여요. 생성자 뒤에 바꾼 내용은 보장 밖이고요.

이 보장 덕분에 `String`, `Integer`, `LocalDate` 같은 불변 객체는 어떻게 넘겨도 안전해요. 자바 5 이전에는 이 보장이 없어서, 다른 스레드가 `String`의 내용을 `"/usr/tmp"`로 봤다가 `"/tmp"`로 보는 일도 이론상 가능했어요(당시 `String`은 문자 배열과 시작 위치·길이를 `final`이 아닌 방식으로 다뤘어요).

이 보장에는 조건이 하나 있어요. **생성자가 끝나기 전에 `this`가 다른 스레드에게 보이지 않아야** 해요. 생성 중에 새어 나간 참조로 읽으면 동결 전이라 보장이 없어요.

**핵심 정리** — `final` 필드는 생성자 끝에 동결되고, 동결 뒤에 참조를 얻은 스레드는 공개에 경쟁이 있어도 언 값(과 그 필드로 닿는 객체의 생성 당시 상태)을 본다. `final`이 아닌 필드는 보장 없음. 조건은 생성 중 `this`가 새지 않을 것.

## 4. `this` 탈출 — 생성자 안에서 새는 세 가지 길

#### 길 1: 공유 필드에 `this` 대입

```java
static volatile Leaky LEAK;
final class Leaky {
    final int x; final String name;
    Leaky() throws InterruptedException {
        LEAK = this;              // ← 생성이 끝나기 전에 공개
        Thread.sleep(100);        // (생성자가 하는 다른 일)
        x = 42; name = "완성";
    }
}
```

다른 스레드가 `LEAK`이 `null`이 아니게 되자마자 읽었어요(실습 ①).

```
다른 스레드가 본 값: x = 0, name = null
200 ms 뒤 같은 객체:  x = 42, name = 완성   ← final 필드가 '바뀌어' 보임
```

`final` 필드가 다른 값 두 개로 보였어요. 게다가 `LEAK`은 `volatile`이었어요. `volatile`도 "쓰기 **앞**의 쓰기"만 넘기니, 그 **뒤**에 한 대입은 보장하지 못해요.

#### 길 2: 리스너·내부 클래스·람다·메서드 참조 등록

가장 흔하고 눈에 잘 안 띄는 길이에요. 람다, 메서드 참조, 익명·내부 클래스는 바깥 객체의 `this`를 붙잡고 있어요.

```java
final class Counter {
    private final Map<String, Integer> counts;
    Counter(EventSource src) throws InterruptedException {
        src.register(this::onEvent);          // ← this가 이벤트 스레드에 넘어감
        Thread.sleep(50);                     // (설정 읽기 등)
        counts = new ConcurrentHashMap<>();
    }
    void onEvent(String e) { counts.merge(e, 1, Integer::sum); }
}
```

다른 스레드가 1 ms마다 이벤트를 보내는 중에 만들어 봤어요(실습 ②, 100 ms 동안).

```
생성자에서 register(this::onEvent)  예외 50번
   첫 예외 NullPointerException: Cannot invoke "java.util.Map.merge(...)" because "this.counts" is null
정적 팩터리에서 다 만든 뒤 등록       예외 0번
```

등록과 필드 대입 사이 50 ms 동안 들어온 이벤트가 모두 `null`인 `counts`를 만났어요. 고치는 법은 **생성자는 객체만 만들고, 등록은 다 만든 뒤에** 하는 거예요.

```java
private Counter() { counts = new ConcurrentHashMap<>(); }
static Counter create(EventSource src) {         // 정적 팩터리
    Counter c = new Counter();                   // 생성 완료 (동결)
    src.register(c::onEvent);                    // 그 뒤에 공개
    return c;
}
```

#### 길 3: 생성자 안에서 스레드 시작

```java
Worker() {
    Thread t = new Thread(this::loop);
    t.start();                 // ← 이 시점까지의 쓰기만 새 스레드에 보장 (start() happens-before)
    /* 다른 준비 작업 */
    name = "worker-1";
    buffer = new int[16];
}
```

`start()` 뒤의 대입은 새 스레드에게 보장되지 않아요(실습 ③).

```
준비 작업 없음:  null/null 1번, 정상 2번      ← 타이밍에 따라 달라짐
5 ms 준비 작업:  null/null 3번 모두
```

준비 작업이 없을 땐 새 스레드가 뜨는 데 걸리는 시간(13-02, 약 100 μs) 덕에 대개 운 좋게 대입이 먼저 끝났어요. 가장 위험한 형태예요. 테스트에서는 대부분 통과하니까요. 스레드는 생성자에서 **만들기만** 하고, 시작은 별도의 `start()` 메서드나 정적 팩터리에서 하세요.

#### 덤: 생성자에서 재정의 가능한 메서드 호출

스레드가 없어도 생기는 `this` 탈출이에요. 상위 클래스 생성자가 재정의 가능한 메서드를 부르면, 하위 클래스의 필드가 아직 대입되지 않은 상태로 하위 클래스의 메서드가 실행돼요(퀴즈 2). JDK 21부터 `javac -Xlint:this-escape`가 이런 곳을 찾아 줘요.

```
shop/Order.java:7: warning: [this-escape] possible 'this' escape before subclass is fully initialized
        validate();                 // 하위 클래스가 재정의할 수 있는 메서드 호출
                ^
```

이 경고는 다른 패키지의 하위 클래스가 생길 수 있는 `public` 클래스의 생성자에서, 재정의 가능한 메서드 호출이나 `this`를 넘기는 곳을 생성자마다 처음 한 곳씩 알려 줘요. `validate()` 줄을 지우자 다음 줄의 `OrderRegistry.add(this)`를 알려 줬어요.

**핵심 정리** — `this`는 공유 필드 대입, 리스너·람다·내부 클래스 등록, 생성자 안의 `start()`, 재정의 가능한 메서드 호출로 샌다. 새면 `final` 필드도 0·`null`로 보인다(실측 `x = 0` → `42`, NPE 50번, 스레드 시작 시 `null` 3/3). 해결: 생성자는 만들기만, 등록·시작은 정적 팩터리나 별도 메서드에서. `javac -Xlint:this-escape`(JDK 21+)가 도와준다.

## 5. 안전하게 공개하는 네 가지 방법과 불변 객체

#### 네 가지 방법

올바르게 만들어진(생성 중 `this`가 새지 않은) 객체는 다음 중 하나로 공개하면 참조와 그 시점의 상태가 함께 보여요(『Java Concurrency in Practice』 3.5.3).

| 방법 | 예 | happens-before의 근거 |
|---|---|---|
| ① 정적 초기화 | `static final Config C = new Config();` | 클래스 초기화(JVM의 초기화 락) |
| ② `volatile` 필드나 `AtomicReference` | `volatile Config current;` | `volatile` 쓰기 → 읽기 |
| ③ 올바르게 만들어진 객체의 `final` 필드 | `final Config config;`(다른 객체 안) | `final` 필드 동결 |
| ④ 락으로 보호되는 필드 | `synchronized`, `ConcurrentHashMap`, `BlockingQueue`에 넣기 | 해제 → 획득, 동시성 컬렉션의 문서화된 보장 |

`ConcurrentHashMap`에 넣거나 `BlockingQueue`로 넘기는 게 ④예요. 13-09에서 본 `java.util.concurrent`의 "넣기 전의 동작 → 꺼낸 뒤의 동작" 보장 덕분이에요. 실무에서 가장 자주 쓰는 안전한 공개 방법이 사실 이거예요.

#### 객체의 세 종류

| 종류 | 뜻 | 공개 조건 |
|---|---|---|
| **불변** | 생성 후 상태가 바뀌지 않고, 모든 필드가 `final`이고, 올바르게 만들어짐 | **아무렇게나** 공개해도 안전 |
| **사실상 불변** | 기술적으로는 바꿀 수 있지만 공개 뒤엔 아무도 바꾸지 않음 | 안전하게 공개만 하면 됨 |
| **가변** | 공개 뒤에도 바뀜 | 안전하게 공개 + 이후 접근도 락 등으로 보호 |

#### 불변 객체 만들기

```java
public record Order(String id, List<String> items) {
    public Order {
        items = List.copyOf(items);       // 방어적 복사 + 변경 불가 목록
    }
}
```

1. 모든 필드를 `private final`로(레코드는 자동)
2. 생성 중 `this`를 내보내지 않기
3. 가변 객체를 받으면 **복사해서** 저장하고(`List.copyOf`, `array.clone()`), 돌려줄 때도 바꿀 수 없게(`List.copyOf`는 이미 변경 불가)
4. 상태를 바꾸는 메서드 대신 새 객체를 돌려주기(`withX(...)`)

`final List<String> items`라도 받은 `ArrayList`를 그대로 저장하면, 바깥에서 그 목록을 계속 바꿀 수 있고 그 변경은 동결 보장 밖이에요. `final`은 **칸**을 고정할 뿐 칸 안의 객체를 얼리지 않아요.

**핵심 정리** — 안전한 공개 네 가지: 정적 초기화, `volatile`·`AtomicReference`, 다른 객체의 `final` 필드, 락·동시성 컬렉션. 불변 객체는 아무렇게나 공개해도 안전하고, 사실상 불변은 안전한 공개만, 가변 객체는 공개 뒤에도 동기화가 필요하다. 불변 객체는 `private final` + `this` 안 새기 + 방어적 복사로.

## 6. `final`을 리플렉션으로 바꾸면

`setAccessible(true)`를 쓰면 `final` 필드도 바꿀 수 있을까요(실습 ④)?

```
일반 클래스의 final 인스턴스 필드 → 성공, x() = 99
레코드의 필드 → IllegalAccessException: Can not set final int field FinalDemo$RPoint.x to (int)99
static final 필드 → IllegalAccessException: Can not set static final java.lang.Integer field ...
```

JDK 25에서는 일반 클래스의 `final` 인스턴스 필드는 아직 바뀌어요. 직렬화 라이브러리나 의존성 주입 도구가 오랫동안 이 기능에 기대 왔기 때문이에요. 하지만 레코드, 숨은 클래스, `static final`은 이미 막혀 있어요. JIT이 이 필드들을 **상수로 믿고** 최적화하기 때문이에요(🔬). JDK 26의 JEP 500은 일반 클래스의 `final` 필드를 리플렉션으로 바꾸면 경고를 내기 시작했고, 앞으로 기본값을 "거부"로 바꿀 계획이에요. `final`이 정말 `final`이 되는 방향이에요.

**핵심 정리** — JDK 25에서 리플렉션으로 바꿀 수 있는 `final`은 일반 클래스의 인스턴스 필드뿐(레코드·`static final`은 `IllegalAccessException`). JDK 26(JEP 500)부터 경고, 이후 거부 예정. `final` 필드를 리플렉션으로 바꾸는 코드에 기대지 말 것.

> [!example]- 🔮 예측해 보기: `final` 필드가 있는 객체는 만들 때 장벽이 들어간다는데, x86에서 `final` 필드 하나짜리 객체를 1억 개 만들면 평범한 필드보다 느릴까? (클릭해서 정답 확인)
> **정답**: 차이가 없었어요. 새 JVM에서 두 번씩 재니 `int v`가 6.25·4.51 ns, `final int v`가 4.87·4.62 ns로 잡음 범위 안이었어요(실습 ⑤).
> **해설**: C2는 `final` 필드를 쓴 생성자 끝에 StoreStore 장벽을 넣는데, x86은 쓰기끼리 순서를 바꾸지 않아 이 장벽이 **빈 명령**이에요. ARM에서는 `dmb ishst` 명령이 들어가지만 그마저 저장 버퍼를 비우는 `volatile` 쓰기보다 훨씬 가벼워요. 성능 걱정 없이 `final`을 쓰세요. (처음엔 한 JVM 안에서 두 종류를 번갈아 쟀는데 `final`이 2배 빠르게 나왔어요. GC와 힙 상태가 섞인 측정 오류였고, JVM을 나누자 사라졌어요.)

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `final` 필드는 생성자 끝에 동결 → 그 뒤 참조를 얻은 스레드는 경쟁이 있어도 언 값을 봄
> 2. 보장은 `final` 필드로 닿는 객체의 생성 당시 상태까지 — 생성 뒤의 변경은 밖
> 3. 조건: 생성 중 `this`가 새지 않을 것 (공유 필드, 리스너·람다, 생성자 안 `start()`, 재정의 메서드)
> 4. 실측: 새면 `final int x`가 0 → 42로 바뀌어 보임, 리스너 NPE 50번
> 5. 해결: 생성자는 만들기만, 등록·시작은 정적 팩터리에서 / `javac -Xlint:this-escape`
> 6. 안전한 공개 네 가지: 정적 초기화 · `volatile`·`AtomicReference` · `final` 필드 · 락·동시성 컬렉션
> 7. 불변 객체는 아무렇게나 공개해도 안전 — `private final` + 방어적 복사

## 8. ✅ 스스로 설명해 보기

- [ ] 안전하지 않은 공개에서 다른 스레드가 볼 수 있는 두 가지 이상한 상태를 말할 수 있다
- [ ] `final` 필드의 동결 보장이 무엇이고 어떤 조건에서 깨지는지 설명할 수 있다
- [ ] 생성자에서 `this`가 새는 길을 세 가지 이상 말하고 각각 고치는 법을 말할 수 있다
- [ ] 안전한 공개의 네 가지 방법을 말할 수 있다
- [ ] 불변, 사실상 불변, 가변 객체의 공개 조건을 구분할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. `final` 필드는 어떤 경우에도 다른 스레드에게 기본값(0, `null`)으로 보이지 않는다
> B. 불변 객체는 평범한 필드로 공개해도 다른 스레드가 올바른 상태를 본다
> C. `final List<String> list`에 생성자 밖에서 추가한 항목도 동결 보장에 포함된다
> D. 생성자에서 `this::onEvent`를 다른 객체에 등록하면 `this`가 생성 중에 샐 수 있다
> E. `ConcurrentHashMap`에 넣은 객체를 꺼낸 스레드는, 넣기 전에 그 객체에 한 쓰기를 본다
> **정답**: B, D, E
> **해설**: 생성 중 `this`가 새면 `final` 필드도 0으로 보였어요(A, 실습 ①). 불변 객체는 `final` 동결 덕에 공개 방법과 상관없이 안전해요(B). 동결은 생성자 끝 시점의 상태만 보장해요(C). 메서드 참조는 `this`를 붙잡아요(D, 실습 ②에서 NPE 50번). 동시성 컬렉션은 넣기 → 꺼내기에 happens-before를 보장해요(E).

> [!example]- 🧩 퀴즈 2: 출력은? 두 줄이에요 (클릭해서 정답 확인)
> ```java
> class Base {
>     Base() { describe(); }
>     void describe() { System.out.print("base "); }
> }
> class Child extends Base {
>     final String name;
>     Child() { super(); name = "child"; }
>     @Override void describe() { System.out.print(name + " "); }
> }
> class Child25 extends Base {
>     final String name;
>     Child25() { name = "child"; super(); }     // JDK 25
>     @Override void describe() { System.out.print(name + " "); }
> }
> new Child().describe();   System.out.println();
> new Child25().describe(); System.out.println();
> ```
> **정답**: `null child` 다음 줄에 `child child`
> **해설**: `Child`의 생성자는 먼저 `super()`를 부르고, `Base()`가 재정의된 `describe()`를 불러요. 이때 `name`은 아직 대입 전이라 `null`이에요. 스레드 없이도 `final` 필드가 두 값으로 보이는 `this` 탈출이에요. `Child25`는 JDK 25에서 정식이 된 **유연한 생성자 본문**(JEP 513)으로 `super()` 앞에서 자기 필드를 대입해요. 그래서 `Base()`가 `describe()`를 부를 때 이미 `name`이 `"child"`예요. 세 번 실행해 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[13-12_데드락·라이브락·기아|13-12 데드락·라이브락·기아]] — 지금까지는 "락을 안 써서" 생기는 문제를 봤어요. 이번엔 락을 써서 생기는 문제, 서로의 락을 기다리며 영원히 멈추는 데드락을 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(생성자 끝의 장벽, JIT이 믿는 `final`, 동결의 형식적 정의) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/13-11/` (`FinalDemo.java`, `lint/shop/`, 퀴즈 확인 `quiz/Quiz.java`).

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/13-11
> javac -d out FinalDemo.java && java -Dstdout.encoding=UTF-8 -cp out FinalDemo     # ①~⑤ (약 30초)
> cd lint && javac -J-Dstderr.encoding=UTF-8 -Xlint:this-escape -d out shop/*.java && cd ..
> javac -d quiz/qout quiz/Quiz.java && java -cp quiz/qout Quiz
> ```
> **변형 과제**
> 1. ①의 `Leaky`에서 `LEAK = this;`를 생성자의 **마지막 줄**로 옮겨 보세요. 다른 스레드가 보는 값은? 이건 안전한 공개일까요? (힌트: 하위 클래스가 생긴다면?)
> 2. ②의 `Counter`를 `Counter`가 내부 클래스(`class Handler implements Consumer<String>`)를 만들어 등록하는 방식으로 바꿔 보세요. `javac -Xlint:this-escape`가 경고하나요?
> 3. `lint/shop/Order`를 `final class`로 바꾸거나 생성자를 `private`으로 바꾸면 경고가 어떻게 되나요? 왜 그럴까요?
> 4. JDK 26 이상이 있다면 ④를 돌려 JEP 500의 경고 문구를 확인하고, `--illegal-final-field-mutation=deny`로 다시 돌려 보세요.

### 🔬 내부 동작

#### 생성자 끝의 장벽

동결은 HotSpot에서 **생성자 끝의 메모리 장벽**으로 구현돼요. jdk25u의 `src/hotspot/share/opto/parse1.cpp`예요.

```cpp
if (method()->is_object_initializer() &&
     (wrote_final() || wrote_stable() ||
       (AlwaysSafeConstructors && wrote_fields()) ||
       (support_IRIW_for_not_multiple_copy_atomic_cpu && wrote_volatile()))) {
  Node* recorded_alloc = alloc_with_final_or_stable();
  _exits.insert_mem_bar(UseStoreStoreForCtor ? Op_MemBarStoreStore : Op_MemBarRelease,
                        recorded_alloc);
```

생성자(`<init>`)가 `final` 필드를 썼다면 끝에 StoreStore 장벽을 넣어, 필드 쓰기가 생성자 다음의 "참조 공개" 쓰기보다 늦게 보이지 않게 해요. x86에서는 `MemBarStoreStore`가 빈 인코딩이고(13-09의 `membar_release`와 같은 이유), ARM64에서는 `dmb ishst`예요. 6절 🔮에서 비용 차이가 없던 이유예요.

같은 파일의 주석에는 이런 문장도 있어요. *"All bets are off" unless the first publication occurs after a normal return from the constructor. We do not attempt to detect such unusual early publications.* 생성 중에 새어 나간 `this`는 JVM도 보호하지 않는다는 거예요. 4절의 실험 결과가 구현 수준에서도 정해진 동작이에요.

실험용 옵션 `-XX:+UnlockExperimentalVMOptions -XX:+AlwaysSafeConstructors`를 켜면 `final`이 아닌 필드를 쓴 생성자에도 장벽이 들어가요("모든 필드가 `final`인 것처럼"). 운영용은 아니지만, 이 옵션으로 증상이 사라진다면 안전하지 않은 공개가 원인이라는 단서가 돼요.

#### JIT이 믿는 `final`, 믿지 않는 `final`

C2는 `static final` 필드를 상수로 접어요(13-10의 홀더가 0.03 ns였던 이유). 그런데 **인스턴스** `final` 필드는 기본적으로 상수로 믿지 않아요. 리플렉션으로 바뀔 수 있으니까요. jdk25u `src/hotspot/share/ci/ciField.cpp`의 `trust_final_non_static_fields`를 보면 예외 목록이 있어요.

```cpp
// Trust hidden classes. They are created via Lookup.defineHiddenClass and
// can't be serialized, so there is no hacking of finals going on with them.
if (holder->is_hidden()) return true;
// Trust final fields in all boxed classes
if (holder->is_box_klass()) return true;
// Trust final fields in records
if (holder->is_record()) return true;
// Trust final fields in String
if (holder->name() == ciSymbols::java_lang_String()) return true;
...
return TrustFinalNonStaticFields;     // 기본값 false (실험용 옵션)
```

`java.lang` 등 일부 JDK 패키지, 숨은 클래스, 박싱 클래스, **레코드**, `String`의 `final` 필드는 믿어요. 6절에서 레코드의 필드를 리플렉션으로 못 바꾼 게 이 짝이에요. JVM이 상수로 접어 버린 값을 바꾸면 이미 컴파일된 코드와 실제 값이 어긋나니, 처음부터 막는 거예요. JEP 500이 일반 클래스의 `final`도 막으려는 이유 중 하나가 이 최적화를 모든 클래스로 넓히기 위해서예요.

#### 동결의 형식적 정의 — 조금만

JLS §17.5.1은 이렇게 정해요. 객체 o의 생성자가 끝날 때 o의 `final` 필드 f에 **동결** 동작이 일어나요. 스레드 t1이 o를 만들고 동결한 뒤 참조를 어딘가에 쓰고, 스레드 t2가 그 참조를 읽어(데이터 경쟁이 있어도 됨) o.f를 읽으면, t2는 동결 시점의 f 값을 봐요. f가 참조라면 그 참조로 닿는 객체·배열도 동결 시점의 상태 이상을 봐요(역참조 사슬). 핵심은 **"t2가 o의 참조를 얻은 경로가 동결 뒤여야 한다"예요**. 생성 중에 샌 참조로 얻었다면 이 조건이 깨져요.

생성자 안에서 다른 생성자를 부르는 경우(`this(...)`)는 가장 바깥 생성자가 끝날 때 동결돼요. 그리고 리플렉션 등으로 생성 뒤에 `final` 필드를 바꾸면 다른 스레드가 바뀐 값을 본다는 보장도 없어요(§17.5.3). 컴파일러가 옛 값을 레지스터나 상수로 들고 있을 수 있으니까요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0~1.4 | `final` 필드에 스레드 간 보장 없음 — 불변 객체도 바뀌어 보일 수 있었음 | |
| 5 | `final` 필드 의미(동결) 도입 | JSR-133, JLS §17.5 |
| 15 | 숨은 클래스 — `final` 필드를 JIT이 믿음 | JEP 371 |
| 16 | 레코드 정식 — 필드는 리플렉션으로 못 바꿈 | JEP 395 |
| 21 | `javac -Xlint:this-escape` | JDK-8015831 |
| 25 | 유연한 생성자 본문 정식 — `super(...)` 앞에서 자기 필드 대입 가능 | JEP 513 |
| 26 | 리플렉션으로 `final` 필드를 바꾸면 경고(`--illegal-final-field-mutation`) | JEP 500 |

### 🔁 다른 언어로 치면

- **C#**: `readonly` 필드에는 자바 `final`의 동결 같은 스레드 간 보장이 언어·런타임 명세(ECMA-335)에 없어요. 불변 객체도 `Volatile.Write`나 락으로 공개하는 게 안전해요.
- **C++**: `const` 멤버도 공개는 `std::atomic`의 release/acquire로 해야 해요. 생성 중 `this`를 다른 스레드에 넘기는 건 자바와 같은 문제예요.
- **Kotlin**: `val` 프로퍼티가 `final` 필드가 돼서 같은 보장을 받아요. `init` 블록에서 `this`를 넘기면 같은 문제가 생기고, 인텔리제이가 "Leaking 'this' in constructor" 경고를 줘요.
- **Rust**: 생성이 끝나기 전에는 값이 존재하지 않아서(구조체 리터럴로 한 번에 만듦) `this` 탈출 자체가 불가능해요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`this`를 넘기는 게 생성자의 마지막 줄이면 안전하다"
> **사실**: 이 클래스를 상속한 하위 클래스가 있다면, 상위 생성자의 마지막 줄 뒤에 하위 생성자의 필드 대입이 이어져요. 또 JLS의 동결은 "생성자가 끝난 뒤"를 조건으로 하니 마지막 줄도 동결 전이에요. 정적 팩터리로 생성과 공개를 분리하는 게 확실해요.

> [!bug] 🙅 흔한 오해: "`final`로 선언한 컬렉션은 불변이다"
> **사실**: `final`은 필드가 다른 컬렉션을 가리키지 못하게 할 뿐, 컬렉션 안의 내용은 바꿀 수 있어요. 불변이 필요하면 `List.copyOf`·`Map.copyOf`로 변경 불가 사본을 저장하세요.

> [!bug] 🙅 흔한 오해: "`volatile`로 공개했으니 생성 중에 넘겨도 된다"
> **사실**: 실습 ①의 `LEAK`은 `volatile`이었지만 `x = 0`이 보였어요. `volatile`은 쓰기 **앞**의 동작만 넘기는데, 생성 중 공개에서는 필드 대입이 공개 **뒤**에 일어나요.

### 🏭 20년차 실무 노트

- **생성자는 "필드를 채우는 곳"으로만 쓰세요.** 등록, 구독, 스레드 시작, 원격 호출, 재정의 가능한 메서드 호출은 모두 생성 뒤로 미루세요. 정적 팩터리(`create`), 빌더, 또는 DI 컨테이너의 초기화 콜백(`@PostConstruct`)이 그 자리예요.
- **빌드에 `-Xlint:this-escape`를 켜 두세요.** 공개 라이브러리라면 특히요. `-Werror`와 함께 쓰면 새로 생기는 탈출을 막을 수 있어요.
- **값 객체는 레코드로.** 필드가 `final`이고, 리플렉션으로도 못 바꾸고, JIT이 믿어 줘요. 가변 컬렉션을 받는 컴팩트 생성자에서 `List.copyOf`로 복사하는 것만 잊지 마세요.
- **"가끔 `null`" 버그를 보면 생성자부터 의심하세요.** 특히 이벤트 버스, 메시지 리스너, 스케줄러 등록이 생성자 안에 있는지 보세요. 부하가 높거나 시작 직후에만 나는 NPE의 단골 원인이에요.

> [!danger] 🔥 실무 사고 — "배포 직후 몇 초 동안만 NPE가 쏟아져요"
> **증상**: 메시지 큐 구독 서비스가 배포될 때마다 처음 몇 초 동안 `NullPointerException`이 수십 건 찍히고 그 뒤로는 조용했어요. 재처리로 메시지는 잃지 않았지만 알림이 매번 울렸어요.
> **원인**: 메시지 처리기 클래스의 생성자가 맨 앞에서 `consumer.subscribe(topic, this::handle)`로 자신을 등록하고, 그 뒤에 `final` 필드인 파서·저장소 클라이언트를 만들고 있었어요. 큐에 쌓여 있던 메시지가 등록 즉시 다른 스레드에서 `handle`로 들어왔고, 아직 `null`인 파서를 만났어요. 평소엔 큐가 비어 있어 드러나지 않았고, 배포 중 쌓인 메시지가 있을 때만 터졌어요(실습 ②와 같은 구조).
> **해결**: 생성자에서 구독을 빼고, 모든 필드가 준비된 뒤 호출되는 `start()` 메서드에서 구독하게 바꿨어요. 프레임워크의 초기화 콜백에서 `start()`를 부르게 했어요. 빌드에 `-Xlint:this-escape`도 켰어요.
> **교훈**: 생성자 안의 `this` 전달은 "가끔, 특정 시점에만" 터져요. `final` 필드라도 생성이 끝나기 전에 넘긴 `this`로는 보장받지 못해요.

### 🎤 면접 포인트

> [!question]- Q. `final` 필드가 동시성에서 주는 보장은 무엇인가요? 생성자에서 `this`를 내보내면 왜 문제인가요?
> **답변 뼈대**: 자바 메모리 모델은 `final` 필드에 특별한 보장을 줍니다. 생성자가 끝날 때 `final` 필드가 동결되고, 그 뒤에 객체 참조를 얻은 스레드는 참조를 데이터 경쟁이 있는 방식으로 얻었더라도 `final` 필드와 그 필드로 닿는 객체의 생성 당시 상태를 올바르게 봅니다. 그래서 모든 필드가 `final`이고 올바르게 만들어진 불변 객체는 어떤 방식으로 공개해도 안전합니다. 단, 이 보장은 생성자가 끝난 뒤 공개됐을 때만 유효합니다. 생성자 안에서 `this`를 공유 필드에 넣거나, 리스너·람다로 등록하거나, 스레드를 시작하면 다른 스레드가 동결 전의 객체를 볼 수 있고, `final` 필드도 0이나 `null`로 보일 수 있습니다. 실제로 생성자 첫 줄에서 `this`를 내보내자 다른 스레드가 `final int`를 0으로 봤다가 나중에 42로 봤습니다. 그래서 생성자는 필드만 채우고, 등록이나 스레드 시작은 정적 팩터리나 별도 `start()` 메서드에서 합니다.
> **꼬리 질문** → "불변 객체가 아닌 객체는 어떻게 안전하게 공개하나요?" → 정적 초기화, `volatile` 필드나 `AtomicReference`, 올바르게 만들어진 다른 객체의 `final` 필드, 그리고 락으로 보호되는 필드에 넣는 방법이 있습니다. 동시성 컬렉션이나 `BlockingQueue`에 넣는 것도 마지막 경우에 해당합니다. 공개 뒤에도 바뀌는 가변 객체라면 이후의 접근도 계속 동기화해야 합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, x86-64 리눅스 6.18): `FinalDemo.java`(① 생성 중 공개, ② 1 ms 간격 이벤트 100 ms, ③ 준비 작업 0·5 ms 각 3번, ④ 리플렉션, ⑤ 새 JVM 각 2번), `javac -Xlint:this-escape`(경고 두 종류), 퀴즈 2(`null child` / `child child`, 세 번)
- JLS §17.5(`final` 필드 의미: §17.5.1 동결, §17.5.3 이후 수정), §8.8.7(생성자 본문)
- jdk25u 소스: `src/hotspot/share/opto/parse1.cpp`(생성자 끝 `MemBarStoreStore`, "All bets are off" 주석), `src/hotspot/share/opto/c2_globals.hpp`(`UseStoreStoreForCtor`), `src/hotspot/share/runtime/globals.hpp`(`AlwaysSafeConstructors`, `TrustFinalNonStaticFields`), `src/hotspot/share/ci/ciField.cpp`(`trust_final_non_static_fields`)
- JEP 395(레코드), JEP 371(숨은 클래스), JEP 513(유연한 생성자 본문, JDK 25), [JEP 500: Prepare to Make Final Mean Final](https://openjdk.org/jeps/500)(JDK 26), [InfoQ: JDK 26 final 필드 리플렉션](https://infoq.com/news/2025/12/jdk26-final-fields-reflection)
- Jeremy Manson·Brian Goetz, "JSR 133 (Java Memory Model) FAQ"(`final` 필드, `String` 예)
- Brian Goetz 외, 『Java Concurrency in Practice』 3.2(공개와 탈출), 3.4(불변), 3.5(안전한 공개)
