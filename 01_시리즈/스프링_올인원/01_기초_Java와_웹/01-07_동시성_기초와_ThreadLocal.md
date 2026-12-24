---
id: "01-07"
title: "동시성 기초: 스레드 · 스레드 풀 · ThreadLocal"
part: "01 스프링을 위한 Java·웹 기초"
track: "기초"
type: chapter
level: 실무
status: 완료
animation: 완료
star: true
verified: 2026-10-22
versions: "Java 25 (예제는 21에서 실행 확인) · Spring Framework 7.0 · Spring Boot 4.1"
tags: [spring, spring/foundation]
---

# 01-07. 동시성 기초: 스레드 · 스레드 풀 · ThreadLocal

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 스프링 서버는 수백 개 요청을 동시에 어떻게 처리하고, 싱글톤 빈은 왜 '상태'를 가지면 안 될까?
>
> 이 장을 마치면,
> - 프로세스·스레드·컨텍스트 스위칭의 차이를 **카페 비유와 실제 동작으로 설명할 수 있어요**
> - 경쟁 상태와 가시성 문제를 구분하고 `synchronized`·`volatile`·`Atomic*`·락 중 **맞는 도구를 고를 수 있어요**
> - 스레드 풀이 일을 받는 순서(코어 → 대기열 → 최대 → 거절)를 **설명하고 크기를 정하는 근거를 말할 수 있어요**
> - 상태를 가진 싱글톤 빈이 왜 위험한지 **코드로 재현하고 무상태로 고칠 수 있어요**
> - `ThreadLocal`의 원리와 스프링 사용처(트랜잭션·SecurityContext·RequestContextHolder)를 설명하고, 스레드 풀에서 생기는 **누수를 막을 수 있어요**
>
> ⏱ 45분 · 난이도 🟡 실무 · ⭐ 핵심 · 선수 지식: [[01-06_제네릭_람다_모던_자바|01-06 람다]] · 📌 기준 Java 25(예제는 JDK 21에서 실행) · Spring Framework 7.0 · Boot 4.1 (확인 2026-10-22)

> **한 줄 요약**: 스프링 서버는 요청마다 **스레드 하나**를 배정해 동시에 처리하고, 빈은 **하나를 모든 스레드가 공유**해요. 그래서 빈에는 요청별 상태를 두지 말고, 요청별 값은 **ThreadLocal(스레드별 보관함)에** 담았다가 끝나면 **반드시 비워야** 해요.

🗺 **지금 어디쯤?** `기초` › `01 스프링을 위한 Java·웹 기초` › **동시성 기초** — 앞 장에서 람다와 Record로 모던 자바 문법을 익혔어요. 이 장에서는 '여러 일이 동시에 일어날 때' 생기는 문제와 스프링이 그것을 다루는 방식을 보고, 다음 장에서는 Java 21의 **가상 스레드**가 이 그림을 어떻게 바꾸는지 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **프로세스(process)** | 실행 중인 프로그램 하나. 자기만의 메모리 공간을 가져요. 스프링 서버 하나 = JVM 프로세스 하나 |
| **스레드(thread)** | 프로세스 안에서 코드를 실행하는 **작업 흐름** 하나. 같은 프로세스의 스레드들은 메모리(힙)를 **공유**해요 |
| **컨텍스트 스위칭** | CPU가 하던 스레드를 멈추고 다른 스레드로 갈아타는 일. 상태를 저장·복원하는 비용이 들어요 |
| **공유 자원** | 여러 스레드가 함께 읽고 쓰는 데이터. 싱글톤 빈의 필드가 대표적이에요 |
| **경쟁 상태(race condition)** | 실행 순서에 따라 결과가 달라지는 버그. "누가 먼저 쓰느냐"를 두고 경쟁해요 |
| **원자성(atomicity)** | 중간에 끼어들 수 없는 한 덩어리 실행. `count++`는 원자적이지 않아요 |
| **가시성(visibility)** | 한 스레드가 바꾼 값을 다른 스레드가 **볼 수 있느냐**의 문제 |
| **스레드 풀(thread pool)** | 스레드를 미리 만들어 두고 재사용하는 묶음 |
| **무상태(stateless)** | 요청마다 바뀌는 값을 필드에 저장하지 않는 설계 |
| **ThreadLocal** | 스레드마다 **따로** 값을 보관하는 자바 클래스. 같은 변수인데 스레드별로 다른 값이 보여요 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**가 점심시간 할인 이벤트를 열었어요. 주문 API에 1초에 수백 건이 몰려요.

서버가 요청을 **하나씩 차례로** 처리한다고 해 볼게요. 주문 하나가 결제 API 응답을 기다리느라 0.1초 걸리면, 1초에 10건밖에 못 받아요. 뒤의 손님은 화면만 보고 기다리죠. 그래서 서버는 요청마다 **스레드를 따로 붙여 동시에** 처리해요. 톰캣은 기본으로 최대 200개의 요청 스레드를 써요.

그런데 동시에 처리하자마자 이상한 사고가 터져요.

1. **영수증이 섞인다** — VIP 태인이 아메리카노를 주문했는데 영수증에 "민지님 아메리카노"가 찍혔어요. `OrderService`가 "지금 손님"을 **필드**에 저장해 두었는데, 민지의 요청 스레드가 그 필드를 덮어썼거든요.
2. **수량이 안 맞는다** — 선착순 쿠폰 100장 이벤트에서 발급 카운터가 실제 발급 수와 달라요. 두 스레드가 동시에 `issued++`를 해서 한쪽 증가가 사라졌어요.
3. **남의 로그인 정보가 보인다** — 로그인하지 않은 손님의 요청에서 "현재 사용자 = 태인"이 나왔어요. 이전 요청이 스레드에 남긴 값을 스레드 풀이 그대로 재사용했어요.

**해결 아이디어**는 세 가지예요.

- **공유하지 않는다** — 빈에는 요청별 값을 두지 않아요(무상태). 요청별 값은 파라미터와 지역 변수로 흘려요.
- **꼭 공유해야 하면 안전하게** — 카운터처럼 공유가 본질이면 원자적 도구(`AtomicInteger`, 락, DB)를 써요.
- **스레드별 보관함을 쓴다** — 메서드마다 파라미터로 넘기기 번거로운 '현재 요청의 맥락'(로그인 사용자, 트랜잭션 커넥션)은 `ThreadLocal`에 담고, 끝나면 비워요. 스프링이 바로 이 방식을 써요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> **스레드**는 주문서 한 장을 들고 처음부터 끝까지 처리하는 **아르바이트생**이에요. **스레드 풀**은 오늘 출근한 아르바이트생 명단(정원 200명)이고요. 손님이 가도 아르바이트생은 퇴근하지 않고 **다음 주문서**를 받아요.
>
> **싱글톤 빈**은 매장에 한 명뿐인 **점장**이 만든 업무 매뉴얼이에요. 아르바이트생 모두가 같은 매뉴얼(메서드)대로 일해요. 문제는 매뉴얼 옆에 걸린 **화이트보드(필드)가** 한 장뿐이라는 거예요. 한 명이 "현재 손님: 태인"이라고 쓰면, 다른 아르바이트생이 지우고 "민지"라고 써 버려요.
>
> **ThreadLocal**은 아르바이트생마다 찬 **앞치마 주머니**예요. 모두 '현재 손님 메모'라는 같은 이름의 주머니를 쓰지만, 주머니는 사람마다 따로라서 섞이지 않아요. 단, 다음 주문서를 받기 전에 **주머니를 비우지 않으면** 이전 손님 메모가 그대로 남아 있어요.
>
> **비유와 실제가 다른 점**: 실제 빈은 사람이 아니라 여러 스레드가 **동시에 실행하는 코드와 데이터**예요. 아르바이트생 200명이 모두 동시에 움직이는 것도 아니에요. CPU 코어 수만큼만 진짜로 동시에 달리고, 나머지는 번갈아(컨텍스트 스위칭) 실행돼요. 그리고 '주머니'는 `Thread` 객체 안의 해시 맵이고, 그 맵의 **키가 `ThreadLocal` 객체**예요(8장).

---

## 4. 🟢 핵심 개념과 동작 원리

![[01-07-threadlocal.svg]]

그림의 순서를 따라가 볼게요.

1. **필드에 쓰기** — 태인의 요청을 맡은 스레드 `exec-1`이 하나뿐인 `OrderService` 빈의 `currentMember` 필드에 '태인'을 적어요.
2. **덮어쓰기** — `exec-1`이 결제 응답을 기다리는 사이, 민지의 요청 스레드 `exec-2`가 **같은 필드**를 '민지'로 덮어써요. 빈이 하나니까 필드도 하나예요.
3. **꼬인 결과** — `exec-1`이 다시 필드를 읽으면 '민지'예요. 태인의 영수증에 민지 이름이 찍혀요. 실행 순서에 따라 결과가 바뀌는 **경쟁 상태**예요.
4. **스레드별 보관함** — `ThreadLocal`을 쓰면 같은 키(`CURRENT`)라도 값은 **각 스레드 안의 보관함**에 들어가요.
5. **섞이지 않음** — 각 요청은 자기 스레드의 칸만 읽으니 값이 섞이지 않아요.
6. **비우기** — 요청이 끝나면 `finally`에서 `remove()`로 비워요. 스레드는 풀로 돌아가 **다음 요청**을 받기 때문이에요.

### 4.1 프로세스 · 스레드 · 컨텍스트 스위칭

| 구분 | 프로세스 | 스레드 |
|---|---|---|
| 단위 | 실행 중인 프로그램 | 프로세스 안의 실행 흐름 |
| 메모리 | 각자 독립 | **힙은 공유**, 스택은 각자 |
| 만드는 비용 | 큼 | 프로세스보다 작지만 공짜는 아님 (OS 스레드 + 스택 메모리) |
| 스프링에서 | `java -jar cafe.jar` 한 번 = JVM 프로세스 하나 | 요청 하나 = 톰캣 스레드 하나 |

- **스택(stack)은** 스레드마다 따로 있는 메모장이에요. 메서드의 **지역 변수와 파라미터**가 여기 들어가요. 그래서 지역 변수는 다른 스레드와 섞이지 않아요.
- **힙(heap)은** 모든 스레드가 함께 쓰는 창고예요. `new`로 만든 객체, 즉 **빈과 그 필드**가 여기 있어요. 공유되니까 위험해요.
- **컨텍스트 스위칭**: CPU 코어가 2개인데 스레드가 200개면, 운영체제가 아주 짧은 간격으로 스레드를 갈아 끼워요. 갈아 끼울 때마다 레지스터·스택 위치를 저장·복원하는 비용이 들어요. 스레드를 무작정 늘리면 이 비용과 메모리 때문에 오히려 느려져요.

### 4.2 스프링 서버의 스레드 모델 — 요청 1개 = 스레드 1개

Spring MVC 서버(톰캣)는 요청이 오면 **스레드 풀에서 스레드 하나를 꺼내** 그 요청을 끝까지 맡겨요. 이 모델을 **thread-per-request**라고 불러요. 스레드 이름이 `http-nio-8080-exec-1`, `-exec-2`… 처럼 찍히는 게 바로 톰캣 요청 스레드예요. 자세한 흐름은 [[01-10_서블릿과_서블릿_컨테이너|01-10 서블릿 컨테이너]]에서 봐요.

Spring Boot 4.1의 톰캣 기본값은 `server.tomcat.threads.max=200`, `server.tomcat.threads.min-spare=10`이에요(`TomcatServerProperties.Threads`에서 확인).

여기서 핵심은 **빈은 하나, 스레드는 여럿**이라는 사실이에요. 빈의 기본 스코프는 싱글톤이라 `OrderService` 객체는 컨테이너에 딱 하나 있고, 동시에 들어온 200개 요청 스레드가 **같은 객체의 같은 메서드**를 동시에 실행해요. 그래서 빈은 **무상태**로 만들어야 해요.

| 빈 안의 것 | 다른 요청과 섞일까? | 이유 |
|---|---|---|
| 메서드 파라미터·지역 변수 | ✅ 안전 | 스레드마다 자기 스택에 있어요 |
| `final` 필드에 든 다른 빈(`DiscountPolicy`) | ✅ 안전 | 바뀌지 않고, 그 빈도 무상태라면요 |
| `final` 필드에 든 불변 객체(`DateTimeFormatter`) | ✅ 안전 | 아무도 바꿀 수 없어요 |
| 요청마다 바뀌는 값을 담는 필드(`currentMember`) | ❌ 위험 | 모든 스레드가 같은 칸을 써요 |
| 가변 객체 필드(`SimpleDateFormat`, `HashMap`) | ❌ 위험 | 내부 상태가 동시 수정돼요 |

### 4.3 동시성 버그의 두 얼굴 — 원자성과 가시성

**① 원자성(경쟁 상태)**: `issued++`는 한 줄이지만 실제로는 **읽기 → 1 더하기 → 쓰기** 세 단계예요. 두 스레드가 둘 다 `100`을 읽고 둘 다 `101`을 쓰면 증가 한 번이 사라져요.

**② 가시성**: CPU는 속도를 위해 값을 코어 가까운 캐시에 두고, JIT 컴파일러는 "이 값은 안 바뀐다"고 판단하면 반복문 밖으로 읽기를 빼 버리기도 해요. 그래서 한 스레드가 `open = false`로 바꿔도 다른 스레드는 **영원히 `true`를 볼 수** 있어요. 자바 메모리 모델(JMM)은 '어떤 쓰기가 어떤 읽기에 보이는지'를 **happens-before** 규칙으로 정해요. `volatile` 쓰기, 락 해제, 스레드 시작·종료 같은 동작이 이 순서를 만들어 줘요.

| 도구 | 원자성 | 가시성 | 언제 쓰나 |
|---|:-:|:-:|---|
| `synchronized` | ✅ | ✅ | 여러 줄을 한 덩어리로 보호. 한 번에 한 스레드만 들어가요 |
| `volatile` | ❌ | ✅ | 한 스레드가 쓰고 여럿이 읽는 **플래그**(`stop`, `open`) |
| `AtomicInteger`·`AtomicLong` | ✅(단일 변수) | ✅ | 카운터, 시퀀스. CAS(비교 후 교체)로 락 없이 갱신 |
| `ReentrantLock` | ✅ | ✅ | 타임아웃·공정성·`tryLock`이 필요할 때 |
| `ConcurrentHashMap` | ✅(연산 단위) | ✅ | 여러 스레드가 함께 쓰는 맵. `HashMap`은 안 돼요 |

> [!info]- 💡 잠깐, CAS가 뭐예요?
> **CAS(Compare-And-Swap)는** "메모리 값이 내가 아는 값(예: 100)과 같으면 새 값(101)으로 바꾸고, 다르면 실패"를 **CPU 명령 하나**로 하는 거예요. 실패하면 다시 읽어서 재시도해요. 락을 잡지 않으니 경쟁이 적을 때 빨라요. `AtomicInteger.incrementAndGet()`이 이렇게 동작해요. 경쟁이 아주 심한 카운터라면 `LongAdder`가 더 나아요.

### 4.4 스레드 풀 — 미리 뽑아 둔 아르바이트생

스레드를 요청마다 새로 만들고 버리면 생성 비용이 들고, 폭주하면 수천 개가 생겨 서버가 멈춰요. 그래서 **정해진 수만큼 만들어 재사용**하는 스레드 풀을 써요. 자바 표준 구현은 `ThreadPoolExecutor`이고, 일을 받을 때 이 순서를 따라요.

1. 실행 중인 스레드가 **코어 크기**보다 적으면 → 새 스레드를 만들어 바로 맡겨요.
2. 아니면 → **대기열(큐)에** 넣어요.
3. 큐가 꽉 찼고 스레드가 **최대 크기**보다 적으면 → 스레드를 더 만들어요.
4. 그것도 안 되면 → **거절**(`RejectedExecutionException`)해요.

주의할 점은 **3번이 큐가 꽉 찬 다음에야** 일어난다는 거예요. 큐가 무한하면 최대 크기는 영영 쓰이지 않아요(7장 함정 3). 반면 톰캣은 자체 `TaskQueue`를 써서 **스레드를 최대까지 먼저 늘리고** 그다음 큐에 넣어요(8장).

**크기는 어떻게 정할까?** 정답 공식은 없지만 출발점은 있어요.

- **CPU를 쓰는 일**(계산, 압축): 코어 수 정도. 더 늘려도 스위칭 비용만 늘어요.
- **기다리는 일**(DB·외부 API 호출): 『Java Concurrency in Practice』의 경험식 `스레드 수 ≈ 코어 수 × (1 + 대기 시간 / 계산 시간)`. 대기가 계산의 9배면 코어 2개에 약 20개.
- 그리고 **반드시 부하 테스트로 확인**해요. 스레드를 늘려도 DB 커넥션 풀이 10개면 11번째 스레드부터는 커넥션을 기다려요([[06-21_웹서버_스레드_모델과_성능|06-21 스레드 모델과 성능]]).

### 4.5 ThreadLocal — 스레드별 보관함

`ThreadLocal<T>`는 `set(값)`, `get()`, `remove()` 세 메서드가 전부예요. 같은 `ThreadLocal` 객체로 `get()`해도 **호출한 스레드에 따라 다른 값**이 나와요. 메서드 파라미터로 일일이 넘기지 않아도 같은 스레드 안이라면 어디서든 꺼낼 수 있어요.

스프링은 "현재 요청·현재 트랜잭션의 맥락"을 이 방식으로 들고 다녀요.

| 스프링 클래스 | ThreadLocal에 담는 것 | 누가 넣고 누가 비우나 |
|---|---|---|
| `TransactionSynchronizationManager` | 트랜잭션에 묶인 DB 커넥션(`ConnectionHolder`), 트랜잭션 이름·읽기 전용 여부 등 | 트랜잭션 매니저가 시작 때 바인딩, 끝나면 해제 |
| `SecurityContextHolder` | 로그인 사용자 정보(`SecurityContext`) | 보안 필터가 요청 시작에 넣고 `finally`에서 `clearContext()` |
| `RequestContextHolder` | 현재 HTTP 요청(`RequestAttributes`) | `DispatcherServlet`(`FrameworkServlet`)·`RequestContextFilter`가 넣고 `finally`에서 되돌림 |
| `LocaleContextHolder` | 현재 요청의 로케일 | `FrameworkServlet`이 넣고 되돌림 |

그래서 `@Transactional` 메서드 안의 여러 리포지토리 호출이 **같은 커넥션**을 쓰고, 서비스 어디서든 `SecurityContextHolder.getContext()`로 로그인 사용자를 꺼낼 수 있어요. 반대로 말하면, **다른 스레드로 일을 넘기는 순간** 이 맥락은 따라가지 않아요(6장 오해 4).

---

## 5. 🟡 코드로 보기

> 이 장의 예제는 모두 **순수 Java**예요. 파일 하나로 `java -Dstdout.encoding=UTF-8 파일명.java`처럼 실행할 수 있어요(JDK 21에서 실행한 실제 출력). 동시성 예제는 **실행할 때마다 결과가 달라질 수 있어요** — 그게 바로 동시성 버그의 특징이에요.

### 5.1 경쟁 상태 재현 — 쿠폰 발급 카운터

```java
import java.util.concurrent.atomic.AtomicInteger;

public class RaceDemo {
    // 선착순 쿠폰 발급 수를 세는 서비스 — 스프링이라면 싱글톤 빈 하나
    static class CouponIssueService {
        private int issued = 0;                                  // ① 공유 상태(필드)
        private final AtomicInteger atomicIssued = new AtomicInteger();
        private int lockedIssued = 0;

        void issue()                    { issued++; }            // ② 읽기→더하기→쓰기 3단계
        void issueAtomic()              { atomicIssued.incrementAndGet(); } // ③ CAS 한 번
        synchronized void issueLocked() { lockedIssued++; }      // ④ 한 번에 한 스레드만
    }

    static void runTwoRequests(Runnable work) throws InterruptedException {
        Thread t1 = new Thread(work, "http-nio-8080-exec-1");   // ⑤ 톰캣 요청 스레드 흉내
        Thread t2 = new Thread(work, "http-nio-8080-exec-2");
        t1.start(); t2.start();
        t1.join();  t2.join();
    }

    public static void main(String[] args) throws InterruptedException {
        CouponIssueService service = new CouponIssueService();
        runTwoRequests(() -> { for (int i = 0; i < 100_000; i++) service.issue(); });
        runTwoRequests(() -> { for (int i = 0; i < 100_000; i++) service.issueAtomic(); });
        runTwoRequests(() -> { for (int i = 0; i < 100_000; i++) service.issueLocked(); });

        System.out.println("기대값        = 200000");
        System.out.println("int++         = " + service.issued);
        System.out.println("AtomicInteger = " + service.atomicIssued.get());
        System.out.println("synchronized  = " + service.lockedIssued);
    }
}
// 출력 (실행 예 — CPU 2개 컨테이너):
// 기대값        = 200000
// int++         = 145768
// AtomicInteger = 200000
// synchronized  = 200000
```

① 빈 하나의 필드를 두 스레드가 함께 써요.
② `issued++`는 원자적이지 않아서 증가가 사라져요. 같은 코드를 5번 실행했더니 `int++` 값이 **200000, 145768, 100000, 200000, 191945**로 매번 달랐어요. 두 번은 운 좋게 맞았고, 한 번은 정확히 절반(`100000`)이었어요 — JIT가 루프를 최적화해 한 스레드의 결과가 통째로 덮어써진 경우예요. **"테스트에서 한 번 맞았다"는 아무것도 보장하지 않아요.**
③ `AtomicInteger`는 매번 정확해요. CAS로 읽기·쓰기를 한 번에 해요.
④ `synchronized`도 정확하지만, 한 번에 한 스레드만 들어가니 경쟁이 심하면 줄을 서요.
⑤ 실제 서버에서는 톰캣 요청 스레드가 이 역할을 해요.

> [!info]- 💡 잠깐, 그럼 진짜 쿠폰 발급은 `AtomicInteger`로 하면 되나요?
> 서버가 **한 대**이고 메모리 카운터면 돼요. 하지만 실무는 서버가 여러 대고, 재시작하면 메모리 값이 사라져요. 그래서 실제 쿠폰 수량은 DB(조건부 UPDATE, 락)나 Redis(원자 연산)로 관리해요. 자세히: [[19-06_동시성_제어_실전|19-06 동시성 제어 실전]], [[09-15_락과_동시성|09-15 락과 동시성]]

### 5.2 가시성 문제 — 마감 신호를 못 듣는 바리스타

```java
public class VisibilityDemo {
    static boolean open = true;              // ① volatile 없음
    static volatile boolean openV = true;    // ② volatile

    public static void main(String[] args) throws InterruptedException {
        Thread barista = new Thread(() -> { long n = 0; while (open) { n++; } }, "barista");
        Thread baristaV = new Thread(() -> { long n = 0; while (openV) { n++; } }, "barista-volatile");
        barista.setDaemon(true); baristaV.setDaemon(true);   // 안 멈춰도 프로그램은 끝나게
        barista.start(); baristaV.start();

        Thread.sleep(500);                   // ③ 루프가 충분히 '뜨거워지게'(JIT 컴파일) 기다림
        open = false; openV = false;         // ④ 매장 마감!
        barista.join(1000); baristaV.join(1000);

        System.out.println("volatile 없음 → 아직 일하는 중? " + barista.isAlive());
        System.out.println("volatile 있음 → 아직 일하는 중? " + baristaV.isAlive());
    }
}
// 출력 (실행 예):
// volatile 없음 → 아직 일하는 중? true
// volatile 있음 → 아직 일하는 중? false
```

① `open`이 `false`가 됐는데도 `barista` 스레드는 계속 돌 수 있어요. JIT가 "루프 안에서 `open`을 바꾸는 코드가 없네"라고 보고 읽기를 루프 밖으로 빼 버리기 때문이에요.
② `volatile`은 매번 메인 메모리 기준으로 읽게 하고, 쓰기가 다른 스레드에 보이도록 보장해요.
③④ 10번 실행했더니 `volatile 없음 → true`가 **7번**, `false`가 3번 나왔어요. `volatile` 쪽은 10번 모두 `false`(정상 종료)였어요.

### 5.3 상태 있는 싱글톤 vs ThreadLocal — 🎬 그림의 코드

```java
public class StatefulBeanDemo {
    enum Grade { BASIC, VIP }
    record Member(String name, Grade grade) {}
    record Menu(String name, int price) {}

    // ❌ 상태를 가진 싱글톤 — 요청마다 바뀌는 값을 필드에 저장
    static class StatefulOrderService {
        private Member currentMember;                              // ① 모든 요청이 공유하는 필드

        String order(Member member, Menu menu) throws InterruptedException {
            this.currentMember = member;                           // ② 내 손님을 기록하고
            Thread.sleep(100);                                     // ③ DB·결제 호출 등으로 잠시 대기
            return Thread.currentThread().getName() + " → " + currentMember.name() + "님 " + menu.name(); // ④ 다시 읽기
        }
    }

    // ✅ 같은 일을 ThreadLocal로 — 스레드마다 자기 칸
    static class ThreadLocalOrderService {
        private static final ThreadLocal<Member> CURRENT = new ThreadLocal<>(); // ⑤

        String order(Member member, Menu menu) throws InterruptedException {
            CURRENT.set(member);
            try {
                Thread.sleep(100);
                return Thread.currentThread().getName() + " → " + CURRENT.get().name() + "님 " + menu.name();
            } finally {
                CURRENT.remove();                                  // ⑥ 다 쓰면 반드시 비우기
            }
        }
    }

    interface OrderCall { String call() throws InterruptedException; }

    static void twoRequests(String title, OrderCall taein, OrderCall minji) throws InterruptedException {
        System.out.println("[" + title + "]");
        Thread t1 = new Thread(() -> run(taein), "exec-1");
        Thread t2 = new Thread(() -> run(minji), "exec-2");
        t1.start(); Thread.sleep(30); t2.start();                  // 태인 요청 30ms 뒤 민지 요청
        t1.join(); t2.join();
    }

    static void run(OrderCall c) {
        try { System.out.println("  " + c.call()); } catch (InterruptedException e) { throw new RuntimeException(e); }
    }

    public static void main(String[] args) throws InterruptedException {
        Member taein = new Member("태인", Grade.VIP), minji = new Member("민지", Grade.BASIC);
        Menu americano = new Menu("아메리카노", 4_500), latte = new Menu("라떼", 5_000);

        var stateful = new StatefulOrderService();
        twoRequests("필드에 저장", () -> stateful.order(taein, americano), () -> stateful.order(minji, latte));

        var safe = new ThreadLocalOrderService();
        twoRequests("ThreadLocal에 저장", () -> safe.order(taein, americano), () -> safe.order(minji, latte));
    }
}
// 출력:
// [필드에 저장]
//   exec-1 → 민지님 아메리카노
//   exec-2 → 민지님 라떼
// [ThreadLocal에 저장]
//   exec-1 → 태인님 아메리카노
//   exec-2 → 민지님 라떼
```

①②③④ 태인 요청이 필드에 쓰고 100ms 기다리는 동안, 30ms 뒤 들어온 민지 요청이 필드를 덮어써요. 대기 시간을 일부러 넣었기 때문에 3번 실행 모두 같은 결과였어요. 실제 서버에서는 대기 시간이 들쭉날쭉해서 **가끔만** 터지고, 그래서 더 찾기 어려워요.
⑤ `ThreadLocal`은 보통 `static final`로 하나만 만들어요. 키는 하나, 값은 스레드마다예요.
⑥ `try`/`finally`로 감싸 **예외가 나도 반드시** 비워요.

> 하지만 이 예제의 **진짜 정답은 ThreadLocal이 아니에요.** `member`를 그냥 지역 변수(파라미터)로 쓰면 돼요. ThreadLocal은 "여러 계층을 지나는 동안 파라미터로 넘기기 곤란한 **맥락**"에만 써요. 5.7을 보세요.

### 5.4 ThreadLocal 누수 — 풀 스레드에 남은 이전 손님

```java
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class ThreadLocalLeakDemo {
    // 로그인한 손님 이름을 담는 보관함 (SecurityContextHolder를 아주 단순하게 흉내)
    static final ThreadLocal<String> LOGIN_USER = new ThreadLocal<>();

    static void handle(String requestName, String loginUser, boolean cleanUp) {
        if (loginUser != null) LOGIN_USER.set(loginUser);               // ① 로그인한 요청만 set
        try {
            System.out.println(requestName + " @ " + Thread.currentThread().getName()
                    + " → 현재 사용자 = " + LOGIN_USER.get());
        } finally {
            if (cleanUp) LOGIN_USER.remove();                           // ② 정리 여부
        }
    }

    static void scenario(boolean cleanUp) throws InterruptedException {
        System.out.println(cleanUp ? "[finally에서 remove()]" : "[remove() 안 함]");
        ExecutorService pool = Executors.newFixedThreadPool(1);          // ③ 스레드 1개를 재사용하는 풀
        pool.submit(() -> handle("요청1(태인)", "태인", cleanUp));
        pool.submit(() -> handle("요청2(비로그인)", null, cleanUp));      // ④ 로그인 안 한 손님
        pool.shutdown();
        pool.awaitTermination(1, TimeUnit.SECONDS);
    }

    public static void main(String[] args) throws InterruptedException {
        scenario(false);
        scenario(true);
    }
}
// 출력:
// [remove() 안 함]
// 요청1(태인) @ pool-1-thread-1 → 현재 사용자 = 태인
// 요청2(비로그인) @ pool-1-thread-1 → 현재 사용자 = 태인
// [finally에서 remove()]
// 요청1(태인) @ pool-2-thread-1 → 현재 사용자 = 태인
// 요청2(비로그인) @ pool-2-thread-1 → 현재 사용자 = null
```

③ 같은 스레드(`pool-1-thread-1`)가 두 요청을 차례로 처리해요. 톰캣 요청 스레드도 똑같이 재사용돼요.
④ 로그인하지 않은 손님인데 **태인으로 보여요.** 보안 사고예요. `remove()`를 넣으면 `null`이 돼요. 스프링 시큐리티가 요청이 끝날 때마다 `clearContext()`를 부르는 이유가 이거예요(8장).

### 5.5 스레드 풀이 일을 받는 순서

```java
import java.util.concurrent.*;

public class PoolDemo {
    public static void main(String[] args) throws InterruptedException {
        ThreadPoolExecutor pool = new ThreadPoolExecutor(
                2, 4,                                   // ① 기본 2명, 최대 4명
                60, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(2));           // ② 대기열 2칸
        for (int i = 1; i <= 7; i++) {
            int no = i;
            try {
                pool.execute(() -> sleep(300));         // ③ 주문 하나 = 0.3초 작업
                System.out.printf("주문%d 접수 → 일하는 스레드 %d명, 대기열 %d건%n",
                        no, pool.getPoolSize(), pool.getQueue().size());
            } catch (RejectedExecutionException e) {
                System.out.printf("주문%d 거절! (스레드 %d명 모두 바쁘고 대기열도 꽉 참)%n", no, pool.getPoolSize());
            }
        }
        pool.shutdown();
        pool.awaitTermination(5, TimeUnit.SECONDS);
    }
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }
}
// 출력:
// 주문1 접수 → 일하는 스레드 1명, 대기열 0건
// 주문2 접수 → 일하는 스레드 2명, 대기열 0건
// 주문3 접수 → 일하는 스레드 2명, 대기열 1건
// 주문4 접수 → 일하는 스레드 2명, 대기열 2건
// 주문5 접수 → 일하는 스레드 3명, 대기열 2건
// 주문6 접수 → 일하는 스레드 4명, 대기열 2건
// 주문7 거절! (스레드 4명 모두 바쁘고 대기열도 꽉 참)
```

①② 주문 1\~2는 **코어 스레드**, 3\~4는 **대기열**, 5\~6은 큐가 꽉 차서 **추가 스레드**, 7은 **거절**이에요. 4.4의 순서 그대로예요.
③ 출력은 순서대로 나오지만, 일하는 스레드 수는 타이밍에 따라 조금 다를 수 있어요.

### 5.6 CompletableFuture 기초 — 두 호출을 동시에

```java
import java.util.concurrent.*;

public class AsyncDemo {
    static int menuPrice()    { sleep(300); return 4_500; }   // 메뉴 서비스 호출 (0.3초)
    static int vipDiscount()  { sleep(300); return 1_000; }   // 할인 서비스 호출 (0.3초)

    public static void main(String[] args) {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        long start = System.nanoTime();

        CompletableFuture<Integer> price    = CompletableFuture.supplyAsync(AsyncDemo::menuPrice, pool);   // ①
        CompletableFuture<Integer> discount = CompletableFuture.supplyAsync(AsyncDemo::vipDiscount, pool); // ②
        int finalPrice = price.thenCombine(discount, (p, d) -> p - d)   // ③ 둘 다 끝나면 합치기
                              .join();                                   // ④ 결과 기다리기

        long ms = (System.nanoTime() - start) / 1_000_000;
        System.out.println("최종 금액 = " + finalPrice + "원, 걸린 시간 약 " + (ms / 100 * 100) + "ms대");
        pool.shutdown();
    }
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { throw new RuntimeException(e); } }
}
// 출력:
// 최종 금액 = 3500원, 걸린 시간 약 300ms대
```

①② `supplyAsync`는 작업을 **다른 스레드**에 맡기고 바로 `CompletableFuture`(나중에 채워질 결과 상자)를 돌려줘요. 실행기를 지정하지 않으면 공용 `ForkJoinPool.commonPool()`을 쓰니, 서버에서는 **실행기를 꼭 넘기세요**.
③ `thenCombine`은 두 결과가 모두 오면 합쳐요. 순서대로 부르면 0.6초, 동시에 부르면 0.3초대예요(3번 실행 모두 300ms대).
④ `join()`은 결과가 올 때까지 현재 스레드를 기다리게 해요. 이때 **ThreadLocal 맥락은 ①②의 스레드로 넘어가지 않아요.** 스프링에서 이를 다루는 `@Async`는 [[03-09_비동기와_스케줄링|03-09 비동기와 스케줄링]]에서 봐요.

### 5.7 ☕ Spring Café 실무 — 무상태 서비스와 스프링의 ThreadLocal 꺼내 쓰기

```java
@Service
public class OrderService {
    private final DiscountPolicy discountPolicy;                 // ① 다른 빈 — final, 바뀌지 않음
    private static final DateTimeFormatter RECEIPT_TIME =
            DateTimeFormatter.ofPattern("HH:mm:ss");             // ② 불변 객체 — 공유해도 안전

    public OrderService(DiscountPolicy discountPolicy) {
        this.discountPolicy = discountPolicy;
    }

    @Transactional
    public Order createOrder(Member member, Menu menu) {        // ③ 요청별 값은 파라미터로
        int discount = discountPolicy.discount(member, menu.price());   // ④ 지역 변수 — 스레드 스택
        boolean inTx = TransactionSynchronizationManager.isActualTransactionActive(); // ⑤
        String cashier = SecurityContextHolder.getContext().getAuthentication().getName(); // ⑥
        log.info("[{}] {} 주문, 처리자 {}, 트랜잭션 {}",
                LocalTime.now().format(RECEIPT_TIME), member.name(), cashier, inTx);
        return new Order(member.name(), menu.name(), menu.price(), discount);
    }
}
```

① 생성자 주입받은 다른 빈은 `final` 필드에 둬도 안전해요(그 빈도 무상태라면요).
② `SimpleDateFormat`은 내부 상태가 있어서 필드로 공유하면 깨져요. 불변인 `DateTimeFormatter`를 쓰세요.
③④ 요청마다 다른 값은 **파라미터와 지역 변수**로만 다뤄요. 이게 무상태 빈의 기본형이에요.
⑤ `@Transactional` 안이면 `true`예요. 트랜잭션 매니저가 **이 스레드**의 ThreadLocal에 트랜잭션 상태를 묶어 두었기 때문이에요.
⑥ 로그인 사용자도 이 스레드의 `SecurityContextHolder`에서 꺼내요(시큐리티 설정과 인증이 있다는 가정). `log`는 SLF4J 로거 필드라고 가정했어요(로거는 스레드 안전해요).

> [!example] 🧪 직접 해보기
> 1. 5.1의 `RaceDemo.java`를 5번 실행해 `int++` 값이 바뀌는지 보세요. 반복 횟수를 `1_000`으로 줄이면 거의 항상 맞게 나와요 — 버그가 **숨는** 거예요.
> 2. 5.4에서 `newFixedThreadPool(1)`을 `(2)`로 바꿔 보세요. 요청2가 다른 스레드를 받으면 `null`이 나와요. **스레드가 많을수록 누수가 가끔만 보인다**는 걸 확인할 수 있어요.
> 3. 5.5에서 큐를 `new LinkedBlockingQueue<>()`(무한)로 바꿔 보세요. 일하는 스레드가 **2명에서 늘지 않고** 모든 주문이 대기열에 쌓여요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "스프링 빈은 스프링이 알아서 스레드 안전하게 만들어 준다"
> **왜 그렇게 생각하기 쉬울까?** 스프링이 객체를 만들고 관리해 주니, 동시성도 챙겨 줄 것 같아요.
> ✅ **사실**: 싱글톤 스코프는 "객체를 **하나만 만들어 공유**한다"는 뜻일 뿐, 어떤 동기화도 해 주지 않아요. 같은 빈의 메서드를 여러 요청 스레드가 **동시에** 실행해요. 스레드 안전성은 빈을 **무상태로 설계**해서 개발자가 지켜야 해요. 요청마다 새 객체가 필요하면 `request` 스코프나 프로토타입을 쓸 수 있지만([[02-10_빈_스코프|02-10 빈 스코프]]), 대부분은 무상태 싱글톤이 정답이에요.

> [!failure] ❌ 오해 2: "`volatile`을 붙이면 `count++`도 안전하다"
> **왜 그렇게 생각하기 쉬울까?** "`volatile` = 멀티스레드용 키워드"라고 외우기 쉬워서요.
> ✅ **사실**: `volatile`은 **가시성**(바뀐 값이 보이는 것)만 보장하고 **원자성**은 보장하지 않아요. `count++`의 읽기·더하기·쓰기 사이에 다른 스레드가 끼어드는 건 그대로예요. 카운터는 `AtomicInteger`(또는 `LongAdder`)나 락을 쓰세요. `volatile`은 5.2처럼 "한 스레드가 쓰고 다른 스레드가 읽는 플래그"에 맞아요.

> [!failure] ❌ 오해 3: "ThreadLocal 키는 약한 참조라서 `remove()` 안 해도 메모리 누수가 없다"
> **왜 그렇게 생각하기 쉬울까?** JDK 소스에 `WeakReference`가 보이고, "GC가 알아서 치운다"는 설명을 듣기도 해요.
> ✅ **사실**: 약한 참조는 **키(`ThreadLocal` 객체)뿐이고** **값은 강한 참조**예요. 게다가 `ThreadLocalMap` 자바독은 "참조 큐를 쓰지 않으므로 낡은 항목은 테이블 공간이 부족해질 때만 제거가 보장된다(stale entries are guaranteed to be removed only when the table starts running out of space)"고 적어요. 스레드 풀 스레드는 죽지 않으니 값이 오래 남아요. 더 큰 문제는 메모리보다 **5.4처럼 다음 요청에 이전 값이 보이는 것**이에요. 그래서 규칙은 하나예요 — `set`했으면 `finally`에서 `remove()`.

> [!failure] ❌ 오해 4: "`@Async`나 `CompletableFuture`로 넘긴 코드에서도 로그인 사용자·트랜잭션이 그대로 보인다"
> **왜 그렇게 생각하기 쉬울까?** 같은 메서드 안에 코드가 이어져 있으니 같은 맥락처럼 보여요.
> ✅ **사실**: ThreadLocal은 **그 스레드**의 보관함이에요. 다른 스레드에서 실행되는 순간 `SecurityContextHolder.getContext()`는 빈 컨텍스트를, `TransactionSynchronizationManager`는 트랜잭션 없음을 돌려줘요. 넘기려면 실행기를 감싸서 복사해야 해요 — 스프링 `TaskDecorator`(4.3+), Micrometer Context Propagation 기반 `ContextPropagatingTaskDecorator`(6.1+), 시큐리티의 `DelegatingSecurityContextExecutor`. 트랜잭션은 **넘길 수 없고 넘겨서도 안 돼요**(커넥션은 한 스레드용). 자세히: [[03-09_비동기와_스케줄링|03-09]], [[12-05_SecurityContext|12-05]]

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 싱글톤 빈의 가변 필드 — 특히 `SimpleDateFormat`
> **증상**: 평소엔 멀쩡한데 트래픽이 몰릴 때만 날짜가 이상하게 찍히거나 `NumberFormatException`이 나요. 다른 손님 정보가 응답에 섞이기도 해요.
> **원인**: 빈 필드에 요청별 값(`currentMember`, `lastOrder`)이나 스레드 안전하지 않은 객체(`SimpleDateFormat`, `HashMap`, `ArrayList`)를 뒀어요.
> **해결**: 요청별 값은 파라미터·지역 변수로. 포매터는 불변 `DateTimeFormatter`. 공유 맵은 `ConcurrentHashMap`. 코드 리뷰에서 **"`final`이 아닌 인스턴스 필드"는** 일단 의심하세요.

> [!warning] ⚠️ 함정 2: 직접 만든 ThreadLocal에 `remove()` 누락
> **증상**: 로그인 안 한 요청에서 다른 사용자 이름이 보여요. 또는 운영 서버에서 재배포를 반복하면 메모리가 계속 늘어요.
> **원인**: 톰캣 요청 스레드는 재사용돼요. `set`만 하고 `remove`를 안 하면 값이 다음 요청까지 남고, 값이 애플리케이션 클래스 객체면 재배포 후에도 옛 클래스로더를 붙잡아요.
> **해결**: `set`은 **필터·인터셉터의 진입점 한 곳**에서만 하고, 같은 곳의 `finally`에서 `remove()`해요. 가능하면 직접 만들지 말고 스프링·시큐리티·로깅(MDC)이 제공하는 홀더를 쓰세요.

> [!warning] ⚠️ 함정 3: `Executors.newFixedThreadPool()`과 무한 대기열
> **증상**: 외부 API가 느려지자 응답 시간이 수십 초로 늘고, 결국 `OutOfMemoryError`.
> **원인**: `newFixedThreadPool`은 **크기 제한 없는 `LinkedBlockingQueue`를** 써요(JDK 소스 확인). 일이 끝없이 쌓여요. Spring Boot의 기본 비동기 실행기(`spring.task.execution.pool.*`)도 기본값이 코어 8, 큐 용량 `Integer.MAX_VALUE`라서 **사실상 스레드 8개 + 무한 큐**예요.
> **해결**: 큐 용량을 정하고(`queue-capacity`), 넘치면 어떻게 할지(거절·호출자 실행) 정책을 정하세요. 실행기는 직접 만들지 말고 스프링 빈(`ThreadPoolTaskExecutor`)으로 등록해 종료 시점까지 관리받아요.

> [!warning] ⚠️ 함정 4: 비동기로 넘기면서 맥락을 잃음
> **증상**: `@Async` 메서드의 로그에 요청 ID(MDC)가 비어 있고, 권한 검사가 익명 사용자로 실패해요.
> **원인**: 6장 오해 4 — ThreadLocal은 스레드를 건너가지 않아요.
> **해결**: `TaskDecorator`/`ContextPropagatingTaskDecorator`로 복사해요. 단, 복사한 맥락도 작업이 끝나면 **원래대로 되돌리도록** 데코레이터 안에서 `finally` 처리를 하세요.

**베스트 프랙티스**

- **빈은 무상태, 필드는 `final`** — 생성자 주입받은 협력 빈과 불변 객체만 필드에 둬요. 상태가 필요하면 DB·캐시·요청 스코프로 내보내요.
- **공유가 본질이면 범위를 좁게** — 락은 꼭 필요한 줄만 감싸고, 락 안에서 외부 API를 호출하지 마세요(다른 스레드가 모두 줄을 서요).
- **ThreadLocal은 '맥락'에만** — 비즈니스 데이터 전달에 쓰면 흐름이 숨어서 테스트·디버깅이 어려워져요. 진입점에서 set, 같은 곳에서 remove.
- **풀 크기는 측정으로** — 경험식으로 출발해 부하 테스트로 조정해요. 톰캣 스레드 수를 늘리기 전에 DB 커넥션 풀 크기와 함께 봐요.

---

## 8. 🔴 깊이 파기 — 내부 구현

JDK 21 소스(`openjdk/jdk21u`), Spring Framework 7.0.9, Spring Security 7.1.1, Tomcat 11.0.24 소스로 확인했어요.

> [!info]- 🔬 소스 코드로 확인 1 — ThreadLocal의 값은 사실 Thread 안에 있다 (펼치기)
> `ThreadLocal`은 값을 자기 안에 저장하지 않아요. **현재 스레드의 맵**에 자기 자신을 키로 넣어요.
> ```java
> public T get() {
>     return get(Thread.currentThread());
> }
> private T get(Thread t) {
>     ThreadLocalMap map = getMap(t);          // t.threadLocals 필드
>     if (map != null) {
>         ThreadLocalMap.Entry e = map.getEntry(this);   // 키 = 이 ThreadLocal 객체
>         if (e != null) { return (T) e.value; }
>     }
>     return setInitialValue(t);
> }
> ```
> - `Thread` 클래스에 `ThreadLocal.ThreadLocalMap threadLocals` 필드가 있어요. 그래서 스레드가 다르면 맵이 다르고, 값이 섞이지 않아요.
> - `ThreadLocalMap.Entry extends WeakReference<ThreadLocal<?>>`이고 `Object value`는 **일반(강한) 필드**예요. 키 `ThreadLocal` 객체가 GC되면 `entry.get() == null`인 '낡은 항목'이 되는데, 자바독은 이를 테이블 공간이 부족해질 때만 확실히 치운다고 적어요.
> - 맵은 **선형 탐사** 해시 테이블이에요. 초기 용량 `INITIAL_CAPACITY = 16`, 해시 증가값 `HASH_INCREMENT = 0x61c88647`(황금비 기반)로 키를 고르게 흩어요.
> - `withInitial(Supplier)`로 만들면 첫 `get()`에서 `initialValue()`가 불려요. `remove()` 후 다시 `get()`하면 또 불려요.
>
> 📁 `java.base/java/lang/ThreadLocal.java`, `java.base/java/lang/Thread.java`

> [!info]- 🔬 소스 코드로 확인 2 — @Transactional의 '같은 커넥션'은 ThreadLocal 덕분 (펼치기)
> `TransactionSynchronizationManager`에는 `static final` ThreadLocal이 여섯 개 있어요(`NamedThreadLocal`은 이름만 붙인 ThreadLocal).
> ```java
> private static final ThreadLocal<Map<Object, Object>> resources =
>         new NamedThreadLocal<>("Transactional resources");
> private static final ThreadLocal<Set<TransactionSynchronization>> synchronizations =
>         new NamedThreadLocal<>("Transaction synchronizations");
> private static final ThreadLocal<String> currentTransactionName = ...
> private static final ThreadLocal<Boolean> currentTransactionReadOnly = ...
> private static final ThreadLocal<Integer> currentTransactionIsolationLevel = ...
> private static final ThreadLocal<Boolean> actualTransactionActive = ...
> ```
> 흐름은 이래요.
> 1. `DataSourceTransactionManager#doBegin()`이 커넥션을 얻어 `setAutoCommit(false)` 한 뒤, `TransactionSynchronizationManager.bindResource(obtainDataSource(), connectionHolder)`로 **DataSource를 키로 현재 스레드에 묶어요**("Bind the connection holder to the thread").
> 2. `JdbcTemplate` 등이 쓰는 `DataSourceUtils.doGetConnection(dataSource)`는 먼저 `TransactionSynchronizationManager.getResource(dataSource)`를 확인해요. 있으면 **그 커넥션을 재사용**해요. 그래서 같은 스레드 안의 여러 DAO 호출이 한 트랜잭션이 돼요.
> 3. 커밋·롤백 후 `doCleanupAfterCompletion()`이 `unbindResource(obtainDataSource())`로 **스레드에서 떼어 내요**.
>
> 이 설계 때문에 `@Transactional` 메서드 안에서 새 스레드를 띄우면 그 스레드는 트랜잭션 밖이에요. 자세히: [[08-06_Transactional_동작_원리|08-06 @Transactional 동작 원리]]
>
> 📁 `spring-tx/.../support/TransactionSynchronizationManager.java`, `spring-jdbc/.../datasource/DataSourceTransactionManager.java`, `.../datasource/DataSourceUtils.java`

> [!info]- 🔬 소스 코드로 확인 3 — SecurityContextHolder와 RequestContextHolder는 누가 비울까 (펼치기)
> **SecurityContextHolder**는 전략 패턴이에요. 시스템 프로퍼티 `spring.security.strategy`가 없으면 `MODE_THREADLOCAL`이 기본이고, 구현은 `ThreadLocalSecurityContextHolderStrategy`예요.
> ```java
> final class ThreadLocalSecurityContextHolderStrategy implements SecurityContextHolderStrategy {
>     private static final ThreadLocal<Supplier<SecurityContext>> contextHolder = new ThreadLocal<>();
>     @Override
>     public void clearContext() {
>         contextHolder.remove();
>     }
>     // getContext(), setContext(), getDeferredContext() ...
> }
> ```
> 값이 `Supplier`인 이유는 세션에서 컨텍스트를 **필요할 때만 꺼내는(deferred)** 최적화 때문이에요. 비우는 곳은 두 군데예요. `SecurityContextHolderFilter#doFilter`의 `finally`에서 `clearContext()`, 그리고 맨 바깥 `FilterChainProxy`의 `finally`에서도 `clearContext()`를 불러요. 다른 모드로 `MODE_INHERITABLETHREADLOCAL`(자식 스레드에 복사), `MODE_GLOBAL`(JVM 전체 하나)이 있지만, 스레드 풀 환경에서 상속 모드는 **풀 스레드가 처음 만들어질 때의 값**을 물려받는 함정이 있어요.
>
> **RequestContextHolder**는 `NamedThreadLocal<RequestAttributes>`와 `NamedInheritableThreadLocal<RequestAttributes>` 두 개를 가져요. `FrameworkServlet#processRequest()`가 요청마다
> 1. 기존 값을 `previousAttributes`로 기억하고,
> 2. `initContextHolders()`로 새 `ServletRequestAttributes`를 넣고,
> 3. `doService()`(→ `DispatcherServlet`)를 실행한 뒤,
> 4. `finally`의 `resetContextHolders()`로 **이전 값으로 되돌려요**.
>
> 지우지 않고 '되돌리는' 이유는 포워드·인클루드처럼 서블릿이 중첩 호출될 때 바깥 요청의 값을 망가뜨리지 않기 위해서예요.
>
> 📁 `spring-security/core/.../context/SecurityContextHolder.java`, `.../ThreadLocalSecurityContextHolderStrategy.java`, `spring-security/web/.../context/SecurityContextHolderFilter.java`, `.../web/FilterChainProxy.java`, `spring-web/.../context/request/RequestContextHolder.java`, `spring-webmvc/.../servlet/FrameworkServlet.java`

> [!info]- 🔬 소스 코드로 확인 4 — ThreadPoolExecutor와 톰캣 TaskQueue의 차이 (펼치기)
> JDK `ThreadPoolExecutor#execute()`의 주석이 그대로 3단계예요.
> ```java
> int c = ctl.get();
> if (workerCountOf(c) < corePoolSize) {          // 1. 코어보다 적으면 새 스레드
>     if (addWorker(command, true)) return;
>     c = ctl.get();
> }
> if (isRunning(c) && workQueue.offer(command)) {  // 2. 큐에 넣기
>     ...
> }
> else if (!addWorker(command, false))             // 3. 큐가 거부하면 최대까지 스레드 추가
>     reject(command);                             //    그것도 안 되면 거절
> ```
> 핵심은 2번의 `workQueue.offer()`가 **false를 돌려줘야만** 3번으로 간다는 점이에요. 톰캣의 `org.apache.tomcat.util.threads.TaskQueue#offer()`는 이 점을 이용해, 현재 스레드 수가 최대보다 적고 놀고 있는 스레드가 없으면 **일부러 `false`를 돌려줘요**("if we have less threads than maximum force creation of a new thread"). 그래서 톰캣은 큐보다 **스레드를 먼저** 200개까지 늘려요. 요청 처리는 지연이 곧 사용자 경험이라, 대기열보다 스레드를 우선한 설계예요.
>
> 톰캣 요청 스레드 이름의 `-exec-`도 `AbstractEndpoint#createExecutor()`의 `new TaskThreadFactory(getName() + "-exec-", ...)`에서 와요.
>
> 📁 `java.base/java/util/concurrent/ThreadPoolExecutor.java`, `tomcat/java/org/apache/tomcat/util/threads/TaskQueue.java`, `.../tomcat/util/net/AbstractEndpoint.java`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | Java 1.0 | `Thread`, `synchronized`, `wait`/`notify` | 언어 차원의 스레드 지원 |
> | Java 1.2 | `ThreadLocal`, `InheritableThreadLocal` | 스레드별 저장소 |
> | 2003 | 스프링 `TransactionSynchronizationManager` (자바독 `@since 02.06.2003`) | 스프링 1.0 이전부터 ThreadLocal로 트랜잭션 자원을 묶음 |
> | Java 5 (2004) | `java.util.concurrent`(`ExecutorService`, `AtomicInteger`, 락), 새 자바 메모리 모델 | 스레드 풀·원자 연산이 표준으로 |
> | Spring 2.0 | `RequestContextHolder` | 어디서든 현재 요청 꺼내기 |
> | Java 8 (2014) | `CompletableFuture` | 콜백 조합형 비동기 |
> | Spring 4.3 | `TaskDecorator` | 비동기 실행 전후로 맥락 복사·정리 |
> | Security 5.7 | `SecurityContextHolderFilter` (옛 `SecurityContextPersistenceFilter`는 deprecated) | 컨텍스트를 자동 저장하지 않고 명시적으로 저장 |
> | Java 21 (2023) | 가상 스레드 정식 | 스레드 풀 모델의 전제가 바뀜 → [[01-08_가상_스레드\|01-08]] |
> | Spring 6.1 | `ContextPropagatingTaskDecorator`, `SimpleAsyncTaskExecutor#setVirtualThreads` | 맥락 전파 표준화, 가상 스레드 실행기 |
> | Spring 7.0 | `@ConcurrencyLimit`, `TransactionSynchronizationManager.bindSynchronizedResource()` | 풀 없는 가상 스레드 시대의 동시성 제한 → [[03-10_회복탄력성_Retryable\|03-10]] |
>
> 흐름을 보면, 스프링은 처음부터 **"요청 1개 = 스레드 1개"를 전제로 맥락을 ThreadLocal에 담는** 설계를 써 왔어요. 이 전제는 리액티브(스레드를 옮겨 다님, [[15-07_Context와_컨텍스트_전파\|15-07]])와 가상 스레드(스레드가 수백만 개, `ScopedValue` 등장)에서 다시 도전받고 있어요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - **빈은 하나, 스레드는 여럿**: 톰캣은 요청마다 풀에서 스레드를 꺼내 맡기고, 모든 스레드가 같은 싱글톤 빈을 동시에 실행해요.
> - **동시성 버그는 둘**: 원자성(`count++`가 깨짐 → `Atomic*`·락)과 가시성(바뀐 값이 안 보임 → `volatile`·락).
> - **스레드 풀 순서**: 코어 → 큐 → 최대 → 거절. 무한 큐면 최대는 쓰이지 않아요. 톰캣은 스레드를 먼저 늘려요.
> - **ThreadLocal**: 값은 `Thread` 안의 맵에, 키는 `ThreadLocal` 객체. 스프링은 트랜잭션 커넥션·로그인 사용자·현재 요청을 여기 담고 끝나면 비워요.
> - 🔑 **한 문장 암기**: "**빈에는 상태를 두지 말고, 스레드 주머니는 쓰고 나면 비워라.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[01-06_제네릭_람다_모던_자바|01-06 람다]], [[02-10_빈_스코프|02-10 싱글톤 스코프]]
- 이 장을 기반으로 하는 개념: [[01-08_가상_스레드|01-08 가상 스레드]] → [[01-10_서블릿과_서블릿_컨테이너|01-10 서블릿 컨테이너의 스레드 풀]] → [[03-09_비동기와_스케줄링|03-09 @Async와 맥락 전파]] → [[08-06_Transactional_동작_원리|08-06 트랜잭션 동기화]] → [[12-05_SecurityContext|12-05 SecurityContext]] → [[06-21_웹서버_스레드_모델과_성능|06-21 스레드 모델과 성능]]

---

## 11. 🏋️ 연습 문제

**문제 1. (버그 찾기)** 아래 빈은 운영에서 가끔 엉뚱한 할인 금액을 돌려줘요. 원인과 고친 코드를 말해 보세요.

```java
@Service
public class PriceService {
    private int lastDiscount;
    private final DiscountPolicy discountPolicy;
    public PriceService(DiscountPolicy discountPolicy) { this.discountPolicy = discountPolicy; }

    public int finalPrice(Member member, Menu menu) {
        lastDiscount = discountPolicy.discount(member, menu.price());
        return menu.price() - lastDiscount;
    }
}
```

> [!success]- 정답과 해설
> `lastDiscount`가 **싱글톤 빈의 가변 필드**예요. 태인(VIP) 요청이 `1000`을 쓰고 `return` 하기 직전에 민지(BASIC) 요청이 `0`을 쓰면, 태인은 `4500 - 0 = 4500`을 받아요. 지역 변수로 바꾸면 끝이에요.
> ```java
> public int finalPrice(Member member, Menu menu) {
>     int discount = discountPolicy.discount(member, menu.price());
>     return menu.price() - discount;
> }
> ```

**문제 2. (출력 예측)** `ThreadPoolExecutor(1, 3, 60, SECONDS, new ArrayBlockingQueue<>(1))`에 0.5초짜리 작업을 동시에 5개 `execute`하면, 각 작업은 어떻게 처리될까요?

> [!success]- 정답과 해설
> 작업1 → **코어 스레드**(1명). 작업2 → **큐**(1칸). 작업3 → 큐가 꽉 차서 **스레드 추가**(2명). 작업4 → **스레드 추가**(3명, 최대). 작업5 → **거절**(`RejectedExecutionException`). 코어 → 큐 → 최대 → 거절 순서예요.

**문제 3. (설계 선택)** 요청마다 '요청 ID'를 만들어 서비스·리포지토리 로그에 모두 찍고 싶어요. (A) 모든 메서드에 `requestId` 파라미터 추가, (B) 필터에서 ThreadLocal(MDC)에 넣고 꺼내 쓰기 중 무엇이 낫고, 반드시 지켜야 할 규칙은?

> [!success]- 정답과 해설
> 로그 상관관계 ID처럼 **비즈니스와 무관한 횡단 맥락**은 (B)가 적합해요. SLF4J의 MDC가 바로 ThreadLocal 기반이에요. 규칙은 두 가지예요. ① **필터의 `finally`에서 반드시 제거**(`MDC.remove`/`clear`) — 안 하면 다음 요청 로그에 이전 ID가 찍혀요. ② `@Async`·`CompletableFuture`로 넘길 땐 `TaskDecorator` 등으로 **복사**해야 해요. 반대로 주문 금액처럼 비즈니스 로직이 쓰는 값은 (A) 파라미터로 드러내는 게 좋아요.

**문제 4. (출력 예측)** 5.4의 `ThreadLocalLeakDemo`에서 `scenario(false)`의 요청2를 `pool.submit(() -> handle("요청2(민지)", "민지", false))`로 바꾸면 출력은? 이 경우 누수가 '안전'하다고 할 수 있을까요?

> [!success]- 정답과 해설
> `요청2(민지) @ pool-1-thread-1 → 현재 사용자 = 민지`예요. 요청2가 `set`으로 덮어쓰니 이번엔 문제가 안 보여요. 하지만 안전하지 않아요. **값을 set하지 않는 경로**(비로그인 요청, 예외로 set 전에 빠진 경우)가 하나라도 있으면 이전 값이 새어 나와요. 누수 버그가 "가끔만" 보이는 이유예요.

---

## 12. 🎤 면접 질문

> [!question]- Q. 스프링 싱글톤 빈은 스레드 안전한가요?
> 스프링이 스레드 안전성을 보장해 주지는 않습니다. 싱글톤 스코프는 컨테이너에 객체를 하나만 두고 공유한다는 뜻이고, 톰캣의 여러 요청 스레드가 같은 빈의 메서드를 동시에 실행합니다. 그래서 빈을 무상태로 설계해야 합니다. 요청별 값은 파라미터와 지역 변수(스레드 스택)로 다루고, 필드에는 생성자 주입받은 다른 빈이나 불변 객체만 `final`로 둡니다. 예를 들어 `OrderService`가 '현재 손님'을 필드에 저장하면 동시 요청에서 다른 손님 정보가 섞입니다.
>
> ↳ **꼬리 질문**: 그럼 상태가 꼭 필요하면요? → 공유가 본질인 값은 `AtomicInteger`·`ConcurrentHashMap`·락으로 보호하고, 여러 서버에 걸친 값은 DB·Redis로 옮깁니다. 요청 단위 상태는 `request` 스코프 빈이나 ThreadLocal을 고려합니다.

> [!question]- Q. `synchronized`와 `volatile`의 차이는요?
> `synchronized`는 한 번에 한 스레드만 블록에 들어가게 해서 원자성과 가시성을 모두 보장합니다. `volatile`은 변수의 읽기·쓰기가 다른 스레드에 바로 보이도록(happens-before) 보장하지만 원자성은 보장하지 않습니다. 그래서 `volatile int count`에 `count++`를 해도 증가가 유실됩니다. `volatile`은 종료 플래그처럼 한 스레드가 쓰고 여럿이 읽는 값에 쓰고, 카운터는 `AtomicInteger`를 씁니다.
>
> ↳ **꼬리 질문**: `AtomicInteger`는 락 없이 어떻게 원자적인가요? → CPU의 CAS 명령으로 "기대값과 같을 때만 교체"를 한 번에 하고, 실패하면 재시도합니다.

> [!question]- Q. ThreadLocal은 무엇이고 스프링은 어디에 쓰나요?
> 스레드마다 독립된 값을 저장하는 클래스입니다. 실제 값은 각 `Thread` 객체의 `threadLocals` 맵에 `ThreadLocal` 객체를 키로 저장됩니다. 스프링은 요청·트랜잭션 맥락을 메서드 파라미터 없이 전달하려고 씁니다. `TransactionSynchronizationManager`가 트랜잭션 커넥션을 스레드에 바인딩해서 같은 트랜잭션 안의 DAO들이 같은 커넥션을 쓰고, `SecurityContextHolder`가 로그인 사용자를, `RequestContextHolder`가 현재 HTTP 요청을 보관합니다.
>
> ↳ **꼬리 질문**: 스레드 풀 환경에서 주의할 점은? → 스레드가 재사용되므로 반드시 `finally`에서 `remove()`해야 합니다. 안 하면 다음 요청에 이전 사용자 정보가 노출되고, 값이 클래스로더를 잡아 메모리 누수가 생길 수 있습니다. 스프링 시큐리티도 필터의 `finally`에서 `clearContext()`를 호출합니다.
>
> ↳ **꼬리 질문 2**: `@Async` 메서드에서 SecurityContext가 비어 있는 이유는? → 다른 스레드에서 실행되기 때문입니다. `DelegatingSecurityContextExecutor`나 `TaskDecorator`로 맥락을 복사해야 합니다.

> [!question]- Q. 스레드 풀 크기는 어떻게 정하나요?
> CPU 위주 작업은 코어 수 정도, I/O 대기가 많은 작업은 `코어 수 × (1 + 대기 시간/계산 시간)`을 출발점으로 잡고 부하 테스트로 조정합니다. 이때 하위 자원(DB 커넥션 풀, 외부 API 동시 호출 한도)도 함께 봐야 합니다. 또 `ThreadPoolExecutor`는 큐가 꽉 차야 최대 크기까지 늘리므로, 무한 큐를 쓰면 최대 크기 설정이 무의미해진다는 점을 주의합니다.
>
> ↳ **꼬리 질문**: 톰캣 기본 스레드 수는? → Spring Boot 기본값으로 최대 200(`server.tomcat.threads.max`), 최소 유휴 10입니다. 톰캣은 큐보다 스레드를 먼저 늘리는 자체 `TaskQueue`를 씁니다.

---

## ✅ 셀프 체크

- [ ] 프로세스·스레드·컨텍스트 스위칭을 카페 비유와 실제 동작(스택·힙)으로 설명할 수 있다
- [ ] 원자성과 가시성 문제를 구분하고 `synchronized`·`volatile`·`AtomicInteger` 중 알맞은 것을 고를 수 있다
- [ ] 스레드 풀의 처리 순서(코어 → 큐 → 최대 → 거절)와 크기 결정 근거를 말할 수 있다
- [ ] 상태를 가진 싱글톤 빈의 버그를 재현하고 무상태로 고칠 수 있다
- [ ] ThreadLocal의 저장 위치와 스프링 사용처 3곳을 말하고, `finally`에서 `remove()`해야 하는 이유를 설명할 수 있다

## 📚 참고 자료

- [Spring Security Reference — Servlet Authentication Architecture (SecurityContextHolder)](https://docs.spring.io/spring-security/reference/servlet/authentication/architecture.html) — 확인 2026-10-22
- [Spring Boot Reference — Task Execution and Scheduling](https://docs.spring.io/spring-boot/reference/features/task-execution-and-scheduling.html) — 확인 2026-10-22
- [Apache Tomcat 11 — The HTTP Connector (maxThreads · minSpareThreads · acceptCount)](https://tomcat.apache.org/tomcat-11.0-doc/config/http.html) — 확인 2026-10-22
- [Oracle — Virtual Threads (ThreadLocal 캐싱 주의 포함)](https://docs.oracle.com/en/java/javase/24/core/virtual-threads.html) — 확인 2026-10-22
- 소스 대조: JDK 21(`openjdk/jdk21u`) — `ThreadLocal`, `ThreadLocal.ThreadLocalMap.Entry`, `Thread#threadLocals`, `ThreadPoolExecutor#execute`, `Executors#newFixedThreadPool` · `spring-framework` v7.0.9 — `TransactionSynchronizationManager`, `DataSourceTransactionManager#doBegin/doCleanupAfterCompletion`, `DataSourceUtils#doGetConnection`, `RequestContextHolder`, `FrameworkServlet#processRequest`, `NamedThreadLocal`, `ContextPropagatingTaskDecorator`, `ThreadPoolTaskExecutor` · `spring-security` 7.1.1 — `SecurityContextHolder`, `ThreadLocalSecurityContextHolderStrategy`, `SecurityContextHolderFilter`, `FilterChainProxy` · `spring-boot` v4.1.1 — `TomcatServerProperties.Threads`, `TaskExecutionProperties` · Tomcat 11.0.24 — `TaskQueue#offer`, `AbstractEndpoint#createExecutor`
- 예제 실행: `RaceDemo`, `VisibilityDemo`, `StatefulBeanDemo`, `ThreadLocalLeakDemo`, `PoolDemo`, `AsyncDemo` — OpenJDK 21.0.12, CPU 2개 환경

---

⬅️ 이전: [[01-06_제네릭_람다_모던_자바|01-06 제네릭 · 람다 · 함수형 인터페이스 · Record]] · 🗺 [[01-00_Java와_웹_기초_개요|파트 지도]] · ➡️ 다음: [[01-08_가상_스레드|01-08 가상 스레드(Virtual Threads)와 구조적 동시성]]
