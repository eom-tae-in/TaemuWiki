---
id: "16-14"
title: OutOfMemoryError 종류별 진단
part: "[[16-00_메모리와_GC_지도]]"
level: 3
since: "1.0"
checked_jdk: 25
status: review
prereq: ["[[06-14_Error_들여다보기]]", "[[16-13_자바_메모리_누수_패턴]]", "[[15-13_Metaspace와_PermGen의_역사]]"]
aliases: [OutOfMemoryError 진단, OOM 진단, OOM 원인, Java heap space, GC overhead limit exceeded, Requested array size exceeds VM limit, Metaspace OOM, Compressed class space, direct buffer memory, Cannot reserve direct buffer memory, unable to create native thread, Unable to allocate, OOMKilled, exit 137, HeapDumpOnOutOfMemoryError, ExitOnOutOfMemoryError, OnOutOfMemoryError, UseGCOverheadLimit, DisableExplicitGC]
tags: [java/gc, level/3, interview]
---

# 16-14. OutOfMemoryError 종류별 진단 — 메시지가 가리키는 곳부터

> [!abstract] 🧭 이 노트의 자리
> **앞에서**(06-14) OOM 메시지마다 바닥난 영역이 다르다는 걸 봤고, 16-13에서는 누수가 어떻게 OOM까지 가는지 봤어요.
> **이 노트**에서는 운영에서 OOM을 만났을 때 **무엇을 먼저 보는지**를 메시지별로 실측해요. 똑같은 `Java heap space`라도 직전 GC 로그가 `59M->59M(64M)`이면 누수, `11M->11M(64M)`이면 요청 하나가 너무 큰 거예요. OOM은 범인이 아니라 **그 순간 할당한 스레드**가 맞아서, 5번 중 범인이 맞은 건 1번뿐이었어요. 같은 상황에서 Parallel만 `GC overhead limit exceeded`를 냈고, 다이렉트 버퍼는 `DisableExplicitGC` 하나로 OOM이 났다 안 났다 했어요. 그리고 `HeapDumpOnOutOfMemoryError`는 **힙 밖 OOM에서는 덤프를 남기지 않았어요.**
> **다음**은 OOM 직전의 단서가 담긴 GC 로그를 읽는 법이에요: [[16-15_GC_로그_읽기|16-15 GC 로그 읽기]]
>
> **본편** 약 35분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3 · ⭐ 핵심 노트

## 1. 한 문장으로, 그리고 비유

> **`OutOfMemoryError`의 메시지는 "어느 메모리가 바닥났는지"를 알려 줘요. 힙(`Java heap space`, `GC overhead limit exceeded`), 클래스 메타데이터(`Metaspace`, `Compressed class space`), 다이렉트 버퍼(`direct buffer memory`), 스레드(`unable to create native thread`), 네이티브 할당(`Unable to allocate`)마다 원인과 증거를 모으는 법이 달라요.**

> [!tip] 🏭 자바 공장 비유 — "창고가 꽉 찼어요" 방송을 듣고
> 공장 방송이 "창고가 꽉 찼어요!"라고 외치면, 먼저 **어느 창고**인지 들어야 해요. 일반 창고(힙)인지, 설계도 보관실(Metaspace)인지, 공장 밖 임대 창고(다이렉트 메모리)인지, 직원 사물함(스레드 스택)인지요. 그리고 방송을 듣는 순간 **물건을 넣으려던 직원**이 "자리 없음" 통보를 받는데, 그 직원이 창고를 채운 사람은 아니에요. 창고를 채운 사람을 찾으려면 창고 사진(힙 덤프)과 정리 기록(GC 로그)이 필요해요.
>
> **비유가 깨지는 지점**: 공장 밖 창고(컨테이너 메모리 한도)가 넘치면 방송조차 없이 **공장이 통째로 문을 닫아요**. 리눅스 커널이 프로세스를 죽이는 거라 자바 예외도, 힙 덤프도, 로그도 없어요(7절).

## 2. 메시지별 진단표

먼저 한 장으로 보고, 각 행을 아래에서 실측으로 확인해요. 마지막 칸은 `-XX:+HeapDumpOnOutOfMemoryError`로 힙 덤프가 남았는지, `-XX:+ExitOnOutOfMemoryError`로 JVM이 종료됐는지예요(실습 ⑧).

| 메시지 | 바닥난 곳 | 첫 번째로 볼 것 | 덤프 · 종료 옵션 |
|---|---|---|---|
| `Java heap space` | 힙 | 직전 전체 GC의 `전→후(전체)` — 후가 크면 누수·과소 힙, 작으면 큰 할당 하나 | 반응 |
| `GC overhead limit exceeded` | 힙(사실상 꽉 참) | 위와 같음. GC가 시간 98%를 쓰고 2% 미만을 회수 | 반응 |
| `Requested array size exceeds VM limit` | 배열 길이 한계 | 길이 계산 버그(음수·오버플로·`Integer.MAX_VALUE`) | 반응 |
| `Metaspace` | 클래스 메타데이터 | 로드된 클래스 수 추이, 클래스 로더 누수 | 반응 |
| `Compressed class space` | 클래스 공간(클래스 구조체) | 위와 같음 + `CompressedClassSpaceSize` | 덤프 남음 |
| `Cannot reserve … direct buffer memory` | 다이렉트 버퍼 한도 | `MaxDirectMemorySize`, `DisableExplicitGC`, 버퍼 풀 | **둘 다 무반응** |
| `unable to create native thread` | OS 스레드·가상 메모리 | 스레드 수, `ulimit -u`, 컨테이너 pids 한도, 스택 크기 | **둘 다 무반응** |
| `Unable to allocate N bytes` | 네이티브 메모리(FFM·`Unsafe`) | 네이티브 할당 코드, 프로세스 메모리 한도 | **둘 다 무반응** |
| (예외 없음, 종료 코드 137) | 컨테이너·OS 메모리 | 커널 로그, `OOMKilled` 상태, RSS(16-18) | 해당 없음 |

**핵심 정리** — OOM은 메시지로 바닥난 곳을 먼저 가려요. 힙·클래스 계열은 JVM이 던져 덤프·종료 옵션이 동작하지만, 다이렉트 버퍼·스레드·네이티브 할당 OOM에는 둘 다 반응하지 않았어요(실측).

## 3. `Java heap space` — 누수인가, 한 방인가

같은 메시지라도 원인은 크게 둘이에요. 실습 ①은 `-Xmx64m`에서 두 경우를 만들고, `-XX:+ExitOnOutOfMemoryError`로 OOM 순간 JVM을 끝내 **로그의 마지막 줄들이 정확히 OOM 직전**이 되게 했어요(`-Xlog:gc,gc+ergo`).

```text
①-1 누수 (64 KiB씩 static 리스트에 쌓음)
  GC(13) Pause Young (Normal) (G1 Evacuation Pause) (Evacuation Failure: Allocation) 60M->60M(64M) 0.424ms
  [gc,ergo] Attempting full compaction
  GC(14) Pause Full (G1 Compaction Pause) 60M->59M(64M) 1.660ms
  [gc,ergo] Attempting maximal full compaction clearing soft references
  GC(15) Pause Full (G1 Compaction Pause) 59M->59M(64M) 2.592ms
  Terminating due to java.lang.OutOfMemoryError: Java heap space

①-2 한 방 (평소 살아 있는 양 10 MiB, 요청 하나가 80 MiB 배열)
  [gc,ergo] Attempting full compaction
  GC(3) Pause Full (G1 Compaction Pause) 11M->11M(64M) 2.467ms
  [gc,ergo] Attempting maximal full compaction clearing soft references
  GC(4) Pause Full (G1 Compaction Pause) 11M->11M(64M) 3.709ms
  Terminating due to java.lang.OutOfMemoryError: Java heap space
```

두 로그 모두 "전체 GC → 소프트 참조까지 비우는 최대 전체 GC → OOM" 순서예요(16-11). 차이는 **전체 GC 뒤 남은 양**이에요.

- **누수·과소 힙**: `59M->59M(64M)` — 힙 64 MiB 중 59 MiB가 GC 뒤에도 살아 있어요. 살아 있는 데이터가 힙을 채웠어요. 16-13의 바닥 상승이 끝까지 간 모습이에요. 이때는 힙 덤프에서 **가장 큰 것과 그것을 붙잡는 루트**를 찾아요(16-16). 누수가 아니라 정상 데이터가 정말 그만큼 필요하다면 힙이 작은 거예요.
- **한 방**: `11M->11M(64M)` — GC 뒤 11 MiB뿐인데도 OOM이에요. 남은 53 MiB로는 80 MiB 배열 하나를 못 담으니까요. 이때 힙 덤프는 별 쓸모가 없어요(큰 배열은 할당되지도 못했으니 덤프에 없어요). **OOM 스택 트레이스가 범인**인 드문 경우예요. 대용량 파일을 통째로 읽기, 페이지 없이 전체 조회, 거대한 JSON 직렬화가 단골이에요.

G1에서는 하나 더 있어요. 힙 영역 절반 이상인 객체는 **연속된 빈 영역**이 필요해서(16-08), 전체 빈 공간은 충분해도 조각나 있으면 거대 객체 할당이 실패할 수 있어요. 로그에 `G1 Humongous Allocation`이 OOM 직전에 반복되면 이 경우를 의심해요.

**핵심 정리** — `Java heap space`면 직전 전체 GC의 "후" 값을 봐요. 힙 크기에 가까우면 누수·과소 힙(실측 `59M->59M(64M)`) → 힙 덤프, 작으면 큰 할당 하나(실측 `11M->11M(64M)`) → OOM 스택 트레이스.

## 4. OOM은 아무나 맞아요

OOM은 메모리를 **채운** 스레드가 아니라, 꽉 찬 순간 **할당을 시도한** 스레드에서 던져져요. 실습 ②는 1 KiB씩 쌓는 범인 스레드 하나와, 쓰고 버리기만 하는 무고한 스레드 둘(큰 배열을 쓰는 `worker`, 짧은 문자열을 쓰는 `logger`)을 함께 돌렸어요. 5번 실행 결과예요.

```text
OOM을 맞은 스레드: [worker(무고)] ← 2번 · [leaker(범인)] ← 1번 · [logger(무고)] ← 1번 · [worker, logger 둘 다] ← 1번
```

범인이 OOM을 맞은 건 5번 중 1번이었어요. 큰 배열을 할당하는 `worker`가 가장 자주 맞았어요. 큰 할당일수록 남은 틈에 안 들어가니까요. 그래서 이런 일이 생겨요.

- OOM 로그의 스택 트레이스가 매번 다른 곳을 가리켜요. "여기저기서 OOM이 난다"는 건 대개 **한 곳의 누수**예요.
- 맞은 스레드는 죽지만 범인은 계속 살아 있어 OOM이 연달아 나요. 실습에서도 두 스레드가 차례로 맞았어요.
- 그래서 OOM을 잡아서 버티면 안 되고(06-14), 증거(힙 덤프)를 남기고 프로세스를 재시작하는 게 원칙이에요.

**핵심 정리** — OOM은 꽉 찬 순간 할당한 스레드가 맞아요(실측 5번 중 범인 1번, 큰 할당을 하는 무고한 스레드 2번). OOM 스택 트레이스는 증거가 아니라 현장 위치일 뿐이에요.

## 5. `GC overhead limit exceeded` — 아직 안 터졌지만

실습 ③은 힙을 거의 살아 있는 데이터로 채운 채 작은 쓰레기를 계속 만들며 조금씩 더 쌓았어요(`-Xmx64m`).

```text
Parallel          OOM: GC overhead limit exceeded · 1.2초 · 그중 GC 1.0초
G1                OOM: Java heap space            · 1.2초 · 그중 GC 0.9초
Serial            OOM: Java heap space            · 3.8초 · 그중 GC 3.6초
ZGC               OOM: Java heap space            · 1.1초
Parallel, 한도 끔 OOM: Java heap space            · 3.3초 · 그중 GC 3.1초
```

Parallel GC는 "최근 GC가 시간의 98%(`GCTimeLimit`)를 쓰고도 힙의 2%(`GCHeapFreeLimit`) 미만만 되찾는" 상태가 이어지면, 정말 꽉 차기 **전에** 이 OOM을 던져요. 같은 조건에서 한도를 끄자(`-XX:-UseGCOverheadLimit`) 거의 3배 오래 GC만 하다가 결국 `Java heap space`로 끝났어요. 이 OOM의 목적은 **"GC만 하며 거의 멈춘 채로 사는"** 상태를 끊는 거예요. 응답은 없는데 프로세스는 살아 있어 헬스 체크도 애매한 상태가 가장 나쁘니까요.

G1도 JDK 25 소스에 같은 검사가 있지만(`G1CollectedHeap::update_gc_overhead_counter` — 장기 정지 시간 비율 98% 이상이고 빈 영역 2% 미만인 GC가 연속될 때), 이 실험에서는 정지 비율이 그만큼 높아지기 전에 `Java heap space`로 끝났어요(06-14). 진단은 `Java heap space`의 누수 쪽과 같아요. 메시지가 무엇이든 **"GC 뒤에도 거의 꽉 참"이** 핵심이에요.

**핵심 정리** — `GC overhead limit exceeded`는 GC가 시간 98%를 쓰고도 2% 미만을 되찾는 상태가 이어질 때 미리 던지는 OOM이에요(실측 Parallel만, 끄면 3배 오래 버티다 결국 OOM). 진단은 힙 누수·과소 힙과 같아요.

## 6. 힙 밖의 OOM들 — 클래스, 다이렉트 버퍼, 스레드, 네이티브

### Metaspace와 Compressed class space

실습 ④는 플러그인을 다시 올릴 때마다 새 클래스 로더로 같은 클래스(메서드 30개)를 정의하고, 옛 로더를 리스트에 붙잡아 두었어요(클래스 로더 누수, 15-10).

```text
MaxMetaspaceSize=32m          → OOM: Metaspace · 올린 클래스 3,229개
CompressedClassSpaceSize=16m  → OOM: Compressed class space · 올린 클래스 8,061개
```

Metaspace는 기본적으로 한도가 없어서(물리 메모리까지 자람), 운영에서는 `MaxMetaspaceSize`를 걸어 두는 경우에 이 OOM을 봐요. `Compressed class space`는 압축 클래스 포인터를 쓸 때 클래스 구조체(`Klass`)만 따로 담는 **고정 크기 예약 공간**이에요(기본 1 GiB, 최소 16 MiB — 8m을 주자 JVM이 16m으로 올렸어요). Metaspace 전체 한도는 남았어도 이 공간이 먼저 찰 수 있어요(15-13). 둘 다 진단은 같아요. `jcmd <pid> VM.classloader_stats`·`jcmd <pid> VM.metaspace`로 로더별 클래스 수를 보고, 로드된 클래스 수(`-Xlog:class+load`, JMX `ClassLoadingMXBean`)가 계속 오르는지 봐요. 재배포·플러그인 재로딩·런타임 코드 생성(프록시, 스크립트 엔진, 직렬화 라이브러리)이 단골이에요.

### 다이렉트 버퍼 — `DisableExplicitGC`의 함정

실습 ⑤는 1 MiB 다이렉트 버퍼를 만들고 **바로 버리기**를 1,000번 했어요(`-XX:MaxDirectMemorySize=16m`, 힙에는 여유가 많음).

```text
MaxDirectMemorySize=16m                     → 1,000개를 만들고 버림 → OOM 없음
MaxDirectMemorySize=16m + DisableExplicitGC → 16개째 다음에 OOM: Cannot reserve 1048576 bytes of direct buffer memory (allocated: 16777216, limit: 16777216)
```

버린 다이렉트 버퍼의 네이티브 메모리는 **버퍼 객체가 GC될 때** 돌아와요(16-12의 `jdk.internal.ref.Cleaner`). 힙에 여유가 많으면 GC가 안 일어나니, 한도에 닿은 `Bits.reserveMemory`는 `System.gc()`를 직접 불러 버린 버퍼를 치우게 해요(12-08). 그런데 `-XX:+DisableExplicitGC`가 그 `System.gc()`를 무시하게 만들면, **아무도 버퍼를 쥐고 있지 않은데** 16개 만에 OOM이에요. "`System.gc()`는 나쁘니 끄자"는 흔한 튜닝이 Netty 같은 다이렉트 버퍼 중심 서버를 죽이는 이유예요. 메시지의 `allocated`와 `limit`가 같다면 진짜로 쥐고 있는 건지, 회수가 늦은 건지부터 가려야 해요(`BufferPoolMXBean`의 `direct` 풀 사용량, NMT의 `Other`, 16-18).

### 스레드와 네이티브 할당

실습 ⑥⑦은 가상 메모리 한도(`ulimit -v` 약 2.9 GiB) 아래에서 실행했어요.

```text
스택 256 MiB짜리 스레드 → 9개째 다음에 OOM: unable to create native thread: possibly out of memory or process/resource limits reached
   (그 직전 경고) Failed to start thread "Unknown thread" - pthread_create failed (EAGAIN) for attributes: stacksize: 262144k …
FFM Arena.allocate(4 GiB) → OutOfMemoryError: Unable to allocate 4294967296 bytes
```

`unable to create native thread`는 이름과 달리 **힙과 무관**해요. OS가 스레드를 못 만들어 준 거예요(`pthread_create` 실패). 원인은 스레드 수 한도(`ulimit -u`, 컨테이너의 pids 한도), 프로세스 가상 메모리, 스택 크기(`-Xss`)예요. 힙을 늘리면 오히려 다른 메모리가 줄어 악화될 수도 있어요. 대개 스레드 누수(풀 대신 스레드를 계속 새로 만듦, 풀 크기 무제한)이니 `jcmd <pid> Thread.print`나 `/proc/<pid>/status`의 `Threads:`로 스레드 수를 먼저 봐요. 많은 동시 작업이 필요하다면 가상 스레드가 답일 수 있어요(14-15).

FFM API(`Arena`)나 `Unsafe`로 네이티브 메모리를 직접 잡을 때 OS가 거절하면 `Unable to allocate N bytes`예요. 이 둘은 JVM의 GC가 관리하지 않는 메모리라, 힙 덤프에서도 GC 로그에서도 안 보여요(16-18).

**핵심 정리** — 클래스 계열 OOM은 클래스 로더 누수·코드 생성을 의심해요(실측 Metaspace 3,229개, Compressed class space 8,061개). 다이렉트 버퍼 OOM은 `DisableExplicitGC`만으로도 나요(실측 1,000개 OK vs 16개째 OOM). 스레드·네이티브 OOM은 힙과 무관한 OS 자원 문제예요.

## 7. 예외조차 없는 죽음 — 컨테이너 OOM Kill

컨테이너(쿠버네티스, 도커)의 메모리 한도는 **프로세스 전체**에 걸려요. 힙 + Metaspace + 코드 캐시 + 스레드 스택 + 다이렉트 버퍼 + GC 자료구조 + 네이티브 라이브러리를 합친 RSS가 한도를 넘으면, 리눅스 커널이 프로세스를 `SIGKILL`로 죽여요. 자바는 아무것도 할 수 없어요.

- 자바 예외 없음, 힙 덤프 없음, `ExitOnOutOfMemoryError`·`OnOutOfMemoryError`도 안 돌아요.
- 종료 코드는 137(128 + 9), 쿠버네티스 파드 상태는 `OOMKilled`, 노드의 커널 로그(`dmesg`)에 `Memory cgroup out of memory: Killed process …`가 남아요(노드 전체의 메모리가 바닥난 경우는 앞의 `Memory cgroup` 없이 `Out of memory: Killed process …`).
- 흔한 원인은 `-Xmx`를 컨테이너 한도와 같게 잡은 것이에요. 힙 밖 메모리(16-18에서 실측)가 들어갈 자리가 없어요. 컨테이너에서는 `-XX:MaxRAMPercentage`로 한도의 일부(보통 50~75%)만 힙에 주는 게 정석이에요(17-13).

한도 256 MiB짜리 도커 컨테이너에서 직접 죽여 봤어요(실습 ⑨). 세 번 모두 `HeapDumpOnOutOfMemoryError`와 `ExitOnOutOfMemoryError`를 켰어요.

```text
힙 50%(123 MiB), 힙에 200 MiB 필요              종료 코드   3 · OOMKilled=false · 덤프 1개 · "java.lang.OutOfMemoryError: Java heap space"
힙 90%(224 MiB), 힙 180 + 다이렉트 80 MiB       종료 코드 137 · OOMKilled=true  · 덤프 0개 · (마지막 줄 "힙 180 MiB 잡음"에서 끊김)
힙 50%(123 MiB), 힙 100 + 다이렉트 80 MiB       종료 코드   0 · OOMKilled=false · 끝까지 실행

dmesg: Memory cgroup out of memory: Killed process 27993 (java) … anon-rss:260464kB, file-rss:24180kB …
```

첫 줄은 자바가 스스로 포기해서 메시지와 덤프를 남겼어요. 둘째 줄은 옵션을 똑같이 켰는데도 **아무 말 없이 끊겼어요.** 힙 180 MiB는 자기 최대치(224 MiB) 안이라 자바가 보기엔 문제가 없었고, 힙 밖까지 더한 합이 256 MiB에 닿은 순간 커널이 죽였어요. 힙 비율을 50%로 낮춘 셋째 줄은 같은 다이렉트 80 MiB를 쓰고도 살았어요.

6절의 `ulimit` 실험은 이것과 달라요. 그때는 할당 요청이 거절돼서 자바가 예외를 던질 수 있었어요.

**핵심 정리** — 컨테이너 한도를 넘으면 커널이 프로세스를 죽여, 덤프 옵션을 켜도 자바 예외도 덤프도 없어요(실측: 종료 코드 137, `OOMKilled=true`, 덤프 0개). 힙을 한도에 꽉 맞추지 말고 힙 밖 메모리 자리를 남겨요.

## 8. 증거를 남기는 설정

실습 ⑧은 OOM 관련 옵션이 실제로 무엇을 하는지 확인했어요.

```text
                          HeapDumpOnOutOfMemoryError   ExitOnOutOfMemoryError
Java heap space           덤프 남음 (62 MiB)           종료함 (종료 코드 3)
Requested array size      덤프 남음 (4 MiB)            종료함 (종료 코드 3)
Metaspace                 덤프 남음 (9 MiB)            종료함 (종료 코드 3)
Compressed class space    덤프 남음 (17 MiB)           (따로 안 잼)
GC overhead (Parallel)    덤프 남음 (64 MiB)           종료함 (종료 코드 3)
direct buffer memory      없음                         반응 안 함 — catch로 잡히고 종료 코드 0
unable to create thread   없음                         반응 안 함 — catch로 잡히고 종료 코드 0
Unable to allocate (FFM)  없음                         반응 안 함 — catch로 잡히고 종료 코드 0
-XX:OnOutOfMemoryError="echo … pid=%p"  → 힙 OOM 때 명령 실행 ("[OnOutOfMemoryError] ran for pid=…")
```

덤프·종료 옵션은 **JVM이 직접 던지는 OOM**(힙·클래스 공간 할당 실패, 배열 길이 한계)에서만 동작했어요. 다이렉트 버퍼 OOM은 자바 코드(`Bits.reserveMemory`)가 `new OutOfMemoryError(…)`로 던지고, 스레드·네이티브 OOM도 그 보고 경로를 거치지 않아, **덤프도 안 남고 `ExitOnOutOfMemoryError`도 프로세스를 끝내지 않았어요.** 어정쩡하게 살아남는 바로 그 상태예요. 이런 OOM에 대비하려면 평소 지표(스레드 수, 다이렉트 버퍼 풀, NMT)와 함께, 로그의 `OutOfMemoryError`에 경보를 거는 수밖에 없어요. 덤프 크기는 힙 사용량만큼이라(실측 64 MiB 힙에 62~64 MiB), 큰 힙이면 디스크 자리와 쓰는 시간을 계산해 두세요.

운영 JVM의 기본 조합은 이래요.

```bash
-XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=/dumps/   # 증거
-XX:+ExitOnOutOfMemoryError                                  # 어정쩡하게 살지 말고 죽기 → 재시작
-Xlog:gc*,gc+ergo:file=/logs/gc.log:time,uptime:filecount=10,filesize=50m   # 직전 GC 로그(16-15)
```

**핵심 정리** — 힙 덤프와 `ExitOnOutOfMemoryError`는 JVM이 던지는 힙·클래스 OOM에서만 동작해요(실측: 다이렉트·스레드·네이티브는 덤프 없음, 종료 안 함). 덤프 + 종료 + GC 로그 파일이 기본 세트이고, 힙 밖 OOM은 로그 경보와 지표로 잡아요.

> [!example]- 🔮 예측해 보기: 힙 16 GiB 서버에서 `OutOfMemoryError: Java heap space`가 났고 힙 덤프를 열어 보니 전체가 **2 GiB**뿐이었어요. 누수일까요? (클릭해서 정답 확인)
> **정답**: 누수일 가능성은 낮아요. 덤프는 OOM 순간 **살아 있는** 객체만 담아요. 그 순간 2 GiB만 살아 있었는데 OOM이 났다면, 할당하려던 것이 남은 14 GiB 어디에도 들어가지 않을 만큼 컸다는 뜻이에요 — 3절의 "한 방"이에요. 거대한 배열은 할당 자체가 실패했으니 덤프에 없어요. OOM 스택 트레이스에서 무엇을 할당하려 했는지(`Arrays.copyOf`, `ByteArrayOutputStream.grow`, `StringBuilder` 확장 등)를 보면 바로 나와요. G1이라면 거대 객체 하나가 영역 여러 개를 **연속으로** 필요로 해서, 빈 공간이 조각나 있으면 더 작은 크기에서도 실패해요.
> **흔한 오해**: "OOM이 났으니 힙 덤프에 범인이 있다" — 누수형만 그래요. 한 방형은 덤프보다 스택 트레이스와 직전 GC 로그(`후` 값이 작음)가 증거예요.
> **더 생각해 보기**: `ByteArrayOutputStream`에 응답을 계속 쓰다 OOM이 났다면, 버퍼가 두 배씩 커지는 순간을 생각해 보세요. 8 GiB를 쓰려면 기존 4 GiB 배열과 새 8 GiB 배열이 **동시에** 있어야 해요.

## 9. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 메시지 = 바닥난 곳: 힙 · 클래스(Metaspace/Compressed class space) · 다이렉트 · 스레드 · 네이티브 · (예외 없음 = 컨테이너 Kill)
> 2. `Java heap space`: 직전 전체 GC의 "후" ≈ 힙 크기 → 누수·과소 힙(덤프), 작음 → 한 방(스택 트레이스) — 실측 `59M->59M` vs `11M->11M`
> 3. OOM은 그 순간 할당한 스레드가 맞음(실측 범인 5번 중 1번)
> 4. `GC overhead limit exceeded`: 98% 시간 GC + 2% 미만 회수 → 미리 던짐(실측 Parallel)
> 5. 다이렉트: `DisableExplicitGC`만으로 OOM(실측 1,000개 OK vs 16개째)
> 6. 스레드 OOM은 힙과 무관 — 스레드 수·ulimit·pids·스택 크기
> 7. 힙 덤프·ExitOnOOM은 JVM이 던지는 힙·클래스 OOM만(실측) → 힙 밖 OOM은 로그 경보·지표로
> 8. 운영 기본: HeapDump + ExitOnOOM + GC 로그 파일 · 힙은 컨테이너 한도보다 작게

## 10. ✅ 스스로 설명해 보기

- [ ] OOM 메시지 다섯 가지 이상을 바닥난 메모리와 함께 말할 수 있다
- [ ] `Java heap space`에서 누수와 한 방을 GC 로그로 구분할 수 있다
- [ ] OOM 스택 트레이스가 범인이 아닌 이유를 설명할 수 있다
- [ ] `DisableExplicitGC`가 다이렉트 버퍼 OOM을 부르는 과정을 설명할 수 있다
- [ ] 힙 덤프가 남지 않는 OOM과 컨테이너 OOM Kill에 대비하는 법을 말할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. `unable to create native thread`는 `-Xmx`를 늘리면 해결된다
> B. `Java heap space` 직전의 전체 GC가 `11M->11M(64M)`이었다면 누수보다 큰 할당 하나를 의심한다
> C. `HeapDumpOnOutOfMemoryError`를 켜면 모든 종류의 OOM에서 힙 덤프가 남는다
> D. 컨테이너 메모리 한도를 넘어 커널이 프로세스를 죽이면 자바 예외 없이 종료 코드 137로 끝난다
> E. OOM 스택 트레이스에 찍힌 메서드가 메모리를 채운 범인이다
> **정답**: B, D
> **해설**: 스레드 OOM은 OS 자원 문제라 힙과 무관하고, 힙을 키우면 오히려 다른 메모리가 줄 수 있어요(A). 힙 덤프는 JVM이 던지는 힙·클래스 OOM에서만 남아요(C, 실측 다이렉트·스레드·네이티브 없음). OOM은 그 순간 할당한 스레드가 맞아요(E, 실측 범인 5번 중 1번).

> [!example]- 🧩 퀴즈 2: `java -Xmx64m -XX:MaxDirectMemorySize=32m Quiz`의 출력은? (클릭해서 정답 확인)
> ```java
> import java.nio.ByteBuffer;
> import java.util.*;
>
> public class Quiz {
>     static String hit(Runnable r) {
>         try { r.run(); return "OK"; }
>         catch (OutOfMemoryError e) { return e.getMessage().split(" ")[0]; }
>     }
>
>     public static void main(String[] args) {
>         List<Object> keep = new ArrayList<>();
>         System.out.println(String.join(" / ",
>                 hit(() -> keep.add(new byte[40 << 20])),
>                 hit(() -> keep.add(new byte[40 << 20])),
>                 hit(() -> keep.add(ByteBuffer.allocateDirect(40 << 20))),
>                 hit(() -> keep.add(new long[Integer.MAX_VALUE])),
>                 hit(() -> { keep.clear(); keep.add(new byte[40 << 20]); })));
>     }
> }
> ```
> **정답**: `OK / Java / Cannot / Requested / OK`
> **해설**: 첫 40 MiB는 64 MiB 힙에 들어가요. 둘째 40 MiB는 첫째를 쥔 채라 `Java heap space`. 다이렉트 버퍼 40 MiB는 한도 32 MiB를 넘어 `Cannot reserve …`(힙과 별개라 힙 여유와 상관없어요). `long[Integer.MAX_VALUE]`는 힙 크기를 보기도 전에 배열 길이 한계로 `Requested array size exceeds VM limit`. 마지막엔 `clear()`로 첫 배열을 놓아서 40 MiB가 다시 들어가요 — OOM을 잡은 뒤에도 프로그램이 계속 돌았지만, 실제 서비스에서 이렇게 버티면 안 되는 이유는 4절이에요. 기본 GC로 세 번, Serial·Parallel·ZGC로 한 번씩 실행해 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[16-15_GC_로그_읽기|16-15 GC 로그 읽기]] — 이 노트에서 증거로 쓴 GC 로그를 통합 로깅(`-Xlog`)으로 남기고 줄 단위로 읽는 법이에요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(JVM이 OOM을 결정하는 순서, 덤프가 남는 경로, 다이렉트 버퍼의 재시도) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/16-14/` (`OomDiag.java` — ① 누수 vs 한 방, ② 누가 맞나, ③ GC overhead, ④ Metaspace, ⑤ 다이렉트, ⑥ 스레드, ⑦ 네이티브, ⑧ 덤프·옵션 / `OomKill.java`·`oomkill.sh` — ⑨ 커널 OOM Kill / 퀴즈 확인 `quiz/Quiz.java`). ⑥⑦은 `bash`의 `ulimit -v`를 써요(리눅스·맥). ⑨는 도커가 필요해요.

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/16-14
> javac -d out OomDiag.java && java -Dstdout.encoding=UTF-8 -cp out OomDiag          # 약 2분
> java -Xmx64m -Xlog:gc,gc+ergo -XX:+ExitOnOutOfMemoryError -Dstdout.encoding=UTF-8 -cp out OomDiag leak
> java -XX:MaxMetaspaceSize=32m -Xlog:class+load:file=cl.log -Dstdout.encoding=UTF-8 -cp out OomDiag meta
> sh oomkill.sh                                                                      # ⑨ 도커 필요
> ```
> **변형 과제**
> 1. ①-2의 80 MiB를 40 MiB로 바꾸면 OOM이 나나요? 30 MiB면? G1의 영역 크기(16-08)로 결과를 설명해 보세요.
> 2. ⑤에서 `-XX:+DisableExplicitGC` 대신 G1의 `-XX:+ExplicitGCInvokesConcurrent`를 주면 어떻게 되나요?
> 3. ④에서 `LOADERS.add(l)`을 지우면(옛 로더를 놓아줌) OOM이 나나요? `-Xlog:class+unload`로 언로드를 확인해 보세요.

### 🔬 내부 동작

#### JVM이 힙 OOM을 결정하는 순서

G1에서 할당이 실패하면 VM 스레드가 안전점에서 `satisfy_failed_allocation`을 불러요. 먼저 GC 오버헤드 카운터를 갱신하고, 할당을 다시 시도하고, 힙을 늘려 보고(`-Xms` < `-Xmx`일 때), 그래도 안 되면 `Attempting full compaction`(전체 GC), 다시 실패하면 `Attempting maximal full compaction clearing soft references`(소프트 참조를 모두 비우고 죽은 공간 없이 최대 압축)을 해요. 그래도 실패해야 OOM이에요. 실측 로그의 `gc+ergo` 두 줄이 이 순서예요. GC 오버헤드 한도가 넘었다고 판단되면 이 과정의 할당 시도를 건너뛰어 OOM을 빨리 던져요.

#### 덤프가 남는 경로와 안 남는 경로

HotSpot은 힙·Metaspace 할당 실패를 `report_java_out_of_memory`로 보고하고, 여기서 `HeapDumpOnOutOfMemoryError`·`OnOutOfMemoryError`·`CrashOnOutOfMemoryError`·`ExitOnOutOfMemoryError`를 처리해요. JVM이 미리 만들어 둔 OOM 객체(`Universe`의 사전 할당 예외)를 던져서, OOM을 던지기 위해 또 할당할 필요가 없어요. 반면 `Bits.reserveMemory`의 다이렉트 버퍼 OOM은 자바 코드의 `new OutOfMemoryError(msg)`이고, 스레드 생성 실패와 FFM의 네이티브 할당 실패도 이 보고를 거치지 않는 경로예요. 실측 ⑧에서 덤프와 종료 옵션이 정확히 같은 경계로 갈린 이유예요.

#### 다이렉트 버퍼의 재시도

`Bits.reserveMemory`는 한도에 닿으면 ① 대기 중인 참조 처리를 재촉하고(`waitForReferenceProcessing`, Reference Handler가 Cleaner를 실행), ② 그래도 모자라면 `System.gc()`를 부른 뒤, ③ 1 ms부터 두 배씩 늘리며 최대 9번(`MAX_SLEEPS`) 기다리며 다시 시도해요(jdk25u 소스). `DisableExplicitGC`면 ②가 아무 일도 안 하니, 힙에 여유가 많아 GC가 자연히 일어나지 않는 한 ③의 재시도도 헛돌아요. 실측의 "16개째 다음에 OOM"은 처음 16개(16 MiB)를 채운 직후 재시도가 모두 실패한 거예요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | `OutOfMemoryError` | |
| 1.4 | NIO 다이렉트 버퍼 → `Direct buffer memory` | |
| 6 | Parallel의 `GC overhead limit exceeded`(`UseGCOverheadLimit`) | |
| 8 | PermGen 제거 → `Metaspace`, `Compressed class space` | JEP 122 |
| 8u92 | `ExitOnOutOfMemoryError`, `CrashOnOutOfMemoryError` | |
| 8u191·10 | 컨테이너 인식(`UseContainerSupport`), `MaxRAMPercentage` | 17-13 |
| 22 | FFM API 정식 → `Unable to allocate` 경로 | JEP 454 |
| 25 | G1에도 GC 오버헤드 한도 검사(소스 확인, 실험 조건에선 미발생) | jdk25u `g1CollectedHeap.cpp`, JDK-8212084 |

### 🔁 다른 언어로 치면

- **C#(.NET)**: `OutOfMemoryException`은 하나뿐이고 어느 영역인지 메시지로 덜 드러나요. 컨테이너에서는 `GCHeapHardLimit`으로 자바의 `MaxRAMPercentage` 같은 일을 해요.
- **Node.js**: `FATAL ERROR: Reached heap limit Allocation failed - JavaScript heap out of memory`로 **프로세스가 바로 죽어요**(잡을 수 없음). 힙 한도는 `--max-old-space-size`예요.
- **Go**: `fatal error: runtime: out of memory`로 바로 죽어요. 대신 `GOMEMLIMIT`로 "한도 근처에서는 GC를 더 자주"를 정해요.
- **Python**: `MemoryError`를 던지지만, 컨테이너에서는 대개 그 전에 커널 OOM Kill을 맞아요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "OOM이 나면 일단 `-Xmx`를 올린다"
> **사실**: 힙 OOM 중에서도 누수라면 시간만 늦출 뿐이고, 스레드·다이렉트·네이티브 OOM은 힙과 무관해요. 컨테이너에서 `-Xmx`를 올리면 힙 밖 메모리 자리가 줄어 커널 OOM Kill로 바뀔 뿐이에요.

> [!bug] 🙅 흔한 오해: "`-XX:+DisableExplicitGC`는 무조건 좋은 설정이다"
> **사실**: 라이브러리의 엉뚱한 `System.gc()`를 막는 대신, 다이렉트 버퍼 회수의 마지막 수단도 막아요(실측 1,000개 OK → 16개째 OOM). 다이렉트 버퍼를 많이 쓰는 서버라면 G1의 `-XX:+ExplicitGCInvokesConcurrent`가 더 안전해요(12-08).

> [!bug] 🙅 흔한 오해: "힙 덤프 옵션을 켜 두었으니 OOM이 나면 원인은 덤프로 찾는다"
> **사실**: 덤프는 힙·클래스 OOM에서만 남고(실측), 컨테이너 OOM Kill에서는 아무것도 안 남아요. 스레드 수·다이렉트 버퍼·RSS 같은 평소 지표가 함께 있어야 해요.

### 🏭 20년차 실무 노트

- **OOM 대응의 첫 5분은 메시지 → 직전 GC 로그 한 줄이에요.** "어느 창고"와 "GC 뒤 남은 양"만 보면 누수·한 방·힙 밖 중 어디인지 거의 갈려요. 덤프 분석은 그다음이에요.
- **덤프 경로에는 힙 크기 이상의 여유를 두세요.** 30 GiB 힙의 덤프는 수십 GiB이고 쓰는 동안 프로세스는 멈춰 있어요. 컨테이너라면 덤프 경로를 영구 볼륨으로 잡아야 재시작 뒤에도 남아요.
- **`OOMKilled`가 나면 힙 로그 대신 RSS부터 보세요.** 힙 사용량이 여유로운데 컨테이너가 죽었다면 거의 항상 힙 밖이에요. NMT(`-XX:NativeMemoryTracking=summary`)를 평소에 켜 두면 원인을 좁힐 수 있어요(16-18).

> [!danger] 🔥 실무 사고 — 덤프를 기다렸는데 아무것도 없었어요
> **증상**: 메시지 게이트웨이(Netty 기반)가 트래픽이 몰리는 시간에 `OutOfMemoryError`를 내며 연결을 끊었어요. `HeapDumpOnOutOfMemoryError`를 켜 두었는데 덤프 파일이 하나도 없었고, 힙 사용량 그래프는 40%로 평온했어요.
> **원인**: 메시지는 `Cannot reserve … direct buffer memory`였어요(로그를 끝까지 안 읽고 "OOM"만 보고 있었어요). 성능 튜닝 문서를 따라 `-XX:+DisableExplicitGC`를 켠 상태였고, 힙이 넉넉해 GC가 몇 분씩 안 일어나는 동안 버린 다이렉트 버퍼가 회수되지 못했어요. 다이렉트 버퍼 OOM은 원래 힙 덤프를 남기지 않고, 함께 켜 둔 `ExitOnOutOfMemoryError`도 반응하지 않아 프로세스가 반쯤 고장 난 채 살아 있었어요(실측 ⑤⑧).
> **해결**: `DisableExplicitGC`를 빼고 `ExplicitGCInvokesConcurrent`로 바꿨어요. Netty의 풀링 할당자 설정을 확인하고, `BufferPoolMXBean`의 `direct` 사용량을 지표로 추가했어요.
> **교훈**: OOM은 메시지를 끝까지 읽어야 해요. 그리고 "힙 덤프가 있으니 괜찮다"는 힙 OOM에만 맞는 말이에요.

### 🎤 면접 포인트

> [!question]- Q. 운영 중 OutOfMemoryError가 발생했을 때 원인을 어떻게 찾나요?
> **답변 뼈대**: 먼저 메시지로 어느 메모리가 고갈됐는지 구분합니다. Java heap space나 GC overhead limit exceeded면 직전 전체 GC 로그에서 GC 후 사용량을 봅니다. 힙 크기에 가까우면 누수나 과소 힙이므로 힙 덤프에서 큰 객체와 그 GC 루트 경로를 찾고, 작으면 큰 할당 하나가 원인이므로 OOM 스택 트레이스를 봅니다. 이때 OOM은 그 순간 할당한 스레드가 맞기 때문에 스택 트레이스가 누수의 범인은 아니라는 점에 주의합니다. Metaspace나 Compressed class space면 클래스 로더 누수나 동적 클래스 생성을, direct buffer memory면 MaxDirectMemorySize와 DisableExplicitGC 설정을, unable to create native thread면 스레드 수와 OS 한도를 봅니다. 힙 덤프와 ExitOnOutOfMemoryError는 JVM이 던지는 힙·클래스 OOM에서만 동작하므로 평소 스레드 수, 다이렉트 버퍼, RSS 지표와 로그 경보를 함께 두고, 컨테이너에서 예외 없이 137로 죽었다면 힙 밖 메모리를 포함한 RSS가 한도를 넘은 것입니다.
> **꼬리 질문** → "운영 JVM에 어떤 옵션을 기본으로 넣나요?" → HeapDumpOnOutOfMemoryError와 덤프 경로, ExitOnOutOfMemoryError로 즉시 종료 후 재시작, 회전하는 GC 로그 파일을 넣고, 컨테이너에서는 MaxRAMPercentage로 힙을 한도의 일부로 잡습니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, 리눅스 6.18 x86_64, 2 CPU): `OomDiag.java`(① `59M->59M(64M)` vs `11M->11M(64M)`·`gc+ergo` 순서·64 KiB 배열 935\~937개, ② 5번 중 범인 1·worker 2·logger 1·둘 다 1, ③ Parallel `GC overhead limit exceeded` 1.2\~1.3초 · G1·Serial·ZGC·한도 끈 Parallel은 `Java heap space`, ④ Metaspace 3,229개 · Compressed class space 8,061개(8m → 16m 조정 경고), ⑤ 1,000개 OK vs 16개째 OOM, ⑥ `ulimit -v 3000000`에서 스레드 9개 뒤 OOM과 `pthread_create failed (EAGAIN)` 경고, ⑦ `Unable to allocate 4294967296 bytes`, ⑧ 덤프 남음/없음·`ExitOnOutOfMemoryError` 종료 코드 3/0 표 · 같은 `ulimit`에서도 힙 OOM 덤프는 생성됨 확인 · `OnOutOfMemoryError` 실행), 퀴즈 2(`OK / Java / Cannot / Requested / OK`, 기본 세 번 + Serial·Parallel·ZGC)
- 실행 확인(2026-12-23, `eclipse-temurin:25-jdk`, 도커 29.10.1, 리눅스 6.18 cgroup v1): `oomkill.sh`(⑨, 두 번 실행해 종료 코드·`OOMKilled`·덤프 수 같음, `dmesg`의 커널 로그)
- ⚙️ HotSpot 소스(jdk25u): `gc/g1/g1CollectedHeap.cpp`(`update_gc_overhead_counter`, `satisfy_failed_allocation_helper`의 full compaction → maximal compaction), JDK 소스 `java/nio/Bits.java`(`waitForReferenceProcessing`, `System.gc()`, `MAX_SLEEPS = 9`)
- Oracle "Troubleshooting Guide — Understand the OutOfMemoryError Exception", `-XX:+PrintFlagsFinal`(`UseGCOverheadLimit=true`, `GCTimeLimit=98`, `GCHeapFreeLimit=2`, `CompressedClassSpaceSize=1073741824`), JEP 122, JEP 454
