---
id: "18-03"
title: jps·jstat·jinfo·jmap·jstack
part: "[[18-00_도구와_트러블슈팅_지도]]"
level: 2
since: "5"
checked_jdk: 25
status: review
prereq: ["[[18-01_JDK_도구_지도]]", "[[18-02_jcmd_하나로_끝내기]]"]
aliases: [jps, jstat, jinfo, jmap, jstack, jhsdb, hsperfdata, 성능 카운터, PerfData, UsePerfData, jstat -gcutil, YGC, FGC, CGC, jmap -histo, jmap -dump, jstack -l, jstack -e, Serviceability Agent, SA, ptrace, DisableAttachMechanism]
tags: [java/tools, level/2, interview]
---

# 18-03. jps·jstat·jinfo·jmap·jstack — 옛 도구들과 그 뒤의 세 가지 통로

> [!abstract] 🧭 이 노트의 자리
> **앞에서**(18-02) `jcmd` 하나로 거의 모든 진단을 했어요. 그래도 블로그나 장애 회고, 오래된 운영 스크립트에는 `jps`·`jstat`·`jinfo`·`jmap`·`jstack`이 여전히 많이 나와요.
> **이 노트**에서는 이 다섯 도구를 바쁜 JVM에 직접 써 봐요. 핵심은 도구마다 대상 JVM에 닿는 **통로가 다르다**는 거예요. `jps`·`jstat`은 대상이 계속 고쳐 쓰는 **32 KiB 공유 메모리 파일**을 읽기만 해서, attach를 막아 둔 JVM도 볼 수 있었어요. `jinfo`·`jmap`·`jstack`은 `jcmd`와 같은 **attach** 통로라 `-XX:-UsePerfData`로 띄운 JVM에도 됐어요(실측). 세 번째 통로 `jhsdb`는 **프로세스를 통째로 멈추고** 밖에서 메모리를 읽어서, `jstack`이면 7 ms였을 일에 대상을 **723 ms** 세웠어요. 대신 응답이 없는 JVM에도 쓸 수 있어요.
> **다음**은 스레드 덤프를 실제로 읽는 법이에요: [[18-04_스레드_덤프_읽는_법|18-04 스레드 덤프 읽는 법]]
>
> **본편** 약 25분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2

## 1. 한 문장으로, 그리고 비유

> **`jps`(JVM 목록)와 `jstat`(GC·클래스·JIT 통계)은 대상 JVM이 공유 메모리에 써 두는 성능 카운터를 읽고, `jinfo`(플래그·속성), `jmap`(힙 히스토그램·덤프), `jstack`(스레드 덤프)은 attach로 대상 안에서 명령을 실행해요. 뒤의 셋은 `jcmd`와 같은 일을 해서 `jcmd`로 대신할 수 있고, `jstat`만은 대상에 말을 걸지 않는다는 고유한 장점이 있어요.**

> [!tip] 🏭 자바 공장 비유 — 공장 정문의 전광판, 인터폰, 감사관
> - **전광판**(hsperfdata): 공장이 스스로 "오늘 청소 몇 번, 창고 몇 % 찼음"을 정문 전광판에 계속 고쳐 써요. 밖에서 보기만 하면 되니 공장 일을 전혀 방해하지 않아요 → `jps`, `jstat`.
> - **인터폰**(attach): 공장 안에 지시를 보내고 대답을 받아요. 공장이 대답할 수 있어야 해요 → `jinfo`, `jmap`, `jstack`, `jcmd`.
> - **감사관**(Serviceability Agent): 공장 문을 잠그고 모두를 그 자리에 세운 다음, 밖에서 들어와 직접 서류를 뒤져요. 공장이 대답하지 못해도 되지만, 그동안 공장 전체가 멈춰요 → `jhsdb`.
>
> **비유가 깨지는 지점**: 전광판은 공장이 직접 고쳐 써야 바뀌어요. 공장이 통째로 멈추면 전광판 숫자도 **멈춘 그 순간에 머물러요**. "숫자가 안 바뀐다"는 것 자체가 단서예요(🔮 예측해 보기).

## 2. 세 가지 통로

| 통로 | 도구 | 대상이 하는 일 | 막는 옵션 |
|---|---|---|---|
| 성능 카운터 파일 (`/tmp/hsperfdata_<사용자>/<pid>`, 32 KiB) | `jps`, `jstat` | 평소처럼 카운터를 고쳐 씀. 도구는 파일을 읽기만 | `-XX:-UsePerfData`, `-XX:+PerfDisableSharedMem` |
| attach 소켓 (`/tmp/.java_pid<pid>`) | `jcmd`, `jinfo`, `jmap`, `jstack` | Attach Listener 스레드가 명령을 받아 실행(필요하면 세이프포인트) | `-XX:+DisableAttachMechanism` |
| Serviceability Agent (ptrace) | `jhsdb` | 아무것도 안 함. 운영체제가 프로세스를 통째로 멈추고 도구가 메모리를 직접 읽음 | ptrace 권한(컨테이너는 `CAP_SYS_PTRACE`) |

두 통로를 하나씩 막아 봤어요(실습 ⑦).

```text
-XX:+DisableAttachMechanism   jps 목록에 보임 · jstat 성공 · jcmd 실패(AttachNotSupportedException) · jstack 실패(The VM does not support the attach mechanism)
-XX:-UsePerfData              jps 목록에 없음 · jstat 실패(MonitorException) · jcmd 성공 · jstack 성공
```

`jps`에 안 보인다고 JVM이 없는 게 아니에요. `UsePerfData`가 꺼져 있거나, 다른 사용자로 떠 있거나, 컨테이너가 달라 `/tmp`를 공유하지 않으면 안 보여요. 그럴 땐 `ps -ef | grep java`가 더 정확해요.

**핵심 정리** — `jps`·`jstat`은 공유 메모리 파일, `jinfo`·`jmap`·`jstack`·`jcmd`는 attach, `jhsdb`는 ptrace로 대상에 닿아요. 통로가 달라서 하나가 막혀도 다른 쪽은 될 수 있어요(실측).

## 3. jps — 떠 있는 JVM 목록

```text
jps -l     → 6992 OldTools · 7017 jdk.jcmd/sun.tools.jps.Jps · 6971 OldTools     (297 ms)
jps -lvm   → 6992 OldTools busy -Xmx512m -XX:+UseG1GC (+ -D 속성들)
/tmp/hsperfdata_root: [6971(32 KiB), 6992(32 KiB)]
```

`-l`은 메인 클래스의 전체 이름(또는 JAR 경로), `-m`은 `main`에 넘긴 인자, `-v`는 JVM 옵션, `-q`는 pid만이에요. `jps` 자신도 목록에 나와요. 결과는 `/tmp/hsperfdata_<사용자>` 폴더의 파일 목록과 같아요. 파일 이름이 pid예요.

**핵심 정리** — `jps -lvm`으로 pid·메인 클래스·인자·JVM 옵션을 한 번에 봐요. 목록에 안 보이는 JVM도 있을 수 있어요(2절).

## 4. jstat — 대상에 말을 걸지 않는 통계

`jstat -<옵션> <pid> [간격ms] [횟수]`로 카운터를 주기적으로 찍어요. 쓰레기를 초당 수 GiB씩 만드는 대상에 1초 간격으로 4번 찍었어요(실습 ②).

```text
jstat -gcutil <pid> 1000 4                         (3,285 ms, 대상 지연 최대 9.3 ms — 기준선 안)
  S0     S1     E      O      M     CCS    YGC     YGCT     FGC    FGCT     CGC    CGCT       GCT
     -   0.20  93.58  74.16  80.01  29.16    226     0.269     0     0.000     4     0.001     0.270
     -   0.20  28.44  74.16  80.20  29.16    287     0.312     0     0.000     4     0.001     0.313
     -   0.20 100.00  74.16  80.25  29.16    348     0.364     0     0.000     4     0.001     0.365
     -   0.20  14.68  74.16  80.31  29.16    410     0.415     0     0.000     4     0.001     0.416
→ 3초 동안 영 GC 184번, 그 시간 합 0.146초 (한 번에 평균 0.8 ms)
```

| 열 | 뜻 |
|---|---|
| `S0` `S1` `E` `O` | 서바이버 0·1, 에덴, 올드 영역의 사용률(%) — G1은 서바이버를 하나만 쓸 때가 많아 `-`로 나와요 |
| `M` `CCS` | 메타스페이스, 압축 클래스 공간 사용률(%) |
| `YGC` `YGCT` | 영 GC 횟수, 누적 시간(초) |
| `FGC` `FGCT` | 전체 GC 횟수, 누적 시간 |
| `CGC` `CGCT` | 동시 GC 사이클 중 멈춤(G1의 Remark·Cleanup 등) 횟수, 누적 시간 |
| `GCT` | 모든 GC 멈춤의 누적 시간 |

읽는 법은 **두 줄을 빼는 것**이에요.

- **GC가 시간을 얼마나 먹나**: `GCT`가 3초에 0.146초 늘었으니 약 5%예요. 이게 10~20%를 넘으면 GC 튜닝 대상이에요(16-17).
- **할당 속도**: 에덴 용량(`jstat -gc`의 `EC` = 223,232 KB ≈ 218 MiB) × 3초 동안의 영 GC 184번 ≈ 40 GiB, 초당 약 13 GiB예요. 같은 시각 `jstack -e`가 보여 준 `allocator-0` 한 스레드의 누적 할당이 15.6초에 77,940 MB(초당 약 5 GB)이고 그런 스레드가 둘이니 대략 맞아요.
- **누수 신호**: `O`가 영 GC가 지나도 계속 오르고, `FGC` 후에도 크게 안 내려가면 의심해요(16-13).
- **이상 신호**: `YGC`가 한참 그대로이고 `E`가 100%에 머물러 있으면, GC가 끝나지 않았거나 JVM 전체가 멈춘 거예요.

그 밖의 옵션(실측 `jstat -options` 12개):

```text
jstat -gccause    … LGCC GCC → G1 Evacuation Pause  No GC      (마지막 GC 원인 · 지금 진행 중인 GC)
jstat -gc         S0C S1C S0U S1U EC EU OC OU MC MU … (용량·사용량, KB)
jstat -class      Loaded 755  Bytes 1871.0  Unloaded 0 …
jstat -compiler   Compiled 75  Failed 0  Invalid 0 …
jstat -printcompilation <pid> 1000   (마지막으로 컴파일된 메서드)
```

`-t`를 붙이면 맨 앞에 JVM 가동 시간이, `-h10`을 붙이면 10줄마다 머리줄이 다시 나와요.

**핵심 정리** — `jstat -gcutil <pid> 1000`은 대상에 말을 걸지 않아(실측 지연 기준선 안) 운영 중에 오래 띄워 둬도 돼요. 두 줄을 빼서 GC 시간 비율, 할당 속도, 올드 영역 추세를 읽어요.

## 5. jinfo·jmap·jstack — jcmd로 바꿔 쓰기

셋 다 attach 통로라 18-02의 `jcmd` 명령과 같은 일을 해요. 비용도 같아요(실습 ③~⑤, 살아 있는 데이터 약 100 MiB).

| 옛 도구 | jcmd로 | 실측 (도구 시간 · 대상 지연 최대) |
|---|---|---|
| `jinfo -flags <pid>` | `jcmd <pid> VM.flags` | 354 ms |
| `jinfo -sysprops <pid>` | `jcmd <pid> VM.system_properties` | 362 ms · 57줄 |
| `jinfo -flag +HeapDumpOnOutOfMemoryError <pid>` | `jcmd <pid> VM.set_flag HeapDumpOnOutOfMemoryError true` | 성공 |
| `jinfo -flag MaxHeapSize=1073741824 <pid>` | | `flag 'MaxHeapSize' cannot be changed` |
| `jmap -histo:live <pid>` | `jcmd <pid> GC.class_histogram` | 378 ms · **92.9 ms** (전체 GC 후 셈) |
| `jmap -histo <pid>` | `jcmd <pid> GC.class_histogram -all` | 365 ms · 46.8 ms |
| `jmap -dump:live,format=b,file=x.hprof <pid>` | `jcmd <pid> GC.heap_dump x.hprof` | 600 ms · **228 ms** · 112 MiB |
| `jmap -clstats <pid>` | `jcmd <pid> VM.classloader_stats` | 319 ms · 8.4 ms |
| `jmap -heap <pid>` | `jcmd <pid> GC.heap_info` 또는 `jhsdb jmap --heap` | `Error: -heap option used … Use jhsdb jmap instead` |
| `jstack <pid>` | `jcmd <pid> Thread.print` | 277 ms · 6.9 ms · 104줄 |
| `jstack -l <pid>` | `jcmd <pid> Thread.print -l` | 342 ms · **66.4 ms** · 143줄 |
| `jstack -e <pid>` | `jcmd <pid> Thread.print -e` | 241 ms · 8.3 ms |

- `jinfo -flag`도 manageable 플래그만 바꿔요(18-02). 켜기는 `+이름`, 끄기는 `-이름`, 값은 `이름=값`이에요.
- `jmap -histo:live`와 `-dump:live`의 `live`는 "먼저 전체 GC"라는 뜻이에요. `live`를 빼면 쓰레기까지 포함하고 GC는 없어요. 둘 다 대상을 세워요.
- `jstack -e`는 스레드마다 누적 할당량과 정의한 클래스 수를 더 보여 줘요. 어느 스레드가 쓰레기를 만드는지 볼 때 좋아요.

```text
"allocator-0" #22 [6213] daemon prio=5 os_prio=0 cpu=10075.64ms elapsed=15.61s allocated=77940M defined_classes=0 tid=0x… nid=6213 runnable
```

JDK 문서는 `jinfo`·`jmap`·`jstack`을 "실험적이고 지원되지 않는 도구"로 표시하고 `jcmd`를 권해요. 새로 만드는 스크립트는 `jcmd`로 쓰세요.

**핵심 정리** — `jinfo`→`VM.flags`·`VM.set_flag`, `jmap -histo[:live]`→`GC.class_histogram [-all]`, `jmap -dump`→`GC.heap_dump`, `jstack [-l|-e]`→`Thread.print [-l|-e]`. 비용도 같아서 히스토그램·덤프·`-l`은 대상을 세워요(실측 93·228·66 ms).

## 6. jhsdb — 응답 없는 JVM을 밖에서 읽기

attach는 대상의 Attach Listener 스레드가 대답하고, 정보가 일관돼야 하는 명령은 세이프포인트까지 가야 해요. 그런데 JVM이 세이프포인트에 못 들어가 멈춰 있거나(17-06의 TTSP), 너무 망가져 대답을 못 하면 `jstack`도 `jcmd`도 시간 초과예요.

`jhsdb`(HotSpot Debugger, Serviceability Agent)는 대상의 협조 없이 동작해요. 운영체제의 `ptrace`로 프로세스의 **모든 스레드를 멈추고**, 대상의 메모리를 직접 읽어서 JVM 자료구조를 해석해요.

```text
jhsdb jstack --pid <pid>            1,064 ms · 대상 지연 최대 722.6 ms · 78줄     ← jstack은 6.9 ms
jhsdb jmap --heap --pid <pid>         500 ms · 대상 지연 최대 124.8 ms
    Attaching to process ID 6992, please wait... / Debugger attached successfully. / Server compiler detected.
    Garbage-First (G1) GC with 2 thread(s) / MaxHeapSize = 536870912 (512.0MB) / MaxNewSize = 321912832 (307.0MB) …
```

- 대상이 붙어 있는 내내 통째로 멈춰요(실측 0.7초). 응답이 있는 JVM에는 `jcmd`가 훨씬 가벼워요.
- 쓰는 곳: ① attach가 대답하지 않는 JVM, ② `jstack --mixed`로 자바 프레임과 네이티브(C/C++) 프레임을 함께 볼 때, ③ **코어 덤프** 분석(`jhsdb jstack --exe $JAVA_HOME/bin/java --core core.1234`), ④ `jhsdb hsdb`/`clhsdb`로 JVM 내부 구조를 탐색할 때.
- 대상과 **같은 JDK 빌드**의 `jhsdb`를 써야 해요. JVM 내부 구조를 그 빌드의 정보(VMStructs)로 해석하거든요.
- 예전의 `jstack -F`, `jmap -heap`, `jinfo`의 강제 모드가 JDK 9에서 `jhsdb`로 옮겨졌어요.

**핵심 정리** — `jhsdb`는 ptrace로 프로세스 전체를 멈추고 밖에서 읽어요. 응답 없는 JVM과 코어 덤프용이에요. 비용이 커요(실측 723 ms vs 7 ms).

> [!example]- 🔮 예측해 보기: 서비스가 갑자기 아무 요청에도 답하지 않아요. `jstack <pid>`는 한참 기다리다 실패했어요. `jstat -gcutil <pid> 1000`은 될까요? 된다면 무엇을 보고, 다음에 무엇을 하나요? (클릭해서 정답 확인)
> **정답**: `jstat`은 대상에 말을 걸지 않고 공유 메모리 파일을 읽기만 해서 **돼요**. 이때 `YGC`·`FGC`·`GCT`가 계속 늘고 `O`가 100% 근처면 GC가 쉬지 않고 도는 상태(메모리 부족 직전, 16-14)예요. 반대로 숫자가 **전혀 안 바뀌고** `E`가 꽉 차 있다면 JVM이 세이프포인트에 들어가다 멈췄거나(어떤 스레드가 세이프포인트에 오지 않음, 17-06) GC 자체가 멈춘 거예요. 그 경우 `jstack`·`jcmd`·`kill -3`(이것도 세이프포인트가 필요해요)은 안 되니, `jhsdb jstack --mixed --pid <pid>`로 밖에서 스택을 보거나, `gcore <pid>`로 코어 덤프를 남긴 뒤 재시작하고 나중에 `jhsdb`로 분석해요.
> **흔한 오해**: "`jstack`이 안 되면 진단할 방법이 없다" — 통로가 셋이에요(2절).
> **더 생각해 보기**: `top -H -p <pid>`로 스레드별 CPU를 함께 보면, 멈춘 JVM 안에서 혼자 CPU를 쓰는 스레드(세이프포인트에 오지 않는 범인)를 찾을 수 있어요.

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 통로 셋: hsperfdata 파일(`jps`·`jstat`) / attach(`jcmd`·`jinfo`·`jmap`·`jstack`) / ptrace(`jhsdb`)
> 2. `-XX:-UsePerfData` → jps·jstat 안 됨 · `-XX:+DisableAttachMechanism` → attach 도구 안 됨 (실측)
> 3. `jps -lvm` = pid·메인 클래스·인자·JVM 옵션 · 안 보여도 JVM은 있을 수 있음(사용자·컨테이너·옵션)
> 4. `jstat -gcutil <pid> 1000` — 대상 부담 없음 · 두 줄을 빼서 GC 시간 비율·할당 속도·올드 추세 · 숫자가 멈추면 JVM이 멈춘 것
> 5. `jinfo`→`VM.flags`/`VM.set_flag` · `jmap -histo[:live]`→`GC.class_histogram [-all]` · `jmap -dump`→`GC.heap_dump` · `jstack [-l|-e]`→`Thread.print [-l|-e]`
> 6. `live` = 먼저 전체 GC · 히스토그램·덤프·`-l`은 대상을 세움
> 7. `jhsdb` = 프로세스 통째로 멈춤(실측 723 ms) · 응답 없는 JVM·코어 덤프·네이티브 프레임 · 같은 JDK 빌드로
> 8. `jmap -heap`, `jstack -F`는 JDK 9에 `jhsdb`로 이사

## 8. ✅ 스스로 설명해 보기

- [ ] 다섯 도구가 각각 어떤 통로로 대상에 닿는지 말할 수 있다
- [ ] `jps`에 JVM이 안 보이는 이유를 세 가지 이상 말할 수 있다
- [ ] `jstat -gcutil` 두 줄에서 GC 시간 비율과 할당 속도를 계산할 수 있다
- [ ] 옛 도구의 명령을 `jcmd` 명령으로 바꿔 말할 수 있다
- [ ] `jhsdb`가 필요한 상황과 그 대가를 설명할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. `jstat`은 attach로 대상에 접속해 카운터를 받아 온다
> B. `-XX:+DisableAttachMechanism`으로 띄운 JVM도 `jps`에는 보인다
> C. `jmap -histo:live <pid>`는 세기 전에 전체 GC를 한다
> D. `jhsdb jstack --pid`는 대상이 세이프포인트에 들어갈 때까지 기다린다
> E. `jstack -l <pid>`는 `jcmd <pid> Thread.print -l`과 같은 일을 한다
> **정답**: B, C, E
> **해설**: `jstat`은 공유 메모리 파일을 읽어요(A, attach를 막아도 성공 — 실측). `jhsdb`는 ptrace로 프로세스를 통째로 멈추고 밖에서 읽어서 세이프포인트가 필요 없어요(D). 그래서 응답 없는 JVM에도 쓸 수 있어요.

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> import java.nio.file.*;
>
> public class Quiz {
>     static boolean myPerfFile() {
>         Path dir = Path.of(System.getProperty("java.io.tmpdir"), "hsperfdata_" + System.getProperty("user.name"));
>         return Files.exists(dir.resolve(String.valueOf(ProcessHandle.current().pid())));   // jps·jstat이 읽는 파일
>     }
>     public static void main(String[] args) throws Exception {
>         if (args.length > 0) { System.out.println("child " + myPerfFile()); return; }
>         System.out.println("parent " + myPerfFile());
>         String java = ProcessHandle.current().info().command().orElseThrow();
>         new ProcessBuilder(java, "-XX:-UsePerfData", "-cp", System.getProperty("java.class.path"), "Quiz", "child")
>                 .redirectOutput(ProcessBuilder.Redirect.INHERIT).start().waitFor();
>     }
> }
> ```
> **정답**:
> ```text
> parent true
> child false
> ```
> **해설**: 기본으로 JVM은 시작할 때 `/tmp/hsperfdata_<사용자>/<pid>`(32 KiB)를 만들고 카운터를 써 넣어요. 그래서 부모는 `true`예요. 자식은 `-XX:-UsePerfData`로 떠서 파일이 없어요(`false`). 이 자식은 `jps` 목록에 안 나오고 `jstat`도 안 되지만, `jcmd`·`jstack`은 돼요(2절). 기본 세 번, Serial·Parallel·ZGC·`-Xint`로 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[18-04_스레드_덤프_읽는_법|18-04 스레드 덤프 읽는 법]] — `jstack`·`Thread.print`로 뜬 덤프에서 스레드 상태, 잡고 있는 락과 기다리는 락, 데드락을 읽어요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(hsperfdata 파일, jstat이 읽는 카운터, SA가 메모리를 해석하는 법) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/18-03/` (`OldTools.java` — 바쁜 대상 JVM(살아 있는 데이터 약 100 MiB, 쓰레기 공장 스레드 2개, 딸꾹질 측정기)에 ① `jps`, ② `jstat`, ③ `jinfo`, ④ `jmap`, ⑤ `jstack`, ⑥ `jhsdb`, ⑦ 통로 막아 보기 / 퀴즈 확인 `quiz/Quiz.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/18-03
> javac -d out OldTools.java && java -Dstdout.encoding=UTF-8 -cp out OldTools      # 약 20초, /tmp에 힙 덤프를 잠깐 만들고 지움
> jstat -gcutil -t -h5 <pid> 1000                                                  # 직접 띄워 두고 보기
> ```
> **변형 과제**
> 1. 대상의 쓰레기 공장 스레드를 1개로 줄이고 `jstat -gcutil`의 `YGC` 증가 속도가 절반이 되는지 확인해 보세요.
> 2. 대상의 `live` 목록이 계속 커지도록(누수) 바꾸고 `jstat -gcutil <pid> 1000`에서 `O`와 `FGC`가 어떻게 움직이는지 지켜보세요.
> 3. 대상 안에서 오래 걸리는 셀 수 있는 루프(17-06의 TTSP)를 돌려 세이프포인트를 막은 뒤, `jstat`·`jstack`·`jhsdb jstack`이 각각 어떻게 되는지 확인해 보세요.

### 🔬 내부 동작

#### hsperfdata 파일

JVM은 시작할 때 `PerfDataMemorySize`(기본 32,768 B — 실측 파일 크기와 같음)만큼의 파일을 `/tmp/hsperfdata_<사용자>/<pid>`에 만들고 `mmap`으로 자기 메모리에 붙여요. 파일 첫 4바이트는 `cafec0c0`이고(실측), 뒤로 "이름·종류·값" 항목이 이어져요. 실측 파일에는 이름이 약 185개 있었어요(`sun.gc.collector.0.invocations`, `sun.gc.collector.0.time`, `sun.rt.safepoints`, `sun.rt.safepointTime`, `java.cls.loadedClasses` 등). JVM이 GC가 끝날 때, 클래스를 로드할 때처럼 사건이 생길 때 값을 고치고, 일부는 `PerfDataSamplingInterval`(50 ms)마다 표본을 갱신해요.

`jps`는 폴더의 파일 이름(pid)을 읽고, `jstat`은 그 파일을 `mmap`해서 항목 값을 읽어요(`sun.jvmstat.monitor` API, `jdk.internal.jvmstat` 모듈). `jstat -gcutil`의 `YGC`는 `sun.gc.collector.0.invocations`, `YGCT`는 `sun.gc.collector.0.time`을 시간 단위로 바꾼 값이에요. `jcmd <pid> PerfCounter.print`(18-02)는 같은 카운터를 attach로 받아 출력해요. JVM이 끝나면 파일을 지우지만 `kill -9`로 죽으면 파일이 남아요. 그러면 `jps`에 `process information unavailable`로 보이다가, 같은 사용자의 다음 JVM이 시작할 때 치워요. `/tmp`가 `noexec`이거나 읽기 전용이면 파일을 못 만들고 경고가 나요.

#### attach와 jinfo·jmap·jstack

세 도구는 `jcmd`처럼 Attach API(`com.sun.tools.attach.VirtualMachine`)로 소켓 `/tmp/.java_pid<pid>`를 열고 명령을 보내요. 18-01에서 본 것처럼, 소켓이 없으면 먼저 `/proc/<pid>/cwd/.attach_pid<pid>` 파일을 만들고 `SIGQUIT`을 보내 대상이 Attach Listener를 띄우게 해요. JDK 25의 이 도구들은 내부에서 진단 명령으로 바뀌어 실행돼요. 예를 들어 `jmap -histo:live`는 `GC.class_histogram`, `jstack -l`은 `Thread.print -l`과 같은 VM 작업이에요. 그래서 비용도 같아요(5절).

#### Serviceability Agent

`jhsdb`는 `ptrace(PTRACE_ATTACH)`로 대상의 모든 스레드를 멈추고, `/proc/<pid>/mem`(또는 코어 파일)에서 메모리를 읽어요. 읽은 바이트를 해석하려면 C++ 구조체의 모양을 알아야 하는데, HotSpot은 `gHotSpotVMStructs` 같은 표에 "어떤 구조체의 어떤 필드가 몇 번째 바이트에 있나"를 실어 둬요(VMStructs). SA는 이 표를 읽어 `JavaThread` 목록, 각 스레드의 프레임, 힙 영역을 찾아가요. 그래서 대상과 같은 빌드의 SA가 필요하고, 대상은 아무것도 하지 않아도 돼요. 대신 SA가 읽는 동안 프로세스 전체가 멈춰요. 리눅스의 `kernel.yama.ptrace_scope`가 1 이상이거나 컨테이너에 `CAP_SYS_PTRACE`가 없으면 붙지 못해요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 5 | `jps`, `jstat`, `jinfo`, `jmap`, `jstack` 등장(HotSpot 성능 카운터, SA) | |
| 7 | `jcmd` 등장, 같은 기능을 진단 명령으로 | 18-02 |
| 8 | 서버 측 attach 기반으로 정리, `jmap -histo`가 기본 attach | |
| 9 | `jhsdb` 도입 · `jmap -heap`, `jstack -F`·`-m`, `jinfo` 강제 모드가 `jhsdb`로 이동 · `jstat -gcutil`에 `CGC`·`CGCT` | JEP 241 |
| 11 | 스레드 덤프 머리줄에 `cpu=`·`elapsed=` | |
| 25 | `jstat -options` 12개, `jstack -e`의 `allocated=`·`defined_classes=` (실측) | |

### 🔁 다른 언어로 치면

- **C#(.NET)**: `dotnet-counters monitor`가 `jstat`, `dotnet-dump`가 `jmap -dump`·`jstack`, `dotnet-trace ps`가 `jps`에 해당해요. .NET은 이벤트 파이프(진단 IPC)라는 attach 같은 통로 하나로 모았어요.
- **Go**: `runtime/metrics`와 `GODEBUG=gctrace=1`이 `jstat`처럼 GC 통계를 보여 주고, `SIGQUIT`이 모든 고루틴 스택을 찍어요(자바의 `kill -3`과 같음).
- **C/C++**: `gdb -p <pid>`와 `gcore`가 `jhsdb`와 같은 ptrace 방식이에요. JVM 자료구조를 해석해 주는 게 SA의 차이예요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`jps`에 없으면 JVM이 안 떠 있다"
> **사실**: `-XX:-UsePerfData`, 다른 사용자, 다른 컨테이너(`/tmp` 분리)면 안 보여요(실측 ⑦). `ps`로 확인하세요.

> [!bug] 🙅 흔한 오해: "`jstat`도 `jmap`처럼 대상을 멈춘다"
> **사실**: 공유 메모리를 읽기만 해요. 3초 동안 1초 간격으로 찍는 동안 대상 지연은 기준선 안(9.3 ms)이었어요.

> [!bug] 🙅 흔한 오해: "`jhsdb`가 더 강력하니 항상 그걸 쓴다"
> **사실**: 프로세스 전체를 멈춰요(실측 723 ms, `jstack`의 100배). 응답하는 JVM에는 `jcmd`가 맞아요.

### 🏭 20년차 실무 노트

- **`jstat -gcutil -t <pid> 5000 > gc.txt`는 가장 싼 상시 관찰이에요.** GC 로그를 못 켠 서버에서도 재시작 없이, 대상에 부담 없이 GC 추세를 남길 수 있어요. 다만 가능하면 처음부터 GC 로그(16-15)와 메트릭(18-09)을 켜 두세요.
- **같은 사용자로 실행하세요.** attach와 hsperfdata 모두 대상과 같은 OS 사용자여야 해요. `sudo -u appuser jcmd <pid> …`처럼 실행해요. root로 해도 attach가 안 되는 경우가 있어요(소켓 파일 소유자 검사).
- **컨테이너에서는 컨테이너 안으로 들어가서 쓰세요.** `kubectl exec`나 `docker exec`로 같은 PID·`/tmp` 공간에서 실행해요. 앱 이미지에 JDK 도구가 없으면(JRE만, jlink 이미지) 같은 JDK 빌드의 도구를 사이드카 컨테이너나 임시 디버그 컨테이너에 두고 프로세스 공간을 공유해요.

> [!danger] 🔥 실무 사고 — 장애 대응 중 `jmap -histo:live`를 반복해서 서비스를 더 멈췄어요
> **증상**: 메모리 경보가 울리자 담당자가 원인을 보려고 `jmap -histo:live <pid> | head`를 1분에 몇 번씩 실행했어요. 그때마다 응답 시간이 3~5초씩 튀어 장애가 더 커졌어요.
> **원인**: `live`는 매번 전체 GC를 하고 힙을 훑어요(실측 100 MiB에 93 ms). 힙이 12 GiB에 거의 꽉 찬 상태라 한 번에 수 초씩 멈췄어요. 장애 대응 문서에 "메모리 문제면 `jmap -histo:live`"라고만 적혀 있었어요.
> **해결**: 먼저 `jstat -gcutil <pid> 1000`(부담 없음)으로 올드 영역과 FGC 추세를 보고, 인스턴스를 트래픽에서 뺀 뒤 히스토그램이나 힙 덤프를 한 번만 뜨는 순서로 문서를 고쳤어요.
> **교훈**: 도구를 고를 때 "대상에 어떤 통로로 닿고, 대상을 세우는가"를 먼저 따지세요. 부담 없는 도구(`jstat`)로 범위를 좁히고, 무거운 도구는 마지막에 한 번.

### 🎤 면접 포인트

> [!question]- Q. 운영 중인 JVM이 응답하지 않을 때 어떤 도구로 무엇을 보시겠어요?
> **답변 뼈대**: 먼저 대상에 부담이 없는 `jstat -gcutil <pid> 1000`으로 GC가 쉬지 않고 도는지(YGC·FGC 증가, 올드 100%), 아니면 카운터가 멈췄는지(JVM 전체 정지) 봅니다. `jstat`은 공유 메모리 파일을 읽어서 대상이 대답하지 못해도 됩니다. 응답이 있으면 `jcmd <pid> Thread.print`를 몇 초 간격으로 여러 번 떠서 스레드 상태를 비교합니다. attach가 시간 초과되면 세이프포인트에 못 들어간 상태일 수 있으니 `top -H`로 CPU를 쓰는 스레드를 보고, `jhsdb jstack --mixed --pid`로 밖에서 스택을 보거나 `gcore`로 코어 덤프를 남긴 뒤 재시작해 `jhsdb`로 분석합니다. `jhsdb`는 프로세스 전체를 멈추니 마지막 수단입니다.
> **꼬리 질문** → "`jps`에 프로세스가 안 보여요" → 다른 사용자로 실행했거나, `-XX:-UsePerfData`, 컨테이너의 `/tmp`가 분리된 경우입니다. 같은 사용자로 컨테이너 안에서 실행하고 `ps`로 pid를 찾습니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4.1, 리눅스 6.18 x86_64, CPU 2개, 대상 `-Xmx512m -XX:+UseG1GC`): `OldTools.java`(① `jps -l`·`-lvm`·hsperfdata 32 KiB 파일 2개, ② `jstat -gcutil` 4줄 · 영 GC 184번 0.146초 · `-gc`·`-gccause`·`-class`·`-compiler`·`-gccapacity`·`-options` 12개, ③ `jinfo` 플래그 조회·변경·`cannot be changed`, ④ `jmap -histo:live` 93 ms · `-histo` 47 ms · `-dump:live` 228 ms 112 MiB · `-clstats` · `-heap` 오류 문구, ⑤ `jstack`·`-l`·`-e` 7/66/8 ms, ⑥ `jhsdb jstack` 723 ms · `jmap --heap` 125 ms, ⑦ `DisableAttachMechanism`·`-UsePerfData` 결과), hsperfdata 파일 크기 32,768 B·첫 4바이트 `cafec0c0`·이름 약 185개, `PrintFlagsFinal`의 `PerfDataMemorySize`·`UsePerfData`, 퀴즈 2(기본 세 번 + Serial·Parallel·ZGC·`-Xint` 동일)
- JDK 25 도구 문서(`jstat`, `jmap`, `jstack`, `jinfo`, `jhsdb` — "experimental and unsupported"), JEP 241(Remove the jhat Tool) 시기의 SA 정리, HotSpot 소스 `runtime/perfMemory.cpp`·`vmStructs.cpp`
