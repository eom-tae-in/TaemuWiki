---
id: "12-08"
title: "NIO 핵심: Buffer와 Channel"
part: "[[12-00_입출력_IO와_NIO_지도]]"
level: 3
since: "1.4"
checked_jdk: 25
status: review
prereq: ["[[12-01_IO의_기초]]", "[[12-02_바이트_스트림]]", "[[12-04_데코레이터로_읽는_IO_클래스]]"]
aliases: [NIO, New I/O, ByteBuffer, Buffer, Channel, FileChannel, position, limit, capacity, flip, clear, compact, rewind, remaining, 다이렉트 버퍼, direct buffer, allocateDirect, 힙 버퍼, heap buffer, MaxDirectMemorySize, Cannot reserve direct buffer memory, jdk.nio.maxCachedBufferSize, 임시 다이렉트 버퍼, BufferPoolMXBean, 바이트 순서, ByteOrder, 빅 엔디언, 리틀 엔디언, pread, ClosedByInterruptException, 스캐터 개더, scatter gather]
tags: [java/io, java/nio, level/3, interview]
---

# 12-08. NIO 핵심: Buffer와 Channel — 표시 세 개로 움직이는 바이트 상자

> [!abstract] 🧭 이 노트의 자리
> **앞에서** `java.io` 스트림을 봤어요. 한 방향으로 흘러가고(12-02), 층을 쌓아 기능을 더하고(12-04), 자바 `byte[]`로 읽으면 커널 → C 버퍼 → 자바 배열로 **두 번 복사**된다는 것(12-01)도요.
> **이 노트**는 자바 1.4가 들여온 다른 모델, **NIO**의 두 부품을 열어요. 바이트를 담는 상자 **`ByteBuffer`** 와, 그 상자를 주고받는 통로 **`Channel`** 이에요. 버퍼는 `position`·`limit`·`capacity` 세 표시로 움직이는데, `flip`을 잊자 11바이트 대신 0이 5바이트 쓰였고, `clear`를 잊자 `read`가 0만 돌려주며 끝나지 않았어요. 그리고 힙 밖에 사는 **다이렉트 버퍼**가 12-01의 복사 하나를 없애는 대신 무엇을 치르는지 재 봐요. 큰 힙 버퍼를 스레드 넷이 채널에 한 번씩 썼더니 **숨은 다이렉트 버퍼** 때문에 프로세스 메모리가 129 MiB 늘어나 줄지 않았어요.
> **다음**은 버퍼를 아예 파일에 겹쳐 놓는 메모리 맵과, 복사 없이 옮기는 제로 카피예요: [[12-09_메모리_맵_파일과_제로_카피|12-09 메모리 맵 파일과 제로 카피]]
>
> **본편** 약 35분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3 · 🎬 애니메이션

## 1. 한 문장으로, 그리고 비유

> **`Channel`은 파일·소켓 같은 I/O 대상과 이어진 양방향 통로이고, `ByteBuffer`는 그 통로로 주고받을 바이트를 담는 고정 크기 상자예요. 상자는 `position`(다음 칸)·`limit`(여기까지)·`capacity`(전체) 세 표시로만 상태를 나타내서, "채운 다음엔 `flip`, 비운 다음엔 `clear`·`compact`"라는 짝을 직접 맞춰야 해요.**

> [!tip] 🏭 자바 공장 비유 — 컨베이어 대신 팔레트와 하역장
> `java.io` 스트림은 **컨베이어 벨트**예요. 한 방향으로만 흐르고, 물건이 오는 대로 하나씩 받아요. NIO의 채널은 **하역장**이에요. 트럭(파일·소켓)과 공장 사이를 오가는데, 물건은 **팔레트**(버퍼) 단위로 실어요. 팔레트에는 칸이 정해져 있고(`capacity`), 작업자는 "다음에 올릴 칸"(`position`)과 "여기까지만"(`limit`) 표지판 두 개를 옮기며 일해요.
> 팔레트를 다 채웠으면 표지판을 "처음부터 여기까지 내리기"로 바꿔야 해요(`flip`). 다 내렸으면 "다시 처음부터 채우기"로 돌려놔요(`clear`). 덜 내린 게 있으면 앞으로 모아 두고 이어서 채워요(`compact`).
>
> **비유가 깨지는 지점**: 진짜 팔레트는 물건을 내리면 비지만, 버퍼는 `clear`해도 **내용이 그대로 남아요.** 표지판만 되돌릴 뿐이에요. 그래서 표지판을 잘못 두면 지난번 물건이나 빈칸을 그대로 실어 보내요(4절).

## 2. 그림으로 먼저

🎬 그림으로 먼저 봐요.

![[12-08_flip.svg]]

> [!note] 🎬 장면 해설
> ① `allocate(8)`은 빈 칸 8개와 `position=0`, `limit=8`로 시작해요. 읽고 쓰는 범위는 늘 `[position, limit)`이에요.
> ② `put`은 `position` 칸에 쓰고 한 칸 밀어요.
> ③ `flip()`은 `limit`을 지금 `position`(3)으로 옮기고 `position`을 0으로 되돌려요. 쓰기에서 읽기로 바꾸는 거예요.
> ④ `get`도 `position`을 밀어요. 이제 남은 건 c 하나예요.
> ⑤ `compact()`는 덜 읽은 c를 맨 앞으로 복사하고, 그 뒤부터 다시 쓸 수 있게 `position=1`, `limit=8`로 해요.
> ⑥ c 뒤에 d, e를 이어서 써요.
> ⑦ `flip()` 후 `channel.write(buf)`는 `[position, limit)`의 3바이트를 보내고 `position`을 3으로 옮겨요.
> ⑧ `clear()`는 표시만 처음으로 되돌려요. c, d, e는 그대로 남아 있어요.
> ⑨ `flip`을 잊고 쓰면 `position`(3)부터 `limit`(8)까지, 쓰지도 않은 빈칸 5개를 보내요.

## 3. 스트림과 무엇이 다른가

| | `java.io` 스트림 | NIO 채널 + 버퍼 |
|---|---|---|
| 방향 | 입력 또는 출력, 한쪽만 | `FileChannel`·`SocketChannel`은 **읽기·쓰기 둘 다** |
| 단위 | 바이트·배열 | **버퍼**(위치 표시를 가진 상자) |
| 위치 | 앞에서부터 차례로 | `position(n)`으로 옮기거나 `read(buf, 위치)`로 **위치 지정 읽기** |
| 기다리기 | 늘 블로킹 | 소켓 채널은 **논블로킹** 가능(12-10) |
| 덤 | — | 여러 버퍼로 한 번에 읽기·쓰기(scatter/gather), 메모리 맵·`transferTo`(12-09), 파일 잠금(`FileLock`), `force` |

채널은 이렇게 얻어요.

```java
try (FileChannel ch = FileChannel.open(path, StandardOpenOption.READ)) { … }   // 자바 7부터
FileChannel ch = new FileInputStream(f).getChannel();                          // 옛 스트림에서
SocketChannel sc = SocketChannel.open(new InetSocketAddress("example.com", 80)); // 네트워크(12-10, 22-02)
InputStream in = Channels.newInputStream(ch);                                  // 거꾸로 스트림으로
```

스트림을 버리라는 게 아니에요. 단순히 끝까지 읽고 쓰는 일은 스트림(`Files.newInputStream`, `transferTo`)이 더 간단해요. 채널이 빛나는 건 **임의 위치 접근, 여러 스레드의 동시 읽기, 논블로킹 네트워크, 메모리 맵, 커널 복사**처럼 스트림으로는 안 되는 일이에요.

**핵심 정리** — 채널은 양방향이고 위치를 다룰 수 있고 버퍼 단위로 주고받는다. 소켓 채널은 논블로킹이 된다. 단순한 순차 읽기·쓰기는 스트림, 위치·동시성·논블로킹·커널 복사가 필요하면 채널.

## 4. 버퍼의 세 표시 — `flip`·`clear`·`compact`

모든 `Buffer`는 늘 `0 ≤ position ≤ limit ≤ capacity`를 지켜요. 연산은 이 표시만 바꿔요(실습 ①).

```text
① allocate(8)              [_ _ _ _ _ _ _ _] position=0 limit=8 capacity=8 remaining=8
   put a, b, c              [a b c _ _ _ _ _] position=3 limit=8 capacity=8 remaining=5
   flip()                   [a b c _ _ _ _ _] position=0 limit=3 capacity=8 remaining=3
   get() → a, get() → b     [a b c _ _ _ _ _] position=2 limit=3 capacity=8 remaining=1
   compact()                [c b c _ _ _ _ _] position=1 limit=8 capacity=8 remaining=7
   put d, e                 [c d e _ _ _ _ _] position=3 limit=8 capacity=8 remaining=5
   flip()                   [c d e _ _ _ _ _] position=0 limit=3 capacity=8 remaining=3
   clear()                  [c d e _ _ _ _ _] position=0 limit=8 capacity=8 remaining=8  ← 내용은 그대로
   2칸에 3바이트 put → BufferOverflowException · flip한 빈 버퍼에서 get → BufferUnderflowException
```

| 메서드 | `position` | `limit` | 언제 |
|---|---|---|---|
| `put`·`get`(상대) | +n | — | 쓰기·읽기 |
| `put(i, x)`·`get(i)`(절대) | — | — | 표시를 건드리지 않고 특정 칸 |
| `flip()` | 0 | 지금 `position` | **채운 뒤, 비우기 전에** |
| `clear()` | 0 | `capacity` | 다 비운 뒤, 다시 채우기 전에(내용은 안 지움) |
| `compact()` | 남은 수 | `capacity` | **덜 비운 채로** 다시 채우기 전에(남은 걸 앞으로 복사) |
| `rewind()` | 0 | — | 같은 내용을 다시 읽기 |
| `mark()`·`reset()` | 표시해 둔 곳으로 | — | 잠깐 앞을 보고 되돌아오기 |

이 짝을 잊으면 어떻게 될까요(실습 ②)?

```text
② read 11바이트 → flip 없이 write → 5바이트 씀, 파일 내용 [0, 0, 0, 0, 0] (뒤쪽 빈칸 5개)
   clear 없이 4바이트 버퍼로 반복 → 20바퀴 동안 끝나지 않음, read가 0을 돌려준 횟수 19 · 파일 "HellHellHellHell…"
   flip → write → compact 반복 → "Hello, NIO!"
```

- **`flip`을 잊으면**: 16칸 버퍼에 11바이트를 읽은 뒤 바로 쓰자, `[11, 16)`의 **빈칸 5개(0)** 가 쓰였어요. 읽은 내용은 하나도 안 갔어요.
- **`clear`를 잊으면**: 첫 바퀴 뒤 버퍼에 남은 칸이 없으니 `read`가 계속 **0**을 돌려줘요. `-1`(끝)이 아니라서 반복이 끝나지 않고, 같은 "Hell"을 계속 썼어요. 실제 코드라면 CPU를 100% 쓰며 멈춘 것처럼 보여요.
- **정석 반복문**은 `read → flip → write → compact`예요. `write`가 일부만 보내도(소켓에서 흔해요, 12-10) `compact`가 남은 바이트를 앞으로 모아 다음 바퀴에 이어서 보내요.

```java
ByteBuffer buf = ByteBuffer.allocateDirect(64 * 1024);
while (in.read(buf) != -1 || buf.position() > 0) {   // 더 읽을 게 있거나, 아직 덜 보낸 게 있으면
    buf.flip();                                       // 채운 것 → 비울 준비
    out.write(buf);                                   // 보낸 만큼 position 이동
    buf.compact();                                    // 덜 보낸 것은 앞으로, 이어서 채울 준비
}
```

**핵심 정리** — 버퍼는 `[position, limit)`만 읽고 쓴다. 채운 다음엔 `flip`, 다 비운 다음엔 `clear`, 덜 비웠으면 `compact`. `flip`을 잊으면 빈칸을 보내고, `clear`를 잊으면 `read`가 0을 돌려주며 끝나지 않는다. 정석은 `read → flip → write → compact`.

## 5. 바이트 순서와 버퍼 뷰

`ByteBuffer`는 `putInt`·`getLong` 같은 기본형 메서드를 가지고, 기본 바이트 순서는 **빅 엔디언**이에요(12-04의 `DataOutputStream`과 같아요). 리틀 엔디언 형식(많은 파일 형식, x86 메모리)을 다룰 땐 `order`를 바꿔요(실습 ③).

```text
③ putInt(0x01020304): 기본(BIG_ENDIAN) 01 02 03 04 · LITTLE_ENDIAN 04 03 02 01 · 빅으로 쓴 걸 리틀로 읽으면 0x4030201 · 이 CPU의 nativeOrder LITTLE_ENDIAN
```

같은 바이트를 순서를 잘못 알고 읽으면 0x01020304가 0x04030201이 돼요. 예외 없이 **틀린 숫자**가 나오니, 바이너리 형식을 다룰 땐 명세의 바이트 순서를 먼저 확인하세요.

버퍼는 같은 내용을 **공유하는 다른 시야**를 만들 수 있어요(실습 ④).

```text
④ slice(2,4)에 'X' 쓰기 → 원래 배열 "abXdefgh" · duplicate의 position 5, 원본 position 0 · 읽기 전용 put → ReadOnlyBufferException · slice.hasArray true, arrayOffset 2
```

`wrap(배열)`은 배열을 감싸고, `slice`는 일부 구간을, `duplicate`는 전체를, `asReadOnlyBuffer`는 읽기 전용 시야를 만들어요. 모두 **내용을 공유하고 표시만 따로** 가져요. 그래서 큰 버퍼를 여러 곳에 나눠 줄 때 복사가 없지만, 한쪽에서 바꾸면 다른 쪽에서도 바뀌어요. `asIntBuffer()`처럼 다른 기본형 시야도 만들 수 있어요.

**핵심 정리** — `ByteBuffer` 기본은 빅 엔디언, `order(LITTLE_ENDIAN)`으로 바꾼다(틀리면 예외 없이 틀린 숫자). `slice`·`duplicate`·`asReadOnlyBuffer`는 내용을 공유하고 표시만 따로 갖는다.

## 6. 힙 버퍼 vs 다이렉트 버퍼

`ByteBuffer.allocate(n)`은 자바 **힙**의 `byte[]`를 감싼 버퍼이고, `allocateDirect(n)`은 힙 **밖**(네이티브 메모리)에 자리를 잡는 버퍼예요. 12-01에서 본 이유(GC가 힙 배열을 옮길 수 있음) 때문에 커널은 힙 배열에 직접 쓸 수 없어요. 다이렉트 버퍼는 GC가 옮기지 않으니 **커널이 바로 읽고 써요.** 복사 하나가 사라지는 거예요(실습 ⑤).

```text
⑤ 따뜻한 256 MiB를 64 KiB 버퍼로: FileChannel+힙 40~41 ms · FileChannel+다이렉트 32~33 ms · InputStream+byte[] 39~40 ms
   1 MiB 버퍼 2000개 만들기: allocate 286~328 ms · allocateDirect 993~1010 ms
```

다이렉트 버퍼로 읽기가 20%쯤 빨랐어요. 대신 **만드는 비용**이 3배였어요. 네이티브 메모리를 잡고, 0으로 채우고, 나중에 풀 장치(`Cleaner`)를 등록하고, 한도를 확인하느라요. 그래서 다이렉트 버퍼는 **한 번 만들어 오래 재사용**하는 게 원칙이에요(Netty 같은 네트워크 라이브러리는 아예 풀을 둬요).

다이렉트 메모리는 힙 밖이라 **한도가 따로** 있어요(실습 ⑦).

```text
⑦ -XX:MaxDirectMemorySize=64m에서 1 MiB 다이렉트 버퍼를 계속 만들면 64개 만든 뒤 실패 → OutOfMemoryError: Cannot reserve 1048576 bytes of direct buffer memory (allocated: 67108864, limit: 67108864) · 힙 사용량은 1 MiB
```

힙은 1 MiB밖에 안 썼는데 `OutOfMemoryError`예요. 기본 한도는 최대 힙 크기(`-Xmx`)와 같아서, 컨테이너 메모리를 계산할 때 "힙 + 다이렉트 + 메타스페이스 + 스레드 스택…"을 모두 더해야 해요(16장).

그럼 **힙 버퍼로 채널에 쓰면** 어떻게 될까요? JDK가 안에서 **임시 다이렉트 버퍼**를 만들어 힙 → 다이렉트로 복사한 뒤 보내요. 결국 복사가 하나 생기는 건 같아요. 문제는 이 임시 버퍼를 **스레드마다 캐시해 둔다**는 거예요.

> [!example]- 🔮 예측해 보기: 32 MiB 힙 버퍼를 스레드 4개가 `FileChannel.write`로 **한 번씩** 썼어요. 스레드가 살아 있는 동안 프로세스 메모리(RSS)는 얼마나 늘어날까? (클릭해서 정답 확인)
> **정답**: 약 129 MiB 늘었어요. `-Djdk.nio.maxCachedBufferSize=1048576`을 주면 0이었어요(실습 ⑥).
> ```text
> ⑥ 기본 설정 → 32 MiB 힙 버퍼를 스레드 4개가 채널에 한 번씩 쓰기 전후 프로세스 메모리(RSS) 174~176 MiB → 304~305 MiB (+129~130)
>    -Djdk.nio.maxCachedBufferSize=1048576 → … 176 MiB → 176~177 MiB (+0~1)
> ```
> **해설**: 힙 버퍼를 넘기면 JDK는 같은 크기(32 MiB)의 임시 다이렉트 버퍼를 만들어 복사한 뒤, **그 스레드의 캐시에 넣어 둬요.** 스레드 4개 × 32 MiB = 128 MiB가 스레드가 죽을 때까지 남아요. 이 메모리는 `unsafe.allocateMemory`로 잡아서 `-XX:MaxDirectMemorySize` 한도에도, 다이렉트 버퍼 통계(`BufferPoolMXBean`)에도 잡히지 않아요. 스레드가 수백 개인 서버에서 큰 힙 버퍼를 쓰면 프로세스 메모리가 조용히 불어나요(🔥). `jdk.nio.maxCachedBufferSize`로 캐시할 최대 크기를 정하거나, 처음부터 적당한 크기의 다이렉트 버퍼를 재사용하세요.

| | 힙 버퍼(`allocate`) | 다이렉트 버퍼(`allocateDirect`) |
|---|---|---|
| 사는 곳 | 자바 힙(GC가 옮김) | 힙 밖(GC가 안 옮김) |
| 채널 I/O | 임시 다이렉트 버퍼로 복사 후(캐시됨) | 커널이 직접 — 복사 하나 적음 |
| 만드는 비용 | 쌈 | 비쌈(실습에서 3배) — 재사용 |
| 메모리 한도 | `-Xmx` | `-XX:MaxDirectMemorySize`(기본 = 최대 힙) |
| 풀리는 때 | GC | 버퍼 객체가 GC될 때 `Cleaner`가 |
| 쓸 곳 | 짧게 쓰고 버림, 자바 코드에서 많이 만짐 | 오래 쓰는 I/O 버퍼(소켓·파일) |

**핵심 정리** — 다이렉트 버퍼는 커널이 직접 읽고 써서 복사가 하나 적다(읽기 20% 빠름) 대신 만들기가 3배 비싸 재사용해야 하고, 힙과 별도의 한도가 있다. 힙 버퍼로 채널 I/O를 하면 스레드마다 같은 크기의 임시 다이렉트 버퍼가 캐시돼 메모리가 숨어 늘어난다(+129 MiB) → `jdk.nio.maxCachedBufferSize`.

## 7. `FileChannel`만의 기능 — 그리고 인터럽트 함정

**위치 지정 읽기**(`read(buf, position)`, 리눅스 `pread`)는 채널의 현재 위치를 바꾸지 않아서, 한 채널을 여러 스레드가 **동시에** 다른 위치에서 읽을 수 있어요(실습 ⑧).

```text
⑧ 한 FileChannel을 스레드 4개가 64 MiB씩 read(buf, 위치)로 나눠 읽음 → 합 34225520640 · 그 뒤 채널 position 100 (그대로 100)
```

스트림이나 `position()` + `read()`로는 스레드끼리 위치를 두고 경쟁하지만, `pread`는 각자 위치를 들고 다녀서 잠금이 필요 없어요. 데이터베이스가 파일의 여러 페이지를 동시에 읽는 방식이에요. 이 밖에 `force(true)`(디스크까지, 12-01), `lock()`·`tryLock()`(프로세스 사이의 파일 잠금), `read(ByteBuffer[])`(여러 버퍼로 한 번에, `readv`), `transferTo`·`map`(12-09)이 있어요.

> [!warning] ⚠️ 함정: 채널 I/O 중에 인터럽트하면 채널이 닫혀요
> `FileChannel`·`SocketChannel`은 **인터럽트 가능한 채널**이에요. I/O 중인 스레드에 `interrupt()`가 오면, 그 스레드는 `ClosedByInterruptException`을 받고 **채널 자체가 닫혀요**(실습 ⑨).
> ```text
> ⑨ 읽던 스레드를 interrupt() → 그 스레드 ClosedByInterruptException · 같은 채널을 쓰는 다른 코드 → ClosedChannelException · ch.isOpen() false
> ```
> 여러 스레드가 공유하는 채널(예: 캐시 파일 하나)을 쓰는 작업을 `Future.cancel(true)`나 스레드 풀 종료(`shutdownNow`)로 취소하면, 그 채널을 쓰던 **다른 모든 코드**가 `ClosedChannelException`을 받아요. 공유 채널을 쓰는 작업은 인터럽트로 취소하지 말거나, 작업마다 채널을 따로 여세요(13-04).

**핵심 정리** — `read(buf, 위치)`(pread)는 채널 위치를 안 바꿔 여러 스레드가 동시에 읽을 수 있다. `force`·`lock`·scatter/gather·`transferTo`·`map`도 채널의 몫. 채널 I/O 중 인터럽트는 채널을 닫아 공유하던 모두가 실패한다.

## 8. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 채널 = 양방향·위치 지정·버퍼 단위 통로(소켓은 논블로킹 가능). 단순 순차 I/O는 스트림이 더 간단
> 2. 버퍼 = `0 ≤ position ≤ limit ≤ capacity`, 읽고 쓰는 범위는 `[position, limit)`
> 3. 채운 뒤 `flip`, 다 비운 뒤 `clear`, 덜 비웠으면 `compact` — 정석 `read → flip → write → compact`
> 4. `flip`을 잊으면 빈칸을 보내고, `clear`를 잊으면 `read`가 0만 돌려주며 끝나지 않음
> 5. 기본 빅 엔디언(`order`로 변경) · `slice`·`duplicate`는 내용 공유
> 6. 다이렉트 버퍼: 복사 하나 적음(읽기 20%↑), 만들기 3배 비쌈 → 재사용, 한도 `MaxDirectMemorySize`
> 7. 힙 버퍼로 채널 I/O → 스레드마다 임시 다이렉트 버퍼 캐시(+129 MiB) → `jdk.nio.maxCachedBufferSize`
> 8. `read(buf, 위치)`는 동시 읽기 OK · 채널 I/O 중 인터럽트는 채널을 닫음

## 9. ✅ 스스로 설명해 보기

- [ ] 스트림과 채널의 차이를 세 가지 이상 말할 수 있다
- [ ] `position`·`limit`·`capacity`가 `put`·`flip`·`get`·`compact`·`clear`에서 어떻게 바뀌는지 그릴 수 있다
- [ ] `flip`과 `clear`를 잊었을 때 각각 생기는 증상을 설명할 수 있다
- [ ] `read → flip → write → compact` 반복문이 왜 정석인지 말할 수 있다
- [ ] 다이렉트 버퍼가 빠른 이유와 비용, 한도를 설명할 수 있다
- [ ] 힙 버퍼로 채널 I/O를 할 때 숨은 메모리가 생기는 이유를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 출력은? (클릭해서 정답 확인)
> ```java
> ByteBuffer b = ByteBuffer.allocate(10);
> b.put("hello".getBytes());
> b.flip();
> b.get(); b.get();
> b.compact();
> System.out.println(b.position() + " " + b.limit() + " " + b.remaining());
> ```
> **정답**: `3 10 7`
> **해설**: `put` 후 `position=5`, `flip` 후 `position=0, limit=5`, `get` 두 번 후 `position=2`. `compact`는 남은 3바이트(`llo`)를 앞으로 옮기고 `position=3`(남은 수), `limit=10`(용량)으로 해요. 이어서 쓸 수 있는 칸은 7이에요.

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> ByteBuffer s = ByteBuffer.allocate(4);
> s.putShort((short) 0x0102);
> s.flip();
> s.order(ByteOrder.LITTLE_ENDIAN);
> System.out.println(s.getShort() + " " + s.remaining());
> ```
> **정답**: `513 0`
> **해설**: 빅 엔디언으로 `01 02`가 쓰였는데, 리틀 엔디언으로 읽으면 `0x0201` = 513이에요. `flip`으로 `limit`이 2가 됐고 `getShort`가 2바이트를 읽어 남은 건 0이에요. 순서를 잘못 알면 예외 없이 틀린 숫자가 나와요.

> [!success] ➡️ 다음 노트
> [[12-09_메모리_맵_파일과_제로_카피|12-09 메모리 맵 파일과 제로 카피]] — 파일을 메모리 주소에 겹쳐 놓아 `read` 없이 읽는 `MappedByteBuffer`, 그리고 데이터를 사용자 공간으로 올리지 않고 커널 안에서 옮기는 `transferTo`(sendfile)를 그림과 실측으로 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(다이렉트 버퍼가 만들어지고 풀리는 과정, 한도에 닿으면 부르는 `System.gc()`, 임시 버퍼 캐시, 버퍼가 스레드 안전하지 않은 이유, FFM의 `MemorySegment`) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/12-08/` (`BufDemo.java`, 퀴즈 확인 `quiz/Quiz.java`). ⑥⑦은 자식 JVM을 띄우고, ⑥은 `/proc/self/status`로 메모리를 재서 리눅스에서만 숫자가 나와요.

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/12-08
> javac -d out BufDemo.java && java -cp out BufDemo          # ①~⑨ (256 MiB 파일을 만들어요)
> java -cp out BufDemo 1 2                                    # 표시 추적과 flip·clear 실수만
> java -XX:NativeMemoryTracking=summary -cp out BufDemo 5 & sleep 3; jcmd $! VM.native_memory summary | grep -A3 Other
> javac -d quiz/qout quiz/Quiz.java && java -cp quiz/qout Quiz
> ```
> **변형 과제**
> 1. ⑥의 32 MiB를 64 KiB로 줄여 보세요. RSS 증가가 어떻게 되나요? 왜 작은 버퍼에서는 문제가 안 될까요?
> 2. ⑦을 `-XX:+DisableExplicitGC`와 함께, 버퍼를 **붙잡지 않고** 계속 만들고 버리게 바꿔 돌려 보세요. 붙잡지 않는데도 OOM이 날 수 있나요? (🔬 "한도에 닿으면")
> 3. ⑧을 `ch.position(위치); ch.read(buf)`로 바꿔 스레드 4개로 돌리고 합을 비교해 보세요. 왜 틀린 합이 나올 수 있나요?

### 🔬 내부 동작

#### 다이렉트 버퍼가 만들어지고 풀리는 과정

`ByteBuffer.allocateDirect(n)`은 `DirectByteBuffer` 생성자에서 ① `Bits.reserveMemory`로 다이렉트 메모리 한도 안에서 n바이트를 **예약**하고, ② `Unsafe.allocateMemory`로 네이티브 메모리를 잡고, ③ `setMemory`로 **0으로 채우고**, ④ 버퍼 객체가 GC될 때 메모리를 돌려줄 `Cleaner`(16-12)를 등록해요. 실습 ⑤에서 3배 비쌌던 건 이 네 단계와 0 채우기 때문이에요. 풀리는 시점은 **버퍼 객체가 GC될 때**라서, 힙에 여유가 많아 GC가 드물면 네이티브 메모리가 오래 남아 있을 수 있어요.

#### 한도에 닿으면 `System.gc()`를 불러요

`Bits.reserveMemory`는 한도에 닿으면 먼저 대기 중인 `Cleaner`들을 돌려 보고, 그래도 모자라면 **`System.gc()`를 부른 뒤** 짧게 기다리며 여러 번 다시 시도해요. 버려진 다이렉트 버퍼의 메모리는 GC가 버퍼 객체를 치워야 돌아오니까요. 그런데 `-XX:+DisableExplicitGC`로 `System.gc()`를 꺼 두면 이 회수가 일어나지 않아, **버퍼를 붙잡지 않는데도** `Cannot reserve … direct buffer memory`가 날 수 있어요. 다이렉트 버퍼를 많이 쓰는 서버(Netty 등)에서는 `DisableExplicitGC`를 켜지 않거나, G1에서는 `-XX:+ExplicitGCInvokesConcurrent`를 쓰는 게 안전해요.

#### 임시 다이렉트 버퍼 캐시

`sun.nio.ch.IOUtil.write`는 힙 버퍼가 오면 `Util.getTemporaryDirectBuffer(남은 크기)`로 임시 버퍼를 받아 복사한 뒤 보내요. 다 쓴 임시 버퍼는 **스레드 지역 캐시**(`ThreadLocal`의 `BufferCache`)에 돌려놓는데, 크기가 `jdk.nio.maxCachedBufferSize`(기본은 제한 없음)보다 크면 캐시하지 않고 바로 풀어요. 이 임시 버퍼는 `Unsafe.allocateMemory`로 직접 잡아서 `MaxDirectMemorySize` 한도와 `BufferPoolMXBean`에 잡히지 않아요. 그래서 실습 ⑥처럼 RSS로만 보여요. 진단할 땐 `-XX:NativeMemoryTracking=summary` + `jcmd <pid> VM.native_memory summary`의 `Other` 항목을 보세요(18-02).

#### 버퍼는 스레드 안전하지 않아요

`Buffer`의 표시들은 그냥 필드라서, 두 스레드가 같은 버퍼에 `get`·`put`하면 표시가 엉켜요(Javadoc: "Buffers are not safe for use by multiple concurrent threads"). 실습 ⑧에서 스레드마다 **자기 버퍼**를 만든 이유예요. 공유가 필요하면 `duplicate()`로 표시만 따로 가진 시야를 나눠 주세요(내용은 공유하니 읽기만 할 때).

#### 요즘의 선택지 — `MemorySegment`(FFM)

자바 22에서 정식이 된 FFM API(JEP 454)의 `MemorySegment`·`Arena`는 네이티브 메모리를 다루는 새 방법이에요. `Arena.ofConfined()`로 잡은 메모리는 `close()`하는 **그 순간** 풀려서 GC를 기다리지 않고, 2 GiB 넘는 크기도 다뤄요(`ByteBuffer`는 `int` 인덱스라 2 GiB까지). 채널 API는 여전히 `ByteBuffer`를 받으니 `segment.asByteBuffer()`로 시야를 만들어 넘겨요. 12-09의 메모리 맵도 `FileChannel.map(mode, offset, size, arena)`로 `MemorySegment`를 받을 수 있어요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.4 | **NIO** — `Buffer`·`ByteBuffer`(힙·다이렉트)·`Channel`·`FileChannel`·`SocketChannel`·`Selector`·`Charset` | JSR 51 |
| 7 | NIO.2 — `FileChannel.open(Path)`, `SeekableByteChannel`, 비동기 채널(12-11) | JSR 203 |
| 9 | `flip()`·`clear()` 등이 `ByteBuffer`를 돌려줌(연쇄 호출) · `jdk.nio.maxCachedBufferSize`(8u102에도) | JDK-4774077 · JDK-8147468 |
| 13 | `ByteBuffer.slice(index, length)`, 절대 위치 덩어리 `get`·`put` | |
| 16 | `ByteBuffer.put(index, src, offset, length)` | |
| 22 | FFM API 정식 — `MemorySegment`·`Arena`, `FileChannel.map(…, Arena)` | JEP 454 |

### 🔁 다른 언어로 치면

- **C**: `read(fd, buf, n)`·`pread`·`readv`가 채널의 `read`·위치 지정 읽기·scatter에 해당해요. 버퍼는 그냥 포인터와 길이라서 `position`·`limit`은 프로그래머가 변수로 들고 다녀요.
- **Go**: `[]byte` 슬라이스의 `len`·`cap`이 `limit`·`capacity`처럼 동작하고, `bytes.Buffer`가 읽기·쓰기 위치를 따로 관리해 `flip` 같은 실수가 없어요. `os.File.ReadAt`이 `pread`예요.
- **Rust**: `Read`·`Write`가 `&mut [u8]` 슬라이스를 받고 읽은 수를 돌려줘요. `bytes` 크레이트의 `BytesMut`가 Netty의 `ByteBuf`처럼 읽기·쓰기 인덱스를 따로 둬요.
- **Netty(자바)**: `ByteBuf`는 `readerIndex`·`writerIndex`를 **따로** 두어 `flip`이 필요 없어요. NIO `ByteBuffer`의 `flip` 실수가 얼마나 흔했는지 보여 주는 설계예요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`clear()`하면 버퍼가 비워진다"
> **사실**: 표시만 처음으로 되돌리고 내용은 그대로예요(실습 ①). 보안상 지워야 하는 데이터(비밀번호 등)라면 직접 0으로 채우세요.

> [!bug] 🙅 흔한 오해: "다이렉트 버퍼가 늘 더 빠르다"
> **사실**: I/O는 20%쯤 빨랐지만 만들기는 3배 비쌌고(실습 ⑤), 자바 코드에서 원소를 하나씩 만질 때는 힙 버퍼(배열)가 더 빠른 경우가 많아요. 오래 재사용하는 I/O 버퍼에만 쓰세요.

> [!bug] 🙅 흔한 오해: "다이렉트 메모리는 `MaxDirectMemorySize`로 다 관리된다"
> **사실**: 힙 버퍼로 채널 I/O를 할 때 생기는 임시 다이렉트 버퍼는 한도에도, 통계에도 잡히지 않았어요(실습 ⑥). 메모리 맵(12-09)도 이 한도와 무관해요.

### 🏭 20년차 실무 노트

- **NIO 버퍼를 직접 다룰 일이면 라이브러리를 먼저 보세요.** 네트워크는 Netty, 파일 복사는 `Files.copy`·`transferTo`, 바이너리 파싱은 `ByteBuffer` + 명확한 `flip` 규칙. 직접 쓴다면 "채운 뒤 `flip`, 비운 뒤 `compact`"를 코드 리뷰 체크리스트에 넣으세요.
- **컨테이너 메모리 = 힙만이 아니에요.** `-Xmx`를 컨테이너 한도의 50~75%로 잡는 이유가 다이렉트 버퍼·임시 버퍼 캐시·메타스페이스·스레드 스택 같은 힙 밖 메모리예요(16장). `-XX:MaxDirectMemorySize`를 명시하고, NMT로 실제 사용량을 확인하세요.
- **큰 힙 버퍼를 채널에 넘기지 마세요.** 32 MiB 힙 버퍼 하나가 스레드마다 32 MiB 네이티브 메모리를 남겨요(실습 ⑥). 큰 데이터는 64 KiB~1 MiB 다이렉트 버퍼로 나눠 쓰고, 서버에는 `-Djdk.nio.maxCachedBufferSize=262144` 같은 상한을 거세요.
- **공유 채널을 쓰는 작업은 인터럽트로 취소하지 마세요.** 스레드 풀 `shutdownNow`가 공유 `FileChannel`을 닫아 서비스 전체가 `ClosedChannelException`을 내는 사고가 흔해요(실습 ⑨).

> [!danger] 🔥 실무 사고 — "힙은 멀쩡한데 컨테이너가 계속 OOMKilled돼요"
> **증상**: 파일 업로드를 받아 저장소로 넘기는 서비스가 하루에 몇 번씩 쿠버네티스에서 `OOMKilled`로 재시작됐어요. 힙 모니터링(GC 로그, 힙 사용량)은 늘 절반 이하였고, 힙 덤프에도 이상한 게 없었어요.
> **원인**: 업로드 본문을 `ByteBuffer.allocate(fileSize)`로 **통째로 힙 버퍼에** 받아 `FileChannel.write`로 썼어요. 요청 스레드 200개가 각자 다른 크기의 큰 파일(수십 MiB)을 처리하면서, JDK가 스레드마다 그 크기의 임시 다이렉트 버퍼를 만들어 **캐시해 두었어요**(실습 ⑥). 이 메모리는 힙에도, 다이렉트 버퍼 통계에도 안 잡혀 아무도 몰랐어요. NMT를 켜고서야 `Other` 항목이 수 GiB인 걸 찾았어요.
> **해결**: 업로드를 1 MiB 다이렉트 버퍼로 나눠 흘려 쓰게(`transferFrom`·`transferTo`) 바꿨고, JVM 옵션에 `-Djdk.nio.maxCachedBufferSize=262144`를 넣었어요. 컨테이너 메모리 경보를 힙이 아니라 RSS 기준으로도 걸었어요.
> **교훈**: "힙이 멀쩡한데 프로세스가 크다"면 힙 밖을 의심하세요. NIO의 임시 버퍼 캐시는 그 대표적인 숨은 범인이에요.

### 🎤 면접 포인트

> [!question]- Q. `ByteBuffer`의 `flip()`은 무엇을 하고, 힙 버퍼와 다이렉트 버퍼는 어떻게 다른가요?
> **답변 뼈대**: `ByteBuffer`는 `position`, `limit`, `capacity` 세 값으로 상태를 관리하고 항상 `[position, limit)` 범위를 읽고 씁니다. `put`으로 채우면 `position`이 앞으로 가는데, `flip()`은 `limit`을 현재 `position`으로, `position`을 0으로 바꿔 방금 채운 범위를 읽을 수 있게 합니다. 다 읽은 뒤 다시 채우려면 `clear()`, 덜 읽은 게 있으면 `compact()`를 씁니다. 힙 버퍼는 자바 힙의 배열이라 GC가 옮길 수 있어 채널 I/O 때 JDK가 임시 다이렉트 버퍼로 한 번 더 복사합니다. 다이렉트 버퍼는 힙 밖 네이티브 메모리라 커널이 직접 읽고 써서 복사가 줄지만, 만드는 비용이 크고 `MaxDirectMemorySize`라는 별도 한도가 있으며 버퍼 객체가 GC될 때 풀리므로, 오래 재사용하는 I/O 버퍼에 씁니다.
> **꼬리 질문** → "힙은 여유로운데 프로세스 메모리가 계속 크다면?" → 다이렉트 버퍼, 메모리 맵, 스레드 스택, 메타스페이스 같은 힙 밖 메모리를 봅니다. 특히 큰 힙 버퍼로 채널 I/O를 하면 스레드마다 같은 크기의 임시 다이렉트 버퍼가 캐시되는데, 이건 `MaxDirectMemorySize`에도 안 잡혀서 NMT로 확인하고 `jdk.nio.maxCachedBufferSize`로 제한합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, 리눅스): `BufDemo.java`(①\~⑨, ⑤⑥⑦은 두 번 실행), 🔮(⑥ +129\~130 MiB / +0\~1 MiB), 퀴즈 1(`3 10 7`)·퀴즈 2(`513 0`)
- JDK 25 소스: `sun/nio/ch/IOUtil.java`(힙 버퍼 → `Util.getTemporaryDirectBuffer` → 복사 후 쓰기), `sun/nio/ch/Util.java`(`unsafe.allocateMemory`, 스레드별 `BufferCache`, `jdk.nio.maxCachedBufferSize`), `java/nio/DirectByteBuffer.java`(`Bits.reserveMemory` → `UNSAFE.allocateMemory` → `setMemory(…, 0)` → `Cleaner.create`), `java/nio/Bits.java`(한도 초과 시 `System.gc()` 후 최대 9번 재시도, `MAX_SLEEPS = 9`), `java/nio/channels/spi/AbstractInterruptibleChannel.java`(인터럽트 시 닫기)
- JDK 25 API 문서: `java.nio.Buffer`(불변식, "not safe for use by multiple concurrent threads"), `ByteBuffer`(기본 `BIG_ENDIAN`, `slice`·`duplicate`), `FileChannel.read(ByteBuffer, long)`, `InterruptibleChannel`
- JSR 51 · JDK-8147468(`jdk.nio.maxCachedBufferSize`) · JEP 454(FFM API) · 리눅스 매뉴얼 `pread(2)`·`readv(2)`
