---
id: "06-05"
title: throw·throws와 예외 전파
part: "[[06-00_예외_처리_지도]]"
level: 2
since: "1.0"
checked_jdk: 25
status: review
prereq: ["[[03-16_재귀와_호출_스택]]", "[[06-03_try-catch-finally]]", "[[06-04_checked_vs_unchecked]]"]
aliases: [throw, throws, 예외 전파, exception propagation, 스택 되감기, stack unwinding, 예외 다시 던지기, rethrow, 예외 감싸기, wrap, 예외 표, exception table, athrow, throw early catch late, 일찍 던지고 늦게 잡기]
tags: [java/exception, level/2]
---

# 06-05. throw·throws와 예외 전파 — 스택 되감기

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 메서드 호출이 스택에 프레임으로 쌓였다가 빠진다는 걸 봤고([[03-16_재귀와_호출_스택|03-16]]), `try`-`catch`-`finally`의 흐름([[06-03_try-catch-finally|06-03]])과 `throws` 선언 규칙([[06-04_checked_vs_unchecked|06-04]])도 봤어요.
> **이 노트**에서는 그 셋을 하나로 엮어요. `throw`로 던진 예외가 **맞는 `catch`를 찾을 때까지 프레임을 하나씩 버리며** 호출한 쪽으로 거슬러 가는 과정, 즉 **스택 되감기**를 애니메이션과 실행 기록으로 보고, 바이트코드의 예외 표가 그 길을 어떻게 안내하는지, 예외를 다시 던질 때 스택 트레이스가 어떻게 달라지는지, 그리고 "어디서 잡아야 하는가"의 원칙까지 정리해요.
> **다음**에는 자원을 안전하게 닫는 `try`-with-resources와 억제된 예외를 봐요: [[06-06_try-with-resources|06-06 try-with-resources]]
>
> **본편** 약 20분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2 · ⭐ 핵심 · 🎬 애니메이션

## 1. 한 문장으로, 그리고 비유

> **`throw`는 예외 객체를 던지는 문장이고, `throws`는 "이 메서드는 이 예외를 던질 수 있다"는 선언이에요. 던져진 예외는 지금 메서드에 맞는 `catch`가 없으면 그 메서드를 끝내고(프레임을 버리고) 호출한 메서드로 넘어가며, 맞는 `catch`를 만날 때까지 이를 되풀이해요. 이게 스택 되감기예요.**

> [!tip] 🏭 자바 공장 비유 — 층층이 올라가는 사고 보고
> 공장은 층별로 일을 맡겨요. 사장(`main`)이 주문팀장(`placeOrder`)에게, 주문팀장이 재고 담당(`reserve`)에게, 재고 담당이 검수원(`checkQty`)에게. 검수원이 "수량이 음수!"라는 사고 보고서(예외 객체)를 쓰면, 보고서는 **아래층에서 위층으로** 올라가요. 각 층은 보고서를 보고 "이건 우리가 처리하는 종류인가?"를 확인해요. 아니면 하던 일을 **그 자리에서 내려놓고**(프레임 버림) 윗사람에게 넘겨요. 단, 퇴근 정리 당번(`finally`)이 있는 층은 정리를 마친 뒤에 넘겨요.
>
> **비유가 깨지는 지점**: 보고서에는 쓴 순간의 **결재 라인 전체**(스택 트레이스)가 이미 적혀 있어요. 위층으로 올라가며 내용이 추가되는 게 아니에요. 그리고 보고서는 **같은 건물(스레드) 안에서만** 올라가요(06-01).

## 2. 왜 필요할까 — 문제를 발견한 곳과 처리할 수 있는 곳은 다르다

수량이 음수라는 걸 **발견하는** 곳은 맨 아래의 `checkQty`예요. 그런데 그 상황을 **어떻게 처리할지** 아는 곳은 위쪽이에요. 웹 요청이라면 "400 Bad Request"로 응답할 컨트롤러, 배치라면 "이 주문은 건너뛰고 기록"할 루프예요. `checkQty`는 자기가 웹에서 불렸는지 배치에서 불렸는지 몰라요.

리턴 코드였다면 중간의 모든 메서드가 실패 값을 받아서 위로 다시 돌려줘야 했어요(06-01). 예외는 **중간 계층이 아무 코드도 쓰지 않아도** 처리할 수 있는 곳까지 자동으로 올라가요. 이 "자동 운반"이 예외 전파예요.

## 3. `throw`와 `throws`

```java
static void checkQty(int qty) {
    if (qty < 0) throw new IllegalStateException("수량이 음수예요: " + qty);   // throw: 던지는 "문장"
}
static String readConfig(Path p) throws IOException {                          // throws: 던질 수 있다는 "선언"
    return Files.readString(p);
}
```

| | `throw` | `throws` |
|---|---|---|
| 무엇 | 실행되는 **문장** | 메서드 시그니처의 **선언** |
| 위치 | 메서드 본문 안 | 매개변수 목록 뒤 |
| 뒤에 오는 것 | 예외 **객체** 하나(`throw new …`, `throw e`) | 예외 **타입** 목록(`throws IOException, SQLException`) |
| 실행 중 효과 | 지금 흐름을 끊고 전파를 시작 | 없음(컴파일러용 정보, 06-04) |

`throw` 뒤에는 `Throwable` 타입의 값이면 무엇이든 와요. `throw null;`은 컴파일되지만 실행하면 `NullPointerException`이 던져져요(실습 `Rethrow.java` ④).

## 4. 스택 되감기 — 한 칸씩 버리며 거슬러 가기

![[06-05_stack-unwinding.svg]]

> [!note] 🎬 장면 해설
> ① `main` → `placeOrder` → `reserve` → `checkQty`로 프레임 네 개가 쌓여요.
> ② `checkQty`가 `throw` — 예외 객체가 **힙**에 만들어지고, 그 순간의 스택 네 칸이 객체 안에 기록돼요(06-02: 스택 트레이스는 **만든 곳**에서 찍힘).
> ③ JVM이 `checkQty`의 **예외 표**에서 맞는 `catch`를 찾지 못해요 → 프레임을 버려요.
> ④ `reserve`에도 `try`가 없어 버려요. `checkQty(q)` 다음 줄 "재고 차감"은 실행되지 않아요.
> ⑤ `placeOrder`는 `catch` 없이 `finally`만 있어요 → `finally`의 `unlock()`을 실행한 **뒤** 프레임을 버려요.
> ⑥ `main`의 `catch (IllegalStateException e)`가 맞아요 → 되감기가 멈추고 `catch` 블록이 실행돼요. `e`는 힙의 그 예외 객체를 가리켜요.
> ⑦ `main`은 `catch` 다음 줄부터 정상 흐름으로 계속해요.
> ⑧ `main`에도 맞는 `catch`가 없었다면 `main` 스레드가 끝나고 `Exception in thread "main"`이 출력돼요(06-01).

그림과 같은 코드를 실행하면(실습 `Unwind.java`):

```text
 1) main 진입
  2) placeOrder 진입
   3) reserve 진입
    4) checkQty 진입 (qty=-3)
  5) placeOrder의 finally: 주문 잠금 해제
 6) main의 catch: 수량이 음수예요: -3
    예외가 기억하는 스택(만들어진 곳부터):
      at checkQty:5
      at reserve:10
      at placeOrder:16
      at main:25
 7) main 계속 진행
```

"재고 차감", "결제 진행", "주문 완료" 줄은 하나도 출력되지 않았어요. 되감기 중에 실행되는 건 **`finally`뿐**이에요. 그리고 `catch`에서 꺼낸 스택 트레이스는 버려진 프레임들까지 **처음 네 칸 그대로** 기억해요. 프레임은 사라져도 예외 객체가 그 기록을 들고 왔기 때문이에요.

> [!example]- 🔮 예측해 보기: `placeOrder`에 `catch (RuntimeException e) { log(e); }`를 추가하면? (클릭해서 정답 확인)
> ```java
> static void placeOrder(int qty) {
>     try { reserve(qty); System.out.println("결제 진행"); }
>     catch (RuntimeException e) { System.out.println("주문팀 로그: " + e.getMessage()); }
>     finally { System.out.println("잠금 해제"); }
> }
> ```
> `main`의 `catch`는 실행될까요?
>
> **정답**: 실행되지 않아요. 출력은 `주문팀 로그: 수량이 음수예요: -3` → `잠금 해제` → `main: 주문 완료`예요.
> **해설**: `IllegalStateException`은 `RuntimeException`의 자식이라 `placeOrder`에서 잡혀요. 잡히는 순간 되감기는 **끝나요**. `placeOrder`는 정상적으로 돌아가니 `main`은 "주문 완료"를 출력해요. 주문은 실패했는데 말이에요. 로그만 남기고 삼키는 `catch`가 위층의 판단을 빼앗은 거예요(5절).

**핵심 정리** — `throw`는 흐름을 끊고 전파를 시작해요. JVM은 각 프레임의 예외 표에서 맞는 `catch`를 찾고, 없으면 (`finally`를 실행한 뒤) 그 프레임을 버리고 호출한 프레임으로 가요. 맞는 `catch`를 만나면 거기서 멈춰요. 스택 트레이스는 처음 만든 순간의 기록 그대로예요.

## 5. 다시 던지기 — 그대로, 새로, 감싸서

중간 계층이 예외를 잡았다가 다시 던지는 경우가 많아요. 세 가지 방법의 결과가 달라요(실습 `Rethrow.java`).

```java
catch (IllegalStateException e) { log(e); throw e; }                                   // ① 그대로
catch (IllegalStateException e) { throw new IllegalStateException("주문 실패"); }      // ② 새로
catch (IllegalStateException e) { throw new RuntimeException("주문 실패", e); }       // ③ 감싸서
```

```text
① 그대로 다시 던짐 → 맨 위 프레임 origin:3, 원인 null
② 새로 던짐      → 맨 위 프레임 fresh:11, 원인 null   ← origin의 흔적이 사라짐
③ 감싸서 던짐    → 맨 위 프레임 wrapped:15, 원인의 맨 위 origin:3
```

| 방법 | 스택 트레이스 | 언제 |
|---|---|---|
| ① `throw e` | 원래 그대로(같은 객체) | 로그·정리만 하고 위에 맡길 때 |
| ② 새 예외 | **원래 위치 정보가 사라짐** | ❌ 피하세요 |
| ③ 원인과 함께 감싸기 | 새 위치 + `Caused by:`로 원래 위치 | 계층의 언어로 번역할 때(06-04) |

②는 디버깅을 어렵게 만드는 대표적인 실수예요. 감쌀 때는 **반드시 원인을 생성자에 넘기세요** → [[06-08_사용자_정의_예외와_예외_체이닝|06-08 사용자 정의 예외와 예외 체이닝]]

> [!warning] ⚠️ 함정: "로그 찍고 다시 던지기"를 층마다 하면 로그가 폭발해요
> `catch (Exception e) { log.error("실패", e); throw e; }`를 여러 계층에 두면, 예외 하나가 올라가며 **같은 스택 트레이스가 층마다 한 번씩** 찍혀요. 장애 때 로그가 몇 배로 불어나고, 같은 사고가 여러 건처럼 보여요. 원칙은 "**처리하는 곳에서 한 번만 기록**"이에요. 중간 계층은 그냥 통과시키거나, 맥락을 더해 감싸기만 해요.

## 6. 어디서 잡을까 — "일찍 던지고, 늦게 잡아라"

- **일찍 던지기(throw early)**: 문제를 **발견한 즉시** 던져요. 잘못된 값이 여러 계층을 흘러 다니다 엉뚱한 곳에서 터지면 원인을 찾기 어려워요(`Objects.requireNonNull`로 입구에서 막기 → [[06-10_NullPointerException_정복|06-10 NullPointerException 정복]]).
- **늦게 잡기(catch late)**: **의미 있게 처리할 수 있는 곳**까지 올려 보내요. 보통 요청·작업 단위의 경계(컨트롤러, 메시지 소비 루프, 배치의 항목 루프)예요. 그 사이 계층은 예외를 **모르는 척** 통과시키는 게 기본이에요.
- **잡아도 되는 곳**: 재시도·대체 경로·기본값처럼 **실제로 다른 행동**을 할 수 있을 때. "로그만 찍고 삼키기"는 처리가 아니에요(예측 문제).

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `throw` = 예외 **객체**를 던지는 문장(실행), `throws` = 던질 수 있는 **타입**의 선언(컴파일러용)
> 2. 스택 되감기: 맞는 `catch`가 없으면 (`finally` 실행 후) 프레임을 버리고 호출한 쪽으로 → 맞는 `catch`에서 멈춤
> 3. 버려진 프레임의 나머지 코드는 실행 안 됨. 실행되는 건 `finally`뿐
> 4. 스택 트레이스는 예외를 **만든** 순간의 기록. 되감기 중에 바뀌지 않음
> 5. 다시 던지기: `throw e`(그대로) ✅, 새 예외(원인 유실) ❌, 원인과 함께 감싸기 ✅
> 6. 로그는 처리하는 곳에서 한 번만. 층마다 "로그 + 재던지기"는 로그 폭발
> 7. 일찍 던지고(발견 즉시), 늦게 잡기(의미 있게 처리할 수 있는 경계에서)

## 8. ✅ 스스로 설명해 보기

- [ ] `throw`와 `throws`의 차이를 표 없이 설명할 수 있다
- [ ] 스택 되감기 중에 `finally`가 실행되는 순서를 그림으로 그릴 수 있다
- [ ] 예외를 새로 던질 때 원인을 넘기지 않으면 무엇을 잃는지 말할 수 있다
- [ ] "일찍 던지고 늦게 잡아라"의 이유를 예를 들어 설명할 수 있다

> [!example]- 🧩 퀴즈 1: 출력은? (클릭해서 정답 확인)
> ```java
> static void c() { try { throw new IllegalArgumentException("C"); } finally { System.out.print("c "); } }
> static void b() { try { c(); } catch (IllegalStateException e) { System.out.print("b-catch "); } finally { System.out.print("b "); } }
> static void a() { try { b(); System.out.print("a-after "); } catch (IllegalArgumentException e) { System.out.print("a-catch:" + e.getMessage() + " "); } }
> public static void main(String[] args) { a(); System.out.println("end"); }
> ```
> **정답**: `c b a-catch:C end`
> **해설**: `c`의 `finally`(c) → `b`의 `catch`는 타입이 안 맞아 건너뛰고 `finally`(b) → `a`의 `catch`가 맞아서 잡아요. `b()` 다음 줄(a-after)은 실행되지 않아요. 되감기 경로의 `finally`는 **안쪽부터** 차례로 실행돼요.

> [!example]- 🧩 퀴즈 2: 코드 리뷰 — 무엇이 문제일까요? (클릭해서 정답 확인)
> ```java
> public Order findOrder(long id) {
>     try {
>         return repository.load(id);
>     } catch (DataAccessException e) {
>         log.error("주문 조회 실패: " + e.getMessage());
>         throw new OrderNotFoundException("주문 " + id + "을 찾을 수 없어요");
>     }
> }
> ```
> **정답**: 두 가지예요. ① 원인(`e`)을 새 예외에 넘기지 않아서 DB 오류의 스택 트레이스가 사라져요. ② "조회 실패"(DB 장애)를 "주문 없음"으로 바꿔서 **의미가 틀어져요.** 위층은 DB가 죽었는데 404를 응답하게 돼요. 게다가 로그에는 스택 트레이스 없이 메시지만 남아요.
> **해설**: DB 접근 실패는 "없음"이 아니라 "모름"이에요. 감싼다면 `throw new OrderLookupException("주문 " + id + " 조회 실패", e)`처럼 **의미를 유지하고 원인을 넘기고**, 로그는 이 예외를 최종 처리하는 곳에서 한 번 남겨요.

> [!success] ➡️ 다음 노트
> [[06-06_try-with-resources|06-06 try-with-resources]] — 파일·커넥션 같은 자원을 어떤 길로 빠져나가든 확실히 닫는 문법, 닫는 순서, 그리고 06-03에서 본 "정리 중 예외가 원래 예외를 지우는" 문제를 해결하는 억제된 예외를 애니메이션으로 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(메서드마다의 예외 표, `athrow`가 핸들러를 찾는 규칙, 되감기 비용과 스택 트레이스 비용은 다르다, JIT 컴파일된 코드의 되감기) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/06-05/` (`Unwind.java`, `Rethrow.java`)

> [!todo] 🛠️ 실습 1 — 되감기와 다시 던지기
> ```bash
> cd _examples/06-05
> java Unwind.java
> java Rethrow.java
> ```

> [!todo] 🛠️ 실습 2 — 메서드마다의 예외 표
> ```bash
> javac -d out Unwind.java
> javap -c -p -cp out Unwind | grep -E "static void|Exception table|any|Class java"
> ```
> ```text
>   static void checkQty(int);            ← 예외 표 없음
>   static void reserve(int);             ← 예외 표 없음
>   static void placeOrder(int);
>       Exception table:
>              8    20    31   any                                ← finally
>   public static void main(java.lang.String[]);
>       Exception table:
>              8    21    24   Class java/lang/IllegalStateException
> ```

### 🔬 내부 동작

#### `athrow`가 핸들러를 찾는 규칙

JVMS §6.5의 `athrow` 설명과 §2.10을 요약하면 이래요.

1. 지금 메서드의 예외 표를 **위에서부터** 훑으며, ① 현재 실행 위치(pc)가 `from`~`to` 범위 안이고 ② 예외 객체가 `type`의 인스턴스(또는 `any`)인 첫 항목을 찾는다.
2. 찾으면 피연산자 스택을 비우고 예외 객체 하나만 올린 뒤 `target`으로 점프한다(= `catch`/`finally` 시작).
3. 못 찾으면 현재 프레임을 **버리고**(지역 변수·피연산자 스택이 사라짐) 호출한 프레임에서, 호출 지점의 pc로 1번을 반복한다.
4. 스레드의 맨 바닥까지 못 찾으면 스레드가 끝나고 잡히지 않은 예외 처리기로 간다(06-01).

`checkQty`와 `reserve`는 예외 표가 **아예 없어서** 1번이 바로 실패하고, `placeOrder`는 `any` 항목(finally)이 있어 잠깐 들렀다 가요. `catch`의 순서가 중요한 이유도 "위에서부터 첫 항목"이라는 규칙 때문이에요.

#### 비용은 "만들 때 스택 전체"와 "건너는 프레임 수"

예외 비용은 두 가지예요. ① 예외 객체를 **만들 때** `fillInStackTrace()`가 **스택 전체**를 훑는 비용(06-02), ② 되감기에서 **건너는 프레임마다** 핸들러를 찾는 비용이에요. 06-12에서 재 보면 둘 다 프레임당 수십 ns 정도로, 프레임을 건너는 되감기는 정상 `return`보다 훨씬 비싸요. 다만 보통 예외는 **몇 프레임 위**에서 잡히는 반면, 스택 트레이스는 깊은 스택(프레임워크가 수십 겹 감싼 웹 요청) **전체**를 훑으니 대개는 ①이 더 커요. 그래서 깊은 스택에서 예외를 흐름 제어용으로 자주 만들면 느려져요 → [[06-12_예외의_내부_동작과_비용|06-12 예외의 내부 동작과 비용]]

#### JIT 컴파일된 코드에서는?

JIT이 메서드들을 인라인해 하나의 기계어 덩어리로 만들었다면, "프레임"이 실제로는 존재하지 않을 수도 있어요. 그래도 예외가 나면 JVM은 **디버그 정보**(어느 기계어 위치가 어느 메서드의 몇 번째 바이트코드인지)를 이용해 인라인되기 전의 논리적 프레임들을 복원해서, 스택 트레이스와 핸들러 탐색이 바이트코드 기준과 똑같이 동작하게 해요. 또 NPE·`ArithmeticException`처럼 **JVM이 스스로 만드는** 예외가 C2 컴파일된 코드의 같은 위치에서 자주 나면, 스택 트레이스 없는 미리 만든 예외로 바꿔 던지는 최적화(`OmitStackTraceInFastThrow`)도 있어요(`throw new …`로 직접 만든 예외에는 적용 안 됨) → [[06-12_예외의_내부_동작과_비용|06-12 예외의 내부 동작과 비용]], [[17-05_JIT_관찰하기|17-05 JIT 관찰하기]]

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | `throw`·`throws`, 예외 표 기반 전파 | JLS 1판, JVMS 1판 |
| 1.4 | 원인(`cause`)으로 감싸서 다시 던지기, `Caused by:` 출력 | JDK 1.4 |
| 7 | 정밀한 재던지기: `catch (Exception e) { throw e; }`에서 실제로 날 수 있는 타입만 `throws`에 쓰면 됨 | JSR 334 → [[06-07_multi-catch와_정밀한_재던지기\|06-07 multi-catch와 정밀한 재던지기]] |
| 21 | 구조적 동시성(Preview)은 자식 작업의 예외를 부모 스레드로 **전달**하는 도구를 제공 | JEP 453 → [[14-17_구조적_동시성\|14-17 구조적 동시성]] |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`throws`를 선언해야 예외가 위로 전파된다"
> **사실**: 전파는 `throws`와 상관없이 **항상** 일어나요. unchecked 예외는 `throws` 없이도 똑같이 올라가요. `throws`는 checked 예외에 대해 컴파일러가 요구하는 **선언**일 뿐, 실행 중에는 아무 역할이 없어요(06-04).

> [!bug] 🙅 흔한 오해: "예외가 위로 올라갈수록 스택 트레이스가 길어진다"
> **사실**: 스택 트레이스는 예외를 **만든 순간** 한 번 찍혀요. 올라가면서 바뀌지 않아요. 스택 트레이스가 "길어지는" 것처럼 보이는 건 감쌀 때 생기는 `Caused by:` 덕분이에요(06-09).

### 🏭 20년차 실무 노트

- **경계에 전역 처리기를 두고, 안쪽은 비워 둬요.** 웹이라면 스프링의 `@RestControllerAdvice`, 메시지 소비자라면 소비 루프의 `catch`, 배치라면 항목 루프의 `catch`가 "늦게 잡기"의 자리예요. 여기서 한 번 로그를 남기고 응답/재시도/건너뛰기를 정해요.
- **중간 계층의 `catch`는 리뷰 대상이에요.** "이 `catch`가 실제로 다른 행동을 하나?"를 물어보세요. 아니라면 지우세요.
- **감쌀 때는 맥락을 더해요.** `throw new OrderProcessingException("주문 " + orderId + " 결제 단계 실패", e)`처럼 **위층에서만 아는 정보**(주문 번호, 단계)를 메시지에 넣으면 스택 트레이스만으로는 알 수 없는 걸 알려 줘요.

> [!danger] 🔥 실무 사고 — "재고가 없는데 주문이 '완료'됐어요"
> **증상**: 재고가 0인 상품의 주문이 정상 완료로 처리되고, 결제까지 끝난 뒤 출고 단계에서야 문제가 드러났어요.
> **원인**: 주문 서비스의 중간 메서드에 누군가 "예외 때문에 주문 전체가 실패하면 안 된다"며 `catch (RuntimeException e) { log.warn("재고 확인 중 오류", e); }`를 넣어 두었어요. 재고 확인이 던진 `OutOfStockException`이 거기서 **잡혀서 되감기가 멈췄고**(예측 문제와 같은 구조), 메서드가 정상 반환하니 다음 단계인 결제가 그대로 진행됐어요.
> **해결**: 그 `catch`를 지우고, 재고 부족은 주문 컨트롤러의 처리기에서 "품절" 응답으로 바꾸게 했어요. 재고 확인이 **일시적으로 실패**한 경우(재고 서버 시간 초과)만 따로 잡아 재시도하도록 구체적인 예외 타입으로 나눴어요.
> **교훈**: 되감기를 멈추는 건 "**이 실패를 내가 처리했다**"는 선언이에요. 처리하지 않을 거면 잡지 마세요. 넓은 타입으로 잡으면 내가 예상한 실패뿐 아니라 **위층이 알아야 할 실패**까지 삼켜요.

### 🎤 면접 포인트

> [!question]- Q. 예외가 발생하면 JVM은 어떻게 처리할 곳을 찾나요?
> **답변 뼈대**: `throw`가 실행되면 예외 객체가 만들어지며 그 시점의 스택 트레이스가 기록됩니다. JVM은 현재 메서드의 예외 표에서 현재 실행 위치를 포함하고 예외 타입이 맞는 첫 핸들러를 찾고, 있으면 그 `catch`나 `finally`로 점프합니다. 없으면 현재 프레임을 제거하고 호출한 메서드의 호출 지점에서 같은 탐색을 반복하는데, 이를 스택 되감기라고 합니다. 이 과정에서 `finally` 블록은 실행되고 나머지 코드는 건너뜁니다. 스레드의 최하단까지 핸들러가 없으면 스레드가 종료되고 잡히지 않은 예외 처리기가 스택 트레이스를 출력합니다.
> **꼬리 질문** → "예외를 잡아서 다시 던질 때 주의할 점은?" → 새 예외로 바꿔 던질 때는 반드시 원래 예외를 원인으로 넘겨야 원래 발생 위치가 `Caused by:`로 남습니다. 또 여러 계층에서 로그를 찍고 다시 던지면 같은 예외가 중복 기록되므로 최종 처리하는 곳에서 한 번만 기록합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): `Unwind.java`(되감기 순서, `finally` 실행, 스택 트레이스 4칸), `Rethrow.java`(그대로·새로·감싸서 다시 던지기의 스택 트레이스, `throw null` → NPE), `javap -c`의 메서드별 예외 표
- JLS 25 §14.18 (The `throw` Statement), §8.4.6 (Method Throws), §11.3 (Run-Time Handling of an Exception)
- JVMS 25 §2.10 (Exceptions), §6.5 `athrow`, §4.7.3 (`Code` 속성의 `exception_table`)
- 그림: `_설계문서/tools/scenes/s06_05_stack_unwinding.py`
