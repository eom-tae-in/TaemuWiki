---
id: "22-06"
title: 논블로킹 서버와 Netty 구조
part: "[[22-00_네트워크_지도]]"
level: 4
since: "JDK 1.4 (NIO Selector), Netty 3 (2008)·4 (2013)"
checked_jdk: 25
status: review
prereq: ["[[12-10_논블로킹_IO와_Selector]]", "[[12-11_IO_모델_총정리]]", "[[14-16_가상_스레드_심화]]", "[[22-02_TCP_소켓_프로그래밍]]"]
aliases: [논블로킹 서버, Netty, 네티, 이벤트 루프, EventLoop, EventLoopGroup, 보스 그룹, 워커 그룹, Channel, ChannelPipeline, ChannelHandler, ChannelHandlerContext, 인바운드, 아웃바운드, ByteBuf, 참조 카운트, 풀링, LengthFieldBasedFrameDecoder, ByteToMessageDecoder, WriteBufferWaterMark, 수위표, 역압, backpressure, isWritable, 리액터 패턴, Reactor, C10K, 연결마다 스레드, thread-per-connection, epoll, io_uring, Reactor Netty, WebFlux]
tags: [java/network, level/4, interview]
---

# 22-06. 논블로킹 서버와 Netty 구조 — 루프는 막지 말고, 쓰기는 상대 속도에 맞추기

> [!abstract] 🧭 이 노트의 자리
> **앞에서**(12-10) `Selector`로 스레드 하나가 여러 채널을 돌보는 법을, (14-15\~16) 가상 스레드가 블로킹 코드를 싸게 만드는 법을 봤어요. 이 노트는 그 둘이 **서버**에서 어떻게 맞붙는지, 그리고 자바 서버 생태계의 바닥에 깔린 **Netty**가 어떤 구조인지 봐요.
> **이 노트**에서는 연결 3000개를 열어 둔 채로 서버 모델 셋을 쟀어요. 연결마다 플랫폼 스레드는 스레드 **3005개**와 메모리 **+283\~289MB**, 연결마다 가상 스레드는 플랫폼 스레드 **+5개**와 +118\~138MB, 셀렉터 스레드 하나는 +5개와 **+21\~24MB**였어요. 그리고 200줄짜리 **미니 Netty**를 만들어, 한 바이트씩 쪼개 온 프레임을 디코더가 모으는 것, 이벤트 루프에서 500ms짜리 일을 하면 같은 루프의 다른 연결이 **480ms** 멈추고 업무 실행기로 넘기면 **1.7ms**가 되는 것, 읽지 않는 상대에게 계속 쓰면 서버 메모리에 **59MB**가 쌓이고 수위표를 지키면 **2\~5MB**에서 멈추는 것을 확인했어요.
> **다음**은 연결을 열어 둔 채 서버가 먼저 보내는 방법이에요: [[22-07_WebSocket과_SSE|22-07 WebSocket과 SSE]]
>
> **본편** 약 50분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🔥 Lv4 · ⭐ 핵심

## 1. 한 문장으로, 그리고 비유

> **논블로킹 서버는 소켓을 논블로킹 모드로 두고, 소수의 이벤트 루프 스레드가 `Selector`(리눅스 epoll)로 "읽을 게 생긴 연결", "쓸 수 있게 된 연결"만 골라 처리해요. Netty는 이 구조를 이벤트 루프 그룹·채널·파이프라인·처리기·`ByteBuf`로 다듬은 프레임워크예요. 핵심 규칙은 둘이에요. 이벤트 루프 스레드에서는 절대 오래 걸리는 일을 하지 않고, 상대가 받는 속도보다 빨리 쓰지 않아요.**

> [!tip] 🏭 자바 공장 비유 — 주문 접수 창구
> - **연결마다 플랫폼 스레드** = 손님(연결)마다 **전담 직원**을 붙여요. 손님이 메뉴를 고민하는 동안 직원도 서서 기다려요. 손님 3000명이면 직원 3000명, 월급(메모리)이 엄청나요.
> - **연결마다 가상 스레드** = 전담 직원이지만 **손님이 고민하는 동안엔 의자에서 일어나 다른 일**을 해요. 의자(운반 스레드)는 몇 개뿐이에요.
> - **이벤트 루프** = 창구 직원 한 명이 **호출벨 판**(Selector)을 보다가, 벨이 울린 손님만 처리해요. 직원 한 명이 수천 명을 맡아요.
> - **Netty의 파이프라인** = 창구 뒤의 **컨베이어**. 들어온 주문서는 해석 → 번역 → 담당 부서 순으로, 나가는 답장은 반대 방향으로 포장 → 봉투 순으로 흘러가요.
>
> **비유가 깨지는 지점**: 창구 직원이 한 손님의 일을 붙잡고 5분 동안 서류를 찾으면 **그 창구의 모든 손님**이 멈춰요(3절 실측 480ms). 전담 직원 모델에서는 그 손님만 기다렸을 거예요. 이벤트 루프의 효율은 "아무도 오래 붙잡지 않는다"는 약속 위에서만 성립해요.

## 2. 서버 모델 셋 — 연결 3000개를 붙잡고 재 보기

같은 줄 단위 에코 서버를 세 방식으로 만들고, 클라이언트 3000개(같은 JVM의 가상 스레드)가 연결을 열어 둔 상태에서 재고, 그다음 3000개가 동시에 `ping`을 보내 `PING`을 받는 시간을 쟀어요. 모델마다 새 JVM이에요.

```text
① 서버 모델 셋 — 연결 3000개를 열어 둔 채로                                                (실측, 두 번)
   모델                     연결 완료        플랫폼 스레드 증가   RSS 증가        3000개 동시 왕복
   연결마다 플랫폼 스레드      1943~2270 ms     +3005개             +283~289 MB     257~483 ms
   연결마다 가상 스레드         406~763 ms         +5개             +118~138 MB     247~274 ms
   셀렉터 스레드 하나           356~425 ms         +5개              +21~24 MB      208~245 ms
```

```java
// 연결마다 스레드 (플랫폼이든 가상이든 코드는 같아요)
while (true) {
    Socket s = server.accept();
    Thread.ofVirtual().start(() -> {                                 // ofPlatform()으로 바꾸면 플랫폼 모델
        try (s; var in = new BufferedReader(new InputStreamReader(s.getInputStream(), UTF_8)); var out = s.getOutputStream()) {
            String line;
            while ((line = in.readLine()) != null) out.write((line.toUpperCase() + "\n").getBytes(UTF_8));   // 블로킹 read
        }
    });
}

// 셀렉터 하나 (12-10)
while (true) {
    selector.select();                                               // 준비된 채널이 생길 때까지
    for (SelectionKey k : selector.selectedKeys()) {
        if (k.isAcceptable()) { /* accept → 논블로킹 → OP_READ로 등록, 연결마다 StringBuilder */ }
        else if (k.isReadable()) { /* 있는 만큼 읽어 모으고, 줄이 완성되면 응답 */ }
    }
    selector.selectedKeys().clear();
}
```

- **플랫폼 스레드는 연결 수만큼 운영체제 스레드예요.** 3000개 연결에 스레드 3005개, 메모리 약 285MB. 스레드마다 스택과 커널 자료구조가 붙고, 만드는 데도 시간이 들어 연결 완료가 가장 느렸어요(약 2초). 수만 연결이면 스레드 한도와 문맥 전환이 먼저 무너져요. 이게 1999년의 **C10K 문제**(연결 1만 개)였어요.
- **가상 스레드는 같은 코드로 플랫폼 스레드를 5개만 더 썼어요.** 블로킹 `readLine()`에서 운반 스레드를 놓아주기 때문이에요(14-16). 메모리 +118~138MB 중 상당 부분은 스레드보다 **연결마다 만든 읽기 버퍼**(`BufferedReader`의 문자 8192개, `InputStreamReader`의 바이트 버퍼)예요. 가상 스레드 모델에서도 연결마다 들고 있는 상태가 곧 비용이에요.
- **셀렉터 하나는 가장 가벼웠어요.** 읽기 버퍼 하나(1KB)를 모든 연결이 함께 쓰고, 연결마다 남는 건 아직 줄이 안 끝난 글자뿐이에요. 대신 코드가 "있는 만큼 읽고, 상태를 들고 있다가, 완성되면 처리"하는 **상태 기계**가 돼요. 줄 단위 하나도 이 정도인데 실제 프로토콜(HTTP, TLS)이면 훨씬 복잡해져서, 이걸 대신 해 주는 게 Netty예요.
- **왕복 시간은 셋이 비슷했어요.** 이 실험은 일이 거의 없는 에코라 차이가 **연결을 붙잡는 비용**(스레드·메모리)에서 났어요. 연결이 많고 대부분 놀고 있는 서버(채팅, 알림, 게이트웨이)일수록 이 차이가 커요.

**핵심 정리** — 연결 3000개: 플랫폼 스레드 모델은 스레드 3005개·약 285MB, 가상 스레드는 +5개·약 125MB(대부분 연결별 버퍼), 셀렉터 하나는 +5개·약 23MB(실측). 가상 스레드는 블로킹 코드 그대로 스레드 문제를 풀고, 셀렉터는 상태 기계 대신 메모리가 가장 적어요.

## 3. Netty의 구조 — 루프, 채널, 파이프라인

Netty의 속은 크고 복잡해서, 먼저 같은 구조의 **미니 Netty**(200줄, `MiniNetty.java`)를 만들어 하나씩 들여다봐요. 진짜 Netty 4.2로 같은 실험을 한 결과는 더 깊이의 ⑤~⑧에 있어요.

| Netty | 미니 Netty | 하는 일 |
|---|---|---|
| `EventLoop` | `EventLoop` | 스레드 하나 + `Selector` 하나 + 작업 큐. 맡은 채널의 **모든 일**을 이 스레드에서만 |
| 보스 `EventLoopGroup` | `boss` | `accept` 전담. 새 연결을 워커에게 차례로 나눠 줌 |
| 워커 `EventLoopGroup` | `workers` | 읽기·쓰기. 채널은 평생 한 루프에 묶임 → 채널 안에선 락이 필요 없음 |
| `Channel` | `Channel` | 연결 하나. 나가는 바이트 큐, `isWritable()` |
| `ChannelPipeline` | `Pipeline` | 처리기 목록. 들어오는 일은 앞→뒤, 나가는 일은 뒤→앞 |
| `ChannelHandler`·`Context` | `Handler`·`Ctx` | 한 단계의 처리. `ctx.fireChannelRead()`로 다음에, `ctx.write()`로 앞쪽에 넘김 |
| `ByteBuf` | `ByteBuffer` | 읽기·쓰기 위치가 따로인 바이트 버퍼, 풀링 + 참조 카운트(4절) |

#### 파이프라인 — 조각난 프레임을 모으고, 들어오고 나가는 길

파이프라인을 `[길이 접두 붙이기(out), 길이 접두 디코더(in), 문자열 디코더(in), 문자열 인코더(out), 기록(in/out), 업무(in)]`로 두고, 첫 프레임은 **한 바이트씩**, 나머지 두 프레임은 **한 번에 붙여서** 보냈어요(22-02의 경계 없는 흐름).

```text
② 미니 Netty 파이프라인                                                                    (실측)
    [디코더] read 1바이트 → 프레임 0개, 남은 조각 1바이트
    … (한 바이트씩 8번 더)
    [디코더] read 1바이트 → 프레임 0개, 남은 조각 9바이트
    in  → 업무 처리기로: "안녕" (worker-0)
    out ← 업무 처리기에서: "ECHO 안녕"
    [디코더] read 1바이트 → 프레임 1개, 남은 조각 0바이트
    in  → 업무 처리기로: "hello" (worker-0)
    out ← 업무 처리기에서: "ECHO HELLO"
    in  → 업무 처리기로: "net" (worker-0)
    out ← 업무 처리기에서: "ECHO NET"
    [디코더] read 16바이트 → 프레임 2개, 남은 조각 0바이트
  클라이언트가 받은 응답(길이 접두 프레임): [ECHO 안녕, ECHO HELLO, ECHO NET]
```

- **디코더는 조각을 모으는 자리예요.** `안녕`(4 + 6바이트)이 10번의 `read`로 나눠 왔는데, 디코더가 모았다가 10번째에 프레임 하나를 만들었어요. 다음 `read` 16바이트에는 프레임 두 개가 들어 있었고 둘 다 꺼냈어요. Netty의 `ByteToMessageDecoder`·`LengthFieldBasedFrameDecoder`가 이 일을 해요. 업무 처리기는 항상 **완성된 메시지**만 받아요.
- **들어오는 길과 나가는 길.** 들어온 바이트는 디코더 → 문자열 디코더 → 기록 → 업무 순으로(앞 → 뒤), 업무 처리기가 `ctx.write()`한 응답은 기록 → 문자열 인코더 → 길이 접두 순으로(뒤 → 앞) 흘렀어요. 들어오는 일만 다루는 처리기는 나가는 일을 그냥 통과시켜요. 그래서 처리기의 **순서**가 프로토콜을 정해요.
- **모든 처리가 `worker-0` 스레드에서 일어났어요.** 채널은 한 루프에 묶이고 처리기는 그 루프 스레드에서만 불려서, 처리기 안의 상태(디코더의 남은 조각)에 락이 필요 없어요.

#### 이벤트 루프를 막으면

```text
③ 이벤트 루프를 막으면 — 워커 루프 1개, 연결 A가 "slow"(500ms 걸리는 일), 20ms 뒤 연결 B가 "fast"        (실측, 세 번)
  루프 스레드에서 직접 처리 → B의 "done fast" 응답까지 480.7~483.8 ms
  업무 실행기로 넘김      → B의 "done fast" 응답까지 1.6~1.9 ms
```

연결 B는 아무 잘못이 없는데, 같은 루프에 묶인 A의 처리가 루프 스레드를 500ms 붙잡자 B도 그만큼 기다렸어요. 루프 하나가 수천 연결을 맡는다면 수천 연결이 다 멈춰요. 데이터베이스 호출, 블로킹 HTTP 호출, 큰 파일 읽기, 무거운 계산, `Thread.sleep`, 락 대기는 **업무 실행기**(별도 스레드 풀이나 가상 스레드)로 넘기고, 끝나면 `channel.write()`로 결과를 돌려보내요. 루프 밖에서 부른 `write`는 루프의 작업 큐로 넘어가 루프 스레드에서 실행돼요(미니 Netty의 `Channel.write`, Netty도 같음).

> [!example]- 🔮 예측해 보기: Netty 위의 리액티브 웹 서버(스프링 WebFlux)로 만든 API가 평소 응답 20ms인데, 특정 관리자 기능 하나가 호출되면 **모든 API**의 응답이 몇 초씩 튀었다가 돌아와요. 그 기능의 코드는 `userRepository.findAll()`(JDBC)로 사용자 전체를 읽어 엑셀 파일을 만들어요. 왜 상관없는 API까지 느려질까요? (클릭해서 정답 확인)
> **정답**: JDBC 호출과 엑셀 생성이 **이벤트 루프 스레드**에서 실행되고 있어서예요. WebFlux의 요청 처리 코드는 기본적으로 Netty의 이벤트 루프 위에서 돌아요. 이벤트 루프는 CPU 코어 수만큼만 있어서(보통 몇 개), 그중 하나가 블로킹 JDBC 호출과 몇 초짜리 계산에 묶이면 그 루프에 배정된 **수많은 연결**이 전부 멈춰요(실측 ③: 상관없는 연결 B가 480ms 대기). 관리자 기능이 여러 번 호출되면 루프가 전부 묶여 서버 전체가 멈춘 것처럼 보여요. 해결은 블로킹 작업을 블로킹용 실행기로 넘기는 거예요(`Mono.fromCallable(...).subscribeOn(Schedulers.boundedElastic())`). 또는 그 기능만 가상 스레드 기반의 블로킹 웹 스택으로 분리해요. BlockHound 같은 도구는 테스트에서 이벤트 루프의 블로킹 호출을 잡아 줘요.
> **흔한 오해**: "논블로킹 프레임워크를 쓰면 코드가 알아서 논블로킹이 된다" — 프레임워크는 **스레드를 아낄 기회**를 줄 뿐이에요. 블로킹 코드를 루프에 올리면 오히려 연결마다 스레드보다 나빠져요.
> **더 생각해 보기**: 가상 스레드 기반 서버에서 같은 코드를 실행하면 어떻게 될까요? 스레드는 안 막히지만, 커넥션 풀(23장)과 메모리는요?

**핵심 정리** — 루프 = 스레드 + 셀렉터 + 작업 큐, 채널은 한 루프에 묶여 락이 필요 없음. 파이프라인: 디코더가 조각을 모아 완성된 메시지만 넘기고(실측 10번 read → 1프레임), 들어오는 일은 앞→뒤·나가는 일은 뒤→앞. 루프를 막으면 같은 루프의 모든 연결이 멈춤(실측 480ms → 넘기면 1.7ms).

## 4. 쓰기와 역압, 그리고 ByteBuf

#### 상대가 읽지 않으면

논블로킹 `SocketChannel.write()`는 커널 보내기 버퍼에 들어가는 만큼만 쓰고 **바로 돌아와요.** 버퍼가 가득 차면 일부만, 또는 0바이트를 써요. 남은 바이트는 서버가 들고 있다가 `OP_WRITE`(쓸 수 있게 됨) 이벤트에 마저 써야 해요. 상대가 읽지 않으면 이 대기 바이트가 끝없이 쌓여요.

```text
④ 역압 — 상대가 읽지 않는데 서버가 1MB씩 64번 쓰려 할 때 (수위표 높음 2MB / 낮음 1MB)              (실측, 세 번)
  수위표 무시     1초 뒤: 만든 1MB 조각 64개, 서버 메모리에 쌓인 바이트 59 MB, isWritable=false
    상대가 읽기 시작하자 → 64MB 모두 도착(64 MB), 쌓인 바이트 0
  수위표를 지킴   1초 뒤: 만든 1MB 조각 6~9개, 서버 메모리에 쌓인 바이트 2~5 MB, isWritable=false
    상대가 읽기 시작하자 → 64MB 모두 도착(64 MB), 쌓인 바이트 0
```

- **수위표를 무시하면** 만든 64MB 중 커널 버퍼에 들어간 몇 MB를 뺀 **59MB가 서버 힙**에 쌓였어요. 느린 클라이언트 몇 개가 서버를 `OutOfMemoryError`로 쓰러뜨리는 전형적인 경로예요.
- **수위표(watermark).** 대기 바이트가 높은 수위(2MB)를 넘으면 채널이 `isWritable() = false`가 되고, 낮은 수위(1MB) 아래로 내려가면 다시 `true`가 돼요. 생산자가 이걸 보고 멈추자 쌓인 양이 2~5MB에서 멈췄고, 상대가 읽기 시작하자 64MB가 모두 갔어요. Netty의 `WriteBufferWaterMark`(기본 낮음 32KB·높음 64KB)와 `channelWritabilityChanged` 이벤트가 이거예요. 프록시처럼 한쪽에서 읽어 다른 쪽으로 쓰는 서버는 "쓰는 쪽이 쓰기 불가면 읽는 쪽의 읽기를 멈춘다"(`autoRead` 끄기)로 역압을 앞으로 전달해요. TCP의 흐름 제어(22-02)를 응용 수준까지 이어 주는 장치예요.
- 가상 스레드 모델에선 블로킹 `write()`가 커널 버퍼가 빌 때까지 **기다려서** 역압이 저절로 생겨요. 쓰는 쪽 가상 스레드가 멈출 뿐이에요. 논블로킹 모델에선 이걸 직접 챙겨야 해요.

#### ByteBuf — 위치 두 개, 풀링, 참조 카운트

`ByteBuffer`는 위치 하나와 `flip()`으로 읽기·쓰기를 전환해야 해서 실수가 잦아요(퀴즈 2). Netty의 `ByteBuf`는 **읽는 위치와 쓰는 위치를 따로** 둬서 전환이 없어요. 그리고 버퍼를 매번 새로 만들지 않고 **풀에서 빌려** 써요. 특히 운영체제와 바로 주고받을 수 있는 다이렉트 메모리(12-08)는 만들고 해제하는 비용이 커서 풀링 효과가 커요. 풀에서 빌린 버퍼는 GC가 아니라 **참조 카운트**로 반납해요. 마지막으로 쓴 쪽이 `release()`를 불러야 하고, 빠뜨리면 메모리가 새요(Netty의 `ResourceLeakDetector`가 샘플링해서 경고해요). 처리기가 메시지를 다음으로 넘기지 않고 끝낸다면 그 처리기가 `release()`할 책임이 있어요.

진짜 Netty 4.2로 쓰면 이래요(`real/NettyLab.java`에서 돌린 서버).

```java
EventLoopGroup boss = new MultiThreadIoEventLoopGroup(1, NioIoHandler.newFactory()),
               workers = new MultiThreadIoEventLoopGroup(NioIoHandler.newFactory());    // 4.1까지는 new NioEventLoopGroup()
EventExecutorGroup business = new DefaultEventExecutorGroup(16);                       // 블로킹 일은 여기로
new ServerBootstrap().group(boss, workers)
    .channel(NioServerSocketChannel.class)
    .childOption(ChannelOption.WRITE_BUFFER_WATER_MARK, new WriteBufferWaterMark(32 * 1024, 64 * 1024))
    .childHandler(new ChannelInitializer<SocketChannel>() {
        protected void initChannel(SocketChannel ch) {
            ch.pipeline()
              .addLast(new LengthFieldBasedFrameDecoder(1 << 20, 0, 4, 0, 4))            // 최대 1MB, 길이 4바이트를 떼고 넘김
              .addLast(new LengthFieldPrepender(4))
              .addLast(new StringDecoder(UTF_8), new StringEncoder(UTF_8))
              .addLast(business, "order", new SimpleChannelInboundHandler<String>() {     // 이 처리기는 business 스레드에서
                  protected void channelRead0(ChannelHandlerContext ctx, String msg) {    // 끝나면 msg를 자동 release
                      ctx.writeAndFlush("ECHO " + msg.toUpperCase());
                  }
              });
        }
    })
    .bind(8080).sync();
```

**핵심 정리** — 논블로킹 `write`는 들어가는 만큼만 쓰고 나머지는 서버가 들고 있어요. 읽지 않는 상대 → 서버 힙에 59MB(실측). 수위표 + `isWritable()`로 생산을 멈추면 2~5MB에서 멈춤(실측). `ByteBuf`는 읽기·쓰기 위치 분리 + 풀링 + 참조 카운트(`release()` 책임).

## 5. 가상 스레드 시대에 무엇을 고를까

| | 연결마다 가상 스레드 | 이벤트 루프(Netty 등) |
|---|---|---|
| 코드 | 블로킹 코드 그대로, 위에서 아래로 | 콜백·상태 기계·리액티브 연산자 |
| 디버깅·스택 트레이스 | 평범한 스택 | 루프 스레드의 짧은 스택, 원인 추적이 어려움 |
| 연결당 비용 | 가상 스레드 + 연결별 버퍼(실측 약 40KB) | 연결별 상태만(실측 약 8KB) |
| 블로킹 호출 | 괜찮음(운반 스레드를 놓아줌) | 금지 — 루프가 멈춤(실측 480ms) |
| 역압 | 블로킹 `write`가 저절로 | 수위표를 직접 |
| 프로토콜 구현 | 직접 또는 라이브러리 | 디코더·인코더·TLS·HTTP/2 등 풍부한 부품 |

- **새 업무 서버는 가상 스레드부터 생각해요.** 요청-응답 위주의 웹 API는 블로킹 코드 + 가상 스레드로 충분하고 읽기 쉬워요(스프링 MVC + 가상 스레드, 26장).
- **Netty는 여전히 바닥이에요.** gRPC 자바 구현, 리액터 Netty(WebFlux), Vert.x, Elasticsearch, Cassandra·Redis 드라이버(Lettuce) 같은 **인프라와 라이브러리**가 Netty 위에 있어요. 수십만 연결, 자체 이진 프로토콜, 프록시·게이트웨이, 바이트 단위 메모리 최적화가 필요하면 이벤트 루프가 맞아요.
- 둘을 섞을 수도 있어요. 네트워크 입출력은 Netty 루프가, 업무 로직은 가상 스레드 실행기가(실측 ③의 "업무 실행기로 넘김").

**핵심 정리** — 업무 서버는 가상 스레드 + 블로킹 코드가 기본, 연결 수·프로토콜·메모리가 극단적이거나 인프라를 만들면 이벤트 루프. 섞을 땐 입출력은 루프, 업무는 실행기.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 연결 3000개: 플랫폼 스레드 3005개·약 285MB / 가상 스레드 +5개·약 125MB / 셀렉터 +5개·약 23MB(실측)
> 2. 이벤트 루프 = 스레드 + 셀렉터 + 작업 큐, 채널은 한 루프에 평생 묶임 → 채널 안은 락 없음
> 3. Netty: 보스(accept)·워커(읽기·쓰기) 그룹, 채널, 파이프라인(in 앞→뒤, out 뒤→앞), 처리기
> 4. 디코더가 조각난·붙은 바이트를 완성된 메시지로(실측 10번 read → 1프레임, 16바이트 → 2프레임)
> 5. 루프에서 블로킹·무거운 일 금지 — 같은 루프 연결 전부 멈춤(실측 480ms) → 업무 실행기로(1.7ms)
> 6. 역압: 읽지 않는 상대 → 서버 힙에 쌓임(실측 59MB) → 수위표 + `isWritable()`(2~5MB)
> 7. `ByteBuf`: 읽기·쓰기 위치 분리, 풀링, 참조 카운트 → `release()` 책임
> 8. 업무 서버는 가상 스레드, 인프라·극단적 연결 수는 Netty, 섞으면 입출력은 루프·업무는 실행기

## 7. ✅ 스스로 설명해 보기

- [ ] 세 서버 모델의 스레드·메모리 차이를 실측 숫자와 이유로 설명할 수 있다
- [ ] Netty의 이벤트 루프·채널·파이프라인·처리기의 관계를 그림으로 그릴 수 있다
- [ ] 이벤트 루프에서 블로킹 호출을 하면 왜 상관없는 연결까지 느려지는지 말할 수 있다
- [ ] 논블로킹 쓰기에서 역압이 왜 필요하고 수위표가 어떻게 동작하는지 말할 수 있다
- [ ] `ByteBuf`의 참조 카운트와 `release()` 책임을 설명할 수 있다
- [ ] 가상 스레드와 이벤트 루프 중 무엇을 고를지 기준을 말할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. Netty에서 한 채널의 처리기들은 그 채널이 묶인 이벤트 루프 스레드에서 불린다
> B. 이벤트 루프에서 JDBC를 호출해도 그 요청만 느려지고 다른 연결은 영향이 없다
> C. 논블로킹 `SocketChannel.write()`는 버퍼의 일부만 쓰고 돌아올 수 있다
> D. 가상 스레드로 연결마다 스레드를 두면 연결별 버퍼 메모리도 사라진다
> E. 파이프라인에서 들어오는 데이터는 앞에서 뒤로, 나가는 데이터는 뒤에서 앞으로 흐른다
> **정답**: A, C, E
> **해설**: 루프를 막으면 그 루프의 모든 연결이 멈춰요(B, 실측 480ms). 가상 스레드는 스레드 비용을 줄일 뿐, 연결마다 만든 버퍼는 그대로예요(D, 실측 +118~138MB).

> [!example]- 🧩 퀴즈 2: 이벤트 루프 코드의 기본 부품인 `ByteBuffer`와 `SelectionKey`예요. 출력 세 줄은? (클릭해서 정답 확인)
> ```java
> import java.nio.ByteBuffer;
> import java.nio.channels.*;
>
> public class Quiz {
>     public static void main(String[] args) throws Exception {
>         ByteBuffer buf = ByteBuffer.allocate(8);
>         buf.put("abc".getBytes());
>         buf.flip();
>         System.out.print(buf.position() + "/" + buf.limit() + " ");
>         buf.get();
>         buf.compact();
>         System.out.print(buf.position() + "/" + buf.limit() + " ");
>         buf.put("de".getBytes());
>         buf.flip();
>         byte[] rest = new byte[buf.remaining()];
>         buf.get(rest);
>         System.out.println(new String(rest));
>
>         try (Selector sel = Selector.open(); SocketChannel ch = SocketChannel.open()) {
>             try {
>                 ch.register(sel, SelectionKey.OP_READ);
>             } catch (IllegalBlockingModeException e) {
>                 System.out.println("IllegalBlockingModeException");
>             }
>             ch.configureBlocking(false);
>             SelectionKey k = ch.register(sel, SelectionKey.OP_READ | SelectionKey.OP_WRITE);
>             System.out.print(k.interestOps() + " " + ch.validOps() + " " + (k.interestOps() & SelectionKey.OP_ACCEPT) + " " + k.isValid());
>             k.cancel();
>             System.out.println(" " + k.isValid());
>         }
>     }
> }
> ```
> **정답**:
> ```text
> 0/3 2/8 bcde
> IllegalBlockingModeException
> 5 13 0 true false
> ```
> **해설**: ① `abc`를 쓰면 위치 3, `flip()`은 "쓴 데까지 읽기 모드로"라 위치 0·한계 3. 한 바이트(`a`)를 읽고 `compact()`하면 **아직 안 읽은 `bc`를 앞으로 당기고** 다시 쓰기 모드(위치 2, 한계 8)가 돼요. 이어 `de`를 쓰고 `flip()`하면 `bcde`예요. 디코더가 "다 못 쓴 조각을 남겨 두고 다음 read를 이어 붙이는" 바로 그 동작이에요(실측 ②의 "남은 조각"). `ByteBuf`는 위치가 둘이라 `flip`·`compact` 없이 같은 일을 해요. ② 셀렉터에는 **논블로킹** 채널만 등록할 수 있어요. 블로킹 모드(기본)면 `IllegalBlockingModeException`이에요. ③ 관심 이벤트는 비트 묶음이라 `OP_READ`(1) | `OP_WRITE`(4) = 5. 소켓 채널이 가질 수 있는 이벤트는 `OP_CONNECT`(8)까지 더해 13이고, `OP_ACCEPT`(16)는 서버 소켓 채널만 가져서 0이에요. `cancel()`한 키는 더 이상 유효하지 않아요. 기본 세 번, Serial·Parallel·ZGC·`-Xint`로 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[22-07_WebSocket과_SSE|22-07 WebSocket과 SSE]] — 연결을 열어 둔 채 서버가 먼저 보내기. 이 노트의 "연결을 오래 붙잡는 비용"이 바로 그 이야기의 바탕이에요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(셀렉터 아래의 epoll, 리액터 패턴과 Netty의 루프 한 바퀴, 네이티브 전송과 io_uring, 가상 스레드의 poller와의 비교) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/22-06/` (`ServerLab.java` — ① 서버 모델 셋(모델마다 자식 JVM), ② 파이프라인, ③ 루프 막기, ④ 역압 / `MiniNetty.java` — 이벤트 루프·채널·파이프라인·디코더·인코더를 흉내 낸 200줄 / 퀴즈 확인 `quiz/Quiz.java`). **진짜 Netty 4.2**는 `real/`에 있어요(`NettyLab.java` ⑤~⑧, 메이븐 필요).

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/22-06
> ulimit -n 20000                                   # 연결 3000개 × 양쪽 = 파일 디스크립터 6000개 남짓
> java -Dstdout.encoding=UTF-8 ServerLab.java
> java -Dstdout.encoding=UTF-8 quiz/Quiz.java
> cd real && mvn -q compile exec:exec              # 진짜 Netty
> ```
> **변형 과제**
> 1. ①의 연결 수를 1만으로 늘려 보세요(`ulimit`과 `-Xmx` 확인). 플랫폼 스레드 모델은 어디서 먼저 무너지나요? `/proc/sys/kernel/threads-max`와 비교해 보세요.
> 2. ①의 가상 스레드 모델에서 `BufferedReader`의 버퍼를 1024자로 줄여(`new BufferedReader(reader, 1024)`) 메모리가 얼마나 줄어드는지 재 보세요.
> 3. 미니 Netty의 `LengthFieldDecoder`에 최대 프레임 크기 검사를 넣어 보세요. 상대가 길이 자리에 20억을 보내면 지금 코드는 어떻게 되나요?

#### 진짜 Netty로 다시

```text
⑤ 진짜 Netty 4.2.22 파이프라인 — 첫 프레임은 한 바이트씩, 나머지 둘은 붙여서
  받은 응답 [ECHO 안녕, ECHO HELLO, ECHO NET]
  처리기가 본 순서: 1바이트 read 10번 → [업무 처리기 "안녕" (multiThreadIoEventLoopGroup), read 16바이트, 업무 처리기 "hello" (multiThreadIoEventLoopGroup), 업무 처리기 "net" (multiThreadIoEventLoopGroup)]
  길이 20억을 보내면 → [예외 TooLongFrameException: Adjusted frame length exceeds 1048576: 2000000004 - discarded], 연결 끊김
```

- **미니 Netty와 같은 결과예요.** 한 바이트씩 10번 온 프레임도, 16바이트에 붙어 온 프레임 둘도 업무 처리기는 **완성된 메시지**로만 봤어요. 모두 같은 이벤트 루프 스레드에서요.
- **변형 과제 3의 답이 여기 있어요.** 최대 크기를 1MB로 정해 두니, 길이 자리에 20억을 보낸 상대는 메모리를 한 바이트도 쓰게 하지 못하고 `TooLongFrameException`으로 끊겼어요. 바깥에 여는 서버라면 이 숫자를 꼭 정하세요.

```text
⑥ 이벤트 루프를 막으면 — 워커 루프 1개, 연결 A가 "slow"(500ms), 20ms 뒤 연결 B가 "fast"
  이벤트 루프에서 그대로 → B의 응답까지 483.3 ms | 업무 처리기 "fast" (multiThreadIoEventLoopGroup)
  addLast(business, …)   → B의 응답까지 1.0 ms | 업무 처리기 "fast" (defaultEventExecutorGroup)
```

- **`addLast(business, …)` 한 자리가 483ms를 1ms로 바꿔요.** 처리기를 등록할 때 실행기를 함께 주면, 그 처리기만 업무 스레드에서 돌아요. 이벤트 루프는 다른 연결을 계속 돌봐요.

```text
⑦ 역압 — 상대가 읽지 않는데 1MB씩 64번 쓰기(수위표 낮음 1MB·높음 2MB)
  무시하고 계속 write → 만든 조각 64개, 쌓인 바이트 61 MB, isWritable=false → 읽기 시작하자 64MB 모두 도착, 쓰기 가능 여부가 바뀐 횟수 1번
  isWritable()을 지킴 → 만든 조각 5개, 쌓인 바이트 2 MB, isWritable=false → 읽기 시작하자 64MB 모두 도착, 쓰기 가능 여부가 바뀐 횟수 여러 번
```

- **무시하면 61MB, 지키면 2MB.** 본편의 숫자와 거의 같아요. `isWritable()`이 `false`면 멈추고, `channelWritabilityChanged`가 불리면 이어서 써요.

```text
⑧ ByteBuf — 위치 두 개, 참조 카운트, 새는지 검사
  abc를 쓴 뒤 읽는 위치/쓰는 위치 0/3 → 'a'를 읽고 de를 쓰면 1/5, 남은 글자 bcde
  기본 할당기 AdaptiveByteBufAllocator, 다이렉트? true | refCnt 1 → retain() 2 → release() 1 → release() 반납됨? true
  반납한 버퍼에 쓰기 → IllegalReferenceCountException: refCnt: 0
  1,000개를 빌려 모두 release() → 누수 보고 없음 | 풀이 아직 빌려준 것으로 아는 버퍼 0개
  1,000개를 빌려 반납을 잊으면 → 누수 보고 나옴, 만든 곳 [NettyLab.byteBuf(NettyLab.java:187)] | 풀이 아직 빌려준 것으로 아는 버퍼 1000개
```

- **`flip()`이 없어요.** 읽는 위치와 쓰는 위치가 따로라, 읽다가 바로 이어 써도 `bcde`가 그대로 나와요(퀴즈 2의 `ByteBuffer`와 비교해 보세요).
- **반납을 잊으면 풀은 끝까지 기다려요.** 자바 객체는 GC가 치웠지만 풀은 1,000개를 **아직 빌려준 것**으로 알아요. 누수 검사기가 **만든 줄 번호**까지 알려 줘요. 기본 설정은 일부만 골라 추적하니, 테스트에서는 `-Dio.netty.leakDetection.level=paranoid`로 전부 추적하세요.

### 🔬 내부 동작

#### 셀렉터 아래의 epoll

리눅스에서 JDK의 `Selector`는 `epoll`이에요. `epoll_ctl`로 "이 소켓의 읽기 준비를 알려 줘"를 커널에 한 번 등록해 두면, 커널은 데이터가 도착할 때 그 소켓을 **준비 목록**에 넣어요. `epoll_wait`는 준비된 것만 돌려줘서, 연결이 10만 개여도 일이 생긴 몇 개만 훑어요. 옛 `select`·`poll`이 매번 모든 소켓을 넘기고 전부 검사하던 것과 달라요(12-11). 맥은 `kqueue`, 윈도는 `WSAPoll` 기반이에요.

#### 리액터 패턴과 Netty의 루프 한 바퀴

"준비된 이벤트를 기다렸다가 처리기에 나눠 주는" 구조를 **리액터 패턴**이라 해요. Netty의 이벤트 루프는 한 바퀴에 ① 입출력 준비 확인(`select`, 할 일이 있으면 기다리지 않음), ② 준비된 채널의 읽기·쓰기 처리(파이프라인 호출), ③ 작업 큐의 일(다른 스레드가 넘긴 `write`, 예약된 시간 제한 처리) 실행을 해요. ②와 ③의 시간 비율(`ioRatio`)을 조절할 수 있고, 루프 밖에서 부른 `write`가 루프 안으로 넘어오는 것도 ③이에요(미니 Netty의 `tasks`). 운영체제가 입출력을 **끝낸 뒤** 알려 주는 방식은 프로액터 패턴이라 하고, 윈도의 IOCP와 리눅스의 io_uring이 그쪽이에요.

#### 네이티브 전송과 io_uring

Netty는 JDK NIO 대신 리눅스 `epoll`을 직접 부르는 네이티브 전송(`EpollEventLoopGroup`)을 제공해요. 가비지가 적고 `SO_REUSEPORT`·`TCP_FASTOPEN` 같은 리눅스 전용 옵션을 쓸 수 있어요. 최근에는 시스템 호출 자체를 공유 링 버퍼에 모아 내는 `io_uring` 전송도 생겼어요. JDK 쪽에서도 FFM(15-17)으로 운영체제 기능을 자바에서 직접 부르기가 쉬워졌어요(22-01의 미니 캡처처럼).

#### 가상 스레드의 poller와 비교

가상 스레드가 블로킹 `read`를 부르면 JDK는 소켓을 논블로킹으로 두고 **JDK 내부의 poller**(역시 epoll)에 등록한 뒤 가상 스레드를 운반 스레드에서 내려요. 준비되면 poller가 그 가상 스레드를 다시 스케줄해요(14-16). 즉 가상 스레드도 바닥은 이벤트 루프예요. 차이는 상태를 **어디에 두느냐**예요. 이벤트 루프는 처리기 객체의 필드에 상태를 손으로 두고, 가상 스레드는 지역 변수와 스택(힙에 저장된 스택 조각)에 자연스럽게 둬요. 그 스택 조각과 연결별 버퍼가 실측 ①의 메모리 차이예요.

### 🕰️ 버전별 변화

| 시기 | 변화 | 근거 |
|---|---|---|
| 1999 | C10K 문제 제기 (Dan Kegel) | |
| JDK 1.4 (2002) | NIO `Selector`·`SocketChannel` | 12-10 |
| JDK 6 | 리눅스에서 `Selector`가 epoll 사용 | |
| 2008 | Netty 3 (JBoss) | |
| JDK 7 | NIO.2 비동기 채널(`AsynchronousSocketChannel`, 프로액터 모양) | |
| 2013 | Netty 4 — 풀링된 `ByteBuf`, 참조 카운트, 스레드 모델 정리 | |
| 2017~ | 리액터 Netty, 스프링 WebFlux(5.0) | |
| JDK 21 (2023) | 가상 스레드 정식(JEP 444) — 블로킹 코드로 수십만 연결 | 14-15 |
| JDK 24 (2025) | 가상 스레드가 `synchronized`에서도 운반 스레드를 놓아줌(JEP 491) | 14-16 |
| 2025 | Netty 4.2 — 이벤트 루프 그룹을 `MultiThreadIoEventLoopGroup` + 전송별 `IoHandler`로 통일, io_uring 정식 모듈, 기본 할당기 `AdaptiveByteBufAllocator` | netty.io 2025-04-03 |

### 🔁 다른 언어로 치면

- **Node.js**: 단일 이벤트 루프(libuv) 위에서 모든 자바스크립트 코드가 돌아요. "루프를 막지 말라"는 규칙이 언어 문화 전체에 박혀 있어요. 무거운 계산은 워커 스레드로.
- **Go**: 고루틴 + 런타임의 netpoller. 자바의 가상 스레드가 따라간 모델이라, Go 서버는 거의 다 "연결마다 고루틴"이에요.
- **Rust**: tokio 같은 비동기 런타임 위의 `async/await`. 상태 기계를 컴파일러가 만들어 줘서 이벤트 루프의 효율과 블로킹 코드 같은 모양을 함께 얻어요. 대신 `async`가 함수 색을 나눠요.
- **C#**: `async/await` + IOCP. 자바 생태계가 콜백·리액티브를 거쳐 가상 스레드로 간 길과 달리 언어 문법으로 풀었어요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "가상 스레드가 나왔으니 Netty는 필요 없다"
> **사실**: 업무 서버의 작성 방식은 바뀌었지만, 프로토콜 부품·메모리 최적화·인프라 라이브러리의 바닥으로서 Netty는 그대로 쓰여요. gRPC·리액터 Netty·드라이버들이 그 위에 있어요.

> [!bug] 🙅 흔한 오해: "논블로킹이면 무조건 빠르다"
> **사실**: 실측 ①에서 일이 적은 에코의 왕복 시간은 셋이 비슷했어요. 논블로킹의 이득은 **연결을 붙잡는 비용**이에요. 계산이 무거운 요청은 모델과 상관없이 CPU가 한계예요.

> [!bug] 🙅 흔한 오해: "`write()`를 불렀으면 보낸 것이다"
> **사실**: 논블로킹 쓰기는 들어간 만큼만 쓰고, 나머지는 서버 메모리에 남아요(실측 59MB). 상대 속도에 맞추는 건 응용의 몫이에요.

### 🏭 20년차 실무 노트

- **루프 스레드의 블로킹을 테스트에서 잡으세요.** BlockHound(리액터용)나 루프 스레드 이름을 검사하는 단언으로, CI에서 루프 위의 블로킹 호출을 실패로 만들어요.
- **프레임 디코더엔 최대 길이를.** 길이 필드를 믿고 그만큼 버퍼를 잡으면 악의적인 4GB 길이 하나로 메모리가 터져요. `LengthFieldBasedFrameDecoder`의 첫 인자가 그 상한이에요.
- **느린 클라이언트를 대비하세요.** 수위표, 쓰기 시간 제한(`WriteTimeoutHandler`), 유휴 연결 정리(`IdleStateHandler`)를 기본 장비로 둬요.
- **`ByteBuf` 누수는 운영 전에.** 테스트에서 `-Dio.netty.leakDetection.level=paranoid`로 돌리고, 직접 만든 처리기마다 "이 메시지를 누가 release하는가"를 정해 둬요.

> [!danger] 🔥 실무 사고 — 리포트 다운로드 한 번에 전체 API가 멈췄어요
> **증상**: WebFlux로 만든 주문 API 서버가 평소엔 p99 30ms였는데, 하루 몇 번 모든 엔드포인트가 5~10초씩 멈췄어요. CPU는 한가했고, 멈출 때마다 누군가 관리자 화면에서 월간 리포트를 내려받았어요.
> **원인**: 리포트 핸들러가 리액티브 체인 안에서 JDBC 저장소를 직접 부르고, 10만 줄을 메모리에 모아 엑셀로 만들었어요. 이 코드가 Netty 이벤트 루프 스레드(코어 수만큼 4개)에서 실행됐고, 리포트 요청 하나가 루프 하나를 10초 붙잡자 그 루프의 수천 연결이 함께 멈췄어요(실측 ③). 같은 시간에 두 명이 내려받으면 루프 절반이 멈췄고요.
> **해결**: 리포트 생성을 `Schedulers.boundedElastic()`으로 옮기고, 큰 리포트는 비동기 작업으로 만들어 완료 후 내려받게 바꿨어요. BlockHound를 테스트에 붙여 루프 위의 블로킹 호출이 있으면 빌드가 실패하게 했어요.
> **교훈**: 이벤트 루프는 공유 자원이에요. 한 요청이 루프를 붙잡으면 그 루프를 나눠 쓰는 모든 연결의 문제가 돼요.

### 🎤 면접 포인트

> [!question]- Q. Netty의 구조를 설명하고, 가상 스레드가 있는 지금 Netty 같은 이벤트 루프 모델을 언제 쓰나요?
> **답변 뼈대**: Netty는 리액터 패턴 기반의 논블로킹 네트워크 프레임워크로, 이벤트 루프 하나가 스레드 하나와 셀렉터 하나를 가지고 맡은 채널들의 입출력과 작업 큐를 처리합니다. 보스 그룹이 연결을 받아 워커 그룹의 루프에 배정하고, 채널은 평생 한 루프에 묶여 있어서 채널 안의 처리기는 락 없이 동작합니다. 각 채널은 파이프라인을 가지며, 들어오는 데이터는 디코더부터 업무 처리기까지 앞에서 뒤로, 나가는 데이터는 인코더를 거쳐 뒤에서 앞으로 흐릅니다. 디코더는 TCP의 경계 없는 바이트를 완성된 메시지로 모으고, ByteBuf는 읽기와 쓰기 위치를 분리하고 풀링과 참조 카운트로 메모리를 재사용합니다. 핵심 규칙은 루프 스레드에서 블로킹이나 무거운 작업을 하지 않는 것과, 수위표와 isWritable로 상대 속도에 맞춰 쓰는 것입니다. 가상 스레드가 나온 지금 일반적인 요청-응답 업무 서버는 블로킹 코드와 가상 스레드로 충분하고 디버깅도 쉽습니다. 이벤트 루프는 수십만 개의 오래 열린 연결, 자체 이진 프로토콜, 프록시나 게이트웨이처럼 바이트를 다루는 인프라, 메모리를 극단적으로 아껴야 할 때 고르고, gRPC나 리액터 Netty 같은 라이브러리의 바닥으로도 계속 쓰입니다.
> **꼬리 질문** → "이벤트 루프에서 DB를 호출해야 한다면?" → 블로킹 호출은 별도 실행기나 가상 스레드로 넘기고 결과를 채널에 write합니다. 루프 밖에서 부른 write는 루프의 작업 큐로 넘어가 루프 스레드에서 실행되므로 스레드 안전성이 유지됩니다. 가능하면 논블로킹 드라이버(R2DBC 등)를 씁니다.

### 🔗 근거
- 실행 확인(JDK 25.0.5.1, Netty 4.2.22.Final): `real/`의 `NettyLab.java`(⑤\~⑧, 두 번 실행. ⑥의 시간만 1\~2ms 달랐고 나머지는 같음)

- 실행 확인(JDK 25.0.4.1, 리눅스 6.18, 2 CPU, 파일 디스크립터 한도 20000): `ServerLab.java`(① 연결 3000개에서 세 모델의 연결 완료 시간·`ThreadMXBean` 플랫폼 스레드 수·`/proc/self/status` VmRSS·동시 왕복 시간, 두 번, ② `MiniNetty` 파이프라인 — 10번의 1바이트 read와 16바이트 read의 프레임 조립, 처리 순서, 스레드 이름, ③ 루프에서 500ms 작업 시 다른 연결 480\~484ms vs 실행기로 넘기면 1.6\~1.9ms, ④ 읽지 않는 상대에게 64MB — 수위표 무시 59MB, 지킴 2\~5MB; 세 번), 퀴즈 2(기본 세 번 + Serial·Parallel·ZGC·`-Xint` 동일). ①\~④는 원리를 보려고 같은 구조로 만든 미니 구현의 결과이고, 진짜 Netty의 결과는 ⑤\~⑧
- Dan Kegel, "The C10K problem"(1999), Netty 4.2.0 출시 공지(netty.io, 2025-04-03), Netty 공식 문서(4.x 사용자 가이드: 스레드 모델·`ByteBuf`·참조 카운트·`WriteBufferWaterMark`), Douglas Schmidt, "Reactor" 패턴(1995), 리눅스 `epoll(7)`, JEP 444·491, `java.nio.channels.Selector`·`SelectionKey` API 문서
