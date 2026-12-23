---
id: "13-14"
title: ThreadLocal
part: "[[13-00_동시성_기초_지도]]"
level: 3
since: "1.2"
checked_jdk: 25
status: review
prereq: ["[[13-13_스레드_안전_설계_전략]]", "[[13-02_스레드_만들기]]"]
aliases: [ThreadLocal, 스레드 로컬, ThreadLocalMap, InheritableThreadLocal, ScopedValue, 스코프 값, 범위 값, ThreadLocal 메모리 누수, ThreadLocal remove, "0x61c88647", 피보나치 해싱, 약한 참조 키, stale entry, 요청 문맥, MDC, SecurityContextHolder, 스레드 풀 정보 누수, 가상 스레드 ThreadLocal, JEP 506]
tags: [java/concurrency, level/3, interview]
---

# 13-14. ThreadLocal — 스레드마다 따로 든 사물함

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 공유를 없애는 "한정" 전략을 봤어요. 단어 세기는 스레드마다 따로 세서 합치는 게 6배 빨랐고, `ThreadLocal<SimpleDateFormat>`이 가장 빨랐어요(13-13).
> **이 노트**는 그 `ThreadLocal`을 끝까지 파요. 값은 `ThreadLocal`이 아니라 **각 스레드 객체 안의 지도**에 들어 있어요. 이 구조를 모르면 두 가지 사고가 나요. 스레드 풀에서 `remove()`를 빼먹자 익명 요청 1,000개 중 999개가 **이전 사용자로** 보였고, 16 MiB씩 넣은 값이 작업이 끝난 뒤에도 68 MiB 남았어요. `InheritableThreadLocal`은 풀에서 첫 값을 영원히 들고 있었고, 가상 스레드 1만 개에 16 KiB 버퍼를 캐시하자 힙이 179 MiB 늘었어요. 마지막으로 JDK 25에서 정식이 된 대안 `ScopedValue`를 봐요.
> **다음**은 13장을 마치고 동시성 도구 상자로 들어가요: [[14-01_java.util.concurrent_지도|14-01 java.util.concurrent 지도]]
>
> **본편** 약 30분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3 · ⭐ 핵심 노트 · 🎬 애니메이션

## 1. 한 문장으로, 그리고 비유

> **`ThreadLocal`은 같은 변수로 스레드마다 다른 값을 갖게 해 줘요. 값은 각 `Thread` 객체 안의 `ThreadLocalMap`에 `ThreadLocal`을 열쇠로 해서 들어가므로, 스레드가 살아 있는 동안 남아요. 그래서 스레드를 재사용하는 풀에서는 쓴 곳에서 반드시 `remove()`해야 해요.**

> [!tip] 🏭 자바 공장 비유 — 직원마다 사물함
> 공장의 모든 직원(스레드)은 **자기 사물함**(`ThreadLocalMap`)을 하나씩 갖고 있어요. `ThreadLocal`은 사물함 속 **칸 이름표**예요. "작업 도면" 이름표 하나로 모든 직원이 각자 자기 사물함의 "작업 도면" 칸을 열어요. 같은 이름표, 다른 내용물이에요. 다른 직원의 사물함은 열 수 없으니 다툴 일이 없어요.
>
> 문제는 직원이 퇴근하지 않는 공장(스레드 풀)이에요. 오전 손님의 서류를 사물함에 넣고 비우지 않으면, 오후에 다른 손님을 맡은 같은 직원이 그 서류를 꺼내 써요. 큰 짐을 넣어 두면 사물함이 계속 차 있어요. 그래서 **쓴 사람이 비우는 것**(`remove()`)이 규칙이에요.
>
> **비유가 깨지는 지점**: 진짜 이름표를 버리면 칸도 버려지지만, `ThreadLocal`을 버려도 사물함 속 **내용물은 남아요**. 이름표가 떨어진 칸이 될 뿐이고, 언제 치워질지 알 수 없어요(4절).

## 2. 그림으로 먼저

🎬 그림으로 먼저 봐요.

![[13-14_threadlocal.svg]]

> [!note] 🎬 장면 해설
> ① `BUF.get()`은 "현재 스레드의 지도에서 `BUF`라는 열쇠로 찾기"예요. 값은 각 `Thread` 객체 안에 있어요.
> ② 지도는 16칸으로 시작하는 전용 표예요. 열쇠마다 해시가 `0x61c88647`씩 커져 칸이 고르게 흩어져요.
> ③ 열쇠(`ThreadLocal`)를 버리면 약한 참조인 키는 GC가 지우지만, 강한 참조인 값 32 MiB는 남아요.
> ④ 남은 값은 나중에 같은 지도를 쓰다가 그 근처를 지나가거나 표를 키울 때에야 치워져요.
> ⑤ 스레드 풀의 스레드는 죽지 않아서, 이전 요청의 값이 다음 요청에 보여요.
> ⑥ 해결은 `try { set } finally { remove() }`예요.
> ⑦ `InheritableThreadLocal`은 스레드를 만들 때 한 번만 복사돼서 풀에서는 첫 값이 계속 보여요.
> ⑧ 가상 스레드 수만 개에 캐시를 두면 메모리가 그만큼 늘어요. `ScopedValue`가 대안이에요.

## 3. 쓰는 법과 쓰임새

```java
private static final ThreadLocal<StringBuilder> BUF = ThreadLocal.withInitial(StringBuilder::new);

StringBuilder sb = BUF.get();     // 이 스레드의 값 (없으면 withInitial로 만들어 넣음)
BUF.set(new StringBuilder());     // 이 스레드의 값을 바꿈
BUF.remove();                     // 이 스레드의 칸을 지움 → 다음 get()은 다시 초깃값
```

스레드 X, Y, `main`이 같은 `BUF`를 썼더니 각자 `"XXX"`, `"YYY"`, `"mmm"`을 담은 서로 다른 `StringBuilder`를 받았어요(실습 ①). `ThreadLocal` 변수는 보통 **`private static final`로** 둬요. 열쇠는 하나면 충분하고, 값은 어차피 스레드마다 따로니까요.

쓰임새는 크게 두 가지예요.

**① 스레드 안전하지 않은 객체를 스레드마다 하나씩.** 13-13에서 `ThreadLocal<SimpleDateFormat>`이 144 ms로, 부를 때마다 만들기(617 ms)나 공유 후 잠그기보다 빨랐어요. 만들기 비싼 객체를 스레드별로 재사용하는 기법이에요. 다만 요즘은 `DateTimeFormatter`처럼 불변인 대안이 있으면 그쪽이 먼저예요. (`ThreadLocalRandom`은 이름과 달리 `ThreadLocal`을 쓰지 않고, `Thread` 객체 안의 `threadLocalRandomSeed` 같은 필드에 상태를 둬요.)

**② 요청 문맥을 매개변수 없이 전달하기.** 한 요청을 처리하는 동안 여러 계층이 필요로 하는 정보(로그인 사용자, 트랜잭션, 추적 id, 로케일)를 모든 메서드의 매개변수로 넘기는 대신, 요청을 받은 스레드의 `ThreadLocal`에 넣어 두는 거예요. 스프링 시큐리티의 `SecurityContextHolder`, 스프링의 `TransactionSynchronizationManager`, 로깅의 MDC(Mapped Diagnostic Context)가 모두 이 방식이에요. "요청 하나 = 스레드 하나"일 때 잘 맞는 설계예요.

**핵심 정리** — `ThreadLocal`은 `get`·`set`·`remove`와 `withInitial`로 스레드마다 다른 값을 다룬다. 보통 `private static final`. 쓰임새는 ① 스레드 안전하지 않은 객체의 스레드별 재사용, ② 요청 문맥 전달(`SecurityContextHolder`, 트랜잭션, MDC).

## 4. 내부 구조 — 값은 스레드 안에

```java
public class Thread {
    ThreadLocal.ThreadLocalMap threadLocals;            // 이 스레드의 지도
    ThreadLocal.ThreadLocalMap inheritableThreadLocals; // 상속용 지도(6절)
}
// ThreadLocal.get() ≈ Thread.currentThread().threadLocals.getEntry(this).value
```

값은 `ThreadLocal` 객체 안에 있지 않아요. **각 `Thread` 객체의 `threadLocals` 필드**가 가리키는 `ThreadLocalMap`에 있고, `ThreadLocal`은 그 지도의 열쇠예요. 그래서 다른 스레드의 값에는 접근할 방법이 없고(동기화가 필요 없는 이유), 스레드가 끝나 `Thread` 객체가 수거되면 값도 함께 수거돼요.

#### 전용 해시 표

`ThreadLocalMap`은 `HashMap`이 아니라 `ThreadLocal` 전용의 단순한 표예요. 16칸으로 시작하고, 충돌하면 다음 칸으로 가고(선형 탐사), 3분의 2가 차면 정리한 뒤 두 배로 키워요. 열쇠의 해시는 `ThreadLocal`을 만들 때마다 `0x61c88647`씩 커지는데, 리플렉션으로 들여다보니 정말 그랬어요(실습 ②).

```
연달아 만든 ThreadLocal 3개의 해시 차이: 0x61c88647, 0x61c88647
16칸 표에 8개를 넣을 때의 칸 번호(해시 & 15): 6 13 4 11 2 9 0 7
```

8개가 겹치지 않고 표 전체에 흩어졌어요. 이 숫자는 2³²을 황금비로 나눈 값과 관련이 있어서(🔬), 2의 거듭제곱 크기 표에서 연속된 열쇠가 고르게 퍼져요.

#### 약한 키, 강한 값

표의 칸(`Entry`)은 `WeakReference<ThreadLocal<?>>`를 상속해서 **열쇠는 약한 참조**로, 값은 평범한 필드(**강한 참조**)로 들고 있어요. 열쇠를 약하게 든 이유는, 아무도 그 `ThreadLocal`을 참조하지 않으면 GC가 열쇠를 수거할 수 있게 하기 위해서예요. 그런데 값은 어떻게 될까요(실습 ②)?

```
32 MiB를 set한 뒤:           표 길이 16, 살아 있는 항목 1, 키 없는 항목 0
ThreadLocal 참조를 버리고 GC: 키 수거됨? true · 살아 있는 항목 0, 키 없는 항목 1 (값 32.0 MiB 남음) · 힙 34.6 MiB
다른 ThreadLocal로 set·get 한 번 뒤:  키 없는 항목 1 (값 32.0 MiB 남음)
새 ThreadLocal 20개를 더 set한 뒤:   표 길이 64, 키 없는 항목 0 · 힙 1.6 MiB
```

열쇠는 수거됐지만 32 MiB는 **"열쇠 없는 칸"에** 그대로 남았어요. 아무도 꺼낼 수 없는 값이 `Thread → threadLocals → 표 → 칸 → 값`으로 강하게 붙잡혀 있는 거예요. 이 칸은 나중에 같은 지도의 `set`·`get`·`remove`가 그 근처를 지나가거나, 표를 키울 때(`rehash`) 치워져요. 다른 열쇠로 한 번 쓴 정도로는 안 치워졌고, 20개를 더 넣어 표가 64칸으로 커질 때 비로소 치워졌어요. **언제 치워질지 알 수 없다**는 게 핵심이에요.

**핵심 정리** — 값은 각 `Thread`의 `threadLocals`(`ThreadLocalMap`)에 `ThreadLocal`을 열쇠로 들어간다. 표는 16칸·선형 탐사·해시 증가분 `0x61c88647`(8개가 6 13 4 11 2 9 0 7로 퍼짐). 칸은 열쇠를 약하게, 값을 강하게 잡아서, 열쇠를 버려도 값 32 MiB가 남았고 표를 키울 때에야 치워졌다.

## 5. 스레드 풀에서의 두 가지 누수

스레드를 매번 새로 만들면 `ThreadLocal`의 값은 스레드와 함께 사라져요. 하지만 실무의 스레드는 대부분 **풀**에서 재사용돼요(웹 서버의 요청 처리 스레드, `ExecutorService`). 풀의 스레드는 사실상 영원히 살아서, 값을 지우지 않으면 두 가지 일이 생겨요.

#### 정보 누수 — 다음 요청이 이전 요청의 값을 봄

스레드 2개짜리 풀에서 "로그인 요청"(사용자를 `ThreadLocal`에 넣음)과 "익명 요청"(넣지 않고 읽기만 함)을 1,000개씩 번갈아 보냈어요(실습 ③).

| 정리 | 익명 요청 1,000개 중 다른 사용자로 보인 요청 |
|---|---|
| `remove()` 없음 | **999개** (예: `user-4`, `user-2`, `user-6`) |
| `finally`에서 `remove()` | 0개 |

익명 요청이 거의 전부 바로 앞 요청의 사용자로 처리됐어요. 실제 서비스라면 **다른 사람의 권한으로 데이터를 보거나 바꾸는** 보안 사고예요. 로그의 MDC에 남은 추적 id 때문에 엉뚱한 요청의 로그가 섞이는 것도 같은 원인이에요.

#### 메모리 누수 — 값이 스레드 수만큼 계속 남음

스레드 4개짜리 풀에서 작업 40개가 각자 16 MiB 배열을 `static ThreadLocal`에 넣었어요(실습 ④).

| 정리 | 작업이 다 끝난 뒤 남은 힙 | 풀 종료 후 |
|---|---|---|
| `remove()` 없음 | **68.0 MiB** | 0 MiB |
| `finally`에서 `remove()` | 0 MiB | 0 MiB |

작업은 끝났지만 스레드 4개가 각자 마지막 16 MiB를 계속 들고 있었어요. 스레드 수 × 값 크기만큼 메모리가 묶여요. 웹 애플리케이션 서버에서는 더 큰 문제가 생겨요. 값이 애플리케이션의 클래스를 참조하면, 그 애플리케이션을 재배포해도 서버의 스레드가 옛 클래스 로더를 붙잡아 클래스 전체가 수거되지 않아요. 톰캣이 애플리케이션을 내릴 때 "created a ThreadLocal … but failed to remove it" 경고를 남기는 이유예요.

#### 해결 — set한 곳에서 지우기

```java
CURRENT_USER.set(user);
try {
    handle(request);
} finally {
    CURRENT_USER.remove();          // 예외가 나도 반드시
}
```

규칙은 하나예요. **`set`한 코드가 `finally`에서 `remove`한다.** 웹 애플리케이션이라면 서블릿 필터나 인터셉터처럼 요청의 시작과 끝을 감싸는 곳이 그 자리예요. `set(null)`은 칸을 남기니 `remove()`를 쓰세요.

**핵심 정리** — 풀의 스레드는 죽지 않으므로 `remove()`가 없으면 ① 다음 요청이 이전 값을 본다(익명 요청 1,000개 중 999개가 다른 사용자), ② 값이 스레드 수만큼 남는다(68 MiB, 풀 종료 시에야 0). `set`한 곳에서 `try`/`finally`로 `remove()`.

## 6. `InheritableThreadLocal` — 만들 때 한 번만 복사

`InheritableThreadLocal`은 새 스레드를 만들 때 부모 스레드의 값을 복사해 줘요. 요청 스레드가 하위 작업용 스레드를 만들 때 문맥을 넘기려고 쓰는데, 풀과 함께 쓰면 함정이 있어요(실습 ⑤).

```
main = req-1 → 풀의 작업이 본 값 req-1 · 새 스레드가 본 값 req-1
main = req-2 → 풀의 작업이 본 값 req-1 · 새 스레드가 본 값 req-2
main = req-3 → 풀의 작업이 본 값 req-1 · 새 스레드가 본 값 req-3
```

복사는 **`Thread` 생성자에서 한 번** 일어나요. 풀은 첫 작업 때 스레드를 만들었고, 그 스레드는 그때의 `req-1`을 계속 들고 있어요. 작업을 넘길 때마다 복사되는 게 아니에요. 그래서 풀에 작업마다 문맥을 넘기려면 작업을 감싸 직접 복사하거나(`Runnable`을 감싸 `set`/`remove`), 다음 절의 `ScopedValue`와 구조적 동시성을 써야 해요. `Thread.ofVirtual().inheritInheritableThreadLocals(false)`처럼 상속을 끌 수도 있어요.

**핵심 정리** — `InheritableThreadLocal`은 `Thread` 생성 시 부모 값을 한 번 복사한다. 풀에선 첫 작업 때 만든 스레드가 그 값(`req-1`)을 계속 들고 있다. 작업마다 넘기려면 작업을 감싸 직접 복사하거나 `ScopedValue`를.

## 7. 가상 스레드와 `ScopedValue`

#### 가상 스레드에서의 `ThreadLocal`

가상 스레드(→ [[14-15_가상_스레드|14-15 가상 스레드]])도 `ThreadLocal`을 지원해요. 가상 스레드마다 자기 지도를 가져요. 그런데 가상 스레드는 **요청마다 새로 만들고 버리는** 게 정석이라, "스레드마다 한 번 만들어 재사용하는 캐시"라는 ①의 기법이 의미가 없어져요. 재사용은 안 되면서 스레드 수만큼 메모리만 늘어요. 가상 스레드 1만 개가 동시에 살아 있는 동안 측정했어요(실습 ⑦).

| 방식 | 힙 증가 |
|---|---|
| 스레드마다 16 KiB 버퍼를 `ThreadLocal`에 캐시 | **179.3 MiB** |
| 쓸 때 만들고 버리기 | 16.2 MiB |

가상 스레드가 수십만 개로 늘면 이 차이도 그만큼 커져요. 가상 스레드에서는 `ThreadLocal` 캐시를 쓰지 말고, 진짜로 공유할 수 있는 객체(불변 객체, 풀)를 쓰세요.

#### `ScopedValue` — JDK 25의 대안

요청 문맥 전달(②)에는 JDK 25에서 정식이 된 `ScopedValue`(JEP 506)가 더 맞아요(자세히는 → [[14-18_Scoped_Values|14-18 Scoped Values]]).

```java
private static final ScopedValue<User> USER = ScopedValue.newInstance();

ScopedValue.where(USER, alice).run(() -> {
    handle(request);                 // 이 안에서 호출된 어디서든 USER.get() == alice
});
// 여기선 USER.isBound() == false — 범위가 끝나면 자동으로 사라짐
```

| | `ThreadLocal` | `ScopedValue` |
|---|---|---|
| 값 바꾸기 | 언제든 `set` | 못 바꿈(안쪽 범위에서 다시 `where`로 덮을 수만 있음) |
| 수명 | 스레드가 살아 있는 동안 — `remove()`를 잊으면 남음 | `run`·`call`이 끝나면 끝 — 지울 필요 없음 |
| 자식 스레드 | `InheritableThreadLocal`로 생성 시 복사 | 구조적 동시성(`StructuredTaskScope`, JDK 25 미리보기)의 자식 작업이 공유 |
| 읽기 비용(실습 ⑥) | 1.96 ns | **0.11 ns** |

값을 바꿀 수 없고 범위가 코드 블록으로 정해지니, 5절의 두 누수가 구조적으로 생길 수 없어요. 읽기도 빨라요. JIT이 범위 안에서 값이 바뀌지 않는다는 걸 알고 최적화할 수 있어서, 1억 번 읽기에 `ThreadLocal`은 1.96 ns, `ScopedValue`는 0.11 ns였어요. (비교로 `static` 필드는 0.04 ns.)

그래도 `ThreadLocal`이 필요한 곳은 남아요. 값을 **도중에 바꿔야** 하는 경우(트랜잭션 상태 갱신 등), 그리고 기존 라이브러리들이 `ThreadLocal`에 기대고 있는 경우예요.

> [!example]- 🔮 예측해 보기: `ThreadLocal`을 `static`이 아닌 **인스턴스 필드**로 두고, 그 객체를 요청마다 새로 만들면 어떻게 될까? (클릭해서 정답 확인)
> **정답**: 요청마다 새 열쇠가 생겨, 풀 스레드의 지도에 "열쇠 없는 칸"이 계속 쌓여요. 그 값들은 언제 치워질지 알 수 없어요.
> **해설**: 객체가 버려지면 그 안의 `ThreadLocal`(열쇠)도 버려지고, GC가 약한 키를 지워요. 하지만 4절 실습처럼 값은 칸에 남아 있다가, 같은 지도의 다른 접근이 그 근처를 지나가거나 표를 키울 때에야 치워져요. 그 사이 값이 크면 메모리 사용량이 출렁이고, 값이 클래스 로더를 잡고 있으면 누수가 돼요. `ThreadLocal`은 `static final` 하나로 두고 `remove()`로 지우는 게 원칙이에요.

**핵심 정리** — 가상 스레드는 재사용되지 않아 `ThreadLocal` 캐시는 메모리만 늘린다(1만 개 × 16 KiB → 179 MiB). 요청 문맥 전달엔 JDK 25 정식 `ScopedValue`: 바꿀 수 없고, 범위가 끝나면 사라지고, 읽기 0.11 ns(`ThreadLocal` 1.96 ns).

## 8. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 값은 `Thread.threadLocals`(`ThreadLocalMap`)에, `ThreadLocal`은 열쇠 — 보통 `private static final`
> 2. 표: 16칸, 선형 탐사, 해시 증가 `0x61c88647` / 칸은 키를 약하게, 값을 강하게
> 3. 열쇠를 버려도 값은 남음(32 MiB) — 언제 치워질지 모름
> 4. 풀에선 `remove()` 필수: 없으면 익명 요청 999/1,000이 다른 사용자, 값 68 MiB 잔류
> 5. `set`한 곳에서 `try`/`finally`로 `remove()`
> 6. `InheritableThreadLocal`은 스레드 생성 시 한 번 복사 — 풀에선 첫 값이 계속
> 7. 가상 스레드에 캐시 금지(179 MiB) · 문맥 전달은 `ScopedValue`(JDK 25, 0.11 ns)

## 9. ✅ 스스로 설명해 보기

- [ ] `ThreadLocal`의 값이 실제로 어디에 저장되는지 설명할 수 있다
- [ ] 칸이 키를 약한 참조로 잡는 이유와, 그래도 값이 남는 이유를 설명할 수 있다
- [ ] 스레드 풀에서 `remove()`를 빼먹으면 생기는 두 가지 문제를 말할 수 있다
- [ ] `InheritableThreadLocal`이 풀에서 기대대로 동작하지 않는 이유를 설명할 수 있다
- [ ] `ScopedValue`가 `ThreadLocal`과 어떻게 다른지 세 가지 이상 말할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. `ThreadLocal`의 값은 `ThreadLocal` 객체 안의 맵에 스레드별로 저장된다
> B. 스레드가 끝나면 그 스레드의 `ThreadLocal` 값도 수거될 수 있다
> C. `ThreadLocal` 객체를 아무도 참조하지 않으면 그 값도 곧바로 수거된다
> D. 스레드 풀에서 `ThreadLocal`을 쓰면 `finally`에서 `remove()`해야 한다
> E. `ScopedValue`는 `run`이 끝나면 자동으로 바인딩이 사라진다
> **정답**: B, D, E
> **해설**: 값은 각 `Thread` 객체의 `ThreadLocalMap`에 있어요(A는 반대). 스레드가 수거되면 지도와 값도 함께 수거돼요(B). 열쇠는 약한 참조라 수거되지만 값은 칸에 남아요(C, 실습 ②에서 32 MiB 잔류). 풀에선 정보·메모리 누수를 막으려면 `remove()`가 필요해요(D). `ScopedValue`는 범위가 끝나면 `isBound()`가 `false`예요(E).

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> static final ThreadLocal<Integer> TL = ThreadLocal.withInitial(() -> 0);
>
> ExecutorService pool = Executors.newSingleThreadExecutor();
> for (int i = 0; i < 3; i++) pool.submit(() -> TL.set(TL.get() + 1)).get();
> System.out.print(pool.submit(TL::get).get() + " ");
> System.out.print(TL.get() + " ");
> Thread t = new Thread(() -> System.out.print(TL.get() + " "));
> t.start(); t.join();
> pool.submit(TL::remove).get();
> System.out.println(pool.submit(TL::get).get());
> ```
> **정답**: `3 0 0 0`
> **해설**: 풀에는 스레드가 하나뿐이라 작업 세 개가 같은 스레드의 값을 0 → 1 → 2 → 3으로 키워요. 작업이 끝나도 값이 남아 네 번째 작업은 3을 봐요(5절의 누수). `main`과 새 스레드는 자기 지도에 값이 없으니 초깃값 0이에요. `remove()` 뒤에는 풀 스레드도 다시 초깃값 0을 받아요. 세 번 실행해 모두 같았어요.

> [!success] ➡️ 다음 노트
> 13장을 마쳤어요. 14장은 `java.util.concurrent`의 도구 상자를 펼치는 것부터 시작해요. 스레드를 직접 만들고 관리하는 대신 실행기에 맡기는 법도 거기서 봐요: [[14-01_java.util.concurrent_지도|14-01 java.util.concurrent 지도]]

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`0x61c88647`, `set`의 탐사와 정리, `ScopedValue`가 빠른 이유) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/13-14/` (`ThreadLocalDemo.java`, 퀴즈 확인 `quiz/Quiz.java`).

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/13-14
> javac -d out ThreadLocalDemo.java
> java -Dstdout.encoding=UTF-8 --add-opens java.base/java.lang=ALL-UNNAMED -cp out ThreadLocalDemo     # ①~⑦ (약 30초)
> java -Dstdout.encoding=UTF-8 --add-opens java.base/java.lang=ALL-UNNAMED -cp out ThreadLocalDemo 2   # 내부 구조만
> javac -d quiz/qout quiz/Quiz.java && java -cp quiz/qout Quiz
> ```
> (② 내부 구조는 리플렉션으로 `Thread.threadLocals`를 읽어서 `--add-opens`가 필요해요.)
>
> **변형 과제**
> 1. ②에서 "새 `ThreadLocal` 20개" 대신 몇 개를 넣어야 키 없는 칸이 치워지는지 찾아 보세요. 표 크기 16의 3분의 2(10)와 관련이 있나요?
> 2. ③의 풀을 `Executors.newVirtualThreadPerTaskExecutor()`로 바꾸면 `remove()` 없이도 누수가 생기나요? 왜 그럴까요?
> 3. ⑤를 "작업을 감싸 문맥을 복사하는" 방식으로 고쳐 보세요: 제출 시점의 값을 읽어 두었다가, 작업 시작 때 `set`하고 끝에 `remove`하는 `Runnable` 래퍼를 만들어 보세요.
> 4. ⑥에서 `ScopedValue.where`를 안쪽에서 한 번 더 써서 값을 덮어쓴 뒤, 안쪽 범위가 끝나면 바깥 값으로 돌아오는지 확인해 보세요.

### 🔬 내부 동작

#### `0x61c88647`의 정체

황금비 φ ≈ 1.618에 대해 2³² / φ ≈ 2,654,435,769 = `0x9E3779B9`예요. `0x9E3779B9 + 0x61C88647 = 0x1_0000_0000`이니, `0x61c88647`은 `-0x9E3779B9`(32비트에서)와 같아요. 이렇게 황금비에서 나온 값을 계속 더하면 그 하위 비트들이 2의 거듭제곱 크기 표에 거의 균일하게 퍼지는 성질이 있어요(피보나치 해싱). 16칸 표에 8개가 `6 13 4 11 2 9 0 7`로 한 번도 겹치지 않고 들어간 게 그 결과예요. 덕분에 선형 탐사를 써도 충돌이 드물어요.

#### `set`의 탐사와 정리

JDK 25 `ThreadLocal.ThreadLocalMap.set`의 흐름을 줄이면 이래요.

1. `i = key.threadLocalHashCode & (len - 1)`에서 시작해 칸을 하나씩 봐요(선형 탐사).
2. 같은 열쇠를 만나면 값을 바꾸고 끝.
3. **열쇠 없는 칸**(키가 수거된 칸)을 만나면 `replaceStaleEntry`로 그 자리를 재사용하면서 주변의 열쇠 없는 칸도 치워요.
4. 빈 칸을 만나면 새 칸을 넣고, `cleanSomeSlots(i, size)`로 log₂(크기)개 정도의 칸만 훑어 열쇠 없는 칸을 찾아 치워요.
5. 아무것도 못 치웠고 크기가 문턱(길이의 2/3)을 넘으면 `rehash()`: 표 전체에서 열쇠 없는 칸을 치우고(`expungeStaleEntries`), 그래도 문턱의 3/4 이상이면 두 배로 키워요.

`get`도 탐사 중에 열쇠 없는 칸을 만나면 `expungeStaleEntry`로 치워요. 즉 정리는 **"그 근처를 지나갈 때"와 "표가 꽉 찰 때"만** 일어나요. 실습 ②에서 다른 열쇠로 `set`·`get` 한 번은 열쇠 없는 칸(6번)을 지나가지 않아 그대로였고, 20개를 더 넣어 `rehash`가 일어나자 치워졌어요. 별도의 청소 스레드나 `ReferenceQueue`를 쓰지 않는 건, `ThreadLocal`이 매우 자주 불리는 경로라 오버헤드를 최소로 하려는 설계예요.

#### `ScopedValue`가 빠른 이유

`ThreadLocal.get()`은 매번 현재 스레드의 지도를 찾아 해시로 탐사해야 하고, 다른 스레드나 같은 스레드의 `set`으로 값이 바뀔 수 있으니 JIT이 결과를 재사용하기 어려워요. `ScopedValue`는 값을 **바꿀 수 없고** 범위가 정해져 있어서, 한 범위 안에서 같은 `ScopedValue`의 `get()`은 늘 같은 값이에요. 구현도 스레드마다 작은 캐시를 두어 최근에 읽은 값을 빠르게 찾고, JIT은 반복문 안의 `get()`을 밖으로 끌어낼 수 있어요. 실습 ⑥의 0.11 ns가 그 결과예요. 바인딩은 스레드의 "범위 스택"에 쌓였다가 `run`이 끝나면 빠지니, 지울 필요가 없어요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.2 | `ThreadLocal`, `InheritableThreadLocal` | |
| 5 | 제네릭 `ThreadLocal<T>`, `remove()` | |
| 7 | `ThreadLocalRandom` (`ThreadLocal`이 아닌 `Thread`의 필드 사용) | JSR-166y |
| 8 | `ThreadLocal.withInitial(Supplier)` | |
| 21 | 가상 스레드 정식 — 가상 스레드도 `ThreadLocal` 지원, `Thread.Builder.inheritInheritableThreadLocals` | JEP 444 |
| 25 | `ScopedValue` 정식 | JEP 506 |
| 25 | 구조적 동시성(`StructuredTaskScope`) 다섯 번째 미리보기 — 자식 작업이 `ScopedValue` 바인딩을 공유 | JEP 505 |

### 🔁 다른 언어로 치면

- **C/C++**: `thread_local` 저장 클래스(C11 `_Thread_local`, C++11 `thread_local`)가 컴파일러·운영체제 수준의 스레드 지역 변수예요. 자바처럼 맵을 찾지 않아 빠르지만, 스레드 풀에서 값이 남는 문제는 같아요.
- **Python**: `threading.local()`이 `ThreadLocal`에 해당해요. 비동기 코드(`asyncio`)에서는 한 스레드가 여러 작업을 돌리니 `contextvars.ContextVar`를 써요. 자바의 `ScopedValue`와 비슷한 고민이에요.
- **Go**: 고루틴 지역 저장소가 **일부러 없어요.** 요청 문맥은 `context.Context`를 첫 매개변수로 명시적으로 넘기는 게 관례예요.
- **.NET**: `ThreadLocal<T>`·`[ThreadStatic]`이 있고, `async`/`await`을 넘어 흐르는 문맥은 `AsyncLocal<T>`를 써요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "키가 약한 참조라서 `ThreadLocal`은 메모리 누수가 안 생긴다"
> **사실**: 약한 건 키뿐이고 값은 강하게 잡혀 있어요. 열쇠를 버려도 32 MiB가 남았고(실습 ②), `static` 열쇠라면 키조차 수거되지 않아 스레드가 사는 동안 값이 남아요(실습 ④, 68 MiB).

> [!bug] 🙅 흔한 오해: "요청이 끝나면 `ThreadLocal` 값도 사라진다"
> **사실**: `ThreadLocal`의 수명은 요청이 아니라 **스레드**예요. 풀의 스레드에서는 다음 요청까지 남아, 익명 요청 1,000개 중 999개가 이전 사용자로 보였어요(실습 ③).

> [!bug] 🙅 흔한 오해: "`InheritableThreadLocal`을 쓰면 풀에 넘긴 작업에도 문맥이 전달된다"
> **사실**: 복사는 스레드를 **만들 때** 한 번이에요. 풀은 스레드를 재사용하니 첫 작업 때의 값이 계속 보여요(실습 ⑤).

### 🏭 20년차 실무 노트

- **`ThreadLocal`을 직접 `set`하는 코드는 반드시 `finally`의 `remove()`와 한 쌍으로.** 코드 리뷰에서 `set`만 있고 `remove`가 없으면 거의 확실한 버그예요. 가능하면 `set`·`remove`를 감싼 헬퍼(`withUser(user, () -> …)`)로만 쓰게 하세요. 그 모양이 바로 `ScopedValue`의 API예요.
- **비동기로 넘어가는 순간 `ThreadLocal`은 끊겨요.** `CompletableFuture.supplyAsync`, `@Async`, 리액티브 스트림, 메시지 리스너로 넘어가면 다른 스레드에서 돌아서 보안 문맥·MDC·트랜잭션이 없어요. 프레임워크가 제공하는 문맥 전파 도구(작업 래퍼, `TaskDecorator` 등)를 쓰거나 문맥을 명시적으로 넘기세요.
- **가상 스레드로 옮길 때 `ThreadLocal` 캐시를 찾아 없애세요.** "스레드마다 하나씩 만들어 재사용"하던 버퍼·포매터·연결 캐시는 가상 스레드에서 스레드 수만큼 불어나요. 불변 객체로 바꾸거나, 진짜 객체 풀을 쓰세요.
- **새 코드의 요청 문맥은 `ScopedValue`를 검토하세요(JDK 25+).** 값을 바꿀 필요가 없는 문맥(인증 주체, 추적 id, 테넌트)은 대부분 `ScopedValue`로 표현돼요. 누수가 구조적으로 불가능해져요.

> [!danger] 🔥 실무 사고 — "다른 회사의 데이터가 가끔 보였어요"
> **증상**: 여러 회사(테넌트)가 함께 쓰는 SaaS에서, 한 고객이 대시보드에서 다른 회사의 주문 몇 건을 봤다고 신고했어요. 재현은 되지 않았고, 로그상 그 요청의 테넌트 id는 다른 회사였어요.
> **원인**: 인증 필터가 요청마다 `TenantContext.set(tenantId)`를 했지만 `remove()`는 정상 응답 경로의 마지막 줄에만 있었어요. 예외로 끝난 요청은 `remove()`를 건너뛰었고, 그 스레드가 다음에 받은 요청 중 테넌트 헤더가 없는 내부 API 호출(헬스 체크용 집계 등)이 이전 테넌트로 처리됐어요(실습 ③과 같은 구조). 그 결과가 캐시에 들어가 다른 고객에게 보였어요.
> **해결**: `set`과 `remove`를 `try`/`finally`로 묶은 필터로 바꾸고, 테넌트가 없는 요청은 `TenantContext.get()`이 `null`이면 예외를 던지게 했어요. 요청 시작 시 이전 값이 남아 있으면 경보를 보내는 점검도 넣었어요.
> **교훈**: `ThreadLocal`의 정리는 "정상 경로의 끝"이 아니라 `finally`예요. 풀의 스레드에서는 지우지 않은 값이 곧 다음 사람의 값이에요.

### 🎤 면접 포인트

> [!question]- Q. `ThreadLocal`은 어떻게 동작하고, 사용할 때 주의할 점은 무엇인가요?
> **답변 뼈대**: `ThreadLocal`은 같은 변수로 스레드마다 다른 값을 갖게 합니다. 값은 `ThreadLocal` 객체가 아니라 각 `Thread` 객체가 가진 `ThreadLocalMap`에 `ThreadLocal`을 키로 해서 저장되기 때문에, 다른 스레드와 공유되지 않아 동기화가 필요 없습니다. 이 맵의 엔트리는 키를 약한 참조로, 값을 강한 참조로 잡고 있어서, `ThreadLocal`을 버려도 값은 남을 수 있고 언제 정리될지 알 수 없습니다. 가장 중요한 주의점은 스레드 풀입니다. 풀의 스레드는 재사용되므로 `remove()`를 하지 않으면 이전 요청의 값이 다음 요청에 보이는 정보 누수가 생기고, 큰 값은 스레드 수만큼 메모리에 남습니다. 실험에서 `remove()` 없이 익명 요청 1,000개 중 999개가 이전 사용자로 보였습니다. 그래서 `set`한 곳에서 `try`/`finally`로 반드시 `remove()`합니다.
> **꼬리 질문** → "가상 스레드 시대에도 `ThreadLocal`을 쓰나요?" → 쓸 수는 있지만 용도를 가려야 합니다. 가상 스레드는 작업마다 새로 만들기 때문에 스레드별 캐시로 쓰면 재사용은 안 되고 메모리만 늘어납니다. 1만 개의 가상 스레드에 16 KiB씩 캐시하자 179 MiB가 늘었습니다. 요청 문맥 전달에는 JDK 25에서 정식이 된 `ScopedValue`가 적합합니다. 값을 바꿀 수 없고, 정해진 범위가 끝나면 자동으로 사라지며, 읽기도 더 빠릅니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, 리눅스 6.18, 2코어, 최대 힙 1,496 MiB): `ThreadLocalDemo.java`(① 세 스레드, ② 리플렉션으로 `Thread.threadLocals` 관찰, ③ 2,000개 작업 × 2, ④ 40개 작업 × 2, ⑤ 요청 id 3개, ⑥ 1억 번 × 5회, ⑦ 가상 스레드 1만 개 × 2), 퀴즈 2(`3 0 0 0`, 세 번)
- JDK 25 소스: `java/lang/ThreadLocal.java`(`HASH_INCREMENT = 0x61c88647`, `Entry extends WeakReference<ThreadLocal<?>>`, `INITIAL_CAPACITY = 16`, `setThreshold`의 2/3, `set`·`replaceStaleEntry`·`cleanSomeSlots`·`rehash`), `java/lang/Thread.java`(`threadLocals`, `inheritableThreadLocals`의 `createInheritedMap`, `threadLocalRandomSeed`)
- API 문서: `java.lang.ThreadLocal`, `java.lang.InheritableThreadLocal`, `java.lang.ScopedValue`, `java.lang.Thread.Builder`(`inheritInheritableThreadLocals`)
- JEP 444(가상 스레드), JEP 506(Scoped Values, JDK 25), JEP 505(Structured Concurrency, 다섯 번째 미리보기)
- Brian Goetz 외, 『Java Concurrency in Practice』 3.3.3(`ThreadLocal`)
