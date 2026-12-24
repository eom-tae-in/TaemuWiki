---
id: "12-10"
title: 논블로킹 I/O와 Selector
part: "[[12-00_입출력_IO와_NIO_지도]]"
level: 3
since: "1.4"
checked_jdk: 25
status: review
prereq: ["[[12-08_NIO_핵심_Buffer와_Channel]]", "[[12-01_IO의_기초]]", "[[01-08_운영체제·프로세스·스레드]]"]
aliases: [논블로킹 I/O, non-blocking I/O, Selector, 셀렉터, SelectionKey, selectedKeys, select, selectNow, wakeup, OP_ACCEPT, OP_CONNECT, OP_READ, OP_WRITE, interestOps, readyOps, attachment, configureBlocking, SelectableChannel, SocketChannel, ServerSocketChannel, 이벤트 루프, event loop, 리액터 패턴, reactor pattern, 멀티플렉싱, I/O multiplexing, epoll, kqueue, wepoll, 레벨 트리거, 엣지 트리거, C10K, Netty EventLoop, 이벤트 루프 블로킹]
tags: [java/io, java/nio, java/network, java/concurrency, level/3, interview]
---

# 12-10. 논블로킹 I/O와 Selector — 스레드 하나로 연결 수천 개

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 블로킹 `read`는 데이터가 올 때까지 스레드를 통째로 재운다는 걸 봤어요(12-01). 그리고 NIO의 버퍼와 채널을 익혔죠(12-08).
> **이 노트**는 그 채널을 **논블로킹**으로 바꿔서 스레드 하나가 수많은 연결 가운데 "준비된 것만" 골라 처리하는 `Selector`를 봐요. 동시 연결 1,000개에서 연결마다 스레드를 두는 서버는 JVM 스레드 1,011개에 메모리가 113~122 MiB 늘었어요. Selector 서버는 스레드 11개에 22 MiB였고, 속도는 비슷했어요. 대신 함정이 셋 있어요. 처리한 키를 지우지 않으면 헛일을 하고, `OP_WRITE`를 늘 켜 두면 0.2초에 26만 번 헛깨어나고, 루프 안에서 느린 일을 하면 다른 연결이 모두 기다려요(응답 0 ms → 290 ms).
> **다음**은 블로킹·논블로킹·동기·비동기를 한 장으로 정리하고 비동기 채널(AIO)까지 보는 노트예요: [[12-11_IO_모델_총정리|12-11 I/O 모델 총정리]]
>
> **본편** 약 35분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3 · ⭐ 핵심 노트 · 🎬 애니메이션 · 🔬 로우레벨

## 1. 한 문장으로, 그리고 비유

> **논블로킹 I/O는 "지금 읽을 게 없으면 기다리지 말고 0을 돌려줘"라고 채널에 부탁하는 방식이고, `Selector`는 그런 채널 수천 개를 등록해 두었다가 운영체제(리눅스 epoll)에게 "준비된 채널만 알려 줘"라고 한 번에 묻는 도구예요. 그래서 스레드 하나가 기다림 없이 준비된 일만 처리하는 이벤트 루프를 만들 수 있어요.**

> [!tip] 🏭 자바 공장 비유 — 회선마다 상담원 vs 상황판 하나와 상담원 한 명
> 공장 고객센터에 전화 회선이 1,000개 있어요. 블로킹 방식은 **회선마다 상담원**을 한 명씩 앉혀요. 상담원은 수화기를 들고 손님이 말할 때까지 하염없이 기다려요. 대부분의 회선은 조용하니 상담원 대부분이 놀면서 월급(스택 메모리)을 받아요.
> Selector 방식은 관리사무소(커널)가 운영하는 **상황판** 하나를 둬요. 손님이 말을 시작한 회선에 불이 켜지고, 상담원 **한 명**이 불 켜진 회선만 차례로 받아요. 불이 하나도 없으면 상담원은 상황판 앞에서 졸아요(CPU 0).
>
> **비유가 깨지는 지점**: 진짜 상황판은 상담원이 받은 회선의 불을 **알아서 끄지 않아요**. 상담원이 직접 꺼야 해요(`it.remove()`, 6절). 그리고 상담원이 한 손님과 오래 통화하면 다른 회선은 불이 켜진 채로 **모두 기다려요**. 사람 상담원은 "잠깐만요" 하고 다른 전화를 받을 수 있지만, 이벤트 루프 스레드는 지금 하는 일을 끝내야만 다음 불을 봐요.

## 2. 그림으로 먼저

🎬 그림으로 먼저 봐요.

![[12-10_selector.svg]]

> [!note] 🎬 장면 해설
> ① 블로킹 방식은 연결마다 스레드를 하나씩 둬요. 스레드는 `read()`에서 데이터가 올 때까지 잠들어 있어요. 연결이 1,000개면 스레드도 1,000개예요.
> ② 논블로킹 방식은 채널을 `Selector`에 등록하며 관심사(`OP_READ` 등)를 알려요. 등록 결과가 `SelectionKey`예요.
> ③ `select()`를 부르면 준비된 채널이 생길 때까지 이벤트 루프 스레드 **하나**가 커널에서 잠들어요.
> ④ B와 D에 데이터가 오면 커널이 준비된 것만 골라 알려 줘요. `select()`가 2를 돌려주고, 두 키가 `selectedKeys`에 들어가요.
> ⑤ 키를 꺼내고(`it.next`) → 지우고(`it.remove`) → 처리해요. 데이터가 이미 와 있으니 `read`는 기다리지 않아요.
> ⑥ D까지 처리하면 다시 `select()`로 돌아가요. 이 반복이 **이벤트 루프**예요.
> ⑦ 함정: 키를 지우지 않으면 다음 바퀴에 또 처리해요. `OP_WRITE`를 늘 켜 두면 쓸 게 없어도 계속 깨어나요.
> ⑧ 함정: 루프 안에서 오래 걸리는 일을 하면 다른 연결이 모두 기다려요.
> ⑨ 실측: 동시 연결 1,000개에서 속도는 비슷하고, 차이는 스레드 수와 메모리에서 나요.

## 3. 논블로킹 채널 — 기다리지 않는 `read`와 `write`

네트워크 채널(`SocketChannel`·`ServerSocketChannel`·`DatagramChannel`)은 `configureBlocking(false)` 한 줄로 논블로킹이 돼요.

```java
SocketChannel ch = SocketChannel.open(address);
ch.configureBlocking(false);

int n = ch.read(buf);    // 읽을 게 없으면 기다리지 않고 0, 상대가 연결을 닫았으면 -1
int w = ch.write(buf);   // 소켓 보내기 버퍼에 들어간 만큼만 쓰고 돌아옴 — 0일 수도 있어요
```

블로킹 채널과 반환값의 뜻이 달라요. 블로킹 `read`는 "최소 1바이트를 읽거나 끝(-1)"이라 0을 돌려주지 않지만(12-02), 논블로킹 `read`의 **0은 "지금은 없음"이에요**. `write`도 블로킹이면 버퍼를 다 쓸 때까지 기다리지만, 논블로킹이면 **들어가는 만큼만** 쓰고 돌아와요.

상대가 아무것도 보내지 않고 받지도 않는 연결로 재 봤어요(실습 ①).

| 상황 | 결과 |
|---|---|
| 논블로킹 `read`, 받은 데이터 없음 | **0**을 돌려줌 (평균 1.6 μs 만에) |
| 논블로킹 `write`를 64 KiB씩 반복, 상대는 안 읽음 | 4,196,352바이트(약 4 MiB)까지 들어감 — 호출 66번, 그중 **일부만 쓴 호출 1번**, 그다음 `write` → **0** |
| 같은 채널을 블로킹으로 바꾸고 `read` | 0.5초 동안 돌아오지 않음 |

약 4 MiB는 내 소켓의 보내기 버퍼와 상대 소켓의 받기 버퍼가 다 찬 양이에요. 그 뒤로는 상대가 읽어 가기 전까지 넣을 자리가 없어요. 블로킹이었다면 여기서 스레드가 멈췄을 거예요.

그런데 0을 받았다고 계속 다시 물어보면(바쁜 대기) CPU만 태워요. "언제 다시 물어보면 되는지"를 알려 주는 게 `Selector`예요.

> [!warning] 파일 채널은 논블로킹이 안 돼요
> `FileChannel`은 `SelectableChannel`이 아니라서 `configureBlocking`도 `register`도 없어요. 운영체제가 일반 파일을 "언제나 준비됨"으로 취급하기 때문이에요(리눅스 epoll은 일반 파일 등록을 거절해요). 디스크 대기를 피하려면 스레드 풀이나 비동기 채널(12-11)을 써요.

**핵심 정리** — `configureBlocking(false)`인 채널의 `read`는 없으면 0, 끝이면 -1이고, `write`는 들어가는 만큼만 쓴다(0도 가능). 0을 받고 다시 묻는 바쁜 대기는 금물이고, "언제 다시 물을지"는 `Selector`가 알려 준다. 파일 채널은 논블로킹이 없다.

## 4. Selector와 SelectionKey — 상황판에 회선 올리기

```java
Selector selector = Selector.open();                   // 리눅스: epoll 인스턴스 하나
ch.configureBlocking(false);                           // 블로킹 채널은 등록할 수 없어요(IllegalBlockingModeException)
SelectionKey key = ch.register(selector, SelectionKey.OP_READ, attachment);
```

등록할 때 알려 주는 **관심사(interest set)는** 네 가지예요.

| 관심사 | 뜻 | 쓰는 채널 |
|---|---|---|
| `OP_ACCEPT` | 새 연결이 와서 `accept()`가 바로 돌아올 수 있음 | `ServerSocketChannel` |
| `OP_CONNECT` | 연결이 끝나서 `finishConnect()`를 부를 수 있음 | `SocketChannel`(클라이언트) |
| `OP_READ` | 읽을 데이터가 있음(또는 상대가 닫음) | `SocketChannel`·`DatagramChannel` |
| `OP_WRITE` | 보내기 버퍼에 자리가 있음 | `SocketChannel`·`DatagramChannel` |

`register`가 돌려주는 `SelectionKey`는 "이 채널을 이 셀렉터에 이 관심사로 올렸다"는 **등록 표**예요. 키 하나에 다섯 가지가 들어 있어요.

- `channel()`·`selector()` — 누가 어디에 등록됐는지
- `interestOps()` — 기다리는 일. 언제든 `key.interestOps(...)`로 바꿀 수 있어요.
- `readyOps()` — 지난 `select`에서 준비됐다고 확인된 일. `isReadable()`·`isWritable()` 등이 이걸 봐요.
- `attachment()` — 아무 객체나 매달 수 있는 자리. 보통 그 연결의 버퍼나 상태 객체를 달아요.

셀렉터는 키를 세 묶음으로 관리해요. 등록된 모든 키인 `keys()`, 지난 `select`에서 준비된 키인 `selectedKeys()`, 그리고 취소됐지만 아직 정리되지 않은 키들이에요. `key.cancel()`이나 채널의 `close()`로 취소한 키는 **다음 `select` 때** 실제로 등록이 풀려요.

**핵심 정리** — 논블로킹 채널을 `register(selector, 관심사, 첨부)`로 올리면 `SelectionKey`가 생긴다. 관심사는 ACCEPT·CONNECT·READ·WRITE, 키는 채널·셀렉터·관심사·준비 상태·첨부를 묶은 표이고, 연결별 상태는 첨부에 단다.

## 5. 이벤트 루프 한 바퀴 — 에코 서버

받은 바이트를 그대로 돌려주는 에코 서버예요. 실습 ②의 `nioServer()`를 간추렸어요.

```java
Selector selector = Selector.open();
ServerSocketChannel server = ServerSocketChannel.open().bind(new InetSocketAddress(8080));
server.configureBlocking(false);
server.register(selector, SelectionKey.OP_ACCEPT);

while (true) {
    selector.select();                                          // ① 준비된 게 생길 때까지 잠듦
    Iterator<SelectionKey> it = selector.selectedKeys().iterator();
    while (it.hasNext()) {
        SelectionKey key = it.next();                           // ② 꺼내기
        it.remove();                                            // ③ 지우기 ★
        if (!key.isValid()) continue;
        if (key.isAcceptable()) {                               // 새 연결
            SocketChannel c = server.accept();
            if (c == null) continue;                            // 그새 사라졌을 수도
            c.configureBlocking(false);
            c.register(selector, SelectionKey.OP_READ, ByteBuffer.allocate(4096));  // 연결마다 버퍼를 첨부
        } else {                                                // ④ 처리
            SocketChannel c = (SocketChannel) key.channel();
            ByteBuffer buf = (ByteBuffer) key.attachment();
            if (key.isReadable() && c.read(buf) == -1) { c.close(); continue; }
            buf.flip();
            c.write(buf);                                       // 일부만 써질 수 있어요
            buf.compact();                                      // 못 보낸 나머지를 앞으로(12-08)
            key.interestOps(buf.position() > 0 ? SelectionKey.OP_WRITE : SelectionKey.OP_READ);
        }
    }
}
```

블로킹 에코 서버는 `while ((n = in.read(b)) != -1) out.write(b, 0, n);` 한 줄이었어요. 논블로킹은 같은 일을 **상태 기계**로 풀어 써야 해요. 세 군데를 눈여겨보세요.

- **연결마다 버퍼를 첨부에 달아요.** 스레드 하나가 여러 연결을 번갈아 처리하니, "어디까지 읽었는지"를 스택(지역 변수)에 둘 수 없어요. 블로킹 코드에서는 스레드의 스택이 이 상태를 들고 있었어요.
- **`write`가 일부만 쓸 수 있어요.** 남은 바이트는 `compact()`로 버퍼 앞에 두고 관심사를 `OP_WRITE`로 바꿔요. 보내기 버퍼에 자리가 생기면 셀렉터가 깨워 주고, 다 보내면 다시 `OP_READ`로 돌아가요.
- **다 보내기 전에는 더 읽지 않아요.** 관심사에서 `OP_READ`를 빼면 내 받기 버퍼가 차고, TCP가 상대에게 "그만 보내"라고 알려요. 느린 상대 때문에 메모리가 무한히 쌓이지 않게 하는 **배압**(backpressure)이에요.

자바 11부터는 `selectedKeys`를 직접 다루지 않는 `select(Consumer)`도 있어요. 준비된 키마다 동작을 불러 주고, 키를 지우는 일도 셀렉터가 맡아요.

```java
selector.select(key -> handle(key));     // 자바 11+ — it.remove()를 잊을 일이 없어요
```

**핵심 정리** — 이벤트 루프는 `select()` → 키 꺼내기 → 지우기 → 처리의 반복이다. 연결별 상태는 첨부에, 못 다 쓴 데이터는 `compact()` 후 `OP_WRITE`로, 다 보낼 때까지 `OP_READ`를 빼서 배압을 건다. 자바 11+ `select(Consumer)`는 키 정리를 대신해 준다.

## 6. 함정 넷 — 지우기, `OP_WRITE`, 루프 막기, 깨우기

#### 함정 ① 처리한 키를 지우지 않으면

셀렉터는 `selectedKeys`에 키를 **넣기만 하고 빼지 않아요**. 연결 1개만 들어온 서버에서 `it.remove()` 없이 루프를 5바퀴 돌렸어요(실습 ③).

```
select가 0을 돌려준 바퀴 4 · 그런데도 accept를 부른 횟수 5 (진짜 연결 1, null 4) · selectedKeys에 남은 키 1
```

첫 바퀴에 연결을 받은 뒤로 새 연결은 없어서 `select()`가 0을 돌려줬어요. 그런데 `selectedKeys`에 지난 바퀴의 키가 **지난번 준비 상태 그대로** 남아 있어서, 루프는 매번 그 키를 다시 꺼내 `accept()`를 불렀고 `null`을 받았어요. 읽기 키였다면 `read`가 0을 돌려주는 헛일이 반복돼요. 그래서 `select()`의 반환값은 "새로 준비된 키 수"이지 "처리할 키 수"가 아니에요.

#### 함정 ② `OP_WRITE`를 늘 켜 두면

소켓은 보내기 버퍼에 자리만 있으면 "쓸 수 있음"이에요. 그런데 보내기 버퍼는 **거의 늘 비어 있어요**. 보낼 게 없는 소켓으로 0.2초 동안 `select`가 깨어난 횟수를 셌어요(실습 ④).

| 관심사 | 0.2초 동안 깨어난 횟수 |
|---|---|
| `OP_READ`만 | 0번 |
| `OP_READ \| OP_WRITE` | **262,451번** |

CPU 한 코어가 헛돌아요. `OP_WRITE`는 **"`write`가 다 못 쓴 데이터가 남았을 때만"** 켜고, 다 보내면 바로 꺼요(5절 코드).

#### 함정 ③ 이벤트 루프 안에서 오래 걸리는 일을 하면

루프 스레드는 하나예요. 한 키를 처리하는 동안 다른 키는 아무도 봐 주지 않아요. "느린 요청(S)"을 루프 안에서 300 ms 처리하게 하고, 그 직후 다른 연결이 보낸 "빠른 요청"의 응답 시간을 쟀어요(실습 ⑥).

| 이벤트 루프 | 빠른 요청의 응답 시간 |
|---|---|
| 모든 처리가 빠를 때 | 0 ms |
| 느린 요청을 루프 안에서 300 ms 처리 | **290 ms** |

데이터베이스 호출, 블로킹 파일 읽기, `Thread.sleep`, 큰 계산, 심지어 동기화된 로그 쓰기도 루프를 막아요. 느린 일은 **다른 스레드(풀)로 넘기고**, 결과가 나오면 루프에 돌려줘서 쓰게 해요. Netty 같은 프레임워크의 제1 규칙 "이벤트 루프를 막지 마라"가 이거예요.

#### 함정 ④ 다른 스레드에서 등록·변경하면 — `wakeup()`

`select()`에서 잠든 스레드를 다른 스레드가 깨우려면 `selector.wakeup()`을 불러요(실습 ⑤).

```
등록된 채널 없이 select() → 300 ms 뒤 상태 RUNNABLE · wakeup() 뒤 0.24~0.28 ms 만에 0을 돌려주고 깨어남
```

두 가지를 눈여겨보세요. 잠들어 있는데도 스레드 상태는 **`RUNNABLE`이에요**. 네이티브 코드(커널) 안에서 기다리는 건 JVM이 모르기 때문이에요(🔬). 스레드 덤프에서 `EPoll.wait`에 있는 `RUNNABLE` 스레드는 일하는 게 아니라 쉬는 중이에요.

그리고 자바 11부터는 다른 스레드가 `register`나 `interestOps`를 불러도 막히지 않지만, 그 변경은 **다음 `select`부터** 반영돼요. 루프가 이미 잠들어 있다면 새로 등록한 채널은 다른 일로 깨어날 때까지 감시되지 않아요. 그래서 다른 스레드에서 등록·변경했다면 `wakeup()`을 함께 불러요. 더 깔끔한 방법은 할 일을 큐에 넣고 `wakeup()`으로 루프를 깨워 **루프 스레드가 직접** 등록하게 하는 거예요(Netty가 이렇게 해요).

**핵심 정리** — ① 꺼낸 키는 지운다(`select()`가 0이어도 남은 키가 있을 수 있다). ② `OP_WRITE`는 못 다 쓴 데이터가 있을 때만(늘 켜면 0.2초에 26만 번 헛깨어남). ③ 루프 안에서 느린 일 금지(응답 0 → 290 ms). ④ 다른 스레드의 등록·변경은 다음 `select`부터라 `wakeup()`이 필요하고, 잠든 루프 스레드는 `RUNNABLE`로 보인다.

## 7. 얼마나 아끼나 — 동시 연결 1,000개

같은 에코 서버를 세 방식으로 만들고, 클라이언트 1,000개가 모두 연결한 뒤 64바이트를 20번씩 주고받게 했어요. 각 서버는 따로 띄운 JVM에서 돌렸어요(실습 ②, 세 번 실행).

| 서버 | 성공 | 끝난 시간 | 연결된 동안 JVM 스레드 | 메모리(RSS) |
|---|---|---|---|---|
| 연결마다 플랫폼 스레드 | 1000/1000 | 323\~391 ms | **1,011개** | 42 → 155\~164 MiB (**+113\~122**) |
| Selector 스레드 1개 | 1000/1000 | 369~406 ms | 11개 | 42 → 64 MiB (+22) |
| 연결마다 가상 스레드 | 1000/1000 | 351\~416 ms | 10개 | 42 → 76\~77 MiB (+34\~35) |

클라이언트 1,000개도 같은 JVM 안의 가상 스레드라서, 세 줄 모두에 클라이언트 몫이 똑같이 들어 있어요. 그걸 빼고 봐도 차이는 분명해요.

- **속도는 비슷해요.** 연결 1,000개, 2코어에서는 플랫폼 스레드가 오히려 조금 빨랐어요. Selector가 "더 빠른 I/O"는 아니에요.
- **차이는 기다리는 비용이에요.** 플랫폼 스레드는 스택과 커널 자료구조를 들고 잠들어요. 연결이 1만, 10만 개가 되면 스레드 수와 메모리, 문맥 전환이 한계가 돼요. 이게 1999년에 이름 붙은 **C10K 문제**(동시 연결 1만 개)예요.
- **가상 스레드는 둘의 장점을 합쳐요.** 코드는 블로킹 한 줄 그대로인데, 가상 스레드가 소켓에서 기다려야 하면 JDK가 그 소켓을 내부의 epoll에 올리고 가상 스레드를 캐리어 스레드에서 내려요(🔬). Selector 방식과 같은 일을 JDK가 대신 해 주는 셈이에요([[14-15_가상_스레드|14-15 가상 스레드]]).

그래서 요즘 애플리케이션 코드에서 `Selector`를 직접 쓸 일은 드물어요. Netty·Undertow·톰캣의 NIO 커넥터·Kafka 같은 **네트워크 프레임워크 안쪽**에 들어 있고, 우리는 그 위에서 핸들러를 써요. 그래도 이 노트의 그림을 알아야 "이벤트 루프를 막지 마라", "`OP_WRITE`와 배압", "스레드 덤프의 `RUNNABLE` 셀렉터 스레드"를 이해할 수 있어요.

> [!example]- 🔮 예측해 보기: CPU가 8코어인 서버에서 이벤트 루프 스레드 1개짜리 서버는 8코어를 다 쓸까? (클릭해서 정답 확인)
> **정답**: 아니요. 스레드 하나는 한 번에 코어 하나만 써요.
> **해설**: 이벤트 루프는 기다리는 비용을 없애 줄 뿐, 처리 자체를 나눠 주지는 않아요. 그래서 실제 서버는 이벤트 루프를 **여러 개** 둬요. 연결을 받는 루프(boss)가 새 연결을 처리 루프(worker) 여러 개에 나눠 주고, 각 연결은 평생 한 루프에만 묶여요. Netty의 기본 처리 루프 수는 코어 수의 2배예요. 이 구조를 **멀티 리액터 패턴**이라고 해요(🔬).

**핵심 정리** — 동시 연결 1,000개에서 세 방식의 속도는 비슷했고, 차이는 스레드(1,011 vs 11 vs 10)와 메모리(+113\~122 vs +22 vs +34\~35 MiB)에서 났다. Selector는 기다리는 비용을 없애는 도구이고, 가상 스레드는 같은 일을 JDK 안에서 해 주므로 블로킹 코드로도 같은 효과를 낸다.

## 8. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 논블로킹 채널: `read`는 없으면 0·끝이면 -1, `write`는 들어가는 만큼만(0 가능). 파일 채널은 논블로킹 불가
> 2. `register(selector, 관심사, 첨부)` → `SelectionKey`. 관심사 ACCEPT·CONNECT·READ·WRITE
> 3. 이벤트 루프 = `select()` → 꺼내기 → **지우기** → 처리, 연결별 상태는 첨부에
> 4. 일부만 쓴 데이터는 `compact()` 후 `OP_WRITE`, 다 보내면 `OP_READ`로 — 배압
> 5. 함정: 키를 안 지움(헛처리) · `OP_WRITE` 상시(0.2초에 26만 번) · 루프 막기(0 → 290 ms) · 다른 스레드의 등록은 `wakeup()`
> 6. 1,000 연결: 속도 비슷, 스레드 1,011 vs 11, 메모리 +113~122 vs +22 MiB
> 7. 리눅스 epoll(레벨 트리거), macOS kqueue, 윈도우 wepoll — 가상 스레드도 안에서 epoll을 써요

## 9. ✅ 스스로 설명해 보기

- [ ] 블로킹 채널과 논블로킹 채널의 `read`·`write` 반환값 차이를 말할 수 있다
- [ ] `SelectionKey`에 무엇이 들어 있는지, 관심사 네 가지가 각각 무엇인지 말할 수 있다
- [ ] 이벤트 루프 한 바퀴를 코드로 쓰고, `it.remove()`가 왜 필요한지 설명할 수 있다
- [ ] 부분 쓰기를 `OP_WRITE`로 처리하는 방법과, `OP_WRITE`를 늘 켜 두면 안 되는 이유를 말할 수 있다
- [ ] 이벤트 루프를 막으면 무슨 일이 생기는지 실험 숫자로 말할 수 있다
- [ ] Selector 방식과 가상 스레드 방식이 같은 문제를 어떻게 다르게 푸는지 말할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. `select()`가 0을 돌려주면 `selectedKeys()`는 비어 있다
> B. 논블로킹 `SocketChannel.read`는 읽을 데이터가 없으면 0을, 상대가 연결을 닫았으면 -1을 돌려준다
> C. 보낼 데이터가 생기는 즉시 알림을 받도록 `OP_WRITE`는 등록할 때부터 늘 켜 두는 것이 좋다
> D. `select()`에서 기다리는 스레드는 스레드 덤프에서 `WAITING` 상태로 보인다
> E. 논블로킹 `write`는 버퍼의 일부만 쓰고 돌아올 수 있다
> **정답**: B, E
> **해설**: 실습 ③에서 `select()`가 0을 돌려준 바퀴에도 지우지 않은 키가 `selectedKeys`에 남아 있었어요(A). 논블로킹 `read`의 0은 "지금은 없음", -1은 "끝"이에요(B, 퀴즈 2). 보내기 버퍼는 거의 늘 비어 있어 `OP_WRITE`를 켜 두면 0.2초에 26만 번 헛깨어났어요(C, 실습 ④). `select()` 중인 스레드는 네이티브 코드 안이라 `RUNNABLE`로 보여요(D, 실습 ⑤). 실습 ①에서 64 KiB씩 쓰다 일부만 들어간 호출이 있었어요(E).

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> try (ServerSocketChannel server = ServerSocketChannel.open().bind(new InetSocketAddress("127.0.0.1", 0));
>      SocketChannel c = SocketChannel.open(server.getLocalAddress())) {
>     SocketChannel peer = server.accept();
>     c.configureBlocking(false);
>     ByteBuffer b = ByteBuffer.allocate(64);
>     int none = c.read(b);
>     peer.write(ByteBuffer.wrap("hello".getBytes()));
>     Thread.sleep(50);
>     int five = c.read(b);
>     peer.close();
>     Thread.sleep(50);
>     int closed = c.read(b);
>     System.out.println(none + " " + five + " " + closed);
> }
> ```
> **정답**: `0 5 -1`
> **해설**: 처음엔 받은 게 없어서 논블로킹 `read`가 기다리지 않고 0을 돌려줘요. 상대가 5바이트를 보낸 뒤에는 5, 상대가 연결을 닫은 뒤에는 끝을 뜻하는 -1이에요. 블로킹 채널이었다면 첫 `read`에서 영원히 멈췄을 거예요.

> [!success] ➡️ 다음 노트
> [[12-11_IO_모델_총정리|12-11 I/O 모델 총정리]] — 지금까지 본 블로킹 스트림, 논블로킹 + Selector에 비동기 채널(`AsynchronousFileChannel`·`AsynchronousSocketChannel`)을 더해 "동기/비동기 × 블로킹/논블로킹" 네 칸을 한 장으로 정리해요. 가상 스레드가 그 표의 어디에 들어가는지도 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(epoll 세 시스템 콜과 JDK, 레벨 트리거와 엣지 트리거, `select()`가 세는 것, `wakeup`과 인터럽트, 왜 `RUNNABLE`인가, 운영체제별 구현, 가상 스레드의 poller, 리액터 패턴) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/12-10/` (`NioDemo.java`, 퀴즈 확인 `quiz/Quiz.java`). ②의 메모리는 `/proc/self/status`의 `VmRSS`로 재므로 리눅스 기준이에요.

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/12-10
> javac -d out NioDemo.java && java -cp out NioDemo        # ①~⑥ 전부
> java -cp out NioDemo 2                                   # ②만 (서버 세 개를 각각 새 JVM으로)
> javac -d quiz/qout quiz/Quiz.java && java -cp quiz/qout Quiz
> ```
> **변형 과제**
> 1. ②의 연결 수를 1,000에서 5,000으로 늘려 보세요(`ulimit -n`도 확인). 플랫폼 스레드 서버의 RSS와 스레드 수는 어떻게 변하나요? Selector 서버는요?
> 2. ③의 루프를 `selector.select(key -> ...)`(자바 11+)로 바꿔 보세요. `selectedKeys`에 남는 키가 있나요?
> 3. ⑥의 느린 처리를 `Executors.newVirtualThreadPerTaskExecutor()`로 넘기고, 결과는 큐에 넣은 뒤 `wakeup()`으로 루프에게 쓰게 해 보세요. 빠른 요청의 응답 시간이 다시 0 ms가 되나요?
> 4. `strace -f -e trace=epoll_create1,epoll_ctl,epoll_wait,eventfd2 java -cp out NioDemo 5`로 ⑤를 돌려 보세요. `wakeup()`이 어떤 시스템 콜로 보이나요?

### 🔬 내부 동작

#### epoll 세 시스템 콜과 JDK

리눅스의 `Selector` 구현은 `sun.nio.ch.EPollSelectorImpl`이에요. epoll은 시스템 콜 세 개로 이뤄져요.

| epoll | 하는 일 | JDK에서 |
|---|---|---|
| `epoll_create` | 커널에 "감시 목록" 하나를 만듦 | `Selector.open()` |
| `epoll_ctl(ADD/MOD/DEL)` | 목록에 fd와 관심 이벤트를 넣고·바꾸고·뺌 | `register`·`interestOps`·취소 — 큐에 모아 뒀다가 **다음 `select` 시작 때** 반영(`processUpdateQueue`) |
| `epoll_wait` | 준비된 fd가 생길 때까지 잠들었다가 준비된 것만 돌려줌 | `select()` — 한 번에 최대 1,024개(`NUM_EPOLLEVENTS`) |

옛 방식인 `select(2)`·`poll(2)`은 부를 때마다 **감시할 fd 전체 목록**을 커널에 넘기고, 커널은 그걸 처음부터 끝까지 훑어요. 연결 1만 개 중 2개만 준비돼도 1만 개를 매번 넘기고 훑으니 O(전체)예요. epoll은 감시 목록을 **커널이 들고 있고**, 데이터가 도착하는 순간 그 fd를 "준비 목록"에 걸어 둬서, `epoll_wait`는 준비된 것만 가져가요. O(준비된 수)라서 연결이 많아도 느려지지 않아요. JDK는 자바 6부터 리눅스 기본 셀렉터로 epoll을 써요(JDK-6330315). `PollSelectorImpl`(poll 기반)도 남아 있어서 `-Djava.nio.channels.spi.SelectorProvider=sun.nio.ch.PollSelectorProvider`로 바꿔 볼 수 있어요.

#### 레벨 트리거와 엣지 트리거

epoll은 두 가지로 알려 줄 수 있어요. **레벨 트리거**는 "읽을 게 남아 있는 동안" 매번 알려 주고, **엣지 트리거**(`EPOLLET`)는 "새로 도착한 순간"에만 한 번 알려 줘요. JDK의 `EPollSelectorImpl`은 레벨 트리거예요(`EPOLLET`을 쓰지 않아요). 그래서 한 번에 다 읽지 않아도 다음 `select`가 또 알려 줘요. 함정 ②에서 `OP_WRITE`가 26만 번 깨어난 것도 레벨 트리거라서예요. "쓸 수 있는 상태"가 계속되니 매번 알려 줬죠.

엣지 트리거는 알림 횟수가 적은 대신 "알림을 받으면 `read`가 0(EAGAIN)을 돌려줄 때까지 **끝까지** 읽어야 한다"는 규칙을 지켜야 해요. 놓치면 다시는 안 알려 줘요. Netty의 네이티브 epoll 전송(`netty-transport-native-epoll`)은 JDK 셀렉터 대신 JNI로 epoll을 직접 쓰고, 기본이 엣지 트리거예요.

#### `select()`가 세는 것

`SelectorImpl.processReadyEvents`를 보면 반환값의 정체가 보여요. 준비된 키가 이미 `selectedKeys`에 있으면 **준비 상태에 새 비트가 더해질 때만** 1을 세고, 없으면 `selectedKeys`에 넣으며 1을 세요. 그래서 함정 ①에서 지우지 않은 키는 `selectedKeys`에 남은 채 "새로 바뀐 것 없음"으로 0이 나왔어요. 반대로 `select(Consumer)`(자바 11+)는 `selectedKeys`를 쓰지 않고, 준비된 키마다 동작을 바로 불러요.

#### `wakeup`과 인터럽트 — eventfd

JDK 25의 `EPollSelectorImpl`은 셀렉터를 열 때 리눅스 **eventfd**를 하나 만들어 epoll 목록에 함께 넣어 둬요. `wakeup()`은 그 eventfd에 값을 써서 "읽을 게 생겼다"로 만들고, `epoll_wait`가 깨어나요. 루프는 깨어난 fd가 eventfd면 값을 비우고 0개 준비로 돌아가요. 실습 ⑤의 0.24~0.28 ms가 이 왕복이에요. `select()` 중인 스레드를 **인터럽트**해도 내부에서 `wakeup()`이 불려 바로 돌아오는데, 예외를 던지지 않고 **인터럽트 상태만 켜 둬요**. 루프에서 `Thread.interrupted()`를 확인하지 않으면 다음 `select()`도 곧바로 돌아와 헛돌 수 있어요.

#### 왜 `RUNNABLE`인가

JVM의 스레드 상태는 **자바 코드가** 무엇을 하는지만 알아요. `select()`는 네이티브 메서드 `EPoll.wait`를 부르고, 그 안의 `epoll_wait`에서 커널이 스레드를 재워요. JVM이 보기엔 "네이티브 코드를 실행 중"이라 `RUNNABLE`이에요. 블로킹 소켓의 `read`에서 기다리는 플랫폼 스레드도 똑같이 `RUNNABLE`로 보여요. 진짜로 일하는지는 스레드 덤프를 몇 번 떠서 스택이 변하는지, 또는 `top -H`의 스레드별 CPU로 확인해요.

#### 운영체제별 구현

| 운영체제 | JDK 셀렉터 | 커널 기능 |
|---|---|---|
| 리눅스 | `EPollSelectorImpl` | epoll (자바 6부터 기본) |
| macOS·BSD | `KQueueSelectorImpl` | kqueue — epoll처럼 감시 목록을 커널이 들고 있음 |
| 윈도우 | `WEPollSelectorImpl` | wepoll 라이브러리(윈도우의 AFD 위에 epoll 같은 API) — 자바 17부터 (JDK-8266369) |

자바 코드는 같지만 성능 특성과 버그는 운영체제마다 달라요. 옛 JDK의 "`select()`가 0을 돌려주며 끝없이 깨어나 CPU 100%" 버그(JDK-6427854·JDK-6527572) 때문에, Netty는 지금도 `select()`가 일찍 돌아오는 일이 연속 512번 생기면 셀렉터를 새로 만들어 키를 옮기는 방어 코드(`io.netty.selectorAutoRebuildThreshold`)를 갖고 있어요.

#### 가상 스레드의 poller

자바 21+ 가상 스레드에서 블로킹 소켓 `read`를 부르면 JDK는 소켓을 내부적으로 논블로킹으로 두고 먼저 읽어 봐요. 읽을 게 없으면 그 fd를 **poller**(리눅스는 `sun.nio.ch.EPollPoller`)의 epoll에 올리고 가상 스레드를 파킹해 캐리어 스레드를 비워 줘요. 데이터가 오면 poller 스레드가 그 가상 스레드를 깨워요. poller는 `EPOLLONESHOT`으로 등록해서, 한 번 알린 fd는 다시 등록(`EPOLL_CTL_MOD`)할 때까지 더 알리지 않아요. 기다리던 가상 스레드 하나만 깨우면 되니까요. 실습 ②의 가상 스레드 서버가 스레드 10개로 1,000 연결을 처리한 비밀이에요. 자세한 마운트·언마운트는 [[14-15_가상_스레드|14-15 가상 스레드]]에서 봐요.

#### 리액터 패턴 — 싱글에서 멀티로

이 노트의 이벤트 루프는 **리액터 패턴**이에요. 이벤트를 기다렸다가(디멀티플렉서 = 셀렉터) 알맞은 처리기(핸들러)에 나눠 주는 구조죠. 더그 리(Doug Lea)의 강연 자료 「Scalable IO in Java」가 자바에서 이 패턴을 단계별로 정리했어요.

- **싱글 리액터**: 스레드 하나가 accept·read·처리·write를 다 해요. 이 노트의 에코 서버예요. 처리가 무거우면 함정 ③에 빠져요.
- **싱글 리액터 + 작업 스레드 풀**: I/O는 루프가, 무거운 처리는 풀이 맡아요.
- **멀티 리액터**: 연결을 받는 메인 리액터(Netty의 boss 그룹)가 새 연결을 하위 리액터 여러 개(worker 그룹)에 나눠 주고, 각 연결은 평생 한 리액터에 묶여요. 한 연결의 이벤트는 늘 같은 스레드가 처리하니 핸들러에 락이 필요 없어요. Netty의 기본 worker 수는 코어 수 × 2예요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.4 | NIO — `Selector`·`SelectionKey`·논블로킹 `SocketChannel` | JSR 51 |
| 6 | 리눅스 기본 셀렉터가 epoll | JDK-6330315 |
| 7 | NIO.2 — 비동기 채널(`AsynchronousSocketChannel` 등), `NetworkChannel` | JSR 203 (12-11) |
| 11 | `select(Consumer)`·`selectNow(Consumer)`, 셀렉터 구현 재작성 — `select` 중에도 `register`·`interestOps`가 막히지 않고 다음 `select`부터 반영 | API 문서 `@since 11` |
| 17 | 윈도우 셀렉터가 wepoll 기반으로 | JDK-8266369 |
| 21 | 가상 스레드 정식 — 블로킹 소켓 I/O가 내부 poller(epoll)를 사용 | JEP 444 |

자바 10까지는 `select()`가 진행 중일 때 다른 스레드의 `register`가 **`select`가 끝날 때까지 막혔어요**. "등록 코드가 멈췄다"는 오래된 질문들의 원인이 이거였고, 그때도 해결책은 `wakeup()`이었어요.

### 🔁 다른 언어로 치면

- **C**: `epoll_create1`·`epoll_ctl`·`epoll_wait`(리눅스), `kqueue`·`kevent`(BSD·macOS)를 직접 써요. libevent·libev·libuv가 이걸 감싼 이벤트 루프 라이브러리예요.
- **Node.js**: 프로그램 전체가 libuv 이벤트 루프 **하나** 위에서 돌아요. "이벤트 루프를 막지 마라(Don't block the event loop)"는 Node의 가장 유명한 규칙이에요. 함정 ③과 같은 이야기예요.
- **Go**: 고루틴이 소켓에서 기다리면 런타임의 netpoller(epoll·kqueue)에 올리고 고루틴을 재워요. 코드는 블로킹처럼 쓰고 안에서는 논블로킹 — 자바 가상 스레드와 같은 설계예요.
- **Python**: `selectors` 모듈이 자바 `Selector`와 거의 같은 API예요(`DefaultSelector`가 epoll·kqueue를 고름). `asyncio`의 이벤트 루프가 그 위에 있어요.
- **Rust**: `mio`가 epoll·kqueue·IOCP를 감싼 크레이트이고, `tokio`가 그 위에서 `async`/`await` 런타임을 제공해요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "Selector(NIO) 서버가 블로킹 서버보다 빠르다"
> **사실**: 동시 연결 1,000개에서 플랫폼 스레드 서버가 323\~391 ms, Selector 서버가 369\~406 ms로 비슷했어요(실습 ②). Selector가 아끼는 건 **기다리는 비용**(스레드 1,011 → 11개, 메모리 +113\~122 → +22 MiB)이에요. 연결이 적고 요청이 바쁜 서버라면 블로킹이 더 단순하고 충분히 빨라요.

> [!bug] 🙅 흔한 오해: "논블로킹이면 비동기다"
> **사실**: 논블로킹 `read`는 "지금 없으면 0"을 돌려줄 뿐, 데이터가 오면 **내가 다시 불러서** 읽어야 해요(준비됐다는 알림 → 직접 읽기). 비동기 I/O는 "읽어 두면 알려 줘"를 맡기고 **완료** 알림을 받아요. 이 차이가 12-11의 표에서 칸을 나눠요.

> [!bug] 🙅 흔한 오해: "`select()`가 0을 돌려주면 할 일이 없다"
> **사실**: `wakeup()`이나 인터럽트로 깨어났을 수 있고(실습 ⑤에서 0), 지우지 않은 키가 `selectedKeys`에 남아 있을 수도 있어요(실습 ③). 반환값은 "이번에 새로 준비된 키 수"일 뿐이에요. 루프는 반환값과 상관없이 `selectedKeys`를 돌고, 깨운 이유(큐에 쌓인 할 일, 종료 신호)도 함께 확인해야 해요.

### 🏭 20년차 실무 노트

- **`Selector`를 직접 짜기 전에 Netty를 보세요.** 부분 읽기·쓰기, 배압, TLS(`SSLEngine`), 타임아웃, 셀렉터 버그 방어까지 직접 짜면 수천 줄이에요. 프로토콜 서버를 새로 만드는 게 아니라면 프레임워크를 쓰고, 이 노트는 "그 안에서 무슨 일이 일어나는지"를 이해하는 데 쓰세요.
- **가상 스레드가 있다면 블로킹 코드부터.** 자바 21+에서 요청마다 가상 스레드를 두면 스레드 10개로 1,000 연결을 처리했어요(실습 ②). 코드가 단순하고, 스택 트레이스와 디버거가 그대로 동작해요. 연결 수만 개 이상의 프록시·게이트웨이처럼 마지막 메모리까지 짜내야 할 때 이벤트 루프를 고려하세요.
- **이벤트 루프 스레드의 블로킹을 테스트에서 잡으세요.** Reactor 진영의 BlockHound 같은 도구는 "논블로킹이어야 할 스레드에서 블로킹 호출이 일어나면" 예외를 던져 줘요. 로그 설정(동기 파일 쓰기), DNS 조회(`InetAddress.getByName`), `synchronized` 경합처럼 숨어 있는 블로킹이 자주 걸려요.
- **스레드 덤프에서 `EPoll.wait`의 `RUNNABLE`은 쉬는 중이에요.** CPU 사용률 조사 때 이벤트 루프 스레드가 `RUNNABLE`이라고 범인으로 몰지 마세요. 반대로 이벤트 루프 스레드가 `EPoll.wait`가 아닌 곳(JDBC, `sleep`)에 자주 찍히면 그게 범인이에요.

> [!danger] 🔥 실무 사고 — "평소엔 5 ms인 API가 가끔 수백 ms씩 튀어요"
> **증상**: Netty 기반 API 게이트웨이의 p99 응답 시간이 하루에 몇 번씩 300~800 ms로 튀었어요. 그 순간 CPU도 메모리도 여유가 있었고, 튀는 요청들의 경로는 서로 아무 관계가 없었어요.
> **원인**: 인증 핸들러가 토큰 검증용 공개 키를 캐시에서 못 찾으면 **이벤트 루프 스레드 안에서** 블로킹 HTTP 호출로 키를 받아 오고 있었어요. 키가 만료되는 순간 그 호출이 수백 ms 걸렸고, 같은 이벤트 루프에 묶인 수백 개 연결이 모두 그 시간만큼 기다렸어요(함정 ③, 실습 ⑥의 0 → 290 ms). 스레드 덤프에서 `nioEventLoopGroup-3-2` 스레드가 `EPoll.wait` 대신 블로킹 소켓 읽기(`NioSocketImpl.read`)에 있는 게 결정적 단서였어요.
> **해결**: 키 조회를 별도 실행기(가상 스레드)로 넘기고 결과가 오면 이벤트 루프에서 이어서 처리하게 바꿨어요. 키는 만료 전에 미리 갱신하게 했고, 테스트에 BlockHound를 넣어 같은 실수를 빌드에서 잡게 했어요.
> **교훈**: 이벤트 루프의 장애는 "느린 요청 하나"가 아니라 "그 루프에 묶인 모든 연결"의 장애예요. 이벤트 루프 안에서는 무엇이 블로킹인지 모르면 부르지 마세요.

### 🎤 면접 포인트

> [!question]- Q. NIO의 Selector는 어떻게 스레드 하나로 많은 연결을 처리하나요?
> **답변 뼈대**: 블로킹 I/O는 읽을 데이터가 올 때까지 스레드를 재우므로 연결마다 스레드가 필요합니다. NIO는 채널을 논블로킹으로 설정해 데이터가 없으면 기다리지 않고 0을 돌려주게 하고, 이런 채널들을 `Selector`에 관심사(`OP_ACCEPT`·`OP_READ`·`OP_WRITE` 등)와 함께 등록합니다. 이벤트 루프 스레드는 `select()`로 운영체제에 "준비된 채널이 생길 때까지" 기다림을 맡기고, 깨어나면 `selectedKeys`에서 준비된 키만 꺼내 지운 뒤 처리하고 다시 `select()`로 돌아갑니다. 리눅스에서는 epoll로 구현되어 커널이 감시 목록을 들고 있고 준비된 것만 돌려주므로 연결 수가 많아도 비용이 준비된 수에 비례합니다. 실측으로 동시 연결 1,000개에서 연결마다 스레드를 두면 스레드 1,011개에 메모리가 113~122 MiB 늘었고, Selector는 스레드 11개에 22 MiB였으며 속도는 비슷했습니다.
> **꼬리 질문** → "이벤트 루프에서 주의할 점은요?" → 처리한 키를 `selectedKeys`에서 지워야 하고, `OP_WRITE`는 다 못 쓴 데이터가 있을 때만 켜야 하며(늘 켜면 CPU가 헛돕니다), 루프 안에서 DB 호출 같은 블로킹 작업을 하면 그 루프의 모든 연결이 기다리므로 별도 스레드로 넘겨야 합니다. 다른 스레드에서 채널을 등록하면 다음 `select`부터 반영되므로 `wakeup()`이 필요합니다.
> **꼬리 질문 2** → "가상 스레드가 있으면 NIO가 필요 없나요?" → 애플리케이션 코드에서는 대부분 그렇습니다. 가상 스레드는 블로킹 코드를 쓰더라도 JDK가 내부에서 소켓을 epoll에 올리고 가상 스레드를 캐리어에서 내리므로, Selector가 하던 일을 대신 해 줍니다. 다만 Netty 같은 프레임워크나 수십만 연결을 다루는 프록시는 여전히 이벤트 루프를 쓰고, 가상 스레드도 synchronized 블록 안의 블로킹이나 네이티브 호출처럼 캐리어를 붙잡는 경우를 주의해야 합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, 리눅스 6.18, 2코어): `NioDemo.java`(①~⑥, ②는 세 번 실행), 퀴즈 2(`0 5 -1`), 인터럽트된 스레드의 `select(2000)`이 0.2 ms 만에 0을 돌려주고 인터럽트 상태 유지·다음 `select`도 즉시 반환, `-Djava.nio.channels.spi.SelectorProvider=sun.nio.ch.PollSelectorProvider` → `PollSelectorImpl`
- JDK 25 소스·API 문서: `sun/nio/ch/EPollSelectorImpl.java`(`EPOLL_CTL_ADD/MOD/DEL`, `processUpdateQueue`, eventfd로 `wakeup`, `NUM_EPOLLEVENTS = min(fdLimit, 1024)`, `EPOLLET` 없음), `sun/nio/ch/SelectorImpl.java`(`processReadyEvents`), `sun/nio/ch/EPollPoller.java`(`EPOLLONESHOT`), `java.nio.channels.Selector`(`select(Consumer)` @since 11, 인터럽트 시 상태만 설정, `selectedKeys`는 스레드 안전하지 않음), `SelectableChannel.register`·`SelectionKey.interestOps`("may be invoked at any time … seen by the next selection operation")
- 리눅스 매뉴얼 `epoll(7)`(레벨·엣지 트리거), `epoll_ctl(2)`(`EPOLLONESHOT`), `eventfd(2)`
- [JDK-6330315 — Selectors should use epoll on Linux](https://bugs.openjdk.org/browse/JDK-6330315) · [JDK-8266369 — Add wepoll based Selector](https://mail.openjdk.org/pipermail/nio-dev/2021-May/008955.html) · JEP 444
- [Netty `NioEventLoop` 소스 — selectorAutoRebuildThreshold 512, JDK-6427854·JDK-6527572](https://netty.io/4.1/xref/io/netty/channel/nio/NioEventLoop.html)
- Doug Lea, 「Scalable IO in Java」(리액터 패턴), Dan Kegel, 「The C10K problem」
