---
id: "16-12"
title: finalize의 문제와 Cleaner
part: "[[16-00_메모리와_GC_지도]]"
level: 3
since: "1.0"
checked_jdk: 25
status: review
prereq: ["[[04-18_toString·clone·finalize]]", "[[16-11_참조의_4가지_강도]]", "[[06-06_try-with-resources]]"]
aliases: [finalize, finalizer, 파이널라이저, 종료자, Finalizer 스레드, FinalReference, Cleaner, java.lang.ref.Cleaner, Cleanable, PhantomCleanable, Common-Cleaner, reachabilityFence, Reference.reachabilityFence, 객체 부활, resurrection, JEP 421, --finalization=disabled, jdk.FinalizerStatistics, getObjectPendingFinalizationCount, 이른 정리, premature finalization]
tags: [java/gc, level/3, interview]
---

# 16-12. finalize의 문제와 Cleaner — GC에게 뒷정리를 맡기면 생기는 일

> [!abstract] 🧭 이 노트의 자리
> **앞에서**(04-18) `finalize`는 쓰지 말고 `try-with-resources`와 `Cleaner`를 쓰라고 했고, 16-11에서 Cleaner의 바탕인 팬텀 참조를 봤어요.
> **이 노트**에서는 그 이유를 **GC 쪽에서** 실측으로 봐요. 객체 200만 개를 만들 때 `finalize`가 있으면 개당 20 ns가 **340~420 ns**가 됐고(빈 `finalize`는 HotSpot이 무시해 24 ns), 16 MiB를 쥔 객체는 **GC를 두 번** 거쳐야 메모리가 돌아왔어요. 정리가 1 ms 걸리는 객체를 64 MiB 힙에서 만들자 `finalize`는 **839개 만에 OOM**, Cleaner는 10초를 버텼지만 밀린 정리가 114만 개 쌓였어요. `finalize` 하나가 멈추자 그 뒤 1만 개가 하나도 처리되지 않았고, Cleaner 정리 동작이 `this`를 잡자 1만 개가 **영원히** 남았어요. 메서드가 실행 중인데 정리가 먼저 도는 일도 300번 중 182번 일어났고, `reachabilityFence`로 0번이 됐어요.
> **다음**은 이런 "치워지지 않는 객체"를 패턴별로 모아 봐요: [[16-13_자바_메모리_누수_패턴|16-13 자바 메모리 누수 패턴]]
>
> **본편** 약 35분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3

## 1. 한 문장으로, 그리고 비유

> **`finalize`는 객체가 치워지기 직전에 GC가 부르는 메서드라, 객체를 등록하고·한 번 더 살려 두고·단일 스레드로 처리하느라 GC를 느리고 위험하게 만들어요. Cleaner는 팬텀 참조로 "객체가 사라진 뒤"에 정리 동작만 따로 실행해 그 문제 대부분을 없애지만, 실행 시점은 여전히 GC에 달려 있어 안전망으로만 써요.**

> [!tip] 🏭 자바 공장 비유 — 유언장 vs 퇴거 신고 대행
> - **`finalize` = 물건 속에 넣어 둔 유언장.** 정리반은 버릴 물건에서 유언장을 발견하면 그 물건을 **통째로 보관 창고에 다시 넣고**(그 물건이 쥔 상자들까지), 유언장 집행 담당 **한 명**에게 넘겨요. 담당자가 유언장을 읽고 나서야, **다음** 정리 때 물건을 버릴 수 있어요. 유언장에 "나를 다시 진열대에 올려 줘"라고 써 있으면 물건이 되살아나기도 해요.
> - **Cleaner = 퇴거 신고 대행 서비스.** 물건과 **별도로** "이 물건이 사라지면 사물함 7번을 반납해 줘"라는 메모(정리 동작)를 맡겨 둬요. 정리반은 물건을 그냥 버리고, 대행 직원이 메모만 보고 사물함을 반납해요. 메모에는 물건이 아니라 사물함 번호만 적혀 있어서 물건을 되살릴 수 없어요.
>
> **비유가 깨지는 지점**: 대행 서비스도 "물건이 사라진 걸 정리반이 알아챈 뒤"에야 움직여요. 정리반이 한참 안 오면(힙에 여유가 많아 GC가 드물면) 사물함은 계속 잠겨 있어요. 그리고 메모를 맡길 때마다 접수 비용이 들어요(실측 개당 수백 ns).

## 2. finalize가 GC에게 시키는 일

`finalize`를 재정의한 클래스의 객체 하나는 이런 일생을 살아요.

1. **등록** — 생성자 사슬이 `Object` 생성자를 마치는 순간 JVM이 `Finalizer.register`를 불러 이 객체를 가리키는 `Finalizer`(=`FinalReference`) 객체를 만들고, 전역 목록에 잠금을 잡고 연결해요. HotSpot은 `Object.<init>`의 `return` 바이트코드를 `_return_register_finalizer`로 바꿔 이걸 해요.
2. **발견** — GC가 표시하다가 이 객체가 `Finalizer`로만 닿는다는 걸 알아요. 보통 객체라면 여기서 끝이지만, 이 객체는 `finalize()`를 불러야 하니 **살려 둬요.** 객체가 쥔 필드를 따라 **객체 그래프 전체를** 표시해 살려요.
3. **대기** — `Finalizer`가 큐에 들어가고, `Finalizer` 스레드 **하나**가 꺼내 `finalize()`를 불러요.
4. **회수** — `finalize()`가 끝난 뒤 **다음 GC**에서야 메모리가 돌아와요.

실습 ①은 작은 객체 200만 개를 만들어 1,024칸 고리 배열에 넣으며 금방 버렸어요(`-Xmx256m`, G1, 세 번 실행).

```text
보통           만들기  33~41 ms (16~20 ns/개)  · GC 시간 5~7 ms
빈 finalize    만들기  48~58 ms (24~29 ns/개)  · GC 시간 5~9 ms
finalize       만들기 676~832 ms (338~416 ns/개) · 모두 정리될 때까지 1.0~2.5초 · GC 시간 0.9~1.9초
Cleaner 등록   만들기 370~713 ms (185~356 ns/개) · 모두 정리될 때까지 0.9~1.4초 · GC 시간 0.7~1.1초
```

`finalize`가 있으면 만들기만 **17\~20배** 느려졌고(등록 1번 단계), GC 시간이 5 ms에서 1\~2초로 뛰었어요. 금방 죽었어야 할 객체가 2번 단계에서 살아남아 생존 공간과 Old로 복사됐으니까요. 반면 **빈 `finalize`는 거의 공짜**였어요. HotSpot의 클래스 파일 해석기는 `finalize()`가 `return` 하나뿐이면 그 클래스를 "종료자 없음"으로 표시해 등록 자체를 건너뛰어요(🔮).

실습 ②는 16 MiB 배열을 쥔 객체 하나를 버리고 GC를 두 번 불렀어요.

```text
보통      쥐고 있을 때 +17 MiB → GC 1번 뒤 +0 MiB  → GC 2번 뒤 +0 MiB
finalize  쥐고 있을 때 +17 MiB → GC 1번 뒤 +17 MiB → GC 2번 뒤 +0 MiB  (finalize 1번)
Cleaner   쥐고 있을 때 +17 MiB → GC 1번 뒤 +0 MiB  → GC 2번 뒤 +0 MiB  (Cleaner 1번)
```

`finalize`가 있으면 1번째 GC는 16 MiB를 **오히려 살려** 두고, `finalize()`가 끝난 뒤 2번째 GC에서야 돌려줬어요. 같은 일을 Cleaner로 하면 1번째 GC에서 바로 돌아왔어요. Cleaner의 정리 동작은 객체를 쥐지 않으니, 팬텀 참조가 큐에 들어갈 때 객체는 이미 회수 대상이에요(JDK 9부터 팬텀 참조는 큐에 넣을 때 비워져요, 16-11).

**핵심 정리** — `finalize`가 있는 객체는 생성 때 등록되고(실측 개당 약 20배 느림), 처음 발견된 GC에서는 객체 그래프째 살아남아 GC를 두 번 거쳐야 회수돼요. 빈 `finalize`는 HotSpot이 무시해요. Cleaner는 객체를 첫 GC에 바로 회수했어요.

## 3. Finalizer 스레드 하나에 걸린 운명

`finalize()`를 부르는 건 `Finalizer`라는 데몬 스레드 **하나**예요(우선순위 8, 실측). 이 한 줄이 두 가지 사고로 이어져요.

**밀리면 터져요.** 실습 ③은 `finalize()`(또는 Cleaner 정리 동작)가 1 ms 걸리는 객체를 64 KiB씩 쥐게 하고 64 MiB 힙에서 계속 만들었어요.

```text
finalize  0.0초에 OutOfMemoryError: Java heap space · 만든 839개 · 정리된 6개
Cleaner   10초 동안 1,147,879개 만듦 · 정리 6,386개 · OOM 없음
          초마다 힙/밀린 정리: 1s 24MiB/182,242 · 2s 50MiB/370,731 · … · 9s 57MiB/1,134,203 · 10s 58MiB/1,141,493
```

`finalize`는 정리가 밀린 객체 **839개 × 64 KiB = 52 MiB**를 그대로 쥔 채 OOM이 났어요. 정리 속도(초당 수백 개)가 만드는 속도를 못 따라가면 힙이 "정리 대기 중인 객체"로 차요. Cleaner는 OOM을 피했어요. 객체(64 KiB)는 GC가 바로 회수하고, 밀린 건 정리 동작을 기다리는 **작은 참조 객체**뿐이었으니까요. 하지만 Cleaner도 공짜가 아니었어요. 밀린 정리가 114만 개 쌓여 힙이 58 MiB까지 찼고, 끝무렵에는 GC에 시달려 1초에 7천 개밖에 못 만들었어요. **정리가 느리면 Cleaner도 결국 같은 길**이에요.

**멈추면 모두 멈춰요.** 실습 ④는 `finalize()` 안에서 영원히 기다리는 객체 하나를 먼저 처리시키고, 그 뒤 `finalize` 객체 1만 개를 버렸어요.

```text
finalize 객체 10,000개 중 2초 동안 finalize된 것 0개 · 밀린 개수(getObjectPendingFinalizationCount) 10,000
Finalizer 스레드: 상태 WAITING · 우선순위 8 · 데몬 true · 맨 위 스택 FinalizeCleaner$Blocker.finalize(...)
```

어느 라이브러리의 `finalize()` 하나가 잠금이나 네트워크에서 멈추면, **JVM 전체의** finalize가 멈추고 그 객체들이 힙에 쌓여요. `jstack`에서 `"Finalizer"` 스레드가 `finalize` 안에 머물러 있다면 이 상황이에요.

**핵심 정리** — `finalize`는 스레드 하나가 순서대로 처리해요. 느리면 정리를 기다리는 객체 그래프가 힙을 채우고(실측 839개 만에 OOM), 하나가 멈추면 전부 멈춰요(실측 1만 개 중 0개 처리). Cleaner는 객체를 먼저 회수해 OOM은 늦췄지만 느린 정리는 Cleaner도 못 구해요.

## 4. 부활, 그리고 "생성자가 실패한 객체"

`finalize()` 안에서는 `this`를 쓸 수 있어요. 그래서 `this`를 어딘가에 저장하면 객체가 **되살아나요**(04-18). 실습 ⑤는 되살린 객체를 다시 버렸어요.

```text
1번째로 버림: finalize 1번 · 약한 참조 비워짐 · SAVED 있음 (부활)
2번째로 버림: finalize 1번 · 새 약한 참조 비워짐 · SAVED 없음 (finalize는 다시 안 불리고 그냥 회수)
```

`finalize()`는 객체마다 **딱 한 번**만 불려요. 되살아난 객체가 다시 버려지면 경고 없이 그냥 회수돼요. 약한 참조는 `finalize()`보다 **먼저** 비워져서(1번째 줄의 "비워짐"), 약한 참조로 객체의 죽음을 지켜보던 쪽은 "죽었다"고 판단했는데 객체는 살아 돌아다니는 엇갈림도 생겨요.

부활은 보안 문제로도 이어져요. 생성자가 검사에 실패해 예외를 던져도, **이미 `Object` 생성자를 마쳤다면** 객체는 종료자 목록에 등록돼 있어요. 그러면 하위 클래스의 `finalize()`가 "검사에 실패한 반쯤 만들어진 객체"를 손에 넣을 수 있어요. 실습 ⑤-2가 그 등록 시점을 확인했어요.

```text
super() 뒤에서 검사  생성자가 예외로 실패한 객체 1,000개 → finalize 호출 1,000번
super() 전에 검사    생성자가 예외로 실패한 객체 1,000개 → finalize 호출 0번
```

JDK 25의 **유연한 생성자 본문**(JEP 513, 04-09)으로 `super()` 앞에서 인수를 검사하면, `Object` 생성자까지 가지 못한 객체는 등록되지 않아 `finalize()`가 불리지 않았어요. 예전에는 같은 효과를 내려고 `static` 검사 메서드를 `this(check(v))`처럼 끼워 넣거나, 클래스를 `final`로 막거나, `finalize()`를 `final`로 비워 두었어요. 덧붙여 `Enum`은 `protected final void finalize() {}`로 막혀 있어서 열거형에는 종료자를 달 수 없어요.

**핵심 정리** — `finalize()`는 객체마다 한 번만 불리고, 안에서 `this`를 저장하면 객체가 부활해요. 종료자 등록은 `Object` 생성자가 끝날 때라, 그 뒤에 실패한 생성자의 객체도 `finalize()`가 불려요(실측 1,000번). `super()` 앞에서 검사하면 불리지 않아요(실측 0번).

## 5. Cleaner의 구조 — 객체와 정리 상태를 떼어 놓기

JDK 9의 `java.lang.ref.Cleaner`는 이렇게 써요.

```java
public final class NativeBuffer implements AutoCloseable {
    private static final Cleaner CLEANER = Cleaner.create();    // 라이브러리에 하나만

    private static final class State implements Runnable {      // static: 바깥 객체를 안 잡음
        private final long address;
        State(long address) { this.address = address; }
        @Override public void run() { freeMemory(address); }    // 정리에 필요한 것만 가짐
    }

    private final State state;
    private final Cleaner.Cleanable cleanable;

    public NativeBuffer(long size) {
        this.state = new State(allocate(size));
        this.cleanable = CLEANER.register(this, state);          // this가 사라지면 state.run()
    }

    @Override public void close() { cleanable.clean(); }         // 주된 정리 경로 — 딱 한 번만 실행
}
```

`register(obj, action)`은 `obj`를 가리키는 팬텀 참조(`PhantomCleanable`)를 만들어 Cleaner의 목록에 넣어요. 이 목록이 참조 객체를 강하게 붙잡아 둬야, 참조 객체 자신이 먼저 GC되지 않아요. `obj`가 팬텀으로만 닿게 되면 참조가 Cleaner의 큐에 들어오고, Cleaner 스레드가 꺼내 `action.run()`을 불러요. `close()`에서 `clean()`을 부르면 그 자리에서 실행되고 목록에서 빠져서, GC가 나중에 다시 부르지 않아요(퀴즈 2).

`finalize`와 비교하면 이래요.

| | `finalize` | Cleaner |
|---|---|---|
| 객체를 꺼낼 수 있나 | 예(`this`) → 부활 가능 | 아니요(정리 동작은 상태만 가짐) |
| 메모리 회수 | GC 2번(실측 ②) | GC 1번(실측 ②) |
| 정리 스레드 | JVM 전체에 `Finalizer` 하나 | Cleaner마다 하나(공유 권장) |
| 직접 부르기 | 불가(GC만 부름) | `clean()` — 한 번만 실행 |
| 등록 해제 | 불가 | `clean()`하면 목록에서 빠짐 |
| 예외 | 조용히 버림 | 조용히 버림 |

Cleaner에도 함정이 두 가지 있어요. **정리 동작이 객체를 잡으면 안 돼요.** 실습 ⑥은 정리 동작을 `static` 클래스로 만든 경우와 `this`를 잡는 람다로 만든 경우를 비교했어요.

```text
static 정리 객체  10,000개(각 10 KiB) 버리고 GC 5번 → 정리 10,000개 · 힙에 남은 것 +0 MiB
this를 잡은 람다  10,000개(각 10 KiB) 버리고 GC 5번 → 정리 0개 · 힙에 남은 것 +100 MiB
```

람다가 `this`의 필드를 쓰면 람다가 `this`를 붙잡고, 람다는 Cleaner 목록이 붙잡아요. 객체가 **영원히 닿을 수 있어** 정리도 회수도 안 돼요. 경고도 오류도 없이 조용히 새요(16-13).

**`Cleaner.create()`는 스레드를 만들어요.** 실습 ⑧에서 `Cleaner.create()` 100번에 `Cleaner-` 스레드가 1개에서 101개가 됐어요. Cleaner를 버리면 Cleaner 자신도 팬텀 참조로 정리되며 스레드가 끝났지만(실측 다시 1개), 객체마다 Cleaner를 만드는 실수는 스레드 폭증으로 이어져요. 라이브러리마다 `static final` 하나를 두세요. JDK 내부는 `Common-Cleaner`라는 공용 Cleaner를 써요(파일 디스크립터의 `FileCleanable` 등).

**핵심 정리** — Cleaner는 객체와 정리 상태를 떼어 팬텀 참조로 정리를 실행해요. 정리 동작은 `static` 클래스로 만들어 객체를 잡지 않게 하고(실측: 람다가 `this`를 잡으면 1만 개 중 0개 정리, 100 MiB 누수), Cleaner는 라이브러리에 하나만 두며, 주된 정리는 `close()`의 `clean()`이에요.

## 6. 아직 쓰는 중인데 치워진다 — reachabilityFence

"객체가 닿을 수 없게 되는 시점"은 생각보다 이를 수 있어요. JIT 컴파일러는 지역 변수가 **더 이상 안 쓰이는 지점부터** 그 변수를 GC 루트에서 빼요(16-02). 메서드가 아직 실행 중이어도 `this`를 더는 안 쓴다면, 그 순간 `this`는 회수 대상이 될 수 있어요. 실습 ⑦은 핸들 번호로 "네이티브 자원"을 흉내 내고, 메서드가 핸들을 읽은 뒤 긴 반복문에서 그 자원을 쓰는 동안 다른 스레드가 GC를 계속 불렀어요.

```java
long work() {
    long hh = h;                  // 이 줄 뒤로 this는 더 안 쓰임
    for (…) { long[] mem = NATIVE.get(hh); if (mem == null) return -1; … }   // 해제된 자원 = use-after-free
}
```

```text
기본(JIT)            reachabilityFence 없음: 300번 중 실행 도중 자원이 해제된 횟수 182 · 있음: 0
C1만(TieredStopAtLevel=1)  없음: 300번 중 300 · 있음: 0
인터프리터만(-Xint)          없음: 10번 중 0 · 있음: 0
```

JIT으로 컴파일된 코드에서는 300번 중 182번, **메서드가 실행 중인데** Cleaner가 자원을 해제했어요. 인터프리터는 지역 변수 칸에 `this`가 남아 있어 한 번도 안 일어났어요. 그래서 "테스트(짧게 실행, 인터프리터)에서는 멀쩡한데 운영에서 가끔 크래시"가 돼요. `finally`에서 `Reference.reachabilityFence(this)`를 부르자 0번이 됐어요. 이 메서드는 "**여기까지 이 객체가 닿을 수 있다고 쳐라**"라는 약속이에요. 아무 일도 안 하지만 JIT이 `this`를 그 지점까지 살려 둬요.

Cleaner나 `finalize`로 네이티브 자원을 관리하는 클래스라면, 그 자원을 쓰는 **모든 메서드**를 이 패턴으로 감싸야 해요. JDK의 `DirectByteBuffer`도 네이티브 메모리를 다루는 여러 메서드의 `finally`에서 `reachabilityFence(this)`를 불러요(jdk25u 소스).

**핵심 정리** — JIT은 더 안 쓰는 지역 변수를 루트에서 빼서, 메서드가 실행 중이어도 객체가 회수되고 Cleaner가 돌 수 있어요(실측 300번 중 182번, 인터프리터에서는 0번). 자원을 쓰는 메서드는 `finally`에서 `Reference.reachabilityFence(this)`로 끝까지 살려 두세요(실측 0번).

## 7. finalize의 퇴장 일정과 우리 코드 점검

`finalize`는 JDK 9에서 폐기 예고(`@Deprecated`), JDK 18의 JEP 421에서 **제거 예정**(`forRemoval=true`)이 됐어요. JDK 18부터 `--finalization=disabled`로 끌 수 있어요. 실습 ⑨에서 이 옵션을 켜자 `finalize` 객체 1만 개를 버려도 `finalize` 호출 0번, `Finalizer` 스레드 자체가 없었어요. 퀴즈 2도 `0 false 0 false 1`로 바뀌었어요(Cleaner는 그대로 동작).

JDK 자신은 대부분 정리했어요. 실습 ⑩은 JDK 25의 모든 모듈 클래스 파일 27,054개를 읽어 `finalize()`를 직접 선언한 클래스를 셌어요.

```text
클래스 27,054개 중 finalize()를 선언한 것 37개
java.base   java.lang.Enum(final, 빈 메서드), java.lang.Object, java.util.concurrent.ThreadPoolExecutor(빈 메서드)
java.desktop 25개 (이미지 입출력 스트림, Graphics, 사운드 등) · java.naming 4개(LDAP) · 그 밖 5개
```

`java.base`에는 사실상 남은 게 없어요. `ThreadPoolExecutor.finalize()`는 하위 클래스가 `super.finalize()`를 불러도 깨지지 않게 **빈 몸체**로만 남아 있어요(그리고 빈 몸체라 HotSpot이 등록하지 않아요). 남은 것은 주로 데스크톱(AWT·이미지 입출력)과 LDAP 쪽이에요.

우리 코드와 라이브러리를 점검하는 방법은 두 가지예요.

- **JFR**: `jdk.FinalizerStatistics` 이벤트가 `finalize`를 가진 클래스마다 코드 위치(JAR), 살아 있는 객체 수, 실행된 `finalize` 수를 기록해요. 실습 ⑤를 JFR과 돌리자 `finalizableClass = FinalizeCleaner$Revive`, `objects = 0`, `totalFinalizersRun = 1`이 찍혔어요.
- **`--finalization=disabled`로 테스트 돌리기**: 자원이 새거나(파일 디스크립터 증가, 네이티브 메모리 증가) 동작이 바뀌는 곳이 `finalize`에 기대던 곳이에요.

**핵심 정리** — `finalize`는 JDK 18부터 제거 예정이고 `--finalization=disabled`로 끌 수 있어요(실측 호출 0번, Finalizer 스레드 없음). JDK 25의 `java.base`에는 빈 껍데기만 남았어요(실측 27,054개 중 37개, 대부분 데스크톱·LDAP). JFR `jdk.FinalizerStatistics`와 disabled 테스트로 점검하세요.

> [!example]- 🔮 예측해 보기: `class A { protected void finalize() { cleanup(); } }`를 상속한 `class B extends A { protected void finalize() { } }`의 객체 200만 개를 만들면 `A`의 객체처럼 느릴까요? (클릭해서 정답 확인)
> **정답**: **안 느려요.** HotSpot은 클래스를 읽을 때 `finalize()`가 `return` 하나뿐이면 "빈 종료자"로 보고, 그 클래스에는 종료자 표시를 하지 않아요. 부모 `A`에 종료자가 있어도 `B`가 빈 `finalize()`로 덮었으면 `B`의 객체는 등록되지 않아요. 실측으로 빈 `finalize` 객체는 개당 24\~29 ns(보통 16\~20 ns), 내용 있는 `finalize`는 338\~416 ns였어요. 대신 `B` 객체에서는 `A`의 `cleanup()`도 영영 안 불려요. 원래 `finalize()`를 덮으면 `super.finalize()`를 불러야 부모의 정리가 실행되니, 빈 메서드로 덮는 건 "부모의 정리를 끈다"는 뜻이에요.
> **흔한 오해**: "`finalize`를 선언만 해도 GC가 느려진다" — HotSpot에서는 빈 `finalize`는 공짜예요. 비용은 내용이 있는 `finalize`에서 생겨요.
> **더 생각해 보기**: `--finalization=disabled`에서는 어떨까요? → 내용이 있어도 아무 클래스에도 종료자 표시를 하지 않아요(HotSpot 소스의 `is_finalization_enabled()` 검사). 그래서 `Finalizer.register` 자체가 불리지 않아요.

## 8. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `finalize` 객체의 일생: 생성 때 등록(실측 약 20배 느림) → GC가 발견하면 객체 그래프째 살림 → Finalizer 스레드 하나가 호출 → **다음 GC**에 회수
> 2. 빈 `finalize`는 HotSpot이 무시(실측 24 ns) · `--finalization=disabled`면 전부 무시
> 3. 스레드 하나: 느리면 OOM(실측 839개 만에), 멈추면 전부 멈춤(실측 1만 개 중 0개)
> 4. 부활 가능, 한 번만 호출 · `Object` 생성자 뒤 실패한 객체도 `finalize` 호출 → `super()` 앞 검사(JEP 513)
> 5. Cleaner: 팬텀 참조 + 정리 상태 분리 → 첫 GC에 회수, 부활 불가, `clean()`으로 한 번만
> 6. Cleaner 함정: 정리 동작이 `this`를 잡으면 영원히 안 치워짐(실측 100 MiB) · `create()`마다 스레드
> 7. JIT은 객체를 메서드 중간에 치울 수 있음(실측 300번 중 182번) → `finally { reachabilityFence(this); }`
> 8. 주된 정리는 `try-with-resources`, Cleaner는 안전망

## 9. ✅ 스스로 설명해 보기

- [ ] `finalize`가 있는 객체가 GC를 두 번 거쳐야 회수되는 이유를 말할 수 있다
- [ ] Finalizer 스레드가 하나라서 생기는 두 가지 사고를 실측과 함께 말할 수 있다
- [ ] Cleaner가 `finalize`보다 나은 점과, 그래도 남는 한계를 말할 수 있다
- [ ] Cleaner 정리 동작을 `static` 클래스로 만들어야 하는 이유를 설명할 수 있다
- [ ] `reachabilityFence`가 필요한 상황을 JIT의 동작으로 설명할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. `finalize()`는 한 객체에 대해 여러 번 불릴 수 있다
> B. `finalize()`가 있는 객체가 쥔 다른 객체들도 `finalize()`가 끝날 때까지 회수되지 않는다
> C. Cleaner 정리 동작이 등록한 객체를 참조하면, 그 객체는 정리되지도 회수되지도 않는다
> D. `Cleanable.clean()`을 직접 부르면, 객체가 나중에 GC될 때 정리 동작이 한 번 더 실행된다
> E. 메서드가 실행 중인 객체는 JIT 컴파일된 코드에서도 절대 회수되지 않는다
> **정답**: B, C
> **해설**: `finalize()`는 객체마다 한 번만 불려요(A, 실측 ⑤). 객체 그래프째 살아남아요(B, 실측 ② 16 MiB). 정리 동작이 객체를 잡으면 Cleaner 목록이 객체를 계속 닿게 해요(C, 실측 ⑥). `clean()`은 한 번만 실행돼요(D, 퀴즈 2). JIT은 더 안 쓰는 `this`를 루트에서 빼서 실행 중에도 회수될 수 있어요(E, 실측 ⑦).

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> import java.lang.ref.Cleaner;
> import java.util.concurrent.atomic.AtomicInteger;
>
> public class Quiz {
>     static volatile Quiz saved;
>     static final AtomicInteger calls = new AtomicInteger(), runs = new AtomicInteger();
>
>     @Override
>     @SuppressWarnings("removal")
>     protected void finalize() { calls.incrementAndGet(); saved = this; }
>
>     static void gc() throws InterruptedException {
>         for (int i = 0; i < 3; i++) { System.gc(); Thread.sleep(100); }
>     }
>
>     public static void main(String[] args) throws Exception {
>         new Quiz();
>         gc();
>         System.out.print(calls.get() + " " + (saved != null) + " ");
>         saved = null;
>         gc();
>         System.out.print(calls.get() + " " + (saved != null) + " ");
>
>         Cleaner cleaner = Cleaner.create();
>         Object res = new Object();
>         Cleaner.Cleanable c = cleaner.register(res, () -> runs.incrementAndGet());
>         c.clean();
>         c.clean();
>         res = null;
>         gc();
>         System.out.println(runs.get());
>     }
> }
> ```
> **정답**: `1 true 1 false 1`
> **해설**: 버려진 `Quiz`는 `finalize()`에서 `saved`에 자신을 저장해 부활해요(`1 true`). 다시 버리면 `finalize()`는 더 불리지 않고 그냥 회수돼요(`1 false`). `clean()`은 처음 한 번만 정리 동작을 실행하고 목록에서 빠지니, 두 번째 `clean()`도, 나중의 GC도 다시 실행하지 않아요(`1`). 람다 `() -> runs.incrementAndGet()`은 `static` 필드만 쓰니 `res`를 잡지 않아요. 기본 GC로 세 번, Serial·Parallel·ZGC로 한 번씩 실행해 모두 같았어요. `--finalization=disabled`로 실행하면 `0 false 0 false 1`이에요.

> [!success] ➡️ 다음 노트
> [[16-13_자바_메모리_누수_패턴|16-13 자바 메모리 누수 패턴]] — `this`를 잡은 람다처럼 "GC가 있는데도 새는" 경우를 패턴별로 모아 실측해요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(HotSpot의 종료자 등록, GC의 FinalReference 처리, Cleaner 내부 목록, 정리 스레드 셋) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/16-12/` (`FinalizeCleaner.java` — ① 비용, ② GC 두 번, ③ 느린 정리, ④ 멈춘 finalize, ⑤ 부활, ⑤-2 생성자 실패, ⑥ 람다가 잡은 this, ⑦ reachabilityFence, ⑧ Cleaner 스레드, ⑨ disabled, ⑩ JDK에 남은 finalize, 퀴즈 확인 `quiz/Quiz.java`).

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/16-12
> javac -d out FinalizeCleaner.java && java -Dstdout.encoding=UTF-8 -cp out FinalizeCleaner
> java -XX:TieredStopAtLevel=1 -Dstdout.encoding=UTF-8 -cp out FinalizeCleaner fence
> java -Xint -Dn=10 -Dstdout.encoding=UTF-8 -cp out FinalizeCleaner fence
> java -XX:StartFlightRecording:filename=fin.jfr -Dstdout.encoding=UTF-8 -cp out FinalizeCleaner once && jfr print --events jdk.FinalizerStatistics fin.jfr
> ```
> **변형 과제**
> 1. ③에서 Cleaner 정리 동작의 `Thread.sleep(1)`을 지우면 밀린 정리와 힙이 어떻게 바뀌나요? 정리가 빠르면 Cleaner는 얼마나 버틸까요?
> 2. ⑦에서 `work()` 끝에 `return s + h;`처럼 `this`를 한 번 더 쓰면 해제 횟수가 어떻게 되나요? 이 방법이 `reachabilityFence`보다 나쁜 이유는?
> 3. ④를 Cleaner로 바꿔 보세요. 정리 동작 하나가 멈추면 같은 Cleaner의 다른 정리는? 다른 Cleaner의 정리는?

### 🔬 내부 동작

#### HotSpot의 종료자 등록

클래스 파일을 해석할 때(`classFileParser.cpp`) `finalize()V`를 찾으면, 몸체가 `return` 하나뿐인지 봐요. 비어 있으면 "빈 종료자"로, 아니면 "종료자 있음"으로 표시하고, 부모가 종료자를 가졌으면 물려받아요. 단, 자기 클래스의 `finalize()`가 비어 있으면 부모 것을 물려받지 않아요(🔮). 이 검사는 `--finalization=disabled`면 아예 건너뛰어요. 그리고 `java.lang.Object`를 로드할 때 `Object.<init>`의 `return`을 `_return_register_finalizer`로 바꿔 놓아(`rewriter.cpp`), 생성자 사슬이 `Object` 생성자를 끝낼 때 "종료자 있음" 클래스의 객체만 `Finalizer.register`로 넘겨요. 생성자 실패 실험(⑤-2)이 이 시점을 보여 줘요.

#### GC는 FinalReference를 어떻게 다루나

`Finalizer`는 `FinalReference`를 상속한 참조 객체예요. GC는 표시 중 이것을 발견 목록에 올리고(16-11), 표시가 끝난 뒤 대상이 다른 길로 표시되지 않았으면 **대상을 그 자리에서 다시 표시해 살려요**(그 객체에서 닿는 것까지 모두). 그리고 참조를 대기 목록에 올려 Reference Handler가 `Finalizer`의 큐로 옮기게 해요. 소프트·약한 참조는 이 단계보다 먼저 처리되니, 약한 참조는 `finalize()`보다 먼저 비워져요(실측 ⑤). 팬텀 참조는 맨 마지막이라, `finalize()`가 끝나고 객체가 정말 닿을 수 없을 때에야 큐에 들어와요.

#### Cleaner 내부 목록 — JDK 24의 변화

Cleaner는 등록된 `PhantomCleanable`들을 목록으로 강하게 붙잡아요. JDK 23까지는 참조 객체들을 서로 잇는 이중 연결 리스트였는데, GC가 이 긴 사슬을 따라가느라 병렬로 나눠 표시하기 어려웠어요. JDK 24부터 `CleanerImpl.CleanableList`는 참조 4,096개씩 담는 **배열 노드**의 리스트가 되어, GC가 배열을 나눠 여러 스레드로 표시할 수 있어요(jdk24u·jdk25u 소스, `NODE_CAPACITY = 4096`).

#### 정리 스레드 셋

| 스레드 | 하는 일 | 우선순위 |
|---|---|---|
| `Reference Handler` | GC가 비운 참조를 각 큐로 옮김. JDK 내부 전용 `jdk.internal.ref.Cleaner`(DirectByteBuffer의 네이티브 메모리 해제)는 **직접 실행** | 10 |
| `Finalizer` | `finalize()` 호출. disabled면 없음 | 8 |
| `Common-Cleaner` | JDK 내부 공용 `java.lang.ref.Cleaner`(파일 디스크립터 `FileCleanable` 등) | 8 |
| `Cleaner-N` | 애플리케이션이 `Cleaner.create()`로 만든 Cleaner마다 하나 | 8 |

DirectByteBuffer의 해제가 Reference Handler에서 바로 실행되는 건, 다이렉트 메모리 한도에 걸렸을 때 `Bits.reserveMemory`가 "대기 중인 참조 처리"를 직접 재촉해 메모리를 빨리 돌려받기 위해서예요(12-08, 16-18).

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | `Object.finalize()` | |
| 1.2 | `java.lang.ref`(팬텀 참조로 직접 정리 패턴 가능) | |
| 9 | `finalize` `@Deprecated`, `java.lang.ref.Cleaner`, `Reference.reachabilityFence`, 팬텀 참조 자동 비움 | |
| 18 | `finalize` 제거 예정(`forRemoval=true`), `--finalization=disabled` | JEP 421 |
| 24 | Cleaner 내부 목록을 배열 노드로(GC 병렬 표시 개선) | jdk24u 소스 |
| 25 | 유연한 생성자 본문 정식 → `super()` 앞 검사로 종료자 등록 자체를 막을 수 있음(실측) | JEP 513 |
| 25 | `java.base`에서 `finalize()` 선언은 `Object`·`Enum`·`ThreadPoolExecutor`(빈 몸체)만(실측) | |

### 🔁 다른 언어로 치면

- **C++**: 소멸자가 범위를 벗어나는 **정확한 순간**에 실행돼요(RAII). 자바의 대응물은 `try-with-resources`이지 `finalize`가 아니에요.
- **C#(.NET)**: 종료자(`~Class()`)가 있고 자바와 똑같은 문제(GC 두 번, 종료자 스레드)가 있어요. 그래서 `IDisposable` + `using`이 주된 정리이고, `Dispose()`에서 `GC.SuppressFinalize(this)`로 종료자를 끄는 "Dispose 패턴"이 정석이에요. 자바의 `close()` + `clean()`과 같은 구조예요.
- **자바스크립트**: `FinalizationRegistry`가 Cleaner와 거의 같아요. 명세가 "콜백이 불린다는 보장이 없다"고 못 박아요.
- **Python**: `__del__`이 참조 카운트가 0이 되는 순간 불려 대개 즉시예요. 하지만 순환 참조에서는 순환 수집기가 처리할 때까지 늦어져요. `weakref.finalize`가 Cleaner와 비슷해요.
- **Go**: `runtime.SetFinalizer`가 있었고, Go 1.24에 `runtime.AddCleanup`이 추가됐어요. 자바가 걸어간 길(finalize → Cleaner)을 그대로 따라갔어요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "Cleaner를 쓰면 정리 시점 문제가 해결된다"
> **사실**: Cleaner가 해결한 건 부활, GC 두 번, 단일 스레드 같은 **구조적** 문제예요. 정리가 GC 뒤에 실행된다는 근본은 같아요. 힙에 여유가 많아 GC가 드물면 Cleaner도 한참 안 돌아요(06-06의 fd 고갈 사고). 그래서 주된 정리는 언제나 `close()`예요.

> [!bug] 🙅 흔한 오해: "메서드가 실행 중인 객체는 회수되지 않는다"
> **사실**: JIT 코드에서는 더 안 쓰는 `this`를 루트에서 빼요(실측 300번 중 182번 실행 중 정리). 명세(JLS 12.6.1)도 "닿을 수 있음"을 "앞으로 실행될 계산이 접근할 수 있음"으로 정의해서, 이 최적화를 허용해요.

> [!bug] 🙅 흔한 오해: "`System.runFinalization()`을 부르면 정리를 강제할 수 있다"
> **사실**: 이 메서드도 JEP 421로 제거 예정이고, "힘써 보겠다"는 요청일 뿐이에요. 대기 중인 것만 처리를 재촉하며, 아직 GC가 발견하지 않은 객체는 손대지 않아요. 정리가 꼭 필요한 시점이 있다면 그건 `close()`를 불러야 하는 시점이에요.

### 🏭 20년차 실무 노트

- **힙 덤프에서 `java.lang.ref.Finalizer`가 수십만 개 보이면** 정리 대기 중인 객체가 쌓인 거예요. `Finalizer` 스레드의 스택(`jstack`)부터 보세요. 대개 어느 라이브러리의 `finalize()`가 잠금이나 I/O에서 멈춰 있어요.
- **JDK 업그레이드 체크리스트에 `--finalization=disabled` 회귀 테스트를 넣어요.** 그리고 JFR의 `jdk.FinalizerStatistics`로 운영 중인 서비스에 `finalize`가 남은 JAR이 무엇인지 목록을 뽑아 두면, 언젠가 기본값이 바뀌는 날 당황하지 않아요.
- **네이티브 자원(JNI, FFM 메모리)을 감싸는 클래스를 직접 만든다면**: 주된 해제는 `close()`, 안전망은 `static` 상태 클래스의 Cleaner, 자원을 쓰는 모든 메서드는 `reachabilityFence`로 감싸기. 이 세 가지가 한 세트예요. FFM API(JDK 22+)의 `Arena`는 이 세트를 대신 해 주니 새 코드라면 그쪽이 먼저예요.

> [!danger] 🔥 실무 사고 — 이미지 처리 서버가 하루에 한 번 멈췄어요
> **증상**: 썸네일 생성 서버의 힙이 몇 시간에 걸쳐 서서히 차다가 전체 GC가 연달아 일어나고 결국 OOM으로 재시작됐어요. 힙 덤프에는 `java.lang.ref.Finalizer` 객체가 80만 개, 그 대상으로 이미지 입력 스트림과 그것이 쥔 버퍼들이 잔뜩 있었어요.
> **원인**: 이미지 디코딩 라이브러리의 스트림 클래스가 `finalize()`에서 임시 파일을 지우고 있었어요(JDK 25에도 `javax.imageio.stream`에 `finalize()`가 남아 있어요, 실측 ⑩). 코드가 스트림을 `close()`하지 않아서 정리가 전부 `Finalizer` 스레드로 넘어갔는데, 임시 파일 삭제가 느린 네트워크 디스크에서 하나에 수 ms씩 걸려 처리 속도가 생성 속도를 못 따라갔어요. 실측 ③과 같은 구조로, 정리를 기다리는 객체 그래프(디코딩 버퍼 포함)가 힙을 채웠어요.
> **해결**: 스트림을 `try-with-resources`로 닫고, 이미지 입출력의 디스크 캐시를 끄거나(`ImageIO.setUseCache(false)`) 로컬 디스크로 옮겼어요. `Finalizer` 수를 모니터링 지표(`getObjectPendingFinalizationCount`)로 추가했어요.
> **교훈**: `finalize`는 내 코드에 없어도 라이브러리에 있을 수 있어요. 닫아야 할 것을 닫지 않으면, 그 정리가 단일 스레드 대기열로 몰려요.

### 🎤 면접 포인트

> [!question]- Q. finalize를 쓰면 안 되는 이유와, 대신 무엇을 써야 하는지 설명해 주세요.
> **답변 뼈대**: finalize는 실행 시점도, 실행 여부도 보장되지 않습니다. 구현 측면에서는 객체 생성 시 등록 비용이 들고, GC가 처음 발견했을 때는 finalize를 부르기 위해 객체 그래프 전체를 살려 두므로 회수에 GC가 두 번 필요합니다. finalize는 단일 Finalizer 스레드가 순서대로 실행하므로 느리면 정리 대기 객체가 힙을 채워 OOM이 나고, 하나가 멈추면 전체가 멈춥니다. finalize 안에서 this를 저장하면 객체가 부활하고, 생성자 검사에 실패한 객체도 finalize가 불릴 수 있어 보안 문제가 됩니다. 그래서 JDK 9에 폐기 예고, JDK 18에 제거 예정이 됐습니다. 대신 AutoCloseable과 try-with-resources로 명시적으로 정리하고, close를 잊는 경우에 대비한 안전망으로 Cleaner를 씁니다. Cleaner는 팬텀 참조 기반이라 객체를 꺼낼 수 없어 부활이 불가능하고, 정리 상태를 별도 객체로 분리하므로 객체 자체는 첫 GC에 회수됩니다. 이때 정리 동작이 원래 객체를 참조하지 않도록 static 클래스로 만들어야 합니다.
> **꼬리 질문** → "Cleaner를 쓰는 클래스에서 reachabilityFence는 왜 필요한가요?" → JIT 컴파일된 코드는 더 이상 쓰이지 않는 this를 GC 루트에서 제외할 수 있어서, 메서드가 네이티브 자원을 쓰는 도중에 객체가 회수되고 Cleaner가 자원을 해제할 수 있습니다. finally에서 reachabilityFence(this)를 호출해 그 지점까지 객체가 도달 가능하도록 보장합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, 리눅스 6.18 x86_64, 2 CPU): `FinalizeCleaner.java`(① 200만 개 세 번: 보통 16\~20 · 빈 finalize 24\~29 · finalize 338\~416 · Cleaner 185\~356 ns/개, GC 시간 5\~7 ms · 5\~9 ms · 0.9\~1.9 s · 0.7\~1.1 s, ② +17 MiB → finalize만 GC 1번 뒤 +17, ③ finalize 839개 만에 OOM(6개 정리) · Cleaner 10초 1,147,879개 · 밀린 정리 1,141,493 · 힙 58 MiB, ④ 1만 개 중 0개 · Finalizer WAITING 우선순위 8, ⑤ 1번만 · 약한 참조 먼저 비워짐, ⑤-2 1,000 vs 0, ⑥ 10,000 vs 0 · +100 MiB, ⑦ 기본 182/300 · C1 300/300 · `-Xint` 0/10 · fence 0, ⑧ 1 → 101 → 1, ⑨ 0번 · 스레드 없음, ⑩ 27,054개 중 37개), JFR `jdk.FinalizerStatistics` 출력, `javap -c`로 `ThreadPoolExecutor.finalize`·`Enum.finalize` 몸체 확인, 퀴즈 2(`1 true 1 false 1`, 기본 세 번 + Serial·Parallel·ZGC, disabled `0 false 0 false 1`)
- ⚙️ HotSpot 소스(jdk25u): `classfile/classFileParser.cpp`(빈 종료자 검사, `is_finalization_enabled`), `interpreter/rewriter.cpp`(`rewrite_Object_init` → `_return_register_finalizer`)
- JDK 소스(jdk25u): `java/lang/ref/Finalizer.java`(우선순위 `MAX_PRIORITY - 2`, 예외 무시), `java/lang/ref/Reference.java`(Reference Handler, `jdk.internal.ref.Cleaner` 직접 실행), `jdk/internal/ref/CleanerImpl.java`(`CleanableList`, `NODE_CAPACITY = 4096` — jdk23u에는 없고 jdk24u부터), `jdk/internal/ref/CleanerFactory.java`(`Common-Cleaner`), `java/io/FileCleanable.java`, `java/nio/Direct-X-Buffer.java.template`
- JEP 421(Deprecate Finalization for Removal), JEP 513(Flexible Constructor Bodies), JLS 12.6(Finalization of Class Instances), `java.lang.ref.Cleaner`·`Reference.reachabilityFence` API 문서
