---
id: "14-18"
title: Scoped Values
part: "[[14-00_동시성_심화_지도]]"
level: 3
since: "25"
checked_jdk: 25
status: review
prereq: ["[[13-14_ThreadLocal]]", "[[14-17_구조적_동시성]]"]
aliases: [ScopedValue, 스코프 값, 범위 값, Scoped Values, ScopedValue.where, Carrier, CallableOp, isBound, orElse, orElseThrow, 다시 묶기, rebinding, 요청 문맥, request context, ThreadLocal 대안, java.lang.ScopedValue.cacheSize, JEP 506, JEP 429, JEP 446]
tags: [java/concurrency, java/modern, level/3, interview]
---

# 14-18. Scoped Values — 블록이 끝나면 사라지는 문맥

> [!abstract] 🧭 이 노트의 자리
> **앞에서** `ThreadLocal`은 `remove()`를 잊으면 다른 사용자의 정보가 새고, 가상 스레드마다 캐시를 두면 메모리가 늘었어요(13-14). 구조적 동시성의 하위 작업은 부모의 `ScopedValue`를 그대로 봤고요(14-17).
> **이 노트**는 JDK 25에서 정식이 된 `ScopedValue`를 끝까지 봐요. 값을 **코드 블록에 묶고**, 그 블록 안에서 호출되는 어디서든 읽고, 블록이 끝나면 저절로 사라져요. 바꿀 수 없고 지울 필요도 없어요. 요청 1천만 번을 흉내 내니 묶고 풀기 비용은 `ThreadLocal`의 `set`/`remove`와 비슷했고(47.9 vs 40.2 ns), 문맥 값 10개를 자식 가상 스레드 2만 개에 물려줄 때는 `InheritableThreadLocal`보다 자식 하나당 818바이트 덜 썼어요. 대신 한 범위에 값을 16개 넘게 묶으면 읽기가 3 ns에서 20 ns 이상으로 느려졌어요.
> **다음**은 데이터가 흘러오는 속도를 받는 쪽이 조절하는 방법이에요: [[14-19_리액티브_스트림과_Flow_API|14-19 리액티브 스트림과 Flow API]]
>
> **본편** 약 25분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3

## 1. 한 문장으로, 그리고 비유

> **`ScopedValue`는 값을 코드 블록(범위)에 묶어서, 그 블록에서 직접·간접으로 호출되는 모든 코드가 매개변수 없이 읽을 수 있게 하는 변수예요. `ScopedValue.where(KEY, 값).run(…)`으로 묶고 `KEY.get()`으로 읽으며, 블록이 끝나면 묶음은 자동으로 사라져요. 값을 바꿀 수 없어(안쪽 범위에서 다시 묶을 수만 있음) 흐름을 추적하기 쉽고, 구조적 동시성의 하위 작업에게는 복사 없이 물려줄 수 있어요.**

> [!tip] 🏭 자바 공장 비유 — 작업 지시서에 찍힌 도장
> 13-14의 `ThreadLocal`은 **작업자 개인 사물함**이었어요. 작업자가 일을 시작할 때 사물함에 "이번 주문 고객: alice"라는 쪽지를 넣고, 끝나면 빼야 해요. 깜빡하면 다음 일에서 그 쪽지를 보고 엉뚱한 고객의 일을 해요.
> `ScopedValue`는 **작업 지시서에 찍힌 도장**이에요. 반장이 지시서에 "고객: alice" 도장을 찍어 내려보내면, 그 지시서를 따라 하는 모든 공정에서 도장을 볼 수 있어요. 지시서가 끝나면 도장도 함께 사라지니 지울 일이 없어요. 도장은 고칠 수 없고, 하위 공정에서 다른 도장이 필요하면 **그 공정만을 위한 새 지시서**에 덮어 찍어요. 그 공정이 끝나면 원래 도장이 다시 보여요.
>
> **비유가 깨지는 지점**: 도장은 지시서를 **따라가는** 공정에만 보여요. 지시서와 상관없이 공용 인력 사무소(일반 `ExecutorService`)에 맡긴 일이나, 반장이 따로 불러온 새 작업자(새 `Thread`)에게는 보이지 않아요(5절). 지시서의 수명을 보장하는 작업 조(`StructuredTaskScope`)의 조원만 도장을 함께 봐요.

## 2. 왜 필요한가 — `ThreadLocal`의 세 가지 짐

"이 요청의 사용자", "추적 ID", "트랜잭션"처럼 **호출 사슬 전체가 알아야 하지만 매개변수로 넘기기 번거로운** 값이 있어요. 지금까지는 `ThreadLocal`이 그 일을 했는데, 세 가지 짐이 있었어요(13-14).

1. **아무 때나 바꿀 수 있어요.** 어느 깊은 곳에서 `set`했는지 알 수 없어 흐름을 추적하기 어려워요.
2. **지워야 해요.** `remove()`를 잊으면 스레드 풀에서 다음 요청에 새요(13-14 실측: 1,000개 중 999개가 이전 사용자로).
3. **물려주기가 비싸요.** `InheritableThreadLocal`은 자식 스레드를 만들 때마다 지도를 통째로 복사해요. 가상 스레드를 수만 개 만드는 시대에는 그 복사가 쌓여요.

`ScopedValue`는 이 셋을 구조로 막아요. 바꿀 수 없고(`set` 메서드가 아예 없어요), 범위가 끝나면 사라지고, 하위 작업에는 포인터 하나만 넘겨요.

**핵심 정리** — `ThreadLocal`의 짐: 아무 때나 바뀜, 지워야 함, 물려주기가 비쌈. `ScopedValue`는 바꿀 수 없고, 자동으로 사라지고, 물려주기가 싸다.

## 3. 쓰는 법

```java
static final ScopedValue<User> USER = ScopedValue.newInstance();     // 보통 static final 하나

// 묶고 실행
ScopedValue.where(USER, alice).run(() -> handle(request));           // 결과 없음
Order o = ScopedValue.where(USER, alice).call(() -> placeOrder());   // 결과 있음 (예외도 그대로 던짐)

// 여러 개를 한 번에
ScopedValue.where(USER, alice).where(TRACE, "t-1").run(…);

// 읽기 — 범위 안의 어디서든 (매개변수 없이)
User u = USER.get();                  // 안 묶여 있으면 NoSuchElementException
boolean b = USER.isBound();
User g = USER.orElse(GUEST);          // JDK 25: null은 못 넘김(NullPointerException)
User x = USER.orElseThrow(() -> new AccessDeniedException());
```

```
범위 밖: isBound=false · orElse("손님")=손님
범위 밖 get() → NoSuchElementException
orElse(null) → NullPointerException (JDK 25)
where(USER, alice).where(TRACE, t-1).call(50단계 깊은 호출에서 get) → alice/t-1
call이 끝난 뒤: isBound=false
범위 안에서 예외 → 그대로 밖으로: 요청 처리 실패 · 그 뒤 isBound=false
```

50단계 깊은 호출에서도 매개변수 없이 값을 읽었고, `call`이 끝나자 묶음은 사라졌어요. 범위 안에서 예외가 나도 마찬가지예요(실습 ①). `try`/`finally`로 `remove()`를 챙길 필요가 없어요. `where`가 돌려주는 `ScopedValue.Carrier`는 "묶을 값들의 묶음"이라 변수에 담아 두고 여러 번 `run`할 수도 있어요.

**핵심 정리** — `static final ScopedValue` 하나 → `where(KEY, 값).run/call(…)` → 범위 안 어디서든 `KEY.get()`. 끝나면(예외로 끝나도) 자동으로 사라짐. `orElse(null)`은 JDK 25에서 NPE.

## 4. 바꾸기는 없고, 다시 묶기만

```java
ScopedValue.where(USER, alice).run(() -> {
    USER.get();                                          // alice
    ScopedValue.where(USER, admin).run(() -> USER.get());   // admin — 이 안쪽에서만
    USER.get();                                          // 다시 alice
});
```

```
바깥 alice → 안쪽 admin(대행) → 다시 바깥 alice (안쪽이 끝나면 자동으로 원래 값)
ScopedValue에 set 메서드가 있나? false
```

`ScopedValue`에는 `set`이 없어요(실습 ②). 값이 달라져야 하면 **안쪽 범위에서 다시 묶어요**(rebinding). 안쪽이 끝나면 바깥의 값이 그대로 돌아와요. 그래서 "지금 이 값은 어디서 왔나"를 코드 구조(어느 `where` 블록 안인가)만 보고 알 수 있어요. 관리자가 다른 사용자를 대신해 작업하는 "대행" 같은 기능을 이렇게 안전하게 표현해요.

단, 바꿀 수 없는 건 **묶음**이지 묶은 **객체**가 아니에요. 묶은 객체가 바뀌는 객체라면 내용은 바꿀 수 있어요.

```
하위 작업 5개가 각 2번 DB 호출 → ctx.dbCalls = 10 (스레드 안전한 객체여야 해요)
```

요청 문맥 객체 안의 `AtomicInteger`로 DB 호출 수를 셌어요(실습 ⑦). 하위 작업들이 같은 객체를 함께 보니, 그 객체는 스레드 안전해야 해요. 가능하면 문맥은 불변 `record`로 두고, 바뀌어야 하는 부분만 이렇게 명시적인 스레드 안전 객체로 두세요.

**핵심 정리** — `set`은 없다. 안쪽 범위에서 다시 묶으면 그 안에서만 다른 값, 끝나면 원래 값. 묶음은 불변이지만 묶은 객체의 내용은 바꿀 수 있으니 그 객체는 스레드 안전하게.

## 5. 누가 값을 보나 — 물려주기

`USER`를 alice로 묶은 범위 **안에서** 여러 방식으로 스레드를 띄웠어요(실습 ③).

```
새 플랫폼 스레드: 안 보임 · 새 가상 스레드: 안 보임 · 실행기: 안 보임 · StructuredTaskScope.fork: alice
```

`ScopedValue`는 **구조적 동시성의 하위 작업에게만** 물려줘요. 새 `Thread`나 `ExecutorService`에 맡긴 작업은 범위가 끝난 뒤에도 살아 있을 수 있어서, 묶음이 "범위 안에서만"이라는 약속을 지킬 수 없으니까요. `StructuredTaskScope`는 하위 작업이 범위보다 먼저 끝남을 보장하니 안전하게 물려줘요(14-17). 실행기에 문맥을 넘겨야 한다면, 작업을 제출할 때 값을 읽어 작업 안에서 다시 `where`로 묶으세요.

```java
User u = USER.get();
executor.submit(() -> ScopedValue.where(USER, u).run(() -> work()));
```

#### 물려줄 때의 비용

부모가 문맥 값 10개(각 64바이트)를 가진 채 자식 가상 스레드 2만 개를 띄우고, 자식들이 기다리는 동안의 힙을 쟀어요(실습 ⑥).

| 방식 | 힙 | 자식 하나당 |
|---|---|---|
| `InheritableThreadLocal` 10개 | 43.1 MiB | 2,258 바이트 |
| `ScopedValue` 10개 + `fork` | 27.5 MiB | **1,440 바이트** |

둘 다 가상 스레드 자체의 비용(약 1 KiB, 14-15)이 들어 있고, 차이(약 818바이트)가 물려주는 방식의 비용이에요. `InheritableThreadLocal`은 자식을 만들 때 부모의 `ThreadLocal` 지도를 **복사**해요. `ScopedValue`는 부모의 묶음 목록(`Snapshot`)을 **가리키는 포인터** 하나만 넘겨요. JDK 소스 주석도 "본질적으로 포인터 하나를 복사하는 것 이상이 아니다"라고 적어요.

**핵심 정리** — 값을 보는 건 범위 안의 코드와 `StructuredTaskScope`의 하위 작업뿐(새 스레드·실행기는 못 봄). 실행기엔 값을 읽어 작업 안에서 다시 묶기. 물려주기는 포인터 복사라 `InheritableThreadLocal`보다 자식당 818바이트 적었다.

## 6. 성능 — 묶기, 읽기, 그리고 16이라는 숫자

#### 묶고 풀기

```
요청 1천만 번 흉내: 문맥 묶고 → 안에서 10번 읽고 → 풀기
ScopedValue.where(…).run(…)        요청 1번당 47.9 ns
ThreadLocal set → run → remove     요청 1번당 40.2 ns
```

요청 하나에 수십 나노초로 둘 다 무시할 만해요(실습 ④). 읽기 자체는 13-14에서 잰 대로 `ScopedValue`가 더 빨랐어요(반복문 안의 단일 읽기 0.11 ns vs 1.96 ns). JIT이 범위 안에서는 값이 바뀌지 않는다는 걸 알고 읽기를 반복문 밖으로 끌어낼 수 있어서예요.

#### 값이 많아지면

한 범위에 `ScopedValue`를 여러 개 묶고 돌아가며 읽었어요(실습 ⑤, 읽기 1번당).

| 묶은 값 수 | 1 | 8 | 16 | 32 | 64 |
|---|---|---|---|---|---|
| 읽기 | 3.17 ns | 3.38 ns | **20.11 ns** | 47.27 ns | 86.94 ns |

`ScopedValue`는 스레드마다 **작은 캐시**(기본 16칸)를 둬요. 묶음 목록을 거슬러 올라가며 찾은 값을 캐시에 넣어 두고 다음엔 바로 꺼내요. 값이 캐시 칸 수에 가까워지면 칸끼리 부딪쳐 캐시에서 밀려나고, 그때마다 목록을 다시 훑으니 느려져요. 그래서 JDK 문서도 "묶는 `ScopedValue`의 수를 줄이라, 여러 값을 넘겨야 하면 `record`로 묶어 `ScopedValue` 하나에 담으라"고 권해요. 캐시 크기는 `-Djava.lang.ScopedValue.cacheSize=N`(2~16, 2의 거듭제곱)으로 바꿀 수 있어요.

**핵심 정리** — 묶고 풀기는 `ThreadLocal`과 비슷(47.9 vs 40.2 ns), 읽기는 더 빠름. 스레드별 캐시가 16칸이라 값이 16개쯤부터 읽기가 6배 이상 느려짐 → 문맥은 `record` 하나로 묶어 `ScopedValue` 하나에.

> [!example]- 🔮 예측해 보기: 웹 프레임워크의 "현재 사용자"를 `ThreadLocal`에서 `ScopedValue`로 옮기려 해요. 요청 처리 중간에 로그인을 처리해 **같은 요청 안에서** 사용자가 바뀌는 코드가 있다면 어떻게 될까요? (클릭해서 정답 확인)
> **정답**: 그대로는 옮길 수 없어요. `ScopedValue`에는 `set`이 없어서, 범위 중간에 값을 바꿀 수 없어요.
> **해설**: 두 가지 길이 있어요. ① 로그인 이후의 처리를 **안쪽 범위**로 감싸 `ScopedValue.where(USER, 로그인한사용자).run(…)`으로 다시 묶어요. 구조가 "로그인 전 / 로그인 후"로 분명해져요. ② 정말로 같은 범위 안에서 계속 바뀌는 상태라면, `ScopedValue`에는 바뀌는 객체(예: `AtomicReference<User>`를 품은 문맥 객체)를 묶고 그 내용을 바꿔요. 다만 이건 `ThreadLocal`의 "아무 데서나 바뀜" 문제를 다시 들여오는 셈이라, 꼭 필요한 곳에만 쓰세요. 트랜잭션 상태처럼 도중에 계속 바뀌는 것이 `ThreadLocal`이 여전히 맞는 대표적인 경우예요(13-14).

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `ScopedValue` = 블록에 묶는 변수: `where(KEY, 값).run/call(…)` → 안에서 `KEY.get()` → 끝나면 사라짐
> 2. `set` 없음, 안쪽 범위에서 다시 묶기만 — 끝나면 원래 값
> 3. 묶음은 불변, 묶은 객체 내용은 바뀔 수 있음 → 스레드 안전하게
> 4. 물려주기는 `StructuredTaskScope` 하위 작업에게만(새 스레드·실행기는 못 봄), 포인터 복사라 쌈
> 5. 묶고 풀기 ≈ `ThreadLocal`, 읽기는 더 빠름, 값이 16개쯤부터 캐시 밀림 → `record` 하나로
> 6. JDK 25 정식(JEP 506), `orElse(null)`은 NPE
> 7. 도중에 바뀌어야 하는 상태(트랜잭션 등)는 여전히 `ThreadLocal`

## 8. ✅ 스스로 설명해 보기

- [ ] `ScopedValue`로 요청 문맥을 묶고 읽는 코드를 쓸 수 있다
- [ ] `ThreadLocal`과 비교해 `ScopedValue`가 막아 주는 문제 세 가지를 말할 수 있다
- [ ] "다시 묶기"가 무엇이고, 값을 바꾸는 것과 무엇이 다른지 설명할 수 있다
- [ ] 어떤 스레드가 묶은 값을 보고 어떤 스레드는 못 보는지, 그 이유와 함께 말할 수 있다
- [ ] 문맥 값이 많을 때 왜 `record` 하나로 묶어야 하는지 설명할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (JDK 25) (클릭해서 정답 확인)
> A. 범위 안에서 예외가 나면 묶음이 남아 있으므로 `finally`에서 지워야 한다
> B. 범위 안에서 만든 새 가상 스레드는 바깥에서 묶은 `ScopedValue`를 볼 수 있다
> C. `StructuredTaskScope`의 하위 작업은 범위를 연 스레드의 `ScopedValue` 묶음을 볼 수 있다
> D. 안쪽 범위에서 다시 묶은 값은 안쪽이 끝나면 바깥 값으로 돌아온다
> E. 문맥 값이 20개라면 `ScopedValue` 20개를 따로 묶는 게 가장 빠르다
> **정답**: C, D
> **해설**: 예외로 끝나도 묶음은 사라져요(A, 실측 `isBound=false`). 새 스레드는 못 봐요(B, "안 보임"). 구조적 동시성의 하위 작업만 물려받아요(C, alice). 다시 묶기는 그 범위 안에서만이에요(D). 16개쯤부터 캐시에서 밀려 느려지니 `record` 하나로 묶으세요(E).

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> static final ScopedValue<String> USER = ScopedValue.newInstance();
> static final ScopedValue<Integer> LEVEL = ScopedValue.newInstance();
>
> String r = ScopedValue.where(USER, "alice").where(LEVEL, 1).call(() -> {
>     String inner = ScopedValue.where(LEVEL, 2).call(() -> USER.get() + LEVEL.get());
>     return inner + " " + USER.get() + LEVEL.get();
> });
> String npe;
> try { USER.orElse(null); npe = "ok"; } catch (NullPointerException e) { npe = "NPE"; }
> System.out.println(r + " " + USER.isBound() + " " + LEVEL.orElse(0) + " " + npe);
> ```
> **정답**: `alice2 alice1 false 0 NPE`
> **해설**: 안쪽 범위에서 `LEVEL`만 2로 다시 묶었으니 `USER`는 그대로 alice, `LEVEL`은 2예요. 안쪽이 끝나면 `LEVEL`은 다시 1이에요. 바깥 `call`이 끝난 뒤에는 둘 다 묶여 있지 않아 `isBound()`는 `false`, `orElse(0)`은 0이에요. JDK 25에서 `orElse(null)`은 `NullPointerException`이에요. 세 번 실행해 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[14-19_리액티브_스트림과_Flow_API|14-19 리액티브 스트림과 Flow API]] — 데이터를 보내는 쪽이 받는 쪽보다 빠를 때, 받는 쪽이 "몇 개까지 보내라"고 요청하는 역압(backpressure)의 표준 인터페이스를 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`Snapshot` 목록, 스레드별 캐시, 가상 스레드에서의 캐시) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/14-18/` (`ScopedDemo.java`, 퀴즈 확인 `quiz/Quiz.java`).

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/14-18
> javac --release 25 --enable-preview -d out ScopedDemo.java          # ③⑥⑦이 StructuredTaskScope(미리보기)를 써요
> java -Dstdout.encoding=UTF-8 --enable-preview -cp out ScopedDemo    # ①~⑦ (약 30초)
> javac -d quiz/qout quiz/Quiz.java && java -cp quiz/qout Quiz        # 퀴즈는 미리보기 없이
> ```
> **변형 과제**
> 1. ⑤를 `-Djava.lang.ScopedValue.cacheSize=4`로 돌려 보세요. 몇 개부터 느려지나요?
> 2. 실행기에 문맥을 넘기는 감싸기 메서드 `static Runnable withContext(Runnable r)`를 만들어 보세요. 제출하는 순간의 `USER`를 읽어 작업 안에서 다시 묶으면 돼요.
> 3. 13-14의 MDC(로그 문맥) 예제를 `ScopedValue`로 바꿔 보세요. 로그 라이브러리가 `ThreadLocal`을 쓰는 부분은 어떻게 연결해야 할까요?

### 🔬 내부 동작

#### `Snapshot` 목록

각 스레드는 `scopedValueBindings`라는 필드에 **묶음 목록의 맨 위**(`Snapshot`)를 가리켜요. `where(…).run(op)`은 ① 지금의 `Snapshot`을 `prev`로 하는 새 `Snapshot`(이번에 묶을 `Carrier`를 담음)을 만들고, ② 스레드의 필드를 새 것으로 바꾸고, ③ `op`을 실행한 뒤, ④ `finally`에서 필드를 `prev`로 되돌려요. 다시 묶기는 목록 위에 하나 더 쌓는 것이고, 범위가 끝나면 하나 걷어내는 거예요. `get()`은 목록을 위에서부터 훑어 처음 만나는 묶음을 써요. 그래서 안쪽 묶음이 바깥을 가려요.

`StructuredTaskScope.fork()`는 하위 작업 스레드의 `scopedValueBindings`에 부모의 현재 `Snapshot`을 그대로 넣어요. 목록은 바뀌지 않는(immutable) 연결 리스트라 공유해도 안전하고, 복사는 포인터 하나예요(실습 ⑥). 그래서 범위를 연 뒤 그 안에서 다시 묶은 채로 `fork()`하면(지금의 묶음이 범위를 열 때와 다르면) 묶음과 범위의 짝이 어긋난 것이라 `fork()`가 `StructureViolationException`을 던져요. 하위 작업에 다른 값을 주고 싶으면 다시 묶은 범위 **안에서** 새 `StructuredTaskScope`를 여세요.

#### 스레드별 캐시

목록을 매번 훑으면 깊이에 비례해 느려지니, 스레드마다 작은 캐시(기본 16칸 × 2, 키와 값)를 둬요. 각 `ScopedValue`는 만들 때 해시를 정해 두고, 캐시의 두 후보 칸 중 하나에 들어가요. 실습 ⑤에서 값이 16개쯤 되자 칸이 부딪쳐 서로 밀어내며 목록 훑기가 반복된 거예요. 범위를 나오면(묶음이 바뀌면) 캐시는 무효가 돼요.

#### 가상 스레드에서의 캐시

`-Djdk.preserveScopedValueCache`(기본 `true`)는 가상 스레드가 내려갈 때(14-15) 캐시를 함께 보존할지 정해요. 보존하면 다시 올라탔을 때 빠르지만 메모리를 더 쓰고, 끄면 메모리를 아끼는 대신 깨어날 때마다 캐시를 다시 채워요. 대부분 막혀 있는 가상 스레드가 아주 많을 때 고려할 만한 손잡이예요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 20 | 인큐베이터 | JEP 429 |
| 21~24 | 미리보기 네 번 — 24에서 `ScopedValue.runWhere`·`callWhere` 정적 메서드가 빠지고 `where(…).run/call` 모양으로 정리 | JEP 446, 464, 481, 487 |
| 25 | **정식**. 마지막 변경: `orElse`가 `null`을 받지 않음 | JEP 506 |

### 🔁 다른 언어로 치면

- **Kotlin**: 코루틴의 `CoroutineContext` 요소(`withContext(MyElement(x)) { … }`)가 범위에 묶이는 문맥이에요. `ThreadContextElement`로 `ThreadLocal`과 연결하기도 해요.
- **Go**: `context.Context`를 첫 번째 매개변수로 명시적으로 넘기는 관례예요. 묵시적 문맥이 없는 대신 흐름이 분명해요. `context.WithValue`로 키·값을 덧붙이고, 안쪽에서 같은 키로 덧붙이면 가려요(다시 묶기와 같아요).
- **C#**: `AsyncLocal<T>`가 비동기 흐름을 따라 흐르는 값이에요. 다만 값을 바꿀 수 있어 `ThreadLocal`에 더 가까워요.
- **Python**: `contextvars.ContextVar`. `set`이 있지만 `copy_context().run(…)`으로 범위를 나눠요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`ScopedValue`는 `ThreadLocal`을 완전히 대체한다"
> **사실**: 요청 문맥처럼 "한 번 정하고 아래로 전하는" 값에 맞아요. 도중에 계속 바뀌는 상태(트랜잭션 진행 상태)나 스레드마다의 재사용 캐시는 여전히 `ThreadLocal`의 몫이에요.

> [!bug] 🙅 흔한 오해: "범위 안에서 띄운 스레드면 다 값을 본다"
> **사실**: `StructuredTaskScope.fork()`로 띄운 하위 작업만 봐요. 새 `Thread`, 실행기, `CompletableFuture.supplyAsync`는 못 봐요(실습 ③).

> [!bug] 🙅 흔한 오해: "값을 바꿀 수 없으니 묶은 객체도 불변이다"
> **사실**: 불변인 건 묶음이에요. 바뀌는 객체를 묶으면 내용은 바뀌고, 하위 작업들이 함께 보니 동시성 문제가 그대로 생겨요(실습 ⑦).

### 🏭 20년차 실무 노트

- **문맥은 `record` 하나로.** `RequestContext(User user, String traceId, Locale locale, Deadline deadline)`처럼 묶어 `ScopedValue` 하나에 담으세요. 캐시 효율(6절)도 좋고, 무엇이 전달되는지 한눈에 보여요.
- **경계에서 묶으세요.** HTTP 필터, 메시지 소비자의 진입점처럼 요청이 시작되는 **한 곳**에서 `where(…).run(…)`으로 묶고, 그 아래에서는 읽기만 하세요. 묶는 곳이 여러 군데면 다시 묶기가 흐름을 흐려요.
- **라이브러리와의 다리.** 로깅 MDC, 보안 문맥 같은 기존 라이브러리는 아직 `ThreadLocal`을 써요. 경계에서 `ScopedValue`를 묶을 때 MDC에도 넣고 범위가 끝날 때 지우는 다리 코드를 한 곳에 두면, 점진적으로 옮길 수 있어요.

> [!danger] 🔥 실무 사고 — "비동기 알림에 엉뚱한 추적 ID가 찍혀요"
> **증상**: 주문 처리 로그의 추적 ID로 요청을 따라가는데, 주문 완료 알림 로그에만 다른 요청의 추적 ID가 찍혔어요. 가끔은 비어 있었어요.
> **원인**: 추적 ID를 `InheritableThreadLocal`에 두고, 알림은 공용 `ExecutorService`에 `submit`했어요. 풀의 스레드는 처음 만들어질 때의 요청 추적 ID를 복사해 들고 있었고(13-14의 `req-1` 문제), 이후 요청들은 그 낡은 값을 봤어요.
> **해결**: 추적 ID를 `RequestContext` 레코드에 담아 `ScopedValue`로 바꾸고, 진입 필터에서 한 번 묶었어요. 알림처럼 실행기에 넘기는 곳은 `withContext(runnable)` 감싸기로 제출 시점의 문맥을 읽어 작업 안에서 다시 묶게 했어요. 같은 요청 안의 병렬 조회는 `StructuredTaskScope`로 바꿔 자동으로 물려받게 했어요.
> **교훈**: 문맥을 "스레드"에 붙이면 스레드가 재사용될 때 문맥이 섞여요. 문맥은 "코드의 범위"에 붙이고, 범위를 벗어나는 곳에서는 명시적으로 넘기세요.

### 🎤 면접 포인트

> [!question]- Q. `ScopedValue`가 무엇이고 `ThreadLocal`과 어떻게 다른가요?
> **답변 뼈대**: JDK 25에서 정식이 된, 값을 코드 블록에 묶는 변수입니다. `ScopedValue.where(KEY, 값).run(…)`으로 묶으면 그 블록에서 호출되는 어디서든 `KEY.get()`으로 읽고, 블록이 끝나면 예외로 끝나더라도 자동으로 사라집니다. `ThreadLocal`과 달리 `set`이 없어 값이 도중에 바뀌지 않고, 바꾸려면 안쪽 범위에서 다시 묶어야 하며 끝나면 원래 값으로 돌아옵니다. 지울 필요가 없으니 스레드 풀에서 이전 요청 값이 새는 누수가 구조적으로 생기지 않습니다. 구조적 동시성의 하위 작업에게는 부모의 묶음 목록을 포인터로 공유해 싸게 물려주고, 실험에서 자식 2만 개에 `InheritableThreadLocal`보다 하나당 약 800바이트 덜 썼습니다. 대신 일반 실행기나 새 스레드에는 물려주지 않고, 스레드별 캐시가 16칸이라 값이 많으면 `record` 하나로 묶어야 합니다. 도중에 바뀌는 상태는 여전히 `ThreadLocal`이 맞습니다.
> **꼬리 질문** → "`ExecutorService`로 넘긴 작업에서 문맥이 필요하면요?" → 제출하는 시점에 값을 읽어, 작업 안에서 `ScopedValue.where`로 다시 묶어 실행하도록 감싸거나, 가능하면 `StructuredTaskScope`로 바꿔 자동으로 물려받게 합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, 리눅스 6.18, 2코어): `ScopedDemo.java`(① 기본·예외, ② 다시 묶기, ③ 물려주기 4가지, ④ 묶기 비용, ⑤ 값 수별 읽기, ⑥ 물려주기 메모리, ⑦ 바뀌는 객체), 퀴즈 2(`alice2 alice1 false 0 NPE`, 세 번)
- JDK 25 소스: `java/lang/ScopedValue.java`(`@since 25`, `Carrier`, `CallableOp`, `Snapshot`, `orElse`의 `Objects.requireNonNull`, 캐시 `MAX_CACHE_SIZE = 16`, `java.lang.ScopedValue.cacheSize`, `jdk.preserveScopedValueCache`, "no more than copying a pointer", "create a record class to hold those values")
- [JEP 506(Scoped Values)](https://openjdk.org/jeps/506) — History: JEP 429(20), 446(21), 464(22), 481(23), 487(24), 최종 변경 `orElse`의 `null` 금지
