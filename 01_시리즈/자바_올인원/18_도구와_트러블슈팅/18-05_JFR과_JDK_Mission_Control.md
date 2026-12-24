---
id: "18-05"
title: JFR과 JDK Mission Control
part: "[[18-00_도구와_트러블슈팅_지도]]"
level: 4
since: "11"
checked_jdk: 25
status: review
prereq: ["[[18-02_jcmd_하나로_끝내기]]", "[[18-04_스레드_덤프_읽는_법]]", "[[17-10_성능_측정_방법론]]"]
aliases: [JFR, Java Flight Recorder, 플라이트 레코더, JMC, JDK Mission Control, StartFlightRecording, JFR.start, JFR.dump, JFR.view, jfr view, jfr summary, jfr print, jfr configure, default.jfc, profile.jfc, ExecutionSample, CPUTimeSample, CPU 시간 프로파일링, JEP 509, 메서드 시간 측정, MethodTiming, MethodTrace, JEP 520, 협력적 샘플링, JEP 518, 사용자 정의 이벤트, jdk.jfr.Event, RecordingStream, RecordingFile, 이벤트 스트리밍, JEP 349]
tags: [java/tools, java/performance, level/4, interview]
---

# 18-05. JFR과 JDK Mission Control — 운영 중에 켜 두는 블랙박스

> [!abstract] 🧭 이 노트의 자리
> **앞에서**(18-04) 스레드 덤프로 한 순간의 사진을 찍었어요. 하지만 "5분 전에 잠깐 느렸다"는 사진으로는 못 잡아요.
> **이 노트**에서는 운영 중에 계속 켜 두는 녹화기 **JFR**(JDK Flight Recorder)을 써 봐요. 자바 계산·네이티브 압축·락 경합·할당·예외가 섞인 JVM을 녹화해 보니, 4초에 754 KB 파일 하나에 이벤트 81종이 담겼어요. JFR 자신이 쓴 CPU는 4초에 약 130 ms(코어 하나의 약 3%)였고, 처리량 차이는 실행마다의 흔들림에 묻혔어요. 파일을 `jfr view`로 열자 "어디서 CPU를 쓰나", "무엇이 할당되나"(할당의 61%가 **예외의 스택 추적**), "어디서 락을 기다리나"(평균 108 ms)가 바로 표로 나왔어요. JDK 25의 실험적 **CPU 시간 표본**은 기존 표본이 **아예 놓친** 네이티브 압축 스레드를 CPU의 60%로 잡아냈어요.
> **다음**은 표본을 그림으로 보는 법이에요: [[18-06_프로파일러와_플레임_그래프|18-06 프로파일러와 플레임 그래프]]
>
> **본편** 약 40분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🔥 Lv4 · ⭐ 핵심

## 1. 한 문장으로, 그리고 비유

> **JFR은 JVM 안에 들어 있는 기록 장치예요. GC, JIT, 락 대기, 스레드 표본, 할당 표본, I/O, 예외, 직접 만든 이벤트를 아주 싸게 기록해 두었다가 파일로 꺼내 주고, `jfr` 도구나 JDK Mission Control(JMC)로 그 파일을 분석해요. 운영 서버에 상시로 켜 두고 문제가 생기면 "그 몇 분"을 꺼내 보는 게 표준적인 쓰임이에요.**

> [!tip] 🏭 자바 공장 비유 — 비행기의 블랙박스
> 공장에 블랙박스를 달았어요. 늘 녹화하고, 오래된 기록은 알아서 지워요. 사고가 나면 마지막 몇 분을 꺼내 봐요.
> - **사진**: 20 ms마다 일하는 직원 몇 명을 찍어요(실행 표본).
> - **문턱**: 20 ms 넘게 문 앞에서 기다린 경우만 적어요(락 대기, I/O).
> - **솎기**: 사고(예외)가 너무 많으면 초당 100건만 적어요.
> - **정시 기록**: 매초 계기판(CPU, 힙)을 적어요.
>
> **비유가 깨지는 지점**: 블랙박스는 **모든 걸 찍지 않아요**. 표본과 문턱과 솎기 덕분에 싸지만, 기록에 없다고 일어나지 않은 건 아니에요. 그리고 기존 사진사는 "자바 코드를 하는 직원"만 찍어서, 기계(네이티브 코드)를 돌리는 직원은 아무리 바빠도 사진에 안 나왔어요(실측, 6절).

## 2. 켜고, 꺼내고, 열기

```bash
# 시작할 때 켜기 — 운영의 표준
java -XX:StartFlightRecording:maxage=1h,maxsize=500m,filename=/var/log/app/,dumponexit=true -jar app.jar

# 이미 떠 있는 JVM에 (18-02)
jcmd <pid> JFR.start name=incident settings=profile duration=2m filename=/tmp/incident.jfr
jcmd <pid> JFR.dump name=1 filename=/tmp/now.jfr     # 상시 녹화에서 지금까지를 파일로
jcmd <pid> JFR.view hot-methods                      # 파일 없이 실행 중인 JVM에서 바로 표 보기 (JDK 21+)
jcmd <pid> JFR.stop name=incident

# 파일 열기
jfr summary rec.jfr        # 이벤트 종류별 개수·크기
jfr view hot-methods rec.jfr
jfr print --events jdk.GarbageCollection rec.jfr
```

- 파일 이름을 안 주면 녹화는 계속 돌고 데이터는 **저장소**(repository, 임시 폴더의 조각 파일들)에 쌓여요. 실측 로그 `No limit specified, using maxsize=250MB as default.`처럼, 한도를 안 주면 250 MB에서 오래된 것부터 지워요.
- **설정 두 가지**가 JDK에 들어 있어요(`$JAVA_HOME/lib/jfr/`). `default.jfc`는 상시용(실행 표본 20 ms, 락 문턱 20 ms, 할당 표본 초당 150개, 예외 초당 100개), `profile.jfc`는 짧게 자세히(10 ms, 10 ms, 300개, 300개)예요(실측 설정 파일).
- 설정 파일을 고치지 않고 **옵션**으로 조절할 수 있어요: `gc=off|normal|detailed|high|all`, `allocation-profiling=off|low|medium|high|maximum`, `method-profiling=off|normal|high|max`, `exceptions=off|throttled|all`, `locking-threshold=20ms`(실측 `jfr configure --help`). 이벤트 하나는 `jdk.JavaMonitorEnter#threshold=5ms`처럼 지정해요.
- 내 설정 파일은 `jfr configure`로 만들어요. 아직 JVM이 모르는 직접 만든 이벤트는 `+`를 붙여요.

```text
$ jfr configure --input profile +demo.Order#enabled=true +demo.Order#threshold=5ms jdk.CPUTimeSample#enabled=true --output lab.jfc
Configuration written successfully to: …/lab.jfc
```

(명령줄에서 `demo.Order#threshold=5ms`로 바로 주면 `The .jfc option/setting 'demo.Order#threshold' doesn't exist.` 경고가 나고 무시됐어요 — 시작할 때 그 이벤트 클래스가 아직 등록되지 않았거든요.)

**핵심 정리** — `-XX:StartFlightRecording`(시작할 때) 또는 `jcmd JFR.start`(실행 중)로 켜고, `JFR.dump`로 꺼내고, `jfr view`/`summary`/`print`로 열어요. 상시는 `default`, 조사할 땐 `profile`, 세부는 옵션과 `jfr configure`로요.

## 3. 비용 — 얼마나 싼가

같은 일을 4초씩, JFR 없이·`default`·`profile`로 번갈아 다섯 바퀴 돌렸어요(실습 ①). 이 기계는 CPU가 2개뿐이라 실행마다 흔들림이 커서 중앙값과 범위를 함께 봐요(17-10).

```text
           parser(자바 계산)          zipper(네이티브 압축)   orders(할당)            앱 스레드 밖 CPU(JIT·GC·JFR)
없음       197,868 [136,712~226,358]   3,238 [2,707~3,720]    20,051 [19,451~20,801]   354 [326~443] ms
default    159,463 [135,488~209,026]   3,199 [2,787~3,553]    21,001 [20,001~21,551]   486 [352~580] ms
profile    170,723 [166,422~176,206]   3,487 [3,251~3,776]    21,101 [20,951~21,301]   513 [428~644] ms
파일 크기  default 754 KB · profile 823 KB (4초)
```

- **처리량**: 세 경우의 범위가 서로 겹쳤어요. 이 정도 잡음 속에서는 JFR의 비용이 보이지 않았어요.
- **JFR 자신이 쓴 CPU**: 앱 스레드 밖의 CPU가 `default`에서 중앙값으로 약 130 ms, `profile`에서 약 160 ms 늘었어요. 4초 동안이니 **코어 하나의 3~4%예요**. 이 일은 초당 예외 30만 개와 직접 만든 이벤트 수천 개를 만드는, JFR에게 꽤 시끄러운 일이었어요.
- 흔히 말하는 "default는 1% 안팎"은 보통의 서버 앱을 기준으로 한 목표치예요. 자기 앱의 비용은 자기 앱으로 재 보세요. 비용을 키우는 건 대개 **이벤트 개수**예요. 문턱을 낮추거나(`locking-threshold=0ms`), 예외를 모두 기록하거나(`exceptions=all`), 스택 추적이 깊은 이벤트가 많으면 비싸져요.
- JDK 25의 `default`는 예외 이벤트를 초당 100개로 솎아서 켜 둬요. 그래서 예외를 던질 때마다 JFR의 추적 코드(`ThrowableTracer.traceThrowable`)를 지나요. 실측 표본에서 이 메서드가 1~4%를 차지했어요. 예외를 정말 많이 던지는 앱이라면 `exceptions=off`도 선택지예요.

**핵심 정리** — 실측에서 JFR의 비용은 처리량의 흔들림에 묻혔고, JFR 자신의 CPU는 코어 하나의 3~4%(이벤트가 많은 일)였어요. 비용은 이벤트 수가 정해요. 운영에는 `default`를 상시로 켜 두는 게 표준이에요.

## 4. 무엇이 기록되나

`jfr summary`로 녹화 하나(`profile` 기반 설정, 4초)를 열어 보니 **이벤트 81종**이 기록돼 있었어요.

```text
jdk.GCPhaseParallel         3,414개   91,059 B
jdk.JavaExceptionThrow      1,260개   22,952 B     ← 초당 300개로 솎음 (실제로는 120만 개를 던짐)
jdk.ObjectAllocationSample  1,260개   18,181 B     ← 할당 표본
jdk.CPUTimeSample             534개    8,424 B     ← JDK 25 실험적 CPU 시간 표본
jdk.ModuleExport              510개
jdk.BooleanFlag               496개                ← 시작할 때 한 번: 모든 플래그 값
demo.Order                    428개    7,360 B     ← 직접 만든 이벤트(문턱 5 ms 넘은 것만)
…
```

이벤트를 기록하는 방식이 다섯 가지예요. 이걸 알아야 기록을 바르게 읽어요.

| 방식 | 예 | 기록에 없다는 것의 뜻 |
|---|---|---|
| **모두** | `jdk.GarbageCollection`, `jdk.Deoptimization`, `jdk.ClassLoad`(꺼져 있음) | 일어나지 않았음 |
| **문턱** (threshold) | `jdk.JavaMonitorEnter` 20 ms, `jdk.SocketRead` 20 ms, `jdk.ThreadPark` 20 ms, `jdk.FileRead` 20 ms | 문턱보다 짧았을 수 있음 |
| **표본** (period) | `jdk.ExecutionSample` 20 ms마다, `jdk.NativeMethodSample` | 표본 사이에 일어났을 수 있음 |
| **솎기** (throttle) | `jdk.ObjectAllocationSample` 초당 150개, `jdk.JavaExceptionThrow` 초당 100개 | 많았지만 일부만 적었음 |
| **정시** (period) | `jdk.CPULoad` 1초, `jdk.GCHeapSummary`, `jdk.ThreadAllocationStatistics` | 다음 정시까지 기다림 |

예외의 진짜 개수는 솎기 전에 세는 `jdk.ExceptionStatistics`에 있어요(`jfr view exception-count` → 실측 `Exceptions Thrown: 1,196,153`).

**핵심 정리** — 기록은 모두·문턱·표본·솎기·정시의 다섯 방식이에요. 문턱과 표본과 솎기 때문에 "기록에 없음 ≠ 일어나지 않음"이에요.

## 5. jfr view — 표로 바로 읽기

JDK 21부터 `jfr view`가 자주 보는 질문을 표로 만들어 줘요(실측 70여 개: `jfr help view`).

**어디서 CPU를 쓰나** — `hot-methods`(실행 표본)

```text
java.lang.Integer.parseInt(String, int)                       165  80.88%
JfrLab.lambda$work$3(…)                                          8   3.92%
java.lang.Throwable.fillInStackTrace()                           4   1.96%
jdk.internal.event.ThrowableTracer.traceThrowable(Class, String) 3   1.47%
```

**무엇이, 어디서 할당되나** — `allocation-by-class`, `allocation-by-site`

```text
long[]   58.08%   ← ?                                java.lang.Throwable.fillInStackTrace(int)   61.06%   ← 예외의 스택 추적!
int[]    18.72%                                      JfrLab.lambda$work$3(…)  (주문 처리)        26.41%
byte[]    7.97%                                      Unsafe.allocateUninitializedArray            7.61%
```

클래스별로만 보면 `long[]`이 왜 58%인지 알 수 없지만, 위치별로 보니 **`fillInStackTrace`였어요**. 예외 객체를 만들 때마다 JVM이 스택 추적을 배열에 담거든요. "예외는 비싸다"의 실체가 할당으로 보인 거예요(06-12).

**어디서 락을 기다리나** — `contention-by-site`

```text
JfrLab.lambda$work$2(long, …)         37회  평균 108 ms  최대 207 ms     ← ledger 스레드 둘이 25 ms씩 쥐는 락
```

**GC는** — `gc`, `gc-pauses`, `gc-pause-phases`

```text
GC ID 1  Young Garbage Collection   42.2 MB → 5.1 MB   최장 멈춤 5.86 ms
GC ID 2  Young Garbage Collection   56.1 MB → 5.1 MB   최장 멈춤 6.71 ms
```

그 밖에 `latencies-by-type`(I/O·락·park 대기를 종류별로), `exception-by-type`·`exception-by-site`, `socket-reads-by-host`, `file-reads-by-path`, `safepoints`, `vm-operations`, `deoptimizations-by-reason`(17-04), `pinned-threads`(가상 스레드 고정), `memory-leaks-by-class`(`jdk.OldObjectSample`), `container-cpu-throttling`(17-13) 같은 표가 있어요. `--verbose`를 붙이면 그 표를 만든 질의를 보여 줘요.

**실행 중인 JVM에 바로** — 파일을 만들지 않고도 돼요.

```text
$ jcmd <pid> JFR.view hot-methods                       (628 ms)
java.lang.Integer.parseInt(String, int)                  76  73.08%
…
```

**핵심 정리** — `jfr view hot-methods`(CPU), `allocation-by-site`(할당 — 실측 61%가 예외의 스택 추적), `contention-by-site`(락), `gc`, `latencies-by-type`(대기)로 대부분의 질문에 답해요. `jcmd JFR.view`는 실행 중인 JVM에 바로 써요.

## 6. JDK 25의 새 기능 — CPU 시간 표본과 메서드 시간 측정

**CPU 시간 표본(JEP 509, 실험적, 리눅스)** — 기존 실행 표본(`jdk.ExecutionSample`)은 20 ms마다 **자바 코드를 실행 중인** 스레드를 찍어요. 네이티브 코드(JNI, `zlib` 같은 JDK 내부 C 코드) 안에 있는 스레드는 찍지 않아요. 새 `jdk.CPUTimeSample`은 리눅스의 스레드별 CPU 시간 타이머로, **CPU를 쓴 만큼** 표본을 찍어요(기본 초당 500개로 솎음).

```text
스레드별 표본 수 (같은 녹화)
jdk.ExecutionSample  {parser=186, orders=15, JFR Periodic Tasks=2, main=1}            ← zipper가 아예 없음
jdk.CPUTimeSample    {zipper=322, parser=188, orders=22, main=2}                      ← zipper가 가장 많음

$ jfr view cpu-time-hot-methods
java.util.zip.Deflater.deflateBytesBytes(…)   322  60.30%
java.lang.Integer.parseInt(String, int)       156  29.21%
```

`zipper` 스레드는 CPU를 가장 많이 썼는데도(압축은 네이티브 코드) 기존 표본에는 **한 장도** 없었어요. CPU 시간 표본은 이걸 60%로 잡았어요. 켜는 법은 `jdk.CPUTimeSample#enabled=true`(실측처럼 설정 파일이나 옵션)예요. 실험적 기능이라 리눅스에서만 되고 바뀔 수 있어요.

**메서드 시간 측정과 추적(JEP 520)** — 지정한 메서드에 바이트코드를 끼워 넣어 **모든 호출**의 횟수와 시간을 재요.

```text
-XX:StartFlightRecording:method-timing=JfrLab::parseAll,…

$ jfr view method-timing
Timed Method                 Invocations  Minimum Time  Average Time  Maximum Time
JfrLab.parseAll(String[])        140,759   0.013800 ms   0.027900 ms  14.400000 ms
```

표본은 "대략 어디서"를 알려 주지만, 이건 "정확히 몇 번, 평균과 최대 몇 ms"를 알려 줘요. 최대 14.4 ms는 평균의 500배예요. 그 사이 GC나 스케줄링에 걸린 호출이 있었다는 뜻이에요. `method-trace=클래스::메서드`는 호출마다 스택 추적과 함께 이벤트를 남겨요. 둘 다 계측이라 대상 메서드가 많으면 비싸요. 의심 가는 메서드 몇 개에만 쓰세요.

**협력적 샘플링(JEP 518)** — JDK 25부터 실행 표본을 찍는 방식이 바뀌었어요. 예전엔 표본 스레드가 대상 스레드를 멈춰 둔 채 **밖에서** 스택 전체를 추측해 걸었어요. 이제는 그 순간의 위치(프로그램 카운터, 스택 포인터)만 적어 두고 바로 놓아주고, 스택을 걷는 일은 대상 스레드가 다음 세이프포인트에서 그 위치부터 **스스로** 해요. 더 안전하고 확장성이 좋아요(보이는 결과는 같아요).

**핵심 정리** — JDK 25의 CPU 시간 표본은 네이티브 코드의 CPU까지 잡아요(실측: 기존 표본 0장 → 60%). 메서드 시간 측정은 지정한 메서드의 모든 호출 횟수·평균·최대를 재요(실측 14만 번, 평균 0.028 ms, 최대 14.4 ms).

## 7. 직접 만든 이벤트, 코드로 읽기, 실시간으로 받기

**직접 만든 이벤트** — 업무 단위(주문, 요청, 배치 단계)를 이벤트로 만들면 JVM 이벤트와 같은 시간축에 놓여요. "그 느린 주문 처리 때 GC가 있었나?"를 바로 볼 수 있어요.

```java
@Name("demo.Order") @Label("주문 처리") @Category("Demo")
static class OrderEvent extends Event {
    @Label("주문 번호") long id;
    @Label("품목 수") int items;
}

OrderEvent ev = new OrderEvent();
ev.begin();                      // 시작 시각
… 주문 처리 …
ev.id = id; ev.items = n;
ev.commit();                     // 끝 시각, 문턱을 넘으면 기록
```

문턱 5 ms로 설정했더니 주문 20,601개 중 **428개**만 기록됐어요. 기록된 것은 시작 시각, 걸린 시간, 필드, 스레드, 스택 추적을 가져요.

```text
demo.Order {
  startTime = 15:44:14.484 (2026-10-29)
  duration = 14.5 ms
  id = 0
  items = 1
  eventThread = "orders" (javaThreadId = 31)
  stackTrace = [ JfrLab.lambda$work$3(…) line: 73 … ]
}
```

이벤트가 꺼져 있으면 `commit()`은 거의 공짜예요. JIT이 "꺼져 있음" 검사만 남기고 나머지를 지워요. 비싼 필드 계산은 `if (ev.shouldCommit())` 안에서 해요.

**코드로 읽기** — `jdk.jfr.consumer.RecordingFile`로 파일을 읽어 원하는 집계를 해요. 6절의 스레드별 표본 수가 이렇게 나왔어요.

```java
try (RecordingFile rf = new RecordingFile(path)) {
    while (rf.hasMoreEvents()) {
        RecordedEvent e = rf.readEvent();
        if (e.getEventType().getName().equals("jdk.ExecutionSample"))
            byThread.merge(e.getThread("sampledThread").getJavaName(), 1L, Long::sum);
    }
}
```

**실시간으로 받기(JDK 14+, JEP 349)** — `RecordingStream`으로 같은 JVM 안에서 이벤트를 콜백으로 받아요. 메트릭으로 내보내거나 경보를 걸 수 있어요.

```java
try (var rs = new RecordingStream()) {
    rs.enable("jdk.GarbageCollection");
    rs.enable("jdk.JavaMonitorEnter").withThreshold(Duration.ofMillis(10));
    rs.onEvent("jdk.GarbageCollection", e -> …);
    rs.startAsync();
    …
}
```

```text
 1058 ms GC G1New/G1 Evacuation Pause 4.42 ms 멈춤       ← 그 전에 일어난 GC들이 약 1초 지나서 한꺼번에 도착
 1087 ms 락 대기 34.6 ms (waiter)
 1991 ms CPU 이 JVM 55% · 기계 55%
```

이벤트는 버퍼에 모였다가 약 1초마다 흘러나와서, "실시간"은 **1초쯤 늦어요**(실측: 처음 1초 안에 일어난 일들이 1,050~1,090 ms에 함께 도착).

**핵심 정리** — `jdk.jfr.Event`를 상속해 업무 이벤트를 만들고(`begin`/`commit`, 문턱은 설정으로), `RecordingFile`로 읽고, `RecordingStream`으로 약 1초 늦게 실시간으로 받아요.

## 8. JDK Mission Control

JMC는 JFR 파일을 여는 GUI 도구예요. JDK 11부터 JDK와 따로 배포돼요(OpenJDK의 JMC 프로젝트, 여러 업체가 빌드를 내요). 이 노트의 실습 환경은 화면이 없어서 `jfr` 도구로 같은 정보를 봤지만, 실무에서는 JMC가 다음을 한 번에 보여 줘요.

- **자동 분석 결과**: 규칙 수십 개로 녹화를 검사해 "GC 멈춤이 길다", "예외가 많다", "스레드가 락을 오래 기다린다", "힙 사용이 늘어난다"를 점수와 함께 알려 줘요. 처음 열면 이것부터 봐요.
- **메서드 프로파일링**: 실행 표본을 호출 트리·플레임 그래프로(18-06).
- **메모리**: 할당 표본, 오래 사는 객체 표본(`OldObjectSample` — 누수 후보와 GC 루트까지의 경로, 16-13).
- **락 인스턴스, 스레드, I/O, 예외, GC, JIT, 이벤트 브라우저**: 시간축 위에 겹쳐서. 특정 시간 구간을 고르면 모든 표가 그 구간으로 좁혀져요.
- 실행 중인 JVM에 JMX로 붙어 녹화를 시작·덤프하거나 MBean을 볼 수도 있어요(18-09).

IntelliJ IDEA의 프로파일러도 JFR 파일을 열 수 있어요.

**핵심 정리** — JMC는 JFR 파일을 시간축·자동 분석·호출 트리로 보여 주는 GUI예요. 화면이 없으면 `jfr view`가 같은 질문의 대부분에 답해요.

> [!example]- 🔮 예측해 보기: 요청이 가끔 2초씩 걸려요. 그 시간대를 녹화해 `jfr view hot-methods`를 봤는데 별다른 게 없어요. 상위 메서드는 평소와 같고 CPU 사용률도 낮아요. 왜 안 보일까요? 무엇을 봐야 하나요? (클릭해서 정답 확인)
> **정답**: `hot-methods`는 **CPU에서 자바 코드를 실행 중인** 스레드의 표본이에요. 2초 동안 소켓 응답, DB, 락, 스레드 풀 큐를 **기다린** 시간은 CPU를 안 쓰니 표본에 안 나와요. 대기는 문턱 이벤트로 봐요. `jfr view latencies-by-type`으로 대기 종류별 합계를 보고, `socket-reads-by-host`(어느 외부 서버), `contention-by-site`(어느 락), `jdk.ThreadPark`(무엇을 park로 기다렸나 — 풀 큐, `Future.get`), GC 멈춤(`gc-pauses`)과 `safepoints`를 그 시각에 맞춰 봐요. 직접 만든 요청 이벤트가 있다면 느린 요청의 시작·끝 사이에 겹친 이벤트를 찾는 게 가장 빨라요.
> **흔한 오해**: "프로파일러에 안 나오면 JVM 문제가 아니다" — 실행 표본은 CPU 시간만 보여 줘요. 벽시계 시간은 대기 이벤트에 있어요.
> **더 생각해 보기**: 문턱(기본 20 ms)보다 짧은 대기가 수백 번 쌓여 2초가 된 경우는 기록에 안 남아요. 그땐 `profile`이나 문턱을 낮춰 짧게 다시 녹화해요.

## 9. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 켜기: `-XX:StartFlightRecording:maxage=…,maxsize=…,filename=…,dumponexit=true` · 실행 중엔 `jcmd JFR.start/dump/stop` · 한도 없으면 250 MB(실측)
> 2. 설정: `default`(상시, 표본 20 ms·문턱 20 ms) / `profile`(짧게 자세히) · 옵션 `gc=`·`allocation-profiling=`·`method-profiling=`·`exceptions=`·`locking-threshold=` · `jfr configure`
> 3. 비용: 실측 처리량 차이는 흔들림 속, JFR 자신 CPU 코어의 3~4%(이벤트 많은 일) · 비용 = 이벤트 수
> 4. 기록 방식: 모두·문턱·표본·솎기·정시 → 기록에 없음 ≠ 없었음
> 5. `jfr view`: `hot-methods` · `allocation-by-site`(실측 61% = 예외 스택 추적) · `contention-by-site` · `gc` · `latencies-by-type` · `jcmd JFR.view`로 실행 중에
> 6. JDK 25: CPU 시간 표본(실험적·리눅스 — 네이티브 압축 0장 → 60%), 메서드 시간 측정·추적(`method-timing=클래스::메서드`), 협력적 샘플링
> 7. 직접 만든 이벤트: `extends Event` + `begin`/`commit` · 꺼져 있으면 거의 공짜 · 문턱은 설정 파일(`+이벤트#threshold`)
> 8. `RecordingFile`(파일 읽기) · `RecordingStream`(약 1초 늦은 실시간)
> 9. JMC = 자동 분석·시간축·호출 트리 GUI

## 10. ✅ 스스로 설명해 보기

- [ ] 운영 JVM에 JFR을 상시로 켜는 옵션과, 실행 중에 녹화를 꺼내는 명령을 말할 수 있다
- [ ] 이벤트 기록 방식 다섯 가지와 "기록에 없다"의 뜻을 설명할 수 있다
- [ ] CPU를 쓰는 곳, 할당하는 곳, 기다리는 곳을 각각 어떤 표로 보는지 말할 수 있다
- [ ] 기존 실행 표본과 JDK 25 CPU 시간 표본의 차이를 실측 예로 설명할 수 있다
- [ ] 직접 만든 이벤트를 정의하고 문턱을 거는 법을 보여 줄 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. JFR의 `jdk.ExecutionSample`은 네이티브 메서드 안에서 CPU를 쓰는 스레드도 똑같이 표본에 담는다
> B. `default.jfc`에서 락 대기 이벤트는 20 ms를 넘은 것만 기록된다
> C. `jfr view exception-count`의 숫자는 솎기 전의 실제 예외 개수다
> D. 직접 만든 JFR 이벤트는 녹화에서 꺼져 있어도 `commit()`할 때마다 디스크에 쓴다
> E. `RecordingStream`으로 받는 이벤트는 일어난 뒤 약 1초 안에 도착한다
> **정답**: B, C, E
> **해설**: 실행 표본은 자바 코드를 실행 중인 스레드만 찍어서, 네이티브 압축 스레드는 0장이었어요(A, 실측). 그래서 JDK 25에 CPU 시간 표본이 생겼어요. 꺼진 이벤트의 `commit()`은 "꺼져 있음" 검사만 하고 아무것도 안 써요(D).

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> import java.nio.file.*;
> import java.time.Duration;
> import jdk.jfr.*;
> import jdk.jfr.consumer.*;
>
> public class Quiz {
>     @Name("quiz.Step") static class Step extends Event { int n; }
>
>     public static void main(String[] args) throws Exception {
>         Path f = Files.createTempFile("quiz", ".jfr");
>         try (Recording r = new Recording()) {
>             r.enable(Step.class).withThreshold(Duration.ofMillis(10));
>             r.start();
>             for (int i = 0; i < 6; i++) {
>                 Step s = new Step();
>                 s.begin();
>                 s.n = i;
>                 if (i % 3 == 0) Thread.sleep(20);
>                 s.commit();
>             }
>             Step noBegin = new Step();
>             noBegin.n = 99;
>             noBegin.commit();
>             r.stop();
>             r.dump(f);
>         }
>         System.out.println(RecordingFile.readAllEvents(f).stream().filter(e -> e.getEventType().getName().equals("quiz.Step")).map(e -> e.getInt("n")).toList());
>         System.out.println(new Step().isEnabled());
>         Files.delete(f);
>     }
> }
> ```
> **정답**:
> ```text
> [0, 3]
> false
> ```
> **해설**: 문턱이 10 ms라 20 ms를 잔 `i = 0`과 `i = 3`만 기록돼요. `begin()` 없이 `commit()`한 이벤트는 걸린 시간이 0이라 문턱을 못 넘어요. 녹화를 닫은 뒤에는 그 이벤트를 켠 녹화가 없어서 `isEnabled()`가 `false`예요. 기본 세 번, Serial·Parallel·ZGC·`-Xint`로 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[18-06_프로파일러와_플레임_그래프|18-06 프로파일러와 플레임 그래프]] — 표본 수천 장을 한 장의 그림으로 겹쳐 보는 법이에요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(이벤트가 파일이 되기까지, 꺼진 이벤트가 공짜인 이유, 두 가지 표본 방식) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/18-05/` (`JfrLab.java` — 자바 계산·네이티브 압축·락 경합·할당·예외·직접 만든 이벤트가 섞인 일을 ① JFR 없이/default/profile로 다섯 바퀴, ② `jfr configure`로 만든 설정 + CPU 시간 표본 + 메서드 시간 측정으로 녹화하고 `jcmd JFR.view`·`jfr summary`·`jfr view` 여러 표·`jfr print`, ③ `RecordingFile`로 스레드별 표본 수, ④ `RecordingStream` / 퀴즈 확인 `quiz/Quiz.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/18-05
> javac -d out JfrLab.java && java -Dstdout.encoding=UTF-8 -cp out JfrLab        # 약 1분 30초
> java -XX:StartFlightRecording:filename=/tmp/w.jfr,settings=profile -cp out JfrLab work 10
> jfr view --width 160 latencies-by-type /tmp/w.jfr
> ```
> **변형 과제**
> 1. `parser`의 예외 비율을 0으로 만들고(`work 5 noexc`) `allocation-by-site` 표가 어떻게 바뀌는지 보세요.
> 2. `locking-threshold=0ms`로 녹화해 `jdk.JavaMonitorEnter` 이벤트 수와 파일 크기가 얼마나 늘어나는지 재 보세요.
> 3. `method-trace=JfrLab::slowStep`으로 녹화해 `jfr print --events jdk.MethodTrace`의 결과를 보세요. 느린 호출만 골라내려면 무엇을 바꿔야 할까요?

### 🔬 내부 동작

#### 이벤트가 파일이 되기까지

`commit()`(또는 JVM 내부의 기록 지점)은 이벤트를 **스레드마다 있는 버퍼**에 이진 형식으로 써요. 잠금이 없어서 빨라요. 스레드 버퍼가 차면 전역 버퍼로 옮기고, 전역 버퍼는 기록 스레드(`JFR Recorder Thread`)가 저장소의 **조각 파일**(chunk)로 써요. 스택 추적·클래스·스레드·문자열 같은 반복되는 값은 이벤트에 직접 넣지 않고 **상수 풀**에 한 번만 넣고 번호로 가리켜요. 그래서 스택 추적이 붙은 이벤트 수천 개도 파일이 작아요(실측 4초에 754 KB). 조각 파일은 일정 크기·시간마다 닫히고, `maxage`·`maxsize`를 넘으면 오래된 것부터 지워져요. `JFR.dump`는 지금 남아 있는 조각들을 하나의 파일로 이어 붙여요. 스트리밍(JEP 349)은 약 1초마다 버퍼를 비우고(flush) 저장소의 조각 파일을 읽는 방식이라 1초쯤 늦어요(실측).

#### 꺼진 이벤트가 공짜인 이유

`jdk.jfr.Event`를 상속한 클래스는 JVM이 로드할 때 바이트코드를 고쳐 넣어요. `commit()`은 "이 이벤트가 켜져 있나, 문턱을 넘었나"를 먼저 보는데, "켜져 있나"는 녹화 설정이 바뀔 때만 바뀌는 값이라 JIT이 상수처럼 다뤄요. 꺼져 있으면 `commit()`은 분기 하나로 끝나고, 이벤트 객체도 탈출 분석으로 할당이 사라질 수 있어요(17-03). 그래서 업무 코드에 이벤트를 넣어 두고 평소엔 꺼 두는 게 가능해요.

#### 두 가지 표본 방식

- **실행 표본**(`jdk.ExecutionSample`): 표본 스레드가 주기마다 스레드 몇 개를 골라 "자바 코드 실행 중"인 스레드만 기록해요. 네이티브 코드 안의 스레드는 `jdk.NativeMethodSample`(기본 꺼짐에 가깝게 드물게)로 따로예요. JDK 25의 협력적 샘플링(JEP 518)에선 표본 스레드가 대상 스레드를 아주 잠깐 멈춰 그 순간의 프로그램 카운터와 스택 포인터만 기록해 두고, 대상 스레드가 다음 세이프포인트에서 그 위치부터 자기 스택을 정확히 걸어요. 예전 방식(멈춰 둔 채 밖에서 추측해 걷기)은 망가진 스택을 잘못 읽을 위험이 있었어요. 걷기를 세이프포인트로 미루지만 **위치는 표본 순간의 것**이라, 표본이 세이프포인트 확인 지점에 몰리는 치우침(17-06)은 생기지 않아요.
- **CPU 시간 표본**(`jdk.CPUTimeSample`, JEP 509): 리눅스의 `timer_create(CLOCK_THREAD_CPUTIME_ID)`로 스레드마다 "CPU를 N ms 쓸 때마다" 신호를 받아 표본을 찍어요. 자고 있는 스레드는 신호가 안 오고, 네이티브 코드에서 CPU를 쓰면 신호가 와요. 그래서 실측처럼 네이티브 압축이 잡혀요. 표본을 놓치면 `jdk.CPUTimeSamplesLost`가 기록돼요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 7u40 | Oracle JDK의 상용 기능 JFR(JRockit에서 옴), JMC | |
| 11 | JFR 오픈소스화(OpenJDK), JMC는 JDK에서 분리 | JEP 328 |
| 12 | `jfr` 명령(`print`, `summary`, `metadata`) | |
| 14 | 이벤트 스트리밍 `RecordingStream`, `EventStream` | JEP 349 |
| 16 | 할당 표본 솎기 `jdk.ObjectAllocationSample` | |
| 17 | `jfr configure`, `-XX:StartFlightRecording`에 `.jfc` 옵션 | |
| 21 | `jfr view`, `jcmd JFR.view`, 가상 스레드 이벤트 | |
| 25 | CPU 시간 표본(실험적, 리눅스), 협력적 샘플링, 메서드 시간 측정·추적, `default`의 예외 솎기(실측 설정) | JEP 509, 518, 520 |

### 🔁 다른 언어로 치면

- **Go**: `runtime/pprof`(CPU·힙 프로파일)과 실행 추적기(`runtime/trace`)가 JFR의 표본과 이벤트에 해당해요. 운영에서 상시로 켜는 "블랙박스"는 Go 1.25의 flight recorder(`trace.FlightRecorder`)가 비슷한 생각이에요.
- **C#(.NET)**: EventPipe와 `dotnet-trace`가 같은 역할이에요. 런타임 이벤트와 사용자 이벤트(`EventSource`)를 같은 파일에 담아요.
- **리눅스 전반**: `perf record`와 eBPF 도구가 운영체제 수준의 표본을 찍어요. 자바 프레임 이름을 알려면 JIT 코드의 지도(perf map)가 필요해요(17-05, 18-06).

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "JFR은 무거워서 운영에선 못 켠다"
> **사실**: `default`는 상시용으로 설계됐어요. 실측에서 처리량 차이는 실행 간 흔들림 속에 묻혔고, JFR 자신의 CPU는 이벤트가 많은 일에서도 코어의 3~4%였어요. 무거워지는 건 문턱을 0으로 낮추거나 모든 예외를 기록할 때예요.

> [!bug] 🙅 흔한 오해: "hot-methods에 없으면 시간이 안 걸린 것이다"
> **사실**: 실행 표본은 자바 코드를 실행 중인 시간만 찍어요. 대기(I/O, 락)는 문턱 이벤트에, 네이티브 CPU는 CPU 시간 표본(JDK 25)에 있어요(실측 zipper 0장).

> [!bug] 🙅 흔한 오해: "JFR 파일에 이벤트가 없으면 그 일은 없었다"
> **사실**: 문턱·표본·솎기 때문에 기록되지 않은 일이 많아요(4절). 예외는 1,196,153개를 던졌지만 이벤트는 1,260개였어요.

### 🏭 20년차 실무 노트

- **모든 운영 JVM에 상시 녹화를.** `-XX:StartFlightRecording:maxage=6h,maxsize=1g,filename=/logs/jfr/,dumponexit=true`를 기본 옵션으로 넣고, 장애가 나면 재시작 전에 `jcmd <pid> JFR.dump filename=…`부터 해요. 재시작하고 나면 증거가 사라져요.
- **업무 이벤트를 하나 정의해 두세요.** 요청·배치 단계에 `begin`/`commit`하는 이벤트(문턱 100 ms 정도)를 넣어 두면, "느린 요청 그 순간 JVM에서 무슨 일이 있었나"를 시간축에서 바로 겹쳐 볼 수 있어요.
- **녹화 파일에는 민감한 정보가 들어갈 수 있어요.** 시스템 속성, 환경 변수, 명령줄 인자, 이벤트 필드에 비밀번호·토큰이 들어갈 수 있어요. 공유 전에 `jfr scrub --exclude-events jdk.InitialEnvironmentVariable,jdk.InitialSystemProperty …`로 지워요.

> [!danger] 🔥 실무 사고 — 디버깅하려고 켠 "모든 예외 기록"이 서비스를 느리게 만들었어요
> **증상**: 원인 모를 오류를 찾으려고 운영 서버에 `jcmd <pid> JFR.start settings=profile exceptions=all`을 켰더니, 응답 시간이 40% 늘고 녹화 파일이 10분 만에 수 GB가 됐어요.
> **원인**: 그 서비스는 입력 검증에 예외를 쓰는 라이브러리 때문에 초당 수십만 개의 예외를 던지고 있었어요. `exceptions=all`은 그 하나하나를 스택 추적과 함께 이벤트로 만들어 버퍼에 쓰게 했어요. 평소에는 아무도 몰랐던 예외 폭풍이 JFR 때문에 비용으로 드러난 거예요.
> **해결**: 녹화를 끄고 `default`(솎기)로 돌아가 `jfr view exception-by-site`로 예외를 많이 던지는 곳을 찾았어요. 그 라이브러리 호출 앞에 형식 검사를 넣어 예외 자체를 없앴더니 할당과 CPU가 함께 줄었어요(실측에서도 할당의 61%가 예외의 스택 추적이었어요).
> **교훈**: JFR의 비용은 이벤트 수에 비례해요. 운영에서 설정을 키울 땐 짧은 `duration`과 `maxsize`를 걸고, 먼저 솎아진 기록으로 규모를 본 뒤에 키우세요.

### 🎤 면접 포인트

> [!question]- Q. JFR이 무엇이고 운영에서 어떻게 쓰나요?
> **답변 뼈대**: JFR은 JVM에 내장된 저비용 이벤트 기록기로, GC·JIT·세이프포인트·락 대기·I/O·예외·스레드 실행 표본·할당 표본과 사용자 정의 이벤트를 스레드별 버퍼에 써서 조각 파일로 모읍니다. 이벤트마다 모두·문턱·표본·솎기·정시 중 한 방식으로 기록해 비용을 낮춥니다. 운영에서는 `-XX:StartFlightRecording`에 `maxage`·`maxsize`를 걸어 `default` 설정으로 상시 녹화하고, 문제가 생기면 `jcmd JFR.dump`로 꺼내 `jfr view`나 JMC로 CPU(`hot-methods`), 할당(`allocation-by-site`), 락(`contention-by-site`), 대기(`latencies-by-type`), GC를 시간축에서 봅니다. JDK 25부터는 네이티브 코드의 CPU까지 잡는 CPU 시간 표본(실험적)과 특정 메서드의 모든 호출을 재는 메서드 시간 측정이 생겼습니다.
> **꼬리 질문** → "프로파일러에 안 보이는 지연은요?" → 실행 표본은 CPU 시간만 보여서, 대기는 문턱 이벤트(소켓 읽기, 모니터 진입, park)로 봅니다. 문턱보다 짧은 대기가 쌓였다면 문턱을 낮춰 짧게 다시 녹화합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4.1, 리눅스 6.18 x86_64, CPU 2개): `JfrLab.java`(① 다섯 바퀴 중앙값·범위, 앱 밖 CPU 354/486/513 ms, 파일 754/823 KB, ② `jfr configure` 결과, 명령줄 `demo.Order#threshold` 경고 문구, `jcmd JFR.view hot-methods`, `jfr summary` 81종, `jfr view` `hot-methods`·`cpu-time-hot-methods`·`allocation-by-class`·`allocation-by-site`·`contention-by-site`·`gc`·`exception-count`·`method-timing`, `demo.Order` 428/20,601개, ③ 스레드별 `ExecutionSample`·`CPUTimeSample` 수, ④ `RecordingStream` 도착 시각), `$JAVA_HOME/lib/jfr/default.jfc`·`profile.jfc`의 설정값, `jfr help view`·`jfr configure --help`, 처리량 흔들림 확인용 별도 실행(같은 설정에서 ±20%), 퀴즈 2(기본 세 번 + Serial·Parallel·ZGC·`-Xint` 동일)
- JEP 328(Flight Recorder), JEP 349(JFR Event Streaming), JEP 509(JFR CPU-Time Profiling, Experimental), JEP 518(JFR Cooperative Sampling), JEP 520(JFR Method Timing & Tracing), `jdk.jfr`·`jdk.jfr.consumer` API 문서, JDK Mission Control 프로젝트 문서
