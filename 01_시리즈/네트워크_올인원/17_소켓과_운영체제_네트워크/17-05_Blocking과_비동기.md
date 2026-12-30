---
id: "17-05"
title: "Blocking과 비동기"
part: "17 소켓과 운영체제 네트워크"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, Linux 6.18, JDK 25"
tags: [network]
aliases: [Blocking, Non-blocking, Synchronous, Asynchronous, 블로킹, 논블로킹, 동기, 비동기, EAGAIN, O_NONBLOCK, CompletableFuture, 콜백]
---

# 17-05. Blocking과 비동기

**"비동기로 바꿨는데 왜 안 빨라지죠?"**

> **한 문장 답**: 기다리는 일이 없어진 것이 아니라 **다른 스레드가 대신** 기다리고 있어서요.

![[네트워크_17-05_대표.svg]]

**기억할 세 줄**

1. Blocking은 "부르면 **언제 돌아오나**", 비동기는 "끝난 것을 **누가 챙기나**"예요. 다른 질문이에요.
2. 안 자고 계속 물으면 빨라지지 않고 **CPU만** 태워요.
3. 답이 오는 시간은 어느 방법이나 같아요. 달라지는 것은 **묶이는 스레드 수**예요.

## 0. 학습 정보

- **목표**
  - Blocking과 Non-blocking, 동기와 비동기를 두 질문으로 나눠 설명해요.
  - 비동기로 감싼 코드가 정말로 나아졌는지 판단해요.
  - 내 서비스에 알맞은 방법을 까닭과 함께 골라요.
- **선행 지식**: [[17-01_사용자_공간과_커널_공간|17-01 사용자 공간과 커널 공간]], [[17-03_소켓_버퍼|17-03 소켓 버퍼]]
- **난이도**: 보통
- **관련 장**: [[17-06_입출력_다중화와_epoll|17-06 입출력 다중화와 epoll]], [[17-07_io_uring과_Proactor|17-07 io_uring과 Proactor]], [[18-05_요청당_스레드와_이벤트_루프와_가상_스레드|18-05 요청당 스레드와 이벤트 루프와 가상 스레드]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| Blocking과 Non-blocking | 5 | 5 | 2 | 5 | 4 |
| 동기와 비동기 | 5 | 5 | 2 | 5 | 4 |
| 비동기로 감싸기의 한계 | 3 | 5 | 2 | 4 | 5 |

## 1. 한 문장 정의

- **Blocking은** 할 수 있을 때까지 함수가 안 돌아오고 스레드가 자는 방식이에요. **Non-blocking은** 지금 못 하면 "아직"이라고 바로 돌아오는 방식이에요.
- **동기**(Synchronous)는 부른 쪽이 결과를 직접 챙기는 방식이에요. **비동기**(Asynchronous)는 맡겨 두면 끝났을 때 알려 주는 방식이에요.

## 2. 쉽게 이해하기

> [!tip] 비유: 카페에서 커피 받기
> - 카운터 앞에 **서서 기다려요**: Blocking이에요.
> - 1초마다 "나왔어요?" 하고 **물으러 가요**: Non-blocking이에요. 내가 계속 챙겨요.
> - 진동벨을 받고 **자리에서 일해요**: 비동기예요.

**비유와 다른 점**은 커피가 나오는 시간이에요. 진동벨을 받아도 커피가 **빨리 나오지는 않아요.** 그동안 다른 일을 할 수 있을 뿐이에요.

## 3. 등장 배경

스레드가 기다리는 방식은 읽기 쉽지만, 손님 1만 명이면 자는 스레드가 1만 개예요. 메모리가 모자라고 한꺼번에 깨면 문맥 교환이 몰려요. 그래서 적은 스레드로 많이 기다리는 방법이 필요했고, 먼저 **안 자는 소켓**이, 그다음에 **한꺼번에 알려 주는 창구**([[17-06_입출력_다중화와_epoll|17-06 입출력 다중화와 epoll]])가 나왔어요.

## 4. 핵심 개념

### 4.1 두 가지를 따로 물어요

![[네트워크_17-05_두_질문.svg]]

| 질문 | 답 | 자바의 예 |
|---|---|---|
| 부르면 언제 돌아오나 | 끝나야: Blocking | `InputStream.read()` |
| | 바로: Non-blocking | `configureBlocking(false)` 뒤의 `read()` |
| 끝난 것을 누가 챙기나 | 내가: 동기 | 돌아온 값을 보고 다시 부름 |
| | 알려 줘요: 비동기 | `CompletionHandler`, `sendAsync().thenAccept()` |

**Non-blocking과 비동기의 차이는** "아직"이라는 답을 받은 다음이에요. Non-blocking은 내가 다시 불러야 하고, 비동기는 저쪽이 나를 불러요.

**정확히 말하면** 이 낱말들은 책마다 선을 조금씩 다르게 그어요. 특히 "끝나야 돌아오는데 알려 주기도 하는" 칸은 자료마다 다른 예가 들어 있어요. 면접에서는 낱말보다 **두 질문**으로 설명하면 안전해요.

### 4.2 안 자면 CPU를 태워요

![[네트워크_17-05_쓴_CPU.svg]]

안 자고 계속 물으면 300ms 동안 `read`를 110만 번 불러요. 답이 온 시각은 자면서 기다린 것과 같아요. CPU 하나만 통째로 썼어요.

그래서 Non-blocking 소켓은 혼자 쓰지 않아요. "준비되면 깨워 줘"라고 부탁하고 자는 창구와 **짝으로** 써요.

### 4.3 감싼다고 기다림이 없어지지 않아요

![[네트워크_17-05_감싸기.svg]]

300ms씩 기다리는 일 열두 개를 `CompletableFuture.runAsync`로 감쌌어요. 풀을 안 정하면 자바 전체가 함께 쓰는 풀을 써요. CPU가 4개인 컴퓨터에서 스레드는 **3개**였어요. 세 개씩 네 번, 1,206ms가 걸렸어요.

부른 쪽은 3ms 만에 돌아왔으니 비동기는 맞아요. 하지만 안에서 하는 일이 Blocking이라 스레드가 그대로 묶여요. 게다가 이 풀을 쓰는 **다른 코드까지** 함께 밀려요.

## 5. 내부 구조

### 5.1 소켓마다 켜는 깃발이에요

Non-blocking은 소켓에 붙는 깃발(`O_NONBLOCK`) 하나예요. 켜면 자야 할 자리에서 자지 않고 -1과 `EAGAIN`을 돌려줘요. 자바의 `configureBlocking(false)`를 strace로 보면 이래요.

```text
fcntl(5, F_SETFL, O_RDWR|O_NONBLOCK) = 0
read(5, 0x7fa3dc001b50, 10) = -1 EAGAIN (Resource temporarily unavailable)
```

자바에서는 예외가 아니라 `read()`가 **0을** 돌려줘요. -1(상대가 닫음)과 헷갈리지 않게 조심해요.

### 5.2 자바의 비동기 소켓은 속에서 epoll을 써요

`AsynchronousSocketChannel`은 앱이 보기에는 비동기예요. 그런데 리눅스에서 strace로 보면 `epoll_wait`가 나와요. 자바가 "준비됐다"는 알림을 받아 대신 읽고, 끝나면 우리 함수를 불러 주는 거예요. 커널이 끝까지 해 주는 방식은 [[17-07_io_uring과_Proactor|17-07 io_uring과 Proactor]]에서 봐요.

## 6. 내부 동작 원리

셋에게 묻고 답을 기다리는 300ms 동안의 모습이에요.

| 방법 | 묶인 스레드 | 커널에 부탁한 `read` | 걸린 시간 |
|---|--:|--:|--:|
| 하나씩 기다리기 | 1 | 3번 | 605ms |
| 스레드 셋이 기다리기 | **3** | 3번 | 302ms |
| 안 자고 계속 묻기 | 1(CPU 100%) | 1,115,170번 | 301ms |
| 끝나면 알려 달라기 | 0 | 3번 | 302ms |

605ms가 302ms가 된 까닭은 비동기가 아니라 **동시에** 물었기 때문이에요. 스레드 셋을 써도 똑같이 빨라졌어요. 비동기가 아낀 것은 시간이 아니라 스레드예요.

> [!note]- 더 깊이: 가상 스레드는 어느 쪽인가요
> 우리 코드에서는 Blocking처럼 보여요. `read()`가 끝나야 다음 줄로 가요. 그런데 자바 21부터의 가상 스레드는 소켓에서 기다릴 때 **운영체제의 스레드를 놓아줘요.** 안에서는 Non-blocking 소켓과 epoll이 돌아요.
> 같은 실험에서 가상 스레드 열두 개는 308ms였어요. 읽기 쉬운 코드로 비동기만큼 스레드를 아낄 수 있어요. 자세한 것은 [[18-05_요청당_스레드와_이벤트_루프와_가상_스레드|18-05 요청당 스레드와 이벤트 루프와 가상 스레드]]에 있어요.

> [!note]- 더 깊이: 파일에는 Non-blocking이 거의 안 통해요
> 디스크의 보통 파일에 `O_NONBLOCK`을 켜도 `read`는 디스크를 기다려요. "준비됐나"를 물어도 늘 준비됐다고 해요. 그래서 Netty나 Node.js는 소켓은 epoll로, 파일은 **따로 둔 스레드**로 처리해요. 리눅스에서 이 둘을 하나로 합친 것이 io_uring이에요([[17-07_io_uring과_Proactor|17-07 io_uring과 Proactor]]).

## 7. 시각화

```mermaid
sequenceDiagram
    participant A as 앱의 스레드
    participant K as 커널
    rect rgb(255, 240, 230)
    A->>K: read(), Blocking
    Note over A: 300ms 잠
    K-->>A: 데이터
    end
    rect rgb(230, 240, 255)
    A->>K: read(), Non-blocking
    K-->>A: 아직(EAGAIN)
    A->>K: 또 read()
    K-->>A: 데이터
    end
    rect rgb(232, 250, 236)
    A->>K: 읽어 줘, 끝나면 불러 줘
    Note over A: 다른 일
    K-->>A: 끝났음, 데이터
    end
```

## 8. 실제 데이터 예시

`Ways.java`의 출력이에요. `CPU`는 그동안 쓴 CPU 시간이고 10ms 단위로만 재져요.

```text
하나씩 기다리기          605ms   read         3번   CPU  20ms
스레드 셋이 기다리기     302ms   read         3번   CPU  10ms
안 자고 계속 묻기        301ms   read 1,115,170번   CPU 320ms
끝나면 알려 달라기       302ms   read         3번   CPU   0ms
```

**계속 묻기의 CPU 사용률**: 320 ÷ 301 = 1.06이에요. CPU 하나를 꽉 쓰고, 자바의 다른 스레드가 조금 더 썼어요.

**풀의 스레드 수로 시간 어림하기**: 일 12개 ÷ 스레드 3개 = 네 번, 네 번 × 300ms = 1,200ms예요. 잰 값은 1,206ms예요.

## 9. 실제 코드 및 설정 예시

**코드: 세 곳에 동시에 묻는 가장 쉬운 방법.** 자바 21부터예요. `findUser` 같은 함수는 그냥 Blocking이어도 돼요.

```java
try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
    var user = pool.submit(() -> findUser(id));
    var orders = pool.submit(() -> findOrders(id));
    var points = pool.submit(() -> findPoints(id));
    return new Page(user.get(), orders.get(), points.get());
}
```

**코드: 콜백으로 묻기.** `sendAsync`는 바로 돌아와요. 아래 줄의 `thenAccept` 안은 **나중에, 다른 스레드에서** 실행돼요.

```java
client.sendAsync(request, BodyHandlers.ofString())
      .orTimeout(3, TimeUnit.SECONDS)
      .thenApply(HttpResponse::body)
      .thenAccept(body -> save(body))
      .exceptionally(e -> { log.warn("실패", e); return null; });
```

`exceptionally`가 없으면 오류가 **아무 데도 안 나와요.** 예외가 부른 스레드로 올라가지 않기 때문이에요.

**코드: 기다리는 일에는 풀을 꼭 정해요.**

```java
// 나쁨: 자바 전체가 함께 쓰는 풀을 막아요
CompletableFuture.supplyAsync(() -> callBank(id));
// 좋음: 은행 호출만 맡는 풀. 크기가 곧 동시에 부르는 한도예요
CompletableFuture.supplyAsync(() -> callBank(id), bankPool);
```

## 10. 장점과 단점

| 방법 | 장점 | 단점 |
|---|---|---|
| Blocking + 스레드 | 읽기 쉬워요. 오류의 흐름이 보여요 | 기다리는 수만큼 스레드가 묶여요 |
| Non-blocking만 | 다른 일을 끼울 수 있어요 | 계속 물으면 CPU를 태워요 |
| 비동기(콜백) | 적은 스레드로 많이 기다려요 | 흐름을 따라가기 어렵고, 오류와 취소를 직접 챙겨요 |
| 가상 스레드 | 읽기 쉽고 스레드를 아껴요 | 자바 21부터예요. DB 연결처럼 **다른 한도**는 그대로예요 |

## 11. 관련 기술과 비교

| 기준 | 동시성(Concurrency) | 병렬(Parallelism) | 비동기 |
|---|---|---|---|
| 뜻 | 여러 일이 겹쳐서 진행돼요 | 같은 순간에 정말로 함께 돌아요 | 끝난 것을 나중에 알려 줘요 |
| CPU 하나로 되나 | 돼요 | 안 돼요 | 돼요 |
| 예 | 스레드 하나가 연결 1만 개 | CPU 8개로 이미지 변환 | `sendAsync` |

기다리는 일이 많으면 동시성이, 계산이 많으면 병렬이 도와줘요. 계산만 하는 일을 비동기로 바꿔도 빨라지지 않아요.

## 12. 실제 서비스 적용 사례

- **Spring MVC**: 요청마다 스레드 하나가 Blocking으로 일해요. 대부분의 서비스에는 이것으로 충분해요.
- **Spring WebFlux와 Netty**: 적은 스레드가 돌아가며 일해요. 그 안에서 Blocking을 **한 번이라도** 부르면 같은 스레드의 손님이 모두 멈춰요.
- **Node.js**: 자바스크립트는 스레드 하나에서 돌아요. 큰 JSON을 만드는 계산도 다른 손님을 멈추게 해요.

## 13. 장애 상황과 해결 방법

### 13.1 WebFlux로 바꿨더니 더 느려졌어요

**상황**: 부하가 조금만 올라도 모든 API가 함께 느려져요. CPU는 낮아요.

**원인**: 이벤트 루프 안에서 JDBC를 불렀어요. JDBC는 Blocking이라 루프의 스레드가 쿼리마다 자요.

**확인**: `jstack`에서 `reactor-http`로 시작하는 스레드가 소켓 읽기에 멈춰 있어요. 시험 환경에서는 BlockHound가 부른 자리를 알려 줘요.

**임시 해결**: 그 호출을 `boundedElastic`처럼 기다려도 되는 풀로 옮겨요. **근본 해결**: Blocking 라이브러리가 많으면 MVC와 가상 스레드로 돌아가요. **재발 방지**: 시험에 BlockHound를 넣어요.

### 13.2 외부 API 하나가 느려지자 상관없는 기능까지 멈췄어요

**상황**: 추천 API가 느려진 날, 엑셀 만들기도 멈췄어요.

**원인**: 둘 다 풀을 안 정한 `supplyAsync`를 썼어요. 함께 쓰는 풀의 스레드가 추천 API를 기다리느라 다 묶였어요. `parallelStream`도 같은 풀이에요.

**확인**: `jstack`에서 `ForkJoinPool.commonPool-worker` 스레드가 모두 같은 곳에 멈춰 있어요.

**임시 해결**: 추천 호출의 시간 한도를 줄여요. **근본 해결**: 기다리는 일마다 풀을 따로 줘요. **재발 방지**: 풀을 안 넘긴 `supplyAsync`를 검사 도구로 막아요.

### 13.3 아무 일도 없는데 CPU 하나가 100%예요

**상황**: 손님이 없는 새벽에도 CPU 하나가 꽉 차 있어요.

**원인**: Non-blocking `read`가 0을 돌려주는데 쉬지 않고 다시 불러요.

**확인**: `strace -c`에 `EAGAIN` 오류가 1초에 수십만 번이에요.

**임시 해결**: 되풀이하는 사이에 짧게 쉬게 해요. **근본 해결**: `Selector`로 준비됐을 때만 깨요([[18-02_Java_NIO와_Selector|18-02 Java NIO와 Selector]]). **재발 방지**: 손님이 없을 때의 CPU를 배포 시험에서 확인해요.

## 14. 자주 하는 오해

- **"Non-blocking은 빠르다."** 답이 오는 시간은 같아요. 적은 스레드로 많이 받을 수 있는 거예요.
- **"비동기는 스레드를 여럿 쓰는 것이다."** 스레드 하나로도 비동기를 해요. 여럿이 자면서 기다리는 것은 Blocking이에요.
- **"`@Async`를 붙이면 자원을 안 쓴다."** 다른 풀의 스레드가 대신 묶여요.
- **"WebFlux가 MVC보다 좋다."** 처음부터 끝까지 Non-blocking일 때만 이득이 있어요.

## 15. 실습

**환경**: Docker. [[17-01_사용자_공간과_커널_공간|17-01 사용자 공간과 커널 공간]]의 상자를 써요.

**준비: 켜요.**

```bash
cd _examples/17-01 && . ./lib.sh && up
```

**네 가지 방법: 하나씩만 600ms, 나머지는 300ms예요.** `read` 횟수와 CPU를 함께 봐요. 횟수는 컴퓨터마다 달라요.

```bash
box java /ex/17-05/Ways.java
```

**속 들여다보기: "아직"이라는 답이 수천 번 나와요.** strace가 느리게 만들어서 횟수는 훨씬 줄어요.

```bash
box strace -f -o s.txt -e trace=read,fcntl java /ex/17-05/Ways.java
box grep -c EAGAIN s.txt; box grep -m2 O_NONBLOCK s.txt
```

**감싸기: 함께 쓰는 풀은 1,200ms, 스레드가 넉넉하면 300ms예요.** 첫 줄에 이 컴퓨터의 풀 크기가 나와요.

```bash
box java /ex/17-05/Wrap.java
```

**정리**: `down`

## 16. 핵심 요약

- 언제 돌아오나(Blocking)와 누가 챙기나(비동기)는 다른 질문이에요.
- 비동기는 시간이 아니라 스레드를 아껴요. 시간을 줄이는 것은 동시에 묻는 일이에요.
- 비동기로 감싼 Blocking은 다른 스레드를 묶어요.
- 계속 묻기는 준비를 알려 주는 창구와 함께 써요.

- 실무에서 특히: 기다리는 일에는 풀을 따로 주고 크기를 정해요.
- 면접에서 특히: 두 질문으로 나눠 설명하고 자바의 예를 하나씩 들어요.
- 장애 분석에서 특히: 이벤트 루프와 함께 쓰는 풀이 어디서 자는지 봐요.

## 17. 이해도 검증

1. **(객관식)** `sendAsync().thenAccept()`에 맞는 설명은?
   ① 끝나야 돌아오고 내가 챙김 ② 바로 돌아오고 알려 줌 ③ 바로 돌아오고 내가 계속 물음 ④ 끝나야 돌아오고 알려 줌
2. **(단답형)** Non-blocking 소켓에 읽을 것이 없을 때 리눅스가 주는 오류의 이름은?
3. **(단답형)** 풀을 정하지 않은 `CompletableFuture.supplyAsync`가 쓰는 풀은?
4. **(계산)** 200ms 걸리는 호출 40개를 스레드 8개짜리 풀에서 해요. 몇 ms가 걸리나요?
5. **(계산)** 요청마다 외부 API를 500ms 기다려요. 스레드가 200개면 1초에 몇 개까지 받나요?
6. **(서술형)** Non-blocking과 비동기의 차이를 "아직"이라는 답을 받은 뒤로 설명해 보세요.
7. **(동작 원리)** 하나씩 물으면 605ms, 동시에 물으면 302ms인 까닭은? 비동기여서 빨라진 건가요?
8. **(장애 분석)** `@Async`를 붙인 메일 보내기가 밀려서 회원 가입 뒤 10분 만에 메일이 와요. 무엇을 보나요?
9. **(설계)** 화면 하나에 외부 API 다섯 개가 필요해요. 셋은 꼭 있어야 하고 둘은 없어도 돼요. 어떻게 부르나요?

> [!success]- 정답과 해설
> 1. **`sendAsync`의 성질**: 바로 돌아오고, 끝나면 알려 줘요.
> 2. **읽을 것이 없을 때의 오류**: `EAGAIN`이에요. `EWOULDBLOCK`도 리눅스에서는 같은 값이에요.
> 3. **안 정했을 때의 풀**: 자바 전체가 함께 쓰는 `ForkJoinPool.commonPool()`이에요.
> 4. **걸리는 시간**: 40 ÷ 8 = 다섯 번, 5 × 200 = 1,000ms예요.
> 5. **받을 수 있는 수**: 스레드 하나가 1초에 2개니 200 × 2 = 400개예요. 다른 일의 시간은 뺀 값이에요.
> 6. **"아직" 다음**: Non-blocking은 내가 다시 부르거나 준비되면 깨워 달라고 부탁해야 해요. 읽는 일도 내가 해요. 비동기는 맡긴 일이 끝난 뒤 결과와 함께 나를 불러요.
> 7. **빨라진 까닭**: 세 번의 기다림이 겹쳤기 때문이에요. Blocking 스레드 셋으로도 똑같이 302ms였어요.
> 8. **밀리는 메일**: `@Async`가 쓰는 풀의 스레드 수와 줄의 길이를 봐요. 메일 서버가 느려 스레드가 묶이고 줄이 쌓였을 거예요. 풀을 나누고 시간 한도를 둬요. 꼭 가야 하는 메일은 메시지 큐로 옮겨요. 서버가 꺼지면 줄에 있던 것이 사라지기 때문이에요.
> 9. **다섯 개 부르기**: 다섯을 동시에 불러요. 꼭 필요한 셋은 2초까지 기다리고 하나라도 실패하면 오류를 보여요. 나머지 둘은 300ms 안에 안 오면 빈 값으로 채워요. 가상 스레드나 따로 둔 풀을 쓰고, 곳마다 동시에 부르는 수를 묶어요.

## 18. 예상 기술 면접 질문

**Q1. Blocking/Non-blocking과 동기/비동기의 차이를 설명해 주세요.**

- 답변: 앞의 것은 함수가 언제 돌아오는지, 뒤의 것은 결과를 누가 챙기는지예요. `InputStream.read`는 끝나야 돌아오고 내가 챙겨요. Non-blocking `read`는 바로 "아직"이라고 하고 내가 다시 불러요. `sendAsync`는 바로 돌아오고 끝나면 알려 줘요.
- 꼬리 질문: Non-blocking이 더 빠른가요? (답이 오는 시간은 같아요. 스레드를 적게 쓰는 것이 이득이에요.)

**Q2. 비동기로 바꿨는데 성능이 그대로라면 무엇을 의심하나요?**

- 답변: 안에 Blocking 호출이 남아 다른 풀의 스레드를 묶고 있는지 봐요. 그 풀의 크기가 새 한도가 돼요. 진짜 병목이 DB 연결 수나 외부 API의 한도인지도 봐요.
- 꼬리 질문: 풀을 키우면 되나요? (뒤쪽이 감당할 수 있을 때만요. 아니면 뒤쪽을 더 느리게 만들어요.)

**Q3. 가상 스레드가 있으면 WebFlux는 필요 없나요?**

- 답변: 요청과 응답 한 번으로 끝나는 서비스는 가상 스레드로 충분할 때가 많아요. 끊임없이 흐르는 데이터를 합치고 속도를 맞추는 일에는 리액티브 연산자가 여전히 편해요.
- 꼬리 질문: 가상 스레드로 바꾸면 조심할 것은요? (스레드 수로 지키던 한도가 사라져요. DB와 외부 API의 동시 호출 수를 따로 묶어요.)

## 19. 참고 자료

2026-12-24에 확인했어요. 네 가지 방법의 시간과 CPU, 감싸기, `EAGAIN`, 자바의 epoll은 직접 봤어요. 13절의 상황, BlockHound, 파일의 Non-blocking은 문서로만 확인했어요.

- [read(2)](https://man7.org/linux/man-pages/man2/read.2.html): `EAGAIN`과 `EWOULDBLOCK`
- [open(2)](https://man7.org/linux/man-pages/man2/open.2.html): `O_NONBLOCK`, 보통 파일에는 효과가 없다는 설명
- [aio(7)](https://man7.org/linux/man-pages/man7/aio.7.html): POSIX 비동기 입출력과 한계
- [Java 25 ForkJoinPool](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/util/concurrent/ForkJoinPool.html): 함께 쓰는 풀, Blocking 입출력에는 스레드를 채워 준다는 보장이 없음
- [Java 25 AsynchronousSocketChannel](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/nio/channels/AsynchronousSocketChannel.html): `CompletionHandler`
- [Java 25 Virtual Threads 안내서](https://docs.oracle.com/en/java/javase/25/core/virtual-threads.html): 기다릴 때 운영체제의 스레드를 놓아줌, 빠르기가 아니라 많이 받기 위한 것, 한도는 `Semaphore`로
- [Reactor FAQ](https://projectreactor.io/docs/core/release/reference/faq.html): Blocking 호출을 `boundedElastic`으로 옮기는 방법
- [BlockHound](https://github.com/reactor/BlockHound): Blocking 호출을 찾아 주는 도구
